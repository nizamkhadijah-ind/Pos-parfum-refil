package com.sumberbarokah.posparfumrefill.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryBatchEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryItemEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ProductCatalogEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PurchaseEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PurchaseLineEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantEntity
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.inventory.ConsumeStockInput
import com.sumberbarokah.posparfumrefill.domain.inventory.ConsumeStockFifoUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.FifoCostCalculator
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryBatchRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryCostConstants
import com.sumberbarokah.posparfumrefill.domain.inventory.StockConsumptionMovementType
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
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

/**
 * Pengujian unit & integrasi Room untuk T06 tahap 2: FIFO & Perhitungan HPP Konsumsi Stok.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FifoConsumptionTest {

    private lateinit var context: Context
    private lateinit var db: PosParfumDatabase
    private lateinit var repository: RoomFifoConsumptionRepository
    private lateinit var useCase: ConsumeStockFifoUseCase

    private val idCounter = AtomicInteger(0)
    private val fixedNow = 1_766_200_000_000L
    private val occurredAt = 1_766_190_000_000L

    private val tenantA = "t-a"
    private val tenantB = "t-b"
    private val ownerA = "u-owner-a"
    private val cashierA = "u-cashier-a"
    private val ownerB = "u-owner-b"

    private val itemSeedA = "item-seed-a"
    private val itemOtherA = "item-other-a"
    private val itemInactiveA = "item-inactive-a"
    private val itemSeedB = "item-seed-b"

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        idCounter.set(0)
        db = Room.inMemoryDatabaseBuilder(context, PosParfumDatabase::class.java)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .build()
        repository = RoomFifoConsumptionRepository(
            database = db,
            clockProvider = ClockProvider { fixedNow },
            idGenerator = { "fifo-id-${idCounter.incrementAndGet()}" }
        )
        useCase = ConsumeStockFifoUseCase(repository)
        seedBaseData()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun singleBatchPartialConsumption_updatesRemainingQuantityAndCostAccurately() = runBlocking {
        // 100 ml total cost 100_003 (unit_cost_scaled intentionally different/truncated if ever misused)
        insertBatch("b1", tenantA, itemSeedA, "pl1", receivedAt = 1000L, createdAt = 1000L, initialQty = 100, remainingQty = 100, acquisitionCost = 100_003L, unitCostScaled = 999_999_999L, remainingCost = 100_003L)

        val result = useCase.execute(
            actorSession = ownerSession(),
            input = ConsumeStockInput(
                idempotencyKey = "consume-single-1",
                inventoryItemId = itemSeedA,
                quantity = 30,
                unitType = UnitType.ML,
                movementType = StockConsumptionMovementType.SALE_OUT,
                referenceType = "SALE",
                referenceId = "tx-1",
                occurredAtEpochMillis = occurredAt,
                reason = "Penjualan 30ml"
            )
        )

        assertTrue(result is DomainResult.Success)
        val data = (result as DomainResult.Success).data
        assertFalse(data.isIdempotentReplay)
        assertFalse(data.isCostRedacted)
        assertEquals(30, data.totalConsumedQuantity)
        // floor(100_003 * 30 / 100) = floor(3_000_090 / 100) = 30_000 (NOT 30 * unit_cost_scaled!)
        assertEquals(30_000L, data.totalCostAmountIdr)
        assertEquals(1, data.allocations.size)
        assertEquals("b1", data.allocations.single().batchId)
        assertEquals(30_000L, data.allocations.single().allocatedCostTotal)
        assertEquals(-30, data.ledger.quantityDelta)
        assertEquals("b1", data.ledger.batchId)

        val batchAfter = db.catalogStockCoreDao().getInventoryBatch(tenantA, "b1")!!
        assertEquals(70, batchAfter.remainingQuantity)
        assertEquals(70_003L, batchAfter.remainingAcquisitionCostTotal)
        // acquisition_cost_total and unit_cost_scaled remain immutable
        assertEquals(100_003L, batchAfter.acquisitionCostTotal)
        assertEquals(999_999_999L, batchAfter.unitCostScaled)
    }

    @Test
    fun multiBatchConsumption_followsFifoAndDeterministicTieBreaker() = runBlocking {
        // Insert intentionally out of FIFO order to verify ordering: received_at ASC -> created_at ASC -> id ASC
        insertBatch("b-later-rec", tenantA, itemSeedA, "pl1", receivedAt = 3000L, createdAt = 500L, initialQty = 50, remainingQty = 50, acquisitionCost = 100_000L, unitCostScaled = 2_000_000_000L, remainingCost = 100_000L)
        insertBatch("b-tie-b", tenantA, itemSeedA, "pl2", receivedAt = 1000L, createdAt = 200L, initialQty = 20, remainingQty = 20, acquisitionCost = 20_000L, unitCostScaled = 1_000_000_000L, remainingCost = 20_000L)
        insertBatch("b-tie-a2", tenantA, itemSeedA, "pl3", receivedAt = 1000L, createdAt = 100L, initialQty = 10, remainingQty = 10, acquisitionCost = 15_000L, unitCostScaled = 1_500_000_000L, remainingCost = 15_000L)
        insertBatch("b-tie-a1", tenantA, itemSeedA, "pl4", receivedAt = 1000L, createdAt = 100L, initialQty = 15, remainingQty = 15, acquisitionCost = 30_000L, unitCostScaled = 2_000_000_000L, remainingCost = 30_000L)
        // Also an unrelated item & tenant B batch that MUST NOT be touched
        insertBatch("b-other-item", tenantA, itemOtherA, "pl5", receivedAt = 100L, createdAt = 100L, initialQty = 50, remainingQty = 50, acquisitionCost = 50_000L, unitCostScaled = 1_000_000_000L, remainingCost = 50_000L)
        insertBatch("b-tenant-b", tenantB, itemSeedB, "pl-b1", receivedAt = 100L, createdAt = 100L, initialQty = 50, remainingQty = 50, acquisitionCost = 50_000L, unitCostScaled = 1_000_000_000L, remainingCost = 50_000L)

        // Expected FIFO order for itemSeedA:
        // 1. b-tie-a1 (received=1000, created=100, id="b-tie-a1", qty=15, cost=30_000)
        // 2. b-tie-a2 (received=1000, created=100, id="b-tie-a2", qty=10, cost=15_000)
        // 3. b-tie-b  (received=1000, created=200, id="b-tie-b",  qty=20, cost=20_000)
        // 4. b-later-rec (received=3000, created=500, qty=50, cost=100_000)
        // Consume 55 ml -> 15 (30k) + 10 (15k) + 20 (20k) + 10 from b-later-rec (floor(100_000*10/50)=20k)
        val result = useCase.execute(
            actorSession = ownerSession(),
            input = ConsumeStockInput(
                idempotencyKey = "consume-multi-fifo",
                inventoryItemId = itemSeedA,
                quantity = 55,
                unitType = UnitType.ML,
                movementType = StockConsumptionMovementType.REFILL_USE,
                referenceType = "SALE",
                referenceId = "tx-multi",
                occurredAtEpochMillis = occurredAt
            )
        )

        assertTrue(result is DomainResult.Success)
        val data = (result as DomainResult.Success).data
        assertEquals(listOf("b-tie-a1", "b-tie-a2", "b-tie-b", "b-later-rec"), data.allocations.map { it.batchId })
        assertEquals(listOf(15, 10, 20, 10), data.allocations.map { it.quantity })
        assertEquals(listOf(30_000L, 15_000L, 20_000L, 20_000L), data.allocations.map { it.allocatedCostTotal })
        assertEquals(85_000L, data.totalCostAmountIdr)
        assertEquals(data.allocations.sumOf { it.allocatedCostTotal ?: 0L }, data.totalCostAmountIdr)
        assertNull(data.ledger.batchId) // multi-batch ledger points via stock_batch_allocation

        val dao = db.catalogStockCoreDao()
        assertEquals(0, dao.getInventoryBatch(tenantA, "b-tie-a1")!!.remainingQuantity)
        assertEquals(0L, dao.getInventoryBatch(tenantA, "b-tie-a1")!!.remainingAcquisitionCostTotal)
        assertEquals(0, dao.getInventoryBatch(tenantA, "b-tie-a2")!!.remainingQuantity)
        assertEquals(0L, dao.getInventoryBatch(tenantA, "b-tie-a2")!!.remainingAcquisitionCostTotal)
        assertEquals(0, dao.getInventoryBatch(tenantA, "b-tie-b")!!.remainingQuantity)
        assertEquals(0L, dao.getInventoryBatch(tenantA, "b-tie-b")!!.remainingAcquisitionCostTotal)
        assertEquals(40, dao.getInventoryBatch(tenantA, "b-later-rec")!!.remainingQuantity)
        assertEquals(80_000L, dao.getInventoryBatch(tenantA, "b-later-rec")!!.remainingAcquisitionCostTotal)

        // Unrelated item & tenant B untouched
        assertEquals(50, dao.getInventoryBatch(tenantA, "b-other-item")!!.remainingQuantity)
        assertEquals(50, dao.getInventoryBatch(tenantB, "b-tenant-b")!!.remainingQuantity)
    }

    @Test
    fun stagedConsumptions_takeExactResidualOnLastConsumptionAndMatchInitialBatchCost() = runBlocking {
        // 3 ml batch costing 100 Rupiah -> unit_cost_scaled = 33_333_333
        // Step 1: 1 ml -> floor(100 * 1 / 3) = 33 Rupiah; remaining = 2 ml, 67 Rupiah
        // Step 2: 1 ml -> floor(67 * 1 / 2) = 33 Rupiah; remaining = 1 ml, 34 Rupiah
        // Step 3: 1 ml (last) -> takes all remaining 34 Rupiah; remaining = 0 ml, 0 Rupiah
        // Sum of allocated_cost_total = 33 + 33 + 34 = 100 Rupiah exact!
        insertBatch("b-3ml", tenantA, itemSeedA, "pl1", receivedAt = 1000L, createdAt = 1000L, initialQty = 3, remainingQty = 3, acquisitionCost = 100L, unitCostScaled = 33_333_333L, remainingCost = 100L)

        val step1 = (useCase.execute(
            ownerSession(),
            ConsumeStockInput("step-1", itemSeedA, 1, UnitType.ML, StockConsumptionMovementType.SALE_OUT, "SALE", "s-1", occurredAt)
        ) as DomainResult.Success).data
        assertEquals(33L, step1.totalCostAmountIdr)

        val step2 = (useCase.execute(
            ownerSession(),
            ConsumeStockInput("step-2", itemSeedA, 1, UnitType.ML, StockConsumptionMovementType.SALE_OUT, "SALE", "s-2", occurredAt + 10)
        ) as DomainResult.Success).data
        assertEquals(33L, step2.totalCostAmountIdr)

        val step3 = (useCase.execute(
            ownerSession(),
            ConsumeStockInput("step-3", itemSeedA, 1, UnitType.ML, StockConsumptionMovementType.SALE_OUT, "SALE", "s-3", occurredAt + 20)
        ) as DomainResult.Success).data
        assertEquals(34L, step3.totalCostAmountIdr)

        val finalBatch = db.catalogStockCoreDao().getInventoryBatch(tenantA, "b-3ml")!!
        assertEquals(0, finalBatch.remainingQuantity)
        assertEquals(0L, finalBatch.remainingAcquisitionCostTotal)
        assertEquals(100L, finalBatch.acquisitionCostTotal)
        assertEquals(100L, step1.totalCostAmountIdr!! + step2.totalCostAmountIdr!! + step3.totalCostAmountIdr!!)
    }

    @Test
    fun consumptionExceedingAvailableStock_isRejectedWithZeroChanges() = runBlocking {
        insertBatch("b1", tenantA, itemSeedA, "pl1", receivedAt = 1000L, createdAt = 1000L, initialQty = 20, remainingQty = 15, acquisitionCost = 30_000L, unitCostScaled = 1_500_000_000L, remainingCost = 22_500L)

        val result = useCase.execute(
            actorSession = ownerSession(),
            input = ConsumeStockInput(
                idempotencyKey = "consume-too-much",
                inventoryItemId = itemSeedA,
                quantity = 16,
                unitType = UnitType.ML,
                movementType = StockConsumptionMovementType.SALE_OUT,
                referenceType = "SALE",
                referenceId = "tx-fail",
                occurredAtEpochMillis = occurredAt
            )
        )

        assertTrue(result is DomainResult.Failure)
        assertEquals(ErrorCode.INSUFFICIENT_STOCK, (result as DomainResult.Failure).code)
        val batch = db.catalogStockCoreDao().getInventoryBatch(tenantA, "b1")!!
        assertEquals(15, batch.remainingQuantity)
        assertEquals(22_500L, batch.remainingAcquisitionCostTotal)
        assertEquals(0, countRows("inventory_ledger"))
        assertEquals(0, countRows("stock_batch_allocation"))
    }

    @Test
    fun tenantMismatchItemMismatchAndInvalidInputsOrCorruptBatches_areRejected() = runBlocking {
        // Cross-tenant item
        val crossTenant = useCase.execute(
            ownerSession(),
            ConsumeStockInput("xt-item", itemSeedB, 5, UnitType.ML, StockConsumptionMovementType.SALE_OUT, "SALE", "tx-1", occurredAt)
        )
        assertTrue(crossTenant is DomainResult.Failure)
        assertEquals(ErrorCode.TENANT_MISMATCH, (crossTenant as DomainResult.Failure).code)

        // Inactive item
        val inactive = useCase.execute(
            ownerSession(),
            ConsumeStockInput("inactive-item", itemInactiveA, 5, UnitType.ML, StockConsumptionMovementType.SALE_OUT, "SALE", "tx-1", occurredAt)
        )
        assertTrue(inactive is DomainResult.Failure)
        assertEquals(ErrorCode.ITEM_INACTIVE, (inactive as DomainResult.Failure).code)

        // Unit mismatch
        val unitBad = useCase.execute(
            ownerSession(),
            ConsumeStockInput("unit-bad", itemSeedA, 5, UnitType.UNIT, StockConsumptionMovementType.SALE_OUT, "SALE", "tx-1", occurredAt)
        )
        assertTrue(unitBad is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (unitBad as DomainResult.Failure).code)

        // Zero & negative quantity
        val zeroQty = useCase.execute(
            ownerSession(),
            ConsumeStockInput("qty-0", itemSeedA, 0, UnitType.ML, StockConsumptionMovementType.SALE_OUT, "SALE", "tx-1", occurredAt)
        )
        assertTrue(zeroQty is DomainResult.Failure)
        assertEquals(FieldValidationCode.MUST_BE_POSITIVE, (zeroQty as DomainResult.Failure).fieldErrors["quantity"])

        val negQty = useCase.execute(
            ownerSession(),
            ConsumeStockInput("qty-neg", itemSeedA, -3, UnitType.ML, StockConsumptionMovementType.SALE_OUT, "SALE", "tx-1", occurredAt)
        )
        assertTrue(negQty is DomainResult.Failure)
        assertEquals(FieldValidationCode.MUST_BE_POSITIVE, (negQty as DomainResult.Failure).fieldErrors["quantity"])

        // Corrupt/inconsistent batch rejected at calculator/domain validation
        val negativeBatchCostCheck = FifoCostCalculator.planAllocations(
            tenantId = TenantId(tenantA),
            expectedItemId = InventoryItemId(itemSeedA),
            expectedUnitType = UnitType.ML,
            requestedQuantity = 5,
            allItemBatches = listOf(
                InventoryBatchRecord("b-corrupt", TenantId(tenantA), InventoryItemId(itemSeedA), "pl1", 1000L, null, 10, 10, UnitType.ML, 1000L, 100_000_000L, -1L, 1000L)
            )
        )
        assertTrue(negativeBatchCostCheck is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (negativeBatchCostCheck as DomainResult.Failure).code)

        val residualZeroQtyBatchCheck = FifoCostCalculator.planAllocations(
            tenantId = TenantId(tenantA),
            expectedItemId = InventoryItemId(itemSeedA),
            expectedUnitType = UnitType.ML,
            requestedQuantity = 5,
            allItemBatches = listOf(
                InventoryBatchRecord("b-zero-res", TenantId(tenantA), InventoryItemId(itemSeedA), "pl1", 1000L, null, 10, 0, UnitType.ML, 1000L, 100_000_000L, 50L, 1000L),
                InventoryBatchRecord("b-ok", TenantId(tenantA), InventoryItemId(itemSeedA), "pl2", 2000L, null, 10, 10, UnitType.ML, 1000L, 100_000_000L, 1000L, 2000L)
            )
        )
        assertTrue(residualZeroQtyBatchCheck is DomainResult.Failure)
    }

    @Test
    fun cashierSession_allowsOperationalSaleUseWhileRedactingCostAndBlockingOwnerOnlyMovements() = runBlocking {
        insertBatch("b1", tenantA, itemSeedA, "pl1", receivedAt = 1000L, createdAt = 1000L, initialQty = 50, remainingQty = 50, acquisitionCost = 100_000L, unitCostScaled = 2_000_000_000L, remainingCost = 100_000L)

        // CASHIER cannot invoke OWNER-only ADJUSTMENT_OUT even if permission set is spoofed
        val spoofedCashier = SessionContext(
            tenantId = TenantId(tenantA),
            userId = UserId(cashierA),
            role = UserRole.CASHIER,
            deviceId = DeviceId("dev-1"),
            licenseState = activeLicense(),
            effectivePermissions = setOf(
                InventoryCostConstants.PERMISSION_CREATE_SALE,
                InventoryCostConstants.PERMISSION_ADJUST_STOCK,
                InventoryCostConstants.PERMISSION_VIEW_COST_PRICE
            ),
            isAuthenticated = true
        )
        val deniedAdjust = useCase.execute(
            spoofedCashier,
            ConsumeStockInput("cashier-adj", itemSeedA, 5, UnitType.ML, StockConsumptionMovementType.ADJUSTMENT_OUT, "ADJUSTMENT", "adj-1", occurredAt)
        )
        assertTrue(deniedAdjust is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (deniedAdjust as DomainResult.Failure).code)

        // CASHIER executing SALE_OUT succeeds, persists real COGS in DB, but REDACTS cost fields in result & audit log
        val cashierSale = useCase.execute(
            spoofedCashier,
            ConsumeStockInput("cashier-sale", itemSeedA, 10, UnitType.ML, StockConsumptionMovementType.SALE_OUT, "SALE", "tx-cashier", occurredAt)
        )
        assertTrue(cashierSale is DomainResult.Success)
        val data = (cashierSale as DomainResult.Success).data
        assertTrue(data.isCostRedacted)
        assertNull(data.totalCostAmountIdr)
        assertNull(data.allocations.single().allocatedCostTotal)

        // Verify persisted allocation & audit log integrity in DB (DB stores 20_000, audit has NO cost numbers)
        val persistedAllocations = db.catalogStockCoreDao().getStockBatchAllocationsByLedger(tenantA, data.ledger.id)
        assertEquals(20_000L, persistedAllocations.single().allocatedCostTotal)
        val auditSummary = db.catalogStockCoreDao().getAuditLogs(tenantA).single().changeSummary.orEmpty()
        assertFalse(auditSummary.contains("20000"))
        assertFalse(auditSummary.contains("20_000"))
    }

    @Test
    fun idempotency_replaysSamePayloadWithoutDoubleDeductionAndRejectsDifferentPayload() = runBlocking {
        insertBatch("b1", tenantA, itemSeedA, "pl1", receivedAt = 1000L, createdAt = 1000L, initialQty = 50, remainingQty = 50, acquisitionCost = 100_000L, unitCostScaled = 2_000_000_000L, remainingCost = 100_000L)

        val input = ConsumeStockInput(
            idempotencyKey = "idem-consume-1",
            inventoryItemId = itemSeedA,
            quantity = 15,
            unitType = UnitType.ML,
            movementType = StockConsumptionMovementType.WASH_USE,
            referenceType = "SALE_SERVICE",
            referenceId = "svc-1",
            occurredAtEpochMillis = occurredAt
        )
        val first = (useCase.execute(ownerSession(), input) as DomainResult.Success).data
        assertFalse(first.isIdempotentReplay)
        assertEquals(30_000L, first.totalCostAmountIdr)

        // Replay with identical key and payload
        val replay = (useCase.execute(ownerSession(), input) as DomainResult.Success).data
        assertTrue(replay.isIdempotentReplay)
        assertEquals(first.ledger.id, replay.ledger.id)
        assertEquals(first.allocations.map { it.id }, replay.allocations.map { it.id })
        assertEquals(30_000L, replay.totalCostAmountIdr)

        // Batch only deducted once
        val batch = db.catalogStockCoreDao().getInventoryBatch(tenantA, "b1")!!
        assertEquals(35, batch.remainingQuantity)
        assertEquals(70_000L, batch.remainingAcquisitionCostTotal)
        assertEquals(1, countRows("inventory_ledger"))
        assertEquals(1, countRows("stock_batch_allocation"))

        // Same key with different payload -> IDEMPOTENCY_CONFLICT
        val conflict = useCase.execute(ownerSession(), input.copy(quantity = 20))
        assertTrue(conflict is DomainResult.Failure)
        assertEquals(ErrorCode.IDEMPOTENCY_CONFLICT, (conflict as DomainResult.Failure).code)
        assertEquals(35, db.catalogStockCoreDao().getInventoryBatch(tenantA, "b1")!!.remainingQuantity)
    }

    @Test
    fun midTransactionFailure_rollsBackBatchUpdateLedgerAndAllocationsAndPreservesHistory() = runBlocking {
        insertBatch("b1", tenantA, itemSeedA, "pl1", receivedAt = 1000L, createdAt = 1000L, initialQty = 40, remainingQty = 40, acquisitionCost = 80_000L, unitCostScaled = 2_000_000_000L, remainingCost = 80_000L)
        insertBatch("b2", tenantA, itemSeedA, "pl2", receivedAt = 2000L, createdAt = 2000L, initialQty = 40, remainingQty = 40, acquisitionCost = 120_000L, unitCostScaled = 3_000_000_000L, remainingCost = 120_000L)

        // Seed one historical consumption before the failure to verify historical records remain intact
        val historical = (useCase.execute(
            ownerSession(),
            ConsumeStockInput("hist-1", itemSeedA, 10, UnitType.ML, StockConsumptionMovementType.SALE_OUT, "SALE", "tx-hist", occurredAt - 1000L)
        ) as DomainResult.Success).data
        val histBatchBefore = db.catalogStockCoreDao().getInventoryBatch(tenantA, "b1")!!
        assertEquals(30, histBatchBefore.remainingQuantity)
        assertEquals(60_000L, histBatchBefore.remainingAcquisitionCostTotal)
        val histAllocBefore = db.catalogStockCoreDao().getStockBatchAllocationsByLedger(tenantA, historical.ledger.id)

        // Trigger aborts when inserting the 2nd allocation row of a multi-batch consumption
        db.openHelper.writableDatabase.execSQL(
            """
            CREATE TRIGGER trg_test_fail_second_allocation
            BEFORE INSERT ON stock_batch_allocation
            WHEN NEW.batch_id = 'b2'
            BEGIN
                SELECT RAISE(ABORT, 'SIMULATED_ALLOCATION_FAILURE');
            END
            """.trimIndent()
        )

        // Consume 50 ml -> spans b1 (30 ml) + b2 (20 ml); fails on 2nd allocation -> MUST roll back b1 update and new ledger!
        val failed = useCase.execute(
            ownerSession(),
            ConsumeStockInput("fail-mid-tx", itemSeedA, 50, UnitType.ML, StockConsumptionMovementType.SALE_OUT, "SALE", "tx-fail", occurredAt)
        )

        assertTrue(failed is DomainResult.Failure)
        assertEquals(ErrorCode.DATABASE_WRITE_FAILED, (failed as DomainResult.Failure).code)

        // b1 and b2 untouched from pre-failure state
        assertEquals(histBatchBefore, db.catalogStockCoreDao().getInventoryBatch(tenantA, "b1"))
        assertEquals(40, db.catalogStockCoreDao().getInventoryBatch(tenantA, "b2")!!.remainingQuantity)
        assertEquals(120_000L, db.catalogStockCoreDao().getInventoryBatch(tenantA, "b2")!!.remainingAcquisitionCostTotal)

        // Historical ledger & allocation completely intact, no new rows leaked
        assertEquals(1, countRows("inventory_ledger"))
        assertEquals(1, countRows("stock_batch_allocation"))
        assertEquals(1, db.catalogStockCoreDao().getAuditLogs(tenantA).size)
        assertEquals(histAllocBefore, db.catalogStockCoreDao().getStockBatchAllocationsByLedger(tenantA, historical.ledger.id))
    }

    @Test
    fun largeCostValues_avoidIntermediateMultiplicationOverflow() {
        val largeRemainingCost = 5_000_000_000_000_000L // 5e15
        val plan = FifoCostCalculator.planAllocations(
            tenantId = TenantId(tenantA),
            expectedItemId = InventoryItemId(itemSeedA),
            expectedUnitType = UnitType.ML,
            requestedQuantity = 3_000,
            allItemBatches = listOf(
                InventoryBatchRecord("b-big", TenantId(tenantA), InventoryItemId(itemSeedA), "pl1", 1000L, null, 10_000, 10_000, UnitType.ML, largeRemainingCost, 500_000_000_000_000L, largeRemainingCost, 1000L)
            )
        )
        assertTrue(plan is DomainResult.Success)
        val data = (plan as DomainResult.Success).data
        assertEquals(1_500_000_000_000_000L, data.totalCostAmountIdr)
        assertEquals(3_500_000_000_000_000L, data.slices.single().remainingAcquisitionCostAfter)
    }

    private suspend fun seedBaseData() {
        val tenantDao = db.tenantCoreDao()
        val stockDao = db.catalogStockCoreDao()

        tenantDao.insertTenant(TenantEntity(tenantA, "TA", "Toko A", "Owner A", "0811", TenantStatus.ACTIVE, 1L, 1L, 1L))
        tenantDao.insertTenant(TenantEntity(tenantB, "TB", "Toko B", "Owner B", "0822", TenantStatus.ACTIVE, 1L, 1L, 1L))
        tenantDao.insertUser(AppUserEntity(ownerA, tenantA, "Owner A", UserRole.OWNER, 1, 1L, 1L))
        tenantDao.insertUser(AppUserEntity(cashierA, tenantA, "Cashier A", UserRole.CASHIER, 1, 1L, 1L))
        tenantDao.insertUser(AppUserEntity(ownerB, tenantB, "Owner B", UserRole.OWNER, 1, 1L, 1L))

        stockDao.insertProduct(ProductCatalogEntity("p-a", tenantA, "SEED", "Oud A", null, 1, 1L, 1L))
        stockDao.insertProduct(ProductCatalogEntity("p-b", tenantB, "SEED", "Oud B", null, 1, 1L, 1L))

        stockDao.insertInventoryItem(InventoryItemEntity(itemSeedA, tenantA, "p-a", "Bibit Oud A", "SEED", UnitType.ML.name, 1, 1, 1L, 1L))
        stockDao.insertInventoryItem(InventoryItemEntity(itemOtherA, tenantA, null, "Alkohol A", "ALCOHOL", UnitType.ML.name, 1, 1, 1L, 1L))
        stockDao.insertInventoryItem(InventoryItemEntity(itemInactiveA, tenantA, null, "Nonaktif A", "SEED", UnitType.ML.name, 1, 0, 1L, 1L))
        stockDao.insertInventoryItem(InventoryItemEntity(itemSeedB, tenantB, "p-b", "Bibit Oud B", "SEED", UnitType.ML.name, 1, 1, 1L, 1L))

        stockDao.insertPurchase(PurchaseEntity("pur-a", tenantA, "PO-A", null, null, 100L, 0L, null, ownerA, 100L, "POSTED"))
        stockDao.insertPurchase(PurchaseEntity("pur-b", tenantB, "PO-B", null, null, 100L, 0L, null, ownerB, 100L, "POSTED"))
        listOf("pl1", "pl2", "pl3", "pl4").forEach { plId ->
            stockDao.insertPurchaseLine(PurchaseLineEntity(plId, tenantA, "pur-a", itemSeedA, 100, UnitType.ML.name, 100_000L, 0L, 100_000L, 100L))
        }
        stockDao.insertPurchaseLine(PurchaseLineEntity("pl5", tenantA, "pur-a", itemOtherA, 100, UnitType.ML.name, 50_000L, 0L, 50_000L, 100L))
        stockDao.insertPurchaseLine(PurchaseLineEntity("pl-b1", tenantB, "pur-b", itemSeedB, 100, UnitType.ML.name, 50_000L, 0L, 50_000L, 100L))
    }

    private suspend fun insertBatch(
        id: String,
        tenantId: String,
        itemId: String,
        purchaseLineId: String,
        receivedAt: Long,
        createdAt: Long,
        initialQty: Int,
        remainingQty: Int,
        acquisitionCost: Long,
        unitCostScaled: Long,
        remainingCost: Long
    ) {
        db.catalogStockCoreDao().insertInventoryBatch(
            InventoryBatchEntity(
                id = id,
                tenantId = tenantId,
                inventoryItemId = itemId,
                purchaseLineId = purchaseLineId,
                receivedAt = receivedAt,
                expiryDate = null,
                initialQuantity = initialQty,
                remainingQuantity = remainingQty,
                unitType = UnitType.ML.name,
                acquisitionCostTotal = acquisitionCost,
                unitCostScaled = unitCostScaled,
                remainingAcquisitionCostTotal = remainingCost,
                createdAt = createdAt
            )
        )
    }

    private fun ownerSession(): SessionContext = SessionContext(
        tenantId = TenantId(tenantA),
        userId = UserId(ownerA),
        role = UserRole.OWNER,
        deviceId = DeviceId("dev-1"),
        licenseState = activeLicense(),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.OWNER),
        isAuthenticated = true
    )

    private fun activeLicense() = LicenseEntitlementSnapshot(
        planCode = PlanCode.PREMIUM,
        subscriptionStatus = SubscriptionStatus.ACTIVE,
        activeEntitlements = emptySet(),
        clockAnomaly = false,
        verifiedAtEpochMillis = fixedNow
    )

    private fun countRows(table: String): Int =
        db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM `$table`").use { cursor ->
            if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
}
