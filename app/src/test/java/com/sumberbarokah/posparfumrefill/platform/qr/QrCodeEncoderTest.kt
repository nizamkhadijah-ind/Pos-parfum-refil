package com.sumberbarokah.posparfumrefill.platform.qr

import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.sumberbarokah.posparfumrefill.domain.license.QrLicenseRequest
import com.sumberbarokah.posparfumrefill.domain.license.QrPayloadSerializer
import com.sumberbarokah.posparfumrefill.domain.license.QrRequestType
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets
import java.util.Base64

class QrCodeEncoderTest {

    @Test
    fun encode_v1RequestPayload_decodesBackToExactWireString() {
        val request = QrLicenseRequest(
            schemaVersion = "v1",
            requestId = "req-v1-001",
            challengeId = "ch-v1-abc123",
            issuedAtEpochMillis = 1_760_000_000_000L,
            expiresAtEpochMillis = 1_760_000_600_000L,
            productId = "pos-parfum-matrix",
            tenantId = TenantId("tenant-001"),
            deviceId = DeviceId("dev-001"),
            deviceFingerprint = "fp-hash-001",
            requestType = QrRequestType.ACTIVATE_TRIAL,
            currentSequence = 0L
        )
        val wire = QrPayloadSerializer.encodeRequestToWire(request)

        val result = QrCodeEncoder.encode(wire)
        assertTrue(result is QrCodeEncodeResult.Success)
        val matrix = (result as QrCodeEncodeResult.Success).matrix

        val decoded = decodeMatrixWithQuietZone(matrix)
        assertEquals(wire, decoded)
        assertTrue(decoded.startsWith("POSQR-REQ|v1|"))
    }

    @Test
    fun encode_v2RequestPayload_decodesBackToExactWireString() {
        val sampleSpki = Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(91) { (it + 1).toByte() })
        val sampleSig = ByteArray(71) { (it + 7).toByte() }
        val request = QrLicenseRequest(
            schemaVersion = "v2",
            requestId = "req-v2-001",
            challengeId = "ch-v2-xyz987",
            issuedAtEpochMillis = 1_760_000_000_000L,
            expiresAtEpochMillis = 1_760_000_600_000L,
            productId = "pos-parfum-matrix",
            tenantId = TenantId("tenant-002"),
            deviceId = DeviceId("dev-002"),
            deviceFingerprint = "fp-hash-002",
            requestType = QrRequestType.ACTIVATE_LICENSE,
            currentSequence = 4L,
            deviceSigningPublicKeySpkiB64 = sampleSpki,
            deviceSigningKeyFingerprintSha256 = "a".repeat(64),
            requestEcdhPublicKeySpkiB64 = sampleSpki,
            catalogVersion = "2026.12.28-prod.1",
            catalogAssetSha256 = "b".repeat(64),
            pairingCode = "48291037",
            requestSignature = sampleSig
        )
        val wire = QrPayloadSerializer.encodeRequestToWire(request)

        val result = QrCodeEncoder.encode(wire)
        assertTrue(result is QrCodeEncodeResult.Success)
        val matrix = (result as QrCodeEncodeResult.Success).matrix

        val decoded = decodeMatrixWithQuietZone(matrix)
        assertEquals(wire, decoded)
        assertTrue(decoded.startsWith("POSQR-REQ|v2|"))
    }

    @Test
    fun encode_v3RequestPayload_usesAlphanumericModeAndErrorCorrectionM_andDecodesExactString() {
        val sampleSpki = Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(91) { (it + 1).toByte() })
        val sampleSig = ByteArray(71) { (it + 7).toByte() }
        val request = QrLicenseRequest(
            schemaVersion = "v2",
            requestId = "req-v3-001",
            challengeId = "ch-v3-xyz987",
            issuedAtEpochMillis = 1_760_000_000_000L,
            expiresAtEpochMillis = 1_760_000_600_000L,
            productId = "pos-parfum-matrix",
            tenantId = TenantId("tenant-003"),
            deviceId = DeviceId("dev-003"),
            deviceFingerprint = "fp-hash-003",
            requestType = QrRequestType.ACTIVATE_LICENSE,
            currentSequence = 4L,
            deviceSigningPublicKeySpkiB64 = sampleSpki,
            deviceSigningKeyFingerprintSha256 = "a".repeat(64),
            requestEcdhPublicKeySpkiB64 = sampleSpki,
            catalogVersion = "2026.12.28-prod.1",
            catalogAssetSha256 = "b".repeat(64),
            pairingCode = "48291037",
            requestSignature = sampleSig
        )
        val wireV3 = QrPayloadSerializer.encodeRequestForPos(request)
        assertTrue(wireV3.startsWith("POSQR3:"))

        val result = QrCodeEncoder.encode(wireV3)
        assertTrue(result is QrCodeEncodeResult.Success)
        val success = result as QrCodeEncodeResult.Success
        val metadata = requireNotNull(success.metadata)
        assertEquals(com.google.zxing.qrcode.decoder.Mode.ALPHANUMERIC, metadata.mode)
        assertEquals(com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.M, metadata.errorCorrectionLevel)

        val decoded = decodeMatrixWithQuietZone(success.matrix)
        assertEquals(wireV3, decoded)
    }

    @Test
    fun encode_blankPayload_returnsFailure() {
        assertTrue(QrCodeEncoder.encode("") is QrCodeEncodeResult.Failure)
        assertTrue(QrCodeEncoder.encode("   \n  ") is QrCodeEncodeResult.Failure)
    }

    @Test
    fun encode_oversizedPayload_returnsFailure() {
        val oversized = "A".repeat(QrPayloadSerializer.MAX_QR_PAYLOAD_BYTES + 1)
        val result = QrCodeEncoder.encode(oversized)
        assertTrue(result is QrCodeEncodeResult.Failure)
    }

    private fun decodeMatrixWithQuietZone(matrix: QrCodeMatrix): String {
        val margin = QrCodeEncoder.DEFAULT_QUIET_ZONE_MODULES
        val scale = 2
        val totalModules = matrix.size + margin * 2
        val width = totalModules * scale
        val pixels = IntArray(width * width) { 0xFFFFFFFF.toInt() }
        for (my in 0 until matrix.size) {
            for (mx in 0 until matrix.size) {
                if (matrix[mx, my]) {
                    val startX = (mx + margin) * scale
                    val startY = (my + margin) * scale
                    for (dy in 0 until scale) {
                        for (dx in 0 until scale) {
                            pixels[(startY + dy) * width + (startX + dx)] = 0xFF000000.toInt()
                        }
                    }
                }
            }
        }
        val source = RGBLuminanceSource(width, width, pixels)
        val bitmap = BinaryBitmap(HybridBinarizer(source))
        val hints = mapOf(DecodeHintType.CHARACTER_SET to StandardCharsets.UTF_8.name())
        return QRCodeReader().decode(bitmap, hints).text
    }
}
