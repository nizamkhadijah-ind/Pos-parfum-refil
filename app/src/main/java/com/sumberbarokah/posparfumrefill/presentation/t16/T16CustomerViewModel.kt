package com.sumberbarokah.posparfumrefill.presentation.t16

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sumberbarokah.posparfumrefill.domain.customer.CreateCustomerInput
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerConstants
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerPhoneNormalizer
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerProfileRecord
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerStatusFilter
import com.sumberbarokah.posparfumrefill.domain.customer.LinkAnonymousTransactionInput
import com.sumberbarokah.posparfumrefill.domain.customer.PhoneNormalizationResult
import com.sumberbarokah.posparfumrefill.domain.customer.SetCustomerActiveInput
import com.sumberbarokah.posparfumrefill.domain.customer.UpdateCustomerInput
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class T16CustomerViewModel(
    private val deps: T16Dependencies,
    private val session: SessionContext
) : ViewModel() {

    private val initialFilter = if (session.role == UserRole.OWNER) {
        CustomerStatusFilter.ALL
    } else {
        CustomerStatusFilter.ACTIVE_ONLY
    }

    private val _uiState = MutableStateFlow(
        T16CustomerUiState(
            session = session,
            statusFilter = initialFilter,
            isLoading = true
        )
    )
    val uiState: StateFlow<T16CustomerUiState> = _uiState.asStateFlow()

    private val queryFlow = MutableStateFlow("")
    private val filterFlow = MutableStateFlow(initialFilter)
    private val selectedCustomerIdFlow = MutableStateFlow<String?>(null)
    private var hasLoadedCustomersOnce = false
    private var unlinkedJob: Job? = null

    init {
        observeCustomers()
        observeSelectedDetail()
    }

    private fun observeCustomers() {
        viewModelScope.launch {
            combine(
                queryFlow,
                filterFlow
            ) { query, filter ->
                val effectiveFilter = if (session.role == UserRole.OWNER) {
                    filter
                } else {
                    CustomerStatusFilter.ACTIVE_ONLY
                }
                query to effectiveFilter
            }
                .distinctUntilChanged()
                .flatMapLatest { (query, effectiveFilter) ->
                    if (!hasLoadedCustomersOnce) {
                        _uiState.update { it.copy(isLoading = true) }
                    }
                    deps.observeCustomersUseCase.execute(
                        session = session,
                        query = query,
                        statusFilter = effectiveFilter
                    )
                }
                .collect { res ->
                    hasLoadedCustomersOnce = true
                    when (res) {
                        is DomainResult.Success -> _uiState.update {
                            it.copy(isLoading = false, customers = res.data)
                        }
                        is DomainResult.Failure -> _uiState.update {
                            it.copy(
                                isLoading = false,
                                banner = T16Banner(res.safeMessage, MessageSeverity.ERROR)
                            )
                        }
                    }
                }
        }
    }

    private fun observeSelectedDetail() {
        viewModelScope.launch {
            selectedCustomerIdFlow
                .flatMapLatest { customerId ->
                    if (customerId == null) {
                        flowOf(null)
                    } else {
                        deps.observeCustomerDetailUseCase.execute(session, customerId)
                    }
                }
                .collect { res ->
                    if (res == null) return@collect
                    when (res) {
                        is DomainResult.Success -> _uiState.update {
                            it.copy(isLoadingDetail = false, selectedDetail = res.data)
                        }
                        is DomainResult.Failure -> {
                            val clearDetail = res.code == ErrorCode.CUSTOMER_INACTIVE ||
                                res.code == ErrorCode.CUSTOMER_NOT_FOUND
                            if (clearDetail) {
                                selectedCustomerIdFlow.value = null
                            }
                            _uiState.update {
                                it.copy(
                                    isLoadingDetail = false,
                                    selectedDetail = if (clearDetail) null else it.selectedDetail,
                                    banner = T16Banner(res.safeMessage, MessageSeverity.ERROR)
                                )
                            }
                        }
                    }
                }
        }
    }

    fun updateSearchQuery(query: String) {
        val limited = query.take(80)
        _uiState.update { it.copy(searchQuery = limited) }
        queryFlow.value = limited
    }

    fun selectStatusFilter(filter: CustomerStatusFilter) {
        if (!_uiState.value.isOwner) return
        _uiState.update { it.copy(statusFilter = filter) }
        filterFlow.value = filter
    }

    fun openCustomerDetail(customerId: String) {
        val alreadyLoaded = _uiState.value.selectedDetail?.profile?.id == customerId
        if (!alreadyLoaded) {
            _uiState.update { it.copy(isLoadingDetail = true) }
        }
        selectedCustomerIdFlow.value = customerId
    }

    fun closeCustomerDetail() {
        selectedCustomerIdFlow.value = null
        _uiState.update { it.copy(selectedDetail = null, isLoadingDetail = false) }
    }

    fun openCreateForm() {
        if (!_uiState.value.isOwner) {
            _uiState.update {
                it.copy(
                    banner = T16Banner(
                        "Penambahan profil pelanggan khusus untuk Pemilik Toko (OWNER).",
                        MessageSeverity.WARNING
                    )
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                formDialog = CustomerFormState(
                    editingCustomerId = null,
                    readOnlyMemberNumber = null,
                    whatsappMarketingConsent = false
                )
            )
        }
    }

    fun openEditForm(profile: CustomerProfileRecord) {
        if (!_uiState.value.isOwner) return
        _uiState.update {
            it.copy(
                formDialog = CustomerFormState(
                    editingCustomerId = profile.id,
                    readOnlyMemberNumber = profile.memberNumber,
                    name = profile.name,
                    phone = profile.normalizedPhone?.let { p -> CustomerPhoneNormalizer.formatForDisplay(p) }.orEmpty(),
                    address = profile.address.orEmpty(),
                    whatsappMarketingConsent = profile.whatsappMarketingConsent
                )
            )
        }
    }

    fun closeFormDialog() {
        if (_uiState.value.isSubmitting) return
        _uiState.update { it.copy(formDialog = null) }
    }

    fun updateFormName(value: String) {
        _uiState.update { state ->
            state.copy(
                formDialog = state.formDialog?.copy(
                    name = value.take(CustomerConstants.MAX_NAME_LENGTH),
                    nameError = null,
                    submitError = null
                )
            )
        }
    }

    fun updateFormPhone(value: String) {
        _uiState.update { state ->
            state.copy(
                formDialog = state.formDialog?.copy(
                    phone = value.take(30),
                    phoneError = null,
                    submitError = null
                )
            )
        }
    }

    fun updateFormAddress(value: String) {
        _uiState.update { state ->
            state.copy(
                formDialog = state.formDialog?.copy(
                    address = value.take(CustomerConstants.MAX_ADDRESS_LENGTH),
                    submitError = null
                )
            )
        }
    }

    fun updateFormMarketingConsent(checked: Boolean) {
        _uiState.update { state ->
            state.copy(
                formDialog = state.formDialog?.copy(
                    whatsappMarketingConsent = checked,
                    submitError = null
                )
            )
        }
    }

    fun submitCustomerForm() {
        val current = _uiState.value
        val form = current.formDialog ?: return
        if (current.isSubmitting || !current.isOwner) return

        val trimmedName = form.name.trim()
        if (trimmedName.isEmpty()) {
            _uiState.update {
                it.copy(formDialog = form.copy(nameError = "Nama pelanggan wajib diisi."))
            }
            return
        }
        val phoneRes = CustomerPhoneNormalizer.normalize(form.phone)
        if (phoneRes is PhoneNormalizationResult.Invalid) {
            _uiState.update {
                it.copy(formDialog = form.copy(phoneError = phoneRes.message))
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, formDialog = form.copy(submitError = null)) }
            val result = if (form.editingCustomerId == null) {
                deps.createCustomerUseCase.execute(
                    session = session,
                    input = CreateCustomerInput(
                        name = trimmedName,
                        phone = form.phone.trim().ifEmpty { null },
                        address = form.address.trim().ifEmpty { null },
                        whatsappMarketingConsent = form.whatsappMarketingConsent
                    )
                )
            } else {
                deps.updateCustomerUseCase.execute(
                    session = session,
                    input = UpdateCustomerInput(
                        customerId = form.editingCustomerId,
                        name = trimmedName,
                        phone = form.phone.trim().ifEmpty { null },
                        address = form.address.trim().ifEmpty { null },
                        whatsappMarketingConsent = form.whatsappMarketingConsent
                    )
                )
            }

            when (result) {
                is DomainResult.Success -> {
                    val saved = result.data
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            formDialog = null,
                            banner = T16Banner(
                                if (form.isEditMode) {
                                    "Profil ${saved.memberNumber} (${saved.name}) berhasil diperbarui."
                                } else {
                                    "Member baru ${saved.memberNumber} (${saved.name}) berhasil ditambahkan."
                                },
                                MessageSeverity.SUCCESS
                            )
                        )
                    }
                }
                is DomainResult.Failure -> {
                    val isPhoneErr = result.code == ErrorCode.DUPLICATE_CUSTOMER_PHONE ||
                        result.fieldErrors.containsKey("phone")
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            formDialog = it.formDialog?.copy(
                                nameError = if (result.fieldErrors.containsKey("name")) result.safeMessage else null,
                                phoneError = if (isPhoneErr) result.safeMessage else null,
                                submitError = if (!isPhoneErr && !result.fieldErrors.containsKey("name")) {
                                    result.safeMessage
                                } else {
                                    null
                                }
                            )
                        )
                    }
                }
            }
        }
    }

    fun requestSetCustomerActive(profile: CustomerProfileRecord, targetActive: Boolean) {
        if (!_uiState.value.isOwner) return
        _uiState.update {
            it.copy(
                statusConfirmDialog = CustomerStatusConfirmState(
                    customer = profile,
                    targetActive = targetActive
                )
            )
        }
    }

    fun updateStatusReason(value: String) {
        _uiState.update { state ->
            state.copy(
                statusConfirmDialog = state.statusConfirmDialog?.copy(
                    reason = value.take(CustomerConstants.MAX_REASON_LENGTH)
                )
            )
        }
    }

    fun dismissStatusConfirmDialog() {
        if (_uiState.value.isSubmitting) return
        _uiState.update { it.copy(statusConfirmDialog = null) }
    }

    fun confirmSetCustomerActive() {
        val current = _uiState.value
        val dialog = current.statusConfirmDialog ?: return
        if (current.isSubmitting || !current.isOwner) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            when (
                val res = deps.setCustomerActiveUseCase.execute(
                    session = session,
                    input = SetCustomerActiveInput(
                        customerId = dialog.customer.id,
                        isActive = dialog.targetActive,
                        reason = dialog.reason
                    )
                )
            ) {
                is DomainResult.Success -> {
                    val saved = res.data
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            statusConfirmDialog = null,
                            banner = T16Banner(
                                if (saved.isActive) {
                                    "Profil ${saved.memberNumber} diaktifkan kembali."
                                } else {
                                    "Profil ${saved.memberNumber} dinonaktifkan. Nomor member tidak akan dipakai ulang."
                                },
                                MessageSeverity.SUCCESS
                            )
                        )
                    }
                }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        statusConfirmDialog = null,
                        banner = T16Banner(res.safeMessage, MessageSeverity.ERROR)
                    )
                }
            }
        }
    }

    fun openLinkAnonymousDialog(profile: CustomerProfileRecord) {
        if (!_uiState.value.isOwner) return
        if (!profile.isActive) {
            _uiState.update {
                it.copy(
                    banner = T16Banner(
                        "Aktifkan profil terlebih dahulu sebelum mengaitkan transaksi.",
                        MessageSeverity.WARNING
                    )
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                linkAnonymousDialog = LinkAnonymousDialogState(
                    targetCustomer = profile,
                    isLoading = true
                )
            )
        }
        loadUnlinkedTransactions("")
    }

    fun updateLinkSearchQuery(query: String) {
        _uiState.update { state ->
            state.copy(
                linkAnonymousDialog = state.linkAnonymousDialog?.copy(
                    searchQuery = query.take(60),
                    errorMessage = null
                )
            )
        }
        loadUnlinkedTransactions(query)
    }

    fun selectUnlinkedTransaction(transactionId: String) {
        _uiState.update { state ->
            state.copy(
                linkAnonymousDialog = state.linkAnonymousDialog?.copy(
                    selectedTransactionId = transactionId,
                    errorMessage = null
                )
            )
        }
    }

    fun updateLinkReason(reason: String) {
        _uiState.update { state ->
            state.copy(
                linkAnonymousDialog = state.linkAnonymousDialog?.copy(
                    reason = reason.take(CustomerConstants.MAX_REASON_LENGTH),
                    errorMessage = null
                )
            )
        }
    }

    fun dismissLinkAnonymousDialog() {
        if (_uiState.value.isSubmitting) return
        _uiState.update { it.copy(linkAnonymousDialog = null) }
    }

    private fun loadUnlinkedTransactions(query: String) {
        unlinkedJob?.cancel()
        unlinkedJob = viewModelScope.launch {
            _uiState.update { state ->
                state.copy(linkAnonymousDialog = state.linkAnonymousDialog?.copy(isLoading = true))
            }
            when (val res = deps.listUnlinkedTransactionsUseCase.execute(session, query)) {
                is DomainResult.Success -> _uiState.update { state ->
                    state.copy(
                        linkAnonymousDialog = state.linkAnonymousDialog?.copy(
                            isLoading = false,
                            unlinkedTransactions = res.data
                        )
                    )
                }
                is DomainResult.Failure -> _uiState.update { state ->
                    state.copy(
                        linkAnonymousDialog = state.linkAnonymousDialog?.copy(
                            isLoading = false,
                            errorMessage = res.safeMessage
                        )
                    )
                }
            }
        }
    }

    fun submitLinkAnonymousTransaction(onLinked: (() -> Unit)? = null) {
        val current = _uiState.value
        val dialog = current.linkAnonymousDialog ?: return
        if (current.isSubmitting || !current.isOwner) return

        val txId = dialog.selectedTransactionId
        if (txId.isNullOrBlank()) {
            _uiState.update {
                it.copy(linkAnonymousDialog = dialog.copy(errorMessage = "Pilih transaksi Pelanggan Umum yang akan dikaitkan."))
            }
            return
        }
        val reason = dialog.reason.trim()
        if (reason.isEmpty()) {
            _uiState.update {
                it.copy(linkAnonymousDialog = dialog.copy(errorMessage = "Alasan pengaitan transaksi wajib diisi."))
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSubmitting = true,
                    linkAnonymousDialog = dialog.copy(errorMessage = null)
                )
            }
            when (
                val res = deps.linkAnonymousTransactionUseCase.execute(
                    session = session,
                    input = LinkAnonymousTransactionInput(
                        transactionId = txId,
                        customerId = dialog.targetCustomer.id,
                        reason = reason
                    )
                )
            ) {
                is DomainResult.Success -> {
                    val linked = res.data
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            linkAnonymousDialog = null,
                            banner = T16Banner(
                                "Transaksi ${linked.transactionNumber} berhasil dikaitkan ke ${linked.linkedMemberNumber} (${linked.linkedCustomerName}). Snapshot historis tidak berubah.",
                                MessageSeverity.SUCCESS
                            )
                        )
                    }
                    openCustomerDetail(linked.linkedCustomerId)
                    onLinked?.invoke()
                }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        linkAnonymousDialog = it.linkAnonymousDialog?.copy(
                            errorMessage = res.safeMessage
                        )
                    )
                }
            }
        }
    }

    fun closeTopDialog(): Boolean {
        val state = _uiState.value
        return when {
            state.linkAnonymousDialog != null -> {
                dismissLinkAnonymousDialog()
                true
            }
            state.statusConfirmDialog != null -> {
                dismissStatusConfirmDialog()
                true
            }
            state.formDialog != null -> {
                closeFormDialog()
                true
            }
            else -> false
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(banner = null) }
    }

    class Factory(
        private val deps: T16Dependencies,
        private val session: SessionContext
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(T16CustomerViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            return T16CustomerViewModel(deps, session) as T
        }
    }
}
