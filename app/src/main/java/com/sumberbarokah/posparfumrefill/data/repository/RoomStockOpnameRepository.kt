package com.sumberbarokah.posparfumrefill.data.repository

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteFullException
import androidx.room.withTransaction
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryBatchEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryLedgerEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.StockAdjustmentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.StockBatchAllocationEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.StockOpnameEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.StockOpnameLineEntity
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.LockoutPolicy
import com.sumberbarokah.posparfumrefill.domain.auth.PinHasher
import com.sumberbarokah.posparfumrefill.domain.inventory.FifoCostCalculator
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryBatchRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryCostConstants
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryLedgerRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseCostAllocator
import com.sumberbarokah.posparfumrefill.domain.inventory.StockAdjustmentCategory
import com.sumberbarokah.posparfumrefill.domain.inventory.StockAdjustmentDirection
import com.sumberbarokah.posparfumrefill.domain.inventory.StockAdjustmentRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.StockBatchAllocationRecord
import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.recipe.RecipeSeedSlot
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.domain.stockopname.ApproveStockOpnameInput
import com.sumberbarokah.posparfumrefill.domain.stockopname.ApproveStockOpnameResult
import com.sumberbarokah.posparfumrefill.domain.stockopname.CancelStockOpnameInput
import com.sumberbarokah.posparfumrefill.domain.stockopname.CompleteStockOpnameInput
import com.sumberbarokah.posparfumrefill.domain.stockopname.CreateStockOpnameInput
import com.sumberbarokah.posparfumrefill.domain.stockopname.RejectStockOpnameInput
import com.sumberbarokah.posparfumrefill.domain.stockopname.SaveStockOpnameCountsInput
import com.sumberbarokah.posparfumrefill.domain.stockopname.StockOpnameCalculator
import com.sumberbarokah.posparfumrefill.domain.stockopname.StockOpnameConstants
import com.sumberbarokah.posparfumrefill.domain.stockopname.StockOpnameDetail
import com.sumberbarokah.posparfumrefill.domain.stockopname.StockOpnameLineRecord
import com.sumberbarokah.posparfumrefill.domain.stockopname.StockOpnamePostedAdjustment
import com.sumberbarokah.posparfumrefill.domain.stockopname.StockOpnameRecord
import com.sumberbarokah.posparfumrefill.domain.stockopname.StockOpnameRepository
import com.sumberbarokah.posparfumrefill.domain.stockopname.StockOpnameStatus
import com.sumberbarokah.posparfumrefill.domain.stockopname.StockOpnameSummary
import com.sumberbarokah.posparfumrefill.domain.stockopname.checkStockOpnameApproveSession
import com.sumberbarokah.posparfumrefill.domain.stockopname.checkStockOpnamePerformSession
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.math.BigInteger
import java.util.UUID

/**
 * Implementasi Room atomik untuk T18 Stock Opname dengan rekonsiliasi `completed_at`.
 *
 * Aturan rekonsiliasi:
 * - Saat mulai (`started_at`): simpan snapshot saldo sistem (`remaining_quantity` seluruh batch item).
 * - Input jumlah fisik tidak mengubah stok resmi.
 * - Saat selesai hitung (`completed_at`):
 *   `referenceBalance = snapshot + SUM(ledger.quantity_delta WHERE started_at < occurred_at <= completed_at)`.
 *   `variance = physicalQuantity - referenceBalance`.
 * - Saat persetujuan OWNER (`approved_at`):
 *   Posting hanya `variance` ke saldo terkini melalui `stock_adjustment` + `inventory_ledger` baru
 *   (IN wajib modal Rupiah > 0 + batch baru; OUT via alokasi FIFO + HPP integer).
 *   Seluruh pergerakan ledger setelah `completed_at` (`occurred_at > completed_at`) tetap terjaga!
 */
class RoomStockOpnameRepository(
    private val database: PosParfumDatabase,
    private val pinHasher: PinHasher,
    private val clockProvider: ClockProvider,
    private val lockoutPolicy: LockoutPolicy = LockoutPolicy(),
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) : StockOpnameRepository {

    private class OptimisticStockConflictException : IllegalStateException(
        "Batch stock state changed concurrently during stock opname approval"
    )

    private val writeMutex = Mutex()
    private val tenantDao get() = database.tenantCoreDao()
    private val stockDao get() = database.catalogStockCoreDao()
    private val opnameDao get() = database.stockOpnameDao()
    private val auditDao get() = database.onboardingLicenseDao()

    override suspend fun createStockOpname(
        actorSession: SessionContext,
        input: CreateStockOpnameInput
    ): DomainResult<StockOpnameDetail> {
        val guard = checkStockOpnamePerformSession(actorSession)
        if (guard is DomainResult.Failure) return guard

        val cleanReason = input.reason.trim()
        val cleanIdemKey = input.idempotencyKey.trim()
        if (cleanReason.isEmpty() || cleanIdemKey.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Alasan dan kunci idempotensi stock opname wajib diisi.",
                retryable = false
            )
        }

        val idemHash = StockOpnameCalculator.computeIdempotencyKeyHash(cleanIdemKey)
        val payloadHash = StockOpnameCalculator.computeCreatePayloadHash(cleanReason, input.inventoryItemIds)

        return writeMutex.withLock {
            try {
                var outcome: DomainResult<StockOpnameDetail>? = null
                database.withTransaction {
                    val liveUser = requireLivePerformActor(actorSession)
                    if (liveUser is DomainResult.Failure) {
                        outcome = liveUser
                        return@withTransaction
                    }

                    val tenantId = actorSession.tenantId.value
                    val actorId = actorSession.userId.value

                    // Idempotency replay check
                    val priorAudit = stockDao.getLatestAuditLogBySummaryPrefix(
                        tenantId = tenantId,
                        objectType = StockOpnameConstants.AUDIT_OBJECT_TYPE_STOCK_OPNAME,
                        summaryPrefix = "idempotency_key_hash=$idemHash|%"
                    )
                    if (priorAudit != null) {
                        val storedPayload = extractSummaryField(priorAudit.changeSummary.orEmpty(), "payload_hash")
                        if (storedPayload != payloadHash) {
                            outcome = DomainResult.Failure(
                                code = ErrorCode.IDEMPOTENCY_CONFLICT,
                                safeMessage = "Kunci idempotensi sudah digunakan dengan parameter stock opname berbeda.",
                                retryable = false
                            )
                            return@withTransaction
                        }
                        val existing = opnameDao.getOpname(tenantId, priorAudit.objectId)
                        if (existing != null) {
                            outcome = DomainResult.Success(
                                data = buildDetail(tenantId, existing, includeMovements = true, isReplay = true),
                                operationId = existing.id
                            )
                            return@withTransaction
                        }
                    }

                    val allItems = stockDao.getAllInventoryItemsByTenant(tenantId)
                        .filter { it.isActive == 1 && !RecipeSeedSlot.isGenericSeedId(it.id) }
                    val targetIds = input.inventoryItemIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                    val selectedItems = if (targetIds.isEmpty()) {
                        allItems
                    } else {
                        val byId = allItems.associateBy { it.id }
                        val resolved = mutableListOf<com.sumberbarokah.posparfumrefill.data.local.entity.InventoryItemEntity>()
                        for (reqId in targetIds) {
                            val found = byId[reqId]
                            if (found == null) {
                                val other = stockDao.getInventoryItemByIdAnyTenant(reqId)
                                outcome = if (other != null && other.tenantId != tenantId) {
                                    DomainResult.Failure(
                                        code = ErrorCode.TENANT_MISMATCH,
                                        safeMessage = "Item inventori tidak termasuk dalam toko aktif.",
                                        fieldErrors = mapOf("inventory_item_id" to FieldValidationCode.OUT_OF_RANGE),
                                        retryable = false
                                    )
                                } else {
                                    DomainResult.Failure(
                                        code = ErrorCode.VALIDATION_ERROR,
                                        safeMessage = "Item inventori tidak ditemukan atau tidak aktif.",
                                        fieldErrors = mapOf("inventory_item_id" to FieldValidationCode.OUT_OF_RANGE),
                                        retryable = false
                                    )
                                }
                                return@withTransaction
                            }
                            resolved.add(found)
                        }
                        resolved
                    }

                    if (selectedItems.isEmpty()) {
                        outcome = DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Belum ada item inventori aktif yang dapat di-opname.",
                            retryable = false
                        )
                        return@withTransaction
                    }

                    val startedAt = clockProvider.nowEpochMillis()
                    if (startedAt <= 0L) {
                        outcome = DomainResult.Failure(
                            code = ErrorCode.CLOCK_ANOMALY,
                            safeMessage = "Waktu perangkat tidak valid untuk memulai stock opname.",
                            retryable = false
                        )
                        return@withTransaction
                    }

                    val opnameId = idGenerator()
                    val opnameEntity = StockOpnameEntity(
                        id = opnameId,
                        tenantId = tenantId,
                        startedAt = startedAt,
                        completedAt = null,
                        status = StockOpnameStatus.IN_PROGRESS.name,
                        createdBy = actorId,
                        approvedBy = null,
                        approvedAt = null,
                        reason = cleanReason
                    )
                    opnameDao.insertOpname(opnameEntity)

                    val lines = selectedItems.map { item ->
                        val batches = stockDao.getBatchesForItemFifo(tenantId, item.id)
                        val snapshotQty = batches.fold(BigInteger.ZERO) { acc, b ->
                            acc.add(BigInteger.valueOf(b.remainingQuantity.toLong()))
                        }.intValueExact()
                        StockOpnameLineEntity(
                            id = idGenerator(),
                            tenantId = tenantId,
                            stockOpnameId = opnameId,
                            inventoryItemId = item.id,
                            systemQuantitySnapshot = snapshotQty,
                            physicalQuantity = null,
                            variance = null,
                            reconciledQuantity = null
                        )
                    }
                    opnameDao.insertOpnameLines(lines)

                    AuditHashChain.append(
                        dao = auditDao,
                        tenantId = tenantId,
                        actorUserId = actorId,
                        action = StockOpnameConstants.AUDIT_ACTION_STARTED,
                        objectType = StockOpnameConstants.AUDIT_OBJECT_TYPE_STOCK_OPNAME,
                        objectId = opnameId,
                        reason = cleanReason,
                        changeSummary = "idempotency_key_hash=$idemHash|payload_hash=$payloadHash|lines=${lines.size}|started_at=$startedAt",
                        occurredAt = startedAt,
                        idGenerator = idGenerator
                    )

                    outcome = DomainResult.Success(
                        data = buildDetail(tenantId, opnameEntity, includeMovements = true, isReplay = false),
                        operationId = opnameId
                    )
                }
                outcome ?: dbFailure("Stock opname gagal dibuat.")
            } catch (ex: SQLiteFullException) {
                storageFullFailure("Stock opname gagal disimpan karena penyimpanan penuh.")
            } catch (_: SQLiteConstraintException) {
                dbFailure("Data stock opname melanggar aturan integritas database.", retryable = false)
            } catch (_: SQLiteException) {
                dbFailure("Gagal membuat stock opname di database lokal.")
            } catch (_: ArithmeticException) {
                DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Saldo snapshot item melebihi batas perhitungan sistem.",
                    retryable = false
                )
            }
        }
    }

    override suspend fun saveCounts(
        actorSession: SessionContext,
        input: SaveStockOpnameCountsInput
    ): DomainResult<StockOpnameDetail> {
        val guard = checkStockOpnamePerformSession(actorSession)
        if (guard is DomainResult.Failure) return guard

        return writeMutex.withLock {
            try {
                var outcome: DomainResult<StockOpnameDetail>? = null
                database.withTransaction {
                    val liveUser = requireLivePerformActor(actorSession)
                    if (liveUser is DomainResult.Failure) {
                        outcome = liveUser
                        return@withTransaction
                    }

                    val tenantId = actorSession.tenantId.value
                    val actorId = actorSession.userId.value
                    val opname = loadOpnameCheckingTenant(tenantId, input.stockOpnameId)
                    if (opname is DomainResult.Failure) {
                        outcome = opname
                        return@withTransaction
                    }
                    val entity = (opname as DomainResult.Success).data
                    if (entity.status != StockOpnameStatus.IN_PROGRESS.name) {
                        outcome = DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Jumlah fisik hanya dapat diubah saat status stock opname masih IN_PROGRESS.",
                            retryable = false
                        )
                        return@withTransaction
                    }

                    val existingLines = opnameDao.getOpnameLines(tenantId, entity.id).associateBy { it.inventoryItemId }
                    val now = clockProvider.nowEpochMillis()
                    var updatedCount = 0
                    for (entry in input.counts) {
                        if (entry.physicalQuantity < 0) {
                            outcome = DomainResult.Failure(
                                code = ErrorCode.VALIDATION_ERROR,
                                safeMessage = "Jumlah fisik tidak boleh negatif.",
                                fieldErrors = mapOf("physical_quantity" to FieldValidationCode.NEGATIVE_NOT_ALLOWED),
                                retryable = false
                            )
                            return@withTransaction
                        }
                        val line = existingLines[entry.inventoryItemId.trim()] ?: continue
                        val deltaDuring = opnameDao.sumLedgerDeltaBetween(
                            tenantId = tenantId,
                            inventoryItemId = line.inventoryItemId,
                            fromExclusiveEpochMillis = entity.startedAt,
                            toInclusiveEpochMillis = maxOf(now, entity.startedAt)
                        )
                        val refBalance = StockOpnameCalculator.computeReferenceBalance(line.systemQuantitySnapshot, deltaDuring)
                        val previewVariance = StockOpnameCalculator.computeVariance(entry.physicalQuantity, refBalance)
                        opnameDao.updateOpnameLine(
                            line.copy(
                                physicalQuantity = entry.physicalQuantity,
                                variance = previewVariance.toIntChecked(),
                                reconciledQuantity = refBalance.toIntChecked()
                            )
                        )
                        updatedCount++
                    }

                    AuditHashChain.append(
                        dao = auditDao,
                        tenantId = tenantId,
                        actorUserId = actorId,
                        action = StockOpnameConstants.AUDIT_ACTION_COUNTS_UPDATED,
                        objectType = StockOpnameConstants.AUDIT_OBJECT_TYPE_STOCK_OPNAME,
                        objectId = entity.id,
                        reason = "Simpan hasil hitung fisik sementara ($updatedCount item)",
                        changeSummary = "updated_lines=$updatedCount",
                        occurredAt = now,
                        idGenerator = idGenerator
                    )

                    outcome = DomainResult.Success(
                        data = buildDetail(tenantId, entity, includeMovements = true, isReplay = false),
                        operationId = entity.id
                    )
                }
                outcome ?: dbFailure("Gagal menyimpan hasil hitung fisik.")
            } catch (_: SQLiteFullException) {
                storageFullFailure("Penyimpanan penuh saat menyimpan hasil hitung fisik.")
            } catch (_: SQLiteException) {
                dbFailure("Gagal memperbarui hasil hitung fisik.")
            } catch (_: ArithmeticException) {
                DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Nilai selisih melebihi batas perhitungan sistem.",
                    retryable = false
                )
            }
        }
    }

    override suspend fun completeStockOpname(
        actorSession: SessionContext,
        input: CompleteStockOpnameInput
    ): DomainResult<StockOpnameDetail> {
        val guard = checkStockOpnamePerformSession(actorSession)
        if (guard is DomainResult.Failure) return guard

        return writeMutex.withLock {
            try {
                var outcome: DomainResult<StockOpnameDetail>? = null
                database.withTransaction {
                    val liveUser = requireLivePerformActor(actorSession)
                    if (liveUser is DomainResult.Failure) {
                        outcome = liveUser
                        return@withTransaction
                    }

                    val tenantId = actorSession.tenantId.value
                    val actorId = actorSession.userId.value
                    val opnameResult = loadOpnameCheckingTenant(tenantId, input.stockOpnameId)
                    if (opnameResult is DomainResult.Failure) {
                        outcome = opnameResult
                        return@withTransaction
                    }
                    val entity = (opnameResult as DomainResult.Success).data
                    if (entity.status != StockOpnameStatus.IN_PROGRESS.name) {
                        outcome = DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Stock opname sudah diselesaikan atau tidak dalam status IN_PROGRESS.",
                            retryable = false
                        )
                        return@withTransaction
                    }

                    val completedAt = clockProvider.nowEpochMillis()
                    if (completedAt < entity.startedAt) {
                        outcome = DomainResult.Failure(
                            code = ErrorCode.CLOCK_ANOMALY,
                            safeMessage = "Waktu perangkat lebih awal dari waktu mulai stock opname.",
                            retryable = false
                        )
                        return@withTransaction
                    }

                    val existingLines = opnameDao.getOpnameLines(tenantId, entity.id)
                    val inputMap = input.counts.associateBy { it.inventoryItemId.trim() }

                    var countedCount = 0
                    var varianceCount = 0
                    for (line in existingLines) {
                        val submitted = inputMap[line.inventoryItemId]
                        if (submitted != null && submitted.physicalQuantity < 0) {
                            outcome = DomainResult.Failure(
                                code = ErrorCode.VALIDATION_ERROR,
                                safeMessage = "Jumlah fisik tidak boleh negatif.",
                                fieldErrors = mapOf("physical_quantity" to FieldValidationCode.NEGATIVE_NOT_ALLOWED),
                                retryable = false
                            )
                            return@withTransaction
                        }
                        val physicalQty = submitted?.physicalQuantity ?: line.physicalQuantity
                        if (physicalQty == null) {
                            outcome = DomainResult.Failure(
                                code = ErrorCode.FIELD_REQUIRED,
                                safeMessage = "Seluruh item pada opname wajib diisi jumlah fisiknya sebelum diselesaikan.",
                                fieldErrors = mapOf("physical_quantity" to FieldValidationCode.REQUIRED),
                                retryable = false
                            )
                            return@withTransaction
                        }

                        // Rumus normatif T18:
                        // saldo acuan pada completed_at = snapshot + SUM(ledger setelah started_at sampai completed_at)
                        // variance = jumlah fisik - saldo acuan
                        val deltaDuring = opnameDao.sumLedgerDeltaBetween(
                            tenantId = tenantId,
                            inventoryItemId = line.inventoryItemId,
                            fromExclusiveEpochMillis = entity.startedAt,
                            toInclusiveEpochMillis = completedAt
                        )
                        val referenceAtCompleted = StockOpnameCalculator.computeReferenceBalance(
                            line.systemQuantitySnapshot,
                            deltaDuring
                        )
                        val variance = StockOpnameCalculator.computeVariance(physicalQty, referenceAtCompleted)
                        opnameDao.updateOpnameLine(
                            line.copy(
                                physicalQuantity = physicalQty,
                                variance = variance.toIntChecked(),
                                reconciledQuantity = referenceAtCompleted.toIntChecked()
                            )
                        )
                        countedCount++
                        if (variance != 0L) varianceCount++
                    }

                    val updatedEntity = entity.copy(
                        completedAt = completedAt,
                        status = StockOpnameStatus.PENDING_APPROVAL.name
                    )
                    opnameDao.updateOpname(updatedEntity)

                    AuditHashChain.append(
                        dao = auditDao,
                        tenantId = tenantId,
                        actorUserId = actorId,
                        action = StockOpnameConstants.AUDIT_ACTION_COMPLETED,
                        objectType = StockOpnameConstants.AUDIT_OBJECT_TYPE_STOCK_OPNAME,
                        objectId = entity.id,
                        reason = "Hitung fisik selesai, menunggu persetujuan OWNER",
                        changeSummary = "completed_at=$completedAt|counted_lines=$countedCount|variance_lines=$varianceCount",
                        occurredAt = completedAt,
                        idGenerator = idGenerator
                    )

                    outcome = DomainResult.Success(
                        data = buildDetail(tenantId, updatedEntity, includeMovements = true, isReplay = false),
                        operationId = entity.id
                    )
                }
                outcome ?: dbFailure("Gagal menyelesaikan hitung fisik stock opname.")
            } catch (_: SQLiteFullException) {
                storageFullFailure("Penyimpanan penuh saat menyelesaikan stock opname.")
            } catch (_: SQLiteException) {
                dbFailure("Gagal menyelesaikan stock opname di database lokal.")
            } catch (_: ArithmeticException) {
                DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Nilai rekonsiliasi melebihi batas perhitungan sistem.",
                    retryable = false
                )
            }
        }
    }

    override suspend fun approveStockOpname(
        actorSession: SessionContext,
        input: ApproveStockOpnameInput
    ): DomainResult<ApproveStockOpnameResult> {
        val guard = checkStockOpnameApproveSession(actorSession)
        if (guard is DomainResult.Failure) return guard

        val ownerPinCopy = input.ownerPinCharsCopy()
        return try {
            val pinFormat = pinHasher.validatePinFormat(ownerPinCopy)
            if (pinFormat is DomainResult.Failure) return pinFormat

            val tenantId = actorSession.tenantId.value
            val ownerId = actorSession.userId.value

            val authCheck = verifyLiveOwnerPin(tenantId, ownerId, ownerPinCopy)
            if (authCheck is DomainResult.Failure) return authCheck

            val cleanIdemKey = input.idempotencyKey.trim()
            val idemHash = StockOpnameCalculator.computeIdempotencyKeyHash(cleanIdemKey)
            val normalizedCosts = input.positiveVarianceCostsIdr.mapKeys { it.key.trim() }
            val payloadHash = StockOpnameCalculator.computeApprovalPayloadHash(
                stockOpnameId = input.stockOpnameId,
                positiveCosts = normalizedCosts,
                approvalNote = input.approvalNote
            )
            val allowCostView = actorSession.hasPermission(StockOpnameConstants.PERMISSION_VIEW_COST_PRICE)

            writeMutex.withLock {
                try {
                    var outcome: DomainResult<ApproveStockOpnameResult>? = null
                    database.withTransaction {
                        val liveOwner = requireLiveActiveOwner(actorSession)
                        if (liveOwner is DomainResult.Failure) {
                            outcome = liveOwner
                            return@withTransaction
                        }

                        val now = clockProvider.nowEpochMillis()
                        resetFailedPinAttemptsIfNeeded(tenantId, ownerId, now)

                        val opnameResult = loadOpnameCheckingTenant(tenantId, input.stockOpnameId)
                        if (opnameResult is DomainResult.Failure) {
                            outcome = opnameResult
                            return@withTransaction
                        }
                        val entity = (opnameResult as DomainResult.Success).data

                        // Idempotency replay if already APPROVED
                        if (entity.status == StockOpnameStatus.APPROVED.name) {
                            val priorAudit = stockDao.getAuditLogsForObject(
                                tenantId = tenantId,
                                objectType = StockOpnameConstants.AUDIT_OBJECT_TYPE_STOCK_OPNAME,
                                objectId = entity.id,
                                action = StockOpnameConstants.AUDIT_ACTION_APPROVED
                            ).lastOrNull()
                            val summary = priorAudit?.changeSummary.orEmpty()
                            val storedIdem = extractSummaryField(summary, "idempotency_key_hash")
                            val storedPayload = extractSummaryField(summary, "payload_hash")
                            if (storedIdem == idemHash && storedPayload == payloadHash) {
                                val detail = buildDetail(tenantId, entity, includeMovements = true, isReplay = true)
                                val adjIds = extractSummaryField(summary, "adjustment_ids")
                                    ?.split(',')
                                    ?.filter { it.isNotBlank() }
                                    .orEmpty()
                                val posted = adjIds.mapNotNull { adjId ->
                                    loadPostedAdjustment(tenantId, adjId, allowCostView)
                                }
                                outcome = DomainResult.Success(
                                    data = ApproveStockOpnameResult(
                                        detail = detail,
                                        postedAdjustments = posted,
                                        isIdempotentReplay = true
                                    ),
                                    operationId = entity.id
                                )
                                return@withTransaction
                            }
                            outcome = DomainResult.Failure(
                                code = ErrorCode.IDEMPOTENCY_CONFLICT,
                                safeMessage = "Stock opname ini sudah disetujui sebelumnya.",
                                retryable = false
                            )
                            return@withTransaction
                        }

                        if (entity.status != StockOpnameStatus.PENDING_APPROVAL.name || entity.completedAt == null) {
                            outcome = DomainResult.Failure(
                                code = ErrorCode.VALIDATION_ERROR,
                                safeMessage = "Stock opname harus berstatus PENDING_APPROVAL sebelum disetujui.",
                                retryable = false
                            )
                            return@withTransaction
                        }
                        val completedAt = entity.completedAt
                        if (now < completedAt) {
                            outcome = DomainResult.Failure(
                                code = ErrorCode.CLOCK_ANOMALY,
                                safeMessage = "Waktu perangkat lebih awal dari waktu selesai hitung fisik.",
                                retryable = false
                            )
                            return@withTransaction
                        }

                        val lines = opnameDao.getOpnameLines(tenantId, entity.id)
                        if (lines.isEmpty()) {
                            outcome = DomainResult.Failure(
                                code = ErrorCode.VALIDATION_ERROR,
                                safeMessage = "Stock opname tidak memiliki baris item.",
                                retryable = false
                            )
                            return@withTransaction
                        }

                        // Pre-validate EVERY line before posting any mutation (100% atomic)
                        data class ReconciledPlan(
                            val line: StockOpnameLineEntity,
                            val itemUnit: UnitType,
                            val referenceAtCompleted: Long,
                            val variance: Long,
                            val positiveCostIdr: Long?
                        )
                        val plans = ArrayList<ReconciledPlan>(lines.size)
                        for (line in lines) {
                            val physicalQty = line.physicalQuantity
                                ?: run {
                                    outcome = DomainResult.Failure(
                                        code = ErrorCode.FIELD_REQUIRED,
                                        safeMessage = "Ada item yang belum memiliki hasil hitung fisik.",
                                        retryable = false
                                    )
                                    return@withTransaction
                                }
                            val item = stockDao.getInventoryItem(tenantId, line.inventoryItemId)
                                ?: run {
                                    outcome = DomainResult.Failure(
                                        code = ErrorCode.VALIDATION_ERROR,
                                        safeMessage = "Item inventori pada opname tidak ditemukan.",
                                        retryable = false
                                    )
                                    return@withTransaction
                                }
                            val itemUnit = runCatching { UnitType.valueOf(item.unitType) }.getOrNull()
                                ?: run {
                                    outcome = DomainResult.Failure(
                                        code = ErrorCode.VALIDATION_ERROR,
                                        safeMessage = "Satuan item inventori tidak valid.",
                                        retryable = false
                                    )
                                    return@withTransaction
                                }

                            val deltaDuring = opnameDao.sumLedgerDeltaBetween(
                                tenantId = tenantId,
                                inventoryItemId = line.inventoryItemId,
                                fromExclusiveEpochMillis = entity.startedAt,
                                toInclusiveEpochMillis = completedAt
                            )
                            val referenceAtCompleted = StockOpnameCalculator.computeReferenceBalance(
                                line.systemQuantitySnapshot,
                                deltaDuring
                            )
                            val variance = StockOpnameCalculator.computeVariance(physicalQty, referenceAtCompleted)
                            val varianceInt = variance.toIntChecked()
                            val positiveCost = if (varianceInt > 0) {
                                val provided = normalizedCosts[line.inventoryItemId]
                                if (provided == null || provided <= 0L) {
                                    outcome = DomainResult.Failure(
                                        code = ErrorCode.VALIDATION_ERROR,
                                        safeMessage = "Variance positif pada '${item.itemName}' wajib disertai total nilai modal Rupiah positif (> 0). Tidak ada nilai HPP default.",
                                        fieldErrors = mapOf("acquisition_cost_total" to FieldValidationCode.MUST_BE_POSITIVE),
                                        retryable = false
                                    )
                                    return@withTransaction
                                }
                                provided
                            } else {
                                null
                            }

                            plans.add(
                                ReconciledPlan(
                                    line = line,
                                    itemUnit = itemUnit,
                                    referenceAtCompleted = referenceAtCompleted,
                                    variance = variance,
                                    positiveCostIdr = positiveCost
                                )
                            )
                        }

                        // Execute atomic posting for each non-zero variance
                        val postedAdjustments = mutableListOf<StockOpnamePostedAdjustment>()
                        val cleanNote = input.approvalNote?.trim()?.takeIf { it.isNotEmpty() }
                        val reasonDetailBase = buildString {
                            append("Stock Opname ")
                            append(entity.id.take(8))
                            append(": ")
                            append(cleanNote ?: entity.reason)
                        }

                        for (plan in plans) {
                            val varianceInt = plan.variance.toIntChecked()
                            val refInt = plan.referenceAtCompleted.toIntChecked()
                            opnameDao.updateOpnameLine(
                                plan.line.copy(
                                    variance = varianceInt,
                                    reconciledQuantity = refInt
                                )
                            )

                            if (varianceInt == 0) continue

                            val ledgerIdemKey = StockOpnameCalculator.deriveAdjustmentLedgerIdempotencyKey(
                                approvalIdempotencyKeyHash = idemHash,
                                stockOpnameId = entity.id,
                                inventoryItemId = plan.line.inventoryItemId
                            )
                            val existingBatches = stockDao.getBatchesForItemFifo(tenantId, plan.line.inventoryItemId)

                            if (varianceInt > 0) {
                                val costIdr = plan.positiveCostIdr!!
                                val unitCostResult = PurchaseCostAllocator.computeUnitCostScaled(
                                    acquisitionCostTotal = costIdr,
                                    initialQuantity = varianceInt,
                                    fieldPrefix = "acquisition_cost_total"
                                )
                                if (unitCostResult is DomainResult.Failure) {
                                    outcome = unitCostResult
                                    return@withTransaction
                                }
                                val unitCostScaled = (unitCostResult as DomainResult.Success).data

                                val adjustmentId = idGenerator()
                                val batchId = idGenerator()
                                val ledgerId = idGenerator()

                                val batchEntity = InventoryBatchEntity(
                                    id = batchId,
                                    tenantId = tenantId,
                                    inventoryItemId = plan.line.inventoryItemId,
                                    purchaseLineId = null,
                                    receivedAt = now,
                                    expiryDate = null,
                                    initialQuantity = varianceInt,
                                    remainingQuantity = varianceInt,
                                    unitType = plan.itemUnit.name,
                                    acquisitionCostTotal = costIdr,
                                    unitCostScaled = unitCostScaled,
                                    remainingAcquisitionCostTotal = costIdr,
                                    createdAt = now,
                                    sourceStockAdjustmentId = adjustmentId
                                )
                                stockDao.insertInventoryBatch(batchEntity)

                                val ledgerEntity = InventoryLedgerEntity(
                                    id = ledgerId,
                                    tenantId = tenantId,
                                    inventoryItemId = plan.line.inventoryItemId,
                                    batchId = batchId,
                                    movementType = InventoryCostConstants.MOVEMENT_TYPE_ADJUSTMENT_IN,
                                    quantityDelta = varianceInt,
                                    referenceType = InventoryCostConstants.REFERENCE_TYPE_STOCK_ADJUSTMENT,
                                    referenceId = adjustmentId,
                                    reasonCategory = StockAdjustmentCategory.RECORDING_ERROR.name,
                                    reason = reasonDetailBase,
                                    actorUserId = ownerId,
                                    occurredAt = now,
                                    idempotencyKey = ledgerIdemKey
                                )
                                stockDao.insertInventoryLedger(ledgerEntity)

                                val adjustmentEntity = StockAdjustmentEntity(
                                    id = adjustmentId,
                                    tenantId = tenantId,
                                    inventoryItemId = plan.line.inventoryItemId,
                                    batchId = batchId,
                                    adjustmentDirection = StockAdjustmentDirection.IN.name,
                                    quantity = varianceInt,
                                    reasonCategory = StockAdjustmentCategory.RECORDING_ERROR.name,
                                    reasonDetail = reasonDetailBase,
                                    approvedBy = ownerId,
                                    createdBy = entity.createdBy,
                                    createdAt = now,
                                    ledgerId = ledgerId,
                                    acquisitionCostTotal = costIdr
                                )
                                stockDao.insertStockAdjustment(adjustmentEntity)

                                AuditHashChain.append(
                                    dao = auditDao,
                                    tenantId = tenantId,
                                    actorUserId = ownerId,
                                    action = InventoryCostConstants.AUDIT_ACTION_STOCK_ADJUSTMENT_RECORDED,
                                    objectType = InventoryCostConstants.AUDIT_OBJECT_TYPE_STOCK_ADJUSTMENT,
                                    objectId = adjustmentId,
                                    reason = reasonDetailBase,
                                    changeSummary = "source=stock_opname|opname_id=${entity.id}|direction=IN|qty=$varianceInt|cost_idr=$costIdr",
                                    occurredAt = now,
                                    idGenerator = idGenerator
                                )

                                postedAdjustments.add(
                                    StockOpnamePostedAdjustment(
                                        lineId = plan.line.id,
                                        inventoryItemId = InventoryItemId(plan.line.inventoryItemId),
                                        adjustment = adjustmentEntity.toDomain(),
                                        ledger = ledgerEntity.toDomain(),
                                        createdBatch = batchEntity.toDomain(),
                                        allocations = emptyList(),
                                        totalAllocatedCostIdr = if (allowCostView) costIdr else null
                                    )
                                )
                            } else {
                                val outQty = -varianceInt
                                val fifoPlanResult = FifoCostCalculator.planAllocations(
                                    tenantId = actorSession.tenantId,
                                    expectedItemId = InventoryItemId(plan.line.inventoryItemId),
                                    expectedUnitType = plan.itemUnit,
                                    requestedQuantity = outQty,
                                    allItemBatches = existingBatches.map { it.toDomain() }
                                )
                                if (fifoPlanResult is DomainResult.Failure) {
                                    throw InsufficientOpnameStockException(fifoPlanResult.safeMessage)
                                }
                                val fifoPlan = (fifoPlanResult as DomainResult.Success).data

                                val adjustmentId = idGenerator()
                                val ledgerId = idGenerator()
                                val targetBatchId = if (fifoPlan.slices.size == 1) fifoPlan.slices.single().batchId else null

                                val ledgerEntity = InventoryLedgerEntity(
                                    id = ledgerId,
                                    tenantId = tenantId,
                                    inventoryItemId = plan.line.inventoryItemId,
                                    batchId = targetBatchId,
                                    movementType = InventoryCostConstants.MOVEMENT_TYPE_ADJUSTMENT_OUT,
                                    quantityDelta = -outQty,
                                    referenceType = InventoryCostConstants.REFERENCE_TYPE_STOCK_ADJUSTMENT,
                                    referenceId = adjustmentId,
                                    reasonCategory = StockAdjustmentCategory.RECORDING_ERROR.name,
                                    reason = reasonDetailBase,
                                    actorUserId = ownerId,
                                    occurredAt = now,
                                    idempotencyKey = ledgerIdemKey
                                )
                                stockDao.insertInventoryLedger(ledgerEntity)

                                val allocEntities = ArrayList<StockBatchAllocationEntity>(fifoPlan.slices.size)
                                for (slice in fifoPlan.slices) {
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
                                    val allocEntity = StockBatchAllocationEntity(
                                        id = idGenerator(),
                                        tenantId = tenantId,
                                        inventoryLedgerId = ledgerId,
                                        batchId = slice.batchId,
                                        quantity = slice.allocatedQuantity,
                                        allocatedCostTotal = slice.allocatedCostTotal,
                                        createdAt = now
                                    )
                                    stockDao.insertStockBatchAllocation(allocEntity)
                                    allocEntities.add(allocEntity)
                                }

                                val adjustmentEntity = StockAdjustmentEntity(
                                    id = adjustmentId,
                                    tenantId = tenantId,
                                    inventoryItemId = plan.line.inventoryItemId,
                                    batchId = targetBatchId,
                                    adjustmentDirection = StockAdjustmentDirection.OUT.name,
                                    quantity = outQty,
                                    reasonCategory = StockAdjustmentCategory.RECORDING_ERROR.name,
                                    reasonDetail = reasonDetailBase,
                                    approvedBy = ownerId,
                                    createdBy = entity.createdBy,
                                    createdAt = now,
                                    ledgerId = ledgerId,
                                    acquisitionCostTotal = 0L
                                )
                                stockDao.insertStockAdjustment(adjustmentEntity)

                                AuditHashChain.append(
                                    dao = auditDao,
                                    tenantId = tenantId,
                                    actorUserId = ownerId,
                                    action = InventoryCostConstants.AUDIT_ACTION_STOCK_ADJUSTMENT_RECORDED,
                                    objectType = InventoryCostConstants.AUDIT_OBJECT_TYPE_STOCK_ADJUSTMENT,
                                    objectId = adjustmentId,
                                    reason = reasonDetailBase,
                                    changeSummary = "source=stock_opname|opname_id=${entity.id}|direction=OUT|qty=$outQty|cost_idr=${fifoPlan.totalCostAmountIdr}",
                                    occurredAt = now,
                                    idGenerator = idGenerator
                                )

                                postedAdjustments.add(
                                    StockOpnamePostedAdjustment(
                                        lineId = plan.line.id,
                                        inventoryItemId = InventoryItemId(plan.line.inventoryItemId),
                                        adjustment = adjustmentEntity.toDomain(),
                                        ledger = ledgerEntity.toDomain(),
                                        createdBatch = null,
                                        allocations = allocEntities.map { it.toDomain(includeCost = allowCostView) },
                                        totalAllocatedCostIdr = if (allowCostView) fifoPlan.totalCostAmountIdr else null
                                    )
                                )
                            }
                        }

                        val approvedEntity = entity.copy(
                            status = StockOpnameStatus.APPROVED.name,
                            approvedBy = ownerId,
                            approvedAt = now
                        )
                        opnameDao.updateOpname(approvedEntity)

                        val adjIdCsv = postedAdjustments.joinToString(",") { it.adjustment.id }
                        AuditHashChain.append(
                            dao = auditDao,
                            tenantId = tenantId,
                            actorUserId = ownerId,
                            action = StockOpnameConstants.AUDIT_ACTION_APPROVED,
                            objectType = StockOpnameConstants.AUDIT_OBJECT_TYPE_STOCK_OPNAME,
                            objectId = entity.id,
                            reason = cleanNote ?: entity.reason,
                            changeSummary = "idempotency_key_hash=$idemHash|payload_hash=$payloadHash|posted_count=${postedAdjustments.size}|adjustment_ids=$adjIdCsv",
                            occurredAt = now,
                            idGenerator = idGenerator
                        )

                        outcome = DomainResult.Success(
                            data = ApproveStockOpnameResult(
                                detail = buildDetail(tenantId, approvedEntity, includeMovements = true, isReplay = false),
                                postedAdjustments = postedAdjustments,
                                isIdempotentReplay = false
                            ),
                            operationId = entity.id
                        )
                    }
                    outcome ?: dbFailure("Persetujuan stock opname gagal diproses.")
                } catch (ex: InsufficientOpnameStockException) {
                    DomainResult.Failure(
                        code = ErrorCode.INSUFFICIENT_STOCK,
                        safeMessage = ex.message ?: "Stok terkini tidak mencukupi untuk selisih negatif opname. Seluruh persetujuan dibatalkan.",
                        retryable = false
                    )
                } catch (_: OptimisticStockConflictException) {
                    DomainResult.Failure(
                        code = ErrorCode.INSUFFICIENT_STOCK,
                        safeMessage = "Kondisi stok berubah saat persetujuan berlangsung. Seluruh perubahan dibatalkan.",
                        retryable = true
                    )
                } catch (_: SQLiteFullException) {
                    storageFullFailure("Penyimpanan penuh. Persetujuan stock opname dibatalkan.")
                } catch (_: SQLiteConstraintException) {
                    dbFailure("Persetujuan stock opname melanggar aturan integritas database.", retryable = false)
                } catch (_: SQLiteException) {
                    dbFailure("Gagal menyimpan persetujuan stock opname.")
                } catch (_: ArithmeticException) {
                    DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Perhitungan nilai atau selisih opname melebihi batas sistem.",
                        retryable = false
                    )
                }
            }
        } finally {
            ownerPinCopy.fill('\u0000')
        }
    }

    override suspend fun rejectStockOpname(
        actorSession: SessionContext,
        input: RejectStockOpnameInput
    ): DomainResult<StockOpnameDetail> {
        val guard = checkStockOpnameApproveSession(actorSession)
        if (guard is DomainResult.Failure) return guard

        val cleanReason = input.reason.trim()
        return writeMutex.withLock {
            try {
                var outcome: DomainResult<StockOpnameDetail>? = null
                database.withTransaction {
                    val liveOwner = requireLiveActiveOwner(actorSession)
                    if (liveOwner is DomainResult.Failure) {
                        outcome = liveOwner
                        return@withTransaction
                    }
                    val tenantId = actorSession.tenantId.value
                    val ownerId = actorSession.userId.value
                    val opnameResult = loadOpnameCheckingTenant(tenantId, input.stockOpnameId)
                    if (opnameResult is DomainResult.Failure) {
                        outcome = opnameResult
                        return@withTransaction
                    }
                    val entity = (opnameResult as DomainResult.Success).data
                    if (entity.status != StockOpnameStatus.PENDING_APPROVAL.name) {
                        outcome = DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Hanya stock opname berstatus PENDING_APPROVAL yang dapat ditolak.",
                            retryable = false
                        )
                        return@withTransaction
                    }
                    val now = clockProvider.nowEpochMillis()
                    val rejectedEntity = entity.copy(
                        status = StockOpnameStatus.REJECTED.name,
                        approvedBy = ownerId,
                        approvedAt = now
                    )
                    opnameDao.updateOpname(rejectedEntity)

                    AuditHashChain.append(
                        dao = auditDao,
                        tenantId = tenantId,
                        actorUserId = ownerId,
                        action = StockOpnameConstants.AUDIT_ACTION_REJECTED,
                        objectType = StockOpnameConstants.AUDIT_OBJECT_TYPE_STOCK_OPNAME,
                        objectId = entity.id,
                        reason = cleanReason,
                        changeSummary = "status=REJECTED",
                        occurredAt = now,
                        idGenerator = idGenerator
                    )

                    outcome = DomainResult.Success(
                        data = buildDetail(tenantId, rejectedEntity, includeMovements = true, isReplay = false),
                        operationId = entity.id
                    )
                }
                outcome ?: dbFailure("Gagal menolak stock opname.")
            } catch (_: SQLiteException) {
                dbFailure("Gagal menyimpan penolakan stock opname.")
            }
        }
    }

    override suspend fun cancelStockOpname(
        actorSession: SessionContext,
        input: CancelStockOpnameInput
    ): DomainResult<StockOpnameDetail> {
        val guard = checkStockOpnamePerformSession(actorSession)
        if (guard is DomainResult.Failure) return guard

        val cleanReason = input.reason.trim()
        return writeMutex.withLock {
            try {
                var outcome: DomainResult<StockOpnameDetail>? = null
                database.withTransaction {
                    val liveUser = requireLivePerformActor(actorSession)
                    if (liveUser is DomainResult.Failure) {
                        outcome = liveUser
                        return@withTransaction
                    }
                    val tenantId = actorSession.tenantId.value
                    val actorId = actorSession.userId.value
                    val opnameResult = loadOpnameCheckingTenant(tenantId, input.stockOpnameId)
                    if (opnameResult is DomainResult.Failure) {
                        outcome = opnameResult
                        return@withTransaction
                    }
                    val entity = (opnameResult as DomainResult.Success).data
                    if (entity.status != StockOpnameStatus.IN_PROGRESS.name) {
                        outcome = DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Hanya stock opname berstatus IN_PROGRESS yang dapat dibatalkan.",
                            retryable = false
                        )
                        return@withTransaction
                    }
                    val now = clockProvider.nowEpochMillis()
                    val cancelledEntity = entity.copy(status = StockOpnameStatus.CANCELLED.name)
                    opnameDao.updateOpname(cancelledEntity)

                    AuditHashChain.append(
                        dao = auditDao,
                        tenantId = tenantId,
                        actorUserId = actorId,
                        action = StockOpnameConstants.AUDIT_ACTION_CANCELLED,
                        objectType = StockOpnameConstants.AUDIT_OBJECT_TYPE_STOCK_OPNAME,
                        objectId = entity.id,
                        reason = cleanReason,
                        changeSummary = "status=CANCELLED",
                        occurredAt = now,
                        idGenerator = idGenerator
                    )

                    outcome = DomainResult.Success(
                        data = buildDetail(tenantId, cancelledEntity, includeMovements = true, isReplay = false),
                        operationId = entity.id
                    )
                }
                outcome ?: dbFailure("Gagal membatalkan stock opname.")
            } catch (_: SQLiteException) {
                dbFailure("Gagal membatalkan stock opname di database lokal.")
            }
        }
    }

    override suspend fun getStockOpnameDetail(
        actorSession: SessionContext,
        stockOpnameId: String
    ): DomainResult<StockOpnameDetail> {
        val guard = checkStockOpnamePerformSession(actorSession)
        if (guard is DomainResult.Failure) return guard

        val liveUser = requireLivePerformActor(actorSession)
        if (liveUser is DomainResult.Failure) return liveUser

        val tenantId = actorSession.tenantId.value
        val opnameResult = loadOpnameCheckingTenant(tenantId, stockOpnameId)
        if (opnameResult is DomainResult.Failure) return opnameResult

        return DomainResult.Success(
            buildDetail(tenantId, (opnameResult as DomainResult.Success).data, includeMovements = true, isReplay = false)
        )
    }

    override suspend fun listStockOpnames(
        actorSession: SessionContext
    ): DomainResult<List<StockOpnameSummary>> {
        val guard = checkStockOpnamePerformSession(actorSession)
        if (guard is DomainResult.Failure) return guard

        val liveUser = requireLivePerformActor(actorSession)
        if (liveUser is DomainResult.Failure) return liveUser

        val tenantId = actorSession.tenantId.value
        val userNames = tenantDao.getAllUsersByTenant(tenantId).associate { it.id to it.displayName }
        val opnames = opnameDao.listOpnamesByTenant(tenantId)
        val summaries = opnames.map { entity ->
            val lines = opnameDao.getOpnameLines(tenantId, entity.id)
            StockOpnameSummary(
                opname = entity.toRecord(userNames),
                totalLines = lines.size,
                countedLines = lines.count { it.physicalQuantity != null },
                varianceLines = lines.count { (it.variance ?: 0) != 0 }
            )
        }
        return DomainResult.Success(summaries)
    }

    private suspend fun buildDetail(
        tenantId: String,
        entity: StockOpnameEntity,
        includeMovements: Boolean,
        isReplay: Boolean
    ): StockOpnameDetail {
        val userNames = tenantDao.getAllUsersByTenant(tenantId).associate { it.id to it.displayName }
        val itemsById = stockDao.getAllInventoryItemsByTenant(tenantId).associateBy { it.id }
        val now = clockProvider.nowEpochMillis()
        val endBoundary = entity.completedAt ?: maxOf(now, entity.startedAt)
        val lineEntities = opnameDao.getOpnameLines(tenantId, entity.id)
        val isApproved = entity.status == StockOpnameStatus.APPROVED.name

        val lineRecords = lineEntities.map { line ->
            val item = itemsById[line.inventoryItemId]
            val unitType = item?.unitType?.let { runCatching { UnitType.valueOf(it) }.getOrNull() } ?: UnitType.ML
            val deltaDuring = opnameDao.sumLedgerDeltaBetween(
                tenantId = tenantId,
                inventoryItemId = line.inventoryItemId,
                fromExclusiveEpochMillis = entity.startedAt,
                toInclusiveEpochMillis = endBoundary
            )
            val deltaAfter = if (entity.completedAt != null) {
                opnameDao.sumLedgerDeltaAfter(
                    tenantId = tenantId,
                    inventoryItemId = line.inventoryItemId,
                    fromExclusiveEpochMillis = entity.completedAt
                )
            } else {
                0L
            }
            val refBalance = StockOpnameCalculator.computeReferenceBalance(
                line.systemQuantitySnapshot,
                deltaDuring
            )
            val currentBatches = stockDao.getBatchesForItemFifo(tenantId, line.inventoryItemId)
            val currentBalance = currentBatches.fold(BigInteger.ZERO) { acc, b ->
                acc.add(BigInteger.valueOf(b.remainingQuantity.toLong()))
            }.longValueExact()

            val effectiveVariance = line.variance?.toLong()
                ?: line.physicalQuantity?.let { StockOpnameCalculator.computeVariance(it, refBalance) }
            val projectedAfter = when {
                isApproved -> currentBalance
                effectiveVariance != null -> StockOpnameCalculator.computeProjectedBalance(currentBalance, effectiveVariance)
                else -> null
            }
            val movements = if (includeMovements) {
                opnameDao.getLedgerMovementsAfter(tenantId, line.inventoryItemId, entity.startedAt)
                    .map { it.toDomain() }
            } else {
                emptyList()
            }

            StockOpnameLineRecord(
                id = line.id,
                tenantId = TenantId(line.tenantId),
                stockOpnameId = line.stockOpnameId,
                inventoryItemId = InventoryItemId(line.inventoryItemId),
                itemName = item?.itemName ?: line.inventoryItemId,
                itemCategory = item?.inventoryCategory.orEmpty(),
                unitType = unitType,
                systemQuantitySnapshot = line.systemQuantitySnapshot,
                physicalQuantity = line.physicalQuantity,
                variance = line.variance,
                reconciledQuantity = line.reconciledQuantity,
                ledgerDeltaDuringCount = deltaDuring,
                ledgerDeltaAfterCompleted = deltaAfter,
                referenceBalanceAtCompletedAt = refBalance,
                currentSystemBalance = currentBalance,
                projectedBalanceAfterApproval = projectedAfter,
                postSnapshotMovements = movements
            )
        }

        return StockOpnameDetail(
            opname = entity.toRecord(userNames),
            lines = lineRecords,
            isIdempotentReplay = isReplay
        )
    }

    private suspend fun loadPostedAdjustment(
        tenantId: String,
        adjustmentId: String,
        allowCostView: Boolean
    ): StockOpnamePostedAdjustment? {
        val adj = stockDao.getStockAdjustment(tenantId, adjustmentId) ?: return null
        val ledger = stockDao.getLedger(tenantId, adj.ledgerId) ?: return null
        val batch = if (adj.adjustmentDirection == StockAdjustmentDirection.IN.name) {
            stockDao.getInventoryBatchByStockAdjustment(tenantId, adj.id)?.toDomain()
        } else {
            null
        }
        val allocations = if (adj.adjustmentDirection == StockAdjustmentDirection.OUT.name) {
            stockDao.getStockBatchAllocationsByLedger(tenantId, adj.ledgerId).map { it.toDomain(allowCostView) }
        } else {
            emptyList()
        }
        val totalCost = if (!allowCostView) {
            null
        } else if (adj.adjustmentDirection == StockAdjustmentDirection.IN.name) {
            adj.acquisitionCostTotal
        } else {
            allocations.fold(BigInteger.ZERO) { acc, a ->
                acc.add(BigInteger.valueOf(a.allocatedCostTotal ?: 0L))
            }.longValueExact()
        }
        return StockOpnamePostedAdjustment(
            lineId = "",
            inventoryItemId = InventoryItemId(adj.inventoryItemId),
            adjustment = adj.toDomain(),
            ledger = ledger.toDomain(),
            createdBatch = batch,
            allocations = allocations,
            totalAllocatedCostIdr = totalCost
        )
    }

    private suspend fun loadOpnameCheckingTenant(
        tenantId: String,
        stockOpnameId: String
    ): DomainResult<StockOpnameEntity> {
        val cleanId = stockOpnameId.trim()
        val found = opnameDao.getOpname(tenantId, cleanId)
        if (found != null) return DomainResult.Success(found)
        val any = opnameDao.getOpnameByIdAnyTenant(cleanId)
        return if (any != null && any.tenantId != tenantId) {
            DomainResult.Failure(
                code = ErrorCode.TENANT_MISMATCH,
                safeMessage = "Data stock opname tidak termasuk dalam toko aktif.",
                retryable = false
            )
        } else {
            DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Data stock opname tidak ditemukan.",
                retryable = false
            )
        }
    }

    private suspend fun requireLivePerformActor(session: SessionContext): DomainResult<AppUserEntity> {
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
                permissionCode = StockOpnameConstants.PERMISSION_PERFORM_STOCK_OPNAME
            )
            if (override == null || override.isAllowed != 1) {
                return DomainResult.Failure(
                    code = ErrorCode.PERMISSION_DENIED,
                    safeMessage = "Pegawai belum diberi izin menjalankan stock opname oleh pemilik toko.",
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
                safeMessage = "Hanya pemilik toko (OWNER) aktif yang dapat menyetujui stock opname.",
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
                safeMessage = "Hanya pemilik toko (OWNER) aktif yang dapat menyetujui stock opname.",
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
                        reason = "STOCK_OPNAME_APPROVAL_VERIFICATION",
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

    private class InsufficientOpnameStockException(message: String) : IllegalStateException(message)

    private fun extractSummaryField(summary: String, key: String): String? =
        summary.split('|').firstOrNull { it.startsWith("$key=") }?.substringAfter("$key=")

    private fun Long.toIntChecked(): Int {
        if (this < Int.MIN_VALUE || this > Int.MAX_VALUE) {
            throw ArithmeticException("Long value out of Int range: $this")
        }
        return toInt()
    }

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

    private fun StockOpnameEntity.toRecord(userNames: Map<String, String>) = StockOpnameRecord(
        id = id,
        tenantId = TenantId(tenantId),
        startedAtEpochMillis = startedAt,
        completedAtEpochMillis = completedAt,
        status = StockOpnameStatus.valueOf(status),
        createdBy = UserId(createdBy),
        createdByName = userNames[createdBy] ?: createdBy,
        approvedBy = approvedBy?.let(::UserId),
        approvedByName = approvedBy?.let { userNames[it] ?: it },
        approvedAtEpochMillis = approvedAt,
        reason = reason
    )

    private fun StockAdjustmentEntity.toDomain() = StockAdjustmentRecord(
        id = id,
        tenantId = TenantId(tenantId),
        inventoryItemId = InventoryItemId(inventoryItemId),
        batchId = batchId,
        direction = StockAdjustmentDirection.valueOf(adjustmentDirection),
        quantity = quantity,
        reasonCategory = StockAdjustmentCategory.valueOf(reasonCategory),
        reasonDetail = reasonDetail,
        acquisitionCostTotal = acquisitionCostTotal,
        approvedBy = UserId(approvedBy),
        createdBy = UserId(createdBy),
        createdAtEpochMillis = createdAt,
        ledgerId = ledgerId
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
