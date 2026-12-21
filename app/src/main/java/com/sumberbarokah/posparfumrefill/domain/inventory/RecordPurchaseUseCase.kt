package com.sumberbarokah.posparfumrefill.domain.inventory

import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

/**
 * Validasi sesi otorisasi OWNER untuk seluruh mutasi pembelian.
 * Role, tenant, dan permission hanya berasal dari SessionContext terautentikasi.
 */
internal fun checkPurchaseOwnerSession(session: SessionContext): DomainResult<Unit> {
    val authCheck = session.requireAuthenticated()
    if (authCheck is DomainResult.Failure) return authCheck
    val roleCheck = session.requireRole(UserRole.OWNER)
    if (roleCheck is DomainResult.Failure) return roleCheck
    val permCheck = session.requirePermission(InventoryCostConstants.PERMISSION_MANAGE_PURCHASES)
    if (permCheck is DomainResult.Failure) return permCheck
    if (session.licenseState.subscriptionStatus == SubscriptionStatus.RECOVERY_MODE) {
        return DomainResult.Failure(
            code = ErrorCode.LICENSE_EXPIRED,
            safeMessage = "Pencatatan pembelian tidak tersedia saat Recovery Mode.",
            retryable = false
        )
    }
    return DomainResult.Success(Unit)
}

/**
 * Use case pencatatan pembelian dan penerimaan stok OWNER (T06 tahap 1).
 */
class RecordPurchaseUseCase(
    private val repository: PurchaseReceivingRepository
) {
    suspend fun execute(
        actorSession: SessionContext,
        input: RecordPurchaseInput
    ): DomainResult<RecordPurchaseResult> {
        val guard = checkPurchaseOwnerSession(actorSession)
        if (guard is DomainResult.Failure) return guard

        val validation = validateAndNormalizePurchaseInput(input)
        if (validation is DomainResult.Failure) return validation

        return repository.recordPurchase(actorSession, input)
    }
}
