package com.sumberbarokah.posparfumrefill.domain.payment

import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode

/**
 * Metode pembayaran resmi MVP Utama sesuai docs/03-DATABASE-SCHEMA.md 7.8:
 * CASH, TRANSFER, QRIS (manual confirmation offline).
 */
enum class PaymentMethod {
    CASH,
    TRANSFER,
    QRIS;

    val requiresManualVerification: Boolean
        get() = this != CASH

    companion object {
        fun fromRaw(raw: String): PaymentMethod? =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
    }
}

/**
 * Status pembayaran di tabel payment (RECORDED / CONFIRMED / REFUNDED / PARTIALLY_REFUNDED).
 */
enum class PaymentStatus {
    RECORDED,
    CONFIRMED,
    REFUNDED,
    PARTIALLY_REFUNDED;

    companion object {
        fun fromRaw(raw: String): PaymentStatus? =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
    }
}

/**
 * Satu baris metode pembayaran yang dikirim saat checkout.
 * Split payment didukung dengan mengirim beberapa PaymentLineInput.
 */
data class PaymentLineInput(
    val method: PaymentMethod,
    val amount: Rupiah,
    val referenceNote: String? = null
)

/**
 * Hasil normalisasi satu baris pembayaran setelah validasi domain.
 */
data class ValidatedPaymentLine(
    val method: PaymentMethod,
    val amount: Rupiah,
    val referenceNote: String?,
    val status: PaymentStatus
)

/**
 * Snapshot baris pembayaran yang tersimpan pada tabel payment.
 */
data class PaymentRecord(
    val id: String,
    val tenantId: TenantId,
    val transactionId: String,
    val method: PaymentMethod,
    val amount: Rupiah,
    val referenceNote: String?,
    val status: PaymentStatus,
    val recordedBy: UserId,
    val recordedAtEpochMillis: Long
)

/**
 * Validator murni pembayaran T09 dengan aritmetika integer Rupiah (anti-overflow, tanpa Float/Double).
 */
object PaymentValidator {

    fun validatePayments(
        grandTotal: Rupiah,
        payments: List<PaymentLineInput>
    ): DomainResult<List<ValidatedPaymentLine>> {
        if (grandTotal.amount == 0L) {
            if (payments.isEmpty()) {
                return DomainResult.Success(emptyList())
            }
            val normalized = mutableListOf<ValidatedPaymentLine>()
            var totalPaid = 0L
            for ((index, line) in payments.withIndex()) {
                totalPaid = try {
                    Math.addExact(totalPaid, line.amount.amount)
                } catch (_: ArithmeticException) {
                    return DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Nominal pembayaran melebihi batas perhitungan sistem.",
                        fieldErrors = mapOf("payments[$index].amount" to FieldValidationCode.OUT_OF_RANGE)
                    )
                }
                normalized += ValidatedPaymentLine(
                    method = line.method,
                    amount = line.amount,
                    referenceNote = line.referenceNote?.trim()?.ifEmpty { null },
                    status = if (line.method == PaymentMethod.CASH) PaymentStatus.CONFIRMED else PaymentStatus.RECORDED
                )
            }
            if (totalPaid != 0L) {
                return DomainResult.Failure(
                    code = ErrorCode.PAYMENT_TOTAL_MISMATCH,
                    safeMessage = "Total pembayaran harus Rp 0 karena grand total transaksi Rp 0.",
                    fieldErrors = mapOf("payments" to FieldValidationCode.OUT_OF_RANGE)
                )
            }
            return DomainResult.Success(normalized)
        }

        if (payments.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.PAYMENT_TOTAL_MISMATCH,
                safeMessage = "Minimal satu metode pembayaran wajib diisi sesuai total tagihan.",
                fieldErrors = mapOf("payments" to FieldValidationCode.REQUIRED)
            )
        }

        val normalized = ArrayList<ValidatedPaymentLine>(payments.size)
        var totalPaid = 0L
        for ((index, line) in payments.withIndex()) {
            if (line.amount.amount <= 0L) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Setiap nominal pembayaran harus lebih besar dari Rp 0.",
                    fieldErrors = mapOf("payments[$index].amount" to FieldValidationCode.MUST_BE_POSITIVE)
                )
            }
            totalPaid = try {
                Math.addExact(totalPaid, line.amount.amount)
            } catch (_: ArithmeticException) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Total nominal pembayaran melebihi batas perhitungan sistem.",
                    fieldErrors = mapOf("payments[$index].amount" to FieldValidationCode.OUT_OF_RANGE)
                )
            }

            normalized += ValidatedPaymentLine(
                method = line.method,
                amount = line.amount,
                referenceNote = line.referenceNote?.trim()?.ifEmpty { null },
                status = if (line.method == PaymentMethod.CASH) PaymentStatus.CONFIRMED else PaymentStatus.RECORDED
            )
        }

        if (totalPaid != grandTotal.amount) {
            return DomainResult.Failure(
                code = ErrorCode.PAYMENT_TOTAL_MISMATCH,
                safeMessage = "Total pembayaran belum sama dengan grand total transaksi.",
                fieldErrors = mapOf("payments" to FieldValidationCode.OUT_OF_RANGE)
            )
        }

        return DomainResult.Success(normalized)
    }
}
