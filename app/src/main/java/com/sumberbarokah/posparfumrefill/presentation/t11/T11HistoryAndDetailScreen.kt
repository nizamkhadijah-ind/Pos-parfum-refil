package com.sumberbarokah.posparfumrefill.presentation.t11

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.domain.checkout.SaleTransactionStatus
import com.sumberbarokah.posparfumrefill.domain.history.HistoryPeriodPreset
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentMethod
import com.sumberbarokah.posparfumrefill.domain.refund.RefundCalculator
import com.sumberbarokah.posparfumrefill.domain.refund.RefundRecord
import com.sumberbarokah.posparfumrefill.domain.refund.RefundableLineSummary
import com.sumberbarokah.posparfumrefill.domain.refund.RefundableTransactionDetail
import com.sumberbarokah.posparfumrefill.domain.refund.SaleTransactionListItem
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.t05.T05EmptyStateCard
import com.sumberbarokah.posparfumrefill.presentation.t05.T05StatusChip
import com.sumberbarokah.posparfumrefill.presentation.theme.posOutlinedTextFieldColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posPrimaryButtonColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posSuccessInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posWarningInkColor
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun T11HistoryAndDetailScreen(
    state: T11RefundUiState,
    isWide: Boolean,
    onRefresh: () -> Unit,
    onSelectTransaction: (String) -> Unit,
    onCloseDetail: () -> Unit,
    onOpenRefundDialog: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenReceipt: ((String) -> Unit)? = null,
    onSearchQueryChange: ((String) -> Unit)? = null,
    onSelectStatusFilter: ((SaleTransactionStatus?) -> Unit)? = null,
    onSelectPaymentFilter: ((PaymentMethod?) -> Unit)? = null,
    onSelectPeriodPreset: ((HistoryPeriodPreset) -> Unit)? = null,
    onUpdateCustomDates: ((String, String) -> Unit)? = null,
    onApplyCustomDates: (() -> Unit)? = null,
    onClearFilters: (() -> Unit)? = null
) {
    val detail = state.selectedDetail
    if (isWide) {
        Row(modifier = modifier.fillMaxSize().testTag("t11_history_screen")) {
            TransactionHistoryListPane(
                state = state,
                onRefresh = onRefresh,
                onSelectTransaction = onSelectTransaction,
                onDismissBanner = onDismissBanner,
                onSearchQueryChange = onSearchQueryChange,
                onSelectStatusFilter = onSelectStatusFilter,
                onSelectPaymentFilter = onSelectPaymentFilter,
                onSelectPeriodPreset = onSelectPeriodPreset,
                onUpdateCustomDates = onUpdateCustomDates,
                onApplyCustomDates = onApplyCustomDates,
                onClearFilters = onClearFilters,
                modifier = Modifier.weight(0.45f).fillMaxHeight()
            )
            VerticalDivider(color = MaterialTheme.colorScheme.outline)
            if (detail != null) {
                TransactionDetailPane(
                    detail = detail,
                    canCreateRefund = state.canCreateRefund,
                    isLoading = state.isLoadingDetail,
                    onBack = null,
                    onOpenRefund = onOpenRefundDialog,
                    onOpenReceipt = onOpenReceipt?.let { cb -> { cb(detail.transactionId) } },
                    modifier = Modifier.weight(0.55f).fillMaxHeight()
                )
            } else {
                Box(
                    modifier = Modifier
                        .weight(0.55f)
                        .fillMaxHeight()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    T05EmptyStateCard(
                        title = "Pilih Transaksi",
                        subtitle = "Ketuk salah satu transaksi di sebelah kiri untuk melihat detail snapshot, riwayat refund, dan tindakan refund OWNER.",
                        testTag = "t11_detail_placeholder"
                    )
                }
            }
        }
    } else if (detail != null) {
        TransactionDetailPane(
            detail = detail,
            canCreateRefund = state.canCreateRefund,
            isLoading = state.isLoadingDetail,
            onBack = onCloseDetail,
            onOpenRefund = onOpenRefundDialog,
            onOpenReceipt = onOpenReceipt?.let { cb -> { cb(detail.transactionId) } },
            modifier = modifier.fillMaxSize().testTag("t11_detail_screen")
        )
    } else {
        TransactionHistoryListPane(
            state = state,
            onRefresh = onRefresh,
            onSelectTransaction = onSelectTransaction,
            onDismissBanner = onDismissBanner,
            onSearchQueryChange = onSearchQueryChange,
            onSelectStatusFilter = onSelectStatusFilter,
            onSelectPaymentFilter = onSelectPaymentFilter,
            onSelectPeriodPreset = onSelectPeriodPreset,
            onUpdateCustomDates = onUpdateCustomDates,
            onApplyCustomDates = onApplyCustomDates,
            onClearFilters = onClearFilters,
            modifier = modifier.fillMaxSize().testTag("t11_history_screen")
        )
    }
}

@Composable
private fun TransactionHistoryListPane(
    state: T11RefundUiState,
    onRefresh: () -> Unit,
    onSelectTransaction: (String) -> Unit,
    onDismissBanner: () -> Unit,
    onSearchQueryChange: ((String) -> Unit)? = null,
    onSelectStatusFilter: ((SaleTransactionStatus?) -> Unit)? = null,
    onSelectPaymentFilter: ((PaymentMethod?) -> Unit)? = null,
    onSelectPeriodPreset: ((HistoryPeriodPreset) -> Unit)? = null,
    onUpdateCustomDates: ((String, String) -> Unit)? = null,
    onApplyCustomDates: (() -> Unit)? = null,
    onClearFilters: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Riwayat Transaksi",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = if (state.canCreateRefund) {
                        "Lihat transaksi selesai, cetak struk, & kelola refund OWNER"
                    } else {
                        "Cari riwayat transaksi toko & buka struk (refund khusus Pemilik)"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (state.hasActiveFilters && onClearFilters != null) {
                TextButton(
                    onClick = onClearFilters,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("t11_history_clear_filters_top")
                ) {
                    Text("Reset")
                }
            }
            IconButton(
                onClick = onRefresh,
                modifier = Modifier.testTag("t11_history_refresh_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Muat ulang riwayat transaksi",
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        if (onSearchQueryChange != null) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("Cari nomor struk, kasir, atau pelanggan…") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Cari riwayat transaksi"
                    )
                },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onSearchQueryChange("") },
                            modifier = Modifier.testTag("t11_history_search_clear")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Hapus kata kunci riwayat"
                            )
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                colors = posOutlinedTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("t11_history_search_input")
            )
        }

        if (onSelectPeriodPreset != null || onSelectStatusFilter != null || onSelectPaymentFilter != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (onSelectPeriodPreset != null) {
                    HistoryFilterChip("Semua", state.selectedPeriodPreset == HistoryPeriodPreset.ALL, { onSelectPeriodPreset(HistoryPeriodPreset.ALL) }, "t11_filter_period_all")
                    HistoryFilterChip("Hari Ini", state.selectedPeriodPreset == HistoryPeriodPreset.TODAY, { onSelectPeriodPreset(HistoryPeriodPreset.TODAY) }, "t11_filter_period_today")
                    HistoryFilterChip("7 Hari", state.selectedPeriodPreset == HistoryPeriodPreset.LAST_7_DAYS, { onSelectPeriodPreset(HistoryPeriodPreset.LAST_7_DAYS) }, "t11_filter_period_7days")
                    HistoryFilterChip("Bulan Ini", state.selectedPeriodPreset == HistoryPeriodPreset.THIS_MONTH, { onSelectPeriodPreset(HistoryPeriodPreset.THIS_MONTH) }, "t11_filter_period_month")
                    HistoryFilterChip("Tanggal", state.selectedPeriodPreset == HistoryPeriodPreset.CUSTOM, { onSelectPeriodPreset(HistoryPeriodPreset.CUSTOM) }, "t11_filter_period_custom")
                }
                if (onSelectStatusFilter != null) {
                    HistoryFilterChip("Lunas", state.selectedStatusFilter == SaleTransactionStatus.SETTLED, { onSelectStatusFilter(SaleTransactionStatus.SETTLED) }, "t11_filter_status_settled")
                    HistoryFilterChip("Refund Sebagian", state.selectedStatusFilter == SaleTransactionStatus.PARTIALLY_REFUNDED, { onSelectStatusFilter(SaleTransactionStatus.PARTIALLY_REFUNDED) }, "t11_filter_status_partial")
                    HistoryFilterChip("Direfund", state.selectedStatusFilter == SaleTransactionStatus.REFUNDED, { onSelectStatusFilter(SaleTransactionStatus.REFUNDED) }, "t11_filter_status_refunded")
                }
                if (onSelectPaymentFilter != null) {
                    HistoryFilterChip("CASH", state.selectedPaymentFilter == PaymentMethod.CASH, { onSelectPaymentFilter(PaymentMethod.CASH) }, "t11_filter_pay_cash")
                    HistoryFilterChip("TRANSFER", state.selectedPaymentFilter == PaymentMethod.TRANSFER, { onSelectPaymentFilter(PaymentMethod.TRANSFER) }, "t11_filter_pay_transfer")
                    HistoryFilterChip("QRIS", state.selectedPaymentFilter == PaymentMethod.QRIS, { onSelectPaymentFilter(PaymentMethod.QRIS) }, "t11_filter_pay_qris")
                }
            }
        }

        if (state.selectedPeriodPreset == HistoryPeriodPreset.CUSTOM && onUpdateCustomDates != null && onApplyCustomDates != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = state.customStartDateIso,
                    onValueChange = { onUpdateCustomDates(it, state.customEndDateIso) },
                    label = { Text("Mulai") },
                    singleLine = true,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("t11_history_custom_start")
                )
                OutlinedTextField(
                    value = state.customEndDateIso,
                    onValueChange = { onUpdateCustomDates(state.customStartDateIso, it) },
                    label = { Text("Akhir") },
                    singleLine = true,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("t11_history_custom_end")
                )
                Button(
                    onClick = onApplyCustomDates,
                    colors = posPrimaryButtonColors(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("t11_history_custom_apply")
                ) {
                    Text("OK")
                }
            }
        }

        state.banner?.let { banner ->
            Spacer(modifier = Modifier.height(8.dp))
            T11BannerCard(banner = banner, onDismiss = onDismissBanner)
        }

        Spacer(modifier = Modifier.height(10.dp))

        when {
            state.isLoadingList && state.transactions.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            state.transactions.isEmpty() -> {
                if (state.hasActiveFilters && onClearFilters != null) {
                    T05EmptyStateCard(
                        title = "Tidak Ada Transaksi yang Cocok",
                        subtitle = "Ubah kata kunci pencarian, status, metode bayar, atau rentang tanggal untuk melihat riwayat transaksi lain.",
                        testTag = "t11_history_filtered_empty",
                        action = {
                            OutlinedButton(
                                onClick = onClearFilters,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("t11_history_reset_filters")
                            ) {
                                Text("Reset Filter")
                            }
                        }
                    )
                } else {
                    T05EmptyStateCard(
                        title = "Belum Ada Transaksi",
                        subtitle = "Transaksi yang selesai dibayar akan tampil di sini beserta sisa nilai yang dapat direfund.",
                        testTag = "t11_history_empty"
                    )
                }
            }
            else -> {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier.fillMaxSize().testTag("t11_history_list")
                ) {
                    items(state.transactions, key = { it.transactionId }) { item ->
                        TransactionListItemCard(
                            item = item,
                            selected = state.selectedDetail?.transactionId == item.transactionId,
                            onClick = { onSelectTransaction(item.transactionId) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    )
}

@Composable
private fun TransactionListItemCard(
    item: SaleTransactionListItem,
    selected: Boolean,
    onClick: () -> Unit
) {
    val dateText = remember(item.settledAtEpochMillis) { formatDateTime(item.settledAtEpochMillis) }
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("t11_tx_card_${item.transactionNumber}"),
        shape = MaterialTheme.shapes.large,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = item.transactionNumber,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                T05StatusChip(
                    text = statusLabel(item.status),
                    severity = statusSeverity(item.status)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.DateRange,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "$dateText • Kasir: ${item.cashierNameSnapshot}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${item.itemCount} item • ${item.paymentMethods.joinToString("/") { it.name }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = RefundCalculator.formatRupiah(item.grandTotal),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (item.totalRefunded.amount > 0L) {
                Text(
                    text = "Direfund: ${RefundCalculator.formatRupiah(item.totalRefunded)} • Sisa: ${RefundCalculator.formatRupiah(item.remainingRefundableAmount)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = posWarningInkColor()
                )
            }
        }
    }
}

@Composable
private fun TransactionDetailPane(
    detail: RefundableTransactionDetail,
    canCreateRefund: Boolean,
    isLoading: Boolean,
    onBack: (() -> Unit)?,
    onOpenRefund: () -> Unit,
    onOpenReceipt: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    Column(
        modifier = modifier
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .widthIn(max = 720.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("t11_detail_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Kembali ke riwayat transaksi"
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = detail.transactionNumber,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${formatDateTime(detail.settledAtEpochMillis)} • ${detail.storeNameSnapshot}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            T05StatusChip(
                text = statusLabel(detail.status),
                severity = statusSeverity(detail.status)
            )
        }

        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
        }

        // Snapshot Summary Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Ringkasan Transaksi (Snapshot)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                )
                DetailKeyValue("Kasir", detail.cashierNameSnapshot)
                detail.customerNameSnapshot?.takeIf { it.isNotBlank() }?.let {
                    DetailKeyValue("Pelanggan", it)
                }
                DetailKeyValue("Subtotal Kotor", RefundCalculator.formatRupiah(detail.grossTotal))
                if (detail.discountTotal.amount > 0L) {
                    val label = detail.discountPolicyNameSnapshot?.let { "Diskon ($it)" } ?: "Diskon"
                    DetailKeyValue(label, "- ${RefundCalculator.formatRupiah(detail.discountTotal)}")
                }
                DetailKeyValue("Grand Total", RefundCalculator.formatRupiah(detail.grandTotal), emphasize = true)
                DetailKeyValue("Total Dibayar", RefundCalculator.formatRupiah(detail.totalOriginalPaid))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                DetailKeyValue(
                    "Sudah Direfund",
                    RefundCalculator.formatRupiah(detail.totalAlreadyRefunded),
                    valueColor = if (detail.totalAlreadyRefunded.amount > 0L) posWarningInkColor() else MaterialTheme.colorScheme.onSurface
                )
                DetailKeyValue(
                    "Sisa Dapat Direfund",
                    RefundCalculator.formatRupiah(detail.remainingRefundableAmount),
                    emphasize = true,
                    valueColor = posSuccessInkColor()
                )
            }
        }

        // Action buttons: Lihat Struk (SALINAN) for OWNER & CASHIER, Refund strictly for OWNER
        if (onOpenReceipt != null) {
            OutlinedButton(
                onClick = onOpenReceipt,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("t11_open_receipt_button")
            ) {
                Text("Lihat Struk (SALINAN)")
            }
        }
        if (canCreateRefund && detail.canCreateRefund) {
            Button(
                onClick = onOpenRefund,
                colors = posPrimaryButtonColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("t11_open_refund_button")
            ) {
                Text("Buat Refund (OWNER)")
            }
        }

        // Items Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Item Transaksi",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                )
                detail.lines.forEachIndexed { idx, line ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    DetailLineRow(line = line)
                }
            }
        }

        // Original Payments Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Pembayaran Asal (Tidak Diubah)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                )
                detail.originalPayments.forEach { pay ->
                    val label = if (!pay.referenceNote.isNullOrBlank()) {
                        "${pay.method.name} (${pay.referenceNote})"
                    } else {
                        pay.method.name
                    }
                    DetailKeyValue(label, RefundCalculator.formatRupiah(pay.amount))
                }
            }
        }

        // Refund History Card
        if (detail.refundHistory.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth().testTag("t11_refund_history_card"),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Riwayat Refund (${detail.refundHistory.size})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    detail.refundHistory.forEachIndexed { idx, rec ->
                        if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        RefundHistoryEntry(record = rec)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun DetailLineRow(line: RefundableLineSummary) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = line.itemNameSnapshot,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = RefundCalculator.formatRupiah(line.netTotalSnapshot),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Text(
            text = "${line.itemType.name} • Qty asal: ${line.originalQuantity} ${line.unitType.name} • Diskon: ${RefundCalculator.formatRupiah(line.discountAllocatedSnapshot)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "Direfund: ${line.alreadyRefundedQuantity} • Sisa refund: ${line.remainingRefundableQuantity} (${RefundCalculator.formatRupiah(line.remainingRefundableAmount)})" +
                if (line.isPhysicalReturnable) " • Restock: ${line.alreadyRestockedQuantity}/${line.originalQuantity}" else " • Bahan non-restock otomatis",
            style = MaterialTheme.typography.labelSmall,
            color = if (line.remainingRefundableQuantity > 0) posSuccessInkColor() else posWarningInkColor()
        )
    }
}

@Composable
private fun RefundHistoryEntry(record: RefundRecord) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = record.refundNumber,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = RefundCalculator.formatRupiah(record.totalAmount),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = posWarningInkColor()
            )
        }
        Text(
            text = "${formatDateTime(record.refundedAtEpochMillis)} • Disetujui: ${record.approvedByName}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "Alasan: ${record.reason}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Metode: ${record.payments.joinToString { "${it.method.name} ${RefundCalculator.formatRupiah(it.amount)}" }}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        record.lines.forEach { ln ->
            val restockNote = if (ln.restockApproved) " • Restock ${ln.restockQuantity}" else " • Tanpa restock"
            Text(
                text = "• ${ln.itemNameSnapshot} x${ln.quantity} = ${RefundCalculator.formatRupiah(ln.refundAmount)}$restockNote",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DetailKeyValue(
    label: String,
    value: String,
    emphasize: Boolean = false,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (emphasize) MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold) else MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = if (emphasize) MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodySmall,
            color = valueColor
        )
    }
}

@Composable
internal fun T11BannerCard(
    banner: T11Banner,
    onDismiss: () -> Unit
) {
    val bgColor = when (banner.severity) {
        MessageSeverity.ERROR -> MaterialTheme.colorScheme.errorContainer
        MessageSeverity.WARNING -> MaterialTheme.colorScheme.secondaryContainer
        MessageSeverity.SUCCESS,
        MessageSeverity.INFO -> MaterialTheme.colorScheme.primaryContainer
    }
    val fgColor = when (banner.severity) {
        MessageSeverity.ERROR -> MaterialTheme.colorScheme.onErrorContainer
        MessageSeverity.WARNING -> MaterialTheme.colorScheme.onSecondaryContainer
        MessageSeverity.SUCCESS,
        MessageSeverity.INFO -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("t11_banner"),
        shape = MaterialTheme.shapes.medium,
        color = bgColor
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = banner.message,
                style = MaterialTheme.typography.bodySmall,
                color = fgColor,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Tutup pesan",
                    tint = fgColor,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private fun statusLabel(status: SaleTransactionStatus): String = when (status) {
    SaleTransactionStatus.SETTLED -> "Lunas"
    SaleTransactionStatus.PARTIALLY_REFUNDED -> "Refund Sebagian"
    SaleTransactionStatus.REFUNDED -> "Direfund"
    SaleTransactionStatus.CANCELLED -> "Dibatalkan"
}

private fun statusSeverity(status: SaleTransactionStatus): MessageSeverity = when (status) {
    SaleTransactionStatus.SETTLED -> MessageSeverity.SUCCESS
    SaleTransactionStatus.PARTIALLY_REFUNDED -> MessageSeverity.WARNING
    SaleTransactionStatus.REFUNDED -> MessageSeverity.ERROR
    SaleTransactionStatus.CANCELLED -> MessageSeverity.INFO
}

private val T11_DATE_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm")

private fun formatDateTime(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .format(T11_DATE_TIME_FORMATTER)
