package com.sumberbarokah.posparfumrefill.presentation.t18

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.ApproveNonSaleStockOutInput
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.NonSaleStockOutCategory
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.NonSaleStockOutConstants
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.NonSaleStockOutRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.NonSaleStockOutStatus
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.RecordNonSaleStockOutInput
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.RejectNonSaleStockOutInput
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.RequestNonSaleStockOutInput
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.recipe.RecipeSeedSlot
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.t05.T05Banner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

class T18NonSaleStockOutViewModel(
    private val deps: T18Dependencies,
    private val session: SessionContext,
    private val idempotencyKeyProvider: () -> String = { UUID.randomUUID().toString() }
) : ViewModel() {

    private val isOwner = session.role == UserRole.OWNER
    private val canApprove = isOwner &&
        session.hasPermission(NonSaleStockOutConstants.PERMISSION_APPROVE_NON_SALE_STOCK_OUT)
    private val canRequest = canApprove ||
        session.hasPermission(NonSaleStockOutConstants.PERMISSION_REQUEST_NON_SALE_STOCK_OUT)
    private val canViewCost = session.hasPermission(NonSaleStockOutConstants.PERMISSION_VIEW_COST_PRICE)

    private val _uiState = MutableStateFlow(
        T18NonSaleStockOutUiState(
            isOwner = isOwner,
            canRequest = canRequest,
            canApprove = canApprove,
            canViewCost = canViewCost
        )
    )
    val uiState: StateFlow<T18NonSaleStockOutUiState> = _uiState.asStateFlow()

    private var activeFormIdemKey: String? = null
    private var activeApproveIdemKey: String? = null

    fun loadAll() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val itemsRes = deps.listInventoryItemsUseCase.execute(session, includeInactive = false)
            val listRes = deps.listNonSaleStockOutsUseCase(session)
            val items = (itemsRes as? DomainResult.Success)?.data
                ?.filter { it.isActive && !RecipeSeedSlot.isGenericSeedId(it.id.value) }
                .orEmpty()
            when (listRes) {
                is DomainResult.Success -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        items = items,
                        records = listRes.data
                    )
                }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        items = items,
                        banner = T05Banner(listRes.safeMessage, MessageSeverity.ERROR, listRes.code)
                    )
                }
            }
        }
    }

    fun selectStatusFilter(status: NonSaleStockOutStatus?) {
        _uiState.update { it.copy(statusFilter = status) }
    }

    fun openFormDialog() {
        activeFormIdemKey = idempotencyKeyProvider()
        val firstItemId = _uiState.value.items.firstOrNull()?.id?.value.orEmpty()
        _uiState.update {
            it.copy(
                showFormDialog = true,
                selectedItemId = firstItemId,
                quantityInput = "",
                selectedCategory = NonSaleStockOutCategory.DAMAGED_SPILL,
                reasonDetailInput = "",
                directApproveByOwner = canApprove,
                directApproveOwnerPin = "",
                banner = null
            )
        }
    }

    fun dismissFormDialog() {
        _uiState.update { it.copy(showFormDialog = false, directApproveOwnerPin = "") }
    }

    fun updateFormFields(
        itemId: String? = null,
        qty: String? = null,
        category: NonSaleStockOutCategory? = null,
        reasonDetail: String? = null,
        directApprove: Boolean? = null,
        ownerPin: String? = null
    ) {
        _uiState.update { state ->
            state.copy(
                selectedItemId = itemId ?: state.selectedItemId,
                quantityInput = qty?.filter { it.isDigit() } ?: state.quantityInput,
                selectedCategory = category ?: state.selectedCategory,
                reasonDetailInput = reasonDetail ?: state.reasonDetailInput,
                directApproveByOwner = if (state.canApprove) (directApprove ?: state.directApproveByOwner) else false,
                directApproveOwnerPin = ownerPin?.filter { it.isDigit() }?.take(8) ?: state.directApproveOwnerPin
            )
        }
    }

    fun submitForm() {
        val state = _uiState.value
        val itemId = state.selectedItemId.trim()
        val qty = state.quantityInput.toIntOrNull()
        val reason = state.reasonDetailInput.trim()
        if (itemId.isEmpty() || qty == null || qty <= 0 || reason.isEmpty()) {
            _uiState.update {
                it.copy(banner = T05Banner("Item, kuantitas positif, kategori, dan alasan rinci wajib diisi.", MessageSeverity.WARNING))
            }
            return
        }
        val idemKey = activeFormIdemKey ?: idempotencyKeyProvider().also { activeFormIdemKey = it }
        val directApprove = state.canApprove && state.directApproveByOwner
        if (directApprove && state.directApproveOwnerPin.isBlank()) {
            _uiState.update {
                it.copy(banner = T05Banner("Masukkan PIN pemilik untuk langsung menyetujui pengeluaran.", MessageSeverity.WARNING))
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            if (directApprove) {
                when (
                    val res = deps.recordNonSaleStockOutUseCase(
                        session,
                        RecordNonSaleStockOutInput(
                            idempotencyKey = idemKey,
                            inventoryItemId = itemId,
                            quantity = qty,
                            reasonCategory = state.selectedCategory,
                            reasonDetail = reason,
                            ownerPin = state.directApproveOwnerPin.toCharArray()
                        )
                    )
                ) {
                    is DomainResult.Success -> {
                        activeFormIdemKey = null
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                showFormDialog = false,
                                directApproveOwnerPin = "",
                                banner = T05Banner(
                                    "Pengeluaran non-sale disetujui & diposting ke ledger NON_SALE_OUT.",
                                    MessageSeverity.SUCCESS
                                )
                            )
                        }
                        loadAll()
                    }
                    is DomainResult.Failure -> _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            directApproveOwnerPin = "",
                            banner = T05Banner(res.safeMessage, MessageSeverity.ERROR, res.code)
                        )
                    }
                }
            } else {
                when (
                    val res = deps.requestNonSaleStockOutUseCase(
                        session,
                        RequestNonSaleStockOutInput(
                            idempotencyKey = idemKey,
                            inventoryItemId = itemId,
                            quantity = qty,
                            reasonCategory = state.selectedCategory,
                            reasonDetail = reason
                        )
                    )
                ) {
                    is DomainResult.Success -> {
                        activeFormIdemKey = null
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                showFormDialog = false,
                                directApproveOwnerPin = "",
                                banner = T05Banner(
                                    "Pengajuan pengeluaran non-sale tersimpan. Menunggu persetujuan OWNER.",
                                    MessageSeverity.SUCCESS
                                )
                            )
                        }
                        loadAll()
                    }
                    is DomainResult.Failure -> _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            banner = T05Banner(res.safeMessage, MessageSeverity.ERROR, res.code)
                        )
                    }
                }
            }
        }
    }

    fun openApproveDialog(record: NonSaleStockOutRecord) {
        activeApproveIdemKey = idempotencyKeyProvider()
        _uiState.update { it.copy(approveTarget = record, approveOwnerPin = "", banner = null) }
    }

    fun dismissApproveDialog() {
        _uiState.update { it.copy(approveTarget = null, approveOwnerPin = "") }
    }

    fun updateApprovePin(pin: String) {
        _uiState.update { it.copy(approveOwnerPin = pin.filter { ch -> ch.isDigit() }.take(8)) }
    }

    fun submitApprove() {
        val target = _uiState.value.approveTarget ?: return
        val pin = _uiState.value.approveOwnerPin
        if (pin.isBlank()) {
            _uiState.update { it.copy(banner = T05Banner("PIN pemilik wajib diisi.", MessageSeverity.WARNING)) }
            return
        }
        val idemKey = activeApproveIdemKey ?: idempotencyKeyProvider().also { activeApproveIdemKey = it }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            when (
                val res = deps.approveNonSaleStockOutUseCase(
                    session,
                    ApproveNonSaleStockOutInput(
                        idempotencyKey = idemKey,
                        nonSaleStockOutId = target.id,
                        ownerPin = pin.toCharArray()
                    )
                )
            ) {
                is DomainResult.Success -> {
                    activeApproveIdemKey = null
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            approveTarget = null,
                            approveOwnerPin = "",
                            banner = T05Banner(
                                "Pengeluaran non-sale disetujui & diposting melalui FIFO (NON_SALE_OUT).",
                                MessageSeverity.SUCCESS
                            )
                        )
                    }
                    loadAll()
                }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        approveOwnerPin = "",
                        banner = T05Banner(res.safeMessage, MessageSeverity.ERROR, res.code)
                    )
                }
            }
        }
    }

    fun openRejectDialog(record: NonSaleStockOutRecord) {
        _uiState.update { it.copy(rejectTarget = record, rejectReason = "", banner = null) }
    }

    fun dismissRejectDialog() {
        _uiState.update { it.copy(rejectTarget = null, rejectReason = "") }
    }

    fun updateRejectReason(reason: String) {
        _uiState.update { it.copy(rejectReason = reason) }
    }

    fun submitReject() {
        val target = _uiState.value.rejectTarget ?: return
        val reason = _uiState.value.rejectReason.trim()
        if (reason.isEmpty()) {
            _uiState.update { it.copy(banner = T05Banner("Alasan penolakan wajib diisi.", MessageSeverity.WARNING)) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            when (
                val res = deps.rejectNonSaleStockOutUseCase(
                    session,
                    RejectNonSaleStockOutInput(nonSaleStockOutId = target.id, reason = reason)
                )
            ) {
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            rejectTarget = null,
                            rejectReason = "",
                            banner = T05Banner("Pengajuan pengeluaran non-sale ditolak.", MessageSeverity.INFO)
                        )
                    }
                    loadAll()
                }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        banner = T05Banner(res.safeMessage, MessageSeverity.ERROR, res.code)
                    )
                }
            }
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(banner = null) }
    }

    class Factory(
        private val deps: T18Dependencies,
        private val session: SessionContext
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return T18NonSaleStockOutViewModel(deps, session) as T
        }
    }
}
