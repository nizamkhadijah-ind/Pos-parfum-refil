package com.sumberbarokah.posparfumrefill.platform.device

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyPair
import java.security.KeyPairGenerator
import com.sumberbarokah.posparfumrefill.domain.license.PosQrDeviceKeyProvider
import com.sumberbarokah.posparfumrefill.domain.license.PosQrDeviceSigningIdentity
import com.sumberbarokah.posparfumrefill.domain.license.PosQrRequestEcdhIdentity
import java.security.KeyStore
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import javax.crypto.KeyAgreement

/**
 * Hardware-backed Android Keystore identities for POS QR protocol v2.
 *
 * The stable signing private key never leaves Android Keystore. Request-scoped ECDH
 * private keys are also non-exportable and must be deleted after response processing
 * or request expiry. Public keys are exported as X.509 SubjectPublicKeyInfo.
 */
class PosQrDeviceKeyStore(
    private val keyStoreProvider: () -> KeyStore = {
        KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
    },
 ) : PosQrDeviceKeyProvider {

    override fun stableSigningIdentity(): PosQrDeviceSigningIdentity {
        val keyStore = keyStoreProvider()
        val alias = STABLE_SIGNING_ALIAS
        val pair = keyStore.getEntry(alias, null)?.let { entry ->
            (entry as? KeyStore.PrivateKeyEntry)?.let {
                KeyPair(it.certificate.publicKey, it.privateKey)
            }
        } ?: generatePair(alias, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
        val encoded = pair.public.encoded
        return PosQrDeviceSigningIdentity(
            publicKeySpkiB64Url = base64Url(encoded),
            fingerprintSha256 = sha256Hex(encoded),
        )
    }

    override fun signRequest(canonicalRequestBytes: ByteArray): ByteArray {
        require(canonicalRequestBytes.isNotEmpty()) { "Canonical request cannot be empty." }
        val keyStore = keyStoreProvider()
        val entry = keyStore.getEntry(STABLE_SIGNING_ALIAS, null) as? KeyStore.PrivateKeyEntry
            ?: error("Stable POS signing key is unavailable.")
        return Signature.getInstance(SIGNATURE_ALGORITHM).run {
            initSign(entry.privateKey)
            update(canonicalRequestBytes)
            sign()
        }
    }

    override fun createRequestEcdhKeyPair(requestId: String): PosQrRequestEcdhIdentity {
        require(requestId.matches(Regex("[A-Za-z0-9-]{1,64}"))) { "Invalid request id." }
        check(Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            "ECDH Android Keystore requires Android 12 or newer."
        }
        // Only one activation request is active in the MVP; discard stale request keys.
        deleteExpiredRequestKeys(emptySet())
        val alias = "$EPHEMERAL_ALIAS_PREFIX$requestId"
        val keyStore = keyStoreProvider()
        if (keyStore.containsAlias(alias)) keyStore.deleteEntry(alias)
        val pair = generatePair(alias, KeyProperties.PURPOSE_AGREE_KEY)
        return PosQrRequestEcdhIdentity(base64Url(pair.public.encoded))
    }

    fun agreeWithAdminEphemeralPublicKeyForRequest(
        requestId: String,
        adminEphemeralPublicKey: java.security.PublicKey,
    ): ByteArray {
        require(requestId.matches(Regex("[A-Za-z0-9-]{1,64}"))) { "Invalid request id." }
        return agreeWithAdminEphemeralPublicKey("$EPHEMERAL_ALIAS_PREFIX$requestId", adminEphemeralPublicKey)
    }

    fun agreeWithAdminEphemeralPublicKey(
        requestAlias: String,
        adminEphemeralPublicKey: java.security.PublicKey,
    ): ByteArray {
        require(requestAlias.startsWith(EPHEMERAL_ALIAS_PREFIX)) { "Invalid ECDH key alias." }
        val entry = keyStoreProvider().getEntry(requestAlias, null) as? KeyStore.PrivateKeyEntry
            ?: error("Request ECDH private key is unavailable.")
        return KeyAgreement.getInstance(ECDH_ALGORITHM).run {
            init(entry.privateKey)
            doPhase(adminEphemeralPublicKey, true)
            generateSecret()
        }
    }

    override fun deleteRequestEcdhKeyPair(requestId: String) {
        if (!requestId.matches(Regex("[A-Za-z0-9-]{1,64}"))) return
        keyStoreProvider().deleteEntry("$EPHEMERAL_ALIAS_PREFIX$requestId")
    }

    fun deleteExpiredRequestKeys(activeRequestIds: Set<String>) {
        val keyStore = keyStoreProvider()
        val aliases = keyStore.aliases()
        val toDelete = mutableListOf<String>()
        while (aliases.hasMoreElements()) {
            val alias = aliases.nextElement()
            if (alias.startsWith(EPHEMERAL_ALIAS_PREFIX)) {
                val requestId = alias.removePrefix(EPHEMERAL_ALIAS_PREFIX)
                if (requestId !in activeRequestIds) toDelete += alias
            }
        }
        toDelete.forEach(keyStore::deleteEntry)
    }

    private fun generatePair(alias: String, purposes: Int): KeyPair {
        val generator = KeyPairGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_EC,
            ANDROID_KEY_STORE,
        )
        val builder = KeyGenParameterSpec.Builder(alias, purposes)
            .setAlgorithmParameterSpec(ECGenParameterSpec(EC_CURVE))
            .setUserAuthenticationRequired(false)
        if (purposes and KeyProperties.PURPOSE_SIGN != 0) {
            builder.setDigests(KeyProperties.DIGEST_SHA256)
        }
        generator.initialize(builder.build())
        return generator.generateKeyPair()
    }

    private fun base64Url(bytes: ByteArray): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") {
            "%02x".format(it.toInt() and 0xff)
        }

    companion object {
        fun createIfSupported(): PosQrDeviceKeyStore? {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                Build.FINGERPRINT.contains("robolectric", ignoreCase = true)
            ) return null
            return runCatching {
                KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
            }.getOrNull()?.let { PosQrDeviceKeyStore() }
        }

        private const val ANDROID_KEY_STORE = "AndroidKeyStore"
        private const val EC_CURVE = "secp256r1"
        private const val SIGNATURE_ALGORITHM = "SHA256withECDSA"
        private const val ECDH_ALGORITHM = "ECDH"
        private const val STABLE_SIGNING_ALIAS = "pos_qr_device_signing_p256_v2"
        private const val EPHEMERAL_ALIAS_PREFIX = "pos_qr_ecdh_v2_"
    }
}
