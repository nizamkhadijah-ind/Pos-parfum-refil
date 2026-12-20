package com.sumberbarokah.posparfumrefill.presentation.t05

import android.content.Context
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantEntity
import com.sumberbarokah.posparfumrefill.data.repository.RoomCatalogPricingRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomRecipeUsageRepository
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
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
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.pricing.GetMethanolWashServicePricingUseCase
import com.sumberbarokah.posparfumrefill.domain.pricing.GetSellingPriceUseCase
import com.sumberbarokah.posparfumrefill.domain.pricing.SetItemSellPriceUseCase
import com.sumberbarokah.posparfumrefill.domain.pricing.SetMethanolWashServicePricingUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.CalculateRefillCompositionPreviewUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.CreateRecipeUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.GetRecipesUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.SetRecipeActiveUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.UpdateRecipeUseCase
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class T05ViewModelTest {

    private lateinit var database: PosParfumDatabase
    private var now = 1_766_000_000_000L
    private val clock = ClockProvider { now }
    private val tenantId = TenantId("tenant-vm")
    private val ownerId = UserId("owner-vm")
    private val cashierId = UserId("cashier-vm")

    @Before
    fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PosParfumDatabase::class.java)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .allowMainThreadQueries()
            .build()

        val coreDao = database.tenantCoreDao()
        coreDao.insertTenant(
            TenantEntity(tenantId.value, "TK-VM", "Toko Parfum VM", "Pemilik", "081234", TenantStatus.ACTIVE, now, now, now)
        )
        coreDao.insertUser(AppUserEntity(ownerId.value, tenantId.value, "Owner", UserRole.OWNER, 1, now, now))
        coreDao.insertUser(AppUserEntity(cashierId.value, tenantId.value, "Cashier", UserRole.CASHIER, 1, now, now))
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun buildDeps(): T05Dependencies {
        val catalogRepo = RoomCatalogPricingRepository(database)
        val recipeRepo = RoomRecipeUsageRepository(database)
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
            setMethanolWashServicePricingUseCase = SetMethanolWashServicePricingUseCase(catalogRepo, clock),
            getMethanolWashServicePricingUseCase = GetMethanolWashServicePricingUseCase(catalogRepo),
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
            getCashierUsageLimitsUseCase = GetCashierUsageLimitsUseCase(recipeRepo)
        )
    }

    private fun session(role: UserRole): SessionContext = SessionContext(
        tenantId = tenantId,
        userId = if (role == UserRole.OWNER) ownerId else cashierId,
        role = role,
        deviceId = DeviceId("dev-vm"),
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

    @Test
    fun ownerCreatesCatalogRecipeLimit_thenCashierViewsPreviewAndRejectsFractionalVolume() {
        val deps = buildDeps()
        val ownerVm = T05ViewModel(deps, session(UserRole.OWNER), "Toko Parfum VM", Dispatchers.Unconfined)
        drainMain(ownerVm)

        // Create seed & alcohol
        ownerVm.openCreateCatalogForm()
        ownerVm.updateCatalogForm {
            it.copy(
                productType = ProductType.FRAGRANCE,
                inventoryCategory = InventoryCategory.SEED,
                productName = "Sauvage Elixir",
                brand = "Dior Inspired",
                topNotes = "Cinnamon, Cardamom",
                aliasesText = "Elixir, Sauvage Merah",
                initialSellPriceRaw = "4500"
            )
        }
        ownerVm.submitCatalogForm()
        drainMain(ownerVm) { !it.showCatalogForm && it.catalogItems.size == 1 }

        ownerVm.openCreateCatalogForm()
        ownerVm.updateCatalogForm {
            it.copy(
                productType = ProductType.MATERIAL,
                inventoryCategory = InventoryCategory.ALCOHOL,
                productName = "Alkohol Murni",
                initialSellPriceRaw = "0"
            )
        }
        ownerVm.submitCatalogForm()
        drainMain(ownerVm) { !it.showCatalogForm && it.catalogItems.size == 2 }

        // Open recipe form -> first reject invalid 99% total
        ownerVm.selectTab(T05Tab.RECIPES)
        ownerVm.openCreateRecipeForm()
        assertEquals(2, ownerVm.uiState.value.recipeForm.rows.size)
        assertEquals(InventoryCategory.SEED, ownerVm.uiState.value.recipeForm.rows[0].inventoryCategory)
        val firstCompId = ownerVm.uiState.value.recipeForm.rows[0].inventoryItemId
        val secondCompId = ownerVm.uiState.value.recipeForm.rows[1].inventoryItemId

        ownerVm.updateRecipeName("Campuran Premium")
        ownerVm.updateRecipeComponentPercentage(firstCompId, "50")
        ownerVm.updateRecipeComponentPercentage(secondCompId, "49")
        assertEquals(99, ownerVm.uiState.value.recipeForm.totalPercentage)
        ownerVm.submitRecipeForm()
        assertEquals(ErrorCode.RECIPE_TOTAL_INVALID, ownerVm.uiState.value.banner?.errorCode)
        assertTrue(ownerVm.uiState.value.showRecipeForm)

        // Fix to 100% (50 + 50)
        ownerVm.updateRecipeComponentPercentage(secondCompId, "50")
        assertEquals(100, ownerVm.uiState.value.recipeForm.totalPercentage)
        ownerVm.submitRecipeForm()
        drainMain(ownerVm) { !it.showRecipeForm && it.recipes.size == 1 }
        assertEquals(1, ownerVm.uiState.value.recipes.first().versionNumber)

        // Cashier VM: restricted to CATALOG tab, deduplicated alias search, Largest Remainder + volume guards
        val cashierVm = T05ViewModel(deps, session(UserRole.CASHIER), "Toko Parfum VM", Dispatchers.Unconfined)
        drainMain(cashierVm) { it.catalogItems.size == 2 }

        cashierVm.selectTab(T05Tab.RECIPES)
        assertEquals(T05Tab.CATALOG, cashierVm.uiState.value.selectedTab)

        cashierVm.openCreateCatalogForm()
        assertFalse(cashierVm.uiState.value.showCatalogForm)
        assertEquals(ErrorCode.PERMISSION_DENIED, cashierVm.uiState.value.banner?.errorCode)

        cashierVm.updateSearchQuery("Sauvage Merah")
        drainMain(cashierVm) { it.catalogItems.size == 1 }
        val fragranceItem = cashierVm.uiState.value.catalogItems.first()

        cashierVm.openProductDetail(fragranceItem.productId)
        drainMain(cashierVm) { it.selectedDetail != null && it.refillPreview.preview != null }

        // TC-031: Reject decimal "15.5" ml
        cashierVm.updatePreviewActualFillMl("15.5")
        assertNull(cashierVm.uiState.value.refillPreview.preview)
        assertNotNull(cashierVm.uiState.value.refillPreview.fieldErrors["actual_fill_ml"])

        // TC-031: Reject actual > capacity (35 > 30)
        cashierVm.updatePreviewActualFillMl("35")
        drainMain(cashierVm) { it.refillPreview.errorMessage != null }
        assertNull(cashierVm.uiState.value.refillPreview.preview)

        // Valid odd fill: 15 ml on 50/50 -> 8 ml seed + 7 ml alcohol (order 1 wins tie)
        cashierVm.updatePreviewActualFillMl("15")
        drainMain(cashierVm) { it.refillPreview.preview != null }
        val preview = cashierVm.uiState.value.refillPreview.preview!!
        assertEquals(15, preview.totalAllocatedMl)
        assertEquals(8, preview.components[0].allocated.quantityMl.value)
        assertEquals(7, preview.components[1].allocated.quantityMl.value)
        assertEquals(36_000L, preview.totalBilledAmount.amount)
    }
}
