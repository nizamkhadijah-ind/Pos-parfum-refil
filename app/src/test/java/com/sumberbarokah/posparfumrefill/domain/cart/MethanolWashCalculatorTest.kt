package com.sumberbarokah.posparfumrefill.domain.cart

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryBatchEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryItemEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryLedgerEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.StockAdjustmentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantEntity
import com.sumberbarokah.posparfumrefill.data.repository.RoomMethanolWashConfigRepository
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MethanolWashCalculatorTest {

    private lateinit var database: PosParfumDatabase
    private var now = 1_766_200_000_000L
    private val clock = ClockProvider { now }
    private val tenantId = TenantId("tenant-wash")
    private val otherTenantId = TenantId("tenant-wash-other")
    private val ownerId = UserId("owner-wash")
    private val cashierId = UserId("cashier-wash")

    private val otherOwnerId = UserId("owner-wash-other")
    private val otherCashierId = UserId("cashier-wash-other")

    @Before
    fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PosParfumDatabase::class.java)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .allowMainThreadQueries()
            .build()

        val coreDao = database.tenantCoreDao()
        coreDao.insertTenant(
            TenantEntity(tenantId.value, "TK-W1", "Toko Cuci", "Pemilik", "08123", TenantStatus.ACTIVE, now, now, now)
        )
        coreDao.insertUser(AppUserEntity(ownerId.value, tenantId.value, "Owner", UserRole.OWNER, 1, now, now))
        coreDao.insertUser(AppUserEntity(cashierId.value, tenantId.value, "Cashier", UserRole.CASHIER, 1, now, now))

        coreDao.insertTenant(
            TenantEntity(otherTenantId.value, "TK-W2", "Toko Cuci 2", "Pemilik 2", "08456", TenantStatus.ACTIVE, now, now, now)
        )
        coreDao.insertUser(AppUserEntity(otherOwnerId.value, otherTenantId.value, "Owner 2", UserRole.OWNER, 1, now, now))
        coreDao.insertUser(AppUserEntity(otherCashierId.value, otherTenantId.value, "Cashier 2", UserRole.CASHIER, 1, now, now))
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun session(role: UserRole, tenant: TenantId = tenantId): SessionContext = SessionContext(
        tenantId = tenant,
        userId = when {
            tenant == tenantId && role == UserRole.OWNER -> ownerId
            tenant == tenantId -> cashierId
            role == UserRole.OWNER -> otherOwnerId
            else -> otherCashierId
        },
        role = role,
        deviceId = DeviceId("dev-wash"),
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.BIASA,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION", "LOCAL_CATALOG"),
            verifiedAtEpochMillis = now
        ),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(role),
        isAuthenticated = true
    )

    private fun activeConfig(mlPerBottle: Int = 5) = MethanolWashConfigSnapshot(
        mlPerBottle = mlPerBottle,
        isActive = true
    )

    // 1. REFILL satu botol, cuci aktif.
    @Test
    fun test01_refillSingleBottle_washEnabled() {
        val result = MethanolWashCalculator.calculateCartSnapshot(
            tenantId = tenantId,
            cartId = "cart-1",
            lines = listOf(
                MethanolWashCartLineInput("line-1", SaleItemType.REFILL, quantity = 1, methanolWashEnabled = true)
            ),
            config = activeConfig(mlPerBottle = 7),
            capturedAtEpochMillis = now
        )
        assertTrue(result is DomainResult.Success)
        val snap = (result as DomainResult.Success).data
        assertEquals(1, snap.totalSelectedBottles)
        assertEquals(7, snap.totalRequiredMethanolMl.value)
        assertEquals(Rupiah.ZERO, snap.totalCustomerCharge)
        assertEquals(CUSTOMER_LABEL_FREE_METHANOL_WASH, snap.lineSnapshots.single().customerDisplayLabel)

        val display = snap.toCustomerDisplayLines().single()
        assertTrue(display.isWashSelected)
        assertEquals("Cuci botol gratis", display.displayLabel)
        assertEquals(Rupiah.ZERO, display.additionalCharge)
    }

    // 2. REFILL beberapa cart line, pilihan cuci berbeda.
    @Test
    fun test02_multipleRefillLines_mixedWashChoices() {
        val result = MethanolWashCalculator.calculateCartSnapshot(
            tenantId = tenantId,
            cartId = "cart-2",
            lines = listOf(
                MethanolWashCartLineInput("line-1", SaleItemType.REFILL, quantity = 1, methanolWashEnabled = true),
                MethanolWashCartLineInput("line-2", SaleItemType.REFILL, quantity = 1, methanolWashEnabled = false),
                MethanolWashCartLineInput("line-3", SaleItemType.REFILL, quantity = 1, methanolWashEnabled = true)
            ),
            config = activeConfig(mlPerBottle = 5),
            capturedAtEpochMillis = now
        )
        val snap = (result as DomainResult.Success).data
        assertEquals(2, snap.totalSelectedBottles)
        assertEquals(10, snap.totalRequiredMethanolMl.value)
        assertEquals(Rupiah.ZERO, snap.totalCustomerCharge)
        assertNull(snap.lineSnapshots[1].customerDisplayLabel)
        assertEquals(2, snap.toT09CheckoutRequirements().size)
        assertEquals(listOf("line-1", "line-3"), snap.toT09CheckoutRequirements().map { it.cartLineId })
    }

    // 3. BOTTLE quantity 1, cuci aktif.
    @Test
    fun test03_bottleQuantityOne_washEnabled() {
        val result = MethanolWashCalculator.calculateCartSnapshot(
            tenantId = tenantId,
            cartId = "cart-3",
            lines = listOf(
                MethanolWashCartLineInput("line-b1", SaleItemType.BOTTLE, quantity = 1, methanolWashEnabled = true)
            ),
            config = activeConfig(mlPerBottle = 6),
            capturedAtEpochMillis = now
        )
        val snap = (result as DomainResult.Success).data
        assertEquals(1, snap.totalSelectedBottles)
        assertEquals(6, snap.totalRequiredMethanolMl.value)
        assertEquals(Rupiah.ZERO, snap.totalCustomerCharge)
    }

    // 4. BOTTLE quantity lebih dari 1, cuci aktif.
    @Test
    fun test04_bottleQuantityMultiple_washEnabled() {
        val result = MethanolWashCalculator.calculateCartSnapshot(
            tenantId = tenantId,
            cartId = "cart-4",
            lines = listOf(
                MethanolWashCartLineInput("line-b4", SaleItemType.BOTTLE, quantity = 4, methanolWashEnabled = true)
            ),
            config = activeConfig(mlPerBottle = 5),
            capturedAtEpochMillis = now
        )
        val snap = (result as DomainResult.Success).data
        assertEquals(4, snap.totalSelectedBottles)
        assertEquals(20, snap.totalRequiredMethanolMl.value)
        val t09Req = snap.toT09CheckoutRequirements().single()
        assertEquals(4, t09Req.bottleCount)
        assertEquals(5, t09Req.mlPerBottleSnapshot)
        assertEquals(20, t09Req.totalRequiredMl.value)
        assertEquals(Rupiah.ZERO, t09Req.servicePricePerBottle)
        assertEquals(Rupiah.ZERO, t09Req.totalCustomerCharge)
    }

    // 5. Campuran REFILL dan BOTTLE (+ item non-cuci dengan false).
    @Test
    fun test05_mixedRefillAndBottle_andNonWashItems() {
        val result = MethanolWashCalculator.calculateCartSnapshot(
            tenantId = tenantId,
            cartId = "cart-5",
            lines = listOf(
                MethanolWashCartLineInput("refill-1", SaleItemType.REFILL, 1, methanolWashEnabled = true),
                MethanolWashCartLineInput("refill-2", SaleItemType.REFILL, 1, methanolWashEnabled = false),
                MethanolWashCartLineInput("bottle-1", SaleItemType.BOTTLE, 3, methanolWashEnabled = true),
                MethanolWashCartLineInput("bottle-2", SaleItemType.BOTTLE, 2, methanolWashEnabled = false),
                MethanolWashCartLineInput("seed-1", SaleItemType.PURE_SEED, 10, methanolWashEnabled = false),
                MethanolWashCartLineInput("bag-1", SaleItemType.PERFUME_BAG, 1, methanolWashEnabled = false),
                MethanolWashCartLineInput("acc-1", SaleItemType.ACCESSORY, 1, methanolWashEnabled = false)
            ),
            config = activeConfig(mlPerBottle = 8),
            capturedAtEpochMillis = now
        )
        val snap = (result as DomainResult.Success).data
        assertEquals(4, snap.totalSelectedBottles) // 1 REFILL + 3 BOTTLE
        assertEquals(32, snap.totalRequiredMethanolMl.value) // (1 + 3) * 8
        assertEquals(Rupiah.ZERO, snap.totalCustomerCharge)
        assertEquals(2, snap.toT09CheckoutRequirements().size)
    }

    // 6. Seluruh pilihan cuci nonaktif (termasuk saat konfigurasi nonaktif).
    @Test
    fun test06_allWashDisabled_returnsZeroEvenWhenConfigInactive() {
        val result = MethanolWashCalculator.calculateCartSnapshot(
            tenantId = tenantId,
            cartId = "cart-6",
            lines = listOf(
                MethanolWashCartLineInput("refill-1", SaleItemType.REFILL, 1, methanolWashEnabled = false),
                MethanolWashCartLineInput("bottle-1", SaleItemType.BOTTLE, 3, methanolWashEnabled = false)
            ),
            config = MethanolWashConfigSnapshot(mlPerBottle = 0, isActive = false),
            capturedAtEpochMillis = now
        )
        val snap = (result as DomainResult.Success).data
        assertFalse(snap.hasAnyWashSelected)
        assertEquals(0, snap.totalSelectedBottles)
        assertEquals(0, snap.totalRequiredMethanolMl.value)
        assertTrue(snap.toT09CheckoutRequirements().isEmpty())
        assertTrue(snap.toCustomerDisplayLines().all { !it.isWashSelected && it.displayLabel == null })
    }

    // 7. Perubahan quantity setelah pilihan cuci.
    @Test
    fun test07_quantityChangedAfterWashSelected_recalculatesCleanlyAndInvalidatesOldSnapshot() = runBlocking {
        val configRepo = RoomMethanolWashConfigRepository(database)
        val setWash = SetMethanolWashConfigUseCase(configRepo, clock)
        val calcUseCase = CalculateCartMethanolWashSnapshotUseCase(configRepo, clock)
        val save1 = setWash.execute(session(UserRole.OWNER), SetMethanolWashConfigInput(enabled = true, mlPerBottle = 5))
        assertTrue(save1 is DomainResult.Success)

        val initialLines = listOf(
            MethanolWashCartLineInput("bottle-1", SaleItemType.BOTTLE, quantity = 2, methanolWashEnabled = true)
        )
        val initialSnap = (calcUseCase.execute(session(UserRole.CASHIER), "cart-7", initialLines) as DomainResult.Success).data
        assertEquals(10, initialSnap.totalRequiredMethanolMl.value)

        // OWNER ubah konfigurasi menjadi 9 ml/botol sebelum checkout
        val save2 = setWash.execute(session(UserRole.OWNER), SetMethanolWashConfigInput(enabled = true, mlPerBottle = 9))
        assertTrue(save2 is DomainResult.Success)

        val updatedLines = listOf(
            MethanolWashCartLineInput("bottle-1", SaleItemType.BOTTLE, quantity = 5, methanolWashEnabled = true)
        )

        // Snapshot lama tidak boleh lolos validasi T09 untuk cart yang quantity-nya berubah
        val staleValidation = MethanolWashCalculator.validateSnapshotForT09Checkout(
            snapshot = initialSnap,
            expectedTenantId = tenantId,
            expectedCartId = "cart-7",
            currentLines = updatedLines
        )
        assertTrue(staleValidation is DomainResult.Failure)

        // Hitung ulang dengan takaran beku (5 ml/botol) -> 5 * 5 = 25 ml, bukan 45 ml
        val frozenRecalc = (calcUseCase.recalculateWithFrozenConfig(session(UserRole.CASHIER), initialSnap, updatedLines) as DomainResult.Success).data
        assertEquals(5, frozenRecalc.mlPerBottleSnapshot)
        assertEquals(25, frozenRecalc.totalRequiredMethanolMl.value)
        assertEquals(10, initialSnap.totalRequiredMethanolMl.value) // immutable

        // Snapshot beku baru lolos validasi T09
        val validForT09 = MethanolWashCalculator.validateSnapshotForT09Checkout(
            snapshot = frozenRecalc,
            expectedTenantId = tenantId,
            expectedCartId = "cart-7",
            currentLines = updatedLines
        )
        assertTrue(validForT09 is DomainResult.Success)
        assertEquals(25, (validForT09 as DomainResult.Success).data.value)
    }

    // 8. Perubahan pilihan cuci sebelum checkout.
    @Test
    fun test08_washChoiceToggledBeforeCheckout() = runBlocking {
        val configRepo = RoomMethanolWashConfigRepository(database)
        val setWash = SetMethanolWashConfigUseCase(configRepo, clock)
        val calcUseCase = CalculateCartMethanolWashSnapshotUseCase(configRepo, clock)
        assertTrue(
            setWash.execute(session(UserRole.OWNER), SetMethanolWashConfigInput(enabled = true, mlPerBottle = 4))
                is DomainResult.Success
        )

        val linesBefore = listOf(
            MethanolWashCartLineInput("r-1", SaleItemType.REFILL, 1, methanolWashEnabled = true),
            MethanolWashCartLineInput("b-1", SaleItemType.BOTTLE, 3, methanolWashEnabled = false)
        )
        val snapBefore = (calcUseCase.execute(session(UserRole.CASHIER), "cart-8", linesBefore) as DomainResult.Success).data
        assertEquals(4, snapBefore.totalRequiredMethanolMl.value)

        // Toggle: r-1 off, b-1 on
        val linesAfter = listOf(
            MethanolWashCartLineInput("r-1", SaleItemType.REFILL, 1, methanolWashEnabled = false),
            MethanolWashCartLineInput("b-1", SaleItemType.BOTTLE, 3, methanolWashEnabled = true)
        )
        assertTrue(
            MethanolWashCalculator.validateSnapshotForT09Checkout(snapBefore, tenantId, "cart-8", linesAfter) is DomainResult.Failure
        )

        val snapAfter = (calcUseCase.recalculateWithFrozenConfig(session(UserRole.CASHIER), snapBefore, linesAfter) as DomainResult.Success).data
        assertEquals(3, snapAfter.totalSelectedBottles)
        assertEquals(12, snapAfter.totalRequiredMethanolMl.value)
        assertNull(snapAfter.toCustomerDisplayLines()[0].displayLabel)
        assertEquals("Cuci botol gratis", snapAfter.toCustomerDisplayLines()[1].displayLabel)
    }

    // 9. Perhitungan overflow dan input tidak valid.
    @Test
    fun test09_overflowAndInvalidInputs_rejectedExplicitly() {
        // Perkalian overflow: Int.MAX_VALUE * 2
        val mulOverflow = MethanolWashCalculator.calculateCartSnapshot(
            tenantId = tenantId,
            cartId = "cart-ovf-1",
            lines = listOf(
                MethanolWashCartLineInput("b-1", SaleItemType.BOTTLE, quantity = 2, methanolWashEnabled = true)
            ),
            config = activeConfig(mlPerBottle = Int.MAX_VALUE),
            capturedAtEpochMillis = now
        )
        assertTrue(mulOverflow is DomainResult.Failure)
        assertEquals(FieldValidationCode.OUT_OF_RANGE, (mulOverflow as DomainResult.Failure).fieldErrors["total_methanol_ml"])

        // Penjumlahan antar baris overflow: (Int.MAX_VALUE / 2 + 1) + (Int.MAX_VALUE / 2 + 1)
        val addOverflow = MethanolWashCalculator.calculateCartSnapshot(
            tenantId = tenantId,
            cartId = "cart-ovf-2",
            lines = listOf(
                MethanolWashCartLineInput("r-1", SaleItemType.REFILL, quantity = 1, methanolWashEnabled = true),
                MethanolWashCartLineInput("r-2", SaleItemType.REFILL, quantity = 1, methanolWashEnabled = true)
            ),
            config = activeConfig(mlPerBottle = (Int.MAX_VALUE / 2) + 1),
            capturedAtEpochMillis = now
        )
        assertTrue(addOverflow is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (addOverflow as DomainResult.Failure).code)

        // REFILL dengan quantity > 1
        val refillQty2 = MethanolWashCalculator.calculateLine(
            MethanolWashCartLineInput("r-bad", SaleItemType.REFILL, quantity = 2, methanolWashEnabled = true),
            activeConfig(5)
        )
        assertTrue(refillQty2 is DomainResult.Failure)
        assertEquals(FieldValidationCode.OUT_OF_RANGE, (refillQty2 as DomainResult.Failure).fieldErrors["quantity"])

        // Quantity <= 0
        val zeroQty = MethanolWashCalculator.calculateLine(
            MethanolWashCartLineInput("b-zero", SaleItemType.BOTTLE, quantity = 0, methanolWashEnabled = true),
            activeConfig(5)
        )
        assertTrue(zeroQty is DomainResult.Failure)
        assertEquals(FieldValidationCode.MUST_BE_POSITIVE, (zeroQty as DomainResult.Failure).fieldErrors["quantity"])

        // PURE_SEED dengan cuci aktif
        val seedWash = MethanolWashCalculator.calculateLine(
            MethanolWashCartLineInput("s-1", SaleItemType.PURE_SEED, quantity = 10, methanolWashEnabled = true),
            activeConfig(5)
        )
        assertTrue(seedWash is DomainResult.Failure)

        // Config tidak aktif saat cuci dipilih
        val inactiveCfg = MethanolWashCalculator.calculateLine(
            MethanolWashCartLineInput("r-1", SaleItemType.REFILL, quantity = 1, methanolWashEnabled = true),
            MethanolWashConfigSnapshot(mlPerBottle = 5, isActive = false)
        )
        assertTrue(inactiveCfg is DomainResult.Failure)

        // Config mlPerBottle == 0 saat cuci aktif
        val zeroMlCfg = MethanolWashCalculator.calculateLine(
            MethanolWashCartLineInput("r-1", SaleItemType.REFILL, quantity = 1, methanolWashEnabled = true),
            MethanolWashConfigSnapshot(mlPerBottle = 0, isActive = true)
        )
        assertTrue(zeroMlCfg is DomainResult.Failure)
        assertEquals(ErrorCode.INVALID_VOLUME, (zeroMlCfg as DomainResult.Failure).code)

        // Config mlPerBottle negatif
        val negMlCfg = MethanolWashCalculator.calculateCartSnapshot(
            tenantId = tenantId,
            cartId = "cart-neg",
            lines = listOf(MethanolWashCartLineInput("r-1", SaleItemType.REFILL, 1, methanolWashEnabled = false)),
            config = MethanolWashConfigSnapshot(mlPerBottle = -3, isActive = false),
            capturedAtEpochMillis = now
        )
        assertTrue(negMlCfg is DomainResult.Failure)

        // Duplikasi ID baris keranjang
        val dupLine = MethanolWashCalculator.calculateCartSnapshot(
            tenantId = tenantId,
            cartId = "cart-dup",
            lines = listOf(
                MethanolWashCartLineInput("same", SaleItemType.REFILL, 1, methanolWashEnabled = true),
                MethanolWashCartLineInput("same", SaleItemType.BOTTLE, 1, methanolWashEnabled = false)
            ),
            config = activeConfig(5),
            capturedAtEpochMillis = now
        )
        assertTrue(dupLine is DomainResult.Failure)

        // Tenant mismatch pada validasi T09
        val validSnap = (MethanolWashCalculator.calculateCartSnapshot(
            tenantId = tenantId,
            cartId = "cart-ok",
            lines = listOf(MethanolWashCartLineInput("r-1", SaleItemType.REFILL, 1, true)),
            config = activeConfig(5),
            capturedAtEpochMillis = now
        ) as DomainResult.Success).data
        val tenantMismatch = MethanolWashCalculator.validateSnapshotForT09Checkout(
            snapshot = validSnap,
            expectedTenantId = otherTenantId,
            expectedCartId = "cart-ok",
            currentLines = listOf(MethanolWashCartLineInput("r-1", SaleItemType.REFILL, 1, true))
        )
        assertTrue(tenantMismatch is DomainResult.Failure)
        assertEquals(ErrorCode.TENANT_MISMATCH, (tenantMismatch as DomainResult.Failure).code)
    }

    // 10. Pastikan stok dan ledger tidak berubah selama T07.
    @Test
    fun test10_stockBatchesLedgerAndAllocationsRemainUnchangedDuringT07() = runBlocking {
        val stockDao = database.catalogStockCoreDao()
        val configRepo = RoomMethanolWashConfigRepository(database)
        val setWash = SetMethanolWashConfigUseCase(configRepo, clock)
        val calcUseCase = CalculateCartMethanolWashSnapshotUseCase(configRepo, clock)

        stockDao.insertInventoryItem(
            InventoryItemEntity(
                id = "item-metanol",
                tenantId = tenantId.value,
                productId = null,
                itemName = "Metanol Teknis",
                inventoryCategory = "METANOL",
                unitType = "ML",
                isRecipeComponent = 0,
                isActive = 1,
                createdAt = now,
                updatedAt = now
            )
        )
        database.withTransaction {
            stockDao.insertInventoryBatch(
                InventoryBatchEntity(
                    id = "batch-metanol-1",
                    tenantId = tenantId.value,
                    inventoryItemId = "item-metanol",
                    purchaseLineId = null,
                    receivedAt = now,
                    expiryDate = null,
                    initialQuantity = 500,
                    remainingQuantity = 500,
                    unitType = "ML",
                    acquisitionCostTotal = 25_000L,
                    unitCostScaled = 50_000_000L,
                    remainingAcquisitionCostTotal = 25_000L,
                    createdAt = now,
                    sourceStockAdjustmentId = "adj-seed"
                )
            )
            stockDao.insertInventoryLedger(
                InventoryLedgerEntity(
                    id = "led-init",
                    tenantId = tenantId.value,
                    inventoryItemId = "item-metanol",
                    batchId = "batch-metanol-1",
                    movementType = "ADJUSTMENT_IN",
                    quantityDelta = 500,
                    referenceType = "STOCK_ADJUSTMENT",
                    referenceId = "adj-seed",
                    reasonCategory = "RECORDING_ERROR",
                    reason = "Stok awal test",
                    actorUserId = ownerId.value,
                    occurredAt = now,
                    idempotencyKey = "idem-adj-seed"
                )
            )
            stockDao.insertStockAdjustment(
                StockAdjustmentEntity(
                    id = "adj-seed",
                    tenantId = tenantId.value,
                    inventoryItemId = "item-metanol",
                    batchId = "batch-metanol-1",
                    adjustmentDirection = "IN",
                    quantity = 500,
                    reasonCategory = "RECORDING_ERROR",
                    reasonDetail = "Stok awal test",
                    approvedBy = ownerId.value,
                    createdBy = ownerId.value,
                    createdAt = now,
                    ledgerId = "led-init",
                    acquisitionCostTotal = 25_000L
                )
            )
        }

        assertTrue(
            setWash.execute(
                session(UserRole.OWNER),
                SetMethanolWashConfigInput(enabled = true, mlPerBottle = 10)
            ) is DomainResult.Success
        )

        val beforeBatches = stockDao.getAllInventoryBatchesByTenant(tenantId.value)
        val beforeLedgers = stockDao.getRecentLedgersByTenant(tenantId.value, "item-metanol")
        val beforeAllocations = stockDao.getStockBatchAllocationsByLedgers(tenantId.value, beforeLedgers.map { it.id })

        val snapResult = calcUseCase.execute(
            session = session(UserRole.CASHIER),
            cartId = "cart-no-mutation",
            lines = listOf(
                MethanolWashCartLineInput("r-1", SaleItemType.REFILL, 1, methanolWashEnabled = true),
                MethanolWashCartLineInput("b-1", SaleItemType.BOTTLE, 4, methanolWashEnabled = true)
            )
        )
        assertTrue(snapResult is DomainResult.Success)
        assertEquals(50, (snapResult as DomainResult.Success).data.totalRequiredMethanolMl.value)

        val afterBatches = stockDao.getAllInventoryBatchesByTenant(tenantId.value)
        val afterLedgers = stockDao.getRecentLedgersByTenant(tenantId.value, "item-metanol")
        val afterAllocations = stockDao.getStockBatchAllocationsByLedgers(tenantId.value, afterLedgers.map { it.id })

        assertEquals(beforeBatches, afterBatches)
        assertEquals(500, afterBatches.single().remainingQuantity)
        assertEquals(beforeLedgers, afterLedgers)
        assertEquals(1, afterLedgers.size)
        assertEquals(beforeAllocations, afterAllocations)
        assertTrue(afterAllocations.isEmpty())
        assertNotNull(snapResult.data.toT09CheckoutRequirements())
    }

    // 11. Isolasi tenant, izin OWNER, dan constraint DB tabel methanol_wash_config.
    @Test
    fun test11_tenantIsolation_ownerOnly_andDbCheckTriggers() = runBlocking {
        val configRepo = RoomMethanolWashConfigRepository(database)
        val getWash = GetMethanolWashConfigUseCase(configRepo)
        val setWash = SetMethanolWashConfigUseCase(configRepo, clock)
        val calcUseCase = CalculateCartMethanolWashSnapshotUseCase(configRepo, clock)

        // CASHIER tidak boleh mengubah konfigurasi methanol_wash_config
        val cashierSet = setWash.execute(
            session(UserRole.CASHIER, tenantId),
            SetMethanolWashConfigInput(enabled = true, mlPerBottle = 5)
        )
        assertTrue(cashierSet is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (cashierSet as DomainResult.Failure).code)

        // OWNER tidak boleh mengaktifkan layanan dengan ml_per_bottle = 0
        val invalidActive = setWash.execute(
            session(UserRole.OWNER, tenantId),
            SetMethanolWashConfigInput(enabled = true, mlPerBottle = 0)
        )
        assertTrue(invalidActive is DomainResult.Failure)
        assertEquals(ErrorCode.INVALID_VOLUME, (invalidActive as DomainResult.Failure).code)

        // Tenant A aktif 6 ml/botol; Tenant B nonaktif (0 ml)
        assertTrue(
            setWash.execute(
                session(UserRole.OWNER, tenantId),
                SetMethanolWashConfigInput(enabled = true, mlPerBottle = 6)
            ) is DomainResult.Success
        )
        assertTrue(
            setWash.execute(
                session(UserRole.OWNER, otherTenantId),
                SetMethanolWashConfigInput(enabled = false, mlPerBottle = 0)
            ) is DomainResult.Success
        )

        val cfgA = (getWash.execute(session(UserRole.CASHIER, tenantId)) as DomainResult.Success).data
        val cfgB = (getWash.execute(session(UserRole.CASHIER, otherTenantId)) as DomainResult.Success).data
        assertEquals(true, cfgA?.enabled)
        assertEquals(6, cfgA?.mlPerBottle?.value)
        assertEquals(false, cfgB?.enabled)
        assertEquals(0, cfgB?.mlPerBottle?.value)

        // KASIR Tenant A bisa memilih cuci -> 6 ml
        val snapA = calcUseCase.execute(
            session(UserRole.CASHIER, tenantId),
            "cart-a",
            listOf(MethanolWashCartLineInput("r-a", SaleItemType.REFILL, 1, methanolWashEnabled = true))
        )
        assertTrue(snapA is DomainResult.Success)
        assertEquals(6, (snapA as DomainResult.Success).data.totalRequiredMethanolMl.value)

        // KASIR Tenant B tidak boleh memilih cuci (tidak bocor dari konfigurasi Tenant A)
        val snapB = calcUseCase.execute(
            session(UserRole.CASHIER, otherTenantId),
            "cart-b",
            listOf(MethanolWashCartLineInput("r-b", SaleItemType.REFILL, 1, methanolWashEnabled = true))
        )
        assertTrue(snapB is DomainResult.Failure)

        // Tenant B diaktifkan dengan takaran berbeda (12 ml/botol) -> tidak memengaruhi Tenant A
        assertTrue(
            setWash.execute(
                session(UserRole.OWNER, otherTenantId),
                SetMethanolWashConfigInput(enabled = true, mlPerBottle = 12)
            ) is DomainResult.Success
        )
        val snapBActive = (calcUseCase.execute(
            session(UserRole.CASHIER, otherTenantId),
            "cart-b2",
            listOf(MethanolWashCartLineInput("r-b2", SaleItemType.REFILL, 1, methanolWashEnabled = true))
        ) as DomainResult.Success).data
        assertEquals(12, snapBActive.totalRequiredMethanolMl.value)

        val snapAAfter = (calcUseCase.execute(
            session(UserRole.CASHIER, tenantId),
            "cart-a2",
            listOf(MethanolWashCartLineInput("r-a2", SaleItemType.REFILL, 1, methanolWashEnabled = true))
        ) as DomainResult.Success).data
        assertEquals(6, snapAAfter.totalRequiredMethanolMl.value)

        // Trigger CHECK DB menolak enabled di luar 0/1, ml negatif, enabled=1 dengan ml=0, dan duplikasi tenant_id
        val writable = database.openHelper.writableDatabase
        fun assertSqlFail(sql: String) {
            var failed = false
            try {
                writable.execSQL(sql)
            } catch (_: android.database.sqlite.SQLiteConstraintException) {
                failed = true
            }
            assertTrue("Expected SQLiteConstraintException for: $sql", failed)
        }
        assertSqlFail("INSERT INTO methanol_wash_config VALUES ('bad-1', '${tenantId.value}', 1, 5, NULL, $now, $now)")
        assertSqlFail("UPDATE methanol_wash_config SET enabled = 2 WHERE tenant_id = '${tenantId.value}'")
        assertSqlFail("UPDATE methanol_wash_config SET ml_per_bottle = -1 WHERE tenant_id = '${tenantId.value}'")
        assertSqlFail("UPDATE methanol_wash_config SET enabled = 1, ml_per_bottle = 0 WHERE tenant_id = '${otherTenantId.value}'")
    }
}
