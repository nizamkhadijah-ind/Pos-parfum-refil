package com.sumberbarokah.posparfumrefill.data.repository

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteFullException
import androidx.room.withTransaction
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryBatchEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryLedgerEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.NonSaleStockOutEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.StockBatchAllocationEntity
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.LockoutPolicy
import com.sumberbarokah.posparfumrefill.domain.auth.PinHasher
import com.sumberbarokah.posparfumrefill.domain.inventory.FifoCostCalculator
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryBatchRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryLedgerRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.StockBatchAllocationRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.ApproveNonSaleStockOutInput
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.NonSaleStockOutCategory
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.NonSaleStockOutConstants
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.NonSaleStockOutHasher
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.NonSaleStockOutPostResult
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.NonSaleStockOutRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.NonSaleStockOutRepository
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.NonSaleStockOutStatus
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.RecordNonSaleStockOutInput
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.RejectNonSaleStockOutInput
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.RequestNonSaleStockOutInput
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.checkNonSaleApproveSession
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.checkNonSaleRequestSession
import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.math.BigInteger
import java.util.UUID

/**
 * Implementasi Room atomik untuk T18 Non-Sale Stock Out.
 *
 * - Mendukung alur dua tahap (request -> OWNER approve/reject) maupun pencatatan langsung OWNER.
 * - Tidak pernah membuat `sale_transaction` atau `payment` palsu.
 * - Ledger `NON_SALE_OUT` dan alokasi batch FIFO hanya diposting setelah persetujuan OWNER + PIN.
 * - Stok tidak cukup menolak seluruh operasi atomik tanpa mutasi parsial.
 */
class RoomNonSaleStockOutRepository(
    private val database: PosParfumDatabase,
    private val pinHasher: PinHasher,
    private val clockProvider: ClockProvider,
    private val lockoutPolicy: LockoutPolicy = LockoutPolicy(),
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) : NonSaleStockOutRepository {

    private class OptimisticStockConflictException : IllegalStateException(
        "Batch stock state changed concurrently during non-sale stock out"
    )

    private val writeMutex = Mutex()
    private val tenantDao get() = database.tenantCoreDao()
    private val stockDao get() = database.catalogStockCoreDao()
    private val nonSaleDao get() = database.nonSaleStockOutDao()
    private val auditDao get() = database.onboardingLicenseDao()

    override suspend fun requestNonSaleStockOut(
        actorSession: SessionContext,
        input: RequestNonSaleStockOutInput
    ): DomainResult<NonSaleStockOutRecord> {
        val guard = checkNonSaleRequestSession(actorSession)
        if (guard is DomainResult.Failure) return guard

        val cleanReason = input.reasonDetail.trim()
        val cleanItemId = input.inventoryItemId.trim()
        val idemHash = NonSaleStockOutHasher.computeIdempotencyKeyHash(input.idempotencyKey)
        val payloadHash = NonSaleStockOutHasher.computeRequestPayloadHash(
            inventoryItemId = cleanItemId,
            quantity = input.quantity,
            category = input.reasonCategory,
            reasonDetail = cleanReason
        )
        val allowCostView = actorSession.hasPermission(NonSaleStockOutConstants.PERMISSION_VIEW_COST_PRICE)

        return writeMutex.withLock {
            try {
                var outcome: DomainResult<NonSaleStockOutRecord>? = null
                database.withTransaction {
                    val liveUser = requireLiveRequestActor(actorSession)
                    if (liveUser is DomainResult.Failure) {
                        outcome = liveUser
                        return@withTransaction
                    }

                    val tenantId = actorSession.tenantId.value
                    val actorId = actorSession.userId.value

                    // Idempotency replay check
                    val priorAudit = stockDao.getLatestAuditLogBySummaryPrefix(
                        tenantId = tenantId,
                        objectType = NonSaleStockOutConstants.AUDIT_OBJECT_TYPE_NON_SALE_STOCK_OUT,
                        summaryPrefix = "idempotency_key_hash=$idemHash|%"
                    )
                    if (priorAudit != null) {
                        val storedPayload = extractSummaryField(priorAudit.changeSummary.orEmpty(), "payload_hash")
                        if (storedPayload != payloadHash) {
                            outcome = DomainResult.Failure(
                                code = ErrorCode.IDEMPOTENCY_CONFLICT,
                                safeMessage = "Kunci idempotensi sudah digunakan dengan data pengeluaran berbeda.",
                                retryable = false
                            )
                            return@withTransaction
                        }
                        val existing = nonSaleDao.getById(tenantId, priorAudit.objectId)
                        if (existing != null) {
                            outcome = DomainResult.Success(
                                data = mapRecord(tenantId, existing, allowCostView),
                                operationId = existing.id
                            )
                            return@withTransaction
                        }
                    }

                    val itemResult = validateActiveItem(tenantId, cleanItemId)
                    if (itemResult is DomainResult.Failure) {
                        outcome = itemResult
                        return@withTransaction
                    }

                    val now = clockProvider.nowEpochMillis()
                    val recordId = idGenerator()
                    val entity = NonSaleStockOutEntity(
                        id = recordId,
                        tenantId = tenantId,
                        inventoryItemId = cleanItemId,
                        quantity = input.quantity,
                        reasonCategory = input.reasonCategory.name,
                        reasonDetail = cleanReason,
                        requestedBy = actorId,
                        approvedBy = null,
                        approvedAt = null,
                        ledgerId = null
                    )
                    nonSaleDao.insert(entity)

                    AuditHashChain.append(
                        dao = auditDao,
                        tenantId = tenantId,
                        actorUserId = actorId,
                        action = NonSaleStockOutConstants.AUDIT_ACTION_REQUESTED,
                        objectType = NonSaleStockOutConstants.AUDIT_OBJECT_TYPE_NON_SALE_STOCK_OUT,
                        objectId = recordId,
                        reason = "${input.reasonCategory.name}: $cleanReason",
                        changeSummary = "idempotency_key_hash=$idemHash|payload_hash=$payloadHash|item_id=$cleanItemId|qty=${input.quantity}|cat=${input.reasonCategory.name}",
                        occurredAt = now,
                        idGenerator = idGenerator
                    )

                    outcome = DomainResult.Success(
                        data = mapRecord(tenantId, entity, allowCostView),
                        operationId = recordId
                    )
                }
                outcome ?: dbFailure("Gagal mengajukan pengeluaran non-penjualan.")
            } catch (_: SQLiteFullException) {
                storageFullFailure("Penyimpanan penuh saat menyimpan pengajuan non-sale.")
            } catch (_: SQLiteConstraintException) {
                dbFailure("Data pengeluaran non-penjualan melanggar aturan integritas.", retryable = false)
            } catch (_: SQLiteException) {
                dbFailure("Gagal menyimpan pengajuan non-sale di database lokal.")
            }
        }
    }

    override suspend fun approveNonSaleStockOut(
        actorSession: SessionContext,
        input: ApproveNonSaleStockOutInput
    ): DomainResult<NonSaleStockOutPostResult> {
        val guard = checkNonSaleApproveSession(actorSession)
        if (guard is DomainResult.Failure) return guard

        val ownerPinCopy = input.ownerPinCharsCopy()
        return try {
            val pinFormat = pinHasher.validatePinFormat(ownerPinCopy)
            if (pinFormat is DomainResult.Failure) return pinFormat

            val tenantId = actorSession.tenantId.value
            val ownerId = actorSession.userId.value
            val authCheck = verifyLiveOwnerPin(tenantId, ownerId, ownerPinCopy)
            if (authCheck is DomainResult.Failure) return authCheck

            val allowCostView = actorSession.hasPermission(NonSaleStockOutConstants.PERMISSION_VIEW_COST_PRICE)
            val ledgerIdemKey = NonSaleStockOutHasher.deriveLedgerIdempotencyKey(input.idempotencyKey)
            val idemHash = NonSaleStockOutHasher.computeIdempotencyKeyHash(input.idempotencyKey)

            writeMutex.withLock {
                try {
                    var outcome: DomainResult<NonSaleStockOutPostResult>? = null
                    database.withTransaction {
                        val liveOwner = requireLiveActiveOwner(actorSession)
                        if (liveOwner is DomainResult.Failure) {
                            outcome = liveOwner
                            return@withTransaction
                        }
                        val now = clockProvider.nowEpochMillis()
                        resetFailedPinAttemptsIfNeeded(tenantId, ownerId, now)

                        val cleanId = input.nonSaleStockOutId.trim()
                        val entity = nonSaleDao.getById(tenantId, cleanId)
                            ?: run {
                                val any = nonSaleDao.getByIdAnyTenant(cleanId)
                                outcome = if (any != null && any.tenantId != tenantId) {
                                    DomainResult.Failure(
                                        code = ErrorCode.TENANT_MISMATCH,
                                        safeMessage = "Pengajuan pengeluaran tidak termasuk dalam toko aktif.",
                                        retryable = false
                                    )
                                } else {
                                    DomainResult.Failure(
                                        code = ErrorCode.VALIDATION_ERROR,
                                        safeMessage = "Pengajuan pengeluaran non-sale tidak ditemukan.",
                                        retryable = false
                                    )
                                }
                                return@withTransaction
                            }

                        // Idempotency replay check if already approved
                        if (entity.ledgerId != null && entity.approvedBy != null) {
                            val existingLedger = stockDao.getLedger(tenantId, entity.ledgerId)
                            if (existingLedger != null && existingLedger.idempotencyKey == ledgerIdemKey) {
                                val allocs = stockDao.getStockBatchAllocationsByLedger(tenantId, existingLedger.id)
                                val totalCost = allocs.fold(BigInteger.ZERO) { acc, a ->
                                    acc.add(BigInteger.valueOf(a.allocatedCostTotal))
                                }.longValueExact()
                                outcome = DomainResult.Success(
                                    data = NonSaleStockOutPostResult(
                                        record = mapRecord(tenantId, entity, allowCostView),
                                        ledger = existingLedger.toDomain(),
                                        allocations = allocs.map { it.toDomain(allowCostView) },
                                        totalAllocatedCostIdr = if (allowCostView) totalCost else null,
                                        stockBalanceBefore = 0L,
                                        stockBalanceAfter = 0L,
                                        isIdempotentReplay = true
                                    ),
                                    operationId = entity.id
                                )
                                return@withTransaction
                            }
                            outcome = DomainResult.Failure(
                                code = ErrorCode.IDEMPOTENCY_CONFLICT,
                                safeMessage = "Pengajuan pengeluaran non-sale ini sudah disetujui sebelumnya.",
                                retryable = false
                            )
                            return@withTransaction
                        }

                        // Ensure not already rejected
                        val rejectAudits = stockDao.getAuditLogsForObject(
                            tenantId = tenantId,
                            objectType = NonSaleStockOutConstants.AUDIT_OBJECT_TYPE_NON_SALE_STOCK_OUT,
                            objectId = entity.id,
                            action = NonSaleStockOutConstants.AUDIT_ACTION_REJECTED
                        )
                        if (rejectAudits.isNotEmpty()) {
                            outcome = DomainResult.Failure(
                                code = ErrorCode.VALIDATION_ERROR,
                                safeMessage = "Pengajuan yang sudah ditolak tidak dapat disetujui.",
                                retryable = false
                            )
                            return@withTransaction
                        }

                        outcome = postNonSaleFifoAndUpdate(
                            actorSession = actorSession,
                            ownerId = ownerId,
                            entity = entity,
                            ledgerIdemKey = ledgerIdemKey,
                            idemHash = idemHash,
                            now = now,
                            allowCostView = allowCostView
                        )
                    }
                    outcome ?: dbFailure("Gagal menyetujui pengeluaran non-sale.")
                } catch (_: OptimisticStockConflictException) {
                    DomainResult.Failure(
                        code = ErrorCode.INSUFFICIENT_STOCK,
                        safeMessage = "Kondisi stok berubah saat persetujuan berlangsung. Seluruh perubahan dibatalkan.",
                        retryable = true
                    )
                } catch (_: SQLiteFullException) {
                    storageFullFailure("Penyimpanan penuh. Pengeluaran non-sale dibatalkan.")
                } catch (_: SQLiteConstraintException) {
                    dbFailure("Pengeluaran non-sale melanggar aturan integritas database.", retryable = false)
                } catch (_: SQLiteException) {
                    dbFailure("Gagal memposting pengeluaran non-sale ke database lokal.")
                } catch (_: ArithmeticException) {
                    DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Perhitungan biaya melebihi batas maksimum sistem.",
                        retryable = false
                    )
                }
            }
        } finally {
            ownerPinCopy.fill('\u0000')
        }
    }

    override suspend fun recordAndApproveNonSaleStockOut(
        actorSession: SessionContext,
        input: RecordNonSaleStockOutInput
    ): DomainResult<NonSaleStockOutPostResult> {
        val guard = checkNonSaleApproveSession(actorSession)
        if (guard is DomainResult.Failure) return guard

        val ownerPinCopy = input.ownerPinCharsCopy()
        return try {
            val pinFormat = pinHasher.validatePinFormat(ownerPinCopy)
            if (pinFormat is DomainResult.Failure) return pinFormat

            val tenantId = actorSession.tenantId.value
            val ownerId = actorSession.userId.value
            val authCheck = verifyLiveOwnerPin(tenantId, ownerId, ownerPinCopy)
            if (authCheck is DomainResult.Failure) return authCheck

            val cleanItemId = input.inventoryItemId.trim()
            val cleanReason = input.reasonDetail.trim()
            val idemHash = NonSaleStockOutHasher.computeIdempotencyKeyHash(input.idempotencyKey)
            val ledgerIdemKey = NonSaleStockOutHasher.deriveLedgerIdempotencyKey(input.idempotencyKey)
            val payloadHash = NonSaleStockOutHasher.computeRequestPayloadHash(
                inventoryItemId = cleanItemId,
                quantity = input.quantity,
                category = input.reasonCategory,
                reasonDetail = cleanReason
            )
            val allowCostView = actorSession.hasPermission(NonSaleStockOutConstants.PERMISSION_VIEW_COST_PRICE)

            writeMutex.withLock {
                try {
                    var outcome: DomainResult<NonSaleStockOutPostResult>? = null
                    database.withTransaction {
                        val liveOwner = requireLiveActiveOwner(actorSession)
                        if (liveOwner is DomainResult.Failure) {
                            outcome = liveOwner
                            return@withTransaction
                        }
                        val now = clockProvider.nowEpochMillis()
                        resetFailedPinAttemptsIfNeeded(tenantId, ownerId, now)

                        // Idempotency replay check on ledger key
                        val existingLedger = stockDao.getLedgerByIdempotencyKey(tenantId, ledgerIdemKey)
                        if (existingLedger != null) {
                            val existingEntity = nonSaleDao.getByLedgerId(tenantId, existingLedger.id)
                            val priorAudit = existingEntity?.let {
                                stockDao.getAuditLogsForObject(
                                    tenantId = tenantId,
                                    objectType = NonSaleStockOutConstants.AUDIT_OBJECT_TYPE_NON_SALE_STOCK_OUT,
                                    objectId = it.id,
                                    action = NonSaleStockOutConstants.AUDIT_ACTION_APPROVED
                                ).lastOrNull()
                            }
                            val storedPayload = extractSummaryField(priorAudit?.changeSummary.orEmpty(), "payload_hash")
                            if (existingEntity != null && storedPayload == payloadHash) {
                                val allocs = stockDao.getStockBatchAllocationsByLedger(tenantId, existingLedger.id)
                                val totalCost = allocs.fold(BigInteger.ZERO) { acc, a ->
                                    acc.add(BigInteger.valueOf(a.allocatedCostTotal))
                                }.longValueExact()
                                outcome = DomainResult.Success(
                                    data = NonSaleStockOutPostResult(
                                        record = mapRecord(tenantId, existingEntity, allowCostView),
                                        ledger = existingLedger.toDomain(),
                                        allocations = allocs.map { it.toDomain(allowCostView) },
                                        totalAllocatedCostIdr = if (allowCostView) totalCost else null,
                                        stockBalanceBefore = 0L,
                                        stockBalanceAfter = 0L,
                                        isIdempotentReplay = true
                                    ),
                                    operationId = existingEntity.id
                                )
                                return@withTransaction
                            }
                            outcome = DomainResult.Failure(
                                code = ErrorCode.IDEMPOTENCY_CONFLICT,
                                safeMessage = "Kunci idempotensi sudah digunakan dengan detail pengeluaran berbeda.",
                                retryable = false
                            )
                            return@withTransaction
                        }

                        val itemResult = validateActiveItem(tenantId, cleanItemId)
                        if (itemResult is DomainResult.Failure) {
                            outcome = itemResult
                            return@withTransaction
                        }

                        val recordId = idGenerator()
                        val pendingEntity = NonSaleStockOutEntity(
                            id = recordId,
                            tenantId = tenantId,
                            inventoryItemId = cleanItemId,
                            quantity = input.quantity,
                            reasonCategory = input.reasonCategory.name,
                            reasonDetail = cleanReason,
                            requestedBy = ownerId,
                            approvedBy = null,
                            approvedAt = null,
                            ledgerId = null
                        )
                        nonSaleDao.insert(pendingEntity)

                        outcome = postNonSaleFifoAndUpdate(
                            actorSession = actorSession,
                            ownerId = ownerId,
                            entity = pendingEntity,
                            ledgerIdemKey = ledgerIdemKey,
                            idemHash = idemHash,
                            now = now,
                            allowCostView = allowCostView,
                            extraPayloadHash = payloadHash
                        )
                    }
                    outcome ?: dbFailure("Gagal mencatat pengeluaran non-sale.")
                } catch (_: OptimisticStockConflictException) {
                    DomainResult.Failure(
                        code = ErrorCode.INSUFFICIENT_STOCK,
                        safeMessage = "Kondisi stok berubah saat proses berlangsung. Seluruh perubahan dibatalkan.",
                        retryable = true
                    )
                } catch (_: SQLiteFullException) {
                    storageFullFailure("Penyimpanan penuh. Pengeluaran non-sale dibatalkan.")
                } catch (_: SQLiteConstraintException) {
                    dbFailure("Pengeluaran non-sale melanggar aturan integritas database.", retryable = false)
                } catch (_: SQLiteException) {
                    dbFailure("Gagal menyimpan pengeluaran non-sale di database lokal.")
                } catch (_: ArithmeticException) {
                    DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Perhitungan biaya melebihi batas maksimum sistem.",
                        retryable = false
                    )
                }
            }
        } finally {
            ownerPinCopy.fill('\u0000')
        }
    }

    override suspend fun rejectNonSaleStockOut(
        actorSession: SessionContext,
        input: RejectNonSaleStockOutInput
    ): DomainResult<NonSaleStockOutRecord> {
        val guard = checkNonSaleApproveSession(actorSession)
        if (guard is DomainResult.Failure) return guard

        val allowCostView = actorSession.hasPermission(NonSaleStockOutConstants.PERMISSION_VIEW_COST_PRICE)
        val cleanReason = input.reason.trim()
        return writeMutex.withLock {
            try {
                var outcome: DomainResult<NonSaleStockOutRecord>? = null
                database.withTransaction {
                    val liveOwner = requireLiveActiveOwner(actorSession)
                    if (liveOwner is DomainResult.Failure) {
                        outcome = liveOwner
                        return@withTransaction
                    }
                    val tenantId = actorSession.tenantId.value
                    val ownerId = actorSession.userId.value
                    val cleanId = input.nonSaleStockOutId.trim()
                    val entity = nonSaleDao.getById(tenantId, cleanId)
                        ?: run {
                            val any = nonSaleDao.getByIdAnyTenant(cleanId)
                            outcome = if (any != null && any.tenantId != tenantId) {
                                DomainResult.Failure(
                                    code = ErrorCode.TENANT_MISMATCH,
                                    safeMessage = "Pengajuan pengeluaran tidak termasuk dalam toko aktif.",
                                    retryable = false
                                )
                            } else {
                                DomainResult.Failure(
                                    code = ErrorCode.VALIDATION_ERROR,
                                    safeMessage = "Pengajuan pengeluaran non-sale tidak ditemukan.",
                                    retryable = false
                                )
                            }
                            return@withTransaction
                        }
                    if (entity.ledgerId != null || entity.approvedBy != null) {
                        outcome = DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Pengeluaran non-sale yang sudah diposting tidak dapat ditolak.",
                            retryable = false
                        )
                        return@withTransaction
                    }
                    val existingReject = stockDao.getAuditLogsForObject(
                        tenantId = tenantId,
                        objectType = NonSaleStockOutConstants.AUDIT_OBJECT_TYPE_NON_SALE_STOCK_OUT,
                        objectId = entity.id,
                        action = NonSaleStockOutConstants.AUDIT_ACTION_REJECTED
                    )
                    if (existingReject.isNotEmpty()) {
                        outcome = DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Pengajuan ini sudah ditolak sebelumnya.",
                            retryable = false
                        )
                        return@withTransaction
                    }

                    val now = clockProvider.nowEpochMillis()
                    AuditHashChain.append(
                        dao = auditDao,
                        tenantId = tenantId,
                        actorUserId = ownerId,
                        action = NonSaleStockOutConstants.AUDIT_ACTION_REJECTED,
                        objectType = NonSaleStockOutConstants.AUDIT_OBJECT_TYPE_NON_SALE_STOCK_OUT,
                        objectId = entity.id,
                        reason = cleanReason,
                        changeSummary = "status=REJECTED|item_id=${entity.inventoryItemId}|qty=${entity.quantity}",
                        occurredAt = now,
                        idGenerator = idGenerator
                    )

                    outcome = DomainResult.Success(
                        data = mapRecord(tenantId, entity, allowCostView),
                        operationId = entity.id
                    )
                }
                outcome ?: dbFailure("Gagal menolak pengajuan non-sale.")
            } catch (_: SQLiteException) {
                dbFailure("Gagal menyimpan penolakan non-sale.")
            }
        }
    }

    override suspend fun listNonSaleStockOuts(
        actorSession: SessionContext
    ): DomainResult<List<NonSaleStockOutRecord>> {
        val guard = checkNonSaleRequestSession(actorSession)
        if (guard is DomainResult.Failure) return guard

        val liveUser = requireLiveRequestActor(actorSession)
        if (liveUser is DomainResult.Failure) return liveUser

        val tenantId = actorSession.tenantId.value
        val allowCostView = actorSession.hasPermission(NonSaleStockOutConstants.PERMISSION_VIEW_COST_PRICE)
        val entities = nonSaleDao.listByTenant(tenantId)
        val records = entities.map { mapRecord(tenantId, it, allowCostView) }
        return DomainResult.Success(records)
    }

    private suspend fun postNonSaleFifoAndUpdate(
        actorSession: SessionContext,
        ownerId: String,
        entity: NonSaleStockOutEntity,
        ledgerIdemKey: String,
        idemHash: String,
        now: Long,
        allowCostView: Boolean,
        extraPayloadHash: String? = null
    ): DomainResult<NonSaleStockOutPostResult> {
        val tenantId = actorSession.tenantId.value
        val itemCheck = validateActiveItem(tenantId, entity.inventoryItemId)
        if (itemCheck is DomainResult.Failure) return itemCheck
        val item = (itemCheck as DomainResult.Success).data
        val itemUnit = UnitType.valueOf(item.unitType)

        val batches = stockDao.getBatchesForItemFifo(tenantId, item.id)
        val balanceBefore = batches.fold(BigInteger.ZERO) { acc, b ->
            acc.add(BigInteger.valueOf(b.remainingQuantity.toLong()))
        }.longValueExact()

        val planResult = FifoCostCalculator.planAllocations(
            tenantId = actorSession.tenantId,
            expectedItemId = InventoryItemId(item.id),
            expectedUnitType = itemUnit,
            requestedQuantity = entity.quantity,
            allItemBatches = batches.map { it.toDomain() }
        )
        if (planResult is DomainResult.Failure) return planResult
        val plan = (planResult as DomainResult.Success).data

        val ledgerId = idGenerator()
        val targetBatchId = if (plan.slices.size == 1) plan.slices.single().batchId else null
        val ledgerEntity = InventoryLedgerEntity(
            id = ledgerId,
            tenantId = tenantId,
            inventoryItemId = item.id,
            batchId = targetBatchId,
            movementType = NonSaleStockOutConstants.MOVEMENT_TYPE_NON_SALE_OUT,
            quantityDelta = -entity.quantity,
            referenceType = NonSaleStockOutConstants.REFERENCE_TYPE_NON_SALE_STOCK_OUT,
            referenceId = entity.id,
            reasonCategory = entity.reasonCategory,
            reason = entity.reasonDetail,
            actorUserId = ownerId,
            occurredAt = now,
            idempotencyKey = ledgerIdemKey
        )
        stockDao.insertInventoryLedger(ledgerEntity)

        val allocEntities = ArrayList<StockBatchAllocationEntity>(plan.slices.size)
        for (slice in plan.slices) {
            val updatedRows = stockDao.consumeInventoryBatchOptimistic(
                tenantId = tenantId,
                batchId = slice.batchId,
                expectedRemainingQuantity = slice.remainingQuantityBefore,
                expectedRemainingAcquisitionCostTotal = slice.remainingAcquisitionCostBefore,
                newRemainingQuantity = slice.remainingQuantityAfter,
                newRemainingAcquisitionCostTotal = slice.remainingAcquisitionCostAfter
            )
            if (updatedRows != 1) {
                throw OptimisticStockConflictException()
            }
            val alloc = StockBatchAllocationEntity(
                id = idGenerator(),
                tenantId = tenantId,
                inventoryLedgerId = ledgerId,
                batchId = slice.batchId,
                quantity = slice.allocatedQuantity,
                allocatedCostTotal = slice.allocatedCostTotal,
                createdAt = now
            )
            stockDao.insertStockBatchAllocation(alloc)
            allocEntities.add(alloc)
        }

        val updatedEntity = entity.copy(
            approvedBy = ownerId,
            approvedAt = now,
            ledgerId = ledgerId
        )
        nonSaleDao.update(updatedEntity)

        val payloadPart = extraPayloadHash?.let { "|payload_hash=$it" }.orEmpty()
        val balanceAfter = balanceBefore - entity.quantity.toLong()
        AuditHashChain.append(
            dao = auditDao,
            tenantId = tenantId,
            actorUserId = ownerId,
            action = NonSaleStockOutConstants.AUDIT_ACTION_APPROVED,
            objectType = NonSaleStockOutConstants.AUDIT_OBJECT_TYPE_NON_SALE_STOCK_OUT,
            objectId = entity.id,
            reason = "${entity.reasonCategory}: ${entity.reasonDetail}",
            changeSummary = "idempotency_key_hash=$idemHash$payloadPart|item_id=${item.id}|qty=${entity.quantity}|cat=${entity.reasonCategory}|ledger_id=$ledgerId|balance_before=$balanceBefore|balance_after=$balanceAfter",
            occurredAt = now,
            idGenerator = idGenerator
        )

        return DomainResult.Success(
            data = NonSaleStockOutPostResult(
                record = mapRecord(tenantId, updatedEntity, allowCostView),
                ledger = ledgerEntity.toDomain(),
                allocations = allocEntities.map { it.toDomain(allowCostView) },
                totalAllocatedCostIdr = if (allowCostView) plan.totalCostAmountIdr else null,
                stockBalanceBefore = balanceBefore,
                stockBalanceAfter = balanceAfter,
                isIdempotentReplay = false
            ),
            operationId = entity.id
        )
    }

    private suspend fun mapRecord(
        tenantId: String,
        entity: NonSaleStockOutEntity,
        allowCostView: Boolean
    ): NonSaleStockOutRecord {
        val users = tenantDao.getAllUsersByTenant(tenantId).associate { it.id to it.displayName }
        val item = stockDao.getInventoryItem(tenantId, entity.inventoryItemId)
        val unitType = item?.unitType?.let { runCatching { UnitType.valueOf(it) }.getOrNull() } ?: UnitType.ML
        val category = runCatching { NonSaleStockOutCategory.valueOf(entity.reasonCategory) }
            .getOrDefault(NonSaleStockOutCategory.OTHER)

        val (status, rejectionReason, allocatedCost) = when {
            entity.ledgerId != null && entity.approvedBy != null -> {
                val cost = if (allowCostView) {
                    val allocs = stockDao.getStockBatchAllocationsByLedger(tenantId, entity.ledgerId)
                    allocs.fold(BigInteger.ZERO) { acc, a ->
                        acc.add(BigInteger.valueOf(a.allocatedCostTotal))
                    }.longValueExact()
                } else {
                    null
                }
                Triple(NonSaleStockOutStatus.APPROVED, null, cost)
            }
            else -> {
                val rejectLog = stockDao.getAuditLogsForObject(
                    tenantId = tenantId,
                    objectType = NonSaleStockOutConstants.AUDIT_OBJECT_TYPE_NON_SALE_STOCK_OUT,
                    objectId = entity.id,
                    action = NonSaleStockOutConstants.AUDIT_ACTION_REJECTED
                ).lastOrNull()
                if (rejectLog != null) {
                    Triple(NonSaleStockOutStatus.REJECTED, rejectLog.reason, null)
                } else {
                    Triple(NonSaleStockOutStatus.PENDING_APPROVAL, null, null)
                }
            }
        }

        return NonSaleStockOutRecord(
            id = entity.id,
            tenantId = TenantId(entity.tenantId),
            inventoryItemId = InventoryItemId(entity.inventoryItemId),
            itemName = item?.itemName ?: entity.inventoryItemId,
            itemCategory = item?.inventoryCategory.orEmpty(),
            unitType = unitType,
            quantity = entity.quantity,
            reasonCategory = category,
            reasonDetail = entity.reasonDetail,
            requestedBy = UserId(entity.requestedBy),
            requestedByName = users[entity.requestedBy] ?: entity.requestedBy,
            approvedBy = entity.approvedBy?.let(::UserId),
            approvedByName = entity.approvedBy?.let { users[it] ?: it },
            approvedAtEpochMillis = entity.approvedAt,
            ledgerId = entity.ledgerId,
            status = status,
            rejectionReason = rejectionReason,
            totalAllocatedCostIdr = allocatedCost
        )
    }

    private suspend fun validateActiveItem(
        tenantId: String,
        inventoryItemId: String
    ): DomainResult<com.sumberbarokah.posparfumrefill.data.local.entity.InventoryItemEntity> {
        val item = stockDao.getInventoryItem(tenantId, inventoryItemId)
        if (item == null) {
            val other = stockDao.getInventoryItemByIdAnyTenant(inventoryItemId)
            return if (other != null && other.tenantId != tenantId) {
                DomainResult.Failure(
                    code = ErrorCode.TENANT_MISMATCH,
                    safeMessage = "Item inventori tidak termasuk dalam toko aktif.",
                    fieldErrors = mapOf("inventory_item_id" to FieldValidationCode.OUT_OF_RANGE),
                    retryable = false
                )
            } else {
                DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Item inventori tidak ditemukan pada toko aktif.",
                    fieldErrors = mapOf("inventory_item_id" to FieldValidationCode.OUT_OF_RANGE),
                    retryable = false
                )
            }
        }
        if (item.isActive != 1) {
            return DomainResult.Failure(
                code = ErrorCode.ITEM_INACTIVE,
                safeMessage = "Item inventori tidak aktif dan tidak dapat dikeluarkan.",
                fieldErrors = mapOf("inventory_item_id" to FieldValidationCode.OUT_OF_RANGE),
                retryable = false
            )
        }
        return DomainResult.Success(item)
    }

    private suspend fun requireLiveRequestActor(session: SessionContext): DomainResult<AppUserEntity> {
        val tenantId = session.tenantId.value
        val tenant = tenantDao.getTenantById(tenantId)
            ?: return DomainResult.Failure(
                code = ErrorCode.SESSION_INVALID,
                safeMessage = "Data toko aktif tidak ditemukan.",
                retryable = false
            )
        if (tenant.status != TenantStatus.ACTIVE) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Status toko tidak aktif.",
                retryable = false
            )
        }
        val actor = tenantDao.getUser(tenantId, session.userId.value)
            ?: return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Akun pengguna tidak ditemukan pada toko aktif.",
                retryable = false
            )
        if (actor.isActive != 1 || actor.role != session.role) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Akun pengguna tidak aktif atau tidak sesuai sesi.",
                retryable = false
            )
        }
        if (actor.role != UserRole.OWNER) {
            val override = tenantDao.getPermission(
                tenantId = tenantId,
                userId = actor.id,
                permissionCode = NonSaleStockOutConstants.PERMISSION_REQUEST_NON_SALE_STOCK_OUT
            )
            if (override == null || override.isAllowed != 1) {
                return DomainResult.Failure(
                    code = ErrorCode.PERMISSION_DENIED,
                    safeMessage = "Pegawai belum diberi izin mengajukan pengeluaran non-penjualan.",
                    retryable = false
                )
            }
        }
        return DomainResult.Success(actor)
    }

    private suspend fun requireLiveActiveOwner(session: SessionContext): DomainResult<AppUserEntity> {
        val tenantId = session.tenantId.value
        val tenant = tenantDao.getTenantById(tenantId)
            ?: return DomainResult.Failure(
                code = ErrorCode.SESSION_INVALID,
                safeMessage = "Data toko aktif tidak ditemukan.",
                retryable = false
            )
        if (tenant.status != TenantStatus.ACTIVE) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Status toko tidak aktif.",
                retryable = false
            )
        }
        val actor = tenantDao.getUser(tenantId, session.userId.value)
        if (actor == null || actor.role != UserRole.OWNER || actor.isActive != 1) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Hanya pemilik toko (OWNER) aktif yang dapat menyetujui pengeluaran non-sale.",
                retryable = false
            )
        }
        return DomainResult.Success(actor)
    }

    private suspend fun verifyLiveOwnerPin(
        tenantId: String,
        ownerId: String,
        pinChars: CharArray
    ): DomainResult<Unit> {
        val tenant = tenantDao.getTenantById(tenantId)
        if (tenant == null || tenant.status != TenantStatus.ACTIVE) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Toko tidak aktif.",
                retryable = false
            )
        }
        val owner = tenantDao.getUser(tenantId, ownerId)
        if (owner == null || owner.role != UserRole.OWNER || owner.isActive != 1) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Hanya pemilik toko (OWNER) aktif yang dapat menyetujui pengeluaran non-sale.",
                retryable = false
            )
        }
        val cred = tenantDao.getCredential(tenantId, ownerId)
            ?: return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Kredensial pemilik tidak ditemukan.",
                retryable = false
            )
        val now = clockProvider.nowEpochMillis()
        val lockedUntil = cred.lockedUntil
        if (lockedUntil != null && lockedUntil > now) {
            val secs = ((lockedUntil - now).coerceAtLeast(1L) + 999L) / 1000L
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Autentikasi pemilik dikunci sementara. Coba lagi dalam $secs detik.",
                retryable = true
            )
        }
        val verify = pinHasher.verifyPin(pinChars, cred.pinHash, cred.salt, cred.kdfName, cred.kdfParameters)
        if (verify !is DomainResult.Success || !verify.data) {
            return recordFailedOwnerAuth(tenantId, ownerId)
        }
        return DomainResult.Success(Unit)
    }

    private suspend fun resetFailedPinAttemptsIfNeeded(tenantId: String, ownerId: String, now: Long) {
        val latest = tenantDao.getCredential(tenantId, ownerId) ?: return
        if (latest.failedAttempts > 0 || latest.lockedUntil != null) {
            tenantDao.updateCredential(latest.copy(failedAttempts = 0, lockedUntil = null, updatedAt = now))
        }
    }

    private suspend fun recordFailedOwnerAuth(tenantId: String, ownerId: String): DomainResult.Failure =
        writeMutex.withLock {
            var res = DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "PIN pemilik tidak sesuai.",
                retryable = false
            )
            try {
                database.withTransaction {
                    val now = clockProvider.nowEpochMillis()
                    val cred = tenantDao.getCredential(tenantId, ownerId) ?: return@withTransaction
                    val nextAttempts = cred.failedAttempts + 1
                    val lockDur = lockoutPolicy.lockoutDurationMillis(nextAttempts)
                    val nextLocked = lockDur?.let { now + it }
                    tenantDao.updateCredential(
                        cred.copy(failedAttempts = nextAttempts, lockedUntil = nextLocked, updatedAt = now)
                    )
                    AuditHashChain.append(
                        dao = auditDao,
                        tenantId = tenantId,
                        actorUserId = ownerId,
                        action = if (nextLocked != null) "OWNER_REAUTH_LOCKED" else "OWNER_REAUTH_FAILED",
                        objectType = "app_user",
                        objectId = ownerId,
                        reason = "NON_SALE_STOCK_OUT_VERIFICATION",
                        changeSummary = "failed_attempts=$nextAttempts;locked=${nextLocked != null}",
                        occurredAt = now,
                        idGenerator = idGenerator
                    )
                    if (nextLocked != null) {
                        val secs = (((nextLocked - now).coerceAtLeast(1L)) + 999L) / 1000L
                        res = DomainResult.Failure(
                            code = ErrorCode.PERMISSION_DENIED,
                            safeMessage = "Autentikasi pemilik dikunci sementara. Coba lagi dalam $secs detik.",
                            retryable = true
                        )
                    }
                }
            } catch (_: SQLiteException) {
            }
            res
        }

    private fun extractSummaryField(summary: String, key: String): String? =
        summary.split('|').firstOrNull { it.startsWith("$key=") }?.substringAfter("$key=")

    private fun dbFailure(message: String, retryable: Boolean = true) = DomainResult.Failure(
        code = ErrorCode.DATABASE_WRITE_FAILED,
        safeMessage = message,
        retryable = retryable
    )

    private fun storageFullFailure(message: String) = DomainResult.Failure(
        code = ErrorCode.STORAGE_FULL,
        safeMessage = message,
        retryable = true
    )

    private fun InventoryBatchEntity.toDomain() = InventoryBatchRecord(
        id = id,
        tenantId = TenantId(tenantId),
        inventoryItemId = InventoryItemId(inventoryItemId),
        purchaseLineId = purchaseLineId,
        receivedAtEpochMillis = receivedAt,
        expiryDateEpochMillis = expiryDate,
        initialQuantity = initialQuantity,
        remainingQuantity = remainingQuantity,
        unitType = UnitType.valueOf(unitType),
        acquisitionCostTotal = acquisitionCostTotal,
        unitCostScaled = unitCostScaled,
        remainingAcquisitionCostTotal = remainingAcquisitionCostTotal,
        createdAtEpochMillis = createdAt,
        sourceStockAdjustmentId = sourceStockAdjustmentId
    )

    private fun InventoryLedgerEntity.toDomain() = InventoryLedgerRecord(
        id = id,
        tenantId = TenantId(tenantId),
        inventoryItemId = InventoryItemId(inventoryItemId),
        batchId = batchId,
        movementType = movementType,
        quantityDelta = quantityDelta,
        referenceType = referenceType,
        referenceId = referenceId,
        reasonCategory = reasonCategory,
        reason = reason,
        actorUserId = UserId(actorUserId),
        occurredAtEpochMillis = occurredAt,
        idempotencyKey = idempotencyKey
    )

    private fun StockBatchAllocationEntity.toDomain(includeCost: Boolean) = StockBatchAllocationRecord(
        id = id,
        tenantId = TenantId(tenantId),
        inventoryLedgerId = inventoryLedgerId,
        batchId = batchId,
        quantity = quantity,
        allocatedCostTotal = if (includeCost) allocatedCostTotal else null,
        createdAtEpochMillis = createdAt
    )
}
