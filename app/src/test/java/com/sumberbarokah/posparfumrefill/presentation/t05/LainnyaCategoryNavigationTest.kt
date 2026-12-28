package com.sumberbarokah.posparfumrefill.presentation.t05

import android.content.Context
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantEntity
import com.sumberbarokah.posparfumrefill.data.repository.RoomCatalogPricingRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomDashboardSalesReadRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomRecipeUsageRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomUserManagementRepository
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.KdfParameters
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.catalog.CreateLocalCatalogItemUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.DeleteCatalogItemUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.GetCatalogItemDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.GetDashboardSalesSummaryUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.ListInventoryItemsUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.ManageProductAliasesUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.SearchCatalogUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.SetCatalogItemActiveUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.UpdateLocalCatalogItemUseCase
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.pricing.GetSellingPriceUseCase
import com.sumberbarokah.posparfumrefill.domain.pricing.SetItemSellPriceUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.CalculateRefillCompositionPreviewUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.CreateRecipeUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.GetRecipesUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.SetRecipeActiveUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.UpdateRecipeUseCase
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.domain.usage.GetCashierUsageLimitsUseCase
import com.sumberbarokah.posparfumrefill.domain.usage.SetCashierUsageLimitUseCase
import com.sumberbarokah.posparfumrefill.domain.user.CreateCashierAccountUseCase
import com.sumberbarokah.posparfumrefill.domain.user.ListCashierAccountsUseCase
import com.sumberbarokah.posparfumrefill.domain.user.ResetCashierPinUseCase
import com.sumberbarokah.posparfumrefill.domain.user.SetCashierActiveStatusUseCase
import com.sumberbarokah.posparfumrefill.domain.user.UpdateCashierDisplayNameUseCase
import com.sumberbarokah.posparfumrefill.domain.user.UpdateCashierPermissionsUseCase
import com.sumberbarokah.posparfumrefill.platform.security.Pbkdf2PinHasher
import com.sumberbarokah.posparfumrefill.presentation.t04.LicenseSummaryUi
import com.sumberbarokah.posparfumrefill.presentation.theme.PosParfumTheme
import com.sumberbarokah.posparfumrefill.presentation.theme.PosThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LainnyaCategoryNavigationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var database: PosParfumDatabase
    private val now = 1_798_000_000_000L
    private val clock = ClockProvider { now }
    private val zoneId = ZoneId.of("Asia/Jakarta")
    private val tenantId = TenantId("tenant-nav")
    private val ownerId = UserId("owner-nav")
    private val cashierId = UserId("cashier-nav")

    private val fastHasher = Pbkdf2PinHasher(
        parameters = KdfParameters(
            iterations = KdfParameters.MIN_ITERATIONS,
            saltLengthBytes = 16,
            hashLengthBits = KdfParameters.REQUIRED_HASH_BITS
        ),
        dispatcher = Dispatchers.Unconfined
    )

    @Before
    fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PosParfumDatabase::class.java)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .allowMainThreadQueries()
            .build()

        val coreDao = database.tenantCoreDao()
        coreDao.insertTenant(
            TenantEntity(
                tenantId.value,
                "TK-NAV",
                "Toko Wangi",
                "Pemilik Toko",
                "08123456789",
                TenantStatus.ACTIVE,
                now,
                now,
                now
            )
        )
        coreDao.insertUser(
            AppUserEntity(
                ownerId.value,
                tenantId.value,
                "Owner Toko",
                UserRole.OWNER,
                1,
                now,
                now
            )
        )
        coreDao.insertUser(
            AppUserEntity(
                cashierId.value,
                tenantId.value,
                "Kasir Satu",
                UserRole.CASHIER,
                1,
                now,
                now
            )
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun sessionFor(role: UserRole): SessionContext = SessionContext(
        tenantId = tenantId,
        userId = if (role == UserRole.OWNER) ownerId else cashierId,
        role = role,
        deviceId = DeviceId("device-nav-1"),
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION", "LOCAL_CATALOG", "CENTRAL_CATALOG"),
            verifiedAtEpochMillis = now
        ),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(role),
        isAuthenticated = true
    )

    private fun sampleLicenseSummary(): LicenseSummaryUi = LicenseSummaryUi(
        status = SubscriptionStatus.ACTIVE,
        planCode = PlanCode.PREMIUM,
        isDemoActive = false,
        isTransactionAllowed = true,
        isNotYetActive = false,
        recoveryMode = false,
        clockAnomaly = false,
        demoExpiresAtEpochMillis = null,
        paidPeriodStartedAtEpochMillis = now - 86_400_000L,
        paidPeriodExpiresAtEpochMillis = now + 30L * 86_400_000L,
        graceExpiresAtEpochMillis = null,
        lastVerifiedAtEpochMillis = now,
        lastSequence = 1L,
        remainingDays = 30L,
        entitlements = emptySet()
    )

    private fun buildT05Deps(): T05Dependencies {
        val catalogRepo = RoomCatalogPricingRepository(database)
        val recipeRepo = RoomRecipeUsageRepository(database)
        val dashboardRepo = RoomDashboardSalesReadRepository(database)
        return T05Dependencies(
            searchCatalogUseCase = SearchCatalogUseCase(catalogRepo),
            getCatalogItemDetailUseCase = GetCatalogItemDetailUseCase(catalogRepo),
            listInventoryItemsUseCase = ListInventoryItemsUseCase(catalogRepo),
            createLocalCatalogItemUseCase = CreateLocalCatalogItemUseCase(catalogRepo, clock),
            updateLocalCatalogItemUseCase = UpdateLocalCatalogItemUseCase(catalogRepo, clock),
            setCatalogItemActiveUseCase = SetCatalogItemActiveUseCase(catalogRepo, clock),
            deleteCatalogItemUseCase = DeleteCatalogItemUseCase(catalogRepo, clock),
            manageProductAliasesUseCase = ManageProductAliasesUseCase(catalogRepo, clock),
            setItemSellPriceUseCase = SetItemSellPriceUseCase(catalogRepo, catalogRepo, clock),
            getSellingPriceUseCase = GetSellingPriceUseCase(catalogRepo),
            createRecipeUseCase = CreateRecipeUseCase(catalogRepo, recipeRepo, clock),
            updateRecipeUseCase = UpdateRecipeUseCase(catalogRepo, recipeRepo, clock),
            setRecipeActiveUseCase = SetRecipeActiveUseCase(recipeRepo, clock),
            getRecipesUseCase = GetRecipesUseCase(recipeRepo),
            calculateRefillCompositionPreviewUseCase = CalculateRefillCompositionPreviewUseCase(
                catalogRepository = catalogRepo,
                pricingRepository = catalogRepo,
                recipeRepository = recipeRepo,
                usageLimitRepository = recipeRepo
            ),
            setCashierUsageLimitUseCase = SetCashierUsageLimitUseCase(catalogRepo, recipeRepo, clock),
            getCashierUsageLimitsUseCase = GetCashierUsageLimitsUseCase(recipeRepo),
            getDashboardSalesSummaryUseCase = GetDashboardSalesSummaryUseCase(dashboardRepo, clock, zoneId)
        )
    }

    private fun buildUserDeps(): UserManagementDependencies {
        val userRepo = RoomUserManagementRepository(database, fastHasher, clock)
        return UserManagementDependencies(
            listCashierAccountsUseCase = ListCashierAccountsUseCase(userRepo),
            createCashierAccountUseCase = CreateCashierAccountUseCase(userRepo),
            updateCashierDisplayNameUseCase = UpdateCashierDisplayNameUseCase(userRepo),
            setCashierActiveStatusUseCase = SetCashierActiveStatusUseCase(userRepo),
            resetCashierPinUseCase = ResetCashierPinUseCase(userRepo),
            updateCashierPermissionsUseCase = UpdateCashierPermissionsUseCase(userRepo)
        )
    }

    private fun drainMain() {
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun lainnyaSubScreenEnumAndCategoriesMatchSpec() {
        assertEquals(8, LainnyaCategory.entries.size)
        assertNull(LainnyaSubScreen.MENU.toT05TabOrNull())
        assertNull(LainnyaSubScreen.CATEGORY_DETAIL.toT05TabOrNull())
    }

    @Test
    fun lainnyaMainMenuShowsOnlySevenCategoriesAndSeparateLogout() {
        var selectedCategory: LainnyaCategory? = null
        var logoutRequested = false

        composeRule.setContent {
            PosParfumTheme {
                WorkspaceLainnyaScreen(
                    state = T05UiState(
                        session = sessionFor(UserRole.OWNER),
                        storeName = "Toko Wangi",
                        isLoading = false
                    ),
                    licenseSummary = sampleLicenseSummary(),
                    currentThemeMode = PosThemeMode.SYSTEM,
                    isWide = false,
                    activeCashierCount = 1,
                    totalCashierCount = 1,
                    centralUnpricedCount = 2,
                    onSelectCategory = { selectedCategory = it },
                    onRequestLogout = { logoutRequested = true },
                    onDismissBanner = {}
                )
            }
        }
        composeRule.waitForIdle()

        LainnyaCategory.entries.forEach { category ->
            composeRule.onNodeWithTag(category.testTag).performScrollTo().assertIsDisplayed()
        }
        composeRule.onNodeWithText("Pengaturan Toko").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Karyawan & Akses").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Katalog & Racikan").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Fragrance Intelligence").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Transaksi & Kasir").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Manajemen Stok").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithText("Transaksi & Layanan").assertCountEquals(0)
        composeRule.onAllNodesWithText("Pembelian & Persediaan").assertCountEquals(0)
        composeRule.onNodeWithTag("t05_account_logout_button").performScrollTo().assertIsDisplayed()

        val detailTags = listOf(
            "t05_account_profile_button",
            "t05_exit_workspace_button",
            "t05_account_qr_button",
            "t13_lainnya_backup_restore",
            "t05_lainnya_users",
            "t05_lainnya_catalog",
            "t15_lainnya_central_catalog",
            "t15_lainnya_central_unpriced",
            "t05_lainnya_recipes",
            "t05_lainnya_usage_limits",
            "t08_lainnya_discounts",
            "t07_lainnya_methanol_wash_config",
            "t10_lainnya_cash_session",
            "t05_lainnya_purchases",
            "t05_lainnya_stock_inventory",
            "t14_lainnya_reports",
            "t05_theme_light",
            "t05_theme_dark",
            "t05_theme_system"
        )
        detailTags.forEach { tag ->
            composeRule.onAllNodesWithTag(tag).assertCountEquals(0)
        }

        composeRule.onNodeWithTag(LainnyaCategory.PRODUCTS_RECIPES.testTag).performScrollTo().performClick()
        assertEquals(LainnyaCategory.PRODUCTS_RECIPES, selectedCategory)

        composeRule.onNodeWithTag("t05_account_logout_button").performScrollTo().performClick()
        assertTrue(logoutRequested)
    }

    @Test
    fun eachCategoryDetailShowsOnlyItsOwnSettingsAndInvokesCallbacks() {
        var currentCategory by mutableStateOf(LainnyaCategory.STORE_SETTINGS)
        var currentTheme by mutableStateOf(PosThemeMode.SYSTEM)
        val clickedActions = mutableListOf<String>()

        composeRule.setContent {
            PosParfumTheme(themeMode = currentTheme) {
                WorkspaceLainnyaCategoryDetailScreen(
                    category = currentCategory,
                    state = T05UiState(
                        session = sessionFor(UserRole.OWNER),
                        storeName = "Toko Wangi",
                        isLoading = false
                    ),
                    licenseSummary = sampleLicenseSummary(),
                    currentThemeMode = currentTheme,
                    isWide = true,
                    onSelectThemeMode = {
                        currentTheme = it
                        clickedActions += "theme_${it.name}"
                    },
                    onOpenCatalog = { clickedActions += "catalog" },
                    onOpenRecipes = { clickedActions += "recipes" },
                    onOpenUsageLimits = { clickedActions += "limits" },
                    onOpenLicenseStatus = { clickedActions += "license" },
                    onOpenUsers = { clickedActions += "users" },
                    activeCashierCount = 1,
                    totalCashierCount = 1,
                    onOpenPurchases = { clickedActions += "purchases" },
                    onOpenStockInventory = { clickedActions += "stock" },
                    onOpenStockAdjustment = { clickedActions += "stock_adjustment" },
                    onOpenReports = { clickedActions += "reports" },
                    onOpenMethanolWashConfig = { clickedActions += "wash_free" },
                    onOpenDiscounts = { clickedActions += "discounts" },
                    onOpenCashSession = { clickedActions += "cash_session" },
                    onOpenBackupRestore = { clickedActions += "backup" },
                    onOpenCentralCatalog = { clickedActions += "central_catalog" },
                    onOpenCentralUnpriced = { clickedActions += "central_unpriced" },
                    centralUnpricedCount = 3,
                    onOpenBlendAssistant = { clickedActions += "blend_assistant" },
                    isEssentialOilModuleEnabled = true,
                    onToggleEssentialOilModule = { clickedActions += "essential_oil_toggle_$it" },
                    onOpenEssentialOilAssistant = { clickedActions += "essential_oil_assistant" },
                    onOpenQrActivation = { clickedActions += "qr" },
                    onOpenStoreProfile = { clickedActions += "store_profile" },
                    onOwnerOnlyLockedClick = { clickedActions += "locked_$it" },
                    onDismissBanner = {}
                )
            }
        }

        val expectedTagsByCategory = mapOf(
            LainnyaCategory.STORE_SETTINGS to listOf(
                "t05_account_profile_button",
                "t05_exit_workspace_button",
                "t05_account_qr_button",
                "t13_lainnya_backup_restore"
            ),
            LainnyaCategory.EMPLOYEES_ACCESS to listOf(
                "t05_lainnya_users"
            ),
            LainnyaCategory.PRODUCTS_RECIPES to listOf(
                "t05_lainnya_catalog",
                "t15_lainnya_central_catalog",
                "t15_lainnya_central_unpriced",
                "t05_lainnya_recipes",
                "t05_lainnya_usage_limits"
            ),
            LainnyaCategory.FRAGRANCE_INTELLIGENCE to listOf(
                "t21_lainnya_blend_assistant",
                "t22_lainnya_essential_oil_toggle",
                "t22_lainnya_essential_oil_assistant"
            ),
            LainnyaCategory.TRANSACTIONS_SERVICES to listOf(
                "t08_lainnya_discounts",
                "t07_lainnya_methanol_wash_config",
                "t10_lainnya_cash_session"
            ),
            LainnyaCategory.PURCHASES_INVENTORY to listOf(
                "t05_lainnya_purchases",
                "t05_lainnya_stock_inventory",
                "t05_lainnya_stock_adjustment"
            ),
            LainnyaCategory.REPORTS to listOf(
                "t14_lainnya_reports"
            ),
            LainnyaCategory.APPEARANCE to listOf(
                "t05_theme_light",
                "t05_theme_dark",
                "t05_theme_system"
            )
        )
        val allTags = expectedTagsByCategory.values.flatten()

        expectedTagsByCategory.forEach { (category, expectedTags) ->
            currentCategory = category
            composeRule.waitForIdle()

            expectedTags.forEach { tag ->
                composeRule.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
            }
            allTags.filterNot { it in expectedTags }.forEach { otherTag ->
                composeRule.onAllNodesWithTag(otherTag).assertCountEquals(0)
            }
            composeRule.onAllNodesWithTag("t05_lainnya_service_pricing").assertCountEquals(0)
            composeRule.onAllNodesWithText("Layanan Cuci Botol Metanol").assertCountEquals(0)
            composeRule.onAllNodesWithTag("t05_account_logout_button").assertCountEquals(0)
        }

        currentCategory = LainnyaCategory.EMPLOYEES_ACCESS
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("Pengguna & Hak Akses").assertCountEquals(1)
        composeRule.onNodeWithTag("t05_lainnya_users").performClick()

        currentCategory = LainnyaCategory.PURCHASES_INVENTORY
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t05_lainnya_purchases").assertIsDisplayed()
        composeRule.onNodeWithText("Catat Pembelian").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_lainnya_stock_inventory").assertIsDisplayed()
        composeRule.onAllNodesWithText("Manajemen Stok").assertCountEquals(1)
        composeRule.onNodeWithText("Saldo & Riwayat Stok").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_lainnya_stock_adjustment").assertIsDisplayed()
        composeRule.onNodeWithText("Penyesuaian Stok").assertIsDisplayed()
        composeRule.onAllNodesWithText("Pembelian & Penerimaan Stok").assertCountEquals(0)
        composeRule.onAllNodesWithText("Stok, Batch & Penyesuaian").assertCountEquals(0)

        currentCategory = LainnyaCategory.APPEARANCE
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t05_theme_dark").performClick()
        assertEquals(PosThemeMode.DARK, currentTheme)
        composeRule.onNodeWithTag("t05_theme_light").performClick()
        assertEquals(PosThemeMode.LIGHT, currentTheme)
        composeRule.onNodeWithTag("t05_theme_system").performClick()
        assertEquals(PosThemeMode.SYSTEM, currentTheme)

        assertTrue(clickedActions.contains("users"))
        assertTrue(clickedActions.containsAll(listOf("theme_DARK", "theme_LIGHT", "theme_SYSTEM")))
    }

    @Test
    fun cashierRoleSeesLockedOwnerSettingsWithoutDuplicateUsers() {
        var currentCategory by mutableStateOf(LainnyaCategory.EMPLOYEES_ACCESS)
        var usersOpened = false
        var catalogOpened = false
        val lockedClicks = mutableListOf<String>()

        composeRule.setContent {
            PosParfumTheme {
                WorkspaceLainnyaCategoryDetailScreen(
                    category = currentCategory,
                    state = T05UiState(
                        session = sessionFor(UserRole.CASHIER),
                        storeName = "Toko Wangi",
                        isLoading = false
                    ),
                    licenseSummary = sampleLicenseSummary(),
                    currentThemeMode = PosThemeMode.SYSTEM,
                    isWide = false,
                    onSelectThemeMode = {},
                    onOpenCatalog = { catalogOpened = true },
                    onOpenRecipes = {},
                    onOpenUsageLimits = {},
                    onOpenLicenseStatus = {},
                    onOpenUsers = { usersOpened = true },
                    onOpenPurchases = {},
                    onOpenStockInventory = {},
                    onOpenReports = {},
                    onOpenMethanolWashConfig = {},
                    onOpenDiscounts = {},
                    onOpenCashSession = {},
                    onOpenBackupRestore = {},
                    onOpenCentralCatalog = {},
                    onOpenCentralUnpriced = {},
                    onOpenQrActivation = {},
                    onOpenStoreProfile = {},
                    onOwnerOnlyLockedClick = { lockedClicks += it },
                    onDismissBanner = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onAllNodesWithText("Pengguna & Hak Akses").assertCountEquals(1)
        composeRule.onNodeWithText("Khusus Pemilik").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_lainnya_users").performClick()
        assertEquals(false, usersOpened)
        assertTrue(lockedClicks.contains("Pengguna & Hak Akses"))

        currentCategory = LainnyaCategory.PURCHASES_INVENTORY
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t05_lainnya_purchases").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_lainnya_stock_inventory").performClick()
        assertTrue(lockedClicks.contains("Saldo & Riwayat Stok"))

        currentCategory = LainnyaCategory.PRODUCTS_RECIPES
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t05_lainnya_catalog").performClick()
        assertTrue(catalogOpened)
    }

    @Test
    fun rootScreenCategoryNavigationAndBackReturnsThroughCategoryDetail() {
        val t05Vm = T05ViewModel(buildT05Deps(), sessionFor(UserRole.OWNER), "Toko Wangi", Dispatchers.Main)
        val userVm = UserManagementViewModel(buildUserDeps(), sessionFor(UserRole.OWNER), Dispatchers.Main)
        drainMain()

        composeRule.setContent {
            PosParfumTheme {
                T05RootScreen(
                    viewModel = t05Vm,
                    userDisplayName = "Owner Toko",
                    licenseSummary = sampleLicenseSummary(),
                    currentThemeMode = PosThemeMode.SYSTEM,
                    onSelectThemeMode = {},
                    userManagementViewModel = userVm,
                    onOpenQrActivation = {},
                    onOpenStoreProfile = {},
                    onExitWorkspace = {},
                    onLogout = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Lainnya").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t05_lainnya_screen").assertIsDisplayed()

        composeRule.onNodeWithTag(LainnyaCategory.EMPLOYEES_ACCESS.testTag).performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t05_lainnya_category_detail_employees_access").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_lainnya_users").assertIsDisplayed().performClick()
        drainMain()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("user_mgmt_screen").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Kembali ke menu sebelumnya").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t05_lainnya_category_detail_employees_access").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Kembali ke menu sebelumnya").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t05_lainnya_screen").assertIsDisplayed()
    }

    @Test
    fun accountMenuSheetShowsOnlyReadOnlyIdentityWithoutOperationalMenus_forOwnerAndCashier() {
        var role by mutableStateOf(UserRole.OWNER)
        var displayName by mutableStateOf("Owner Toko")
        val t05Deps = buildT05Deps()
        val userVm = UserManagementViewModel(buildUserDeps(), sessionFor(UserRole.OWNER), Dispatchers.Main)
        val ownerVm = T05ViewModel(t05Deps, sessionFor(UserRole.OWNER), "Toko Wangi", Dispatchers.Main)
        val cashierVm = T05ViewModel(t05Deps, sessionFor(UserRole.CASHIER), "Toko Wangi", Dispatchers.Main)
        drainMain()

        composeRule.setContent {
            PosParfumTheme {
                val activeVm = if (role == UserRole.OWNER) ownerVm else cashierVm
                T05RootScreen(
                    viewModel = activeVm,
                    userDisplayName = displayName,
                    licenseSummary = sampleLicenseSummary(),
                    currentThemeMode = PosThemeMode.SYSTEM,
                    onSelectThemeMode = {},
                    userManagementViewModel = userVm,
                    onOpenQrActivation = {},
                    onOpenStoreProfile = {},
                    onExitWorkspace = {},
                    onLogout = {}
                )
            }
        }
        composeRule.waitForIdle()

        // OWNER: click account icon -> sheet displays ONLY read-only identity & license status
        composeRule.onNodeWithTag("t05_account_menu_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t05_account_sheet").assertIsDisplayed()
        composeRule.onNodeWithText("Informasi Akun").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_account_sheet_name")
            .assertIsDisplayed()
            .assertTextEquals("Owner Toko")
        composeRule.onNodeWithTag("t05_account_sheet_role")
            .assertIsDisplayed()
            .assertTextEquals("Pemilik Toko (OWNER)")
        composeRule.onNodeWithTag("t05_account_sheet_store")
            .assertIsDisplayed()
            .assertTextEquals("Toko Wangi")
        composeRule.onNodeWithTag("t05_account_sheet_license_status")
            .assertIsDisplayed()
            .assertTextEquals("Aktif • 30 hr")

        // Operational menus & buttons must NOT exist in the Account sheet
        listOf(
            "t05_sheet_users_button",
            "t05_sheet_license_button",
            "t05_sheet_qr_button",
            "t05_sheet_profile_button",
            "t05_sheet_logout_button",
            "t05_theme_light",
            "t05_theme_dark",
            "t05_theme_system"
        ).forEach { tag ->
            composeRule.onAllNodesWithTag(tag).assertCountEquals(0)
        }
        listOf(
            "Tema Aplikasi",
            "Pengguna & Hak Akses",
            "Status Lisensi & Hak Akses",
            "Aktivasi / Perpanjang QR",
            "Edit Profil Toko & Struk",
            "Keluar dari Sesi"
        ).forEach { text ->
            composeRule.onAllNodesWithText(text).assertCountEquals(0)
        }

        // Switch to CASHIER session and re-open Account sheet
        composeRule.runOnIdle {
            role = UserRole.CASHIER
            displayName = "Kasir Satu"
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t05_account_menu_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t05_account_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_account_sheet_name")
            .assertIsDisplayed()
            .assertTextEquals("Kasir Satu")
        composeRule.onNodeWithTag("t05_account_sheet_role")
            .assertIsDisplayed()
            .assertTextEquals("Kasir")
        composeRule.onNodeWithTag("t05_account_sheet_store")
            .assertIsDisplayed()
            .assertTextEquals("Toko Wangi")
        composeRule.onNodeWithTag("t05_account_sheet_license_status")
            .assertIsDisplayed()
            .assertTextEquals("Aktif • 30 hr")
        composeRule.onAllNodesWithTag("t05_sheet_users_button").assertCountEquals(0)
        composeRule.onAllNodesWithTag("t05_sheet_logout_button").assertCountEquals(0)
    }

    @Test
    fun rootScreenReturningToLainnyaFromBerandaAlwaysShowsMainMenu() {
        val t05Vm = T05ViewModel(buildT05Deps(), sessionFor(UserRole.OWNER), "Toko Wangi", Dispatchers.Main)
        val userVm = UserManagementViewModel(buildUserDeps(), sessionFor(UserRole.OWNER), Dispatchers.Main)
        drainMain()

        composeRule.setContent {
            PosParfumTheme {
                T05RootScreen(
                    viewModel = t05Vm,
                    userDisplayName = "Owner Toko",
                    licenseSummary = sampleLicenseSummary(),
                    currentThemeMode = PosThemeMode.SYSTEM,
                    onSelectThemeMode = {},
                    userManagementViewModel = userVm,
                    onOpenQrActivation = {},
                    onOpenStoreProfile = {},
                    onExitWorkspace = {},
                    onLogout = {}
                )
            }
        }
        composeRule.waitForIdle()

        // 1. Lainnya -> open a category -> verify category detail is shown
        composeRule.onNodeWithTag("t05_nav_lainnya").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t05_lainnya_screen").assertIsDisplayed()
        composeRule.onNodeWithTag(LainnyaCategory.EMPLOYEES_ACCESS.testTag).performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t05_lainnya_category_detail_employees_access").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_lainnya_users").assertIsDisplayed()

        // 2. Navigate to Beranda tab
        composeRule.onNodeWithTag("t05_nav_beranda").performClick()
        composeRule.waitForIdle()

        // 3. Navigate back to Lainnya tab -> MUST show main 7-category menu, NOT old category detail
        composeRule.onNodeWithTag("t05_nav_lainnya").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t05_lainnya_screen").assertIsDisplayed()
        composeRule.onAllNodesWithTag("t05_lainnya_category_detail_screen").assertCountEquals(0)
        LainnyaCategory.entries.forEach { category ->
            composeRule.onNodeWithTag(category.testTag).performScrollTo().assertIsDisplayed()
        }

        // 4. Open another category and verify Back still returns to main Lainnya menu
        composeRule.onNodeWithTag(LainnyaCategory.APPEARANCE.testTag).performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t05_lainnya_category_detail_appearance").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_lainnya_sub_back").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t05_lainnya_screen").assertIsDisplayed()
    }
}
