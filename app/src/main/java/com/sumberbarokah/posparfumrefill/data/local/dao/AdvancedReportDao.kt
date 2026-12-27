package com.sumberbarokah.posparfumrefill.data.local.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Query

data class SalesPeriodAggregateRow(
    @ColumnInfo(name = "settled_count") val settledCount: Int,
    @ColumnInfo(name = "gross_sales_sum") val grossSalesSum: Long,
    @ColumnInfo(name = "discount_total_sum") val discountTotalSum: Long
)

data class RefundPeriodAggregateRow(
    @ColumnInfo(name = "refund_count") val refundCount: Int,
    @ColumnInfo(name = "refund_total_sum") val refundTotalSum: Long
)

data class PurchaseCorrectionAggregateRow(
    @ColumnInfo(name = "correction_count") val correctionCount: Int,
    @ColumnInfo(name = "consumed_cogs_delta_sum") val consumedCogsDeltaSum: Long,
    @ColumnInfo(name = "remaining_inventory_delta_sum") val remainingInventoryDeltaSum: Long
)

data class CashOutCategoryTotalRow(
    @ColumnInfo(name = "category") val category: String,
    @ColumnInfo(name = "total_amount") val totalAmount: Long
)

data class StockCategoryTotalRow(
    @ColumnInfo(name = "inventory_category") val inventoryCategory: String,
    @ColumnInfo(name = "item_count") val itemCount: Int,
    @ColumnInfo(name = "out_of_stock_count") val outOfStockCount: Int,
    @ColumnInfo(name = "total_remaining_qty") val totalRemainingQty: Long,
    @ColumnInfo(name = "total_value") val totalValue: Long,
    @ColumnInfo(name = "active_batch_count") val activeBatchCount: Int
)

data class StockItemSnapshotRow(
    @ColumnInfo(name = "inventory_item_id") val inventoryItemId: String,
    @ColumnInfo(name = "item_name") val itemName: String,
    @ColumnInfo(name = "inventory_category") val inventoryCategory: String,
    @ColumnInfo(name = "unit_type") val unitType: String,
    @ColumnInfo(name = "remaining_qty") val remainingQty: Long,
    @ColumnInfo(name = "remaining_value") val remainingValue: Long,
    @ColumnInfo(name = "active_batch_count") val activeBatchCount: Int,
    @ColumnInfo(name = "expired_batch_count") val expiredBatchCount: Int,
    @ColumnInfo(name = "expiring_soon_batch_count") val expiringSoonBatchCount: Int,
    @ColumnInfo(name = "earliest_expiry") val earliestExpiry: Long?
)

data class NonSaleMovementRow(
    @ColumnInfo(name = "movement_type") val movementType: String,
    @ColumnInfo(name = "reason_category") val reasonCategory: String,
    @ColumnInfo(name = "entry_count") val entryCount: Int,
    @ColumnInfo(name = "total_quantity") val totalQuantity: Long,
    @ColumnInfo(name = "total_cost") val totalCost: Long
)

data class AromaPerformanceRow(
    @ColumnInfo(name = "inventory_item_id") val inventoryItemId: String,
    @ColumnInfo(name = "item_name") val itemName: String,
    @ColumnInfo(name = "product_id") val productId: String?,
    @ColumnInfo(name = "gross_ml") val grossMl: Long,
    @ColumnInfo(name = "net_ml") val netMl: Long,
    @ColumnInfo(name = "gross_billed") val grossBilled: Long,
    @ColumnInfo(name = "net_billed") val netBilled: Long,
    @ColumnInfo(name = "tx_count") val txCount: Int,
    @ColumnInfo(name = "remaining_ml") val remainingMl: Long,
    @ColumnInfo(name = "remaining_value") val remainingValue: Long
)

data class ProductPerformanceRow(
    @ColumnInfo(name = "product_id") val productId: String?,
    @ColumnInfo(name = "item_name") val itemName: String,
    @ColumnInfo(name = "item_type") val itemType: String,
    @ColumnInfo(name = "unit_type") val unitType: String,
    @ColumnInfo(name = "gross_qty") val grossQty: Long,
    @ColumnInfo(name = "refunded_qty") val refundedQty: Long,
    @ColumnInfo(name = "gross_net_sales") val grossNetSales: Long,
    @ColumnInfo(name = "refunded_amount") val refundedAmount: Long,
    @ColumnInfo(name = "tx_count") val txCount: Int
)

data class SlowMovingStockRow(
    @ColumnInfo(name = "inventory_item_id") val inventoryItemId: String,
    @ColumnInfo(name = "item_name") val itemName: String,
    @ColumnInfo(name = "inventory_category") val inventoryCategory: String,
    @ColumnInfo(name = "unit_type") val unitType: String,
    @ColumnInfo(name = "remaining_qty") val remainingQty: Long,
    @ColumnInfo(name = "remaining_value") val remainingValue: Long,
    @ColumnInfo(name = "net_moved_in_period") val netMovedInPeriod: Long,
    @ColumnInfo(name = "last_sale_at") val lastSaleAt: Long?
)

data class DeadStockAggregateRow(
    @ColumnInfo(name = "dead_stock_count") val deadStockCount: Int,
    @ColumnInfo(name = "dead_stock_value") val deadStockValue: Long
)

data class ExpiryBucketAggregateRow(
    @ColumnInfo(name = "bucket") val bucket: String,
    @ColumnInfo(name = "batch_count") val batchCount: Int,
    @ColumnInfo(name = "total_value") val totalValue: Long
)

data class ExpiryBatchRow(
    @ColumnInfo(name = "batch_id") val batchId: String,
    @ColumnInfo(name = "inventory_item_id") val inventoryItemId: String,
    @ColumnInfo(name = "item_name") val itemName: String,
    @ColumnInfo(name = "inventory_category") val inventoryCategory: String,
    @ColumnInfo(name = "unit_type") val unitType: String,
    @ColumnInfo(name = "remaining_quantity") val remainingQuantity: Int,
    @ColumnInfo(name = "remaining_cost") val remainingCost: Long,
    @ColumnInfo(name = "received_at") val receivedAt: Long,
    @ColumnInfo(name = "expiry_date") val expiryDate: Long?
)

data class RepeatPurchaseAggregateRow(
    @ColumnInfo(name = "registered_orders") val registeredOrders: Int,
    @ColumnInfo(name = "unique_customers") val uniqueCustomers: Int,
    @ColumnInfo(name = "single_order_customers") val singleOrderCustomers: Int,
    @ColumnInfo(name = "repeat_customers") val repeatCustomers: Int,
    @ColumnInfo(name = "repeat_revenue") val repeatRevenue: Long,
    @ColumnInfo(name = "total_registered_revenue") val totalRegisteredRevenue: Long
)

data class RepeatCustomerRow(
    @ColumnInfo(name = "customer_id") val customerId: String,
    @ColumnInfo(name = "member_number") val memberNumber: String,
    @ColumnInfo(name = "customer_name") val customerName: String,
    @ColumnInfo(name = "order_count") val orderCount: Int,
    @ColumnInfo(name = "net_spent") val netSpent: Long,
    @ColumnInfo(name = "first_order_at") val firstOrderAt: Long,
    @ColumnInfo(name = "last_order_at") val lastOrderAt: Long
)

data class ReorderCandidateRow(
    @ColumnInfo(name = "inventory_item_id") val inventoryItemId: String,
    @ColumnInfo(name = "item_name") val itemName: String,
    @ColumnInfo(name = "inventory_category") val inventoryCategory: String,
    @ColumnInfo(name = "unit_type") val unitType: String,
    @ColumnInfo(name = "remaining_qty") val remainingQty: Long,
    @ColumnInfo(name = "consumed_in_period") val consumedInPeriod: Long
)

data class TrappedCapitalPartitionRow(
    @ColumnInfo(name = "total_value") val totalValue: Long,
    @ColumnInfo(name = "expired_cost") val expiredCost: Long,
    @ColumnInfo(name = "expired_batch_count") val expiredBatchCount: Int,
    @ColumnInfo(name = "expiring_soon_cost") val expiringSoonCost: Long,
    @ColumnInfo(name = "expiring_soon_batch_count") val expiringSoonBatchCount: Int,
    @ColumnInfo(name = "slow_moving_cost") val slowMovingCost: Long,
    @ColumnInfo(name = "slow_moving_batch_count") val slowMovingBatchCount: Int,
    @ColumnInfo(name = "healthy_cost") val healthyCost: Long,
    @ColumnInfo(name = "healthy_batch_count") val healthyBatchCount: Int
)

/**
 * DAO agregasi SQLite khusus T14/T23.
 * Seluruh perhitungan berjalan di engine SQLite menggunakan SUM/COUNT/GROUP BY/LIMIT
 * agar riwayat transaksi penuh tidak dimuat ke RAM (target perangkat 4 GB).
 * Tidak mengubah skema tabel v14.
 */
@Dao
interface AdvancedReportDao {

    @Query(
        """
        SELECT COUNT(*) AS settled_count,
               COALESCE(SUM(gross_total), 0) AS gross_sales_sum,
               COALESCE(SUM(discount_total), 0) AS discount_total_sum
        FROM sale_transaction
        WHERE tenant_id = :tenantId
          AND status != 'CANCELLED'
          AND settled_at >= :startAt
          AND settled_at <= :endAt
        """
    )
    suspend fun getSalesPeriodAggregate(
        tenantId: String,
        startAt: Long,
        endAt: Long
    ): SalesPeriodAggregateRow

    @Query(
        """
        SELECT COUNT(*)
        FROM sale_transaction
        WHERE tenant_id = :tenantId
          AND status = 'CANCELLED'
          AND settled_at >= :startAt
          AND settled_at <= :endAt
        """
    )
    suspend fun countCancelledSalesInPeriod(
        tenantId: String,
        startAt: Long,
        endAt: Long
    ): Int

    @Query(
        """
        SELECT COUNT(*)
        FROM sale_transaction
        WHERE tenant_id = :tenantId
          AND customer_id IS NULL
          AND status != 'CANCELLED'
          AND settled_at >= :startAt
          AND settled_at <= :endAt
        """
    )
    suspend fun countWalkInSalesInPeriod(
        tenantId: String,
        startAt: Long,
        endAt: Long
    ): Int

    @Query(
        """
        SELECT COUNT(*) AS refund_count,
               COALESCE(SUM(total_amount), 0) AS refund_total_sum
        FROM refund
        WHERE tenant_id = :tenantId
          AND refunded_at >= :startAt
          AND refunded_at <= :endAt
          AND status NOT IN ('CANCELLED', 'REJECTED', 'VOIDED')
        """
    )
    suspend fun getRefundPeriodAggregate(
        tenantId: String,
        startAt: Long,
        endAt: Long
    ): RefundPeriodAggregateRow

    @Query(
        """
        SELECT COUNT(*)
        FROM refund
        WHERE tenant_id = :tenantId
          AND refunded_at >= :startAt
          AND refunded_at <= :endAt
          AND status IN ('CANCELLED', 'REJECTED', 'VOIDED')
        """
    )
    suspend fun countVoidedRefundsInPeriod(
        tenantId: String,
        startAt: Long,
        endAt: Long
    ): Int

    @Query(
        """
        SELECT DISTINCT r.id
        FROM refund r
        INNER JOIN refund_line rl
            ON rl.tenant_id = r.tenant_id AND rl.refund_id = r.id
        WHERE r.tenant_id = :tenantId
          AND r.refunded_at >= :startAt
          AND r.refunded_at <= :endAt
          AND r.status NOT IN ('CANCELLED', 'REJECTED', 'VOIDED')
          AND rl.restock_approved = 1
          AND rl.restock_quantity > 0
        """
    )
    suspend fun getRestockRefundIdsInPeriod(
        tenantId: String,
        startAt: Long,
        endAt: Long
    ): List<String>

    @Query(
        """
        SELECT COALESCE(SUM(sba.allocated_cost_total), 0)
        FROM stock_batch_allocation sba
        INNER JOIN inventory_ledger il
            ON il.tenant_id = sba.tenant_id AND il.id = sba.inventory_ledger_id
        WHERE sba.tenant_id = :tenantId
          AND il.movement_type IN ('SALE_OUT', 'REFILL_USE', 'WASH_USE')
          AND (
              (il.reference_type = 'SALE_LINE' AND EXISTS (
                  SELECT 1 FROM sale_line sl
                  INNER JOIN sale_transaction st
                      ON st.tenant_id = sl.tenant_id AND st.id = sl.transaction_id
                  WHERE sl.tenant_id = :tenantId
                    AND sl.id = il.reference_id
                    AND st.status != 'CANCELLED'
                    AND st.settled_at >= :startAt
                    AND st.settled_at <= :endAt
              ))
              OR
              (il.reference_type = 'SALE_LINE_COMPONENT' AND EXISTS (
                  SELECT 1 FROM sale_line_component slc
                  INNER JOIN sale_line sl
                      ON sl.tenant_id = slc.tenant_id AND sl.id = slc.sale_line_id
                  INNER JOIN sale_transaction st
                      ON st.tenant_id = sl.tenant_id AND st.id = sl.transaction_id
                  WHERE slc.tenant_id = :tenantId
                    AND slc.id = il.reference_id
                    AND st.status != 'CANCELLED'
                    AND st.settled_at >= :startAt
                    AND st.settled_at <= :endAt
              ))
              OR
              (il.reference_type = 'SALE_LINE_SERVICE' AND EXISTS (
                  SELECT 1 FROM sale_line_service sls
                  INNER JOIN sale_line sl
                      ON sl.tenant_id = sls.tenant_id AND sl.id = sls.sale_line_id
                  INNER JOIN sale_transaction st
                      ON st.tenant_id = sl.tenant_id AND st.id = sl.transaction_id
                  WHERE sls.tenant_id = :tenantId
                    AND sls.id = il.reference_id
                    AND st.status != 'CANCELLED'
                    AND st.settled_at >= :startAt
                    AND st.settled_at <= :endAt
              ))
          )
        """
    )
    suspend fun sumSaleFifoAllocatedCostInPeriod(
        tenantId: String,
        startAt: Long,
        endAt: Long
    ): Long

    @Query(
        """
        SELECT (
            SELECT COUNT(*)
            FROM purchase_correction
            WHERE tenant_id = :tenantId
              AND status = 'APPLIED'
              AND applied_at IS NOT NULL
              AND applied_at >= :startAt
              AND applied_at <= :endAt
        ) AS correction_count,
        COALESCE(SUM(pcl.consumed_cogs_delta), 0) AS consumed_cogs_delta_sum,
        COALESCE(SUM(pcl.remaining_inventory_value_delta), 0) AS remaining_inventory_delta_sum
        FROM purchase_correction_line pcl
        INNER JOIN purchase_correction pc
            ON pc.tenant_id = pcl.tenant_id AND pc.id = pcl.purchase_correction_id
        WHERE pcl.tenant_id = :tenantId
          AND pc.status = 'APPLIED'
          AND pc.applied_at IS NOT NULL
          AND pc.applied_at >= :startAt
          AND pc.applied_at <= :endAt
        """
    )
    suspend fun getAppliedPurchaseCorrectionAggregate(
        tenantId: String,
        startAt: Long,
        endAt: Long
    ): PurchaseCorrectionAggregateRow

    @Query(
        """
        SELECT category, COALESCE(SUM(amount), 0) AS total_amount
        FROM cash_movement
        WHERE tenant_id = :tenantId
          AND direction = 'OUT'
          AND occurred_at >= :startAt
          AND occurred_at <= :endAt
        GROUP BY category
        """
    )
    suspend fun getCashOutCategoryTotalsInPeriod(
        tenantId: String,
        startAt: Long,
        endAt: Long
    ): List<CashOutCategoryTotalRow>

    @Query(
        """
        SELECT COALESCE(SUM(remaining_acquisition_cost_total), 0)
        FROM inventory_batch
        WHERE tenant_id = :tenantId
        """
    )
    suspend fun sumInventoryRemainingCost(tenantId: String): Long

    @Query(
        """
        SELECT COUNT(*)
        FROM inventory_item
        WHERE tenant_id = :tenantId
          AND is_active = 1
          AND id NOT LIKE '__recipe_generic_seed__%'
        """
    )
    suspend fun countActiveNonGenericInventoryItems(tenantId: String): Int

    @Query(
        """
        SELECT COALESCE(SUM(sba.allocated_cost_total), 0)
        FROM stock_batch_allocation sba
        INNER JOIN inventory_ledger il
            ON il.tenant_id = sba.tenant_id AND il.id = sba.inventory_ledger_id
        WHERE sba.tenant_id = :tenantId
          AND il.movement_type IN (:movementTypes)
          AND il.occurred_at >= :startAt
          AND il.occurred_at <= :endAt
        """
    )
    suspend fun sumAllocatedCostByMovementTypes(
        tenantId: String,
        startAt: Long,
        endAt: Long,
        movementTypes: List<String>
    ): Long

    @Query(
        """
        SELECT COALESCE(SUM(sa.acquisition_cost_total), 0)
        FROM stock_adjustment sa
        INNER JOIN inventory_ledger il
            ON il.tenant_id = sa.tenant_id AND il.id = sa.ledger_id
        WHERE sa.tenant_id = :tenantId
          AND il.movement_type = 'ADJUSTMENT_IN'
          AND il.occurred_at >= :startAt
          AND il.occurred_at <= :endAt
        """
    )
    suspend fun sumAdjustmentInCostInPeriod(
        tenantId: String,
        startAt: Long,
        endAt: Long
    ): Long

    @Query(
        """
        SELECT COUNT(*)
        FROM inventory_ledger
        WHERE tenant_id = :tenantId
          AND movement_type = :movementType
          AND occurred_at >= :startAt
          AND occurred_at <= :endAt
        """
    )
    suspend fun countLedgerMovementsByType(
        tenantId: String,
        startAt: Long,
        endAt: Long,
        movementType: String
    ): Int

    @Query(
        """
        SELECT (
            (SELECT COUNT(*) FROM sale_transaction WHERE tenant_id = :tenantId) +
            (SELECT COUNT(*) FROM inventory_batch WHERE tenant_id = :tenantId) +
            (SELECT COUNT(*) FROM cash_movement WHERE tenant_id = :tenantId) +
            (SELECT COUNT(*) FROM refund WHERE tenant_id = :tenantId) +
            (SELECT COUNT(*) FROM stock_adjustment WHERE tenant_id = :tenantId) +
            (SELECT COUNT(*) FROM non_sale_stock_out WHERE tenant_id = :tenantId)
        )
        """
    )
    suspend fun countTotalOperationalRecords(tenantId: String): Int

    @Query(
        """
        SELECT ii.inventory_category AS inventory_category,
               COUNT(*) AS item_count,
               SUM(CASE WHEN COALESCE(b.rem_qty, 0) <= 0 THEN 1 ELSE 0 END) AS out_of_stock_count,
               COALESCE(SUM(COALESCE(b.rem_qty, 0)), 0) AS total_remaining_qty,
               COALESCE(SUM(COALESCE(b.rem_cost, 0)), 0) AS total_value,
               COALESCE(SUM(COALESCE(b.batch_cnt, 0)), 0) AS active_batch_count
        FROM inventory_item ii
        LEFT JOIN (
            SELECT inventory_item_id,
                   SUM(remaining_quantity) AS rem_qty,
                   SUM(remaining_acquisition_cost_total) AS rem_cost,
                   SUM(CASE WHEN remaining_quantity > 0 THEN 1 ELSE 0 END) AS batch_cnt
            FROM inventory_batch
            WHERE tenant_id = :tenantId
            GROUP BY inventory_item_id
        ) b ON b.inventory_item_id = ii.id
        WHERE ii.tenant_id = :tenantId
          AND ii.is_active = 1
          AND ii.id NOT LIKE '__recipe_generic_seed__%'
        GROUP BY ii.inventory_category
        ORDER BY total_value DESC, ii.inventory_category ASC
        """
    )
    suspend fun getStockCategoryTotals(tenantId: String): List<StockCategoryTotalRow>

    @Query(
        """
        SELECT ii.id AS inventory_item_id,
               ii.item_name AS item_name,
               ii.inventory_category AS inventory_category,
               ii.unit_type AS unit_type,
               COALESCE(b.rem_qty, 0) AS remaining_qty,
               COALESCE(b.rem_cost, 0) AS remaining_value,
               COALESCE(b.batch_cnt, 0) AS active_batch_count,
               COALESCE(b.expired_cnt, 0) AS expired_batch_count,
               COALESCE(b.expiring_soon_cnt, 0) AS expiring_soon_batch_count,
               b.earliest_expiry AS earliest_expiry
        FROM inventory_item ii
        LEFT JOIN (
            SELECT inventory_item_id,
                   SUM(remaining_quantity) AS rem_qty,
                   SUM(remaining_acquisition_cost_total) AS rem_cost,
                   SUM(CASE WHEN remaining_quantity > 0 THEN 1 ELSE 0 END) AS batch_cnt,
                   SUM(CASE WHEN remaining_quantity > 0 AND expiry_date IS NOT NULL AND expiry_date < :asOfEpochMillis THEN 1 ELSE 0 END) AS expired_cnt,
                   SUM(CASE WHEN remaining_quantity > 0 AND expiry_date IS NOT NULL AND expiry_date >= :asOfEpochMillis AND expiry_date <= :warningCutoffEpochMillis THEN 1 ELSE 0 END) AS expiring_soon_cnt,
                   MIN(CASE WHEN remaining_quantity > 0 AND expiry_date IS NOT NULL THEN expiry_date ELSE NULL END) AS earliest_expiry
            FROM inventory_batch
            WHERE tenant_id = :tenantId
            GROUP BY inventory_item_id
        ) b ON b.inventory_item_id = ii.id
        WHERE ii.tenant_id = :tenantId
          AND ii.is_active = 1
          AND ii.id NOT LIKE '__recipe_generic_seed__%'
        ORDER BY remaining_value DESC, remaining_qty DESC, ii.item_name ASC
        LIMIT :limit
        """
    )
    suspend fun getTopValueStockItems(
        tenantId: String,
        asOfEpochMillis: Long,
        warningCutoffEpochMillis: Long,
        limit: Int
    ): List<StockItemSnapshotRow>

    @Query(
        """
        SELECT il.movement_type AS movement_type,
               COALESCE(il.reason_category, 'OTHER') AS reason_category,
               COUNT(*) AS entry_count,
               COALESCE(SUM(ABS(il.quantity_delta)), 0) AS total_quantity,
               COALESCE(SUM(
                   CASE
                       WHEN il.movement_type = 'ADJUSTMENT_IN' THEN COALESCE(sa.acquisition_cost_total, 0)
                       ELSE COALESCE(alloc.cost_sum, 0)
                   END
               ), 0) AS total_cost
        FROM inventory_ledger il
        LEFT JOIN (
            SELECT inventory_ledger_id,
                   SUM(allocated_cost_total) AS cost_sum
            FROM stock_batch_allocation
            WHERE tenant_id = :tenantId
            GROUP BY inventory_ledger_id
        ) alloc ON alloc.inventory_ledger_id = il.id
        LEFT JOIN stock_adjustment sa
            ON sa.tenant_id = il.tenant_id AND sa.ledger_id = il.id
        WHERE il.tenant_id = :tenantId
          AND il.movement_type IN ('ADJUSTMENT_OUT', 'NON_SALE_OUT', 'ADJUSTMENT_IN')
          AND il.occurred_at >= :startAt
          AND il.occurred_at <= :endAt
        GROUP BY il.movement_type, COALESCE(il.reason_category, 'OTHER')
        ORDER BY total_cost DESC, entry_count DESC
        LIMIT :limit
        """
    )
    suspend fun getNonSaleMovementsBreakdown(
        tenantId: String,
        startAt: Long,
        endAt: Long,
        limit: Int
    ): List<NonSaleMovementRow>

    @Query(
        """
        SELECT slc.inventory_item_id AS inventory_item_id,
               COALESCE(ii.item_name, slc.component_name_snapshot) AS item_name,
               ii.product_id AS product_id,
               COALESCE(SUM(slc.quantity_ml), 0) AS gross_ml,
               COALESCE(SUM(
                   CASE
                       WHEN sl.quantity <= 0 OR COALESCE(rf.refunded_qty, 0) >= sl.quantity THEN 0
                       WHEN COALESCE(rf.refunded_qty, 0) <= 0 THEN slc.quantity_ml
                       ELSE CAST((slc.quantity_ml * (sl.quantity - rf.refunded_qty) + sl.quantity / 2) / sl.quantity AS INTEGER)
                   END
               ), 0) AS net_ml,
               COALESCE(SUM(slc.billed_amount), 0) AS gross_billed,
               COALESCE(SUM(
                   CASE
                       WHEN sl.quantity <= 0 OR COALESCE(rf.refunded_qty, 0) >= sl.quantity THEN 0
                       WHEN COALESCE(rf.refunded_qty, 0) <= 0 THEN slc.billed_amount
                       ELSE CAST((slc.billed_amount * (sl.quantity - rf.refunded_qty) + sl.quantity / 2) / sl.quantity AS INTEGER)
                   END
               ), 0) AS net_billed,
               COUNT(DISTINCT st.id) AS tx_count,
               COALESCE(stk.rem_qty, 0) AS remaining_ml,
               COALESCE(stk.rem_cost, 0) AS remaining_value
        FROM sale_line_component slc
        INNER JOIN sale_line sl
            ON sl.tenant_id = slc.tenant_id AND sl.id = slc.sale_line_id
        INNER JOIN sale_transaction st
            ON st.tenant_id = sl.tenant_id AND st.id = sl.transaction_id
        INNER JOIN inventory_item ii
            ON ii.tenant_id = slc.tenant_id AND ii.id = slc.inventory_item_id
        LEFT JOIN (
            SELECT rl.sale_line_id AS sale_line_id,
                   SUM(rl.quantity) AS refunded_qty
            FROM refund_line rl
            INNER JOIN refund r
                ON r.tenant_id = rl.tenant_id AND r.id = rl.refund_id
            WHERE rl.tenant_id = :tenantId
              AND r.status NOT IN ('CANCELLED', 'REJECTED', 'VOIDED')
            GROUP BY rl.sale_line_id
        ) rf ON rf.sale_line_id = sl.id
        LEFT JOIN (
            SELECT inventory_item_id,
                   SUM(remaining_quantity) AS rem_qty,
                   SUM(remaining_acquisition_cost_total) AS rem_cost
            FROM inventory_batch
            WHERE tenant_id = :tenantId
            GROUP BY inventory_item_id
        ) stk ON stk.inventory_item_id = slc.inventory_item_id
        WHERE slc.tenant_id = :tenantId
          AND st.status != 'CANCELLED'
          AND st.settled_at >= :startAt
          AND st.settled_at <= :endAt
          AND ii.inventory_category = 'SEED'
          AND ii.id NOT LIKE '__recipe_generic_seed__%'
        GROUP BY slc.inventory_item_id, COALESCE(ii.item_name, slc.component_name_snapshot), ii.product_id, stk.rem_qty, stk.rem_cost
        HAVING net_ml > 0 OR gross_ml > 0
        ORDER BY net_ml DESC, net_billed DESC, item_name ASC
        LIMIT :limit
        """
    )
    suspend fun getBestSellingAromasInPeriod(
        tenantId: String,
        startAt: Long,
        endAt: Long,
        limit: Int
    ): List<AromaPerformanceRow>

    @Query(
        """
        SELECT slc.inventory_item_id AS inventory_item_id,
               COALESCE(ii.item_name, slc.component_name_snapshot) AS item_name,
               ii.product_id AS product_id,
               COALESCE(SUM(slc.quantity_ml), 0) AS gross_ml,
               COALESCE(SUM(
                   CASE
                       WHEN sl.quantity <= 0 OR COALESCE(rf.refunded_qty, 0) >= sl.quantity THEN 0
                       WHEN COALESCE(rf.refunded_qty, 0) <= 0 THEN slc.quantity_ml
                       ELSE CAST((slc.quantity_ml * (sl.quantity - rf.refunded_qty) + sl.quantity / 2) / sl.quantity AS INTEGER)
                   END
               ), 0) AS net_ml,
               COALESCE(SUM(slc.billed_amount), 0) AS gross_billed,
               COALESCE(SUM(
                   CASE
                       WHEN sl.quantity <= 0 OR COALESCE(rf.refunded_qty, 0) >= sl.quantity THEN 0
                       WHEN COALESCE(rf.refunded_qty, 0) <= 0 THEN slc.billed_amount
                       ELSE CAST((slc.billed_amount * (sl.quantity - rf.refunded_qty) + sl.quantity / 2) / sl.quantity AS INTEGER)
                   END
               ), 0) AS net_billed,
               COUNT(DISTINCT st.id) AS tx_count,
               COALESCE(stk.rem_qty, 0) AS remaining_ml,
               COALESCE(stk.rem_cost, 0) AS remaining_value
        FROM sale_line_component slc
        INNER JOIN sale_line sl
            ON sl.tenant_id = slc.tenant_id AND sl.id = slc.sale_line_id
        INNER JOIN sale_transaction st
            ON st.tenant_id = sl.tenant_id AND st.id = sl.transaction_id
        INNER JOIN inventory_item ii
            ON ii.tenant_id = slc.tenant_id AND ii.id = slc.inventory_item_id
        LEFT JOIN (
            SELECT rl.sale_line_id AS sale_line_id,
                   SUM(rl.quantity) AS refunded_qty
            FROM refund_line rl
            INNER JOIN refund r
                ON r.tenant_id = rl.tenant_id AND r.id = rl.refund_id
            WHERE rl.tenant_id = :tenantId
              AND r.status NOT IN ('CANCELLED', 'REJECTED', 'VOIDED')
            GROUP BY rl.sale_line_id
        ) rf ON rf.sale_line_id = sl.id
        LEFT JOIN (
            SELECT inventory_item_id,
                   SUM(remaining_quantity) AS rem_qty,
                   SUM(remaining_acquisition_cost_total) AS rem_cost
            FROM inventory_batch
            WHERE tenant_id = :tenantId
            GROUP BY inventory_item_id
        ) stk ON stk.inventory_item_id = slc.inventory_item_id
        WHERE slc.tenant_id = :tenantId
          AND st.status != 'CANCELLED'
          AND st.settled_at >= :startAt
          AND st.settled_at <= :endAt
          AND ii.inventory_category = 'SEED'
          AND ii.id NOT LIKE '__recipe_generic_seed__%'
        GROUP BY slc.inventory_item_id, COALESCE(ii.item_name, slc.component_name_snapshot), ii.product_id, stk.rem_qty, stk.rem_cost
        HAVING net_ml > 0
        ORDER BY net_ml ASC, net_billed ASC, item_name ASC
        LIMIT :limit
        """
    )
    suspend fun getSlowMovingAromasInPeriod(
        tenantId: String,
        startAt: Long,
        endAt: Long,
        limit: Int
    ): List<AromaPerformanceRow>

    @Query(
        """
        SELECT COALESCE(SUM(
            CASE
                WHEN sl.quantity <= 0 OR COALESCE(rf.refunded_qty, 0) >= sl.quantity THEN 0
                WHEN COALESCE(rf.refunded_qty, 0) <= 0 THEN slc.quantity_ml
                ELSE CAST((slc.quantity_ml * (sl.quantity - rf.refunded_qty) + sl.quantity / 2) / sl.quantity AS INTEGER)
            END
        ), 0)
        FROM sale_line_component slc
        INNER JOIN sale_line sl
            ON sl.tenant_id = slc.tenant_id AND sl.id = slc.sale_line_id
        INNER JOIN sale_transaction st
            ON st.tenant_id = sl.tenant_id AND st.id = sl.transaction_id
        INNER JOIN inventory_item ii
            ON ii.tenant_id = slc.tenant_id AND ii.id = slc.inventory_item_id
        LEFT JOIN (
            SELECT rl.sale_line_id AS sale_line_id,
                   SUM(rl.quantity) AS refunded_qty
            FROM refund_line rl
            INNER JOIN refund r
                ON r.tenant_id = rl.tenant_id AND r.id = rl.refund_id
            WHERE rl.tenant_id = :tenantId
              AND r.status NOT IN ('CANCELLED', 'REJECTED', 'VOIDED')
            GROUP BY rl.sale_line_id
        ) rf ON rf.sale_line_id = sl.id
        WHERE slc.tenant_id = :tenantId
          AND st.status != 'CANCELLED'
          AND st.settled_at >= :startAt
          AND st.settled_at <= :endAt
          AND ii.inventory_category = 'SEED'
          AND ii.id NOT LIKE '__recipe_generic_seed__%'
        """
    )
    suspend fun sumNetAromaVolumeMlInPeriod(
        tenantId: String,
        startAt: Long,
        endAt: Long
    ): Long

    @Query(
        """
        SELECT sl.product_id AS product_id,
               sl.item_name_snapshot AS item_name,
               sl.item_type AS item_type,
               sl.unit_type AS unit_type,
               COALESCE(SUM(sl.quantity), 0) AS gross_qty,
               COALESCE(SUM(COALESCE(rf.refunded_qty, 0)), 0) AS refunded_qty,
               COALESCE(SUM(sl.net_total), 0) AS gross_net_sales,
               COALESCE(SUM(COALESCE(rf.refunded_amount, 0)), 0) AS refunded_amount,
               COUNT(DISTINCT st.id) AS tx_count
        FROM sale_line sl
        INNER JOIN sale_transaction st
            ON st.tenant_id = sl.tenant_id AND st.id = sl.transaction_id
        LEFT JOIN (
            SELECT rl.sale_line_id AS sale_line_id,
                   SUM(rl.quantity) AS refunded_qty,
                   SUM(rl.refund_amount) AS refunded_amount
            FROM refund_line rl
            INNER JOIN refund r
                ON r.tenant_id = rl.tenant_id AND r.id = rl.refund_id
            WHERE rl.tenant_id = :tenantId
              AND r.status NOT IN ('CANCELLED', 'REJECTED', 'VOIDED')
            GROUP BY rl.sale_line_id
        ) rf ON rf.sale_line_id = sl.id
        WHERE sl.tenant_id = :tenantId
          AND st.status != 'CANCELLED'
          AND st.settled_at >= :startAt
          AND st.settled_at <= :endAt
          AND sl.item_type != 'REFILL'
        GROUP BY sl.product_id, sl.item_name_snapshot, sl.item_type, sl.unit_type
        ORDER BY (COALESCE(SUM(sl.quantity), 0) - COALESCE(SUM(COALESCE(rf.refunded_qty, 0)), 0)) DESC,
                 (COALESCE(SUM(sl.net_total), 0) - COALESCE(SUM(COALESCE(rf.refunded_amount, 0)), 0)) DESC,
                 sl.item_name_snapshot ASC
        LIMIT :limit
        """
    )
    suspend fun getBestSellingProductsInPeriod(
        tenantId: String,
        startAt: Long,
        endAt: Long,
        limit: Int
    ): List<ProductPerformanceRow>

    @Query(
        """
        SELECT COALESCE(SUM(MAX(0, sl.quantity - COALESCE(rf.refunded_qty, 0))), 0)
        FROM sale_line sl
        INNER JOIN sale_transaction st
            ON st.tenant_id = sl.tenant_id AND st.id = sl.transaction_id
        LEFT JOIN (
            SELECT rl.sale_line_id AS sale_line_id,
                   SUM(rl.quantity) AS refunded_qty
            FROM refund_line rl
            INNER JOIN refund r
                ON r.tenant_id = rl.tenant_id AND r.id = rl.refund_id
            WHERE rl.tenant_id = :tenantId
              AND r.status NOT IN ('CANCELLED', 'REJECTED', 'VOIDED')
            GROUP BY rl.sale_line_id
        ) rf ON rf.sale_line_id = sl.id
        WHERE sl.tenant_id = :tenantId
          AND st.status != 'CANCELLED'
          AND st.settled_at >= :startAt
          AND st.settled_at <= :endAt
          AND sl.item_type != 'REFILL'
        """
    )
    suspend fun sumNetProductUnitsInPeriod(
        tenantId: String,
        startAt: Long,
        endAt: Long
    ): Long

    @Query(
        """
        SELECT COUNT(*) AS dead_stock_count,
               COALESCE(SUM(COALESCE(stk.rem_cost, 0)), 0) AS dead_stock_value
        FROM inventory_item ii
        INNER JOIN (
            SELECT inventory_item_id,
                   SUM(remaining_quantity) AS rem_qty,
                   SUM(remaining_acquisition_cost_total) AS rem_cost
            FROM inventory_batch
            WHERE tenant_id = :tenantId
            GROUP BY inventory_item_id
            HAVING rem_qty > 0
        ) stk ON stk.inventory_item_id = ii.id
        LEFT JOIN (
            SELECT inventory_item_id,
                   SUM(CASE WHEN movement_type IN ('SALE_OUT', 'REFILL_USE', 'WASH_USE') THEN ABS(quantity_delta)
                            WHEN movement_type = 'REFUND_RETURN' THEN -quantity_delta
                            ELSE 0 END) AS net_moved
            FROM inventory_ledger
            WHERE tenant_id = :tenantId
              AND occurred_at >= :startAt
              AND occurred_at <= :endAt
            GROUP BY inventory_item_id
        ) mv ON mv.inventory_item_id = ii.id
        WHERE ii.tenant_id = :tenantId
          AND ii.is_active = 1
          AND ii.id NOT LIKE '__recipe_generic_seed__%'
          AND COALESCE(mv.net_moved, 0) <= 0
        """
    )
    suspend fun getDeadStockAggregate(
        tenantId: String,
        startAt: Long,
        endAt: Long
    ): DeadStockAggregateRow

    @Query(
        """
        SELECT ii.id AS inventory_item_id,
               ii.item_name AS item_name,
               ii.inventory_category AS inventory_category,
               ii.unit_type AS unit_type,
               stk.rem_qty AS remaining_qty,
               stk.rem_cost AS remaining_value,
               COALESCE(mv.net_moved, 0) AS net_moved_in_period,
               ls.last_sale_at AS last_sale_at
        FROM inventory_item ii
        INNER JOIN (
            SELECT inventory_item_id,
                   SUM(remaining_quantity) AS rem_qty,
                   SUM(remaining_acquisition_cost_total) AS rem_cost
            FROM inventory_batch
            WHERE tenant_id = :tenantId
            GROUP BY inventory_item_id
            HAVING rem_qty > 0
        ) stk ON stk.inventory_item_id = ii.id
        LEFT JOIN (
            SELECT inventory_item_id,
                   SUM(CASE WHEN movement_type IN ('SALE_OUT', 'REFILL_USE', 'WASH_USE') THEN ABS(quantity_delta)
                            WHEN movement_type = 'REFUND_RETURN' THEN -quantity_delta
                            ELSE 0 END) AS net_moved
            FROM inventory_ledger
            WHERE tenant_id = :tenantId
              AND occurred_at >= :startAt
              AND occurred_at <= :endAt
            GROUP BY inventory_item_id
        ) mv ON mv.inventory_item_id = ii.id
        LEFT JOIN (
            SELECT inventory_item_id,
                   MAX(occurred_at) AS last_sale_at
            FROM inventory_ledger
            WHERE tenant_id = :tenantId
              AND movement_type IN ('SALE_OUT', 'REFILL_USE', 'WASH_USE')
            GROUP BY inventory_item_id
        ) ls ON ls.inventory_item_id = ii.id
        WHERE ii.tenant_id = :tenantId
          AND ii.is_active = 1
          AND ii.id NOT LIKE '__recipe_generic_seed__%'
          AND COALESCE(mv.net_moved, 0) <= 0
        ORDER BY stk.rem_cost DESC, COALESCE(ls.last_sale_at, 0) ASC, ii.item_name ASC
        LIMIT :limit
        """
    )
    suspend fun getDeadStockItems(
        tenantId: String,
        startAt: Long,
        endAt: Long,
        limit: Int
    ): List<SlowMovingStockRow>

    @Query(
        """
        SELECT CASE
                   WHEN ib.expiry_date IS NULL THEN 'NO_EXPIRY_SET'
                   WHEN ib.expiry_date < :asOfEpochMillis THEN 'EXPIRED'
                   WHEN ib.expiry_date <= :warningCutoffEpochMillis THEN 'EXPIRING_SOON'
                   ELSE 'SAFE'
               END AS bucket,
               COUNT(*) AS batch_count,
               COALESCE(SUM(ib.remaining_acquisition_cost_total), 0) AS total_value
        FROM inventory_batch ib
        INNER JOIN inventory_item ii
            ON ii.tenant_id = ib.tenant_id AND ii.id = ib.inventory_item_id
        WHERE ib.tenant_id = :tenantId
          AND ib.remaining_quantity > 0
          AND ii.id NOT LIKE '__recipe_generic_seed__%'
        GROUP BY bucket
        """
    )
    suspend fun getExpiryBucketAggregates(
        tenantId: String,
        asOfEpochMillis: Long,
        warningCutoffEpochMillis: Long
    ): List<ExpiryBucketAggregateRow>

    @Query(
        """
        SELECT ib.id AS batch_id,
               ib.inventory_item_id AS inventory_item_id,
               ii.item_name AS item_name,
               ii.inventory_category AS inventory_category,
               ib.unit_type AS unit_type,
               ib.remaining_quantity AS remaining_quantity,
               ib.remaining_acquisition_cost_total AS remaining_cost,
               ib.received_at AS received_at,
               ib.expiry_date AS expiry_date
        FROM inventory_batch ib
        INNER JOIN inventory_item ii
            ON ii.tenant_id = ib.tenant_id AND ii.id = ib.inventory_item_id
        WHERE ib.tenant_id = :tenantId
          AND ib.remaining_quantity > 0
          AND ii.id NOT LIKE '__recipe_generic_seed__%'
          AND ib.expiry_date IS NOT NULL
          AND ib.expiry_date < :asOfEpochMillis
        ORDER BY ib.expiry_date ASC, ib.remaining_acquisition_cost_total DESC
        LIMIT :limit
        """
    )
    suspend fun getExpiredBatches(
        tenantId: String,
        asOfEpochMillis: Long,
        limit: Int
    ): List<ExpiryBatchRow>

    @Query(
        """
        SELECT ib.id AS batch_id,
               ib.inventory_item_id AS inventory_item_id,
               ii.item_name AS item_name,
               ii.inventory_category AS inventory_category,
               ib.unit_type AS unit_type,
               ib.remaining_quantity AS remaining_quantity,
               ib.remaining_acquisition_cost_total AS remaining_cost,
               ib.received_at AS received_at,
               ib.expiry_date AS expiry_date
        FROM inventory_batch ib
        INNER JOIN inventory_item ii
            ON ii.tenant_id = ib.tenant_id AND ii.id = ib.inventory_item_id
        WHERE ib.tenant_id = :tenantId
          AND ib.remaining_quantity > 0
          AND ii.id NOT LIKE '__recipe_generic_seed__%'
          AND ib.expiry_date IS NOT NULL
          AND ib.expiry_date >= :asOfEpochMillis
          AND ib.expiry_date <= :warningCutoffEpochMillis
        ORDER BY ib.expiry_date ASC, ib.remaining_acquisition_cost_total DESC
        LIMIT :limit
        """
    )
    suspend fun getExpiringSoonBatches(
        tenantId: String,
        asOfEpochMillis: Long,
        warningCutoffEpochMillis: Long,
        limit: Int
    ): List<ExpiryBatchRow>

    @Query(
        """
        SELECT COALESCE(SUM(tx_count), 0) AS registered_orders,
               COUNT(*) AS unique_customers,
               COALESCE(SUM(CASE WHEN tx_count = 1 THEN 1 ELSE 0 END), 0) AS single_order_customers,
               COALESCE(SUM(CASE WHEN tx_count >= 2 THEN 1 ELSE 0 END), 0) AS repeat_customers,
               COALESCE(SUM(CASE WHEN tx_count >= 2 THEN net_spent ELSE 0 END), 0) AS repeat_revenue,
               COALESCE(SUM(net_spent), 0) AS total_registered_revenue
        FROM (
            SELECT st.customer_id,
                   COUNT(*) AS tx_count,
                   SUM(MAX(0, st.grand_total - COALESCE(rf.refund_total, 0))) AS net_spent
            FROM sale_transaction st
            LEFT JOIN (
                SELECT transaction_id, SUM(total_amount) AS refund_total
                FROM refund
                WHERE tenant_id = :tenantId
                  AND status NOT IN ('CANCELLED', 'REJECTED', 'VOIDED')
                GROUP BY transaction_id
            ) rf ON rf.transaction_id = st.id
            WHERE st.tenant_id = :tenantId
              AND st.status != 'CANCELLED'
              AND st.settled_at >= :startAt
              AND st.settled_at <= :endAt
              AND st.customer_id IS NOT NULL
            GROUP BY st.customer_id
        )
        """
    )
    suspend fun getRepeatPurchaseAggregate(
        tenantId: String,
        startAt: Long,
        endAt: Long
    ): RepeatPurchaseAggregateRow

    @Query(
        """
        SELECT st.customer_id AS customer_id,
               COALESCE(cp.member_number, st.customer_member_number_snapshot, '-') AS member_number,
               COALESCE(cp.name, st.customer_name_snapshot, 'Pelanggan') AS customer_name,
               COUNT(*) AS order_count,
               SUM(MAX(0, st.grand_total - COALESCE(rf.refund_total, 0))) AS net_spent,
               MIN(st.settled_at) AS first_order_at,
               MAX(st.settled_at) AS last_order_at
        FROM sale_transaction st
        LEFT JOIN customer_profile cp
            ON cp.tenant_id = st.tenant_id AND cp.id = st.customer_id
        LEFT JOIN (
            SELECT transaction_id, SUM(total_amount) AS refund_total
            FROM refund
            WHERE tenant_id = :tenantId
              AND status NOT IN ('CANCELLED', 'REJECTED', 'VOIDED')
            GROUP BY transaction_id
        ) rf ON rf.transaction_id = st.id
        WHERE st.tenant_id = :tenantId
          AND st.status != 'CANCELLED'
          AND st.settled_at >= :startAt
          AND st.settled_at <= :endAt
          AND st.customer_id IS NOT NULL
        GROUP BY st.customer_id
        HAVING COUNT(*) >= 2
        ORDER BY order_count DESC, net_spent DESC, last_order_at DESC
        LIMIT :limit
        """
    )
    suspend fun getTopRepeatCustomers(
        tenantId: String,
        startAt: Long,
        endAt: Long,
        limit: Int
    ): List<RepeatCustomerRow>

    @Query(
        """
        SELECT ii.id AS inventory_item_id,
               ii.item_name AS item_name,
               ii.inventory_category AS inventory_category,
               ii.unit_type AS unit_type,
               COALESCE(stk.rem_qty, 0) AS remaining_qty,
               MAX(0, COALESCE(mv.net_consumed, 0)) AS consumed_in_period
        FROM inventory_item ii
        LEFT JOIN (
            SELECT inventory_item_id,
                   SUM(remaining_quantity) AS rem_qty
            FROM inventory_batch
            WHERE tenant_id = :tenantId
            GROUP BY inventory_item_id
        ) stk ON stk.inventory_item_id = ii.id
        LEFT JOIN (
            SELECT inventory_item_id,
                   SUM(CASE WHEN movement_type IN ('SALE_OUT', 'REFILL_USE', 'WASH_USE') THEN ABS(quantity_delta)
                            WHEN movement_type = 'REFUND_RETURN' THEN -quantity_delta
                            ELSE 0 END) AS net_consumed
            FROM inventory_ledger
            WHERE tenant_id = :tenantId
              AND occurred_at >= :startAt
              AND occurred_at <= :endAt
            GROUP BY inventory_item_id
        ) mv ON mv.inventory_item_id = ii.id
        WHERE ii.tenant_id = :tenantId
          AND ii.is_active = 1
          AND ii.id NOT LIKE '__recipe_generic_seed__%'
          AND (COALESCE(stk.rem_qty, 0) <= 0 OR COALESCE(mv.net_consumed, 0) > 0)
        ORDER BY CASE WHEN COALESCE(stk.rem_qty, 0) <= 0 THEN 0 ELSE 1 END ASC,
                 COALESCE(mv.net_consumed, 0) DESC,
                 ii.item_name ASC
        LIMIT :limit
        """
    )
    suspend fun getReorderCandidates(
        tenantId: String,
        startAt: Long,
        endAt: Long,
        limit: Int
    ): List<ReorderCandidateRow>

    @Query(
        """
        SELECT COALESCE(SUM(ib.remaining_acquisition_cost_total), 0) AS total_value,
               COALESCE(SUM(CASE WHEN ib.remaining_quantity > 0 AND ib.expiry_date IS NOT NULL AND ib.expiry_date < :asOfEpochMillis THEN ib.remaining_acquisition_cost_total ELSE 0 END), 0) AS expired_cost,
               COALESCE(SUM(CASE WHEN ib.remaining_quantity > 0 AND ib.expiry_date IS NOT NULL AND ib.expiry_date < :asOfEpochMillis THEN 1 ELSE 0 END), 0) AS expired_batch_count,
               COALESCE(SUM(CASE WHEN ib.remaining_quantity > 0 AND ib.expiry_date IS NOT NULL AND ib.expiry_date >= :asOfEpochMillis AND ib.expiry_date <= :warningCutoffEpochMillis THEN ib.remaining_acquisition_cost_total ELSE 0 END), 0) AS expiring_soon_cost,
               COALESCE(SUM(CASE WHEN ib.remaining_quantity > 0 AND ib.expiry_date IS NOT NULL AND ib.expiry_date >= :asOfEpochMillis AND ib.expiry_date <= :warningCutoffEpochMillis THEN 1 ELSE 0 END), 0) AS expiring_soon_batch_count,
               COALESCE(SUM(CASE WHEN NOT (ib.remaining_quantity > 0 AND ib.expiry_date IS NOT NULL AND ib.expiry_date <= :warningCutoffEpochMillis) AND COALESCE(mv.net_moved, 0) <= 0 THEN ib.remaining_acquisition_cost_total ELSE 0 END), 0) AS slow_moving_cost,
               COALESCE(SUM(CASE WHEN ib.remaining_quantity > 0 AND NOT (ib.expiry_date IS NOT NULL AND ib.expiry_date <= :warningCutoffEpochMillis) AND COALESCE(mv.net_moved, 0) <= 0 THEN 1 ELSE 0 END), 0) AS slow_moving_batch_count,
               COALESCE(SUM(CASE WHEN NOT (ib.remaining_quantity > 0 AND ib.expiry_date IS NOT NULL AND ib.expiry_date <= :warningCutoffEpochMillis) AND COALESCE(mv.net_moved, 0) > 0 THEN ib.remaining_acquisition_cost_total ELSE 0 END), 0) AS healthy_cost,
               COALESCE(SUM(CASE WHEN ib.remaining_quantity > 0 AND NOT (ib.expiry_date IS NOT NULL AND ib.expiry_date <= :warningCutoffEpochMillis) AND COALESCE(mv.net_moved, 0) > 0 THEN 1 ELSE 0 END), 0) AS healthy_batch_count
        FROM inventory_batch ib
        LEFT JOIN (
            SELECT inventory_item_id,
                   SUM(CASE WHEN movement_type IN ('SALE_OUT', 'REFILL_USE', 'WASH_USE') THEN ABS(quantity_delta)
                            WHEN movement_type = 'REFUND_RETURN' THEN -quantity_delta
                            ELSE 0 END) AS net_moved
            FROM inventory_ledger
            WHERE tenant_id = :tenantId
              AND occurred_at >= :startAt
              AND occurred_at <= :endAt
            GROUP BY inventory_item_id
        ) mv ON mv.inventory_item_id = ib.inventory_item_id
        WHERE ib.tenant_id = :tenantId
        """
    )
    suspend fun getTrappedCapitalPartition(
        tenantId: String,
        startAt: Long,
        endAt: Long,
        asOfEpochMillis: Long,
        warningCutoffEpochMillis: Long
    ): TrappedCapitalPartitionRow
}
