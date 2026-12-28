package com.sumberbarokah.posparfumrefill.presentation.t21

import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CustomerProfileEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LicenseStateEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LocalFragranceProfileEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ProductCatalogEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantEntity
import com.sumberbarokah.posparfumrefill.data.repository.RoomBlendAssistantRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomCustomerRepository
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.blendassistant.CreateBlendFormulaUseCase
import com.sumberbarokah.posparfumrefill.domain.blendassistant.GetBlendFormulaDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.blendassistant.ListCustomerBlendFormulasUseCase
import com.sumberbarokah.posparfumrefill.domain.blendassistant.SaveBlendFormulaVersionUseCase
import com.sumberbarokah.posparfumrefill.domain.blendassistant.SearchBlendAromasUseCase
import com.sumberbarokah.posparfumrefill.domain.blendassistant.SetBlendFormulaStatusUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.SearchCustomersUseCase
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.theme.PosParfumTheme
import kotlinx.coroutines.runBlocking
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class T21BlendAssistantUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var database: PosParfumDatabase
    private val now = 1_800_000_000_000L
    private val clock = ClockProvider { now }
    private val tenantId = TenantId("t1")
    private val ownerId = UserId("u1")

    private lateinit var viewModelStore: ViewModelStore
    private lateinit var viewModel: T21BlendAssistantViewModel

    @Before
    fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PosParfumDatabase::class.java)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .allowMainThreadQueries()
            .build()

        database.tenantCoreDao().insertTenant(
            TenantEntity("t1", "TK-1", "Toko Blend", "Owner", "08111", TenantStatus.ACTIVE, now, now, now)
        )
        database.tenantCoreDao().insertUser(
            AppUserEntity("u1", "t1", "Owner", UserRole.OWNER, 1, now, now)
        )
        database.onboardingLicenseDao().insertLicenseState(
            LicenseStateEntity(
                id = "lic-1",
                tenantId = "t1",
                planCode = PlanCode.BIASA,
                subscriptionStatus = SubscriptionStatus.ACTIVE,
                demoStartedAt = null,
                demoExpiresAt = null,
                paidPeriodStartedAt = now - 1000L,
                paidPeriodExpiresAt = now + 86_400_000L,
                graceExpiresAt = null,
                recoveryMode = 0,
                lastVerifiedAt = now,
                lastTrustedTime = now,
                lastSequence = 1L,
                lastPayload = null,
                lastSignature = null,
                clockAnomaly = 0,
                updatedAt = now
            )
        )
        database.t05CatalogRecipeDao().insertProduct(
            ProductCatalogEntity("p1", "t1", "FRAGRANCE", "Bergamot Breeze", "Maison Lokal", 1, now, now)
        )
        database.t05CatalogRecipeDao().insertFragranceProfile(
            LocalFragranceProfileEntity(
                id = "lfp1",
                tenantId = "t1",
                productId = "p1",
                centralCatalogItemId = null,
                localDisplayName = null,
                localAlias = null,
                releaseYear = null,
                gender = "UNISEX",
                fragranceFamily = "Citrus",
                topNotes = "Bergamot",
                middleNotes = "Neroli",
                baseNotes = "Musk",
                overallNotes = null,
                seasonRecommendation = null,
                timeOfDayRecommendation = null,
                isActive = 1
            )
        )
        database.t05CatalogRecipeDao().insertProduct(
            ProductCatalogEntity("p2", "t1", "SEED", "Vanilla Noir", "Lokal", 1, now, now)
        )
        database.customerDao().insertCustomer(
            CustomerProfileEntity("c1", "t1", "CST000001", "Rina Member", "6281234567890", null, 0, 1, null, now, now)
        )

        val blendRepo = RoomBlendAssistantRepository(database = database, clockProvider = clock)
        val customerRepo = RoomCustomerRepository(database = database, clockProvider = clock)
        val deps = T21Dependencies(
            searchBlendAromasUseCase = SearchBlendAromasUseCase(blendRepo),
            listCustomerBlendFormulasUseCase = ListCustomerBlendFormulasUseCase(blendRepo),
            getBlendFormulaDetailUseCase = GetBlendFormulaDetailUseCase(blendRepo),
            createBlendFormulaUseCase = CreateBlendFormulaUseCase(blendRepo),
            saveBlendFormulaVersionUseCase = SaveBlendFormulaVersionUseCase(blendRepo),
            setBlendFormulaStatusUseCase = SetBlendFormulaStatusUseCase(blendRepo),
            searchCustomersUseCase = SearchCustomersUseCase(customerRepo)
        )
        val session = SessionContext(
            tenantId = tenantId,
            userId = ownerId,
            role = UserRole.OWNER,
            deviceId = DeviceId("dev-ui"),
            licenseState = LicenseEntitlementSnapshot(
                planCode = PlanCode.BIASA,
                subscriptionStatus = SubscriptionStatus.ACTIVE,
                activeEntitlements = setOf("POS_TRANSACTION", "VIEW_HISTORY", "LOCAL_CATALOG"),
                verifiedAtEpochMillis = now
            ),
            effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.OWNER),
            isAuthenticated = true
        )
        viewModelStore = ViewModelStore()
        viewModel = ViewModelProvider(
            viewModelStore,
            T21BlendAssistantViewModel.Factory(deps, session)
        )[T21BlendAssistantViewModel::class.java]
    }

    @After
    fun tearDown() {
        try {
            val deadline = System.currentTimeMillis() + 3_000L
            while (System.currentTimeMillis() < deadline && hasInFlightOperations()) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(10)
            }
            Shadows.shadowOf(Looper.getMainLooper()).idle()
        } finally {
            if (::viewModelStore.isInitialized) {
                viewModelStore.clear()
            }
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            if (::database.isInitialized) {
                database.close()
            }
        }
    }

    private fun hasInFlightOperations(): Boolean {
        if (!::viewModel.isInitialized) return false
        val state = viewModel.uiState.value
        return state.isSubmitting ||
            state.isLoadingAromas ||
            state.isLoadingCustomers ||
            state.isLoadingFormulas ||
            state.isLoadingDetail
    }

    private fun drainMain() {
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeRule.waitForIdle()
    }

    private fun waitUntilState(predicate: (T21BlendAssistantUiState) -> Boolean) {
        composeRule.waitUntil(5_000) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            predicate(viewModel.uiState.value)
        }
        drainMain()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w960dp-h900dp")
    fun wideBlendAssistantFlowSupportsExplorationDraftLivePreviewAndVersionedCustomerSave() {
        composeRule.setContent {
            PosParfumTheme {
                val state by viewModel.uiState.collectAsState()
                T21BlendAssistantScreen(
                    state = state,
                    isWide = true,
                    onSelectPhoneTab = viewModel::selectPhoneTab,
                    onAromaQueryChange = viewModel::updateAromaQuery,
                    onSelectAromaFilter = viewModel::selectAromaFilter,
                    onAddAroma = viewModel::addAromaCandidate,
                    onRemoveComponent = viewModel::removeComponent,
                    onUpdateComponentPercentage = viewModel::updateComponentPercentage,
                    onUpdateFormulaName = viewModel::updateFormulaName,
                    onUpdateTargetTotalMl = viewModel::updateTargetTotalMl,
                    onUpdateTestNotes = viewModel::updateTestNotes,
                    onStartNewDraft = viewModel::startNewFormulaDraft,
                    onSaveFormula = viewModel::saveFormula,
                    onOpenCustomerPicker = viewModel::openCustomerPickerDialog,
                    onDismissCustomerPicker = viewModel::dismissCustomerPickerDialog,
                    onCustomerSearchChange = viewModel::updateCustomerSearchQuery,
                    onSelectCustomer = viewModel::selectCustomer,
                    onToggleIncludeArchived = viewModel::toggleIncludeArchivedFormulas,
                    onRefreshFormulas = {
                        state.selectedCustomer?.let { viewModel.loadCustomerFormulas(it.id) }
                    },
                    onSelectFormula = viewModel::openFormulaDetail,
                    onLoadVersionIntoDraft = viewModel::loadVersionIntoDraft,
                    onSetFormulaStatus = viewModel::setFormulaStatus,
                    onRefreshAromas = viewModel::searchAromas,
                    onDismissBanner = viewModel::clearBanner
                )
            }
        }
        waitUntilState { !it.isLoadingAromas && it.aromaCandidates.size >= 2 }

        // Disclaimer always visible
        composeRule.onNodeWithTag("t21_disclaimer_card").assertIsDisplayed()

        // Add first aroma -> validation requires >= 2 aromas
        composeRule.onNodeWithTag("t21_add_aroma_0").performScrollTo().performClick()
        drainMain()
        composeRule.onNodeWithTag("t21_composition_validation").performScrollTo().assertIsDisplayed()

        // Add second aroma & input 60% / 40% with 30 ml target -> 18 ml & 12 ml preview
        composeRule.onNodeWithTag("t21_add_aroma_1").performScrollTo().performClick()
        drainMain()
        composeRule.onNodeWithTag("t21_target_ml_input").performScrollTo().performTextReplacement("30")
        composeRule.onNodeWithTag("t21_component_pct_0").performScrollTo().performTextReplacement("60")
        composeRule.onNodeWithTag("t21_component_pct_1").performScrollTo().performTextReplacement("40")
        drainMain()

        composeRule.onNodeWithTag("t21_live_total_percentage").performScrollTo().assertTextContains("Total: 100%")
        composeRule.onNodeWithTag("t21_component_ml_0").assertTextContains("18 ml")
        composeRule.onNodeWithTag("t21_component_ml_1").assertTextContains("12 ml")

        // Saving in exploration mode without customer shows notice & does NOT persist
        composeRule.onNodeWithTag("t21_formula_name_input").performScrollTo().performTextInput("Citrus Vanilla")
        composeRule.onNodeWithTag("t21_save_formula_button").performScrollTo().performClick()
        drainMain()
        composeRule.onNodeWithTag("t21_save_requires_customer_notice").assertIsDisplayed()
        database.openHelper.readableDatabase.query("SELECT COUNT(*) FROM perfume_blend_formula").use { c ->
            c.moveToFirst()
            assertEquals(0, c.getInt(0))
        }

        // Pick active customer and save -> persists v1
        composeRule.onNodeWithTag("t21_pick_customer_button").performClick()
        waitUntilState { !it.isLoadingCustomers && it.customerOptions.isNotEmpty() }
        composeRule.onNodeWithTag("t21_customer_pick_CST000001").performClick()
        waitUntilState { it.selectedCustomer?.memberNumber == "CST000001" && !it.showCustomerPickerDialog }

        composeRule.onNodeWithTag("t21_save_formula_button").performScrollTo().performClick()
        waitUntilState { !it.isSubmitting && !it.isLoadingFormulas && it.selectedFormulaDetail?.versions?.size == 1 }

        composeRule.onNodeWithTag("t21_version_card_1").performScrollTo().assertIsDisplayed()

        // Load v1 into draft, adjust percentages to 70% / 30%, save -> appends v2 while v1 stays intact
        composeRule.onNodeWithTag("t21_load_version_button_1").performScrollTo().performClick()
        drainMain()
        composeRule.onNodeWithTag("t21_component_pct_0").performScrollTo().performTextReplacement("70")
        composeRule.onNodeWithTag("t21_component_pct_1").performScrollTo().performTextReplacement("30")
        composeRule.onNodeWithTag("t21_save_formula_button").performScrollTo().performClick()
        waitUntilState { !it.isSubmitting && !it.isLoadingFormulas && it.selectedFormulaDetail?.versions?.size == 2 }

        composeRule.onNodeWithTag("t21_version_card_2").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("t21_version_card_1").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w960dp-h900dp")
    fun saveButtonValidationDuplicateAromaRejectionAndRapidDoubleTapSaveGuard() {
        composeRule.setContent {
            PosParfumTheme {
                val state by viewModel.uiState.collectAsState()
                T21BlendAssistantScreen(
                    state = state,
                    isWide = true,
                    onSelectPhoneTab = viewModel::selectPhoneTab,
                    onAromaQueryChange = viewModel::updateAromaQuery,
                    onSelectAromaFilter = viewModel::selectAromaFilter,
                    onAddAroma = viewModel::addAromaCandidate,
                    onRemoveComponent = viewModel::removeComponent,
                    onUpdateComponentPercentage = viewModel::updateComponentPercentage,
                    onUpdateFormulaName = viewModel::updateFormulaName,
                    onUpdateTargetTotalMl = viewModel::updateTargetTotalMl,
                    onUpdateTestNotes = viewModel::updateTestNotes,
                    onStartNewDraft = viewModel::startNewFormulaDraft,
                    onSaveFormula = viewModel::saveFormula,
                    onOpenCustomerPicker = viewModel::openCustomerPickerDialog,
                    onDismissCustomerPicker = viewModel::dismissCustomerPickerDialog,
                    onCustomerSearchChange = viewModel::updateCustomerSearchQuery,
                    onSelectCustomer = viewModel::selectCustomer,
                    onToggleIncludeArchived = viewModel::toggleIncludeArchivedFormulas,
                    onRefreshFormulas = {
                        state.selectedCustomer?.let { viewModel.loadCustomerFormulas(it.id) }
                    },
                    onSelectFormula = viewModel::openFormulaDetail,
                    onLoadVersionIntoDraft = viewModel::loadVersionIntoDraft,
                    onSetFormulaStatus = viewModel::setFormulaStatus,
                    onRefreshAromas = viewModel::searchAromas,
                    onDismissBanner = viewModel::clearBanner
                )
            }
        }
        waitUntilState { !it.isLoadingAromas && it.aromaCandidates.size >= 2 }

        // 0 aromas -> save disabled
        composeRule.onNodeWithTag("t21_save_formula_button").performScrollTo().assertIsNotEnabled()

        // Add first aroma -> add button disabled ("Dipilih"), save still disabled
        composeRule.onNodeWithTag("t21_add_aroma_0").performScrollTo().performClick()
        drainMain()
        composeRule.onNodeWithTag("t21_add_aroma_0").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithTag("t21_save_formula_button").performScrollTo().assertIsNotEnabled()

        // Direct duplicate ViewModel call rejected with warning and keeps 1 component
        val firstCandidate = viewModel.uiState.value.aromaCandidates.first()
        viewModel.addAromaCandidate(firstCandidate)
        drainMain()
        assertEquals(1, viewModel.uiState.value.draftComponents.size)

        // Add second distinct aroma -> 99% and 101% keep save disabled; 100% enables save
        composeRule.onNodeWithTag("t21_add_aroma_1").performScrollTo().performClick()
        drainMain()
        composeRule.onNodeWithTag("t21_component_pct_0").performScrollTo().performTextReplacement("50")
        composeRule.onNodeWithTag("t21_component_pct_1").performScrollTo().performTextReplacement("49")
        drainMain()
        composeRule.onNodeWithTag("t21_live_total_percentage").performScrollTo().assertTextContains("Total: 99%")
        composeRule.onNodeWithTag("t21_save_formula_button").performScrollTo().assertIsNotEnabled()

        composeRule.onNodeWithTag("t21_component_pct_1").performScrollTo().performTextReplacement("51")
        drainMain()
        composeRule.onNodeWithTag("t21_live_total_percentage").performScrollTo().assertTextContains("Total: 101%")
        composeRule.onNodeWithTag("t21_save_formula_button").performScrollTo().assertIsNotEnabled()

        composeRule.onNodeWithTag("t21_component_pct_1").performScrollTo().performTextReplacement("50")
        drainMain()
        composeRule.onNodeWithTag("t21_live_total_percentage").performScrollTo().assertTextContains("Total: 100%")
        composeRule.onNodeWithTag("t21_save_formula_button").performScrollTo().assertIsEnabled()

        // Pick active customer and double-tap saveFormula rapidly -> only 1 formula and 1 version created
        composeRule.onNodeWithTag("t21_formula_name_input").performScrollTo().performTextInput("Double Tap Guard")
        composeRule.onNodeWithTag("t21_pick_customer_button").performClick()
        waitUntilState { !it.isLoadingCustomers && it.customerOptions.isNotEmpty() }
        composeRule.onNodeWithTag("t21_customer_pick_CST000001").performClick()
        waitUntilState { it.selectedCustomer?.memberNumber == "CST000001" && !it.showCustomerPickerDialog }

        viewModel.saveFormula()
        viewModel.saveFormula()
        waitUntilState { !it.isSubmitting && !it.isLoadingFormulas && it.selectedFormulaDetail != null }

        database.openHelper.readableDatabase.query("SELECT COUNT(*) FROM perfume_blend_formula").use { c ->
            c.moveToFirst()
            assertEquals(1, c.getInt(0))
        }
        database.openHelper.readableDatabase.query("SELECT COUNT(*) FROM perfume_blend_formula_version").use { c ->
            c.moveToFirst()
            assertEquals(1, c.getInt(0))
        }
    }
}
