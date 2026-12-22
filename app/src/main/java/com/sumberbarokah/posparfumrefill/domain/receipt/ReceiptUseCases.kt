package com.sumberbarokah.posparfumrefill.domain.receipt

import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

class GetReceiptUseCase(
    private val repository: ReceiptRepository
) {
    suspend fun execute(
        session: SessionContext,
        transactionId: String
    ): DomainResult<ReceiptSnapshot> {
        val auth = session.requireAuthenticated()
        if (auth is DomainResult.Failure) return auth
        val perm = session.requirePermission("VIEW_TRANSACTION_HISTORY")
        if (perm is DomainResult.Failure) return perm
        if (transactionId.isBlank()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "ID transaksi wajib diisi untuk membuka struk."
            )
        }
        return repository.getReceiptSnapshot(session, transactionId.trim())
    }
}

class ShareReceiptUseCase(
    private val repository: ReceiptRepository
) {
    suspend fun execute(
        session: SessionContext,
        transactionId: String,
        forceCopy: Boolean = false
    ): DomainResult<Pair<ReceiptSnapshot, String>> {
        val auth = session.requireAuthenticated()
        if (auth is DomainResult.Failure) return auth
        val permView = session.requirePermission("VIEW_TRANSACTION_HISTORY")
        if (permView is DomainResult.Failure) return permView
        val snapRes = repository.getReceiptSnapshot(session, transactionId.trim())
        if (snapRes is DomainResult.Failure) return snapRes
        val snapshot = (snapRes as DomainResult.Success).data
        val isCopy = forceCopy || snapshot.printCount > 0 || snapshot.pdfExportCount > 0
        if (isCopy) {
            val permReprint = session.requirePermission("REPRINT_RECEIPT")
            if (permReprint is DomainResult.Failure) return permReprint
        }
        val text = ReceiptFormatter.buildShareText(snapshot, isCopy = isCopy)
        repository.recordReceiptOutput(
            session = session,
            transactionId = snapshot.transactionId,
            channel = ReceiptOutputChannel.SHARE,
            isCopy = isCopy,
            detail = "sharesheet"
        )
        return DomainResult.Success(snapshot to text)
    }
}

class ExportReceiptPdfUseCase(
    private val repository: ReceiptRepository
) {
    suspend fun execute(
        session: SessionContext,
        transactionId: String,
        forceCopy: Boolean,
        writer: suspend (snapshot: ReceiptSnapshot, isCopy: Boolean) -> DomainResult<Unit>
    ): DomainResult<Pair<ReceiptSnapshot, Boolean>> {
        val auth = session.requireAuthenticated()
        if (auth is DomainResult.Failure) return auth
        val permView = session.requirePermission("VIEW_TRANSACTION_HISTORY")
        if (permView is DomainResult.Failure) return permView
        val snapRes = repository.getReceiptSnapshot(session, transactionId.trim())
        if (snapRes is DomainResult.Failure) return snapRes
        val snapshot = (snapRes as DomainResult.Success).data
        val isCopy = forceCopy || snapshot.pdfExportCount > 0
        if (isCopy) {
            val permReprint = session.requirePermission("REPRINT_RECEIPT")
            if (permReprint is DomainResult.Failure) return permReprint
        }
        val writeRes = writer(snapshot, isCopy)
        if (writeRes is DomainResult.Failure) return writeRes
        repository.recordReceiptOutput(
            session = session,
            transactionId = snapshot.transactionId,
            channel = ReceiptOutputChannel.PDF_EXPORT,
            isCopy = isCopy,
            detail = "saf_pdf"
        )
        val refreshed = snapshot.copy(pdfExportCount = snapshot.pdfExportCount + 1)
        return DomainResult.Success(refreshed to isCopy)
    }
}

class PrintReceiptUseCase(
    private val repository: ReceiptRepository,
    private val printerClient: ThermalPrinterClient
) {
    suspend fun execute(
        session: SessionContext,
        transactionId: String,
        deviceAddress: String,
        paperWidth: ReceiptPaperWidth = ReceiptPaperWidth.MM_58,
        forceCopy: Boolean = false
    ): DomainResult<Pair<ReceiptSnapshot, Boolean>> {
        val auth = session.requireAuthenticated()
        if (auth is DomainResult.Failure) return auth
        val permView = session.requirePermission("VIEW_TRANSACTION_HISTORY")
        if (permView is DomainResult.Failure) return permView
        if (deviceAddress.isBlank()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Pilih printer Bluetooth yang sudah dipasangkan terlebih dahulu."
            )
        }
        val snapRes = repository.getReceiptSnapshot(session, transactionId.trim())
        if (snapRes is DomainResult.Failure) return snapRes
        val snapshot = (snapRes as DomainResult.Success).data
        val isCopy = forceCopy || snapshot.printCount > 0
        if (isCopy) {
            val permReprint = session.requirePermission("REPRINT_RECEIPT")
            if (permReprint is DomainResult.Failure) return permReprint
        }
        val payload = ReceiptFormatter.encodeEscPos(
            snapshot = snapshot,
            paperWidth = paperWidth,
            isCopy = isCopy
        )
        val printRes = printerClient.printReceipt(
            deviceAddress = deviceAddress.trim(),
            payload = payload
        )
        if (printRes is DomainResult.Failure) {
            return printRes
        }
        repository.recordReceiptOutput(
            session = session,
            transactionId = snapshot.transactionId,
            channel = ReceiptOutputChannel.BLUETOOTH_PRINT,
            isCopy = isCopy,
            detail = "bt:${deviceAddress.trim()}:${paperWidth.name}"
        )
        val refreshed = snapshot.copy(printCount = snapshot.printCount + 1)
        return DomainResult.Success(refreshed to isCopy)
    }
}

