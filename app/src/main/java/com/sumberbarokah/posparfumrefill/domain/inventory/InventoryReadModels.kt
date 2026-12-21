package com.sumberbarokah.posparfumrefill.domain.inventory

import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryCategory
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryItemRecord
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

data class SupplierSummary(
    val id: String,
    val supplierName: String,
    val contact: String?,
    val notes: String?,
    val isActive: Boolean
)

data class PurchaseListItem(
    val purchase: PurchaseRecord,
    val effectiveSupplierNameSnapshot: String?,
    val effectiveNotes: String?,
    val lineCount: Int,
    val itemSummary: String,
    val totalInitialPurchasePrice: Long,
    val totalInitialAcquisitionCost: Long,
    val totalEffectivePurchasePrice: Long,
    val totalEffectiveAcquisitionCost: Long,
    val correctionCount: Int,
    val appliedCorrectionCount: Int,
    val rejectedCorrectionCount: Int
)

data class PurchaseDetailLineView(
    val snapshot: PurchaseLineSnapshotView,
    val itemName: String,
    val itemCategory: InventoryCategory
)

data class PurchaseDetailResult(
    val history: PurchaseCorrectionHistoryResult,
    val linesWithItemInfo: List<PurchaseDetailLineView>,
    val totalInitialPurchasePrice: Long,
    val totalInitialAcquisitionCost: Long,
    val totalEffectivePurchasePrice: Long,
    val totalEffectiveAcquisitionCost: Long,
    val totalCurrentRemainingValue: Long
)

data class InventoryBatchDetailView(
    val batch: InventoryBatchRecord,
    val itemName: String,
    val itemCategory: InventoryCategory,
    val sourceLabel: String,
    val sourceReferenceId: String?
) {
    val consumedQuantity: Int
        get() = (batch.initialQuantity - batch.remainingQuantity).coerceAtLeast(0)
}

data class InventoryBalanceSummary(
    val item: InventoryItemRecord,
    val totalRemainingQuantity: Int,
    val activeBatchCount: Int,
    val totalBatchCount: Int,
    val totalInitialAcquisitionCost: Long,
    val totalRemainingAcquisitionCost: Long,
    val totalConsumedQuantity: Int,
    val batches: List<InventoryBatchDetailView>,
    val latestSupplierName: String? = null
)

data class InventoryLedgerEntryView(
    val ledger: InventoryLedgerRecord,
    val itemName: String,
    val itemCategory: InventoryCategory,
    val unitType: UnitType,
    val actorDisplayName: String?,
    val referenceLabel: String,
    val allocatedCostTotalIdr: Long
)

/**
 * Kontrak repository read-only untuk daftar pembelian, detail nota, saldo batch, dan ledger OWNER.
 * Semua operasi wajib membaca data faktual dari Room dan menegakkan akses OWNER + VIEW_COST_PRICE.
 */
interface InventoryReadRepository {
    suspend fun listSuppliers(actorSession: SessionContext): DomainResult<List<SupplierSummary>>

    suspend fun listPurchases(actorSession: SessionContext): DomainResult<List<PurchaseListItem>>

    suspend fun getPurchaseDetail(
        actorSession: SessionContext,
        purchaseId: String
    ): DomainResult<PurchaseDetailResult>

    suspend fun getInventoryBalances(
        actorSession: SessionContext,
        includeInactiveItems: Boolean = true
    ): DomainResult<List<InventoryBalanceSummary>>

    suspend fun getInventoryLedger(
        actorSession: SessionContext,
        inventoryItemId: String? = null,
        limit: Int = 200
    ): DomainResult<List<InventoryLedgerEntryView>>
}
