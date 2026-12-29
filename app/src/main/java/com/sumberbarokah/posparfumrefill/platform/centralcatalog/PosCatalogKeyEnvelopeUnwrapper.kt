package com.sumberbarokah.posparfumrefill.platform.centralcatalog

import com.sumberbarokah.posparfumrefill.domain.license.PendingQrRequest
import com.sumberbarokah.posparfumrefill.domain.license.QrCatalogKeyEnvelope
import com.sumberbarokah.posparfumrefill.platform.device.PosQrDeviceKeyStore
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.security.AlgorithmParameters
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode

/**
 * Unwraps an Admin-issued AES-256 catalog key using the request-scoped non-exportable
 * ECDH private key held by Android Keystore. Plaintext exists only transiently in memory.
 */
class PosCatalogKeyEnvelopeUnwrapper(
    private val deviceKeyStore: PosQrDeviceKeyStore,
) {
    fun unwrap(
        envelope: QrCatalogKeyEnvelope,
        pending: PendingQrRequest,
    ): DomainResult<String> {
        var sharedSecret: ByteArray? = null
        var wrappingKey: ByteArray? = null
        var plaintext: ByteArray? = null
        try {
            if (envelope.envelopeVersion != ENVELOPE_VERSION ||
                pending.deviceSigningKeyFingerprintSha256.isNullOrBlank() ||
                pending.catalogVersion.isNullOrBlank() ||
                pending.catalogAssetSha256.isNullOrBlank()
            ) return failure("Metadata envelope atau request v2 tidak lengkap.")
            if (envelope.catalogVersion != pending.catalogVersion ||
                !envelope.catalogAssetSha256.equals(pending.catalogAssetSha256, ignoreCase = true)
            ) return failure("Envelope katalog tidak cocok dengan aset katalog pada perangkat.")
            if (!envelope.keyFingerprintSha256.matches(Regex("[0-9a-f]{64}"))) {
                return failure("Fingerprint kunci katalog pada envelope tidak valid.")
            }

            val adminSpki = decodeBase64Url(envelope.adminEphemeralPublicKeySpkiB64Url, MAX_SPKI_BYTES)
            val adminPublicKey = KeyFactory.getInstance("EC")
                .generatePublic(X509EncodedKeySpec(adminSpki)) as? ECPublicKey
                ?: return failure("Kunci publik ECDH administrator tidak valid.")
            val expectedParams = AlgorithmParameters.getInstance("EC").run {
                init(ECGenParameterSpec("secp256r1"))
                getParameterSpec(ECParameterSpec::class.java)
            }
            if (adminPublicKey.params.curve != expectedParams.curve ||
                adminPublicKey.params.generator != expectedParams.generator ||
                adminPublicKey.params.order != expectedParams.order ||
                adminPublicKey.params.cofactor != expectedParams.cofactor
            ) return failure("Kurva kunci ECDH administrator bukan secp256r1 P-256.")

            val salt = decodeBase64Url(envelope.saltB64Url, SALT_BYTES)
            val iv = decodeBase64Url(envelope.ivB64Url, IV_BYTES)
            val ciphertext = decodeBase64Url(envelope.ciphertextWithTagB64Url, CIPHERTEXT_WITH_TAG_BYTES)
            if (salt.size != SALT_BYTES || iv.size != IV_BYTES || ciphertext.size != CIPHERTEXT_WITH_TAG_BYTES) {
                return failure("Panjang parameter envelope katalog tidak sesuai.")
            }

            val contextBytes = encodeCanonicalContext(
                listOf(
                    "envelope_version" to envelope.envelopeVersion,
                    "product_id" to pending.productId,
                    "tenant_id" to pending.tenantId.value,
                    "device_id" to pending.deviceId.value,
                    "request_id" to pending.requestId,
                    "challenge_id" to pending.challengeId,
                    "device_signing_key_fingerprint_sha256" to pending.deviceSigningKeyFingerprintSha256,
                    "catalog_version" to envelope.catalogVersion,
                    "catalog_asset_sha256" to envelope.catalogAssetSha256,
                ),
            )
            val info = HKDF_INFO_PREFIX.toByteArray(StandardCharsets.UTF_8) + contextBytes
            sharedSecret = deviceKeyStore.agreeWithAdminEphemeralPublicKeyForRequest(
                requestId = pending.requestId,
                adminEphemeralPublicKey = adminPublicKey,
            )
            wrappingKey = hkdfSha256(sharedSecret, salt, info, CATALOG_KEY_BYTES)
            val cipher = Cipher.getInstance(AES_GCM)
            cipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(wrappingKey, AES),
                GCMParameterSpec(TAG_BITS, iv),
            )
            cipher.updateAAD(contextBytes)
            plaintext = cipher.doFinal(ciphertext)
            if (plaintext.size != CATALOG_KEY_BYTES) return failure("Ukuran kunci katalog hasil dekripsi tidak valid.")
            val actualFingerprint = sha256Hex(plaintext)
            if (!MessageDigest.isEqual(
                    actualFingerprint.toByteArray(StandardCharsets.US_ASCII),
                    envelope.keyFingerprintSha256.toByteArray(StandardCharsets.US_ASCII),
                )
            ) return failure("Fingerprint kunci katalog hasil dekripsi tidak cocok.")

            val encodedKey = Base64.getEncoder().encodeToString(plaintext)
            deviceKeyStore.deleteRequestEcdhKeyPair(pending.requestId)
            return DomainResult.Success(encodedKey)
        } catch (_: Exception) {
            return failure("Envelope kunci katalog gagal diverifikasi atau dibuka.")
        } finally {
            sharedSecret?.fill(0)
            wrappingKey?.fill(0)
            plaintext?.fill(0)
        }
    }

    private fun decodeBase64Url(value: String, maxBytes: Int): ByteArray {
        require(value.isNotBlank() && value.length <= maxBytes * 2)
        val decoded = Base64.getUrlDecoder().decode(value)
        require(decoded.size <= maxBytes)
        require(Base64.getUrlEncoder().withoutPadding().encodeToString(decoded) == value)
        return decoded
    }

    private fun encodeCanonicalContext(fields: List<Pair<String, String>>): ByteArray {
        val output = ByteArrayOutputStream()
        fields.forEach { (key, value) ->
            val keyBytes = key.toByteArray(StandardCharsets.UTF_8)
            val valueBytes = value.toByteArray(StandardCharsets.UTF_8)
            output.write("${keyBytes.size}:".toByteArray(StandardCharsets.UTF_8))
            output.write(keyBytes)
            output.write("=${valueBytes.size}:".toByteArray(StandardCharsets.UTF_8))
            output.write(valueBytes)
            output.write('\n'.code)
        }
        return output.toByteArray()
    }

    private fun hkdfSha256(ikm: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray {
        val extract = Mac.getInstance(HMAC_SHA256)
        extract.init(SecretKeySpec(salt, HMAC_SHA256))
        val prk = extract.doFinal(ikm)
        var previous = ByteArray(0)
        val output = ByteArrayOutputStream(length)
        try {
            val expand = Mac.getInstance(HMAC_SHA256)
            expand.init(SecretKeySpec(prk, HMAC_SHA256))
            var counter = 1
            while (output.size() < length) {
                expand.reset()
                if (previous.isNotEmpty()) expand.update(previous)
                expand.update(info)
                expand.update(counter.toByte())
                val next = expand.doFinal()
                previous.fill(0)
                previous = next
                output.write(next, 0, minOf(next.size, length - output.size()))
                counter++
            }
            return output.toByteArray()
        } finally {
            prk.fill(0)
            previous.fill(0)
        }
    }

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") {
            "%02x".format(it.toInt() and 0xff)
        }

    private fun failure(message: String) = DomainResult.Failure(
        code = ErrorCode.CATALOG_ASSET_CORRUPT,
        safeMessage = message,
        retryable = false,
    )

    companion object {
        private const val ENVELOPE_VERSION = "v2"
        private const val HKDF_INFO_PREFIX = "POS-CATALOG-KEY-WRAP-V2\n"
        private const val HMAC_SHA256 = "HmacSHA256"
        private const val AES = "AES"
        private const val AES_GCM = "AES/GCM/NoPadding"
        private const val CATALOG_KEY_BYTES = 32
        private const val SALT_BYTES = 32
        private const val IV_BYTES = 12
        private const val TAG_BITS = 128
        private const val CIPHERTEXT_WITH_TAG_BYTES = 48
        private const val MAX_SPKI_BYTES = 256
    }
}
