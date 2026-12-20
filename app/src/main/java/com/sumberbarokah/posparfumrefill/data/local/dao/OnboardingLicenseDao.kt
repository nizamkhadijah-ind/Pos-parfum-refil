package com.sumberbarokah.posparfumrefill.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.sumberbarokah.posparfumrefill.data.local.entity.AppMetadataEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.AuditLogEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.DeviceBindingEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LicenseStateEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.StoreProfileEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.UsedLicenseChallengeEntity

/**
 * DAO khusus T04 untuk tenant onboarding, store_profile (1:1), device_binding,
 * license_state, used_license_challenge, metadata lisensi, dan audit_log (append-only).
 * Tidak mengubah skema tabel versi 2.
 */
@Dao
interface OnboardingLicenseDao {
    // Tenant
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTenant(tenant: TenantEntity)

    @Query("SELECT * FROM tenant WHERE id = :tenantId LIMIT 1")
    suspend fun getTenantById(tenantId: String): TenantEntity?

    @Query("SELECT * FROM tenant WHERE tenant_code = :tenantCode LIMIT 1")
    suspend fun getTenantByCode(tenantCode: String): TenantEntity?

    @Query("SELECT * FROM tenant ORDER BY created_at ASC LIMIT 1")
    suspend fun getFirstTenant(): TenantEntity?

    // Store profile (1:1 with tenant)
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertStoreProfile(profile: StoreProfileEntity)

    @Query("SELECT * FROM store_profile WHERE tenant_id = :tenantId LIMIT 1")
    suspend fun getStoreProfileByTenant(tenantId: String): StoreProfileEntity?

    @Update
    suspend fun updateStoreProfile(profile: StoreProfileEntity): Int

    // Device binding (max 1 ACTIVE per tenant on MVP Utama)
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDeviceBinding(binding: DeviceBindingEntity)

    @Query("SELECT * FROM device_binding WHERE tenant_id = :tenantId ORDER BY bound_at DESC, created_at DESC")
    suspend fun getDeviceBindingsByTenant(tenantId: String): List<DeviceBindingEntity>

    @Query("SELECT * FROM device_binding WHERE tenant_id = :tenantId AND binding_status = 'ACTIVE' ORDER BY bound_at DESC")
    suspend fun getActiveDeviceBindings(tenantId: String): List<DeviceBindingEntity>

    @Query(
        """
        UPDATE device_binding
        SET binding_status = :newStatus, revoked_at = :revokedAt
        WHERE tenant_id = :tenantId AND binding_status = 'ACTIVE'
        """
    )
    suspend fun deactivateAllActiveBindings(
        tenantId: String,
        newStatus: String,
        revokedAt: Long
    ): Int

    // License state
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertLicenseState(state: LicenseStateEntity)

    @Update
    suspend fun updateLicenseState(state: LicenseStateEntity): Int

    @Query("SELECT * FROM license_state WHERE tenant_id = :tenantId ORDER BY updated_at DESC LIMIT 1")
    suspend fun getLicenseStateByTenant(tenantId: String): LicenseStateEntity?

    // Used license challenge (anti-replay)
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertUsedChallenge(challenge: UsedLicenseChallengeEntity)

    @Query("SELECT COUNT(*) FROM used_license_challenge WHERE tenant_id = :tenantId AND challenge_id = :challengeId")
    suspend fun countUsedChallenge(tenantId: String, challengeId: String): Int

    @Query("SELECT COUNT(*) FROM used_license_challenge WHERE tenant_id = :tenantId AND sequence_number = :sequenceNumber")
    suspend fun countUsedSequence(tenantId: String, sequenceNumber: Long): Int

    // Audit log (append-only hash chain)
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAuditLog(audit: AuditLogEntity)

    @Query("SELECT entry_hash FROM audit_log WHERE tenant_id = :tenantId ORDER BY occurred_at DESC, rowid DESC LIMIT 1")
    suspend fun getLatestAuditHash(tenantId: String): String?

    @Query("SELECT * FROM audit_log WHERE tenant_id = :tenantId ORDER BY occurred_at ASC, rowid ASC")
    suspend fun getAuditLogs(tenantId: String): List<AuditLogEntity>

    // Non-secret app metadata
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMetadata(entry: AppMetadataEntity)

    @Query("SELECT * FROM app_metadata WHERE `key` = :key LIMIT 1")
    suspend fun getMetadata(key: String): AppMetadataEntity?
}
