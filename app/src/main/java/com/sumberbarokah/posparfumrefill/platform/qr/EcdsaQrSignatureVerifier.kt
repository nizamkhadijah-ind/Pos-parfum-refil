package com.sumberbarokah.posparfumrefill.platform.qr

import com.sumberbarokah.posparfumrefill.domain.license.QrSignatureVerifier
import com.sumberbarokah.posparfumrefill.domain.license.TrustedPublicKeyEntry
import java.security.GeneralSecurityException
import java.security.KeyFactory
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.X509EncodedKeySpec

/**
 * Implementasi verifikator tanda tangan QR berbasis ECDSA P-256 (SHA256withECDSA).
 * Hanya menerima public key berformat X.509 SPKI — aplikasi POS TIDAK pernah memuat
 * private signing key atau menghasilkan keypair penandatangan lisensi.
 */
class EcdsaQrSignatureVerifier : QrSignatureVerifier {

    override fun verify(
        payloadBytes: ByteArray,
        signatureBytes: ByteArray,
        keyEntry: TrustedPublicKeyEntry
    ): Boolean {
        if (keyEntry.revoked) return false
        if (!keyEntry.algorithm.equals(SUPPORTED_ALGORITHM, ignoreCase = true)) return false
        if (payloadBytes.isEmpty() || signatureBytes.isEmpty() || keyEntry.spkiPublicKeyBytes.isEmpty()) {
            return false
        }

        return try {
            val keyFactory = KeyFactory.getInstance(KEY_ALGORITHM_EC)
            val publicKey = keyFactory.generatePublic(X509EncodedKeySpec(keyEntry.spkiPublicKeyBytes))
            val ecKey = publicKey as? ECPublicKey ?: return false
            if (ecKey.params.order.bitLength() < MIN_CURVE_BITS) return false

            val verifier = Signature.getInstance(SUPPORTED_ALGORITHM)
            verifier.initVerify(ecKey)
            verifier.update(payloadBytes)
            verifier.verify(signatureBytes)
        } catch (_: GeneralSecurityException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    companion object {
        const val KEY_ALGORITHM_EC = "EC"
        const val SUPPORTED_ALGORITHM = "SHA256withECDSA"
        const val MIN_CURVE_BITS = 256
    }
}
