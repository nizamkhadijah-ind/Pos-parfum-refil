package com.sumberbarokah.posparfumrefill.domain.customer.importexport

import com.sumberbarokah.posparfumrefill.domain.customer.CustomerConstants
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

class ParseCustomerImportFileUseCase {
    fun execute(
        session: SessionContext,
        fileName: String,
        bytes: ByteArray
    ): DomainResult<ParsedCustomerTable> {
        val perm = session.requirePermission(CustomerConstants.PERMISSION_MANAGE_CUSTOMERS)
        if (perm is DomainResult.Failure) return perm

        val format = CustomerFileFormat.detect(fileName, bytes)
            ?: return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Format file tidak didukung. Gunakan file CSV (.csv) atau Excel (.xlsx)."
            )
        return when (format) {
            CustomerFileFormat.CSV -> CustomerCsvCodec.parse(fileName, bytes)
            CustomerFileFormat.XLSX -> CustomerXlsxCodec.parse(fileName, bytes)
        }
    }
}

class PreviewCustomerImportUseCase(
    private val repository: CustomerImportExportRepository
) {
    suspend fun execute(
        session: SessionContext,
        table: ParsedCustomerTable,
        mapping: CustomerImportColumnMapping
    ): DomainResult<CustomerImportPreviewResult> {
        val perm = session.requirePermission(CustomerConstants.PERMISSION_MANAGE_CUSTOMERS)
        if (perm is DomainResult.Failure) return perm
        if (mapping.nameColumnIndex == null || mapping.nameColumnIndex !in table.headers.indices) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Pemetaan kolom Nama Pelanggan wajib dipilih."
            )
        }
        return repository.previewImport(session, table, mapping)
    }
}

class ExecuteCustomerImportUseCase(
    private val repository: CustomerImportExportRepository
) {
    suspend fun execute(
        session: SessionContext,
        table: ParsedCustomerTable,
        mapping: CustomerImportColumnMapping
    ): DomainResult<CustomerImportExecutionResult> {
        val perm = session.requirePermission(CustomerConstants.PERMISSION_MANAGE_CUSTOMERS)
        if (perm is DomainResult.Failure) return perm
        if (mapping.nameColumnIndex == null || mapping.nameColumnIndex !in table.headers.indices) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Pemetaan kolom Nama Pelanggan wajib dipilih."
            )
        }
        return repository.executeImport(session, table, mapping)
    }
}

class RetryFailedImportRowsUseCase(
    private val repository: CustomerImportExportRepository
) {
    suspend fun execute(
        session: SessionContext,
        jobId: String,
        table: ParsedCustomerTable,
        mapping: CustomerImportColumnMapping
    ): DomainResult<CustomerImportExecutionResult> {
        val perm = session.requirePermission(CustomerConstants.PERMISSION_MANAGE_CUSTOMERS)
        if (perm is DomainResult.Failure) return perm
        if (jobId.isBlank()) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Riwayat impor tidak valid."
            )
        }
        if (mapping.nameColumnIndex == null || mapping.nameColumnIndex !in table.headers.indices) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Pemetaan kolom Nama Pelanggan wajib dipilih."
            )
        }
        return repository.retryFailedRows(session, jobId.trim(), table, mapping)
    }
}

class ListCustomerImportJobsUseCase(
    private val repository: CustomerImportExportRepository
) {
    suspend fun execute(
        session: SessionContext,
        limit: Int = 30
    ): DomainResult<List<CustomerImportJobSummary>> {
        val perm = session.requirePermission(CustomerConstants.PERMISSION_MANAGE_CUSTOMERS)
        if (perm is DomainResult.Failure) return perm
        return repository.listImportJobs(session, limit.coerceIn(1, 100))
    }
}

class GetCustomerImportJobDetailUseCase(
    private val repository: CustomerImportExportRepository
) {
    suspend fun execute(
        session: SessionContext,
        jobId: String
    ): DomainResult<CustomerImportJobDetail> {
        val perm = session.requirePermission(CustomerConstants.PERMISSION_MANAGE_CUSTOMERS)
        if (perm is DomainResult.Failure) return perm
        if (jobId.isBlank()) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Riwayat impor tidak valid."
            )
        }
        return repository.getImportJobDetail(session, jobId.trim())
    }
}

class ExportCustomersUseCase(
    private val repository: CustomerImportExportRepository
) {
    suspend fun execute(
        session: SessionContext,
        format: CustomerFileFormat,
        activeOnly: Boolean,
        confirmedByOwner: Boolean
    ): DomainResult<CustomerExportResult> {
        val perm = session.requirePermission(CustomerImportExportConstants.PERMISSION_EXPORT_CUSTOMERS)
        if (perm is DomainResult.Failure) return perm
        if (!confirmedByOwner) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Konfirmasi pemilik toko diperlukan sebelum mengekspor data pelanggan."
            )
        }
        return repository.exportCustomers(session, format, activeOnly, confirmedByOwner)
    }
}
