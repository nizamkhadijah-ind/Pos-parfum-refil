package com.sumberbarokah.posparfumrefill.data.repository

import android.database.sqlite.SQLiteException
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.RefundLineEntity
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.cash.CashMovementCategory
import com.sumberbarokah.posparfumrefill.domain.license.LicenseEntitlement
import com.sumberbarokah.posparfumrefill.domain.refund.RefundCalculator
import com.sumberbarokah.posparfumrefill.domain.refund.RefundConstants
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
 *
 * Jaminan:
 * - Menolak `CASHIER` dan sesi tanpa izin `VIEW_FINANCIAL_REPORTS` + `VIEW_COST_PRICE` di DB & domain.
 * - Mengevaluasi lisensi (`LicenseEntitlement.EXPORT_REPORT`: diizinkan pada DEMO/ACTIVE/GRACE/EXPIRED, diblokir pada RECOVERY_MODE).
 * - Seluruh metrik dihitung deterministik dari data DB nyata (`sale_transaction`, `refund`,
 *   `stock_batch_allocation` penjualan, restock refund fisik, `purchase_correction_line` berstatus `APPLIED`,
 *   `cash_movement` beban operasional, dan saldo `inventory_batch.remaining_acquisition_cost_total`).
 */
class RoomBasicReportRepository(
    private val database: PosParfumDatabase,
    private val clockProvider: ClockProvider,
    private val monotonicExpectedWallTimeProvider: () -> Long? = { null }
) : BasicReportRepository {

    private val refundDao get() = database.refundDao()
    private val cashSessionDao get() = database.cashSessionDao()
    private val stockDao get() = database.catalogStockCoreDao()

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
            val tenantId = session.tenantId.value
            val startAt = query.startEpochMillis
            val endAt = query.endEpochMillis

            // 1. Penjualan non-CANCELLED pada rentang periode
            val sales = refundDao.getNonCancelledSaleTransactionsInPeriod(tenantId, startAt, endAt)
            val grossSalesAmounts = sales.map { it.grossTotal }
            val discountTotalAmounts = sales.map { it.discountTotal }

            // 2. Refund valid (bukan CANCELLED/REJECTED/VOIDED) pada rentang periode
            val refunds = refundDao.getNonVoidedRefundsInPeriod(tenantId, startAt, endAt)
            val refundTotalAmounts = refunds.map { it.totalAmount }

            // 3. HPP FIFO penjualan dalam periode (bibit, alkohol, fixative, cuci botol gratis, item fisik; tidak termasuk ADJUSTMENT_OUT)
            val fifoCogsAmounts = stockDao.getSaleFifoAllocatedCostsInPeriod(tenantId, startAt, endAt)

            // 4. Offset HPP dari barang fisik yang disetujui restock pada refund dalam periode
            val restockOffsets = computeRefundRestockCogsOffsets(
                tenantId = tenantId,
                periodRefundIds = refunds.map { it.id }.toSet()
            )

            // 5. Rekonsiliasi delta HPP & delta persediaan dari koreksi pembelian APPLIED dalam periode
            val appliedCorrectionLines = stockDao.getAppliedPurchaseCorrectionLinesInPeriod(tenantId, startAt, endAt)
            val appliedCorrectionCount = stockDao.countAppliedPurchaseCorrectionsInPeriod(tenantId, startAt, endAt)
            val appliedConsumedCogsDeltas = appliedCorrectionLines.map { it.consumedCogsDelta }
            val appliedRemInventoryDeltas = appliedCorrectionLines.map { it.remainingInventoryValueDelta }

            // 6. Biaya operasional & prive informasional dari cash_movement OUT dalam periode
            val cashOutMovements = cashSessionDao.getCashMovementsOutInPeriod(tenantId, startAt, endAt)
            val opexCashAmounts = mutableListOf<Long>()
            val otherOutAmounts = mutableListOf<Long>()
            val ownerWithdrawalAmounts = mutableListOf<Long>()
            for (movement in cashOutMovements) {
                when (movement.category) {
                    CashMovementCategory.OPERATIONAL_EXPENSE.name -> opexCashAmounts += movement.amount
                    CashMovementCategory.OTHER_OUT.name -> otherOutAmounts += movement.amount
                    CashMovementCategory.OWNER_WITHDRAWAL.name -> ownerWithdrawalAmounts += movement.amount
                    // REFUND_CASH tidak dihitung sebagai biaya operasional karena refund sudah mengurangi Penjualan Bersih
                }
            }

            // 7. Nilai persediaan saat ini dari batch aktif FIFO & penyesuaian keluar periode (informasional)
            val allBatches = stockDao.getAllInventoryBatchesByTenant(tenantId)
            val remainingInventoryCosts = allBatches.map { it.remainingAcquisitionCostTotal }
            val activeInventoryItemCount = stockDao.getAllInventoryItemsByTenant(tenantId).count {
                it.isActive == 1 &&
                    !com.sumberbarokah.posparfumrefill.domain.recipe.RecipeSeedSlot.isGenericSeedId(it.id)
            }
            val adjustmentOutCosts = stockDao.getAdjustmentOutAllocatedCostsInPeriod(tenantId, startAt, endAt)

            val report = BasicReportCalculator.computeFinancialReport(
                BasicReportRawInputs(
                    grossSalesAmounts = grossSalesAmounts,
                    discountTotalAmounts = discountTotalAmounts,
                    refundTotalAmounts = refundTotalAmounts,
                    fifoCogsAllocationAmounts = fifoCogsAmounts,
                    refundRestockCogsOffsetAmounts = restockOffsets,
                    appliedConsumedCogsDeltaAmounts = appliedConsumedCogsDeltas,
                    operationalExpenseCashAmounts = opexCashAmounts,
                    otherOperationalOutAmounts = otherOutAmounts,
                    ownerWithdrawalAmounts = ownerWithdrawalAmounts,
                    inventoryRemainingAcquisitionCostAmounts = remainingInventoryCosts,
                    appliedRemainingInventoryValueDeltaAmounts = appliedRemInventoryDeltas,
                    appliedPurchaseCorrectionCount = appliedCorrectionCount,
                    stockAdjustmentOutCostAmounts = adjustmentOutCosts,
                    settledTransactionCount = sales.size,
                    refundCount = refunds.size,
                    activeInventoryItemCount = activeInventoryItemCount,
                    zoneId = query.zoneId,
                    startEpochMillis = startAt,
                    endEpochMillis = endAt,
                    generatedAtEpochMillis = now
                )
            )
            DomainResult.Success(report)
        }
    } catch (_: SQLiteException) {
        DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = "Gagal menyusun laporan keuangan dasar dari penyimpanan lokal."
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

            // Muat seluruh refund_line historis non-voided pada saleLineId ini (urut kronologis)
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
