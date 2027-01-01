package com.sumberbarokah.posparfumrefill.platform.qr

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.google.zxing.EncodeHintType
import com.google.zxing.WriterException
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.decoder.Mode
import com.google.zxing.qrcode.encoder.Encoder
import com.sumberbarokah.posparfumrefill.domain.license.Base45Codec
import com.sumberbarokah.posparfumrefill.domain.license.QrPayloadSerializer
import java.nio.charset.StandardCharsets

internal data class QrCodeMatrix(
    val size: Int,
    val modules: BooleanArray
) {
    init {
        require(size > 0) { "Ukuran matriks QR harus lebih dari nol." }
        require(modules.size == size * size) { "Jumlah modul matriks QR tidak konsisten." }
    }

    operator fun get(x: Int, y: Int): Boolean = modules[y * size + x]

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is QrCodeMatrix) return false
        return size == other.size && modules.contentEquals(other.modules)
    }

    override fun hashCode(): Int {
        var result = size
        result = 31 * result + modules.contentHashCode()
        return result
    }
}

internal data class QrCodeEncodeMetadata(
    val version: Int,
    val errorCorrectionLevel: ErrorCorrectionLevel,
    val mode: Mode,
    val matrixDimension: Int
)

internal sealed interface QrCodeEncodeResult {
    data class Success(
        val matrix: QrCodeMatrix,
        val metadata: QrCodeEncodeMetadata? = null
    ) : QrCodeEncodeResult

    data class Failure(val message: String) : QrCodeEncodeResult
}

internal object QrCodeEncoder {
    const val DEFAULT_QUIET_ZONE_MODULES = 4

    private const val COLOR_BLACK = 0xFF000000.toInt()
    private const val COLOR_WHITE = 0xFFFFFFFF.toInt()

    fun encode(payload: String): QrCodeEncodeResult {
        if (payload.isBlank()) {
            return QrCodeEncodeResult.Failure(
                "Payload permintaan QR kosong sehingga QR Code tidak dapat dibuat."
            )
        }

        val byteCount = payload.toByteArray(StandardCharsets.UTF_8).size
        if (byteCount > QrPayloadSerializer.MAX_QR_PAYLOAD_BYTES) {
            return QrCodeEncodeResult.Failure(
                "Ukuran payload permintaan QR melebihi batas maksimum untuk dirender menjadi QR Code."
            )
        }

        return encodeWithLevel(payload, ErrorCorrectionLevel.M)
            ?: encodeWithLevel(payload, ErrorCorrectionLevel.L)
            ?: QrCodeEncodeResult.Failure(
                "QR Code gagal dibuat dari payload permintaan. Silakan coba buat ulang permintaan QR."
            )
    }

    fun toImageBitmap(
        matrix: QrCodeMatrix,
        quietZoneModules: Int = DEFAULT_QUIET_ZONE_MODULES
    ): ImageBitmap {
        val margin = quietZoneModules.coerceAtLeast(DEFAULT_QUIET_ZONE_MODULES)
        val totalSize = matrix.size + margin * 2
        val pixels = IntArray(totalSize * totalSize) { COLOR_WHITE }

        for (y in 0 until matrix.size) {
            val dstRowOffset = (y + margin) * totalSize + margin
            for (x in 0 until matrix.size) {
                if (matrix[x, y]) {
                    pixels[dstRowOffset + x] = COLOR_BLACK
                }
            }
        }

        val bitmap = Bitmap.createBitmap(pixels, totalSize, totalSize, Bitmap.Config.ARGB_8888)
        return bitmap.asImageBitmap()
    }

    private fun encodeWithLevel(
        payload: String,
        level: ErrorCorrectionLevel
    ): QrCodeEncodeResult.Success? {
        return try {
            val hints = buildMap<EncodeHintType, Any> {
                put(EncodeHintType.ERROR_CORRECTION, level)
                if (!Base45Codec.isValidAlphabetString(payload)) {
                    put(EncodeHintType.CHARACTER_SET, StandardCharsets.UTF_8.name())
                }
            }
            val qrCode = Encoder.encode(payload, level, hints)
            val byteMatrix = qrCode.matrix ?: return null
            val width = byteMatrix.width
            val height = byteMatrix.height
            if (width <= 0 || width != height) {
                return null
            }
            val modules = BooleanArray(width * height)
            for (y in 0 until height) {
                val rowOffset = y * width
                for (x in 0 until width) {
                    modules[rowOffset + x] = byteMatrix.get(x, y).toInt() == 1
                }
            }
            QrCodeEncodeResult.Success(
                matrix = QrCodeMatrix(size = width, modules = modules),
                metadata = QrCodeEncodeMetadata(
                    version = qrCode.version.versionNumber,
                    errorCorrectionLevel = qrCode.ecLevel,
                    mode = qrCode.mode,
                    matrixDimension = width
                )
            )
        } catch (_: WriterException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}
