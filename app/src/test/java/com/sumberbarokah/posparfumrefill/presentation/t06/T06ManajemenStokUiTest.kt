package com.sumberbarokah.posparfumrefill.presentation.t06

import android.content.Context
import android.os.Looper
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryItemEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ProductCatalogEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantEntity
import com.sumberbarokah.posparfumrefill.data.repository.RoomCatalogPricingRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomInventoryReadRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomPurchaseCorrectionRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomPurchaseReceivingRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomRecipeUsageRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomStockAdjustmentRepository
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.KdfParameters
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.catalog.CreateAlcoholInventoryItemUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.CreateMasterInventoryItemUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.CreateLocalCatalogItemUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.DeleteCatalogItemUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.EnsureFixedMaterialItemsUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.GetCatalogItemDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryCategory
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryItemRecord
import com.sumberbarokah.posparfumrefill.domain.catalog.ListInventoryItemsUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.ManageProductAliasesUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.SearchCatalogUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.SetCatalogItemActiveUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.UpdateLocalCatalogItemUseCase
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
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
import com.sumberbarokah.posparfumrefill.domain.inventory.CorrectPurchaseUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.CreateStockAdjustmentUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.GetInventoryBalancesUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.GetInventoryLedgerUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.GetPurchaseDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.GetStockAdjustmentHistoryUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.ListPurchasesUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.ListSuppliersUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.RecordPurchaseUseCase
import com.sumberbarokah.posparfumrefill.platform.security.Pbkdf2PinHasher
import com.sumberbarokah.posparfumrefill.presentation.t04.T06InventoryDependencies
import com.sumberbarokah.posparfumrefill.presentation.t05.T05Dependencies
import com.sumberbarokah.posparfumrefill.presentation.t05.T05RootScreen
import com.sumberbarokah.posparfumrefill.presentation.t05.T05ViewModel
import com.sumberbarokah.posparfumrefill.presentation.theme.PosElevatedSurfaceDark
import com.sumberbarokah.posparfumrefill.presentation.theme.PosParfumTheme
import com.sumberbarokah.posparfumrefill.presentation.theme.PosPrimaryDeep
import com.sumberbarokah.posparfumrefill.presentation.theme.PosSurface
import com.sumberbarokah.posparfumrefill.presentation.theme.PosThemeMode
import com.sumberbarokah.posparfumrefill.presentation.theme.posDropdownItemSelectedContainerColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posDropdownItemTextColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posDropdownMenuContainerColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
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
class T06ManajemenStokUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var database: PosParfumDatabase
    private val now = 1_799_000_000_000L
    private val clock = ClockProvider { now }
    private val tenantId = TenantId("tenant-t06-stok-ui")
    private val ownerId = UserId("owner-t06-stok-ui")
    private var activeT05Vm: T05ViewModel? = null
    private var activeT06Vm: T06InventoryViewModel? = null
    private var testViewModelStore: ViewModelStore? = null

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

        database.tenantCoreDao().insertTenant(
            TenantEntity(tenantId.value, "TK-STOK", "Toko Manajemen Stok", "Owner", "08111", TenantStatus.ACTIVE, now, now, now)
        )
        database.tenantCoreDao().insertUser(
            AppUserEntity(ownerId.value, tenantId.value, "Pemilik Toko", UserRole.OWNER, 1, now, now)
        )
        database.catalogStockCoreDao().insertProduct(
            ProductCatalogEntity("p-seed-1", tenantId.value, "SEED", "Aventus", "Creed", 1, now, now)
        )
        database.catalogStockCoreDao().insertInventoryItem(
            InventoryItemEntity("i-seed-1", tenantId.value, "p-seed-1", "Bibit Aventus", "SEED", "ML", 1, 1, now, now)
        )
    }

    @After
    fun tearDown() {
        runCatching {
            val start = System.currentTimeMillis()
            while ((activeT05Vm?.uiState?.value?.isLoading == true || activeT06Vm?.uiState?.value?.isLoading == true) &&
                System.currentTimeMillis() - start < 5_000L
            ) {
                drainLooper()
                Thread.sleep(10)
            }
            testViewModelStore?.clear()
            drainLooper()
        }
        testViewModelStore = null
        activeT05Vm = null
        activeT06Vm = null
        database.close()
    }

    private fun <T : ViewModel> registerVm(key: String, creator: () -> T): T {
        val store = testViewModelStore ?: ViewModelStore().also { testViewModelStore = it }
        return ViewModelProvider(
            store,
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <VM : ViewModel> create(modelClass: Class<VM>): VM = creator() as VM
            }
        )[key, creator().javaClass]
    }

    private fun ownerSession(): SessionContext = SessionContext(
        tenantId = tenantId,
        userId = ownerId,
        role = UserRole.OWNER,
        deviceId = DeviceId("dev-stok-ui"),
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION", "LOCAL_CATALOG"),
            verifiedAtEpochMillis = now
        ),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.OWNER),
        isAuthenticated = true
    )

    private fun drainLooper() {
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    private fun awaitState(predicate: () -> Boolean) {
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            drainLooper()
            predicate()
        }
        composeRule.waitForIdle()
    }

    @Test
    fun dropdownColorsHaveHighContrastInBothLightAndDarkThemes_andSelectsItemCleanly() {
        var themeMode by mutableStateOf(PosThemeMode.LIGHT)
        var observedContainerColor = Color.Unspecified
        var observedSelectedBg = Color.Unspecified
        var observedUnselectedText = Color.Unspecified
        var observedSelectedText = Color.Unspecified

        val items = listOf(
            InventoryItemRecord(InventoryItemId("i-seed"), tenantId, ProductId("p-seed"), "Bibit Aventus", InventoryCategory.SEED, UnitType.ML, true, true, now, now),
            InventoryItemRecord(InventoryItemId("i-dpg"), tenantId, ProductId("p-dpg"), "DPG", InventoryCategory.DPG, UnitType.ML, true, true, now, now),
            InventoryItemRecord(InventoryItemId("i-fix"), tenantId, ProductId("p-fix"), "Fixative", InventoryCategory.FIXATIVE, UnitType.ML, true, true, now, now),
            InventoryItemRecord(InventoryItemId("i-alc"), tenantId, ProductId("p-alc"), "Alkohol 96%", InventoryCategory.ALCOHOL, UnitType.ML, true, true, now, now)
        )

        var selectedType by mutableStateOf(PurchaseInventoryTypeFilter.ALCOHOL)
        var selectedId by mutableStateOf("i-alc")
        var selectedName by mutableStateOf("Alkohol 96%")

        composeRule.setContent {
            PosParfumTheme(themeMode = themeMode) {
                observedContainerColor = posDropdownMenuContainerColor()
                observedSelectedBg = posDropdownItemSelectedContainerColor()
                observedUnselectedText = posDropdownItemTextColor(selected = false)
                observedSelectedText = posDropdownItemTextColor(selected = true)

                PurchaseFormDialog(
                    form = PurchaseFormState(
                        lines = listOf(
                            PurchaseFormLineDraft(
                                draftId = "line-0",
                                inventoryTypeFilter = selectedType,
                                inventoryItemId = selectedId,
                                itemName = selectedName,
                                unitType = UnitType.ML
                            )
                        )
                    ),
                    activeItems = items,
                    suppliers = emptyList(),
                    isSubmitting = false,
                    onUpdateHeader = { _, _, _, _ -> },
                    onSelectSupplier = {},
                    onAddLine = {},
                    onRemoveLine = {},
                    onSelectLineItem = { _, chosen ->
                        selectedId = chosen.id.value
                        selectedName = chosen.itemName
                    },
                    onUpdateLineFields = { _, _, _ -> },
                    onReview = {},
                    onBackToEdit = {},
                    onSubmitConfirm = {},
                    onDismiss = {},
                    onSelectLineType = { _, nextType ->
                        selectedType = nextType
                        selectedId = ""
                        selectedName = ""
                    }
                )
            }
        }
        composeRule.waitForIdle()

        // Light mode (Imperial Jade): white menu background, high-contrast ink (>= 4.5:1)
        assertEquals(PosSurface, observedContainerColor)
        assertNotEquals(PosPrimaryDeep, observedContainerColor)
        assertTrue(ColorUtils.calculateContrast(observedUnselectedText.toArgb(), observedContainerColor.toArgb()) >= 4.5)
        assertTrue(ColorUtils.calculateContrast(observedSelectedText.toArgb(), observedSelectedBg.toArgb()) >= 4.5)

        // Search input must be removed
        composeRule.onAllNodesWithTag("t06_purchase_line_search_0").assertCountEquals(0)

        // Open dropdown & select Alkohol 96%
        composeRule.onNodeWithTag("t06_purchase_line_item_0").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t06_purchase_line_dropdown_menu_0").assertIsDisplayed()
        composeRule.onNodeWithTag("t06_purchase_line_0_option_i-alc").performClick()
        composeRule.waitForIdle()
        assertEquals("i-alc", selectedId)

        // Switch to Dark mode (Classic Jade) and switch inventory type to DPG via Jenis Inventori dropdown
        composeRule.runOnIdle { themeMode = PosThemeMode.DARK }
        composeRule.waitForIdle()
        assertEquals(PosElevatedSurfaceDark, observedContainerColor)
        assertTrue(ColorUtils.calculateContrast(observedUnselectedText.toArgb(), observedContainerColor.toArgb()) >= 4.5)
        assertTrue(ColorUtils.calculateContrast(observedSelectedText.toArgb(), observedSelectedBg.toArgb()) >= 4.5)

        composeRule.onNodeWithTag("t06_purchase_line_type_0").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t06_purchase_line_type_menu_0").assertIsDisplayed()
        composeRule.onNodeWithTag("t06_purchase_line_0_type_dpg").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t06_purchase_line_item_0").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t06_purchase_line_0_option_i-dpg").performClick()
        composeRule.waitForIdle()
        assertEquals("i-dpg", selectedId)
    }

    @Test
    fun ownerCreatesAlcoholInPurchaseFlow_recordsPurchase_andUsesMaterialsInRecipe() {
        val catalogRepo = RoomCatalogPricingRepository(database)
        val recipeRepo = RoomRecipeUsageRepository(database)
        val receivingRepo = RoomPurchaseReceivingRepository(database, clock)
        val correctionRepo = RoomPurchaseCorrectionRepository(database, fastHasher, clock)
        val adjRepo = RoomStockAdjustmentRepository(database, fastHasher, clock)
        val readRepo = RoomInventoryReadRepository(database, correctionRepo)

        val session = ownerSession()
        val t05Vm = registerVm("t05") {
            T05ViewModel(
                deps = T05Dependencies(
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
                    calculateRefillCompositionPreviewUseCase = CalculateRefillCompositionPreviewUseCase(catalogRepo, catalogRepo, recipeRepo)
                ),
                session = session,
                storeName = "Toko Manajemen Stok",
                ioDispatcher = Dispatchers.Unconfined
            )
        }

        val t06Vm = registerVm("t06") {
            T06InventoryViewModel(
                deps = T06InventoryDependencies(
                    clockProvider = clock,
                    listInventoryItemsUseCase = ListInventoryItemsUseCase(catalogRepo),
                    listSuppliersUseCase = ListSuppliersUseCase(readRepo),
                    listPurchasesUseCase = ListPurchasesUseCase(readRepo),
                    getPurchaseDetailUseCase = GetPurchaseDetailUseCase(readRepo),
                    recordPurchaseUseCase = RecordPurchaseUseCase(receivingRepo),
                    correctPurchaseUseCase = CorrectPurchaseUseCase(correctionRepo),
                    getInventoryBalancesUseCase = GetInventoryBalancesUseCase(readRepo),
                    getInventoryLedgerUseCase = GetInventoryLedgerUseCase(readRepo),
                    createStockAdjustmentUseCase = CreateStockAdjustmentUseCase(adjRepo),
                    getStockAdjustmentHistoryUseCase = GetStockAdjustmentHistoryUseCase(adjRepo),
                    ensureFixedMaterialItemsUseCase = EnsureFixedMaterialItemsUseCase(catalogRepo, clock),
                    createAlcoholInventoryItemUseCase = CreateAlcoholInventoryItemUseCase(catalogRepo, clock),
                    createMasterInventoryItemUseCase = CreateMasterInventoryItemUseCase(catalogRepo, clock)
                ),
                session = session,
                ioDispatcher = Dispatchers.Unconfined
            )
        }.also { activeT06Vm = it }
        activeT05Vm = t05Vm

        composeRule.setContent {
            PosParfumTheme {
                T05RootScreen(
                    viewModel = t05Vm,
                    onExitWorkspace = {},
                    t06ViewModel = t06Vm
                )
            }
        }
        awaitState { !t05Vm.uiState.value.isLoading && !t06Vm.uiState.value.isLoading }

        // Verify Beranda does NOT render duplicate Manajemen Stok shortcut
        composeRule.onAllNodesWithTag("t05_home_shortcut_purchases").assertCountEquals(0)
        composeRule.onNodeWithTag("t05_home_shortcut_stock").performScrollTo().assertIsDisplayed()

        // Navigate: Lainnya -> Manajemen Stok (category) -> verify Catat Pembelian & Saldo & Riwayat Stok -> open Saldo & Riwayat Stok (hub)
        composeRule.onNodeWithTag("t05_nav_lainnya").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t05_lainnya_cat_purchases").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t05_lainnya_purchases").assertIsDisplayed()
        composeRule.onNodeWithText("Catat Pembelian").assertIsDisplayed()
        composeRule.onNodeWithTag("t05_lainnya_stock_inventory").assertIsDisplayed().performClick()
        drainLooper()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("t06_stock_inventory_screen").assertIsDisplayed()
        composeRule.onNodeWithText("Tambah Stok").assertIsDisplayed()
        composeRule.onNodeWithTag("t06_stock_tab_balances").assertIsDisplayed()
        composeRule.onNodeWithTag("t06_stock_tab_purchases").assertIsDisplayed()
        composeRule.onNodeWithTag("t06_stock_tab_ledger").assertTextContains("Riwayat Stok")
        composeRule.onAllNodesWithText("Riwayat Ledger").assertCountEquals(0)

        // Seed an active Alkohol product registered in Katalog Toko so the purchase form can select it
        runBlocking {
            database.catalogStockCoreDao().insertProduct(
                ProductCatalogEntity("p-alc-nav", tenantId.value, "MATERIAL", "Alkohol 96%", null, 1, now, now)
            )
            database.catalogStockCoreDao().insertInventoryItem(
                InventoryItemEntity("i-alc-nav", tenantId.value, "p-alc-nav", "Alkohol 96%", "ALCOHOL", "ML", 1, 1, now, now)
            )
        }
        t06Vm.loadAll()
        awaitState { t06Vm.uiState.value.activeItems.any { it.id.value == "i-alc-nav" } }

        // Open Purchase Form directly from Manajemen Stok, verify no category auto-selected, no search field, and no Master Item affordances
        composeRule.onNodeWithTag("t06_open_purchase_form_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t06_purchase_form_dialog").assertIsDisplayed()
        composeRule.onAllNodesWithTag("t06_purchase_line_search_0").assertCountEquals(0)
        composeRule.onAllNodesWithTag("t06_purchase_line_item_0").assertCountEquals(0)
        composeRule.onAllNodesWithText("Master Item", substring = true).assertCountEquals(0)
        composeRule.onNodeWithTag("t06_purchase_line_type_0")
            .performScrollTo()
            .assertTextContains("Pilih jenis inventori", substring = true)
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t06_purchase_line_0_type_alcohol").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("t06_purchase_line_0_create_master_button").assertCountEquals(0)
        composeRule.onAllNodesWithText("+ Buat Master Item Baru").assertCountEquals(0)

        // Select Alkohol 96% from Katalog Toko via "Pilih Produk" dropdown
        composeRule.onNodeWithTag("t06_purchase_line_item_0")
            .performScrollTo()
            .assertTextContains("Pilih Produk", substring = true)
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t06_purchase_line_0_option_i-alc-nav").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("t06_purchase_line_item_0")
            .performScrollTo()
            .assertTextContains("Alkohol 96%", substring = true)
        composeRule.onNodeWithText("Satuan: ML").performScrollTo().assertIsDisplayed()

        // Enter qty 400ml @ Rp 120.000 on line 0
        composeRule.onNodeWithTag("t06_purchase_line_qty_0").performScrollTo().performTextInput("400")
        composeRule.onNodeWithTag("t06_purchase_line_price_0").performScrollTo().performTextInput("120000")

        // Add second line (multi-item invoice): select Jenis Inventori = Bibit Parfum, then Bibit Aventus 50ml @ Rp 250.000
        composeRule.onNodeWithTag("t06_purchase_add_line_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("t06_purchase_line_item_1").assertCountEquals(0)
        composeRule.onNodeWithTag("t06_purchase_line_type_1").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t06_purchase_line_1_type_bibit_parfum").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t06_purchase_line_item_1").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t06_purchase_line_1_option_i-seed-1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t06_purchase_line_qty_1").performScrollTo().performTextInput("50")
        composeRule.onNodeWithTag("t06_purchase_line_price_1").performScrollTo().performTextInput("250000")

        composeRule.onNodeWithTag("t06_purchase_review_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t06_purchase_submit_button").performClick()
        awaitState {
            t06Vm.uiState.value.purchaseForm == null &&
                t06Vm.uiState.value.lastPurchaseSuccess != null &&
                t06Vm.uiState.value.balances.firstOrNull { it.item.itemName == "Alkohol 96%" }?.totalRemainingQuantity == 400 &&
                t06Vm.uiState.value.balances.firstOrNull { it.item.id.value == "i-seed-1" }?.totalRemainingQuantity == 50
        }

        // Returns directly to Manajemen Stok with success card and updated balances
        composeRule.onNodeWithTag("t06_stock_inventory_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("t06_purchase_success_card").assertIsDisplayed()
        val alcBalance = t06Vm.uiState.value.balances.first { it.item.itemName == "Alkohol 96%" }
        assertEquals(400, alcBalance.totalRemainingQuantity)
        val seedBalance = t06Vm.uiState.value.balances.first { it.item.id.value == "i-seed-1" }
        assertEquals(50, seedBalance.totalRemainingQuantity)
        composeRule.onNodeWithTag("t06_balance_card_${alcBalance.item.id.value}").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("t06_balance_card_i-seed-1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Alkohol 96%").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Saldo: 400 ml", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("Saldo: 50 ml", useUnmergedTree = true).assertExists()
        composeRule.onAllNodesWithTag("t06_open_stock_adj_button").assertCountEquals(0)

        // Open Riwayat Pembelian inside Manajemen Stok, open detail & correction entry, then go back
        composeRule.onNodeWithTag("t06_stock_tab_purchases").performScrollTo().performClick()
        composeRule.waitForIdle()
        val recordedPurchaseId = t06Vm.uiState.value.purchases.first().purchase.id
        composeRule.onNodeWithTag("t06_purchase_card_$recordedPurchaseId").performScrollTo().performClick()
        awaitState { t06Vm.uiState.value.selectedPurchaseDetail != null }
        composeRule.onNodeWithTag("t06_purchase_detail_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("t06_open_correction_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("t06_purchase_detail_back").performScrollTo().performClick()
        awaitState { t06Vm.uiState.value.selectedPurchaseDetail == null }
        composeRule.onNodeWithTag("t06_stock_inventory_screen").assertIsDisplayed()

        // Open Riwayat Stok tab inside Manajemen Stok
        composeRule.onNodeWithTag("t06_stock_tab_ledger").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("t06_ledger_empty").assertCountEquals(0)

        // Verify dedicated Penyesuaian Stok page opens cleanly with search input & NO create button
        composeRule.onNodeWithTag("t05_nav_lainnya").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t05_lainnya_cat_purchases").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t05_lainnya_stock_adjustment").performClick()
        drainLooper()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("t06_stock_adjustment_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("t06_adj_item_search_input").assertIsDisplayed()
        composeRule.onAllNodesWithTag("t06_purchase_add_alcohol_button").assertCountEquals(0)

        // Verify Recipe form shows Alkohol 96% synced automatically
        composeRule.onNodeWithTag("t05_nav_lainnya").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t05_lainnya_cat_products").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t05_lainnya_recipes").performClick()
        drainLooper()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("t05_create_recipe_button").performClick()
        composeRule.waitForIdle()

        val alcId = t06Vm.uiState.value.activeItems.first { it.itemName == "Alkohol 96%" }.id.value
        composeRule.onNodeWithTag("t05_add_recipe_comp_$alcId").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun catalogDetailAndFormHaveNoPurchaseOrStockAdditionButtons() {
        val catalogRepo = RoomCatalogPricingRepository(database)
        val recipeRepo = RoomRecipeUsageRepository(database)
        val receivingRepo = RoomPurchaseReceivingRepository(database, clock)
        val correctionRepo = RoomPurchaseCorrectionRepository(database, fastHasher, clock)
        val adjRepo = RoomStockAdjustmentRepository(database, fastHasher, clock)
        val readRepo = RoomInventoryReadRepository(database, correctionRepo)

        val session = ownerSession()
        val t05Vm = registerVm("t05") {
            T05ViewModel(
                deps = T05Dependencies(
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
                    calculateRefillCompositionPreviewUseCase = CalculateRefillCompositionPreviewUseCase(catalogRepo, catalogRepo, recipeRepo)
                ),
                session = session,
                storeName = "Toko Manajemen Stok",
                ioDispatcher = Dispatchers.Unconfined
            )
        }

        val t06Vm = registerVm("t06") {
            T06InventoryViewModel(
                deps = T06InventoryDependencies(
                    clockProvider = clock,
                    listInventoryItemsUseCase = ListInventoryItemsUseCase(catalogRepo),
                    listSuppliersUseCase = ListSuppliersUseCase(readRepo),
                    listPurchasesUseCase = ListPurchasesUseCase(readRepo),
                    getPurchaseDetailUseCase = GetPurchaseDetailUseCase(readRepo),
                    recordPurchaseUseCase = RecordPurchaseUseCase(receivingRepo),
                    correctPurchaseUseCase = CorrectPurchaseUseCase(correctionRepo),
                    getInventoryBalancesUseCase = GetInventoryBalancesUseCase(readRepo),
                    getInventoryLedgerUseCase = GetInventoryLedgerUseCase(readRepo),
                    createStockAdjustmentUseCase = CreateStockAdjustmentUseCase(adjRepo),
                    getStockAdjustmentHistoryUseCase = GetStockAdjustmentHistoryUseCase(adjRepo),
                    ensureFixedMaterialItemsUseCase = EnsureFixedMaterialItemsUseCase(catalogRepo, clock),
                    createAlcoholInventoryItemUseCase = CreateAlcoholInventoryItemUseCase(catalogRepo, clock),
                    createMasterInventoryItemUseCase = CreateMasterInventoryItemUseCase(catalogRepo, clock)
                ),
                session = session,
                ioDispatcher = Dispatchers.Unconfined
            )
        }.also { activeT06Vm = it }
        activeT05Vm = t05Vm

        composeRule.setContent {
            PosParfumTheme {
                T05RootScreen(
                    viewModel = t05Vm,
                    onExitWorkspace = {},
                    t06ViewModel = t06Vm
                )
            }
        }
        awaitState { !t05Vm.uiState.value.isLoading && !t06Vm.uiState.value.isLoading }

        // Open Katalog
        composeRule.onNodeWithTag("t05_nav_lainnya").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t05_lainnya_cat_products").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t05_lainnya_catalog").performClick()
        drainLooper()
        composeRule.waitForIdle()

        // Open product detail and assert NO purchase / stock buttons
        composeRule.onNodeWithTag("t05_catalog_item_p-seed-1").performClick()
        awaitState { t05Vm.uiState.value.selectedDetail != null }
        composeRule.onNodeWithTag("t05_detail_pane").assertIsDisplayed()
        composeRule.onAllNodesWithTag("t05_detail_purchase_button").assertCountEquals(0)
        composeRule.onAllNodesWithTag("t05_detail_stock_button").assertCountEquals(0)

        // Open edit catalog form and assert NO purchase / stock buttons
        composeRule.onNodeWithTag("t05_detail_edit_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("t05_form_open_purchases_button").assertCountEquals(0)
        composeRule.onAllNodesWithTag("t05_form_open_stock_button").assertCountEquals(0)
    }

    @Test
    fun purchaseFormInventoryTypeDropdown_filtersStrictly_handlesEmptyCategory_andSupportsLongInputs() {
        runBlocking {
        database.catalogStockCoreDao().insertProduct(
            ProductCatalogEntity("p-alc-1", tenantId.value, "ALCOHOL", "Alkohol 96%", null, 1, now, now)
        )
        database.catalogStockCoreDao().insertInventoryItem(
            InventoryItemEntity("i-alc-1", tenantId.value, "p-alc-1", "Alkohol 96%", "ALCOHOL", "ML", 1, 1, now, now)
        )
        // Inactive Alkohol product must NOT appear in Pilih Produk
        database.catalogStockCoreDao().insertProduct(
            ProductCatalogEntity("p-alc-inactive", tenantId.value, "MATERIAL", "Alkohol Nonaktif", null, 0, now, now)
        )
        database.catalogStockCoreDao().insertInventoryItem(
            InventoryItemEntity("i-alc-inactive", tenantId.value, "p-alc-inactive", "Alkohol Nonaktif", "ALCOHOL", "ML", 1, 0, now, now)
        )
        // Unlinked non-catalog Alkohol item (productId = null) must NOT appear in Pilih Produk
        database.catalogStockCoreDao().insertInventoryItem(
            InventoryItemEntity("i-alc-nocat", tenantId.value, null, "Alkohol Non Katalog", "ALCOHOL", "ML", 1, 1, now, now)
        )
        database.catalogStockCoreDao().insertProduct(
            ProductCatalogEntity("p-oth-1", tenantId.value, "OTHER", "Botol 30ml", null, 1, now, now)
        )
        database.catalogStockCoreDao().insertInventoryItem(
            InventoryItemEntity("i-oth-1", tenantId.value, "p-oth-1", "Botol 30ml", "OTHER", "UNIT", 0, 1, now, now)
        )

        val catalogRepo = RoomCatalogPricingRepository(database)
        val receivingRepo = RoomPurchaseReceivingRepository(database, clock)
        val correctionRepo = RoomPurchaseCorrectionRepository(database, fastHasher, clock)
        val adjRepo = RoomStockAdjustmentRepository(database, fastHasher, clock)
        val readRepo = RoomInventoryReadRepository(database, correctionRepo)

        val session = ownerSession()
        val t06Vm = registerVm("t06") {
            T06InventoryViewModel(
                deps = T06InventoryDependencies(
                    clockProvider = clock,
                    listInventoryItemsUseCase = ListInventoryItemsUseCase(catalogRepo),
                    listSuppliersUseCase = ListSuppliersUseCase(readRepo),
                    listPurchasesUseCase = ListPurchasesUseCase(readRepo),
                    getPurchaseDetailUseCase = GetPurchaseDetailUseCase(readRepo),
                    recordPurchaseUseCase = RecordPurchaseUseCase(receivingRepo),
                    correctPurchaseUseCase = CorrectPurchaseUseCase(correctionRepo),
                    getInventoryBalancesUseCase = GetInventoryBalancesUseCase(readRepo),
                    getInventoryLedgerUseCase = GetInventoryLedgerUseCase(readRepo),
                    createStockAdjustmentUseCase = CreateStockAdjustmentUseCase(adjRepo),
                    getStockAdjustmentHistoryUseCase = GetStockAdjustmentHistoryUseCase(adjRepo),
                    ensureFixedMaterialItemsUseCase = EnsureFixedMaterialItemsUseCase(catalogRepo, clock),
                    createAlcoholInventoryItemUseCase = CreateAlcoholInventoryItemUseCase(catalogRepo, clock),
                    createMasterInventoryItemUseCase = CreateMasterInventoryItemUseCase(catalogRepo, clock)
                ),
                session = session,
                ioDispatcher = Dispatchers.Unconfined
            )
        }.also { activeT06Vm = it }

        composeRule.setContent {
            val uiState by t06Vm.uiState.collectAsState()
            PosParfumTheme {
                val formState = uiState.purchaseForm
                if (formState != null) {
                    PurchaseFormDialog(
                        form = formState,
                        activeItems = uiState.activeItems,
                        suppliers = uiState.suppliers,
                        isSubmitting = uiState.isSubmitting,
                        onUpdateHeader = t06Vm::updatePurchaseHeader,
                        onSelectSupplier = t06Vm::selectPurchaseSupplier,
                        onAddLine = t06Vm::addPurchaseLine,
                        onRemoveLine = t06Vm::removePurchaseLine,
                        onSelectLineItem = t06Vm::selectPurchaseLineItem,
                        onUpdateLineFields = t06Vm::updatePurchaseLineFields,
                        onReview = t06Vm::reviewPurchaseForm,
                        onBackToEdit = t06Vm::backFromPurchaseConfirmation,
                        onSubmitConfirm = t06Vm::submitPurchase,
                        onDismiss = t06Vm::closePurchaseForm,
                        onOpenAddAlcohol = t06Vm::openAlcoholForm,
                        onSelectLineType = t06Vm::selectPurchaseLineType,
                        onOpenAddMasterItem = t06Vm::openMasterItemForm
                    )
                }
                val masterForm = uiState.alcoholForm
                if (masterForm != null) {
                    AddAlcoholItemDialog(
                        form = masterForm,
                        isSubmitting = uiState.isSubmitting,
                        onNameChange = t06Vm::updateAlcoholName,
                        onCategoryChange = t06Vm::updateMasterItemCategory,
                        onSubmit = t06Vm::submitAlcoholForm,
                        onDismiss = t06Vm::closeAlcoholForm
                    )
                }
            }
        }
        awaitState { !t06Vm.uiState.value.isLoading }

        t06Vm.openPurchaseForm()
        awaitState { t06Vm.uiState.value.purchaseForm != null }

        // 1. Nothing auto-selected, no search field, product dropdown hidden until category chosen, no Master Item wording
        composeRule.onAllNodesWithTag("t06_purchase_line_search_0").assertCountEquals(0)
        composeRule.onAllNodesWithTag("t06_purchase_line_item_0").assertCountEquals(0)
        composeRule.onAllNodesWithText("Master Item", substring = true).assertCountEquals(0)
        composeRule.onNodeWithTag("t06_purchase_line_type_0")
            .performScrollTo()
            .assertTextContains("Pilih jenis inventori", substring = true)
            .performClick()
        composeRule.waitForIdle()

        // All 5 inventory types present in dropdown
        composeRule.onNodeWithTag("t06_purchase_line_0_type_bibit_parfum").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("t06_purchase_line_0_type_alcohol").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("t06_purchase_line_0_type_dpg").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("t06_purchase_line_0_type_fixative").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("t06_purchase_line_0_type_other").performScrollTo().assertIsDisplayed()

        // 2. Select Alkohol -> Pilih Produk dropdown shows ONLY active catalog-linked Alkohol items
        composeRule.onNodeWithTag("t06_purchase_line_0_type_alcohol").performScrollTo().performClick()
        awaitState {
            t06Vm.uiState.value.purchaseForm?.lines?.firstOrNull()?.inventoryTypeFilter == PurchaseInventoryTypeFilter.ALCOHOL
        }
        composeRule.onNodeWithTag("t06_purchase_line_item_0")
            .performScrollTo()
            .assertTextContains("Pilih Produk", substring = true)
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t06_purchase_line_0_option_i-alc-1").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithTag("t06_purchase_line_0_option_i-alc-inactive").assertCountEquals(0)
        composeRule.onAllNodesWithTag("t06_purchase_line_0_option_i-alc-nocat").assertCountEquals(0)
        composeRule.onAllNodesWithTag("t06_purchase_line_0_option_i-seed-1").assertCountEquals(0)
        composeRule.onAllNodesWithTag("t06_purchase_line_0_option_i-oth-1").assertCountEquals(0)
        composeRule.onNodeWithTag("t06_purchase_line_0_option_i-alc-1").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Satuan: ML").performScrollTo().assertIsDisplayed()

        // 3. Switch to Fixative (empty category) -> clears selected product, shows Katalog Toko empty message, NO create button
        composeRule.onNodeWithTag("t06_purchase_line_type_0").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t06_purchase_line_0_type_fixative").performScrollTo().performClick()
        awaitState {
            val line = t06Vm.uiState.value.purchaseForm?.lines?.firstOrNull()
            line?.inventoryTypeFilter == PurchaseInventoryTypeFilter.FIXATIVE && line.inventoryItemId == null
        }
        composeRule.onNodeWithText(
            "Belum ada produk untuk jenis inventori ini. Tambahkan produk melalui Katalog Toko."
        ).performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithTag("t06_purchase_line_0_create_master_button").assertCountEquals(0)
        composeRule.onAllNodesWithText("+ Buat Master Item Baru").assertCountEquals(0)

        // 4. Select Lainnya (PCS) & verify automatic PCS badge + long numeric inputs + Tinjau & Konfirmasi
        composeRule.onNodeWithTag("t06_purchase_line_type_0").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t06_purchase_line_0_type_other").performScrollTo().performClick()
        awaitState {
            t06Vm.uiState.value.purchaseForm?.lines?.firstOrNull()?.inventoryTypeFilter == PurchaseInventoryTypeFilter.OTHER
        }
        composeRule.onNodeWithTag("t06_purchase_line_item_0").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t06_purchase_line_0_option_i-oth-1").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Satuan: PCS").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("t06_purchase_line_qty_0").performScrollTo().performTextInput("1250")
        composeRule.onNodeWithTag("t06_purchase_line_price_0").performScrollTo().performTextInput("15000000")
        composeRule.onNodeWithTag("t06_purchase_review_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t06_purchase_submit_button").assertIsDisplayed()
        }
    }
}
