package com.sumberbarokah.posparfumrefill.domain.usage

import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryCategory
import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.Milliliter
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserId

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
