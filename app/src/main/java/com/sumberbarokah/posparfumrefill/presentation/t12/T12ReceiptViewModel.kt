package com.sumberbarokah.posparfumrefill.presentation.t12

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sumberbarokah.posparfumrefill.domain.receipt.BluetoothAvailability
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptConstants
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptFormatter
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptPaperWidth
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class T12ReceiptViewModel(
    private val deps: T12Dependencies,
    private val session: SessionContext,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {

    private val _uiState = MutableStateFlow(T12ReceiptUiState(session = session))
    val uiState: StateFlow<T12ReceiptUiState> = _uiState.asStateFlow()

    fun openReceipt(transactionId: String, openedFromHistory: Boolean) {
        _uiState.update {
            it.copy(
                isDialogOpen = true,
                openedFromHistory = openedFromHistory,
                transactionId = transactionId,
                isLoading = true,
                isBusy = false,
                isPrinting = false,
                isExportingPdf = false,
                isSharing = false,
                snapshot = null,
                isCopy = openedFromHistory,
                banner = null,
                pendingShareText = null,
                pendingPdfFileName = null
            )
        }
        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                deps.getReceiptUseCase.execute(session, transactionId)
            }
            when (result) {
                is DomainResult.Success -> {
                    val snap = result.data
                    val isCopy = openedFromHistory || snap.printCount > 0 || snap.pdfExportCount > 0
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            snapshot = snap,
                            isCopy = isCopy
                        )
                    }
                    refreshPrinters()
                }
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            banner = T12Banner(result.safeMessage, MessageSeverity.ERROR)
                        )
                    }
                }
            }
        }
    }

    fun dismissDialog() {
        val current = _uiState.value
        if (current.isPrinting || current.isExportingPdf) return
        _uiState.update {
            it.copy(
                isDialogOpen = false,
                banner = null,
                pendingShareText = null,
                pendingPdfFileName = null
            )
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(banner = null) }
    }

    fun selectPaperWidth(width: ReceiptPaperWidth) {
        _uiState.update { it.copy(paperWidth = width) }
    }

    fun selectPrinter(deviceAddress: String) {
        _uiState.update { it.copy(selectedPrinterAddress = deviceAddress, banner = null) }
    }

    fun refreshPrinters() {
        val availability = deps.printerClient.checkAvailability()
        if (availability != BluetoothAvailability.READY) {
            _uiState.update {
                it.copy(
                    bluetoothAvailability = availability,
                    pairedPrinters = emptyList(),
                    selectedPrinterAddress = null
                )
            }
            return
        }
        when (val listRes = deps.printerClient.listPairedPrinters()) {
            is DomainResult.Success -> {
                val devices = listRes.data
                val prevAddress = _uiState.value.selectedPrinterAddress
                val nextSelected = when {
                    prevAddress != null && devices.any { it.address.equals(prevAddress, ignoreCase = true) } -> prevAddress
                    else -> devices.firstOrNull { it.isClassicSppSupported && !it.isBleOnly }?.address
                        ?: devices.firstOrNull()?.address
                }
                _uiState.update {
                    it.copy(
                        bluetoothAvailability = if (devices.isEmpty()) BluetoothAvailability.NO_PAIRED_DEVICES else BluetoothAvailability.READY,
                        pairedPrinters = devices,
                        selectedPrinterAddress = nextSelected
                    )
                }
            }
            is DomainResult.Failure -> {
                _uiState.update {
                    it.copy(
                        bluetoothAvailability = availability,
                        pairedPrinters = emptyList(),
                        selectedPrinterAddress = null,
                        banner = T12Banner(listRes.safeMessage, MessageSeverity.WARNING)
                    )
                }
            }
        }
    }

    fun onBluetoothPermissionResult(granted: Boolean) {
        if (granted) {
            refreshPrinters()
            _uiState.update {
                it.copy(
                    banner = T12Banner(
                        "Izin Bluetooth diberikan. Daftar printer yang dipasangkan telah dimuat ulang.",
                        MessageSeverity.SUCCESS
                    )
                )
            }
        } else {
            refreshPrinters()
            _uiState.update {
                it.copy(
                    banner = T12Banner(
                        "Izin Bluetooth ditolak. Jika dialog izin tidak muncul kembali, aktifkan izin Perangkat di Sekitar/Bluetooth melalui Pengaturan Aplikasi. Transaksi tetap tersimpan aman dan struk tetap dapat dibagikan atau diekspor ke PDF.",
                        MessageSeverity.WARNING
                    )
                )
            }
        }
    }

    fun requestShareReceipt() {
        val current = _uiState.value
        val txId = current.transactionId ?: return
        if (current.isBusy || current.snapshot == null) return
        _uiState.update { it.copy(isBusy = true, isSharing = true, banner = null) }
        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                deps.shareReceiptUseCase.execute(
                    session = session,
                    transactionId = txId,
                    forceCopy = current.isCopy
                )
            }
            when (result) {
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            isSharing = false,
                            snapshot = result.data.first,
                            pendingShareText = result.data.second
                        )
                    }
                }
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            isSharing = false,
                            banner = T12Banner(
                                "${result.safeMessage} Transaksi tetap tersimpan aman.",
                                MessageSeverity.ERROR
                            )
                        )
                    }
                }
            }
        }
    }

    fun onShareIntentConsumed(launchedSuccessfully: Boolean) {
        _uiState.update {
            it.copy(
                pendingShareText = null,
                banner = if (launchedSuccessfully) {
                    null
                } else {
                    T12Banner(
                        "Tidak ada aplikasi berbagi yang tersedia atau berbagi gagal. Transaksi tetap tersimpan aman.",
                        MessageSeverity.WARNING
                    )
                }
            )
        }
    }

    fun requestPdfExport() {
        val current = _uiState.value
        val snap = current.snapshot ?: return
        if (current.isBusy) return
        val suggested = ReceiptFormatter.suggestedPdfFileName(snap, isCopy = current.isCopy)
        _uiState.update { it.copy(pendingPdfFileName = suggested, banner = null) }
    }

    fun onPdfLauncherConsumed() {
        _uiState.update { it.copy(pendingPdfFileName = null) }
    }

    fun exportPdfToUri(uriString: String?) {
        val current = _uiState.value
        val txId = current.transactionId ?: return
        if (uriString.isNullOrBlank()) {
            _uiState.update { it.copy(pendingPdfFileName = null) }
            return
        }
        val paperWidth = current.paperWidth
        val forceCopy = current.isCopy
        _uiState.update {
            it.copy(
                pendingPdfFileName = null,
                isBusy = true,
                isExportingPdf = true,
                banner = null
            )
        }
        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                deps.exportReceiptPdfUseCase.execute(
                    session = session,
                    transactionId = txId,
                    forceCopy = forceCopy,
                    writer = { snap, copyFlag ->
                        deps.pdfWriter(uriString, snap, copyFlag, paperWidth)
                    }
                )
            }
            when (result) {
                is DomainResult.Success -> {
                    val (updatedSnapshot, exportedAsCopy) = result.data
                    val label = if (exportedAsCopy) ReceiptConstants.LABEL_COPY else ReceiptConstants.LABEL_ORIGINAL
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            isExportingPdf = false,
                            snapshot = updatedSnapshot,
                            isCopy = true,
                            banner = T12Banner(
                                "Struk PDF ($label) berhasil disimpan.",
                                MessageSeverity.SUCCESS
                            )
                        )
                    }
                }
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            isExportingPdf = false,
                            banner = T12Banner(result.safeMessage, MessageSeverity.ERROR)
                        )
                    }
                }
            }
        }
    }

    fun printReceipt() {
        val current = _uiState.value
        val txId = current.transactionId ?: return
        if (current.isBusy || current.snapshot == null) return

        val availability = deps.printerClient.checkAvailability()
        if (availability != BluetoothAvailability.READY) {
            val message = when (availability) {
                BluetoothAvailability.UNSUPPORTED -> "Perangkat ini tidak mendukung Bluetooth Classic SPP."
                BluetoothAvailability.DISABLED -> "Bluetooth sedang nonaktif. Aktifkan Bluetooth terlebih dahulu."
                BluetoothAvailability.PERMISSION_REQUIRED -> "Izin Bluetooth diperlukan sebelum mencetak ke printer thermal."
                BluetoothAvailability.NO_PAIRED_DEVICES -> "Belum ada printer yang dipasangkan. Pasangkan printer di Pengaturan Bluetooth Android."
                BluetoothAvailability.READY -> ""
            }
            _uiState.update {
                it.copy(
                    bluetoothAvailability = availability,
                    banner = T12Banner(message, MessageSeverity.WARNING)
                )
            }
            return
        }

        val targetAddress = current.selectedPrinterAddress
        if (targetAddress.isNullOrBlank()) {
            _uiState.update {
                it.copy(
                    banner = T12Banner(
                        "Pilih printer Bluetooth yang sudah dipasangkan terlebih dahulu.",
                        MessageSeverity.WARNING
                    )
                )
            }
            return
        }

        val forceCopy = current.isCopy
        val paperWidth = current.paperWidth
        _uiState.update {
            it.copy(
                isBusy = true,
                isPrinting = true,
                banner = null
            )
        }
        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                deps.printReceiptUseCase.execute(
                    session = session,
                    transactionId = txId,
                    deviceAddress = targetAddress,
                    paperWidth = paperWidth,
                    forceCopy = forceCopy
                )
            }
            when (result) {
                is DomainResult.Success -> {
                    val (updatedSnapshot, printedAsCopy) = result.data
                    val label = if (printedAsCopy) ReceiptConstants.LABEL_COPY else ReceiptConstants.LABEL_ORIGINAL
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            isPrinting = false,
                            snapshot = updatedSnapshot,
                            isCopy = true,
                            banner = T12Banner(
                                "Struk ($label) berhasil dikirim ke printer thermal ${paperWidth.label}.",
                                MessageSeverity.SUCCESS
                            )
                        )
                    }
                }
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            isPrinting = false,
                            banner = T12Banner(result.safeMessage, MessageSeverity.ERROR)
                        )
                    }
                }
            }
        }
    }

    class Factory(
        private val deps: T12Dependencies,
        private val session: SessionContext
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return T12ReceiptViewModel(deps = deps, session = session) as T
        }
    }
}
