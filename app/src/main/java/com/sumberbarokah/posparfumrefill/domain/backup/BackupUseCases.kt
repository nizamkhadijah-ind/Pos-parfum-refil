package com.sumberbarokah.posparfumrefill.domain.backup

import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

/**
 * Helper otorisasi domain T13.
 * Aturan keras:
 * - Hanya OWNER yang berhak mengakses backup, inisialisasi recovery key, dan restore.
 * - CASHIER selalu ditolak di lapisan domain meskipun dipanggil di luar UI.
 * - Dalam GRACE_PERIOD / RECOVERY_MODE / CLOCK_ANOMALY, OWNER tetap boleh melihat status
 *   dan mengekspor backup sesuai PRD Bagian 4.5 & Arsitektur §10.1.
 */
internal object BackupAuthorizationGuard {
    fun requireOwnerForBackupReadOrExport(session: SessionContext): DomainResult<Unit> {
        val auth = session.requireAuthenticated()
        if (auth is DomainResult.Failure) return auth

        val roleCheck = session.requireRole(UserRole.OWNER)
        if (roleCheck is DomainResult.Failure) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Backup dan pemulihan data hanya dapat diakses oleh Pemilik Toko (OWNER).",
                retryable = false
            )
        }

        return session.requirePermission(BackupConstants.PERMISSION_MANAGE_BACKUP_RESTORE)
    }

    fun requireOwnerForBackupMutation(session: SessionContext): DomainResult<Unit> {
        val check = requireOwnerForBackupReadOrExport(session)
        if (check is DomainResult.Failure) return check
        return DomainResult.Success(Unit)
    }

    fun requireOwnerForRestore(session: SessionContext): DomainResult<Unit> {
        val check = requireOwnerForBackupReadOrExport(session)
        if (check is DomainResult.Failure) return check
        return when (session.licenseState.subscriptionStatus) {
            SubscriptionStatus.DEMO,
            SubscriptionStatus.ACTIVE,
            SubscriptionStatus.GRACE_PERIOD,
            SubscriptionStatus.RECOVERY_MODE,
            SubscriptionStatus.EXPIRED -> DomainResult.Success(Unit)
        }
    }
}

class GetBackupStatusUseCase(
    private val repository: BackupRepository
) {
    suspend fun execute(session: SessionContext): DomainResult<BackupStatusSummary> {
        val auth = BackupAuthorizationGuard.requireOwnerForBackupReadOrExport(session)
        if (auth is DomainResult.Failure) return auth
        return repository.getStatus(session)
    }
}

class InitializeRecoveryKeyOnceUseCase(
    private val repository: BackupRepository
) {
    suspend fun execute(session: SessionContext): DomainResult<RecoveryKeySetupResult> {
        val auth = BackupAuthorizationGuard.requireOwnerForBackupMutation(session)
        if (auth is DomainResult.Failure) return auth
        return repository.initializeRecoveryKeyOnce(session)
    }
}

class CreateManualBackupUseCase(
    private val repository: BackupRepository
) {
    suspend fun execute(session: SessionContext): DomainResult<BackupMetadata> {
        val auth = BackupAuthorizationGuard.requireOwnerForBackupMutation(session)
        if (auth is DomainResult.Failure) return auth
        return repository.createBackup(session = session, trigger = BackupTrigger.MANUAL)
    }
}

class RunAutoBackupIfDueUseCase(
    private val repository: BackupRepository
) {
    suspend fun execute(session: SessionContext): DomainResult<AutoBackupOutcome> {
        val auth = BackupAuthorizationGuard.requireOwnerForBackupMutation(session)
        if (auth is DomainResult.Failure) return auth
        return repository.runAutoBackupIfDue(session)
    }
}

class ExportBackupUseCase(
    private val repository: BackupRepository
) {
    suspend fun execute(
        session: SessionContext,
        backupId: String?,
        writer: (ByteArray) -> DomainResult<Long>
    ): DomainResult<BackupExportResult> {
        val auth = BackupAuthorizationGuard.requireOwnerForBackupReadOrExport(session)
        if (auth is DomainResult.Failure) return auth
        return repository.exportBackup(
            session = session,
            backupId = backupId?.trim()?.takeIf { it.isNotEmpty() },
            writer = writer
        )
    }
}

class RestoreBackupUseCase(
    private val repository: BackupRepository
) {
    suspend fun execute(
        session: SessionContext,
        source: BackupSource,
        recoveryKey: CharArray,
        confirmationChecked: Boolean
    ): DomainResult<RestoreValidationReport> {
        val keyCopy = recoveryKey.copyOf()
        try {
            val auth = BackupAuthorizationGuard.requireOwnerForRestore(session)
            if (auth is DomainResult.Failure) return auth

            if (!confirmationChecked) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Konfirmasi pemulihan wajib dicentang sebelum memulai proses restore.",
                    retryable = false
                )
            }

            if (keyCopy.isEmpty() || keyCopy.all { it.isWhitespace() }) {
                return DomainResult.Failure(
                    code = ErrorCode.FIELD_REQUIRED,
                    safeMessage = "Recovery key OWNER wajib diisi untuk memverifikasi dan membuka backup.",
                    retryable = false
                )
            }

            return repository.restoreFromBackup(
                session = session,
                source = source,
                recoveryKey = keyCopy
            )
        } finally {
            keyCopy.fill('\u0000')
        }
    }
}

class RecoverPendingRescueBackupUseCase(
    private val repository: BackupRepository
) {
    suspend fun execute(session: SessionContext): DomainResult<RescueBackupRecoveryReport> {
        val auth = BackupAuthorizationGuard.requireOwnerForRestore(session)
        if (auth is DomainResult.Failure) return auth
        return repository.recoverPendingRescueBackup(session)
    }
}
