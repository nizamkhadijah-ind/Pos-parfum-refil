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
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.cart.AddCartLineInput
import com.sumberbarokah.posparfumrefill.domain.cart.AddCartLineUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.GetOrCreateActiveCartUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.CashMovementCategory
import com.sumberbarokah.posparfumrefill.domain.cash.CashMovementDirection
import com.sumberbarokah.posparfumrefill.domain.cash.CashSessionConstants
import com.sumberbarokah.posparfumrefill.domain.cash.CloseCashSessionInput
import com.sumberbarokah.posparfumrefill.domain.cash.CloseCashSessionUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.GetCashSessionSummaryUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.OpenCashSessionInput
import com.sumberbarokah.posparfumrefill.domain.cash.OpenCashSessionUseCase
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutCartInput
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutCartUseCase
import com.sumberbarokah.posparfumrefill.domain.checkout.SaleTransactionStatus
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
import com.sumberbarokah.posparfumrefill.domain.refund.CreateRefundInput
import com.sumberbarokah.posparfumrefill.domain.refund.CreateRefundUseCase
import com.sumberbarokah.posparfumrefill.domain.refund.GetRefundableTransactionDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.refund.ListOpenCashSessionsForRefundUseCase
import com.sumberbarokah.posparfumrefill.domain.refund.RefundConstants
import com.sumberbarokah.posparfumrefill.domain.refund.RefundLineInput
import com.sumberbarokah.posparfumrefill.domain.refund.RefundMode
import com.sumberbarokah.posparfumrefill.domain.refund.RefundPaymentInput
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
class RoomRefundRepositoryTest {

    private lateinit var context: Context
    private lateinit var dbFile: File
    private lateinit var database: PosParfumDatabase
    private var now = 1_767_000_000_000L
    private var seqCounter = 0
    private val clock = ClockProvider { now }

    private val tenantA = TenantId("tenant-rfd-a")
    private val tenantB = TenantId("tenant-rfd-b")
    private val ownerA = UserId("owner-rfd-a")
    private val cashierA = UserId("cashier-rfd-a")
    private val ownerB = UserId("owner-rfd-b")
    private val cashierB = UserId("cashier-rfd-b")
    private val deviceA = DeviceId("device-rfd-a")
    private val deviceB = DeviceId("device-rfd-b")

    private val fragranceProdId = ProductId("prod-rfd-oud")
    private val bottleProdId = ProductId("prod-rfd-bottle")
    private val bagProdId = ProductId("prod-rfd-bag")

    private val invSeedId = InventoryItemId("inv-rfd-seed")
    private val invAlcoholId = InventoryItemId("inv-rfd-alc")
    private val invBottleId = InventoryItemId("inv-rfd-bottle")
    private val invBagId = InventoryItemId("inv-rfd-bag")
    private val recipeId = "recipe-rfd-1"

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        dbFile = context.getDatabasePath("t11_refund_test.db")
        dbFile.parentFile?.mkdirs()
        dbFile.delete()
        database = Room.databaseBuilder(context, PosParfumDatabase::class.java, dbFile.name)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .allowMainThreadQueries()
            .build()

        val core = database.tenantCoreDao()
        val catalog = database.catalogStockCoreDao()
        val onboarding = database.onboardingLicenseDao()
        val t05 = database.t05CatalogRecipeDao()

        core.insertTenant(TenantEntity(tenantA.value, "TK-RA", "Toko Refund A", "Owner A", "08111", TenantStatus.ACTIVE, now, now, now))
        core.insertUser(AppUserEntity(ownerA.value, tenantA.value, "Owner A", UserRole.OWNER, 1, now, now))
        core.insertUser(AppUserEntity(cashierA.value, tenantA.value, "Kasir A", UserRole.CASHIER, 1, now, now))
        onboarding.insertStoreProfile(StoreProfileEntity("sp-ra", tenantA.value, "Jl. Refund 1", "08123", "08123", "Toko A", now, now))
        onboarding.insertDeviceBinding(DeviceBindingEntity("db-ra", tenantA.value, deviceA.value, "ACTIVE", now, null, "AUTH-A", now))
        onboarding.insertLicenseState(
            LicenseStateEntity(
                id = "lic-ra",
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

        core.insertTenant(TenantEntity(tenantB.value, "TK-RB", "Toko Refund B", "Owner B", "08222", TenantStatus.ACTIVE, now, now, now))
        core.insertUser(AppUserEntity(ownerB.value, tenantB.value, "Owner B", UserRole.OWNER, 1, now, now))
        core.insertUser(AppUserEntity(cashierB.value, tenantB.value, "Kasir B", UserRole.CASHIER, 1, now, now))
        onboarding.insertStoreProfile(StoreProfileEntity("sp-rb", tenantB.value, "Jl. Refund 2", "08222", "08222", "Toko B", now, now))
        onboarding.insertDeviceBinding(DeviceBindingEntity("db-rb", tenantB.value, deviceB.value, "ACTIVE", now, null, "AUTH-B", now))
        onboarding.insertLicenseState(
            LicenseStateEntity(
                id = "lic-rb",
                tenantId = tenantB.value,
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

        catalog.insertProduct(ProductCatalogEntity(fragranceProdId.value, tenantA.value, "FRAGRANCE", "Oud Royal", "House A", 1, now, now))
        catalog.insertProduct(ProductCatalogEntity(bottleProdId.value, tenantA.value, "BOTTLE", "Botol Kaca 30ml", "Lokal", 1, now, now))
        catalog.insertProduct(ProductCatalogEntity(bagProdId.value, tenantA.value, "PERFUME_BAG", "Tas Beludru", "Lokal", 1, now, now))

        catalog.insertInventoryItem(InventoryItemEntity(invSeedId.value, tenantA.value, fragranceProdId.value, "Bibit Oud", "SEED", "ML", 1, 1, now, now))
        catalog.insertInventoryItem(InventoryItemEntity(invAlcoholId.value, tenantA.value, null, "Alkohol Absol", "ALCOHOL", "ML", 1, 1, now, now))
        catalog.insertInventoryItem(InventoryItemEntity(invBottleId.value, tenantA.value, bottleProdId.value, "Botol Kaca 30ml", "BOTTLE", "UNIT", 0, 1, now, now))
        catalog.insertInventoryItem(InventoryItemEntity(invBagId.value, tenantA.value, bagProdId.value, "Tas Beludru", "PERFUME_BAG", "UNIT", 0, 1, now, now))

        catalog.insertItemPricing(ItemPricingEntity("pr-rfd-seed", tenantA.value, fragranceProdId.value, invSeedId.value, "SEED_SELL_PER_ML", 3_000L, now - 1000L, null, 1, now))
        catalog.insertItemPricing(ItemPricingEntity("pr-rfd-bottle", tenantA.value, bottleProdId.value, invBottleId.value, "UNIT_SELL", 10_000L, now - 1000L, null, 1, now))
        catalog.insertItemPricing(ItemPricingEntity("pr-rfd-bag", tenantA.value, bagProdId.value, invBagId.value, "UNIT_SELL", 5_000L, now - 1000L, null, 1, now))

        t05.insertRecipe(RefillRecipeEntity(recipeId, tenantA.value, "Standar 50:50", 1, 1, ownerA.value, now))
        t05.insertRecipeComponents(
            listOf(
                RecipeComponentEntity("rc-rfd-1", tenantA.value, recipeId, invSeedId.value, 50, 1),
                RecipeComponentEntity("rc-rfd-2", tenantA.value, recipeId, invAlcoholId.value, 50, 2)
            )
        )

        catalog.insertPurchase(PurchaseEntity("pur-rfd", tenantA.value, "PO-RFD", null, null, now, 0L, null, ownerA.value, now, "POSTED"))
        insertBatch("batch-rfd-seed", invSeedId.value, "ML", 200, 100_000L, now - 10_000L)
        insertBatch("batch-rfd-alc", invAlcoholId.value, "ML", 200, 20_000L, now - 10_000L)
        insertBatch("batch-rfd-bot", invBottleId.value, "UNIT", 10, 30_000L, now - 10_000L)
        insertBatch("batch-rfd-bag", invBagId.value, "UNIT", 10, 10_000L, now - 10_000L)
    }

    @After
    fun tearDown() {
        database.close()
        dbFile.delete()
    }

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
        val plId = "pl-$id"
        database.catalogStockCoreDao().insertPurchaseLine(
            PurchaseLineEntity(plId, tenantA.value, "pur-rfd", invItemId, qty, unitType, totalCost, 0L, totalCost, receivedAt)
        )
        database.catalogStockCoreDao().insertInventoryBatch(
            InventoryBatchEntity(id, tenantA.value, invItemId, plId, receivedAt, null, qty, qty, unitType, totalCost, scaled, totalCost, receivedAt)
        )
    }

    private fun ownerSession(tenantId: TenantId = tenantA): SessionContext = SessionContext(
        tenantId = tenantId,
        userId = if (tenantId == tenantA) ownerA else ownerB,
        role = UserRole.OWNER,
        deviceId = if (tenantId == tenantA) deviceA else deviceB,
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION", "LOCAL_CATALOG"),
            verifiedAtEpochMillis = now
        ),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.OWNER),
        isAuthenticated = true
    )

    private fun cashierSession(tenantId: TenantId = tenantA): SessionContext = SessionContext(
        tenantId = tenantId,
        userId = if (tenantId == tenantA) cashierA else cashierB,
        role = UserRole.CASHIER,
        deviceId = if (tenantId == tenantA) deviceA else deviceB,
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION", "LOCAL_CATALOG"),
            verifiedAtEpochMillis = now
        ),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.CASHIER),
        isAuthenticated = true
    )

    private fun cashRepo() = RoomCashSessionRepository(database, clock)
    private fun checkoutRepo() = RoomCheckoutRepository(database, clock)
    private fun refundRepo(hook: (suspend (String) -> Unit)? = null) = RoomRefundRepository(
        database = database,
        clockProvider = clock,
        onBeforeCommitHookForTest = hook
    )

    private suspend fun openCashSession(session: SessionContext, openingCash: Long = 100_000L): String {
        val seq = ++seqCounter
        val res = OpenCashSessionUseCase(cashRepo()).execute(
            session,
            OpenCashSessionInput(Rupiah(openingCash), "open-${session.tenantId.value}-${session.userId.value}-$now-$seq")
        )
        assertTrue("Expected cash session OPEN: $res", res is DomainResult.Success)
        return (res as DomainResult.Success).data.id
    }

    /**
     * Membuat transaksi settled berisi:
     * - 2 Botol Kaca 30ml @ Rp 10.000 = Rp 20.000 (BOTTLE)
     * - 1 Refill Oud Royal 30ml (15ml bibit @ Rp 3.000 = Rp 45.000) (REFILL)
     * Opsional: diskon persentase.
     */
    private suspend fun createSettledSale(
        cashierSession: SessionContext,
        bottleQty: Int = 2,
        includeRefill: Boolean = true,
        paymentMethod: PaymentMethod = PaymentMethod.CASH,
        discountPercent: Int? = null
    ): Triple<String, Long, Map<SaleItemType, String>> {
        val cartRepo = RoomCartRepository(database)
        val cart = (GetOrCreateActiveCartUseCase(cartRepo, clock).execute(cashierSession) as DomainResult.Success).data
        val addLine = AddCartLineUseCase(cartRepo, clock)
        addLine.execute(
            cashierSession,
            AddCartLineInput(
                cartId = cart.id,
                productId = bottleProdId,
                inventoryItemId = invBottleId,
                itemType = SaleItemType.BOTTLE,
                quantity = bottleQty,
                unitPriceSnapshot = Rupiah(10_000L)
            )
        )
        if (includeRefill) {
            addLine.execute(
                cashierSession,
                AddCartLineInput(
                    cartId = cart.id,
                    productId = fragranceProdId,
                    inventoryItemId = invSeedId,
                    itemType = SaleItemType.REFILL,
                    quantity = 1,
                    unitPriceSnapshot = Rupiah(3_000L),
                    recipeId = RecipeId(recipeId),
                    containerCapacityMl = 30,
                    actualFillMl = 30
                )
            )
        }
        val gross = bottleQty * 10_000L + if (includeRefill) 90_000L else 0L
        var discountPolicyId: String? = null
        var expectedNet = gross
        if (discountPercent != null) {
            val discId = "disc-$now-$discountPercent"
            database.discountDao().insertPolicy(
                DiscountPolicyEntity(
                    id = discId,
                    tenantId = tenantA.value,
                    name = "Promo $discountPercent%",
                    discountType = DiscountType.PERCENTAGE.name,
                    value = discountPercent.toLong(),
                    conditionsJson = DiscountConditionsCodec.encodeConditions(
                        DiscountConditions(scope = DiscountTargetScope.ALL_SUPPORTED_ITEMS)
                    ),
                    startsAt = now - 10_000L,
                    endsAt = now + 86_400_000L,
                    isActive = 1,
                    createdBy = ownerA.value,
                    createdAt = now - 10_000L
                )
            )
            discountPolicyId = discId
            expectedNet = gross - (gross * discountPercent / 100L)
        }

        val checkoutRes = CheckoutCartUseCase(checkoutRepo()).execute(
            cashierSession,
            CheckoutCartInput(
                cartId = cart.id,
                checkoutAttemptId = "chk-${now}-${++seqCounter}-${cart.id}",
                selectedDiscountPolicyId = discountPolicyId,
                payments = listOf(PaymentLineInput(paymentMethod, Rupiah(expectedNet)))
            )
        )
        assertTrue("Expected checkout settled: $checkoutRes", checkoutRes is DomainResult.Success)
        val settled = (checkoutRes as DomainResult.Success).data
        val lines = database.checkoutDao().getSaleLinesByTransaction(tenantA.value, settled.transactionId)
        val lineMap = lines.associate { SaleItemType.valueOf(it.itemType) to it.id }
        return Triple(settled.transactionId, settled.grandTotal.amount, lineMap)
    }

    @Test
    fun tc066_cashierRejectedInUseCaseAndRepository_andBlankReasonAndCrossTenantRejected() = runBlocking {
        val csId = openCashSession(cashierSession(), openingCash = 100_000L)
        val (txId, grandTotal, lineMap) = createSettledSale(cashierSession(), bottleQty = 1, includeRefill = false)
        val bottleLineId = lineMap.getValue(SaleItemType.BOTTLE)
        val repo = refundRepo()
        val useCase = CreateRefundUseCase(repo)

        val cashierInput = CreateRefundInput(
            transactionId = txId,
            mode = RefundMode.FULL,
            lines = listOf(RefundLineInput(bottleLineId, 1)),
            payments = listOf(RefundPaymentInput(PaymentMethod.CASH, Rupiah(grandTotal))),
            reason = "Kasir coba refund",
            idempotencyKey = "rfd-cashier-uc",
            cashSessionId = csId
        )

        val ucFail = useCase.execute(cashierSession(), cashierInput)
        assertTrue(ucFail is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (ucFail as DomainResult.Failure).code)

        val repoFail = repo.createRefund(cashierSession(), cashierInput.copy(idempotencyKey = "rfd-cashier-repo"))
        assertTrue(repoFail is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (repoFail as DomainResult.Failure).code)

        val blankReason = useCase.execute(ownerSession(), cashierInput.copy(reason = "  ", idempotencyKey = "rfd-blank"))
        assertTrue(blankReason is DomainResult.Failure)
        assertEquals(ErrorCode.FIELD_REQUIRED, (blankReason as DomainResult.Failure).code)

        val crossTenant = useCase.execute(ownerSession(tenantB), cashierInput.copy(idempotencyKey = "rfd-cross"))
        assertTrue(crossTenant is DomainResult.Failure)
        assertEquals(ErrorCode.TENANT_MISMATCH, (crossTenant as DomainResult.Failure).code)

        assertTrue(database.refundDao().getRefundsForTransaction(tenantA.value, txId).isEmpty())
    }

    @Test
    fun tc067_snapshotPricingAndDiscountPreservedEvenAfterCatalogChanges_andFreeAmountRejected() = runBlocking {
        val csId = openCashSession(cashierSession(), openingCash = 100_000L)
        // 2 botol @10.000 = 20.000 + refill 45.000 = 65.000, diskon 10% -> total 58.500
        // Alokasi diskon botol = 2.000 -> net botol = 18.000 (9.000/botol)
        val (txId, _, lineMap) = createSettledSale(cashierSession(), bottleQty = 2, includeRefill = true, discountPercent = 10)
        val bottleLineId = lineMap.getValue(SaleItemType.BOTTLE)

        // Ubah harga jual katalog setelah transaksi selesai
        database.catalogStockCoreDao().insertItemPricing(
            ItemPricingEntity("pr-rfd-bottle-new", tenantA.value, bottleProdId.value, invBottleId.value, "UNIT_SELL", 99_000L, now + 500L, null, 1, now + 500L)
        )

        val repo = refundRepo()
        val detail = (GetRefundableTransactionDetailUseCase(repo).execute(ownerSession(), txId) as DomainResult.Success).data
        val bottleSummary = detail.lines.first { it.saleLineId == bottleLineId }
        assertEquals(18_000L, bottleSummary.netTotalSnapshot.amount)

        // Nominal bebas yang tidak cocok dengan snapshot wajib ditolak
        val tampered = repo.createRefund(
            ownerSession(),
            CreateRefundInput(
                transactionId = txId,
                mode = RefundMode.PARTIAL,
                lines = listOf(RefundLineInput(bottleLineId, 1)),
                payments = listOf(RefundPaymentInput(PaymentMethod.CASH, Rupiah(9_000L))),
                reason = "Uji nominal bebas",
                idempotencyKey = "rfd-tamper-amt",
                cashSessionId = csId,
                amountIdrCheck = 99_000L
            )
        )
        assertTrue(tampered is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (tampered as DomainResult.Failure).code)

        // Refund 1 botol harus tetap menggunakan snapshot Rp 9.000 (bukan harga baru Rp 99.000)
        val ok = repo.createRefund(
            ownerSession(),
            CreateRefundInput(
                transactionId = txId,
                mode = RefundMode.PARTIAL,
                lines = listOf(RefundLineInput(bottleLineId, 1)),
                payments = listOf(RefundPaymentInput(PaymentMethod.CASH, Rupiah(9_000L))),
                reason = "Retur 1 botol",
                idempotencyKey = "rfd-snapshot-ok",
                cashSessionId = csId
            )
        )
        assertTrue("Expected snapshot refund success: $ok", ok is DomainResult.Success)
        val record = (ok as DomainResult.Success).data
        assertEquals(9_000L, record.totalAmount.amount)
        assertEquals(1_000L, record.lines.first().allocatedDiscountRefund.amount)
        assertEquals(SaleTransactionStatus.PARTIALLY_REFUNDED, record.updatedTransactionStatus)
    }

    @Test
    fun tc068_cumulativePartialRefundsTransitionStatusAndPreserveOriginalRows() = runBlocking {
        openCashSession(cashierSession(), openingCash = 100_000L)
        val (txId, grandTotal, lineMap) = createSettledSale(
            cashierSession(),
            bottleQty = 2,
            includeRefill = false,
            paymentMethod = PaymentMethod.TRANSFER
        )
        val bottleLineId = lineMap.getValue(SaleItemType.BOTTLE)
        val origTx = database.refundDao().getSaleTransactionById(tenantA.value, txId)!!
        val origPayments = database.checkoutDao().getPaymentsByTransaction(tenantA.value, txId)

        val repo = refundRepo()
        val r1 = repo.createRefund(
            ownerSession(),
            CreateRefundInput(
                transactionId = txId,
                mode = RefundMode.PARTIAL,
                lines = listOf(RefundLineInput(bottleLineId, 1)),
                payments = listOf(RefundPaymentInput(PaymentMethod.TRANSFER, Rupiah(10_000L))),
                reason = "Refund botol pertama",
                idempotencyKey = "rfd-cum-1"
            )
        )
        assertTrue(r1 is DomainResult.Success)
        assertEquals(SaleTransactionStatus.PARTIALLY_REFUNDED, (r1 as DomainResult.Success).data.updatedTransactionStatus)

        // Coba refund 2 botol padahal sisa hanya 1
        val excess = repo.createRefund(
            ownerSession(),
            CreateRefundInput(
                transactionId = txId,
                mode = RefundMode.PARTIAL,
                lines = listOf(RefundLineInput(bottleLineId, 2)),
                payments = listOf(RefundPaymentInput(PaymentMethod.TRANSFER, Rupiah(20_000L))),
                reason = "Melebihi sisa",
                idempotencyKey = "rfd-cum-excess"
            )
        )
        assertTrue(excess is DomainResult.Failure)

        // Refund sisa 1 botol -> status REFUNDED
        val r2 = repo.createRefund(
            ownerSession(),
            CreateRefundInput(
                transactionId = txId,
                mode = RefundMode.PARTIAL,
                lines = listOf(RefundLineInput(bottleLineId, 1)),
                payments = listOf(RefundPaymentInput(PaymentMethod.TRANSFER, Rupiah(10_000L))),
                reason = "Refund botol kedua",
                idempotencyKey = "rfd-cum-2"
            )
        )
        assertTrue(r2 is DomainResult.Success)
        assertEquals(SaleTransactionStatus.REFUNDED, (r2 as DomainResult.Success).data.updatedTransactionStatus)

        // Transaksi & payment asal tidak berubah selain status
        val afterTx = database.refundDao().getSaleTransactionById(tenantA.value, txId)!!
        assertEquals(origTx.grandTotal, afterTx.grandTotal)
        assertEquals(origTx.grossTotal, afterTx.grossTotal)
        assertEquals(grandTotal, afterTx.grandTotal)
        assertEquals(SaleTransactionStatus.REFUNDED.name, afterTx.status)
        val afterPayments = database.checkoutDao().getPaymentsByTransaction(tenantA.value, txId)
        assertEquals(origPayments, afterPayments)
    }

    @Test
    fun tc069_splitPaymentCashMovementSyncedWithT10ExpectedCashWithoutDoubleCounting() = runBlocking {
        val csId = openCashSession(cashierSession(), openingCash = 100_000L)
        val otherTenantSessionId = openCashSession(cashierSession(tenantB), openingCash = 50_000L)

        // Transaksi CASH 110.000 -> expectedCash sebelum refund = 100.000 + 110.000 = 210.000
        val (txId, grandTotal, lineMap) = createSettledSale(
            cashierSession(),
            bottleQty = 2,
            includeRefill = true,
            paymentMethod = PaymentMethod.CASH
        )
        assertEquals(110_000L, grandTotal)

        val repo = refundRepo()
        val openList = (ListOpenCashSessionsForRefundUseCase(repo).execute(ownerSession()) as DomainResult.Success).data
        assertEquals(1, openList.size)
        assertEquals(csId, openList.first().sessionId)

        // Sesi tenant lain harus ditolak
        val wrongTenant = repo.createRefund(
            ownerSession(),
            CreateRefundInput(
                transactionId = txId,
                mode = RefundMode.FULL,
                lines = lineMap.values.map { RefundLineInput(it, 1) },
                payments = listOf(RefundPaymentInput(PaymentMethod.CASH, Rupiah(110_000L))),
                reason = "Sesi tenant lain",
                idempotencyKey = "rfd-other-tenant-cs",
                cashSessionId = otherTenantSessionId
            )
        )
        assertTrue(wrongTenant is DomainResult.Failure)
        assertEquals(ErrorCode.TENANT_MISMATCH, (wrongTenant as DomainResult.Failure).code)

        // Split refund: CASH 25.000 + TRANSFER 45.000 + QRIS 40.000 = 110.000
        val splitRes = repo.createRefund(
            ownerSession(),
            CreateRefundInput(
                transactionId = txId,
                mode = RefundMode.FULL,
                lines = emptyList(),
                payments = listOf(
                    RefundPaymentInput(PaymentMethod.CASH, Rupiah(25_000L)),
                    RefundPaymentInput(PaymentMethod.TRANSFER, Rupiah(45_000L), referenceNote = "BCA-123"),
                    RefundPaymentInput(PaymentMethod.QRIS, Rupiah(40_000L), referenceNote = "QR-999")
                ),
                reason = "Split refund campuran",
                idempotencyKey = "rfd-split-ok",
                cashSessionId = csId
            )
        )
        assertTrue("Expected split refund ok: $splitRes", splitRes is DomainResult.Success)
        val refund = (splitRes as DomainResult.Success).data
        val cashPay = refund.payments.single { it.method == PaymentMethod.CASH }

        // Verifikasi cash_movement hanya 1 baris untuk CASH, bukan untuk TRANSFER/QRIS
        val movements = database.cashSessionDao().getCashMovementsForSession(tenantA.value, csId)
        val refundMovements = movements.filter { it.category == CashMovementCategory.REFUND_CASH.name }
        assertEquals(1, refundMovements.size)
        assertEquals(CashMovementDirection.OUT.name, refundMovements.first().direction)
        assertEquals(25_000L, refundMovements.first().amount)
        assertEquals(CashSessionConstants.REF_TYPE_REFUND_PAYMENT, refundMovements.first().referenceType)
        assertEquals(cashPay.id, refundMovements.first().referenceId)
        assertEquals(ownerA.value, refundMovements.first().actorUserId)
        assertEquals(ownerA.value, refundMovements.first().approvedBy)

        // Verifikasi integrasi T10: expectedCash = 100.000 + 110.000 - 25.000 = 185.000 (bukan 160.000!)
        val summaryRes = GetCashSessionSummaryUseCase(cashRepo()).execute(ownerSession(), csId)
        assertTrue(summaryRes is DomainResult.Success)
        val summary = (summaryRes as DomainResult.Success).data
        assertEquals(25_000L, summary.cashRefundsTotal.amount)
        assertEquals(185_000L, summary.expectedCash.amount)

        // Sesi CLOSED harus ditolak untuk refund tunai baru
        val closeRes = CloseCashSessionUseCase(cashRepo()).execute(
            cashierSession(),
            CloseCashSessionInput(csId, Rupiah(185_000L), null, "close-cs-rfd")
        )
        assertTrue(closeRes is DomainResult.Success)
        val (tx2Id, tx2Total, _) = run {
            val cs2 = openCashSession(cashierSession(), openingCash = 50_000L)
            assertTrue(cs2.isNotBlank())
            createSettledSale(cashierSession(), bottleQty = 1, includeRefill = false, paymentMethod = PaymentMethod.CASH)
        }
        val closedSessionFail = repo.createRefund(
            ownerSession(),
            CreateRefundInput(
                transactionId = tx2Id,
                mode = RefundMode.FULL,
                lines = emptyList(),
                payments = listOf(RefundPaymentInput(PaymentMethod.CASH, Rupiah(tx2Total))),
                reason = "Pakai sesi lama CLOSED",
                idempotencyKey = "rfd-closed-cs",
                cashSessionId = csId
            )
        )
        assertTrue(closedSessionFail is DomainResult.Failure)
        assertEquals(ErrorCode.SESSION_INVALID, (closedSessionFail as DomainResult.Failure).code)
    }

    @Test
    fun tc070_physicalRestockAppendsLedgerAndRestoresBatch_whileRefillDoesNotRestock() = runBlocking {
        val csId = openCashSession(cashierSession(), openingCash = 100_000L)
        val (txId, _, lineMap) = createSettledSale(cashierSession(), bottleQty = 2, includeRefill = true, paymentMethod = PaymentMethod.CASH)
        val bottleLineId = lineMap.getValue(SaleItemType.BOTTLE)
        val refillLineId = lineMap.getValue(SaleItemType.REFILL)

        val batchBefore = database.catalogStockCoreDao().getInventoryBatch(tenantA.value, "batch-rfd-bot")!!
        assertEquals(8, batchBefore.remainingQuantity)
        assertEquals(24_000L, batchBefore.remainingAcquisitionCostTotal)
        val seedBefore = database.catalogStockCoreDao().getInventoryBatch(tenantA.value, "batch-rfd-seed")!!
        val oldBottleLedgers = database.catalogStockCoreDao().getInventoryLedgersByReference(
            tenantA.value,
            RoomCheckoutRepository.REFERENCE_TYPE_SALE_LINE,
            bottleLineId
        )

        val repo = refundRepo()
        // Tolak restock bahan REFILL
        val refillFail = repo.createRefund(
            ownerSession(),
            CreateRefundInput(
                transactionId = txId,
                mode = RefundMode.PARTIAL,
                lines = listOf(RefundLineInput(refillLineId, 1, restockApproved = true, restockQuantity = 1)),
                payments = listOf(RefundPaymentInput(PaymentMethod.CASH, Rupiah(90_000L))),
                reason = "Coba kembalikan refill",
                idempotencyKey = "rfd-refill-no-restock",
                cashSessionId = csId
            )
        )
        assertTrue(refillFail is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (refillFail as DomainResult.Failure).code)

        // Restock 1 botol layak jual (dari 2 botol yang direfund)
        val ok = repo.createRefund(
            ownerSession(),
            CreateRefundInput(
                transactionId = txId,
                mode = RefundMode.PARTIAL,
                lines = listOf(RefundLineInput(bottleLineId, 1, restockApproved = true, restockQuantity = 1)),
                payments = listOf(RefundPaymentInput(PaymentMethod.CASH, Rupiah(10_000L))),
                reason = "1 botol utuh layak jual",
                idempotencyKey = "rfd-restock-bot-1",
                cashSessionId = csId
            )
        )
        assertTrue(ok is DomainResult.Success)
        val refundLineId = (ok as DomainResult.Success).data.lines.first().id

        val batchAfter = database.catalogStockCoreDao().getInventoryBatch(tenantA.value, "batch-rfd-bot")!!
        assertEquals(9, batchAfter.remainingQuantity)
        assertEquals(27_000L, batchAfter.remainingAcquisitionCostTotal)

        // Ledger lama tidak berubah; ledger baru REFUND_RETURN ditambahkan
        val oldBottleLedgersAfter = database.catalogStockCoreDao().getInventoryLedgersByReference(
            tenantA.value,
            RoomCheckoutRepository.REFERENCE_TYPE_SALE_LINE,
            bottleLineId
        )
        assertEquals(oldBottleLedgers, oldBottleLedgersAfter)

        val returnLedgers = database.catalogStockCoreDao().getInventoryLedgersByReference(
            tenantA.value,
            RefundConstants.REF_TYPE_REFUND_LINE,
            refundLineId
        )
        assertEquals(1, returnLedgers.size)
        assertEquals(RefundConstants.LEDGER_MOVEMENT_REFUND_RETURN, returnLedgers.first().movementType)
        assertEquals(1, returnLedgers.first().quantityDelta)
        assertEquals("batch-rfd-bot", returnLedgers.first().batchId)

        // Bibit refill tidak tersentuh
        val seedAfter = database.catalogStockCoreDao().getInventoryBatch(tenantA.value, "batch-rfd-seed")!!
        assertEquals(seedBefore.remainingQuantity, seedAfter.remainingQuantity)
    }

    @Test
    fun idempotencyReplayAndConflict_andAtomicRollbackLeaveZeroPartialRows() = runBlocking {
        val csId = openCashSession(cashierSession(), openingCash = 100_000L)
        val (txId, grandTotal, lineMap) = createSettledSale(cashierSession(), bottleQty = 2, includeRefill = false, paymentMethod = PaymentMethod.CASH)
        val bottleLineId = lineMap.getValue(SaleItemType.BOTTLE)

        // 1. Atomic rollback via hook before commit
        val failingRepo = refundRepo(hook = { throw IllegalStateException("Simulated crash before commit") })
        var caught = false
        try {
            failingRepo.createRefund(
                ownerSession(),
                CreateRefundInput(
                    transactionId = txId,
                    mode = RefundMode.PARTIAL,
                    lines = listOf(RefundLineInput(bottleLineId, 1, restockApproved = true, restockQuantity = 1)),
                    payments = listOf(RefundPaymentInput(PaymentMethod.CASH, Rupiah(10_000L))),
                    reason = "Uji rollback atomik",
                    idempotencyKey = "rfd-rollback-1",
                    cashSessionId = csId
                )
            )
        } catch (_: IllegalStateException) {
            caught = true
        }
        assertTrue(caught)
        assertTrue(database.refundDao().getRefundsForTransaction(tenantA.value, txId).isEmpty())
        assertEquals(SaleTransactionStatus.SETTLED.name, database.refundDao().getSaleTransactionById(tenantA.value, txId)!!.status)
        assertEquals(8, database.catalogStockCoreDao().getInventoryBatch(tenantA.value, "batch-rfd-bot")!!.remainingQuantity)
        assertTrue(
            database.cashSessionDao().getCashMovementsForSession(tenantA.value, csId)
                .none { it.category == CashMovementCategory.REFUND_CASH.name }
        )

        // 2. Idempotency replay & conflict
        val repo = refundRepo()
        val input = CreateRefundInput(
            transactionId = txId,
            mode = RefundMode.FULL,
            lines = listOf(RefundLineInput(bottleLineId, 2)),
            payments = listOf(RefundPaymentInput(PaymentMethod.CASH, Rupiah(grandTotal))),
            reason = "Refund penuh idempoten",
            idempotencyKey = "rfd-idem-key-1",
            cashSessionId = csId
        )
        val first = repo.createRefund(ownerSession(), input)
        assertTrue(first is DomainResult.Success)
        val firstRecord = (first as DomainResult.Success).data
        assertFalse(firstRecord.isIdempotentReplay)

        val replay = repo.createRefund(ownerSession(), input)
        assertTrue(replay is DomainResult.Success)
        val replayRecord = (replay as DomainResult.Success).data
        assertTrue(replayRecord.isIdempotentReplay)
        assertEquals(firstRecord.id, replayRecord.id)
        assertEquals(1, database.refundDao().getRefundsForTransaction(tenantA.value, txId).size)

        val conflict = repo.createRefund(ownerSession(), input.copy(reason = "Alasan berbeda"))
        assertTrue(conflict is DomainResult.Failure)
        assertEquals(ErrorCode.IDEMPOTENCY_CONFLICT, (conflict as DomainResult.Failure).code)

        // Audit log tercatat
        val audits = database.cashSessionDao().getAuditLogsForObjectAction(
            tenantA.value,
            RefundConstants.AUDIT_OBJECT_REFUND,
            firstRecord.id,
            RefundConstants.AUDIT_ACTION_REFUND_CREATED
        )
        assertEquals(1, audits.size)
        assertNotNull(audits.first().entryHash)
    }
}
