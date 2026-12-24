package com.sumberbarokah.posparfumrefill.data.repository

import android.database.sqlite.SQLiteException
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.checkout.SaleTransactionStatus
import com.sumberbarokah.posparfumrefill.domain.history.TransactionHistoryConstants
import com.sumberbarokah.posparfumrefill.domain.history.TransactionHistoryFilter
import com.sumberbarokah.posparfumrefill.domain.history.TransactionHistoryRepository
import com.sumberbarokah.posparfumrefill.domain.history.TransactionHistoryResult
import com.sumberbarokah.posparfumrefill.domain.license.LicenseEntitlement
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentMethod
import com.sumberbarokah.posparfumrefill.domain.refund.RefundConstants
import com.sumberbarokah.posparfumrefill.domain.refund.SaleTransactionListItem
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

/**
 * Implementasi Room untuk pencarian & filter riwayat transaksi (T14).
 *
 * Jaminan:
 * - Isolasi ketat per `session.tenantId`.
 * - Menegakkan `VIEW_TRANSACTION_HISTORY` dan entitlement `LicenseEntitlement.VIEW_HISTORY`
 *   (tetap dapat dibaca saat `ACTIVE`, `DEMO`, `GRACE_PERIOD`, `EXPIRED`, `clockAnomaly`, namun diblokir saat `RECOVERY_MODE`).
 * - Hanya mengembalikan snapshot publik transaksi/pembayaran/refund; tidak pernah menyertakan HPP/modal.
 */
class RoomTransactionHistoryRepository(
    private val database: PosParfumDatabase,
    private val clockProvider: ClockProvider,
    private val monotonicExpectedWallTimeProvider: () -> Long? = { null }
) : TransactionHistoryRepository {

    private val refundDao get() = database.refundDao()
    private val checkoutDao get() = database.checkoutDao()

    override suspend fun searchTransactionHistory(
        session: SessionContext,
        filter: TransactionHistoryFilter
    ): DomainResult<TransactionHistoryResult> = try {
        val guard = LiveAccessGuard.verify(
            database = database,
            session = session,
            nowEpochMillis = clockProvider.nowEpochMillis(),
            requireOwner = false,
            requiredPermissions = setOf(TransactionHistoryConstants.PERMISSION_VIEW_TRANSACTION_HISTORY),
            requiredEntitlement = LicenseEntitlement.VIEW_HISTORY,
            expectedMonotonicWallTimeMillis = monotonicExpectedWallTimeProvider()
        )
        if (guard is DomainResult.Failure) {
            guard
        } else {
            val tenantId = session.tenantId.value
            val candidates = refundDao.getSaleTransactionsWithOptionalPeriod(
                tenantId = tenantId,
                startAt = filter.startEpochMillis,
                endAt = filter.endEpochMillis
            )
            if (candidates.isEmpty()) {
                DomainResult.Success(
                    TransactionHistoryResult(
                        items = emptyList(),
                        totalMatchedCount = 0,
                        appliedFilter = filter
                    )
                )
            } else {
                val queryNorm = filter.query.trim().lowercase()
                val statusFiltered = candidates.filter { tx ->
                    val status = SaleTransactionStatus.fromRaw(tx.status) ?: SaleTransactionStatus.SETTLED
                    val matchesStatus = filter.statuses.isEmpty() || status in filter.statuses
                    val matchesQuery = if (queryNorm.isEmpty()) {
                        true
                    } else {
                        tx.transactionNumber.lowercase().contains(queryNorm) ||
                            tx.cashierNameSnapshot.lowercase().contains(queryNorm) ||
                            (tx.customerNameSnapshot?.lowercase()?.contains(queryNorm) == true) ||
                            (tx.customerMemberNumberSnapshot?.lowercase()?.contains(queryNorm) == true)
                    }
                    matchesStatus && matchesQuery
                }

                if (statusFiltered.isEmpty()) {
                    DomainResult.Success(
                        TransactionHistoryResult(
                            items = emptyList(),
                            totalMatchedCount = 0,
                            appliedFilter = filter
                        )
                    )
                } else {
                    val txIds = statusFiltered.map { it.id }
                    val refundsByTx = txIds.chunked(500).flatMap { chunk ->
                        refundDao.getRefundsForTransactions(tenantId, chunk)
                    }.filter { it.status !in RefundConstants.VOIDED_REFUND_STATUSES }
                        .groupBy { it.transactionId }

                    val matchedItems = mutableListOf<SaleTransactionListItem>()
                    for (tx in statusFiltered) {
                        val payments = checkoutDao.getPaymentsByTransaction(tenantId, tx.id)
                        val methods = payments.mapNotNull { PaymentMethod.fromRaw(it.method) }.distinct()
                        if (filter.paymentMethods.isNotEmpty() && methods.none { it in filter.paymentMethods }) {
                            continue
                        }
                        val saleLines = checkoutDao.getSaleLinesByTransaction(tenantId, tx.id)
                        val totalPaid = payments.sumOf { it.amount }
                        val totalRefunded = refundsByTx[tx.id].orEmpty().sumOf { it.totalAmount }
                        matchedItems += SaleTransactionListItem(
                            transactionId = tx.id,
                            transactionNumber = tx.transactionNumber,
                            status = SaleTransactionStatus.fromRaw(tx.status) ?: SaleTransactionStatus.SETTLED,
                            cashierNameSnapshot = tx.cashierNameSnapshot,
                            customerNameSnapshot = tx.customerNameSnapshot,
                            customerId = tx.customerId,
                            customerMemberNumberSnapshot = tx.customerMemberNumberSnapshot,
                            grossTotal = Rupiah(tx.grossTotal),
                            discountTotal = Rupiah(tx.discountTotal),
                            grandTotal = Rupiah(tx.grandTotal),
                            totalRefunded = Rupiah(totalRefunded),
                            remainingRefundableAmount = Rupiah((totalPaid - totalRefunded).coerceAtLeast(0L)),
                            settledAtEpochMillis = tx.settledAt,
                            itemCount = saleLines.sumOf { it.quantity },
                            paymentMethods = methods
                        )
                    }

                    DomainResult.Success(
                        TransactionHistoryResult(
                            items = matchedItems.take(filter.limit),
                            totalMatchedCount = matchedItems.size,
                            appliedFilter = filter
                        )
                    )
                }
            }
        }
    } catch (_: SQLiteException) {
        DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = "Gagal membaca riwayat transaksi dari penyimpanan lokal."
        )
    }
}
