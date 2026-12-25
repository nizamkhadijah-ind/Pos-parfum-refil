package com.sumberbarokah.posparfumrefill.presentation.t18

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.domain.stockopname.ApproveStockOpnameInput
import com.sumberbarokah.posparfumrefill.domain.stockopname.CancelStockOpnameInput
import com.sumberbarokah.posparfumrefill.domain.stockopname.CompleteStockOpnameInput
import com.sumberbarokah.posparfumrefill.domain.stockopname.CreateStockOpnameInput
import com.sumberbarokah.posparfumrefill.domain.stockopname.RejectStockOpnameInput
import com.sumberbarokah.posparfumrefill.domain.stockopname.SaveStockOpnameCountsInput
import com.sumberbarokah.posparfumrefill.domain.stockopname.StockOpnameConstants
import com.sumberbarokah.posparfumrefill.domain.stockopname.StockOpnameCountEntry
import com.sumberbarokah.posparfumrefill.domain.stockopname.StockOpnameDetail
import com.sumberbarokah.posparfumrefill.domain.stockopname.StockOpnameStatus
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.t05.T05Banner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

class T18StockOpnameViewModel(
    private val deps: T18Dependencies,
    private val session: SessionContext,
    private val idempotencyKeyProvider: () -> String = { UUID.randomUUID().toString() }
) : ViewModel() {

    private val isOwner = session.role == UserRole.OWNER
    private val canApprove = isOwner &&
        session.hasPermission(StockOpnameConstants.PERMISSION_APPROVE_STOCK_OPNAME) &&
        session.hasPermission(StockOpnameConstants.PERMISSION_ADJUST_STOCK)
    private val canPerform = canApprove ||
        session.hasPermission(StockOpnameConstants.PERMISSION_PERFORM_STOCK_OPNAME)

    private val _uiState = MutableStateFlow(
        T18StockOpnameUiState(
            isOwner = isOwner,
            canPerform = canPerform,
            canApprove = canApprove
        )
    )
    val uiState: StateFlow<T18StockOpnameUiState> = _uiState.asStateFlow()

    private var activeCreateKey: String? = null
    private var activeApproveKey: String? = null

    fun loadList() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val res = deps.listStockOpnamesUseCase(session)) {
                is DomainResult.Success -> _uiState.update {
                    it.copy(isLoading = false, summaries = res.data)
                }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        banner = T05Banner(res.safeMessage, MessageSeverity.ERROR, res.code)
                    )
                }
            }
        }
    }

    fun selectStatusFilter(status: StockOpnameStatus?) {
        _uiState.update { it.copy(statusFilter = status) }
    }

    fun openDetail(stockOpnameId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val res = deps.getStockOpnameDetailUseCase(session, stockOpnameId)) {
                is DomainResult.Success -> applyDetailState(res.data, banner = null)
                is DomainResult.Failure -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        banner = T05Banner(res.safeMessage, MessageSeverity.ERROR, res.code)
                    )
                }
            }
        }
    }

    fun closeDetail() {
        _uiState.update {
            it.copy(
                selectedDetail = null,
                countInputs = emptyMap(),
                showApproveDialog = false,
                showRejectDialog = false,
                showCancelDialog = false,
                approveOwnerPin = "",
                positiveCostInputs = emptyMap()
            )
        }
        loadList()
    }

    fun openCreateDialog() {
        activeCreateKey = idempotencyKeyProvider()
        _uiState.update { it.copy(showCreateDialog = true, createReason = "", banner = null) }
    }

    fun dismissCreateDialog() {
        _uiState.update { it.copy(showCreateDialog = false, createReason = "") }
    }

    fun updateCreateReason(reason: String) {
        _uiState.update { it.copy(createReason = reason) }
    }

    fun submitCreateOpname() {
        val reason = _uiState.value.createReason.trim()
        if (reason.isEmpty()) {
            _uiState.update {
                it.copy(banner = T05Banner("Alasan memulai stock opname wajib diisi.", MessageSeverity.WARNING))
            }
            return
        }
        val idemKey = activeCreateKey ?: idempotencyKeyProvider().also { activeCreateKey = it }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            when (
                val res = deps.createStockOpnameUseCase(
                    session,
                    CreateStockOpnameInput(idempotencyKey = idemKey, reason = reason)
                )
            ) {
                is DomainResult.Success -> {
                    activeCreateKey = null
                    _uiState.update { it.copy(showCreateDialog = false, createReason = "", isSubmitting = false) }
                    applyDetailState(
                        res.data,
                        banner = T05Banner(
                            "Stock opname dimulai. Snapshot sistem tersimpan untuk ${res.data.lines.size} item.",
                            MessageSeverity.SUCCESS
                        )
                    )
                    loadList()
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

    fun updateCountInput(inventoryItemId: String, rawValue: String) {
        val filtered = rawValue.filter { it.isDigit() }
        _uiState.update { state ->
            state.copy(countInputs = state.countInputs + (inventoryItemId to filtered))
        }
    }

    fun saveDraftCounts() {
        val detail = _uiState.value.selectedDetail ?: return
        val entries = parseEnteredCounts(_uiState.value.countInputs)
        if (entries.isEmpty()) {
            _uiState.update {
                it.copy(banner = T05Banner("Masukkan minimal satu jumlah fisik sebelum menyimpan.", MessageSeverity.WARNING))
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            when (
                val res = deps.saveStockOpnameCountsUseCase(
                    session,
                    SaveStockOpnameCountsInput(stockOpnameId = detail.opname.id, counts = entries)
                )
            ) {
                is DomainResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false) }
                    applyDetailState(
                        res.data,
                        banner = T05Banner(
                            "Hasil hitung sementara tersimpan. Stok resmi belum berubah.",
                            MessageSeverity.SUCCESS
                        )
                    )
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

    fun completeCounting() {
        val detail = _uiState.value.selectedDetail ?: return
        val inputs = _uiState.value.countInputs
        val missingItems = detail.lines.filter { line ->
            inputs[line.inventoryItemId.value].isNullOrBlank() && line.physicalQuantity == null
        }
        if (missingItems.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    banner = T05Banner(
                        "Masih ada ${missingItems.size} item yang belum diisi jumlah fisiknya.",
                        MessageSeverity.WARNING
                    )
                )
            }
            return
        }
        val entries = detail.lines.mapNotNull { line ->
            val raw = inputs[line.inventoryItemId.value]
            val qty = raw?.toIntOrNull() ?: line.physicalQuantity
            qty?.let { StockOpnameCountEntry(line.inventoryItemId.value, it) }
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            when (
                val res = deps.completeStockOpnameUseCase(
                    session,
                    CompleteStockOpnameInput(stockOpnameId = detail.opname.id, counts = entries)
                )
            ) {
                is DomainResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false) }
                    applyDetailState(
                        res.data,
                        banner = T05Banner(
                            "Hitung fisik selesai & direkonsiliasi. Menunggu persetujuan OWNER.",
                            MessageSeverity.SUCCESS
                        )
                    )
                    loadList()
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

    fun openApproveDialog() {
        activeApproveKey = idempotencyKeyProvider()
        val detail = _uiState.value.selectedDetail ?: return
        val positiveDefaults = detail.lines
            .filter { (it.variance ?: 0) > 0 }
            .associate { it.inventoryItemId.value to "" }
        _uiState.update {
            it.copy(
                showApproveDialog = true,
                positiveCostInputs = positiveDefaults,
                approveNote = "",
                approveOwnerPin = "",
                banner = null
            )
        }
    }

    fun dismissApproveDialog() {
        _uiState.update {
            it.copy(showApproveDialog = false, approveOwnerPin = "", approveNote = "", positiveCostInputs = emptyMap())
        }
    }

    fun updatePositiveCostInput(inventoryItemId: String, rawValue: String) {
        val filtered = rawValue.filter { it.isDigit() }
        _uiState.update { state ->
            state.copy(positiveCostInputs = state.positiveCostInputs + (inventoryItemId to filtered))
        }
    }

    fun updateApproveNote(note: String) {
        _uiState.update { it.copy(approveNote = note) }
    }

    fun updateApproveOwnerPin(pin: String) {
        _uiState.update { it.copy(approveOwnerPin = pin.filter { ch -> ch.isDigit() }.take(8)) }
    }

    fun submitApproveOpname() {
        val state = _uiState.value
        val detail = state.selectedDetail ?: return
        val pin = state.approveOwnerPin
        if (pin.isBlank()) {
            _uiState.update { it.copy(banner = T05Banner("PIN pemilik wajib diisi untuk menyetujui opname.", MessageSeverity.WARNING)) }
            return
        }
        val positiveLines = detail.lines.filter { (it.variance ?: 0) > 0 }
        val costMap = mutableMapOf<String, Long>()
        for (line in positiveLines) {
            val raw = state.positiveCostInputs[line.inventoryItemId.value].orEmpty()
            val cost = raw.toLongOrNull()
            if (cost == null || cost <= 0L) {
                _uiState.update {
                    it.copy(
                        banner = T05Banner(
                            "Masukkan total nilai modal Rupiah (> 0) untuk selisih positif '${line.itemName}'.",
                            MessageSeverity.WARNING
                        )
                    )
                }
                return
            }
            costMap[line.inventoryItemId.value] = cost
        }
        val idemKey = activeApproveKey ?: idempotencyKeyProvider().also { activeApproveKey = it }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            when (
                val res = deps.approveStockOpnameUseCase(
                    session,
                    ApproveStockOpnameInput(
                        idempotencyKey = idemKey,
                        stockOpnameId = detail.opname.id,
                        positiveVarianceCostsIdr = costMap,
                        approvalNote = state.approveNote.trim().ifEmpty { null },
                        ownerPin = pin.toCharArray()
                    )
                )
            ) {
                is DomainResult.Success -> {
                    activeApproveKey = null
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            showApproveDialog = false,
                            approveOwnerPin = "",
                            approveNote = "",
                            positiveCostInputs = emptyMap()
                        )
                    }
                    applyDetailState(
                        res.data.detail,
                        banner = T05Banner(
                            "Stock opname disetujui. ${res.data.postedAdjustments.size} koreksi ledger berhasil diposting.",
                            MessageSeverity.SUCCESS
                        )
                    )
                    loadList()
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

    fun openRejectDialog() {
        _uiState.update { it.copy(showRejectDialog = true, rejectReason = "") }
    }

    fun dismissRejectDialog() {
        _uiState.update { it.copy(showRejectDialog = false, rejectReason = "") }
    }

    fun updateRejectReason(reason: String) {
        _uiState.update { it.copy(rejectReason = reason) }
    }

    fun submitRejectOpname() {
        val detail = _uiState.value.selectedDetail ?: return
        val reason = _uiState.value.rejectReason.trim()
        if (reason.isEmpty()) {
            _uiState.update { it.copy(banner = T05Banner("Alasan penolakan wajib diisi.", MessageSeverity.WARNING)) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            when (
                val res = deps.rejectStockOpnameUseCase(
                    session,
                    RejectStockOpnameInput(stockOpnameId = detail.opname.id, reason = reason)
                )
            ) {
                is DomainResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false, showRejectDialog = false, rejectReason = "") }
                    applyDetailState(
                        res.data,
                        banner = T05Banner("Stock opname ditolak tanpa mengubah stok resmi.", MessageSeverity.INFO)
                    )
                    loadList()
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

    fun openCancelDialog() {
        _uiState.update { it.copy(showCancelDialog = true, cancelReason = "") }
    }

    fun dismissCancelDialog() {
        _uiState.update { it.copy(showCancelDialog = false, cancelReason = "") }
    }

    fun updateCancelReason(reason: String) {
        _uiState.update { it.copy(cancelReason = reason) }
    }

    fun submitCancelOpname() {
        val detail = _uiState.value.selectedDetail ?: return
        val reason = _uiState.value.cancelReason.trim()
        if (reason.isEmpty()) {
            _uiState.update { it.copy(banner = T05Banner("Alasan pembatalan wajib diisi.", MessageSeverity.WARNING)) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            when (
                val res = deps.cancelStockOpnameUseCase(
                    session,
                    CancelStockOpnameInput(stockOpnameId = detail.opname.id, reason = reason)
                )
            ) {
                is DomainResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false, showCancelDialog = false, cancelReason = "") }
                    applyDetailState(
                        res.data,
                        banner = T05Banner("Stock opname dibatalkan tanpa mengubah stok resmi.", MessageSeverity.INFO)
                    )
                    loadList()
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

    private fun applyDetailState(detail: StockOpnameDetail, banner: T05Banner?) {
        val countMap = detail.lines.associate { line ->
            line.inventoryItemId.value to (line.physicalQuantity?.toString().orEmpty())
        }
        _uiState.update {
            it.copy(
                isLoading = false,
                selectedDetail = detail,
                countInputs = countMap,
                banner = banner ?: it.banner
            )
        }
    }

    private fun parseEnteredCounts(countInputs: Map<String, String>): List<StockOpnameCountEntry> =
        countInputs.entries.mapNotNull { (itemId, raw) ->
            val qty = raw.toIntOrNull() ?: return@mapNotNull null
            if (qty < 0) null else StockOpnameCountEntry(itemId, qty)
        }

    class Factory(
        private val deps: T18Dependencies,
        private val session: SessionContext
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return T18StockOpnameViewModel(deps, session) as T
        }
    }
}
