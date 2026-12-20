package com.sumberbarokah.posparfumrefill.domain.usage

import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.Milliliter
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult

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
