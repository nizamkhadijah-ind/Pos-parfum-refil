package com.sumberbarokah.posparfumrefill.presentation.t09

import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutAttemptSummary
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutCartUseCase
import com.sumberbarokah.posparfumrefill.domain.checkout.DecideStockUsageApprovalUseCase
import com.sumberbarokah.posparfumrefill.domain.checkout.GetOpenCheckoutAttemptUseCase
import com.sumberbarokah.posparfumrefill.domain.checkout.ListPendingStockUsageApprovalsUseCase
import com.sumberbarokah.posparfumrefill.domain.checkout.ReconcileCheckoutAttemptUseCase
import com.sumberbarokah.posparfumrefill.domain.checkout.RequestStockUsageApprovalUseCase
import com.sumberbarokah.posparfumrefill.domain.checkout.SettledTransactionSummary
import com.sumberbarokah.posparfumrefill.domain.checkout.StockUsageApprovalRecord
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerProfileRecord
import com.sumberbarokah.posparfumrefill.domain.customer.SearchCustomersUseCase
import com.sumberbarokah.posparfumrefill.domain.discount.ListDiscountPoliciesUseCase
import com.sumberbarokah.posparfumrefill.domain.loyalty.BisiRefillAllocation
import com.sumberbarokah.posparfumrefill.domain.loyalty.LoyaltyConfigRecord
import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentMethod
import com.sumberbarokah.posparfumrefill.domain.promotion.AppliedPromotionEvaluation
import com.sumberbarokah.posparfumrefill.domain.promotion.GrantedBonusItemSpec
import com.sumberbarokah.posparfumrefill.domain.promotion.PreviewCheckoutBenefitsUseCase
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity

data class T09Dependencies(
    val checkoutCartUseCase: CheckoutCartUseCase,
    val getOpenCheckoutAttemptUseCase: GetOpenCheckoutAttemptUseCase,
    val reconcileCheckoutAttemptUseCase: ReconcileCheckoutAttemptUseCase,
    val requestStockUsageApprovalUseCase: RequestStockUsageApprovalUseCase,
    val decideStockUsageApprovalUseCase: DecideStockUsageApprovalUseCase,
    val listPendingStockUsageApprovalsUseCase: ListPendingStockUsageApprovalsUseCase,
    val clockProvider: ClockProvider,
    val searchCustomersUseCase: SearchCustomersUseCase? = null,
    val previewCheckoutBenefitsUseCase: PreviewCheckoutBenefitsUseCase? = null,
    val listDiscountPoliciesUseCase: ListDiscountPoliciesUseCase? = null
)

data class T09Banner(
    val message: String,
    val severity: MessageSeverity
)

data class PaymentDraftRow(
    val id: String,
    val method: PaymentMethod = PaymentMethod.CASH,
    val amountRaw: String = "",
    val referenceNote: String = ""
) {
    val parsedAmount: Long
        get() = amountRaw.trim().toLongOrNull()?.coerceAtLeast(0L) ?: 0L
}

data class UsageApprovalCandidateUi(
    val cartLineId: String,
    val productName: String,
    val inventoryItemId: InventoryItemId,
    val requestedMl: Int
)

data class BisiRefillLineOptionUi(
    val cartLineId: String,
    val productName: String,
    val fillMl: Int,
    val unitPricePerMlRupiah: Long
)

/**
 * UI state checkout T09.
 * Keamanan tampilan: tidak memuat volume metanol (ml), unit_cost_scaled, atau HPP untuk kasir/pelanggan.
 */
data class T09CheckoutUiState(
    val session: SessionContext,
    val cartId: String? = null,
    val showCheckoutDialog: Boolean = false,
    val activeAttemptId: String? = null,
    val selectedCustomer: CustomerProfileRecord? = null,
    val customerSearchQuery: String = "",
    val customerSearchResults: List<CustomerProfileRecord> = emptyList(),
    val isSearchingCustomers: Boolean = false,
    val customerName: String = "",
    val customerContact: String = "",
    val paymentRows: List<PaymentDraftRow> = emptyList(),
    val grossTotal: Rupiah = Rupiah.ZERO,
    val discountTotal: Rupiah = Rupiah.ZERO,
    val discountName: String? = null,
    val selectedDiscountPolicyId: String? = null,
    val hasFreeWashSelected: Boolean = false,
    val grandTotal: Rupiah = Rupiah.ZERO,
    val appliedPromotions: List<AppliedPromotionEvaluation> = emptyList(),
    val bonusItemsPreview: List<GrantedBonusItemSpec> = emptyList(),
    val bonusPointsPreview: Long = 0L,
    val bisiEnabled: Boolean = true,
    val bisiMaxFreeRefillMl: Int? = null,
    val bisiRewardLabel: String = LoyaltyConfigRecord.DEFAULT_BISI_REWARD_LABEL,
    val customerBisiRewardBalance: Long = 0L,
    val customerPointBalance: Long = 0L,
    val bisiEligibleRefillLines: List<BisiRefillLineOptionUi> = emptyList(),
    val redeemBisiReward: Boolean = false,
    val selectedBisiCartLineId: String? = null,
    val bisiAllocationPreview: BisiRefillAllocation? = null,
    val isLoadingBenefitsPreview: Boolean = false,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val canRequestUsageApproval: Boolean = false,
    val approvalCandidates: List<UsageApprovalCandidateUi> = emptyList(),
    val isRequestingApproval: Boolean = false,
    val lastSettledTransaction: SettledTransactionSummary? = null,
    val openAttemptToReconcile: CheckoutAttemptSummary? = null,
    val isReconciling: Boolean = false,
    val banner: T09Banner? = null,
    val pendingApprovals: List<StockUsageApprovalRecord> = emptyList(),
    val isLoadingApprovals: Boolean = false,
    val isMutatingApproval: Boolean = false
) {
    val isOwner: Boolean
        get() = session.role == UserRole.OWNER

    val totalEnteredPayment: Long
        get() = paymentRows.fold(0L) { acc, row ->
            try {
                Math.addExact(acc, row.parsedAmount)
            } catch (_: ArithmeticException) {
                Long.MAX_VALUE
            }
        }

    val remainingPaymentBalance: Long
        get() = grandTotal.amount - totalEnteredPayment
}
