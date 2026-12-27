package com.sumberbarokah.posparfumrefill.data.repository

import android.database.sqlite.SQLiteException
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.cash.CashMovementCategory
import com.sumberbarokah.posparfumrefill.domain.license.LicenseEntitlement
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.report.BasicReportQuery
import com.sumberbarokah.posparfumrefill.domain.report.ReportConstants
import com.sumberbarokah.posparfumrefill.domain.report.advanced.AdvancedReportCalculator
import com.sumberbarokah.posparfumrefill.domain.report.advanced.AdvancedReportConstants
import com.sumberbarokah.posparfumrefill.domain.report.advanced.AdvancedReportQuery
import com.sumberbarokah.posparfumrefill.domain.report.advanced.AdvancedReportRepository
import com.sumberbarokah.posparfumrefill.domain.report.advanced.AdvancedReportSummary
import com.sumberbarokah.posparfumrefill.domain.report.advanced.AromaPerformanceItem
import com.sumberbarokah.posparfumrefill.domain.report.advanced.ExpiryBatchItem
import com.sumberbarokah.posparfumrefill.domain.report.advanced.ExpiryReportSummary
import com.sumberbarokah.posparfumrefill.domain.report.advanced.ExpiryStatusBucket
import com.sumberbarokah.posparfumrefill.domain.report.advanced.NonSaleMovementBreakdown
import com.sumberbarokah.posparfumrefill.domain.report.advanced.ProductPerformanceItem
import com.sumberbarokah.posparfumrefill.domain.report.advanced.ReorderUrgency
import com.sumberbarokah.posparfumrefill.domain.report.advanced.RepeatCustomerItem
import com.sumberbarokah.posparfumrefill.domain.report.advanced.RepeatPurchaseSummary
import com.sumberbarokah.posparfumrefill.domain.report.advanced.SalesPerformanceSummary
import com.sumberbarokah.posparfumrefill.domain.report.advanced.SlowMovingStockItem
import com.sumberbarokah.posparfumrefill.domain.report.advanced.StockCategoryTotal
import com.sumberbarokah.posparfumrefill.domain.report.advanced.StockItemSnapshot
import com.sumberbarokah.posparfumrefill.domain.report.advanced.StockReportSummary
import com.sumberbarokah.posparfumrefill.domain.report.advanced.TrappedCapitalRawBreakdown
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import java.math.BigInteger

/**
 * Implementasi Room Laporan Lanjutan & Rekonsiliasi (T23).
 *
 * Jaminan:
 * - Hanya OWNER aktif dengan izin `VIEW_FINANCIAL_REPORTS` + `VIEW_COST_PRICE` dan entitlement `EXPORT_REPORT`.
 * - Terisolasi ketat oleh `tenant_id`.
 * - Seluruh metrik bersumber dari agregasi SQLite nyata tanpa data dummy dan tanpa memuat
 *   seluruh riwayat transaksi ke memori.
 */
class RoomAdvancedReportRepository(
    private val database: PosParfumDatabase,
    private val basicReportRepository: RoomBasicReportRepository,
    private val clockProvider: ClockProvider,
    private val monotonicExpectedWallTimeProvider: () -> Long? = { null }
) : AdvancedReportRepository {

    private val reportDao get() = database.advancedReportDao()

    override suspend fun getAdvancedReport(
        session: SessionContext,
        query: AdvancedReportQuery
    ): DomainResult<AdvancedReportSummary> = try {
        val now = clockProvider.nowEpochMillis()
        val guard = LiveAccessGuard.verify(
            database = database,
            session = session,
            nowEpochMillis = now,
            requireOwner = true,
            requiredPermissions = setOf(
                ReportConstants.PERMISSION_VIEW_FINANCIAL_REPORTS,
                ReportConstants.PERMISSION_VIEW_COST_PRICE
            ),
            requiredEntitlement = LicenseEntitlement.EXPORT_REPORT,
            expectedMonotonicWallTimeMillis = monotonicExpectedWallTimeProvider()
        )
        if (guard is DomainResult.Failure) {
            guard
        } else {
            val tenantId = session.tenantId.value
            val startAt = query.startEpochMillis
            val endAt = query.endEpochMillis
            val asOf = query.asOfEpochMillis ?: now
            val warningCutoff = safeAddDays(asOf, query.expiryWarningDays)
            val periodDays = AdvancedReportCalculator.computePeriodDaysInclusive(startAt, endAt)

            val totalRecords = reportDao.countTotalOperationalRecords(tenantId)
            val basicReport = basicReportRepository.computeFinancialReportInternal(
                tenantId = tenantId,
                query = BasicReportQuery(
                    startEpochMillis = startAt,
                    endEpochMillis = endAt,
                    zoneId = query.zoneId,
                    preset = query.preset
                ),
                nowEpochMillis = now
            )

            // Breakdown biaya non-penjualan & refund kas informasional
            val cashOutTotals = reportDao.getCashOutCategoryTotalsInPeriod(tenantId, startAt, endAt)
            val refundCashOut = cashOutTotals
                .filter { it.category == CashMovementCategory.REFUND_CASH.name }
                .sumOf { it.totalAmount }

            val adjOutCost = reportDao.sumAllocatedCostByMovementTypes(
                tenantId = tenantId,
                startAt = startAt,
                endAt = endAt,
                movementTypes = listOf("ADJUSTMENT_OUT")
            )
            val nonSaleOutCost = reportDao.sumAllocatedCostByMovementTypes(
                tenantId = tenantId,
                startAt = startAt,
                endAt = endAt,
                movementTypes = listOf("NON_SALE_OUT")
            )
            val adjInCost = reportDao.sumAdjustmentInCostInPeriod(tenantId, startAt, endAt)
            val adjInCount = reportDao.countLedgerMovementsByType(tenantId, startAt, endAt, "ADJUSTMENT_IN")
            val adjOutCount = reportDao.countLedgerMovementsByType(tenantId, startAt, endAt, "ADJUSTMENT_OUT")
            val nonSaleOutCount = reportDao.countLedgerMovementsByType(tenantId, startAt, endAt, "NON_SALE_OUT")

            // 1. Laporan Stok
            val categoryRows = reportDao.getStockCategoryTotals(tenantId)
            val topItemRows = reportDao.getTopValueStockItems(
                tenantId = tenantId,
                asOfEpochMillis = asOf,
                warningCutoffEpochMillis = warningCutoff,
                limit = query.topLimit
            )
            val nonSaleMovementRows = reportDao.getNonSaleMovementsBreakdown(
                tenantId = tenantId,
                startAt = startAt,
                endAt = endAt,
                limit = AdvancedReportConstants.DEFAULT_NON_SALE_LIMIT
            )
            val stockReport = StockReportSummary(
                activeItemCount = categoryRows.sumOf { it.itemCount },
                outOfStockItemCount = categoryRows.sumOf { it.outOfStockCount },
                activeBatchCount = categoryRows.sumOf { it.activeBatchCount },
                totalInventoryValue = basicReport.inventoryValue,
                categories = categoryRows.map { row ->
                    StockCategoryTotal(
                        inventoryCategory = row.inventoryCategory,
                        itemCount = row.itemCount,
                        outOfStockItemCount = row.outOfStockCount,
                        totalRemainingQuantity = row.totalRemainingQty,
                        totalInventoryValue = Rupiah(row.totalValue.coerceAtLeast(0L)),
                        activeBatchCount = row.activeBatchCount
                    )
                },
                topValueItems = topItemRows.map { row ->
                    StockItemSnapshot(
                        inventoryItemId = row.inventoryItemId,
                        itemName = row.itemName,
                        inventoryCategory = row.inventoryCategory,
                        unitType = row.unitType,
                        remainingQuantity = row.remainingQty,
                        remainingValue = Rupiah(row.remainingValue.coerceAtLeast(0L)),
                        activeBatchCount = row.activeBatchCount,
                        expiredBatchCount = row.expiredBatchCount,
                        expiringSoonBatchCount = row.expiringSoonBatchCount,
                        earliestExpiryEpochMillis = row.earliestExpiry
                    )
                },
                nonSaleMovementsInPeriod = nonSaleMovementRows.map { row ->
                    NonSaleMovementBreakdown(
                        movementType = row.movementType,
                        reasonCategory = row.reasonCategory,
                        entryCount = row.entryCount,
                        totalQuantity = row.totalQuantity,
                        totalCost = Rupiah(row.totalCost.coerceAtLeast(0L))
                    )
                },
                adjustmentOutCostInPeriod = Rupiah(adjOutCost.coerceAtLeast(0L)),
                nonSaleOutCostInPeriod = Rupiah(nonSaleOutCost.coerceAtLeast(0L)),
                adjustmentInCountInPeriod = adjInCount,
                adjustmentOutCountInPeriod = adjOutCount,
                nonSaleOutCountInPeriod = nonSaleOutCount
            )

            // 2. Produk & Aroma Terlaris / Lambat Terjual
            val cancelledSalesCount = reportDao.countCancelledSalesInPeriod(tenantId, startAt, endAt)
            val voidedRefundCount = reportDao.countVoidedRefundsInPeriod(tenantId, startAt, endAt)
            val bestAromas = reportDao.getBestSellingAromasInPeriod(tenantId, startAt, endAt, query.topLimit)
            val slowAromas = reportDao.getSlowMovingAromasInPeriod(tenantId, startAt, endAt, query.topLimit)
            val bestProducts = reportDao.getBestSellingProductsInPeriod(tenantId, startAt, endAt, query.topLimit)
            val deadStockAgg = reportDao.getDeadStockAggregate(tenantId, startAt, endAt)
            val deadStockRows = reportDao.getDeadStockItems(tenantId, startAt, endAt, query.topLimit)
            val totalNetAromaMl = reportDao.sumNetAromaVolumeMlInPeriod(tenantId, startAt, endAt)
            val totalNetProductUnits = reportDao.sumNetProductUnitsInPeriod(tenantId, startAt, endAt)

            val salesPerformance = SalesPerformanceSummary(
                cancelledTransactionCountInPeriod = cancelledSalesCount,
                voidedRefundCountInPeriod = voidedRefundCount,
                bestSellingAromas = bestAromas.map { row ->
                    AromaPerformanceItem(
                        inventoryItemId = row.inventoryItemId,
                        itemName = row.itemName,
                        productId = row.productId,
                        grossQuantityMl = row.grossMl,
                        refundedQuantityMl = (row.grossMl - row.netMl).coerceAtLeast(0L),
                        netQuantityMl = row.netMl,
                        grossBilledAmount = Rupiah(row.grossBilled.coerceAtLeast(0L)),
                        netBilledAmount = Rupiah(row.netBilled.coerceAtLeast(0L)),
                        transactionCount = row.txCount,
                        remainingQuantityMl = row.remainingMl,
                        remainingValue = Rupiah(row.remainingValue.coerceAtLeast(0L))
                    )
                },
                slowMovingAromas = slowAromas.map { row ->
                    AromaPerformanceItem(
                        inventoryItemId = row.inventoryItemId,
                        itemName = row.itemName,
                        productId = row.productId,
                        grossQuantityMl = row.grossMl,
                        refundedQuantityMl = (row.grossMl - row.netMl).coerceAtLeast(0L),
                        netQuantityMl = row.netMl,
                        grossBilledAmount = Rupiah(row.grossBilled.coerceAtLeast(0L)),
                        netBilledAmount = Rupiah(row.netBilled.coerceAtLeast(0L)),
                        transactionCount = row.txCount,
                        remainingQuantityMl = row.remainingMl,
                        remainingValue = Rupiah(row.remainingValue.coerceAtLeast(0L))
                    )
                },
                bestSellingProducts = bestProducts.map { row ->
                    val netQty = (row.grossQty - row.refundedQty).coerceAtLeast(0L)
                    val netRev = row.grossNetSales - row.refundedAmount
                    ProductPerformanceItem(
                        productId = row.productId,
                        itemName = row.itemName,
                        itemType = row.itemType,
                        unitType = row.unitType,
                        grossQuantity = row.grossQty,
                        refundedQuantity = row.refundedQty,
                        netQuantity = netQty,
                        grossNetSales = Rupiah(row.grossNetSales.coerceAtLeast(0L)),
                        refundedAmount = Rupiah(row.refundedAmount.coerceAtLeast(0L)),
                        netRevenueIdr = netRev,
                        transactionCount = row.txCount
                    )
                },
                deadStockItems = deadStockRows.map { row ->
                    val daysSinceLastSale = row.lastSaleAt?.let { lastSale ->
                        val diff = asOf - lastSale
                        if (diff <= 0L) 0L else diff / AdvancedReportConstants.MILLIS_PER_DAY
                    }
                    SlowMovingStockItem(
                        inventoryItemId = row.inventoryItemId,
                        itemName = row.itemName,
                        inventoryCategory = row.inventoryCategory,
                        unitType = row.unitType,
                        remainingQuantity = row.remainingQty,
                        remainingValue = Rupiah(row.remainingValue.coerceAtLeast(0L)),
                        netMovedInPeriod = row.netMovedInPeriod,
                        lastSaleEpochMillis = row.lastSaleAt,
                        daysSinceLastSale = daysSinceLastSale
                    )
                },
                deadStockCount = deadStockAgg.deadStockCount,
                deadStockValueTotal = Rupiah(deadStockAgg.deadStockValue.coerceAtLeast(0L)),
                totalNetAromaVolumeMl = totalNetAromaMl,
                totalNetProductUnits = totalNetProductUnits
            )

            // 3. Informasi Kedaluwarsa
            val expiryAggs = reportDao.getExpiryBucketAggregates(tenantId, asOf, warningCutoff)
                .associateBy { it.bucket }
            val expiredBatchRows = reportDao.getExpiredBatches(tenantId, asOf, query.batchLimit)
            val soonBatchRows = reportDao.getExpiringSoonBatches(tenantId, asOf, warningCutoff, query.batchLimit)
            val expiryReport = ExpiryReportSummary(
                expiredBatchCount = expiryAggs[ExpiryStatusBucket.EXPIRED.name]?.batchCount ?: 0,
                expiredValue = Rupiah((expiryAggs[ExpiryStatusBucket.EXPIRED.name]?.totalValue ?: 0L).coerceAtLeast(0L)),
                expiringSoonBatchCount = expiryAggs[ExpiryStatusBucket.EXPIRING_SOON.name]?.batchCount ?: 0,
                expiringSoonValue = Rupiah((expiryAggs[ExpiryStatusBucket.EXPIRING_SOON.name]?.totalValue ?: 0L).coerceAtLeast(0L)),
                safeBatchCount = expiryAggs[ExpiryStatusBucket.SAFE.name]?.batchCount ?: 0,
                safeValue = Rupiah((expiryAggs[ExpiryStatusBucket.SAFE.name]?.totalValue ?: 0L).coerceAtLeast(0L)),
                noExpiryBatchCount = expiryAggs[ExpiryStatusBucket.NO_EXPIRY_SET.name]?.batchCount ?: 0,
                noExpiryValue = Rupiah((expiryAggs[ExpiryStatusBucket.NO_EXPIRY_SET.name]?.totalValue ?: 0L).coerceAtLeast(0L)),
                expiredBatches = expiredBatchRows.map { row ->
                    ExpiryBatchItem(
                        batchId = row.batchId,
                        inventoryItemId = row.inventoryItemId,
                        itemName = row.itemName,
                        inventoryCategory = row.inventoryCategory,
                        unitType = row.unitType,
                        remainingQuantity = row.remainingQuantity,
                        remainingCost = Rupiah(row.remainingCost.coerceAtLeast(0L)),
                        receivedAtEpochMillis = row.receivedAt,
                        expiryDateEpochMillis = row.expiryDate,
                        daysUntilExpiry = row.expiryDate?.let { AdvancedReportCalculator.computeDaysDiff(it, asOf) },
                        status = ExpiryStatusBucket.EXPIRED
                    )
                },
                expiringSoonBatches = soonBatchRows.map { row ->
                    ExpiryBatchItem(
                        batchId = row.batchId,
                        inventoryItemId = row.inventoryItemId,
                        itemName = row.itemName,
                        inventoryCategory = row.inventoryCategory,
                        unitType = row.unitType,
                        remainingQuantity = row.remainingQuantity,
                        remainingCost = Rupiah(row.remainingCost.coerceAtLeast(0L)),
                        receivedAtEpochMillis = row.receivedAt,
                        expiryDateEpochMillis = row.expiryDate,
                        daysUntilExpiry = row.expiryDate?.let { AdvancedReportCalculator.computeDaysDiff(it, asOf) },
                        status = ExpiryStatusBucket.EXPIRING_SOON
                    )
                }
            )

            // 4. Analisis Pembelian Ulang (Pelanggan & Rekomendasi Restock Stok)
            val repeatAgg = reportDao.getRepeatPurchaseAggregate(tenantId, startAt, endAt)
            val walkInOrders = reportDao.countWalkInSalesInPeriod(tenantId, startAt, endAt)
            val topRepeatRows = reportDao.getTopRepeatCustomers(
                tenantId = tenantId,
                startAt = startAt,
                endAt = endAt,
                limit = AdvancedReportConstants.DEFAULT_CUSTOMER_LIMIT
            )
            val reorderCandidates = reportDao.getReorderCandidates(
                tenantId = tenantId,
                startAt = startAt,
                endAt = endAt,
                limit = 100
            )
            val reorderRecs = reorderCandidates.mapNotNull { row ->
                AdvancedReportCalculator.computeReorderRecommendation(
                    inventoryItemId = row.inventoryItemId,
                    itemName = row.itemName,
                    inventoryCategory = row.inventoryCategory,
                    unitType = row.unitType,
                    remainingQuantity = row.remainingQty,
                    consumedInPeriod = row.consumedInPeriod,
                    periodDays = periodDays,
                    coverThresholdDays = query.reorderCoverDays,
                    targetCoverDays = query.reorderTargetDays
                )
            }.sortedWith(
                compareBy<com.sumberbarokah.posparfumrefill.domain.report.advanced.StockReorderRecommendation> {
                    if (it.urgency == ReorderUrgency.OUT_OF_STOCK) 0 else 1
                }.thenBy { it.estimatedDaysOfCover ?: Int.MAX_VALUE }
                    .thenByDescending { it.consumedInPeriod }
            )

            val repeatPurchase = RepeatPurchaseSummary(
                periodDays = periodDays,
                totalSettledOrdersInPeriod = basicReport.settledTransactionCount,
                registeredCustomerOrdersInPeriod = repeatAgg.registeredOrders,
                walkInOrdersInPeriod = walkInOrders,
                uniqueCustomersInPeriod = repeatAgg.uniqueCustomers,
                singleOrderCustomers = repeatAgg.singleOrderCustomers,
                repeatCustomers = repeatAgg.repeatCustomers,
                repeatRateBasisPoints = AdvancedReportCalculator.computeBasisPoints(
                    repeatAgg.repeatCustomers.toLong(),
                    repeatAgg.uniqueCustomers.toLong()
                ),
                repeatCustomerRevenueIdr = repeatAgg.repeatRevenue,
                totalRegisteredRevenueIdr = repeatAgg.totalRegisteredRevenue,
                topRepeatCustomers = topRepeatRows.map { row ->
                    val avgDays = if (row.orderCount >= 2 && row.lastOrderAt > row.firstOrderAt) {
                        val spanDays = (row.lastOrderAt - row.firstOrderAt) / AdvancedReportConstants.MILLIS_PER_DAY
                        (spanDays / (row.orderCount - 1)).toInt()
                    } else {
                        0
                    }
                    RepeatCustomerItem(
                        customerId = row.customerId,
                        memberNumber = row.memberNumber,
                        customerName = row.customerName,
                        orderCount = row.orderCount,
                        netSpentIdr = row.netSpent,
                        firstOrderEpochMillis = row.firstOrderAt,
                        lastOrderEpochMillis = row.lastOrderAt,
                        averageDaysBetweenOrders = avgDays
                    )
                },
                reorderRecommendations = reorderRecs.take(query.topLimit),
                outOfStockAttentionCount = reorderRecs.count { it.urgency == ReorderUrgency.OUT_OF_STOCK },
                lowCoverAttentionCount = reorderRecs.count { it.urgency == ReorderUrgency.LOW_COVER }
            )

            // 5. Nilai Modal Tertahan (partisi saling lepas terhadap total nilai persediaan)
            val trappedRow = reportDao.getTrappedCapitalPartition(
                tenantId = tenantId,
                startAt = startAt,
                endAt = endAt,
                asOfEpochMillis = asOf,
                warningCutoffEpochMillis = warningCutoff
            )
            val trappedCapital = AdvancedReportCalculator.computeTrappedCapital(
                TrappedCapitalRawBreakdown(
                    totalInventoryValueIdr = trappedRow.totalValue,
                    expiredCostIdr = trappedRow.expiredCost,
                    expiredBatchCount = trappedRow.expiredBatchCount,
                    expiringSoonCostIdr = trappedRow.expiringSoonCost,
                    expiringSoonBatchCount = trappedRow.expiringSoonBatchCount,
                    slowMovingCostIdr = trappedRow.slowMovingCost,
                    slowMovingBatchCount = trappedRow.slowMovingBatchCount,
                    healthyActiveCostIdr = trappedRow.healthyCost,
                    healthyActiveBatchCount = trappedRow.healthyBatchCount
                )
            )

            // 6. Rekonsiliasi Lengkap HPP, Laba, Diskon, Refund, Opex, Loss & Persediaan
            val reconciliation = AdvancedReportCalculator.computeReconciliation(
                financial = basicReport,
                refundCashOutInformationalIdr = refundCashOut,
                stockAdjustmentOutCostIdr = adjOutCost,
                nonSaleStockOutCostIdr = nonSaleOutCost,
                stockAdjustmentInCostInformationalIdr = adjInCost,
                trappedCapital = trappedCapital
            )

            DomainResult.Success(
                AdvancedReportSummary(
                    financial = basicReport,
                    reconciliation = reconciliation,
                    stockReport = stockReport,
                    salesPerformance = salesPerformance,
                    expiryReport = expiryReport,
                    repeatPurchase = repeatPurchase,
                    trappedCapital = trappedCapital,
                    isEmptyDatabase = totalRecords == 0,
                    expiryWarningDays = query.expiryWarningDays,
                    reorderCoverDays = query.reorderCoverDays,
                    reorderTargetDays = query.reorderTargetDays,
                    asOfEpochMillis = asOf
                )
            )
        }
    } catch (_: SQLiteException) {
        DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = "Gagal menyusun laporan lanjutan dari penyimpanan lokal."
        )
    }

    private fun safeAddDays(epochMillis: Long, days: Int): Long {
        val added = BigInteger.valueOf(epochMillis)
            .add(BigInteger.valueOf(days.toLong()).multiply(BigInteger.valueOf(AdvancedReportConstants.MILLIS_PER_DAY)))
        return added.coerceAtMost(BigInteger.valueOf(Long.MAX_VALUE)).toLong()
    }
}
