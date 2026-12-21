package com.sumberbarokah.posparfumrefill.domain.catalog

import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import java.time.Instant
import java.time.ZoneId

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
    val recentTransactions: List<RecentTransactionSummary> = emptyList()
) {
    val hasSalesThisMonth: Boolean
        get() = monthTransactionCount > 0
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
        val startOfTodayMillis = nowZoned.toLocalDate().atStartOfDay(zoneId).toInstant().toEpochMilli()
        val startOfMonthMillis = nowZoned.toLocalDate().withDayOfMonth(1).atStartOfDay(zoneId).toInstant().toEpochMilli()

        val (transactions, lines) = repository.getSettledSalesSince(
            tenantId = session.tenantId,
            sinceEpochMillis = startOfMonthMillis
        )

        val todayTransactions = transactions.filter { it.settledAtEpochMillis >= startOfTodayMillis }
        val todayTotal = todayTransactions.sumOf { it.grandTotalIdr }
        val monthTotal = transactions.sumOf { it.grandTotalIdr }

        val aromaLines = lines.filter { line ->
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

        val recent = transactions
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
                monthTransactionCount = transactions.size,
                topSellingAroma = topAroma,
                leastSellingAroma = leastAroma,
                aromaPerformanceList = aggregatedAromas.take(5),
                recentTransactions = recent
            )
        )
    }
}
