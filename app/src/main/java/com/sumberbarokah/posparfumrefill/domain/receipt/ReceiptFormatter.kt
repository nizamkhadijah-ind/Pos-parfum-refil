package com.sumberbarokah.posparfumrefill.domain.receipt

import com.sumberbarokah.posparfumrefill.domain.checkout.SaleTransactionStatus
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentMethod
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Formatter deterministik satu sumber kebenaran untuk Struk Digital/WhatsApp Share,
 * preview layar, PDF, dan byte ESC/POS printer thermal Bluetooth 58 mm / 80 mm.
 */
object ReceiptFormatter {

    private val DATE_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm", Locale.forLanguageTag("id-ID"))

    private val ESC_POS_CHARSET: Charset = Charsets.US_ASCII

    fun formatRupiah(amount: Rupiah): String {
        val raw = amount.amount
        val negative = raw < 0L
        val digits = if (negative) (-raw).toString() else raw.toString()
        val sb = StringBuilder(digits.length + digits.length / 3)
        var count = 0
        for (i in digits.length - 1 downTo 0) {
            sb.append(digits[i])
            count++
            if (count % 3 == 0 && i != 0) sb.append('.')
        }
        return (if (negative) "-Rp " else "Rp ") + sb.reverse().toString()
    }

    fun formatDateTime(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMillis).atZone(zoneId).format(DATE_FORMATTER)

    fun paymentMethodLabel(method: PaymentMethod): String = when (method) {
        PaymentMethod.CASH -> "Tunai"
        PaymentMethod.TRANSFER -> "Transfer"
        PaymentMethod.QRIS -> "QRIS"
    }

    fun statusLabel(status: SaleTransactionStatus): String = when (status) {
        SaleTransactionStatus.SETTLED -> "LUNAS"
        SaleTransactionStatus.PARTIALLY_REFUNDED -> "REFUND SEBAGIAN"
        SaleTransactionStatus.REFUNDED -> "DIREFUND"
        SaleTransactionStatus.CANCELLED -> "DIBATALKAN"
    }

    fun suggestedPdfFileName(snapshot: ReceiptSnapshot, isCopy: Boolean): String {
        val safeNo = snapshot.transactionNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val suffix = if (isCopy) "_SALINAN" else ""
        return "Struk_${safeNo}${suffix}.pdf"
    }

    /**
     * Teks struk siap dibagikan melalui Android Sharesheet (WhatsApp dan aplikasi lainnya).
     */
    fun buildShareText(
        snapshot: ReceiptSnapshot,
        isCopy: Boolean,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val sb = StringBuilder()
        if (isCopy) {
            sb.appendLine("*** ${ReceiptConstants.LABEL_COPY} ***")
        }
        sb.appendLine(snapshot.storeNameSnapshot)
        snapshot.storeAddressSnapshot?.takeIf { it.isNotBlank() }?.let { sb.appendLine(it) }
        snapshot.storePhoneSnapshot?.takeIf { it.isNotBlank() }?.let { sb.appendLine("Telp/WA: $it") }
        sb.appendLine("------------------------------")
        sb.appendLine("No. Transaksi: ${snapshot.transactionNumber}")
        sb.appendLine("Tanggal      : ${formatDateTime(snapshot.settledAtEpochMillis, zoneId)}")
        sb.appendLine("Kasir        : ${snapshot.cashierNameSnapshot}")
        sb.appendLine("Status       : ${statusLabel(snapshot.status)}")
        if (snapshot.hasCustomerSnapshot) {
            snapshot.customerMemberNumberSnapshot?.takeIf { it.isNotBlank() }?.let {
                sb.appendLine("No. Member   : $it")
            }
            snapshot.displayCustomerName?.let {
                sb.appendLine("Pelanggan    : $it")
            }
            snapshot.customerContactSnapshot?.takeIf { it.isNotBlank() }?.let {
                sb.appendLine("Kontak       : $it")
            }
        }
        sb.appendLine("------------------------------")
        snapshot.lines.sortedBy { it.lineOrder }.forEach { line ->
            val unitLabel = line.unitType.name.lowercase(Locale.ROOT)
            sb.appendLine("${line.itemNameSnapshot}")
            sb.appendLine("  ${line.quantity} $unitLabel x ${formatRupiah(line.unitPriceSnapshot)} = ${formatRupiah(line.subtotal)}")
            if (line.itemType == SaleItemType.REFILL && line.components.isNotEmpty()) {
                val totalMl = line.components.sumOf { it.quantityMl }
                val recipeVer = line.components.mapNotNull { it.recipeVersion }.distinct().singleOrNull()
                val versionSuffix = if (recipeVer != null) ", Racikan v$recipeVer" else ""
                sb.appendLine("  Komposisi ($totalMl ml$versionSuffix):")
                line.components.forEach { comp ->
                    val billedPart = if (comp.billedAmount.amount > 0L) {
                        " (${formatRupiah(comp.billedAmount)})"
                    } else {
                        ""
                    }
                    sb.appendLine("   - ${comp.componentNameSnapshot}: ${comp.quantityMl} ml (${comp.percentageSnapshot}%)$billedPart")
                }
            }
            line.services.forEach { svc ->
                sb.appendLine("  + ${svc.customerDisplayLabel} (Gratis)")
            }
            if (line.discountAllocated.amount > 0L) {
                sb.appendLine("  Diskon item: -${formatRupiah(line.discountAllocated)}")
            }
        }
        sb.appendLine("------------------------------")
        sb.appendLine("Subtotal     : ${formatRupiah(snapshot.grossTotal)}")
        if (snapshot.discountTotal.amount > 0L) {
            val discLabel = snapshot.discount?.policyNameSnapshot?.let { "Diskon ($it)" } ?: "Diskon"
            sb.appendLine("$discLabel: -${formatRupiah(snapshot.discountTotal)}")
        }
        sb.appendLine("TOTAL        : ${formatRupiah(snapshot.grandTotal)}")
        sb.appendLine("Pembayaran:")
        snapshot.payments.forEach { pay ->
            val refPart = pay.referenceNote?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
            sb.appendLine("  - ${paymentMethodLabel(pay.method)}$refPart: ${formatRupiah(pay.amount)}")
        }
        if (snapshot.refunds.isNotEmpty()) {
            sb.appendLine("------------------------------")
            sb.appendLine("Riwayat Refund:")
            snapshot.refunds.forEach { rf ->
                sb.appendLine("  - ${rf.refundNumber}: -${formatRupiah(rf.totalAmount)} (${rf.reason})")
            }
        }
        sb.appendLine("------------------------------")
        sb.appendLine("Terima kasih atas kunjungan Anda.")
        if (isCopy) {
            sb.appendLine("[${ReceiptConstants.LABEL_COPY} - Dicetak/Dibagikan Ulang]")
        }
        if (!snapshot.customerContactSnapshot.isNullOrBlank()) {
            sb.appendLine()
            sb.appendLine(ReceiptConstants.PRIVACY_CONTACT_NOTE)
        }
        return sb.toString().trimEnd()
    }

    /**
     * Baris terstruktur untuk preview layar dan encoder printer thermal 58 mm (32 kolom) / 80 mm (48 kolom).
     */
    fun buildThermalLines(
        snapshot: ReceiptSnapshot,
        paperWidth: ReceiptPaperWidth = ReceiptPaperWidth.MM_58,
        isCopy: Boolean,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<ThermalLine> {
        val w = paperWidth.maxCharsPerLine
        val sep = "-".repeat(w)
        val lines = mutableListOf<ThermalLine>()

        if (isCopy) {
            lines += ThermalLine(
                text = "*** ${ReceiptConstants.LABEL_COPY} ***",
                align = ThermalLineAlign.CENTER,
                bold = true,
                doubleHeight = true
            )
            lines += ThermalLine(sep)
        }

        wrapText(sanitizeAscii(snapshot.storeNameSnapshot), w).ifEmpty {
            listOf(sanitizeAscii(snapshot.storeNameSnapshot).take(w))
        }.forEach { storeLine ->
            lines += ThermalLine(
                text = storeLine,
                align = ThermalLineAlign.CENTER,
                bold = true,
                doubleHeight = true
            )
        }
        snapshot.storeAddressSnapshot?.takeIf { it.isNotBlank() }?.let { addr ->
            wrapText(sanitizeAscii(addr), w).forEach {
                lines += ThermalLine(it, align = ThermalLineAlign.CENTER)
            }
        }
        snapshot.storePhoneSnapshot?.takeIf { it.isNotBlank() }?.let { phone ->
            wrapText("Telp/WA: ${sanitizeAscii(phone)}", w).forEach {
                lines += ThermalLine(it, align = ThermalLineAlign.CENTER)
            }
        }

        lines += ThermalLine(sep)
        lines += ThermalLine(twoColumn("No.", sanitizeAscii(snapshot.transactionNumber), w))
        lines += ThermalLine(twoColumn("Tgl", sanitizeAscii(formatDateTime(snapshot.settledAtEpochMillis, zoneId)), w))
        lines += ThermalLine(twoColumn("Kasir", sanitizeAscii(snapshot.cashierNameSnapshot), w))
        lines += ThermalLine(twoColumn("Status", statusLabel(snapshot.status), w))
        if (snapshot.hasCustomerSnapshot) {
            snapshot.customerMemberNumberSnapshot?.takeIf { it.isNotBlank() }?.let {
                lines += ThermalLine(twoColumn("Member", sanitizeAscii(it), w))
            }
            snapshot.displayCustomerName?.let {
                lines += ThermalLine(twoColumn("Pelanggan", sanitizeAscii(it), w))
            }
        }

        lines += ThermalLine(sep)
        snapshot.lines.sortedBy { it.lineOrder }.forEach { item ->
            val unitLabel = item.unitType.name.lowercase(Locale.ROOT)
            wrapText(sanitizeAscii(item.itemNameSnapshot), w).forEach {
                lines += ThermalLine(it, bold = true)
            }
            val qtyPrice = "${item.quantity} $unitLabel x ${formatRupiah(item.unitPriceSnapshot)}"
            val itemSubtotalStr = formatRupiah(item.subtotal)
            if (qtyPrice.length + itemSubtotalStr.length + 1 <= w) {
                lines += ThermalLine(twoColumn(qtyPrice, itemSubtotalStr, w))
            } else {
                wrapText(qtyPrice, w).forEach { lines += ThermalLine(it) }
                lines += ThermalLine(twoColumn("  Subtotal", itemSubtotalStr, w))
            }
            if (item.itemType == SaleItemType.REFILL && item.components.isNotEmpty()) {
                val totalMl = item.components.sumOf { it.quantityMl }
                val recipeVer = item.components.mapNotNull { it.recipeVersion }.distinct().singleOrNull()
                val compHeader = if (recipeVer != null) {
                    "  Komposisi (${totalMl}ml, v$recipeVer):"
                } else {
                    "  Komposisi (${totalMl}ml):"
                }
                wrapText(compHeader, w).forEach { lines += ThermalLine(it) }
                item.components.forEach { comp ->
                    val compName = sanitizeAscii(comp.componentNameSnapshot)
                    val mlPct = "${comp.quantityMl}ml (${comp.percentageSnapshot}%)"
                    if (comp.billedAmount.amount > 0L) {
                        val left = "  - $compName $mlPct"
                        val right = formatRupiah(comp.billedAmount)
                        if (left.length + right.length + 1 <= w) {
                            lines += ThermalLine(twoColumn(left, right, w))
                        } else {
                            wrapText(left, w).forEach { lines += ThermalLine(it) }
                            lines += ThermalLine(twoColumn("    Tagihan", right, w))
                        }
                    } else {
                        val left = "  - $compName"
                        if (left.length + mlPct.length + 1 <= w) {
                            lines += ThermalLine(twoColumn(left, mlPct, w))
                        } else {
                            wrapText("$left $mlPct", w).forEach { lines += ThermalLine(it) }
                        }
                    }
                }
            }
            item.services.forEach { svc ->
                lines += ThermalLine(twoColumn("  + ${sanitizeAscii(svc.customerDisplayLabel)}", "Gratis", w))
            }
            if (item.discountAllocated.amount > 0L) {
                lines += ThermalLine(twoColumn("  Diskon item", "-${formatRupiah(item.discountAllocated)}", w))
            }
        }

        lines += ThermalLine(sep)
        lines += ThermalLine(twoColumn("Subtotal", formatRupiah(snapshot.grossTotal), w))
        if (snapshot.discountTotal.amount > 0L) {
            val discName = snapshot.discount?.policyNameSnapshot?.let { sanitizeAscii(it) } ?: "Diskon"
            val discLeft = "Diskon ($discName)"
            val discRight = "-${formatRupiah(snapshot.discountTotal)}"
            if (discLeft.length + discRight.length + 1 <= w) {
                lines += ThermalLine(twoColumn(discLeft, discRight, w))
            } else {
                wrapText(discLeft, w).forEach { lines += ThermalLine(it) }
                lines += ThermalLine(twoColumn("  Potongan", discRight, w))
            }
        }
        lines += ThermalLine(twoColumn("TOTAL", formatRupiah(snapshot.grandTotal), w), bold = true)
        lines += ThermalLine(sep)

        snapshot.payments.forEach { pay ->
            val ref = pay.referenceNote?.takeIf { it.isNotBlank() }?.let { " (${sanitizeAscii(it)})" } ?: ""
            val payLeft = "${paymentMethodLabel(pay.method)}$ref"
            val payRight = formatRupiah(pay.amount)
            if (payLeft.length + payRight.length + 1 <= w) {
                lines += ThermalLine(twoColumn(payLeft, payRight, w))
            } else {
                wrapText(payLeft, w).forEach { lines += ThermalLine(it) }
                lines += ThermalLine(twoColumn("  Nominal", payRight, w))
            }
        }

        if (snapshot.refunds.isNotEmpty()) {
            lines += ThermalLine(sep)
            lines += ThermalLine("REFUND:", bold = true)
            snapshot.refunds.forEach { rf ->
                lines += ThermalLine(twoColumn(sanitizeAscii(rf.refundNumber), "-${formatRupiah(rf.totalAmount)}", w))
            }
        }

        lines += ThermalLine(sep)
        lines += ThermalLine("Terima kasih", align = ThermalLineAlign.CENTER, bold = true)
        if (isCopy) {
            lines += ThermalLine("[${ReceiptConstants.LABEL_COPY}]", align = ThermalLineAlign.CENTER, bold = true)
        }
        return lines
    }

    /**
     * Encode byte stream ESC/POS standar untuk printer thermal Bluetooth Classic SPP.
     */
    fun encodeEscPos(
        snapshot: ReceiptSnapshot,
        paperWidth: ReceiptPaperWidth = ReceiptPaperWidth.MM_58,
        isCopy: Boolean,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): ByteArray {
        val out = ByteArrayOutputStream()
        // ESC @ : Initialize printer
        out.write(byteArrayOf(0x1B, 0x40))

        val lines = buildThermalLines(snapshot, paperWidth, isCopy, zoneId)
        for (line in lines) {
            // ESC a n : 0 = left, 1 = center
            val alignByte = if (line.align == ThermalLineAlign.CENTER) 0x01 else 0x00
            out.write(byteArrayOf(0x1B, 0x61, alignByte.toByte()))
            // ESC E n : bold on/off
            out.write(byteArrayOf(0x1B, 0x45, if (line.bold) 0x01 else 0x00))
            // GS ! n : 0x01 = double height, 0x00 = normal
            out.write(byteArrayOf(0x1D, 0x21, if (line.doubleHeight) 0x01 else 0x00))
            out.write(sanitizeAscii(line.text).toByteArray(ESC_POS_CHARSET))
            out.write(0x0A) // LF
        }

        // Reset styles & feed 3 lines + partial cut (GS V B 0)
        out.write(byteArrayOf(0x1B, 0x45, 0x00))
        out.write(byteArrayOf(0x1D, 0x21, 0x00))
        out.write(byteArrayOf(0x1B, 0x61, 0x00))
        out.write(byteArrayOf(0x0A, 0x0A, 0x0A))
        out.write(byteArrayOf(0x1D, 0x56, 0x42, 0x00))
        return out.toByteArray()
    }

    internal fun twoColumn(left: String, right: String, width: Int): String {
        val cleanLeft = sanitizeAscii(left)
        val cleanRight = sanitizeAscii(right)
        if (cleanLeft.length + cleanRight.length + 1 <= width) {
            val spaces = width - cleanLeft.length - cleanRight.length
            return cleanLeft + " ".repeat(spaces) + cleanRight
        }
        val maxLeft = (width - cleanRight.length - 1).coerceAtLeast(1)
        val trimmedLeft = if (cleanLeft.length > maxLeft) cleanLeft.take(maxLeft) else cleanLeft
        val spaces = (width - trimmedLeft.length - cleanRight.length).coerceAtLeast(1)
        return trimmedLeft + " ".repeat(spaces) + cleanRight
    }

    internal fun wrapText(text: String, width: Int): List<String> {
        if (text.isBlank()) return emptyList()
        val words = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val result = mutableListOf<String>()
        var current = StringBuilder()
        for (word in words) {
            if (word.length > width) {
                if (current.isNotEmpty()) {
                    result += current.toString()
                    current = StringBuilder()
                }
                word.chunked(width).forEach { result += it }
                continue
            }
            if (current.isEmpty()) {
                current.append(word)
            } else if (current.length + 1 + word.length <= width) {
                current.append(' ').append(word)
            } else {
                result += current.toString()
                current = StringBuilder(word)
            }
        }
        if (current.isNotEmpty()) {
            result += current.toString()
        }
        return result
    }

    internal fun sanitizeAscii(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            when {
                ch == '\u2022' || ch == '\u00B7' -> sb.append('-')
                ch == '\u2013' || ch == '\u2014' -> sb.append('-')
                ch == '\n' || ch == '\r' || ch == '\t' -> sb.append(' ')
                ch.code in 0x20..0x7E -> sb.append(ch)
                else -> sb.append('?')
            }
        }
        return sb.toString()
    }
}
