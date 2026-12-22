package com.sumberbarokah.posparfumrefill.domain.refund

import com.sumberbarokah.posparfumrefill.domain.checkout.SaleTransactionStatus
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentMethod
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import java.math.BigInteger

data class OriginalSaleLineSnapshot(
    val saleLineId: String,
    val lineOrder: Int,
    val itemType: SaleItemType,
    val itemNameSnapshot: String,
    val quantity: Int,
    val subtotal: Long,
    val discountAllocated: Long,
    val netTotal: Long
)

data class PriorRefundLineAggregate(
    val saleLineId: String,
    val refundedQuantity: Int,
    val refundedDiscount: Long,
    val refundedAmount: Long,
    val restockedQuantity: Int
)

data class ComputedRefundLine(
    val saleLineId: String,
    val itemNameSnapshot: String,
    val itemType: SaleItemType,
    val quantity: Int,
    val allocatedDiscountRefund: Long,
    val refundAmount: Long,
    val restockApproved: Boolean,
    val restockQuantity: Int
)

data class ComputedRefundPlan(
    val lines: List<ComputedRefundLine>,
    val totalAmount: Long,
    val hasCashRefund: Boolean,
    val updatedTransactionStatus: SaleTransactionStatus
)

/**
 * Kalkulator murni & deterministik (integer Rupiah via BigInteger, tanpa Float/Double) untuk Refund T11.
 *
 * Prinsip keras:
 * - Nominal refund selalu dihitung dari snapshot `sale_line` (`subtotal`, `discount_allocated`, `net_total`).
 * - Pembulatan pecahan Rupiah mengikuti PRD 5.4: half-up (>= 0.5 dibulatkan ke atas).
 * - Refund unit terakhir pada baris selalu menyerap seluruh sisa diskon & nilai bersih agar kumulatif tepat sama.
 * - Barang fisik (BOTTLE, PERFUME_BAG, ACCESSORY) hanya boleh restock jika disetujui OWNER dan tidak melebihi batas.
 * - Bahan refill (REFILL, PURE_SEED) tidak pernah diizinkan restock otomatis.
 */
object RefundCalculator {

    fun isPhysicalReturnable(itemType: SaleItemType): Boolean =
        itemType in RefundConstants.RETURNABLE_PHYSICAL_ITEM_TYPES

    /**
     * Pembagian integer round-half-up (numerator >= 0, denominator > 0).
     */
    fun roundHalfUpDiv(numerator: Long, denominator: Int): Long {
        require(numerator >= 0L) { "numerator must be non-negative" }
        require(denominator > 0) { "denominator must be positive" }
        val num = BigInteger.valueOf(numerator)
        val den = BigInteger.valueOf(denominator.toLong())
        val (quotient, remainder) = num.divideAndRemainder(den)
        val twiceRemainder = remainder.shiftLeft(1)
        val rounded = if (twiceRemainder >= den) quotient.add(BigInteger.ONE) else quotient
        return rounded.longValueExact()
    }

    /**
     * Hitung nominal refund dan alokasi diskon untuk satu baris item berdasarkan sisa snapshot.
     */
    fun computeLineRefund(
        snapshot: OriginalSaleLineSnapshot,
        prior: PriorRefundLineAggregate?,
        requestedQuantity: Int
    ): DomainResult<Pair<Long, Long>> {
        val alreadyQty = prior?.refundedQuantity ?: 0
        val alreadyDisc = prior?.refundedDiscount ?: 0L
        val alreadyNet = prior?.refundedAmount ?: 0L

        val remainingQty = snapshot.quantity - alreadyQty
        val remainingDisc = (snapshot.discountAllocated - alreadyDisc).coerceAtLeast(0L)
        val remainingNet = (snapshot.netTotal - alreadyNet).coerceAtLeast(0L)

        if (remainingQty <= 0) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Item '${snapshot.itemNameSnapshot}' sudah direfund seluruhnya.",
                fieldErrors = mapOf("lines.${snapshot.saleLineId}.quantity" to FieldValidationCode.OUT_OF_RANGE)
            )
        }
        if (requestedQuantity <= 0) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Kuantitas refund untuk '${snapshot.itemNameSnapshot}' harus lebih besar dari 0.",
                fieldErrors = mapOf("lines.${snapshot.saleLineId}.quantity" to FieldValidationCode.MUST_BE_POSITIVE)
            )
        }
        if (requestedQuantity > remainingQty) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Kuantitas refund '${snapshot.itemNameSnapshot}' ($requestedQuantity) melebihi sisa yang dapat direfund ($remainingQty).",
                fieldErrors = mapOf("lines.${snapshot.saleLineId}.quantity" to FieldValidationCode.OUT_OF_RANGE)
            )
        }

        if (requestedQuantity == remainingQty) {
            return DomainResult.Success(remainingDisc to remainingNet)
        }

        val discShare = try {
            val product = BigInteger.valueOf(remainingDisc).multiply(BigInteger.valueOf(requestedQuantity.toLong()))
            val den = BigInteger.valueOf(remainingQty.toLong())
            val (q, r) = product.divideAndRemainder(den)
            if (r.shiftLeft(1) >= den) q.add(BigInteger.ONE).longValueExact() else q.longValueExact()
        } catch (_: ArithmeticException) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Perhitungan diskon refund melebihi batas integer."
            )
        }

        val netShare = try {
            val product = BigInteger.valueOf(remainingNet).multiply(BigInteger.valueOf(requestedQuantity.toLong()))
            val den = BigInteger.valueOf(remainingQty.toLong())
            val (q, r) = product.divideAndRemainder(den)
            if (r.shiftLeft(1) >= den) q.add(BigInteger.ONE).longValueExact() else q.longValueExact()
        } catch (_: ArithmeticException) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Perhitungan nilai refund melebihi batas integer."
            )
        }

        return DomainResult.Success(
            discShare.coerceIn(0L, remainingDisc) to netShare.coerceIn(0L, remainingNet)
        )
    }

    /**
     * Hitung dan validasi seluruh rencana refund (item, kuantitas, restock, pembayaran, batas kumulatif).
     */
    fun planRefund(
        input: CreateRefundInput,
        originalLines: List<OriginalSaleLineSnapshot>,
        priorByLineId: Map<String, PriorRefundLineAggregate>,
        totalOriginalPaid: Long,
        totalAlreadyRefunded: Long
    ): DomainResult<ComputedRefundPlan> {
        if (input.reason.trim().isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Alasan refund wajib diisi.",
                fieldErrors = mapOf("reason" to FieldValidationCode.REQUIRED)
            )
        }
        if (input.idempotencyKey.trim().isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Idempotency key refund wajib tersedia.",
                fieldErrors = mapOf("idempotencyKey" to FieldValidationCode.REQUIRED)
            )
        }

        val lineById = originalLines.associateBy { it.saleLineId }
        val effectiveLineInputs: List<RefundLineInput> = when (input.mode) {
            RefundMode.FULL -> {
                val inputBySaleLine = input.lines.associateBy { it.saleLineId.trim() }
                // Validasi tidak ada saleLineId asing
                for (req in input.lines) {
                    if (req.saleLineId.trim() !in lineById) {
                        return DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Baris transaksi '${req.saleLineId}' tidak ditemukan pada transaksi asal."
                        )
                    }
                }
                originalLines.sortedBy { it.lineOrder }.mapNotNull { orig ->
                    val priorQty = priorByLineId[orig.saleLineId]?.refundedQuantity ?: 0
                    val remQty = orig.quantity - priorQty
                    if (remQty <= 0) return@mapNotNull null
                    val overrideRestock = inputBySaleLine[orig.saleLineId]
                    val restockApproved = overrideRestock?.restockApproved ?: false
                    val restockQty = if (restockApproved) {
                        overrideRestock?.restockQuantity?.takeIf { it > 0 } ?: remQty
                    } else {
                        0
                    }
                    RefundLineInput(
                        saleLineId = orig.saleLineId,
                        quantity = remQty,
                        restockApproved = restockApproved,
                        restockQuantity = restockQty
                    )
                }
            }
            RefundMode.PARTIAL -> input.lines
        }

        if (effectiveLineInputs.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Pilih minimal satu item yang masih memiliki sisa kuantitas untuk direfund.",
                fieldErrors = mapOf("lines" to FieldValidationCode.REQUIRED)
            )
        }

        // Cegah duplikasi saleLineId dalam satu refund
        val seenLineIds = mutableSetOf<String>()
        val computedLines = ArrayList<ComputedRefundLine>(effectiveLineInputs.size)
        var totalRefundAmount = 0L

        for (lineReq in effectiveLineInputs) {
            val cleanLineId = lineReq.saleLineId.trim()
            if (!seenLineIds.add(cleanLineId)) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Baris transaksi duplikat dalam satu permintaan refund tidak diperbolehkan."
                )
            }
            val snapshot = lineById[cleanLineId]
                ?: return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Baris transaksi tidak ditemukan pada transaksi asal."
                )
            val prior = priorByLineId[cleanLineId]
            val lineAmtRes = computeLineRefund(snapshot, prior, lineReq.quantity)
            if (lineAmtRes is DomainResult.Failure) return lineAmtRes
            val (discRefund, netRefund) = (lineAmtRes as DomainResult.Success).data

            // Validasi aturan pengembalian stok fisik
            if (lineReq.restockQuantity < 0) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Jumlah restock tidak boleh negatif.",
                    fieldErrors = mapOf("lines.$cleanLineId.restockQuantity" to FieldValidationCode.NEGATIVE_NOT_ALLOWED)
                )
            }
            val effectiveRestockApproved = lineReq.restockApproved && lineReq.restockQuantity > 0
            if (lineReq.restockApproved && lineReq.restockQuantity <= 0) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Isi jumlah barang fisik yang layak jual untuk '${snapshot.itemNameSnapshot}' (minimal 1).",
                    fieldErrors = mapOf("lines.$cleanLineId.restockQuantity" to FieldValidationCode.MUST_BE_POSITIVE)
                )
            }
            if (!lineReq.restockApproved && lineReq.restockQuantity > 0) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Centang pernyataan barang fisik diterima & layak jual untuk '${snapshot.itemNameSnapshot}' sebelum mengembalikan stok."
                )
            }
            if (effectiveRestockApproved) {
                if (!isPhysicalReturnable(snapshot.itemType)) {
                    return DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Bahan refill/bibit murni ('${snapshot.itemNameSnapshot}') tidak dapat dikembalikan ke stok secara otomatis."
                    )
                }
                if (lineReq.restockQuantity > lineReq.quantity) {
                    return DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Jumlah restock '${snapshot.itemNameSnapshot}' (${lineReq.restockQuantity}) tidak boleh melebihi kuantitas refund (${lineReq.quantity})."
                    )
                }
                val alreadyRestocked = prior?.restockedQuantity ?: 0
                if (alreadyRestocked + lineReq.restockQuantity > snapshot.quantity) {
                    return DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Pengembalian stok '${snapshot.itemNameSnapshot}' melebihi jumlah asal transaksi (mencegah restock ganda)."
                    )
                }
            }

            totalRefundAmount = try {
                Math.addExact(totalRefundAmount, netRefund)
            } catch (_: ArithmeticException) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Total nilai refund melebihi batas perhitungan integer."
                )
            }

            computedLines += ComputedRefundLine(
                saleLineId = cleanLineId,
                itemNameSnapshot = snapshot.itemNameSnapshot,
                itemType = snapshot.itemType,
                quantity = lineReq.quantity,
                allocatedDiscountRefund = discRefund,
                refundAmount = netRefund,
                restockApproved = effectiveRestockApproved,
                restockQuantity = if (effectiveRestockApproved) lineReq.restockQuantity else 0
            )
        }

        // Validasi terhadap sisa pembayaran transaksi asal
        val remainingPayable = (totalOriginalPaid - totalAlreadyRefunded).coerceAtLeast(0L)
        if (totalRefundAmount > remainingPayable) {
            return DomainResult.Failure(
                code = ErrorCode.PAYMENT_TOTAL_MISMATCH,
                safeMessage = "Total refund ($totalRefundAmount) melebihi sisa pembayaran yang belum direfund ($remainingPayable)."
            )
        }

        // PRD 5.4: amountIdr tidak pernah dipercaya sebagai sumber nominal; jika dikirim, hanya dicek kesesuaiannya.
        if (input.amountIdrCheck != null && input.amountIdrCheck != totalRefundAmount) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Nominal refund tidak sesuai dengan hasil perhitungan snapshot transaksi asal (dihitung sistem: Rp $totalRefundAmount). Nominal bebas tidak diperbolehkan."
            )
        }

        // Validasi refund_payment: jumlah seluruh pembayaran refund harus sama persis dengan totalRefundAmount
        val paymentCheck = validateRefundPayments(totalRefundAmount, input.payments)
        if (paymentCheck is DomainResult.Failure) return paymentCheck

        val hasCashRefund = input.payments.any { it.method == PaymentMethod.CASH && it.amount.amount > 0L }
        if (hasCashRefund && input.cashSessionId.isNullOrBlank()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Pilih sesi kasir aktif (OPEN) untuk memproses refund metode tunai (CASH).",
                fieldErrors = mapOf("cashSessionId" to FieldValidationCode.REQUIRED)
            )
        }

        // Tentukan status transaksi terbaru: REFUNDED bila seluruh sisa nilai dan kuantitas sudah direfund.
        val addedQtyByLine = computedLines.associate { it.saleLineId to it.quantity }
        val allLinesFullyRefunded = originalLines.all { orig ->
            val prevQty = priorByLineId[orig.saleLineId]?.refundedQuantity ?: 0
            val newQty = addedQtyByLine[orig.saleLineId] ?: 0
            prevQty + newQty >= orig.quantity
        }
        val newTotalRefunded = totalAlreadyRefunded + totalRefundAmount
        val updatedStatus = if (allLinesFullyRefunded || (totalOriginalPaid > 0L && newTotalRefunded >= totalOriginalPaid)) {
            SaleTransactionStatus.REFUNDED
        } else {
            SaleTransactionStatus.PARTIALLY_REFUNDED
        }

        return DomainResult.Success(
            ComputedRefundPlan(
                lines = computedLines,
                totalAmount = totalRefundAmount,
                hasCashRefund = hasCashRefund,
                updatedTransactionStatus = updatedStatus
            )
        )
    }

    fun validateRefundPayments(
        expectedTotalAmount: Long,
        payments: List<RefundPaymentInput>
    ): DomainResult<Unit> {
        if (expectedTotalAmount == 0L) {
            val sum = payments.fold(0L) { acc, p ->
                if (p.amount.amount < 0L) {
                    return DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Nominal metode refund tidak boleh negatif."
                    )
                }
                try {
                    Math.addExact(acc, p.amount.amount)
                } catch (_: ArithmeticException) {
                    return DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Total metode refund melebihi batas perhitungan sistem."
                    )
                }
            }
            if (sum != 0L) {
                return DomainResult.Failure(
                    code = ErrorCode.PAYMENT_TOTAL_MISMATCH,
                    safeMessage = "Total metode refund harus Rp 0 sesuai nilai bersih item."
                )
            }
            return DomainResult.Success(Unit)
        }

        if (payments.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.PAYMENT_TOTAL_MISMATCH,
                safeMessage = "Pilih minimal satu metode pengembalian dana (CASH/TRANSFER/QRIS).",
                fieldErrors = mapOf("payments" to FieldValidationCode.REQUIRED)
            )
        }

        var sum = 0L
        for ((index, p) in payments.withIndex()) {
            if (p.amount.amount <= 0L) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Nominal setiap metode refund harus lebih besar dari Rp 0.",
                    fieldErrors = mapOf("payments[$index].amount" to FieldValidationCode.MUST_BE_POSITIVE)
                )
            }
            sum = try {
                Math.addExact(sum, p.amount.amount)
            } catch (_: ArithmeticException) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Total metode refund melebihi batas perhitungan sistem."
                )
            }
        }
        if (sum != expectedTotalAmount) {
            return DomainResult.Failure(
                code = ErrorCode.PAYMENT_TOTAL_MISMATCH,
                safeMessage = "Total metode refund ($sum) belum sama dengan total nilai refund ($expectedTotalAmount)."
            )
        }
        return DomainResult.Success(Unit)
    }

    /**
     * Pembagian biaya restock proporsional (integer floor + sisa di akhir) saat mengembalikan unit ke batch asal.
     */
    fun computeRestockCostAllocation(
        remainingAllocationCost: Long,
        remainingAllocationQty: Int,
        restoreQty: Int
    ): Long {
        if (restoreQty <= 0 || remainingAllocationQty <= 0 || remainingAllocationCost <= 0L) return 0L
        if (restoreQty >= remainingAllocationQty) return remainingAllocationCost
        val num = BigInteger.valueOf(remainingAllocationCost).multiply(BigInteger.valueOf(restoreQty.toLong()))
        val den = BigInteger.valueOf(remainingAllocationQty.toLong())
        return num.divide(den).longValueExact().coerceIn(0L, remainingAllocationCost)
    }

    fun formatRupiah(amount: Rupiah): String {
        val digits = amount.amount.toString()
        val sb = StringBuilder(digits.length + digits.length / 3)
        var count = 0
        for (i in digits.length - 1 downTo 0) {
            sb.append(digits[i])
            count++
            if (count % 3 == 0 && i != 0) sb.append('.')
        }
        return "Rp ${sb.reverse()}"
    }
}
