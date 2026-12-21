package com.sumberbarokah.posparfumrefill.data.repository

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteFullException
import androidx.room.withTransaction
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryBatchEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryItemEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryLedgerEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PurchaseEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PurchaseLineEntity
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryBatchRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryCostConstants
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryLedgerRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.NormalizedPurchaseInput
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseCostAllocator
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseLineRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseReceivingRepository
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.RecordPurchaseInput
import com.sumberbarokah.posparfumrefill.domain.inventory.RecordPurchaseLineResult
import com.sumberbarokah.posparfumrefill.domain.inventory.RecordPurchaseResult
import com.sumberbarokah.posparfumrefill.domain.inventory.checkPurchaseOwnerSession
import com.sumberbarokah.posparfumrefill.domain.inventory.validateAndNormalizePurchaseInput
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
import java.util.UUID

/**
 * Implementasi Room atomik untuk pencatatan pembelian dan penerimaan stok OWNER (T06 tahap 1).
 *
 * Aturan keras:
 * - Seluruh insert (`purchase`, `purchase_line`, `inventory_batch`, `inventory_ledger`, `audit_log`)
 *   berjalan dalam satu transaksi Room atomik; kegagalan satu langkah me-rollback seluruhnya.
 * - Otorisasi OWNER, status tenant ACTIVE, dan keaktifan akun diperiksa ulang dari database aktif.
 * - Batch lama dan histori ledger/pembelian tidak pernah diubah (append-only).
 * - Idempotensi ditegakkan lewat `inventory_ledger.idempotency_key` (UNIQUE per tenant)
 *   dan `payload_hash` SHA-256 yang tersimpan atomik pada `audit_log`.
 */
class RoomPurchaseReceivingRepository(
    private val database: PosParfumDatabase,
    private val clockProvider: ClockProvider,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) : PurchaseReceivingRepository {

    private val writeMutex = Mutex()
    private val tenantDao get() = database.tenantCoreDao()
    private val stockDao get() = database.catalogStockCoreDao()
    private val auditDao get() = database.onboardingLicenseDao()

    override suspend fun recordPurchase(
        actorSession: SessionContext,
        input: RecordPurchaseInput
    ): DomainResult<RecordPurchaseResult> {
        val sessionGuard = checkPurchaseOwnerSession(actorSession)
        if (sessionGuard is DomainResult.Failure) return sessionGuard

        val validated = validateAndNormalizePurchaseInput(input)
        if (validated is DomainResult.Failure) return validated
        val normalized = (validated as DomainResult.Success).data

        val payloadHash = PurchaseCostAllocator.computePayloadHash(normalized)
        val firstLineLedgerKey = PurchaseCostAllocator.deriveLineLedgerIdempotencyKey(
            normalizedOperationKey = normalized.idempotencyKey,
            lineIndex = 0
        )

        return writeMutex.withLock {
            try {
                var outcome: DomainResult<RecordPurchaseResult>? = null
                database.withTransaction {
                    val liveAuth = requireLiveActiveTenantAndOwner(actorSession)
                    if (liveAuth is DomainResult.Failure) {
                        outcome = liveAuth
                        return@withTransaction
                    }

                    val tenantId = actorSession.tenantId.value
                    val actorUserId = actorSession.userId.value

                    // 1. Idempotency check BEFORE any write or item mutation check
                    val existingFirstLedger = stockDao.getLedgerByIdempotencyKey(tenantId, firstLineLedgerKey)
                    if (existingFirstLedger != null) {
                        outcome = resolveIdempotentReplay(
                            tenantId = tenantId,
                            existingFirstLedger = existingFirstLedger,
                            expectedPayloadHash = payloadHash
                        )
                        return@withTransaction
                    }

                    // 2. Resolve deterministic or explicit purchase number and prevent collision
                    val purchaseNumber = normalized.purchaseNumber
                        ?: PurchaseCostAllocator.deriveDefaultPurchaseNumber(normalized.idempotencyKey)
                    val existingNumberPurchase = stockDao.getPurchaseByNumber(tenantId, purchaseNumber)
                    if (existingNumberPurchase != null) {
                        outcome = DomainResult.Failure(
                            code = ErrorCode.IDEMPOTENCY_CONFLICT,
                            safeMessage = "Nomor pembelian sudah digunakan oleh transaksi pembelian lain.",
                            fieldErrors = mapOf("purchase_number" to FieldValidationCode.OUT_OF_RANGE),
                            retryable = false
                        )
                        return@withTransaction
                    }

                    // 3. Validate optional supplier
                    val resolvedSupplier = resolveSupplier(tenantId, normalized)
                    if (resolvedSupplier is DomainResult.Failure) {
                        outcome = resolvedSupplier
                        return@withTransaction
                    }
                    val supplierSnapshot = (resolvedSupplier as DomainResult.Success).data

                    // 4. Validate all inventory items (exists, same tenant, active, unit match)
                    val validatedItems = resolveAndValidateInventoryItems(tenantId, normalized)
                    if (validatedItems is DomainResult.Failure) {
                        outcome = validatedItems
                        return@withTransaction
                    }
                    val itemsByIndex = (validatedItems as DomainResult.Success).data

                    // 5. Recompute proportional additional_cost allocation & unit_cost_scaled deterministically
                    val allocationResult = PurchaseCostAllocator.allocateAdditionalCost(
                        additionalCost = normalized.additionalCost,
                        linePurchasePrices = normalized.lines.map { it.purchasePriceTotal }
                    )
                    if (allocationResult is DomainResult.Failure) {
                        outcome = allocationResult
                        return@withTransaction
                    }
                    val allocatedCosts = (allocationResult as DomainResult.Success).data

                    val unitCostsScaled = ArrayList<Long>(normalized.lines.size)
                    val acquisitionTotals = ArrayList<Long>(normalized.lines.size)
                    for (index in normalized.lines.indices) {
                        val line = normalized.lines[index]
                        val acquisitionCostTotal = Math.addExact(line.purchasePriceTotal, allocatedCosts[index])
                        val unitCostResult = PurchaseCostAllocator.computeUnitCostScaled(
                            acquisitionCostTotal = acquisitionCostTotal,
                            initialQuantity = line.quantity,
                            fieldPrefix = "lines[$index]"
                        )
                        if (unitCostResult is DomainResult.Failure) {
                            outcome = unitCostResult
                            return@withTransaction
                        }
                        acquisitionTotals.add(acquisitionCostTotal)
                        unitCostsScaled.add((unitCostResult as DomainResult.Success).data)
                    }

                    // 6. All validations passed -> perform atomic append-only inserts
                    val now = clockProvider.nowEpochMillis()
                    val purchaseId = idGenerator()
                    val purchaseEntity = PurchaseEntity(
                        id = purchaseId,
                        tenantId = tenantId,
                        purchaseNumber = purchaseNumber,
                        supplierId = supplierSnapshot.supplierId,
                        supplierNameSnapshot = supplierSnapshot.supplierNameSnapshot,
                        purchaseAt = normalized.purchaseAtEpochMillis,
                        additionalCost = normalized.additionalCost,
                        notes = normalized.notes,
                        createdBy = actorUserId,
                        createdAt = now,
                        status = InventoryCostConstants.PURCHASE_STATUS_POSTED
                    )
                    stockDao.insertPurchase(purchaseEntity)

                    val lineResults = ArrayList<RecordPurchaseLineResult>(normalized.lines.size)
                    for (index in normalized.lines.indices) {
                        val lineInput = normalized.lines[index]
                        val item = itemsByIndex[index]
                        val lineId = idGenerator()
                        val batchId = idGenerator()
                        val ledgerId = idGenerator()
                        val acquisitionCostTotal = acquisitionTotals[index]
                        val allocatedAdditionalCost = allocatedCosts[index]
                        val unitCostScaled = unitCostsScaled[index]
                        val ledgerIdempotencyKey = if (index == 0) {
                            firstLineLedgerKey
                        } else {
                            PurchaseCostAllocator.deriveLineLedgerIdempotencyKey(
                                normalizedOperationKey = normalized.idempotencyKey,
                                lineIndex = index
                            )
                        }

                        val lineEntity = PurchaseLineEntity(
                            id = lineId,
                            tenantId = tenantId,
                            purchaseId = purchaseId,
                            inventoryItemId = item.id,
                            quantity = lineInput.quantity,
                            unitType = lineInput.unitType.name,
                            purchasePriceTotal = lineInput.purchasePriceTotal,
                            allocatedAdditionalCost = allocatedAdditionalCost,
                            acquisitionCostTotal = acquisitionCostTotal,
                            createdAt = now
                        )
                        stockDao.insertPurchaseLine(lineEntity)

                        val batchEntity = InventoryBatchEntity(
                            id = batchId,
                            tenantId = tenantId,
                            inventoryItemId = item.id,
                            purchaseLineId = lineId,
                            receivedAt = normalized.purchaseAtEpochMillis,
                            expiryDate = lineInput.expiryDateEpochMillis,
                            initialQuantity = lineInput.quantity,
                            remainingQuantity = lineInput.quantity,
                            unitType = lineInput.unitType.name,
                            acquisitionCostTotal = acquisitionCostTotal,
                            unitCostScaled = unitCostScaled,
                            remainingAcquisitionCostTotal = acquisitionCostTotal,
                            createdAt = now
                        )
                        stockDao.insertInventoryBatch(batchEntity)

                        val ledgerEntity = InventoryLedgerEntity(
                            id = ledgerId,
                            tenantId = tenantId,
                            inventoryItemId = item.id,
                            batchId = batchId,
                            movementType = InventoryCostConstants.MOVEMENT_TYPE_PURCHASE_IN,
                            quantityDelta = lineInput.quantity,
                            referenceType = InventoryCostConstants.REFERENCE_TYPE_PURCHASE,
                            referenceId = purchaseId,
                            reasonCategory = null,
                            reason = normalized.notes ?: "Penerimaan pembelian $purchaseNumber",
                            actorUserId = actorUserId,
                            occurredAt = normalized.purchaseAtEpochMillis,
                            idempotencyKey = ledgerIdempotencyKey
                        )
                        stockDao.insertInventoryLedger(ledgerEntity)

                        lineResults.add(
                            RecordPurchaseLineResult(
                                purchaseLine = lineEntity.toDomain(),
                                batch = batchEntity.toDomain(),
                                ledger = ledgerEntity.toDomain()
                            )
                        )
                    }

                    val changeSummary = buildAuditChangeSummary(
                        purchaseNumber = purchaseNumber,
                        lineCount = normalized.lines.size,
                        totalPurchasePrice = normalized.lines.sumOf { it.purchasePriceTotal },
                        additionalCost = normalized.additionalCost,
                        payloadHash = payloadHash
                    )
                    AuditHashChain.append(
                        dao = auditDao,
                        tenantId = tenantId,
                        actorUserId = actorUserId,
                        action = InventoryCostConstants.AUDIT_ACTION_PURCHASE_RECORDED,
                        objectType = InventoryCostConstants.AUDIT_OBJECT_TYPE_PURCHASE,
                        objectId = purchaseId,
                        reason = normalized.notes ?: "PURCHASE_RECEIVED",
                        changeSummary = changeSummary,
                        occurredAt = now,
                        idGenerator = idGenerator
                    )

                    outcome = DomainResult.Success(
                        data = RecordPurchaseResult(
                            purchase = purchaseEntity.toDomain(),
                            lines = lineResults,
                            isIdempotentReplay = false
                        ),
                        operationId = purchaseId
                    )
                }
                outcome ?: DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Pembelian tidak dapat disimpan. Coba periksa kembali status transaksi.",
                    retryable = true
                )
            } catch (_: SQLiteFullException) {
                DomainResult.Failure(
                    code = ErrorCode.STORAGE_FULL,
                    safeMessage = "Penyimpanan perangkat penuh. Pembelian dibatalkan tanpa perubahan stok.",
                    retryable = true
                )
            } catch (_: SQLiteConstraintException) {
                DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Data pembelian melanggar aturan integritas database. Seluruh perubahan dibatalkan.",
                    retryable = false
                )
            } catch (_: SQLiteException) {
                DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Gagal menyimpan pembelian ke database lokal. Seluruh perubahan dibatalkan.",
                    retryable = true
                )
            } catch (_: ArithmeticException) {
                DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Perhitungan biaya pembelian melebihi batas maksimum sistem.",
                    retryable = false
                )
            }
        }
    }

    private suspend fun requireLiveActiveTenantAndOwner(actorSession: SessionContext): DomainResult<Unit> {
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
                safeMessage = "Status toko tidak aktif dan tidak dapat mencatat pembelian baru.",
                retryable = false
            )
        }
        val actor = tenantDao.getUser(tenantId, actorSession.userId.value)
        if (actor == null || actor.tenantId != tenantId || actor.role != UserRole.OWNER || actor.isActive != 1) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Akun pemilik tidak aktif atau tidak memiliki hak mencatat pembelian.",
                retryable = false
            )
        }
        return DomainResult.Success(Unit)
    }

    private suspend fun resolveSupplier(
        tenantId: String,
        normalized: NormalizedPurchaseInput
    ): DomainResult<ResolvedSupplier> {
        val supplierId = normalized.supplierId
            ?: return DomainResult.Success(
                ResolvedSupplier(
                    supplierId = null,
                    supplierNameSnapshot = normalized.supplierNameSnapshot
                )
            )

        val supplier = stockDao.getSupplier(tenantId, supplierId)
        if (supplier == null) {
            val otherTenantSupplier = stockDao.getSupplierByIdAnyTenant(supplierId)
            return if (otherTenantSupplier != null && otherTenantSupplier.tenantId != tenantId) {
                DomainResult.Failure(
                    code = ErrorCode.TENANT_MISMATCH,
                    safeMessage = "Pemasok tidak termasuk dalam toko yang sedang aktif.",
                    fieldErrors = mapOf("supplier_id" to FieldValidationCode.OUT_OF_RANGE),
                    retryable = false
                )
            } else {
                DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Pemasok tidak ditemukan pada toko aktif.",
                    fieldErrors = mapOf("supplier_id" to FieldValidationCode.OUT_OF_RANGE),
                    retryable = false
                )
            }
        }
        if (supplier.isActive != 1) {
            return DomainResult.Failure(
                code = ErrorCode.ITEM_INACTIVE,
                safeMessage = "Pemasok sudah nonaktif dan tidak dapat dipilih untuk pembelian baru.",
                fieldErrors = mapOf("supplier_id" to FieldValidationCode.OUT_OF_RANGE),
                retryable = false
            )
        }
        return DomainResult.Success(
            ResolvedSupplier(
                supplierId = supplier.id,
                supplierNameSnapshot = normalized.supplierNameSnapshot ?: supplier.supplierName
            )
        )
    }

    private suspend fun resolveAndValidateInventoryItems(
        tenantId: String,
        normalized: NormalizedPurchaseInput
    ): DomainResult<List<InventoryItemEntity>> {
        val resolved = ArrayList<InventoryItemEntity>(normalized.lines.size)
        for (index in normalized.lines.indices) {
            val line = normalized.lines[index]
            val item = stockDao.getInventoryItem(tenantId, line.inventoryItemId)
            if (item == null) {
                val otherTenantItem = stockDao.getInventoryItemByIdAnyTenant(line.inventoryItemId)
                return if (otherTenantItem != null && otherTenantItem.tenantId != tenantId) {
                    DomainResult.Failure(
                        code = ErrorCode.TENANT_MISMATCH,
                        safeMessage = "Item inventori tidak termasuk dalam toko yang sedang aktif.",
                        fieldErrors = mapOf("lines[$index].inventory_item_id" to FieldValidationCode.OUT_OF_RANGE),
                        retryable = false
                    )
                } else {
                    DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Item inventori tidak ditemukan pada toko aktif.",
                        fieldErrors = mapOf("lines[$index].inventory_item_id" to FieldValidationCode.OUT_OF_RANGE),
                        retryable = false
                    )
                }
            }
            if (item.isActive != 1) {
                return DomainResult.Failure(
                    code = ErrorCode.ITEM_INACTIVE,
                    safeMessage = "Item inventori tidak aktif dan tidak dapat diterima pada pembelian baru.",
                    fieldErrors = mapOf("lines[$index].inventory_item_id" to FieldValidationCode.OUT_OF_RANGE),
                    retryable = false
                )
            }
            val expectedUnit = runCatching { UnitType.valueOf(item.unitType) }.getOrNull()
            if (expectedUnit == null || expectedUnit != line.unitType) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Satuan pembelian tidak sesuai dengan satuan dasar item inventori.",
                    fieldErrors = mapOf("lines[$index].unit_type" to FieldValidationCode.OUT_OF_RANGE),
                    retryable = false
                )
            }
            resolved.add(item)
        }
        return DomainResult.Success(resolved)
    }

    private suspend fun resolveIdempotentReplay(
        tenantId: String,
        existingFirstLedger: InventoryLedgerEntity,
        expectedPayloadHash: String
    ): DomainResult<RecordPurchaseResult> {
        if (existingFirstLedger.referenceType != InventoryCostConstants.REFERENCE_TYPE_PURCHASE) {
            return DomainResult.Failure(
                code = ErrorCode.IDEMPOTENCY_CONFLICT,
                safeMessage = "Kunci idempotensi sudah digunakan oleh operasi lain.",
                retryable = false
            )
        }

        val purchaseId = existingFirstLedger.referenceId
        val auditEntries = stockDao.getAuditLogsForObject(
            tenantId = tenantId,
            objectType = InventoryCostConstants.AUDIT_OBJECT_TYPE_PURCHASE,
            objectId = purchaseId,
            action = InventoryCostConstants.AUDIT_ACTION_PURCHASE_RECORDED
        )
        val storedPayloadHash = auditEntries.lastOrNull()?.changeSummary?.let { extractPayloadHash(it) }
        if (storedPayloadHash == null || storedPayloadHash != expectedPayloadHash) {
            return DomainResult.Failure(
                code = ErrorCode.IDEMPOTENCY_CONFLICT,
                safeMessage = "Kunci idempotensi yang sama digunakan dengan isi pembelian berbeda.",
                retryable = false
            )
        }

        val purchase = stockDao.getPurchase(tenantId, purchaseId)
            ?: return DomainResult.Failure(
                code = ErrorCode.IDEMPOTENCY_CONFLICT,
                safeMessage = "Histori pembelian untuk kunci idempotensi ini tidak konsisten.",
                retryable = false
            )
        val lines = stockDao.getPurchaseLines(tenantId, purchaseId)
        val batchesByLineId = stockDao.getInventoryBatchesByPurchase(tenantId, purchaseId)
            .associateBy { it.purchaseLineId }
        val ledgersByBatchId = stockDao.getInventoryLedgersByReference(
            tenantId = tenantId,
            referenceType = InventoryCostConstants.REFERENCE_TYPE_PURCHASE,
            referenceId = purchaseId
        ).associateBy { it.batchId }

        val lineResults = lines.map { line ->
            val batch = batchesByLineId[line.id]
                ?: return DomainResult.Failure(
                    code = ErrorCode.IDEMPOTENCY_CONFLICT,
                    safeMessage = "Data batch untuk pembelian sebelumnya tidak lengkap.",
                    retryable = false
                )
            val ledger = ledgersByBatchId[batch.id]
                ?: return DomainResult.Failure(
                    code = ErrorCode.IDEMPOTENCY_CONFLICT,
                    safeMessage = "Data ledger untuk pembelian sebelumnya tidak lengkap.",
                    retryable = false
                )
            RecordPurchaseLineResult(
                purchaseLine = line.toDomain(),
                batch = batch.toDomain(),
                ledger = ledger.toDomain()
            )
        }

        return DomainResult.Success(
            data = RecordPurchaseResult(
                purchase = purchase.toDomain(),
                lines = lineResults,
                isIdempotentReplay = true
            ),
            operationId = purchase.id
        )
    }

    private fun buildAuditChangeSummary(
        purchaseNumber: String,
        lineCount: Int,
        totalPurchasePrice: Long,
        additionalCost: Long,
        payloadHash: String
    ): String = listOf(
        "purchase_number=${sanitizeAuditValue(purchaseNumber)}",
        "status=${InventoryCostConstants.PURCHASE_STATUS_POSTED}",
        "line_count=$lineCount",
        "total_purchase_price=$totalPurchasePrice",
        "additional_cost=$additionalCost",
        "payload_hash=$payloadHash"
    ).joinToString(";")

    private fun extractPayloadHash(changeSummary: String): String? =
        changeSummary.split(";")
            .firstOrNull { it.startsWith("payload_hash=") }
            ?.removePrefix("payload_hash=")
            ?.takeIf { it.length == 64 }

    private fun sanitizeAuditValue(raw: String): String =
        raw.trim().replace("|", "/").replace(";", ",").replace("\n", " ").replace("\r", " ")

    private data class ResolvedSupplier(
        val supplierId: String?,
        val supplierNameSnapshot: String?
    )
}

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
