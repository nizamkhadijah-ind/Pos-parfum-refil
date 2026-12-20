package com.aistudio.posparfum.domain.pricing

import com.aistudio.posparfum.domain.model.InventoryItemId
import com.aistudio.posparfum.domain.model.ProductId
import com.aistudio.posparfum.domain.model.TenantId
import com.aistudio.posparfum.domain.model.UserId
import com.aistudio.posparfum.domain.result.DomainResult

interface PricingRepository {
    suspend fun getActivePriceForProduct(
        tenantId: TenantId,
        productId: ProductId
    ): ItemPricingRecord?

    suspend fun getActivePriceForInventoryItem(
        tenantId: TenantId,
        inventoryItemId: InventoryItemId
    ): ItemPricingRecord?

    suspend fun getAllActivePrices(tenantId: TenantId): List<ItemPricingRecord>

    suspend fun getPricingHistoryForProduct(
        tenantId: TenantId,
        productId: ProductId
    ): List<ItemPricingRecord>

    suspend fun setItemSellPriceAtomic(
        newPricing: ItemPricingRecord,
        actorUserId: UserId,
        reason: String
    ): DomainResult<ItemPricingRecord>

    suspend fun getActiveServicePricing(
        tenantId: TenantId,
        serviceCode: String = ServicePricingRecord.CODE_METHANOL_WASH
    ): ServicePricingRecord?

    suspend fun setServicePricingAtomic(
        newServicePricing: ServicePricingRecord,
        actorUserId: UserId,
        reason: String
    ): DomainResult<ServicePricingRecord>
}
