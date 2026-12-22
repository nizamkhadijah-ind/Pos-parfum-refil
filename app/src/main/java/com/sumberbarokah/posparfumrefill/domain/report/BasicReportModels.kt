package com.sumberbarokah.posparfumrefill.domain.report

import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

object ReportConstants {
    const val PERMISSION_VIEW_FINANCIAL_REPORTS = "VIEW_FINANCIAL_REPORTS"
    const val PERMISSION_VIEW_COST_PRICE = "VIEW_COST_PRICE"

    val MOVEMENT_TYPES_SALE_COGS: Set<String> = setOf(
        "SALE_OUT",
        "REFILL_USE",
        "WASH_USE"
    )

    val REFERENCE_TYPES_SALE_COGS: Set<String> = setOf(
        "SALE_LINE",
        "SALE_LINE_COMPONENT",
        "SALE_LINE_SERVICE"
    )

    val OPEX_CATEGORIES: Set<String> = setOf(
        "OPERATIONAL_EXPENSE",
        "OTHER_OUT"
    )
}

enum class ReportPeriodPreset {
    TODAY,
    LAST_7_DAYS,
    THIS_MONTH,
    CUSTOM
}

data class BasicReportQuery(
    val startEpochMillis: Long,
    val endEpochMillis: Long,
    val zoneId: String = ZoneId.systemDefault().id,
    val preset: ReportPeriodPreset = ReportPeriodPreset.THIS_MONTH
)

/**
 * Laporan keuangan dasar OWNER (T14, PRD 5.2.C).
 * Seluruh angka uang menggunakan integer Rupiah (`Long` / `Rupiah`), dijumlahkan dengan `BigInteger`
 * tanpa `Float`/`Double` dan tanpa mencampurkan skala mikro (`COST_SCALE`).
 */
data class BasicFinancialReport(
    val grossSales: Rupiah,
    val discountTotal: Rupiah,
    val refundTotal: Rupiah,
    val netSalesIdr: Long,
    val fifoCogsBase: Rupiah,
    val refundRestockCogsOffset: Rupiah,
    val consumedCogsDeltaAdjustmentIdr: Long,
    val totalHpp: Rupiah,
    val grossProfitIdr: Long,
    val operationalExpenseCash: Rupiah,
    val otherOperationalOut: Rupiah,
    val operationalExpenses: Rupiah,
    val operatingProfitIdr: Long,
    val ownerWithdrawals: Rupiah,
    val inventoryValue: Rupiah,
    val appliedRemainingInventoryValueDeltaInPeriodIdr: Long,
    val appliedPurchaseCorrectionCount: Int,
    val stockAdjustmentOutCostInPeriod: Rupiah,
    val settledTransactionCount: Int,
    val refundCount: Int,
    val activeInventoryItemCount: Int,
    val isEmptyPeriod: Boolean,
    val zoneId: String,
    val startEpochMillis: Long,
    val endEpochMillis: Long,
    val generatedAtEpochMillis: Long,
    val inventoryValuationNote: String
)

object BasicReportPeriodBoundary {
    private val ID_DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern(
        "dd MMM yyyy",
        Locale.Builder().setLanguage("id").setRegion("ID").build()
    )

    fun resolvePresetRange(
        preset: ReportPeriodPreset,
        nowEpochMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Pair<Long, Long> {
        val today = Instant.ofEpochMilli(nowEpochMillis).atZone(zoneId).toLocalDate()
        val startDate = when (preset) {
            ReportPeriodPreset.TODAY -> today
            ReportPeriodPreset.LAST_7_DAYS -> today.minusDays(6)
            ReportPeriodPreset.THIS_MONTH,
            ReportPeriodPreset.CUSTOM -> today.withDayOfMonth(1)
        }
        return toEpochRange(startDate, today, zoneId)
    }

    fun parseCustomDateRange(
        startDateIso: String,
        endDateIso: String,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): DomainResult<Pair<Long, Long>> {
        val startTrimmed = startDateIso.trim()
        val endTrimmed = endDateIso.trim()
        if (startTrimmed.isEmpty() || endTrimmed.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Tanggal mulai dan tanggal akhir laporan wajib diisi (YYYY-MM-DD).",
                fieldErrors = buildMap {
                    if (startTrimmed.isEmpty()) put("start_date", FieldValidationCode.REQUIRED)
                    if (endTrimmed.isEmpty()) put("end_date", FieldValidationCode.REQUIRED)
                }
            )
        }
        val startDate = try {
            LocalDate.parse(startTrimmed)
        } catch (_: DateTimeParseException) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Format tanggal mulai laporan tidak valid. Gunakan YYYY-MM-DD.",
                fieldErrors = mapOf("start_date" to FieldValidationCode.OUT_OF_RANGE)
            )
        }
        val endDate = try {
            LocalDate.parse(endTrimmed)
        } catch (_: DateTimeParseException) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Format tanggal akhir laporan tidak valid. Gunakan YYYY-MM-DD.",
                fieldErrors = mapOf("end_date" to FieldValidationCode.OUT_OF_RANGE)
            )
        }
        if (startDate.isAfter(endDate)) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Tanggal mulai laporan tidak boleh lebih besar daripada tanggal akhir.",
                fieldErrors = mapOf("start_date" to FieldValidationCode.OUT_OF_RANGE)
            )
        }
        return DomainResult.Success(toEpochRange(startDate, endDate, zoneId))
    }

    fun toEpochRange(
        startDate: LocalDate,
        endDate: LocalDate,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Pair<Long, Long> {
        val startMillis = startDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endMillis = endDate.atTime(LocalTime.MAX).atZone(zoneId).toInstant().toEpochMilli()
        return startMillis to endMillis
    }

    fun formatIsoDates(
        startEpochMillis: Long,
        endEpochMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Pair<String, String> {
        val startDate = Instant.ofEpochMilli(startEpochMillis).atZone(zoneId).toLocalDate()
        val endDate = Instant.ofEpochMilli(endEpochMillis).atZone(zoneId).toLocalDate()
        return startDate.toString() to endDate.toString()
    }

    fun formatRangeLabel(
        startEpochMillis: Long,
        endEpochMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val startDate = Instant.ofEpochMilli(startEpochMillis).atZone(zoneId).toLocalDate()
        val endDate = Instant.ofEpochMilli(endEpochMillis).atZone(zoneId).toLocalDate()
        return if (startDate == endDate) {
            startDate.format(ID_DATE_FORMATTER)
        } else {
            "${startDate.format(ID_DATE_FORMATTER)} – ${endDate.format(ID_DATE_FORMATTER)}"
        }
    }
}
