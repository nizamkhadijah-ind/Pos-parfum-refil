package com.sumberbarokah.posparfumrefill.data.repository

import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteFullException
import androidx.room.withTransaction
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.DiscountApplicationEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.DiscountPolicyEntity
import com.sumberbarokah.posparfumrefill.domain.discount.ApplicableDiscountEvaluation
import com.sumberbarokah.posparfumrefill.domain.discount.CreateDiscountPolicyInput
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountApplicationRecord
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountConditionsCodec
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountPolicyRecord
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountRepository
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountType
import com.sumberbarokah.posparfumrefill.domain.discount.UpdateDiscountPolicyInput
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import java.util.UUID

/**
 * Implementasi Room untuk modul diskon dasar T08 (discount_policy & discount_application).
 * Seluruh operasi terisolasi per tenant_id dan histori discount_application bersifat append-only.
 */
class RoomDiscountRepository(
    private val database: PosParfumDatabase,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) : DiscountRepository {

    private val discountDao = database.discountDao()
    private val auditDao = database.onboardingLicenseDao()

    override suspend fun getAllPolicies(tenantId: TenantId): DomainResult<List<DiscountPolicyRecord>> = try {
        val entities = discountDao.getAllPolicies(tenantId.value)
        val mapped = ArrayList<DiscountPolicyRecord>(entities.size)
        for (entity in entities) {
            when (val res = entity.toDomain()) {
                is DomainResult.Success -> mapped += res.data
                is DomainResult.Failure -> return res
            }
        }
        DomainResult.Success(mapped)
    } catch (_: SQLiteException) {
        DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = "Gagal membaca daftar policy diskon.",
            retryable = true
        )
    }

    override suspend fun getActivePolicies(tenantId: TenantId): DomainResult<List<DiscountPolicyRecord>> = try {
        val entities = discountDao.getActivePolicies(tenantId.value)
        val mapped = ArrayList<DiscountPolicyRecord>(entities.size)
        for (entity in entities) {
            when (val res = entity.toDomain()) {
                is DomainResult.Success -> mapped += res.data
                is DomainResult.Failure -> return res
            }
        }
        DomainResult.Success(mapped)
    } catch (_: SQLiteException) {
        DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = "Gagal membaca policy diskon aktif.",
            retryable = true
        )
    }

    override suspend fun getPolicyById(
        tenantId: TenantId,
        policyId: String
    ): DomainResult<DiscountPolicyRecord?> = try {
        val entity = discountDao.getPolicyById(tenantId.value, policyId)
            ?: return DomainResult.Success(null)
        when (val res = entity.toDomain()) {
            is DomainResult.Success -> DomainResult.Success(res.data)
            is DomainResult.Failure -> res
        }
    } catch (_: SQLiteException) {
        DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = "Gagal memuat detail policy diskon.",
            retryable = true
        )
    }

    override suspend fun createPolicyAtomic(
        tenantId: TenantId,
        actorUserId: UserId,
        input: CreateDiscountPolicyInput,
        conditionsJson: String,
        nowEpochMillis: Long,
        newPolicyId: String
    ): DomainResult<DiscountPolicyRecord> = try {
        val created = database.withTransaction {
            val entity = DiscountPolicyEntity(
                id = newPolicyId,
                tenantId = tenantId.value,
                name = input.name.trim(),
                discountType = input.discountType.name,
                value = input.value,
                conditionsJson = conditionsJson,
                startsAt = input.startsAtEpochMillis,
                endsAt = input.endsAtEpochMillis,
                isActive = 1,
                createdBy = actorUserId.value,
                createdAt = nowEpochMillis
            )
            discountDao.insertPolicy(entity)

            AuditHashChain.append(
                dao = auditDao,
                tenantId = tenantId.value,
                actorUserId = actorUserId.value,
                action = "DISCOUNT_POLICY_CREATED",
                objectType = "discount_policy",
                objectId = entity.id,
                reason = "Pembuatan policy diskon dasar OWNER",
                changeSummary = "name=${entity.name};type=${entity.discountType};value=${entity.value};scope=${input.scope.name}",
                occurredAt = nowEpochMillis,
                idGenerator = idGenerator
            )
            entity
        }
        when (val mapped = created.toDomain()) {
            is DomainResult.Success -> DomainResult.Success(mapped.data, operationId = created.id)
            is DomainResult.Failure -> mapped
        }
    } catch (_: SQLiteFullException) {
        DomainResult.Failure(
            code = ErrorCode.STORAGE_FULL,
            safeMessage = "Penyimpanan penuh. Kosongkan ruang perangkat sebelum membuat policy diskon.",
            retryable = false
        )
    } catch (_: SQLiteException) {
        DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = "Gagal menyimpan policy diskon baru.",
            retryable = true
        )
    }

    override suspend fun updatePolicyAtomic(
        tenantId: TenantId,
        actorUserId: UserId,
        input: UpdateDiscountPolicyInput,
        conditionsJson: String,
        nowEpochMillis: Long
    ): DomainResult<DiscountPolicyRecord> = try {
        val txResult: DomainResult<DiscountPolicyEntity> = database.withTransaction {
            val existing = discountDao.getPolicyById(tenantId.value, input.policyId)
                ?: return@withTransaction DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Policy diskon tidak ditemukan pada toko aktif."
                )

            val updated = existing.copy(
                name = input.name.trim(),
                discountType = input.discountType.name,
                value = input.value,
                conditionsJson = conditionsJson,
                startsAt = input.startsAtEpochMillis,
                endsAt = input.endsAtEpochMillis,
                isActive = if (input.isActive) 1 else 0
            )
            val rows = discountDao.updatePolicy(updated)
            if (rows != 1) {
                return@withTransaction DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Gagal memperbarui policy diskon.",
                    retryable = true
                )
            }

            AuditHashChain.append(
                dao = auditDao,
                tenantId = tenantId.value,
                actorUserId = actorUserId.value,
                action = "DISCOUNT_POLICY_UPDATED",
                objectType = "discount_policy",
                objectId = updated.id,
                reason = "Perubahan policy diskon dasar OWNER",
                changeSummary = "name=${updated.name};type=${updated.discountType};value=${updated.value};active=${updated.isActive}",
                occurredAt = nowEpochMillis,
                idGenerator = idGenerator
            )
            DomainResult.Success(updated, operationId = updated.id)
        }

        when (txResult) {
            is DomainResult.Failure -> txResult
            is DomainResult.Success -> when (val mapped = txResult.data.toDomain()) {
                is DomainResult.Success -> DomainResult.Success(mapped.data, operationId = txResult.operationId)
                is DomainResult.Failure -> mapped
            }
        }
    } catch (_: SQLiteFullException) {
        DomainResult.Failure(
            code = ErrorCode.STORAGE_FULL,
            safeMessage = "Penyimpanan penuh. Tidak dapat memperbarui policy diskon.",
            retryable = false
        )
    } catch (_: SQLiteException) {
        DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = "Gagal memperbarui policy diskon.",
            retryable = true
        )
    }

    override suspend fun deactivatePolicyAtomic(
        tenantId: TenantId,
        actorUserId: UserId,
        policyId: String,
        nowEpochMillis: Long
    ): DomainResult<DiscountPolicyRecord> = try {
        val txResult: DomainResult<DiscountPolicyEntity> = database.withTransaction {
            val existing = discountDao.getPolicyById(tenantId.value, policyId)
                ?: return@withTransaction DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Policy diskon tidak ditemukan pada toko aktif."
                )

            discountDao.deactivatePolicy(tenantId.value, policyId)
            val updated = existing.copy(isActive = 0)

            AuditHashChain.append(
                dao = auditDao,
                tenantId = tenantId.value,
                actorUserId = actorUserId.value,
                action = "DISCOUNT_POLICY_DEACTIVATED",
                objectType = "discount_policy",
                objectId = updated.id,
                reason = "Penonaktifan policy diskon dasar OWNER",
                changeSummary = "name=${updated.name};is_active=0",
                occurredAt = nowEpochMillis,
                idGenerator = idGenerator
            )
            DomainResult.Success(updated, operationId = updated.id)
        }

        when (txResult) {
            is DomainResult.Failure -> txResult
            is DomainResult.Success -> when (val mapped = txResult.data.toDomain()) {
                is DomainResult.Success -> DomainResult.Success(mapped.data, operationId = txResult.operationId)
                is DomainResult.Failure -> mapped
            }
        }
    } catch (_: SQLiteFullException) {
        DomainResult.Failure(
            code = ErrorCode.STORAGE_FULL,
            safeMessage = "Penyimpanan penuh. Tidak dapat menonaktifkan policy diskon.",
            retryable = false
        )
    } catch (_: SQLiteException) {
        DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = "Gagal menonaktifkan policy diskon.",
            retryable = true
        )
    }

    override suspend fun recordDiscountApplication(
        tenantId: TenantId,
        transactionId: String,
        evaluation: ApplicableDiscountEvaluation,
        nowEpochMillis: Long,
        newApplicationId: String
    ): DomainResult<DiscountApplicationRecord> = try {
        val saved = database.withTransaction {
            val entity = DiscountApplicationEntity(
                id = newApplicationId,
                tenantId = tenantId.value,
                transactionId = transactionId,
                discountPolicyId = evaluation.policy.id,
                policyNameSnapshot = evaluation.policy.name,
                discountTypeSnapshot = evaluation.policy.discountType.name,
                valueSnapshot = evaluation.policy.value,
                conditionsSnapshot = evaluation.conditionsSnapshotJson,
                actualDiscount = evaluation.actualDiscount.amount,
                createdAt = nowEpochMillis
            )
            discountDao.insertDiscountApplication(entity)
            entity
        }
        when (val mapped = saved.toDomain()) {
            is DomainResult.Success -> DomainResult.Success(mapped.data, operationId = saved.id)
            is DomainResult.Failure -> mapped
        }
    } catch (_: SQLiteFullException) {
        DomainResult.Failure(
            code = ErrorCode.STORAGE_FULL,
            safeMessage = "Penyimpanan penuh. Snapshot diskon tidak dapat disimpan.",
            retryable = false
        )
    } catch (_: SQLiteException) {
        DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = "Gagal menyimpan snapshot penerapan diskon.",
            retryable = true
        )
    }

    override suspend fun getApplicationsByTransaction(
        tenantId: TenantId,
        transactionId: String
    ): DomainResult<List<DiscountApplicationRecord>> = try {
        val entities = discountDao.getApplicationsByTransaction(tenantId.value, transactionId)
        val mapped = ArrayList<DiscountApplicationRecord>(entities.size)
        for (entity in entities) {
            when (val res = entity.toDomain()) {
                is DomainResult.Success -> mapped += res.data
                is DomainResult.Failure -> return res
            }
        }
        DomainResult.Success(mapped)
    } catch (_: SQLiteException) {
        DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = "Gagal membaca histori snapshot diskon transaksi.",
            retryable = true
        )
    }
}

private fun DiscountPolicyEntity.toDomain(): DomainResult<DiscountPolicyRecord> {
    val parsedType = DiscountType.fromRaw(discountType)
        ?: return DomainResult.Failure(
            code = ErrorCode.VALIDATION_ERROR,
            safeMessage = "Jenis diskon pada policy tidak valid."
        )
    val parsedConditions = when (val res = DiscountConditionsCodec.decodeConditions(conditionsJson)) {
        is DomainResult.Success -> res.data
        is DomainResult.Failure -> return res
    }
    return DomainResult.Success(
        DiscountPolicyRecord(
            id = id,
            tenantId = TenantId(tenantId),
            name = name,
            discountType = parsedType,
            value = value,
            conditions = parsedConditions,
            conditionsJson = conditionsJson,
            startsAtEpochMillis = startsAt,
            endsAtEpochMillis = endsAt,
            isActive = isActive == 1,
            createdBy = UserId(createdBy),
            createdAtEpochMillis = createdAt
        )
    )
}

private fun DiscountApplicationEntity.toDomain(): DomainResult<DiscountApplicationRecord> {
    val parsedType = DiscountType.fromRaw(discountTypeSnapshot)
        ?: return DomainResult.Failure(
            code = ErrorCode.VALIDATION_ERROR,
            safeMessage = "Snapshot jenis diskon tidak valid."
        )
    return DomainResult.Success(
        DiscountApplicationRecord(
            id = id,
            tenantId = TenantId(tenantId),
            transactionId = transactionId,
            discountPolicyId = discountPolicyId,
            policyNameSnapshot = policyNameSnapshot,
            discountTypeSnapshot = parsedType,
            valueSnapshot = valueSnapshot,
            conditionsSnapshotJson = conditionsSnapshot,
            actualDiscount = Rupiah(actualDiscount),
            createdAtEpochMillis = createdAt
        )
    )
}
