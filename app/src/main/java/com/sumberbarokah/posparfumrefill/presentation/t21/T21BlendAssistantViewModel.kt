package com.sumberbarokah.posparfumrefill.presentation.t21

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendAromaCandidate
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendAromaFilter
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendAssistantConstants
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendComponentInput
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendFormulaStatus
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendFormulaVersionRecord
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendVolumeAllocator
import com.sumberbarokah.posparfumrefill.domain.blendassistant.CreateBlendFormulaInput
import com.sumberbarokah.posparfumrefill.domain.blendassistant.SaveBlendFormulaVersionInput
import com.sumberbarokah.posparfumrefill.domain.blendassistant.SetBlendFormulaStatusInput
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerProfileRecord
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerStatusFilter
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.t05.T05Banner
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

class T21BlendAssistantViewModel(
    private val deps: T21Dependencies,
    private val session: SessionContext
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        recomputeLiveState(T21BlendAssistantUiState(session = session))
    )
    val uiState: StateFlow<T21BlendAssistantUiState> = _uiState.asStateFlow()

    private var aromaSearchJob: Job? = null
    private var customerSearchJob: Job? = null
    private var formulaListJob: Job? = null
    private var formulaDetailJob: Job? = null
    private var rawMaterialContextJob: Job? = null
    private val submissionInFlight = AtomicBoolean(false)

    init {
        loadAll()
    }

    fun loadAll() {
        searchAromas()
        searchCustomers()
        _uiState.value.selectedCustomer?.let { customer ->
            loadCustomerFormulas(customer.id)
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(banner = null) }
    }

    fun selectPhoneTab(tab: T21SectionTab) {
        _uiState.update { it.copy(selectedPhoneTab = tab) }
    }

    fun updateAromaQuery(query: String) {
        _uiState.update { it.copy(aromaQuery = query) }
        searchAromas()
    }

    fun selectAromaFilter(filter: BlendAromaFilter) {
        _uiState.update { it.copy(aromaFilter = filter) }
        searchAromas()
    }

    fun searchAromas() {
        aromaSearchJob?.cancel()
        aromaSearchJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingAromas = true) }
            val current = _uiState.value
            when (
                val res = deps.searchBlendAromasUseCase(
                    session = session,
                    query = current.aromaQuery,
                    filter = current.aromaFilter
                )
            ) {
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoadingAromas = false,
                            aromaCandidates = res.data.candidates,
                            centralCatalogAvailable = res.data.centralCatalogAvailable,
                            centralCatalogNotice = res.data.centralCatalogNotice
                        )
                    }
                }

                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isLoadingAromas = false,
                            banner = T05Banner(
                                message = res.safeMessage,
                                severity = MessageSeverity.ERROR,
                                errorCode = res.code
                            )
                        )
                    }
                }
            }
        }
    }

    fun openCustomerPickerDialog() {
        _uiState.update {
            it.copy(
                showCustomerPickerDialog = true,
                showSaveRequiresCustomerNotice = false
            )
        }
        searchCustomers()
    }

    fun dismissCustomerPickerDialog() {
        _uiState.update { it.copy(showCustomerPickerDialog = false) }
    }

    fun updateCustomerSearchQuery(query: String) {
        _uiState.update { it.copy(customerSearchQuery = query) }
        searchCustomers()
    }

    fun searchCustomers() {
        customerSearchJob?.cancel()
        customerSearchJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingCustomers = true) }
            val query = _uiState.value.customerSearchQuery
            when (
                val res = deps.searchCustomersUseCase.execute(
                    session = session,
                    query = query,
                    statusFilter = CustomerStatusFilter.ACTIVE_ONLY,
                    limit = 50
                )
            ) {
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoadingCustomers = false,
                            customerOptions = res.data
                        )
                    }
                }

                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isLoadingCustomers = false,
                            banner = T05Banner(
                                message = res.safeMessage,
                                severity = MessageSeverity.ERROR,
                                errorCode = res.code
                            )
                        )
                    }
                }
            }
        }
    }

    fun selectCustomer(customer: CustomerProfileRecord?) {
        if (customer == null) {
            formulaListJob?.cancel()
            formulaDetailJob?.cancel()
            _uiState.update {
                recomputeLiveState(
                    it.copy(
                        selectedCustomer = null,
                        editingFormulaId = null,
                        editingBaseVersionNumber = null,
                        customerFormulas = emptyList(),
                        selectedFormulaDetail = null,
                        showCustomerPickerDialog = false,
                        showSaveRequiresCustomerNotice = false,
                        activeIdempotencyKey = UUID.randomUUID().toString()
                    )
                )
            }
            return
        }

        if (!customer.isActive) {
            _uiState.update {
                it.copy(
                    banner = T05Banner(
                        message = "Pelanggan ${customer.name} sedang nonaktif. Pilih pelanggan aktif untuk menautkan formula.",
                        severity = MessageSeverity.WARNING
                    )
                )
            }
            return
        }

        _uiState.update {
            val changingCustomer = it.selectedCustomer?.id != customer.id
            recomputeLiveState(
                it.copy(
                    selectedCustomer = customer,
                    showCustomerPickerDialog = false,
                    showSaveRequiresCustomerNotice = false,
                    editingFormulaId = if (changingCustomer) null else it.editingFormulaId,
                    editingBaseVersionNumber = if (changingCustomer) null else it.editingBaseVersionNumber,
                    selectedFormulaDetail = if (changingCustomer) null else it.selectedFormulaDetail,
                    activeIdempotencyKey = UUID.randomUUID().toString()
                )
            )
        }
        loadCustomerFormulas(customer.id)
    }

    fun openForCustomer(customer: CustomerProfileRecord) {
        selectCustomer(customer)
        _uiState.update { it.copy(selectedPhoneTab = T21SectionTab.COMPOSER) }
        searchAromas()
    }

    fun toggleIncludeArchivedFormulas() {
        val next = !_uiState.value.includeArchivedFormulas
        _uiState.update { it.copy(includeArchivedFormulas = next) }
        _uiState.value.selectedCustomer?.let { loadCustomerFormulas(it.id) }
    }

    fun loadCustomerFormulas(customerId: String) {
        formulaListJob?.cancel()
        formulaListJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingFormulas = true) }
            val includeArchived = _uiState.value.includeArchivedFormulas
            when (
                val res = deps.listCustomerBlendFormulasUseCase(
                    session = session,
                    customerId = customerId,
                    includeArchived = includeArchived
                )
            ) {
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoadingFormulas = false,
                            customerFormulas = res.data
                        )
                    }
                }

                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isLoadingFormulas = false,
                            banner = T05Banner(
                                message = res.safeMessage,
                                severity = MessageSeverity.ERROR,
                                errorCode = res.code
                            )
                        )
                    }
                }
            }
        }
    }

    fun openFormulaDetail(formulaId: String) {
        formulaDetailJob?.cancel()
        formulaDetailJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingDetail = true) }
            when (val res = deps.getBlendFormulaDetailUseCase(session, formulaId)) {
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoadingDetail = false,
                            selectedFormulaDetail = res.data,
                            selectedPhoneTab = T21SectionTab.FORMULAS
                        )
                    }
                }

                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isLoadingDetail = false,
                            banner = T05Banner(
                                message = res.safeMessage,
                                severity = MessageSeverity.ERROR,
                                errorCode = res.code
                            )
                        )
                    }
                }
            }
        }
    }

    fun addAromaCandidate(candidate: BlendAromaCandidate) {
        _uiState.update { state ->
            val duplicate = state.draftComponents.any { existing ->
                existing.identityKey == candidate.identityKey ||
                    (candidate.productId != null && existing.candidate.productId == candidate.productId)
            }
            if (duplicate) {
                return@update state.copy(
                    banner = T05Banner(
                        message = "Aroma \"${candidate.aromaName}\" sudah ada di komposisi. Pilih aroma berbeda.",
                        severity = MessageSeverity.WARNING
                    )
                )
            }
            val updatedList = state.draftComponents + T21DraftComponentUi(
                candidate = candidate,
                percentageRaw = ""
            )
            recomputeLiveState(
                state.copy(
                    draftComponents = updatedList,
                    banner = null,
                    activeIdempotencyKey = UUID.randomUUID().toString()
                )
            )
        }
        refreshRawMaterialContextForDraft()
    }

    fun removeComponent(identityKey: String) {
        _uiState.update { state ->
            val updated = state.draftComponents.filterNot { it.identityKey == identityKey }
            recomputeLiveState(
                state.copy(
                    draftComponents = updated,
                    rawMaterialContextByKey = state.rawMaterialContextByKey - identityKey,
                    activeIdempotencyKey = UUID.randomUUID().toString()
                )
            )
        }
    }

    fun updateComponentPercentage(identityKey: String, raw: String) {
        _uiState.update { state ->
            val updated = state.draftComponents.map { item ->
                if (item.identityKey == identityKey) item.copy(percentageRaw = raw) else item
            }
            recomputeLiveState(
                state.copy(
                    draftComponents = updated,
                    activeIdempotencyKey = UUID.randomUUID().toString()
                )
            )
        }
    }

    fun updateFormulaName(raw: String) {
        _uiState.update {
            it.copy(
                formulaNameInput = raw,
                activeIdempotencyKey = UUID.randomUUID().toString()
            )
        }
    }

    fun updateTargetTotalMl(raw: String) {
        _uiState.update { state ->
            recomputeLiveState(
                state.copy(
                    targetTotalMlRaw = raw,
                    activeIdempotencyKey = UUID.randomUUID().toString()
                )
            )
        }
    }

    fun updateTestNotes(raw: String) {
        _uiState.update {
            it.copy(
                testNotesInput = raw,
                activeIdempotencyKey = UUID.randomUUID().toString()
            )
        }
    }

    fun startNewFormulaDraft() {
        _uiState.update { state ->
            recomputeLiveState(
                state.copy(
                    editingFormulaId = null,
                    editingBaseVersionNumber = null,
                    formulaNameInput = "",
                    targetTotalMlRaw = "",
                    testNotesInput = "",
                    draftComponents = emptyList(),
                    rawMaterialContextByKey = emptyMap(),
                    showSaveRequiresCustomerNotice = false,
                    selectedPhoneTab = T21SectionTab.COMPOSER,
                    activeIdempotencyKey = UUID.randomUUID().toString(),
                    banner = null
                )
            )
        }
        rawMaterialContextJob?.cancel()
    }

    fun loadVersionIntoDraft(version: BlendFormulaVersionRecord) {
        _uiState.update { state ->
            val restored = version.components
                .sortedBy { it.componentOrder }
                .map { comp ->
                    T21DraftComponentUi(
                        candidate = BlendAromaCandidate(
                            sourceType = comp.sourceType,
                            productId = comp.productId,
                            centralCatalogItemId = comp.centralCatalogItemId,
                            aromaName = comp.aromaNameSnapshot,
                            brand = comp.brandSnapshot,
                            gender = null,
                            fragranceFamily = comp.fragranceFamilySnapshot,
                            topNotes = comp.topNotesSnapshot,
                            middleNotes = comp.middleNotesSnapshot,
                            baseNotes = comp.baseNotesSnapshot,
                            overallNotes = comp.overallNotesSnapshot
                        ),
                        percentageRaw = comp.percentage.toString()
                    )
                }
            recomputeLiveState(
                state.copy(
                    editingFormulaId = version.formulaId,
                    editingBaseVersionNumber = version.versionNumber,
                    formulaNameInput = version.formulaNameSnapshot,
                    targetTotalMlRaw = version.targetTotalMl?.toString().orEmpty(),
                    testNotesInput = version.testNotes.orEmpty(),
                    draftComponents = restored,
                    selectedPhoneTab = T21SectionTab.COMPOSER,
                    activeIdempotencyKey = UUID.randomUUID().toString(),
                    banner = T05Banner(
                        message = "Versi v${version.versionNumber} dimuat ke draf. Menyimpan perubahan akan menambah versi baru.",
                        severity = MessageSeverity.INFO
                    )
                )
            )
        }
        refreshRawMaterialContextForDraft()
    }

    private fun refreshRawMaterialContextForDraft() {
        val useCase = deps.retrieveT21RawMaterialContextUseCase ?: return
        val components = _uiState.value.draftComponents
        if (components.isEmpty()) {
            _uiState.update { it.copy(rawMaterialContextByKey = emptyMap()) }
            return
        }
        rawMaterialContextJob?.cancel()
        rawMaterialContextJob = viewModelScope.launch {
            val map = linkedMapOf<String, List<com.sumberbarokah.posparfumrefill.domain.knowledge.FragranceKnowledgeContextItem>>()
            for (draft in components) {
                val res = useCase(draft.candidate)
                if (res is DomainResult.Success && res.data.rawMaterialContexts.isNotEmpty()) {
                    map[draft.identityKey] = res.data.rawMaterialContexts
                }
            }
            _uiState.update { it.copy(rawMaterialContextByKey = map) }
        }
    }

    fun saveFormula() {
        val current = _uiState.value
        if (submissionInFlight.get() || current.isSubmitting) return

        val customer = current.selectedCustomer
        if (customer == null) {
            _uiState.update {
                it.copy(
                    showSaveRequiresCustomerNotice = true,
                    banner = T05Banner(
                        message = "Mode eksplorasi tidak tersimpan otomatis. Pilih pelanggan aktif untuk menyimpan formula.",
                        severity = MessageSeverity.WARNING
                    )
                )
            }
            return
        }

        val textValidation = BlendVolumeAllocator.validateFormulaTextFields(
            formulaName = current.formulaNameInput,
            testNotes = current.testNotesInput
        )
        if (textValidation is DomainResult.Failure) {
            _uiState.update {
                it.copy(
                    banner = T05Banner(
                        message = textValidation.safeMessage,
                        severity = MessageSeverity.ERROR,
                        errorCode = textValidation.code
                    )
                )
            }
            return
        }
        val (cleanName, cleanNotes) = (textValidation as DomainResult.Success).data

        val parsedTargetMlResult = BlendVolumeAllocator.parseOptionalTargetTotalMl(current.targetTotalMlRaw)
        if (parsedTargetMlResult is DomainResult.Failure) {
            _uiState.update {
                it.copy(
                    banner = T05Banner(
                        message = parsedTargetMlResult.safeMessage,
                        severity = MessageSeverity.ERROR,
                        errorCode = parsedTargetMlResult.code
                    )
                )
            }
            return
        }
        val targetMl = (parsedTargetMlResult as DomainResult.Success).data

        val componentInputs = buildComponentInputs(current.draftComponents)
        val allocationCheck = BlendVolumeAllocator.validateAndAllocate(
            targetTotalMl = targetMl,
            components = componentInputs
        )
        if (allocationCheck is DomainResult.Failure) {
            _uiState.update {
                it.copy(
                    banner = T05Banner(
                        message = allocationCheck.safeMessage,
                        severity = MessageSeverity.ERROR,
                        errorCode = allocationCheck.code
                    )
                )
            }
            return
        }

        val editingFormulaId = current.editingFormulaId
        val idempotencyKey = current.activeIdempotencyKey.ifBlank { UUID.randomUUID().toString() }

        if (!tryClaimSubmission()) return
        viewModelScope.launch {
            var released = false
            try {
                val result = if (editingFormulaId == null) {
                    deps.createBlendFormulaUseCase(
                        session = session,
                        input = CreateBlendFormulaInput(
                            customerId = customer.id,
                            formulaName = cleanName,
                            targetTotalMl = targetMl,
                            testNotes = cleanNotes,
                            components = componentInputs,
                            idempotencyKey = idempotencyKey
                        )
                    )
                } else {
                    deps.saveBlendFormulaVersionUseCase(
                        session = session,
                        input = SaveBlendFormulaVersionInput(
                            formulaId = editingFormulaId,
                            formulaName = cleanName,
                            targetTotalMl = targetMl,
                            testNotes = cleanNotes,
                            components = componentInputs,
                            idempotencyKey = idempotencyKey
                        )
                    )
                }

                when (result) {
                    is DomainResult.Success -> {
                        val savedDetail = result.data
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                editingFormulaId = savedDetail.summary.id,
                                editingBaseVersionNumber = savedDetail.summary.latestVersionNumber,
                                selectedFormulaDetail = savedDetail,
                                showSaveRequiresCustomerNotice = false,
                                activeIdempotencyKey = idempotencyKey,
                                banner = T05Banner(
                                    message = "Formula \"${savedDetail.summary.formulaName}\" tersimpan (v${savedDetail.summary.latestVersionNumber}).",
                                    severity = MessageSeverity.SUCCESS
                                )
                            )
                        }
                        submissionInFlight.set(false)
                        released = true
                        loadCustomerFormulas(customer.id)
                    }

                    is DomainResult.Failure -> {
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                activeIdempotencyKey = idempotencyKey,
                                banner = T05Banner(
                                    message = result.safeMessage,
                                    severity = MessageSeverity.ERROR,
                                    errorCode = result.code
                                )
                            )
                        }
                        submissionInFlight.set(false)
                        released = true
                    }
                }
            } finally {
                if (!released) {
                    releaseSubmission()
                }
            }
        }
    }

    fun setFormulaStatus(formulaId: String, status: BlendFormulaStatus) {
        if (!tryClaimSubmission()) return
        viewModelScope.launch {
            var released = false
            try {
                when (
                    val res = deps.setBlendFormulaStatusUseCase(
                        session = session,
                        input = SetBlendFormulaStatusInput(
                            formulaId = formulaId,
                            status = status
                        )
                    )
                ) {
                    is DomainResult.Success -> {
                        val detail = res.data
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                selectedFormulaDetail = detail,
                                banner = T05Banner(
                                    message = if (status == BlendFormulaStatus.ARCHIVED) {
                                        "Formula \"${detail.summary.formulaName}\" diarsipkan."
                                    } else {
                                        "Formula \"${detail.summary.formulaName}\" diaktifkan kembali."
                                    },
                                    severity = MessageSeverity.SUCCESS
                                )
                            )
                        }
                        submissionInFlight.set(false)
                        released = true
                        _uiState.value.selectedCustomer?.let { loadCustomerFormulas(it.id) }
                    }

                    is DomainResult.Failure -> {
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                banner = T05Banner(
                                    message = res.safeMessage,
                                    severity = MessageSeverity.ERROR,
                                    errorCode = res.code
                                )
                            )
                        }
                        submissionInFlight.set(false)
                        released = true
                    }
                }
            } finally {
                if (!released) {
                    releaseSubmission()
                }
            }
        }
    }

    private fun tryClaimSubmission(): Boolean {
        if (!viewModelScope.isActive) return false
        if (!submissionInFlight.compareAndSet(false, true)) return false
        _uiState.update { it.copy(isSubmitting = true, banner = null) }
        return true
    }

    private fun releaseSubmission() {
        _uiState.update { if (it.isSubmitting) it.copy(isSubmitting = false) else it }
        submissionInFlight.set(false)
    }

    private fun buildComponentInputs(drafts: List<T21DraftComponentUi>): List<BlendComponentInput> =
        drafts.map { item ->
            val pct = item.percentageRaw.trim().toIntOrNull() ?: -1
            BlendComponentInput(
                sourceType = item.candidate.sourceType,
                productId = item.candidate.productId,
                centralCatalogItemId = item.candidate.centralCatalogItemId,
                percentage = pct
            )
        }

    private fun recomputeLiveState(state: T21BlendAssistantUiState): T21BlendAssistantUiState {
        val totalPct = state.draftComponents.sumOf { it.percentageRaw.trim().toIntOrNull()?.coerceAtLeast(0) ?: 0 }

        val targetMlResult = BlendVolumeAllocator.parseOptionalTargetTotalMl(state.targetTotalMlRaw)
        if (targetMlResult is DomainResult.Failure) {
            return state.copy(
                liveTotalPercentage = totalPct,
                liveAllocationsByKey = emptyMap(),
                compositionValidationMessage = targetMlResult.safeMessage,
                isCompositionValid = false
            )
        }
        val targetMl = (targetMlResult as DomainResult.Success).data

        val inputs = buildComponentInputs(state.draftComponents)
        val allocResult = BlendVolumeAllocator.validateAndAllocate(
            targetTotalMl = targetMl,
            components = inputs
        )

        return when (allocResult) {
            is DomainResult.Success -> {
                val allocationsByKey = state.draftComponents.zip(allocResult.data).associate { (draft, alloc) ->
                    draft.identityKey to alloc.calculatedMl
                }
                state.copy(
                    liveTotalPercentage = totalPct,
                    liveAllocationsByKey = allocationsByKey,
                    compositionValidationMessage = null,
                    isCompositionValid = true
                )
            }

            is DomainResult.Failure -> {
                val msg = when {
                    state.draftComponents.isEmpty() ->
                        "Tambahkan minimal ${BlendAssistantConstants.MIN_AROMAS} aroma berbeda dari katalog."
                    state.draftComponents.size < BlendAssistantConstants.MIN_AROMAS ->
                        "Minimal ${BlendAssistantConstants.MIN_AROMAS} aroma berbeda diperlukan (${state.draftComponents.size}/${BlendAssistantConstants.MIN_AROMAS})."
                    state.draftComponents.any { it.percentageRaw.trim().isEmpty() } ->
                        "Isi persentase bulat (1–100%) untuk setiap aroma. Total saat ini: $totalPct%."
                    else -> allocResult.safeMessage
                }
                state.copy(
                    liveTotalPercentage = totalPct,
                    liveAllocationsByKey = emptyMap(),
                    compositionValidationMessage = msg,
                    isCompositionValid = false
                )
            }
        }
    }

    class Factory(
        private val deps: T21Dependencies,
        private val session: SessionContext
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(T21BlendAssistantViewModel::class.java)) {
                return T21BlendAssistantViewModel(deps, session) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
