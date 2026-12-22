package com.sumberbarokah.posparfumrefill.domain.checkout

import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryCostConstants
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

private const val ENTITLEMENT_POS_TRANSACTION = "POS_TRANSACTION"
private const val PERMISSION_REQUEST_APPROVAL = "REQUEST_STOCK_USAGE_APPROVAL"
private const val PERMISSION_APPROVE_USAGE = "APPROVE_STOCK_USAGE"

internal fun checkCheckoutSessionAccess(session: SessionContext): DomainResult<Unit> {
    val authCheck = session.requireAuthenticated()
    if (authCheck is DomainResult.Failure) return authCheck

    val entitlementCheck = session.requireEntitlement(ENTITLEMENT_POS_TRANSACTION)
    if (entitlementCheck is DomainResult.Failure) return entitlementCheck

    return session.requirePermission(InventoryCostConstants.PERMISSION_CREATE_SALE)
}

class CheckoutCartUseCase(
    private val repository: CheckoutRepository
) {
    suspend fun execute(
        session: SessionContext,
        input: CheckoutCartInput
    ): DomainResult<SettledTransactionSummary> {
        val guard = checkCheckoutSessionAccess(session)
        if (guard is DomainResult.Failure) return guard

        val cleanCartId = input.cartId.trim()
        if (cleanCartId.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "ID keranjang wajib diisi sebelum checkout.",
                fieldErrors = mapOf("cart_id" to FieldValidationCode.REQUIRED)
            )
        }
        val cleanAttemptId = input.checkoutAttemptId.trim()
        if (cleanAttemptId.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Kunci attempt checkout wajib tersedia.",
                fieldErrors = mapOf("checkout_attempt_id" to FieldValidationCode.REQUIRED)
            )
        }

        return repository.checkoutCart(
            session = session,
            input = input.copy(
                cartId = cleanCartId,
                checkoutAttemptId = cleanAttemptId,
                selectedDiscountPolicyId = input.selectedDiscountPolicyId?.trim()?.ifEmpty { null },
                customerName = input.customerName?.trim()?.ifEmpty { null },
                customerContact = input.customerContact?.trim()?.ifEmpty { null }
            )
        )
    }
}

class GetOpenCheckoutAttemptUseCase(
    private val repository: CheckoutRepository
) {
    suspend fun execute(
        session: SessionContext,
        cartId: String
    ): DomainResult<CheckoutAttemptSummary?> {
        val authCheck = session.requireAuthenticated()
        if (authCheck is DomainResult.Failure) return authCheck

        val cleanCartId = cartId.trim()
        if (cleanCartId.isEmpty()) {
            return DomainResult.Success(null)
        }
        return repository.getOpenCheckoutAttemptForCart(session, cleanCartId)
    }
}

class ReconcileCheckoutAttemptUseCase(
    private val repository: CheckoutRepository
) {
    suspend fun execute(
        session: SessionContext,
        checkoutAttemptId: String
    ): DomainResult<CheckoutReconciliationOutcome> {
        val authCheck = session.requireAuthenticated()
        if (authCheck is DomainResult.Failure) return authCheck

        val permCheck = session.requirePermission(InventoryCostConstants.PERMISSION_CREATE_SALE)
        if (permCheck is DomainResult.Failure) return permCheck

        val cleanAttemptId = checkoutAttemptId.trim()
        if (cleanAttemptId.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "ID checkout attempt wajib diisi untuk rekonsiliasi.",
                fieldErrors = mapOf("checkout_attempt_id" to FieldValidationCode.REQUIRED)
            )
        }
        return repository.reconcileCheckoutAttempt(session, cleanAttemptId)
    }
}

class RequestStockUsageApprovalUseCase(
    private val repository: CheckoutRepository
) {
    suspend fun execute(
        session: SessionContext,
        input: RequestStockUsageApprovalInput
    ): DomainResult<StockUsageApprovalRecord> {
        val authCheck = session.requireAuthenticated()
        if (authCheck is DomainResult.Failure) return authCheck

        val txCheck = session.requireTransactionAllowed()
        if (txCheck is DomainResult.Failure) return txCheck

        val permCheck = session.requirePermission(PERMISSION_REQUEST_APPROVAL)
        if (permCheck is DomainResult.Failure) return permCheck

        if (input.cartId.trim().isEmpty() || input.cartLineId.trim().isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Referensi baris keranjang wajib diisi untuk permintaan approval."
            )
        }
        if (input.requestedMl <= 0) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Jumlah ml yang diajukan harus lebih besar dari 0.",
                fieldErrors = mapOf("requested_ml" to FieldValidationCode.MUST_BE_POSITIVE)
            )
        }

        return repository.requestStockUsageApproval(session, input)
    }
}

class DecideStockUsageApprovalUseCase(
    private val repository: CheckoutRepository
) {
    suspend fun execute(
        session: SessionContext,
        input: DecideStockUsageApprovalInput
    ): DomainResult<StockUsageApprovalRecord> {
        val authCheck = session.requireAuthenticated()
        if (authCheck is DomainResult.Failure) return authCheck

        val roleCheck = session.requireRole(UserRole.OWNER)
        if (roleCheck is DomainResult.Failure) return roleCheck

        val permCheck = session.requirePermission(PERMISSION_APPROVE_USAGE)
        if (permCheck is DomainResult.Failure) return permCheck

        if (input.approvalId.trim().isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "ID permintaan approval wajib diisi."
            )
        }

        return repository.decideStockUsageApproval(session, input)
    }
}

class ListPendingStockUsageApprovalsUseCase(
    private val repository: CheckoutRepository
) {
    suspend fun execute(session: SessionContext): DomainResult<List<StockUsageApprovalRecord>> {
        val authCheck = session.requireAuthenticated()
        if (authCheck is DomainResult.Failure) return authCheck

        val roleCheck = session.requireRole(UserRole.OWNER)
        if (roleCheck is DomainResult.Failure) return roleCheck

        val permCheck = session.requirePermission(PERMISSION_APPROVE_USAGE)
        if (permCheck is DomainResult.Failure) return permCheck

        return repository.listPendingStockUsageApprovals(session)
    }
}
