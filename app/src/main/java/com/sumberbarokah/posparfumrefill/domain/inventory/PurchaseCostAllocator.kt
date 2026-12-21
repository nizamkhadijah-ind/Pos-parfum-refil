package com.sumberbarokah.posparfumrefill.domain.inventory

import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import java.math.BigInteger
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/**
 * Kalkulator aritmetika integer murni (tanpa Float/Double) untuk alokasi biaya tambahan pembelian,
 * unit_cost_scaled, dan hash payload idempotensi deterministik.
 * Menggunakan BigInteger untuk perhitungan intermediate agar bebas overflow.
 */
object PurchaseCostAllocator {

    private val MAX_LONG: BigInteger = BigInteger.valueOf(Long.MAX_VALUE)
    private val COST_SCALE_BIG: BigInteger = BigInteger.valueOf(InventoryCostConstants.COST_SCALE)

    /**
     * Alokasi `additionalCost` secara proporsional terhadap `linePurchasePrices` menggunakan
     * metode Largest Remainder (Hamilton) dengan tie-break indeks baris input ASC.
     *
     * Invarian:
     * - Jika `totalPurchasePrice == 0` dan `additionalCost > 0`, operasi ditolak (tidak dibagi rata).
     * - Jumlah seluruh hasil alokasi dijamin tepat sama dengan `additionalCost`.
     * - Setiap `linePurchasePrices[i] + allocated[i]` dijamin tidak melebihi `Long.MAX_VALUE`.
     */
    fun allocateAdditionalCost(
        additionalCost: Long,
        linePurchasePrices: List<Long>
    ): DomainResult<List<Long>> {
        if (additionalCost < 0L) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Biaya tambahan tidak boleh bernilai negatif.",
                fieldErrors = mapOf("additional_cost" to FieldValidationCode.NEGATIVE_NOT_ALLOWED),
                retryable = false
            )
        }
        if (linePurchasePrices.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Minimal satu baris pembelian wajib diisi.",
                fieldErrors = mapOf("lines" to FieldValidationCode.REQUIRED),
                retryable = false
            )
        }

        val fieldErrors = mutableMapOf<String, FieldValidationCode>()
        var totalPurchasePrice = BigInteger.ZERO
        linePurchasePrices.forEachIndexed { index, price ->
            if (price < 0L) {
                fieldErrors["lines[$index].purchase_price_total"] = FieldValidationCode.NEGATIVE_NOT_ALLOWED
            } else {
                totalPurchasePrice = totalPurchasePrice.add(BigInteger.valueOf(price))
            }
        }
        if (fieldErrors.isNotEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Harga beli baris tidak boleh bernilai negatif.",
                fieldErrors = fieldErrors,
                retryable = false
            )
        }

        if (totalPurchasePrice > MAX_LONG) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Total harga pembelian melebihi batas maksimum sistem.",
                fieldErrors = mapOf("lines" to FieldValidationCode.OUT_OF_RANGE),
                retryable = false
            )
        }

        if (additionalCost == 0L) {
            return DomainResult.Success(List(linePurchasePrices.size) { 0L })
        }

        if (totalPurchasePrice == BigInteger.ZERO) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Biaya tambahan tidak dapat dialokasikan karena total harga pembelian bernilai 0.",
                fieldErrors = mapOf("additional_cost" to FieldValidationCode.OUT_OF_RANGE),
                retryable = false
            )
        }

        val additionalCostBig = BigInteger.valueOf(additionalCost)
        val working = linePurchasePrices.mapIndexed { index, price ->
            val numerator = additionalCostBig.multiply(BigInteger.valueOf(price))
            val floorShare = numerator.divide(totalPurchasePrice)
            val remainder = numerator.remainder(totalPurchasePrice)
            WorkingShare(
                inputIndex = index,
                floorShare = floorShare,
                remainder = remainder,
                finalShare = floorShare
            )
        }

        val floorSum = working.fold(BigInteger.ZERO) { acc, item -> acc.add(item.floorShare) }
        var remainingToDistribute = additionalCostBig.subtract(floorSum).longValueExact()

        if (remainingToDistribute > 0L) {
            val priorityIndices = working.indices.sortedWith(
                compareByDescending<Int> { working[it].remainder }
                    .thenBy { working[it].inputIndex }
            )
            for (index in priorityIndices) {
                if (remainingToDistribute <= 0L) break
                working[index].finalShare = working[index].finalShare.add(BigInteger.ONE)
                remainingToDistribute -= 1L
            }
        }

        val allocated = ArrayList<Long>(working.size)
        for (item in working) {
            val shareLong = item.finalShare.longValueExact()
            val totalLineCost = BigInteger.valueOf(linePurchasePrices[item.inputIndex]).add(item.finalShare)
            if (totalLineCost > MAX_LONG) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Total biaya perolehan baris melebihi batas maksimum sistem.",
                    fieldErrors = mapOf("lines[${item.inputIndex}].purchase_price_total" to FieldValidationCode.OUT_OF_RANGE),
                    retryable = false
                )
            }
            allocated.add(shareLong)
        }

        return DomainResult.Success(allocated)
    }

    /**
     * Menghitung `unit_cost_scaled = floor(acquisition_cost_total * COST_SCALE / initial_quantity)`
     * dalam satuan mikro-Rupiah per satuan dasar menggunakan BigInteger tanpa Float/Double.
     * Sisa pembagian tetap berada pada `acquisition_cost_total` batch.
     */
    fun computeUnitCostScaled(
        acquisitionCostTotal: Long,
        initialQuantity: Int,
        fieldPrefix: String = "lines"
    ): DomainResult<Long> {
        if (initialQuantity <= 0) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Kuantitas pembelian harus lebih dari 0.",
                fieldErrors = mapOf("$fieldPrefix.quantity" to FieldValidationCode.MUST_BE_POSITIVE),
                retryable = false
            )
        }
        if (acquisitionCostTotal < 0L) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Biaya perolehan tidak boleh bernilai negatif.",
                fieldErrors = mapOf("$fieldPrefix.purchase_price_total" to FieldValidationCode.NEGATIVE_NOT_ALLOWED),
                retryable = false
            )
        }
        val scaled = BigInteger.valueOf(acquisitionCostTotal)
            .multiply(COST_SCALE_BIG)
            .divide(BigInteger.valueOf(initialQuantity.toLong()))

        if (scaled > MAX_LONG) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Biaya satuan berskala melebihi batas maksimum sistem.",
                fieldErrors = mapOf("$fieldPrefix.purchase_price_total" to FieldValidationCode.OUT_OF_RANGE),
                retryable = false
            )
        }
        return DomainResult.Success(scaled.longValueExact())
    }

    /**
     * Membangun `idempotency_key` ledger deterministik per baris pembelian.
     * Menggunakan digest SHA-256 atas kunci operasi agar panjang tetap aman dan bebas kolisi delimiter.
     */
    fun deriveLineLedgerIdempotencyKey(normalizedOperationKey: String, lineIndex: Int): String {
        val keyHash = sha256Hex(normalizedOperationKey.toByteArray(StandardCharsets.UTF_8))
        return "purchase:$keyHash:line:$lineIndex"
    }

    /**
     * Membangun nomor pembelian deterministik bila caller tidak menyuplai nomor eksplisit.
     */
    fun deriveDefaultPurchaseNumber(normalizedOperationKey: String): String {
        val keyHash = sha256Hex(normalizedOperationKey.toByteArray(StandardCharsets.UTF_8))
        return "PO-${keyHash.take(12).uppercase()}"
    }

    /**
     * Menghitung SHA-256 kanonis dari input pembelian yang telah dinormalisasi
     * menggunakan panjang-prefiks untuk mencegah kolisi pemisah antarfield.
     */
    fun computePayloadHash(normalized: NormalizedPurchaseInput): String {
        val sb = StringBuilder()
        appendField(sb, "v1")
        appendOptionalField(sb, normalized.purchaseNumber)
        appendOptionalField(sb, normalized.supplierId)
        appendOptionalField(sb, normalized.supplierNameSnapshot)
        appendField(sb, normalized.purchaseAtEpochMillis.toString())
        appendField(sb, normalized.additionalCost.toString())
        appendOptionalField(sb, normalized.notes)
        appendField(sb, normalized.lines.size.toString())
        normalized.lines.forEachIndexed { index, line ->
            appendField(sb, index.toString())
            appendField(sb, line.inventoryItemId)
            appendField(sb, line.quantity.toString())
            appendField(sb, line.unitType.name)
            appendField(sb, line.purchasePriceTotal.toString())
            appendOptionalField(sb, line.expiryDateEpochMillis?.toString())
        }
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

    private class WorkingShare(
        val inputIndex: Int,
        val floorShare: BigInteger,
        val remainder: BigInteger,
        var finalShare: BigInteger
    )
}

/**
 * Representasi input pembelian yang sudah dinormalisasi untuk validasi dan hash idempotensi.
 */
data class NormalizedPurchaseInput(
    val idempotencyKey: String,
    val purchaseNumber: String?,
    val supplierId: String?,
    val supplierNameSnapshot: String?,
    val purchaseAtEpochMillis: Long,
    val additionalCost: Long,
    val notes: String?,
    val lines: List<NormalizedPurchaseLineInput>
)

data class NormalizedPurchaseLineInput(
    val inventoryItemId: String,
    val quantity: Int,
    val unitType: com.sumberbarokah.posparfumrefill.domain.model.UnitType,
    val purchasePriceTotal: Long,
    val expiryDateEpochMillis: Long?
)

/**
 * Normalisasi dan validasi bentuk input pembelian sebelum akses database.
 */
fun validateAndNormalizePurchaseInput(input: RecordPurchaseInput): DomainResult<NormalizedPurchaseInput> {
    val fieldErrors = mutableMapOf<String, FieldValidationCode>()

    val cleanIdempotencyKey = input.idempotencyKey.trim()
    if (cleanIdempotencyKey.isEmpty()) {
        fieldErrors["idempotency_key"] = FieldValidationCode.REQUIRED
    }
    if (input.purchaseAtEpochMillis <= 0L) {
        fieldErrors["purchase_at"] = FieldValidationCode.MUST_BE_POSITIVE
    }
    if (input.additionalCost < 0L) {
        fieldErrors["additional_cost"] = FieldValidationCode.NEGATIVE_NOT_ALLOWED
    }
    if (input.lines.isEmpty()) {
        fieldErrors["lines"] = FieldValidationCode.REQUIRED
    }

    val normalizedLines = ArrayList<NormalizedPurchaseLineInput>(input.lines.size)
    input.lines.forEachIndexed { index, line ->
        val cleanItemId = line.inventoryItemId.trim()
        if (cleanItemId.isEmpty()) {
            fieldErrors["lines[$index].inventory_item_id"] = FieldValidationCode.REQUIRED
        }
        if (line.quantity <= 0) {
            fieldErrors["lines[$index].quantity"] = FieldValidationCode.MUST_BE_POSITIVE
        }
        if (line.purchasePriceTotal < 0L) {
            fieldErrors["lines[$index].purchase_price_total"] = FieldValidationCode.NEGATIVE_NOT_ALLOWED
        }
        if (line.expiryDateEpochMillis != null && line.expiryDateEpochMillis <= 0L) {
            fieldErrors["lines[$index].expiry_date"] = FieldValidationCode.MUST_BE_POSITIVE
        }
        normalizedLines.add(
            NormalizedPurchaseLineInput(
                inventoryItemId = cleanItemId,
                quantity = line.quantity,
                unitType = line.unitType,
                purchasePriceTotal = line.purchasePriceTotal,
                expiryDateEpochMillis = line.expiryDateEpochMillis
            )
        )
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
            safeMessage = "Data pembelian belum lengkap atau tidak valid.",
            fieldErrors = fieldErrors,
            retryable = false
        )
    }

    val allocationCheck = PurchaseCostAllocator.allocateAdditionalCost(
        additionalCost = input.additionalCost,
        linePurchasePrices = normalizedLines.map { it.purchasePriceTotal }
    )
    if (allocationCheck is DomainResult.Failure) return allocationCheck
    val allocatedCosts = (allocationCheck as DomainResult.Success).data

    normalizedLines.forEachIndexed { index, line ->
        val acquisitionCostTotal = Math.addExact(line.purchasePriceTotal, allocatedCosts[index])
        val unitCostCheck = PurchaseCostAllocator.computeUnitCostScaled(
            acquisitionCostTotal = acquisitionCostTotal,
            initialQuantity = line.quantity,
            fieldPrefix = "lines[$index]"
        )
        if (unitCostCheck is DomainResult.Failure) return unitCostCheck
    }

    return DomainResult.Success(
        NormalizedPurchaseInput(
            idempotencyKey = cleanIdempotencyKey,
            purchaseNumber = input.purchaseNumber?.trim()?.ifEmpty { null },
            supplierId = input.supplierId?.trim()?.ifEmpty { null },
            supplierNameSnapshot = input.supplierNameSnapshot?.trim()?.ifEmpty { null },
            purchaseAtEpochMillis = input.purchaseAtEpochMillis,
            additionalCost = input.additionalCost,
            notes = input.notes?.trim()?.ifEmpty { null },
            lines = normalizedLines
        )
    )
}
