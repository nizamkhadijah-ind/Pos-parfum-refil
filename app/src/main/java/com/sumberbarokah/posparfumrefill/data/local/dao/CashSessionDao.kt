package com.sumberbarokah.posparfumrefill.data.local.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.sumberbarokah.posparfumrefill.data.local.entity.AuditLogEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CashMovementEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CashSessionEntity

data class CashSessionSettledPaymentRow(
    @ColumnInfo(name = "payment_id") val paymentId: String,
    @ColumnInfo(name = "transaction_id") val transactionId: String,
    @ColumnInfo(name = "transaction_number") val transactionNumber: String,
    @ColumnInfo(name = "method") val method: String,
    @ColumnInfo(name = "amount") val amount: Long,
    @ColumnInfo(name = "status") val status: String,
    @ColumnInfo(name = "settled_at") val settledAt: Long,
    @ColumnInfo(name = "cashier_user_id") val cashierUserId: String
)

data class CashSessionRefundPaymentRow(
    @ColumnInfo(name = "refund_payment_id") val refundPaymentId: String,
    @ColumnInfo(name = "refund_id") val refundId: String,
    @ColumnInfo(name = "refund_number") val refundNumber: String,
    @ColumnInfo(name = "transaction_id") val transactionId: String,
    @ColumnInfo(name = "method") val method: String,
    @ColumnInfo(name = "amount") val amount: Long,
    @ColumnInfo(name = "refunded_at") val refundedAt: Long
)

/**
 * DAO khusus T10 untuk sesi kas (`cash_session`), pergerakan kas (`cash_movement`),
 * agregasi pembayaran tunai/non-tunai serta refund dalam jendela waktu sesi, dan audit trail koreksi OWNER.
 * Seluruh query terisolasi ketat oleh `tenant_id`.
 */
@Dao
interface CashSessionDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCashSession(session: CashSessionEntity)

    @Query(
        """
        SELECT * FROM cash_session
        WHERE tenant_id = :tenantId AND id = :sessionId
        LIMIT 1
        """
    )
    suspend fun getCashSessionById(
        tenantId: String,
        sessionId: String
    ): CashSessionEntity?

    @Query(
        """
        SELECT * FROM cash_session
        WHERE tenant_id = :tenantId AND status = 'OPEN'
        ORDER BY opened_at ASC, rowid ASC
        """
    )
    suspend fun getOpenSessionsByTenant(tenantId: String): List<CashSessionEntity>

    @Query(
        """
        SELECT * FROM cash_session
        WHERE tenant_id = :tenantId
          AND cashier_user_id = :cashierUserId
          AND status = 'OPEN'
        ORDER BY opened_at DESC, rowid DESC
        LIMIT 1
        """
    )
    suspend fun getOpenSessionForCashier(
        tenantId: String,
        cashierUserId: String
    ): CashSessionEntity?

    @Query(
        """
        SELECT * FROM cash_session
        WHERE tenant_id = :tenantId
        ORDER BY opened_at DESC, rowid DESC
        LIMIT :limit
        """
    )
    suspend fun getCashSessionsByTenant(
        tenantId: String,
        limit: Int
    ): List<CashSessionEntity>

    /**
     * Menutup sesi kas yang masih berstatus OPEN.
     * Sesi yang sudah CLOSED tidak pernah diperbarui atau dibuka ulang.
     */
    @Query(
        """
        UPDATE cash_session
        SET status = 'CLOSED',
            closed_at = :closedAt,
            physical_cash = :physicalCash,
            expected_cash = :expectedCash,
            variance = :variance,
            variance_reason = :varianceReason
        WHERE tenant_id = :tenantId
          AND id = :sessionId
          AND status = 'OPEN'
        """
    )
    suspend fun closeCashSession(
        tenantId: String,
        sessionId: String,
        closedAt: Long,
        physicalCash: Long,
        expectedCash: Long,
        variance: Long,
        varianceReason: String?
    ): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCashMovement(movement: CashMovementEntity)

    @Query(
        """
        SELECT * FROM cash_movement
        WHERE tenant_id = :tenantId AND cash_session_id = :cashSessionId
        ORDER BY occurred_at ASC, rowid ASC
        """
    )
    suspend fun getCashMovementsForSession(
        tenantId: String,
        cashSessionId: String
    ): List<CashMovementEntity>

    @Query(
        """
        SELECT * FROM cash_movement
        WHERE tenant_id = :tenantId
          AND cash_session_id = :cashSessionId
          AND reference_type = :referenceType
          AND reference_id = :referenceId
        LIMIT 1
        """
    )
    suspend fun getCashMovementByReference(
        tenantId: String,
        cashSessionId: String,
        referenceType: String,
        referenceId: String
    ): CashMovementEntity?

    @Query(
        """
        SELECT reference_id FROM cash_movement
        WHERE tenant_id = :tenantId
          AND cash_session_id != :excludeCashSessionId
          AND reference_type = :referenceType
          AND reference_id IS NOT NULL
        """
    )
    suspend fun getReferencedIdsInOtherSessions(
        tenantId: String,
        excludeCashSessionId: String,
        referenceType: String
    ): List<String>

    @Query(
        """
        SELECT p.id AS payment_id,
               p.transaction_id AS transaction_id,
               st.transaction_number AS transaction_number,
               p.method AS method,
               p.amount AS amount,
               p.status AS status,
               st.settled_at AS settled_at,
               st.cashier_user_id AS cashier_user_id
        FROM payment p
        INNER JOIN sale_transaction st
            ON st.tenant_id = p.tenant_id AND st.id = p.transaction_id
        WHERE p.tenant_id = :tenantId
          AND st.cashier_user_id = :cashierUserId
          AND st.status IN ('SETTLED', 'PARTIALLY_REFUNDED', 'REFUNDED')
          AND p.status IN ('CONFIRMED', 'RECORDED')
          AND st.settled_at >= :startAt
          AND (:endAt IS NULL OR st.settled_at <= :endAt)
          AND p.amount > 0
        ORDER BY st.settled_at ASC, p.rowid ASC
        """
    )
    suspend fun getSettledPaymentsForCashierInWindow(
        tenantId: String,
        cashierUserId: String,
        startAt: Long,
        endAt: Long?
    ): List<CashSessionSettledPaymentRow>

    @Query(
        """
        SELECT rp.id AS refund_payment_id,
               rp.refund_id AS refund_id,
               r.refund_number AS refund_number,
               r.transaction_id AS transaction_id,
               rp.method AS method,
               rp.amount AS amount,
               r.refunded_at AS refunded_at
        FROM refund_payment rp
        INNER JOIN refund r
            ON r.tenant_id = rp.tenant_id AND r.id = rp.refund_id
        WHERE rp.tenant_id = :tenantId
          AND r.refunded_at >= :startAt
          AND (:endAt IS NULL OR r.refunded_at <= :endAt)
          AND r.status NOT IN ('CANCELLED', 'REJECTED', 'VOIDED')
          AND rp.amount > 0
        ORDER BY r.refunded_at ASC, rp.rowid ASC
        """
    )
    suspend fun getRefundPaymentsInWindow(
        tenantId: String,
        startAt: Long,
        endAt: Long?
    ): List<CashSessionRefundPaymentRow>

    @Query(
        """
        SELECT * FROM audit_log
        WHERE tenant_id = :tenantId
          AND object_type = :objectType
          AND object_id = :objectId
          AND action = :action
        ORDER BY occurred_at ASC, rowid ASC
        """
    )
    suspend fun getAuditLogsForObjectAction(
        tenantId: String,
        objectType: String,
        objectId: String,
        action: String
    ): List<AuditLogEntity>

    @Query(
        """
        SELECT * FROM audit_log
        WHERE tenant_id = :tenantId
          AND object_type = :objectType
          AND action = :action
        ORDER BY occurred_at ASC, rowid ASC
        """
    )
    suspend fun getAuditLogsByAction(
        tenantId: String,
        objectType: String,
        action: String
    ): List<AuditLogEntity>

    @Query(
        """
        SELECT * FROM cash_movement
        WHERE tenant_id = :tenantId
          AND direction = 'OUT'
          AND occurred_at >= :startAt
          AND occurred_at <= :endAt
        ORDER BY occurred_at ASC, rowid ASC
        """
    )
    suspend fun getCashMovementsOutInPeriod(
        tenantId: String,
        startAt: Long,
        endAt: Long
    ): List<CashMovementEntity>
}

