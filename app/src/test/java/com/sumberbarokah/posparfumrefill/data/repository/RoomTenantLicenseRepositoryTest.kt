package com.sumberbarokah.posparfumrefill.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.StoreProfileEntity
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.license.CreateQrLicenseRequestUseCase
import com.sumberbarokah.posparfumrefill.domain.license.LicenseDeviceBindingMutation
import com.sumberbarokah.posparfumrefill.domain.license.LicensePolicyEvaluator
import com.sumberbarokah.posparfumrefill.domain.license.LicenseStateRecord
import com.sumberbarokah.posparfumrefill.domain.license.PendingQrRequest
import com.sumberbarokah.posparfumrefill.domain.license.QrLicenseResponse
import com.sumberbarokah.posparfumrefill.domain.license.QrPayloadSerializer
import com.sumberbarokah.posparfumrefill.domain.license.QrRequestType
import com.sumberbarokah.posparfumrefill.domain.license.TrustedPublicKeyEntry
import com.sumberbarokah.posparfumrefill.domain.license.TrustedPublicKeyRegistry
import com.sumberbarokah.posparfumrefill.domain.license.UsedLicenseChallengeRecord
import com.sumberbarokah.posparfumrefill.domain.license.VerifyAndApplyQrResponseUseCase
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.domain.tenant.DeviceBindingStatus
import com.sumberbarokah.posparfumrefill.domain.tenant.DeviceFingerprintProvider
import com.sumberbarokah.posparfumrefill.domain.tenant.RegisterTenantInput
import com.sumberbarokah.posparfumrefill.domain.tenant.RegisterTenantUseCase
import com.sumberbarokah.posparfumrefill.domain.tenant.UpdateStoreProfileInput
import com.sumberbarokah.posparfumrefill.domain.tenant.UpdateStoreProfileUseCase
import com.sumberbarokah.posparfumrefill.domain.tenant.ValidateDeviceBindingUseCase
import com.sumberbarokah.posparfumrefill.platform.device.LocalInstallationFingerprintProvider
import com.sumberbarokah.posparfumrefill.platform.qr.EcdsaQrSignatureVerifier
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoomTenantLicenseRepositoryTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var database: PosParfumDatabase
    private lateinit var tenantRepo: RoomTenantRepository
    private lateinit var licenseRepo: RoomLicenseRepository
    private lateinit var deviceA: DeviceFingerprintProvider
    private lateinit var deviceB: DeviceFingerprintProvider

    private val productId = "pos-parfum-refill"
    private val baseTime = 1_760_000_000_000L
    private val dayMillis = 24L * 60L * 60L * 1_000L

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PosParfumDatabase::class.java)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .allowMainThreadQueries()
            .build()
        tenantRepo = RoomTenantRepository(database)
        licenseRepo = RoomLicenseRepository(database)
        deviceA = LocalInstallationFingerprintProvider(tempFolder.newFolder("dev_a"))
        deviceB = LocalInstallationFingerprintProvider(tempFolder.newFolder("dev_b"))
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun generateTestKeyPair(): KeyPair {
        val generator = KeyPairGenerator.getInstance("EC")
        generator.initialize(ECGenParameterSpec("secp256r1"))
        return generator.generateKeyPair()
    }

    private fun signResponse(keyPair: KeyPair, response: QrLicenseResponse): QrLicenseResponse {
        val canonical = QrPayloadSerializer.canonicalResponseBytes(response)
        val signer = Signature.getInstance(EcdsaQrSignatureVerifier.SUPPORTED_ALGORITHM)
        signer.initSign(keyPair.private)
        signer.update(canonical)
        return response.copy(signature = signer.sign())
    }

    private fun ownerSession(tenantId: TenantId, userId: UserId, deviceId: DeviceId) = SessionContext(
        tenantId = tenantId,
        userId = userId,
        role = UserRole.OWNER,
        deviceId = deviceId,
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION"),
            clockAnomaly = false,
            verifiedAtEpochMillis = baseTime
        ),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.OWNER),
        isAuthenticated = true
    )

    @Test
    fun onboarding_createsUniqueImmutableTenant_andOneToOneStoreProfile_withoutActiveDeviceBinding() = runBlocking {
        var now = baseTime
        val clock = ClockProvider { now }
        val registerUseCase = RegisterTenantUseCase(tenantRepo, clock)

        val res1 = registerUseCase.execute(
            RegisterTenantInput(
                storeName = "Zara Parfum BWI",
                ownerName = "Pemilik Satu",
                whatsapp = "+6281234567890",
                storeAddress = "Jl. Ahmad Yani No. 1"
            )
        )
        assertTrue(res1 is DomainResult.Success)
        val onboarded1 = (res1 as DomainResult.Success).data

        // Onboarding tidak boleh membuat device_binding ACTIVE secara otomatis.
        assertTrue(tenantRepo.getDeviceBindings(onboarded1.tenant.id).isEmpty())
        val unactivatedCheck = ValidateDeviceBindingUseCase(tenantRepo, deviceA).execute(onboarded1.tenant.id)
        assertTrue(unactivatedCheck is DomainResult.Failure)
        assertEquals(ErrorCode.QR_BINDING_MISMATCH, (unactivatedCheck as DomainResult.Failure).code)

        val res2 = registerUseCase.execute(
            RegisterTenantInput(
                storeName = "Zara Parfum Cabang",
                ownerName = "Pemilik Dua",
                whatsapp = "+6281234567891"
            )
        )
        assertTrue(res2 is DomainResult.Success)
        val onboarded2 = (res2 as DomainResult.Success).data
        assertNotEquals(onboarded1.tenant.id, onboarded2.tenant.id)

        // Relasi 1:1 mencegah baris store_profile kedua untuk tenant yang sama.
        var duplicateRejected = false
        try {
            database.onboardingLicenseDao().insertStoreProfile(
                StoreProfileEntity(
                    id = "duplicate-profile-id",
                    tenantId = onboarded1.tenant.id.value,
                    storeAddress = "Dup",
                    storePhone = null,
                    storeWhatsapp = null,
                    receiptStoreName = null,
                    createdAt = now,
                    updatedAt = now
                )
            )
        } catch (_: Exception) {
            duplicateRejected = true
        }
        assertTrue(duplicateRejected)

        // Update store_profile oleh OWNER mempertahankan tenant_id immutable.
        val ownerId = UserId("owner-1")
        database.tenantCoreDao().insertUser(
            AppUserEntity(
                id = ownerId.value,
                tenantId = onboarded1.tenant.id.value,
                displayName = "Owner",
                role = UserRole.OWNER,
                isActive = 1,
                createdAt = now,
                updatedAt = now
            )
        )
        now += 10_000L
        val updateProfile = UpdateStoreProfileUseCase(tenantRepo, clock)
        val updatedRes = updateProfile.execute(
            session = ownerSession(onboarded1.tenant.id, ownerId, deviceA.currentDeviceId()),
            input = UpdateStoreProfileInput(
                tenantId = onboarded1.tenant.id,
                storeAddress = "Jl. Baru No. 9",
                receiptStoreName = "Zara Parfum Pusat"
            )
        )
        assertTrue(updatedRes is DomainResult.Success)
        assertEquals(onboarded1.tenant.id, (updatedRes as DomainResult.Success).data.tenantId)
        assertEquals("Zara Parfum Pusat", tenantRepo.getStoreProfileByTenant(onboarded1.tenant.id)?.receiptStoreName)

        // Verifikasi hash chain audit_log
        val logs = database.onboardingLicenseDao().getAuditLogs(onboarded1.tenant.id.value)
        assertEquals(2, logs.size)
        assertEquals(AuditHashChain.GENESIS_HASH, logs[0].previousHash)
        assertEquals(logs[0].entryHash, logs[1].previousHash)
    }

    @Test
    fun deviceBinding_activatesOnlyViaVerifiedQr_andRestoreToDifferentDeviceDoesNotAutoActivate() = runBlocking {
        val kp = generateTestKeyPair()
        val clock = ClockProvider { baseTime }
        val onboard = (RegisterTenantUseCase(tenantRepo, clock).execute(
            RegisterTenantInput(
                storeName = "Zara Parfum",
                ownerName = "Owner",
                whatsapp = "081234567890"
            )
        ) as DomainResult.Success).data

        // 1. Belum ada binding sebelum QR terverifikasi
        assertTrue(tenantRepo.getDeviceBindings(onboard.tenant.id).isEmpty())
        assertTrue(ValidateDeviceBindingUseCase(tenantRepo, deviceA).execute(onboard.tenant.id) is DomainResult.Failure)

        // 2. Defense-in-depth: repositori menolak aktivasi binding jika payload/signature QR kosong
        val forgedAttempt = licenseRepo.applyVerifiedQrLicenseAtomic(
            newState = LicenseStateRecord(
                id = "lic-forged",
                tenantId = onboard.tenant.id,
                planCode = PlanCode.PREMIUM,
                subscriptionStatus = SubscriptionStatus.ACTIVE,
                demoStartedAtEpochMillis = null,
                demoExpiresAtEpochMillis = null,
                paidPeriodStartedAtEpochMillis = baseTime,
                paidPeriodExpiresAtEpochMillis = baseTime + 30L * dayMillis,
                graceExpiresAtEpochMillis = null,
                recoveryMode = false,
                lastVerifiedAtEpochMillis = baseTime,
                lastTrustedTimeEpochMillis = baseTime,
                lastSequence = 1L,
                lastPayload = null,
                lastSignature = null,
                clockAnomaly = false,
                updatedAtEpochMillis = baseTime
            ),
            usedChallenge = UsedLicenseChallengeRecord(
                id = "uc-forged",
                tenantId = onboard.tenant.id,
                challengeId = "fake-chal",
                sequenceNumber = 1L,
                usedAtEpochMillis = baseTime,
                payloadHash = "0".repeat(64)
            ),
            deviceBindingMutation = LicenseDeviceBindingMutation(
                newActiveFingerprint = deviceA.currentDeviceFingerprint(),
                authorizationReference = "FAKE-TEXT-REF"
            ),
            actorUserId = null,
            auditAction = "FORGED",
            auditSummary = "forged"
        )
        assertEquals(ErrorCode.QR_SIGNATURE_INVALID, (forgedAttempt as DomainResult.Failure).code)
        assertTrue(tenantRepo.getDeviceBindings(onboard.tenant.id).isEmpty())

        // 3. Aktivasi resmi perangkat A melalui QR bertanda tangan
        val verifyUseCase = VerifyAndApplyQrResponseUseCase(
            expectedProductId = productId,
            publicKeyRegistry = TrustedPublicKeyRegistry(
                listOf(TrustedPublicKeyEntry("k1", EcdsaQrSignatureVerifier.SUPPORTED_ALGORITHM, kp.public.encoded))
            ),
            signatureVerifier = EcdsaQrSignatureVerifier(),
            licenseRepository = licenseRepo,
            clockProvider = clock,
            onVerifiedCatalogKeyMaterial = { _, _, _, _, _ -> DomainResult.Success(Unit) },
            allowLegacyPlaintextCatalogKey = true
        )
        val reqA = (CreateQrLicenseRequestUseCase(productId, licenseRepo, deviceA, clock)
            .execute(onboard.tenant.id, QrRequestType.ACTIVATE_LICENSE) as DomainResult.Success).data
        val resA = signResponse(
            kp,
            QrLicenseResponse(
                schemaVersion = "v1",
                responseId = "res-act-a",
                requestId = reqA.requestId,
                challengeId = reqA.challengeId,
                productId = productId,
                tenantId = onboard.tenant.id,
                deviceId = deviceA.currentDeviceId(),
                licenseId = "lic-1",
                planCode = PlanCode.PREMIUM,
                subscriptionStatus = SubscriptionStatus.ACTIVE,
                entitlements = setOf("POS_TRANSACTION", "CENTRAL_CATALOG"),
                catalogVersion = "test-catalog-v1",
                catalogAssetSha256 = "a".repeat(64),
                catalogKeyB64 = Base64.getEncoder().encodeToString(ByteArray(32) { 7 }),
                issuedAtEpochMillis = baseTime,
                validFromEpochMillis = baseTime,
                validUntilEpochMillis = baseTime + 30L * dayMillis,
                sequenceNumber = 1L,
                keyId = "k1",
                signature = ByteArray(0)
            )
        )
        assertTrue(verifyUseCase.execute(resA, PendingQrRequest.fromRequest(reqA)) is DomainResult.Success)
        assertTrue(ValidateDeviceBindingUseCase(tenantRepo, deviceA).execute(onboard.tenant.id) is DomainResult.Success)

        // 4. Simulasi restore ke perangkat B -> DITOLAK (tidak auto-aktif)
        val validateOnB = ValidateDeviceBindingUseCase(tenantRepo, deviceB).execute(onboard.tenant.id)
        assertTrue(validateOnB is DomainResult.Failure)
        assertEquals(ErrorCode.QR_BINDING_MISMATCH, (validateOnB as DomainResult.Failure).code)

        // 5. Transfer perangkat resmi melalui QR bertanda tangan untuk perangkat B
        val reqB = (CreateQrLicenseRequestUseCase(productId, licenseRepo, deviceB, clock)
            .execute(onboard.tenant.id, QrRequestType.TRANSFER_DEVICE) as DomainResult.Success).data
        val resB = signResponse(
            kp,
            QrLicenseResponse(
                schemaVersion = "v1",
                responseId = "res-transfer-2",
                requestId = reqB.requestId,
                challengeId = reqB.challengeId,
                productId = productId,
                tenantId = onboard.tenant.id,
                deviceId = deviceB.currentDeviceId(),
                licenseId = "lic-1",
                planCode = PlanCode.PREMIUM,
                subscriptionStatus = SubscriptionStatus.ACTIVE,
                entitlements = setOf("POS_TRANSACTION", "CENTRAL_CATALOG"),
                catalogVersion = "test-catalog-v1",
                catalogAssetSha256 = "a".repeat(64),
                catalogKeyB64 = Base64.getEncoder().encodeToString(ByteArray(32) { 7 }),
                issuedAtEpochMillis = baseTime,
                validFromEpochMillis = baseTime,
                validUntilEpochMillis = baseTime + 30L * dayMillis,
                sequenceNumber = 2L,
                keyId = "k1",
                signature = ByteArray(0)
            )
        )
        assertTrue(verifyUseCase.execute(resB, PendingQrRequest.fromRequest(reqB)) is DomainResult.Success)

        // Kini hanya 1 perangkat ACTIVE (perangkat B), perangkat A berstatus REPLACED
        val bindings = tenantRepo.getDeviceBindings(onboard.tenant.id)
        assertEquals(1, bindings.count { it.status == DeviceBindingStatus.ACTIVE })
        assertEquals(1, bindings.count { it.status == DeviceBindingStatus.REPLACED })
        assertTrue(ValidateDeviceBindingUseCase(tenantRepo, deviceB).execute(onboard.tenant.id) is DomainResult.Success)
        assertTrue(ValidateDeviceBindingUseCase(tenantRepo, deviceA).execute(onboard.tenant.id) is DomainResult.Failure)
    }

    @Test
    fun atomicQrApply_preventsReplay_persistsAndClearsClockAnomaly() = runBlocking {
        val kp = generateTestKeyPair()
        var now = baseTime
        val clock = ClockProvider { now }
        val onboard = (RegisterTenantUseCase(tenantRepo, clock).execute(
            RegisterTenantInput(
                storeName = "Zara Parfum",
                ownerName = "Owner",
                whatsapp = "081234567890"
            )
        ) as DomainResult.Success).data
        val tenantId = onboard.tenant.id

        val registry = TrustedPublicKeyRegistry(
            listOf(TrustedPublicKeyEntry("k1", EcdsaQrSignatureVerifier.SUPPORTED_ALGORITHM, kp.public.encoded))
        )
        val createReq = CreateQrLicenseRequestUseCase(productId, licenseRepo, deviceA, clock)
        val verify = VerifyAndApplyQrResponseUseCase(
            expectedProductId = productId,
            publicKeyRegistry = registry,
            signatureVerifier = EcdsaQrSignatureVerifier(),
            licenseRepository = licenseRepo,
            clockProvider = clock
        )

        // 1. Aktivasi awal sequence = 1
        val req1 = (createReq.execute(tenantId, QrRequestType.ACTIVATE_LICENSE) as DomainResult.Success).data
        val res1 = signResponse(
            kp,
            QrLicenseResponse(
                schemaVersion = "v1",
                responseId = "res-1",
                requestId = req1.requestId,
                challengeId = req1.challengeId,
                productId = productId,
                tenantId = tenantId,
                deviceId = deviceA.currentDeviceId(),
                licenseId = "lic-1",
                planCode = PlanCode.BIASA,
                subscriptionStatus = SubscriptionStatus.ACTIVE,
                entitlements = setOf("POS_TRANSACTION"),
                issuedAtEpochMillis = now,
                validFromEpochMillis = now,
                validUntilEpochMillis = now + 30L * dayMillis,
                sequenceNumber = 1L,
                keyId = "k1",
                signature = ByteArray(0)
            )
        )
        assertTrue(verify.execute(res1, PendingQrRequest.fromRequest(req1)) is DomainResult.Success)
        assertNotNull(database.onboardingLicenseDao().getMetadata(RoomLicenseRepository.METADATA_KEY_LICENSE_LAST_VERIFIED))

        // 2. Replay challenge yang sama ditolak dan state lama tetap utuh
        val replay = verify.execute(res1, PendingQrRequest.fromRequest(req1))
        assertEquals(ErrorCode.QR_REPLAY, (replay as DomainResult.Failure).code)
        assertEquals(1L, licenseRepo.getLicenseState(tenantId)?.lastSequence)

        // 3. Rollback jam dicatat tanpa menurunkan lastTrustedTime
        val anomalyTime = now - 2L * 60L * 60L * 1_000L
        val anomalyRes = licenseRepo.recordClockAnomalyAtomic(tenantId, anomalyTime, "WALL_ROLLBACK")
        assertTrue(anomalyRes is DomainResult.Success)
        val anomalyState = licenseRepo.getLicenseState(tenantId)!!
        assertTrue(anomalyState.clockAnomaly)
        assertEquals(now, anomalyState.lastTrustedTimeEpochMillis)
        assertEquals("1", database.onboardingLicenseDao().getMetadata(RoomLicenseRepository.METADATA_KEY_CLOCK_ANOMALY)?.value)

        val evalBlocked = LicensePolicyEvaluator.evaluate(anomalyState, anomalyTime)
        assertFalse(evalBlocked.isTransactionAllowed)

        // 4. Revalidasi QR sah (sequence = 2) membersihkan clockAnomaly
        now = baseTime + 60_000L
        val req2 = (createReq.execute(tenantId, QrRequestType.SYNC_LICENSE_STATUS) as DomainResult.Success).data
        val res2 = signResponse(
            kp,
            QrLicenseResponse(
                schemaVersion = "v1",
                responseId = "res-2",
                requestId = req2.requestId,
                challengeId = req2.challengeId,
                productId = productId,
                tenantId = tenantId,
                deviceId = deviceA.currentDeviceId(),
                licenseId = "lic-1",
                planCode = PlanCode.BIASA,
                subscriptionStatus = SubscriptionStatus.ACTIVE,
                entitlements = setOf("POS_TRANSACTION"),
                issuedAtEpochMillis = now,
                validFromEpochMillis = baseTime,
                validUntilEpochMillis = baseTime + 30L * dayMillis,
                sequenceNumber = 2L,
                keyId = "k1",
                signature = ByteArray(0)
            )
        )
        assertTrue(verify.execute(res2, PendingQrRequest.fromRequest(req2)) is DomainResult.Success)
        val cleared = licenseRepo.getLicenseState(tenantId)!!
        assertFalse(cleared.clockAnomaly)
        assertEquals(2L, cleared.lastSequence)
        assertEquals("0", database.onboardingLicenseDao().getMetadata(RoomLicenseRepository.METADATA_KEY_CLOCK_ANOMALY)?.value)
    }
}
