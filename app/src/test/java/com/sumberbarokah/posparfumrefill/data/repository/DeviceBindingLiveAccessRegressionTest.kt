package com.sumberbarokah.posparfumrefill.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.DeviceBindingEntity
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.LockoutPolicy
import com.sumberbarokah.posparfumrefill.domain.auth.SingleUseBootstrapAuthorizer
import com.sumberbarokah.posparfumrefill.domain.auth.VerifiedAuthContext
import com.sumberbarokah.posparfumrefill.domain.customer.CreateCustomerInput
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerStatusFilter
import com.sumberbarokah.posparfumrefill.domain.customer.SetCustomerActiveInput
import com.sumberbarokah.posparfumrefill.domain.customer.UpdateCustomerInput
import com.sumberbarokah.posparfumrefill.domain.license.CreateQrLicenseRequestUseCase
import com.sumberbarokah.posparfumrefill.domain.license.LicensePolicyEvaluator
import com.sumberbarokah.posparfumrefill.domain.license.PendingQrRequest
import com.sumberbarokah.posparfumrefill.domain.license.QrRequestType
import com.sumberbarokah.posparfumrefill.domain.license.TrustedPublicKeyRegistry
import com.sumberbarokah.posparfumrefill.domain.license.VerifyAndApplyQrResponseUseCase
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.domain.tenant.RegisterTenantInput
import com.sumberbarokah.posparfumrefill.domain.tenant.RegisterTenantUseCase
import com.sumberbarokah.posparfumrefill.domain.tenant.ValidateDeviceBindingUseCase
import com.sumberbarokah.posparfumrefill.platform.device.LocalInstallationFingerprintProvider
import com.sumberbarokah.posparfumrefill.platform.qr.EcdsaQrSignatureVerifier
import com.sumberbarokah.posparfumrefill.platform.qr.PlatformQrLicenseEnvironment
import com.sumberbarokah.posparfumrefill.platform.qr.SimulatedQrLicenseOption
import com.sumberbarokah.posparfumrefill.platform.security.Pbkdf2PinHasher
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Regression test end-to-end T04 -> LiveAccessGuard -> T16 menggunakan
 * LocalInstallationFingerprintProvider asli (deviceId = "dev-<16 hex>",
 * deviceFingerprint = SHA-256 penuh 64 hex) dan alur Demo QR onboarding.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DeviceBindingLiveAccessRegressionTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var database: PosParfumDatabase
    private lateinit var tenantRepo: RoomTenantRepository
    private lateinit var licenseRepo: RoomLicenseRepository
    private lateinit var authorizer: SingleUseBootstrapAuthorizer
    private lateinit var authRepo: RoomAuthRepository
    private lateinit var customerRepo: RoomCustomerRepository

    private var now = 1_767_500_000_000L
    private val clock = ClockProvider { now }
    private val productId = "pos-parfum-refill"

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PosParfumDatabase::class.java)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .allowMainThreadQueries()
            .build()
        tenantRepo = RoomTenantRepository(database)
        licenseRepo = RoomLicenseRepository(database)
        authorizer = SingleUseBootstrapAuthorizer()
        authRepo = RoomAuthRepository(
            database = database,
            pinHasher = Pbkdf2PinHasher(),
            clockProvider = clock,
            lockoutPolicy = LockoutPolicy(),
            bootstrapAuthorizer = authorizer
        )
        customerRepo = RoomCustomerRepository(
            database = database,
            clockProvider = clock
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    private suspend fun onboardOwnerAndActivateDemo(
        storeName: String,
        deviceProvider: LocalInstallationFingerprintProvider
    ): Triple<TenantId, UserId, SessionContext> {
        val reg = (RegisterTenantUseCase(tenantRepo, clock).execute(
            RegisterTenantInput(
                storeName = storeName,
                ownerName = "Pemilik $storeName",
                whatsapp = "+6281234567890"
            )
        ) as DomainResult.Success).data
        val tenantId = reg.tenant.id

        val owner = (authRepo.createInitialOwnerAccountAtomic(tenantId, "Pemilik $storeName") as DomainResult.Success).data
        val proof = authorizer.issueProof(tenantId, owner.id, now + 60_000L)
        assertTrue(authRepo.bootstrapOwnerCredential(proof, "123456".toCharArray()) is DomainResult.Success)

        val bridge = PlatformQrLicenseEnvironment.bridge
        val req = (CreateQrLicenseRequestUseCase(
            productId = productId,
            licenseRepository = licenseRepo,
            deviceFingerprintProvider = deviceProvider,
            clockProvider = clock
        ).execute(
            tenantId = tenantId,
            requestType = QrRequestType.ACTIVATE_TRIAL
        ) as DomainResult.Success).data
        val pending = PendingQrRequest.fromRequest(req)

        val wire = checkNotNull(
            bridge.simulateSignedResponseWire(
                pendingRequest = pending,
                currentSequence = 0L,
                option = SimulatedQrLicenseOption.DEMO_14_DAYS,
                nowEpochMillis = now
            )
        )

        val applyRes = VerifyAndApplyQrResponseUseCase(
            expectedProductId = productId,
            publicKeyRegistry = TrustedPublicKeyRegistry(bridge.trustedPublicKeysForBuild()),
            signatureVerifier = EcdsaQrSignatureVerifier(),
            licenseRepository = licenseRepo,
            clockProvider = clock,
            onVerifiedCatalogKeyMaterial = { _, _, _, _, _ -> DomainResult.Success(Unit) },
            allowLegacyPlaintextCatalogKey = true
        ).executeWire(
            wirePayload = wire,
            pendingRequest = pending,
            actorUserId = owner.id
        )
        assertTrue("Demo QR activation must succeed: $applyRes", applyRes is DomainResult.Success)

        // Verify device binding matches full SHA-256 fingerprint
        val bindingCheck = ValidateDeviceBindingUseCase(tenantRepo, deviceProvider).execute(tenantId)
        assertTrue("Active binding must match current device fingerprint: $bindingCheck", bindingCheck is DomainResult.Success)

        val licenseState = licenseRepo.getLicenseState(tenantId)!!
        val eval = LicensePolicyEvaluator.evaluate(licenseState, now)
        val snapshot = LicensePolicyEvaluator.toSessionSnapshot(eval, licenseState.lastVerifiedAtEpochMillis)

        val session = (authRepo.authenticate(
            userId = owner.id,
            pin = "123456".toCharArray(),
            context = VerifiedAuthContext(
                tenantId = tenantId,
                deviceId = deviceProvider.currentDeviceId(),
                licenseState = snapshot,
                deviceFingerprint = deviceProvider.currentDeviceFingerprint()
            )
        ) as DomainResult.Success).data

        assertEquals(deviceProvider.currentDeviceId(), session.deviceId)
        assertEquals(deviceProvider.currentDeviceFingerprint(), session.deviceFingerprint)
        assertTrue(session.deviceId.value.startsWith("dev-"))
        assertEquals(64, session.deviceFingerprint!!.length)

        return Triple(tenantId, owner.id, session)
    }

    @Test
    fun demoOnboarding_realFingerprintBinding_allowsFullCustomerCrud() = runBlocking {
        val deviceProvider = LocalInstallationFingerprintProvider(tempFolder.newFolder("dev_demo"))
        val (_, _, session) = onboardOwnerAndActivateDemo("Toko Demo Aroma", deviceProvider)

        // Create
        val created = customerRepo.createCustomer(
            session,
            CreateCustomerInput(name = "Sari Melati", phone = "0812-3333-4444", address = "Jl. Kenanga 10")
        )
        assertTrue("Create customer must succeed on valid bound device: $created", created is DomainResult.Success)
        val customer = (created as DomainResult.Success).data
        assertEquals("CST000001", customer.memberNumber)

        // Search
        val searched = customerRepo.searchCustomers(session, "sari", CustomerStatusFilter.ACTIVE_ONLY)
        assertTrue(searched is DomainResult.Success)
        assertEquals(1, (searched as DomainResult.Success).data.size)

        // Update
        val updated = customerRepo.updateCustomer(
            session,
            UpdateCustomerInput(
                customerId = customer.id,
                name = "Sari Melati Putri",
                phone = "0812-3333-4444",
                address = "Jl. Kenanga 20",
                whatsappMarketingConsent = true
            )
        )
        assertTrue(updated is DomainResult.Success)
        assertEquals("Sari Melati Putri", (updated as DomainResult.Success).data.name)

        // Deactivate
        val deactivated = customerRepo.setCustomerActive(
            session,
            SetCustomerActiveInput(customerId = customer.id, isActive = false, reason = "Uji nonaktif")
        )
        assertTrue(deactivated is DomainResult.Success)
        assertFalse((deactivated as DomainResult.Success).data.isActive)

        val activeList = (customerRepo.searchCustomers(session, "", CustomerStatusFilter.ACTIVE_ONLY) as DomainResult.Success).data
        assertTrue(activeList.isEmpty())

        // Reactivate
        val reactivated = customerRepo.setCustomerActive(
            session,
            SetCustomerActiveInput(customerId = customer.id, isActive = true, reason = "Uji aktif kembali")
        )
        assertTrue(reactivated is DomainResult.Success)
        assertTrue((reactivated as DomainResult.Success).data.isActive)
    }

    @Test
    fun mismatchedFingerprint_andMissingFingerprintOnSession_areDeniedFailClosed() = runBlocking {
        val authorizedDevice = LocalInstallationFingerprintProvider(tempFolder.newFolder("dev_auth"))
        val otherDevice = LocalInstallationFingerprintProvider(tempFolder.newFolder("dev_other"))
        val (tenantId, _, authorizedSession) = onboardOwnerAndActivateDemo("Toko Utama", authorizedDevice)

        // 1. Different device fingerprint (e.g. database restored to another device)
        val otherBindingCheck = ValidateDeviceBindingUseCase(tenantRepo, otherDevice).execute(tenantId)
        assertTrue(otherBindingCheck is DomainResult.Failure)
        assertEquals(ErrorCode.QR_BINDING_MISMATCH, (otherBindingCheck as DomainResult.Failure).code)

        val otherSession = authorizedSession.copy(
            deviceId = otherDevice.currentDeviceId(),
            deviceFingerprint = otherDevice.currentDeviceFingerprint()
        )
        val deniedCreate = customerRepo.createCustomer(otherSession, CreateCustomerInput(name = "Penyusup"))
        assertTrue(deniedCreate is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (deniedCreate as DomainResult.Failure).code)
        assertEquals(
            "Perangkat ini tidak memiliki binding aktif untuk mengakses data toko.",
            (deniedCreate as DomainResult.Failure).safeMessage
        )

        // 2. Session without full deviceFingerprint holding only truncated "dev-<16>" ID stays fail-closed
        val missingFpSession = authorizedSession.copy(deviceFingerprint = null)
        val deniedMissingFp = customerRepo.createCustomer(missingFpSession, CreateCustomerInput(name = "Tanpa FP"))
        assertTrue(deniedMissingFp is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (deniedMissingFp as DomainResult.Failure).code)
    }

    @Test
    fun revokedOrReplacedOrMultipleActiveBindings_rejectCustomerCreation() = runBlocking {
        val deviceProvider = LocalInstallationFingerprintProvider(tempFolder.newFolder("dev_revoked"))
        val (tenantId, _, session) = onboardOwnerAndActivateDemo("Toko Revoked", deviceProvider)

        // Revoke active binding
        database.onboardingLicenseDao().deactivateAllActiveBindings(
            tenantId = tenantId.value,
            newStatus = "REVOKED",
            revokedAt = now + 1_000L
        )
        val revokedCreate = customerRepo.createCustomer(session, CreateCustomerInput(name = "Gagal Revoked"))
        assertTrue(revokedCreate is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (revokedCreate as DomainResult.Failure).code)

        // Replaced status
        database.onboardingLicenseDao().insertDeviceBinding(
            DeviceBindingEntity("db-replaced", tenantId.value, deviceProvider.currentDeviceFingerprint(), "REPLACED", now, now + 2_000L, "AUTH-OLD", now)
        )
        val replacedCreate = customerRepo.createCustomer(session, CreateCustomerInput(name = "Gagal Replaced"))
        assertTrue(replacedCreate is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (replacedCreate as DomainResult.Failure).code)

        // Multiple ACTIVE bindings conflict (violates single active device rule)
        database.onboardingLicenseDao().insertDeviceBinding(
            DeviceBindingEntity("db-active-1", tenantId.value, deviceProvider.currentDeviceFingerprint(), "ACTIVE", now, null, "AUTH-1", now)
        )
        database.onboardingLicenseDao().insertDeviceBinding(
            DeviceBindingEntity("db-active-2", tenantId.value, "f".repeat(64), "ACTIVE", now, null, "AUTH-2", now)
        )
        val conflictCreate = customerRepo.createCustomer(session, CreateCustomerInput(name = "Gagal Conflict"))
        assertTrue(conflictCreate is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (conflictCreate as DomainResult.Failure).code)
    }

    @Test
    fun unactivatedDevice_withoutAnyBinding_rejectedAtBindingValidation_andTenantIsolationEnforced() = runBlocking {
        val deviceA = LocalInstallationFingerprintProvider(tempFolder.newFolder("dev_iso_a"))
        val deviceB = LocalInstallationFingerprintProvider(tempFolder.newFolder("dev_iso_b"))

        // Tenant with NO binding at all cannot pass ValidateDeviceBindingUseCase
        val unactivated = (RegisterTenantUseCase(tenantRepo, clock).execute(
            RegisterTenantInput(
                storeName = "Toko Belum Aktif",
                ownerName = "Owner",
                whatsapp = "+6281234567891"
            )
        ) as DomainResult.Success).data
        val bindingCheck = ValidateDeviceBindingUseCase(tenantRepo, deviceA).execute(unactivated.tenant.id)
        assertTrue(bindingCheck is DomainResult.Failure)
        assertEquals(ErrorCode.QR_BINDING_MISMATCH, (bindingCheck as DomainResult.Failure).code)

        // Tenant A and Tenant B isolation check with real fingerprints
        val (_, _, sessionA) = onboardOwnerAndActivateDemo("Toko Alpha", deviceA)
        val (_, _, sessionB) = onboardOwnerAndActivateDemo("Toko Beta", deviceB)

        val custB = (customerRepo.createCustomer(sessionB, CreateCustomerInput(name = "Pelanggan Beta")) as DomainResult.Success).data
        val listA = (customerRepo.searchCustomers(sessionA, "Beta", CustomerStatusFilter.ALL) as DomainResult.Success).data
        assertTrue(listA.isEmpty())

        val detailA = customerRepo.getCustomerDetail(sessionA, custB.id)
        assertTrue(detailA is DomainResult.Failure)
        assertEquals(ErrorCode.CUSTOMER_NOT_FOUND, (detailA as DomainResult.Failure).code)

        // Using Tenant A session with Device B fingerprint is rejected
        val crossDeviceSession = sessionA.copy(
            deviceId = deviceB.currentDeviceId(),
            deviceFingerprint = deviceB.currentDeviceFingerprint()
        )
        val deniedCrossDevice = customerRepo.createCustomer(crossDeviceSession, CreateCustomerInput(name = "Cross Device"))
        assertTrue(deniedCrossDevice is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (deniedCrossDevice as DomainResult.Failure).code)
    }
}
