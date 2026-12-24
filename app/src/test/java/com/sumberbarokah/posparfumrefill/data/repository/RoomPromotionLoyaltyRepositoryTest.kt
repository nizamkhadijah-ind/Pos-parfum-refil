package com.sumberbarokah.posparfumrefill.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.DeviceBindingEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryBatchEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryItemEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryLedgerEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ItemPricingEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LicenseStateEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ProductCatalogEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PurchaseEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PurchaseLineEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.StoreProfileEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantEntity
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.cart.AddCartLineInput
import com.sumberbarokah.posparfumrefill.domain.cart.AddCartLineUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.GetOrCreateActiveCartUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.OpenCashSessionInput
import com.sumberbarokah.posparfumrefill.domain.cash.OpenCashSessionUseCase
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutCartInput
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutCartUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.CreateCustomerInput
import com.sumberbarokah.posparfumrefill.domain.discount.CreateDiscountPolicyInput
import com.sumberbarokah.posparfumrefill.domain.discount.CreateDiscountPolicyUseCase
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountTargetScope
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountType
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryCostConstants
import com.sumberbarokah.posparfumrefill.domain.loyalty.LoyaltyRewardType
import com.sumberbarokah.posparfumrefill.domain.loyalty.LoyaltyVisitStatus
import com.sumberbarokah.posparfumrefill.domain.loyalty.ManualPointAdjustmentInput
import com.sumberbarokah.posparfumrefill.domain.loyalty.RedeemBisiRewardInput
import com.sumberbarokah.posparfumrefill.domain.loyalty.RedeemPointsInput
import com.sumberbarokah.posparfumrefill.domain.loyalty.UpdateLoyaltyConfigInput
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentLineInput
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentMethod
import com.sumberbarokah.posparfumrefill.domain.promotion.PromotionBenefit
import com.sumberbarokah.posparfumrefill.domain.promotion.PromotionConditions
import com.sumberbarokah.posparfumrefill.domain.promotion.PromotionType
import com.sumberbarokah.posparfumrefill.domain.promotion.SavePromotionRuleInput
import com.sumberbarokah.posparfumrefill.domain.promotion.StackingPolicy
import com.sumberbarokah.posparfumrefill.domain.refund.CreateRefundInput
import com.sumberbarokah.posparfumrefill.domain.refund.RefundLineInput
import com.sumberbarokah.posparfumrefill.domain.refund.RefundMode
import com.sumberbarokah.posparfumrefill.domain.refund.RefundPaymentInput
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.math.BigInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoomPromotionLoyaltyRepositoryTest {

    private lateinit var context: Context
    private lateinit var dbFile: File
    private lateinit var database: PosParfumDatabase
    private var now = 1_767_400_000_000L
    private var seq = 0
    private val clock = ClockProvider { now }

    private val tenantA = TenantId("tenant-t17-a")
    private val tenantB = TenantId("tenant-t17-b")
    private val ownerA = UserId("owner-t17-a")
    private val cashierA = UserId("cashier-t17-a")
    private val ownerB = UserId("owner-t17-b")
    private val deviceA = DeviceId("device-t17-a")
    private val deviceB = DeviceId("device-t17-b")

    private val refillProdId = ProductId("prod-t17-refill")
    private val refill2ProdId = ProductId("prod-t17-refill-2")
    private val bottleProdId = ProductId("prod-t17-bottle")
    private val invSeedId = InventoryItemId("inv-t17-seed")
    private val invSeed2Id = InventoryItemId("inv-t17-seed-2")
    private val invBottleId = InventoryItemId("inv-t17-bottle")

    private lateinit var promoRepo: RoomPromotionLoyaltyRepository
    private lateinit var customerRepo: RoomCustomerRepository
    private lateinit var cartRepo: RoomCartRepository
    private lateinit var checkoutRepo: RoomCheckoutRepository
    private lateinit var refundRepo: RoomRefundRepository
    private lateinit var cashRepo: RoomCashSessionRepository
    private lateinit var discountRepo: RoomDiscountRepository

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        dbFile = context.getDatabasePath("t17_promo_loyalty_test.db")
        dbFile.parentFile?.mkdirs()
        dbFile.delete()

        database = Room.databaseBuilder(context, PosParfumDatabase::class.java, dbFile.name)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .build()

        promoRepo = RoomPromotionLoyaltyRepository(database, clock, idGenerator = { "t17-${++seq}" })
        customerRepo = RoomCustomerRepository(database, clock, idGenerator = { "cust-${++seq}" })
        cartRepo = RoomCartRepository(database)
        checkoutRepo = RoomCheckoutRepository(database, clock, idGenerator = { "chk-${++seq}" })
        refundRepo = RoomRefundRepository(database, clock, idGenerator = { "ref-${++seq}" })
        cashRepo = RoomCashSessionRepository(database, clock, idGenerator = { "cs-${++seq}" })
        discountRepo = RoomDiscountRepository(database, idGenerator = { "disc-${++seq}" })

        seedBaseData()
    }

    @After
    fun tearDown() {
        database.close()
        dbFile.delete()
    }

    @Test
    fun tc094_nonStackingSelectsBestBenefit_andExplicitStackableCombinesWithoutNegativeTotal() = runBlocking {
        val owner = ownerSession(tenantA, ownerA, deviceA)
        val cashier = cashierSession(tenantA, cashierA, deviceA)
        openCashSession(cashier)

        // Two NON_STACKABLE promos: 5.000 vs 12.000 -> engine MUST pick 12.000
        promoRepo.savePromotionRule(
            owner,
            SavePromotionRuleInput(
                name = "Hemat 5rb",
                promotionType = PromotionType.FIXED_DISCOUNT,
                conditions = PromotionConditions(minSubtotalRupiah = 20_000L),
                benefit = PromotionBenefit(fixedAmountRupiah = 5_000L),
                priority = 10,
                stackingPolicy = StackingPolicy.NON_STACKABLE,
                startsAtEpochMillis = now - 1000L
            )
        )
        promoRepo.savePromotionRule(
            owner,
            SavePromotionRuleInput(
                name = "Hemat 12rb",
                promotionType = PromotionType.FIXED_DISCOUNT,
                conditions = PromotionConditions(minSubtotalRupiah = 20_000L),
                benefit = PromotionBenefit(fixedAmountRupiah = 12_000L),
                priority = 1,
                stackingPolicy = StackingPolicy.NON_STACKABLE,
                startsAtEpochMillis = now - 1000L
            )
        )
        // Explicit STACKABLE bonus 10% on remaining total
        promoRepo.savePromotionRule(
            owner,
            SavePromotionRuleInput(
                name = "Ekstra Stack 10%",
                promotionType = PromotionType.PERCENTAGE_DISCOUNT,
                conditions = PromotionConditions(minSubtotalRupiah = 20_000L),
                benefit = PromotionBenefit(percentagePoints = 10),
                priority = 1,
                stackingPolicy = StackingPolicy.STACKABLE,
                startsAtEpochMillis = now - 1000L
            )
        )

        // Refill 30ml @ 2.000/ml = 60.000 gross
        // Best non-stackable: 12.000 -> remaining 48.000
        // Stackable 10% of 48.000 = 4.800 -> total discount = 16.800, grandTotal = 43.200
        val tx = checkoutSingleRefill(cashier, fillMl = 30, paymentAmount = 43_200L, attemptKey = "tc094-1")
        assertEquals(60_000L, tx.grossTotal.amount)
        assertEquals(16_800L, tx.discountTotal.amount)
        assertEquals(43_200L, tx.grandTotal.amount)
        assertEquals(
            listOf("Hemat 12rb", "Ekstra Stack 10%"),
            tx.promotionApplications.map { it.promotionNameSnapshot }
        )
    }

    @Test
    fun tc094_t08Coexistence_doesNotDoubleDiscountWhenNonStackable() = runBlocking {
        val owner = ownerSession(tenantA, ownerA, deviceA)
        val cashier = cashierSession(tenantA, cashierA, deviceA)
        openCashSession(cashier)

        val t08Policy = (CreateDiscountPolicyUseCase(discountRepo, clock).execute(
            owner,
            CreateDiscountPolicyInput(
                name = "Diskon T08 5rb",
                discountType = DiscountType.FIXED,
                value = 5_000L,
                scope = DiscountTargetScope.ALL_SUPPORTED_ITEMS,
                targetProductIds = emptySet(),
                startsAtEpochMillis = now - 1000L,
                endsAtEpochMillis = null
            )
        ) as DomainResult.Success).data

        promoRepo.savePromotionRule(
            owner,
            SavePromotionRuleInput(
                name = "Promo T17 10rb",
                promotionType = PromotionType.FIXED_DISCOUNT,
                conditions = PromotionConditions(minSubtotalRupiah = 10_000L),
                benefit = PromotionBenefit(fixedAmountRupiah = 10_000L),
                stackingPolicy = StackingPolicy.NON_STACKABLE,
                startsAtEpochMillis = now - 1000L
            )
        )

        val cart = (GetOrCreateActiveCartUseCase(cartRepo, clock).execute(cashier) as DomainResult.Success).data
        assertTrue(
            AddCartLineUseCase(cartRepo, clock).execute(
                cashier,
                AddCartLineInput(
                    cartId = cart.id,
                    productId = refillProdId,
                    inventoryItemId = invSeedId,
                    itemType = SaleItemType.REFILL,
                    quantity = 1,
                    unitPriceSnapshot = Rupiah(2_000L),
                    containerCapacityMl = 30,
                    actualFillMl = 20
                )
            ) is DomainResult.Success
        )
        // Gross = 40.000; T17 (10.000) beats T08 (5.000) -> grandTotal MUST be 30.000 (NOT 25.000!)
        val tx = (CheckoutCartUseCase(checkoutRepo).execute(
            cashier,
            CheckoutCartInput(
                cartId = cart.id,
                checkoutAttemptId = "t08-vs-t17",
                selectedDiscountPolicyId = t08Policy.id,
                payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(30_000L)))
            )
        ) as DomainResult.Success).data

        assertEquals(10_000L, tx.discountTotal.amount)
        assertEquals(30_000L, tx.grandTotal.amount)
        assertEquals(null, tx.discountApplication)
        assertEquals(1, tx.promotionApplications.size)
        assertEquals("Promo T17 10rb", tx.promotionApplications.single().promotionNameSnapshot)
    }

    @Test
    fun tc095_promotionSnapshotIsImmutableAfterRuleEditedOrDeactivated() = runBlocking {
        val owner = ownerSession(tenantA, ownerA, deviceA)
        val cashier = cashierSession(tenantA, cashierA, deviceA)
        openCashSession(cashier)

        val rule = (promoRepo.savePromotionRule(
            owner,
            SavePromotionRuleInput(
                name = "Promo Awal",
                promotionType = PromotionType.FIXED_DISCOUNT,
                conditions = PromotionConditions(minSubtotalRupiah = 10_000L),
                benefit = PromotionBenefit(fixedAmountRupiah = 4_000L),
                startsAtEpochMillis = now - 1000L
            )
        ) as DomainResult.Success).data

        val tx = checkoutSingleRefill(cashier, fillMl = 10, paymentAmount = 16_000L, attemptKey = "tc095-1")
        assertEquals("Promo Awal", tx.promotionApplications.single().promotionNameSnapshot)
        assertEquals(4_000L, tx.promotionApplications.single().actualDiscount.amount)

        // OWNER edits and deactivates the rule
        promoRepo.savePromotionRule(
            owner,
            SavePromotionRuleInput(
                id = rule.id,
                name = "Promo Diubah Total",
                promotionType = PromotionType.FIXED_DISCOUNT,
                conditions = PromotionConditions(minSubtotalRupiah = 10_000L),
                benefit = PromotionBenefit(fixedAmountRupiah = 9_000L),
                startsAtEpochMillis = now - 1000L,
                isActive = false
            )
        )

        val snap = database.promotionLoyaltyDao().getPromotionApplicationsByTransaction(tenantA.value, tx.transactionId).single()
        assertEquals("Promo Awal", snap.promotionNameSnapshot)
        assertEquals(4_000L, snap.actualDiscount)
    }

    @Test
    fun tc096_pointsEarnedOnNetTotalAfterDiscount_defaultsDisabledAndNullExpiry() = runBlocking {
        val owner = ownerSession(tenantA, ownerA, deviceA)
        val cashier = cashierSession(tenantA, cashierA, deviceA)
        openCashSession(cashier)

        // PRD default: points disabled & expiry NULL
        val defaultCfg = (promoRepo.getLoyaltyConfig(owner) as DomainResult.Success).data
        assertFalse(defaultCfg.pointsEnabled)
        assertEquals(null, defaultCfg.pointExpiryDays)

        val member = (customerRepo.createCustomer(owner, CreateCustomerInput(name = "Sinta")) as DomainResult.Success).data
        val txBeforeEnable = checkoutSingleRefill(cashier, fillMl = 20, paymentAmount = 40_000L, attemptKey = "pt-disabled", customerId = member.id)
        assertEquals(0L, txBeforeEnable.earnedLoyaltyPoints)

        // Enable points: 10.000 -> 1 point, expiry still NULL
        promoRepo.updateLoyaltyConfig(
            owner,
            UpdateLoyaltyConfigInput(
                pointsEnabled = true,
                earnSpendUnitRupiah = 10_000L,
                pointsPerSpendUnit = 1L,
                redeemPointValueRupiah = 500L,
                rewardCatalogLabel = "Voucher Parfum",
                rewardPointsCost = 5L,
                pointExpiryDays = null,
                bisiEnabled = true
            )
        )
        promoRepo.savePromotionRule(
            owner,
            SavePromotionRuleInput(
                name = "Diskon 15rb",
                promotionType = PromotionType.FIXED_DISCOUNT,
                conditions = PromotionConditions(minSubtotalRupiah = 40_000L),
                benefit = PromotionBenefit(fixedAmountRupiah = 15_000L),
                startsAtEpochMillis = now - 1000L
            )
        )

        // Gross 60.000 - Discount 15.000 = Net 45.000 -> floor(45.000 / 10.000) = 4 points (NOT 6!)
        val txAfter = checkoutSingleRefill(cashier, fillMl = 30, paymentAmount = 45_000L, attemptKey = "pt-enabled", customerId = member.id)
        assertEquals(4L, txAfter.earnedLoyaltyPoints)

        // Manual adjustment OWNER-only + redemption idempotency
        val adjKey = "adj-1"
        val adj1 = (promoRepo.adjustLoyaltyPoints(owner, ManualPointAdjustmentInput(member.id, 3L, "Kompensasi layanan", adjKey)) as DomainResult.Success).data
        val adjRetry = (promoRepo.adjustLoyaltyPoints(owner, ManualPointAdjustmentInput(member.id, 3L, "Kompensasi layanan", adjKey)) as DomainResult.Success).data
        assertEquals(adj1.id, adjRetry.id)

        val summary = (promoRepo.getCustomerLoyaltySummary(owner, member.id) as DomainResult.Success).data
        assertEquals(7L, summary.pointBalance)
        assertTrue(summary.pointHistory.all { it.expiresAtEpochMillis == null })

        // Redeem 5 points idempotently
        val redKey = "red-1"
        promoRepo.redeemLoyaltyPoints(owner, RedeemPointsInput(member.id, 5L, "Voucher Parfum", redKey))
        promoRepo.redeemLoyaltyPoints(owner, RedeemPointsInput(member.id, 5L, "Voucher Parfum", redKey))
        val afterRedeem = (promoRepo.getCustomerLoyaltySummary(owner, member.id) as DomainResult.Success).data
        assertEquals(2L, afterRedeem.pointBalance)
    }

    @Test
    fun tc108_tc109_tc110_bisiTenVisitsOneReward_multiItemOneVisit_anonymousExcluded() = runBlocking {
        val owner = ownerSession(tenantA, ownerA, deviceA)
        val cashier = cashierSession(tenantA, cashierA, deviceA)
        openCashSession(cashier)
        val member = (customerRepo.createCustomer(owner, CreateCustomerInput(name = "Dian")) as DomainResult.Success).data

        // TC-110: Anonymous checkout earns NO BISI visit
        val anonTx = checkoutSingleRefill(cashier, fillMl = 10, paymentAmount = 20_000L, attemptKey = "bisi-anon", customerId = null)
        assertFalse(anonTx.bisiVisitRecorded)

        // Non-refill (BOTTLE) checkout earns NO BISI visit
        val bottleCart = (GetOrCreateActiveCartUseCase(cartRepo, clock).execute(cashier) as DomainResult.Success).data
        AddCartLineUseCase(cartRepo, clock).execute(
            cashier,
            AddCartLineInput(
                cartId = bottleCart.id,
                productId = bottleProdId,
                inventoryItemId = invBottleId,
                itemType = SaleItemType.BOTTLE,
                quantity = 1,
                unitPriceSnapshot = Rupiah(15_000L)
            )
        )
        val bottleTx = (CheckoutCartUseCase(checkoutRepo).execute(
            cashier,
            CheckoutCartInput(
                cartId = bottleCart.id,
                checkoutAttemptId = "bisi-bottle",
                customerId = member.id,
                payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(15_000L)))
            )
        ) as DomainResult.Success).data
        assertFalse(bottleTx.bisiVisitRecorded)

        // TC-109: One transaction with TWO refill items = 1 visit ONLY
        val multiCart = (GetOrCreateActiveCartUseCase(cartRepo, clock).execute(cashier) as DomainResult.Success).data
        assertTrue(
            AddCartLineUseCase(cartRepo, clock).execute(
                cashier,
                AddCartLineInput(
                    cartId = multiCart.id,
                    productId = refillProdId,
                    inventoryItemId = invSeedId,
                    itemType = SaleItemType.REFILL,
                    quantity = 1,
                    unitPriceSnapshot = Rupiah(2_000L),
                    containerCapacityMl = 30,
                    actualFillMl = 10
                )
            ) is DomainResult.Success
        )
        assertTrue(
            AddCartLineUseCase(cartRepo, clock).execute(
                cashier,
                AddCartLineInput(
                    cartId = multiCart.id,
                    productId = refill2ProdId,
                    inventoryItemId = invSeed2Id,
                    itemType = SaleItemType.REFILL,
                    quantity = 1,
                    unitPriceSnapshot = Rupiah(2_000L),
                    containerCapacityMl = 30,
                    actualFillMl = 10
                )
            ) is DomainResult.Success
        )
        val multiTx = (CheckoutCartUseCase(checkoutRepo).execute(
            cashier,
            CheckoutCartInput(
                cartId = multiCart.id,
                checkoutAttemptId = "bisi-multi-1",
                customerId = member.id,
                payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(40_000L)))
            )
        ) as DomainResult.Success).data
        assertTrue(multiTx.bisiVisitRecorded)
        assertEquals(1, database.promotionLoyaltyDao().countActiveVisits(tenantA.value, member.id))

        // Visits 2..9 -> still 0 rewards
        for (visit in 2..9) {
            val tx = checkoutSingleRefill(cashier, fillMl = 5, paymentAmount = 10_000L, attemptKey = "bisi-v-$visit", customerId = member.id)
            assertTrue(tx.bisiVisitRecorded)
            assertFalse(tx.bisiRewardEarned)
        }
        assertEquals(9, database.promotionLoyaltyDao().countActiveVisits(tenantA.value, member.id))
        assertEquals(0L, database.promotionLoyaltyDao().getRewardBalance(tenantA.value, member.id))

        // TC-108: 10th visit earns exactly 1 BISI reward
        val tx10 = checkoutSingleRefill(cashier, fillMl = 5, paymentAmount = 10_000L, attemptKey = "bisi-v-10", customerId = member.id)
        assertTrue(tx10.bisiVisitRecorded)
        assertTrue(tx10.bisiRewardEarned)
        assertEquals(10, database.promotionLoyaltyDao().countActiveVisits(tenantA.value, member.id))
        assertEquals(1L, database.promotionLoyaltyDao().getRewardBalance(tenantA.value, member.id))

        // TC-111: Idempotent checkout replay MUST NOT duplicate visit or reward
        val replay = (CheckoutCartUseCase(checkoutRepo).execute(
            cashier,
            CheckoutCartInput(
                cartId = tx10.cartId,
                checkoutAttemptId = "bisi-v-10",
                customerId = member.id,
                payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(10_000L)))
            )
        ) as DomainResult.Success).data
        assertTrue(replay.isIdempotentReplay)
        assertEquals(10, database.promotionLoyaltyDao().countActiveVisits(tenantA.value, member.id))
        assertEquals(1L, database.promotionLoyaltyDao().getRewardBalance(tenantA.value, member.id))
    }

    @Test
    fun tc112_partialRefundReversesPointsOnly_fullRefundAfterRedeemProducesNegativeRewardBalance() = runBlocking {
        val owner = ownerSession(tenantA, ownerA, deviceA)
        val cashier = cashierSession(tenantA, cashierA, deviceA)
        val csId = openCashSession(cashier)
        val member = (customerRepo.createCustomer(owner, CreateCustomerInput(name = "Rina")) as DomainResult.Success).data

        promoRepo.updateLoyaltyConfig(
            owner,
            UpdateLoyaltyConfigInput(
                pointsEnabled = true,
                earnSpendUnitRupiah = 10_000L,
                pointsPerSpendUnit = 1L,
                redeemPointValueRupiah = 0L,
                rewardCatalogLabel = null,
                rewardPointsCost = 0L,
                pointExpiryDays = null,
                bisiEnabled = true,
                bisiRequiredVisits = 10,
                bisiMaxFreeRefillMl = 20
            )
        )

        // Build 9 visits (10.000 each -> 9 points)
        for (i in 1..9) {
            checkoutSingleRefill(cashier, fillMl = 5, paymentAmount = 10_000L, attemptKey = "rf-v-$i", customerId = member.id)
        }
        // 10th tx has 2 refill lines: 20.000 + 20.000 = 40.000 -> +4 points (total 13), +1 visit (total 10), +1 BISI reward
        val cart10 = (GetOrCreateActiveCartUseCase(cartRepo, clock).execute(cashier) as DomainResult.Success).data
        assertTrue(
            AddCartLineUseCase(cartRepo, clock).execute(
                cashier,
                AddCartLineInput(cart10.id, refillProdId, invSeedId, SaleItemType.REFILL, 1, Rupiah(2_000L), containerCapacityMl = 30, actualFillMl = 10)
            ) is DomainResult.Success
        )
        assertTrue(
            AddCartLineUseCase(cartRepo, clock).execute(
                cashier,
                AddCartLineInput(cart10.id, refill2ProdId, invSeed2Id, SaleItemType.REFILL, 1, Rupiah(2_000L), containerCapacityMl = 30, actualFillMl = 10)
            ) is DomainResult.Success
        )
        val tx10 = (CheckoutCartUseCase(checkoutRepo).execute(
            cashier,
            CheckoutCartInput(cart10.id, "rf-v-10", customerId = member.id, payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(40_000L))))
        ) as DomainResult.Success).data
        assertEquals(13L, database.promotionLoyaltyDao().getPointBalance(tenantA.value, member.id))
        assertEquals(1L, database.promotionLoyaltyDao().getRewardBalance(tenantA.value, member.id))

        // Redeem the earned BISI reward directly inside refill checkout (10 ml <= max 20 ml -> Rp 0, FIFO -10 ml)
        val stockBeforeRedeem = remainingStock(invSeedId)
        val redeemCart = (GetOrCreateActiveCartUseCase(cartRepo, clock).execute(cashier) as DomainResult.Success).data
        assertTrue(
            AddCartLineUseCase(cartRepo, clock).execute(
                cashier,
                AddCartLineInput(redeemCart.id, refillProdId, invSeedId, SaleItemType.REFILL, 1, Rupiah(2_000L), containerCapacityMl = 30, actualFillMl = 10)
            ) is DomainResult.Success
        )
        val redeemTx = (CheckoutCartUseCase(checkoutRepo).execute(
            cashier,
            CheckoutCartInput(
                cartId = redeemCart.id,
                checkoutAttemptId = "red-bisi-checkout-1",
                customerId = member.id,
                payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah.ZERO)),
                redeemBisiReward = true
            )
        ) as DomainResult.Success).data
        assertTrue(redeemTx.bisiRewardRedeemed)
        assertEquals(0L, redeemTx.grandTotal.amount)
        assertEquals(10, redeemTx.bisiFreeRefillMl)
        assertEquals(0, redeemTx.bisiPaidExcessMl)
        assertFalse(redeemTx.bisiVisitRecorded) // Pure free BISI refill does not grant another BISI visit
        assertEquals(stockBeforeRedeem - 10, remainingStock(invSeedId))
        assertEquals(0L, database.promotionLoyaltyDao().getRewardBalance(tenantA.value, member.id))

        // PARTIAL REFUND first line (20.000 of 40.000) -> reverses 2 points, visit MUST remain ACTIVE, reward stays 0!
        val line1 = tx10.lines[0]
        val line2 = tx10.lines[1]
        val partialRefund = refundRepo.createRefund(
            owner,
            CreateRefundInput(
                transactionId = tx10.transactionId,
                mode = RefundMode.PARTIAL,
                lines = listOf(RefundLineInput(saleLineId = line1.id, quantity = 1, restockApproved = false)),
                payments = listOf(RefundPaymentInput(PaymentMethod.CASH, Rupiah(20_000L))),
                reason = "Refund sebagian",
                idempotencyKey = "rf-partial-1",
                cashSessionId = csId
            )
        )
        assertTrue(partialRefund is DomainResult.Success)
        assertEquals(11L, database.promotionLoyaltyDao().getPointBalance(tenantA.value, member.id))
        assertEquals(LoyaltyVisitStatus.ACTIVE.name, database.promotionLoyaltyDao().getVisitByTransaction(tenantA.value, tx10.transactionId)!!.visitStatus)
        assertEquals(0L, database.promotionLoyaltyDao().getRewardBalance(tenantA.value, member.id))

        // FULL REFUND remaining line (20.000) -> reverses remaining 2 points, visit REVERSED, reward REFUND_REVERSAL (-1) -> balance -1!
        val fullRefund = refundRepo.createRefund(
            owner,
            CreateRefundInput(
                transactionId = tx10.transactionId,
                mode = RefundMode.PARTIAL,
                lines = listOf(RefundLineInput(saleLineId = line2.id, quantity = 1, restockApproved = false)),
                payments = listOf(RefundPaymentInput(PaymentMethod.CASH, Rupiah(20_000L))),
                reason = "Refund sisa penuh",
                idempotencyKey = "rf-full-2",
                cashSessionId = csId
            )
        )
        assertTrue(fullRefund is DomainResult.Success)
        assertEquals(9L, database.promotionLoyaltyDao().getPointBalance(tenantA.value, member.id))
        assertEquals(LoyaltyVisitStatus.REVERSED.name, database.promotionLoyaltyDao().getVisitByTransaction(tenantA.value, tx10.transactionId)!!.visitStatus)
        assertEquals(-1L, database.promotionLoyaltyDao().getRewardBalance(tenantA.value, member.id))
        val rewardHistory = database.promotionLoyaltyDao().listRewardLedger(tenantA.value, member.id)
        assertEquals(
            setOf(LoyaltyRewardType.EARN.name, LoyaltyRewardType.REDEEM.name, LoyaltyRewardType.REFUND_REVERSAL.name),
            rewardHistory.map { it.rewardType }.toSet()
        )
    }

    @Test
    fun bloq1_bisiMaxFreeRefillMlDefaultsNull_rejectsNonPositive_andBlocksCheckoutRedemptionWhenUnconfigured() = runBlocking {
        val owner = ownerSession(tenantA, ownerA, deviceA)
        val cashier = cashierSession(tenantA, cashierA, deviceA)
        openCashSession(cashier)

        // Default config MUST have bisiMaxFreeRefillMl = null (no numeric system default)
        val defaultCfg = (promoRepo.getLoyaltyConfig(owner) as DomainResult.Success).data
        assertEquals(null, defaultCfg.bisiMaxFreeRefillMl)

        // 0 and negative values rejected
        assertEquals(
            ErrorCode.INVALID_VOLUME,
            (promoRepo.updateLoyaltyConfig(
                owner,
                UpdateLoyaltyConfigInput(false, 10_000L, 1L, 0L, null, 0L, null, true, 10, bisiMaxFreeRefillMl = 0)
            ) as DomainResult.Failure).code
        )
        assertEquals(
            ErrorCode.INVALID_VOLUME,
            (promoRepo.updateLoyaltyConfig(
                owner,
                UpdateLoyaltyConfigInput(false, 10_000L, 1L, 0L, null, 0L, null, true, 10, bisiMaxFreeRefillMl = -25)
            ) as DomainResult.Failure).code
        )

        // CASHIER cannot configure BISI volume limit
        assertEquals(
            ErrorCode.PERMISSION_DENIED,
            (promoRepo.updateLoyaltyConfig(
                cashier,
                UpdateLoyaltyConfigInput(false, 10_000L, 1L, 0L, null, 0L, null, true, 10, bisiMaxFreeRefillMl = 30)
            ) as DomainResult.Failure).code
        )

        // Lower required visits to 1 with bisiMaxFreeRefillMl still null -> earn 1 reward, then checkout redeem MUST block
        promoRepo.updateLoyaltyConfig(
            owner,
            UpdateLoyaltyConfigInput(false, 10_000L, 1L, 0L, null, 0L, null, true, 1, bisiMaxFreeRefillMl = null)
        )
        val member = (customerRepo.createCustomer(owner, CreateCustomerInput(name = "Rudi")) as DomainResult.Success).data
        val earnTx = checkoutSingleRefill(cashier, fillMl = 10, paymentAmount = 20_000L, attemptKey = "b1-earn", customerId = member.id)
        assertTrue(earnTx.bisiRewardEarned)

        val blockedCart = (GetOrCreateActiveCartUseCase(cartRepo, clock).execute(cashier) as DomainResult.Success).data
        assertTrue(
            AddCartLineUseCase(cartRepo, clock).execute(
                cashier,
                AddCartLineInput(blockedCart.id, refillProdId, invSeedId, SaleItemType.REFILL, 1, Rupiah(2_000L), containerCapacityMl = 30, actualFillMl = 15)
            ) is DomainResult.Success
        )
        val blockedResult = CheckoutCartUseCase(checkoutRepo).execute(
            cashier,
            CheckoutCartInput(
                cartId = blockedCart.id,
                checkoutAttemptId = "b1-redeem-blocked",
                customerId = member.id,
                payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah.ZERO)),
                redeemBisiReward = true
            )
        )
        assertTrue(blockedResult is DomainResult.Failure)
        assertEquals(ErrorCode.LOYALTY_BISI_VOLUME_LIMIT_NOT_CONFIGURED, (blockedResult as DomainResult.Failure).code)
        assertEquals(1L, database.promotionLoyaltyDao().getRewardBalance(tenantA.value, member.id))
    }

    @Test
    fun bloq2_bisiCheckoutSplitOverLimit_snapshotsImmutable_fifoDeducted_andRejectsStandaloneRedeem() = runBlocking {
        val owner = ownerSession(tenantA, ownerA, deviceA)
        val cashier = cashierSession(tenantA, cashierA, deviceA)
        openCashSession(cashier)

        // Standalone redeem without sourceTransactionId MUST be rejected
        val member = (customerRepo.createCustomer(owner, CreateCustomerInput(name = "Maya")) as DomainResult.Success).data
        val standalone = promoRepo.redeemBisiReward(
            owner,
            RedeemBisiRewardInput(customerId = member.id, reason = "Klaim manual", idempotencyKey = "standalone-1")
        )
        assertTrue(standalone is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (standalone as DomainResult.Failure).code)

        // Configure BISI: 1 visit -> reward, max free = 20 ml
        promoRepo.updateLoyaltyConfig(
            owner,
            UpdateLoyaltyConfigInput(false, 10_000L, 1L, 0L, null, 0L, null, true, 1, bisiMaxFreeRefillMl = 20)
        )
        val earnTx = checkoutSingleRefill(cashier, fillMl = 10, paymentAmount = 20_000L, attemptKey = "b2-earn", customerId = member.id)
        assertTrue(earnTx.bisiRewardEarned)

        // Over-limit refill: 30 ml @ 2.000/ml -> 20 ml FREE (Rp 0) + 10 ml PAID EXCESS (Rp 20.000)
        val stockBefore = remainingStock(invSeedId)
        val splitCart = (GetOrCreateActiveCartUseCase(cartRepo, clock).execute(cashier) as DomainResult.Success).data
        assertTrue(
            AddCartLineUseCase(cartRepo, clock).execute(
                cashier,
                AddCartLineInput(splitCart.id, refillProdId, invSeedId, SaleItemType.REFILL, 1, Rupiah(2_000L), containerCapacityMl = 30, actualFillMl = 30)
            ) is DomainResult.Success
        )
        val splitTx = (CheckoutCartUseCase(checkoutRepo).execute(
            cashier,
            CheckoutCartInput(
                cartId = splitCart.id,
                checkoutAttemptId = "b2-split-checkout",
                customerId = member.id,
                payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(20_000L))),
                redeemBisiReward = true
            )
        ) as DomainResult.Success).data

        assertTrue(splitTx.bisiRewardRedeemed)
        assertEquals(20, splitTx.bisiMaxFreeRefillMlSnapshot)
        assertEquals(20, splitTx.bisiFreeRefillMl)
        assertEquals(10, splitTx.bisiPaidExcessMl)
        assertEquals(60_000L, splitTx.grossTotal.amount)
        assertEquals(40_000L, splitTx.discountTotal.amount)
        assertEquals(20_000L, splitTx.grandTotal.amount)
        assertEquals(2, splitTx.lines.size)
        assertEquals(0L, splitTx.lines.first { it.netTotal.amount == 0L }.netTotal.amount)
        assertEquals(20_000L, splitTx.lines.first { it.netTotal.amount > 0L }.netTotal.amount)
        assertEquals(stockBefore - 30, remainingStock(invSeedId))

        // Replay MUST stay idempotent
        val replay = (CheckoutCartUseCase(checkoutRepo).execute(
            cashier,
            CheckoutCartInput(
                cartId = splitCart.id,
                checkoutAttemptId = "b2-split-checkout",
                customerId = member.id,
                payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(20_000L))),
                redeemBisiReward = true
            )
        ) as DomainResult.Success).data
        assertTrue(replay.isIdempotentReplay)
        assertEquals(20, replay.bisiMaxFreeRefillMlSnapshot)
        assertEquals(20, replay.bisiFreeRefillMl)
        assertEquals(10, replay.bisiPaidExcessMl)
        assertEquals(stockBefore - 30, remainingStock(invSeedId))

        // Changing OWNER config later MUST NOT mutate historical snapshots
        promoRepo.updateLoyaltyConfig(
            owner,
            UpdateLoyaltyConfigInput(false, 10_000L, 1L, 0L, null, 0L, null, true, 1, bisiMaxFreeRefillMl = 50)
        )
        val ledgerRow = database.promotionLoyaltyDao().getRedeemedRewardByTransaction(tenantA.value, splitTx.transactionId)!!
        assertEquals(20, ledgerRow.bisiMaxFreeRefillMlSnapshot)
        assertEquals(20, ledgerRow.freeRefillMlSnapshot)
        assertEquals(30, ledgerRow.totalRefillMlSnapshot)
        assertEquals(10, ledgerRow.paidExcessMlSnapshot)
    }

    @Test
    fun bloq3_minRefillMlUsesActualFillMlAcrossMultipleRefillLines() = runBlocking {
        val owner = ownerSession(tenantA, ownerA, deviceA)
        val cashier = cashierSession(tenantA, cashierA, deviceA)
        openCashSession(cashier)

        promoRepo.savePromotionRule(
            owner,
            SavePromotionRuleInput(
                name = "Diskon Min 30ml",
                promotionType = PromotionType.FIXED_DISCOUNT,
                conditions = PromotionConditions(minRefillMl = 30),
                benefit = PromotionBenefit(fixedAmountRupiah = 5_000L),
                startsAtEpochMillis = now - 1000L
            )
        )

        // 2 refill lines of 10 ml each -> total 20 ml (< 30 ml), quantity = 2 -> MUST NOT apply
        val cartUnder = (GetOrCreateActiveCartUseCase(cartRepo, clock).execute(cashier) as DomainResult.Success).data
        assertTrue(
            AddCartLineUseCase(cartRepo, clock).execute(
                cashier,
                AddCartLineInput(cartUnder.id, refillProdId, invSeedId, SaleItemType.REFILL, 1, Rupiah(2_000L), containerCapacityMl = 30, actualFillMl = 10)
            ) is DomainResult.Success
        )
        assertTrue(
            AddCartLineUseCase(cartRepo, clock).execute(
                cashier,
                AddCartLineInput(cartUnder.id, refill2ProdId, invSeed2Id, SaleItemType.REFILL, 1, Rupiah(2_000L), containerCapacityMl = 30, actualFillMl = 10)
            ) is DomainResult.Success
        )
        val txUnder = (CheckoutCartUseCase(checkoutRepo).execute(
            cashier,
            CheckoutCartInput(cartUnder.id, "b3-under-30ml", payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(40_000L))))
        ) as DomainResult.Success).data
        assertEquals(0L, txUnder.discountTotal.amount)
        assertTrue(txUnder.promotionApplications.isEmpty())

        // 15 ml + 20 ml = 35 ml (>= 30 ml) -> MUST apply 5.000 discount
        val cartOver = (GetOrCreateActiveCartUseCase(cartRepo, clock).execute(cashier) as DomainResult.Success).data
        assertTrue(
            AddCartLineUseCase(cartRepo, clock).execute(
                cashier,
                AddCartLineInput(cartOver.id, refillProdId, invSeedId, SaleItemType.REFILL, 1, Rupiah(2_000L), containerCapacityMl = 30, actualFillMl = 15)
            ) is DomainResult.Success
        )
        assertTrue(
            AddCartLineUseCase(cartRepo, clock).execute(
                cashier,
                AddCartLineInput(cartOver.id, refill2ProdId, invSeed2Id, SaleItemType.REFILL, 1, Rupiah(2_000L), containerCapacityMl = 30, actualFillMl = 20)
            ) is DomainResult.Success
        )
        val txOver = (CheckoutCartUseCase(checkoutRepo).execute(
            cashier,
            CheckoutCartInput(cartOver.id, "b3-over-30ml", payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(65_000L))))
        ) as DomainResult.Success).data
        assertEquals(5_000L, txOver.discountTotal.amount)
        assertEquals(65_000L, txOver.grandTotal.amount)
        assertEquals(listOf("Diskon Min 30ml"), txOver.promotionApplications.map { it.promotionNameSnapshot })
    }

    @Test
    fun bloq4_rejectsLabelOnlyPromo_bonusItemDeductsFifoStock_andGrantsBonusPoints() = runBlocking {
        val owner = ownerSession(tenantA, ownerA, deviceA)
        val cashier = cashierSession(tenantA, cashierA, deviceA)
        openCashSession(cashier)

        // Label-only / zero-benefit promos MUST be rejected on save
        assertEquals(
            ErrorCode.VALIDATION_ERROR,
            (promoRepo.savePromotionRule(
                owner,
                SavePromotionRuleInput(
                    name = "Label Saja",
                    promotionType = PromotionType.MIN_PURCHASE_GIFT,
                    conditions = PromotionConditions(minSubtotalRupiah = 20_000L),
                    benefit = PromotionBenefit(bonusLabel = "Stiker Gratis"),
                    startsAtEpochMillis = now - 1000L
                )
            ) as DomainResult.Failure).code
        )
        assertEquals(
            ErrorCode.VALIDATION_ERROR,
            (promoRepo.savePromotionRule(
                owner,
                SavePromotionRuleInput(
                    name = "Nol Rupiah",
                    promotionType = PromotionType.FIXED_DISCOUNT,
                    conditions = PromotionConditions(),
                    benefit = PromotionBenefit(fixedAmountRupiah = 0L),
                    startsAtEpochMillis = now - 1000L
                )
            ) as DomainResult.Failure).code
        )

        // Real MIN_PURCHASE_GIFT granting 1 unit bottleProdId + STACKABLE LOYALTY_REWARD granting +10 bonus points
        val giftRule = (promoRepo.savePromotionRule(
            owner,
            SavePromotionRuleInput(
                name = "Gratis Botol 30ml",
                promotionType = PromotionType.MIN_PURCHASE_GIFT,
                conditions = PromotionConditions(minSubtotalRupiah = 20_000L),
                benefit = PromotionBenefit(
                    bonusProductId = bottleProdId.value,
                    bonusQuantityUnits = 1,
                    bonusLabel = "Botol 30ml Gratis"
                ),
                stackingPolicy = StackingPolicy.NON_STACKABLE,
                startsAtEpochMillis = now - 1000L
            )
        ) as DomainResult.Success).data
        promoRepo.savePromotionRule(
            owner,
            SavePromotionRuleInput(
                name = "Bonus Poin Member",
                promotionType = PromotionType.LOYALTY_REWARD,
                conditions = PromotionConditions(minSubtotalRupiah = 20_000L, registeredCustomerOnly = true),
                benefit = PromotionBenefit(rewardPointsBonus = 10L),
                stackingPolicy = StackingPolicy.STACKABLE,
                startsAtEpochMillis = now - 1000L
            )
        )

        val member = (customerRepo.createCustomer(owner, CreateCustomerInput(name = "Lina")) as DomainResult.Success).data
        val bottleStockBefore = remainingStock(invBottleId)
        val tx = checkoutSingleRefill(cashier, fillMl = 15, paymentAmount = 30_000L, attemptKey = "b4-gift-pts", customerId = member.id)
        // Bonus bottle added as Rp 0 sale_line and deducted FIFO from invBottleId
        assertEquals(bottleStockBefore - 1, remainingStock(invBottleId))
        assertTrue(tx.lines.any { it.productId == bottleProdId && it.netTotal.amount == 0L })
        // Member received +10 bonus points (even when base spend pointsEnabled=false)
        assertEquals(10L, tx.earnedLoyaltyPoints)
        assertEquals(10L, database.promotionLoyaltyDao().getPointBalance(tenantA.value, member.id))

        // Deactivate bottle rule, enable FREE_REFILL bonusQuantityMl = 5 (reduces Rp by 5 * 2.000 = 10.000)
        promoRepo.setPromotionRuleActive(owner, giftRule.id, false)
        promoRepo.savePromotionRule(
            owner,
            SavePromotionRuleInput(
                name = "Gratis 5ml",
                promotionType = PromotionType.FREE_REFILL,
                conditions = PromotionConditions(minRefillMl = 15),
                benefit = PromotionBenefit(bonusQuantityMl = 5),
                stackingPolicy = StackingPolicy.NON_STACKABLE,
                startsAtEpochMillis = now - 1000L
            )
        )
        // 15 ml @ 2.000/ml = 30.000 gross -> -10.000 discount -> 20.000 grandTotal, guest gets 0 bonus points
        val guestTx = checkoutSingleRefill(cashier, fillMl = 15, paymentAmount = 20_000L, attemptKey = "b4-free-5ml", customerId = null)
        assertEquals(10_000L, guestTx.discountTotal.amount)
        assertEquals(20_000L, guestTx.grandTotal.amount)
        assertEquals(0L, guestTx.earnedLoyaltyPoints)
    }

    @Test
    fun authorizationAndTenantIsolation_enforcedStrictly() = runBlocking {
        val ownerA = ownerSession(tenantA, ownerA, deviceA)
        val cashierA = cashierSession(tenantA, cashierA, deviceA)
        val ownerB = ownerSession(tenantB, ownerB, deviceB)

        val memberA = (customerRepo.createCustomer(ownerA, CreateCustomerInput(name = "Member A")) as DomainResult.Success).data

        // CASHIER cannot configure promos, loyalty config, or adjust points
        assertEquals(
            ErrorCode.PERMISSION_DENIED,
            (promoRepo.savePromotionRule(
                cashierA,
                SavePromotionRuleInput(
                    name = "Ilegal",
                    promotionType = PromotionType.FIXED_DISCOUNT,
                    conditions = PromotionConditions(),
                    benefit = PromotionBenefit(fixedAmountRupiah = 1000L),
                    startsAtEpochMillis = now
                )
            ) as DomainResult.Failure).code
        )
        assertEquals(
            ErrorCode.PERMISSION_DENIED,
            (promoRepo.updateLoyaltyConfig(
                cashierA,
                UpdateLoyaltyConfigInput(true, 1000L, 1L, 0L, null, 0L, null, true)
            ) as DomainResult.Failure).code
        )
        assertEquals(
            ErrorCode.PERMISSION_DENIED,
            (promoRepo.adjustLoyaltyPoints(cashierA, ManualPointAdjustmentInput(memberA.id, 10L, "Ilegal", "k1")) as DomainResult.Failure).code
        )
        assertEquals(
            ErrorCode.PERMISSION_DENIED,
            (promoRepo.redeemBisiReward(cashierA, RedeemBisiRewardInput(memberA.id, "Ilegal", "k2")) as DomainResult.Failure).code
        )

        // Tenant B cannot see or mutate Tenant A data
        val ruleA = (promoRepo.savePromotionRule(
            ownerA,
            SavePromotionRuleInput(
                name = "Promo A",
                promotionType = PromotionType.FIXED_DISCOUNT,
                conditions = PromotionConditions(),
                benefit = PromotionBenefit(fixedAmountRupiah = 2000L),
                startsAtEpochMillis = now
            )
        ) as DomainResult.Success).data
        assertTrue((promoRepo.listPromotionRules(ownerB) as DomainResult.Success).data.isEmpty())
        assertEquals(ErrorCode.TENANT_MISMATCH, (promoRepo.setPromotionRuleActive(ownerB, ruleA.id, false) as DomainResult.Failure).code)
        assertEquals(ErrorCode.CUSTOMER_NOT_FOUND, (promoRepo.getCustomerLoyaltySummary(ownerB, memberA.id) as DomainResult.Failure).code)
    }

    private suspend fun openCashSession(session: SessionContext): String {
        val open = OpenCashSessionUseCase(cashRepo).execute(
            session,
            OpenCashSessionInput(openingCash = Rupiah(100_000L))
        )
        return (open as DomainResult.Success).data.id
    }

    private suspend fun checkoutSingleRefill(
        session: SessionContext,
        fillMl: Int,
        paymentAmount: Long,
        attemptKey: String,
        customerId: String? = null
    ) = (CheckoutCartUseCase(checkoutRepo).execute(
        session,
        CheckoutCartInput(
            cartId = (GetOrCreateActiveCartUseCase(cartRepo, clock).execute(session) as DomainResult.Success).data.also { cart ->
                val added = AddCartLineUseCase(cartRepo, clock).execute(
                    session,
                    AddCartLineInput(
                        cartId = cart.id,
                        productId = refillProdId,
                        inventoryItemId = invSeedId,
                        itemType = SaleItemType.REFILL,
                        quantity = 1,
                        unitPriceSnapshot = Rupiah(2_000L),
                        containerCapacityMl = 30,
                        actualFillMl = fillMl
                    )
                )
                assertTrue("AddCartLine failed: $added", added is DomainResult.Success)
            }.id,
            checkoutAttemptId = attemptKey,
            customerId = customerId,
            payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(paymentAmount)))
        )
    ) as DomainResult.Success).data

    private suspend fun seedBaseData() {
        val db = database
        db.tenantCoreDao().insertTenant(TenantEntity(tenantA.value, "TA", "Parfum Jaya", "Owner A", "0812000", TenantStatus.ACTIVE, now, now, now))
        db.tenantCoreDao().insertTenant(TenantEntity(tenantB.value, "TB", "Parfum B", "Owner B", "0812001", TenantStatus.ACTIVE, now, now, now))
        db.onboardingLicenseDao().insertStoreProfile(StoreProfileEntity("sp-a", tenantA.value, "Jl. Mawar 1", "021555", "0812000", "Parfum Jaya", now, now))
        db.tenantCoreDao().insertUser(AppUserEntity(ownerA.value, tenantA.value, "Owner A", UserRole.OWNER, 1, now, now))
        db.tenantCoreDao().insertUser(AppUserEntity(cashierA.value, tenantA.value, "Kasir A", UserRole.CASHIER, 1, now, now))
        db.tenantCoreDao().insertUser(AppUserEntity(ownerB.value, tenantB.value, "Owner B", UserRole.OWNER, 1, now, now))
        db.onboardingLicenseDao().insertDeviceBinding(DeviceBindingEntity("db-a", tenantA.value, deviceA.value, "ACTIVE", now, null, "AUTH-A", now))
        db.onboardingLicenseDao().insertDeviceBinding(DeviceBindingEntity("db-b", tenantB.value, deviceB.value, "ACTIVE", now, null, "AUTH-B", now))
        db.onboardingLicenseDao().insertLicenseState(
            LicenseStateEntity("ls-a", tenantA.value, PlanCode.BIASA, SubscriptionStatus.ACTIVE, null, null, now - 10_000L, now + 86_400_000L * 30, now + 86_400_000L * 37, 0, now, now, 1L, null, null, 0, now)
        )
        db.onboardingLicenseDao().insertLicenseState(
            LicenseStateEntity("ls-b", tenantB.value, PlanCode.BIASA, SubscriptionStatus.ACTIVE, null, null, now - 10_000L, now + 86_400_000L * 30, now + 86_400_000L * 37, 0, now, now, 1L, null, null, 0, now)
        )

        // Products & stock: 2 refill seeds (@ 2.000/ml) + 1 bottle (@ 15.000)
        db.catalogStockCoreDao().insertProduct(ProductCatalogEntity(refillProdId.value, tenantA.value, "FRAGRANCE", "Aroma Oud", "Parfum", 1, now, now))
        db.catalogStockCoreDao().insertProduct(ProductCatalogEntity(refill2ProdId.value, tenantA.value, "FRAGRANCE", "Aroma Vanilla", "Parfum", 1, now, now))
        db.catalogStockCoreDao().insertProduct(ProductCatalogEntity(bottleProdId.value, tenantA.value, "BOTTLE", "Botol 30ml", "Lokal", 1, now, now))

        db.catalogStockCoreDao().insertInventoryItem(InventoryItemEntity(invSeedId.value, tenantA.value, refillProdId.value, "Bibit Oud", "SEED", "ML", 0, 1, now, now))
        db.catalogStockCoreDao().insertInventoryItem(InventoryItemEntity(invSeed2Id.value, tenantA.value, refill2ProdId.value, "Bibit Vanilla", "SEED", "ML", 0, 1, now, now))
        db.catalogStockCoreDao().insertInventoryItem(InventoryItemEntity(invBottleId.value, tenantA.value, bottleProdId.value, "Botol 30ml", "BOTTLE", "UNIT", 0, 1, now, now))

        db.catalogStockCoreDao().insertItemPricing(ItemPricingEntity("pr-r1", tenantA.value, refillProdId.value, invSeedId.value, "SEED_SELL_PER_ML", 2_000L, now - 1000L, null, 1, now))
        db.catalogStockCoreDao().insertItemPricing(ItemPricingEntity("pr-r2", tenantA.value, refill2ProdId.value, invSeed2Id.value, "SEED_SELL_PER_ML", 2_000L, now - 1000L, null, 1, now))
        db.catalogStockCoreDao().insertItemPricing(ItemPricingEntity("pr-b1", tenantA.value, bottleProdId.value, invBottleId.value, "UNIT_SELL", 15_000L, now - 1000L, null, 1, now))

        db.catalogStockCoreDao().insertPurchase(PurchaseEntity("pur-1", tenantA.value, "PUR-001", null, null, now, 0L, null, ownerA.value, now, "POSTED"))
        seedBatch("pl-1", "batch-s1", "led-s1", invSeedId.value, 500, "ML", 500_000L)
        seedBatch("pl-2", "batch-s2", "led-s2", invSeed2Id.value, 500, "ML", 500_000L)
        seedBatch("pl-3", "batch-b1", "led-b1", invBottleId.value, 20, "UNIT", 100_000L)
    }

    private suspend fun seedBatch(plId: String, batchId: String, ledgerId: String, itemId: String, qty: Int, unit: String, cost: Long) {
        val db = database
        db.catalogStockCoreDao().insertPurchaseLine(PurchaseLineEntity(plId, tenantA.value, "pur-1", itemId, qty, unit, cost, 0L, cost, now))
        val unitCost = BigInteger.valueOf(cost)
            .multiply(BigInteger.valueOf(InventoryCostConstants.COST_SCALE))
            .divide(BigInteger.valueOf(qty.toLong()))
            .longValueExact()
        db.catalogStockCoreDao().insertInventoryBatch(
            InventoryBatchEntity(batchId, tenantA.value, itemId, plId, now, null, qty, qty, unit, cost, unitCost, cost, now)
        )
        db.catalogStockCoreDao().insertInventoryLedger(
            InventoryLedgerEntity(ledgerId, tenantA.value, itemId, batchId, "PURCHASE_IN", qty, "PURCHASE_LINE", plId, null, "Init", ownerA.value, now, "init-$ledgerId")
        )
    }

    private fun ownerSession(tenantId: TenantId, userId: UserId, deviceId: DeviceId) = SessionContext(
        tenantId = tenantId,
        userId = userId,
        role = UserRole.OWNER,
        deviceId = deviceId,
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.OWNER),
        isAuthenticated = true,
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.BIASA,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION", "LOCAL_CATALOG", "VIEW_HISTORY", "VIEW_REPORTS"),
            clockAnomaly = false,
            verifiedAtEpochMillis = now
        )
    )

    private fun cashierSession(tenantId: TenantId, userId: UserId, deviceId: DeviceId) = SessionContext(
        tenantId = tenantId,
        userId = userId,
        role = UserRole.CASHIER,
        deviceId = deviceId,
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.CASHIER),
        isAuthenticated = true,
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.BIASA,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION", "LOCAL_CATALOG", "VIEW_HISTORY"),
            clockAnomaly = false,
            verifiedAtEpochMillis = now
        )
    )

    private fun remainingStock(itemId: InventoryItemId): Int {
        return database.openHelper.readableDatabase.query(
            "SELECT COALESCE(SUM(remaining_quantity), 0) FROM inventory_batch WHERE tenant_id = ? AND inventory_item_id = ?",
            arrayOf(tenantA.value, itemId.value)
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
    }
}
