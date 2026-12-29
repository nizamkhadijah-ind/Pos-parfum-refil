package com.sumberbarokah.posparfumrefill.presentation.t05

import android.content.Context
import android.os.Looper
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryBatchEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryItemEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ItemPricingEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ProductCatalogEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PurchaseEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PurchaseLineEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.UserCredentialEntity
import com.sumberbarokah.posparfumrefill.data.repository.RoomCartRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomCatalogPricingRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomInventoryReadRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomMethanolWashConfigRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomPurchaseCorrectionRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomPurchaseReceivingRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomRecipeUsageRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomStockAdjustmentRepository
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.cart.AddCartLineInput
import com.sumberbarokah.posparfumrefill.domain.cart.AddCartLineUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.CartRecord
import com.sumberbarokah.posparfumrefill.domain.cart.CartRepository
import com.sumberbarokah.posparfumrefill.domain.cart.GetMethanolWashConfigUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.GetOrCreateActiveCartUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.ListCartCatalogOptionsUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.RemoveCartLineUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.SetCartLineMethanolWashUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.SetMethanolWashConfigUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.UpdateCartLineQuantityUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.CreateLocalCatalogItemUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.DeleteCatalogItemUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.GetCatalogItemDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryCategory
import com.sumberbarokah.posparfumrefill.domain.catalog.ListInventoryItemsUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.ManageProductAliasesUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.ProductType
import com.sumberbarokah.posparfumrefill.domain.catalog.SearchCatalogUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.SetCatalogItemActiveUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.UpdateLocalCatalogItemUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.CorrectPurchaseUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.CreateStockAdjustmentUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.GetInventoryBalancesUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.GetInventoryLedgerUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.GetPurchaseDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.GetStockAdjustmentHistoryUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.ListPurchasesUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.ListSuppliersUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.RecordPurchaseUseCase
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.pricing.GetSellingPriceUseCase
import com.sumberbarokah.posparfumrefill.domain.pricing.PriceType
import com.sumberbarokah.posparfumrefill.domain.pricing.SetItemSellPriceUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.CalculateRefillCompositionPreviewUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.CreateRecipeUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.GetRecipesUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.SetRecipeActiveUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.UpdateRecipeUseCase
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.platform.security.Pbkdf2PinHasher
import com.sumberbarokah.posparfumrefill.presentation.t04.T06InventoryDependencies
import com.sumberbarokah.posparfumrefill.presentation.t06.T06InventoryViewModel
import com.sumberbarokah.posparfumrefill.presentation.t07.T07CartScreen
import com.sumberbarokah.posparfumrefill.presentation.t07.T07CartViewModel
import com.sumberbarokah.posparfumrefill.presentation.t07.T07Dependencies
import com.sumberbarokah.posparfumrefill.presentation.theme.PosParfumTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.util.concurrent.atomic.AtomicInteger
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
class RecipeAndCartFixesUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var database: PosParfumDatabase
    private var now = 1_769_000_000_000L
    private val clock = ClockProvider { now }
    private val pinHasher = Pbkdf2PinHasher()

    private val tenantId = TenantId("tenant-fixes")
    private val ownerId = UserId("owner-fixes")
    private val cashierId = UserId("cashier-fixes")

    @Before
    fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PosParfumDatabase::class.java)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .allowMainThreadQueries()
            .build()

        database.tenantCoreDao().insertTenant(
            TenantEntity(tenantId.value, "TK-FIX", "Toko Parfum Fix", "Pemilik", "08123", TenantStatus.ACTIVE, now, now, now)
        )
        database.tenantCoreDao().insertUser(
            AppUserEntity(ownerId.value, tenantId.value, "Pemilik Toko", UserRole.OWNER, 1, now, now)
        )
        database.tenantCoreDao().insertUser(
            AppUserEntity(cashierId.value, tenantId.value, "Kasir Toko", UserRole.CASHIER, 1, now, now)
        )
        val hash = (pinHasher.hashPin("123456".toCharArray()) as DomainResult.Success).data
        database.tenantCoreDao().insertCredential(
            UserCredentialEntity(
                id = "cred-owner-fix",
                tenantId = tenantId.value,
                userId = ownerId.value,
                pinHash = hash.pinHash,
                salt = hash.salt,
                kdfName = hash.kdfName,
                kdfParameters = hash.kdfParameters,
                failedAttempts = 0,
                lockedUntil = null,
                updatedAt = now
            )
        )
    }

    private var activeT05Vm: T05ViewModel? = null
    private var activeT06Vm: T06InventoryViewModel? = null
    private val activeCartVms = mutableListOf<T07CartViewModel>()

    @After
    fun tearDown() {
        runCatching {
            val start = System.currentTimeMillis()
            while ((activeT05Vm?.uiState?.value?.isLoading == true ||
                    activeT06Vm?.uiState?.value?.isLoading == true ||
                    activeCartVms.any { it.uiState.value.isLoading }) &&
                System.currentTimeMillis() - start < 3_000L
            ) {
                drainLooper()
                Thread.sleep(10)
            }
            drainLooper()
        }
        activeT05Vm = null
        activeT06Vm = null
        activeCartVms.clear()
        database.close()
    }

    private fun session(role: UserRole): SessionContext = SessionContext(
        tenantId = tenantId,
        userId = if (role == UserRole.OWNER) ownerId else cashierId,
        role = role,
        deviceId = DeviceId("dev-fix"),
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION", "LOCAL_CATALOG"),
            verifiedAtEpochMillis = now
        ),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(role),
        isAuthenticated = true
    )

    private fun drainLooper() {
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun recipeForm_filtersAllowedIngredients_showsOfficialStockAndAddStockFlow_withoutReservingStock() {
        val catalogDao = database.catalogStockCoreDao()
        runBlocking {
            // Fragrance SEED (must NOT appear as recipe ingredient option)
            catalogDao.insertProduct(ProductCatalogEntity("p-frg", tenantId.value, ProductType.FRAGRANCE.name, "Parfum Aventus", "Creed", 1, now, now))
            catalogDao.insertInventoryItem(InventoryItemEntity("i-frg", tenantId.value, "p-frg", "Bibit Aventus", InventoryCategory.SEED.name, UnitType.ML.name, 1, 1, now, now))

            // Alcohol (0 ml -> out of stock)
            catalogDao.insertProduct(ProductCatalogEntity("p-alc", tenantId.value, ProductType.MATERIAL.name, "Alkohol 96%", null, 1, now, now))
            catalogDao.insertInventoryItem(InventoryItemEntity("i-alc", tenantId.value, "p-alc", "Alkohol 96%", InventoryCategory.ALCOHOL.name, UnitType.ML.name, 1, 1, now, now))

            // DPG (250 ml real purchase batch)
            catalogDao.insertProduct(ProductCatalogEntity("p-dpg", tenantId.value, ProductType.MATERIAL.name, "DPG Solviol", null, 1, now, now))
            catalogDao.insertInventoryItem(InventoryItemEntity("i-dpg", tenantId.value, "p-dpg", "DPG Solviol", InventoryCategory.DPG.name, UnitType.ML.name, 1, 1, now, now))
            catalogDao.insertPurchase(PurchaseEntity("pur-dpg", tenantId.value, "PO-DPG", null, null, now, 0L, null, ownerId.value, now, "POSTED"))
            catalogDao.insertPurchaseLine(PurchaseLineEntity("pl-dpg", tenantId.value, "pur-dpg", "i-dpg", 250, UnitType.ML.name, 50_000L, 0L, 50_000L, now))
            catalogDao.insertInventoryBatch(InventoryBatchEntity("bat-dpg", tenantId.value, "i-dpg", "pl-dpg", now, null, 250, 250, UnitType.ML.name, 50_000L, 200_000L, 50_000L, now))

            // Fixative (0 ml)
            catalogDao.insertProduct(ProductCatalogEntity("p-fix", tenantId.value, ProductType.MATERIAL.name, "Fixative Plus", null, 1, now, now))
            catalogDao.insertInventoryItem(InventoryItemEntity("i-fix", tenantId.value, "p-fix", "Fixative Plus", InventoryCategory.FIXATIVE.name, UnitType.ML.name, 1, 1, now, now))

            // Methanol & Other (must NOT appear as recipe ingredient options)
            catalogDao.insertProduct(ProductCatalogEntity("p-met", tenantId.value, ProductType.MATERIAL.name, "Metanol Cuci", null, 1, now, now))
            catalogDao.insertInventoryItem(InventoryItemEntity("i-met", tenantId.value, "p-met", "Metanol Cuci", InventoryCategory.METANOL.name, UnitType.ML.name, 1, 1, now, now))
            catalogDao.insertProduct(ProductCatalogEntity("p-oth", tenantId.value, ProductType.MATERIAL.name, "Tas Belanja", null, 1, now, now))
            catalogDao.insertInventoryItem(InventoryItemEntity("i-oth", tenantId.value, "p-oth", "Tas Belanja", InventoryCategory.OTHER.name, UnitType.ML.name, 1, 1, now, now))
        }

        val catalogRepo = RoomCatalogPricingRepository(database)
        val recipeRepo = RoomRecipeUsageRepository(database)
        val receivingRepo = RoomPurchaseReceivingRepository(database, clock)
        val correctionRepo = RoomPurchaseCorrectionRepository(database, pinHasher, clock)
        val adjRepo = RoomStockAdjustmentRepository(database, pinHasher, clock)
        val readRepo = RoomInventoryReadRepository(database, correctionRepo)

        val ownerSession = session(UserRole.OWNER)
        val t05Vm = T05ViewModel(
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
            session = ownerSession,
            storeName = "Toko Parfum Fix",
            ioDispatcher = Dispatchers.Unconfined
        ).also { activeT05Vm = it }

        val t06Vm = T06InventoryViewModel(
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
                getStockAdjustmentHistoryUseCase = GetStockAdjustmentHistoryUseCase(adjRepo)
            ),
            session = ownerSession,
            ioDispatcher = Dispatchers.Unconfined
        ).also { activeT06Vm = it }

        composeRule.setContent {
            PosParfumTheme {
                T05RootScreen(
                    viewModel = t05Vm,
                    onExitWorkspace = {},
                    t06ViewModel = t06Vm
                )
            }
        }
        drainLooper()
        composeRule.waitForIdle()

        // Navigate: Lainnya -> Katalog & Racikan -> Resep Racikan
        composeRule.onNodeWithTag("t05_nav_lainnya").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t05_lainnya_cat_products").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t05_lainnya_recipes").performScrollTo().performClick()
        composeRule.waitForIdle()
        drainLooper()

        // Open Create Recipe form
        composeRule.onNodeWithTag("t05_create_recipe_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t05_recipe_form_dialog").assertIsDisplayed()

        // Starts with empty rows (no arbitrary 2-item auto-prefill)
        composeRule.onNodeWithTag("t05_recipe_rows_empty").performScrollTo().assertIsDisplayed()

        // Generic Bibit slot exists; perfume aroma, Methanol, and Other are excluded
        composeRule.onNodeWithTag("t05_add_recipe_generic_seed").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithText("Bibit Aventus").assertCountEquals(0)
        composeRule.onAllNodesWithText("Parfum Aventus").assertCountEquals(0)
        composeRule.onAllNodesWithText("Metanol Cuci").assertCountEquals(0)
        composeRule.onAllNodesWithText("Tas Belanja").assertCountEquals(0)

        // Official stock checks: Alcohol 0 ml (warning + Tambah Stok), DPG 250 ml (no Tambah Stok)
        composeRule.onNodeWithTag("t05_recipe_cand_stock_i-alc").performScrollTo().assertTextContains("Stok habis (0 ml)")
        composeRule.onNodeWithTag("t05_recipe_cand_add_stock_i-alc").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("t05_recipe_cand_stock_i-dpg").performScrollTo().assertTextContains("Sisa stok resmi: 250 ml")
        composeRule.onAllNodesWithTag("t05_recipe_cand_add_stock_i-dpg").assertCountEquals(0)

        // Save a recipe using Bibit (Semua Aroma) 60% + DPG Solviol 40% and confirm DPG batch stock is untouched (250 ml)
        composeRule.onNodeWithTag("t05_recipe_name_input").performScrollTo().performTextReplacement("Racikan Standar")
        composeRule.onNodeWithTag("t05_add_recipe_generic_seed").performScrollTo().performClick()
        composeRule.onNodeWithTag("t05_add_recipe_comp_i-dpg").performScrollTo().performClick()
        val genericId = t05Vm.uiState.value.recipeForm.rows.first().inventoryItemId.value
        composeRule.onNodeWithTag("t05_recipe_comp_pct_$genericId").performScrollTo().performTextReplacement("60")
        composeRule.onNodeWithTag("t05_recipe_comp_pct_i-dpg").performScrollTo().performTextReplacement("40")
        composeRule.onNodeWithTag("t05_recipe_save_button").performClick()
        composeRule.waitUntil(5_000) {
            drainLooper()
            !t05Vm.uiState.value.isSubmitting && t05Vm.uiState.value.recipes.isNotEmpty()
        }
        composeRule.waitForIdle()

        assertFalse("Unexpected form error: ${t05Vm.uiState.value.banner}", t05Vm.uiState.value.showRecipeForm)
        assertEquals(1, t05Vm.uiState.value.recipes.size)
        val dpgBatches = runBlocking { catalogDao.getBatchesForItemFifo(tenantId.value, "i-dpg") }
        assertEquals(250, dpgBatches.single().remainingQuantity)

        // Re-open create form and click Tambah Stok on Alkohol 96% -> opens Pembelian with Alkohol 96% preselected
        composeRule.onNodeWithTag("t05_create_recipe_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t05_recipe_cand_add_stock_i-alc").performScrollTo().performClick()
        composeRule.waitForIdle()
        drainLooper()
        composeRule.waitForIdle()

        assertFalse(t05Vm.uiState.value.showRecipeForm)
        composeRule.onNodeWithTag("t06_purchase_form_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("t06_purchase_line_item_0").performScrollTo().assertTextContains("Alkohol 96%", substring = true)
    }

    @Test
    fun addCartItemDialog_clearsSearchOnSelect_keepsDialogOpen_resetsAfterAdd_andPreventsDuplicates() {
        val catalogDao = database.catalogStockCoreDao()
        runBlocking {
            listOf(
                "frg-1" to "Parfum Mawar Merah",
                "frg-2" to "Parfum Melati Putih",
                "frg-3" to "Parfum Vanila Hangat"
            ).forEachIndexed { idx, (prodId, name) ->
                catalogDao.insertProduct(ProductCatalogEntity(prodId, tenantId.value, ProductType.FRAGRANCE.name, name, "Lokal", 1, now, now))
                catalogDao.insertItemPricing(
                    ItemPricingEntity("prc-$idx", tenantId.value, prodId, null, PriceType.SEED_SELL_PER_ML.name, 4_000L, now, null, 1, now)
                )
            }
        }

        val cartRepo = RoomCartRepository(database)
        val washRepo = RoomMethanolWashConfigRepository(database)
        val cashierSession = session(UserRole.CASHIER)
        val cartVm = T07CartViewModel(
            deps = T07Dependencies(
                getMethanolWashConfigUseCase = GetMethanolWashConfigUseCase(washRepo),
                setMethanolWashConfigUseCase = SetMethanolWashConfigUseCase(washRepo, clock),
                getOrCreateActiveCartUseCase = GetOrCreateActiveCartUseCase(cartRepo, clock),
                listCartCatalogOptionsUseCase = ListCartCatalogOptionsUseCase(cartRepo),
                addCartLineUseCase = AddCartLineUseCase(cartRepo, clock),
                updateCartLineQuantityUseCase = UpdateCartLineQuantityUseCase(cartRepo, clock),
                setCartLineMethanolWashUseCase = SetCartLineMethanolWashUseCase(cartRepo, clock),
                removeCartLineUseCase = RemoveCartLineUseCase(cartRepo, clock),
                getRecipesUseCase = GetRecipesUseCase(RoomRecipeUsageRepository(database))
            ),
            session = cashierSession
        ).also { activeCartVms += it }.also { activeCartVms += it }.also { activeCartVms += it }

        composeRule.setContent {
            val state by cartVm.uiState.collectAsState()
            PosParfumTheme {
                T07CartScreen(
                    state = state,
                    isWide = false,
                    onOpenAddItem = cartVm::openAddItemDialog,
                    onCloseAddItem = cartVm::closeAddItemDialog,
                    onAddCatalogItem = cartVm::addCatalogItemToCart,
                    onAddRefillWithRecipe = cartVm::addRefillItemToCart,
                    onUpdateQuantity = cartVm::updateLineQuantity,
                    onToggleWash = cartVm::setLineMethanolWash,
                    onRemoveLine = cartVm::removeLine,
                    onDismissBanner = cartVm::clearBanner
                )
            }
        }
        composeRule.waitUntil(5_000) {
            drainLooper()
            cartVm.uiState.value.cartId != null && cartVm.uiState.value.catalogOptions.size == 3
        }
        composeRule.waitForIdle()

        // Open Add Item dialog
        cartVm.openAddItemDialog()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t07_add_item_dialog").assertIsDisplayed()

        // Search "Parfum" -> all 3 aromas appear
        composeRule.onNodeWithTag("t07_add_search_input").performTextReplacement("Parfum")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t07_add_results_list").assertIsDisplayed()
        composeRule.onNodeWithTag("t07_add_option_frg-1").assertIsDisplayed()
        composeRule.onNodeWithTag("t07_add_option_frg-2").assertIsDisplayed()

        // Select frg-1 -> search input clears, results vanish, dialog stays open, selected summary remains visible
        composeRule.onNodeWithTag("t07_add_option_frg-1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t07_add_item_dialog").assertIsDisplayed()
        composeRule.onAllNodesWithTag("t07_add_search_clear").assertCountEquals(0)
        composeRule.onAllNodesWithTag("t07_add_results_list").assertCountEquals(0)
        composeRule.onAllNodesWithTag("t07_add_search_prompt").assertCountEquals(0)
        composeRule.onNodeWithTag("t07_add_selected_summary").assertIsDisplayed()
        composeRule.onNodeWithText("Dipilih: Parfum Mawar Merah").assertIsDisplayed()

        // Add selected frg-1 -> dialog stays open, selection resets, form ready for next search
        composeRule.onNodeWithTag("t07_add_dialog_confirm").performClick()
        composeRule.waitUntil(5_000) {
            drainLooper()
            cartVm.uiState.value.cartLines.size == 1 && !cartVm.uiState.value.isMutatingCart
        }
        composeRule.waitForIdle()

        assertTrue(cartVm.uiState.value.showAddItemDialog)
        assertEquals(1, cartVm.uiState.value.cartLines.size)
        composeRule.onNodeWithTag("t07_add_item_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("t07_add_dialog_banner").assertIsDisplayed()
        composeRule.onAllNodesWithTag("t07_add_selected_summary").assertCountEquals(0)
        composeRule.onNodeWithTag("t07_add_search_prompt").assertIsDisplayed()

        // Search "Parfum" again -> frg-1 badge shows "Di keranjang: 1", select frg-2 -> search clears again
        composeRule.onNodeWithTag("t07_add_search_input").performScrollTo().performTextReplacement("Parfum")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t07_add_results_list").performScrollTo()
        composeRule.onNodeWithTag("t07_add_option_cart_badge_frg-1", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("t07_add_option_frg-2").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("t07_add_search_clear").assertCountEquals(0)
        composeRule.onAllNodesWithTag("t07_add_results_list").assertCountEquals(0)
        composeRule.onNodeWithText("Dipilih: Parfum Melati Putih").assertIsDisplayed()
        composeRule.onNodeWithTag("t07_add_dialog_confirm").performClick()
        composeRule.waitUntil(5_000) {
            drainLooper()
            cartVm.uiState.value.cartLines.size == 2 && !cartVm.uiState.value.isMutatingCart
        }
        composeRule.waitForIdle()

        assertEquals(2, cartVm.uiState.value.cartLines.size)
        assertEquals(setOf("frg-1", "frg-2"), cartVm.uiState.value.cartLines.map { it.productId.value }.toSet())

        // Subsequent search still works normally
        composeRule.onNodeWithTag("t07_add_search_input").performScrollTo().performTextReplacement("Vanila")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t07_add_option_frg-3").assertIsDisplayed()
        composeRule.onAllNodesWithTag("t07_add_option_frg-1").assertCountEquals(0)
        composeRule.onNodeWithTag("t07_add_option_frg-3").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("t07_add_results_list").assertCountEquals(0)
        composeRule.onNodeWithText("Dipilih: Parfum Vanila Hangat").assertIsDisplayed()
        composeRule.onNodeWithTag("t07_add_dialog_confirm").performClick()
        composeRule.waitUntil(5_000) {
            drainLooper()
            cartVm.uiState.value.cartLines.size == 3 && !cartVm.uiState.value.isMutatingCart
        }
        composeRule.waitForIdle()

        assertEquals(3, cartVm.uiState.value.cartLines.size)
        composeRule.onNodeWithTag("t07_add_dialog_close").performClick()
        composeRule.waitForIdle()
        assertFalse(cartVm.uiState.value.showAddItemDialog)

        // Concurrent double call to addCatalogItemToCart while in-flight cannot duplicate lines.
        // Isolated on a fresh empty cart with a deterministic repository gate so Call 2 is guaranteed
        // to execute while Call 1 is actively suspended in-flight.
        val guardCashierId = UserId("cashier-fixes-guard")
        runBlocking {
            database.tenantCoreDao().insertUser(
                AppUserEntity(guardCashierId.value, tenantId.value, "Kasir Guard", UserRole.CASHIER, 1, now, now)
            )
        }
        val gatedRepo = GatedCartRepository(delegate = cartRepo)
        val guardSession = session(UserRole.CASHIER).copy(userId = guardCashierId)
        val guardVm = T07CartViewModel(
            deps = T07Dependencies(
                getMethanolWashConfigUseCase = GetMethanolWashConfigUseCase(washRepo),
                setMethanolWashConfigUseCase = SetMethanolWashConfigUseCase(washRepo, clock),
                getOrCreateActiveCartUseCase = GetOrCreateActiveCartUseCase(gatedRepo, clock),
                listCartCatalogOptionsUseCase = ListCartCatalogOptionsUseCase(gatedRepo),
                addCartLineUseCase = AddCartLineUseCase(gatedRepo, clock),
                updateCartLineQuantityUseCase = UpdateCartLineQuantityUseCase(gatedRepo, clock),
                setCartLineMethanolWashUseCase = SetCartLineMethanolWashUseCase(gatedRepo, clock),
                removeCartLineUseCase = RemoveCartLineUseCase(gatedRepo, clock)
            ),
            session = guardSession
        ).also { activeCartVms += it }.also { activeCartVms += it }
        composeRule.waitUntil(5_000) {
            drainLooper()
            guardVm.uiState.value.cartId != null && guardVm.uiState.value.catalogOptions.size == 3
        }
        assertEquals(0, guardVm.uiState.value.cartLines.size)

        val guardOpt = guardVm.uiState.value.catalogOptions.first { it.productId.value == "frg-3" }
        val linesBefore = guardVm.uiState.value.cartLines.size
        val successBefore = guardVm.uiState.value.addItemSuccessCount
        gatedRepo.gateEnabled = true
        try {
            guardVm.addCatalogItemToCart(guardOpt, SaleItemType.REFILL, 1, 30, false)
            composeRule.waitUntil(5_000) {
                drainLooper()
                gatedRepo.enteredFirstAdd.isCompleted
            }
            assertTrue(guardVm.uiState.value.isMutatingCart)

            // Invoke a second add strictly while the first call is still suspended in-flight
            guardVm.addCatalogItemToCart(guardOpt, SaleItemType.REFILL, 1, 30, false)
            assertEquals(1, gatedRepo.addCallCount.get())
        } finally {
            gatedRepo.releaseFirstAdd.complete(Unit)
        }

        composeRule.waitUntil(5_000) {
            drainLooper()
            guardVm.uiState.value.cartLines.size > linesBefore && !guardVm.uiState.value.isMutatingCart
        }
        val linesAfter = guardVm.uiState.value.cartLines.size
        assertEquals(1, gatedRepo.addCallCount.get())
        assertEquals(1, linesAfter - linesBefore)
        assertEquals(1, guardVm.uiState.value.addItemSuccessCount - successBefore)
        assertEquals("frg-3", guardVm.uiState.value.cartLines.single().productId.value)
    }

    @Test
    fun refillDialog_autoComputesIngredientBreakdownFromActualFill_andRejectsExceedingCapacity() {
        val catalogDao = database.catalogStockCoreDao()
        val recipeRepo = RoomRecipeUsageRepository(database)
        val catalogRepo = RoomCatalogPricingRepository(database)
        lateinit var recipeIdValue: String
        runBlocking {
            catalogDao.insertProduct(ProductCatalogEntity("p-oud-ui", tenantId.value, ProductType.FRAGRANCE.name, "Oud Royale", "Lokal", 1, now, now))
            catalogDao.insertInventoryItem(InventoryItemEntity("i-oud-ui", tenantId.value, "p-oud-ui", "Bibit Oud Royale", InventoryCategory.SEED.name, UnitType.ML.name, 1, 1, now, now))
            catalogDao.insertItemPricing(ItemPricingEntity("prc-oud-ui", tenantId.value, "p-oud-ui", "i-oud-ui", PriceType.SEED_SELL_PER_ML.name, 4_000L, now, null, 1, now))

            catalogDao.insertProduct(ProductCatalogEntity("p-alc-ui", tenantId.value, ProductType.MATERIAL.name, "Alkohol 96%", null, 1, now, now))
            catalogDao.insertInventoryItem(InventoryItemEntity("i-alc-ui", tenantId.value, "p-alc-ui", "Alkohol 96%", InventoryCategory.ALCOHOL.name, UnitType.ML.name, 1, 1, now, now))
            catalogDao.insertProduct(ProductCatalogEntity("p-dpg-ui", tenantId.value, ProductType.MATERIAL.name, "DPG Murni", null, 1, now, now))
            catalogDao.insertInventoryItem(InventoryItemEntity("i-dpg-ui", tenantId.value, "p-dpg-ui", "DPG Murni", InventoryCategory.DPG.name, UnitType.ML.name, 1, 1, now, now))

            val genericSeedId = com.sumberbarokah.posparfumrefill.domain.recipe.RecipeSeedSlot.itemIdForTenant(tenantId)
            val created = CreateRecipeUseCase(catalogRepo, recipeRepo, clock).execute(
                session(UserRole.OWNER),
                com.sumberbarokah.posparfumrefill.domain.recipe.CreateRecipeInput(
                    recipeName = "Racikan UI 60:30:10",
                    components = listOf(
                        com.sumberbarokah.posparfumrefill.domain.recipe.RecipeComponentInput(genericSeedId, 60, 1),
                        com.sumberbarokah.posparfumrefill.domain.recipe.RecipeComponentInput(com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId("i-alc-ui"), 30, 2),
                        com.sumberbarokah.posparfumrefill.domain.recipe.RecipeComponentInput(com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId("i-dpg-ui"), 10, 3)
                    )
                )
            ) as DomainResult.Success
            recipeIdValue = created.data.id.value
        }

        val cartRepo = RoomCartRepository(database)
        val washRepo = RoomMethanolWashConfigRepository(database)
        val cashierSession = session(UserRole.CASHIER)
        val cartVm = T07CartViewModel(
            deps = T07Dependencies(
                getMethanolWashConfigUseCase = GetMethanolWashConfigUseCase(washRepo),
                setMethanolWashConfigUseCase = SetMethanolWashConfigUseCase(washRepo, clock),
                getOrCreateActiveCartUseCase = GetOrCreateActiveCartUseCase(cartRepo, clock),
                listCartCatalogOptionsUseCase = ListCartCatalogOptionsUseCase(cartRepo),
                addCartLineUseCase = AddCartLineUseCase(cartRepo, clock),
                updateCartLineQuantityUseCase = UpdateCartLineQuantityUseCase(cartRepo, clock),
                setCartLineMethanolWashUseCase = SetCartLineMethanolWashUseCase(cartRepo, clock),
                removeCartLineUseCase = RemoveCartLineUseCase(cartRepo, clock),
                getRecipesUseCase = GetRecipesUseCase(recipeRepo)
            ),
            session = cashierSession
        )

        composeRule.setContent {
            val state by cartVm.uiState.collectAsState()
            PosParfumTheme {
                T07CartScreen(
                    state = state,
                    isWide = false,
                    onOpenAddItem = cartVm::openAddItemDialog,
                    onCloseAddItem = cartVm::closeAddItemDialog,
                    onAddCatalogItem = cartVm::addCatalogItemToCart,
                    onAddRefillWithRecipe = cartVm::addRefillItemToCart,
                    onUpdateQuantity = cartVm::updateLineQuantity,
                    onToggleWash = cartVm::setLineMethanolWash,
                    onRemoveLine = cartVm::removeLine,
                    onDismissBanner = cartVm::clearBanner
                )
            }
        }
        composeRule.waitUntil(5_000) {
            drainLooper()
            cartVm.uiState.value.cartId != null &&
                cartVm.uiState.value.catalogOptions.isNotEmpty() &&
                cartVm.uiState.value.activeRecipes.isNotEmpty()
        }
        composeRule.waitForIdle()

        cartVm.openAddItemDialog()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t07_add_search_input").performTextReplacement("Oud")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t07_add_option_p-oud-ui").performClick()
        composeRule.waitForIdle()

        // Enter capacity 50ml, actual fill 30ml, choose Racikan UI 60:30:10 -> 18 / 9 / 3 ml
        composeRule.onNodeWithTag("t07_add_capacity_ml_input").performScrollTo().performTextReplacement("50")
        composeRule.onNodeWithTag("t07_add_actual_fill_ml_input").performScrollTo().performTextReplacement("30")
        composeRule.onNodeWithTag("t07_add_recipe_$recipeIdValue").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("t07_add_auto_breakdown_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("18 ml").assertIsDisplayed()
        composeRule.onNodeWithText("9 ml").assertIsDisplayed()
        composeRule.onNodeWithText("3 ml").assertIsDisplayed()

        // Exceeding capacity (60 > 50) displays inline error and rejects confirm
        composeRule.onNodeWithTag("t07_add_actual_fill_ml_input").performScrollTo().performTextReplacement("60")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t07_add_volume_error").performScrollTo().assertIsDisplayed()
        assertTrue(cartVm.uiState.value.cartLines.isEmpty())

        // Restore valid 30ml fill and confirm -> saved with capacity 50, actual 30, and recipeId
        composeRule.onNodeWithTag("t07_add_actual_fill_ml_input").performScrollTo().performTextReplacement("30")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t07_add_dialog_confirm").performClick()
        composeRule.waitUntil(5_000) {
            drainLooper()
            cartVm.uiState.value.cartLines.size == 1 && !cartVm.uiState.value.isMutatingCart
        }
        val savedLine = cartVm.uiState.value.cartLines.single()
        assertEquals(50, savedLine.containerCapacityMl)
        assertEquals(30, savedLine.actualFillMl)
        assertEquals(recipeIdValue, savedLine.recipeId?.value)
    }

    private class GatedCartRepository(
        private val delegate: CartRepository
    ) : CartRepository by delegate {
        val addCallCount = AtomicInteger(0)
        val enteredFirstAdd = CompletableDeferred<Unit>()
        val releaseFirstAdd = CompletableDeferred<Unit>()

        @Volatile
        var gateEnabled: Boolean = false

        override suspend fun addCartLine(
            tenantId: TenantId,
            input: AddCartLineInput,
            nowEpochMillis: Long,
            newLineId: String
        ): DomainResult<CartRecord> {
            val callNumber = addCallCount.incrementAndGet()
            if (gateEnabled && callNumber == 1) {
                enteredFirstAdd.complete(Unit)
                releaseFirstAdd.await()
            }
            return delegate.addCartLine(tenantId, input, nowEpochMillis, newLineId)
        }
    }
}
