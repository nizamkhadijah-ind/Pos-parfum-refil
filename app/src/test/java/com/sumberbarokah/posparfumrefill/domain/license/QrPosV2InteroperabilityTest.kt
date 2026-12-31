package com.sumberbarokah.posparfumrefill.domain.license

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
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Bukti interoperabilitas sisi POS untuk protokol QR Lisensi v2 (`docs/05-API-CONTRACT.md` Addendum P2/P2-C).
 *
 * CATATAN PENTING:
 * - Pengujian ini menggunakan implementasi produksi `CreateQrLicenseRequestUseCase`,
 *   `QrPayloadSerializer`, `VerifyAndApplyQrResponseUseCase`, dan `EcdsaQrSignatureVerifier`.
 * - Seluruh kunci dan data yang dipakai adalah sintetis (test-only).
 * - Tidak ada private key yang disimpan di resource fixture maupun source code.
 * - Fixture Response v2 adalah placeholder sintetis sementara (BUKAN respons asli dari Admin App).
 * - Regenerasi golden vector:
 *   `REGENERATE_QR_GOLDEN_VECTORS=true ./gradlew :app:testDebugUnitTest --tests "com.sumberbarokah.posparfumrefill.domain.license.QrPosV2InteroperabilityTest.generateAndVerifyGoldenVectorsIfRequested"`
 */
class QrPosV2InteroperabilityTest {

    private companion object {
        const val PRODUCT_ID = "pos-parfum-refill"
        const val TENANT_ID = "aaaaaaaa-bbbb-4ccc-8ddd-eeeeeeeeeeee"
        const val DEVICE_ID = "dev-interop-synthetic-0001"
        const val DEVICE_FINGERPRINT = "fp-synthetic-0123456789abcdef0123456789abcdef"
        const val REQUEST_ID = "11111111-2222-4333-8444-555555555555"
        const val RESPONSE_ID = "res-interop-synthetic-0001"
        const val LICENSE_ID = "lic-interop-synthetic-0001"
        val CANONICAL_UUID_REGEX = Regex(
            "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$"
        )
        val DEVICE_ID_REGEX = Regex("^dev-[a-z0-9-]{4,60}$")
        const val ADMIN_KEY_ID = "adm-test-synthetic-p256-001"
        const val CATALOG_VERSION = "2026.12.30-synthetic.1"
        const val ISSUED_AT_MS = 1_767_052_800_000L
        const val TEN_MINUTES_MS = 10L * 60L * 1_000L
        const val THIRTY_DAYS_MS = 30L * 24L * 60L * 60L * 1_000L
        const val HKDF_INFO_PREFIX = "POS-CATALOG-KEY-WRAP-V2\n"
        const val PAIRING_DOMAIN_PREFIX = "POS-PARFUM-PAIRING-V2\n"

        const val REQUEST_FIXTURE_PATH = "qr_interop/pos_qr_v2_request_golden_vector.json"
        const val RESPONSE_FIXTURE_PATH = "qr_interop/pos_qr_v2_response_synthetic_fixture.json"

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

        val EXPECTED_RESPONSE_V2_FIELD_ORDER = listOf(
            "schema_version",
            "response_id",
            "request_id",
            "challenge_id",
            "product_id",
            "tenant_id",
            "device_id",
            "license_id",
            "plan_code",
            "subscription_status",
            "entitlements",
            "issued_at",
            "valid_from",
            "valid_until",
            "sequence_number",
            "key_id",
            "envelope_version",
            "admin_ephemeral_public_key_spki_b64url",
            "salt_b64url",
            "iv_b64url",
            "ciphertext_with_tag_b64url",
            "catalog_version",
            "catalog_asset_sha256",
            "key_fingerprint_sha256",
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

        fun isValidCanonicalUuid(value: String): Boolean {
            if (!CANONICAL_UUID_REGEX.matches(value)) return false
            return runCatching { UUID.fromString(value).toString() == value }.getOrDefault(false)
        }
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

    private fun decodeB64UrlNoPad(value: String): ByteArray {
        val decoded = Base64.getUrlDecoder().decode(value)
        require(b64UrlNoPad(decoded) == value) { "Bukan Base64URL tanpa padding kanonis." }
        return decoded
    }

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

    private class FakeDeviceFingerprintProvider(
        private val deviceId: DeviceId = DeviceId(DEVICE_ID),
        private val fingerprint: String = DEVICE_FINGERPRINT,
    ) : DeviceFingerprintProvider {
        override fun currentDeviceId(): DeviceId = deviceId
        override fun currentDeviceFingerprint(): String = fingerprint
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

    private data class ParsedRequestV2Result(
        val fields: LinkedHashMap<String, String>,
        val canonicalPayloadBytes: ByteArray,
        val canonicalForPairingBytes: ByteArray,
        val canonicalForSignatureBytes: ByteArray,
        val expectedPairingCode: String,
        val signatureValid: Boolean,
    )

    private fun verifyRequestV2WireStrict(wireText: String): Result<ParsedRequestV2Result> = runCatching {
        val trimmed = wireText.trim()
        val utf8Len = trimmed.toByteArray(StandardCharsets.UTF_8).size
        require(utf8Len in 1..QrPayloadSerializer.MAX_QR_PAYLOAD_BYTES) { "Ukuran wire tidak valid: $utf8Len" }

        val parts = trimmed.split('|')
        require(parts.size == 3 && parts[0] == "POSQR-REQ" && parts[1] == "v2") {
            "Header wire Request v2 tidak valid."
        }
        val payloadBytes = decodeB64UrlNoPad(parts[2])
        val fields = decodeCanonicalStrict(payloadBytes)
            ?: error("Struktur canonical length-prefixed rusak atau mengandung duplikasi field.")
        require(fields.keys.toList() == EXPECTED_REQUEST_V2_FIELD_ORDER) {
            "Urutan field Request v2 tidak sesuai kontrak. Ditemukan: ${fields.keys.toList()}"
        }
        require(fields["schema_version"] == "v2") { "schema_version harus v2." }
        require(isValidCanonicalUuid(fields.getValue("request_id"))) {
            "request_id harus berupa UUID valid: ${fields.getValue("request_id")}"
        }
        require(isValidCanonicalUuid(fields.getValue("tenant_id"))) {
            "tenant_id harus berupa UUID valid: ${fields.getValue("tenant_id")}"
        }
        require(DEVICE_ID_REGEX.matches(fields.getValue("device_id"))) {
            "device_id tidak valid: ${fields.getValue("device_id")}"
        }

        val base16 = EXPECTED_REQUEST_V2_FIELD_ORDER.subList(0, 16).map { it to fields.getValue(it) }
        val canonicalForPairing = encodeCanonical(base16)
        val expectedPairing = computePairingCode(canonicalForPairing)
        val actualPairing = fields.getValue("pairing_code")
        require(actualPairing == expectedPairing) {
            "pairing_code tidak cocok: diharapkan=$expectedPairing aktual=$actualPairing"
        }

        val withPairing17 = base16 + ("pairing_code" to actualPairing)
        val canonicalForSignature = encodeCanonical(withPairing17)
        val signingSpki = decodeB64UrlNoPad(fields.getValue("device_signing_public_key_spki_b64"))
        val expectedFp = sha256Hex(signingSpki)
        require(fields.getValue("device_signing_key_fingerprint_sha256") == expectedFp) {
            "Fingerprint signing public key tidak cocok."
        }
        val ecdhSpki = decodeB64UrlNoPad(fields.getValue("request_ecdh_public_key_spki_b64"))
        val keyFactory = KeyFactory.getInstance("EC")
        val signingPublicKey = keyFactory.generatePublic(X509EncodedKeySpec(signingSpki))
        // Pastikan ECDH SPKI valid
        keyFactory.generatePublic(X509EncodedKeySpec(ecdhSpki))

        val sigBytes = decodeB64UrlNoPad(fields.getValue("request_signature_b64url"))
        require(sigBytes.isNotEmpty()) { "Signature kosong." }
        val verifier = Signature.getInstance(EcdsaQrSignatureVerifier.SUPPORTED_ALGORITHM)
        verifier.initVerify(signingPublicKey)
        verifier.update(canonicalForSignature)
        val signatureValid = verifier.verify(sigBytes)
        require(signatureValid) { "Verifikasi tanda tangan ECDSA perangkat gagal." }

        ParsedRequestV2Result(
            fields = fields,
            canonicalPayloadBytes = payloadBytes,
            canonicalForPairingBytes = canonicalForPairing,
            canonicalForSignatureBytes = canonicalForSignature,
            expectedPairingCode = expectedPairing,
            signatureValid = signatureValid,
        )
    }

    private fun computePairingCode(canonicalForPairingBytes: ByteArray): String {
        val pairingInput = PAIRING_DOMAIN_PREFIX.toByteArray(StandardCharsets.UTF_8) + canonicalForPairingBytes
        val digest = MessageDigest.getInstance("SHA-256").digest(pairingInput)
        val number = (
            ((digest[0].toLong() and 0xffL) shl 24) or
                ((digest[1].toLong() and 0xffL) shl 16) or
                ((digest[2].toLong() and 0xffL) shl 8) or
                (digest[3].toLong() and 0xffL)
            ) % 100_000_000L
        return number.toString().padStart(8, '0')
    }

    private fun buildSyntheticCatalogEnvelope(
        request: QrLicenseRequest,
        catalogKeyBytes: ByteArray,
        salt: ByteArray,
        iv: ByteArray,
        adminEphemeralKeyPair: KeyPair,
    ): QrCatalogKeyEnvelope {
        val posEcdhSpki = decodeB64UrlNoPad(requireNotNull(request.requestEcdhPublicKeySpkiB64))
        val posEcdhPublicKey = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(posEcdhSpki))
        val agreement = KeyAgreement.getInstance("ECDH")
        agreement.init(adminEphemeralKeyPair.private)
        agreement.doPhase(posEcdhPublicKey, true)
        val sharedSecret = agreement.generateSecret()

        val contextBytes = encodeCanonical(
            listOf(
                "envelope_version" to "v2",
                "product_id" to request.productId,
                "tenant_id" to request.tenantId.value,
                "device_id" to request.deviceId.value,
                "request_id" to request.requestId,
                "challenge_id" to request.challengeId,
                "device_signing_key_fingerprint_sha256" to requireNotNull(request.deviceSigningKeyFingerprintSha256),
                "catalog_version" to requireNotNull(request.catalogVersion),
                "catalog_asset_sha256" to requireNotNull(request.catalogAssetSha256),
            ),
        )
        val info = HKDF_INFO_PREFIX.toByteArray(StandardCharsets.UTF_8) + contextBytes
        val wrappingKey = hkdfSha256(sharedSecret, salt, info, 32)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(wrappingKey, "AES"), GCMParameterSpec(128, iv))
        cipher.updateAAD(contextBytes)
        val ciphertextWithTag = cipher.doFinal(catalogKeyBytes)
        sharedSecret.fill(0)
        wrappingKey.fill(0)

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

    private fun unwrapEnvelopeOnJvmForTest(
        envelope: QrCatalogKeyEnvelope,
        pending: PendingQrRequest,
        posEcdhKeyPair: KeyPair,
    ): ByteArray {
        val adminSpki = decodeB64UrlNoPad(envelope.adminEphemeralPublicKeySpkiB64Url)
        val adminPublicKey = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(adminSpki))
        val agreement = KeyAgreement.getInstance("ECDH")
        agreement.init(posEcdhKeyPair.private)
        agreement.doPhase(adminPublicKey, true)
        val sharedSecret = agreement.generateSecret()

        val contextBytes = encodeCanonical(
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
        val salt = decodeB64UrlNoPad(envelope.saltB64Url)
        val iv = decodeB64UrlNoPad(envelope.ivB64Url)
        val ciphertext = decodeB64UrlNoPad(envelope.ciphertextWithTagB64Url)
        val wrappingKey = hkdfSha256(sharedSecret, salt, info, 32)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(wrappingKey, "AES"), GCMParameterSpec(128, iv))
        cipher.updateAAD(contextBytes)
        val plaintext = cipher.doFinal(ciphertext)
        sharedSecret.fill(0)
        wrappingKey.fill(0)
        return plaintext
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
        prk.fill(0)
        prev.fill(0)
        return output.toByteArray()
    }

    private fun createLiveSyntheticRequestV2(
        deviceKeyProvider: SyntheticDeviceKeyProvider,
        repo: InMemoryLicenseRepo = InMemoryLicenseRepo(),
        nowMillis: Long = ISSUED_AT_MS,
        challengeBytes: ByteArray = ByteArray(32) { (it + 0x10).toByte() },
    ): QrLicenseRequest = runBlocking {
        val useCase = CreateQrLicenseRequestUseCase(
            productId = PRODUCT_ID,
            licenseRepository = repo,
            deviceFingerprintProvider = FakeDeviceFingerprintProvider(),
            clockProvider = ClockProvider { nowMillis },
            secureRandom = FixedChallengeSecureRandom(challengeBytes),
            idGenerator = { REQUEST_ID },
            deviceKeyProvider = deviceKeyProvider,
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

    private fun signResponseWithKey(keyPair: KeyPair, response: QrLicenseResponse): QrLicenseResponse {
        val canonical = QrPayloadSerializer.canonicalResponseBytes(response)
        val signer = Signature.getInstance(EcdsaQrSignatureVerifier.SUPPORTED_ALGORITHM)
        signer.initSign(keyPair.private)
        signer.update(canonical)
        return response.copy(signature = signer.sign())
    }

    private fun buildSyntheticResponseV2(
        request: QrLicenseRequest,
        adminSigningKeyPair: KeyPair,
        adminEphemeralKeyPair: KeyPair,
        catalogKeyBytes: ByteArray = ByteArray(32) { (0xA0 + (it % 16)).toByte() },
        salt: ByteArray = ByteArray(32) { (0x30 + it).toByte() },
        iv: ByteArray = ByteArray(12) { (0x50 + it).toByte() },
    ): QrLicenseResponse {
        val envelope = buildSyntheticCatalogEnvelope(
            request = request,
            catalogKeyBytes = catalogKeyBytes,
            salt = salt,
            iv = iv,
            adminEphemeralKeyPair = adminEphemeralKeyPair,
        )
        val unsigned = QrLicenseResponse(
            schemaVersion = "v2",
            responseId = RESPONSE_ID,
            requestId = request.requestId,
            challengeId = request.challengeId,
            productId = request.productId,
            tenantId = request.tenantId,
            deviceId = request.deviceId,
            licenseId = LICENSE_ID,
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            entitlements = setOf("CENTRAL_CATALOG", "POS_TRANSACTION"),
            issuedAtEpochMillis = ISSUED_AT_MS + 15_000L,
            validFromEpochMillis = ISSUED_AT_MS,
            validUntilEpochMillis = ISSUED_AT_MS + THIRTY_DAYS_MS,
            sequenceNumber = 1L,
            keyId = ADMIN_KEY_ID,
            signature = ByteArray(0),
            catalogVersion = request.catalogVersion,
            catalogAssetSha256 = request.catalogAssetSha256,
            catalogKeyB64 = null,
            catalogEnvelope = envelope,
        )
        return signResponseWithKey(adminSigningKeyPair, unsigned)
    }

    @Test
    fun generateAndVerifyGoldenVectorsIfRequested() {
        val regenerate =
            System.getenv("REGENERATE_QR_GOLDEN_VECTORS")?.toBoolean() == true ||
                System.getProperty("regenerateQrGoldenVectors")?.toBoolean() == true
        if (regenerate) {
            val deviceKeys = SyntheticDeviceKeyProvider(generateEcP256KeyPair())
            val request = createLiveSyntheticRequestV2(deviceKeys)
            val wireRequest = QrPayloadSerializer.encodeRequestToWire(request)
            val verified = verifyRequestV2WireStrict(wireRequest).getOrThrow()

            val adminSigningKeys = generateEcP256KeyPair()
            val adminEphemeralKeys = generateEcP256KeyPair()
            val response = buildSyntheticResponseV2(
                request = request,
                adminSigningKeyPair = adminSigningKeys,
                adminEphemeralKeyPair = adminEphemeralKeys,
            )
            val wireResponse = QrPayloadSerializer.encodeResponseToWire(response)
            val responseCanonical = QrPayloadSerializer.canonicalResponseBytes(response)
            val responseFields = decodeCanonicalStrict(responseCanonical)
                ?: error("Response canonical tidak valid")

            val reqJson = buildRequestGoldenVectorJson(wireRequest, verified)
            val resJson = buildSyntheticResponseFixtureJson(
                wireResponse = wireResponse,
                responseFields = responseFields,
                responseCanonical = responseCanonical,
                adminSigningPublicSpki = adminSigningKeys.public.encoded,
                response = response,
                request = request,
            )

            val reqFile = resolveFixtureFile(REQUEST_FIXTURE_PATH)
            val resFile = resolveFixtureFile(RESPONSE_FIXTURE_PATH)
            reqFile.parentFile?.mkdirs()
            reqFile.writeText(reqJson, StandardCharsets.UTF_8)
            resFile.writeText(resJson, StandardCharsets.UTF_8)
        }

        // Pastikan fixture yang tersimpan selalu lulus seluruh pemeriksaan dan bebas private key
        assertSavedRequestGoldenVectorValid()
        assertSavedSyntheticResponseFixtureValid()
    }

    @Test
    fun goldenVectorRequestV2_matchesContractAndVerifiesCryptographically() {
        assertSavedRequestGoldenVectorValid()
    }

    @Test
    fun liveProductionRequestV2_roundTripsCanonicalFieldsPairingAndSignature() = runBlocking {
        val deviceKeys = SyntheticDeviceKeyProvider(generateEcP256KeyPair())
        val request = createLiveSyntheticRequestV2(deviceKeys)

        assertEquals("v2", request.schemaVersion)
        assertNotNull(request.deviceSigningPublicKeySpkiB64)
        assertNotNull(request.deviceSigningKeyFingerprintSha256)
        assertNotNull(request.requestEcdhPublicKeySpkiB64)
        assertNotNull(request.pairingCode)
        assertNotNull(request.requestSignature)
        assertEquals(8, request.pairingCode?.length)
        assertTrue(request.pairingCode!!.all { it.isDigit() })

        val wire = QrPayloadSerializer.encodeRequestToWire(request)
        assertTrue(wire.startsWith("POSQR-REQ|v2|"))
        val parsed = verifyRequestV2WireStrict(wire).getOrThrow()

        assertEquals(EXPECTED_REQUEST_V2_FIELD_ORDER, parsed.fields.keys.toList())
        assertArrayEquals(QrPayloadSerializer.canonicalRequestBytes(request), parsed.canonicalPayloadBytes)
        assertArrayEquals(
            QrPayloadSerializer.canonicalRequestBytesForPairing(request),
            parsed.canonicalForPairingBytes,
        )
        assertArrayEquals(
            QrPayloadSerializer.canonicalRequestBytesForSignature(request),
            parsed.canonicalForSignatureBytes,
        )
        assertEquals(request.pairingCode, parsed.expectedPairingCode)
        assertTrue(parsed.signatureValid)
    }

    @Test
    fun requestV2NegativeMutations_rejectFieldSignaturePairingOrderAndStructure() {
        val json = loadFixtureText(REQUEST_FIXTURE_PATH)
        val wire = extractJsonString(json, "wire_request")
        val parsed = verifyRequestV2WireStrict(wire).getOrThrow()

        // 1. Mutasi nilai field (tenant_id)
        val mutatedFieldMap = LinkedHashMap(parsed.fields).apply {
            this["tenant_id"] = "tenant-tampered-999"
        }
        val mutatedFieldWire = "POSQR-REQ|v2|${b64UrlNoPad(encodeCanonical(mutatedFieldMap.toList()))}"
        assertTrue("Mutasi field harus ditolak", verifyRequestV2WireStrict(mutatedFieldWire).isFailure)

        // 2. Mutasi signature (flip 1 byte)
        val origSig = decodeB64UrlNoPad(parsed.fields.getValue("request_signature_b64url"))
        val badSig = origSig.copyOf().also { it[it.lastIndex] = (it[it.lastIndex].toInt() xor 0xFF).toByte() }
        val badSigMap = LinkedHashMap(parsed.fields).apply {
            this["request_signature_b64url"] = b64UrlNoPad(badSig)
        }
        val badSigWire = "POSQR-REQ|v2|${b64UrlNoPad(encodeCanonical(badSigMap.toList()))}"
        assertTrue("Mutasi signature harus ditolak", verifyRequestV2WireStrict(badSigWire).isFailure)

        // 3. Mutasi signature kosong
        val emptySigMap = LinkedHashMap(parsed.fields).apply {
            this["request_signature_b64url"] = ""
        }
        val emptySigWire = "POSQR-REQ|v2|${b64UrlNoPad(encodeCanonical(emptySigMap.toList()))}"
        assertTrue("Signature kosong harus ditolak", verifyRequestV2WireStrict(emptySigWire).isFailure)

        // 4. Mutasi pairing_code
        val originalPairing = parsed.fields.getValue("pairing_code")
        val tamperedPairing = if (originalPairing == "00000000") "00000001" else "00000000"
        val badPairingMap = LinkedHashMap(parsed.fields).apply {
            this["pairing_code"] = tamperedPairing
        }
        val badPairingWire = "POSQR-REQ|v2|${b64UrlNoPad(encodeCanonical(badPairingMap.toList()))}"
        assertTrue("Mutasi pairing_code harus ditolak", verifyRequestV2WireStrict(badPairingWire).isFailure)

        // 5. Mutasi urutan field (tukar catalog_version & catalog_asset_sha256)
        val reorderedPairs = parsed.fields.toList().toMutableList().apply {
            val idxA = indexOfFirst { it.first == "catalog_version" }
            val idxB = indexOfFirst { it.first == "catalog_asset_sha256" }
            val tmp = this[idxA]
            this[idxA] = this[idxB]
            this[idxB] = tmp
        }
        val reorderedWire = "POSQR-REQ|v2|${b64UrlNoPad(encodeCanonical(reorderedPairs))}"
        assertTrue("Perubahan urutan field harus ditolak", verifyRequestV2WireStrict(reorderedWire).isFailure)

        // 6. Field duplikat
        val dupPairs = parsed.fields.toList() + ("tenant_id" to TENANT_ID)
        val dupWire = "POSQR-REQ|v2|${b64UrlNoPad(encodeCanonical(dupPairs))}"
        assertTrue("Field duplikat harus ditolak", verifyRequestV2WireStrict(dupWire).isFailure)

        // 7. Field tak dikenal tambahan
        val extraPairs = parsed.fields.toList() + ("unknown_field" to "x")
        val extraWire = "POSQR-REQ|v2|${b64UrlNoPad(encodeCanonical(extraPairs))}"
        assertTrue("Field tambahan harus ditolak", verifyRequestV2WireStrict(extraWire).isFailure)

        // 8. Versi wire salah
        val wrongVersionWire = wire.replaceFirst("POSQR-REQ|v2|", "POSQR-REQ|v1|")
        assertTrue("Versi wire salah harus ditolak", verifyRequestV2WireStrict(wrongVersionWire).isFailure)

        // 9. Ukuran melebihi batas
        val oversized = "POSQR-REQ|v2|" + "A".repeat(QrPayloadSerializer.MAX_QR_PAYLOAD_BYTES + 16)
        assertTrue("Payload kebesaran harus ditolak", verifyRequestV2WireStrict(oversized).isFailure)
    }

    @Test
    fun syntheticResponseV2Fixture_decodesAndVerifiesWithProductionDecoder() {
        assertSavedSyntheticResponseFixtureValid()
    }

    @Test
    fun liveResponseV2_roundTripsThroughProductionUseCaseAndUnwrapsEcdhEnvelope() = runBlocking {
        val deviceKeys = SyntheticDeviceKeyProvider(generateEcP256KeyPair())
        val adminSigningKeys = generateEcP256KeyPair()
        val adminEphemeralKeys = generateEcP256KeyPair()
        val catalogKeyBytes = ByteArray(32) { (0x42 + it).toByte() }
        val repo = InMemoryLicenseRepo()

        val request = createLiveSyntheticRequestV2(deviceKeys, repo = repo)
        val posEcdhKp = requireNotNull(deviceKeys.ecdhKeyPairs[request.requestId])
        val response = buildSyntheticResponseV2(
            request = request,
            adminSigningKeyPair = adminSigningKeys,
            adminEphemeralKeyPair = adminEphemeralKeys,
            catalogKeyBytes = catalogKeyBytes,
        )
        val wire = QrPayloadSerializer.encodeResponseToWire(response)
        assertTrue(wire.startsWith("POSQR-RES|v2|"))

        val registry = TrustedPublicKeyRegistry(
            listOf(
                TrustedPublicKeyEntry(
                    keyId = ADMIN_KEY_ID,
                    algorithm = EcdsaQrSignatureVerifier.SUPPORTED_ALGORITHM,
                    spkiPublicKeyBytes = adminSigningKeys.public.encoded,
                    revoked = false,
                ),
            ),
        )
        var capturedCatalogKey: ByteArray? = null
        val verifyUseCase = VerifyAndApplyQrResponseUseCase(
            expectedProductId = PRODUCT_ID,
            publicKeyRegistry = registry,
            signatureVerifier = EcdsaQrSignatureVerifier(),
            licenseRepository = repo,
            clockProvider = ClockProvider { ISSUED_AT_MS + 30_000L },
            onVerifiedCatalogKeyEnvelope = { envelope, pending ->
                val unwrapped = unwrapEnvelopeOnJvmForTest(envelope, pending, posEcdhKp)
                assertEquals(envelope.keyFingerprintSha256, sha256Hex(unwrapped))
                DomainResult.Success(b64Std(unwrapped))
            },
            onVerifiedCatalogKeyMaterial = { _, hasEntitlement, version, sha256, keyB64 ->
                assertTrue(hasEntitlement)
                assertEquals(CATALOG_VERSION, version)
                assertEquals(CATALOG_ASSET_SHA256, sha256)
                capturedCatalogKey = Base64.getDecoder().decode(requireNotNull(keyB64))
                DomainResult.Success(Unit)
            },
            onQrRequestCompleted = { pending ->
                deviceKeys.deleteRequestEcdhKeyPair(pending.requestId)
            },
            allowLegacyPlaintextCatalogKey = false,
        )

        val result = verifyUseCase.executeWire(wire, PendingQrRequest.fromRequest(request))
        assertTrue("VerifyAndApplyQrResponseUseCase harus menerima Response v2 valid: $result", result is DomainResult.Success)
        assertArrayEquals(catalogKeyBytes, capturedCatalogKey)
        assertTrue(deviceKeys.deletedRequestIds.contains(request.requestId))
    }

    @Test
    fun responseV2NegativeMutations_areRejectedByProductionDecoderAndVerifier() = runBlocking {
        val deviceKeys = SyntheticDeviceKeyProvider(generateEcP256KeyPair())
        val adminSigningKeys = generateEcP256KeyPair()
        val adminEphemeralKeys = generateEcP256KeyPair()
        val repo = InMemoryLicenseRepo()
        val request = createLiveSyntheticRequestV2(deviceKeys, repo = repo)
        val response = buildSyntheticResponseV2(
            request = request,
            adminSigningKeyPair = adminSigningKeys,
            adminEphemeralKeyPair = adminEphemeralKeys,
        )
        val wire = QrPayloadSerializer.encodeResponseToWire(response)
        val parts = wire.split('|')
        val bodyBytes = decodeB64UrlNoPad(parts[2])
        val sigBytes = decodeB64UrlNoPad(parts[3])
        val bodyFields = decodeCanonicalStrict(bodyBytes)!!
        assertEquals(EXPECTED_RESPONSE_V2_FIELD_ORDER, bodyFields.keys.toList())

        val verifyUseCase = VerifyAndApplyQrResponseUseCase(
            expectedProductId = PRODUCT_ID,
            publicKeyRegistry = TrustedPublicKeyRegistry(
                listOf(
                    TrustedPublicKeyEntry(
                        keyId = ADMIN_KEY_ID,
                        algorithm = EcdsaQrSignatureVerifier.SUPPORTED_ALGORITHM,
                        spkiPublicKeyBytes = adminSigningKeys.public.encoded,
                        revoked = false,
                    ),
                ),
            ),
            signatureVerifier = EcdsaQrSignatureVerifier(),
            licenseRepository = repo,
            clockProvider = ClockProvider { ISSUED_AT_MS + 30_000L },
            allowLegacyPlaintextCatalogKey = false,
        )
        val pending = PendingQrRequest.fromRequest(request)

        // 1. Mutasi urutan field harus ditolak decoder produksi
        val reordered = bodyFields.toList().toMutableList().apply {
            val idxA = indexOfFirst { it.first == "salt_b64url" }
            val idxB = indexOfFirst { it.first == "iv_b64url" }
            val tmp = this[idxA]
            this[idxA] = this[idxB]
            this[idxB] = tmp
        }
        val reorderedWire = "POSQR-RES|v2|${b64UrlNoPad(encodeCanonical(reordered))}|${parts[3]}"
        val reorderedResult = QrPayloadSerializer.decodeResponseFromWire(reorderedWire)
        assertTrue(reorderedResult is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (reorderedResult as DomainResult.Failure).code)

        // 2. Mutasi field value harus ditolak verifikasi signature
        val mutatedBody = LinkedHashMap(bodyFields).apply { this["plan_code"] = "BIASA" }
        val mutatedWire = "POSQR-RES|v2|${b64UrlNoPad(encodeCanonical(mutatedBody.toList()))}|${parts[3]}"
        val mutatedResult = verifyUseCase.executeWire(mutatedWire, pending)
        assertTrue(mutatedResult is DomainResult.Failure)
        assertEquals(ErrorCode.QR_SIGNATURE_INVALID, (mutatedResult as DomainResult.Failure).code)

        // 3. Mutasi signature harus ditolak
        val badSig = sigBytes.copyOf().also { it[0] = (it[0].toInt() xor 0xFF).toByte() }
        val badSigWire = "POSQR-RES|v2|${parts[2]}|${b64UrlNoPad(badSig)}"
        val badSigResult = verifyUseCase.executeWire(badSigWire, pending)
        assertTrue(badSigResult is DomainResult.Failure)
        assertEquals(ErrorCode.QR_SIGNATURE_INVALID, (badSigResult as DomainResult.Failure).code)

        // 4. Missing field pada v2 harus ditolak decoder produksi
        val missingEnvelopeField = bodyFields.toList().filterNot { it.first == "key_fingerprint_sha256" }
        val missingWire = "POSQR-RES|v2|${b64UrlNoPad(encodeCanonical(missingEnvelopeField))}|${parts[3]}"
        assertTrue(QrPayloadSerializer.decodeResponseFromWire(missingWire) is DomainResult.Failure)

        // 5. Duplikasi field harus ditolak
        val dupWire = "POSQR-RES|v2|${b64UrlNoPad(encodeCanonical(bodyFields.toList() + ("key_id" to ADMIN_KEY_ID)))}|${parts[3]}"
        assertTrue(QrPayloadSerializer.decodeResponseFromWire(dupWire) is DomainResult.Failure)

        // 6. Header v1 dengan body v2 harus ditolak
        val headerMismatch = "POSQR-RES|v1|${parts[2]}|${parts[3]}"
        assertTrue(QrPayloadSerializer.decodeResponseFromWire(headerMismatch) is DomainResult.Failure)

        // 7. Plaintext catalog_key_b64 pada mode produksi (allowLegacyPlaintextCatalogKey = false) harus ditolak
        val legacyPlaintext = signResponseWithKey(
            adminSigningKeys,
            QrLicenseResponse(
                schemaVersion = "v1",
                responseId = "res-legacy-1",
                requestId = request.requestId,
                challengeId = request.challengeId,
                productId = request.productId,
                tenantId = request.tenantId,
                deviceId = request.deviceId,
                licenseId = "lic-legacy-1",
                planCode = PlanCode.PREMIUM,
                subscriptionStatus = SubscriptionStatus.ACTIVE,
                entitlements = setOf("CENTRAL_CATALOG", "POS_TRANSACTION"),
                issuedAtEpochMillis = ISSUED_AT_MS + 10_000L,
                validFromEpochMillis = ISSUED_AT_MS,
                validUntilEpochMillis = ISSUED_AT_MS + THIRTY_DAYS_MS,
                sequenceNumber = 1L,
                keyId = ADMIN_KEY_ID,
                signature = ByteArray(0),
                catalogVersion = CATALOG_VERSION,
                catalogAssetSha256 = CATALOG_ASSET_SHA256,
                catalogKeyB64 = b64Std(ByteArray(32) { 1 }),
            ),
        )
        val plaintextResult = verifyUseCase.executeWire(
            QrPayloadSerializer.encodeResponseToWire(legacyPlaintext),
            pending,
        )
        assertTrue(plaintextResult is DomainResult.Failure)
        assertEquals(ErrorCode.CATALOG_ASSET_CORRUPT, (plaintextResult as DomainResult.Failure).code)

        // 8. Versi wire tidak didukung
        val badVersion = "POSQR-RES|v3|${parts[2]}|${parts[3]}"
        assertTrue(QrPayloadSerializer.decodeResponseFromWire(badVersion) is DomainResult.Failure)
    }

    @Test
    fun fixtures_containNoPrivateKeysOrSecrets() {
        listOf(REQUEST_FIXTURE_PATH, RESPONSE_FIXTURE_PATH).forEach { path ->
            val content = loadFixtureText(path)
            for (marker in FORBIDDEN_SECRET_MARKERS) {
                assertFalse("Marker kunci privat/rahasia '$marker' ditemukan pada $path", content.contains(marker))
            }
        }
    }

    private fun assertSavedRequestGoldenVectorValid() {
        val json = loadFixtureText(REQUEST_FIXTURE_PATH)
        for (marker in FORBIDDEN_SECRET_MARKERS) {
            assertFalse("Fixture request tidak boleh memuat '$marker'", json.contains(marker))
        }
        val wire = extractJsonString(json, "wire_request")
        val verified = verifyRequestV2WireStrict(wire).getOrThrow()

        assertEquals("v2", extractJsonString(json, "schema_version"))
        assertEquals(EXPECTED_REQUEST_V2_FIELD_ORDER, extractJsonStringArray(json, "field_order"))
        assertTrue(
            "request_id harus UUID valid",
            isValidCanonicalUuid(verified.fields.getValue("request_id")),
        )
        assertTrue(
            "tenant_id harus UUID valid",
            isValidCanonicalUuid(verified.fields.getValue("tenant_id")),
        )
        assertEquals(REQUEST_ID, verified.fields.getValue("request_id"))
        assertEquals(TENANT_ID, verified.fields.getValue("tenant_id"))
        assertTrue(
            "device_id harus valid",
            DEVICE_ID_REGEX.matches(verified.fields.getValue("device_id")),
        )
        assertEquals(DEVICE_ID, verified.fields.getValue("device_id"))
        assertEquals(b64Std(verified.canonicalPayloadBytes), extractJsonString(json, "canonical_payload_bytes_b64"))
        assertEquals(b64Std(verified.canonicalForPairingBytes), extractJsonString(json, "canonical_for_pairing_b64"))
        assertEquals(b64Std(verified.canonicalForSignatureBytes), extractJsonString(json, "canonical_for_signature_b64"))
        assertEquals(
            verified.fields.getValue("device_signing_public_key_spki_b64"),
            extractJsonString(json, "device_signing_public_key_spki_b64url"),
        )
        assertEquals(
            verified.fields.getValue("device_signing_key_fingerprint_sha256"),
            extractJsonString(json, "device_signing_key_fingerprint_sha256"),
        )
        assertEquals(
            verified.fields.getValue("request_ecdh_public_key_spki_b64"),
            extractJsonString(json, "request_ecdh_public_key_spki_b64url"),
        )
        assertEquals(verified.expectedPairingCode, extractJsonString(json, "pairing_code"))
        assertEquals(
            verified.fields.getValue("request_signature_b64url"),
            extractJsonString(json, "request_signature_b64url"),
        )
        assertTrue(extractJsonBoolean(json, "signature_verification_result"))
        assertTrue(verified.signatureValid)
    }

    private fun assertSavedSyntheticResponseFixtureValid() {
        val json = loadFixtureText(RESPONSE_FIXTURE_PATH)
        for (marker in FORBIDDEN_SECRET_MARKERS) {
            assertFalse("Fixture response tidak boleh memuat '$marker'", json.contains(marker))
        }
        assertTrue(extractJsonBoolean(json, "synthetic_placeholder"))
        assertFalse(extractJsonBoolean(json, "is_real_admin_response"))

        val wire = extractJsonString(json, "wire_response")
        val decodedResult = QrPayloadSerializer.decodeResponseFromWire(wire)
        assertTrue("Decoder produksi harus menerima fixture Response v2: $decodedResult", decodedResult is DomainResult.Success)
        val decoded = (decodedResult as DomainResult.Success).data
        assertEquals("v2", decoded.schemaVersion)
        assertNotNull(decoded.catalogEnvelope)

        assertTrue("request_id response harus UUID valid", isValidCanonicalUuid(decoded.requestId))
        assertTrue("tenant_id response harus UUID valid", isValidCanonicalUuid(decoded.tenantId.value))
        assertTrue("bound_request_id harus UUID valid", isValidCanonicalUuid(extractJsonString(json, "bound_request_id")))
        assertEquals(REQUEST_ID, decoded.requestId)
        assertEquals(TENANT_ID, decoded.tenantId.value)
        assertEquals(DEVICE_ID, decoded.deviceId.value)
        assertTrue("device_id response harus valid", DEVICE_ID_REGEX.matches(decoded.deviceId.value))

        // Verifikasi konsistensi silang antara golden vector Request dan fixture Response
        val requestJson = loadFixtureText(REQUEST_FIXTURE_PATH)
        val requestVerified = verifyRequestV2WireStrict(extractJsonString(requestJson, "wire_request")).getOrThrow()
        assertEquals(requestVerified.fields.getValue("request_id"), extractJsonString(json, "bound_request_id"))
        assertEquals(requestVerified.fields.getValue("challenge_id"), extractJsonString(json, "bound_challenge_id"))
        assertEquals(requestVerified.fields.getValue("request_id"), decoded.requestId)
        assertEquals(requestVerified.fields.getValue("challenge_id"), decoded.challengeId)
        assertEquals(requestVerified.fields.getValue("tenant_id"), decoded.tenantId.value)
        assertEquals(requestVerified.fields.getValue("device_id"), decoded.deviceId.value)
        assertEquals(requestVerified.fields.getValue("product_id"), decoded.productId)
        assertEquals(requestVerified.fields.getValue("catalog_version"), decoded.catalogEnvelope?.catalogVersion)
        assertEquals(requestVerified.fields.getValue("catalog_asset_sha256"), decoded.catalogEnvelope?.catalogAssetSha256)

        val canonical = QrPayloadSerializer.canonicalResponseBytes(decoded)
        assertEquals(b64Std(canonical), extractJsonString(json, "canonical_payload_bytes_b64"))
        val decodedFields = decodeCanonicalStrict(canonical)!!
        assertEquals(EXPECTED_RESPONSE_V2_FIELD_ORDER, decodedFields.keys.toList())
        assertEquals(EXPECTED_RESPONSE_V2_FIELD_ORDER, extractJsonStringArray(json, "field_order"))

        val adminSpki = decodeB64UrlNoPad(extractJsonString(json, "admin_signing_public_key_spki_b64url"))
        val keyEntry = TrustedPublicKeyEntry(
            keyId = decoded.keyId,
            algorithm = EcdsaQrSignatureVerifier.SUPPORTED_ALGORITHM,
            spkiPublicKeyBytes = adminSpki,
            revoked = false,
        )
        assertTrue(EcdsaQrSignatureVerifier().verify(canonical, decoded.signature, keyEntry))
        assertTrue(extractJsonBoolean(json, "signature_verification_result"))
    }

    private fun buildRequestGoldenVectorJson(
        wireRequest: String,
        verified: ParsedRequestV2Result,
    ): String {
        val fieldOrderJson = EXPECTED_REQUEST_V2_FIELD_ORDER.joinToString(",\n    ") { "\"$it\"" }
        val fieldsJson = verified.fields.entries.joinToString(",\n    ") { (k, v) ->
            "\"${escapeJson(k)}\": \"${escapeJson(v)}\""
        }
        return """
{
  "artifact_type": "pos_qr_v2_request_golden_vector",
  "generated_by": "CreateQrLicenseRequestUseCase + QrPayloadSerializer.encodeRequestToWire",
  "synthetic": true,
  "contains_private_keys": false,
  "schema_version": "v2",
  "wire_request": "${escapeJson(wireRequest)}",
  "field_order": [
    $fieldOrderJson
  ],
  "fields": {
    $fieldsJson
  },
  "canonical_payload_bytes_b64": "${b64Std(verified.canonicalPayloadBytes)}",
  "canonical_for_pairing_b64": "${b64Std(verified.canonicalForPairingBytes)}",
  "canonical_for_signature_b64": "${b64Std(verified.canonicalForSignatureBytes)}",
  "device_signing_public_key_spki_b64url": "${escapeJson(verified.fields.getValue("device_signing_public_key_spki_b64"))}",
  "device_signing_key_fingerprint_sha256": "${escapeJson(verified.fields.getValue("device_signing_key_fingerprint_sha256"))}",
  "request_ecdh_public_key_spki_b64url": "${escapeJson(verified.fields.getValue("request_ecdh_public_key_spki_b64"))}",
  "pairing_code": "${escapeJson(verified.expectedPairingCode)}",
  "request_signature_b64url": "${escapeJson(verified.fields.getValue("request_signature_b64url"))}",
  "signature_algorithm": "${EcdsaQrSignatureVerifier.SUPPORTED_ALGORITHM}",
  "signature_verification_result": ${verified.signatureValid}
}
""".trimStart()
    }

    private fun buildSyntheticResponseFixtureJson(
        wireResponse: String,
        responseFields: LinkedHashMap<String, String>,
        responseCanonical: ByteArray,
        adminSigningPublicSpki: ByteArray,
        response: QrLicenseResponse,
        request: QrLicenseRequest,
    ): String {
        val fieldOrderJson = EXPECTED_RESPONSE_V2_FIELD_ORDER.joinToString(",\n    ") { "\"$it\"" }
        val fieldsJson = responseFields.entries.joinToString(",\n    ") { (k, v) ->
            "\"${escapeJson(k)}\": \"${escapeJson(v)}\""
        }
        return """
{
  "artifact_type": "pos_qr_v2_response_synthetic_fixture",
  "synthetic_placeholder": true,
  "is_real_admin_response": false,
  "contains_private_keys": false,
  "note": "Fixture sementara sintetis sesuai docs/05-API-CONTRACT.md P2-C untuk menguji decoder POS. BUKAN respons asli dari Platform Administrator App.",
  "schema_version": "v2",
  "bound_request_id": "${escapeJson(request.requestId)}",
  "bound_challenge_id": "${escapeJson(request.challengeId)}",
  "wire_response": "${escapeJson(wireResponse)}",
  "field_order": [
    $fieldOrderJson
  ],
  "fields": {
    $fieldsJson
  },
  "canonical_payload_bytes_b64": "${b64Std(responseCanonical)}",
  "admin_key_id": "${escapeJson(response.keyId)}",
  "admin_signing_public_key_spki_b64url": "${b64UrlNoPad(adminSigningPublicSpki)}",
  "admin_signing_key_fingerprint_sha256": "${sha256Hex(adminSigningPublicSpki)}",
  "signature_algorithm": "${EcdsaQrSignatureVerifier.SUPPORTED_ALGORITHM}",
  "response_signature_b64url": "${b64UrlNoPad(response.signature)}",
  "signature_verification_result": true
}
""".trimStart()
    }

    private fun encodeCanonical(orderedPairs: List<Pair<String, String>>): ByteArray {
        val builder = StringBuilder()
        for ((key, value) in orderedPairs) {
            val keyBytes = key.toByteArray(StandardCharsets.UTF_8)
            val valBytes = value.toByteArray(StandardCharsets.UTF_8)
            builder.append(keyBytes.size).append(':').append(key).append('=')
            builder.append(valBytes.size).append(':').append(value).append('\n')
        }
        return builder.toString().toByteArray(StandardCharsets.UTF_8)
    }

    private fun decodeCanonicalStrict(bytes: ByteArray): LinkedHashMap<String, String>? {
        val result = linkedMapOf<String, String>()
        var cursor = 0
        while (cursor < bytes.size) {
            val keyColon = indexOfByte(bytes, ':'.code.toByte(), cursor) ?: return null
            val keyLen = parseLength(bytes, cursor, keyColon) ?: return null
            val keyStart = keyColon + 1
            val keyEnd = keyStart + keyLen
            if (keyEnd >= bytes.size || bytes[keyEnd] != '='.code.toByte()) return null
            val key = String(bytes, keyStart, keyLen, StandardCharsets.UTF_8)

            val valLenStart = keyEnd + 1
            val valColon = indexOfByte(bytes, ':'.code.toByte(), valLenStart) ?: return null
            val valLen = parseLength(bytes, valLenStart, valColon) ?: return null
            val valStart = valColon + 1
            val valEnd = valStart + valLen
            if (valEnd >= bytes.size || bytes[valEnd] != '\n'.code.toByte()) return null
            val value = String(bytes, valStart, valLen, StandardCharsets.UTF_8)

            if (result.containsKey(key)) return null
            result[key] = value
            cursor = valEnd + 1
        }
        return result
    }

    private fun indexOfByte(bytes: ByteArray, target: Byte, fromIndex: Int): Int? {
        for (i in fromIndex until bytes.size) {
            if (bytes[i] == target) return i
        }
        return null
    }

    private fun parseLength(bytes: ByteArray, start: Int, end: Int): Int? {
        if (end <= start) return null
        val raw = String(bytes, start, end - start, StandardCharsets.UTF_8)
        val parsed = raw.toIntOrNull() ?: return null
        return if (parsed in 0..QrPayloadSerializer.MAX_QR_PAYLOAD_BYTES) parsed else null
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

    private fun extractJsonStringArray(json: String, key: String): List<String> {
        val needle = "\"$key\""
        val keyIdx = json.indexOf(needle)
        if (keyIdx < 0) error("Key JSON array '$key' tidak ditemukan.")
        val start = json.indexOf('[', keyIdx + needle.length)
        val end = json.indexOf(']', start + 1)
        if (start < 0 || end < 0) error("Array JSON '$key' tidak valid.")
        val result = mutableListOf<String>()
        var cursor = start + 1
        while (cursor < end) {
            val quoteStart = json.indexOf('"', cursor)
            if (quoteStart < 0 || quoteStart >= end) break
            val sb = StringBuilder()
            var i = quoteStart + 1
            while (i < end) {
                val ch = json[i]
                if (ch == '\\' && i + 1 < end) {
                    sb.append(json[i + 1])
                    i += 2
                } else if (ch == '"') {
                    result.add(sb.toString())
                    cursor = i + 1
                    break
                } else {
                    sb.append(ch)
                    i++
                }
            }
        }
        return result
    }
}
