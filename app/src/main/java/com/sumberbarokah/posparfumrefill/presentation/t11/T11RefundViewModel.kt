package com.sumberbarokah.posparfumrefill.presentation.t11

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sumberbarokah.posparfumrefill.domain.checkout.SaleTransactionStatus
import com.sumberbarokah.posparfumrefill.domain.history.HistoryPeriodBoundary
import com.sumberbarokah.posparfumrefill.domain.history.HistoryPeriodPreset
import com.sumberbarokah.posparfumrefill.domain.history.TransactionHistoryFilter
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentMethod
import com.sumberbarokah.posparfumrefill.domain.refund.CreateRefundInput
import com.sumberbarokah.posparfumrefill.domain.refund.RefundCalculator
import com.sumberbarokah.posparfumrefill.domain.refund.RefundLineInput
import com.sumberbarokah.posparfumrefill.domain.refund.RefundMode
import com.sumberbarokah.posparfumrefill.domain.refund.RefundPaymentInput
import com.sumberbarokah.posparfumrefill.domain.refund.SaleTransactionListItem
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import java.time.ZoneId
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class T11RefundViewModel(
    private val deps: T11Dependencies,
    private val session: SessionContext,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) : ViewModel() {

    private val _uiState = MutableStateFlow(T11RefundUiState(session = session))
    val uiState: StateFlow<T11RefundUiState> = _uiState.asStateFlow()

    init {
        loadTransactions()
    }

    fun clearBanner() {
        _uiState.update { it.copy(banner = null) }
    }

    private var pendingReloadAfterInFlight: Boolean = false

    fun loadTransactions(forceRefresh: Boolean = false) {
        if (_uiState.value.isLoadingList && !forceRefresh) {
            pendingReloadAfterInFlight = true
            return
        }
        val filterSnapshot = _uiState.value
        _uiState.update { it.copy(isLoadingList = true) }
        viewModelScope.launch {
            val searchUseCase = deps.searchTransactionHistoryUseCase
            if (searchUseCase != null) {
                val filter = TransactionHistoryFilter(
                    query = filterSnapshot.searchQuery,
                    statuses = filterSnapshot.selectedStatusFilter?.let { setOf(it) } ?: emptySet(),
                    paymentMethods = filterSnapshot.selectedPaymentFilter?.let { setOf(it) } ?: emptySet(),
                    startEpochMillis = filterSnapshot.appliedStartEpochMillis,
                    endEpochMillis = filterSnapshot.appliedEndEpochMillis,
                    zoneId = ZoneId.systemDefault().id,
                    limit = 200
                )
                when (val res = withContext(ioDispatcher) { searchUseCase.execute(session, filter) }) {
                    is DomainResult.Success -> _uiState.update {
                        it.copy(
                            isLoadingList = false,
                            transactions = res.data.items,
                            totalMatchedCount = res.data.totalMatchedCount
                        )
                    }
                    is DomainResult.Failure -> _uiState.update {
                        it.copy(
                            isLoadingList = false,
                            banner = T11Banner(res.safeMessage, MessageSeverity.ERROR)
                        )
                    }
                }
            } else {
                val res = withContext(ioDispatcher) {
                    deps.listSaleTransactionsUseCase.execute(session, limit = 200)
                }
                when (res) {
                    is DomainResult.Success -> {
                        val filtered = filterInMemory(res.data, filterSnapshot)
                        _uiState.update {
                            it.copy(
                                isLoadingList = false,
                                transactions = filtered,
                                totalMatchedCount = filtered.size
                            )
                        }
                    }
                    is DomainResult.Failure -> _uiState.update {
                        it.copy(
                            isLoadingList = false,
                            banner = T11Banner(res.safeMessage, MessageSeverity.ERROR)
                        )
                    }
                }
            }
            if (pendingReloadAfterInFlight) {
                pendingReloadAfterInFlight = false
                loadTransactions()
            }
        }
    }

    fun updateHistorySearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        loadTransactions(forceRefresh = true)
    }

    fun selectHistoryStatusFilter(status: SaleTransactionStatus?) {
        _uiState.update { state ->
            val next = if (state.selectedStatusFilter == status) null else status
            state.copy(selectedStatusFilter = next)
        }
        loadTransactions(forceRefresh = true)
    }

    fun selectHistoryPaymentFilter(method: PaymentMethod?) {
        _uiState.update { state ->
            val next = if (state.selectedPaymentFilter == method) null else method
            state.copy(selectedPaymentFilter = next)
        }
        loadTransactions(forceRefresh = true)
    }

    fun selectHistoryPeriodPreset(preset: HistoryPeriodPreset) {
        if (preset == HistoryPeriodPreset.CUSTOM) {
            _uiState.update { state ->
                val (defaultStart, defaultEnd) = HistoryPeriodBoundary.defaultCustomIsoDates(
                    deps.clockProvider.nowEpochMillis()
                )
                state.copy(
                    selectedPeriodPreset = HistoryPeriodPreset.CUSTOM,
                    customStartDateIso = state.customStartDateIso.ifBlank { defaultStart },
                    customEndDateIso = state.customEndDateIso.ifBlank { defaultEnd },
                    banner = null
                )
            }
            return
        }
        val (startMillis, endMillis) = HistoryPeriodBoundary.resolvePresetRange(
            preset = preset,
            nowEpochMillis = deps.clockProvider.nowEpochMillis()
        )
        _uiState.update {
            it.copy(
                selectedPeriodPreset = preset,
                appliedStartEpochMillis = startMillis,
                appliedEndEpochMillis = endMillis,
                banner = null
            )
        }
        loadTransactions(forceRefresh = true)
    }

    fun updateHistoryCustomDates(startIso: String, endIso: String) {
        _uiState.update {
            it.copy(
                customStartDateIso = startIso,
                customEndDateIso = endIso,
                banner = null
            )
        }
    }

    fun applyHistoryCustomDateRange() {
        val state = _uiState.value
        val parsed = HistoryPeriodBoundary.parseCustomDateRange(
            startDateIso = state.customStartDateIso,
            endDateIso = state.customEndDateIso
        )
        when (parsed) {
            is DomainResult.Failure -> {
                _uiState.update { it.copy(banner = T11Banner(parsed.safeMessage, MessageSeverity.WARNING)) }
            }
            is DomainResult.Success -> {
                val (startMillis, endMillis) = parsed.data
                _uiState.update {
                    it.copy(
                        selectedPeriodPreset = HistoryPeriodPreset.CUSTOM,
                        appliedStartEpochMillis = startMillis,
                        appliedEndEpochMillis = endMillis,
                        banner = null
                    )
                }
                loadTransactions(forceRefresh = true)
            }
        }
    }

    fun clearHistoryFilters() {
        _uiState.update {
            it.copy(
                searchQuery = "",
                selectedStatusFilter = null,
                selectedPaymentFilter = null,
                selectedPeriodPreset = HistoryPeriodPreset.ALL,
                appliedStartEpochMillis = null,
                appliedEndEpochMillis = null,
                banner = null
            )
        }
        loadTransactions(forceRefresh = true)
    }

    private fun filterInMemory(
        items: List<SaleTransactionListItem>,
        state: T11RefundUiState
    ): List<SaleTransactionListItem> {
        val queryNorm = state.searchQuery.trim().lowercase()
        val start = state.appliedStartEpochMillis
        val end = state.appliedEndEpochMillis
        return items.filter { item ->
            val matchesQuery = queryNorm.isEmpty() ||
                item.transactionNumber.lowercase().contains(queryNorm) ||
                item.cashierNameSnapshot.lowercase().contains(queryNorm) ||
                (item.customerNameSnapshot?.lowercase()?.contains(queryNorm) == true)
            val matchesStatus = state.selectedStatusFilter == null || item.status == state.selectedStatusFilter
            val matchesPay = state.selectedPaymentFilter == null || state.selectedPaymentFilter in item.paymentMethods
            val matchesStart = start == null || item.settledAtEpochMillis >= start
            val matchesEnd = end == null || item.settledAtEpochMillis <= end
            matchesQuery && matchesStatus && matchesPay && matchesStart && matchesEnd
        }
    }

    fun openTransactionDetail(transactionId: String) {
        _uiState.update { it.copy(isLoadingDetail = true, banner = null) }
        viewModelScope.launch {
            val res = withContext(ioDispatcher) {
                deps.getRefundableTransactionDetailUseCase.execute(session, transactionId)
            }
            when (res) {
                is DomainResult.Success -> _uiState.update {
                    it.copy(isLoadingDetail = false, selectedDetail = res.data)
                }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(
                        isLoadingDetail = false,
                        banner = T11Banner(res.safeMessage, MessageSeverity.ERROR)
                    )
                }
            }
        }
    }

    fun closeTransactionDetail() {
        _uiState.update { it.copy(selectedDetail = null, refundForm = null) }
    }

    fun openRefundDialog() {
        val current = _uiState.value
        val detail = current.selectedDetail ?: return
        if (!current.canCreateRefund) {
            _uiState.update {
                it.copy(
                    banner = T11Banner(
                        "Hanya Pemilik Toko (OWNER) yang dapat memproses refund.",
                        MessageSeverity.ERROR
                    )
                )
            }
            return
        }
        if (!detail.canCreateRefund) {
            _uiState.update {
                it.copy(
                    banner = T11Banner(
                        "Transaksi ini tidak memiliki sisa item/nilai yang dapat direfund.",
                        MessageSeverity.WARNING
                    )
                )
            }
            return
        }

        val initialLines = detail.lines
            .filter { it.remainingRefundableQuantity > 0 }
            .map { line ->
                T11RefundLineDraft(
                    saleLineId = line.saleLineId,
                    itemNameSnapshot = line.itemNameSnapshot,
                    itemType = line.itemType,
                    remainingQuantity = line.remainingRefundableQuantity,
                    remainingDiscountSnapshot = line.remainingDiscountSnapshot.amount,
                    remainingAmountSnapshot = line.remainingRefundableAmount.amount,
                    isPhysicalReturnable = line.isPhysicalReturnable,
                    selected = true,
                    refundQuantity = line.remainingRefundableQuantity,
                    restockApproved = false,
                    restockQuantity = 0
                )
            }
        val initialTotal = initialLines.sumOf { it.previewRefundAmount }
        val defaultMethod = detail.originalPayments.firstOrNull()?.method ?: PaymentMethod.CASH

        viewModelScope.launch {
            val openSessions = when (
                val res = withContext(ioDispatcher) {
                    deps.listOpenCashSessionsForRefundUseCase.execute(session)
                }
            ) {
                is DomainResult.Success -> res.data
                is DomainResult.Failure -> emptyList()
            }
            _uiState.update {
                it.copy(
                    refundForm = T11RefundFormState(
                        transactionId = detail.transactionId,
                        transactionNumber = detail.transactionNumber,
                        remainingTransactionCap = detail.remainingRefundableAmount.amount,
                        mode = RefundMode.FULL,
                        lines = initialLines,
                        payments = listOf(
                            T11RefundPaymentDraft(
                                rowId = idGenerator(),
                                method = defaultMethod,
                                amountRaw = initialTotal.toString()
                            )
                        ),
                        openCashSessions = openSessions,
                        selectedCashSessionId = if (openSessions.size == 1) openSessions.first().sessionId else null,
                        reason = "",
                        idempotencyKey = "rfd-${idGenerator()}"
                    ),
                    lastCompletedRefund = null
                )
            }
        }
    }

    fun dismissRefundDialog() {
        if (_uiState.value.isSubmitting) return
        _uiState.update { it.copy(refundForm = null) }
    }

    fun selectRefundMode(mode: RefundMode) {
        _uiState.update { state ->
            val form = state.refundForm ?: return@update state
            val updatedLines = if (mode == RefundMode.FULL) {
                form.lines.map { line ->
                    line.copy(
                        selected = true,
                        refundQuantity = line.remainingQuantity,
                        restockQuantity = if (line.restockApproved) {
                            line.restockQuantity.coerceIn(1, line.remainingQuantity)
                        } else {
                            0
                        }
                    )
                }
            } else {
                form.lines
            }
            val synced = syncSinglePaymentAmountIfOnlyOne(form.copy(mode = mode, lines = updatedLines))
            state.copy(refundForm = synced.copy(showConfirmationStep = false, validationError = null))
        }
    }

    fun toggleLineSelected(saleLineId: String, selected: Boolean) {
        _uiState.update { state ->
            val form = state.refundForm ?: return@update state
            if (form.mode == RefundMode.FULL) return@update state
            val updatedLines = form.lines.map { line ->
                if (line.saleLineId != saleLineId) line
                else line.copy(
                    selected = selected,
                    refundQuantity = if (selected) line.refundQuantity.coerceIn(1, line.remainingQuantity) else line.refundQuantity,
                    restockApproved = if (selected) line.restockApproved else false,
                    restockQuantity = if (selected && line.restockApproved) {
                        line.restockQuantity.coerceIn(1, line.refundQuantity.coerceIn(1, line.remainingQuantity))
                    } else 0
                )
            }
            val synced = syncSinglePaymentAmountIfOnlyOne(form.copy(lines = updatedLines))
            state.copy(refundForm = synced.copy(showConfirmationStep = false, validationError = null))
        }
    }

    fun updateLineQuantity(saleLineId: String, newQty: Int) {
        _uiState.update { state ->
            val form = state.refundForm ?: return@update state
            if (form.mode == RefundMode.FULL) return@update state
            val updatedLines = form.lines.map { line ->
                if (line.saleLineId != saleLineId) line
                else {
                    val clamped = newQty.coerceIn(1, line.remainingQuantity)
                    line.copy(
                        selected = true,
                        refundQuantity = clamped,
                        restockQuantity = if (line.restockApproved) {
                            line.restockQuantity.coerceIn(1, clamped)
                        } else 0
                    )
                }
            }
            val synced = syncSinglePaymentAmountIfOnlyOne(form.copy(lines = updatedLines))
            state.copy(refundForm = synced.copy(showConfirmationStep = false, validationError = null))
        }
    }

    fun toggleLineRestock(saleLineId: String, approved: Boolean) {
        _uiState.update { state ->
            val form = state.refundForm ?: return@update state
            val updatedLines = form.lines.map { line ->
                if (line.saleLineId != saleLineId || !line.isPhysicalReturnable) line
                else line.copy(
                    restockApproved = approved,
                    restockQuantity = if (approved) line.refundQuantity.coerceIn(1, line.remainingQuantity) else 0
                )
            }
            state.copy(refundForm = form.copy(lines = updatedLines, showConfirmationStep = false, validationError = null))
        }
    }

    fun updateLineRestockQuantity(saleLineId: String, newQty: Int) {
        _uiState.update { state ->
            val form = state.refundForm ?: return@update state
            val updatedLines = form.lines.map { line ->
                if (line.saleLineId != saleLineId || !line.isPhysicalReturnable || !line.restockApproved) line
                else line.copy(restockQuantity = newQty.coerceIn(1, line.refundQuantity.coerceAtLeast(1)))
            }
            state.copy(refundForm = form.copy(lines = updatedLines, showConfirmationStep = false, validationError = null))
        }
    }

    fun updateReason(reason: String) {
        _uiState.update { state ->
            val form = state.refundForm ?: return@update state
            state.copy(refundForm = form.copy(reason = reason, validationError = null))
        }
    }

    fun selectCashSession(sessionId: String) {
        _uiState.update { state ->
            val form = state.refundForm ?: return@update state
            state.copy(refundForm = form.copy(selectedCashSessionId = sessionId, validationError = null))
        }
    }

    fun addPaymentRow() {
        _uiState.update { state ->
            val form = state.refundForm ?: return@update state
            val remaining = form.paymentDifference.coerceAtLeast(0L)
            val usedMethods = form.payments.map { it.method }.toSet()
            val nextMethod = PaymentMethod.entries.firstOrNull { it !in usedMethods } ?: PaymentMethod.TRANSFER
            state.copy(
                refundForm = form.copy(
                    payments = form.payments + T11RefundPaymentDraft(
                        rowId = idGenerator(),
                        method = nextMethod,
                        amountRaw = if (remaining > 0L) remaining.toString() else ""
                    ),
                    showConfirmationStep = false,
                    validationError = null
                )
            )
        }
    }

    fun removePaymentRow(rowId: String) {
        _uiState.update { state ->
            val form = state.refundForm ?: return@update state
            if (form.payments.size <= 1) return@update state
            state.copy(
                refundForm = form.copy(
                    payments = form.payments.filterNot { it.rowId == rowId },
                    showConfirmationStep = false,
                    validationError = null
                )
            )
        }
    }

    fun updatePaymentMethod(rowId: String, method: PaymentMethod) {
        _uiState.update { state ->
            val form = state.refundForm ?: return@update state
            state.copy(
                refundForm = form.copy(
                    payments = form.payments.map { if (it.rowId == rowId) it.copy(method = method) else it },
                    showConfirmationStep = false,
                    validationError = null
                )
            )
        }
    }

    fun updatePaymentAmount(rowId: String, raw: String) {
        val digitsOnly = raw.filter { it.isDigit() }
        _uiState.update { state ->
            val form = state.refundForm ?: return@update state
            state.copy(
                refundForm = form.copy(
                    payments = form.payments.map { if (it.rowId == rowId) it.copy(amountRaw = digitsOnly) else it },
                    showConfirmationStep = false,
                    validationError = null
                )
            )
        }
    }

    fun updatePaymentReference(rowId: String, note: String) {
        _uiState.update { state ->
            val form = state.refundForm ?: return@update state
            state.copy(
                refundForm = form.copy(
                    payments = form.payments.map { if (it.rowId == rowId) it.copy(referenceNote = note) else it },
                    validationError = null
                )
            )
        }
    }

    fun fillRemainingOnPaymentRow(rowId: String) {
        _uiState.update { state ->
            val form = state.refundForm ?: return@update state
            val otherSum = form.payments.filterNot { it.rowId == rowId }.sumOf { it.parsedAmount.coerceAtLeast(0L) }
            val fill = (form.computedTotalRefund - otherSum).coerceAtLeast(0L)
            state.copy(
                refundForm = form.copy(
                    payments = form.payments.map { if (it.rowId == rowId) it.copy(amountRaw = fill.toString()) else it },
                    validationError = null
                )
            )
        }
    }

    fun proceedToConfirmation() {
        val form = _uiState.value.refundForm ?: return
        val error = validateFormLocally(form)
        if (error != null) {
            _uiState.update { it.copy(refundForm = form.copy(validationError = error)) }
            return
        }
        _uiState.update { it.copy(refundForm = form.copy(showConfirmationStep = true, validationError = null)) }
    }

    fun backFromConfirmation() {
        _uiState.update { state ->
            val form = state.refundForm ?: return@update state
            state.copy(refundForm = form.copy(showConfirmationStep = false, validationError = null))
        }
    }

    fun submitRefund(onRefundCompleted: (() -> Unit)? = null) {
        val current = _uiState.value
        if (current.isSubmitting) return
        val form = current.refundForm ?: return
        val error = validateFormLocally(form)
        if (error != null) {
            _uiState.update { it.copy(refundForm = form.copy(validationError = error, showConfirmationStep = false)) }
            return
        }

        val inputLines = form.lines
            .filter { form.mode == RefundMode.FULL || it.selected }
            .map { line ->
                RefundLineInput(
                    saleLineId = line.saleLineId,
                    quantity = line.refundQuantity,
                    restockApproved = line.isPhysicalReturnable && line.restockApproved,
                    restockQuantity = if (line.isPhysicalReturnable && line.restockApproved) line.restockQuantity else 0
                )
            }
        val inputPayments = form.payments.map { pay ->
            RefundPaymentInput(
                method = pay.method,
                amount = Rupiah(pay.parsedAmount),
                referenceNote = pay.referenceNote.trim().ifEmpty { null }
            )
        }

        val request = CreateRefundInput(
            transactionId = form.transactionId,
            mode = form.mode,
            lines = inputLines,
            payments = inputPayments,
            reason = form.reason.trim(),
            idempotencyKey = form.idempotencyKey,
            cashSessionId = if (form.hasCashPayment) form.selectedCashSessionId else null
        )

        _uiState.update { it.copy(isSubmitting = true, refundForm = form.copy(validationError = null)) }
        viewModelScope.launch {
            val res = withContext(ioDispatcher) {
                deps.createRefundUseCase.execute(session, request)
            }
            when (res) {
                is DomainResult.Success -> {
                    val refundRecord = res.data
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            refundForm = null,
                            lastCompletedRefund = refundRecord,
                            banner = T11Banner(
                                "Refund ${refundRecord.refundNumber} berhasil disimpan (${RefundCalculator.formatRupiah(refundRecord.totalAmount)}).",
                                MessageSeverity.SUCCESS
                            )
                        )
                    }
                    loadTransactions()
                    openTransactionDetail(refundRecord.transactionId)
                    onRefundCompleted?.invoke()
                }
                is DomainResult.Failure -> {
                    _uiState.update { state ->
                        state.copy(
                            isSubmitting = false,
                            refundForm = state.refundForm?.copy(
                                validationError = res.safeMessage,
                                showConfirmationStep = false
                            ),
                            banner = T11Banner(res.safeMessage, MessageSeverity.ERROR)
                        )
                    }
                }
            }
        }
    }

    private fun validateFormLocally(form: T11RefundFormState): String? {
        val selected = form.lines.filter { it.selected }
        if (selected.isEmpty()) {
            return "Pilih minimal satu item untuk direfund."
        }
        if (form.reason.trim().isEmpty()) {
            return "Alasan refund wajib diisi."
        }
        val expectedTotal = form.computedTotalRefund
        if (expectedTotal > form.remainingTransactionCap) {
            return "Total refund melebihi sisa pembayaran transaksi asal."
        }
        if (form.payments.isEmpty()) {
            return "Pilih minimal satu metode pengembalian dana."
        }
        if (expectedTotal > 0L && form.payments.any { it.parsedAmount <= 0L }) {
            return "Nominal setiap metode refund harus lebih besar dari Rp 0."
        }
        if (form.totalPaymentEntered != expectedTotal) {
            return "Total metode refund (${RefundCalculator.formatRupiah(Rupiah(form.totalPaymentEntered))}) harus sama dengan nilai refund (${RefundCalculator.formatRupiah(Rupiah(expectedTotal))})."
        }
        if (form.hasCashPayment) {
            if (form.openCashSessions.isEmpty()) {
                return "Tidak ada sesi kasir OPEN. Buka sesi kas terlebih dahulu untuk refund tunai (CASH)."
            }
            if (form.selectedCashSessionId.isNullOrBlank()) {
                return "Pilih sesi kasir OPEN untuk pencatatan keluar uang tunai (CASH)."
            }
        }
        return null
    }

    private fun syncSinglePaymentAmountIfOnlyOne(form: T11RefundFormState): T11RefundFormState {
        if (form.payments.size != 1) return form
        val total = form.lines.filter { it.selected }.sumOf { it.previewRefundAmount }
        val only = form.payments.first()
        return form.copy(payments = listOf(only.copy(amountRaw = total.toString())))
    }

    class Factory(
        private val deps: T11Dependencies,
        private val session: SessionContext
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return T11RefundViewModel(deps = deps, session = session) as T
        }
    }
}
