package com.sumberbarokah.posparfumrefill.presentation.t08

import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.catalog.SearchCatalogUseCase
import com.sumberbarokah.posparfumrefill.domain.discount.ApplicableDiscountEvaluation
import com.sumberbarokah.posparfumrefill.domain.discount.CalculateApplicableDiscountUseCase
import com.sumberbarokah.posparfumrefill.domain.discount.CreateDiscountPolicyUseCase
import com.sumberbarokah.posparfumrefill.domain.discount.DeactivateDiscountPolicyUseCase
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountPolicyRecord
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountTargetScope
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountType
import com.sumberbarokah.posparfumrefill.domain.discount.EligibleDiscountOptionUi
import com.sumberbarokah.posparfumrefill.domain.discount.ListDiscountPoliciesUseCase
import com.sumberbarokah.posparfumrefill.domain.discount.UpdateDiscountPolicyUseCase
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity

data class T08Dependencies(
    val clockProvider: ClockProvider,
    val listDiscountPoliciesUseCase: ListDiscountPoliciesUseCase,
    val createDiscountPolicyUseCase: CreateDiscountPolicyUseCase,
    val updateDiscountPolicyUseCase: UpdateDiscountPolicyUseCase,
    val deactivateDiscountPolicyUseCase: DeactivateDiscountPolicyUseCase,
    val calculateApplicableDiscountUseCase: CalculateApplicableDiscountUseCase,
    val searchCatalogUseCase: SearchCatalogUseCase
)

data class T08Banner(
    val message: String,
    val severity: MessageSeverity
)

data class DiscountTargetProductOption(
    val productId: ProductId,
    val name: String,
    val categoryLabel: String
)

data class DiscountPolicyFormState(
    val editingPolicyId: String? = null,
    val name: String = "",
    val discountType: DiscountType = DiscountType.FIXED,
    val valueRaw: String = "",
    val scope: DiscountTargetScope = DiscountTargetScope.ALL_SUPPORTED_ITEMS,
    val selectedProductIds: Set<ProductId> = emptySet(),
    val startDateRaw: String = "",
    val endDateRaw: String = "",
    val hasNoEndDate: Boolean = false,
    val isActive: Boolean = true,
    val fieldErrors: Map<String, String> = emptyMap(),
    val isSaving: Boolean = false
) {
    val isEditMode: Boolean
        get() = editingPolicyId != null
}

data class T08UiState(
    val session: SessionContext,
    val isLoading: Boolean = false,
    val policies: List<DiscountPolicyRecord> = emptyList(),
    val targetProductOptions: List<DiscountTargetProductOption> = emptyList(),
    val eligibleEvaluations: List<ApplicableDiscountEvaluation> = emptyList(),
    val selectedPolicyId: String? = null,
    val appliedEvaluation: ApplicableDiscountEvaluation? = null,
    val cartValidationError: String? = null,
    val banner: T08Banner? = null,
    val showForm: Boolean = false,
    val form: DiscountPolicyFormState = DiscountPolicyFormState(),
    val dataVersion: Int = 0
) {
    val isOwner: Boolean
        get() = session.role == UserRole.OWNER

    val eligibleOptions: List<EligibleDiscountOptionUi>
        get() = eligibleEvaluations.map(EligibleDiscountOptionUi::fromEvaluation)

    val appliedDiscountAmount: Rupiah
        get() = appliedEvaluation?.actualDiscount ?: Rupiah.ZERO

    val appliedDiscountName: String?
        get() = appliedEvaluation?.policy?.name
}
