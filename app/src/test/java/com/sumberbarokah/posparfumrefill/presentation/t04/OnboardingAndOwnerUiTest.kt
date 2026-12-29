package com.sumberbarokah.posparfumrefill.presentation.t04

import android.content.Context
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewModelScope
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
import com.sumberbarokah.posparfumrefill.domain.license.TrustedPublicKeyRegistry
import com.sumberbarokah.posparfumrefill.domain.license.VerifyAndApplyQrResponseUseCase
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.tenant.RegisterTenantUseCase
import com.sumberbarokah.posparfumrefill.domain.tenant.UpdateStoreProfileUseCase
import com.sumberbarokah.posparfumrefill.domain.tenant.ValidateDeviceBindingUseCase
import com.sumberbarokah.posparfumrefill.platform.device.LocalInstallationFingerprintProvider
import com.sumberbarokah.posparfumrefill.platform.qr.EcdsaQrSignatureVerifier
import com.sumberbarokah.posparfumrefill.platform.security.Pbkdf2PinHasher
import com.sumberbarokah.posparfumrefill.presentation.theme.PosParfumTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OnboardingAndOwnerUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var database: PosParfumDatabase
    private lateinit var viewModelStore: ViewModelStore
    private val activeVms = mutableListOf<T04ViewModel>()
    private var mountContent by mutableStateOf(true)
    private var contentMounted = false
    private val now = 1_760_000_000_000L

    @Before
    fun setUp() {
        viewModelStore = ViewModelStore()
        mountContent = true
        contentMounted = false
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PosParfumDatabase::class.java)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        try {
            if (contentMounted) {
                composeRule.runOnIdle { mountContent = false }
                composeRule.waitForIdle()
                contentMounted = false
            }
            val scopeJobs = activeVms.mapNotNull { it.viewModelScope.coroutineContext[Job] }
            if (::viewModelStore.isInitialized) {
                viewModelStore.clear()
            }
            val deadline = System.currentTimeMillis() + 5_000L
            while (scopeJobs.any { !it.isCompleted }) {
                drainLooper()
                if (System.currentTimeMillis() >= deadline) {
                    throw IllegalStateException("Timed out waiting for T04ViewModel jobs to complete.")
                }
                Thread.yield()
            }
            drainLooper()
        } finally {
            activeVms.clear()
            if (::database.isInitialized) {
                database.close()
            }
        }
    }

    private fun drainLooper() {
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    private fun buildDeps(deviceFolderName: String = "dev_ui"): T04Dependencies {
        val clock = ClockProvider { now }
        val deviceDir = java.io.File(tempFolder.root, deviceFolderName).apply { mkdirs() }
        val deviceProvider = LocalInstallationFingerprintProvider(deviceDir)
        val tenantRepo = RoomTenantRepository(database)
        val licenseRepo = RoomLicenseRepository(database)
        val authorizer = SingleUseBootstrapAuthorizer()
        val authRepo = RoomAuthRepository(
            database = database,
            pinHasher = Pbkdf2PinHasher(),
            clockProvider = clock,
            bootstrapAuthorizer = authorizer
        )
        return T04Dependencies(
            productId = T04AppContainer.DEFAULT_PRODUCT_ID,
            hasTrustedPublicKey = false,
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
            createQrLicenseRequestUseCase = CreateQrLicenseRequestUseCase(
                T04AppContainer.DEFAULT_PRODUCT_ID,
                licenseRepo,
                deviceProvider,
                clock
            ),
            verifyAndApplyQrResponseUseCase = VerifyAndApplyQrResponseUseCase(
                expectedProductId = T04AppContainer.DEFAULT_PRODUCT_ID,
                publicKeyRegistry = TrustedPublicKeyRegistry(emptyList()),
                signatureVerifier = EcdsaQrSignatureVerifier(),
                licenseRepository = licenseRepo,
                clockProvider = clock
            )
        )
    }

    private fun createVm(key: String, deviceFolderName: String = "dev_ui"): T04ViewModel {
        val deps = buildDeps(deviceFolderName)
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return T04ViewModel(
                    dependenciesLoader = { DomainResult.Success(deps) },
                    ioDispatcher = Dispatchers.Unconfined
                ) as T
            }
        }
        return ViewModelProvider(viewModelStore, factory)[key, T04ViewModel::class.java]
            .also { activeVms.add(it) }
    }

    private fun countTenantsInDb(): Int {
        database.openHelper.readableDatabase.query("SELECT COUNT(*) FROM tenant").use { cursor ->
            return if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
    }

    @Test
    fun step1_showsAllSevenFieldsImmediatelyWithoutAccordion_andScrollsWhenHeightConstrained() {
        val vm = createVm("vm_step1")
        composeRule.waitUntil(5_000) {
            drainLooper()
            vm.uiState.value.currentScreen == T04Screen.ONBOARDING
        }

        contentMounted = true
        composeRule.setContent {
            if (mountContent) {
                PosParfumTheme {
                    // Simulate compact viewport height when Android soft keyboard is open
                    Box(modifier = Modifier.width(360.dp).height(380.dp)) {
                        T04RootScreen(viewModel = vm)
                    }
                }
            }
        }
        composeRule.waitForIdle()

        // No accordion / toggle / "Isi" button hiding receipt fields
        composeRule.onAllNodesWithTag("onboarding_receipt_section_toggle").assertCountEquals(0)

        // All 7 fields exist and remain accessible via scrolling in compact keyboard height
        val allFieldTags = listOf(
            "onboarding_store_name_input",
            "onboarding_owner_name_input",
            "onboarding_whatsapp_input",
            "onboarding_address_input",
            "onboarding_receipt_name_input",
            "onboarding_store_phone_input",
            "onboarding_store_whatsapp_input"
        )
        allFieldTags.forEach { tag ->
            composeRule.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
        }

        // Focus a receipt field and verify other fields are still present (not hidden dynamically)
        composeRule.onNodeWithTag("onboarding_store_whatsapp_input").performScrollTo().performClick()
        composeRule.waitForIdle()
        allFieldTags.forEach { tag ->
            composeRule.onAllNodesWithTag(tag).assertCountEquals(1)
        }

        // Submit button stays reachable via scrolling when height is constrained
        composeRule.onNodeWithTag("onboarding_submit_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun step1ToStep2_persistsResumesWithoutDuplicate_prefillsOwner_togglesPin_andValidatesPin() {
        val vm1 = createVm("vm_flow_1", "dev_flow_1")
        composeRule.waitUntil(5_000) {
            drainLooper()
            vm1.uiState.value.currentScreen == T04Screen.ONBOARDING
        }

        contentMounted = true
        composeRule.setContent {
            if (mountContent) {
                PosParfumTheme {
                    T04RootScreen(viewModel = vm1)
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("onboarding_store_name_input").performScrollTo().performTextInput("Parfum Harum")
        composeRule.onNodeWithTag("onboarding_owner_name_input").performScrollTo().performTextInput("Budi Santoso")
        composeRule.onNodeWithTag("onboarding_whatsapp_input").performScrollTo().performTextInput("+6281234567890")
        composeRule.onNodeWithTag("onboarding_address_input").performScrollTo().performTextInput("Jl. Melati No. 10")
        composeRule.onNodeWithTag("onboarding_receipt_name_input").performScrollTo().performTextInput("Harum Struk")
        composeRule.onNodeWithTag("onboarding_store_phone_input").performScrollTo().performTextInput("021555123")
        composeRule.onNodeWithTag("onboarding_store_whatsapp_input").performScrollTo().performTextInput("+6281999888777")
        composeRule.onNodeWithTag("onboarding_submit_button").assertIsDisplayed().performClick()

        composeRule.waitUntil(5_000) {
            drainLooper()
            vm1.uiState.value.currentScreen == T04Screen.OWNER_SETUP
        }
        composeRule.waitForIdle()

        // Verify persistence & single tenant row
        assertEquals(1, countTenantsInDb())
        val savedTenantId = vm1.uiState.value.tenant?.id
        assertNotNull(savedTenantId)

        // Attempt duplicate submitOnboarding when tenant already exists -> still 1 tenant!
        vm1.submitOnboarding()
        composeRule.waitUntil(5_000) {
            drainLooper()
            !vm1.uiState.value.isSubmitting
        }
        assertEquals(1, countTenantsInDb())
        assertEquals(savedTenantId, vm1.uiState.value.tenant?.id)

        // Simulate app restart before Step 2 completes -> resumes directly to OWNER_SETUP
        val vmResumed = createVm("vm_flow_resumed", "dev_flow_1")
        composeRule.waitUntil(5_000) {
            drainLooper()
            vmResumed.uiState.value.currentScreen == T04Screen.OWNER_SETUP
        }
        assertEquals(savedTenantId, vmResumed.uiState.value.tenant?.id)
        assertEquals("Budi Santoso", vmResumed.uiState.value.ownerSetupForm.displayName)
        assertEquals(1, countTenantsInDb())

        // Compact registered store badge shown; duplicate success feedback_banner hidden
        composeRule.onNodeWithTag("owner_setup_registered_store_badge").assertIsDisplayed()
        composeRule.onNodeWithText("Toko terdaftar: Parfum Harum").assertIsDisplayed()
        composeRule.onAllNodesWithTag("feedback_banner").assertCountEquals(0)

        // Owner display name prefilled from Step 1 and editable
        composeRule.onNodeWithTag("owner_name_input").assertTextContains("Budi Santoso")
        composeRule.onNodeWithTag("owner_name_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("owner_name_input").performTextInput("Budi Owner")
        assertEquals("Budi Owner", vm1.uiState.value.ownerSetupForm.displayName)

        // PIN visibility toggles work with proper content descriptions
        composeRule.onNodeWithTag("owner_pin_input").performScrollTo()
        composeRule.onNodeWithContentDescription("Tampilkan PIN").assertIsDisplayed()
        composeRule.onNodeWithTag("owner_pin_visibility_toggle").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription("Sembunyikan PIN").assertIsDisplayed()

        composeRule.onNodeWithTag("owner_confirm_pin_input").performScrollTo()
        composeRule.onNodeWithContentDescription("Tampilkan konfirmasi PIN").assertIsDisplayed()
        composeRule.onNodeWithTag("owner_confirm_pin_visibility_toggle").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription("Sembunyikan konfirmasi PIN").assertIsDisplayed()

        // Validation: PIN < 6 digits
        composeRule.onNodeWithTag("owner_pin_input").performScrollTo().performTextInput("12345")
        composeRule.onNodeWithTag("owner_setup_submit_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("PIN minimal 6 digit angka.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Ulangi PIN pemilik untuk konfirmasi.").performScrollTo().assertIsDisplayed()

        // Validation: mismatch
        composeRule.onNodeWithTag("owner_pin_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("owner_pin_input").performTextInput("123456")
        composeRule.onNodeWithTag("owner_confirm_pin_input").performScrollTo().performTextInput("654321")
        composeRule.onNodeWithTag("owner_setup_submit_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Konfirmasi PIN tidak sama dengan PIN.").performScrollTo().assertIsDisplayed()

        // Matching 6-digit PIN -> proceeds to DEVICE_ACTIVATION
        composeRule.onNodeWithTag("owner_confirm_pin_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("owner_confirm_pin_input").performTextInput("123456")
        composeRule.onNodeWithTag("owner_setup_submit_button").assertIsDisplayed().performClick()
        composeRule.waitUntil(5_000) {
            drainLooper()
            vm1.uiState.value.currentScreen == T04Screen.DEVICE_ACTIVATION
        }
        assertTrue(vm1.uiState.value.hasOwnerCredential)
        assertEquals(1, countTenantsInDb())
    }
}
