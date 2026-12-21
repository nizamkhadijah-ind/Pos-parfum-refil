package com.sumberbarokah.posparfumrefill.domain.discount

import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DiscountCalculatorAndUseCaseTest {

    private val tenantA = TenantId("tenant-a")
    private val tenantB = TenantId("tenant-b")
    private val ownerA = UserId("owner-a")
    private val cashierA = UserId("cashier-a")
    private val prodOud = ProductId("prod-oud")
    private val prodRose = ProductId("prod-rose")
    private val prodBottle = ProductId("prod-bottle")
    private val now = 1_766_500_000_000L

    private fun samplePolicy(
        id: String = "pol-1",
        tenantId: TenantId = tenantA,
        type: DiscountType = DiscountType.FIXED,
        value: Long = 10_000L,
        scope: DiscountTargetScope = DiscountTargetScope.ALL_SUPPORTED_ITEMS,
        targets: Set<ProductId> = emptySet(),
        minSubtotal: Long? = null,
        startsAt: Long = now - 60_000L,
        endsAt: Long? = now + 60_000L,
        isActive: Boolean = true
    ): DiscountPolicyRecord {
        val conditions = DiscountConditions(
            scope = scope,
            targetProductIds = targets,
            minEligibleSubtotal = minSubtotal?.let { Rupiah(it) }
        )
        return DiscountPolicyRecord(
            id = id,
            tenantId = tenantId,
            name = "Promo $id",
            discountType = type,
            value = value,
            conditions = conditions,
            conditionsJson = DiscountConditionsCodec.encodeConditions(conditions),
            startsAtEpochMillis = startsAt,
            endsAtEpochMillis = endsAt,
            isActive = isActive,
            createdBy = ownerA,
            createdAtEpochMillis = startsAt
        )
    }

    private fun sessionFor(role: UserRole, tenantId: TenantId = tenantA): SessionContext {
        val perms = if (role == UserRole.OWNER) {
            PermissionCatalog.defaultPermissionsFor(UserRole.OWNER)
        } else {
            setOf("MANAGE_DISCOUNTS", "CREATE_SALE") // sengaja diberi string agar membuktikan guard role OWNER tetap menolak
        }
        return SessionContext(
            tenantId = tenantId,
            userId = if (role == UserRole.OWNER) ownerA else cashierA,
            role = role,
            deviceId = DeviceId("dev-1"),
            licenseState = LicenseEntitlementSnapshot(
                planCode = PlanCode.BIASA,
                subscriptionStatus = SubscriptionStatus.ACTIVE,
                activeEntitlements = setOf("POS_TRANSACTION", "LOCAL_CATALOG"),
                verifiedAtEpochMillis = now
            ),
            effectivePermissions = perms,
            isAuthenticated = true
        )
    }

    @Test
    fun percentageHalfUpRoundingRoundsHalfUpAndBelowDown() {
        val policy = samplePolicy(type = DiscountType.PERCENTAGE, value = 5L)

        // 10_001 * 5 / 100 = 500.05 -> 500
        val resDown = DiscountCalculator.evaluatePolicy(
            policy = policy,
            expectedTenantId = tenantA,
            cartLines = listOf(DiscountCartLineInput("l1", prodOud, 0, Rupiah(10_001L))),
            nowEpochMillis = now
        )
        assertTrue(resDown is DomainResult.Success)
        assertEquals(500L, (resDown as DomainResult.Success).data.actualDiscount.amount)

        // 10_010 * 5 / 100 = 500.5 -> 501 (half-up)
        val resUp = DiscountCalculator.evaluatePolicy(
            policy = policy,
            expectedTenantId = tenantA,
            cartLines = listOf(DiscountCartLineInput("l1", prodOud, 0, Rupiah(10_010L))),
            nowEpochMillis = now
        )
        assertTrue(resUp is DomainResult.Success)
        assertEquals(501L, (resUp as DomainResult.Success).data.actualDiscount.amount)
    }

    @Test
    fun fixedDiscountCapsAtEligibleSubtotalAndNeverProducesNegativeGrandTotal() {
        val policy = samplePolicy(
            type = DiscountType.FIXED,
            value = 50_000L,
            scope = DiscountTargetScope.SELECTED_PRODUCTS,
            targets = setOf(prodOud)
        )
        val lines = listOf(
            DiscountCartLineInput("l1", prodOud, 0, Rupiah(20_000L)),
            DiscountCartLineInput("l2", prodBottle, 1, Rupiah(15_000L))
        )
        val result = DiscountCalculator.evaluatePolicy(policy, tenantA, lines, now)
        assertTrue(result is DomainResult.Success)
        val eval = (result as DomainResult.Success).data
        assertEquals(20_000L, eval.eligibleSubtotal.amount)
        assertEquals(20_000L, eval.actualDiscount.amount)
        assertEquals(35_000L, eval.totalCartSubtotal.amount)
        assertEquals(15_000L, eval.grandTotalAfterDiscount.amount)

        val allocOud = eval.lineAllocations.first { it.cartLineId == "l1" }
        val allocBottle = eval.lineAllocations.first { it.cartLineId == "l2" }
        assertEquals(20_000L, allocOud.allocatedDiscount.amount)
        assertEquals(0L, allocBottle.allocatedDiscount.amount)
    }

    @Test
    fun largestRemainderBreaksTiesByAscendingLineOrderAndPreservesExactSum() {
        // 3 item sasaran bernilai sama (Rp 10.000), diskon FIXED Rp 100 -> 33,33.. per baris.
        // Sisa sama besar -> bonus +1 Rp wajib diberikan ke lineOrder terkecil (l-first).
        val policy = samplePolicy(
            type = DiscountType.FIXED,
            value = 100L,
            scope = DiscountTargetScope.SELECTED_PRODUCTS,
            targets = setOf(prodOud, prodRose)
        )
        val lines = listOf(
            DiscountCartLineInput("l-third", prodOud, lineOrder = 2, lineSubtotal = Rupiah(10_000L)),
            DiscountCartLineInput("l-first", prodOud, lineOrder = 0, lineSubtotal = Rupiah(10_000L)),
            DiscountCartLineInput("l-non-target", prodBottle, lineOrder = 1, lineSubtotal = Rupiah(25_000L)),
            DiscountCartLineInput("l-second", prodRose, lineOrder = 3, lineSubtotal = Rupiah(10_000L))
        )
        val result = DiscountCalculator.evaluatePolicy(policy, tenantA, lines, now)
        assertTrue(result is DomainResult.Success)
        val eval = (result as DomainResult.Success).data
        assertEquals(100L, eval.actualDiscount.amount)
        assertEquals(100L, eval.lineAllocations.sumOf { it.allocatedDiscount.amount })

        val byId = eval.lineAllocations.associateBy { it.cartLineId }
        assertEquals(34L, byId.getValue("l-first").allocatedDiscount.amount)
        assertEquals(33L, byId.getValue("l-third").allocatedDiscount.amount)
        assertEquals(33L, byId.getValue("l-second").allocatedDiscount.amount)
        assertEquals(0L, byId.getValue("l-non-target").allocatedDiscount.amount)
    }

    @Test
    fun stackingMoreThanOnePolicyIsRejected_TC111() {
        val result = DiscountCalculator.rejectStackingIfNeeded(listOf("pol-1", "pol-2"))
        assertTrue(result is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (result as DomainResult.Failure).code)
    }

    @Test
    fun policyOutsidePeriodOrInactiveOrBelowMinSubtotalIsRejected() {
        val inactive = samplePolicy(isActive = false)
        assertEquals(
            ErrorCode.ITEM_INACTIVE,
            (DiscountCalculator.evaluatePolicy(inactive, tenantA, listOf(DiscountCartLineInput("l1", prodOud, 0, Rupiah(10_000L))), now) as DomainResult.Failure).code
        )

        val notStarted = samplePolicy(startsAt = now + 10_000L, endsAt = now + 50_000L)
        assertTrue(
            DiscountCalculator.evaluatePolicy(notStarted, tenantA, listOf(DiscountCartLineInput("l1", prodOud, 0, Rupiah(10_000L))), now) is DomainResult.Failure
        )

        val expired = samplePolicy(startsAt = now - 50_000L, endsAt = now - 1L)
        assertTrue(
            DiscountCalculator.evaluatePolicy(expired, tenantA, listOf(DiscountCartLineInput("l1", prodOud, 0, Rupiah(10_000L))), now) is DomainResult.Failure
        )

        val minUnmet = samplePolicy(minSubtotal = 50_000L)
        assertTrue(
            DiscountCalculator.evaluatePolicy(minUnmet, tenantA, listOf(DiscountCartLineInput("l1", prodOud, 0, Rupiah(30_000L))), now) is DomainResult.Failure
        )

        val wrongTenant = samplePolicy(tenantId = tenantB)
        assertEquals(
            ErrorCode.TENANT_MISMATCH,
            (DiscountCalculator.evaluatePolicy(wrongTenant, tenantA, listOf(DiscountCartLineInput("l1", prodOud, 0, Rupiah(10_000L))), now) as DomainResult.Failure).code
        )
    }

    @Test
    fun cashierCannotManageDiscountPoliciesInDomain_TC050() = runBlocking {
        val fakeRepo = object : DiscountRepository {
            override suspend fun getAllPolicies(tenantId: TenantId) = error("Must not be called")
            override suspend fun getActivePolicies(tenantId: TenantId) = error("Must not be called")
            override suspend fun getPolicyById(tenantId: TenantId, policyId: String) = error("Must not be called")
            override suspend fun createPolicyAtomic(tenantId: TenantId, actorUserId: UserId, input: CreateDiscountPolicyInput, conditionsJson: String, nowEpochMillis: Long, newPolicyId: String) = error("Must not be called")
            override suspend fun updatePolicyAtomic(tenantId: TenantId, actorUserId: UserId, input: UpdateDiscountPolicyInput, conditionsJson: String, nowEpochMillis: Long) = error("Must not be called")
            override suspend fun deactivatePolicyAtomic(tenantId: TenantId, actorUserId: UserId, policyId: String, nowEpochMillis: Long) = error("Must not be called")
            override suspend fun recordDiscountApplication(tenantId: TenantId, transactionId: String, evaluation: ApplicableDiscountEvaluation, nowEpochMillis: Long, newApplicationId: String) = error("Must not be called")
            override suspend fun getApplicationsByTransaction(tenantId: TenantId, transactionId: String) = error("Must not be called")
        }
        val clock = ClockProvider { now }
        val cashierSession = sessionFor(UserRole.CASHIER)

        val createRes = CreateDiscountPolicyUseCase(fakeRepo, clock).execute(
            cashierSession,
            CreateDiscountPolicyInput(
                name = "Bypass",
                discountType = DiscountType.FIXED,
                value = 5_000L,
                scope = DiscountTargetScope.ALL_SUPPORTED_ITEMS,
                targetProductIds = emptySet(),
                startsAtEpochMillis = now
            )
        )
        assertTrue(createRes is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (createRes as DomainResult.Failure).code)

        val updateRes = UpdateDiscountPolicyUseCase(fakeRepo, clock).execute(
            cashierSession,
            UpdateDiscountPolicyInput(
                policyId = "pol-1",
                name = "Bypass",
                discountType = DiscountType.FIXED,
                value = 5_000L,
                scope = DiscountTargetScope.ALL_SUPPORTED_ITEMS,
                targetProductIds = emptySet(),
                startsAtEpochMillis = now,
                isActive = true
            )
        )
        assertTrue(updateRes is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (updateRes as DomainResult.Failure).code)

        val deactivateRes = DeactivateDiscountPolicyUseCase(fakeRepo, clock).execute(cashierSession, "pol-1")
        assertTrue(deactivateRes is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (deactivateRes as DomainResult.Failure).code)
    }
}
