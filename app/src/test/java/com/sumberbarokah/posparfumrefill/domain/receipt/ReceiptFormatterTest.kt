package com.sumberbarokah.posparfumrefill.domain.receipt

import com.sumberbarokah.posparfumrefill.domain.checkout.SaleTransactionStatus
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentMethod
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class ReceiptFormatterTest {

    private val zoneUtc = ZoneId.of("UTC")

    private fun sampleSnapshot(
        includeCustomer: Boolean = true,
        includeRefund: Boolean = false
    ) = ReceiptSnapshot(
        transactionId = "tx-fmt-1",
        transactionNumber = "TRX/2026/0001",
        status = if (includeRefund) SaleTransactionStatus.PARTIALLY_REFUNDED else SaleTransactionStatus.SETTLED,
        settledAtEpochMillis = 1_767_000_000_000L,
        storeNameSnapshot = "Toko Parfum Barokah",
        storeAddressSnapshot = "Jl. Melati No. 12 Bandung",
        storePhoneSnapshot = "08123456789",
        cashierNameSnapshot = "Kasir Siti",
        customerMemberNumberSnapshot = if (includeCustomer) "MBR-001" else null,
        customerNameSnapshot = if (includeCustomer) "Budi Santoso" else null,
        customerContactSnapshot = if (includeCustomer) "08987654321" else null,
        grossTotal = Rupiah(110_000L),
        discountTotal = Rupiah(10_000L),
        grandTotal = Rupiah(100_000L),
        discount = ReceiptDiscountSummary("Promo Akhir Tahun", Rupiah(10_000L)),
        lines = listOf(
            ReceiptItemLine(
                lineOrder = 0,
                itemType = SaleItemType.REFILL,
                itemNameSnapshot = "Oud Royal • Premium",
                quantity = 1,
                unitType = UnitType.ML,
                unitPriceSnapshot = Rupiah(3_000L),
                subtotal = Rupiah(90_000L),
                discountAllocated = Rupiah(9_000L),
                netTotal = Rupiah(81_000L),
                components = listOf(
                    ReceiptComponentLine("Bibit Oud", 50, 15, Rupiah(3_000L), Rupiah(45_000L), 1),
                    ReceiptComponentLine("Alkohol Absol", 50, 15, Rupiah(3_000L), Rupiah(45_000L), 1)
                ),
                services = listOf(
                    ReceiptFreeServiceLine(
                        serviceNameSnapshot = "Cuci botol gratis",
                        customerDisplayLabel = ReceiptConstants.DEFAULT_FREE_WASH_LABEL,
                        bottleCount = 1
                    )
                )
            ),
            ReceiptItemLine(
                lineOrder = 1,
                itemType = SaleItemType.BOTTLE,
                itemNameSnapshot = "Botol Kaca 30ml",
                quantity = 2,
                unitType = UnitType.UNIT,
                unitPriceSnapshot = Rupiah(10_000L),
                subtotal = Rupiah(20_000L),
                discountAllocated = Rupiah(1_000L),
                netTotal = Rupiah(19_000L),
                components = emptyList(),
                services = emptyList()
            )
        ),
        payments = listOf(
            ReceiptPaymentLine(PaymentMethod.CASH, Rupiah(60_000L), null, PaymentStatus.CONFIRMED),
            ReceiptPaymentLine(PaymentMethod.QRIS, Rupiah(40_000L), "QR-991", PaymentStatus.RECORDED)
        ),
        refunds = if (includeRefund) {
            listOf(ReceiptRefundSummary("RFD-0001", 1_767_003_600_000L, Rupiah(10_000L), "Botol retak"))
        } else {
            emptyList()
        }
    )

    @Test
    fun formatRupiah_andSuggestedFileName_workDeterministically() {
        assertEquals("Rp 0", ReceiptFormatter.formatRupiah(Rupiah(0L)))
        assertEquals("Rp 100.000", ReceiptFormatter.formatRupiah(Rupiah(100_000L)))
        assertEquals("Rp 1.250.000", ReceiptFormatter.formatRupiah(Rupiah(1_250_000L)))

        val snap = sampleSnapshot()
        assertEquals("Struk_TRX_2026_0001.pdf", ReceiptFormatter.suggestedPdfFileName(snap, isCopy = false))
        assertEquals("Struk_TRX_2026_0001_SALINAN.pdf", ReceiptFormatter.suggestedPdfFileName(snap, isCopy = true))
    }

    @Test
    fun tc071_shareTextContainsSnapshotDetails_privacyNote_andNoInternalCostOrMethanolVolume() {
        val text = ReceiptFormatter.buildShareText(sampleSnapshot(), isCopy = false, zoneId = zoneUtc)

        assertFalse(text.contains("*** SALINAN ***"))
        assertTrue(text.contains("Toko Parfum Barokah"))
        assertTrue(text.contains("Kasir Siti"))
        assertTrue(text.contains("TRX/2026/0001"))
        assertTrue(text.contains("MBR-001"))
        assertTrue(text.contains("Budi Santoso"))
        assertTrue(text.contains("Bibit Oud: 15 ml (50%)"))
        assertTrue(text.contains("Cuci botol gratis (Gratis)"))
        assertTrue(text.contains("Promo Akhir Tahun"))
        assertTrue(text.contains("Tunai: Rp 60.000"))
        assertTrue(text.contains("QRIS (QR-991): Rp 40.000"))
        assertTrue(text.contains(ReceiptConstants.PRIVACY_CONTACT_NOTE))

        val lower = text.lowercase()
        assertFalse(lower.contains("hpp"))
        assertFalse(lower.contains("modal"))
        assertFalse(lower.contains("metanol"))
        assertFalse(lower.contains("methanol"))
    }

    @Test
    fun tc074_copyReceiptClearlyMarksSalinan_inShareThermalAndEscPos() {
        val snap = sampleSnapshot(includeRefund = true)
        val shareText = ReceiptFormatter.buildShareText(snap, isCopy = true, zoneId = zoneUtc)
        assertTrue(shareText.startsWith("*** SALINAN ***"))
        assertTrue(shareText.contains("RFD-0001"))

        val lines58 = ReceiptFormatter.buildThermalLines(snap, ReceiptPaperWidth.MM_58, isCopy = true, zoneId = zoneUtc)
        val lines80 = ReceiptFormatter.buildThermalLines(snap, ReceiptPaperWidth.MM_80, isCopy = true, zoneId = zoneUtc)

        assertTrue(lines58.first().text.contains("SALINAN"))
        assertTrue(lines58.last().text.contains("SALINAN"))
        assertTrue(lines58.all { it.text.length <= ReceiptPaperWidth.MM_58.maxCharsPerLine })
        assertTrue(lines80.all { it.text.length <= ReceiptPaperWidth.MM_80.maxCharsPerLine })

        val escPos = ReceiptFormatter.encodeEscPos(snap, ReceiptPaperWidth.MM_58, isCopy = true, zoneId = zoneUtc)
        // Starts with ESC @ (0x1B, 0x40)
        assertEquals(0x1B.toByte(), escPos[0])
        assertEquals(0x40.toByte(), escPos[1])
        // Ends with GS V B 0 partial cut
        assertEquals(0x1D.toByte(), escPos[escPos.size - 4])
        assertEquals(0x56.toByte(), escPos[escPos.size - 3])
        assertEquals(0x42.toByte(), escPos[escPos.size - 2])
        assertEquals(0x00.toByte(), escPos[escPos.size - 1])

        val printable = String(escPos, Charsets.US_ASCII)
        assertTrue(printable.contains("SALINAN"))
        assertTrue(printable.contains("Oud Royal - Premium")) // bullet sanitized to ASCII '-'
        assertFalse(printable.lowercase().contains("metanol"))
        assertFalse(printable.lowercase().contains("hpp"))
    }

    @Test
    fun sanitizeAscii_replacesNonAsciiWithoutBreakingEscPos() {
        val cleaned = ReceiptFormatter.sanitizeAscii("Parfum • Luxury — Café\nTest")
        assertEquals("Parfum - Luxury - Caf? Test", cleaned)
    }

    @Test
    fun walkInPelangganUmumSentinel_isOmittedFromReceiptOutput_whenNoMemberOrContact() {
        val walkIn = sampleSnapshot(includeCustomer = false).copy(
            customerMemberNumberSnapshot = null,
            customerNameSnapshot = "Pelanggan Umum",
            customerContactSnapshot = null
        )
        assertFalse(walkIn.hasCustomerSnapshot)
        assertEquals(null, walkIn.displayCustomerName)

        val share = ReceiptFormatter.buildShareText(walkIn, isCopy = false, zoneId = zoneUtc)
        assertFalse(share.contains("Pelanggan Umum"))
        assertFalse(share.contains("Pelanggan    :"))
        assertFalse(share.contains(ReceiptConstants.PRIVACY_CONTACT_NOTE))

        val thermal = ReceiptFormatter.buildThermalLines(walkIn, ReceiptPaperWidth.MM_58, isCopy = false, zoneId = zoneUtc)
        assertFalse(thermal.any { it.text.contains("Pelanggan") })
    }

    @Test
    fun longStoreHeaderComponentsDiscountAndPayment_wrapCleanlyWithin58mmAnd80mmWithoutDroppingData() {
        val longSnap = sampleSnapshot(includeCustomer = true, includeRefund = true).copy(
            storeNameSnapshot = "Rumah Parfum Refill Sumber Barokah Nusantara Jaya Abadi",
            storeAddressSnapshot = "Jl. Raya Kebayoran Lama Nomor 123 Blok C4 Jakarta Selatan",
            storePhoneSnapshot = "0812-3456-7890 / 0819-8765-4321",
            discount = ReceiptDiscountSummary("Promo Spesial Member Loyalitas Akhir Tahun", Rupiah(10_000L)),
            lines = listOf(
                ReceiptItemLine(
                    lineOrder = 0,
                    itemType = SaleItemType.REFILL,
                    itemNameSnapshot = "Royal Extrait Oud Saffron Super Intense 30ml",
                    quantity = 1,
                    unitType = UnitType.ML,
                    unitPriceSnapshot = Rupiah(15_000L),
                    subtotal = Rupiah(450_000L),
                    discountAllocated = Rupiah(10_000L),
                    netTotal = Rupiah(440_000L),
                    components = listOf(
                        ReceiptComponentLine("Bibit Oud Royal Prestige Import", 60, 18, Rupiah(15_000L), Rupiah(270_000L), 2),
                        ReceiptComponentLine("Alkohol Absolute Cosmetic Grade", 40, 12, Rupiah(15_000L), Rupiah(180_000L), 2)
                    ),
                    services = listOf(
                        ReceiptFreeServiceLine(
                            serviceNameSnapshot = "Cuci botol gratis",
                            customerDisplayLabel = ReceiptConstants.DEFAULT_FREE_WASH_LABEL,
                            bottleCount = 1
                        )
                    )
                )
            ),
            payments = listOf(
                ReceiptPaymentLine(PaymentMethod.TRANSFER, Rupiah(440_000L), "BCA-REF-20261223-XYZ987654", PaymentStatus.RECORDED)
            )
        )

        val share = ReceiptFormatter.buildShareText(longSnap, isCopy = false, zoneId = zoneUtc)
        assertTrue(share.contains("Racikan v2"))
        assertTrue(share.contains("18 ml (60%) (Rp 270.000)"))
        assertTrue(share.contains("12 ml (40%) (Rp 180.000)"))

        listOf(ReceiptPaperWidth.MM_58, ReceiptPaperWidth.MM_80).forEach { width ->
            val lines = ReceiptFormatter.buildThermalLines(longSnap, width, isCopy = false, zoneId = zoneUtc)
            assertTrue(
                "Found line wider than ${width.maxCharsPerLine} on ${width.label}: " +
                    lines.firstOrNull { it.text.length > width.maxCharsPerLine }?.text,
                lines.all { it.text.length <= width.maxCharsPerLine }
            )
            val joined = lines.joinToString(" ") { it.text.trim() }
            assertTrue(joined.contains("Sumber Barokah"))
            assertTrue(joined.contains("v2"))
            assertTrue(joined.contains("60%"))
            assertTrue(joined.contains("Rp 270.000"))
            assertTrue(joined.contains("40%"))
            assertTrue(joined.contains("Rp 180.000"))
            assertTrue(joined.contains("-Rp 10.000"))
            assertTrue(joined.contains("Rp 440.000"))
        }
    }
}
