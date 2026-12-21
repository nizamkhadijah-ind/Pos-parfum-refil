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
import com.sumberbarokah.posparfumrefill.data.local.entity.SupplierEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantEntity
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryCostConstants
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseCostAllocator
import com.sumberbarokah.posparfumrefill.domain.inventory.RecordPurchaseInput
import com.sumberbarokah.posparfumrefill.domain.inventory.RecordPurchaseLineInput
import com.sumberbarokah.posparfumrefill.domain.inventory.RecordPurchaseResult
import com.sumberbarokah.posparfumrefill.domain.inventory.RecordPurchaseUseCase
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
 * Pengujian unit & integrasi Room untuk T06 tahap 1: Purchase Receiving Foundation.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PurchaseReceivingTest {

    private lateinit var context: Context
    private lateinit var db: PosParfumDatabase
    private lateinit var repository: RoomPurchaseReceivingRepository
    private lateinit var useCase: RecordPurchaseUseCase

    private val idCounter = AtomicInteger(0)
    private val fixedNow = 1_766_100_000_000L
    private val purchaseAt = 1_766_090_000_000L

    private val tenantA = "t-a"
    private val tenantB = "t-b"
    private val ownerA = "u-owner-a"
    private val cashierA = "u-cashier-a"
    private val ownerB = "u-owner-b"

    private val itemSeedMl = "item-seed-ml"
    private val itemAlkoholMl = "item-alkohol-ml"
    private val itemBotolUnit = "item-botol-unit"
    private val itemInactiveMl = "item-inactive-ml"
    private val itemTenantBMl = "item-tenant-b-ml"

    private val supplierActive = "sup-a-1"
    private val supplierInactive = "sup-a-inactive"
    private val supplierTenantB = "sup-b-1"

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        idCounter.set(0)
        db = Room.inMemoryDatabaseBuilder(context, PosParfumDatabase::class.java)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .build()
        repository = RoomPurchaseReceivingRepository(
            database = db,
            clockProvider = ClockProvider { fixedNow },
            idGenerator = { "id-${idCounter.incrementAndGet()}" }
        )
        useCase = RecordPurchaseUseCase(repository)
        seedBaseData()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun singleLinePurchase_persistsPurchaseBatchLedgerAndAuditAtomically() = runBlocking {
        val result = useCase.execute(
            actorSession = ownerSession(),
            input = RecordPurchaseInput(
                idempotencyKey = "idem-single-1",
                purchaseNumber = "PO-2026-001",
                supplierId = supplierActive,
                purchaseAtEpochMillis = purchaseAt,
                additionalCost = 0L,
                notes = "Stok awal bibit",
                lines = listOf(
                    RecordPurchaseLineInput(
                        inventoryItemId = itemSeedMl,
                        quantity = 100,
                        unitType = UnitType.ML,
                        purchasePriceTotal = 250_000L,
                        expiryDateEpochMillis = purchaseAt + 86_400_000L
                    )
                )
            )
        )

        assertTrue(result is DomainResult.Success)
        val data = (result as DomainResult.Success).data
        assertFalse(data.isIdempotentReplay)
        assertEquals(InventoryCostConstants.PURCHASE_STATUS_POSTED, data.purchase.status)
        assertEquals("PO-2026-001", data.purchase.purchaseNumber)
        assertEquals(supplierActive, data.purchase.supplierId)
        assertEquals("CV Wangi Jaya", data.purchase.supplierNameSnapshot)
        assertEquals("Stok awal bibit", data.purchase.notes)
        assertEquals(1, data.lines.size)

        val lineResult = data.lines.single()
        assertEquals(100, lineResult.purchaseLine.quantity)
        assertEquals(0L, lineResult.purchaseLine.allocatedAdditionalCost)
        assertEquals(250_000L, lineResult.purchaseLine.acquisitionCostTotal)
        assertEquals(100, lineResult.batch.initialQuantity)
        assertEquals(100, lineResult.batch.remainingQuantity)
        assertEquals(250_000L, lineResult.batch.acquisitionCostTotal)
        assertEquals(250_000L, lineResult.batch.remainingAcquisitionCostTotal)
        assertEquals(2_500_000_000L, lineResult.batch.unitCostScaled)
        assertEquals(InventoryCostConstants.MOVEMENT_TYPE_PURCHASE_IN, lineResult.ledger.movementType)
        assertEquals(100, lineResult.ledger.quantityDelta)
        assertEquals(data.purchase.id, lineResult.ledger.referenceId)
        assertEquals(lineResult.batch.id, lineResult.ledger.batchId)

        assertEquals(1, countRows("purchase"))
        assertEquals(1, countRows("purchase_line"))
        assertEquals(1, countRows("inventory_batch"))
        assertEquals(1, countRows("inventory_ledger"))
        val audits = db.catalogStockCoreDao().getAuditLogs(tenantA)
        assertEquals(1, audits.size)
        assertEquals(InventoryCostConstants.AUDIT_ACTION_PURCHASE_RECORDED, audits.single().action)
        assertEquals(data.purchase.id, audits.single().objectId)
        assertTrue(audits.single().changeSummary.orEmpty().contains("payload_hash="))
    }

    @Test
    fun multiLinePurchase_withMixedUnitsAndOptionalBlankSupplierNotes_succeeds() = runBlocking {
        val result = useCase.execute(
            actorSession = ownerSession(),
            input = RecordPurchaseInput(
                idempotencyKey = "idem-multi-1",
                supplierId = null,
                supplierNameSnapshot = "   ",
                purchaseAtEpochMillis = purchaseAt,
                additionalCost = 30_000L,
                notes = "  ",
                lines = listOf(
                    RecordPurchaseLineInput(itemSeedMl, 100, UnitType.ML, 200_000L),
                    RecordPurchaseLineInput(itemAlkoholMl, 500, UnitType.ML, 100_000L),
                    RecordPurchaseLineInput(itemBotolUnit, 50, UnitType.UNIT, 100_000L)
                )
            )
        )

        assertTrue(result is DomainResult.Success)
        val data = (result as DomainResult.Success).data
        assertNull(data.purchase.supplierId)
        assertNull(data.purchase.supplierNameSnapshot)
        assertNull(data.purchase.notes)
        assertEquals(3, data.lines.size)

        // Proportional allocation: 30_000 across [200k, 100k, 100k] (sum = 400k) -> [15_000, 7_500, 7_500]
        assertEquals(listOf(15_000L, 7_500L, 7_500L), data.lines.map { it.purchaseLine.allocatedAdditionalCost })
        assertEquals(30_000L, data.lines.sumOf { it.purchaseLine.allocatedAdditionalCost })
        assertEquals(listOf(215_000L, 107_500L, 107_500L), data.lines.map { it.batch.acquisitionCostTotal })
        assertEquals(listOf(215_000L, 107_500L, 107_500L), data.lines.map { it.batch.remainingAcquisitionCostTotal })
        assertEquals(listOf(100, 500, 50), data.lines.map { it.batch.remainingQuantity })
        assertEquals(listOf(100, 500, 50), data.lines.map { it.ledger.quantityDelta })
        assertEquals(3, countRows("inventory_batch"))
        assertEquals(3, countRows("inventory_ledger"))
    }

    @Test
    fun additionalCostAllocation_usesLargestRemainderWithDeterministicTieBreakAndExactSum() {
        // Equal prices: 100 split across [10_000, 10_000, 10_000] -> floor [33, 33, 33], all remainders equal -> tie-break index 0 gets +1
        val equalSplit = PurchaseCostAllocator.allocateAdditionalCost(100L, listOf(10_000L, 10_000L, 10_000L))
        assertTrue(equalSplit is DomainResult.Success)
        assertEquals(listOf(34L, 33L, 33L), (equalSplit as DomainResult.Success).data)
        assertEquals(100L, equalSplit.data.sum())

        // Unequal remainders: 10 split across [10, 20, 30] (sum = 60)
        // numerators: 100 (q=1, r=40), 200 (q=3, r=20), 300 (q=5, r=0) -> +1 goes to index 0 -> [2, 3, 5]
        val unequal = PurchaseCostAllocator.allocateAdditionalCost(10L, listOf(10L, 20L, 30L))
        assertTrue(unequal is DomainResult.Success)
        assertEquals(listOf(2L, 3L, 5L), (unequal as DomainResult.Success).data)

        // Two-way remainder tie on index 1 and 2: 2 split across [1, 2, 2] (sum = 5)
        // numerators: 2 (q=0, r=2), 4 (q=0, r=4), 4 (q=0, r=4) -> leftover=2 -> indices 1 and 2 get +1 -> [0, 1, 1]
        val twoWayTie = PurchaseCostAllocator.allocateAdditionalCost(2L, listOf(1L, 2L, 2L))
        assertTrue(twoWayTie is DomainResult.Success)
        assertEquals(listOf(0L, 1L, 1L), (twoWayTie as DomainResult.Success).data)

        // Overflow safety on huge Long values (BigInteger intermediate avoids Long multiplication overflow)
        val largePrice = 5_000_000_000_000_000L
        val largeAlloc = PurchaseCostAllocator.allocateAdditionalCost(
            additionalCost = 1_000_000_000_001L,
            linePurchasePrices = listOf(largePrice, largePrice, largePrice)
        )
        assertTrue(largeAlloc is DomainResult.Success)
        assertEquals(1_000_000_000_001L, (largeAlloc as DomainResult.Success).data.sum())
    }

    @Test
    fun unitCostScaled_usesExactCostScaleIntegerFloorAndPreservesRemainderInBatchTotal() = runBlocking {
        // 100_000 Rupiah / 3 ml = 33_333_333_333 mikro-Rupiah/ml (floor), total remains exact 100_000
        val result = useCase.execute(
            actorSession = ownerSession(),
            input = RecordPurchaseInput(
                idempotencyKey = "idem-scaled-1",
                purchaseAtEpochMillis = purchaseAt,
                additionalCost = 0L,
                lines = listOf(
                    RecordPurchaseLineInput(itemSeedMl, 3, UnitType.ML, 100_000L)
                )
            )
        )
        assertTrue(result is DomainResult.Success)
        val line = (result as DomainResult.Success).data.lines.single()
        assertEquals(100_000L, line.batch.acquisitionCostTotal)
        assertEquals(100_000L, line.batch.remainingAcquisitionCostTotal)
        assertEquals(33_333_333_333L, line.batch.unitCostScaled)
        assertEquals(InventoryCostConstants.COST_SCALE, 1_000_000L)

        // Overflow check on unit_cost_scaled when acquisition_cost_total * COST_SCALE / qty > Long.MAX_VALUE
        val overflowCheck = PurchaseCostAllocator.computeUnitCostScaled(
            acquisitionCostTotal = Long.MAX_VALUE / 10L,
            initialQuantity = 1
        )
        assertTrue(overflowCheck is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (overflowCheck as DomainResult.Failure).code)
    }

    @Test
    fun zeroTotalPurchasePriceWithPositiveAdditionalCost_isRejected() = runBlocking {
        val result = useCase.execute(
            actorSession = ownerSession(),
            input = RecordPurchaseInput(
                idempotencyKey = "idem-zero-price",
                purchaseAtEpochMillis = purchaseAt,
                additionalCost = 15_000L,
                lines = listOf(
                    RecordPurchaseLineInput(itemSeedMl, 10, UnitType.ML, 0L),
                    RecordPurchaseLineInput(itemAlkoholMl, 20, UnitType.ML, 0L)
                )
            )
        )
        assertTrue(result is DomainResult.Failure)
        val failure = result as DomainResult.Failure
        assertEquals(ErrorCode.VALIDATION_ERROR, failure.code)
        assertEquals(FieldValidationCode.OUT_OF_RANGE, failure.fieldErrors["additional_cost"])
        assertEquals(0, countRows("purchase"))
        assertEquals(0, countRows("inventory_batch"))
    }

    @Test
    fun zeroOrNegativeQuantityAndNegativeCost_areRejected() = runBlocking {
        val zeroQty = useCase.execute(
            actorSession = ownerSession(),
            input = RecordPurchaseInput(
                idempotencyKey = "idem-qty-zero",
                purchaseAtEpochMillis = purchaseAt,
                lines = listOf(RecordPurchaseLineInput(itemSeedMl, 0, UnitType.ML, 10_000L))
            )
        )
        assertTrue(zeroQty is DomainResult.Failure)
        assertEquals(FieldValidationCode.MUST_BE_POSITIVE, (zeroQty as DomainResult.Failure).fieldErrors["lines[0].quantity"])

        val negQty = useCase.execute(
            actorSession = ownerSession(),
            input = RecordPurchaseInput(
                idempotencyKey = "idem-qty-neg",
                purchaseAtEpochMillis = purchaseAt,
                lines = listOf(RecordPurchaseLineInput(itemSeedMl, -5, UnitType.ML, 10_000L))
            )
        )
        assertTrue(negQty is DomainResult.Failure)
        assertEquals(FieldValidationCode.MUST_BE_POSITIVE, (negQty as DomainResult.Failure).fieldErrors["lines[0].quantity"])

        val negAdditional = useCase.execute(
            actorSession = ownerSession(),
            input = RecordPurchaseInput(
                idempotencyKey = "idem-add-neg",
                purchaseAtEpochMillis = purchaseAt,
                additionalCost = -1L,
                lines = listOf(RecordPurchaseLineInput(itemSeedMl, 10, UnitType.ML, 10_000L))
            )
        )
        assertTrue(negAdditional is DomainResult.Failure)
        assertEquals(FieldValidationCode.NEGATIVE_NOT_ALLOWED, (negAdditional as DomainResult.Failure).fieldErrors["additional_cost"])
    }

    @Test
    fun crossTenantInactiveItemSupplierAndUnitMismatch_areRejected() = runBlocking {
        val crossTenant = useCase.execute(
            actorSession = ownerSession(),
            input = RecordPurchaseInput(
                idempotencyKey = "idem-xt-item",
                purchaseAtEpochMillis = purchaseAt,
                lines = listOf(RecordPurchaseLineInput(itemTenantBMl, 10, UnitType.ML, 10_000L))
            )
        )
        assertTrue(crossTenant is DomainResult.Failure)
        assertEquals(ErrorCode.TENANT_MISMATCH, (crossTenant as DomainResult.Failure).code)

        val inactiveItem = useCase.execute(
            actorSession = ownerSession(),
            input = RecordPurchaseInput(
                idempotencyKey = "idem-inactive-item",
                purchaseAtEpochMillis = purchaseAt,
                lines = listOf(RecordPurchaseLineInput(itemInactiveMl, 10, UnitType.ML, 10_000L))
            )
        )
        assertTrue(inactiveItem is DomainResult.Failure)
        assertEquals(ErrorCode.ITEM_INACTIVE, (inactiveItem as DomainResult.Failure).code)

        val unitMismatch = useCase.execute(
            actorSession = ownerSession(),
            input = RecordPurchaseInput(
                idempotencyKey = "idem-unit-bad",
                purchaseAtEpochMillis = purchaseAt,
                lines = listOf(RecordPurchaseLineInput(itemSeedMl, 10, UnitType.UNIT, 10_000L))
            )
        )
        assertTrue(unitMismatch is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (unitMismatch as DomainResult.Failure).code)

        val crossTenantSupplier = useCase.execute(
            actorSession = ownerSession(),
            input = RecordPurchaseInput(
                idempotencyKey = "idem-xt-sup",
                supplierId = supplierTenantB,
                purchaseAtEpochMillis = purchaseAt,
                lines = listOf(RecordPurchaseLineInput(itemSeedMl, 10, UnitType.ML, 10_000L))
            )
        )
        assertTrue(crossTenantSupplier is DomainResult.Failure)
        assertEquals(ErrorCode.TENANT_MISMATCH, (crossTenantSupplier as DomainResult.Failure).code)

        val inactiveSupplier = useCase.execute(
            actorSession = ownerSession(),
            input = RecordPurchaseInput(
                idempotencyKey = "idem-inactive-sup",
                supplierId = supplierInactive,
                purchaseAtEpochMillis = purchaseAt,
                lines = listOf(RecordPurchaseLineInput(itemSeedMl, 10, UnitType.ML, 10_000L))
            )
        )
        assertTrue(inactiveSupplier is DomainResult.Failure)
        assertEquals(ErrorCode.ITEM_INACTIVE, (inactiveSupplier as DomainResult.Failure).code)

        assertEquals(0, countRows("purchase"))
        assertEquals(0, countRows("inventory_batch"))
    }

    @Test
    fun cashierAndUnauthorizedOrInactiveOwnerOrRecoveryMode_areRejected() = runBlocking {
        val validInput = RecordPurchaseInput(
            idempotencyKey = "idem-auth-1",
            purchaseAtEpochMillis = purchaseAt,
            lines = listOf(RecordPurchaseLineInput(itemSeedMl, 10, UnitType.ML, 20_000L))
        )

        // CASHIER even if someone maliciously puts MANAGE_PURCHASES in effectivePermissions
        val cashierSession = SessionContext(
            tenantId = TenantId(tenantA),
            userId = UserId(cashierA),
            role = UserRole.CASHIER,
            deviceId = DeviceId("dev-1"),
            licenseState = activeLicense(),
            effectivePermissions = setOf(InventoryCostConstants.PERMISSION_MANAGE_PURCHASES),
            isAuthenticated = true
        )
        val cashierResult = useCase.execute(cashierSession, validInput)
        assertTrue(cashierResult is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (cashierResult as DomainResult.Failure).code)

        // Recovery mode rejected
        val recoverySession = ownerSession(status = SubscriptionStatus.RECOVERY_MODE)
        val recoveryResult = useCase.execute(recoverySession, validInput)
        assertTrue(recoveryResult is DomainResult.Failure)
        assertEquals(ErrorCode.LICENSE_EXPIRED, (recoveryResult as DomainResult.Failure).code)

        // Inactive tenant rejected by live DB check
        val suspendedTenant = db.tenantCoreDao().getTenantById(tenantA)!!.copy(status = TenantStatus.SUSPENDED)
        db.tenantCoreDao().updateTenant(suspendedTenant)
        val suspendedResult = useCase.execute(ownerSession(), validInput)
        assertTrue(suspendedResult is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (suspendedResult as DomainResult.Failure).code)

        assertEquals(0, countRows("purchase"))
    }

    @Test
    fun newPurchase_doesNotModifyExistingOldBatch() = runBlocking {
        val stockDao = db.catalogStockCoreDao()
        stockDao.insertPurchase(PurchaseEntity("old-pur", tenantA, "PO-OLD", null, null, purchaseAt - 10_000L, 0L, null, ownerA, purchaseAt - 10_000L, "POSTED"))
        stockDao.insertPurchaseLine(PurchaseLineEntity("old-pl", tenantA, "old-pur", itemSeedMl, 50, UnitType.ML.name, 90_000L, 0L, 90_000L, purchaseAt - 10_000L))
        val oldBatch = InventoryBatchEntity(
            id = "old-batch",
            tenantId = tenantA,
            inventoryItemId = itemSeedMl,
            purchaseLineId = "old-pl",
            receivedAt = purchaseAt - 10_000L,
            expiryDate = null,
            initialQuantity = 50,
            remainingQuantity = 35,
            unitType = UnitType.ML.name,
            acquisitionCostTotal = 90_000L,
            unitCostScaled = 1_800_000_000L,
            remainingAcquisitionCostTotal = 63_000L,
            createdAt = purchaseAt - 10_000L
        )
        stockDao.insertInventoryBatch(oldBatch)

        val newResult = useCase.execute(
            actorSession = ownerSession(),
            input = RecordPurchaseInput(
                idempotencyKey = "idem-new-batch",
                purchaseAtEpochMillis = purchaseAt,
                additionalCost = 5_000L,
                lines = listOf(RecordPurchaseLineInput(itemSeedMl, 100, UnitType.ML, 300_000L))
            )
        )
        assertTrue(newResult is DomainResult.Success)
        val afterOldBatch = stockDao.getInventoryBatch(tenantA, "old-batch")
        assertNotNull(afterOldBatch)
        assertEquals(oldBatch, afterOldBatch)
        assertEquals(2, countRows("inventory_batch"))
    }

    @Test
    fun idempotentRetry_withSameKeyAndSamePayload_replaysWithoutDuplicatingRecords() = runBlocking {
        val input = RecordPurchaseInput(
            idempotencyKey = "idem-retry-same",
            supplierId = supplierActive,
            purchaseAtEpochMillis = purchaseAt,
            additionalCost = 10_000L,
            notes = "Pembelian ulang aman",
            lines = listOf(
                RecordPurchaseLineInput(itemSeedMl, 50, UnitType.ML, 100_000L),
                RecordPurchaseLineInput(itemAlkoholMl, 200, UnitType.ML, 100_000L)
            )
        )

        val first = useCase.execute(ownerSession(), input)
        assertTrue(first is DomainResult.Success)
        val firstData = (first as DomainResult.Success).data
        assertFalse(firstData.isIdempotentReplay)

        val retry = useCase.execute(ownerSession(), input)
        assertTrue(retry is DomainResult.Success)
        val retryData = (retry as DomainResult.Success).data
        assertTrue(retryData.isIdempotentReplay)
        assertEquals(firstData.purchase.id, retryData.purchase.id)
        assertEquals(firstData.lines.map { it.batch.id }, retryData.lines.map { it.batch.id })
        assertEquals(firstData.lines.map { it.ledger.id }, retryData.lines.map { it.ledger.id })

        // Verify zero duplicate rows across all tables
        assertEquals(1, countRows("purchase"))
        assertEquals(2, countRows("purchase_line"))
        assertEquals(2, countRows("inventory_batch"))
        assertEquals(2, countRows("inventory_ledger"))
        assertEquals(1, db.catalogStockCoreDao().getAuditLogs(tenantA).size)
    }

    @Test
    fun idempotentRetry_withSameKeyAndDifferentPayload_isRejectedWithConflict() = runBlocking {
        val original = RecordPurchaseInput(
            idempotencyKey = "idem-retry-diff",
            purchaseAtEpochMillis = purchaseAt,
            additionalCost = 5_000L,
            lines = listOf(RecordPurchaseLineInput(itemSeedMl, 50, UnitType.ML, 100_000L))
        )
        assertTrue(useCase.execute(ownerSession(), original) is DomainResult.Success)

        val modifiedPayload = original.copy(
            lines = listOf(RecordPurchaseLineInput(itemSeedMl, 60, UnitType.ML, 120_000L))
        )
        val conflict = useCase.execute(ownerSession(), modifiedPayload)
        assertTrue(conflict is DomainResult.Failure)
        assertEquals(ErrorCode.IDEMPOTENCY_CONFLICT, (conflict as DomainResult.Failure).code)

        assertEquals(1, countRows("purchase"))
        assertEquals(1, countRows("purchase_line"))
        assertEquals(1, countRows("inventory_batch"))
        assertEquals(1, countRows("inventory_ledger"))
        assertEquals(1, db.catalogStockCoreDao().getAuditLogs(tenantA).size)
    }

    @Test
    fun failureMidTransaction_rollsBackPurchaseLinesBatchesLedgersAndAudit() = runBlocking {
        // Trigger aborts on the 2nd inventory_ledger INSERT (after purchase, line[0], batch[0], ledger[0], line[1], batch[1] were inserted!)
        db.openHelper.writableDatabase.execSQL(
            """
            CREATE TRIGGER trg_test_fail_second_ledger
            BEFORE INSERT ON inventory_ledger
            WHEN NEW.idempotency_key LIKE '%:line:1'
            BEGIN
                SELECT RAISE(ABORT, 'SIMULATED_MID_TX_FAILURE');
            END
            """.trimIndent()
        )

        val result = useCase.execute(
            actorSession = ownerSession(),
            input = RecordPurchaseInput(
                idempotencyKey = "idem-mid-tx-fail",
                purchaseAtEpochMillis = purchaseAt,
                additionalCost = 10_000L,
                notes = "Harus rollback total",
                lines = listOf(
                    RecordPurchaseLineInput(itemSeedMl, 50, UnitType.ML, 100_000L),
                    RecordPurchaseLineInput(itemAlkoholMl, 100, UnitType.ML, 50_000L)
                )
            )
        )

        assertTrue(result is DomainResult.Failure)
        assertEquals(ErrorCode.DATABASE_WRITE_FAILED, (result as DomainResult.Failure).code)

        // ALL writes must be rolled back completely
        assertEquals(0, countRows("purchase"))
        assertEquals(0, countRows("purchase_line"))
        assertEquals(0, countRows("inventory_batch"))
        assertEquals(0, countRows("inventory_ledger"))
        assertEquals(0, db.catalogStockCoreDao().getAuditLogs(tenantA).size)
    }

    private suspend fun seedBaseData() {
        val tenantDao = db.tenantCoreDao()
        val stockDao = db.catalogStockCoreDao()

        tenantDao.insertTenant(TenantEntity(tenantA, "TA", "Toko A", "Owner A", "0811", TenantStatus.ACTIVE, 1L, 1L, 1L))
        tenantDao.insertTenant(TenantEntity(tenantB, "TB", "Toko B", "Owner B", "0822", TenantStatus.ACTIVE, 1L, 1L, 1L))
        tenantDao.insertUser(AppUserEntity(ownerA, tenantA, "Owner A", UserRole.OWNER, 1, 1L, 1L))
        tenantDao.insertUser(AppUserEntity(cashierA, tenantA, "Cashier A", UserRole.CASHIER, 1, 1L, 1L))
        tenantDao.insertUser(AppUserEntity(ownerB, tenantB, "Owner B", UserRole.OWNER, 1, 1L, 1L))

        stockDao.insertProduct(ProductCatalogEntity("p-seed", tenantA, "SEED", "Oud Royal", null, 1, 1L, 1L))
        stockDao.insertProduct(ProductCatalogEntity("p-b", tenantB, "SEED", "Amber B", null, 1, 1L, 1L))

        stockDao.insertInventoryItem(InventoryItemEntity(itemSeedMl, tenantA, "p-seed", "Bibit Oud Royal", "SEED", UnitType.ML.name, 1, 1, 1L, 1L))
        stockDao.insertInventoryItem(InventoryItemEntity(itemAlkoholMl, tenantA, null, "Alkohol 96%", "ALCOHOL", UnitType.ML.name, 1, 1, 1L, 1L))
        stockDao.insertInventoryItem(InventoryItemEntity(itemBotolUnit, tenantA, null, "Botol 30ml", "BOTTLE", UnitType.UNIT.name, 0, 1, 1L, 1L))
        stockDao.insertInventoryItem(InventoryItemEntity(itemInactiveMl, tenantA, null, "Bibit Nonaktif", "SEED", UnitType.ML.name, 1, 0, 1L, 1L))
        stockDao.insertInventoryItem(InventoryItemEntity(itemTenantBMl, tenantB, "p-b", "Bibit B", "SEED", UnitType.ML.name, 1, 1, 1L, 1L))

        stockDao.insertSupplier(SupplierEntity(supplierActive, tenantA, "CV Wangi Jaya", "0812", null, 1))
        stockDao.insertSupplier(SupplierEntity(supplierInactive, tenantA, "Supplier Lama", null, null, 0))
        stockDao.insertSupplier(SupplierEntity(supplierTenantB, tenantB, "Supplier B", null, null, 1))
    }

    private fun ownerSession(
        status: SubscriptionStatus = SubscriptionStatus.ACTIVE
    ): SessionContext = SessionContext(
        tenantId = TenantId(tenantA),
        userId = UserId(ownerA),
        role = UserRole.OWNER,
        deviceId = DeviceId("dev-1"),
        licenseState = activeLicense(status),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.OWNER),
        isAuthenticated = true
    )

    private fun activeLicense(status: SubscriptionStatus = SubscriptionStatus.ACTIVE) = LicenseEntitlementSnapshot(
        planCode = PlanCode.PREMIUM,
        subscriptionStatus = status,
        activeEntitlements = emptySet(),
        clockAnomaly = false,
        verifiedAtEpochMillis = fixedNow
    )

    private fun countRows(table: String): Int =
        db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM `$table`").use { cursor ->
            if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
}
