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
import com.sumberbarokah.posparfumrefill.domain.inventory.ConsumeStockFifoUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.ConsumeStockInput
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryCostConstants
import com.sumberbarokah.posparfumrefill.domain.inventory.RecordPurchaseInput
import com.sumberbarokah.posparfumrefill.domain.inventory.RecordPurchaseLineInput
import com.sumberbarokah.posparfumrefill.domain.inventory.RecordPurchaseUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.StockConsumptionMovementType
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
import com.sumberbarokah.posparfumrefill.domain.stockopname.ApproveStockOpnameInput
import com.sumberbarokah.posparfumrefill.domain.stockopname.ApproveStockOpnameUseCase
import com.sumberbarokah.posparfumrefill.domain.stockopname.CancelStockOpnameInput
import com.sumberbarokah.posparfumrefill.domain.stockopname.CancelStockOpnameUseCase
import com.sumberbarokah.posparfumrefill.domain.stockopname.CompleteStockOpnameInput
import com.sumberbarokah.posparfumrefill.domain.stockopname.CompleteStockOpnameUseCase
import com.sumberbarokah.posparfumrefill.domain.stockopname.CreateStockOpnameInput
import com.sumberbarokah.posparfumrefill.domain.stockopname.CreateStockOpnameUseCase
import com.sumberbarokah.posparfumrefill.domain.stockopname.GetStockOpnameDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.stockopname.RejectStockOpnameInput
import com.sumberbarokah.posparfumrefill.domain.stockopname.RejectStockOpnameUseCase
import com.sumberbarokah.posparfumrefill.domain.stockopname.SaveStockOpnameCountsInput
import com.sumberbarokah.posparfumrefill.domain.stockopname.SaveStockOpnameCountsUseCase
import com.sumberbarokah.posparfumrefill.domain.stockopname.StockOpnameConstants
import com.sumberbarokah.posparfumrefill.domain.stockopname.StockOpnameCountEntry
import com.sumberbarokah.posparfumrefill.domain.stockopname.StockOpnameStatus
import com.sumberbarokah.posparfumrefill.platform.security.Pbkdf2PinHasher
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Pengujian unit & integrasi Room T18 Stock Opname (TC-097, TC-098, rekonsiliasi completed_at,
 * modal positif wajib, FIFO negatif, permission, lockout PIN, rollback atomik, idempotensi, tenant isolation).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoomStockOpnameRepositoryTest {

    private lateinit var context: Context
    private lateinit var db: PosParfumDatabase
    private lateinit var pinHasher: Pbkdf2PinHasher
    private lateinit var receivingUseCase: RecordPurchaseUseCase
    private lateinit var fifoUseCase: ConsumeStockFifoUseCase
    private lateinit var opnameRepo: RoomStockOpnameRepository
    private lateinit var createUseCase: CreateStockOpnameUseCase
    private lateinit var saveCountsUseCase: SaveStockOpnameCountsUseCase
    private lateinit var completeUseCase: CompleteStockOpnameUseCase
    private lateinit var approveUseCase: ApproveStockOpnameUseCase
    private lateinit var rejectUseCase: RejectStockOpnameUseCase
    private lateinit var cancelUseCase: CancelStockOpnameUseCase
    private lateinit var getDetailUseCase: GetStockOpnameDetailUseCase

    private val idCounter = AtomicInteger(0)
    private val clockMillis = AtomicLong(1_767_000_000_000L)

    private val tenantA = "t-a"
    private val tenantB = "t-b"
    private val ownerA = "u-owner-a"
    private val staffA = "u-staff-a"
    private val cashierNoPermA = "u-cashier-noperm-a"
    private val ownerB = "u-owner-b"
    private val ownerPinA = "147258"
    private val ownerPinB = "963852"

    private val itemSeed = "item-seed-ml"
    private val itemBottle = "item-bottle-unit"
    private val itemTenantB = "item-seed-b"

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        idCounter.set(0)
        clockMillis.set(1_767_000_000_000L)
        db = Room.inMemoryDatabaseBuilder(context, PosParfumDatabase::class.java)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .build()
        pinHasher = Pbkdf2PinHasher()
        val clock = ClockProvider { clockMillis.get() }
        val idGen = { "t18-so-${idCounter.incrementAndGet()}" }

        receivingUseCase = RecordPurchaseUseCase(RoomPurchaseReceivingRepository(db, clock, idGen))
        fifoUseCase = ConsumeStockFifoUseCase(RoomFifoConsumptionRepository(db, clock, idGen))
        opnameRepo = RoomStockOpnameRepository(db, pinHasher, clock, LockoutPolicy(), idGen)
        createUseCase = CreateStockOpnameUseCase(opnameRepo)
        saveCountsUseCase = SaveStockOpnameCountsUseCase(opnameRepo)
        completeUseCase = CompleteStockOpnameUseCase(opnameRepo)
        approveUseCase = ApproveStockOpnameUseCase(opnameRepo)
        rejectUseCase = RejectStockOpnameUseCase(opnameRepo)
        cancelUseCase = CancelStockOpnameUseCase(opnameRepo)
        getDetailUseCase = GetStockOpnameDetailUseCase(opnameRepo)

        seedBaseData()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun tc097_snapshotCountsDoNotChangeStockUntilOwnerApprovesWithAuditMetadata() = runBlocking {
        seedPurchase(itemSeed, 100, UnitType.ML, 200_000L, "pur-097-seed", 1_766_900_000_000L)
        seedPurchase(itemBottle, 20, UnitType.UNIT, 100_000L, "pur-097-btl", 1_766_900_000_000L)

        clockMillis.set(1_767_001_000_000L)
        val created = createUseCase(
            staffSessionWithOpnamePerm(),
            CreateStockOpnameInput(idempotencyKey = "so-097-create", reason = "Opname akhir bulan")
        ) as DomainResult.Success
        val opnameId = created.data.opname.id
        assertEquals(StockOpnameStatus.IN_PROGRESS, created.data.opname.status)
        assertEquals(ownerA.take(0) + staffA, created.data.opname.createdBy.value)
        assertEquals(1_767_001_000_000L, created.data.opname.startedAtEpochMillis)

        // Draft counts MUST NOT modify official stock balance
        val drafted = saveCountsUseCase(
            staffSessionWithOpnamePerm(),
            SaveStockOpnameCountsInput(
                stockOpnameId = opnameId,
                counts = listOf(
                    StockOpnameCountEntry(itemSeed, 90),
                    StockOpnameCountEntry(itemBottle, 23)
                )
            )
        ) as DomainResult.Success
        assertEquals(100L, balanceOf(tenantA, itemSeed))
        assertEquals(20L, balanceOf(tenantA, itemBottle))
        assertEquals(-10, drafted.data.lines.first { it.inventoryItemId.value == itemSeed }.variance)
        assertEquals(3, drafted.data.lines.first { it.inventoryItemId.value == itemBottle }.variance)

        // Complete counting -> PENDING_APPROVAL, still zero stock change
        clockMillis.set(1_767_002_000_000L)
        val completed = completeUseCase(
            staffSessionWithOpnamePerm(),
            CompleteStockOpnameInput(
                stockOpnameId = opnameId,
                counts = listOf(
                    StockOpnameCountEntry(itemSeed, 90),
                    StockOpnameCountEntry(itemBottle, 23)
                )
            )
        ) as DomainResult.Success
        assertEquals(StockOpnameStatus.PENDING_APPROVAL, completed.data.opname.status)
        assertEquals(1_767_002_000_000L, completed.data.opname.completedAtEpochMillis)
        assertEquals(100L, balanceOf(tenantA, itemSeed))
        assertEquals(20L, balanceOf(tenantA, itemBottle))

        // Positive variance requires positive Rupiah cost (no default/guessed HPP)
        val missingCost = approveUseCase(
            ownerSession(),
            ApproveStockOpnameInput(
                idempotencyKey = "so-097-missing-cost",
                stockOpnameId = opnameId,
                positiveVarianceCostsIdr = emptyMap(),
                ownerPin = ownerPinA.toCharArray()
            )
        )
        assertTrue(missingCost is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (missingCost as DomainResult.Failure).code)
        assertEquals(100L, balanceOf(tenantA, itemSeed))
        assertEquals(20L, balanceOf(tenantA, itemBottle))

        // Approve with explicit cost for positive variance itemBottle (+3 pcs = Rp18.000)
        clockMillis.set(1_767_003_000_000L)
        val approved = approveUseCase(
            ownerSession(),
            ApproveStockOpnameInput(
                idempotencyKey = "so-097-approve",
                stockOpnameId = opnameId,
                positiveVarianceCostsIdr = mapOf(itemBottle to 18_000L),
                approvalNote = "Disetujui setelah cek ulang rak",
                ownerPin = ownerPinA.toCharArray()
            )
        ) as DomainResult.Success

        assertEquals(StockOpnameStatus.APPROVED, approved.data.detail.opname.status)
        assertEquals(ownerA, approved.data.detail.opname.approvedBy?.value)
        assertEquals(1_767_003_000_000L, approved.data.detail.opname.approvedAtEpochMillis)
        assertEquals(90L, balanceOf(tenantA, itemSeed))
        assertEquals(23L, balanceOf(tenantA, itemBottle))
        assertEquals(2, approved.data.postedAdjustments.size)

        val outPosted = approved.data.postedAdjustments.first { it.inventoryItemId.value == itemSeed }
        assertEquals(InventoryCostConstants.MOVEMENT_TYPE_ADJUSTMENT_OUT, outPosted.ledger.movementType)
        assertEquals(-10, outPosted.ledger.quantityDelta)
        assertEquals(20_000L, outPosted.totalAllocatedCostIdr)

        val inPosted = approved.data.postedAdjustments.first { it.inventoryItemId.value == itemBottle }
        assertEquals(InventoryCostConstants.MOVEMENT_TYPE_ADJUSTMENT_IN, inPosted.ledger.movementType)
        assertEquals(3, inPosted.ledger.quantityDelta)
        val createdBatch = requireNotNull(inPosted.createdBatch)
        assertEquals(inPosted.adjustment.id, createdBatch.sourceStockAdjustmentId)
        assertEquals(18_000L, createdBatch.acquisitionCostTotal)
    }

    @Test
    fun tc098_completedAtCutoffReconcilesDuringCountAndPreservesPostCompletedMovements() = runBlocking {
        // Initial stock = 100 ml
        seedPurchase(itemSeed, 100, UnitType.ML, 200_000L, "pur-098", 1_766_900_000_000L)

        // started_at = 1_767_001_000_000 (snapshot = 100)
        clockMillis.set(1_767_001_000_000L)
        val created = createUseCase(
            ownerSession(),
            CreateStockOpnameInput(idempotencyKey = "so-098-create", reason = "Uji rekonsiliasi", inventoryItemIds = listOf(itemSeed))
        ) as DomainResult.Success
        val opnameId = created.data.opname.id

        // Transaction DURING counting (1_767_001_500_000): SALE_OUT -15 ml => balance at completed_at should be 85 ml
        clockMillis.set(1_767_001_500_000L)
        val duringOut = fifoUseCase.execute(
            ownerSession(),
            ConsumeStockInput(
                idempotencyKey = "sale-during-098",
                inventoryItemId = itemSeed,
                quantity = 15,
                unitType = UnitType.ML,
                movementType = StockConsumptionMovementType.SALE_OUT,
                referenceType = "SALE_TX",
                referenceId = "tx-during",
                reason = "Penjualan saat opname berlangsung",
                occurredAtEpochMillis = 1_767_001_500_000L
            )
        )
        assertTrue(duringOut is DomainResult.Success)
        assertEquals(85L, balanceOf(tenantA, itemSeed))

        // completed_at = 1_767_002_000_000; staff physically counts 80 ml => variance = 80 - 85 = -5 ml
        clockMillis.set(1_767_002_000_000L)
        val completed = completeUseCase(
            ownerSession(),
            CompleteStockOpnameInput(
                stockOpnameId = opnameId,
                counts = listOf(StockOpnameCountEntry(itemSeed, 80))
            )
        ) as DomainResult.Success
        val lineAtComplete = completed.data.lines.single()
        assertEquals(100, lineAtComplete.systemQuantitySnapshot)
        assertEquals(-15L, lineAtComplete.ledgerDeltaDuringCount)
        assertEquals(85L, lineAtComplete.referenceBalanceAtCompletedAt)
        assertEquals(80, lineAtComplete.physicalQuantity)
        assertEquals(-5, lineAtComplete.variance)

        // Transaction AFTER completed_at (1_767_002_500_000): SALE_OUT -10 ml => current balance = 75 ml
        clockMillis.set(1_767_002_500_000L)
        val afterOut = fifoUseCase.execute(
            ownerSession(),
            ConsumeStockInput(
                idempotencyKey = "sale-after-098",
                inventoryItemId = itemSeed,
                quantity = 10,
                unitType = UnitType.ML,
                movementType = StockConsumptionMovementType.SALE_OUT,
                referenceType = "SALE_TX",
                referenceId = "tx-after",
                reason = "Penjualan setelah hitung selesai",
                occurredAtEpochMillis = 1_767_002_500_000L
            )
        )
        assertTrue(afterOut is DomainResult.Success)
        assertEquals(75L, balanceOf(tenantA, itemSeed))

        // Detail before approval reflects ledgerDeltaAfterCompleted = -10 and projected = 75 + (-5) = 70
        val detailBeforeApprove = getDetailUseCase(ownerSession(), opnameId) as DomainResult.Success
        val lineBeforeApprove = detailBeforeApprove.data.lines.single()
        assertEquals(-10L, lineBeforeApprove.ledgerDeltaAfterCompleted)
        assertEquals(75L, lineBeforeApprove.currentSystemBalance)
        assertEquals(70L, lineBeforeApprove.projectedBalanceAfterApproval)

        // OWNER approves at 1_767_003_000_000 => posts ONLY variance (-5) => final balance = 70 ml (post-completed -10 preserved!)
        clockMillis.set(1_767_003_000_000L)
        val approved = approveUseCase(
            ownerSession(),
            ApproveStockOpnameInput(
                idempotencyKey = "so-098-approve",
                stockOpnameId = opnameId,
                positiveVarianceCostsIdr = emptyMap(),
                ownerPin = ownerPinA.toCharArray()
            )
        ) as DomainResult.Success
        assertEquals(-5, approved.data.postedAdjustments.single().ledger.quantityDelta)
        assertEquals(70L, balanceOf(tenantA, itemSeed))

        // Replay approval with same idempotencyKey => idempotent replay, balance stays 70 ml
        val replayed = approveUseCase(
            ownerSession(),
            ApproveStockOpnameInput(
                idempotencyKey = "so-098-approve",
                stockOpnameId = opnameId,
                positiveVarianceCostsIdr = emptyMap(),
                ownerPin = ownerPinA.toCharArray()
            )
        ) as DomainResult.Success
        assertTrue(replayed.data.isIdempotentReplay)
        assertEquals(70L, balanceOf(tenantA, itemSeed))
    }

    @Test
    fun insufficientStockDuringApprovalRollsBackAtomically() = runBlocking {
        seedPurchase(itemSeed, 20, UnitType.ML, 40_000L, "pur-rb-1", 1_766_900_000_000L)
        seedPurchase(itemBottle, 5, UnitType.UNIT, 25_000L, "pur-rb-2", 1_766_900_000_000L)

        clockMillis.set(1_767_001_000_000L)
        val created = createUseCase(
            ownerSession(),
            CreateStockOpnameInput("so-rb-create", "Uji rollback")
        ) as DomainResult.Success
        val opnameId = created.data.opname.id

        // Physical: itemBottle +2 (positive, valid), itemSeed -10 (valid at completed_at)
        clockMillis.set(1_767_002_000_000L)
        completeUseCase(
            ownerSession(),
            CompleteStockOpnameInput(
                opnameId,
                listOf(
                    StockOpnameCountEntry(itemBottle, 7),
                    StockOpnameCountEntry(itemSeed, 10)
                )
            )
        )

        // After completed_at, deplete itemSeed down to 3 ml so posting variance -10 fails!
        clockMillis.set(1_767_002_500_000L)
        fifoUseCase.execute(
            ownerSession(),
            ConsumeStockInput(
                idempotencyKey = "drain-rb",
                inventoryItemId = itemSeed,
                quantity = 17,
                unitType = UnitType.ML,
                movementType = StockConsumptionMovementType.SALE_OUT,
                referenceType = "SALE_TX",
                referenceId = "tx-drain",
                reason = "Penjualan besar",
                occurredAtEpochMillis = 1_767_002_500_000L
            )
        )
        assertEquals(3L, balanceOf(tenantA, itemSeed))

        clockMillis.set(1_767_003_000_000L)
        val failed = approveUseCase(
            ownerSession(),
            ApproveStockOpnameInput(
                idempotencyKey = "so-rb-approve",
                stockOpnameId = opnameId,
                positiveVarianceCostsIdr = mapOf(itemBottle to 10_000L),
                ownerPin = ownerPinA.toCharArray()
            )
        )
        assertTrue(failed is DomainResult.Failure)
        assertEquals(ErrorCode.INSUFFICIENT_STOCK, (failed as DomainResult.Failure).code)

        // Zero partial mutation: itemBottle still 5, itemSeed still 3, opname still PENDING_APPROVAL
        assertEquals(5L, balanceOf(tenantA, itemBottle))
        assertEquals(3L, balanceOf(tenantA, itemSeed))
        val detail = getDetailUseCase(ownerSession(), opnameId) as DomainResult.Success
        assertEquals(StockOpnameStatus.PENDING_APPROVAL, detail.data.opname.status)
    }

    @Test
    fun permissionsTenantIsolationRejectAndCancelAreEnforced() = runBlocking {
        seedPurchase(itemSeed, 50, UnitType.ML, 100_000L, "pur-perm", 1_766_900_000_000L)

        // Cashier without PERFORM_STOCK_OPNAME denied
        val deniedStart = createUseCase(
            cashierNoPermSession(),
            CreateStockOpnameInput("so-denied", "Coba tanpa izin")
        )
        assertTrue(deniedStart is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (deniedStart as DomainResult.Failure).code)

        // Delegated staff can start and complete, CANNOT approve
        clockMillis.set(1_767_001_000_000L)
        val started = createUseCase(
            staffSessionWithOpnamePerm(),
            CreateStockOpnameInput("so-staff-ok", "Opname oleh staf")
        ) as DomainResult.Success
        val opnameId = started.data.opname.id

        clockMillis.set(1_767_002_000_000L)
        val completed = completeUseCase(
            staffSessionWithOpnamePerm(),
            CompleteStockOpnameInput(
                opnameId,
                listOf(
                    StockOpnameCountEntry(itemSeed, 45),
                    StockOpnameCountEntry(itemBottle, 0)
                )
            )
        )
        assertTrue(completed is DomainResult.Success)

        val staffApprove = approveUseCase(
            staffSessionWithOpnamePerm(),
            ApproveStockOpnameInput("so-staff-approve", opnameId, emptyMap(), ownerPin = ownerPinA.toCharArray())
        )
        assertTrue(staffApprove is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (staffApprove as DomainResult.Failure).code)

        // Wrong tenant cannot read or approve
        val crossTenant = getDetailUseCase(ownerBSession(), opnameId)
        assertTrue(crossTenant is DomainResult.Failure)

        // Wrong PIN denied
        val wrongPin = approveUseCase(
            ownerSession(),
            ApproveStockOpnameInput("so-wrong-pin", opnameId, emptyMap(), ownerPin = "000000".toCharArray())
        )
        assertTrue(wrongPin is DomainResult.Failure)
        assertEquals(50L, balanceOf(tenantA, itemSeed))

        // OWNER reject leaves stock untouched
        val rejected = rejectUseCase(
            ownerSession(),
            RejectStockOpnameInput(opnameId, "Perlu hitung ulang")
        ) as DomainResult.Success
        assertEquals(StockOpnameStatus.REJECTED, rejected.data.opname.status)
        assertEquals(50L, balanceOf(tenantA, itemSeed))

        // Cancel IN_PROGRESS leaves stock untouched
        val started2 = createUseCase(
            staffSessionWithOpnamePerm(),
            CreateStockOpnameInput("so-cancel-1", "Salah jadwal")
        ) as DomainResult.Success
        val cancelled = cancelUseCase(
            staffSessionWithOpnamePerm(),
            CancelStockOpnameInput(started2.data.opname.id, "Dibatalkan pemilik")
        ) as DomainResult.Success
        assertEquals(StockOpnameStatus.CANCELLED, cancelled.data.opname.status)
        assertEquals(50L, balanceOf(tenantA, itemSeed))
    }

    private suspend fun seedPurchase(
        itemId: String,
        qty: Int,
        unit: UnitType,
        cost: Long,
        idemKey: String,
        atMillis: Long
    ) {
        val res = receivingUseCase.execute(
            ownerSession(),
            RecordPurchaseInput(
                idempotencyKey = idemKey,
                purchaseAtEpochMillis = atMillis,
                lines = listOf(RecordPurchaseLineInput(itemId, qty, unit, cost))
            )
        )
        assertTrue("Expected purchase seed success for $itemId", res is DomainResult.Success)
    }

    private suspend fun balanceOf(tenantId: String, itemId: String): Long =
        db.catalogStockCoreDao().getActiveBatchesForItemFifo(tenantId, itemId).sumOf { it.remainingQuantity.toLong() }

    private suspend fun seedBaseData() {
        val now = 1_766_800_000_000L
        val tDao = db.tenantCoreDao()
        val sDao = db.catalogStockCoreDao()

        tDao.insertTenant(TenantEntity(tenantA, "TK-A", "Toko A", "Owner A", "08111", TenantStatus.ACTIVE, now, now, now))
        tDao.insertTenant(TenantEntity(tenantB, "TK-B", "Toko B", "Owner B", "08222", TenantStatus.ACTIVE, now, now, now))
        tDao.insertUser(AppUserEntity(ownerA, tenantA, "Owner A", UserRole.OWNER, 1, now, now))
        tDao.insertUser(AppUserEntity(staffA, tenantA, "Staf Opname A", UserRole.CASHIER, 1, now, now))
        tDao.insertUser(AppUserEntity(cashierNoPermA, tenantA, "Kasir Biasa A", UserRole.CASHIER, 1, now, now))
        tDao.insertUser(AppUserEntity(ownerB, tenantB, "Owner B", UserRole.OWNER, 1, now, now))

        val hashA = (pinHasher.hashPin(ownerPinA.toCharArray()) as DomainResult.Success).data
        val hashB = (pinHasher.hashPin(ownerPinB.toCharArray()) as DomainResult.Success).data
        tDao.insertCredential(
            UserCredentialEntity(
                id = "cred-a",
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
                id = "cred-b",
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
                id = "perm-staff-opname",
                tenantId = tenantA,
                userId = staffA,
                permissionCode = StockOpnameConstants.PERMISSION_PERFORM_STOCK_OPNAME,
                isAllowed = 1,
                updatedBy = ownerA,
                updatedAt = now
            )
        )

        sDao.insertInventoryItem(InventoryItemEntity(itemSeed, tenantA, null, "Bibit Baccarat", "SEED", "ML", 1, 1, now, now))
        sDao.insertInventoryItem(InventoryItemEntity(itemBottle, tenantA, null, "Botol 30ml", "BOTTLE", "UNIT", 0, 1, now, now))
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

    private fun staffSessionWithOpnamePerm() = SessionContext(
        tenantId = TenantId(tenantA),
        userId = UserId(staffA),
        role = UserRole.CASHIER,
        deviceId = DeviceId("dev-$tenantA"),
        licenseState = activeEntitlement(),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.CASHIER) +
            setOf(StockOpnameConstants.PERMISSION_PERFORM_STOCK_OPNAME),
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
