package com.sumberbarokah.posparfumrefill.domain.inventory

import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

/**
 * Field yang diizinkan dikoreksi pada tingkat baris pembelian (`purchase_correction_line.field_code`).
 * Identitas item inventori tidak dapat diganti melalui koreksi nota.
 */
enum class PurchaseCorrectionFieldCode {
    QUANTITY,
    PURCHASE_PRICE_TOTAL
}

/**
 * Status hasil pengajuan koreksi nota pembelian (`purchase_correction.status`).
 */
enum class PurchaseCorrectionStatus {
    APPLIED,
    REJECTED
}

/**
 * Input koreksi satu baris pembelian.
 * - `QUANTITY`: wajib mengisi `newQuantity > 0`.
 * - `PURCHASE_PRICE_TOTAL`: wajib mengisi `newPurchasePriceTotal >= 0`.
 * - `replacementInventoryItemId`: opsional; jika dikirim berbeda dengan item baris asal,
 *   koreksi ditolak secara bisnis (`status = REJECTED`) tanpa mutasi stok/biaya.
 */
data class CorrectPurchaseLineInput(
    val purchaseLineId: String,
    val fieldCode: PurchaseCorrectionFieldCode,
    val newQuantity: Int? = null,
    val newPurchasePriceTotal: Long? = null,
    val replacementInventoryItemId: String? = null
)

/**
 * Input pengajuan koreksi nota pembelian OWNER (append-only).
 * PIN pemilik diredaksi pada `toString()` dan disalin defensif sebelum verifikasi.
 */
data class CorrectPurchaseInput(
    val idempotencyKey: String,
    val purchaseId: String,
    val correctionNumber: String? = null,
    val reason: String,
    val ownerPin: CharArray,
    val updateSupplierSnapshot: Boolean = false,
    val newSupplierNameSnapshot: String? = null,
    val updateNotes: Boolean = false,
    val newNotes: String? = null,
    val lines: List<CorrectPurchaseLineInput> = emptyList()
) {
    fun ownerPinCharsCopy(): CharArray = ownerPin.copyOf()

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CorrectPurchaseInput) return false
        return idempotencyKey == other.idempotencyKey &&
            purchaseId == other.purchaseId &&
            correctionNumber == other.correctionNumber &&
            reason == other.reason &&
            ownerPin.contentEquals(other.ownerPin) &&
            updateSupplierSnapshot == other.updateSupplierSnapshot &&
            newSupplierNameSnapshot == other.newSupplierNameSnapshot &&
            updateNotes == other.updateNotes &&
            newNotes == other.newNotes &&
            lines == other.lines
    }

    override fun hashCode(): Int {
        var result = idempotencyKey.hashCode()
        result = 31 * result + purchaseId.hashCode()
        result = 31 * result + (correctionNumber?.hashCode() ?: 0)
        result = 31 * result + reason.hashCode()
        result = 31 * result + ownerPin.contentHashCode()
        result = 31 * result + updateSupplierSnapshot.hashCode()
        result = 31 * result + (newSupplierNameSnapshot?.hashCode() ?: 0)
        result = 31 * result + updateNotes.hashCode()
        result = 31 * result + (newNotes?.hashCode() ?: 0)
        result = 31 * result + lines.hashCode()
        return result
    }

    override fun toString(): String =
        "CorrectPurchaseInput(idempotencyKey=$idempotencyKey, purchaseId=$purchaseId, " +
            "correctionNumber=$correctionNumber, updateSupplierSnapshot=$updateSupplierSnapshot, " +
            "updateNotes=$updateNotes, lineCount=${lines.size}, ownerPin=[REDACTED])"
}

data class NormalizedCorrectPurchaseLineInput(
    val purchaseLineId: String,
    val fieldCode: PurchaseCorrectionFieldCode,
    val newQuantity: Int?,
    val newPurchasePriceTotal: Long?,
    val replacementInventoryItemId: String?
)

data class NormalizedCorrectPurchaseInput(
    val idempotencyKey: String,
    val purchaseId: String,
    val correctionNumber: String?,
    val reason: String,
    val updateSupplierSnapshot: Boolean,
    val newSupplierNameSnapshot: String?,
    val updateNotes: Boolean,
    val newNotes: String?,
    val lines: List<NormalizedCorrectPurchaseLineInput>
)

data class PurchaseCorrectionRecord(
    val id: String,
    val tenantId: TenantId,
    val purchaseId: String,
    val correctionNumber: String,
    val reason: String,
    val status: PurchaseCorrectionStatus,
    val oldSupplierSnapshot: String?,
    val newSupplierSnapshot: String?,
    val oldNotes: String?,
    val newNotes: String?,
    val createdBy: UserId,
    val createdAtEpochMillis: Long,
    val appliedAtEpochMillis: Long?
)

data class PurchaseCorrectionLineRecord(
    val id: String,
    val tenantId: TenantId,
    val purchaseCorrectionId: String,
    val purchaseLineId: String,
    val inventoryBatchId: String,
    val fieldCode: PurchaseCorrectionFieldCode,
    val oldValue: String,
    val newValue: String,
    val quantityDelta: Int,
    val consumedQuantitySnapshot: Int,
    val remainingQuantityBefore: Int,
    val remainingQuantityAfter: Int,
    val remainingInventoryValueDelta: Long,
    val consumedCogsDelta: Long,
    val ledgerId: String?,
    val createdAtEpochMillis: Long
)

data class PurchaseCorrectionLineResult(
    val line: PurchaseCorrectionLineRecord,
    val updatedBatch: InventoryBatchRecord,
    val ledger: InventoryLedgerRecord?
)

data class CorrectPurchaseResult(
    val correction: PurchaseCorrectionRecord,
    val lines: List<PurchaseCorrectionLineResult>,
    val totalRemainingInventoryValueDelta: Long,
    val totalConsumedCogsDelta: Long,
    val isIdempotentReplay: Boolean = false
)

data class PurchaseCorrectionHistoryLineView(
    val correctionLine: PurchaseCorrectionLineRecord,
    val inventoryItemId: InventoryItemId,
    val unitType: UnitType,
    val currentBatchRemainingQuantity: Int,
    val currentBatchRemainingAcquisitionCostTotal: Long
)

data class PurchaseCorrectionHistoryItem(
    val correction: PurchaseCorrectionRecord,
    val actorDisplayName: String?,
    val lines: List<PurchaseCorrectionHistoryLineView>,
    val totalRemainingInventoryValueDelta: Long,
    val totalConsumedCogsDelta: Long,
    val rejectionDetail: String? = null
)

data class PurchaseLineSnapshotView(
    val purchaseLine: PurchaseLineRecord,
    val originalBatch: InventoryBatchRecord,
    val effectiveQuantity: Int,
    val effectivePurchasePriceTotal: Long,
    val effectiveAcquisitionCostTotal: Long,
    val consumedQuantity: Int,
    val totalRemainingInventoryValueDelta: Long,
    val totalConsumedCogsDelta: Long
)

data class PurchaseCorrectionHistoryResult(
    val originalPurchase: PurchaseRecord,
    val effectiveSupplierNameSnapshot: String?,
    val effectiveNotes: String?,
    val lines: List<PurchaseLineSnapshotView>,
    val corrections: List<PurchaseCorrectionHistoryItem>
)

internal fun validateAndNormalizePurchaseCorrectionInput(
    input: CorrectPurchaseInput
): DomainResult<NormalizedCorrectPurchaseInput> {
    val fieldErrors = mutableMapOf<String, FieldValidationCode>()

    val normalizedKey = input.idempotencyKey.trim()
    if (normalizedKey.isEmpty()) {
        fieldErrors["idempotency_key"] = FieldValidationCode.REQUIRED
    } else if (normalizedKey.length > 128) {
        fieldErrors["idempotency_key"] = FieldValidationCode.OUT_OF_RANGE
    }

    val normalizedPurchaseId = input.purchaseId.trim()
    if (normalizedPurchaseId.isEmpty()) {
        fieldErrors["purchase_id"] = FieldValidationCode.REQUIRED
    }

    val normalizedCorrectionNumber = input.correctionNumber?.trim()?.takeIf { it.isNotEmpty() }
    if (input.correctionNumber != null && normalizedCorrectionNumber == null) {
        fieldErrors["correction_number"] = FieldValidationCode.REQUIRED
    } else if (normalizedCorrectionNumber != null && normalizedCorrectionNumber.length > 64) {
        fieldErrors["correction_number"] = FieldValidationCode.OUT_OF_RANGE
    }

    val normalizedReason = input.reason.trim()
    if (normalizedReason.isEmpty()) {
        fieldErrors["reason"] = FieldValidationCode.REQUIRED
    } else if (normalizedReason.length > 500) {
        fieldErrors["reason"] = FieldValidationCode.OUT_OF_RANGE
    }

    if (input.ownerPin.isEmpty()) {
        fieldErrors["owner_pin"] = FieldValidationCode.REQUIRED
    }

    val updateSupplier = input.updateSupplierSnapshot || input.newSupplierNameSnapshot != null
    val normalizedSupplier = input.newSupplierNameSnapshot?.trim()?.takeIf { it.isNotEmpty() }
    if (normalizedSupplier != null && normalizedSupplier.length > 160) {
        fieldErrors["new_supplier_snapshot"] = FieldValidationCode.OUT_OF_RANGE
    }

    val updateNotes = input.updateNotes || input.newNotes != null
    val normalizedNotes = input.newNotes?.trim()?.takeIf { it.isNotEmpty() }
    if (normalizedNotes != null && normalizedNotes.length > 500) {
        fieldErrors["new_notes"] = FieldValidationCode.OUT_OF_RANGE
    }

    if (!updateSupplier && !updateNotes && input.lines.isEmpty()) {
        fieldErrors["correction"] = FieldValidationCode.REQUIRED
    }

    val seenLineFieldKeys = HashSet<String>(input.lines.size)
    val normalizedLines = ArrayList<NormalizedCorrectPurchaseLineInput>(input.lines.size)
    input.lines.forEachIndexed { index, line ->
        val lineId = line.purchaseLineId.trim()
        if (lineId.isEmpty()) {
            fieldErrors["lines[$index].purchase_line_id"] = FieldValidationCode.REQUIRED
        } else {
            val pairKey = "$lineId::${line.fieldCode.name}"
            if (!seenLineFieldKeys.add(pairKey)) {
                fieldErrors["lines[$index]"] = FieldValidationCode.OUT_OF_RANGE
            }
        }

        when (line.fieldCode) {
            PurchaseCorrectionFieldCode.QUANTITY -> {
                val qty = line.newQuantity
                if (qty == null) {
                    fieldErrors["lines[$index].new_quantity"] = FieldValidationCode.REQUIRED
                } else if (qty <= 0) {
                    fieldErrors["lines[$index].new_quantity"] = FieldValidationCode.MUST_BE_POSITIVE
                }
            }

            PurchaseCorrectionFieldCode.PURCHASE_PRICE_TOTAL -> {
                val price = line.newPurchasePriceTotal
                if (price == null) {
                    fieldErrors["lines[$index].new_purchase_price_total"] = FieldValidationCode.REQUIRED
                } else if (price < 0L) {
                    fieldErrors["lines[$index].new_purchase_price_total"] = FieldValidationCode.NEGATIVE_NOT_ALLOWED
                }
            }
        }

        normalizedLines.add(
            NormalizedCorrectPurchaseLineInput(
                purchaseLineId = lineId,
                fieldCode = line.fieldCode,
                newQuantity = line.newQuantity,
                newPurchasePriceTotal = line.newPurchasePriceTotal,
                replacementInventoryItemId = line.replacementInventoryItemId?.trim()?.takeIf { it.isNotEmpty() }
            )
        )
    }

    if (fieldErrors.isNotEmpty()) {
        val code = if (fieldErrors.values.any { it == FieldValidationCode.REQUIRED } &&
            fieldErrors.values.all { it == FieldValidationCode.REQUIRED }
        ) {
            ErrorCode.FIELD_REQUIRED
        } else {
            ErrorCode.VALIDATION_ERROR
        }
        return DomainResult.Failure(
            code = code,
            safeMessage = "Data koreksi pembelian tidak lengkap atau tidak valid.",
            fieldErrors = fieldErrors,
            retryable = false
        )
    }

    return DomainResult.Success(
        NormalizedCorrectPurchaseInput(
            idempotencyKey = normalizedKey,
            purchaseId = normalizedPurchaseId,
            correctionNumber = normalizedCorrectionNumber,
            reason = normalizedReason,
            updateSupplierSnapshot = updateSupplier,
            newSupplierNameSnapshot = normalizedSupplier,
            updateNotes = updateNotes,
            newNotes = normalizedNotes,
            lines = normalizedLines
        )
    )
}

/**
 * Kontrak repository koreksi nota pembelian append-only (T06 Purchase Correction Core).
 */
interface PurchaseCorrectionRepository {
    suspend fun correctPurchase(
        actorSession: SessionContext,
        input: CorrectPurchaseInput
    ): DomainResult<CorrectPurchaseResult>

    suspend fun getPurchaseCorrectionHistory(
        actorSession: SessionContext,
        purchaseId: String
    ): DomainResult<PurchaseCorrectionHistoryResult>
}
