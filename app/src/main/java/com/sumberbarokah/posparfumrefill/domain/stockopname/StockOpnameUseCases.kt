package com.sumberbarokah.posparfumrefill.domain.stockopname

import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

class CreateStockOpnameUseCase(
    private val repository: StockOpnameRepository
) {
    suspend operator fun invoke(
        actorSession: SessionContext,
        input: CreateStockOpnameInput
    ): DomainResult<StockOpnameDetail> {
        val guard = checkStockOpnamePerformSession(actorSession)
        if (guard is DomainResult.Failure) return guard

        val errors = mutableMapOf<String, FieldValidationCode>()
        if (input.idempotencyKey.trim().isEmpty()) errors["idempotency_key"] = FieldValidationCode.REQUIRED
        if (input.reason.trim().isEmpty()) errors["reason"] = FieldValidationCode.REQUIRED
        if (errors.isNotEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Alasan stock opname wajib diisi.",
                fieldErrors = errors,
                retryable = false
            )
        }
        return repository.createStockOpname(actorSession, input)
    }
}

class SaveStockOpnameCountsUseCase(
    private val repository: StockOpnameRepository
) {
    suspend operator fun invoke(
        actorSession: SessionContext,
        input: SaveStockOpnameCountsInput
    ): DomainResult<StockOpnameDetail> {
        val guard = checkStockOpnamePerformSession(actorSession)
        if (guard is DomainResult.Failure) return guard

        if (input.stockOpnameId.trim().isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "ID stock opname wajib diisi.",
                fieldErrors = mapOf("stock_opname_id" to FieldValidationCode.REQUIRED),
                retryable = false
            )
        }
        if (input.counts.any { it.physicalQuantity < 0 }) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Jumlah fisik tidak boleh bernilai negatif.",
                fieldErrors = mapOf("physical_quantity" to FieldValidationCode.NEGATIVE_NOT_ALLOWED),
                retryable = false
            )
        }
        return repository.saveCounts(actorSession, input)
    }
}

class CompleteStockOpnameUseCase(
    private val repository: StockOpnameRepository
) {
    suspend operator fun invoke(
        actorSession: SessionContext,
        input: CompleteStockOpnameInput
    ): DomainResult<StockOpnameDetail> {
        val guard = checkStockOpnamePerformSession(actorSession)
        if (guard is DomainResult.Failure) return guard

        if (input.stockOpnameId.trim().isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "ID stock opname wajib diisi.",
                fieldErrors = mapOf("stock_opname_id" to FieldValidationCode.REQUIRED),
                retryable = false
            )
        }
        if (input.counts.any { it.physicalQuantity < 0 }) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Jumlah fisik tidak boleh bernilai negatif.",
                fieldErrors = mapOf("physical_quantity" to FieldValidationCode.NEGATIVE_NOT_ALLOWED),
                retryable = false
            )
        }
        return repository.completeStockOpname(actorSession, input)
    }
}

class ApproveStockOpnameUseCase(
    private val repository: StockOpnameRepository
) {
    suspend operator fun invoke(
        actorSession: SessionContext,
        input: ApproveStockOpnameInput
    ): DomainResult<ApproveStockOpnameResult> {
        val guard = checkStockOpnameApproveSession(actorSession)
        if (guard is DomainResult.Failure) return guard

        val errors = mutableMapOf<String, FieldValidationCode>()
        if (input.idempotencyKey.trim().isEmpty()) errors["idempotency_key"] = FieldValidationCode.REQUIRED
        if (input.stockOpnameId.trim().isEmpty()) errors["stock_opname_id"] = FieldValidationCode.REQUIRED
        if (input.ownerPin.isEmpty()) errors["owner_pin"] = FieldValidationCode.REQUIRED
        if (errors.isNotEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Data persetujuan stock opname dan PIN pemilik wajib diisi.",
                fieldErrors = errors,
                retryable = false
            )
        }
        if (input.positiveVarianceCostsIdr.values.any { it <= 0L }) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Total nilai modal Rupiah untuk selisih positif wajib lebih besar dari 0.",
                fieldErrors = mapOf("acquisition_cost_total" to FieldValidationCode.MUST_BE_POSITIVE),
                retryable = false
            )
        }
        return repository.approveStockOpname(actorSession, input)
    }
}

class RejectStockOpnameUseCase(
    private val repository: StockOpnameRepository
) {
    suspend operator fun invoke(
        actorSession: SessionContext,
        input: RejectStockOpnameInput
    ): DomainResult<StockOpnameDetail> {
        val guard = checkStockOpnameApproveSession(actorSession)
        if (guard is DomainResult.Failure) return guard

        val errors = mutableMapOf<String, FieldValidationCode>()
        if (input.stockOpnameId.trim().isEmpty()) errors["stock_opname_id"] = FieldValidationCode.REQUIRED
        if (input.reason.trim().isEmpty()) errors["reason"] = FieldValidationCode.REQUIRED
        if (errors.isNotEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Alasan penolakan stock opname wajib diisi.",
                fieldErrors = errors,
                retryable = false
            )
        }
        return repository.rejectStockOpname(actorSession, input)
    }
}

class CancelStockOpnameUseCase(
    private val repository: StockOpnameRepository
) {
    suspend operator fun invoke(
        actorSession: SessionContext,
        input: CancelStockOpnameInput
    ): DomainResult<StockOpnameDetail> {
        val guard = checkStockOpnamePerformSession(actorSession)
        if (guard is DomainResult.Failure) return guard

        val errors = mutableMapOf<String, FieldValidationCode>()
        if (input.stockOpnameId.trim().isEmpty()) errors["stock_opname_id"] = FieldValidationCode.REQUIRED
        if (input.reason.trim().isEmpty()) errors["reason"] = FieldValidationCode.REQUIRED
        if (errors.isNotEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Alasan pembatalan stock opname wajib diisi.",
                fieldErrors = errors,
                retryable = false
            )
        }
        return repository.cancelStockOpname(actorSession, input)
    }
}

class GetStockOpnameDetailUseCase(
    private val repository: StockOpnameRepository
) {
    suspend operator fun invoke(
        actorSession: SessionContext,
        stockOpnameId: String
    ): DomainResult<StockOpnameDetail> {
        val guard = checkStockOpnamePerformSession(actorSession)
        if (guard is DomainResult.Failure) return guard

        if (stockOpnameId.trim().isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "ID stock opname wajib diisi.",
                fieldErrors = mapOf("stock_opname_id" to FieldValidationCode.REQUIRED),
                retryable = false
            )
        }
        return repository.getStockOpnameDetail(actorSession, stockOpnameId)
    }
}

class ListStockOpnamesUseCase(
    private val repository: StockOpnameRepository
) {
    suspend operator fun invoke(
        actorSession: SessionContext
    ): DomainResult<List<StockOpnameSummary>> {
        val guard = checkStockOpnamePerformSession(actorSession)
        if (guard is DomainResult.Failure) return guard
        return repository.listStockOpnames(actorSession)
    }
}
