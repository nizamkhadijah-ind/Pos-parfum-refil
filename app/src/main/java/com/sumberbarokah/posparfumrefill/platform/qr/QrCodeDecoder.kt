package com.sumberbarokah.posparfumrefill.platform.qr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import com.google.zxing.BinaryBitmap
import com.google.zxing.ChecksumException
import com.google.zxing.DecodeHintType
import com.google.zxing.FormatException
import com.google.zxing.LuminanceSource
import com.google.zxing.NotFoundException
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import java.nio.charset.StandardCharsets

internal sealed interface QrDecodeResult {
    data class Success(val rawText: String) : QrDecodeResult
    data class Failure(val message: String) : QrDecodeResult
}

internal object QrCodeDecoder {

    private const val MAX_DECODE_DIMENSION_PX = 1440

    private val decodeHints: Map<DecodeHintType, Any> = mapOf(
        DecodeHintType.TRY_HARDER to true,
        DecodeHintType.CHARACTER_SET to StandardCharsets.UTF_8.name()
    )

    fun decodeUri(context: Context, uri: Uri): QrDecodeResult {
        var bitmap: Bitmap? = null
        return try {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = false
                val srcW = info.size.width
                val srcH = info.size.height
                val maxSide = maxOf(srcW, srcH)
                if (maxSide > MAX_DECODE_DIMENSION_PX && maxSide > 0) {
                    val scale = MAX_DECODE_DIMENSION_PX.toFloat() / maxSide.toFloat()
                    decoder.setTargetSize(
                        (srcW * scale).toInt().coerceAtLeast(1),
                        (srcH * scale).toInt().coerceAtLeast(1)
                    )
                }
            }
            decodeBitmap(bitmap)
        } catch (_: Exception) {
            QrDecodeResult.Failure("Gambar tidak dapat dibuka. Pastikan berkas gambar valid lalu coba lagi.")
        } finally {
            bitmap?.recycle()
        }
    }

    fun decodeBitmap(bitmap: Bitmap): QrDecodeResult {
        val working = scaleDownIfNeeded(bitmap)
        return try {
            val width = working.width
            val height = working.height
            if (width <= 0 || height <= 0) {
                return QrDecodeResult.Failure("Ukuran gambar tidak valid untuk pemindaian QR.")
            }
            val pixels = IntArray(width * height)
            working.getPixels(pixels, 0, width, 0, 0, width, height)
            val source = RGBLuminanceSource(width, height, pixels)
            val decoded = decodeLuminanceSource(source)
            if (decoded != null && decoded.isNotBlank()) {
                QrDecodeResult.Success(decoded.trim())
            } else {
                QrDecodeResult.Failure("Kode QR tidak terdeteksi pada gambar yang dipilih.")
            }
        } catch (_: Exception) {
            QrDecodeResult.Failure("Gambar tidak dapat dipindai sebagai kode QR.")
        } finally {
            if (working !== bitmap) {
                working.recycle()
            }
        }
    }

    fun decodeYuvLuminance(
        yPlane: ByteArray,
        width: Int,
        height: Int
    ): String? {
        if (width <= 0 || height <= 0 || yPlane.size < width * height) return null
        val source = PlanarYUVLuminanceSource(
            yPlane,
            width,
            height,
            0,
            0,
            width,
            height,
            false
        )
        return decodeLuminanceSource(source)?.trim()?.takeIf { it.isNotBlank() }
    }

    private fun decodeLuminanceSource(source: LuminanceSource): String? {
        val reader = QRCodeReader()
        val hybrid = BinaryBitmap(HybridBinarizer(source))
        try {
            return reader.decode(hybrid, decodeHints).text
        } catch (_: NotFoundException) {
            // Try fallback binarizer below
        } catch (_: ChecksumException) {
            // Try fallback binarizer below
        } catch (_: FormatException) {
            // Try fallback binarizer below
        }

        reader.reset()
        val histogram = BinaryBitmap(GlobalHistogramBinarizer(source))
        return try {
            reader.decode(histogram, decodeHints).text
        } catch (_: NotFoundException) {
            null
        } catch (_: ChecksumException) {
            null
        } catch (_: FormatException) {
            null
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap): Bitmap {
        val maxSide = maxOf(bitmap.width, bitmap.height)
        val needsScale = maxSide > MAX_DECODE_DIMENSION_PX
        val needsSoftwareConfig = bitmap.config != Bitmap.Config.ARGB_8888
        if (!needsScale && !needsSoftwareConfig) {
            return bitmap
        }
        val targetWidth: Int
        val targetHeight: Int
        if (needsScale && maxSide > 0) {
            val ratio = MAX_DECODE_DIMENSION_PX.toFloat() / maxSide.toFloat()
            targetWidth = (bitmap.width * ratio).toInt().coerceAtLeast(1)
            targetHeight = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        } else {
            targetWidth = bitmap.width
            targetHeight = bitmap.height
        }
        val scaled = Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
        return if (scaled.config == Bitmap.Config.ARGB_8888) {
            scaled
        } else {
            val copy = scaled.copy(Bitmap.Config.ARGB_8888, false)
            if (scaled !== bitmap) scaled.recycle()
            copy
        }
    }
}
