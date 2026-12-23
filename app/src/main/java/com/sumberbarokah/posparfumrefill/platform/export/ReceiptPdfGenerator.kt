package com.sumberbarokah.posparfumrefill.platform.export

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptConstants
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptFormatter
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptPaperWidth
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptSnapshot
import com.sumberbarokah.posparfumrefill.domain.receipt.ThermalLineAlign
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import java.io.IOException
import java.io.OutputStream

/**
 * Generator PDF struk lokal berbasis Android `PdfDocument` (tanpa dependency eksternal / jaringan).
 * Menulis langsung ke OutputStream pilihan pengguna melalui Storage Access Framework (SAF).
 */
class ReceiptPdfGenerator(
    private val context: Context
) {
    fun exportToUri(
        uri: Uri,
        snapshot: ReceiptSnapshot,
        isCopy: Boolean,
        paperWidth: ReceiptPaperWidth = ReceiptPaperWidth.MM_58
    ): DomainResult<Unit> {
        return try {
            val stream = context.contentResolver.openOutputStream(uri, "wt")
                ?: return DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Tidak dapat membuka lokasi penyimpanan PDF yang dipilih."
                )
            stream.use { out ->
                writePdf(out, snapshot, isCopy, paperWidth)
            }
            DomainResult.Success(Unit)
        } catch (_: SecurityException) {
            DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Izin menulis ke lokasi PDF yang dipilih ditolak."
            )
        } catch (_: IOException) {
            DomainResult.Failure(
                code = ErrorCode.STORAGE_FULL,
                safeMessage = "Gagal menyimpan file PDF struk. Pastikan ruang penyimpanan cukup. Transaksi tetap tersimpan aman.",
                retryable = true
            )
        } catch (_: Throwable) {
            DomainResult.Failure(
                code = ErrorCode.UNKNOWN_ERROR,
                safeMessage = "Gagal membuat dokumen PDF struk. Transaksi tetap tersimpan aman."
            )
        }
    }

    fun writePdf(
        outputStream: OutputStream,
        snapshot: ReceiptSnapshot,
        isCopy: Boolean,
        paperWidth: ReceiptPaperWidth = ReceiptPaperWidth.MM_58
    ) {
        val lines = ReceiptFormatter.buildThermalLines(
            snapshot = snapshot,
            paperWidth = if (paperWidth == ReceiptPaperWidth.MM_80) ReceiptPaperWidth.MM_80 else ReceiptPaperWidth.MM_58,
            isCopy = isCopy
        )

        val pageWidth = if (paperWidth == ReceiptPaperWidth.MM_80) 420 else 320
        val paddingX = 18f
        val topMargin = 24f
        val bottomMargin = 28f
        val normalLineHeight = 14f
        val bigLineHeight = 19f

        val copyBannerExtra = if (isCopy) 26f else 0f
        val privacyWrapped = if (!snapshot.customerContactSnapshot.isNullOrBlank()) {
            ReceiptFormatter.wrapText(
                ReceiptConstants.PRIVACY_CONTACT_NOTE,
                if (paperWidth == ReceiptPaperWidth.MM_80) 64 else 46
            )
        } else {
            emptyList()
        }
        val privacyExtra = if (privacyWrapped.isNotEmpty()) {
            16f + (privacyWrapped.size * 11f)
        } else {
            0f
        }
        val estimatedHeight = (
            topMargin + copyBannerExtra +
                lines.sumOf { (if (it.doubleHeight) bigLineHeight else normalLineHeight).toDouble() }.toFloat() +
                privacyExtra + bottomMargin
            ).toInt().coerceAtLeast(240)

        val document = PdfDocument()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, estimatedHeight, 1).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas

            canvas.drawColor(Color.WHITE)

            var y = topMargin

            if (isCopy) {
                val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#FEF3C7")
                    style = Paint.Style.FILL
                }
                val badgeBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#D97706")
                    style = Paint.Style.STROKE
                    strokeWidth = 1f
                }
                canvas.drawRect(paddingX, y - 10f, pageWidth - paddingX, y + 12f, badgePaint)
                canvas.drawRect(paddingX, y - 10f, pageWidth - paddingX, y + 12f, badgeBorder)
                val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#92400E")
                    textSize = 10f
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(
                    "${ReceiptConstants.LABEL_COPY} - CETAK / EKSPOR ULANG",
                    pageWidth / 2f,
                    y + 4f,
                    badgeTextPaint
                )
                y += 26f
            }

            val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#111827")
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            }
            val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#111827")
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }

            for (line in lines) {
                val paint = if (line.bold) boldPaint else basePaint
                paint.textSize = if (line.doubleHeight) 11.5f else 8.8f
                val step = if (line.doubleHeight) bigLineHeight else normalLineHeight
                if (line.align == ThermalLineAlign.CENTER) {
                    paint.textAlign = Paint.Align.CENTER
                    canvas.drawText(line.text, pageWidth / 2f, y + step * 0.65f, paint)
                } else {
                    paint.textAlign = Paint.Align.LEFT
                    canvas.drawText(line.text, paddingX, y + step * 0.65f, paint)
                }
                y += step
            }

            if (privacyWrapped.isNotEmpty()) {
                val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#4B5563")
                    textSize = 7f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                    textAlign = Paint.Align.CENTER
                }
                y += 10f
                for (wLine in privacyWrapped) {
                    canvas.drawText(wLine, pageWidth / 2f, y + 6f, notePaint)
                    y += 10f
                }
            }

            document.finishPage(page)
            document.writeTo(outputStream)
            outputStream.flush()
        } finally {
            document.close()
        }
    }
}
