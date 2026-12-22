package com.sumberbarokah.posparfumrefill.domain.receipt

import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

interface ReceiptRepository {
    suspend fun getReceiptSnapshot(
        session: SessionContext,
        transactionId: String
    ): DomainResult<ReceiptSnapshot>

    suspend fun recordReceiptOutput(
        session: SessionContext,
        transactionId: String,
        channel: ReceiptOutputChannel,
        isCopy: Boolean,
        detail: String? = null
    ): DomainResult<Unit>
}
