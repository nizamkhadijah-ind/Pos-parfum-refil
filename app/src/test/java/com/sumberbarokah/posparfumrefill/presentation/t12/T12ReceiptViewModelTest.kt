package com.sumberbarokah.posparfumrefill.presentation.t12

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
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentStatus
import com.sumberbarokah.posparfumrefill.domain.receipt.BluetoothAvailability
import com.sumberbarokah.posparfumrefill.domain.receipt.ExportReceiptPdfUseCase
import com.sumberbarokah.posparfumrefill.domain.receipt.GetReceiptUseCase
import com.sumberbarokah.posparfumrefill.domain.receipt.PairedPrinterDevice
import com.sumberbarokah.posparfumrefill.domain.receipt.PrintReceiptUseCase
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptItemLine
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptOutputChannel
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptPaperWidth
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptPaymentLine
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptRepository
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptSnapshot
import com.sumberbarokah.posparfumrefill.domain.receipt.ShareReceiptUseCase
import com.sumberbarokah.posparfumrefill.domain.receipt.ThermalPrinterClient
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import kotlinx.coroutines.Dispatchers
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
class T12ReceiptViewModelTest {

    private val now = 1_767_200_000_000L
    private val clock = ClockProvider { now }

    private fun cashierSession() = SessionContext(
        tenantId = TenantId("tenant-t12-vm"),
        userId = UserId("cashier-t12-vm"),
        role = UserRole.CASHIER,
        deviceId = DeviceId("dev-t12-vm"),
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION"),
            verifiedAtEpochMillis = now
        ),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.CASHIER),
        isAuthenticated = true
    )

    private fun sampleSnapshot(printCount: Int = 0, pdfCount: Int = 0) = ReceiptSnapshot(
        transactionId = "tx-vm-12",
        transactionNumber = "TRX-20261221-0012",
        status = SaleTransactionStatus.SETTLED,
        settledAtEpochMillis = now,
        storeNameSnapshot = "Toko Parfum VM",
        storeAddressSnapshot = "Jl. Test 1",
        storePhoneSnapshot = "08123",
        cashierNameSnapshot = "Kasir VM",
        customerMemberNumberSnapshot = null,
        customerNameSnapshot = "Pembeli",
        customerContactSnapshot = "0812999",
        grossTotal = Rupiah(20_000L),
        discountTotal = Rupiah(0L),
        grandTotal = Rupiah(20_000L),
        discount = null,
        lines = listOf(
            ReceiptItemLine(
                lineOrder = 0,
                itemType = SaleItemType.BOTTLE,
                itemNameSnapshot = "Botol 30ml",
                quantity = 2,
                unitType = UnitType.UNIT,
                unitPriceSnapshot = Rupiah(10_000L),
                subtotal = Rupiah(20_000L),
                discountAllocated = Rupiah(0L),
                netTotal = Rupiah(20_000L),
                components = emptyList(),
                services = emptyList()
            )
        ),
        payments = listOf(ReceiptPaymentLine(PaymentMethod.CASH, Rupiah(20_000L), null, PaymentStatus.CONFIRMED)),
        printCount = printCount,
        pdfExportCount = pdfCount
    )

    private fun createVm(
        repo: FakeReceiptRepository,
        printer: FakePrinterClient,
        pdfShouldFail: Boolean = false
    ): T12ReceiptViewModel {
        val deps = T12Dependencies(
            getReceiptUseCase = GetReceiptUseCase(repo),
            shareReceiptUseCase = ShareReceiptUseCase(repo),
            exportReceiptPdfUseCase = ExportReceiptPdfUseCase(repo),
            printReceiptUseCase = PrintReceiptUseCase(repo, printer),
            printerClient = printer,
            pdfWriter = { _, _, _, _ ->
                if (pdfShouldFail) {
                    DomainResult.Failure(ErrorCode.STORAGE_FULL, "Penyimpanan penuh.", retryable = true)
                } else {
                    DomainResult.Success(Unit)
                }
            },
            clockProvider = clock
        )
        return T12ReceiptViewModel(deps, cashierSession(), ioDispatcher = Dispatchers.Unconfined)
    }

    private fun drainMain() {
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun openFromHistoryDefaultsToCopy_andOpenFromCheckoutFlipsToCopyAfterPrint() {
        val repo = FakeReceiptRepository(sampleSnapshot())
        val printer = FakePrinterClient(
            availability = BluetoothAvailability.READY,
            devices = listOf(PairedPrinterDevice("BT-58", "11:22:33:44:55:66", true, false))
        )
        val vm = createVm(repo, printer)

        // From checkout (first time) -> ASLI
        vm.openReceipt("tx-vm-12", openedFromHistory = false)
        drainMain()
        assertTrue(vm.uiState.value.isDialogOpen)
        assertFalse(vm.uiState.value.isCopy)
        assertEquals("11:22:33:44:55:66", vm.uiState.value.selectedPrinterAddress)

        // Print succeeds -> flips to SALINAN
        vm.printReceipt()
        drainMain()
        assertTrue(vm.uiState.value.isCopy)
        assertEquals(MessageSeverity.SUCCESS, vm.uiState.value.banner?.severity)
        assertEquals(1, vm.uiState.value.snapshot?.printCount)

        // Open from history -> always SALINAN
        vm.openReceipt("tx-vm-12", openedFromHistory = true)
        drainMain()
        assertTrue(vm.uiState.value.isCopy)
        assertTrue(vm.uiState.value.previewLines.first().text.contains("SALINAN"))
    }

    @Test
    fun bluetoothPermissionRequired_andBleOnlyDeviceHandledGracefully() {
        val repo = FakeReceiptRepository(sampleSnapshot())
        val printer = FakePrinterClient(
            availability = BluetoothAvailability.PERMISSION_REQUIRED,
            devices = emptyList()
        )
        val vm = createVm(repo, printer)
        vm.openReceipt("tx-vm-12", openedFromHistory = false)
        drainMain()

        assertEquals(BluetoothAvailability.PERMISSION_REQUIRED, vm.uiState.value.bluetoothAvailability)
        vm.printReceipt()
        drainMain()
        assertEquals(MessageSeverity.WARNING, vm.uiState.value.banner?.severity)

        // Permission granted with only a BLE-only device
        printer.availability = BluetoothAvailability.READY
        printer.devices = listOf(PairedPrinterDevice("BLE-Printer", "AA:BB:CC:00:00:01", false, true))
        vm.onBluetoothPermissionResult(granted = true)
        drainMain()
        assertTrue(vm.uiState.value.pairedPrinters.first().isBleOnly)

        // Sharing failure shows warning banner without closing dialog or altering tx
        vm.requestShareReceipt()
        drainMain()
        assertNotNull(vm.uiState.value.pendingShareText)
        vm.onShareIntentConsumed(launchedSuccessfully = false)
        assertNull(vm.uiState.value.pendingShareText)
        assertEquals(MessageSeverity.WARNING, vm.uiState.value.banner?.severity)
        assertTrue(vm.uiState.value.isDialogOpen)
    }

    @Test
    fun pdfExportFailureKeepsDialogOpen_andSuccessFlipsToCopy() {
        val repo = FakeReceiptRepository(sampleSnapshot())
        val printer = FakePrinterClient(BluetoothAvailability.NO_PAIRED_DEVICES, emptyList())
        val failVm = createVm(repo, printer, pdfShouldFail = true)
        failVm.openReceipt("tx-vm-12", openedFromHistory = false)
        drainMain()

        failVm.requestPdfExport()
        assertEquals("Struk_TRX-20261221-0012.pdf", failVm.uiState.value.pendingPdfFileName)
        failVm.exportPdfToUri("content://test/struk.pdf")
        drainMain()
        assertEquals(MessageSeverity.ERROR, failVm.uiState.value.banner?.severity)
        assertFalse(failVm.uiState.value.isCopy)
        assertTrue(failVm.uiState.value.isDialogOpen)

        val okVm = createVm(repo, printer, pdfShouldFail = false)
        okVm.openReceipt("tx-vm-12", openedFromHistory = false)
        drainMain()
        okVm.selectPaperWidth(ReceiptPaperWidth.MM_80)
        assertEquals(ReceiptPaperWidth.MM_80, okVm.uiState.value.paperWidth)
        okVm.exportPdfToUri("content://test/struk-ok.pdf")
        drainMain()
        assertEquals(MessageSeverity.SUCCESS, okVm.uiState.value.banner?.severity)
        assertTrue(okVm.uiState.value.isCopy)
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
        var devices: List<PairedPrinterDevice>
    ) : ThermalPrinterClient {
        override fun checkAvailability(): BluetoothAvailability = availability
        override fun listPairedPrinters(): DomainResult<List<PairedPrinterDevice>> = DomainResult.Success(devices)
        override suspend fun printReceipt(deviceAddress: String, payload: ByteArray, timeoutMillis: Long): DomainResult<Unit> =
            DomainResult.Success(Unit)
    }
}
