package com.sumberbarokah.posparfumrefill.data.repository

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteFullException
import androidx.room.withTransaction
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryBatchEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryLedgerEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PurchaseCorrectionEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PurchaseCorrectionLineEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PurchaseEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PurchaseLineEntity
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.LockoutPolicy
import com.sumberbarokah.posparfumrefill.domain.auth.PinHasher
import com.sumberbarokah.posparfumrefill.domain.inventory.ComputedPurchaseCorrectionLine
import com.sumberbarokah.posparfumrefill.domain.inventory.CorrectPurchaseInput
import com.sumberbarokah.posparfumrefill.domain.inventory.CorrectPurchaseResult
import com.sumberbarokah.posparfumrefill.domain.inventory.CorrectionComputationOutcome
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryBatchRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryCostConstants
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryLedgerRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.NormalizedCorrectPurchaseInput
import com.sumberbarokah.posparfumrefill.domain.inventory.NormalizedCorrectPurchaseLineInput
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseCorrectionCalculator
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseCorrectionFieldCode
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseCorrectionHistoryItem
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseCorrectionHistoryLineView
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseCorrectionHistoryResult
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseCorrectionLineRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseCorrectionLineResult
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseCorrectionRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseCorrectionRepository
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseCorrectionStatus
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseLineRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseLineRunningState
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseLineSnapshotView
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.checkPurchaseOwnerSession
import com.sumberbarokah.posparfumrefill.domain.inventory.validateAndNormalizePurchaseCorrectionInput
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
 * Implementasi Room atomik untuk koreksi nota pembelian append-only (T06 Purchase Correction Core).
 *
 * Aturan keras:
 * - Tidak pernah mengubah atau menghapus `purchase`, `purchase_line`, `inventory_ledger` historis,
 *   `stock_batch_allocation`, maupun snapshot biaya awal `inventory_batch.acquisition_cost_total` / `unit_cost_scaled`.
 * - Wajib autentikasi OWNER aktif (PIN + lockout enforcement) sebelum membaca/memproses koreksi.
 * - Koreksi yang diterima (`APPLIED`) menyimpan `purchase_correction`, `purchase_correction_line`,
 *   ledger append-only `PURCHASE_CORRECTION` (saat `quantity_delta != 0`), update optimistik
 *   `remaining_quantity` dan `remaining_acquisition_cost_total` pada `inventory_batch`, serta `audit_log` atomik.
 * - Koreksi yang ditolak aturan bisnis (`REJECTED`, mis. kuantitas < terpakai atau ubah identitas item)
 *   menyimpan histori header `status = REJECTED` dan alasan + audit log tanpa mutasi stok, biaya, atau ledger.
 * - Kegagalan teknis/integritas di tengah transaksi membatalkan seluruh perubahan (rollback penuh).
 */
class RoomPurchaseCorrectionRepository(
    private val database: PosParfumDatabase,
    private val pinHasher: PinHasher,
    private val clockProvider: ClockProvider,
    private val lockoutPolicy: LockoutPolicy = LockoutPolicy(),
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) : PurchaseCorrectionRepository {

    private class OptimisticBatchConflictException : IllegalStateException(
        "Batch state changed concurrently during purchase correction"
    )

    private data class PendingLineWrite(
        val input: NormalizedCorrectPurchaseLineInput,
        val originalLine: PurchaseLineEntity,
        val computed: ComputedPurchaseCorrectionLine
    )

    private data class BatchMutationPlan(
        val initialBatch: InventoryBatchEntity,
        var finalRemainingQuantity: Int,
        var finalRemainingAcquisitionCostTotal: Long
    )

    private val writeMutex = Mutex()
    private val tenantDao get() = database.tenantCoreDao()
    private val stockDao get() = database.catalogStockCoreDao()
    private val auditDao get() = database.onboardingLicenseDao()

    override suspend fun correctPurchase(
        actorSession: SessionContext,
        input: CorrectPurchaseInput
    ): DomainResult<CorrectPurchaseResult> {
        val sessionGuard = checkPurchaseOwnerSession(actorSession)
        if (sessionGuard is DomainResult.Failure) return sessionGuard

        val validated = validateAndNormalizePurchaseCorrectionInput(input)
        if (validated is DomainResult.Failure) return validated
        val normalized = (validated as DomainResult.Success).data

        val ownerPinCopy = input.ownerPinCharsCopy()
        return try {
            val pinFormat = pinHasher.validatePinFormat(ownerPinCopy)
            if (pinFormat is DomainResult.Failure) return pinFormat

            val tenantId = actorSession.tenantId.value
            val actorUserId = actorSession.userId.value

            val tenant = tenantDao.getTenantById(tenantId)
            if (tenant == null || tenant.status != TenantStatus.ACTIVE) {
                return DomainResult.Failure(
                    code = ErrorCode.PERMISSION_DENIED,
                    safeMessage = "Toko tidak aktif. Koreksi pembelian ditolak.",
                    retryable = false
                )
            }
            val actor = tenantDao.getUser(tenantId, actorUserId)
            if (actor == null || actor.tenantId != tenantId || actor.role != UserRole.OWNER || actor.isActive != 1) {
                return DomainResult.Failure(
                    code = ErrorCode.PERMISSION_DENIED,
                    safeMessage = "Hanya pemilik toko (OWNER) aktif yang berhak melakukan koreksi pembelian.",
                    retryable = false
                )
            }
            val ownerCred = tenantDao.getCredential(tenantId, actor.id)
                ?: return DomainResult.Failure(
                    code = ErrorCode.PERMISSION_DENIED,
                    safeMessage = "Kredensial pemilik tidak valid.",
                    retryable = false
                )

            val nowCheck = clockProvider.nowEpochMillis()
            val ownerLockedUntil = ownerCred.lockedUntil
            if (ownerLockedUntil != null && ownerLockedUntil > nowCheck) {
                return lockedOutFailure(ownerLockedUntil - nowCheck)
            }

            val verifyOwner = pinHasher.verifyPin(
                pin = ownerPinCopy,
                expectedHash = ownerCred.pinHash,
                salt = ownerCred.salt,
                kdfName = ownerCred.kdfName,
                kdfParameters = ownerCred.kdfParameters
            )
            if (verifyOwner !is DomainResult.Success || !verifyOwner.data) {
                return recordFailedOwnerAuth(tenantId, actor.id)
            }

            val idempotencyKeyHash = PurchaseCorrectionCalculator.computeIdempotencyKeyHash(normalized.idempotencyKey)
            val payloadHash = PurchaseCorrectionCalculator.computePayloadHash(normalized)
            val correctionNumber = normalized.correctionNumber
                ?: PurchaseCorrectionCalculator.deriveDefaultCorrectionNumber(normalized.idempotencyKey)

            writeMutex.withLock {
                try {
                    var outcome: DomainResult<CorrectPurchaseResult>? = null
                    database.withTransaction {
                        val liveAuth = requireLiveActiveOwner(actorSession)
                        if (liveAuth is DomainResult.Failure) {
                            outcome = liveAuth
                            return@withTransaction
                        }

                        val now = clockProvider.nowEpochMillis()
                        val latestOwnerCred = tenantDao.getCredential(tenantId, actor.id)
                        if (latestOwnerCred != null &&
                            (latestOwnerCred.failedAttempts > 0 || latestOwnerCred.lockedUntil != null)
                        ) {
                            tenantDao.updateCredential(
                                latestOwnerCred.copy(
                                    failedAttempts = 0,
                                    lockedUntil = null,
                                    updatedAt = now
                                )
                            )
                        }

                        // 1. Idempotency replay & conflict check (covers APPLIED, REJECTED, & metadata-only)
                        val replayOutcome = checkIdempotency(
                            tenantId = tenantId,
                            idempotencyKeyHash = idempotencyKeyHash,
                            payloadHash = payloadHash,
                            correctionNumber = correctionNumber
                        )
                        if (replayOutcome != null) {
                            outcome = replayOutcome
                            return@withTransaction
                        }

                        // 2. Load purchase and enforce strict tenant isolation
                        val purchase = stockDao.getPurchase(tenantId, normalized.purchaseId)
                        if (purchase == null) {
                            val otherTenantPurchase = stockDao.getPurchaseByIdAnyTenant(normalized.purchaseId)
                            outcome = if (otherTenantPurchase != null && otherTenantPurchase.tenantId != tenantId) {
                                DomainResult.Failure(
                                    code = ErrorCode.TENANT_MISMATCH,
                                    safeMessage = "Nota pembelian tidak termasuk dalam toko yang sedang aktif.",
                                    fieldErrors = mapOf("purchase_id" to FieldValidationCode.OUT_OF_RANGE),
                                    retryable = false
                                )
                            } else {
                                DomainResult.Failure(
                                    code = ErrorCode.VALIDATION_ERROR,
                                    safeMessage = "Nota pembelian tidak ditemukan pada toko aktif.",
                                    fieldErrors = mapOf("purchase_id" to FieldValidationCode.OUT_OF_RANGE),
                                    retryable = false
                                )
                            }
                            return@withTransaction
                        }

                        // 3. Reconstruct effective header snapshots across prior APPLIED corrections
                        val priorCorrections = stockDao.getPurchaseCorrectionsForPurchase(tenantId, purchase.id)
                        var currentSupplierSnapshot = purchase.supplierNameSnapshot
                        var currentNotes = purchase.notes
                        for (prior in priorCorrections) {
                            if (prior.status == PurchaseCorrectionStatus.APPLIED.name) {
                                currentSupplierSnapshot = prior.newSupplierSnapshot
                                currentNotes = prior.newNotes
                            }
                        }

                        val targetSupplierSnapshot = if (normalized.updateSupplierSnapshot) {
                            normalized.newSupplierNameSnapshot
                        } else {
                            currentSupplierSnapshot
                        }
                        val targetNotes = if (normalized.updateNotes) {
                            normalized.newNotes
                        } else {
                            currentNotes
                        }

                        // 4. Load original lines and verify all requested line IDs belong to (tenantId, purchaseId)
                        val purchaseLinesById = stockDao.getPurchaseLines(tenantId, purchase.id)
                            .associateBy { it.id }

                        for (index in normalized.lines.indices) {
                            val lineId = normalized.lines[index].purchaseLineId
                            if (!purchaseLinesById.containsKey(lineId)) {
                                outcome = DomainResult.Failure(
                                    code = ErrorCode.VALIDATION_ERROR,
                                    safeMessage = "Baris pembelian tidak ditemukan pada nota ini.",
                                    fieldErrors = mapOf("lines[$index].purchase_line_id" to FieldValidationCode.OUT_OF_RANGE),
                                    retryable = false
                                )
                                return@withTransaction
                            }
                        }

                        // 5. Reconstruct running line/batch state and evaluate all line corrections before writing
                        val runningStateByLineId = LinkedHashMap<String, PurchaseLineRunningState>()
                        val batchPlansByBatchId = LinkedHashMap<String, BatchMutationPlan>()
                        val pendingWrites = ArrayList<PendingLineWrite>(normalized.lines.size)

                        for (index in normalized.lines.indices) {
                            val lineInput = normalized.lines[index]
                            val originalLine = purchaseLinesById.getValue(lineInput.purchaseLineId)

                            var currentState = runningStateByLineId[originalLine.id]
                            if (currentState == null) {
                                val batch = stockDao.getInventoryBatchByPurchaseLine(tenantId, originalLine.id)
                                if (batch == null) {
                                    outcome = DomainResult.Failure(
                                        code = ErrorCode.DATABASE_WRITE_FAILED,
                                        safeMessage = "Batch inventori asal untuk baris pembelian tidak ditemukan.",
                                        retryable = false
                                    )
                                    return@withTransaction
                                }
                                val priorAppliedLines = stockDao
                                    .getAppliedPurchaseCorrectionLinesForPurchaseLine(tenantId, originalLine.id)
                                    .mapNotNull { it.toDomainOrNull() }
                                val stateResult = PurchaseCorrectionCalculator.reconstructLineRunningState(
                                    originalLine = originalLine.toDomain(),
                                    batch = batch.toDomain(),
                                    appliedPriorLines = priorAppliedLines
                                )
                                if (stateResult is DomainResult.Failure) {
                                    outcome = stateResult
                                    return@withTransaction
                                }
                                currentState = (stateResult as DomainResult.Success).data
                                runningStateByLineId[originalLine.id] = currentState
                                batchPlansByBatchId[batch.id] = BatchMutationPlan(
                                    initialBatch = batch,
                                    finalRemainingQuantity = batch.remainingQuantity,
                                    finalRemainingAcquisitionCostTotal = batch.remainingAcquisitionCostTotal
                                )
                            }

                            when (
                                val computedOutcome = PurchaseCorrectionCalculator.computeLineCorrection(
                                    state = currentState,
                                    lineInput = lineInput,
                                    lineIndex = index
                                )
                            ) {
                                is CorrectionComputationOutcome.BusinessRejected -> {
                                    val correctionId = idGenerator()
                                    val rejectedEntity = PurchaseCorrectionEntity(
                                        id = correctionId,
                                        tenantId = tenantId,
                                        purchaseId = purchase.id,
                                        correctionNumber = correctionNumber,
                                        reason = normalized.reason,
                                        status = PurchaseCorrectionStatus.REJECTED.name,
                                        oldSupplierSnapshot = currentSupplierSnapshot,
                                        newSupplierSnapshot = targetSupplierSnapshot,
                                        oldNotes = currentNotes,
                                        newNotes = targetNotes,
                                        createdBy = actorUserId,
                                        createdAt = now,
                                        appliedAt = null
                                    )
                                    stockDao.insertPurchaseCorrection(rejectedEntity)

                                    val rejectedSummary = buildAuditSummary(
                                        idempotencyKeyHash = idempotencyKeyHash,
                                        payloadHash = payloadHash,
                                        correctionNumber = correctionNumber,
                                        purchaseId = purchase.id,
                                        lineCount = 0,
                                        totalRemValDelta = 0L,
                                        totalCogsDelta = 0L,
                                        rejectionDetail = computedOutcome.detail
                                    )
                                    AuditHashChain.append(
                                        dao = auditDao,
                                        tenantId = tenantId,
                                        actorUserId = actorUserId,
                                        action = InventoryCostConstants.AUDIT_ACTION_PURCHASE_CORRECTION_REJECTED,
                                        objectType = InventoryCostConstants.AUDIT_OBJECT_TYPE_PURCHASE_CORRECTION,
                                        objectId = correctionId,
                                        reason = normalized.reason,
                                        changeSummary = rejectedSummary,
                                        occurredAt = now,
                                        idGenerator = idGenerator
                                    )

                                    outcome = DomainResult.Failure(
                                        code = computedOutcome.code,
                                        safeMessage = computedOutcome.safeMessage,
                                        fieldErrors = computedOutcome.fieldErrors,
                                        retryable = false,
                                        correlationId = correctionId
                                    )
                                    return@withTransaction
                                }

                                is CorrectionComputationOutcome.Applied -> {
                                    val computed = computedOutcome.computed
                                    runningStateByLineId[originalLine.id] = computed.nextState
                                    val plan = batchPlansByBatchId.getValue(computed.nextState.batchId)
                                    plan.finalRemainingQuantity = computed.nextState.remainingQuantity
                                    plan.finalRemainingAcquisitionCostTotal =
                                        computed.nextState.remainingAcquisitionCostTotal
                                    pendingWrites.add(
                                        PendingLineWrite(
                                            input = lineInput,
                                            originalLine = originalLine,
                                            computed = computed
                                        )
                                    )
                                }
                            }
                        }

                        // 6. All validations passed -> apply append-only correction header, lines, ledger, batch & audit
                        val correctionId = idGenerator()
                        val correctionEntity = PurchaseCorrectionEntity(
                            id = correctionId,
                            tenantId = tenantId,
                            purchaseId = purchase.id,
                            correctionNumber = correctionNumber,
                            reason = normalized.reason,
                            status = PurchaseCorrectionStatus.APPLIED.name,
                            oldSupplierSnapshot = currentSupplierSnapshot,
                            newSupplierSnapshot = targetSupplierSnapshot,
                            oldNotes = currentNotes,
                            newNotes = targetNotes,
                            createdBy = actorUserId,
                            createdAt = now,
                            appliedAt = now
                        )
                        stockDao.insertPurchaseCorrection(correctionEntity)

                        val lineEntities = ArrayList<PurchaseCorrectionLineEntity>(pendingWrites.size)
                        val ledgerByLineId = HashMap<String, InventoryLedgerEntity>()

                        for (lineIndex in pendingWrites.indices) {
                            val pending = pendingWrites[lineIndex]
                            val computed = pending.computed
                            val originalLine = pending.originalLine
                            val batchId = computed.nextState.batchId

                            val ledgerEntity = if (computed.quantityDelta != 0) {
                                val ledgerId = idGenerator()
                                InventoryLedgerEntity(
                                    id = ledgerId,
                                    tenantId = tenantId,
                                    inventoryItemId = originalLine.inventoryItemId,
                                    batchId = batchId,
                                    movementType = InventoryCostConstants.MOVEMENT_TYPE_PURCHASE_CORRECTION,
                                    quantityDelta = computed.quantityDelta,
                                    referenceType = InventoryCostConstants.REFERENCE_TYPE_PURCHASE_CORRECTION,
                                    referenceId = correctionId,
                                    reasonCategory = null,
                                    reason = normalized.reason,
                                    actorUserId = actorUserId,
                                    occurredAt = now,
                                    idempotencyKey = PurchaseCorrectionCalculator.deriveCorrectionLedgerIdempotencyKey(
                                        normalizedOperationKey = normalized.idempotencyKey,
                                        lineIndex = lineIndex
                                    )
                                ).also { stockDao.insertInventoryLedger(it) }
                            } else {
                                null
                            }

                            val correctionLineId = idGenerator()
                            val correctionLineEntity = PurchaseCorrectionLineEntity(
                                id = correctionLineId,
                                tenantId = tenantId,
                                purchaseCorrectionId = correctionId,
                                purchaseLineId = originalLine.id,
                                inventoryBatchId = batchId,
                                fieldCode = computed.fieldCode.name,
                                oldValue = computed.oldValue,
                                newValue = computed.newValue,
                                quantityDelta = computed.quantityDelta,
                                consumedQuantitySnapshot = computed.consumedQuantitySnapshot,
                                remainingQuantityBefore = computed.remainingQuantityBefore,
                                remainingQuantityAfter = computed.remainingQuantityAfter,
                                remainingInventoryValueDelta = computed.remainingInventoryValueDelta,
                                consumedCogsDelta = computed.consumedCogsDelta,
                                ledgerId = ledgerEntity?.id,
                                createdAt = now
                            )
                            stockDao.insertPurchaseCorrectionLine(correctionLineEntity)
                            lineEntities.add(correctionLineEntity)
                            if (ledgerEntity != null) {
                                ledgerByLineId[correctionLineId] = ledgerEntity
                            }
                        }

                        // Optimistic batch updates AFTER ledger/line inserts; any failure rolls back entire tx
                        val updatedBatchesById = HashMap<String, InventoryBatchEntity>(batchPlansByBatchId.size)
                        for ((batchId, plan) in batchPlansByBatchId) {
                            val initial = plan.initialBatch
                            if (plan.finalRemainingQuantity != initial.remainingQuantity ||
                                plan.finalRemainingAcquisitionCostTotal != initial.remainingAcquisitionCostTotal
                            ) {
                                val updatedRows = stockDao.updateInventoryBatchCorrectionOptimistic(
                                    tenantId = tenantId,
                                    batchId = batchId,
                                    expectedRemainingQuantity = initial.remainingQuantity,
                                    expectedRemainingAcquisitionCostTotal = initial.remainingAcquisitionCostTotal,
                                    newRemainingQuantity = plan.finalRemainingQuantity,
                                    newRemainingAcquisitionCostTotal = plan.finalRemainingAcquisitionCostTotal
                                )
                                if (updatedRows != 1) {
                                    throw OptimisticBatchConflictException()
                                }
                                updatedBatchesById[batchId] = stockDao.getInventoryBatch(tenantId, batchId)
                                    ?: throw OptimisticBatchConflictException()
                            } else {
                                updatedBatchesById[batchId] = initial
                            }
                        }

                        var totalRemValDeltaBig = BigInteger.ZERO
                        var totalCogsDeltaBig = BigInteger.ZERO
                        val lineResults = lineEntities.map { lineEntity ->
                            totalRemValDeltaBig = totalRemValDeltaBig.add(
                                BigInteger.valueOf(lineEntity.remainingInventoryValueDelta)
                            )
                            totalCogsDeltaBig = totalCogsDeltaBig.add(
                                BigInteger.valueOf(lineEntity.consumedCogsDelta)
                            )
                            PurchaseCorrectionLineResult(
                                line = lineEntity.toDomainOrNull()
                                    ?: throw IllegalStateException("Invalid fieldCode in newly written correction line"),
                                updatedBatch = updatedBatchesById.getValue(lineEntity.inventoryBatchId).toDomain(),
                                ledger = ledgerByLineId[lineEntity.id]?.toDomain()
                            )
                        }
                        val totalRemValDelta = totalRemValDeltaBig.longValueExact()
                        val totalCogsDelta = totalCogsDeltaBig.longValueExact()

                        val appliedSummary = buildAuditSummary(
                            idempotencyKeyHash = idempotencyKeyHash,
                            payloadHash = payloadHash,
                            correctionNumber = correctionNumber,
                            purchaseId = purchase.id,
                            lineCount = lineEntities.size,
                            totalRemValDelta = totalRemValDelta,
                            totalCogsDelta = totalCogsDelta,
                            rejectionDetail = null
                        )
                        AuditHashChain.append(
                            dao = auditDao,
                            tenantId = tenantId,
                            actorUserId = actorUserId,
                            action = InventoryCostConstants.AUDIT_ACTION_PURCHASE_CORRECTION_APPLIED,
                            objectType = InventoryCostConstants.AUDIT_OBJECT_TYPE_PURCHASE_CORRECTION,
                            objectId = correctionId,
                            reason = normalized.reason,
                            changeSummary = appliedSummary,
                            occurredAt = now,
                            idGenerator = idGenerator
                        )

                        outcome = DomainResult.Success(
                            data = CorrectPurchaseResult(
                                correction = correctionEntity.toDomain(),
                                lines = lineResults,
                                totalRemainingInventoryValueDelta = totalRemValDelta,
                                totalConsumedCogsDelta = totalCogsDelta,
                                isIdempotentReplay = false
                            ),
                            operationId = correctionId
                        )
                    }
                    outcome ?: DomainResult.Failure(
                        code = ErrorCode.DATABASE_WRITE_FAILED,
                        safeMessage = "Koreksi pembelian tidak dapat disimpan. Coba periksa kembali histori koreksi.",
                        retryable = true
                    )
                } catch (_: OptimisticBatchConflictException) {
                    DomainResult.Failure(
                        code = ErrorCode.DATABASE_WRITE_FAILED,
                        safeMessage = "Status stok batch berubah saat koreksi berlangsung. Seluruh koreksi dibatalkan.",
                        retryable = true
                    )
                } catch (_: SQLiteFullException) {
                    DomainResult.Failure(
                        code = ErrorCode.STORAGE_FULL,
                        safeMessage = "Penyimpanan perangkat penuh. Koreksi pembelian dibatalkan tanpa mutasi parsial.",
                        retryable = true
                    )
                } catch (_: SQLiteConstraintException) {
                    DomainResult.Failure(
                        code = ErrorCode.DATABASE_WRITE_FAILED,
                        safeMessage = "Koreksi melanggar aturan integritas database. Seluruh perubahan dibatalkan.",
                        retryable = false
                    )
                } catch (_: SQLiteException) {
                    DomainResult.Failure(
                        code = ErrorCode.DATABASE_WRITE_FAILED,
                        safeMessage = "Gagal menyimpan koreksi pembelian ke database lokal. Seluruh perubahan dibatalkan.",
                        retryable = true
                    )
                } catch (_: ArithmeticException) {
                    DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Perhitungan delta koreksi melebihi batas maksimum sistem.",
                        retryable = false
                    )
                }
            }
        } finally {
            ownerPinCopy.fill('\u0000')
        }
    }

    override suspend fun getPurchaseCorrectionHistory(
        actorSession: SessionContext,
        purchaseId: String
    ): DomainResult<PurchaseCorrectionHistoryResult> {
        val guard = checkPurchaseOwnerSession(actorSession)
        if (guard is DomainResult.Failure) return guard

        val normalizedPurchaseId = purchaseId.trim()
        if (normalizedPurchaseId.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "ID nota pembelian wajib diisi.",
                fieldErrors = mapOf("purchase_id" to FieldValidationCode.REQUIRED),
                retryable = false
            )
        }

        val liveAuth = requireLiveActiveOwner(actorSession)
        if (liveAuth is DomainResult.Failure) return liveAuth

        val tenantId = actorSession.tenantId.value
        val purchase = stockDao.getPurchase(tenantId, normalizedPurchaseId)
        if (purchase == null) {
            val other = stockDao.getPurchaseByIdAnyTenant(normalizedPurchaseId)
            return if (other != null && other.tenantId != tenantId) {
                DomainResult.Failure(
                    code = ErrorCode.TENANT_MISMATCH,
                    safeMessage = "Nota pembelian tidak termasuk dalam toko aktif.",
                    fieldErrors = mapOf("purchase_id" to FieldValidationCode.OUT_OF_RANGE),
                    retryable = false
                )
            } else {
                DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Nota pembelian tidak ditemukan pada toko aktif.",
                    fieldErrors = mapOf("purchase_id" to FieldValidationCode.OUT_OF_RANGE),
                    retryable = false
                )
            }
        }

        val originalLines = stockDao.getPurchaseLines(tenantId, purchase.id)
        val batchesByLineId = originalLines.associate { line ->
            val batch = stockDao.getInventoryBatchByPurchaseLine(tenantId, line.id)
                ?: return DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Batch inventori asal untuk baris pembelian tidak ditemukan.",
                    retryable = false
                )
            line.id to batch
        }

        val corrections = stockDao.getPurchaseCorrectionsForPurchase(tenantId, purchase.id)
        val actorNamesCache = HashMap<String, String?>()

        var effectiveSupplier = purchase.supplierNameSnapshot
        var effectiveNotes = purchase.notes
        val appliedLinesByPurchaseLineId = HashMap<String, MutableList<PurchaseCorrectionLineRecord>>()
        val historyItems = ArrayList<PurchaseCorrectionHistoryItem>(corrections.size)

        for (correction in corrections) {
            val correctionLines = stockDao.getPurchaseCorrectionLinesByCorrection(tenantId, correction.id)
                .mapNotNull { it.toDomainOrNull() }

            if (correction.status == PurchaseCorrectionStatus.APPLIED.name) {
                effectiveSupplier = correction.newSupplierSnapshot
                effectiveNotes = correction.newNotes
                correctionLines.forEach { lineRecord ->
                    appliedLinesByPurchaseLineId
                        .getOrPut(lineRecord.purchaseLineId) { mutableListOf() }
                        .add(lineRecord)
                }
            }

            val actorName = actorNamesCache.getOrPut(correction.createdBy) {
                tenantDao.getUser(tenantId, correction.createdBy)?.displayName
            }

            val lineViews = correctionLines.map { lineRecord ->
                val batch = batchesByLineId[lineRecord.purchaseLineId]
                    ?: stockDao.getInventoryBatch(tenantId, lineRecord.inventoryBatchId)
                val unit = batch?.let { runCatching { UnitType.valueOf(it.unitType) }.getOrNull() } ?: UnitType.ML
                PurchaseCorrectionHistoryLineView(
                    correctionLine = lineRecord,
                    inventoryItemId = InventoryItemId(batch?.inventoryItemId.orEmpty()),
                    unitType = unit,
                    currentBatchRemainingQuantity = batch?.remainingQuantity ?: lineRecord.remainingQuantityAfter,
                    currentBatchRemainingAcquisitionCostTotal = batch?.remainingAcquisitionCostTotal ?: 0L
                )
            }

            val itemRemValDelta = correctionLines.fold(BigInteger.ZERO) { acc, line ->
                acc.add(BigInteger.valueOf(line.remainingInventoryValueDelta))
            }.longValueExact()
            val itemCogsDelta = correctionLines.fold(BigInteger.ZERO) { acc, line ->
                acc.add(BigInteger.valueOf(line.consumedCogsDelta))
            }.longValueExact()

            val rejectionDetail = if (correction.status == PurchaseCorrectionStatus.REJECTED.name) {
                stockDao.getAuditLogsForObject(
                    tenantId = tenantId,
                    objectType = InventoryCostConstants.AUDIT_OBJECT_TYPE_PURCHASE_CORRECTION,
                    objectId = correction.id,
                    action = InventoryCostConstants.AUDIT_ACTION_PURCHASE_CORRECTION_REJECTED
                ).lastOrNull()?.changeSummary?.let { extractSummaryField(it, "rejection_detail") }
            } else {
                null
            }

            historyItems.add(
                PurchaseCorrectionHistoryItem(
                    correction = correction.toDomain(),
                    actorDisplayName = actorName,
                    lines = lineViews,
                    totalRemainingInventoryValueDelta = itemRemValDelta,
                    totalConsumedCogsDelta = itemCogsDelta,
                    rejectionDetail = rejectionDetail
                )
            )
        }

        val lineSnapshots = ArrayList<PurchaseLineSnapshotView>(originalLines.size)
        for (originalLine in originalLines) {
            val batch = batchesByLineId.getValue(originalLine.id)
            val appliedLines = appliedLinesByPurchaseLineId[originalLine.id].orEmpty()
            val stateResult = PurchaseCorrectionCalculator.reconstructLineRunningState(
                originalLine = originalLine.toDomain(),
                batch = batch.toDomain(),
                appliedPriorLines = appliedLines
            )
            if (stateResult is DomainResult.Failure) return stateResult
            val state = (stateResult as DomainResult.Success).data

            val totalLineRemValDelta = appliedLines.fold(BigInteger.ZERO) { acc, line ->
                acc.add(BigInteger.valueOf(line.remainingInventoryValueDelta))
            }.longValueExact()
            val totalLineCogsDelta = appliedLines.fold(BigInteger.ZERO) { acc, line ->
                acc.add(BigInteger.valueOf(line.consumedCogsDelta))
            }.longValueExact()

            lineSnapshots.add(
                PurchaseLineSnapshotView(
                    purchaseLine = originalLine.toDomain(),
                    originalBatch = batch.toDomain(),
                    effectiveQuantity = state.effectiveQuantity,
                    effectivePurchasePriceTotal = state.effectivePurchasePriceTotal,
                    effectiveAcquisitionCostTotal = state.effectiveAcquisitionCostTotal,
                    consumedQuantity = state.consumedQuantity,
                    totalRemainingInventoryValueDelta = totalLineRemValDelta,
                    totalConsumedCogsDelta = totalLineCogsDelta
                )
            )
        }

        return DomainResult.Success(
            PurchaseCorrectionHistoryResult(
                originalPurchase = purchase.toDomain(),
                effectiveSupplierNameSnapshot = effectiveSupplier,
                effectiveNotes = effectiveNotes,
                lines = lineSnapshots,
                corrections = historyItems
            )
        )
    }

    private suspend fun checkIdempotency(
        tenantId: String,
        idempotencyKeyHash: String,
        payloadHash: String,
        correctionNumber: String
    ): DomainResult<CorrectPurchaseResult>? {
        val existingAudit = stockDao.getLatestAuditLogBySummaryPrefix(
            tenantId = tenantId,
            objectType = InventoryCostConstants.AUDIT_OBJECT_TYPE_PURCHASE_CORRECTION,
            summaryPrefix = "idempotency_key_hash=$idempotencyKeyHash|%"
        )
        if (existingAudit != null) {
            val summary = existingAudit.changeSummary.orEmpty()
            val storedPayloadHash = extractSummaryField(summary, "payload_hash")
            if (storedPayloadHash != payloadHash) {
                return DomainResult.Failure(
                    code = ErrorCode.IDEMPOTENCY_CONFLICT,
                    safeMessage = "Idempotency key koreksi sudah dipakai dengan payload yang berbeda.",
                    fieldErrors = mapOf("idempotency_key" to FieldValidationCode.OUT_OF_RANGE),
                    retryable = false
                )
            }

            val existingCorrection = stockDao.getPurchaseCorrection(tenantId, existingAudit.objectId)
                ?: return DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Data idempotensi koreksi tidak lengkap.",
                    retryable = false
                )

            if (existingCorrection.status == PurchaseCorrectionStatus.REJECTED.name) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Pengajuan koreksi ini sebelumnya sudah ditolak (${existingCorrection.reason}).",
                    retryable = false,
                    correlationId = existingCorrection.id
                )
            }

            val correctionLines = stockDao.getPurchaseCorrectionLinesByCorrection(tenantId, existingCorrection.id)
            var totalRemValDelta = BigInteger.ZERO
            var totalCogsDelta = BigInteger.ZERO
            val lineResults = ArrayList<PurchaseCorrectionLineResult>(correctionLines.size)

            for (lineEntity in correctionLines) {
                val lineRecord = lineEntity.toDomainOrNull()
                    ?: return DomainResult.Failure(
                        code = ErrorCode.DATABASE_WRITE_FAILED,
                        safeMessage = "Data baris koreksi pada replay idempotensi tidak valid.",
                        retryable = false
                    )
                val batch = stockDao.getInventoryBatch(tenantId, lineEntity.inventoryBatchId)
                    ?: return DomainResult.Failure(
                        code = ErrorCode.DATABASE_WRITE_FAILED,
                        safeMessage = "Batch inventori pada replay koreksi tidak ditemukan.",
                        retryable = false
                    )
                val ledger = lineEntity.ledgerId?.let { stockDao.getLedger(tenantId, it) }
                totalRemValDelta = totalRemValDelta.add(BigInteger.valueOf(lineEntity.remainingInventoryValueDelta))
                totalCogsDelta = totalCogsDelta.add(BigInteger.valueOf(lineEntity.consumedCogsDelta))
                lineResults.add(
                    PurchaseCorrectionLineResult(
                        line = lineRecord,
                        updatedBatch = batch.toDomain(),
                        ledger = ledger?.toDomain()
                    )
                )
            }

            return DomainResult.Success(
                data = CorrectPurchaseResult(
                    correction = existingCorrection.toDomain(),
                    lines = lineResults,
                    totalRemainingInventoryValueDelta = totalRemValDelta.longValueExact(),
                    totalConsumedCogsDelta = totalCogsDelta.longValueExact(),
                    isIdempotentReplay = true
                ),
                operationId = existingCorrection.id
            )
        }

        val existingByNumber = stockDao.getPurchaseCorrectionByNumber(tenantId, correctionNumber)
        if (existingByNumber != null) {
            return DomainResult.Failure(
                code = ErrorCode.IDEMPOTENCY_CONFLICT,
                safeMessage = "Nomor koreksi sudah digunakan oleh pengajuan koreksi lain.",
                fieldErrors = mapOf("correction_number" to FieldValidationCode.OUT_OF_RANGE),
                retryable = false
            )
        }

        return null
    }

    private suspend fun requireLiveActiveOwner(actorSession: SessionContext): DomainResult<AppUserEntity> {
        val tenantId = actorSession.tenantId.value
        val tenant = tenantDao.getTenantById(tenantId)
        if (tenant == null || tenant.status != TenantStatus.ACTIVE) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Toko tidak aktif. Koreksi pembelian ditolak.",
                retryable = false
            )
        }
        val actor = tenantDao.getUser(tenantId, actorSession.userId.value)
        if (actor == null || actor.tenantId != tenantId || actor.role != UserRole.OWNER || actor.isActive != 1) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Akun pemilik tidak aktif atau tidak memiliki hak akses.",
                retryable = false
            )
        }
        return DomainResult.Success(actor)
    }

    private suspend fun recordFailedOwnerAuth(
        tenantId: String,
        ownerUserId: String
    ): DomainResult.Failure = writeMutex.withLock {
        var result: DomainResult.Failure = DomainResult.Failure(
            code = ErrorCode.PERMISSION_DENIED,
            safeMessage = "PIN pemilik tidak sesuai. Koreksi pembelian dibatalkan.",
            retryable = false
        )
        try {
            database.withTransaction {
                val now = clockProvider.nowEpochMillis()
                val latest = tenantDao.getCredential(tenantId, ownerUserId) ?: return@withTransaction
                val nextAttempts = latest.failedAttempts + 1
                val lockDur = lockoutPolicy.lockoutDurationMillis(nextAttempts)
                val nextLocked = lockDur?.let { now + it }
                tenantDao.updateCredential(
                    latest.copy(
                        failedAttempts = nextAttempts,
                        lockedUntil = nextLocked,
                        updatedAt = now
                    )
                )
                AuditHashChain.append(
                    dao = auditDao,
                    tenantId = tenantId,
                    actorUserId = ownerUserId,
                    action = if (nextLocked != null) "OWNER_REAUTH_LOCKED" else "OWNER_REAUTH_FAILED",
                    objectType = "app_user",
                    objectId = ownerUserId,
                    reason = "PURCHASE_CORRECTION_VERIFICATION",
                    changeSummary = "failed_attempts=$nextAttempts;locked=${nextLocked != null}",
                    occurredAt = now,
                    idGenerator = idGenerator
                )
                result = if (nextLocked != null) {
                    lockedOutFailure(nextLocked - now)
                } else {
                    DomainResult.Failure(
                        code = ErrorCode.PERMISSION_DENIED,
                        safeMessage = "PIN pemilik tidak sesuai. Koreksi pembelian dibatalkan.",
                        retryable = false
                    )
                }
            }
        } catch (_: SQLiteException) {
            // Pertahankan pesan gagal otorisasi yang aman.
        }
        result
    }

    private fun lockedOutFailure(remainingMillis: Long): DomainResult.Failure {
        val remainingSeconds = ((remainingMillis.coerceAtLeast(1L)) + 999L) / 1000L
        return DomainResult.Failure(
            code = ErrorCode.PERMISSION_DENIED,
            safeMessage = "Autentikasi pemilik dikunci sementara. Coba lagi dalam $remainingSeconds detik.",
            retryable = true
        )
    }

    private fun buildAuditSummary(
        idempotencyKeyHash: String,
        payloadHash: String,
        correctionNumber: String,
        purchaseId: String,
        lineCount: Int,
        totalRemValDelta: Long,
        totalCogsDelta: Long,
        rejectionDetail: String?
    ): String {
        val base = "idempotency_key_hash=$idempotencyKeyHash|payload_hash=$payloadHash|" +
            "correction_number=$correctionNumber|purchase_id=$purchaseId|" +
            "line_count=$lineCount|rem_val_delta=$totalRemValDelta|cogs_delta=$totalCogsDelta"
        return if (rejectionDetail != null) {
            "$base|rejection_detail=${rejectionDetail.replace('|', '_')}"
        } else {
            base
        }
    }

    private fun extractSummaryField(summary: String, key: String): String? =
        summary.split('|')
            .firstOrNull { it.startsWith("$key=") }
            ?.substringAfter("$key=")

    private fun PurchaseEntity.toDomain(): PurchaseRecord = PurchaseRecord(
        id = id,
        tenantId = TenantId(tenantId),
        purchaseNumber = purchaseNumber,
        supplierId = supplierId,
        supplierNameSnapshot = supplierNameSnapshot,
        purchaseAtEpochMillis = purchaseAt,
        additionalCost = additionalCost,
        notes = notes,
        createdBy = UserId(createdBy),
        createdAtEpochMillis = createdAt,
        status = status
    )

    private fun PurchaseLineEntity.toDomain(): PurchaseLineRecord = PurchaseLineRecord(
        id = id,
        tenantId = TenantId(tenantId),
        purchaseId = purchaseId,
        inventoryItemId = InventoryItemId(inventoryItemId),
        quantity = quantity,
        unitType = UnitType.valueOf(unitType),
        purchasePriceTotal = purchasePriceTotal,
        allocatedAdditionalCost = allocatedAdditionalCost,
        acquisitionCostTotal = acquisitionCostTotal,
        createdAtEpochMillis = createdAt
    )

    private fun InventoryBatchEntity.toDomain(): InventoryBatchRecord = InventoryBatchRecord(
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

    private fun InventoryLedgerEntity.toDomain(): InventoryLedgerRecord = InventoryLedgerRecord(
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

    private fun PurchaseCorrectionEntity.toDomain(): PurchaseCorrectionRecord = PurchaseCorrectionRecord(
        id = id,
        tenantId = TenantId(tenantId),
        purchaseId = purchaseId,
        correctionNumber = correctionNumber,
        reason = reason,
        status = PurchaseCorrectionStatus.valueOf(status),
        oldSupplierSnapshot = oldSupplierSnapshot,
        newSupplierSnapshot = newSupplierSnapshot,
        oldNotes = oldNotes,
        newNotes = newNotes,
        createdBy = UserId(createdBy),
        createdAtEpochMillis = createdAt,
        appliedAtEpochMillis = appliedAt
    )

    private fun PurchaseCorrectionLineEntity.toDomainOrNull(): PurchaseCorrectionLineRecord? {
        val parsedFieldCode = runCatching { PurchaseCorrectionFieldCode.valueOf(fieldCode) }.getOrNull()
            ?: return null
        return PurchaseCorrectionLineRecord(
            id = id,
            tenantId = TenantId(tenantId),
            purchaseCorrectionId = purchaseCorrectionId,
            purchaseLineId = purchaseLineId,
            inventoryBatchId = inventoryBatchId,
            fieldCode = parsedFieldCode,
            oldValue = oldValue,
            newValue = newValue,
            quantityDelta = quantityDelta,
            consumedQuantitySnapshot = consumedQuantitySnapshot,
            remainingQuantityBefore = remainingQuantityBefore,
            remainingQuantityAfter = remainingQuantityAfter,
            remainingInventoryValueDelta = remainingInventoryValueDelta,
            consumedCogsDelta = consumedCogsDelta,
            ledgerId = ledgerId,
            createdAtEpochMillis = createdAt
        )
    }
}
