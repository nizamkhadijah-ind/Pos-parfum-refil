package com.sumberbarokah.posparfumrefill.presentation.t13

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sumberbarokah.posparfumrefill.domain.backup.BackupConstants
import com.sumberbarokah.posparfumrefill.domain.backup.BackupSource
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class T13BackupViewModel(
    private val deps: T13Dependencies,
    private val session: SessionContext
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        T13BackupUiState(isOwner = session.role == UserRole.OWNER)
    )
    val uiState: StateFlow<T13BackupUiState> = _uiState.asStateFlow()

    fun loadStatus() {
        if (session.role != UserRole.OWNER) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isOwner = false,
                    banner = T13Banner(
                        message = "Backup dan pemulihan data khusus untuk Pemilik Toko (OWNER).",
                        severity = MessageSeverity.WARNING
                    )
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val res = deps.getBackupStatusUseCase.execute(session)) {
                is DomainResult.Success -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        status = res.data
                    )
                }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        banner = T13Banner(res.safeMessage, MessageSeverity.ERROR)
                    )
                }
            }
        }
    }

    /**
     * Menjalankan backup otomatis harian bila ada perubahan sejak backup terakhir.
     * Aman dipanggil di latar belakang saat workspace OWNER terbuka; tidak pernah merusak DB aktif.
     */
    fun triggerAutoBackupIfDue() {
        if (session.role != UserRole.OWNER) return
        viewModelScope.launch {
            when (val res = deps.runAutoBackupIfDueUseCase.execute(session)) {
                is DomainResult.Success -> {
                    if (res.data.executed) {
                        loadStatus()
                    }
                }
                is DomainResult.Failure -> {
                    // Jangan ganggu sesi operasional kasir dengan popup keras; status tersimpan di audit & layar Backup.
                }
            }
        }
    }

    fun initializeRecoveryKeyOnce() {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, banner = null) }
            when (val res = deps.initializeRecoveryKeyOnceUseCase.execute(session)) {
                is DomainResult.Success -> {
                    val result = res.data
                    val chars = result.copyDisplayKey()
                    val display = String(chars)
                    chars.fill('\u0000')
                    result.wipe()
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            oneTimeRecoveryKeyDialog = OneTimeRecoveryKeyDialogState(
                                keyId = result.keyId,
                                displayKey = display
                            )
                        )
                    }
                    loadStatus()
                }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(
                        isBusy = false,
                        banner = T13Banner(res.safeMessage, MessageSeverity.ERROR)
                    )
                }
            }
        }
    }

    fun setRecoveryKeyAcknowledged(checked: Boolean) {
        _uiState.update { state ->
            state.copy(
                oneTimeRecoveryKeyDialog = state.oneTimeRecoveryKeyDialog?.copy(
                    acknowledgedSavedOffline = checked
                )
            )
        }
    }

    fun dismissOneTimeRecoveryKeyDialog() {
        val current = _uiState.value.oneTimeRecoveryKeyDialog ?: return
        if (!current.acknowledgedSavedOffline) return
        _uiState.update {
            it.copy(
                oneTimeRecoveryKeyDialog = null,
                banner = T13Banner(
                    message = "Recovery key telah aktif. Simpan salinan offline Anda dengan aman karena tidak akan ditampilkan ulang.",
                    severity = MessageSeverity.SUCCESS
                )
            )
        }
    }

    fun createManualBackup() {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, banner = null) }
            when (val res = deps.createManualBackupUseCase.execute(session)) {
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            banner = T13Banner(
                                message = "Backup manual berhasil dibuat dan lolos verifikasi integritas.",
                                severity = MessageSeverity.SUCCESS
                            )
                        )
                    }
                    loadStatus()
                }
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            banner = T13Banner(res.safeMessage, MessageSeverity.ERROR)
                        )
                    }
                    loadStatus()
                }
            }
        }
    }

    fun requestExportBackup(backupId: String? = null) {
        val meta = if (backupId != null) {
            _uiState.value.status?.backups?.firstOrNull { it.backupId == backupId }
        } else {
            _uiState.value.latestBackup
        }
        val fileName = meta?.fileName
            ?: "pos-parfum-backup-${deps.clockProvider.nowEpochMillis()}.${BackupConstants.ARCHIVE_EXTENSION}"
        _uiState.update {
            it.copy(pendingExport = PendingExportRequest(backupId = backupId, suggestedFileName = fileName))
        }
    }

    fun onExportLauncherConsumed() {
        _uiState.update { it.copy(pendingExport = null) }
    }

    fun exportBackupToUri(backupId: String?, uriString: String?) {
        if (uriString.isNullOrBlank()) {
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, banner = null) }
            val res = deps.exportBackupUseCase.execute(
                session = session,
                backupId = backupId,
                writer = { bytes -> deps.safWriter(uriString, bytes) }
            )
            when (res) {
                is DomainResult.Success -> _uiState.update {
                    it.copy(
                        isBusy = false,
                        banner = T13Banner(
                            message = "Arsip backup terenkripsi berhasil diekspor (${res.data.bytesWritten / 1024} KB). Simpan recovery key secara terpisah.",
                            severity = MessageSeverity.SUCCESS
                        )
                    )
                }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(
                        isBusy = false,
                        banner = T13Banner(res.safeMessage, MessageSeverity.ERROR)
                    )
                }
            }
            loadStatus()
        }
    }

    fun requestOpenExternalBackupPicker() {
        _uiState.update { it.copy(openExternalPickerRequested = true) }
    }

    fun onExternalPickerConsumed() {
        _uiState.update { it.copy(openExternalPickerRequested = false) }
    }

    fun onExternalBackupSelected(uriString: String?) {
        if (uriString.isNullOrBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, banner = null) }
            when (val readRes = deps.safReader(uriString)) {
                is DomainResult.Success -> {
                    val (displayName, bytes) = readRes.data
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            restoreDialog = RestoreDialogState(
                                sourceLabel = displayName,
                                source = BackupSource.ExternalArchive(bytes = bytes, displayName = displayName)
                            )
                        )
                    }
                }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(
                        isBusy = false,
                        banner = T13Banner(readRes.safeMessage, MessageSeverity.ERROR)
                    )
                }
            }
        }
    }

    fun openRestoreFromLocal(backupId: String, fileName: String) {
        _uiState.update {
            it.copy(
                restoreDialog = RestoreDialogState(
                    sourceLabel = fileName,
                    source = BackupSource.LocalGeneration(backupId = backupId)
                )
            )
        }
    }

    fun updateRestoreRecoveryKey(value: String) {
        _uiState.update { state ->
            state.copy(
                restoreDialog = state.restoreDialog?.copy(
                    recoveryKeyInput = value,
                    inlineError = null
                )
            )
        }
    }

    fun updateRestoreConfirmed(checked: Boolean) {
        _uiState.update { state ->
            state.copy(
                restoreDialog = state.restoreDialog?.copy(
                    confirmedReplaceData = checked,
                    inlineError = null
                )
            )
        }
    }

    fun dismissRestoreDialog() {
        _uiState.update { it.copy(restoreDialog = null) }
    }

    fun submitRestore() {
        val dialog = _uiState.value.restoreDialog ?: return
        val keyChars = dialog.recoveryKeyInput.toCharArray()
        viewModelScope.launch {
            _uiState.update {
                it.copy(restoreDialog = dialog.copy(isSubmitting = true, inlineError = null))
            }
            try {
                when (val res = deps.restoreBackupUseCase.execute(
                    session = session,
                    source = dialog.source,
                    recoveryKey = keyChars,
                    confirmationChecked = dialog.confirmedReplaceData
                )) {
                    is DomainResult.Success -> {
                        val report = res.data
                        _uiState.update {
                            it.copy(
                                restoreDialog = null,
                                lastRestoreReport = report,
                                banner = T13Banner(
                                    message = if (report.requiresDeviceReauthorization) {
                                        "Data berhasil dipulihkan. Perangkat ini wajib diotorisasi ulang melalui QR Platform Administrator."
                                    } else {
                                        "Pemulihan data berhasil diverifikasi dan diterapkan secara atomik."
                                    },
                                    severity = if (report.requiresDeviceReauthorization) {
                                        MessageSeverity.WARNING
                                    } else {
                                        MessageSeverity.SUCCESS
                                    }
                                )
                            )
                        }
                        loadStatus()
                        deps.onRestoreCompleted(report)
                    }
                    is DomainResult.Failure -> {
                        _uiState.update {
                            it.copy(
                                restoreDialog = it.restoreDialog?.copy(
                                    isSubmitting = false,
                                    inlineError = res.safeMessage
                                )
                            )
                        }
                        loadStatus()
                    }
                }
            } finally {
                keyChars.fill('\u0000')
            }
        }
    }

    fun dismissRestoreReport() {
        _uiState.update { it.copy(lastRestoreReport = null) }
    }

    fun closeTopDialog() {
        val state = _uiState.value
        when {
            state.lastRestoreReport != null -> dismissRestoreReport()
            state.restoreDialog != null && !state.restoreDialog.isSubmitting -> dismissRestoreDialog()
            state.oneTimeRecoveryKeyDialog?.acknowledgedSavedOffline == true -> dismissOneTimeRecoveryKeyDialog()
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(banner = null) }
    }

    class Factory(
        private val deps: T13Dependencies,
        private val session: SessionContext
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return T13BackupViewModel(deps = deps, session = session) as T
        }
    }
}
