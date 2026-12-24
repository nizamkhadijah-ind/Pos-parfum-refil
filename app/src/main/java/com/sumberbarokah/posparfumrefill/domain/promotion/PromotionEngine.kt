package com.sumberbarokah.posparfumrefill.domain.promotion

import com.sumberbarokah.posparfumrefill.domain.discount.ApplicableDiscountEvaluation
import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import java.math.BigInteger

/**
 * Mesin evaluasi promosi deterministik T17 (murni domain, tanpa I/O, tanpa Float/Double).
 *
 * Aturan utama:
 * - Default NON_STACKABLE: pilih 1 manfaat terbaik untuk pelanggan (tie-break: priority DESC, id ASC).
 * - STACKABLE hanya diterapkan jika OWNER secara eksplisit mengatur `stackingPolicy = STACKABLE`.
 * - Diskon tidak pernah melebihi subtotal yang memenuhi syarat maupun membuat total transaksi negatif.
 * - Alokasi diskon per baris menggunakan Largest Remainder Method agar jumlah tepat sama.
 * - Tidak pernah double-discount terhadap diskon T08 ketika kebijakan non-stackable.
 */
object PromotionEngine {

    private val HUNDRED = BigInteger.valueOf(100L)

    fun evaluateAndSelect(
        expectedTenantId: TenantId,
        candidateRules: List<PromotionRuleRecord>,
        totalUsageByRuleId: Map<String, Int>,
        customerUsageByRuleId: Map<String, Int>,
        cartLines: List<PromotionCartLineInput>,
        customerId: String?,
        nowEpochMillis: Long,
        selectedT08Discount: ApplicableDiscountEvaluation? = null
    ): PromotionSelectionResult {
        val grossTotal = cartLines.fold(0L) { acc, line ->
            safeAdd(acc, line.lineSubtotalRupiah.coerceAtLeast(0L))
        }
        if (cartLines.isEmpty() || grossTotal <= 0L) {
            return PromotionSelectionResult(
                useSelectedT08Discount = false,
                appliedPromotions = emptyList(),
                totalDiscountRupiah = 0L,
                lineAllocations = emptyMap()
            )
        }

        val eligibleNonStackable = mutableListOf<AppliedPromotionEvaluation>()
        val eligibleStackable = mutableListOf<PromotionRuleRecord>()

        val sortedRules = candidateRules
            .filter { it.tenantId == expectedTenantId }
            .sortedWith(compareByDescending<PromotionRuleRecord> { it.priority }.thenBy { it.id })

        for (rule in sortedRules) {
            if (!isRuleEligible(
                    rule = rule,
                    totalUsage = totalUsageByRuleId[rule.id] ?: 0,
                    customerUsage = customerUsageByRuleId[rule.id] ?: 0,
                    cartLines = cartLines,
                    grossTotal = grossTotal,
                    customerId = customerId,
                    nowEpochMillis = nowEpochMillis
                )
            ) {
                continue
            }

            if (rule.stackingPolicy == StackingPolicy.STACKABLE) {
                eligibleStackable += rule
            } else {
                val evaluated = evaluateSingleRule(rule, cartLines, grossTotal, customerId)
                if (evaluated != null) {
                    eligibleNonStackable += evaluated
                }
            }
        }

        // Pilih 1 kandidat NON_STACKABLE terbaik antara aturan T17 dan diskon T08 (jika dipilih).
        val bestT17NonStackable = eligibleNonStackable.maxWithOrNull(
            compareBy<AppliedPromotionEvaluation> { it.benefitScoreRupiah }
                .thenBy { it.rule.priority }
                .thenByDescending { it.rule.id } // id ASC menang pada tie-break
        )

        val t08Score = selectedT08Discount?.actualDiscount?.amount?.coerceIn(0L, grossTotal) ?: -1L
        val useT08: Boolean
        val selectedNonStackable: AppliedPromotionEvaluation?

        if (selectedT08Discount != null && bestT17NonStackable != null) {
            // Hindari double-discount: pilih yang memberi manfaat terbaik. Jika seri, pertahankan T08 eksplisit.
            if (bestT17NonStackable.benefitScoreRupiah > t08Score) {
                useT08 = false
                selectedNonStackable = bestT17NonStackable
            } else {
                useT08 = true
                selectedNonStackable = null
            }
        } else if (selectedT08Discount != null) {
            useT08 = true
            selectedNonStackable = null
        } else {
            useT08 = false
            selectedNonStackable = bestT17NonStackable
        }

        val combinedAllocations = linkedMapOf<String, Long>()
        var remainingGross = grossTotal
        val appliedPromotions = mutableListOf<AppliedPromotionEvaluation>()

        if (useT08 && selectedT08Discount != null) {
            for (alloc in selectedT08Discount.lineAllocations) {
                val lineAmount = alloc.allocatedDiscount.amount.coerceAtLeast(0L)
                if (lineAmount > 0L) {
                    combinedAllocations[alloc.cartLineId] =
                        safeAdd(combinedAllocations[alloc.cartLineId] ?: 0L, lineAmount)
                }
            }
            remainingGross = (remainingGross - selectedT08Discount.actualDiscount.amount).coerceAtLeast(0L)
        } else if (selectedNonStackable != null) {
            appliedPromotions += selectedNonStackable
            for ((lineId, allocAmount) in selectedNonStackable.lineAllocations) {
                if (allocAmount > 0L) {
                    combinedAllocations[lineId] = safeAdd(combinedAllocations[lineId] ?: 0L, allocAmount)
                }
            }
            remainingGross = (remainingGross - selectedNonStackable.actualDiscountRupiah).coerceAtLeast(0L)
        }

        // Terapkan promosi STACKABLE hanya jika OWNER mengonfigurasi eksplisit, pada sisa subtotal baris.
        for (stackRule in eligibleStackable) {
            val remainingLines = cartLines.map { line ->
                val alreadyDiscounted = combinedAllocations[line.cartLineId] ?: 0L
                val remainingLine = (line.lineSubtotalRupiah - alreadyDiscounted).coerceAtLeast(0L)
                line.copy(lineSubtotalRupiah = remainingLine)
            }
            val eval = evaluateSingleRule(stackRule, remainingLines, remainingGross, customerId) ?: continue
            appliedPromotions += eval
            for ((lineId, allocAmount) in eval.lineAllocations) {
                if (allocAmount > 0L) {
                    combinedAllocations[lineId] = safeAdd(combinedAllocations[lineId] ?: 0L, allocAmount)
                }
            }
            remainingGross = (remainingGross - eval.actualDiscountRupiah).coerceAtLeast(0L)
        }

        val totalDiscount = (grossTotal - remainingGross).coerceIn(0L, grossTotal)
        val grantedBonusItems = appliedPromotions.mapNotNull { it.grantedBonusItem }
        val totalBonusPoints = appliedPromotions.fold(0L) { acc, eval ->
            safeAdd(acc, eval.rewardPointsBonus.coerceAtLeast(0L))
        }
        return PromotionSelectionResult(
            useSelectedT08Discount = useT08,
            appliedPromotions = appliedPromotions,
            totalDiscountRupiah = totalDiscount,
            lineAllocations = combinedAllocations,
            grantedBonusItems = grantedBonusItems,
            totalBonusPoints = totalBonusPoints
        )
    }

    private fun isRuleEligible(
        rule: PromotionRuleRecord,
        totalUsage: Int,
        customerUsage: Int,
        cartLines: List<PromotionCartLineInput>,
        grossTotal: Long,
        customerId: String?,
        nowEpochMillis: Long
    ): Boolean {
        if (!rule.isActive) return false
        if (nowEpochMillis < rule.startsAtEpochMillis) return false
        if (rule.endsAtEpochMillis != null && nowEpochMillis > rule.endsAtEpochMillis) return false
        if (rule.quota != null && totalUsage >= rule.quota) return false

        val cond = rule.conditions
        if (cond.registeredCustomerOnly && customerId.isNullOrBlank()) return false
        if (cond.maxUsagePerCustomer != null) {
            if (customerId.isNullOrBlank()) return false
            if (customerUsage >= cond.maxUsagePerCustomer) return false
        }

        if (grossTotal < cond.minSubtotalRupiah.coerceAtLeast(0L)) return false

        val totalQty = cartLines.sumOf { it.quantity.coerceAtLeast(0) }
        if (totalQty < cond.minTotalQty.coerceAtLeast(0)) return false

        val totalRefillMl = cartLines
            .filter { it.itemType == SaleItemType.REFILL }
            .sumOf { (it.actualFillMl ?: 0).coerceAtLeast(0) }
        if (totalRefillMl < cond.minRefillMl.coerceAtLeast(0)) return false

        val cartProductIds = cartLines.map { it.productId }.toSet()
        if (cond.targetProductIds.isNotEmpty() && cond.targetProductIds.none { it in cartProductIds }) {
            return false
        }
        if (cond.bundleProductIds.isNotEmpty() && !cond.bundleProductIds.all { it in cartProductIds }) {
            return false
        }

        return true
    }

    private fun evaluateSingleRule(
        rule: PromotionRuleRecord,
        cartLines: List<PromotionCartLineInput>,
        maxAllowedDiscount: Long,
        customerId: String?
    ): AppliedPromotionEvaluation? {
        val cond = rule.conditions
        val benefit = rule.benefit
        val eligibleLines = if (cond.targetProductIds.isNotEmpty()) {
            val targetSet = cond.targetProductIds.toSet()
            cartLines.filter { it.productId in targetSet }
        } else if (cond.bundleProductIds.isNotEmpty()) {
            val bundleSet = cond.bundleProductIds.toSet()
            cartLines.filter { it.productId in bundleSet }
        } else {
            cartLines
        }
        val eligibleSubtotal = eligibleLines.fold(0L) { acc, l ->
            safeAdd(acc, l.lineSubtotalRupiah.coerceAtLeast(0L))
        }
        val discountCap = minOf(eligibleSubtotal, maxAllowedDiscount.coerceAtLeast(0L))

        var freeRefillLineAllocations: Map<String, Long>? = null
        val rawDiscount = when (rule.promotionType) {
            PromotionType.FIXED_DISCOUNT,
            PromotionType.BUNDLING,
            PromotionType.PRODUCT_DISCOUNT -> {
                val fixed = benefit.fixedAmountRupiah.coerceAtLeast(0L)
                if (fixed > 0L) {
                    fixed
                } else if (benefit.percentagePoints > 0) {
                    computePercentageDiscount(eligibleSubtotal, benefit.percentagePoints)
                } else {
                    0L
                }
            }

            PromotionType.PERCENTAGE_DISCOUNT -> {
                computePercentageDiscount(eligibleSubtotal, benefit.percentagePoints)
            }

            PromotionType.FREE_REFILL -> {
                when {
                    benefit.fixedAmountRupiah > 0L -> benefit.fixedAmountRupiah
                    benefit.percentagePoints > 0 ->
                        computePercentageDiscount(eligibleSubtotal, benefit.percentagePoints)
                    benefit.bonusQuantityMl > 0 && benefit.bonusProductId.isNullOrBlank() -> {
                        val targetRefillLine = eligibleLines
                            .filter {
                                it.itemType == SaleItemType.REFILL &&
                                    (it.actualFillMl ?: 0) > 0 &&
                                    it.lineSubtotalRupiah > 0L
                            }
                            .sortedWith(compareBy<PromotionCartLineInput> { it.lineOrder }.thenBy { it.cartLineId })
                            .firstOrNull()
                        if (targetRefillLine != null) {
                            val lineFillMl = targetRefillLine.actualFillMl ?: 0
                            val freeMl = minOf(benefit.bonusQuantityMl, lineFillMl)
                            val freeAmount = BigInteger.valueOf(targetRefillLine.lineSubtotalRupiah)
                                .multiply(BigInteger.valueOf(freeMl.toLong()))
                                .divide(BigInteger.valueOf(lineFillMl.toLong()))
                                .toLong()
                                .coerceAtMost(minOf(targetRefillLine.lineSubtotalRupiah, discountCap))
                            if (freeAmount > 0L) {
                                freeRefillLineAllocations = mapOf(targetRefillLine.cartLineId to freeAmount)
                            }
                            freeAmount
                        } else {
                            0L
                        }
                    }
                    else -> 0L
                }
            }

            PromotionType.BONUS_FRAGRANCE,
            PromotionType.MIN_PURCHASE_GIFT,
            PromotionType.LOYALTY_REWARD -> {
                if (benefit.fixedAmountRupiah > 0L) {
                    benefit.fixedAmountRupiah
                } else if (benefit.percentagePoints > 0) {
                    computePercentageDiscount(eligibleSubtotal, benefit.percentagePoints)
                } else {
                    0L
                }
            }
        }

        val cappedByRule = benefit.maxDiscountRupiah
            ?.coerceAtLeast(0L)
            ?.let { minOf(rawDiscount, it) }
            ?: rawDiscount
        val actualDiscount = minOf(cappedByRule, discountCap).coerceAtLeast(0L)

        val grantedBonusItem = if (
            !benefit.bonusProductId.isNullOrBlank() &&
            (benefit.bonusQuantityMl > 0 || benefit.bonusQuantityUnits > 0)
        ) {
            GrantedBonusItemSpec(
                productId = benefit.bonusProductId.trim(),
                quantityMl = benefit.bonusQuantityMl.coerceAtLeast(0),
                quantityUnits = benefit.bonusQuantityUnits.coerceAtLeast(0),
                label = benefit.bonusLabel
            )
        } else {
            null
        }
        val effectiveBonusPoints = if (!customerId.isNullOrBlank() && benefit.rewardPointsBonus > 0L) {
            benefit.rewardPointsBonus
        } else {
            0L
        }

        // Promosi WAJIB memiliki dampak nyata: diskon moneter, item bonus berstok, atau bonus poin member.
        if (actualDiscount <= 0L && grantedBonusItem == null && effectiveBonusPoints <= 0L) {
            return null
        }

        val nonCashValue = safeAdd(
            if (grantedBonusItem != null) benefit.giftValueEstimateRupiah.coerceAtLeast(1L) else 0L,
            effectiveBonusPoints
        )
        val benefitScore = safeAdd(actualDiscount, nonCashValue)

        val allocations = when {
            actualDiscount <= 0L -> emptyMap()
            freeRefillLineAllocations != null -> {
                val (lineId, planned) = freeRefillLineAllocations!!.entries.single()
                if (planned == actualDiscount) {
                    freeRefillLineAllocations!!
                } else {
                    mapOf(lineId to minOf(planned, actualDiscount))
                }
            }
            else -> allocateLargestRemainder(eligibleLines, actualDiscount)
        }

        val rewardRef = buildRewardReference(rule)
        return AppliedPromotionEvaluation(
            rule = rule,
            actualDiscountRupiah = actualDiscount,
            benefitScoreRupiah = benefitScore,
            conditionsSnapshotJson = PromotionJsonCodec.encodeConditions(cond),
            benefitSnapshotJson = PromotionJsonCodec.encodeBenefit(benefit),
            rewardReference = rewardRef,
            lineAllocations = allocations,
            grantedBonusItem = grantedBonusItem,
            rewardPointsBonus = effectiveBonusPoints
        )
    }

    private fun buildRewardReference(rule: PromotionRuleRecord): String? {
        val b = rule.benefit
        return when {
            !b.bonusLabel.isNullOrBlank() -> b.bonusLabel.trim()
            b.bonusQuantityMl > 0 -> "Bonus ${b.bonusQuantityMl} ml"
            b.bonusQuantityUnits > 0 -> "Bonus ${b.bonusQuantityUnits} pcs"
            b.rewardPointsBonus > 0L -> "Bonus ${b.rewardPointsBonus} poin"
            else -> null
        }
    }

    private fun computePercentageDiscount(baseAmount: Long, percentagePoints: Int): Long {
        if (baseAmount <= 0L || percentagePoints <= 0) return 0L
        val pct = percentagePoints.coerceAtMost(100)
        return BigInteger.valueOf(baseAmount)
            .multiply(BigInteger.valueOf(pct.toLong()))
            .divide(HUNDRED)
            .toLong()
    }

    /**
     * Membagi total diskon ke baris yang memenuhi syarat menggunakan Largest Remainder Method
     * sehingga SUM(allocations) == totalDiscount tepat tanpa pembulatan float.
     */
    internal fun allocateLargestRemainder(
        eligibleLines: List<PromotionCartLineInput>,
        totalDiscount: Long
    ): Map<String, Long> {
        if (totalDiscount <= 0L || eligibleLines.isEmpty()) return emptyMap()
        val positiveLines = eligibleLines
            .filter { it.lineSubtotalRupiah > 0L }
            .sortedWith(compareBy<PromotionCartLineInput> { it.lineOrder }.thenBy { it.cartLineId })
        if (positiveLines.isEmpty()) return emptyMap()

        val eligibleSum = positiveLines.fold(BigInteger.ZERO) { acc, line ->
            acc.add(BigInteger.valueOf(line.lineSubtotalRupiah))
        }
        val target = BigInteger.valueOf(totalDiscount)

        data class RemainderEntry(
            val lineId: String,
            val lineOrder: Int,
            val base: Long,
            val remainder: BigInteger,
            val capacity: Long
        )

        val entries = positiveLines.map { line ->
            val numerator = target.multiply(BigInteger.valueOf(line.lineSubtotalRupiah))
            val quotient = numerator.divide(eligibleSum).toLong()
            val remainder = numerator.remainder(eligibleSum)
            RemainderEntry(
                lineId = line.cartLineId,
                lineOrder = line.lineOrder,
                base = quotient.coerceAtMost(line.lineSubtotalRupiah),
                remainder = remainder,
                capacity = line.lineSubtotalRupiah
            )
        }.toMutableList()

        var assigned = entries.sumOf { it.base }
        var leftover = (totalDiscount - assigned).coerceAtLeast(0L)

        val order = entries.indices.sortedWith(
            compareByDescending<Int> { entries[it].remainder }
                .thenBy { entries[it].lineOrder }
                .thenBy { entries[it].lineId }
        )

        var idx = 0
        while (leftover > 0L && order.isNotEmpty()) {
            val entryIdx = order[idx % order.size]
            val e = entries[entryIdx]
            if (e.base < e.capacity) {
                entries[entryIdx] = e.copy(base = e.base + 1L)
                leftover -= 1L
                assigned += 1L
            }
            idx += 1
            if (idx > order.size * 2 && leftover > 0L) break
        }

        return entries
            .filter { it.base > 0L }
            .associate { it.lineId to it.base }
    }

    private fun safeAdd(a: Long, b: Long): Long {
        return try {
            Math.addExact(a, b)
        } catch (_: ArithmeticException) {
            Long.MAX_VALUE
        }
    }
}
