package com.sumberbarokah.posparfumrefill.presentation.t19

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerProfileRecord
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerFileFormat
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerImportField
import com.sumberbarokah.posparfumrefill.domain.customer.merge.MergeCustomersInput
import com.sumberbarokah.posparfumrefill.domain.customer.merge.MergeCustomersResult
import com.sumberbarokah.posparfumrefill.domain.customer.preference.AddCustomerPreferenceInput
import com.sumberbarokah.posparfumrefill.domain.customer.preference.DeleteCustomerPreferenceInput
import com.sumberbarokah.posparfumrefill.domain.customer.preference.FragrancePreferenceType
import com.sumberbarokah.posparfumrefill.domain.customer.segment.CreateCustomerSegmentInput
import com.sumberbarokah.posparfumrefill.domain.customer.segment.CustomerSegmentRecord
import com.sumberbarokah.posparfumrefill.domain.customer.segment.SegmentMembershipInput
import com.sumberbarokah.posparfumrefill.domain.customer.segment.SetCustomerSegmentActiveInput
import com.sumberbarokah.posparfumrefill.domain.customer.segment.UpdateCustomerSegmentInput
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class T19CrmViewModel(
    private val deps: T19Dependencies,
    private val session: SessionContext
) : ViewModel() {

    private val _uiState = MutableStateFlow(T19CrmUiState(session = session))
    val uiState: StateFlow<T19CrmUiState> = _uiState.asStateFlow()

    fun clearBanner() {
        _uiState.update { it.copy(banner = null) }
    }

    fun showBanner(message: String, severity: MessageSeverity) {
        _uiState.update { it.copy(banner = T19Banner(message, severity)) }
    }

    fun loadCustomerCrm(customerId: String) {
        _uiState.update {
            it.copy(
                selectedCustomerId = customerId,
                isLoadingCustomerCrm = true
            )
        }
        viewModelScope.launch {
            val prefsRes = deps.listPreferencesUseCase.execute(session, customerId)
            val segsRes = deps.listAssignedSegmentsUseCase.execute(session, customerId)
            val mergedRes = deps.getMergedIntoUseCase.execute(session, customerId)
            _uiState.update { current ->
                if (current.selectedCustomerId != customerId) {
                    current
                } else {
                    current.copy(
                        isLoadingCustomerCrm = false,
                        preferences = (prefsRes as? DomainResult.Success)?.data ?: emptyList(),
                        assignedSegments = (segsRes as? DomainResult.Success)?.data ?: emptyList(),
                        mergedIntoInfo = (mergedRes as? DomainResult.Success)?.data
                    )
                }
            }
        }
    }

    fun clearCustomerCrm() {
        _uiState.update {
            it.copy(
                selectedCustomerId = null,
                isLoadingCustomerCrm = false,
                preferences = emptyList(),
                assignedSegments = emptyList(),
                mergedIntoInfo = null
            )
        }
    }

    fun openCrmHub(initialTab: T19CrmTab = T19CrmTab.SEGMENTS) {
        if (!_uiState.value.isOwner) return
        _uiState.update { it.copy(showCrmHub = true, activeHubTab = initialTab) }
        loadSegments()
        if (initialTab == T19CrmTab.IMPORT) {
            loadImportJobs()
        }
    }

    fun closeCrmHub() {
        _uiState.update {
            it.copy(
                showCrmHub = false,
                showExportConfirmDialog = false
            )
        }
    }

    fun selectHubTab(tab: T19CrmTab) {
        _uiState.update { it.copy(activeHubTab = tab) }
        when (tab) {
            T19CrmTab.SEGMENTS -> loadSegments()
            T19CrmTab.IMPORT -> loadImportJobs()
            T19CrmTab.EXPORT -> Unit
        }
    }

    fun closeTopDialog(): Boolean {
        val state = _uiState.value
        return when {
            state.showExportConfirmDialog -> {
                dismissExportConfirmDialog()
                true
            }
            state.preferenceDialog != null -> {
                dismissPreferenceDialog()
                true
            }
            state.segmentFormDialog != null -> {
                dismissSegmentFormDialog()
                true
            }
            state.manageSegmentsDialog != null -> {
                dismissManageCustomerSegmentsDialog()
                true
            }
            state.mergeDialog != null -> {
                dismissMergeDialog()
                true
            }
            state.showCrmHub -> {
                closeCrmHub()
                true
            }
            else -> false
        }
    }

    // ---- Preferensi Aroma ----

    fun openAddPreferenceDialog(customerId: String, customerName: String) {
        if (!_uiState.value.isOwner) return
        _uiState.update {
            it.copy(
                preferenceDialog = T19PreferenceDialogState(
                    customerId = customerId,
                    customerName = customerName
                )
            )
        }
        viewModelScope.launch {
            val res = deps.listProductOptionsUseCase.execute(session)
            if (res is DomainResult.Success) {
                _uiState.update { it.copy(productOptions = res.data) }
            }
        }
    }

    fun updatePreferenceDialog(transform: (T19PreferenceDialogState) -> T19PreferenceDialogState) {
        _uiState.update { state ->
            state.copy(preferenceDialog = state.preferenceDialog?.let(transform))
        }
    }

    fun dismissPreferenceDialog() {
        _uiState.update { it.copy(preferenceDialog = null) }
    }

    fun submitAddPreference() {
        val dialog = _uiState.value.preferenceDialog ?: return
        if (!_uiState.value.isOwner) return
        _uiState.update { it.copy(isSubmitting = true, preferenceDialog = dialog.copy(errorMessage = null)) }
        viewModelScope.launch {
            val res = deps.addPreferenceUseCase.execute(
                session = session,
                input = AddCustomerPreferenceInput(
                    customerId = dialog.customerId,
                    preferenceType = dialog.selectedType,
                    productId = dialog.selectedProductId,
                    preferenceText = dialog.preferenceText
                )
            )
            when (res) {
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            preferenceDialog = null,
                            banner = T19Banner("Preferensi aroma berhasil disimpan.", MessageSeverity.SUCCESS)
                        )
                    }
                    loadCustomerCrm(dialog.customerId)
                }
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            preferenceDialog = it.preferenceDialog?.copy(errorMessage = res.safeMessage)
                        )
                    }
                }
            }
        }
    }

    fun deletePreference(preferenceId: String, customerId: String) {
        if (!_uiState.value.isOwner) return
        _uiState.update { it.copy(isSubmitting = true) }
        viewModelScope.launch {
            val res = deps.deletePreferenceUseCase.execute(
                session = session,
                input = DeleteCustomerPreferenceInput(preferenceId = preferenceId)
            )
            when (res) {
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            banner = T19Banner("Preferensi aroma dihapus.", MessageSeverity.INFO)
                        )
                    }
                    loadCustomerCrm(customerId)
                }
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            banner = T19Banner(res.safeMessage, MessageSeverity.ERROR)
                        )
                    }
                }
            }
        }
    }

    // ---- Segmentasi Pelanggan ----

    fun loadSegments() {
        _uiState.update { it.copy(isLoadingSegments = true) }
        viewModelScope.launch {
            val res = deps.listSegmentsUseCase.execute(session, includeInactive = true)
            _uiState.update { state ->
                when (res) {
                    is DomainResult.Success -> state.copy(isLoadingSegments = false, segments = res.data)
                    is DomainResult.Failure -> state.copy(
                        isLoadingSegments = false,
                        banner = T19Banner(res.safeMessage, MessageSeverity.ERROR)
                    )
                }
            }
        }
    }

    fun openCreateSegmentDialog() {
        if (!_uiState.value.isOwner) return
        _uiState.update { it.copy(segmentFormDialog = T19SegmentFormState()) }
    }

    fun openEditSegmentDialog(segment: CustomerSegmentRecord) {
        if (!_uiState.value.isOwner) return
        _uiState.update {
            it.copy(
                segmentFormDialog = T19SegmentFormState(
                    editingSegmentId = segment.id,
                    name = segment.segmentName,
                    description = segment.description.orEmpty()
                )
            )
        }
    }

    fun updateSegmentForm(transform: (T19SegmentFormState) -> T19SegmentFormState) {
        _uiState.update { state ->
            state.copy(segmentFormDialog = state.segmentFormDialog?.let(transform))
        }
    }

    fun dismissSegmentFormDialog() {
        _uiState.update { it.copy(segmentFormDialog = null) }
    }

    fun submitSegmentForm() {
        val form = _uiState.value.segmentFormDialog ?: return
        if (!_uiState.value.isOwner) return
        _uiState.update { it.copy(isSubmitting = true, segmentFormDialog = form.copy(errorMessage = null)) }
        viewModelScope.launch {
            val res = if (form.editingSegmentId == null) {
                deps.createSegmentUseCase.execute(
                    session,
                    CreateCustomerSegmentInput(form.name, form.description)
                )
            } else {
                deps.updateSegmentUseCase.execute(
                    session,
                    UpdateCustomerSegmentInput(form.editingSegmentId, form.name, form.description)
                )
            }
            when (res) {
                is DomainResult.Success -> {
                    val msg = if (form.isEditMode) "Segmen berhasil diperbarui." else "Segmen baru berhasil dibuat."
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            segmentFormDialog = null,
                            banner = T19Banner(msg, MessageSeverity.SUCCESS)
                        )
                    }
                    loadSegments()
                    _uiState.value.selectedCustomerId?.let(::loadCustomerCrm)
                }
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            segmentFormDialog = it.segmentFormDialog?.copy(errorMessage = res.safeMessage)
                        )
                    }
                }
            }
        }
    }

    fun toggleSegmentActive(segment: CustomerSegmentRecord) {
        if (!_uiState.value.isOwner) return
        _uiState.update { it.copy(isSubmitting = true) }
        viewModelScope.launch {
            val nextActive = !segment.isActive
            val res = deps.setSegmentActiveUseCase.execute(
                session,
                SetCustomerSegmentActiveInput(segmentId = segment.id, isActive = nextActive)
            )
            when (res) {
                is DomainResult.Success -> {
                    val msg = if (nextActive) "Segmen diaktifkan kembali." else "Segmen dinonaktifkan."
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            banner = T19Banner(msg, MessageSeverity.INFO)
                        )
                    }
                    loadSegments()
                    _uiState.value.selectedCustomerId?.let(::loadCustomerCrm)
                }
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            banner = T19Banner(res.safeMessage, MessageSeverity.ERROR)
                        )
                    }
                }
            }
        }
    }

    fun openManageCustomerSegmentsDialog(customerId: String, customerName: String) {
        if (!_uiState.value.isOwner) return
        _uiState.update {
            it.copy(
                manageSegmentsDialog = T19ManageCustomerSegmentsState(
                    customerId = customerId,
                    customerName = customerName
                )
            )
        }
        loadSegments()
    }

    fun dismissManageCustomerSegmentsDialog() {
        _uiState.update { it.copy(manageSegmentsDialog = null) }
    }

    fun toggleCustomerSegmentMembership(segment: CustomerSegmentRecord, customerId: String, isAssigned: Boolean) {
        if (!_uiState.value.isOwner) return
        _uiState.update {
            it.copy(
                isSubmitting = true,
                manageSegmentsDialog = it.manageSegmentsDialog?.copy(errorMessage = null)
            )
        }
        viewModelScope.launch {
            val input = SegmentMembershipInput(segmentId = segment.id, customerId = customerId)
            val res = if (isAssigned) {
                deps.removeCustomerFromSegmentUseCase.execute(session, input)
            } else {
                deps.addCustomerToSegmentUseCase.execute(session, input)
            }
            when (res) {
                is DomainResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false) }
                    loadSegments()
                    loadCustomerCrm(customerId)
                }
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            manageSegmentsDialog = it.manageSegmentsDialog?.copy(errorMessage = res.safeMessage)
                        )
                    }
                }
            }
        }
    }

    // ---- Impor CSV / XLSX ----

    fun onImportFileReadError(message: String) {
        _uiState.update {
            it.copy(
                importState = it.importState.copy(
                    isParsing = false,
                    errorMessage = message
                )
            )
        }
    }

    fun onImportFilePicked(fileName: String, bytes: ByteArray) {
        if (!_uiState.value.isOwner) return
        _uiState.update {
            it.copy(
                importState = it.importState.copy(
                    isParsing = true,
                    errorMessage = null,
                    preview = null,
                    lastExecution = null
                )
            )
        }
        viewModelScope.launch {
            val parseRes = withContext(Dispatchers.Default) {
                deps.parseImportFileUseCase.execute(session, fileName, bytes)
            }
            when (parseRes) {
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            importState = it.importState.copy(
                                isParsing = false,
                                parsedTable = null,
                                mapping = null,
                                preview = null,
                                errorMessage = parseRes.safeMessage
                            )
                        )
                    }
                }
                is DomainResult.Success -> {
                    val table = parseRes.data
                    val mapping = table.suggestedMapping
                    _uiState.update {
                        it.copy(
                            importState = it.importState.copy(
                                isParsing = false,
                                parsedTable = table,
                                mapping = mapping,
                                errorMessage = null
                            )
                        )
                    }
                    if (mapping.nameColumnIndex != null) {
                        refreshImportPreview()
                    }
                }
            }
        }
    }

    fun updateColumnMapping(columnIndex: Int, field: CustomerImportField) {
        val currentMapping = _uiState.value.importState.mapping ?: return
        val updated = currentMapping.withField(columnIndex, field)
        _uiState.update {
            it.copy(
                importState = it.importState.copy(
                    mapping = updated,
                    preview = null,
                    errorMessage = null
                )
            )
        }
    }

    fun refreshImportPreview() {
        val table = _uiState.value.importState.parsedTable ?: return
        val mapping = _uiState.value.importState.mapping ?: return
        _uiState.update {
            it.copy(importState = it.importState.copy(isLoadingPreview = true, errorMessage = null))
        }
        viewModelScope.launch {
            val res = deps.previewImportUseCase.execute(session, table, mapping)
            _uiState.update { state ->
                when (res) {
                    is DomainResult.Success -> state.copy(
                        importState = state.importState.copy(
                            isLoadingPreview = false,
                            preview = res.data
                        )
                    )
                    is DomainResult.Failure -> state.copy(
                        importState = state.importState.copy(
                            isLoadingPreview = false,
                            errorMessage = res.safeMessage
                        )
                    )
                }
            }
        }
    }

    fun executeImport(onCustomersChanged: () -> Unit) {
        val table = _uiState.value.importState.parsedTable ?: return
        val mapping = _uiState.value.importState.mapping ?: return
        if (!_uiState.value.isOwner) return
        _uiState.update {
            it.copy(importState = it.importState.copy(isExecuting = true, errorMessage = null))
        }
        viewModelScope.launch {
            val res = deps.executeImportUseCase.execute(session, table, mapping)
            when (res) {
                is DomainResult.Success -> {
                    val data = res.data
                    val msg = if (data.reusedExistingJob) {
                        "File yang sama sudah pernah diproses. Tidak ada duplikasi dibuat."
                    } else {
                        "Impor selesai: ${data.job.successRows} berhasil, ${data.job.skippedCount} duplikat, ${data.job.failedRows} gagal."
                    }
                    _uiState.update {
                        it.copy(
                            importState = it.importState.copy(
                                isExecuting = false,
                                lastExecution = data,
                                errorMessage = null
                            ),
                            banner = T19Banner(
                                msg,
                                if (data.job.failedRows > 0) MessageSeverity.WARNING else MessageSeverity.SUCCESS
                            )
                        )
                    }
                    loadImportJobs()
                    onCustomersChanged()
                }
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            importState = it.importState.copy(
                                isExecuting = false,
                                errorMessage = res.safeMessage
                            )
                        )
                    }
                }
            }
        }
    }

    fun clearImportDraft() {
        _uiState.update {
            it.copy(
                importState = it.importState.copy(
                    parsedTable = null,
                    mapping = null,
                    preview = null,
                    lastExecution = null,
                    errorMessage = null
                )
            )
        }
    }

    fun loadImportJobs() {
        if (!_uiState.value.isOwner) return
        _uiState.update { it.copy(importState = it.importState.copy(isLoadingJobs = true)) }
        viewModelScope.launch {
            val res = deps.listImportJobsUseCase.execute(session)
            _uiState.update { state ->
                when (res) {
                    is DomainResult.Success -> state.copy(
                        importState = state.importState.copy(
                            isLoadingJobs = false,
                            jobs = res.data
                        )
                    )
                    is DomainResult.Failure -> state.copy(
                        importState = state.importState.copy(
                            isLoadingJobs = false,
                            errorMessage = res.safeMessage
                        )
                    )
                }
            }
        }
    }

    fun openImportJobDetail(jobId: String) {
        if (!_uiState.value.isOwner) return
        viewModelScope.launch {
            val res = deps.getImportJobDetailUseCase.execute(session, jobId)
            if (res is DomainResult.Success) {
                _uiState.update {
                    it.copy(importState = it.importState.copy(selectedJobDetail = res.data))
                }
            } else if (res is DomainResult.Failure) {
                _uiState.update {
                    it.copy(importState = it.importState.copy(errorMessage = res.safeMessage))
                }
            }
        }
    }

    fun closeImportJobDetail() {
        _uiState.update {
            it.copy(importState = it.importState.copy(selectedJobDetail = null))
        }
    }

    fun retryFailedRows(jobId: String, onCustomersChanged: () -> Unit) {
        if (!_uiState.value.isOwner) return
        val importState = _uiState.value.importState
        val table = importState.parsedTable
        val mapping = importState.mapping
        val expectedFingerprint = importState.selectedJobDetail?.job?.fileFingerprint
            ?: importState.jobs.firstOrNull { it.id == jobId }?.fileFingerprint
        if (table == null || mapping == null || (expectedFingerprint != null && table.fingerprintSha256 != expectedFingerprint)) {
            _uiState.update {
                it.copy(
                    importState = it.importState.copy(
                        errorMessage = "Karena data pribadi file tidak disimpan di database, pilih kembali file sumber CSV/XLSX yang sama untuk mengulang baris gagal."
                    )
                )
            }
            return
        }
        _uiState.update {
            it.copy(importState = it.importState.copy(isExecuting = true, errorMessage = null))
        }
        viewModelScope.launch {
            val res = deps.retryFailedImportRowsUseCase.execute(session, jobId, table, mapping)
            when (res) {
                is DomainResult.Success -> {
                    val data = res.data
                    _uiState.update {
                        it.copy(
                            importState = it.importState.copy(
                                isExecuting = false,
                                lastExecution = data,
                                errorMessage = null
                            ),
                            banner = T19Banner(
                                "Retry selesai: ${data.job.successRows} berhasil, ${data.job.skippedCount} duplikat, ${data.job.failedRows} gagal.",
                                if (data.job.failedRows > 0) MessageSeverity.WARNING else MessageSeverity.SUCCESS
                            )
                        )
                    }
                    loadImportJobs()
                    openImportJobDetail(jobId)
                    onCustomersChanged()
                }
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            importState = it.importState.copy(
                                isExecuting = false,
                                errorMessage = res.safeMessage
                            )
                        )
                    }
                }
            }
        }
    }

    // ---- Ekspor CSV / XLSX ----

    fun updateExportFormat(format: CustomerFileFormat) {
        _uiState.update { it.copy(exportState = it.exportState.copy(format = format, errorMessage = null)) }
    }

    fun updateExportActiveOnly(activeOnly: Boolean) {
        _uiState.update { it.copy(exportState = it.exportState.copy(activeOnly = activeOnly, errorMessage = null)) }
    }

    fun openExportConfirmDialog() {
        if (!_uiState.value.isOwner) return
        _uiState.update { it.copy(showExportConfirmDialog = true, exportState = it.exportState.copy(errorMessage = null)) }
    }

    fun dismissExportConfirmDialog() {
        _uiState.update { it.copy(showExportConfirmDialog = false) }
    }

    fun confirmExport() {
        if (!_uiState.value.isOwner) return
        val exp = _uiState.value.exportState
        _uiState.update {
            it.copy(
                showExportConfirmDialog = false,
                exportState = exp.copy(isExporting = true, errorMessage = null)
            )
        }
        viewModelScope.launch {
            val res = deps.exportCustomersUseCase.execute(
                session = session,
                format = exp.format,
                activeOnly = exp.activeOnly,
                confirmedByOwner = true
            )
            when (res) {
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            exportState = it.exportState.copy(isExporting = false),
                            pendingExportFile = res.data
                        )
                    }
                }
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            exportState = it.exportState.copy(
                                isExporting = false,
                                errorMessage = res.safeMessage
                            ),
                            banner = T19Banner(res.safeMessage, MessageSeverity.ERROR)
                        )
                    }
                }
            }
        }
    }

    fun onPendingExportConsumed() {
        _uiState.update { it.copy(pendingExportFile = null) }
    }

    fun onExportSavedToUri(success: Boolean, message: String) {
        _uiState.update {
            it.copy(
                banner = T19Banner(
                    message,
                    if (success) MessageSeverity.SUCCESS else MessageSeverity.ERROR
                )
            )
        }
    }

    // ---- Merge Profil Pelanggan ----

    fun openMergeDialog(targetCustomer: CustomerProfileRecord, allCustomers: List<CustomerProfileRecord>) {
        if (!_uiState.value.isOwner) return
        val candidates = allCustomers.filter {
            it.id != targetCustomer.id && it.isActive
        }
        _uiState.update {
            it.copy(
                mergeDialog = T19MergeDialogState(
                    targetCustomer = targetCustomer,
                    candidates = candidates
                )
            )
        }
    }

    fun updateMergeSearchQuery(query: String) {
        _uiState.update { state ->
            state.copy(mergeDialog = state.mergeDialog?.copy(searchQuery = query))
        }
    }

    fun updateMergeReason(reason: String) {
        _uiState.update { state ->
            state.copy(mergeDialog = state.mergeDialog?.copy(reason = reason, errorMessage = null))
        }
    }

    fun updateMergeAdoptPhone(adopt: Boolean) {
        _uiState.update { state ->
            state.copy(mergeDialog = state.mergeDialog?.copy(adoptSourcePhoneIfTargetEmpty = adopt))
        }
    }

    fun selectMergeSource(sourceCustomerId: String) {
        val dlg = _uiState.value.mergeDialog ?: return
        _uiState.update {
            it.copy(
                mergeDialog = dlg.copy(
                    selectedSourceCustomerId = sourceCustomerId,
                    preview = null,
                    isLoadingPreview = true,
                    adoptSourcePhoneIfTargetEmpty = false,
                    errorMessage = null
                )
            )
        }
        viewModelScope.launch {
            val res = deps.previewMergeUseCase.execute(
                session = session,
                targetCustomerId = dlg.targetCustomer.id,
                sourceCustomerId = sourceCustomerId
            )
            _uiState.update { state ->
                val cur = state.mergeDialog ?: return@update state
                if (cur.selectedSourceCustomerId != sourceCustomerId) return@update state
                when (res) {
                    is DomainResult.Success -> state.copy(
                        mergeDialog = cur.copy(
                            isLoadingPreview = false,
                            preview = res.data
                        )
                    )
                    is DomainResult.Failure -> state.copy(
                        mergeDialog = cur.copy(
                            isLoadingPreview = false,
                            errorMessage = res.safeMessage
                        )
                    )
                }
            }
        }
    }

    fun dismissMergeDialog() {
        _uiState.update { it.copy(mergeDialog = null) }
    }

    fun submitMerge(onMergeCompleted: (MergeCustomersResult) -> Unit) {
        val dlg = _uiState.value.mergeDialog ?: return
        val sourceId = dlg.selectedSourceCustomerId ?: return
        if (!_uiState.value.isOwner) return
        _uiState.update {
            it.copy(isSubmitting = true, mergeDialog = dlg.copy(errorMessage = null))
        }
        viewModelScope.launch {
            val res = deps.mergeCustomersUseCase.execute(
                session = session,
                input = MergeCustomersInput(
                    targetCustomerId = dlg.targetCustomer.id,
                    sourceCustomerId = sourceId,
                    reason = dlg.reason,
                    adoptSourcePhoneIfTargetEmpty = dlg.adoptSourcePhoneIfTargetEmpty
                )
            )
            when (res) {
                is DomainResult.Success -> {
                    val result = res.data
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            mergeDialog = null,
                            banner = T19Banner(
                                "Profil ${result.sourceMemberNumber} digabung ke ${result.targetMemberNumber}. ${result.transactionsReassigned} transaksi, ${result.preferencesMoved} preferensi, ${result.segmentsMoved} segmen dipindahkan.",
                                MessageSeverity.SUCCESS
                            )
                        )
                    }
                    loadCustomerCrm(result.targetCustomerId)
                    loadSegments()
                    onMergeCompleted(result)
                }
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            mergeDialog = it.mergeDialog?.copy(errorMessage = res.safeMessage)
                        )
                    }
                }
            }
        }
    }

    class Factory(
        private val deps: T19Dependencies,
        private val session: SessionContext
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return T19CrmViewModel(deps, session) as T
        }
    }
}
