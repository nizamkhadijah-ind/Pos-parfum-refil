package com.sumberbarokah.posparfumrefill.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CustomerProfileEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.DeviceBindingEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.DiscountPolicyEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryItemEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ItemPricingEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LicenseStateEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ProductCatalogEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.RecipeComponentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.RefillRecipeEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.StoreProfileEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.UserCredentialEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.UserPermissionEntity
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.cart.AddCartLineInput
import com.sumberbarokah.posparfumrefill.domain.cart.AddCartLineUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.GetOrCreateActiveCartUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.CashMovementCategory
import com.sumberbarokah.posparfumrefill.domain.cash.CashMovementDirection
import com.sumberbarokah.posparfumrefill.domain.cash.OpenCashSessionInput
import com.sumberbarokah.posparfumrefill.domain.cash.OpenCashSessionUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.RecordCashMovementInput
import com.sumberbarokah.posparfumrefill.domain.cash.RecordCashMovementUseCase
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutCartInput
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutCartUseCase
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountConditions
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountConditionsCodec
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountTargetScope
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountType
import com.sumberbarokah.posparfumrefill.domain.inventory.CreateStockAdjustmentInput
import com.sumberbarokah.posparfumrefill.domain.inventory.CreateStockAdjustmentUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.RecordPurchaseInput
import com.sumberbarokah.posparfumrefill.domain.inventory.RecordPurchaseLineInput
import com.sumberbarokah.posparfumrefill.domain.inventory.RecordPurchaseUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.StockAdjustmentCategory
import com.sumberbarokah.posparfumrefill.domain.inventory.StockAdjustmentDirection
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.ApproveNonSaleStockOutInput
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.ApproveNonSaleStockOutUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.NonSaleStockOutCategory
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.RequestNonSaleStockOutInput
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.RequestNonSaleStockOutUseCase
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
import com.sumberbarokah.posparfumrefill.domain.refund.RefundCalculator
import com.sumberbarokah.posparfumrefill.domain.refund.RefundLineInput
import com.sumberbarokah.posparfumrefill.domain.refund.RefundMode
import com.sumberbarokah.posparfumrefill.domain.refund.RefundPaymentInput
import com.sumberbarokah.posparfumrefill.domain.report.BasicReportPeriodBoundary
import com.sumberbarokah.posparfumrefill.domain.report.ReportConstants
import com.sumberbarokah.posparfumrefill.domain.report.advanced.AdvancedReportCalculator
import com.sumberbarokah.posparfumrefill.domain.report.advanced.AdvancedReportConstants
import com.sumberbarokah.posparfumrefill.domain.report.advanced.AdvancedReportQuery
import com.sumberbarokah.posparfumrefill.domain.report.advanced.GetAdvancedReportUseCase
import com.sumberbarokah.posparfumrefill.domain.report.advanced.ReorderUrgency
import com.sumberbarokah.posparfumrefill.domain.report.advanced.TrappedCapitalRawBreakdown
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.platform.security.Pbkdf2PinHasher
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
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Pengujian T23 (TC-107):
 * - Laporan stok & breakdown non-sale stock out (T18) + stock adjustment (IN/OUT)
 * - Produk & aroma terlaris/lambat terjual (setelah refund, mengecualikan transaksi batal)
 * - Informasi kedaluwarsa (expired, segera, aman, tanpa ED) & ambang hari dinamis
 * - Analisis pembelian ulang pelanggan (rate bps, walk-in terpisah) & rekomendasi restock stok
 * - Nilai modal tertahan (partisi saling lepas tanpa perhitungan ganda)
 * - Rekonsiliasi penuh FIFO, diskon, refund, biaya operasional, prive, dan non-sale loss
 * - Empty DB, isolasi tenant, otorisasi OWNER/CASHIER, & agregasi SQLite banyak transaksi.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class T23AdvancedReportTest {

    private lateinit var context: Context
    private lateinit var dbFile: File
    private lateinit var database: PosParfumDatabase
    private lateinit var pinHasher: Pbkdf2PinHasher

    private val zoneId = ZoneId.of("Asia/Jakarta")
    private var now = ZonedDateTime.of(2026, 12, 20, 10, 0, 0, 0, zoneId).toInstant().toEpochMilli()
    private val clock = ClockProvider { now }
    private val dayMs = AdvancedReportConstants.MILLIS_PER_DAY

    private val tenantA = TenantId("tenant-t23-a")
    private val ownerA = UserId("owner-t23-a")
    private val cashierA = UserId("cashier-t23-a")
    private val deviceA = DeviceId("dev-t23-a")
    private val ownerPin = "258147"

    private val tenantB = TenantId("tenant-t23-b")
    private val ownerB = UserId("owner-t23-b")
    private val deviceB = DeviceId("dev-t23-b")

    private val fragOudId = ProductId("prod-t23-oud")
    private val fragDeadId = ProductId("prod-t23-dead")
    private val bottleId = ProductId("prod-t23-bot")

    private val seedOudId = InventoryItemId("inv-t23-oud")
    private val seedDeadId = InventoryItemId("inv-t23-dead")
    private val alcId = InventoryItemId("inv-t23-alc")
    private val botItemId = InventoryItemId("inv-t23-bot")
    private val recipeOudId = "rec-t23-oud"

    private val custRepeatId = "cust-t23-repeat"
    private val custSingleId = "cust-t23-single"

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        dbFile = context.getDatabasePath("t23_adv_report_test.db")
        dbFile.parentFile?.mkdirs()
        dbFile.delete()
        database = Room.databaseBuilder(context, PosParfumDatabase::class.java, dbFile.name)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .allowMainThreadQueries()
            .build()
        pinHasher = Pbkdf2PinHasher()

        val core = database.tenantCoreDao()
        val onboarding = database.onboardingLicenseDao()
        val catalog = database.catalogStockCoreDao()
        val customerDao = database.customerDao()

        val hashed = (pinHasher.hashPin(ownerPin.toCharArray()) as DomainResult.Success).data

        // Tenant A setup
        core.insertTenant(TenantEntity(tenantA.value, "TK-T23A", "Toko T23 A", "Owner A", "081111", TenantStatus.ACTIVE, now, now, now))
        core.insertUser(AppUserEntity(ownerA.value, tenantA.value, "Owner A", UserRole.OWNER, 1, now, now))
        core.insertUser(AppUserEntity(cashierA.value, tenantA.value, "Kasir A", UserRole.CASHIER, 1, now, now))
        core.insertCredential(UserCredentialEntity("cred-a", tenantA.value, ownerA.value, hashed.pinHash, hashed.salt, hashed.kdfName, hashed.kdfParameters, 0, null, now))
        onboarding.insertStoreProfile(StoreProfileEntity("sp-a", tenantA.value, "Jl. Mawar", "081111", "081111", "Toko T23 A", now, now))
        onboarding.insertDeviceBinding(DeviceBindingEntity("db-a", tenantA.value, deviceA.value, "ACTIVE", now, null, "AUTH-A", now))
        onboarding.insertLicenseState(activeLicense("lic-a", tenantA.value))

        // Tenant B setup (for isolation test)
        core.insertTenant(TenantEntity(tenantB.value, "TK-T23B", "Toko T23 B", "Owner B", "082222", TenantStatus.ACTIVE, now, now, now))
        core.insertUser(AppUserEntity(ownerB.value, tenantB.value, "Owner B", UserRole.OWNER, 1, now, now))
        core.insertCredential(UserCredentialEntity("cred-b", tenantB.value, ownerB.value, hashed.pinHash, hashed.salt, hashed.kdfName, hashed.kdfParameters, 0, null, now))
        onboarding.insertStoreProfile(StoreProfileEntity("sp-b", tenantB.value, "Jl. Melati", "082222", "082222", "Toko T23 B", now, now))
        onboarding.insertDeviceBinding(DeviceBindingEntity("db-b", tenantB.value, deviceB.value, "ACTIVE", now, null, "AUTH-B", now))
        onboarding.insertLicenseState(activeLicense("lic-b", tenantB.value))

        // Catalog & Inventory Tenant A
        catalog.insertProduct(ProductCatalogEntity(fragOudId.value, tenantA.value, "FRAGRANCE", "Oud Royal", "Matrix", 1, now, now))
        catalog.insertProduct(ProductCatalogEntity(fragDeadId.value, tenantA.value, "FRAGRANCE", "Vetiver Dormant", "Matrix", 1, now, now))
        catalog.insertProduct(ProductCatalogEntity(bottleId.value, tenantA.value, "BOTTLE", "Botol 30ml", "Lokal", 1, now, now))

        catalog.insertInventoryItem(InventoryItemEntity(seedOudId.value, tenantA.value, fragOudId.value, "Bibit Oud Royal", "SEED", "ML", 1, 1, now, now))
        catalog.insertInventoryItem(InventoryItemEntity(seedDeadId.value, tenantA.value, fragDeadId.value, "Bibit Vetiver Dormant", "SEED", "ML", 1, 1, now, now))
        catalog.insertInventoryItem(InventoryItemEntity(alcId.value, tenantA.value, null, "Alkohol Absol", "ALCOHOL", "ML", 1, 1, now, now))
        catalog.insertInventoryItem(InventoryItemEntity(botItemId.value, tenantA.value, bottleId.value, "Botol 30ml", "BOTTLE", "UNIT", 0, 1, now, now))

        catalog.insertItemPricing(ItemPricingEntity("pr-a1", tenantA.value, fragOudId.value, seedOudId.value, "SEED_SELL_PER_ML", 4_000L, now - 10 * dayMs, null, 1, now))
        catalog.insertItemPricing(ItemPricingEntity("pr-a2", tenantA.value, fragDeadId.value, seedDeadId.value, "SEED_SELL_PER_ML", 3_000L, now - 10 * dayMs, null, 1, now))
        catalog.insertItemPricing(ItemPricingEntity("pr-a3", tenantA.value, bottleId.value, botItemId.value, "UNIT_SELL", 10_000L, now - 10 * dayMs, null, 1, now))

        // Recipe: 50% Oud, 50% Alcohol
        catalog.insertRecipe(RefillRecipeEntity(recipeOudId, tenantA.value, "Oud 50:50", 1, 1, ownerA.value, now))
        catalog.insertRecipeComponent(RecipeComponentEntity("rc-1", tenantA.value, recipeOudId, seedOudId.value, 50, 1))
        catalog.insertRecipeComponent(RecipeComponentEntity("rc-2", tenantA.value, recipeOudId, alcId.value, 50, 2))

        // Customers Tenant A
        customerDao.insertCustomer(CustomerProfileEntity(custRepeatId, tenantA.value, "CST-001", "Rani Loyal", "081234567890", null, 1, 1, null, now, now))
        customerDao.insertCustomer(CustomerProfileEntity(custSingleId, tenantA.value, "CST-002", "Budi Sekali", "081234567891", null, 0, 1, null, now, now))
        Unit
    }

    @After
    fun tearDown() {
        database.close()
        dbFile.delete()
    }

    private fun activeLicense(id: String, tenantId: String, recoveryMode: Int = 0) = LicenseStateEntity(
        id = id,
        tenantId = tenantId,
        planCode = PlanCode.PREMIUM,
        subscriptionStatus = SubscriptionStatus.ACTIVE,
        demoStartedAt = null,
        demoExpiresAt = null,
        paidPeriodStartedAt = now - dayMs,
        paidPeriodExpiresAt = now + 30 * dayMs,
        graceExpiresAt = now + 60 * dayMs,
        recoveryMode = recoveryMode,
        lastVerifiedAt = now,
        lastTrustedTime = now,
        lastSequence = 1L,
        lastPayload = null,
        lastSignature = null,
        clockAnomaly = 0,
        updatedAt = now
    )

    private fun ownerSession(
        tenant: TenantId = tenantA,
        user: UserId = ownerA,
        device: DeviceId = deviceA,
        permissions: Set<String> = PermissionCatalog.defaultPermissionsFor(UserRole.OWNER)
    ) = SessionContext(
        tenantId = tenant,
        userId = user,
        role = UserRole.OWNER,
        deviceId = device,
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf(
                "POS_TRANSACTION",
                "EXPORT_REPORT",
                "LOCAL_CATALOG",
                "STOCK_MANAGEMENT",
                "SHIFT_CASH_MANAGEMENT",
                "PROMOTIONS_AND_DISCOUNTS",
                "CUSTOMER_MANAGEMENT"
            ),
            verifiedAtEpochMillis = now
        ),
        effectivePermissions = permissions,
        isAuthenticated = true
    )

    private fun cashierSession() = SessionContext(
        tenantId = tenantA,
        userId = cashierA,
        role = UserRole.CASHIER,
        deviceId = deviceA,
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION"),
            verifiedAtEpochMillis = now
        ),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.CASHIER),
        isAuthenticated = true
    )

    private fun useCase(): GetAdvancedReportUseCase {
        val basicRepo = RoomBasicReportRepository(database, clock)
        val advRepo = RoomAdvancedReportRepository(database, basicRepo, clock)
        return GetAdvancedReportUseCase(advRepo)
    }

    @Test
    fun calculatorUnitChecks_trappedCapitalReorderAndBasisPoints() {
        assertEquals(5000, AdvancedReportCalculator.computeBasisPoints(1, 2))
        assertEquals("50,0%", AdvancedReportCalculator.formatBasisPointsPercent(5000))
        assertNull(AdvancedReportCalculator.computeBasisPoints(1, 0))
        assertEquals("—", AdvancedReportCalculator.formatBasisPointsPercent(null))
        assertEquals(10, AdvancedReportCalculator.computePeriodDaysInclusive(0L, 9L * dayMs))
        assertEquals(15L, AdvancedReportCalculator.computeNetComponentQuantity(30L, 2L, 1L))
        assertEquals(0L, AdvancedReportCalculator.computeNetComponentQuantity(30L, 2L, 2L))

        val trapped = AdvancedReportCalculator.computeTrappedCapital(
            TrappedCapitalRawBreakdown(
                totalInventoryValueIdr = 100_000L,
                expiredCostIdr = 10_000L,
                expiredBatchCount = 1,
                expiringSoonCostIdr = 20_000L,
                expiringSoonBatchCount = 1,
                slowMovingCostIdr = 30_000L,
                slowMovingBatchCount = 2,
                healthyActiveCostIdr = 40_000L,
                healthyActiveBatchCount = 3
            )
        )
        assertTrue(trapped.partitionReconciled)
        assertEquals(60_000L, trapped.totalTrappedCapital.amount)
        assertEquals(6000, trapped.trappedShareBasisPoints)

        val oosRec = AdvancedReportCalculator.computeReorderRecommendation(
            "i1", "Oud", "SEED", "ML", 0L, 30L, 10, 14, 30
        )!!
        assertEquals(ReorderUrgency.OUT_OF_STOCK, oosRec.urgency)
        assertEquals(90L, oosRec.suggestedReorderQuantity)

        val lowRec = AdvancedReportCalculator.computeReorderRecommendation(
            "i2", "Alkohol", "ALCOHOL", "ML", 20L, 30L, 10, 14, 30
        )!!
        assertEquals(ReorderUrgency.LOW_COVER, lowRec.urgency)
        assertEquals(6, lowRec.estimatedDaysOfCover)
        assertEquals(70L, lowRec.suggestedReorderQuantity)

        assertNull(
            AdvancedReportCalculator.computeReorderRecommendation(
                "i3", "Botol", "BOTTLE", "UNIT", 500L, 10L, 10, 14, 30
            )
        )
    }

    @Test
    fun tc107_emptyDatabaseReturnsZeroWithoutDummyFigures() = runBlocking {
        val (start, end) = BasicReportPeriodBoundary.toEpochRange(
            LocalDate.of(2026, 12, 1),
            LocalDate.of(2026, 12, 20),
            zoneId
        )
        val res = useCase().execute(ownerSession(), AdvancedReportQuery(start, end, asOfEpochMillis = now, zoneId = zoneId.id))
        assertTrue(res is DomainResult.Success)
        val s = (res as DomainResult.Success).data
        assertTrue(s.isEmptyDatabase)
        assertTrue(s.financial.isEmptyPeriod)
        assertTrue(s.reconciliation.financialFormulaReconciled)
        assertTrue(s.reconciliation.inventoryPartitionReconciled)
        assertEquals(0L, s.reconciliation.netSalesIdr)
        assertEquals(0L, s.reconciliation.totalHpp.amount)
        assertEquals(0L, s.reconciliation.currentInventoryValue.amount)
        assertEquals(0, s.stockReport.activeBatchCount)
        assertTrue(s.salesPerformance.bestSellingAromas.isEmpty())
        assertTrue(s.expiryReport.expiredBatches.isEmpty())
        assertNull(s.repeatPurchase.repeatRateBasisPoints)
        assertEquals(0L, s.trappedCapital.totalTrappedCapital.amount)
    }

    @Test
    fun tc107_fullEndToEndReconciliationExpiryRepeatPurchaseNonSaleAndTrappedCapital() = runBlocking {
        val baseNow = now
        val purchaseUc = RecordPurchaseUseCase(RoomPurchaseReceivingRepository(database, clock))
        // Batch 1: Bibit Oud 100ml @ 50.000 (500/ml), SAFE expiry (+90d from final now)
        // Batch 2: Bibit Vetiver Dormant 50ml @ 25.000 (500/ml), NO expiry (will have 0 sales -> SLOW_MOVING trapped capital)
        // Batch 3: Alkohol 100ml @ 10.000 (100/ml), EXPIRING_SOON (+10d from final now)
        // Batch 4: Botol 10 unit @ 40.000 (4.000/unit), NO expiry
        purchaseUc.execute(
            ownerSession(),
            RecordPurchaseInput(
                idempotencyKey = "po-t23-1",
                purchaseNumber = "PO-T23-1",
                supplierId = null,
                supplierNameSnapshot = null,
                purchaseAtEpochMillis = baseNow - 5 * dayMs,
                additionalCost = 0L,
                notes = "Stok awal T23",
                lines = listOf(
                    RecordPurchaseLineInput(seedOudId.value, 100, UnitType.ML, 50_000L, expiryDateEpochMillis = baseNow + 94 * dayMs),
                    RecordPurchaseLineInput(seedDeadId.value, 50, UnitType.ML, 25_000L, expiryDateEpochMillis = null),
                    RecordPurchaseLineInput(alcId.value, 100, UnitType.ML, 10_000L, expiryDateEpochMillis = baseNow + 14 * dayMs),
                    RecordPurchaseLineInput(botItemId.value, 10, UnitType.UNIT, 40_000L, expiryDateEpochMillis = null)
                )
            )
        )
        // Batch 5: Bibit Vetiver Dormant 20ml @ 10.000 (500/ml), EXPIRED (-5d from final now)
        purchaseUc.execute(
            ownerSession(),
            RecordPurchaseInput(
                idempotencyKey = "po-t23-2",
                purchaseNumber = "PO-T23-2",
                supplierId = null,
                supplierNameSnapshot = null,
                purchaseAtEpochMillis = baseNow - 40 * dayMs,
                additionalCost = 0L,
                notes = "Batch lama ED",
                lines = listOf(
                    RecordPurchaseLineInput(seedDeadId.value, 20, UnitType.ML, 10_000L, expiryDateEpochMillis = baseNow - 1 * dayMs)
                )
            )
        )

        val cashRepo = RoomCashSessionRepository(database, clock)
        val cashOpen = (OpenCashSessionUseCase(cashRepo).execute(
            ownerSession(),
            OpenCashSessionInput(Rupiah(300_000L), "open-t23")
        ) as DomainResult.Success).data

        // Discount Rp 5.000
        database.discountDao().insertPolicy(
            DiscountPolicyEntity(
                id = "disc-t23",
                tenantId = tenantA.value,
                name = "Promo 5rb",
                discountType = DiscountType.FIXED.name,
                value = 5_000L,
                conditionsJson = DiscountConditionsCodec.encodeConditions(DiscountConditions(scope = DiscountTargetScope.ALL_SUPPORTED_ITEMS)),
                startsAt = now - 10 * dayMs,
                endsAt = now + 10 * dayMs,
                isActive = 1,
                createdBy = ownerA.value,
                createdAt = now - 10 * dayMs
            )
        )

        val cartRepo = RoomCartRepository(database)
        val checkoutUc = CheckoutCartUseCase(RoomCheckoutRepository(database, clock))
        val addLine = AddCartLineUseCase(cartRepo, clock)

        // Sale 1 (custRepeatId, day 0): Refill Oud 20ml (80.000) + 2 Botol (20.000) = Gross 100.000, Disc 5.000, Net 95.000
        val cart1 = (GetOrCreateActiveCartUseCase(cartRepo, clock).execute(ownerSession()) as DomainResult.Success).data
        addLine.execute(ownerSession(), AddCartLineInput(cart1.id, fragOudId, seedOudId, SaleItemType.REFILL, 1, Rupiah(4_000L), recipeId = RecipeId(recipeOudId), containerCapacityMl = 20, actualFillMl = 20))
        addLine.execute(ownerSession(), AddCartLineInput(cart1.id, bottleId, botItemId, SaleItemType.BOTTLE, 2, Rupiah(10_000L)))
        val chk1 = (checkoutUc.execute(ownerSession(), CheckoutCartInput(cart1.id, "chk-t23-1", customerId = custRepeatId, selectedDiscountPolicyId = "disc-t23", payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(95_000L))))) as DomainResult.Success).data

        // Sale 2 (custRepeatId, +4 days monotonically): Refill Oud 30ml (120.000)
        now = baseNow + 4 * dayMs
        val cart2 = (GetOrCreateActiveCartUseCase(cartRepo, clock).execute(ownerSession()) as DomainResult.Success).data
        addLine.execute(ownerSession(), AddCartLineInput(cart2.id, fragOudId, seedOudId, SaleItemType.REFILL, 1, Rupiah(4_000L), recipeId = RecipeId(recipeOudId), containerCapacityMl = 30, actualFillMl = 30))
        checkoutUc.execute(ownerSession(), CheckoutCartInput(cart2.id, "chk-t23-2", customerId = custRepeatId, payments = listOf(PaymentLineInput(PaymentMethod.QRIS, Rupiah(120_000L)))))

        // Sale 3 (custSingleId): 1 Botol (10.000)
        val cart3 = (GetOrCreateActiveCartUseCase(cartRepo, clock).execute(ownerSession()) as DomainResult.Success).data
        addLine.execute(ownerSession(), AddCartLineInput(cart3.id, bottleId, botItemId, SaleItemType.BOTTLE, 1, Rupiah(10_000L)))
        checkoutUc.execute(ownerSession(), CheckoutCartInput(cart3.id, "chk-t23-3", customerId = custSingleId, payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(10_000L)))))

        // Sale 4 (Walk-in): 1 Botol (10.000)
        val cart4 = (GetOrCreateActiveCartUseCase(cartRepo, clock).execute(ownerSession()) as DomainResult.Success).data
        addLine.execute(ownerSession(), AddCartLineInput(cart4.id, bottleId, botItemId, SaleItemType.BOTTLE, 1, Rupiah(10_000L)))
        checkoutUc.execute(ownerSession(), CheckoutCartInput(cart4.id, "chk-t23-4", payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(10_000L)))))

        // Partial refund 1 Botol on Sale 1 with restockApproved = true
        val refundRepo = RoomRefundRepository(database, clock)
        val refundable = (refundRepo.getRefundableTransactionDetail(ownerSession(), chk1.transactionId) as DomainResult.Success).data
        val botLine = refundable.lines.first { it.itemType == SaleItemType.BOTTLE }
        val refundAmt = RefundCalculator.roundHalfUpDiv(botLine.remainingRefundableAmount.amount, botLine.remainingRefundableQuantity)
        CreateRefundUseCase(refundRepo).execute(
            ownerSession(),
            CreateRefundInput(
                transactionId = chk1.transactionId,
                mode = RefundMode.PARTIAL,
                lines = listOf(RefundLineInput(botLine.saleLineId, quantity = 1, restockApproved = true, restockQuantity = 1)),
                payments = listOf(RefundPaymentInput(PaymentMethod.CASH, Rupiah(refundAmt))),
                reason = "Batal 1 botol",
                idempotencyKey = "rfd-t23-1",
                cashSessionId = cashOpen.id
            )
        )

        // Approved T18 NON_SALE_OUT: 5 ml Bibit Oud @ 500/ml = Rp 2.500 (tester)
        val nonSaleRepo = RoomNonSaleStockOutRepository(database, pinHasher, clock)
        val nsReq = (RequestNonSaleStockOutUseCase(nonSaleRepo).invoke(
            ownerSession(),
            RequestNonSaleStockOutInput("ns-req-1", seedOudId.value, 5, NonSaleStockOutCategory.SAMPLE_TESTER, "Tester pelanggan VIP")
        ) as DomainResult.Success).data
        val nsApprove = ApproveNonSaleStockOutUseCase(nonSaleRepo).invoke(
            ownerSession(),
            ApproveNonSaleStockOutInput("ns-app-1", nsReq.id, ownerPin.toCharArray())
        )
        assertTrue(nsApprove is DomainResult.Success)

        // Stock adjustment OUT: 4 ml Alkohol @ 100/ml = Rp 400
        CreateStockAdjustmentUseCase(RoomStockAdjustmentRepository(database, pinHasher, clock)).execute(
            ownerSession(),
            CreateStockAdjustmentInput("adj-out-1", alcId.value, UnitType.ML, StockAdjustmentDirection.OUT, 4, StockAdjustmentCategory.DAMAGED, "Tumpah meja racik", null, null, now, ownerPin.toCharArray())
        )

        // Cash movement: OPEX 15.000, OWNER_WITHDRAWAL 20.000 (excluded from opex)
        val cashMove = RecordCashMovementUseCase(cashRepo)
        cashMove.execute(ownerSession(), RecordCashMovementInput(cashOpen.id, CashMovementDirection.OUT, CashMovementCategory.OPERATIONAL_EXPENSE, Rupiah(15_000L), "Listrik", idempotencyKey = "mv-t23-1"))
        cashMove.execute(ownerSession(), RecordCashMovementInput(cashOpen.id, CashMovementDirection.OUT, CashMovementCategory.OWNER_WITHDRAWAL, Rupiah(20_000L), "Prive", idempotencyKey = "mv-t23-2"))

        // Tenant B noise product — MUST NOT leak into Tenant A report
        database.catalogStockCoreDao().insertProduct(ProductCatalogEntity("p-b", tenantB.value, "BOTTLE", "Botol Tenant B", null, 1, now, now))

        val (start, end) = BasicReportPeriodBoundary.toEpochRange(
            LocalDate.of(2026, 12, 1),
            LocalDate.of(2026, 12, 24),
            zoneId
        )
        val res = useCase().execute(
            ownerSession(),
            AdvancedReportQuery(start, end, asOfEpochMillis = now, zoneId = zoneId.id, expiryWarningDays = 30, reorderCoverDays = 14)
        )
        assertTrue(res is DomainResult.Success)
        val r = (res as DomainResult.Success).data

        // Reconciliation & Financials
        assertFalse(r.isEmptyDatabase)
        assertTrue(r.reconciliation.financialFormulaReconciled)
        assertTrue(r.reconciliation.inventoryPartitionReconciled)
        assertEquals(240_000L, r.reconciliation.grossSales.amount)
        assertEquals(5_000L, r.reconciliation.discountTotal.amount)
        assertEquals(refundAmt, r.reconciliation.refundTotal.amount)
        assertEquals(235_000L - refundAmt, r.reconciliation.netSalesIdr)
        assertEquals(15_000L, r.reconciliation.operationalExpenses.amount)
        assertEquals(20_000L, r.reconciliation.ownerWithdrawalsInformational.amount)
        // Non-sale loss reconciliation includes BOTH ADJUSTMENT_OUT (400) AND NON_SALE_OUT (2.500)!
        assertEquals(400L, r.reconciliation.stockAdjustmentOutCost.amount)
        assertEquals(2_500L, r.reconciliation.nonSaleStockOutCost.amount)
        assertEquals(2_900L, r.reconciliation.totalNonSaleLossCost.amount)
        assertEquals(2_900L, r.financial.stockAdjustmentOutCostInPeriod.amount)

        // Stock report
        assertEquals(4, r.stockReport.activeItemCount)
        assertEquals(1, r.stockReport.nonSaleOutCountInPeriod)
        assertEquals(1, r.stockReport.adjustmentOutCountInPeriod)

        // Performance: Oud net ml = 10 + 15 = 25ml (50% of 20+30), Botol net = 4 - 1 = 3 units
        assertEquals(25L, r.salesPerformance.totalNetAromaVolumeMl)
        assertEquals(seedOudId.value, r.salesPerformance.bestSellingAromas.first().inventoryItemId)
        assertEquals(3L, r.salesPerformance.totalNetProductUnits)
        // Bibit Vetiver Dormant has 0 sales in period -> dead stock!
        assertTrue(r.salesPerformance.deadStockItems.any { it.inventoryItemId == seedDeadId.value })

        // Expiry buckets:
        // Batch 5 (Vetiver 20ml = 10.000) -> EXPIRED
        // Batch 3 (Alkohol remaining = 100-25-4 = 71ml @ 100 = 7.100) -> EXPIRING_SOON (+10d)
        // Batch 1 (Oud remaining = 100-25-5 = 70ml @ 500 = 35.000) -> SAFE (+90d)
        // Batch 2 (Vetiver 50ml = 25.000) + Batch 4 (Botol 7u = 28.000) -> NO_EXPIRY_SET
        assertEquals(1, r.expiryReport.expiredBatchCount)
        assertEquals(10_000L, r.expiryReport.expiredValue.amount)
        assertEquals(1, r.expiryReport.expiringSoonBatchCount)
        assertEquals(7_100L, r.expiryReport.expiringSoonValue.amount)
        assertEquals(1, r.expiryReport.safeBatchCount)
        assertEquals(35_000L, r.expiryReport.safeValue.amount)
        assertEquals(2, r.expiryReport.noExpiryBatchCount)
        assertEquals(53_000L, r.expiryReport.noExpiryValue.amount)

        // Repeat purchase: 1 repeat (custRepeatId, 2 orders, 4 days apart) + 1 single (custSingleId) = 50% (5000 bps); 1 walk-in separated
        assertEquals(2, r.repeatPurchase.uniqueCustomersInPeriod)
        assertEquals(1, r.repeatPurchase.repeatCustomers)
        assertEquals(1, r.repeatPurchase.singleOrderCustomers)
        assertEquals(1, r.repeatPurchase.walkInOrdersInPeriod)
        assertEquals(5000, r.repeatPurchase.repeatRateBasisPoints)
        assertEquals(4, r.repeatPurchase.topRepeatCustomers.first().averageDaysBetweenOrders)

        // Trapped capital disjoint partition:
        // EXPIRED = 10.000 (Vetiver old batch)
        // EXPIRING_SOON = 7.100 (Alkohol remaining)
        // SLOW_MOVING = 25.000 (Vetiver no-expiry batch — 0 sales!)
        // HEALTHY_ACTIVE = 35.000 (Oud) + 28.000 (Botol) = 63.000
        // TOTAL = 105.100
        assertTrue(r.trappedCapital.partitionReconciled)
        assertEquals(105_100L, r.trappedCapital.totalInventoryValue.amount)
        assertEquals(10_000L, r.trappedCapital.expiredCapital.amount)
        assertEquals(7_100L, r.trappedCapital.expiringSoonCapital.amount)
        assertEquals(25_000L, r.trappedCapital.slowMovingNoSaleCapital.amount)
        assertEquals(42_100L, r.trappedCapital.totalTrappedCapital.amount)
        assertEquals(63_000L, r.trappedCapital.healthyActiveCapital.amount)

        // Tenant B isolation: Tenant B report must be completely empty
        val bRes = (useCase().execute(
            ownerSession(tenant = tenantB, user = ownerB, device = deviceB),
            AdvancedReportQuery(start, end, asOfEpochMillis = now, zoneId = zoneId.id)
        ) as DomainResult.Success).data
        assertTrue(bRes.isEmptyDatabase)
        assertEquals(0L, bRes.reconciliation.currentInventoryValue.amount)

        // CASHIER rejected
        val cashierRes = useCase().execute(cashierSession(), AdvancedReportQuery(start, end, asOfEpochMillis = now, zoneId = zoneId.id))
        assertTrue(cashierRes is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (cashierRes as DomainResult.Failure).code)

        // OWNER with revoked VIEW_FINANCIAL_REPORTS rejected
        database.tenantCoreDao().insertPermission(
            UserPermissionEntity("up-rev-rep", tenantA.value, ownerA.value, ReportConstants.PERMISSION_VIEW_FINANCIAL_REPORTS, 0, ownerA.value, now)
        )
        val revokedRes = useCase().execute(ownerSession(), AdvancedReportQuery(start, end, asOfEpochMillis = now, zoneId = zoneId.id))
        assertTrue(revokedRes is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (revokedRes as DomainResult.Failure).code)
    }

    @Test
    fun tc107_recoveryModeLicenseBlocked() = runBlocking {
        database.openHelper.writableDatabase.execSQL(
            "UPDATE license_state SET subscription_status = 'RECOVERY_MODE', recovery_mode = 1 WHERE tenant_id = ?",
            arrayOf(tenantA.value)
        )
        val (start, end) = BasicReportPeriodBoundary.toEpochRange(
            LocalDate.of(2026, 12, 1),
            LocalDate.of(2026, 12, 20),
            zoneId
        )
        val res = useCase().execute(ownerSession(), AdvancedReportQuery(start, end, asOfEpochMillis = now, zoneId = zoneId.id))
        assertTrue(res is DomainResult.Failure)
    }
}
