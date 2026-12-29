package com.sumberbarokah.posparfumrefill.presentation.t22

import android.content.Context
import android.os.Looper
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LicenseStateEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantEntity
import com.sumberbarokah.posparfumrefill.data.repository.RoomEssentialOilRepository
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.essentialoil.AddEssentialOilSafetyReferenceUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.CreateEssentialOilFormulaVersionUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.CreateEssentialOilIngredientUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.GetEssentialOilFormulaDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.GetEssentialOilIngredientDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.GetEssentialOilModuleStatusUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.ListEssentialOilFormulasUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.ListEssentialOilIngredientsUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.ListEssentialOilSafetyReferencesUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.PrepareEssentialOilAiContextUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.SaveEssentialOilFormulaUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.SetEssentialOilFormulaStatusUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.SetEssentialOilModuleEnabledUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.UpdateEssentialOilIngredientUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.UpdateEssentialOilSafetyReferenceUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.ValidateEssentialOilFormulaUseCase
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t05.LainnyaCategory
import com.sumberbarokah.posparfumrefill.presentation.t05.T05UiState
import com.sumberbarokah.posparfumrefill.presentation.t05.WorkspaceLainnyaCategoryDetailScreen
import com.sumberbarokah.posparfumrefill.presentation.theme.PosParfumTheme
import com.sumberbarokah.posparfumrefill.presentation.theme.PosThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class T22EssentialOilUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var database: PosParfumDatabase
    private val now = 1_800_000_000_000L
    private val clock = ClockProvider { now }
    private lateinit var deps: T22Dependencies
    private lateinit var viewModelStore: ViewModelStore
    private lateinit var ownerViewModel: T22EssentialOilViewModel

    private fun session(role: UserRole, userId: String) = SessionContext(
        tenantId = TenantId("t1"),
        userId = UserId(userId),
        role = role,
        deviceId = DeviceId("dev-ui"),
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.BIASA,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION", "VIEW_HISTORY", "LOCAL_CATALOG"),
            verifiedAtEpochMillis = now
        ),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(role),
        isAuthenticated = true
    )

    @Before
    fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PosParfumDatabase::class.java)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .allowMainThreadQueries()
            .build()
        val core = database.tenantCoreDao()
        core.insertTenant(TenantEntity("t1", "TK-1", "Toko EO", "Owner", "08111", TenantStatus.ACTIVE, now, now, now))
        core.insertUser(AppUserEntity("owner-1", "t1", "Owner", UserRole.OWNER, 1, now, now))
        core.insertUser(AppUserEntity("cashier-1", "t1", "Cashier", UserRole.CASHIER, 1, now, now))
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
        val repo = RoomEssentialOilRepository(database, clock)
        deps = T22Dependencies(
            getModuleStatusUseCase = GetEssentialOilModuleStatusUseCase(repo),
            setModuleEnabledUseCase = SetEssentialOilModuleEnabledUseCase(repo),
            createIngredientUseCase = CreateEssentialOilIngredientUseCase(repo),
            updateIngredientUseCase = UpdateEssentialOilIngredientUseCase(repo),
            listIngredientsUseCase = ListEssentialOilIngredientsUseCase(repo),
            getIngredientDetailUseCase = GetEssentialOilIngredientDetailUseCase(repo),
            addSafetyReferenceUseCase = AddEssentialOilSafetyReferenceUseCase(repo),
            updateSafetyReferenceUseCase = UpdateEssentialOilSafetyReferenceUseCase(repo),
            listSafetyReferencesUseCase = ListEssentialOilSafetyReferencesUseCase(repo),
            validateFormulaUseCase = ValidateEssentialOilFormulaUseCase(repo),
            saveFormulaUseCase = SaveEssentialOilFormulaUseCase(repo),
            createFormulaVersionUseCase = CreateEssentialOilFormulaVersionUseCase(repo),
            listFormulasUseCase = ListEssentialOilFormulasUseCase(repo),
            getFormulaDetailUseCase = GetEssentialOilFormulaDetailUseCase(repo),
            setFormulaStatusUseCase = SetEssentialOilFormulaStatusUseCase(repo),
            prepareAiContextUseCase = PrepareEssentialOilAiContextUseCase(repo)
        )
        viewModelStore = ViewModelStore()
        ownerViewModel = ViewModelProvider(
            viewModelStore,
            T22EssentialOilViewModel.Factory(deps, session(UserRole.OWNER, "owner-1"))
        )["owner", T22EssentialOilViewModel::class.java]
    }

    @After
    fun tearDown() {
        try {
            val deadline = System.currentTimeMillis() + 5_000L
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
        if (!::ownerViewModel.isInitialized) return false
        val state = ownerViewModel.uiState.value
        return state.isLoadingModuleStatus ||
            state.isLoadingIngredients ||
            state.isLoadingIngredientDetail ||
            state.isLoadingFormulas ||
            state.isLoadingFormulaDetail ||
            state.isSubmitting
    }

    private fun drainMain() {
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeRule.waitForIdle()
    }

    private fun waitUntil(predicate: (T22EssentialOilUiState) -> Boolean) {
        composeRule.waitUntil(5_000) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            predicate(ownerViewModel.uiState.value)
        }
        drainMain()
    }

    @Test
    fun cashierCannotSeeEssentialOilToggleOrMenuEntry() {
        composeRule.setContent {
            PosParfumTheme {
                WorkspaceLainnyaCategoryDetailScreen(
                    category = LainnyaCategory.FRAGRANCE_INTELLIGENCE,
                    state = T05UiState(
                        session = session(UserRole.CASHIER, "cashier-1"),
                        storeName = "Toko EO",
                        isLoading = false
                    ),
                    licenseSummary = null,
                    currentThemeMode = PosThemeMode.LIGHT,
                    isWide = false,
                    onSelectThemeMode = {},
                    onOpenCatalog = {},
                    onOpenRecipes = {},
                    onOpenLicenseStatus = {},
                    isEssentialOilModuleEnabled = true,
                    onToggleEssentialOilModule = {},
                    onOpenEssentialOilAssistant = {},
                    onOpenQrActivation = {},
                    onOpenStoreProfile = {},
                    onOwnerOnlyLockedClick = {},
                    onDismissBanner = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("t22_lainnya_essential_oil_toggle").assertCountEquals(0)
        composeRule.onAllNodesWithTag("t22_lainnya_essential_oil_assistant").assertCountEquals(0)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w960dp-h900dp")
    fun ownerEnablesModuleCreatesIngredientWithWarningAndSeparatesBlendingVsLayering() {
        composeRule.setContent {
            PosParfumTheme {
                val state by ownerViewModel.uiState.collectAsState()
                T22EssentialOilRoute(
                    viewModel = ownerViewModel,
                    state = state,
                    isWide = true
                )
            }
        }
        waitUntil { !it.isLoadingModuleStatus }

        // Starts disabled -> enable via button
        composeRule.onNodeWithTag("t22_module_disabled_card").assertIsDisplayed()
        composeRule.onNodeWithTag("t22_enable_module_button").performClick()
        waitUntil { it.moduleEnabled }

        // Create two ingredients
        composeRule.onNodeWithTag("t22_add_ingredient_button").performClick()
        drainMain()
        composeRule.onNodeWithTag("t22_ing_form_common_name").performTextInput("Lavender")
        composeRule.onNodeWithTag("t22_ing_form_botanical_name").performTextInput("Lavandula angustifolia")
        composeRule.onNodeWithTag("t22_ing_form_submit").performClick()
        waitUntil { it.ingredients.any { ing -> ing.commonName == "Lavender" } }

        // Non-dismissable warning banner appears for ingredient with no reference
        composeRule.onNodeWithTag("t22_ingredient_warning_banner").assertIsDisplayed()

        composeRule.onNodeWithTag("t22_add_ingredient_button").performClick()
        drainMain()
        composeRule.onNodeWithTag("t22_ing_form_common_name").performTextInput("Bergamot")
        composeRule.onNodeWithTag("t22_ing_form_submit").performClick()
        waitUntil { it.ingredients.size == 2 }

        val lav = ownerViewModel.uiState.value.ingredients.first { it.commonName == "Lavender" }
        val berg = ownerViewModel.uiState.value.ingredients.first { it.commonName == "Bergamot" }

        // Switch to Builder tab
        composeRule.onNodeWithTag("t22_tab_builder").performClick()
        drainMain()

        // BLENDING mode shows percentage and target volume fields
        composeRule.onNodeWithTag("t22_formula_type_blending").performClick()
        drainMain()
        composeRule.onNodeWithTag("t22_target_volume_input").assertIsDisplayed()
        composeRule.onNodeWithTag("t22_formula_name_input").performTextInput("Diffuser A")
        composeRule.onNodeWithTag("t22_pick_ingredient_${lav.id}").performScrollTo().performClick()
        composeRule.onNodeWithTag("t22_pick_ingredient_${berg.id}").performScrollTo().performClick()
        drainMain()
        composeRule.onNodeWithTag("t22_component_pct_${lav.id}").performScrollTo().performTextInput("60")
        composeRule.onNodeWithTag("t22_component_pct_${berg.id}").performScrollTo().performTextInput("40")
        composeRule.onNodeWithTag("t22_target_volume_input").performScrollTo().performTextInput("10")
        drainMain()
        composeRule.onNodeWithTag("t22_save_formula_button").performScrollTo().assertIsEnabled().performClick()
        waitUntil { it.formulas.size == 1 }

        // Switch back to Builder & test LAYERING strictly hides % and target volume inputs
        composeRule.onNodeWithTag("t22_tab_builder").performClick()
        drainMain()
        ownerViewModel.startNewFormulaDraft()
        drainMain()
        composeRule.onNodeWithTag("t22_formula_type_layering").performClick()
        drainMain()
        composeRule.onAllNodesWithTag("t22_target_volume_input").assertCountEquals(0)
        composeRule.onNodeWithTag("t22_formula_name_input").performTextInput("Evening Layer")
        composeRule.onNodeWithTag("t22_pick_ingredient_${lav.id}").performScrollTo().performClick()
        composeRule.onNodeWithTag("t22_pick_ingredient_${berg.id}").performScrollTo().performClick()
        drainMain()
        composeRule.onAllNodesWithTag("t22_component_pct_${lav.id}").assertCountEquals(0)
        composeRule.onAllNodesWithTag("t22_component_ml_${lav.id}").assertCountEquals(0)
        composeRule.onNodeWithTag("t22_move_down_${lav.id}").performScrollTo().performClick()
        drainMain()
        assertEquals(listOf(berg.id, lav.id), ownerViewModel.uiState.value.draftComponents.map { it.ingredientId })

        composeRule.onNodeWithTag("t22_save_formula_button").performScrollTo().assertIsEnabled().performClick()
        waitUntil { it.formulas.size == 2 }
        assertTrue(ownerViewModel.uiState.value.selectedFormulaDetail?.versions?.first()?.targetTotalMl == null)
    }

    @Test
    fun cashierViewModelCannotExposeDataEvenWhenInstantiatedDirectly() {
        val cashierVm = ViewModelProvider(
            viewModelStore,
            T22EssentialOilViewModel.Factory(deps, session(UserRole.CASHIER, "cashier-1"))
        )["cashier", T22EssentialOilViewModel::class.java]
        composeRule.setContent {
            PosParfumTheme {
                val state by cashierVm.uiState.collectAsState()
                T22EssentialOilRoute(
                    viewModel = cashierVm,
                    state = state,
                    isWide = false
                )
            }
        }
        drainMain()
        composeRule.onNodeWithTag("t22_owner_only_locked").assertIsDisplayed()
        assertTrue(cashierVm.uiState.value.ingredients.isEmpty())
        assertTrue(cashierVm.uiState.value.formulas.isEmpty())
    }
}
