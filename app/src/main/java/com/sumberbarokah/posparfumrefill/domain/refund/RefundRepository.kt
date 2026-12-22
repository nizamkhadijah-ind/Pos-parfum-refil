package com.sumberbarokah.posparfumrefill.domain.refund

import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

interface RefundRepository {
    suspend fun listSaleTransactions(
        session: SessionContext,
        limit: Int = 100
    ): DomainResult<List<SaleTransactionListItem>>

    suspend fun getRefundableTransactionDetail(
        session: SessionContext,
        transactionId: String
    ): DomainResult<RefundableTransactionDetail>

    suspend fun listOpenCashSessionsForRefund(
        session: SessionContext
    ): DomainResult<List<OpenCashSessionOption>>

    suspend fun createRefund(
        session: SessionContext,
        input: CreateRefundInput
    ): DomainResult<RefundRecord>
}
