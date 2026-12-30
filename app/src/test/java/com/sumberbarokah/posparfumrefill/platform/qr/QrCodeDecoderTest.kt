package com.sumberbarokah.posparfumrefill.platform.qr

import android.graphics.Bitmap
import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class QrCodeDecoderTest {

    @Test
    fun decodeBitmap_encodedWireResponse_returnsExactPayload() {
        val samplePayload = "POSQR-RES|v2|res-001|req-001|ch-001|pos-parfum-matrix|tenant-001|dev-001|ACTIVE|PREMIUM|1760000000000|SIGABC"
        val encoded = QrCodeEncoder.encode(samplePayload) as QrCodeEncodeResult.Success
        val bitmap = renderMatrixToAndroidBitmap(encoded.matrix, scale = 4)

        val result = QrCodeDecoder.decodeBitmap(bitmap)

        assertTrue(result is QrDecodeResult.Success)
        assertEquals(samplePayload, (result as QrDecodeResult.Success).rawText)
    }

    @Test
    fun decodeBitmap_blankWhiteBitmap_returnsFailure() {
        val blank = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.WHITE)
        }

        val result = QrCodeDecoder.decodeBitmap(blank)

        assertTrue(result is QrDecodeResult.Failure)
    }

    @Test
    fun decodeYuvLuminance_encodedWireResponse_returnsExactPayload() {
        val samplePayload = "POSQR-RES|v1|res-002|req-002|ch-002|pos-parfum-matrix|tenant-002|dev-002|DEMO"
        val encoded = QrCodeEncoder.encode(samplePayload) as QrCodeEncodeResult.Success
        val (yPlane, width, height) = renderMatrixToYPlane(encoded.matrix, scale = 4)

        val decoded = QrCodeDecoder.decodeYuvLuminance(yPlane, width, height)

        assertEquals(samplePayload, decoded)
    }

    @Test
    fun decodeYuvLuminance_invalidDimensions_returnsNull() {
        assertNull(QrCodeDecoder.decodeYuvLuminance(ByteArray(10), width = 0, height = 10))
        assertNull(QrCodeDecoder.decodeYuvLuminance(ByteArray(10), width = 10, height = 10))
    }

    private fun renderMatrixToAndroidBitmap(matrix: QrCodeMatrix, scale: Int): Bitmap {
        val margin = QrCodeEncoder.DEFAULT_QUIET_ZONE_MODULES
        val totalModules = matrix.size + margin * 2
        val sizePx = totalModules * scale
        val pixels = IntArray(sizePx * sizePx) { Color.WHITE }
        for (my in 0 until matrix.size) {
            for (mx in 0 until matrix.size) {
                if (matrix[mx, my]) {
                    val startX = (mx + margin) * scale
                    val startY = (my + margin) * scale
                    for (dy in 0 until scale) {
                        for (dx in 0 until scale) {
                            pixels[(startY + dy) * sizePx + (startX + dx)] = Color.BLACK
                        }
                    }
                }
            }
        }
        return Bitmap.createBitmap(pixels, sizePx, sizePx, Bitmap.Config.ARGB_8888)
    }

    private fun renderMatrixToYPlane(matrix: QrCodeMatrix, scale: Int): Triple<ByteArray, Int, Int> {
        val margin = QrCodeEncoder.DEFAULT_QUIET_ZONE_MODULES
        val totalModules = matrix.size + margin * 2
        val sizePx = totalModules * scale
        val yPlane = ByteArray(sizePx * sizePx) { 0xFF.toByte() }
        for (my in 0 until matrix.size) {
            for (mx in 0 until matrix.size) {
                if (matrix[mx, my]) {
                    val startX = (mx + margin) * scale
                    val startY = (my + margin) * scale
                    for (dy in 0 until scale) {
                        for (dx in 0 until scale) {
                            yPlane[(startY + dy) * sizePx + (startX + dx)] = 0x00
                        }
                    }
                }
            }
        }
        return Triple(yPlane, sizePx, sizePx)
    }
}
