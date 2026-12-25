package com.sumberbarokah.posparfumrefill.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryItemEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.UserCredentialEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.UserPermissionEntity
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.LockoutPolicy
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.inventory.RecordPurchaseInput
import com.sumberbarokah.posparfumrefill.domain.inventory.RecordPurchaseLineInput
import com.sumberbarokah.posparfumrefill.domain.inventory.RecordPurchaseUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.ApproveNonSaleStockOutInput
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.ApproveNonSaleStockOutUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.ListNonSaleStockOutsUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.NonSaleStockOutCategory
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.NonSaleStockOutConstants
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.NonSaleStockOutStatus
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.RecordNonSaleStockOutInput
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.RecordNonSaleStockOutUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.RejectNonSaleStockOutInput
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.RejectNonSaleStockOutUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.RequestNonSaleStockOutInput
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.RequestNonSaleStockOutUseCase
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.platform.security.Pbkdf2PinHasher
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
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Pengujian unit & integrasi Room T18 Non-Sale Stock Out (TC-099, semua kategori PRD,
 * FIFO multi-batch + HPP integer, tanpa sale/payment palsu, rollback stok kurang,
 * reject, idempotensi, permission, cost redaction, tenant isolation).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoomNonSaleStockOutRepositoryTest {

    private lateinit var context: Context
    private lateinit var db: PosParfumDatabase
    private lateinit var pinHasher: Pbkdf2PinHasher
    private lateinit var receivingUseCase: RecordPurchaseUseCase
    private lateinit var nonSaleRepo: RoomNonSaleStockOutRepository
    private lateinit var requestUseCase: RequestNonSaleStockOutUseCase
    private lateinit var approveUseCase: ApproveNonSaleStockOutUseCase
    private lateinit var recordUseCase: RecordNonSaleStockOutUseCase
    private lateinit var rejectUseCase: RejectNonSaleStockOutUseCase
    private lateinit var listUseCase: ListNonSaleStockOutsUseCase

    private val idCounter = AtomicInteger(0)
    private val clockMillis = AtomicLong(1_767_100_000_000L)

    private val tenantA = "t-ns-a"
    private val tenantB = "t-ns-b"
    private val ownerA = "u-ns-owner-a"
    private val staffA = "u-ns-staff-a"
    private val cashierNoPermA = "u-ns-cashier-noperm-a"
    private val ownerB = "u-ns-owner-b"
    private val ownerPinA = "258369"
    private val ownerPinB = "741852"

    private val itemSeed = "item-ns-seed"
    private val itemTenantB = "item-ns-b"

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        idCounter.set(0)
        clockMillis.set(1_767_100_000_000L)
        db = Room.inMemoryDatabaseBuilder(context, PosParfumDatabase::class.java)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .build()
        pinHasher = Pbkdf2PinHasher()
        val clock = ClockProvider { clockMillis.get() }
        val idGen = { "t18-ns-${idCounter.incrementAndGet()}" }

        receivingUseCase = RecordPurchaseUseCase(RoomPurchaseReceivingRepository(db, clock, idGen))
        nonSaleRepo = RoomNonSaleStockOutRepository(db, pinHasher, clock, LockoutPolicy(), idGen)
        requestUseCase = RequestNonSaleStockOutUseCase(nonSaleRepo)
        approveUseCase = ApproveNonSaleStockOutUseCase(nonSaleRepo)
        recordUseCase = RecordNonSaleStockOutUseCase(nonSaleRepo)
        rejectUseCase = RejectNonSaleStockOutUseCase(nonSaleRepo)
        listUseCase = ListNonSaleStockOutsUseCase(nonSaleRepo)

        seedBaseData()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun tc099_twoStepApprovalPostsFifoNonSaleOutWithoutCreatingFakeSaleOrPayment() = runBlocking {
        // Two FIFO batches: batch 1 = 10 ml @ Rp2.000/ml (20.000), batch 2 = 20 ml @ Rp3.000/ml (60.000)
        seedPurchase(itemSeed, 10, UnitType.ML, 20_000L, "pur-ns-b1", 1_766_900_000_000L)
        seedPurchase(itemSeed, 20, UnitType.ML, 60_000L, "pur-ns-b2", 1_766_950_000_000L)

        // Staff requests 15 ml DAMAGED_SPILL -> does NOT change stock yet
        clockMillis.set(1_767_101_000_000L)
        val reqRes = requestUseCase(
            staffSessionWithPerm(),
            RequestNonSaleStockOutInput(
                idempotencyKey = "ns-req-099",
                inventoryItemId = itemSeed,
                quantity = 15,
                reasonCategory = NonSaleStockOutCategory.DAMAGED_SPILL,
                reasonDetail = "Tumpah saat pengisian botol tester"
            )
        ) as DomainResult.Success
        val reqId = reqRes.data.id
        assertEquals(NonSaleStockOutStatus.PENDING_APPROVAL, reqRes.data.status)
        assertNull(reqRes.data.ledgerId)
        assertEquals(30L, balanceOf(tenantA, itemSeed))

        // Staff cannot approve
        val deniedApprove = approveUseCase(
            staffSessionWithPerm(),
            ApproveNonSaleStockOutInput("ns-staff-approve", reqId, ownerPinA.toCharArray())
        )
        assertTrue(deniedApprove is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (deniedApprove as DomainResult.Failure).code)

        // OWNER approves with PIN -> FIFO takes 10 ml (20.000) + 5 ml (15.000) = Rp35.000
        clockMillis.set(1_767_102_000_000L)
        val approved = approveUseCase(
            ownerSession(),
            ApproveNonSaleStockOutInput("ns-approve-099", reqId, ownerPinA.toCharArray())
        ) as DomainResult.Success

        assertEquals(NonSaleStockOutStatus.APPROVED, approved.data.record.status)
        assertEquals(NonSaleStockOutConstants.MOVEMENT_TYPE_NON_SALE_OUT, approved.data.ledger.movementType)
        assertEquals(-15, approved.data.ledger.quantityDelta)
        assertEquals(ownerA, approved.data.record.approvedBy?.value)
        assertEquals(staffA, approved.data.record.requestedBy.value)
        assertEquals(approved.data.ledger.id, approved.data.record.ledgerId)
        assertEquals(2, approved.data.allocations.size)
        assertEquals(35_000L, approved.data.totalAllocatedCostIdr)
        assertEquals(15L, balanceOf(tenantA, itemSeed))

        // ZERO fake sale_transaction or payment created
        assertEquals(0, rowCount("sale_transaction", tenantA))
        assertEquals(0, rowCount("payment", tenantA))

        // Staff listing MUST redact cost because staff lacks VIEW_COST_PRICE
        val staffList = listUseCase(staffSessionWithPerm()) as DomainResult.Success
        assertNull(staffList.data.single().totalAllocatedCostIdr)

        // OWNER listing shows FIFO allocated cost
        val ownerList = listUseCase(ownerSession()) as DomainResult.Success
        assertEquals(35_000L, ownerList.data.single().totalAllocatedCostIdr)

        // Idempotent replay does NOT double-deduct stock
        val replay = approveUseCase(
            ownerSession(),
            ApproveNonSaleStockOutInput("ns-approve-099", reqId, ownerPinA.toCharArray())
        ) as DomainResult.Success
        assertTrue(replay.data.isIdempotentReplay)
        assertEquals(15L, balanceOf(tenantA, itemSeed))
    }

    @Test
    fun allFiveCategoriesAndValidationAndInsufficientStockRollbackWork() = runBlocking {
        seedPurchase(itemSeed, 25, UnitType.ML, 50_000L, "pur-ns-all", 1_766_900_000_000L)

        // Blank reason rejected
        val blankReason = requestUseCase(
            ownerSession(),
            RequestNonSaleStockOutInput("ns-blank", itemSeed, 1, NonSaleStockOutCategory.LOST, "   ")
        )
        assertTrue(blankReason is DomainResult.Failure)
        assertEquals(ErrorCode.FIELD_REQUIRED, (blankReason as DomainResult.Failure).code)

        // Non-positive qty rejected
        val zeroQty = requestUseCase(
            ownerSession(),
            RequestNonSaleStockOutInput("ns-zero", itemSeed, 0, NonSaleStockOutCategory.OTHER, "Tes")
        )
        assertTrue(zeroQty is DomainResult.Failure)

        // All 5 categories succeed via direct OWNER record (5 x 2 = 10 ml out, leaving 15 ml)
        NonSaleStockOutCategory.entries.forEachIndexed { idx, cat ->
            val res = recordUseCase(
                ownerSession(),
                RecordNonSaleStockOutInput(
                    idempotencyKey = "ns-cat-$idx",
                    inventoryItemId = itemSeed,
                    quantity = 2,
                    reasonCategory = cat,
                    reasonDetail = "Uji kategori ${cat.displayLabel}",
                    ownerPin = ownerPinA.toCharArray()
                )
            )
            assertTrue("Expected success for $cat", res is DomainResult.Success)
            assertEquals(cat, (res as DomainResult.Success).data.record.reasonCategory)
            assertNotNull(res.data.record.ledgerId)
        }
        assertEquals(15L, balanceOf(tenantA, itemSeed))

        // Insufficient stock rejects atomically without partial mutation (request 50 ml when only 15 ml left)
        val insufficient = recordUseCase(
            ownerSession(),
            RecordNonSaleStockOutInput(
                idempotencyKey = "ns-over",
                inventoryItemId = itemSeed,
                quantity = 50,
                reasonCategory = NonSaleStockOutCategory.LOST,
                reasonDetail = "Melebihi stok tersedia",
                ownerPin = ownerPinA.toCharArray()
            )
        )
        assertTrue(insufficient is DomainResult.Failure)
        assertEquals(ErrorCode.INSUFFICIENT_STOCK, (insufficient as DomainResult.Failure).code)
        assertEquals(15L, balanceOf(tenantA, itemSeed))
    }

    @Test
    fun rejectPermissionAndCrossTenantIsolationAreEnforced() = runBlocking {
        seedPurchase(itemSeed, 20, UnitType.ML, 40_000L, "pur-ns-iso", 1_766_900_000_000L)

        // Cashier without REQUEST_NON_SALE_STOCK_OUT denied
        val noPerm = requestUseCase(
            cashierNoPermSession(),
            RequestNonSaleStockOutInput("ns-noperm", itemSeed, 2, NonSaleStockOutCategory.SAMPLE_TESTER, "Tester")
        )
        assertTrue(noPerm is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (noPerm as DomainResult.Failure).code)

        // Staff with permission submits request
        val req = requestUseCase(
            staffSessionWithPerm(),
            RequestNonSaleStockOutInput("ns-for-rej", itemSeed, 3, NonSaleStockOutCategory.OPERATIONAL, "Bersih-bersih")
        ) as DomainResult.Success

        // Cross-tenant OWNER cannot approve or reject
        val crossApprove = approveUseCase(
            ownerBSession(),
            ApproveNonSaleStockOutInput("ns-cross-app", req.data.id, ownerPinB.toCharArray())
        )
        assertTrue(crossApprove is DomainResult.Failure)

        // OWNER rejects -> status REJECTED derived from audit_log, stock unchanged
        val rejected = rejectUseCase(
            ownerSession(),
            RejectNonSaleStockOutInput(req.data.id, "Tidak diperlukan minggu ini")
        ) as DomainResult.Success
        assertEquals(NonSaleStockOutStatus.REJECTED, rejected.data.status)
        assertEquals("Tidak diperlukan minggu ini", rejected.data.rejectionReason)
        assertNull(rejected.data.ledgerId)
        assertEquals(20L, balanceOf(tenantA, itemSeed))
    }

    private suspend fun seedPurchase(itemId: String, qty: Int, unit: UnitType, cost: Long, idemKey: String, atMillis: Long) {
        val res = receivingUseCase.execute(
            ownerSession(),
            RecordPurchaseInput(idemKey, purchaseAtEpochMillis = atMillis, lines = listOf(RecordPurchaseLineInput(itemId, qty, unit, cost)))
        )
        assertTrue(res is DomainResult.Success)
    }

    private suspend fun balanceOf(tenantId: String, itemId: String): Long =
        db.catalogStockCoreDao().getActiveBatchesForItemFifo(tenantId, itemId).sumOf { it.remainingQuantity.toLong() }

    private fun rowCount(table: String, tenantId: String): Int =
        db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM $table WHERE tenant_id = ?", arrayOf(tenantId)).use {
            if (it.moveToFirst()) it.getInt(0) else 0
        }

    private suspend fun seedBaseData() {
        val now = 1_766_800_000_000L
        val tDao = db.tenantCoreDao()
        val sDao = db.catalogStockCoreDao()

        tDao.insertTenant(TenantEntity(tenantA, "TK-NS-A", "Toko NS A", "Owner A", "08111", TenantStatus.ACTIVE, now, now, now))
        tDao.insertTenant(TenantEntity(tenantB, "TK-NS-B", "Toko NS B", "Owner B", "08222", TenantStatus.ACTIVE, now, now, now))
        tDao.insertUser(AppUserEntity(ownerA, tenantA, "Owner A", UserRole.OWNER, 1, now, now))
        tDao.insertUser(AppUserEntity(staffA, tenantA, "Staf A", UserRole.CASHIER, 1, now, now))
        tDao.insertUser(AppUserEntity(cashierNoPermA, tenantA, "Kasir A", UserRole.CASHIER, 1, now, now))
        tDao.insertUser(AppUserEntity(ownerB, tenantB, "Owner B", UserRole.OWNER, 1, now, now))

        val hashA = (pinHasher.hashPin(ownerPinA.toCharArray()) as DomainResult.Success).data
        val hashB = (pinHasher.hashPin(ownerPinB.toCharArray()) as DomainResult.Success).data
        tDao.insertCredential(
            UserCredentialEntity(
                id = "cred-ns-a",
                tenantId = tenantA,
                userId = ownerA,
                pinHash = hashA.pinHash,
                salt = hashA.salt,
                kdfName = hashA.kdfName,
                kdfParameters = hashA.kdfParameters,
                failedAttempts = 0,
                lockedUntil = null,
                updatedAt = now
            )
        )
        tDao.insertCredential(
            UserCredentialEntity(
                id = "cred-ns-b",
                tenantId = tenantB,
                userId = ownerB,
                pinHash = hashB.pinHash,
                salt = hashB.salt,
                kdfName = hashB.kdfName,
                kdfParameters = hashB.kdfParameters,
                failedAttempts = 0,
                lockedUntil = null,
                updatedAt = now
            )
        )

        tDao.insertPermission(
            UserPermissionEntity(
                id = "perm-staff-nonsale",
                tenantId = tenantA,
                userId = staffA,
                permissionCode = NonSaleStockOutConstants.PERMISSION_REQUEST_NON_SALE_STOCK_OUT,
                isAllowed = 1,
                updatedBy = ownerA,
                updatedAt = now
            )
        )

        sDao.insertInventoryItem(InventoryItemEntity(itemSeed, tenantA, null, "Bibit Sauvage", "SEED", "ML", 1, 1, now, now))
        sDao.insertInventoryItem(InventoryItemEntity(itemTenantB, tenantB, null, "Bibit B", "SEED", "ML", 1, 1, now, now))
    }

    private fun activeEntitlement() = LicenseEntitlementSnapshot(
        planCode = PlanCode.PREMIUM,
        subscriptionStatus = SubscriptionStatus.ACTIVE,
        activeEntitlements = emptySet(),
        clockAnomaly = false,
        verifiedAtEpochMillis = clockMillis.get()
    )

    private fun ownerSession() = SessionContext(
        tenantId = TenantId(tenantA),
        userId = UserId(ownerA),
        role = UserRole.OWNER,
        deviceId = DeviceId("dev-$tenantA"),
        licenseState = activeEntitlement(),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.OWNER),
        isAuthenticated = true
    )

    private fun staffSessionWithPerm() = SessionContext(
        tenantId = TenantId(tenantA),
        userId = UserId(staffA),
        role = UserRole.CASHIER,
        deviceId = DeviceId("dev-$tenantA"),
        licenseState = activeEntitlement(),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.CASHIER) +
            setOf(NonSaleStockOutConstants.PERMISSION_REQUEST_NON_SALE_STOCK_OUT),
        isAuthenticated = true
    )

    private fun cashierNoPermSession() = SessionContext(
        tenantId = TenantId(tenantA),
        userId = UserId(cashierNoPermA),
        role = UserRole.CASHIER,
        deviceId = DeviceId("dev-$tenantA"),
        licenseState = activeEntitlement(),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.CASHIER),
        isAuthenticated = true
    )

    private fun ownerBSession() = SessionContext(
        tenantId = TenantId(tenantB),
        userId = UserId(ownerB),
        role = UserRole.OWNER,
        deviceId = DeviceId("dev-$tenantB"),
        licenseState = activeEntitlement(),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.OWNER),
        isAuthenticated = true
    )
}
