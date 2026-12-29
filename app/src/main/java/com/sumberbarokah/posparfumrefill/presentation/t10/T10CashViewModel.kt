package com.sumberbarokah.posparfumrefill.presentation.t10

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sumberbarokah.posparfumrefill.domain.cash.CashMovementCategory
import com.sumberbarokah.posparfumrefill.domain.cash.CashMovementDirection
import com.sumberbarokah.posparfumrefill.domain.cash.CashSessionSummary
import com.sumberbarokah.posparfumrefill.domain.cash.CloseCashSessionInput
import com.sumberbarokah.posparfumrefill.domain.cash.OpenCashSessionInput
import com.sumberbarokah.posparfumrefill.domain.cash.RecordCashMovementInput
import com.sumberbarokah.posparfumrefill.domain.cash.RecordOwnerCashCorrectionInput
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

class T10CashViewModel(
    private val deps: T10Dependencies,
    private val session: SessionContext,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        T10CashUiState(
            session = session,
            openingIdempotencyKey = idGenerator()
        )
    )
    val uiState: StateFlow<T10CashUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private val submitInFlight = AtomicBoolean(false)

    init {
        loadAll()
    }

    fun loadAll(selectSessionId: String? = null) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            fetchAndApply(selectSessionId = selectSessionId)
        }
    }

    private suspend fun fetchAndApply(selectSessionId: String? = null): String? {
        val activeRes = deps.getActiveCashSessionUseCase.execute(session)
        val historyRes = deps.listCashSessionsUseCase.execute(session, limit = 50)

        return when {
            activeRes is DomainResult.Failure -> {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        banner = T10Banner(activeRes.safeMessage, MessageSeverity.ERROR)
                    )
                }
                activeRes.safeMessage
            }
            historyRes is DomainResult.Failure -> {
                val activeData = (activeRes as? DomainResult.Success)?.data
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        activeState = activeData ?: it.activeState,
                        banner = T10Banner(historyRes.safeMessage, MessageSeverity.ERROR)
                    )
                }
                historyRes.safeMessage
            }
            activeRes is DomainResult.Success && historyRes is DomainResult.Success -> {
                val activeData = activeRes.data
                val history = historyRes.data
                val desiredId = selectSessionId ?: _uiState.value.selectedSummary?.session?.id
                val selected = when {
                    desiredId != null -> history.firstOrNull { it.session.id == desiredId }
                        ?: activeData.ownActiveSession?.takeIf { it.session.id == desiredId }
                    else -> activeData.ownActiveSession ?: history.firstOrNull()
                }
                _uiState.update { current ->
                    current.copy(
                        isLoading = false,
                        activeState = activeData,
                        sessionHistory = history,
                        selectedSummary = selected ?: activeData.ownActiveSession ?: history.firstOrNull()
                    )
                }
                null
            }
            else -> {
                _uiState.update { it.copy(isLoading = false) }
                null
            }
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(banner = null) }
    }

    fun selectSession(cashSessionId: String) {
        viewModelScope.launch {
            when (val res = deps.getCashSessionSummaryUseCase.execute(session, cashSessionId)) {
                is DomainResult.Success -> {
                    _uiState.update { current ->
                        current.copy(
                            selectedSummary = res.data,
                            sessionHistory = current.sessionHistory.map {
                                if (it.session.id == res.data.session.id) res.data else it
                            }
                        )
                    }
                }
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(banner = T10Banner(res.safeMessage, MessageSeverity.ERROR))
                    }
                }
            }
        }
    }

    fun updateOpeningCashRaw(raw: String) {
        val digits = raw.filter(Char::isDigit).take(12)
        _uiState.update {
            it.copy(
                openingCashRaw = digits,
                openingIdempotencyKey = idGenerator(),
                banner = null
            )
        }
    }

    fun submitOpenCashSession() {
        val current = _uiState.value
        if (current.isSubmitting) return

        val amount = current.openingCashRaw.trim().ifEmpty { "0" }.toLongOrNull()
        if (amount == null || amount < 0L) {
            _uiState.update {
                it.copy(banner = T10Banner("Masukkan nominal kas awal bulat (>= 0).", MessageSeverity.ERROR))
            }
            return
        }
        val idemKey = current.openingIdempotencyKey ?: idGenerator().also { key ->
            _uiState.update { it.copy(openingIdempotencyKey = key) }
        }

        if (!submitInFlight.compareAndSet(false, true)) return
        _uiState.update { it.copy(isSubmitting = true, banner = null) }
        viewModelScope.launch {
            try {
                when (val res = deps.openCashSessionUseCase.execute(
                    session = session,
                    input = OpenCashSessionInput(
                        openingCash = Rupiah(amount),
                        idempotencyKey = idemKey
                    )
                )) {
                    is DomainResult.Success -> {
                        loadJob?.cancel()
                        val refreshError = fetchAndApply(selectSessionId = res.data.id)
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                openingCashRaw = "0",
                                openingIdempotencyKey = idGenerator(),
                                banner = if (refreshError == null) {
                                    T10Banner("Sesi kas dibuka. Kas awal tercatat.", MessageSeverity.SUCCESS)
                                } else {
                                    T10Banner(
                                        "Sesi kas dibuka, tetapi data terbaru belum tersinkron. Tampilan akan diperbarui otomatis.",
                                        MessageSeverity.WARNING
                                    )
                                }
                            )
                        }
                    }
                    is DomainResult.Failure -> {
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                banner = T10Banner(res.safeMessage, MessageSeverity.ERROR)
                            )
                        }
                    }
                }
            } finally {
                submitInFlight.set(false)
                _uiState.update { if (it.isSubmitting) it.copy(isSubmitting = false) else it }
            }
        }
    }

    fun openMovementDialog(direction: CashMovementDirection = CashMovementDirection.OUT) {
        if (_uiState.value.ownActiveSummary == null) return
        val defaultCategory = if (direction == CashMovementDirection.IN) {
            CashMovementCategory.ADDITIONAL_CAPITAL
        } else {
            CashMovementCategory.OPERATIONAL_EXPENSE
        }
        _uiState.update {
            it.copy(
                showMovementDialog = true,
                movementForm = CashMovementFormState(
                    direction = direction,
                    category = defaultCategory,
                    idempotencyKey = idGenerator()
                )
            )
        }
    }

    fun closeMovementDialog() {
        if (_uiState.value.isSubmitting) return
        _uiState.update { it.copy(showMovementDialog = false) }
    }

    fun updateMovementDirection(direction: CashMovementDirection) {
        _uiState.update { current ->
            val nextCategory = if (direction == CashMovementDirection.IN) {
                if (current.movementForm.category.defaultDirection == CashMovementDirection.IN) {
                    current.movementForm.category
                } else {
                    CashMovementCategory.ADDITIONAL_CAPITAL
                }
            } else {
                if (current.movementForm.category.defaultDirection == CashMovementDirection.OUT) {
                    current.movementForm.category
                } else {
                    CashMovementCategory.OPERATIONAL_EXPENSE
                }
            }
            current.copy(
                movementForm = current.movementForm.copy(
                    direction = direction,
                    category = nextCategory,
                    idempotencyKey = idGenerator(),
                    errorMessage = null
                )
            )
        }
    }

    fun updateMovementCategory(category: CashMovementCategory) {
        _uiState.update { current ->
            current.copy(
                movementForm = current.movementForm.copy(
                    category = category,
                    idempotencyKey = idGenerator(),
                    errorMessage = null
                )
            )
        }
    }

    fun updateMovementAmountRaw(raw: String) {
        val digits = raw.filter(Char::isDigit).take(12)
        _uiState.update { current ->
            current.copy(
                movementForm = current.movementForm.copy(
                    amountRaw = digits,
                    idempotencyKey = idGenerator(),
                    errorMessage = null
                )
            )
        }
    }

    fun updateMovementReason(raw: String) {
        _uiState.update { current ->
            current.copy(
                movementForm = current.movementForm.copy(
                    reason = raw.take(160),
                    idempotencyKey = idGenerator(),
                    errorMessage = null
                )
            )
        }
    }

    fun submitCashMovement() {
        val current = _uiState.value
        if (current.isSubmitting) return
        val activeSession = current.ownActiveSummary?.session ?: return
        val form = current.movementForm

        if (form.parsedAmount <= 0L) {
            _uiState.update {
                it.copy(movementForm = form.copy(errorMessage = "Nominal pergerakan kas harus lebih dari 0."))
            }
            return
        }
        if (form.reason.trim().isEmpty()) {
            _uiState.update {
                it.copy(movementForm = form.copy(errorMessage = "Alasan pergerakan kas wajib diisi."))
            }
            return
        }

        if (!submitInFlight.compareAndSet(false, true)) return
        _uiState.update {
            it.copy(
                isSubmitting = true,
                movementForm = form.copy(errorMessage = null)
            )
        }
        viewModelScope.launch {
            try {
                when (val res = deps.recordCashMovementUseCase.execute(
                    session = session,
                    input = RecordCashMovementInput(
                        cashSessionId = activeSession.id,
                        direction = form.direction,
                        category = form.category,
                        amount = Rupiah(form.parsedAmount),
                        reason = form.reason,
                        idempotencyKey = form.idempotencyKey.ifBlank { idGenerator() }
                    )
                )) {
                    is DomainResult.Success -> {
                        loadJob?.cancel()
                        val refreshError = fetchAndApply(selectSessionId = activeSession.id)
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                showMovementDialog = false,
                                banner = if (refreshError == null) {
                                    T10Banner(
                                        "Pergerakan kas ${res.data.direction.name} (${res.data.category.labelId}) berhasil dicatat.",
                                        MessageSeverity.SUCCESS
                                    )
                                } else {
                                    T10Banner(
                                        "Pergerakan kas tersimpan, tetapi data terbaru belum tersinkron. Tampilan akan diperbarui otomatis.",
                                        MessageSeverity.WARNING
                                    )
                                }
                            )
                        }
                    }
                    is DomainResult.Failure -> {
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                movementForm = it.movementForm.copy(errorMessage = res.safeMessage)
                            )
                        }
                    }
                }
            } finally {
                submitInFlight.set(false)
                _uiState.update { if (it.isSubmitting) it.copy(isSubmitting = false) else it }
            }
        }
    }

    fun openCloseSessionDialog() {
        val summary = _uiState.value.ownActiveSummary ?: return
        _uiState.update {
            it.copy(
                showCloseDialog = true,
                closeForm = CloseCashSessionFormState(
                    cashSessionId = summary.session.id,
                    expectedCashAmount = summary.expectedCash.amount,
                    physicalCashRaw = summary.expectedCash.amount.coerceAtLeast(0L).toString(),
                    varianceReason = "",
                    idempotencyKey = idGenerator()
                )
            )
        }
    }

    fun closeCloseSessionDialog() {
        if (_uiState.value.isSubmitting) return
        _uiState.update { it.copy(showCloseDialog = false) }
    }

    fun updateClosePhysicalCashRaw(raw: String) {
        val digits = raw.filter(Char::isDigit).take(12)
        _uiState.update { current ->
            current.copy(
                closeForm = current.closeForm.copy(
                    physicalCashRaw = digits,
                    idempotencyKey = idGenerator(),
                    errorMessage = null
                )
            )
        }
    }

    fun updateCloseVarianceReason(raw: String) {
        _uiState.update { current ->
            current.copy(
                closeForm = current.closeForm.copy(
                    varianceReason = raw.take(200),
                    idempotencyKey = idGenerator(),
                    errorMessage = null
                )
            )
        }
    }

    fun submitCloseCashSession() {
        val current = _uiState.value
        if (current.isSubmitting) return
        val form = current.closeForm
        val physicalCash = form.parsedPhysicalCash
        if (physicalCash == null || physicalCash < 0L) {
            _uiState.update {
                it.copy(closeForm = form.copy(errorMessage = "Masukkan nominal kas fisik aktual (>= 0)."))
            }
            return
        }
        val variance = physicalCash - form.expectedCashAmount
        if (variance != 0L && form.varianceReason.trim().isEmpty()) {
            _uiState.update {
                it.copy(
                    closeForm = form.copy(
                        errorMessage = "Alasan selisih wajib diisi karena kas fisik berbeda dengan kas ekspektasi."
                    )
                )
            }
            return
        }

        if (!submitInFlight.compareAndSet(false, true)) return
        _uiState.update {
            it.copy(
                isSubmitting = true,
                closeForm = form.copy(errorMessage = null)
            )
        }
        viewModelScope.launch {
            try {
                when (val res = deps.closeCashSessionUseCase.execute(
                    session = session,
                    input = CloseCashSessionInput(
                        cashSessionId = form.cashSessionId,
                        physicalCash = Rupiah(physicalCash),
                        varianceReason = form.varianceReason.trim().ifEmpty { null },
                        idempotencyKey = form.idempotencyKey.ifBlank { idGenerator() }
                    )
                )) {
                    is DomainResult.Success -> {
                        _uiState.update { it.copy(selectedSummary = res.data) }
                        loadJob?.cancel()
                        val refreshError = fetchAndApply(selectSessionId = res.data.session.id)
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                showCloseDialog = false,
                                banner = if (refreshError == null) {
                                    T10Banner(
                                        "Sesi kas ditutup. Status sekarang CLOSED dan tidak dapat diubah.",
                                        MessageSeverity.SUCCESS
                                    )
                                } else {
                                    T10Banner(
                                        "Sesi kas ditutup, tetapi riwayat belum tersinkron. Tampilan akan diperbarui otomatis.",
                                        MessageSeverity.WARNING
                                    )
                                }
                            )
                        }
                    }
                    is DomainResult.Failure -> {
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                closeForm = it.closeForm.copy(errorMessage = res.safeMessage)
                            )
                        }
                    }
                }
            } finally {
                submitInFlight.set(false)
                _uiState.update { if (it.isSubmitting) it.copy(isSubmitting = false) else it }
            }
        }
    }

    fun openOwnerCorrectionDialog(summary: CashSessionSummary) {
        if (!_uiState.value.canOwnerCorrect) return
        val currentPhysical = summary.effectivePhysicalCash?.amount ?: 0L
        val expected = summary.expectedCash.amount
        _uiState.update {
            it.copy(
                showOwnerCorrectionDialog = true,
                ownerCorrectionForm = OwnerCorrectionFormState(
                    cashSessionId = summary.session.id,
                    currentPhysicalCash = currentPhysical,
                    expectedCashAmount = expected,
                    correctedPhysicalCashRaw = currentPhysical.toString(),
                    reason = "",
                    idempotencyKey = idGenerator()
                )
            )
        }
    }

    fun closeOwnerCorrectionDialog() {
        if (_uiState.value.isSubmitting) return
        _uiState.update { it.copy(showOwnerCorrectionDialog = false) }
    }

    fun updateOwnerCorrectionPhysicalRaw(raw: String) {
        val digits = raw.filter(Char::isDigit).take(12)
        _uiState.update { current ->
            current.copy(
                ownerCorrectionForm = current.ownerCorrectionForm.copy(
                    correctedPhysicalCashRaw = digits,
                    idempotencyKey = idGenerator(),
                    errorMessage = null
                )
            )
        }
    }

    fun updateOwnerCorrectionReason(raw: String) {
        _uiState.update { current ->
            current.copy(
                ownerCorrectionForm = current.ownerCorrectionForm.copy(
                    reason = raw.take(200),
                    idempotencyKey = idGenerator(),
                    errorMessage = null
                )
            )
        }
    }

    fun submitOwnerCashCorrection() {
        val current = _uiState.value
        if (current.isSubmitting) return
        val form = current.ownerCorrectionForm
        val correctedPhysical = form.parsedCorrectedPhysicalCash
        if (correctedPhysical == null || correctedPhysical < 0L) {
            _uiState.update {
                it.copy(ownerCorrectionForm = form.copy(errorMessage = "Masukkan nominal kas fisik koreksi (>= 0)."))
            }
            return
        }
        if (form.reason.trim().isEmpty()) {
            _uiState.update {
                it.copy(ownerCorrectionForm = form.copy(errorMessage = "Alasan koreksi pemilik wajib diisi."))
            }
            return
        }

        if (!submitInFlight.compareAndSet(false, true)) return
        _uiState.update {
            it.copy(
                isSubmitting = true,
                ownerCorrectionForm = form.copy(errorMessage = null)
            )
        }
        viewModelScope.launch {
            try {
                when (val res = deps.recordOwnerCashCorrectionUseCase.execute(
                    session = session,
                    input = RecordOwnerCashCorrectionInput(
                        cashSessionId = form.cashSessionId,
                        correctedPhysicalCash = Rupiah(correctedPhysical),
                        reason = form.reason,
                        idempotencyKey = form.idempotencyKey.ifBlank { idGenerator() }
                    )
                )) {
                    is DomainResult.Success -> {
                        loadJob?.cancel()
                        val refreshError = fetchAndApply(selectSessionId = res.data.cashSessionId)
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                showOwnerCorrectionDialog = false,
                                banner = if (refreshError == null) {
                                    T10Banner(
                                        "Koreksi pemilik tercatat pada audit trail tanpa mengubah riwayat sesi tertutup.",
                                        MessageSeverity.SUCCESS
                                    )
                                } else {
                                    T10Banner(
                                        "Koreksi pemilik tersimpan, tetapi riwayat belum tersinkron. Tampilan akan diperbarui otomatis.",
                                        MessageSeverity.WARNING
                                    )
                                }
                            )
                        }
                    }
                    is DomainResult.Failure -> {
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                ownerCorrectionForm = it.ownerCorrectionForm.copy(errorMessage = res.safeMessage)
                            )
                        }
                    }
                }
            } finally {
                submitInFlight.set(false)
                _uiState.update { if (it.isSubmitting) it.copy(isSubmitting = false) else it }
            }
        }
    }

    fun closeTopDialog() {
        when {
            _uiState.value.showOwnerCorrectionDialog -> closeOwnerCorrectionDialog()
            _uiState.value.showCloseDialog -> closeCloseSessionDialog()
            _uiState.value.showMovementDialog -> closeMovementDialog()
        }
    }

    class Factory(
        private val deps: T10Dependencies,
        private val session: SessionContext
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(T10CashViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            return T10CashViewModel(deps, session) as T
        }
    }
}
