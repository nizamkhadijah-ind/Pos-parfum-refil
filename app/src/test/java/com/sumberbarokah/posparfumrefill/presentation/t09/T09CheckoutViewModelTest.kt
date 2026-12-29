package com.sumberbarokah.posparfumrefill.presentation.t09

import android.os.Looper
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.cart.CartCatalogOption
import com.sumberbarokah.posparfumrefill.domain.catalog.ProductType
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutAttemptStatus
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutAttemptSummary
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutCartInput
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutCartUseCase
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutReconciliationOutcome
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutRepository
import com.sumberbarokah.posparfumrefill.domain.checkout.GetOpenCheckoutAttemptUseCase
import com.sumberbarokah.posparfumrefill.domain.checkout.ReconcileCheckoutAttemptUseCase
import com.sumberbarokah.posparfumrefill.domain.checkout.SaleTransactionStatus
import com.sumberbarokah.posparfumrefill.domain.checkout.SettledTransactionSummary
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentMethod
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentRecord
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentStatus
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t07.CartLineDisplayUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class T09CheckoutViewModelTest {

    private val now = 1_766_500_000_000L
    private val clock = ClockProvider { now }
    private val tenantId = TenantId("tenant-vm")
    private val cashierId = UserId("cashier-vm")
    private val ownerId = UserId("owner-vm")

    private fun cashierSession() = SessionContext(
        tenantId = tenantId,
        userId = cashierId,
        role = UserRole.CASHIER,
        deviceId = DeviceId("dev-1"),
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION"),
            verifiedAtEpochMillis = now
        ),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.CASHIER),
        isAuthenticated = true
    )

    private fun ownerSession() = SessionContext(
        tenantId = tenantId,
        userId = ownerId,
        role = UserRole.OWNER,
        deviceId = DeviceId("dev-1"),
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION", "CATALOG_MANAGE"),
            verifiedAtEpochMillis = now
        ),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.OWNER),
        isAuthenticated = true
    )

    private fun createViewModel(
        repo: CheckoutRepository,
        session: SessionContext = cashierSession()
    ): T09CheckoutViewModel {
        var seq = 0
        val deps = T09Dependencies(
            checkoutCartUseCase = CheckoutCartUseCase(repo),
            getOpenCheckoutAttemptUseCase = GetOpenCheckoutAttemptUseCase(repo),
            reconcileCheckoutAttemptUseCase = ReconcileCheckoutAttemptUseCase(repo),
            clockProvider = clock
        )
        return T09CheckoutViewModel(deps, session) {
            seq += 1
            "gen-$seq"
        }
    }

    private fun drainMain(
        vm: T09CheckoutViewModel,
        condition: (T09CheckoutUiState) -> Boolean
    ) {
        val looper = Shadows.shadowOf(Looper.getMainLooper())
        val deadline = System.currentTimeMillis() + 5_000L
        while (System.currentTimeMillis() < deadline) {
            looper.idle()
            val state = vm.uiState.value
            if (condition(state)) {
                looper.idle()
                return
            }
            Thread.sleep(10)
        }
        looper.idle()
    }

    @Test
    fun splitPaymentCalculationDoubleSubmitGuardAndSettledCallback() {
        val repo = FakeCheckoutRepository(checkoutDelayMs = 40L)
        val vm = createViewModel(repo)

        vm.openCheckoutDialog(
            cartId = "cart-1",
            grossTotal = Rupiah(100_000L),
            discountTotal = Rupiah(10_000L),
            discountName = "Promo 10%",
            selectedDiscountPolicyId = "disc-1",
            hasFreeWashSelected = true,
            cartLines = listOf(
                CartLineDisplayUi(
                    id = "cl-1",
                    productId = ProductId("p-1"),
                    productName = "Oud",
                    itemType = SaleItemType.REFILL,
                    quantity = 1,
                    unitType = UnitType.ML,
                    unitPrice = Rupiah(3_000L),
                    subtotal = Rupiah(90_000L),
                    actualFillMl = 30,
                    supportsMethanolWash = true,
                    isWashSelected = true,
                    washDisplayLabel = "Cuci botol gratis"
                )
            ),
            catalogOptions = listOf(
                CartCatalogOption(
                    productId = ProductId("p-1"),
                    inventoryItemId = InventoryItemId("inv-1"),
                    productName = "Oud",
                    brand = null,
                    productType = ProductType.FRAGRANCE,
                    unitType = UnitType.ML,
                    sellPrice = Rupiah(3_000L)
                )
            )
        )

        var state = vm.uiState.value
        assertTrue(state.showCheckoutDialog)
        assertEquals(90_000L, state.grandTotal.amount)
        assertEquals(0L, state.remainingPaymentBalance)

        // Split payment: change CASH row 1 to 40_000, add QRIS row 2 auto-filled with 50_000
        val row1Id = state.paymentRows.single().id
        vm.updatePaymentAmount(row1Id, "40000")
        assertEquals(50_000L, vm.uiState.value.remainingPaymentBalance)

        vm.addPaymentRow()
        state = vm.uiState.value
        assertEquals(2, state.paymentRows.size)
        assertEquals(0L, state.remainingPaymentBalance)
        assertEquals("50000", state.paymentRows[1].amountRaw)

        // Double tap submitCheckout fires repository ONLY ONCE with single attempt key
        var settledCallbackCount = 0
        vm.submitCheckout { settledCallbackCount += 1 }
        vm.submitCheckout { settledCallbackCount += 1 }
        drainMain(vm) { !it.isSubmitting && it.lastSettledTransaction != null }

        assertEquals(1, repo.checkoutCalls.size)
        assertEquals(1, settledCallbackCount)
        assertNotNull(vm.uiState.value.lastSettledTransaction)
    }

    @Test
    fun insufficientStockFailureDisplaysErrorAndRotatesAttemptAfterEdit() {
        val repo = FakeCheckoutRepository().apply {
            nextCheckoutResult = DomainResult.Failure(
                code = ErrorCode.INSUFFICIENT_STOCK,
                safeMessage = "Stok bahan campuran tidak mencukupi."
            )
        }
        val vm = createViewModel(repo)
        vm.openCheckoutDialog(
            cartId = "cart-1",
            grossTotal = Rupiah(90_000L),
            discountTotal = Rupiah.ZERO,
            discountName = null,
            selectedDiscountPolicyId = null,
            hasFreeWashSelected = false,
            cartLines = listOf(
                CartLineDisplayUi(
                    id = "cl-1",
                    productId = ProductId("p-1"),
                    productName = "Oud",
                    itemType = SaleItemType.REFILL,
                    quantity = 1,
                    unitType = UnitType.ML,
                    unitPrice = Rupiah(3_000L),
                    subtotal = Rupiah(90_000L),
                    actualFillMl = 30,
                    supportsMethanolWash = true,
                    isWashSelected = false,
                    washDisplayLabel = null
                )
            ),
            catalogOptions = listOf(
                CartCatalogOption(
                    productId = ProductId("p-1"),
                    inventoryItemId = InventoryItemId("inv-1"),
                    productName = "Oud",
                    brand = null,
                    productType = ProductType.FRAGRANCE,
                    unitType = UnitType.ML,
                    sellPrice = Rupiah(3_000L)
                )
            )
        )

        val firstAttempt = vm.uiState.value.activeAttemptId
        vm.submitCheckout()
        drainMain(vm) { !it.isSubmitting && it.errorMessage != null }

        assertEquals("Stok bahan campuran tidak mencukupi.", vm.uiState.value.errorMessage)

        // Editing after failure rotates attempt ID
        vm.updateCustomerName("Ani")
        assertNotEquals(firstAttempt, vm.uiState.value.activeAttemptId)
    }

    @Test
    fun openAttemptReconciliationRecoversOrRollsBackCleanly() {
        val repo = FakeCheckoutRepository().apply {
            openAttempt = CheckoutAttemptSummary(
                id = "att-id",
                tenantId = tenantId,
                cartId = "cart-1",
                idempotencyKey = "idem-1",
                payloadHash = "hash",
                status = CheckoutAttemptStatus.PROCESSING,
                resultTransactionId = null,
                errorCode = null,
                createdAtEpochMillis = 1L,
                updatedAtEpochMillis = 2L
            )
            reconcileOutcome = CheckoutReconciliationOutcome.RolledBackUncommittedAttempt(
                attempt = openAttempt!!.copy(status = CheckoutAttemptStatus.FAILED),
                cartRestoredToActive = true
            )
        }
        val vm = createViewModel(repo)
        vm.refreshOpenAttemptForCart("cart-1")
        drainMain(vm) { it.openAttemptToReconcile != null }
        assertNotNull(vm.uiState.value.openAttemptToReconcile)

        var completed = false
        vm.reconcilePendingAttempt { completed = true }
        drainMain(vm) { !it.isReconciling && it.openAttemptToReconcile == null }
        assertTrue(completed)
        assertNull(vm.uiState.value.openAttemptToReconcile)
    }

    private inner class FakeCheckoutRepository(
        private val checkoutDelayMs: Long = 0L
    ) : CheckoutRepository {
        val checkoutCalls = mutableListOf<CheckoutCartInput>()
        var nextCheckoutResult: DomainResult<SettledTransactionSummary>? = null
        var openAttempt: CheckoutAttemptSummary? = null
        var reconcileOutcome: CheckoutReconciliationOutcome = CheckoutReconciliationOutcome.NothingToReconcile

        override suspend fun checkoutCart(
            session: SessionContext,
            input: CheckoutCartInput
        ): DomainResult<SettledTransactionSummary> {
            if (checkoutDelayMs > 0L) {
                withContext(Dispatchers.Default) { delay(checkoutDelayMs) }
            }
            checkoutCalls += input
            nextCheckoutResult?.let { return it }
            return DomainResult.Success(
                SettledTransactionSummary(
                    transactionId = "tx-1",
                    tenantId = session.tenantId,
                    transactionNumber = "TRX-20261221-000001",
                    cartId = input.cartId,
                    checkoutAttemptId = input.checkoutAttemptId,
                    customerNameSnapshot = input.customerName ?: "Pelanggan Umum",
                    customerContactSnapshot = input.customerContact,
                    cashierUserId = session.userId,
                    cashierNameSnapshot = "Kasir",
                    storeNameSnapshot = "Toko",
                    storeAddressSnapshot = null,
                    storePhoneSnapshot = null,
                    status = SaleTransactionStatus.SETTLED,
                    grossTotal = Rupiah(90_000L),
                    discountTotal = Rupiah.ZERO,
                    grandTotal = Rupiah(90_000L),
                    settledAtEpochMillis = clock.nowEpochMillis(),
                    lines = emptyList(),
                    payments = listOf(
                        PaymentRecord(
                            id = "pay-1",
                            tenantId = session.tenantId,
                            transactionId = "tx-1",
                            method = PaymentMethod.CASH,
                            amount = Rupiah(90_000L),
                            referenceNote = null,
                            status = PaymentStatus.CONFIRMED,
                            recordedBy = session.userId,
                            recordedAtEpochMillis = clock.nowEpochMillis()
                        )
                    ),
                    discountApplication = null,
                    isCostRedacted = session.role != UserRole.OWNER
                )
            )
        }

        override suspend fun getOpenCheckoutAttemptForCart(
            session: SessionContext,
            cartId: String
        ): DomainResult<CheckoutAttemptSummary?> = DomainResult.Success(openAttempt)

        override suspend fun reconcileCheckoutAttempt(
            session: SessionContext,
            checkoutAttemptId: String
        ): DomainResult<CheckoutReconciliationOutcome> = DomainResult.Success(reconcileOutcome)
    }
}
