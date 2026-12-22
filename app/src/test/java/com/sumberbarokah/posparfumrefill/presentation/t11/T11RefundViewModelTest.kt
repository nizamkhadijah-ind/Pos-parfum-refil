package com.sumberbarokah.posparfumrefill.presentation.t11

import android.os.Looper
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.checkout.SaleTransactionStatus
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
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
import com.sumberbarokah.posparfumrefill.domain.refund.CreateRefundInput
import com.sumberbarokah.posparfumrefill.domain.refund.CreateRefundUseCase
import com.sumberbarokah.posparfumrefill.domain.refund.GetRefundableTransactionDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.refund.ListOpenCashSessionsForRefundUseCase
import com.sumberbarokah.posparfumrefill.domain.refund.ListSaleTransactionsUseCase
import com.sumberbarokah.posparfumrefill.domain.refund.OpenCashSessionOption
import com.sumberbarokah.posparfumrefill.domain.refund.RefundLineRecord
import com.sumberbarokah.posparfumrefill.domain.refund.RefundMode
import com.sumberbarokah.posparfumrefill.domain.refund.RefundPaymentRecord
import com.sumberbarokah.posparfumrefill.domain.refund.RefundRecord
import com.sumberbarokah.posparfumrefill.domain.refund.RefundRepository
import com.sumberbarokah.posparfumrefill.domain.refund.RefundStatus
import com.sumberbarokah.posparfumrefill.domain.refund.RefundableLineSummary
import com.sumberbarokah.posparfumrefill.domain.refund.RefundableTransactionDetail
import com.sumberbarokah.posparfumrefill.domain.refund.SaleTransactionListItem
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class T11RefundViewModelTest {

    private val now = 1_767_100_000_000L
    private val clock = ClockProvider { now }
    private val tenantId = TenantId("tenant-t11-vm")
    private val ownerId = UserId("owner-t11-vm")
    private val cashierId = UserId("cashier-t11-vm")

    private fun ownerSession() = SessionContext(
        tenantId = tenantId,
        userId = ownerId,
        role = UserRole.OWNER,
        deviceId = DeviceId("dev-vm"),
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION"),
            verifiedAtEpochMillis = now
        ),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.OWNER),
        isAuthenticated = true
    )

    private fun cashierSession() = SessionContext(
        tenantId = tenantId,
        userId = cashierId,
        role = UserRole.CASHIER,
        deviceId = DeviceId("dev-vm"),
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION"),
            verifiedAtEpochMillis = now
        ),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.CASHIER),
        isAuthenticated = true
    )

    private fun sampleDetail() = RefundableTransactionDetail(
        transactionId = "tx-vm-1",
        transactionNumber = "TRX-20261221-0001",
        status = SaleTransactionStatus.SETTLED,
        storeNameSnapshot = "Toko Parfum",
        storeAddressSnapshot = "Jl. Mawar",
        storePhoneSnapshot = "08123",
        cashierNameSnapshot = "Kasir Siti",
        customerMemberNumberSnapshot = null,
        customerNameSnapshot = null,
        customerContactSnapshot = null,
        grossTotal = Rupiah(65_000L),
        discountTotal = Rupiah(0L),
        grandTotal = Rupiah(65_000L),
        totalOriginalPaid = Rupiah(65_000L),
        totalAlreadyRefunded = Rupiah(0L),
        remainingRefundableAmount = Rupiah(65_000L),
        settledAtEpochMillis = now,
        discountPolicyNameSnapshot = null,
        lines = listOf(
            RefundableLineSummary(
                saleLineId = "ln-bot",
                lineOrder = 0,
                itemType = SaleItemType.BOTTLE,
                itemNameSnapshot = "Botol Kaca 30ml",
                unitType = UnitType.UNIT,
                originalQuantity = 2,
                unitPriceSnapshot = Rupiah(10_000L),
                subtotalSnapshot = Rupiah(20_000L),
                discountAllocatedSnapshot = Rupiah(0L),
                netTotalSnapshot = Rupiah(20_000L),
                alreadyRefundedQuantity = 0,
                alreadyRefundedDiscount = Rupiah.ZERO,
                alreadyRefundedAmount = Rupiah.ZERO,
                alreadyRestockedQuantity = 0,
                remainingRefundableQuantity = 2,
                remainingDiscountSnapshot = Rupiah.ZERO,
                remainingRefundableAmount = Rupiah(20_000L),
                remainingRestockableQuantity = 2,
                isPhysicalReturnable = true
            ),
            RefundableLineSummary(
                saleLineId = "ln-refill",
                lineOrder = 1,
                itemType = SaleItemType.REFILL,
                itemNameSnapshot = "Oud Royal 30ml",
                unitType = UnitType.UNIT,
                originalQuantity = 1,
                unitPriceSnapshot = Rupiah(45_000L),
                subtotalSnapshot = Rupiah(45_000L),
                discountAllocatedSnapshot = Rupiah(0L),
                netTotalSnapshot = Rupiah(45_000L),
                alreadyRefundedQuantity = 0,
                alreadyRefundedDiscount = Rupiah.ZERO,
                alreadyRefundedAmount = Rupiah.ZERO,
                alreadyRestockedQuantity = 0,
                remainingRefundableQuantity = 1,
                remainingDiscountSnapshot = Rupiah.ZERO,
                remainingRefundableAmount = Rupiah(45_000L),
                remainingRestockableQuantity = 0,
                isPhysicalReturnable = false
            )
        ),
        originalPayments = listOf(
            PaymentRecord(
                id = "p-1",
                tenantId = tenantId,
                transactionId = "tx-vm-1",
                method = PaymentMethod.CASH,
                amount = Rupiah(65_000L),
                referenceNote = null,
                status = PaymentStatus.CONFIRMED,
                recordedBy = cashierId,
                recordedAtEpochMillis = now
            )
        ),
        refundHistory = emptyList()
    )

    private class FakeRefundRepository(
        private val detail: RefundableTransactionDetail,
        private val openSessions: List<OpenCashSessionOption>,
        var createResult: DomainResult<RefundRecord>? = null
    ) : RefundRepository {
        var lastCreateInput: CreateRefundInput? = null
        var createCalls: Int = 0

        override suspend fun listSaleTransactions(session: SessionContext, limit: Int): DomainResult<List<SaleTransactionListItem>> =
            DomainResult.Success(
                listOf(
                    SaleTransactionListItem(
                        transactionId = detail.transactionId,
                        transactionNumber = detail.transactionNumber,
                        status = detail.status,
                        cashierNameSnapshot = detail.cashierNameSnapshot,
                        customerNameSnapshot = null,
                        grossTotal = detail.grossTotal,
                        discountTotal = detail.discountTotal,
                        grandTotal = detail.grandTotal,
                        totalRefunded = detail.totalAlreadyRefunded,
                        remainingRefundableAmount = detail.remainingRefundableAmount,
                        settledAtEpochMillis = detail.settledAtEpochMillis,
                        itemCount = 3,
                        paymentMethods = listOf(PaymentMethod.CASH)
                    )
                )
            )

        override suspend fun getRefundableTransactionDetail(session: SessionContext, transactionId: String): DomainResult<RefundableTransactionDetail> =
            DomainResult.Success(detail)

        override suspend fun listOpenCashSessionsForRefund(session: SessionContext): DomainResult<List<OpenCashSessionOption>> =
            DomainResult.Success(openSessions)

        override suspend fun createRefund(session: SessionContext, input: CreateRefundInput): DomainResult<RefundRecord> {
            createCalls++
            lastCreateInput = input
            return createResult ?: DomainResult.Success(
                RefundRecord(
                    id = "rfd-vm-1",
                    tenantId = session.tenantId,
                    transactionId = input.transactionId,
                    transactionNumber = detail.transactionNumber,
                    refundNumber = "RFD-20261221-0001",
                    totalAmount = Rupiah(input.payments.sumOf { it.amount.amount }),
                    reason = input.reason,
                    requestedBy = session.userId,
                    requestedByName = "Owner",
                    approvedBy = session.userId,
                    approvedByName = "Owner",
                    refundedAtEpochMillis = 1_767_100_000_000L,
                    status = RefundStatus.COMPLETED,
                    idempotencyKey = input.idempotencyKey,
                    lines = listOf(
                        RefundLineRecord("rl-1", "rfd-vm-1", "ln-bot", "Botol Kaca 30ml", SaleItemType.BOTTLE, 1, Rupiah.ZERO, Rupiah(10_000L), 1, true)
                    ),
                    payments = input.payments.mapIndexed { idx, p ->
                        RefundPaymentRecord("rp-$idx", "rfd-vm-1", p.method, p.amount, p.referenceNote, 1_767_100_000_000L)
                    },
                    updatedTransactionStatus = SaleTransactionStatus.PARTIALLY_REFUNDED
                )
            )
        }
    }

    private fun makeVm(repo: RefundRepository, session: SessionContext = ownerSession()): T11RefundViewModel {
        val deps = T11Dependencies(
            listSaleTransactionsUseCase = ListSaleTransactionsUseCase(repo),
            getRefundableTransactionDetailUseCase = GetRefundableTransactionDetailUseCase(repo),
            listOpenCashSessionsForRefundUseCase = ListOpenCashSessionsForRefundUseCase(repo),
            createRefundUseCase = CreateRefundUseCase(repo),
            clockProvider = clock
        )
        return T11RefundViewModel(deps, session, ioDispatcher = Dispatchers.Unconfined)
    }

    private fun drainMain() {
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun cashierCannotOpenRefundDialog() = runBlocking {
        val repo = FakeRefundRepository(sampleDetail(), emptyList())
        val vm = makeVm(repo, cashierSession())
        drainMain()
        vm.openTransactionDetail("tx-vm-1")
        drainMain()
        assertFalse(vm.uiState.value.canCreateRefund)
        vm.openRefundDialog()
        drainMain()
        assertNull(vm.uiState.value.refundForm)
        assertNotNull(vm.uiState.value.banner)
    }

    @Test
    fun ownerPartialRefundFlow_requiresReasonAndCashSession_andBlocksRefillRestock() = runBlocking {
        val openCs = OpenCashSessionOption("cs-open-1", cashierId, "Kasir Siti", now, Rupiah(100_000L))
        val repo = FakeRefundRepository(sampleDetail(), listOf(openCs))
        val vm = makeVm(repo, ownerSession())
        drainMain()
        vm.openTransactionDetail("tx-vm-1")
        drainMain()
        vm.openRefundDialog()
        drainMain()

        val initialForm = vm.uiState.value.refundForm!!
        assertEquals(RefundMode.FULL, initialForm.mode)
        assertEquals(65_000L, initialForm.computedTotalRefund)
        assertEquals("cs-open-1", initialForm.selectedCashSessionId)

        // Toggle restock on REFILL must be ignored
        vm.toggleLineRestock("ln-refill", true)
        assertFalse(vm.uiState.value.refundForm!!.lines.first { it.saleLineId == "ln-refill" }.restockApproved)

        // Switch to PARTIAL, unselect refill, keep 1 bottle with restock
        vm.selectRefundMode(RefundMode.PARTIAL)
        vm.toggleLineSelected("ln-refill", false)
        vm.updateLineQuantity("ln-bot", 1)
        vm.toggleLineRestock("ln-bot", true)

        val partialForm = vm.uiState.value.refundForm!!
        assertEquals(10_000L, partialForm.computedTotalRefund)
        assertEquals("10000", partialForm.payments.single().amountRaw)

        // Blank reason blocks confirmation step
        vm.proceedToConfirmation()
        assertFalse(vm.uiState.value.refundForm!!.showConfirmationStep)
        assertNotNull(vm.uiState.value.refundForm!!.validationError)

        // Fill reason -> confirmation -> submit
        vm.updateReason("Botol dikembalikan utuh")
        vm.proceedToConfirmation()
        assertTrue(vm.uiState.value.refundForm!!.showConfirmationStep)

        var completedCalled = false
        vm.submitRefund { completedCalled = true }
        drainMain()

        assertTrue(completedCalled)
        assertEquals(1, repo.createCalls)
        assertEquals(RefundMode.PARTIAL, repo.lastCreateInput?.mode)
        assertEquals("cs-open-1", repo.lastCreateInput?.cashSessionId)
        assertTrue(repo.lastCreateInput?.lines?.single()?.restockApproved == true)
        assertNull(vm.uiState.value.refundForm)
        assertNotNull(vm.uiState.value.lastCompletedRefund)
    }

    @Test
    fun missingOpenCashSessionBlocksCashRefund_andServerErrorKeepsFormOpen() = runBlocking {
        val repo = FakeRefundRepository(sampleDetail(), emptyList())
        val vm = makeVm(repo, ownerSession())
        drainMain()
        vm.openTransactionDetail("tx-vm-1")
        drainMain()
        vm.openRefundDialog()
        drainMain()

        vm.updateReason("Coba tunai tanpa sesi")
        vm.proceedToConfirmation()
        assertFalse(vm.uiState.value.refundForm!!.showConfirmationStep)
        assertTrue(vm.uiState.value.refundForm!!.validationError!!.contains("OPEN"))

        // Switch payment to TRANSFER -> allowed to proceed
        val payRowId = vm.uiState.value.refundForm!!.payments.single().rowId
        vm.updatePaymentMethod(payRowId, PaymentMethod.TRANSFER)
        vm.proceedToConfirmation()
        assertTrue(vm.uiState.value.refundForm!!.showConfirmationStep)

        // Server failure returns user to form with clear error
        repo.createResult = DomainResult.Failure(ErrorCode.VALIDATION_ERROR, "Ditolak server lokal")
        vm.submitRefund()
        drainMain()
        assertNotNull(vm.uiState.value.refundForm)
        assertFalse(vm.uiState.value.refundForm!!.showConfirmationStep)
        assertEquals("Ditolak server lokal", vm.uiState.value.refundForm!!.validationError)
    }
}
