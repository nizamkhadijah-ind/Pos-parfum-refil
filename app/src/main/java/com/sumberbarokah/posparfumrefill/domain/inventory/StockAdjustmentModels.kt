package com.sumberbarokah.posparfumrefill.domain.inventory

import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/**
 * Arah penyesuaian stok (`stock_adjustment.adjustment_direction`).
 */
enum class StockAdjustmentDirection {
    IN,
    OUT
}

/**
 * Kategori penyebab penyesuaian stok (`stock_adjustment.reason_category`).
 * - `DAMAGED`, `LOST`, `EXPIRED`: hanya boleh `OUT`.
 * - `RECORDING_ERROR`, `OTHER`: boleh `IN` atau `OUT`.
 */
enum class StockAdjustmentCategory {
    DAMAGED,
    LOST,
    EXPIRED,
    RECORDING_ERROR,
    OTHER;

    fun supportsDirection(direction: StockAdjustmentDirection): Boolean = when (this) {
        DAMAGED, LOST, EXPIRED -> direction == StockAdjustmentDirection.OUT
        RECORDING_ERROR, OTHER -> true
    }
}

/**
 * Input penyesuaian stok OWNER (T06 Stock Adjustment Core).
 * - Untuk `IN`, `acquisitionCostTotal` wajib diisi dan bernilai `> 0` (Rupiah integer).
 * - Untuk `OUT`, biaya diambil otomatis via alokasi FIFO dan `acquisitionCostTotal` harus `null` atau `0`.
 * - `ownerPin` diredaksi pada `toString()` dan disalin defensif sebelum verifikasi.
 */
data class CreateStockAdjustmentInput(
    val idempotencyKey: String,
    val inventoryItemId: String,
    val unitType: UnitType,
    val direction: StockAdjustmentDirection,
    val quantity: Int,
    val reasonCategory: StockAdjustmentCategory,
    val reasonDetail: String,
    val acquisitionCostTotal: Long? = null,
    val expiryDateEpochMillis: Long? = null,
    val occurredAtEpochMillis: Long,
    val ownerPin: CharArray
) {
    fun ownerPinCharsCopy(): CharArray = ownerPin.copyOf()

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CreateStockAdjustmentInput) return false
        return idempotencyKey == other.idempotencyKey &&
            inventoryItemId == other.inventoryItemId &&
            unitType == other.unitType &&
            direction == other.direction &&
            quantity == other.quantity &&
            reasonCategory == other.reasonCategory &&
            reasonDetail == other.reasonDetail &&
            acquisitionCostTotal == other.acquisitionCostTotal &&
            expiryDateEpochMillis == other.expiryDateEpochMillis &&
            occurredAtEpochMillis == other.occurredAtEpochMillis &&
            ownerPin.contentEquals(other.ownerPin)
    }

    override fun hashCode(): Int {
        var result = idempotencyKey.hashCode()
        result = 31 * result + inventoryItemId.hashCode()
        result = 31 * result + unitType.hashCode()
        result = 31 * result + direction.hashCode()
        result = 31 * result + quantity
        result = 31 * result + reasonCategory.hashCode()
        result = 31 * result + reasonDetail.hashCode()
        result = 31 * result + (acquisitionCostTotal?.hashCode() ?: 0)
        result = 31 * result + (expiryDateEpochMillis?.hashCode() ?: 0)
        result = 31 * result + occurredAtEpochMillis.hashCode()
        result = 31 * result + ownerPin.contentHashCode()
        return result
    }

    override fun toString(): String =
        "CreateStockAdjustmentInput(idempotencyKey=$idempotencyKey, inventoryItemId=$inventoryItemId, " +
            "unitType=$unitType, direction=$direction, quantity=$quantity, " +
            "reasonCategory=$reasonCategory, acquisitionCostTotal=$acquisitionCostTotal, " +
            "occurredAtEpochMillis=$occurredAtEpochMillis, ownerPin=[REDACTED])"
}

data class NormalizedCreateStockAdjustmentInput(
    val idempotencyKey: String,
    val inventoryItemId: String,
    val unitType: UnitType,
    val direction: StockAdjustmentDirection,
    val quantity: Int,
    val reasonCategory: StockAdjustmentCategory,
    val reasonDetail: String,
    val acquisitionCostTotal: Long,
    val expiryDateEpochMillis: Long?,
    val occurredAtEpochMillis: Long
)

data class StockAdjustmentRecord(
    val id: String,
    val tenantId: TenantId,
    val inventoryItemId: InventoryItemId,
    val batchId: String?,
    val direction: StockAdjustmentDirection,
    val quantity: Int,
    val reasonCategory: StockAdjustmentCategory,
    val reasonDetail: String,
    val acquisitionCostTotal: Long,
    val approvedBy: UserId,
    val createdBy: UserId,
    val createdAtEpochMillis: Long,
    val ledgerId: String
)

data class CreateStockAdjustmentResult(
    val adjustment: StockAdjustmentRecord,
    val ledger: InventoryLedgerRecord,
    val createdBatch: InventoryBatchRecord?,
    val allocations: List<StockBatchAllocationRecord>,
    val totalAllocatedCostIdr: Long?,
    val stockBalanceBefore: Long,
    val stockBalanceAfter: Long,
    val isIdempotentReplay: Boolean = false
)

data class StockAdjustmentHistoryItem(
    val adjustment: StockAdjustmentRecord,
    val ledger: InventoryLedgerRecord,
    val createdBatch: InventoryBatchRecord?,
    val allocations: List<StockBatchAllocationRecord>,
    val totalAllocatedCostIdr: Long
)

data class StockAdjustmentHistoryResult(
    val inventoryItemId: InventoryItemId?,
    val adjustments: List<StockAdjustmentHistoryItem>
)

interface StockAdjustmentRepository {
    suspend fun createStockAdjustment(
        actorSession: SessionContext,
        input: CreateStockAdjustmentInput
    ): DomainResult<CreateStockAdjustmentResult>

    suspend fun getStockAdjustmentHistory(
        actorSession: SessionContext,
        inventoryItemId: String? = null
    ): DomainResult<StockAdjustmentHistoryResult>
}

object StockAdjustmentCalculator {

    fun validateAndNormalizeCreateInput(
        input: CreateStockAdjustmentInput
    ): DomainResult<NormalizedCreateStockAdjustmentInput> {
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

        val cleanReasonDetail = input.reasonDetail.trim()
        if (cleanReasonDetail.isEmpty()) {
            fieldErrors["reason_detail"] = FieldValidationCode.REQUIRED
        }

        if (input.occurredAtEpochMillis <= 0L) {
            fieldErrors["occurred_at"] = FieldValidationCode.MUST_BE_POSITIVE
        }

        if (!input.reasonCategory.supportsDirection(input.direction)) {
            fieldErrors["direction"] = FieldValidationCode.OUT_OF_RANGE
            fieldErrors["reason_category"] = FieldValidationCode.OUT_OF_RANGE
        }

        val normalizedCost: Long = when (input.direction) {
            StockAdjustmentDirection.IN -> {
                val rawCost = input.acquisitionCostTotal
                if (rawCost == null) {
                    fieldErrors["acquisition_cost_total"] = FieldValidationCode.REQUIRED
                    0L
                } else if (rawCost <= 0L) {
                    fieldErrors["acquisition_cost_total"] = FieldValidationCode.MUST_BE_POSITIVE
                    0L
                } else {
                    rawCost
                }
            }

            StockAdjustmentDirection.OUT -> {
                val rawCost = input.acquisitionCostTotal
                if (rawCost != null && rawCost != 0L) {
                    fieldErrors["acquisition_cost_total"] = FieldValidationCode.OUT_OF_RANGE
                }
                if (input.expiryDateEpochMillis != null) {
                    fieldErrors["expiry_date"] = FieldValidationCode.OUT_OF_RANGE
                }
                0L
            }
        }

        if (input.direction == StockAdjustmentDirection.IN &&
            input.expiryDateEpochMillis != null &&
            input.expiryDateEpochMillis <= 0L
        ) {
            fieldErrors["expiry_date"] = FieldValidationCode.MUST_BE_POSITIVE
        }

        if (fieldErrors.isNotEmpty()) {
            val code = if (
                fieldErrors.values.all { it == FieldValidationCode.REQUIRED }
            ) {
                ErrorCode.FIELD_REQUIRED
            } else {
                ErrorCode.VALIDATION_ERROR
            }
            val safeMessage = when {
                !input.reasonCategory.supportsDirection(input.direction) ->
                    "Kategori ${input.reasonCategory.name} hanya diperbolehkan untuk penyesuaian stok keluar (OUT)."
                input.direction == StockAdjustmentDirection.IN &&
                    (input.acquisitionCostTotal == null || input.acquisitionCostTotal <= 0L) ->
                    "Penyesuaian stok masuk (IN) wajib menyertakan total nilai modal Rupiah lebih besar dari 0."
                input.direction == StockAdjustmentDirection.OUT &&
                    input.acquisitionCostTotal != null && input.acquisitionCostTotal != 0L ->
                    "Penyesuaian stok keluar (OUT) memakai alokasi FIFO dan tidak menerima nilai modal masuk."
                else ->
                    "Permintaan penyesuaian stok belum lengkap atau tidak valid."
            }
            return DomainResult.Failure(
                code = code,
                safeMessage = safeMessage,
                fieldErrors = fieldErrors,
                retryable = false
            )
        }

        if (input.direction == StockAdjustmentDirection.IN) {
            val unitCostCheck = PurchaseCostAllocator.computeUnitCostScaled(
                acquisitionCostTotal = normalizedCost,
                initialQuantity = input.quantity,
                fieldPrefix = "adjustment"
            )
            if (unitCostCheck is DomainResult.Failure) {
                return unitCostCheck
            }
        }

        return DomainResult.Success(
            NormalizedCreateStockAdjustmentInput(
                idempotencyKey = cleanIdempotencyKey,
                inventoryItemId = cleanItemId,
                unitType = input.unitType,
                direction = input.direction,
                quantity = input.quantity,
                reasonCategory = input.reasonCategory,
                reasonDetail = cleanReasonDetail,
                acquisitionCostTotal = normalizedCost,
                expiryDateEpochMillis = input.expiryDateEpochMillis,
                occurredAtEpochMillis = input.occurredAtEpochMillis
            )
        )
    }

    fun computeIdempotencyKeyHash(normalizedKey: String): String =
        sha256Hex(normalizedKey.toByteArray(StandardCharsets.UTF_8))

    fun deriveLedgerIdempotencyKey(normalizedKey: String): String =
        "sadj:${computeIdempotencyKeyHash(normalizedKey)}"

    fun computePayloadHash(normalized: NormalizedCreateStockAdjustmentInput): String {
        val sb = StringBuilder()
        appendField(sb, "v1")
        appendField(sb, normalized.inventoryItemId)
        appendField(sb, normalized.unitType.name)
        appendField(sb, normalized.direction.name)
        appendField(sb, normalized.quantity.toString())
        appendField(sb, normalized.reasonCategory.name)
        appendField(sb, normalized.reasonDetail)
        appendField(sb, normalized.acquisitionCostTotal.toString())
        appendOptionalField(sb, normalized.expiryDateEpochMillis?.toString())
        appendField(sb, normalized.occurredAtEpochMillis.toString())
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
