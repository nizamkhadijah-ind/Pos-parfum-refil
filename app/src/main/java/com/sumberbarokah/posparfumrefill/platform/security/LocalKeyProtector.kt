package com.sumberbarokah.posparfumrefill.platform.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.ProviderException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hasil pembungkusan (wrapping) material kunci lokal.
 * Tidak mencetak ciphertext/iv pada toString.
 */
data class ProtectedKeyMaterial(
    val iv: ByteArray,
    val ciphertext: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ProtectedKeyMaterial) return false
        return iv.contentEquals(other.iv) && ciphertext.contentEquals(other.ciphertext)
    }

    override fun hashCode(): Int {
        var result = iv.contentHashCode()
        result = 31 * result + ciphertext.contentHashCode()
        return result
    }

    override fun toString(): String =
        "ProtectedKeyMaterial(iv=[REDACTED], ciphertext=[REDACTED])"
}

/**
 * Abstraksi perlindungan material kunci lokal berbasis Android Keystore.
 * Hanya melindungi kunci lokal POS (bukan database encryption T03, bukan Root/Admin Signing Key).
 */
interface LocalKeyProtector {
    fun protect(plaintextSecret: ByteArray): DomainResult<ProtectedKeyMaterial>
    fun unprotect(protectedMaterial: ProtectedKeyMaterial): DomainResult<ByteArray>
}

/**
 * Implementasi produksi Android Keystore (AES-256-GCM, non-exportable Keystore key).
 */
class AndroidKeystoreKeyProtector(
    private val keyAlias: String = DEFAULT_KEY_ALIAS,
    private val keyStoreProvider: () -> KeyStore = { KeyStore.getInstance(ANDROID_KEYSTORE) }
) : LocalKeyProtector {

    override fun protect(plaintextSecret: ByteArray): DomainResult<ProtectedKeyMaterial> {
        if (plaintextSecret.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Material kunci tidak boleh kosong.",
                retryable = false
            )
        }

        return try {
            val secretKey = getOrCreateSecretKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            val encrypted = cipher.doFinal(plaintextSecret)
            DomainResult.Success(
                ProtectedKeyMaterial(
                    iv = cipher.iv,
                    ciphertext = encrypted
                )
            )
        } catch (_: GeneralSecurityException) {
            keystoreFailure()
        } catch (_: ProviderException) {
            keystoreFailure()
        } catch (_: IOException) {
            keystoreFailure()
        } catch (_: IllegalStateException) {
            keystoreFailure()
        }
    }

    override fun unprotect(protectedMaterial: ProtectedKeyMaterial): DomainResult<ByteArray> {
        if (protectedMaterial.iv.isEmpty() || protectedMaterial.ciphertext.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Data kunci terproteksi tidak lengkap.",
                retryable = false
            )
        }

        return try {
            val keyStore = loadKeyStore()
            val secretKey = keyStore.getKey(keyAlias, null) as? SecretKey
                ?: return DomainResult.Failure(
                    code = ErrorCode.UNKNOWN_ERROR,
                    safeMessage = "Kunci pelindung lokal tidak tersedia.",
                    retryable = false
                )

            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                secretKey,
                GCMParameterSpec(GCM_TAG_LENGTH_BITS, protectedMaterial.iv)
            )
            DomainResult.Success(cipher.doFinal(protectedMaterial.ciphertext))
        } catch (_: GeneralSecurityException) {
            keystoreFailure()
        } catch (_: ProviderException) {
            keystoreFailure()
        } catch (_: IOException) {
            keystoreFailure()
        } catch (_: IllegalStateException) {
            keystoreFailure()
        }
    }

    private fun loadKeyStore(): KeyStore =
        keyStoreProvider().apply { load(null) }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = loadKeyStore()
        val existing = keyStore.getKey(keyAlias, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(KEY_SIZE_BITS)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun keystoreFailure(): DomainResult.Failure = DomainResult.Failure(
        code = ErrorCode.UNKNOWN_ERROR,
        safeMessage = "Gagal mengakses perlindungan kunci perangkat.",
        retryable = false
    )

    companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val DEFAULT_KEY_ALIAS = "pos_parfum_local_key_wrapper"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_LENGTH_BITS = 128
        private const val KEY_SIZE_BITS = 256
    }
}
