package com.sumberbarokah.posparfumrefill.presentation.t04

import android.content.Context
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.repository.RoomAuthRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomInstallationStore
import com.sumberbarokah.posparfumrefill.data.repository.RoomLicenseRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomTenantRepository
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.SingleUseBootstrapAuthorizer
import com.sumberbarokah.posparfumrefill.domain.license.CreateQrLicenseRequestUseCase
import com.sumberbarokah.posparfumrefill.domain.license.LicenseEntitlement
import com.sumberbarokah.posparfumrefill.domain.license.QrLicenseResponse
import com.sumberbarokah.posparfumrefill.domain.license.QrPayloadSerializer
import com.sumberbarokah.posparfumrefill.domain.license.QrRequestType
import com.sumberbarokah.posparfumrefill.domain.license.TrustedPublicKeyEntry
import com.sumberbarokah.posparfumrefill.domain.license.TrustedPublicKeyRegistry
import com.sumberbarokah.posparfumrefill.domain.license.VerifyAndApplyQrResponseUseCase
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.tenant.RegisterTenantUseCase
import com.sumberbarokah.posparfumrefill.domain.tenant.UpdateStoreProfileUseCase
import com.sumberbarokah.posparfumrefill.domain.tenant.ValidateDeviceBindingUseCase
import com.sumberbarokah.posparfumrefill.platform.device.LocalInstallationFingerprintProvider
import com.sumberbarokah.posparfumrefill.platform.qr.EcdsaQrSignatureVerifier
import com.sumberbarokah.posparfumrefill.platform.security.Pbkdf2PinHasher
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import java.util.Base64
import org.robolectric.annotation.Config
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class T04ViewModelTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var database: PosParfumDatabase
    private var now = 1_760_000_000_000L
    private val dayMillis = 24L * 60L * 60L * 1_000L
    private var monotonicExpectedWallTime: Long? = null
    private val productId = T04AppContainer.DEFAULT_PRODUCT_ID

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PosParfumDatabase::class.java)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun generateTestKeyPair(): KeyPair {
        val gen = KeyPairGenerator.getInstance("EC")
        gen.initialize(ECGenParameterSpec("secp256r1"))
        return gen.generateKeyPair()
    }

    private fun signResponse(keyPair: KeyPair, response: QrLicenseResponse): QrLicenseResponse {
        val canonical = QrPayloadSerializer.canonicalResponseBytes(response)
        val signer = Signature.getInstance(EcdsaQrSignatureVerifier.SUPPORTED_ALGORITHM)
        signer.initSign(keyPair.private)
        signer.update(canonical)
        return response.copy(signature = signer.sign())
    }

    private fun buildDeps(
        trustedEntries: List<TrustedPublicKeyEntry>,
        deviceFolderName: String = "dev_a"
    ): T04Dependencies {
        val clock = ClockProvider { now }
        val deviceProvider = LocalInstallationFingerprintProvider(tempFolder.newFolder(deviceFolderName))
        val tenantRepo = RoomTenantRepository(database)
        val licenseRepo = RoomLicenseRepository(database)
        val authorizer = SingleUseBootstrapAuthorizer()
        val authRepo = RoomAuthRepository(
            database = database,
            pinHasher = Pbkdf2PinHasher(),
            clockProvider = clock,
            bootstrapAuthorizer = authorizer
        )
        val registry = TrustedPublicKeyRegistry(trustedEntries)
        return T04Dependencies(
            productId = productId,
            hasTrustedPublicKey = trustedEntries.isNotEmpty(),
            clockProvider = { now },
            monotonicExpectedWallTimeProvider = { monotonicExpectedWallTime },
            deviceFingerprintProvider = deviceProvider,
            installationStore = RoomInstallationStore(database),
            tenantRepository = tenantRepo,
            licenseRepository = licenseRepo,
            authRepository = authRepo,
            bootstrapAuthorizer = authorizer,
            registerTenantUseCase = RegisterTenantUseCase(tenantRepo, clock),
            updateStoreProfileUseCase = UpdateStoreProfileUseCase(tenantRepo, clock),
            validateDeviceBindingUseCase = ValidateDeviceBindingUseCase(tenantRepo, deviceProvider),
            createQrLicenseRequestUseCase = CreateQrLicenseRequestUseCase(productId, licenseRepo, deviceProvider, clock),
            verifyAndApplyQrResponseUseCase = VerifyAndApplyQrResponseUseCase(
                expectedProductId = productId,
                publicKeyRegistry = registry,
                signatureVerifier = EcdsaQrSignatureVerifier(),
                licenseRepository = licenseRepo,
                clockProvider = clock,
                onVerifiedCatalogKeyMaterial = { _, _, _, _, _ -> DomainResult.Success(Unit) },
                allowLegacyPlaintextCatalogKey = true
            )
        )
    }

    private fun drainMain(vm: T04ViewModel? = null, condition: ((T04UiState) -> Boolean)? = null) {
        val mainLooper = Shadows.shadowOf(Looper.getMainLooper())
        val deadline = System.currentTimeMillis() + 5_000L
        while (System.currentTimeMillis() < deadline) {
            mainLooper.idle()
            if (vm == null || (!vm.uiState.value.isSubmitting && (condition == null || condition(vm.uiState.value)))) {
                mainLooper.idle()
                return
            }
            Thread.sleep(10)
        }
        mainLooper.idle()
    }

    @Test
    fun fullFlow_failClosedWithoutPublicKey_thenVerifiedDemoGraceRecoveryAndClockRollback() {
        val kp = generateTestKeyPair()

        // 1. Tanpa public key -> fail-closed
        val noKeyVm = T04ViewModel(
            dependenciesLoader = { DomainResult.Success(buildDeps(emptyList(), "dev_nokey")) },
            ioDispatcher = Dispatchers.Unconfined
        )
        drainMain(noKeyVm) { it.currentScreen == T04Screen.ONBOARDING }
        assertEquals(T04Screen.ONBOARDING, noKeyVm.uiState.value.currentScreen)
        assertFalse(noKeyVm.uiState.value.hasTrustedPublicKey)

        // Onboarding valid -> OWNER_SETUP, Tenant ID immutable
        noKeyVm.updateOnboardingStoreName("Toko Melati Parfum")
        noKeyVm.updateOnboardingOwnerName("Siti Aminah")
        noKeyVm.updateOnboardingWhatsapp("+6281234567890")
        noKeyVm.submitOnboarding()
        drainMain(noKeyVm) { it.currentScreen == T04Screen.OWNER_SETUP }
        assertEquals(T04Screen.OWNER_SETUP, noKeyVm.uiState.value.currentScreen)
        val tenantId = noKeyVm.uiState.value.tenant!!.id

        // Setup OWNER -> DEVICE_ACTIVATION (tidak langsung LOGIN)
        noKeyVm.updateOwnerPin("123456")
        noKeyVm.updateOwnerConfirmPin("123456")
        noKeyVm.submitOwnerSetup()
        drainMain(noKeyVm) { it.currentScreen == T04Screen.DEVICE_ACTIVATION }
        assertEquals(T04Screen.DEVICE_ACTIVATION, noKeyVm.uiState.value.currentScreen)
        assertFalse(noKeyVm.uiState.value.canNavigateToLogin)

        // Percobaan bypass ke Login ditolak
        noKeyVm.goToLoginIfAllowed()
        assertEquals(T04Screen.DEVICE_ACTIVATION, noKeyVm.uiState.value.currentScreen)

        // Request QR berhasil dibuat, namun balasan bertanda tangan DITOLAK karena registry kosong
        noKeyVm.selectQrRequestType(QrRequestType.ACTIVATE_TRIAL)
        noKeyVm.generateQrRequest()
        drainMain(noKeyVm) { it.pendingQr != null }
        val reqNoKey = noKeyVm.uiState.value.pendingQr!!.pendingRequest
        val signedTrial = signResponse(
            kp,
            QrLicenseResponse(
                schemaVersion = "v1",
                responseId = "res-demo-1",
                requestId = reqNoKey.requestId,
                challengeId = reqNoKey.challengeId,
                productId = productId,
                tenantId = tenantId,
                deviceId = noKeyVm.uiState.value.currentDeviceId!!,
                licenseId = "lic-demo-1",
                planCode = PlanCode.PREMIUM,
                subscriptionStatus = SubscriptionStatus.DEMO,
                entitlements = setOf("POS_TRANSACTION", "CENTRAL_CATALOG"),
                catalogVersion = "test-catalog-v1",
                catalogAssetSha256 = "a".repeat(64),
                catalogKeyB64 = Base64.getEncoder().encodeToString(ByteArray(32) { 7 }),
                issuedAtEpochMillis = now,
                validFromEpochMillis = now,
                validUntilEpochMillis = now + 14L * dayMillis,
                sequenceNumber = 1L,
                keyId = "k-test",
                signature = ByteArray(0)
            )
        )
        noKeyVm.updateQrResponseInput(QrPayloadSerializer.encodeResponseToWire(signedTrial))
        noKeyVm.submitQrResponse()
        drainMain(noKeyVm) { it.banner != null }
        assertEquals(ErrorCode.QR_SIGNATURE_INVALID, noKeyVm.uiState.value.banner?.errorCode)
        assertEquals(T04Screen.DEVICE_ACTIVATION, noKeyVm.uiState.value.currentScreen)

        // 2. Dengan public key resmi (hanya di unit test) -> aktivasi DEMO 14 hari berhasil
        val trustedVm = T04ViewModel(
            dependenciesLoader = {
                DomainResult.Success(
                    buildDeps(
                        listOf(
                            TrustedPublicKeyEntry(
                                keyId = "k-test",
                                algorithm = EcdsaQrSignatureVerifier.SUPPORTED_ALGORITHM,
                                spkiPublicKeyBytes = kp.public.encoded
                            )
                        ),
                        "dev_trusted"
                    )
                )
            },
            ioDispatcher = Dispatchers.Unconfined
        )
        drainMain(trustedVm) { it.currentScreen == T04Screen.DEVICE_ACTIVATION }
        assertEquals(T04Screen.DEVICE_ACTIVATION, trustedVm.uiState.value.currentScreen)

        trustedVm.selectQrRequestType(QrRequestType.ACTIVATE_TRIAL)
        trustedVm.generateQrRequest()
        drainMain(trustedVm) { it.pendingQr != null }
        val pendingQrUi = trustedVm.uiState.value.pendingQr!!
        assertTrue(pendingQrUi.wirePayload.startsWith("POSQR-REQ|v1|"))
        assertTrue(QrPayloadSerializer.decodeRequestFromWire(pendingQrUi.wirePayload) is DomainResult.Success)
        val reqDemo = pendingQrUi.pendingRequest
        val demoResponse = signResponse(
            kp,
            QrLicenseResponse(
                schemaVersion = "v1",
                responseId = "res-demo-2",
                requestId = reqDemo.requestId,
                challengeId = reqDemo.challengeId,
                productId = productId,
                tenantId = tenantId,
                deviceId = trustedVm.uiState.value.currentDeviceId!!,
                licenseId = "lic-demo-1",
                planCode = PlanCode.PREMIUM,
                subscriptionStatus = SubscriptionStatus.DEMO,
                entitlements = setOf("POS_TRANSACTION", "CENTRAL_CATALOG"),
                catalogVersion = "test-catalog-v1",
                catalogAssetSha256 = "a".repeat(64),
                catalogKeyB64 = Base64.getEncoder().encodeToString(ByteArray(32) { 7 }),
                issuedAtEpochMillis = now,
                validFromEpochMillis = now,
                validUntilEpochMillis = now + 14L * dayMillis,
                sequenceNumber = 1L,
                keyId = "k-test",
                signature = ByteArray(0)
            )
        )
        trustedVm.updateQrResponseInput(QrPayloadSerializer.encodeResponseToWire(demoResponse))
        trustedVm.submitQrResponse()
        drainMain(trustedVm) { it.currentScreen == T04Screen.DEMO_SUCCESS }
        assertEquals("Demo activation rejected: ${trustedVm.uiState.value.banner}", T04Screen.DEMO_SUCCESS, trustedVm.uiState.value.currentScreen)
        assertNull(trustedVm.uiState.value.activeSession)
        assertTrue(trustedVm.uiState.value.canNavigateToLogin)
        assertNotNull(trustedVm.uiState.value.demoSuccessUi)

        // Opsi A: Lanjut Masuk mengarahkan ke T04Screen.LOGIN untuk autentikasi PIN OWNER
        trustedVm.continueToLoginAfterDemo()
        assertEquals(T04Screen.LOGIN, trustedVm.uiState.value.currentScreen)
        assertNull(trustedVm.uiState.value.activeSession)

        // Login dengan PIN OWNER -> LICENSE_STATUS menampilkan DEMO 14 hari
        trustedVm.updateLoginPin("123456")
        trustedVm.submitLogin()
        drainMain(trustedVm) { it.currentScreen == T04Screen.LICENSE_STATUS }
        assertEquals(T04Screen.LICENSE_STATUS, trustedVm.uiState.value.currentScreen)
        val demoSummary = trustedVm.uiState.value.licenseSummary!!
        assertEquals(SubscriptionStatus.DEMO, demoSummary.status)
        assertTrue(demoSummary.isDemoActive)
        assertTrue(demoSummary.isTransactionAllowed)

        // Edit profil toko mempertahankan tenantId immutable
        trustedVm.openStoreProfileEdit()
        assertEquals(T04Screen.STORE_PROFILE_EDIT, trustedVm.uiState.value.currentScreen)
        trustedVm.updateStoreProfileField(
            storeAddress = "Jl. Melati No. 12",
            receiptStoreName = "Melati Parfum"
        )
        trustedVm.submitStoreProfileUpdate()
        drainMain(trustedVm) { it.currentScreen == T04Screen.LICENSE_STATUS }
        assertEquals(T04Screen.LICENSE_STATUS, trustedVm.uiState.value.currentScreen)
        assertEquals(tenantId, trustedVm.uiState.value.tenant!!.id)
        assertEquals("Melati Parfum", trustedVm.uiState.value.storeProfile?.receiptStoreName)

        // Demo lewat 14 hari -> EXPIRED (bukan ACTIVE/paid otomatis)
        now += 15L * dayMillis
        trustedVm.refreshStatus()
        drainMain(trustedVm) { it.licenseSummary?.status == SubscriptionStatus.EXPIRED }
        val expiredDemo = trustedVm.uiState.value.licenseSummary!!
        assertEquals(SubscriptionStatus.EXPIRED, expiredDemo.status)
        assertFalse(expiredDemo.isDemoActive)
        assertFalse(expiredDemo.isTransactionAllowed)

        // Clock rollback -> clockAnomaly true, POS_TRANSACTION diblokir, VIEW/EXPORT/RENEW tetap ada
        monotonicExpectedWallTime = now + 48L * 60L * 60L * 1_000L
        trustedVm.refreshStatus()
        drainMain(trustedVm) { it.licenseSummary?.clockAnomaly == true }
        val anomalySummary = trustedVm.uiState.value.licenseSummary!!
        assertTrue(anomalySummary.clockAnomaly)
        assertFalse(anomalySummary.isTransactionAllowed)
        assertFalse(LicenseEntitlement.POS_TRANSACTION in anomalySummary.entitlements)
        assertTrue(LicenseEntitlement.VIEW_HISTORY in anomalySummary.entitlements)
        assertTrue(LicenseEntitlement.EXPORT_REPORT in anomalySummary.entitlements)
        assertTrue(LicenseEntitlement.RENEW_LICENSE in anomalySummary.entitlements)

        // Logout mengembalikan ke LOGIN
        trustedVm.logout()
        drainMain(trustedVm) { it.currentScreen == T04Screen.LOGIN }
        assertEquals(T04Screen.LOGIN, trustedVm.uiState.value.currentScreen)
        assertNull(trustedVm.uiState.value.activeSession)
        assertNotNull(trustedVm.uiState.value.licenseSummary)
    }

    @Test
    fun restoreOnDifferentDevice_showsDeviceMismatch_andBlocksLogin() {
        val kp = generateTestKeyPair()
        val vmDeviceA = T04ViewModel(
            dependenciesLoader = {
                DomainResult.Success(
                    buildDeps(
                        listOf(
                            TrustedPublicKeyEntry(
                                keyId = "k-test",
                                algorithm = EcdsaQrSignatureVerifier.SUPPORTED_ALGORITHM,
                                spkiPublicKeyBytes = kp.public.encoded
                            )
                        ),
                        "dev_restore_a"
                    )
                )
            },
            ioDispatcher = Dispatchers.Unconfined
        )
        drainMain(vmDeviceA) { it.currentScreen == T04Screen.ONBOARDING }
        vmDeviceA.updateOnboardingStoreName("Parfum Asli")
        vmDeviceA.updateOnboardingOwnerName("Pemilik")
        vmDeviceA.updateOnboardingWhatsapp("081234567890")
        vmDeviceA.submitOnboarding()
        drainMain(vmDeviceA) { it.currentScreen == T04Screen.OWNER_SETUP }
        val tenantId = vmDeviceA.uiState.value.tenant!!.id

        vmDeviceA.updateOwnerPin("123456")
        vmDeviceA.updateOwnerConfirmPin("123456")
        vmDeviceA.submitOwnerSetup()
        drainMain(vmDeviceA) { it.currentScreen == T04Screen.DEVICE_ACTIVATION }

        vmDeviceA.selectQrRequestType(QrRequestType.ACTIVATE_LICENSE)
        vmDeviceA.generateQrRequest()
        drainMain(vmDeviceA) { it.pendingQr != null }
        val reqA = vmDeviceA.uiState.value.pendingQr!!.pendingRequest
        val resA = signResponse(
            kp,
            QrLicenseResponse(
                schemaVersion = "v1",
                responseId = "res-paid-a",
                requestId = reqA.requestId,
                challengeId = reqA.challengeId,
                productId = productId,
                tenantId = tenantId,
                deviceId = vmDeviceA.uiState.value.currentDeviceId!!,
                licenseId = "lic-paid-1",
                planCode = PlanCode.BIASA,
                subscriptionStatus = SubscriptionStatus.ACTIVE,
                entitlements = setOf("POS_TRANSACTION"),
                issuedAtEpochMillis = now,
                validFromEpochMillis = now,
                validUntilEpochMillis = now + 30L * dayMillis,
                sequenceNumber = 1L,
                keyId = "k-test",
                signature = ByteArray(0)
            )
        )
        vmDeviceA.updateQrResponseInput(QrPayloadSerializer.encodeResponseToWire(resA))
        vmDeviceA.submitQrResponse()
        drainMain(vmDeviceA) { it.currentScreen == T04Screen.LOGIN }
        assertEquals(T04Screen.LOGIN, vmDeviceA.uiState.value.currentScreen)

        // Simulasi DB yang sama dibuka pada perangkat B (fingerprint berbeda)
        val vmDeviceB = T04ViewModel(
            dependenciesLoader = {
                DomainResult.Success(
                    buildDeps(
                        listOf(
                            TrustedPublicKeyEntry(
                                keyId = "k-test",
                                algorithm = EcdsaQrSignatureVerifier.SUPPORTED_ALGORITHM,
                                spkiPublicKeyBytes = kp.public.encoded
                            )
                        ),
                        "dev_restore_b"
                    )
                )
            },
            ioDispatcher = Dispatchers.Unconfined
        )
        drainMain(vmDeviceB) { it.currentScreen == T04Screen.DEVICE_ACTIVATION }
        assertEquals(T04Screen.DEVICE_ACTIVATION, vmDeviceB.uiState.value.currentScreen)
        assertEquals(DeviceActivationState.DEVICE_MISMATCH, vmDeviceB.uiState.value.deviceActivationState)
        assertFalse(vmDeviceB.uiState.value.canNavigateToLogin)
    }

    @Test
    fun qrRequestReuseGuard_andVerificationStatusTransitions_workAsExpected() {
        val kp = generateTestKeyPair()
        val vm = T04ViewModel(
            dependenciesLoader = {
                DomainResult.Success(
                    buildDeps(
                        listOf(
                            TrustedPublicKeyEntry(
                                keyId = "k-test",
                                algorithm = EcdsaQrSignatureVerifier.SUPPORTED_ALGORITHM,
                                spkiPublicKeyBytes = kp.public.encoded
                            )
                        ),
                        "dev_qr_guard"
                    )
                )
            },
            ioDispatcher = Dispatchers.Unconfined
        )
        drainMain(vm) { it.currentScreen == T04Screen.ONBOARDING }
        vm.updateOnboardingStoreName("Parfum Hijau")
        vm.updateOnboardingOwnerName("Budi")
        vm.updateOnboardingWhatsapp("081234567890")
        vm.submitOnboarding()
        drainMain(vm) { it.currentScreen == T04Screen.OWNER_SETUP }

        vm.updateOwnerPin("123456")
        vm.updateOwnerConfirmPin("123456")
        vm.submitOwnerSetup()
        drainMain(vm) { it.currentScreen == T04Screen.DEVICE_ACTIVATION }

        // Status awal sebelum aktivasi selesai
        assertEquals("Belum Diaktifkan", vm.uiState.value.storeActivationStatusLabel)
        assertEquals("Belum Terdaftar", vm.uiState.value.deviceRegistrationStatusLabel)

        // Generate pertama -> WAITING & Menunggu Aktivasi
        vm.selectQrRequestType(QrRequestType.ACTIVATE_TRIAL)
        vm.generateQrRequest()
        drainMain(vm) { it.pendingQr != null }
        val firstReq = vm.uiState.value.pendingQr!!
        assertEquals("Menunggu Aktivasi", vm.uiState.value.deviceRegistrationStatusLabel)
        assertEquals(QrVerificationResultState.WAITING, vm.uiState.value.qrVerificationStatus?.state)

        // Panggil generateQrRequest() lagi saat masih aktif & tipe sama -> TIDAK menimpa request aktif
        vm.generateQrRequest()
        drainMain(vm)
        assertEquals(firstReq.pendingRequest.requestId, vm.uiState.value.pendingQr!!.pendingRequest.requestId)

        // Ganti tipe permintaan -> boleh membuat permintaan baru
        vm.selectQrRequestType(QrRequestType.ACTIVATE_LICENSE)
        vm.generateQrRequest()
        drainMain(vm) { it.pendingQr?.pendingRequest?.requestId != firstReq.pendingRequest.requestId }
        val licenseReq = vm.uiState.value.pendingQr!!
        assertEquals(QrRequestType.ACTIVATE_LICENSE, licenseReq.pendingRequest.requestType)

        // Waktu melewati expiry -> boleh membuat permintaan baru
        now = licenseReq.expiresAtEpochMillis + 5_000L
        vm.generateQrRequest()
        drainMain(vm) { it.pendingQr?.pendingRequest?.requestId != licenseReq.pendingRequest.requestId }
        val renewedReq = vm.uiState.value.pendingQr!!

        // Pemindaian gagal -> status FAILED
        vm.onQrScanFailed("Kode QR tidak terdeteksi.")
        assertEquals(QrVerificationResultState.FAILED, vm.uiState.value.qrVerificationStatus?.state)

        // Hasil scan masuk -> input terisi & status WAITING
        val tenantId = vm.uiState.value.tenant!!.id
        val expiredResponse = signResponse(
            kp,
            QrLicenseResponse(
                schemaVersion = "v1",
                responseId = "res-expired-1",
                requestId = renewedReq.pendingRequest.requestId,
                challengeId = renewedReq.pendingRequest.challengeId,
                productId = productId,
                tenantId = tenantId,
                deviceId = vm.uiState.value.currentDeviceId!!,
                licenseId = "lic-expired-1",
                planCode = PlanCode.BIASA,
                subscriptionStatus = SubscriptionStatus.ACTIVE,
                entitlements = setOf("POS_TRANSACTION"),
                issuedAtEpochMillis = now - 60_000L,
                validFromEpochMillis = now - 60_000L,
                validUntilEpochMillis = now + 30L * dayMillis,
                sequenceNumber = 1L,
                keyId = "k-test",
                signature = ByteArray(0)
            )
        )
        // Paksa waktu lewat masa berlaku request agar submit menghasilkan QR_EXPIRED
        now = renewedReq.expiresAtEpochMillis + 60_000L
        vm.onQrResponseScanned(QrPayloadSerializer.encodeResponseToWire(expiredResponse))
        assertEquals(QrVerificationResultState.WAITING, vm.uiState.value.qrVerificationStatus?.state)
        vm.submitQrResponse()
        drainMain(vm) { it.qrVerificationStatus?.state == QrVerificationResultState.EXPIRED }
        assertEquals(QrVerificationResultState.EXPIRED, vm.uiState.value.qrVerificationStatus?.state)

        // Buat QR baru & verifikasi balasan sah -> SUCCESS, Store & Device Aktif, QR Used
        vm.generateQrRequest()
        drainMain(vm) { it.pendingQr?.pendingRequest?.requestId != renewedReq.pendingRequest.requestId }
        val freshReq = vm.uiState.value.pendingQr!!
        val validResponse = signResponse(
            kp,
            QrLicenseResponse(
                schemaVersion = "v1",
                responseId = "res-valid-2",
                requestId = freshReq.pendingRequest.requestId,
                challengeId = freshReq.pendingRequest.challengeId,
                productId = productId,
                tenantId = tenantId,
                deviceId = vm.uiState.value.currentDeviceId!!,
                licenseId = "lic-valid-2",
                planCode = PlanCode.BIASA,
                subscriptionStatus = SubscriptionStatus.ACTIVE,
                entitlements = setOf("POS_TRANSACTION"),
                issuedAtEpochMillis = now,
                validFromEpochMillis = now,
                validUntilEpochMillis = now + 30L * dayMillis,
                sequenceNumber = 1L,
                keyId = "k-test",
                signature = ByteArray(0)
            )
        )
        vm.onQrResponseScanned(QrPayloadSerializer.encodeResponseToWire(validResponse))
        vm.submitQrResponse()
        drainMain(vm) { it.currentScreen == T04Screen.LOGIN }
        assertEquals(QrVerificationResultState.SUCCESS, vm.uiState.value.qrVerificationStatus?.state)
        assertEquals("Aktivasi berhasil.", vm.uiState.value.qrVerificationStatus?.title)
        assertTrue(vm.uiState.value.isLastQrRequestUsed)
        assertEquals("Aktif", vm.uiState.value.storeActivationStatusLabel)
        assertEquals("Aktif", vm.uiState.value.deviceRegistrationStatusLabel)
    }

    @Test
    fun onboardingChoices_reuseActiveQr_singleUseDemoEnforced_andOpsiARequiresPinLogin() {
        val kp = generateTestKeyPair()
        val vm = T04ViewModel(
            dependenciesLoader = {
                DomainResult.Success(
                    buildDeps(
                        listOf(
                            TrustedPublicKeyEntry(
                                keyId = "k-test",
                                algorithm = EcdsaQrSignatureVerifier.SUPPORTED_ALGORITHM,
                                spkiPublicKeyBytes = kp.public.encoded
                            )
                        ),
                        "dev_onboarding_flow"
                    )
                )
            },
            ioDispatcher = Dispatchers.Unconfined
        )
        drainMain(vm) { it.currentScreen == T04Screen.ONBOARDING }
        vm.updateOnboardingStoreName("Toko Melati")
        vm.updateOnboardingOwnerName("Rina")
        vm.updateOnboardingWhatsapp("081234567890")
        vm.submitOnboarding()
        drainMain(vm) { it.currentScreen == T04Screen.OWNER_SETUP }

        vm.updateOwnerPin("123456")
        vm.updateOwnerConfirmPin("123456")
        vm.submitOwnerSetup()
        drainMain(vm) { it.currentScreen == T04Screen.DEVICE_ACTIVATION }

        assertTrue(vm.uiState.value.isOnboardingActivationMode)
        assertEquals(OnboardingActivationStep.CHOICE, vm.uiState.value.onboardingActivationStep)

        // Pilih Demo -> langsung menghasilkan QR ACTIVATE_TRIAL
        vm.startDemoTrialOnboarding()
        drainMain(vm) { it.pendingQr != null }
        assertEquals(OnboardingActivationStep.DEMO_QR, vm.uiState.value.onboardingActivationStep)
        val firstDemoQrId = vm.uiState.value.pendingQr!!.pendingRequest.requestId

        // Kembali ke pilihan lalu pilih Demo lagi -> pakai QR yang sama selama belum kedaluwarsa
        vm.backToOnboardingActivationChoice()
        assertEquals(OnboardingActivationStep.CHOICE, vm.uiState.value.onboardingActivationStep)
        vm.startDemoTrialOnboarding()
        drainMain(vm)
        assertEquals(firstDemoQrId, vm.uiState.value.pendingQr!!.pendingRequest.requestId)

        // Terapkan balasan Demo -> DEMO_SUCCESS (tanpa auto-session), lalu continueToLoginAfterDemo -> LOGIN
        val tenantId = vm.uiState.value.tenant!!.id
        val pendingDemo = vm.uiState.value.pendingQr!!.pendingRequest
        val demoRes = signResponse(
            kp,
            QrLicenseResponse(
                schemaVersion = "v1",
                responseId = "res-demo-opsi-a",
                requestId = pendingDemo.requestId,
                challengeId = pendingDemo.challengeId,
                productId = productId,
                tenantId = tenantId,
                deviceId = vm.uiState.value.currentDeviceId!!,
                licenseId = "lic-demo-opsi-a",
                planCode = PlanCode.PREMIUM,
                subscriptionStatus = SubscriptionStatus.DEMO,
                entitlements = setOf("POS_TRANSACTION", "CENTRAL_CATALOG"),
                catalogVersion = "test-catalog-v1",
                catalogAssetSha256 = "a".repeat(64),
                catalogKeyB64 = Base64.getEncoder().encodeToString(ByteArray(32) { 7 }),
                issuedAtEpochMillis = now,
                validFromEpochMillis = now,
                validUntilEpochMillis = now + 14L * dayMillis,
                sequenceNumber = 1L,
                keyId = "k-test",
                signature = ByteArray(0)
            )
        )
        vm.updateQrResponseInput(QrPayloadSerializer.encodeResponseToWire(demoRes))
        vm.submitQrResponse()
        drainMain(vm) { it.currentScreen == T04Screen.DEMO_SUCCESS }

        assertNull(vm.uiState.value.activeSession)
        assertTrue(vm.uiState.value.hasUsedDemo)
        assertFalse(vm.uiState.value.isOnboardingActivationMode)

        vm.continueToLoginAfterDemo()
        assertEquals(T04Screen.LOGIN, vm.uiState.value.currentScreen)
        assertNull(vm.uiState.value.activeSession)

        // Masuk dengan PIN OWNER -> LICENSE_STATUS
        vm.updateLoginPin("123456")
        vm.submitLogin()
        drainMain(vm) { it.currentScreen == T04Screen.LICENSE_STATUS }

        // Buka pengelolaan lisensi -> tidak bisa memilih / meminta Demo lagi
        vm.openDeviceActivationFromGate()
        assertEquals(T04Screen.DEVICE_ACTIVATION, vm.uiState.value.currentScreen)
        assertFalse(vm.uiState.value.isOnboardingActivationMode)
        vm.selectQrRequestType(QrRequestType.ACTIVATE_TRIAL)
        assertEquals(ErrorCode.PERMISSION_DENIED, vm.uiState.value.banner?.errorCode)
    }
}
