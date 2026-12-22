package com.sumberbarokah.posparfumrefill.domain.history

import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import java.time.ZoneId

/**
 * Use case pencarian & filter riwayat transaksi (T14).
 *
 * Aturan keras:
 * - Memvalidasi sesi terautentikasi dan izin `VIEW_TRANSACTION_HISTORY` (deny-by-default).
 * - Memvalidasi batas rentang tanggal & `ZoneId`.
 * - CASHIER dapat mencari/memfilter/membuka struk bila berizin, namun tidak pernah menerima HPP/modal/laba.
 */
class SearchTransactionHistoryUseCase(
    private val repository: TransactionHistoryRepository
) {
    suspend fun execute(
        session: SessionContext,
        filter: TransactionHistoryFilter = TransactionHistoryFilter()
    ): DomainResult<TransactionHistoryResult> {
        val auth = session.requireAuthenticated()
        if (auth is DomainResult.Failure) return auth

        val perm = session.requirePermission(TransactionHistoryConstants.PERMISSION_VIEW_TRANSACTION_HISTORY)
        if (perm is DomainResult.Failure) return perm

        val start = filter.startEpochMillis
        val end = filter.endEpochMillis
        if (start != null && end != null && start > end) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Tanggal mulai filter riwayat tidak boleh melebihi tanggal akhir.",
                fieldErrors = mapOf("start_date" to FieldValidationCode.OUT_OF_RANGE),
                retryable = false
            )
        }

        val validZoneId = try {
            ZoneId.of(filter.zoneId).id
        } catch (_: Exception) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Zona waktu filter riwayat tidak valid.",
                fieldErrors = mapOf("zone_id" to FieldValidationCode.OUT_OF_RANGE),
                retryable = false
            )
        }

        val normalizedLimit = filter.limit.coerceIn(1, TransactionHistoryConstants.MAX_LIMIT)
        val normalized = filter.copy(
            query = filter.query.trim(),
            zoneId = validZoneId,
            limit = normalizedLimit
        )
        return repository.searchTransactionHistory(session, normalized)
    }
}
