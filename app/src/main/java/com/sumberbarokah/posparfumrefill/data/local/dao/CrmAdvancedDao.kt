package com.sumberbarokah.posparfumrefill.data.local.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.sumberbarokah.posparfumrefill.data.local.entity.CustomerFragrancePreferenceEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CustomerImportBatchEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CustomerImportRowEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CustomerProfileEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CustomerSegmentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CustomerSegmentMemberEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ProductCatalogEntity

data class PreferenceWithProductRow(
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "customer_id") val customerId: String,
    @ColumnInfo(name = "product_id") val productId: String?,
    @ColumnInfo(name = "product_name") val productName: String?,
    @ColumnInfo(name = "product_brand") val productBrand: String?,
    @ColumnInfo(name = "preference_type") val preferenceType: String,
    @ColumnInfo(name = "preference_value") val preferenceValue: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "created_by") val createdBy: String
)

data class SegmentWithCountRow(
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "segment_name") val segmentName: String,
    @ColumnInfo(name = "description") val description: String?,
    @ColumnInfo(name = "is_active") val isActive: Int,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "created_by") val createdBy: String,
    @ColumnInfo(name = "member_count") val memberCount: Int
)

@Dao
interface CrmAdvancedDao {

    // ---------- Fragrance Preferences ----------

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPreference(entity: CustomerFragrancePreferenceEntity)

    @Query(
        """
        SELECT p.id, p.tenant_id, p.customer_id, p.product_id,
               c.product_name, c.brand AS product_brand,
               p.preference_type, p.preference_value,
               p.created_at, p.updated_at, p.created_by
        FROM customer_fragrance_preference p
        LEFT JOIN product_catalog c
          ON c.tenant_id = p.tenant_id AND c.id = p.product_id
        WHERE p.tenant_id = :tenantId AND p.customer_id = :customerId
        ORDER BY p.created_at DESC, p.id ASC
        """
    )
    suspend fun listPreferencesForCustomer(
        tenantId: String,
        customerId: String
    ): List<PreferenceWithProductRow>

    @Query(
        """
        SELECT * FROM customer_fragrance_preference
        WHERE tenant_id = :tenantId AND id = :preferenceId
        LIMIT 1
        """
    )
    suspend fun getPreferenceById(
        tenantId: String,
        preferenceId: String
    ): CustomerFragrancePreferenceEntity?

    @Query(
        """
        SELECT * FROM customer_fragrance_preference
        WHERE tenant_id = :tenantId AND customer_id = :customerId
        """
    )
    suspend fun getRawPreferencesForCustomer(
        tenantId: String,
        customerId: String
    ): List<CustomerFragrancePreferenceEntity>

    @Query(
        """
        DELETE FROM customer_fragrance_preference
        WHERE tenant_id = :tenantId AND id = :preferenceId
        """
    )
    suspend fun deletePreferenceById(
        tenantId: String,
        preferenceId: String
    ): Int

    @Query(
        """
        UPDATE customer_fragrance_preference
        SET customer_id = :targetCustomerId, updated_at = :updatedAt
        WHERE tenant_id = :tenantId AND id = :preferenceId
        """
    )
    suspend fun reassignPreferenceToCustomer(
        tenantId: String,
        preferenceId: String,
        targetCustomerId: String,
        updatedAt: Long
    ): Int

    @Query(
        """
        SELECT * FROM product_catalog
        WHERE tenant_id = :tenantId AND id = :productId
        LIMIT 1
        """
    )
    suspend fun getProductById(
        tenantId: String,
        productId: String
    ): ProductCatalogEntity?

    @Query(
        """
        SELECT * FROM product_catalog
        WHERE tenant_id = :tenantId AND is_active = 1
        ORDER BY product_name ASC
        LIMIT :limit
        """
    )
    suspend fun listActiveProducts(
        tenantId: String,
        limit: Int = 200
    ): List<ProductCatalogEntity>

    // ---------- Segments & Memberships ----------

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSegment(entity: CustomerSegmentEntity)

    @Update
    suspend fun updateSegment(entity: CustomerSegmentEntity): Int

    @Query(
        """
        SELECT * FROM customer_segment
        WHERE tenant_id = :tenantId AND id = :segmentId
        LIMIT 1
        """
    )
    suspend fun getSegmentById(
        tenantId: String,
        segmentId: String
    ): CustomerSegmentEntity?

    @Query(
        """
        SELECT * FROM customer_segment
        WHERE tenant_id = :tenantId AND LOWER(TRIM(segment_name)) = LOWER(TRIM(:segmentName))
        LIMIT 1
        """
    )
    suspend fun getSegmentByNameIgnoreCase(
        tenantId: String,
        segmentName: String
    ): CustomerSegmentEntity?

    @Query(
        """
        SELECT s.id, s.tenant_id, s.segment_name, s.description, s.is_active,
               s.created_at, s.updated_at, s.created_by,
               (SELECT COUNT(*) FROM customer_segment_member m
                WHERE m.tenant_id = s.tenant_id AND m.segment_id = s.id) AS member_count
        FROM customer_segment s
        WHERE s.tenant_id = :tenantId
          AND (:includeInactive = 1 OR s.is_active = 1)
        ORDER BY s.is_active DESC, LOWER(s.segment_name) ASC
        """
    )
    suspend fun listSegmentsWithCount(
        tenantId: String,
        includeInactive: Int = 1
    ): List<SegmentWithCountRow>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSegmentMemberIgnore(entity: CustomerSegmentMemberEntity): Long

    @Query(
        """
        SELECT * FROM customer_segment_member
        WHERE tenant_id = :tenantId AND segment_id = :segmentId AND customer_id = :customerId
        LIMIT 1
        """
    )
    suspend fun getSegmentMember(
        tenantId: String,
        segmentId: String,
        customerId: String
    ): CustomerSegmentMemberEntity?

    @Query(
        """
        DELETE FROM customer_segment_member
        WHERE tenant_id = :tenantId AND segment_id = :segmentId AND customer_id = :customerId
        """
    )
    suspend fun deleteSegmentMember(
        tenantId: String,
        segmentId: String,
        customerId: String
    ): Int

    @Query(
        """
        SELECT s.* FROM customer_segment s
        INNER JOIN customer_segment_member m
          ON m.tenant_id = s.tenant_id AND m.segment_id = s.id
        WHERE m.tenant_id = :tenantId AND m.customer_id = :customerId
        ORDER BY s.is_active DESC, LOWER(s.segment_name) ASC
        """
    )
    suspend fun listSegmentsForCustomer(
        tenantId: String,
        customerId: String
    ): List<CustomerSegmentEntity>

    @Query(
        """
        SELECT * FROM customer_segment_member
        WHERE tenant_id = :tenantId AND customer_id = :customerId
        """
    )
    suspend fun listRawMembershipsForCustomer(
        tenantId: String,
        customerId: String
    ): List<CustomerSegmentMemberEntity>

    // ---------- Import Batches & Rows ----------

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertImportBatch(entity: CustomerImportBatchEntity)

    @Update
    suspend fun updateImportBatch(entity: CustomerImportBatchEntity): Int

    @Query(
        """
        SELECT * FROM customer_import_batch
        WHERE tenant_id = :tenantId AND file_fingerprint = :fingerprint
        LIMIT 1
        """
    )
    suspend fun getImportBatchByFingerprint(
        tenantId: String,
        fingerprint: String
    ): CustomerImportBatchEntity?

    @Query(
        """
        SELECT * FROM customer_import_batch
        WHERE tenant_id = :tenantId AND id = :batchId
        LIMIT 1
        """
    )
    suspend fun getImportBatchById(
        tenantId: String,
        batchId: String
    ): CustomerImportBatchEntity?

    @Query(
        """
        SELECT * FROM customer_import_batch
        WHERE tenant_id = :tenantId
        ORDER BY COALESCE(completed_at, created_at) DESC, created_at DESC
        LIMIT :limit
        """
    )
    suspend fun listImportBatches(
        tenantId: String,
        limit: Int = 50
    ): List<CustomerImportBatchEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertImportRow(entity: CustomerImportRowEntity)

    @Update
    suspend fun updateImportRow(entity: CustomerImportRowEntity): Int

    @Query(
        """
        SELECT * FROM customer_import_row
        WHERE tenant_id = :tenantId AND batch_id = :batchId
        ORDER BY source_row_number ASC
        """
    )
    suspend fun listImportRowsForBatch(
        tenantId: String,
        batchId: String
    ): List<CustomerImportRowEntity>

    @Query(
        """
        SELECT COUNT(*) FROM customer_import_row
        WHERE tenant_id = :tenantId AND batch_id = :batchId AND status = 'SKIPPED_DUPLICATE'
        """
    )
    suspend fun countSkippedRowsForBatch(
        tenantId: String,
        batchId: String
    ): Int

    // ---------- Export & Merge helpers ----------

    @Query(
        """
        SELECT * FROM customer_profile
        WHERE tenant_id = :tenantId
          AND (:activeOnly = 0 OR is_active = 1)
        ORDER BY member_number ASC
        """
    )
    suspend fun listCustomersForExport(
        tenantId: String,
        activeOnly: Int
    ): List<CustomerProfileEntity>

    @Query(
        """
        SELECT COUNT(*) FROM sale_transaction
        WHERE tenant_id = :tenantId AND customer_id = :customerId
        """
    )
    suspend fun countTransactionsForCustomer(
        tenantId: String,
        customerId: String
    ): Int

    @Query(
        """
        SELECT COUNT(*) FROM loyalty_visit
        WHERE tenant_id = :tenantId AND customer_id = :customerId AND visit_status = 'ACTIVE'
        """
    )
    suspend fun countActiveVisitsForCustomer(
        tenantId: String,
        customerId: String
    ): Int

    @Query(
        """
        SELECT COUNT(*) FROM loyalty_visit
        WHERE tenant_id = :tenantId AND customer_id = :customerId
        """
    )
    suspend fun countAllVisitsForCustomer(
        tenantId: String,
        customerId: String
    ): Int

    @Query(
        """
        SELECT COALESCE(SUM(points_delta), 0) FROM loyalty_point_ledger
        WHERE tenant_id = :tenantId AND customer_id = :customerId
        """
    )
    suspend fun getPointBalance(
        tenantId: String,
        customerId: String
    ): Long

    @Query(
        """
        SELECT COALESCE(SUM(reward_delta), 0) FROM loyalty_reward_ledger
        WHERE tenant_id = :tenantId AND customer_id = :customerId AND program_code = 'BISI'
        """
    )
    suspend fun getBisiRewardBalance(
        tenantId: String,
        customerId: String
    ): Long

    /**
     * Memindahkan kepemilikan transaksi historis ke profil utama saat merge.
     * HANYA mengubah `customer_id`; seluruh snapshot struk, nominal, item, pembayaran tetap utuh.
     */
    @Query(
        """
        UPDATE sale_transaction
        SET customer_id = :targetCustomerId
        WHERE tenant_id = :tenantId AND customer_id = :sourceCustomerId
        """
    )
    suspend fun reassignTransactionsToTarget(
        tenantId: String,
        sourceCustomerId: String,
        targetCustomerId: String
    ): Int

    /**
     * Meratakan rantai merge agar profil lama yang pernah digabung ke source langsung mengarah ke target.
     */
    @Query(
        """
        UPDATE customer_profile
        SET merged_into_customer_id = :targetCustomerId, updated_at = :updatedAt
        WHERE tenant_id = :tenantId AND merged_into_customer_id = :sourceCustomerId
        """
    )
    suspend fun flattenMergedPointers(
        tenantId: String,
        sourceCustomerId: String,
        targetCustomerId: String,
        updatedAt: Long
    ): Int

    @Query(
        """
        UPDATE customer_profile
        SET is_active = 0, merged_into_customer_id = :targetCustomerId, updated_at = :updatedAt
        WHERE tenant_id = :tenantId AND id = :sourceCustomerId
        """
    )
    suspend fun markCustomerMerged(
        tenantId: String,
        sourceCustomerId: String,
        targetCustomerId: String,
        updatedAt: Long
    ): Int

    @Query(
        """
        UPDATE customer_profile
        SET phone = NULL, updated_at = :updatedAt
        WHERE tenant_id = :tenantId AND id = :customerId
        """
    )
    suspend fun clearCustomerPhone(
        tenantId: String,
        customerId: String,
        updatedAt: Long
    ): Int

    @Query(
        """
        UPDATE customer_profile
        SET phone = :normalizedPhone, updated_at = :updatedAt
        WHERE tenant_id = :tenantId AND id = :customerId
        """
    )
    suspend fun setCustomerPhone(
        tenantId: String,
        customerId: String,
        normalizedPhone: String,
        updatedAt: Long
    ): Int

    @Query(
        """
        SELECT COUNT(*) FROM customer_segment_member
        WHERE tenant_id = :tenantId AND customer_id = :customerId
        """
    )
    suspend fun countSegmentsForCustomer(
        tenantId: String,
        customerId: String
    ): Int

    @Query(
        """
        SELECT COUNT(*) FROM customer_fragrance_preference
        WHERE tenant_id = :tenantId AND customer_id = :customerId
        """
    )
    suspend fun countPreferencesForCustomer(
        tenantId: String,
        customerId: String
    ): Int

    @Query(
        """
        SELECT * FROM customer_profile
        WHERE tenant_id = :tenantId AND merged_into_customer_id = :targetCustomerId
        ORDER BY updated_at DESC
        """
    )
    suspend fun listCustomersMergedInto(
        tenantId: String,
        targetCustomerId: String
    ): List<CustomerProfileEntity>
}
