package com.sumberbarokah.posparfumrefill.presentation.t06

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sumberbarokah.posparfumrefill.domain.catalog.AliasNormalizer
import com.sumberbarokah.posparfumrefill.domain.catalog.CreateMasterInventoryItemUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryCategory
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryItemRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.CorrectPurchaseInput
import com.sumberbarokah.posparfumrefill.domain.inventory.CorrectPurchaseLineInput
import com.sumberbarokah.posparfumrefill.domain.inventory.CreateStockAdjustmentInput
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryCostConstants
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseCorrectionFieldCode
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseDetailResult
import com.sumberbarokah.posparfumrefill.domain.inventory.RecordPurchaseInput
import com.sumberbarokah.posparfumrefill.domain.inventory.RecordPurchaseLineInput
import com.sumberbarokah.posparfumrefill.domain.inventory.StockAdjustmentCategory
import com.sumberbarokah.posparfumrefill.domain.inventory.StockAdjustmentDirection
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.t04.T06InventoryDependencies
import com.sumberbarokah.posparfumrefill.presentation.t05.T05Banner
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class T06InventoryViewModel(
    private val deps: T06InventoryDependencies,
    private val session: SessionContext,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {

    private val _uiState = MutableStateFlow(T06InventoryUiState(session = session))
    val uiState: StateFlow<T06InventoryUiState> = _uiState.asStateFlow()

    private var pendingPreselectedPurchaseItemId: String? = null

    init {
        if (session.role == UserRole.OWNER) {
            loadAll()
        }
    }

    fun clearBanner() = _uiState.update { it.copy(banner = null) }

    fun dismissLastPurchaseSuccess() = _uiState.update { it.copy(lastPurchaseSuccess = null) }

    fun dismissLastAdjustmentSuccess() = _uiState.update { it.copy(lastAdjustmentSuccess = null) }

    fun closeTopDialog(): Boolean {
        val state = _uiState.value
        return when {
            state.alcoholForm != null -> {
                closeAlcoholForm()
                true
            }
            state.correctionDialog != null -> {
                closeCorrectionDialog()
                true
            }
            state.purchaseForm != null -> {
                if (state.purchaseForm.showConfirmation) {
                    backFromPurchaseConfirmation()
                } else {
                    closePurchaseForm()
                }
                true
            }
            state.adjustmentForm != null -> {
                closeStockAdjustmentForm()
                true
            }
            else -> false
        }
    }

    fun loadAll() {
        if (session.role != UserRole.OWNER) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    banner = T05Banner("Menu Manajemen Stok khusus Pemilik Toko (OWNER).", MessageSeverity.WARNING)
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, purchaseError = null, stockError = null) }
            val itemsRes = withContext(ioDispatcher) { deps.listInventoryItemsUseCase.execute(session) }
            val suppliersRes = withContext(ioDispatcher) { deps.listSuppliersUseCase.execute(session) }
            val purchasesRes = withContext(ioDispatcher) { deps.listPurchasesUseCase.execute(session) }
            val balancesRes = withContext(ioDispatcher) { deps.getInventoryBalancesUseCase.execute(session, true) }
            val selectedItem = _uiState.value.selectedItemFilterId
            val ledgerRes = withContext(ioDispatcher) { deps.getInventoryLedgerUseCase.execute(session, selectedItem, 200) }
            val adjRes = withContext(ioDispatcher) { deps.getStockAdjustmentHistoryUseCase.execute(session, selectedItem) }

            _uiState.update { prev ->
                val activeItems = (itemsRes as? DomainResult.Success)?.data ?: prev.activeItems
                val suppliers = (suppliersRes as? DomainResult.Success)?.data ?: prev.suppliers
                val purchases = (purchasesRes as? DomainResult.Success)?.data ?: prev.purchases
                val balances = (balancesRes as? DomainResult.Success)?.data ?: prev.balances
                val ledgers = (ledgerRes as? DomainResult.Success)?.data ?: prev.ledgerEntries
                val adjustments = (adjRes as? DomainResult.Success)?.data?.adjustments ?: prev.adjustmentHistory

                val purchaseErr = (purchasesRes as? DomainResult.Failure)?.safeMessage
                val stockErr = (balancesRes as? DomainResult.Failure)?.safeMessage
                    ?: (ledgerRes as? DomainResult.Failure)?.safeMessage
                    ?: (adjRes as? DomainResult.Failure)?.safeMessage

                val catalogSelectableIds = activeItems
                    .filter { it.isActive && it.productId != null && it.productId.value.isNotBlank() }
                    .map { it.id.value }
                    .toSet()
                val targetId = pendingPreselectedPurchaseItemId
                val updatedForm = if (prev.purchaseForm != null) {
                    val matched = targetId?.let { id ->
                        activeItems.firstOrNull {
                            it.isActive && it.productId != null && it.productId.value.isNotBlank() && it.id.value == id
                        }
                    }
                    if (matched != null) {
                        pendingPreselectedPurchaseItemId = null
                        val updatedLines = prev.purchaseForm.lines.mapIndexed { idx, line ->
                            if (idx == 0) {
                                line.copy(
                                    inventoryTypeFilter = PurchaseInventoryTypeFilter.fromCategoryOrDefault(matched.inventoryCategory),
                                    inventoryItemId = matched.id.value,
                                    itemName = matched.itemName,
                                    unitType = matched.unitType
                                )
                            } else {
                                line
                            }
                        }
                        val nextForm = prev.purchaseForm.copy(lines = updatedLines)
                        nextForm.copy(preview = T06PreviewCalculator.recalculatePurchasePreview(nextForm))
                    } else if (itemsRes is DomainResult.Success) {
                        var cleared = false
                        val sanitizedLines = prev.purchaseForm.lines.map { line ->
                            val selectedId = line.inventoryItemId
                            if (selectedId != null && selectedId !in catalogSelectableIds) {
                                cleared = true
                                line.copy(
                                    inventoryItemId = null,
                                    itemName = "",
                                    unitType = line.inventoryTypeFilter?.lockedUnit ?: line.unitType
                                )
                            } else {
                                line
                            }
                        }
                        if (cleared) {
                            val nextForm = prev.purchaseForm.copy(lines = sanitizedLines, showConfirmation = false)
                            nextForm.copy(preview = T06PreviewCalculator.recalculatePurchasePreview(nextForm))
                        } else {
                            prev.purchaseForm
                        }
                    } else {
                        prev.purchaseForm
                    }
                } else {
                    null
                }

                val syncedAdjustmentForm = prev.adjustmentForm?.let { adj ->
                    val currentId = adj.inventoryItemId
                    if (currentId != null) {
                        val updatedRemaining = balances.firstOrNull { it.item.id.value == currentId }?.totalRemainingQuantity
                        if (updatedRemaining != null && updatedRemaining != adj.currentRemainingQuantity) {
                            adj.copy(currentRemainingQuantity = updatedRemaining)
                        } else {
                            adj
                        }
                    } else {
                        adj
                    }
                }

                prev.copy(
                    isLoading = false,
                    activeItems = activeItems,
                    suppliers = suppliers,
                    purchases = purchases,
                    purchaseError = purchaseErr,
                    balances = balances,
                    ledgerEntries = ledgers,
                    adjustmentHistory = adjustments,
                    stockError = stockErr,
                    purchaseForm = updatedForm,
                    adjustmentForm = syncedAdjustmentForm
                )
            }
        }
    }

    fun selectStockTab(tab: StockScreenTab) {
        _uiState.update { it.copy(stockTab = tab) }
    }

    fun selectItemFilter(itemId: String?) {
        _uiState.update { it.copy(selectedItemFilterId = itemId, isLoading = true) }
        viewModelScope.launch {
            val ledgerRes = withContext(ioDispatcher) { deps.getInventoryLedgerUseCase.execute(session, itemId, 200) }
            val adjRes = withContext(ioDispatcher) { deps.getStockAdjustmentHistoryUseCase.execute(session, itemId) }
            _uiState.update { prev ->
                prev.copy(
                    isLoading = false,
                    ledgerEntries = (ledgerRes as? DomainResult.Success)?.data ?: prev.ledgerEntries,
                    adjustmentHistory = (adjRes as? DomainResult.Success)?.data?.adjustments ?: prev.adjustmentHistory,
                    stockError = (ledgerRes as? DomainResult.Failure)?.safeMessage
                        ?: (adjRes as? DomainResult.Failure)?.safeMessage
                )
            }
        }
    }

    fun openPurchaseDetail(purchaseId: String) {
        if (!ensureOwnerPermission(InventoryCostConstants.PERMISSION_MANAGE_PURCHASES)) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingDetail = true) }
            val res = withContext(ioDispatcher) { deps.getPurchaseDetailUseCase.execute(session, purchaseId) }
            when (res) {
                is DomainResult.Success -> _uiState.update {
                    it.copy(isLoadingDetail = false, selectedPurchaseDetail = res.data)
                }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(
                        isLoadingDetail = false,
                        banner = T05Banner(T06PreviewCalculator.mapDomainErrorMessage(res), MessageSeverity.ERROR, res.code)
                    )
                }
            }
        }
    }

    fun closePurchaseDetail() {
        _uiState.update { it.copy(selectedPurchaseDetail = null, correctionDialog = null) }
    }

    // ---- Purchase Receiving Form ----

    fun openPurchaseForm(preselectedItemId: String? = null) {
        if (!ensureOwnerPermission(InventoryCostConstants.PERMISSION_MANAGE_PURCHASES)) return
        val activeItems = _uiState.value.activeItems
        val matchedItem = preselectedItemId?.let { targetId ->
            activeItems.firstOrNull {
                it.isActive && it.productId != null && it.productId.value.isNotBlank() && it.id.value == targetId
            }
        }
        pendingPreselectedPurchaseItemId = if (preselectedItemId != null && matchedItem == null) {
            preselectedItemId
        } else {
            null
        }
        val initialLine = if (matchedItem != null) {
            PurchaseFormLineDraft(
                inventoryTypeFilter = PurchaseInventoryTypeFilter.fromCategoryOrDefault(matchedItem.inventoryCategory),
                inventoryItemId = matchedItem.id.value,
                itemName = matchedItem.itemName,
                unitType = matchedItem.unitType
            )
        } else {
            PurchaseFormLineDraft(
                inventoryTypeFilter = null
            )
        }
        val form = PurchaseFormState(lines = listOf(initialLine))
        _uiState.update {
            it.copy(
                purchaseForm = form.copy(preview = T06PreviewCalculator.recalculatePurchasePreview(form)),
                lastPurchaseSuccess = null
            )
        }
    }

    fun closePurchaseForm() {
        if (_uiState.value.isSubmitting) return
        pendingPreselectedPurchaseItemId = null
        _uiState.update { it.copy(purchaseForm = null) }
    }

    // ---- Master Item Form (Alkohol, DPG, Fixative = ML; Lainnya = PCS) ----

    fun openAlcoholForm(targetPurchaseLineDraftId: String? = null) {
        openMasterItemForm(InventoryCategory.ALCOHOL, targetPurchaseLineDraftId)
    }

    fun openMasterItemForm(
        category: InventoryCategory = InventoryCategory.ALCOHOL,
        targetPurchaseLineDraftId: String? = null
    ) {
        if (!ensureOwnerPermission("MANAGE_LOCAL_CATALOG")) return
        val validCategory = if (category in CreateMasterInventoryItemUseCase.ALLOWED_MASTER_CATEGORIES) {
            category
        } else {
            InventoryCategory.ALCOHOL
        }
        _uiState.update {
            it.copy(
                alcoholForm = AlcoholItemFormState(
                    category = validCategory,
                    targetPurchaseLineDraftId = targetPurchaseLineDraftId
                )
            )
        }
    }

    fun updateMasterItemCategory(category: InventoryCategory) {
        if (category !in CreateMasterInventoryItemUseCase.ALLOWED_MASTER_CATEGORIES) return
        _uiState.update { state ->
            val form = state.alcoholForm ?: return@update state
            state.copy(alcoholForm = form.copy(category = category, fieldError = null))
        }
    }

    fun closeAlcoholForm() {
        if (_uiState.value.isSubmitting) return
        _uiState.update { it.copy(alcoholForm = null) }
    }

    fun updateAlcoholName(nameRaw: String) {
        _uiState.update { state ->
            val form = state.alcoholForm ?: return@update state
            state.copy(alcoholForm = form.copy(nameRaw = nameRaw, fieldError = null))
        }
    }

    fun submitAlcoholForm() {
        val state = _uiState.value
        if (state.isSubmitting) return
        val form = state.alcoholForm ?: return
        val categoryLabel = CreateMasterInventoryItemUseCase.categoryDisplayName(form.category)
        val cleaned = AliasNormalizer.cleanDisplayText(form.nameRaw)
        if (cleaned.isEmpty()) {
            _uiState.update {
                it.copy(alcoholForm = form.copy(fieldError = "Nama item $categoryLabel wajib diisi."))
            }
            return
        }
        val masterUseCase = deps.createMasterInventoryItemUseCase
        val legacyAlcoholUseCase = deps.createAlcoholInventoryItemUseCase
        if (masterUseCase == null && (form.category != InventoryCategory.ALCOHOL || legacyAlcoholUseCase == null)) {
            _uiState.update {
                it.copy(
                    alcoholForm = form.copy(fieldError = "Layanan tambah master item $categoryLabel belum tersedia.")
                )
            }
            return
        }

        _uiState.update { it.copy(isSubmitting = true) }
        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                if (masterUseCase != null) {
                    masterUseCase.execute(session, form.category, cleaned)
                } else {
                    legacyAlcoholUseCase!!.execute(session, cleaned)
                }
            }
            when (result) {
                is DomainResult.Success -> {
                    val createdInv = result.data.linkedInventoryItem
                    val createdUnitShort = createdInv?.let { unitTypeShortLabel(it.unitType) } ?: unitTypeShortLabel(form.lockedUnit)
                    _uiState.update { prev ->
                        val nextPurchaseForm = if (prev.purchaseForm != null && createdInv != null) {
                            val targetDraftId = form.targetPurchaseLineDraftId
                            val mappedFilter = PurchaseInventoryTypeFilter.fromCategoryOrDefault(createdInv.inventoryCategory)
                            val updatedLines = if (targetDraftId != null && prev.purchaseForm.lines.any { it.draftId == targetDraftId }) {
                                prev.purchaseForm.lines.map { line ->
                                    if (line.draftId == targetDraftId) {
                                        line.copy(
                                            inventoryTypeFilter = mappedFilter,
                                            searchQuery = "",
                                            inventoryItemId = createdInv.id.value,
                                            itemName = createdInv.itemName,
                                            unitType = createdInv.unitType
                                        )
                                    } else {
                                        line
                                    }
                                }
                            } else if (prev.purchaseForm.lines.size == 1 &&
                                prev.purchaseForm.lines.single().inventoryItemId.isNullOrBlank() &&
                                prev.purchaseForm.lines.single().quantityRaw.isBlank()
                            ) {
                                val only = prev.purchaseForm.lines.single()
                                listOf(
                                    only.copy(
                                        inventoryTypeFilter = mappedFilter,
                                        searchQuery = "",
                                        inventoryItemId = createdInv.id.value,
                                        itemName = createdInv.itemName,
                                        unitType = createdInv.unitType
                                    )
                                )
                            } else {
                                prev.purchaseForm.lines
                            }
                            val rebuilt = prev.purchaseForm.copy(
                                lines = updatedLines,
                                fieldErrors = prev.purchaseForm.fieldErrors.filterKeys { key ->
                                    targetDraftId == null || (key != "${targetDraftId}_item" && key != "${targetDraftId}_type")
                                }
                            )
                            rebuilt.copy(preview = T06PreviewCalculator.recalculatePurchasePreview(rebuilt))
                        } else {
                            prev.purchaseForm
                        }

                        val mergedActiveItems = if (createdInv != null && prev.activeItems.none { it.id == createdInv.id }) {
                            (prev.activeItems + createdInv).sortedBy { it.itemName.lowercase() }
                        } else {
                            prev.activeItems
                        }

                        prev.copy(
                            isSubmitting = false,
                            alcoholForm = null,
                            activeItems = mergedActiveItems,
                            purchaseForm = nextPurchaseForm,
                            inventoryCatalogVersion = prev.inventoryCatalogVersion + 1,
                            banner = T05Banner(
                                "Master item $categoryLabel \"${result.data.product.productName}\" berhasil ditambahkan ($createdUnitShort).",
                                MessageSeverity.SUCCESS
                            )
                        )
                    }
                    loadAll()
                }
                is DomainResult.Failure -> {
                    _uiState.update { prev ->
                        prev.copy(
                            isSubmitting = false,
                            alcoholForm = prev.alcoholForm?.copy(fieldError = result.safeMessage)
                        )
                    }
                }
            }
        }
    }

    fun updatePurchaseHeader(
        purchaseNumber: String? = null,
        additionalCost: String? = null,
        notes: String? = null,
        supplierSnapshot: String? = null
    ) {
        updatePurchaseForm { form ->
            form.copy(
                purchaseNumberRaw = purchaseNumber ?: form.purchaseNumberRaw,
                additionalCostRaw = additionalCost ?: form.additionalCostRaw,
                notesRaw = notes ?: form.notesRaw,
                supplierNameSnapshotRaw = supplierSnapshot ?: form.supplierNameSnapshotRaw,
                fieldErrors = form.fieldErrors - "additional_cost" - "purchase_number"
            )
        }
    }

    fun selectPurchaseSupplier(supplierId: String?) {
        val supplier = supplierId?.let { id -> _uiState.value.suppliers.firstOrNull { it.id == id } }
        updatePurchaseForm { form ->
            form.copy(
                selectedSupplierId = supplier?.id,
                supplierNameSnapshotRaw = supplier?.supplierName ?: if (supplierId == null) "" else form.supplierNameSnapshotRaw
            )
        }
    }

    fun addPurchaseLine() {
        updatePurchaseForm { form ->
            val next = PurchaseFormLineDraft(
                inventoryTypeFilter = null
            )
            form.copy(lines = form.lines + next, showConfirmation = false)
        }
    }

    fun selectPurchaseLineType(draftId: String, typeFilter: PurchaseInventoryTypeFilter) {
        updatePurchaseForm { form ->
            form.copy(
                lines = form.lines.map { line ->
                    if (line.draftId == draftId) {
                        val sameFilter = line.inventoryTypeFilter == typeFilter
                        if (sameFilter) {
                            line
                        } else {
                            line.copy(
                                inventoryTypeFilter = typeFilter,
                                searchQuery = "",
                                inventoryItemId = null,
                                itemName = "",
                                unitType = typeFilter.lockedUnit,
                                quantityRaw = ""
                            )
                        }
                    } else {
                        line
                    }
                },
                fieldErrors = form.fieldErrors.filterKeys { !it.startsWith(draftId) } - "lines",
                showConfirmation = false
            )
        }
    }

    fun updatePurchaseLineSearch(draftId: String, query: String) {
        updatePurchaseForm { form ->
            form.copy(
                lines = form.lines.map { line ->
                    if (line.draftId == draftId) line.copy(searchQuery = query) else line
                }
            )
        }
    }

    fun removePurchaseLine(draftId: String) {
        updatePurchaseForm { form ->
            if (form.lines.size <= 1) form else form.copy(
                lines = form.lines.filterNot { it.draftId == draftId },
                showConfirmation = false
            )
        }
    }

    fun selectPurchaseLineItem(draftId: String, item: InventoryItemRecord) {
        if (!item.isActive || item.productId == null || item.productId.value.isBlank()) return
        updatePurchaseForm { form ->
            form.copy(
                lines = form.lines.map { line ->
                    if (line.draftId == draftId) {
                        line.copy(
                            inventoryTypeFilter = PurchaseInventoryTypeFilter.fromCategoryOrDefault(item.inventoryCategory),
                            inventoryItemId = item.id.value,
                            itemName = item.itemName,
                            unitType = item.unitType
                        )
                    } else {
                        line
                    }
                },
                fieldErrors = form.fieldErrors - "${draftId}_item" - "lines"
            )
        }
    }

    fun updatePurchaseLineFields(draftId: String, quantity: String? = null, purchasePriceTotal: String? = null) {
        updatePurchaseForm { form ->
            form.copy(
                lines = form.lines.map { line ->
                    if (line.draftId == draftId) {
                        line.copy(
                            quantityRaw = quantity ?: line.quantityRaw,
                            purchasePriceTotalRaw = purchasePriceTotal ?: line.purchasePriceTotalRaw
                        )
                    } else {
                        line
                    }
                },
                fieldErrors = form.fieldErrors.filterKeys { !it.startsWith(draftId) }
            )
        }
    }

    fun reviewPurchaseForm() {
        val form = _uiState.value.purchaseForm ?: return
        val errors = validatePurchaseFormDraft(form)
        if (errors.isNotEmpty()) {
            _uiState.update { it.copy(purchaseForm = form.copy(fieldErrors = errors, showConfirmation = false)) }
            return
        }
        _uiState.update { it.copy(purchaseForm = form.copy(fieldErrors = emptyMap(), showConfirmation = true)) }
    }

    fun backFromPurchaseConfirmation() {
        _uiState.update { state ->
            state.copy(purchaseForm = state.purchaseForm?.copy(showConfirmation = false))
        }
    }

    fun submitPurchase() {
        val state = _uiState.value
        if (state.isSubmitting) return
        val form = state.purchaseForm ?: return
        val errors = validatePurchaseFormDraft(form)
        if (errors.isNotEmpty()) {
            _uiState.update { it.copy(purchaseForm = form.copy(fieldErrors = errors, showConfirmation = false)) }
            return
        }
        val addCost = form.additionalCostRaw.trim().ifEmpty { "0" }.toLong()
        val lineInputs = form.lines.map { draft ->
            RecordPurchaseLineInput(
                inventoryItemId = draft.inventoryItemId!!,
                quantity = draft.quantityRaw.trim().toInt(),
                unitType = draft.unitType,
                purchasePriceTotal = draft.purchasePriceTotalRaw.trim().toLong()
            )
        }
        val input = RecordPurchaseInput(
            idempotencyKey = form.idempotencyKey,
            purchaseNumber = form.purchaseNumberRaw.trim().takeIf { it.isNotEmpty() },
            supplierId = form.selectedSupplierId,
            supplierNameSnapshot = form.supplierNameSnapshotRaw.trim().takeIf { it.isNotEmpty() },
            purchaseAtEpochMillis = deps.clockProvider.nowEpochMillis(),
            additionalCost = addCost,
            notes = form.notesRaw.trim().takeIf { it.isNotEmpty() },
            lines = lineInputs
        )

        _uiState.update { it.copy(isSubmitting = true) }
        viewModelScope.launch {
            val result = withContext(ioDispatcher) { deps.recordPurchaseUseCase.execute(session, input) }
            when (result) {
                is DomainResult.Success -> {
                    val data = result.data
                    val totalAcq = data.lines.sumOf { it.purchaseLine.acquisitionCostTotal }
                    val summary = PurchaseSuccessSummary(
                        purchaseId = data.purchase.id,
                        purchaseNumber = data.purchase.purchaseNumber,
                        status = data.purchase.status,
                        lineCount = data.lines.size,
                        grandTotalAcquisitionCost = totalAcq
                    )
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            purchaseForm = null,
                            lastPurchaseSuccess = summary,
                            inventoryCatalogVersion = it.inventoryCatalogVersion + 1,
                            banner = T05Banner(
                                "Nota ${data.purchase.purchaseNumber} berhasil disimpan (${data.purchase.status}).",
                                MessageSeverity.SUCCESS
                            )
                        )
                    }
                    loadAll()
                }
                is DomainResult.Failure -> {
                    _uiState.update { prev ->
                        val nextKey = if (result.retryable) form.idempotencyKey else UUID.randomUUID().toString()
                        prev.copy(
                            isSubmitting = false,
                            purchaseForm = prev.purchaseForm?.copy(
                                idempotencyKey = nextKey,
                                showConfirmation = false,
                                fieldErrors = mapPurchaseBackendErrors(result)
                            ),
                            banner = T05Banner(T06PreviewCalculator.mapDomainErrorMessage(result), MessageSeverity.ERROR, result.code)
                        )
                    }
                }
            }
        }
    }

    // ---- Purchase Correction Dialog ----

    fun openCorrectionDialog(detail: PurchaseDetailResult) {
        if (!ensureOwnerPermission(InventoryCostConstants.PERMISSION_MANAGE_PURCHASES)) return
        val drafts = detail.linesWithItemInfo.map { lineView ->
            val line = lineView.snapshot.purchaseLine
            CorrectionLineDraft(
                purchaseLineId = line.id,
                itemName = lineView.itemName,
                unitType = line.unitType,
                originalQuantity = line.quantity,
                effectiveQuantity = lineView.snapshot.effectiveQuantity,
                consumedQuantity = lineView.snapshot.consumedQuantity,
                originalPurchasePriceTotal = line.purchasePriceTotal,
                effectivePurchasePriceTotal = lineView.snapshot.effectivePurchasePriceTotal,
                newQuantityRaw = lineView.snapshot.effectiveQuantity.toString(),
                newPurchasePriceTotalRaw = lineView.snapshot.effectivePurchasePriceTotal.toString()
            )
        }
        val dialog = PurchaseCorrectionDialogState(
            purchaseId = detail.history.originalPurchase.id,
            purchaseNumber = detail.history.originalPurchase.purchaseNumber,
            initialSupplierSnapshot = detail.history.effectiveSupplierNameSnapshot,
            initialNotes = detail.history.effectiveNotes,
            supplierNameSnapshotRaw = detail.history.effectiveSupplierNameSnapshot.orEmpty(),
            notesRaw = detail.history.effectiveNotes.orEmpty(),
            lineDrafts = drafts
        )
        _uiState.update { it.copy(correctionDialog = dialog) }
    }

    fun closeCorrectionDialog() {
        if (_uiState.value.isSubmitting) return
        _uiState.update { it.copy(correctionDialog = null) }
    }

    fun updateCorrectionHeader(
        supplierNameSnapshot: String? = null,
        notes: String? = null,
        reason: String? = null,
        ownerPin: String? = null
    ) {
        _uiState.update { state ->
            val dialog = state.correctionDialog ?: return@update state
            state.copy(
                correctionDialog = dialog.copy(
                    supplierNameSnapshotRaw = supplierNameSnapshot ?: dialog.supplierNameSnapshotRaw,
                    notesRaw = notes ?: dialog.notesRaw,
                    reasonRaw = reason ?: dialog.reasonRaw,
                    ownerPinRaw = ownerPin ?: dialog.ownerPinRaw,
                    fieldErrors = dialog.fieldErrors - "reason" - "owner_pin" - "correction"
                )
            )
        }
    }

    fun updateCorrectionLine(
        purchaseLineId: String,
        newQuantityRaw: String? = null,
        newPurchasePriceTotalRaw: String? = null
    ) {
        _uiState.update { state ->
            val dialog = state.correctionDialog ?: return@update state
            val updatedDrafts = dialog.lineDrafts.map { line ->
                if (line.purchaseLineId == purchaseLineId) {
                    line.copy(
                        newQuantityRaw = newQuantityRaw ?: line.newQuantityRaw,
                        newPurchasePriceTotalRaw = newPurchasePriceTotalRaw ?: line.newPurchasePriceTotalRaw
                    )
                } else {
                    line
                }
            }
            state.copy(
                correctionDialog = dialog.copy(
                    lineDrafts = updatedDrafts,
                    consumedWarning = T06PreviewCalculator.computeConsumedWarning(updatedDrafts),
                    fieldErrors = dialog.fieldErrors.filterKeys { !it.startsWith(purchaseLineId) && it != "correction" }
                )
            )
        }
    }

    fun submitCorrection() {
        val state = _uiState.value
        if (state.isSubmitting) return
        val dialog = state.correctionDialog ?: return
        val errors = mutableMapOf<String, String>()
        if (dialog.reasonRaw.trim().isEmpty()) {
            errors["reason"] = "Alasan koreksi wajib diisi."
        }
        if (dialog.ownerPinRaw.trim().length < 6) {
            errors["owner_pin"] = "PIN pemilik minimal 6 digit wajib diisi."
        }

        val lineInputs = mutableListOf<CorrectPurchaseLineInput>()
        dialog.lineDrafts.forEach { draft ->
            val qty = draft.newQuantityRaw.trim().toIntOrNull()
            if (qty == null || qty <= 0) {
                errors["${draft.purchaseLineId}_qty"] = "Kuantitas baru harus > 0."
            } else if (qty != draft.effectiveQuantity) {
                lineInputs.add(
                    CorrectPurchaseLineInput(
                        purchaseLineId = draft.purchaseLineId,
                        fieldCode = PurchaseCorrectionFieldCode.QUANTITY,
                        newQuantity = qty
                    )
                )
            }
            val price = draft.newPurchasePriceTotalRaw.trim().toLongOrNull()
            if (price == null || price < 0L) {
                errors["${draft.purchaseLineId}_price"] = "Harga beli baru harus >= 0."
            } else if (price != draft.effectivePurchasePriceTotal) {
                lineInputs.add(
                    CorrectPurchaseLineInput(
                        purchaseLineId = draft.purchaseLineId,
                        fieldCode = PurchaseCorrectionFieldCode.PURCHASE_PRICE_TOTAL,
                        newPurchasePriceTotal = price
                    )
                )
            }
        }

        val nextSupplier = dialog.supplierNameSnapshotRaw.trim().takeIf { it.isNotEmpty() }
        val supplierChanged = nextSupplier != dialog.initialSupplierSnapshot?.trim()?.takeIf { it.isNotEmpty() }
        val nextNotes = dialog.notesRaw.trim().takeIf { it.isNotEmpty() }
        val notesChanged = nextNotes != dialog.initialNotes?.trim()?.takeIf { it.isNotEmpty() }
        if (!supplierChanged && !notesChanged && lineInputs.isEmpty()) {
            errors["correction"] = "Belum ada perubahan kuantitas, harga, supplier, atau catatan."
        }

        if (errors.isNotEmpty()) {
            _uiState.update { it.copy(correctionDialog = dialog.copy(fieldErrors = errors)) }
            return
        }

        val pinChars = dialog.ownerPinRaw.trim().toCharArray()
        val input = CorrectPurchaseInput(
            idempotencyKey = dialog.idempotencyKey,
            purchaseId = dialog.purchaseId,
            reason = dialog.reasonRaw.trim(),
            ownerPin = pinChars,
            updateSupplierSnapshot = supplierChanged,
            newSupplierNameSnapshot = if (supplierChanged) nextSupplier else null,
            updateNotes = notesChanged,
            newNotes = if (notesChanged) nextNotes else null,
            lines = lineInputs
        )

        _uiState.update { it.copy(isSubmitting = true) }
        viewModelScope.launch {
            val result = try {
                withContext(ioDispatcher) { deps.correctPurchaseUseCase.execute(session, input) }
            } finally {
                pinChars.fill('\u0000')
            }

            when (result) {
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            correctionDialog = null,
                            inventoryCatalogVersion = it.inventoryCatalogVersion + 1,
                            banner = T05Banner(
                                "Koreksi ${result.data.correction.correctionNumber} diterapkan (${result.data.correction.status.name}).",
                                MessageSeverity.SUCCESS
                            )
                        )
                    }
                    openPurchaseDetail(dialog.purchaseId)
                    loadAll()
                }
                is DomainResult.Failure -> {
                    val rotatedKey = if (result.retryable) dialog.idempotencyKey else UUID.randomUUID().toString()
                    _uiState.update { prev ->
                        prev.copy(
                            isSubmitting = false,
                            correctionDialog = prev.correctionDialog?.copy(
                                idempotencyKey = rotatedKey,
                                ownerPinRaw = "",
                                fieldErrors = prev.correctionDialog.fieldErrors + mapOf("correction" to result.safeMessage)
                            ),
                            banner = T05Banner(T06PreviewCalculator.mapDomainErrorMessage(result), MessageSeverity.ERROR, result.code)
                        )
                    }
                    // Refresh purchase detail so rejected correction entries appear in traceable history
                    openPurchaseDetail(dialog.purchaseId)
                }
            }
        }
    }

    // ---- Stock Adjustment Form ----

    fun openStockAdjustmentPage(forceReset: Boolean = false) {
        if (!ensureOwnerPermission(InventoryCostConstants.PERMISSION_ADJUST_STOCK)) return
        if (!forceReset && _uiState.value.adjustmentForm != null) return
        _uiState.update {
            it.copy(
                adjustmentForm = StockAdjustmentFormState(),
                lastAdjustmentSuccess = if (forceReset) null else it.lastAdjustmentSuccess
            )
        }
    }

    fun openStockAdjustmentForm(preselectedItemId: String? = null) {
        if (!ensureOwnerPermission(InventoryCostConstants.PERMISSION_ADJUST_STOCK)) return
        val items = _uiState.value.activeItems.filter { it.isActive }
        val chosen = preselectedItemId?.let { id -> items.firstOrNull { it.id.value == id } }
        val remainingQty = chosen?.let { item ->
            _uiState.value.balances.firstOrNull { it.item.id == item.id }?.totalRemainingQuantity ?: 0
        } ?: 0

        _uiState.update {
            it.copy(
                adjustmentForm = StockAdjustmentFormState(
                    inventoryItemId = chosen?.id?.value,
                    itemName = chosen?.itemName.orEmpty(),
                    unitType = chosen?.unitType ?: com.sumberbarokah.posparfumrefill.domain.model.UnitType.ML,
                    currentRemainingQuantity = remainingQty
                ),
                lastAdjustmentSuccess = null
            )
        }
    }

    fun closeStockAdjustmentForm() {
        if (_uiState.value.isSubmitting) return
        _uiState.update { it.copy(adjustmentForm = null) }
    }

    fun updateAdjustmentSearchQuery(query: String) {
        _uiState.update { state ->
            val form = state.adjustmentForm ?: return@update state
            state.copy(adjustmentForm = form.copy(searchQuery = query))
        }
    }

    fun selectAdjustmentItem(item: InventoryItemRecord) {
        val remaining = _uiState.value.balances.firstOrNull { it.item.id == item.id }?.totalRemainingQuantity ?: 0
        _uiState.update { state ->
            val form = state.adjustmentForm ?: return@update state
            state.copy(
                adjustmentForm = form.copy(
                    inventoryItemId = item.id.value,
                    itemName = item.itemName,
                    unitType = item.unitType,
                    currentRemainingQuantity = remaining,
                    showConfirmation = false,
                    fieldErrors = form.fieldErrors - "inventory_item_id" - "quantity"
                )
            )
        }
    }

    fun selectAdjustmentDirection(direction: StockAdjustmentDirection) {
        _uiState.update { state ->
            val form = state.adjustmentForm ?: return@update state
            val nextCategory = if (form.category.supportsDirection(direction)) {
                form.category
            } else {
                StockAdjustmentCategory.RECORDING_ERROR
            }
            state.copy(
                adjustmentForm = form.copy(
                    direction = direction,
                    category = nextCategory,
                    acquisitionCostTotalRaw = if (direction == StockAdjustmentDirection.OUT) "" else form.acquisitionCostTotalRaw,
                    showConfirmation = false,
                    fieldErrors = form.fieldErrors - "acquisition_cost_total" - "direction" - "reason_category" - "quantity"
                )
            )
        }
    }

    fun selectAdjustmentCategory(category: StockAdjustmentCategory) {
        _uiState.update { state ->
            val form = state.adjustmentForm ?: return@update state
            if (!category.supportsDirection(form.direction)) return@update state
            state.copy(
                adjustmentForm = form.copy(
                    category = category,
                    showConfirmation = false,
                    fieldErrors = form.fieldErrors - "reason_category"
                )
            )
        }
    }

    fun updateAdjustmentFields(
        quantityRaw: String? = null,
        acquisitionCostTotalRaw: String? = null,
        reasonDetailRaw: String? = null,
        ownerPinRaw: String? = null
    ) {
        _uiState.update { state ->
            val form = state.adjustmentForm ?: return@update state
            state.copy(
                adjustmentForm = form.copy(
                    quantityRaw = quantityRaw ?: form.quantityRaw,
                    acquisitionCostTotalRaw = if (form.direction == StockAdjustmentDirection.OUT) "" else (acquisitionCostTotalRaw ?: form.acquisitionCostTotalRaw),
                    reasonDetailRaw = reasonDetailRaw ?: form.reasonDetailRaw,
                    ownerPinRaw = ownerPinRaw ?: form.ownerPinRaw,
                    showConfirmation = false,
                    fieldErrors = form.fieldErrors - "quantity" - "acquisition_cost_total" - "reason_detail" - "owner_pin"
                )
            )
        }
    }

    private fun validateAdjustmentForm(form: StockAdjustmentFormState): Map<String, String> {
        val errors = mutableMapOf<String, String>()
        if (form.inventoryItemId.isNullOrBlank()) errors["inventory_item_id"] = "Pilih item inventori."
        val qty = form.quantityRaw.trim().toIntOrNull()
        if (qty == null || qty <= 0) {
            errors["quantity"] = "Kuantitas harus bilangan bulat > 0."
        } else if (form.direction == StockAdjustmentDirection.OUT && qty > form.currentRemainingQuantity) {
            errors["quantity"] = "Stok tidak mencukupi (tersedia ${form.currentRemainingQuantity} ${unitTypeShortLabel(form.unitType)}). Stok tidak boleh negatif."
        }
        if (!form.category.supportsDirection(form.direction)) {
            errors["reason_category"] = "Kategori ${stockCategoryLabel(form.category)} hanya berlaku untuk stok keluar (OUT)."
        }
        if (form.direction == StockAdjustmentDirection.IN) {
            val parsed = form.acquisitionCostTotalRaw.trim().toLongOrNull()
            if (parsed == null || parsed <= 0L) {
                errors["acquisition_cost_total"] = "Penyesuaian IN wajib mengisi total nilai modal Rupiah > 0."
            }
        }
        if (form.reasonDetailRaw.trim().isEmpty()) errors["reason_detail"] = "Detail alasan penyesuaian wajib diisi."
        if (form.ownerPinRaw.trim().length < 6) errors["owner_pin"] = "PIN pemilik minimal 6 digit wajib diisi."
        return errors
    }

    fun reviewStockAdjustment() {
        val form = _uiState.value.adjustmentForm ?: return
        val errors = validateAdjustmentForm(form)
        if (errors.isNotEmpty()) {
            _uiState.update { it.copy(adjustmentForm = form.copy(fieldErrors = errors, showConfirmation = false)) }
            return
        }
        _uiState.update { it.copy(adjustmentForm = form.copy(fieldErrors = emptyMap(), showConfirmation = true)) }
    }

    fun backFromStockAdjustmentConfirmation() {
        if (_uiState.value.isSubmitting) return
        _uiState.update { state ->
            state.copy(adjustmentForm = state.adjustmentForm?.copy(showConfirmation = false))
        }
    }

    fun submitStockAdjustment() {
        val state = _uiState.value
        if (state.isSubmitting) return
        val form = state.adjustmentForm ?: return
        val errors = validateAdjustmentForm(form)

        if (errors.isNotEmpty()) {
            _uiState.update { it.copy(adjustmentForm = form.copy(fieldErrors = errors, showConfirmation = false)) }
            return
        }
        val qty = form.quantityRaw.trim().toIntOrNull()
        val costForSubmit: Long? = when (form.direction) {
            StockAdjustmentDirection.IN -> form.acquisitionCostTotalRaw.trim().toLongOrNull()
            StockAdjustmentDirection.OUT -> null
        }

        val pinChars = form.ownerPinRaw.trim().toCharArray()
        val input = CreateStockAdjustmentInput(
            idempotencyKey = form.idempotencyKey,
            inventoryItemId = form.inventoryItemId!!,
            unitType = form.unitType,
            direction = form.direction,
            quantity = qty!!,
            reasonCategory = form.category,
            reasonDetail = form.reasonDetailRaw.trim(),
            acquisitionCostTotal = costForSubmit,
            occurredAtEpochMillis = deps.clockProvider.nowEpochMillis(),
            ownerPin = pinChars
        )

        _uiState.update { it.copy(isSubmitting = true) }
        viewModelScope.launch {
            val result = try {
                withContext(ioDispatcher) { deps.createStockAdjustmentUseCase.execute(session, input) }
            } finally {
                pinChars.fill('\u0000')
            }

            when (result) {
                is DomainResult.Success -> {
                    val data = result.data
                    val totalCost = if (data.adjustment.direction == StockAdjustmentDirection.IN) {
                        data.adjustment.acquisitionCostTotal
                    } else {
                        data.totalAllocatedCostIdr ?: 0L
                    }
                    val summary = StockAdjustmentSuccessSummary(
                        direction = data.adjustment.direction,
                        itemName = form.itemName,
                        unitType = form.unitType,
                        quantity = data.adjustment.quantity,
                        balanceBefore = data.stockBalanceBefore,
                        balanceAfter = data.stockBalanceAfter,
                        totalCostIdr = totalCost,
                        createdBatchId = data.createdBatch?.id
                    )
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            adjustmentForm = null,
                            lastAdjustmentSuccess = summary,
                            inventoryCatalogVersion = it.inventoryCatalogVersion + 1,
                            banner = T05Banner(
                                "Penyesuaian ${data.adjustment.direction.name} ${form.itemName} berhasil dicatat.",
                                MessageSeverity.SUCCESS
                            )
                        )
                    }
                    loadAll()
                }
                is DomainResult.Failure -> {
                    val rotatedKey = if (result.retryable) form.idempotencyKey else UUID.randomUUID().toString()
                    _uiState.update { prev ->
                        prev.copy(
                            isSubmitting = false,
                            adjustmentForm = prev.adjustmentForm?.copy(
                                idempotencyKey = rotatedKey,
                                ownerPinRaw = "",
                                fieldErrors = prev.adjustmentForm.fieldErrors +
                                    result.fieldErrors.mapValues { result.safeMessage }
                            ),
                            banner = T05Banner(T06PreviewCalculator.mapDomainErrorMessage(result), MessageSeverity.ERROR, result.code)
                        )
                    }
                }
            }
        }
    }

    private fun updatePurchaseForm(transform: (PurchaseFormState) -> PurchaseFormState) {
        _uiState.update { state ->
            val current = state.purchaseForm ?: return@update state
            val updated = transform(current)
            state.copy(
                purchaseForm = updated.copy(preview = T06PreviewCalculator.recalculatePurchasePreview(updated))
            )
        }
    }

    private fun validatePurchaseFormDraft(form: PurchaseFormState): Map<String, String> {
        val errors = mutableMapOf<String, String>()
        val addCost = form.additionalCostRaw.trim().ifEmpty { "0" }.toLongOrNull()
        if (addCost == null || addCost < 0L) {
            errors["additional_cost"] = "Biaya tambahan harus berupa angka >= 0."
        }
        if (form.lines.isEmpty()) {
            errors["lines"] = "Minimal satu baris item pembelian wajib diisi."
        }
        form.lines.forEach { line ->
            if (line.inventoryTypeFilter == null) {
                errors["${line.draftId}_type"] = "Pilih jenis inventori terlebih dahulu."
            } else if (line.inventoryItemId.isNullOrBlank()) {
                errors["${line.draftId}_item"] = "Pilih produk."
            }
            val qty = line.quantityRaw.trim().toIntOrNull()
            if (qty == null || qty <= 0) {
                errors["${line.draftId}_qty"] = "Kuantitas harus > 0."
            }
            val price = line.purchasePriceTotalRaw.trim().toLongOrNull()
            if (price == null || price < 0L) {
                errors["${line.draftId}_price"] = "Harga beli harus >= 0."
            }
        }
        val preview = T06PreviewCalculator.recalculatePurchasePreview(form)
        if (!preview.allocationError.isNullOrBlank()) {
            errors["additional_cost"] = preview.allocationError
        }
        return errors
    }

    private fun mapPurchaseBackendErrors(failure: DomainResult.Failure): Map<String, String> {
        val mapped = mutableMapOf<String, String>()
        if (failure.fieldErrors.containsKey("additional_cost")) {
            mapped["additional_cost"] = failure.safeMessage
        }
        if (failure.fieldErrors.containsKey("purchase_number")) {
            mapped["purchase_number"] = failure.safeMessage
        }
        return mapped
    }

    private fun ensureOwnerPermission(permission: String): Boolean {
        if (session.role == UserRole.OWNER && session.hasPermission(permission)) return true
        _uiState.update {
            it.copy(
                banner = T05Banner(
                    "Operasi ini hanya tersedia untuk Pemilik Toko (OWNER).",
                    MessageSeverity.WARNING
                )
            )
        }
        return false
    }

    class Factory(
        private val deps: T06InventoryDependencies,
        private val session: SessionContext,
        private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return T06InventoryViewModel(deps, session, ioDispatcher) as T
        }
    }
}
