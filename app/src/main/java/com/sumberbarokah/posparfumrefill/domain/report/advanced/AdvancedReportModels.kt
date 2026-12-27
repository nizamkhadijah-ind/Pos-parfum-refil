package com.sumberbarokah.posparfumrefill.domain.report.advanced

import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.report.BasicFinancialReport
import com.sumberbarokah.posparfumrefill.domain.report.ReportPeriodPreset
import java.time.ZoneId

object AdvancedReportConstants {
    const val DEFAULT_EXPIRY_WARNING_DAYS = 30
    const val DEFAULT_REORDER_COVER_DAYS = 14
    const val DEFAULT_REORDER_TARGET_DAYS = 30
    const val DEFAULT_TOP_LIMIT = 20
    const val DEFAULT_BATCH_LIMIT = 50
    const val DEFAULT_CUSTOMER_LIMIT = 20
    const val DEFAULT_NON_SALE_LIMIT = 30
    const val MILLIS_PER_DAY = 86_400_000L
    const val BASIS_POINTS_SCALE = 10_000L

    val EXPIRY_THRESHOLD_OPTIONS: List<Int> = listOf(7, 14, 30, 60, 90)
    val REORDER_COVER_OPTIONS: List<Int> = listOf(7, 14, 30)
}

enum class ExpiryStatusBucket {
    EXPIRED,
    EXPIRING_SOON,
    SAFE,
    NO_EXPIRY_SET
}

enum class ReorderUrgency {
    OUT_OF_STOCK,
    LOW_COVER
}

data class AdvancedReportQuery(
    val startEpochMillis: Long,
    val endEpochMillis: Long,
    val asOfEpochMillis: Long? = null,
    val zoneId: String = ZoneId.systemDefault().id,
    val preset: ReportPeriodPreset = ReportPeriodPreset.THIS_MONTH,
    val expiryWarningDays: Int = AdvancedReportConstants.DEFAULT_EXPIRY_WARNING_DAYS,
    val reorderCoverDays: Int = AdvancedReportConstants.DEFAULT_REORDER_COVER_DAYS,
    val reorderTargetDays: Int = AdvancedReportConstants.DEFAULT_REORDER_TARGET_DAYS,
    val topLimit: Int = AdvancedReportConstants.DEFAULT_TOP_LIMIT,
    val batchLimit: Int = AdvancedReportConstants.DEFAULT_BATCH_LIMIT
)

data class AdvancedReportSummary(
    val financial: BasicFinancialReport,
    val reconciliation: AdvancedReconciliationSummary,
    val stockReport: StockReportSummary,
    val salesPerformance: SalesPerformanceSummary,
    val expiryReport: ExpiryReportSummary,
    val repeatPurchase: RepeatPurchaseSummary,
    val trappedCapital: TrappedCapitalSummary,
    val isEmptyDatabase: Boolean,
    val expiryWarningDays: Int,
    val reorderCoverDays: Int,
    val reorderTargetDays: Int,
    val asOfEpochMillis: Long
)

data class AdvancedReconciliationSummary(
    val grossSales: Rupiah,
    val discountTotal: Rupiah,
    val refundTotal: Rupiah,
    val netSalesIdr: Long,
    val fifoCogsBase: Rupiah,
    val refundRestockCogsOffset: Rupiah,
    val consumedCogsDeltaAdjustmentIdr: Long,
    val totalHpp: Rupiah,
    val grossProfitIdr: Long,
    val operationalExpenseCash: Rupiah,
    val otherOperationalOut: Rupiah,
    val operationalExpenses: Rupiah,
    val operatingProfitIdr: Long,
    val ownerWithdrawalsInformational: Rupiah,
    val refundCashOutInformational: Rupiah,
    val stockAdjustmentOutCost: Rupiah,
    val nonSaleStockOutCost: Rupiah,
    val totalNonSaleLossCost: Rupiah,
    val stockAdjustmentInCostInformational: Rupiah,
    val appliedRemainingInventoryValueDeltaIdr: Long,
    val appliedPurchaseCorrectionCount: Int,
    val currentInventoryValue: Rupiah,
    val trappedCapitalTotal: Rupiah,
    val healthyActiveCapitalTotal: Rupiah,
    val inventoryPartitionReconciled: Boolean,
    val financialFormulaReconciled: Boolean,
    val netProfitMarginBasisPoints: Int?,
    val grossMarginBasisPoints: Int?
)

data class StockCategoryTotal(
    val inventoryCategory: String,
    val itemCount: Int,
    val outOfStockItemCount: Int,
    val totalRemainingQuantity: Long,
    val totalInventoryValue: Rupiah,
    val activeBatchCount: Int
)

data class StockItemSnapshot(
    val inventoryItemId: String,
    val itemName: String,
    val inventoryCategory: String,
    val unitType: String,
    val remainingQuantity: Long,
    val remainingValue: Rupiah,
    val activeBatchCount: Int,
    val expiredBatchCount: Int,
    val expiringSoonBatchCount: Int,
    val earliestExpiryEpochMillis: Long?
)

data class NonSaleMovementBreakdown(
    val movementType: String,
    val reasonCategory: String,
    val entryCount: Int,
    val totalQuantity: Long,
    val totalCost: Rupiah
)

data class StockReportSummary(
    val activeItemCount: Int,
    val outOfStockItemCount: Int,
    val activeBatchCount: Int,
    val totalInventoryValue: Rupiah,
    val categories: List<StockCategoryTotal>,
    val topValueItems: List<StockItemSnapshot>,
    val nonSaleMovementsInPeriod: List<NonSaleMovementBreakdown>,
    val adjustmentOutCostInPeriod: Rupiah,
    val nonSaleOutCostInPeriod: Rupiah,
    val adjustmentInCountInPeriod: Int,
    val adjustmentOutCountInPeriod: Int,
    val nonSaleOutCountInPeriod: Int
)

data class AromaPerformanceItem(
    val inventoryItemId: String,
    val itemName: String,
    val productId: String?,
    val grossQuantityMl: Long,
    val refundedQuantityMl: Long,
    val netQuantityMl: Long,
    val grossBilledAmount: Rupiah,
    val netBilledAmount: Rupiah,
    val transactionCount: Int,
    val remainingQuantityMl: Long,
    val remainingValue: Rupiah
)

data class ProductPerformanceItem(
    val productId: String?,
    val itemName: String,
    val itemType: String,
    val unitType: String,
    val grossQuantity: Long,
    val refundedQuantity: Long,
    val netQuantity: Long,
    val grossNetSales: Rupiah,
    val refundedAmount: Rupiah,
    val netRevenueIdr: Long,
    val transactionCount: Int
)

data class SlowMovingStockItem(
    val inventoryItemId: String,
    val itemName: String,
    val inventoryCategory: String,
    val unitType: String,
    val remainingQuantity: Long,
    val remainingValue: Rupiah,
    val netMovedInPeriod: Long,
    val lastSaleEpochMillis: Long?,
    val daysSinceLastSale: Long?
)

data class SalesPerformanceSummary(
    val cancelledTransactionCountInPeriod: Int,
    val voidedRefundCountInPeriod: Int,
    val bestSellingAromas: List<AromaPerformanceItem>,
    val slowMovingAromas: List<AromaPerformanceItem>,
    val bestSellingProducts: List<ProductPerformanceItem>,
    val deadStockItems: List<SlowMovingStockItem>,
    val deadStockCount: Int,
    val deadStockValueTotal: Rupiah,
    val totalNetAromaVolumeMl: Long,
    val totalNetProductUnits: Long
)

data class ExpiryBatchItem(
    val batchId: String,
    val inventoryItemId: String,
    val itemName: String,
    val inventoryCategory: String,
    val unitType: String,
    val remainingQuantity: Int,
    val remainingCost: Rupiah,
    val receivedAtEpochMillis: Long,
    val expiryDateEpochMillis: Long?,
    val daysUntilExpiry: Long?,
    val status: ExpiryStatusBucket
)

data class ExpiryReportSummary(
    val expiredBatchCount: Int,
    val expiredValue: Rupiah,
    val expiringSoonBatchCount: Int,
    val expiringSoonValue: Rupiah,
    val safeBatchCount: Int,
    val safeValue: Rupiah,
    val noExpiryBatchCount: Int,
    val noExpiryValue: Rupiah,
    val expiredBatches: List<ExpiryBatchItem>,
    val expiringSoonBatches: List<ExpiryBatchItem>,
    val disclaimerNote: String = "Tanggal pembelian saja tidak cukup untuk menyimpulkan tanggal kedaluwarsa. Hanya batch dengan tanggal kedaluwarsa tercatat yang dihitung dalam risiko kedaluwarsa."
)

data class RepeatCustomerItem(
    val customerId: String,
    val memberNumber: String,
    val customerName: String,
    val orderCount: Int,
    val netSpentIdr: Long,
    val firstOrderEpochMillis: Long,
    val lastOrderEpochMillis: Long,
    val averageDaysBetweenOrders: Int?
)

data class StockReorderRecommendation(
    val inventoryItemId: String,
    val itemName: String,
    val inventoryCategory: String,
    val unitType: String,
    val remainingQuantity: Long,
    val consumedInPeriod: Long,
    val estimatedDaysOfCover: Int?,
    val suggestedReorderQuantity: Long,
    val urgency: ReorderUrgency,
    val rationale: String
)

data class RepeatPurchaseSummary(
    val periodDays: Int,
    val totalSettledOrdersInPeriod: Int,
    val registeredCustomerOrdersInPeriod: Int,
    val walkInOrdersInPeriod: Int,
    val uniqueCustomersInPeriod: Int,
    val singleOrderCustomers: Int,
    val repeatCustomers: Int,
    val repeatRateBasisPoints: Int?,
    val repeatCustomerRevenueIdr: Long,
    val totalRegisteredRevenueIdr: Long,
    val topRepeatCustomers: List<RepeatCustomerItem>,
    val reorderRecommendations: List<StockReorderRecommendation>,
    val outOfStockAttentionCount: Int,
    val lowCoverAttentionCount: Int
)

data class TrappedCapitalBucket(
    val code: String,
    val label: String,
    val batchOrItemCount: Int,
    val amount: Rupiah,
    val shareBasisPoints: Int?
)

data class TrappedCapitalSummary(
    val totalInventoryValue: Rupiah,
    val expiredCapital: Rupiah,
    val expiringSoonCapital: Rupiah,
    val slowMovingNoSaleCapital: Rupiah,
    val totalTrappedCapital: Rupiah,
    val healthyActiveCapital: Rupiah,
    val trappedShareBasisPoints: Int?,
    val buckets: List<TrappedCapitalBucket>,
    val partitionReconciled: Boolean,
    val note: String = "Perhitungan modal tertahan memakai partisi saling lepas (EXPIRED → EXPIRING_SOON → LAMBAT/TANPA PENJUALAN → AKTIF SEHAT) agar tidak ada perhitungan ganda terhadap total nilai persediaan FIFO."
)
