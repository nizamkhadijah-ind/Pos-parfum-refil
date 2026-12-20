package com.sumberbarokah.posparfumrefill.domain.pricing

import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult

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
