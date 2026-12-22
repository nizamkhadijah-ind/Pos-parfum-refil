package com.sumberbarokah.posparfumrefill.domain.report

import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import java.math.BigInteger
import java.text.NumberFormat
import java.util.Locale

data class BasicReportRawInputs(
    val grossSalesAmounts: List<Long>,
    val discountTotalAmounts: List<Long>,
    val refundTotalAmounts: List<Long>,
    val fifoCogsAllocationAmounts: List<Long>,
    val refundRestockCogsOffsetAmounts: List<Long>,
    val appliedConsumedCogsDeltaAmounts: List<Long>,
    val operationalExpenseCashAmounts: List<Long>,
    val otherOperationalOutAmounts: List<Long>,
    val ownerWithdrawalAmounts: List<Long>,
    val inventoryRemainingAcquisitionCostAmounts: List<Long>,
    val appliedRemainingInventoryValueDeltaAmounts: List<Long>,
    val appliedPurchaseCorrectionCount: Int,
    val stockAdjustmentOutCostAmounts: List<Long>,
    val settledTransactionCount: Int,
    val refundCount: Int,
    val activeInventoryItemCount: Int,
    val zoneId: String,
    val startEpochMillis: Long,
    val endEpochMillis: Long,
    val generatedAtEpochMillis: Long
)

/**
 * Kalkulator deterministik laporan keuangan dasar (T14, PRD 5.2.C).
 * Seluruh penjumlahan memakai [BigInteger] dan konversi aman tanpa Float/Double.
 */
object BasicReportCalculator {

    private val ID_LOCALE: Locale = Locale.Builder().setLanguage("id").setRegion("ID").build()

    fun computeFinancialReport(inputs: BasicReportRawInputs): BasicFinancialReport {
        val grossSalesBig = sumBigInt(inputs.grossSalesAmounts).max(BigInteger.ZERO)
        val discountBig = sumBigInt(inputs.discountTotalAmounts).max(BigInteger.ZERO)
        val refundBig = sumBigInt(inputs.refundTotalAmounts).max(BigInteger.ZERO)

        val netSalesBig = grossSalesBig
            .subtract(discountBig)
            .subtract(refundBig)

        val fifoCogsBaseBig = sumBigInt(inputs.fifoCogsAllocationAmounts).max(BigInteger.ZERO)
        val refundRestockOffsetBig = sumBigInt(inputs.refundRestockCogsOffsetAmounts).max(BigInteger.ZERO)
        val consumedCogsDeltaBig = sumBigInt(inputs.appliedConsumedCogsDeltaAmounts)

        val totalHppBig = fifoCogsBaseBig
            .subtract(refundRestockOffsetBig)
            .add(consumedCogsDeltaBig)
            .max(BigInteger.ZERO)

        val grossProfitBig = netSalesBig.subtract(totalHppBig)

        val opexCashBig = sumBigInt(inputs.operationalExpenseCashAmounts).max(BigInteger.ZERO)
        val otherOutBig = sumBigInt(inputs.otherOperationalOutAmounts).max(BigInteger.ZERO)
        val totalOpexBig = opexCashBig.add(otherOutBig)

        val operatingProfitBig = grossProfitBig.subtract(totalOpexBig)

        val ownerWithdrawalsBig = sumBigInt(inputs.ownerWithdrawalAmounts).max(BigInteger.ZERO)
        val inventoryValueBig = sumBigInt(inputs.inventoryRemainingAcquisitionCostAmounts).max(BigInteger.ZERO)
        val appliedRemDeltaBig = sumBigInt(inputs.appliedRemainingInventoryValueDeltaAmounts)
        val stockAdjustmentOutBig = sumBigInt(inputs.stockAdjustmentOutCostAmounts).max(BigInteger.ZERO)

        val isEmptyPeriod = inputs.settledTransactionCount == 0 &&
            inputs.refundCount == 0 &&
            totalOpexBig == BigInteger.ZERO &&
            ownerWithdrawalsBig == BigInteger.ZERO &&
            inputs.appliedPurchaseCorrectionCount == 0 &&
            stockAdjustmentOutBig == BigInteger.ZERO

        return BasicFinancialReport(
            grossSales = Rupiah(toExactLong(grossSalesBig)),
            discountTotal = Rupiah(toExactLong(discountBig)),
            refundTotal = Rupiah(toExactLong(refundBig)),
            netSalesIdr = toExactLong(netSalesBig),
            fifoCogsBase = Rupiah(toExactLong(fifoCogsBaseBig)),
            refundRestockCogsOffset = Rupiah(toExactLong(refundRestockOffsetBig)),
            consumedCogsDeltaAdjustmentIdr = toExactLong(consumedCogsDeltaBig),
            totalHpp = Rupiah(toExactLong(totalHppBig)),
            grossProfitIdr = toExactLong(grossProfitBig),
            operationalExpenseCash = Rupiah(toExactLong(opexCashBig)),
            otherOperationalOut = Rupiah(toExactLong(otherOutBig)),
            operationalExpenses = Rupiah(toExactLong(totalOpexBig)),
            operatingProfitIdr = toExactLong(operatingProfitBig),
            ownerWithdrawals = Rupiah(toExactLong(ownerWithdrawalsBig)),
            inventoryValue = Rupiah(toExactLong(inventoryValueBig)),
            appliedRemainingInventoryValueDeltaInPeriodIdr = toExactLong(appliedRemDeltaBig),
            appliedPurchaseCorrectionCount = inputs.appliedPurchaseCorrectionCount,
            stockAdjustmentOutCostInPeriod = Rupiah(toExactLong(stockAdjustmentOutBig)),
            settledTransactionCount = inputs.settledTransactionCount,
            refundCount = inputs.refundCount,
            activeInventoryItemCount = inputs.activeInventoryItemCount,
            isEmptyPeriod = isEmptyPeriod,
            zoneId = inputs.zoneId,
            startEpochMillis = inputs.startEpochMillis,
            endEpochMillis = inputs.endEpochMillis,
            generatedAtEpochMillis = inputs.generatedAtEpochMillis,
            inventoryValuationNote = "Nilai persediaan dihitung dari sisa biaya perolehan seluruh batch aktif saat ini (FIFO, sudah mencakup koreksi pembelian APPLIED)."
        )
    }

    fun formatRupiah(value: Rupiah): String = formatSignedRupiahIdr(value.amount)

    fun formatSignedRupiahIdr(amountIdr: Long): String {
        val formatter = NumberFormat.getIntegerInstance(ID_LOCALE)
        return if (amountIdr < 0L) {
            val absStr = if (amountIdr == Long.MIN_VALUE) {
                BigInteger.valueOf(amountIdr).abs().toString()
            } else {
                formatter.format(-amountIdr)
            }
            "-Rp $absStr"
        } else {
            "Rp ${formatter.format(amountIdr)}"
        }
    }

    private fun sumBigInt(values: List<Long>): BigInteger {
        var acc = BigInteger.ZERO
        for (value in values) {
            acc = acc.add(BigInteger.valueOf(value))
        }
        return acc
    }

    private fun toExactLong(value: BigInteger): Long = value.longValueExact()
}
