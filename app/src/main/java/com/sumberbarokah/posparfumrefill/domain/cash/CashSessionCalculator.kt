package com.sumberbarokah.posparfumrefill.domain.cash

import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentMethod
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode

data class SettledPaymentSnapshot(
    val paymentId: String,
    val method: PaymentMethod,
    val amount: Long
)

data class CashRefundSnapshot(
    val refundPaymentId: String,
    val method: PaymentMethod,
    val amount: Long
)

data class CashMovementSnapshot(
    val id: String,
    val direction: CashMovementDirection,
    val category: CashMovementCategory,
    val amount: Long,
    val referenceType: String?,
    val referenceId: String?
)

data class CashExpectedComputation(
    val openingCash: Long,
    val cashSalesTotal: Long,
    val transferSalesTotal: Long,
    val qrisSalesTotal: Long,
    val nonSaleCashInTotal: Long,
    val nonSaleCashOutTotal: Long,
    val cashRefundsTotal: Long,
    val nonCashRefundsTotal: Long,
    val expectedCash: Long
)

/**
 * Kalkulator deterministik integer Rupiah (Long) untuk sesi kas kasir (T10).
 *
 * Aturan keras:
 * - expected_cash = opening_cash + cash_sales + non_sale_cash_in - non_sale_cash_out - cash_refunds
 * - TRANSFER & QRIS tidak pernah mempengaruhi expected_cash.
 * - Penjualan tunai dan refund tunai dideduplikasi berdasarkan reference_id agar tidak pernah double-count
 *   antara tabel `payment` / `refund_payment` dan `cash_movement`.
 */
object CashSessionCalculator {

    fun computeExpectedCash(
        openingCash: Long,
        movements: List<CashMovementSnapshot>,
        settledPaymentsInWindow: List<SettledPaymentSnapshot>,
        refundPaymentsInWindow: List<CashRefundSnapshot>,
        paymentIdsClaimedByOtherSessions: Set<String> = emptySet(),
        refundPaymentIdsClaimedByOtherSessions: Set<String> = emptySet()
    ): DomainResult<CashExpectedComputation> {
        if (openingCash < 0L) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Kas awal tidak boleh negatif."
            )
        }

        // 1. Deduplicate settled CASH sale payments by paymentId
        val cashSalesByPaymentId = linkedMapOf<String, Long>()
        var transferSalesTotal = 0L
        var qrisSalesTotal = 0L

        for (pay in settledPaymentsInWindow) {
            if (pay.amount < 0L) continue
            when (pay.method) {
                PaymentMethod.CASH -> {
                    if (pay.paymentId !in paymentIdsClaimedByOtherSessions) {
                        cashSalesByPaymentId[pay.paymentId] = pay.amount
                    }
                }
                PaymentMethod.TRANSFER -> {
                    transferSalesTotal = tryAddExact(transferSalesTotal, pay.amount)
                        ?: return overflowFailure()
                }
                PaymentMethod.QRIS -> {
                    qrisSalesTotal = tryAddExact(qrisSalesTotal, pay.amount)
                        ?: return overflowFailure()
                }
            }
        }

        // 2. Deduplicate CASH refunds by refundPaymentId
        val cashRefundsByPaymentId = linkedMapOf<String, Long>()
        var nonCashRefundsTotal = 0L

        for (refundPay in refundPaymentsInWindow) {
            if (refundPay.amount < 0L) continue
            when (refundPay.method) {
                PaymentMethod.CASH -> {
                    if (refundPay.refundPaymentId !in refundPaymentIdsClaimedByOtherSessions) {
                        cashRefundsByPaymentId[refundPay.refundPaymentId] = refundPay.amount
                    }
                }
                PaymentMethod.TRANSFER,
                PaymentMethod.QRIS -> {
                    nonCashRefundsTotal = tryAddExact(nonCashRefundsTotal, refundPay.amount)
                        ?: return overflowFailure()
                }
            }
        }

        // 3. Process movements attached to this session
        var nonSaleCashInTotal = 0L
        var nonSaleCashOutTotal = 0L

        for (mv in movements) {
            if (mv.amount <= 0L) continue
            val isLinkedSalePayment = mv.referenceType == CashSessionConstants.REF_TYPE_PAYMENT &&
                !mv.referenceId.isNullOrBlank()
            val isLinkedRefundPayment = mv.referenceType == CashSessionConstants.REF_TYPE_REFUND_PAYMENT &&
                !mv.referenceId.isNullOrBlank()

            when {
                isLinkedSalePayment -> {
                    val paymentId = mv.referenceId!!
                    // Ensure present once (never double-counted if also returned by payment query)
                    cashSalesByPaymentId.putIfAbsent(paymentId, mv.amount)
                }
                isLinkedRefundPayment -> {
                    val refundPayId = mv.referenceId!!
                    cashRefundsByPaymentId.putIfAbsent(refundPayId, mv.amount)
                }
                mv.category == CashMovementCategory.SALE_CASH -> {
                    // Legacy/unlinked SALE_CASH movement fallback
                    cashSalesByPaymentId.putIfAbsent("mv:${mv.id}", mv.amount)
                }
                mv.category == CashMovementCategory.REFUND_CASH -> {
                    cashRefundsByPaymentId.putIfAbsent("mv:${mv.id}", mv.amount)
                }
                mv.direction == CashMovementDirection.IN -> {
                    nonSaleCashInTotal = tryAddExact(nonSaleCashInTotal, mv.amount)
                        ?: return overflowFailure()
                }
                mv.direction == CashMovementDirection.OUT -> {
                    nonSaleCashOutTotal = tryAddExact(nonSaleCashOutTotal, mv.amount)
                        ?: return overflowFailure()
                }
            }
        }

        var cashSalesTotal = 0L
        for (amt in cashSalesByPaymentId.values) {
            cashSalesTotal = tryAddExact(cashSalesTotal, amt) ?: return overflowFailure()
        }

        var cashRefundsTotal = 0L
        for (amt in cashRefundsByPaymentId.values) {
            cashRefundsTotal = tryAddExact(cashRefundsTotal, amt) ?: return overflowFailure()
        }

        val totalIn = tryAddExact(openingCash, cashSalesTotal)
            ?.let { tryAddExact(it, nonSaleCashInTotal) }
            ?: return overflowFailure()
        val totalOut = tryAddExact(nonSaleCashOutTotal, cashRefundsTotal)
            ?: return overflowFailure()
        val expectedCash = try {
            Math.subtractExact(totalIn, totalOut)
        } catch (_: ArithmeticException) {
            return overflowFailure()
        }

        return DomainResult.Success(
            CashExpectedComputation(
                openingCash = openingCash,
                cashSalesTotal = cashSalesTotal,
                transferSalesTotal = transferSalesTotal,
                qrisSalesTotal = qrisSalesTotal,
                nonSaleCashInTotal = nonSaleCashInTotal,
                nonSaleCashOutTotal = nonSaleCashOutTotal,
                cashRefundsTotal = cashRefundsTotal,
                nonCashRefundsTotal = nonCashRefundsTotal,
                expectedCash = expectedCash
            )
        )
    }

    fun computeVariance(physicalCash: Long, expectedCash: Long): DomainResult<Long> {
        if (physicalCash < 0L) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Kas fisik tidak boleh bernilai negatif.",
                fieldErrors = mapOf("physicalCash" to FieldValidationCode.NEGATIVE_NOT_ALLOWED)
            )
        }
        return try {
            DomainResult.Success(Math.subtractExact(physicalCash, expectedCash))
        } catch (_: ArithmeticException) {
            overflowFailure()
        }
    }

    fun validateVarianceReason(variance: Long, varianceReason: String?): DomainResult<String?> {
        val clean = varianceReason?.trim()?.ifEmpty { null }
        if (variance != 0L && clean == null) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Alasan selisih wajib diisi karena kas fisik berbeda dengan kas ekspektasi.",
                fieldErrors = mapOf("varianceReason" to FieldValidationCode.REQUIRED)
            )
        }
        return DomainResult.Success(clean)
    }

    fun formatRupiahSigned(amount: Long): String {
        val absVal = if (amount == Long.MIN_VALUE) Long.MAX_VALUE else kotlin.math.abs(amount)
        val formatted = formatRupiahUnsigned(Rupiah(absVal))
        return when {
            amount > 0L -> "+$formatted"
            amount < 0L -> "-$formatted"
            else -> formatted
        }
    }

    private fun formatRupiahUnsigned(value: Rupiah): String {
        val digits = value.amount.toString()
        val sb = StringBuilder(digits.length + digits.length / 3)
        var count = 0
        for (i in digits.length - 1 downTo 0) {
            sb.append(digits[i])
            count++
            if (count % 3 == 0 && i != 0) {
                sb.append('.')
            }
        }
        return "Rp ${sb.reverse()}"
    }

    private fun tryAddExact(a: Long, b: Long): Long? = try {
        Math.addExact(a, b)
    } catch (_: ArithmeticException) {
        null
    }

    private fun overflowFailure(): DomainResult.Failure = DomainResult.Failure(
        code = ErrorCode.VALIDATION_ERROR,
        safeMessage = "Total perhitungan kas melebihi batas maksimum sistem."
    )
}
