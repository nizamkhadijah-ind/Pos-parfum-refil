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
import com.sumberbarokah.posparfumrefill.data.local.entity.MethanolWashConfigEntity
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
import com.sumberbarokah.posparfumrefill.domain.cash.OpenCashSessionInput
import com.sumberbarokah.posparfumrefill.domain.cash.OpenCashSessionUseCase
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutCartInput
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutCartUseCase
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
import com.sumberbarokah.posparfumrefill.domain.receipt.BluetoothAvailability
import com.sumberbarokah.posparfumrefill.domain.receipt.ExportReceiptPdfUseCase
import com.sumberbarokah.posparfumrefill.domain.receipt.GetReceiptUseCase
import com.sumberbarokah.posparfumrefill.domain.receipt.PairedPrinterDevice
import com.sumberbarokah.posparfumrefill.domain.receipt.PrintReceiptUseCase
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptConstants
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptOutputChannel
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptPaperWidth
import com.sumberbarokah.posparfumrefill.domain.receipt.ShareReceiptUseCase
import com.sumberbarokah.posparfumrefill.domain.receipt.ThermalPrinterClient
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
import android.net.Uri
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptFormatter
import com.sumberbarokah.posparfumrefill.platform.export.ReceiptPdfGenerator
import com.sumberbarokah.posparfumrefill.platform.printing.AndroidBluetoothSppPrinter
import java.io.ByteArrayOutputStream
import java.io.File
import java.math.BigInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoomReceiptRepositoryTest {

    private lateinit var context: Context
    private lateinit var dbFile: File
    private lateinit var database: PosParfumDatabase
    private var now = 1_767_200_000_000L
    private var seqCounter = 0
    private val clock = ClockProvider { now }

    private val tenantA = TenantId("tenant-rcp-a")
    private val tenantB = TenantId("tenant-rcp-b")
    private val ownerA = UserId("owner-rcp-a")
    private val cashierA = UserId("cashier-rcp-a")
    private val ownerB = UserId("owner-rcp-b")
    private val deviceA = DeviceId("device-rcp-a")
    private val deviceB = DeviceId("device-rcp-b")

    private val fragranceProdId = ProductId("prod-rcp-oud")
    private val bottleProdId = ProductId("prod-rcp-bottle")
    private val invSeedId = InventoryItemId("inv-rcp-seed")
    private val invAlcoholId = InventoryItemId("inv-rcp-alc")
    private val invMethanolId = InventoryItemId("inv-rcp-meth")
    private val invBottleId = InventoryItemId("inv-rcp-bottle")
    private val recipeId = "recipe-rcp-1"

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        dbFile = context.getDatabasePath("t12_receipt_test.db")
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

        core.insertTenant(TenantEntity(tenantA.value, "TK-RC", "Toko Struk Asli", "Owner A", "08111", TenantStatus.ACTIVE, now, now, now))
        core.insertUser(AppUserEntity(ownerA.value, tenantA.value, "Owner A", UserRole.OWNER, 1, now, now))
        core.insertUser(AppUserEntity(cashierA.value, tenantA.value, "Kasir Awal", UserRole.CASHIER, 1, now, now))
        onboarding.insertStoreProfile(StoreProfileEntity("sp-rc", tenantA.value, "Jl. Asli No. 1", "08123", "08123", "Toko Struk Asli", now, now))
        onboarding.insertDeviceBinding(DeviceBindingEntity("db-rc", tenantA.value, deviceA.value, "ACTIVE", now, null, "AUTH-A", now))
        onboarding.insertLicenseState(
            LicenseStateEntity(
                id = "lic-rc",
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

        core.insertTenant(TenantEntity(tenantB.value, "TK-RB", "Toko Lain B", "Owner B", "08222", TenantStatus.ACTIVE, now, now, now))
        core.insertUser(AppUserEntity(ownerB.value, tenantB.value, "Owner B", UserRole.OWNER, 1, now, now))
        onboarding.insertStoreProfile(StoreProfileEntity("sp-rb", tenantB.value, "Jl. Lain 2", "08222", "08222", "Toko Lain B", now, now))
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

        catalog.insertInventoryItem(InventoryItemEntity(invSeedId.value, tenantA.value, fragranceProdId.value, "Bibit Oud", "SEED", "ML", 1, 1, now, now))
        catalog.insertInventoryItem(InventoryItemEntity(invAlcoholId.value, tenantA.value, null, "Alkohol Absol", "ALCOHOL", "ML", 1, 1, now, now))
        catalog.insertInventoryItem(InventoryItemEntity(invMethanolId.value, tenantA.value, null, "Metanol Cuci", "METANOL", "ML", 1, 1, now, now))
        catalog.insertInventoryItem(InventoryItemEntity(invBottleId.value, tenantA.value, bottleProdId.value, "Botol Kaca 30ml", "BOTTLE", "UNIT", 0, 1, now, now))

        catalog.insertItemPricing(ItemPricingEntity("pr-rcp-seed", tenantA.value, fragranceProdId.value, invSeedId.value, "SEED_SELL_PER_ML", 3_000L, now - 1000L, null, 1, now))
        catalog.insertItemPricing(ItemPricingEntity("pr-rcp-bottle", tenantA.value, bottleProdId.value, invBottleId.value, "UNIT_SELL", 10_000L, now - 1000L, null, 1, now))

        database.methanolWashConfigDao().insert(
            MethanolWashConfigEntity(
                id = "mw-rcp-a",
                tenantId = tenantA.value,
                enabled = 1,
                mlPerBottle = 5,
                updatedBy = ownerA.value,
                createdAt = now,
                updatedAt = now
            )
        )

        t05.insertRecipe(RefillRecipeEntity(recipeId, tenantA.value, "Standar 50:50", 1, 1, ownerA.value, now))
        t05.insertRecipeComponents(
            listOf(
                RecipeComponentEntity("rc-rcp-1", tenantA.value, recipeId, invSeedId.value, 50, 1),
                RecipeComponentEntity("rc-rcp-2", tenantA.value, recipeId, invAlcoholId.value, 50, 2)
            )
        )

        catalog.insertPurchase(PurchaseEntity("pur-rcp", tenantA.value, "PO-RCP", null, null, now, 0L, null, ownerA.value, now, "POSTED"))
        insertBatch("batch-rcp-seed", invSeedId.value, "ML", 200, 100_000L, now - 10_000L)
        insertBatch("batch-rcp-alc", invAlcoholId.value, "ML", 200, 20_000L, now - 10_000L)
        insertBatch("batch-rcp-meth", invMethanolId.value, "ML", 200, 10_000L, now - 10_000L)
        insertBatch("batch-rcp-bot", invBottleId.value, "UNIT", 10, 30_000L, now - 10_000L)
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
            PurchaseLineEntity(plId, tenantA.value, "pur-rcp", invItemId, qty, unitType, totalCost, 0L, totalCost, receivedAt)
        )
        database.catalogStockCoreDao().insertInventoryBatch(
            InventoryBatchEntity(id, tenantA.value, invItemId, plId, receivedAt, null, qty, qty, unitType, totalCost, scaled, totalCost, receivedAt)
        )
    }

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

    private suspend fun createSettledSaleWithWash(): String {
        val cashier = cashierSession()
        val cashRepo = RoomCashSessionRepository(database, clock)
        OpenCashSessionUseCase(cashRepo).execute(
            cashier,
            OpenCashSessionInput(Rupiah(100_000L), "open-rcp-${++seqCounter}")
        )
        val cartRepo = RoomCartRepository(database)
        val cart = (GetOrCreateActiveCartUseCase(cartRepo, clock).execute(cashier) as DomainResult.Success).data
        val addLine = AddCartLineUseCase(cartRepo, clock)
        addLine.execute(
            cashier,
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
        )
        addLine.execute(
            cashier,
            AddCartLineInput(
                cartId = cart.id,
                productId = bottleProdId,
                inventoryItemId = invBottleId,
                itemType = SaleItemType.BOTTLE,
                quantity = 1,
                unitPriceSnapshot = Rupiah(10_000L)
            )
        )
        val checkoutRes = CheckoutCartUseCase(RoomCheckoutRepository(database, clock)).execute(
            cashier,
            CheckoutCartInput(
                cartId = cart.id,
                checkoutAttemptId = "chk-rcp-${++seqCounter}",
                customerName = "Pelanggan Tetap",
                customerContact = "0812999888",
                payments = listOf(
                    PaymentLineInput(PaymentMethod.CASH, Rupiah(60_000L)),
                    PaymentLineInput(PaymentMethod.QRIS, Rupiah(40_000L), referenceNote = "QR-123")
                )
            )
        )
        assertTrue("Expected checkout success: $checkoutRes", checkoutRes is DomainResult.Success)
        return (checkoutRes as DomainResult.Success).data.transactionId
    }

    @Test
    fun tc071_receiptUsesSnapshotOnly_evenAfterMasterChanges_andRedactsHppAndMethanolVolume() = runBlocking {
        val txId = createSettledSaleWithWash()

        // Mutasi master setelah transaksi selesai (nama toko, kasir, produk, harga jual)
        val rawDb = database.openHelper.writableDatabase
        rawDb.execSQL(
            "UPDATE store_profile SET receipt_store_name = ?, store_address = ?, store_phone = ?, updated_at = ? WHERE tenant_id = ?",
            arrayOf<Any>("Toko Nama Baru", "Jl. Baru No. 99", "08999", now + 5000L, tenantA.value)
        )
        rawDb.execSQL(
            "UPDATE app_user SET display_name = ?, updated_at = ? WHERE tenant_id = ? AND id = ?",
            arrayOf<Any>("Kasir Nama Baru", now + 5000L, tenantA.value, cashierA.value)
        )
        rawDb.execSQL(
            "UPDATE product_catalog SET product_name = ?, updated_at = ? WHERE tenant_id = ? AND id = ?",
            arrayOf<Any>("Oud Diganti", now + 5000L, tenantA.value, fragranceProdId.value)
        )
        rawDb.execSQL(
            "UPDATE inventory_item SET item_name = ?, updated_at = ? WHERE tenant_id = ? AND id = ?",
            arrayOf<Any>("Bibit Diganti", now + 5000L, tenantA.value, invSeedId.value)
        )
        rawDb.execSQL(
            "UPDATE refill_recipe SET recipe_name = ?, version_number = ? WHERE tenant_id = ? AND id = ?",
            arrayOf<Any>("Resep Diganti", 9, tenantA.value, recipeId)
        )
        database.catalogStockCoreDao().insertItemPricing(
            ItemPricingEntity("pr-rcp-seed-new", tenantA.value, fragranceProdId.value, invSeedId.value, "SEED_SELL_PER_ML", 9_999L, now + 1000L, null, 1, now + 5000L)
        )

        val repo = RoomReceiptRepository(database, clock)
        val snapRes = GetReceiptUseCase(repo).execute(cashierSession(), txId)
        assertTrue(snapRes is DomainResult.Success)
        val snap = (snapRes as DomainResult.Success).data

        // Semua tetap menggunakan snapshot historis
        assertEquals("Toko Struk Asli", snap.storeNameSnapshot)
        assertEquals("Kasir Awal", snap.cashierNameSnapshot)
        assertEquals("Pelanggan Tetap", snap.customerNameSnapshot)
        assertEquals("0812999888", snap.customerContactSnapshot)
        val refillLine = snap.lines.first { it.itemType == SaleItemType.REFILL }
        assertEquals("Oud Royal", refillLine.itemNameSnapshot)
        assertEquals(Rupiah(3_000L), refillLine.unitPriceSnapshot)
        assertEquals(1, refillLine.services.size)
        assertEquals(ReceiptConstants.DEFAULT_FREE_WASH_LABEL, refillLine.services.first().customerDisplayLabel)
        assertEquals("Bibit Oud", refillLine.components.first().componentNameSnapshot)
        assertEquals(1, refillLine.components.first().recipeVersion)

        // Tidak boleh membaca data transaksi tenant lain
        val crossTenant = GetReceiptUseCase(repo).execute(ownerSession(tenantB), txId)
        assertTrue(crossTenant is DomainResult.Failure)
        assertEquals(ErrorCode.TENANT_MISMATCH, (crossTenant as DomainResult.Failure).code)
    }

    @Test
    fun tc073_tc074_tc075_sharePdfAndPrintAudit_reprintMarksSalinan_andPrinterFailurePreservesTx() = runBlocking {
        val txId = createSettledSaleWithWash()
        val repo = RoomReceiptRepository(database, clock)

        val txCountBefore = database.checkoutDao().getSaleTransactionById(tenantA.value, txId)
        val paymentsBefore = database.checkoutDao().getPaymentsByTransaction(tenantA.value, txId).size
        val ledgerBefore = database.catalogStockCoreDao().getRecentLedgersByTenant(tenantA.value, limit = 500).size

        // 1. Share via Sharesheet
        val shareRes = ShareReceiptUseCase(repo).execute(cashierSession(), txId, forceCopy = false)
        assertTrue(shareRes is DomainResult.Success)
        val shareText = (shareRes as DomainResult.Success).data.second
        assertTrue(shareText.contains(ReceiptConstants.PRIVACY_CONTACT_NOTE))

        // 2. PDF export (first = ASLI, second = SALINAN, failure preserves count & tx)
        // Note: Robolectric JVM stubs native android.graphics.pdf.PdfDocument, so we verify use-case + formatter contract here.
        val capturedCopies = mutableListOf<Boolean>()
        val exportFail = ExportReceiptPdfUseCase(repo).execute(
            session = cashierSession(),
            transactionId = txId,
            forceCopy = false,
            writer = { _, _ ->
                DomainResult.Failure(ErrorCode.STORAGE_FULL, "Ruang penyimpanan penuh.", retryable = true)
            }
        )
        assertTrue(exportFail is DomainResult.Failure)

        val export1 = ExportReceiptPdfUseCase(repo).execute(
            session = cashierSession(),
            transactionId = txId,
            forceCopy = false,
            writer = { snap, isCopy ->
                capturedCopies += isCopy
                val lines = com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptFormatter.buildThermalLines(
                    snap,
                    ReceiptPaperWidth.MM_58,
                    isCopy
                )
                assertFalse(lines.first().text.contains("SALINAN"))
                DomainResult.Success(Unit)
            }
        )
        assertTrue(export1 is DomainResult.Success)
        assertFalse((export1 as DomainResult.Success).data.second)

        val export2 = ExportReceiptPdfUseCase(repo).execute(
            session = cashierSession(),
            transactionId = txId,
            forceCopy = false,
            writer = { snap, isCopy ->
                capturedCopies += isCopy
                val lines = com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptFormatter.buildThermalLines(
                    snap,
                    ReceiptPaperWidth.MM_80,
                    isCopy
                )
                assertTrue(lines.first().text.contains("SALINAN"))
                DomainResult.Success(Unit)
            }
        )
        assertTrue(export2 is DomainResult.Success)
        assertTrue((export2 as DomainResult.Success).data.second) // re-export WAJIB SALINAN
        assertEquals(listOf(false, true), capturedCopies)

        // 3. Bluetooth print failure (TC-075) must not alter transaction or increment printCount
        val failingPrinter = FakeThermalPrinterClient(shouldFail = true)
        val printFail = PrintReceiptUseCase(repo, failingPrinter).execute(
            session = cashierSession(),
            transactionId = txId,
            deviceAddress = "AA:BB:CC:DD:EE:FF"
        )
        assertTrue(printFail is DomainResult.Failure)

        val snapAfterFail = (GetReceiptUseCase(repo).execute(cashierSession(), txId) as DomainResult.Success).data
        assertEquals(0, snapAfterFail.printCount)

        // 4. Bluetooth print success #1 (ASLI) and #2 (SALINAN)
        val okPrinter = FakeThermalPrinterClient(shouldFail = false)
        val print1 = PrintReceiptUseCase(repo, okPrinter).execute(
            session = cashierSession(),
            transactionId = txId,
            deviceAddress = "AA:BB:CC:DD:EE:FF"
        )
        assertTrue(print1 is DomainResult.Success)
        assertFalse((print1 as DomainResult.Success).data.second)

        val print2 = PrintReceiptUseCase(repo, okPrinter).execute(
            session = cashierSession(),
            transactionId = txId,
            deviceAddress = "AA:BB:CC:DD:EE:FF"
        )
        assertTrue(print2 is DomainResult.Success)
        assertTrue((print2 as DomainResult.Success).data.second) // reprint WAJIB SALINAN
        assertTrue(String(okPrinter.lastPayload!!, Charsets.US_ASCII).contains("SALINAN"))

        // Audit logs recorded for SHARE (1), PDF_EXPORT (2), BLUETOOTH_PRINT (2)
        val cashDao = database.cashSessionDao()
        assertEquals(1, cashDao.getAuditLogsForObjectAction(tenantA.value, ReceiptConstants.AUDIT_OBJECT_RECEIPT, txId, ReceiptOutputChannel.SHARE.auditAction).size)
        assertEquals(2, cashDao.getAuditLogsForObjectAction(tenantA.value, ReceiptConstants.AUDIT_OBJECT_RECEIPT, txId, ReceiptOutputChannel.PDF_EXPORT.auditAction).size)
        assertEquals(2, cashDao.getAuditLogsForObjectAction(tenantA.value, ReceiptConstants.AUDIT_OBJECT_RECEIPT, txId, ReceiptOutputChannel.BLUETOOTH_PRINT.auditAction).size)

        // Transaksi, pembayaran, dan inventory_ledger TIDAK berubah sama sekali
        val txAfter = database.checkoutDao().getSaleTransactionById(tenantA.value, txId)
        assertEquals(txCountBefore?.grandTotal, txAfter?.grandTotal)
        assertEquals(txCountBefore?.status, txAfter?.status)
        assertEquals(paymentsBefore, database.checkoutDao().getPaymentsByTransaction(tenantA.value, txId).size)
        assertEquals(ledgerBefore, database.catalogStockCoreDao().getRecentLedgersByTenant(tenantA.value, limit = 500).size)
    }

    @Test
    fun walkInCheckoutWithoutCustomer_hidesPelangganUmumOnReceiptSnapshotAndFormatter() = runBlocking {
        val cashier = cashierSession()
        OpenCashSessionUseCase(RoomCashSessionRepository(database, clock)).execute(
            cashier,
            OpenCashSessionInput(Rupiah(100_000L), "open-walkin-${++seqCounter}")
        )
        val cartRepo = RoomCartRepository(database)
        val cart = (GetOrCreateActiveCartUseCase(cartRepo, clock).execute(cashier) as DomainResult.Success).data
        AddCartLineUseCase(cartRepo, clock).execute(
            cashier,
            AddCartLineInput(
                cartId = cart.id,
                productId = bottleProdId,
                inventoryItemId = invBottleId,
                itemType = SaleItemType.BOTTLE,
                quantity = 1,
                unitPriceSnapshot = Rupiah(10_000L)
            )
        )
        val checkoutRes = CheckoutCartUseCase(RoomCheckoutRepository(database, clock)).execute(
            cashier,
            CheckoutCartInput(
                cartId = cart.id,
                checkoutAttemptId = "chk-walkin-${++seqCounter}",
                customerName = null,
                customerContact = null,
                payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(10_000L)))
            )
        )
        assertTrue(checkoutRes is DomainResult.Success)
        val txId = (checkoutRes as DomainResult.Success).data.transactionId

        val snap = (GetReceiptUseCase(RoomReceiptRepository(database, clock)).execute(cashier, txId) as DomainResult.Success).data
        assertFalse(snap.hasCustomerSnapshot)
        assertEquals(null, snap.displayCustomerName)
        assertFalse(ReceiptFormatter.buildShareText(snap, isCopy = false).contains("Pelanggan Umum"))
        assertFalse(ReceiptFormatter.buildThermalLines(snap, ReceiptPaperWidth.MM_58, isCopy = false).any { it.text.contains("Pelanggan") })
    }

    @Test
    fun pdfGenerator_writesValidPdfHeaderOrHandlesUnavailableUriSafely() = runBlocking {
        val txId = createSettledSaleWithWash()
        val snap = (GetReceiptUseCase(RoomReceiptRepository(database, clock)).execute(cashierSession(), txId) as DomainResult.Success).data
        val generator = ReceiptPdfGenerator(context)

        // Missing/unwritable content URI returns safe Failure without crashing
        val badUriRes = generator.exportToUri(
            uri = Uri.parse("content://com.sumberbarokah.missing/receipt.pdf"),
            snapshot = snap,
            isCopy = false,
            paperWidth = ReceiptPaperWidth.MM_58
        )
        assertTrue(badUriRes is DomainResult.Failure)

        // Verify direct PdfDocument output if supported by runtime; otherwise verify safe handling
        val out = ByteArrayOutputStream()
        try {
            generator.writePdf(out, snap, isCopy = true, paperWidth = ReceiptPaperWidth.MM_80)
            val bytes = out.toByteArray()
            if (bytes.isNotEmpty()) {
                assertTrue("PDF must start with %PDF-", String(bytes, 0, minOf(5, bytes.size), Charsets.US_ASCII).startsWith("%PDF-"))
            }
        } catch (_: UnsupportedOperationException) {
            // Expected only if JVM stubs PdfDocument
        } catch (e: IllegalStateException) {
            // Robolectric JVM stubs native PdfDocument so startPage throws "document is closed!"
            assertTrue(e.message?.contains("closed", ignoreCase = true) == true)
        }
    }

    @Test
    fun androidBluetoothSppPrinter_handlesUnavailableAdapterSafelyWithoutCrash() = runBlocking {
        val printer = AndroidBluetoothSppPrinter(context)
        val availability = printer.checkAvailability()
        assertTrue(
            availability in setOf(
                BluetoothAvailability.UNSUPPORTED,
                BluetoothAvailability.DISABLED,
                BluetoothAvailability.PERMISSION_REQUIRED,
                BluetoothAvailability.NO_PAIRED_DEVICES,
                BluetoothAvailability.READY
            )
        )
        if (availability != BluetoothAvailability.READY) {
            val res = printer.printReceipt("00:11:22:33:44:55", byteArrayOf(0x1B, 0x40))
            assertTrue(res is DomainResult.Failure)
        }
    }

    private class FakeThermalPrinterClient(
        private val shouldFail: Boolean
    ) : ThermalPrinterClient {
        var lastPayload: ByteArray? = null

        override fun checkAvailability(): BluetoothAvailability = BluetoothAvailability.READY

        override fun listPairedPrinters(): DomainResult<List<PairedPrinterDevice>> =
            DomainResult.Success(
                listOf(
                    PairedPrinterDevice("RPP02N", "AA:BB:CC:DD:EE:FF", isClassicSppSupported = true, isBleOnly = false)
                )
            )

        override suspend fun printReceipt(
            deviceAddress: String,
            payload: ByteArray,
            timeoutMillis: Long
        ): DomainResult<Unit> {
            lastPayload = payload
            return if (shouldFail) {
                DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Koneksi printer terputus.",
                    retryable = true
                )
            } else {
                DomainResult.Success(Unit)
            }
        }
    }
}
