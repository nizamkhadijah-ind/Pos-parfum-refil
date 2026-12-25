package com.sumberbarokah.posparfumrefill.presentation.t18

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.NonSaleStockOutRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.NonSaleStockOutStatus
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.t05.T05BannerView
import com.sumberbarokah.posparfumrefill.presentation.t05.T05EmptyStateCard
import com.sumberbarokah.posparfumrefill.presentation.t05.T05SectionCard
import com.sumberbarokah.posparfumrefill.presentation.t05.T05StatusChip
import com.sumberbarokah.posparfumrefill.presentation.t05.T05SubtleDivider
import com.sumberbarokah.posparfumrefill.presentation.theme.PosError
import com.sumberbarokah.posparfumrefill.presentation.theme.posErrorInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipBorder
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posPrimaryButtonColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posWarningInkColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun T18NonSaleStockOutScreen(
    state: T18NonSaleStockOutUiState,
    isWide: Boolean,
    onSelectStatusFilter: (NonSaleStockOutStatus?) -> Unit,
    onOpenFormDialog: () -> Unit,
    onOpenApproveDialog: (NonSaleStockOutRecord) -> Unit,
    onOpenRejectDialog: (NonSaleStockOutRecord) -> Unit,
    onRefresh: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val filtered = remember(state.records, state.statusFilter) {
        val filter = state.statusFilter
        if (filter == null) state.records else state.records.filter { it.status == filter }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("t18_nonsale_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = if (isWide) 920.dp else 640.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            state.banner?.let { banner ->
                item {
                    T05BannerView(banner = banner, onDismiss = onDismissBanner)
                }
            }

            item {
                T05SectionCard(title = "Pengeluaran Stok Non-Penjualan") {
                    Text(
                        text = "Catat barang rusak/tumpah, operasional, sampel/tester, hilang, atau lainnya. Setiap pengeluaran memerlukan persetujuan OWNER sebelum diposting ke ledger NON_SALE_OUT melalui FIFO tanpa transaksi penjualan palsu.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (state.canRequest) {
                            Button(
                                onClick = onOpenFormDialog,
                                enabled = !state.isSubmitting && state.items.isNotEmpty(),
                                colors = posPrimaryButtonColors(),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("t18_nonsale_create_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Tambah pengeluaran non-penjualan",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(if (state.canApprove) "Catat Pengeluaran" else "Ajukan Pengeluaran")
                            }
                        }
                        OutlinedButton(
                            onClick = onRefresh,
                            enabled = !state.isLoading,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t18_nonsale_refresh_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Muat ulang daftar pengeluaran",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Muat Ulang")
                        }
                    }
                    if (!state.canRequest) {
                        Text(
                            text = "Pengajuan pengeluaran non-sale memerlukan izin REQUEST_NON_SALE_STOCK_OUT dari pemilik.",
                            style = MaterialTheme.typography.labelMedium,
                            color = posWarningInkColor()
                        )
                    } else if (state.items.isEmpty() && !state.isLoading) {
                        Text(
                            text = "Belum ada item inventori aktif untuk dipilih.",
                            style = MaterialTheme.typography.labelMedium,
                            color = posWarningInkColor()
                        )
                    }
                }
            }

            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FilterChip(
                        selected = state.statusFilter == null,
                        onClick = { onSelectStatusFilter(null) },
                        label = { Text("Semua (${state.records.size})") },
                        colors = posFilterChipColors(),
                        border = posFilterChipBorder(selected = state.statusFilter == null),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("t18_nonsale_filter_ALL")
                    )
                    NonSaleStockOutStatus.entries.forEach { status ->
                        val count = state.records.count { it.status == status }
                        val selected = state.statusFilter == status
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectStatusFilter(status) },
                            label = { Text("${nonSaleStatusLabel(status)} ($count)") },
                            colors = posFilterChipColors(),
                            border = posFilterChipBorder(selected = selected),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t18_nonsale_filter_${status.name}")
                        )
                    }
                }
            }

            if (state.isLoading && state.records.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            } else if (filtered.isEmpty()) {
                item {
                    T05EmptyStateCard(
                        title = "Belum Ada Catatan Non-Sale Out",
                        subtitle = if (state.statusFilter == null) {
                            "Catat atau ajukan pengeluaran stok non-penjualan bila terjadi kerusakan, tester, operasional, atau kehilangan."
                        } else {
                            "Tidak ada catatan dengan status '${nonSaleStatusLabel(state.statusFilter)}'."
                        },
                        testTag = "t18_nonsale_empty_state"
                    )
                }
            } else {
                items(filtered, key = { it.id }) { record ->
                    NonSaleStockOutCard(
                        record = record,
                        canApprove = state.canApprove,
                        canViewCost = state.canViewCost,
                        isSubmitting = state.isSubmitting,
                        onApprove = { onOpenApproveDialog(record) },
                        onReject = { onOpenRejectDialog(record) }
                    )
                }
            }
        }
    }
}

@Composable
private fun NonSaleStockOutCard(
    record: NonSaleStockOutRecord,
    canApprove: Boolean,
    canViewCost: Boolean,
    isSubmitting: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    val unit = record.unitType.name.lowercase()
    T05SectionCard(modifier = Modifier.testTag("t18_nonsale_card_${record.id}")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.itemName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${record.quantity} $unit • ${record.itemCategory}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.size(8.dp))
            T05StatusChip(
                text = nonSaleStatusLabel(record.status),
                severity = nonSaleStatusSeverity(record.status)
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            T05StatusChip(
                text = record.reasonCategory.displayLabel,
                severity = MessageSeverity.INFO
            )
        }

        Text(
            text = record.reasonDetail,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        T05SubtleDivider()

        MetaRow("Diajukan oleh", record.requestedByName)
        if (record.approvedByName != null) {
            MetaRow("Disetujui oleh", record.approvedByName)
        }
        if (record.approvedAtEpochMillis != null) {
            MetaRow("Waktu persetujuan", formatT18Timestamp(record.approvedAtEpochMillis))
        }
        if (!record.ledgerId.isNullOrBlank()) {
            MetaRow("Ref Ledger (NON_SALE_OUT)", record.ledgerId.take(12))
        }
        if (canViewCost && record.totalAllocatedCostIdr != null) {
            MetaRow("Total HPP FIFO", formatT18Rupiah(record.totalAllocatedCostIdr))
        }
        if (!record.rejectionReason.isNullOrBlank()) {
            Text(
                text = "Alasan penolakan: ${record.rejectionReason}",
                style = MaterialTheme.typography.bodySmall,
                color = posErrorInkColor(),
                fontWeight = FontWeight.Medium
            )
        }

        if (canApprove && record.status == NonSaleStockOutStatus.PENDING_APPROVAL) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onReject,
                    enabled = !isSubmitting,
                    border = BorderStroke(1.dp, PosError),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = posErrorInkColor()),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("t18_nonsale_reject_btn_${record.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Tolak pengeluaran non-sale",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(4.dp))
                    Text("Tolak")
                }
                Button(
                    onClick = onApprove,
                    enabled = !isSubmitting,
                    colors = posPrimaryButtonColors(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("t18_nonsale_approve_btn_${record.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Setujui pengeluaran non-sale",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(4.dp))
                    Text("Setujui")
                }
            }
        }
    }
}

@Composable
private fun MetaRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
