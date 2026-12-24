package com.sumberbarokah.posparfumrefill.presentation.t09

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sumberbarokah.posparfumrefill.domain.cart.CartCatalogOption
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutCartInput
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutReconciliationOutcome
import com.sumberbarokah.posparfumrefill.domain.checkout.DecideStockUsageApprovalInput
import com.sumberbarokah.posparfumrefill.domain.checkout.RequestStockUsageApprovalInput
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerProfileRecord
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerStatusFilter
import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentLineInput
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentMethod
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.t07.CartLineDisplayUi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

class T09CheckoutViewModel(
    private val deps: T09Dependencies,
    private val session: SessionContext,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) : ViewModel() {

    private val _uiState = MutableStateFlow(T09CheckoutUiState(session = session))
    val uiState: StateFlow<T09CheckoutUiState> = _uiState.asStateFlow()

    private var lastAttemptFailedNonConflict: Boolean = false

    fun refreshOpenAttemptForCart(cartId: String?) {
        val cleanCartId = cartId?.trim()?.takeIf { it.isNotEmpty() }
        _uiState.update { it.copy(cartId = cleanCartId) }
        if (cleanCartId == null) {
            _uiState.update { it.copy(openAttemptToReconcile = null) }
            return
        }
        viewModelScope.launch {
            when (val res = deps.getOpenCheckoutAttemptUseCase.execute(session, cleanCartId)) {
                is DomainResult.Success -> _uiState.update {
                    it.copy(openAttemptToReconcile = res.data)
                }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(banner = T09Banner(res.safeMessage, MessageSeverity.ERROR))
                }
            }
        }
    }

    fun reconcilePendingAttempt(onCompleted: (() -> Unit)? = null) {
        val attempt = _uiState.value.openAttemptToReconcile ?: return
        if (_uiState.value.isReconciling) return
        viewModelScope.launch {
            _uiState.update { it.copy(isReconciling = true, banner = null, errorMessage = null) }
            when (val res = deps.reconcileCheckoutAttemptUseCase.execute(session, attempt.idempotencyKey)) {
                is DomainResult.Success -> {
                    when (val outcome = res.data) {
                        is CheckoutReconciliationOutcome.RecoveredSettledTransaction -> {
                            _uiState.update {
                                it.copy(
                                    isReconciling = false,
                                    openAttemptToReconcile = null,
                                    lastSettledTransaction = outcome.transaction,
                                    showCheckoutDialog = true,
                                    banner = T09Banner(
                                        "Transaksi ${outcome.transaction.transactionNumber} berhasil dipulihkan.",
                                        MessageSeverity.SUCCESS
                                    )
                                )
                            }
                            onCompleted?.invoke()
                        }
                        is CheckoutReconciliationOutcome.RolledBackUncommittedAttempt -> {
                            _uiState.update {
                                it.copy(
                                    isReconciling = false,
                                    openAttemptToReconcile = null,
                                    banner = T09Banner(
                                        "Checkout sebelumnya belum selesai dan telah dibatalkan aman. Keranjang kembali aktif.",
                                        MessageSeverity.INFO
                                    )
                                )
                            }
                            onCompleted?.invoke()
                        }
                        CheckoutReconciliationOutcome.NothingToReconcile -> {
                            _uiState.update {
                                it.copy(
                                    isReconciling = false,
                                    openAttemptToReconcile = null
                                )
                            }
                        }
                    }
                }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(
                        isReconciling = false,
                        banner = T09Banner(res.safeMessage, MessageSeverity.ERROR)
                    )
                }
            }
        }
    }

    fun openCheckoutDialog(
        cartId: String,
        grossTotal: Rupiah,
        discountTotal: Rupiah,
        discountName: String?,
        selectedDiscountPolicyId: String?,
        hasFreeWashSelected: Boolean,
        cartLines: List<CartLineDisplayUi>,
        catalogOptions: List<CartCatalogOption>
    ) {
        val currentOpen = _uiState.value.openAttemptToReconcile
        if (currentOpen != null) {
            _uiState.update {
                it.copy(
                    banner = T09Banner(
                        "Terdapat checkout yang tertunda (${currentOpen.status.name}). Lakukan rekonsiliasi terlebih dahulu.",
                        MessageSeverity.WARNING
                    )
                )
            }
            return
        }

        val safeDiscount = discountTotal.amount.coerceAtLeast(0L).coerceAtMost(grossTotal.amount)
        val grandTotalAmount = (grossTotal.amount - safeDiscount).coerceAtLeast(0L)
        val catalogByProductId = catalogOptions.associateBy { it.productId.value }

        val approvalCandidates = cartLines.mapNotNull { line ->
            val opt = catalogByProductId[line.productId.value] ?: return@mapNotNull null
            val invId = opt.inventoryItemId ?: return@mapNotNull null
            val mlNeeded = when (line.itemType) {
                SaleItemType.REFILL -> line.actualFillMl ?: 0
                SaleItemType.PURE_SEED -> line.quantity
                else -> 0
            }
            if (mlNeeded <= 0) return@mapNotNull null
            UsageApprovalCandidateUi(
                cartLineId = line.id,
                productName = line.productName,
                inventoryItemId = invId,
                requestedMl = mlNeeded
            )
        }

        lastAttemptFailedNonConflict = false
        _uiState.update {
            it.copy(
                cartId = cartId,
                showCheckoutDialog = true,
                activeAttemptId = idGenerator(),
                selectedCustomer = null,
                customerSearchQuery = "",
                customerSearchResults = emptyList(),
                isSearchingCustomers = false,
                customerName = "",
                customerContact = "",
                paymentRows = listOf(
                    PaymentDraftRow(
                        id = idGenerator(),
                        method = PaymentMethod.CASH,
                        amountRaw = grandTotalAmount.toString(),
                        referenceNote = ""
                    )
                ),
                grossTotal = grossTotal,
                discountTotal = Rupiah(safeDiscount),
                discountName = discountName,
                selectedDiscountPolicyId = selectedDiscountPolicyId,
                hasFreeWashSelected = hasFreeWashSelected,
                grandTotal = Rupiah(grandTotalAmount),
                isSubmitting = false,
                errorMessage = null,
                canRequestUsageApproval = false,
                approvalCandidates = approvalCandidates,
                lastSettledTransaction = null
            )
        }
    }

    fun dismissCheckoutDialog() {
        if (_uiState.value.isSubmitting) return
        lastAttemptFailedNonConflict = false
        _uiState.update {
            it.copy(
                showCheckoutDialog = false,
                errorMessage = null,
                canRequestUsageApproval = false,
                lastSettledTransaction = null
            )
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(banner = null) }
    }

    fun updateCustomerName(value: String) {
        rotateAttemptIfNeeded()
        _uiState.update { it.copy(customerName = value.take(80), errorMessage = null) }
    }

    fun updateCustomerContact(value: String) {
        rotateAttemptIfNeeded()
        _uiState.update { it.copy(customerContact = value.take(40), errorMessage = null) }
    }

    fun updateCustomerSearchQuery(query: String) {
        val clean = query.take(60)
        _uiState.update { it.copy(customerSearchQuery = clean) }
        val useCase = deps.searchCustomersUseCase ?: return
        if (clean.trim().isEmpty()) {
            _uiState.update { it.copy(customerSearchResults = emptyList(), isSearchingCustomers = false) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSearchingCustomers = true) }
            when (val res = useCase.execute(session, query = clean, statusFilter = CustomerStatusFilter.ACTIVE_ONLY, limit = 10)) {
                is DomainResult.Success -> _uiState.update {
                    it.copy(isSearchingCustomers = false, customerSearchResults = res.data)
                }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(isSearchingCustomers = false, customerSearchResults = emptyList())
                }
            }
        }
    }

    fun selectRegisteredCustomer(customer: CustomerProfileRecord) {
        rotateAttemptIfNeeded()
        _uiState.update {
            it.copy(
                selectedCustomer = customer,
                customerSearchQuery = "",
                customerSearchResults = emptyList(),
                customerName = customer.name,
                errorMessage = null
            )
        }
    }

    fun clearRegisteredCustomer() {
        rotateAttemptIfNeeded()
        _uiState.update {
            it.copy(
                selectedCustomer = null,
                customerSearchQuery = "",
                customerSearchResults = emptyList(),
                customerName = "",
                errorMessage = null
            )
        }
    }

    fun addPaymentRow() {
        rotateAttemptIfNeeded()
        _uiState.update { current ->
            if (current.paymentRows.size >= 5) return@update current
            val remaining = current.remainingPaymentBalance.coerceAtLeast(0L)
            val usedMethods = current.paymentRows.map { it.method }.toSet()
            val nextMethod = PaymentMethod.entries.firstOrNull { it !in usedMethods } ?: PaymentMethod.CASH
            current.copy(
                paymentRows = current.paymentRows + PaymentDraftRow(
                    id = idGenerator(),
                    method = nextMethod,
                    amountRaw = if (remaining > 0L) remaining.toString() else "",
                    referenceNote = ""
                ),
                errorMessage = null
            )
        }
    }

    fun removePaymentRow(rowId: String) {
        rotateAttemptIfNeeded()
        _uiState.update { current ->
            if (current.paymentRows.size <= 1) return@update current
            current.copy(
                paymentRows = current.paymentRows.filterNot { it.id == rowId },
                errorMessage = null
            )
        }
    }

    fun updatePaymentMethod(rowId: String, method: PaymentMethod) {
        rotateAttemptIfNeeded()
        _uiState.update { current ->
            current.copy(
                paymentRows = current.paymentRows.map { row ->
                    if (row.id == rowId) row.copy(method = method) else row
                },
                errorMessage = null
            )
        }
    }

    fun updatePaymentAmount(rowId: String, raw: String) {
        rotateAttemptIfNeeded()
        val digitsOnly = raw.filter(Char::isDigit).take(12)
        _uiState.update { current ->
            current.copy(
                paymentRows = current.paymentRows.map { row ->
                    if (row.id == rowId) row.copy(amountRaw = digitsOnly) else row
                },
                errorMessage = null
            )
        }
    }

    fun updatePaymentReferenceNote(rowId: String, raw: String) {
        rotateAttemptIfNeeded()
        _uiState.update { current ->
            current.copy(
                paymentRows = current.paymentRows.map { row ->
                    if (row.id == rowId) row.copy(referenceNote = raw.take(60)) else row
                },
                errorMessage = null
            )
        }
    }

    fun fillRemainingOnRow(rowId: String) {
        rotateAttemptIfNeeded()
        _uiState.update { current ->
            val otherSum = current.paymentRows
                .filter { it.id != rowId }
                .sumOf { it.parsedAmount }
            val needed = (current.grandTotal.amount - otherSum).coerceAtLeast(0L)
            current.copy(
                paymentRows = current.paymentRows.map { row ->
                    if (row.id == rowId) row.copy(amountRaw = needed.toString()) else row
                },
                errorMessage = null
            )
        }
    }

    fun submitCheckout(onSettled: (() -> Unit)? = null) {
        val current = _uiState.value
        if (current.isSubmitting || current.lastSettledTransaction != null) return
        val cartId = current.cartId ?: run {
            _uiState.update { it.copy(errorMessage = "Keranjang aktif tidak ditemukan.") }
            return
        }
        val attemptId = current.activeAttemptId ?: idGenerator().also { generated ->
            _uiState.update { it.copy(activeAttemptId = generated) }
        }

        val paymentInputs = if (current.paymentRows.isEmpty()) {
            listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(current.grandTotal.amount)))
        } else {
            current.paymentRows.map { row ->
                PaymentLineInput(
                    method = row.method,
                    amount = Rupiah(row.parsedAmount),
                    referenceNote = row.referenceNote.trim().ifEmpty { null }
                )
            }
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSubmitting = true,
                    errorMessage = null,
                    canRequestUsageApproval = false
                )
            }

            val result = deps.checkoutCartUseCase.execute(
                session = session,
                input = CheckoutCartInput(
                    cartId = cartId,
                    checkoutAttemptId = attemptId,
                    selectedDiscountPolicyId = current.selectedDiscountPolicyId,
                    customerId = current.selectedCustomer?.id,
                    customerName = current.selectedCustomer?.name ?: current.customerName,
                    customerContact = current.customerContact,
                    payments = paymentInputs
                )
            )

            when (result) {
                is DomainResult.Success -> {
                    lastAttemptFailedNonConflict = false
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = null,
                            canRequestUsageApproval = false,
                            openAttemptToReconcile = null,
                            lastSettledTransaction = result.data,
                            banner = T09Banner(
                                "Pembayaran selesai • ${result.data.transactionNumber}",
                                MessageSeverity.SUCCESS
                            )
                        )
                    }
                    onSettled?.invoke()
                }
                is DomainResult.Failure -> {
                    lastAttemptFailedNonConflict = result.code != ErrorCode.CHECKOUT_IN_PROGRESS
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = result.safeMessage,
                            canRequestUsageApproval = result.code == ErrorCode.USAGE_LIMIT_EXCEEDED
                        )
                    }
                    if (result.code == ErrorCode.CHECKOUT_IN_PROGRESS) {
                        refreshOpenAttemptForCart(cartId)
                    }
                }
            }
        }
    }

    fun requestApprovalForCandidate(candidate: UsageApprovalCandidateUi, reason: String? = null) {
        val current = _uiState.value
        val cartId = current.cartId ?: return
        if (current.isRequestingApproval) return

        viewModelScope.launch {
            _uiState.update { it.copy(isRequestingApproval = true) }
            val result = deps.requestStockUsageApprovalUseCase.execute(
                session = session,
                input = RequestStockUsageApprovalInput(
                    cartId = cartId,
                    cartLineId = candidate.cartLineId,
                    inventoryItemId = candidate.inventoryItemId,
                    requestedMl = candidate.requestedMl,
                    reason = reason?.trim()?.ifEmpty { null }
                        ?: "Melebihi batas pemakaian kasir untuk ${candidate.productName}"
                )
            )
            when (result) {
                is DomainResult.Success -> {
                    lastAttemptFailedNonConflict = true
                    _uiState.update {
                        it.copy(
                            isRequestingApproval = false,
                            banner = T09Banner(
                                "Permintaan persetujuan pemakaian ${candidate.productName} telah dikirim ke Pemilik Toko.",
                                MessageSeverity.INFO
                            )
                        )
                    }
                }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(
                        isRequestingApproval = false,
                        errorMessage = result.safeMessage
                    )
                }
            }
        }
    }

    fun loadPendingApprovals() {
        if (!_uiState.value.isOwner) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingApprovals = true) }
            when (val res = deps.listPendingStockUsageApprovalsUseCase.execute(session)) {
                is DomainResult.Success -> _uiState.update {
                    it.copy(isLoadingApprovals = false, pendingApprovals = res.data)
                }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(
                        isLoadingApprovals = false,
                        banner = T09Banner(res.safeMessage, MessageSeverity.ERROR)
                    )
                }
            }
        }
    }

    fun decideApproval(approvalId: String, approve: Boolean, reason: String? = null) {
        if (!_uiState.value.isOwner || _uiState.value.isMutatingApproval) return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutatingApproval = true) }
            when (val res = deps.decideStockUsageApprovalUseCase.execute(
                session = session,
                input = DecideStockUsageApprovalInput(
                    approvalId = approvalId,
                    approve = approve,
                    reason = reason
                )
            )) {
                is DomainResult.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            isMutatingApproval = false,
                            pendingApprovals = state.pendingApprovals.filterNot { it.id == approvalId },
                            banner = T09Banner(
                                if (approve) "Permintaan pemakaian disetujui untuk satu kali checkout." else "Permintaan pemakaian ditolak.",
                                if (approve) MessageSeverity.SUCCESS else MessageSeverity.WARNING
                            )
                        )
                    }
                }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(
                        isMutatingApproval = false,
                        banner = T09Banner(res.safeMessage, MessageSeverity.ERROR)
                    )
                }
            }
        }
    }

    private fun rotateAttemptIfNeeded() {
        if (lastAttemptFailedNonConflict) {
            lastAttemptFailedNonConflict = false
            _uiState.update { it.copy(activeAttemptId = idGenerator()) }
        }
    }

    class Factory(
        private val deps: T09Dependencies,
        private val session: SessionContext
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(T09CheckoutViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            return T09CheckoutViewModel(deps, session) as T
        }
    }
}
