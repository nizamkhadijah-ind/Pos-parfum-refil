package com.aistudio.posparfum.domain.usage

import com.aistudio.posparfum.domain.catalog.InventoryCategory
import com.aistudio.posparfum.domain.model.InventoryItemId
import com.aistudio.posparfum.domain.model.Milliliter
import com.aistudio.posparfum.domain.model.TenantId
import com.aistudio.posparfum.domain.model.UserId

data class CashierUsageLimitRecord(
    val id: String,
    val tenantId: TenantId,
    val inventoryItemId: InventoryItemId,
    val inventoryItemName: String,
    val inventoryCategory: InventoryCategory,
    val maxMlPerSaleLine: Milliliter,
    val isActive: Boolean,
    val updatedBy: UserId,
    val updatedAtEpochMillis: Long
)

data class SetCashierUsageLimitInput(
    val inventoryItemId: InventoryItemId,
    val maxMlPerSaleLine: Int,
    val isActive: Boolean = true
)
