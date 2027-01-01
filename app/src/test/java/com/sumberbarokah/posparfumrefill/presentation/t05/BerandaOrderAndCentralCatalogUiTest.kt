package com.sumberbarokah.posparfumrefill.presentation.t05

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.ItemPricingEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LocalFragranceProfileEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ProductAliasEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ProductCatalogEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantEntity
import com.sumberbarokah.posparfumrefill.data.repository.RoomCartRepository
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.cart.CartCatalogOption
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogSearchItem
import com.sumberbarokah.posparfumrefill.domain.catalog.DashboardSalesSummary
import com.sumberbarokah.posparfumrefill.domain.catalog.ProductType
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogAccessState
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogDisplayItem
import com.sumberbarokah.posparfumrefill.domain.license.LicenseEntitlement
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.pricing.PriceType
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t04.LicenseSummaryUi
import com.sumberbarokah.posparfumrefill.presentation.t07.T07CartScreen
import com.sumberbarokah.posparfumrefill.presentation.t07.T07UiState
import com.sumberbarokah.posparfumrefill.presentation.t15.T15CentralCatalogScreen
import com.sumberbarokah.posparfumrefill.presentation.t15.T15UiState
import com.sumberbarokah.posparfumrefill.presentation.theme.PosParfumTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BerandaOrderAndCentralCatalogUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var database: PosParfumDatabase

    private val testSession = SessionContext(
        tenantId = TenantId("tenant-ui-rev"),
        userId = UserId("owner-ui-rev"),
        role = UserRole.OWNER,
        deviceId = DeviceId("dev-ui-rev"),
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("CENTRAL_CATALOG"),
            clockAnomaly = false,
            verifiedAtEpochMillis = 1_798_000_000_000L
        ),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.OWNER),
        isAuthenticated = true
    )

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

    @Test
    fun beranda_elegantGreenDashboard_showsHeaderStatsChartSearchTriggerAndHidesCatalogList_phoneAndTablet() {
        val catalogItems = listOf(
            CatalogSearchItem(
                productId = ProductId("prod-1"),
                productType = ProductType.FRAGRANCE,
                productName = "Baccarat Rouge 540",
                brand = "MFK",
                localDisplayName = "Baccarat Merah Lokal",
                fragranceFamily = "Amber Floral",
                topNotes = "Saffron",
                middleNotes = "Amberwood",
                baseNotes = "Cedar",
                overallNotes = "Sweet Amber",
                aliases = emptyList(),
                isActive = true,
                linkedInventoryItemId = null,
                linkedInventoryCategory = null,
                unitType = UnitType.ML,
                activeSellPrice = Rupiah(5_000),
                activePriceType = PriceType.SEED_SELL_PER_ML,
                gender = "Unisex"
            )
        )
        val dailyPoints = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min").mapIndexed { idx, label ->
            com.sumberbarokah.posparfumrefill.domain.catalog.DailySalesPoint(
                dateEpochDay = 20_400L + idx,
                dayShortLabel = label,
                dateLabel = "${14 + idx} Des 2026",
                totalSalesIdr = if (idx == 6) 150_000L else (idx + 1) * 25_000L,
                transactionCount = idx + 1,
                isToday = idx == 6
            )
        }
        val t05State = T05UiState(
            session = testSession,
            storeName = "Toko Parfum Jaya",
            searchQuery = "Baccarat",
            selectedTypeFilter = ProductType.FRAGRANCE,
            catalogItems = catalogItems,
            allActiveCatalogCount = 1,
            unpricedActiveCatalogCount = 0,
            dashboardSalesSummary = DashboardSalesSummary(
                todaySalesTotalIdr = 150_000L,
                monthSalesTotalIdr = 1_250_000L,
                todayTransactionCount = 3,
                monthTransactionCount = 24,
                topSellingAroma = null,
                leastSellingAroma = null,
                aromaPerformanceList = emptyList(),
                recentTransactions = emptyList(),
                dailySalesLast7Days = dailyPoints,
                sevenDayTrendPercent = 18,
                stockStatusCounts = com.sumberbarokah.posparfumrefill.domain.catalog.InventoryStockStatusCounts(
                    activeItemCount = 8,
                    outOfStockItemCount = 1
                )
            )
        )
        val licenseSummary = LicenseSummaryUi(
            status = SubscriptionStatus.ACTIVE,
            planCode = PlanCode.PREMIUM,
            isDemoActive = false,
            isTransactionAllowed = true,
            isNotYetActive = false,
            recoveryMode = false,
            clockAnomaly = false,
            demoExpiresAtEpochMillis = null,
            paidPeriodStartedAtEpochMillis = 1_797_000_000_000L,
            paidPeriodExpiresAtEpochMillis = 1_800_000_000_000L,
            graceExpiresAtEpochMillis = null,
            lastVerifiedAtEpochMillis = 1_798_000_000_000L,
            lastSequence = 1L,
            remainingDays = 30L,
            entitlements = setOf(LicenseEntitlement.CENTRAL_CATALOG)
        )

        var isWide by mutableStateOf(false)
        var themeMode by mutableStateOf(com.sumberbarokah.posparfumrefill.presentation.theme.PosThemeMode.LIGHT)
        var currentState by mutableStateOf(t05State)
        var catalogOpenedCount = 0
        var pricingOpenedCount = 0
        var cartOpenedCount = 0
        var licenseOpenedCount = 0
        var searchSubmittedCount = 0
        var appliedFilterCount = 0
        var resetFilterCount = 0
        val recordedQueries = mutableListOf<String>()

        composeRule.setContent {
            PosParfumTheme(themeMode = themeMode) {
                WorkspaceBerandaScreen(
                    state = currentState,
                    licenseSummary = licenseSummary,
                    isWide = isWide,
                    userDisplayName = "Pemilik Jaya",
                    onOpenCatalogInLainnya = { catalogOpenedCount += 1 },
                    onOpenUnpricedCatalog = { pricingOpenedCount += 1 },
                    onOpenCart = { cartOpenedCount += 1 },
                    onOpenLicenseStatus = { licenseOpenedCount += 1 },
                    onSearchQueryChange = { query ->
                        recordedQueries += query
                        currentState = currentState.copy(searchQuery = query)
                    },
                    onSubmitSearch = { searchSubmittedCount += 1 },
                    onApplyCatalogFilters = { type, unpriced, gender, family, includeInactive, sort ->
                        appliedFilterCount += 1
                        currentState = currentState.copy(
                            selectedTypeFilter = type,
                            unpricedOnly = unpriced,
                            selectedGenderFilter = gender,
                            selectedFamilyFilter = family,
                            includeInactive = includeInactive,
                            sortOption = sort
                        )
                    },
                    onResetAllFilters = {
                        resetFilterCount += 1
                        currentState = currentState.copy(
                            selectedTypeFilter = null,
                            unpricedOnly = false,
                            selectedGenderFilter = null,
                            selectedFamilyFilter = null,
                            includeInactive = false,
                            sortOption = com.sumberbarokah.posparfumrefill.domain.catalog.CatalogSortOption.DEFAULT
                        )
                    },
                    onDismissBanner = {}
                )
            }
        }

        // Elegant Green Header, Greeting, Subscription Strip, and restored Search Bar (NO large Store Card)
        composeRule.onNodeWithTag("t05_home_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_home_app_header").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_home_app_name").assertIsDisplayed()
        composeRule.onNodeWithText("POS Parfum").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_home_greeting_name").assertIsDisplayed()
        composeRule.onAllNodesWithTag("t05_home_store_card").assertCountEquals(0)
        composeRule.onNodeWithTag("t05_home_subscription_strip").assertIsDisplayed()
        composeRule.onNodeWithText("30 hari tersisa").assertIsDisplayed()
        composeRule.onNodeWithText("Premium").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_home_subscription_detail_button").performClick()
        assertEquals(1, licenseOpenedCount)
        composeRule.onAllNodesWithTag("t05_home_notification_badge", useUnmergedTree = true).assertCountEquals(0)

        // Restored Search Bar interactions: query update, clear, IME Search submit, and Filter Bottom Sheet
        composeRule.onNodeWithTag("t05_home_search_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_home_search_input").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_home_filter_button").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_home_search_input").performTextReplacement("Oud Wood")
        composeRule.waitForIdle()
        assertEquals("Oud Wood", recordedQueries.lastOrNull())
        composeRule.onNodeWithTag("t05_home_search_input").performImeAction()
        composeRule.waitForIdle()
        assertEquals(1, searchSubmittedCount)
        composeRule.onNodeWithTag("t05_home_search_clear").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals("", currentState.searchQuery)
        composeRule.onNodeWithTag("t05_home_filter_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t05_filter_bottom_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_filter_apply_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, appliedFilterCount)
        assertEquals(2, searchSubmittedCount)

        // Catalog list cards, permanent filter chips, & catalog operational summary must NOT be rendered inside Dashboard
        composeRule.onAllNodesWithTag("t05_active_filter_chips_row").assertCountEquals(0)
        composeRule.onAllNodesWithText("Baccarat Rouge 540").assertCountEquals(0)
        composeRule.onAllNodesWithText("Katalog Aktif").assertCountEquals(0)
        composeRule.onAllNodesWithText("Operasional Katalog & Harga").assertCountEquals(0)

        // 4 Stat Cards + 7-Day Sales Chart + Primary CTA "Tambah Pesanan"
        composeRule.onNodeWithTag("t05_home_today_sales_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Penjualan Hari Ini").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_home_transactions_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("t05_home_month_sales_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Omzet Bulan Ini").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_home_stock_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Stok Habis").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_home_sales_chart_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("t05_home_chart_trend_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_home_chart_canvas").performClick()
        composeRule.onNodeWithTag("t05_home_chart_tooltip").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_home_add_order_button").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(1, cartOpenedCount)

        // Existing Catalog & Pricing shortcuts remain functional
        composeRule.onNodeWithTag("t05_home_shortcut_catalog").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(1, catalogOpenedCount)
        composeRule.onNodeWithTag("t05_home_shortcut_pricing").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(1, pricingOpenedCount)

        // Tablet & Dark Mode verification
        composeRule.runOnIdle {
            isWide = true
            themeMode = com.sumberbarokah.posparfumrefill.presentation.theme.PosThemeMode.DARK
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t05_home_search_bar").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithText("Baccarat Rouge 540").assertCountEquals(0)
        composeRule.onAllNodesWithText("Operasional Katalog & Harga").assertCountEquals(0)
        composeRule.onNodeWithTag("t05_home_sales_chart_card").performScrollTo().assertIsDisplayed()
    }

    @Test
    @org.robolectric.annotation.Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
    fun beranda_headerLayoutMeasurements_phoneSize() {
        val licenseSummary = LicenseSummaryUi(
            status = SubscriptionStatus.DEMO,
            planCode = PlanCode.BIASA,
            isDemoActive = true,
            isTransactionAllowed = true,
            isNotYetActive = false,
            recoveryMode = false,
            clockAnomaly = false,
            demoExpiresAtEpochMillis = 1_800_000_000_000L,
            paidPeriodStartedAtEpochMillis = null,
            paidPeriodExpiresAtEpochMillis = null,
            graceExpiresAtEpochMillis = null,
            lastVerifiedAtEpochMillis = 1_798_000_000_000L,
            lastSequence = 1L,
            remainingDays = 14L,
            entitlements = emptySet()
        )
        composeRule.setContent {
            PosParfumTheme(themeMode = com.sumberbarokah.posparfumrefill.presentation.theme.PosThemeMode.LIGHT) {
                WorkspaceBerandaScreen(
                    state = T05UiState(
                        session = testSession,
                        storeName = "Toko Parfum Jaya",
                        dashboardSalesSummary = DashboardSalesSummary(
                            todaySalesTotalIdr = 150_000L,
                            monthSalesTotalIdr = 1_250_000L,
                            todayTransactionCount = 3,
                            monthTransactionCount = 24,
                            stockStatusCounts = com.sumberbarokah.posparfumrefill.domain.catalog.InventoryStockStatusCounts(
                                activeItemCount = 8,
                                outOfStockItemCount = 1
                            )
                        )
                    ),
                    licenseSummary = licenseSummary,
                    isWide = false,
                    userDisplayName = "Ali",
                    onOpenCatalogInLainnya = {},
                    onOpenUnpricedCatalog = {},
                    onOpenCart = {},
                    onDismissBanner = {}
                )
            }
        }
        composeRule.waitForIdle()
        val density = composeRule.density.density
        val headerBounds = composeRule.onNodeWithTag("t05_home_app_header").fetchSemanticsNode().boundsInRoot
        val identityBounds = composeRule.onNodeWithTag("t05_home_identity_row").fetchSemanticsNode().boundsInRoot
        val appNameBounds = composeRule.onNodeWithTag("t05_home_app_name").fetchSemanticsNode().boundsInRoot
        val roleBadgeBounds = composeRule.onNodeWithTag("t05_header_role_badge").fetchSemanticsNode().boundsInRoot
        val notifButtonBounds = composeRule.onNodeWithTag("t05_home_notification_button").fetchSemanticsNode().boundsInRoot
        val subStripBounds = composeRule.onNodeWithTag("t05_home_subscription_strip").fetchSemanticsNode().boundsInRoot
        val searchBarBounds = composeRule.onNodeWithTag("t05_home_search_bar").fetchSemanticsNode().boundsInRoot
        val statCardBounds = composeRule.onNodeWithTag("t05_home_today_sales_card").fetchSemanticsNode().boundsInRoot
        val chartBounds = composeRule.onNodeWithTag("t05_home_sales_chart_card").fetchSemanticsNode().boundsInRoot

        val headerHeightDp = headerBounds.height / density
        val toolbarHeightDp = identityBounds.height / density
        val subStripHeightDp = subStripBounds.height / density
        val searchBarHeightDp = searchBarBounds.height / density
        val statCardHeightDp = statCardBounds.height / density

        // Search Bar must be displayed on Beranda with exact historical 52-56dp height
        composeRule.onNodeWithTag("t05_home_search_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_home_search_input").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_home_filter_button").assertIsDisplayed()
        assertTrue(
            "Expected searchBarHeightDp in 52..56dp, got $searchBarHeightDp",
            searchBarHeightDp in 52f..56f
        )

        // Header app name must fit completely on 1 line without ellipsis or overlap at 360dp
        val appNameLayouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        composeRule.onNodeWithTag("t05_home_app_name").fetchSemanticsNode()
            .config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult]
            .action?.invoke(appNameLayouts)
        assertTrue(appNameLayouts.isNotEmpty())
        val layout = appNameLayouts.first()
        assertEquals(1, layout.lineCount)
        assertEquals(false, layout.isLineEllipsized(0))
        assertEquals("POS Parfum".length, layout.getLineEnd(0))
        assertTrue(appNameBounds.right <= roleBadgeBounds.left + 1f)
        assertTrue(roleBadgeBounds.right <= notifButtonBounds.left + 1f)

        // Strict vertical ordering before scroll: Header -> SubscriptionStrip -> SearchBar -> StatCards -> Chart
        assertTrue(headerBounds.bottom <= subStripBounds.top + 1f)
        assertTrue(subStripBounds.bottom <= searchBarBounds.top + 1f)
        assertTrue(searchBarBounds.bottom <= statCardBounds.top + 1f)
        assertTrue(statCardBounds.bottom <= chartBounds.top + 1f)

        // Horizontal stat card geometry: icon strictly left of text column across all 4 cards
        listOf(
            "t05_home_today_sales_card",
            "t05_home_transactions_card",
            "t05_home_month_sales_card",
            "t05_home_stock_card"
        ).forEach { cardTag ->
            val iconBounds = composeRule.onNodeWithTag("${cardTag}_icon", useUnmergedTree = true)
                .fetchSemanticsNode().boundsInRoot
            val textBounds = composeRule.onNodeWithTag("${cardTag}_text", useUnmergedTree = true)
                .fetchSemanticsNode().boundsInRoot
            assertTrue("Expected $cardTag icon left of text", iconBounds.right <= textBounds.left + 1f)
        }

        composeRule.onNodeWithTag("t05_home_add_order_button").performScrollTo().assertIsDisplayed()
        val ctaBoundsAfterScroll = composeRule.onNodeWithTag("t05_home_add_order_button").fetchSemanticsNode().boundsInRoot
        val chartBoundsAfterScroll = composeRule.onNodeWithTag("t05_home_sales_chart_card").fetchSemanticsNode().boundsInRoot
        val ctaHeightDp = ctaBoundsAfterScroll.height / density

        composeRule.onAllNodesWithTag("t05_home_store_card").assertCountEquals(0)
        assertTrue(toolbarHeightDp in 55f..57f)
        assertTrue(headerHeightDp in 118f..135f)
        assertTrue(subStripHeightDp in 64f..66f)
        assertTrue(statCardHeightDp >= 84f)
        assertTrue(ctaHeightDp >= 54f)
        assertTrue(chartBoundsAfterScroll.bottom <= ctaBoundsAfterScroll.top + 1f)

        composeRule.onNodeWithTag("t05_home_app_header").performScrollTo()
        composeRule.onNodeWithText("POS Parfum").assertIsDisplayed()
        composeRule.onNodeWithText("Assalamu'alaikum,").assertIsDisplayed()
        composeRule.onNodeWithText("Ali").assertIsDisplayed()
        composeRule.onNodeWithText("Status Langganan").assertIsDisplayed()
        composeRule.onNodeWithText("14 hari tersisa").assertIsDisplayed()
        composeRule.onNodeWithText("Demo").assertIsDisplayed()
        composeRule.onNodeWithText("Detail").assertIsDisplayed()
    }

    @Test
    fun beranda_salesChartAndNotifications_renderEmptyErrorLoadingAndRealBadgeStates() {
        var isLoading by mutableStateOf(true)
        var salesError by mutableStateOf<String?>(null)
        var summary by mutableStateOf<DashboardSalesSummary?>(null)
        var alertLicense by mutableStateOf<LicenseSummaryUi?>(
            LicenseSummaryUi(
                status = SubscriptionStatus.GRACE_PERIOD,
                planCode = PlanCode.PREMIUM,
                isDemoActive = false,
                isTransactionAllowed = true,
                isNotYetActive = false,
                recoveryMode = false,
                clockAnomaly = false,
                demoExpiresAtEpochMillis = null,
                paidPeriodStartedAtEpochMillis = 1_795_000_000_000L,
                paidPeriodExpiresAtEpochMillis = 1_797_900_000_000L,
                graceExpiresAtEpochMillis = 1_798_500_000_000L,
                lastVerifiedAtEpochMillis = 1_798_000_000_000L,
                lastSequence = 1L,
                remainingDays = 2L,
                entitlements = emptySet()
            )
        )
        var retryCount = 0

        composeRule.setContent {
            PosParfumTheme {
                WorkspaceBerandaScreen(
                    state = T05UiState(
                        session = testSession,
                        storeName = "Toko Parfum Jaya",
                        isLoading = isLoading,
                        dashboardSalesError = salesError,
                        dashboardSalesSummary = summary
                    ),
                    licenseSummary = alertLicense,
                    isWide = false,
                    userDisplayName = "Pemilik Jaya",
                    onOpenCatalogInLainnya = {},
                    onOpenUnpricedCatalog = {},
                    onRetryLoad = { retryCount += 1 },
                    onDismissBanner = {}
                )
            }
        }

        // Loading skeleton + real notification badge (active license grace alert)
        composeRule.onNodeWithTag("t05_home_notification_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("t05_home_chart_loading").performScrollTo().assertIsDisplayed()

        // Error state + Retry button
        composeRule.runOnIdle {
            isLoading = false
            salesError = "Koneksi database lokal terganggu"
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t05_home_chart_error").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("t05_home_chart_retry_button").performClick()
        assertEquals(1, retryCount)

        // Empty state (no transactions recorded -> no fake trend badge, honest empty text)
        composeRule.runOnIdle {
            salesError = null
            alertLicense = null
            summary = DashboardSalesSummary()
        }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("t05_home_notification_badge", useUnmergedTree = true).assertCountEquals(0)
        composeRule.onAllNodesWithTag("t05_home_chart_trend_badge").assertCountEquals(0)
        composeRule.onNodeWithTag("t05_home_chart_empty").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Belum ada data penjualan").assertIsDisplayed()

        // Tapping notification bell shows honest empty sheet when no alerts exist
        composeRule.onNodeWithTag("t05_home_notification_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("t05_home_notifications_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_home_notifications_empty").assertIsDisplayed()
    }

    @Test
    fun orderFormDialog_hidesPerfumesUntilSearch_searchesLocalAndStoreWithFilter_preservesConfirmation() {
        val localPerfume = CartCatalogOption(
            productId = ProductId("loc-1"),
            inventoryItemId = null,
            productName = "Parfum Cendana Toko",
            brand = "Rumah Aroma",
            productType = ProductType.FRAGRANCE,
            unitType = UnitType.ML,
            sellPrice = Rupiah(4_000),
            localDisplayName = "Cendana Keraton Lokal",
            gender = "Pria",
            fragranceFamily = "Woody",
            searchKeywords = "Sandalwood Musk Hangat"
        )
        val centralPerfume = CartCatalogOption(
            productId = ProductId("cen-1"),
            inventoryItemId = null,
            productName = "Parfum Mawar Elegan",
            brand = "Maison",
            productType = ProductType.FRAGRANCE,
            unitType = UnitType.ML,
            sellPrice = Rupiah(6_000),
            localDisplayName = null,
            gender = "Wanita",
            fragranceFamily = "Floral",
            searchKeywords = "Rose Bergamot"
        )
        val bottleOption = CartCatalogOption(
            productId = ProductId("bot-1"),
            inventoryItemId = null,
            productName = "Botol Kaca 30ml",
            brand = null,
            productType = ProductType.BOTTLE,
            unitType = UnitType.UNIT,
            sellPrice = Rupiah(15_000)
        )

        var addedOption: CartCatalogOption? = null
        var addedType: SaleItemType? = null
        var addedQty: Int? = null
        var addedFillMl: Int? = null
        var addedWash: Boolean? = null

        composeRule.setContent {
            PosParfumTheme {
                T07CartScreen(
                    state = T07UiState(
                        session = testSession,
                        cartId = "cart-1",
                        catalogOptions = listOf(localPerfume, centralPerfume, bottleOption),
                        isMethanolWashAvailable = true,
                        showAddItemDialog = true
                    ),
                    isWide = false,
                    onOpenAddItem = {},
                    onCloseAddItem = {},
                    onAddCatalogItem = { opt, type, qty, fillMl, wash ->
                        addedOption = opt
                        addedType = type
                        addedQty = qty
                        addedFillMl = fillMl
                        addedWash = wash
                    },
                    onUpdateQuantity = { _, _ -> },
                    onToggleWash = { _, _ -> },
                    onRemoveLine = {},
                    onDismissBanner = {}
                )
            }
        }

        // Initial open: list must NOT be displayed; prompt + search + Filter button are displayed
        composeRule.onNodeWithTag("t07_add_search_input").assertIsDisplayed()
        composeRule.onNodeWithTag("t07_add_filter_button").assertIsDisplayed()
        composeRule.onNodeWithTag("t07_add_search_prompt").assertIsDisplayed()
        composeRule.onAllNodesWithTag("t07_add_results_list").assertCountEquals(0)
        composeRule.onAllNodesWithText("Parfum Cendana Toko").assertCountEquals(0)
        composeRule.onAllNodesWithText("Parfum Mawar Elegan").assertCountEquals(0)
        composeRule.onAllNodesWithText("Botol Kaca 30ml").assertCountEquals(0)

        // Open dedicated Filter button and apply Pria + Woody + Fragrance
        composeRule.onNodeWithTag("t07_add_filter_button").performClick()
        composeRule.onNodeWithTag("t07_add_filter_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("t07_filter_fragrance").performScrollTo().performClick()
        composeRule.onNodeWithTag("t07_filter_gender_pria").performScrollTo().performClick()
        composeRule.onNodeWithTag("t07_filter_family_woody").performScrollTo().performClick()
        composeRule.onNodeWithTag("t07_filter_apply_button").performClick()

        // Results remain hidden while search query is empty
        composeRule.onAllNodesWithTag("t07_add_results_list").assertCountEquals(0)
        composeRule.onNodeWithTag("t07_add_search_prompt").assertIsDisplayed()

        // Enter search query matching local display name / notes -> local perfume appears, floral perfume filtered out
        composeRule.onNodeWithTag("t07_add_search_input").performTextReplacement("Keraton")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t07_add_results_list").assertIsDisplayed()
        composeRule.onNodeWithTag("t07_add_option_loc-1").assertIsDisplayed()
        composeRule.onAllNodesWithTag("t07_add_option_cen-1").assertCountEquals(0)

        // Select item & confirm: business logic & callback remain identical
        composeRule.onNodeWithTag("t07_add_option_loc-1").performClick()
        composeRule.onNodeWithTag("t07_add_selected_summary").assertIsDisplayed()
        composeRule.onNodeWithTag("t07_add_dialog_confirm").performClick()

        assertEquals(localPerfume.productId, addedOption?.productId)
        assertEquals(SaleItemType.REFILL, addedType)
        assertEquals(1, addedQty)
        assertEquals(30, addedFillMl)
        assertEquals(false, addedWash)
    }

    @Test
    fun roomCartRepository_listCatalogOptions_includesLocalPerfumeMetadata() = runBlocking {
        val tenantId = TenantId("tenant-repo")
        val now = 1_798_000_000_000L
        database.tenantCoreDao().insertTenant(
            TenantEntity(
                id = tenantId.value,
                tenantCode = "TK-REPO",
                storeName = "Toko Uji",
                ownerName = "Pemilik Uji",
                whatsapp = "0812",
                status = TenantStatus.ACTIVE,
                registeredAt = now,
                createdAt = now,
                updatedAt = now
            )
        )
        database.t05CatalogRecipeDao().insertProduct(
            ProductCatalogEntity(
                id = "local-fragrance-1",
                tenantId = tenantId.value,
                productType = ProductType.FRAGRANCE.name,
                productName = "Melati Keraton",
                brand = "Lokal Nusantara",
                isActive = 1,
                createdAt = now,
                updatedAt = now
            )
        )
        database.t05CatalogRecipeDao().insertFragranceProfile(
            LocalFragranceProfileEntity(
                id = "prof-1",
                tenantId = tenantId.value,
                productId = "local-fragrance-1",
                centralCatalogItemId = null,
                localDisplayName = "Jasminum Lokal Spesial",
                localAlias = "Melati Keraton",
                releaseYear = null,
                gender = "Wanita",
                fragranceFamily = "Floral",
                topNotes = "Green Tea",
                middleNotes = "Jasmine",
                baseNotes = "White Musk",
                overallNotes = "Segar Lembut",
                seasonRecommendation = "Panas",
                timeOfDayRecommendation = "Siang",
                isActive = 1
            )
        )
        database.t05CatalogRecipeDao().insertProductAliases(
            listOf(
                ProductAliasEntity(
                    id = "alias-1",
                    tenantId = tenantId.value,
                    productId = "local-fragrance-1",
                    aliasText = "Putri Keraton",
                    normalizedAlias = "putri keraton",
                    createdAt = now
                )
            )
        )
        database.t05CatalogRecipeDao().insertItemPricing(
            ItemPricingEntity(
                id = "price-1",
                tenantId = tenantId.value,
                productId = "local-fragrance-1",
                inventoryItemId = null,
                priceType = PriceType.SEED_SELL_PER_ML.name,
                sellPrice = 3_500L,
                effectiveFrom = now,
                effectiveUntil = null,
                isActive = 1,
                createdAt = now
            )
        )

        val repo = RoomCartRepository(database)
        val result = repo.listCatalogOptions(tenantId)
        assertTrue(result is DomainResult.Success)
        val options = (result as DomainResult.Success).data
        assertEquals(1, options.size)
        val item = options.first()
        assertEquals("Melati Keraton", item.productName)
        assertEquals("Jasminum Lokal Spesial", item.localDisplayName)
        assertEquals("Wanita", item.gender)
        assertEquals("Floral", item.fragranceFamily)
        assertTrue(item.searchKeywords.contains("Jasmine"))
        assertTrue(item.searchKeywords.contains("Putri Keraton"))
    }

    @Test
    fun centralCatalogScreen_hidesPermanentFilterChips_opensAllCriteriaInFilterSheet_phoneAndTablet() {
        val sampleItem = CentralCatalogDisplayItem(
            uuidInternal = "uuid-1",
            brand = "Dior",
            name = "Dior Sauvage",
            gender = "Pria",
            fragranceFamily = "Woody",
            topNotes = "Bergamot",
            middleNotes = "Pepper",
            baseNotes = "Ambroxan",
            displayOverallNotes = "Fresh Spicy Woody",
            seasonRecommendation = "Panas",
            timeOfDayRecommendation = "Siang",
            isSelectedByTenant = true,
            linkedProductId = ProductId("p-1"),
            activeSellPricePerMl = Rupiah(5_000)
        )
        val state = T15UiState(
            accessState = CentralCatalogAccessState.Unlocked(
                catalogVersion = "2026.01",
                recordCount = 3000,
                isSimulationBadgeVisible = false,
                simulationBadgeText = null
            ),
            items = listOf(sampleItem),
            totalMatching = 1,
            totalCatalogRecords = 3000,
            availableGenders = listOf("Pria", "Wanita"),
            availableFamilies = listOf("Woody", "Floral"),
            availableSeasons = listOf("Panas", "Hujan"),
            availableTimes = listOf("Siang", "Malam")
        )

        var appliedStatus: Boolean? = null
        var appliedGender: String? = null
        var appliedFamily: String? = null
        var appliedSeason: String? = null
        var appliedTime: String? = null
        var applyCallCount = 0
        var isWide by mutableStateOf(false)

        composeRule.setContent {
            PosParfumTheme {
                T15CentralCatalogScreen(
                    state = state,
                    isWide = isWide,
                    onRefresh = {},
                    onSearchQueryChange = {},
                    onSelectStatusFilter = {},
                    onSelectGender = {},
                    onSelectFamily = {},
                    onSelectSeason = {},
                    onSelectTime = {},
                    onResetFilters = {},
                    onLoadNextPage = {},
                    onOpenDetail = {},
                    onCloseDetail = {},
                    onToggleSelection = { _, _ -> },
                    onOpenUnpricedScreen = {},
                    onOpenQrActivation = null,
                    onDismissBanner = {},
                    onApplyFilters = { s, g, f, se, t ->
                        appliedStatus = s
                        appliedGender = g
                        appliedFamily = f
                        appliedSeason = se
                        appliedTime = t
                        applyCallCount += 1
                    }
                )
            }
        }

        // Permanent filter rows/chips must NOT be rendered on the main screen
        composeRule.onNodeWithTag("t15_search_input").assertIsDisplayed()
        composeRule.onNodeWithTag("t15_filter_button").assertIsDisplayed()
        composeRule.onAllNodesWithText("Dipilih Toko").assertCountEquals(0)
        composeRule.onAllNodesWithText("Belum Dipilih").assertCountEquals(0)
        composeRule.onAllNodesWithText("Semua").assertCountEquals(0)
        composeRule.onAllNodesWithText("Reset Filter").assertCountEquals(0)
        composeRule.onNodeWithText("Dior Sauvage").assertIsDisplayed()

        // Also check tablet width before opening filter sheet
        composeRule.runOnIdle { isWide = true }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("Dipilih Toko").assertCountEquals(0)
        composeRule.onAllNodesWithText("Belum Dipilih").assertCountEquals(0)

        // Pressing Filter button opens ModalBottomSheet containing all criteria
        composeRule.onNodeWithTag("t15_filter_button").performClick()
        composeRule.onNodeWithTag("t15_filter_bottom_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("t15_filter_status_selected").performScrollTo().performClick()
        composeRule.onNodeWithTag("t15_filter_gender_pria").performScrollTo().performClick()
        composeRule.onNodeWithTag("t15_filter_time_siang").performScrollTo().performClick()
        composeRule.onNodeWithTag("t15_filter_season_panas").performScrollTo().performClick()
        composeRule.onNodeWithTag("t15_filter_family_woody").performScrollTo().performClick()
        composeRule.onNodeWithTag("t15_filter_apply_button").performClick()

        assertEquals(1, applyCallCount)
        assertEquals(true, appliedStatus)
        assertEquals("Pria", appliedGender)
        assertEquals("Woody", appliedFamily)
        assertEquals("Panas", appliedSeason)
        assertEquals("Siang", appliedTime)
        assertNotNull(appliedGender)
    }

    @Test
    fun centralCatalogScreen_compactRowShowsAddOrAddedStatus_andHidesLongMetadata() {
        val selectedItem = CentralCatalogDisplayItem(
            uuidInternal = "uuid-selected",
            brand = "Dior",
            name = "Sauvage Elixir",
            gender = "Pria",
            fragranceFamily = "Woody",
            topNotes = "Cinnamon, Nutmeg, Cardamom, Grapefruit",
            middleNotes = "Lavender",
            baseNotes = "Licorice, Sandalwood, Amber",
            displayOverallNotes = "Spicy Warm Woody Aromatic",
            seasonRecommendation = "Hujan",
            timeOfDayRecommendation = "Malam",
            isSelectedByTenant = true,
            linkedProductId = ProductId("p-sel"),
            activeSellPricePerMl = Rupiah(6_000)
        )
        val unselectedItem = CentralCatalogDisplayItem(
            uuidInternal = "uuid-unselected",
            brand = "Chanel",
            name = "Bleu de Chanel",
            gender = "Pria",
            fragranceFamily = "Citrus Woody",
            topNotes = "Grapefruit, Lemon",
            middleNotes = "Ginger",
            baseNotes = "Incense, Vetiver",
            displayOverallNotes = "Fresh Citrus Woody",
            seasonRecommendation = "Panas",
            timeOfDayRecommendation = "Siang",
            isSelectedByTenant = false,
            linkedProductId = null,
            activeSellPricePerMl = null
        )
        val state = T15UiState(
            accessState = CentralCatalogAccessState.Unlocked(
                catalogVersion = "2026.01",
                recordCount = 3000,
                isSimulationBadgeVisible = false,
                simulationBadgeText = null
            ),
            items = listOf(selectedItem, unselectedItem),
            totalMatching = 2,
            totalCatalogRecords = 3000
        )

        var toggledItemUuid: String? = null
        var toggledTargetState: Boolean? = null
        var openedDetailUuid: String? = null

        composeRule.setContent {
            PosParfumTheme {
                T15CentralCatalogScreen(
                    state = state,
                    isWide = false,
                    onRefresh = {},
                    onSearchQueryChange = {},
                    onSelectStatusFilter = {},
                    onSelectGender = {},
                    onSelectFamily = {},
                    onSelectSeason = {},
                    onSelectTime = {},
                    onResetFilters = {},
                    onLoadNextPage = {},
                    onOpenDetail = { openedDetailUuid = it.uuidInternal },
                    onCloseDetail = {},
                    onToggleSelection = { item, enable ->
                        toggledItemUuid = item.uuidInternal
                        toggledTargetState = enable
                    },
                    onOpenUnpricedScreen = {},
                    onOpenQrActivation = null,
                    onDismissBanner = {}
                )
            }
        }

        // Selected item displays "Sudah ditambahkan" without old switch or "Aktif di Toko"
        composeRule.onNodeWithText("Dior").assertIsDisplayed()
        composeRule.onNodeWithText("Sauvage Elixir").assertIsDisplayed()
        composeRule.onNodeWithText("Pria • Woody").assertIsDisplayed()
        composeRule.onNodeWithText("Spicy Warm Woody Aromatic").assertIsDisplayed()
        composeRule.onNodeWithTag("t15_added_item_status").assertIsDisplayed()
        composeRule.onNodeWithText("Sudah ditambahkan").assertIsDisplayed()
        composeRule.onAllNodesWithTag("t15_toggle_item_switch").assertCountEquals(0)
        composeRule.onAllNodesWithText("Aktif di Toko").assertCountEquals(0)

        // Season & time recommendations must not appear on the list row
        composeRule.onAllNodesWithText("Hujan", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("Malam", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("Panas", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("Siang", substring = true).assertCountEquals(0)

        // Unselected item displays "Tambahkan" button and triggers activation
        composeRule.onNodeWithText("Bleu de Chanel").assertIsDisplayed()
        composeRule.onNodeWithTag("t15_add_item_button").assertIsDisplayed().performClick()
        assertEquals("uuid-unselected", toggledItemUuid)
        assertEquals(true, toggledTargetState)

        // Tapping "Sudah ditambahkan" opens detail dialog where deactivation lives
        composeRule.onNodeWithTag("t15_added_item_status").performClick()
        assertEquals("uuid-selected", openedDetailUuid)
    }

    @Test
    fun centralCatalogFilterSheet_multiSelectFamilySearchDraftResetAndCloseWithoutApply() {
        val state = T15UiState(
            accessState = CentralCatalogAccessState.Unlocked(
                catalogVersion = "2026.01",
                recordCount = 4577,
                isSimulationBadgeVisible = false,
                simulationBadgeText = null
            ),
            items = emptyList(),
            totalMatching = 0,
            totalCatalogRecords = 4577,
            availableGenders = listOf("female", "male", "unisex"),
            availableFamilies = listOf("aldehydic", "floral", "white floral", "woody"),
            availableSeasons = listOf("Musim Dingin", "Musim Gugur", "Musim Panas", "Musim Semi"),
            availableTimes = listOf("Malam Hari", "Siang Hari"),
            selectedGender = "female",
            selectedFamilies = setOf("floral")
        )

        var appliedCalls = 0
        var appliedStatus: Boolean? = null
        var appliedGender: String? = null
        var appliedFamilies: Set<String> = emptySet()
        var appliedSeasons: Set<String> = emptySet()
        var appliedTimes: Set<String> = emptySet()
        var legacyResetCalls = 0

        composeRule.setContent {
            PosParfumTheme {
                T15CentralCatalogScreen(
                    state = state,
                    isWide = false,
                    onRefresh = {},
                    onSearchQueryChange = {},
                    onSelectStatusFilter = {},
                    onSelectGender = {},
                    onSelectFamily = {},
                    onSelectSeason = {},
                    onSelectTime = {},
                    onResetFilters = { legacyResetCalls += 1 },
                    onLoadNextPage = {},
                    onOpenDetail = {},
                    onCloseDetail = {},
                    onToggleSelection = { _, _ -> },
                    onOpenUnpricedScreen = {},
                    onOpenQrActivation = null,
                    onDismissBanner = {},
                    onApplyMultiFilters = { status, gender, families, seasons, times ->
                        appliedCalls += 1
                        appliedStatus = status
                        appliedGender = gender
                        appliedFamilies = families
                        appliedSeasons = seasons
                        appliedTimes = times
                    }
                )
            }
        }

        // Open sheet -> press Reset (draft-only) -> Close without Terapkan
        composeRule.onNodeWithTag("t15_filter_button").performClick()
        composeRule.onNodeWithTag("t15_filter_bottom_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("t15_filter_reset_button").performClick()
        composeRule.onNodeWithText("0 aktif").assertIsDisplayed()
        composeRule.onNodeWithTag("t15_filter_close_button").performClick()
        composeRule.waitForIdle()

        // Applied filters must NOT be altered when closing without Terapkan
        assertEquals(0, appliedCalls)
        assertEquals(0, legacyResetCalls)
        composeRule.onNodeWithTag("t15_active_filter_summary").assertIsDisplayed()
        composeRule.onNodeWithText("Filter aktif (2)").assertIsDisplayed()

        // Re-open sheet -> verify draft initialized from applied state, test dedicated family search & multi-select
        composeRule.onNodeWithTag("t15_filter_button").performClick()
        composeRule.onNodeWithText("2 aktif").assertIsDisplayed()

        composeRule.onNodeWithTag("t15_filter_time_malam_hari").performScrollTo().performClick()
        composeRule.onNodeWithTag("t15_filter_time_siang_hari").performScrollTo().performClick()
        composeRule.onNodeWithTag("t15_filter_season_musim_panas").performScrollTo().performClick()
        composeRule.onNodeWithTag("t15_filter_season_musim_semi").performScrollTo().performClick()

        // Dedicated family term search shows empty state when no term matches
        composeRule.onNodeWithTag("t15_filter_family_search").performScrollTo().performTextReplacement("zzzz-unknown")
        composeRule.onNodeWithTag("t15_filter_family_empty_search").performScrollTo().assertIsDisplayed()

        // Search "wood" reveals Woody checkbox and keeps previously selected Floral in draft
        composeRule.onNodeWithTag("t15_filter_family_search").performScrollTo().performTextReplacement("wood")
        composeRule.onNodeWithTag("t15_filter_family_woody").performScrollTo().performClick()

        composeRule.onNodeWithTag("t15_filter_apply_button").performClick()
        composeRule.waitForIdle()

        assertEquals(1, appliedCalls)
        assertEquals(null, appliedStatus)
        assertEquals("female", appliedGender)
        assertEquals(setOf("floral", "woody"), appliedFamilies)
        assertEquals(setOf("Musim Panas", "Musim Semi"), appliedSeasons)
        assertEquals(setOf("Malam Hari", "Siang Hari"), appliedTimes)
    }

    @Test
    fun centralCatalogScreen_activeSummaryRemovalAndEmptyFilterState() {
        var removedFamily: String? = null
        var clearedFiltersCount = 0
        val state = T15UiState(
            accessState = CentralCatalogAccessState.Unlocked(
                catalogVersion = "2026.01",
                recordCount = 4577,
                isSimulationBadgeVisible = false,
                simulationBadgeText = null
            ),
            items = emptyList(),
            totalMatching = 0,
            totalCatalogRecords = 4577,
            selectedGender = "female",
            selectedFamilies = setOf("floral", "woody")
        )

        composeRule.setContent {
            PosParfumTheme {
                T15CentralCatalogScreen(
                    state = state,
                    isWide = false,
                    onRefresh = {},
                    onSearchQueryChange = {},
                    onSelectStatusFilter = {},
                    onSelectGender = {},
                    onSelectFamily = { removedFamily = it },
                    onSelectSeason = {},
                    onSelectTime = {},
                    onResetFilters = {},
                    onLoadNextPage = {},
                    onOpenDetail = {},
                    onCloseDetail = {},
                    onToggleSelection = { _, _ -> },
                    onOpenUnpricedScreen = {},
                    onOpenQrActivation = null,
                    onDismissBanner = {},
                    onClearFiltersOnly = { clearedFiltersCount += 1 }
                )
            }
        }

        // Active summary displays count and removable per-item controls
        composeRule.onNodeWithTag("t15_active_filter_summary").assertIsDisplayed()
        composeRule.onNodeWithText("Filter aktif (3)").assertIsDisplayed()
        composeRule.onNodeWithTag("t15_summary_remove_family_woody").performClick()
        assertEquals("woody", removedFamily)

        // Neutral empty state displays message and Hapus Filter action
        composeRule.onNodeWithTag("t15_empty_state_card").assertIsDisplayed()
        composeRule.onNodeWithText("Tidak ada parfum yang sesuai dengan filter.").assertIsDisplayed()
        composeRule.onNodeWithTag("t15_empty_clear_filters_button").performClick()
        assertEquals(1, clearedFiltersCount)
    }
}
