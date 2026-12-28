package com.sumberbarokah.posparfumrefill.presentation.t06

import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryCategory
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryItemRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryBalanceSummary
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryCostConstants
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryLedgerEntryView
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseCorrectionFieldCode
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseCostAllocator
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseDetailResult
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseListItem
import com.sumberbarokah.posparfumrefill.domain.inventory.StockAdjustmentCategory
import com.sumberbarokah.posparfumrefill.domain.inventory.StockAdjustmentDirection
import com.sumberbarokah.posparfumrefill.domain.inventory.StockAdjustmentHistoryItem
import com.sumberbarokah.posparfumrefill.domain.inventory.SupplierSummary
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.t05.T05Banner
import java.math.BigInteger
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private val ID_LOCALE: Locale = Locale.Builder().setLanguage("id").setRegion("ID").build()

internal fun formatRupiahIdr(amount: Long): String {
    val formatter = NumberFormat.getIntegerInstance(ID_LOCALE)
    val absAmount = if (amount == Long.MIN_VALUE) Long.MAX_VALUE else kotlin.math.abs(amount)
    val prefix = if (amount < 0L) "-Rp " else "Rp "
    return prefix + formatter.format(absAmount)
}

internal fun formatSignedRupiahIdr(delta: Long): String = when {
    delta > 0L -> "+${formatRupiahIdr(delta)}"
    delta < 0L -> formatRupiahIdr(delta)
    else -> "Rp 0"
}

internal fun unitTypeShortLabel(unitType: UnitType): String = when (unitType) {
    UnitType.ML -> "ml"
    UnitType.UNIT -> "pcs"
}

internal fun formatUnitCostScaledIdr(unitCostScaled: Long, unitType: UnitType): String {
    val scale = InventoryCostConstants.COST_SCALE
    val wholeIdr = unitCostScaled / scale
    val remMicros = kotlin.math.abs(unitCostScaled % scale)
    val formatter = NumberFormat.getIntegerInstance(ID_LOCALE)
    val wholeFormatted = formatter.format(wholeIdr)
    val suffix = "/${unitTypeShortLabel(unitType)}"
    if (remMicros == 0L) return "Rp $wholeFormatted$suffix"

    // Show exact sub-Rupiah fractional digits (up to 4 digits, trimmed) using integer math only
    val fourDigits = (remMicros * 10_000L) / scale
    if (fourDigits == 0L) return "Rp $wholeFormatted$suffix"
    val padded = fourDigits.toString().padStart(4, '0').trimEnd('0')
    return "Rp $wholeFormatted,$padded$suffix"
}

internal fun formatEpochMillisId(epochMillis: Long): String {
    if (epochMillis <= 0L) return "-"
    val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm", ID_LOCALE)
    return sdf.format(Date(epochMillis))
}

internal fun stockCategoryLabel(category: StockAdjustmentCategory): String = when (category) {
    StockAdjustmentCategory.DAMAGED -> "Rusak / Pecah"
    StockAdjustmentCategory.LOST -> "Hilang"
    StockAdjustmentCategory.EXPIRED -> "Kedaluwarsa"
    StockAdjustmentCategory.RECORDING_ERROR -> "Salah Catat"
    StockAdjustmentCategory.OTHER -> "Lainnya"
}

internal fun purchaseCorrectionFieldLabel(fieldCode: PurchaseCorrectionFieldCode): String = when (fieldCode) {
    PurchaseCorrectionFieldCode.QUANTITY -> "Kuantitas"
    PurchaseCorrectionFieldCode.PURCHASE_PRICE_TOTAL -> "Harga Beli"
}

enum class StockScreenTab {
    BALANCES,
    PURCHASES,
    LEDGER,
    ADJUSTMENTS
}

enum class PurchaseInventoryTypeFilter(
    val label: String,
    val category: InventoryCategory,
    val lockedUnit: UnitType,
    val canCreateMasterItem: Boolean
) {
    BIBIT_PARFUM(
        label = "Bibit Parfum",
        category = InventoryCategory.SEED,
        lockedUnit = UnitType.ML,
        canCreateMasterItem = false
    ),
    ALCOHOL(
        label = "Alkohol",
        category = InventoryCategory.ALCOHOL,
        lockedUnit = UnitType.ML,
        canCreateMasterItem = true
    ),
    DPG(
        label = "DPG",
        category = InventoryCategory.DPG,
        lockedUnit = UnitType.ML,
        canCreateMasterItem = true
    ),
    FIXATIVE(
        label = "Fixative",
        category = InventoryCategory.FIXATIVE,
        lockedUnit = UnitType.ML,
        canCreateMasterItem = true
    ),
    OTHER(
        label = "Lainnya",
        category = InventoryCategory.OTHER,
        lockedUnit = UnitType.UNIT,
        canCreateMasterItem = true
    );

    companion object {
        fun fromCategoryOrDefault(category: InventoryCategory): PurchaseInventoryTypeFilter = when (category) {
            InventoryCategory.SEED -> BIBIT_PARFUM
            InventoryCategory.ALCOHOL -> ALCOHOL
            InventoryCategory.DPG -> DPG
            InventoryCategory.FIXATIVE -> FIXATIVE
            InventoryCategory.OTHER -> OTHER
            else -> OTHER
        }
    }
}

data class PurchaseFormLineDraft(
    val draftId: String = UUID.randomUUID().toString(),
    val inventoryTypeFilter: PurchaseInventoryTypeFilter = PurchaseInventoryTypeFilter.BIBIT_PARFUM,
    val searchQuery: String = "",
    val inventoryItemId: String? = null,
    val itemName: String = "",
    val unitType: UnitType = UnitType.ML,
    val quantityRaw: String = "",
    val purchasePriceTotalRaw: String = ""
)

data class PurchaseLinePreview(
    val draftId: String,
    val purchasePriceTotal: Long,
    val allocatedAdditionalCost: Long,
    val acquisitionCostTotal: Long,
    val unitCostScaled: Long,
    val unitType: UnitType
)

data class PurchaseFormPreview(
    val totalPurchasePrice: Long = 0L,
    val additionalCost: Long = 0L,
    val grandTotalAcquisitionCost: Long = 0L,
    val linePreviews: Map<String, PurchaseLinePreview> = emptyMap(),
    val allocationError: String? = null
)

data class PurchaseFormState(
    val idempotencyKey: String = UUID.randomUUID().toString(),
    val purchaseNumberRaw: String = "",
    val selectedSupplierId: String? = null,
    val supplierNameSnapshotRaw: String = "",
    val additionalCostRaw: String = "0",
    val notesRaw: String = "",
    val lines: List<PurchaseFormLineDraft> = listOf(PurchaseFormLineDraft()),
    val fieldErrors: Map<String, String> = emptyMap(),
    val preview: PurchaseFormPreview = PurchaseFormPreview(),
    val showConfirmation: Boolean = false
)

data class PurchaseSuccessSummary(
    val purchaseId: String,
    val purchaseNumber: String,
    val status: String,
    val lineCount: Int,
    val grandTotalAcquisitionCost: Long
)

data class CorrectionLineDraft(
    val purchaseLineId: String,
    val itemName: String,
    val unitType: UnitType,
    val originalQuantity: Int,
    val effectiveQuantity: Int,
    val consumedQuantity: Int,
    val originalPurchasePriceTotal: Long,
    val effectivePurchasePriceTotal: Long,
    val newQuantityRaw: String,
    val newPurchasePriceTotalRaw: String
)

data class PurchaseCorrectionDialogState(
    val idempotencyKey: String = UUID.randomUUID().toString(),
    val purchaseId: String,
    val purchaseNumber: String,
    val initialSupplierSnapshot: String?,
    val initialNotes: String?,
    val supplierNameSnapshotRaw: String,
    val notesRaw: String,
    val reasonRaw: String = "",
    val ownerPinRaw: String = "",
    val lineDrafts: List<CorrectionLineDraft>,
    val fieldErrors: Map<String, String> = emptyMap(),
    val consumedWarning: String? = null
)

data class StockAdjustmentFormState(
    val idempotencyKey: String = UUID.randomUUID().toString(),
    val inventoryItemId: String? = null,
    val itemName: String = "",
    val unitType: UnitType = UnitType.ML,
    val currentRemainingQuantity: Int = 0,
    val direction: StockAdjustmentDirection = StockAdjustmentDirection.OUT,
    val category: StockAdjustmentCategory = StockAdjustmentCategory.DAMAGED,
    val quantityRaw: String = "",
    val acquisitionCostTotalRaw: String = "",
    val reasonDetailRaw: String = "",
    val ownerPinRaw: String = "",
    val searchQuery: String = "",
    val showConfirmation: Boolean = false,
    val fieldErrors: Map<String, String> = emptyMap()
) {
    val parsedQuantity: Int?
        get() = quantityRaw.trim().toIntOrNull()?.takeIf { it > 0 }

    val parsedCost: Long?
        get() = acquisitionCostTotalRaw.trim().toLongOrNull()

    val projectedBalanceAfter: Int?
        get() = parsedQuantity?.let { qty ->
            when (direction) {
                StockAdjustmentDirection.IN -> currentRemainingQuantity + qty
                StockAdjustmentDirection.OUT -> currentRemainingQuantity - qty
            }
        }

    val previewInUnitCostScaled: Long?
        get() {
            if (direction != StockAdjustmentDirection.IN) return null
            val qty = parsedQuantity ?: return null
            val cost = parsedCost?.takeIf { it > 0L } ?: return null
            return (PurchaseCostAllocator.computeUnitCostScaled(cost, qty, "adjustment") as? DomainResult.Success)?.data
        }
}

data class StockAdjustmentSuccessSummary(
    val direction: StockAdjustmentDirection,
    val itemName: String,
    val unitType: UnitType,
    val quantity: Int,
    val balanceBefore: Long,
    val balanceAfter: Long,
    val totalCostIdr: Long,
    val createdBatchId: String?
)

data class AlcoholItemFormState(
    val category: InventoryCategory = InventoryCategory.ALCOHOL,
    val nameRaw: String = "",
    val fieldError: String? = null,
    val targetPurchaseLineDraftId: String? = null
) {
    val lockedUnit: UnitType
        get() = if (category == InventoryCategory.OTHER) UnitType.UNIT else UnitType.ML

    val isRecipeComponent: Boolean
        get() = category in setOf(
            InventoryCategory.ALCOHOL,
            InventoryCategory.DPG,
            InventoryCategory.FIXATIVE
        )
}

data class T06InventoryUiState(
    val session: SessionContext,
    val isLoading: Boolean = false,
    val isLoadingDetail: Boolean = false,
    val isSubmitting: Boolean = false,
    val banner: T05Banner? = null,
    val activeItems: List<InventoryItemRecord> = emptyList(),
    val suppliers: List<SupplierSummary> = emptyList(),
    val purchases: List<PurchaseListItem> = emptyList(),
    val purchaseError: String? = null,
    val selectedPurchaseDetail: PurchaseDetailResult? = null,
    val purchaseForm: PurchaseFormState? = null,
    val alcoholForm: AlcoholItemFormState? = null,
    val lastPurchaseSuccess: PurchaseSuccessSummary? = null,
    val correctionDialog: PurchaseCorrectionDialogState? = null,
    val stockTab: StockScreenTab = StockScreenTab.BALANCES,
    val balances: List<InventoryBalanceSummary> = emptyList(),
    val selectedItemFilterId: String? = null,
    val ledgerEntries: List<InventoryLedgerEntryView> = emptyList(),
    val adjustmentHistory: List<StockAdjustmentHistoryItem> = emptyList(),
    val stockError: String? = null,
    val adjustmentForm: StockAdjustmentFormState? = null,
    val lastAdjustmentSuccess: StockAdjustmentSuccessSummary? = null,
    val inventoryCatalogVersion: Int = 0
) {
    val isOwner: Boolean
        get() = session.role == UserRole.OWNER

    val hasOpenDialog: Boolean
        get() = alcoholForm != null || purchaseForm != null || correctionDialog != null

    val totalInventoryInitialValue: Long
        get() = balances.fold(BigInteger.ZERO) { acc, item ->
            acc.add(BigInteger.valueOf(item.totalInitialAcquisitionCost))
        }.longValueExact()

    val totalInventoryRemainingValue: Long
        get() = balances.fold(BigInteger.ZERO) { acc, item ->
            acc.add(BigInteger.valueOf(item.totalRemainingAcquisitionCost))
        }.longValueExact()
}

internal object T06PreviewCalculator {
    fun recalculatePurchasePreview(form: PurchaseFormState): PurchaseFormPreview {
        val addCost = form.additionalCostRaw.trim().ifEmpty { "0" }.toLongOrNull()
        if (addCost == null || addCost < 0L) {
            return PurchaseFormPreview(allocationError = "Biaya tambahan harus berupa bilangan bulat >= 0.")
        }
        val parsedLines = form.lines.map { line ->
            val price = line.purchasePriceTotalRaw.trim().toLongOrNull()
            val qty = line.quantityRaw.trim().toIntOrNull()
            Triple(line, qty, price)
        }
        if (parsedLines.isEmpty() || parsedLines.any { it.third == null || it.third!! < 0L }) {
            val totalPartial = parsedLines.sumOf { it.third?.takeIf { p -> p >= 0L } ?: 0L }
            return PurchaseFormPreview(
                totalPurchasePrice = totalPartial,
                additionalCost = addCost,
                grandTotalAcquisitionCost = totalPartial + addCost
            )
        }
        val prices = parsedLines.map { it.third!! }
        val totalPurchase = prices.fold(BigInteger.ZERO) { acc, p -> acc.add(BigInteger.valueOf(p)) }.longValueExact()
        val allocationResult = PurchaseCostAllocator.allocateAdditionalCost(addCost, prices)
        if (allocationResult is DomainResult.Failure) {
            return PurchaseFormPreview(
                totalPurchasePrice = totalPurchase,
                additionalCost = addCost,
                grandTotalAcquisitionCost = totalPurchase,
                allocationError = allocationResult.safeMessage
            )
        }
        val allocatedList = (allocationResult as DomainResult.Success).data
        val map = LinkedHashMap<String, PurchaseLinePreview>(parsedLines.size)
        parsedLines.forEachIndexed { idx, (draft, qty, price) ->
            val alloc = allocatedList[idx]
            val acq = price!! + alloc
            val unitCostScaled = if (qty != null && qty > 0) {
                (PurchaseCostAllocator.computeUnitCostScaled(acq, qty) as? DomainResult.Success)?.data ?: 0L
            } else {
                0L
            }
            map[draft.draftId] = PurchaseLinePreview(
                draftId = draft.draftId,
                purchasePriceTotal = price,
                allocatedAdditionalCost = alloc,
                acquisitionCostTotal = acq,
                unitCostScaled = unitCostScaled,
                unitType = draft.unitType
            )
        }
        return PurchaseFormPreview(
            totalPurchasePrice = totalPurchase,
            additionalCost = addCost,
            grandTotalAcquisitionCost = totalPurchase + addCost,
            linePreviews = map,
            allocationError = null
        )
    }

    fun computeConsumedWarning(drafts: List<CorrectionLineDraft>): String? {
        val offending = drafts.firstOrNull { draft ->
            val parsedQty = draft.newQuantityRaw.trim().toIntOrNull()
            parsedQty != null && parsedQty < draft.consumedQuantity
        } ?: return null
        return "Kuantitas baru ${offending.itemName} (${offending.newQuantityRaw.trim()}) lebih kecil dari stok yang sudah terpakai (${offending.consumedQuantity} ${unitTypeShortLabel(offending.unitType)}). Gunakan Penyesuaian Stok OUT untuk mengurangi stok tersisa."
    }

    fun mapDomainErrorMessage(failure: DomainResult.Failure): String = failure.safeMessage
}
