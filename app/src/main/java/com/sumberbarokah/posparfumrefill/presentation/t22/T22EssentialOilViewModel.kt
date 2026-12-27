package com.sumberbarokah.posparfumrefill.presentation.t22

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sumberbarokah.posparfumrefill.domain.essentialoil.AddEssentialOilSafetyReferenceInput
import com.sumberbarokah.posparfumrefill.domain.essentialoil.CreateEssentialOilFormulaInput
import com.sumberbarokah.posparfumrefill.domain.essentialoil.CreateEssentialOilFormulaVersionInput
import com.sumberbarokah.posparfumrefill.domain.essentialoil.CreateEssentialOilIngredientInput
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilFormulaComponentInput
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilFormulaType
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilFormulaVersionRecord
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilIngredientSummary
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilRecordStatus
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilSafetyReferenceRecord
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilSourceType
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilValidator
import com.sumberbarokah.posparfumrefill.domain.essentialoil.ExposureContext
import com.sumberbarokah.posparfumrefill.domain.essentialoil.SafetyReviewStatus
import com.sumberbarokah.posparfumrefill.domain.essentialoil.SetEssentialOilFormulaStatusInput
import com.sumberbarokah.posparfumrefill.domain.essentialoil.UpdateEssentialOilIngredientInput
import com.sumberbarokah.posparfumrefill.domain.essentialoil.UpdateEssentialOilSafetyReferenceInput
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.t05.T05Banner
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

class T22EssentialOilViewModel(
    private val deps: T22Dependencies,
    private val session: SessionContext
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        recomputeDraftState(T22EssentialOilUiState(session = session))
    )
    val uiState: StateFlow<T22EssentialOilUiState> = _uiState.asStateFlow()

    private var moduleStatusJob: Job? = null
    private var ingredientListJob: Job? = null
    private var ingredientDetailJob: Job? = null
    private var formulaListJob: Job? = null
    private var formulaDetailJob: Job? = null

    init {
        refreshModuleStatus()
    }

    fun clearBanner() {
        _uiState.update { it.copy(banner = null) }
    }

    fun selectTab(tab: T22WorkspaceTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun refreshModuleStatus() {
        if (session.role != UserRole.OWNER) {
            _uiState.update {
                recomputeDraftState(
                    it.copy(
                        isLoadingModuleStatus = false,
                        moduleStatus = it.moduleStatus.copy(enabled = false),
                        ingredients = emptyList(),
                        formulas = emptyList(),
                        selectedIngredientDetail = null,
                        selectedFormulaDetail = null,
                        ingredientForm = null,
                        referenceForm = null
                    )
                )
            }
            return
        }
        moduleStatusJob?.cancel()
        moduleStatusJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingModuleStatus = true) }
            when (val res = deps.getModuleStatusUseCase.execute(session)) {
                is DomainResult.Success -> {
                    val enabled = res.data.enabled
                    _uiState.update {
                        val updated = it.copy(
                            isLoadingModuleStatus = false,
                            moduleStatus = res.data
                        )
                        if (enabled) updated else clearOperationalData(updated)
                    }
                    if (enabled) {
                        loadAllData()
                    }
                }

                is DomainResult.Failure -> {
                    _uiState.update {
                        clearOperationalData(
                            it.copy(
                                isLoadingModuleStatus = false,
                                moduleStatus = it.moduleStatus.copy(enabled = false),
                                banner = T05Banner(
                                    message = res.safeMessage,
                                    severity = MessageSeverity.ERROR,
                                    errorCode = res.code
                                )
                            )
                        )
                    }
                }
            }
        }
    }

    fun setModuleEnabled(enabled: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, banner = null) }
            when (val res = deps.setModuleEnabledUseCase.execute(session, enabled)) {
                is DomainResult.Success -> {
                    _uiState.update { state ->
                        val updated = state.copy(
                            isSubmitting = false,
                            moduleStatus = res.data,
                            banner = T05Banner(
                                message = if (res.data.enabled) {
                                    "Modul Asisten Essential Oil diaktifkan."
                                } else {
                                    "Modul Asisten Essential Oil dinonaktifkan."
                                },
                                severity = MessageSeverity.SUCCESS
                            )
                        )
                        if (res.data.enabled) updated else clearOperationalData(updated)
                    }
                    if (res.data.enabled) {
                        loadAllData()
                    }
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
                }
            }
        }
    }

    fun loadAllData() {
        if (!_uiState.value.moduleEnabled || session.role != UserRole.OWNER) return
        loadIngredients()
        loadFormulas()
    }

    fun updateIngredientQuery(query: String) {
        _uiState.update { it.copy(ingredientQuery = query) }
        loadIngredients()
    }

    fun selectIngredientStatusFilter(status: EssentialOilRecordStatus?) {
        _uiState.update { it.copy(ingredientStatusFilter = status) }
        loadIngredients()
    }

    fun loadIngredients() {
        if (!_uiState.value.moduleEnabled || session.role != UserRole.OWNER) return
        ingredientListJob?.cancel()
        ingredientListJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingIngredients = true) }
            val current = _uiState.value
            when (
                val res = deps.listIngredientsUseCase.execute(
                    session = session,
                    query = current.ingredientQuery,
                    statusFilter = current.ingredientStatusFilter
                )
            ) {
                is DomainResult.Success -> {
                    _uiState.update {
                        recomputeDraftState(
                            it.copy(
                                isLoadingIngredients = false,
                                ingredients = syncDraftIngredientAssessments(it.draftComponents, res.data).let { _ -> res.data },
                                draftComponents = syncDraftIngredientAssessments(it.draftComponents, res.data)
                            )
                        )
                    }
                }

                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isLoadingIngredients = false,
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

    fun openIngredientDetail(ingredientId: String) {
        if (!_uiState.value.moduleEnabled || session.role != UserRole.OWNER) return
        ingredientDetailJob?.cancel()
        ingredientDetailJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingIngredientDetail = true) }
            when (val res = deps.getIngredientDetailUseCase.execute(session, ingredientId)) {
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoadingIngredientDetail = false,
                            selectedIngredientDetail = res.data
                        )
                    }
                }

                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isLoadingIngredientDetail = false,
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

    fun openCreateIngredientDialog() {
        _uiState.update { it.copy(ingredientForm = T22IngredientFormState()) }
    }

    fun openEditIngredientDialog(summary: EssentialOilIngredientSummary) {
        _uiState.update {
            it.copy(
                ingredientForm = T22IngredientFormState(
                    editingIngredientId = summary.id,
                    commonName = summary.commonName,
                    botanicalName = summary.botanicalName.orEmpty(),
                    inciName = summary.inciName.orEmpty(),
                    synonyms = summary.synonyms.orEmpty(),
                    originInfo = summary.originInfo.orEmpty(),
                    plantPart = summary.plantPart.orEmpty(),
                    extractionMethod = summary.extractionMethod.orEmpty(),
                    aromaCharacter = summary.aromaCharacter.orEmpty(),
                    supplierName = summary.supplierName.orEmpty(),
                    brandName = summary.brandName.orEmpty(),
                    ingredientNotes = summary.ingredientNotes.orEmpty(),
                    status = summary.status
                )
            )
        }
    }

    fun dismissIngredientDialog() {
        _uiState.update { it.copy(ingredientForm = null) }
    }

    fun updateIngredientForm(transform: (T22IngredientFormState) -> T22IngredientFormState) {
        _uiState.update { state ->
            val current = state.ingredientForm ?: return@update state
            state.copy(ingredientForm = transform(current).copy(errorMessage = null))
        }
    }

    fun submitIngredientForm() {
        val form = _uiState.value.ingredientForm ?: return
        val check = EssentialOilValidator.validateIngredientFields(
            commonName = form.commonName,
            botanicalName = form.botanicalName,
            inciName = form.inciName,
            synonyms = form.synonyms,
            originInfo = form.originInfo,
            plantPart = form.plantPart,
            extractionMethod = form.extractionMethod,
            aromaCharacter = form.aromaCharacter,
            supplierName = form.supplierName,
            brandName = form.brandName,
            ingredientNotes = form.ingredientNotes
        )
        if (check is DomainResult.Failure) {
            _uiState.update {
                it.copy(ingredientForm = form.copy(errorMessage = check.safeMessage))
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            val result = if (form.editingIngredientId == null) {
                deps.createIngredientUseCase.execute(
                    session = session,
                    input = CreateEssentialOilIngredientInput(
                        commonName = form.commonName,
                        botanicalName = form.botanicalName,
                        inciName = form.inciName,
                        synonyms = form.synonyms,
                        originInfo = form.originInfo,
                        plantPart = form.plantPart,
                        extractionMethod = form.extractionMethod,
                        aromaCharacter = form.aromaCharacter,
                        supplierName = form.supplierName,
                        brandName = form.brandName,
                        ingredientNotes = form.ingredientNotes
                    )
                )
            } else {
                deps.updateIngredientUseCase.execute(
                    session = session,
                    input = UpdateEssentialOilIngredientInput(
                        ingredientId = form.editingIngredientId,
                        commonName = form.commonName,
                        botanicalName = form.botanicalName,
                        inciName = form.inciName,
                        synonyms = form.synonyms,
                        originInfo = form.originInfo,
                        plantPart = form.plantPart,
                        extractionMethod = form.extractionMethod,
                        aromaCharacter = form.aromaCharacter,
                        supplierName = form.supplierName,
                        brandName = form.brandName,
                        ingredientNotes = form.ingredientNotes,
                        status = form.status
                    )
                )
            }

            when (result) {
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            ingredientForm = null,
                            selectedIngredientDetail = result.data,
                            banner = T05Banner(
                                message = "Bahan essential oil '${result.data.ingredient.commonName}' disimpan.",
                                severity = MessageSeverity.SUCCESS
                            )
                        )
                    }
                    loadIngredients()
                }

                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            ingredientForm = form.copy(errorMessage = result.safeMessage)
                        )
                    }
                }
            }
        }
    }

    fun openAddReferenceDialog(ingredient: EssentialOilIngredientSummary) {
        _uiState.update {
            it.copy(
                referenceForm = T22ReferenceFormState(
                    editingReferenceId = null,
                    ingredientId = ingredient.id,
                    ingredientCommonName = ingredient.commonName
                )
            )
        }
    }

    fun openEditReferenceDialog(
        ingredientCommonName: String,
        ref: EssentialOilSafetyReferenceRecord
    ) {
        _uiState.update {
            it.copy(
                referenceForm = T22ReferenceFormState(
                    editingReferenceId = ref.id,
                    ingredientId = ref.ingredientId,
                    ingredientCommonName = ingredientCommonName,
                    sourceType = ref.sourceType,
                    publisherName = ref.publisherName,
                    documentTitle = ref.documentTitle,
                    documentVersion = ref.documentVersion.orEmpty(),
                    referenceLocator = ref.referenceLocator.orEmpty(),
                    sourceUrl = ref.sourceUrl.orEmpty(),
                    reviewStatus = ref.reviewStatus,
                    reviewNotes = ref.reviewNotes.orEmpty()
                )
            )
        }
    }

    fun dismissReferenceDialog() {
        _uiState.update { it.copy(referenceForm = null) }
    }

    fun updateReferenceForm(transform: (T22ReferenceFormState) -> T22ReferenceFormState) {
        _uiState.update { state ->
            val current = state.referenceForm ?: return@update state
            state.copy(referenceForm = transform(current).copy(errorMessage = null))
        }
    }

    fun submitReferenceForm() {
        val form = _uiState.value.referenceForm ?: return
        val check = EssentialOilValidator.validateSafetyReferenceFields(
            sourceType = form.sourceType,
            publisherName = form.publisherName,
            documentTitle = form.documentTitle,
            documentVersion = form.documentVersion,
            publishedAtEpochMillis = null,
            reviewedAtEpochMillis = null,
            referenceLocator = form.referenceLocator,
            sourceUrl = form.sourceUrl,
            reviewStatus = form.reviewStatus,
            reviewNotes = form.reviewNotes
        )
        if (check is DomainResult.Failure) {
            _uiState.update { it.copy(referenceForm = form.copy(errorMessage = check.safeMessage)) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            val result = if (form.editingReferenceId == null) {
                deps.addSafetyReferenceUseCase.execute(
                    session = session,
                    input = AddEssentialOilSafetyReferenceInput(
                        ingredientId = form.ingredientId,
                        sourceType = form.sourceType,
                        publisherName = form.publisherName,
                        documentTitle = form.documentTitle,
                        documentVersion = form.documentVersion,
                        referenceLocator = form.referenceLocator,
                        sourceUrl = form.sourceUrl,
                        reviewStatus = form.reviewStatus,
                        reviewNotes = form.reviewNotes
                    )
                )
            } else {
                deps.updateSafetyReferenceUseCase.execute(
                    session = session,
                    input = UpdateEssentialOilSafetyReferenceInput(
                        referenceId = form.editingReferenceId,
                        sourceType = form.sourceType,
                        publisherName = form.publisherName,
                        documentTitle = form.documentTitle,
                        documentVersion = form.documentVersion,
                        referenceLocator = form.referenceLocator,
                        sourceUrl = form.sourceUrl,
                        reviewStatus = form.reviewStatus,
                        reviewNotes = form.reviewNotes
                    )
                )
            }

            when (result) {
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            referenceForm = null,
                            banner = T05Banner(
                                message = "Referensi keselamatan disimpan (${result.data.reviewStatus.displayLabel}).",
                                severity = MessageSeverity.SUCCESS
                            )
                        )
                    }
                    loadIngredients()
                    openIngredientDetail(form.ingredientId)
                }

                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            referenceForm = form.copy(errorMessage = result.safeMessage)
                        )
                    }
                }
            }
        }
    }

    fun selectFormulaType(type: EssentialOilFormulaType) {
        _uiState.update { current ->
            if (current.editingFormulaId != null) return@update current
            val updatedComponents = if (type == EssentialOilFormulaType.LAYERING) {
                current.draftComponents.map { it.copy(percentageRaw = "") }
            } else {
                current.draftComponents
            }
            recomputeDraftState(
                current.copy(
                    formulaType = type,
                    targetTotalMlRaw = if (type == EssentialOilFormulaType.LAYERING) "" else current.targetTotalMlRaw,
                    draftComponents = updatedComponents,
                    activeIdempotencyKey = UUID.randomUUID().toString()
                )
            )
        }
    }

    fun updateFormulaName(value: String) {
        _uiState.update {
            recomputeDraftState(
                it.copy(
                    formulaNameInput = value,
                    activeIdempotencyKey = UUID.randomUUID().toString()
                )
            )
        }
    }

    fun updateIntendedPurpose(value: String) {
        _uiState.update {
            recomputeDraftState(
                it.copy(
                    intendedPurposeInput = value,
                    activeIdempotencyKey = UUID.randomUUID().toString()
                )
            )
        }
    }

    fun selectExposureContext(context: ExposureContext) {
        _uiState.update {
            recomputeDraftState(
                it.copy(
                    exposureContext = context,
                    activeIdempotencyKey = UUID.randomUUID().toString()
                )
            )
        }
    }

    fun updateTargetTotalMl(raw: String) {
        _uiState.update { current ->
            if (current.formulaType == EssentialOilFormulaType.LAYERING) return@update current
            recomputeDraftState(
                current.copy(
                    targetTotalMlRaw = raw,
                    activeIdempotencyKey = UUID.randomUUID().toString()
                )
            )
        }
    }

    fun updateFormulaNotes(value: String) {
        _uiState.update {
            recomputeDraftState(
                it.copy(
                    formulaNotesInput = value,
                    activeIdempotencyKey = UUID.randomUUID().toString()
                )
            )
        }
    }

    fun updateTestNotes(value: String) {
        _uiState.update {
            recomputeDraftState(
                it.copy(
                    testNotesInput = value,
                    activeIdempotencyKey = UUID.randomUUID().toString()
                )
            )
        }
    }

    fun addIngredientToDraft(summary: EssentialOilIngredientSummary) {
        if (summary.status != EssentialOilRecordStatus.ACTIVE) {
            _uiState.update {
                it.copy(
                    banner = T05Banner(
                        message = "Bahan '${summary.commonName}' sedang diarsipkan.",
                        severity = MessageSeverity.WARNING
                    )
                )
            }
            return
        }
        _uiState.update { current ->
            if (current.draftComponents.any { it.ingredientId == summary.id }) {
                return@update current.copy(
                    banner = T05Banner(
                        message = "Bahan '${summary.commonName}' sudah ada dalam daftar formula.",
                        severity = MessageSeverity.INFO
                    )
                )
            }
            val nextList = current.draftComponents + T22DraftComponentUi(ingredient = summary)
            recomputeDraftState(
                current.copy(
                    draftComponents = nextList,
                    aiBoundaryPreview = null,
                    activeIdempotencyKey = UUID.randomUUID().toString()
                )
            )
        }
    }

    fun removeDraftComponent(ingredientId: String) {
        _uiState.update { current ->
            recomputeDraftState(
                current.copy(
                    draftComponents = current.draftComponents.filterNot { it.ingredientId == ingredientId },
                    aiBoundaryPreview = null,
                    activeIdempotencyKey = UUID.randomUUID().toString()
                )
            )
        }
    }

    fun updateDraftComponentPercentage(ingredientId: String, raw: String) {
        _uiState.update { current ->
            if (current.formulaType == EssentialOilFormulaType.LAYERING) return@update current
            val updated = current.draftComponents.map { row ->
                if (row.ingredientId == ingredientId) row.copy(percentageRaw = raw) else row
            }
            recomputeDraftState(
                current.copy(
                    draftComponents = updated,
                    activeIdempotencyKey = UUID.randomUUID().toString()
                )
            )
        }
    }

    fun moveDraftComponentUp(ingredientId: String) {
        _uiState.update { current ->
            val idx = current.draftComponents.indexOfFirst { it.ingredientId == ingredientId }
            if (idx <= 0) return@update current
            val mutable = current.draftComponents.toMutableList()
            val item = mutable.removeAt(idx)
            mutable.add(idx - 1, item)
            recomputeDraftState(
                current.copy(
                    draftComponents = mutable,
                    activeIdempotencyKey = UUID.randomUUID().toString()
                )
            )
        }
    }

    fun moveDraftComponentDown(ingredientId: String) {
        _uiState.update { current ->
            val idx = current.draftComponents.indexOfFirst { it.ingredientId == ingredientId }
            if (idx < 0 || idx >= current.draftComponents.lastIndex) return@update current
            val mutable = current.draftComponents.toMutableList()
            val item = mutable.removeAt(idx)
            mutable.add(idx + 1, item)
            recomputeDraftState(
                current.copy(
                    draftComponents = mutable,
                    activeIdempotencyKey = UUID.randomUUID().toString()
                )
            )
        }
    }

    fun startNewFormulaDraft() {
        _uiState.update { current ->
            recomputeDraftState(
                current.copy(
                    editingFormulaId = null,
                    editingBaseVersionNumber = null,
                    formulaNameInput = "",
                    intendedPurposeInput = "",
                    exposureContext = ExposureContext.UNSPECIFIED,
                    targetTotalMlRaw = "",
                    formulaNotesInput = "",
                    testNotesInput = "",
                    draftComponents = emptyList(),
                    aiBoundaryPreview = null,
                    activeIdempotencyKey = UUID.randomUUID().toString(),
                    banner = null
                )
            )
        }
    }

    fun saveFormula() {
        val current = recomputeDraftState(_uiState.value)
        if (!current.moduleEnabled || session.role != UserRole.OWNER) {
            _uiState.update {
                it.copy(
                    banner = T05Banner(
                        message = "Modul Essential Oil sedang nonaktif atau akun bukan OWNER.",
                        severity = MessageSeverity.ERROR
                    )
                )
            }
            return
        }
        val targetMlResult = if (current.formulaType == EssentialOilFormulaType.LAYERING) {
            DomainResult.Success(null)
        } else {
            EssentialOilValidator.parseOptionalTargetTotalMl(current.targetTotalMlRaw)
        }
        if (targetMlResult is DomainResult.Failure) {
            _uiState.update {
                it.copy(
                    banner = T05Banner(
                        message = targetMlResult.safeMessage,
                        severity = MessageSeverity.ERROR,
                        errorCode = targetMlResult.code
                    )
                )
            }
            return
        }
        val targetTotalMl = (targetMlResult as DomainResult.Success).data
        val componentInputs = current.draftComponents.map { row ->
            EssentialOilFormulaComponentInput(
                ingredientId = row.ingredientId,
                percentage = if (current.formulaType == EssentialOilFormulaType.LAYERING) null else row.percentageInt
            )
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, banner = null) }
            val result = if (current.editingFormulaId == null) {
                deps.saveFormulaUseCase.execute(
                    session = session,
                    input = CreateEssentialOilFormulaInput(
                        formulaName = current.formulaNameInput,
                        formulaType = current.formulaType,
                        intendedPurpose = current.intendedPurposeInput,
                        exposureContext = current.exposureContext,
                        targetTotalMl = targetTotalMl,
                        formulaNotes = current.formulaNotesInput,
                        testNotes = current.testNotesInput,
                        components = componentInputs,
                        idempotencyKey = current.activeIdempotencyKey
                    )
                )
            } else {
                deps.createFormulaVersionUseCase.execute(
                    session = session,
                    input = CreateEssentialOilFormulaVersionInput(
                        formulaId = current.editingFormulaId,
                        formulaName = current.formulaNameInput,
                        intendedPurpose = current.intendedPurposeInput,
                        exposureContext = current.exposureContext,
                        targetTotalMl = targetTotalMl,
                        formulaNotes = current.formulaNotesInput,
                        testNotes = current.testNotesInput,
                        components = componentInputs,
                        idempotencyKey = current.activeIdempotencyKey
                    )
                )
            }

            when (result) {
                is DomainResult.Success -> {
                    val saved = result.data
                    _uiState.update {
                        recomputeDraftState(
                            it.copy(
                                isSubmitting = false,
                                selectedFormulaDetail = saved,
                                editingFormulaId = saved.summary.id,
                                editingBaseVersionNumber = saved.summary.latestVersionNumber,
                                activeIdempotencyKey = UUID.randomUUID().toString(),
                                selectedTab = T22WorkspaceTab.FORMULAS,
                                banner = T05Banner(
                                    message = "Formula '${saved.summary.formulaName}' (${saved.summary.formulaType.displayLabel}) v${saved.summary.latestVersionNumber} tersimpan.",
                                    severity = MessageSeverity.SUCCESS
                                )
                            )
                        )
                    }
                    loadFormulas()
                }

                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            banner = T05Banner(
                                message = result.safeMessage,
                                severity = MessageSeverity.ERROR,
                                errorCode = result.code
                            )
                        )
                    }
                }
            }
        }
    }

    fun updateFormulaQuery(query: String) {
        _uiState.update { it.copy(formulaQuery = query) }
        loadFormulas()
    }

    fun selectFormulaStatusFilter(status: EssentialOilRecordStatus?) {
        _uiState.update { it.copy(formulaStatusFilter = status) }
        loadFormulas()
    }

    fun loadFormulas() {
        if (!_uiState.value.moduleEnabled || session.role != UserRole.OWNER) return
        formulaListJob?.cancel()
        formulaListJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingFormulas = true) }
            val current = _uiState.value
            when (
                val res = deps.listFormulasUseCase.execute(
                    session = session,
                    query = current.formulaQuery,
                    statusFilter = current.formulaStatusFilter
                )
            ) {
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoadingFormulas = false,
                            formulas = res.data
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
        if (!_uiState.value.moduleEnabled || session.role != UserRole.OWNER) return
        formulaDetailJob?.cancel()
        formulaDetailJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingFormulaDetail = true) }
            when (val res = deps.getFormulaDetailUseCase.execute(session, formulaId)) {
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoadingFormulaDetail = false,
                            selectedFormulaDetail = res.data
                        )
                    }
                }

                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isLoadingFormulaDetail = false,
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

    fun loadVersionIntoDraft(version: EssentialOilFormulaVersionRecord) {
        val ingredientsById = _uiState.value.ingredients.associateBy { it.id }
        val draftRows = version.components.sortedBy { it.componentOrder }.mapNotNull { comp ->
            val currentIngredient = ingredientsById[comp.ingredientId]
                ?: return@mapNotNull null
            T22DraftComponentUi(
                ingredient = currentIngredient,
                percentageRaw = if (version.formulaTypeSnapshot == EssentialOilFormulaType.BLENDING) {
                    comp.percentage?.toString().orEmpty()
                } else {
                    ""
                }
            )
        }
        val missingCount = version.components.size - draftRows.size
        _uiState.update { current ->
            recomputeDraftState(
                current.copy(
                    selectedTab = T22WorkspaceTab.BUILDER,
                    editingFormulaId = version.formulaId,
                    editingBaseVersionNumber = version.versionNumber,
                    formulaNameInput = version.formulaNameSnapshot,
                    formulaType = version.formulaTypeSnapshot,
                    intendedPurposeInput = version.intendedPurposeSnapshot.orEmpty(),
                    exposureContext = version.exposureContextSnapshot,
                    targetTotalMlRaw = if (version.formulaTypeSnapshot == EssentialOilFormulaType.LAYERING) {
                        ""
                    } else {
                        version.targetTotalMl?.toString().orEmpty()
                    },
                    formulaNotesInput = version.formulaNotes.orEmpty(),
                    testNotesInput = version.testNotes.orEmpty(),
                    draftComponents = draftRows,
                    aiBoundaryPreview = null,
                    activeIdempotencyKey = UUID.randomUUID().toString(),
                    banner = if (missingCount > 0) {
                        T05Banner(
                            message = "$missingCount bahan dari versi v${version.versionNumber} tidak aktif/tidak dimuat; periksa komposisi sebelum menyimpan versi baru.",
                            severity = MessageSeverity.WARNING
                        )
                    } else {
                        T05Banner(
                            message = "Memuat v${version.versionNumber} untuk menyusun versi baru (versi lama tetap utuh).",
                            severity = MessageSeverity.INFO
                        )
                    }
                )
            )
        }
    }

    fun setFormulaStatus(formulaId: String, status: EssentialOilRecordStatus) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            when (
                val res = deps.setFormulaStatusUseCase.execute(
                    session = session,
                    input = SetEssentialOilFormulaStatusInput(
                        formulaId = formulaId,
                        status = status
                    )
                )
            ) {
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            banner = T05Banner(
                                message = if (status == EssentialOilRecordStatus.ARCHIVED) {
                                    "Formula '${res.data.formulaName}' diarsipkan."
                                } else {
                                    "Formula '${res.data.formulaName}' diaktifkan kembali."
                                },
                                severity = MessageSeverity.SUCCESS
                            )
                        )
                    }
                    loadFormulas()
                    openFormulaDetail(formulaId)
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
                }
            }
        }
    }

    fun prepareAiContextBoundaryPreview() {
        val current = _uiState.value
        val ids = current.draftComponents.map { it.ingredientId }
        viewModelScope.launch {
            when (
                val res = deps.prepareAiContextUseCase.execute(
                    session = session,
                    requestId = UUID.randomUUID().toString(),
                    ingredientIds = ids,
                    exposureContext = current.exposureContext,
                    intendedPurpose = current.intendedPurposeInput
                )
            ) {
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            aiBoundaryPreview = res.data,
                            banner = T05Banner(
                                message = res.data.boundaryNotice,
                                severity = MessageSeverity.INFO
                            )
                        )
                    }
                }

                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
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

    private fun clearOperationalData(state: T22EssentialOilUiState): T22EssentialOilUiState =
        recomputeDraftState(
            state.copy(
                ingredients = emptyList(),
                selectedIngredientDetail = null,
                ingredientForm = null,
                referenceForm = null,
                formulas = emptyList(),
                selectedFormulaDetail = null,
                editingFormulaId = null,
                editingBaseVersionNumber = null,
                draftComponents = emptyList(),
                aiBoundaryPreview = null
            )
        )

    private fun syncDraftIngredientAssessments(
        draft: List<T22DraftComponentUi>,
        latestIngredients: List<EssentialOilIngredientSummary>
    ): List<T22DraftComponentUi> {
        if (draft.isEmpty()) return draft
        val byId = latestIngredients.associateBy { it.id }
        return draft.map { row ->
            val fresh = byId[row.ingredientId]
            if (fresh != null) row.copy(ingredient = fresh) else row
        }
    }

    private fun recomputeDraftState(state: T22EssentialOilUiState): T22EssentialOilUiState {
        val assessments = state.draftComponents.map { it.ingredient.safetyAssessment }
        val (_, safetyNotice) = if (assessments.isEmpty()) {
            false to ""
        } else {
            EssentialOilValidator.synthesizeFormulaSafetyNotice(assessments)
        }
        val warnings = assessments.flatMap { it.warnings }.distinct()

        if (state.formulaType == EssentialOilFormulaType.LAYERING) {
            val validationMessage = when {
                state.formulaNameInput.trim().isEmpty() ->
                    "Isi nama formula layering terlebih dahulu."
                state.draftComponents.isEmpty() ->
                    "Pilih minimal 1 bahan essential oil untuk urutan layering."
                else -> null
            }
            return state.copy(
                liveTotalPercentage = 0,
                liveAllocationsByIngredientId = emptyMap(),
                draftSafetyWarnings = warnings,
                draftSafetyNoticePreview = safetyNotice,
                compositionValidationMessage = validationMessage,
                isCompositionValid = validationMessage == null
            )
        }

        val parsedPercentages = state.draftComponents.map { row ->
            val raw = row.percentageRaw.trim()
            val intVal = raw.toIntOrNull()
            row to intVal
        }
        val totalPct = parsedPercentages.sumOf { (_, pct) ->
            if (pct != null && pct in 1..100) pct else 0
        }
        val targetCheck = EssentialOilValidator.parseOptionalTargetTotalMl(state.targetTotalMlRaw)
        val hasDecimalOrBadPct = parsedPercentages.any { (row, pct) ->
            row.percentageRaw.trim().isNotEmpty() && (pct == null || pct < 1 || pct > 100)
        }
        val hasEmptyPct = parsedPercentages.any { (row, _) -> row.percentageRaw.trim().isEmpty() }

        var allocations = emptyMap<String, Int?>()
        val validationMessage: String? = when {
            state.formulaNameInput.trim().isEmpty() ->
                "Isi nama formula blending terlebih dahulu."
            state.draftComponents.size < 2 ->
                "Pilih minimal 2 bahan essential oil berbeda untuk blending."
            hasDecimalOrBadPct ->
                "Persentase tiap bahan wajib bilangan bulat 1 sampai 100."
            hasEmptyPct ->
                "Lengkapi persentase semua bahan agar total tepat 100%."
            totalPct != 100 ->
                "Total persentase wajib tepat 100% (saat ini $totalPct%)."
            targetCheck is DomainResult.Failure ->
                targetCheck.safeMessage
            else -> {
                val targetMl = (targetCheck as DomainResult.Success).data
                val compInputs = parsedPercentages.map { (row, pct) ->
                    EssentialOilFormulaComponentInput(
                        ingredientId = row.ingredientId,
                        percentage = pct
                    )
                }
                when (
                    val res = EssentialOilValidator.validateAndAllocateComposition(
                        formulaType = EssentialOilFormulaType.BLENDING,
                        targetTotalMl = targetMl,
                        components = compInputs
                    )
                ) {
                    is DomainResult.Success -> {
                        allocations = res.data.associate { it.ingredientId to it.calculatedVolumeMl }
                        null
                    }
                    is DomainResult.Failure -> res.safeMessage
                }
            }
        }

        return state.copy(
            liveTotalPercentage = totalPct,
            liveAllocationsByIngredientId = allocations,
            draftSafetyWarnings = warnings,
            draftSafetyNoticePreview = safetyNotice,
            compositionValidationMessage = validationMessage,
            isCompositionValid = validationMessage == null
        )
    }

    class Factory(
        private val deps: T22Dependencies,
        private val session: SessionContext
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(T22EssentialOilViewModel::class.java)) {
                return T22EssentialOilViewModel(deps, session) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
