package com.sumberbarokah.posparfumrefill.presentation.t14

import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.report.BasicFinancialReport
import com.sumberbarokah.posparfumrefill.domain.report.GetBasicFinancialReportUseCase
import com.sumberbarokah.posparfumrefill.domain.report.ReportConstants
import com.sumberbarokah.posparfumrefill.domain.report.ReportPeriodPreset
import com.sumberbarokah.posparfumrefill.domain.report.advanced.AdvancedReportConstants
import com.sumberbarokah.posparfumrefill.domain.report.advanced.AdvancedReportSummary
import com.sumberbarokah.posparfumrefill.domain.report.advanced.GetAdvancedReportUseCase
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import java.time.ZoneId

enum class ReportTab(val label: String, val testTag: String) {
    OVERVIEW("Ringkasan", "t23_tab_overview"),
    STOCK("Stok", "t23_tab_stock"),
    PERFORMANCE("Terlaris & Lambat", "t23_tab_performance"),
    EXPIRY("Kedaluwarsa", "t23_tab_expiry"),
    REPEAT("Pembelian Ulang", "t23_tab_repeat"),
    TRAPPED_CAPITAL("Modal Tertahan", "t23_tab_trapped_capital")
}

data class T14Dependencies(
    val getBasicFinancialReportUseCase: GetBasicFinancialReportUseCase,
    val clockProvider: ClockProvider,
    val getAdvancedReportUseCase: GetAdvancedReportUseCase? = null
)

data class T14ReportBanner(
    val message: String,
    val severity: MessageSeverity
)

data class T14ReportUiState(
    val session: SessionContext,
    val selectedPreset: ReportPeriodPreset = ReportPeriodPreset.THIS_MONTH,
    val selectedTab: ReportTab = ReportTab.OVERVIEW,
    val customStartDateIso: String = "",
    val customEndDateIso: String = "",
    val appliedStartEpochMillis: Long = 0L,
    val appliedEndEpochMillis: Long = 0L,
    val expiryWarningDays: Int = AdvancedReportConstants.DEFAULT_EXPIRY_WARNING_DAYS,
    val reorderCoverDays: Int = AdvancedReportConstants.DEFAULT_REORDER_COVER_DAYS,
    val zoneId: String = ZoneId.systemDefault().id,
    val isLoading: Boolean = false,
    val report: BasicFinancialReport? = null,
    val advancedReport: AdvancedReportSummary? = null,
    val banner: T14ReportBanner? = null
) {
    val isOwner: Boolean
        get() = session.role == UserRole.OWNER

    val canViewReport: Boolean
        get() = isOwner &&
            session.hasPermission(ReportConstants.PERMISSION_VIEW_FINANCIAL_REPORTS) &&
            session.hasPermission(ReportConstants.PERMISSION_VIEW_COST_PRICE)
}
