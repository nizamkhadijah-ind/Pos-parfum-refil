package com.sumberbarokah.posparfumrefill.domain.cash

import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

class OpenCashSessionUseCase(
    private val repository: CashSessionRepository
) {
    suspend fun execute(
        session: SessionContext,
        input: OpenCashSessionInput
    ): DomainResult<CashSessionRecord> {
        val guard = requireManageOwnCashSession(session)
        if (guard is DomainResult.Failure) return guard

        if (input.openingCash.amount < 0L) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Kas awal tidak boleh bernilai negatif.",
                fieldErrors = mapOf("openingCash" to FieldValidationCode.NEGATIVE_NOT_ALLOWED)
            )
        }
        return repository.openCashSession(session, input)
    }
}

class GetActiveCashSessionUseCase(
    private val repository: CashSessionRepository
) {
    suspend fun execute(session: SessionContext): DomainResult<ActiveCashSessionState> {
        val auth = session.requireAuthenticated()
        if (auth is DomainResult.Failure) return auth
        return repository.getActiveCashSession(session)
    }
}

class RecordCashMovementUseCase(
    private val repository: CashSessionRepository
) {
    suspend fun execute(
        session: SessionContext,
        input: RecordCashMovementInput
    ): DomainResult<CashMovementRecord> {
        val auth = session.requireAuthenticated()
        if (auth is DomainResult.Failure) return auth
        val perm = session.requirePermission(CashSessionConstants.PERMISSION_RECORD_CASH_MOVEMENT)
        if (perm is DomainResult.Failure) return perm

        if (input.cashSessionId.isBlank()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Sesi kas wajib dipilih.",
                fieldErrors = mapOf("cashSessionId" to FieldValidationCode.REQUIRED)
            )
        }
        if (input.amount.amount <= 0L) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Nominal pergerakan kas harus lebih besar dari nol.",
                fieldErrors = mapOf("amount" to FieldValidationCode.MUST_BE_POSITIVE)
            )
        }
        if (input.reason.trim().isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Alasan pergerakan kas wajib diisi.",
                fieldErrors = mapOf("reason" to FieldValidationCode.REQUIRED)
            )
        }
        if (input.category == CashMovementCategory.SALE_CASH ||
            input.category == CashMovementCategory.REFUND_CASH
        ) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Kategori penjualan dan refund hanya dicatat otomatis oleh sistem transaksi.",
                fieldErrors = mapOf("category" to FieldValidationCode.OUT_OF_RANGE)
            )
        }
        val expectedDir = input.category.defaultDirection
        if (expectedDir != null && expectedDir != input.direction) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Kategori ${input.category.labelId} tidak sesuai dengan arah kas ${input.direction.name}.",
                fieldErrors = mapOf("category" to FieldValidationCode.OUT_OF_RANGE)
            )
        }
        return repository.recordCashMovement(session, input)
    }
}

class CloseCashSessionUseCase(
    private val repository: CashSessionRepository
) {
    suspend fun execute(
        session: SessionContext,
        input: CloseCashSessionInput
    ): DomainResult<CashSessionSummary> {
        val guard = requireManageOwnCashSession(session)
        if (guard is DomainResult.Failure) return guard

        if (input.cashSessionId.isBlank()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Sesi kas wajib dipilih.",
                fieldErrors = mapOf("cashSessionId" to FieldValidationCode.REQUIRED)
            )
        }
        if (input.physicalCash.amount < 0L) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Kas fisik tidak boleh bernilai negatif.",
                fieldErrors = mapOf("physicalCash" to FieldValidationCode.NEGATIVE_NOT_ALLOWED)
            )
        }
        return repository.closeCashSession(session, input)
    }
}

class GetCashSessionSummaryUseCase(
    private val repository: CashSessionRepository
) {
    suspend fun execute(
        session: SessionContext,
        cashSessionId: String
    ): DomainResult<CashSessionSummary> {
        val auth = session.requireAuthenticated()
        if (auth is DomainResult.Failure) return auth
        if (cashSessionId.isBlank()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "ID sesi kas wajib diisi.",
                fieldErrors = mapOf("cashSessionId" to FieldValidationCode.REQUIRED)
            )
        }
        return repository.getCashSessionSummary(session, cashSessionId.trim())
    }
}

class ListCashSessionsUseCase(
    private val repository: CashSessionRepository
) {
    suspend fun execute(
        session: SessionContext,
        limit: Int = 50
    ): DomainResult<List<CashSessionSummary>> {
        val auth = session.requireAuthenticated()
        if (auth is DomainResult.Failure) return auth
        return repository.listCashSessions(session, limit.coerceIn(1, 200))
    }
}

class RecordOwnerCashCorrectionUseCase(
    private val repository: CashSessionRepository
) {
    suspend fun execute(
        session: SessionContext,
        input: RecordOwnerCashCorrectionInput
    ): DomainResult<OwnerCashCorrectionRecord> {
        val auth = session.requireAuthenticated()
        if (auth is DomainResult.Failure) return auth
        val roleCheck = session.requireRole(UserRole.OWNER)
        if (roleCheck is DomainResult.Failure) return roleCheck
        val perm = session.requirePermission(CashSessionConstants.PERMISSION_ADJUST_CASH_SESSION)
        if (perm is DomainResult.Failure) return perm

        if (input.cashSessionId.isBlank()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Sesi kas yang akan dikoreksi wajib dipilih.",
                fieldErrors = mapOf("cashSessionId" to FieldValidationCode.REQUIRED)
            )
        }
        if (input.correctedPhysicalCash.amount < 0L) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Nominal kas fisik koreksi tidak boleh bernilai negatif.",
                fieldErrors = mapOf("correctedPhysicalCash" to FieldValidationCode.NEGATIVE_NOT_ALLOWED)
            )
        }
        if (input.reason.trim().isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Alasan koreksi pemilik wajib diisi.",
                fieldErrors = mapOf("reason" to FieldValidationCode.REQUIRED)
            )
        }
        return repository.recordOwnerCashCorrection(session, input)
    }
}

private fun requireManageOwnCashSession(session: SessionContext): DomainResult<Unit> {
    val auth = session.requireAuthenticated()
    if (auth is DomainResult.Failure) return auth
    return session.requirePermission(CashSessionConstants.PERMISSION_MANAGE_OWN_CASH_SESSION)
}
