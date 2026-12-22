package com.sumberbarokah.posparfumrefill.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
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
import com.sumberbarokah.posparfumrefill.domain.cart.SetMethanolWashConfigInput
import com.sumberbarokah.posparfumrefill.domain.cart.SetMethanolWashConfigUseCase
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
import com.sumberbarokah.posparfumrefill.domain.inventory.CorrectPurchaseInput
import com.sumberbarokah.posparfumrefill.domain.inventory.CorrectPurchaseLineInput
import com.sumberbarokah.posparfumrefill.domain.inventory.CorrectPurchaseUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.CreateStockAdjustmentInput
import com.sumberbarokah.posparfumrefill.domain.inventory.CreateStockAdjustmentUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseCorrectionFieldCode
import com.sumberbarokah.posparfumrefill.domain.inventory.RecordPurchaseInput
import com.sumberbarokah.posparfumrefill.domain.inventory.RecordPurchaseLineInput
import com.sumberbarokah.posparfumrefill.domain.inventory.RecordPurchaseUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.StockAdjustmentCategory
import com.sumberbarokah.posparfumrefill.domain.inventory.StockAdjustmentDirection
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
import com.sumberbarokah.posparfumrefill.domain.report.BasicReportCalculator
import com.sumberbarokah.posparfumrefill.domain.report.BasicReportPeriodBoundary
import com.sumberbarokah.posparfumrefill.domain.report.BasicReportQuery
import com.sumberbarokah.posparfumrefill.domain.report.BasicReportRawInputs
import com.sumberbarokah.posparfumrefill.domain.report.GetBasicFinancialReportUseCase
import com.sumberbarokah.posparfumrefill.domain.report.ReportConstants
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.platform.security.Pbkdf2PinHasher
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
 * Pengujian T14 bagian B & C (TC-083):
 * Verifikasi rumus Laporan Keuangan Dasar OWNER end-to-end dari Room DB nyata:
 * - Penjualan Bersih = Penjualan Kotor - Diskon - Total Refund
 * - HPP FIFO (bibit+alkohol+DPG+cuci metanol gratis+item fisik) - offset restock refund fisik + koreksi pembelian APPLIED
 * - Laba Kotor = Penjualan Bersih - HPP
 * - Biaya Operasional (OPERATIONAL_EXPENSE + OTHER_OUT, mengecualikan OWNER_WITHDRAWAL & REFUND_CASH)
 * - Laba Operasional = Laba Kotor - Biaya Operasional
 * - Nilai Persediaan real (tanpa unit_cost_scaled / COST_SCALE), BigInteger precision, ZoneId, dan isolasi hak OWNER.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class T14BasicReportCalculationAndRoomTest {

    private lateinit var context: Context
    private lateinit var dbFile: File
    private lateinit var database: PosParfumDatabase
    private lateinit var pinHasher: Pbkdf2PinHasher

    private val zoneId = ZoneId.of("Asia/Jakarta")
    private var now = ZonedDateTime.of(2026, 12, 21, 10, 0, 0, 0, zoneId).toInstant().toEpochMilli()
    private val clock = ClockProvider { now }

    private val tenantA = TenantId("tenant-rep-a")
    private val ownerA = UserId("owner-rep-a")
    private val cashierA = UserId("cashier-rep-a")
    private val deviceA = DeviceId("dev-rep-a")
    private val ownerPin = "147258"

    private val fragProdId = ProductId("prod-rep-oud")
    private val bottleProdId = ProductId("prod-rep-bot")
    private val seedItemId = InventoryItemId("inv-rep-seed")
    private val alcItemId = InventoryItemId("inv-rep-alc")
    private val dpgItemId = InventoryItemId("inv-rep-dpg")
    private val methItemId = InventoryItemId("inv-rep-meth")
    private val botItemId = InventoryItemId("inv-rep-bot")
    private val recipeId = "rec-rep-1"

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        dbFile = context.getDatabasePath("t14_report_test.db")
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

        core.insertTenant(TenantEntity(tenantA.value, "TK-REP", "Toko Laporan", "Owner Rep", "081999", TenantStatus.ACTIVE, now, now, now))
        core.insertUser(AppUserEntity(ownerA.value, tenantA.value, "Owner Rep", UserRole.OWNER, 1, now, now))
        core.insertUser(AppUserEntity(cashierA.value, tenantA.value, "Kasir Rep", UserRole.CASHIER, 1, now, now))
        val hashed = (pinHasher.hashPin(ownerPin.toCharArray()) as DomainResult.Success).data
        core.insertCredential(
            UserCredentialEntity(
                id = "cred-rep-1",
                tenantId = tenantA.value,
                userId = ownerA.value,
                pinHash = hashed.pinHash,
                salt = hashed.salt,
                kdfName = hashed.kdfName,
                kdfParameters = hashed.kdfParameters,
                failedAttempts = 0,
                lockedUntil = null,
                updatedAt = now
            )
        )
        onboarding.insertStoreProfile(StoreProfileEntity("sp-rep", tenantA.value, "Jl. Wangi", "081999", "081999", "Toko Laporan", now, now))
        onboarding.insertDeviceBinding(DeviceBindingEntity("db-rep", tenantA.value, deviceA.value, "ACTIVE", now, null, "AUTH-REP", now))
        onboarding.insertLicenseState(
            LicenseStateEntity(
                id = "lic-rep",
                tenantId = tenantA.value,
                planCode = PlanCode.PREMIUM,
                subscriptionStatus = SubscriptionStatus.ACTIVE,
                demoStartedAt = null,
                demoExpiresAt = null,
                paidPeriodStartedAt = now - 86_400_000L,
                paidPeriodExpiresAt = now + 30L * 86_400_000L,
                graceExpiresAt = now + 60L * 86_400_000L,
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

        catalog.insertProduct(ProductCatalogEntity(fragProdId.value, tenantA.value, "FRAGRANCE", "Amber Royale", "Matrix", 1, now, now))
        catalog.insertProduct(ProductCatalogEntity(bottleProdId.value, tenantA.value, "BOTTLE", "Botol 30ml", "Lokal", 1, now, now))

        catalog.insertInventoryItem(InventoryItemEntity(seedItemId.value, tenantA.value, fragProdId.value, "Bibit Amber", "SEED", "ML", 1, 1, now, now))
        catalog.insertInventoryItem(InventoryItemEntity(alcItemId.value, tenantA.value, null, "Alkohol Absol", "ALCOHOL", "ML", 1, 1, now, now))
        catalog.insertInventoryItem(InventoryItemEntity(dpgItemId.value, tenantA.value, null, "DPG Fixative", "DPG", "ML", 1, 1, now, now))
        catalog.insertInventoryItem(InventoryItemEntity(methItemId.value, tenantA.value, null, "Metanol Cuci", "METANOL", "ML", 0, 1, now, now))
        catalog.insertInventoryItem(InventoryItemEntity(botItemId.value, tenantA.value, bottleProdId.value, "Botol 30ml", "BOTTLE", "UNIT", 0, 1, now, now))

        catalog.insertItemPricing(ItemPricingEntity("pr-rep-1", tenantA.value, fragProdId.value, seedItemId.value, "SEED_SELL_PER_ML", 4_000L, now - 10_000L, null, 1, now))
        catalog.insertItemPricing(ItemPricingEntity("pr-rep-2", tenantA.value, bottleProdId.value, botItemId.value, "UNIT_SELL", 10_000L, now - 10_000L, null, 1, now))

        // Recipe: 50% Bibit, 40% Alkohol, 10% DPG
        catalog.insertRecipe(RefillRecipeEntity(recipeId, tenantA.value, "Komposisi 50:40:10", 1, 1, ownerA.value, now))
        catalog.insertRecipeComponent(RecipeComponentEntity("rc-r1", tenantA.value, recipeId, seedItemId.value, 50, 1))
        catalog.insertRecipeComponent(RecipeComponentEntity("rc-r2", tenantA.value, recipeId, alcItemId.value, 40, 2))
        catalog.insertRecipeComponent(RecipeComponentEntity("rc-r3", tenantA.value, recipeId, dpgItemId.value, 10, 3))

        SetMethanolWashConfigUseCase(RoomMethanolWashConfigRepository(database), clock)
            .execute(ownerSession(), SetMethanolWashConfigInput(enabled = true, mlPerBottle = 5))
        Unit
    }

    @After
    fun tearDown() {
        database.close()
        dbFile.delete()
    }

    private fun ownerSession(
        permissions: Set<String> = PermissionCatalog.defaultPermissionsFor(UserRole.OWNER)
    ) = SessionContext(
        tenantId = tenantA,
        userId = ownerA,
        role = UserRole.OWNER,
        deviceId = deviceA,
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf(
                "POS_TRANSACTION",
                "EXPORT_REPORT",
                "LOCAL_CATALOG",
                "STOCK_MANAGEMENT",
                "SHIFT_CASH_MANAGEMENT",
                "PROMOTIONS_AND_DISCOUNTS"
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
            activeEntitlements = setOf("POS_TRANSACTION", "VIEW_HISTORY"),
            verifiedAtEpochMillis = now
        ),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.CASHIER),
        isAuthenticated = true
    )

    @Test
    fun tc083_fullEndToEndFinancialFormulasWithRefundRestockCorrectionOpexAndInventoryValuation() = runBlocking {
        // 1. Pembelian awal via RecordPurchaseUseCase:
        //    Bibit 100 ml @ 50.000 = 500/ml; Alkohol 100 ml @ 10.000 = 100/ml;
        //    DPG 100 ml @ 20.000 = 200/ml; Metanol 100 ml @ 10.000 = 100/ml; Botol 10 unit @ 40.000 = 4.000/unit
        val purchaseUc = RecordPurchaseUseCase(RoomPurchaseReceivingRepository(database, clock))
        val po = (purchaseUc.execute(
            ownerSession(),
            RecordPurchaseInput(
                idempotencyKey = "po-rep-1",
                purchaseNumber = "INV-REP-01",
                supplierId = null,
                supplierNameSnapshot = null,
                purchaseAtEpochMillis = now - 3_600_000L,
                additionalCost = 0L,
                notes = "Stok awal T14",
                lines = listOf(
                    RecordPurchaseLineInput(seedItemId.value, 100, UnitType.ML, 50_000L),
                    RecordPurchaseLineInput(alcItemId.value, 100, UnitType.ML, 10_000L),
                    RecordPurchaseLineInput(dpgItemId.value, 100, UnitType.ML, 20_000L),
                    RecordPurchaseLineInput(methItemId.value, 100, UnitType.ML, 10_000L),
                    RecordPurchaseLineInput(botItemId.value, 10, UnitType.UNIT, 40_000L)
                )
            )
        ) as DomainResult.Success).data
        val seedPurchaseLine = po.lines.first { it.purchaseLine.inventoryItemId == seedItemId }.purchaseLine

        // 2. Buka Sesi Kas
        val cashRepo = RoomCashSessionRepository(database, clock)
        val cashOpen = (OpenCashSessionUseCase(cashRepo).execute(
            ownerSession(),
            OpenCashSessionInput(openingCash = Rupiah(200_000L), idempotencyKey = "open-rep-1")
        ) as DomainResult.Success).data

        // 3. Diskon FIXED Rp 10.000 aktif
        database.discountDao().insertPolicy(
            DiscountPolicyEntity(
                id = "disc-rep-1",
                tenantId = tenantA.value,
                name = "Potongan 10rb",
                discountType = DiscountType.FIXED.name,
                value = 10_000L,
                conditionsJson = DiscountConditionsCodec.encodeConditions(
                    DiscountConditions(scope = DiscountTargetScope.ALL_SUPPORTED_ITEMS)
                ),
                startsAt = now - 60_000L,
                endsAt = now + 86_400_000L,
                isActive = 1,
                createdBy = ownerA.value,
                createdAt = now - 60_000L
            )
        )

        // 4. Penjualan 1: Refill 30 ml (Rp 120.000) + Cuci Botol Gratis (5 ml metanol = Rp 500) + 2x Botol (Rp 20.000)
        //    Gross = 140.000, Diskon = 10.000, Net paid = 130.000 (CASH 80.000 + QRIS 50.000)
        //    HPP FIFO penjualan 1: Seed 15ml(7.500) + Alc 12ml(1.200) + DPG 3ml(600) + Wash 5ml(500) + Botol 2(8.000) = 17.800
        val cartRepo = RoomCartRepository(database)
        val cart = (GetOrCreateActiveCartUseCase(cartRepo, clock).execute(ownerSession()) as DomainResult.Success).data
        val addLine = AddCartLineUseCase(cartRepo, clock)
        addLine.execute(
            ownerSession(),
            AddCartLineInput(
                cartId = cart.id,
                productId = fragProdId,
                inventoryItemId = seedItemId,
                itemType = SaleItemType.REFILL,
                quantity = 1,
                unitPriceSnapshot = Rupiah(4_000L),
                recipeId = RecipeId(recipeId),
                containerCapacityMl = 30,
                actualFillMl = 30,
                methanolWashEnabled = true
            )
        )
        addLine.execute(
            ownerSession(),
            AddCartLineInput(
                cartId = cart.id,
                productId = bottleProdId,
                inventoryItemId = botItemId,
                itemType = SaleItemType.BOTTLE,
                quantity = 2,
                unitPriceSnapshot = Rupiah(10_000L)
            )
        )
        val chk = (CheckoutCartUseCase(RoomCheckoutRepository(database, clock)).execute(
            ownerSession(),
            CheckoutCartInput(
                cartId = cart.id,
                checkoutAttemptId = "chk-rep-1",
                selectedDiscountPolicyId = "disc-rep-1",
                payments = listOf(
                    PaymentLineInput(PaymentMethod.CASH, Rupiah(80_000L)),
                    PaymentLineInput(PaymentMethod.QRIS, Rupiah(50_000L))
                )
            )
        ) as DomainResult.Success).data

        // 5. Refund sebagian 1 Botol dengan restockApproved = true
        val refundRepo = RoomRefundRepository(database, clock)
        val refundable = (refundRepo.getRefundableTransactionDetail(ownerSession(), chk.transactionId) as DomainResult.Success).data
        val botLine = refundable.lines.first { it.itemType == SaleItemType.BOTTLE }
        val expectedRefundTotal = RefundCalculator.roundHalfUpDiv(
            botLine.remainingRefundableAmount.amount,
            botLine.remainingRefundableQuantity
        )

        val refundRes = (CreateRefundUseCase(refundRepo).execute(
            ownerSession(),
            CreateRefundInput(
                transactionId = chk.transactionId,
                mode = RefundMode.PARTIAL,
                lines = listOf(RefundLineInput(botLine.saleLineId, quantity = 1, restockApproved = true, restockQuantity = 1)),
                payments = listOf(RefundPaymentInput(PaymentMethod.CASH, Rupiah(expectedRefundTotal))),
                reason = "1 botol kelebihan",
                idempotencyKey = "rfd-rep-1",
                cashSessionId = cashOpen.id
            )
        ) as DomainResult.Success).data
        assertEquals(expectedRefundTotal, refundRes.totalAmount.amount)

        // 6. Koreksi Pembelian APPLIED pada seedPurchaseLine:
        //    Total harga 100 ml Bibit dikoreksi dari Rp 50.000 menjadi Rp 70.000 (+20.000 -> +200/ml)
        //    Consumed = 15 ml -> consumedCogsDelta = +3.000; Remaining = 85 ml -> remainingInventoryValueDelta = +17.000
        val corRes = CorrectPurchaseUseCase(RoomPurchaseCorrectionRepository(database, pinHasher, clock)).execute(
            ownerSession(),
            CorrectPurchaseInput(
                idempotencyKey = "cor-rep-rep",
                purchaseId = po.purchase.id,
                reason = "Faktur asli bibit Rp 70.000",
                ownerPin = ownerPin.toCharArray(),
                lines = listOf(
                    CorrectPurchaseLineInput(
                        purchaseLineId = seedPurchaseLine.id,
                        fieldCode = PurchaseCorrectionFieldCode.PURCHASE_PRICE_TOTAL,
                        newPurchasePriceTotal = 70_000L
                    )
                )
            )
        )
        assertTrue(corRes is DomainResult.Success)
        val cor = (corRes as DomainResult.Success).data
        assertEquals(3_000L, cor.totalConsumedCogsDelta)
        assertEquals(17_000L, cor.totalRemainingInventoryValueDelta)

        // 7. Gerakan Kas Keluar:
        //    - OPERATIONAL_EXPENSE Rp 12.000 & OTHER_OUT Rp 3.000 -> MASUK Biaya Operasional (15.000)
        //    - OWNER_WITHDRAWAL Rp 25.000 -> TIDAK MASUK Biaya Operasional (Prive informasional)
        val cashMoveUc = RecordCashMovementUseCase(cashRepo)
        assertTrue(
            cashMoveUc.execute(
                ownerSession(),
                RecordCashMovementInput(
                    cashSessionId = cashOpen.id,
                    direction = CashMovementDirection.OUT,
                    category = CashMovementCategory.OPERATIONAL_EXPENSE,
                    amount = Rupiah(12_000L),
                    reason = "Listrik & plastik",
                    idempotencyKey = "mv-opex-1"
                )
            ) is DomainResult.Success
        )
        assertTrue(
            cashMoveUc.execute(
                ownerSession(),
                RecordCashMovementInput(
                    cashSessionId = cashOpen.id,
                    direction = CashMovementDirection.OUT,
                    category = CashMovementCategory.OTHER_OUT,
                    amount = Rupiah(3_000L),
                    reason = "Tisu",
                    idempotencyKey = "mv-other-1"
                )
            ) is DomainResult.Success
        )
        assertTrue(
            cashMoveUc.execute(
                ownerSession(),
                RecordCashMovementInput(
                    cashSessionId = cashOpen.id,
                    direction = CashMovementDirection.OUT,
                    category = CashMovementCategory.OWNER_WITHDRAWAL,
                    amount = Rupiah(25_000L),
                    reason = "Prive pemilik",
                    idempotencyKey = "mv-prive-1"
                )
            ) is DomainResult.Success
        )

        // 8. Penyesuaian Stok (ADJUSTMENT_OUT 5 ml Alkohol @ Rp 100 = Rp 500 -> mengurangi Nilai Persediaan, informasional)
        val adjRes = CreateStockAdjustmentUseCase(RoomStockAdjustmentRepository(database, pinHasher, clock)).execute(
            ownerSession(),
            CreateStockAdjustmentInput(
                idempotencyKey = "adj-rep-1",
                inventoryItemId = alcItemId.value,
                unitType = UnitType.ML,
                direction = StockAdjustmentDirection.OUT,
                quantity = 5,
                reasonCategory = StockAdjustmentCategory.DAMAGED,
                reasonDetail = "Tumpah saat isi ulang",
                acquisitionCostTotal = null,
                expiryDateEpochMillis = null,
                occurredAtEpochMillis = now,
                ownerPin = ownerPin.toCharArray()
            )
        )
        assertTrue(adjRes is DomainResult.Success)

        // 9. Hitung Laporan Keuangan Dasar OWNER via UseCase + RoomBasicReportRepository
        val (startMillis, endMillis) = BasicReportPeriodBoundary.toEpochRange(
            LocalDate.of(2026, 12, 21),
            LocalDate.of(2026, 12, 21),
            zoneId
        )
        val reportRes = GetBasicFinancialReportUseCase(RoomBasicReportRepository(database, clock)).execute(
            ownerSession(),
            BasicReportQuery(startMillis, endMillis, zoneId.id)
        )
        assertTrue(reportRes is DomainResult.Success)
        val r = (reportRes as DomainResult.Success).data

        assertFalse(r.isEmptyPeriod)
        assertEquals(140_000L, r.grossSales.amount)
        assertEquals(10_000L, r.discountTotal.amount)
        assertEquals(expectedRefundTotal, r.refundTotal.amount)
        assertEquals(130_000L - expectedRefundTotal, r.netSalesIdr)

        // HPP: 17.800 (FIFO) - 4.000 (restock 1 botol) + 3.000 (koreksi bibit APPLIED) = 16.800
        assertEquals(17_800L, r.fifoCogsBase.amount)
        assertEquals(4_000L, r.refundRestockCogsOffset.amount)
        assertEquals(3_000L, r.consumedCogsDeltaAdjustmentIdr)
        assertEquals(16_800L, r.totalHpp.amount)

        val expectedGrossProfit = r.netSalesIdr - 16_800L
        assertEquals(expectedGrossProfit, r.grossProfitIdr)

        // Biaya Operasional: 12.000 + 3.000 = 15.000
        assertEquals(12_000L, r.operationalExpenseCash.amount)
        assertEquals(3_000L, r.otherOperationalOut.amount)
        assertEquals(15_000L, r.operationalExpenses.amount)
        assertEquals(25_000L, r.ownerWithdrawals.amount)
        assertEquals(expectedGrossProfit - 15_000L, r.operatingProfitIdr)

        // Nilai Persediaan akhir:
        // Awal 130.000 - HPP awal 17.800 + restock botol 4.000 + koreksi sisa bibit 17.000 - rusak alkohol 500 = 132.700
        assertEquals(132_700L, r.inventoryValue.amount)
        assertEquals(17_000L, r.appliedRemainingInventoryValueDeltaInPeriodIdr)
        assertEquals(1, r.appliedPurchaseCorrectionCount)
        assertEquals(500L, r.stockAdjustmentOutCostInPeriod.amount)

        // 10. Periode kosong mengembalikan ringkasan nol (isEmptyPeriod = true)
        val (emptyStart, emptyEnd) = BasicReportPeriodBoundary.toEpochRange(
            LocalDate.of(2026, 12, 1),
            LocalDate.of(2026, 12, 5),
            zoneId
        )
        val emptyRep = (GetBasicFinancialReportUseCase(RoomBasicReportRepository(database, clock)).execute(
            ownerSession(),
            BasicReportQuery(emptyStart, emptyEnd, zoneId.id)
        ) as DomainResult.Success).data
        assertTrue(emptyRep.isEmptyPeriod)
        assertEquals(0L, emptyRep.netSalesIdr)
        assertEquals(0L, emptyRep.totalHpp.amount)
        assertEquals(0L, emptyRep.operationalExpenses.amount)
        assertEquals(132_700L, emptyRep.inventoryValue.amount)

        // 11. CASHIER dan OWNER dengan izin VIEW_COST_PRICE dicabut ditolak
        val cashierDenied = GetBasicFinancialReportUseCase(RoomBasicReportRepository(database, clock)).execute(
            cashierSession(),
            BasicReportQuery(startMillis, endMillis, zoneId.id)
        )
        assertTrue(cashierDenied is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (cashierDenied as DomainResult.Failure).code)

        database.tenantCoreDao().insertPermission(
            UserPermissionEntity(
                id = "up-rev-cost",
                tenantId = tenantA.value,
                userId = ownerA.value,
                permissionCode = ReportConstants.PERMISSION_VIEW_COST_PRICE,
                isAllowed = 0,
                updatedBy = ownerA.value,
                updatedAt = now
            )
        )
        val revokedOwnerDenied = RoomBasicReportRepository(database, clock).getBasicFinancialReport(
            ownerSession(),
            BasicReportQuery(startMillis, endMillis, zoneId.id)
        )
        assertTrue(revokedOwnerDenied is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (revokedOwnerDenied as DomainResult.Failure).code)
    }

    @Test
    fun tc083_calculatorUsesBigIntegerPrecisionWithoutOverflowOrCostScaleMixing() {
        val hugeSale = 5_000_000_000_000L // 5 Triliun Rupiah (> Int.MAX_VALUE)
        val report = BasicReportCalculator.computeFinancialReport(
            BasicReportRawInputs(
                grossSalesAmounts = listOf(hugeSale, hugeSale),
                discountTotalAmounts = listOf(100_000_000L),
                refundTotalAmounts = listOf(50_000_000L),
                fifoCogsAllocationAmounts = listOf(3_000_000_000_000L),
                refundRestockCogsOffsetAmounts = listOf(20_000_000L),
                appliedConsumedCogsDeltaAmounts = listOf(-10_000_000L),
                operationalExpenseCashAmounts = listOf(500_000_000L),
                otherOperationalOutAmounts = emptyList(),
                ownerWithdrawalAmounts = listOf(1_000_000_000L),
                inventoryRemainingAcquisitionCostAmounts = listOf(4_000_000_000_000L),
                appliedRemainingInventoryValueDeltaAmounts = emptyList(),
                appliedPurchaseCorrectionCount = 1,
                stockAdjustmentOutCostAmounts = emptyList(),
                settledTransactionCount = 2,
                refundCount = 1,
                activeInventoryItemCount = 5,
                zoneId = zoneId.id,
                startEpochMillis = 0L,
                endEpochMillis = 10_000L,
                generatedAtEpochMillis = 10_000L
            )
        )

        assertEquals(10_000_000_000_000L, report.grossSales.amount)
        assertEquals(9_999_850_000_000L, report.netSalesIdr)
        assertEquals(2_999_970_000_000L, report.totalHpp.amount)
        assertEquals(6_999_880_000_000L, report.grossProfitIdr)
        assertEquals(6_999_380_000_000L, report.operatingProfitIdr)
        assertEquals(4_000_000_000_000L, report.inventoryValue.amount)
    }
}
