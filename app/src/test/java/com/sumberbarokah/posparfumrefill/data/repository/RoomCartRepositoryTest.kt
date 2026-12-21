package com.sumberbarokah.posparfumrefill.data.repository

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryBatchEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryItemEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryLedgerEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ItemPricingEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ProductCatalogEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.StockAdjustmentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantEntity
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.cart.AddCartLineInput
import com.sumberbarokah.posparfumrefill.domain.cart.AddCartLineUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.CUSTOMER_LABEL_FREE_METHANOL_WASH
import com.sumberbarokah.posparfumrefill.domain.cart.GetMethanolWashConfigUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.GetOrCreateActiveCartUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.RemoveCartLineUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.SetCartLineMethanolWashUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.SetMethanolWashConfigInput
import com.sumberbarokah.posparfumrefill.domain.cart.SetMethanolWashConfigUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.UpdateCartLineQuantityUseCase
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t07.CartLineDisplayUi
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoomCartRepositoryTest {

    private lateinit var context: Context
    private lateinit var dbFile: File
    private lateinit var database: PosParfumDatabase
    private var now = 1_766_300_000_000L
    private val clock = ClockProvider { now }
    private val tenantA = TenantId("tenant-a")
    private val tenantB = TenantId("tenant-b")
    private val ownerA = UserId("owner-a")
    private val cashierA = UserId("cashier-a")
    private val ownerB = UserId("owner-b")
    private val cashierB = UserId("cashier-b")

    private val fragranceId = ProductId("prod-fragrance")
    private val bottleId = ProductId("prod-bottle")
    private val bagId = ProductId("prod-bag")
    private val accessoryId = ProductId("prod-accessory")
    private val tenantBFragranceId = ProductId("prod-b-fragrance")

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        dbFile = context.getDatabasePath("t07_cart_test.db")
        dbFile.parentFile?.mkdirs()
        dbFile.delete()
        database = openDiskDatabase()

        val core = database.tenantCoreDao()
        val catalog = database.catalogStockCoreDao()

        core.insertTenant(TenantEntity(tenantA.value, "TK-A", "Toko A", "Owner A", "08111", TenantStatus.ACTIVE, now, now, now))
        core.insertUser(AppUserEntity(ownerA.value, tenantA.value, "Owner A", UserRole.OWNER, 1, now, now))
        core.insertUser(AppUserEntity(cashierA.value, tenantA.value, "Cashier A", UserRole.CASHIER, 1, now, now))

        core.insertTenant(TenantEntity(tenantB.value, "TK-B", "Toko B", "Owner B", "08222", TenantStatus.ACTIVE, now, now, now))
        core.insertUser(AppUserEntity(ownerB.value, tenantB.value, "Owner B", UserRole.OWNER, 1, now, now))
        core.insertUser(AppUserEntity(cashierB.value, tenantB.value, "Cashier B", UserRole.CASHIER, 1, now, now))

        catalog.insertProduct(ProductCatalogEntity(fragranceId.value, tenantA.value, "FRAGRANCE", "Oud Royal", "House A", 1, now, now))
        catalog.insertProduct(ProductCatalogEntity(bottleId.value, tenantA.value, "BOTTLE", "Botol Kaca 30ml", "Lokal", 1, now, now))
        catalog.insertProduct(ProductCatalogEntity(bagId.value, tenantA.value, "PERFUME_BAG", "Tas Parfum Mini", "Lokal", 1, now, now))
        catalog.insertProduct(ProductCatalogEntity(accessoryId.value, tenantA.value, "ACCESSORY", "Pipet Kaca", "Lokal", 1, now, now))
        catalog.insertProduct(ProductCatalogEntity(tenantBFragranceId.value, tenantB.value, "FRAGRANCE", "Rose B", "House B", 1, now, now))

        catalog.insertItemPricing(ItemPricingEntity("pr-1", tenantA.value, fragranceId.value, null, "SEED_SELL_PER_ML", 3000L, now, null, 1, now))
        catalog.insertItemPricing(ItemPricingEntity("pr-2", tenantA.value, bottleId.value, null, "UNIT_SELL", 10000L, now, null, 1, now))
        catalog.insertItemPricing(ItemPricingEntity("pr-3", tenantA.value, bagId.value, null, "UNIT_SELL", 5000L, now, null, 1, now))
        catalog.insertItemPricing(ItemPricingEntity("pr-4", tenantA.value, accessoryId.value, null, "UNIT_SELL", 7000L, now, null, 1, now))
    }

    @After
    fun tearDown() {
        database.close()
        dbFile.delete()
    }

    private fun openDiskDatabase(): PosParfumDatabase =
        Room.databaseBuilder(context, PosParfumDatabase::class.java, dbFile.name)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .allowMainThreadQueries()
            .build()

    private fun session(role: UserRole, tenant: TenantId = tenantA): SessionContext = SessionContext(
        tenantId = tenant,
        userId = when {
            tenant == tenantA && role == UserRole.OWNER -> ownerA
            tenant == tenantA -> cashierA
            role == UserRole.OWNER -> ownerB
            else -> cashierB
        },
        role = role,
        deviceId = DeviceId("dev-t07"),
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.BIASA,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION", "LOCAL_CATALOG"),
            verifiedAtEpochMillis = now
        ),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(role),
        isAuthenticated = true
    )

    private fun configUseCases(db: PosParfumDatabase = database): Pair<GetMethanolWashConfigUseCase, SetMethanolWashConfigUseCase> {
        val repo = RoomMethanolWashConfigRepository(db)
        return GetMethanolWashConfigUseCase(repo) to SetMethanolWashConfigUseCase(repo, clock)
    }

    @Test
    fun test01_ownerCanUpdateWashConfig_cashierRejected() = runBlocking {
        val (getConfig, setConfig) = configUseCases()

        val cashierAttempt = setConfig.execute(
            session(UserRole.CASHIER),
            SetMethanolWashConfigInput(enabled = true, mlPerBottle = 5)
        )
        assertTrue(cashierAttempt is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (cashierAttempt as DomainResult.Failure).code)

        val ownerSave = setConfig.execute(
            session(UserRole.OWNER),
            SetMethanolWashConfigInput(enabled = true, mlPerBottle = 6)
        )
        assertTrue(ownerSave is DomainResult.Success)
        val loaded = (getConfig.execute(session(UserRole.CASHIER)) as DomainResult.Success).data
        assertEquals(true, loaded?.enabled)
        assertEquals(6, loaded?.mlPerBottle?.value)
    }

    @Test
    fun test02_refillWashPerLine_andBottleQtyGreaterThanOne() = runBlocking {
        val (_, setConfig) = configUseCases()
        setConfig.execute(session(UserRole.OWNER), SetMethanolWashConfigInput(enabled = true, mlPerBottle = 5))

        val cartRepo = RoomCartRepository(database)
        val cart = (GetOrCreateActiveCartUseCase(cartRepo, clock).execute(session(UserRole.CASHIER)) as DomainResult.Success).data
        val addLine = AddCartLineUseCase(cartRepo, clock)

        // REFILL line 1: wash ON (1 bottle = 5 ml)
        val afterRefill1 = (addLine.execute(
            session(UserRole.CASHIER),
            AddCartLineInput(cart.id, fragranceId, itemType = SaleItemType.REFILL, quantity = 1, unitPriceSnapshot = Rupiah(3000L), actualFillMl = 30, containerCapacityMl = 30, methanolWashEnabled = true)
        ) as DomainResult.Success).data

        // REFILL line 2: wash OFF (default)
        val afterRefill2 = (addLine.execute(
            session(UserRole.CASHIER),
            AddCartLineInput(cart.id, fragranceId, itemType = SaleItemType.REFILL, quantity = 1, unitPriceSnapshot = Rupiah(3000L), actualFillMl = 50, containerCapacityMl = 50, methanolWashEnabled = false)
        ) as DomainResult.Success).data

        // BOTTLE line: qty = 3, wash ON (3 * 5 = 15 ml)
        val finalCart = (addLine.execute(
            session(UserRole.CASHIER),
            AddCartLineInput(cart.id, bottleId, itemType = SaleItemType.BOTTLE, quantity = 3, unitPriceSnapshot = Rupiah(10000L), methanolWashEnabled = true)
        ) as DomainResult.Success).data

        assertEquals(3, afterRefill2.lines.size + 1)
        assertEquals(1, afterRefill1.selectedWashBottleCount)
        assertEquals(4, finalCart.selectedWashBottleCount) // 1 REFILL + 3 BOTTLE
        val snapshot = finalCart.toPersistedMethanolWashSnapshot()
        assertEquals(20, snapshot.totalRequiredMethanolMl.value) // (1 * 5) + (3 * 5)
        assertEquals(Rupiah.ZERO, snapshot.totalCustomerCharge)
        assertEquals(Rupiah.ZERO, finalCart.washAdditionalCharge)
        assertEquals(finalCart.subtotal, finalCart.grandTotal) // Grand total unchanged!

        val displayLine = CartLineDisplayUi.fromRecord(finalCart.lines[0])
        assertEquals(CUSTOMER_LABEL_FREE_METHANOL_WASH, displayLine.washDisplayLabel)
        assertNull(CartLineDisplayUi.fromRecord(finalCart.lines[1]).washDisplayLabel)
    }

    @Test
    fun test03_nonRefillBottleItems_cannotEnableWash() = runBlocking {
        val (_, setConfig) = configUseCases()
        setConfig.execute(session(UserRole.OWNER), SetMethanolWashConfigInput(enabled = true, mlPerBottle = 5))

        val cartRepo = RoomCartRepository(database)
        val cart = (GetOrCreateActiveCartUseCase(cartRepo, clock).execute(session(UserRole.CASHIER)) as DomainResult.Success).data
        val addLine = AddCartLineUseCase(cartRepo, clock)
        val toggleWash = SetCartLineMethanolWashUseCase(cartRepo, clock)

        for ((prodId, type) in listOf(
            fragranceId to SaleItemType.PURE_SEED,
            bagId to SaleItemType.PERFUME_BAG,
            accessoryId to SaleItemType.ACCESSORY
        )) {
            val rejectedAdd = addLine.execute(
                session(UserRole.CASHIER),
                AddCartLineInput(cart.id, prodId, itemType = type, quantity = 2, unitPriceSnapshot = Rupiah(5000L), methanolWashEnabled = true)
            )
            assertTrue("Expected failure for $type", rejectedAdd is DomainResult.Failure)

            val added = (addLine.execute(
                session(UserRole.CASHIER),
                AddCartLineInput(cart.id, prodId, itemType = type, quantity = 2, unitPriceSnapshot = Rupiah(5000L), methanolWashEnabled = false)
            ) as DomainResult.Success).data
            val lineId = added.lines.last().id
            val rejectedToggle = toggleWash.execute(session(UserRole.CASHIER), cart.id, lineId, enabled = true)
            assertTrue("Expected toggle failure for $type", rejectedToggle is DomainResult.Failure)
        }
    }

    @Test
    fun test04_inactiveConfigRejectsNewWashSelection() = runBlocking {
        val (_, setConfig) = configUseCases()
        setConfig.execute(session(UserRole.OWNER), SetMethanolWashConfigInput(enabled = false, mlPerBottle = 5))

        val cartRepo = RoomCartRepository(database)
        val cart = (GetOrCreateActiveCartUseCase(cartRepo, clock).execute(session(UserRole.CASHIER)) as DomainResult.Success).data
        val addLine = AddCartLineUseCase(cartRepo, clock)

        val rejected = addLine.execute(
            session(UserRole.CASHIER),
            AddCartLineInput(cart.id, bottleId, itemType = SaleItemType.BOTTLE, quantity = 2, unitPriceSnapshot = Rupiah(10000L), methanolWashEnabled = true)
        )
        assertTrue(rejected is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (rejected as DomainResult.Failure).code)

        // Adding with default false succeeds
        val added = (addLine.execute(
            session(UserRole.CASHIER),
            AddCartLineInput(cart.id, bottleId, itemType = SaleItemType.BOTTLE, quantity = 2, unitPriceSnapshot = Rupiah(10000L), methanolWashEnabled = false)
        ) as DomainResult.Success).data
        val lineId = added.lines.single().id

        val rejectedEnable = SetCartLineMethanolWashUseCase(cartRepo, clock)
            .execute(session(UserRole.CASHIER), cart.id, lineId, enabled = true)
        assertTrue(rejectedEnable is DomainResult.Failure)
    }

    @Test
    fun test05_snapshotSurvivesOwnerConfigChangeAndDatabaseRestart_andQtyUsesFrozenSnapshot() = runBlocking {
        val (_, setConfig) = configUseCases()
        setConfig.execute(session(UserRole.OWNER), SetMethanolWashConfigInput(enabled = true, mlPerBottle = 5))

        val cartRepo = RoomCartRepository(database)
        val cart = (GetOrCreateActiveCartUseCase(cartRepo, clock).execute(session(UserRole.CASHIER)) as DomainResult.Success).data
        val added = (AddCartLineUseCase(cartRepo, clock).execute(
            session(UserRole.CASHIER),
            AddCartLineInput(cart.id, bottleId, itemType = SaleItemType.BOTTLE, quantity = 2, unitPriceSnapshot = Rupiah(10000L), methanolWashEnabled = true)
        ) as DomainResult.Success).data
        val lineId = added.lines.single().id
        assertEquals(5, added.lines.single().methanolWashMlPerBottleSnapshot)
        assertEquals(10, added.lines.single().methanolWashTotalMlSnapshot.value)

        // OWNER changes config from 5 ml -> 12 ml (and later disables!)
        now += 10_000L
        setConfig.execute(session(UserRole.OWNER), SetMethanolWashConfigInput(enabled = true, mlPerBottle = 12))
        now += 10_000L
        setConfig.execute(session(UserRole.OWNER), SetMethanolWashConfigInput(enabled = false, mlPerBottle = 12))

        // Simulate app force-close / device restart by closing and reopening the SQLite file
        database.close()
        database = openDiskDatabase()
        val reopenedRepo = RoomCartRepository(database)

        val reloaded = (reopenedRepo.getCart(tenantA, cart.id) as DomainResult.Success).data
        val line = reloaded.lines.single()
        assertTrue(line.methanolWashEnabled)
        assertEquals(5, line.methanolWashMlPerBottleSnapshot) // UNCHANGED!
        assertEquals(2, line.methanolWashBottleCountSnapshot)
        assertEquals(10, line.methanolWashTotalMlSnapshot.value)

        // Update qty 2 -> 4: MUST recalculate using frozen snapshot (5 ml/bottle), NOT new config (12 ml / disabled)
        val updated = (UpdateCartLineQuantityUseCase(reopenedRepo, clock).execute(
            session(UserRole.CASHIER),
            cart.id,
            lineId,
            newQuantity = 4
        ) as DomainResult.Success).data
        val updatedLine = updated.lines.single()
        assertEquals(4, updatedLine.quantity)
        assertEquals(5, updatedLine.methanolWashMlPerBottleSnapshot)
        assertEquals(4, updatedLine.methanolWashBottleCountSnapshot)
        assertEquals(20, updatedLine.methanolWashTotalMlSnapshot.value)
        assertEquals(40000L, updated.grandTotal.amount)
        assertEquals(Rupiah.ZERO, updated.washAdditionalCharge)
    }

    @Test
    fun test06_tenantIsolation_andZeroStockLedgerMutations() = runBlocking {
        // Seed stock batch & ledger for tenant A methanol to verify T07 NEVER mutates them
        val core = database.catalogStockCoreDao()
        core.insertInventoryItem(InventoryItemEntity("inv-met", tenantA.value, null, "Metanol", "METANOL", "ML", 0, 1, now, now))
        database.withTransaction {
            core.insertInventoryBatch(
                InventoryBatchEntity("b-1", tenantA.value, "inv-met", null, now, null, 500, 500, "ML", 50000L, 100L, 50000L, now, "adj-1")
            )
            core.insertInventoryLedger(
                InventoryLedgerEntity("l-1", tenantA.value, "inv-met", "b-1", "ADJUSTMENT_IN", 500, "STOCK_ADJUSTMENT", "adj-1", "RECORDING_ERROR", "Stok awal", ownerA.value, now, "idem-1")
            )
            core.insertStockAdjustment(
                StockAdjustmentEntity("adj-1", tenantA.value, "inv-met", "b-1", "IN", 500, "RECORDING_ERROR", "Stok awal", ownerA.value, ownerA.value, now, "l-1", 50000L)
            )
        }

        val (_, setConfig) = configUseCases()
        setConfig.execute(session(UserRole.OWNER, tenantA), SetMethanolWashConfigInput(enabled = true, mlPerBottle = 5))

        // Tenant B cannot enable wash because Tenant B has NO active config
        val cartRepo = RoomCartRepository(database)
        val cartB = (GetOrCreateActiveCartUseCase(cartRepo, clock).execute(session(UserRole.CASHIER, tenantB)) as DomainResult.Success).data
        val tenantBWashAttempt = AddCartLineUseCase(cartRepo, clock).execute(
            session(UserRole.CASHIER, tenantB),
            AddCartLineInput(cartB.id, tenantBFragranceId, itemType = SaleItemType.REFILL, quantity = 1, unitPriceSnapshot = Rupiah(3000L), actualFillMl = 30, containerCapacityMl = 30, methanolWashEnabled = true)
        )
        assertTrue(tenantBWashAttempt is DomainResult.Failure)

        // Tenant A creates cart with wash ON, toggles qty, removes line
        val cartA = (GetOrCreateActiveCartUseCase(cartRepo, clock).execute(session(UserRole.CASHIER, tenantA)) as DomainResult.Success).data
        val addedA = (AddCartLineUseCase(cartRepo, clock).execute(
            session(UserRole.CASHIER, tenantA),
            AddCartLineInput(cartA.id, bottleId, itemType = SaleItemType.BOTTLE, quantity = 2, unitPriceSnapshot = Rupiah(10000L), methanolWashEnabled = true)
        ) as DomainResult.Success).data

        // Tenant B cannot read or modify Tenant A's cart
        val crossRead = cartRepo.getCart(tenantB, cartA.id)
        assertTrue(crossRead is DomainResult.Failure)
        val crossDelete = RemoveCartLineUseCase(cartRepo, clock).execute(session(UserRole.CASHIER, tenantB), cartA.id, addedA.lines.single().id)
        assertTrue(crossDelete is DomainResult.Failure)
        assertEquals(1, (cartRepo.getCart(tenantA, cartA.id) as DomainResult.Success).data.lines.size)

        // Verify ZERO stock/ledger/allocation/sale_transaction mutation during T07
        val batchAfter = core.getInventoryBatch(tenantA.value, "b-1")!!
        assertEquals(500, batchAfter.remainingQuantity)
        assertEquals(50000L, batchAfter.remainingAcquisitionCostTotal)
        val ledgers = core.getRecentLedgersByTenant(tenantA.value)
        assertEquals(1, ledgers.size)
        val readable = database.openHelper.readableDatabase
        readable.query("SELECT COUNT(*) FROM stock_batch_allocation").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0, c.getInt(0))
        }
        readable.query("SELECT COUNT(*) FROM sale_transaction").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0, c.getInt(0))
        }
        assertFalse(addedA.lines.single().customerWashLabel.isNullOrBlank())
    }
}
