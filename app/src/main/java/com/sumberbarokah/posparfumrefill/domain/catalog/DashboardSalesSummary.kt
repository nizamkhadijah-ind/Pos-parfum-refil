package com.sumberbarokah.posparfumrefill.domain.catalog

import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val ID_CHART_LOCALE: Locale = Locale.Builder().setLanguage("id").setRegion("ID").build()
private val ID_CHART_DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", ID_CHART_LOCALE)

data class AromaSalesPerformance(
    val productKey: String,
    val aromaName: String,
    val totalQuantity: Int,
    val unitType: String,
    val totalNetSalesIdr: Long
)

data class RecentTransactionSummary(
    val transactionId: String,
    val transactionNumber: String,
    val grandTotalIdr: Long,
    val settledAtEpochMillis: Long,
    val status: String
)

data class DailySalesPoint(
    val dateEpochDay: Long,
    val dayShortLabel: String,
    val dateLabel: String,
    val totalSalesIdr: Long,
    val transactionCount: Int,
    val isToday: Boolean
)

data class InventoryStockStatusCounts(
    val activeItemCount: Int,
    val outOfStockItemCount: Int
)

/**
 * Ringkasan penjualan operasional untuk Beranda (sama untuk OWNER dan KASIR).
 * Tidak pernah memuat harga modal, HPP, atau laba.
 */
data class DashboardSalesSummary(
    val todaySalesTotalIdr: Long = 0L,
    val monthSalesTotalIdr: Long = 0L,
    val todayTransactionCount: Int = 0,
    val monthTransactionCount: Int = 0,
    val topSellingAroma: AromaSalesPerformance? = null,
    val leastSellingAroma: AromaSalesPerformance? = null,
    val aromaPerformanceList: List<AromaSalesPerformance> = emptyList(),
    val recentTransactions: List<RecentTransactionSummary> = emptyList(),
    val dailySalesLast7Days: List<DailySalesPoint> = emptyList(),
    val sevenDayTrendPercent: Int? = null,
    val stockStatusCounts: InventoryStockStatusCounts? = null
) {
    val hasSalesThisMonth: Boolean
        get() = monthTransactionCount > 0

    val hasSalesLast7Days: Boolean
        get() = dailySalesLast7Days.any { it.totalSalesIdr > 0L || it.transactionCount > 0 }
}

data class DashboardRawTransaction(
    val id: String,
    val transactionNumber: String,
    val grandTotalIdr: Long,
    val settledAtEpochMillis: Long,
    val status: String
)

data class DashboardRawSaleLine(
    val transactionId: String,
    val settledAtEpochMillis: Long,
    val productId: String?,
    val itemType: String,
    val itemNameSnapshot: String,
    val quantity: Int,
    val unitType: String,
    val netTotalIdr: Long
)

interface DashboardSalesReadRepository {
    suspend fun getSettledSalesSince(
        tenantId: TenantId,
        sinceEpochMillis: Long
    ): Pair<List<DashboardRawTransaction>, List<DashboardRawSaleLine>>

    suspend fun getInventoryStockStatusCounts(
        tenantId: TenantId
    ): InventoryStockStatusCounts? = null
}

class GetDashboardSalesSummaryUseCase(
    private val repository: DashboardSalesReadRepository,
    private val clockProvider: ClockProvider,
    private val zoneId: ZoneId = ZoneId.systemDefault()
) {
    suspend fun execute(session: SessionContext): DomainResult<DashboardSalesSummary> {
        val access = T05AccessPolicy.requireCatalogReadAccess(session)
        if (access is DomainResult.Failure) return access

        val nowMillis = clockProvider.nowEpochMillis()
        val nowZoned = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
        val todayDate = nowZoned.toLocalDate()
        val startOfTodayMillis = todayDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val startOfMonthMillis = todayDate.withDayOfMonth(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val startOf7DaysMillis = todayDate.minusDays(6).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val startOf14DaysMillis = todayDate.minusDays(13).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val querySinceMillis = minOf(startOfMonthMillis, startOf14DaysMillis)

        val (allTransactions, allLines) = repository.getSettledSalesSince(
            tenantId = session.tenantId,
            sinceEpochMillis = querySinceMillis
        )
        val stockStatusCounts = repository.getInventoryStockStatusCounts(session.tenantId)

        val monthTransactions = allTransactions.filter { it.settledAtEpochMillis >= startOfMonthMillis }
        val monthLines = allLines.filter { it.settledAtEpochMillis >= startOfMonthMillis }
        val todayTransactions = monthTransactions.filter { it.settledAtEpochMillis >= startOfTodayMillis }
        val todayTotal = todayTransactions.sumOf { it.grandTotalIdr }
        val monthTotal = monthTransactions.sumOf { it.grandTotalIdr }

        val transactionsByLocalDate = allTransactions
            .filter { it.settledAtEpochMillis >= startOf7DaysMillis }
            .groupBy { tx ->
                Instant.ofEpochMilli(tx.settledAtEpochMillis).atZone(zoneId).toLocalDate()
            }

        val dailySalesLast7Days = (6L downTo 0L).map { daysAgo ->
            val date = todayDate.minusDays(daysAgo)
            val dayTxs = transactionsByLocalDate[date].orEmpty()
            DailySalesPoint(
                dateEpochDay = date.toEpochDay(),
                dayShortLabel = shortIndonesianDay(date.dayOfWeek),
                dateLabel = date.format(ID_CHART_DATE_FORMAT),
                totalSalesIdr = dayTxs.sumOf { it.grandTotalIdr },
                transactionCount = dayTxs.size,
                isToday = date == todayDate
            )
        }

        val current7DaysTotal = dailySalesLast7Days.sumOf { it.totalSalesIdr }
        val previous7DaysTotal = allTransactions
            .filter { tx ->
                tx.settledAtEpochMillis >= startOf14DaysMillis && tx.settledAtEpochMillis < startOf7DaysMillis
            }
            .sumOf { it.grandTotalIdr }
        val sevenDayTrendPercent = if (previous7DaysTotal > 0L) {
            (((current7DaysTotal - previous7DaysTotal) * 100.0) / previous7DaysTotal.toDouble()).roundToInt()
        } else {
            null
        }

        val aromaLines = monthLines.filter { line ->
            val type = line.itemType.uppercase()
            type.contains("FRAGRANCE") || type.contains("REFILL") || type.contains("SEED")
        }

        val aggregatedAromas = aromaLines
            .groupBy { line -> line.productId ?: line.itemNameSnapshot.lowercase() }
            .map { (key, groupedLines) ->
                val latest = groupedLines.maxBy { it.settledAtEpochMillis }
                AromaSalesPerformance(
                    productKey = key,
                    aromaName = latest.itemNameSnapshot,
                    totalQuantity = groupedLines.sumOf { it.quantity },
                    unitType = latest.unitType,
                    totalNetSalesIdr = groupedLines.sumOf { it.netTotalIdr }
                )
            }
            .sortedWith(
                compareByDescending<AromaSalesPerformance> { it.totalQuantity }
                    .thenByDescending { it.totalNetSalesIdr }
                    .thenBy { it.aromaName }
            )

        val topAroma = aggregatedAromas.firstOrNull()
        val leastAroma = if (aggregatedAromas.size >= 2) {
            aggregatedAromas.lastOrNull()
        } else {
            null
        }

        val recent = monthTransactions
            .sortedByDescending { it.settledAtEpochMillis }
            .take(5)
            .map { tx ->
                RecentTransactionSummary(
                    transactionId = tx.id,
                    transactionNumber = tx.transactionNumber,
                    grandTotalIdr = tx.grandTotalIdr,
                    settledAtEpochMillis = tx.settledAtEpochMillis,
                    status = tx.status
                )
            }

        return DomainResult.Success(
            DashboardSalesSummary(
                todaySalesTotalIdr = todayTotal,
                monthSalesTotalIdr = monthTotal,
                todayTransactionCount = todayTransactions.size,
                monthTransactionCount = monthTransactions.size,
                topSellingAroma = topAroma,
                leastSellingAroma = leastAroma,
                aromaPerformanceList = aggregatedAromas.take(5),
                recentTransactions = recent,
                dailySalesLast7Days = dailySalesLast7Days,
                sevenDayTrendPercent = sevenDayTrendPercent,
                stockStatusCounts = stockStatusCounts
            )
        )
    }

    private fun shortIndonesianDay(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
        DayOfWeek.MONDAY -> "Sen"
        DayOfWeek.TUESDAY -> "Sel"
        DayOfWeek.WEDNESDAY -> "Rab"
        DayOfWeek.THURSDAY -> "Kam"
        DayOfWeek.FRIDAY -> "Jum"
        DayOfWeek.SATURDAY -> "Sab"
        DayOfWeek.SUNDAY -> "Min"
    }
}
