package com.sumberbarokah.posparfumrefill.data.repository

import android.database.sqlite.SQLiteException
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryBatchEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryItemEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryLedgerEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PurchaseCorrectionLineEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PurchaseEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PurchaseLineEntity
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryCategory
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryItemRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryBalanceSummary
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryBatchDetailView
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryBatchRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryCostConstants
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryLedgerEntryView
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryLedgerRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryReadRepository
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseCorrectionCalculator
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseCorrectionFieldCode
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseCorrectionLineRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseCorrectionRepository
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseCorrectionStatus
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseDetailLineView
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseDetailResult
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseLineRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseListItem
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.SupplierSummary
import com.sumberbarokah.posparfumrefill.domain.inventory.checkInventoryReadOwnerSession
import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.recipe.RecipeSeedSlot
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import java.math.BigInteger

class RoomInventoryReadRepository(
    private val database: PosParfumDatabase,
    private val correctionRepository: PurchaseCorrectionRepository
) : InventoryReadRepository {

    private val tenantDao get() = database.tenantCoreDao()
    private val stockDao get() = database.catalogStockCoreDao()

    override suspend fun listSuppliers(
        actorSession: SessionContext
    ): DomainResult<List<SupplierSummary>> {
        val guard = checkInventoryReadOwnerSession(actorSession, requireManagePurchases = true)
        if (guard is DomainResult.Failure) return guard

        return safeRead {
            val liveAuth = requireLiveActiveTenantAndOwner(actorSession)
            if (liveAuth is DomainResult.Failure) return@safeRead liveAuth

            val suppliers = stockDao.getActiveSuppliers(actorSession.tenantId.value).map { entity ->
                SupplierSummary(
                    id = entity.id,
                    supplierName = entity.supplierName,
                    contact = entity.contact,
                    notes = entity.notes,
                    isActive = entity.isActive == 1
                )
            }
            DomainResult.Success(suppliers)
        }
    }

    override suspend fun listPurchases(
        actorSession: SessionContext
    ): DomainResult<List<PurchaseListItem>> {
        val guard = checkInventoryReadOwnerSession(actorSession, requireManagePurchases = true)
        if (guard is DomainResult.Failure) return guard

        return safeRead {
            val liveAuth = requireLiveActiveTenantAndOwner(actorSession)
            if (liveAuth is DomainResult.Failure) return@safeRead liveAuth

            val tenantId = actorSession.tenantId.value
            val purchases = stockDao.getPurchasesByTenant(tenantId)
            val allLines = stockDao.getPurchaseLinesByTenant(tenantId)
            val linesByPurchaseId = allLines.groupBy { it.purchaseId }
            val allItems = stockDao.getAllInventoryItemsByTenant(tenantId).associateBy { it.id }
            val allBatchesByLineId = stockDao.getAllInventoryBatchesByTenant(tenantId)
                .mapNotNull { batch -> batch.purchaseLineId?.let { lineId -> lineId to batch } }
                .toMap()
            val allCorrections = stockDao.getPurchaseCorrectionsByTenant(tenantId)
            val correctionsByPurchaseId = allCorrections.groupBy { it.purchaseId }

            val correctionLinesByPurchaseLineId = HashMap<String, MutableList<PurchaseCorrectionLineRecord>>()
            for (correction in allCorrections) {
                if (correction.status != PurchaseCorrectionStatus.APPLIED.name) continue
                val cLines = stockDao.getPurchaseCorrectionLinesByCorrection(tenantId, correction.id)
                for (cLine in cLines) {
                    val domainLine = cLine.toDomainOrNull() ?: continue
                    correctionLinesByPurchaseLineId
                        .getOrPut(domainLine.purchaseLineId) { mutableListOf() }
                        .add(domainLine)
                }
            }

            val items = purchases.map { purchaseEntity ->
                val pLines = linesByPurchaseId[purchaseEntity.id].orEmpty()
                val pCorrections = correctionsByPurchaseId[purchaseEntity.id].orEmpty()

                var effectiveSupplier = purchaseEntity.supplierNameSnapshot
                var effectiveNotes = purchaseEntity.notes
                var appliedCount = 0
                var rejectedCount = 0
                for (correction in pCorrections) {
                    when (correction.status) {
                        PurchaseCorrectionStatus.APPLIED.name -> {
                            appliedCount += 1
                            effectiveSupplier = correction.newSupplierSnapshot
                            effectiveNotes = correction.newNotes
                        }
                        PurchaseCorrectionStatus.REJECTED.name -> rejectedCount += 1
                    }
                }

                var initialPurchasePrice = BigInteger.ZERO
                var initialAcqCost = BigInteger.ZERO
                var effectivePurchasePrice = BigInteger.ZERO
                var effectiveAcqCost = BigInteger.ZERO

                for (line in pLines) {
                    initialPurchasePrice = initialPurchasePrice.add(BigInteger.valueOf(line.purchasePriceTotal))
                    initialAcqCost = initialAcqCost.add(BigInteger.valueOf(line.acquisitionCostTotal))

                    val batch = allBatchesByLineId[line.id]
                    val appliedForLine = correctionLinesByPurchaseLineId[line.id].orEmpty()
                    if (batch != null && appliedForLine.isNotEmpty()) {
                        val running = PurchaseCorrectionCalculator.reconstructLineRunningState(
                            originalLine = line.toDomain(),
                            batch = batch.toDomain(),
                            appliedPriorLines = appliedForLine
                        )
                        if (running is DomainResult.Success) {
                            effectivePurchasePrice = effectivePurchasePrice.add(
                                BigInteger.valueOf(running.data.effectivePurchasePriceTotal)
                            )
                            effectiveAcqCost = effectiveAcqCost.add(
                                BigInteger.valueOf(running.data.effectiveAcquisitionCostTotal)
                            )
                        } else {
                            effectivePurchasePrice = effectivePurchasePrice.add(BigInteger.valueOf(line.purchasePriceTotal))
                            effectiveAcqCost = effectiveAcqCost.add(BigInteger.valueOf(line.acquisitionCostTotal))
                        }
                    } else {
                        effectivePurchasePrice = effectivePurchasePrice.add(BigInteger.valueOf(line.purchasePriceTotal))
                        effectiveAcqCost = effectiveAcqCost.add(BigInteger.valueOf(line.acquisitionCostTotal))
                    }
                }

                val itemNames = pLines.map { line ->
                    allItems[line.inventoryItemId]?.itemName ?: line.inventoryItemId
                }.distinct()
                val itemSummary = when {
                    itemNames.isEmpty() -> "Tidak ada item"
                    itemNames.size <= 2 -> itemNames.joinToString(", ")
                    else -> "${itemNames[0]}, ${itemNames[1]} (+${itemNames.size - 2} item)"
                }

                PurchaseListItem(
                    purchase = purchaseEntity.toDomain(),
                    effectiveSupplierNameSnapshot = effectiveSupplier,
                    effectiveNotes = effectiveNotes,
                    lineCount = pLines.size,
                    itemSummary = itemSummary,
                    totalInitialPurchasePrice = initialPurchasePrice.longValueExact(),
                    totalInitialAcquisitionCost = initialAcqCost.longValueExact(),
                    totalEffectivePurchasePrice = effectivePurchasePrice.longValueExact(),
                    totalEffectiveAcquisitionCost = effectiveAcqCost.longValueExact(),
                    correctionCount = pCorrections.size,
                    appliedCorrectionCount = appliedCount,
                    rejectedCorrectionCount = rejectedCount
                )
            }
            DomainResult.Success(items)
        }
    }

    override suspend fun getPurchaseDetail(
        actorSession: SessionContext,
        purchaseId: String
    ): DomainResult<PurchaseDetailResult> {
        val guard = checkInventoryReadOwnerSession(actorSession, requireManagePurchases = true)
        if (guard is DomainResult.Failure) return guard

        return safeRead {
            val historyResult = correctionRepository.getPurchaseCorrectionHistory(actorSession, purchaseId)
            if (historyResult is DomainResult.Failure) return@safeRead historyResult
            val history = (historyResult as DomainResult.Success).data

            val tenantId = actorSession.tenantId.value
            val itemsById = stockDao.getAllInventoryItemsByTenant(tenantId).associateBy { it.id }

            val linesWithItemInfo = history.lines.map { snapshot ->
                val itemEntity = itemsById[snapshot.purchaseLine.inventoryItemId.value]
                val category = itemEntity?.let { InventoryCategory.fromRaw(it.inventoryCategory) }
                    ?: InventoryCategory.OTHER
                PurchaseDetailLineView(
                    snapshot = snapshot,
                    itemName = itemEntity?.itemName ?: snapshot.purchaseLine.inventoryItemId.value,
                    itemCategory = category
                )
            }

            val totalInitPrice = history.lines.fold(BigInteger.ZERO) { acc, line ->
                acc.add(BigInteger.valueOf(line.purchaseLine.purchasePriceTotal))
            }.longValueExact()
            val totalInitCost = history.lines.fold(BigInteger.ZERO) { acc, line ->
                acc.add(BigInteger.valueOf(line.purchaseLine.acquisitionCostTotal))
            }.longValueExact()
            val totalEffPrice = history.lines.fold(BigInteger.ZERO) { acc, line ->
                acc.add(BigInteger.valueOf(line.effectivePurchasePriceTotal))
            }.longValueExact()
            val totalEffCost = history.lines.fold(BigInteger.ZERO) { acc, line ->
                acc.add(BigInteger.valueOf(line.effectiveAcquisitionCostTotal))
            }.longValueExact()
            val totalCurrentRemainingValue = history.lines.fold(BigInteger.ZERO) { acc, line ->
                acc.add(BigInteger.valueOf(line.originalBatch.remainingAcquisitionCostTotal))
            }.longValueExact()

            DomainResult.Success(
                PurchaseDetailResult(
                    history = history,
                    linesWithItemInfo = linesWithItemInfo,
                    totalInitialPurchasePrice = totalInitPrice,
                    totalInitialAcquisitionCost = totalInitCost,
                    totalEffectivePurchasePrice = totalEffPrice,
                    totalEffectiveAcquisitionCost = totalEffCost,
                    totalCurrentRemainingValue = totalCurrentRemainingValue
                )
            )
        }
    }

    override suspend fun getInventoryBalances(
        actorSession: SessionContext,
        includeInactiveItems: Boolean
    ): DomainResult<List<InventoryBalanceSummary>> {
        val guard = checkInventoryReadOwnerSession(actorSession, requireManagePurchases = false)
        if (guard is DomainResult.Failure) return guard

        return safeRead {
            val liveAuth = requireLiveActiveTenantAndOwner(actorSession)
            if (liveAuth is DomainResult.Failure) return@safeRead liveAuth

            val tenantId = actorSession.tenantId.value
            val items = stockDao.getAllInventoryItemsByTenant(tenantId)
                .filter { (includeInactiveItems || it.isActive == 1) && !RecipeSeedSlot.isGenericSeedId(it.id) }
            val allBatches = stockDao.getAllInventoryBatchesByTenant(tenantId)
            val batchesByItemId = allBatches.groupBy { it.inventoryItemId }
            val purchasesById = stockDao.getPurchasesByTenant(tenantId).associateBy { it.id }
            val purchaseLineById = stockDao.getPurchaseLinesByTenant(tenantId).associateBy { it.id }

            val summaries = items.map { itemEntity ->
                val itemRecord = itemEntity.toDomain()
                val itemBatches = batchesByItemId[itemEntity.id].orEmpty()
                var totalRemainingQty = 0
                var activeBatchCount = 0
                var totalInitialCost = BigInteger.ZERO
                var totalRemainingCost = BigInteger.ZERO
                var totalConsumedQty = 0

                val detailViews = itemBatches.map { batch ->
                    if (batch.remainingQuantity > 0) {
                        activeBatchCount += 1
                    }
                    totalRemainingQty += batch.remainingQuantity
                    totalConsumedQty += (batch.initialQuantity - batch.remainingQuantity).coerceAtLeast(0)
                    totalInitialCost = totalInitialCost.add(BigInteger.valueOf(batch.acquisitionCostTotal))
                    totalRemainingCost = totalRemainingCost.add(BigInteger.valueOf(batch.remainingAcquisitionCostTotal))

                    val sourceLabel = when {
                        batch.purchaseLineId != null -> "Penerimaan Pembelian"
                        batch.sourceStockAdjustmentId != null -> "Penyesuaian Stok IN"
                        else -> "Batch Inventori"
                    }
                    InventoryBatchDetailView(
                        batch = batch.toDomain(),
                        itemName = itemRecord.itemName,
                        itemCategory = itemRecord.inventoryCategory,
                        sourceLabel = sourceLabel,
                        sourceReferenceId = batch.purchaseLineId ?: batch.sourceStockAdjustmentId
                    )
                }

                val latestSupplier = itemBatches
                    .sortedByDescending { it.receivedAt }
                    .mapNotNull { batch ->
                        batch.purchaseLineId
                            ?.let { lineId -> purchaseLineById[lineId]?.purchaseId }
                            ?.let { purchaseId -> purchasesById[purchaseId]?.supplierNameSnapshot }
                            ?.trim()
                            ?.takeIf { it.isNotEmpty() }
                    }
                    .firstOrNull()

                InventoryBalanceSummary(
                    item = itemRecord,
                    totalRemainingQuantity = totalRemainingQty,
                    activeBatchCount = activeBatchCount,
                    totalBatchCount = itemBatches.size,
                    totalInitialAcquisitionCost = totalInitialCost.longValueExact(),
                    totalRemainingAcquisitionCost = totalRemainingCost.longValueExact(),
                    totalConsumedQuantity = totalConsumedQty,
                    batches = detailViews,
                    latestSupplierName = latestSupplier
                )
            }

            DomainResult.Success(summaries)
        }
    }

    override suspend fun getInventoryLedger(
        actorSession: SessionContext,
        inventoryItemId: String?,
        limit: Int
    ): DomainResult<List<InventoryLedgerEntryView>> {
        val guard = checkInventoryReadOwnerSession(actorSession, requireManagePurchases = false)
        if (guard is DomainResult.Failure) return guard

        return safeRead {
            val liveAuth = requireLiveActiveTenantAndOwner(actorSession)
            if (liveAuth is DomainResult.Failure) return@safeRead liveAuth

            val tenantId = actorSession.tenantId.value
            val ledgers = stockDao.getRecentLedgersByTenant(
                tenantId = tenantId,
                inventoryItemId = inventoryItemId,
                limit = limit
            )
            if (ledgers.isEmpty()) {
                return@safeRead DomainResult.Success(emptyList())
            }

            val itemsById = stockDao.getAllInventoryItemsByTenant(tenantId).associateBy { it.id }
            val usersById = tenantDao.getAllUsersByTenant(tenantId).associateBy { it.id }
            val ledgerIds = ledgers.map { it.id }
            val allocationsByLedgerId = stockDao.getStockBatchAllocationsByLedgers(tenantId, ledgerIds)
                .groupBy { it.inventoryLedgerId }

            val entries = ledgers.map { ledger ->
                val item = itemsById[ledger.inventoryItemId]
                val unitType = item?.let { runCatching { UnitType.valueOf(it.unitType) }.getOrNull() }
                    ?: UnitType.ML
                val category = item?.let { InventoryCategory.fromRaw(it.inventoryCategory) }
                    ?: InventoryCategory.OTHER
                val actorName = usersById[ledger.actorUserId]?.displayName
                val allocatedSum = allocationsByLedgerId[ledger.id].orEmpty().fold(BigInteger.ZERO) { acc, alloc ->
                    acc.add(BigInteger.valueOf(alloc.allocatedCostTotal))
                }.longValueExact()

                val refLabel = when (ledger.movementType) {
                    InventoryCostConstants.MOVEMENT_TYPE_PURCHASE_IN -> "Pembelian Masuk"
                    InventoryCostConstants.MOVEMENT_TYPE_PURCHASE_CORRECTION -> "Koreksi Pembelian"
                    InventoryCostConstants.MOVEMENT_TYPE_ADJUSTMENT_IN -> "Penyesuaian Masuk (IN)"
                    InventoryCostConstants.MOVEMENT_TYPE_ADJUSTMENT_OUT -> "Penyesuaian Keluar (OUT)"
                    else -> ledger.movementType
                }

                InventoryLedgerEntryView(
                    ledger = ledger.toDomain(),
                    itemName = item?.itemName ?: ledger.inventoryItemId,
                    itemCategory = category,
                    unitType = unitType,
                    actorDisplayName = actorName,
                    referenceLabel = refLabel,
                    allocatedCostTotalIdr = allocatedSum
                )
            }

            DomainResult.Success(entries)
        }
    }

    private suspend fun requireLiveActiveTenantAndOwner(session: SessionContext): DomainResult<Unit> {
        val tenantId = session.tenantId.value
        val userId = session.userId.value
        val tenant = tenantDao.getTenantById(tenantId)
            ?: return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Toko tidak ditemukan atau tidak aktif.",
                retryable = false
            )
        if (tenant.status != TenantStatus.ACTIVE) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Toko tidak aktif. Akses inventori ditolak.",
                retryable = false
            )
        }
        val user = tenantDao.getUser(tenantId, userId)
            ?: return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Pengguna sesi tidak valid.",
                retryable = false
            )
        if (user.tenantId != tenantId || user.role != UserRole.OWNER || user.isActive != 1) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Hanya Pemilik Toko (OWNER) aktif yang dapat melihat data pembelian dan modal.",
                retryable = false
            )
        }
        return DomainResult.Success(Unit)
    }

    private inline fun <T> safeRead(block: () -> DomainResult<T>): DomainResult<T> =
        try {
            block()
        } catch (ex: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal membaca data inventori dari penyimpanan lokal.",
                retryable = true
            )
        }

    private fun InventoryItemEntity.toDomain(): InventoryItemRecord =
        InventoryItemRecord(
            id = InventoryItemId(id),
            tenantId = TenantId(tenantId),
            productId = productId?.let(::ProductId),
            itemName = itemName,
            inventoryCategory = InventoryCategory.fromRaw(inventoryCategory) ?: InventoryCategory.OTHER,
            unitType = runCatching { UnitType.valueOf(unitType) }.getOrDefault(UnitType.ML),
            isRecipeComponent = isRecipeComponent == 1,
            isActive = isActive == 1,
            createdAtEpochMillis = createdAt,
            updatedAtEpochMillis = updatedAt
        )

    private fun PurchaseEntity.toDomain(): PurchaseRecord =
        PurchaseRecord(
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

    private fun PurchaseLineEntity.toDomain(): PurchaseLineRecord =
        PurchaseLineRecord(
            id = id,
            tenantId = TenantId(tenantId),
            purchaseId = purchaseId,
            inventoryItemId = InventoryItemId(inventoryItemId),
            quantity = quantity,
            unitType = runCatching { UnitType.valueOf(unitType) }.getOrDefault(UnitType.ML),
            purchasePriceTotal = purchasePriceTotal,
            allocatedAdditionalCost = allocatedAdditionalCost,
            acquisitionCostTotal = acquisitionCostTotal,
            createdAtEpochMillis = createdAt
        )

    private fun PurchaseCorrectionLineEntity.toDomainOrNull(): PurchaseCorrectionLineRecord? {
        val field = runCatching { PurchaseCorrectionFieldCode.valueOf(fieldCode) }.getOrNull() ?: return null
        return PurchaseCorrectionLineRecord(
            id = id,
            tenantId = TenantId(tenantId),
            purchaseCorrectionId = purchaseCorrectionId,
            purchaseLineId = purchaseLineId,
            inventoryBatchId = inventoryBatchId,
            fieldCode = field,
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

    private fun InventoryBatchEntity.toDomain(): InventoryBatchRecord =
        InventoryBatchRecord(
            id = id,
            tenantId = TenantId(tenantId),
            inventoryItemId = InventoryItemId(inventoryItemId),
            purchaseLineId = purchaseLineId,
            receivedAtEpochMillis = receivedAt,
            expiryDateEpochMillis = expiryDate,
            initialQuantity = initialQuantity,
            remainingQuantity = remainingQuantity,
            unitType = runCatching { UnitType.valueOf(unitType) }.getOrDefault(UnitType.ML),
            acquisitionCostTotal = acquisitionCostTotal,
            unitCostScaled = unitCostScaled,
            remainingAcquisitionCostTotal = remainingAcquisitionCostTotal,
            createdAtEpochMillis = createdAt,
            sourceStockAdjustmentId = sourceStockAdjustmentId
        )

    private fun InventoryLedgerEntity.toDomain(): InventoryLedgerRecord =
        InventoryLedgerRecord(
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
}
