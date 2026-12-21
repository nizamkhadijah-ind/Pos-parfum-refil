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
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.LockoutPolicy
import com.sumberbarokah.posparfumrefill.domain.auth.PinHasher
import com.sumberbarokah.posparfumrefill.domain.inventory.CreateStockAdjustmentInput
import com.sumberbarokah.posparfumrefill.domain.inventory.CreateStockAdjustmentResult
import com.sumberbarokah.posparfumrefill.domain.inventory.FifoCostCalculator
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryBatchRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryCostConstants
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryLedgerRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.NormalizedCreateStockAdjustmentInput
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseCostAllocator
import com.sumberbarokah.posparfumrefill.domain.inventory.StockAdjustmentCalculator
import com.sumberbarokah.posparfumrefill.domain.inventory.StockAdjustmentCategory
import com.sumberbarokah.posparfumrefill.domain.inventory.StockAdjustmentDirection
import com.sumberbarokah.posparfumrefill.domain.inventory.StockAdjustmentHistoryItem
import com.sumberbarokah.posparfumrefill.domain.inventory.StockAdjustmentHistoryResult
import com.sumberbarokah.posparfumrefill.domain.inventory.StockAdjustmentRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.StockAdjustmentRepository
import com.sumberbarokah.posparfumrefill.domain.inventory.StockBatchAllocationRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.checkStockAdjustmentOwnerSession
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
 * Implementasi Room atomik untuk T06 Stock Adjustment Core (OWNER-only + PIN).
 *
 * Aturan bisnis inti:
 * - Hanya OWNER aktif dengan izin `ADJUST_STOCK` dan verifikasi PIN pemilik (termasuk lockout policy).
 * - Penyesuaian `IN` (hanya `RECORDING_ERROR` / `OTHER`): wajib menyertakan total nilai modal Rupiah (`> 0`),
 *   membuat `inventory_batch` baru dengan `source_stock_adjustment_id` (`purchase_line_id = null`) dan
 *   `inventory_ledger (ADJUSTMENT_IN)` tanpa pernah membuat `purchase` atau `purchase_line` palsu.
 * - Penyesuaian `OUT` (`DAMAGED`, `LOST`, `EXPIRED`, `RECORDING_ERROR`, `OTHER`): mengambil stok melalui
 *   FIFO deterministik (`FifoCostCalculator`), mencatat `stock_batch_allocation` + `inventory_ledger (ADJUSTMENT_OUT)`,
 *   dan menyimpan `stock_adjustment.acquisition_cost_total = 0`.
 * - Seluruh tulis berjalan dalam satu transaksi Room atomik + `audit_log` hash chain.
 */
class RoomStockAdjustmentRepository(
    private val database: PosParfumDatabase,
    private val pinHasher: PinHasher,
    private val clockProvider: ClockProvider,
    private val lockoutPolicy: LockoutPolicy = LockoutPolicy(),
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) : StockAdjustmentRepository {

    private class OptimisticStockConflictException : IllegalStateException(
        "Batch stock state changed concurrently during stock adjustment"
    )

    private val writeMutex = Mutex()
    private val tenantDao get() = database.tenantCoreDao()
    private val stockDao get() = database.catalogStockCoreDao()
    private val auditDao get() = database.onboardingLicenseDao()

    override suspend fun createStockAdjustment(
        actorSession: SessionContext,
        input: CreateStockAdjustmentInput
    ): DomainResult<CreateStockAdjustmentResult> {
        val guard = checkStockAdjustmentOwnerSession(actorSession)
        if (guard is DomainResult.Failure) return guard

        val validated = StockAdjustmentCalculator.validateAndNormalizeCreateInput(input)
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
                    safeMessage = "Toko tidak aktif. Penyesuaian stok ditolak.",
                    retryable = false
                )
            }
            val actor = tenantDao.getUser(tenantId, actorUserId)
            if (actor == null || actor.tenantId != tenantId || actor.role != UserRole.OWNER || actor.isActive != 1) {
                return DomainResult.Failure(
                    code = ErrorCode.PERMISSION_DENIED,
                    safeMessage = "Hanya pemilik toko (OWNER) aktif yang berhak melakukan penyesuaian stok.",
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

            val idempotencyKeyHash = StockAdjustmentCalculator.computeIdempotencyKeyHash(normalized.idempotencyKey)
            val ledgerIdempotencyKey = StockAdjustmentCalculator.deriveLedgerIdempotencyKey(normalized.idempotencyKey)
            val payloadHash = StockAdjustmentCalculator.computePayloadHash(normalized)

            writeMutex.withLock {
                try {
                    var outcome: DomainResult<CreateStockAdjustmentResult>? = null
                    database.withTransaction {
                        val liveAuth = requireLiveActiveOwner(actorSession)
                        if (liveAuth is DomainResult.Failure) {
                            outcome = liveAuth
                            return@withTransaction
                        }

                        val now = clockProvider.nowEpochMillis()
                        val latestCred = tenantDao.getCredential(tenantId, actor.id)
                        if (latestCred != null &&
                            (latestCred.failedAttempts > 0 || latestCred.lockedUntil != null)
                        ) {
                            tenantDao.updateCredential(
                                latestCred.copy(
                                    failedAttempts = 0,
                                    lockedUntil = null,
                                    updatedAt = now
                                )
                            )
                        }

                        // 1. Idempotency replay / conflict check BEFORE any item or batch mutation
                        val existingLedger = stockDao.getLedgerByIdempotencyKey(tenantId, ledgerIdempotencyKey)
                        if (existingLedger != null) {
                            outcome = resolveIdempotentReplay(
                                tenantId = tenantId,
                                existingLedger = existingLedger,
                                normalized = normalized,
                                expectedPayloadHash = payloadHash
                            )
                            return@withTransaction
                        }

                        // 2. Validate inventory_item (tenant isolation, active, unit match)
                        val item = stockDao.getInventoryItem(tenantId, normalized.inventoryItemId)
                        if (item == null) {
                            val otherTenantItem = stockDao.getInventoryItemByIdAnyTenant(normalized.inventoryItemId)
                            outcome = if (otherTenantItem != null && otherTenantItem.tenantId != tenantId) {
                                DomainResult.Failure(
                                    code = ErrorCode.TENANT_MISMATCH,
                                    safeMessage = "Item inventori tidak termasuk dalam toko yang sedang aktif.",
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
                            return@withTransaction
                        }
                        if (item.isActive != 1) {
                            outcome = DomainResult.Failure(
                                code = ErrorCode.ITEM_INACTIVE,
                                safeMessage = "Item inventori tidak aktif dan tidak dapat disesuaikan.",
                                fieldErrors = mapOf("inventory_item_id" to FieldValidationCode.OUT_OF_RANGE),
                                retryable = false
                            )
                            return@withTransaction
                        }
                        val itemUnit = runCatching { UnitType.valueOf(item.unitType) }.getOrNull()
                        if (itemUnit == null || itemUnit != normalized.unitType) {
                            outcome = DomainResult.Failure(
                                code = ErrorCode.VALIDATION_ERROR,
                                safeMessage = "Satuan penyesuaian tidak sesuai dengan satuan dasar item inventori.",
                                fieldErrors = mapOf("unit_type" to FieldValidationCode.OUT_OF_RANGE),
                                retryable = false
                            )
                            return@withTransaction
                        }

                        // 3. Load current batches & compute stockBalanceBefore
                        val existingBatches = stockDao.getBatchesForItemFifo(tenantId, item.id)
                        val balanceBefore = existingBatches.fold(BigInteger.ZERO) { acc, b ->
                            acc.add(BigInteger.valueOf(b.remainingQuantity.toLong()))
                        }.longValueExact()

                        when (normalized.direction) {
                            StockAdjustmentDirection.IN -> {
                                val unitCostResult = PurchaseCostAllocator.computeUnitCostScaled(
                                    acquisitionCostTotal = normalized.acquisitionCostTotal,
                                    initialQuantity = normalized.quantity,
                                    fieldPrefix = "acquisition_cost_total"
                                )
                                if (unitCostResult is DomainResult.Failure) {
                                    outcome = unitCostResult
                                    return@withTransaction
                                }
                                val unitCostScaled = (unitCostResult as DomainResult.Success).data
                                val balanceAfter = Math.addExact(balanceBefore, normalized.quantity.toLong())

                                val adjustmentId = idGenerator()
                                val batchId = idGenerator()
                                val ledgerId = idGenerator()

                                val batchEntity = InventoryBatchEntity(
                                    id = batchId,
                                    tenantId = tenantId,
                                    inventoryItemId = item.id,
                                    purchaseLineId = null,
                                    receivedAt = normalized.occurredAtEpochMillis,
                                    expiryDate = normalized.expiryDateEpochMillis,
                                    initialQuantity = normalized.quantity,
                                    remainingQuantity = normalized.quantity,
                                    unitType = item.unitType,
                                    acquisitionCostTotal = normalized.acquisitionCostTotal,
                                    unitCostScaled = unitCostScaled,
                                    remainingAcquisitionCostTotal = normalized.acquisitionCostTotal,
                                    createdAt = now,
                                    sourceStockAdjustmentId = adjustmentId
                                )
                                stockDao.insertInventoryBatch(batchEntity)

                                val ledgerEntity = InventoryLedgerEntity(
                                    id = ledgerId,
                                    tenantId = tenantId,
                                    inventoryItemId = item.id,
                                    batchId = batchId,
                                    movementType = InventoryCostConstants.MOVEMENT_TYPE_ADJUSTMENT_IN,
                                    quantityDelta = normalized.quantity,
                                    referenceType = InventoryCostConstants.REFERENCE_TYPE_STOCK_ADJUSTMENT,
                                    referenceId = adjustmentId,
                                    reasonCategory = normalized.reasonCategory.name,
                                    reason = normalized.reasonDetail,
                                    actorUserId = actorUserId,
                                    occurredAt = normalized.occurredAtEpochMillis,
                                    idempotencyKey = ledgerIdempotencyKey
                                )
                                stockDao.insertInventoryLedger(ledgerEntity)

                                val adjustmentEntity = StockAdjustmentEntity(
                                    id = adjustmentId,
                                    tenantId = tenantId,
                                    inventoryItemId = item.id,
                                    batchId = batchId,
                                    adjustmentDirection = StockAdjustmentDirection.IN.name,
                                    quantity = normalized.quantity,
                                    reasonCategory = normalized.reasonCategory.name,
                                    reasonDetail = normalized.reasonDetail,
                                    approvedBy = actorUserId,
                                    createdBy = actorUserId,
                                    createdAt = now,
                                    ledgerId = ledgerId,
                                    acquisitionCostTotal = normalized.acquisitionCostTotal
                                )
                                stockDao.insertStockAdjustment(adjustmentEntity)

                                val auditSummary = buildAuditSummary(
                                    idempotencyKeyHash = idempotencyKeyHash,
                                    payloadHash = payloadHash,
                                    inventoryItemId = item.id,
                                    direction = StockAdjustmentDirection.IN.name,
                                    category = normalized.reasonCategory.name,
                                    quantity = normalized.quantity,
                                    costIdr = normalized.acquisitionCostTotal,
                                    balanceBefore = balanceBefore,
                                    balanceAfter = balanceAfter
                                )
                                AuditHashChain.append(
                                    dao = auditDao,
                                    tenantId = tenantId,
                                    actorUserId = actorUserId,
                                    action = InventoryCostConstants.AUDIT_ACTION_STOCK_ADJUSTMENT_RECORDED,
                                    objectType = InventoryCostConstants.AUDIT_OBJECT_TYPE_STOCK_ADJUSTMENT,
                                    objectId = adjustmentId,
                                    reason = "${normalized.reasonCategory.name}: ${normalized.reasonDetail}",
                                    changeSummary = auditSummary,
                                    occurredAt = now,
                                    idGenerator = idGenerator
                                )

                                outcome = DomainResult.Success(
                                    data = CreateStockAdjustmentResult(
                                        adjustment = adjustmentEntity.toDomain(),
                                        ledger = ledgerEntity.toDomain(),
                                        createdBatch = batchEntity.toDomain(),
                                        allocations = emptyList(),
                                        totalAllocatedCostIdr = 0L,
                                        stockBalanceBefore = balanceBefore,
                                        stockBalanceAfter = balanceAfter,
                                        isIdempotentReplay = false
                                    ),
                                    operationId = adjustmentId
                                )
                            }

                            StockAdjustmentDirection.OUT -> {
                                val planResult = FifoCostCalculator.planAllocations(
                                    tenantId = actorSession.tenantId,
                                    expectedItemId = InventoryItemId(item.id),
                                    expectedUnitType = itemUnit,
                                    requestedQuantity = normalized.quantity,
                                    allItemBatches = existingBatches.map { it.toDomain() }
                                )
                                if (planResult is DomainResult.Failure) {
                                    outcome = planResult
                                    return@withTransaction
                                }
                                val plan = (planResult as DomainResult.Success).data
                                val balanceAfter = balanceBefore - normalized.quantity.toLong()

                                val adjustmentId = idGenerator()
                                val ledgerId = idGenerator()
                                val targetBatchId = if (plan.slices.size == 1) plan.slices.single().batchId else null

                                val ledgerEntity = InventoryLedgerEntity(
                                    id = ledgerId,
                                    tenantId = tenantId,
                                    inventoryItemId = item.id,
                                    batchId = targetBatchId,
                                    movementType = InventoryCostConstants.MOVEMENT_TYPE_ADJUSTMENT_OUT,
                                    quantityDelta = -normalized.quantity,
                                    referenceType = InventoryCostConstants.REFERENCE_TYPE_STOCK_ADJUSTMENT,
                                    referenceId = adjustmentId,
                                    reasonCategory = normalized.reasonCategory.name,
                                    reason = normalized.reasonDetail,
                                    actorUserId = actorUserId,
                                    occurredAt = normalized.occurredAtEpochMillis,
                                    idempotencyKey = ledgerIdempotencyKey
                                )
                                stockDao.insertInventoryLedger(ledgerEntity)

                                val allocationEntities = ArrayList<StockBatchAllocationEntity>(plan.slices.size)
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

                                    val allocationEntity = StockBatchAllocationEntity(
                                        id = idGenerator(),
                                        tenantId = tenantId,
                                        inventoryLedgerId = ledgerId,
                                        batchId = slice.batchId,
                                        quantity = slice.allocatedQuantity,
                                        allocatedCostTotal = slice.allocatedCostTotal,
                                        createdAt = now
                                    )
                                    stockDao.insertStockBatchAllocation(allocationEntity)
                                    allocationEntities.add(allocationEntity)
                                }

                                val adjustmentEntity = StockAdjustmentEntity(
                                    id = adjustmentId,
                                    tenantId = tenantId,
                                    inventoryItemId = item.id,
                                    batchId = targetBatchId,
                                    adjustmentDirection = StockAdjustmentDirection.OUT.name,
                                    quantity = normalized.quantity,
                                    reasonCategory = normalized.reasonCategory.name,
                                    reasonDetail = normalized.reasonDetail,
                                    approvedBy = actorUserId,
                                    createdBy = actorUserId,
                                    createdAt = now,
                                    ledgerId = ledgerId,
                                    acquisitionCostTotal = 0L
                                )
                                stockDao.insertStockAdjustment(adjustmentEntity)

                                val auditSummary = buildAuditSummary(
                                    idempotencyKeyHash = idempotencyKeyHash,
                                    payloadHash = payloadHash,
                                    inventoryItemId = item.id,
                                    direction = StockAdjustmentDirection.OUT.name,
                                    category = normalized.reasonCategory.name,
                                    quantity = normalized.quantity,
                                    costIdr = plan.totalCostAmountIdr,
                                    balanceBefore = balanceBefore,
                                    balanceAfter = balanceAfter
                                )
                                AuditHashChain.append(
                                    dao = auditDao,
                                    tenantId = tenantId,
                                    actorUserId = actorUserId,
                                    action = InventoryCostConstants.AUDIT_ACTION_STOCK_ADJUSTMENT_RECORDED,
                                    objectType = InventoryCostConstants.AUDIT_OBJECT_TYPE_STOCK_ADJUSTMENT,
                                    objectId = adjustmentId,
                                    reason = "${normalized.reasonCategory.name}: ${normalized.reasonDetail}",
                                    changeSummary = auditSummary,
                                    occurredAt = now,
                                    idGenerator = idGenerator
                                )

                                outcome = DomainResult.Success(
                                    data = CreateStockAdjustmentResult(
                                        adjustment = adjustmentEntity.toDomain(),
                                        ledger = ledgerEntity.toDomain(),
                                        createdBatch = null,
                                        allocations = allocationEntities.map { it.toDomain() },
                                        totalAllocatedCostIdr = plan.totalCostAmountIdr,
                                        stockBalanceBefore = balanceBefore,
                                        stockBalanceAfter = balanceAfter,
                                        isIdempotentReplay = false
                                    ),
                                    operationId = adjustmentId
                                )
                            }
                        }
                    }
                    outcome ?: DomainResult.Failure(
                        code = ErrorCode.DATABASE_WRITE_FAILED,
                        safeMessage = "Penyesuaian stok tidak dapat disimpan. Periksa status transaksi.",
                        retryable = true
                    )
                } catch (_: OptimisticStockConflictException) {
                    DomainResult.Failure(
                        code = ErrorCode.INSUFFICIENT_STOCK,
                        safeMessage = "Kondisi stok berubah saat penyesuaian berlangsung. Seluruh perubahan dibatalkan.",
                        retryable = true
                    )
                } catch (_: SQLiteFullException) {
                    DomainResult.Failure(
                        code = ErrorCode.STORAGE_FULL,
                        safeMessage = "Penyimpanan perangkat penuh. Penyesuaian stok dibatalkan tanpa perubahan.",
                        retryable = true
                    )
                } catch (_: SQLiteConstraintException) {
                    DomainResult.Failure(
                        code = ErrorCode.DATABASE_WRITE_FAILED,
                        safeMessage = "Data penyesuaian stok melanggar aturan integritas database. Seluruh perubahan dibatalkan.",
                        retryable = false
                    )
                } catch (_: SQLiteException) {
                    DomainResult.Failure(
                        code = ErrorCode.DATABASE_WRITE_FAILED,
                        safeMessage = "Gagal menyimpan penyesuaian stok ke database lokal. Seluruh perubahan dibatalkan.",
                        retryable = true
                    )
                } catch (_: ArithmeticException) {
                    DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Perhitungan nilai atau kuantitas penyesuaian melebihi batas maksimum sistem.",
                        retryable = false
                    )
                }
            }
        } finally {
            ownerPinCopy.fill('\u0000')
        }
    }

    override suspend fun getStockAdjustmentHistory(
        actorSession: SessionContext,
        inventoryItemId: String?
    ): DomainResult<StockAdjustmentHistoryResult> {
        val guard = checkStockAdjustmentOwnerSession(actorSession)
        if (guard is DomainResult.Failure) return guard

        val cleanItemId = inventoryItemId?.trim()?.ifEmpty { null }
        val liveAuth = requireLiveActiveOwner(actorSession)
        if (liveAuth is DomainResult.Failure) return liveAuth

        val tenantId = actorSession.tenantId.value
        if (cleanItemId != null) {
            val item = stockDao.getInventoryItem(tenantId, cleanItemId)
            if (item == null) {
                val otherTenantItem = stockDao.getInventoryItemByIdAnyTenant(cleanItemId)
                return if (otherTenantItem != null && otherTenantItem.tenantId != tenantId) {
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
        }

        val entities = if (cleanItemId != null) {
            stockDao.getStockAdjustmentsByItem(tenantId, cleanItemId)
        } else {
            stockDao.getStockAdjustmentsByTenant(tenantId)
        }

        val items = entities.map { entity ->
            val ledger = stockDao.getLedger(tenantId, entity.ledgerId)
                ?: return DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Histori ledger penyesuaian stok tidak lengkap.",
                    retryable = false
                )
            val direction = StockAdjustmentDirection.valueOf(entity.adjustmentDirection)
            val createdBatch = if (direction == StockAdjustmentDirection.IN) {
                stockDao.getInventoryBatchByStockAdjustment(tenantId, entity.id)?.toDomain()
            } else {
                null
            }
            val allocations = if (direction == StockAdjustmentDirection.OUT) {
                stockDao.getStockBatchAllocationsByLedger(tenantId, entity.ledgerId).map { it.toDomain() }
            } else {
                emptyList()
            }
            val totalCost = allocations.fold(BigInteger.ZERO) { acc, a ->
                acc.add(BigInteger.valueOf(a.allocatedCostTotal ?: 0L))
            }.longValueExact()

            StockAdjustmentHistoryItem(
                adjustment = entity.toDomain(),
                ledger = ledger.toDomain(),
                createdBatch = createdBatch,
                allocations = allocations,
                totalAllocatedCostIdr = totalCost
            )
        }

        return DomainResult.Success(
            StockAdjustmentHistoryResult(
                inventoryItemId = cleanItemId?.let(::InventoryItemId),
                adjustments = items
            )
        )
    }

    private suspend fun resolveIdempotentReplay(
        tenantId: String,
        existingLedger: InventoryLedgerEntity,
        normalized: NormalizedCreateStockAdjustmentInput,
        expectedPayloadHash: String
    ): DomainResult<CreateStockAdjustmentResult> {
        if (existingLedger.referenceType != InventoryCostConstants.REFERENCE_TYPE_STOCK_ADJUSTMENT) {
            return DomainResult.Failure(
                code = ErrorCode.IDEMPOTENCY_CONFLICT,
                safeMessage = "Kunci idempotensi sudah digunakan oleh operasi inventori lain.",
                retryable = false
            )
        }

        val adjustment = stockDao.getStockAdjustmentByLedger(tenantId, existingLedger.id)
            ?: return DomainResult.Failure(
                code = ErrorCode.IDEMPOTENCY_CONFLICT,
                safeMessage = "Histori penyesuaian stok untuk kunci idempotensi ini tidak konsisten.",
                retryable = false
            )

        val audits = stockDao.getAuditLogsForObject(
            tenantId = tenantId,
            objectType = InventoryCostConstants.AUDIT_OBJECT_TYPE_STOCK_ADJUSTMENT,
            objectId = adjustment.id,
            action = InventoryCostConstants.AUDIT_ACTION_STOCK_ADJUSTMENT_RECORDED
        )
        val changeSummary = audits.lastOrNull()?.changeSummary
        val storedPayloadHash = changeSummary?.let { extractSummaryField(it, "payload_hash") }
        if (storedPayloadHash == null || storedPayloadHash != expectedPayloadHash) {
            return DomainResult.Failure(
                code = ErrorCode.IDEMPOTENCY_CONFLICT,
                safeMessage = "Kunci idempotensi yang sama digunakan dengan detail penyesuaian stok berbeda.",
                retryable = false
            )
        }

        val balanceBefore = changeSummary.let { extractSummaryField(it, "balance_before")?.toLongOrNull() } ?: 0L
        val balanceAfter = changeSummary.let { extractSummaryField(it, "balance_after")?.toLongOrNull() } ?: 0L

        val direction = StockAdjustmentDirection.valueOf(adjustment.adjustmentDirection)
        val createdBatch = if (direction == StockAdjustmentDirection.IN) {
            stockDao.getInventoryBatchByStockAdjustment(tenantId, adjustment.id)?.toDomain()
                ?: return DomainResult.Failure(
                    code = ErrorCode.IDEMPOTENCY_CONFLICT,
                    safeMessage = "Data batch hasil penyesuaian masuk sebelumnya tidak lengkap.",
                    retryable = false
                )
        } else {
            null
        }
        val allocations = if (direction == StockAdjustmentDirection.OUT) {
            val rows = stockDao.getStockBatchAllocationsByLedger(tenantId, existingLedger.id)
            if (rows.isEmpty()) {
                return DomainResult.Failure(
                    code = ErrorCode.IDEMPOTENCY_CONFLICT,
                    safeMessage = "Data alokasi FIFO penyesuaian keluar sebelumnya tidak lengkap.",
                    retryable = false
                )
            }
            rows.map { it.toDomain() }
        } else {
            emptyList()
        }
        val totalAllocatedCost = if (direction == StockAdjustmentDirection.OUT) {
            allocations.fold(BigInteger.ZERO) { acc, a ->
                acc.add(BigInteger.valueOf(a.allocatedCostTotal ?: 0L))
            }.longValueExact()
        } else {
            0L
        }

        return DomainResult.Success(
            data = CreateStockAdjustmentResult(
                adjustment = adjustment.toDomain(),
                ledger = existingLedger.toDomain(),
                createdBatch = createdBatch,
                allocations = allocations,
                totalAllocatedCostIdr = totalAllocatedCost,
                stockBalanceBefore = balanceBefore,
                stockBalanceAfter = balanceAfter,
                isIdempotentReplay = true
            ),
            operationId = adjustment.id
        )
    }

    private suspend fun requireLiveActiveOwner(actorSession: SessionContext): DomainResult<AppUserEntity> {
        val tenantId = actorSession.tenantId.value
        val tenant = tenantDao.getTenantById(tenantId)
            ?: return DomainResult.Failure(
                code = ErrorCode.SESSION_INVALID,
                safeMessage = "Data toko aktif tidak ditemukan. Silakan masuk kembali.",
                retryable = false
            )
        if (tenant.status != TenantStatus.ACTIVE) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Status toko tidak aktif dan tidak dapat menyesuaikan stok.",
                retryable = false
            )
        }
        val actor = tenantDao.getUser(tenantId, actorSession.userId.value)
        if (actor == null || actor.tenantId != tenantId || actor.role != UserRole.OWNER || actor.isActive != 1) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Akun pemilik tidak aktif atau tidak memiliki hak penyesuaian stok.",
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
            safeMessage = "PIN pemilik tidak sesuai. Penyesuaian stok dibatalkan.",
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
                    reason = "STOCK_ADJUSTMENT_VERIFICATION",
                    changeSummary = "failed_attempts=$nextAttempts;locked=${nextLocked != null}",
                    occurredAt = now,
                    idGenerator = idGenerator
                )
                result = if (nextLocked != null) {
                    lockedOutFailure(nextLocked - now)
                } else {
                    DomainResult.Failure(
                        code = ErrorCode.PERMISSION_DENIED,
                        safeMessage = "PIN pemilik tidak sesuai. Penyesuaian stok dibatalkan.",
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
        inventoryItemId: String,
        direction: String,
        category: String,
        quantity: Int,
        costIdr: Long,
        balanceBefore: Long,
        balanceAfter: Long
    ): String = listOf(
        "idempotency_key_hash=$idempotencyKeyHash",
        "payload_hash=$payloadHash",
        "item_id=${sanitizeAuditValue(inventoryItemId)}",
        "direction=$direction",
        "category=$category",
        "quantity=$quantity",
        "cost_idr=$costIdr",
        "balance_before=$balanceBefore",
        "balance_after=$balanceAfter"
    ).joinToString("|")

    private fun extractSummaryField(summary: String, key: String): String? =
        summary.split('|')
            .firstOrNull { it.startsWith("$key=") }
            ?.substringAfter("$key=")

    private fun sanitizeAuditValue(raw: String): String =
        raw.trim().replace("|", "/").replace(";", ",").replace("\n", " ").replace("\r", " ")
}

private fun StockAdjustmentEntity.toDomain(): StockAdjustmentRecord = StockAdjustmentRecord(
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

private fun StockBatchAllocationEntity.toDomain(): StockBatchAllocationRecord =
    StockBatchAllocationRecord(
        id = id,
        tenantId = TenantId(tenantId),
        inventoryLedgerId = inventoryLedgerId,
        batchId = batchId,
        quantity = quantity,
        allocatedCostTotal = allocatedCostTotal,
        createdAtEpochMillis = createdAt
    )
