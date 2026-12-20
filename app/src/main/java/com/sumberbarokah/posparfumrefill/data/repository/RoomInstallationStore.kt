package com.sumberbarokah.posparfumrefill.data.repository

import android.database.sqlite.SQLiteException
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppMetadataEntity
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode

/**
 * Penyimpanan metadata nonrahasia untuk status instalasi lokal T04
 * (penunjuk tenant aktif pada app_metadata dan penemuan tenant hasil restore).
 * UI tidak pernah mengakses DAO atau PosParfumDatabase secara langsung.
 */
class RoomInstallationStore(
    private val database: PosParfumDatabase
) {
    private val metadataDao get() = database.appMetadataDao()
    private val onboardingDao get() = database.onboardingLicenseDao()

    suspend fun getInstalledTenantId(): DomainResult<TenantId?> {
        return try {
            val savedId = metadataDao.get(METADATA_KEY_ACTIVE_TENANT_ID)?.value?.trim()
            if (!savedId.isNullOrEmpty()) {
                val existing = onboardingDao.getTenantById(savedId)
                if (existing != null) {
                    return DomainResult.Success(TenantId(existing.id))
                }
            }
            val firstTenant = onboardingDao.getFirstTenant()
            if (firstTenant != null) {
                metadataDao.upsert(
                    AppMetadataEntity(
                        key = METADATA_KEY_ACTIVE_TENANT_ID,
                        value = firstTenant.id,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                DomainResult.Success(TenantId(firstTenant.id))
            } else {
                DomainResult.Success(null)
            }
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal membaca status instalasi toko dari database lokal.",
                retryable = true
            )
        }
    }

    suspend fun saveActiveTenantId(tenantId: TenantId, updatedAtEpochMillis: Long): DomainResult<Unit> {
        return try {
            metadataDao.upsert(
                AppMetadataEntity(
                    key = METADATA_KEY_ACTIVE_TENANT_ID,
                    value = tenantId.value,
                    updatedAt = updatedAtEpochMillis
                )
            )
            DomainResult.Success(Unit)
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal menyimpan penunjuk toko aktif.",
                retryable = true
            )
        }
    }

    companion object {
        const val METADATA_KEY_ACTIVE_TENANT_ID = "active_tenant_id"
    }
}
