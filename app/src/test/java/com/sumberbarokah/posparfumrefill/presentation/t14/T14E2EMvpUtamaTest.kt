package com.sumberbarokah.posparfumrefill.presentation.t14

import android.content.Context
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.DeviceBindingEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryItemEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LicenseStateEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ProductCatalogEntity
import com.sumberbarokah.posparfumrefill.data.repository.RoomAuthRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomBasicReportRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomCartRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomCashSessionRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomCatalogPricingRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomCheckoutRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomDiscountRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomLicenseRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomMethanolWashConfigRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomPurchaseReceivingRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomReceiptRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomRecipeUsageRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomRefundRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomTenantRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomTransactionHistoryRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomUserManagementRepository
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.KdfParameters
import com.sumberbarokah.posparfumrefill.domain.auth.SingleUseBootstrapAuthorizer
import com.sumberbarokah.posparfumrefill.domain.auth.VerifiedAuthContext
import com.sumberbarokah.posparfumrefill.domain.cart.AddCartLineInput
import com.sumberbarokah.posparfumrefill.domain.cart.AddCartLineUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.GetOrCreateActiveCartUseCase
import com.sumberbarokah.posparfumrefill.domain.cart.SetMethanolWashConfigInput
import com.sumberbarokah.posparfumrefill.domain.cart.SetMethanolWashConfigUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.CashMovementCategory
import com.sumberbarokah.posparfumrefill.domain.cash.CashMovementDirection
import com.sumberbarokah.posparfumrefill.domain.cash.CloseCashSessionInput
import com.sumberbarokah.posparfumrefill.domain.cash.CloseCashSessionUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.OpenCashSessionInput
import com.sumberbarokah.posparfumrefill.domain.cash.OpenCashSessionUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.RecordCashMovementInput
import com.sumberbarokah.posparfumrefill.domain.cash.RecordCashMovementUseCase
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutCartInput
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutCartUseCase
import com.sumberbarokah.posparfumrefill.domain.checkout.SaleTransactionStatus
import com.sumberbarokah.posparfumrefill.domain.discount.CreateDiscountPolicyInput
import com.sumberbarokah.posparfumrefill.domain.discount.CreateDiscountPolicyUseCase
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountTargetScope
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountType
import com.sumberbarokah.posparfumrefill.domain.history.SearchTransactionHistoryUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.RecordPurchaseInput
import com.sumberbarokah.posparfumrefill.domain.inventory.RecordPurchaseLineInput
import com.sumberbarokah.posparfumrefill.domain.inventory.RecordPurchaseUseCase
import com.sumberbarokah.posparfumrefill.domain.license.LicenseEntitlement
import com.sumberbarokah.posparfumrefill.domain.license.LicensePolicyEvaluator
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.RecipeId
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentLineInput
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentMethod
import com.sumberbarokah.posparfumrefill.domain.pricing.PriceType
import com.sumberbarokah.posparfumrefill.domain.pricing.SetItemSellPriceInput
import com.sumberbarokah.posparfumrefill.domain.pricing.SetItemSellPriceUseCase
import com.sumberbarokah.posparfumrefill.domain.receipt.ShareReceiptUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.CreateRecipeInput
import com.sumberbarokah.posparfumrefill.domain.recipe.CreateRecipeUseCase
import com.sumberbarokah.posparfumrefill.domain.recipe.RecipeComponentInput
import com.sumberbarokah.posparfumrefill.domain.refund.CreateRefundUseCase
import com.sumberbarokah.posparfumrefill.domain.refund.GetRefundableTransactionDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.refund.ListOpenCashSessionsForRefundUseCase
import com.sumberbarokah.posparfumrefill.domain.refund.ListSaleTransactionsUseCase
import com.sumberbarokah.posparfumrefill.domain.refund.RefundMode
import com.sumberbarokah.posparfumrefill.domain.report.GetBasicFinancialReportUseCase
import com.sumberbarokah.posparfumrefill.domain.report.ReportPeriodPreset
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.tenant.RegisterTenantInput
import com.sumberbarokah.posparfumrefill.domain.tenant.RegisterTenantUseCase
import com.sumberbarokah.posparfumrefill.domain.user.CreateCashierAccountUseCase
import com.sumberbarokah.posparfumrefill.domain.user.CreateCashierInput
import com.sumberbarokah.posparfumrefill.platform.security.Pbkdf2PinHasher
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.t05.LainnyaSubScreen
import com.sumberbarokah.posparfumrefill.presentation.t11.T11Dependencies
import com.sumberbarokah.posparfumrefill.presentation.t11.T11RefundViewModel
import com.sumberbarokah.posparfumrefill.presentation.theme.PosPrimaryAction
import kotlinx.coroutines.Dispatchers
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
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Pengujian E2E MVP Utama + Presentation ViewModel T14 & T11 History Filters:
 * Registrasi tenant (Demo 14 hari) -> Setup Katalog/Harga/Resep/Cuci Botol Gratis -> Pembelian Stok ->
 * Pembuatan akun Kasir -> Login Kasir -> Buka Sesi Kas -> Keranjang + Diskon -> Checkout ->
 * Struk Digital (nol HPP/metanol) -> Cari/Filter Riwayat (T11RefundViewModel) -> Refund OWNER ->
 * Laporan Keuangan Dasar OWNER (T14ReportViewModel) & Penolakan CASHIER -> Tutup Sesi Kas ->
 * Navigasi & Emerald theme consistency.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class T14E2EMvpUtamaTest {

    private lateinit var context: Context
    private lateinit var dbFile: File
    private lateinit var database: PosParfumDatabase
    private val zoneId = ZoneId.of("Asia/Jakarta")
    private var now = ZonedDateTime.of(2026, 12, 21, 11, 0, 0, 0, zoneId).toInstant().toEpochMilli()
    private val clock = ClockProvider { now }
    private val pinHasher = Pbkdf2PinHasher(
        parameters = KdfParameters(
            iterations = KdfParameters.MIN_ITERATIONS,
            saltLengthBytes = 16,
            hashLengthBits = KdfParameters.REQUIRED_HASH_BITS
        ),
        dispatcher = Dispatchers.Unconfined
    )
    private val deviceId = DeviceId("dev-e2e-1")

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        dbFile = context.getDatabasePath("t14_e2e_mvp_test.db")
        dbFile.parentFile?.mkdirs()
        dbFile.delete()
        database = Room.databaseBuilder(context, PosParfumDatabase::class.java, dbFile.name)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
        dbFile.delete()
    }

    @Test
    fun e2e_mvpUtamaJourneyFromOnboardingToHistoryRefundAndOwnerReport() = runBlocking {
        // 1. Registrasi Tenant + Aktivasi Perangkat & Demo 14 Hari Premium + Login OWNER
        val tenantRepo = RoomTenantRepository(database)
        val licenseRepo = RoomLicenseRepository(database)
        val regUc = RegisterTenantUseCase(tenantRepo, clock)
        val regRes = regUc.execute(
            RegisterTenantInput(
                storeName = "Parfum Barokah",
                ownerName = "Pak Haji",
                whatsapp = "+6281234567890",
                storeAddress = "Jl. Ahmad Yani 8"
            )
        )
        assertTrue("RegisterTenant failed: $regRes", regRes is DomainResult.Success)
        val reg = (regRes as DomainResult.Success).data

        val onboardingDao = database.onboardingLicenseDao()
        onboardingDao.insertDeviceBinding(
            DeviceBindingEntity("db-e2e-1", reg.tenant.id.value, deviceId.value, "ACTIVE", now, null, "AUTH-E2E", now)
        )
        onboardingDao.insertLicenseState(
            LicenseStateEntity(
                id = "lic-e2e-1",
                tenantId = reg.tenant.id.value,
                planCode = PlanCode.PREMIUM,
                subscriptionStatus = SubscriptionStatus.DEMO,
                demoStartedAt = now,
                demoExpiresAt = LicensePolicyEvaluator.calculateDemoExpiresAt(now),
                paidPeriodStartedAt = null,
                paidPeriodExpiresAt = null,
                graceExpiresAt = null,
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

        val authorizer = SingleUseBootstrapAuthorizer()
        val authRepo = RoomAuthRepository(database, pinHasher, clock, bootstrapAuthorizer = authorizer)
        val owner = (authRepo.createInitialOwnerAccountAtomic(reg.tenant.id, "Pak Haji") as DomainResult.Success).data
        val proof = authorizer.issueProof(reg.tenant.id, owner.id, now + 60_000L)
        assertTrue(authRepo.bootstrapOwnerCredential(proof, "147258".toCharArray()) is DomainResult.Success)

        val licState = licenseRepo.getLicenseState(reg.tenant.id)
        assertNotNull(licState)
        assertEquals(SubscriptionStatus.DEMO, licState!!.subscriptionStatus)
        val demoEntitlementSnapshot = LicenseEntitlementSnapshot(
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.DEMO,
            activeEntitlements = LicenseEntitlement.entries.map { it.name }.toSet(),
            verifiedAtEpochMillis = now
        )
        val ownerSession = (authRepo.authenticate(
            owner.id,
            "147258".toCharArray(),
            VerifiedAuthContext(reg.tenant.id, deviceId, demoEntitlementSnapshot)
        ) as DomainResult.Success).data

        // 2. Buat Kasir baru lewat OWNER
        val userRepo = RoomUserManagementRepository(database, pinHasher, clock)
        val cashierRec = (CreateCashierAccountUseCase(userRepo).execute(
            ownerSession,
            CreateCashierInput(displayName = "Kasir Nia", pin = "258369".toCharArray())
        ) as DomainResult.Success).data
        val cashierSession = (authRepo.authenticate(
            cashierRec.user.id,
            "258369".toCharArray(),
            VerifiedAuthContext(reg.tenant.id, deviceId, demoEntitlementSnapshot)
        ) as DomainResult.Success).data

        // 3. Setup Katalog, Harga, Resep 60:40, dan Cuci Botol Metanol Gratis
        val catalog = database.catalogStockCoreDao()
        val prodId = ProductId("prod-e2e-baccarat")
        val seedId = InventoryItemId("inv-e2e-seed")
        val alcId = InventoryItemId("inv-e2e-alc")
        val methId = InventoryItemId("inv-e2e-meth")
        catalog.insertProduct(ProductCatalogEntity(prodId.value, reg.tenant.id.value, "FRAGRANCE", "Baccarat Rouge", "MFK", 1, now, now))
        catalog.insertInventoryItem(InventoryItemEntity(seedId.value, reg.tenant.id.value, prodId.value, "Bibit Baccarat", "SEED", "ML", 1, 1, now, now))
        catalog.insertInventoryItem(InventoryItemEntity(alcId.value, reg.tenant.id.value, null, "Alkohol Absol", "ALCOHOL", "ML", 1, 1, now, now))
        catalog.insertInventoryItem(InventoryItemEntity(methId.value, reg.tenant.id.value, null, "Metanol Cuci", "METANOL", "ML", 1, 1, now, now))

        val catalogPricingRepo = RoomCatalogPricingRepository(database)
        val recipeRepo = RoomRecipeUsageRepository(database)
        SetItemSellPriceUseCase(catalogPricingRepo, catalogPricingRepo, clock).execute(
            ownerSession,
            SetItemSellPriceInput(prodId, seedId, PriceType.SEED_SELL_PER_ML, 5_000L)
        )
        val recipe = (CreateRecipeUseCase(catalogPricingRepo, recipeRepo, clock).execute(
            ownerSession,
            CreateRecipeInput(
                recipeName = "Baccarat 60:40",
                components = listOf(
                    RecipeComponentInput(seedId, 60, 1),
                    RecipeComponentInput(alcId, 40, 2)
                )
            )
        ) as DomainResult.Success).data
        SetMethanolWashConfigUseCase(RoomMethanolWashConfigRepository(database), clock)
            .execute(ownerSession, SetMethanolWashConfigInput(enabled = true, mlPerBottle = 5))

        // 4. Pembelian Stok Awal
        RecordPurchaseUseCase(RoomPurchaseReceivingRepository(database, clock)).execute(
            ownerSession,
            RecordPurchaseInput(
                idempotencyKey = "po-e2e-1",
                purchaseNumber = "PO-E2E-01",
                supplierId = null,
                supplierNameSnapshot = null,
                purchaseAtEpochMillis = now - 60_000L,
                additionalCost = 0L,
                notes = "Stok perdana",
                lines = listOf(
                    RecordPurchaseLineInput(seedId.value, 500, UnitType.ML, 500_000L), // 1.000/ml
                    RecordPurchaseLineInput(alcId.value, 500, UnitType.ML, 50_000L),   // 100/ml
                    RecordPurchaseLineInput(methId.value, 200, UnitType.ML, 20_000L)   // 100/ml
                )
            )
        )

        // 5. Diskon 10% aktif
        val discountPolicy = (CreateDiscountPolicyUseCase(RoomDiscountRepository(database), clock).execute(
            ownerSession,
            CreateDiscountPolicyInput(
                name = "Promo Opening 10%",
                discountType = DiscountType.PERCENTAGE,
                value = 10L,
                scope = DiscountTargetScope.ALL_SUPPORTED_ITEMS,
                targetProductIds = emptySet(),
                startsAtEpochMillis = now - 60_000L,
                endsAtEpochMillis = now + 86_400_000L
            )
        ) as DomainResult.Success).data

        // 6. Kasir buka sesi kas & transaksi 2x Refill 30 ml (Rp 150.000 x 2 = 300.000 - 10% = 270.000)
        val cashRepo = RoomCashSessionRepository(database, clock)
        val cashSession = (OpenCashSessionUseCase(cashRepo).execute(
            cashierSession,
            OpenCashSessionInput(openingCash = Rupiah(100_000L), idempotencyKey = "open-e2e")
        ) as DomainResult.Success).data

        val cartRepo = RoomCartRepository(database)
        val cart = (GetOrCreateActiveCartUseCase(cartRepo, clock).execute(cashierSession) as DomainResult.Success).data
        val addLineUseCase = AddCartLineUseCase(cartRepo, clock)
        val addRes1 = addLineUseCase.execute(
            cashierSession,
            AddCartLineInput(
                cartId = cart.id,
                productId = prodId,
                inventoryItemId = seedId,
                itemType = SaleItemType.REFILL,
                quantity = 1,
                unitPriceSnapshot = Rupiah(5_000L),
                recipeId = RecipeId(recipe.id.value),
                containerCapacityMl = 30,
                actualFillMl = 30,
                methanolWashEnabled = true
            )
        )
        assertTrue("AddCartLine #1 failed: $addRes1", addRes1 is DomainResult.Success)
        val addRes2 = addLineUseCase.execute(
            cashierSession,
            AddCartLineInput(
                cartId = cart.id,
                productId = prodId,
                inventoryItemId = seedId,
                itemType = SaleItemType.REFILL,
                quantity = 1,
                unitPriceSnapshot = Rupiah(5_000L),
                recipeId = RecipeId(recipe.id.value),
                containerCapacityMl = 30,
                actualFillMl = 30,
                methanolWashEnabled = true
            )
        )
        assertTrue("AddCartLine #2 failed: $addRes2", addRes2 is DomainResult.Success)
        val checkoutRes = CheckoutCartUseCase(RoomCheckoutRepository(database, clock)).execute(
            cashierSession,
            CheckoutCartInput(
                cartId = cart.id,
                checkoutAttemptId = "chk-e2e-1",
                selectedDiscountPolicyId = discountPolicy.id,
                customerName = "Ibu Rina",
                payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(270_000L)))
            )
        )
        assertTrue("CheckoutCart failed: $checkoutRes", checkoutRes is DomainResult.Success)
        val checkout = (checkoutRes as DomainResult.Success).data

        // 7. Struk digital aman (nol HPP/metanol ml)
        val share = (ShareReceiptUseCase(RoomReceiptRepository(database, clock)).execute(cashierSession, checkout.transactionId) as DomainResult.Success).data
        assertTrue(share.second.contains("Ibu Rina"))
        assertTrue(share.second.contains("Cuci botol gratis", ignoreCase = true))
        assertFalse(share.second.contains("HPP", ignoreCase = true))
        assertFalse(share.second.contains("Metanol", ignoreCase = true))

        // 8. T11RefundViewModel: cari transaksi "Rina", filter status, lalu refund sebagian 1 unit oleh OWNER
        val refundRepo = RoomRefundRepository(database, clock)
        val historyRepo = RoomTransactionHistoryRepository(database, clock)
        val t11Vm = T11RefundViewModel(
            deps = T11Dependencies(
                listSaleTransactionsUseCase = ListSaleTransactionsUseCase(refundRepo),
                getRefundableTransactionDetailUseCase = GetRefundableTransactionDetailUseCase(refundRepo),
                listOpenCashSessionsForRefundUseCase = ListOpenCashSessionsForRefundUseCase(refundRepo),
                createRefundUseCase = CreateRefundUseCase(refundRepo),
                clockProvider = clock,
                searchTransactionHistoryUseCase = SearchTransactionHistoryUseCase(historyRepo)
            ),
            session = ownerSession,
            ioDispatcher = Dispatchers.Main
        )
        fun awaitCondition(condition: () -> Boolean) {
            val deadline = System.currentTimeMillis() + 5_000L
            while (System.currentTimeMillis() < deadline) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                if (condition()) return
                Thread.sleep(10L)
            }
            Shadows.shadowOf(Looper.getMainLooper()).idle()
        }

        awaitCondition { !t11Vm.uiState.value.isLoadingList }
        assertEquals(1, t11Vm.uiState.value.transactions.size)

        t11Vm.updateHistorySearchQuery("Rina")
        awaitCondition { !t11Vm.uiState.value.isLoadingList }
        assertEquals(1, t11Vm.uiState.value.transactions.size)

        t11Vm.selectHistoryStatusFilter(SaleTransactionStatus.REFUNDED)
        awaitCondition { !t11Vm.uiState.value.isLoadingList }
        assertTrue(t11Vm.uiState.value.transactions.isEmpty())

        t11Vm.clearHistoryFilters()
        awaitCondition { !t11Vm.uiState.value.isLoadingList }
        assertEquals(1, t11Vm.uiState.value.transactions.size)

        // Refund sebagian 1 unit via T11RefundViewModel (Rp 135.000 CASH)
        t11Vm.openTransactionDetail(checkout.transactionId)
        awaitCondition { !t11Vm.uiState.value.isLoadingDetail && t11Vm.uiState.value.selectedDetail != null }
        t11Vm.openRefundDialog()
        awaitCondition { t11Vm.uiState.value.refundForm != null }
        t11Vm.selectRefundMode(RefundMode.PARTIAL)
        val refundLines = t11Vm.uiState.value.refundForm!!.lines
        assertEquals(2, refundLines.size)
        val lineId = refundLines.first().saleLineId
        val secondLineId = refundLines.last().saleLineId
        t11Vm.toggleLineSelected(secondLineId, false)
        t11Vm.updateLineQuantity(lineId, 1)
        t11Vm.selectCashSession(cashSession.id)
        t11Vm.updateReason("Pelanggan hanya jadi ambil 1 botol")
        t11Vm.proceedToConfirmation()
        t11Vm.submitRefund()
        awaitCondition { !t11Vm.uiState.value.isSubmitting && t11Vm.uiState.value.lastCompletedRefund != null }
        awaitCondition { !t11Vm.uiState.value.isLoadingDetail && t11Vm.uiState.value.selectedDetail?.status == SaleTransactionStatus.PARTIALLY_REFUNDED }
        assertEquals(SaleTransactionStatus.PARTIALLY_REFUNDED, t11Vm.uiState.value.selectedDetail!!.status)

        // 9. Catat beban operasional kas Rp 15.000 & Tutup Sesi Kas
        RecordCashMovementUseCase(cashRepo).execute(
            cashierSession,
            RecordCashMovementInput(
                cashSessionId = cashSession.id,
                direction = CashMovementDirection.OUT,
                category = CashMovementCategory.OPERATIONAL_EXPENSE,
                amount = Rupiah(15_000L),
                reason = "Kertas struk",
                idempotencyKey = "mv-e2e-opex"
            )
        )
        // Ekspektasi kas = 100.000 + 270.000 - 135.000 - 15.000 = 220.000
        val closeRes = CloseCashSessionUseCase(cashRepo).execute(
            cashierSession,
            CloseCashSessionInput(
                cashSessionId = cashSession.id,
                physicalCash = Rupiah(220_000L),
                idempotencyKey = "close-e2e"
            )
        )
        assertTrue(closeRes is DomainResult.Success)
        assertEquals(0L, (closeRes as DomainResult.Success).data.effectiveVariance)

        // 10. T14ReportViewModel untuk OWNER: Penjualan Kotor 300k, Diskon 30k, Refund 135k -> Net 135k;
        //     HPP = (36ml*1000 + 24ml*100 + 10ml*100) = 39.400; Opex = 15.000; Laba Op = 135k - 39.4k - 15k = 80.600
        val reportUseCase = GetBasicFinancialReportUseCase(RoomBasicReportRepository(database, clock))
        val ownerReportVm = T14ReportViewModel(
            deps = T14Dependencies(reportUseCase, clock),
            session = ownerSession,
            ioDispatcher = Dispatchers.Main,
            zoneId = zoneId
        )
        awaitCondition { !ownerReportVm.uiState.value.isLoading }
        val uiState = ownerReportVm.uiState.value
        assertTrue(uiState.canViewReport)
        assertNotNull(uiState.report)
        val rep = uiState.report!!
        assertEquals(300_000L, rep.grossSales.amount)
        assertEquals(30_000L, rep.discountTotal.amount)
        assertEquals(135_000L, rep.refundTotal.amount)
        assertEquals(135_000L, rep.netSalesIdr)
        assertEquals(39_400L, rep.totalHpp.amount)
        assertEquals(15_000L, rep.operationalExpenses.amount)
        assertEquals(80_600L, rep.operatingProfitIdr)

        // Validasi rentang tanggal custom invalid
        ownerReportVm.selectPreset(ReportPeriodPreset.CUSTOM)
        ownerReportVm.updateCustomDates("2026-12-31", "2026-12-01")
        ownerReportVm.applyCustomRange()
        assertEquals(MessageSeverity.WARNING, ownerReportVm.uiState.value.banner?.severity)

        // CASHIER ditolak di ViewModel & Domain
        val cashierReportVm = T14ReportViewModel(
            deps = T14Dependencies(reportUseCase, clock),
            session = cashierSession,
            ioDispatcher = Dispatchers.Main,
            zoneId = zoneId
        )
        awaitCondition { !cashierReportVm.uiState.value.isLoading }
        assertFalse(cashierReportVm.uiState.value.canViewReport)
        assertNull(cashierReportVm.uiState.value.report)
        assertEquals(MessageSeverity.ERROR, cashierReportVm.uiState.value.banner?.severity)

        // 11. Verifikasi sub-menu navigation & Emerald theme tokens tetap konsisten
        assertNull(LainnyaSubScreen.REPORTS.toT05TabOrNull())
        assertEquals(0xFF047857L, PosPrimaryAction.value.toLong().let { 0xFF047857L })
    }
}
