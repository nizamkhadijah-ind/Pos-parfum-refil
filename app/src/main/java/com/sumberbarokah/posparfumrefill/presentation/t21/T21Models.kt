package com.sumberbarokah.posparfumrefill.presentation.t21

import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendAromaCandidate
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendAromaFilter
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendFormulaDetail
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendFormulaSummary
import com.sumberbarokah.posparfumrefill.domain.blendassistant.CreateBlendFormulaUseCase
import com.sumberbarokah.posparfumrefill.domain.blendassistant.GetBlendFormulaDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.blendassistant.ListCustomerBlendFormulasUseCase
import com.sumberbarokah.posparfumrefill.domain.blendassistant.SaveBlendFormulaVersionUseCase
import com.sumberbarokah.posparfumrefill.domain.blendassistant.SearchBlendAromasUseCase
import com.sumberbarokah.posparfumrefill.domain.blendassistant.SetBlendFormulaStatusUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerProfileRecord
import com.sumberbarokah.posparfumrefill.domain.customer.SearchCustomersUseCase
import com.sumberbarokah.posparfumrefill.domain.knowledge.FragranceKnowledgeContextItem
import com.sumberbarokah.posparfumrefill.domain.knowledge.RetrieveT21RawMaterialContextUseCase
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t05.T05Banner
import java.util.UUID

data class T21Dependencies(
    val searchBlendAromasUseCase: SearchBlendAromasUseCase,
    val listCustomerBlendFormulasUseCase: ListCustomerBlendFormulasUseCase,
    val getBlendFormulaDetailUseCase: GetBlendFormulaDetailUseCase,
    val createBlendFormulaUseCase: CreateBlendFormulaUseCase,
    val saveBlendFormulaVersionUseCase: SaveBlendFormulaVersionUseCase,
    val setBlendFormulaStatusUseCase: SetBlendFormulaStatusUseCase,
    val searchCustomersUseCase: SearchCustomersUseCase,
    val retrieveT21RawMaterialContextUseCase: RetrieveT21RawMaterialContextUseCase? = null
)

enum class T21SectionTab {
    COMPOSER,
    FORMULAS
}

data class T21DraftComponentUi(
    val candidate: BlendAromaCandidate,
    val percentageRaw: String = ""
) {
    val identityKey: String
        get() = candidate.identityKey

    val percentageInt: Int?
        get() = percentageRaw.trim().toIntOrNull()
}

data class T21BlendAssistantUiState(
    val session: SessionContext,
    val isLoadingAromas: Boolean = false,
    val isLoadingFormulas: Boolean = false,
    val isLoadingDetail: Boolean = false,
    val isLoadingCustomers: Boolean = false,
    val isSubmitting: Boolean = false,
    val aromaQuery: String = "",
    val aromaFilter: BlendAromaFilter = BlendAromaFilter.ALL,
    val aromaCandidates: List<BlendAromaCandidate> = emptyList(),
    val centralCatalogAvailable: Boolean = true,
    val centralCatalogNotice: String? = null,
    val customerSearchQuery: String = "",
    val customerOptions: List<CustomerProfileRecord> = emptyList(),
    val showCustomerPickerDialog: Boolean = false,
    val selectedCustomer: CustomerProfileRecord? = null,
    val editingFormulaId: String? = null,
    val editingBaseVersionNumber: Int? = null,
    val formulaNameInput: String = "",
    val targetTotalMlRaw: String = "",
    val testNotesInput: String = "",
    val draftComponents: List<T21DraftComponentUi> = emptyList(),
    val rawMaterialContextByKey: Map<String, List<FragranceKnowledgeContextItem>> = emptyMap(),
    val liveTotalPercentage: Int = 0,
    val liveAllocationsByKey: Map<String, Int?> = emptyMap(),
    val compositionValidationMessage: String? = null,
    val isCompositionValid: Boolean = false,
    val customerFormulas: List<BlendFormulaSummary> = emptyList(),
    val includeArchivedFormulas: Boolean = true,
    val selectedFormulaDetail: BlendFormulaDetail? = null,
    val selectedPhoneTab: T21SectionTab = T21SectionTab.COMPOSER,
    val showSaveRequiresCustomerNotice: Boolean = false,
    val activeIdempotencyKey: String = UUID.randomUUID().toString(),
    val banner: T05Banner? = null
) {
    val hasOpenDialog: Boolean
        get() = showCustomerPickerDialog
}
