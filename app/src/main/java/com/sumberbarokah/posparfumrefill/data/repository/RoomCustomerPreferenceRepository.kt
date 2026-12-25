package com.sumberbarokah.posparfumrefill.data.repository

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteFullException
import androidx.room.withTransaction
import com.sumberbarokah.posparfumrefill.data.local.dao.PreferenceWithProductRow
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.CustomerFragrancePreferenceEntity
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerConstants
import com.sumberbarokah.posparfumrefill.domain.customer.preference.AddCustomerPreferenceInput
import com.sumberbarokah.posparfumrefill.domain.customer.preference.CustomerFragrancePreferenceRecord
import com.sumberbarokah.posparfumrefill.domain.customer.preference.CustomerPreferenceConstants
import com.sumberbarokah.posparfumrefill.domain.customer.preference.CustomerPreferenceRepository
import com.sumberbarokah.posparfumrefill.domain.customer.preference.CustomerProductOption
import com.sumberbarokah.posparfumrefill.domain.customer.preference.DeleteCustomerPreferenceInput
import com.sumberbarokah.posparfumrefill.domain.customer.preference.FragrancePreferenceType
import com.sumberbarokah.posparfumrefill.domain.license.LicenseEntitlement
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import kotlinx.coroutines.CancellationException
import java.util.UUID

class RoomCustomerPreferenceRepository(
    private val database: PosParfumDatabase,
    private val clockProvider: ClockProvider,
    private val monotonicExpectedWallTimeProvider: () -> Long? = { null },
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) : CustomerPreferenceRepository {

    private val crmDao get() = database.crmAdvancedDao()
    private val customerDao get() = database.customerDao()

    override suspend fun listPreferences(
        session: SessionContext,
        customerId: String
    ): DomainResult<List<CustomerFragrancePreferenceRecord>> = try {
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
        if (session.role != UserRole.OWNER && customer.isActive != 1) {
            return DomainResult.Failure(
                code = ErrorCode.CUSTOMER_INACTIVE,
                safeMessage = "Profil pelanggan sedang nonaktif."
            )
        }
        val rows = crmDao.listPreferencesForCustomer(tenantId, customer.id)
        DomainResult.Success(rows.mapNotNull { it.toDomain() })
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: SQLiteException) {
        DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = "Gagal membaca preferensi aroma pelanggan."
        )
    }

    override suspend fun listProductOptions(
        session: SessionContext,
        limit: Int
    ): DomainResult<List<CustomerProductOption>> = try {
        val guard = LiveAccessGuard.verify(
            database = database,
            session = session,
            nowEpochMillis = clockProvider.nowEpochMillis(),
            requireOwner = true,
            requiredPermissions = setOf(CustomerConstants.PERMISSION_MANAGE_CUSTOMERS),
            requiredEntitlement = LicenseEntitlement.VIEW_HISTORY,
            expectedMonotonicWallTimeMillis = monotonicExpectedWallTimeProvider()
        )
        if (guard is DomainResult.Failure) return guard

        val items = crmDao.listActiveProducts(session.tenantId.value, limit.coerceIn(1, 500))
        DomainResult.Success(
            items.map {
                CustomerProductOption(
                    productId = it.id,
                    productName = it.productName,
                    brand = it.brand
                )
            }
        )
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: SQLiteException) {
        DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = "Gagal memuat daftar produk untuk preferensi aroma."
        )
    }

    override suspend fun addPreference(
        session: SessionContext,
        input: AddCustomerPreferenceInput
    ): DomainResult<CustomerFragrancePreferenceRecord> {
        var outcome: DomainResult<CustomerFragrancePreferenceRecord>? = null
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

                val product = if (input.productId != null) {
                    val found = crmDao.getProductById(tenantId, input.productId)
                    if (found == null) {
                        outcome = DomainResult.Failure(
                            code = ErrorCode.TENANT_MISMATCH,
                            safeMessage = "Produk/aroma tidak ditemukan pada toko aktif."
                        )
                        return@withTransaction
                    }
                    found
                } else {
                    null
                }

                val resolvedPreferenceValue = input.preferenceText
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?: product?.productName
                    ?: return@withTransaction run {
                        outcome = DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Nilai preferensi aroma wajib diisi."
                        )
                    }

                val prefId = idGenerator()
                val entity = CustomerFragrancePreferenceEntity(
                    id = prefId,
                    tenantId = tenantId,
                    customerId = customer.id,
                    productId = product?.id,
                    preferenceType = input.preferenceType.code,
                    preferenceValue = resolvedPreferenceValue,
                    createdAt = now,
                    updatedAt = now,
                    createdBy = session.userId.value
                )
                crmDao.insertPreference(entity)

                AuditHashChain.append(
                    dao = database.onboardingLicenseDao(),
                    tenantId = tenantId,
                    actorUserId = session.userId.value,
                    action = CustomerPreferenceConstants.AUDIT_ACTION_PREFERENCE_ADDED,
                    objectType = CustomerPreferenceConstants.AUDIT_OBJECT_PREFERENCE,
                    objectId = prefId,
                    reason = "Penambahan preferensi aroma pelanggan",
                    changeSummary = "member_number=${customer.memberNumber};type=${input.preferenceType.code};has_product=${product != null}",
                    occurredAt = now,
                    idGenerator = idGenerator
                )

                outcome = DomainResult.Success(
                    CustomerFragrancePreferenceRecord(
                        id = entity.id,
                        tenantId = TenantId(tenantId),
                        customerId = entity.customerId,
                        productId = product?.id,
                        productName = product?.productName,
                        productBrand = product?.brand,
                        preferenceType = input.preferenceType,
                        preferenceValue = entity.preferenceValue,
                        createdAtEpochMillis = now,
                        updatedAtEpochMillis = now,
                        createdBy = entity.createdBy
                    ),
                    operationId = prefId
                )
            }
            outcome ?: DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal menyimpan preferensi aroma."
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: SQLiteFullException) {
            DomainResult.Failure(
                code = ErrorCode.STORAGE_FULL,
                safeMessage = "Ruang penyimpanan perangkat penuh. Preferensi tidak disimpan."
            )
        } catch (_: SQLiteConstraintException) {
            DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Preferensi aroma melanggar aturan integritas data."
            )
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal menyimpan preferensi aroma ke database lokal."
            )
        }
    }

    override suspend fun deletePreference(
        session: SessionContext,
        input: DeleteCustomerPreferenceInput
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
                val existing = crmDao.getPreferenceById(tenantId, input.preferenceId)
                if (existing == null) {
                    outcome = DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Preferensi aroma tidak ditemukan pada toko aktif."
                    )
                    return@withTransaction
                }
                crmDao.deletePreferenceById(tenantId, existing.id)
                AuditHashChain.append(
                    dao = database.onboardingLicenseDao(),
                    tenantId = tenantId,
                    actorUserId = session.userId.value,
                    action = CustomerPreferenceConstants.AUDIT_ACTION_PREFERENCE_DELETED,
                    objectType = CustomerPreferenceConstants.AUDIT_OBJECT_PREFERENCE,
                    objectId = existing.id,
                    reason = input.reason?.trim()?.take(CustomerConstants.MAX_REASON_LENGTH)
                        ?.takeIf { it.isNotEmpty() } ?: "Penghapusan preferensi aroma pelanggan",
                    changeSummary = "type=${existing.preferenceType};customer_id=${existing.customerId}",
                    occurredAt = now,
                    idGenerator = idGenerator
                )
                outcome = DomainResult.Success(Unit, operationId = existing.id)
            }
            outcome ?: DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal menghapus preferensi aroma."
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal menghapus preferensi aroma dari database lokal."
            )
        }
    }

    private fun PreferenceWithProductRow.toDomain(): CustomerFragrancePreferenceRecord? {
        val type = FragrancePreferenceType.fromCode(preferenceType) ?: return null
        return CustomerFragrancePreferenceRecord(
            id = id,
            tenantId = TenantId(tenantId),
            customerId = customerId,
            productId = productId,
            productName = productName,
            productBrand = productBrand,
            preferenceType = type,
            preferenceValue = preferenceValue,
            createdAtEpochMillis = createdAt,
            updatedAtEpochMillis = updatedAt,
            createdBy = createdBy
        )
    }
}
