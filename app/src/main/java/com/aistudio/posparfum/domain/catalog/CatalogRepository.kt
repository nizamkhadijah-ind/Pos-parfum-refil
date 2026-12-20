package com.aistudio.posparfum.domain.catalog

import com.aistudio.posparfum.domain.model.InventoryItemId
import com.aistudio.posparfum.domain.model.ProductId
import com.aistudio.posparfum.domain.model.TenantId
import com.aistudio.posparfum.domain.model.UserId
import com.aistudio.posparfum.domain.pricing.ItemPricingRecord
import com.aistudio.posparfum.domain.result.DomainResult

interface CatalogRepository {
    suspend fun searchCatalog(
        tenantId: TenantId,
        filter: CatalogSearchFilter
    ): List<CatalogSearchItem>

    suspend fun getCatalogItemDetail(
        tenantId: TenantId,
        productId: ProductId,
        includePricingHistory: Boolean
    ): CatalogItemDetail?

    suspend fun listInventoryItems(
        tenantId: TenantId,
        includeInactive: Boolean,
        onlyRecipeComponents: Boolean = false,
        categories: Set<InventoryCategory> = emptySet()
    ): List<InventoryItemRecord>

    suspend fun getInventoryItem(
        tenantId: TenantId,
        inventoryItemId: InventoryItemId
    ): InventoryItemRecord?

    suspend fun isProductUsedInTransactions(
        tenantId: TenantId,
        productId: ProductId
    ): Boolean

    suspend fun createLocalCatalogItemAtomic(
        product: ProductCatalogRecord,
        fragranceProfile: LocalFragranceProfileRecord?,
        aliases: List<ProductAliasRecord>,
        inventoryItem: InventoryItemRecord,
        initialPricing: ItemPricingRecord?,
        actorUserId: UserId
    ): DomainResult<CatalogItemDetail>

    suspend fun updateLocalCatalogItemAtomic(
        product: ProductCatalogRecord,
        fragranceProfile: LocalFragranceProfileRecord?,
        updatedItemName: String?,
        actorUserId: UserId
    ): DomainResult<CatalogItemDetail>

    suspend fun setCatalogItemActiveAtomic(
        tenantId: TenantId,
        productId: ProductId,
        isActive: Boolean,
        actorUserId: UserId,
        updatedAtEpochMillis: Long
    ): DomainResult<CatalogItemDetail>

    suspend fun replaceProductAliasesAtomic(
        tenantId: TenantId,
        productId: ProductId,
        aliases: List<ProductAliasRecord>,
        actorUserId: UserId,
        occurredAtEpochMillis: Long
    ): DomainResult<List<ProductAliasRecord>>

    suspend fun deleteCatalogItemIfUnusedAtomic(
        tenantId: TenantId,
        productId: ProductId,
        actorUserId: UserId,
        occurredAtEpochMillis: Long
    ): DomainResult<Unit>
}
