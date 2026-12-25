package com.sumberbarokah.posparfumrefill.presentation.t18

import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryItemRecord
import com.sumberbarokah.posparfumrefill.domain.catalog.ListInventoryItemsUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.ApproveNonSaleStockOutUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.ListNonSaleStockOutsUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.NonSaleStockOutCategory
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.NonSaleStockOutRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.NonSaleStockOutStatus
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.RecordNonSaleStockOutUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.RejectNonSaleStockOutUseCase
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.RequestNonSaleStockOutUseCase
import com.sumberbarokah.posparfumrefill.domain.stockopname.ApproveStockOpnameUseCase
import com.sumberbarokah.posparfumrefill.domain.stockopname.CancelStockOpnameUseCase
import com.sumberbarokah.posparfumrefill.domain.stockopname.CompleteStockOpnameUseCase
import com.sumberbarokah.posparfumrefill.domain.stockopname.CreateStockOpnameUseCase
import com.sumberbarokah.posparfumrefill.domain.stockopname.GetStockOpnameDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.stockopname.ListStockOpnamesUseCase
import com.sumberbarokah.posparfumrefill.domain.stockopname.RejectStockOpnameUseCase
import com.sumberbarokah.posparfumrefill.domain.stockopname.SaveStockOpnameCountsUseCase
import com.sumberbarokah.posparfumrefill.domain.stockopname.StockOpnameDetail
import com.sumberbarokah.posparfumrefill.domain.stockopname.StockOpnameStatus
import com.sumberbarokah.posparfumrefill.domain.stockopname.StockOpnameSummary
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.t05.T05Banner
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class T18Dependencies(
    val listInventoryItemsUseCase: ListInventoryItemsUseCase,
    val createStockOpnameUseCase: CreateStockOpnameUseCase,
    val saveStockOpnameCountsUseCase: SaveStockOpnameCountsUseCase,
    val completeStockOpnameUseCase: CompleteStockOpnameUseCase,
    val approveStockOpnameUseCase: ApproveStockOpnameUseCase,
    val rejectStockOpnameUseCase: RejectStockOpnameUseCase,
    val cancelStockOpnameUseCase: CancelStockOpnameUseCase,
    val getStockOpnameDetailUseCase: GetStockOpnameDetailUseCase,
    val listStockOpnamesUseCase: ListStockOpnamesUseCase,
    val requestNonSaleStockOutUseCase: RequestNonSaleStockOutUseCase,
    val approveNonSaleStockOutUseCase: ApproveNonSaleStockOutUseCase,
    val recordNonSaleStockOutUseCase: RecordNonSaleStockOutUseCase,
    val rejectNonSaleStockOutUseCase: RejectNonSaleStockOutUseCase,
    val listNonSaleStockOutsUseCase: ListNonSaleStockOutsUseCase
)

data class T18StockOpnameUiState(
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val isOwner: Boolean = false,
    val canPerform: Boolean = false,
    val canApprove: Boolean = false,
    val summaries: List<StockOpnameSummary> = emptyList(),
    val statusFilter: StockOpnameStatus? = null,
    val selectedDetail: StockOpnameDetail? = null,
    val countInputs: Map<String, String> = emptyMap(),
    val showCreateDialog: Boolean = false,
    val createReason: String = "",
    val showApproveDialog: Boolean = false,
    val positiveCostInputs: Map<String, String> = emptyMap(),
    val approveNote: String = "",
    val approveOwnerPin: String = "",
    val showRejectDialog: Boolean = false,
    val rejectReason: String = "",
    val showCancelDialog: Boolean = false,
    val cancelReason: String = "",
    val banner: T05Banner? = null
)

data class T18NonSaleStockOutUiState(
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val isOwner: Boolean = false,
    val canRequest: Boolean = false,
    val canApprove: Boolean = false,
    val canViewCost: Boolean = false,
    val items: List<InventoryItemRecord> = emptyList(),
    val records: List<NonSaleStockOutRecord> = emptyList(),
    val statusFilter: NonSaleStockOutStatus? = null,
    val showFormDialog: Boolean = false,
    val selectedItemId: String = "",
    val quantityInput: String = "",
    val selectedCategory: NonSaleStockOutCategory = NonSaleStockOutCategory.DAMAGED_SPILL,
    val reasonDetailInput: String = "",
    val directApproveOwnerPin: String = "",
    val directApproveByOwner: Boolean = false,
    val approveTarget: NonSaleStockOutRecord? = null,
    val approveOwnerPin: String = "",
    val rejectTarget: NonSaleStockOutRecord? = null,
    val rejectReason: String = "",
    val banner: T05Banner? = null
)

internal fun opnameStatusLabel(status: StockOpnameStatus): String = when (status) {
    StockOpnameStatus.IN_PROGRESS -> "Sedang Dihitung"
    StockOpnameStatus.PENDING_APPROVAL -> "Menunggu Persetujuan"
    StockOpnameStatus.APPROVED -> "Disetujui"
    StockOpnameStatus.REJECTED -> "Ditolak"
    StockOpnameStatus.CANCELLED -> "Dibatalkan"
}

internal fun opnameStatusSeverity(status: StockOpnameStatus): MessageSeverity = when (status) {
    StockOpnameStatus.IN_PROGRESS -> MessageSeverity.INFO
    StockOpnameStatus.PENDING_APPROVAL -> MessageSeverity.WARNING
    StockOpnameStatus.APPROVED -> MessageSeverity.SUCCESS
    StockOpnameStatus.REJECTED -> MessageSeverity.ERROR
    StockOpnameStatus.CANCELLED -> MessageSeverity.INFO
}

internal fun nonSaleStatusLabel(status: NonSaleStockOutStatus): String = when (status) {
    NonSaleStockOutStatus.PENDING_APPROVAL -> "Menunggu Persetujuan"
    NonSaleStockOutStatus.APPROVED -> "Disetujui & Diposting"
    NonSaleStockOutStatus.REJECTED -> "Ditolak"
}

internal fun nonSaleStatusSeverity(status: NonSaleStockOutStatus): MessageSeverity = when (status) {
    NonSaleStockOutStatus.PENDING_APPROVAL -> MessageSeverity.WARNING
    NonSaleStockOutStatus.APPROVED -> MessageSeverity.SUCCESS
    NonSaleStockOutStatus.REJECTED -> MessageSeverity.ERROR
}

internal fun formatT18Timestamp(epochMillis: Long?): String {
    if (epochMillis == null || epochMillis <= 0L) return "-"
    val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag("id-ID"))
    return sdf.format(Date(epochMillis))
}

internal fun formatT18Rupiah(amount: Long): String {
    val formatter = NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID"))
    return "Rp${formatter.format(amount)}"
}
