package com.sumberbarokah.posparfumrefill.domain.backup

import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

/**
 * Kontrak repository backup, ekspor, dan restore T13.
 * Seluruh operasi sensitif wajib memvalidasi role/permission dan isolasi tenant.
 */
interface BackupRepository {
    suspend fun getStatus(session: SessionContext): DomainResult<BackupStatusSummary>

    suspend fun initializeRecoveryKeyOnce(session: SessionContext): DomainResult<RecoveryKeySetupResult>

    suspend fun createBackup(
        session: SessionContext,
        trigger: BackupTrigger
    ): DomainResult<BackupMetadata>

    suspend fun runAutoBackupIfDue(session: SessionContext): DomainResult<AutoBackupOutcome>

    suspend fun exportBackup(
        session: SessionContext,
        backupId: String?,
        writer: (ByteArray) -> DomainResult<Long>
    ): DomainResult<BackupExportResult>

    suspend fun restoreFromBackup(
        session: SessionContext,
        source: BackupSource,
        recoveryKey: CharArray
    ): DomainResult<RestoreValidationReport>

    suspend fun recoverPendingRescueBackup(
        session: SessionContext
    ): DomainResult<RescueBackupRecoveryReport>
}
