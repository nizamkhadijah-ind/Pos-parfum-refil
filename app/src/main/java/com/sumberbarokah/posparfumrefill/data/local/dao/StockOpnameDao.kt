package com.sumberbarokah.posparfumrefill.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryLedgerEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.NonSaleStockOutEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.StockOpnameEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.StockOpnameLineEntity

@Dao
interface StockOpnameDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOpname(opname: StockOpnameEntity)

    @Update
    suspend fun updateOpname(opname: StockOpnameEntity): Int

    @Query("SELECT * FROM stock_opname WHERE tenant_id = :tenantId AND id = :opnameId LIMIT 1")
    suspend fun getOpname(tenantId: String, opnameId: String): StockOpnameEntity?

    @Query("SELECT * FROM stock_opname WHERE id = :opnameId LIMIT 1")
    suspend fun getOpnameByIdAnyTenant(opnameId: String): StockOpnameEntity?

    @Query(
        """
        SELECT * FROM stock_opname
        WHERE tenant_id = :tenantId
        ORDER BY started_at DESC, rowid DESC
        """
    )
    suspend fun listOpnamesByTenant(tenantId: String): List<StockOpnameEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOpnameLines(lines: List<StockOpnameLineEntity>)

    @Update
    suspend fun updateOpnameLine(line: StockOpnameLineEntity): Int

    @Query(
        """
        SELECT * FROM stock_opname_line
        WHERE tenant_id = :tenantId AND stock_opname_id = :opnameId
        ORDER BY rowid ASC
        """
    )
    suspend fun getOpnameLines(tenantId: String, opnameId: String): List<StockOpnameLineEntity>

    @Query(
        """
        SELECT COALESCE(SUM(quantity_delta), 0)
        FROM inventory_ledger
        WHERE tenant_id = :tenantId
          AND inventory_item_id = :inventoryItemId
          AND occurred_at > :fromExclusiveEpochMillis
          AND occurred_at <= :toInclusiveEpochMillis
        """
    )
    suspend fun sumLedgerDeltaBetween(
        tenantId: String,
        inventoryItemId: String,
        fromExclusiveEpochMillis: Long,
        toInclusiveEpochMillis: Long
    ): Long

    @Query(
        """
        SELECT COALESCE(SUM(quantity_delta), 0)
        FROM inventory_ledger
        WHERE tenant_id = :tenantId
          AND inventory_item_id = :inventoryItemId
          AND occurred_at > :fromExclusiveEpochMillis
        """
    )
    suspend fun sumLedgerDeltaAfter(
        tenantId: String,
        inventoryItemId: String,
        fromExclusiveEpochMillis: Long
    ): Long

    @Query(
        """
        SELECT * FROM inventory_ledger
        WHERE tenant_id = :tenantId
          AND inventory_item_id = :inventoryItemId
          AND occurred_at > :sinceExclusiveEpochMillis
        ORDER BY occurred_at ASC, rowid ASC
        """
    )
    suspend fun getLedgerMovementsAfter(
        tenantId: String,
        inventoryItemId: String,
        sinceExclusiveEpochMillis: Long
    ): List<InventoryLedgerEntity>
}

@Dao
interface NonSaleStockOutDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: NonSaleStockOutEntity)

    @Update
    suspend fun update(entity: NonSaleStockOutEntity): Int

    @Query("SELECT * FROM non_sale_stock_out WHERE tenant_id = :tenantId AND id = :id LIMIT 1")
    suspend fun getById(tenantId: String, id: String): NonSaleStockOutEntity?

    @Query("SELECT * FROM non_sale_stock_out WHERE id = :id LIMIT 1")
    suspend fun getByIdAnyTenant(id: String): NonSaleStockOutEntity?

    @Query("SELECT * FROM non_sale_stock_out WHERE tenant_id = :tenantId AND ledger_id = :ledgerId LIMIT 1")
    suspend fun getByLedgerId(tenantId: String, ledgerId: String): NonSaleStockOutEntity?

    @Query(
        """
        SELECT * FROM non_sale_stock_out
        WHERE tenant_id = :tenantId
        ORDER BY CASE WHEN approved_at IS NULL THEN 0 ELSE 1 END ASC, COALESCE(approved_at, 0) DESC, rowid DESC
        """
    )
    suspend fun listByTenant(tenantId: String): List<NonSaleStockOutEntity>
}
