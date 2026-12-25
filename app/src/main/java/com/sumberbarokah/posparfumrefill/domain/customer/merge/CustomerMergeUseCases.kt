package com.sumberbarokah.posparfumrefill.domain.customer.merge

import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

class PreviewCustomerMergeUseCase(
    private val repository: CustomerMergeRepository
) {
    suspend fun execute(
        session: SessionContext,
        targetCustomerId: String,
        sourceCustomerId: String
    ): DomainResult<CustomerMergePreview> {
        val perm = session.requirePermission(CustomerMergeConstants.PERMISSION_MERGE_CUSTOMERS)
        if (perm is DomainResult.Failure) return perm

        val target = targetCustomerId.trim()
        val source = sourceCustomerId.trim()
        if (target.isEmpty() || source.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Pilih profil utama dan profil sumber yang valid."
            )
        }
        if (target == source) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Profil utama dan profil sumber tidak boleh sama."
            )
        }
        return repository.previewMerge(session, target, source)
    }
}

class MergeCustomersUseCase(
    private val repository: CustomerMergeRepository
) {
    suspend fun execute(
        session: SessionContext,
        input: MergeCustomersInput
    ): DomainResult<MergeCustomersResult> {
        val perm = session.requirePermission(CustomerMergeConstants.PERMISSION_MERGE_CUSTOMERS)
        if (perm is DomainResult.Failure) return perm

        val target = input.targetCustomerId.trim()
        val source = input.sourceCustomerId.trim()
        val reason = input.reason.trim().take(CustomerMergeConstants.MAX_REASON_LENGTH)
        if (target.isEmpty() || source.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Pilih profil utama dan profil sumber yang valid."
            )
        }
        if (target == source) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Profil utama dan profil sumber tidak boleh sama."
            )
        }
        if (reason.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Alasan penggabungan profil wajib diisi.",
                fieldErrors = mapOf("reason" to FieldValidationCode.REQUIRED)
            )
        }
        return repository.mergeCustomers(
            session = session,
            input = input.copy(
                targetCustomerId = target,
                sourceCustomerId = source,
                reason = reason
            )
        )
    }
}

class GetCustomerMergedIntoUseCase(
    private val repository: CustomerMergeRepository
) {
    suspend fun execute(
        session: SessionContext,
        customerId: String
    ): DomainResult<Pair<String, String>?> {
        if (customerId.isBlank()) return DomainResult.Success(null)
        return repository.getMergedIntoInfo(session, customerId.trim())
    }
}
