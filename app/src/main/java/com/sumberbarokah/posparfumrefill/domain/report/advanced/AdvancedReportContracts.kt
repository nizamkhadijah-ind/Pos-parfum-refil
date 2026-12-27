package com.sumberbarokah.posparfumrefill.domain.report.advanced

import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

interface AdvancedReportRepository {
    suspend fun getAdvancedReport(
        session: SessionContext,
        query: AdvancedReportQuery
    ): DomainResult<AdvancedReportSummary>
}
