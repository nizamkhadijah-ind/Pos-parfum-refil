package com.sumberbarokah.posparfumrefill.domain.customer.importexport

import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import java.security.MessageDigest

object CustomerImportExportConstants {
    const val PERMISSION_EXPORT_CUSTOMERS = "EXPORT_CUSTOMERS"
    const val AUDIT_OBJECT_IMPORT_JOB = "customer_import_batch"
    const val AUDIT_OBJECT_EXPORT = "customer_export"
    const val AUDIT_ACTION_IMPORT_EXECUTED = "CUSTOMER_IMPORT_EXECUTED"
    const val AUDIT_ACTION_IMPORT_RETRIED = "CUSTOMER_IMPORT_RETRIED"
    const val AUDIT_ACTION_CUSTOMERS_EXPORTED = "CUSTOMERS_EXPORTED"

    const val ERROR_CODE_DUPLICATE_PHONE = "DUPLICATE_CUSTOMER_PHONE"
    const val ERROR_CODE_ROW_VALIDATION_FAILED = "IMPORT_ROW_VALIDATION_FAILED"
    const val ERROR_CODE_CONSTRAINT_FAILED = "IMPORT_ROW_CONSTRAINT_FAILED"

    const val MAX_FILE_BYTES = 5 * 1024 * 1024 // 5 MB
    const val MAX_ROWS = 5_000
    const val MAX_COLUMNS = 50
    const val MAX_CELL_CHARS = 500
    const val MAX_ZIP_ENTRIES = 128
    const val MAX_ZIP_UNCOMPRESSED_BYTES = 16 * 1024 * 1024 // 16 MB

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val chars = CharArray(digest.size * 2)
        val hex = "0123456789abcdef"
        for (i in digest.indices) {
            val v = digest[i].toInt() and 0xFF
            chars[i * 2] = hex[v ushr 4]
            chars[i * 2 + 1] = hex[v and 0x0F]
        }
        return String(chars)
    }

    fun computeRowFingerprint(
        sourceRowNumber: Int,
        rawName: String?,
        rawPhone: String?,
        rawAddress: String?
    ): String {
        val canonical = listOf(
            sourceRowNumber.toString(),
            rawName.orEmpty().trim().lowercase(),
            rawPhone.orEmpty().trim(),
            rawAddress.orEmpty().trim().lowercase()
        ).joinToString("\u001F")
        return sha256Hex(canonical.toByteArray(Charsets.UTF_8))
    }

    /** Mencegah formula injection (CSV/XLSX) saat diekspor ke spreadsheet. */
    fun sanitizeSpreadsheetCell(raw: String): String {
        if (raw.isEmpty()) return raw
        val first = raw[0]
        return if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
            "'$raw"
        } else {
            raw
        }
    }
}

enum class CustomerFileFormat(
    val code: String,
    val extension: String,
    val mimeType: String,
    val displayLabel: String
) {
    CSV("CSV", "csv", "text/csv", "CSV (.csv)"),
    XLSX("XLSX", "xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "Excel (.xlsx)");

    companion object {
        fun detect(fileName: String, bytes: ByteArray): CustomerFileFormat? {
            val lower = fileName.trim().lowercase()
            if (bytes.size >= 4 &&
                bytes[0] == 0x50.toByte() &&
                bytes[1] == 0x4B.toByte() &&
                bytes[2] == 0x03.toByte() &&
                bytes[3] == 0x04.toByte()
            ) {
                return XLSX
            }
            return when {
                lower.endsWith(".xlsx") -> XLSX
                lower.endsWith(".csv") || lower.endsWith(".txt") -> CSV
                else -> null
            }
        }
    }
}

/**
 * Field target pemetaan impor pelanggan T19.
 * `member_number` / nomor CST sengaja tidak disediakan agar selalu dibuat otomatis oleh generator aplikasi.
 * `whatsapp_marketing_consent` sengaja tidak disediakan agar tidak pernah aktif otomatis.
 */
enum class CustomerImportField(val code: String, val label: String) {
    NAME("NAME", "Nama Pelanggan (Wajib)"),
    PHONE("PHONE", "Nomor WhatsApp"),
    ADDRESS("ADDRESS", "Alamat"),
    IGNORE("IGNORE", "Abaikan Kolom")
}

data class CustomerImportColumnMapping(
    val nameColumnIndex: Int?,
    val phoneColumnIndex: Int?,
    val addressColumnIndex: Int?
) {
    fun toJson(): String =
        """{"name":${nameColumnIndex ?: "null"},"phone":${phoneColumnIndex ?: "null"},"address":${addressColumnIndex ?: "null"}}"""

    fun fieldFor(index: Int): CustomerImportField = when (index) {
        nameColumnIndex -> CustomerImportField.NAME
        phoneColumnIndex -> CustomerImportField.PHONE
        addressColumnIndex -> CustomerImportField.ADDRESS
        else -> CustomerImportField.IGNORE
    }

    fun withField(columnIndex: Int, field: CustomerImportField): CustomerImportColumnMapping {
        var name = if (nameColumnIndex == columnIndex) null else nameColumnIndex
        var phone = if (phoneColumnIndex == columnIndex) null else phoneColumnIndex
        var address = if (addressColumnIndex == columnIndex) null else addressColumnIndex
        when (field) {
            CustomerImportField.NAME -> name = columnIndex
            CustomerImportField.PHONE -> phone = columnIndex
            CustomerImportField.ADDRESS -> address = columnIndex
            CustomerImportField.IGNORE -> Unit
        }
        return CustomerImportColumnMapping(name, phone, address)
    }
}

data class ParsedCustomerTable(
    val fileName: String,
    val format: CustomerFileFormat,
    val fingerprintSha256: String,
    val headers: List<String>,
    val rows: List<List<String>>,
    val suggestedMapping: CustomerImportColumnMapping,
    val detectedMemberNumberColumn: Boolean = false,
    val detectedConsentColumn: Boolean = false
)

enum class CustomerImportRowState(val code: String, val label: String) {
    PENDING("PENDING", "Menunggu"),
    IMPORTED("IMPORTED", "Berhasil"),
    SKIPPED_DUPLICATE("SKIPPED_DUPLICATE", "Duplikat Dilewati"),
    FAILED("FAILED", "Gagal")
}

enum class CustomerImportJobStatus(val code: String, val label: String) {
    PREVIEWED("PREVIEWED", "Preview"),
    PROCESSING("PROCESSING", "Diproses"),
    COMPLETED("COMPLETED", "Selesai"),
    PARTIAL("PARTIAL", "Sebagian Berhasil")
}

data class CustomerImportRowPreview(
    val rowNumber: Int,
    val rawName: String,
    val rawPhone: String,
    val rawAddress: String,
    val normalizedPhone: String?,
    val statusLabel: String,
    val issueMessage: String?,
    val willImport: Boolean,
    val isDuplicate: Boolean
)

data class CustomerImportJobSummary(
    val id: String,
    val fileFingerprint: String,
    val fileNameSnapshot: String,
    val status: CustomerImportJobStatus,
    val totalRows: Int,
    val successRows: Int,
    val skippedCount: Int,
    val failedRows: Int,
    val createdBy: String,
    val createdAtEpochMillis: Long,
    val completedAtEpochMillis: Long?
)

data class CustomerImportRowRecord(
    val id: String,
    val batchId: String,
    val sourceRowNumber: Int,
    val rowFingerprint: String,
    val customerId: String?,
    val status: CustomerImportRowState,
    val errorCode: String?,
    val errorSummary: String?,
    val processedAtEpochMillis: Long?
)

data class CustomerImportJobDetail(
    val job: CustomerImportJobSummary,
    val rows: List<CustomerImportRowRecord>
)

data class CustomerImportPreviewResult(
    val fileName: String,
    val format: CustomerFileFormat,
    val fingerprintSha256: String,
    val headers: List<String>,
    val mapping: CustomerImportColumnMapping,
    val existingJob: CustomerImportJobSummary?,
    val rows: List<CustomerImportRowPreview>,
    val validCount: Int,
    val duplicateCount: Int,
    val invalidCount: Int,
    val ignoredMemberNumberColumn: Boolean,
    val ignoredConsentColumn: Boolean
)

data class CustomerImportExecutionResult(
    val job: CustomerImportJobSummary,
    val rows: List<CustomerImportRowRecord>,
    val reusedExistingJob: Boolean
)

data class CustomerExportRow(
    val memberNumber: String,
    val name: String,
    val normalizedPhone: String,
    val address: String,
    val whatsappMarketingConsent: Boolean,
    val isActive: Boolean,
    val mergedIntoMemberNumber: String,
    val segments: String,
    val preferences: String,
    val createdAtEpochMillis: Long
)

data class CustomerExportResult(
    val format: CustomerFileFormat,
    val fileName: String,
    val mimeType: String,
    val rowCount: Int,
    val bytes: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CustomerExportResult) return false
        return format == other.format &&
            fileName == other.fileName &&
            mimeType == other.mimeType &&
            rowCount == other.rowCount &&
            bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int {
        var result = format.hashCode()
        result = 31 * result + fileName.hashCode()
        result = 31 * result + mimeType.hashCode()
        result = 31 * result + rowCount
        result = 31 * result + bytes.contentHashCode()
        return result
    }
}

interface CustomerImportExportRepository {
    suspend fun previewImport(
        session: SessionContext,
        table: ParsedCustomerTable,
        mapping: CustomerImportColumnMapping
    ): DomainResult<CustomerImportPreviewResult>

    suspend fun executeImport(
        session: SessionContext,
        table: ParsedCustomerTable,
        mapping: CustomerImportColumnMapping
    ): DomainResult<CustomerImportExecutionResult>

    suspend fun retryFailedRows(
        session: SessionContext,
        jobId: String,
        table: ParsedCustomerTable,
        mapping: CustomerImportColumnMapping
    ): DomainResult<CustomerImportExecutionResult>

    suspend fun listImportJobs(
        session: SessionContext,
        limit: Int = 30
    ): DomainResult<List<CustomerImportJobSummary>>

    suspend fun getImportJobDetail(
        session: SessionContext,
        jobId: String
    ): DomainResult<CustomerImportJobDetail>

    suspend fun exportCustomers(
        session: SessionContext,
        format: CustomerFileFormat,
        activeOnly: Boolean,
        confirmedByOwner: Boolean
    ): DomainResult<CustomerExportResult>
}
