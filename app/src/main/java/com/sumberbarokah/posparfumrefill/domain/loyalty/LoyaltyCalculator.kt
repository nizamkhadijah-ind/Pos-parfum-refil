package com.sumberbarokah.posparfumrefill.domain.loyalty

import java.math.BigInteger

/**
 * Kalkulator integer deterministik untuk poin loyalitas dan program BISI.
 * Seluruh operasi menggunakan Long / BigInteger (bebas Float/Double).
 */
object LoyaltyCalculator {

    private const val MILLIS_PER_DAY = 86_400_000L

    /**
     * Poin dihitung dari nilai bersih transaksi SETELAH diskon (`grandTotal`),
     * hanya untuk pelanggan terdaftar dan ketika fitur poin diaktifkan OWNER.
     */
    fun calculateEarnedPoints(
        config: LoyaltyConfigRecord,
        netGrandTotalRupiah: Long,
        hasRegisteredCustomer: Boolean
    ): Long {
        if (!hasRegisteredCustomer) return 0L
        if (!config.pointsEnabled) return 0L
        if (config.earnSpendUnitRupiah <= 0L || config.pointsPerSpendUnit <= 0L) return 0L
        if (netGrandTotalRupiah <= 0L) return 0L

        return BigInteger.valueOf(netGrandTotalRupiah)
            .multiply(BigInteger.valueOf(config.pointsPerSpendUnit))
            .divide(BigInteger.valueOf(config.earnSpendUnitRupiah))
            .toLong()
            .coerceAtLeast(0L)
    }

    /**
     * Hitung poin yang harus dibalik saat refund (penuh maupun sebagian).
     * - Full refund: membalik seluruh sisa poin yang belum dibalik.
     * - Partial refund: proporsional kumulatif memakai pembagian exact BigInteger.
     */
    fun calculatePointReversalForRefund(
        originalEarnedPoints: Long,
        alreadyReversedPoints: Long,
        transactionGrandTotalRupiah: Long,
        cumulativeRefundedRupiah: Long,
        isFullRefund: Boolean
    ): Long {
        if (originalEarnedPoints <= 0L) return 0L
        val remaining = (originalEarnedPoints - alreadyReversedPoints.coerceAtLeast(0L)).coerceAtLeast(0L)
        if (remaining == 0L) return 0L

        if (isFullRefund || transactionGrandTotalRupiah <= 0L || cumulativeRefundedRupiah >= transactionGrandTotalRupiah) {
            return remaining
        }
        if (cumulativeRefundedRupiah <= 0L) return 0L

        val targetTotalReversed = BigInteger.valueOf(originalEarnedPoints)
            .multiply(BigInteger.valueOf(cumulativeRefundedRupiah))
            .divide(BigInteger.valueOf(transactionGrandTotalRupiah))
            .toLong()
            .coerceIn(0L, originalEarnedPoints)

        return (targetTotalReversed - alreadyReversedPoints.coerceAtLeast(0L))
            .coerceIn(0L, remaining)
    }

    /**
     * 1 transaksi settled dengan minimal 1 baris REFILL = 1 kunjungan BISI untuk member terdaftar.
     * Pelanggan Umum tidak pernah dicatat dalam program BISI.
     */
    fun isQualifyingBisiTransaction(
        hasRegisteredCustomer: Boolean,
        config: LoyaltyConfigRecord,
        hasAtLeastOneRefillLine: Boolean
    ): Boolean {
        return hasRegisteredCustomer && config.bisiEnabled && hasAtLeastOneRefillLine
    }

    /**
     * Menghitung berapa reward BISI baru yang berhak diberikan setelah kunjungan baru aktif.
     * Menjamin maksimal 1 reward per siklus `bisiRequiredVisits`.
     */
    fun calculateBisiRewardsToEarn(
        requiredVisits: Int,
        activeVisitsAfterInsert: Int,
        netEarnedRewardsAlready: Long
    ): Long {
        if (requiredVisits <= 0 || activeVisitsAfterInsert <= 0) return 0L
        val entitledTotal = (activeVisitsAfterInsert / requiredVisits).toLong()
        return (entitledTotal - netEarnedRewardsAlready).coerceAtLeast(0L)
    }

    /**
     * Menghitung berapa reward BISI yang harus dibalik saat refund penuh menurunkan kunjungan aktif
     * di bawah ambang siklus yang telah dicapai (`netEarnedRewards * requiredVisits`).
     */
    fun calculateBisiRewardsToReverse(
        requiredVisits: Int,
        activeVisitsAfterReversal: Int,
        netEarnedRewardsBefore: Long
    ): Long {
        if (requiredVisits <= 0 || netEarnedRewardsBefore <= 0L) return 0L
        val entitledAfter = (activeVisitsAfterReversal.coerceAtLeast(0) / requiredVisits).toLong()
        return (netEarnedRewardsBefore - entitledAfter).coerceAtLeast(0L)
    }

    /**
     * Progres siklus berjalan (0..requiredVisits-1, atau requiredVisits bila tepat menyelesaikan siklus
     * dan belum ada kunjungan berikutnya).
     */
    fun computeCycleProgress(activeVisits: Int, requiredVisits: Int): Int {
        if (requiredVisits <= 0 || activeVisits <= 0) return 0
        return activeVisits % requiredVisits
    }

    /**
     * Default PRD: `pointExpiryDays == null` -> `null` (tidak kedaluwarsa).
     */
    fun computeExpiryEpochMillis(
        config: LoyaltyConfigRecord,
        occurredAtEpochMillis: Long
    ): Long? {
        val days = config.pointExpiryDays ?: return null
        if (days <= 0) return null
        return occurredAtEpochMillis + (days.toLong() * MILLIS_PER_DAY)
    }

    /**
     * BISI hanya dapat ditukar jika OWNER sudah mengonfigurasi batas maksimal ml gratis (`> 0`).
     */
    fun isBisiLimitConfigured(config: LoyaltyConfigRecord): Boolean {
        val limit = config.bisiMaxFreeRefillMl ?: return false
        return limit > 0
    }

    /**
     * Membagi volume refill menjadi porsi gratis BISI (`<= maxFreeRefillMl`) dan
     * kelebihan berbayar (`excessMl = totalFillMl - freeMl`) secara deterministik integer.
     */
    fun allocateBisiRefill(
        totalFillMl: Int,
        maxFreeRefillMl: Int,
        unitPricePerMlRupiah: Long
    ): BisiRefillAllocation {
        val safeTotal = totalFillMl.coerceAtLeast(0)
        val safeMax = maxFreeRefillMl.coerceAtLeast(0)
        val safeUnit = unitPricePerMlRupiah.coerceAtLeast(0L)
        val freeMl = minOf(safeTotal, safeMax)
        val excessMl = (safeTotal - freeMl).coerceAtLeast(0)
        val freeValue = Math.multiplyExact(safeUnit, freeMl.toLong())
        val excessSubtotal = Math.multiplyExact(safeUnit, excessMl.toLong())
        return BisiRefillAllocation(
            totalRefillMl = safeTotal,
            maxFreeRefillMl = safeMax,
            freeRefillMl = freeMl,
            paidExcessMl = excessMl,
            freeValueRupiah = freeValue,
            paidExcessSubtotalRupiah = excessSubtotal
        )
    }
}

data class BisiRefillAllocation(
    val totalRefillMl: Int,
    val maxFreeRefillMl: Int,
    val freeRefillMl: Int,
    val paidExcessMl: Int,
    val freeValueRupiah: Long,
    val paidExcessSubtotalRupiah: Long
)
