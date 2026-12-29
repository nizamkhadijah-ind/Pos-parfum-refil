package com.sumberbarokah.posparfumrefill.data.repository

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteFullException
import androidx.room.withTransaction
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppMetadataEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CustomerProfileEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.SaleTransactionEntity
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.customer.CreateCustomerInput
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerConstants
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerDetailRecord
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerPhoneNormalizer
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerProfileRecord
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerRepository
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerStatusFilter
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerTransactionSummary
import com.sumberbarokah.posparfumrefill.domain.customer.LinkAnonymousTransactionInput
import com.sumberbarokah.posparfumrefill.domain.customer.LinkAnonymousTransactionResult
import com.sumberbarokah.posparfumrefill.domain.customer.PhoneNormalizationResult
import com.sumberbarokah.posparfumrefill.domain.customer.SetCustomerActiveInput
import com.sumberbarokah.posparfumrefill.domain.customer.UpdateCustomerInput
import com.sumberbarokah.posparfumrefill.domain.license.LicenseEntitlement
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

/**
 * Implementasi Room transaksional untuk T16 Profil Pelanggan dan Member.
 *
 * Jaminan:
 * - Isolasi ketat berdasarkan `session.tenantId`.
 * - Generator nomor member tetap `CST` memakai counter persisten atomik per tenant di
 *   `app_metadata` (`customer_member_seq:<tenantId>`) di dalam `withTransaction` + `Mutex`
 *   (bukan `COUNT(*)`), sehingga aman terhadap transaksi bersamaan, kegagalan/rollback,
 *   dan tidak pernah menggunakan ulang nomor yang sudah terbit.
 * - Normalisasi nomor WhatsApp sebelum pemeriksaan duplikasi + partial UNIQUE index DB.
 * - Tidak ada opsi override OWNER untuk duplikasi WhatsApp.
 * - Consent pemasaran WhatsApp default `false` dan tidak pernah diaktifkan otomatis.
 * - Pengaitan transaksi Pelanggan Umum hanya oleh OWNER, tercatat di `audit_log` hash chain,
 *   dan HANYA memperbarui `sale_transaction.customer_id` tanpa menyentuh snapshot historis.
 */
class RoomCustomerRepository(
    private val database: PosParfumDatabase,
    private val clockProvider: ClockProvider,
    private val monotonicExpectedWallTimeProvider: () -> Long? = { null },
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
    internal val onAfterInsertBeforeCommitForTest: (suspend (customerId: String, memberNumber: String) -> Unit)? = null
) : CustomerRepository {

    private val customerDao get() = database.customerDao()
    private val appMetadataDao get() = database.appMetadataDao()
    private val writeMutex = Mutex()

    override suspend fun searchCustomers(
        session: SessionContext,
        query: String,
        statusFilter: CustomerStatusFilter,
        limit: Int
    ): DomainResult<List<CustomerProfileRecord>> = try {
        val guard = LiveAccessGuard.verify(
            database = database,
            session = session,
            nowEpochMillis = clockProvider.nowEpochMillis(),
            requireOwner = false,
            requiredPermissions = setOf(CustomerConstants.PERMISSION_VIEW_CUSTOMERS),
            requiredEntitlement = LicenseEntitlement.VIEW_HISTORY,
            expectedMonotonicWallTimeMillis = monotonicExpectedWallTimeProvider()
        )
        if (guard is DomainResult.Failure) {
            guard
        } else {
            val params = buildCustomerSearchParams(session, query, statusFilter, limit)
            val rows = customerDao.listCustomers(
                tenantId = session.tenantId.value,
                activeOnly = params.activeOnly,
                inactiveOnly = params.inactiveOnly,
                hasQuery = params.hasQuery,
                textPattern = params.textPattern,
                rawPhonePattern = params.rawPhonePattern,
                hasNormalizedPhone = params.hasNormalizedPhone,
                normalizedPhonePattern = params.normalizedPhonePattern,
                limit = params.limit
            )
            DomainResult.Success(rows.map { it.toDomainRecord() })
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: SQLiteException) {
        DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = "Gagal membaca daftar pelanggan dari penyimpanan lokal."
        )
    }

    override fun observeCustomers(
        session: SessionContext,
        query: String,
        statusFilter: CustomerStatusFilter,
        limit: Int
    ): Flow<DomainResult<List<CustomerProfileRecord>>> = flow {
        val guard = LiveAccessGuard.verify(
            database = database,
            session = session,
            nowEpochMillis = clockProvider.nowEpochMillis(),
            requireOwner = false,
            requiredPermissions = setOf(CustomerConstants.PERMISSION_VIEW_CUSTOMERS),
            requiredEntitlement = LicenseEntitlement.VIEW_HISTORY,
            expectedMonotonicWallTimeMillis = monotonicExpectedWallTimeProvider()
        )
        if (guard is DomainResult.Failure) {
            emit(guard)
            return@flow
        }
        val params = buildCustomerSearchParams(session, query, statusFilter, limit)
        emitAll(
            customerDao.observeCustomers(
                tenantId = session.tenantId.value,
                activeOnly = params.activeOnly,
                inactiveOnly = params.inactiveOnly,
                hasQuery = params.hasQuery,
                textPattern = params.textPattern,
                rawPhonePattern = params.rawPhonePattern,
                hasNormalizedPhone = params.hasNormalizedPhone,
                normalizedPhonePattern = params.normalizedPhonePattern,
                limit = params.limit
            )
                .distinctUntilChanged()
                .map { rows ->
                    DomainResult.Success(rows.map { it.toDomainRecord() }) as DomainResult<List<CustomerProfileRecord>>
                }
        )
    }.catch { error ->
        if (error is CancellationException) throw error
        if (error is SQLiteException) {
            emit(
                DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Gagal membaca daftar pelanggan dari penyimpanan lokal."
                )
            )
        } else {
            throw error
        }
    }

    override suspend fun getCustomerDetail(
        session: SessionContext,
        customerId: String
    ): DomainResult<CustomerDetailRecord> = try {
        val guard = LiveAccessGuard.verify(
            database = database,
            session = session,
            nowEpochMillis = clockProvider.nowEpochMillis(),
            requireOwner = false,
            requiredPermissions = setOf(CustomerConstants.PERMISSION_VIEW_CUSTOMERS),
            requiredEntitlement = LicenseEntitlement.VIEW_HISTORY,
            expectedMonotonicWallTimeMillis = monotonicExpectedWallTimeProvider()
        )
        if (guard is DomainResult.Failure) {
            guard
        } else {
            val cleanId = customerId.trim()
            val entity = if (cleanId.isEmpty()) null else customerDao.getById(session.tenantId.value, cleanId)
            if (entity == null) {
                DomainResult.Failure(
                    code = ErrorCode.CUSTOMER_NOT_FOUND,
                    safeMessage = "Profil pelanggan tidak ditemukan pada toko aktif."
                )
            } else if (session.role != UserRole.OWNER && entity.isActive != 1) {
                DomainResult.Failure(
                    code = ErrorCode.CUSTOMER_INACTIVE,
                    safeMessage = "Profil pelanggan sedang nonaktif."
                )
            } else {
                val transactions = customerDao.getTransactionsForCustomer(
                    tenantId = session.tenantId.value,
                    customerId = entity.id,
                    limit = 50
                ).map { it.toCustomerTransactionSummary() }
                DomainResult.Success(
                    CustomerDetailRecord(
                        profile = entity.toDomainRecord(),
                        recentTransactions = transactions
                    )
                )
            }
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: SQLiteException) {
        DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = "Gagal memuat detail pelanggan dari penyimpanan lokal."
        )
    }

    override fun observeCustomerDetail(
        session: SessionContext,
        customerId: String
    ): Flow<DomainResult<CustomerDetailRecord>> = flow {
        val guard = LiveAccessGuard.verify(
            database = database,
            session = session,
            nowEpochMillis = clockProvider.nowEpochMillis(),
            requireOwner = false,
            requiredPermissions = setOf(CustomerConstants.PERMISSION_VIEW_CUSTOMERS),
            requiredEntitlement = LicenseEntitlement.VIEW_HISTORY,
            expectedMonotonicWallTimeMillis = monotonicExpectedWallTimeProvider()
        )
        if (guard is DomainResult.Failure) {
            emit(guard)
            return@flow
        }
        val cleanId = customerId.trim()
        if (cleanId.isEmpty()) {
            emit(
                DomainResult.Failure(
                    code = ErrorCode.CUSTOMER_NOT_FOUND,
                    safeMessage = "Profil pelanggan tidak ditemukan pada toko aktif."
                )
            )
            return@flow
        }
        val tenantId = session.tenantId.value
        val detailFlow = combine(
            customerDao.observeById(tenantId, cleanId).distinctUntilChanged(),
            customerDao.observeTransactionsForCustomer(tenantId, cleanId, limit = 50).distinctUntilChanged()
        ) { entity, transactions ->
            when {
                entity == null -> DomainResult.Failure(
                    code = ErrorCode.CUSTOMER_NOT_FOUND,
                    safeMessage = "Profil pelanggan tidak ditemukan pada toko aktif."
                )
                session.role != UserRole.OWNER && entity.isActive != 1 -> DomainResult.Failure(
                    code = ErrorCode.CUSTOMER_INACTIVE,
                    safeMessage = "Profil pelanggan sedang nonaktif."
                )
                else -> DomainResult.Success(
                    CustomerDetailRecord(
                        profile = entity.toDomainRecord(),
                        recentTransactions = transactions.map { it.toCustomerTransactionSummary() }
                    )
                )
            }
        }.distinctUntilChanged()
        emitAll(detailFlow)
    }.catch { error ->
        if (error is CancellationException) throw error
        if (error is SQLiteException) {
            emit(
                DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Gagal memuat detail pelanggan dari penyimpanan lokal."
                )
            )
        } else {
            throw error
        }
    }

    override suspend fun createCustomer(
        session: SessionContext,
        input: CreateCustomerInput
    ): DomainResult<CustomerProfileRecord> = writeMutex.withLock {
        val nameValidation = validateName(input.name)
        if (nameValidation is DomainResult.Failure) return@withLock nameValidation
        val cleanName = (nameValidation as DomainResult.Success).data

        val normalizedPhone = when (val res = CustomerPhoneNormalizer.normalize(input.phone)) {
            PhoneNormalizationResult.Empty -> null
            is PhoneNormalizationResult.Valid -> res.canonicalDigits
            is PhoneNormalizationResult.Invalid -> return@withLock DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = res.message,
                fieldErrors = mapOf("phone" to FieldValidationCode.OUT_OF_RANGE)
            )
        }
        val cleanAddress = input.address?.trim()?.take(CustomerConstants.MAX_ADDRESS_LENGTH)
            ?.takeIf { it.isNotEmpty() }

        var outcome: DomainResult<CustomerProfileRecord>? = null
        try {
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
                if (normalizedPhone != null) {
                    val existing = customerDao.getByNormalizedPhone(tenantId, normalizedPhone)
                    if (existing != null) {
                        outcome = duplicatePhoneFailure(existing)
                        return@withTransaction
                    }
                }

                val memberNumber = allocateNextMemberNumberLocked(tenantId, now)
                val customerId = idGenerator()
                val entity = CustomerProfileEntity(
                    id = customerId,
                    tenantId = tenantId,
                    memberNumber = memberNumber,
                    name = cleanName,
                    phone = normalizedPhone,
                    address = cleanAddress,
                    whatsappMarketingConsent = if (input.whatsappMarketingConsent) 1 else 0,
                    isActive = 1,
                    mergedIntoCustomerId = null,
                    createdAt = now,
                    updatedAt = now
                )
                customerDao.insertCustomer(entity)

                // Test hook to verify rollback preserves sequence integrity on mid-transaction failure
                onAfterInsertBeforeCommitForTest?.invoke(customerId, memberNumber)

                AuditHashChain.append(
                    dao = database.onboardingLicenseDao(),
                    tenantId = tenantId,
                    actorUserId = session.userId.value,
                    action = CustomerConstants.AUDIT_ACTION_CUSTOMER_CREATED,
                    objectType = CustomerConstants.AUDIT_OBJECT_CUSTOMER,
                    objectId = customerId,
                    reason = "Registrasi profil pelanggan baru",
                    changeSummary = "member_number=$memberNumber;name=$cleanName;has_phone=${normalizedPhone != null};consent=${input.whatsappMarketingConsent}",
                    occurredAt = now,
                    idGenerator = idGenerator
                )
                outcome = DomainResult.Success(entity.toDomainRecord(), operationId = customerId)
            }
            outcome ?: DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal menyimpan profil pelanggan."
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: SQLiteFullException) {
            DomainResult.Failure(
                code = ErrorCode.STORAGE_FULL,
                safeMessage = "Ruang penyimpanan perangkat penuh. Profil pelanggan tidak disimpan."
            )
        } catch (sce: SQLiteConstraintException) {
            val msg = sce.message.orEmpty()
            if (msg.contains("phone", ignoreCase = true) || msg.contains("index_customer_profile_tenant_id_phone", ignoreCase = true)) {
                DomainResult.Failure(
                    code = ErrorCode.DUPLICATE_CUSTOMER_PHONE,
                    safeMessage = "Nomor WhatsApp sudah digunakan oleh profil pelanggan lain pada toko ini.",
                    fieldErrors = mapOf("phone" to FieldValidationCode.OUT_OF_RANGE)
                )
            } else {
                DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Data pelanggan melanggar aturan keunikan atau integritas database."
                )
            }
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal menyimpan profil pelanggan ke database lokal."
            )
        }
    }

    override suspend fun updateCustomer(
        session: SessionContext,
        input: UpdateCustomerInput
    ): DomainResult<CustomerProfileRecord> = writeMutex.withLock {
        val cleanId = input.customerId.trim()
        if (cleanId.isEmpty()) {
            return@withLock DomainResult.Failure(
                code = ErrorCode.CUSTOMER_NOT_FOUND,
                safeMessage = "Profil pelanggan tidak valid."
            )
        }
        val nameValidation = validateName(input.name)
        if (nameValidation is DomainResult.Failure) return@withLock nameValidation
        val cleanName = (nameValidation as DomainResult.Success).data

        val normalizedPhone = when (val res = CustomerPhoneNormalizer.normalize(input.phone)) {
            PhoneNormalizationResult.Empty -> null
            is PhoneNormalizationResult.Valid -> res.canonicalDigits
            is PhoneNormalizationResult.Invalid -> return@withLock DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = res.message,
                fieldErrors = mapOf("phone" to FieldValidationCode.OUT_OF_RANGE)
            )
        }
        val cleanAddress = input.address?.trim()?.take(CustomerConstants.MAX_ADDRESS_LENGTH)
            ?.takeIf { it.isNotEmpty() }

        var outcome: DomainResult<CustomerProfileRecord>? = null
        try {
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
                val existing = customerDao.getById(tenantId, cleanId)
                if (existing == null) {
                    outcome = DomainResult.Failure(
                        code = ErrorCode.CUSTOMER_NOT_FOUND,
                        safeMessage = "Profil pelanggan tidak ditemukan pada toko aktif."
                    )
                    return@withTransaction
                }

                if (normalizedPhone != null) {
                    val conflict = customerDao.getByNormalizedPhone(tenantId, normalizedPhone)
                    if (conflict != null && conflict.id != existing.id) {
                        outcome = duplicatePhoneFailure(conflict)
                        return@withTransaction
                    }
                }

                // Preserve immutable memberNumber, tenantId, createdAt, isActive
                val updated = existing.copy(
                    name = cleanName,
                    phone = normalizedPhone,
                    address = cleanAddress,
                    whatsappMarketingConsent = if (input.whatsappMarketingConsent) 1 else 0,
                    updatedAt = now
                )
                customerDao.updateCustomer(updated)

                AuditHashChain.append(
                    dao = database.onboardingLicenseDao(),
                    tenantId = tenantId,
                    actorUserId = session.userId.value,
                    action = CustomerConstants.AUDIT_ACTION_CUSTOMER_UPDATED,
                    objectType = CustomerConstants.AUDIT_OBJECT_CUSTOMER,
                    objectId = existing.id,
                    reason = "Pembaruan profil pelanggan",
                    changeSummary = "member_number=${existing.memberNumber};name=${existing.name}->$cleanName;" +
                        "phone_changed=${existing.phone != normalizedPhone};" +
                        "consent=${existing.whatsappMarketingConsent == 1}->${input.whatsappMarketingConsent}",
                    occurredAt = now,
                    idGenerator = idGenerator
                )
                outcome = DomainResult.Success(updated.toDomainRecord(), operationId = existing.id)
            }
            outcome ?: DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal memperbarui profil pelanggan."
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: SQLiteFullException) {
            DomainResult.Failure(
                code = ErrorCode.STORAGE_FULL,
                safeMessage = "Ruang penyimpanan perangkat penuh. Perubahan profil tidak disimpan."
            )
        } catch (sce: SQLiteConstraintException) {
            val msg = sce.message.orEmpty()
            if (msg.contains("phone", ignoreCase = true) || msg.contains("index_customer_profile_tenant_id_phone", ignoreCase = true)) {
                DomainResult.Failure(
                    code = ErrorCode.DUPLICATE_CUSTOMER_PHONE,
                    safeMessage = "Nomor WhatsApp sudah digunakan oleh profil pelanggan lain pada toko ini.",
                    fieldErrors = mapOf("phone" to FieldValidationCode.OUT_OF_RANGE)
                )
            } else {
                DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Perubahan melanggar aturan integritas profil pelanggan."
                )
            }
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal memperbarui profil pelanggan di database lokal."
            )
        }
    }

    override suspend fun setCustomerActive(
        session: SessionContext,
        input: SetCustomerActiveInput
    ): DomainResult<CustomerProfileRecord> = writeMutex.withLock {
        val cleanId = input.customerId.trim()
        val cleanReason = input.reason?.trim()?.take(CustomerConstants.MAX_REASON_LENGTH)
            ?.takeIf { it.isNotEmpty() }
            ?: if (input.isActive) "Aktivasi kembali profil pelanggan" else "Penonaktifan profil pelanggan"

        var outcome: DomainResult<CustomerProfileRecord>? = null
        try {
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
                val existing = customerDao.getById(tenantId, cleanId)
                if (existing == null) {
                    outcome = DomainResult.Failure(
                        code = ErrorCode.CUSTOMER_NOT_FOUND,
                        safeMessage = "Profil pelanggan tidak ditemukan pada toko aktif."
                    )
                    return@withTransaction
                }

                val targetActive = if (input.isActive) 1 else 0
                if (existing.isActive == targetActive) {
                    outcome = DomainResult.Success(existing.toDomainRecord(), operationId = existing.id)
                    return@withTransaction
                }

                val updated = existing.copy(
                    isActive = targetActive,
                    updatedAt = now
                )
                customerDao.updateCustomer(updated)

                // Note: sequence counter in app_metadata is NEVER decremented; member_number is never reused.
                AuditHashChain.append(
                    dao = database.onboardingLicenseDao(),
                    tenantId = tenantId,
                    actorUserId = session.userId.value,
                    action = if (input.isActive) {
                        CustomerConstants.AUDIT_ACTION_CUSTOMER_ACTIVATED
                    } else {
                        CustomerConstants.AUDIT_ACTION_CUSTOMER_DEACTIVATED
                    },
                    objectType = CustomerConstants.AUDIT_OBJECT_CUSTOMER,
                    objectId = existing.id,
                    reason = cleanReason,
                    changeSummary = "member_number=${existing.memberNumber};is_active=${existing.isActive == 1}->${input.isActive}",
                    occurredAt = now,
                    idGenerator = idGenerator
                )
                outcome = DomainResult.Success(updated.toDomainRecord(), operationId = existing.id)
            }
            outcome ?: DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal memperbarui status profil pelanggan."
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal memperbarui status profil pelanggan di database lokal."
            )
        }
    }

    override suspend fun listUnlinkedTransactions(
        session: SessionContext,
        query: String,
        limit: Int
    ): DomainResult<List<CustomerTransactionSummary>> = try {
        val guard = LiveAccessGuard.verify(
            database = database,
            session = session,
            nowEpochMillis = clockProvider.nowEpochMillis(),
            requireOwner = true,
            requiredPermissions = setOf(CustomerConstants.PERMISSION_LINK_ANONYMOUS_TRANSACTION),
            requiredEntitlement = LicenseEntitlement.VIEW_HISTORY,
            expectedMonotonicWallTimeMillis = monotonicExpectedWallTimeProvider()
        )
        if (guard is DomainResult.Failure) {
            guard
        } else {
            val safeLimit = limit.coerceIn(1, 200)
            val queryTrimmed = query.trim()
            val hasQuery = if (queryTrimmed.isEmpty()) 0 else 1
            val textPattern = if (hasQuery == 1) toContainsLikePattern(queryTrimmed.lowercase()) else ""
            val rows = customerDao.getUnlinkedTransactions(
                tenantId = session.tenantId.value,
                hasQuery = hasQuery,
                textPattern = textPattern,
                limit = safeLimit
            )
            DomainResult.Success(rows.map { it.toCustomerTransactionSummary() })
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: SQLiteException) {
        DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = "Gagal membaca daftar transaksi Pelanggan Umum."
        )
    }

    override suspend fun linkAnonymousTransaction(
        session: SessionContext,
        input: LinkAnonymousTransactionInput
    ): DomainResult<LinkAnonymousTransactionResult> = writeMutex.withLock {
        val cleanTxId = input.transactionId.trim()
        val cleanCustomerId = input.customerId.trim()
        val cleanReason = input.reason.trim().take(CustomerConstants.MAX_REASON_LENGTH)
        if (cleanReason.isEmpty()) {
            return@withLock DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Alasan pengaitan transaksi wajib diisi.",
                fieldErrors = mapOf("reason" to FieldValidationCode.REQUIRED)
            )
        }
        if (cleanTxId.isEmpty() || cleanCustomerId.isEmpty()) {
            return@withLock DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Pilih transaksi dan profil pelanggan yang valid."
            )
        }

        var outcome: DomainResult<LinkAnonymousTransactionResult>? = null
        try {
            database.withTransaction {
                val now = clockProvider.nowEpochMillis()
                val guard = LiveAccessGuard.verify(
                    database = database,
                    session = session,
                    nowEpochMillis = now,
                    requireOwner = true,
                    requiredPermissions = setOf(CustomerConstants.PERMISSION_LINK_ANONYMOUS_TRANSACTION),
                    requiredEntitlement = LicenseEntitlement.VIEW_HISTORY,
                    expectedMonotonicWallTimeMillis = monotonicExpectedWallTimeProvider()
                )
                if (guard is DomainResult.Failure) {
                    outcome = guard
                    return@withTransaction
                }

                val tenantId = session.tenantId.value
                val customer = customerDao.getById(tenantId, cleanCustomerId)
                if (customer == null) {
                    outcome = DomainResult.Failure(
                        code = ErrorCode.CUSTOMER_NOT_FOUND,
                        safeMessage = "Profil pelanggan tujuan tidak ditemukan pada toko aktif."
                    )
                    return@withTransaction
                }
                if (customer.isActive != 1) {
                    outcome = DomainResult.Failure(
                        code = ErrorCode.CUSTOMER_INACTIVE,
                        safeMessage = "Profil pelanggan nonaktif tidak dapat menerima pengaitan transaksi baru."
                    )
                    return@withTransaction
                }

                val tx = customerDao.getSaleTransactionById(tenantId, cleanTxId)
                if (tx == null) {
                    outcome = DomainResult.Failure(
                        code = ErrorCode.TENANT_MISMATCH,
                        safeMessage = "Transaksi tidak ditemukan pada toko aktif."
                    )
                    return@withTransaction
                }
                if (tx.customerId != null) {
                    outcome = DomainResult.Failure(
                        code = ErrorCode.TRANSACTION_ALREADY_LINKED,
                        safeMessage = "Transaksi ${tx.transactionNumber} sudah terhubung ke profil pelanggan."
                    )
                    return@withTransaction
                }

                // Update ONLY customer_id; historical snapshots, items, payments, discounts, stock, refunds untouched!
                val updatedRows = customerDao.linkTransactionCustomerIdOnly(
                    tenantId = tenantId,
                    transactionId = tx.id,
                    customerId = customer.id
                )
                if (updatedRows != 1) {
                    outcome = DomainResult.Failure(
                        code = ErrorCode.TRANSACTION_ALREADY_LINKED,
                        safeMessage = "Transaksi sudah dikaitkan oleh operasi lain."
                    )
                    return@withTransaction
                }

                AuditHashChain.append(
                    dao = database.onboardingLicenseDao(),
                    tenantId = tenantId,
                    actorUserId = session.userId.value,
                    action = CustomerConstants.AUDIT_ACTION_TRANSACTION_LINKED,
                    objectType = CustomerConstants.AUDIT_OBJECT_SALE_TRANSACTION,
                    objectId = tx.id,
                    reason = cleanReason,
                    changeSummary = "transaction_number=${tx.transactionNumber};customer_id=null->${customer.id};" +
                        "linked_member=${customer.memberNumber};historical_snapshot_preserved=true",
                    occurredAt = now,
                    idGenerator = idGenerator
                )

                outcome = DomainResult.Success(
                    LinkAnonymousTransactionResult(
                        transactionId = tx.id,
                        transactionNumber = tx.transactionNumber,
                        linkedCustomerId = customer.id,
                        linkedMemberNumber = customer.memberNumber,
                        linkedCustomerName = customer.name,
                        historicalMemberNumberSnapshot = tx.customerMemberNumberSnapshot,
                        historicalNameSnapshot = tx.customerNameSnapshot,
                        historicalContactSnapshot = tx.customerContactSnapshot
                    ),
                    operationId = tx.id
                )
            }
            outcome ?: DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal mengaitkan transaksi ke profil pelanggan."
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal menyimpan pengaitan transaksi ke database lokal."
            )
        }
    }

    /**
     * Alokasi nomor member berprefix tetap `CST` secara atomik di dalam transaksi Room.
     * Menggunakan counter persisten `app_metadata` (`customer_member_seq:<tenantId>`), bukan `COUNT(*)`.
     */
    private suspend fun allocateNextMemberNumberLocked(
        tenantId: String,
        nowEpochMillis: Long
    ): String {
        val metaKey = CustomerConstants.memberSequenceMetadataKey(tenantId)
        val storedSeq = appMetadataDao.get(metaKey)?.value?.trim()?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        val existingMaxSeq = customerDao.getAllMemberNumbers(tenantId)
            .mapNotNull(CustomerConstants::parseSequenceFromMemberNumber)
            .maxOrNull() ?: 0L
        val nextSeq = maxOf(storedSeq, existingMaxSeq) + 1L

        appMetadataDao.upsert(
            AppMetadataEntity(
                key = metaKey,
                value = nextSeq.toString(),
                updatedAt = nowEpochMillis
            )
        )
        return CustomerConstants.formatMemberNumber(nextSeq)
    }

    private fun validateName(raw: String): DomainResult<String> {
        val clean = raw.trim()
        if (clean.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Nama pelanggan wajib diisi.",
                fieldErrors = mapOf("name" to FieldValidationCode.REQUIRED)
            )
        }
        if (clean.length > CustomerConstants.MAX_NAME_LENGTH) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Nama pelanggan maksimal ${CustomerConstants.MAX_NAME_LENGTH} karakter.",
                fieldErrors = mapOf("name" to FieldValidationCode.OUT_OF_RANGE)
            )
        }
        return DomainResult.Success(clean)
    }

    private fun duplicatePhoneFailure(existing: CustomerProfileEntity): DomainResult.Failure {
        val statusLabel = if (existing.isActive == 1) "aktif" else "nonaktif"
        return DomainResult.Failure(
            code = ErrorCode.DUPLICATE_CUSTOMER_PHONE,
            safeMessage = "Nomor WhatsApp sudah terdaftar pada ${existing.memberNumber} (${existing.name}, $statusLabel). Duplikasi tidak diizinkan.",
            fieldErrors = mapOf("phone" to FieldValidationCode.OUT_OF_RANGE)
        )
    }

    private fun CustomerProfileEntity.toDomainRecord(): CustomerProfileRecord =
        CustomerProfileRecord(
            id = id,
            tenantId = TenantId(tenantId),
            memberNumber = memberNumber,
            name = name,
            normalizedPhone = phone,
            address = address,
            whatsappMarketingConsent = whatsappMarketingConsent == 1,
            isActive = isActive == 1,
            createdAtEpochMillis = createdAt,
            updatedAtEpochMillis = updatedAt
        )

    private fun toContainsLikePattern(raw: String): String {
        val escaped = raw
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")
        return "%$escaped%"
    }

    private fun SaleTransactionEntity.toCustomerTransactionSummary(): CustomerTransactionSummary =
        CustomerTransactionSummary(
            transactionId = id,
            transactionNumber = transactionNumber,
            status = status,
            customerId = customerId,
            customerMemberNumberSnapshot = customerMemberNumberSnapshot,
            customerNameSnapshot = customerNameSnapshot,
            customerContactSnapshot = customerContactSnapshot,
            grandTotal = grandTotal,
            settledAtEpochMillis = settledAt
        )

    private data class CustomerSearchParams(
        val activeOnly: Int,
        val inactiveOnly: Int,
        val hasQuery: Int,
        val textPattern: String,
        val rawPhonePattern: String,
        val hasNormalizedPhone: Int,
        val normalizedPhonePattern: String,
        val limit: Int
    )

    private fun buildCustomerSearchParams(
        session: SessionContext,
        query: String,
        statusFilter: CustomerStatusFilter,
        limit: Int
    ): CustomerSearchParams {
        val isOwner = session.role == UserRole.OWNER
        val effectiveFilter = if (isOwner) statusFilter else CustomerStatusFilter.ACTIVE_ONLY
        val activeOnly = if (effectiveFilter == CustomerStatusFilter.ACTIVE_ONLY) 1 else 0
        val inactiveOnly = if (effectiveFilter == CustomerStatusFilter.INACTIVE_ONLY) 1 else 0
        val safeLimit = limit.coerceIn(1, 500)

        val queryTrimmed = query.trim()
        val hasQuery = if (queryTrimmed.isEmpty()) 0 else 1
        val textPattern = if (hasQuery == 1) toContainsLikePattern(queryTrimmed.lowercase()) else ""
        val rawPhonePattern = if (hasQuery == 1) toContainsLikePattern(queryTrimmed) else ""
        val phoneQuery = if (hasQuery == 1) CustomerPhoneNormalizer.normalizeForSearch(queryTrimmed) else null
        val hasNormalizedPhone = if (phoneQuery != null) 1 else 0
        val normalizedPhonePattern = if (phoneQuery != null) toContainsLikePattern(phoneQuery) else ""

        return CustomerSearchParams(
            activeOnly = activeOnly,
            inactiveOnly = inactiveOnly,
            hasQuery = hasQuery,
            textPattern = textPattern,
            rawPhonePattern = rawPhonePattern,
            hasNormalizedPhone = hasNormalizedPhone,
            normalizedPhonePattern = normalizedPhonePattern,
            limit = safeLimit
        )
    }
}
