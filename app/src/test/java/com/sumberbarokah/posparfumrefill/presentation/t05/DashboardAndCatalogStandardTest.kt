package com.sumberbarokah.posparfumrefill.presentation.t05

import android.content.Context
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CartEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CartLineEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CheckoutAttemptEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.SaleLineEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.SaleTransactionEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantCentralCatalogSelectionEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantEntity
import com.sumberbarokah.posparfumrefill.data.repository.RoomCatalogPricingRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomDashboardSalesReadRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomRecipeUsageRepository
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogSortOption
import com.sumberbarokah.posparfumrefill.domain.catalog.CreateLocalCatalogItemUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.DeleteCatalogItemUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.GetCatalogItemDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.GetDashboardSalesSummaryUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryCategory
import com.sumberbarokah.posparfumrefill.domain.catalog.ListInventoryItemsUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.ManageProductAliasesUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.ProductType
import com.sumberbarokah.posparfumrefill.domain.catalog.SearchCatalogUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.SetCatalogItemActiveUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.UpdateLocalCatalogItemUseCase
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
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
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.domain.usage.GetCashierUsageLimitsUseCase
import com.sumberbarokah.posparfumrefill.domain.usage.SetCashierUsageLimitUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DashboardAndCatalogStandardTest {

    private lateinit var database: PosParfumDatabase
    private val zoneId: ZoneId = ZoneId.of("Asia/Jakarta")
    private val nowZoned: ZonedDateTime = ZonedDateTime.of(2026, 12, 20, 14, 0, 0, 0, zoneId)
    private val now: Long = nowZoned.toInstant().toEpochMilli()
    private val earlierThisMonth: Long = ZonedDateTime.of(2026, 12, 5, 10, 0, 0, 0, zoneId).toInstant().toEpochMilli()
    private val clock = ClockProvider { now }

    private val tenantA = TenantId("tenant-std-a")
    private val ownerA = UserId("owner-std-a")
    private val cashierA = UserId("cashier-std-a")

    private val tenantB = TenantId("tenant-std-b")
    private val ownerB = UserId("owner-std-b")

    @Before
    fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PosParfumDatabase::class.java)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .allowMainThreadQueries()
            .build()

        val coreDao = database.tenantCoreDao()
        coreDao.insertTenant(TenantEntity(tenantA.value, "TK-A", "Toko A", "Owner A", "0811", TenantStatus.ACTIVE, now, now, now))
        coreDao.insertUser(AppUserEntity(ownerA.value, tenantA.value, "Owner A", UserRole.OWNER, 1, now, now))
        coreDao.insertUser(AppUserEntity(cashierA.value, tenantA.value, "Cashier A", UserRole.CASHIER, 1, now, now))

        coreDao.insertTenant(TenantEntity(tenantB.value, "TK-B", "Toko B", "Owner B", "0822", TenantStatus.ACTIVE, now, now, now))
        coreDao.insertUser(AppUserEntity(ownerB.value, tenantB.value, "Owner B", UserRole.OWNER, 1, now, now))
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun buildDeps(): T05Dependencies {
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

    private fun session(tenantId: TenantId, userId: UserId, role: UserRole): SessionContext = SessionContext(
        tenantId = tenantId,
        userId = userId,
        role = role,
        deviceId = DeviceId("dev-std"),
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.BIASA,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION", "LOCAL_CATALOG"),
            verifiedAtEpochMillis = now
        ),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(role),
        isAuthenticated = true
    )

    private fun drainMain(vm: T05ViewModel, condition: ((T05UiState) -> Boolean)? = null) {
        val mainLooper = Shadows.shadowOf(Looper.getMainLooper())
        val deadline = System.currentTimeMillis() + 5_000L
        while (System.currentTimeMillis() < deadline) {
            mainLooper.idle()
            val s = vm.uiState.value
            if (!s.isLoading && !s.isSubmitting && (condition == null || condition(s))) {
                mainLooper.idle()
                return
            }
            Thread.sleep(10)
        }
        mainLooper.idle()
    }

    private suspend fun insertSettledSale(
        tenantId: TenantId,
        cashierId: UserId,
        txId: String,
        txNumber: String,
        productId: String,
        itemName: String,
        quantity: Int,
        unitPrice: Long,
        settledAt: Long,
        itemType: String = "FRAGRANCE",
        status: String = "SETTLED"
    ) {
        val salesDao = database.salesCoreDao()
        val total = quantity * unitPrice
        val cartId = "cart-$txId"
        val cartLineId = "cl-$txId"
        val attemptId = "att-$txId"
        salesDao.insertCart(CartEntity(cartId, tenantId.value, cashierId.value, "CHECKED_OUT", settledAt, settledAt))
        salesDao.insertCartLine(
            CartLineEntity(
                id = cartLineId,
                tenantId = tenantId.value,
                cartId = cartId,
                lineOrder = 1,
                itemType = itemType,
                productId = productId,
                inventoryItemId = null,
                quantity = quantity,
                unitType = "ML",
                unitPriceSnapshot = unitPrice,
                subtotal = total,
                recipeId = null,
                containerCapacityMl = null,
                actualFillMl = null,
                methanolWashEnabled = 0,
                customerLabel = null,
                createdAt = settledAt
            )
        )
        salesDao.insertCheckoutAttempt(
            CheckoutAttemptEntity(attemptId, tenantId.value, cartId, "idem-$txId", "hash-$txId", "SUCCEEDED", txId, null, settledAt, settledAt)
        )
        salesDao.insertSaleTransaction(
            SaleTransactionEntity(
                id = txId,
                tenantId = tenantId.value,
                transactionNumber = txNumber,
                cartId = cartId,
                checkoutAttemptId = attemptId,
                customerId = null,
                customerMemberNumberSnapshot = null,
                customerNameSnapshot = null,
                customerContactSnapshot = null,
                cashierUserId = cashierId.value,
                cashierNameSnapshot = "Cashier",
                storeNameSnapshot = "Toko",
                storeAddressSnapshot = null,
                storePhoneSnapshot = null,
                status = status,
                grossTotal = total,
                discountTotal = 0L,
                grandTotal = total,
                settledAt = settledAt,
                createdAt = settledAt
            )
        )
        salesDao.insertSaleLine(
            SaleLineEntity(
                id = "sl-$txId",
                tenantId = tenantId.value,
                transactionId = txId,
                sourceCartLineId = cartLineId,
                lineOrder = 1,
                itemType = itemType,
                productId = productId,
                itemNameSnapshot = itemName,
                quantity = quantity,
                unitType = "ML",
                unitPriceSnapshot = unitPrice,
                subtotal = total,
                discountAllocated = 0L,
                netTotal = total,
                createdAt = settledAt
            )
        )
    }

    @Test
    fun dashboardSummary_emptyStateAndRealSettledSalesWithTenantIsolation() = runBlocking {
        val deps = buildDeps()
        val ownerSessionA = session(tenantA, ownerA, UserRole.OWNER)
        val cashierSessionA = session(tenantA, cashierA, UserRole.CASHIER)
        val ownerSessionB = session(tenantB, ownerB, UserRole.OWNER)
        val vm = T05ViewModel(deps, ownerSessionA, "Toko A", Dispatchers.Unconfined)
        drainMain(vm)

        val emptySummary = vm.uiState.value.dashboardSalesSummary
        assertNotNull(emptySummary)
        assertFalse(emptySummary!!.hasSalesThisMonth)
        assertEquals(0L, emptySummary.todaySalesTotalIdr)
        assertEquals(0L, emptySummary.monthSalesTotalIdr)
        assertEquals(0, emptySummary.todayTransactionCount)
        assertEquals(0, emptySummary.monthTransactionCount)
        assertNull(emptySummary.topSellingAroma)
        assertNull(emptySummary.leastSellingAroma)

        vm.openCreateCatalogForm()
        vm.updateCatalogForm {
            it.copy(
                productType = ProductType.FRAGRANCE,
                inventoryCategory = InventoryCategory.SEED,
                productName = "Oud Royal",
                brand = "House A",
                gender = "Unisex",
                fragranceFamily = "Woody",
                topNotes = "Saffron",
                seasonRecommendation = "Musim Hujan",
                timeOfDayRecommendation = "Malam",
                initialSellPriceRaw = "5000"
            )
        }
        vm.submitCatalogForm()
        drainMain(vm) { !it.showCatalogForm && it.catalogItems.size == 1 }

        vm.openCreateCatalogForm()
        vm.updateCatalogForm {
            it.copy(
                productType = ProductType.FRAGRANCE,
                inventoryCategory = InventoryCategory.SEED,
                productName = "Citrus Mist",
                brand = "House A",
                gender = "Pria",
                fragranceFamily = "Citrus",
                topNotes = "Bergamot",
                seasonRecommendation = "Musim Kemarau",
                timeOfDayRecommendation = "Siang",
                initialSellPriceRaw = "4000"
            )
        }
        vm.submitCatalogForm()
        drainMain(vm) { !it.showCatalogForm && it.catalogItems.size == 2 }

        val oudId = vm.uiState.value.catalogItems.first { it.productName == "Oud Royal" }.productId.value
        val citrusId = vm.uiState.value.catalogItems.first { it.productName == "Citrus Mist" }.productId.value

        val vmB = T05ViewModel(deps, ownerSessionB, "Toko B", Dispatchers.Unconfined)
        drainMain(vmB)
        vmB.openCreateCatalogForm()
        vmB.updateCatalogForm {
            it.copy(
                productType = ProductType.FRAGRANCE,
                inventoryCategory = InventoryCategory.SEED,
                productName = "Secret B",
                initialSellPriceRaw = "10000"
            )
        }
        vmB.submitCatalogForm()
        drainMain(vmB) { !it.showCatalogForm && it.catalogItems.size == 1 }
        val secretBId = vmB.uiState.value.catalogItems.first().productId.value

        insertSettledSale(tenantA, cashierA, "tx-1", "INV-001", oudId, "Oud Royal", 30, 5000L, now)
        insertSettledSale(tenantA, cashierA, "tx-2", "INV-002", citrusId, "Citrus Mist", 10, 4000L, earlierThisMonth)
        insertSettledSale(tenantA, cashierA, "tx-void", "INV-CANCEL", oudId, "Oud Royal", 100, 5000L, now, status = "CANCELLED")
        insertSettledSale(tenantB, ownerB, "tx-b1", "INV-B01", secretBId, "Secret B", 50, 10000L, now)

        val summaryResult = deps.getDashboardSalesSummaryUseCase!!.execute(cashierSessionA)
        assertTrue(summaryResult is DomainResult.Success)
        val summary = (summaryResult as DomainResult.Success).data
        assertEquals(150_000L, summary.todaySalesTotalIdr)
        assertEquals(190_000L, summary.monthSalesTotalIdr)
        assertEquals(1, summary.todayTransactionCount)
        assertEquals(2, summary.monthTransactionCount)
        assertEquals("Oud Royal", summary.topSellingAroma?.aromaName)
        assertEquals(30, summary.topSellingAroma?.totalQuantity)
        assertEquals("Citrus Mist", summary.leastSellingAroma?.aromaName)
        assertEquals(10, summary.leastSellingAroma?.totalQuantity)
        assertEquals(2, summary.recentTransactions.size)
        assertEquals("INV-001", summary.recentTransactions.first().transactionNumber)

        vm.openProductDetail(ProductId(oudId))
        drainMain(vm) { it.selectedDetail != null }
        vm.openEditCatalogForm(vm.uiState.value.selectedDetail!!)
        vm.updateCatalogForm { it.copy(productName = "Oud Royal Reserve", gender = "Pria") }
        vm.submitCatalogForm()
        drainMain(vm) { !it.showCatalogForm && it.selectedDetail?.product?.productName == "Oud Royal Reserve" }

        assertEquals(oudId, vm.uiState.value.selectedDetail!!.product.id.value)
        assertEquals("Pria", vm.uiState.value.selectedDetail!!.fragranceProfile?.gender)
        val afterEditSummary = (deps.getDashboardSalesSummaryUseCase.execute(ownerSessionA) as DomainResult.Success).data
        assertEquals("Oud Royal", afterEditSummary.topSellingAroma?.aromaName)
    }

    @Test
    fun catalogFiltersSearchAndValidation() {
        val deps = buildDeps()
        val vm = T05ViewModel(deps, session(tenantA, ownerA, UserRole.OWNER), "Toko A", Dispatchers.Unconfined)
        drainMain(vm)

        vm.openCreateCatalogForm()
        vm.updateCatalogForm { it.copy(productName = "   ", initialSellPriceRaw = "4000") }
        vm.submitCatalogForm()
        assertTrue(vm.uiState.value.showCatalogForm)
        assertNotNull(vm.uiState.value.catalogForm.fieldErrors["product_name"])

        vm.updateCatalogForm {
            it.copy(
                productType = ProductType.FRAGRANCE,
                inventoryCategory = InventoryCategory.SEED,
                productName = "Ocean Breeze",
                brand = "Brand X",
                gender = "Pria",
                fragranceFamily = "Fresh",
                seasonRecommendation = "Musim Panas",
                timeOfDayRecommendation = "Pagi",
                initialSellPriceRaw = "4500"
            )
        }
        vm.submitCatalogForm()
        drainMain(vm) { !it.showCatalogForm && it.catalogItems.size == 1 }

        vm.openCreateCatalogForm()
        vm.updateCatalogForm {
            it.copy(
                productType = ProductType.FRAGRANCE,
                inventoryCategory = InventoryCategory.SEED,
                productName = "Velvet Rose",
                brand = "Brand Y",
                gender = "Wanita",
                fragranceFamily = "Floral",
                seasonRecommendation = "Musim Hujan",
                timeOfDayRecommendation = "Malam",
                initialSellPriceRaw = ""
            )
        }
        vm.submitCatalogForm()
        drainMain(vm) { !it.showCatalogForm && it.catalogItems.size == 2 }

        assertEquals(2, vm.uiState.value.allActiveCatalogCount)
        assertEquals(1, vm.uiState.value.unpricedActiveCatalogCount)

        vm.toggleUnpricedFilter(true)
        drainMain(vm) { it.catalogItems.size == 1 }
        assertEquals(1, vm.uiState.value.catalogItems.size)
        assertEquals("Velvet Rose", vm.uiState.value.catalogItems.first().productName)

        vm.resetAllCatalogFilters()
        drainMain(vm) { it.catalogItems.size == 2 }
        assertEquals(2, vm.uiState.value.catalogItems.size)
        vm.selectGenderFilter("Pria")
        drainMain(vm) { it.catalogItems.size == 1 }
        assertEquals(1, vm.uiState.value.catalogItems.size)
        assertEquals("Ocean Breeze", vm.uiState.value.catalogItems.first().productName)

        vm.resetAllCatalogFilters()
        drainMain(vm) { it.catalogItems.size == 2 }
        vm.selectFamilyFilter("Floral")
        drainMain(vm) { it.catalogItems.size == 1 }
        assertEquals(1, vm.uiState.value.catalogItems.size)
        assertEquals("Velvet Rose", vm.uiState.value.catalogItems.first().productName)

        vm.resetAllCatalogFilters()
        drainMain(vm) { it.catalogItems.size == 2 }
        vm.updateSearchQuery("Musim Panas")
        drainMain(vm) { it.catalogItems.size == 1 }
        assertEquals("Ocean Breeze", vm.uiState.value.catalogItems.first().productName)

        vm.updateSearchQuery("Malam")
        drainMain(vm) { it.catalogItems.size == 1 && it.catalogItems.first().productName == "Velvet Rose" }
        assertEquals("Velvet Rose", vm.uiState.value.catalogItems.first().productName)
    }

    @Test
    fun unifiedSearchAndMultiFilter_preservesSearchQuerySortsAllModesAndIsolatesCentralCatalog() = runBlocking {
        val deps = buildDeps()
        val ownerSessionA = session(tenantA, ownerA, UserRole.OWNER)
        val ownerSessionB = session(tenantB, ownerB, UserRole.OWNER)
        val vm = T05ViewModel(deps, ownerSessionA, "Toko A", Dispatchers.Unconfined)
        drainMain(vm)

        // 1. Parfum Wanita Floral priced 6000
        vm.openCreateCatalogForm()
        vm.updateCatalogForm {
            it.copy(
                productType = ProductType.FRAGRANCE,
                inventoryCategory = InventoryCategory.SEED,
                productName = "Amber Bloom",
                brand = "Atelier Lux",
                gender = "Wanita",
                fragranceFamily = "Floral",
                topNotes = "Pear, Mandarin",
                middleNotes = "Tuberose",
                baseNotes = "Benzoin",
                overallNotes = "Sweet Floral Warm",
                seasonRecommendation = "Musim Hujan",
                timeOfDayRecommendation = "Malam",
                aliasesText = "Ambra Bunga, Signature Pink",
                initialSellPriceRaw = "6000"
            )
        }
        vm.submitCatalogForm()
        drainMain(vm) { !it.showCatalogForm && it.catalogItems.size == 1 }

        // 2. Parfum Wanita Floral priced 3000
        vm.openCreateCatalogForm()
        vm.updateCatalogForm {
            it.copy(
                productType = ProductType.FRAGRANCE,
                inventoryCategory = InventoryCategory.SEED,
                productName = "Jasmine Dew",
                brand = "Atelier Lux",
                gender = "Wanita",
                fragranceFamily = "Floral",
                topNotes = "Neroli",
                middleNotes = "Jasmine Sambac",
                baseNotes = "White Musk",
                overallNotes = "Clean Floral",
                seasonRecommendation = "Musim Panas",
                timeOfDayRecommendation = "Pagi",
                aliasesText = "Melati Segar",
                initialSellPriceRaw = "3000"
            )
        }
        vm.submitCatalogForm()
        drainMain(vm) { !it.showCatalogForm && it.catalogItems.size == 2 }

        // 3. Parfum Wanita Floral unpriced
        vm.openCreateCatalogForm()
        vm.updateCatalogForm {
            it.copy(
                productType = ProductType.FRAGRANCE,
                inventoryCategory = InventoryCategory.SEED,
                productName = "Peony Noir",
                brand = "Maison V",
                gender = "Wanita",
                fragranceFamily = "Floral",
                topNotes = "Pink Pepper",
                middleNotes = "Peony",
                baseNotes = "Cashmeran",
                overallNotes = "Powdery Floral",
                seasonRecommendation = "Semua Musim",
                timeOfDayRecommendation = "Sore",
                aliasesText = "Peoni Gelap",
                initialSellPriceRaw = ""
            )
        }
        vm.submitCatalogForm()
        drainMain(vm) { !it.showCatalogForm && it.catalogItems.size == 3 }

        // 4. Botol 30ml (different ProductType)
        vm.openCreateCatalogForm()
        vm.updateCatalogForm {
            it.copy(
                productType = ProductType.BOTTLE,
                inventoryCategory = InventoryCategory.BOTTLE,
                productName = "Botol Kaca 30ml",
                brand = "Atelier Packaging",
                initialSellPriceRaw = "15000"
            )
        }
        vm.submitCatalogForm()
        drainMain(vm) { !it.showCatalogForm && it.catalogItems.size == 4 }

        // 5. Inactive Wanita Floral item
        vm.openCreateCatalogForm()
        vm.updateCatalogForm {
            it.copy(
                productType = ProductType.FRAGRANCE,
                inventoryCategory = InventoryCategory.SEED,
                productName = "Zinnia Vintage",
                brand = "Atelier Lux",
                gender = "Wanita",
                fragranceFamily = "Floral",
                initialSellPriceRaw = "9000"
            )
        }
        vm.submitCatalogForm()
        drainMain(vm) { !it.showCatalogForm && it.catalogItems.size == 5 }
        val zinniaId = vm.uiState.value.catalogItems.first { it.productName == "Zinnia Vintage" }.productId
        vm.toggleProductActive(zinniaId, targetActive = false)
        drainMain(vm) { it.catalogItems.none { item -> item.productName == "Zinnia Vintage" } }

        // Unselected central catalog record and other-tenant product must never appear in store catalog
        database.tenantCentralCatalogSelectionDao().upsert(
            TenantCentralCatalogSelectionEntity(
                tenantId = tenantA.value,
                centralCatalogItemUuid = "central-unselected-uuid",
                isSelected = 0,
                selectedAt = now,
                updatedAt = now
            )
        )
        val vmB = T05ViewModel(deps, ownerSessionB, "Toko B", Dispatchers.Unconfined)
        drainMain(vmB)
        vmB.openCreateCatalogForm()
        vmB.updateCatalogForm {
            it.copy(
                productType = ProductType.FRAGRANCE,
                inventoryCategory = InventoryCategory.SEED,
                productName = "Atelier Lux CrossTenant",
                brand = "Atelier Lux",
                initialSellPriceRaw = "8000"
            )
        }
        vmB.submitCatalogForm()
        drainMain(vmB) { !it.showCatalogForm && it.catalogItems.size == 1 }

        // Full-text search across notes, brand, season, time of day, and aliases
        vm.updateSearchQuery("Tuberose")
        drainMain(vm) { it.catalogItems.size == 1 && it.catalogItems.first().productName == "Amber Bloom" }
        assertEquals("Amber Bloom", vm.uiState.value.catalogItems.first().productName)

        vm.updateSearchQuery("Signature Pink")
        drainMain(vm) { it.catalogItems.size == 1 && it.catalogItems.first().productName == "Amber Bloom" }
        assertEquals("Amber Bloom", vm.uiState.value.catalogItems.first().productName)

        vm.updateSearchQuery("White Musk")
        drainMain(vm) { it.catalogItems.size == 1 && it.catalogItems.first().productName == "Jasmine Dew" }
        assertEquals("Jasmine Dew", vm.uiState.value.catalogItems.first().productName)

        // Search by brand matches active Tenant A items only (excludes Tenant B & unselected central entries)
        vm.updateSearchQuery("Atelier")
        drainMain(vm) { it.catalogItems.size == 3 }
        assertTrue(vm.uiState.value.catalogItems.none { it.productName == "Atelier Lux CrossTenant" })

        // Apply multi-criteria filter + sort WITHOUT losing searchQuery
        vm.applyCatalogFilters(
            productType = ProductType.FRAGRANCE,
            unpricedOnly = false,
            gender = "Wanita",
            family = "Floral",
            includeInactive = true,
            sortOption = CatalogSortOption.PRICE_DESC
        )
        drainMain(vm) {
            it.sortOption == CatalogSortOption.PRICE_DESC &&
                it.catalogItems.map { item -> item.productName } == listOf("Zinnia Vintage", "Amber Bloom", "Jasmine Dew")
        }
        assertEquals("Atelier", vm.uiState.value.searchQuery)
        assertEquals(5, vm.uiState.value.activeCatalogFilterCount)

        // Name Z-A & Name A-Z with empty search query verifies unpriced + priced sorting cleanly
        vm.updateSearchQuery("")
        drainMain(vm) { it.catalogItems.size == 4 }
        vm.applyCatalogFilters(
            productType = ProductType.FRAGRANCE,
            unpricedOnly = false,
            gender = "Wanita",
            family = "Floral",
            includeInactive = false,
            sortOption = CatalogSortOption.PRICE_ASC
        )
        drainMain(vm) {
            it.catalogItems.map { item -> item.productName } == listOf("Jasmine Dew", "Amber Bloom", "Peony Noir")
        }

        vm.setSortOption(CatalogSortOption.NAME_DESC)
        drainMain(vm) {
            it.catalogItems.map { item -> item.productName } == listOf("Peony Noir", "Jasmine Dew", "Amber Bloom")
        }

        vm.setSortOption(CatalogSortOption.NAME_ASC)
        drainMain(vm) {
            it.catalogItems.map { item -> item.productName } == listOf("Amber Bloom", "Jasmine Dew", "Peony Noir")
        }

        // Unpriced filter works accurately inside multi-filter state
        vm.applyCatalogFilters(
            productType = ProductType.FRAGRANCE,
            unpricedOnly = true,
            gender = "Wanita",
            family = "Floral",
            includeInactive = false,
            sortOption = CatalogSortOption.DEFAULT
        )
        drainMain(vm) { it.catalogItems.size == 1 }
        assertEquals("Peony Noir", vm.uiState.value.catalogItems.first().productName)

        // Reset restores all active items without wiping an active searchQuery
        vm.updateSearchQuery("Lux")
        drainMain(vm) { it.catalogItems.isEmpty() }
        vm.resetAllCatalogFilters()
        drainMain(vm) { it.catalogItems.size == 2 }
        assertEquals("Lux", vm.uiState.value.searchQuery)
        assertFalse(vm.uiState.value.hasActiveCatalogFilter)
        assertEquals(CatalogSortOption.DEFAULT, vm.uiState.value.sortOption)
    }

    @Test
    fun cashierRole_cannotEnableIncludeInactiveAndSeesOnlyActiveStoreCatalog() {
        val deps = buildDeps()
        val ownerVm = T05ViewModel(deps, session(tenantA, ownerA, UserRole.OWNER), "Toko A", Dispatchers.Unconfined)
        drainMain(ownerVm)

        ownerVm.openCreateCatalogForm()
        ownerVm.updateCatalogForm {
            it.copy(
                productType = ProductType.FRAGRANCE,
                inventoryCategory = InventoryCategory.SEED,
                productName = "Active Scent",
                initialSellPriceRaw = "4000"
            )
        }
        ownerVm.submitCatalogForm()
        drainMain(ownerVm) { !it.showCatalogForm && it.catalogItems.size == 1 }

        ownerVm.openCreateCatalogForm()
        ownerVm.updateCatalogForm {
            it.copy(
                productType = ProductType.FRAGRANCE,
                inventoryCategory = InventoryCategory.SEED,
                productName = "Hidden Inactive Scent",
                initialSellPriceRaw = "5000"
            )
        }
        ownerVm.submitCatalogForm()
        drainMain(ownerVm) { !it.showCatalogForm && it.catalogItems.size == 2 }

        val inactiveId = ownerVm.uiState.value.catalogItems.first { it.productName == "Hidden Inactive Scent" }.productId
        ownerVm.toggleProductActive(inactiveId, targetActive = false)
        drainMain(ownerVm) { it.catalogItems.size == 1 }

        val cashierVm = T05ViewModel(deps, session(tenantA, cashierA, UserRole.CASHIER), "Toko A", Dispatchers.Unconfined)
        drainMain(cashierVm)

        assertEquals(1, cashierVm.uiState.value.catalogItems.size)
        assertEquals(1, cashierVm.uiState.value.queryMatchedCatalogItems.size)

        cashierVm.toggleIncludeInactive(true)
        drainMain(cashierVm)
        assertFalse(cashierVm.uiState.value.effectiveIncludeInactive)
        assertEquals(1, cashierVm.uiState.value.catalogItems.size)

        cashierVm.applyCatalogFilters(
            productType = null,
            unpricedOnly = false,
            gender = null,
            family = null,
            includeInactive = true,
            sortOption = CatalogSortOption.NAME_ASC
        )
        drainMain(cashierVm) { it.sortOption == CatalogSortOption.NAME_ASC }
        assertFalse(cashierVm.uiState.value.effectiveIncludeInactive)
        assertTrue(cashierVm.uiState.value.catalogItems.none { !it.isActive })
    }

    @Test
    fun dashboardSummary_populatesSevenDayChartAndRealBaselineTrendAndStockCounts() = runBlocking {
        val deps = buildDeps()
        val ownerSessionA = session(tenantA, ownerA, UserRole.OWNER)
        val vm = T05ViewModel(deps, ownerSessionA, "Toko A", Dispatchers.Unconfined)
        drainMain(vm)

        // Create 2 catalog/inventory items (initially 0 batches => both out of stock)
        vm.openCreateCatalogForm()
        vm.updateCatalogForm {
            it.copy(
                productType = ProductType.FRAGRANCE,
                inventoryCategory = InventoryCategory.SEED,
                productName = "Bibit Oud",
                initialSellPriceRaw = "5000"
            )
        }
        vm.submitCatalogForm()
        drainMain(vm) { !it.showCatalogForm && it.catalogItems.size == 1 }
        val oudId = vm.uiState.value.catalogItems.first().productId.value

        val twoDaysAgo = nowZoned.minusDays(2).withHour(11).toInstant().toEpochMilli()
        val eightDaysAgo = nowZoned.minusDays(8).withHour(11).toInstant().toEpochMilli()

        // Without prior-7-day baseline: trend must be null (no fake percentage)
        insertSettledSale(tenantA, cashierA, "tx-today", "INV-D0", oudId, "Bibit Oud", 20, 5000L, now)
        insertSettledSale(tenantA, cashierA, "tx-d2", "INV-D2", oudId, "Bibit Oud", 10, 5000L, twoDaysAgo)

        val noBaselineResult = deps.getDashboardSalesSummaryUseCase!!.execute(ownerSessionA) as DomainResult.Success
        val noBaseline = noBaselineResult.data
        assertEquals(7, noBaseline.dailySalesLast7Days.size)
        assertTrue(noBaseline.dailySalesLast7Days.last().isToday)
        assertEquals(100_000L, noBaseline.dailySalesLast7Days.last().totalSalesIdr)
        assertEquals(50_000L, noBaseline.dailySalesLast7Days[4].totalSalesIdr)
        assertNull(noBaseline.sevenDayTrendPercent)
        assertNotNull(noBaseline.stockStatusCounts)
        assertEquals(1, noBaseline.stockStatusCounts!!.activeItemCount)
        assertEquals(1, noBaseline.stockStatusCounts!!.outOfStockItemCount)

        // With prior-7-day baseline of 100_000 vs current 7 days 150_000 => +50%
        insertSettledSale(tenantA, cashierA, "tx-prev", "INV-P8", oudId, "Bibit Oud", 20, 5000L, eightDaysAgo)
        val withBaselineResult = deps.getDashboardSalesSummaryUseCase.execute(ownerSessionA) as DomainResult.Success
        assertEquals(50, withBaselineResult.data.sevenDayTrendPercent)
    }
}
