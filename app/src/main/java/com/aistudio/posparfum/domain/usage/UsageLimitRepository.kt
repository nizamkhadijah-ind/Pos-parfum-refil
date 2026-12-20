package com.aistudio.posparfum.domain.usage

import com.aistudio.posparfum.domain.model.InventoryItemId
import com.aistudio.posparfum.domain.model.Milliliter
import com.aistudio.posparfum.domain.model.TenantId
import com.aistudio.posparfum.domain.model.UserId
import com.aistudio.posparfum.domain.result.DomainResult

interface UsageLimitRepository {
    suspend fun getUsageLimits(
        tenantId: TenantId,
        includeInactive: Boolean
    ): List<CashierUsageLimitRecord>

    suspend fun getUsageLimitForItem(
        tenantId: TenantId,
        inventoryItemId: InventoryItemId
    ): CashierUsageLimitRecord?

    suspend fun setUsageLimitAtomic(
        limitId: String,
        tenantId: TenantId,
        inventoryItemId: InventoryItemId,
        maxMlPerSaleLine: Milliliter,
        isActive: Boolean,
        actorUserId: UserId,
        updatedAtEpochMillis: Long
    ): DomainResult<CashierUsageLimitRecord>
}
