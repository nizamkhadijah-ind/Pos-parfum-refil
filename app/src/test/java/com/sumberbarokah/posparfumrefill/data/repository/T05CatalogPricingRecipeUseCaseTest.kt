package com.sumberbarokah.posparfumrefill.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CartEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CartLineEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CheckoutAttemptEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryBatchEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PurchaseEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PurchaseLineEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.SaleLineComponentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.SaleLineEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.SaleTransactionEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantEntity
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogSearchFilter
import com.sumberbarokah.posparfumrefill.domain.catalog.CreateLocalCatalogItemInput
import com.sumberbarokah.posparfumrefill.domain.catalog.CreateLocalCatalogItemUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.DeleteCatalogItemUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.GetCatalogItemDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryCategory
import com.sumberbarokah.posparfumrefill.domain.catalog.LocalFragranceProfileInput
import com.sumberbarokah.posparfumrefill.domain.catalog.ManageProductAliasesUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.ProductType
import com.sumberbarokah.posparfumrefill.domain.catalog.SearchCatalogUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.SetCatalogItemActiveUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.UpdateLocalCatalogItemInput
import com.sumberbarokah.posparfumrefill.domain.catalog.UpdateLocalCatalogItemUseCase
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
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
import com.sumberbarokah.posparfumrefill.domain.recipe.CreateRecipeInput
import com.sumberbarokah.posparfumrefill.domain.recipe.CreateRecipeUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.GetRecipesUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.RecipeComponentInput
import com.sumberbarokah.posparfumrefill.domain.recipe.RecipeSeedSlot
import com.sumberbarokah.posparfumrefill.domain.recipe.SetRecipeActiveUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.UpdateRecipeInput
import com.sumberbarokah.posparfumrefill.domain.recipe.UpdateRecipeUseCase
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.domain.usage.GetCashierUsageLimitsUseCase
import com.sumberbarokah.posparfumrefill.domain.usage.SetCashierUsageLimitInput
import com.sumberbarokah.posparfumrefill.domain.usage.SetCashierUsageLimitUseCase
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
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class T05CatalogPricingRecipeUseCaseTest {

    private lateinit var database: PosParfumDatabase
    private lateinit var catalogPricingRepo: RoomCatalogPricingRepository
    private lateinit var recipeUsageRepo: RoomRecipeUsageRepository

    private var now = 1_765_000_000_000L
    private val clock = ClockProvider { now }

    private val tenantA = TenantId("tenant-a")
    private val tenantB = TenantId("tenant-b")
    private val ownerA = UserId("owner-a")
    private val cashierA = UserId("cashier-a")
    private val ownerB = UserId("owner-b")

    private lateinit var createCatalog: CreateLocalCatalogItemUseCase
    private lateinit var updateCatalog: UpdateLocalCatalogItemUseCase
    private lateinit var setCatalogActive: SetCatalogItemActiveUseCase
    private lateinit var deleteCatalog: DeleteCatalogItemUseCase
    private lateinit var manageAliases: ManageProductAliasesUseCase
    private lateinit var searchCatalog: SearchCatalogUseCase
    private lateinit var getCatalogDetail: GetCatalogItemDetailUseCase
    private lateinit var setSellPrice: SetItemSellPriceUseCase
    private lateinit var getSellPrice: GetSellingPriceUseCase
    private lateinit var createRecipe: CreateRecipeUseCase
    private lateinit var updateRecipe: UpdateRecipeUseCase
    private lateinit var setRecipeActive: SetRecipeActiveUseCase
    private lateinit var getRecipes: GetRecipesUseCase
    private lateinit var previewRefill: CalculateRefillCompositionPreviewUseCase
    private lateinit var setUsageLimit: SetCashierUsageLimitUseCase
    private lateinit var getUsageLimits: GetCashierUsageLimitsUseCase

    @Before
    fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PosParfumDatabase::class.java)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .allowMainThreadQueries()
            .build()

        catalogPricingRepo = RoomCatalogPricingRepository(database)
        recipeUsageRepo = RoomRecipeUsageRepository(database)

        createCatalog = CreateLocalCatalogItemUseCase(catalogPricingRepo, clock)
        updateCatalog = UpdateLocalCatalogItemUseCase(catalogPricingRepo, clock)
        setCatalogActive = SetCatalogItemActiveUseCase(catalogPricingRepo, clock)
        deleteCatalog = DeleteCatalogItemUseCase(catalogPricingRepo, clock)
        manageAliases = ManageProductAliasesUseCase(catalogPricingRepo, clock)
        searchCatalog = SearchCatalogUseCase(catalogPricingRepo)
        getCatalogDetail = GetCatalogItemDetailUseCase(catalogPricingRepo)
        setSellPrice = SetItemSellPriceUseCase(catalogPricingRepo, catalogPricingRepo, clock)
        getSellPrice = GetSellingPriceUseCase(catalogPricingRepo)
        createRecipe = CreateRecipeUseCase(catalogPricingRepo, recipeUsageRepo, clock)
        updateRecipe = UpdateRecipeUseCase(catalogPricingRepo, recipeUsageRepo, clock)
        setRecipeActive = SetRecipeActiveUseCase(recipeUsageRepo, clock)
        getRecipes = GetRecipesUseCase(recipeUsageRepo)
        previewRefill = CalculateRefillCompositionPreviewUseCase(
            catalogRepository = catalogPricingRepo,
            pricingRepository = catalogPricingRepo,
            recipeRepository = recipeUsageRepo,
            usageLimitRepository = recipeUsageRepo
        )
        setUsageLimit = SetCashierUsageLimitUseCase(catalogPricingRepo, recipeUsageRepo, clock)
        getUsageLimits = GetCashierUsageLimitsUseCase(recipeUsageRepo)

        val coreDao = database.tenantCoreDao()
        coreDao.insertTenant(
            TenantEntity(tenantA.value, "TK-A", "Toko Aroma A", "Pemilik A", "08111", TenantStatus.ACTIVE, now, now, now)
        )
        coreDao.insertTenant(
            TenantEntity(tenantB.value, "TK-B", "Toko Aroma B", "Pemilik B", "08222", TenantStatus.ACTIVE, now, now, now)
        )
        coreDao.insertUser(
            AppUserEntity(ownerA.value, tenantA.value, "Owner A", UserRole.OWNER, 1, now, now)
        )
        coreDao.insertUser(
            AppUserEntity(cashierA.value, tenantA.value, "Kasir A", UserRole.CASHIER, 1, now, now)
        )
        coreDao.insertUser(
            AppUserEntity(ownerB.value, tenantB.value, "Owner B", UserRole.OWNER, 1, now, now)
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun session(
        tenantId: TenantId = tenantA,
        userId: UserId = ownerA,
        role: UserRole = UserRole.OWNER,
        status: SubscriptionStatus = SubscriptionStatus.ACTIVE,
        extraCashierDeniedOverride: Boolean = false
    ): SessionContext {
        val perms = if (role == UserRole.OWNER) {
            PermissionCatalog.defaultPermissionsFor(UserRole.OWNER)
        } else if (extraCashierDeniedOverride) {
            // Even if someone tries to inject OWNER_ONLY permissions into cashier's effectivePermissions,
            // SessionContext must deny OWNER_ONLY permissions!
            PermissionCatalog.ALL_REGISTERED_PERMISSIONS
        } else {
            PermissionCatalog.defaultPermissionsFor(UserRole.CASHIER)
        }
        return SessionContext(
            tenantId = tenantId,
            userId = userId,
            role = role,
            deviceId = DeviceId("dev-1"),
            licenseState = LicenseEntitlementSnapshot(
                planCode = PlanCode.BIASA,
                subscriptionStatus = status,
                activeEntitlements = setOf("POS_TRANSACTION", "LOCAL_CATALOG"),
                verifiedAtEpochMillis = now
            ),
            effectivePermissions = perms,
            isAuthenticated = true
        )
    }

    @Test
    fun tc023_tc025_createUpdateDeactivateAliasAndDeduplicatedSearch() = runBlocking {
        val owner = session()

        val createdRes = createCatalog.execute(
            owner,
            CreateLocalCatalogItemInput(
                productType = ProductType.FRAGRANCE,
                productName = "Baccarat Rouge 540",
                brand = "MFK Inspired",
                fragranceProfile = LocalFragranceProfileInput(
                    localDisplayName = "Baccarat Merah",
                    fragranceFamily = "Amber Floral",
                    topNotes = "Saffron, Jasmine",
                    middleNotes = "Amberwood",
                    baseNotes = "Fir Resin, Cedar"
                ),
                aliases = listOf("BR540", "Bakarat", "br540"),
                initialSellPriceIdr = 4_000L
            )
        )
        assertTrue(createdRes is DomainResult.Success)
        val created = (createdRes as DomainResult.Success).data
        assertEquals(ProductType.FRAGRANCE, created.product.productType)
        assertEquals("Saffron, Jasmine, Amberwood, Fir Resin, Cedar", created.fragranceProfile?.overallNotes)
        assertEquals(2, created.aliases.size) // BR540, Bakarat deduplicated case-insensitively
        assertEquals(4_000L, created.activePricing?.sellPrice?.amount)

        // Update & add additional alias pointing to SAME productId
        now += 1_000L
        val updated = updateCatalog.execute(
            owner,
            UpdateLocalCatalogItemInput(
                productId = created.product.id,
                productName = "Baccarat Rouge Extrait",
                brand = "MFK Inspired",
                fragranceProfile = LocalFragranceProfileInput(
                    localDisplayName = "Baccarat Merah Premium",
                    fragranceFamily = "Amber Floral",
                    topNotes = "Bitter Almond, Saffron",
                    middleNotes = "Egyptian Jasmine, Cedar",
                    baseNotes = "Musk, Woody Notes"
                )
            )
        )
        assertTrue(updated is DomainResult.Success)

        val aliasUpdate = manageAliases.execute(
            owner,
            created.product.id,
            listOf("BR540", "Bakarat", "Merah Wangi")
        )
        assertTrue(aliasUpdate is DomainResult.Success)
        assertEquals(3, (aliasUpdate as DomainResult.Success).data.size)

        // Search by alias, brand, top note, or family returns 1 deduplicated item (never 3 duplicates)
        listOf("Bakarat", "Bitter Almond", "Amber Floral", "MFK").forEach { q ->
            val found = searchCatalog.execute(owner, CatalogSearchFilter(query = q))
            assertTrue(found is DomainResult.Success)
            val rows = (found as DomainResult.Success).data
            assertEquals("Query '$q' should match exactly 1 deduplicated product", 1, rows.size)
            assertEquals(created.product.id, rows.first().productId)
        }

        // Unused item can be deleted
        val unusedBottle = createCatalog.execute(
            owner,
            CreateLocalCatalogItemInput(
                productType = ProductType.BOTTLE,
                productName = "Botol Sementara 15ml",
                initialSellPriceIdr = 5_000L
            )
        ) as DomainResult.Success
        val deleteUnused = deleteCatalog.execute(owner, unusedBottle.data.product.id)
        assertTrue(deleteUnused is DomainResult.Success)

        // Used in sale_line CANNOT be deleted, only deactivated
        insertHistoricalSaleLine(
            productId = created.product.id.value,
            inventoryItemId = created.linkedInventoryItem!!.id.value,
            recipeId = null
        )
        val deleteUsed = deleteCatalog.execute(owner, created.product.id)
        assertTrue(deleteUsed is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (deleteUsed as DomainResult.Failure).code)

        val deactivated = setCatalogActive.execute(owner, created.product.id, isActive = false)
        assertTrue(deactivated is DomainResult.Success)
        assertFalse((deactivated as DomainResult.Success).data.product.isActive)

        val activeSearch = searchCatalog.execute(owner, CatalogSearchFilter(includeInactive = false))
        assertEquals(0, (activeSearch as DomainResult.Success).data.size)
    }

    @Test
    fun tc024_cashierRbacBlocksAllOwnerMutationsAndHidesInactiveAndHistory() = runBlocking {
        val owner = session()
        val cashier = session(userId = cashierA, role = UserRole.CASHIER, extraCashierDeniedOverride = true)

        val seedRes = createCatalog.execute(
            owner,
            CreateLocalCatalogItemInput(
                productType = ProductType.SEED,
                productName = "Vanilla Madagascar",
                initialSellPriceIdr = 3_500L
            )
        ) as DomainResult.Success
        now += 1_000L
        setSellPrice.execute(
            owner,
            SetItemSellPriceInput(
                productId = seedRes.data.product.id,
                priceType = PriceType.SEED_SELL_PER_ML,
                sellPriceIdr = 4_000L
            )
        )
        val inactiveRes = createCatalog.execute(
            owner,
            CreateLocalCatalogItemInput(
                productType = ProductType.BOTTLE,
                productName = "Botol Nonaktif"
            )
        ) as DomainResult.Success
        setCatalogActive.execute(owner, inactiveRes.data.product.id, false)

        // Cashier mutations must ALL fail with PERMISSION_DENIED
        val createAttempt = createCatalog.execute(
            cashier,
            CreateLocalCatalogItemInput(ProductType.SEED, "Illegal Cashier Seed")
        )
        assertEquals(ErrorCode.PERMISSION_DENIED, (createAttempt as DomainResult.Failure).code)

        val priceAttempt = setSellPrice.execute(
            cashier,
            SetItemSellPriceInput(
                productId = seedRes.data.product.id,
                priceType = PriceType.SEED_SELL_PER_ML,
                sellPriceIdr = 1_000L
            )
        )
        assertEquals(ErrorCode.PERMISSION_DENIED, (priceAttempt as DomainResult.Failure).code)

        val limitAttempt = setUsageLimit.execute(
            cashier,
            SetCashierUsageLimitInput(seedRes.data.linkedInventoryItem!!.id, 30)
        )
        assertEquals(ErrorCode.PERMISSION_DENIED, (limitAttempt as DomainResult.Failure).code)

        // Cashier search ignores includeInactive=true
        val cashierList = searchCatalog.execute(cashier, CatalogSearchFilter(includeInactive = true))
        assertTrue(cashierList is DomainResult.Success)
        val items = (cashierList as DomainResult.Success).data
        assertEquals(1, items.size)
        assertEquals("Vanilla Madagascar", items.first().productName)

        // Cashier cannot view inactive detail and does not get pricingHistory
        val inactiveDetail = getCatalogDetail.execute(cashier, inactiveRes.data.product.id)
        assertEquals(ErrorCode.ITEM_INACTIVE, (inactiveDetail as DomainResult.Failure).code)

        val activeDetail = getCatalogDetail.execute(cashier, seedRes.data.product.id) as DomainResult.Success
        assertEquals(4_000L, activeDetail.data.activePricing?.sellPrice?.amount)
        assertTrue(activeDetail.data.pricingHistory.isEmpty())

        // Recovery mode blocks catalog reads as well
        val recoveryCashier = session(
            userId = cashierA,
            role = UserRole.CASHIER,
            status = SubscriptionStatus.RECOVERY_MODE
        )
        val recoveryRead = searchCatalog.execute(recoveryCashier)
        assertEquals(ErrorCode.LICENSE_EXPIRED, (recoveryRead as DomainResult.Failure).code)
    }

    @Test
    fun tc026_tc027_seedPricingSeparateFromBatchCost_freeAndPaidMaterials() = runBlocking {
        val owner = session()

        val seed = (createCatalog.execute(
            owner,
            CreateLocalCatalogItemInput(
                productType = ProductType.SEED,
                productName = "Oud Wood",
                initialSellPriceIdr = 5_000L
            )
        ) as DomainResult.Success).data
        val alc = (createCatalog.execute(
            owner,
            CreateLocalCatalogItemInput(
                productType = ProductType.MATERIAL,
                productName = "Alkohol Absolut",
                inventoryCategory = InventoryCategory.ALCOHOL,
                initialSellPriceIdr = 0L // free material
            )
        ) as DomainResult.Success).data
        val dpg = (createCatalog.execute(
            owner,
            CreateLocalCatalogItemInput(
                productType = ProductType.MATERIAL,
                productName = "DPG Solviol",
                inventoryCategory = InventoryCategory.DPG,
                initialSellPriceIdr = 500L // billed per ml
            )
        ) as DomainResult.Success).data

        // Record a purchase batch with purchase cost = 2000/ml; sell price MUST stay 5000/ml, not 2000!
        insertPurchaseBatch(
            inventoryItemId = seed.linkedInventoryItem!!.id.value,
            unitCostScaled = 2_000_000L // 2000 Rp * 1000
        )
        val activeSeedPrice = (getSellPrice.forProduct(owner, seed.product.id) as DomainResult.Success).data!!
        assertEquals(PriceType.SEED_SELL_PER_ML, activeSeedPrice.priceType)
        assertEquals(5_000L, activeSeedPrice.sellPrice.amount)

        // Updating sell price closes old row without deleting history
        now += 5_000L
        val updatedPrice = setSellPrice.execute(
            owner,
            SetItemSellPriceInput(
                productId = seed.product.id,
                priceType = PriceType.SEED_SELL_PER_ML,
                sellPriceIdr = 6_000L
            )
        ) as DomainResult.Success
        assertEquals(6_000L, updatedPrice.data.sellPrice.amount)

        val detail = (getCatalogDetail.execute(owner, seed.product.id) as DomainResult.Success).data
        assertEquals(6_000L, detail.activePricing?.sellPrice?.amount)
        assertEquals(2, detail.pricingHistory.size)
        val oldRow = detail.pricingHistory.first { !it.isActive }
        assertEquals(5_000L, oldRow.sellPrice.amount)
        assertEquals(now, oldRow.effectiveUntilEpochMillis)

        // Free & paid material sell prices
        val alcPrice = (getSellPrice.forInventoryItem(owner, alc.linkedInventoryItem!!.id) as DomainResult.Success).data!!
        assertTrue(alcPrice.isFreeForCustomer)
        assertEquals(0L, alcPrice.sellPrice.amount)
        val dpgPrice = (getSellPrice.forInventoryItem(owner, dpg.linkedInventoryItem!!.id) as DomainResult.Success).data!!
        assertFalse(dpgPrice.isFreeForCustomer)
        assertEquals(500L, dpgPrice.sellPrice.amount)
    }

    @Test
    fun tc028_tc029_tc032_tc108_recipeVersioning_pureSeedPreview_andCashierUsageLimit() = runBlocking {
        val owner = session()
        val cashier = session(userId = cashierA, role = UserRole.CASHIER)

        val seed = (createCatalog.execute(
            owner,
            CreateLocalCatalogItemInput(
                productType = ProductType.FRAGRANCE,
                productName = "Aventus",
                initialSellPriceIdr = 4_000L
            )
        ) as DomainResult.Success).data
        val alc = (createCatalog.execute(
            owner,
            CreateLocalCatalogItemInput(
                productType = ProductType.MATERIAL,
                productName = "Alkohol 96%",
                inventoryCategory = InventoryCategory.ALCOHOL,
                initialSellPriceIdr = 0L
            )
        ) as DomainResult.Success).data
        val dpg = (createCatalog.execute(
            owner,
            CreateLocalCatalogItemInput(
                productType = ProductType.MATERIAL,
                productName = "DPG",
                inventoryCategory = InventoryCategory.DPG,
                initialSellPriceIdr = 500L
            )
        ) as DomainResult.Success).data

        // Create v1 recipe (50/40/10)
        val v1 = (createRecipe.execute(
            owner,
            CreateRecipeInput(
                recipeName = "Standar 1:1",
                components = listOf(
                    RecipeComponentInput(seed.linkedInventoryItem!!.id, 50, 1),
                    RecipeComponentInput(alc.linkedInventoryItem!!.id, 40, 2),
                    RecipeComponentInput(dpg.linkedInventoryItem!!.id, 10, 3)
                )
            )
        ) as DomainResult.Success).data
        assertEquals(1, v1.versionNumber)
        assertTrue(v1.isActive)

        // Attach historical sale_line_component to v1
        insertHistoricalSaleLine(
            productId = seed.product.id.value,
            inventoryItemId = seed.linkedInventoryItem!!.id.value,
            recipeId = v1.id.value
        )

        // Set cashier limit 12 ml on seed -> preview at 30 ml (50% = 15 ml) exceeds limit!
        val limitSaved = setUsageLimit.execute(
            owner,
            SetCashierUsageLimitInput(
                inventoryItemId = seed.linkedInventoryItem.id,
                maxMlPerSaleLine = 12,
                isActive = true
            )
        )
        assertTrue(limitSaved is DomainResult.Success)

        // Verify limit <= 0 rejected
        val invalidLimit = setUsageLimit.execute(
            owner,
            SetCashierUsageLimitInput(seed.linkedInventoryItem.id, 0, true)
        )
        assertTrue(invalidLimit is DomainResult.Failure)

        // Preview with recipe at 15 ml (50%=7.5->8ml, 40%=6ml, 10%=1.5->2ml -> remainder ties 50 & 50! 7+6+1=14, rem1 goes to lowest order (seed=1) -> 8,6,1)
        val preview = (previewRefill.execute(
            session = cashier,
            productId = seed.product.id,
            recipeId = v1.id,
            containerCapacityMl = 30,
            actualFillMl = 15,
            isPureSeedMode = false
        ) as DomainResult.Success).data
        assertEquals(15, preview.totalAllocatedMl)
        assertEquals(listOf(8, 6, 1), preview.components.map { it.allocated.quantityMl.value })
        // Billed = 8 * 4000 + 6 * 0 + 1 * 500 = 32_500
        assertEquals(32_500L, preview.totalBilledAmount.amount)

        // Now preview 30 ml -> seed gets 15 ml (> limit 12 ml) -> exceeds flag is true, no approval rows inserted
        val preview30 = (previewRefill.execute(
            session = cashier,
            productId = seed.product.id,
            recipeId = v1.id,
            containerCapacityMl = 30,
            actualFillMl = 30,
            isPureSeedMode = false
        ) as DomainResult.Success).data
        assertTrue(preview30.components.first().exceedsCashierUsageLimit)

        // Edit recipe creates v2; v1 stays untouched for historical snapshot
        now += 2_000L
        val v2 = (updateRecipe.execute(
            owner,
            UpdateRecipeInput(
                recipeId = v1.id,
                recipeName = "Standar 1:1",
                components = listOf(
                    RecipeComponentInput(seed.linkedInventoryItem.id, 60, 1),
                    RecipeComponentInput(alc.linkedInventoryItem.id, 40, 2)
                )
            )
        ) as DomainResult.Success).data
        assertEquals(2, v2.versionNumber)
        assertTrue(v2.isActive)

        val reloadedV1 = recipeUsageRepo.getRecipeById(tenantA, v1.id)!!
        assertFalse(reloadedV1.isActive)
        assertEquals(3, reloadedV1.components.size)
        assertTrue(reloadedV1.isUsedInTransactions)

        // Deactivate v2 -> active list for cashier becomes empty; PURE_SEED still works!
        setRecipeActive.execute(owner, v2.id, false)
        val cashierActiveRecipes = (getRecipes.execute(cashier, includeInactive = false) as DomainResult.Success).data
        assertTrue(cashierActiveRecipes.isEmpty())

        val pureSeed = (previewRefill.execute(
            session = cashier,
            productId = seed.product.id,
            recipeId = null,
            containerCapacityMl = 30,
            actualFillMl = 25,
            isPureSeedMode = true
        ) as DomainResult.Success).data
        assertTrue(pureSeed.isPureSeedMode)
        assertEquals(25, pureSeed.totalAllocatedMl)
        assertEquals(100_000L, pureSeed.totalBilledAmount.amount)
        assertTrue(pureSeed.components.first().exceedsCashierUsageLimit)

        // Tenant B isolation check: cannot see Tenant A's catalog, recipes, or limits
        val ownerBSession = session(tenantId = tenantB, userId = ownerB)
        assertEquals(0, (searchCatalog.execute(ownerBSession) as DomainResult.Success).data.size)
        assertEquals(0, (getRecipes.execute(ownerBSession, true) as DomainResult.Success).data.size)
        assertEquals(0, (getUsageLimits.execute(ownerBSession, true) as DomainResult.Success).data.size)
        assertNull((getSellPrice.forProduct(ownerBSession, seed.product.id) as DomainResult.Success).data)
    }

    @Test
    fun genericSeedRecipe_rejectsMethanolOtherAndMultipleSeeds_resolvesPerFragrance_andNeverReservesStock() = runBlocking {
        val owner = session()
        val cashier = session(userId = cashierA, role = UserRole.CASHIER)

        val fragranceOne = (createCatalog.execute(
            owner,
            CreateLocalCatalogItemInput(
                productType = ProductType.FRAGRANCE,
                productName = "Baccarat Oud",
                initialSellPriceIdr = 5_000L
            )
        ) as DomainResult.Success).data
        val fragranceTwo = (createCatalog.execute(
            owner,
            CreateLocalCatalogItemInput(
                productType = ProductType.FRAGRANCE,
                productName = "Vanilla Sky",
                initialSellPriceIdr = 3_000L
            )
        ) as DomainResult.Success).data
        val alc = (createCatalog.execute(
            owner,
            CreateLocalCatalogItemInput(
                productType = ProductType.MATERIAL,
                productName = "Alkohol Absolut",
                inventoryCategory = InventoryCategory.ALCOHOL,
                initialSellPriceIdr = 0L
            )
        ) as DomainResult.Success).data
        val fixative = (createCatalog.execute(
            owner,
            CreateLocalCatalogItemInput(
                productType = ProductType.MATERIAL,
                productName = "Fixative A",
                inventoryCategory = InventoryCategory.FIXATIVE,
                initialSellPriceIdr = 1_000L
            )
        ) as DomainResult.Success).data
        val methanol = (createCatalog.execute(
            owner,
            CreateLocalCatalogItemInput(
                productType = ProductType.MATERIAL,
                productName = "Metanol",
                inventoryCategory = InventoryCategory.METANOL,
                initialSellPriceIdr = 0L
            )
        ) as DomainResult.Success).data
        val other = (createCatalog.execute(
            owner,
            CreateLocalCatalogItemInput(
                productType = ProductType.MATERIAL,
                productName = "Plastik Klip",
                inventoryCategory = InventoryCategory.OTHER,
                initialSellPriceIdr = 0L
            )
        ) as DomainResult.Success).data

        val genericSeedId = RecipeSeedSlot.itemIdForTenant(tenantA)

        // Reject METANOL and OTHER
        val methanolReject = createRecipe.execute(
            owner,
            CreateRecipeInput(
                recipeName = "Resep Metanol",
                components = listOf(
                    RecipeComponentInput(genericSeedId, 50, 1),
                    RecipeComponentInput(methanol.linkedInventoryItem!!.id, 50, 2)
                )
            )
        )
        assertTrue(methanolReject is DomainResult.Failure)

        val otherReject = createRecipe.execute(
            owner,
            CreateRecipeInput(
                recipeName = "Resep Other",
                components = listOf(
                    RecipeComponentInput(genericSeedId, 50, 1),
                    RecipeComponentInput(other.linkedInventoryItem!!.id, 50, 2)
                )
            )
        )
        assertTrue(otherReject is DomainResult.Failure)

        // Reject duplicate SEED slots
        val multiSeedReject = createRecipe.execute(
            owner,
            CreateRecipeInput(
                recipeName = "Resep Dua Bibit",
                components = listOf(
                    RecipeComponentInput(genericSeedId, 50, 1),
                    RecipeComponentInput(fragranceOne.linkedInventoryItem!!.id, 50, 2)
                )
            )
        )
        assertTrue(multiSeedReject is DomainResult.Failure)

        // Valid store preset recipe: Bibit (Semua Aroma) 60% + Alkohol 30% + Fixative 10%
        val created = createRecipe.execute(
            owner,
            CreateRecipeInput(
                recipeName = "Preset Toko 60/30/10",
                components = listOf(
                    RecipeComponentInput(genericSeedId, 60, 1),
                    RecipeComponentInput(alc.linkedInventoryItem!!.id, 30, 2),
                    RecipeComponentInput(fixative.linkedInventoryItem!!.id, 10, 3)
                )
            )
        ) as DomainResult.Success
        val recipe = created.data
        assertEquals(RecipeSeedSlot.GENERIC_SEED_DISPLAY_NAME, recipe.components.first().inventoryItemName)

        // Generic seed slot MUST stay hidden from inventory list/read repositories
        val listedInventory = catalogPricingRepo.listInventoryItems(tenantA, includeInactive = true)
        assertFalse(listedInventory.any { RecipeSeedSlot.isGenericSeedId(it.id.value) })

        // No batches/ledger created or reserved just from saving recipe
        assertEquals(0, database.catalogStockCoreDao().getBatchesForItemFifo(tenantA.value, alc.linkedInventoryItem.id.value).size)

        // Same store preset dynamically resolves Bibit to Fragrance 1 and Fragrance 2
        val previewOne = (previewRefill.execute(cashier, fragranceOne.product.id, recipe.id, 30, 30, false) as DomainResult.Success).data
        assertEquals(fragranceOne.linkedInventoryItem.id, previewOne.components[0].allocated.inventoryItemId)
        assertEquals(18, previewOne.components[0].allocated.quantityMl.value)
        // 18 * 5000 + 9 * 0 + 3 * 1000 = 93_000
        assertEquals(93_000L, previewOne.totalBilledAmount.amount)

        val previewTwo = (previewRefill.execute(cashier, fragranceTwo.product.id, recipe.id, 30, 30, false) as DomainResult.Success).data
        assertEquals(fragranceTwo.linkedInventoryItem!!.id, previewTwo.components[0].allocated.inventoryItemId)
        assertEquals(18, previewTwo.components[0].allocated.quantityMl.value)
        // 18 * 3000 + 9 * 0 + 3 * 1000 = 57_000
        assertEquals(57_000L, previewTwo.totalBilledAmount.amount)
    }

    private suspend fun insertPurchaseBatch(inventoryItemId: String, unitCostScaled: Long) {
        val stockDao = database.catalogStockCoreDao()
        stockDao.insertPurchase(
            PurchaseEntity("pur-1", tenantA.value, "PO-001", null, null, now, 0L, null, ownerA.value, now, "POSTED")
        )
        stockDao.insertPurchaseLine(
            PurchaseLineEntity("purl-1", tenantA.value, "pur-1", inventoryItemId, 100, UnitType.ML.name, 200_000L, 0L, 200_000L, now)
        )
        stockDao.insertInventoryBatch(
            InventoryBatchEntity(
                id = "bat-1",
                tenantId = tenantA.value,
                inventoryItemId = inventoryItemId,
                purchaseLineId = "purl-1",
                receivedAt = now,
                expiryDate = null,
                initialQuantity = 100,
                remainingQuantity = 100,
                unitType = UnitType.ML.name,
                acquisitionCostTotal = 200_000L,
                unitCostScaled = unitCostScaled,
                remainingAcquisitionCostTotal = 200_000L,
                createdAt = now
            )
        )
    }

    private suspend fun insertHistoricalSaleLine(
        productId: String,
        inventoryItemId: String,
        recipeId: String?
    ) {
        val salesDao = database.salesCoreDao()
        val suffix = "$productId-${recipeId ?: "pure"}"
        salesDao.insertCart(CartEntity("cart-$suffix", tenantA.value, cashierA.value, "CHECKED_OUT", now, now))
        salesDao.insertCartLine(
            CartLineEntity(
                id = "cl-$suffix",
                tenantId = tenantA.value,
                cartId = "cart-$suffix",
                lineOrder = 1,
                itemType = "REFILL",
                productId = productId,
                inventoryItemId = inventoryItemId,
                quantity = 30,
                unitType = UnitType.ML.name,
                unitPriceSnapshot = 4_000L,
                subtotal = 60_000L,
                recipeId = recipeId,
                containerCapacityMl = 30,
                actualFillMl = 30,
                methanolWashEnabled = 0,
                customerLabel = null,
                createdAt = now
            )
        )
        salesDao.insertCheckoutAttempt(
            CheckoutAttemptEntity("chk-$suffix", tenantA.value, "cart-$suffix", "idem-$suffix", "hash-$suffix", "SUCCEEDED", "tx-$suffix", null, now, now)
        )
        salesDao.insertSaleTransaction(
            SaleTransactionEntity(
                id = "tx-$suffix",
                tenantId = tenantA.value,
                transactionNumber = "TRX-$suffix",
                cartId = "cart-$suffix",
                checkoutAttemptId = "chk-$suffix",
                customerId = null,
                customerMemberNumberSnapshot = null,
                customerNameSnapshot = null,
                customerContactSnapshot = null,
                cashierUserId = cashierA.value,
                cashierNameSnapshot = "Kasir A",
                storeNameSnapshot = "Toko Aroma A",
                storeAddressSnapshot = null,
                storePhoneSnapshot = null,
                status = "SETTLED",
                grossTotal = 60_000L,
                discountTotal = 0L,
                grandTotal = 60_000L,
                settledAt = now,
                createdAt = now
            )
        )
        salesDao.insertSaleLine(
            SaleLineEntity(
                id = "sl-$suffix",
                tenantId = tenantA.value,
                transactionId = "tx-$suffix",
                sourceCartLineId = "cl-$suffix",
                lineOrder = 1,
                itemType = "REFILL",
                productId = productId,
                itemNameSnapshot = "Parfum Refill",
                quantity = 30,
                unitType = UnitType.ML.name,
                unitPriceSnapshot = 4_000L,
                subtotal = 60_000L,
                discountAllocated = 0L,
                netTotal = 60_000L,
                createdAt = now
            )
        )
        if (recipeId != null) {
            salesDao.insertSaleLineComponent(
                SaleLineComponentEntity(
                    id = "slc-$suffix",
                    tenantId = tenantA.value,
                    saleLineId = "sl-$suffix",
                    recipeId = recipeId,
                    recipeVersion = 1,
                    inventoryItemId = inventoryItemId,
                    componentNameSnapshot = "Bibit",
                    percentageSnapshot = 50,
                    quantityMl = 15,
                    sellPricePerMlSnapshot = 4_000L,
                    billedAmount = 60_000L,
                    unitCostScaledSnapshot = 2_000_000L,
                    costAmount = 30_000L,
                    componentOrder = 1
                )
            )
        }
    }
}
