package com.sumberbarokah.posparfumrefill.presentation.t05

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.domain.user.CreateCashierAccountUseCase
import com.sumberbarokah.posparfumrefill.domain.user.CreateCashierInput
import com.sumberbarokah.posparfumrefill.domain.user.ListCashierAccountsUseCase
import com.sumberbarokah.posparfumrefill.domain.user.ManagedCashierRecord
import com.sumberbarokah.posparfumrefill.domain.user.ResetCashierPinInput
import com.sumberbarokah.posparfumrefill.domain.user.ResetCashierPinUseCase
import com.sumberbarokah.posparfumrefill.domain.user.SetCashierActiveInput
import com.sumberbarokah.posparfumrefill.domain.user.SetCashierActiveStatusUseCase
import com.sumberbarokah.posparfumrefill.domain.user.UpdateCashierDisplayNameUseCase
import com.sumberbarokah.posparfumrefill.domain.user.UpdateCashierNameInput
import com.sumberbarokah.posparfumrefill.domain.user.UpdateCashierPermissionsInput
import com.sumberbarokah.posparfumrefill.domain.user.UpdateCashierPermissionsUseCase
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class UserManagementDependencies(
    val listCashierAccountsUseCase: ListCashierAccountsUseCase,
    val createCashierAccountUseCase: CreateCashierAccountUseCase,
    val updateCashierDisplayNameUseCase: UpdateCashierDisplayNameUseCase,
    val setCashierActiveStatusUseCase: SetCashierActiveStatusUseCase,
    val resetCashierPinUseCase: ResetCashierPinUseCase,
    val updateCashierPermissionsUseCase: UpdateCashierPermissionsUseCase
)

data class CreateCashierDialogState(
    val displayName: String = "",
    val pin: String = "",
    val confirmPin: String = "",
    val fieldErrors: Map<String, String> = emptyMap()
)

data class RenameCashierDialogState(
    val targetUserId: UserId,
    val displayName: String,
    val fieldError: String? = null
)

data class ToggleCashierActiveDialogState(
    val targetUserId: UserId,
    val displayName: String,
    val targetActive: Boolean
)

data class ResetCashierPinDialogState(
    val targetUserId: UserId,
    val displayName: String,
    val ownerPin: String = "",
    val newPin: String = "",
    val confirmNewPin: String = "",
    val fieldErrors: Map<String, String> = emptyMap()
)

data class CashierPermissionsDialogState(
    val targetUserId: UserId,
    val displayName: String,
    val selectedCodes: Set<String>
)

data class UserManagementUiState(
    val session: SessionContext,
    val cashiers: List<ManagedCashierRecord> = emptyList(),
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val banner: T05Banner? = null,
    val createDialog: CreateCashierDialogState? = null,
    val renameDialog: RenameCashierDialogState? = null,
    val toggleActiveDialog: ToggleCashierActiveDialogState? = null,
    val resetPinDialog: ResetCashierPinDialogState? = null,
    val permissionsDialog: CashierPermissionsDialogState? = null
) {
    val isOwner: Boolean
        get() = session.role == UserRole.OWNER

    val hasOpenDialog: Boolean
        get() = createDialog != null ||
            renameDialog != null ||
            toggleActiveDialog != null ||
            resetPinDialog != null ||
            permissionsDialog != null
}

class UserManagementViewModel(
    private val deps: UserManagementDependencies,
    session: SessionContext,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {

    private val _uiState = MutableStateFlow(UserManagementUiState(session = session))
    val uiState: StateFlow<UserManagementUiState> = _uiState.asStateFlow()

    init {
        if (session.role == UserRole.OWNER) {
            loadCashiers()
        }
    }

    fun clearBanner() = _uiState.update { it.copy(banner = null) }

    fun closeTopDialog(): Boolean {
        val state = _uiState.value
        return when {
            state.resetPinDialog != null -> {
                closeResetPinDialog()
                true
            }
            state.permissionsDialog != null -> {
                closePermissionsDialog()
                true
            }
            state.toggleActiveDialog != null -> {
                closeToggleActiveDialog()
                true
            }
            state.renameDialog != null -> {
                closeRenameDialog()
                true
            }
            state.createDialog != null -> {
                closeCreateDialog()
                true
            }
            else -> false
        }
    }

    fun loadCashiers() {
        val snapshot = _uiState.value
        if (!snapshot.isOwner) {
            emitDenied("Hanya pemilik toko (OWNER) yang dapat melihat dan mengelola akun kasir.")
            return
        }
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                deps.listCashierAccountsUseCase.execute(snapshot.session)
            }
            _uiState.update { prev ->
                when (result) {
                    is DomainResult.Success -> prev.copy(
                        isLoading = false,
                        cashiers = result.data
                    )
                    is DomainResult.Failure -> prev.copy(
                        isLoading = false,
                        banner = T05Banner(result.safeMessage, MessageSeverity.ERROR, result.code)
                    )
                }
            }
        }
    }

    // --- Create Cashier ---

    fun openCreateDialog() {
        if (!_uiState.value.isOwner) {
            emitDenied("Hanya pemilik toko (OWNER) yang dapat membuat akun kasir.")
            return
        }
        _uiState.update { it.copy(createDialog = CreateCashierDialogState(), banner = null) }
    }

    fun updateCreateDialog(transform: (CreateCashierDialogState) -> CreateCashierDialogState) {
        _uiState.update { prev -> prev.copy(createDialog = prev.createDialog?.let(transform)) }
    }

    fun closeCreateDialog() {
        _uiState.update { it.copy(createDialog = null) }
    }

    fun submitCreateCashier() {
        val state = _uiState.value
        val dialog = state.createDialog ?: return
        if (state.isSubmitting) return
        if (!state.isOwner) {
            emitDenied("Hanya pemilik toko (OWNER) yang dapat membuat akun kasir.")
            return
        }

        val errors = linkedMapOf<String, String>()
        val cleanName = dialog.displayName.trim()
        if (cleanName.isEmpty()) {
            errors["display_name"] = "Nama tampilan kasir wajib diisi."
        }
        if (dialog.pin.length < MIN_PIN_LENGTH || dialog.pin.any { !it.isDigit() }) {
            errors["pin"] = "PIN minimal $MIN_PIN_LENGTH digit angka."
        }
        if (dialog.confirmPin != dialog.pin) {
            errors["confirm_pin"] = "Konfirmasi PIN tidak sama dengan PIN kasir."
        }
        if (errors.isNotEmpty()) {
            _uiState.update { it.copy(createDialog = dialog.copy(fieldErrors = errors)) }
            return
        }

        val pinChars = dialog.pin.toCharArray()
        _uiState.update { it.copy(isSubmitting = true, banner = null) }
        viewModelScope.launch {
            val input = CreateCashierInput(displayName = cleanName, pin = pinChars)
            val result = try {
                withContext(ioDispatcher) {
                    deps.createCashierAccountUseCase.execute(state.session, input)
                }
            } finally {
                input.clearSensitive()
                pinChars.fill('\u0000')
            }

            when (result) {
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            createDialog = it.createDialog?.copy(
                                fieldErrors = mapSingleFieldError(result.fieldErrors, result.safeMessage)
                            ),
                            banner = T05Banner(result.safeMessage, MessageSeverity.ERROR, result.code)
                        )
                    }
                }
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            createDialog = null,
                            banner = T05Banner(
                                message = "Akun kasir \"${result.data.user.displayName}\" berhasil dibuat.",
                                severity = MessageSeverity.SUCCESS
                            )
                        )
                    }
                    loadCashiers()
                }
            }
        }
    }

    // --- Rename Cashier ---

    fun openRenameDialog(record: ManagedCashierRecord) {
        if (!_uiState.value.isOwner) {
            emitDenied("Hanya pemilik toko (OWNER) yang dapat mengubah nama kasir.")
            return
        }
        _uiState.update {
            it.copy(
                renameDialog = RenameCashierDialogState(
                    targetUserId = record.user.id,
                    displayName = record.user.displayName
                ),
                banner = null
            )
        }
    }

    fun updateRenameText(value: String) {
        _uiState.update { prev ->
            prev.copy(renameDialog = prev.renameDialog?.copy(displayName = value, fieldError = null))
        }
    }

    fun closeRenameDialog() {
        _uiState.update { it.copy(renameDialog = null) }
    }

    fun submitRenameCashier() {
        val state = _uiState.value
        val dialog = state.renameDialog ?: return
        if (state.isSubmitting) return
        if (!state.isOwner) {
            emitDenied("Hanya pemilik toko (OWNER) yang dapat mengubah nama kasir.")
            return
        }
        val cleanName = dialog.displayName.trim()
        if (cleanName.isEmpty()) {
            _uiState.update {
                it.copy(renameDialog = dialog.copy(fieldError = "Nama tampilan kasir wajib diisi."))
            }
            return
        }

        _uiState.update { it.copy(isSubmitting = true, banner = null) }
        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                deps.updateCashierDisplayNameUseCase.execute(
                    session = state.session,
                    input = UpdateCashierNameInput(
                        targetUserId = dialog.targetUserId,
                        displayName = cleanName
                    )
                )
            }
            when (result) {
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            renameDialog = it.renameDialog?.copy(fieldError = result.safeMessage),
                            banner = T05Banner(result.safeMessage, MessageSeverity.ERROR, result.code)
                        )
                    }
                }
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            renameDialog = null,
                            banner = T05Banner(
                                message = "Nama kasir diperbarui menjadi \"${result.data.user.displayName}\" tanpa mengubah histori.",
                                severity = MessageSeverity.SUCCESS
                            )
                        )
                    }
                    loadCashiers()
                }
            }
        }
    }

    // --- Activate / Deactivate Cashier ---

    fun openToggleActiveDialog(record: ManagedCashierRecord) {
        if (!_uiState.value.isOwner) {
            emitDenied("Hanya pemilik toko (OWNER) yang dapat mengubah status akun kasir.")
            return
        }
        _uiState.update {
            it.copy(
                toggleActiveDialog = ToggleCashierActiveDialogState(
                    targetUserId = record.user.id,
                    displayName = record.user.displayName,
                    targetActive = !record.user.isActive
                ),
                banner = null
            )
        }
    }

    fun closeToggleActiveDialog() {
        _uiState.update { it.copy(toggleActiveDialog = null) }
    }

    fun confirmToggleCashierActive() {
        val state = _uiState.value
        val dialog = state.toggleActiveDialog ?: return
        if (state.isSubmitting) return
        if (!state.isOwner) {
            emitDenied("Hanya pemilik toko (OWNER) yang dapat mengubah status akun kasir.")
            return
        }

        _uiState.update { it.copy(isSubmitting = true, banner = null) }
        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                deps.setCashierActiveStatusUseCase.execute(
                    session = state.session,
                    input = SetCashierActiveInput(
                        targetUserId = dialog.targetUserId,
                        isActive = dialog.targetActive
                    )
                )
            }
            when (result) {
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            toggleActiveDialog = null,
                            banner = T05Banner(result.safeMessage, MessageSeverity.ERROR, result.code)
                        )
                    }
                }
                is DomainResult.Success -> {
                    val msg = if (dialog.targetActive) {
                        "Akun kasir \"${dialog.displayName}\" diaktifkan kembali."
                    } else {
                        "Akun kasir \"${dialog.displayName}\" dinonaktifkan. Histori tetap tersimpan."
                    }
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            toggleActiveDialog = null,
                            banner = T05Banner(msg, MessageSeverity.SUCCESS)
                        )
                    }
                    loadCashiers()
                }
            }
        }
    }

    // --- Reset Cashier PIN (requires OWNER PIN re-authentication) ---

    fun openResetPinDialog(record: ManagedCashierRecord) {
        if (!_uiState.value.isOwner) {
            emitDenied("Hanya pemilik toko (OWNER) yang dapat mereset PIN kasir.")
            return
        }
        _uiState.update {
            it.copy(
                resetPinDialog = ResetCashierPinDialogState(
                    targetUserId = record.user.id,
                    displayName = record.user.displayName
                ),
                banner = null
            )
        }
    }

    fun updateResetPinDialog(transform: (ResetCashierPinDialogState) -> ResetCashierPinDialogState) {
        _uiState.update { prev -> prev.copy(resetPinDialog = prev.resetPinDialog?.let(transform)) }
    }

    fun closeResetPinDialog() {
        _uiState.update { it.copy(resetPinDialog = null) }
    }

    fun submitResetCashierPin() {
        val state = _uiState.value
        val dialog = state.resetPinDialog ?: return
        if (state.isSubmitting) return
        if (!state.isOwner) {
            emitDenied("Hanya pemilik toko (OWNER) yang dapat mereset PIN kasir.")
            return
        }

        val errors = linkedMapOf<String, String>()
        if (dialog.ownerPin.length < MIN_PIN_LENGTH || dialog.ownerPin.any { !it.isDigit() }) {
            errors["owner_pin"] = "PIN pemilik minimal $MIN_PIN_LENGTH digit angka."
        }
        if (dialog.newPin.length < MIN_PIN_LENGTH || dialog.newPin.any { !it.isDigit() }) {
            errors["new_pin"] = "PIN baru kasir minimal $MIN_PIN_LENGTH digit angka."
        }
        if (dialog.confirmNewPin != dialog.newPin) {
            errors["confirm_new_pin"] = "Konfirmasi PIN baru tidak sesuai."
        }
        if (errors.isNotEmpty()) {
            _uiState.update { it.copy(resetPinDialog = dialog.copy(fieldErrors = errors)) }
            return
        }

        val ownerChars = dialog.ownerPin.toCharArray()
        val newChars = dialog.newPin.toCharArray()
        _uiState.update { it.copy(isSubmitting = true, banner = null) }
        viewModelScope.launch {
            val input = ResetCashierPinInput(
                targetUserId = dialog.targetUserId,
                ownerPin = ownerChars,
                newCashierPin = newChars
            )
            val result = try {
                withContext(ioDispatcher) {
                    deps.resetCashierPinUseCase.execute(state.session, input)
                }
            } finally {
                input.clearSensitive()
                ownerChars.fill('\u0000')
                newChars.fill('\u0000')
            }

            when (result) {
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            resetPinDialog = it.resetPinDialog?.copy(
                                ownerPin = "",
                                fieldErrors = mapOf("owner_pin" to result.safeMessage)
                            ),
                            banner = T05Banner(result.safeMessage, MessageSeverity.ERROR, result.code)
                        )
                    }
                }
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            resetPinDialog = null,
                            banner = T05Banner(
                                message = "PIN kasir \"${dialog.displayName}\" berhasil direset dan status kunci dibuka.",
                                severity = MessageSeverity.SUCCESS
                            )
                        )
                    }
                    loadCashiers()
                }
            }
        }
    }

    // --- Permission Overrides ---

    fun openPermissionsDialog(record: ManagedCashierRecord) {
        if (!_uiState.value.isOwner) {
            emitDenied("Hanya pemilik toko (OWNER) yang dapat mengatur hak akses kasir.")
            return
        }
        _uiState.update {
            it.copy(
                permissionsDialog = CashierPermissionsDialogState(
                    targetUserId = record.user.id,
                    displayName = record.user.displayName,
                    selectedCodes = record.allowedPermissions
                ),
                banner = null
            )
        }
    }

    fun togglePermissionCode(code: String, enabled: Boolean) {
        _uiState.update { prev ->
            val current = prev.permissionsDialog ?: return@update prev
            val updated = if (enabled) {
                current.selectedCodes + code
            } else {
                current.selectedCodes - code
            }
            prev.copy(permissionsDialog = current.copy(selectedCodes = updated))
        }
    }

    fun closePermissionsDialog() {
        _uiState.update { it.copy(permissionsDialog = null) }
    }

    fun submitPermissions() {
        val state = _uiState.value
        val dialog = state.permissionsDialog ?: return
        if (state.isSubmitting) return
        if (!state.isOwner) {
            emitDenied("Hanya pemilik toko (OWNER) yang dapat mengatur hak akses kasir.")
            return
        }

        _uiState.update { it.copy(isSubmitting = true, banner = null) }
        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                deps.updateCashierPermissionsUseCase.execute(
                    session = state.session,
                    input = UpdateCashierPermissionsInput(
                        targetUserId = dialog.targetUserId,
                        allowedPermissions = dialog.selectedCodes
                    )
                )
            }
            when (result) {
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            banner = T05Banner(result.safeMessage, MessageSeverity.ERROR, result.code)
                        )
                    }
                }
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            permissionsDialog = null,
                            banner = T05Banner(
                                message = "Hak akses untuk \"${dialog.displayName}\" tersimpan (${result.data.allowedCount}/${result.data.totalGrantablePermissions} izin aktif).",
                                severity = MessageSeverity.SUCCESS
                            )
                        )
                    }
                    loadCashiers()
                }
            }
        }
    }

    private fun emitDenied(message: String) {
        _uiState.update {
            it.copy(
                banner = T05Banner(
                    message = message,
                    severity = MessageSeverity.ERROR,
                    errorCode = ErrorCode.PERMISSION_DENIED
                )
            )
        }
    }

    private fun mapSingleFieldError(
        errors: Map<String, *>,
        fallback: String
    ): Map<String, String> =
        if (errors.isEmpty()) emptyMap() else errors.keys.associateWith { fallback }

    class Factory(
        private val deps: UserManagementDependencies,
        private val session: SessionContext
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(UserManagementViewModel::class.java))
            return UserManagementViewModel(deps = deps, session = session) as T
        }
    }

    companion object {
        private const val MIN_PIN_LENGTH = 6
    }
}
