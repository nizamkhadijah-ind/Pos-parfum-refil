package com.sumberbarokah.posparfumrefill.domain.report

import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

interface BasicReportRepository {
    suspend fun getBasicFinancialReport(
        session: SessionContext,
        query: BasicReportQuery
    ): DomainResult<BasicFinancialReport>
}
