package com.sumberbarokah.posparfumrefill.presentation.t22

import com.sumberbarokah.posparfumrefill.domain.essentialoil.AddEssentialOilSafetyReferenceUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.CreateEssentialOilFormulaVersionUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.CreateEssentialOilIngredientUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilAiContextBoundary
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilFormulaDetail
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilFormulaSummary
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilFormulaType
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilIngredientDetail
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilIngredientSummary
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilModuleStatus
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilRecordStatus
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilSourceType
import com.sumberbarokah.posparfumrefill.domain.essentialoil.ExposureContext
import com.sumberbarokah.posparfumrefill.domain.essentialoil.GetEssentialOilFormulaDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.GetEssentialOilIngredientDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.GetEssentialOilModuleStatusUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.ListEssentialOilFormulasUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.ListEssentialOilIngredientsUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.ListEssentialOilSafetyReferencesUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.PrepareEssentialOilAiContextUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.SafetyReviewStatus
import com.sumberbarokah.posparfumrefill.domain.essentialoil.SaveEssentialOilFormulaUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.SetEssentialOilFormulaStatusUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.SetEssentialOilModuleEnabledUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.UpdateEssentialOilIngredientUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.UpdateEssentialOilSafetyReferenceUseCase
import com.sumberbarokah.posparfumrefill.domain.essentialoil.ValidateEssentialOilFormulaUseCase
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t05.T05Banner
import java.util.UUID

data class T22Dependencies(
    val getModuleStatusUseCase: GetEssentialOilModuleStatusUseCase,
    val setModuleEnabledUseCase: SetEssentialOilModuleEnabledUseCase,
    val createIngredientUseCase: CreateEssentialOilIngredientUseCase,
    val updateIngredientUseCase: UpdateEssentialOilIngredientUseCase,
    val listIngredientsUseCase: ListEssentialOilIngredientsUseCase,
    val getIngredientDetailUseCase: GetEssentialOilIngredientDetailUseCase,
    val addSafetyReferenceUseCase: AddEssentialOilSafetyReferenceUseCase,
    val updateSafetyReferenceUseCase: UpdateEssentialOilSafetyReferenceUseCase,
    val listSafetyReferencesUseCase: ListEssentialOilSafetyReferencesUseCase,
    val validateFormulaUseCase: ValidateEssentialOilFormulaUseCase,
    val saveFormulaUseCase: SaveEssentialOilFormulaUseCase,
    val createFormulaVersionUseCase: CreateEssentialOilFormulaVersionUseCase,
    val listFormulasUseCase: ListEssentialOilFormulasUseCase,
    val getFormulaDetailUseCase: GetEssentialOilFormulaDetailUseCase,
    val setFormulaStatusUseCase: SetEssentialOilFormulaStatusUseCase,
    val prepareAiContextUseCase: PrepareEssentialOilAiContextUseCase
)

enum class T22WorkspaceTab(val label: String) {
    INGREDIENTS("Master Bahan"),
    BUILDER("Susun Formula"),
    FORMULAS("Riwayat Formula")
}

data class T22IngredientFormState(
    val editingIngredientId: String? = null,
    val commonName: String = "",
    val botanicalName: String = "",
    val inciName: String = "",
    val synonyms: String = "",
    val originInfo: String = "",
    val plantPart: String = "",
    val extractionMethod: String = "",
    val aromaCharacter: String = "",
    val supplierName: String = "",
    val brandName: String = "",
    val ingredientNotes: String = "",
    val status: EssentialOilRecordStatus = EssentialOilRecordStatus.ACTIVE,
    val errorMessage: String? = null
)

data class T22ReferenceFormState(
    val editingReferenceId: String? = null,
    val ingredientId: String = "",
    val ingredientCommonName: String = "",
    val sourceType: EssentialOilSourceType = EssentialOilSourceType.SUPPLIER_SDS,
    val publisherName: String = "",
    val documentTitle: String = "",
    val documentVersion: String = "",
    val referenceLocator: String = "",
    val sourceUrl: String = "",
    val reviewStatus: SafetyReviewStatus = SafetyReviewStatus.UNREVIEWED,
    val reviewNotes: String = "",
    val errorMessage: String? = null
)

data class T22DraftComponentUi(
    val ingredient: EssentialOilIngredientSummary,
    val percentageRaw: String = ""
) {
    val ingredientId: String
        get() = ingredient.id

    val percentageInt: Int?
        get() = percentageRaw.trim().toIntOrNull()
}

data class T22EssentialOilUiState(
    val session: SessionContext,
    val moduleStatus: EssentialOilModuleStatus = EssentialOilModuleStatus(
        tenantId = session.tenantId,
        enabled = false
    ),
    val isLoadingModuleStatus: Boolean = false,
    val isLoadingIngredients: Boolean = false,
    val isLoadingIngredientDetail: Boolean = false,
    val isLoadingFormulas: Boolean = false,
    val isLoadingFormulaDetail: Boolean = false,
    val isSubmitting: Boolean = false,
    val selectedTab: T22WorkspaceTab = T22WorkspaceTab.INGREDIENTS,
    val ingredientQuery: String = "",
    val ingredientStatusFilter: EssentialOilRecordStatus? = null,
    val ingredients: List<EssentialOilIngredientSummary> = emptyList(),
    val selectedIngredientDetail: EssentialOilIngredientDetail? = null,
    val ingredientForm: T22IngredientFormState? = null,
    val referenceForm: T22ReferenceFormState? = null,
    val formulaQuery: String = "",
    val formulaStatusFilter: EssentialOilRecordStatus? = null,
    val formulas: List<EssentialOilFormulaSummary> = emptyList(),
    val selectedFormulaDetail: EssentialOilFormulaDetail? = null,
    val editingFormulaId: String? = null,
    val editingBaseVersionNumber: Int? = null,
    val formulaNameInput: String = "",
    val formulaType: EssentialOilFormulaType = EssentialOilFormulaType.BLENDING,
    val intendedPurposeInput: String = "",
    val exposureContext: ExposureContext = ExposureContext.UNSPECIFIED,
    val targetTotalMlRaw: String = "",
    val formulaNotesInput: String = "",
    val testNotesInput: String = "",
    val draftComponents: List<T22DraftComponentUi> = emptyList(),
    val liveTotalPercentage: Int = 0,
    val liveAllocationsByIngredientId: Map<String, Int?> = emptyMap(),
    val draftSafetyWarnings: List<String> = emptyList(),
    val draftSafetyNoticePreview: String = "",
    val compositionValidationMessage: String? = null,
    val isCompositionValid: Boolean = false,
    val aiBoundaryPreview: EssentialOilAiContextBoundary? = null,
    val activeIdempotencyKey: String = UUID.randomUUID().toString(),
    val banner: T05Banner? = null
) {
    val moduleEnabled: Boolean
        get() = moduleStatus.enabled

    val hasOpenDialog: Boolean
        get() = ingredientForm != null || referenceForm != null
}
