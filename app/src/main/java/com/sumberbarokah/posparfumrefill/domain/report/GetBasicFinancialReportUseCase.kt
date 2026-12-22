package com.sumberbarokah.posparfumrefill.domain.report

import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import java.time.ZoneId

/**
 * Use case Laporan Dasar OWNER (T14).
 *
 * Aturan keras:
 * - Hanya `UserRole.OWNER` aktif yang diizinkan. `CASHIER` selalu ditolak di domain (`PERMISSION_DENIED`).
 * - Memerlukan `VIEW_FINANCIAL_REPORTS` dan `VIEW_COST_PRICE` (deny-by-default).
 * - Memvalidasi batas rentang tanggal `startEpochMillis <= endEpochMillis` dan `ZoneId`.
 */
class GetBasicFinancialReportUseCase(
    private val repository: BasicReportRepository
) {
    suspend fun execute(
        session: SessionContext,
        query: BasicReportQuery
    ): DomainResult<BasicFinancialReport> {
        val auth = session.requireAuthenticated()
        if (auth is DomainResult.Failure) return auth

        val ownerGuard = session.requireRole(UserRole.OWNER)
        if (ownerGuard is DomainResult.Failure) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Laporan keuangan dan HPP hanya dapat diakses oleh Pemilik Toko (OWNER).",
                retryable = false
            )
        }

        val reportPerm = session.requirePermission(ReportConstants.PERMISSION_VIEW_FINANCIAL_REPORTS)
        if (reportPerm is DomainResult.Failure) return reportPerm

        val costPerm = session.requirePermission(ReportConstants.PERMISSION_VIEW_COST_PRICE)
        if (costPerm is DomainResult.Failure) return costPerm

        if (query.startEpochMillis > query.endEpochMillis) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Tanggal mulai laporan tidak boleh lebih besar daripada tanggal akhir.",
                fieldErrors = mapOf("start_date" to FieldValidationCode.OUT_OF_RANGE),
                retryable = false
            )
        }

        val validZoneId = try {
            ZoneId.of(query.zoneId).id
        } catch (_: Exception) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Zona waktu laporan tidak valid.",
                fieldErrors = mapOf("zone_id" to FieldValidationCode.OUT_OF_RANGE),
                retryable = false
            )
        }

        return repository.getBasicFinancialReport(
            session = session,
            query = query.copy(zoneId = validZoneId)
        )
    }
}
