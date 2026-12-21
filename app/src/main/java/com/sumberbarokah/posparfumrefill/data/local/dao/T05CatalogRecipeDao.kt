package com.sumberbarokah.posparfumrefill.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.sumberbarokah.posparfumrefill.data.local.entity.CashierUsageLimitEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryItemEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ItemPricingEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LocalFragranceProfileEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ProductAliasEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ProductCatalogEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.RecipeComponentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.RefillRecipeEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ServicePricingEntity

@Dao
interface T05CatalogRecipeDao {

    @Query(
        """
        SELECT DISTINCT p.* FROM product_catalog p
        LEFT JOIN local_fragrance_profile lfp
            ON lfp.tenant_id = p.tenant_id AND lfp.product_id = p.id
        LEFT JOIN product_alias pa
            ON pa.tenant_id = p.tenant_id AND pa.product_id = p.id
        WHERE p.tenant_id = :tenantId
          AND (:includeInactive = 1 OR p.is_active = 1)
          AND (:filterByTypes = 0 OR p.product_type IN (:productTypes))
          AND (
            :likePattern = ''
            OR LOWER(p.product_name) LIKE :likePattern
            OR LOWER(COALESCE(p.brand, '')) LIKE :likePattern
            OR LOWER(COALESCE(lfp.local_display_name, '')) LIKE :likePattern
            OR LOWER(COALESCE(lfp.local_alias, '')) LIKE :likePattern
            OR LOWER(COALESCE(lfp.gender, '')) LIKE :likePattern
            OR LOWER(COALESCE(lfp.fragrance_family, '')) LIKE :likePattern
            OR LOWER(COALESCE(lfp.top_notes, '')) LIKE :likePattern
            OR LOWER(COALESCE(lfp.middle_notes, '')) LIKE :likePattern
            OR LOWER(COALESCE(lfp.base_notes, '')) LIKE :likePattern
            OR LOWER(COALESCE(lfp.overall_notes, '')) LIKE :likePattern
            OR LOWER(COALESCE(lfp.season_recommendation, '')) LIKE :likePattern
            OR LOWER(COALESCE(lfp.time_of_day_recommendation, '')) LIKE :likePattern
            OR pa.normalized_alias LIKE :likePattern
          )
        ORDER BY p.is_active DESC, p.product_name ASC, p.id ASC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun searchDistinctProducts(
        tenantId: String,
        includeInactive: Int,
        filterByTypes: Int,
        productTypes: List<String>,
        likePattern: String,
        limit: Int,
        offset: Int
    ): List<ProductCatalogEntity>

    @Query("SELECT * FROM product_catalog WHERE tenant_id = :tenantId AND id = :productId LIMIT 1")
    suspend fun getProductById(tenantId: String, productId: String): ProductCatalogEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertProduct(entity: ProductCatalogEntity)

    @Update
    suspend fun updateProduct(entity: ProductCatalogEntity): Int

    @Query("DELETE FROM product_catalog WHERE tenant_id = :tenantId AND id = :productId")
    suspend fun deleteProduct(tenantId: String, productId: String): Int

    @Query("SELECT * FROM local_fragrance_profile WHERE tenant_id = :tenantId AND product_id = :productId LIMIT 1")
    suspend fun getFragranceProfile(tenantId: String, productId: String): LocalFragranceProfileEntity?

    @Query("SELECT * FROM local_fragrance_profile WHERE tenant_id = :tenantId AND product_id IN (:productIds)")
    suspend fun getFragranceProfilesForProducts(
        tenantId: String,
        productIds: List<String>
    ): List<LocalFragranceProfileEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertFragranceProfile(entity: LocalFragranceProfileEntity)

    @Update
    suspend fun updateFragranceProfile(entity: LocalFragranceProfileEntity): Int

    @Query("DELETE FROM local_fragrance_profile WHERE tenant_id = :tenantId AND product_id = :productId")
    suspend fun deleteFragranceProfileByProduct(tenantId: String, productId: String): Int

    @Query("SELECT * FROM product_alias WHERE tenant_id = :tenantId AND product_id = :productId ORDER BY alias_text ASC")
    suspend fun getAliasesForProduct(tenantId: String, productId: String): List<ProductAliasEntity>

    @Query("SELECT * FROM product_alias WHERE tenant_id = :tenantId AND product_id IN (:productIds) ORDER BY alias_text ASC")
    suspend fun getAliasesForProducts(
        tenantId: String,
        productIds: List<String>
    ): List<ProductAliasEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertProductAliases(entities: List<ProductAliasEntity>)

    @Query("DELETE FROM product_alias WHERE tenant_id = :tenantId AND product_id = :productId")
    suspend fun deleteAliasesByProduct(tenantId: String, productId: String): Int

    @Query("SELECT * FROM inventory_item WHERE tenant_id = :tenantId AND id = :itemId LIMIT 1")
    suspend fun getInventoryItemById(tenantId: String, itemId: String): InventoryItemEntity?

    @Query("SELECT * FROM inventory_item WHERE tenant_id = :tenantId AND product_id = :productId ORDER BY created_at ASC LIMIT 1")
    suspend fun getInventoryItemByProductId(tenantId: String, productId: String): InventoryItemEntity?

    @Query("SELECT * FROM inventory_item WHERE tenant_id = :tenantId AND product_id IN (:productIds)")
    suspend fun getInventoryItemsByProductIds(
        tenantId: String,
        productIds: List<String>
    ): List<InventoryItemEntity>

    @Query(
        """
        SELECT * FROM inventory_item
        WHERE tenant_id = :tenantId
          AND (:includeInactive = 1 OR is_active = 1)
          AND (:onlyRecipeComponents = 0 OR is_recipe_component = 1)
          AND (:filterByCategories = 0 OR inventory_category IN (:categories))
        ORDER BY is_active DESC, item_name ASC, id ASC
        """
    )
    suspend fun listInventoryItems(
        tenantId: String,
        includeInactive: Int,
        onlyRecipeComponents: Int,
        filterByCategories: Int,
        categories: List<String>
    ): List<InventoryItemEntity>

    @Query("SELECT * FROM inventory_item WHERE tenant_id = :tenantId AND id IN (:itemIds)")
    suspend fun getInventoryItemsByIds(
        tenantId: String,
        itemIds: List<String>
    ): List<InventoryItemEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertInventoryItem(entity: InventoryItemEntity)

    @Update
    suspend fun updateInventoryItem(entity: InventoryItemEntity): Int

    @Query("DELETE FROM inventory_item WHERE tenant_id = :tenantId AND product_id = :productId")
    suspend fun deleteInventoryItemsByProduct(tenantId: String, productId: String): Int

    // Item Pricing
    @Query(
        """
        SELECT * FROM item_pricing
        WHERE tenant_id = :tenantId AND is_active = 1
        ORDER BY effective_from DESC, created_at DESC
        """
    )
    suspend fun getAllActivePricings(tenantId: String): List<ItemPricingEntity>

    @Query(
        """
        SELECT * FROM item_pricing
        WHERE tenant_id = :tenantId AND product_id = :productId AND is_active = 1
        ORDER BY effective_from DESC, created_at DESC
        LIMIT 1
        """
    )
    suspend fun getActivePricingByProduct(tenantId: String, productId: String): ItemPricingEntity?

    @Query(
        """
        SELECT * FROM item_pricing
        WHERE tenant_id = :tenantId AND inventory_item_id = :inventoryItemId AND is_active = 1
        ORDER BY effective_from DESC, created_at DESC
        LIMIT 1
        """
    )
    suspend fun getActivePricingByInventoryItem(
        tenantId: String,
        inventoryItemId: String
    ): ItemPricingEntity?

    @Query(
        """
        SELECT * FROM item_pricing
        WHERE tenant_id = :tenantId AND (product_id = :productId OR inventory_item_id = :inventoryItemId)
        ORDER BY effective_from DESC, created_at DESC
        """
    )
    suspend fun getPricingHistory(
        tenantId: String,
        productId: String,
        inventoryItemId: String?
    ): List<ItemPricingEntity>

    @Query(
        """
        UPDATE item_pricing
        SET is_active = 0, effective_until = :effectiveUntil
        WHERE tenant_id = :tenantId
          AND is_active = 1
          AND (
            (:inventoryItemId IS NOT NULL AND inventory_item_id = :inventoryItemId)
            OR (:productId IS NOT NULL AND product_id = :productId)
          )
        """
    )
    suspend fun deactivateActivePricings(
        tenantId: String,
        productId: String?,
        inventoryItemId: String?,
        effectiveUntil: Long
    ): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertItemPricing(entity: ItemPricingEntity)

    @Query("DELETE FROM item_pricing WHERE tenant_id = :tenantId AND (product_id = :productId OR inventory_item_id IN (SELECT id FROM inventory_item WHERE tenant_id = :tenantId AND product_id = :productId))")
    suspend fun deletePricingsForUnusedProduct(tenantId: String, productId: String): Int

    // Service Pricing (cuci botol metanol)
    @Query(
        """
        SELECT * FROM service_pricing
        WHERE tenant_id = :tenantId AND service_code = :serviceCode AND is_active = 1
        ORDER BY effective_from DESC
        LIMIT 1
        """
    )
    suspend fun getActiveServicePricing(
        tenantId: String,
        serviceCode: String
    ): ServicePricingEntity?

    @Query(
        """
        UPDATE service_pricing
        SET is_active = 0, effective_until = :effectiveUntil
        WHERE tenant_id = :tenantId AND service_code = :serviceCode AND is_active = 1
        """
    )
    suspend fun deactivateActiveServicePricings(
        tenantId: String,
        serviceCode: String,
        effectiveUntil: Long
    ): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertServicePricing(entity: ServicePricingEntity)

    // Recipes
    @Query(
        """
        SELECT * FROM refill_recipe
        WHERE tenant_id = :tenantId AND (:includeInactive = 1 OR is_active = 1)
        ORDER BY is_active DESC, recipe_name ASC, version_number DESC
        """
    )
    suspend fun getRecipes(tenantId: String, includeInactive: Int): List<RefillRecipeEntity>

    @Query("SELECT * FROM refill_recipe WHERE tenant_id = :tenantId AND id = :recipeId LIMIT 1")
    suspend fun getRecipeById(tenantId: String, recipeId: String): RefillRecipeEntity?

    @Query("SELECT COALESCE(MAX(version_number), 0) FROM refill_recipe WHERE tenant_id = :tenantId AND recipe_name = :recipeName")
    suspend fun getMaxRecipeVersionByName(tenantId: String, recipeName: String): Int

    @Query("UPDATE refill_recipe SET is_active = :isActive WHERE tenant_id = :tenantId AND id = :recipeId")
    suspend fun updateRecipeActive(tenantId: String, recipeId: String, isActive: Int): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRecipe(entity: RefillRecipeEntity)

    @Query(
        """
        SELECT * FROM recipe_component
        WHERE tenant_id = :tenantId AND recipe_id IN (:recipeIds)
        ORDER BY component_order ASC, id ASC
        """
    )
    suspend fun getRecipeComponentsForRecipes(
        tenantId: String,
        recipeIds: List<String>
    ): List<RecipeComponentEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRecipeComponents(entities: List<RecipeComponentEntity>)

    // Cashier usage limits
    @Query(
        """
        SELECT * FROM cashier_usage_limit
        WHERE tenant_id = :tenantId AND (:includeInactive = 1 OR is_active = 1)
        ORDER BY updated_at DESC
        """
    )
    suspend fun getUsageLimits(tenantId: String, includeInactive: Int): List<CashierUsageLimitEntity>

    @Query("SELECT * FROM cashier_usage_limit WHERE tenant_id = :tenantId AND inventory_item_id = :inventoryItemId LIMIT 1")
    suspend fun getUsageLimitByItem(tenantId: String, inventoryItemId: String): CashierUsageLimitEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertUsageLimit(entity: CashierUsageLimitEntity)

    @Update
    suspend fun updateUsageLimit(entity: CashierUsageLimitEntity): Int

    // Usage checks (delete protection)
    @Query("SELECT COUNT(*) FROM sale_line WHERE tenant_id = :tenantId AND product_id = :productId")
    suspend fun countSaleLinesForProduct(tenantId: String, productId: String): Int

    @Query("SELECT COUNT(*) FROM cart_line WHERE tenant_id = :tenantId AND product_id = :productId")
    suspend fun countCartLinesForProduct(tenantId: String, productId: String): Int

    @Query(
        """
        SELECT COUNT(*) FROM purchase_line
        WHERE tenant_id = :tenantId
          AND inventory_item_id IN (SELECT id FROM inventory_item WHERE tenant_id = :tenantId AND product_id = :productId)
        """
    )
    suspend fun countPurchaseLinesForProduct(tenantId: String, productId: String): Int

    @Query(
        """
        SELECT COUNT(*) FROM inventory_ledger
        WHERE tenant_id = :tenantId
          AND inventory_item_id IN (SELECT id FROM inventory_item WHERE tenant_id = :tenantId AND product_id = :productId)
        """
    )
    suspend fun countLedgerEntriesForProduct(tenantId: String, productId: String): Int

    @Query(
        """
        SELECT COUNT(*) FROM recipe_component
        WHERE tenant_id = :tenantId
          AND inventory_item_id IN (SELECT id FROM inventory_item WHERE tenant_id = :tenantId AND product_id = :productId)
        """
    )
    suspend fun countRecipeComponentsForProduct(tenantId: String, productId: String): Int

    @Query("SELECT COUNT(*) FROM sale_line_component WHERE tenant_id = :tenantId AND recipe_id = :recipeId")
    suspend fun countSaleLineComponentsForRecipe(tenantId: String, recipeId: String): Int

    @Query("SELECT COUNT(*) FROM cart_line WHERE tenant_id = :tenantId AND recipe_id = :recipeId")
    suspend fun countCartLinesForRecipe(tenantId: String, recipeId: String): Int
}
