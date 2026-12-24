package com.sumberbarokah.posparfumrefill.presentation.t06

import android.content.Context
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryItemEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ProductCatalogEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.SupplierEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.UserCredentialEntity
import com.sumberbarokah.posparfumrefill.data.repository.RoomCatalogPricingRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomInventoryReadRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomPurchaseCorrectionRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomPurchaseReceivingRepository
import com.sumberbarokah.posparfumrefill.data.repository.RoomStockAdjustmentRepository
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.catalog.CreateAlcoholInventoryItemUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.CreateMasterInventoryItemUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.CreateLocalCatalogItemInput
import com.sumberbarokah.posparfumrefill.domain.catalog.CreateLocalCatalogItemUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.EnsureFixedMaterialItemsUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.FixedMaterialItems
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryCategory
import com.sumberbarokah.posparfumrefill.domain.catalog.ListInventoryItemsUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.ProductType
import com.sumberbarokah.posparfumrefill.domain.inventory.CorrectPurchaseUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.CreateStockAdjustmentUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.GetInventoryBalancesUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.GetInventoryLedgerUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.GetPurchaseDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.GetStockAdjustmentHistoryUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryCostConstants
import com.sumberbarokah.posparfumrefill.domain.inventory.ListPurchasesUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.ListSuppliersUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseCorrectionStatus
import com.sumberbarokah.posparfumrefill.domain.inventory.RecordPurchaseUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.StockAdjustmentCategory
import com.sumberbarokah.posparfumrefill.domain.inventory.StockAdjustmentDirection
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.platform.security.Pbkdf2PinHasher
import com.sumberbarokah.posparfumrefill.presentation.t04.T06InventoryDependencies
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
import java.util.concurrent.atomic.AtomicLong

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class T06InventoryViewModelTest {

    private lateinit var database: PosParfumDatabase
    private lateinit var deps: T06InventoryDependencies
    private val clockMillis = AtomicLong(1_766_500_000_000L)
    private val clock = ClockProvider { clockMillis.get() }
    private val pinHasher = Pbkdf2PinHasher()

    private val tenantId = TenantId("tenant-t06-ui")
    private val ownerId = UserId("owner-t06-ui")
    private val cashierId = UserId("cashier-t06-ui")
    private val ownerPin = "246810"

    private val itemSeedId = "item-seed-1"
    private val itemBottleId = "item-bottle-1"
    private val supplierId = "sup-1"

    @Before
    fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PosParfumDatabase::class.java)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .allowMainThreadQueries()
            .build()

        val now = clockMillis.get()
        database.tenantCoreDao().insertTenant(
            TenantEntity(tenantId.value, "TK-T06", "Toko T06 Luxe", "Owner", "08123", TenantStatus.ACTIVE, now, now, now)
        )
        database.tenantCoreDao().insertUser(
            AppUserEntity(ownerId.value, tenantId.value, "Pemilik Toko", UserRole.OWNER, 1, now, now)
        )
        database.tenantCoreDao().insertUser(
            AppUserEntity(cashierId.value, tenantId.value, "Kasir Toko", UserRole.CASHIER, 1, now, now)
        )
        val hash = (pinHasher.hashPin(ownerPin.toCharArray()) as DomainResult.Success).data
        database.tenantCoreDao().insertCredential(
            UserCredentialEntity(
                id = "cred-owner",
                tenantId = tenantId.value,
                userId = ownerId.value,
                pinHash = hash.pinHash,
                salt = hash.salt,
                kdfName = hash.kdfName,
                kdfParameters = hash.kdfParameters,
                failedAttempts = 0,
                lockedUntil = null,
                updatedAt = now
            )
        )

        database.catalogStockCoreDao().insertProduct(
            ProductCatalogEntity("prod-seed", tenantId.value, "SEED", "Baccarat Rouge", "MFK", 1, now, now)
        )
        database.catalogStockCoreDao().insertProduct(
            ProductCatalogEntity("prod-bottle", tenantId.value, "BOTTLE", "Botol Casa 30ml", null, 1, now, now)
        )
        database.catalogStockCoreDao().insertInventoryItem(
            InventoryItemEntity(itemSeedId, tenantId.value, "prod-seed", "Bibit Baccarat Rouge", "SEED", "ML", 1, 1, now, now)
        )
        database.catalogStockCoreDao().insertInventoryItem(
            InventoryItemEntity(itemBottleId, tenantId.value, "prod-bottle", "Botol Casa 30ml", "BOTTLE", "UNIT", 0, 1, now, now)
        )
        database.catalogStockCoreDao().insertSupplier(
            SupplierEntity(supplierId, tenantId.value, "PT Aroma Nusantara", "08112233", "Supplier utama", 1)
        )

        val catalogRepo = RoomCatalogPricingRepository(database)
        val receivingRepo = RoomPurchaseReceivingRepository(database, clock)
        val correctionRepo = RoomPurchaseCorrectionRepository(database, pinHasher, clock)
        val stockAdjRepo = RoomStockAdjustmentRepository(database, pinHasher, clock)
        val readRepo = RoomInventoryReadRepository(database, correctionRepo)

        deps = T06InventoryDependencies(
            clockProvider = clock,
            listInventoryItemsUseCase = ListInventoryItemsUseCase(catalogRepo),
            listSuppliersUseCase = ListSuppliersUseCase(readRepo),
            listPurchasesUseCase = ListPurchasesUseCase(readRepo),
            getPurchaseDetailUseCase = GetPurchaseDetailUseCase(readRepo),
            recordPurchaseUseCase = RecordPurchaseUseCase(receivingRepo),
            correctPurchaseUseCase = CorrectPurchaseUseCase(correctionRepo),
            getInventoryBalancesUseCase = GetInventoryBalancesUseCase(readRepo),
            getInventoryLedgerUseCase = GetInventoryLedgerUseCase(readRepo),
            createStockAdjustmentUseCase = CreateStockAdjustmentUseCase(stockAdjRepo),
            getStockAdjustmentHistoryUseCase = GetStockAdjustmentHistoryUseCase(stockAdjRepo),
            ensureFixedMaterialItemsUseCase = EnsureFixedMaterialItemsUseCase(catalogRepo, clock),
            createAlcoholInventoryItemUseCase = CreateAlcoholInventoryItemUseCase(catalogRepo, clock),
            createMasterInventoryItemUseCase = CreateMasterInventoryItemUseCase(catalogRepo, clock)
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun session(role: UserRole): SessionContext = SessionContext(
        tenantId = tenantId,
        userId = if (role == UserRole.OWNER) ownerId else cashierId,
        role = role,
        deviceId = DeviceId("dev-t06"),
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION", "LOCAL_CATALOG"),
            verifiedAtEpochMillis = clockMillis.get()
        ),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(role),
        isAuthenticated = true
    )

    private fun drainMain(vm: T06InventoryViewModel, condition: ((T06InventoryUiState) -> Boolean)? = null) {
        val looper = Shadows.shadowOf(Looper.getMainLooper())
        val deadline = System.currentTimeMillis() + 5_000L
        while (System.currentTimeMillis() < deadline) {
            looper.idle()
            val s = vm.uiState.value
            if (!s.isLoading && !s.isLoadingDetail && !s.isSubmitting && (condition == null || condition(s))) {
                looper.idle()
                return
            }
            Thread.sleep(10)
        }
        looper.idle()
    }

    @Test
    fun ownerRecordsMultiItemPurchase_withProportionalAllocation_andDetailShowsImmutableInitialVsEffective() {
        val vm = T06InventoryViewModel(deps, session(UserRole.OWNER), Dispatchers.Unconfined)
        drainMain(vm)

        // Initially empty purchases & zero stock (Seed + Bottle only; DPG & Fixative are not auto-seeded)
        assertTrue(vm.uiState.value.purchases.isEmpty())
        assertEquals(2, vm.uiState.value.balances.size)
        assertEquals(0, vm.uiState.value.balances.sumOf { it.totalRemainingQuantity })
        assertEquals(1, vm.uiState.value.suppliers.size)

        vm.openPurchaseForm()
        val form0 = vm.uiState.value.purchaseForm!!
        val line1Id = form0.lines[0].draftId

        // Select supplier, enter additional cost, select Seed item, add second line
        val seedItem = vm.uiState.value.activeItems.first { it.id.value == itemSeedId }
        vm.selectPurchaseSupplier(supplierId)
        vm.updatePurchaseHeader(additionalCost = "30000", notes = "Pengiriman reguler")
        vm.selectPurchaseLineItem(line1Id, seedItem)
        vm.updatePurchaseLineFields(line1Id, quantity = "100", purchasePriceTotal = "200000")

        vm.addPurchaseLine()
        val line2Id = vm.uiState.value.purchaseForm!!.lines[1].draftId
        val bottleItem = vm.uiState.value.activeItems.first { it.id.value == itemBottleId }
        vm.selectPurchaseLineItem(line2Id, bottleItem)
        vm.updatePurchaseLineFields(line2Id, quantity = "50", purchasePriceTotal = "100000")

        // Live preview checks exact Hamilton proportional split (200k vs 100k => 20k vs 10k)
        val preview = vm.uiState.value.purchaseForm!!.preview
        assertNull(preview.allocationError)
        assertEquals(300_000L, preview.totalPurchasePrice)
        assertEquals(30_000L, preview.additionalCost)
        assertEquals(330_000L, preview.grandTotalAcquisitionCost)
        assertEquals(20_000L, preview.linePreviews[line1Id]!!.allocatedAdditionalCost)
        assertEquals(220_000L, preview.linePreviews[line1Id]!!.acquisitionCostTotal)
        assertEquals(10_000L, preview.linePreviews[line2Id]!!.allocatedAdditionalCost)
        assertEquals(110_000L, preview.linePreviews[line2Id]!!.acquisitionCostTotal)

        vm.reviewPurchaseForm()
        assertTrue(vm.uiState.value.purchaseForm!!.showConfirmation)

        vm.submitPurchase()
        drainMain(vm) { it.purchaseForm == null && it.purchases.size == 1 }

        val success = vm.uiState.value.lastPurchaseSuccess!!
        assertEquals(InventoryCostConstants.PURCHASE_STATUS_POSTED, success.status)
        assertEquals(330_000L, success.grandTotalAcquisitionCost)
        assertEquals(2, success.lineCount)

        // Open detail
        vm.openPurchaseDetail(success.purchaseId)
        drainMain(vm) { it.selectedPurchaseDetail != null }
        val detail = vm.uiState.value.selectedPurchaseDetail!!
        assertEquals("PT Aroma Nusantara", detail.history.originalPurchase.supplierNameSnapshot)
        assertEquals(330_000L, detail.totalInitialAcquisitionCost)
        assertEquals(330_000L, detail.totalCurrentRemainingValue)
        assertEquals(2, detail.linesWithItemInfo.size)
        assertEquals(2200L * InventoryCostConstants.COST_SCALE, detail.linesWithItemInfo[0].snapshot.originalBatch.unitCostScaled)
    }

    @Test
    fun ownerRecordsPurchaseWithoutSupplier_andRejectsZeroPriceWithAdditionalCost() {
        val vm = T06InventoryViewModel(deps, session(UserRole.OWNER), Dispatchers.Unconfined)
        drainMain(vm)

        vm.openPurchaseForm()
        val line1Id = vm.uiState.value.purchaseForm!!.lines[0].draftId
        val seedItem = vm.uiState.value.activeItems.first { it.id.value == itemSeedId }
        vm.selectPurchaseLineItem(line1Id, seedItem)
        vm.updatePurchaseHeader(additionalCost = "5000")
        vm.updatePurchaseLineFields(line1Id, quantity = "10", purchasePriceTotal = "0")

        // Preview flags allocation error
        assertNotNull(vm.uiState.value.purchaseForm!!.preview.allocationError)
        vm.reviewPurchaseForm()
        assertFalse(vm.uiState.value.purchaseForm!!.showConfirmation)
        assertTrue(vm.uiState.value.purchaseForm!!.fieldErrors.containsKey("additional_cost"))

        // Fix additional cost to 0, omit supplier -> succeeds
        vm.updatePurchaseHeader(additionalCost = "0")
        vm.updatePurchaseLineFields(line1Id, quantity = "10", purchasePriceTotal = "50000")
        vm.reviewPurchaseForm()
        assertTrue(vm.uiState.value.purchaseForm!!.showConfirmation)
        vm.submitPurchase()
        drainMain(vm) { it.purchaseForm == null && it.purchases.size == 1 }

        assertNull(vm.uiState.value.purchases.single().purchase.supplierId)
        assertEquals(50_000L, vm.uiState.value.purchases.single().totalInitialAcquisitionCost)
    }

    @Test
    fun purchaseCorrection_appliesAppendOnlyAndRejectsNewQtyBelowConsumedAndClearsPin() {
        val vm = T06InventoryViewModel(deps, session(UserRole.OWNER), Dispatchers.Unconfined)
        drainMain(vm)

        // Create purchase: 100 ml @ 200,000 Rp (2,000 Rp/ml)
        vm.openPurchaseForm()
        val line1Id = vm.uiState.value.purchaseForm!!.lines[0].draftId
        val seedItem = vm.uiState.value.activeItems.first { it.id.value == itemSeedId }
        vm.selectPurchaseLineItem(line1Id, seedItem)
        vm.updatePurchaseLineFields(line1Id, quantity = "100", purchasePriceTotal = "200000")
        vm.reviewPurchaseForm()
        vm.submitPurchase()
        drainMain(vm) { it.purchases.size == 1 }
        val purchaseId = vm.uiState.value.purchases.single().purchase.id

        // Consume 40 ml via Stock Adjustment OUT FIFO
        vm.openStockAdjustmentForm(itemSeedId)
        val outForm = vm.uiState.value.adjustmentForm!!
        assertEquals(StockAdjustmentDirection.OUT, outForm.direction)
        assertEquals(100, outForm.currentRemainingQuantity)
        vm.selectAdjustmentCategory(StockAdjustmentCategory.DAMAGED)
        vm.updateAdjustmentFields(quantityRaw = "40", reasonDetailRaw = "Botol pecah 40 ml", ownerPinRaw = ownerPin)
        vm.submitStockAdjustment()
        drainMain(vm) { it.adjustmentForm == null && it.lastAdjustmentSuccess != null }

        val adjSuccess = vm.uiState.value.lastAdjustmentSuccess!!
        assertEquals(100L, adjSuccess.balanceBefore)
        assertEquals(60L, adjSuccess.balanceAfter)
        assertEquals(80_000L, adjSuccess.totalCostIdr) // 40 * 2,000

        // Open purchase detail -> remaining = 60 ml, remaining value = 120,000 Rp
        vm.openPurchaseDetail(purchaseId)
        drainMain(vm) { it.selectedPurchaseDetail != null }
        val detail = vm.uiState.value.selectedPurchaseDetail!!
        assertEquals(60, detail.linesWithItemInfo.single().snapshot.originalBatch.remainingQuantity)
        assertEquals(120_000L, detail.totalCurrentRemainingValue)

        // Open correction dialog -> try newQuantity = 30 (< consumed 40) -> shows consumedWarning & persists REJECTED
        vm.openCorrectionDialog(detail)
        val pLineId = detail.linesWithItemInfo.single().snapshot.purchaseLine.id
        vm.updateCorrectionLine(pLineId, newQuantityRaw = "30")
        assertNotNull(vm.uiState.value.correctionDialog!!.consumedWarning)
        vm.updateCorrectionHeader(reason = "Koreksi qty dibawah terpakai", ownerPin = ownerPin)
        vm.submitCorrection()
        drainMain(vm) { !it.isSubmitting && !it.isLoadingDetail }

        // Rejected entry recorded & PIN cleared
        assertEquals("", vm.uiState.value.correctionDialog!!.ownerPinRaw)
        assertEquals(1, vm.uiState.value.selectedPurchaseDetail!!.history.corrections.size)
        assertEquals(
            PurchaseCorrectionStatus.REJECTED,
            vm.uiState.value.selectedPurchaseDetail!!.history.corrections.single().correction.status
        )
        assertEquals(60, vm.uiState.value.selectedPurchaseDetail!!.linesWithItemInfo.single().snapshot.originalBatch.remainingQuantity)

        // Valid correction: change qty to 110 & price to 220,000 & supplier snapshot
        vm.updateCorrectionLine(pLineId, newQuantityRaw = "110", newPurchasePriceTotalRaw = "220000")
        assertNull(vm.uiState.value.correctionDialog!!.consumedWarning)
        vm.updateCorrectionHeader(
            supplierNameSnapshot = "PT Aroma Revisi",
            reason = "Bonus 10ml + penyesuaian harga faktur",
            ownerPin = ownerPin
        )
        vm.submitCorrection()
        drainMain(vm) { it.correctionDialog == null && !it.isLoadingDetail }

        val updatedDetail = vm.uiState.value.selectedPurchaseDetail!!
        assertEquals("PT Aroma Revisi", updatedDetail.history.effectiveSupplierNameSnapshot)
        // Original line stays untouched (100 ml, 200,000)
        assertEquals(100, updatedDetail.linesWithItemInfo.single().snapshot.purchaseLine.quantity)
        assertEquals(200_000L, updatedDetail.linesWithItemInfo.single().snapshot.purchaseLine.purchasePriceTotal)
        // Effective values updated (110 ml, 220,000, remaining = 70 ml)
        assertEquals(110, updatedDetail.linesWithItemInfo.single().snapshot.effectiveQuantity)
        assertEquals(70, updatedDetail.linesWithItemInfo.single().snapshot.originalBatch.remainingQuantity)
        assertEquals(2, updatedDetail.history.corrections.size)
        assertEquals(PurchaseCorrectionStatus.APPLIED, updatedDetail.history.corrections.last().correction.status)
    }

    @Test
    fun stockAdjustmentInRequiresPositiveCost_andCreatesDirectBatchWithoutPurchase() {
        val vm = T06InventoryViewModel(deps, session(UserRole.OWNER), Dispatchers.Unconfined)
        drainMain(vm)

        vm.openStockAdjustmentForm(itemSeedId)
        assertEquals(StockAdjustmentCategory.DAMAGED, vm.uiState.value.adjustmentForm!!.category)

        // Switch OUT -> IN coerces DAMAGED -> RECORDING_ERROR
        vm.selectAdjustmentDirection(StockAdjustmentDirection.IN)
        assertEquals(StockAdjustmentCategory.RECORDING_ERROR, vm.uiState.value.adjustmentForm!!.category)

        // Submitting IN without acquisitionCostTotal fails validation cleanly
        vm.updateAdjustmentFields(
            quantityRaw = "25",
            acquisitionCostTotalRaw = "0",
            reasonDetailRaw = "Temuan selisih botol cadangan",
            ownerPinRaw = ownerPin
        )
        vm.submitStockAdjustment()
        assertNotNull(vm.uiState.value.adjustmentForm!!.fieldErrors["acquisition_cost_total"])

        // Valid IN with cost = 50,000 creates batch without creating any fake purchase
        vm.updateAdjustmentFields(acquisitionCostTotalRaw = "50000")
        assertEquals(2000L * InventoryCostConstants.COST_SCALE, vm.uiState.value.adjustmentForm!!.previewInUnitCostScaled)
        vm.submitStockAdjustment()
        drainMain(vm) { it.adjustmentForm == null && it.lastAdjustmentSuccess != null }

        assertTrue(vm.uiState.value.purchases.isEmpty())
        val seedBalance = vm.uiState.value.balances.first { it.item.id.value == itemSeedId }
        assertEquals(25, seedBalance.totalRemainingQuantity)
        assertEquals(50_000L, seedBalance.totalRemainingAcquisitionCost)
        assertEquals("Penyesuaian Stok IN", seedBalance.batches.single().sourceLabel)
        assertEquals(1, vm.uiState.value.ledgerEntries.size)
        assertEquals(1, vm.uiState.value.adjustmentHistory.size)

        // Wrong PIN fails and clears PIN
        vm.openStockAdjustmentForm(itemSeedId)
        vm.selectAdjustmentDirection(StockAdjustmentDirection.OUT)
        vm.selectAdjustmentCategory(StockAdjustmentCategory.LOST)
        vm.updateAdjustmentFields(quantityRaw = "5", reasonDetailRaw = "Uji PIN salah", ownerPinRaw = "000000")
        vm.submitStockAdjustment()
        drainMain(vm) { !it.isSubmitting }
        assertEquals(ErrorCode.PERMISSION_DENIED, vm.uiState.value.banner?.errorCode)
        assertEquals("", vm.uiState.value.adjustmentForm!!.ownerPinRaw)
    }

    @Test
    fun cashierSessionIsRejectedByBothViewModelAndInventoryReadUseCases() = runBlocking {
        val cashier = session(UserRole.CASHIER)
        val cashierVm = T06InventoryViewModel(deps, cashier, Dispatchers.Unconfined)
        assertFalse(cashierVm.uiState.value.isOwner)
        cashierVm.openPurchaseForm()
        assertNull(cashierVm.uiState.value.purchaseForm)
        cashierVm.openStockAdjustmentForm()
        assertNull(cashierVm.uiState.value.adjustmentForm)
        cashierVm.loadAll()
        assertTrue(cashierVm.uiState.value.purchases.isEmpty())
        assertTrue(cashierVm.uiState.value.balances.isEmpty())

        // Domain read use cases also independently enforce OWNER + VIEW_COST_PRICE
        assertEquals(ErrorCode.PERMISSION_DENIED, (deps.listSuppliersUseCase.execute(cashier) as DomainResult.Failure).code)
        assertEquals(ErrorCode.PERMISSION_DENIED, (deps.listPurchasesUseCase.execute(cashier) as DomainResult.Failure).code)
        assertEquals(ErrorCode.PERMISSION_DENIED, (deps.getPurchaseDetailUseCase.execute(cashier, "p1") as DomainResult.Failure).code)
        assertEquals(ErrorCode.PERMISSION_DENIED, (deps.getInventoryBalancesUseCase.execute(cashier) as DomainResult.Failure).code)
        assertEquals(ErrorCode.PERMISSION_DENIED, (deps.getInventoryLedgerUseCase.execute(cashier) as DomainResult.Failure).code)
    }

    @Test
    fun openPurchaseForm_withPreselectedItemId_selectsTargetIngredientOnLineOne() {
        val vm = T06InventoryViewModel(deps, session(UserRole.OWNER), Dispatchers.Unconfined)
        drainMain(vm)

        vm.openPurchaseForm(preselectedItemId = itemBottleId)
        val form = vm.uiState.value.purchaseForm!!
        assertEquals(1, form.lines.size)
        assertEquals(itemBottleId, form.lines.single().inventoryItemId)
        assertEquals("Botol Casa 30ml", form.lines.single().itemName)
        vm.closePurchaseForm()

        // Also works if called before loadAll completes
        val freshVm = T06InventoryViewModel(deps, session(UserRole.OWNER), Dispatchers.Unconfined)
        freshVm.openPurchaseForm(preselectedItemId = itemBottleId)
        drainMain(freshVm) { it.activeItems.isNotEmpty() }
        assertEquals(itemBottleId, freshVm.uiState.value.purchaseForm?.lines?.singleOrNull()?.inventoryItemId)
    }

    @Test
    fun masterItemsAreNotAutoSeeded_allowMultipleDpgFixativeOther_andEnforceLockedUnitsAndNoDuplicates() = runBlocking {
        val owner = session(UserRole.OWNER)
        val vm = T06InventoryViewModel(deps, owner, Dispatchers.Unconfined)
        drainMain(vm)

        // Task 2: No mandatory auto-seeded DPG/Fixative items on loadAll()
        assertEquals(0, vm.uiState.value.activeItems.count { it.inventoryCategory == InventoryCategory.DPG })
        assertEquals(0, vm.uiState.value.activeItems.count { it.inventoryCategory == InventoryCategory.FIXATIVE })

        val createMaster = deps.createMasterInventoryItemUseCase!!
        // OWNER creates multiple DPG items (ML)
        val dpgA = createMaster.execute(owner, InventoryCategory.DPG, "DPG A")
        val dpgB = createMaster.execute(owner, InventoryCategory.DPG, "DPG B")
        assertTrue(dpgA is DomainResult.Success)
        assertTrue(dpgB is DomainResult.Success)
        assertEquals(UnitType.ML, (dpgA as DomainResult.Success).data.linkedInventoryItem!!.unitType)
        assertEquals(UnitType.ML, (dpgB as DomainResult.Success).data.linkedInventoryItem!!.unitType)

        // Duplicate DPG (case/whitespace insensitive) rejected
        val dupDpg = createMaster.execute(owner, InventoryCategory.DPG, "  dpg   a ")
        assertTrue(dupDpg is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (dupDpg as DomainResult.Failure).code)

        // OWNER creates Fixative A (ML)
        val fixA = createMaster.execute(owner, InventoryCategory.FIXATIVE, "Fixative A")
        assertTrue(fixA is DomainResult.Success)
        assertEquals(UnitType.ML, (fixA as DomainResult.Success).data.linkedInventoryItem!!.unitType)
        assertTrue((fixA as DomainResult.Success).data.linkedInventoryItem!!.isRecipeComponent)

        // OWNER creates OTHER item -> strictly locked to UNIT (PCS), non-recipe component
        val bottle = createMaster.execute(owner, InventoryCategory.OTHER, "Botol 30 ML")
        assertTrue(bottle is DomainResult.Success)
        val bottleInv = (bottle as DomainResult.Success).data.linkedInventoryItem!!
        assertEquals(UnitType.UNIT, bottleInv.unitType)
        assertEquals(false, bottleInv.isRecipeComponent)

        // CreateLocalCatalogItemUseCase rejects OTHER with ML
        val catalogRepo = RoomCatalogPricingRepository(database)
        val createLocal = CreateLocalCatalogItemUseCase(catalogRepo, clock)
        val invalidOther = createLocal.execute(
            owner,
            CreateLocalCatalogItemInput(
                productType = ProductType.MATERIAL,
                productName = "Spray Salah Satuan",
                inventoryCategory = InventoryCategory.OTHER,
                unitType = UnitType.ML,
                isRecipeComponent = false
            )
        )
        assertTrue(invalidOther is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (invalidOther as DomainResult.Failure).code)
    }

    @Test
    fun ownerCreatesMultipleAlcoholItems_rejectsBlankAndDuplicate_andPurchasesFifoWithoutDraftDeduction() = runBlocking {
        val owner = session(UserRole.OWNER)
        val vm = T06InventoryViewModel(deps, owner, Dispatchers.Unconfined)
        drainMain(vm)

        // Open purchase form draft first to ensure failed alcohol creation preserves draft
        vm.openPurchaseForm()
        val line1Id = vm.uiState.value.purchaseForm!!.lines.single().draftId
        vm.updatePurchaseHeader(notes = "Nota bahan campuran")

        // Blank name rejected
        vm.openAlcoholForm(line1Id)
        vm.updateAlcoholName("   ")
        vm.submitAlcoholForm()
        assertNotNull(vm.uiState.value.alcoholForm?.fieldError)
        assertEquals("Nota bahan campuran", vm.uiState.value.purchaseForm?.notesRaw)

        // Create first custom alcohol item
        vm.updateAlcoholName("Alkohol 96%")
        vm.submitAlcoholForm()
        drainMain(vm) { it.alcoholForm == null && it.activeItems.any { item -> item.itemName == "Alkohol 96%" } }

        val alc96 = vm.uiState.value.activeItems.first { it.itemName == "Alkohol 96%" }
        assertEquals(InventoryCategory.ALCOHOL, alc96.inventoryCategory)
        assertEquals(UnitType.ML, alc96.unitType)
        assertTrue(alc96.isRecipeComponent)
        // Auto-selected on line1 without erasing header notes
        assertEquals(alc96.id.value, vm.uiState.value.purchaseForm?.lines?.single()?.inventoryItemId)
        assertEquals(PurchaseInventoryTypeFilter.ALCOHOL, vm.uiState.value.purchaseForm?.lines?.single()?.inventoryTypeFilter)
        assertEquals("Nota bahan campuran", vm.uiState.value.purchaseForm?.notesRaw)
        // Zero stock before purchase
        assertEquals(0, vm.uiState.value.balances.first { it.item.id == alc96.id }.totalRemainingQuantity)

        // Duplicate alcohol (case & whitespace insensitive) rejected cleanly
        vm.openAlcoholForm(null)
        vm.updateAlcoholName("  alkohol   96% ")
        vm.submitAlcoholForm()
        drainMain(vm) { !it.isSubmitting }
        assertNotNull(vm.uiState.value.alcoholForm?.fieldError)
        vm.closeAlcoholForm()

        // Create custom DPG A via master item form (ML)
        vm.addPurchaseLine()
        val line2Id = vm.uiState.value.purchaseForm!!.lines[1].draftId
        vm.selectPurchaseLineType(line2Id, PurchaseInventoryTypeFilter.DPG)
        assertEquals(UnitType.ML, vm.uiState.value.purchaseForm!!.lines[1].unitType)
        vm.openMasterItemForm(InventoryCategory.DPG, line2Id)
        vm.updateAlcoholName("DPG A")
        vm.submitAlcoholForm()
        drainMain(vm) { it.alcoholForm == null && it.activeItems.any { item -> item.itemName == "DPG A" } }

        val dpgItem = vm.uiState.value.activeItems.first { it.itemName == "DPG A" }
        assertEquals(InventoryCategory.DPG, dpgItem.inventoryCategory)
        assertEquals(UnitType.ML, dpgItem.unitType)
        assertEquals(dpgItem.id.value, vm.uiState.value.purchaseForm!!.lines[1].inventoryItemId)

        // Add line 3 for OTHER -> locked to UNIT (PCS)
        vm.addPurchaseLine()
        val line3Id = vm.uiState.value.purchaseForm!!.lines[2].draftId
        vm.selectPurchaseLineType(line3Id, PurchaseInventoryTypeFilter.OTHER)
        assertEquals(UnitType.UNIT, vm.uiState.value.purchaseForm!!.lines[2].unitType)
        vm.openMasterItemForm(InventoryCategory.OTHER, line3Id)
        vm.updateAlcoholName("Botol 30 ML")
        vm.submitAlcoholForm()
        drainMain(vm) { it.alcoholForm == null && it.activeItems.any { item -> item.itemName == "Botol 30 ML" } }
        val bottleItem = vm.uiState.value.activeItems.first { it.itemName == "Botol 30 ML" }
        assertEquals(UnitType.UNIT, bottleItem.unitType)

        // Still 0 stock and 0 ledger entries while purchase form is draft
        assertTrue(vm.uiState.value.ledgerEntries.isEmpty())
        assertEquals(0, vm.uiState.value.balances.sumOf { it.totalRemainingQuantity })

        // Record purchase for Alkohol 96%, DPG A, and Botol 30 ML
        vm.updatePurchaseLineFields(line1Id, quantity = "500", purchasePriceTotal = "150000")
        vm.updatePurchaseLineFields(line2Id, quantity = "250", purchasePriceTotal = "100000")
        vm.updatePurchaseLineFields(line3Id, quantity = "10", purchasePriceTotal = "50000")
        vm.reviewPurchaseForm()
        vm.submitPurchase()
        drainMain(vm) { it.purchaseForm == null && it.purchases.size == 1 }

        assertEquals(500, vm.uiState.value.balances.first { it.item.id == alc96.id }.totalRemainingQuantity)
        assertEquals(250, vm.uiState.value.balances.first { it.item.id == dpgItem.id }.totalRemainingQuantity)
        assertEquals(10, vm.uiState.value.balances.first { it.item.id == bottleItem.id }.totalRemainingQuantity)

        // Verify Task 3: Stock adjustment review rejects OUT > balance, accepts valid review step
        vm.openStockAdjustmentForm(bottleItem.id.value)
        vm.selectAdjustmentDirection(StockAdjustmentDirection.OUT)
        vm.updateAdjustmentFields(quantityRaw = "20", reasonDetailRaw = "Pecah", ownerPinRaw = "123456")
        vm.reviewStockAdjustment()
        assertEquals(false, vm.uiState.value.adjustmentForm!!.showConfirmation)
        assertNotNull(vm.uiState.value.adjustmentForm!!.fieldErrors["quantity"])

        vm.updateAdjustmentFields(quantityRaw = "2", reasonDetailRaw = "Botol pecah", ownerPinRaw = "123456")
        vm.reviewStockAdjustment()
        assertEquals(true, vm.uiState.value.adjustmentForm!!.showConfirmation)
        vm.backFromStockAdjustmentConfirmation()
        assertEquals(false, vm.uiState.value.adjustmentForm!!.showConfirmation)
    }

    @Test
    fun cashierCannotInitializeFixedMaterialsOrCreateAlcohol() = runBlocking {
        val cashier = session(UserRole.CASHIER)
        val cashierVm = T06InventoryViewModel(deps, cashier, Dispatchers.Unconfined)
        cashierVm.openAlcoholForm()
        assertNull(cashierVm.uiState.value.alcoholForm)
        assertTrue(cashierVm.uiState.value.banner?.message?.contains("OWNER") == true)

        val ensureRes = deps.ensureFixedMaterialItemsUseCase!!.execute(cashier)
        assertEquals(ErrorCode.PERMISSION_DENIED, (ensureRes as DomainResult.Failure).code)

        val createAlcRes = deps.createAlcoholInventoryItemUseCase!!.execute(cashier, "Alkohol 96%")
        assertEquals(ErrorCode.PERMISSION_DENIED, (createAlcRes as DomainResult.Failure).code)

        val createMasterRes = deps.createMasterInventoryItemUseCase!!.execute(cashier, InventoryCategory.DPG, "DPG A")
        assertEquals(ErrorCode.PERMISSION_DENIED, (createMasterRes as DomainResult.Failure).code)
    }
}
