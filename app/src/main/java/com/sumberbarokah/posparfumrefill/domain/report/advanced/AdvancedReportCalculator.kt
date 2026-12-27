package com.sumberbarokah.posparfumrefill.domain.report.advanced

import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.report.BasicFinancialReport
import com.sumberbarokah.posparfumrefill.domain.report.ReportConstants
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import java.math.BigInteger
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

data class TrappedCapitalRawBreakdown(
    val totalInventoryValueIdr: Long,
    val expiredCostIdr: Long,
    val expiredBatchCount: Int,
    val expiringSoonCostIdr: Long,
    val expiringSoonBatchCount: Int,
    val slowMovingCostIdr: Long,
    val slowMovingBatchCount: Int,
    val healthyActiveCostIdr: Long,
    val healthyActiveBatchCount: Int
)

/**
 * Kalkulator deterministik Laporan Lanjutan (T23).
 * Seluruh angka rupiah menggunakan integer [BigInteger]/[Long] dan persentase menggunakan basis point
 * integer (1% = 100 bps, 100% = 10000 bps) tanpa Float/Double.
 */
object AdvancedReportCalculator {

    private val ID_LOCALE: Locale = Locale.Builder().setLanguage("id").setRegion("ID").build()

    fun computePeriodDaysInclusive(startEpochMillis: Long, endEpochMillis: Long): Int {
        if (endEpochMillis <= startEpochMillis) return 1
        val spanMillis = BigInteger.valueOf(endEpochMillis).subtract(BigInteger.valueOf(startEpochMillis))
        val dayMillis = BigInteger.valueOf(AdvancedReportConstants.MILLIS_PER_DAY)
        val days = spanMillis.divide(dayMillis).add(BigInteger.ONE)
        return days.coerceIn(BigInteger.ONE, BigInteger.valueOf(36_500L)).toInt()
    }

    fun computeBasisPoints(numerator: Long, denominator: Long): Int? {
        if (denominator <= 0L) return null
        val num = BigInteger.valueOf(numerator).multiply(BigInteger.valueOf(AdvancedReportConstants.BASIS_POINTS_SCALE))
        val den = BigInteger.valueOf(denominator)
        val bps = num.toBigDecimal().divide(den.toBigDecimal(), 0, RoundingMode.HALF_UP).toBigInteger()
        return bps.coerceIn(BigInteger.valueOf(Int.MIN_VALUE.toLong()), BigInteger.valueOf(Int.MAX_VALUE.toLong())).toInt()
    }

    fun formatBasisPointsPercent(bps: Int?): String {
        if (bps == null) return "—"
        val absBps = kotlin.math.abs(bps.toLong())
        val whole = absBps / 100L
        val frac = (absBps % 100L) / 10L
        val sign = if (bps < 0) "-" else ""
        return "$sign$whole,$frac%"
    }

    fun formatQuantity(quantity: Long, unitType: String): String {
        val formatter = NumberFormat.getIntegerInstance(ID_LOCALE)
        val unitLabel = when (unitType.uppercase(Locale.ROOT)) {
            "ML" -> "ml"
            "GRAM", "GR", "G" -> "g"
            "UNIT", "PCS" -> "unit"
            else -> unitType.lowercase(Locale.ROOT)
        }
        return "${formatter.format(quantity)} $unitLabel"
    }

    fun computeTrappedCapital(raw: TrappedCapitalRawBreakdown): TrappedCapitalSummary {
        val totalBig = BigInteger.valueOf(raw.totalInventoryValueIdr).max(BigInteger.ZERO)
        val expiredBig = BigInteger.valueOf(raw.expiredCostIdr).max(BigInteger.ZERO)
        val soonBig = BigInteger.valueOf(raw.expiringSoonCostIdr).max(BigInteger.ZERO)
        val slowBig = BigInteger.valueOf(raw.slowMovingCostIdr).max(BigInteger.ZERO)
        val healthyBig = BigInteger.valueOf(raw.healthyActiveCostIdr).max(BigInteger.ZERO)
        val trappedBig = expiredBig.add(soonBig).add(slowBig)
        val partitionSum = trappedBig.add(healthyBig)
        val reconciled = partitionSum == totalBig
        val totalIdr = totalBig.longValueExact()

        val buckets = listOf(
            TrappedCapitalBucket(
                code = "EXPIRED",
                label = "Stok Kedaluwarsa",
                batchOrItemCount = raw.expiredBatchCount,
                amount = Rupiah(expiredBig.longValueExact()),
                shareBasisPoints = computeBasisPoints(expiredBig.longValueExact(), totalIdr)
            ),
            TrappedCapitalBucket(
                code = "EXPIRING_SOON",
                label = "Mendekati Kedaluwarsa",
                batchOrItemCount = raw.expiringSoonBatchCount,
                amount = Rupiah(soonBig.longValueExact()),
                shareBasisPoints = computeBasisPoints(soonBig.longValueExact(), totalIdr)
            ),
            TrappedCapitalBucket(
                code = "SLOW_MOVING",
                label = "Tanpa Penjualan di Periode",
                batchOrItemCount = raw.slowMovingBatchCount,
                amount = Rupiah(slowBig.longValueExact()),
                shareBasisPoints = computeBasisPoints(slowBig.longValueExact(), totalIdr)
            ),
            TrappedCapitalBucket(
                code = "HEALTHY_ACTIVE",
                label = "Stok Aktif Sehat",
                batchOrItemCount = raw.healthyActiveBatchCount,
                amount = Rupiah(healthyBig.longValueExact()),
                shareBasisPoints = computeBasisPoints(healthyBig.longValueExact(), totalIdr)
            )
        )

        return TrappedCapitalSummary(
            totalInventoryValue = Rupiah(totalIdr),
            expiredCapital = Rupiah(expiredBig.longValueExact()),
            expiringSoonCapital = Rupiah(soonBig.longValueExact()),
            slowMovingNoSaleCapital = Rupiah(slowBig.longValueExact()),
            totalTrappedCapital = Rupiah(trappedBig.longValueExact()),
            healthyActiveCapital = Rupiah(healthyBig.longValueExact()),
            trappedShareBasisPoints = computeBasisPoints(trappedBig.longValueExact(), totalIdr),
            buckets = buckets,
            partitionReconciled = reconciled
        )
    }

    fun computeReconciliation(
        financial: BasicFinancialReport,
        refundCashOutInformationalIdr: Long,
        stockAdjustmentOutCostIdr: Long,
        nonSaleStockOutCostIdr: Long,
        stockAdjustmentInCostInformationalIdr: Long,
        trappedCapital: TrappedCapitalSummary
    ): AdvancedReconciliationSummary {
        val adjOutBig = BigInteger.valueOf(stockAdjustmentOutCostIdr).max(BigInteger.ZERO)
        val nonSaleBig = BigInteger.valueOf(nonSaleStockOutCostIdr).max(BigInteger.ZERO)
        val totalLossBig = adjOutBig.add(nonSaleBig)
        val expectedNetSales = BigInteger.valueOf(financial.grossSales.amount)
            .subtract(BigInteger.valueOf(financial.discountTotal.amount))
            .subtract(BigInteger.valueOf(financial.refundTotal.amount))
        val expectedHpp = BigInteger.valueOf(financial.fifoCogsBase.amount)
            .subtract(BigInteger.valueOf(financial.refundRestockCogsOffset.amount))
            .add(BigInteger.valueOf(financial.consumedCogsDeltaAdjustmentIdr))
            .max(BigInteger.ZERO)
        val expectedGrossProfit = expectedNetSales.subtract(expectedHpp)
        val expectedOpex = BigInteger.valueOf(financial.operationalExpenseCash.amount)
            .add(BigInteger.valueOf(financial.otherOperationalOut.amount))
        val expectedOpProfit = expectedGrossProfit.subtract(expectedOpex)

        val formulaReconciled = expectedNetSales == BigInteger.valueOf(financial.netSalesIdr) &&
            expectedHpp == BigInteger.valueOf(financial.totalHpp.amount) &&
            expectedGrossProfit == BigInteger.valueOf(financial.grossProfitIdr) &&
            expectedOpex == BigInteger.valueOf(financial.operationalExpenses.amount) &&
            expectedOpProfit == BigInteger.valueOf(financial.operatingProfitIdr)

        val invMatchesTrapped = trappedCapital.partitionReconciled &&
            trappedCapital.totalInventoryValue.amount == financial.inventoryValue.amount

        return AdvancedReconciliationSummary(
            grossSales = financial.grossSales,
            discountTotal = financial.discountTotal,
            refundTotal = financial.refundTotal,
            netSalesIdr = financial.netSalesIdr,
            fifoCogsBase = financial.fifoCogsBase,
            refundRestockCogsOffset = financial.refundRestockCogsOffset,
            consumedCogsDeltaAdjustmentIdr = financial.consumedCogsDeltaAdjustmentIdr,
            totalHpp = financial.totalHpp,
            grossProfitIdr = financial.grossProfitIdr,
            operationalExpenseCash = financial.operationalExpenseCash,
            otherOperationalOut = financial.otherOperationalOut,
            operationalExpenses = financial.operationalExpenses,
            operatingProfitIdr = financial.operatingProfitIdr,
            ownerWithdrawalsInformational = financial.ownerWithdrawals,
            refundCashOutInformational = Rupiah(refundCashOutInformationalIdr.coerceAtLeast(0L)),
            stockAdjustmentOutCost = Rupiah(adjOutBig.longValueExact()),
            nonSaleStockOutCost = Rupiah(nonSaleBig.longValueExact()),
            totalNonSaleLossCost = Rupiah(totalLossBig.longValueExact()),
            stockAdjustmentInCostInformational = Rupiah(stockAdjustmentInCostInformationalIdr.coerceAtLeast(0L)),
            appliedRemainingInventoryValueDeltaIdr = financial.appliedRemainingInventoryValueDeltaInPeriodIdr,
            appliedPurchaseCorrectionCount = financial.appliedPurchaseCorrectionCount,
            currentInventoryValue = financial.inventoryValue,
            trappedCapitalTotal = trappedCapital.totalTrappedCapital,
            healthyActiveCapitalTotal = trappedCapital.healthyActiveCapital,
            inventoryPartitionReconciled = invMatchesTrapped,
            financialFormulaReconciled = formulaReconciled,
            netProfitMarginBasisPoints = computeBasisPoints(financial.operatingProfitIdr, financial.netSalesIdr),
            grossMarginBasisPoints = computeBasisPoints(financial.grossProfitIdr, financial.netSalesIdr)
        )
    }

    /**
     * Menghitung estimasi hari kecukupan stok & rekomendasi qty pembelian ulang memakai integer math.
     */
    fun computeReorderRecommendation(
        inventoryItemId: String,
        itemName: String,
        inventoryCategory: String,
        unitType: String,
        remainingQuantity: Long,
        consumedInPeriod: Long,
        periodDays: Int,
        coverThresholdDays: Int,
        targetCoverDays: Int
    ): StockReorderRecommendation? {
        val safeDays = periodDays.coerceAtLeast(1)
        val safeRemaining = remainingQuantity.coerceAtLeast(0L)
        val safeConsumed = consumedInPeriod.coerceAtLeast(0L)
        val safeTarget = targetCoverDays.coerceAtLeast(coverThresholdDays)

        if (safeRemaining == 0L) {
            val suggested = if (safeConsumed > 0L) {
                ceilMulDiv(safeConsumed, safeTarget.toLong(), safeDays.toLong())
            } else {
                0L
            }
            val rationale = if (safeConsumed > 0L) {
                "Stok habis; pemakaian periode ${formatQuantity(safeConsumed, unitType)} dalam $safeDays hari."
            } else {
                "Stok habis (0); belum ada pemakaian pada periode ini."
            }
            return StockReorderRecommendation(
                inventoryItemId = inventoryItemId,
                itemName = itemName,
                inventoryCategory = inventoryCategory,
                unitType = unitType,
                remainingQuantity = 0L,
                consumedInPeriod = safeConsumed,
                estimatedDaysOfCover = 0,
                suggestedReorderQuantity = suggested,
                urgency = ReorderUrgency.OUT_OF_STOCK,
                rationale = rationale
            )
        }

        if (safeConsumed <= 0L) return null

        val daysOfCoverBig = BigInteger.valueOf(safeRemaining)
            .multiply(BigInteger.valueOf(safeDays.toLong()))
            .divide(BigInteger.valueOf(safeConsumed))
        if (daysOfCoverBig > BigInteger.valueOf(coverThresholdDays.toLong())) {
            return null
        }
        val targetQty = ceilMulDiv(safeConsumed, safeTarget.toLong(), safeDays.toLong())
        val suggested = (targetQty - safeRemaining).coerceAtLeast(0L)
        val daysOfCoverInt = daysOfCoverBig.coerceAtMost(BigInteger.valueOf(Int.MAX_VALUE.toLong())).toInt()

        return StockReorderRecommendation(
            inventoryItemId = inventoryItemId,
            itemName = itemName,
            inventoryCategory = inventoryCategory,
            unitType = unitType,
            remainingQuantity = safeRemaining,
            consumedInPeriod = safeConsumed,
            estimatedDaysOfCover = daysOfCoverInt,
            suggestedReorderQuantity = suggested,
            urgency = ReorderUrgency.LOW_COVER,
            rationale = "Estimasi cukup ±$daysOfCoverInt hari berdasarkan pemakaian ${formatQuantity(safeConsumed, unitType)} / $safeDays hari."
        )
    }

    fun ceilMulDiv(a: Long, b: Long, divisor: Long): Long {
        if (divisor <= 0L || a <= 0L || b <= 0L) return 0L
        val prod = BigInteger.valueOf(a).multiply(BigInteger.valueOf(b))
        val div = BigInteger.valueOf(divisor)
        val (q, r) = prod.divideAndRemainder(div)
        return (if (r > BigInteger.ZERO) q.add(BigInteger.ONE) else q).longValueExact()
    }

    fun computeDaysDiff(targetEpochMillis: Long, asOfEpochMillis: Long): Long {
        val diff = BigInteger.valueOf(targetEpochMillis).subtract(BigInteger.valueOf(asOfEpochMillis))
        val day = BigInteger.valueOf(AdvancedReportConstants.MILLIS_PER_DAY)
        return if (diff >= BigInteger.ZERO) {
            val (q, r) = diff.divideAndRemainder(day)
            (if (r > BigInteger.ZERO) q.add(BigInteger.ONE) else q).longValueExact()
        } else {
            // Untuk tanggal lewat kedaluwarsa: tampilkan hari negatif (minimal -1)
            val absDiff = diff.abs()
            val (q, r) = absDiff.divideAndRemainder(day)
            val whole = if (r > BigInteger.ZERO) q.add(BigInteger.ONE) else q
            whole.negate().longValueExact()
        }
    }

    fun computeNetComponentQuantity(grossQtyMl: Long, saleLineQty: Long, refundedLineQty: Long): Long {
        if (grossQtyMl <= 0L || saleLineQty <= 0L) return 0L
        val netLineQty = (saleLineQty - refundedLineQty.coerceAtLeast(0L)).coerceAtLeast(0L)
        if (netLineQty == 0L) return 0L
        if (netLineQty >= saleLineQty) return grossQtyMl
        return BigInteger.valueOf(grossQtyMl)
            .multiply(BigInteger.valueOf(netLineQty))
            .toBigDecimal()
            .divide(BigInteger.valueOf(saleLineQty).toBigDecimal(), 0, RoundingMode.HALF_UP)
            .longValueExact()
    }

    fun categoryLabel(category: String): String = when (category.uppercase(Locale.ROOT)) {
        "SEED" -> "Bibit Parfum"
        "ALCOHOL" -> "Alkohol"
        "DPG" -> "DPG / Fixative"
        "METANOL" -> "Metanol Cuci"
        "BOTTLE" -> "Botol"
        "PACKAGING" -> "Kemasan"
        "ACCESSORY" -> "Aksesori"
        "READY_PRODUCT" -> "Parfum Jadi"
        "ESSENTIAL_OIL" -> "Essential Oil"
        else -> category.replace('_', ' ').lowercase(Locale.ROOT)
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(ID_LOCALE) else it.toString() }
    }

    fun reasonLabel(reasonCategory: String): String = when (reasonCategory.uppercase(Locale.ROOT)) {
        "DAMAGED" -> "Rusak"
        "LOST" -> "Hilang"
        "EXPIRED" -> "Kedaluwarsa"
        "RECORDING_ERROR" -> "Kesalahan Catat"
        "OPNAME_SHORTAGE" -> "Selisih Kurang Opname"
        "OPNAME_OVERAGE" -> "Selisih Lebih Opname"
        "TESTER" -> "Tester / Sampel"
        "SPILL" -> "Tumpah"
        "INTERNAL_USE" -> "Pemakaian Internal"
        "OTHER" -> "Lainnya"
        else -> reasonCategory.replace('_', ' ').lowercase(Locale.ROOT)
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(ID_LOCALE) else it.toString() }
    }
}

class GetAdvancedReportUseCase(
    private val repository: AdvancedReportRepository
) {
    suspend fun execute(
        session: SessionContext,
        query: AdvancedReportQuery
    ): DomainResult<AdvancedReportSummary> {
        if (!session.isAuthenticated) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Sesi belum terautentikasi."
            )
        }
        if (session.role != com.sumberbarokah.posparfumrefill.domain.model.UserRole.OWNER ||
            !session.hasPermission(ReportConstants.PERMISSION_VIEW_FINANCIAL_REPORTS) ||
            !session.hasPermission(ReportConstants.PERMISSION_VIEW_COST_PRICE)
        ) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Laporan lanjutan & keuangan hanya dapat diakses oleh pemilik toko (OWNER) dengan izin laporan dan harga modal."
            )
        }
        if (query.startEpochMillis > query.endEpochMillis) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Rentang tanggal laporan tidak valid: tanggal mulai melebihi tanggal akhir."
            )
        }
        val normalized = query.copy(
            expiryWarningDays = query.expiryWarningDays.coerceIn(1, 365),
            reorderCoverDays = query.reorderCoverDays.coerceIn(1, 180),
            reorderTargetDays = query.reorderTargetDays.coerceAtLeast(query.reorderCoverDays.coerceIn(1, 180)).coerceAtMost(365),
            topLimit = query.topLimit.coerceIn(5, 100),
            batchLimit = query.batchLimit.coerceIn(5, 200)
        )
        return repository.getAdvancedReport(session, normalized)
    }
}
