package com.aistudio.posparfum.data.repository

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteException
import androidx.room.withTransaction
import com.aistudio.posparfum.data.local.dao.OnboardingLicenseDao
import com.aistudio.posparfum.data.local.database.PosParfumDatabase
import com.aistudio.posparfum.data.local.entity.AppMetadataEntity
import com.aistudio.posparfum.data.local.entity.AuditLogEntity
import com.aistudio.posparfum.data.local.entity.DeviceBindingEntity
import com.aistudio.posparfum.data.local.entity.LicenseStateEntity
import com.aistudio.posparfum.data.local.entity.StoreProfileEntity
import com.aistudio.posparfum.data.local.entity.TenantEntity
import com.aistudio.posparfum.data.local.entity.UsedLicenseChallengeEntity
import com.aistudio.posparfum.domain.license.LicenseDeviceBindingMutation
import com.aistudio.posparfum.domain.license.LicenseRepository
import com.aistudio.posparfum.domain.license.LicenseStateRecord
import com.aistudio.posparfum.domain.license.QrPayloadSerializer
import com.aistudio.posparfum.domain.license.UsedLicenseChallengeRecord
import com.aistudio.posparfum.domain.model.TenantId
import com.aistudio.posparfum.domain.model.UserId
import com.aistudio.posparfum.domain.result.DomainResult
import com.aistudio.posparfum.domain.result.ErrorCode
import com.aistudio.posparfum.domain.tenant.DeviceBindingRecord
import com.aistudio.posparfum.domain.tenant.DeviceBindingStatus
import com.aistudio.posparfum.domain.tenant.StoreProfile
import com.aistudio.posparfum.domain.tenant.TenantOnboardingResult
import com.aistudio.posparfum.domain.tenant.TenantProfile
import com.aistudio.posparfum.domain.tenant.TenantRepository
import java.nio.charset.StandardCharsets
import java.util.UUID

/**
 * Helper append-only hash chain untuk audit_log (SHA-256).
 */
internal object AuditHashChain {
    val GENESIS_HASH: String = "0".repeat(64)

    suspend fun append(
        dao: OnboardingLicenseDao,
        tenantId: String,
        actorUserId: String?,
        action: String,
        objectType: String,
        objectId: String,
        reason: String?,
        changeSummary: String?,
        occurredAt: Long,
        idGenerator: () -> String
    ) {
        val previousHash = dao.getLatestAuditHash(tenantId) ?: GENESIS_HASH
        val id = idGenerator()
        val material = listOf(
            id,
            tenantId,
            actorUserId.orEmpty(),
            action,
            objectType,
            objectId,
            reason.orEmpty(),
            changeSummary.orEmpty(),
            occurredAt.toString(),
            previousHash
        ).joinToString(separator = "|")
        val entryHash = QrPayloadSerializer.sha256Hex(material.toByteArray(StandardCharsets.UTF_8))

        dao.insertAuditLog(
            AuditLogEntity(
                id = id,
                tenantId = tenantId,
                actorUserId = actorUserId,
                action = action,
                objectType = objectType,
                objectId = objectId,
                reason = reason,
                changeSummary = changeSummary,
                occurredAt = occurredAt,
                previousHash = previousHash,
                entryHash = entryHash
            )
        )
    }
}

/**
 * Implementasi Room untuk TenantRepository dengan jaminan transaksi atomik,
 * tenant_id immutable, relasi store_profile 1:1, dan maksimal 1 perangkat ACTIVE.
 */
class RoomTenantRepository(
    private val database: PosParfumDatabase,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) : TenantRepository {

    private val dao: OnboardingLicenseDao get() = database.onboardingLicenseDao()

    override suspend fun getTenantById(tenantId: TenantId): TenantProfile? =
        dao.getTenantById(tenantId.value)?.toDomain()

    override suspend fun getTenantByCode(tenantCode: String): TenantProfile? =
        dao.getTenantByCode(tenantCode.trim())?.toDomain()

    override suspend fun getStoreProfileByTenant(tenantId: TenantId): StoreProfile? =
        dao.getStoreProfileByTenant(tenantId.value)?.toDomain()

    override suspend fun getActiveDeviceBinding(tenantId: TenantId): DeviceBindingRecord? =
        dao.getActiveDeviceBindings(tenantId.value).firstOrNull()?.toDomain()

    override suspend fun getDeviceBindings(tenantId: TenantId): List<DeviceBindingRecord> =
        dao.getDeviceBindingsByTenant(tenantId.value).map { it.toDomain() }

    override suspend fun createTenantOnboardingAtomic(
        tenant: TenantProfile,
        storeProfile: StoreProfile,
        initialDeviceBinding: DeviceBindingRecord?,
        actorUserId: UserId?
    ): DomainResult<TenantOnboardingResult> {
        if (storeProfile.tenantId != tenant.id ||
            (initialDeviceBinding != null && initialDeviceBinding.tenantId != tenant.id)
        ) {
            return DomainResult.Failure(
                code = ErrorCode.TENANT_MISMATCH,
                safeMessage = "Identitas toko tidak konsisten pada proses onboarding.",
                retryable = false
            )
        }

        return try {
            database.withTransaction {
                dao.insertTenant(tenant.toEntity())
                dao.insertStoreProfile(storeProfile.toEntity())
                if (initialDeviceBinding != null) {
                    dao.deactivateAllActiveBindings(
                        tenantId = tenant.id.value,
                        newStatus = DeviceBindingStatus.REPLACED.name,
                        revokedAt = initialDeviceBinding.boundAtEpochMillis
                    )
                    dao.insertDeviceBinding(initialDeviceBinding.toEntity())
                }
                AuditHashChain.append(
                    dao = dao,
                    tenantId = tenant.id.value,
                    actorUserId = actorUserId?.value,
                    action = "TENANT_ONBOARDED",
                    objectType = "tenant",
                    objectId = tenant.id.value,
                    reason = "INITIAL_ONBOARDING",
                    changeSummary = "tenant_code=${tenant.tenantCode};bound=${initialDeviceBinding != null}",
                    occurredAt = tenant.createdAtEpochMillis,
                    idGenerator = idGenerator
                )
            }
            DomainResult.Success(
                TenantOnboardingResult(
                    tenant = tenant,
                    storeProfile = storeProfile,
                    deviceBinding = initialDeviceBinding
                )
            )
        } catch (_: SQLiteConstraintException) {
            DomainResult.Failure(
                code = ErrorCode.IDEMPOTENCY_CONFLICT,
                safeMessage = "Data toko atau profil toko sudah terdaftar.",
                retryable = false
            )
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal menyimpan pendaftaran toko.",
                retryable = true
            )
        }
    }

    override suspend fun updateStoreProfileAtomic(
        profile: StoreProfile,
        actorUserId: UserId,
        reason: String
    ): DomainResult<StoreProfile> {
        return try {
            var resultProfile: StoreProfile? = null
            database.withTransaction {
                val existing = dao.getStoreProfileByTenant(profile.tenantId.value) ?: return@withTransaction
                // Pertahankan id, tenant_id, dan created_at agar tenant_id tetap immutable.
                val updatedEntity = existing.copy(
                    storeAddress = profile.storeAddress,
                    storePhone = profile.storePhone,
                    storeWhatsapp = profile.storeWhatsapp,
                    receiptStoreName = profile.receiptStoreName,
                    updatedAt = profile.updatedAtEpochMillis
                )
                val updatedRows = dao.updateStoreProfile(updatedEntity)
                if (updatedRows == 1) {
                    AuditHashChain.append(
                        dao = dao,
                        tenantId = existing.tenantId,
                        actorUserId = actorUserId.value,
                        action = "STORE_PROFILE_UPDATED",
                        objectType = "store_profile",
                        objectId = existing.id,
                        reason = reason,
                        changeSummary = "receipt_store_name=${updatedEntity.receiptStoreName.orEmpty()}",
                        occurredAt = updatedEntity.updatedAt,
                        idGenerator = idGenerator
                    )
                    resultProfile = updatedEntity.toDomain()
                }
            }
            val saved = resultProfile
            if (saved != null) {
                DomainResult.Success(saved)
            } else {
                DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Profil toko tidak ditemukan untuk diperbarui.",
                    retryable = false
                )
            }
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal memperbarui profil toko.",
                retryable = true
            )
        }
    }

    override suspend fun replaceActiveDeviceBindingAtomic(
        tenantId: TenantId,
        newBinding: DeviceBindingRecord,
        replaceStatus: DeviceBindingStatus,
        actorUserId: UserId?,
        reason: String
    ): DomainResult<DeviceBindingRecord> {
        if (newBinding.tenantId != tenantId || newBinding.status != DeviceBindingStatus.ACTIVE) {
            return DomainResult.Failure(
                code = ErrorCode.QR_BINDING_MISMATCH,
                safeMessage = "Data pengikatan perangkat baru tidak valid.",
                retryable = false
            )
        }

        return try {
            database.withTransaction {
                dao.deactivateAllActiveBindings(
                    tenantId = tenantId.value,
                    newStatus = replaceStatus.name,
                    revokedAt = newBinding.boundAtEpochMillis
                )
                dao.insertDeviceBinding(newBinding.toEntity())
                AuditHashChain.append(
                    dao = dao,
                    tenantId = tenantId.value,
                    actorUserId = actorUserId?.value,
                    action = "DEVICE_BINDING_REPLACED",
                    objectType = "device_binding",
                    objectId = newBinding.id,
                    reason = reason,
                    changeSummary = "auth_ref=${newBinding.authorizationReference}",
                    occurredAt = newBinding.boundAtEpochMillis,
                    idGenerator = idGenerator
                )
            }
            DomainResult.Success(newBinding)
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal memperbarui pengikatan perangkat.",
                retryable = false
            )
        }
    }

    override suspend fun revokeActiveDeviceBindingAtomic(
        tenantId: TenantId,
        revokedAtEpochMillis: Long,
        authorizationReference: String,
        actorUserId: UserId?,
        reason: String
    ): DomainResult<DeviceBindingRecord> {
        return try {
            var revokedRecord: DeviceBindingRecord? = null
            database.withTransaction {
                val active = dao.getActiveDeviceBindings(tenantId.value).firstOrNull() ?: return@withTransaction
                dao.deactivateAllActiveBindings(
                    tenantId = tenantId.value,
                    newStatus = DeviceBindingStatus.REVOKED.name,
                    revokedAt = revokedAtEpochMillis
                )
                revokedRecord = active.copy(
                    bindingStatus = DeviceBindingStatus.REVOKED.name,
                    revokedAt = revokedAtEpochMillis
                ).toDomain()
                AuditHashChain.append(
                    dao = dao,
                    tenantId = tenantId.value,
                    actorUserId = actorUserId?.value,
                    action = "DEVICE_BINDING_REVOKED",
                    objectType = "device_binding",
                    objectId = active.id,
                    reason = reason,
                    changeSummary = "auth_ref=$authorizationReference",
                    occurredAt = revokedAtEpochMillis,
                    idGenerator = idGenerator
                )
            }
            val saved = revokedRecord
            if (saved != null) {
                DomainResult.Success(saved)
            } else {
                DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Tidak ada perangkat aktif untuk dicabut.",
                    retryable = false
                )
            }
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal mencabut pengikatan perangkat.",
                retryable = false
            )
        }
    }
}

/**
 * Implementasi Room untuk LicenseRepository dengan transaksi atomik:
 * - anti-replay challenge (`used_license_challenge` UNIQUE per tenant)
 * - sequence_number monotonik
 * - pembaruan `license_state` dan `device_binding`
 * - pencatatan metadata nonrahasia (`license_last_verified`, `clock_anomaly`)
 * - `audit_log` hash-chained
 */
class RoomLicenseRepository(
    private val database: PosParfumDatabase,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) : LicenseRepository {

    private val dao: OnboardingLicenseDao get() = database.onboardingLicenseDao()

    override suspend fun getLicenseState(tenantId: TenantId): LicenseStateRecord? =
        dao.getLicenseStateByTenant(tenantId.value)?.toDomain()

    override suspend fun isChallengeUsed(tenantId: TenantId, challengeId: String): Boolean =
        dao.countUsedChallenge(tenantId.value, challengeId) > 0

    override suspend fun isSequenceUsed(tenantId: TenantId, sequenceNumber: Long): Boolean =
        dao.countUsedSequence(tenantId.value, sequenceNumber) > 0

    override suspend fun applyVerifiedQrLicenseAtomic(
        newState: LicenseStateRecord,
        usedChallenge: UsedLicenseChallengeRecord,
        deviceBindingMutation: LicenseDeviceBindingMutation?,
        actorUserId: UserId?,
        auditAction: String,
        auditSummary: String
    ): DomainResult<LicenseStateRecord> {
        if (newState.tenantId != usedChallenge.tenantId) {
            return DomainResult.Failure(
                code = ErrorCode.TENANT_MISMATCH,
                safeMessage = "Tenant lisensi tidak cocok dengan challenge QR.",
                retryable = false
            )
        }

        return try {
            database.withTransaction {
                // 1. Catat challenge anti-replay terlebih dahulu agar constraint UNIQUE menolak replay segera.
                dao.insertUsedChallenge(usedChallenge.toEntity())

                // 2. Pastikan sequence lebih besar dari state tersimpan.
                val existing = dao.getLicenseStateByTenant(newState.tenantId.value)
                if (existing != null && newState.lastSequence <= existing.lastSequence) {
                    throw IllegalStateException("SEQUENCE_ROLLBACK")
                }

                // 3. Simpan atau perbarui license_state.
                if (existing == null) {
                    dao.insertLicenseState(newState.toEntity())
                } else {
                    dao.updateLicenseState(
                        newState.copy(id = existing.id).toEntity()
                    )
                }

                // 4. Perbarui device_binding bila diminta jenis transaksi QR.
                if (deviceBindingMutation != null) {
                    if (deviceBindingMutation.revokeOnly) {
                        dao.deactivateAllActiveBindings(
                            tenantId = newState.tenantId.value,
                            newStatus = DeviceBindingStatus.REVOKED.name,
                            revokedAt = newState.updatedAtEpochMillis
                        )
                    } else if (!deviceBindingMutation.newActiveFingerprint.isNullOrBlank()) {
                        dao.deactivateAllActiveBindings(
                            tenantId = newState.tenantId.value,
                            newStatus = deviceBindingMutation.replaceStatus.name,
                            revokedAt = newState.updatedAtEpochMillis
                        )
                        dao.insertDeviceBinding(
                            DeviceBindingEntity(
                                id = idGenerator(),
                                tenantId = newState.tenantId.value,
                                deviceFingerprint = deviceBindingMutation.newActiveFingerprint,
                                bindingStatus = DeviceBindingStatus.ACTIVE.name,
                                boundAt = newState.updatedAtEpochMillis,
                                revokedAt = null,
                                authorizationReference = deviceBindingMutation.authorizationReference,
                                createdAt = newState.updatedAtEpochMillis
                            )
                        )
                    }
                }

                // 5. Perbarui metadata lokal nonrahasia.
                dao.upsertMetadata(
                    AppMetadataEntity(
                        key = METADATA_KEY_LICENSE_LAST_VERIFIED,
                        value = newState.lastVerifiedAtEpochMillis.toString(),
                        updatedAt = newState.updatedAtEpochMillis
                    )
                )
                dao.upsertMetadata(
                    AppMetadataEntity(
                        key = METADATA_KEY_CLOCK_ANOMALY,
                        value = if (newState.clockAnomaly) "1" else "0",
                        updatedAt = newState.updatedAtEpochMillis
                    )
                )

                // 6. Append audit log hash-chained.
                AuditHashChain.append(
                    dao = dao,
                    tenantId = newState.tenantId.value,
                    actorUserId = actorUserId?.value,
                    action = auditAction,
                    objectType = "license_state",
                    objectId = existing?.id ?: newState.id,
                    reason = "VERIFIED_QR_LICENSE",
                    changeSummary = auditSummary,
                    occurredAt = newState.updatedAtEpochMillis,
                    idGenerator = idGenerator
                )
            }
            DomainResult.Success(newState)
        } catch (_: IllegalStateException) {
            DomainResult.Failure(
                code = ErrorCode.QR_REPLAY,
                safeMessage = "Nomor urut QR lisensi tidak lebih baru dari lisensi aktif.",
                retryable = false
            )
        } catch (_: SQLiteConstraintException) {
            DomainResult.Failure(
                code = ErrorCode.QR_REPLAY,
                safeMessage = "Challenge atau nomor urut QR lisensi sudah pernah digunakan.",
                retryable = false
            )
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal menyimpan pembaruan lisensi QR.",
                retryable = false
            )
        }
    }

    override suspend fun recordClockAnomalyAtomic(
        tenantId: TenantId,
        detectedAtEpochMillis: Long,
        reason: String
    ): DomainResult<LicenseStateRecord> {
        return try {
            var updatedRecord: LicenseStateRecord? = null
            database.withTransaction {
                val existing = dao.getLicenseStateByTenant(tenantId.value) ?: return@withTransaction
                // lastTrustedTime TIDAK pernah diturunkan ke belakang.
                val updated = existing.copy(
                    clockAnomaly = 1,
                    updatedAt = maxOf(existing.updatedAt, detectedAtEpochMillis)
                )
                dao.updateLicenseState(updated)
                dao.upsertMetadata(
                    AppMetadataEntity(
                        key = METADATA_KEY_CLOCK_ANOMALY,
                        value = "1",
                        updatedAt = updated.updatedAt
                    )
                )
                AuditHashChain.append(
                    dao = dao,
                    tenantId = tenantId.value,
                    actorUserId = null,
                    action = "CLOCK_ANOMALY_DETECTED",
                    objectType = "license_state",
                    objectId = existing.id,
                    reason = reason,
                    changeSummary = "last_trusted_time=${existing.lastTrustedTime};detected_at=$detectedAtEpochMillis",
                    occurredAt = updated.updatedAt,
                    idGenerator = idGenerator
                )
                updatedRecord = updated.toDomain()
            }
            val saved = updatedRecord
            if (saved != null) {
                DomainResult.Success(saved)
            } else {
                DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Status lisensi belum tersedia untuk tenant aktif.",
                    retryable = false
                )
            }
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal mencatat anomali waktu perangkat.",
                retryable = false
            )
        }
    }

    companion object {
        const val METADATA_KEY_LICENSE_LAST_VERIFIED = "license_last_verified"
        const val METADATA_KEY_CLOCK_ANOMALY = "clock_anomaly"
    }
}

private fun TenantEntity.toDomain(): TenantProfile = TenantProfile(
    id = TenantId(id),
    tenantCode = tenantCode,
    storeName = storeName,
    ownerName = ownerName,
    whatsapp = whatsapp,
    status = status,
    registeredAtEpochMillis = registeredAt,
    createdAtEpochMillis = createdAt,
    updatedAtEpochMillis = updatedAt
)

private fun TenantProfile.toEntity(): TenantEntity = TenantEntity(
    id = id.value,
    tenantCode = tenantCode,
    storeName = storeName,
    ownerName = ownerName,
    whatsapp = whatsapp,
    status = status,
    registeredAt = registeredAtEpochMillis,
    createdAt = createdAtEpochMillis,
    updatedAt = updatedAtEpochMillis
)

private fun StoreProfileEntity.toDomain(): StoreProfile = StoreProfile(
    id = id,
    tenantId = TenantId(tenantId),
    storeAddress = storeAddress,
    storePhone = storePhone,
    storeWhatsapp = storeWhatsapp,
    receiptStoreName = receiptStoreName,
    createdAtEpochMillis = createdAt,
    updatedAtEpochMillis = updatedAt
)

private fun StoreProfile.toEntity(): StoreProfileEntity = StoreProfileEntity(
    id = id,
    tenantId = tenantId.value,
    storeAddress = storeAddress,
    storePhone = storePhone,
    storeWhatsapp = storeWhatsapp,
    receiptStoreName = receiptStoreName,
    createdAt = createdAtEpochMillis,
    updatedAt = updatedAtEpochMillis
)

private fun DeviceBindingEntity.toDomain(): DeviceBindingRecord = DeviceBindingRecord(
    id = id,
    tenantId = TenantId(tenantId),
    deviceFingerprint = deviceFingerprint,
    status = DeviceBindingStatus.valueOf(bindingStatus),
    boundAtEpochMillis = boundAt,
    revokedAtEpochMillis = revokedAt,
    authorizationReference = authorizationReference,
    createdAtEpochMillis = createdAt
)

private fun DeviceBindingRecord.toEntity(): DeviceBindingEntity = DeviceBindingEntity(
    id = id,
    tenantId = tenantId.value,
    deviceFingerprint = deviceFingerprint,
    bindingStatus = status.name,
    boundAt = boundAtEpochMillis,
    revokedAt = revokedAtEpochMillis,
    authorizationReference = authorizationReference,
    createdAt = createdAtEpochMillis
)

private fun LicenseStateEntity.toDomain(): LicenseStateRecord = LicenseStateRecord(
    id = id,
    tenantId = TenantId(tenantId),
    planCode = planCode,
    subscriptionStatus = subscriptionStatus,
    demoStartedAtEpochMillis = demoStartedAt,
    demoExpiresAtEpochMillis = demoExpiresAt,
    paidPeriodStartedAtEpochMillis = paidPeriodStartedAt,
    paidPeriodExpiresAtEpochMillis = paidPeriodExpiresAt,
    graceExpiresAtEpochMillis = graceExpiresAt,
    recoveryMode = recoveryMode == 1,
    lastVerifiedAtEpochMillis = lastVerifiedAt,
    lastTrustedTimeEpochMillis = lastTrustedTime,
    lastSequence = lastSequence,
    lastPayload = lastPayload?.copyOf(),
    lastSignature = lastSignature?.copyOf(),
    clockAnomaly = clockAnomaly == 1,
    updatedAtEpochMillis = updatedAt
)

private fun LicenseStateRecord.toEntity(): LicenseStateEntity = LicenseStateEntity(
    id = id,
    tenantId = tenantId.value,
    planCode = planCode,
    subscriptionStatus = subscriptionStatus,
    demoStartedAt = demoStartedAtEpochMillis,
    demoExpiresAt = demoExpiresAtEpochMillis,
    paidPeriodStartedAt = paidPeriodStartedAtEpochMillis,
    paidPeriodExpiresAt = paidPeriodExpiresAtEpochMillis,
    graceExpiresAt = graceExpiresAtEpochMillis,
    recoveryMode = if (recoveryMode) 1 else 0,
    lastVerifiedAt = lastVerifiedAtEpochMillis,
    lastTrustedTime = lastTrustedTimeEpochMillis,
    lastSequence = lastSequence,
    lastPayload = lastPayload?.copyOf(),
    lastSignature = lastSignature?.copyOf(),
    clockAnomaly = if (clockAnomaly) 1 else 0,
    updatedAt = updatedAtEpochMillis
)

private fun UsedLicenseChallengeRecord.toEntity(): UsedLicenseChallengeEntity = UsedLicenseChallengeEntity(
    id = id,
    tenantId = tenantId.value,
    challengeId = challengeId,
    sequenceNumber = sequenceNumber,
    usedAt = usedAtEpochMillis,
    payloadHash = payloadHash
)
