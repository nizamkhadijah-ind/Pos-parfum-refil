package com.sumberbarokah.posparfumrefill.domain.license

import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.tenant.DeviceBindingStatus
import com.sumberbarokah.posparfumrefill.domain.tenant.DeviceFingerprintProvider
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID

/**
 * Kontrak verifikator tanda tangan digital QR lisensi (PUBLIC KEY ONLY).
 * Aplikasi POS DILARANG memuat private signing key.
 */
interface QrSignatureVerifier {
    fun verify(
        payloadBytes: ByteArray,
        signatureBytes: ByteArray,
        keyEntry: TrustedPublicKeyEntry
    ): Boolean
}

/**
 * Registri kunci publik tepercaya berbasis key_id untuk mendukung rotasi & pencabutan kunci.
 * Tidak menyimpan private key dalam bentuk apa pun.
 */
class TrustedPublicKeyRegistry(
    entries: Collection<TrustedPublicKeyEntry> = emptyList()
) {
    private val keysById: Map<String, TrustedPublicKeyEntry> =
        entries.associateBy { it.keyId.trim() }

    fun findActive(keyId: String): TrustedPublicKeyEntry? {
        val entry = keysById[keyId.trim()] ?: return null
        return if (entry.revoked) null else entry
    }

    fun containsKey(keyId: String): Boolean = keysById.containsKey(keyId.trim())
}

data class PosQrDeviceSigningIdentity(
    val publicKeySpkiB64Url: String,
    val fingerprintSha256: String,
)

data class PosQrRequestEcdhIdentity(
    val publicKeySpkiB64Url: String,
)

interface PosQrDeviceKeyProvider {
    fun stableSigningIdentity(): PosQrDeviceSigningIdentity
    fun createRequestEcdhKeyPair(requestId: String): PosQrRequestEcdhIdentity
    fun signRequest(canonicalRequestBytes: ByteArray): ByteArray
    fun deleteRequestEcdhKeyPair(requestId: String)
}

data class PosQrCatalogAssetMetadata(
    val catalogVersion: String,
    val catalogAssetSha256: String,
)

fun interface PosQrCatalogMetadataProvider {
    fun getMetadata(): DomainResult<PosQrCatalogAssetMetadata>
}

enum class QrRequestTransportVersion {
    V1,
    V2,
    V3,
}

data class DecodedQrLicenseRequest(
    val transportVersion: QrRequestTransportVersion,
    val request: QrLicenseRequest,
    val canonicalBytes: ByteArray,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is DecodedQrLicenseRequest) return false
        return transportVersion == other.transportVersion &&
            request == other.request &&
            canonicalBytes.contentEquals(other.canonicalBytes)
    }

    override fun hashCode(): Int {
        var result = transportVersion.hashCode()
        result = 31 * result + request.hashCode()
        result = 31 * result + canonicalBytes.contentHashCode()
        return result
    }
}

/**
 * Serialisasi kanonik deterministik versi v1/v2/v3 untuk permintaan dan balasan QR lisensi.
 * Menggunakan format length-prefixed UTF-8 untuk mencegah tabrakan delimiter.
 *
 * Transport QR Request v3: "POSQR3:" + Base45(ZLIB(canonicalRequestBytesV2))
 * Transport QR Request v2: "POSQR-REQ|v2|" + Base64URL_NoPad(canonicalRequestBytesV2)
 */
object QrPayloadSerializer {
    const val SUPPORTED_SCHEMA_VERSION = "v1"
    const val MAX_QR_PAYLOAD_BYTES = 4_096
    const val MAX_DECOMPRESSED_REQUEST_BYTES = ZlibTransportCodec.DEFAULT_MAX_DECOMPRESSED_BYTES
    const val MAX_V3_WIRE_CHARS = 8_192
    const val WIRE_PREFIX_REQ_V3 = "POSQR3:"

    private const val WIRE_PREFIX_REQ = "POSQR-REQ"
    private const val WIRE_PREFIX_RES = "POSQR-RES"
    private const val PAIRING_DOMAIN_V2 = "POS-PARFUM-PAIRING-V2\n"

    private val REQUEST_V1_FIELD_ORDER = listOf(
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
    )

    private val REQUEST_V2_FIELD_ORDER = REQUEST_V1_FIELD_ORDER + listOf(
        "device_signing_public_key_spki_b64",
        "device_signing_key_fingerprint_sha256",
        "request_ecdh_public_key_spki_b64",
        "catalog_version",
        "catalog_asset_sha256",
        "pairing_code",
        "request_signature_b64url",
    )

    private fun requestV1Fields(request: QrLicenseRequest): List<Pair<String, String>> = listOf(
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
    )

    private fun requestV2BaseFields(request: QrLicenseRequest): List<Pair<String, String>> =
        requestV1Fields(request) + listOf(
            "device_signing_public_key_spki_b64" to requireNotNull(request.deviceSigningPublicKeySpkiB64),
            "device_signing_key_fingerprint_sha256" to requireNotNull(request.deviceSigningKeyFingerprintSha256),
            "request_ecdh_public_key_spki_b64" to requireNotNull(request.requestEcdhPublicKeySpkiB64),
            "catalog_version" to requireNotNull(request.catalogVersion),
            "catalog_asset_sha256" to requireNotNull(request.catalogAssetSha256),
        )

    fun canonicalRequestBytesForPairing(request: QrLicenseRequest): ByteArray =
        encodeCanonical(requestV2BaseFields(request))

    fun canonicalRequestBytesForSignature(request: QrLicenseRequest): ByteArray =
        encodeCanonical(requestV2BaseFields(request) + ("pairing_code" to requireNotNull(request.pairingCode)))

    fun canonicalRequestBytes(request: QrLicenseRequest): ByteArray =
        if (request.schemaVersion == "v2") {
            encodeCanonical(
                requestV2BaseFields(request) +
                    ("pairing_code" to requireNotNull(request.pairingCode)) +
                    ("request_signature_b64url" to Base64.getUrlEncoder().withoutPadding()
                        .encodeToString(requireNotNull(request.requestSignature)))
            )
        } else {
            encodeCanonical(requestV1Fields(request))
        }

    fun canonicalResponseBytes(response: QrLicenseResponse): ByteArray {
        val pairs = mutableListOf(
            "schema_version" to response.schemaVersion,
            "response_id" to response.responseId,
            "request_id" to response.requestId,
            "challenge_id" to response.challengeId,
            "product_id" to response.productId,
            "tenant_id" to response.tenantId.value,
            "device_id" to response.deviceId.value,
            "license_id" to response.licenseId,
            "plan_code" to response.planCode.name,
            "subscription_status" to response.subscriptionStatus.name,
            "entitlements" to response.entitlements.map { it.trim() }.filter { it.isNotEmpty() }.sorted().joinToString(","),
            "issued_at" to response.issuedAtEpochMillis.toString(),
            "valid_from" to response.validFromEpochMillis.toString(),
            "valid_until" to response.validUntilEpochMillis.toString(),
            "sequence_number" to response.sequenceNumber.toString(),
            "key_id" to response.keyId,
        )
        val envelope = response.catalogEnvelope
        if (envelope != null) {
            require(response.schemaVersion == "v2") { "Catalog envelope requires response schema v2." }
            require(response.catalogKeyB64.isNullOrBlank()) { "Plaintext catalog key is forbidden with v2 envelope." }
            pairs += listOf(
                "envelope_version" to envelope.envelopeVersion,
                "admin_ephemeral_public_key_spki_b64url" to envelope.adminEphemeralPublicKeySpkiB64Url,
                "salt_b64url" to envelope.saltB64Url,
                "iv_b64url" to envelope.ivB64Url,
                "ciphertext_with_tag_b64url" to envelope.ciphertextWithTagB64Url,
                "catalog_version" to envelope.catalogVersion,
                "catalog_asset_sha256" to envelope.catalogAssetSha256,
                "key_fingerprint_sha256" to envelope.keyFingerprintSha256,
            )
        } else {
            require(response.schemaVersion == "v1") { "Response schema v2 requires an encrypted catalog envelope." }
            if (!response.catalogVersion.isNullOrBlank()) pairs += "catalog_version" to response.catalogVersion.trim()
            if (!response.catalogAssetSha256.isNullOrBlank()) pairs += "catalog_asset_sha256" to response.catalogAssetSha256.trim()
            if (!response.catalogKeyB64.isNullOrBlank()) pairs += "catalog_key_b64" to response.catalogKeyB64.trim()
        }
        return encodeCanonical(pairs)
    }

    fun computePairingCodeV2(request: QrLicenseRequest): String {
        val pairingInput = PAIRING_DOMAIN_V2.toByteArray(StandardCharsets.UTF_8) +
            canonicalRequestBytesForPairing(request)
        val pairingDigest = MessageDigest.getInstance("SHA-256").digest(pairingInput)
        val pairingNumber = (
            ((pairingDigest[0].toLong() and 0xffL) shl 24) or
                ((pairingDigest[1].toLong() and 0xffL) shl 16) or
                ((pairingDigest[2].toLong() and 0xffL) shl 8) or
                (pairingDigest[3].toLong() and 0xffL)
            ) % 100_000_000L
        return pairingNumber.toString().padStart(8, '0')
    }

    fun encodeRequestToWire(request: QrLicenseRequest): String = encodeRequestToWireV2(request)

    fun encodeRequestToWire(
        request: QrLicenseRequest,
        transportVersion: QrRequestTransportVersion
    ): String = when (transportVersion) {
        QrRequestTransportVersion.V1 -> {
            require(request.schemaVersion == "v1") { "Transport v1 hanya untuk schemaVersion v1." }
            val body = Base64.getUrlEncoder().withoutPadding().encodeToString(canonicalRequestBytes(request))
            "$WIRE_PREFIX_REQ|v1|$body"
        }
        QrRequestTransportVersion.V2 -> encodeRequestToWireV2(request)
        QrRequestTransportVersion.V3 -> encodeRequestToWireV3(request)
    }

    fun encodeRequestForPos(request: QrLicenseRequest): String =
        if (request.schemaVersion == "v2") {
            encodeRequestToWireV3(request)
        } else {
            encodeRequestToWireV2(request)
        }

    fun encodeRequestToWireV2(request: QrLicenseRequest): String {
        val body = Base64.getUrlEncoder().withoutPadding().encodeToString(canonicalRequestBytes(request))
        return "$WIRE_PREFIX_REQ|${request.schemaVersion}|$body"
    }

    fun encodeRequestToWireV3(request: QrLicenseRequest): String {
        require(request.schemaVersion == "v2") { "Transport QR Request v3 memerlukan schemaVersion v2." }
        val canonicalBytes = canonicalRequestBytes(request)
        val compressed = ZlibTransportCodec.compress(
            input = canonicalBytes,
            maxInputBytes = MAX_DECOMPRESSED_REQUEST_BYTES
        ).getOrThrow()
        val encoded = Base45Codec.encode(compressed)
        return "$WIRE_PREFIX_REQ_V3$encoded"
    }

    fun decodeRequestFromWire(wireText: String): DomainResult<DecodedQrLicenseRequest> {
        if (wireText.isBlank()) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Muatan QR permintaan lisensi kosong.",
                retryable = false
            )
        }

        val transportVersion: QrRequestTransportVersion
        val canonicalBytes: ByteArray
        val expectedSchemaVersion: String

        if (wireText.startsWith(WIRE_PREFIX_REQ_V3)) {
            if (wireText.length > MAX_V3_WIRE_CHARS) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Ukuran wire QR permintaan v3 melebihi batas maksimum.",
                    retryable = false
                )
            }
            val body = wireText.removePrefix(WIRE_PREFIX_REQ_V3)
            if (body.isEmpty()) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Body Base45 pada QR permintaan v3 kosong.",
                    retryable = false
                )
            }
            val compressed = Base45Codec.decode(body).getOrElse {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Body Base45 QR permintaan v3 tidak valid.",
                    retryable = false
                )
            }
            canonicalBytes = ZlibTransportCodec.decompress(
                compressed = compressed,
                maxDecompressedBytes = MAX_DECOMPRESSED_REQUEST_BYTES
            ).getOrElse { err ->
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = err.message ?: "Stream ZLIB QR permintaan v3 tidak valid.",
                    retryable = false
                )
            }
            transportVersion = QrRequestTransportVersion.V3
            expectedSchemaVersion = "v2"
        } else {
            val trimmed = wireText.trim()
            val byteLength = trimmed.toByteArray(StandardCharsets.UTF_8).size
            if (byteLength > MAX_QR_PAYLOAD_BYTES) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Ukuran wire QR permintaan melebihi batas maksimum.",
                    retryable = false
                )
            }
            val parts = trimmed.split('|')
            if (parts.size != 3 || parts[0] != WIRE_PREFIX_REQ) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Format QR permintaan lisensi tidak dikenali.",
                    retryable = false
                )
            }
            expectedSchemaVersion = parts[1]
            if (expectedSchemaVersion !in setOf("v1", "v2")) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Versi format QR permintaan tidak didukung.",
                    retryable = false
                )
            }
            if (parts[2].isEmpty()) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Muatan Base64URL QR permintaan kosong.",
                    retryable = false
                )
            }
            canonicalBytes = try {
                Base64.getUrlDecoder().decode(parts[2])
            } catch (_: IllegalArgumentException) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Muatan QR permintaan rusak atau tidak dapat didekode.",
                    retryable = false
                )
            }
            transportVersion = if (expectedSchemaVersion == "v2") {
                QrRequestTransportVersion.V2
            } else {
                QrRequestTransportVersion.V1
            }
        }

        val fields = decodeCanonical(canonicalBytes)
            ?: return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Struktur data kanonik QR permintaan tidak valid.",
                retryable = false
            )

        val expectedOrder = if (expectedSchemaVersion == "v2") {
            REQUEST_V2_FIELD_ORDER
        } else {
            REQUEST_V1_FIELD_ORDER
        }
        if (fields.keys.toList() != expectedOrder) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Urutan field QR permintaan tidak sesuai kontrak.",
                retryable = false
            )
        }

        return try {
            val schemaVersion = requireField(fields, "schema_version")
            if (schemaVersion != expectedSchemaVersion) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Versi schema QR permintaan tidak cocok dengan format transport.",
                    retryable = false
                )
            }
            val request = if (expectedSchemaVersion == "v2") {
                val signatureB64 = requireField(fields, "request_signature_b64url")
                val signatureBytes = Base64.getUrlDecoder().decode(signatureB64)
                if (signatureBytes.isEmpty()) {
                    throw IllegalArgumentException("Empty request signature")
                }
                QrLicenseRequest(
                    schemaVersion = schemaVersion,
                    requestId = requireField(fields, "request_id"),
                    challengeId = requireField(fields, "challenge_id"),
                    issuedAtEpochMillis = requireField(fields, "issued_at").toLong(),
                    expiresAtEpochMillis = requireField(fields, "expires_at").toLong(),
                    productId = requireField(fields, "product_id"),
                    tenantId = TenantId(requireField(fields, "tenant_id")),
                    deviceId = DeviceId(requireField(fields, "device_id")),
                    deviceFingerprint = requireField(fields, "device_fingerprint"),
                    requestType = QrRequestType.valueOf(requireField(fields, "request_type")),
                    currentSequence = requireField(fields, "current_sequence").toLong(),
                    deviceSigningPublicKeySpkiB64 = requireField(fields, "device_signing_public_key_spki_b64"),
                    deviceSigningKeyFingerprintSha256 = requireField(fields, "device_signing_key_fingerprint_sha256"),
                    requestEcdhPublicKeySpkiB64 = requireField(fields, "request_ecdh_public_key_spki_b64"),
                    pairingCode = requireField(fields, "pairing_code"),
                    requestSignature = signatureBytes,
                    catalogVersion = requireField(fields, "catalog_version"),
                    catalogAssetSha256 = requireField(fields, "catalog_asset_sha256"),
                )
            } else {
                QrLicenseRequest(
                    schemaVersion = schemaVersion,
                    requestId = requireField(fields, "request_id"),
                    challengeId = requireField(fields, "challenge_id"),
                    issuedAtEpochMillis = requireField(fields, "issued_at").toLong(),
                    expiresAtEpochMillis = requireField(fields, "expires_at").toLong(),
                    productId = requireField(fields, "product_id"),
                    tenantId = TenantId(requireField(fields, "tenant_id")),
                    deviceId = DeviceId(requireField(fields, "device_id")),
                    deviceFingerprint = requireField(fields, "device_fingerprint"),
                    requestType = QrRequestType.valueOf(requireField(fields, "request_type")),
                    currentSequence = requireField(fields, "current_sequence").toLong(),
                )
            }
            DomainResult.Success(
                DecodedQrLicenseRequest(
                    transportVersion = transportVersion,
                    request = request,
                    canonicalBytes = canonicalBytes,
                )
            )
        } catch (_: IllegalArgumentException) {
            DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Isi field QR permintaan tidak sesuai kontrak.",
                retryable = false
            )
        }
    }

    fun encodeResponseToWire(response: QrLicenseResponse): String {
        val body = Base64.getUrlEncoder().withoutPadding().encodeToString(canonicalResponseBytes(response))
        val sig = Base64.getUrlEncoder().withoutPadding().encodeToString(response.signature)
        return "$WIRE_PREFIX_RES|${response.schemaVersion}|$body|$sig"
    }

    fun decodeResponseFromWire(wireText: String): DomainResult<QrLicenseResponse> {
        val trimmed = wireText.trim()
        val byteLength = trimmed.toByteArray(StandardCharsets.UTF_8).size
        if (byteLength == 0 || byteLength > MAX_QR_PAYLOAD_BYTES) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Ukuran atau isi QR lisensi tidak valid.",
                retryable = false
            )
        }

        val parts = trimmed.split('|')
        if (parts.size != 4 || parts[0] != WIRE_PREFIX_RES) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Format QR balasan lisensi tidak dikenali.",
                retryable = false
            )
        }

        val version = parts[1]
        if (version !in setOf("v1", "v2")) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Versi format QR lisensi tidak didukung.",
                retryable = false
            )
        }

        val payloadBytes = try {
            Base64.getUrlDecoder().decode(parts[2])
        } catch (_: IllegalArgumentException) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Muatan QR lisensi rusak atau tidak dapat dibaca.",
                retryable = false
            )
        }

        val signatureBytes = try {
            Base64.getUrlDecoder().decode(parts[3])
        } catch (_: IllegalArgumentException) {
            return DomainResult.Failure(
                code = ErrorCode.QR_SIGNATURE_INVALID,
                safeMessage = "Tanda tangan QR lisensi tidak valid.",
                retryable = false
            )
        }

        if (signatureBytes.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.QR_SIGNATURE_INVALID,
                safeMessage = "Tanda tangan QR lisensi tidak tersedia.",
                retryable = false
            )
        }

        val fields = decodeCanonical(payloadBytes)
            ?: return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Struktur data QR lisensi tidak valid.",
                retryable = false
            )
        val mandatoryOrder = listOf(
            "schema_version", "response_id", "request_id", "challenge_id", "product_id",
            "tenant_id", "device_id", "license_id", "plan_code", "subscription_status",
            "entitlements", "issued_at", "valid_from", "valid_until", "sequence_number", "key_id",
        )
        val expectedOrder = if (version == "v2") {
            mandatoryOrder + listOf(
                "envelope_version", "admin_ephemeral_public_key_spki_b64url", "salt_b64url",
                "iv_b64url", "ciphertext_with_tag_b64url", "catalog_version",
                "catalog_asset_sha256", "key_fingerprint_sha256",
            )
        } else {
            mandatoryOrder + listOfNotNull(
                "catalog_version".takeIf { fields.containsKey(it) },
                "catalog_asset_sha256".takeIf { fields.containsKey(it) },
                "catalog_key_b64".takeIf { fields.containsKey(it) },
            )
        }
        if (fields.keys.toList() != expectedOrder) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Urutan field QR lisensi tidak sesuai kontrak.",
                retryable = false,
            )
        }

        return try {
            val entitlementsRaw = fields["entitlements"].orEmpty()
            val entitlements = entitlementsRaw.split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()

            val response = QrLicenseResponse(
                schemaVersion = requireField(fields, "schema_version"),
                responseId = requireField(fields, "response_id"),
                requestId = requireField(fields, "request_id"),
                challengeId = requireField(fields, "challenge_id"),
                productId = requireField(fields, "product_id"),
                tenantId = TenantId(requireField(fields, "tenant_id")),
                deviceId = DeviceId(requireField(fields, "device_id")),
                licenseId = requireField(fields, "license_id"),
                planCode = PlanCode.valueOf(requireField(fields, "plan_code")),
                subscriptionStatus = SubscriptionStatus.valueOf(requireField(fields, "subscription_status")),
                entitlements = entitlements,
                issuedAtEpochMillis = requireField(fields, "issued_at").toLong(),
                validFromEpochMillis = requireField(fields, "valid_from").toLong(),
                validUntilEpochMillis = requireField(fields, "valid_until").toLong(),
                sequenceNumber = requireField(fields, "sequence_number").toLong(),
                keyId = requireField(fields, "key_id"),
                signature = signatureBytes,
                catalogVersion = fields["catalog_version"]?.takeIf { it.isNotBlank() },
                catalogAssetSha256 = fields["catalog_asset_sha256"]?.takeIf { it.isNotBlank() },
                catalogKeyB64 = fields["catalog_key_b64"]?.takeIf { it.isNotBlank() },
                catalogEnvelope = if (version == "v2") QrCatalogKeyEnvelope(
                    envelopeVersion = requireField(fields, "envelope_version"),
                    adminEphemeralPublicKeySpkiB64Url = requireField(fields, "admin_ephemeral_public_key_spki_b64url"),
                    saltB64Url = requireField(fields, "salt_b64url"),
                    ivB64Url = requireField(fields, "iv_b64url"),
                    ciphertextWithTagB64Url = requireField(fields, "ciphertext_with_tag_b64url"),
                    catalogVersion = requireField(fields, "catalog_version"),
                    catalogAssetSha256 = requireField(fields, "catalog_asset_sha256"),
                    keyFingerprintSha256 = requireField(fields, "key_fingerprint_sha256"),
                ) else null
            )
            if (response.schemaVersion != version) {
                DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Versi header dan isi QR lisensi tidak cocok.",
                    retryable = false
                )
            } else {
                DomainResult.Success(response)
            }
        } catch (_: IllegalArgumentException) {
            DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Isi field QR lisensi tidak sesuai kontrak.",
                retryable = false
            )
        }
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val hex = StringBuilder(digest.size * 2)
        for (b in digest) {
            val value = b.toInt() and 0xFF
            hex.append(HEX_CHARS[value ushr 4])
            hex.append(HEX_CHARS[value and 0x0F])
        }
        return hex.toString()
    }

    private fun requireField(map: Map<String, String>, key: String): String {
        val value = map[key] ?: throw IllegalArgumentException("Missing $key")
        if (value.isBlank()) throw IllegalArgumentException("Blank $key")
        return value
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

    private fun decodeCanonical(bytes: ByteArray): Map<String, String>? {
        if (bytes.isEmpty()) return null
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
        return if (parsed >= 0 && parsed <= MAX_QR_PAYLOAD_BYTES) parsed else null
    }

    private val HEX_CHARS = charArrayOf(
        '0', '1', '2', '3', '4', '5', '6', '7', '8', '9',
        'a', 'b', 'c', 'd', 'e', 'f'
    )
}

/**
 * Use case membuat QR permintaan lisensi dengan challenge acak 32-byte dan TTL maksimal 10 menit.
 */
class CreateQrLicenseRequestUseCase(
    private val productId: String,
    private val licenseRepository: LicenseRepository,
    private val deviceFingerprintProvider: DeviceFingerprintProvider,
    private val clockProvider: ClockProvider,
    private val secureRandom: SecureRandom = SecureRandom(),
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
    private val deviceKeyProvider: PosQrDeviceKeyProvider? = null,
    private val catalogMetadataProvider: PosQrCatalogMetadataProvider? = null,
    private val requireDeviceV2: Boolean = false
) {
    suspend fun execute(
        tenantId: TenantId,
        requestType: QrRequestType,
        ttlMillis: Long = DEFAULT_CHALLENGE_TTL_MILLIS
    ): DomainResult<QrLicenseRequest> {
        if (ttlMillis <= 0L || ttlMillis > MAX_CHALLENGE_TTL_MILLIS) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Masa berlaku challenge QR maksimal 10 menit.",
                retryable = false
            )
        }

        if (requireDeviceV2 && (deviceKeyProvider == null || catalogMetadataProvider == null)) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Aktivasi aman memerlukan Android 12 atau lebih baru dengan Android Keystore yang mendukung ECDH.",
                retryable = false,
            )
        }

        val currentState = licenseRepository.getLicenseState(tenantId)
        if (requestType == QrRequestType.ACTIVATE_TRIAL && currentState?.demoStartedAtEpochMillis != null) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Masa percobaan demo 14 hari sudah pernah digunakan untuk toko ini.",
                retryable = false
            )
        }
        val now = clockProvider.nowEpochMillis()
        val challengeBytes = ByteArray(CHALLENGE_LENGTH_BYTES)
        secureRandom.nextBytes(challengeBytes)
        val challengeId = Base64.getUrlEncoder().withoutPadding().encodeToString(challengeBytes)

        val requestId = idGenerator()
        val base = QrLicenseRequest(
            schemaVersion = if (deviceKeyProvider == null) "v1" else "v2",
            requestId = requestId,
            challengeId = challengeId,
            issuedAtEpochMillis = now,
            expiresAtEpochMillis = now + ttlMillis,
            productId = productId,
            tenantId = tenantId,
            deviceId = deviceFingerprintProvider.currentDeviceId(),
            deviceFingerprint = deviceFingerprintProvider.currentDeviceFingerprint(),
            requestType = requestType,
            currentSequence = currentState?.lastSequence ?: 0L,
        )
        val provider = deviceKeyProvider ?: return DomainResult.Success(base)
        return try {
            val catalogMetadata = when (val metadataResult = catalogMetadataProvider?.getMetadata()) {
                is DomainResult.Success -> metadataResult.data
                is DomainResult.Failure -> return metadataResult
                null -> return DomainResult.Failure(
                    code = ErrorCode.CATALOG_ASSET_CORRUPT,
                    safeMessage = "Metadata katalog pusat tidak tersedia untuk QR v2.",
                    retryable = false,
                )
            }
            val signingIdentity = provider.stableSigningIdentity()
            val ecdhIdentity = provider.createRequestEcdhKeyPair(requestId)
            val unsigned = base.copy(
                deviceSigningPublicKeySpkiB64 = signingIdentity.publicKeySpkiB64Url,
                deviceSigningKeyFingerprintSha256 = signingIdentity.fingerprintSha256,
                requestEcdhPublicKeySpkiB64 = ecdhIdentity.publicKeySpkiB64Url,
                catalogVersion = catalogMetadata.catalogVersion,
                catalogAssetSha256 = catalogMetadata.catalogAssetSha256,
            )
            val withPairing = unsigned.copy(
                pairingCode = QrPayloadSerializer.computePairingCodeV2(unsigned)
            )
            val signature = provider.signRequest(
                QrPayloadSerializer.canonicalRequestBytesForSignature(withPairing),
            )
            DomainResult.Success(withPairing.copy(requestSignature = signature))
        } catch (_: Exception) {
            provider.deleteRequestEcdhKeyPair(requestId)
            DomainResult.Failure(
                code = ErrorCode.QR_SIGNATURE_INVALID,
                safeMessage = "Identitas keamanan perangkat tidak dapat menyiapkan QR aktivasi v2.",
                retryable = false,
            )
        }
    }

    companion object {
        const val CHALLENGE_LENGTH_BYTES = 32
        const val DEFAULT_CHALLENGE_TTL_MILLIS = 10L * 60L * 1_000L
        const val MAX_CHALLENGE_TTL_MILLIS = 10L * 60L * 1_000L
    }
}

/**
 * Use case verifikasi dan penerapan atomik QR balasan lisensi:
 * 1. Versi skema & integritas payload.
 * 2. Lookup key_id pada TrustedPublicKeyRegistry (hanya public key) & verifikasi tanda tangan digital.
 * 3. Binding product_id, tenant_id, dan device_id.
 * 4. Kecocokan requestId, challengeId, dan expiry (maksimal 10 menit).
 * 5. Anti-replay challenge dan sequence_number monotonik.
 * 6. Rentang validFrom <= validUntil yang absolut (tidak relatif).
 * 7. Commit atomik ke license_state, used_license_challenge, device_binding (bila relevan), dan audit_log.
 */
class VerifyAndApplyQrResponseUseCase(
    private val expectedProductId: String,
    private val publicKeyRegistry: TrustedPublicKeyRegistry,
    private val signatureVerifier: QrSignatureVerifier,
    private val licenseRepository: LicenseRepository,
    private val clockProvider: ClockProvider,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
    private val onVerifiedCatalogKeyMaterial: ((TenantId, Boolean, String?, String?, String?) -> DomainResult<Unit>)? = null,
    private val onVerifiedCatalogKeyEnvelope: ((QrCatalogKeyEnvelope, PendingQrRequest) -> DomainResult<String>)? = null,
    private val onQrRequestCompleted: ((PendingQrRequest) -> Unit)? = null,
    private val allowLegacyPlaintextCatalogKey: Boolean = false
) {
    suspend fun executeWire(
        wirePayload: String,
        pendingRequest: PendingQrRequest,
        actorUserId: UserId? = null
    ): DomainResult<LicenseStateRecord> {
        val decoded = QrPayloadSerializer.decodeResponseFromWire(wirePayload)
        if (decoded is DomainResult.Failure) return decoded
        return execute(
            response = (decoded as DomainResult.Success).data,
            pendingRequest = pendingRequest,
            actorUserId = actorUserId
        )
    }

    suspend fun execute(
        response: QrLicenseResponse,
        pendingRequest: PendingQrRequest,
        actorUserId: UserId? = null
    ): DomainResult<LicenseStateRecord> {
        val now = clockProvider.nowEpochMillis()

        // 1. Schema version check
        if (response.schemaVersion !in setOf("v1", "v2")) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Versi QR lisensi tidak didukung.",
                retryable = false
            )
        }

        if (!allowLegacyPlaintextCatalogKey && !response.catalogKeyB64.isNullOrBlank()) {
            return DomainResult.Failure(
                code = ErrorCode.CATALOG_ASSET_CORRUPT,
                safeMessage = "Kunci katalog plaintext dilarang pada build produksi.",
                retryable = false,
            )
        }

        // 2. Trusted public key lookup & digital signature verification
        val keyEntry = publicKeyRegistry.findActive(response.keyId)
            ?: return DomainResult.Failure(
                code = ErrorCode.QR_SIGNATURE_INVALID,
                safeMessage = "Kunci verifikasi tanda tangan QR tidak dikenal atau telah dicabut.",
                retryable = false
            )

        val canonicalBytes = QrPayloadSerializer.canonicalResponseBytes(response)
        if (response.signature.isEmpty() || !signatureVerifier.verify(canonicalBytes, response.signature, keyEntry)) {
            return DomainResult.Failure(
                code = ErrorCode.QR_SIGNATURE_INVALID,
                safeMessage = "Tanda tangan digital QR lisensi tidak valid.",
                retryable = false
            )
        }

        // 3. Product, tenant, and device binding check
        if (response.productId != expectedProductId || response.productId != pendingRequest.productId) {
            return DomainResult.Failure(
                code = ErrorCode.QR_BINDING_MISMATCH,
                safeMessage = "QR lisensi bukan untuk produk aplikasi ini.",
                retryable = false
            )
        }
        if (response.tenantId != pendingRequest.tenantId) {
            return DomainResult.Failure(
                code = ErrorCode.QR_BINDING_MISMATCH,
                safeMessage = "QR lisensi bukan untuk toko yang aktif.",
                retryable = false
            )
        }
        if (response.deviceId != pendingRequest.deviceId) {
            return DomainResult.Failure(
                code = ErrorCode.QR_BINDING_MISMATCH,
                safeMessage = "QR lisensi bukan untuk perangkat ini.",
                retryable = false
            )
        }

        // 4. Request & challenge matching + expiry (max 10 minutes)
        if (response.requestId != pendingRequest.requestId || response.challengeId != pendingRequest.challengeId) {
            return DomainResult.Failure(
                code = ErrorCode.QR_BINDING_MISMATCH,
                safeMessage = "QR balasan tidak cocok dengan permintaan aktif.",
                retryable = false
            )
        }
        if (now > pendingRequest.expiresAtEpochMillis) {
            return DomainResult.Failure(
                code = ErrorCode.QR_EXPIRED,
                safeMessage = "Challenge QR sudah kedaluwarsa. Buat permintaan QR baru.",
                retryable = false
            )
        }

        // 5. Absolute validity period sanity (rentang wajib valid dan strictly positive)
        if (response.validUntilEpochMillis <= response.validFromEpochMillis ||
            response.issuedAtEpochMillis <= 0L ||
            response.validFromEpochMillis <= 0L ||
            response.validUntilEpochMillis <= 0L
        ) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Rentang masa berlaku QR lisensi tidak valid.",
                retryable = false
            )
        }

        // 6. Replay & anti-rollback sequence check
        if (response.sequenceNumber <= 0L) {
            return DomainResult.Failure(
                code = ErrorCode.QR_REPLAY,
                safeMessage = "Nomor urut lisensi tidak valid.",
                retryable = false
            )
        }
        if (licenseRepository.isChallengeUsed(response.tenantId, response.challengeId)) {
            return DomainResult.Failure(
                code = ErrorCode.QR_REPLAY,
                safeMessage = "Challenge QR ini sudah pernah digunakan.",
                retryable = false
            )
        }
        if (licenseRepository.isSequenceUsed(response.tenantId, response.sequenceNumber)) {
            return DomainResult.Failure(
                code = ErrorCode.QR_REPLAY,
                safeMessage = "Nomor urut QR lisensi ini sudah pernah digunakan.",
                retryable = false
            )
        }

        val existingState = licenseRepository.getLicenseState(response.tenantId)
        if (existingState != null && response.sequenceNumber <= existingState.lastSequence) {
            return DomainResult.Failure(
                code = ErrorCode.QR_REPLAY,
                safeMessage = "Nomor urut QR lisensi lebih lama atau sama dengan status lisensi saat ini.",
                retryable = false
            )
        }
        if (response.subscriptionStatus == SubscriptionStatus.DEMO && existingState?.demoStartedAtEpochMillis != null) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Masa percobaan demo 14 hari sudah pernah digunakan untuk toko ini.",
                retryable = false
            )
        }

        // 7. Build next license state atomically (valid QR revalidation clears clock_anomaly)
        val isDemo = response.subscriptionStatus == SubscriptionStatus.DEMO
        val demoStartedAt = if (isDemo) response.validFromEpochMillis else existingState?.demoStartedAtEpochMillis
        val demoExpiresAt = if (isDemo) {
            minOf(response.validUntilEpochMillis, LicensePolicyEvaluator.calculateDemoExpiresAt(response.validFromEpochMillis))
        } else {
            existingState?.demoExpiresAtEpochMillis
        }

        val paidStartedAt = if (!isDemo && response.subscriptionStatus == SubscriptionStatus.ACTIVE) {
            response.validFromEpochMillis
        } else {
            existingState?.paidPeriodStartedAtEpochMillis
        }
        val paidExpiresAt = if (!isDemo && response.subscriptionStatus == SubscriptionStatus.ACTIVE) {
            response.validUntilEpochMillis
        } else {
            existingState?.paidPeriodExpiresAtEpochMillis
        }
        val graceExpiresAt = if (!isDemo && paidExpiresAt != null) {
            LicensePolicyEvaluator.calculateGraceExpiresAt(paidExpiresAt)
        } else {
            existingState?.graceExpiresAtEpochMillis
        }

        val nextTrustedTime = maxOf(
            existingState?.lastTrustedTimeEpochMillis ?: 0L,
            response.issuedAtEpochMillis,
            now
        )

        val newState = LicenseStateRecord(
            id = existingState?.id ?: idGenerator(),
            tenantId = response.tenantId,
            planCode = if (isDemo) PlanCode.PREMIUM else response.planCode,
            subscriptionStatus = response.subscriptionStatus,
            demoStartedAtEpochMillis = demoStartedAt,
            demoExpiresAtEpochMillis = demoExpiresAt,
            paidPeriodStartedAtEpochMillis = paidStartedAt,
            paidPeriodExpiresAtEpochMillis = paidExpiresAt,
            graceExpiresAtEpochMillis = graceExpiresAt,
            recoveryMode = response.subscriptionStatus == SubscriptionStatus.RECOVERY_MODE,
            lastVerifiedAtEpochMillis = now,
            lastTrustedTimeEpochMillis = nextTrustedTime,
            lastSequence = response.sequenceNumber,
            lastPayload = canonicalBytes,
            lastSignature = response.signature.copyOf(),
            clockAnomaly = false,
            updatedAtEpochMillis = now
        )

        val usedChallenge = UsedLicenseChallengeRecord(
            id = idGenerator(),
            tenantId = response.tenantId,
            challengeId = response.challengeId,
            sequenceNumber = response.sequenceNumber,
            usedAtEpochMillis = now,
            payloadHash = QrPayloadSerializer.sha256Hex(canonicalBytes)
        )

        val bindingMutation = when (pendingRequest.requestType) {
            QrRequestType.ACTIVATE_TRIAL,
            QrRequestType.ACTIVATE_LICENSE,
            QrRequestType.RECOVER_LICENSE,
            QrRequestType.TRANSFER_DEVICE -> LicenseDeviceBindingMutation(
                newActiveFingerprint = pendingRequest.deviceFingerprint,
                authorizationReference = "QR:${response.responseId}:seq=${response.sequenceNumber}",
                revokeOnly = false,
                replaceStatus = DeviceBindingStatus.REPLACED
            )
            QrRequestType.REVOKE_DEVICE -> LicenseDeviceBindingMutation(
                newActiveFingerprint = null,
                authorizationReference = "QR:${response.responseId}:seq=${response.sequenceNumber}",
                revokeOnly = true,
                replaceStatus = DeviceBindingStatus.REVOKED
            )
            QrRequestType.REGISTER_TENANT,
            QrRequestType.RENEW_LICENSE,
            QrRequestType.SYNC_LICENSE_STATUS -> null
        }

        // Prepare catalog entitlement before committing activation. A catalog-key failure
        // must fail closed and must never leave an activated tenant without its catalog key.
        val evaluated = LicensePolicyEvaluator.evaluate(state = newState, nowEpochMillis = now)
        val hasCatalogEntitlement = LicenseEntitlement.CENTRAL_CATALOG in evaluated.entitlements
        var verifiedCatalogKeyB64 = response.catalogKeyB64
        if (response.schemaVersion == "v2") {
            if (!hasCatalogEntitlement || response.catalogEnvelope == null || !response.catalogKeyB64.isNullOrBlank()) {
                return DomainResult.Failure(
                    code = ErrorCode.CATALOG_ASSET_CORRUPT,
                    safeMessage = "Envelope katalog v2 tidak sesuai dengan hak akses atau memuat kunci plaintext.",
                    retryable = false,
                )
            }
            verifiedCatalogKeyB64 = when (
                val unwrapped = onVerifiedCatalogKeyEnvelope?.invoke(response.catalogEnvelope, pendingRequest)
            ) {
                is DomainResult.Success -> unwrapped.data
                is DomainResult.Failure -> return unwrapped
                null -> return DomainResult.Failure(
                    code = ErrorCode.CATALOG_ASSET_CORRUPT,
                    safeMessage = "Pembuka envelope kunci katalog tidak tersedia.",
                    retryable = false,
                )
            }
        } else if (response.catalogEnvelope != null) {
            return DomainResult.Failure(
                code = ErrorCode.CATALOG_ASSET_CORRUPT,
                safeMessage = "Envelope katalog hanya boleh digunakan pada response v2.",
                retryable = false,
            )
        }

        if (hasCatalogEntitlement) {
            if (verifiedCatalogKeyB64.isNullOrBlank()) {
                return DomainResult.Failure(
                    code = ErrorCode.CATALOG_ASSET_CORRUPT,
                    safeMessage = "Hak katalog aktif tetapi kunci katalog tidak tersedia.",
                    retryable = false,
                )
            }
            val catalogResult = onVerifiedCatalogKeyMaterial?.invoke(
                response.tenantId,
                true,
                response.catalogVersion,
                response.catalogAssetSha256,
                verifiedCatalogKeyB64,
            ) ?: DomainResult.Failure(
                code = ErrorCode.CATALOG_ASSET_CORRUPT,
                safeMessage = "Persiapan kunci katalog pusat tidak tersedia.",
                retryable = false,
            )
            if (catalogResult is DomainResult.Failure) return catalogResult
        }

        val applyResult = licenseRepository.applyVerifiedQrLicenseAtomic(
            newState = newState,
            usedChallenge = usedChallenge,
            deviceBindingMutation = bindingMutation,
            actorUserId = actorUserId,
            auditAction = "QR_${pendingRequest.requestType.name}",
            auditSummary = "status=${newState.subscriptionStatus.name};plan=${newState.planCode.name};seq=${newState.lastSequence};keyId=${response.keyId}"
        )
        if (applyResult is DomainResult.Failure && hasCatalogEntitlement) {
            // Best-effort compensation: a failed license transaction must not leave an orphan key.
            onVerifiedCatalogKeyMaterial?.invoke(response.tenantId, false, null, null, null)
        } else if (applyResult is DomainResult.Success) {
            if (!hasCatalogEntitlement) {
                onVerifiedCatalogKeyMaterial?.invoke(response.tenantId, false, null, null, null)
            }
            // Keep the ECDH private key available until the DB commit has succeeded.
            try {
                onQrRequestCompleted?.invoke(pendingRequest)
            } catch (_: Exception) {
                // Cleanup is best-effort and must not turn a committed activation into a UI failure.
            }
        }
        return applyResult
    }
}
