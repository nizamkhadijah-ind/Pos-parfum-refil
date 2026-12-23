package com.sumberbarokah.posparfumrefill.presentation.t12

import android.os.Looper
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.checkout.SaleLineServiceSummary
import com.sumberbarokah.posparfumrefill.domain.checkout.SaleLineSummary
import com.sumberbarokah.posparfumrefill.domain.checkout.SaleTransactionStatus
import com.sumberbarokah.posparfumrefill.domain.checkout.SettledTransactionSummary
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
import com.sumberbarokah.posparfumrefill.domain.receipt.BluetoothAvailability
import com.sumberbarokah.posparfumrefill.domain.receipt.ExportReceiptPdfUseCase
import com.sumberbarokah.posparfumrefill.domain.receipt.GetReceiptUseCase
import com.sumberbarokah.posparfumrefill.domain.receipt.PairedPrinterDevice
import com.sumberbarokah.posparfumrefill.domain.receipt.PrintReceiptUseCase
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptComponentLine
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptConstants
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptFreeServiceLine
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptItemLine
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptOutputChannel
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptPaperWidth
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptPaymentLine
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptRepository
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptSnapshot
import com.sumberbarokah.posparfumrefill.domain.receipt.ShareReceiptUseCase
import com.sumberbarokah.posparfumrefill.domain.receipt.ThermalPrinterClient
import com.sumberbarokah.posparfumrefill.domain.refund.RefundableLineSummary
import com.sumberbarokah.posparfumrefill.domain.refund.RefundableTransactionDetail
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t09.T09CheckoutDialog
import com.sumberbarokah.posparfumrefill.presentation.t09.T09CheckoutUiState
import com.sumberbarokah.posparfumrefill.presentation.t11.T11HistoryAndDetailScreen
import com.sumberbarokah.posparfumrefill.presentation.t11.T11RefundUiState
import com.sumberbarokah.posparfumrefill.presentation.theme.PosParfumTheme
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class T12ReceiptFlowUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val now = 1_767_200_000_000L
    private val clock = ClockProvider { now }
    private val tenantId = TenantId("tenant-t12-ui")
    private val cashierId = UserId("cashier-t12-ui")

    private fun cashierSession() = SessionContext(
        tenantId = tenantId,
        userId = cashierId,
        role = UserRole.CASHIER,
        deviceId = DeviceId("dev-t12-ui"),
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION", "LOCAL_CATALOG"),
            verifiedAtEpochMillis = now
        ),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.CASHIER),
        isAuthenticated = true
    )

    private fun settledSummary(customerName: String = "Pelanggan Umum") = SettledTransactionSummary(
        transactionId = "tx-ui-1",
        tenantId = tenantId,
        transactionNumber = "TRX-20261223-0001",
        cartId = "cart-1",
        checkoutAttemptId = "att-1",
        customerNameSnapshot = customerName,
        customerContactSnapshot = null,
        cashierUserId = cashierId,
        cashierNameSnapshot = "Kasir Dini",
        storeNameSnapshot = "Toko Barokah UI",
        storeAddressSnapshot = "Jl. Melati No. 5",
        storePhoneSnapshot = "08123456789",
        status = SaleTransactionStatus.SETTLED,
        grossTotal = Rupiah(90_000L),
        discountTotal = Rupiah(0L),
        grandTotal = Rupiah(90_000L),
        settledAtEpochMillis = now,
        lines = listOf(
            SaleLineSummary(
                id = "sl-1",
                transactionId = "tx-ui-1",
                sourceCartLineId = "cl-1",
                lineOrder = 0,
                itemType = SaleItemType.REFILL,
                productId = null,
                itemNameSnapshot = "Oud Royal",
                quantity = 1,
                unitType = UnitType.ML,
                unitPriceSnapshot = Rupiah(3_000L),
                subtotal = Rupiah(90_000L),
                discountAllocated = Rupiah(0L),
                netTotal = Rupiah(90_000L),
                components = emptyList(),
                services = listOf(
                    SaleLineServiceSummary(
                        id = "svc-1",
                        saleLineId = "sl-1",
                        serviceCode = "FREE_METHANOL_WASH",
                        serviceNameSnapshot = "Cuci botol gratis",
                        bottleCount = 1,
                        servicePricePerBottle = Rupiah.ZERO,
                        totalCharge = Rupiah.ZERO,
                        customerDisplayLabel = ReceiptConstants.DEFAULT_FREE_WASH_LABEL,
                        mlPerBottle = null,
                        totalMl = null,
                        costAmount = null
                    )
                )
            )
        ),
        payments = listOf(
            PaymentRecord(
                id = "pay-1",
                tenantId = tenantId,
                transactionId = "tx-ui-1",
                method = PaymentMethod.CASH,
                amount = Rupiah(90_000L),
                referenceNote = null,
                status = PaymentStatus.CONFIRMED,
                recordedBy = cashierId,
                recordedAtEpochMillis = now
            )
        ),
        discountApplication = null,
        isCostRedacted = true
    )

    private fun sampleSnapshot(customerName: String? = "Pelanggan Umum") = ReceiptSnapshot(
        transactionId = "tx-ui-1",
        transactionNumber = "TRX-20261223-0001",
        status = SaleTransactionStatus.SETTLED,
        settledAtEpochMillis = now,
        storeNameSnapshot = "Toko Barokah UI",
        storeAddressSnapshot = "Jl. Melati No. 5",
        storePhoneSnapshot = "08123456789",
        cashierNameSnapshot = "Kasir Dini",
        customerMemberNumberSnapshot = null,
        customerNameSnapshot = customerName,
        customerContactSnapshot = null,
        grossTotal = Rupiah(90_000L),
        discountTotal = Rupiah(0L),
        grandTotal = Rupiah(90_000L),
        discount = null,
        lines = listOf(
            ReceiptItemLine(
                lineOrder = 0,
                itemType = SaleItemType.REFILL,
                itemNameSnapshot = "Oud Royal",
                quantity = 1,
                unitType = UnitType.ML,
                unitPriceSnapshot = Rupiah(3_000L),
                subtotal = Rupiah(90_000L),
                discountAllocated = Rupiah(0L),
                netTotal = Rupiah(90_000L),
                components = listOf(
                    ReceiptComponentLine("Bibit Oud", 50, 15, Rupiah(3_000L), Rupiah(45_000L), 1),
                    ReceiptComponentLine("Alkohol Absol", 50, 15, Rupiah(3_000L), Rupiah(45_000L), 1)
                ),
                services = listOf(
                    ReceiptFreeServiceLine(
                        serviceNameSnapshot = "Cuci botol gratis",
                        customerDisplayLabel = ReceiptConstants.DEFAULT_FREE_WASH_LABEL,
                        bottleCount = 1
                    )
                )
            )
        ),
        payments = listOf(
            ReceiptPaymentLine(PaymentMethod.CASH, Rupiah(90_000L), null, PaymentStatus.CONFIRMED)
        )
    )

    private fun sampleHistoryDetail() = RefundableTransactionDetail(
        transactionId = "tx-ui-1",
        transactionNumber = "TRX-20261223-0001",
        status = SaleTransactionStatus.SETTLED,
        storeNameSnapshot = "Toko Barokah UI",
        storeAddressSnapshot = "Jl. Melati No. 5",
        storePhoneSnapshot = "08123456789",
        cashierNameSnapshot = "Kasir Dini",
        customerMemberNumberSnapshot = null,
        customerNameSnapshot = "Pelanggan Umum",
        customerContactSnapshot = null,
        grossTotal = Rupiah(90_000L),
        discountTotal = Rupiah(0L),
        grandTotal = Rupiah(90_000L),
        totalOriginalPaid = Rupiah(90_000L),
        totalAlreadyRefunded = Rupiah(0L),
        remainingRefundableAmount = Rupiah(90_000L),
        settledAtEpochMillis = now,
        discountPolicyNameSnapshot = null,
        lines = listOf(
            RefundableLineSummary(
                saleLineId = "sl-1",
                lineOrder = 0,
                itemType = SaleItemType.REFILL,
                itemNameSnapshot = "Oud Royal",
                unitType = UnitType.ML,
                originalQuantity = 1,
                unitPriceSnapshot = Rupiah(3_000L),
                subtotalSnapshot = Rupiah(90_000L),
                discountAllocatedSnapshot = Rupiah(0L),
                netTotalSnapshot = Rupiah(90_000L),
                alreadyRefundedQuantity = 0,
                alreadyRefundedDiscount = Rupiah(0L),
                alreadyRefundedAmount = Rupiah(0L),
                alreadyRestockedQuantity = 0,
                remainingRefundableQuantity = 1,
                remainingDiscountSnapshot = Rupiah(0L),
                remainingRefundableAmount = Rupiah(90_000L),
                remainingRestockableQuantity = 0,
                isPhysicalReturnable = false
            )
        ),
        originalPayments = settledSummary().payments,
        refundHistory = emptyList()
    )

    private fun createVm(
        snapshot: ReceiptSnapshot = sampleSnapshot(),
        printer: FakePrinterClient = FakePrinterClient(
            availability = BluetoothAvailability.READY,
            devices = listOf(PairedPrinterDevice("RPP02N", "AA:BB:CC:DD:EE:FF", true, false))
        )
    ): T12ReceiptViewModel {
        val repo = FakeReceiptRepository(snapshot)
        val deps = T12Dependencies(
            getReceiptUseCase = GetReceiptUseCase(repo),
            shareReceiptUseCase = ShareReceiptUseCase(repo),
            exportReceiptPdfUseCase = ExportReceiptPdfUseCase(repo),
            printReceiptUseCase = PrintReceiptUseCase(repo, printer),
            printerClient = printer,
            pdfWriter = { _, _, _, _ -> DomainResult.Success(Unit) },
            clockProvider = clock
        )
        return T12ReceiptViewModel(deps, cashierSession(), ioDispatcher = Dispatchers.Unconfined)
    }

    private fun drainMain() {
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun t09SettledCheckout_hidesWalkInSentinel_andOpenReceiptOpensSameTxWithoutResubmit() {
        val vm = createVm()
        var submitCount = 0
        var openedTxId: String? = null
        val t09State = T09CheckoutUiState(
            session = cashierSession(),
            showCheckoutDialog = true,
            lastSettledTransaction = settledSummary(customerName = "Pelanggan Umum")
        )

        composeRule.setContent {
            PosParfumTheme {
                val t12State by vm.uiState.collectAsState()
                if (!t12State.isDialogOpen) {
                    T09CheckoutDialog(
                        state = t09State,
                        onUpdateCustomerName = {},
                        onUpdateCustomerContact = {},
                        onAddPaymentRow = {},
                        onRemovePaymentRow = {},
                        onUpdatePaymentMethod = { _, _ -> },
                        onUpdatePaymentAmount = { _, _ -> },
                        onUpdatePaymentReferenceNote = { _, _ -> },
                        onFillRemaining = {},
                        onSubmitCheckout = { submitCount++ },
                        onRequestUsageApproval = {},
                        onDismiss = {},
                        onOpenReceipt = { txId ->
                            openedTxId = txId
                            vm.openReceipt(txId, openedFromHistory = false)
                        }
                    )
                } else {
                    T12ReceiptDialog(
                        state = t12State,
                        onSelectPaperWidth = vm::selectPaperWidth,
                        onSelectPrinter = vm::selectPrinter,
                        onRefreshPrinters = vm::refreshPrinters,
                        onRequestBluetoothPermission = {},
                        onShare = vm::requestShareReceipt,
                        onExportPdf = vm::requestPdfExport,
                        onPrint = vm::printReceipt,
                        onDismissBanner = vm::clearBanner,
                        onDismiss = vm::dismissDialog
                    )
                }
            }
        }

        composeRule.onNodeWithTag("t09_settled_trx_number").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("Pelanggan: Pelanggan Umum").fetchSemanticsNodes().size)

        composeRule.onNodeWithTag("t09_open_receipt_button").assertIsDisplayed().performClick()
        drainMain()
        composeRule.waitForIdle()

        assertEquals("tx-ui-1", openedTxId)
        assertEquals(0, submitCount)
        composeRule.onNodeWithTag("t12_receipt_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("t12_copy_badge").assertIsDisplayed()
        composeRule.onNodeWithText(ReceiptConstants.LABEL_ORIGINAL).assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("Pelanggan Umum", substring = true).fetchSemanticsNodes().size)
    }

    @Test
    fun t11History_openReceiptShowsSalinanBadge() {
        val vm = createVm()
        val historyState = T11RefundUiState(
            session = cashierSession(),
            selectedDetail = sampleHistoryDetail()
        )

        composeRule.setContent {
            PosParfumTheme {
                val t12State by vm.uiState.collectAsState()
                T11HistoryAndDetailScreen(
                    state = historyState,
                    isWide = false,
                    onRefresh = {},
                    onSelectTransaction = {},
                    onCloseDetail = {},
                    onOpenRefundDialog = {},
                    onDismissBanner = {},
                    onOpenReceipt = { txId -> vm.openReceipt(txId, openedFromHistory = true) }
                )
                if (t12State.isDialogOpen) {
                    T12ReceiptDialog(
                        state = t12State,
                        onSelectPaperWidth = vm::selectPaperWidth,
                        onSelectPrinter = vm::selectPrinter,
                        onRefreshPrinters = vm::refreshPrinters,
                        onRequestBluetoothPermission = {},
                        onShare = vm::requestShareReceipt,
                        onExportPdf = vm::requestPdfExport,
                        onPrint = vm::printReceipt,
                        onDismissBanner = vm::clearBanner,
                        onDismiss = vm::dismissDialog
                    )
                }
            }
        }

        composeRule.onNodeWithTag("t11_open_receipt_button").performScrollTo().performClick()
        drainMain()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("t12_receipt_dialog").assertIsDisplayed()
        composeRule.onNodeWithText(ReceiptConstants.LABEL_COPY).assertIsDisplayed()
    }

    @Test
    fun t12ReceiptDialog_supportsWidthToggleSharePdfCancelBluetoothStatesAndPrintFailure() {
        val printer = FakePrinterClient(
            availability = BluetoothAvailability.PERMISSION_REQUIRED,
            devices = emptyList()
        )
        val vm = createVm(printer = printer)
        vm.openReceipt("tx-ui-1", openedFromHistory = false)
        drainMain()

        composeRule.setContent {
            PosParfumTheme {
                val state by vm.uiState.collectAsState()
                T12ReceiptDialog(
                    state = state,
                    onSelectPaperWidth = vm::selectPaperWidth,
                    onSelectPrinter = vm::selectPrinter,
                    onRefreshPrinters = vm::refreshPrinters,
                    onRequestBluetoothPermission = { vm.onBluetoothPermissionResult(false) },
                    onShare = vm::requestShareReceipt,
                    onExportPdf = vm::requestPdfExport,
                    onPrint = vm::printReceipt,
                    onDismissBanner = vm::clearBanner,
                    onDismiss = vm::dismissDialog
                )
            }
        }

        // Toggle paper width 80 mm
        composeRule.onNodeWithTag("t12_paper_width_MM_80").performClick()
        assertEquals(ReceiptPaperWidth.MM_80, vm.uiState.value.paperWidth)

        // Share triggers pendingShareText
        composeRule.onNodeWithTag("t12_share_receipt_button").performScrollTo().performClick()
        drainMain()
        assertNotNull(vm.uiState.value.pendingShareText)
        vm.onShareIntentConsumed(true)

        // PDF export cancelled (null URI) preserves ASLI status
        composeRule.onNodeWithTag("t12_export_pdf_button").performScrollTo().performClick()
        assertEquals("Struk_TRX-20261223-0001.pdf", vm.uiState.value.pendingPdfFileName)
        vm.exportPdfToUri(null)
        assertFalse(vm.uiState.value.isCopy)

        // Permission required -> deny shows Settings recovery hint & keeps print disabled
        composeRule.onNodeWithTag("t12_request_bt_permission_button").performScrollTo().performClick()
        drainMain()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t12_banner").performScrollTo().assertIsDisplayed()
        assertTrue(vm.uiState.value.banner?.message?.contains("Pengaturan Aplikasi") == true)
        composeRule.onNodeWithTag("t12_print_bluetooth_button").performScrollTo().assertIsNotEnabled()

        // BLE-only device stays disabled
        printer.availability = BluetoothAvailability.READY
        printer.devices = listOf(PairedPrinterDevice("BLE-Only", "11:22:33:44:55:99", false, true))
        vm.refreshPrinters()
        drainMain()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t12_print_bluetooth_button").performScrollTo().assertIsNotEnabled()

        // Classic SPP printer -> failure shows error banner without flipping to SALINAN
        printer.devices = listOf(PairedPrinterDevice("RPP02N", "AA:BB:CC:DD:EE:FF", true, false))
        printer.shouldFail = true
        vm.refreshPrinters()
        drainMain()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("t12_print_bluetooth_button").performScrollTo().assertIsEnabled().performClick()
        drainMain()
        composeRule.waitForIdle()
        assertFalse(vm.uiState.value.isCopy)
        assertTrue(vm.uiState.value.banner?.message?.contains("terputus") == true)

        // Classic SPP printer -> success prints and flips to SALINAN
        printer.shouldFail = false
        composeRule.onNodeWithTag("t12_print_bluetooth_button").performScrollTo().performClick()
        drainMain()
        composeRule.waitForIdle()
        assertTrue(vm.uiState.value.isCopy)
        composeRule.onNodeWithText(ReceiptConstants.LABEL_COPY).assertIsDisplayed()
    }

    private class FakeReceiptRepository(
        private var snapshot: ReceiptSnapshot
    ) : ReceiptRepository {
        override suspend fun getReceiptSnapshot(session: SessionContext, transactionId: String): DomainResult<ReceiptSnapshot> =
            DomainResult.Success(snapshot)

        override suspend fun recordReceiptOutput(
            session: SessionContext,
            transactionId: String,
            channel: ReceiptOutputChannel,
            isCopy: Boolean,
            detail: String?
        ): DomainResult<Unit> {
            snapshot = when (channel) {
                ReceiptOutputChannel.BLUETOOTH_PRINT -> snapshot.copy(printCount = snapshot.printCount + 1)
                ReceiptOutputChannel.PDF_EXPORT -> snapshot.copy(pdfExportCount = snapshot.pdfExportCount + 1)
                ReceiptOutputChannel.SHARE -> snapshot
            }
            return DomainResult.Success(Unit)
        }
    }

    private class FakePrinterClient(
        var availability: BluetoothAvailability,
        var devices: List<PairedPrinterDevice>,
        var shouldFail: Boolean = false
    ) : ThermalPrinterClient {
        override fun checkAvailability(): BluetoothAvailability = availability
        override fun listPairedPrinters(): DomainResult<List<PairedPrinterDevice>> = DomainResult.Success(devices)
        override suspend fun printReceipt(deviceAddress: String, payload: ByteArray, timeoutMillis: Long): DomainResult<Unit> =
            if (shouldFail) {
                DomainResult.Failure(ErrorCode.PRINTER_UNAVAILABLE, "Koneksi printer terputus.", retryable = true)
            } else {
                DomainResult.Success(Unit)
            }
    }
}
