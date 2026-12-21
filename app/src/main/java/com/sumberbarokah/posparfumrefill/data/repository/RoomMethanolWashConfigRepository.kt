package com.sumberbarokah.posparfumrefill.data.repository

import android.database.sqlite.SQLiteException
import androidx.room.withTransaction
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.MethanolWashConfigEntity
import com.sumberbarokah.posparfumrefill.domain.cart.MethanolWashConfigRecord
import com.sumberbarokah.posparfumrefill.domain.cart.MethanolWashConfigRepository
import com.sumberbarokah.posparfumrefill.domain.model.Milliliter
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import java.util.UUID

/**
 * Implementasi Room khusus tabel methanol_wash_config.
 * Tidak bergantung pada PricingRepository maupun tabel service_pricing.
 */
class RoomMethanolWashConfigRepository(
    private val database: PosParfumDatabase,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) : MethanolWashConfigRepository {

    private val dao = database.methanolWashConfigDao()
    private val auditDao = database.onboardingLicenseDao()

    override suspend fun getConfig(tenantId: TenantId): MethanolWashConfigRecord? =
        dao.getByTenant(tenantId.value)?.toDomain()

    override suspend fun upsertConfigAtomic(
        tenantId: TenantId,
        enabled: Boolean,
        mlPerBottle: Int,
        actorUserId: UserId,
        nowEpochMillis: Long,
        reason: String,
        newId: String
    ): DomainResult<MethanolWashConfigRecord> {
        return try {
            val saved = database.withTransaction {
                val existing = dao.getByTenant(tenantId.value)
                val entity = if (existing == null) {
                    MethanolWashConfigEntity(
                        id = newId,
                        tenantId = tenantId.value,
                        enabled = if (enabled) 1 else 0,
                        mlPerBottle = mlPerBottle,
                        updatedBy = actorUserId.value,
                        createdAt = nowEpochMillis,
                        updatedAt = nowEpochMillis
                    ).also { dao.insert(it) }
                } else {
                    existing.copy(
                        enabled = if (enabled) 1 else 0,
                        mlPerBottle = mlPerBottle,
                        updatedBy = actorUserId.value,
                        updatedAt = nowEpochMillis
                    ).also { dao.update(it) }
                }

                AuditHashChain.append(
                    dao = auditDao,
                    tenantId = tenantId.value,
                    actorUserId = actorUserId.value,
                    action = "METHANOL_WASH_CONFIG_UPDATED",
                    objectType = "methanol_wash_config",
                    objectId = entity.id,
                    reason = reason,
                    changeSummary = "enabled=${entity.enabled};ml_per_bottle=${entity.mlPerBottle}",
                    occurredAt = nowEpochMillis,
                    idGenerator = idGenerator
                )
                entity.toDomain()
            }
            DomainResult.Success(saved, operationId = saved.id)
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal menyimpan konfigurasi layanan cuci botol metanol.",
                retryable = true
            )
        }
    }
}

private fun MethanolWashConfigEntity.toDomain(): MethanolWashConfigRecord =
    MethanolWashConfigRecord(
        id = id,
        tenantId = TenantId(tenantId),
        enabled = enabled == 1,
        mlPerBottle = Milliliter(mlPerBottle),
        updatedBy = updatedBy?.let { UserId(it) },
        createdAtEpochMillis = createdAt,
        updatedAtEpochMillis = updatedAt
    )
