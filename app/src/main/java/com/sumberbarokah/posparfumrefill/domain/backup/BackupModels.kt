package com.sumberbarokah.posparfumrefill.domain.backup

import com.sumberbarokah.posparfumrefill.domain.model.TenantId

/**
 * Konstanta metadata non-rahasia dan batas generasi backup sesuai
 * docs/02-ARCHITECTURE.md §24 dan docs/03-DATABASE-SCHEMA.md §13.
 */
object BackupConstants {
    const val MAX_LOCAL_GENERATIONS = 3
    const val PERMISSION_MANAGE_BACKUP_RESTORE = "MANAGE_BACKUP_RESTORE"
    const val ARCHIVE_EXTENSION = "posbak"
    const val ARCHIVE_MIME_TYPE = "application/octet-stream"
    const val ARCHIVE_FORMAT_VERSION = 1

    // app_metadata keys (non-rahasia; TIDAK BOLEH menyimpan recovery key, password, atau DB key)
    const val META_RECOVERY_KEY_INITIALIZED = "backup_recovery_key_initialized"
    const val META_RECOVERY_KEY_ID = "backup_recovery_key_id"
    const val META_RECOVERY_KEY_INITIALIZED_AT = "backup_recovery_key_initialized_at"
    const val META_LAST_BACKUP_ID = "backup_last_id"
    const val META_LAST_BACKUP_AT = "backup_last_success_at"
    const val META_LAST_BACKUP_DAY_KEY = "backup_last_day_key"
    const val META_LAST_BACKUP_WATERMARK = "backup_last_change_watermark"
    const val META_LAST_BACKUP_STATUS = "backup_last_status"
    const val META_LAST_RESTORE_AT = "backup_last_restore_at"
    const val META_LAST_RESTORE_STATUS = "backup_last_restore_status"
    const val META_LAST_RESTORE_REQUIRES_REAUTH = "backup_last_restore_requires_reauth"
}

enum class BackupTrigger {
    AUTO_DAILY,
    MANUAL
}

enum class BackupAuditAction(val code: String) {
    RECOVERY_KEY_INITIALIZED("BACKUP_RECOVERY_KEY_INITIALIZED"),
    BACKUP_AUTO_CREATED("BACKUP_AUTO_CREATED"),
    BACKUP_MANUAL_CREATED("BACKUP_MANUAL_CREATED"),
    BACKUP_FAILED("BACKUP_FAILED"),
    BACKUP_EXPORTED("BACKUP_EXPORTED"),
    RESTORE_SUCCEEDED("BACKUP_RESTORE_SUCCEEDED"),
    RESTORE_FAILED("BACKUP_RESTORE_FAILED")
}

/**
 * Metadata non-rahasia dari satu file arsip backup terenkripsi.
 */
data class BackupMetadata(
    val backupId: String,
    val tenantId: String,
    val deviceFingerprintHash: String,
    val appVersion: String,
    val schemaVersion: Int,
    val createdAtEpochMillis: Long,
    val trigger: BackupTrigger,
    val payloadSha256: String,
    val payloadSizeBytes: Long,
    val recoveryKeyId: String,
    val changeWatermark: String,
    val fileName: String
)

data class RecoveryKeyStatus(
    val initialized: Boolean,
    val keyId: String? = null,
    val initializedAtEpochMillis: Long? = null
)

/**
 * Hasil inisialisasi Recovery Key OWNER satu kali.
 * Material `oneTimeDisplayKey` wajib segera dibersihkan dari memori setelah ditampilkan.
 * `toString()` sengaja menyembunyikan isi kunci agar tidak bocor ke log/crash report.
 */
class RecoveryKeySetupResult(
    val keyId: String,
    val initializedAtEpochMillis: Long,
    private val oneTimeDisplayKey: CharArray
) {
    fun copyDisplayKey(): CharArray = oneTimeDisplayKey.copyOf()

    fun wipe() {
        oneTimeDisplayKey.fill('\u0000')
    }

    override fun toString(): String =
        "RecoveryKeySetupResult(keyId=$keyId, initializedAtEpochMillis=$initializedAtEpochMillis, oneTimeDisplayKey=[REDACTED])"
}

data class BackupStatusSummary(
    val recoveryKeyStatus: RecoveryKeyStatus,
    val backups: List<BackupMetadata>,
    val hasPendingChanges: Boolean,
    val autoBackupDueToday: Boolean,
    val lastBackupStatus: String?,
    val lastRestoreAtEpochMillis: Long?,
    val lastRestoreStatus: String?,
    val lastRestoreRequiresDeviceReauth: Boolean,
    val maxGenerations: Int = BackupConstants.MAX_LOCAL_GENERATIONS
) {
    val latestBackup: BackupMetadata? get() = backups.firstOrNull()
}

data class BackupExportResult(
    val backupId: String,
    val fileName: String,
    val bytesWritten: Long,
    val exportedAtEpochMillis: Long
)

data class RestoreValidationReport(
    val backupId: String,
    val tenantId: TenantId,
    val schemaVersion: Int,
    val appVersion: String,
    val deviceFingerprintMatched: Boolean,
    val requiresDeviceReauthorization: Boolean,
    val checksPassed: List<String>,
    val restoredAtEpochMillis: Long
)

data class RescueBackupRecoveryReport(
    val recoveredFiles: List<String>,
    val cleanedUpRescueFiles: Boolean,
    val recoveredAtEpochMillis: Long
)

data class AutoBackupOutcome(
    val executed: Boolean,
    val skippedReason: String? = null,
    val backup: BackupMetadata? = null
)

sealed interface BackupSource {
    data class LocalGeneration(val backupId: String) : BackupSource
    data class ExternalArchive(val bytes: ByteArray, val displayName: String) : BackupSource {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is ExternalArchive) return false
            return displayName == other.displayName && bytes.contentEquals(other.bytes)
        }

        override fun hashCode(): Int {
            var result = bytes.contentHashCode()
            result = 31 * result + displayName.hashCode()
            return result
        }

        override fun toString(): String =
            "ExternalArchive(displayName=$displayName, sizeBytes=${bytes.size})"
    }
}
