package com.sumberbarokah.posparfumrefill.platform.security.database

import android.content.Context
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.platform.security.AndroidKeystoreKeyProtector
import com.sumberbarokah.posparfumrefill.platform.security.LocalKeyProtector
import com.sumberbarokah.posparfumrefill.platform.security.ProtectedKeyMaterial
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.SecureRandom

/**
 * Penyimpanan envelope kunci database terenkripsi (IV + ciphertext dari Android Keystore).
 * Tidak pernah menyimpan kunci database mentah.
 */
interface DatabaseKeyStore {
    fun exists(): Boolean
    fun read(): DomainResult<ProtectedKeyMaterial>
    fun writeAtomically(material: ProtectedKeyMaterial): DomainResult<Unit>
}

/**
 * Penyimpanan envelope kunci di direktori noBackupFilesDir milik aplikasi
 * agar tidak ikut disalin oleh Android Auto Backup maupun disimpan di SharedPreferences/database.
 */
class NoBackupFileDatabaseKeyStore(
    private val keyFile: File
) : DatabaseKeyStore {

    constructor(context: Context) : this(
        File(File(context.noBackupFilesDir, SECURITY_DIR_NAME), KEY_FILE_NAME)
    )

    override fun exists(): Boolean = keyFile.exists() && keyFile.isFile

    override fun read(): DomainResult<ProtectedKeyMaterial> {
        return try {
            if (!exists()) {
                return DomainResult.Failure(
                    code = ErrorCode.UNKNOWN_ERROR,
                    safeMessage = "Berkas kunci database tidak ditemukan.",
                    retryable = false
                )
            }
            val bytes = keyFile.readBytes()
            decodeEnvelope(bytes)
        } catch (_: IOException) {
            DomainResult.Failure(
                code = ErrorCode.UNKNOWN_ERROR,
                safeMessage = "Gagal membaca berkas kunci database.",
                retryable = false
            )
        } catch (_: SecurityException) {
            DomainResult.Failure(
                code = ErrorCode.UNKNOWN_ERROR,
                safeMessage = "Akses ke berkas kunci database ditolak.",
                retryable = false
            )
        }
    }

    override fun writeAtomically(material: ProtectedKeyMaterial): DomainResult<Unit> {
        if (material.iv.isEmpty() || material.ciphertext.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Envelope kunci database tidak lengkap.",
                retryable = false
            )
        }
        val parent = keyFile.parentFile ?: return DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = "Direktori penyimpanan kunci tidak valid.",
            retryable = false
        )
        val tempFile = File(parent, "${keyFile.name}.tmp")
        return try {
            if (!parent.exists() && !parent.mkdirs()) {
                return DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Gagal menyiapkan direktori kunci database.",
                    retryable = false
                )
            }
            val payload = encodeEnvelope(material)
            FileOutputStream(tempFile).use { fos ->
                fos.write(payload)
                fos.flush()
                fos.fd.sync()
            }
            if (keyFile.exists() && !keyFile.delete()) {
                // Keep atomic safety: do not destroy existing file silently on unexpected lock
                tempFile.delete()
                return DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Berkas kunci database yang sudah ada tidak dapat diganti.",
                    retryable = false
                )
            }
            if (!tempFile.renameTo(keyFile)) {
                tempFile.delete()
                return DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Gagal menyelesaikan penyimpanan berkas kunci database.",
                    retryable = false
                )
            }
            DomainResult.Success(Unit)
        } catch (_: IOException) {
            tempFile.delete()
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal menyimpan berkas kunci database.",
                retryable = false
            )
        } catch (_: SecurityException) {
            tempFile.delete()
            DomainResult.Failure(
                code = ErrorCode.UNKNOWN_ERROR,
                safeMessage = "Akses penyimpanan berkas kunci database ditolak.",
                retryable = false
            )
        }
    }

    internal fun encodeEnvelope(material: ProtectedKeyMaterial): ByteArray {
        val baos = ByteArrayOutputStream()
        DataOutputStream(baos).use { out ->
            out.writeByte(ENVELOPE_VERSION)
            out.writeInt(material.iv.size)
            out.write(material.iv)
            out.writeInt(material.ciphertext.size)
            out.write(material.ciphertext)
        }
        return baos.toByteArray()
    }

    internal fun decodeEnvelope(bytes: ByteArray): DomainResult<ProtectedKeyMaterial> {
        if (bytes.size < HEADER_MIN_BYTES) {
            return invalidEnvelopeFailure()
        }
        return try {
            DataInputStream(ByteArrayInputStream(bytes)).use { input ->
                val version = input.readByte().toInt()
                if (version != ENVELOPE_VERSION) {
                    return invalidEnvelopeFailure()
                }
                val ivLength = input.readInt()
                if (ivLength <= 0 || ivLength > MAX_IV_BYTES) {
                    return invalidEnvelopeFailure()
                }
                val iv = ByteArray(ivLength)
                input.readFully(iv)

                val ciphertextLength = input.readInt()
                if (ciphertextLength <= 0 || ciphertextLength > MAX_CIPHERTEXT_BYTES) {
                    return invalidEnvelopeFailure()
                }
                val ciphertext = ByteArray(ciphertextLength)
                input.readFully(ciphertext)

                if (input.available() != 0) {
                    return invalidEnvelopeFailure()
                }
                DomainResult.Success(ProtectedKeyMaterial(iv = iv, ciphertext = ciphertext))
            }
        } catch (_: IOException) {
            invalidEnvelopeFailure()
        }
    }

    private fun invalidEnvelopeFailure(): DomainResult.Failure = DomainResult.Failure(
        code = ErrorCode.UNKNOWN_ERROR,
        safeMessage = "Format berkas kunci database tidak valid atau rusak.",
        retryable = false
    )

    companion object {
        const val SECURITY_DIR_NAME = "security"
        const val KEY_FILE_NAME = "pos_db_key.env"
        private const val ENVELOPE_VERSION = 1
        private const val HEADER_MIN_BYTES = 1 + 4 + 4
        private const val MAX_IV_BYTES = 64
        private const val MAX_CIPHERTEXT_BYTES = 1024
    }
}

/**
 * Pengelola kunci enkripsi SQLCipher 256-bit yang dibungkus Android Keystore (AES-256-GCM).
 * Aturan keamanan:
 * - Tidak pernah membuat kunci baru bila file database sudah ada.
 * - Tidak pernah menghapus atau mengganti database lama saat Keystore gagal.
 * - Tidak pernah menyimpan kunci mentah ke database, SharedPreferences, file konfigurasi, atau log.
 */
class DatabaseKeyManager(
    private val keyProtector: LocalKeyProtector = AndroidKeystoreKeyProtector(KEY_ALIAS),
    private val keyStore: DatabaseKeyStore,
    private val secureRandom: SecureRandom = SecureRandom()
) {
    private val lock = Any()

    fun resolveDatabaseKey(databaseExists: Boolean): DomainResult<ByteArray> = synchronized(lock) {
        if (keyStore.exists()) {
            val readResult = keyStore.read()
            if (readResult is DomainResult.Failure) return@synchronized readResult
            val envelope = (readResult as DomainResult.Success).data

            val unwrapResult = keyProtector.unprotect(envelope)
            if (unwrapResult is DomainResult.Failure) {
                return@synchronized DomainResult.Failure(
                    code = ErrorCode.UNKNOWN_ERROR,
                    safeMessage = "Kunci enkripsi database tidak dapat dibuka melalui Android Keystore. Data lama dipertahankan.",
                    retryable = false
                )
            }
            val key = (unwrapResult as DomainResult.Success).data
            if (key.size != DATABASE_KEY_LENGTH_BYTES) {
                key.fill(0)
                return@synchronized DomainResult.Failure(
                    code = ErrorCode.UNKNOWN_ERROR,
                    safeMessage = "Panjang kunci enkripsi database tidak valid. Data lama dipertahankan.",
                    retryable = false
                )
            }
            return@synchronized DomainResult.Success(key)
        }

        if (databaseExists) {
            return@synchronized DomainResult.Failure(
                code = ErrorCode.UNKNOWN_ERROR,
                safeMessage = "Kunci database tidak ditemukan untuk database yang sudah ada. Database lama tidak diganti.",
                retryable = false
            )
        }

        val generatedKey = ByteArray(DATABASE_KEY_LENGTH_BYTES)
        secureRandom.nextBytes(generatedKey)
        val protectResult = keyProtector.protect(generatedKey)
        if (protectResult is DomainResult.Failure) {
            generatedKey.fill(0)
            return@synchronized DomainResult.Failure(
                code = ErrorCode.UNKNOWN_ERROR,
                safeMessage = "Gagal melindungi kunci database baru menggunakan Android Keystore.",
                retryable = false
            )
        }
        val envelope = (protectResult as DomainResult.Success).data
        val writeResult = keyStore.writeAtomically(envelope)
        if (writeResult is DomainResult.Failure) {
            generatedKey.fill(0)
            return@synchronized writeResult
        }
        DomainResult.Success(generatedKey)
    }

    companion object {
        const val KEY_ALIAS = "pos_parfum_db_key_wrapper"
        const val DATABASE_KEY_LENGTH_BYTES = 32
        const val CIPHER_DESCRIPTION = "SQLCipher-4 (AES-256-CBC + HMAC-SHA512) with AndroidKeystore AES-256-GCM key wrapping"
    }
}
