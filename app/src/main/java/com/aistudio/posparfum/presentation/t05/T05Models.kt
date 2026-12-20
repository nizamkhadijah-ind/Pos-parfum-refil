package com.aistudio.posparfum.presentation.t05

import com.aistudio.posparfum.domain.catalog.CatalogItemDetail
import com.aistudio.posparfum.domain.catalog.CatalogSearchItem
import com.aistudio.posparfum.domain.catalog.CreateLocalCatalogItemUseCase
import com.aistudio.posparfum.domain.catalog.DeleteCatalogItemUseCase
import com.aistudio.posparfum.domain.catalog.GetCatalogItemDetailUseCase
import com.aistudio.posparfum.domain.catalog.InventoryCategory
import com.aistudio.posparfum.domain.catalog.InventoryItemRecord
import com.aistudio.posparfum.domain.catalog.ListInventoryItemsUseCase
import com.aistudio.posparfum.domain.catalog.ManageProductAliasesUseCase
import com.aistudio.posparfum.domain.catalog.ProductType
import com.aistudio.posparfum.domain.catalog.SearchCatalogUseCase
import com.aistudio.posparfum.domain.catalog.SetCatalogItemActiveUseCase
import com.aistudio.posparfum.domain.catalog.UpdateLocalCatalogItemUseCase
import com.aistudio.posparfum.domain.model.InventoryItemId
import com.aistudio.posparfum.domain.model.ProductId
import com.aistudio.posparfum.domain.model.RecipeId
import com.aistudio.posparfum.domain.model.UserRole
import com.aistudio.posparfum.domain.pricing.GetMethanolWashServicePricingUseCase
import com.aistudio.posparfum.domain.pricing.GetSellingPriceUseCase
import com.aistudio.posparfum.domain.pricing.PriceType
import com.aistudio.posparfum.domain.pricing.ServicePricingRecord
import com.aistudio.posparfum.domain.pricing.SetItemSellPriceUseCase
import com.aistudio.posparfum.domain.pricing.SetMethanolWashServicePricingUseCase
import com.aistudio.posparfum.domain.recipe.CalculateRefillCompositionPreviewUseCase
import com.aistudio.posparfum.domain.recipe.CreateRecipeUseCase
import com.aistudio.posparfum.domain.recipe.GetRecipesUseCase
import com.aistudio.posparfum.domain.recipe.RefillCompositionPreview
import com.aistudio.posparfum.domain.recipe.RefillRecipeRecord
import com.aistudio.posparfum.domain.recipe.SetRecipeActiveUseCase
import com.aistudio.posparfum.domain.recipe.UpdateRecipeUseCase
import com.aistudio.posparfum.domain.result.ErrorCode
import com.aistudio.posparfum.domain.session.SessionContext
import com.aistudio.posparfum.domain.usage.CashierUsageLimitRecord
import com.aistudio.posparfum.domain.usage.GetCashierUsageLimitsUseCase
import com.aistudio.posparfum.domain.usage.SetCashierUsageLimitUseCase
import com.aistudio.posparfum.presentation.t04.MessageSeverity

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
    val setMethanolWashServicePricingUseCase: SetMethanolWashServicePricingUseCase,
    val getMethanolWashServicePricingUseCase: GetMethanolWashServicePricingUseCase,
    val createRecipeUseCase: CreateRecipeUseCase,
    val updateRecipeUseCase: UpdateRecipeUseCase,
    val setRecipeActiveUseCase: SetRecipeActiveUseCase,
    val getRecipesUseCase: GetRecipesUseCase,
    val calculateRefillCompositionPreviewUseCase: CalculateRefillCompositionPreviewUseCase,
    val setCashierUsageLimitUseCase: SetCashierUsageLimitUseCase,
    val getCashierUsageLimitsUseCase: GetCashierUsageLimitsUseCase
)

enum class T05Tab {
    CATALOG,
    RECIPES,
    USAGE_LIMITS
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

data class ServicePricingEditorState(
    val serviceName: String = ServicePricingRecord.DEFAULT_METHANOL_WASH_NAME,
    val methanolMlPerBottleRaw: String = "0",
    val sellPricePerBottleRaw: String = "0",
    val isActive: Boolean = true,
    val fieldErrors: Map<String, String> = emptyMap()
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
    val percentageRaw: String = ""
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
    val includeInactive: Boolean = false,
    val catalogItems: List<CatalogSearchItem> = emptyList(),
    val catalogError: String? = null,
    val selectedDetail: CatalogItemDetail? = null,
    val refillPreview: RefillPreviewState = RefillPreviewState(),
    val showCatalogForm: Boolean = false,
    val catalogForm: CatalogItemFormState = CatalogItemFormState(),
    val aliasEditor: AliasEditorState? = null,
    val priceEditor: PriceEditorState? = null,
    val servicePricing: ServicePricingRecord? = null,
    val servicePricingEditor: ServicePricingEditorState? = null,
    val recipes: List<RefillRecipeRecord> = emptyList(),
    val recipeComponentCandidates: List<InventoryItemRecord> = emptyList(),
    val showRecipeForm: Boolean = false,
    val recipeForm: RecipeFormState = RecipeFormState(),
    val usageLimits: List<CashierUsageLimitRecord> = emptyList(),
    val mlInventoryItems: List<InventoryItemRecord> = emptyList(),
    val usageLimitEditor: UsageLimitEditorState? = null
) {
    val isOwner: Boolean
        get() = session.role == UserRole.OWNER

    val hasPremiumEntitlement: Boolean
        get() = session.hasEntitlement("CENTRAL_CATALOG")
}
