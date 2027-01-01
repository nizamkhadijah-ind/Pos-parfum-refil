package com.sumberbarokah.posparfumrefill.domain.license

import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.decoder.Mode
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.tenant.DeviceFingerprintProvider
import com.sumberbarokah.posparfumrefill.platform.qr.EcdsaQrSignatureVerifier
import com.sumberbarokah.posparfumrefill.platform.qr.QrCodeEncodeResult
import com.sumberbarokah.posparfumrefill.platform.qr.QrCodeEncoder
import com.sumberbarokah.posparfumrefill.platform.qr.QrCodeMatrix
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import java.util.zip.Deflater
import java.util.zip.Inflater
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Pengujian komprehensif transport QR Request v3 ("POSQR3:" + Base45(ZLIB(canonicalRequestBytesV2))),
 * interoperabilitas kriptografi v2, encoder QR ZXing, batas keamanan dekompresi, dan golden fixture v3.
 *
 * Regenerasi golden fixture v3 dari jalur produksi POS:
 * `./gradlew :app:testDebugUnitTest -DregenerateQrV3GoldenVector=true --tests "*QrPosV3TransportAndInteropTest.generateAndVerifyV3GoldenVector"`
 */
class QrPosV3TransportAndInteropTest {

    private companion object {
        const val PRODUCT_ID = "pos-parfum-refill"
        const val TENANT_ID = "aaaaaaaa-bbbb-4ccc-8ddd-eeeeeeeeeeee"
        const val DEVICE_ID = "dev-interop-synthetic-0001"
        const val DEVICE_FINGERPRINT = "fp-synthetic-0123456789abcdef0123456789abcdef"
        const val REQUEST_ID = "22222222-3333-4444-8555-666666666666"
        const val RESPONSE_ID = "res-v3-interop-0001"
        const val LICENSE_ID = "lic-v3-interop-0001"
        const val ADMIN_KEY_ID = "adm-test-synthetic-p256-001"
        const val CATALOG_VERSION = "2026.12.30-synthetic.1"
        const val ISSUED_AT_MS = 1_767_052_800_000L
        const val TEN_MINUTES_MS = 10L * 60L * 1_000L
        const val THIRTY_DAYS_MS = 30L * 24L * 60L * 60L * 1_000L
        const val HKDF_INFO_PREFIX = "POS-CATALOG-KEY-WRAP-V2\n"

        const val V2_GOLDEN_VECTOR_PATH = "qr_interop/pos_qr_v2_request_golden_vector.json"
        const val V3_GOLDEN_VECTOR_PATH = "qr_interop/pos_qr_v3_request_golden_vector.json"

        val EXPECTED_REQUEST_V2_FIELD_ORDER = listOf(
            "schema_version",
            "request_id",
            "challenge_id",
            "issued_at",
            "expires_at",
            "product_id",
            "tenant_id",
            "device_id",
            "device_fingerprint",
            "request_type",
            "current_sequence",
            "device_signing_public_key_spki_b64",
            "device_signing_key_fingerprint_sha256",
            "request_ecdh_public_key_spki_b64",
            "catalog_version",
            "catalog_asset_sha256",
            "pairing_code",
            "request_signature_b64url",
        )

        val FORBIDDEN_SECRET_MARKERS = listOf(
            "BEGIN PRIVATE KEY",
            "BEGIN EC PRIVATE KEY",
            "PKCS8",
            "pkcs8",
            "\"private_key\"",
            "\"privateKey\"",
            "\"d_b64\"",
            "\"client_secret\"",
            "ECPrivateKey",
        )

        val CATALOG_ASSET_SHA256 = sha256Hex("synthetic-encrypted-catalog-asset-v1".toByteArray(StandardCharsets.UTF_8))

        fun sha256Hex(bytes: ByteArray): String =
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    }

    private fun generateEcP256KeyPair(): KeyPair {
        val generator = KeyPairGenerator.getInstance("EC")
        generator.initialize(ECGenParameterSpec("secp256r1"))
        return generator.generateKeyPair()
    }

    private fun b64UrlNoPad(bytes: ByteArray): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

    private fun b64Std(bytes: ByteArray): String =
        Base64.getEncoder().encodeToString(bytes)

    private fun resolveFixtureFile(relativePath: String): File {
        val moduleDir = when {
            File("src/main").isDirectory -> File(".")
            File("app/src/main").isDirectory -> File("app")
            else -> error("Direktori module app/src/main tidak ditemukan dari ${File(".").absolutePath}")
        }
        return File(moduleDir, "src/test/resources/$relativePath")
    }

    private fun loadFixtureText(relativePath: String): String {
        val file = resolveFixtureFile(relativePath)
        if (file.isFile) {
            return file.readText(StandardCharsets.UTF_8)
        }
        val stream = javaClass.classLoader?.getResourceAsStream(relativePath)
        if (stream != null) {
            return stream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
        }
        error("Fixture tidak ditemukan: $relativePath (dicari di ${file.absolutePath})")
    }

    private class SyntheticDeviceKeyProvider(
        val signingKeyPair: KeyPair,
    ) : PosQrDeviceKeyProvider {
        val ecdhKeyPairs = mutableMapOf<String, KeyPair>()
        val deletedRequestIds = mutableListOf<String>()

        override fun stableSigningIdentity(): PosQrDeviceSigningIdentity {
            val spki = signingKeyPair.public.encoded
            return PosQrDeviceSigningIdentity(
                publicKeySpkiB64Url = Base64.getUrlEncoder().withoutPadding().encodeToString(spki),
                fingerprintSha256 = sha256Hex(spki),
            )
        }

        override fun createRequestEcdhKeyPair(requestId: String): PosQrRequestEcdhIdentity {
            val kp = KeyPairGenerator.getInstance("EC").apply {
                initialize(ECGenParameterSpec("secp256r1"))
            }.generateKeyPair()
            ecdhKeyPairs[requestId] = kp
            return PosQrRequestEcdhIdentity(
                publicKeySpkiB64Url = Base64.getUrlEncoder().withoutPadding().encodeToString(kp.public.encoded),
            )
        }

        override fun signRequest(canonicalRequestBytes: ByteArray): ByteArray {
            val signer = Signature.getInstance(EcdsaQrSignatureVerifier.SUPPORTED_ALGORITHM)
            signer.initSign(signingKeyPair.private)
            signer.update(canonicalRequestBytes)
            return signer.sign()
        }

        override fun deleteRequestEcdhKeyPair(requestId: String) {
            deletedRequestIds.add(requestId)
            ecdhKeyPairs.remove(requestId)
        }
    }

    private class FakeDeviceFingerprintProvider : DeviceFingerprintProvider {
        override fun currentDeviceId(): DeviceId = DeviceId(DEVICE_ID)
        override fun currentDeviceFingerprint(): String = DEVICE_FINGERPRINT
    }

    private class InMemoryLicenseRepo : LicenseRepository {
        var state: LicenseStateRecord? = null
        val usedChallenges = mutableSetOf<Pair<TenantId, String>>()
        val usedSequences = mutableSetOf<Pair<TenantId, Long>>()

        override suspend fun getLicenseState(tenantId: TenantId): LicenseStateRecord? =
            state?.takeIf { it.tenantId == tenantId }

        override suspend fun isChallengeUsed(tenantId: TenantId, challengeId: String): Boolean =
            usedChallenges.contains(tenantId to challengeId)

        override suspend fun isSequenceUsed(tenantId: TenantId, sequenceNumber: Long): Boolean =
            usedSequences.contains(tenantId to sequenceNumber)

        override suspend fun applyVerifiedQrLicenseAtomic(
            newState: LicenseStateRecord,
            usedChallenge: UsedLicenseChallengeRecord,
            deviceBindingMutation: LicenseDeviceBindingMutation?,
            actorUserId: UserId?,
            auditAction: String,
            auditSummary: String,
        ): DomainResult<LicenseStateRecord> {
            if (!usedChallenges.add(usedChallenge.tenantId to usedChallenge.challengeId) ||
                !usedSequences.add(usedChallenge.tenantId to usedChallenge.sequenceNumber)
            ) {
                return DomainResult.Failure(ErrorCode.QR_REPLAY, "Replay terdeteksi.", retryable = false)
            }
            state = newState
            return DomainResult.Success(newState)
        }

        override suspend fun recordClockAnomalyAtomic(
            tenantId: TenantId,
            detectedAtEpochMillis: Long,
            reason: String,
        ): DomainResult<LicenseStateRecord> {
            val current = state ?: return DomainResult.Failure(
                ErrorCode.VALIDATION_ERROR,
                "Tidak ada state lisensi.",
                retryable = false,
            )
            return DomainResult.Success(current.copy(clockAnomaly = true).also { state = it })
        }
    }

    private class FixedChallengeSecureRandom(
        private val fixedBytes: ByteArray,
    ) : SecureRandom() {
        override fun nextBytes(bytes: ByteArray) {
            require(bytes.size <= fixedBytes.size)
            System.arraycopy(fixedBytes, 0, bytes, 0, bytes.size)
        }
    }

    private fun createLiveRequestV2(
        deviceKeys: SyntheticDeviceKeyProvider,
        repo: InMemoryLicenseRepo = InMemoryLicenseRepo(),
        nowMillis: Long = ISSUED_AT_MS,
        challengeBytes: ByteArray = ByteArray(32) { (it + 0x21).toByte() },
    ): QrLicenseRequest = runBlocking {
        val useCase = CreateQrLicenseRequestUseCase(
            productId = PRODUCT_ID,
            licenseRepository = repo,
            deviceFingerprintProvider = FakeDeviceFingerprintProvider(),
            clockProvider = ClockProvider { nowMillis },
            secureRandom = FixedChallengeSecureRandom(challengeBytes),
            idGenerator = { REQUEST_ID },
            deviceKeyProvider = deviceKeys,
            catalogMetadataProvider = PosQrCatalogMetadataProvider {
                DomainResult.Success(
                    PosQrCatalogAssetMetadata(
                        catalogVersion = CATALOG_VERSION,
                        catalogAssetSha256 = CATALOG_ASSET_SHA256,
                    ),
                )
            },
            requireDeviceV2 = true,
        )
        val result = useCase.execute(TenantId(TENANT_ID), QrRequestType.ACTIVATE_LICENSE)
        assertTrue("CreateQrLicenseRequestUseCase harus sukses: $result", result is DomainResult.Success)
        (result as DomainResult.Success).data
    }

    @Test
    fun base45_matchesRfc9285TestVectors_andBinaryRoundTrip() {
        // RFC 9285 Section 4.1 official test vectors
        assertEquals("BB8", Base45Codec.encode("AB".toByteArray(StandardCharsets.US_ASCII)))
        assertEquals("%69 VD92EX0", Base45Codec.encode("Hello!!".toByteArray(StandardCharsets.US_ASCII)))
        assertEquals("UJCLQE7W581", Base45Codec.encode("base-45".toByteArray(StandardCharsets.US_ASCII)))
        assertEquals("QED8WEX0", Base45Codec.encode("ietf!".toByteArray(StandardCharsets.US_ASCII)))

        assertArrayEquals("AB".toByteArray(StandardCharsets.US_ASCII), Base45Codec.decode("BB8").getOrThrow())
        assertArrayEquals("Hello!!".toByteArray(StandardCharsets.US_ASCII), Base45Codec.decode("%69 VD92EX0").getOrThrow())
        assertArrayEquals("base-45".toByteArray(StandardCharsets.US_ASCII), Base45Codec.decode("UJCLQE7W581").getOrThrow())
        assertArrayEquals("ietf!".toByteArray(StandardCharsets.US_ASCII), Base45Codec.decode("QED8WEX0").getOrThrow())

        // Exhaustive binary round-trip (odd and even lengths across all 256 byte values)
        val allBytesEven = ByteArray(256) { it.toByte() }
        val allBytesOdd = ByteArray(255) { (255 - it).toByte() }
        assertArrayEquals(allBytesEven, Base45Codec.decode(Base45Codec.encode(allBytesEven)).getOrThrow())
        assertArrayEquals(allBytesOdd, Base45Codec.decode(Base45Codec.encode(allBytesOdd)).getOrThrow())
    }

    @Test
    fun requestV3_compressesEncodesDecodes_identicallyToCanonicalV2_andVerifiesPairingAndSignature() {
        val deviceKeys = SyntheticDeviceKeyProvider(generateEcP256KeyPair())
        val request = createLiveRequestV2(deviceKeys)
        val expectedCanonical = QrPayloadSerializer.canonicalRequestBytes(request)

        // POS production path produces v3 ("POSQR3:" + Base45(ZLIB(canonicalV2)))
        val wireV3 = QrPayloadSerializer.encodeRequestForPos(request)
        assertTrue(wireV3.startsWith(QrPayloadSerializer.WIRE_PREFIX_REQ_V3))
        assertFalse(wireV3.contains('|'))
        assertFalse(wireV3.contains('_'))
        val body = wireV3.removePrefix(QrPayloadSerializer.WIRE_PREFIX_REQ_V3)
        assertTrue("Body v3 harus hanya memuat karakter Base45 RFC 9285", Base45Codec.isValidAlphabetString(body))

        // Jalur POS tetap mempertahankan fallback v1 untuk request schemaVersion v1
        val legacyV1 = request.copy(
            schemaVersion = "v1",
            deviceSigningPublicKeySpkiB64 = null,
            deviceSigningKeyFingerprintSha256 = null,
            requestEcdhPublicKeySpkiB64 = null,
            pairingCode = null,
            requestSignature = null,
            catalogVersion = null,
            catalogAssetSha256 = null,
        )
        val legacyWire = QrPayloadSerializer.encodeRequestForPos(legacyV1)
        assertTrue(legacyWire.startsWith("POSQR-REQ|v1|"))
        val decodedLegacy = QrPayloadSerializer.decodeRequestFromWire(legacyWire) as DomainResult.Success
        assertEquals(QrRequestTransportVersion.V1, decodedLegacy.data.transportVersion)

        val decodedResult = QrPayloadSerializer.decodeRequestFromWire(wireV3)
        assertTrue("Decode v3 harus sukses: $decodedResult", decodedResult is DomainResult.Success)
        val decoded = (decodedResult as DomainResult.Success).data

        assertEquals(QrRequestTransportVersion.V3, decoded.transportVersion)
        assertArrayEquals(expectedCanonical, decoded.canonicalBytes)
        assertEquals(request.schemaVersion, decoded.request.schemaVersion)
        assertEquals(request.requestId, decoded.request.requestId)
        assertEquals(request.challengeId, decoded.request.challengeId)
        assertEquals(request.tenantId, decoded.request.tenantId)
        assertEquals(request.deviceId, decoded.request.deviceId)
        assertEquals(request.pairingCode, decoded.request.pairingCode)
        assertArrayEquals(request.requestSignature, decoded.request.requestSignature)

        // Pairing dan ECDSA signature v2 tetap valid terhadap canonical bytes hasil dekompresi v3
        assertEquals(request.pairingCode, QrPayloadSerializer.computePairingCodeV2(decoded.request))
        val signingSpkiBytes = Base64.getUrlDecoder().decode(requireNotNull(decoded.request.deviceSigningPublicKeySpkiB64))
        assertEquals(sha256Hex(signingSpkiBytes), decoded.request.deviceSigningKeyFingerprintSha256)
        val verifier = EcdsaQrSignatureVerifier()
        val keyEntry = TrustedPublicKeyEntry(
            keyId = "device-key-test",
            algorithm = EcdsaQrSignatureVerifier.SUPPORTED_ALGORITHM,
            spkiPublicKeyBytes = signingSpkiBytes,
            revoked = false,
        )
        assertTrue(
            verifier.verify(
                payloadBytes = QrPayloadSerializer.canonicalRequestBytesForSignature(decoded.request),
                signatureBytes = requireNotNull(decoded.request.requestSignature),
                keyEntry = keyEntry,
            )
        )
    }

    @Test
    fun requestV3_negativeValidation_rejectsEmptyInvalidBase45CorruptTruncatedOversizedAndTrailingData() {
        val deviceKeys = SyntheticDeviceKeyProvider(generateEcP256KeyPair())
        val request = createLiveRequestV2(deviceKeys)
        val canonical = QrPayloadSerializer.canonicalRequestBytes(request)
        val compressed = ZlibTransportCodec.compress(canonical).getOrThrow()

        // 4. Payload kosong ditolak
        assertTrue(QrPayloadSerializer.decodeRequestFromWire("") is DomainResult.Failure)
        assertTrue(QrPayloadSerializer.decodeRequestFromWire("   \n ") is DomainResult.Failure)
        assertTrue(QrPayloadSerializer.decodeRequestFromWire("POSQR3:") is DomainResult.Failure)
        assertTrue(Base45Codec.decode("").isFailure)
        assertTrue(ZlibTransportCodec.compress(ByteArray(0)).isFailure)
        assertTrue(ZlibTransportCodec.decompress(ByteArray(0)).isFailure)

        // 5. Base45 tidak valid ditolak
        assertTrue(QrPayloadSerializer.decodeRequestFromWire("POSQR3:abc") is DomainResult.Failure) // lowercase
        assertTrue(QrPayloadSerializer.decodeRequestFromWire("POSQR3:AB|CD") is DomainResult.Failure) // non-RFC9285
        assertTrue(QrPayloadSerializer.decodeRequestFromWire("POSQR3:A") is DomainResult.Failure) // len % 3 == 1
        assertTrue(QrPayloadSerializer.decodeRequestFromWire("POSQR3::::") is DomainResult.Failure) // 3-char overflow > 65535
        assertTrue(QrPayloadSerializer.decodeRequestFromWire("POSQR3:06") is DomainResult.Failure) // 2-char overflow > 255

        // 6. ZLIB rusak atau terpotong ditolak
        val truncatedStream = compressed.copyOf(compressed.size / 2)
        assertTrue(ZlibTransportCodec.decompress(truncatedStream).isFailure)
        assertTrue(
            QrPayloadSerializer.decodeRequestFromWire("POSQR3:${Base45Codec.encode(truncatedStream)}") is DomainResult.Failure
        )

        val truncatedTrailer = compressed.copyOf(compressed.size - 1) // pototong Adler-32 trailer
        assertTrue(ZlibTransportCodec.decompress(truncatedTrailer).isFailure)
        assertTrue(
            QrPayloadSerializer.decodeRequestFromWire("POSQR3:${Base45Codec.encode(truncatedTrailer)}") is DomainResult.Failure
        )

        val corruptedBody = compressed.copyOf().also { it[compressed.size / 2] = (it[compressed.size / 2].toInt() xor 0xFF).toByte() }
        assertTrue(ZlibTransportCodec.decompress(corruptedBody).isFailure)
        assertTrue(
            QrPayloadSerializer.decodeRequestFromWire("POSQR3:${Base45Codec.encode(corruptedBody)}") is DomainResult.Failure
        )

        val rawDeflateWithoutZlibHeader = Deflater(Deflater.BEST_COMPRESSION, true).let { deflater ->
            try {
                deflater.setInput(canonical)
                deflater.finish()
                val out = ByteArrayOutputStream()
                val buf = ByteArray(1024)
                while (!deflater.finished()) {
                    val count = deflater.deflate(buf)
                    if (count > 0) out.write(buf, 0, count)
                }
                out.toByteArray()
            } finally {
                deflater.end()
            }
        }
        assertTrue(ZlibTransportCodec.decompress(rawDeflateWithoutZlibHeader).isFailure)
        assertTrue(
            QrPayloadSerializer.decodeRequestFromWire(
                "POSQR3:${Base45Codec.encode(rawDeflateWithoutZlibHeader)}"
            ) is DomainResult.Failure
        )

        // 7. Payload dekompresi lebih dari 4.096 byte ditolak (dan tepat 4.096 diterima oleh ZlibTransportCodec)
        val exactLimitPayload = ByteArray(4_096) { 'A'.code.toByte() }
        val exactCompressed = ZlibTransportCodec.compress(exactLimitPayload).getOrThrow()
        assertArrayEquals(exactLimitPayload, ZlibTransportCodec.decompress(exactCompressed).getOrThrow())

        val overLimitPayload = ByteArray(4_097) { 'A'.code.toByte() }
        assertTrue(ZlibTransportCodec.compress(overLimitPayload).isFailure)
        val compressed4097 = ZlibTransportCodec.compress(overLimitPayload, maxInputBytes = 8_192).getOrThrow()
        assertTrue(ZlibTransportCodec.decompress(compressed4097).isFailure)
        assertTrue(
            QrPayloadSerializer.decodeRequestFromWire("POSQR3:${Base45Codec.encode(compressed4097)}") is DomainResult.Failure
        )

        // 8. Trailing data setelah stream ZLIB selesai ditolak
        val withSingleTrailingByte = compressed + byteArrayOf(0x00)
        assertTrue(ZlibTransportCodec.decompress(withSingleTrailingByte).isFailure)
        assertTrue(
            QrPayloadSerializer.decodeRequestFromWire("POSQR3:${Base45Codec.encode(withSingleTrailingByte)}") is DomainResult.Failure
        )
        val withMultipleTrailingBytes = compressed + byteArrayOf(0x01, 0x02, 0x03)
        assertTrue(ZlibTransportCodec.decompress(withMultipleTrailingBytes).isFailure)
        assertTrue(
            QrPayloadSerializer.decodeRequestFromWire("POSQR3:${Base45Codec.encode(withMultipleTrailingBytes)}") is DomainResult.Failure
        )
    }

    @Test
    fun requestV3_preservesBase45Spaces_rejectsOuterWhitespace_andKeepsV2TrimCompatibility() {
        val v3Json = loadFixtureText(V3_GOLDEN_VECTOR_PATH)
        val v3Wire = extractJsonString(v3Json, "wire_request_v3")
        val v3Body = v3Wire.removePrefix(QrPayloadSerializer.WIRE_PREFIX_REQ_V3)
        val expectedCanonical = Base64.getDecoder().decode(extractJsonString(v3Json, "canonical_payload_bytes_b64"))

        // 1. Body Base45 yang karakter pertamanya berupa spasi (karakter sah indeks 36 pada RFC 9285)
        val leadingSpaceBytes = byteArrayOf(0x00, 0x24)
        val leadingSpaceBase45 = Base45Codec.encode(leadingSpaceBytes)
        assertTrue("Hasil Base45 untuk [0x00, 0x24] harus diawali spasi", leadingSpaceBase45.startsWith(" "))
        assertEquals(" 00", leadingSpaceBase45)
        assertArrayEquals(leadingSpaceBytes, Base45Codec.decode(leadingSpaceBase45).getOrThrow())

        val prefixedWithLeadingSpaceBytes = leadingSpaceBytes + "POSQR".toByteArray(StandardCharsets.US_ASCII)
        val prefixedWithLeadingSpaceBase45 = Base45Codec.encode(prefixedWithLeadingSpaceBytes)
        assertTrue(prefixedWithLeadingSpaceBase45.startsWith(" "))
        assertArrayEquals(
            prefixedWithLeadingSpaceBytes,
            Base45Codec.decode(prefixedWithLeadingSpaceBase45).getOrThrow(),
        )

        // Spasi di awal body v3 TIDAK boleh dihapus (tidak di-trim)
        val wireWithLeadingSpaceInBody = "${QrPayloadSerializer.WIRE_PREFIX_REQ_V3} $v3Body"
        assertTrue(QrPayloadSerializer.decodeRequestFromWire(wireWithLeadingSpaceInBody) is DomainResult.Failure)

        val wireWithValidLeadingSpaceBase45Body = "${QrPayloadSerializer.WIRE_PREFIX_REQ_V3} 00$v3Body"
        val leadingSpaceZlibFailure = QrPayloadSerializer.decodeRequestFromWire(wireWithValidLeadingSpaceBase45Body)
        assertTrue(leadingSpaceZlibFailure is DomainResult.Failure)
        assertFalse(
            "Spasi awal body Base45 valid harus masuk sampai ZLIB dan tidak dianggap karakter Base45 tidak valid",
            (leadingSpaceZlibFailure as DomainResult.Failure).safeMessage.contains("Base45", ignoreCase = true),
        )

        // 2. Body Base45 yang karakter terakhirnya berupa spasi TIDAK boleh dihapus oleh trim
        assertTrue(Base45Codec.decode("BB8 ").isFailure)
        assertTrue(Base45Codec.decode("BB ").isFailure)
        assertTrue(
            "Trailing space pada wire v3 tidak boleh di-trim lalu lolos sebagai payload valid",
            QrPayloadSerializer.decodeRequestFromWire("$v3Wire ") is DomainResult.Failure,
        )

        // 3. Payload v3 produksi yang valid tetap identik setelah parsing & re-encoding
        val parsedV3Result = QrPayloadSerializer.decodeRequestFromWire(v3Wire)
        assertTrue("Fixture produksi v3 harus sukses didekode: $parsedV3Result", parsedV3Result is DomainResult.Success)
        val parsedV3 = (parsedV3Result as DomainResult.Success).data
        assertEquals(QrRequestTransportVersion.V3, parsedV3.transportVersion)
        assertArrayEquals(expectedCanonical, parsedV3.canonicalBytes)
        assertEquals(v3Wire, QrPayloadSerializer.encodeRequestForPos(parsedV3.request))

        // 4. Whitespace tambahan sebelum prefix atau setelah payload ditolak
        val invalidOuterWhitespaceWires = listOf(
            " $v3Wire",
            "\t$v3Wire",
            "\n$v3Wire",
            "\r\n$v3Wire",
            "$v3Wire ",
            "$v3Wire\t",
            "$v3Wire\n",
            "$v3Wire\r",
            "$v3Wire\r\n",
            "  $v3Wire\n",
        )
        for (invalidWire in invalidOuterWhitespaceWires) {
            val result = QrPayloadSerializer.decodeRequestFromWire(invalidWire)
            assertTrue("Wire v3 dengan whitespace luar harus ditolak: ${invalidWire.take(20)}", result is DomainResult.Failure)
        }

        // 5. Kompatibilitas v2 lama tetap dipertahankan
        val v2Json = loadFixtureText(V2_GOLDEN_VECTOR_PATH)
        val v2Wire = extractJsonString(v2Json, "wire_request")
        val decodedV2Exact = QrPayloadSerializer.decodeRequestFromWire(v2Wire) as DomainResult.Success
        val decodedV2Trimmed = QrPayloadSerializer.decodeRequestFromWire("  $v2Wire\n") as DomainResult.Success
        assertEquals(QrRequestTransportVersion.V2, decodedV2Exact.data.transportVersion)
        assertEquals(QrRequestTransportVersion.V2, decodedV2Trimmed.data.transportVersion)
        assertArrayEquals(decodedV2Exact.data.canonicalBytes, decodedV2Trimmed.data.canonicalBytes)
    }

    @Test
    fun zlibDecompress_stopsImmediatelyWhenInflaterMakesZeroProgress_andRejectsDictionary() {
        // 1. Deterministic guard: jika inflate() mengembalikan 0 sementara !finished(), !needsInput(), !needsDictionary()
        var inflateCalls = 0
        val stalledInflater = object : Inflater(false) {
            override fun inflate(b: ByteArray, off: Int, len: Int): Int {
                inflateCalls++
                return 0
            }

            override fun finished(): Boolean = false
            override fun needsInput(): Boolean = false
            override fun needsDictionary(): Boolean = false
        }
        val dummyZlib = byteArrayOf(0x78, 0x9C.toByte(), 0x03, 0x00, 0x00, 0x00, 0x00, 0x01)
        val stalledResult = ZlibTransportCodec.decompress(
            compressed = dummyZlib,
            maxDecompressedBytes = ZlibTransportCodec.DEFAULT_MAX_DECOMPRESSED_BYTES,
            inflaterFactory = { stalledInflater },
        )
        assertTrue("Dekompresi harus gagal segera tanpa loop tak terbatas", stalledResult.isFailure)
        assertEquals(1, inflateCalls)

        // 2. Stream ZLIB dengan preset dictionary (FDICT=1, CMF=0x78 FLG=0xBB -> (0x78*256 + 0xBB) % 31 == 0) ditolak
        val dictFlagStream = byteArrayOf(
            0x78,
            0xBB.toByte(),
            0x00,
            0x00,
            0x00,
            0x01,
            0x03,
            0x00,
            0x00,
            0x00,
            0x00,
            0x01,
        )
        val dictResult = ZlibTransportCodec.decompress(dictFlagStream)
        assertTrue("Stream ZLIB dengan dictionary harus ditolak", dictResult.isFailure)
        assertTrue(
            "Pesan error harus menjelaskan dictionary tidak didukung",
            dictResult.exceptionOrNull()?.message?.contains("dictionary", ignoreCase = true) == true,
        )
    }

    @Test
    fun requestV3_rejectsInvalidSignature_andValidatesChallengeAndExpiry_andPreservesV2Regression() = runBlocking {
        val deviceKeys = SyntheticDeviceKeyProvider(generateEcP256KeyPair())
        val adminKeys = generateEcP256KeyPair()
        val adminEphemeralKeys = generateEcP256KeyPair()
        val repo = InMemoryLicenseRepo()

        val request = createLiveRequestV2(deviceKeys, repo = repo)
        val posEcdhKp = requireNotNull(deviceKeys.ecdhKeyPairs[request.requestId])
        val wireV3 = QrPayloadSerializer.encodeRequestForPos(request)
        val wireV2 = QrPayloadSerializer.encodeRequestToWire(request)

        // 11. Regresi v2 lama tetap dapat dibuat dan didekode
        assertTrue(wireV2.startsWith("POSQR-REQ|v2|"))
        val decodedV2 = (QrPayloadSerializer.decodeRequestFromWire(wireV2) as DomainResult.Success).data
        assertEquals(QrRequestTransportVersion.V2, decodedV2.transportVersion)

        val decodedV3 = (QrPayloadSerializer.decodeRequestFromWire(wireV3) as DomainResult.Success).data
        assertEquals(QrRequestTransportVersion.V3, decodedV3.transportVersion)
        assertArrayEquals(decodedV2.canonicalBytes, decodedV3.canonicalBytes)

        // 9. Signature perangkat yang dimutasi pada payload v3 tetap ditolak EcdsaQrSignatureVerifier
        val badSig = requireNotNull(decodedV3.request.requestSignature).copyOf().also {
            it[it.lastIndex] = (it[it.lastIndex].toInt() xor 0xFF).toByte()
        }
        val tamperedRequest = decodedV3.request.copy(requestSignature = badSig)
        val tamperedWireV3 = QrPayloadSerializer.encodeRequestToWireV3(tamperedRequest)
        val decodedTampered = (QrPayloadSerializer.decodeRequestFromWire(tamperedWireV3) as DomainResult.Success).data
        val deviceKeyEntry = TrustedPublicKeyEntry(
            keyId = "device-key-test",
            algorithm = EcdsaQrSignatureVerifier.SUPPORTED_ALGORITHM,
            spkiPublicKeyBytes = Base64.getUrlDecoder().decode(requireNotNull(decodedTampered.request.deviceSigningPublicKeySpkiB64)),
            revoked = false,
        )
        assertFalse(
            EcdsaQrSignatureVerifier().verify(
                payloadBytes = QrPayloadSerializer.canonicalRequestBytesForSignature(decodedTampered.request),
                signatureBytes = requireNotNull(decodedTampered.request.requestSignature),
                keyEntry = deviceKeyEntry,
            )
        )

        // 10. Challenge & expiry tetap divalidasi pada VerifyAndApplyQrResponseUseCase dengan pendingRequest dari v3
        val pendingFromV3 = PendingQrRequest.fromRequest(decodedV3.request)
        val envelope = buildSyntheticEnvelope(
            request = decodedV3.request,
            catalogKeyBytes = ByteArray(32) { (0x10 + it).toByte() },
            adminEphemeralKeyPair = adminEphemeralKeys,
        )
        val responseUnsigned = QrLicenseResponse(
            schemaVersion = "v2",
            responseId = RESPONSE_ID,
            requestId = decodedV3.request.requestId,
            challengeId = decodedV3.request.challengeId,
            productId = decodedV3.request.productId,
            tenantId = decodedV3.request.tenantId,
            deviceId = decodedV3.request.deviceId,
            licenseId = LICENSE_ID,
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            entitlements = setOf("CENTRAL_CATALOG", "POS_TRANSACTION"),
            issuedAtEpochMillis = ISSUED_AT_MS + 10_000L,
            validFromEpochMillis = ISSUED_AT_MS,
            validUntilEpochMillis = ISSUED_AT_MS + THIRTY_DAYS_MS,
            sequenceNumber = 1L,
            keyId = ADMIN_KEY_ID,
            signature = ByteArray(0),
            catalogVersion = decodedV3.request.catalogVersion,
            catalogAssetSha256 = decodedV3.request.catalogAssetSha256,
            catalogKeyB64 = null,
            catalogEnvelope = envelope,
        )
        val responseSigned = signResponse(adminKeys, responseUnsigned)
        val responseWire = QrPayloadSerializer.encodeResponseToWire(responseSigned)

        var currentNow = ISSUED_AT_MS + TEN_MINUTES_MS + 1_000L
        val verifyUseCase = VerifyAndApplyQrResponseUseCase(
            expectedProductId = PRODUCT_ID,
            publicKeyRegistry = TrustedPublicKeyRegistry(
                listOf(
                    TrustedPublicKeyEntry(
                        keyId = ADMIN_KEY_ID,
                        algorithm = EcdsaQrSignatureVerifier.SUPPORTED_ALGORITHM,
                        spkiPublicKeyBytes = adminKeys.public.encoded,
                        revoked = false,
                    ),
                ),
            ),
            signatureVerifier = EcdsaQrSignatureVerifier(),
            licenseRepository = repo,
            clockProvider = ClockProvider { currentNow },
            onVerifiedCatalogKeyEnvelope = { env, pending ->
                val unwrapped = unwrapEnvelope(env, pending, posEcdhKp)
                DomainResult.Success(b64Std(unwrapped))
            },
            onVerifiedCatalogKeyMaterial = { _, _, _, _, _ -> DomainResult.Success(Unit) },
            allowLegacyPlaintextCatalogKey = false,
        )

        // Expired challenge ditolak
        val expiredResult = verifyUseCase.executeWire(responseWire, pendingFromV3)
        assertTrue(expiredResult is DomainResult.Failure)
        assertEquals(ErrorCode.QR_EXPIRED, (expiredResult as DomainResult.Failure).code)

        // Challenge mismatch ditolak
        currentNow = ISSUED_AT_MS + 30_000L
        val wrongChallengeResult = verifyUseCase.executeWire(
            responseWire,
            pendingFromV3.copy(challengeId = "wrong-challenge-id"),
        )
        assertTrue(wrongChallengeResult is DomainResult.Failure)
        assertEquals(ErrorCode.QR_BINDING_MISMATCH, (wrongChallengeResult as DomainResult.Failure).code)

        // Response dengan signature invalid ditolak
        val badResSig = responseSigned.signature.copyOf().also { it[0] = (it[0].toInt() xor 0xFF).toByte() }
        val badResWire = QrPayloadSerializer.encodeResponseToWire(responseSigned.copy(signature = badResSig))
        val badSigResult = verifyUseCase.executeWire(badResWire, pendingFromV3)
        assertTrue(badSigResult is DomainResult.Failure)
        assertEquals(ErrorCode.QR_SIGNATURE_INVALID, (badSigResult as DomainResult.Failure).code)

        // Alur valid penuh berhasil dan replay challenge berikutnya ditolak
        val successResult = verifyUseCase.executeWire(responseWire, pendingFromV3)
        assertTrue("Aktivasi dengan request v3 harus berhasil: $successResult", successResult is DomainResult.Success)
        val replayResult = verifyUseCase.executeWire(responseWire, pendingFromV3)
        assertTrue(replayResult is DomainResult.Failure)
        assertEquals(ErrorCode.QR_REPLAY, (replayResult as DomainResult.Failure).code)
    }

    @Test
    fun goldenVectorComparison_v2VsV3_measuresLengthsCompressionAndQrDimensionsFairly() {
        val v2Json = loadFixtureText(V2_GOLDEN_VECTOR_PATH)
        val v2Wire = extractJsonString(v2Json, "wire_request")

        // Dekode request produksi dari golden vector v2 agar input canonical identik 100%
        val decodedV2 = (QrPayloadSerializer.decodeRequestFromWire(v2Wire) as DomainResult.Success).data
        assertEquals(QrRequestTransportVersion.V2, decodedV2.transportVersion)

        val canonicalBytes = decodedV2.canonicalBytes
        val compressedBytes = ZlibTransportCodec.compress(canonicalBytes).getOrThrow()
        val fairWireV2 = QrPayloadSerializer.encodeRequestToWireV2(decodedV2.request)
        val fairWireV3 = QrPayloadSerializer.encodeRequestToWireV3(decodedV2.request)

        assertEquals(v2Wire, fairWireV2)
        assertTrue(fairWireV3.startsWith("POSQR3:"))
        assertEquals(1_599, fairWireV2.length)
        assertEquals(1_189, canonicalBytes.size)
        assertEquals(756, compressedBytes.size)
        assertEquals(1_141, fairWireV3.length)
        assertTrue(fairWireV3.length < fairWireV2.length)

        val qrV2Result = QrCodeEncoder.encode(fairWireV2) as QrCodeEncodeResult.Success
        val qrV3Result = QrCodeEncoder.encode(fairWireV3) as QrCodeEncodeResult.Success
        val metaV2 = requireNotNull(qrV2Result.metadata)
        val metaV3 = requireNotNull(qrV3Result.metadata)

        assertEquals(ErrorCorrectionLevel.M, metaV2.errorCorrectionLevel)
        assertEquals(ErrorCorrectionLevel.M, metaV3.errorCorrectionLevel)
        assertEquals(Mode.BYTE, metaV2.mode)
        assertEquals(Mode.ALPHANUMERIC, metaV3.mode)
        assertTrue("QR version v3 (${metaV3.version}) harus lebih kecil dari v2 (${metaV2.version})", metaV3.version < metaV2.version)
        assertTrue(
            "Dimensi matriks QR v3 (${metaV3.matrixDimension}) harus lebih kecil dari v2 (${metaV2.matrixDimension})",
            metaV3.matrixDimension < metaV2.matrixDimension,
        )

        // Verifikasi hasil decode matrix v3 kembali ke wire v3 dan canonical bytes identik
        assertEquals(fairWireV3, decodeMatrixWithQuietZone(qrV3Result.matrix))
        val reDecoded = (QrPayloadSerializer.decodeRequestFromWire(fairWireV3) as DomainResult.Success).data
        assertArrayEquals(canonicalBytes, reDecoded.canonicalBytes)

        println(
            "QR_V2_VS_V3_METRICS: " +
                "wire_v2_len=${fairWireV2.length}, " +
                "wire_v3_len=${fairWireV3.length}, " +
                "canonical_bytes=${canonicalBytes.size}, " +
                "zlib_compressed_bytes=${compressedBytes.size}, " +
                "v2_qr=${metaV2.matrixDimension}x${metaV2.matrixDimension}_v${metaV2.version}_${metaV2.errorCorrectionLevel}_${metaV2.mode}, " +
                "v3_qr=${metaV3.matrixDimension}x${metaV3.matrixDimension}_v${metaV3.version}_${metaV3.errorCorrectionLevel}_${metaV3.mode}"
        )
    }

    @Test
    fun generateAndVerifyV3GoldenVector() {
        val regenerate =
            System.getenv("REGENERATE_QR_V3_GOLDEN_VECTOR")?.toBoolean() == true ||
                System.getProperty("regenerateQrV3GoldenVector")?.toBoolean() == true

        if (regenerate) {
            val deviceKeys = SyntheticDeviceKeyProvider(generateEcP256KeyPair())
            val request = createLiveRequestV2(deviceKeys)
            val wireV3 = QrPayloadSerializer.encodeRequestForPos(request)
            val wireV2 = QrPayloadSerializer.encodeRequestToWireV2(request)
            val decodedV3 = (QrPayloadSerializer.decodeRequestFromWire(wireV3) as DomainResult.Success).data
            val compressedBytes = Base45Codec.decode(wireV3.removePrefix(QrPayloadSerializer.WIRE_PREFIX_REQ_V3)).getOrThrow()
            val qrEncoded = QrCodeEncoder.encode(wireV3) as QrCodeEncodeResult.Success
            val qrMeta = requireNotNull(qrEncoded.metadata)

            val json = buildV3GoldenVectorJson(
                request = decodedV3.request,
                wireV3 = wireV3,
                wireV2Equivalent = wireV2,
                compressedBytes = compressedBytes,
                canonicalBytes = decodedV3.canonicalBytes,
                qrMeta = qrMeta,
            )
            val outFile = resolveFixtureFile(V3_GOLDEN_VECTOR_PATH)
            outFile.parentFile?.mkdirs()
            outFile.writeText(json, StandardCharsets.UTF_8)
        }

        assertSavedV3GoldenVectorValid()
    }

    private fun assertSavedV3GoldenVectorValid() {
        val json = loadFixtureText(V3_GOLDEN_VECTOR_PATH)
        for (marker in FORBIDDEN_SECRET_MARKERS) {
            assertFalse("Golden fixture v3 tidak boleh memuat '$marker'", json.contains(marker))
        }
        assertFalse(extractJsonBoolean(json, "contains_private_keys"))
        assertEquals("v3", extractJsonString(json, "transport_version"))
        assertEquals("v2", extractJsonString(json, "schema_version"))

        val wireV3 = extractJsonString(json, "wire_request_v3")
        assertTrue(wireV3.startsWith("POSQR3:"))
        assertEquals(wireV3.length, extractJsonInt(json, "wire_request_v3_length"))

        val decodedResult = QrPayloadSerializer.decodeRequestFromWire(wireV3)
        assertTrue("Decoder produksi harus menerima golden fixture v3: $decodedResult", decodedResult is DomainResult.Success)
        val decoded = (decodedResult as DomainResult.Success).data
        assertEquals(QrRequestTransportVersion.V3, decoded.transportVersion)

        val canonical = decoded.canonicalBytes
        assertEquals(b64Std(canonical), extractJsonString(json, "canonical_payload_bytes_b64"))
        assertEquals(canonical.size, extractJsonInt(json, "canonical_payload_size_bytes"))
        assertEquals(decoded.request.requestId, extractJsonString(json, "request_id"))
        assertEquals(decoded.request.tenantId.value, extractJsonString(json, "tenant_id"))
        assertEquals(decoded.request.deviceId.value, extractJsonString(json, "device_id"))
        assertEquals(decoded.request.pairingCode, extractJsonString(json, "pairing_code"))
        assertEquals(decoded.request.catalogVersion, extractJsonString(json, "catalog_version"))
        assertEquals(decoded.request.pairingCode, QrPayloadSerializer.computePairingCodeV2(decoded.request))

        // Verifikasi pairing, fingerprint & ECDSA signature v2 terhadap canonical hasil dekompresi v3
        val signingSpki = Base64.getUrlDecoder().decode(requireNotNull(decoded.request.deviceSigningPublicKeySpkiB64))
        assertEquals(sha256Hex(signingSpki), decoded.request.deviceSigningKeyFingerprintSha256)
        assertTrue(
            EcdsaQrSignatureVerifier().verify(
                payloadBytes = QrPayloadSerializer.canonicalRequestBytesForSignature(decoded.request),
                signatureBytes = requireNotNull(decoded.request.requestSignature),
                keyEntry = TrustedPublicKeyEntry(
                    keyId = "v3-golden-device",
                    algorithm = EcdsaQrSignatureVerifier.SUPPORTED_ALGORITHM,
                    spkiPublicKeyBytes = signingSpki,
                    revoked = false,
                ),
            )
        )

        // Verifikasi encoding QR Code ZXing & round-trip decode
        val qrResult = QrCodeEncoder.encode(wireV3) as QrCodeEncodeResult.Success
        val qrMeta = requireNotNull(qrResult.metadata)
        assertEquals(ErrorCorrectionLevel.M, qrMeta.errorCorrectionLevel)
        assertEquals(Mode.ALPHANUMERIC, qrMeta.mode)
        assertEquals(qrMeta.version, extractJsonInt(json, "version"))
        assertEquals(qrMeta.matrixDimension, extractJsonInt(json, "matrix_dimension"))
        assertEquals(wireV3, decodeMatrixWithQuietZone(qrResult.matrix))
    }

    private fun buildV3GoldenVectorJson(
        request: QrLicenseRequest,
        wireV3: String,
        wireV2Equivalent: String,
        compressedBytes: ByteArray,
        canonicalBytes: ByteArray,
        qrMeta: com.sumberbarokah.posparfumrefill.platform.qr.QrCodeEncodeMetadata,
    ): String {
        val canonicalForPairing = QrPayloadSerializer.canonicalRequestBytesForPairing(request)
        val canonicalForSignature = QrPayloadSerializer.canonicalRequestBytesForSignature(request)
        val fieldOrderJson = EXPECTED_REQUEST_V2_FIELD_ORDER.joinToString(",\n    ") { "\"$it\"" }
        val fieldsMap = linkedMapOf(
            "schema_version" to request.schemaVersion,
            "request_id" to request.requestId,
            "challenge_id" to request.challengeId,
            "issued_at" to request.issuedAtEpochMillis.toString(),
            "expires_at" to request.expiresAtEpochMillis.toString(),
            "product_id" to request.productId,
            "tenant_id" to request.tenantId.value,
            "device_id" to request.deviceId.value,
            "device_fingerprint" to request.deviceFingerprint,
            "request_type" to request.requestType.name,
            "current_sequence" to request.currentSequence.toString(),
            "device_signing_public_key_spki_b64" to requireNotNull(request.deviceSigningPublicKeySpkiB64),
            "device_signing_key_fingerprint_sha256" to requireNotNull(request.deviceSigningKeyFingerprintSha256),
            "request_ecdh_public_key_spki_b64" to requireNotNull(request.requestEcdhPublicKeySpkiB64),
            "catalog_version" to requireNotNull(request.catalogVersion),
            "catalog_asset_sha256" to requireNotNull(request.catalogAssetSha256),
            "pairing_code" to requireNotNull(request.pairingCode),
            "request_signature_b64url" to b64UrlNoPad(requireNotNull(request.requestSignature)),
        )
        val fieldsJson = fieldsMap.entries.joinToString(",\n    ") { (k, v) ->
            "\"${escapeJson(k)}\": \"${escapeJson(v)}\""
        }
        return """
{
  "artifact_type": "pos_qr_v3_request_golden_vector",
  "generated_by": "CreateQrLicenseRequestUseCase + QrPayloadSerializer.encodeRequestForPos",
  "synthetic": true,
  "contains_private_keys": false,
  "transport_version": "v3",
  "schema_version": "v2",
  "wire_prefix": "POSQR3:",
  "wire_request_v3": "${escapeJson(wireV3)}",
  "wire_request_v3_length": ${wireV3.length},
  "wire_request_v2_equivalent": "${escapeJson(wireV2Equivalent)}",
  "wire_request_v2_length": ${wireV2Equivalent.length},
  "zlib_compressed_bytes_b64": "${b64Std(compressedBytes)}",
  "zlib_compressed_size_bytes": ${compressedBytes.size},
  "canonical_payload_bytes_b64": "${b64Std(canonicalBytes)}",
  "canonical_payload_size_bytes": ${canonicalBytes.size},
  "canonical_for_pairing_b64": "${b64Std(canonicalForPairing)}",
  "canonical_for_signature_b64": "${b64Std(canonicalForSignature)}",
  "request_id": "${escapeJson(request.requestId)}",
  "tenant_id": "${escapeJson(request.tenantId.value)}",
  "device_id": "${escapeJson(request.deviceId.value)}",
  "pairing_code": "${escapeJson(requireNotNull(request.pairingCode))}",
  "catalog_version": "${escapeJson(requireNotNull(request.catalogVersion))}",
  "catalog_asset_sha256": "${escapeJson(requireNotNull(request.catalogAssetSha256))}",
  "device_signing_public_key_spki_b64url": "${escapeJson(requireNotNull(request.deviceSigningPublicKeySpkiB64))}",
  "device_signing_key_fingerprint_sha256": "${escapeJson(requireNotNull(request.deviceSigningKeyFingerprintSha256))}",
  "request_ecdh_public_key_spki_b64url": "${escapeJson(requireNotNull(request.requestEcdhPublicKeySpkiB64))}",
  "request_signature_b64url": "${escapeJson(b64UrlNoPad(requireNotNull(request.requestSignature)))}",
  "signature_algorithm": "${EcdsaQrSignatureVerifier.SUPPORTED_ALGORITHM}",
  "signature_verification_result": true,
  "qr_encoding": {
    "mode": "${qrMeta.mode.name}",
    "error_correction_level": "${qrMeta.errorCorrectionLevel.name}",
    "version": ${qrMeta.version},
    "matrix_dimension": ${qrMeta.matrixDimension},
    "quiet_zone_modules": ${QrCodeEncoder.DEFAULT_QUIET_ZONE_MODULES}
  },
  "field_order": [
    $fieldOrderJson
  ],
  "fields": {
    $fieldsJson
  }
}
""".trimStart()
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

    private fun buildSyntheticEnvelope(
        request: QrLicenseRequest,
        catalogKeyBytes: ByteArray,
        adminEphemeralKeyPair: KeyPair,
    ): QrCatalogKeyEnvelope {
        val posEcdhSpki = Base64.getUrlDecoder().decode(requireNotNull(request.requestEcdhPublicKeySpkiB64))
        val posEcdhPublicKey = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(posEcdhSpki))
        val agreement = KeyAgreement.getInstance("ECDH")
        agreement.init(adminEphemeralKeyPair.private)
        agreement.doPhase(posEcdhPublicKey, true)
        val sharedSecret = agreement.generateSecret()

        val salt = ByteArray(32) { (0x30 + it).toByte() }
        val iv = ByteArray(12) { (0x50 + it).toByte() }
        val contextPairs = listOf(
            "envelope_version" to "v2",
            "product_id" to request.productId,
            "tenant_id" to request.tenantId.value,
            "device_id" to request.deviceId.value,
            "request_id" to request.requestId,
            "challenge_id" to request.challengeId,
            "device_signing_key_fingerprint_sha256" to requireNotNull(request.deviceSigningKeyFingerprintSha256),
            "catalog_version" to requireNotNull(request.catalogVersion),
            "catalog_asset_sha256" to requireNotNull(request.catalogAssetSha256),
        )
        val contextBytes = encodeCanonicalPairs(contextPairs)
        val info = HKDF_INFO_PREFIX.toByteArray(StandardCharsets.UTF_8) + contextBytes
        val wrappingKey = hkdfSha256(sharedSecret, salt, info, 32)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(wrappingKey, "AES"), GCMParameterSpec(128, iv))
        cipher.updateAAD(contextBytes)
        val ciphertextWithTag = cipher.doFinal(catalogKeyBytes)

        return QrCatalogKeyEnvelope(
            envelopeVersion = "v2",
            adminEphemeralPublicKeySpkiB64Url = b64UrlNoPad(adminEphemeralKeyPair.public.encoded),
            saltB64Url = b64UrlNoPad(salt),
            ivB64Url = b64UrlNoPad(iv),
            ciphertextWithTagB64Url = b64UrlNoPad(ciphertextWithTag),
            catalogVersion = requireNotNull(request.catalogVersion),
            catalogAssetSha256 = requireNotNull(request.catalogAssetSha256),
            keyFingerprintSha256 = sha256Hex(catalogKeyBytes),
        )
    }

    private fun unwrapEnvelope(
        envelope: QrCatalogKeyEnvelope,
        pending: PendingQrRequest,
        posEcdhKeyPair: KeyPair,
    ): ByteArray {
        val adminSpki = Base64.getUrlDecoder().decode(envelope.adminEphemeralPublicKeySpkiB64Url)
        val adminPublicKey = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(adminSpki))
        val agreement = KeyAgreement.getInstance("ECDH")
        agreement.init(posEcdhKeyPair.private)
        agreement.doPhase(adminPublicKey, true)
        val sharedSecret = agreement.generateSecret()

        val contextBytes = encodeCanonicalPairs(
            listOf(
                "envelope_version" to envelope.envelopeVersion,
                "product_id" to pending.productId,
                "tenant_id" to pending.tenantId.value,
                "device_id" to pending.deviceId.value,
                "request_id" to pending.requestId,
                "challenge_id" to pending.challengeId,
                "device_signing_key_fingerprint_sha256" to requireNotNull(pending.deviceSigningKeyFingerprintSha256),
                "catalog_version" to envelope.catalogVersion,
                "catalog_asset_sha256" to envelope.catalogAssetSha256,
            ),
        )
        val info = HKDF_INFO_PREFIX.toByteArray(StandardCharsets.UTF_8) + contextBytes
        val salt = Base64.getUrlDecoder().decode(envelope.saltB64Url)
        val iv = Base64.getUrlDecoder().decode(envelope.ivB64Url)
        val ciphertext = Base64.getUrlDecoder().decode(envelope.ciphertextWithTagB64Url)
        val wrappingKey = hkdfSha256(sharedSecret, salt, info, 32)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(wrappingKey, "AES"), GCMParameterSpec(128, iv))
        cipher.updateAAD(contextBytes)
        return cipher.doFinal(ciphertext)
    }

    private fun hkdfSha256(ikm: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray {
        val extract = Mac.getInstance("HmacSHA256").apply {
            init(SecretKeySpec(salt, "HmacSHA256"))
        }
        val prk = extract.doFinal(ikm)
        val output = ByteArrayOutputStream(length)
        var prev = ByteArray(0)
        val expand = Mac.getInstance("HmacSHA256").apply {
            init(SecretKeySpec(prk, "HmacSHA256"))
        }
        var counter = 1
        while (output.size() < length) {
            expand.reset()
            if (prev.isNotEmpty()) expand.update(prev)
            expand.update(info)
            expand.update(counter.toByte())
            prev = expand.doFinal()
            output.write(prev, 0, minOf(prev.size, length - output.size()))
            counter++
        }
        return output.toByteArray()
    }

    private fun encodeCanonicalPairs(pairs: List<Pair<String, String>>): ByteArray {
        val sb = StringBuilder()
        for ((k, v) in pairs) {
            val kb = k.toByteArray(StandardCharsets.UTF_8)
            val vb = v.toByteArray(StandardCharsets.UTF_8)
            sb.append(kb.size).append(':').append(k).append('=')
            sb.append(vb.size).append(':').append(v).append('\n')
        }
        return sb.toString().toByteArray(StandardCharsets.UTF_8)
    }

    private fun signResponse(keyPair: KeyPair, response: QrLicenseResponse): QrLicenseResponse {
        val canonical = QrPayloadSerializer.canonicalResponseBytes(response)
        val signer = Signature.getInstance(EcdsaQrSignatureVerifier.SUPPORTED_ALGORITHM)
        signer.initSign(keyPair.private)
        signer.update(canonical)
        return response.copy(signature = signer.sign())
    }

    private fun escapeJson(raw: String): String =
        raw.replace("\\", "\\\\").replace("\"", "\\\"")

    private fun extractJsonString(json: String, key: String): String {
        val needle = "\"$key\""
        var searchFrom = 0
        while (searchFrom < json.length) {
            val keyIdx = json.indexOf(needle, searchFrom)
            if (keyIdx < 0) break
            var cursor = keyIdx + needle.length
            while (cursor < json.length && json[cursor].isWhitespace()) cursor++
            if (cursor >= json.length || json[cursor] != ':') {
                searchFrom = keyIdx + needle.length
                continue
            }
            cursor++
            while (cursor < json.length && json[cursor].isWhitespace()) cursor++
            if (cursor >= json.length || json[cursor] != '"') {
                searchFrom = keyIdx + needle.length
                continue
            }
            cursor++
            val sb = StringBuilder()
            while (cursor < json.length) {
                val ch = json[cursor]
                if (ch == '\\' && cursor + 1 < json.length) {
                    val next = json[cursor + 1]
                    when (next) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        else -> sb.append(next)
                    }
                    cursor += 2
                } else if (ch == '"') {
                    return sb.toString()
                } else {
                    sb.append(ch)
                    cursor++
                }
            }
            break
        }
        error("Key JSON string '$key' tidak ditemukan.")
    }

    private fun extractJsonBoolean(json: String, key: String): Boolean {
        val regex = Regex(""""${Regex.escape(key)}"\s*:\s*(true|false)""")
        return regex.find(json)?.groupValues?.get(1)?.toBooleanStrict()
            ?: error("Key JSON boolean '$key' tidak ditemukan.")
    }

    private fun extractJsonInt(json: String, key: String): Int {
        val regex = Regex(""""${Regex.escape(key)}"\s*:\s*(\d+)""")
        return regex.find(json)?.groupValues?.get(1)?.toInt()
            ?: error("Key JSON int '$key' tidak ditemukan.")
    }
}
