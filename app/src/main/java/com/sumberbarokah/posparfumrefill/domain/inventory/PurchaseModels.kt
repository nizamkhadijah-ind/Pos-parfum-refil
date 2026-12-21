package com.sumberbarokah.posparfumrefill.domain.inventory

import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

/**
 * Konstanta domain inventori dan pembelian sesuai docs/03-DATABASE-SCHEMA.md 6.4 & 6.5.
 */
object InventoryCostConstants {
    /** Skala mikro-Rupiah per satuan dasar khusus untuk kolom inventory_batch.unit_cost_scaled. */
    const val COST_SCALE: Long = 1_000_000L

    const val PURCHASE_STATUS_POSTED = "POSTED"
    const val MOVEMENT_TYPE_PURCHASE_IN = "PURCHASE_IN"
    const val MOVEMENT_TYPE_PURCHASE_CORRECTION = "PURCHASE_CORRECTION"
    const val MOVEMENT_TYPE_ADJUSTMENT_IN = "ADJUSTMENT_IN"
    const val MOVEMENT_TYPE_ADJUSTMENT_OUT = "ADJUSTMENT_OUT"
    const val REFERENCE_TYPE_PURCHASE = "PURCHASE"
    const val REFERENCE_TYPE_PURCHASE_CORRECTION = "PURCHASE_CORRECTION"
    const val REFERENCE_TYPE_STOCK_ADJUSTMENT = "STOCK_ADJUSTMENT"
    const val AUDIT_OBJECT_TYPE_PURCHASE = "purchase"
    const val AUDIT_OBJECT_TYPE_PURCHASE_CORRECTION = "purchase_correction"
    const val AUDIT_OBJECT_TYPE_STOCK_ADJUSTMENT = "stock_adjustment"
    const val AUDIT_ACTION_PURCHASE_RECORDED = "PURCHASE_RECORDED"
    const val AUDIT_ACTION_PURCHASE_CORRECTION_APPLIED = "PURCHASE_CORRECTION_APPLIED"
    const val AUDIT_ACTION_PURCHASE_CORRECTION_REJECTED = "PURCHASE_CORRECTION_REJECTED"
    const val AUDIT_ACTION_STOCK_ADJUSTMENT_RECORDED = "STOCK_ADJUSTMENT_RECORDED"
    const val AUDIT_OBJECT_TYPE_INVENTORY_LEDGER = "inventory_ledger"
    const val AUDIT_ACTION_STOCK_CONSUMED = "STOCK_CONSUMED_FIFO"
    const val PERMISSION_MANAGE_PURCHASES = "MANAGE_PURCHASES"
    const val PERMISSION_VIEW_COST_PRICE = "VIEW_COST_PRICE"
    const val PERMISSION_CREATE_SALE = "CREATE_SALE"
    const val PERMISSION_ADJUST_STOCK = "ADJUST_STOCK"
    const val PERMISSION_APPROVE_NON_SALE_STOCK_OUT = "APPROVE_NON_SALE_STOCK_OUT"
}

/**
 * Input satu baris pembelian barang/bahan inventori.
 * Tidak memuat tenant/user/role karena otorisasi hanya berasal dari SessionContext.
 */
data class RecordPurchaseLineInput(
    val inventoryItemId: String,
    val quantity: Int,
    val unitType: UnitType,
    val purchasePriceTotal: Long,
    val expiryDateEpochMillis: Long? = null
)

/**
 * Input pencatatan nota pembelian dan penerimaan stok OWNER.
 * `supplierId`, `supplierNameSnapshot`, `purchaseNumber`, dan `notes` bersifat opsional.
 */
data class RecordPurchaseInput(
    val idempotencyKey: String,
    val purchaseNumber: String? = null,
    val supplierId: String? = null,
    val supplierNameSnapshot: String? = null,
    val purchaseAtEpochMillis: Long,
    val additionalCost: Long = 0L,
    val notes: String? = null,
    val lines: List<RecordPurchaseLineInput>
)

data class PurchaseRecord(
    val id: String,
    val tenantId: TenantId,
    val purchaseNumber: String,
    val supplierId: String?,
    val supplierNameSnapshot: String?,
    val purchaseAtEpochMillis: Long,
    val additionalCost: Long,
    val notes: String?,
    val createdBy: UserId,
    val createdAtEpochMillis: Long,
    val status: String
)

data class PurchaseLineRecord(
    val id: String,
    val tenantId: TenantId,
    val purchaseId: String,
    val inventoryItemId: InventoryItemId,
    val quantity: Int,
    val unitType: UnitType,
    val purchasePriceTotal: Long,
    val allocatedAdditionalCost: Long,
    val acquisitionCostTotal: Long,
    val createdAtEpochMillis: Long
)

data class InventoryBatchRecord(
    val id: String,
    val tenantId: TenantId,
    val inventoryItemId: InventoryItemId,
    val purchaseLineId: String?,
    val receivedAtEpochMillis: Long,
    val expiryDateEpochMillis: Long?,
    val initialQuantity: Int,
    val remainingQuantity: Int,
    val unitType: UnitType,
    val acquisitionCostTotal: Long,
    val unitCostScaled: Long,
    val remainingAcquisitionCostTotal: Long,
    val createdAtEpochMillis: Long,
    val sourceStockAdjustmentId: String? = null
)

data class InventoryLedgerRecord(
    val id: String,
    val tenantId: TenantId,
    val inventoryItemId: InventoryItemId,
    val batchId: String?,
    val movementType: String,
    val quantityDelta: Int,
    val referenceType: String,
    val referenceId: String,
    val reasonCategory: String?,
    val reason: String?,
    val actorUserId: UserId,
    val occurredAtEpochMillis: Long,
    val idempotencyKey: String
)

data class RecordPurchaseLineResult(
    val purchaseLine: PurchaseLineRecord,
    val batch: InventoryBatchRecord,
    val ledger: InventoryLedgerRecord
)

data class RecordPurchaseResult(
    val purchase: PurchaseRecord,
    val lines: List<RecordPurchaseLineResult>,
    val isIdempotentReplay: Boolean = false
)

/**
 * Kontrak repository penerimaan pembelian OWNER (T06 tahap 1).
 * Hanya mendukung pencatatan penerimaan stok baru secara atomik dan idempotent;
 * tidak mengubah batch lama atau histori ledger/pembelian.
 */
interface PurchaseReceivingRepository {
    suspend fun recordPurchase(
        actorSession: SessionContext,
        input: RecordPurchaseInput
    ): DomainResult<RecordPurchaseResult>
}
