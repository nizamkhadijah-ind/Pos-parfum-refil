package com.sumberbarokah.posparfumrefill.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.sumberbarokah.posparfumrefill.data.local.entity.CartEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CartLineEntity

/**
 * DAO keranjang aktif T07 dengan isolasi tenant_id ketat.
 * Tidak melakukan mutasi stok, ledger, reservasi, ataupun alokasi FIFO.
 */
@Dao
interface CartDao {
    @Query(
        """
        SELECT * FROM cart
        WHERE tenant_id = :tenantId
          AND cashier_user_id = :cashierUserId
          AND status IN ('ACTIVE', 'CHECKOUT_PROCESSING')
        ORDER BY updated_at DESC, created_at DESC, id ASC
        LIMIT 1
        """
    )
    suspend fun getActiveCartForUser(tenantId: String, cashierUserId: String): CartEntity?

    @Query(
        """
        SELECT * FROM cart
        WHERE tenant_id = :tenantId
          AND id = :cartId
        LIMIT 1
        """
    )
    suspend fun getCartById(tenantId: String, cartId: String): CartEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCart(cart: CartEntity)

    @Query(
        """
        UPDATE cart
        SET updated_at = :updatedAt
        WHERE tenant_id = :tenantId AND id = :cartId
        """
    )
    suspend fun updateCartUpdatedAt(tenantId: String, cartId: String, updatedAt: Long): Int

    @Query(
        """
        SELECT * FROM cart_line
        WHERE tenant_id = :tenantId
          AND cart_id = :cartId
        ORDER BY line_order ASC, created_at ASC, id ASC
        """
    )
    suspend fun getCartLines(tenantId: String, cartId: String): List<CartLineEntity>

    @Query(
        """
        SELECT * FROM cart_line
        WHERE tenant_id = :tenantId
          AND cart_id = :cartId
          AND id = :cartLineId
        LIMIT 1
        """
    )
    suspend fun getCartLineById(tenantId: String, cartId: String, cartLineId: String): CartLineEntity?

    @Query(
        """
        SELECT COALESCE(MAX(line_order), 0)
        FROM cart_line
        WHERE tenant_id = :tenantId AND cart_id = :cartId
        """
    )
    suspend fun getMaxLineOrder(tenantId: String, cartId: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCartLine(line: CartLineEntity)

    @Update
    suspend fun updateCartLine(line: CartLineEntity): Int

    @Query(
        """
        DELETE FROM cart_line
        WHERE tenant_id = :tenantId
          AND cart_id = :cartId
          AND id = :cartLineId
        """
    )
    suspend fun deleteCartLine(tenantId: String, cartId: String, cartLineId: String): Int
}
