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
import com.sumberbarokah.posparfumrefill.domain.customer.CreateCustomerInput
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerConstants
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerPhoneNormalizer
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerStatusFilter
import com.sumberbarokah.posparfumrefill.domain.customer.LinkAnonymousTransactionInput
import com.sumberbarokah.posparfumrefill.domain.customer.PhoneNormalizationResult
import com.sumberbarokah.posparfumrefill.domain.customer.SetCustomerActiveInput
import com.sumberbarokah.posparfumrefill.domain.customer.UpdateCustomerInput
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryCostConstants
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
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
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptFormatter
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptPaperWidth
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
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
class RoomCustomerRepositoryTest {

    private lateinit var context: Context
    private lateinit var dbFile: File
    private lateinit var database: PosParfumDatabase
    private var now = 1_767_300_000_000L
    private var seq = 0
    private val clock = ClockProvider { now }

    private val tenantA = TenantId("tenant-t16-a")
    private val tenantB = TenantId("tenant-t16-b")
    private val ownerA = UserId("owner-t16-a")
    private val cashierA = UserId("cashier-t16-a")
    private val ownerB = UserId("owner-t16-b")
    private val deviceA = DeviceId("device-t16-a")
    private val deviceB = DeviceId("device-t16-b")
    private val bottleProdId = ProductId("prod-t16-bottle")
    private val invBottleId = InventoryItemId("inv-t16-bottle")

    private lateinit var customerRepo: RoomCustomerRepository
    private lateinit var cartRepo: RoomCartRepository
    private lateinit var checkoutRepo: RoomCheckoutRepository
    private lateinit var cashRepo: RoomCashSessionRepository
    private lateinit var receiptRepo: RoomReceiptRepository

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        dbFile = context.getDatabasePath("t16_customer_test.db")
        dbFile.parentFile?.mkdirs()
        dbFile.delete()

        database = Room.databaseBuilder(context, PosParfumDatabase::class.java, dbFile.name)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .build()

        customerRepo = RoomCustomerRepository(database, clock, idGenerator = { "id-${++seq}" })
        cartRepo = RoomCartRepository(database)
        checkoutRepo = RoomCheckoutRepository(database, clock, idGenerator = { "chk-${++seq}" })
        cashRepo = RoomCashSessionRepository(database, clock, idGenerator = { "cs-${++seq}" })
        receiptRepo = RoomReceiptRepository(database, clock)

        seedBaseData()
    }

    @After
    fun tearDown() {
        database.close()
        dbFile.delete()
    }

    @Test
    fun phoneNormalizer_collapsesFormatVariationsAndRejectsInvalid() {
        val expected = PhoneNormalizationResult.Valid("6281234567890")
        assertEquals(expected, CustomerPhoneNormalizer.normalize("0812-3456-7890"))
        assertEquals(expected, CustomerPhoneNormalizer.normalize("+62 812 3456 7890"))
        assertEquals(expected, CustomerPhoneNormalizer.normalize("(+62) 812.3456.7890"))
        assertEquals(expected, CustomerPhoneNormalizer.normalize("62 812-3456-7890"))
        assertEquals(expected, CustomerPhoneNormalizer.normalize("006281234567890"))
        assertEquals(expected, CustomerPhoneNormalizer.normalize("81234567890"))
        assertEquals(PhoneNormalizationResult.Empty, CustomerPhoneNormalizer.normalize("   "))
        assertEquals(PhoneNormalizationResult.Empty, CustomerPhoneNormalizer.normalize(null))
        assertTrue(CustomerPhoneNormalizer.normalize("12345") is PhoneNormalizationResult.Invalid)
        assertTrue(CustomerPhoneNormalizer.normalize("0812abc999") is PhoneNormalizationResult.Invalid)
    }

    @Test
    fun memberNumber_fixedCstSequentialImmutableAndNeverReusedAfterDeactivation() = runBlocking {
        val owner = ownerSession(tenantA, ownerA, deviceA)
        val c1 = (customerRepo.createCustomer(owner, CreateCustomerInput(name = "Sari", phone = "0812-1111-2222")) as DomainResult.Success).data
        assertEquals("CST000001", c1.memberNumber)
        assertEquals("6281211112222", c1.normalizedPhone)
        assertFalse(c1.whatsappMarketingConsent)

        // Deactivating c1 MUST NOT reuse CST000001
        val deactivated = (customerRepo.setCustomerActive(owner, SetCustomerActiveInput(c1.id, isActive = false, reason = "Pindah kota")) as DomainResult.Success).data
        assertFalse(deactivated.isActive)
        assertEquals("CST000001", deactivated.memberNumber)

        val c2 = (customerRepo.createCustomer(owner, CreateCustomerInput(name = "Dewi")) as DomainResult.Success).data
        assertEquals("CST000002", c2.memberNumber)
        assertNull(c2.normalizedPhone)
        assertFalse(c2.whatsappMarketingConsent)
    }

    @Test
    fun memberNumber_concurrentCreatesAndRollback_staySafeAndUnique() = runBlocking {
        val owner = ownerSession(tenantA, ownerA, deviceA)

        val parallelResults = (1..5).map { idx ->
            async {
                customerRepo.createCustomer(owner, CreateCustomerInput(name = "Pelanggan $idx"))
            }
        }.awaitAll()

        val numbers = parallelResults.map { (it as DomainResult.Success).data.memberNumber }.sorted()
        assertEquals(
            listOf("CST000001", "CST000002", "CST000003", "CST000004", "CST000005"),
            numbers
        )

        // Simulate failure mid-transaction -> sequence counter rolls back cleanly
        val failingRepo = RoomCustomerRepository(
            database = database,
            clockProvider = clock,
            idGenerator = { "fail-${++seq}" },
            onAfterInsertBeforeCommitForTest = { _, _ -> throw IllegalStateException("Injected crash") }
        )
        var threw = false
        try {
            failingRepo.createCustomer(owner, CreateCustomerInput(name = "Gagal Simpan"))
        } catch (_: IllegalStateException) {
            threw = true
        }
        assertTrue(threw)
        assertEquals("5", database.appMetadataDao().get(CustomerConstants.memberSequenceMetadataKey(tenantA.value))?.value)

        // Next successful create continues at CST000006 without gap or collision
        val c6 = (customerRepo.createCustomer(owner, CreateCustomerInput(name = "Pelanggan 6")) as DomainResult.Success).data
        assertEquals("CST000006", c6.memberNumber)
    }

    @Test
    fun duplicateWhatsapp_rejectedAcrossFormatVariationsInSameTenant_allowedInOtherTenantAndNulls() = runBlocking {
        val ownerASess = ownerSession(tenantA, ownerA, deviceA)
        val ownerBSess = ownerSession(tenantB, ownerB, deviceB)

        val c1 = (customerRepo.createCustomer(ownerASess, CreateCustomerInput(name = "Rina", phone = "0812-3456-7890")) as DomainResult.Success).data
        val dup = customerRepo.createCustomer(ownerASess, CreateCustomerInput(name = "Rina Lain", phone = "+62 812 3456 7890"))
        assertTrue(dup is DomainResult.Failure)
        assertEquals(ErrorCode.DUPLICATE_CUSTOMER_PHONE, (dup as DomainResult.Failure).code)

        // Updating another profile to colliding phone MUST fail
        val c2 = (customerRepo.createCustomer(ownerASess, CreateCustomerInput(name = "Budi", phone = null)) as DomainResult.Success).data
        val c3 = (customerRepo.createCustomer(ownerASess, CreateCustomerInput(name = "Tono", phone = null)) as DomainResult.Success).data
        assertNull(c2.normalizedPhone)
        assertNull(c3.normalizedPhone)

        val dupUpdate = customerRepo.updateCustomer(ownerASess, UpdateCustomerInput(c2.id, name = "Budi", phone = "6281234567890", address = null, whatsappMarketingConsent = false))
        assertTrue(dupUpdate is DomainResult.Failure)
        assertEquals(ErrorCode.DUPLICATE_CUSTOMER_PHONE, (dupUpdate as DomainResult.Failure).code)

        // Same phone in tenantB is allowed (tenant-scoped uniqueness)
        val b1 = customerRepo.createCustomer(ownerBSess, CreateCustomerInput(name = "Rina Toko B", phone = "081234567890"))
        assertTrue(b1 is DomainResult.Success)
        assertEquals("CST000001", (b1 as DomainResult.Success).data.memberNumber)

        // Updating c1 with its own same phone (different format) succeeds
        val selfUpdate = customerRepo.updateCustomer(ownerASess, UpdateCustomerInput(c1.id, name = "Rina Baru", phone = "+62 812-3456-7890", address = "Jl. Melati", whatsappMarketingConsent = false))
        assertTrue(selfUpdate is DomainResult.Success)
        assertEquals("CST000001", (selfUpdate as DomainResult.Success).data.memberNumber)
    }

    @Test
    fun cashierAccess_canReadActiveOnly_andCannotCreateUpdateDeactivateOrLink() = runBlocking {
        val owner = ownerSession(tenantA, ownerA, deviceA)
        val cashier = cashierSession(tenantA, cashierA, deviceA)

        val active = (customerRepo.createCustomer(owner, CreateCustomerInput(name = "Aktif", phone = "081200001111")) as DomainResult.Success).data
        val inactive = (customerRepo.createCustomer(owner, CreateCustomerInput(name = "Nonaktif", phone = "081200002222")) as DomainResult.Success).data
        customerRepo.setCustomerActive(owner, SetCustomerActiveInput(inactive.id, isActive = false))

        val cashierList = (customerRepo.searchCustomers(cashier, statusFilter = CustomerStatusFilter.ALL) as DomainResult.Success).data
        assertEquals(listOf(active.id), cashierList.map { it.id })

        assertEquals(ErrorCode.PERMISSION_DENIED, (customerRepo.createCustomer(cashier, CreateCustomerInput(name = "X")) as DomainResult.Failure).code)
        assertEquals(ErrorCode.PERMISSION_DENIED, (customerRepo.updateCustomer(cashier, UpdateCustomerInput(active.id, "X", null, null, false)) as DomainResult.Failure).code)
        assertEquals(ErrorCode.PERMISSION_DENIED, (customerRepo.setCustomerActive(cashier, SetCustomerActiveInput(active.id, false)) as DomainResult.Failure).code)
        assertEquals(ErrorCode.PERMISSION_DENIED, (customerRepo.listUnlinkedTransactions(cashier) as DomainResult.Failure).code)
        assertEquals(ErrorCode.PERMISSION_DENIED, (customerRepo.linkAnonymousTransaction(cashier, LinkAnonymousTransactionInput("tx", active.id, "test")) as DomainResult.Failure).code)
    }

    @Test
    fun linkAnonymousTransaction_updatesOnlyCustomerIdPreservesSnapshotsAndWritesAuditLog() = runBlocking {
        val owner = ownerSession(tenantA, ownerA, deviceA)
        val cashier = cashierSession(tenantA, cashierA, deviceA)

        OpenCashSessionUseCase(cashRepo).execute(cashier, OpenCashSessionInput(Rupiah(100_000L)))
        val cart = (GetOrCreateActiveCartUseCase(cartRepo, clock).execute(cashier) as DomainResult.Success).data
        AddCartLineUseCase(cartRepo, clock).execute(
            cashier,
            AddCartLineInput(
                cartId = cart.id,
                productId = bottleProdId,
                inventoryItemId = invBottleId,
                itemType = SaleItemType.BOTTLE,
                quantity = 1,
                unitPriceSnapshot = Rupiah(15_000L)
            )
        )
        val tx = (CheckoutCartUseCase(checkoutRepo).execute(
            cashier,
            CheckoutCartInput(
                cartId = cart.id,
                checkoutAttemptId = "attempt-anon-1",
                customerName = "Pelanggan Umum",
                customerContact = "081299998888",
                payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(15_000L)))
            )
        ) as DomainResult.Success).data

        val customer = (customerRepo.createCustomer(owner, CreateCustomerInput(name = "Fajar", phone = "081355556666")) as DomainResult.Success).data
        val beforeTx = database.customerDao().getSaleTransactionById(tenantA.value, tx.transactionId)!!
        assertNull(beforeTx.customerId)
        assertNull(beforeTx.customerMemberNumberSnapshot)
        assertEquals("Pelanggan Umum", beforeTx.customerNameSnapshot)
        assertEquals("081299998888", beforeTx.customerContactSnapshot)

        val linkRes = customerRepo.linkAnonymousTransaction(
            owner,
            LinkAnonymousTransactionInput(tx.transactionId, customer.id, "Pelanggan menunjukkan struk lama")
        )
        assertTrue(linkRes is DomainResult.Success)
        val afterTx = database.customerDao().getSaleTransactionById(tenantA.value, tx.transactionId)!!
        // ONLY customer_id changed; historical snapshots & totals remain untouched!
        assertEquals(customer.id, afterTx.customerId)
        assertNull(afterTx.customerMemberNumberSnapshot)
        assertEquals("Pelanggan Umum", afterTx.customerNameSnapshot)
        assertEquals("081299998888", afterTx.customerContactSnapshot)
        assertEquals(beforeTx.grandTotal, afterTx.grandTotal)
        assertEquals(beforeTx.transactionNumber, afterTx.transactionNumber)

        // Second link attempt rejected
        val secondLink = customerRepo.linkAnonymousTransaction(
            owner,
            LinkAnonymousTransactionInput(tx.transactionId, customer.id, "Coba lagi")
        )
        assertEquals(ErrorCode.TRANSACTION_ALREADY_LINKED, (secondLink as DomainResult.Failure).code)

        // Audit log contains the linking event
        val auditCount = database.openHelper.readableDatabase.query(
            "SELECT COUNT(*) FROM audit_log WHERE tenant_id = ? AND action = ? AND object_id = ?",
            arrayOf(tenantA.value, CustomerConstants.AUDIT_ACTION_TRANSACTION_LINKED, tx.transactionId)
        ).use { c -> if (c.moveToFirst()) c.getLong(0) else 0L }
        assertEquals(1L, auditCount)
    }

    @Test
    fun registeredCustomerCheckout_snapshotsMemberNumberAndName_unchangedByLaterProfileUpdate_tc072() = runBlocking {
        val owner = ownerSession(tenantA, ownerA, deviceA)
        val cashier = cashierSession(tenantA, cashierA, deviceA)

        val member = (customerRepo.createCustomer(owner, CreateCustomerInput(name = "Andi Pratama", phone = "081233334444")) as DomainResult.Success).data
        OpenCashSessionUseCase(cashRepo).execute(cashier, OpenCashSessionInput(Rupiah(100_000L)))
        val cart = (GetOrCreateActiveCartUseCase(cartRepo, clock).execute(cashier) as DomainResult.Success).data
        AddCartLineUseCase(cartRepo, clock).execute(
            cashier,
            AddCartLineInput(
                cartId = cart.id,
                productId = bottleProdId,
                inventoryItemId = invBottleId,
                itemType = SaleItemType.BOTTLE,
                quantity = 1,
                unitPriceSnapshot = Rupiah(15_000L)
            )
        )

        val settled = (CheckoutCartUseCase(checkoutRepo).execute(
            cashier,
            CheckoutCartInput(
                cartId = cart.id,
                checkoutAttemptId = "attempt-member-1",
                customerId = member.id,
                customerName = "Nama Palsu Dari UI",
                customerContact = "089988887777",
                payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(15_000L)))
            )
        ) as DomainResult.Success).data

        assertEquals(member.id, settled.customerId)
        assertEquals("CST000001", settled.customerMemberNumberSnapshot)
        // Must use authoritative DB name, not untrusted UI string
        assertEquals("Andi Pratama", settled.customerNameSnapshot)
        // Marketing consent MUST remain false even though transaction contact was provided
        assertFalse(database.customerDao().getById(tenantA.value, member.id)!!.whatsappMarketingConsent == 1)

        // Later profile edit MUST NOT alter old transaction or receipt snapshot
        customerRepo.updateCustomer(owner, UpdateCustomerInput(member.id, name = "Andi Diperbarui", phone = "081233334444", address = "Jl. Baru", whatsappMarketingConsent = false))

        val receipt = (GetReceiptUseCase(receiptRepo).execute(cashier, settled.transactionId) as DomainResult.Success).data
        assertEquals("CST000001", receipt.customerMemberNumberSnapshot)
        assertEquals("Andi Pratama", receipt.customerNameSnapshot)
        val shareText = ReceiptFormatter.buildShareText(receipt, isCopy = false)
        assertTrue(shareText.contains("CST000001"))
        assertTrue(shareText.contains("Andi Pratama"))
        assertFalse(shareText.contains("Andi Diperbarui"))
        val thermalText = ReceiptFormatter.buildThermalLines(receipt, ReceiptPaperWidth.MM_58, isCopy = false).joinToString("\n") { it.text }
        assertTrue(thermalText.contains("CST000001"))
    }

    private suspend fun seedBaseData() {
        val db = database
        db.tenantCoreDao().insertTenant(
            TenantEntity(tenantA.value, "TA", "Parfum Jaya", "Owner A", "0812000", TenantStatus.ACTIVE, now, now, now)
        )
        db.tenantCoreDao().insertTenant(
            TenantEntity(tenantB.value, "TB", "Parfum B", "Owner B", "0812001", TenantStatus.ACTIVE, now, now, now)
        )
        db.onboardingLicenseDao().insertStoreProfile(
            StoreProfileEntity("sp-a", tenantA.value, "Jl. Mawar 1", "021555", "0812000", "Parfum Jaya", now, now)
        )
        db.tenantCoreDao().insertUser(AppUserEntity(ownerA.value, tenantA.value, "Owner A", UserRole.OWNER, 1, now, now))
        db.tenantCoreDao().insertUser(AppUserEntity(cashierA.value, tenantA.value, "Kasir A", UserRole.CASHIER, 1, now, now))
        db.tenantCoreDao().insertUser(AppUserEntity(ownerB.value, tenantB.value, "Owner B", UserRole.OWNER, 1, now, now))
        db.onboardingLicenseDao().insertDeviceBinding(DeviceBindingEntity("db-a", tenantA.value, deviceA.value, "ACTIVE", now, null, "AUTH-A", now))
        db.onboardingLicenseDao().insertDeviceBinding(DeviceBindingEntity("db-b", tenantB.value, deviceB.value, "ACTIVE", now, null, "AUTH-B", now))
        db.onboardingLicenseDao().insertLicenseState(
            LicenseStateEntity("ls-a", tenantA.value, PlanCode.BIASA, SubscriptionStatus.ACTIVE, null, null, now - 10_000L, now + 86_400_000L * 30, now + 86_400_000L * 37, 0, now, now, 1L, null, null, 0, now)
        )
        db.onboardingLicenseDao().insertLicenseState(
            LicenseStateEntity("ls-b", tenantB.value, PlanCode.BIASA, SubscriptionStatus.ACTIVE, null, null, now - 10_000L, now + 86_400_000L * 30, now + 86_400_000L * 37, 0, now, now, 1L, null, null, 0, now)
        )
        db.catalogStockCoreDao().insertProduct(
            ProductCatalogEntity(bottleProdId.value, tenantA.value, "BOTTLE", "Botol Kaca 30ml", "Lokal", 1, now, now)
        )
        db.catalogStockCoreDao().insertInventoryItem(
            InventoryItemEntity(invBottleId.value, tenantA.value, bottleProdId.value, "Botol Kaca 30ml", "BOTTLE", "UNIT", 0, 1, now, now)
        )
        db.catalogStockCoreDao().insertItemPricing(
            ItemPricingEntity("pr-bottle", tenantA.value, bottleProdId.value, invBottleId.value, "UNIT_SELL", 15_000L, now - 1000L, null, 1, now)
        )
        db.catalogStockCoreDao().insertPurchase(
            PurchaseEntity("pur-1", tenantA.value, "PUR-001", null, null, now, 0L, null, ownerA.value, now, "POSTED")
        )
        db.catalogStockCoreDao().insertPurchaseLine(
            PurchaseLineEntity("pl-1", tenantA.value, "pur-1", invBottleId.value, 20, "UNIT", 100_000L, 0L, 100_000L, now)
        )
        val unitCost = BigInteger.valueOf(100_000L)
            .multiply(BigInteger.valueOf(InventoryCostConstants.COST_SCALE))
            .divide(BigInteger.valueOf(20L))
            .longValueExact()
        db.catalogStockCoreDao().insertInventoryBatch(
            InventoryBatchEntity(
                id = "batch-bottle-1",
                tenantId = tenantA.value,
                inventoryItemId = invBottleId.value,
                purchaseLineId = "pl-1",
                receivedAt = now,
                expiryDate = null,
                initialQuantity = 20,
                remainingQuantity = 20,
                unitType = "UNIT",
                acquisitionCostTotal = 100_000L,
                unitCostScaled = unitCost,
                remainingAcquisitionCostTotal = 100_000L,
                createdAt = now
            )
        )
        db.catalogStockCoreDao().insertInventoryLedger(
            com.sumberbarokah.posparfumrefill.data.local.entity.InventoryLedgerEntity(
                id = "led-init-1",
                tenantId = tenantA.value,
                inventoryItemId = invBottleId.value,
                batchId = "batch-bottle-1",
                movementType = "PURCHASE_IN",
                quantityDelta = 20,
                referenceType = "PURCHASE_LINE",
                referenceId = "pl-1",
                reasonCategory = null,
                reason = "Stok awal test",
                actorUserId = ownerA.value,
                occurredAt = now,
                idempotencyKey = "init-led-1"
            )
        )
    }

    private fun ownerSession(tenantId: TenantId, userId: UserId, deviceId: DeviceId) = SessionContext(
        tenantId = tenantId,
        userId = userId,
        role = UserRole.OWNER,
        deviceId = deviceId,
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.OWNER),
        isAuthenticated = true,
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.BIASA,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION", "VIEW_HISTORY", "VIEW_REPORTS"),
            clockAnomaly = false,
            verifiedAtEpochMillis = now
        )
    )

    private fun cashierSession(tenantId: TenantId, userId: UserId, deviceId: DeviceId) = SessionContext(
        tenantId = tenantId,
        userId = userId,
        role = UserRole.CASHIER,
        deviceId = deviceId,
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.CASHIER),
        isAuthenticated = true,
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.BIASA,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION", "VIEW_HISTORY"),
            clockAnomaly = false,
            verifiedAtEpochMillis = now
        )
    )
}
