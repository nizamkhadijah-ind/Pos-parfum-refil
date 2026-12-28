package com.sumberbarokah.posparfumrefill.presentation.t05

import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogItemDetail
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogSearchItem
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogSortOption
import com.sumberbarokah.posparfumrefill.domain.catalog.CreateLocalCatalogItemUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.DashboardSalesSummary
import com.sumberbarokah.posparfumrefill.domain.catalog.DeleteCatalogItemUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.GetCatalogItemDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.GetDashboardSalesSummaryUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryCategory
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryItemRecord
import com.sumberbarokah.posparfumrefill.domain.catalog.ListInventoryItemsUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.ManageProductAliasesUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.ProductType
import com.sumberbarokah.posparfumrefill.domain.catalog.SearchCatalogUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.SetCatalogItemActiveUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.UpdateLocalCatalogItemUseCase
import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.RecipeId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.pricing.GetSellingPriceUseCase
import com.sumberbarokah.posparfumrefill.domain.pricing.PriceType
import com.sumberbarokah.posparfumrefill.domain.pricing.SetItemSellPriceUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.CalculateRefillCompositionPreviewUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.CreateRecipeUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.GetRecipesUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.RefillCompositionPreview
import com.sumberbarokah.posparfumrefill.domain.recipe.RefillRecipeRecord
import com.sumberbarokah.posparfumrefill.domain.recipe.SetRecipeActiveUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.UpdateRecipeUseCase
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.domain.usage.CashierUsageLimitRecord
import com.sumberbarokah.posparfumrefill.domain.usage.GetCashierUsageLimitsUseCase
import com.sumberbarokah.posparfumrefill.domain.usage.SetCashierUsageLimitUseCase
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity

data class T05Dependencies(
    val searchCatalogUseCase: SearchCatalogUseCase,
    val getCatalogItemDetailUseCase: GetCatalogItemDetailUseCase,
    val listInventoryItemsUseCase: ListInventoryItemsUseCase,
    val createLocalCatalogItemUseCase: CreateLocalCatalogItemUseCase,
    val updateLocalCatalogItemUseCase: UpdateLocalCatalogItemUseCase,
    val setCatalogItemActiveUseCase: SetCatalogItemActiveUseCase,
    val deleteCatalogItemUseCase: DeleteCatalogItemUseCase,
    val manageProductAliasesUseCase: ManageProductAliasesUseCase,
    val setItemSellPriceUseCase: SetItemSellPriceUseCase,
    val getSellingPriceUseCase: GetSellingPriceUseCase,
    val createRecipeUseCase: CreateRecipeUseCase,
    val updateRecipeUseCase: UpdateRecipeUseCase,
    val setRecipeActiveUseCase: SetRecipeActiveUseCase,
    val getRecipesUseCase: GetRecipesUseCase,
    val calculateRefillCompositionPreviewUseCase: CalculateRefillCompositionPreviewUseCase,
    val setCashierUsageLimitUseCase: SetCashierUsageLimitUseCase,
    val getCashierUsageLimitsUseCase: GetCashierUsageLimitsUseCase,
    val getDashboardSalesSummaryUseCase: GetDashboardSalesSummaryUseCase? = null
)

enum class T05Tab {
    CATALOG,
    RECIPES,
    USAGE_LIMITS
}

enum class MainWorkspaceDestination {
    BERANDA,
    TRANSAKSI,
    RIWAYAT,
    PELANGGAN,
    LAINNYA
}

enum class LainnyaCategory(
    val title: String,
    val description: String,
    val testTag: String
) {
    STORE_SETTINGS(
        title = "Pengaturan Toko",
        description = "Profil toko, struk, lisensi, dan aktivasi aplikasi.",
        testTag = "t05_lainnya_cat_store"
    ),
    EMPLOYEES_ACCESS(
        title = "Karyawan & Akses",
        description = "Kelola akun karyawan, PIN, dan hak akses.",
        testTag = "t05_lainnya_cat_employees"
    ),
    PRODUCTS_RECIPES(
        title = "Katalog & Racikan",
        description = "Kelola produk, harga, katalog parfum, dan resep racikan.",
        testTag = "t05_lainnya_cat_products"
    ),
    FRAGRANCE_INTELLIGENCE(
        title = "Fragrance Intelligence",
        description = "Teknologi dan bantuan cerdas untuk eksplorasi serta formulasi aroma.",
        testTag = "t05_lainnya_cat_fragrance_intelligence"
    ),
    TRANSACTIONS_SERVICES(
        title = "Transaksi & Kasir",
        description = "Pengaturan diskon, promo, dan sesi kasir.",
        testTag = "t05_lainnya_cat_transactions"
    ),
    PURCHASES_INVENTORY(
        title = "Manajemen Stok",
        description = "Pembelian, saldo stok, penyesuaian, dan stok opname.",
        testTag = "t05_lainnya_cat_purchases"
    ),
    REPORTS(
        title = "Laporan",
        description = "Laporan keuangan, HPP FIFO, laba kotor/operasional, dan nilai persediaan",
        testTag = "t05_lainnya_cat_reports"
    ),
    APPEARANCE(
        title = "Tampilan Aplikasi",
        description = "Tema Light, Tema Dark, dan Tema System perangkat",
        testTag = "t05_lainnya_cat_appearance"
    )
}

enum class LainnyaSubScreen {
    MENU,
    CATEGORY_DETAIL,
    CATALOG,
    RECIPES,
    USAGE_LIMITS,
    METHANOL_WASH_CONFIG,
    DISCOUNTS,
    USERS,
    PURCHASES,
    STOCK_INVENTORY,
    STOCK_ADJUSTMENT,
    STOCK_OPNAME,
    NON_SALE_STOCK_OUT,
    REPORTS,
    CASH_SESSION,
    BACKUP_RESTORE,
    CENTRAL_CATALOG,
    CENTRAL_UNPRICED,
    PROMOTIONS_LOYALTY,
    BLEND_ASSISTANT,
    ESSENTIAL_OIL_ASSISTANT;

    fun toT05TabOrNull(): T05Tab? = when (this) {
        MENU,
        CATEGORY_DETAIL -> null
        CATALOG -> T05Tab.CATALOG
        RECIPES -> T05Tab.RECIPES
        USAGE_LIMITS -> T05Tab.USAGE_LIMITS
        METHANOL_WASH_CONFIG,
        DISCOUNTS,
        USERS,
        PURCHASES,
        STOCK_INVENTORY,
        STOCK_ADJUSTMENT,
        STOCK_OPNAME,
        NON_SALE_STOCK_OUT,
        REPORTS,
        CASH_SESSION,
        BACKUP_RESTORE,
        CENTRAL_CATALOG,
        CENTRAL_UNPRICED,
        PROMOTIONS_LOYALTY,
        BLEND_ASSISTANT,
        ESSENTIAL_OIL_ASSISTANT -> null
    }
}

data class T05Banner(
    val message: String,
    val severity: MessageSeverity,
    val errorCode: ErrorCode? = null
)

data class CatalogItemFormState(
    val editingProductId: ProductId? = null,
    val productType: ProductType = ProductType.FRAGRANCE,
    val inventoryCategory: InventoryCategory = InventoryCategory.SEED,
    val productName: String = "",
    val brand: String = "",
    val localDisplayName: String = "",
    val localAlias: String = "",
    val releaseYear: Int? = null,
    val gender: String = "",
    val fragranceFamily: String = "",
    val topNotes: String = "",
    val middleNotes: String = "",
    val baseNotes: String = "",
    val overallNotes: String = "",
    val seasonRecommendation: String = "",
    val timeOfDayRecommendation: String = "",
    val aliasesText: String = "",
    val initialSellPriceRaw: String = "",
    val fieldErrors: Map<String, String> = emptyMap()
)

data class PriceEditorState(
    val productId: ProductId? = null,
    val inventoryItemId: InventoryItemId? = null,
    val itemTitle: String = "",
    val priceType: PriceType = PriceType.SEED_SELL_PER_ML,
    val sellPriceRaw: String = "",
    val fieldError: String? = null
)

data class AliasEditorState(
    val productId: ProductId,
    val productTitle: String,
    val aliasesText: String,
    val fieldError: String? = null
)

data class RefillPreviewState(
    val selectedRecipeId: RecipeId? = null,
    val isPureSeedMode: Boolean = false,
    val containerCapacityMlRaw: String = "30",
    val actualFillMlRaw: String = "30",
    val preview: RefillCompositionPreview? = null,
    val fieldErrors: Map<String, String> = emptyMap(),
    val errorMessage: String? = null
)

data class RecipeComponentRowState(
    val inventoryItemId: InventoryItemId,
    val inventoryItemName: String,
    val inventoryCategory: InventoryCategory,
    val percentageRaw: String = "",
    val legacyIssueMessage: String? = null,
    val isLegacySpecificSeed: Boolean = false
)

data class RecipeFormState(
    val editingRecipeId: RecipeId? = null,
    val recipeName: String = "",
    val rows: List<RecipeComponentRowState> = emptyList(),
    val fieldErrors: Map<String, String> = emptyMap()
) {
    val totalPercentage: Int
        get() = rows.sumOf { it.percentageRaw.trim().toIntOrNull() ?: 0 }
}

data class UsageLimitEditorState(
    val inventoryItemId: InventoryItemId,
    val itemName: String,
    val inventoryCategory: InventoryCategory,
    val maxMlRaw: String = "",
    val isActive: Boolean = true,
    val fieldError: String? = null
)

data class T05UiState(
    val session: SessionContext,
    val storeName: String,
    val selectedTab: T05Tab = T05Tab.CATALOG,
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val banner: T05Banner? = null,
    val searchQuery: String = "",
    val selectedTypeFilter: ProductType? = null,
    val unpricedOnly: Boolean = false,
    val selectedGenderFilter: String? = null,
    val selectedFamilyFilter: String? = null,
    val availableGenders: List<String> = emptyList(),
    val availableFragranceFamilies: List<String> = emptyList(),
    val allActiveCatalogCount: Int = 0,
    val unpricedActiveCatalogCount: Int = 0,
    val dashboardSalesSummary: DashboardSalesSummary? = null,
    val dashboardSalesError: String? = null,
    val includeInactive: Boolean = false,
    val sortOption: CatalogSortOption = CatalogSortOption.DEFAULT,
    val queryMatchedCatalogItems: List<CatalogSearchItem> = emptyList(),
    val catalogItems: List<CatalogSearchItem> = emptyList(),
    val catalogError: String? = null,
    val selectedDetail: CatalogItemDetail? = null,
    val refillPreview: RefillPreviewState = RefillPreviewState(),
    val showCatalogForm: Boolean = false,
    val catalogForm: CatalogItemFormState = CatalogItemFormState(),
    val aliasEditor: AliasEditorState? = null,
    val priceEditor: PriceEditorState? = null,
    val recipes: List<RefillRecipeRecord> = emptyList(),
    val recipeComponentCandidates: List<InventoryItemRecord> = emptyList(),
    val showRecipeForm: Boolean = false,
    val recipeForm: RecipeFormState = RecipeFormState(),
    val usageLimits: List<CashierUsageLimitRecord> = emptyList(),
    val mlInventoryItems: List<InventoryItemRecord> = emptyList(),
    val usageLimitEditor: UsageLimitEditorState? = null,
    val catalogDataVersion: Int = 0
) {
    val isOwner: Boolean
        get() = session.role == UserRole.OWNER

    val hasPremiumEntitlement: Boolean
        get() = session.hasEntitlement("CENTRAL_CATALOG")

    val effectiveIncludeInactive: Boolean
        get() = isOwner && includeInactive

    val activeCatalogFilterCount: Int
        get() = listOf(
            selectedTypeFilter != null,
            unpricedOnly,
            selectedGenderFilter != null,
            selectedFamilyFilter != null,
            effectiveIncludeInactive,
            sortOption != CatalogSortOption.DEFAULT
        ).count { it }

    val hasActiveCatalogFilter: Boolean
        get() = activeCatalogFilterCount > 0
}
