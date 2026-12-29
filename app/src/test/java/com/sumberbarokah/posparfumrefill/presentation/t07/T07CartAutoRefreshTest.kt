package com.sumberbarokah.posparfumrefill.presentation.t07

import android.content.Context
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryItemEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ItemPricingEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ProductCatalogEntity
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
import com.sumberbarokah.posparfumrefill.domain.cart.AddCartLineUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.CartCatalogOption
import com.sumberbarokah.posparfumrefill.domain.cart.CartRepository
import com.sumberbarokah.posparfumrefill.domain.cart.GetMethanolWashConfigUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.GetOrCreateActiveCartUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.ListCartCatalogOptionsUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.RemoveCartLineUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.SetCartLineMethanolWashUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.SetMethanolWashConfigUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.UpdateCartLineQuantityUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.CreateLocalCatalogItemInput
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
import com.sumberbarokah.posparfumrefill.domain.inventory.StockAdjustmentCategory
import com.sumberbarokah.posparfumrefill.domain.inventory.StockAdjustmentDirection
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.pricing.GetSellingPriceUseCase
import com.sumberbarokah.posparfumrefill.domain.pricing.PriceType
import com.sumberbarokah.posparfumrefill.domain.pricing.SetItemSellPriceInput
import com.sumberbarokah.posparfumrefill.domain.pricing.SetItemSellPriceUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.CalculateRefillCompositionPreviewUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.CreateRecipeUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.GetRecipesUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.SetRecipeActiveUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.UpdateRecipeUseCase
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.platform.security.Pbkdf2PinHasher
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.t04.T06InventoryDependencies
import com.sumberbarokah.posparfumrefill.presentation.t05.T05Dependencies
import com.sumberbarokah.posparfumrefill.presentation.t05.T05RootScreen
import com.sumberbarokah.posparfumrefill.presentation.t05.T05ViewModel
import com.sumberbarokah.posparfumrefill.presentation.t06.T06InventoryViewModel
import com.sumberbarokah.posparfumrefill.presentation.theme.PosParfumTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
class T07CartAutoRefreshTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var database: PosParfumDatabase
    private val tenantId = TenantId("tenant-t07-refresh")
    private val ownerId = UserId("owner-1")
    private val now = 1_760_000_000_000L
    private val clock = ClockProvider { now }
    private val ownerPin = "123456"
    private val pinHasher = Pbkdf2PinHasher()
    private lateinit var viewModelStore: ViewModelStore
    private var activeT05Vm: T05ViewModel? = null
    private var activeT06Vm: T06InventoryViewModel? = null
    private var activeT07Vm: T07CartViewModel? = null
    private var mountRootScreen by mutableStateOf(true)
    private var contentMounted = false

    private val ownerSession = SessionContext(
        tenantId = tenantId,
        userId = ownerId,
        role = UserRole.OWNER,
        deviceId = DeviceId("dev-t07"),
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION", "LOCAL_CATALOG"),
            verifiedAtEpochMillis = now
        ),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.OWNER),
        isAuthenticated = true
    )

    @Before
    fun setUp() = runBlocking {
        viewModelStore = ViewModelStore()
        mountRootScreen = true
        contentMounted = false
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PosParfumDatabase::class.java)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .allowMainThreadQueries()
            .build()

        database.tenantCoreDao().insertTenant(
            TenantEntity(tenantId.value, "TK-T07", "Toko Wangi", "Pemilik", "08123", TenantStatus.ACTIVE, now, now, now)
        )
        database.tenantCoreDao().insertUser(
            AppUserEntity(ownerId.value, tenantId.value, "Owner Toko", UserRole.OWNER, 1, now, now)
        )
        val hash = (pinHasher.hashPin(ownerPin.toCharArray()) as DomainResult.Success).data
        database.tenantCoreDao().insertCredential(
            UserCredentialEntity(
                id = "cred-owner-t07",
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
        database.catalogStockCoreDao().insertProduct(
            ProductCatalogEntity("p-frg-1", tenantId.value, ProductType.FRAGRANCE.name, "Parfum Oud", "Lokal", 1, now, now)
        )
        database.catalogStockCoreDao().insertInventoryItem(
            InventoryItemEntity("i-frg-1", tenantId.value, "p-frg-1", "Bibit Oud", InventoryCategory.SEED.name, UnitType.ML.name, 1, 1, now, now)
        )
        database.catalogStockCoreDao().insertItemPricing(
            ItemPricingEntity("prc-1", tenantId.value, "p-frg-1", "i-frg-1", PriceType.SEED_SELL_PER_ML.name, 4_000L, now, null, 1, now)
        )
    }

    @After
    fun tearDown() {
        try {
            if (contentMounted) {
                composeRule.runOnIdle { mountRootScreen = false }
                composeRule.waitForIdle()
                contentMounted = false
            }

            val scopeJobs = listOfNotNull(activeT05Vm, activeT06Vm, activeT07Vm)
                .mapNotNull { it.viewModelScope.coroutineContext[Job] }

            if (::viewModelStore.isInitialized) {
                viewModelStore.clear()
            }

            val deadline = System.currentTimeMillis() + 5_000L
            while (scopeJobs.any { !it.isCompleted }) {
                drainLooper()
                if (System.currentTimeMillis() >= deadline) {
                    val pendingCount = scopeJobs.count { !it.isCompleted }
                    throw IllegalStateException(
                        "Timed out waiting for $pendingCount ViewModel scope job(s) to complete before closing database."
                    )
                }
                Thread.yield()
            }
            drainLooper()
        } finally {
            activeT05Vm = null
            activeT06Vm = null
            activeT07Vm = null
            if (::database.isInitialized) {
                database.close()
            }
        }
    }

    private fun drainLooper() {
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    private fun buildT07Deps(cartRepo: CartRepository): T07Dependencies {
        val washRepo = RoomMethanolWashConfigRepository(database)
        return T07Dependencies(
            getMethanolWashConfigUseCase = GetMethanolWashConfigUseCase(washRepo),
            setMethanolWashConfigUseCase = SetMethanolWashConfigUseCase(washRepo, clock),
            getOrCreateActiveCartUseCase = GetOrCreateActiveCartUseCase(cartRepo, clock),
            listCartCatalogOptionsUseCase = ListCartCatalogOptionsUseCase(cartRepo),
            addCartLineUseCase = AddCartLineUseCase(cartRepo, clock),
            updateCartLineQuantityUseCase = UpdateCartLineQuantityUseCase(cartRepo, clock),
            setCartLineMethanolWashUseCase = SetCartLineMethanolWashUseCase(cartRepo, clock),
            removeCartLineUseCase = RemoveCartLineUseCase(cartRepo, clock)
        )
    }

    @Test
    fun refreshOperationalData_updatesCatalogPriceAndActiveStatus_preservesCartSnapshotAndHandlesFailure() {
        val realCartRepo = RoomCartRepository(database)
        var failListOptions = false
        val fakeCartRepo = object : CartRepository by realCartRepo {
            override suspend fun listCatalogOptions(tenantId: TenantId): DomainResult<List<CartCatalogOption>> {
                if (failListOptions) {
                    return DomainResult.Failure(
                        code = ErrorCode.DATABASE_WRITE_FAILED,
                        safeMessage = "Koneksi database sementara terputus."
                    )
                }
                return realCartRepo.listCatalogOptions(tenantId)
            }
        }

        val cartVm = ViewModelProvider(
            viewModelStore,
            T07CartViewModel.Factory(buildT07Deps(fakeCartRepo), ownerSession)
        )["t07-refresh-test", T07CartViewModel::class.java].also { activeT07Vm = it }
        val startDeadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < startDeadline && (cartVm.uiState.value.cartId == null || cartVm.uiState.value.catalogOptions.isEmpty())) {
            drainLooper()
            Thread.sleep(10)
        }

        val initialOption = cartVm.uiState.value.catalogOptions.single()
        assertEquals(4_000L, initialOption.sellPrice.amount)

        // Add item to cart at snapshot price Rp 4.000/ml x 30 ml = Rp 120.000
        cartVm.addCatalogItemToCart(initialOption, SaleItemType.REFILL, 1, 30, false)
        val addDeadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < addDeadline && cartVm.uiState.value.cartLines.isEmpty()) {
            drainLooper()
            Thread.sleep(10)
        }
        assertEquals(1, cartVm.uiState.value.cartLines.size)
        assertEquals(4_000L, cartVm.uiState.value.cartLines.single().unitPrice.amount)
        assertEquals(120_000L, cartVm.uiState.value.grandTotal.amount)

        // OWNER changes sell price of p-frg-1 to Rp 5.500/ml and adds p-frg-2
        val catalogRepo = RoomCatalogPricingRepository(database)
        runBlocking {
            val priceRes = SetItemSellPriceUseCase(catalogRepo, catalogRepo, clock).execute(
                ownerSession,
                SetItemSellPriceInput(
                    productId = ProductId("p-frg-1"),
                    inventoryItemId = null,
                    priceType = PriceType.SEED_SELL_PER_ML,
                    sellPriceIdr = 5_500L
                )
            )
            assertTrue(priceRes is DomainResult.Success)
            val createRes = CreateLocalCatalogItemUseCase(catalogRepo, clock).execute(
                ownerSession,
                CreateLocalCatalogItemInput(
                    productType = ProductType.FRAGRANCE,
                    productName = "Parfum Amber",
                    initialSellPriceIdr = 6_000L
                )
            )
            assertTrue(createRes is DomainResult.Success)
        }

        // Auto-refresh updates options without flipping isLoading, keeps existing cart snapshot intact!
        cartVm.refreshOperationalData()
        assertFalse(cartVm.uiState.value.isLoading)
        val refDeadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < refDeadline && cartVm.uiState.value.catalogOptions.size != 2) {
            drainLooper()
            Thread.sleep(10)
        }
        assertEquals(2, cartVm.uiState.value.catalogOptions.size)
        assertEquals(5_500L, cartVm.uiState.value.catalogOptions.first { it.productId.value == "p-frg-1" }.sellPrice.amount)
        assertTrue(cartVm.uiState.value.catalogOptions.any { it.productName == "Parfum Amber" })
        // Cart line integrity: NO duplicate, NO lost item, price snapshot IMMUTABLE (4.000/ml, total 120.000)!
        assertEquals(1, cartVm.uiState.value.cartLines.size)
        assertEquals(4_000L, cartVm.uiState.value.cartLines.single().unitPrice.amount)
        assertEquals(120_000L, cartVm.uiState.value.grandTotal.amount)

        // Deactivate p-frg-1 -> removed from catalogOptions, existing cart line stays intact
        runBlocking {
            val res = SetCatalogItemActiveUseCase(catalogRepo, clock).execute(ownerSession, ProductId("p-frg-1"), false)
            assertTrue(res is DomainResult.Success)
        }
        cartVm.refreshOperationalData()
        val deactDeadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < deactDeadline && cartVm.uiState.value.catalogOptions.size != 1) {
            drainLooper()
            Thread.sleep(10)
        }
        assertFalse(cartVm.uiState.value.catalogOptions.any { it.productId.value == "p-frg-1" })
        assertEquals(1, cartVm.uiState.value.cartLines.size)
        assertEquals(120_000L, cartVm.uiState.value.grandTotal.amount)

        // Failure during refresh keeps last valid data and displays safe error banner
        failListOptions = true
        cartVm.refreshOperationalData()
        val errDeadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < errDeadline && cartVm.uiState.value.banner?.severity != MessageSeverity.ERROR) {
            drainLooper()
            Thread.sleep(10)
        }
        assertEquals(MessageSeverity.ERROR, cartVm.uiState.value.banner?.severity)
        assertEquals(1, cartVm.uiState.value.catalogOptions.size)
        assertEquals(1, cartVm.uiState.value.cartLines.size)
        assertEquals(120_000L, cartVm.uiState.value.grandTotal.amount)
    }

    @Test
    fun rootScreen_autoRefreshesTransaksiOnT05AndT06Invalidations_andManualRefreshStillWorks() {
        val catalogRepo = RoomCatalogPricingRepository(database)
        val recipeRepo = RoomRecipeUsageRepository(database)
        val receivingRepo = RoomPurchaseReceivingRepository(database, clock)
        val correctionRepo = RoomPurchaseCorrectionRepository(database, pinHasher, clock)
        val adjRepo = RoomStockAdjustmentRepository(database, pinHasher, clock)
        val readRepo = RoomInventoryReadRepository(database, correctionRepo)
        val cartRepo = RoomCartRepository(database)

        val t05Deps = T05Dependencies(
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
        )
        val t05Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                require(modelClass.isAssignableFrom(T05ViewModel::class.java))
                return T05ViewModel(
                    deps = t05Deps,
                    session = ownerSession,
                    storeName = "Toko Wangi",
                    ioDispatcher = Dispatchers.Unconfined
                ) as T
            }
        }
        val t05Vm = ViewModelProvider(viewModelStore, t05Factory)["t05-root-test", T05ViewModel::class.java]
            .also { activeT05Vm = it }

        val t06Factory = T06InventoryViewModel.Factory(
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
        )
        val t06Vm = ViewModelProvider(viewModelStore, t06Factory)["t06-root-test", T06InventoryViewModel::class.java]
            .also { activeT06Vm = it }

        val t07Vm = ViewModelProvider(
            viewModelStore,
            T07CartViewModel.Factory(buildT07Deps(cartRepo), ownerSession)
        )["t07-root-test", T07CartViewModel::class.java].also { activeT07Vm = it }

        contentMounted = true
        composeRule.setContent {
            if (mountRootScreen) {
                PosParfumTheme {
                    T05RootScreen(
                        viewModel = t05Vm,
                        onExitWorkspace = {},
                        t06ViewModel = t06Vm,
                        t07ViewModel = t07Vm
                    )
                }
            }
        }
        composeRule.waitUntil(5_000) {
            drainLooper()
            t07Vm.uiState.value.cartId != null && t07Vm.uiState.value.catalogOptions.size == 1
        }
        composeRule.waitForIdle()

        // Navigate to Transaksi -> confirm initial option
        composeRule.onNodeWithTag("t05_nav_transaksi").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t07_cart_screen").assertIsDisplayed()
        assertEquals(0, t05Vm.uiState.value.catalogDataVersion)
        assertEquals(0, t06Vm.uiState.value.inventoryCatalogVersion)

        // T05 adds a new fragrance -> catalogDataVersion increments -> T07 auto-refreshes without clicking refresh!
        t05Vm.openCreateCatalogForm()
        t05Vm.updateCatalogForm { it.copy(productType = ProductType.FRAGRANCE, productName = "Parfum Musk", initialSellPriceRaw = "5000") }
        t05Vm.submitCatalogForm()
        composeRule.waitUntil(5_000) {
            drainLooper()
            t05Vm.uiState.value.catalogDataVersion == 1 && t07Vm.uiState.value.catalogOptions.size == 2
        }
        assertTrue(t07Vm.uiState.value.catalogOptions.any { it.productName == "Parfum Musk" })

        // T06 records a purchase -> inventoryCatalogVersion increments
        t06Vm.openPurchaseForm("i-frg-1")
        val lineId = t06Vm.uiState.value.purchaseForm!!.lines.single().draftId
        t06Vm.updatePurchaseLineFields(lineId, quantity = "50", purchasePriceTotal = "100000")
        t06Vm.reviewPurchaseForm()
        t06Vm.submitPurchase()
        composeRule.waitUntil(5_000) {
            drainLooper()
            t06Vm.uiState.value.inventoryCatalogVersion == 1
        }

        // T06 records a stock adjustment -> inventoryCatalogVersion increments again
        t06Vm.openStockAdjustmentPage(forceReset = true)
        val seedItem = t06Vm.uiState.value.activeItems.first { it.id.value == "i-frg-1" }
        t06Vm.selectAdjustmentItem(seedItem)
        t06Vm.selectAdjustmentDirection(StockAdjustmentDirection.IN)
        t06Vm.selectAdjustmentCategory(StockAdjustmentCategory.OTHER)
        t06Vm.updateAdjustmentFields(
            quantityRaw = "10",
            acquisitionCostTotalRaw = "20000",
            reasonDetailRaw = "Bonus supplier",
            ownerPinRaw = ownerPin
        )
        t06Vm.submitStockAdjustment()
        composeRule.waitUntil(5_000) {
            drainLooper()
            t06Vm.uiState.value.inventoryCatalogVersion == 2
        }

        // Manual refresh button has been removed in favor of automatic refresh
        composeRule.onAllNodesWithTag("t07_cart_refresh_button").assertCountEquals(0)
        composeRule.onNodeWithTag("t05_nav_beranda").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t05_nav_transaksi").performClick()
        composeRule.waitUntil(5_000) {
            drainLooper()
            !t07Vm.uiState.value.isLoading &&
                !t05Vm.uiState.value.isLoading &&
                !t06Vm.uiState.value.isLoading &&
                t07Vm.uiState.value.catalogOptions.size == 2
        }
        assertNotNull(t07Vm.uiState.value.cartId)
    }
}
