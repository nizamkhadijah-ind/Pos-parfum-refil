package com.sumberbarokah.posparfumrefill.presentation.t06

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryItemRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryBalanceSummary
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryLedgerEntryView
import com.sumberbarokah.posparfumrefill.domain.inventory.StockAdjustmentCategory
import com.sumberbarokah.posparfumrefill.domain.inventory.StockAdjustmentDirection
import com.sumberbarokah.posparfumrefill.domain.inventory.StockAdjustmentHistoryItem
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.t05.T05BannerView
import com.sumberbarokah.posparfumrefill.presentation.t05.T05EmptyStateCard
import com.sumberbarokah.posparfumrefill.presentation.t05.T05SectionCard
import com.sumberbarokah.posparfumrefill.presentation.t05.T05StatusChip
import com.sumberbarokah.posparfumrefill.presentation.t05.T05SubtleDivider
import com.sumberbarokah.posparfumrefill.presentation.t05.inventoryCategoryLabel
import com.sumberbarokah.posparfumrefill.presentation.theme.PosSuccess
import com.sumberbarokah.posparfumrefill.presentation.theme.posDropdownItemColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posDropdownItemSelectedContainerColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posDropdownMenuBorder
import com.sumberbarokah.posparfumrefill.presentation.theme.posDropdownMenuContainerColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posElevatedSurfaceColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posErrorInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipBorder
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posInfoBorderColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posInfoSoftContainerColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posOutlinedTextFieldColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posPrimaryButtonColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posSuccessInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posWarningInkColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StockInventoryAndAdjustmentScreen(
    state: T06InventoryUiState,
    isWide: Boolean,
    onSelectTab: (StockScreenTab) -> Unit,
    onSelectItemFilter: (String?) -> Unit,
    onOpenAdjustmentForm: (String?) -> Unit,
    onRefresh: () -> Unit,
    onDismissBanner: () -> Unit,
    onDismissSuccess: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenPurchaseForm: (() -> Unit)? = null,
    onOpenPurchaseDetail: ((String) -> Unit)? = null,
    onDismissPurchaseSuccess: (() -> Unit)? = null
) {
    val expandedBatches = remember { mutableStateMapOf<String, Boolean>() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("t06_stock_inventory_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = if (isWide) 880.dp else 600.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (state.banner != null) {
                T05BannerView(banner = state.banner, onDismiss = onDismissBanner)
            }

            state.lastPurchaseSuccess?.let { summary ->
                if (onOpenPurchaseDetail != null && onDismissPurchaseSuccess != null) {
                    PurchaseSuccessCard(
                        summary = summary,
                        onOpenDetail = {
                            onDismissPurchaseSuccess()
                            onOpenPurchaseDetail(summary.purchaseId)
                        },
                        onDismiss = onDismissPurchaseSuccess
                    )
                }
            }

            state.lastAdjustmentSuccess?.let { summary ->
                val unit = unitTypeShortLabel(summary.unitType)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t06_adj_success_card"),
                    shape = MaterialTheme.shapes.large,
                    color = PosSuccess.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, PosSuccess.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Penyesuaian tersimpan",
                                tint = posSuccessInkColor()
                            )
                            Text(
                                text = "Penyesuaian ${summary.direction.name}: ${summary.itemName}",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = onDismissSuccess,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Tutup")
                            }
                        }
                        Text(
                            text = "Kuantitas: ${summary.quantity} $unit • Saldo: ${summary.balanceBefore} → ${summary.balanceAfter} $unit",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        val costLabel = if (summary.direction == StockAdjustmentDirection.IN) {
                            "Modal batch baru (${summary.createdBatchId?.take(8) ?: "-"}): ${formatRupiahIdr(summary.totalCostIdr)}"
                        } else {
                            "Total biaya alokasi FIFO: ${formatRupiahIdr(summary.totalCostIdr)}"
                        }
                        Text(
                            text = costLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = posSuccessInkColor()
                        )
                    }
                }
            }

            T05SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Manajemen Stok",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Kelola penambahan stok, riwayat pembelian, saldo batch FIFO, serta nilai modal & HPP.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("t06_refresh_stock_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Muat ulang data stok"
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    T05StatusChip(text = "${state.balances.size} Item", severity = MessageSeverity.INFO)
                    T05StatusChip(
                        text = "Modal Awal Batch: ${formatRupiahIdr(state.totalInventoryInitialValue)}",
                        severity = MessageSeverity.INFO
                    )
                    T05StatusChip(
                        text = "Modal Efektif Tersisa: ${formatRupiahIdr(state.totalInventoryRemainingValue)}",
                        severity = MessageSeverity.SUCCESS
                    )
                }

                if (onOpenPurchaseForm != null) {
                    Button(
                        onClick = onOpenPurchaseForm,
                        colors = posPrimaryButtonColors(),
                        enabled = !state.isSubmitting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("t06_open_purchase_form_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tambah Stok")
                    }
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val tabs = buildList {
                    add(Triple(StockScreenTab.BALANCES, "Saldo & Batch", "t06_stock_tab_balances"))
                    if (onOpenPurchaseDetail != null) {
                        add(Triple(StockScreenTab.PURCHASES, "Riwayat Pembelian", "t06_stock_tab_purchases"))
                    }
                    add(Triple(StockScreenTab.LEDGER, "Riwayat Stok", "t06_stock_tab_ledger"))
                }
                tabs.forEach { (tab, label, tag) ->
                    val selected = state.stockTab == tab
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectTab(tab) },
                        label = { Text(label) },
                        colors = posFilterChipColors(),
                        border = posFilterChipBorder(selected),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag(tag)
                    )
                }
            }

            if ((state.stockTab == StockScreenTab.LEDGER || state.stockTab == StockScreenTab.ADJUSTMENTS) &&
                state.activeItems.isNotEmpty()
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = state.selectedItemFilterId == null,
                        onClick = { onSelectItemFilter(null) },
                        label = { Text("Semua Item") },
                        colors = posFilterChipColors(),
                        border = posFilterChipBorder(state.selectedItemFilterId == null),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    state.activeItems.forEach { item ->
                        val selected = state.selectedItemFilterId == item.id.value
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectItemFilter(item.id.value) },
                            label = { Text(item.itemName) },
                            colors = posFilterChipColors(),
                            border = posFilterChipBorder(selected),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }

            if (state.isLoading && state.balances.isEmpty() && state.purchases.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.testTag("t06_stock_loading"))
                }
            } else if (state.stockTab != StockScreenTab.PURCHASES && state.stockError != null && state.balances.isEmpty()) {
                T05EmptyStateCard(
                    title = "Gagal Memuat Data Persediaan",
                    subtitle = state.stockError,
                    testTag = "t06_stock_error",
                    action = {
                        OutlinedButton(onClick = onRefresh, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("Coba Lagi")
                        }
                    }
                )
            } else {
                when (state.stockTab) {
                    StockScreenTab.BALANCES -> {
                        if (state.balances.isEmpty()) {
                            T05EmptyStateCard(
                                title = "Belum Ada Item Inventori",
                                subtitle = "Tambahkan item di Katalog lalu gunakan tombol Tambah Stok atau Penyesuaian Stok untuk membentuk saldo.",
                                testTag = "t06_balances_empty"
                            )
                        } else {
                            state.balances.forEach { summary ->
                                val itemId = summary.item.id.value
                                val isExpanded = expandedBatches[itemId] == true
                                StockBalanceItemCard(
                                    summary = summary,
                                    expanded = isExpanded,
                                    onToggleExpand = { expandedBatches[itemId] = !isExpanded },
                                    onAdjustItem = { onOpenAdjustmentForm(itemId) }
                                )
                            }
                        }
                    }

                    StockScreenTab.PURCHASES -> {
                        when {
                            state.purchaseError != null && state.purchases.isEmpty() -> {
                                T05EmptyStateCard(
                                    title = "Gagal Memuat Riwayat Pembelian",
                                    subtitle = state.purchaseError,
                                    testTag = "t06_purchases_error",
                                    action = {
                                        OutlinedButton(onClick = onRefresh, modifier = Modifier.heightIn(min = 48.dp)) {
                                            Text("Coba Lagi")
                                        }
                                    }
                                )
                            }
                            state.purchases.isEmpty() -> {
                                T05EmptyStateCard(
                                    title = "Belum Ada Riwayat Pembelian",
                                    subtitle = "Catat penerimaan stok melalui tombol Tambah Stok untuk membentuk riwayat pembelian dan batch FIFO.",
                                    testTag = "t06_purchases_empty",
                                    action = onOpenPurchaseForm?.let { openForm ->
                                        {
                                            Button(
                                                onClick = openForm,
                                                colors = posPrimaryButtonColors(),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("t06_empty_add_purchase_button")
                                            ) {
                                                Text("Tambah Stok Pertama")
                                            }
                                        }
                                    }
                                )
                            }
                            else -> {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    state.purchases.forEach { item ->
                                        PurchaseHistoryCard(
                                            item = item,
                                            onClick = { onOpenPurchaseDetail?.invoke(item.purchase.id) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    StockScreenTab.LEDGER -> {
                        if (state.ledgerEntries.isEmpty()) {
                            T05EmptyStateCard(
                                title = "Belum Ada Riwayat Stok",
                                subtitle = "Riwayat pergerakan stok akan muncul setelah penambahan stok, koreksi pembelian, atau penyesuaian stok.",
                                testTag = "t06_ledger_empty"
                            )
                        } else {
                            state.ledgerEntries.forEach { entry ->
                                LedgerEntryCard(entry = entry)
                            }
                        }
                    }

                    StockScreenTab.ADJUSTMENTS -> {
                        if (state.adjustmentHistory.isEmpty()) {
                            T05EmptyStateCard(
                                title = "Belum Ada Penyesuaian Stok",
                                subtitle = "Gunakan tombol Buat Penyesuaian Stok untuk mencatat stok masuk (IN) bermodal atau stok keluar (OUT) FIFO.",
                                testTag = "t06_adjustments_empty"
                            )
                        } else {
                            val itemNames = remember(state.activeItems) {
                                state.activeItems.associate { it.id.value to it.itemName }
                            }
                            val itemUnits = remember(state.activeItems) {
                                state.activeItems.associate { it.id.value to it.unitType }
                            }
                            state.adjustmentHistory.forEach { adj ->
                                val itemId = adj.adjustment.inventoryItemId.value
                                StockAdjustmentHistoryCard(
                                    item = adj,
                                    itemName = itemNames[itemId] ?: itemId,
                                    unitLabel = unitTypeShortLabel(
                                        itemUnits[itemId] ?: com.sumberbarokah.posparfumrefill.domain.model.UnitType.ML
                                    )
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StockBalanceItemCard(
    summary: InventoryBalanceSummary,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onAdjustItem: () -> Unit
) {
    val unitSuffix = unitTypeShortLabel(summary.item.unitType)
    T05SectionCard(modifier = Modifier.testTag("t06_balance_card_${summary.item.id.value}")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = summary.item.itemName, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = inventoryCategoryLabel(summary.item.inventoryCategory),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            T05StatusChip(
                text = "Saldo: ${summary.totalRemainingQuantity} $unitSuffix",
                severity = if (summary.totalRemainingQuantity > 0) MessageSeverity.SUCCESS else MessageSeverity.WARNING
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Column {
                Text("Batch Aktif / Total", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${summary.activeBatchCount} / ${summary.totalBatchCount} batch", style = MaterialTheme.typography.bodyMedium)
            }
            Column {
                Text("Modal Awal Batch", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatRupiahIdr(summary.totalInitialAcquisitionCost), style = MaterialTheme.typography.bodyMedium)
            }
            Column {
                Text("Modal Efektif Tersisa", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    formatRupiahIdr(summary.totalRemainingAcquisitionCost),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = posSuccessInkColor()
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(
                onClick = onToggleExpand,
                enabled = summary.batches.isNotEmpty(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t06_toggle_batches_${summary.item.id.value}")
            ) {
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    if (summary.batches.isEmpty()) "Belum Ada Batch"
                    else if (expanded) "Tutup ${summary.batches.size} Batch"
                    else "Lihat ${summary.batches.size} Batch"
                )
            }
        }

        if (expanded && summary.batches.isNotEmpty()) {
            T05SubtleDivider()
            summary.batches.forEach { detail ->
                val b = detail.batch
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = posInfoSoftContainerColor(),
                    border = BorderStroke(1.dp, posInfoBorderColor())
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${detail.sourceLabel} • ${formatEpochMillisId(b.receivedAtEpochMillis)}",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                text = "${b.remainingQuantity}/${b.initialQuantity} $unitSuffix",
                                style = MaterialTheme.typography.labelLarge,
                                color = posSuccessInkColor()
                            )
                        }
                        Text(
                            text = "Modal Awal: ${formatRupiahIdr(b.acquisitionCostTotal)} (${formatUnitCostScaledIdr(b.unitCostScaled, b.unitType)}) • Nilai Tersisa: ${formatRupiahIdr(b.remainingAcquisitionCostTotal)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LedgerEntryCard(entry: InventoryLedgerEntryView) {
    val l = entry.ledger
    val unitSuffix = unitTypeShortLabel(entry.unitType)
    val deltaText = if (l.quantityDelta >= 0) "+${l.quantityDelta} $unitSuffix" else "${l.quantityDelta} $unitSuffix"
    val severity = if (l.quantityDelta >= 0) MessageSeverity.SUCCESS else MessageSeverity.WARNING

    T05SectionCard(modifier = Modifier.testTag("t06_ledger_card_${l.id}")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = entry.itemName, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${entry.referenceLabel} • ${formatEpochMillisId(l.occurredAtEpochMillis)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            T05StatusChip(text = deltaText, severity = severity)
        }
        if (entry.allocatedCostTotalIdr > 0L) {
            Text(
                text = "Alokasi Biaya FIFO: ${formatRupiahIdr(entry.allocatedCostTotalIdr)}",
                style = MaterialTheme.typography.labelMedium,
                color = posWarningInkColor()
            )
        }
        if (!l.reason.isNullOrBlank() || !l.reasonCategory.isNullOrBlank()) {
            Text(
                text = listOfNotNull(l.reasonCategory, l.reason).joinToString(" • "),
                style = MaterialTheme.typography.bodyMedium
            )
        }
        Text(
            text = "Oleh: ${entry.actorDisplayName ?: l.actorUserId.value} • Ref: ${l.referenceType}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
internal fun StockAdjustmentHistoryCard(
    item: StockAdjustmentHistoryItem,
    itemName: String,
    unitLabel: String
) {
    val adj = item.adjustment
    val isIn = adj.direction == StockAdjustmentDirection.IN
    T05SectionCard(modifier = Modifier.testTag("t06_adj_card_${adj.id}")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = itemName, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${stockCategoryLabel(adj.reasonCategory)} • ${formatEpochMillisId(adj.createdAtEpochMillis)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            T05StatusChip(
                text = "${adj.direction.name} ${adj.quantity} $unitLabel",
                severity = if (isIn) MessageSeverity.SUCCESS else MessageSeverity.WARNING
            )
        }
        Text(
            text = "Alasan: ${adj.reasonDetail}",
            style = MaterialTheme.typography.bodyMedium
        )
        if (isIn) {
            Text(
                text = "Batch IN: ${adj.batchId?.take(8) ?: "-"} • Modal Masuk: ${formatRupiahIdr(adj.acquisitionCostTotal)}",
                style = MaterialTheme.typography.labelLarge,
                color = posSuccessInkColor()
            )
        } else {
            Text(
                text = "Keluar FIFO (${item.allocations.size} batch) • Total HPP Alokasi: ${formatRupiahIdr(item.totalAllocatedCostIdr)}",
                style = MaterialTheme.typography.labelLarge,
                color = posWarningInkColor()
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun StockAdjustmentFormDialog(
    form: StockAdjustmentFormState,
    activeItems: List<InventoryItemRecord>,
    isSubmitting: Boolean,
    onSelectItem: (InventoryItemRecord) -> Unit,
    onSelectDirection: (StockAdjustmentDirection) -> Unit,
    onSelectCategory: (StockAdjustmentCategory) -> Unit,
    onUpdateFields: (qty: String?, cost: String?, reason: String?, ownerPin: String?) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(enabled = true) { if (!isSubmitting) onDismiss() }

    val selectableItems = remember(activeItems) { activeItems.filter { it.isActive } }
    var itemDropdownExpanded by remember { mutableStateOf(false) }
    val fieldColors = posOutlinedTextFieldColors()
    val unitSuffix = unitTypeShortLabel(form.unitType)

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        containerColor = posElevatedSurfaceColor(),
        title = { Text("Penyesuaian Stok (OWNER)") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .testTag("t06_adj_dialog"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExposedDropdownMenuBox(
                    expanded = itemDropdownExpanded,
                    onExpandedChange = { itemDropdownExpanded = !itemDropdownExpanded }
                ) {
                    OutlinedTextField(
                        value = if (form.itemName.isBlank()) "Pilih item inventori" else "${form.itemName} ($unitSuffix)",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Item Inventori") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = itemDropdownExpanded) },
                        isError = form.fieldErrors.containsKey("inventory_item_id"),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .testTag("t06_adj_item_dropdown")
                    )
                    ExposedDropdownMenu(
                        expanded = itemDropdownExpanded,
                        onDismissRequest = { itemDropdownExpanded = false },
                        containerColor = posDropdownMenuContainerColor(),
                        border = posDropdownMenuBorder(),
                        modifier = Modifier.testTag("t06_adj_item_dropdown_menu")
                    ) {
                        selectableItems.forEach { item ->
                            val isSelected = item.id.value == form.inventoryItemId
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "${item.itemName} • ${inventoryCategoryLabel(item.inventoryCategory)}",
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                },
                                trailingIcon = if (isSelected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Item terpilih"
                                        )
                                    }
                                } else {
                                    null
                                },
                                colors = posDropdownItemColors(selected = isSelected),
                                modifier = Modifier
                                    .background(if (isSelected) posDropdownItemSelectedContainerColor() else Color.Transparent)
                                    .testTag("t06_adj_item_option_${item.id.value}"),
                                onClick = {
                                    onSelectItem(item)
                                    itemDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val outSelected = form.direction == StockAdjustmentDirection.OUT
                    FilterChip(
                        selected = outSelected,
                        onClick = { onSelectDirection(StockAdjustmentDirection.OUT) },
                        label = { Text("OUT (Keluar FIFO)") },
                        colors = posFilterChipColors(),
                        border = posFilterChipBorder(outSelected),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("t06_adj_dir_out")
                    )
                    val inSelected = form.direction == StockAdjustmentDirection.IN
                    FilterChip(
                        selected = inSelected,
                        onClick = { onSelectDirection(StockAdjustmentDirection.IN) },
                        label = { Text("IN (Masuk Modal)") },
                        colors = posFilterChipColors(),
                        border = posFilterChipBorder(inSelected),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("t06_adj_dir_in")
                    )
                }

                Text(text = "Kategori Penyebab", style = MaterialTheme.typography.labelLarge)
                val validCategories = StockAdjustmentCategory.entries.filter { it.supportsDirection(form.direction) }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    validCategories.forEach { category ->
                        val selected = form.category == category
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectCategory(category) },
                            label = { Text(stockCategoryLabel(category)) },
                            colors = posFilterChipColors(),
                            border = posFilterChipBorder(selected),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t06_adj_cat_${category.name.lowercase()}")
                        )
                    }
                }
                if (form.direction == StockAdjustmentDirection.IN) {
                    Text(
                        text = "Penyesuaian IN hanya mendukung kategori Salah Catat atau Lainnya.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedTextField(
                    value = form.quantityRaw,
                    onValueChange = { onUpdateFields(it.filter(Char::isDigit), null, null, null) },
                    label = { Text("Kuantitas ($unitSuffix)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    isError = form.fieldErrors.containsKey("quantity"),
                    supportingText = {
                        val err = form.fieldErrors["quantity"]
                        if (err != null) {
                            Text(err)
                        } else {
                            val after = form.projectedBalanceAfter
                            val balanceText = if (after != null) {
                                "Saldo saat ini: ${form.currentRemainingQuantity} $unitSuffix → Proyeksi sesudah: $after $unitSuffix"
                            } else {
                                "Saldo saat ini: ${form.currentRemainingQuantity} $unitSuffix"
                            }
                            Text(balanceText)
                        }
                    },
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t06_adj_qty_input")
                )

                if (form.direction == StockAdjustmentDirection.IN) {
                    OutlinedTextField(
                        value = form.acquisitionCostTotalRaw,
                        onValueChange = { onUpdateFields(null, it.filter(Char::isDigit), null, null) },
                        label = { Text("Total Nilai Modal Rupiah (> 0, Wajib)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        isError = form.fieldErrors.containsKey("acquisition_cost_total"),
                        supportingText = {
                            val err = form.fieldErrors["acquisition_cost_total"]
                            val unitScaled = form.previewInUnitCostScaled
                            when {
                                err != null -> Text(err)
                                unitScaled != null -> Text("Modal satuan batch baru: ${formatUnitCostScaledIdr(unitScaled, form.unitType)}")
                                else -> Text("Membentuk batch IN baru langsung dari penyesuaian stok.")
                            }
                        },
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("t06_adj_cost_input")
                    )
                } else {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = posInfoSoftContainerColor(),
                        border = BorderStroke(1.dp, posInfoBorderColor()),
                        modifier = Modifier.testTag("t06_adj_out_fifo_info")
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(imageVector = Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Penyesuaian OUT memakai biaya FIFO batch tertua secara otomatis tanpa input nilai modal.",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = form.reasonDetailRaw,
                    onValueChange = { onUpdateFields(null, null, it, null) },
                    label = { Text("Detail Alasan Penyesuaian (Wajib)") },
                    isError = form.fieldErrors.containsKey("reason_detail"),
                    supportingText = form.fieldErrors["reason_detail"]?.let { err -> { Text(err) } },
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t06_adj_reason_input")
                )

                OutlinedTextField(
                    value = form.ownerPinRaw,
                    onValueChange = { onUpdateFields(null, null, null, it.filter(Char::isDigit)) },
                    label = { Text("PIN Pemilik / OWNER (Wajib)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    isError = form.fieldErrors.containsKey("owner_pin"),
                    supportingText = form.fieldErrors["owner_pin"]?.let { err -> { Text(err) } },
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t06_adj_owner_pin_input")
                )

                Text(
                    text = "Waktu transaksi dicatat otomatis dari waktu sistem saat ini.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onSubmit,
                enabled = selectableItems.isNotEmpty() && !isSubmitting,
                colors = posPrimaryButtonColors(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t06_adj_submit_button")
            ) {
                Text(if (isSubmitting) "Memproses..." else "Simpan Penyesuaian")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSubmitting,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Batal")
            }
        }
    )
}
