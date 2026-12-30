package com.sumberbarokah.posparfumrefill.platform.qr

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
import com.sumberbarokah.posparfumrefill.domain.license.PendingQrRequest
import com.sumberbarokah.posparfumrefill.domain.license.QrPayloadSerializer
import com.sumberbarokah.posparfumrefill.domain.license.QrRequestType
import com.sumberbarokah.posparfumrefill.domain.license.TrustedPublicKeyEntry
import com.sumberbarokah.posparfumrefill.domain.license.TrustedPublicKeyRegistry
import com.sumberbarokah.posparfumrefill.domain.license.VerifyAndApplyQrResponseUseCase
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.tenant.DeviceBindingStatus
import com.sumberbarokah.posparfumrefill.domain.tenant.RegisterTenantInput
import com.sumberbarokah.posparfumrefill.domain.tenant.RegisterTenantUseCase
import com.sumberbarokah.posparfumrefill.domain.tenant.UpdateStoreProfileUseCase
import com.sumberbarokah.posparfumrefill.domain.tenant.ValidateDeviceBindingUseCase
import com.sumberbarokah.posparfumrefill.platform.device.LocalInstallationFingerprintProvider
import com.sumberbarokah.posparfumrefill.platform.security.Pbkdf2PinHasher
import com.sumberbarokah.posparfumrefill.presentation.t04.T04AppContainer
import com.sumberbarokah.posparfumrefill.presentation.t04.T04Dependencies
import com.sumberbarokah.posparfumrefill.presentation.t04.T04Screen
import com.sumberbarokah.posparfumrefill.presentation.t04.T04ViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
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
import org.robolectric.annotation.Config
import java.security.KeyFactory
import java.security.spec.X509EncodedKeySpec

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DebugQrSimulatorIsolationTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var database: PosParfumDatabase
    private var now = 1_760_000_000_000L
    private val dayMillis = 24L * 60L * 60L * 1_000L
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

    private fun buildDeps(
        qrBridge: QrLicenseDebugBridge,
        folderName: String
    ): T04Dependencies {
        val clock = ClockProvider { now }
        val deviceProvider = LocalInstallationFingerprintProvider(tempFolder.newFolder(folderName))
        val tenantRepo = RoomTenantRepository(database)
        val licenseRepo = RoomLicenseRepository(database)
        val authorizer = SingleUseBootstrapAuthorizer()
        val authRepo = RoomAuthRepository(
            database = database,
            pinHasher = Pbkdf2PinHasher(),
            clockProvider = clock,
            bootstrapAuthorizer = authorizer
        )
        val trustedEntries = qrBridge.trustedPublicKeysForBuild()
        return T04Dependencies(
            productId = productId,
            hasTrustedPublicKey = trustedEntries.any { !it.revoked },
            clockProvider = { now },
            monotonicExpectedWallTimeProvider = { null },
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
                publicKeyRegistry = TrustedPublicKeyRegistry(trustedEntries),
                signatureVerifier = EcdsaQrSignatureVerifier(),
                licenseRepository = licenseRepo,
                clockProvider = clock,
                onVerifiedCatalogKeyMaterial = { _, _, _, _, _ -> DomainResult.Success(Unit) },
                allowLegacyPlaintextCatalogKey = true
            ),
            qrDebugBridge = qrBridge
        )
    }

    private fun drainMain(vm: T04ViewModel, condition: ((com.sumberbarokah.posparfumrefill.presentation.t04.T04UiState) -> Boolean)? = null) {
        val mainLooper = Shadows.shadowOf(Looper.getMainLooper())
        val deadline = System.currentTimeMillis() + 5_000L
        while (System.currentTimeMillis() < deadline) {
            mainLooper.idle()
            if (!vm.uiState.value.isSubmitting && (condition == null || condition(vm.uiState.value))) {
                mainLooper.idle()
                return
            }
            Thread.sleep(10)
        }
        mainLooper.idle()
    }

    @Test
    fun debugBridge_providesValidSpkiPublicKey_andSimulatesDemoThenBiasaAndPremiumRenewal() = runBlocking {
        val bridge = PlatformQrLicenseEnvironment.bridge
        assertTrue(bridge.isDebugSimulationAvailable)

        val keys = bridge.trustedPublicKeysForBuild()
        assertEquals(1, keys.size)
        val keyEntry = keys.single()
        assertEquals(EcdsaQrSignatureVerifier.SUPPORTED_ALGORITHM, keyEntry.algorithm)
        assertFalse(keyEntry.revoked)
        // Verifikasi format SPKI/X.509 valid
        val parsedPublicKey = KeyFactory.getInstance(EcdsaQrSignatureVerifier.KEY_ALGORITHM_EC)
            .generatePublic(X509EncodedKeySpec(keyEntry.spkiPublicKeyBytes))
        assertNotNull(parsedPublicKey)

        val deps = buildDeps(bridge, "dev_dbg_flow")
        val onboarded = (deps.registerTenantUseCase.execute(
            RegisterTenantInput("Parfum Nusantara", "Rina", "+6281234567890")
        ) as DomainResult.Success).data
        val tenantId = onboarded.tenant.id

        // 1. DEMO_14_DAYS melalui VerifyAndApplyQrResponseUseCase + RoomLicenseRepository
        val reqTrial = (deps.createQrLicenseRequestUseCase.execute(
            tenantId = tenantId,
            requestType = QrRequestType.ACTIVATE_TRIAL
        ) as DomainResult.Success).data
        val pendingTrial = PendingQrRequest.fromRequest(reqTrial)
        val wireTrial = bridge.simulateSignedResponseWire(
            pendingRequest = pendingTrial,
            currentSequence = reqTrial.currentSequence,
            option = SimulatedQrLicenseOption.DEMO_14_DAYS,
            nowEpochMillis = now
        )!!
        assertTrue(wireTrial.startsWith("POSQR-RES|v1|"))

        val trialApplied = deps.verifyAndApplyQrResponseUseCase.executeWire(
            wirePayload = wireTrial,
            pendingRequest = pendingTrial
        )
        assertTrue(trialApplied is DomainResult.Success)
        val trialState = (trialApplied as DomainResult.Success).data
        assertEquals(SubscriptionStatus.DEMO, trialState.subscriptionStatus)
        assertEquals(PlanCode.PREMIUM, trialState.planCode)
        assertEquals(1L, trialState.lastSequence)
        assertEquals(now + 14L * dayMillis, trialState.demoExpiresAtEpochMillis)
        assertTrue(deps.licenseRepository.isChallengeUsed(tenantId, reqTrial.challengeId))
        val bindingsAfterTrial = deps.tenantRepository.getDeviceBindings(tenantId)
        assertEquals(1, bindingsAfterTrial.size)
        assertEquals(DeviceBindingStatus.ACTIVE, bindingsAfterTrial.single().status)

        // 2. BIASA_30_DAYS (RENEW_LICENSE)
        now += 1_000L
        val reqBiasa = (deps.createQrLicenseRequestUseCase.execute(
            tenantId = tenantId,
            requestType = QrRequestType.RENEW_LICENSE
        ) as DomainResult.Success).data
        val pendingBiasa = PendingQrRequest.fromRequest(reqBiasa)
        val wireBiasa = bridge.simulateSignedResponseWire(
            pendingRequest = pendingBiasa,
            currentSequence = reqBiasa.currentSequence,
            option = SimulatedQrLicenseOption.BIASA_30_DAYS,
            nowEpochMillis = now
        )!!
        val biasaApplied = deps.verifyAndApplyQrResponseUseCase.executeWire(
            wirePayload = wireBiasa,
            pendingRequest = pendingBiasa
        )
        assertTrue(biasaApplied is DomainResult.Success)
        val biasaState = (biasaApplied as DomainResult.Success).data
        assertEquals(SubscriptionStatus.ACTIVE, biasaState.subscriptionStatus)
        assertEquals(PlanCode.BIASA, biasaState.planCode)
        assertEquals(2L, biasaState.lastSequence)
        assertEquals(now + 30L * dayMillis, biasaState.paidPeriodExpiresAtEpochMillis)

        // 3. PREMIUM_30_DAYS (RENEW_LICENSE)
        now += 1_000L
        val reqPremium = (deps.createQrLicenseRequestUseCase.execute(
            tenantId = tenantId,
            requestType = QrRequestType.RENEW_LICENSE
        ) as DomainResult.Success).data
        val pendingPremium = PendingQrRequest.fromRequest(reqPremium)
        val wirePremium = bridge.simulateSignedResponseWire(
            pendingRequest = pendingPremium,
            currentSequence = reqPremium.currentSequence,
            option = SimulatedQrLicenseOption.PREMIUM_30_DAYS,
            nowEpochMillis = now
        )!!
        val premiumApplied = deps.verifyAndApplyQrResponseUseCase.executeWire(
            wirePayload = wirePremium,
            pendingRequest = pendingPremium
        )
        assertTrue(premiumApplied is DomainResult.Success)
        val premiumState = (premiumApplied as DomainResult.Success).data
        assertEquals(SubscriptionStatus.ACTIVE, premiumState.subscriptionStatus)
        assertEquals(PlanCode.PREMIUM, premiumState.planCode)
        assertEquals(3L, premiumState.lastSequence)
    }

    @Test
    fun debugSimulatedResponse_rejectsTamperedPayloadSignatureExpiredReplayAndMismatch_withoutMutatingDb() = runBlocking {
        val bridge = PlatformQrLicenseEnvironment.bridge
        val deps = buildDeps(bridge, "dev_dbg_security")
        val onboarded = (deps.registerTenantUseCase.execute(
            RegisterTenantInput("Parfum Aman", "Budi", "081298765432")
        ) as DomainResult.Success).data
        val tenantId = onboarded.tenant.id

        val req = (deps.createQrLicenseRequestUseCase.execute(
            tenantId = tenantId,
            requestType = QrRequestType.ACTIVATE_TRIAL
        ) as DomainResult.Success).data
        val pending = PendingQrRequest.fromRequest(req)
        val validWire = bridge.simulateSignedResponseWire(
            pendingRequest = pending,
            currentSequence = req.currentSequence,
            option = SimulatedQrLicenseOption.DEMO_14_DAYS,
            nowEpochMillis = now
        )!!

        // A. Tampered payload body
        val parts = validWire.split('|')
        assertEquals(4, parts.size)
        val tamperedPayloadChars = parts[2].toCharArray()
        tamperedPayloadChars[tamperedPayloadChars.size / 2] =
            if (tamperedPayloadChars[tamperedPayloadChars.size / 2] == 'A') 'B' else 'A'
        val tamperedPayloadWire = listOf(parts[0], parts[1], String(tamperedPayloadChars), parts[3]).joinToString("|")
        val payloadTamperResult = deps.verifyAndApplyQrResponseUseCase.executeWire(tamperedPayloadWire, pending)
        assertTrue(payloadTamperResult is DomainResult.Failure)
        assertNull(deps.licenseRepository.getLicenseState(tenantId))
        assertTrue(deps.tenantRepository.getDeviceBindings(tenantId).isEmpty())

        // B. Tampered signature
        val tamperedSigChars = parts[3].toCharArray()
        tamperedSigChars[0] = if (tamperedSigChars[0] == 'A') 'B' else 'A'
        val tamperedSigWire = listOf(parts[0], parts[1], parts[2], String(tamperedSigChars)).joinToString("|")
        val sigTamperResult = deps.verifyAndApplyQrResponseUseCase.executeWire(tamperedSigWire, pending)
        assertTrue(sigTamperResult is DomainResult.Failure)
        assertEquals(ErrorCode.QR_SIGNATURE_INVALID, (sigTamperResult as DomainResult.Failure).code)
        assertNull(deps.licenseRepository.getLicenseState(tenantId))

        // C. Mismatched product / tenant / device binding
        val wrongProductPending = pending.copy(productId = "produk-lain")
        val pendingProductMismatchResult = deps.verifyAndApplyQrResponseUseCase.executeWire(validWire, wrongProductPending)
        assertEquals(ErrorCode.QR_BINDING_MISMATCH, (pendingProductMismatchResult as DomainResult.Failure).code)
        assertNull(deps.licenseRepository.getLicenseState(tenantId))
        assertTrue(deps.tenantRepository.getDeviceBindings(tenantId).isEmpty())

        val otherAppProductUseCase = VerifyAndApplyQrResponseUseCase(
            expectedProductId = "pos-parfum-produk-lain",
            publicKeyRegistry = TrustedPublicKeyRegistry(bridge.trustedPublicKeysForBuild()),
            signatureVerifier = EcdsaQrSignatureVerifier(),
            licenseRepository = deps.licenseRepository,
            clockProvider = { now },
            allowLegacyPlaintextCatalogKey = true
        )
        val expectedProductMismatchResult = otherAppProductUseCase.executeWire(validWire, pending)
        assertEquals(ErrorCode.QR_BINDING_MISMATCH, (expectedProductMismatchResult as DomainResult.Failure).code)
        assertNull(deps.licenseRepository.getLicenseState(tenantId))
        assertTrue(deps.tenantRepository.getDeviceBindings(tenantId).isEmpty())

        val wrongTenantPending = pending.copy(tenantId = TenantId("tenant-lain"))
        val tenantMismatchResult = deps.verifyAndApplyQrResponseUseCase.executeWire(validWire, wrongTenantPending)
        assertEquals(ErrorCode.QR_BINDING_MISMATCH, (tenantMismatchResult as DomainResult.Failure).code)
        assertNull(deps.licenseRepository.getLicenseState(tenantId))
        assertTrue(deps.tenantRepository.getDeviceBindings(tenantId).isEmpty())

        val wrongDevicePending = pending.copy(deviceId = DeviceId("device-lain"))
        val deviceMismatchResult = deps.verifyAndApplyQrResponseUseCase.executeWire(validWire, wrongDevicePending)
        assertEquals(ErrorCode.QR_BINDING_MISMATCH, (deviceMismatchResult as DomainResult.Failure).code)
        assertNull(deps.licenseRepository.getLicenseState(tenantId))
        assertTrue(deps.tenantRepository.getDeviceBindings(tenantId).isEmpty())

        // D. Expired challenge (> 10 minutes)
        val savedNow = now
        now += 11L * 60L * 1_000L
        val expiredResult = deps.verifyAndApplyQrResponseUseCase.executeWire(validWire, pending)
        assertEquals(ErrorCode.QR_EXPIRED, (expiredResult as DomainResult.Failure).code)
        assertNull(deps.licenseRepository.getLicenseState(tenantId))
        now = savedNow

        // E. Apply valid once, then reject replay
        val validApply = deps.verifyAndApplyQrResponseUseCase.executeWire(validWire, pending)
        assertTrue(validApply is DomainResult.Success)
        val replayResult = deps.verifyAndApplyQrResponseUseCase.executeWire(validWire, pending)
        assertEquals(ErrorCode.QR_REPLAY, (replayResult as DomainResult.Failure).code)
        assertEquals(1L, deps.licenseRepository.getLicenseState(tenantId)?.lastSequence)
    }

    @Test
    fun releaseFailClosed_emptyTrustedPublicKeyRegistryRejectsDebugSignedQr_withoutMutatingDb() = runBlocking {
        // Simulasi konfigurasi RELEASE: trustedPublicKeysForBuild() = emptyList(), isDebugSimulationAvailable = false
        val releaseEquivalentBridge = object : QrLicenseDebugBridge {
            override val isDebugSimulationAvailable: Boolean = false
            override fun trustedPublicKeysForBuild(): List<TrustedPublicKeyEntry> = emptyList()
            override fun simulateSignedResponseWire(
                pendingRequest: PendingQrRequest,
                currentSequence: Long,
                option: SimulatedQrLicenseOption,
                nowEpochMillis: Long
            ): String? = null
        }

        val releaseDeps = buildDeps(releaseEquivalentBridge, "dev_rel_failclosed")
        assertFalse(releaseDeps.hasTrustedPublicKey)
        assertFalse(releaseDeps.qrDebugBridge?.isDebugSimulationAvailable == true)

        val onboarded = (releaseDeps.registerTenantUseCase.execute(
            RegisterTenantInput("Toko Rilis", "Andi", "+6281111122233")
        ) as DomainResult.Success).data
        val tenantId = onboarded.tenant.id

        val req = (releaseDeps.createQrLicenseRequestUseCase.execute(
            tenantId = tenantId,
            requestType = QrRequestType.ACTIVATE_TRIAL
        ) as DomainResult.Success).data
        val pending = PendingQrRequest.fromRequest(req)

        // Bahkan jika seseorang menyuntikkan payload POSQR-RES|v1|... yang ditandatangani DEBUG,
        // build RELEASE harus menolaknya (fail-closed) karena registry kosong!
        val debugSignedWire = PlatformQrLicenseEnvironment.bridge.simulateSignedResponseWire(
            pendingRequest = pending,
            currentSequence = req.currentSequence,
            option = SimulatedQrLicenseOption.PREMIUM_30_DAYS,
            nowEpochMillis = now
        )!!

        val result = releaseDeps.verifyAndApplyQrResponseUseCase.executeWire(debugSignedWire, pending)
        assertTrue(result is DomainResult.Failure)
        assertEquals(ErrorCode.QR_SIGNATURE_INVALID, (result as DomainResult.Failure).code)
        assertNull(releaseDeps.licenseRepository.getLicenseState(tenantId))
        assertTrue(releaseDeps.tenantRepository.getDeviceBindings(tenantId).isEmpty())
    }

    @Test
    fun viewModel_debugSimulatorActivatesTrialAndUnlocksLogin_whileDisabledBridgeIsInert() {
        // 1. DEBUG mode: full flow dengan T04ViewModel + Room + PlatformQrLicenseEnvironment.bridge
        val debugVm = T04ViewModel(
            dependenciesLoader = {
                DomainResult.Success(buildDeps(PlatformQrLicenseEnvironment.bridge, "dev_vm_dbg"))
            },
            ioDispatcher = Dispatchers.Unconfined
        )
        drainMain(debugVm) { it.currentScreen == T04Screen.ONBOARDING }
        assertTrue(debugVm.uiState.value.isDebugSimulationAvailable)
        assertTrue(debugVm.uiState.value.hasTrustedPublicKey)

        debugVm.updateOnboardingStoreName("Parfum Simulasi")
        debugVm.updateOnboardingOwnerName("Dewi")
        debugVm.updateOnboardingWhatsapp("+6281230004455")
        debugVm.submitOnboarding()
        drainMain(debugVm) { it.currentScreen == T04Screen.OWNER_SETUP }

        debugVm.updateOwnerPin("654321")
        debugVm.updateOwnerConfirmPin("654321")
        debugVm.submitOwnerSetup()
        drainMain(debugVm) { it.currentScreen == T04Screen.DEVICE_ACTIVATION }

        debugVm.selectQrRequestType(QrRequestType.ACTIVATE_TRIAL)
        debugVm.generateQrRequest()
        drainMain(debugVm) { it.pendingQr != null }

        debugVm.selectDebugSimulationOption(SimulatedQrLicenseOption.DEMO_14_DAYS)
        debugVm.simulateDebugQrResponse()
        drainMain(debugVm) { it.currentScreen == T04Screen.DEMO_SUCCESS }

        assertEquals(T04Screen.DEMO_SUCCESS, debugVm.uiState.value.currentScreen)
        assertNull(debugVm.uiState.value.activeSession)
        assertTrue(debugVm.uiState.value.canNavigateToLogin)
        assertTrue(debugVm.uiState.value.banner?.message?.contains("SIMULASI DEBUG") == true)

        debugVm.continueToLoginAfterDemo()
        assertEquals(T04Screen.LOGIN, debugVm.uiState.value.currentScreen)

        debugVm.updateLoginPin("654321")
        debugVm.submitLogin()
        drainMain(debugVm) { it.currentScreen == T04Screen.LICENSE_STATUS }

        val summary = debugVm.uiState.value.licenseSummary!!
        assertEquals(SubscriptionStatus.DEMO, summary.status)
        assertEquals(PlanCode.PREMIUM, summary.planCode)
        assertTrue(summary.isDemoActive)
        assertTrue(summary.isTransactionAllowed)

        // 2. RELEASE-equivalent bridge: simulator nonaktif dan tidak memutasi status perangkat
        val disabledBridge = object : QrLicenseDebugBridge {
            override val isDebugSimulationAvailable: Boolean = false
            override fun trustedPublicKeysForBuild(): List<TrustedPublicKeyEntry> = emptyList()
            override fun simulateSignedResponseWire(
                pendingRequest: PendingQrRequest,
                currentSequence: Long,
                option: SimulatedQrLicenseOption,
                nowEpochMillis: Long
            ): String? = null
        }
        val releaseVm = T04ViewModel(
            dependenciesLoader = {
                DomainResult.Success(buildDeps(disabledBridge, "dev_vm_rel"))
            },
            ioDispatcher = Dispatchers.Unconfined
        )
        drainMain(releaseVm) { it.currentScreen == T04Screen.DEVICE_ACTIVATION || it.currentScreen == T04Screen.ONBOARDING }
        assertFalse(releaseVm.uiState.value.isDebugSimulationAvailable)
        assertFalse(releaseVm.uiState.value.hasTrustedPublicKey)
    }
}
