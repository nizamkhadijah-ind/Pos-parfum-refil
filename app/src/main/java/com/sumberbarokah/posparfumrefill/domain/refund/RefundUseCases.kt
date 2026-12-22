package com.sumberbarokah.posparfumrefill.domain.refund

import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

private fun requireOwnerRefundPermission(session: SessionContext): DomainResult<Unit> {
    val auth = session.requireAuthenticated()
    if (auth is DomainResult.Failure) return auth
    val roleCheck = session.requireRole(UserRole.OWNER)
    if (roleCheck is DomainResult.Failure) {
        return DomainResult.Failure(
            code = ErrorCode.PERMISSION_DENIED,
            safeMessage = "Hanya Pemilik Toko (OWNER) yang dapat memproses refund.",
            retryable = false
        )
    }
    return session.requirePermission(RefundConstants.PERMISSION_CREATE_REFUND)
}

class ListSaleTransactionsUseCase(
    private val repository: RefundRepository
) {
    suspend fun execute(
        session: SessionContext,
        limit: Int = 100
    ): DomainResult<List<SaleTransactionListItem>> {
        val auth = session.requireAuthenticated()
        if (auth is DomainResult.Failure) return auth
        return repository.listSaleTransactions(session, limit.coerceIn(1, 500))
    }
}

class GetRefundableTransactionDetailUseCase(
    private val repository: RefundRepository
) {
    suspend fun execute(
        session: SessionContext,
        transactionId: String
    ): DomainResult<RefundableTransactionDetail> {
        val auth = session.requireAuthenticated()
        if (auth is DomainResult.Failure) return auth
        val cleanId = transactionId.trim()
        if (cleanId.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "ID transaksi wajib diisi.",
                fieldErrors = mapOf("transactionId" to FieldValidationCode.REQUIRED)
            )
        }
        return repository.getRefundableTransactionDetail(session, cleanId)
    }
}

class ListOpenCashSessionsForRefundUseCase(
    private val repository: RefundRepository
) {
    suspend fun execute(session: SessionContext): DomainResult<List<OpenCashSessionOption>> {
        val guard = requireOwnerRefundPermission(session)
        if (guard is DomainResult.Failure) return guard
        return repository.listOpenCashSessionsForRefund(session)
    }
}

/**
 * Use case pembuatan refund (OWNER-only).
 * Validasi hak akses dilakukan di lapisan domain, tidak hanya di UI.
 */
class CreateRefundUseCase(
    private val repository: RefundRepository
) {
    suspend fun execute(
        session: SessionContext,
        input: CreateRefundInput
    ): DomainResult<RefundRecord> {
        val guard = requireOwnerRefundPermission(session)
        if (guard is DomainResult.Failure) return guard

        if (input.transactionId.trim().isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "ID transaksi asal wajib diisi.",
                fieldErrors = mapOf("transactionId" to FieldValidationCode.REQUIRED)
            )
        }
        if (input.reason.trim().isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Alasan refund wajib diisi.",
                fieldErrors = mapOf("reason" to FieldValidationCode.REQUIRED)
            )
        }
        if (input.idempotencyKey.trim().isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Idempotency key refund wajib tersedia.",
                fieldErrors = mapOf("idempotencyKey" to FieldValidationCode.REQUIRED)
            )
        }
        return repository.createRefund(
            session = session,
            input = input.copy(
                transactionId = input.transactionId.trim(),
                reason = input.reason.trim(),
                idempotencyKey = input.idempotencyKey.trim(),
                cashSessionId = input.cashSessionId?.trim()?.ifEmpty { null }
            )
        )
    }
}
