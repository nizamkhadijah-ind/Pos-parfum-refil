package com.sumberbarokah.posparfumrefill.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.sumberbarokah.posparfumrefill.data.local.entity.CustomerProfileEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.SaleTransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomerDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCustomer(entity: CustomerProfileEntity)

    @Update
    suspend fun updateCustomer(entity: CustomerProfileEntity): Int

    @Query(
        """
        SELECT * FROM customer_profile
        WHERE tenant_id = :tenantId AND id = :customerId
        LIMIT 1
        """
    )
    suspend fun getById(tenantId: String, customerId: String): CustomerProfileEntity?

    @Query(
        """
        SELECT * FROM customer_profile
        WHERE tenant_id = :tenantId AND id = :customerId
        LIMIT 1
        """
    )
    fun observeById(tenantId: String, customerId: String): Flow<CustomerProfileEntity?>

    @Query(
        """
        SELECT * FROM customer_profile
        WHERE tenant_id = :tenantId AND member_number = :memberNumber
        LIMIT 1
        """
    )
    suspend fun getByMemberNumber(tenantId: String, memberNumber: String): CustomerProfileEntity?

    @Query(
        """
        SELECT * FROM customer_profile
        WHERE tenant_id = :tenantId AND phone = :normalizedPhone
        LIMIT 1
        """
    )
    suspend fun getByNormalizedPhone(tenantId: String, normalizedPhone: String): CustomerProfileEntity?

    @Query(
        """
        SELECT * FROM customer_profile
        WHERE tenant_id = :tenantId
          AND (:activeOnly = 0 OR is_active = 1)
          AND (:inactiveOnly = 0 OR is_active = 0)
          AND (
              :hasQuery = 0
              OR LOWER(member_number) LIKE :textPattern ESCAPE '\'
              OR LOWER(name) LIKE :textPattern ESCAPE '\'
              OR (
                  phone IS NOT NULL AND (
                      phone LIKE :rawPhonePattern ESCAPE '\'
                      OR (:hasNormalizedPhone = 1 AND phone LIKE :normalizedPhonePattern ESCAPE '\')
                  )
              )
          )
        ORDER BY is_active DESC, member_number DESC
        LIMIT :limit
        """
    )
    suspend fun listCustomers(
        tenantId: String,
        activeOnly: Int,
        inactiveOnly: Int,
        hasQuery: Int,
        textPattern: String,
        rawPhonePattern: String,
        hasNormalizedPhone: Int,
        normalizedPhonePattern: String,
        limit: Int
    ): List<CustomerProfileEntity>

    @Query(
        """
        SELECT * FROM customer_profile
        WHERE tenant_id = :tenantId
          AND (:activeOnly = 0 OR is_active = 1)
          AND (:inactiveOnly = 0 OR is_active = 0)
          AND (
              :hasQuery = 0
              OR LOWER(member_number) LIKE :textPattern ESCAPE '\'
              OR LOWER(name) LIKE :textPattern ESCAPE '\'
              OR (
                  phone IS NOT NULL AND (
                      phone LIKE :rawPhonePattern ESCAPE '\'
                      OR (:hasNormalizedPhone = 1 AND phone LIKE :normalizedPhonePattern ESCAPE '\')
                  )
              )
          )
        ORDER BY is_active DESC, member_number DESC
        LIMIT :limit
        """
    )
    fun observeCustomers(
        tenantId: String,
        activeOnly: Int,
        inactiveOnly: Int,
        hasQuery: Int,
        textPattern: String,
        rawPhonePattern: String,
        hasNormalizedPhone: Int,
        normalizedPhonePattern: String,
        limit: Int
    ): Flow<List<CustomerProfileEntity>>

    @Query(
        """
        SELECT member_number FROM customer_profile
        WHERE tenant_id = :tenantId
        """
    )
    suspend fun getAllMemberNumbers(tenantId: String): List<String>

    @Query(
        """
        SELECT * FROM sale_transaction
        WHERE tenant_id = :tenantId AND customer_id = :customerId
        ORDER BY settled_at DESC, created_at DESC
        LIMIT :limit
        """
    )
    suspend fun getTransactionsForCustomer(
        tenantId: String,
        customerId: String,
        limit: Int = 50
    ): List<SaleTransactionEntity>

    @Query(
        """
        SELECT * FROM sale_transaction
        WHERE tenant_id = :tenantId AND customer_id = :customerId
        ORDER BY settled_at DESC, created_at DESC
        LIMIT :limit
        """
    )
    fun observeTransactionsForCustomer(
        tenantId: String,
        customerId: String,
        limit: Int = 50
    ): Flow<List<SaleTransactionEntity>>

    @Query(
        """
        SELECT * FROM sale_transaction
        WHERE tenant_id = :tenantId
          AND customer_id IS NULL
          AND (
              :hasQuery = 0
              OR LOWER(transaction_number) LIKE :textPattern ESCAPE '\'
              OR (customer_name_snapshot IS NOT NULL AND LOWER(customer_name_snapshot) LIKE :textPattern ESCAPE '\')
              OR (customer_contact_snapshot IS NOT NULL AND LOWER(customer_contact_snapshot) LIKE :textPattern ESCAPE '\')
          )
        ORDER BY settled_at DESC, created_at DESC
        LIMIT :limit
        """
    )
    suspend fun getUnlinkedTransactions(
        tenantId: String,
        hasQuery: Int,
        textPattern: String,
        limit: Int = 100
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
     * Pengaitan transaksi Pelanggan Umum ke profil pelanggan (T16 / PRD 8.9).
     * HANYA memperbarui `customer_id`; snapshot historis, item, pembayaran, diskon, stok,
     * refund, dan nomor transaksi sama sekali tidak diubah.
     */
    @Query(
        """
        UPDATE sale_transaction
        SET customer_id = :customerId
        WHERE tenant_id = :tenantId
          AND id = :transactionId
          AND customer_id IS NULL
        """
    )
    suspend fun linkTransactionCustomerIdOnly(
        tenantId: String,
        transactionId: String,
        customerId: String
    ): Int
}
