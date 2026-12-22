package com.sumberbarokah.posparfumrefill.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.DeviceBindingEntity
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
import com.sumberbarokah.posparfumrefill.domain.cart.GetOrCreateActiveCartUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.SetMethanolWashConfigInput
import com.sumberbarokah.posparfumrefill.domain.cart.SetMethanolWashConfigUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.OpenCashSessionInput
import com.sumberbarokah.posparfumrefill.domain.cash.OpenCashSessionUseCase
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutCartInput
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutCartUseCase
import com.sumberbarokah.posparfumrefill.domain.checkout.SaleTransactionStatus
import com.sumberbarokah.posparfumrefill.domain.history.HistoryPeriodBoundary
import com.sumberbarokah.posparfumrefill.domain.history.HistoryPeriodPreset
import com.sumberbarokah.posparfumrefill.domain.history.SearchTransactionHistoryUseCase
import com.sumberbarokah.posparfumrefill.domain.history.TransactionHistoryConstants
import com.sumberbarokah.posparfumrefill.domain.history.TransactionHistoryFilter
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
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentLineInput
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentMethod
import com.sumberbarokah.posparfumrefill.domain.receipt.GetReceiptUseCase
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptConstants
import com.sumberbarokah.posparfumrefill.domain.receipt.ShareReceiptUseCase
import com.sumberbarokah.posparfumrefill.domain.refund.CreateRefundInput
import com.sumberbarokah.posparfumrefill.domain.refund.CreateRefundUseCase
import com.sumberbarokah.posparfumrefill.domain.refund.RefundLineInput
import com.sumberbarokah.posparfumrefill.domain.refund.RefundMode
import com.sumberbarokah.posparfumrefill.domain.refund.RefundPaymentInput
import com.sumberbarokah.posparfumrefill.domain.report.BasicReportQuery
import com.sumberbarokah.posparfumrefill.domain.report.GetBasicFinancialReportUseCase
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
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
import java.math.BigInteger
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Pengujian T14 bagian A (TC-082):
 * - Pencarian & filter riwayat transaksi (nomor transaksi, kasir, pelanggan, status, metode bayar, rentang tanggal ZoneId).
 * - Hak akses VIEW_TRANSACTION_HISTORY & REPRINT_RECEIPT, snapshot historis immutable, zero HPP/metanol exposure,
 *   isolasi lintas tenant, serta akses baca pada status lisensi GRACE/EXPIRED/clockAnomaly vs blokir RECOVERY_MODE.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class T14HistoryDomainAndRoomTest {

    private lateinit var context: Context
    private lateinit var dbFile: File
    private lateinit var database: PosParfumDatabase
    private val zoneId = ZoneId.of("Asia/Jakarta")
    private var now = ZonedDateTime.of(2026, 12, 21, 14, 0, 0, 0, zoneId).toInstant().toEpochMilli()
    private var monotonicExpected: Long? = null
    private var seq = 0
    private val clock = ClockProvider { now }

    private val tenantA = TenantId("tenant-t14h-a")
    private val tenantB = TenantId("tenant-t14h-b")
    private val ownerA = UserId("owner-t14h-a")
    private val cashierSiti = UserId("cashier-t14h-siti")
    private val ownerB = UserId("owner-t14h-b")
    private val deviceA = DeviceId("dev-t14h-a")
    private val deviceB = DeviceId("dev-t14h-b")

    private val fragProdId = ProductId("prod-t14h-oud")
    private val bottleProdId = ProductId("prod-t14h-bot")
    private val seedItemId = InventoryItemId("inv-t14h-seed")
    private val alcItemId = InventoryItemId("inv-t14h-alc")
    private val methItemId = InventoryItemId("inv-t14h-meth")
    private val botItemId = InventoryItemId("inv-t14h-bot")
    private val recipeId = "rec-t14h-1"

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        dbFile = context.getDatabasePath("t14_history_test.db")
        dbFile.parentFile?.mkdirs()
        dbFile.delete()
        database = Room.databaseBuilder(context, PosParfumDatabase::class.java, dbFile.name)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .allowMainThreadQueries()
            .build()

        val core = database.tenantCoreDao()
        val onboarding = database.onboardingLicenseDao()
        val catalog = database.catalogStockCoreDao()

        core.insertTenant(TenantEntity(tenantA.value, "TK-HA", "Toko Harum Abadi", "Pak Budi", "081111", TenantStatus.ACTIVE, now, now, now))
        core.insertUser(AppUserEntity(ownerA.value, tenantA.value, "Owner Budi", UserRole.OWNER, 1, now, now))
        core.insertUser(AppUserEntity(cashierSiti.value, tenantA.value, "Kasir Siti", UserRole.CASHIER, 1, now, now))
        onboarding.insertStoreProfile(StoreProfileEntity("sp-ha", tenantA.value, "Jl. Kenanga 10", "081111", "081111", "Harum Abadi", now, now))
        onboarding.insertDeviceBinding(DeviceBindingEntity("db-ha", tenantA.value, deviceA.value, "ACTIVE", now, null, "AUTH-HA", now))
        insertLicense(tenantA.value, SubscriptionStatus.ACTIVE, recovery = 0, clockAnomaly = 0)

        core.insertTenant(TenantEntity(tenantB.value, "TK-HB", "Toko Sebelah", "Owner B", "082222", TenantStatus.ACTIVE, now, now, now))
        core.insertUser(AppUserEntity(ownerB.value, tenantB.value, "Owner B", UserRole.OWNER, 1, now, now))
        onboarding.insertStoreProfile(StoreProfileEntity("sp-hb", tenantB.value, "Jl. Melati 5", "082222", "082222", "Toko B", now, now))
        onboarding.insertDeviceBinding(DeviceBindingEntity("db-hb", tenantB.value, deviceB.value, "ACTIVE", now, null, "AUTH-HB", now))
        insertLicense(tenantB.value, SubscriptionStatus.ACTIVE, recovery = 0, clockAnomaly = 0)

        catalog.insertProduct(ProductCatalogEntity(fragProdId.value, tenantA.value, "FRAGRANCE", "Oud Velvet", "Lattafa", 1, now, now))
        catalog.insertProduct(ProductCatalogEntity(bottleProdId.value, tenantA.value, "BOTTLE", "Botol Kaca 30ml", "Lokal", 1, now, now))

        catalog.insertInventoryItem(InventoryItemEntity(seedItemId.value, tenantA.value, fragProdId.value, "Bibit Oud Velvet", "SEED", "ML", 1, 1, now, now))
        catalog.insertInventoryItem(InventoryItemEntity(alcItemId.value, tenantA.value, null, "Alkohol Absol", "ALCOHOL", "ML", 1, 1, now, now))
        catalog.insertInventoryItem(InventoryItemEntity(methItemId.value, tenantA.value, null, "Metanol Cuci", "METANOL", "ML", 0, 1, now, now))
        catalog.insertInventoryItem(InventoryItemEntity(botItemId.value, tenantA.value, bottleProdId.value, "Botol Kaca 30ml", "BOTTLE", "UNIT", 0, 1, now, now))

        catalog.insertItemPricing(ItemPricingEntity("pr-h1", tenantA.value, fragProdId.value, seedItemId.value, "SEED_SELL_PER_ML", 4_000L, now - 86_400_000L, null, 1, now))
        catalog.insertItemPricing(ItemPricingEntity("pr-h2", tenantA.value, bottleProdId.value, botItemId.value, "UNIT_SELL", 15_000L, now - 86_400_000L, null, 1, now))

        catalog.insertRecipe(RefillRecipeEntity(recipeId, tenantA.value, "Komposisi 60:40", 1, 1, ownerA.value, now))
        catalog.insertRecipeComponent(RecipeComponentEntity("rc-h1", tenantA.value, recipeId, seedItemId.value, 60, 1))
        catalog.insertRecipeComponent(RecipeComponentEntity("rc-h2", tenantA.value, recipeId, alcItemId.value, 40, 2))

        catalog.insertPurchase(PurchaseEntity("pur-h", tenantA.value, "PO-H1", null, null, now - 20L * 86_400_000L, 0L, null, ownerA.value, now, "POSTED"))
        insertBatch("b-h-seed", seedItemId.value, "ML", 1000, 500_000L, now - 20L * 86_400_000L)
        insertBatch("b-h-alc", alcItemId.value, "ML", 1000, 100_000L, now - 20L * 86_400_000L)
        insertBatch("b-h-meth", methItemId.value, "ML", 500, 25_000L, now - 20L * 86_400_000L)
        insertBatch("b-h-bot", botItemId.value, "UNIT", 50, 250_000L, now - 20L * 86_400_000L)

        SetMethanolWashConfigUseCase(RoomMethanolWashConfigRepository(database), clock)
            .execute(ownerSession(), SetMethanolWashConfigInput(enabled = true, mlPerBottle = 5))
        Unit
    }

    @After
    fun tearDown() {
        database.close()
        dbFile.delete()
    }

    private suspend fun insertLicense(
        tenantId: String,
        status: SubscriptionStatus,
        recovery: Int,
        clockAnomaly: Int,
        paidExpired: Boolean = false,
        graceExpired: Boolean = false
    ) {
        val onboarding = database.onboardingLicenseDao()
        val existing = onboarding.getLicenseStateByTenant(tenantId)
        val paidExp = if (paidExpired) now - 5L * 86_400_000L else now + 30L * 86_400_000L
        val graceExp = if (graceExpired) now - 1L * 86_400_000L else paidExp + 30L * 86_400_000L
        val entity = LicenseStateEntity(
            id = existing?.id ?: "lic-$tenantId",
            tenantId = tenantId,
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = status,
            demoStartedAt = null,
            demoExpiresAt = null,
            paidPeriodStartedAt = now - 60L * 86_400_000L,
            paidPeriodExpiresAt = paidExp,
            graceExpiresAt = graceExp,
            recoveryMode = recovery,
            lastVerifiedAt = now,
            lastTrustedTime = now,
            lastSequence = (existing?.lastSequence ?: 0L) + 1L,
            lastPayload = null,
            lastSignature = null,
            clockAnomaly = clockAnomaly,
            updatedAt = now
        )
        if (existing == null) {
            onboarding.insertLicenseState(entity)
        } else {
            onboarding.updateLicenseState(entity)
        }
    }

    private suspend fun insertBatch(id: String, itemId: String, unitType: String, qty: Int, totalCost: Long, receivedAt: Long) {
        val scaled = BigInteger.valueOf(totalCost)
            .multiply(BigInteger.valueOf(InventoryCostConstants.COST_SCALE))
            .divide(BigInteger.valueOf(qty.toLong()))
            .longValueExact()
        val plId = "pl-$id"
        database.catalogStockCoreDao().insertPurchaseLine(
            PurchaseLineEntity(plId, tenantA.value, "pur-h", itemId, qty, unitType, totalCost, 0L, totalCost, receivedAt)
        )
        database.catalogStockCoreDao().insertInventoryBatch(
            InventoryBatchEntity(id, tenantA.value, itemId, plId, receivedAt, null, qty, qty, unitType, totalCost, scaled, totalCost, receivedAt)
        )
    }

    private fun ownerSession(tenantId: TenantId = tenantA) = SessionContext(
        tenantId = tenantId,
        userId = if (tenantId == tenantA) ownerA else ownerB,
        role = UserRole.OWNER,
        deviceId = if (tenantId == tenantA) deviceA else deviceB,
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION", "VIEW_HISTORY", "EXPORT_REPORT", "LOCAL_CATALOG"),
            verifiedAtEpochMillis = now
        ),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.OWNER),
        isAuthenticated = true
    )

    private fun cashierSession(
        permissions: Set<String> = PermissionCatalog.defaultPermissionsFor(UserRole.CASHIER)
    ) = SessionContext(
        tenantId = tenantA,
        userId = cashierSiti,
        role = UserRole.CASHIER,
        deviceId = deviceA,
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION", "VIEW_HISTORY"),
            verifiedAtEpochMillis = now
        ),
        effectivePermissions = permissions,
        isAuthenticated = true
    )

    private suspend fun checkoutTx(
        session: SessionContext,
        customerName: String?,
        paymentMethod: PaymentMethod,
        withWash: Boolean,
        includeBottle: Boolean
    ): String {
        seq += 1
        val cashRepo = RoomCashSessionRepository(database, clock, monotonicExpectedWallTimeProvider = { monotonicExpected })
        val activeState = cashRepo.getActiveCashSession(session)
        if (activeState is DomainResult.Success &&
            activeState.data.ownActiveSession == null &&
            activeState.data.lockingOpenSession == null
        ) {
            OpenCashSessionUseCase(cashRepo).execute(
                session,
                OpenCashSessionInput(openingCash = Rupiah(100_000L), idempotencyKey = "open-$seq")
            )
        }
        val cartRepo = RoomCartRepository(database)
        val cart = (GetOrCreateActiveCartUseCase(cartRepo, clock).execute(session) as DomainResult.Success).data
        val addLine = AddCartLineUseCase(cartRepo, clock)
        assertTrue(
            addLine.execute(
                session,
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
                    methanolWashEnabled = withWash
                )
            ) is DomainResult.Success
        )
        var total = 120_000L
        if (includeBottle) {
            assertTrue(
                addLine.execute(
                    session,
                    AddCartLineInput(
                        cartId = cart.id,
                        productId = bottleProdId,
                        inventoryItemId = botItemId,
                        itemType = SaleItemType.BOTTLE,
                        quantity = 1,
                        unitPriceSnapshot = Rupiah(15_000L)
                    )
                ) is DomainResult.Success
            )
            total += 15_000L
        }
        val res = CheckoutCartUseCase(
            RoomCheckoutRepository(database, clock, monotonicExpectedWallTimeProvider = { monotonicExpected })
        ).execute(
            session,
            CheckoutCartInput(
                cartId = cart.id,
                checkoutAttemptId = "chk-h-$seq",
                customerName = customerName,
                payments = listOf(PaymentLineInput(paymentMethod, Rupiah(total)))
            )
        )
        assertTrue(res is DomainResult.Success)
        return (res as DomainResult.Success).data.transactionId
    }

    @Test
    fun tc082_searchAndFilterHistoryByQueryStatusPaymentAndZoneDateRange() = runBlocking {
        val tBase = ZonedDateTime.of(2026, 12, 10, 23, 50, 0, 0, zoneId).toInstant().toEpochMilli()
        now = tBase
        insertLicense(tenantA.value, SubscriptionStatus.ACTIVE, recovery = 0, clockAnomaly = 0)
        val txOldQris = checkoutTx(cashierSession(), customerName = "Andi Wijaya", paymentMethod = PaymentMethod.QRIS, withWash = true, includeBottle = true)

        // Hari ini: 21 Des 2026
        now = ZonedDateTime.of(2026, 12, 21, 9, 0, 0, 0, zoneId).toInstant().toEpochMilli()
        val txTodayCash = checkoutTx(cashierSession(), customerName = "Bima Pratama", paymentMethod = PaymentMethod.CASH, withWash = false, includeBottle = false)

        now = ZonedDateTime.of(2026, 12, 21, 12, 0, 0, 0, zoneId).toInstant().toEpochMilli()
        val txTodayTransfer = checkoutTx(cashierSession(), customerName = "Citra Kirana", paymentMethod = PaymentMethod.TRANSFER, withWash = true, includeBottle = true)

        // Refund penuh txTodayTransfer agar status berubah REFUNDED
        val detail = database.checkoutDao().getSaleLinesByTransaction(tenantA.value, txTodayTransfer)
        val refundRes = CreateRefundUseCase(RoomRefundRepository(database, clock)).execute(
            ownerSession(),
            CreateRefundInput(
                transactionId = txTodayTransfer,
                mode = RefundMode.FULL,
                lines = detail.map { RefundLineInput(it.id, it.quantity) },
                payments = listOf(RefundPaymentInput(PaymentMethod.TRANSFER, Rupiah(135_000L), "TRF-RFD")),
                reason = "Pembeli ganti varian",
                idempotencyKey = "rfd-h-full"
            )
        )
        assertTrue(refundRes is DomainResult.Success)

        val searchUseCase = SearchTransactionHistoryUseCase(
            RoomTransactionHistoryRepository(database, clock) { monotonicExpected }
        )

        // 1. Cari by nama pelanggan "Andi"
        val byCustomer = (searchUseCase.execute(cashierSession(), TransactionHistoryFilter(query = "Andi", zoneId = zoneId.id)) as DomainResult.Success).data
        assertEquals(1, byCustomer.items.size)
        assertEquals(txOldQris, byCustomer.items.single().transactionId)

        // 2. Cari by nama kasir "Siti"
        val byCashier = (searchUseCase.execute(ownerSession(), TransactionHistoryFilter(query = "Siti", zoneId = zoneId.id)) as DomainResult.Success).data
        assertEquals(3, byCashier.items.size)
        assertTrue(byCashier.items.all { it.cashierNameSnapshot.contains("Siti") })

        // 3. Cari by nomor transaksi
        val trxNumber = byCustomer.items.single().transactionNumber
        val byNumber = (searchUseCase.execute(cashierSession(), TransactionHistoryFilter(query = trxNumber, zoneId = zoneId.id)) as DomainResult.Success).data
        assertEquals(1, byNumber.items.size)
        assertEquals(trxNumber, byNumber.items.single().transactionNumber)

        // 4. Filter status REFUNDED & metode bayar CASH
        val byRefunded = (searchUseCase.execute(ownerSession(), TransactionHistoryFilter(statuses = setOf(SaleTransactionStatus.REFUNDED), zoneId = zoneId.id)) as DomainResult.Success).data
        assertEquals(listOf(txTodayTransfer), byRefunded.items.map { it.transactionId })

        val byCashMethod = (searchUseCase.execute(ownerSession(), TransactionHistoryFilter(paymentMethods = setOf(PaymentMethod.CASH), zoneId = zoneId.id)) as DomainResult.Success).data
        assertEquals(listOf(txTodayCash), byCashMethod.items.map { it.transactionId })

        // 5. Filter TODAY berdasarkan Asia/Jakarta (hanya 2 transaksi tanggal 21 Des)
        val (todayStart, todayEnd) = HistoryPeriodBoundary.resolvePresetRange(HistoryPeriodPreset.TODAY, now, zoneId)
        val todayList = (searchUseCase.execute(
            cashierSession(),
            TransactionHistoryFilter(startEpochMillis = todayStart, endEpochMillis = todayEnd, zoneId = zoneId.id)
        ) as DomainResult.Success).data
        assertEquals(2, todayList.items.size)
        assertFalse(todayList.items.any { it.transactionId == txOldQris })

        // 6. Isolasi lintas tenant: tenantB tidak melihat transaksi tenantA
        val tenantBRes = (searchUseCase.execute(ownerSession(tenantB), TransactionHistoryFilter(zoneId = zoneId.id)) as DomainResult.Success).data
        assertTrue(tenantBRes.items.isEmpty())
    }

    @Test
    fun tc082_snapshotImmutableZeroHppOrMethanolLeakAndPermissionGuards() = runBlocking {
        val txId = checkoutTx(cashierSession(), customerName = "Dewi", paymentMethod = PaymentMethod.CASH, withWash = true, includeBottle = true)

        // Mutasi master data setelah transaksi selesai (rename produk, ubah harga)
        database.catalogStockCoreDao().updateProduct(
            ProductCatalogEntity(fragProdId.value, tenantA.value, "FRAGRANCE", "Oud Velvet REBRANDED", "NewHouse", 1, now + 1000L, now + 1000L)
        )
        database.catalogStockCoreDao().insertItemPricing(
            ItemPricingEntity("pr-h1-new", tenantA.value, fragProdId.value, seedItemId.value, "SEED_SELL_PER_ML", 9_500L, now, null, 1, now + 1000L)
        )

        val receiptRepo = RoomReceiptRepository(database, clock, monotonicExpectedWallTimeProvider = { monotonicExpected })
        val snapRes = GetReceiptUseCase(receiptRepo).execute(cashierSession(), txId)
        assertTrue(snapRes is DomainResult.Success)
        val snap = (snapRes as DomainResult.Success).data
        assertTrue(snap.lines.any { it.itemNameSnapshot == "Oud Velvet" })
        assertFalse(snap.lines.any { it.itemNameSnapshot.contains("REBRANDED") })
        assertEquals(135_000L, snap.grandTotal.amount)
        assertTrue(
            snap.lines.any { line ->
                line.services.any { it.customerDisplayLabel.equals(ReceiptConstants.DEFAULT_FREE_WASH_LABEL, ignoreCase = true) }
            }
        )

        val shareRes = ShareReceiptUseCase(receiptRepo).execute(cashierSession(), txId, forceCopy = false)
        assertTrue(shareRes is DomainResult.Success)
        val shareText = (shareRes as DomainResult.Success).data.second
        assertFalse(shareText.contains("HPP", ignoreCase = true))
        assertFalse(shareText.contains("Metanol", ignoreCase = true))
        assertFalse(shareText.contains("5 ml", ignoreCase = true))

        // REPRINT_RECEIPT ditolak jika dicabut saat cetak salinan
        database.tenantCoreDao().insertPermission(
            UserPermissionEntity("up-1", tenantA.value, cashierSiti.value, TransactionHistoryConstants.PERMISSION_VIEW_TRANSACTION_HISTORY, 1, ownerA.value, now)
        )
        database.tenantCoreDao().insertPermission(
            UserPermissionEntity("up-2", tenantA.value, cashierSiti.value, "REPRINT_RECEIPT", 0, ownerA.value, now)
        )
        val copyDenied = ShareReceiptUseCase(receiptRepo).execute(
            cashierSession(permissions = setOf(TransactionHistoryConstants.PERMISSION_VIEW_TRANSACTION_HISTORY)),
            txId,
            forceCopy = true
        )
        assertTrue(copyDenied is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (copyDenied as DomainResult.Failure).code)

        // CASHIER ditolak mengakses laporan finansial OWNER
        val reportDenied = GetBasicFinancialReportUseCase(RoomBasicReportRepository(database, clock)).execute(
            cashierSession(),
            BasicReportQuery(now - 86_400_000L, now + 86_400_000L, zoneId.id)
        )
        assertTrue(reportDenied is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (reportDenied as DomainResult.Failure).code)

        // VIEW_TRANSACTION_HISTORY tetap boleh di GRACE_PERIOD, EXPIRED, dan clockAnomaly; diblokir di RECOVERY_MODE
        val searchUseCase = SearchTransactionHistoryUseCase(RoomTransactionHistoryRepository(database, clock) { monotonicExpected })
        insertLicense(tenantA.value, SubscriptionStatus.EXPIRED, recovery = 0, clockAnomaly = 1, paidExpired = true)
        assertTrue(searchUseCase.execute(ownerSession(), TransactionHistoryFilter(zoneId = zoneId.id)) is DomainResult.Success)
        assertTrue(GetReceiptUseCase(receiptRepo).execute(ownerSession(), txId) is DomainResult.Success)

        insertLicense(tenantA.value, SubscriptionStatus.RECOVERY_MODE, recovery = 1, clockAnomaly = 0, paidExpired = true, graceExpired = true)
        val recHist = searchUseCase.execute(ownerSession(), TransactionHistoryFilter(zoneId = zoneId.id))
        assertTrue(recHist is DomainResult.Failure)
        assertEquals(ErrorCode.LICENSE_EXPIRED, (recHist as DomainResult.Failure).code)
        val recReceipt = GetReceiptUseCase(receiptRepo).execute(ownerSession(), txId)
        assertTrue(recReceipt is DomainResult.Failure)
        assertEquals(ErrorCode.LICENSE_EXPIRED, (recReceipt as DomainResult.Failure).code)
    }
}
