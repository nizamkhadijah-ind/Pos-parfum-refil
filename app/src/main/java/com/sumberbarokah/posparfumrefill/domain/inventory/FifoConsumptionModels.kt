package com.sumberbarokah.posparfumrefill.domain.inventory

import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import java.math.BigInteger
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/**
 * Jenis pergerakan stok keluar yang menggunakan alokasi FIFO sesuai docs/03-DATABASE-SCHEMA.md 6.5.
 */
enum class StockConsumptionMovementType {
    SALE_OUT,
    REFILL_USE,
    WASH_USE,
    ADJUSTMENT_OUT,
    NON_SALE_OUT
}

/**
 * Input konsumsi stok berbasis FIFO dan perhitungan HPP.
 * Tenant dan actor selalu diambil dari SessionContext, bukan dari payload UI.
 */
data class ConsumeStockInput(
    val idempotencyKey: String,
    val inventoryItemId: String,
    val quantity: Int,
    val unitType: UnitType,
    val movementType: StockConsumptionMovementType,
    val referenceType: String,
    val referenceId: String,
    val occurredAtEpochMillis: Long,
    val reasonCategory: String? = null,
    val reason: String? = null
)

data class NormalizedConsumeStockInput(
    val idempotencyKey: String,
    val inventoryItemId: String,
    val quantity: Int,
    val unitType: UnitType,
    val movementType: StockConsumptionMovementType,
    val referenceType: String,
    val referenceId: String,
    val occurredAtEpochMillis: Long,
    val reasonCategory: String?,
    val reason: String?
)

/**
 * Rekaman alokasi FIFO per batch yang dihasilkan operasi konsumsi.
 * `allocatedCostTotal` bernilai null bila sesi aktor tidak berhak melihat harga modal (`VIEW_COST_PRICE`).
 */
data class StockBatchAllocationRecord(
    val id: String,
    val tenantId: TenantId,
    val inventoryLedgerId: String,
    val batchId: String,
    val quantity: Int,
    val allocatedCostTotal: Long?,
    val createdAtEpochMillis: Long
)

/**
 * Ringkasan hasil konsumsi stok FIFO.
 * `totalCostAmountIdr` dan `allocatedCostTotal` direduksi (null, `isCostRedacted = true`)
 * apabila aktor adalah CASHIER atau tidak memiliki permission `VIEW_COST_PRICE`.
 */
data class ConsumeStockResult(
    val ledger: InventoryLedgerRecord,
    val allocations: List<StockBatchAllocationRecord>,
    val totalConsumedQuantity: Int,
    val totalCostAmountIdr: Long?,
    val isCostRedacted: Boolean,
    val isIdempotentReplay: Boolean = false
)

/**
 * Kontrak repository untuk fondasi konsumsi FIFO dan perhitungan HPP.
 */
interface StockConsumptionRepository {
    suspend fun consumeStockFifo(
        actorSession: SessionContext,
        input: ConsumeStockInput
    ): DomainResult<ConsumeStockResult>
}

internal data class FifoBatchAllocationSlice(
    val batchId: String,
    val allocatedQuantity: Int,
    val allocatedCostTotal: Long,
    val remainingQuantityBefore: Int,
    val remainingQuantityAfter: Int,
    val remainingAcquisitionCostBefore: Long,
    val remainingAcquisitionCostAfter: Long
)

internal data class FifoAllocationPlan(
    val totalQuantity: Int,
    val totalCostAmountIdr: Long,
    val slices: List<FifoBatchAllocationSlice>
)

/**
 * Kalkulator FIFO & HPP berbasis aritmetika integer murni (BigInteger, tanpa Float/Double).
 *
 * Aturan sesuai docs/03-DATABASE-SCHEMA.md 6.4 & 6.6:
 * - Urutan FIFO: `received_at ASC`, lalu `created_at ASC`, lalu `id ASC`.
 * - Hanya batch dengan `remaining_quantity > 0`.
 * - Konsumsi parsial: `floor(remaining_acquisition_cost_total * qty_to_allocate / remaining_quantity_before)`.
 * - Konsumsi terakhir saat `qty_to_allocate == remaining_quantity_before`: ambil seluruh sisa
 *   `remaining_acquisition_cost_total` agar residual Rupiah tepat 0.
 * - Tidak pernah memakai `unit_cost_scaled` untuk menghitung atau menjumlahkan HPP.
 */
object FifoCostCalculator {

    private val MAX_LONG: BigInteger = BigInteger.valueOf(Long.MAX_VALUE)

    internal fun planAllocations(
        tenantId: TenantId,
        expectedItemId: InventoryItemId,
        expectedUnitType: UnitType,
        requestedQuantity: Int,
        allItemBatches: List<InventoryBatchRecord>
    ): DomainResult<FifoAllocationPlan> {
        if (requestedQuantity <= 0) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Kuantitas konsumsi stok harus lebih besar dari 0.",
                fieldErrors = mapOf("quantity" to FieldValidationCode.MUST_BE_POSITIVE),
                retryable = false
            )
        }

        // Validate tenant/item ownership & batch invariants across ALL batches for the item
        for (batch in allItemBatches) {
            if (batch.tenantId != tenantId) {
                return DomainResult.Failure(
                    code = ErrorCode.TENANT_MISMATCH,
                    safeMessage = "Batch stok tidak termasuk dalam toko yang sedang aktif.",
                    retryable = false
                )
            }
            if (batch.inventoryItemId != expectedItemId) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Batch stok tidak sesuai dengan item inventori yang dikonsumsi.",
                    retryable = false
                )
            }
            if (batch.unitType != expectedUnitType) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Satuan batch stok tidak sesuai dengan satuan item inventori.",
                    retryable = false
                )
            }
            val invalidQuantity = batch.initialQuantity <= 0 ||
                batch.remainingQuantity < 0 ||
                batch.remainingQuantity > batch.initialQuantity
            val invalidCost = batch.acquisitionCostTotal < 0L ||
                batch.unitCostScaled < 0L ||
                batch.remainingAcquisitionCostTotal < 0L
            val exhaustedWithResidualCost = batch.remainingQuantity == 0 && batch.remainingAcquisitionCostTotal != 0L
            if (invalidQuantity || invalidCost || exhaustedWithResidualCost) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Data batch inventori tidak konsisten dan konsumsi stok dibatalkan.",
                    retryable = false
                )
            }
        }

        val activeFifoBatches = allItemBatches
            .filter { it.remainingQuantity > 0 }
            .sortedWith(
                compareBy<InventoryBatchRecord> { it.receivedAtEpochMillis }
                    .thenBy { it.createdAtEpochMillis }
                    .thenBy { it.id }
            )

        val totalAvailable = activeFifoBatches.fold(BigInteger.ZERO) { acc, batch ->
            acc.add(BigInteger.valueOf(batch.remainingQuantity.toLong()))
        }
        if (totalAvailable < BigInteger.valueOf(requestedQuantity.toLong())) {
            return DomainResult.Failure(
                code = ErrorCode.INSUFFICIENT_STOCK,
                safeMessage = "Stok item inventori tidak mencukupi untuk jumlah yang diminta.",
                fieldErrors = mapOf("quantity" to FieldValidationCode.OUT_OF_RANGE),
                retryable = false
            )
        }

        var remainingNeeded = requestedQuantity
        var totalCostBig = BigInteger.ZERO
        val slices = ArrayList<FifoBatchAllocationSlice>()

        for (batch in activeFifoBatches) {
            if (remainingNeeded <= 0) break

            val qtyBefore = batch.remainingQuantity
            val costBefore = batch.remainingAcquisitionCostTotal
            val qtyToAllocate = minOf(remainingNeeded, qtyBefore)

            val allocatedCost = if (qtyToAllocate == qtyBefore) {
                // Konsumsi terakhir menghabiskan seluruh sisa batch & sisa biaya modal agar residual 0
                costBefore
            } else {
                val computed = BigInteger.valueOf(costBefore)
                    .multiply(BigInteger.valueOf(qtyToAllocate.toLong()))
                    .divide(BigInteger.valueOf(qtyBefore.toLong()))
                if (computed > MAX_LONG) {
                    return DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Perhitungan biaya konsumsi melebihi batas maksimum sistem.",
                        retryable = false
                    )
                }
                computed.longValueExact()
            }

            if (allocatedCost < 0L || allocatedCost > costBefore) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Alokasi biaya batch tidak valid dan konsumsi dibatalkan.",
                    retryable = false
                )
            }

            val qtyAfter = qtyBefore - qtyToAllocate
            val costAfter = costBefore - allocatedCost
            if (qtyAfter < 0 || costAfter < 0L || (qtyAfter == 0 && costAfter != 0L)) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Saldo biaya tersisa batch tidak konsisten pasca alokasi.",
                    retryable = false
                )
            }

            totalCostBig = totalCostBig.add(BigInteger.valueOf(allocatedCost))
            if (totalCostBig > MAX_LONG) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Total HPP konsumsi melebihi batas maksimum sistem.",
                    retryable = false
                )
            }

            slices.add(
                FifoBatchAllocationSlice(
                    batchId = batch.id,
                    allocatedQuantity = qtyToAllocate,
                    allocatedCostTotal = allocatedCost,
                    remainingQuantityBefore = qtyBefore,
                    remainingQuantityAfter = qtyAfter,
                    remainingAcquisitionCostBefore = costBefore,
                    remainingAcquisitionCostAfter = costAfter
                )
            )
            remainingNeeded -= qtyToAllocate
        }

        if (remainingNeeded != 0) {
            return DomainResult.Failure(
                code = ErrorCode.INSUFFICIENT_STOCK,
                safeMessage = "Stok item inventori tidak mencukupi.",
                retryable = false
            )
        }

        return DomainResult.Success(
            FifoAllocationPlan(
                totalQuantity = requestedQuantity,
                totalCostAmountIdr = totalCostBig.longValueExact(),
                slices = slices
            )
        )
    }

    fun deriveConsumptionLedgerIdempotencyKey(normalizedOperationKey: String): String {
        val digest = sha256Hex(normalizedOperationKey.toByteArray(StandardCharsets.UTF_8))
        return "consume:$digest"
    }

    fun computePayloadHash(normalized: NormalizedConsumeStockInput): String {
        val sb = StringBuilder()
        appendField(sb, "v1")
        appendField(sb, normalized.inventoryItemId)
        appendField(sb, normalized.quantity.toString())
        appendField(sb, normalized.unitType.name)
        appendField(sb, normalized.movementType.name)
        appendField(sb, normalized.referenceType)
        appendField(sb, normalized.referenceId)
        appendField(sb, normalized.occurredAtEpochMillis.toString())
        appendOptionalField(sb, normalized.reasonCategory)
        appendOptionalField(sb, normalized.reason)
        return sha256Hex(sb.toString().toByteArray(StandardCharsets.UTF_8))
    }

    private fun appendField(sb: StringBuilder, value: String) {
        sb.append(value.length).append(':').append(value).append(';')
    }

    private fun appendOptionalField(sb: StringBuilder, value: String?) {
        if (value == null) {
            sb.append("N;")
        } else {
            sb.append('S').append(value.length).append(':').append(value).append(';')
        }
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val hex = CharArray(digest.size * 2)
        val alphabet = "0123456789abcdef"
        for (i in digest.indices) {
            val v = digest[i].toInt() and 0xFF
            hex[i * 2] = alphabet[v ushr 4]
            hex[i * 2 + 1] = alphabet[v and 0x0F]
        }
        return String(hex)
    }
}

fun validateAndNormalizeConsumeStockInput(
    input: ConsumeStockInput
): DomainResult<NormalizedConsumeStockInput> {
    val fieldErrors = mutableMapOf<String, FieldValidationCode>()

    val cleanIdempotencyKey = input.idempotencyKey.trim()
    if (cleanIdempotencyKey.isEmpty()) {
        fieldErrors["idempotency_key"] = FieldValidationCode.REQUIRED
    }
    val cleanItemId = input.inventoryItemId.trim()
    if (cleanItemId.isEmpty()) {
        fieldErrors["inventory_item_id"] = FieldValidationCode.REQUIRED
    }
    if (input.quantity <= 0) {
        fieldErrors["quantity"] = FieldValidationCode.MUST_BE_POSITIVE
    }
    val cleanReferenceType = input.referenceType.trim()
    if (cleanReferenceType.isEmpty()) {
        fieldErrors["reference_type"] = FieldValidationCode.REQUIRED
    }
    val cleanReferenceId = input.referenceId.trim()
    if (cleanReferenceId.isEmpty()) {
        fieldErrors["reference_id"] = FieldValidationCode.REQUIRED
    }
    if (input.occurredAtEpochMillis <= 0L) {
        fieldErrors["occurred_at"] = FieldValidationCode.MUST_BE_POSITIVE
    }

    if (fieldErrors.isNotEmpty()) {
        val code = if (
            fieldErrors.values.any { it == FieldValidationCode.REQUIRED } &&
            fieldErrors.size == 1
        ) {
            ErrorCode.FIELD_REQUIRED
        } else {
            ErrorCode.VALIDATION_ERROR
        }
        return DomainResult.Failure(
            code = code,
            safeMessage = "Permintaan konsumsi stok belum lengkap atau tidak valid.",
            fieldErrors = fieldErrors,
            retryable = false
        )
    }

    return DomainResult.Success(
        NormalizedConsumeStockInput(
            idempotencyKey = cleanIdempotencyKey,
            inventoryItemId = cleanItemId,
            quantity = input.quantity,
            unitType = input.unitType,
            movementType = input.movementType,
            referenceType = cleanReferenceType,
            referenceId = cleanReferenceId,
            occurredAtEpochMillis = input.occurredAtEpochMillis,
            reasonCategory = input.reasonCategory?.trim()?.ifEmpty { null },
            reason = input.reason?.trim()?.ifEmpty { null }
        )
    )
}
