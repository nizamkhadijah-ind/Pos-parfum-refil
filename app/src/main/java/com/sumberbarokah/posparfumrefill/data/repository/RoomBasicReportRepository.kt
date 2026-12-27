package com.sumberbarokah.posparfumrefill.data.repository

import android.database.sqlite.SQLiteException
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.cash.CashMovementCategory
import com.sumberbarokah.posparfumrefill.domain.license.LicenseEntitlement
import com.sumberbarokah.posparfumrefill.domain.refund.RefundCalculator
import com.sumberbarokah.posparfumrefill.domain.report.BasicFinancialReport
import com.sumberbarokah.posparfumrefill.domain.report.BasicReportCalculator
import com.sumberbarokah.posparfumrefill.domain.report.BasicReportQuery
import com.sumberbarokah.posparfumrefill.domain.report.BasicReportRawInputs
import com.sumberbarokah.posparfumrefill.domain.report.BasicReportRepository
import com.sumberbarokah.posparfumrefill.domain.report.ReportConstants
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

/**
 * Implementasi Room untuk Laporan Dasar OWNER (T14, PRD 5.2.C).
 * Dioptimalkan pada T23 agar agregasi utama berjalan langsung di SQLite (SUM/COUNT/GROUP BY)
 * tanpa memuat seluruh daftar transaksi, refund, kas keluar, maupun batch ke memori.
 */
class RoomBasicReportRepository(
    private val database: PosParfumDatabase,
    private val clockProvider: ClockProvider,
    private val monotonicExpectedWallTimeProvider: () -> Long? = { null }
) : BasicReportRepository {

    private val refundDao get() = database.refundDao()
    private val stockDao get() = database.catalogStockCoreDao()
    private val reportDao get() = database.advancedReportDao()

    override suspend fun getBasicFinancialReport(
        session: SessionContext,
        query: BasicReportQuery
    ): DomainResult<BasicFinancialReport> = try {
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
            DomainResult.Success(
                computeFinancialReportInternal(
                    tenantId = session.tenantId.value,
                    query = query,
                    nowEpochMillis = now
                )
            )
        }
    } catch (_: SQLiteException) {
        DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = "Gagal menyusun laporan keuangan dasar dari penyimpanan lokal."
        )
    }

    internal suspend fun computeFinancialReportInternal(
        tenantId: String,
        query: BasicReportQuery,
        nowEpochMillis: Long
    ): BasicFinancialReport {
        val startAt = query.startEpochMillis
        val endAt = query.endEpochMillis

        // 1. Agregasi penjualan non-CANCELLED pada rentang periode
        val salesAgg = reportDao.getSalesPeriodAggregate(tenantId, startAt, endAt)

        // 2. Agregasi refund valid (bukan CANCELLED/REJECTED/VOIDED) pada rentang periode
        val refundAgg = reportDao.getRefundPeriodAggregate(tenantId, startAt, endAt)

        // 3. HPP FIFO penjualan dalam periode (bibit, alkohol, fixative, cuci botol gratis, item fisik)
        val fifoCogsTotal = reportDao.sumSaleFifoAllocatedCostInPeriod(tenantId, startAt, endAt)

        // 4. Offset HPP dari barang fisik yang disetujui restock pada refund dalam periode
        val restockRefundIds = reportDao.getRestockRefundIdsInPeriod(tenantId, startAt, endAt)
        val restockOffsets = computeRefundRestockCogsOffsets(
            tenantId = tenantId,
            periodRefundIds = restockRefundIds.toSet()
        )

        // 5. Rekonsiliasi delta HPP & delta persediaan dari koreksi pembelian APPLIED dalam periode
        val correctionAgg = reportDao.getAppliedPurchaseCorrectionAggregate(tenantId, startAt, endAt)

        // 6. Biaya operasional & prive informasional dari cash_movement OUT dalam periode (GROUP BY category)
        val cashOutTotals = reportDao.getCashOutCategoryTotalsInPeriod(tenantId, startAt, endAt)
        var opexCash = 0L
        var otherOut = 0L
        var ownerWithdrawals = 0L
        for (row in cashOutTotals) {
            when (row.category) {
                CashMovementCategory.OPERATIONAL_EXPENSE.name -> opexCash += row.totalAmount
                CashMovementCategory.OTHER_OUT.name -> otherOut += row.totalAmount
                CashMovementCategory.OWNER_WITHDRAWAL.name -> ownerWithdrawals += row.totalAmount
                // REFUND_CASH tidak dihitung sebagai biaya operasional karena refund sudah mengurangi Penjualan Bersih
            }
        }

        // 7. Nilai persediaan saat ini dari batch aktif FIFO & kehilangan stok non-penjualan (ADJUSTMENT_OUT + NON_SALE_OUT)
        val remainingInventoryTotal = reportDao.sumInventoryRemainingCost(tenantId)
        val activeInventoryItemCount = reportDao.countActiveNonGenericInventoryItems(tenantId)
        val nonSaleOutTotal = reportDao.sumAllocatedCostByMovementTypes(
            tenantId = tenantId,
            startAt = startAt,
            endAt = endAt,
            movementTypes = listOf("ADJUSTMENT_OUT", "NON_SALE_OUT")
        )

        return BasicReportCalculator.computeFinancialReport(
            BasicReportRawInputs(
                grossSalesAmounts = if (salesAgg.grossSalesSum != 0L) listOf(salesAgg.grossSalesSum) else emptyList(),
                discountTotalAmounts = if (salesAgg.discountTotalSum != 0L) listOf(salesAgg.discountTotalSum) else emptyList(),
                refundTotalAmounts = if (refundAgg.refundTotalSum != 0L) listOf(refundAgg.refundTotalSum) else emptyList(),
                fifoCogsAllocationAmounts = if (fifoCogsTotal != 0L) listOf(fifoCogsTotal) else emptyList(),
                refundRestockCogsOffsetAmounts = restockOffsets,
                appliedConsumedCogsDeltaAmounts = if (correctionAgg.consumedCogsDeltaSum != 0L) listOf(correctionAgg.consumedCogsDeltaSum) else emptyList(),
                operationalExpenseCashAmounts = if (opexCash != 0L) listOf(opexCash) else emptyList(),
                otherOperationalOutAmounts = if (otherOut != 0L) listOf(otherOut) else emptyList(),
                ownerWithdrawalAmounts = if (ownerWithdrawals != 0L) listOf(ownerWithdrawals) else emptyList(),
                inventoryRemainingAcquisitionCostAmounts = if (remainingInventoryTotal != 0L) listOf(remainingInventoryTotal) else emptyList(),
                appliedRemainingInventoryValueDeltaAmounts = if (correctionAgg.remainingInventoryDeltaSum != 0L) listOf(correctionAgg.remainingInventoryDeltaSum) else emptyList(),
                appliedPurchaseCorrectionCount = correctionAgg.correctionCount,
                stockAdjustmentOutCostAmounts = if (nonSaleOutTotal != 0L) listOf(nonSaleOutTotal) else emptyList(),
                settledTransactionCount = salesAgg.settledCount,
                refundCount = refundAgg.refundCount,
                activeInventoryItemCount = activeInventoryItemCount,
                zoneId = query.zoneId,
                startEpochMillis = startAt,
                endEpochMillis = endAt,
                generatedAtEpochMillis = nowEpochMillis
            )
        )
    }

    /**
     * Menghitung nilai HPP FIFO yang dipulihkan kembali ke batch akibat refund fisik (`restockApproved = 1`)
     * dengan memutar ulang urutan terbalik `stock_batch_allocation` penjualan asal secara identik
     * dengan `RoomRefundRepository.restockPhysicalLineLocked`.
     */
    private suspend fun computeRefundRestockCogsOffsets(
        tenantId: String,
        periodRefundIds: Set<String>
    ): List<Long> {
        if (periodRefundIds.isEmpty()) return emptyList()

        val periodLines = periodRefundIds.toList().chunked(500).flatMap { chunk ->
            refundDao.getRefundLinesByRefundIds(tenantId, chunk)
        }.filter { it.restockApproved == 1 && it.restockQuantity > 0 }

        if (periodLines.isEmpty()) return emptyList()

        val distinctSaleLineIds = periodLines.map { it.saleLineId }.distinct()
        val offsets = mutableListOf<Long>()

        for (saleLineId in distinctSaleLineIds) {
            val saleLedgers = stockDao.getInventoryLedgersByReference(
                tenantId = tenantId,
                referenceType = RoomCheckoutRepository.REFERENCE_TYPE_SALE_LINE,
                referenceId = saleLineId
            ).filter { it.movementType == "SALE_OUT" && it.quantityDelta < 0 }
            if (saleLedgers.isEmpty()) continue

            val allocations = stockDao.getStockBatchAllocationsByLedgers(
                tenantId = tenantId,
                ledgerIds = saleLedgers.map { it.id }
            )
            if (allocations.isEmpty()) continue

            val allLinesForSaleLine = refundDao.getNonVoidedRefundLinesBySaleLine(tenantId, saleLineId)
                .filter { it.restockApproved == 1 && it.restockQuantity > 0 }
            if (allLinesForSaleLine.isEmpty()) continue

            val cumulativeRestockedByBatch = mutableMapOf<String, Int>()
            for (rLine in allLinesForSaleLine) {
                val (restoredForThisLine, lineBatchDeltas) = computeSingleLineRestoreCost(
                    allocationsReversed = allocations.asReversed(),
                    priorRestockedSnapshot = cumulativeRestockedByBatch,
                    restockQty = rLine.restockQuantity
                )
                for ((bId, deltaQty) in lineBatchDeltas) {
                    cumulativeRestockedByBatch[bId] = (cumulativeRestockedByBatch[bId] ?: 0) + deltaQty
                }
                if (rLine.refundId in periodRefundIds && restoredForThisLine > 0L) {
                    offsets += restoredForThisLine
                }
            }
        }
        return offsets
    }

    private fun computeSingleLineRestoreCost(
        allocationsReversed: List<com.sumberbarokah.posparfumrefill.data.local.entity.StockBatchAllocationEntity>,
        priorRestockedSnapshot: Map<String, Int>,
        restockQty: Int
    ): Pair<Long, Map<String, Int>> {
        val workingPrior = priorRestockedSnapshot.toMutableMap()
        val lineBatchDeltas = mutableMapOf<String, Int>()
        var remainingToRestore = restockQty
        var totalRestoreCost = 0L

        for (alloc in allocationsReversed) {
            if (remainingToRestore <= 0) break
            val alreadyOnBatch = workingPrior[alloc.batchId] ?: 0
            val consumedOnBatch = (alloc.quantity - alreadyOnBatch).coerceAtLeast(0)
            if (consumedOnBatch <= 0) {
                workingPrior[alloc.batchId] = (alreadyOnBatch - alloc.quantity).coerceAtLeast(0)
                continue
            }
            val restoreQty = minOf(remainingToRestore, consumedOnBatch)
            val estAlreadyRestoredCost = if (alreadyOnBatch > 0) {
                RefundCalculator.computeRestockCostAllocation(
                    remainingAllocationCost = alloc.allocatedCostTotal,
                    remainingAllocationQty = alloc.quantity,
                    restoreQty = minOf(alreadyOnBatch, alloc.quantity)
                )
            } else {
                0L
            }
            val remainingAllocCost = (alloc.allocatedCostTotal - estAlreadyRestoredCost).coerceAtLeast(0L)
            val restoreCost = RefundCalculator.computeRestockCostAllocation(
                remainingAllocationCost = remainingAllocCost,
                remainingAllocationQty = consumedOnBatch,
                restoreQty = restoreQty
            )
            totalRestoreCost += restoreCost
            remainingToRestore -= restoreQty
            lineBatchDeltas[alloc.batchId] = (lineBatchDeltas[alloc.batchId] ?: 0) + restoreQty
            workingPrior[alloc.batchId] = (alreadyOnBatch - minOf(alreadyOnBatch, alloc.quantity)).coerceAtLeast(0)
        }
        return totalRestoreCost to lineBatchDeltas
    }
}
