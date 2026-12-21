package com.sumberbarokah.posparfumrefill.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CartEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CheckoutAttemptEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ProductCatalogEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.SaleTransactionEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantEntity
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.discount.CalculateApplicableDiscountUseCase
import com.sumberbarokah.posparfumrefill.domain.discount.CreateDiscountPolicyInput
import com.sumberbarokah.posparfumrefill.domain.discount.CreateDiscountPolicyUseCase
import com.sumberbarokah.posparfumrefill.domain.discount.DeactivateDiscountPolicyUseCase
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountCartLineInput
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountTargetScope
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountType
import com.sumberbarokah.posparfumrefill.domain.discount.ListDiscountPoliciesUseCase
import com.sumberbarokah.posparfumrefill.domain.discount.UpdateDiscountPolicyInput
import com.sumberbarokah.posparfumrefill.domain.discount.UpdateDiscountPolicyUseCase
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Pengujian integrasi Room untuk T08 — Diskon Dasar OWNER:
 * mencakup TC-050, TC-051, TC-052, TC-109, TC-111, TC-112, dan isolasi tenant.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoomDiscountRepositoryTest {

    private lateinit var context: Context
    private lateinit var dbFile: File
    private lateinit var database: PosParfumDatabase
    private lateinit var repository: RoomDiscountRepository

    private var now = 1_766_500_000_000L
    private val clock = ClockProvider { now }

    private val tenantA = TenantId("tenant-a")
    private val tenantB = TenantId("tenant-b")
    private val ownerA = UserId("owner-a")
    private val cashierA = UserId("cashier-a")
    private val ownerB = UserId("owner-b")

    private val prodOud = ProductId("prod-oud")
    private val prodBottle = ProductId("prod-bottle")

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        dbFile = context.getDatabasePath("t08_discount_test.db")
        dbFile.parentFile?.mkdirs()
        dbFile.delete()
        database = Room.databaseBuilder(context, PosParfumDatabase::class.java, dbFile.name)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .allowMainThreadQueries()
            .build()
        repository = RoomDiscountRepository(database)

        val core = database.tenantCoreDao()
        val catalog = database.catalogStockCoreDao()

        core.insertTenant(TenantEntity(tenantA.value, "TK-A", "Toko A", "Owner A", "08111", TenantStatus.ACTIVE, now, now, now))
        core.insertUser(AppUserEntity(ownerA.value, tenantA.value, "Owner A", UserRole.OWNER, 1, now, now))
        core.insertUser(AppUserEntity(cashierA.value, tenantA.value, "Cashier A", UserRole.CASHIER, 1, now, now))

        core.insertTenant(TenantEntity(tenantB.value, "TK-B", "Toko B", "Owner B", "08222", TenantStatus.ACTIVE, now, now, now))
        core.insertUser(AppUserEntity(ownerB.value, tenantB.value, "Owner B", UserRole.OWNER, 1, now, now))

        catalog.insertProduct(ProductCatalogEntity(prodOud.value, tenantA.value, "FRAGRANCE", "Oud Royal", "House A", 1, now, now))
        catalog.insertProduct(ProductCatalogEntity(prodBottle.value, tenantA.value, "BOTTLE", "Botol 30ml", "Lokal", 1, now, now))
    }

    @After
    fun tearDown() {
        database.close()
        dbFile.delete()
    }

    private fun session(role: UserRole, tenantId: TenantId = tenantA, userId: UserId = ownerA) =
        SessionContext(
            tenantId = tenantId,
            userId = userId,
            role = role,
            deviceId = DeviceId("dev-t08"),
            licenseState = LicenseEntitlementSnapshot(
                planCode = PlanCode.BIASA,
                subscriptionStatus = SubscriptionStatus.ACTIVE,
                activeEntitlements = setOf("POS_TRANSACTION", "LOCAL_CATALOG"),
                verifiedAtEpochMillis = now
            ),
            effectivePermissions = PermissionCatalog.defaultPermissionsFor(role),
            isAuthenticated = true
        )

    @Test
    fun ownerCreatesUpdatesDeactivatesPolicyAndCashierIsDenied_TC050() = runBlocking {
        val owner = session(UserRole.OWNER, tenantA, ownerA)
        val cashier = session(UserRole.CASHIER, tenantA, cashierA)
        val createUc = CreateDiscountPolicyUseCase(repository, clock)
        val updateUc = UpdateDiscountPolicyUseCase(repository, clock)
        val deactivateUc = DeactivateDiscountPolicyUseCase(repository, clock)
        val listUc = ListDiscountPoliciesUseCase(repository)

        val createdRes = createUc.execute(
            owner,
            CreateDiscountPolicyInput(
                name = "Promo Oud",
                discountType = DiscountType.PERCENTAGE,
                value = 10L,
                scope = DiscountTargetScope.SELECTED_PRODUCTS,
                targetProductIds = setOf(prodOud),
                minEligibleSubtotal = 20_000L,
                startsAtEpochMillis = now - 1_000L,
                endsAtEpochMillis = now + 86_400_000L
            )
        )
        assertTrue(createdRes is DomainResult.Success)
        val created = (createdRes as DomainResult.Success).data
        assertEquals(setOf(prodOud), created.conditions.targetProductIds)
        assertEquals(Rupiah(20_000L), created.conditions.minEligibleSubtotal)

        val updatedRes = updateUc.execute(
            owner,
            UpdateDiscountPolicyInput(
                policyId = created.id,
                name = "Promo Oud Updated",
                discountType = DiscountType.FIXED,
                value = 5_000L,
                scope = DiscountTargetScope.SELECTED_PRODUCTS,
                targetProductIds = setOf(prodOud),
                minEligibleSubtotal = 15_000L,
                startsAtEpochMillis = now - 1_000L,
                endsAtEpochMillis = now + 172_800_000L,
                isActive = true
            )
        )
        assertTrue(updatedRes is DomainResult.Success)
        assertEquals("Promo Oud Updated", (updatedRes as DomainResult.Success).data.name)

        // KASIR ditolak membaca admin list maupun mengubah/menonaktifkan.
        assertEquals(ErrorCode.PERMISSION_DENIED, (listUc.execute(cashier) as DomainResult.Failure).code)
        assertEquals(ErrorCode.PERMISSION_DENIED, (deactivateUc.execute(cashier, created.id) as DomainResult.Failure).code)

        val deactivated = deactivateUc.execute(owner, created.id)
        assertTrue(deactivated is DomainResult.Success)
        assertEquals(false, (deactivated as DomainResult.Success).data.isActive)
    }

    @Test
    fun cashierSeesOnlyEligiblePoliciesAndDiscountTargetsSpecificItems_TC051_TC052_TC111() = runBlocking {
        val owner = session(UserRole.OWNER, tenantA, ownerA)
        val cashier = session(UserRole.CASHIER, tenantA, cashierA)
        val createUc = CreateDiscountPolicyUseCase(repository, clock)
        val calcUc = CalculateApplicableDiscountUseCase(repository, clock)

        // Eligible #1: khusus prodOud, min 20k
        val p1 = (createUc.execute(
            owner,
            CreateDiscountPolicyInput(
                name = "Oud 10%",
                discountType = DiscountType.PERCENTAGE,
                value = 10L,
                scope = DiscountTargetScope.SELECTED_PRODUCTS,
                targetProductIds = setOf(prodOud),
                minEligibleSubtotal = 20_000L,
                startsAtEpochMillis = now - 10_000L,
                endsAtEpochMillis = now + 86_400_000L
            )
        ) as DomainResult.Success).data

        // Eligible #2: semua item, fixed 5k
        val p2 = (createUc.execute(
            owner,
            CreateDiscountPolicyInput(
                name = "Hemat 5rb",
                discountType = DiscountType.FIXED,
                value = 5_000L,
                scope = DiscountTargetScope.ALL_SUPPORTED_ITEMS,
                targetProductIds = emptySet(),
                startsAtEpochMillis = now - 10_000L,
                endsAtEpochMillis = now + 86_400_000L
            )
        ) as DomainResult.Success).data

        // Ineligible: periode belum mulai
        createUc.execute(
            owner,
            CreateDiscountPolicyInput(
                name = "Masa Depan",
                discountType = DiscountType.FIXED,
                value = 15_000L,
                scope = DiscountTargetScope.ALL_SUPPORTED_ITEMS,
                targetProductIds = emptySet(),
                startsAtEpochMillis = now + 10_000L,
                endsAtEpochMillis = now + 86_400_000L
            )
        )

        // Ineligible: min subtotal belum tercapai
        createUc.execute(
            owner,
            CreateDiscountPolicyInput(
                name = "Belanja Besar",
                discountType = DiscountType.FIXED,
                value = 20_000L,
                scope = DiscountTargetScope.ALL_SUPPORTED_ITEMS,
                targetProductIds = emptySet(),
                minEligibleSubtotal = 200_000L,
                startsAtEpochMillis = now - 10_000L,
                endsAtEpochMillis = now + 86_400_000L
            )
        )

        val cartLines = listOf(
            DiscountCartLineInput("line-oud", prodOud, 0, Rupiah(30_000L)),
            DiscountCartLineInput("line-bottle", prodBottle, 1, Rupiah(10_000L))
        )

        // TC-052: hanya p1 dan p2 yang tampil sebagai eligible.
        val eligible = (calcUc.listEligiblePolicies(cashier, cartLines) as DomainResult.Success).data
        assertEquals(setOf(p1.id, p2.id), eligible.map { it.policy.id }.toSet())

        // TC-051: KASIR boleh lanjut tanpa diskon.
        val none = calcUc.validateAndCalculateSelectedDiscount(cashier, emptyList(), cartLines)
        assertTrue(none is DomainResult.Success)
        assertNull((none as DomainResult.Success).data)

        // TC-051/052: pilih p1 -> hanya memotong prodOud (10% dari 30.000 = 3.000, botol = 0).
        val selected = (calcUc.validateAndCalculateSelectedDiscount(cashier, listOf(p1.id), cartLines) as DomainResult.Success).data
        assertNotNull(selected)
        assertEquals(3_000L, selected!!.actualDiscount.amount)
        assertEquals(37_000L, selected.grandTotalAfterDiscount.amount)
        assertEquals(0L, selected.lineAllocations.first { it.cartLineId == "line-bottle" }.allocatedDiscount.amount)

        // TC-111: menolak stacking 2 policy eligible sekaligus.
        val stacked = calcUc.validateAndCalculateSelectedDiscount(cashier, listOf(p1.id, p2.id), cartLines)
        assertTrue(stacked is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (stacked as DomainResult.Failure).code)
    }

    @Test
    fun policySnapshotRemainsImmutableAfterPolicyEditAndDeactivation_TC109() = runBlocking {
        val owner = session(UserRole.OWNER, tenantA, ownerA)
        val cashier = session(UserRole.CASHIER, tenantA, cashierA)
        val createUc = CreateDiscountPolicyUseCase(repository, clock)
        val updateUc = UpdateDiscountPolicyUseCase(repository, clock)
        val deactivateUc = DeactivateDiscountPolicyUseCase(repository, clock)
        val calcUc = CalculateApplicableDiscountUseCase(repository, clock)

        val policy = (createUc.execute(
            owner,
            CreateDiscountPolicyInput(
                name = "Promo Awal",
                discountType = DiscountType.FIXED,
                value = 8_000L,
                scope = DiscountTargetScope.SELECTED_PRODUCTS,
                targetProductIds = setOf(prodOud),
                startsAtEpochMillis = now - 10_000L,
                endsAtEpochMillis = now + 86_400_000L
            )
        ) as DomainResult.Success).data

        val cartLines = listOf(DiscountCartLineInput("line-1", prodOud, 0, Rupiah(30_000L)))
        val evaluation = (calcUc.validateAndCalculateSelectedDiscount(cashier, listOf(policy.id), cartLines) as DomainResult.Success).data!!

        // Seed transaksi minimal agar FK discount_application terpenuhi.
        val salesDao = database.salesCoreDao()
        salesDao.insertCart(CartEntity("cart-1", tenantA.value, cashierA.value, "COMPLETED", now, now))
        salesDao.insertCheckoutAttempt(CheckoutAttemptEntity("att-1", tenantA.value, "cart-1", "idem-1", "hash-1", "SUCCEEDED", "tx-1", null, now, now))
        salesDao.insertSaleTransaction(
            SaleTransactionEntity(
                id = "tx-1",
                tenantId = tenantA.value,
                transactionNumber = "TRX-001",
                cartId = "cart-1",
                checkoutAttemptId = "att-1",
                customerId = null,
                customerMemberNumberSnapshot = null,
                customerNameSnapshot = null,
                customerContactSnapshot = null,
                cashierUserId = cashierA.value,
                cashierNameSnapshot = "Cashier A",
                storeNameSnapshot = "Toko A",
                storeAddressSnapshot = null,
                storePhoneSnapshot = null,
                status = "SETTLED",
                grossTotal = 30_000L,
                discountTotal = 8_000L,
                grandTotal = 22_000L,
                settledAt = now,
                createdAt = now
            )
        )

        val savedSnap = (calcUc.recordAppliedDiscountSnapshot(cashier, "tx-1", evaluation) as DomainResult.Success).data

        // OWNER mengubah nama, jenis, nilai lalu menonaktifkan policy.
        updateUc.execute(
            owner,
            UpdateDiscountPolicyInput(
                policyId = policy.id,
                name = "Promo Berubah",
                discountType = DiscountType.PERCENTAGE,
                value = 50L,
                scope = DiscountTargetScope.ALL_SUPPORTED_ITEMS,
                targetProductIds = emptySet(),
                startsAtEpochMillis = now - 10_000L,
                endsAtEpochMillis = now + 86_400_000L,
                isActive = true
            )
        )
        deactivateUc.execute(owner, policy.id)

        // Histori snapshot tetap identik.
        val history = (repository.getApplicationsByTransaction(tenantA, "tx-1") as DomainResult.Success).data
        assertEquals(1, history.size)
        val snap = history.first()
        assertEquals(savedSnap.id, snap.id)
        assertEquals("Promo Awal", snap.policyNameSnapshot)
        assertEquals(DiscountType.FIXED, snap.discountTypeSnapshot)
        assertEquals(8_000L, snap.valueSnapshot)
        assertEquals(Rupiah(8_000L), snap.actualDiscount)
        assertTrue(snap.conditionsSnapshotJson.orEmpty().contains("line-1"))
    }

    @Test
    fun revalidationRejectsPolicyDeactivatedOrExpiredAfterSelection_TC112() = runBlocking {
        val owner = session(UserRole.OWNER, tenantA, ownerA)
        val cashier = session(UserRole.CASHIER, tenantA, cashierA)
        val createUc = CreateDiscountPolicyUseCase(repository, clock)
        val deactivateUc = DeactivateDiscountPolicyUseCase(repository, clock)
        val calcUc = CalculateApplicableDiscountUseCase(repository, clock)

        val policy = (createUc.execute(
            owner,
            CreateDiscountPolicyInput(
                name = "Kilat",
                discountType = DiscountType.FIXED,
                value = 5_000L,
                scope = DiscountTargetScope.ALL_SUPPORTED_ITEMS,
                targetProductIds = emptySet(),
                startsAtEpochMillis = now - 1_000L,
                endsAtEpochMillis = now + 5_000L
            )
        ) as DomainResult.Success).data

        val cartLines = listOf(DiscountCartLineInput("l1", prodOud, 0, Rupiah(30_000L)))
        assertTrue(calcUc.listEligiblePolicies(cashier, cartLines) is DomainResult.Success)

        // Lewati masa berlaku sebelum validasi ulang checkout.
        now += 10_000L
        val expiredReval = calcUc.validateAndCalculateSelectedDiscount(cashier, listOf(policy.id), cartLines)
        assertTrue(expiredReval is DomainResult.Failure)

        // Kembalikan jam namun nonaktifkan policy.
        now -= 10_000L
        deactivateUc.execute(owner, policy.id)
        val deactivatedReval = calcUc.validateAndCalculateSelectedDiscount(cashier, listOf(policy.id), cartLines)
        assertTrue(deactivatedReval is DomainResult.Failure)
        assertEquals(ErrorCode.ITEM_INACTIVE, (deactivatedReval as DomainResult.Failure).code)
    }

    @Test
    fun policiesAreIsolatedPerTenant() = runBlocking {
        val ownerASession = session(UserRole.OWNER, tenantA, ownerA)
        val ownerBSession = session(UserRole.OWNER, tenantB, ownerB)
        val createUc = CreateDiscountPolicyUseCase(repository, clock)
        val listUc = ListDiscountPoliciesUseCase(repository)
        val calcUc = CalculateApplicableDiscountUseCase(repository, clock)

        val policyA = (createUc.execute(
            ownerASession,
            CreateDiscountPolicyInput(
                name = "Eksklusif A",
                discountType = DiscountType.FIXED,
                value = 5_000L,
                scope = DiscountTargetScope.ALL_SUPPORTED_ITEMS,
                targetProductIds = emptySet(),
                startsAtEpochMillis = now - 1_000L
            )
        ) as DomainResult.Success).data

        val listB = (listUc.execute(ownerBSession) as DomainResult.Success).data
        assertTrue(listB.isEmpty())

        val crossApply = calcUc.validateAndCalculateSelectedDiscount(
            ownerBSession,
            listOf(policyA.id),
            listOf(DiscountCartLineInput("l1", prodOud, 0, Rupiah(20_000L)))
        )
        assertTrue(crossApply is DomainResult.Failure)
    }
}
