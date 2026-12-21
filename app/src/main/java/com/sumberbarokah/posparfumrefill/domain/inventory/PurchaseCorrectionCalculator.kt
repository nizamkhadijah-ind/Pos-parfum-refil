package com.sumberbarokah.posparfumrefill.domain.inventory

import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import java.math.BigInteger
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/**
 * Status mutasi stok/biaya satu baris pembelian berjalan selama perhitungan koreksi berurutan.
 */
data class PurchaseLineRunningState(
    val purchaseLineId: String,
    val inventoryItemId: String,
    val unitType: String,
    val batchId: String,
    val batchInitialQuantity: Int,
    val effectiveQuantity: Int,
    val effectivePurchasePriceTotal: Long,
    val effectiveAcquisitionCostTotal: Long,
    val remainingQuantity: Int,
    val remainingAcquisitionCostTotal: Long
) {
    val consumedQuantity: Int
        get() = effectiveQuantity - remainingQuantity
}

/**
 * Hasil perhitungan deterministik untuk satu baris koreksi pembelian.
 */
data class ComputedPurchaseCorrectionLine(
    val fieldCode: PurchaseCorrectionFieldCode,
    val oldValue: String,
    val newValue: String,
    val quantityDelta: Int,
    val consumedQuantitySnapshot: Int,
    val remainingQuantityBefore: Int,
    val remainingQuantityAfter: Int,
    val remainingInventoryValueDelta: Long,
    val consumedCogsDelta: Long,
    val nextState: PurchaseLineRunningState
)

sealed interface CorrectionComputationOutcome {
    data class Applied(val computed: ComputedPurchaseCorrectionLine) : CorrectionComputationOutcome
    data class BusinessRejected(
        val code: ErrorCode,
        val safeMessage: String,
        val fieldErrors: Map<String, FieldValidationCode> = emptyMap(),
        val detail: String
    ) : CorrectionComputationOutcome
}

/**
 * Kalkulator aritmetika integer/BigInteger murni (tanpa Float/Double) untuk koreksi nota pembelian:
 * - Rekonstruksi kuantitas dan harga beli efektif dari histori `APPLIED`.
 * - Pemisahan dampak nilai stok tersisa (`remaining_inventory_value_delta`) dan
 *   HPP bagian terpakai (`consumed_cogs_delta`) secara seimbang.
 * - Hash payload deterministik & derivasi idempotency key ledger.
 */
object PurchaseCorrectionCalculator {

    private val MIN_LONG: BigInteger = BigInteger.valueOf(Long.MIN_VALUE)
    private val MAX_LONG: BigInteger = BigInteger.valueOf(Long.MAX_VALUE)
    private val MIN_INT: BigInteger = BigInteger.valueOf(Int.MIN_VALUE.toLong())
    private val MAX_INT: BigInteger = BigInteger.valueOf(Int.MAX_VALUE.toLong())

    fun reconstructLineRunningState(
        originalLine: PurchaseLineRecord,
        batch: InventoryBatchRecord,
        appliedPriorLines: List<PurchaseCorrectionLineRecord>
    ): DomainResult<PurchaseLineRunningState> {
        var effectiveQtyBig = BigInteger.valueOf(originalLine.quantity.toLong())
        var effectivePrice = originalLine.purchasePriceTotal

        for (prior in appliedPriorLines) {
            if (prior.purchaseLineId != originalLine.id) continue
            when (prior.fieldCode) {
                PurchaseCorrectionFieldCode.QUANTITY -> {
                    effectiveQtyBig = effectiveQtyBig.add(BigInteger.valueOf(prior.quantityDelta.toLong()))
                }

                PurchaseCorrectionFieldCode.PURCHASE_PRICE_TOTAL -> {
                    val parsed = prior.newValue.toLongOrNull()
                        ?: return DomainResult.Failure(
                            code = ErrorCode.DATABASE_WRITE_FAILED,
                            safeMessage = "Data histori koreksi harga pembelian tidak valid.",
                            retryable = false
                        )
                    effectivePrice = parsed
                }
            }
        }

        if (effectiveQtyBig <= BigInteger.ZERO || effectiveQtyBig > MAX_INT) {
            return DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Data kuantitas efektif pembelian di luar batas valid.",
                retryable = false
            )
        }
        val effectiveQty = effectiveQtyBig.intValueExact()
        if (batch.remainingQuantity < 0 || batch.remainingQuantity > effectiveQty) {
            return DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Saldo kuantitas batch tidak konsisten dengan kuantitas pembelian.",
                retryable = false
            )
        }

        val priceDiffFromOriginal = BigInteger.valueOf(effectivePrice)
            .subtract(BigInteger.valueOf(originalLine.purchasePriceTotal))
        val effectiveAcqCostBig = BigInteger.valueOf(originalLine.acquisitionCostTotal)
            .add(priceDiffFromOriginal)
        if (effectiveAcqCostBig < BigInteger.ZERO || effectiveAcqCostBig > MAX_LONG) {
            return DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Nilai perolehan efektif pembelian di luar batas valid.",
                retryable = false
            )
        }

        return DomainResult.Success(
            PurchaseLineRunningState(
                purchaseLineId = originalLine.id,
                inventoryItemId = originalLine.inventoryItemId.value,
                unitType = originalLine.unitType.name,
                batchId = batch.id,
                batchInitialQuantity = batch.initialQuantity,
                effectiveQuantity = effectiveQty,
                effectivePurchasePriceTotal = effectivePrice,
                effectiveAcquisitionCostTotal = effectiveAcqCostBig.longValueExact(),
                remainingQuantity = batch.remainingQuantity,
                remainingAcquisitionCostTotal = batch.remainingAcquisitionCostTotal
            )
        )
    }

    fun computeLineCorrection(
        state: PurchaseLineRunningState,
        lineInput: NormalizedCorrectPurchaseLineInput,
        lineIndex: Int
    ): CorrectionComputationOutcome {
        val replacementItem = lineInput.replacementInventoryItemId
        if (replacementItem != null && replacementItem != state.inventoryItemId) {
            return CorrectionComputationOutcome.BusinessRejected(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Identitas item inventori pada baris pembelian tidak dapat diubah melalui koreksi nota.",
                fieldErrors = mapOf("lines[$lineIndex].inventory_item_id" to FieldValidationCode.OUT_OF_RANGE),
                detail = "ITEM_IDENTITY_CHANGE_FORBIDDEN"
            )
        }

        return when (lineInput.fieldCode) {
            PurchaseCorrectionFieldCode.QUANTITY -> computeQuantityCorrection(state, lineInput, lineIndex)
            PurchaseCorrectionFieldCode.PURCHASE_PRICE_TOTAL -> computePriceCorrection(state, lineInput, lineIndex)
        }
    }

    private fun computeQuantityCorrection(
        state: PurchaseLineRunningState,
        lineInput: NormalizedCorrectPurchaseLineInput,
        lineIndex: Int
    ): CorrectionComputationOutcome {
        val newQty = lineInput.newQuantity
            ?: return CorrectionComputationOutcome.BusinessRejected(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Kuantitas baru wajib diisi.",
                fieldErrors = mapOf("lines[$lineIndex].new_quantity" to FieldValidationCode.REQUIRED),
                detail = "NEW_QUANTITY_REQUIRED"
            )
        if (newQty <= 0) {
            return CorrectionComputationOutcome.BusinessRejected(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Kuantitas pembelian harus lebih dari 0.",
                fieldErrors = mapOf("lines[$lineIndex].new_quantity" to FieldValidationCode.MUST_BE_POSITIVE),
                detail = "NEW_QUANTITY_MUST_BE_POSITIVE"
            )
        }

        val oldQty = state.effectiveQuantity
        val consumedQty = state.consumedQuantity
        if (newQty < consumedQty) {
            return CorrectionComputationOutcome.BusinessRejected(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Kuantitas terkoreksi ($newQty) tidak boleh lebih kecil dari kuantitas yang telah terpakai ($consumedQty).",
                fieldErrors = mapOf("lines[$lineIndex].new_quantity" to FieldValidationCode.OUT_OF_RANGE),
                detail = "CORRECTED_QUANTITY_BELOW_CONSUMED(new=$newQty,consumed=$consumedQty)"
            )
        }

        val quantityDeltaBig = BigInteger.valueOf(newQty.toLong())
            .subtract(BigInteger.valueOf(oldQty.toLong()))
        if (quantityDeltaBig < MIN_INT || quantityDeltaBig > MAX_INT) {
            return CorrectionComputationOutcome.BusinessRejected(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Selisih kuantitas koreksi melebihi batas sistem.",
                fieldErrors = mapOf("lines[$lineIndex].new_quantity" to FieldValidationCode.OUT_OF_RANGE),
                detail = "QUANTITY_DELTA_OVERFLOW"
            )
        }
        val quantityDelta = quantityDeltaBig.intValueExact()

        val remainingBefore = state.remainingQuantity
        val remainingAfterLong = remainingBefore.toLong() + quantityDelta.toLong()
        if (remainingAfterLong < 0L) {
            return CorrectionComputationOutcome.BusinessRejected(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Kuantitas tersisa setelah koreksi tidak boleh bernilai negatif.",
                fieldErrors = mapOf("lines[$lineIndex].new_quantity" to FieldValidationCode.NEGATIVE_NOT_ALLOWED),
                detail = "NEGATIVE_REMAINING_QUANTITY"
            )
        }
        if (remainingAfterLong > state.batchInitialQuantity.toLong()) {
            return CorrectionComputationOutcome.BusinessRejected(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Penambahan kuantitas melewati batas kuantitas awal batch (${state.batchInitialQuantity}). Gunakan penerimaan pembelian baru untuk kelebihan stok.",
                fieldErrors = mapOf("lines[$lineIndex].new_quantity" to FieldValidationCode.OUT_OF_RANGE),
                detail = "EXCEEDS_BATCH_INITIAL_QUANTITY(remaining_after=$remainingAfterLong,initial=${state.batchInitialQuantity})"
            )
        }
        val remainingAfter = remainingAfterLong.toInt()

        val targetRemainingCost = when {
            consumedQty == 0 -> state.effectiveAcquisitionCostTotal
            remainingAfter == 0 -> 0L
            else -> {
                BigInteger.valueOf(state.effectiveAcquisitionCostTotal)
                    .multiply(BigInteger.valueOf(remainingAfter.toLong()))
                    .divide(BigInteger.valueOf(newQty.toLong()))
                    .longValueExact()
            }
        }

        val remValueDeltaBig = BigInteger.valueOf(targetRemainingCost)
            .subtract(BigInteger.valueOf(state.remainingAcquisitionCostTotal))
        val consumedCogsDeltaBig = BigInteger.ZERO.subtract(remValueDeltaBig)
        if (!fitsSignedLong(remValueDeltaBig) || !fitsSignedLong(consumedCogsDeltaBig)) {
            return CorrectionComputationOutcome.BusinessRejected(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Delta nilai koreksi melebihi batas maksimum sistem.",
                fieldErrors = mapOf("lines[$lineIndex]" to FieldValidationCode.OUT_OF_RANGE),
                detail = "COST_DELTA_OVERFLOW"
            )
        }

        val nextState = state.copy(
            effectiveQuantity = newQty,
            remainingQuantity = remainingAfter,
            remainingAcquisitionCostTotal = targetRemainingCost
        )
        return CorrectionComputationOutcome.Applied(
            ComputedPurchaseCorrectionLine(
                fieldCode = PurchaseCorrectionFieldCode.QUANTITY,
                oldValue = oldQty.toString(),
                newValue = newQty.toString(),
                quantityDelta = quantityDelta,
                consumedQuantitySnapshot = consumedQty,
                remainingQuantityBefore = remainingBefore,
                remainingQuantityAfter = remainingAfter,
                remainingInventoryValueDelta = remValueDeltaBig.longValueExact(),
                consumedCogsDelta = consumedCogsDeltaBig.longValueExact(),
                nextState = nextState
            )
        )
    }

    private fun computePriceCorrection(
        state: PurchaseLineRunningState,
        lineInput: NormalizedCorrectPurchaseLineInput,
        lineIndex: Int
    ): CorrectionComputationOutcome {
        val newPrice = lineInput.newPurchasePriceTotal
            ?: return CorrectionComputationOutcome.BusinessRejected(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Harga beli baru wajib diisi.",
                fieldErrors = mapOf("lines[$lineIndex].new_purchase_price_total" to FieldValidationCode.REQUIRED),
                detail = "NEW_PRICE_REQUIRED"
            )
        if (newPrice < 0L) {
            return CorrectionComputationOutcome.BusinessRejected(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Harga beli koreksi tidak boleh bernilai negatif.",
                fieldErrors = mapOf("lines[$lineIndex].new_purchase_price_total" to FieldValidationCode.NEGATIVE_NOT_ALLOWED),
                detail = "NEGATIVE_PURCHASE_PRICE"
            )
        }

        val oldPrice = state.effectivePurchasePriceTotal
        val priceDeltaBig = BigInteger.valueOf(newPrice).subtract(BigInteger.valueOf(oldPrice))
        val newEffectiveAcqCostBig = BigInteger.valueOf(state.effectiveAcquisitionCostTotal).add(priceDeltaBig)
        if (newEffectiveAcqCostBig < BigInteger.ZERO || newEffectiveAcqCostBig > MAX_LONG) {
            return CorrectionComputationOutcome.BusinessRejected(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Total biaya perolehan hasil koreksi melebihi batas maksimum sistem.",
                fieldErrors = mapOf("lines[$lineIndex].new_purchase_price_total" to FieldValidationCode.OUT_OF_RANGE),
                detail = "ACQUISITION_COST_OUT_OF_RANGE"
            )
        }
        val newEffectiveAcqCost = newEffectiveAcqCostBig.longValueExact()

        val effectiveQty = state.effectiveQuantity
        val remainingQty = state.remainingQuantity
        val consumedQty = state.consumedQuantity

        val targetRemainingCost = when {
            consumedQty == 0 -> newEffectiveAcqCost
            remainingQty == 0 -> 0L
            else -> {
                newEffectiveAcqCostBig
                    .multiply(BigInteger.valueOf(remainingQty.toLong()))
                    .divide(BigInteger.valueOf(effectiveQty.toLong()))
                    .longValueExact()
            }
        }

        val remValueDeltaBig = BigInteger.valueOf(targetRemainingCost)
            .subtract(BigInteger.valueOf(state.remainingAcquisitionCostTotal))
        val consumedCogsDeltaBig = priceDeltaBig.subtract(remValueDeltaBig)
        if (!fitsSignedLong(remValueDeltaBig) || !fitsSignedLong(consumedCogsDeltaBig)) {
            return CorrectionComputationOutcome.BusinessRejected(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Delta biaya koreksi melebihi batas maksimum sistem.",
                fieldErrors = mapOf("lines[$lineIndex].new_purchase_price_total" to FieldValidationCode.OUT_OF_RANGE),
                detail = "COST_DELTA_OVERFLOW"
            )
        }

        val nextState = state.copy(
            effectivePurchasePriceTotal = newPrice,
            effectiveAcquisitionCostTotal = newEffectiveAcqCost,
            remainingAcquisitionCostTotal = targetRemainingCost
        )
        return CorrectionComputationOutcome.Applied(
            ComputedPurchaseCorrectionLine(
                fieldCode = PurchaseCorrectionFieldCode.PURCHASE_PRICE_TOTAL,
                oldValue = oldPrice.toString(),
                newValue = newPrice.toString(),
                quantityDelta = 0,
                consumedQuantitySnapshot = consumedQty,
                remainingQuantityBefore = remainingQty,
                remainingQuantityAfter = remainingQty,
                remainingInventoryValueDelta = remValueDeltaBig.longValueExact(),
                consumedCogsDelta = consumedCogsDeltaBig.longValueExact(),
                nextState = nextState
            )
        )
    }

    fun deriveDefaultCorrectionNumber(normalizedIdempotencyKey: String): String {
        val digest = sha256Hex("cor-number:$normalizedIdempotencyKey").take(16).uppercase()
        return "COR-$digest"
    }

    fun deriveCorrectionLedgerIdempotencyKey(
        normalizedOperationKey: String,
        lineIndex: Int
    ): String {
        val keyDigest = sha256Hex(normalizedOperationKey).take(32)
        return "pcor:$keyDigest:$lineIndex"
    }

    fun computeIdempotencyKeyHash(normalizedOperationKey: String): String =
        sha256Hex(normalizedOperationKey)

    fun computePayloadHash(input: NormalizedCorrectPurchaseInput): String {
        val canonical = buildString {
            append(input.purchaseId).append('|')
            append(input.correctionNumber.orEmpty()).append('|')
            append(input.reason).append('|')
            append(input.updateSupplierSnapshot).append('|')
            append(input.newSupplierNameSnapshot.orEmpty()).append('|')
            append(input.updateNotes).append('|')
            append(input.newNotes.orEmpty()).append('|')
            append(input.lines.size)
            input.lines.forEach { line ->
                append('|')
                append(line.purchaseLineId).append(':')
                append(line.fieldCode.name).append(':')
                append(line.newQuantity?.toString().orEmpty()).append(':')
                append(line.newPurchasePriceTotal?.toString().orEmpty()).append(':')
                append(line.replacementInventoryItemId.orEmpty())
            }
        }
        return sha256Hex(canonical)
    }

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString(separator = "") { byte -> "%02x".format(byte) }
    }

    private fun fitsSignedLong(value: BigInteger): Boolean =
        value >= MIN_LONG && value <= MAX_LONG
}
