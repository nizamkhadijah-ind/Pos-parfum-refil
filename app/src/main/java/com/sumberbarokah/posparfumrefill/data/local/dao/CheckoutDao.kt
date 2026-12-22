package com.sumberbarokah.posparfumrefill.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.sumberbarokah.posparfumrefill.data.local.entity.CartEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CartLineEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CashierUsageLimitEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CheckoutAttemptEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.DiscountApplicationEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryItemEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PaymentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.SaleLineComponentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.SaleLineEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.SaleLineServiceEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.SaleTransactionEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.StockUsageApprovalEntity

/**
 * DAO khusus T09 untuk checkout atomik, idempotensi checkout_attempt,
 * pencatatan sale_transaction/lines/components/services/payment, dan stock_usage_approval.
 * Seluruh operasi terisolasi ketat per tenant_id.
 */
@Dao
interface CheckoutDao {

    // --- Cart ---
    @Query("SELECT * FROM cart WHERE tenant_id = :tenantId AND id = :cartId LIMIT 1")
    suspend fun getCartById(tenantId: String, cartId: String): CartEntity?

    @Query(
        """
        SELECT * FROM cart_line
        WHERE tenant_id = :tenantId AND cart_id = :cartId
        ORDER BY line_order ASC, created_at ASC, id ASC
        """
    )
    suspend fun getCartLines(tenantId: String, cartId: String): List<CartLineEntity>

    @Query(
        """
        UPDATE cart
        SET status = :status, updated_at = :updatedAt
        WHERE tenant_id = :tenantId AND id = :cartId
        """
    )
    suspend fun updateCartStatus(
        tenantId: String,
        cartId: String,
        status: String,
        updatedAt: Long
    ): Int

    // --- Checkout Attempt (Idempotency & Crash Recovery) ---
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCheckoutAttempt(attempt: CheckoutAttemptEntity)

    @Query(
        """
        SELECT * FROM checkout_attempt
        WHERE tenant_id = :tenantId AND idempotency_key = :idempotencyKey
        LIMIT 1
        """
    )
    suspend fun getAttemptByIdempotencyKey(
        tenantId: String,
        idempotencyKey: String
    ): CheckoutAttemptEntity?

    @Query(
        """
        SELECT * FROM checkout_attempt
        WHERE tenant_id = :tenantId AND id = :attemptId
        LIMIT 1
        """
    )
    suspend fun getAttemptById(
        tenantId: String,
        attemptId: String
    ): CheckoutAttemptEntity?

    @Query(
        """
        SELECT * FROM checkout_attempt
        WHERE tenant_id = :tenantId
          AND cart_id = :cartId
          AND status IN ('PROCESSING', 'NEEDS_VERIFICATION')
        ORDER BY created_at DESC, rowid DESC
        """
    )
    suspend fun getOpenAttemptsForCart(
        tenantId: String,
        cartId: String
    ): List<CheckoutAttemptEntity>

    @Query(
        """
        SELECT ca.* FROM checkout_attempt ca
        INNER JOIN cart c ON c.tenant_id = ca.tenant_id AND c.id = ca.cart_id
        WHERE ca.tenant_id = :tenantId
          AND c.cashier_user_id = :cashierUserId
          AND ca.status IN ('PROCESSING', 'NEEDS_VERIFICATION')
        ORDER BY ca.created_at DESC, ca.rowid DESC
        LIMIT 1
        """
    )
    suspend fun getOpenAttemptForUser(
        tenantId: String,
        cashierUserId: String
    ): CheckoutAttemptEntity?

    @Query(
        """
        UPDATE checkout_attempt
        SET status = :status,
            result_transaction_id = :resultTransactionId,
            error_code = :errorCode,
            updated_at = :updatedAt
        WHERE tenant_id = :tenantId AND id = :attemptId
        """
    )
    suspend fun updateAttemptStatus(
        tenantId: String,
        attemptId: String,
        status: String,
        resultTransactionId: String?,
        errorCode: String?,
        updatedAt: Long
    ): Int

    // --- Sale Transaction & Lines ---
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSaleTransaction(transaction: SaleTransactionEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSaleLine(line: SaleLineEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSaleLineComponent(component: SaleLineComponentEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSaleLineService(service: SaleLineServiceEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPayment(payment: PaymentEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDiscountApplication(application: DiscountApplicationEntity)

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

    @Query(
        """
        SELECT * FROM sale_transaction
        WHERE tenant_id = :tenantId AND checkout_attempt_id = :checkoutAttemptId
        LIMIT 1
        """
    )
    suspend fun getSaleTransactionByAttemptId(
        tenantId: String,
        checkoutAttemptId: String
    ): SaleTransactionEntity?

    @Query(
        """
        SELECT transaction_number FROM sale_transaction
        WHERE tenant_id = :tenantId
          AND transaction_number LIKE :prefixLike
        """
    )
    suspend fun getTransactionNumbersByPrefix(
        tenantId: String,
        prefixLike: String
    ): List<String>

    @Query(
        """
        SELECT * FROM sale_line
        WHERE tenant_id = :tenantId AND transaction_id = :transactionId
        ORDER BY line_order ASC, id ASC
        """
    )
    suspend fun getSaleLinesByTransaction(
        tenantId: String,
        transactionId: String
    ): List<SaleLineEntity>

    @Query(
        """
        SELECT * FROM sale_line_component
        WHERE tenant_id = :tenantId AND sale_line_id IN (:saleLineIds)
        ORDER BY component_order ASC, id ASC
        """
    )
    suspend fun getSaleLineComponentsByLines(
        tenantId: String,
        saleLineIds: List<String>
    ): List<SaleLineComponentEntity>

    @Query(
        """
        SELECT * FROM sale_line_service
        WHERE tenant_id = :tenantId AND sale_line_id IN (:saleLineIds)
        ORDER BY id ASC
        """
    )
    suspend fun getSaleLineServicesByLines(
        tenantId: String,
        saleLineIds: List<String>
    ): List<SaleLineServiceEntity>

    @Query(
        """
        SELECT * FROM payment
        WHERE tenant_id = :tenantId AND transaction_id = :transactionId
        ORDER BY recorded_at ASC, id ASC
        """
    )
    suspend fun getPaymentsByTransaction(
        tenantId: String,
        transactionId: String
    ): List<PaymentEntity>

    @Query(
        """
        SELECT * FROM discount_application
        WHERE tenant_id = :tenantId AND transaction_id = :transactionId
        ORDER BY created_at ASC, id ASC
        """
    )
    suspend fun getDiscountApplicationsByTransaction(
        tenantId: String,
        transactionId: String
    ): List<DiscountApplicationEntity>

    // --- Inventory & Usage Approvals ---
    @Query(
        """
        SELECT * FROM inventory_item
        WHERE tenant_id = :tenantId
          AND inventory_category = 'METANOL'
          AND unit_type = 'ML'
          AND is_active = 1
        ORDER BY created_at ASC, id ASC
        """
    )
    suspend fun getActiveMethanolItems(tenantId: String): List<InventoryItemEntity>

    @Query(
        """
        SELECT * FROM cashier_usage_limit
        WHERE tenant_id = :tenantId AND is_active = 1
        """
    )
    suspend fun getActiveCashierUsageLimits(tenantId: String): List<CashierUsageLimitEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertStockUsageApproval(approval: StockUsageApprovalEntity)

    @Query(
        """
        SELECT * FROM stock_usage_approval
        WHERE tenant_id = :tenantId AND id = :approvalId
        LIMIT 1
        """
    )
    suspend fun getStockUsageApprovalById(
        tenantId: String,
        approvalId: String
    ): StockUsageApprovalEntity?

    @Query(
        """
        SELECT * FROM stock_usage_approval
        WHERE tenant_id = :tenantId
          AND cashier_user_id = :cashierUserId
          AND inventory_item_id = :inventoryItemId
        ORDER BY created_at DESC, id ASC
        """
    )
    suspend fun getStockUsageApprovalsForCashierItem(
        tenantId: String,
        cashierUserId: String,
        inventoryItemId: String
    ): List<StockUsageApprovalEntity>

    @Query(
        """
        SELECT * FROM stock_usage_approval
        WHERE tenant_id = :tenantId
          AND status = 'PENDING'
        ORDER BY created_at DESC, id ASC
        """
    )
    suspend fun getPendingStockUsageApprovals(tenantId: String): List<StockUsageApprovalEntity>

    @Query(
        """
        UPDATE stock_usage_approval
        SET status = :status,
            decided_by = :decidedBy,
            decided_at = :decidedAt,
            reason = COALESCE(:reason, reason)
        WHERE tenant_id = :tenantId AND id = :approvalId
        """
    )
    suspend fun updateStockUsageApprovalDecision(
        tenantId: String,
        approvalId: String,
        status: String,
        decidedBy: String,
        decidedAt: Long,
        reason: String?
    ): Int
}
