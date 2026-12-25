package com.sumberbarokah.posparfumrefill.presentation.t18

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.domain.stockopname.StockOpnameDetail
import com.sumberbarokah.posparfumrefill.domain.stockopname.StockOpnameLineRecord
import com.sumberbarokah.posparfumrefill.domain.stockopname.StockOpnameStatus
import com.sumberbarokah.posparfumrefill.domain.stockopname.StockOpnameSummary
import com.sumberbarokah.posparfumrefill.presentation.t05.T05BannerView
import com.sumberbarokah.posparfumrefill.presentation.t05.T05EmptyStateCard
import com.sumberbarokah.posparfumrefill.presentation.t05.T05SectionCard
import com.sumberbarokah.posparfumrefill.presentation.t05.T05StatusChip
import com.sumberbarokah.posparfumrefill.presentation.t05.T05SubtleDivider
import com.sumberbarokah.posparfumrefill.presentation.theme.PosError
import com.sumberbarokah.posparfumrefill.presentation.theme.posErrorInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipBorder
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posInfoBorderColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posInfoSoftContainerColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posOutlinedTextFieldColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posPrimaryButtonColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posSuccessInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posWarningInkColor

@Composable
internal fun T18StockOpnameScreen(
    state: T18StockOpnameUiState,
    isWide: Boolean,
    onSelectStatusFilter: (StockOpnameStatus?) -> Unit,
    onOpenCreateDialog: () -> Unit,
    onOpenDetail: (String) -> Unit,
    onCloseDetail: () -> Unit,
    onUpdateCountInput: (String, String) -> Unit,
    onSaveDraftCounts: () -> Unit,
    onCompleteCounting: () -> Unit,
    onOpenApproveDialog: () -> Unit,
    onOpenRejectDialog: () -> Unit,
    onOpenCancelDialog: () -> Unit,
    onRefresh: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val detail = state.selectedDetail
    if (detail != null) {
        StockOpnameDetailContent(
            state = state,
            detail = detail,
            isWide = isWide,
            onCloseDetail = onCloseDetail,
            onUpdateCountInput = onUpdateCountInput,
            onSaveDraftCounts = onSaveDraftCounts,
            onCompleteCounting = onCompleteCounting,
            onOpenApproveDialog = onOpenApproveDialog,
            onOpenRejectDialog = onOpenRejectDialog,
            onOpenCancelDialog = onOpenCancelDialog,
            onRefresh = { onOpenDetail(detail.opname.id) },
            onDismissBanner = onDismissBanner,
            modifier = modifier
        )
    } else {
        StockOpnameListContent(
            state = state,
            isWide = isWide,
            onSelectStatusFilter = onSelectStatusFilter,
            onOpenCreateDialog = onOpenCreateDialog,
            onOpenDetail = onOpenDetail,
            onRefresh = onRefresh,
            onDismissBanner = onDismissBanner,
            modifier = modifier
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StockOpnameListContent(
    state: T18StockOpnameUiState,
    isWide: Boolean,
    onSelectStatusFilter: (StockOpnameStatus?) -> Unit,
    onOpenCreateDialog: () -> Unit,
    onOpenDetail: (String) -> Unit,
    onRefresh: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val filtered = remember(state.summaries, state.statusFilter) {
        val filter = state.statusFilter
        if (filter == null) state.summaries else state.summaries.filter { it.opname.status == filter }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("t18_opname_list_screen"),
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
                T05SectionCard(title = "Stock Opname & Rekonsiliasi") {
                    Text(
                        text = "Hitung fisik menggunakan snapshot sistem. Transaksi selama opname hingga selesai hitung direkonsiliasi otomatis; pergerakan sesudah selesai hitung tetap terjaga saat persetujuan OWNER.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (state.canPerform) {
                            Button(
                                onClick = onOpenCreateDialog,
                                enabled = !state.isSubmitting,
                                colors = posPrimaryButtonColors(),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("t18_opname_start_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Mulai stock opname",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Mulai Opname")
                            }
                        }
                        OutlinedButton(
                            onClick = onRefresh,
                            enabled = !state.isLoading,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t18_opname_refresh_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Muat ulang daftar opname",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Muat Ulang")
                        }
                    }
                    if (!state.canPerform) {
                        Text(
                            text = "Anda hanya memiliki akses lihat. Memulai dan menghitung opname memerlukan izin PERFORM_STOCK_OPNAME dari pemilik.",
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
                        label = { Text("Semua (${state.summaries.size})") },
                        colors = posFilterChipColors(),
                        border = posFilterChipBorder(selected = state.statusFilter == null),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("t18_opname_filter_ALL")
                    )
                    StockOpnameStatus.entries.forEach { status ->
                        val count = state.summaries.count { it.opname.status == status }
                        val selected = state.statusFilter == status
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectStatusFilter(status) },
                            label = { Text("${opnameStatusLabel(status)} ($count)") },
                            colors = posFilterChipColors(),
                            border = posFilterChipBorder(selected = selected),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t18_opname_filter_${status.name}")
                        )
                    }
                }
            }

            if (state.isLoading && state.summaries.isEmpty()) {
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
                        title = "Belum Ada Sesi Stock Opname",
                        subtitle = if (state.statusFilter == null) {
                            "Mulai sesi opname baru untuk mencatat snapshot stok dan melakukan rekonsiliasi fisik."
                        } else {
                            "Tidak ada sesi stock opname dengan status '${opnameStatusLabel(state.statusFilter)}'."
                        },
                        testTag = "t18_opname_empty_state"
                    )
                }
            } else {
                items(filtered, key = { it.opname.id }) { summary ->
                    StockOpnameSummaryCard(
                        summary = summary,
                        onClick = { onOpenDetail(summary.opname.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun StockOpnameSummaryCard(
    summary: StockOpnameSummary,
    onClick: () -> Unit
) {
    val op = summary.opname
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clickable(onClick = onClick)
            .testTag("t18_opname_card_${op.id}"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = op.reason,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.size(8.dp))
                T05StatusChip(
                    text = opnameStatusLabel(op.status),
                    severity = opnameStatusSeverity(op.status)
                )
            }
            Text(
                text = "Mulai: ${formatT18Timestamp(op.startedAtEpochMillis)} • Oleh: ${op.createdByName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (op.completedAtEpochMillis != null) {
                Text(
                    text = "Selesai hitung: ${formatT18Timestamp(op.completedAtEpochMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (op.approvedAtEpochMillis != null && op.approvedByName != null) {
                Text(
                    text = "Diputuskan: ${op.approvedByName} • ${formatT18Timestamp(op.approvedAtEpochMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            T05SubtleDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Item: ${summary.countedLines}/${summary.totalLines} terhitung",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (summary.varianceLines > 0) "${summary.varianceLines} item berselisih" else "Tidak ada selisih",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (summary.varianceLines > 0) posWarningInkColor() else posSuccessInkColor()
                )
            }
        }
    }
}

@Composable
private fun StockOpnameDetailContent(
    state: T18StockOpnameUiState,
    detail: StockOpnameDetail,
    isWide: Boolean,
    onCloseDetail: () -> Unit,
    onUpdateCountInput: (String, String) -> Unit,
    onSaveDraftCounts: () -> Unit,
    onCompleteCounting: () -> Unit,
    onOpenApproveDialog: () -> Unit,
    onOpenRejectDialog: () -> Unit,
    onOpenCancelDialog: () -> Unit,
    onRefresh: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val op = detail.opname
    val isCountingEditable = op.status == StockOpnameStatus.IN_PROGRESS && state.canPerform
    val canOwnerDecide = op.status == StockOpnameStatus.PENDING_APPROVAL && state.canApprove
    val canCancel = op.status == StockOpnameStatus.IN_PROGRESS && state.canPerform

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("t18_opname_detail_screen"),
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
                T05SectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = op.reason,
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier.testTag("t18_opname_detail_refresh")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Muat ulang detail opname"
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        T05StatusChip(
                            text = opnameStatusLabel(op.status),
                            severity = opnameStatusSeverity(op.status)
                        )
                        TextButton(
                            onClick = onCloseDetail,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t18_opname_back_to_list")
                        ) {
                            Text("Kembali ke Daftar")
                        }
                    }
                    T05SubtleDivider()
                    DetailMetaRow("Dibuat oleh", op.createdByName)
                    DetailMetaRow("Waktu mulai (snapshot)", formatT18Timestamp(op.startedAtEpochMillis))
                    DetailMetaRow("Batas selesai hitung", formatT18Timestamp(op.completedAtEpochMillis))
                    if (op.approvedByName != null || op.approvedAtEpochMillis != null) {
                        DetailMetaRow("Diputuskan oleh", op.approvedByName ?: "-")
                        DetailMetaRow("Waktu keputusan", formatT18Timestamp(op.approvedAtEpochMillis))
                    }
                    if (op.status == StockOpnameStatus.PENDING_APPROVAL) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = posInfoSoftContainerColor(),
                            border = BorderStroke(1.dp, posInfoBorderColor()),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Hasil hitung fisik belum mengubah stok resmi. OWNER harus meninjau selisih dan menyetujui untuk memposting stock_adjustment dan inventory_ledger baru.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }

            if (isCountingEditable || canCancel || canOwnerDecide) {
                item {
                    T05SectionCard(title = "Tindakan") {
                        if (isCountingEditable) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onSaveDraftCounts,
                                    enabled = !state.isSubmitting,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("t18_opname_save_draft_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Simpan sementara",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text("Simpan Draf")
                                }
                                Button(
                                    onClick = onCompleteCounting,
                                    enabled = !state.isSubmitting,
                                    colors = posPrimaryButtonColors(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("t18_opname_complete_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Selesaikan hitung fisik",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text("Selesai Hitung")
                                }
                            }
                        }
                        if (canCancel) {
                            TextButton(
                                onClick = onOpenCancelDialog,
                                enabled = !state.isSubmitting,
                                colors = ButtonDefaults.textButtonColors(contentColor = posErrorInkColor()),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("t18_opname_cancel_button")
                            ) {
                                Text("Batalkan Sesi Opname")
                            }
                        }
                        if (canOwnerDecide) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onOpenRejectDialog,
                                    enabled = !state.isSubmitting,
                                    border = BorderStroke(1.dp, PosError),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = posErrorInkColor()),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("t18_opname_reject_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Tolak opname",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text("Tolak")
                                }
                                Button(
                                    onClick = onOpenApproveDialog,
                                    enabled = !state.isSubmitting,
                                    colors = posPrimaryButtonColors(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("t18_opname_approve_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Setujui opname",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text("Setujui OWNER")
                                }
                            }
                        }
                    }
                }
            }

            if (detail.lines.isEmpty()) {
                item {
                    T05EmptyStateCard(
                        title = "Tidak Ada Item Inventori",
                        subtitle = "Sesi opname ini tidak memiliki item inventori tercatat.",
                        testTag = "t18_opname_lines_empty"
                    )
                }
            } else {
                items(detail.lines, key = { it.id }) { line ->
                    val inputVal = state.countInputs[line.inventoryItemId.value].orEmpty()
                    StockOpnameLineCard(
                        line = line,
                        inputValue = inputVal,
                        editable = isCountingEditable,
                        isSubmitting = state.isSubmitting,
                        onInputChange = { onUpdateCountInput(line.inventoryItemId.value, it) }
                    )
                }
            }
        }
    }
}

@Composable
private fun StockOpnameLineCard(
    line: StockOpnameLineRecord,
    inputValue: String,
    editable: Boolean,
    isSubmitting: Boolean,
    onInputChange: (String) -> Unit
) {
    var showMovements by remember { mutableStateOf(false) }
    val unit = line.unitType.name.lowercase()
    val variance = line.variance
    val varianceColor = when {
        variance == null -> MaterialTheme.colorScheme.onSurfaceVariant
        variance > 0 -> posSuccessInkColor()
        variance < 0 -> posErrorInkColor()
        else -> MaterialTheme.colorScheme.onSurface
    }

    T05SectionCard(modifier = Modifier.testTag("t18_opname_line_${line.inventoryItemId.value}")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = line.itemName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${line.itemCategory} • Satuan: $unit",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (variance != null) {
                val sign = if (variance > 0) "+" else ""
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = varianceColor.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, varianceColor.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = "Selisih $sign$variance $unit",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = varianceColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        T05SubtleDivider()

        DetailMetaRow("Snapshot awal (started_at)", "${line.systemQuantitySnapshot} $unit")
        DetailMetaRow(
            "Mutasi selama hitung",
            "${if (line.ledgerDeltaDuringCount > 0) "+" else ""}${line.ledgerDeltaDuringCount} $unit"
        )
        DetailMetaRow("Saldo acuan (completed_at)", "${line.referenceBalanceAtCompletedAt} $unit")

        if (editable) {
            OutlinedTextField(
                value = inputValue,
                onValueChange = onInputChange,
                label = { Text("Jumlah Fisik Aktual ($unit)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                enabled = !isSubmitting,
                colors = posOutlinedTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("t18_opname_count_input_${line.inventoryItemId.value}")
            )
        } else {
            DetailMetaRow(
                "Jumlah fisik dihitung",
                line.physicalQuantity?.let { "$it $unit" } ?: "Belum diisi"
            )
        }

        DetailMetaRow(
            "Mutasi setelah selesai hitung",
            "${if (line.ledgerDeltaAfterCompleted > 0) "+" else ""}${line.ledgerDeltaAfterCompleted} $unit"
        )
        DetailMetaRow("Saldo sistem terkini", "${line.currentSystemBalance} $unit")
        line.projectedBalanceAfterApproval?.let { projected ->
            DetailMetaRow("Proyeksi setelah persetujuan", "$projected $unit")
        }

        if (line.postSnapshotMovements.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { showMovements = !showMovements }
                    .padding(top = 4.dp)
                    .testTag("t18_opname_movements_toggle_${line.inventoryItemId.value}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Rincian mutasi setelah snapshot (${line.postSnapshotMovements.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Icon(
                    imageVector = if (showMovements) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = if (showMovements) "Tutup rincian mutasi" else "Lihat rincian mutasi",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            if (showMovements) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    line.postSnapshotMovements.forEach { mov ->
                        val sign = if (mov.quantityDelta > 0) "+" else ""
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = mov.movementType,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = formatT18Timestamp(mov.occurredAtEpochMillis),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "$sign${mov.quantityDelta} $unit",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (mov.quantityDelta >= 0) posSuccessInkColor() else posErrorInkColor()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailMetaRow(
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
