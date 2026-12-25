package com.sumberbarokah.posparfumrefill.domain.customer.importexport

import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.StringReader
import java.math.BigDecimal
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Codec OOXML `.xlsx` pure Kotlin (offline, tanpa dependency eksternal).
 * - Proteksi XXE pada XML parser (menolak DOCTYPE dan external entities).
 * - Proteksi zip-bomb (batas entry dan total uncompressed bytes).
 * - Menangani file rusak atau format tidak didukung dengan pesan error aman tanpa crash.
 */
object CustomerXlsxCodec {

    fun parse(fileName: String, bytes: ByteArray): DomainResult<ParsedCustomerTable> {
        if (bytes.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "File XLSX kosong."
            )
        }
        if (bytes.size > CustomerImportExportConstants.MAX_FILE_BYTES) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Ukuran file XLSX melebihi batas 5 MB."
            )
        }

        val entries = readZipEntriesSafe(bytes)
            ?: return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "File XLSX rusak atau bukan format Excel (.xlsx) yang didukung."
            )

        val sharedStringsXml = entries["xl/sharedStrings.xml"]
        val sheetEntryKey = resolveFirstWorksheetPath(entries)
            ?: return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Lembar kerja (sheet) tidak ditemukan di dalam file XLSX."
            )
        val sheetBytes = entries[sheetEntryKey]
            ?: return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Konten sheet pada file XLSX tidak dapat dibaca."
            )

        val sharedStrings = if (sharedStringsXml != null) {
            parseSharedStrings(sharedStringsXml)
                ?: return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Data teks (sharedStrings) pada file XLSX rusak."
                )
        } else {
            emptyList()
        }

        val parsedRows = parseWorksheet(sheetBytes, sharedStrings)
            ?: return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Isi tabel pada file XLSX rusak atau tidak dapat diparse."
            )

        val nonBlankRows = parsedRows.filter { row -> row.any { it.isNotBlank() } }
        if (nonBlankRows.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Tidak ada baris data yang dapat dibaca pada file XLSX."
            )
        }

        val columnCount = nonBlankRows.maxOf { it.size }.coerceIn(1, CustomerImportExportConstants.MAX_COLUMNS)
        val headers = List(columnCount) { idx ->
            nonBlankRows.first().getOrNull(idx)?.trim()?.takeIf { it.isNotEmpty() } ?: "Kolom ${idx + 1}"
        }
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
                fileName = fileName.trim().ifEmpty { "pelanggan.xlsx" },
                format = CustomerFileFormat.XLSX,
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
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            putZipText(zos, "[Content_Types].xml", CONTENT_TYPES_XML)
            putZipText(zos, "_rels/.rels", ROOT_RELS_XML)
            putZipText(zos, "xl/workbook.xml", WORKBOOK_XML)
            putZipText(zos, "xl/_rels/workbook.xml.rels", WORKBOOK_RELS_XML)
            putZipText(zos, "xl/styles.xml", STYLES_XML)
            putZipText(zos, "xl/worksheets/sheet1.xml", buildSheetXml(rows))
        }
        return baos.toByteArray()
    }

    private fun buildSheetXml(rows: List<CustomerExportRow>): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")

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
        appendInlineRow(sb, 1, header, sanitize = false)
        rows.forEachIndexed { idx, row ->
            appendInlineRow(
                sb = sb,
                rowNumber = idx + 2,
                cells = listOf(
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
                ),
                sanitize = true
            )
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun appendInlineRow(sb: StringBuilder, rowNumber: Int, cells: List<String>, sanitize: Boolean) {
        sb.append("<row r=\"").append(rowNumber).append("\">")
        cells.forEachIndexed { colIdx, raw ->
            val ref = "${columnLetters(colIdx)}$rowNumber"
            val value = if (sanitize) CustomerImportExportConstants.sanitizeSpreadsheetCell(raw) else raw
            sb.append("<c r=\"").append(ref).append("\" t=\"inlineStr\"><is><t xml:space=\"preserve\">")
            sb.append(escapeXml(value))
            sb.append("</t></is></c>")
        }
        sb.append("</row>")
    }

    private fun columnLetters(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.append(('A' + (n % 26)))
            n = (n / 26) - 1
        }
        return sb.reverse().toString()
    }

    private fun columnIndexFromRef(cellRef: String): Int? {
        val letters = cellRef.takeWhile { it.isLetter() }.uppercase()
        if (letters.isEmpty()) return null
        var acc = 0
        for (ch in letters) {
            if (ch !in 'A'..'Z') return null
            acc = acc * 26 + (ch - 'A' + 1)
        }
        return (acc - 1).takeIf { it >= 0 }
    }

    private fun readZipEntriesSafe(bytes: ByteArray): Map<String, ByteArray>? {
        return try {
            val map = mutableMapOf<String, ByteArray>()
            var entryCount = 0
            var totalBytes = 0L
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                val buffer = ByteArray(4096)
                while (true) {
                    val entry = zis.nextEntry ?: break
                    entryCount++
                    if (entryCount > CustomerImportExportConstants.MAX_ZIP_ENTRIES) return null
                    if (entry.isDirectory) {
                        zis.closeEntry()
                        continue
                    }
                    val normalizedName = entry.name.replace('\\', '/').trimStart('/')
                    if (normalizedName.contains("..")) return null
                    val out = ByteArrayOutputStream()
                    while (true) {
                        val read = zis.read(buffer)
                        if (read <= 0) break
                        totalBytes += read
                        if (totalBytes > CustomerImportExportConstants.MAX_ZIP_UNCOMPRESSED_BYTES) return null
                        out.write(buffer, 0, read)
                    }
                    map[normalizedName] = out.toByteArray()
                    zis.closeEntry()
                }
            }
            if (!map.containsKey("xl/workbook.xml") && !map.keys.any { it.startsWith("xl/worksheets/") }) {
                return null
            }
            map
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveFirstWorksheetPath(entries: Map<String, ByteArray>): String? {
        if (entries.containsKey("xl/worksheets/sheet1.xml")) return "xl/worksheets/sheet1.xml"
        return entries.keys.filter { it.startsWith("xl/worksheets/") && it.endsWith(".xml") }
            .sorted()
            .firstOrNull()
    }

    private fun parseSharedStrings(xmlBytes: ByteArray): List<String>? {
        val doc = parseXmlSecure(xmlBytes) ?: return null
        val siNodes = doc.getElementsByTagNameNS("*", "si")
        val nodes = if (siNodes.length > 0) siNodes else doc.getElementsByTagName("si")
        val result = ArrayList<String>(nodes.length)
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as? Element ?: continue
            val tNodes = el.getElementsByTagNameNS("*", "t")
            val texts = if (tNodes.length > 0) tNodes else el.getElementsByTagName("t")
            val sb = StringBuilder()
            for (j in 0 until texts.length) {
                sb.append(texts.item(j).textContent.orEmpty())
            }
            result.add(sb.toString())
        }
        return result
    }

    private fun parseWorksheet(xmlBytes: ByteArray, sharedStrings: List<String>): List<List<String>>? {
        val doc = parseXmlSecure(xmlBytes) ?: return null
        val rowNodes = doc.getElementsByTagNameNS("*", "row")
        val rows = if (rowNodes.length > 0) rowNodes else doc.getElementsByTagName("row")
        val out = mutableListOf<List<String>>()
        for (i in 0 until rows.length) {
            val rowEl = rows.item(i) as? Element ?: continue
            val cellNodes = rowEl.getElementsByTagNameNS("*", "c")
            val cells = if (cellNodes.length > 0) cellNodes else rowEl.getElementsByTagName("c")
            val rowMap = mutableMapOf<Int, String>()
            var nextCol = 0
            var maxCol = -1
            for (j in 0 until cells.length) {
                val cellEl = cells.item(j) as? Element ?: continue
                val ref = cellEl.getAttribute("r")
                val colIdx = columnIndexFromRef(ref) ?: nextCol
                nextCol = colIdx + 1
                if (colIdx >= CustomerImportExportConstants.MAX_COLUMNS) continue
                if (colIdx > maxCol) maxCol = colIdx

                val type = cellEl.getAttribute("t")
                val value = when (type) {
                    "s" -> {
                        val idxText = firstChildText(cellEl, "v")?.trim()
                        val sIdx = idxText?.toIntOrNull()
                        if (sIdx != null && sIdx in sharedStrings.indices) sharedStrings[sIdx] else ""
                    }
                    "inlineStr" -> {
                        val tNodes = cellEl.getElementsByTagNameNS("*", "t")
                        val texts = if (tNodes.length > 0) tNodes else cellEl.getElementsByTagName("t")
                        buildString {
                            for (k in 0 until texts.length) append(texts.item(k).textContent.orEmpty())
                        }
                    }
                    "str" -> firstChildText(cellEl, "v").orEmpty()
                    "b" -> if (firstChildText(cellEl, "v")?.trim() == "1") "true" else "false"
                    else -> normalizeNumericCell(firstChildText(cellEl, "v").orEmpty())
                }
                rowMap[colIdx] = value
            }
            if (maxCol >= 0) {
                out.add(List(maxCol + 1) { col -> rowMap[col].orEmpty() })
            }
        }
        return out
    }

    private fun normalizeNumericCell(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        return try {
            val bd = BigDecimal(trimmed).stripTrailingZeros()
            bd.toPlainString()
        } catch (_: Exception) {
            trimmed
        }
    }

    private fun firstChildText(parent: Element, localName: String): String? {
        val ns = parent.getElementsByTagNameNS("*", localName)
        if (ns.length > 0) return ns.item(0).textContent
        val plain = parent.getElementsByTagName(localName)
        if (plain.length > 0) return plain.item(0).textContent
        return null
    }

    private fun parseXmlSecure(xmlBytes: ByteArray): Document? {
        return try {
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = true
                setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
                runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
                runCatching { setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false) }
                isXIncludeAware = false
                isExpandEntityReferences = false
            }
            val builder = factory.newDocumentBuilder()
            builder.setEntityResolver { _, _ -> InputSource(StringReader("")) }
            val text = String(xmlBytes, StandardCharsets.UTF_8).removePrefix("\uFEFF")
            builder.parse(InputSource(StringReader(text)))
        } catch (_: Exception) {
            null
        }
    }

    private fun putZipText(zos: ZipOutputStream, entryName: String, xml: String) {
        val entry = ZipEntry(entryName)
        zos.putNextEntry(entry)
        zos.write(xml.toByteArray(StandardCharsets.UTF_8))
        zos.closeEntry()
    }

    private fun escapeXml(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                else -> {
                    // Hapus karakter kontrol XML 1.0 yang tidak valid agar file selalu valid di Excel
                    val code = ch.code
                    if (code == 0x9 || code == 0xA || code == 0xD || code >= 0x20) {
                        sb.append(ch)
                    }
                }
            }
        }
        return sb.toString()
    }

    private const val CONTENT_TYPES_XML =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""" +
            """<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""" +
            """<Default Extension="xml" ContentType="application/xml"/>""" +
            """<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""" +
            """<Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""" +
            """<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""" +
            """</Types>"""

    private const val ROOT_RELS_XML =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>""" +
            """</Relationships>"""

    private const val WORKBOOK_XML =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""" +
            """<sheets><sheet name="Pelanggan" sheetId="1" r:id="rId1"/></sheets>""" +
            """</workbook>"""

    private const val WORKBOOK_RELS_XML =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>""" +
            """<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""" +
            """</Relationships>"""

    private const val STYLES_XML =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""" +
            """<fonts count="1"><font><sz val="11"/><name val="Calibri"/></font></fonts>""" +
            """<fills count="1"><fill><patternFill patternType="none"/></fill></fills>""" +
            """<borders count="1"><border/></borders>""" +
            """<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>""" +
            """<cellXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/></cellXfs>""" +
            """</styleSheet>"""
}
