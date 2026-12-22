package com.sumberbarokah.posparfumrefill.data.repository

import android.content.Context
import android.database.sqlite.SQLiteFullException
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
import com.sumberbarokah.posparfumrefill.data.local.entity.UserPermissionEntity
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.cart.AddCartLineInput
import com.sumberbarokah.posparfumrefill.domain.cart.AddCartLineUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.GetOrCreateActiveCartUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.CashMovementCategory
import com.sumberbarokah.posparfumrefill.domain.cash.CashMovementDirection
import com.sumberbarokah.posparfumrefill.domain.cash.CashSessionConstants
import com.sumberbarokah.posparfumrefill.domain.cash.CashSessionStatus
import com.sumberbarokah.posparfumrefill.domain.cash.CloseCashSessionInput
import com.sumberbarokah.posparfumrefill.domain.cash.CloseCashSessionUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.GetActiveCashSessionUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.GetCashSessionSummaryUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.ListCashSessionsUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.OpenCashSessionInput
import com.sumberbarokah.posparfumrefill.domain.cash.OpenCashSessionUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.RecordCashMovementInput
import com.sumberbarokah.posparfumrefill.domain.cash.RecordCashMovementUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.RecordOwnerCashCorrectionInput
import com.sumberbarokah.posparfumrefill.domain.cash.RecordOwnerCashCorrectionUseCase
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutCartInput
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutCartUseCase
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
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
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
import java.io.File
import java.math.BigInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoomCashSessionRepositoryTest {

    private lateinit var context: Context
    private lateinit var dbFile: File
    private lateinit var database: PosParfumDatabase
    private var now = 1_766_800_000_000L
    private var monotonicWallTime: Long? = null
    private val clock = ClockProvider { now }

    private val tenantA = TenantId("tenant-a")
    private val tenantB = TenantId("tenant-b")
    private val ownerA = UserId("owner-a")
    private val cashierA = UserId("cashier-a")
    private val cashierB = UserId("cashier-b")
    private val ownerB = UserId("owner-b")
    private val deviceA = DeviceId("device-a")

    private val bottleProdId = ProductId("prod-bottle-30")
    private val invBottleId = InventoryItemId("inv-bottle-30")

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        dbFile = context.getDatabasePath("t10_cash_session_test.db")
        dbFile.parentFile?.mkdirs()
        dbFile.delete()
        database = openDiskDatabase()

        val core = database.tenantCoreDao()
        val catalog = database.catalogStockCoreDao()
        val onboarding = database.onboardingLicenseDao()

        core.insertTenant(TenantEntity(tenantA.value, "TK-A", "Sumber Barokah", "Owner A", "08111", TenantStatus.ACTIVE, now, now, now))
        core.insertUser(AppUserEntity(ownerA.value, tenantA.value, "Owner A", UserRole.OWNER, 1, now, now))
        core.insertUser(AppUserEntity(cashierA.value, tenantA.value, "Kasir Budi", UserRole.CASHIER, 1, now, now))
        core.insertUser(AppUserEntity(cashierB.value, tenantA.value, "Kasir Sari", UserRole.CASHIER, 1, now, now))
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

        catalog.insertProduct(ProductCatalogEntity(bottleProdId.value, tenantA.value, "BOTTLE", "Botol Kaca 30ml", "Lokal", 1, now, now))
        catalog.insertInventoryItem(InventoryItemEntity(invBottleId.value, tenantA.value, bottleProdId.value, "Botol Kaca 30ml", "BOTTLE", "UNIT", 0, 1, now, now))
        catalog.insertItemPricing(ItemPricingEntity("pr-bottle", tenantA.value, bottleProdId.value, invBottleId.value, "UNIT_SELL", 25_000L, now - 1000L, null, 1, now))
        catalog.insertPurchase(PurchaseEntity("pur-seed", tenantA.value, "PO-SEED", null, null, now, 0L, null, ownerA.value, now, "POSTED"))
        insertBottleBatch("batch-bot-1", 50, 500_000L)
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

    private suspend fun insertBottleBatch(id: String, qty: Int, totalCost: Long) {
        val scaled = BigInteger.valueOf(totalCost)
            .multiply(BigInteger.valueOf(InventoryCostConstants.COST_SCALE))
            .divide(BigInteger.valueOf(qty.toLong()))
            .longValueExact()
        val plId = "pl-$id"
        database.catalogStockCoreDao().insertPurchaseLine(
            PurchaseLineEntity(
                id = plId,
                tenantId = tenantA.value,
                purchaseId = "pur-seed",
                inventoryItemId = invBottleId.value,
                quantity = qty,
                unitType = "UNIT",
                purchasePriceTotal = totalCost,
                allocatedAdditionalCost = 0L,
                acquisitionCostTotal = totalCost,
                createdAt = now - 10_000L
            )
        )
        database.catalogStockCoreDao().insertInventoryBatch(
            InventoryBatchEntity(
                id = id,
                tenantId = tenantA.value,
                inventoryItemId = invBottleId.value,
                purchaseLineId = plId,
                receivedAt = now - 10_000L,
                expiryDate = null,
                initialQuantity = qty,
                remainingQuantity = qty,
                unitType = "UNIT",
                acquisitionCostTotal = totalCost,
                unitCostScaled = scaled,
                remainingAcquisitionCostTotal = totalCost,
                createdAt = now - 10_000L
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

    private fun cashierSession(userId: UserId = cashierA): SessionContext = SessionContext(
        tenantId = tenantA,
        userId = userId,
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

    private fun cashRepo(hook: (suspend (String) -> Unit)? = null) = RoomCashSessionRepository(
        database = database,
        clockProvider = clock,
        monotonicExpectedWallTimeProvider = { monotonicWallTime },
        onBeforeCommitHookForTest = hook
    )

    private fun checkoutRepo() = RoomCheckoutRepository(
        database = database,
        clockProvider = clock,
        monotonicExpectedWallTimeProvider = { monotonicWallTime }
    )

    private suspend fun checkoutBottles(
        session: SessionContext,
        qty: Int,
        payments: List<PaymentLineInput>,
        attemptId: String
    ): String {
        val cart = (GetOrCreateActiveCartUseCase(RoomCartRepository(database), clock).execute(session) as DomainResult.Success).data
        assertTrue(
            AddCartLineUseCase(RoomCartRepository(database), clock).execute(
                session,
                AddCartLineInput(
                    cartId = cart.id,
                    productId = bottleProdId,
                    inventoryItemId = invBottleId,
                    itemType = SaleItemType.BOTTLE,
                    quantity = qty,
                    unitPriceSnapshot = Rupiah(25_000L),
                    methanolWashEnabled = false
                )
            ) is DomainResult.Success
        )
        val res = CheckoutCartUseCase(checkoutRepo()).execute(
            session,
            CheckoutCartInput(
                cartId = cart.id,
                checkoutAttemptId = attemptId,
                payments = payments
            )
        )
        assertTrue("Expected checkout success, got $res", res is DomainResult.Success)
        return (res as DomainResult.Success).data.transactionId
    }

    private fun seedRefundPayment(
        refundId: String,
        refundPaymentId: String,
        transactionId: String,
        method: String,
        amount: Long,
        refundedAt: Long
    ) {
        val db = database.openHelper.writableDatabase
        db.execSQL(
            """
            INSERT INTO refund (id, tenant_id, transaction_id, refund_number, total_amount, reason, requested_by, approved_by, refunded_at, status, idempotency_key)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'COMPLETED', ?)
            """.trimIndent(),
            arrayOf<Any>(
                refundId,
                tenantA.value,
                transactionId,
                "RF-$refundId",
                amount,
                "Pelanggan tukar botol",
                cashierA.value,
                ownerA.value,
                refundedAt,
                "idem-rf-$refundId"
            )
        )
        db.execSQL(
            """
            INSERT INTO refund_payment (id, tenant_id, refund_id, method, amount, reference_note, recorded_at)
            VALUES (?, ?, ?, ?, ?, NULL, ?)
            """.trimIndent(),
            arrayOf<Any>(refundPaymentId, tenantA.value, refundId, method, amount, refundedAt)
        )
    }

    @Test
    fun tc063OneOpenSessionLockPerTenantPreventsTakeoverUntilClosed() = runBlocking {
        val repo = cashRepo()
        val openUc = OpenCashSessionUseCase(repo)
        val activeUc = GetActiveCashSessionUseCase(repo)
        val moveUc = RecordCashMovementUseCase(repo)
        val closeUc = CloseCashSessionUseCase(repo)

        val kasirA = cashierSession(cashierA)
        val kasirB = cashierSession(cashierB)

        // Kasir A opens session with Rp 150.000
        val opened = (openUc.execute(kasirA, OpenCashSessionInput(Rupiah(150_000L), "idem-open-a")) as DomainResult.Success).data
        assertEquals(CashSessionStatus.OPEN, opened.status)
        assertEquals(150_000L, opened.openingCash.amount)

        // Kasir A cannot open a second session
        val doubleOpen = openUc.execute(kasirA, OpenCashSessionInput(Rupiah(50_000L), "idem-open-a2"))
        assertTrue(doubleOpen is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (doubleOpen as DomainResult.Failure).code)

        // Kasir B sees lock notice, CANNOT open a session, CANNOT record movement on A's session, and CANNOT close A's session
        val activeForB = (activeUc.execute(kasirB) as DomainResult.Success).data
        assertNull(activeForB.ownActiveSession)
        assertNotNull(activeForB.lockingOpenSession)
        assertEquals(cashierA, activeForB.lockingOpenSession?.cashierUserId)

        val bOpenFail = openUc.execute(kasirB, OpenCashSessionInput(Rupiah(100_000L), "idem-open-b"))
        assertTrue(bOpenFail is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (bOpenFail as DomainResult.Failure).code)

        val bMoveFail = moveUc.execute(
            kasirB,
            RecordCashMovementInput(
                cashSessionId = opened.id,
                direction = CashMovementDirection.IN,
                category = CashMovementCategory.ADDITIONAL_CAPITAL,
                amount = Rupiah(20_000L),
                reason = "Ambil alih"
            )
        )
        assertTrue(bMoveFail is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (bMoveFail as DomainResult.Failure).code)

        val bCloseFail = closeUc.execute(
            kasirB,
            CloseCashSessionInput(cashSessionId = opened.id, physicalCash = Rupiah(150_000L))
        )
        assertTrue(bCloseFail is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (bCloseFail as DomainResult.Failure).code)

        // Kasir A closes session; afterwards Kasir B can open their own session
        now += 60_000L
        val closedA = closeUc.execute(kasirA, CloseCashSessionInput(opened.id, Rupiah(150_000L)))
        assertTrue(closedA is DomainResult.Success)
        assertEquals(CashSessionStatus.CLOSED, (closedA as DomainResult.Success).data.session.status)

        now += 10_000L
        val openedB = openUc.execute(kasirB, OpenCashSessionInput(Rupiah(200_000L), "idem-open-b-ok"))
        assertTrue(openedB is DomainResult.Success)
        assertEquals(cashierB, (openedB as DomainResult.Success).data.cashierUserId)
    }

    @Test
    fun tc064ExpectedCashTracksCashSalesSplitPaymentsMovementsAndRefundsWithoutNonCashOrDoubleCount() = runBlocking {
        val repo = cashRepo()
        val openUc = OpenCashSessionUseCase(repo)
        val moveUc = RecordCashMovementUseCase(repo)
        val summaryUc = GetCashSessionSummaryUseCase(repo)

        val kasir = cashierSession(cashierA)
        val opened = (openUc.execute(kasir, OpenCashSessionInput(Rupiah(200_000L), "idem-64")) as DomainResult.Success).data

        // Checkout 4 bottles = Rp 100.000 split across CASH Rp 40.000 + TRANSFER Rp 35.000 + QRIS Rp 25.000
        now += 5_000L
        val txId = checkoutBottles(
            session = kasir,
            qty = 4,
            payments = listOf(
                PaymentLineInput(PaymentMethod.CASH, Rupiah(40_000L)),
                PaymentLineInput(PaymentMethod.TRANSFER, Rupiah(35_000L)),
                PaymentLineInput(PaymentMethod.QRIS, Rupiah(25_000L))
            ),
            attemptId = "att-t10-split"
        )

        // Verify checkout atomically created exactly 1 SALE_CASH movement (CASH only, no TRANSFER/QRIS movement)
        val sessionMovementsAfterSale = database.cashSessionDao().getCashMovementsForSession(tenantA.value, opened.id)
        assertEquals(1, sessionMovementsAfterSale.size)
        assertEquals(CashMovementCategory.SALE_CASH.name, sessionMovementsAfterSale.single().category)
        assertEquals(40_000L, sessionMovementsAfterSale.single().amount)

        // Non-sale cash IN (+30.000) & OUT (-12.000) with optional OWNER approval
        now += 5_000L
        assertTrue(
            moveUc.execute(
                kasir,
                RecordCashMovementInput(
                    cashSessionId = opened.id,
                    direction = CashMovementDirection.IN,
                    category = CashMovementCategory.ADDITIONAL_CAPITAL,
                    amount = Rupiah(30_000L),
                    reason = "Tambah uang receh kembalian"
                )
            ) is DomainResult.Success
        )
        now += 5_000L
        assertTrue(
            moveUc.execute(
                kasir,
                RecordCashMovementInput(
                    cashSessionId = opened.id,
                    direction = CashMovementDirection.OUT,
                    category = CashMovementCategory.OPERATIONAL_EXPENSE,
                    amount = Rupiah(12_000L),
                    reason = "Beli tisu & lakban",
                    approvedBy = ownerA
                )
            ) is DomainResult.Success
        )

        // Cash refund (-10.000) + TRANSFER refund (-25.000, must NOT lower expectedCash)
        now += 5_000L
        seedRefundPayment("rf-cash-1", "rp-cash-1", txId, "CASH", 10_000L, now)
        seedRefundPayment("rf-trf-1", "rp-trf-1", txId, "TRANSFER", 25_000L, now)

        val summary = (summaryUc.execute(kasir, opened.id) as DomainResult.Success).data
        assertEquals(200_000L, summary.session.openingCash.amount)
        assertEquals(40_000L, summary.cashSalesTotal.amount)
        assertEquals(35_000L, summary.transferSalesTotal.amount)
        assertEquals(25_000L, summary.qrisSalesTotal.amount)
        assertEquals(60_000L, summary.nonCashSalesTotal.amount)
        assertEquals(30_000L, summary.nonSaleCashInTotal.amount)
        assertEquals(12_000L, summary.nonSaleCashOutTotal.amount)
        assertEquals(10_000L, summary.cashRefundsTotal.amount)
        assertEquals(25_000L, summary.nonCashRefundsTotal.amount)
        // Expected: 200.000 + 40.000 + 30.000 - 12.000 - 10.000 = 248.000
        assertEquals(248_000L, summary.expectedCash.amount)
    }

    @Test
    fun tc065CloseSessionVarianceReasonImmutabilityAndOwnerAppendOnlyAuditCorrection() = runBlocking {
        val repo = cashRepo()
        val openUc = OpenCashSessionUseCase(repo)
        val moveUc = RecordCashMovementUseCase(repo)
        val closeUc = CloseCashSessionUseCase(repo)
        val summaryUc = GetCashSessionSummaryUseCase(repo)
        val listUc = ListCashSessionsUseCase(repo)
        val correctionUc = RecordOwnerCashCorrectionUseCase(repo)

        val kasir = cashierSession(cashierA)
        val owner = ownerSession(tenantA)

        val opened = (openUc.execute(kasir, OpenCashSessionInput(Rupiah(100_000L), "idem-65")) as DomainResult.Success).data
        now += 5_000L
        assertTrue(
            moveUc.execute(
                kasir,
                RecordCashMovementInput(
                    cashSessionId = opened.id,
                    direction = CashMovementDirection.IN,
                    category = CashMovementCategory.OTHER_IN,
                    amount = Rupiah(50_000L),
                    reason = "Titipan uang kembalian"
                )
            ) is DomainResult.Success
        )

        // Closing with variance != 0 and blank reason MUST fail with FIELD_REQUIRED and remain OPEN
        now += 10_000L
        val missingReason = closeUc.execute(
            kasir,
            CloseCashSessionInput(
                cashSessionId = opened.id,
                physicalCash = Rupiah(142_000L),
                varianceReason = "   ",
                idempotencyKey = "idem-close-bad"
            )
        )
        assertTrue(missingReason is DomainResult.Failure)
        assertEquals(ErrorCode.FIELD_REQUIRED, (missingReason as DomainResult.Failure).code)
        assertEquals(CashSessionStatus.OPEN.name, database.cashSessionDao().getCashSessionById(tenantA.value, opened.id)?.status)

        // Closing with valid varianceReason succeeds
        val closed = (closeUc.execute(
            kasir,
            CloseCashSessionInput(
                cashSessionId = opened.id,
                physicalCash = Rupiah(142_000L),
                varianceReason = "Salah hitung kembalian Rp 8.000",
                idempotencyKey = "idem-close-ok"
            )
        ) as DomainResult.Success).data
        assertEquals(CashSessionStatus.CLOSED, closed.session.status)
        assertEquals(150_000L, closed.expectedCash.amount)
        assertEquals(142_000L, closed.session.physicalCash?.amount)
        assertEquals(-8_000L, closed.session.variance)

        // CLOSED session cannot receive new movement or be closed again with a different payload
        val postCloseMove = moveUc.execute(
            kasir,
            RecordCashMovementInput(
                cashSessionId = opened.id,
                direction = CashMovementDirection.OUT,
                category = CashMovementCategory.OTHER_OUT,
                amount = Rupiah(5_000L),
                reason = "Telat catat"
            )
        )
        assertTrue(postCloseMove is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (postCloseMove as DomainResult.Failure).code)

        val reClose = closeUc.execute(
            kasir,
            CloseCashSessionInput(
                cashSessionId = opened.id,
                physicalCash = Rupiah(150_000L),
                varianceReason = null,
                idempotencyKey = "idem-reclose"
            )
        )
        assertTrue(reClose is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (reClose as DomainResult.Failure).code)

        // CASHIER cannot perform OWNER correction
        val cashierCorrectionFail = correctionUc.execute(
            kasir,
            RecordOwnerCashCorrectionInput(
                cashSessionId = opened.id,
                correctedPhysicalCash = Rupiah(150_000L),
                reason = "Ubah sendiri"
            )
        )
        assertTrue(cashierCorrectionFail is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (cashierCorrectionFail as DomainResult.Failure).code)

        // OWNER records append-only correction -> audit_log created, original cash_session row remains untouched!
        now += 15_000L
        val correction = (correctionUc.execute(
            owner,
            RecordOwnerCashCorrectionInput(
                cashSessionId = opened.id,
                correctedPhysicalCash = Rupiah(150_000L),
                reason = "Uang Rp 8.000 ditemukan terselip di laci bawah",
                idempotencyKey = "idem-corr-1"
            )
        ) as DomainResult.Success).data
        assertEquals(142_000L, correction.oldPhysicalCash.amount)
        assertEquals(150_000L, correction.newPhysicalCash.amount)
        assertEquals(-8_000L, correction.oldVariance)
        assertEquals(0L, correction.newVariance)

        // Original cash_session row in SQLite is completely unchanged
        val rawEntity = database.cashSessionDao().getCashSessionById(tenantA.value, opened.id)!!
        assertEquals(CashSessionStatus.CLOSED.name, rawEntity.status)
        assertEquals(142_000L, rawEntity.physicalCash)
        assertEquals(150_000L, rawEntity.expectedCash)
        assertEquals(-8_000L, rawEntity.variance)
        assertEquals("Salah hitung kembalian Rp 8.000", rawEntity.varianceReason)

        // Summary reflects correction history and effective physical cash/variance
        val reloaded = (summaryUc.execute(owner, opened.id) as DomainResult.Success).data
        assertEquals(1, reloaded.corrections.size)
        assertEquals(150_000L, reloaded.effectivePhysicalCash?.amount)
        assertEquals(0L, reloaded.effectiveVariance)

        // Kasir B cannot view Kasir A's session summary, while OWNER sees all sessions
        val kasirBOtherView = summaryUc.execute(cashierSession(cashierB), opened.id)
        assertTrue(kasirBOtherView is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (kasirBOtherView as DomainResult.Failure).code)
        assertTrue((listUc.execute(cashierSession(cashierB)) as DomainResult.Success).data.isEmpty())
        assertEquals(1, (listUc.execute(owner) as DomainResult.Success).data.size)
    }

    @Test
    fun idempotencyReplayConflictAndAtomicRollbackOnStorageFull() = runBlocking {
        val repo = cashRepo()
        val openUc = OpenCashSessionUseCase(repo)
        val moveUc = RecordCashMovementUseCase(repo)
        val closeUc = CloseCashSessionUseCase(repo)
        val correctionUc = RecordOwnerCashCorrectionUseCase(repo)
        val kasir = cashierSession(cashierA)
        val owner = ownerSession(tenantA)

        // 1. Open idempotency replay & conflict
        val s1 = (openUc.execute(kasir, OpenCashSessionInput(Rupiah(100_000L), "key-open")) as DomainResult.Success).data
        val s1Replay = (openUc.execute(kasir, OpenCashSessionInput(Rupiah(100_000L), "key-open")) as DomainResult.Success).data
        assertEquals(s1.id, s1Replay.id)

        val s1Conflict = openUc.execute(kasir, OpenCashSessionInput(Rupiah(150_000L), "key-open"))
        assertTrue(s1Conflict is DomainResult.Failure)
        assertEquals(ErrorCode.IDEMPOTENCY_CONFLICT, (s1Conflict as DomainResult.Failure).code)

        // 2. Movement idempotency replay & conflict
        val m1 = (moveUc.execute(
            kasir,
            RecordCashMovementInput(
                cashSessionId = s1.id,
                direction = CashMovementDirection.OUT,
                category = CashMovementCategory.OPERATIONAL_EXPENSE,
                amount = Rupiah(10_000L),
                reason = "Parkir kurir",
                idempotencyKey = "key-move"
            )
        ) as DomainResult.Success).data
        val m1Replay = (moveUc.execute(
            kasir,
            RecordCashMovementInput(
                cashSessionId = s1.id,
                direction = CashMovementDirection.OUT,
                category = CashMovementCategory.OPERATIONAL_EXPENSE,
                amount = Rupiah(10_000L),
                reason = "Parkir kurir",
                idempotencyKey = "key-move"
            )
        ) as DomainResult.Success).data
        assertEquals(m1.id, m1Replay.id)
        assertEquals(1, database.cashSessionDao().getCashMovementsForSession(tenantA.value, s1.id).size)

        val m1Conflict = moveUc.execute(
            kasir,
            RecordCashMovementInput(
                cashSessionId = s1.id,
                direction = CashMovementDirection.OUT,
                category = CashMovementCategory.OPERATIONAL_EXPENSE,
                amount = Rupiah(20_000L),
                reason = "Parkir kurir",
                idempotencyKey = "key-move"
            )
        )
        assertTrue(m1Conflict is DomainResult.Failure)
        assertEquals(ErrorCode.IDEMPOTENCY_CONFLICT, (m1Conflict as DomainResult.Failure).code)

        // 3. Close idempotency replay & conflict
        val c1 = (closeUc.execute(kasir, CloseCashSessionInput(s1.id, Rupiah(90_000L), null, "key-close")) as DomainResult.Success).data
        assertFalse(c1.isIdempotentReplay)
        val c1Replay = (closeUc.execute(kasir, CloseCashSessionInput(s1.id, Rupiah(90_000L), null, "key-close")) as DomainResult.Success).data
        assertTrue(c1Replay.isIdempotentReplay)
        assertEquals(90_000L, c1Replay.session.physicalCash?.amount)

        val c1Conflict = closeUc.execute(kasir, CloseCashSessionInput(s1.id, Rupiah(95_000L), "Selisih", "key-close"))
        assertTrue(c1Conflict is DomainResult.Failure)
        assertEquals(ErrorCode.IDEMPOTENCY_CONFLICT, (c1Conflict as DomainResult.Failure).code)

        // 4. Correction idempotency replay & conflict
        val corr1 = (correctionUc.execute(
            owner,
            RecordOwnerCashCorrectionInput(s1.id, Rupiah(92_000L), "Koreksi cek ulang", "key-corr")
        ) as DomainResult.Success).data
        val corr1Replay = (correctionUc.execute(
            owner,
            RecordOwnerCashCorrectionInput(s1.id, Rupiah(92_000L), "Koreksi cek ulang", "key-corr")
        ) as DomainResult.Success).data
        assertEquals(corr1.auditId, corr1Replay.auditId)

        val corr1Conflict = correctionUc.execute(
            owner,
            RecordOwnerCashCorrectionInput(s1.id, Rupiah(93_000L), "Koreksi beda", "key-corr")
        )
        assertTrue(corr1Conflict is DomainResult.Failure)
        assertEquals(ErrorCode.IDEMPOTENCY_CONFLICT, (corr1Conflict as DomainResult.Failure).code)

        // 5. Mid-transaction SQLiteFullException rolls back atomically (no partial open session)
        val failingRepo = cashRepo { stage ->
            if (stage.startsWith("OPEN:")) throw SQLiteFullException("Simulated disk full")
        }
        val fullFail = OpenCashSessionUseCase(failingRepo).execute(
            kasir,
            OpenCashSessionInput(Rupiah(75_000L), "key-open-full")
        )
        assertTrue(fullFail is DomainResult.Failure)
        assertEquals(ErrorCode.STORAGE_FULL, (fullFail as DomainResult.Failure).code)
        assertTrue(database.cashSessionDao().getOpenSessionsByTenant(tenantA.value).isEmpty())
    }

    @Test
    fun tenantIsolationAndRevokedPermissionAreEnforced() = runBlocking {
        val repo = cashRepo()
        val openUc = OpenCashSessionUseCase(repo)
        val summaryUc = GetCashSessionSummaryUseCase(repo)

        val kasir = cashierSession(cashierA)
        val opened = (openUc.execute(kasir, OpenCashSessionInput(Rupiah(80_000L), "key-iso")) as DomainResult.Success).data

        // Tenant B cannot inspect Tenant A's cash session
        val crossTenant = summaryUc.execute(ownerSession(tenantB), opened.id)
        assertTrue(crossTenant is DomainResult.Failure)
        assertEquals(ErrorCode.TENANT_MISMATCH, (crossTenant as DomainResult.Failure).code)

        // Revoke RECORD_CASH_MOVEMENT override for Cashier A -> movement rejected
        database.tenantCoreDao().insertPermission(
            UserPermissionEntity("perm-rev-mv", tenantA.value, cashierA.value, CashSessionConstants.PERMISSION_RECORD_CASH_MOVEMENT, 0, ownerA.value, now)
        )
        val revokedMove = RecordCashMovementUseCase(repo).execute(
            kasir,
            RecordCashMovementInput(
                cashSessionId = opened.id,
                direction = CashMovementDirection.OUT,
                category = CashMovementCategory.OTHER_OUT,
                amount = Rupiah(5_000L),
                reason = "Tanpa izin"
            )
        )
        assertTrue(revokedMove is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (revokedMove as DomainResult.Failure).code)
    }
}
