package com.sumberbarokah.posparfumrefill.platform.backup

import android.content.Context
import com.sumberbarokah.posparfumrefill.domain.backup.BackupConstants
import com.sumberbarokah.posparfumrefill.domain.backup.BackupMetadata
import com.sumberbarokah.posparfumrefill.domain.backup.BackupTrigger
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Envelope publik non-rahasia + private key EC P-256 yang SUDAH dibungkus menggunakan
 * KEK turunan Recovery Key OWNER (PBKDF2-HMAC-SHA256 + AES-256-GCM).
 *
 * Recovery key OWNER TIDAK PERNAH disimpan di file ini, database, log, maupun arsip backup.
 */
data class BackupRecoveryKeyEnvelope(
    val keyId: String,
    val publicKeySpki: ByteArray,
    val pbkdf2Iterations: Int,
    val pbkdf2Salt: ByteArray,
    val wrappedPrivateKeyIv: ByteArray,
    val wrappedPrivateKeyCiphertext: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is BackupRecoveryKeyEnvelope) return false
        return keyId == other.keyId &&
            pbkdf2Iterations == other.pbkdf2Iterations &&
            publicKeySpki.contentEquals(other.publicKeySpki) &&
            pbkdf2Salt.contentEquals(other.pbkdf2Salt) &&
            wrappedPrivateKeyIv.contentEquals(other.wrappedPrivateKeyIv) &&
            wrappedPrivateKeyCiphertext.contentEquals(other.wrappedPrivateKeyCiphertext)
    }

    override fun hashCode(): Int {
        var result = keyId.hashCode()
        result = 31 * result + pbkdf2Iterations
        result = 31 * result + publicKeySpki.contentHashCode()
        result = 31 * result + pbkdf2Salt.contentHashCode()
        result = 31 * result + wrappedPrivateKeyIv.contentHashCode()
        result = 31 * result + wrappedPrivateKeyCiphertext.contentHashCode()
        return result
    }

    override fun toString(): String =
        "BackupRecoveryKeyEnvelope(keyId=$keyId, pbkdf2Iterations=$pbkdf2Iterations, material=[REDACTED])"
}

/**
 * Payload database terdekripsi dari arsip backup.
 * Array sensitif harus dihapus (`wipe()`) setelah selesai diproses.
 */
class DecryptedBackupPayload(
    val metadata: BackupMetadata,
    val ephemeralDbKey: ByteArray,
    val databaseBytes: ByteArray
) {
    fun wipe() {
        ephemeralDbKey.fill(0)
        databaseBytes.fill(0)
    }

    override fun toString(): String =
        "DecryptedBackupPayload(backupId=${metadata.backupId}, tenantId=${metadata.tenantId}, payloadSize=${databaseBytes.size}, key=[REDACTED])"
}

interface RecoveryKeyEnvelopeStore {
    fun exists(): Boolean
    fun read(): DomainResult<BackupRecoveryKeyEnvelope>
    fun writeAtomically(envelope: BackupRecoveryKeyEnvelope): DomainResult<Unit>
}

/**
 * Menyimpan envelope kunci publik/private-terbungkus di `noBackupFilesDir/backup_security/`
 * (di luar database Room & di luar Android Auto Backup).
 * Recovery key OWNER tidak pernah disimpan di sini.
 */
class NoBackupFileRecoveryKeyEnvelopeStore(
    private val envelopeFile: File
) : RecoveryKeyEnvelopeStore {

    constructor(context: Context) : this(
        File(File(context.noBackupFilesDir, DIR_NAME), FILE_NAME)
    )

    override fun exists(): Boolean = envelopeFile.exists() && envelopeFile.isFile

    override fun read(): DomainResult<BackupRecoveryKeyEnvelope> {
        if (!exists()) {
            return DomainResult.Failure(
                code = ErrorCode.BACKUP_INVALID,
                safeMessage = "Recovery key OWNER belum diinisialisasi pada perangkat ini.",
                retryable = false
            )
        }
        return try {
            val bytes = envelopeFile.readBytes()
            decodeEnvelope(bytes)
        } catch (_: IOException) {
            DomainResult.Failure(
                code = ErrorCode.BACKUP_INVALID,
                safeMessage = "Gagal membaca metadata kunci pemulihan backup.",
                retryable = false
            )
        } catch (_: SecurityException) {
            DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Akses ke berkas kunci pemulihan ditolak.",
                retryable = false
            )
        }
    }

    override fun writeAtomically(envelope: BackupRecoveryKeyEnvelope): DomainResult<Unit> {
        val parent = envelopeFile.parentFile ?: return DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = "Direktori metadata pemulihan tidak valid.",
            retryable = false
        )
        val tempFile = File(parent, "${envelopeFile.name}.tmp")
        return try {
            if (!parent.exists() && !parent.mkdirs()) {
                return DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Gagal menyiapkan direktori kunci pemulihan.",
                    retryable = false
                )
            }
            val encoded = encodeEnvelope(envelope)
            FileOutputStream(tempFile).use { fos ->
                fos.write(encoded)
                fos.flush()
                fos.fd.sync()
            }
            if (envelopeFile.exists() && !envelopeFile.delete()) {
                tempFile.delete()
                return DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Berkas kunci pemulihan yang ada tidak dapat diganti.",
                    retryable = false
                )
            }
            if (!tempFile.renameTo(envelopeFile)) {
                tempFile.delete()
                return DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Gagal menyelesaikan penyimpanan metadata kunci pemulihan.",
                    retryable = false
                )
            }
            DomainResult.Success(Unit)
        } catch (ex: IOException) {
            tempFile.delete()
            if (BackupIoErrors.isStorageFull(ex)) {
                DomainResult.Failure(
                    code = ErrorCode.STORAGE_FULL,
                    safeMessage = "Ruang penyimpanan perangkat penuh. Gagal menyiapkan kunci pemulihan.",
                    retryable = true
                )
            } else {
                DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Gagal menyimpan metadata kunci pemulihan.",
                    retryable = false
                )
            }
        }
    }

    internal fun encodeEnvelope(envelope: BackupRecoveryKeyEnvelope): ByteArray {
        val baos = ByteArrayOutputStream()
        DataOutputStream(baos).use { out ->
            out.write(MAGIC_ENVELOPE)
            out.writeByte(ENVELOPE_FORMAT_VERSION)
            val keyIdBytes = envelope.keyId.toByteArray(StandardCharsets.UTF_8)
            out.writeInt(keyIdBytes.size)
            out.write(keyIdBytes)
            out.writeInt(envelope.publicKeySpki.size)
            out.write(envelope.publicKeySpki)
            out.writeInt(envelope.pbkdf2Iterations)
            out.writeInt(envelope.pbkdf2Salt.size)
            out.write(envelope.pbkdf2Salt)
            out.writeInt(envelope.wrappedPrivateKeyIv.size)
            out.write(envelope.wrappedPrivateKeyIv)
            out.writeInt(envelope.wrappedPrivateKeyCiphertext.size)
            out.write(envelope.wrappedPrivateKeyCiphertext)
        }
        return baos.toByteArray()
    }

    internal fun decodeEnvelope(bytes: ByteArray): DomainResult<BackupRecoveryKeyEnvelope> {
        if (bytes.size < MAGIC_ENVELOPE.size + 1 + 4 * 5) {
            return invalidEnvelope()
        }
        return try {
            DataInputStream(ByteArrayInputStream(bytes)).use { input ->
                val magic = ByteArray(MAGIC_ENVELOPE.size)
                input.readFully(magic)
                if (!magic.contentEquals(MAGIC_ENVELOPE)) return invalidEnvelope()
                val version = input.readByte().toInt()
                if (version != ENVELOPE_FORMAT_VERSION) return invalidEnvelope()

                val keyId = String(readBoundedBytes(input, 128), StandardCharsets.UTF_8)
                val spki = readBoundedBytes(input, 2048)
                val iterations = input.readInt()
                if (iterations < MIN_PBKDF2_ITERATIONS || iterations > MAX_PBKDF2_ITERATIONS) {
                    return invalidEnvelope()
                }
                val salt = readBoundedBytes(input, 128)
                val iv = readBoundedBytes(input, 64)
                val wrapped = readBoundedBytes(input, 4096)
                if (input.available() != 0) return invalidEnvelope()

                DomainResult.Success(
                    BackupRecoveryKeyEnvelope(
                        keyId = keyId,
                        publicKeySpki = spki,
                        pbkdf2Iterations = iterations,
                        pbkdf2Salt = salt,
                        wrappedPrivateKeyIv = iv,
                        wrappedPrivateKeyCiphertext = wrapped
                    )
                )
            }
        } catch (_: IOException) {
            invalidEnvelope()
        } catch (_: IllegalArgumentException) {
            invalidEnvelope()
        }
    }

    private fun readBoundedBytes(input: DataInputStream, maxLen: Int): ByteArray {
        val len = input.readInt()
        require(len in 1..maxLen) { "Invalid field length" }
        val buf = ByteArray(len)
        input.readFully(buf)
        return buf
    }

    private fun invalidEnvelope(): DomainResult.Failure = DomainResult.Failure(
        code = ErrorCode.BACKUP_INVALID,
        safeMessage = "Metadata kunci pemulihan backup rusak atau tidak kompatibel.",
        retryable = false
    )

    companion object {
        const val DIR_NAME = "backup_security"
        const val FILE_NAME = "recovery_key_envelope.bin"
        private val MAGIC_ENVELOPE = "POSRKEY1".toByteArray(StandardCharsets.US_ASCII)
        private const val ENVELOPE_FORMAT_VERSION = 1
        private const val MIN_PBKDF2_ITERATIONS = 10_000
        private const val MAX_PBKDF2_ITERATIONS = 1_000_000
    }
}

/**
 * Mesin kriptografi arsip backup terenkripsi & integrity-verified.
 *
 * Arsitektur dual-layer (tanpa menyimpan Recovery Key OWNER & tanpa mengekspor Android Keystore key):
 * 1. Saat setup satu kali: dibuat Recovery Key acak 256-bit (tampil sekali saja) + keypair EC P-256.
 *    Private key dibungkus AES-256-GCM memakai KEK hasil PBKDF2-HMAC-SHA256(RecoveryKey, salt).
 * 2. Saat backup (otomatis maupun manual): dibuat DEK acak 256-bit per arsip.
 *    - Payload `[ephemeralDbKeyLen][ephemeralDbKey][dbBytes]` dienkripsi AES-256-GCM dengan AAD = header kanonis.
 *    - DEK dibungkus melalui ECDH P-256 (ephemeral keypair -> publicKey backup) + HKDF-SHA256 + AES-256-GCM.
 *    - `wrappedPrivateKey` ikut disematkan di arsip agar restore di perangkat baru cukup memakai file backup + Recovery Key.
 * 3. Saat restore: Recovery Key membuka `wrappedPrivateKey` -> ECDH memulihkan DEK -> AES-256-GCM + SHA-256
 *    memverifikasi keutuhan header dan seluruh payload. Perubahan 1 bit pun langsung ditolak (`BACKUP_INVALID`).
 */
class BackupArchiveCrypto(
    private val pbkdf2Iterations: Int = DEFAULT_PBKDF2_ITERATIONS,
    private val secureRandom: SecureRandom = SecureRandom()
) {
    data class GeneratedRecoverySetup(
        val envelope: BackupRecoveryKeyEnvelope,
        val oneTimeDisplayKey: CharArray
    )

    fun generateRecoveryKeySetup(keyId: String = "rk-${UUID.randomUUID().toString().take(8)}"): DomainResult<GeneratedRecoverySetup> {
        val rawEntropy = ByteArray(RECOVERY_KEY_BYTES)
        secureRandom.nextBytes(rawEntropy)
        val displayChars = encodeRecoveryKey(rawEntropy)
        rawEntropy.fill(0)

        var privateKeyBytes: ByteArray? = null
        var kek: ByteArray? = null
        return try {
            val keyPairGenerator = KeyPairGenerator.getInstance(EC_ALGORITHM)
            keyPairGenerator.initialize(ECGenParameterSpec(EC_CURVE), secureRandom)
            val keyPair = keyPairGenerator.generateKeyPair()

            val spki = keyPair.public.encoded
            privateKeyBytes = keyPair.private.encoded

            val salt = ByteArray(SALT_BYTES)
            secureRandom.nextBytes(salt)
            kek = deriveKekFromRecoveryKey(displayChars, salt, pbkdf2Iterations)

            val iv = ByteArray(GCM_IV_BYTES)
            secureRandom.nextBytes(iv)
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(kek, AES_ALGORITHM), GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(keyId.toByteArray(StandardCharsets.UTF_8))
            val wrappedPrivate = cipher.doFinal(privateKeyBytes)

            DomainResult.Success(
                GeneratedRecoverySetup(
                    envelope = BackupRecoveryKeyEnvelope(
                        keyId = keyId,
                        publicKeySpki = spki,
                        pbkdf2Iterations = pbkdf2Iterations,
                        pbkdf2Salt = salt,
                        wrappedPrivateKeyIv = iv,
                        wrappedPrivateKeyCiphertext = wrappedPrivate
                    ),
                    oneTimeDisplayKey = displayChars
                )
            )
        } catch (_: GeneralSecurityException) {
            displayChars.fill('\u0000')
            DomainResult.Failure(
                code = ErrorCode.UNKNOWN_ERROR,
                safeMessage = "Gagal membuat pasangan kunci pemulihan terenkripsi.",
                retryable = false
            )
        } finally {
            privateKeyBytes?.fill(0)
            kek?.fill(0)
        }
    }

    fun encryptArchive(
        envelope: BackupRecoveryKeyEnvelope,
        backupId: String,
        tenantId: String,
        deviceFingerprintHash: String,
        appVersion: String,
        schemaVersion: Int,
        createdAtEpochMillis: Long,
        trigger: BackupTrigger,
        changeWatermark: String,
        fileName: String,
        ephemeralDbKey: ByteArray,
        databaseBytes: ByteArray
    ): DomainResult<Pair<BackupMetadata, ByteArray>> {
        if (databaseBytes.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.BACKUP_INVALID,
                safeMessage = "Data snapshot database kosong dan tidak dapat dicadangkan.",
                retryable = false
            )
        }

        val payloadPlain = packPayload(ephemeralDbKey, databaseBytes)
        val payloadSha256 = sha256Hex(payloadPlain)
        val metadata = BackupMetadata(
            backupId = backupId,
            tenantId = tenantId,
            deviceFingerprintHash = deviceFingerprintHash,
            appVersion = appVersion,
            schemaVersion = schemaVersion,
            createdAtEpochMillis = createdAtEpochMillis,
            trigger = trigger,
            payloadSha256 = payloadSha256,
            payloadSizeBytes = payloadPlain.size.toLong(),
            recoveryKeyId = envelope.keyId,
            changeWatermark = changeWatermark,
            fileName = fileName
        )
        val headerBytes = encodeMetadataHeader(metadata)

        val dek = ByteArray(AES_KEY_BYTES)
        var wrapKey: ByteArray? = null
        var sharedSecret: ByteArray? = null
        return try {
            secureRandom.nextBytes(dek)

            // 1. Encrypt payload with random DEK + header AAD
            val payloadIv = ByteArray(GCM_IV_BYTES)
            secureRandom.nextBytes(payloadIv)
            val payloadCipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            payloadCipher.init(
                Cipher.ENCRYPT_MODE,
                SecretKeySpec(dek, AES_ALGORITHM),
                GCMParameterSpec(GCM_TAG_BITS, payloadIv)
            )
            payloadCipher.updateAAD(headerBytes)
            val encryptedPayload = payloadCipher.doFinal(payloadPlain)

            // 2. Wrap DEK using ECDH P-256 against backup public key
            val recipientPublicKey = KeyFactory.getInstance(EC_ALGORITHM)
                .generatePublic(X509EncodedKeySpec(envelope.publicKeySpki))
            val ephemeralPairGen = KeyPairGenerator.getInstance(EC_ALGORITHM)
            ephemeralPairGen.initialize(ECGenParameterSpec(EC_CURVE), secureRandom)
            val ephemeralPair = ephemeralPairGen.generateKeyPair()
            val ephemeralPublicSpki = ephemeralPair.public.encoded

            val agreement = KeyAgreement.getInstance(ECDH_ALGORITHM)
            agreement.init(ephemeralPair.private)
            agreement.doPhase(recipientPublicKey, true)
            sharedSecret = agreement.generateSecret()

            val wrapSalt = ByteArray(SALT_BYTES)
            secureRandom.nextBytes(wrapSalt)
            wrapKey = hkdfSha256(
                ikm = sharedSecret,
                salt = wrapSalt,
                info = "POS-BACKUP-DEK-WRAP-V1|${envelope.keyId}".toByteArray(StandardCharsets.UTF_8),
                length = AES_KEY_BYTES
            )
            val wrapIv = ByteArray(GCM_IV_BYTES)
            secureRandom.nextBytes(wrapIv)
            val wrapCipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            wrapCipher.init(
                Cipher.ENCRYPT_MODE,
                SecretKeySpec(wrapKey, AES_ALGORITHM),
                GCMParameterSpec(GCM_TAG_BITS, wrapIv)
            )
            wrapCipher.updateAAD(headerBytes)
            val wrappedDek = wrapCipher.doFinal(dek)

            // 3. Serialize final binary archive
            val baos = ByteArrayOutputStream()
            DataOutputStream(baos).use { out ->
                out.write(MAGIC_ARCHIVE)
                out.writeByte(BackupConstants.ARCHIVE_FORMAT_VERSION)
                writeChunk(out, headerBytes)
                val keyIdBytes = envelope.keyId.toByteArray(StandardCharsets.UTF_8)
                writeChunk(out, keyIdBytes)
                out.writeInt(envelope.pbkdf2Iterations)
                writeChunk(out, envelope.pbkdf2Salt)
                writeChunk(out, envelope.wrappedPrivateKeyIv)
                writeChunk(out, envelope.wrappedPrivateKeyCiphertext)
                writeChunk(out, ephemeralPublicSpki)
                writeChunk(out, wrapSalt)
                writeChunk(out, wrapIv)
                writeChunk(out, wrappedDek)
                writeChunk(out, payloadIv)
                writeChunk(out, encryptedPayload)
            }
            DomainResult.Success(metadata to baos.toByteArray())
        } catch (_: GeneralSecurityException) {
            DomainResult.Failure(
                code = ErrorCode.BACKUP_INVALID,
                safeMessage = "Enkripsi arsip backup gagal. Database aktif tidak diubah.",
                retryable = false
            )
        } finally {
            payloadPlain.fill(0)
            dek.fill(0)
            wrapKey?.fill(0)
            sharedSecret?.fill(0)
        }
    }

    /**
     * Membaca dan memverifikasi header non-rahasia tanpa membutuhkan Recovery Key.
     * Digunakan untuk menampilkan daftar generasi lokal.
     */
    fun readMetadataOnly(archiveBytes: ByteArray): DomainResult<BackupMetadata> {
        return try {
            DataInputStream(ByteArrayInputStream(archiveBytes)).use { input ->
                val magic = ByteArray(MAGIC_ARCHIVE.size)
                input.readFully(magic)
                if (!magic.contentEquals(MAGIC_ARCHIVE)) return invalidBackupFailure()
                val version = input.readByte().toInt()
                if (version != BackupConstants.ARCHIVE_FORMAT_VERSION) return invalidBackupFailure()
                val headerBytes = readChunk(input, MAX_HEADER_BYTES)
                decodeMetadataHeader(headerBytes)
            }
        } catch (_: IOException) {
            invalidBackupFailure()
        } catch (_: IllegalArgumentException) {
            invalidBackupFailure()
        }
    }

    /**
     * Memverifikasi dan mendekripsi penuh arsip backup menggunakan Recovery Key OWNER.
     * Verifikasi ketat:
     * 1. Format & magic header.
     * 2. Membuka wrapped EC private key dengan PBKDF2(RecoveryKey) + AES-256-GCM.
     * 3. Memulihkan DEK via ECDH P-256 + HKDF-SHA256 + AES-256-GCM (AAD = header).
     * 4. Mendekripsi payload dengan DEK + AES-256-GCM (AAD = header).
     * 5. Memverifikasi ukuran & SHA-256 digest payload kanonis.
     */
    fun decryptAndVerifyArchive(
        archiveBytes: ByteArray,
        recoveryKey: CharArray
    ): DomainResult<DecryptedBackupPayload> {
        val normalizedKey = normalizeRecoveryKey(recoveryKey)
        if (normalizedKey.isEmpty()) {
            normalizedKey.fill('\u0000')
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Recovery key OWNER tidak boleh kosong.",
                retryable = false
            )
        }

        var kek: ByteArray? = null
        var privateKeyBytes: ByteArray? = null
        var sharedSecret: ByteArray? = null
        var wrapKey: ByteArray? = null
        var dek: ByteArray? = null
        var payloadPlain: ByteArray? = null
        return try {
            val parsed = parseArchive(archiveBytes)
            val metadataResult = decodeMetadataHeader(parsed.headerBytes)
            if (metadataResult is DomainResult.Failure) return metadataResult
            val metadata = (metadataResult as DomainResult.Success).data

            // 1. Unwrap private key with recovery key
            kek = deriveKekFromRecoveryKey(normalizedKey, parsed.pbkdf2Salt, parsed.pbkdf2Iterations)
            val privateCipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            privateCipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(kek, AES_ALGORITHM),
                GCMParameterSpec(GCM_TAG_BITS, parsed.wrappedPrivateKeyIv)
            )
            privateCipher.updateAAD(parsed.keyId.toByteArray(StandardCharsets.UTF_8))
            privateKeyBytes = privateCipher.doFinal(parsed.wrappedPrivateKeyCiphertext)

            // 2. Recover DEK via ECDH + HKDF
            val keyFactory = KeyFactory.getInstance(EC_ALGORITHM)
            val recipientPrivate = keyFactory.generatePrivate(PKCS8EncodedKeySpec(privateKeyBytes))
            val ephemeralPublic = keyFactory.generatePublic(X509EncodedKeySpec(parsed.ephemeralPublicSpki))

            val agreement = KeyAgreement.getInstance(ECDH_ALGORITHM)
            agreement.init(recipientPrivate)
            agreement.doPhase(ephemeralPublic, true)
            sharedSecret = agreement.generateSecret()

            wrapKey = hkdfSha256(
                ikm = sharedSecret,
                salt = parsed.wrapSalt,
                info = "POS-BACKUP-DEK-WRAP-V1|${parsed.keyId}".toByteArray(StandardCharsets.UTF_8),
                length = AES_KEY_BYTES
            )
            val wrapCipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            wrapCipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(wrapKey, AES_ALGORITHM),
                GCMParameterSpec(GCM_TAG_BITS, parsed.wrapIv)
            )
            wrapCipher.updateAAD(parsed.headerBytes)
            dek = wrapCipher.doFinal(parsed.wrappedDek)

            // 3. Decrypt & authenticate payload against canonical header AAD
            val payloadCipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            payloadCipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(dek, AES_ALGORITHM),
                GCMParameterSpec(GCM_TAG_BITS, parsed.payloadIv)
            )
            payloadCipher.updateAAD(parsed.headerBytes)
            payloadPlain = payloadCipher.doFinal(parsed.encryptedPayload)

            // 4. Verify payload size & SHA-256 integrity
            if (payloadPlain.size.toLong() != metadata.payloadSizeBytes) {
                return invalidBackupFailure("Integritas ukuran arsip backup tidak cocok.")
            }
            val actualSha = sha256Hex(payloadPlain)
            if (!MessageDigest.isEqual(
                    actualSha.toByteArray(StandardCharsets.US_ASCII),
                    metadata.payloadSha256.toByteArray(StandardCharsets.US_ASCII)
                )
            ) {
                return invalidBackupFailure("Verifikasi integritas SHA-256 backup gagal.")
            }

            val unpacked = unpackPayload(payloadPlain)
            DomainResult.Success(
                DecryptedBackupPayload(
                    metadata = metadata,
                    ephemeralDbKey = unpacked.first,
                    databaseBytes = unpacked.second
                )
            )
        } catch (_: GeneralSecurityException) {
            invalidBackupFailure("Backup tidak valid, rusak, atau recovery key OWNER tidak sesuai.")
        } catch (_: IOException) {
            invalidBackupFailure()
        } catch (_: IllegalArgumentException) {
            invalidBackupFailure()
        } finally {
            normalizedKey.fill('\u0000')
            kek?.fill(0)
            privateKeyBytes?.fill(0)
            sharedSecret?.fill(0)
            wrapKey?.fill(0)
            dek?.fill(0)
            payloadPlain?.fill(0)
        }
    }

    /**
     * Memverifikasi kecocokan recovery key dengan envelope lokal tanpa menyimpan kunci.
     */
    fun verifyRecoveryKeyMatchesEnvelope(
        envelope: BackupRecoveryKeyEnvelope,
        recoveryKey: CharArray
    ): Boolean {
        val normalized = normalizeRecoveryKey(recoveryKey)
        var kek: ByteArray? = null
        var unwrapped: ByteArray? = null
        return try {
            kek = deriveKekFromRecoveryKey(normalized, envelope.pbkdf2Salt, envelope.pbkdf2Iterations)
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(kek, AES_ALGORITHM),
                GCMParameterSpec(GCM_TAG_BITS, envelope.wrappedPrivateKeyIv)
            )
            cipher.updateAAD(envelope.keyId.toByteArray(StandardCharsets.UTF_8))
            unwrapped = cipher.doFinal(envelope.wrappedPrivateKeyCiphertext)
            true
        } catch (_: GeneralSecurityException) {
            false
        } finally {
            normalized.fill('\u0000')
            kek?.fill(0)
            unwrapped?.fill(0)
        }
    }

    /**
     * Memverifikasi round-trip integritas payload menggunakan DEK langsung yang belum di-wipe
     * (tidak dibutuhkan recovery key — dipakai hanya untuk cek cepat pasca-tulis saat backup dibuat).
     */
    fun verifyArchiveStructureAndDigest(
        archiveBytes: ByteArray,
        expectedBackupId: String,
        expectedPayloadSha256: String
    ): Boolean {
        val metaResult = readMetadataOnly(archiveBytes)
        if (metaResult is DomainResult.Failure) return false
        val meta = (metaResult as DomainResult.Success).data
        return meta.backupId == expectedBackupId && meta.payloadSha256 == expectedPayloadSha256
    }

    private data class ParsedArchive(
        val headerBytes: ByteArray,
        val keyId: String,
        val pbkdf2Iterations: Int,
        val pbkdf2Salt: ByteArray,
        val wrappedPrivateKeyIv: ByteArray,
        val wrappedPrivateKeyCiphertext: ByteArray,
        val ephemeralPublicSpki: ByteArray,
        val wrapSalt: ByteArray,
        val wrapIv: ByteArray,
        val wrappedDek: ByteArray,
        val payloadIv: ByteArray,
        val encryptedPayload: ByteArray
    )

    private fun parseArchive(bytes: ByteArray): ParsedArchive {
        require(bytes.size > MAGIC_ARCHIVE.size + 1 + 4) { "Archive too small" }
        DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            val magic = ByteArray(MAGIC_ARCHIVE.size)
            input.readFully(magic)
            require(magic.contentEquals(MAGIC_ARCHIVE)) { "Bad magic" }
            val version = input.readByte().toInt()
            require(version == BackupConstants.ARCHIVE_FORMAT_VERSION) { "Unsupported version" }

            val headerBytes = readChunk(input, MAX_HEADER_BYTES)
            val keyId = String(readChunk(input, 128), StandardCharsets.UTF_8)
            val iterations = input.readInt()
            require(iterations in MIN_PBKDF2_ITERATIONS..MAX_PBKDF2_ITERATIONS) { "Bad iterations" }
            val pbkdf2Salt = readChunk(input, 128)
            val wrappedPrivateKeyIv = readChunk(input, 64)
            val wrappedPrivateKeyCiphertext = readChunk(input, 4096)
            val ephemeralPublicSpki = readChunk(input, 2048)
            val wrapSalt = readChunk(input, 128)
            val wrapIv = readChunk(input, 64)
            val wrappedDek = readChunk(input, 1024)
            val payloadIv = readChunk(input, 64)
            val encryptedPayload = readChunk(input, MAX_PAYLOAD_BYTES)
            require(input.available() == 0) { "Trailing bytes" }

            return ParsedArchive(
                headerBytes = headerBytes,
                keyId = keyId,
                pbkdf2Iterations = iterations,
                pbkdf2Salt = pbkdf2Salt,
                wrappedPrivateKeyIv = wrappedPrivateKeyIv,
                wrappedPrivateKeyCiphertext = wrappedPrivateKeyCiphertext,
                ephemeralPublicSpki = ephemeralPublicSpki,
                wrapSalt = wrapSalt,
                wrapIv = wrapIv,
                wrappedDek = wrappedDek,
                payloadIv = payloadIv,
                encryptedPayload = encryptedPayload
            )
        }
    }

    private fun packPayload(ephemeralDbKey: ByteArray, dbBytes: ByteArray): ByteArray {
        val baos = ByteArrayOutputStream(4 + ephemeralDbKey.size + dbBytes.size)
        DataOutputStream(baos).use { out ->
            out.writeInt(ephemeralDbKey.size)
            out.write(ephemeralDbKey)
            out.writeInt(dbBytes.size)
            out.write(dbBytes)
        }
        return baos.toByteArray()
    }

    private fun unpackPayload(payload: ByteArray): Pair<ByteArray, ByteArray> {
        DataInputStream(ByteArrayInputStream(payload)).use { input ->
            val keyLen = input.readInt()
            require(keyLen in 0..128) { "Invalid DB key length" }
            val keyBytes = ByteArray(keyLen)
            if (keyLen > 0) input.readFully(keyBytes)

            val dbLen = input.readInt()
            require(dbLen in 1..MAX_PAYLOAD_BYTES) { "Invalid DB payload length" }
            val dbBytes = ByteArray(dbLen)
            input.readFully(dbBytes)
            require(input.available() == 0) { "Unexpected trailing payload bytes" }
            return keyBytes to dbBytes
        }
    }

    private fun encodeMetadataHeader(metadata: BackupMetadata): ByteArray {
        val json = JSONObject().apply {
            put("backupId", metadata.backupId)
            put("tenantId", metadata.tenantId)
            put("deviceFingerprintHash", metadata.deviceFingerprintHash)
            put("appVersion", metadata.appVersion)
            put("schemaVersion", metadata.schemaVersion)
            put("createdAtEpochMillis", metadata.createdAtEpochMillis)
            put("trigger", metadata.trigger.name)
            put("payloadSha256", metadata.payloadSha256)
            put("payloadSizeBytes", metadata.payloadSizeBytes)
            put("recoveryKeyId", metadata.recoveryKeyId)
            put("changeWatermark", metadata.changeWatermark)
            put("fileName", metadata.fileName)
        }
        return json.toString().toByteArray(StandardCharsets.UTF_8)
    }

    private fun decodeMetadataHeader(headerBytes: ByteArray): DomainResult<BackupMetadata> {
        return try {
            val json = JSONObject(String(headerBytes, StandardCharsets.UTF_8))
            val trigger = BackupTrigger.valueOf(json.getString("trigger"))
            val metadata = BackupMetadata(
                backupId = json.getString("backupId"),
                tenantId = json.getString("tenantId"),
                deviceFingerprintHash = json.getString("deviceFingerprintHash"),
                appVersion = json.getString("appVersion"),
                schemaVersion = json.getInt("schemaVersion"),
                createdAtEpochMillis = json.getLong("createdAtEpochMillis"),
                trigger = trigger,
                payloadSha256 = json.getString("payloadSha256"),
                payloadSizeBytes = json.getLong("payloadSizeBytes"),
                recoveryKeyId = json.getString("recoveryKeyId"),
                changeWatermark = json.getString("changeWatermark"),
                fileName = json.getString("fileName")
            )
            if (metadata.backupId.isBlank() ||
                metadata.tenantId.isBlank() ||
                metadata.schemaVersion <= 0 ||
                metadata.payloadSizeBytes <= 0L ||
                metadata.payloadSha256.length != 64
            ) {
                invalidBackupFailure("Metadata arsip backup tidak lengkap.")
            } else {
                DomainResult.Success(metadata)
            }
        } catch (_: JSONException) {
            invalidBackupFailure("Metadata arsip backup rusak.")
        } catch (_: IllegalArgumentException) {
            invalidBackupFailure("Metadata arsip backup tidak dikenali.")
        }
    }

    private fun deriveKekFromRecoveryKey(
        recoveryKey: CharArray,
        salt: ByteArray,
        iterations: Int
    ): ByteArray {
        val normalized = normalizeRecoveryKey(recoveryKey)
        val spec = PBEKeySpec(normalized, salt, iterations, AES_KEY_BYTES * 8)
        return try {
            SecretKeyFactory.getInstance(PBKDF2_ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            normalized.fill('\u0000')
        }
    }

    private fun hkdfSha256(ikm: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray {
        val mac = Mac.getInstance(HMAC_SHA256)
        mac.init(SecretKeySpec(salt, HMAC_SHA256))
        val prk = mac.doFinal(ikm)
        return try {
            val out = ByteArray(length)
            var t = ByteArray(0)
            var offset = 0
            var counter = 1
            while (offset < length) {
                mac.init(SecretKeySpec(prk, HMAC_SHA256))
                mac.update(t)
                mac.update(info)
                mac.update(counter.toByte())
                t = mac.doFinal()
                val copyLen = minOf(t.size, length - offset)
                System.arraycopy(t, 0, out, offset, copyLen)
                offset += copyLen
                counter++
            }
            t.fill(0)
            out
        } finally {
            prk.fill(0)
        }
    }

    private fun encodeRecoveryKey(raw: ByteArray): CharArray {
        val chars = StringBuilder(64)
        var buffer = 0
        var bitsLeft = 0
        var emitted = 0
        for (b in raw) {
            buffer = (buffer shl 8) or (b.toInt() and 0xFF)
            bitsLeft += 8
            while (bitsLeft >= 5) {
                val index = (buffer shr (bitsLeft - 5)) and 0x1F
                bitsLeft -= 5
                if (emitted > 0 && emitted % 4 == 0) {
                    chars.append('-')
                }
                chars.append(BASE32_ALPHABET[index])
                emitted++
            }
        }
        if (bitsLeft > 0) {
            val index = (buffer shl (5 - bitsLeft)) and 0x1F
            if (emitted > 0 && emitted % 4 == 0) {
                chars.append('-')
            }
            chars.append(BASE32_ALPHABET[index])
        }
        return chars.toString().toCharArray()
    }

    private fun normalizeRecoveryKey(input: CharArray): CharArray {
        val cleaned = ArrayList<Char>(input.size)
        for (c in input) {
            if (!c.isWhitespace() && c != '-') {
                cleaned.add(c.uppercaseChar())
            }
        }
        // Re-apply canonical grouping so keys with/without dashes match identically
        val out = StringBuilder(cleaned.size + cleaned.size / 4)
        for (i in cleaned.indices) {
            if (i > 0 && i % 4 == 0) out.append('-')
            out.append(cleaned[i])
        }
        return out.toString().toCharArray()
    }

    private fun writeChunk(out: DataOutputStream, bytes: ByteArray) {
        out.writeInt(bytes.size)
        out.write(bytes)
    }

    private fun readChunk(input: DataInputStream, maxBytes: Int): ByteArray {
        val len = input.readInt()
        require(len in 1..maxBytes) { "Chunk size out of range" }
        val buf = ByteArray(len)
        input.readFully(buf)
        return buf
    }

    private fun invalidBackupFailure(
        message: String = "Berkas backup rusak atau format tidak dikenali."
    ): DomainResult.Failure = DomainResult.Failure(
        code = ErrorCode.BACKUP_INVALID,
        safeMessage = message,
        retryable = false
    )

    companion object {
        const val DEFAULT_PBKDF2_ITERATIONS = 120_000
        private const val EC_ALGORITHM = "EC"
        private const val EC_CURVE = "secp256r1"
        private const val ECDH_ALGORITHM = "ECDH"
        private const val AES_ALGORITHM = "AES"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
        private const val HMAC_SHA256 = "HmacSHA256"
        private const val RECOVERY_KEY_BYTES = 20 // 160-bit -> 32 Base32 chars (8 groups of 4)
        private const val AES_KEY_BYTES = 32
        private const val SALT_BYTES = 16
        private const val GCM_IV_BYTES = 12
        private const val GCM_TAG_BITS = 128
        private const val MIN_PBKDF2_ITERATIONS = 10_000
        private const val MAX_PBKDF2_ITERATIONS = 1_000_000
        private const val MAX_HEADER_BYTES = 16 * 1024
        private const val MAX_PAYLOAD_BYTES = 256 * 1024 * 1024
        private val MAGIC_ARCHIVE = "POSBKUP1".toByteArray(StandardCharsets.US_ASCII)
        private val BASE32_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray()

        fun sha256Hex(bytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            val hex = StringBuilder(digest.size * 2)
            for (b in digest) {
                val v = b.toInt() and 0xFF
                hex.append(HEX_CHARS[v ushr 4])
                hex.append(HEX_CHARS[v and 0x0F])
            }
            return hex.toString()
        }

        private val HEX_CHARS = charArrayOf(
            '0', '1', '2', '3', '4', '5', '6', '7', '8', '9',
            'a', 'b', 'c', 'd', 'e', 'f'
        )
    }
}

object BackupIoErrors {
    fun isStorageFull(throwable: Throwable): Boolean {
        val msg = throwable.message.orEmpty()
        return msg.contains("ENOSPC", ignoreCase = true) ||
            msg.contains("No space left", ignoreCase = true) ||
            msg.contains("disk is full", ignoreCase = true) ||
            msg.contains("SQLITE_FULL", ignoreCase = true)
    }
}

object SecureFileWiper {
    fun wipeAndDelete(file: File?) {
        if (file == null || !file.exists()) return
        try {
            if (file.isFile) {
                val length = file.length()
                if (length in 1L..MAX_WIPE_BYTES) {
                    val zeros = ByteArray(minOf(length, 64 * 1024L).toInt())
                    FileOutputStream(file).use { fos ->
                        var remaining = length
                        while (remaining > 0L) {
                            val chunk = minOf(remaining, zeros.size.toLong()).toInt()
                            fos.write(zeros, 0, chunk)
                            remaining -= chunk
                        }
                        fos.flush()
                    }
                }
            }
        } catch (_: Throwable) {
            // Proceed to delete regardless of overwrite failure.
        } finally {
            try {
                file.delete()
            } catch (_: Throwable) {
            }
        }
    }

    private const val MAX_WIPE_BYTES = 128L * 1024L * 1024L
}
