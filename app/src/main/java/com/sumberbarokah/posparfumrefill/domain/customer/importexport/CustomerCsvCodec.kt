package com.sumberbarokah.posparfumrefill.domain.customer.importexport

import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import java.nio.charset.StandardCharsets
import java.util.Locale

/**
 * Codec CSV pure Kotlin (offline, RFC-4180, tanpa dependency eksternal).
 * Mendukung BOM UTF-8, separator koma (`,`) atau titik koma (`;`), serta quoted fields.
 */
object CustomerCsvCodec {

    fun parse(fileName: String, bytes: ByteArray): DomainResult<ParsedCustomerTable> {
        if (bytes.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "File CSV kosong."
            )
        }
        if (bytes.size > CustomerImportExportConstants.MAX_FILE_BYTES) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Ukuran file CSV melebihi batas 5 MB."
            )
        }
        // Deteksi binary/null byte yang bukan teks CSV valid
        if (bytes.take(512).any { it == 0.toByte() }) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "File CSV rusak atau bukan file teks yang valid."
            )
        }

        val text = try {
            String(bytes, StandardCharsets.UTF_8).removePrefix("\uFEFF")
        } catch (_: Exception) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Gagal membaca karakter UTF-8 dari file CSV."
            )
        }

        val delimiter = detectDelimiter(text)
        val parsedRows = parseRfc4180(text, delimiter)
            ?: return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Format tanda kutip pada file CSV tidak valid atau rusak."
            )

        val nonBlankRows = parsedRows.filter { row -> row.any { it.isNotBlank() } }
        if (nonBlankRows.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Tidak ada baris data yang dapat dibaca pada file CSV."
            )
        }
        val headers = nonBlankRows.first()
            .take(CustomerImportExportConstants.MAX_COLUMNS)
            .mapIndexed { idx, value -> value.trim().ifEmpty { "Kolom ${idx + 1}" } }
        val dataRows = nonBlankRows.drop(1)
        if (dataRows.size > CustomerImportExportConstants.MAX_ROWS) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Jumlah baris melebihi batas maksimum ${CustomerImportExportConstants.MAX_ROWS} baris per impor."
            )
        }
        val normalizedRows = dataRows.map { row ->
            List(headers.size) { col ->
                row.getOrNull(col)?.take(CustomerImportExportConstants.MAX_CELL_CHARS).orEmpty()
            }
        }
        val suggestion = CustomerHeaderMapper.suggest(headers)
        return DomainResult.Success(
            ParsedCustomerTable(
                fileName = fileName.trim().ifEmpty { "pelanggan.csv" },
                format = CustomerFileFormat.CSV,
                fingerprintSha256 = CustomerImportExportConstants.sha256Hex(bytes),
                headers = headers,
                rows = normalizedRows,
                suggestedMapping = suggestion.mapping,
                detectedMemberNumberColumn = suggestion.hasMemberNumberColumn,
                detectedConsentColumn = suggestion.hasConsentColumn
            )
        )
    }

    fun write(rows: List<CustomerExportRow>): ByteArray {
        val sb = StringBuilder()
        // UTF-8 BOM agar Excel di Windows/Android menampilkan karakter dengan benar
        sb.append('\uFEFF')
        val header = listOf(
            "member_number",
            "name",
            "phone",
            "address",
            "whatsapp_marketing_consent",
            "is_active",
            "merged_into_member_number",
            "segments",
            "preferences",
            "created_at_epoch_ms"
        )
        sb.append(header.joinToString(",") { escapeCsv(it) }).append("\r\n")
        for (row in rows) {
            val fields = listOf(
                row.memberNumber,
                row.name,
                row.normalizedPhone,
                row.address,
                if (row.whatsappMarketingConsent) "true" else "false",
                if (row.isActive) "ACTIVE" else "INACTIVE",
                row.mergedIntoMemberNumber,
                row.segments,
                row.preferences,
                row.createdAtEpochMillis.toString()
            )
            sb.append(
                fields.joinToString(",") { field ->
                    escapeCsv(CustomerImportExportConstants.sanitizeSpreadsheetCell(field))
                }
            ).append("\r\n")
        }
        return sb.toString().toByteArray(StandardCharsets.UTF_8)
    }

    private fun escapeCsv(value: String): String {
        val needsQuote = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' || it == ';' }
        return if (needsQuote) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }

    private fun detectDelimiter(text: String): Char {
        val firstLine = text.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty()
        var commas = 0
        var semicolons = 0
        var inQuotes = false
        for (ch in firstLine) {
            when (ch) {
                '"' -> inQuotes = !inQuotes
                ',' -> if (!inQuotes) commas++
                ';' -> if (!inQuotes) semicolons++
            }
        }
        return if (semicolons > commas) ';' else ','
    }

    private fun parseRfc4180(text: String, delimiter: Char): List<List<String>>? {
        val rows = mutableListOf<List<String>>()
        var currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        val n = text.length

        while (i < n) {
            val c = text[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < n && text[i + 1] == '"') {
                        field.append('"')
                        i += 2
                        continue
                    } else {
                        inQuotes = false
                    }
                } else {
                    field.append(c)
                }
            } else {
                when (c) {
                    '"' -> {
                        if (field.isNotEmpty()) {
                            return null
                        }
                        inQuotes = true
                    }
                    delimiter -> {
                        currentRow.add(field.toString())
                        field.clear()
                    }
                    '\r' -> {
                        currentRow.add(field.toString())
                        field.clear()
                        rows.add(currentRow)
                        currentRow = mutableListOf()
                        if (i + 1 < n && text[i + 1] == '\n') i++
                    }
                    '\n' -> {
                        currentRow.add(field.toString())
                        field.clear()
                        rows.add(currentRow)
                        currentRow = mutableListOf()
                    }
                    else -> field.append(c)
                }
            }
            i++
        }

        if (inQuotes) return null
        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString())
            rows.add(currentRow)
        }
        return rows
    }
}

internal object CustomerHeaderMapper {
    data class Suggestion(
        val mapping: CustomerImportColumnMapping,
        val hasMemberNumberColumn: Boolean,
        val hasConsentColumn: Boolean
    )

    fun suggest(headers: List<String>): Suggestion {
        var nameIdx: Int? = null
        var phoneIdx: Int? = null
        var addressIdx: Int? = null
        var hasMember = false
        var hasConsent = false

        headers.forEachIndexed { idx, rawHeader ->
            val h = rawHeader.trim().lowercase(Locale.ROOT)
                .replace('_', ' ')
                .replace('-', ' ')
                .replace(Regex("\\s+"), " ")
            when {
                h.contains("member") || h == "cst" || h.contains("kode member") || h.contains("nomor member") || h.contains("no member") -> {
                    hasMember = true
                }
                h.contains("consent") || h.contains("persetujuan") || h.contains("marketing") || h.contains("promosi") -> {
                    hasConsent = true
                }
                nameIdx == null && (h == "nama" || h == "name" || h.contains("nama pelanggan") || h.contains("customer name") || h == "pelanggan") -> {
                    nameIdx = idx
                }
                phoneIdx == null && (h == "wa" || h.contains("whatsapp") || h.contains("phone") || h.contains("telepon") || h.contains("telp") || h == "hp" || h.contains("no hp") || h.contains("nomor hp")) -> {
                    phoneIdx = idx
                }
                addressIdx == null && (h == "alamat" || h == "address" || h.contains("alamat pelanggan")) -> {
                    addressIdx = idx
                }
            }
        }
        return Suggestion(
            mapping = CustomerImportColumnMapping(
                nameColumnIndex = nameIdx,
                phoneColumnIndex = phoneIdx,
                addressColumnIndex = addressIdx
            ),
            hasMemberNumberColumn = hasMember,
            hasConsentColumn = hasConsent
        )
    }
}
