package com.sumberbarokah.posparfumrefill.data.repository

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteFullException
import androidx.room.withTransaction
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryBatchEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryLedgerEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.StockBatchAllocationEntity
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.inventory.ConsumeStockInput
import com.sumberbarokah.posparfumrefill.domain.inventory.ConsumeStockResult
import com.sumberbarokah.posparfumrefill.domain.inventory.FifoCostCalculator
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryBatchRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryCostConstants
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryLedgerRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.NormalizedConsumeStockInput
import com.sumberbarokah.posparfumrefill.domain.inventory.StockBatchAllocationRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.StockConsumptionRepository
import com.sumberbarokah.posparfumrefill.domain.inventory.canViewStockCost
import com.sumberbarokah.posparfumrefill.domain.inventory.checkStockConsumptionSession
import com.sumberbarokah.posparfumrefill.domain.inventory.validateAndNormalizeConsumeStockInput
import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.math.BigInteger
import java.util.UUID

/**
 * Implementasi Room atomik untuk konsumsi stok FIFO dan perhitungan HPP (T06 tahap 2).
 *
 * Aturan keras:
 * - Urutan FIFO deterministik: `received_at ASC, created_at ASC, id ASC` (hanya `remaining_quantity > 0`).
 * - HPP parsial dihitung dari `remaining_acquisition_cost_total * qty / remaining_quantity_before`
 *   dengan pembulatan ke bawah dalam `BigInteger` (tanpa `Float`/`Double` dan tanpa memakai `unit_cost_scaled`).
 * - Konsumsi terakhir mengambil seluruh sisa `remaining_acquisition_cost_total` agar residual tepat 0.
 * - Update batch menggunakan kondisi optimistik tenant-scoped; bila kondisi stok berubah atau insert
 *   ledger/alokasi/audit gagal, transaksi Room dibatalkan penuh (rollback).
 * - Ledger & alokasi historis bersifat append-only dan tidak pernah diubah/dihapus.
 * - Nominal HPP/alokasi biaya direduksi (`null`) pada output bila sesi tidak berhak melihat harga modal.
 */
class RoomFifoConsumptionRepository(
    private val database: PosParfumDatabase,
    private val clockProvider: ClockProvider,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) : StockConsumptionRepository {

    private class OptimisticStockConflictException : IllegalStateException(
        "Batch stock state changed concurrently during FIFO consumption"
    )

    private val writeMutex = Mutex()
    private val tenantDao get() = database.tenantCoreDao()
    private val stockDao get() = database.catalogStockCoreDao()
    private val auditDao get() = database.onboardingLicenseDao()

    override suspend fun consumeStockFifo(
        actorSession: SessionContext,
        input: ConsumeStockInput
    ): DomainResult<ConsumeStockResult> {
        val guard = checkStockConsumptionSession(actorSession, input.movementType)
        if (guard is DomainResult.Failure) return guard

        val validated = validateAndNormalizeConsumeStockInput(input)
        if (validated is DomainResult.Failure) return validated
        val normalized = (validated as DomainResult.Success).data

        val payloadHash = FifoCostCalculator.computePayloadHash(normalized)
        val ledgerIdempotencyKey = FifoCostCalculator.deriveConsumptionLedgerIdempotencyKey(normalized.idempotencyKey)
        val allowCostView = canViewStockCost(actorSession)

        return writeMutex.withLock {
            try {
                var outcome: DomainResult<ConsumeStockResult>? = null
                database.withTransaction {
                    val liveAuth = requireLiveActiveTenantAndActor(actorSession)
                    if (liveAuth is DomainResult.Failure) {
                        outcome = liveAuth
                        return@withTransaction
                    }

                    val tenantId = actorSession.tenantId.value
                    val actorUserId = actorSession.userId.value

                    // 1. Idempotency check BEFORE any batch mutation
                    val existingLedger = stockDao.getLedgerByIdempotencyKey(tenantId, ledgerIdempotencyKey)
                    if (existingLedger != null) {
                        outcome = resolveIdempotentReplay(
                            tenantId = tenantId,
                            existingLedger = existingLedger,
                            normalized = normalized,
                            expectedPayloadHash = payloadHash,
                            allowCostView = allowCostView
                        )
                        return@withTransaction
                    }

                    // 2. Validate inventory_item (exists, same tenant, active, unit match)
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
                            safeMessage = "Item inventori tidak aktif dan tidak dapat dikonsumsi.",
                            fieldErrors = mapOf("inventory_item_id" to FieldValidationCode.OUT_OF_RANGE),
                            retryable = false
                        )
                        return@withTransaction
                    }
                    val itemUnit = runCatching { UnitType.valueOf(item.unitType) }.getOrNull()
                    if (itemUnit == null || itemUnit != normalized.unitType) {
                        outcome = DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Satuan konsumsi tidak sesuai dengan satuan dasar item inventori.",
                            fieldErrors = mapOf("unit_type" to FieldValidationCode.OUT_OF_RANGE),
                            retryable = false
                        )
                        return@withTransaction
                    }

                    // 3. Load all batches for (tenant_id, inventory_item_id) in deterministic FIFO order
                    val batchEntities = stockDao.getBatchesForItemFifo(tenantId, item.id)
                    val batchRecords = batchEntities.map { it.toRecord() }
                    val planResult = FifoCostCalculator.planAllocations(
                        tenantId = actorSession.tenantId,
                        expectedItemId = InventoryItemId(item.id),
                        expectedUnitType = itemUnit,
                        requestedQuantity = normalized.quantity,
                        allItemBatches = batchRecords
                    )
                    if (planResult is DomainResult.Failure) {
                        outcome = planResult
                        return@withTransaction
                    }
                    val plan = (planResult as DomainResult.Success).data

                    // 4. Atomic append-only ledger insert, optimistic batch updates, allocations, & audit
                    val now = clockProvider.nowEpochMillis()
                    val ledgerId = idGenerator()
                    val ledgerBatchId = if (plan.slices.size == 1) plan.slices.single().batchId else null
                    val ledgerEntity = InventoryLedgerEntity(
                        id = ledgerId,
                        tenantId = tenantId,
                        inventoryItemId = item.id,
                        batchId = ledgerBatchId,
                        movementType = normalized.movementType.name,
                        quantityDelta = -normalized.quantity,
                        referenceType = normalized.referenceType,
                        referenceId = normalized.referenceId,
                        reasonCategory = normalized.reasonCategory,
                        reason = normalized.reason,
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

                    // Do NOT write cost/HPP or sensitive fields into audit_log changeSummary
                    val auditSummary = buildAuditChangeSummary(
                        inventoryItemId = item.id,
                        movementType = normalized.movementType.name,
                        consumedQuantity = normalized.quantity,
                        batchCount = allocationEntities.size,
                        payloadHash = payloadHash
                    )
                    AuditHashChain.append(
                        dao = auditDao,
                        tenantId = tenantId,
                        actorUserId = actorUserId,
                        action = InventoryCostConstants.AUDIT_ACTION_STOCK_CONSUMED,
                        objectType = InventoryCostConstants.AUDIT_OBJECT_TYPE_INVENTORY_LEDGER,
                        objectId = ledgerId,
                        reason = normalized.reason ?: normalized.movementType.name,
                        changeSummary = auditSummary,
                        occurredAt = now,
                        idGenerator = idGenerator
                    )

                    outcome = DomainResult.Success(
                        data = ConsumeStockResult(
                            ledger = ledgerEntity.toLedgerRecord(),
                            allocations = allocationEntities.map { it.toRecord(includeCost = allowCostView) },
                            totalConsumedQuantity = normalized.quantity,
                            totalCostAmountIdr = if (allowCostView) plan.totalCostAmountIdr else null,
                            isCostRedacted = !allowCostView,
                            isIdempotentReplay = false
                        ),
                        operationId = ledgerId
                    )
                }
                outcome ?: DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Konsumsi stok tidak dapat diselesaikan. Periksa status transaksi.",
                    retryable = true
                )
            } catch (_: OptimisticStockConflictException) {
                DomainResult.Failure(
                    code = ErrorCode.INSUFFICIENT_STOCK,
                    safeMessage = "Kondisi stok berubah saat transaksi diproses. Seluruh perubahan dibatalkan.",
                    retryable = true
                )
            } catch (_: SQLiteFullException) {
                DomainResult.Failure(
                    code = ErrorCode.STORAGE_FULL,
                    safeMessage = "Penyimpanan perangkat penuh. Konsumsi stok dibatalkan tanpa perubahan.",
                    retryable = true
                )
            } catch (_: SQLiteConstraintException) {
                DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Data konsumsi stok melanggar aturan integritas database. Seluruh perubahan dibatalkan.",
                    retryable = false
                )
            } catch (_: SQLiteException) {
                DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Gagal menyimpan konsumsi stok ke database lokal. Seluruh perubahan dibatalkan.",
                    retryable = true
                )
            } catch (_: ArithmeticException) {
                DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Perhitungan biaya konsumsi melebihi batas maksimum sistem.",
                    retryable = false
                )
            }
        }
    }

    private suspend fun requireLiveActiveTenantAndActor(actorSession: SessionContext): DomainResult<Unit> {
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
                safeMessage = "Status toko tidak aktif dan tidak dapat melakukan konsumsi stok.",
                retryable = false
            )
        }
        val actor = tenantDao.getUser(tenantId, actorSession.userId.value)
        if (actor == null || actor.tenantId != tenantId || actor.role != actorSession.role || actor.isActive != 1) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Akun pengguna tidak aktif atau tidak sesuai dengan sesi aktif.",
                retryable = false
            )
        }
        return DomainResult.Success(Unit)
    }

    private suspend fun resolveIdempotentReplay(
        tenantId: String,
        existingLedger: InventoryLedgerEntity,
        normalized: NormalizedConsumeStockInput,
        expectedPayloadHash: String,
        allowCostView: Boolean
    ): DomainResult<ConsumeStockResult> {
        val audits = stockDao.getAuditLogsForObject(
            tenantId = tenantId,
            objectType = InventoryCostConstants.AUDIT_OBJECT_TYPE_INVENTORY_LEDGER,
            objectId = existingLedger.id,
            action = InventoryCostConstants.AUDIT_ACTION_STOCK_CONSUMED
        )
        val storedHash = audits.lastOrNull()?.changeSummary?.let { extractPayloadHash(it) }
        val matchesCoreFields = existingLedger.inventoryItemId == normalized.inventoryItemId &&
            existingLedger.movementType == normalized.movementType.name &&
            existingLedger.quantityDelta == -normalized.quantity &&
            existingLedger.referenceType == normalized.referenceType &&
            existingLedger.referenceId == normalized.referenceId

        if (storedHash == null || storedHash != expectedPayloadHash || !matchesCoreFields) {
            return DomainResult.Failure(
                code = ErrorCode.IDEMPOTENCY_CONFLICT,
                safeMessage = "Kunci idempotensi yang sama digunakan dengan detail konsumsi stok yang berbeda.",
                retryable = false
            )
        }

        val allocations = stockDao.getStockBatchAllocationsByLedger(tenantId, existingLedger.id)
        if (allocations.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.IDEMPOTENCY_CONFLICT,
                safeMessage = "Data alokasi FIFO untuk konsumsi stok sebelumnya tidak lengkap.",
                retryable = false
            )
        }

        val totalQty = allocations.sumOf { it.quantity }
        if (totalQty != normalized.quantity) {
            return DomainResult.Failure(
                code = ErrorCode.IDEMPOTENCY_CONFLICT,
                safeMessage = "Kuantitas alokasi konsumsi stok sebelumnya tidak konsisten.",
                retryable = false
            )
        }

        val totalCostBig = allocations.fold(BigInteger.ZERO) { acc, row ->
            acc.add(BigInteger.valueOf(row.allocatedCostTotal))
        }
        val totalCostLong = totalCostBig.longValueExact()

        return DomainResult.Success(
            data = ConsumeStockResult(
                ledger = existingLedger.toLedgerRecord(),
                allocations = allocations.map { it.toRecord(includeCost = allowCostView) },
                totalConsumedQuantity = totalQty,
                totalCostAmountIdr = if (allowCostView) totalCostLong else null,
                isCostRedacted = !allowCostView,
                isIdempotentReplay = true
            ),
            operationId = existingLedger.id
        )
    }

    private fun buildAuditChangeSummary(
        inventoryItemId: String,
        movementType: String,
        consumedQuantity: Int,
        batchCount: Int,
        payloadHash: String
    ): String = listOf(
        "item_id=${sanitizeAuditValue(inventoryItemId)}",
        "movement_type=${sanitizeAuditValue(movementType)}",
        "consumed_quantity=$consumedQuantity",
        "batch_count=$batchCount",
        "payload_hash=$payloadHash"
    ).joinToString(";")

    private fun extractPayloadHash(changeSummary: String): String? =
        changeSummary.split(";")
            .firstOrNull { it.startsWith("payload_hash=") }
            ?.removePrefix("payload_hash=")
            ?.takeIf { it.length == 64 }

    private fun sanitizeAuditValue(raw: String): String =
        raw.trim().replace("|", "/").replace(";", ",").replace("\n", " ").replace("\r", " ")
}

private fun InventoryBatchEntity.toRecord(): InventoryBatchRecord = InventoryBatchRecord(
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

private fun InventoryLedgerEntity.toLedgerRecord(): InventoryLedgerRecord = InventoryLedgerRecord(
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

private fun StockBatchAllocationEntity.toRecord(includeCost: Boolean): StockBatchAllocationRecord =
    StockBatchAllocationRecord(
        id = id,
        tenantId = TenantId(tenantId),
        inventoryLedgerId = inventoryLedgerId,
        batchId = batchId,
        quantity = quantity,
        allocatedCostTotal = if (includeCost) allocatedCostTotal else null,
        createdAtEpochMillis = createdAt
    )
