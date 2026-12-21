package com.sumberbarokah.posparfumrefill.data.repository

import android.content.Context
import android.database.sqlite.SQLiteException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryItemEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ProductCatalogEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.UserCredentialEntity
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.LockoutPolicy
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.inventory.ConsumeStockFifoUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.ConsumeStockInput
import com.sumberbarokah.posparfumrefill.domain.inventory.CreateStockAdjustmentInput
import com.sumberbarokah.posparfumrefill.domain.inventory.CreateStockAdjustmentUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.GetStockAdjustmentHistoryUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryCostConstants
import com.sumberbarokah.posparfumrefill.domain.inventory.RecordPurchaseInput
import com.sumberbarokah.posparfumrefill.domain.inventory.RecordPurchaseLineInput
import com.sumberbarokah.posparfumrefill.domain.inventory.RecordPurchaseUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.StockAdjustmentCategory
import com.sumberbarokah.posparfumrefill.domain.inventory.StockAdjustmentDirection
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
import com.sumberbarokah.posparfumrefill.platform.security.Pbkdf2PinHasher
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
 * Pengujian unit & integrasi Room untuk T06 Stock Adjustment Core
 * (TC-039, TC-040, TC-156 s.d. TC-162, idempotensi, FIFO IN->OUT, lockout PIN, isolasi tenant, rollback).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StockAdjustmentTest {

    private lateinit var context: Context
    private lateinit var db: PosParfumDatabase
    private lateinit var pinHasher: Pbkdf2PinHasher
    private lateinit var receivingUseCase: RecordPurchaseUseCase
    private lateinit var fifoUseCase: ConsumeStockFifoUseCase
    private lateinit var adjustmentRepo: RoomStockAdjustmentRepository
    private lateinit var createAdjustmentUseCase: CreateStockAdjustmentUseCase
    private lateinit var historyUseCase: GetStockAdjustmentHistoryUseCase

    private val idCounter = AtomicInteger(0)
    private val clockMillis = AtomicLong(1_766_300_000_000L)

    private val tenantA = "t-a"
    private val tenantB = "t-b"
    private val ownerA = "u-owner-a"
    private val cashierA = "u-cashier-a"
    private val ownerB = "u-owner-b"

    private val ownerPinA = "147258"
    private val ownerPinB = "963852"

    private val itemSeedMl = "item-seed-ml"
    private val itemInactiveMl = "item-inactive-ml"
    private val itemTenantBMl = "item-tenant-b-ml"

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        idCounter.set(0)
        clockMillis.set(1_766_300_000_000L)
        db = Room.inMemoryDatabaseBuilder(context, PosParfumDatabase::class.java)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .build()
        pinHasher = Pbkdf2PinHasher()

        val clock = ClockProvider { clockMillis.get() }
        val idGen = { "sadj-id-${idCounter.incrementAndGet()}" }

        receivingUseCase = RecordPurchaseUseCase(
            RoomPurchaseReceivingRepository(db, clock, idGen)
        )
        fifoUseCase = ConsumeStockFifoUseCase(
            RoomFifoConsumptionRepository(db, clock, idGen)
        )
        adjustmentRepo = RoomStockAdjustmentRepository(
            database = db,
            pinHasher = pinHasher,
            clockProvider = clock,
            lockoutPolicy = LockoutPolicy(),
            idGenerator = idGen
        )
        createAdjustmentUseCase = CreateStockAdjustmentUseCase(adjustmentRepo)
        historyUseCase = GetStockAdjustmentHistoryUseCase(adjustmentRepo)

        seedBaseData()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun tc039_tc040_historicalLedgersAreImmutableAndReasonIsRequired() = runBlocking {
        val purchaseRes = receivingUseCase.execute(
            ownerSession(),
            RecordPurchaseInput(
                idempotencyKey = "pur-039",
                purchaseAtEpochMillis = 1_766_250_000_000L,
                lines = listOf(RecordPurchaseLineInput(itemSeedMl, 50, UnitType.ML, 100_000L))
            )
        ) as DomainResult.Success
        val origLedger = purchaseRes.data.lines.single().ledger

        // Blank reason rejected (TC-040)
        val blankReason = createAdjustmentUseCase.execute(
            ownerSession(),
            CreateStockAdjustmentInput(
                idempotencyKey = "adj-blank-reason",
                inventoryItemId = itemSeedMl,
                unitType = UnitType.ML,
                direction = StockAdjustmentDirection.OUT,
                quantity = 5,
                reasonCategory = StockAdjustmentCategory.DAMAGED,
                reasonDetail = "   ",
                occurredAtEpochMillis = 1_766_260_000_000L,
                ownerPin = ownerPinA.toCharArray()
            )
        )
        assertTrue(blankReason is DomainResult.Failure)
        assertEquals(ErrorCode.FIELD_REQUIRED, (blankReason as DomainResult.Failure).code)

        // Valid adjustment appends new ledger without altering original purchase ledger
        val adjRes = createAdjustmentUseCase.execute(
            ownerSession(),
            CreateStockAdjustmentInput(
                idempotencyKey = "adj-out-039",
                inventoryItemId = itemSeedMl,
                unitType = UnitType.ML,
                direction = StockAdjustmentDirection.OUT,
                quantity = 10,
                reasonCategory = StockAdjustmentCategory.LOST,
                reasonDetail = "Tumpah saat pengisian rak",
                occurredAtEpochMillis = 1_766_265_000_000L,
                ownerPin = ownerPinA.toCharArray()
            )
        ) as DomainResult.Success

        assertEquals(InventoryCostConstants.MOVEMENT_TYPE_ADJUSTMENT_OUT, adjRes.data.ledger.movementType)
        assertEquals(-10, adjRes.data.ledger.quantityDelta)
        val storedOrigLedger = db.catalogStockCoreDao().getLedger(tenantA, origLedger.id)
        assertNotNull(storedOrigLedger)
        assertEquals(50, storedOrigLedger!!.quantityDelta)
        assertEquals(InventoryCostConstants.MOVEMENT_TYPE_PURCHASE_IN, storedOrigLedger.movementType)
    }

    @Test
    fun tc156_validationGuardsInputsUnitTypeAndInactiveItem() = runBlocking {
        // Non-positive quantity
        val badQty = createAdjustmentUseCase.execute(
            ownerSession(),
            CreateStockAdjustmentInput(
                idempotencyKey = "adj-qty-0",
                inventoryItemId = itemSeedMl,
                unitType = UnitType.ML,
                direction = StockAdjustmentDirection.OUT,
                quantity = 0,
                reasonCategory = StockAdjustmentCategory.LOST,
                reasonDetail = "Hilang",
                occurredAtEpochMillis = 1_766_260_000_000L,
                ownerPin = ownerPinA.toCharArray()
            )
        )
        assertTrue(badQty is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (badQty as DomainResult.Failure).code)

        // Unit mismatch
        val wrongUnit = createAdjustmentUseCase.execute(
            ownerSession(),
            CreateStockAdjustmentInput(
                idempotencyKey = "adj-unit-mismatch",
                inventoryItemId = itemSeedMl,
                unitType = UnitType.UNIT,
                direction = StockAdjustmentDirection.IN,
                quantity = 10,
                reasonCategory = StockAdjustmentCategory.RECORDING_ERROR,
                reasonDetail = "Salah hitung botol",
                acquisitionCostTotal = 25_000L,
                occurredAtEpochMillis = 1_766_260_000_000L,
                ownerPin = ownerPinA.toCharArray()
            )
        )
        assertTrue(wrongUnit is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (wrongUnit as DomainResult.Failure).code)

        // Inactive item
        val inactive = createAdjustmentUseCase.execute(
            ownerSession(),
            CreateStockAdjustmentInput(
                idempotencyKey = "adj-inactive-item",
                inventoryItemId = itemInactiveMl,
                unitType = UnitType.ML,
                direction = StockAdjustmentDirection.IN,
                quantity = 10,
                reasonCategory = StockAdjustmentCategory.OTHER,
                reasonDetail = "Temuan gudang",
                acquisitionCostTotal = 30_000L,
                occurredAtEpochMillis = 1_766_260_000_000L,
                ownerPin = ownerPinA.toCharArray()
            )
        )
        assertTrue(inactive is DomainResult.Failure)
        assertEquals(ErrorCode.ITEM_INACTIVE, (inactive as DomainResult.Failure).code)
    }

    @Test
    fun tc157_adjustmentInCreatesBatchLinkedDirectlyWithoutFakePurchase() = runBlocking {
        val result = createAdjustmentUseCase.execute(
            ownerSession(),
            CreateStockAdjustmentInput(
                idempotencyKey = "adj-in-157",
                inventoryItemId = itemSeedMl,
                unitType = UnitType.ML,
                direction = StockAdjustmentDirection.IN,
                quantity = 40,
                reasonCategory = StockAdjustmentCategory.RECORDING_ERROR,
                reasonDetail = "Koreksi selisih input awal stok fisik",
                acquisitionCostTotal = 120_000L,
                expiryDateEpochMillis = 1_799_000_000_000L,
                occurredAtEpochMillis = 1_766_270_000_000L,
                ownerPin = ownerPinA.toCharArray()
            )
        )
        assertTrue(result is DomainResult.Success)
        val data = (result as DomainResult.Success).data

        // 1. Adjustment row created with Rupiah cost > 0
        assertEquals(StockAdjustmentDirection.IN, data.adjustment.direction)
        assertEquals(StockAdjustmentCategory.RECORDING_ERROR, data.adjustment.reasonCategory)
        assertEquals(40, data.adjustment.quantity)
        assertEquals(120_000L, data.adjustment.acquisitionCostTotal)
        assertEquals(0L, data.stockBalanceBefore)
        assertEquals(40L, data.stockBalanceAfter)

        // 2. Batch created directly from stock_adjustment (XOR: purchase_line_id = null)
        val batch = data.createdBatch
        assertNotNull(batch)
        assertNull(batch!!.purchaseLineId)
        assertEquals(data.adjustment.id, batch.sourceStockAdjustmentId)
        assertEquals(40, batch.initialQuantity)
        assertEquals(40, batch.remainingQuantity)
        assertEquals(120_000L, batch.acquisitionCostTotal)
        assertEquals(120_000L, batch.remainingAcquisitionCostTotal)
        // unit_cost_scaled = floor(120_000 * 1_000_000 / 40) = 3_000_000_000
        assertEquals(3_000_000_000L, batch.unitCostScaled)
        assertEquals(batch.id, data.adjustment.batchId)

        // 3. Ledger ADJUSTMENT_IN
        assertEquals(InventoryCostConstants.MOVEMENT_TYPE_ADJUSTMENT_IN, data.ledger.movementType)
        assertEquals(40, data.ledger.quantityDelta)
        assertEquals(InventoryCostConstants.REFERENCE_TYPE_STOCK_ADJUSTMENT, data.ledger.referenceType)
        assertEquals(data.adjustment.id, data.ledger.referenceId)
        assertEquals(batch.id, data.ledger.batchId)

        // 4. Verify ZERO fake purchase or purchase_line rows created
        val writable = db.openHelper.readableDatabase
        writable.query("SELECT COUNT(*) FROM purchase").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0, c.getInt(0))
        }
        writable.query("SELECT COUNT(*) FROM purchase_line").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0, c.getInt(0))
        }

        // 5. Audit log recorded and history query works
        val audits = db.catalogStockCoreDao().getAuditLogsForObject(
            tenantId = tenantA,
            objectType = InventoryCostConstants.AUDIT_OBJECT_TYPE_STOCK_ADJUSTMENT,
            objectId = data.adjustment.id,
            action = InventoryCostConstants.AUDIT_ACTION_STOCK_ADJUSTMENT_RECORDED
        )
        assertEquals(1, audits.size)

        val history = historyUseCase.execute(ownerSession(), itemSeedMl) as DomainResult.Success
        assertEquals(1, history.data.adjustments.size)
        assertEquals(batch.id, history.data.adjustments.single().createdBatch?.id)
    }

    @Test
    fun tc158_adjustmentInBatchParticipatesInFifoAndRealizesCostDownToZero() = runBlocking {
        // Older purchase batch: 20 ml @ Rp 40_000 (Rp 2_000/ml), receivedAt = 1000
        val purchaseRes = receivingUseCase.execute(
            ownerSession(),
            RecordPurchaseInput(
                idempotencyKey = "pur-158",
                purchaseAtEpochMillis = 1_766_200_000_000L,
                lines = listOf(RecordPurchaseLineInput(itemSeedMl, 20, UnitType.ML, 40_000L))
            )
        ) as DomainResult.Success
        val purchaseBatchId = purchaseRes.data.lines.single().batch.id

        // Newer adjustment IN batch: 30 ml @ Rp 100_000 (non-exact division 100_000 / 30), receivedAt = 2000
        val adjInRes = createAdjustmentUseCase.execute(
            ownerSession(),
            CreateStockAdjustmentInput(
                idempotencyKey = "adj-in-158",
                inventoryItemId = itemSeedMl,
                unitType = UnitType.ML,
                direction = StockAdjustmentDirection.IN,
                quantity = 30,
                reasonCategory = StockAdjustmentCategory.OTHER,
                reasonDetail = "Penambahan stok hasil rekonsiliasi fisik",
                acquisitionCostTotal = 100_000L,
                occurredAtEpochMillis = 1_766_250_000_000L,
                ownerPin = ownerPinA.toCharArray()
            )
        ) as DomainResult.Success
        val adjBatchId = adjInRes.data.createdBatch!!.id

        // Consume 35 ml via FIFO: 20 ml from purchaseBatch (40_000) + 15 ml from adjBatch (floor(100_000 * 15 / 30) = 50_000)
        val consume1 = fifoUseCase.execute(
            ownerSession(),
            ConsumeStockInput(
                idempotencyKey = "sale-158-1",
                inventoryItemId = itemSeedMl,
                quantity = 35,
                unitType = UnitType.ML,
                movementType = StockConsumptionMovementType.SALE_OUT,
                referenceType = "SALE",
                referenceId = "sale-158-1",
                occurredAtEpochMillis = 1_766_280_000_000L
            )
        ) as DomainResult.Success
        assertEquals(90_000L, consume1.data.totalCostAmountIdr)
        assertEquals(2, consume1.data.allocations.size)
        assertEquals(purchaseBatchId, consume1.data.allocations[0].batchId)
        assertEquals(40_000L, consume1.data.allocations[0].allocatedCostTotal)
        assertEquals(adjBatchId, consume1.data.allocations[1].batchId)
        assertEquals(50_000L, consume1.data.allocations[1].allocatedCostTotal)

        // Consume remaining 15 ml from adjBatch -> realizes exact remaining 50_000 down to 0
        val consume2 = fifoUseCase.execute(
            ownerSession(),
            ConsumeStockInput(
                idempotencyKey = "sale-158-2",
                inventoryItemId = itemSeedMl,
                quantity = 15,
                unitType = UnitType.ML,
                movementType = StockConsumptionMovementType.SALE_OUT,
                referenceType = "SALE",
                referenceId = "sale-158-2",
                occurredAtEpochMillis = 1_766_290_000_000L
            )
        ) as DomainResult.Success
        assertEquals(50_000L, consume2.data.totalCostAmountIdr)

        val storedAdjBatch = db.catalogStockCoreDao().getInventoryBatch(tenantA, adjBatchId)!!
        assertEquals(0, storedAdjBatch.remainingQuantity)
        assertEquals(0L, storedAdjBatch.remainingAcquisitionCostTotal)
    }

    @Test
    fun tc159_adjustmentOutConsumesFifoRecordsAllocationsAndZeroAdjustmentCost() = runBlocking {
        // Batch 1 (older): 30 ml @ Rp 60_000
        val b1Res = receivingUseCase.execute(
            ownerSession(),
            RecordPurchaseInput(
                idempotencyKey = "pur-159-1",
                purchaseAtEpochMillis = 1_766_200_000_000L,
                lines = listOf(RecordPurchaseLineInput(itemSeedMl, 30, UnitType.ML, 60_000L))
            )
        ) as DomainResult.Success
        val b1Id = b1Res.data.lines.single().batch.id

        // Batch 2 (newer): 50 ml @ Rp 150_000
        val b2Res = receivingUseCase.execute(
            ownerSession(),
            RecordPurchaseInput(
                idempotencyKey = "pur-159-2",
                purchaseAtEpochMillis = 1_766_210_000_000L,
                lines = listOf(RecordPurchaseLineInput(itemSeedMl, 50, UnitType.ML, 150_000L))
            )
        ) as DomainResult.Success
        val b2Id = b2Res.data.lines.single().batch.id

        // OUT adjustment for 50 ml (EXPIRED): consumes 30 from b1 (60_000) + 20 from b2 (60_000) = 120_000
        val outRes = createAdjustmentUseCase.execute(
            ownerSession(),
            CreateStockAdjustmentInput(
                idempotencyKey = "adj-out-159",
                inventoryItemId = itemSeedMl,
                unitType = UnitType.ML,
                direction = StockAdjustmentDirection.OUT,
                quantity = 50,
                reasonCategory = StockAdjustmentCategory.EXPIRED,
                reasonDetail = "Bibit kedaluwarsa dimusnahkan",
                occurredAtEpochMillis = 1_766_270_000_000L,
                ownerPin = ownerPinA.toCharArray()
            )
        ) as DomainResult.Success

        assertEquals(0L, outRes.data.adjustment.acquisitionCostTotal)
        assertNull(outRes.data.adjustment.batchId) // spans 2 batches
        assertNull(outRes.data.createdBatch)
        assertEquals(80L, outRes.data.stockBalanceBefore)
        assertEquals(30L, outRes.data.stockBalanceAfter)
        assertEquals(120_000L, outRes.data.totalAllocatedCostIdr)
        assertEquals(2, outRes.data.allocations.size)
        assertEquals(b1Id, outRes.data.allocations[0].batchId)
        assertEquals(30, outRes.data.allocations[0].quantity)
        assertEquals(60_000L, outRes.data.allocations[0].allocatedCostTotal)
        assertEquals(b2Id, outRes.data.allocations[1].batchId)
        assertEquals(20, outRes.data.allocations[1].quantity)
        assertEquals(60_000L, outRes.data.allocations[1].allocatedCostTotal)

        // Insufficient stock OUT (request 31 ml when only 30 ml remains) -> rejects cleanly without partial mutation
        val failInsufficient = createAdjustmentUseCase.execute(
            ownerSession(),
            CreateStockAdjustmentInput(
                idempotencyKey = "adj-out-too-much",
                inventoryItemId = itemSeedMl,
                unitType = UnitType.ML,
                direction = StockAdjustmentDirection.OUT,
                quantity = 31,
                reasonCategory = StockAdjustmentCategory.DAMAGED,
                reasonDetail = "Melebihi sisa stok",
                occurredAtEpochMillis = 1_766_275_000_000L,
                ownerPin = ownerPinA.toCharArray()
            )
        )
        assertTrue(failInsufficient is DomainResult.Failure)
        assertEquals(ErrorCode.INSUFFICIENT_STOCK, (failInsufficient as DomainResult.Failure).code)

        val storedB2 = db.catalogStockCoreDao().getInventoryBatch(tenantA, b2Id)!!
        assertEquals(30, storedB2.remainingQuantity)
        assertEquals(90_000L, storedB2.remainingAcquisitionCostTotal)
    }

    @Test
    fun tc160_categoryDirectionMatrixEnforcedAcrossAllCategories() = runBlocking {
        // Seed initial stock for OUT checks
        receivingUseCase.execute(
            ownerSession(),
            RecordPurchaseInput(
                idempotencyKey = "pur-160-seed",
                purchaseAtEpochMillis = 1_766_200_000_000L,
                lines = listOf(RecordPurchaseLineInput(itemSeedMl, 200, UnitType.ML, 400_000L))
            )
        )

        // DAMAGED, LOST, EXPIRED reject IN, allow OUT
        for (cat in listOf(
            StockAdjustmentCategory.DAMAGED,
            StockAdjustmentCategory.LOST,
            StockAdjustmentCategory.EXPIRED
        )) {
            val resIn = createAdjustmentUseCase.execute(
                ownerSession(),
                CreateStockAdjustmentInput(
                    idempotencyKey = "mat-${cat.name}-IN",
                    inventoryItemId = itemSeedMl,
                    unitType = UnitType.ML,
                    direction = StockAdjustmentDirection.IN,
                    quantity = 5,
                    reasonCategory = cat,
                    reasonDetail = "Uji matriks ${cat.name} IN",
                    acquisitionCostTotal = 10_000L,
                    occurredAtEpochMillis = 1_766_260_000_000L,
                    ownerPin = ownerPinA.toCharArray()
                )
            )
            assertTrue("${cat.name} + IN must fail", resIn is DomainResult.Failure)
            assertEquals(ErrorCode.VALIDATION_ERROR, (resIn as DomainResult.Failure).code)

            val resOut = createAdjustmentUseCase.execute(
                ownerSession(),
                CreateStockAdjustmentInput(
                    idempotencyKey = "mat-${cat.name}-OUT",
                    inventoryItemId = itemSeedMl,
                    unitType = UnitType.ML,
                    direction = StockAdjustmentDirection.OUT,
                    quantity = 5,
                    reasonCategory = cat,
                    reasonDetail = "Uji matriks ${cat.name} OUT",
                    occurredAtEpochMillis = 1_766_261_000_000L,
                    ownerPin = ownerPinA.toCharArray()
                )
            )
            assertTrue("${cat.name} + OUT must succeed", resOut is DomainResult.Success)
        }

        // RECORDING_ERROR, OTHER allow both IN and OUT
        for (cat in listOf(StockAdjustmentCategory.RECORDING_ERROR, StockAdjustmentCategory.OTHER)) {
            val resIn = createAdjustmentUseCase.execute(
                ownerSession(),
                CreateStockAdjustmentInput(
                    idempotencyKey = "mat-${cat.name}-IN",
                    inventoryItemId = itemSeedMl,
                    unitType = UnitType.ML,
                    direction = StockAdjustmentDirection.IN,
                    quantity = 5,
                    reasonCategory = cat,
                    reasonDetail = "Uji matriks ${cat.name} IN",
                    acquisitionCostTotal = 10_000L,
                    occurredAtEpochMillis = 1_766_262_000_000L,
                    ownerPin = ownerPinA.toCharArray()
                )
            )
            assertTrue("${cat.name} + IN must succeed", resIn is DomainResult.Success)

            val resOut = createAdjustmentUseCase.execute(
                ownerSession(),
                CreateStockAdjustmentInput(
                    idempotencyKey = "mat-${cat.name}-OUT",
                    inventoryItemId = itemSeedMl,
                    unitType = UnitType.ML,
                    direction = StockAdjustmentDirection.OUT,
                    quantity = 5,
                    reasonCategory = cat,
                    reasonDetail = "Uji matriks ${cat.name} OUT",
                    occurredAtEpochMillis = 1_766_263_000_000L,
                    ownerPin = ownerPinA.toCharArray()
                )
            )
            assertTrue("${cat.name} + OUT must succeed", resOut is DomainResult.Success)
        }
    }

    @Test
    fun tc161_negativeGuardsCostPinLockoutCashierTenantMismatchAndIdempotency() = runBlocking {
        // Seed stock for OUT & idempotency tests
        receivingUseCase.execute(
            ownerSession(),
            RecordPurchaseInput(
                idempotencyKey = "pur-161-seed",
                purchaseAtEpochMillis = 1_766_200_000_000L,
                lines = listOf(RecordPurchaseLineInput(itemSeedMl, 50, UnitType.ML, 100_000L))
            )
        )

        // 1. IN with null/zero/negative cost rejected
        for (badCost in listOf<Long?>(null, 0L, -5_000L)) {
            val res = createAdjustmentUseCase.execute(
                ownerSession(),
                CreateStockAdjustmentInput(
                    idempotencyKey = "bad-in-cost-$badCost",
                    inventoryItemId = itemSeedMl,
                    unitType = UnitType.ML,
                    direction = StockAdjustmentDirection.IN,
                    quantity = 5,
                    reasonCategory = StockAdjustmentCategory.RECORDING_ERROR,
                    reasonDetail = "Uji biaya invalid",
                    acquisitionCostTotal = badCost,
                    occurredAtEpochMillis = 1_766_260_000_000L,
                    ownerPin = ownerPinA.toCharArray()
                )
            )
            assertTrue("IN with cost=$badCost must fail", res is DomainResult.Failure)
        }

        // 2. OUT with non-zero cost or expiryDate rejected
        val outWithCost = createAdjustmentUseCase.execute(
            ownerSession(),
            CreateStockAdjustmentInput(
                idempotencyKey = "bad-out-cost",
                inventoryItemId = itemSeedMl,
                unitType = UnitType.ML,
                direction = StockAdjustmentDirection.OUT,
                quantity = 5,
                reasonCategory = StockAdjustmentCategory.LOST,
                reasonDetail = "Uji biaya OUT non-zero",
                acquisitionCostTotal = 10_000L,
                occurredAtEpochMillis = 1_766_260_000_000L,
                ownerPin = ownerPinA.toCharArray()
            )
        )
        assertTrue(outWithCost is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (outWithCost as DomainResult.Failure).code)

        // 3. Overflow on unit_cost_scaled rejected cleanly
        val overflowCost = createAdjustmentUseCase.execute(
            ownerSession(),
            CreateStockAdjustmentInput(
                idempotencyKey = "overflow-cost",
                inventoryItemId = itemSeedMl,
                unitType = UnitType.ML,
                direction = StockAdjustmentDirection.IN,
                quantity = 2,
                reasonCategory = StockAdjustmentCategory.OTHER,
                reasonDetail = "Overflow test",
                acquisitionCostTotal = Long.MAX_VALUE / 10L,
                occurredAtEpochMillis = 1_766_260_000_000L,
                ownerPin = ownerPinA.toCharArray()
            )
        )
        assertTrue(overflowCost is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (overflowCost as DomainResult.Failure).code)

        // 4. CASHIER denied (even if ADJUST_STOCK added to effectivePermissions)
        val cashierDenied = createAdjustmentUseCase.execute(
            cashierSession(withForgedAdjust = true),
            CreateStockAdjustmentInput(
                idempotencyKey = "cashier-try",
                inventoryItemId = itemSeedMl,
                unitType = UnitType.ML,
                direction = StockAdjustmentDirection.OUT,
                quantity = 5,
                reasonCategory = StockAdjustmentCategory.DAMAGED,
                reasonDetail = "Kasir coba adjustment",
                occurredAtEpochMillis = 1_766_260_000_000L,
                ownerPin = ownerPinA.toCharArray()
            )
        )
        assertTrue(cashierDenied is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (cashierDenied as DomainResult.Failure).code)

        // 5. RECOVERY_MODE blocked
        val recoveryBlocked = createAdjustmentUseCase.execute(
            ownerSession(status = SubscriptionStatus.RECOVERY_MODE),
            CreateStockAdjustmentInput(
                idempotencyKey = "recovery-try",
                inventoryItemId = itemSeedMl,
                unitType = UnitType.ML,
                direction = StockAdjustmentDirection.OUT,
                quantity = 5,
                reasonCategory = StockAdjustmentCategory.DAMAGED,
                reasonDetail = "Recovery mode",
                occurredAtEpochMillis = 1_766_260_000_000L,
                ownerPin = ownerPinA.toCharArray()
            )
        )
        assertTrue(recoveryBlocked is DomainResult.Failure)
        assertEquals(ErrorCode.LICENSE_EXPIRED, (recoveryBlocked as DomainResult.Failure).code)

        // 6. Cross-tenant item -> TENANT_MISMATCH
        val crossTenant = createAdjustmentUseCase.execute(
            ownerSession(),
            CreateStockAdjustmentInput(
                idempotencyKey = "xt-try",
                inventoryItemId = itemTenantBMl,
                unitType = UnitType.ML,
                direction = StockAdjustmentDirection.OUT,
                quantity = 5,
                reasonCategory = StockAdjustmentCategory.LOST,
                reasonDetail = "Akses tenant B",
                occurredAtEpochMillis = 1_766_260_000_000L,
                ownerPin = ownerPinA.toCharArray()
            )
        )
        assertTrue(crossTenant is DomainResult.Failure)
        assertEquals(ErrorCode.TENANT_MISMATCH, (crossTenant as DomainResult.Failure).code)

        // 7. PIN verification + lockout policy + toString redaction
        val sampleInput = CreateStockAdjustmentInput(
            idempotencyKey = "idem-161",
            inventoryItemId = itemSeedMl,
            unitType = UnitType.ML,
            direction = StockAdjustmentDirection.OUT,
            quantity = 10,
            reasonCategory = StockAdjustmentCategory.DAMAGED,
            reasonDetail = "Botol pecah",
            occurredAtEpochMillis = 1_766_265_000_000L,
            ownerPin = ownerPinA.toCharArray()
        )
        assertFalse(sampleInput.toString().contains(ownerPinA))
        assertTrue(sampleInput.toString().contains("[REDACTED]"))

        val lockoutPolicy = LockoutPolicy()
        repeat(lockoutPolicy.firstThreshold) {
            val badPin = createAdjustmentUseCase.execute(
                ownerSession(),
                sampleInput.copy(ownerPin = "000000".toCharArray())
            )
            assertTrue(badPin is DomainResult.Failure)
            assertEquals(ErrorCode.PERMISSION_DENIED, (badPin as DomainResult.Failure).code)
        }
        // Locked out -> even correct PIN blocked until lockout window expires
        val lockedTry = createAdjustmentUseCase.execute(
            ownerSession(),
            sampleInput.copy(ownerPin = ownerPinA.toCharArray())
        )
        assertTrue(lockedTry is DomainResult.Failure)
        assertTrue((lockedTry as DomainResult.Failure).safeMessage.contains("dikunci", ignoreCase = true))

        // Advance clock past lockout -> succeeds & resets failedAttempts
        clockMillis.addAndGet(lockoutPolicy.firstDurationMillis + 1_000L)
        val firstSuccess = createAdjustmentUseCase.execute(
            ownerSession(),
            sampleInput.copy(ownerPin = ownerPinA.toCharArray())
        ) as DomainResult.Success
        assertFalse(firstSuccess.data.isIdempotentReplay)
        assertEquals(0, db.tenantCoreDao().getCredential(tenantA, ownerA)!!.failedAttempts)

        // 8. Idempotent replay returns exact same records without duplicate rows; conflict fails cleanly
        val replay = createAdjustmentUseCase.execute(
            ownerSession(),
            sampleInput.copy(ownerPin = ownerPinA.toCharArray())
        ) as DomainResult.Success
        assertTrue(replay.data.isIdempotentReplay)
        assertEquals(firstSuccess.data.adjustment.id, replay.data.adjustment.id)
        assertEquals(firstSuccess.data.ledger.id, replay.data.ledger.id)
        assertEquals(firstSuccess.data.totalAllocatedCostIdr, replay.data.totalAllocatedCostIdr)
        assertEquals(1, db.catalogStockCoreDao().getStockAdjustmentsByItem(tenantA, itemSeedMl).size)

        val conflict = createAdjustmentUseCase.execute(
            ownerSession(),
            sampleInput.copy(quantity = 12, ownerPin = ownerPinA.toCharArray())
        )
        assertTrue(conflict is DomainResult.Failure)
        assertEquals(ErrorCode.IDEMPOTENCY_CONFLICT, (conflict as DomainResult.Failure).code)
    }

    @Test
    fun tc162_rollbackOnMidTransactionFailureLeavesDatabaseUntouched() = runBlocking {
        val clock = ClockProvider { clockMillis.get() }

        // Seed 40 ml @ 80_000
        val seedPurchase = receivingUseCase.execute(
            ownerSession(),
            RecordPurchaseInput(
                idempotencyKey = "pur-162-seed",
                purchaseAtEpochMillis = 1_766_200_000_000L,
                lines = listOf(RecordPurchaseLineInput(itemSeedMl, 40, UnitType.ML, 80_000L))
            )
        ) as DomainResult.Success
        val batchId = seedPurchase.data.lines.single().batch.id
        val auditCountBefore = db.catalogStockCoreDao().getAuditLogs(tenantA).size

        // Fail inside transaction AFTER batch/ledger/adjustment inserts during AuditHashChain.append (4th idGenerator call for IN)
        val inCallCount = AtomicInteger(0)
        val failingInRepo = RoomStockAdjustmentRepository(
            database = db,
            pinHasher = pinHasher,
            clockProvider = clock,
            idGenerator = {
                if (inCallCount.incrementAndGet() == 4) {
                    throw SQLiteException("Simulated I/O error before commit on IN")
                }
                "fail-in-${inCallCount.get()}"
            }
        )
        val failingInResult = failingInRepo.createStockAdjustment(
            ownerSession(),
            CreateStockAdjustmentInput(
                idempotencyKey = "adj-in-rollback",
                inventoryItemId = itemSeedMl,
                unitType = UnitType.ML,
                direction = StockAdjustmentDirection.IN,
                quantity = 15,
                reasonCategory = StockAdjustmentCategory.OTHER,
                reasonDetail = "Uji rollback IN",
                acquisitionCostTotal = 45_000L,
                occurredAtEpochMillis = 1_766_270_000_000L,
                ownerPin = ownerPinA.toCharArray()
            )
        )
        assertTrue(failingInResult is DomainResult.Failure)
        assertEquals(ErrorCode.DATABASE_WRITE_FAILED, (failingInResult as DomainResult.Failure).code)
        assertEquals(0, db.catalogStockCoreDao().getStockAdjustmentsByTenant(tenantA).size)
        assertEquals(1, db.catalogStockCoreDao().getBatchesForItemFifo(tenantA, itemSeedMl).size)
        assertEquals(auditCountBefore, db.catalogStockCoreDao().getAuditLogs(tenantA).size)
        assertNull(
            db.catalogStockCoreDao().getLedgerByIdempotencyKey(
                tenantA,
                com.sumberbarokah.posparfumrefill.domain.inventory.StockAdjustmentCalculator
                    .deriveLedgerIdempotencyKey("adj-in-rollback")
            )
        )

        // Fail inside transaction AFTER ledger + batch consumption + allocation + adjustment inserts during AuditHashChain.append (4th idGenerator call for OUT)
        val outCallCount = AtomicInteger(0)
        val failingOutRepo = RoomStockAdjustmentRepository(
            database = db,
            pinHasher = pinHasher,
            clockProvider = clock,
            idGenerator = {
                if (outCallCount.incrementAndGet() == 4) {
                    throw SQLiteException("Simulated I/O error before commit on OUT")
                }
                "fail-out-${outCallCount.get()}"
            }
        )
        val failingOutResult = failingOutRepo.createStockAdjustment(
            ownerSession(),
            CreateStockAdjustmentInput(
                idempotencyKey = "adj-out-rollback",
                inventoryItemId = itemSeedMl,
                unitType = UnitType.ML,
                direction = StockAdjustmentDirection.OUT,
                quantity = 15,
                reasonCategory = StockAdjustmentCategory.DAMAGED,
                reasonDetail = "Uji rollback OUT",
                occurredAtEpochMillis = 1_766_275_000_000L,
                ownerPin = ownerPinA.toCharArray()
            )
        )
        assertTrue(failingOutResult is DomainResult.Failure)
        assertEquals(ErrorCode.DATABASE_WRITE_FAILED, (failingOutResult as DomainResult.Failure).code)

        // Original batch completely untouched, zero adjustment/allocation/ledger/audit rows leaked
        val storedBatch = db.catalogStockCoreDao().getInventoryBatch(tenantA, batchId)!!
        assertEquals(40, storedBatch.remainingQuantity)
        assertEquals(80_000L, storedBatch.remainingAcquisitionCostTotal)
        assertEquals(0, db.catalogStockCoreDao().getStockAdjustmentsByTenant(tenantA).size)
        assertEquals(auditCountBefore, db.catalogStockCoreDao().getAuditLogs(tenantA).size)
        assertNull(
            db.catalogStockCoreDao().getLedgerByIdempotencyKey(
                tenantA,
                com.sumberbarokah.posparfumrefill.domain.inventory.StockAdjustmentCalculator
                    .deriveLedgerIdempotencyKey("adj-out-rollback")
            )
        )
    }

    private suspend fun seedBaseData() {
        val now = clockMillis.get()
        db.tenantCoreDao().insertTenant(
            TenantEntity(tenantA, "TOK-A", "Sumber Barokah A", "Owner A", "08111", TenantStatus.ACTIVE, now, now, now)
        )
        db.tenantCoreDao().insertTenant(
            TenantEntity(tenantB, "TOK-B", "Sumber Barokah B", "Owner B", "08222", TenantStatus.ACTIVE, now, now, now)
        )
        db.tenantCoreDao().insertUser(
            AppUserEntity(ownerA, tenantA, "Pemilik A", UserRole.OWNER, 1, now, now)
        )
        db.tenantCoreDao().insertUser(
            AppUserEntity(cashierA, tenantA, "Kasir A", UserRole.CASHIER, 1, now, now)
        )
        db.tenantCoreDao().insertUser(
            AppUserEntity(ownerB, tenantB, "Pemilik B", UserRole.OWNER, 1, now, now)
        )

        val hashA = (pinHasher.hashPin(ownerPinA.toCharArray()) as DomainResult.Success).data
        db.tenantCoreDao().insertCredential(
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
        val hashB = (pinHasher.hashPin(ownerPinB.toCharArray()) as DomainResult.Success).data
        db.tenantCoreDao().insertCredential(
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

        db.catalogStockCoreDao().insertProduct(
            ProductCatalogEntity("prod-seed-a", tenantA, "SEED", "Oud Royal", "Brand A", 1, now, now)
        )
        db.catalogStockCoreDao().insertProduct(
            ProductCatalogEntity("prod-seed-b", tenantB, "SEED", "Baccarat", "Brand B", 1, now, now)
        )
        db.catalogStockCoreDao().insertInventoryItem(
            InventoryItemEntity(itemSeedMl, tenantA, "prod-seed-a", "Bibit Oud Royal", "SEED", "ML", 1, 1, now, now)
        )
        db.catalogStockCoreDao().insertInventoryItem(
            InventoryItemEntity(itemInactiveMl, tenantA, "prod-seed-a", "Bibit Nonaktif", "SEED", "ML", 1, 0, now, now)
        )
        db.catalogStockCoreDao().insertInventoryItem(
            InventoryItemEntity(itemTenantBMl, tenantB, "prod-seed-b", "Bibit Baccarat", "SEED", "ML", 1, 1, now, now)
        )
    }

    private fun ownerSession(
        status: SubscriptionStatus = SubscriptionStatus.ACTIVE
    ): SessionContext = SessionContext(
        tenantId = TenantId(tenantA),
        userId = UserId(ownerA),
        role = UserRole.OWNER,
        deviceId = DeviceId("dev-a"),
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = status,
            activeEntitlements = emptySet(),
            clockAnomaly = false,
            verifiedAtEpochMillis = clockMillis.get()
        ),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.OWNER),
        isAuthenticated = true
    )

    private fun cashierSession(withForgedAdjust: Boolean = false): SessionContext = SessionContext(
        tenantId = TenantId(tenantA),
        userId = UserId(cashierA),
        role = UserRole.CASHIER,
        deviceId = DeviceId("dev-a"),
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = emptySet(),
            clockAnomaly = false,
            verifiedAtEpochMillis = clockMillis.get()
        ),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.CASHIER) +
            if (withForgedAdjust) setOf(InventoryCostConstants.PERMISSION_ADJUST_STOCK) else emptySet(),
        isAuthenticated = true
    )
}
