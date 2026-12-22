package com.sumberbarokah.posparfumrefill.domain.cash

import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

interface CashSessionRepository {
    suspend fun openCashSession(
        session: SessionContext,
        input: OpenCashSessionInput
    ): DomainResult<CashSessionRecord>

    suspend fun getActiveCashSession(
        session: SessionContext
    ): DomainResult<ActiveCashSessionState>

    suspend fun recordCashMovement(
        session: SessionContext,
        input: RecordCashMovementInput
    ): DomainResult<CashMovementRecord>

    suspend fun closeCashSession(
        session: SessionContext,
        input: CloseCashSessionInput
    ): DomainResult<CashSessionSummary>

    suspend fun getCashSessionSummary(
        session: SessionContext,
        cashSessionId: String
    ): DomainResult<CashSessionSummary>

    suspend fun listCashSessions(
        session: SessionContext,
        limit: Int = 50
    ): DomainResult<List<CashSessionSummary>>

    suspend fun recordOwnerCashCorrection(
        session: SessionContext,
        input: RecordOwnerCashCorrectionInput
    ): DomainResult<OwnerCashCorrectionRecord>
}
