package com.sumberbarokah.posparfumrefill.domain.inventory.nonsale

import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

class RequestNonSaleStockOutUseCase(
    private val repository: NonSaleStockOutRepository
) {
    suspend operator fun invoke(
        actorSession: SessionContext,
        input: RequestNonSaleStockOutInput
    ): DomainResult<NonSaleStockOutRecord> {
        val guard = checkNonSaleRequestSession(actorSession)
        if (guard is DomainResult.Failure) return guard

        val errors = mutableMapOf<String, FieldValidationCode>()
        if (input.idempotencyKey.trim().isEmpty()) errors["idempotency_key"] = FieldValidationCode.REQUIRED
        if (input.inventoryItemId.trim().isEmpty()) errors["inventory_item_id"] = FieldValidationCode.REQUIRED
        if (input.quantity <= 0) errors["quantity"] = FieldValidationCode.MUST_BE_POSITIVE
        if (input.reasonDetail.trim().isEmpty()) errors["reason_detail"] = FieldValidationCode.REQUIRED
        if (errors.isNotEmpty()) {
            val code = if (errors.values.all { it == FieldValidationCode.REQUIRED }) {
                ErrorCode.FIELD_REQUIRED
            } else {
                ErrorCode.VALIDATION_ERROR
            }
            return DomainResult.Failure(
                code = code,
                safeMessage = "Item, kuantitas positif, kategori, dan alasan rinci wajib diisi.",
                fieldErrors = errors,
                retryable = false
            )
        }
        return repository.requestNonSaleStockOut(actorSession, input)
    }
}

class ApproveNonSaleStockOutUseCase(
    private val repository: NonSaleStockOutRepository
) {
    suspend operator fun invoke(
        actorSession: SessionContext,
        input: ApproveNonSaleStockOutInput
    ): DomainResult<NonSaleStockOutPostResult> {
        val guard = checkNonSaleApproveSession(actorSession)
        if (guard is DomainResult.Failure) return guard

        val errors = mutableMapOf<String, FieldValidationCode>()
        if (input.idempotencyKey.trim().isEmpty()) errors["idempotency_key"] = FieldValidationCode.REQUIRED
        if (input.nonSaleStockOutId.trim().isEmpty()) errors["non_sale_stock_out_id"] = FieldValidationCode.REQUIRED
        if (input.ownerPin.isEmpty()) errors["owner_pin"] = FieldValidationCode.REQUIRED
        if (errors.isNotEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "ID pengajuan dan PIN pemilik wajib diisi untuk menyetujui pengeluaran non-sale.",
                fieldErrors = errors,
                retryable = false
            )
        }
        return repository.approveNonSaleStockOut(actorSession, input)
    }
}

class RecordNonSaleStockOutUseCase(
    private val repository: NonSaleStockOutRepository
) {
    suspend operator fun invoke(
        actorSession: SessionContext,
        input: RecordNonSaleStockOutInput
    ): DomainResult<NonSaleStockOutPostResult> {
        val guard = checkNonSaleApproveSession(actorSession)
        if (guard is DomainResult.Failure) return guard

        val errors = mutableMapOf<String, FieldValidationCode>()
        if (input.idempotencyKey.trim().isEmpty()) errors["idempotency_key"] = FieldValidationCode.REQUIRED
        if (input.inventoryItemId.trim().isEmpty()) errors["inventory_item_id"] = FieldValidationCode.REQUIRED
        if (input.quantity <= 0) errors["quantity"] = FieldValidationCode.MUST_BE_POSITIVE
        if (input.reasonDetail.trim().isEmpty()) errors["reason_detail"] = FieldValidationCode.REQUIRED
        if (input.ownerPin.isEmpty()) errors["owner_pin"] = FieldValidationCode.REQUIRED
        if (errors.isNotEmpty()) {
            val code = if (errors.values.all { it == FieldValidationCode.REQUIRED }) {
                ErrorCode.FIELD_REQUIRED
            } else {
                ErrorCode.VALIDATION_ERROR
            }
            return DomainResult.Failure(
                code = code,
                safeMessage = "Item, kuantitas positif, kategori, alasan rinci, dan PIN pemilik wajib diisi.",
                fieldErrors = errors,
                retryable = false
            )
        }
        return repository.recordAndApproveNonSaleStockOut(actorSession, input)
    }
}

class RejectNonSaleStockOutUseCase(
    private val repository: NonSaleStockOutRepository
) {
    suspend operator fun invoke(
        actorSession: SessionContext,
        input: RejectNonSaleStockOutInput
    ): DomainResult<NonSaleStockOutRecord> {
        val guard = checkNonSaleApproveSession(actorSession)
        if (guard is DomainResult.Failure) return guard

        val errors = mutableMapOf<String, FieldValidationCode>()
        if (input.nonSaleStockOutId.trim().isEmpty()) errors["non_sale_stock_out_id"] = FieldValidationCode.REQUIRED
        if (input.reason.trim().isEmpty()) errors["reason"] = FieldValidationCode.REQUIRED
        if (errors.isNotEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Alasan penolakan pengeluaran non-sale wajib diisi.",
                fieldErrors = errors,
                retryable = false
            )
        }
        return repository.rejectNonSaleStockOut(actorSession, input)
    }
}

class ListNonSaleStockOutsUseCase(
    private val repository: NonSaleStockOutRepository
) {
    suspend operator fun invoke(
        actorSession: SessionContext
    ): DomainResult<List<NonSaleStockOutRecord>> {
        val guard = checkNonSaleRequestSession(actorSession)
        if (guard is DomainResult.Failure) return guard
        return repository.listNonSaleStockOuts(actorSession)
    }
}
