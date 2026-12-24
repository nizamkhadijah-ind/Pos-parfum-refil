package com.sumberbarokah.posparfumrefill.domain.promotion

import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PromotionEngineTest {

    private val tenantId = TenantId("tenant-promo-unit")
    private val now = 1_767_500_000_000L

    @Test
    fun minRefillMl_usesActualFillMlSumAcrossLines_notItemQuantity() {
        val rule = PromotionRuleRecord(
            id = "rule-min-ml",
            tenantId = tenantId,
            name = "Min Refill 30ml Hemat 5rb",
            promotionType = PromotionType.FIXED_DISCOUNT,
            conditions = PromotionConditions(minRefillMl = 30),
            benefit = PromotionBenefit(fixedAmountRupiah = 5_000L),
            priority = 1,
            stackingPolicy = StackingPolicy.NON_STACKABLE,
            quota = null,
            startsAtEpochMillis = now - 1_000L,
            endsAtEpochMillis = null,
            isActive = true,
            createdBy = "owner-1",
            createdAtEpochMillis = now - 1_000L,
            updatedAtEpochMillis = now - 1_000L
        )

        // Two refill lines with quantity=1 each, actualFillMl = 10 + 10 = 20 ml (< 30 ml) -> NOT eligible
        val belowRes = PromotionEngine.evaluateAndSelect(
            expectedTenantId = tenantId,
            candidateRules = listOf(rule),
            totalUsageByRuleId = emptyMap(),
            customerUsageByRuleId = emptyMap(),
            cartLines = listOf(
                PromotionCartLineInput("l1", "p1", SaleItemType.REFILL, quantity = 1, lineOrder = 0, lineSubtotalRupiah = 20_000L, actualFillMl = 10),
                PromotionCartLineInput("l2", "p2", SaleItemType.REFILL, quantity = 1, lineOrder = 1, lineSubtotalRupiah = 20_000L, actualFillMl = 10)
            ),
            customerId = null,
            nowEpochMillis = now
        )
        assertTrue(belowRes.appliedPromotions.isEmpty())
        assertEquals(0L, belowRes.totalDiscountRupiah)

        // Two refill lines with quantity=1 each, actualFillMl = 15 + 20 = 35 ml (>= 30 ml) -> eligible
        val aboveRes = PromotionEngine.evaluateAndSelect(
            expectedTenantId = tenantId,
            candidateRules = listOf(rule),
            totalUsageByRuleId = emptyMap(),
            customerUsageByRuleId = emptyMap(),
            cartLines = listOf(
                PromotionCartLineInput("l1", "p1", SaleItemType.REFILL, quantity = 1, lineOrder = 0, lineSubtotalRupiah = 30_000L, actualFillMl = 15),
                PromotionCartLineInput("l2", "p2", SaleItemType.REFILL, quantity = 1, lineOrder = 1, lineSubtotalRupiah = 40_000L, actualFillMl = 20)
            ),
            customerId = null,
            nowEpochMillis = now
        )
        assertEquals(1, aboveRes.appliedPromotions.size)
        assertEquals(5_000L, aboveRes.totalDiscountRupiah)
    }

    @Test
    fun freeRefillRule_computesRealDiscountFromBonusQuantityMlAndHighestRefillUnitPrice() {
        val rule = PromotionRuleRecord(
            id = "rule-free-ml",
            tenantId = tenantId,
            name = "Gratis 5 ml Refill",
            promotionType = PromotionType.FREE_REFILL,
            conditions = PromotionConditions(minRefillMl = 20),
            benefit = PromotionBenefit(bonusQuantityMl = 5, bonusLabel = "Bonus 5 ml"),
            priority = 1,
            stackingPolicy = StackingPolicy.NON_STACKABLE,
            quota = null,
            startsAtEpochMillis = now - 1_000L,
            endsAtEpochMillis = null,
            isActive = true,
            createdBy = "owner-1",
            createdAtEpochMillis = now - 1_000L,
            updatedAtEpochMillis = now - 1_000L
        )

        // Refill 25 ml @ 2.000/ml = 50.000 -> 5 ml free = 10.000 discount
        val res = PromotionEngine.evaluateAndSelect(
            expectedTenantId = tenantId,
            candidateRules = listOf(rule),
            totalUsageByRuleId = emptyMap(),
            customerUsageByRuleId = emptyMap(),
            cartLines = listOf(
                PromotionCartLineInput("l1", "p1", SaleItemType.REFILL, quantity = 1, lineOrder = 0, lineSubtotalRupiah = 50_000L, actualFillMl = 25)
            ),
            customerId = null,
            nowEpochMillis = now
        )
        assertEquals(1, res.appliedPromotions.size)
        assertEquals(10_000L, res.totalDiscountRupiah)
    }

    @Test
    fun bonusItemAndLoyaltyPointsRules_grantRealItemForAll_andPointsForMembersOnly() {
        val bonusItemRule = PromotionRuleRecord(
            id = "rule-gift",
            tenantId = tenantId,
            name = "Gratis Botol Mini",
            promotionType = PromotionType.MIN_PURCHASE_GIFT,
            conditions = PromotionConditions(minSubtotalRupiah = 30_000L),
            benefit = PromotionBenefit(
                bonusProductId = "prod-bottle-mini",
                bonusQuantityUnits = 1,
                bonusLabel = "Botol Mini Gratis",
                giftValueEstimateRupiah = 5_000L
            ),
            priority = 1,
            stackingPolicy = StackingPolicy.STACKABLE,
            quota = null,
            startsAtEpochMillis = now - 1_000L,
            endsAtEpochMillis = null,
            isActive = true,
            createdBy = "owner-1",
            createdAtEpochMillis = now - 1_000L,
            updatedAtEpochMillis = now - 1_000L
        )
        val bonusPointsRule = PromotionRuleRecord(
            id = "rule-pts",
            tenantId = tenantId,
            name = "Bonus +5 Poin Member",
            promotionType = PromotionType.LOYALTY_REWARD,
            conditions = PromotionConditions(minSubtotalRupiah = 30_000L),
            benefit = PromotionBenefit(rewardPointsBonus = 5L),
            priority = 2,
            stackingPolicy = StackingPolicy.STACKABLE,
            quota = null,
            startsAtEpochMillis = now - 1_000L,
            endsAtEpochMillis = null,
            isActive = true,
            createdBy = "owner-1",
            createdAtEpochMillis = now - 1_000L,
            updatedAtEpochMillis = now - 1_000L
        )
        val labelOnlyRule = PromotionRuleRecord(
            id = "rule-label-only",
            tenantId = tenantId,
            name = "Hanya Label",
            promotionType = PromotionType.BONUS_FRAGRANCE,
            conditions = PromotionConditions(minSubtotalRupiah = 10_000L),
            benefit = PromotionBenefit(bonusLabel = "Teks Tanpa Produk"),
            priority = 0,
            stackingPolicy = StackingPolicy.STACKABLE,
            quota = null,
            startsAtEpochMillis = now - 1_000L,
            endsAtEpochMillis = null,
            isActive = true,
            createdBy = "owner-1",
            createdAtEpochMillis = now - 1_000L,
            updatedAtEpochMillis = now - 1_000L
        )

        val cart = listOf(
            PromotionCartLineInput("l1", "p1", SaleItemType.REFILL, quantity = 1, lineOrder = 0, lineSubtotalRupiah = 40_000L, actualFillMl = 20)
        )

        val guestRes = PromotionEngine.evaluateAndSelect(
            expectedTenantId = tenantId,
            candidateRules = listOf(bonusItemRule, bonusPointsRule, labelOnlyRule),
            totalUsageByRuleId = emptyMap(),
            customerUsageByRuleId = emptyMap(),
            cartLines = cart,
            customerId = null,
            nowEpochMillis = now
        )
        assertEquals(1, guestRes.appliedPromotions.size)
        assertEquals("rule-gift", guestRes.appliedPromotions.single().rule.id)
        assertEquals(1, guestRes.grantedBonusItems.size)
        assertEquals(0L, guestRes.totalBonusPoints)

        val memberRes = PromotionEngine.evaluateAndSelect(
            expectedTenantId = tenantId,
            candidateRules = listOf(bonusItemRule, bonusPointsRule, labelOnlyRule),
            totalUsageByRuleId = emptyMap(),
            customerUsageByRuleId = emptyMap(),
            cartLines = cart,
            customerId = "cust-1",
            nowEpochMillis = now
        )
        assertEquals(2, memberRes.appliedPromotions.size)
        assertEquals(1, memberRes.grantedBonusItems.size)
        assertEquals(5L, memberRes.totalBonusPoints)
    }
}
