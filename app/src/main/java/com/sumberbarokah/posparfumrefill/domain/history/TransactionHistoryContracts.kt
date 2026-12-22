package com.sumberbarokah.posparfumrefill.domain.history

import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

interface TransactionHistoryRepository {
    suspend fun searchTransactionHistory(
        session: SessionContext,
        filter: TransactionHistoryFilter
    ): DomainResult<TransactionHistoryResult>
}
