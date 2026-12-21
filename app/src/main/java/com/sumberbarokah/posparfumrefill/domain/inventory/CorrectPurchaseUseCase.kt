package com.sumberbarokah.posparfumrefill.domain.inventory

import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

/**
 * Use case pengajuan koreksi nota pembelian append-only (hanya OWNER + PIN pemilik).
 */
class CorrectPurchaseUseCase(
    private val repository: PurchaseCorrectionRepository
) {
    suspend fun execute(
        actorSession: SessionContext,
        input: CorrectPurchaseInput
    ): DomainResult<CorrectPurchaseResult> {
        val guard = checkPurchaseOwnerSession(actorSession)
        if (guard is DomainResult.Failure) return guard

        val validation = validateAndNormalizePurchaseCorrectionInput(input)
        if (validation is DomainResult.Failure) return validation

        return repository.correctPurchase(actorSession, input)
    }
}

/**
 * Use case pembacaan histori koreksi nota pembelian lengkap untuk OWNER.
 */
class GetPurchaseCorrectionHistoryUseCase(
    private val repository: PurchaseCorrectionRepository
) {
    suspend fun execute(
        actorSession: SessionContext,
        purchaseId: String
    ): DomainResult<PurchaseCorrectionHistoryResult> {
        val guard = checkPurchaseOwnerSession(actorSession)
        if (guard is DomainResult.Failure) return guard

        val normalizedId = purchaseId.trim()
        if (normalizedId.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "ID nota pembelian wajib diisi.",
                fieldErrors = mapOf("purchase_id" to FieldValidationCode.REQUIRED),
                retryable = false
            )
        }

        return repository.getPurchaseCorrectionHistory(actorSession, normalizedId)
    }
}
