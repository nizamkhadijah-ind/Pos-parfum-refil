package com.sumberbarokah.posparfumrefill.presentation.t14

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.report.BasicFinancialReport
import com.sumberbarokah.posparfumrefill.domain.report.advanced.AdvancedReconciliationSummary
import com.sumberbarokah.posparfumrefill.domain.report.advanced.AdvancedReportSummary
import com.sumberbarokah.posparfumrefill.domain.report.advanced.ExpiryReportSummary
import com.sumberbarokah.posparfumrefill.domain.report.advanced.RepeatPurchaseSummary
import com.sumberbarokah.posparfumrefill.domain.report.advanced.SalesPerformanceSummary
import com.sumberbarokah.posparfumrefill.domain.report.advanced.StockReportSummary
import com.sumberbarokah.posparfumrefill.domain.report.advanced.TrappedCapitalBucket
import com.sumberbarokah.posparfumrefill.domain.report.advanced.TrappedCapitalSummary
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.theme.PosParfumTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class T23AdvancedReportUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun session(role: UserRole) = SessionContext(
        tenantId = TenantId("t-ui"),
        userId = UserId("u-ui"),
        role = role,
        deviceId = DeviceId("d-ui"),
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("EXPORT_REPORT", "POS_TRANSACTION"),
            verifiedAtEpochMillis = 1_000L
        ),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(role),
        isAuthenticated = true
    )

    private fun sampleSummary(): AdvancedReportSummary {
        val fin = BasicFinancialReport(
            grossSales = Rupiah(100_000L),
            discountTotal = Rupiah(5_000L),
            refundTotal = Rupiah(0L),
            netSalesIdr = 95_000L,
            fifoCogsBase = Rupiah(30_000L),
            refundRestockCogsOffset = Rupiah(0L),
            consumedCogsDeltaAdjustmentIdr = 0L,
            totalHpp = Rupiah(30_000L),
            grossProfitIdr = 65_000L,
            operationalExpenseCash = Rupiah(10_000L),
            otherOperationalOut = Rupiah(0L),
            operationalExpenses = Rupiah(10_000L),
            operatingProfitIdr = 55_000L,
            ownerWithdrawals = Rupiah(0L),
            inventoryValue = Rupiah(50_000L),
            appliedRemainingInventoryValueDeltaInPeriodIdr = 0L,
            appliedPurchaseCorrectionCount = 0,
            stockAdjustmentOutCostInPeriod = Rupiah(2_000L),
            settledTransactionCount = 2,
            refundCount = 0,
            activeInventoryItemCount = 2,
            isEmptyPeriod = false,
            zoneId = "Asia/Jakarta",
            startEpochMillis = 0L,
            endEpochMillis = 86_400_000L,
            generatedAtEpochMillis = 86_400_000L,
            inventoryValuationNote = "FIFO"
        )
        val trapped = TrappedCapitalSummary(
            totalInventoryValue = Rupiah(50_000L),
            expiredCapital = Rupiah(5_000L),
            expiringSoonCapital = Rupiah(10_000L),
            slowMovingNoSaleCapital = Rupiah(15_000L),
            totalTrappedCapital = Rupiah(30_000L),
            healthyActiveCapital = Rupiah(20_000L),
            trappedShareBasisPoints = 6000,
            buckets = listOf(
                TrappedCapitalBucket("EXPIRED", "Stok Kedaluwarsa", 1, Rupiah(5_000L), 1000),
                TrappedCapitalBucket("EXPIRING_SOON", "Mendekati Kedaluwarsa", 1, Rupiah(10_000L), 2000),
                TrappedCapitalBucket("SLOW_MOVING", "Tanpa Penjualan di Periode", 1, Rupiah(15_000L), 3000),
                TrappedCapitalBucket("HEALTHY_ACTIVE", "Stok Aktif Sehat", 1, Rupiah(20_000L), 4000)
            ),
            partitionReconciled = true
        )
        val recon = AdvancedReconciliationSummary(
            grossSales = fin.grossSales,
            discountTotal = fin.discountTotal,
            refundTotal = fin.refundTotal,
            netSalesIdr = fin.netSalesIdr,
            fifoCogsBase = fin.fifoCogsBase,
            refundRestockCogsOffset = fin.refundRestockCogsOffset,
            consumedCogsDeltaAdjustmentIdr = 0L,
            totalHpp = fin.totalHpp,
            grossProfitIdr = fin.grossProfitIdr,
            operationalExpenseCash = fin.operationalExpenseCash,
            otherOperationalOut = fin.otherOperationalOut,
            operationalExpenses = fin.operationalExpenses,
            operatingProfitIdr = fin.operatingProfitIdr,
            ownerWithdrawalsInformational = Rupiah(0L),
            refundCashOutInformational = Rupiah(0L),
            stockAdjustmentOutCost = Rupiah(500L),
            nonSaleStockOutCost = Rupiah(1_500L),
            totalNonSaleLossCost = Rupiah(2_000L),
            stockAdjustmentInCostInformational = Rupiah(0L),
            appliedRemainingInventoryValueDeltaIdr = 0L,
            appliedPurchaseCorrectionCount = 0,
            currentInventoryValue = fin.inventoryValue,
            trappedCapitalTotal = trapped.totalTrappedCapital,
            healthyActiveCapitalTotal = trapped.healthyActiveCapital,
            inventoryPartitionReconciled = true,
            financialFormulaReconciled = true,
            netProfitMarginBasisPoints = 5789,
            grossMarginBasisPoints = 6842
        )
        return AdvancedReportSummary(
            financial = fin,
            reconciliation = recon,
            stockReport = StockReportSummary(
                activeItemCount = 0,
                outOfStockItemCount = 0,
                activeBatchCount = 0,
                totalInventoryValue = Rupiah(0L),
                categories = emptyList(),
                topValueItems = emptyList(),
                nonSaleMovementsInPeriod = emptyList(),
                adjustmentOutCostInPeriod = Rupiah(0L),
                nonSaleOutCostInPeriod = Rupiah(0L),
                adjustmentInCountInPeriod = 0,
                adjustmentOutCountInPeriod = 0,
                nonSaleOutCountInPeriod = 0
            ),
            salesPerformance = SalesPerformanceSummary(
                cancelledTransactionCountInPeriod = 0,
                voidedRefundCountInPeriod = 0,
                bestSellingAromas = emptyList(),
                slowMovingAromas = emptyList(),
                bestSellingProducts = emptyList(),
                deadStockItems = emptyList(),
                deadStockCount = 0,
                deadStockValueTotal = Rupiah(0L),
                totalNetAromaVolumeMl = 0L,
                totalNetProductUnits = 0L
            ),
            expiryReport = ExpiryReportSummary(0, Rupiah(0L), 0, Rupiah(0L), 0, Rupiah(0L), 0, Rupiah(0L), emptyList(), emptyList()),
            repeatPurchase = RepeatPurchaseSummary(7, 2, 1, 1, 1, 1, 0, 0, 0L, 95_000L, emptyList(), emptyList(), 0, 0),
            trappedCapital = trapped,
            isEmptyDatabase = false,
            expiryWarningDays = 30,
            reorderCoverDays = 14,
            reorderTargetDays = 30,
            asOfEpochMillis = 86_400_000L
        )
    }

    @Test
    fun cashierCannotSeeAnyFinancialOrAdvancedReportTabs() {
        val state = T14ReportUiState(
            session = session(UserRole.CASHIER),
            report = null,
            advancedReport = null
        )
        composeRule.setContent {
            PosParfumTheme {
                T14BasicReportScreen(
                    state = state,
                    isWide = false,
                    onSelectPreset = {},
                    onUpdateCustomDates = { _, _ -> },
                    onApplyCustomRange = {},
                    onRefresh = {},
                    onDismissBanner = {}
                )
            }
        }
        composeRule.onNodeWithTag("t14_report_locked_card").assertIsDisplayed()
        composeRule.onNodeWithTag("t23_tab_trapped_capital").assertDoesNotExist()
        composeRule.onNodeWithTag("t23_card_reconciliation").assertDoesNotExist()
    }

    @Test
    fun ownerSeesReconciliationAndCanSwitchTabs() {
        val summary = sampleSummary()
        var lastTab: ReportTab? = null
        val state = T14ReportUiState(
            session = session(UserRole.OWNER),
            selectedTab = ReportTab.TRAPPED_CAPITAL,
            appliedStartEpochMillis = 0L,
            appliedEndEpochMillis = 86_400_000L,
            zoneId = "Asia/Jakarta",
            report = summary.financial,
            advancedReport = summary
        )
        composeRule.setContent {
            PosParfumTheme {
                T14BasicReportScreen(
                    state = state,
                    isWide = false,
                    onSelectPreset = {},
                    onUpdateCustomDates = { _, _ -> },
                    onApplyCustomRange = {},
                    onRefresh = {},
                    onDismissBanner = {},
                    onSelectTab = { lastTab = it }
                )
            }
        }
        composeRule.onNodeWithTag("t23_card_trapped_capital").assertIsDisplayed()
        composeRule.onNodeWithTag("t23_trapped_bar_chart").assertIsDisplayed()
        composeRule.onNodeWithTag("t23_tab_overview").performClick()
        assertEquals(ReportTab.OVERVIEW, lastTab)
    }
}
