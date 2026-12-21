package com.sumberbarokah.posparfumrefill.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryItemEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ProductCatalogEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.SupplierEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.UserCredentialEntity
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.LockoutPolicy
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.inventory.ConsumeStockFifoUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.ConsumeStockInput
import com.sumberbarokah.posparfumrefill.domain.inventory.CorrectPurchaseInput
import com.sumberbarokah.posparfumrefill.domain.inventory.CorrectPurchaseLineInput
import com.sumberbarokah.posparfumrefill.domain.inventory.CorrectPurchaseUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.GetPurchaseCorrectionHistoryUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryCostConstants
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseCorrectionFieldCode
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseCorrectionStatus
import com.sumberbarokah.posparfumrefill.domain.inventory.RecordPurchaseInput
import com.sumberbarokah.posparfumrefill.domain.inventory.RecordPurchaseLineInput
import com.sumberbarokah.posparfumrefill.domain.inventory.RecordPurchaseResult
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
import com.sumberbarokah.posparfumrefill.platform.security.Pbkdf2PinHasher
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
 * Pengujian unit & integrasi Room untuk T06 Purchase Correction Core (TC-132 s.d. TC-138,
 * TC-147 s.d. TC-151, TC-153, TC-154, idempotensi, otorisasi, isolasi tenant, & rollback).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PurchaseCorrectionTest {

    private lateinit var context: Context
    private lateinit var db: PosParfumDatabase
    private lateinit var pinHasher: Pbkdf2PinHasher
    private lateinit var receivingUseCase: RecordPurchaseUseCase
    private lateinit var fifoUseCase: ConsumeStockFifoUseCase
    private lateinit var correctionRepo: RoomPurchaseCorrectionRepository
    private lateinit var correctPurchaseUseCase: CorrectPurchaseUseCase
    private lateinit var historyUseCase: GetPurchaseCorrectionHistoryUseCase

    private val idCounter = AtomicInteger(0)
    private val clockMillis = AtomicLong(1_766_200_000_000L)
    private val purchaseAt = 1_766_100_000_000L

    private val tenantA = "t-a"
    private val tenantB = "t-b"
    private val ownerA = "u-owner-a"
    private val cashierA = "u-cashier-a"
    private val ownerB = "u-owner-b"

    private val ownerPinA = "147258"
    private val ownerPinB = "963852"

    private val itemSeedMl = "item-seed-ml"
    private val itemAlkoholMl = "item-alkohol-ml"
    private val itemTenantBMl = "item-tenant-b-ml"
    private val supplierA = "sup-a"

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        idCounter.set(0)
        clockMillis.set(1_766_200_000_000L)
        db = Room.inMemoryDatabaseBuilder(context, PosParfumDatabase::class.java)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .build()
        pinHasher = Pbkdf2PinHasher()

        val clock = ClockProvider { clockMillis.get() }
        val idGen = { "id-${idCounter.incrementAndGet()}" }

        receivingUseCase = RecordPurchaseUseCase(
            RoomPurchaseReceivingRepository(db, clock, idGen)
        )
        fifoUseCase = ConsumeStockFifoUseCase(
            RoomFifoConsumptionRepository(db, clock, idGen)
        )
        correctionRepo = RoomPurchaseCorrectionRepository(
            database = db,
            pinHasher = pinHasher,
            clockProvider = clock,
            lockoutPolicy = LockoutPolicy(),
            idGenerator = idGen
        )
        correctPurchaseUseCase = CorrectPurchaseUseCase(correctionRepo)
        historyUseCase = GetPurchaseCorrectionHistoryUseCase(correctionRepo)

        seedBaseData()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun tc132_tc133_unusedQuantityCorrection_isAppendOnlyWithLedgerAndKeepsSourceImmutable() = runBlocking {
        val purchase = recordPurchase(
            key = "pur-132",
            notes = "Nota awal",
            lines = listOf(RecordPurchaseLineInput(itemSeedMl, 100, UnitType.ML, 200_000L))
        )
        val origPurchaseLine = purchase.lines.single().purchaseLine
        val origBatch = purchase.lines.single().batch
        val origLedger = purchase.lines.single().ledger

        clockMillis.addAndGet(10_000L)
        val res = correctPurchaseUseCase.execute(
            actorSession = ownerSession(),
            input = CorrectPurchaseInput(
                idempotencyKey = "cor-132-1",
                purchaseId = purchase.purchase.id,
                reason = "Salah hitung botol dari supplier",
                ownerPin = ownerPinA.toCharArray(),
                lines = listOf(
                    CorrectPurchaseLineInput(
                        purchaseLineId = origPurchaseLine.id,
                        fieldCode = PurchaseCorrectionFieldCode.QUANTITY,
                        newQuantity = 70
                    )
                )
            )
        )

        assertTrue(res is DomainResult.Success)
        val data = (res as DomainResult.Success).data
        assertFalse(data.isIdempotentReplay)
        assertEquals(PurchaseCorrectionStatus.APPLIED, data.correction.status)
        assertEquals("Salah hitung botol dari supplier", data.correction.reason)
        assertEquals(UserId(ownerA), data.correction.createdBy)
        assertEquals(clockMillis.get(), data.correction.appliedAtEpochMillis)
        assertEquals(0L, data.totalRemainingInventoryValueDelta)
        assertEquals(0L, data.totalConsumedCogsDelta)

        val lineRes = data.lines.single()
        assertEquals(PurchaseCorrectionFieldCode.QUANTITY, lineRes.line.fieldCode)
        assertEquals("100", lineRes.line.oldValue)
        assertEquals("70", lineRes.line.newValue)
        assertEquals(-30, lineRes.line.quantityDelta)
        assertEquals(0, lineRes.line.consumedQuantitySnapshot)
        assertEquals(100, lineRes.line.remainingQuantityBefore)
        assertEquals(70, lineRes.line.remainingQuantityAfter)
        assertEquals(0L, lineRes.line.remainingInventoryValueDelta)
        assertEquals(0L, lineRes.line.consumedCogsDelta)
        val ledger = lineRes.ledger
        assertNotNull(ledger)
        assertEquals(ledger!!.id, lineRes.line.ledgerId)
        assertEquals(InventoryCostConstants.MOVEMENT_TYPE_PURCHASE_CORRECTION, ledger.movementType)
        assertEquals(-30, ledger.quantityDelta)
        assertEquals(InventoryCostConstants.REFERENCE_TYPE_PURCHASE_CORRECTION, ledger.referenceType)
        assertEquals(data.correction.id, ledger.referenceId)

        // Original purchase, purchase_line, ledger, and initial batch cost snapshot stay immutable
        val dao = db.catalogStockCoreDao()
        val persistedPurchase = dao.getPurchase(tenantA, purchase.purchase.id)!!
        val persistedLine = dao.getPurchaseLines(tenantA, purchase.purchase.id).single()
        val persistedBatch = dao.getInventoryBatch(tenantA, origBatch.id)!!
        val persistedOrigLedger = dao.getLedger(tenantA, origLedger.id)!!

        assertEquals("Nota awal", persistedPurchase.notes)
        assertEquals(100, persistedLine.quantity)
        assertEquals(200_000L, persistedLine.purchasePriceTotal)
        assertEquals(100, persistedBatch.initialQuantity)
        assertEquals(70, persistedBatch.remainingQuantity)
        assertEquals(200_000L, persistedBatch.acquisitionCostTotal)
        assertEquals(origBatch.unitCostScaled, persistedBatch.unitCostScaled)
        assertEquals(200_000L, persistedBatch.remainingAcquisitionCostTotal)
        assertEquals(100, persistedOrigLedger.quantityDelta)

        // History query returns original + correction trace
        val historyRes = historyUseCase.execute(ownerSession(), purchase.purchase.id)
        assertTrue(historyRes is DomainResult.Success)
        val history = (historyRes as DomainResult.Success).data
        assertEquals(100, history.lines.single().purchaseLine.quantity)
        assertEquals(70, history.lines.single().effectiveQuantity)
        assertEquals(0, history.lines.single().consumedQuantity)
        assertEquals(1, history.corrections.size)
        assertEquals("Owner A", history.corrections.single().actorDisplayName)
    }

    @Test
    fun tc134_quantityCorrectionOnPartiallyConsumedBatch_splitsValueAndCogsAndReconcilesSubsequentFifo() = runBlocking {
        // 100 ml @ Rp 100.000 (Rp 1.000/ml)
        val purchase = recordPurchase(
            key = "pur-134",
            lines = listOf(RecordPurchaseLineInput(itemSeedMl, 100, UnitType.ML, 100_000L))
        )
        val purchaseLine = purchase.lines.single().purchaseLine
        val batchId = purchase.lines.single().batch.id

        // Consume 20 ml via FIFO -> alloc = 20.000, remaining = 80 ml, remainingCost = 80.000
        val consume1 = consumeStock("fifo-134-1", itemSeedMl, 20, "slc-1", "Penjualan 20 ml")
        assertEquals(20_000L, consume1.totalCostAmountIdr)

        // Correct quantity 100 -> 80 (delta -20). Consumed = 20, remaining 80 -> 60.
        // Effective cost still 100.000: 60/80 * 100.000 = 75.000 remaining, consumed COGS delta = +5.000
        val corRes = correctPurchaseUseCase.execute(
            ownerSession(),
            CorrectPurchaseInput(
                idempotencyKey = "cor-134-1",
                purchaseId = purchase.purchase.id,
                reason = "Isi botol supplier hanya 80 ml",
                ownerPin = ownerPinA.toCharArray(),
                lines = listOf(
                    CorrectPurchaseLineInput(
                        purchaseLineId = purchaseLine.id,
                        fieldCode = PurchaseCorrectionFieldCode.QUANTITY,
                        newQuantity = 80
                    )
                )
            )
        )
        assertTrue(corRes is DomainResult.Success)
        val corData = (corRes as DomainResult.Success).data
        assertEquals(-5_000L, corData.totalRemainingInventoryValueDelta)
        assertEquals(5_000L, corData.totalConsumedCogsDelta)

        val line = corData.lines.single().line
        assertEquals(20, line.consumedQuantitySnapshot)
        assertEquals(80, line.remainingQuantityBefore)
        assertEquals(60, line.remainingQuantityAfter)

        // Historical allocation stays untouched at 20.000
        val dao = db.catalogStockCoreDao()
        val allocsAfterCor = dao.getStockBatchAllocationsByBatch(tenantA, batchId)
        assertEquals(1, allocsAfterCor.size)
        assertEquals(20_000L, allocsAfterCor.single().allocatedCostTotal)

        val batchAfterCor = dao.getInventoryBatch(tenantA, batchId)!!
        assertEquals(60, batchAfterCor.remainingQuantity)
        assertEquals(75_000L, batchAfterCor.remainingAcquisitionCostTotal)
        assertEquals(100_000L, batchAfterCor.acquisitionCostTotal) // immutable

        // Consume remaining 60 ml via FIFO -> HPP should be exact 75.000, remainingCost = 0
        val consume2 = consumeStock("fifo-134-2", itemSeedMl, 60, "slc-2", "Penjualan sisa 60 ml")
        assertEquals(75_000L, consume2.totalCostAmountIdr)

        val exhaustedBatch = dao.getInventoryBatch(tenantA, batchId)!!
        assertEquals(0, exhaustedBatch.remainingQuantity)
        assertEquals(0L, exhaustedBatch.remainingAcquisitionCostTotal)

        // Full reconciliation: historical allocations (20.000 + 75.000) + consumed_cogs_delta (5.000) = 100.000
        val totalAllocated = dao.getStockBatchAllocationsByBatch(tenantA, batchId).sumOf { it.allocatedCostTotal }
        assertEquals(95_000L, totalAllocated)
        assertEquals(100_000L, totalAllocated + corData.totalConsumedCogsDelta)
    }

    @Test
    fun tc135_tc138_quantityBelowConsumedAndItemIdentityChange_saveRejectedHistoryWithZeroStockOrCostMutation() = runBlocking {
        val purchase = recordPurchase(
            key = "pur-135",
            lines = listOf(RecordPurchaseLineInput(itemSeedMl, 100, UnitType.ML, 100_000L))
        )
        val purchaseLine = purchase.lines.single().purchaseLine
        val batchId = purchase.lines.single().batch.id

        // Consume 40 ml -> remaining = 60, remainingCost = 60.000
        consumeStock("fifo-135", itemSeedMl, 40, "slc-135", "Konsumsi 40 ml")

        val dao = db.catalogStockCoreDao()
        val ledgerCountBefore = countRows("inventory_ledger")
        val allocBefore = dao.getStockBatchAllocationsByBatch(tenantA, batchId).single().allocatedCostTotal

        // Attempt 1: TC-135 quantity 30 < consumed 40
        val rejectQty = correctPurchaseUseCase.execute(
            ownerSession(),
            CorrectPurchaseInput(
                idempotencyKey = "cor-135-reject-qty",
                purchaseId = purchase.purchase.id,
                reason = "Salah koreksi di bawah terpakai",
                ownerPin = ownerPinA.toCharArray(),
                lines = listOf(
                    CorrectPurchaseLineInput(
                        purchaseLineId = purchaseLine.id,
                        fieldCode = PurchaseCorrectionFieldCode.QUANTITY,
                        newQuantity = 30
                    )
                )
            )
        )
        assertTrue(rejectQty is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (rejectQty as DomainResult.Failure).code)

        // Attempt 2: Attempt to replace inventoryItemId (forbidden by schema/contract)
        val rejectItem = correctPurchaseUseCase.execute(
            ownerSession(),
            CorrectPurchaseInput(
                idempotencyKey = "cor-135-reject-item",
                purchaseId = purchase.purchase.id,
                reason = "Salah pilih jenis aroma",
                ownerPin = ownerPinA.toCharArray(),
                lines = listOf(
                    CorrectPurchaseLineInput(
                        purchaseLineId = purchaseLine.id,
                        fieldCode = PurchaseCorrectionFieldCode.QUANTITY,
                        newQuantity = 90,
                        replacementInventoryItemId = itemAlkoholMl
                    )
                )
            )
        )
        assertTrue(rejectItem is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (rejectItem as DomainResult.Failure).code)

        // TC-138: Both REJECTED attempts are saved in purchase_correction with status & reason, zero lines/ledgers/stock mutation
        val corrections = dao.getPurchaseCorrectionsForPurchase(tenantA, purchase.purchase.id)
        assertEquals(2, corrections.size)
        assertTrue(corrections.all { it.status == PurchaseCorrectionStatus.REJECTED.name })
        assertTrue(corrections.all { it.appliedAt == null })
        assertEquals("Salah koreksi di bawah terpakai", corrections[0].reason)
        assertEquals("Salah pilih jenis aroma", corrections[1].reason)
        assertEquals(0, countRows("purchase_correction_line"))
        assertEquals(ledgerCountBefore, countRows("inventory_ledger"))

        val batchAfter = dao.getInventoryBatch(tenantA, batchId)!!
        assertEquals(60, batchAfter.remainingQuantity)
        assertEquals(60_000L, batchAfter.remainingAcquisitionCostTotal)
        assertEquals(allocBefore, dao.getStockBatchAllocationsByBatch(tenantA, batchId).single().allocatedCostTotal)
    }

    @Test
    fun tc136_tc147_tc148_priceCorrectionOnPartiallyConsumedBatch_updatesRemainingCostAndDrivesNextFifo() = runBlocking {
        // 100 ml @ Rp 100.000 (initial unit_cost_scaled = 1_000_000_000)
        val purchase = recordPurchase(
            key = "pur-136",
            lines = listOf(RecordPurchaseLineInput(itemSeedMl, 100, UnitType.ML, 100_000L))
        )
        val purchaseLine = purchase.lines.single().purchaseLine
        val batch = purchase.lines.single().batch

        // Consume 30 ml -> alloc = 30.000, rem = 70 ml, remCost = 70.000
        consumeStock("fifo-136-1", itemSeedMl, 30, "slc-136-1", "Penjualan 30 ml")

        val ledgerCountBefore = countRows("inventory_ledger")

        // Correct total purchase price 100.000 -> 80.000 (delta = -20.000)
        // Remaining 70/100 * 80.000 = 56.000 -> remainingInventoryValueDelta = -14.000, consumedCogsDelta = -6.000
        val corRes = correctPurchaseUseCase.execute(
            actorSession = ownerSession(),
            input = CorrectPurchaseInput(
                idempotencyKey = "cor-136-1",
                purchaseId = purchase.purchase.id,
                reason = "Diskon faktur susulan dari pemasok",
                ownerPin = ownerPinA.toCharArray(),
                lines = listOf(
                    CorrectPurchaseLineInput(
                        purchaseLineId = purchaseLine.id,
                        fieldCode = PurchaseCorrectionFieldCode.PURCHASE_PRICE_TOTAL,
                        newPurchasePriceTotal = 80_000L
                    )
                )
            )
        )
        assertTrue(corRes is DomainResult.Success)
        val corData = (corRes as DomainResult.Success).data
        assertEquals(-14_000L, corData.totalRemainingInventoryValueDelta)
        assertEquals(-6_000L, corData.totalConsumedCogsDelta)

        val lineRes = corData.lines.single()
        assertEquals(PurchaseCorrectionFieldCode.PURCHASE_PRICE_TOTAL, lineRes.line.fieldCode)
        assertEquals("100000", lineRes.line.oldValue)
        assertEquals("80000", lineRes.line.newValue)
        assertEquals(0, lineRes.line.quantityDelta)
        assertNull(lineRes.line.ledgerId)
        assertNull(lineRes.ledger)
        assertEquals(ledgerCountBefore, countRows("inventory_ledger")) // no fake stock ledger created

        val dao = db.catalogStockCoreDao()
        val updatedBatch = dao.getInventoryBatch(tenantA, batch.id)!!
        assertEquals(70, updatedBatch.remainingQuantity)
        assertEquals(56_000L, updatedBatch.remainingAcquisitionCostTotal)
        assertEquals(100_000L, updatedBatch.acquisitionCostTotal) // immutable
        assertEquals(batch.unitCostScaled, updatedBatch.unitCostScaled) // immutable
        assertEquals(30_000L, dao.getStockBatchAllocationsByBatch(tenantA, batch.id).single().allocatedCostTotal)

        // TC-148: Subsequent FIFO uses remaining_acquisition_cost_total (56.000 -> Rp 800/ml), NOT unit_cost_scaled!
        val consume2 = consumeStock("fifo-136-2", itemSeedMl, 35, "slc-136-2", "Penjualan 35 ml pasca koreksi")
        assertEquals(28_000L, consume2.totalCostAmountIdr)

        val consume3 = consumeStock("fifo-136-3", itemSeedMl, 35, "slc-136-3", "Penjualan sisa 35 ml pasca koreksi")
        assertEquals(28_000L, consume3.totalCostAmountIdr)

        val finalBatch = dao.getInventoryBatch(tenantA, batch.id)!!
        assertEquals(0, finalBatch.remainingQuantity)
        assertEquals(0L, finalBatch.remainingAcquisitionCostTotal)

        val sumAlloc = dao.getStockBatchAllocationsByBatch(tenantA, batch.id).sumOf { it.allocatedCostTotal }
        assertEquals(86_000L, sumAlloc) // 100.000 + (-14.000)
        assertEquals(80_000L, sumAlloc + corData.totalConsumedCogsDelta) // exact corrected total cost
    }

    @Test
    fun tc149_priceCorrectionOnUnusedBatch_allocatesFullDeltaToRemainingInventoryValue() = runBlocking {
        val purchase = recordPurchase(
            key = "pur-149",
            additionalCost = 10_000L,
            lines = listOf(RecordPurchaseLineInput(itemSeedMl, 50, UnitType.ML, 100_000L))
        )
        val purchaseLine = purchase.lines.single().purchaseLine
        val batch = purchase.lines.single().batch
        assertEquals(110_000L, batch.remainingAcquisitionCostTotal)

        val cor = correctPurchaseUseCase.execute(
            ownerSession(),
            CorrectPurchaseInput(
                idempotencyKey = "cor-149",
                purchaseId = purchase.purchase.id,
                reason = "Revisi harga faktur sebelum dipakai",
                ownerPin = ownerPinA.toCharArray(),
                lines = listOf(
                    CorrectPurchaseLineInput(
                        purchaseLineId = purchaseLine.id,
                        fieldCode = PurchaseCorrectionFieldCode.PURCHASE_PRICE_TOTAL,
                        newPurchasePriceTotal = 125_000L
                    )
                )
            )
        )
        assertTrue(cor is DomainResult.Success)
        val data = (cor as DomainResult.Success).data
        assertEquals(25_000L, data.totalRemainingInventoryValueDelta)
        assertEquals(0L, data.totalConsumedCogsDelta)
        assertEquals(135_000L, data.lines.single().updatedBatch.remainingAcquisitionCostTotal)
    }

    @Test
    fun tc150_metadataOnlyCorrection_updatesOnlyCorrectionHeaderWithZeroLinesAndZeroLedger() = runBlocking {
        val purchase = recordPurchase(
            key = "pur-150",
            notes = "Catatan awal",
            supplierId = supplierA,
            lines = listOf(RecordPurchaseLineInput(itemSeedMl, 50, UnitType.ML, 100_000L))
        )
        val ledgerBefore = countRows("inventory_ledger")

        val cor = correctPurchaseUseCase.execute(
            ownerSession(),
            CorrectPurchaseInput(
                idempotencyKey = "cor-150",
                purchaseId = purchase.purchase.id,
                reason = "Perbaiki nama pemasok & catatan nota",
                ownerPin = ownerPinA.toCharArray(),
                updateSupplierSnapshot = true,
                newSupplierNameSnapshot = "CV Wangi Sentosa",
                updateNotes = true,
                newNotes = "Catatan nota revisi"
            )
        )
        assertTrue(cor is DomainResult.Success)
        val data = (cor as DomainResult.Success).data
        assertEquals(PurchaseCorrectionStatus.APPLIED, data.correction.status)
        assertEquals("CV Wangi Jaya", data.correction.oldSupplierSnapshot)
        assertEquals("CV Wangi Sentosa", data.correction.newSupplierSnapshot)
        assertEquals("Catatan awal", data.correction.oldNotes)
        assertEquals("Catatan nota revisi", data.correction.newNotes)
        assertTrue(data.lines.isEmpty())
        assertEquals(0L, data.totalRemainingInventoryValueDelta)
        assertEquals(0L, data.totalConsumedCogsDelta)

        assertEquals(0, countRows("purchase_correction_line"))
        assertEquals(ledgerBefore, countRows("inventory_ledger"))

        // Source purchase row remains completely unchanged
        val persistedPurchase = db.catalogStockCoreDao().getPurchase(tenantA, purchase.purchase.id)!!
        assertEquals("CV Wangi Jaya", persistedPurchase.supplierNameSnapshot)
        assertEquals("Catatan awal", persistedPurchase.notes)

        val history = (historyUseCase.execute(ownerSession(), purchase.purchase.id) as DomainResult.Success).data
        assertEquals("CV Wangi Sentosa", history.effectiveSupplierNameSnapshot)
        assertEquals("Catatan nota revisi", history.effectiveNotes)
    }

    @Test
    fun tc151_priceCorrectionOnExhaustedBatch_routesFullDeltaToConsumedCogsAndKeepsRemainingCostZero() = runBlocking {
        val purchase = recordPurchase(
            key = "pur-151",
            lines = listOf(RecordPurchaseLineInput(itemSeedMl, 40, UnitType.ML, 80_000L))
        )
        val purchaseLine = purchase.lines.single().purchaseLine
        val batchId = purchase.lines.single().batch.id

        consumeStock("fifo-151", itemSeedMl, 40, "slc-151", "Habiskan seluruh batch")

        val cor = correctPurchaseUseCase.execute(
            ownerSession(),
            CorrectPurchaseInput(
                idempotencyKey = "cor-151",
                purchaseId = purchase.purchase.id,
                reason = "Penyesuaian harga setelah stok habis",
                ownerPin = ownerPinA.toCharArray(),
                lines = listOf(
                    CorrectPurchaseLineInput(
                        purchaseLineId = purchaseLine.id,
                        fieldCode = PurchaseCorrectionFieldCode.PURCHASE_PRICE_TOTAL,
                        newPurchasePriceTotal = 92_000L
                    )
                )
            )
        )
        assertTrue(cor is DomainResult.Success)
        val data = (cor as DomainResult.Success).data
        assertEquals(0L, data.totalRemainingInventoryValueDelta)
        assertEquals(12_000L, data.totalConsumedCogsDelta)

        val batchAfter = db.catalogStockCoreDao().getInventoryBatch(tenantA, batchId)!!
        assertEquals(0, batchAfter.remainingQuantity)
        assertEquals(0L, batchAfter.remainingAcquisitionCostTotal)
    }

    @Test
    fun tc153_tc154_nonDivisiblePriceCorrectionAndFifo_reconcileWithZeroResidualError() = runBlocking {
        // 3 ml @ Rp 100
        val purchase = recordPurchase(
            key = "pur-153",
            lines = listOf(RecordPurchaseLineInput(itemSeedMl, 3, UnitType.ML, 100L))
        )
        val purchaseLine = purchase.lines.single().purchaseLine
        val batchId = purchase.lines.single().batch.id

        // Consume 1 ml -> floor(100 * 1 / 3) = 33, remQty = 2, remCost = 67
        val c1 = consumeStock("fifo-153-1", itemSeedMl, 1, "s1", "1ml")
        assertEquals(33L, c1.totalCostAmountIdr)

        // Price corrected 100 -> 10 (priceDelta = -90)
        // New target remCost = floor(10 * 2 / 3) = 6 -> remDelta = 6 - 67 = -61, cogsDelta = -90 - (-61) = -29
        val cor = (correctPurchaseUseCase.execute(
            ownerSession(),
            CorrectPurchaseInput(
                idempotencyKey = "cor-153",
                purchaseId = purchase.purchase.id,
                reason = "Koreksi pembulatan non-habis",
                ownerPin = ownerPinA.toCharArray(),
                lines = listOf(
                    CorrectPurchaseLineInput(
                        purchaseLineId = purchaseLine.id,
                        fieldCode = PurchaseCorrectionFieldCode.PURCHASE_PRICE_TOTAL,
                        newPurchasePriceTotal = 10L
                    )
                )
            )
        ) as DomainResult.Success).data
        assertEquals(-61L, cor.totalRemainingInventoryValueDelta)
        assertEquals(-29L, cor.totalConsumedCogsDelta)
        assertEquals(6L, cor.lines.single().updatedBatch.remainingAcquisitionCostTotal)

        // Subsequent partial FIFO: 1 ml -> floor(6 * 1 / 2) = 3; last 1 ml -> 3 (residual exact 0)
        val c2 = consumeStock("fifo-153-2", itemSeedMl, 1, "s2", "1ml")
        val c3 = consumeStock("fifo-153-3", itemSeedMl, 1, "s3", "1ml")
        assertEquals(3L, c2.totalCostAmountIdr)
        assertEquals(3L, c3.totalCostAmountIdr)

        val dao = db.catalogStockCoreDao()
        val finalBatch = dao.getInventoryBatch(tenantA, batchId)!!
        assertEquals(0, finalBatch.remainingQuantity)
        assertEquals(0L, finalBatch.remainingAcquisitionCostTotal)

        val totalAlloc = dao.getStockBatchAllocationsByBatch(tenantA, batchId).sumOf { it.allocatedCostTotal }
        assertEquals(39L, totalAlloc) // 100 + (-61)
        assertEquals(10L, totalAlloc + cor.totalConsumedCogsDelta)
    }

    @Test
    fun tc137_midTransactionFailureOnMultiLineCorrection_rollsBackEntireHeaderLinesLedgerBatchAndAudit() = runBlocking {
        val purchase = recordPurchase(
            key = "pur-137",
            lines = listOf(
                RecordPurchaseLineInput(itemSeedMl, 100, UnitType.ML, 100_000L),
                RecordPurchaseLineInput(itemAlkoholMl, 200, UnitType.ML, 60_000L)
            )
        )
        val line0 = purchase.lines[0].purchaseLine
        val line1 = purchase.lines[1].purchaseLine
        val batch0Before = purchase.lines[0].batch
        val batch1Before = purchase.lines[1].batch

        val auditCountBefore = db.catalogStockCoreDao().getAuditLogs(tenantA).size
        val ledgerCountBefore = countRows("inventory_ledger")

        // Trigger aborts when inserting the 2nd purchase_correction_line
        db.openHelper.writableDatabase.execSQL(
            """
            CREATE TRIGGER trg_test_fail_second_correction_line
            BEFORE INSERT ON purchase_correction_line
            WHEN NEW.purchase_line_id = '${line1.id}'
            BEGIN
                SELECT RAISE(ABORT, 'SIMULATED_MID_CORRECTION_FAILURE');
            END
            """.trimIndent()
        )

        val res = correctPurchaseUseCase.execute(
            ownerSession(),
            CorrectPurchaseInput(
                idempotencyKey = "cor-137-fail",
                purchaseId = purchase.purchase.id,
                reason = "Harus rollback total",
                ownerPin = ownerPinA.toCharArray(),
                lines = listOf(
                    CorrectPurchaseLineInput(line0.id, PurchaseCorrectionFieldCode.QUANTITY, newQuantity = 80),
                    CorrectPurchaseLineInput(line1.id, PurchaseCorrectionFieldCode.PURCHASE_PRICE_TOTAL, newPurchasePriceTotal = 50_000L)
                )
            )
        )

        assertTrue(res is DomainResult.Failure)
        assertEquals(ErrorCode.DATABASE_WRITE_FAILED, (res as DomainResult.Failure).code)

        // All tables must be completely rolled back
        assertEquals(0, countRows("purchase_correction"))
        assertEquals(0, countRows("purchase_correction_line"))
        assertEquals(ledgerCountBefore, countRows("inventory_ledger"))
        assertEquals(auditCountBefore, db.catalogStockCoreDao().getAuditLogs(tenantA).size)

        val dao = db.catalogStockCoreDao()
        assertEquals(batch0Before.remainingQuantity, dao.getInventoryBatch(tenantA, batch0Before.id)!!.remainingQuantity)
        assertEquals(batch0Before.remainingAcquisitionCostTotal, dao.getInventoryBatch(tenantA, batch0Before.id)!!.remainingAcquisitionCostTotal)
        assertEquals(batch1Before.remainingAcquisitionCostTotal, dao.getInventoryBatch(tenantA, batch1Before.id)!!.remainingAcquisitionCostTotal)
    }

    @Test
    fun security_cashierTenantMismatchAndRecoveryModeAreDeniedWithoutDatabaseMutation() = runBlocking {
        val purchaseA = recordPurchase(
            key = "pur-sec-a",
            lines = listOf(RecordPurchaseLineInput(itemSeedMl, 50, UnitType.ML, 100_000L))
        )
        val purchaseB = recordPurchase(
            key = "pur-sec-b",
            session = ownerSession(tenantId = tenantB, userId = ownerB),
            lines = listOf(RecordPurchaseLineInput(itemTenantBMl, 50, UnitType.ML, 100_000L))
        )

        val ledgerBefore = countRows("inventory_ledger")

        // 1. CASHIER denied even if granted MANAGE_PURCHASES override
        val cashierSession = SessionContext(
            tenantId = TenantId(tenantA),
            userId = UserId(cashierA),
            role = UserRole.CASHIER,
            deviceId = DeviceId("dev-1"),
            licenseState = activeLicense(),
            effectivePermissions = setOf(InventoryCostConstants.PERMISSION_MANAGE_PURCHASES),
            isAuthenticated = true
        )
        val cashierAttempt = correctPurchaseUseCase.execute(
            cashierSession,
            CorrectPurchaseInput(
                idempotencyKey = "cor-cashier",
                purchaseId = purchaseA.purchase.id,
                reason = "Percobaan kasir",
                ownerPin = ownerPinA.toCharArray(),
                updateNotes = true,
                newNotes = "Diubah kasir"
            )
        )
        assertTrue(cashierAttempt is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (cashierAttempt as DomainResult.Failure).code)

        val cashierHistory = historyUseCase.execute(cashierSession, purchaseA.purchase.id)
        assertTrue(cashierHistory is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (cashierHistory as DomainResult.Failure).code)

        // 2. Tenant mismatch denied
        val crossTenant = correctPurchaseUseCase.execute(
            ownerSession(tenantId = tenantA, userId = ownerA),
            CorrectPurchaseInput(
                idempotencyKey = "cor-cross-tenant",
                purchaseId = purchaseB.purchase.id,
                reason = "Akses lintas tenant",
                ownerPin = ownerPinA.toCharArray(),
                updateNotes = true,
                newNotes = "Lintas toko"
            )
        )
        assertTrue(crossTenant is DomainResult.Failure)
        assertEquals(ErrorCode.TENANT_MISMATCH, (crossTenant as DomainResult.Failure).code)

        val crossTenantHistory = historyUseCase.execute(
            ownerSession(tenantId = tenantA, userId = ownerA),
            purchaseB.purchase.id
        )
        assertTrue(crossTenantHistory is DomainResult.Failure)
        assertEquals(ErrorCode.TENANT_MISMATCH, (crossTenantHistory as DomainResult.Failure).code)

        // 3. Recovery Mode denied
        val recoveryRes = correctPurchaseUseCase.execute(
            ownerSession(status = SubscriptionStatus.RECOVERY_MODE),
            CorrectPurchaseInput(
                idempotencyKey = "cor-recovery",
                purchaseId = purchaseA.purchase.id,
                reason = "Saat recovery mode",
                ownerPin = ownerPinA.toCharArray(),
                updateNotes = true,
                newNotes = "X"
            )
        )
        assertTrue(recoveryRes is DomainResult.Failure)
        assertEquals(ErrorCode.LICENSE_EXPIRED, (recoveryRes as DomainResult.Failure).code)

        assertEquals(0, countRows("purchase_correction"))
        assertEquals(ledgerBefore, countRows("inventory_ledger"))
    }

    @Test
    fun ownerPinAuthentication_enforcesWrongPinLockoutAndRedactsPinMaterial() = runBlocking {
        val purchase = recordPurchase(
            key = "pur-pin",
            lines = listOf(RecordPurchaseLineInput(itemSeedMl, 50, UnitType.ML, 100_000L))
        )
        val rawPin = ownerPinA.toCharArray()
        val input = CorrectPurchaseInput(
            idempotencyKey = "cor-pin-ok",
            purchaseId = purchase.purchase.id,
            reason = "Uji PIN pemilik",
            ownerPin = rawPin,
            updateNotes = true,
            newNotes = "Terverifikasi"
        )
        assertFalse(input.toString().contains(ownerPinA))
        assertTrue(input.toString().contains("REDACTED"))

        // 5 wrong PINs trigger lockout per LockoutPolicy
        val wrongAttempts = LockoutPolicy().firstThreshold
        var lastWrong: DomainResult<*>? = null
        repeat(wrongAttempts) { attempt ->
            lastWrong = correctPurchaseUseCase.execute(
                ownerSession(),
                input.copy(
                    idempotencyKey = "cor-wrong-$attempt",
                    ownerPin = "999999".toCharArray()
                )
            )
            assertTrue(lastWrong is DomainResult.Failure)
            assertEquals(ErrorCode.PERMISSION_DENIED, (lastWrong as DomainResult.Failure).code)
        }
        assertTrue((lastWrong as DomainResult.Failure).retryable)
        assertEquals(0, countRows("purchase_correction"))

        // Even valid PIN is blocked while locked out
        val blockedDuringLock = correctPurchaseUseCase.execute(ownerSession(), input)
        assertTrue(blockedDuringLock is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (blockedDuringLock as DomainResult.Failure).code)

        // Advance clock past lockout window -> valid PIN succeeds and resets failedAttempts
        clockMillis.addAndGet(LockoutPolicy().firstDurationMillis + 1_000L)
        val ok = correctPurchaseUseCase.execute(ownerSession(), input)
        assertTrue(ok is DomainResult.Success)
        val credAfter = db.tenantCoreDao().getCredential(tenantA, ownerA)!!
        assertEquals(0, credAfter.failedAttempts)
        assertNull(credAfter.lockedUntil)
    }

    @Test
    fun idempotency_sameKeySamePayloadReplaysWithoutDuplicateAndDifferentPayloadConflicts() = runBlocking {
        val purchase = recordPurchase(
            key = "pur-idem",
            lines = listOf(RecordPurchaseLineInput(itemSeedMl, 100, UnitType.ML, 100_000L))
        )
        val lineId = purchase.lines.single().purchaseLine.id
        val input = CorrectPurchaseInput(
            idempotencyKey = "cor-idem-key-1",
            purchaseId = purchase.purchase.id,
            reason = "Koreksi harga faktur",
            ownerPin = ownerPinA.toCharArray(),
            lines = listOf(
                CorrectPurchaseLineInput(lineId, PurchaseCorrectionFieldCode.PURCHASE_PRICE_TOTAL, newPurchasePriceTotal = 90_000L)
            )
        )

        val first = (correctPurchaseUseCase.execute(ownerSession(), input) as DomainResult.Success).data
        assertFalse(first.isIdempotentReplay)

        val replay = (correctPurchaseUseCase.execute(ownerSession(), input) as DomainResult.Success).data
        assertTrue(replay.isIdempotentReplay)
        assertEquals(first.correction.id, replay.correction.id)
        assertEquals(first.lines.single().line.id, replay.lines.single().line.id)
        assertEquals(1, countRows("purchase_correction"))
        assertEquals(1, countRows("purchase_correction_line"))
        assertEquals(90_000L, db.catalogStockCoreDao().getInventoryBatch(tenantA, purchase.lines.single().batch.id)!!.remainingAcquisitionCostTotal)

        // Same key, different payload -> IDEMPOTENCY_CONFLICT
        val conflict = correctPurchaseUseCase.execute(
            ownerSession(),
            input.copy(
                lines = listOf(
                    CorrectPurchaseLineInput(lineId, PurchaseCorrectionFieldCode.PURCHASE_PRICE_TOTAL, newPurchasePriceTotal = 85_000L)
                )
            )
        )
        assertTrue(conflict is DomainResult.Failure)
        assertEquals(ErrorCode.IDEMPOTENCY_CONFLICT, (conflict as DomainResult.Failure).code)

        // Different key, same custom correctionNumber -> IDEMPOTENCY_CONFLICT
        val customNumInput = input.copy(
            idempotencyKey = "cor-idem-key-custom-1",
            correctionNumber = "COR-MANUAL-001",
            lines = listOf(CorrectPurchaseLineInput(lineId, PurchaseCorrectionFieldCode.PURCHASE_PRICE_TOTAL, newPurchasePriceTotal = 88_000L))
        )
        assertTrue(correctPurchaseUseCase.execute(ownerSession(), customNumInput) is DomainResult.Success)
        val duplicateNum = correctPurchaseUseCase.execute(
            ownerSession(),
            customNumInput.copy(idempotencyKey = "cor-idem-key-custom-2")
        )
        assertTrue(duplicateNum is DomainResult.Failure)
        assertEquals(ErrorCode.IDEMPOTENCY_CONFLICT, (duplicateNum as DomainResult.Failure).code)
    }

    @Test
    fun validation_sequentialCombinedCorrectionsAndOverflowBoundsWorkCleanly() = runBlocking {
        // Invalid inputs
        val blankReason = correctPurchaseUseCase.execute(
            ownerSession(),
            CorrectPurchaseInput(
                idempotencyKey = "bad-1",
                purchaseId = "any",
                reason = "   ",
                ownerPin = ownerPinA.toCharArray(),
                updateNotes = true,
                newNotes = "abc"
            )
        )
        assertTrue(blankReason is DomainResult.Failure)
        assertEquals(ErrorCode.FIELD_REQUIRED, (blankReason as DomainResult.Failure).code)

        val noChange = correctPurchaseUseCase.execute(
            ownerSession(),
            CorrectPurchaseInput(
                idempotencyKey = "bad-2",
                purchaseId = "any",
                reason = "Tidak ada perubahan",
                ownerPin = ownerPinA.toCharArray()
            )
        )
        assertTrue(noChange is DomainResult.Failure)

        // Sequential + combined QUANTITY & PURCHASE_PRICE_TOTAL on partially consumed batch
        val purchase = recordPurchase(
            key = "pur-seq",
            lines = listOf(RecordPurchaseLineInput(itemSeedMl, 100, UnitType.ML, 100_000L))
        )
        val lineId = purchase.lines.single().purchaseLine.id
        val batchId = purchase.lines.single().batch.id

        // Consume 20 ml -> alloc 20.000, rem 80 ml, remCost 80.000
        consumeStock("fifo-seq", itemSeedMl, 20, "s-seq", "20ml")

        // Combined correction: QUANTITY 100 -> 80 AND PRICE 100.000 -> 120.000
        // Step 1 (qty 100->80, rem 80->60, price 100k): remCost 80k -> 75k (remDelta=-5k, cogsDelta=+5k)
        // Step 2 (price 100k->120k, rem 60/80 * 120k = 90k): remDelta=+15k, cogsDelta=+5k
        // Total remDelta = +10k (remCost becomes 90k), total cogsDelta = +10k
        val combined = (correctPurchaseUseCase.execute(
            ownerSession(),
            CorrectPurchaseInput(
                idempotencyKey = "cor-seq-1",
                purchaseId = purchase.purchase.id,
                reason = "Koreksi gabungan kuantitas & harga",
                ownerPin = ownerPinA.toCharArray(),
                lines = listOf(
                    CorrectPurchaseLineInput(lineId, PurchaseCorrectionFieldCode.QUANTITY, newQuantity = 80),
                    CorrectPurchaseLineInput(lineId, PurchaseCorrectionFieldCode.PURCHASE_PRICE_TOTAL, newPurchasePriceTotal = 120_000L)
                )
            )
        ) as DomainResult.Success).data
        assertEquals(10_000L, combined.totalRemainingInventoryValueDelta)
        assertEquals(10_000L, combined.totalConsumedCogsDelta)

        val batchMid = db.catalogStockCoreDao().getInventoryBatch(tenantA, batchId)!!
        assertEquals(60, batchMid.remainingQuantity)
        assertEquals(90_000L, batchMid.remainingAcquisitionCostTotal)

        // Upward quantity correction exceeding batch.initialQuantity (100) is rejected cleanly (v3 trigger guard)
        val exceedInitial = correctPurchaseUseCase.execute(
            ownerSession(),
            CorrectPurchaseInput(
                idempotencyKey = "cor-seq-exceed",
                purchaseId = purchase.purchase.id,
                reason = "Naikkan qty melebihi initial batch",
                ownerPin = ownerPinA.toCharArray(),
                lines = listOf(
                    CorrectPurchaseLineInput(lineId, PurchaseCorrectionFieldCode.QUANTITY, newQuantity = 130) // remAfter = 110 > 100
                )
            )
        )
        assertTrue(exceedInitial is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (exceedInitial as DomainResult.Failure).code)
        assertEquals(60, db.catalogStockCoreDao().getInventoryBatch(tenantA, batchId)!!.remainingQuantity)

        // BigInteger overflow protection check: Long.MAX_VALUE price with additionalCost > 0 fails safely
        val purchaseHighCost = recordPurchase(
            key = "pur-overflow",
            additionalCost = 500L,
            lines = listOf(RecordPurchaseLineInput(itemAlkoholMl, 10, UnitType.ML, 1_000L))
        )
        val overflowAttempt = correctPurchaseUseCase.execute(
            ownerSession(),
            CorrectPurchaseInput(
                idempotencyKey = "cor-overflow",
                purchaseId = purchaseHighCost.purchase.id,
                reason = "Uji batas overflow",
                ownerPin = ownerPinA.toCharArray(),
                lines = listOf(
                    CorrectPurchaseLineInput(
                        purchaseLineId = purchaseHighCost.lines.single().purchaseLine.id,
                        fieldCode = PurchaseCorrectionFieldCode.PURCHASE_PRICE_TOTAL,
                        newPurchasePriceTotal = Long.MAX_VALUE
                    )
                )
            )
        )
        assertTrue(overflowAttempt is DomainResult.Failure)
        assertNotEquals(ErrorCode.UNKNOWN_ERROR, (overflowAttempt as DomainResult.Failure).code)
        // Must preserve initial state untouched
        assertEquals(1_500L, db.catalogStockCoreDao().getInventoryBatch(tenantA, purchaseHighCost.lines.single().batch.id)!!.remainingAcquisitionCostTotal)
    }

    private suspend fun recordPurchase(
        key: String,
        session: SessionContext = ownerSession(),
        additionalCost: Long = 0L,
        supplierId: String? = null,
        notes: String? = null,
        lines: List<RecordPurchaseLineInput>
    ): RecordPurchaseResult {
        val res = receivingUseCase.execute(
            actorSession = session,
            input = RecordPurchaseInput(
                idempotencyKey = key,
                supplierId = supplierId,
                purchaseAtEpochMillis = purchaseAt,
                additionalCost = additionalCost,
                notes = notes,
                lines = lines
            )
        )
        assertTrue("Expected purchase success for $key but got $res", res is DomainResult.Success)
        return (res as DomainResult.Success).data
    }

    private suspend fun consumeStock(
        key: String,
        itemId: String,
        quantity: Int,
        referenceId: String,
        reason: String
    ) = (fifoUseCase.execute(
        ownerSession(),
        ConsumeStockInput(
            idempotencyKey = key,
            inventoryItemId = itemId,
            quantity = quantity,
            unitType = UnitType.ML,
            movementType = StockConsumptionMovementType.REFILL_USE,
            referenceType = "SALE_LINE_COMPONENT",
            referenceId = referenceId,
            occurredAtEpochMillis = clockMillis.get(),
            reason = reason
        )
    ).also {
        assertTrue("Expected FIFO success for $key but got $it", it is DomainResult.Success)
    } as DomainResult.Success).data

    private suspend fun seedBaseData() {
        val tenantDao = db.tenantCoreDao()
        val stockDao = db.catalogStockCoreDao()

        tenantDao.insertTenant(TenantEntity(tenantA, "TA", "Toko A", "Owner A", "0811", TenantStatus.ACTIVE, 1L, 1L, 1L))
        tenantDao.insertTenant(TenantEntity(tenantB, "TB", "Toko B", "Owner B", "0822", TenantStatus.ACTIVE, 1L, 1L, 1L))
        tenantDao.insertUser(AppUserEntity(ownerA, tenantA, "Owner A", UserRole.OWNER, 1, 1L, 1L))
        tenantDao.insertUser(AppUserEntity(cashierA, tenantA, "Cashier A", UserRole.CASHIER, 1, 1L, 1L))
        tenantDao.insertUser(AppUserEntity(ownerB, tenantB, "Owner B", UserRole.OWNER, 1, 1L, 1L))

        val hashA = (pinHasher.hashPin(ownerPinA.toCharArray()) as DomainResult.Success).data
        tenantDao.insertCredential(
            UserCredentialEntity(
                id = "cred-owner-a",
                tenantId = tenantA,
                userId = ownerA,
                pinHash = hashA.pinHash,
                salt = hashA.salt,
                kdfName = hashA.kdfName,
                kdfParameters = hashA.kdfParameters,
                failedAttempts = 0,
                lockedUntil = null,
                updatedAt = 1L
            )
        )
        val hashB = (pinHasher.hashPin(ownerPinB.toCharArray()) as DomainResult.Success).data
        tenantDao.insertCredential(
            UserCredentialEntity(
                id = "cred-owner-b",
                tenantId = tenantB,
                userId = ownerB,
                pinHash = hashB.pinHash,
                salt = hashB.salt,
                kdfName = hashB.kdfName,
                kdfParameters = hashB.kdfParameters,
                failedAttempts = 0,
                lockedUntil = null,
                updatedAt = 1L
            )
        )

        stockDao.insertProduct(ProductCatalogEntity("p-seed", tenantA, "SEED", "Oud Royal", null, 1, 1L, 1L))
        stockDao.insertProduct(ProductCatalogEntity("p-b", tenantB, "SEED", "Amber B", null, 1, 1L, 1L))

        stockDao.insertInventoryItem(InventoryItemEntity(itemSeedMl, tenantA, "p-seed", "Bibit Oud Royal", "SEED", UnitType.ML.name, 1, 1, 1L, 1L))
        stockDao.insertInventoryItem(InventoryItemEntity(itemAlkoholMl, tenantA, null, "Alkohol 96%", "ALCOHOL", UnitType.ML.name, 1, 1, 1L, 1L))
        stockDao.insertInventoryItem(InventoryItemEntity(itemTenantBMl, tenantB, "p-b", "Bibit B", "SEED", UnitType.ML.name, 1, 1, 1L, 1L))

        stockDao.insertSupplier(SupplierEntity(supplierA, tenantA, "CV Wangi Jaya", "0812", null, 1))
    }

    private fun ownerSession(
        tenantId: String = tenantA,
        userId: String = ownerA,
        status: SubscriptionStatus = SubscriptionStatus.ACTIVE
    ): SessionContext = SessionContext(
        tenantId = TenantId(tenantId),
        userId = UserId(userId),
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
        verifiedAtEpochMillis = clockMillis.get()
    )

    private fun countRows(table: String): Int =
        db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM `$table`").use { cursor ->
            if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
}
