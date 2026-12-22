package com.sumberbarokah.posparfumrefill.presentation.t11

import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.checkout.SaleTransactionStatus
import com.sumberbarokah.posparfumrefill.domain.history.HistoryPeriodPreset
import com.sumberbarokah.posparfumrefill.domain.history.SearchTransactionHistoryUseCase
import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentMethod
import com.sumberbarokah.posparfumrefill.domain.refund.CreateRefundUseCase
import com.sumberbarokah.posparfumrefill.domain.refund.GetRefundableTransactionDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.refund.ListOpenCashSessionsForRefundUseCase
import com.sumberbarokah.posparfumrefill.domain.refund.ListSaleTransactionsUseCase
import com.sumberbarokah.posparfumrefill.domain.refund.OpenCashSessionOption
import com.sumberbarokah.posparfumrefill.domain.refund.RefundCalculator
import com.sumberbarokah.posparfumrefill.domain.refund.RefundConstants
import com.sumberbarokah.posparfumrefill.domain.refund.RefundMode
import com.sumberbarokah.posparfumrefill.domain.refund.RefundRecord
import com.sumberbarokah.posparfumrefill.domain.refund.RefundableTransactionDetail
import com.sumberbarokah.posparfumrefill.domain.refund.SaleTransactionListItem
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity

data class T11Dependencies(
    val listSaleTransactionsUseCase: ListSaleTransactionsUseCase,
    val getRefundableTransactionDetailUseCase: GetRefundableTransactionDetailUseCase,
    val listOpenCashSessionsForRefundUseCase: ListOpenCashSessionsForRefundUseCase,
    val createRefundUseCase: CreateRefundUseCase,
    val clockProvider: ClockProvider,
    val searchTransactionHistoryUseCase: SearchTransactionHistoryUseCase? = null
)

data class T11Banner(
    val message: String,
    val severity: MessageSeverity
)

data class T11RefundLineDraft(
    val saleLineId: String,
    val itemNameSnapshot: String,
    val itemType: SaleItemType,
    val remainingQuantity: Int,
    val remainingDiscountSnapshot: Long,
    val remainingAmountSnapshot: Long,
    val isPhysicalReturnable: Boolean,
    val selected: Boolean,
    val refundQuantity: Int,
    val restockApproved: Boolean = false,
    val restockQuantity: Int = 0
) {
    val previewDiscountRefund: Long
        get() {
            if (!selected || refundQuantity <= 0 || remainingQuantity <= 0) return 0L
            return if (refundQuantity >= remainingQuantity) {
                remainingDiscountSnapshot
            } else {
                RefundCalculator.roundHalfUpDiv(
                    remainingDiscountSnapshot * refundQuantity.toLong(),
                    remainingQuantity
                ).coerceIn(0L, remainingDiscountSnapshot)
            }
        }

    val previewRefundAmount: Long
        get() {
            if (!selected || refundQuantity <= 0 || remainingQuantity <= 0) return 0L
            return if (refundQuantity >= remainingQuantity) {
                remainingAmountSnapshot
            } else {
                RefundCalculator.roundHalfUpDiv(
                    remainingAmountSnapshot * refundQuantity.toLong(),
                    remainingQuantity
                ).coerceIn(0L, remainingAmountSnapshot)
            }
        }
}

data class T11RefundPaymentDraft(
    val rowId: String,
    val method: PaymentMethod,
    val amountRaw: String,
    val referenceNote: String = ""
) {
    val parsedAmount: Long
        get() = amountRaw.trim().toLongOrNull() ?: 0L
}

data class T11RefundFormState(
    val transactionId: String,
    val transactionNumber: String,
    val remainingTransactionCap: Long,
    val mode: RefundMode = RefundMode.PARTIAL,
    val lines: List<T11RefundLineDraft> = emptyList(),
    val payments: List<T11RefundPaymentDraft> = emptyList(),
    val openCashSessions: List<OpenCashSessionOption> = emptyList(),
    val selectedCashSessionId: String? = null,
    val reason: String = "",
    val idempotencyKey: String = "",
    val showConfirmationStep: Boolean = false,
    val validationError: String? = null
) {
    val computedTotalRefund: Long
        get() = lines.filter { it.selected && it.refundQuantity > 0 }.sumOf { it.previewRefundAmount }

    val totalPaymentEntered: Long
        get() = payments.sumOf { it.parsedAmount.coerceAtLeast(0L) }

    val paymentDifference: Long
        get() = computedTotalRefund - totalPaymentEntered

    val hasCashPayment: Boolean
        get() = payments.any { it.method == PaymentMethod.CASH && it.parsedAmount > 0L }

    val selectedCashSession: OpenCashSessionOption?
        get() = selectedCashSessionId?.let { id -> openCashSessions.firstOrNull { it.sessionId == id } }
}

data class T11RefundUiState(
    val session: SessionContext,
    val isLoadingList: Boolean = false,
    val isLoadingDetail: Boolean = false,
    val isSubmitting: Boolean = false,
    val banner: T11Banner? = null,
    val transactions: List<SaleTransactionListItem> = emptyList(),
    val selectedDetail: RefundableTransactionDetail? = null,
    val refundForm: T11RefundFormState? = null,
    val lastCompletedRefund: RefundRecord? = null,
    val searchQuery: String = "",
    val selectedStatusFilter: SaleTransactionStatus? = null,
    val selectedPaymentFilter: PaymentMethod? = null,
    val selectedPeriodPreset: HistoryPeriodPreset = HistoryPeriodPreset.ALL,
    val customStartDateIso: String = "",
    val customEndDateIso: String = "",
    val appliedStartEpochMillis: Long? = null,
    val appliedEndEpochMillis: Long? = null,
    val totalMatchedCount: Int = 0
) {
    val isOwner: Boolean
        get() = session.role == UserRole.OWNER

    val canCreateRefund: Boolean
        get() = isOwner && session.hasPermission(RefundConstants.PERMISSION_CREATE_REFUND)

    val hasOpenDialog: Boolean
        get() = refundForm != null

    val hasActiveFilters: Boolean
        get() = searchQuery.isNotBlank() ||
            selectedStatusFilter != null ||
            selectedPaymentFilter != null ||
            selectedPeriodPreset != HistoryPeriodPreset.ALL
}
