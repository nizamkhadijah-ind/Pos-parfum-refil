package com.sumberbarokah.posparfumrefill.domain.refund

import com.sumberbarokah.posparfumrefill.domain.checkout.SaleTransactionStatus
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentMethod
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentRecord

object RefundConstants {
    const val PERMISSION_CREATE_REFUND = "CREATE_REFUND"
    const val REF_TYPE_REFUND_LINE = "REFUND_LINE"
    const val LEDGER_MOVEMENT_REFUND_RETURN = "REFUND_RETURN"
    const val AUDIT_OBJECT_REFUND = "refund"
    const val AUDIT_ACTION_REFUND_CREATED = "REFUND_CREATED"

    /**
     * Hanya barang fisik jadi yang dapat direstock otomatis saat diterima kembali & layak jual.
     * Bahan refill / bibit murni yang sudah terpakai tidak pernah otomatis kembali ke stok.
     */
    val RETURNABLE_PHYSICAL_ITEM_TYPES: Set<SaleItemType> = setOf(
        SaleItemType.BOTTLE,
        SaleItemType.PERFUME_BAG,
        SaleItemType.ACCESSORY
    )

    val VOIDED_REFUND_STATUSES: Set<String> = setOf(
        "CANCELLED",
        "REJECTED",
        "VOIDED"
    )
}

enum class RefundStatus {
    COMPLETED,
    CANCELLED,
    REJECTED,
    VOIDED;

    companion object {
        fun fromRaw(raw: String?): RefundStatus? =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
    }
}

enum class RefundMode {
    FULL,
    PARTIAL
}

/**
 * Input per baris item yang direfund.
 * Tidak menerima nominal bebas; seluruh nominal dihitung ulang dari snapshot transaksi asal.
 */
data class RefundLineInput(
    val saleLineId: String,
    val quantity: Int,
    val restockApproved: Boolean = false,
    val restockQuantity: Int = 0
)

/**
 * Input metode & nominal pengembalian dana.
 * Total seluruh RefundPaymentInput wajib tepat sama dengan hasil perhitungan refund berbasis snapshot.
 */
data class RefundPaymentInput(
    val method: PaymentMethod,
    val amount: Rupiah,
    val referenceNote: String? = null
)

/**
 * Input domain untuk CreateRefund (T11).
 * `amountIdrCheck` (bila dikirim) HANYA digunakan untuk verifikasi konsistensi tampilan UI
 * terhadap hasil perhitungan snapshot server-lokal; tidak pernah menjadi dasar nominal refund.
 */
data class CreateRefundInput(
    val transactionId: String,
    val mode: RefundMode,
    val lines: List<RefundLineInput>,
    val payments: List<RefundPaymentInput>,
    val reason: String,
    val idempotencyKey: String,
    val cashSessionId: String? = null,
    val amountIdrCheck: Long? = null
)

data class OpenCashSessionOption(
    val sessionId: String,
    val cashierUserId: UserId,
    val cashierName: String,
    val openedAtEpochMillis: Long,
    val openingCash: Rupiah
)

data class SaleTransactionListItem(
    val transactionId: String,
    val transactionNumber: String,
    val status: SaleTransactionStatus,
    val cashierNameSnapshot: String,
    val customerNameSnapshot: String?,
    val customerId: String? = null,
    val customerMemberNumberSnapshot: String? = null,
    val grossTotal: Rupiah,
    val discountTotal: Rupiah,
    val grandTotal: Rupiah,
    val totalRefunded: Rupiah,
    val remainingRefundableAmount: Rupiah,
    val settledAtEpochMillis: Long,
    val itemCount: Int,
    val paymentMethods: List<PaymentMethod>
)

data class RefundableLineSummary(
    val saleLineId: String,
    val lineOrder: Int,
    val itemType: SaleItemType,
    val itemNameSnapshot: String,
    val unitType: UnitType,
    val originalQuantity: Int,
    val unitPriceSnapshot: Rupiah,
    val subtotalSnapshot: Rupiah,
    val discountAllocatedSnapshot: Rupiah,
    val netTotalSnapshot: Rupiah,
    val alreadyRefundedQuantity: Int,
    val alreadyRefundedDiscount: Rupiah,
    val alreadyRefundedAmount: Rupiah,
    val alreadyRestockedQuantity: Int,
    val remainingRefundableQuantity: Int,
    val remainingDiscountSnapshot: Rupiah,
    val remainingRefundableAmount: Rupiah,
    val remainingRestockableQuantity: Int,
    val isPhysicalReturnable: Boolean
)

data class RefundLineRecord(
    val id: String,
    val refundId: String,
    val saleLineId: String,
    val itemNameSnapshot: String,
    val itemType: SaleItemType,
    val quantity: Int,
    val allocatedDiscountRefund: Rupiah,
    val refundAmount: Rupiah,
    val restockQuantity: Int,
    val restockApproved: Boolean
)

data class RefundPaymentRecord(
    val id: String,
    val refundId: String,
    val method: PaymentMethod,
    val amount: Rupiah,
    val referenceNote: String?,
    val recordedAtEpochMillis: Long
)

data class RefundRecord(
    val id: String,
    val tenantId: TenantId,
    val transactionId: String,
    val transactionNumber: String,
    val refundNumber: String,
    val totalAmount: Rupiah,
    val reason: String,
    val requestedBy: UserId,
    val requestedByName: String,
    val approvedBy: UserId,
    val approvedByName: String,
    val refundedAtEpochMillis: Long,
    val status: RefundStatus,
    val idempotencyKey: String,
    val lines: List<RefundLineRecord>,
    val payments: List<RefundPaymentRecord>,
    val updatedTransactionStatus: SaleTransactionStatus,
    val isIdempotentReplay: Boolean = false
)

data class RefundableTransactionDetail(
    val transactionId: String,
    val transactionNumber: String,
    val status: SaleTransactionStatus,
    val storeNameSnapshot: String,
    val storeAddressSnapshot: String?,
    val storePhoneSnapshot: String?,
    val cashierNameSnapshot: String,
    val customerMemberNumberSnapshot: String?,
    val customerNameSnapshot: String?,
    val customerContactSnapshot: String?,
    val grossTotal: Rupiah,
    val discountTotal: Rupiah,
    val grandTotal: Rupiah,
    val totalOriginalPaid: Rupiah,
    val totalAlreadyRefunded: Rupiah,
    val remainingRefundableAmount: Rupiah,
    val settledAtEpochMillis: Long,
    val discountPolicyNameSnapshot: String?,
    val lines: List<RefundableLineSummary>,
    val originalPayments: List<PaymentRecord>,
    val refundHistory: List<RefundRecord>
) {
    val canCreateRefund: Boolean
        get() = (status == SaleTransactionStatus.SETTLED || status == SaleTransactionStatus.PARTIALLY_REFUNDED) &&
            remainingRefundableAmount.amount > 0L &&
            lines.any { it.remainingRefundableQuantity > 0 }
}
