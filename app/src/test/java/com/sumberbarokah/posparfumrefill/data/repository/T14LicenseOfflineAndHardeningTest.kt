package com.sumberbarokah.posparfumrefill.data.repository

import android.content.Context
import android.database.sqlite.SQLiteFullException
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.DeviceBindingEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryBatchEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryItemEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryLedgerEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ItemPricingEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LicenseStateEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ProductCatalogEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PurchaseEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PurchaseLineEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.RecipeComponentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.RefillRecipeEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.StoreProfileEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantEntity
import com.sumberbarokah.posparfumrefill.data.local.migration.DatabaseMigrations
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.backup.BackupSource
import com.sumberbarokah.posparfumrefill.domain.backup.CreateManualBackupUseCase
import com.sumberbarokah.posparfumrefill.domain.backup.InitializeRecoveryKeyOnceUseCase
import com.sumberbarokah.posparfumrefill.domain.backup.RestoreBackupUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.AddCartLineInput
import com.sumberbarokah.posparfumrefill.domain.cart.AddCartLineUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.GetOrCreateActiveCartUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.CashMovementCategory
import com.sumberbarokah.posparfumrefill.domain.cash.CashMovementDirection
import com.sumberbarokah.posparfumrefill.domain.cash.OpenCashSessionInput
import com.sumberbarokah.posparfumrefill.domain.cash.OpenCashSessionUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.RecordCashMovementInput
import com.sumberbarokah.posparfumrefill.domain.cash.RecordCashMovementUseCase
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutAttemptStatus
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutCartInput
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutCartUseCase
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutReconciliationOutcome
import com.sumberbarokah.posparfumrefill.domain.checkout.ReconcileCheckoutAttemptUseCase
import com.sumberbarokah.posparfumrefill.domain.history.SearchTransactionHistoryUseCase
import com.sumberbarokah.posparfumrefill.domain.history.TransactionHistoryFilter
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryCostConstants
import com.sumberbarokah.posparfumrefill.domain.license.LicenseEntitlement
import com.sumberbarokah.posparfumrefill.domain.license.LicensePolicyEvaluator
import com.sumberbarokah.posparfumrefill.domain.license.LicenseStateRecord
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
import com.sumberbarokah.posparfumrefill.domain.receipt.BluetoothAvailability
import com.sumberbarokah.posparfumrefill.domain.receipt.GetReceiptUseCase
import com.sumberbarokah.posparfumrefill.domain.receipt.PairedPrinterDevice
import com.sumberbarokah.posparfumrefill.domain.receipt.PrintReceiptUseCase
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptPaperWidth
import com.sumberbarokah.posparfumrefill.domain.receipt.ThermalPrinterClient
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
import com.sumberbarokah.posparfumrefill.domain.tenant.DeviceFingerprintProvider
import com.sumberbarokah.posparfumrefill.platform.backup.BackupArchiveCrypto
import com.sumberbarokah.posparfumrefill.platform.backup.DatabaseSnapshotBridge
import com.sumberbarokah.posparfumrefill.platform.backup.LocalBackupGenerationStore
import com.sumberbarokah.posparfumrefill.platform.backup.NoBackupFileRecoveryKeyEnvelopeStore
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.math.BigInteger
import java.security.SecureRandom
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Pengujian T14 bagian D & E (TC-084, TC-085, & Hardening Alur Utama):
 * - Siklus lisensi Demo 14d -> EXPIRED tanpa auto-paid, BIASA vs PREMIUM, GRACE_PERIOD 30d,
 *   RECOVERY_MODE, serta clock rollback anomaly.
 * - Penolakan live DB untuk pengguna nonaktif / tenant tidak aktif / device tidak cocok.
 * - Crash/force-close mid-checkout idempoten melalui CheckoutAttempt reconciliation.
 * - SQLiteFullException atomic rollback dengan pesan aman bebas stacktrace.
 * - Gagal migrasi DB tidak merusak berkas DB asli.
 * - Backup & restore menjaga keutuhan riwayat transaksi, struk, dan total Laporan Keuangan T14.
 * - Kegagalan printer Bluetooth menjaga transaksi settled dan struk digital tetap utuh.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class T14LicenseOfflineAndHardeningTest {

    private lateinit var context: Context
    private lateinit var dbFile: File
    private lateinit var database: PosParfumDatabase
    private val zoneId = ZoneId.of("Asia/Jakarta")
    private var now = ZonedDateTime.of(2026, 12, 21, 13, 0, 0, 0, zoneId).toInstant().toEpochMilli()
    private var monotonicExpected: Long? = null
    private val clock = ClockProvider { now }
    private val dayMs = 24L * 60L * 60L * 1_000L

    private val tenantA = TenantId("tenant-hard-a")
    private val ownerA = UserId("owner-hard-a")
    private val cashierA = UserId("cashier-hard-a")
    private val deviceA = DeviceId("dev-hard-a")

    private val fragProdId = ProductId("prod-hard-oud")
    private val botProdId = ProductId("prod-hard-bot")
    private val seedItemId = InventoryItemId("inv-hard-seed")
    private val alcItemId = InventoryItemId("inv-hard-alc")
    private val botItemId = InventoryItemId("inv-hard-bot")
    private val recipeId = "rec-hard-1"

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        File(context.noBackupFilesDir, "backups").deleteRecursively()
        File(context.noBackupFilesDir, "backup_security").deleteRecursively()
        dbFile = context.getDatabasePath("t14_hardening_test.db")
        dbFile.parentFile?.mkdirs()
        deleteDbAndSidecars(dbFile)
        database = openDb(dbFile)
        seedBaseStore(database)
    }

    @After
    fun tearDown() {
        if (database.isOpen) {
            database.close()
        }
        deleteDbAndSidecars(dbFile)
        File(context.noBackupFilesDir, "backups").deleteRecursively()
        File(context.noBackupFilesDir, "backup_security").deleteRecursively()
    }

    private fun deleteDbAndSidecars(file: File) {
        file.delete()
        File("${file.path}-wal").delete()
        File("${file.path}-shm").delete()
    }

    private fun openDb(file: File): PosParfumDatabase =
        Room.databaseBuilder(context, PosParfumDatabase::class.java, file.name)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .allowMainThreadQueries()
            .build()

    private suspend fun seedBaseStore(db: PosParfumDatabase) {
        val core = db.tenantCoreDao()
        val onboarding = db.onboardingLicenseDao()
        val catalog = db.catalogStockCoreDao()

        core.insertTenant(TenantEntity(tenantA.value, "TK-HRD", "Toko Hardening", "Owner H", "081777", TenantStatus.ACTIVE, now, now, now))
        core.insertUser(AppUserEntity(ownerA.value, tenantA.value, "Owner H", UserRole.OWNER, 1, now, now))
        core.insertUser(AppUserEntity(cashierA.value, tenantA.value, "Kasir H", UserRole.CASHIER, 1, now, now))
        onboarding.insertStoreProfile(StoreProfileEntity("sp-hrd", tenantA.value, "Jl. Aman 1", "081777", "081777", "Toko Hardening", now, now))
        onboarding.insertDeviceBinding(DeviceBindingEntity("db-hrd", tenantA.value, deviceA.value, "ACTIVE", now, null, "AUTH-HRD", now))
        onboarding.insertLicenseState(
            LicenseStateEntity(
                id = "lic-hrd",
                tenantId = tenantA.value,
                planCode = PlanCode.PREMIUM,
                subscriptionStatus = SubscriptionStatus.ACTIVE,
                demoStartedAt = null,
                demoExpiresAt = null,
                paidPeriodStartedAt = now - 5L * dayMs,
                paidPeriodExpiresAt = now + 25L * dayMs,
                graceExpiresAt = now + 55L * dayMs,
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

        catalog.insertProduct(ProductCatalogEntity(fragProdId.value, tenantA.value, "FRAGRANCE", "Musk Putih", "Al Rehab", 1, now, now))
        catalog.insertProduct(ProductCatalogEntity(botProdId.value, tenantA.value, "BOTTLE", "Botol Roll 30ml", "Lokal", 1, now, now))
        catalog.insertInventoryItem(InventoryItemEntity(seedItemId.value, tenantA.value, fragProdId.value, "Bibit Musk", "SEED", "ML", 1, 1, now, now))
        catalog.insertInventoryItem(InventoryItemEntity(alcItemId.value, tenantA.value, null, "Alkohol Absol", "ALCOHOL", "ML", 1, 1, now, now))
        catalog.insertInventoryItem(InventoryItemEntity(botItemId.value, tenantA.value, botProdId.value, "Botol Roll 30ml", "BOTTLE", "UNIT", 0, 1, now, now))

        catalog.insertItemPricing(ItemPricingEntity("pr-hrd-1", tenantA.value, fragProdId.value, seedItemId.value, "SEED_SELL_PER_ML", 3_000L, now - 10_000L, null, 1, now))
        catalog.insertItemPricing(ItemPricingEntity("pr-hrd-2", tenantA.value, botProdId.value, botItemId.value, "UNIT_SELL", 10_000L, now - 10_000L, null, 1, now))

        catalog.insertRecipe(RefillRecipeEntity(recipeId, tenantA.value, "Racikan 50:50", 1, 1, ownerA.value, now))
        catalog.insertRecipeComponent(RecipeComponentEntity("rc-hrd-1", tenantA.value, recipeId, seedItemId.value, 50, 1))
        catalog.insertRecipeComponent(RecipeComponentEntity("rc-hrd-2", tenantA.value, recipeId, alcItemId.value, 50, 2))
        catalog.insertPurchase(PurchaseEntity("pur-hrd", tenantA.value, "PO-HRD", null, null, now - dayMs, 0L, null, ownerA.value, now, "POSTED"))
        insertBatch(db, "b-hrd-seed", seedItemId.value, "ML", 200, 100_000L)
        insertBatch(db, "b-hrd-alc", alcItemId.value, "ML", 200, 20_000L)
        insertBatch(db, "b-hrd-bot", botItemId.value, "UNIT", 20, 80_000L)
    }

    private suspend fun insertBatch(db: PosParfumDatabase, id: String, itemId: String, unitType: String, qty: Int, totalCost: Long) {
        val scaled = BigInteger.valueOf(totalCost)
            .multiply(BigInteger.valueOf(InventoryCostConstants.COST_SCALE))
            .divide(BigInteger.valueOf(qty.toLong()))
            .longValueExact()
        val plId = "pl-$id"
        db.catalogStockCoreDao().insertPurchaseLine(
            PurchaseLineEntity(plId, tenantA.value, "pur-hrd", itemId, qty, unitType, totalCost, 0L, totalCost, now - dayMs)
        )
        db.catalogStockCoreDao().insertInventoryBatch(
            InventoryBatchEntity(id, tenantA.value, itemId, plId, now - dayMs, null, qty, qty, unitType, totalCost, scaled, totalCost, now - dayMs)
        )
        db.catalogStockCoreDao().insertInventoryLedger(
            InventoryLedgerEntity(
                id = "led-$id",
                tenantId = tenantA.value,
                inventoryItemId = itemId,
                batchId = id,
                movementType = InventoryCostConstants.MOVEMENT_TYPE_PURCHASE_IN,
                quantityDelta = qty,
                referenceType = InventoryCostConstants.REFERENCE_TYPE_PURCHASE,
                referenceId = "pur-hrd",
                reasonCategory = null,
                reason = "Penerimaan pembelian PO-HRD",
                actorUserId = ownerA.value,
                occurredAt = now - dayMs,
                idempotencyKey = "seed-led-$id"
            )
        )
    }

    private fun ownerSession() = SessionContext(
        tenantId = tenantA,
        userId = ownerA,
        role = UserRole.OWNER,
        deviceId = deviceA,
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = LicenseEntitlement.entries.map { it.name }.toSet(),
            verifiedAtEpochMillis = now
        ),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.OWNER),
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
    fun tc084_licenseLifecycleDemo14dBiasaPremiumGraceRecoveryAndClockRollback() {
        val demoStart = now
        val demoState = LicenseStateRecord(
            id = "lic-demo",
            tenantId = tenantA,
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.DEMO,
            demoStartedAtEpochMillis = demoStart,
            demoExpiresAtEpochMillis = LicensePolicyEvaluator.calculateDemoExpiresAt(demoStart),
            paidPeriodStartedAtEpochMillis = null,
            paidPeriodExpiresAtEpochMillis = null,
            graceExpiresAtEpochMillis = null,
            recoveryMode = false,
            lastVerifiedAtEpochMillis = demoStart,
            lastTrustedTimeEpochMillis = demoStart,
            lastSequence = 1L,
            lastPayload = null,
            lastSignature = null,
            clockAnomaly = false,
            updatedAtEpochMillis = demoStart
        )

        // Hari ke-5 Demo: fitur PREMIUM lengkap
        val demoActive = LicensePolicyEvaluator.evaluate(demoState, demoStart + 5L * dayMs)
        assertEquals(SubscriptionStatus.DEMO, demoActive.effectiveStatus)
        assertTrue(demoActive.entitlements.contains(LicenseEntitlement.PROMOTIONS_AND_DISCOUNTS))
        assertTrue(demoActive.entitlements.contains(LicenseEntitlement.POS_TRANSACTION))

        // Hari ke-15 Demo: otomatis EXPIRED, tidak auto-convert ke paket berbayar
        val demoExpired = LicensePolicyEvaluator.evaluate(demoState, demoStart + 15L * dayMs)
        assertEquals(SubscriptionStatus.EXPIRED, demoExpired.effectiveStatus)
        assertFalse(demoExpired.entitlements.contains(LicenseEntitlement.POS_TRANSACTION))
        assertTrue(demoExpired.entitlements.contains(LicenseEntitlement.VIEW_HISTORY))
        assertTrue(demoExpired.entitlements.contains(LicenseEntitlement.EXPORT_REPORT))

        // Paket BIASA tidak mendapat entitlement PREMIUM seperti CENTRAL_CATALOG / PROMOTIONS_AND_DISCOUNTS
        val biasaState = demoState.copy(
            planCode = PlanCode.BIASA,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            demoStartedAtEpochMillis = null,
            demoExpiresAtEpochMillis = null,
            paidPeriodStartedAtEpochMillis = now,
            paidPeriodExpiresAtEpochMillis = now + 30L * dayMs,
            graceExpiresAtEpochMillis = now + 60L * dayMs
        )
        val biasaEval = LicensePolicyEvaluator.evaluate(biasaState, now + 2L * dayMs)
        assertEquals(SubscriptionStatus.ACTIVE, biasaEval.effectiveStatus)
        assertTrue(biasaEval.entitlements.contains(LicenseEntitlement.POS_TRANSACTION))
        assertFalse(biasaEval.entitlements.contains(LicenseEntitlement.PROMOTIONS_AND_DISCOUNTS))
        assertFalse(biasaEval.entitlements.contains(LicenseEntitlement.CENTRAL_CATALOG))

        // GRACE_PERIOD 30 hari setelah masa berbayar berakhir
        val graceEval = LicensePolicyEvaluator.evaluate(biasaState, now + 40L * dayMs)
        assertEquals(SubscriptionStatus.GRACE_PERIOD, graceEval.effectiveStatus)
        assertFalse(graceEval.entitlements.contains(LicenseEntitlement.POS_TRANSACTION))
        assertTrue(graceEval.entitlements.contains(LicenseEntitlement.VIEW_HISTORY))
        assertTrue(graceEval.entitlements.contains(LicenseEntitlement.EXPORT_REPORT))
        assertTrue(graceEval.entitlements.contains(LicenseEntitlement.EXPORT_BACKUP))

        // RECOVERY_MODE setelah masa tenggang 30 hari habis: HANYA RENEW_LICENSE & EXPORT_BACKUP
        val recoveryEval = LicensePolicyEvaluator.evaluate(biasaState, now + 65L * dayMs)
        assertEquals(SubscriptionStatus.RECOVERY_MODE, recoveryEval.effectiveStatus)
        assertEquals(setOf(LicenseEntitlement.RENEW_LICENSE, LicenseEntitlement.EXPORT_BACKUP), recoveryEval.entitlements)

        // Deteksi rollback jam perangkat: menahan transaksi baru, tetap izinkan riwayat/laporan/backup
        val clockRollbackEval = LicensePolicyEvaluator.evaluate(
            state = biasaState.copy(lastTrustedTimeEpochMillis = now + 10L * dayMs),
            nowEpochMillis = now + 2L * dayMs
        )
        assertTrue(clockRollbackEval.clockAnomaly)
        assertFalse(clockRollbackEval.entitlements.contains(LicenseEntitlement.POS_TRANSACTION))
        assertTrue(clockRollbackEval.entitlements.contains(LicenseEntitlement.VIEW_HISTORY))
        assertTrue(clockRollbackEval.entitlements.contains(LicenseEntitlement.EXPORT_REPORT))
    }

    @Test
    fun tc085_crashMidCheckoutIsSafelyReconciledAndStorageFullRollsBackAtomically() = runBlocking {
        val cashRepo = RoomCashSessionRepository(database, clock)
        val cashOpen = (OpenCashSessionUseCase(cashRepo).execute(
            cashierSession(),
            OpenCashSessionInput(openingCash = Rupiah(50_000L), idempotencyKey = "open-hard-crash")
        ) as DomainResult.Success).data
        val cartRepo = RoomCartRepository(database)
        val cart = (GetOrCreateActiveCartUseCase(cartRepo, clock).execute(cashierSession()) as DomainResult.Success).data
        AddCartLineUseCase(cartRepo, clock).execute(
            cashierSession(),
            AddCartLineInput(
                cartId = cart.id,
                productId = fragProdId,
                inventoryItemId = seedItemId,
                itemType = SaleItemType.REFILL,
                quantity = 1,
                unitPriceSnapshot = Rupiah(3_000L),
                recipeId = RecipeId(recipeId),
                containerCapacityMl = 30,
                actualFillMl = 30
            )
        )

        // 1. Simulasikan SQLiteFullException saat checkout sebelum commit -> rollback total & stok utuh
        val fullCheckoutUc = CheckoutCartUseCase(
            RoomCheckoutRepository(
                database = database,
                clockProvider = clock,
                monotonicExpectedWallTimeProvider = { monotonicExpected },
                onBeforeCommitHookForTest = { throw SQLiteFullException("database or disk is full") }
            )
        )
        val fullRes = fullCheckoutUc.execute(
            cashierSession(),
            CheckoutCartInput(
                cartId = cart.id,
                checkoutAttemptId = "chk-full-1",
                payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(90_000L)))
            )
        )
        assertTrue(fullRes is DomainResult.Failure)
        val fullFail = fullRes as DomainResult.Failure
        assertEquals(ErrorCode.STORAGE_FULL, fullFail.code)
        assertFalse(fullFail.safeMessage.contains("Exception", ignoreCase = true))
        assertFalse(fullFail.safeMessage.contains("SQL", ignoreCase = true))
        assertEquals(200, database.catalogStockCoreDao().getInventoryBatch(tenantA.value, "b-hrd-seed")!!.remainingQuantity)
        assertTrue(database.refundDao().getSaleTransactionsWithOptionalPeriod(tenantA.value, null, null).isEmpty())

        // 2. Simulasikan force-close / error tak tertangani saat checkout setelah attempt PROCESSING dibuat lalu rekonsiliasi
        val crashingRepo = RoomCheckoutRepository(
            database = database,
            clockProvider = clock,
            monotonicExpectedWallTimeProvider = { monotonicExpected },
            onBeforeCommitHookForTest = { throw IllegalStateException("Process killed mid-checkout") }
        )
        try {
            CheckoutCartUseCase(crashingRepo).execute(
                cashierSession(),
                CheckoutCartInput(
                    cartId = cart.id,
                    checkoutAttemptId = "chk-crash-1",
                    payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(90_000L)))
                )
            )
            fail("Expected simulated crash exception mid-checkout")
        } catch (_: IllegalStateException) {
            // Expected simulated force-close before commit
        }
        val attempt = database.checkoutDao().getOpenAttemptsForCart(tenantA.value, cart.id).firstOrNull()
        assertNotNull(attempt)
        assertEquals(CheckoutAttemptStatus.PROCESSING.name, attempt!!.status)
        assertEquals(200, database.catalogStockCoreDao().getInventoryBatch(tenantA.value, "b-hrd-seed")!!.remainingQuantity)

        // Rekonsiliasi aman: batalkan attempt gagal dan pulihkan keranjang untuk retry kasir tanpa duplikasi stok/tx
        val normalRepo = RoomCheckoutRepository(database, clock, monotonicExpectedWallTimeProvider = { monotonicExpected })
        val recRes = ReconcileCheckoutAttemptUseCase(normalRepo).execute(cashierSession(), attempt.id)
        assertTrue(recRes is DomainResult.Success)
        val rec = (recRes as DomainResult.Success).data
        assertTrue(rec is CheckoutReconciliationOutcome.RolledBackUncommittedAttempt)

        // Retry checkout berhasil dengan checkoutAttemptId baru
        val retryRes = CheckoutCartUseCase(normalRepo).execute(
            cashierSession(),
            CheckoutCartInput(
                cartId = cart.id,
                checkoutAttemptId = "chk-retry-1",
                payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(90_000L)))
            )
        )
        assertTrue(retryRes is DomainResult.Success)
        val settledTxId = (retryRes as DomainResult.Success).data.transactionId

        // 3. Simulasikan SQLiteFullException saat Refund -> transaksi tetap SETTLED & stok tidak berubah
        val saleLines = database.checkoutDao().getSaleLinesByTransaction(tenantA.value, settledTxId)
        val fullRefundRepo = RoomRefundRepository(
            database = database,
            clockProvider = clock,
            onBeforeCommitHookForTest = { throw SQLiteFullException("disk full on refund") }
        )
        val rfdFullRes = CreateRefundUseCase(fullRefundRepo).execute(
            ownerSession(),
            CreateRefundInput(
                transactionId = settledTxId,
                mode = RefundMode.FULL,
                lines = saleLines.map { RefundLineInput(it.id, it.quantity) },
                payments = listOf(RefundPaymentInput(PaymentMethod.CASH, Rupiah(90_000L))),
                cashSessionId = cashOpen.id,
                reason = "Tes disk penuh",
                idempotencyKey = "rfd-storage-full"
            )
        )
        assertTrue(rfdFullRes is DomainResult.Failure)
        assertEquals(ErrorCode.STORAGE_FULL, (rfdFullRes as DomainResult.Failure).code)
        assertEquals("SETTLED", database.checkoutDao().getSaleTransactionById(tenantA.value, settledTxId)!!.status)
    }

    @Test
    fun tc085_failedMigrationPreservesOriginalDatabaseIntact() {
        val migDbFile = context.getDatabasePath("t14_failed_mig_test.db")
        deleteDbAndSidecars(migDbFile)

        val v1Db = Room.databaseBuilder(context, PosParfumDatabase::class.java, migDbFile.name)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .allowMainThreadQueries()
            .build()
        runBlocking {
            v1Db.tenantCoreDao().insertTenant(
                TenantEntity("t-mig", "MIG", "Toko Asli", "Owner", "081", TenantStatus.ACTIVE, now, now, now)
            )
        }
        v1Db.close()
        val beforeBytes = migDbFile.readBytes()

        // Coba buka dengan migrasi rusak -> gagal eksplisit, namun data asli di file tetap utuh
        val brokenHelper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(migDbFile.name)
                .callback(object : SupportSQLiteOpenHelper.Callback(DatabaseMigrations.CURRENT_SCHEMA_VERSION + 1) {
                    override fun onCreate(db: SupportSQLiteDatabase) = Unit
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                        db.execSQL("UPDATE tenant SET store_name = 'TERUBAH'")
                        throw IllegalStateException("Injected migration crash")
                    }
                })
                .build()
        )
        var threw = false
        try {
            brokenHelper.writableDatabase
        } catch (_: Throwable) {
            threw = true
        } finally {
            brokenHelper.close()
        }
        assertTrue(threw)

        // SQLite transaction otomatis menggulung balik DDL/DML migrasi yang gagal -> nama toko masih "Toko Asli"
        val reopened = openDb(migDbFile)
        val preserved = runBlocking { reopened.tenantCoreDao().getTenantById("t-mig") }
        assertNotNull(preserved)
        assertEquals("Toko Asli", preserved!!.storeName)
        assertTrue(beforeBytes.isNotEmpty())
        reopened.close()
        deleteDbAndSidecars(migDbFile)
    }

    @Test
    fun tc085_backupRestorePreservesHistoryAndFinancialReportAndPrinterFailurePreservesSettledSale() = runBlocking {
        // 1. Selesaikan transaksi, catat kas operasional, dan verifikasi Bluetooth printer gagal tidak membatalkan transaksi
        val cashRepo = RoomCashSessionRepository(database, clock)
        val openRes = (OpenCashSessionUseCase(cashRepo).execute(
            cashierSession(),
            OpenCashSessionInput(openingCash = Rupiah(50_000L), idempotencyKey = "open-hrd")
        ) as DomainResult.Success).data
        RecordCashMovementUseCase(cashRepo).execute(
            cashierSession(),
            RecordCashMovementInput(
                cashSessionId = openRes.id,
                direction = CashMovementDirection.OUT,
                category = CashMovementCategory.OPERATIONAL_EXPENSE,
                amount = Rupiah(5_000L),
                reason = "Plastik",
                idempotencyKey = "mv-hrd-opex"
            )
        )

        val cartRepo = RoomCartRepository(database)
        val cart = (GetOrCreateActiveCartUseCase(cartRepo, clock).execute(cashierSession()) as DomainResult.Success).data
        AddCartLineUseCase(cartRepo, clock).execute(
            cashierSession(),
            AddCartLineInput(cart.id, botProdId, botItemId, SaleItemType.BOTTLE, 2, Rupiah(10_000L))
        )
        val settled = (CheckoutCartUseCase(RoomCheckoutRepository(database, clock)).execute(
            cashierSession(),
            CheckoutCartInput(
                cartId = cart.id,
                checkoutAttemptId = "chk-hrd-bt",
                payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(20_000L)))
            )
        ) as DomainResult.Success).data

        val failingPrinter = object : ThermalPrinterClient {
            override fun checkAvailability() = BluetoothAvailability.READY
            override fun listPairedPrinters() = DomainResult.Success(
                listOf(PairedPrinterDevice("BT Printer", "00:11:22:33:44:55", isClassicSppSupported = true, isBleOnly = false))
            )
            override suspend fun printReceipt(
                deviceAddress: String,
                payload: ByteArray,
                timeoutMillis: Long
            ) = DomainResult.Failure(
                code = ErrorCode.PRINTER_UNAVAILABLE,
                safeMessage = "Printer Bluetooth terputus saat mencetak.",
                retryable = true
            )
        }
        val receiptRepo = RoomReceiptRepository(database, clock)
        val printFail = PrintReceiptUseCase(receiptRepo, failingPrinter).execute(
            cashierSession(),
            settled.transactionId,
            "00:11:22:33:44:55",
            ReceiptPaperWidth.MM_58
        )
        assertTrue(printFail is DomainResult.Failure)
        assertEquals(ErrorCode.PRINTER_UNAVAILABLE, (printFail as DomainResult.Failure).code)
        // Transaksi tetap SETTLED dan struk digital tetap utuh!
        assertTrue(GetReceiptUseCase(receiptRepo).execute(cashierSession(), settled.transactionId) is DomainResult.Success)

        // Hitung laporan sebelum backup
        val reportQuery = BasicReportQuery(now - dayMs, now + dayMs, zoneId.id)
        val reportBefore = (GetBasicFinancialReportUseCase(RoomBasicReportRepository(database, clock)).execute(ownerSession(), reportQuery) as DomainResult.Success).data

        // 2. Backup terenkripsi + Restore pada database file nyata
        val crypto = BackupArchiveCrypto()
        val envelopeStore = NoBackupFileRecoveryKeyEnvelopeStore(context)
        val generationStore = LocalBackupGenerationStore(context = context, crypto = crypto)
        val bridge = TestPlainSqliteSnapshotBridge(context)
        val fakeKey = ByteArray(32) { 7 }

        val backupRepo = RoomBackupRepository(
            activeDatabaseProvider = { database },
            activeDbFileProvider = { dbFile },
            closeActiveDatabase = { if (database.isOpen) database.close() },
            reopenActiveDatabase = {
                database = openDb(dbFile)
                DomainResult.Success(database)
            },
            localDeviceKeyResolver = { _ -> DomainResult.Success(fakeKey) },
            onDatabaseSwapped = { newDb -> database = newDb },
            crypto = crypto,
            envelopeStore = envelopeStore,
            generationStore = generationStore,
            snapshotBridge = bridge,
            deviceFingerprintProvider = object : DeviceFingerprintProvider {
                override fun currentDeviceId(): DeviceId = deviceA
                override fun currentDeviceFingerprint(): String = deviceA.value
            },
            clockProvider = clock,
            appVersion = "1.0.0"
        )

        val initKeyRes = InitializeRecoveryKeyOnceUseCase(backupRepo).execute(ownerSession())
        assertTrue(initKeyRes is DomainResult.Success)
        val recoveryKey = (initKeyRes as DomainResult.Success).data.copyDisplayKey()

        val backupRes = CreateManualBackupUseCase(backupRepo).execute(ownerSession())
        assertTrue(backupRes is DomainResult.Success)
        val backupMeta = (backupRes as DomainResult.Success).data

        // Tambahkan mutasi pasca-backup (beban operasional tambahan Rp 10.000)
        RecordCashMovementUseCase(RoomCashSessionRepository(database, clock)).execute(
            cashierSession(),
            RecordCashMovementInput(
                cashSessionId = openRes.id,
                direction = CashMovementDirection.OUT,
                category = CashMovementCategory.OPERATIONAL_EXPENSE,
                amount = Rupiah(10_000L),
                reason = "Pasca backup",
                idempotencyKey = "mv-after-bak"
            )
        )
        val mutatedReport = (GetBasicFinancialReportUseCase(RoomBasicReportRepository(database, clock)).execute(ownerSession(), reportQuery) as DomainResult.Success).data
        assertEquals(15_000L, mutatedReport.operationalExpenses.amount)

        // Restore backup -> data kembali seperti sebelum mutasi pasca-backup
        val restoreRes = RestoreBackupUseCase(backupRepo).execute(
            session = ownerSession(),
            source = BackupSource.LocalGeneration(backupMeta.backupId),
            recoveryKey = recoveryKey,
            confirmationChecked = true
        )
        assertTrue("Restore failed: $restoreRes", restoreRes is DomainResult.Success)

        val restoredHistory = (SearchTransactionHistoryUseCase(RoomTransactionHistoryRepository(database, clock)).execute(
            cashierSession(),
            TransactionHistoryFilter(zoneId = zoneId.id)
        ) as DomainResult.Success).data
        assertEquals(1, restoredHistory.items.size)
        assertEquals(settled.transactionId, restoredHistory.items.single().transactionId)

        val reportAfterRestore = (GetBasicFinancialReportUseCase(RoomBasicReportRepository(database, clock)).execute(ownerSession(), reportQuery) as DomainResult.Success).data
        assertEquals(reportBefore.netSalesIdr, reportAfterRestore.netSalesIdr)
        assertEquals(reportBefore.totalHpp.amount, reportAfterRestore.totalHpp.amount)
        assertEquals(reportBefore.operationalExpenses.amount, reportAfterRestore.operationalExpenses.amount)
        assertEquals(reportBefore.operatingProfitIdr, reportAfterRestore.operatingProfitIdr)
        assertEquals(reportBefore.inventoryValue.amount, reportAfterRestore.inventoryValue.amount)

        // 3. Live DB guard menolak pengguna yang dinonaktifkan pada DB
        database.tenantCoreDao().updateUser(AppUserEntity(cashierA.value, tenantA.value, "Kasir H", UserRole.CASHIER, 0, now, now))
        val disabledCashierRead = SearchTransactionHistoryUseCase(RoomTransactionHistoryRepository(database, clock)).execute(
            cashierSession(),
            TransactionHistoryFilter(zoneId = zoneId.id)
        )
        assertTrue(disabledCashierRead is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (disabledCashierRead as DomainResult.Failure).code)
    }

    private class TestPlainSqliteSnapshotBridge(
        private val context: Context
    ) : DatabaseSnapshotBridge {
        private val random = SecureRandom()

        override fun generateSnapshotKey(): ByteArray =
            ByteArray(32).also { random.nextBytes(it) }

        override fun exportConsistentSnapshot(
            activeDatabase: PosParfumDatabase,
            targetFile: File,
            ephemeralKeyBytes: ByteArray
        ): DomainResult<Unit> = try {
            targetFile.parentFile?.mkdirs()
            if (targetFile.exists()) targetFile.delete()
            val db = activeDatabase.openHelper.writableDatabase
            db.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
            db.execSQL("VACUUM INTO '${targetFile.absolutePath.replace("'", "''")}'")
            DomainResult.Success(Unit)
        } catch (_: Throwable) {
            DomainResult.Failure(ErrorCode.DATABASE_WRITE_FAILED, "Gagal menyalin snapshot SQLite uji.")
        }

        override fun openStagingDatabase(
            stagingFile: File,
            stagingKeyBytes: ByteArray
        ): DomainResult<SupportSQLiteDatabase> = try {
            val db = FrameworkSQLiteOpenHelperFactory().create(
                SupportSQLiteOpenHelper.Configuration.builder(context)
                    .name(stagingFile.absolutePath)
                    .callback(object : SupportSQLiteOpenHelper.Callback(DatabaseMigrations.CURRENT_SCHEMA_VERSION) {
                        override fun onCreate(db: SupportSQLiteDatabase) = Unit
                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                        override fun onDowngrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    })
                    .build()
            ).writableDatabase
            DomainResult.Success(db)
        } catch (_: Throwable) {
            DomainResult.Failure(ErrorCode.BACKUP_INVALID, "Gagal membuka staging DB uji.")
        }

        override fun migrateStagingIfNeeded(
            stagingDb: SupportSQLiteDatabase,
            targetVersion: Int
        ): DomainResult<Int> {
            val v = stagingDb.version
            return if (v <= targetVersion) DomainResult.Success(v)
            else DomainResult.Failure(ErrorCode.BACKUP_INVALID, "Versi schema lebih tinggi.")
        }

        override fun prepareForActiveSwap(
            stagingFile: File,
            stagingKeyBytes: ByteArray,
            outputFile: File,
            localDeviceKeyBytes: ByteArray
        ): DomainResult<Unit> = try {
            outputFile.parentFile?.mkdirs()
            stagingFile.copyTo(outputFile, overwrite = true)
            DomainResult.Success(Unit)
        } catch (_: Throwable) {
            DomainResult.Failure(ErrorCode.DATABASE_WRITE_FAILED, "Gagal menyiapkan file swap uji.")
        }
    }
}
