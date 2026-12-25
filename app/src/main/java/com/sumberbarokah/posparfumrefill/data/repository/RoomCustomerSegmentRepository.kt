package com.sumberbarokah.posparfumrefill.data.repository

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteFullException
import androidx.room.withTransaction
import com.sumberbarokah.posparfumrefill.data.local.dao.SegmentWithCountRow
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.CustomerSegmentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CustomerSegmentMemberEntity
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerConstants
import com.sumberbarokah.posparfumrefill.domain.customer.segment.CreateCustomerSegmentInput
import com.sumberbarokah.posparfumrefill.domain.customer.segment.CustomerSegmentConstants
import com.sumberbarokah.posparfumrefill.domain.customer.segment.CustomerSegmentRecord
import com.sumberbarokah.posparfumrefill.domain.customer.segment.CustomerSegmentRepository
import com.sumberbarokah.posparfumrefill.domain.customer.segment.SegmentMembershipInput
import com.sumberbarokah.posparfumrefill.domain.customer.segment.SetCustomerSegmentActiveInput
import com.sumberbarokah.posparfumrefill.domain.customer.segment.UpdateCustomerSegmentInput
import com.sumberbarokah.posparfumrefill.domain.license.LicenseEntitlement
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import kotlinx.coroutines.CancellationException
import java.util.UUID

class RoomCustomerSegmentRepository(
    private val database: PosParfumDatabase,
    private val clockProvider: ClockProvider,
    private val monotonicExpectedWallTimeProvider: () -> Long? = { null },
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) : CustomerSegmentRepository {

    private val crmDao get() = database.crmAdvancedDao()
    private val customerDao get() = database.customerDao()

    override suspend fun listSegments(
        session: SessionContext,
        includeInactive: Boolean
    ): DomainResult<List<CustomerSegmentRecord>> = try {
        val guard = LiveAccessGuard.verify(
            database = database,
            session = session,
            nowEpochMillis = clockProvider.nowEpochMillis(),
            requireOwner = false,
            requiredPermissions = setOf(CustomerConstants.PERMISSION_VIEW_CUSTOMERS),
            requiredEntitlement = LicenseEntitlement.VIEW_HISTORY,
            expectedMonotonicWallTimeMillis = monotonicExpectedWallTimeProvider()
        )
        if (guard is DomainResult.Failure) return guard

        val effectiveIncludeInactive = session.role == UserRole.OWNER && includeInactive
        val rows = crmDao.listSegmentsWithCount(
            tenantId = session.tenantId.value,
            includeInactive = if (effectiveIncludeInactive) 1 else 0
        )
        DomainResult.Success(rows.map { it.toDomain() })
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: SQLiteException) {
        DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = "Gagal membaca daftar segmen pelanggan."
        )
    }

    override suspend fun listSegmentsForCustomer(
        session: SessionContext,
        customerId: String
    ): DomainResult<List<CustomerSegmentRecord>> = try {
        val guard = LiveAccessGuard.verify(
            database = database,
            session = session,
            nowEpochMillis = clockProvider.nowEpochMillis(),
            requireOwner = false,
            requiredPermissions = setOf(CustomerConstants.PERMISSION_VIEW_CUSTOMERS),
            requiredEntitlement = LicenseEntitlement.VIEW_HISTORY,
            expectedMonotonicWallTimeMillis = monotonicExpectedWallTimeProvider()
        )
        if (guard is DomainResult.Failure) return guard

        val tenantId = session.tenantId.value
        val customer = customerDao.getById(tenantId, customerId)
            ?: return DomainResult.Failure(
                code = ErrorCode.CUSTOMER_NOT_FOUND,
                safeMessage = "Profil pelanggan tidak ditemukan pada toko aktif."
            )
        val rows = crmDao.listSegmentsForCustomer(tenantId, customer.id)
        DomainResult.Success(rows.map { it.toDomain() })
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: SQLiteException) {
        DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = "Gagal membaca segmen pelanggan."
        )
    }

    override suspend fun createSegment(
        session: SessionContext,
        input: CreateCustomerSegmentInput
    ): DomainResult<CustomerSegmentRecord> {
        var outcome: DomainResult<CustomerSegmentRecord>? = null
        return try {
            database.withTransaction {
                val now = clockProvider.nowEpochMillis()
                val guard = LiveAccessGuard.verify(
                    database = database,
                    session = session,
                    nowEpochMillis = now,
                    requireOwner = true,
                    requiredPermissions = setOf(CustomerConstants.PERMISSION_MANAGE_CUSTOMERS),
                    requiredEntitlement = LicenseEntitlement.POS_TRANSACTION,
                    expectedMonotonicWallTimeMillis = monotonicExpectedWallTimeProvider()
                )
                if (guard is DomainResult.Failure) {
                    outcome = guard
                    return@withTransaction
                }

                val tenantId = session.tenantId.value
                val duplicate = crmDao.getSegmentByNameIgnoreCase(tenantId, input.segmentName)
                if (duplicate != null) {
                    outcome = duplicateSegmentFailure(input.segmentName)
                    return@withTransaction
                }

                val segId = idGenerator()
                val entity = CustomerSegmentEntity(
                    id = segId,
                    tenantId = tenantId,
                    segmentName = input.segmentName,
                    description = input.description,
                    isActive = 1,
                    createdAt = now,
                    updatedAt = now,
                    createdBy = session.userId.value
                )
                crmDao.insertSegment(entity)

                AuditHashChain.append(
                    dao = database.onboardingLicenseDao(),
                    tenantId = tenantId,
                    actorUserId = session.userId.value,
                    action = CustomerSegmentConstants.AUDIT_ACTION_SEGMENT_CREATED,
                    objectType = CustomerSegmentConstants.AUDIT_OBJECT_SEGMENT,
                    objectId = segId,
                    reason = "Pembuatan segmen pelanggan baru",
                    changeSummary = "segment_name=${input.segmentName}",
                    occurredAt = now,
                    idGenerator = idGenerator
                )
                outcome = DomainResult.Success(entity.toDomain(memberCount = 0), operationId = segId)
            }
            outcome ?: DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal membuat segmen pelanggan."
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: SQLiteFullException) {
            DomainResult.Failure(
                code = ErrorCode.STORAGE_FULL,
                safeMessage = "Ruang penyimpanan penuh. Segmen tidak disimpan."
            )
        } catch (sce: SQLiteConstraintException) {
            if (sce.message.orEmpty().contains("segment_name", ignoreCase = true)) {
                duplicateSegmentFailure(input.segmentName)
            } else {
                DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Segmen pelanggan melanggar aturan integritas database."
                )
            }
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal membuat segmen pelanggan di database lokal."
            )
        }
    }

    override suspend fun updateSegment(
        session: SessionContext,
        input: UpdateCustomerSegmentInput
    ): DomainResult<CustomerSegmentRecord> {
        var outcome: DomainResult<CustomerSegmentRecord>? = null
        return try {
            database.withTransaction {
                val now = clockProvider.nowEpochMillis()
                val guard = LiveAccessGuard.verify(
                    database = database,
                    session = session,
                    nowEpochMillis = now,
                    requireOwner = true,
                    requiredPermissions = setOf(CustomerConstants.PERMISSION_MANAGE_CUSTOMERS),
                    requiredEntitlement = LicenseEntitlement.POS_TRANSACTION,
                    expectedMonotonicWallTimeMillis = monotonicExpectedWallTimeProvider()
                )
                if (guard is DomainResult.Failure) {
                    outcome = guard
                    return@withTransaction
                }

                val tenantId = session.tenantId.value
                val existing = crmDao.getSegmentById(tenantId, input.segmentId)
                if (existing == null) {
                    outcome = DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Segmen pelanggan tidak ditemukan pada toko aktif."
                    )
                    return@withTransaction
                }
                val conflict = crmDao.getSegmentByNameIgnoreCase(tenantId, input.segmentName)
                if (conflict != null && conflict.id != existing.id) {
                    outcome = duplicateSegmentFailure(input.segmentName)
                    return@withTransaction
                }

                val updated = existing.copy(
                    segmentName = input.segmentName,
                    description = input.description,
                    updatedAt = now
                )
                crmDao.updateSegment(updated)

                AuditHashChain.append(
                    dao = database.onboardingLicenseDao(),
                    tenantId = tenantId,
                    actorUserId = session.userId.value,
                    action = CustomerSegmentConstants.AUDIT_ACTION_SEGMENT_UPDATED,
                    objectType = CustomerSegmentConstants.AUDIT_OBJECT_SEGMENT,
                    objectId = existing.id,
                    reason = "Pembaruan segmen pelanggan",
                    changeSummary = "segment_name=${existing.segmentName}->${input.segmentName}",
                    occurredAt = now,
                    idGenerator = idGenerator
                )
                outcome = DomainResult.Success(updated.toDomain(), operationId = existing.id)
            }
            outcome ?: DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal memperbarui segmen pelanggan."
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (sce: SQLiteConstraintException) {
            if (sce.message.orEmpty().contains("segment_name", ignoreCase = true)) {
                duplicateSegmentFailure(input.segmentName)
            } else {
                DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Perubahan segmen melanggar aturan integritas database."
                )
            }
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal memperbarui segmen pelanggan."
            )
        }
    }

    override suspend fun setSegmentActive(
        session: SessionContext,
        input: SetCustomerSegmentActiveInput
    ): DomainResult<CustomerSegmentRecord> {
        var outcome: DomainResult<CustomerSegmentRecord>? = null
        return try {
            database.withTransaction {
                val now = clockProvider.nowEpochMillis()
                val guard = LiveAccessGuard.verify(
                    database = database,
                    session = session,
                    nowEpochMillis = now,
                    requireOwner = true,
                    requiredPermissions = setOf(CustomerConstants.PERMISSION_MANAGE_CUSTOMERS),
                    requiredEntitlement = LicenseEntitlement.POS_TRANSACTION,
                    expectedMonotonicWallTimeMillis = monotonicExpectedWallTimeProvider()
                )
                if (guard is DomainResult.Failure) {
                    outcome = guard
                    return@withTransaction
                }

                val tenantId = session.tenantId.value
                val existing = crmDao.getSegmentById(tenantId, input.segmentId)
                if (existing == null) {
                    outcome = DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Segmen pelanggan tidak ditemukan pada toko aktif."
                    )
                    return@withTransaction
                }
                val targetActive = if (input.isActive) 1 else 0
                if (existing.isActive == targetActive) {
                    outcome = DomainResult.Success(existing.toDomain(), operationId = existing.id)
                    return@withTransaction
                }

                val updated = existing.copy(
                    isActive = targetActive,
                    updatedAt = now
                )
                crmDao.updateSegment(updated)

                AuditHashChain.append(
                    dao = database.onboardingLicenseDao(),
                    tenantId = tenantId,
                    actorUserId = session.userId.value,
                    action = if (input.isActive) {
                        CustomerSegmentConstants.AUDIT_ACTION_SEGMENT_ACTIVATED
                    } else {
                        CustomerSegmentConstants.AUDIT_ACTION_SEGMENT_DEACTIVATED
                    },
                    objectType = CustomerSegmentConstants.AUDIT_OBJECT_SEGMENT,
                    objectId = existing.id,
                    reason = input.reason?.trim()?.take(CustomerConstants.MAX_REASON_LENGTH)
                        ?.takeIf { it.isNotEmpty() }
                        ?: if (input.isActive) "Aktivasi segmen pelanggan" else "Penonaktifan segmen pelanggan",
                    changeSummary = "segment_name=${existing.segmentName};is_active=${existing.isActive == 1}->${input.isActive}",
                    occurredAt = now,
                    idGenerator = idGenerator
                )
                outcome = DomainResult.Success(updated.toDomain(), operationId = existing.id)
            }
            outcome ?: DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal memperbarui status segmen."
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal memperbarui status segmen di database lokal."
            )
        }
    }

    override suspend fun addCustomerToSegment(
        session: SessionContext,
        input: SegmentMembershipInput
    ): DomainResult<Unit> {
        var outcome: DomainResult<Unit>? = null
        return try {
            database.withTransaction {
                val now = clockProvider.nowEpochMillis()
                val guard = LiveAccessGuard.verify(
                    database = database,
                    session = session,
                    nowEpochMillis = now,
                    requireOwner = true,
                    requiredPermissions = setOf(CustomerConstants.PERMISSION_MANAGE_CUSTOMERS),
                    requiredEntitlement = LicenseEntitlement.POS_TRANSACTION,
                    expectedMonotonicWallTimeMillis = monotonicExpectedWallTimeProvider()
                )
                if (guard is DomainResult.Failure) {
                    outcome = guard
                    return@withTransaction
                }

                val tenantId = session.tenantId.value
                val segment = crmDao.getSegmentById(tenantId, input.segmentId)
                if (segment == null) {
                    outcome = DomainResult.Failure(
                        code = ErrorCode.TENANT_MISMATCH,
                        safeMessage = "Segmen tidak ditemukan pada toko aktif."
                    )
                    return@withTransaction
                }
                if (segment.isActive != 1) {
                    outcome = DomainResult.Failure(
                        code = ErrorCode.ITEM_INACTIVE,
                        safeMessage = "Segmen sedang nonaktif dan tidak dapat menerima anggota baru."
                    )
                    return@withTransaction
                }
                val customer = customerDao.getById(tenantId, input.customerId)
                if (customer == null) {
                    outcome = DomainResult.Failure(
                        code = ErrorCode.CUSTOMER_NOT_FOUND,
                        safeMessage = "Profil pelanggan tidak ditemukan pada toko aktif."
                    )
                    return@withTransaction
                }
                if (customer.mergedIntoCustomerId != null) {
                    outcome = DomainResult.Failure(
                        code = ErrorCode.CUSTOMER_INACTIVE,
                        safeMessage = "Profil pelanggan sudah digabung ke profil utama."
                    )
                    return@withTransaction
                }

                val existing = crmDao.getSegmentMember(tenantId, segment.id, customer.id)
                if (existing != null) {
                    // Idempotent: membership sudah ada, tidak membuat duplikat
                    outcome = DomainResult.Success(Unit, operationId = existing.id)
                    return@withTransaction
                }

                val memberId = idGenerator()
                val inserted = crmDao.insertSegmentMemberIgnore(
                    CustomerSegmentMemberEntity(
                        id = memberId,
                        tenantId = tenantId,
                        segmentId = segment.id,
                        customerId = customer.id,
                        createdAt = now,
                        createdBy = session.userId.value
                    )
                )
                if (inserted > 0L) {
                    AuditHashChain.append(
                        dao = database.onboardingLicenseDao(),
                        tenantId = tenantId,
                        actorUserId = session.userId.value,
                        action = CustomerSegmentConstants.AUDIT_ACTION_MEMBER_ADDED,
                        objectType = CustomerSegmentConstants.AUDIT_OBJECT_MEMBERSHIP,
                        objectId = memberId,
                        reason = "Penambahan pelanggan ke segmen",
                        changeSummary = "segment_name=${segment.segmentName};member_number=${customer.memberNumber}",
                        occurredAt = now,
                        idGenerator = idGenerator
                    )
                }
                outcome = DomainResult.Success(Unit, operationId = memberId)
            }
            outcome ?: DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal menambahkan pelanggan ke segmen."
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal menyimpan keanggotaan segmen."
            )
        }
    }

    override suspend fun removeCustomerFromSegment(
        session: SessionContext,
        input: SegmentMembershipInput
    ): DomainResult<Unit> {
        var outcome: DomainResult<Unit>? = null
        return try {
            database.withTransaction {
                val now = clockProvider.nowEpochMillis()
                val guard = LiveAccessGuard.verify(
                    database = database,
                    session = session,
                    nowEpochMillis = now,
                    requireOwner = true,
                    requiredPermissions = setOf(CustomerConstants.PERMISSION_MANAGE_CUSTOMERS),
                    requiredEntitlement = LicenseEntitlement.POS_TRANSACTION,
                    expectedMonotonicWallTimeMillis = monotonicExpectedWallTimeProvider()
                )
                if (guard is DomainResult.Failure) {
                    outcome = guard
                    return@withTransaction
                }

                val tenantId = session.tenantId.value
                val segment = crmDao.getSegmentById(tenantId, input.segmentId)
                if (segment == null) {
                    outcome = DomainResult.Failure(
                        code = ErrorCode.TENANT_MISMATCH,
                        safeMessage = "Segmen tidak ditemukan pada toko aktif."
                    )
                    return@withTransaction
                }
                val customer = customerDao.getById(tenantId, input.customerId)
                if (customer == null) {
                    outcome = DomainResult.Failure(
                        code = ErrorCode.CUSTOMER_NOT_FOUND,
                        safeMessage = "Profil pelanggan tidak ditemukan pada toko aktif."
                    )
                    return@withTransaction
                }

                val existing = crmDao.getSegmentMember(tenantId, segment.id, customer.id)
                if (existing == null) {
                    // Idempotent: sudah tidak tergabung
                    outcome = DomainResult.Success(Unit)
                    return@withTransaction
                }
                crmDao.deleteSegmentMember(tenantId, segment.id, customer.id)
                AuditHashChain.append(
                    dao = database.onboardingLicenseDao(),
                    tenantId = tenantId,
                    actorUserId = session.userId.value,
                    action = CustomerSegmentConstants.AUDIT_ACTION_MEMBER_REMOVED,
                    objectType = CustomerSegmentConstants.AUDIT_OBJECT_MEMBERSHIP,
                    objectId = existing.id,
                    reason = "Pengeluaran pelanggan dari segmen",
                    changeSummary = "segment_name=${segment.segmentName};member_number=${customer.memberNumber}",
                    occurredAt = now,
                    idGenerator = idGenerator
                )
                outcome = DomainResult.Success(Unit, operationId = existing.id)
            }
            outcome ?: DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal mengeluarkan pelanggan dari segmen."
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal memperbarui keanggotaan segmen."
            )
        }
    }

    private fun duplicateSegmentFailure(name: String): DomainResult.Failure = DomainResult.Failure(
        code = ErrorCode.VALIDATION_ERROR,
        safeMessage = "Nama segmen \"$name\" sudah ada pada toko ini.",
        fieldErrors = mapOf("segment_name" to FieldValidationCode.OUT_OF_RANGE)
    )

    private fun SegmentWithCountRow.toDomain(): CustomerSegmentRecord = CustomerSegmentRecord(
        id = id,
        tenantId = TenantId(tenantId),
        segmentName = segmentName,
        description = description,
        isActive = isActive == 1,
        memberCount = memberCount,
        createdAtEpochMillis = createdAt,
        updatedAtEpochMillis = updatedAt,
        createdBy = createdBy
    )

    private fun CustomerSegmentEntity.toDomain(memberCount: Int = 0): CustomerSegmentRecord =
        CustomerSegmentRecord(
            id = id,
            tenantId = TenantId(tenantId),
            segmentName = segmentName,
            description = description,
            isActive = isActive == 1,
            memberCount = memberCount,
            createdAtEpochMillis = createdAt,
            updatedAtEpochMillis = updatedAt,
            createdBy = createdBy
        )
}
