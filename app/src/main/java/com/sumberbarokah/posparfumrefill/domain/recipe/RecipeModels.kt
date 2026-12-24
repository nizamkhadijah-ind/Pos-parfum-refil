package com.sumberbarokah.posparfumrefill.domain.recipe

import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryCategory
import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.Milliliter
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.RecipeId
import com.sumberbarokah.posparfumrefill.domain.model.RecipePercentage
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserId

object RecipeAllowedComponents {
    val MATERIAL_CATEGORIES: Set<InventoryCategory> = setOf(
        InventoryCategory.ALCOHOL,
        InventoryCategory.DPG,
        InventoryCategory.FIXATIVE
    )

    val ALLOWED_CATEGORIES: Set<InventoryCategory> = setOf(
        InventoryCategory.SEED,
        InventoryCategory.ALCOHOL,
        InventoryCategory.DPG,
        InventoryCategory.FIXATIVE
    )
}

object RecipeSeedSlot {
    const val GENERIC_SEED_ITEM_ID_PREFIX = "__recipe_generic_seed__"
    const val GENERIC_SEED_DISPLAY_NAME = "Bibit (Semua Aroma)"

    fun itemIdForTenant(tenantId: TenantId): InventoryItemId =
        InventoryItemId("${GENERIC_SEED_ITEM_ID_PREFIX}_${tenantId.value}")

    fun isGenericSeedId(inventoryItemId: String): Boolean =
        inventoryItemId.startsWith(GENERIC_SEED_ITEM_ID_PREFIX)
}

data class RecipeComponentRecord(
    val id: String,
    val tenantId: TenantId,
    val recipeId: RecipeId,
    val inventoryItemId: InventoryItemId,
    val inventoryItemName: String,
    val inventoryCategory: InventoryCategory,
    val percentage: RecipePercentage,
    val componentOrder: Int
)

data class RefillRecipeRecord(
    val id: RecipeId,
    val tenantId: TenantId,
    val recipeName: String,
    val versionNumber: Int,
    val isActive: Boolean,
    val createdBy: UserId,
    val createdAtEpochMillis: Long,
    val components: List<RecipeComponentRecord>,
    val isUsedInTransactions: Boolean = false
)

data class RecipeComponentInput(
    val inventoryItemId: InventoryItemId,
    val percentage: Int,
    val componentOrder: Int
)

data class CreateRecipeInput(
    val recipeName: String,
    val components: List<RecipeComponentInput>
)

data class UpdateRecipeInput(
    val recipeId: RecipeId,
    val recipeName: String,
    val components: List<RecipeComponentInput>
)

data class AllocatedRecipeComponent(
    val inventoryItemId: InventoryItemId,
    val componentName: String,
    val inventoryCategory: InventoryCategory,
    val percentage: RecipePercentage,
    val componentOrder: Int,
    val floorMl: Int,
    val remainderNumerator: Int,
    val quantityMl: Milliliter
)

data class RefillPreviewComponentLine(
    val allocated: AllocatedRecipeComponent,
    val sellPricePerMl: Rupiah,
    val hasExplicitPriceConfigured: Boolean,
    val isFreeForCustomer: Boolean,
    val billedAmount: Rupiah,
    val cashierUsageLimitMl: Milliliter?,
    val exceedsCashierUsageLimit: Boolean
)

data class RefillCompositionPreview(
    val productId: ProductId,
    val productDisplayName: String,
    val isPureSeedMode: Boolean,
    val recipeId: RecipeId?,
    val recipeName: String?,
    val recipeVersion: Int?,
    val containerCapacityMl: Milliliter,
    val actualFillMl: Milliliter,
    val components: List<RefillPreviewComponentLine>,
    val totalBilledAmount: Rupiah
) {
    val totalAllocatedMl: Int
        get() = components.sumOf { it.allocated.quantityMl.value }
}
