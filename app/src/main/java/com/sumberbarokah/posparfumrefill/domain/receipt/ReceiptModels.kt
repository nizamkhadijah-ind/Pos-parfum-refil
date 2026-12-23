package com.sumberbarokah.posparfumrefill.domain.receipt

import com.sumberbarokah.posparfumrefill.domain.checkout.SaleTransactionStatus
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentMethod
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentStatus

/**
 * Lebar kertas printer thermal yang didukung (MVP: baseline 58 mm, opsi 80 mm).
 */
enum class ReceiptPaperWidth(val label: String, val maxCharsPerLine: Int) {
    MM_58("58 mm", 32),
    MM_80("80 mm", 48)
}

enum class ReceiptOutputChannel(val auditAction: String) {
    SHARE("RECEIPT_SHARED"),
    PDF_EXPORT("RECEIPT_PDF_EXPORTED"),
    BLUETOOTH_PRINT("RECEIPT_PRINTED")
}

object ReceiptConstants {
    const val AUDIT_OBJECT_RECEIPT = "receipt"
    const val LABEL_COPY = "SALINAN"
    const val LABEL_ORIGINAL = "ASLI"
    const val PRIVACY_CONTACT_NOTE = "Nomor kontak transaksi hanya untuk pengiriman struk; bukan persetujuan pemasaran."
    const val DEFAULT_FREE_WASH_LABEL = "Cuci botol gratis"
}

/**
 * Snapshot komponen refill untuk struk pelanggan.
 * Sengaja tidak memuat HPP/biaya modal (unit_cost_scaled_snapshot / cost_amount).
 */
data class ReceiptComponentLine(
    val componentNameSnapshot: String,
    val percentageSnapshot: Int,
    val quantityMl: Int,
    val sellPricePerMlSnapshot: Rupiah,
    val billedAmount: Rupiah,
    val recipeVersion: Int?
)

/**
 * Snapshot layanan gratis pada struk pelanggan.
 * Sengaja tidak memuat volume metanol internal (ml_per_bottle / total_ml) maupun HPP.
 */
data class ReceiptFreeServiceLine(
    val serviceNameSnapshot: String,
    val customerDisplayLabel: String,
    val bottleCount: Int
)

data class ReceiptItemLine(
    val lineOrder: Int,
    val itemType: SaleItemType,
    val itemNameSnapshot: String,
    val quantity: Int,
    val unitType: UnitType,
    val unitPriceSnapshot: Rupiah,
    val subtotal: Rupiah,
    val discountAllocated: Rupiah,
    val netTotal: Rupiah,
    val components: List<ReceiptComponentLine>,
    val services: List<ReceiptFreeServiceLine>
)

data class ReceiptPaymentLine(
    val method: PaymentMethod,
    val amount: Rupiah,
    val referenceNote: String?,
    val status: PaymentStatus
)

data class ReceiptDiscountSummary(
    val policyNameSnapshot: String,
    val discountAmount: Rupiah
)

data class ReceiptRefundSummary(
    val refundNumber: String,
    val refundedAtEpochMillis: Long,
    val totalAmount: Rupiah,
    val reason: String
)

/**
 * Model struk immutable yang dibangun sepenuhnya dari snapshot transaksi
 * (`sale_transaction`, `sale_line`, `sale_line_component`, `sale_line_service`, `payment`,
 * `discount_application`, dan ringkasan `refund`).
 * Tidak pernah memuat HPP ataupun volume metanol internal.
 */
data class ReceiptSnapshot(
    val transactionId: String,
    val transactionNumber: String,
    val status: SaleTransactionStatus,
    val settledAtEpochMillis: Long,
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
    val discount: ReceiptDiscountSummary?,
    val lines: List<ReceiptItemLine>,
    val payments: List<ReceiptPaymentLine>,
    val refunds: List<ReceiptRefundSummary> = emptyList(),
    val printCount: Int = 0,
    val pdfExportCount: Int = 0
) {
    val displayCustomerName: String?
        get() = customerNameSnapshot?.trim()?.takeIf {
            it.isNotEmpty() && !it.equals("Pelanggan Umum", ignoreCase = true)
        }

    val hasCustomerSnapshot: Boolean
        get() = !customerMemberNumberSnapshot.isNullOrBlank() ||
            displayCustomerName != null ||
            !customerContactSnapshot.isNullOrBlank()

    val totalRefunded: Rupiah
        get() = Rupiah(refunds.sumOf { it.totalAmount.amount })
}

enum class ThermalLineAlign {
    LEFT,
    CENTER
}

data class ThermalLine(
    val text: String,
    val align: ThermalLineAlign = ThermalLineAlign.LEFT,
    val bold: Boolean = false,
    val doubleHeight: Boolean = false
)

enum class BluetoothAvailability {
    READY,
    UNSUPPORTED,
    DISABLED,
    PERMISSION_REQUIRED,
    NO_PAIRED_DEVICES
}

data class PairedPrinterDevice(
    val name: String,
    val address: String,
    val isClassicSppSupported: Boolean,
    val isBleOnly: Boolean
)
