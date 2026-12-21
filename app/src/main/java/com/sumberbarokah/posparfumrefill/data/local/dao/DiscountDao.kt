package com.sumberbarokah.posparfumrefill.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.sumberbarokah.posparfumrefill.data.local.entity.DiscountApplicationEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.DiscountPolicyEntity

/**
 * DAO khusus tabel discount_policy dan discount_application (T08).
 * Seluruh operasi terisolasi per tenant_id.
 * Tidak menyediakan UPDATE/DELETE pada discount_application agar histori diskon immutable.
 */
@Dao
interface DiscountDao {

    @Query(
        """
        SELECT * FROM discount_policy
        WHERE tenant_id = :tenantId
        ORDER BY is_active DESC, starts_at DESC, name ASC, id ASC
        """
    )
    suspend fun getAllPolicies(tenantId: String): List<DiscountPolicyEntity>

    @Query(
        """
        SELECT * FROM discount_policy
        WHERE tenant_id = :tenantId AND is_active = 1
        ORDER BY starts_at DESC, name ASC, id ASC
        """
    )
    suspend fun getActivePolicies(tenantId: String): List<DiscountPolicyEntity>

    @Query(
        """
        SELECT * FROM discount_policy
        WHERE tenant_id = :tenantId AND id = :policyId
        LIMIT 1
        """
    )
    suspend fun getPolicyById(tenantId: String, policyId: String): DiscountPolicyEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPolicy(policy: DiscountPolicyEntity)

    @Update
    suspend fun updatePolicy(policy: DiscountPolicyEntity): Int

    @Query(
        """
        UPDATE discount_policy
        SET is_active = 0
        WHERE tenant_id = :tenantId AND id = :policyId
        """
    )
    suspend fun deactivatePolicy(tenantId: String, policyId: String): Int

    // Histori snapshot aplikasi diskon (append-only untuk integritas audit & refund).
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDiscountApplication(application: DiscountApplicationEntity)

    @Query(
        """
        SELECT * FROM discount_application
        WHERE tenant_id = :tenantId AND transaction_id = :transactionId
        ORDER BY created_at ASC, id ASC
        """
    )
    suspend fun getApplicationsByTransaction(
        tenantId: String,
        transactionId: String
    ): List<DiscountApplicationEntity>

    @Query(
        """
        SELECT * FROM discount_application
        WHERE tenant_id = :tenantId AND id = :applicationId
        LIMIT 1
        """
    )
    suspend fun getApplicationById(
        tenantId: String,
        applicationId: String
    ): DiscountApplicationEntity?
}
