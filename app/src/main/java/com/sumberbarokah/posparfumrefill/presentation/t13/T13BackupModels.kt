package com.sumberbarokah.posparfumrefill.presentation.t13

import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.backup.BackupMetadata
import com.sumberbarokah.posparfumrefill.domain.backup.BackupSource
import com.sumberbarokah.posparfumrefill.domain.backup.BackupStatusSummary
import com.sumberbarokah.posparfumrefill.domain.backup.CreateManualBackupUseCase
import com.sumberbarokah.posparfumrefill.domain.backup.ExportBackupUseCase
import com.sumberbarokah.posparfumrefill.domain.backup.GetBackupStatusUseCase
import com.sumberbarokah.posparfumrefill.domain.backup.InitializeRecoveryKeyOnceUseCase
import com.sumberbarokah.posparfumrefill.domain.backup.RestoreBackupUseCase
import com.sumberbarokah.posparfumrefill.domain.backup.RestoreValidationReport
import com.sumberbarokah.posparfumrefill.domain.backup.RunAutoBackupIfDueUseCase
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity

data class T13Dependencies(
    val getBackupStatusUseCase: GetBackupStatusUseCase,
    val initializeRecoveryKeyOnceUseCase: InitializeRecoveryKeyOnceUseCase,
    val createManualBackupUseCase: CreateManualBackupUseCase,
    val runAutoBackupIfDueUseCase: RunAutoBackupIfDueUseCase,
    val exportBackupUseCase: ExportBackupUseCase,
    val restoreBackupUseCase: RestoreBackupUseCase,
    val safWriter: (uriString: String, bytes: ByteArray) -> DomainResult<Long>,
    val safReader: (uriString: String) -> DomainResult<Pair<String, ByteArray>>,
    val onRestoreCompleted: (RestoreValidationReport) -> Unit = {},
    val clockProvider: ClockProvider
)

data class T13Banner(
    val message: String,
    val severity: MessageSeverity
)

data class PendingExportRequest(
    val backupId: String?,
    val suggestedFileName: String
)

/**
 * Dialog satu kali tampilan Recovery Key OWNER.
 * `displayKey` sengaja disembunyikan pada `toString()` dan di-wipe saat dialog ditutup.
 */
data class OneTimeRecoveryKeyDialogState(
    val keyId: String,
    val displayKey: String,
    val acknowledgedSavedOffline: Boolean = false
) {
    override fun toString(): String =
        "OneTimeRecoveryKeyDialogState(keyId=$keyId, displayKey=[REDACTED], acknowledged=$acknowledgedSavedOffline)"
}

data class RestoreDialogState(
    val sourceLabel: String,
    val source: BackupSource,
    val recoveryKeyInput: String = "",
    val confirmedReplaceData: Boolean = false,
    val isSubmitting: Boolean = false,
    val inlineError: String? = null
) {
    override fun toString(): String =
        "RestoreDialogState(sourceLabel=$sourceLabel, confirmed=$confirmedReplaceData, isSubmitting=$isSubmitting)"
}

data class T13BackupUiState(
    val isLoading: Boolean = false,
    val isBusy: Boolean = false,
    val isOwner: Boolean = false,
    val status: BackupStatusSummary? = null,
    val banner: T13Banner? = null,
    val pendingExport: PendingExportRequest? = null,
    val openExternalPickerRequested: Boolean = false,
    val oneTimeRecoveryKeyDialog: OneTimeRecoveryKeyDialogState? = null,
    val restoreDialog: RestoreDialogState? = null,
    val lastRestoreReport: RestoreValidationReport? = null
) {
    val hasOpenDialog: Boolean
        get() = oneTimeRecoveryKeyDialog != null || restoreDialog != null || lastRestoreReport != null

    val latestBackup: BackupMetadata?
        get() = status?.latestBackup
}
