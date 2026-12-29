package com.sumberbarokah.posparfumrefill.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.DeviceBindingEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.DiscountPolicyEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryBatchEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryItemEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ItemPricingEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LicenseStateEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ProductCatalogEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PurchaseEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PurchaseLineEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.RecipeComponentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.RefillRecipeEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.StoreProfileEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.UserPermissionEntity
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.cart.AddCartLineInput
import com.sumberbarokah.posparfumrefill.domain.cart.AddCartLineUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.CUSTOMER_LABEL_FREE_METHANOL_WASH
import com.sumberbarokah.posparfumrefill.domain.cart.GetOrCreateActiveCartUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.SetMethanolWashConfigInput
import com.sumberbarokah.posparfumrefill.domain.cart.SetMethanolWashConfigUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.CashMovementCategory
import com.sumberbarokah.posparfumrefill.domain.cash.GetCashSessionSummaryUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.OpenCashSessionInput
import com.sumberbarokah.posparfumrefill.domain.cash.OpenCashSessionUseCase
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutAttemptStatus
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutCartInput
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutCartUseCase
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutReconciliationOutcome
import com.sumberbarokah.posparfumrefill.domain.checkout.GetOpenCheckoutAttemptUseCase
import com.sumberbarokah.posparfumrefill.domain.checkout.ReconcileCheckoutAttemptUseCase
import com.sumberbarokah.posparfumrefill.domain.checkout.SaleTransactionStatus
import com.sumberbarokah.posparfumrefill.domain.recipe.CreateRecipeInput
import com.sumberbarokah.posparfumrefill.domain.recipe.CreateRecipeUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.RecipeComponentInput
import com.sumberbarokah.posparfumrefill.domain.recipe.RecipeSeedSlot
import com.sumberbarokah.posparfumrefill.domain.recipe.UpdateRecipeInput
import com.sumberbarokah.posparfumrefill.domain.recipe.UpdateRecipeUseCase
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountConditions
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountConditionsCodec
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountTargetScope
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountType
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryCostConstants
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.RecipeId
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentLineInput
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentMethod
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentStatus
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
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
import java.io.File
import java.math.BigInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoomCheckoutRepositoryTest {

    private lateinit var context: Context
    private lateinit var dbFile: File
    private lateinit var database: PosParfumDatabase
    private var now = 1_766_400_000_000L
    private var monotonicWallTime: Long? = null
    private val clock = ClockProvider { now }

    private val tenantA = TenantId("tenant-a")
    private val tenantB = TenantId("tenant-b")
    private val ownerA = UserId("owner-a")
    private val cashierA = UserId("cashier-a")
    private val ownerB = UserId("owner-b")
    private val deviceA = DeviceId("device-a")

    private val fragranceProdId = ProductId("prod-oud")
    private val bottleProdId = ProductId("prod-bottle-30")
    private val bagProdId = ProductId("prod-bag")
    private val accessoryProdId = ProductId("prod-pipet")

    private val invSeedId = InventoryItemId("inv-seed-oud")
    private val invAlcoholId = InventoryItemId("inv-alcohol")
    private val invFixativeId = InventoryItemId("inv-fixative")
    private val invBottleId = InventoryItemId("inv-bottle-30")
    private val invBagId = InventoryItemId("inv-bag")
    private val invAccessoryId = InventoryItemId("inv-pipet")
    private val invMethanolId = InventoryItemId("inv-methanol")

    private val recipeId = "recipe-2-1"

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        dbFile = context.getDatabasePath("t09_checkout_test.db")
        dbFile.parentFile?.mkdirs()
        dbFile.delete()
        database = openDiskDatabase()

        val core = database.tenantCoreDao()
        val catalog = database.catalogStockCoreDao()
        val onboarding = database.onboardingLicenseDao()
        val t05 = database.t05CatalogRecipeDao()

        core.insertTenant(TenantEntity(tenantA.value, "TK-A", "Sumber Barokah", "Owner A", "08111", TenantStatus.ACTIVE, now, now, now))
        core.insertUser(AppUserEntity(ownerA.value, tenantA.value, "Owner A", UserRole.OWNER, 1, now, now))
        core.insertUser(AppUserEntity(cashierA.value, tenantA.value, "Kasir Budi", UserRole.CASHIER, 1, now, now))
        onboarding.insertStoreProfile(StoreProfileEntity("sp-a", tenantA.value, "Jl. Mawar 1", "08123", "08123", "Parfum Barokah", now, now))
        onboarding.insertDeviceBinding(DeviceBindingEntity("db-a", tenantA.value, deviceA.value, "ACTIVE", now, null, "AUTH-1", now))
        onboarding.insertLicenseState(
            LicenseStateEntity(
                id = "lic-a",
                tenantId = tenantA.value,
                planCode = PlanCode.PREMIUM,
                subscriptionStatus = SubscriptionStatus.ACTIVE,
                demoStartedAt = null,
                demoExpiresAt = null,
                paidPeriodStartedAt = now - 86_400_000L,
                paidPeriodExpiresAt = now + 30L * 86_400_000L,
                graceExpiresAt = now + 37L * 86_400_000L,
                recoveryMode = 0,
                lastVerifiedAt = now,
                lastTrustedTime = now,
                lastSequence = 1L,
                lastPayload = null,
                lastSignature = null,
                clockAnomaly = 0,
                updatedAt = now
            )
        )

        core.insertTenant(TenantEntity(tenantB.value, "TK-B", "Toko B", "Owner B", "08222", TenantStatus.ACTIVE, now, now, now))
        core.insertUser(AppUserEntity(ownerB.value, tenantB.value, "Owner B", UserRole.OWNER, 1, now, now))

        // Products
        catalog.insertProduct(ProductCatalogEntity(fragranceProdId.value, tenantA.value, "FRAGRANCE", "Oud Royal", "House A", 1, now, now))
        catalog.insertProduct(ProductCatalogEntity(bottleProdId.value, tenantA.value, "BOTTLE", "Botol Kaca 30ml", "Lokal", 1, now, now))
        catalog.insertProduct(ProductCatalogEntity(bagProdId.value, tenantA.value, "PERFUME_BAG", "Tas Beludru", "Lokal", 1, now, now))
        catalog.insertProduct(ProductCatalogEntity(accessoryProdId.value, tenantA.value, "ACCESSORY", "Pipet Kaca", "Lokal", 1, now, now))

        // Inventory Items
        catalog.insertInventoryItem(InventoryItemEntity(invSeedId.value, tenantA.value, fragranceProdId.value, "Bibit Oud Royal", "SEED", "ML", 1, 1, now, now))
        catalog.insertInventoryItem(InventoryItemEntity(invAlcoholId.value, tenantA.value, null, "Alkohol Absol", "ALCOHOL", "ML", 1, 1, now, now))
        catalog.insertInventoryItem(InventoryItemEntity(invFixativeId.value, tenantA.value, null, "Fixative Sol", "FIXATIVE", "ML", 1, 1, now, now))
        catalog.insertInventoryItem(InventoryItemEntity(invBottleId.value, tenantA.value, bottleProdId.value, "Botol Kaca 30ml", "BOTTLE", "UNIT", 0, 1, now, now))
        catalog.insertInventoryItem(InventoryItemEntity(invBagId.value, tenantA.value, bagProdId.value, "Tas Beludru", "PERFUME_BAG", "UNIT", 0, 1, now, now))
        catalog.insertInventoryItem(InventoryItemEntity(invAccessoryId.value, tenantA.value, accessoryProdId.value, "Pipet Kaca", "ACCESSORY", "UNIT", 0, 1, now, now))
        catalog.insertInventoryItem(InventoryItemEntity(invMethanolId.value, tenantA.value, null, "Metanol Cuci", "METANOL", "ML", 0, 1, now, now))

        // Pricings
        catalog.insertItemPricing(ItemPricingEntity("pr-seed", tenantA.value, fragranceProdId.value, invSeedId.value, "SEED_SELL_PER_ML", 3_000L, now - 1000L, null, 1, now))
        catalog.insertItemPricing(ItemPricingEntity("pr-bottle", tenantA.value, bottleProdId.value, invBottleId.value, "UNIT_SELL", 10_000L, now - 1000L, null, 1, now))
        catalog.insertItemPricing(ItemPricingEntity("pr-bag", tenantA.value, bagProdId.value, invBagId.value, "UNIT_SELL", 5_000L, now - 1000L, null, 1, now))
        catalog.insertItemPricing(ItemPricingEntity("pr-acc", tenantA.value, accessoryProdId.value, invAccessoryId.value, "UNIT_SELL", 4_000L, now - 1000L, null, 1, now))

        // Recipe: 50% SEED + 40% ALCOHOL + 10% FIXATIVE
        t05.insertRecipe(RefillRecipeEntity(recipeId, tenantA.value, "Standar 50:40:10", 1, 1, ownerA.value, now))
        t05.insertRecipeComponents(
            listOf(
                RecipeComponentEntity("rc-1", tenantA.value, recipeId, invSeedId.value, 50, 1),
                RecipeComponentEntity("rc-2", tenantA.value, recipeId, invAlcoholId.value, 40, 2),
                RecipeComponentEntity("rc-3", tenantA.value, recipeId, invFixativeId.value, 10, 3)
            )
        )

        // Seed purchase for inventory_batch.source trigger
        catalog.insertPurchase(
            PurchaseEntity("pur-seed", tenantA.value, "PO-SEED", null, null, now, 0L, null, ownerA.value, now, "POSTED")
        )

        // Batches (FIFO multi-batch for seed: batch-1 has 10ml @ Rp 500/ml, batch-2 has 100ml @ Rp 700/ml)
        insertBatch("batch-seed-1", invSeedId.value, "ML", 10, 5_000L, receivedAt = now - 20_000L)
        insertBatch("batch-seed-2", invSeedId.value, "ML", 100, 70_000L, receivedAt = now - 10_000L)
        insertBatch("batch-alc-1", invAlcoholId.value, "ML", 500, 50_000L, receivedAt = now - 10_000L)
        insertBatch("batch-fix-1", invFixativeId.value, "ML", 200, 40_000L, receivedAt = now - 10_000L)
        insertBatch("batch-bot-1", invBottleId.value, "UNIT", 20, 60_000L, receivedAt = now - 10_000L)
        insertBatch("batch-bag-1", invBagId.value, "UNIT", 20, 20_000L, receivedAt = now - 10_000L)
        insertBatch("batch-acc-1", invAccessoryId.value, "UNIT", 20, 16_000L, receivedAt = now - 10_000L)
        insertBatch("batch-met-1", invMethanolId.value, "ML", 100, 10_000L, receivedAt = now - 10_000L)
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

    private suspend fun insertBatch(
        id: String,
        invItemId: String,
        unitType: String,
        qty: Int,
        totalCost: Long,
        receivedAt: Long
    ) {
        val scaled = BigInteger.valueOf(totalCost)
            .multiply(BigInteger.valueOf(InventoryCostConstants.COST_SCALE))
            .divide(BigInteger.valueOf(qty.toLong()))
            .longValueExact()
        val purchaseLineId = "pl-$id"
        database.catalogStockCoreDao().insertPurchaseLine(
            PurchaseLineEntity(
                id = purchaseLineId,
                tenantId = tenantA.value,
                purchaseId = "pur-seed",
                inventoryItemId = invItemId,
                quantity = qty,
                unitType = unitType,
                purchasePriceTotal = totalCost,
                allocatedAdditionalCost = 0L,
                acquisitionCostTotal = totalCost,
                createdAt = receivedAt
            )
        )
        database.catalogStockCoreDao().insertInventoryBatch(
            InventoryBatchEntity(
                id = id,
                tenantId = tenantA.value,
                inventoryItemId = invItemId,
                purchaseLineId = purchaseLineId,
                receivedAt = receivedAt,
                expiryDate = null,
                initialQuantity = qty,
                remainingQuantity = qty,
                unitType = unitType,
                acquisitionCostTotal = totalCost,
                unitCostScaled = scaled,
                remainingAcquisitionCostTotal = totalCost,
                createdAt = receivedAt
            )
        )
    }

    private fun ownerSession(tenantId: TenantId = tenantA): SessionContext = SessionContext(
        tenantId = tenantId,
        userId = if (tenantId == tenantA) ownerA else ownerB,
        role = UserRole.OWNER,
        deviceId = deviceA,
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION", "LOCAL_CATALOG"),
            verifiedAtEpochMillis = now
        ),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.OWNER),
        isAuthenticated = true
    )

    private fun cashierSession(): SessionContext = SessionContext(
        tenantId = tenantA,
        userId = cashierA,
        role = UserRole.CASHIER,
        deviceId = deviceA,
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION", "LOCAL_CATALOG"),
            verifiedAtEpochMillis = now
        ),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.CASHIER),
        isAuthenticated = true
    )

    private fun cartRepo() = RoomCartRepository(database)
    private fun washConfigRepo() = RoomMethanolWashConfigRepository(database)
    private fun checkoutRepo(
        hook: (suspend (String) -> Unit)? = null
    ) = RoomCheckoutRepository(
        database = database,
        clockProvider = clock,
        monotonicExpectedWallTimeProvider = { monotonicWallTime },
        onBeforeCommitHookForTest = hook
    )

    private suspend fun enableWashConfig(mlPerBottle: Int = 5) {
        val uc = SetMethanolWashConfigUseCase(washConfigRepo(), clock)
        val res = uc.execute(ownerSession(), SetMethanolWashConfigInput(enabled = true, mlPerBottle = mlPerBottle))
        assertTrue(res is DomainResult.Success)
    }

    private suspend fun setupSampleCart(session: SessionContext): String {
        enableWashConfig(mlPerBottle = 5)
        val getCart = GetOrCreateActiveCartUseCase(cartRepo(), clock)
        val addLine = AddCartLineUseCase(cartRepo(), clock)

        val cart = (getCart.execute(session) as DomainResult.Success).data
        // Line 1: REFILL 30ml (Rp 3000 * 30 = 90.000) + free wash (5ml)
        // Recipe 50:40:10 -> 15ml Seed (10ml @500 + 5ml @700 = 8.500), 12ml Alc, 3ml Fix
        assertTrue(
            addLine.execute(
                session,
                AddCartLineInput(
                    cartId = cart.id,
                    productId = fragranceProdId,
                    inventoryItemId = invSeedId,
                    itemType = SaleItemType.REFILL,
                    quantity = 1,
                    unitPriceSnapshot = Rupiah(3_000L),
                    recipeId = RecipeId(recipeId),
                    containerCapacityMl = 30,
                    actualFillMl = 30,
                    methanolWashEnabled = true
                )
            ) is DomainResult.Success
        )
        // Line 2: BOTTLE qty 2 @ 10.000 = 20.000 + free wash (2 * 5ml = 10ml)
        assertTrue(
            addLine.execute(
                session,
                AddCartLineInput(
                    cartId = cart.id,
                    productId = bottleProdId,
                    inventoryItemId = invBottleId,
                    itemType = SaleItemType.BOTTLE,
                    quantity = 2,
                    unitPriceSnapshot = Rupiah(10_000L),
                    methanolWashEnabled = true
                )
            ) is DomainResult.Success
        )
        // Line 3: PURE_SEED 10ml @ 3.000 = 30.000 (also touches Seed batch-2: 10ml @ 700 = 7.000)
        assertTrue(
            addLine.execute(
                session,
                AddCartLineInput(
                    cartId = cart.id,
                    productId = fragranceProdId,
                    inventoryItemId = invSeedId,
                    itemType = SaleItemType.PURE_SEED,
                    quantity = 10,
                    unitPriceSnapshot = Rupiah(3_000L),
                    methanolWashEnabled = false
                )
            ) is DomainResult.Success
        )
        // Line 4: ACCESSORY qty 1 @ 4.000 = 4.000
        assertTrue(
            addLine.execute(
                session,
                AddCartLineInput(
                    cartId = cart.id,
                    productId = accessoryProdId,
                    inventoryItemId = invAccessoryId,
                    itemType = SaleItemType.ACCESSORY,
                    quantity = 1,
                    unitPriceSnapshot = Rupiah(4_000L),
                    methanolWashEnabled = false
                )
            ) is DomainResult.Success
        )
        return cart.id // Gross total = 90.000 + 20.000 + 30.000 + 4.000 = 144.000
    }

    @Test
    fun tc048AndTc053MultiItemAtomicCheckoutFifoSplitPaymentAndLedger() = runBlocking {
        val owner = ownerSession()
        val cartId = setupSampleCart(owner)
        val repo = checkoutRepo()
        val checkoutUc = CheckoutCartUseCase(repo)

        val res = checkoutUc.execute(
            session = owner,
            input = CheckoutCartInput(
                cartId = cartId,
                checkoutAttemptId = "att-048",
                customerName = "Rina",
                customerContact = "08129999",
                payments = listOf(
                    PaymentLineInput(PaymentMethod.CASH, Rupiah(44_000L)),
                    PaymentLineInput(PaymentMethod.TRANSFER, Rupiah(60_000L), "BCA-77"),
                    PaymentLineInput(PaymentMethod.QRIS, Rupiah(40_000L), "QR-11")
                )
            )
        )
        assertTrue(res is DomainResult.Success)
        val tx = (res as DomainResult.Success).data
        assertTrue(tx.transactionNumber.startsWith("TRX-"))
        assertEquals(SaleTransactionStatus.SETTLED, tx.status)
        assertEquals(144_000L, tx.grossTotal.amount)
        assertEquals(0L, tx.discountTotal.amount)
        assertEquals(144_000L, tx.grandTotal.amount)
        assertEquals("Rina", tx.customerNameSnapshot)
        assertEquals(4, tx.lines.size)
        assertEquals(3, tx.payments.size)
        assertEquals(PaymentStatus.CONFIRMED, tx.payments[0].status)
        assertEquals(PaymentStatus.RECORDED, tx.payments[1].status)
        assertEquals(PaymentStatus.RECORDED, tx.payments[2].status)
        assertFalse(tx.isCostRedacted)

        // Verify FIFO seed consumption across batch-1 (10ml) + batch-2 (5ml + 10ml = 15ml) => remaining 95ml
        val seedBatches = database.catalogStockCoreDao().getBatchesForItemFifo(tenantA.value, invSeedId.value)
        assertEquals(0, seedBatches[0].remainingQuantity)
        assertEquals(0L, seedBatches[0].remainingAcquisitionCostTotal)
        assertEquals(85, seedBatches[1].remainingQuantity) // 100 - 15 = 85ml remaining
        assertEquals(59_500L, seedBatches[1].remainingAcquisitionCostTotal) // 70_000 - (15 * 700)

        // Verify REFILL component cost breakdown: 10ml*500 + 5ml*700 = 8_500
        val refillSeedComp = tx.lines[0].components.first { it.inventoryItemId == invSeedId }
        assertEquals(8_500L, refillSeedComp.costAmount)

        // Verify free methanol wash: REFILL (5ml) + BOTTLE qty 2 (10ml) = 15ml total deducted, Rp 0 charge
        val washSvc1 = tx.lines[0].services.single()
        val washSvc2 = tx.lines[1].services.single()
        assertEquals(0L, washSvc1.totalCharge.amount)
        assertEquals(0L, washSvc2.totalCharge.amount)
        assertEquals(CUSTOMER_LABEL_FREE_METHANOL_WASH, washSvc1.customerDisplayLabel)
        assertEquals(5, washSvc1.totalMl)
        assertEquals(10, washSvc2.totalMl)
        val metBatches = database.catalogStockCoreDao().getBatchesForItemFifo(tenantA.value, invMethanolId.value)
        assertEquals(85, metBatches.single().remainingQuantity)

        // Cart is COMPLETED & checkout_attempt SUCCEEDED
        val cartEntity = database.checkoutDao().getCartById(tenantA.value, cartId)!!
        assertEquals(RoomCartRepository.STATUS_COMPLETED, cartEntity.status)
        val attempt = database.checkoutDao().getAttemptByIdempotencyKey(tenantA.value, "att-048")!!
        assertEquals(CheckoutAttemptStatus.SUCCEEDED.name, attempt.status)
        assertEquals(tx.transactionId, attempt.resultTransactionId)
    }

    @Test
    fun tc049InsufficientMethanolOrIngredientRollsBackEntireCheckoutAtomically() = runBlocking {
        val owner = ownerSession()
        val cartId = setupSampleCart(owner)
        // Drain methanol batch so only 4ml left while cart needs 15ml
        val metBatch = database.catalogStockCoreDao().getBatchesForItemFifo(tenantA.value, invMethanolId.value).single()
        database.catalogStockCoreDao().consumeInventoryBatchOptimistic(
            tenantId = tenantA.value,
            batchId = metBatch.id,
            expectedRemainingQuantity = metBatch.remainingQuantity,
            expectedRemainingAcquisitionCostTotal = metBatch.remainingAcquisitionCostTotal,
            newRemainingQuantity = 4,
            newRemainingAcquisitionCostTotal = 400L
        )

        val res = CheckoutCartUseCase(checkoutRepo()).execute(
            owner,
            CheckoutCartInput(
                cartId = cartId,
                checkoutAttemptId = "att-fail-met",
                payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(144_000L)))
            )
        )
        assertTrue(res is DomainResult.Failure)
        assertEquals(ErrorCode.INSUFFICIENT_STOCK, (res as DomainResult.Failure).code)

        // Verify ALL batches untouched and NO sale_transaction / attempt locked
        val seedBatches = database.catalogStockCoreDao().getBatchesForItemFifo(tenantA.value, invSeedId.value)
        assertEquals(10, seedBatches[0].remainingQuantity)
        assertEquals(100, seedBatches[1].remainingQuantity)
        assertNull(database.checkoutDao().getAttemptByIdempotencyKey(tenantA.value, "att-fail-met"))
        assertEquals(RoomCartRepository.STATUS_ACTIVE, database.checkoutDao().getCartById(tenantA.value, cartId)!!.status)
    }

    @Test
    fun tc054PaymentMismatchRejectedWithoutTouchingStock() = runBlocking {
        val owner = ownerSession()
        val cartId = setupSampleCart(owner)
        val res = CheckoutCartUseCase(checkoutRepo()).execute(
            owner,
            CheckoutCartInput(
                cartId = cartId,
                checkoutAttemptId = "att-mismatch",
                payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(140_000L)))
            )
        )
        assertTrue(res is DomainResult.Failure)
        assertEquals(ErrorCode.PAYMENT_TOTAL_MISMATCH, (res as DomainResult.Failure).code)
        val seedBatches = database.catalogStockCoreDao().getBatchesForItemFifo(tenantA.value, invSeedId.value)
        assertEquals(10, seedBatches[0].remainingQuantity)
    }

    @Test
    fun tc055AndTc056IdempotentReplayReturnsSameTxAndConflictOnChangedPayload() = runBlocking {
        val owner = ownerSession()
        val cartId = setupSampleCart(owner)
        val uc = CheckoutCartUseCase(checkoutRepo())

        val input = CheckoutCartInput(
            cartId = cartId,
            checkoutAttemptId = "att-idem-1",
            customerName = "Ali",
            payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(144_000L)))
        )
        val first = uc.execute(owner, input) as DomainResult.Success
        assertFalse(first.data.isIdempotentReplay)

        // Exact replay
        val replay = uc.execute(owner, input) as DomainResult.Success
        assertTrue(replay.data.isIdempotentReplay)
        assertEquals(first.data.transactionId, replay.data.transactionId)
        assertEquals(first.data.transactionNumber, replay.data.transactionNumber)

        // Stock was deducted ONLY ONCE
        val seedBatches = database.catalogStockCoreDao().getBatchesForItemFifo(tenantA.value, invSeedId.value)
        assertEquals(85, seedBatches[1].remainingQuantity)

        // Same key with changed payment/customer -> IDEMPOTENCY_CONFLICT
        val conflict = uc.execute(
            owner,
            input.copy(customerName = "Budi")
        )
        assertTrue(conflict is DomainResult.Failure)
        assertEquals(ErrorCode.IDEMPOTENCY_CONFLICT, (conflict as DomainResult.Failure).code)
    }

    @Test
    fun tc057ConcurrentCheckoutsOnSameCartProduceExactlyOneSettlement() = runBlocking {
        val owner = ownerSession()
        val cartId = setupSampleCart(owner)
        val repo = checkoutRepo()
        val uc = CheckoutCartUseCase(repo)

        val results = listOf("conc-1", "conc-2", "conc-3").map { key ->
            async(Dispatchers.Default) {
                uc.execute(
                    owner,
                    CheckoutCartInput(
                        cartId = cartId,
                        checkoutAttemptId = key,
                        payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(144_000L)))
                    )
                )
            }
        }.awaitAll()

        val successes = results.filterIsInstance<DomainResult.Success<*>>()
        val failures = results.filterIsInstance<DomainResult.Failure>()
        assertEquals(1, successes.size)
        assertEquals(2, failures.size)
    }

    @Test
    fun tc171LegacyUsageLimitRowIgnoredAndCashierSettlesByRecipeWithoutManualApproval() = runBlocking {
        val cashier = cashierSession()
        val cashRepo = RoomCashSessionRepository(database, clock)
        OpenCashSessionUseCase(cashRepo).execute(
            cashier,
            OpenCashSessionInput(openingCash = Rupiah(100_000L))
        )
        // Legacy manual limit row exists in DB (max 10ml), while recipe 50:40:10 @ 30ml requires 15ml seed.
        // Business rule update: manual limits and owner approvals are removed; Cashier settles directly!
        database.openHelper.writableDatabase.execSQL(
            """
            INSERT INTO cashier_usage_limit (id, tenant_id, inventory_item_id, max_ml_per_sale_line, is_active, updated_by, updated_at)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """.trimIndent(),
            arrayOf<Any>("lim-legacy", tenantA.value, invSeedId.value, 10, 1, ownerA.value, now)
        )

        val cartId = setupSampleCart(cashier)
        val ok = CheckoutCartUseCase(checkoutRepo()).execute(
            cashier,
            CheckoutCartInput(
                cartId = cartId,
                checkoutAttemptId = "att-tc171",
                payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(144_000L)))
            )
        )
        assertTrue(ok is DomainResult.Success)
        val refillLine = (ok as DomainResult.Success).data.lines.first { it.itemType == SaleItemType.REFILL }
        assertEquals(listOf(15, 12, 3), refillLine.components.map { it.quantityMl.value })
    }

    @Test
    fun tc170FullBibitRecipeWithZeroPercentMixSucceedsWhenMixStockZeroAndDeductsOnlySeed() = runBlocking {
        val owner = ownerSession()
        val recipeRepo = RoomRecipeUsageRepository(database)
        val catalogRepo = RoomCatalogPricingRepository(database)

        // Drain alcohol batch to 0 ml and make a 100% Seed + 0% Alcohol recipe
        val alcBatch = database.catalogStockCoreDao().getBatchesForItemFifo(tenantA.value, invAlcoholId.value).single()
        database.catalogStockCoreDao().consumeInventoryBatchOptimistic(
            tenantId = tenantA.value,
            batchId = alcBatch.id,
            expectedRemainingQuantity = alcBatch.remainingQuantity,
            expectedRemainingAcquisitionCostTotal = alcBatch.remainingAcquisitionCostTotal,
            newRemainingQuantity = 0,
            newRemainingAcquisitionCostTotal = 0L
        )
        val fullSeedRecipe = (CreateRecipeUseCase(catalogRepo, recipeRepo, clock).execute(
            owner,
            CreateRecipeInput(
                recipeName = "Full Bibit 100%",
                components = listOf(
                    RecipeComponentInput(RecipeSeedSlot.itemIdForTenant(tenantA), 100, 1),
                    RecipeComponentInput(invAlcoholId, 0, 2)
                )
            )
        ) as DomainResult.Success).data

        val cart = (GetOrCreateActiveCartUseCase(cartRepo(), clock).execute(owner) as DomainResult.Success).data
        assertTrue(
            AddCartLineUseCase(cartRepo(), clock).execute(
                owner,
                AddCartLineInput(
                    cartId = cart.id,
                    productId = fragranceProdId,
                    inventoryItemId = invSeedId,
                    itemType = SaleItemType.REFILL,
                    quantity = 1,
                    unitPriceSnapshot = Rupiah(3_000L),
                    recipeId = fullSeedRecipe.id,
                    containerCapacityMl = 50,
                    actualFillMl = 25,
                    methanolWashEnabled = false
                )
            ) is DomainResult.Success
        )

        val res = CheckoutCartUseCase(checkoutRepo()).execute(
            owner,
            CheckoutCartInput(
                cartId = cart.id,
                checkoutAttemptId = "att-tc170-full-bibit",
                payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(75_000L)))
            )
        )
        assertTrue("Expected full bibit checkout to succeed despite 0 ml mix stock: $res", res is DomainResult.Success)
        val tx = (res as DomainResult.Success).data
        val refillLine = tx.lines.single()
        assertEquals(1, refillLine.components.size)
        assertEquals(invSeedId, refillLine.components.single().inventoryItemId)
        assertEquals(25, refillLine.components.single().quantityMl.value)

        // Seed deducted 25ml (batch-1 10ml + batch-2 15ml => 85ml remaining); Alcohol & Fixative untouched!
        val seedBatches = database.catalogStockCoreDao().getBatchesForItemFifo(tenantA.value, invSeedId.value)
        assertEquals(0, seedBatches[0].remainingQuantity)
        assertEquals(85, seedBatches[1].remainingQuantity)
        assertEquals(0, database.catalogStockCoreDao().getBatchesForItemFifo(tenantA.value, invAlcoholId.value).single().remainingQuantity)
        assertEquals(200, database.catalogStockCoreDao().getBatchesForItemFifo(tenantA.value, invFixativeId.value).single().remainingQuantity)
    }

    @Test
    fun tc172ActualFillExceedingCapacityAndInsufficientMixStockRollBackAtomically() = runBlocking {
        val owner = ownerSession()
        val cart = (GetOrCreateActiveCartUseCase(cartRepo(), clock).execute(owner) as DomainResult.Success).data

        // 1. actualFillMl > containerCapacityMl rejected before entering cart
        val overCap = AddCartLineUseCase(cartRepo(), clock).execute(
            owner,
            AddCartLineInput(
                cartId = cart.id,
                productId = fragranceProdId,
                inventoryItemId = invSeedId,
                itemType = SaleItemType.REFILL,
                quantity = 1,
                unitPriceSnapshot = Rupiah(3_000L),
                recipeId = RecipeId(recipeId),
                containerCapacityMl = 30,
                actualFillMl = 35,
                methanolWashEnabled = false
            )
        )
        assertTrue(overCap is DomainResult.Failure)
        assertEquals(ErrorCode.CAPACITY_EXCEEDED, (overCap as DomainResult.Failure).code)

        // 2. Add valid 30ml line needing 15ml seed + 12ml alcohol + 3ml fixative; drain alcohol to 5ml
        assertTrue(
            AddCartLineUseCase(cartRepo(), clock).execute(
                owner,
                AddCartLineInput(
                    cartId = cart.id,
                    productId = fragranceProdId,
                    inventoryItemId = invSeedId,
                    itemType = SaleItemType.REFILL,
                    quantity = 1,
                    unitPriceSnapshot = Rupiah(3_000L),
                    recipeId = RecipeId(recipeId),
                    containerCapacityMl = 50,
                    actualFillMl = 30,
                    methanolWashEnabled = false
                )
            ) is DomainResult.Success
        )
        val alcBatch = database.catalogStockCoreDao().getBatchesForItemFifo(tenantA.value, invAlcoholId.value).single()
        database.catalogStockCoreDao().consumeInventoryBatchOptimistic(
            tenantId = tenantA.value,
            batchId = alcBatch.id,
            expectedRemainingQuantity = alcBatch.remainingQuantity,
            expectedRemainingAcquisitionCostTotal = alcBatch.remainingAcquisitionCostTotal,
            newRemainingQuantity = 5,
            newRemainingAcquisitionCostTotal = 500L
        )

        val failedCheckout = CheckoutCartUseCase(checkoutRepo()).execute(
            owner,
            CheckoutCartInput(
                cartId = cart.id,
                checkoutAttemptId = "att-tc172-short-alc",
                payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(90_000L)))
            )
        )
        assertTrue(failedCheckout is DomainResult.Failure)
        assertEquals(ErrorCode.INSUFFICIENT_STOCK, (failedCheckout as DomainResult.Failure).code)

        // Atomic rollback: seed and fixative batches completely untouched
        val seedBatches = database.catalogStockCoreDao().getBatchesForItemFifo(tenantA.value, invSeedId.value)
        assertEquals(10, seedBatches[0].remainingQuantity)
        assertEquals(100, seedBatches[1].remainingQuantity)
        assertEquals(200, database.catalogStockCoreDao().getBatchesForItemFifo(tenantA.value, invFixativeId.value).single().remainingQuantity)
    }

    @Test
    fun tc145RecipeUpdateCreatesNewVersionAndHistoricalCheckoutSnapshotRemainsImmutable() = runBlocking {
        val owner = ownerSession()
        val cart = (GetOrCreateActiveCartUseCase(cartRepo(), clock).execute(owner) as DomainResult.Success).data
        assertTrue(
            AddCartLineUseCase(cartRepo(), clock).execute(
                owner,
                AddCartLineInput(
                    cartId = cart.id,
                    productId = fragranceProdId,
                    inventoryItemId = invSeedId,
                    itemType = SaleItemType.REFILL,
                    quantity = 1,
                    unitPriceSnapshot = Rupiah(3_000L),
                    recipeId = RecipeId(recipeId),
                    containerCapacityMl = 50,
                    actualFillMl = 30,
                    methanolWashEnabled = false
                )
            ) is DomainResult.Success
        )

        val settled = (CheckoutCartUseCase(checkoutRepo()).execute(
            owner,
            CheckoutCartInput(
                cartId = cart.id,
                checkoutAttemptId = "att-tc145-v1",
                payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(90_000L)))
            )
        ) as DomainResult.Success).data
        val saleLineId = settled.lines.single().id

        // Owner updates recipe to v2 (80% seed, 20% alcohol)
        now += 5_000L
        val recipeRepo = RoomRecipeUsageRepository(database)
        val catalogRepo = RoomCatalogPricingRepository(database)
        val updatedV2 = (UpdateRecipeUseCase(catalogRepo, recipeRepo, clock).execute(
            owner,
            UpdateRecipeInput(
                recipeId = RecipeId(recipeId),
                recipeName = "Standar Updated 80:20",
                components = listOf(
                    RecipeComponentInput(RecipeSeedSlot.itemIdForTenant(tenantA), 80, 1),
                    RecipeComponentInput(invAlcoholId, 20, 2)
                )
            )
        ) as DomainResult.Success).data
        assertEquals(2, updatedV2.versionNumber)

        // Reload persisted sale_line_component snapshots -> MUST still match v1 (50/40/10 -> 15/12/3 ml)!
        val persistedComponents = database.checkoutDao().getSaleLineComponentsByLines(tenantA.value, listOf(saleLineId))
        assertEquals(3, persistedComponents.size)
        assertTrue(persistedComponents.all { it.recipeId == recipeId && it.recipeVersion == 1 })
        assertEquals(listOf(50, 40, 10), persistedComponents.map { it.percentageSnapshot })
        assertEquals(listOf(15, 12, 3), persistedComponents.map { it.quantityMl })
    }

    @Test
    fun tc060InterruptedCheckoutCrashRecoveryAndReconciliation() = runBlocking {
        val owner = ownerSession()
        val cartId = setupSampleCart(owner)

        val crashingRepo = checkoutRepo(hook = {
            throw CancellationException("Simulated process crash before commit")
        })
        try {
            CheckoutCartUseCase(crashingRepo).execute(
                owner,
                CheckoutCartInput(
                    cartId = cartId,
                    checkoutAttemptId = "att-crash-1",
                    payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(144_000L)))
                )
            )
        } catch (_: CancellationException) {
            // Expected crash simulation
        }

        // Simulate app restart by reopening DB from disk
        database.close()
        database = openDiskDatabase()
        val recoveredRepo = checkoutRepo()

        // Cart is locked in CHECKOUT_PROCESSING; adding a new line must be rejected with CHECKOUT_IN_PROGRESS
        val mutateLocked = AddCartLineUseCase(cartRepo(), clock).execute(
            owner,
            AddCartLineInput(
                cartId = cartId,
                productId = bagProdId,
                inventoryItemId = invBagId,
                itemType = SaleItemType.PERFUME_BAG,
                quantity = 1,
                unitPriceSnapshot = Rupiah(5_000L)
            )
        )
        assertTrue(mutateLocked is DomainResult.Failure)
        assertEquals(ErrorCode.CHECKOUT_IN_PROGRESS, (mutateLocked as DomainResult.Failure).code)

        // Open attempt is detected
        val openAttempt = (GetOpenCheckoutAttemptUseCase(recoveredRepo).execute(owner, cartId) as DomainResult.Success).data
        assertNotNull(openAttempt)
        assertEquals(CheckoutAttemptStatus.PROCESSING, openAttempt!!.status)

        // Reconcile rolls back uncommitted attempt and restores cart to ACTIVE
        val reconcileRes = ReconcileCheckoutAttemptUseCase(recoveredRepo).execute(owner, openAttempt.idempotencyKey)
        assertTrue(reconcileRes is DomainResult.Success)
        val outcome = (reconcileRes as DomainResult.Success).data
        assertTrue(outcome is CheckoutReconciliationOutcome.RolledBackUncommittedAttempt)
        assertTrue((outcome as CheckoutReconciliationOutcome.RolledBackUncommittedAttempt).cartRestoredToActive)

        // Stock untouched, cart restored to ACTIVE, and new checkout succeeds!
        val retryOk = CheckoutCartUseCase(recoveredRepo).execute(
            owner,
            CheckoutCartInput(
                cartId = cartId,
                checkoutAttemptId = "att-after-reconcile",
                payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(144_000L)))
            )
        )
        assertTrue(retryOk is DomainResult.Success)
    }

    @Test
    fun tc061ExpiredOrInactiveDiscountPolicyRevalidatedAtCheckoutTime() = runBlocking {
        val owner = ownerSession()
        val cartId = setupSampleCart(owner)
        val conditionsJson = DiscountConditionsCodec.encodeConditions(
            DiscountConditions(
                scope = DiscountTargetScope.SELECTED_PRODUCTS,
                targetProductIds = setOf(fragranceProdId)
            )
        )
        database.discountDao().insertPolicy(
            DiscountPolicyEntity(
                id = "disc-expired",
                tenantId = tenantA.value,
                name = "Diskon Expired",
                discountType = DiscountType.FIXED.name,
                value = 10_000L,
                conditionsJson = conditionsJson,
                startsAt = now - 100_000L,
                endsAt = now - 1_000L, // already expired
                isActive = 1,
                createdBy = ownerA.value,
                createdAt = now - 100_000L
            )
        )

        val uc = CheckoutCartUseCase(checkoutRepo())
        val expiredFail = uc.execute(
            owner,
            CheckoutCartInput(
                cartId = cartId,
                checkoutAttemptId = "att-disc-exp",
                selectedDiscountPolicyId = "disc-expired",
                payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(134_000L)))
            )
        )
        assertTrue(expiredFail is DomainResult.Failure)

        // Valid policy targeting fragranceProdId (REFILL 90.000 + PURE_SEED 30.000 = 120.000 eligible; 10% = 12.000 discount -> grandTotal 132.000)
        database.discountDao().insertPolicy(
            DiscountPolicyEntity(
                id = "disc-valid",
                tenantId = tenantA.value,
                name = "Promo Oud 10%",
                discountType = DiscountType.PERCENTAGE.name,
                value = 10L,
                conditionsJson = conditionsJson,
                startsAt = now - 10_000L,
                endsAt = now + 86_400_000L,
                isActive = 1,
                createdBy = ownerA.value,
                createdAt = now - 10_000L
            )
        )

        val ok = uc.execute(
            owner,
            CheckoutCartInput(
                cartId = cartId,
                checkoutAttemptId = "att-disc-ok",
                selectedDiscountPolicyId = "disc-valid",
                payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(132_000L)))
            )
        ) as DomainResult.Success
        assertEquals(144_000L, ok.data.grossTotal.amount)
        assertEquals(12_000L, ok.data.discountTotal.amount)
        assertEquals(132_000L, ok.data.grandTotal.amount)
        assertEquals("Promo Oud 10%", ok.data.discountApplication?.policyNameSnapshot)
        assertEquals(12_000L, ok.data.discountApplication?.actualDiscount?.amount)
    }

    @Test
    fun tc110SnapshotImmutabilityWhenMethanolConfigChangesAfterCartSnapshot() = runBlocking {
        val owner = ownerSession()
        val cartId = setupSampleCart(owner) // frozen with 5ml/bottle

        // Owner changes methanol wash config to 12ml/bottle & then disables it AFTER cart lines were added
        val setWashUc = SetMethanolWashConfigUseCase(washConfigRepo(), clock)
        assertTrue(setWashUc.execute(owner, SetMethanolWashConfigInput(enabled = true, mlPerBottle = 12)) is DomainResult.Success)
        assertTrue(setWashUc.execute(owner, SetMethanolWashConfigInput(enabled = false, mlPerBottle = 12)) is DomainResult.Success)

        // Checkout must still honor frozen 5ml/bottle snapshot (5ml + 10ml = 15ml total)
        val ok = CheckoutCartUseCase(checkoutRepo()).execute(
            owner,
            CheckoutCartInput(
                cartId = cartId,
                checkoutAttemptId = "att-snap-110",
                payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(144_000L)))
            )
        ) as DomainResult.Success
        assertEquals(5, ok.data.lines[0].services.single().mlPerBottle)
        assertEquals(10, ok.data.lines[1].services.single().totalMl)
        val metBatches = database.catalogStockCoreDao().getBatchesForItemFifo(tenantA.value, invMethanolId.value)
        assertEquals(85, metBatches.single().remainingQuantity)
    }

    @Test
    fun tc112CashierRedactionAndZeroCostOrMlLeakInSummaryAndAuditLog() = runBlocking {
        val cashier = cashierSession()
        val cashRepo = RoomCashSessionRepository(database, clock)
        OpenCashSessionUseCase(cashRepo).execute(
            cashier,
            OpenCashSessionInput(openingCash = Rupiah(100_000L))
        )
        val cartId = setupSampleCart(cashier)
        val ok = CheckoutCartUseCase(checkoutRepo()).execute(
            cashier,
            CheckoutCartInput(
                cartId = cartId,
                checkoutAttemptId = "att-cashier-112",
                payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(144_000L)))
            )
        ) as DomainResult.Success

        assertTrue(ok.data.isCostRedacted)
        ok.data.lines.forEach { line ->
            line.components.forEach { comp ->
                assertNull(comp.costAmount)
            }
            line.services.forEach { svc ->
                assertNull(svc.mlPerBottle)
                assertNull(svc.totalMl)
                assertNull(svc.costAmount)
                assertEquals(0L, svc.totalCharge.amount)
                assertEquals(CUSTOMER_LABEL_FREE_METHANOL_WASH, svc.customerDisplayLabel)
            }
        }

        // Audit log must never leak costAmount/ml/HPP
        val audits = database.onboardingLicenseDao().getAuditLogs(tenantA.value)
        val settleAudit = audits.first { it.action == "SALE_TRANSACTION_SETTLED" }
        val summary = settleAudit.changeSummary.orEmpty()
        assertFalse(summary.contains("cost", ignoreCase = true))
        assertFalse(summary.contains("hpp", ignoreCase = true))
        assertFalse(summary.contains("ml_per_bottle", ignoreCase = true))
    }

    @Test
    fun tenantIsolationLicenseClockAnomalyDeviceBindingAndPermissionOverrides() = runBlocking {
        val owner = ownerSession()
        val cartId = setupSampleCart(owner)
        val uc = CheckoutCartUseCase(checkoutRepo())

        // Cross-tenant attempt rejected
        val crossTenant = uc.execute(
            ownerSession(tenantB),
            CheckoutCartInput(
                cartId = cartId,
                checkoutAttemptId = "att-cross",
                payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(144_000L)))
            )
        )
        assertTrue(crossTenant is DomainResult.Failure)
        assertEquals(ErrorCode.TENANT_MISMATCH, (crossTenant as DomainResult.Failure).code)

        // Clock anomaly / rollback rejected
        monotonicWallTime = now + 7_200_000L // monotonic clock 2 hours ahead of wall clock
        val clockFail = uc.execute(
            owner,
            CheckoutCartInput(
                cartId = cartId,
                checkoutAttemptId = "att-clock",
                payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(144_000L)))
            )
        )
        assertTrue(clockFail is DomainResult.Failure)
        assertEquals(ErrorCode.CLOCK_ANOMALY, (clockFail as DomainResult.Failure).code)
        monotonicWallTime = null

        // Revoked CREATE_SALE permission override for Cashier rejected
        database.tenantCoreDao().insertPermission(
            UserPermissionEntity("perm-1", tenantA.value, cashierA.value, InventoryCostConstants.PERMISSION_CREATE_SALE, 0, ownerA.value, now)
        )
        val cashierRevoked = uc.execute(
            cashierSession(),
            CheckoutCartInput(
                cartId = cartId,
                checkoutAttemptId = "att-perm-revoked",
                payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(144_000L)))
            )
        )
        assertTrue(cashierRevoked is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (cashierRevoked as DomainResult.Failure).code)
    }

    @Test
    fun cashierCheckoutWithoutOpenSessionRejected() = runBlocking {
        val cashier = cashierSession()
        val cartId = setupSampleCart(ownerSession())
        val uc = CheckoutCartUseCase(checkoutRepo())

        val res = uc.execute(
            cashier,
            CheckoutCartInput(
                cartId = cartId,
                checkoutAttemptId = "att-cashier-nosession",
                payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(144_000L)))
            )
        )
        assertTrue(res is DomainResult.Failure)
        assertEquals(ErrorCode.SESSION_INVALID, (res as DomainResult.Failure).code)
    }

    @Test
    fun cashierCheckoutWhenOtherCashierHasOpenSessionRejected() = runBlocking {
        val cashierAUser = cashierSession()
        val cashierBUser = SessionContext(
            tenantId = tenantA,
            userId = UserId("cashier-b"),
            role = UserRole.CASHIER,
            deviceId = deviceA,
            licenseState = cashierAUser.licenseState,
            effectivePermissions = cashierAUser.effectivePermissions,
            isAuthenticated = true
        )
        database.tenantCoreDao().insertUser(AppUserEntity("cashier-b", tenantA.value, "Kasir B", UserRole.CASHIER, 1, now, now))

        val cashRepo = RoomCashSessionRepository(database, clock)
        val openRes = OpenCashSessionUseCase(cashRepo).execute(
            cashierBUser,
            OpenCashSessionInput(openingCash = Rupiah(50_000L))
        )
        assertTrue(openRes is DomainResult.Success)

        val cartId = setupSampleCart(ownerSession())
        val uc = CheckoutCartUseCase(checkoutRepo())

        val res = uc.execute(
            cashierAUser,
            CheckoutCartInput(
                cartId = cartId,
                checkoutAttemptId = "att-cashier-other-open",
                payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(144_000L)))
            )
        )
        assertTrue(res is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (res as DomainResult.Failure).code)
    }

    @Test
    fun cashierCheckoutWithCashPaymentRecordsSaleCashMovement() = runBlocking {
        val cashier = cashierSession()
        val cashRepo = RoomCashSessionRepository(database, clock)
        val openRes = OpenCashSessionUseCase(cashRepo).execute(
            cashier,
            OpenCashSessionInput(openingCash = Rupiah(100_000L))
        ) as DomainResult.Success
        val sessionId = openRes.data.id

        val cartId = setupSampleCart(ownerSession())
        val uc = CheckoutCartUseCase(checkoutRepo())

        val res = uc.execute(
            cashier,
            CheckoutCartInput(
                cartId = cartId,
                checkoutAttemptId = "att-cashier-cash-ok",
                payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(144_000L)))
            )
        )
        assertTrue(res is DomainResult.Success)

        val sessionSummary = (GetCashSessionSummaryUseCase(cashRepo).execute(cashier, sessionId) as DomainResult.Success).data
        assertEquals(1, sessionSummary.movements.size)
        assertEquals(CashMovementCategory.SALE_CASH, sessionSummary.movements[0].category)
        assertEquals(144_000L, sessionSummary.movements[0].amount.amount)
        assertEquals(144_000L, sessionSummary.cashSalesTotal.amount)
    }

    @Test
    fun cashierCheckoutWithTransferOrQrisDoesNotRecordCashMovement() = runBlocking {
        val cashier = cashierSession()
        val cashRepo = RoomCashSessionRepository(database, clock)
        val openRes = OpenCashSessionUseCase(cashRepo).execute(
            cashier,
            OpenCashSessionInput(openingCash = Rupiah(100_000L))
        ) as DomainResult.Success
        val sessionId = openRes.data.id

        val cartId = setupSampleCart(ownerSession())
        val uc = CheckoutCartUseCase(checkoutRepo())

        val res = uc.execute(
            cashier,
            CheckoutCartInput(
                cartId = cartId,
                checkoutAttemptId = "att-cashier-transfer-ok",
                payments = listOf(PaymentLineInput(PaymentMethod.TRANSFER, Rupiah(144_000L), "TRF-99"))
            )
        )
        assertTrue(res is DomainResult.Success)

        val sessionSummary = (GetCashSessionSummaryUseCase(cashRepo).execute(cashier, sessionId) as DomainResult.Success).data
        assertTrue(sessionSummary.movements.isEmpty())
        assertEquals(0L, sessionSummary.cashSalesTotal.amount)
        assertEquals(144_000L, sessionSummary.transferSalesTotal.amount)
    }
}
