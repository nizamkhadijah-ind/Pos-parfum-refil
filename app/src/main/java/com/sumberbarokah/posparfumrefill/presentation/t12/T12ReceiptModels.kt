package com.sumberbarokah.posparfumrefill.presentation.t12

import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.receipt.BluetoothAvailability
import com.sumberbarokah.posparfumrefill.domain.receipt.ExportReceiptPdfUseCase
import com.sumberbarokah.posparfumrefill.domain.receipt.GetReceiptUseCase
import com.sumberbarokah.posparfumrefill.domain.receipt.PairedPrinterDevice
import com.sumberbarokah.posparfumrefill.domain.receipt.PrintReceiptUseCase
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptFormatter
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptPaperWidth
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptSnapshot
import com.sumberbarokah.posparfumrefill.domain.receipt.ShareReceiptUseCase
import com.sumberbarokah.posparfumrefill.domain.receipt.ThermalLine
import com.sumberbarokah.posparfumrefill.domain.receipt.ThermalPrinterClient
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity

data class T12Dependencies(
    val getReceiptUseCase: GetReceiptUseCase,
    val shareReceiptUseCase: ShareReceiptUseCase,
    val exportReceiptPdfUseCase: ExportReceiptPdfUseCase,
    val printReceiptUseCase: PrintReceiptUseCase,
    val printerClient: ThermalPrinterClient,
    val pdfWriter: suspend (
        uriString: String,
        snapshot: ReceiptSnapshot,
        isCopy: Boolean,
        paperWidth: ReceiptPaperWidth
    ) -> DomainResult<Unit>,
    val clockProvider: ClockProvider
)

data class T12Banner(
    val message: String,
    val severity: MessageSeverity
)

data class T12ReceiptUiState(
    val session: SessionContext,
    val isDialogOpen: Boolean = false,
    val openedFromHistory: Boolean = false,
    val transactionId: String? = null,
    val isLoading: Boolean = false,
    val isBusy: Boolean = false,
    val isPrinting: Boolean = false,
    val isExportingPdf: Boolean = false,
    val isSharing: Boolean = false,
    val snapshot: ReceiptSnapshot? = null,
    val isCopy: Boolean = false,
    val paperWidth: ReceiptPaperWidth = ReceiptPaperWidth.MM_58,
    val bluetoothAvailability: BluetoothAvailability = BluetoothAvailability.UNSUPPORTED,
    val pairedPrinters: List<PairedPrinterDevice> = emptyList(),
    val selectedPrinterAddress: String? = null,
    val banner: T12Banner? = null,
    val pendingShareText: String? = null,
    val pendingPdfFileName: String? = null
) {
    val previewLines: List<ThermalLine>
        get() = snapshot?.let {
            ReceiptFormatter.buildThermalLines(
                snapshot = it,
                paperWidth = paperWidth,
                isCopy = isCopy
            )
        }.orEmpty()

    val selectedPrinter: PairedPrinterDevice?
        get() = selectedPrinterAddress?.let { addr ->
            pairedPrinters.firstOrNull { it.address.equals(addr, ignoreCase = true) }
        }
}
