package com.sumberbarokah.posparfumrefill.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.sumberbarokah.posparfumrefill.data.local.entity.RefundEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.RefundLineEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.RefundPaymentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.SaleTransactionEntity

/**
 * DAO khusus T11 untuk transaksi refund OWNER (`refund`, `refund_line`, `refund_payment`),
 * pembacaan riwayat transaksi penjualan, dan pembaruan status transaksi asal secara atomik.
 * Seluruh operasi terisolasi ketat oleh `tenant_id`.
 */
@Dao
interface RefundDao {

    @Query(
        """
        SELECT * FROM sale_transaction
        WHERE tenant_id = :tenantId
        ORDER BY settled_at DESC, rowid DESC
        LIMIT :limit
        """
    )
    suspend fun getRecentSaleTransactions(
        tenantId: String,
        limit: Int
    ): List<SaleTransactionEntity>

    @Query(
        """
        SELECT * FROM sale_transaction
        WHERE tenant_id = :tenantId AND id = :transactionId
        LIMIT 1
        """
    )
    suspend fun getSaleTransactionById(
        tenantId: String,
        transactionId: String
    ): SaleTransactionEntity?

    /**
     * Hanya memperbarui status transaksi asal (SETTLED -> PARTIALLY_REFUNDED -> REFUNDED).
     * Nominal historis, snapshot harga, diskon, dan timestamp tidak pernah diubah.
     */
    @Query(
        """
        UPDATE sale_transaction
        SET status = :status
        WHERE tenant_id = :tenantId AND id = :transactionId
        """
    )
    suspend fun updateSaleTransactionStatus(
        tenantId: String,
        transactionId: String,
        status: String
    ): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRefund(refund: RefundEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRefundLine(line: RefundLineEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRefundPayment(payment: RefundPaymentEntity)

    @Query(
        """
        SELECT * FROM refund
        WHERE tenant_id = :tenantId AND idempotency_key = :idempotencyKey
        LIMIT 1
        """
    )
    suspend fun getRefundByIdempotencyKey(
        tenantId: String,
        idempotencyKey: String
    ): RefundEntity?

    @Query(
        """
        SELECT * FROM refund
        WHERE tenant_id = :tenantId AND transaction_id = :transactionId
        ORDER BY refunded_at ASC, rowid ASC
        """
    )
    suspend fun getRefundsForTransaction(
        tenantId: String,
        transactionId: String
    ): List<RefundEntity>

    @Query(
        """
        SELECT * FROM refund
        WHERE tenant_id = :tenantId AND transaction_id IN (:transactionIds)
        ORDER BY refunded_at ASC, rowid ASC
        """
    )
    suspend fun getRefundsForTransactions(
        tenantId: String,
        transactionIds: List<String>
    ): List<RefundEntity>

    @Query(
        """
        SELECT refund_number FROM refund
        WHERE tenant_id = :tenantId AND refund_number LIKE :prefixLike
        """
    )
    suspend fun getRefundNumbersByPrefix(
        tenantId: String,
        prefixLike: String
    ): List<String>

    @Query(
        """
        SELECT * FROM refund_line
        WHERE tenant_id = :tenantId AND refund_id IN (:refundIds)
        ORDER BY rowid ASC
        """
    )
    suspend fun getRefundLinesByRefundIds(
        tenantId: String,
        refundIds: List<String>
    ): List<RefundLineEntity>

    @Query(
        """
        SELECT * FROM refund_payment
        WHERE tenant_id = :tenantId AND refund_id IN (:refundIds)
        ORDER BY recorded_at ASC, rowid ASC
        """
    )
    suspend fun getRefundPaymentsByRefundIds(
        tenantId: String,
        refundIds: List<String>
    ): List<RefundPaymentEntity>

    @Query(
        """
        SELECT * FROM refund_line
        WHERE tenant_id = :tenantId AND sale_line_id = :saleLineId
        ORDER BY rowid ASC
        """
    )
    suspend fun getRefundLinesBySaleLine(
        tenantId: String,
        saleLineId: String
    ): List<RefundLineEntity>

    @Query(
        """
        SELECT * FROM sale_transaction
        WHERE tenant_id = :tenantId
          AND (:startAt IS NULL OR settled_at >= :startAt)
          AND (:endAt IS NULL OR settled_at <= :endAt)
        ORDER BY settled_at DESC, rowid DESC
        """
    )
    suspend fun getSaleTransactionsWithOptionalPeriod(
        tenantId: String,
        startAt: Long?,
        endAt: Long?
    ): List<SaleTransactionEntity>

    @Query(
        """
        SELECT * FROM sale_transaction
        WHERE tenant_id = :tenantId
          AND status != 'CANCELLED'
          AND settled_at >= :startAt
          AND settled_at <= :endAt
        ORDER BY settled_at ASC, rowid ASC
        """
    )
    suspend fun getNonCancelledSaleTransactionsInPeriod(
        tenantId: String,
        startAt: Long,
        endAt: Long
    ): List<SaleTransactionEntity>

    @Query(
        """
        SELECT * FROM refund
        WHERE tenant_id = :tenantId
          AND refunded_at >= :startAt
          AND refunded_at <= :endAt
          AND status NOT IN ('CANCELLED', 'REJECTED', 'VOIDED')
        ORDER BY refunded_at ASC, rowid ASC
        """
    )
    suspend fun getNonVoidedRefundsInPeriod(
        tenantId: String,
        startAt: Long,
        endAt: Long
    ): List<RefundEntity>

    @Query(
        """
        SELECT rl.* FROM refund_line rl
        INNER JOIN refund r
            ON r.tenant_id = rl.tenant_id AND r.id = rl.refund_id
        WHERE rl.tenant_id = :tenantId
          AND rl.sale_line_id = :saleLineId
          AND r.status NOT IN ('CANCELLED', 'REJECTED', 'VOIDED')
        ORDER BY r.refunded_at ASC, rl.rowid ASC
        """
    )
    suspend fun getNonVoidedRefundLinesBySaleLine(
        tenantId: String,
        saleLineId: String
    ): List<RefundLineEntity>
}


