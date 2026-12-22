package com.sumberbarokah.posparfumrefill.domain.history

import com.sumberbarokah.posparfumrefill.domain.checkout.SaleTransactionStatus
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentMethod
import com.sumberbarokah.posparfumrefill.domain.refund.SaleTransactionListItem
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeParseException

object TransactionHistoryConstants {
    const val PERMISSION_VIEW_TRANSACTION_HISTORY = "VIEW_TRANSACTION_HISTORY"
    const val DEFAULT_LIMIT = 200
    const val MAX_LIMIT = 1000
}

enum class HistoryPeriodPreset {
    ALL,
    TODAY,
    LAST_7_DAYS,
    THIS_MONTH,
    CUSTOM
}

data class TransactionHistoryFilter(
    val query: String = "",
    val statuses: Set<SaleTransactionStatus> = emptySet(),
    val paymentMethods: Set<PaymentMethod> = emptySet(),
    val startEpochMillis: Long? = null,
    val endEpochMillis: Long? = null,
    val zoneId: String = ZoneId.systemDefault().id,
    val limit: Int = TransactionHistoryConstants.DEFAULT_LIMIT
)

data class TransactionHistoryResult(
    val items: List<SaleTransactionListItem>,
    val totalMatchedCount: Int,
    val appliedFilter: TransactionHistoryFilter
)

object HistoryPeriodBoundary {

    fun resolvePresetRange(
        preset: HistoryPeriodPreset,
        nowEpochMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Pair<Long?, Long?> {
        if (preset == HistoryPeriodPreset.ALL || preset == HistoryPeriodPreset.CUSTOM) {
            return null to null
        }
        val today = Instant.ofEpochMilli(nowEpochMillis).atZone(zoneId).toLocalDate()
        val startDate = when (preset) {
            HistoryPeriodPreset.TODAY -> today
            HistoryPeriodPreset.LAST_7_DAYS -> today.minusDays(6)
            HistoryPeriodPreset.THIS_MONTH -> today.withDayOfMonth(1)
            HistoryPeriodPreset.ALL,
            HistoryPeriodPreset.CUSTOM -> today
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
                safeMessage = "Tanggal mulai dan tanggal akhir wajib diisi (format YYYY-MM-DD).",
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
                safeMessage = "Format tanggal mulai tidak valid. Gunakan YYYY-MM-DD.",
                fieldErrors = mapOf("start_date" to FieldValidationCode.OUT_OF_RANGE)
            )
        }
        val endDate = try {
            LocalDate.parse(endTrimmed)
        } catch (_: DateTimeParseException) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Format tanggal akhir tidak valid. Gunakan YYYY-MM-DD.",
                fieldErrors = mapOf("end_date" to FieldValidationCode.OUT_OF_RANGE)
            )
        }
        if (startDate.isAfter(endDate)) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Tanggal mulai tidak boleh lebih besar daripada tanggal akhir.",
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

    fun defaultCustomIsoDates(
        nowEpochMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Pair<String, String> {
        val today = Instant.ofEpochMilli(nowEpochMillis).atZone(zoneId).toLocalDate()
        return today.withDayOfMonth(1).toString() to today.toString()
    }
}
