package com.sumberbarokah.posparfumrefill.platform.device

import android.content.Context
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.tenant.DeviceFingerprintProvider
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.UUID

/**
 * Penyedia identitas perangkat lokal berbasis installation UUID yang disimpan di
 * noBackupFilesDir (di luar cadangan database & Android Auto Backup) dan di-hash SHA-256.
 * Tidak menggunakan IMEI, MAC address, atau pengenal perangkat keras sensitif.
 *
 * Saat database di-restore ke perangkat baru, file installation_id lokal akan berbeda
 * sehingga fingerprint mismatch terdeteksi dan perangkat baru TIDAK aktif otomatis.
 */
class LocalInstallationFingerprintProvider(
    private val securityDir: File
) : DeviceFingerprintProvider {

    constructor(context: Context) : this(File(context.noBackupFilesDir, SECURITY_SUBDIR))

    private val lock = Any()
    @Volatile
    private var cachedFingerprint: String? = null

    override fun currentDeviceId(): DeviceId {
        val fp = currentDeviceFingerprint()
        return DeviceId("dev-${fp.take(DEVICE_ID_HEX_LENGTH)}")
    }

    override fun currentDeviceFingerprint(): String {
        cachedFingerprint?.let { return it }
        synchronized(lock) {
            cachedFingerprint?.let { return it }
            if (!securityDir.exists()) {
                securityDir.mkdirs()
            }
            val idFile = File(securityDir, INSTALLATION_ID_FILENAME)
            val rawId = if (idFile.exists()) {
                idFile.readText(StandardCharsets.UTF_8).trim().ifEmpty { createAndPersistId(idFile) }
            } else {
                createAndPersistId(idFile)
            }
            val digest = sha256Hex(rawId.toByteArray(StandardCharsets.UTF_8))
            cachedFingerprint = digest
            return digest
        }
    }

    private fun createAndPersistId(idFile: File): String {
        val generated = UUID.randomUUID().toString()
        val tempFile = File(idFile.parentFile, "${idFile.name}.tmp")
        tempFile.writeText(generated, StandardCharsets.UTF_8)
        if (!tempFile.renameTo(idFile)) {
            idFile.writeText(generated, StandardCharsets.UTF_8)
            tempFile.delete()
        }
        return generated
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val hex = StringBuilder(digest.size * 2)
        for (b in digest) {
            val v = b.toInt() and 0xFF
            hex.append(HEX_CHARS[v ushr 4])
            hex.append(HEX_CHARS[v and 0x0F])
        }
        return hex.toString()
    }

    companion object {
        const val SECURITY_SUBDIR = "security"
        const val INSTALLATION_ID_FILENAME = "installation_id"
        private const val DEVICE_ID_HEX_LENGTH = 16
        private val HEX_CHARS = charArrayOf(
            '0', '1', '2', '3', '4', '5', '6', '7', '8', '9',
            'a', 'b', 'c', 'd', 'e', 'f'
        )
    }
}
