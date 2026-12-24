package com.sumberbarokah.posparfumrefill.presentation.t06

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingCart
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.domain.catalog.CreateMasterInventoryItemUseCase
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryCategory
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryItemRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryCostConstants
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseListItem
import com.sumberbarokah.posparfumrefill.domain.inventory.SupplierSummary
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PurchaseReceiptsScreen(
    state: T06InventoryUiState,
    isWide: Boolean,
    onOpenPurchaseForm: () -> Unit,
    onOpenPurchaseDetail: (String) -> Unit,
    onRefresh: () -> Unit,
    onDismissBanner: () -> Unit,
    onDismissSuccess: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenAddAlcohol: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("t06_purchases_screen"),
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
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t06_purchase_success_card"),
                    shape = MaterialTheme.shapes.large,
                    color = PosSuccess.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, PosSuccess.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Pembelian berhasil",
                                tint = posSuccessInkColor()
                            )
                            Text(
                                text = "Pembelian Tercatat: ${summary.purchaseNumber}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            T05StatusChip(text = summary.status, severity = MessageSeverity.SUCCESS)
                        }
                        Text(
                            text = "${summary.lineCount} baris item diterima • Total biaya perolehan ${formatRupiahIdr(summary.grandTotalAcquisitionCost)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    onDismissSuccess()
                                    onOpenPurchaseDetail(summary.purchaseId)
                                },
                                colors = posPrimaryButtonColors(),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("t06_purchase_success_detail_button")
                            ) {
                                Text("Lihat Detail Nota")
                            }
                            TextButton(
                                onClick = onDismissSuccess,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Tutup")
                            }
                        }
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
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Manajemen Stok untuk nota pembelian & penerimaan stok multi-item. Biaya tambahan dialokasikan proporsional ke tiap batch FIFO.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("t06_refresh_purchases_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Muat ulang daftar pembelian"
                        )
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    T05StatusChip(text = "${state.purchases.size} Nota", severity = MessageSeverity.INFO)
                    val totalSpent = state.purchases.sumOf { it.totalEffectiveAcquisitionCost }
                    T05StatusChip(
                        text = "Nilai Efektif: ${formatRupiahIdr(totalSpent)}",
                        severity = MessageSeverity.SUCCESS
                    )
                }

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
                    Text("Catat Pembelian & Terima Stok")
                }

                if (onOpenAddAlcohol != null) {
                    OutlinedButton(
                        onClick = onOpenAddAlcohol,
                        enabled = !state.isSubmitting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("t06_open_add_alcohol_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tambah Master Item (Alkohol/DPG/Fixative/Lainnya)")
                    }
                }
            }

            when {
                state.isLoading && state.purchases.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.testTag("t06_purchases_loading"))
                    }
                }
                state.purchaseError != null && state.purchases.isEmpty() -> {
                    T05EmptyStateCard(
                        title = "Gagal Memuat Riwayat Pembelian",
                        subtitle = state.purchaseError,
                        testTag = "t06_purchases_error",
                        action = {
                            OutlinedButton(
                                onClick = onRefresh,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Coba Lagi")
                            }
                        }
                    )
                }
                state.purchases.isEmpty() -> {
                    T05EmptyStateCard(
                        title = "Belum Ada Nota Pembelian",
                        subtitle = "Catat penerimaan pembelian bibit parfum, alkohol, botol, atau aksesori untuk membentuk batch stok FIFO.",
                        testTag = "t06_purchases_empty",
                        action = {
                            Button(
                                onClick = onOpenPurchaseForm,
                                colors = posPrimaryButtonColors(),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("t06_empty_add_purchase_button")
                            ) {
                                Text("Catat Pembelian Pertama")
                            }
                        }
                    )
                }
                else -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        state.purchases.forEach { item ->
                            PurchaseHistoryCard(
                                item = item,
                                onClick = { onOpenPurchaseDetail(item.purchase.id) }
                            )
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
private fun PurchaseHistoryCard(
    item: PurchaseListItem,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("t06_purchase_card_${item.purchase.id}"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ShoppingCart,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = item.purchase.purchaseNumber,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    T05StatusChip(
                        text = item.purchase.status,
                        severity = if (item.purchase.status == InventoryCostConstants.PURCHASE_STATUS_POSTED) {
                            MessageSeverity.SUCCESS
                        } else {
                            MessageSeverity.INFO
                        }
                    )
                    if (item.appliedCorrectionCount > 0) {
                        T05StatusChip(
                            text = "${item.appliedCorrectionCount} Koreksi",
                            severity = MessageSeverity.WARNING
                        )
                    }
                    if (item.rejectedCorrectionCount > 0) {
                        T05StatusChip(
                            text = "${item.rejectedCorrectionCount} Ditolak",
                            severity = MessageSeverity.ERROR
                        )
                    }
                }
            }

            Text(
                text = "${formatEpochMillisId(item.purchase.purchaseAtEpochMillis)} • ${item.effectiveSupplierNameSnapshot ?: "Tanpa Supplier"}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${item.lineCount} baris: ${item.itemSummary}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            T05SubtleDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Biaya Perolehan Awal",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatRupiahIdr(item.totalInitialAcquisitionCost),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Nilai Perolehan Efektif",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatRupiahIdr(item.totalEffectiveAcquisitionCost),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = posSuccessInkColor()
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun PurchaseFormDialog(
    form: PurchaseFormState,
    activeItems: List<InventoryItemRecord>,
    suppliers: List<SupplierSummary>,
    isSubmitting: Boolean,
    onUpdateHeader: (purchaseNumber: String?, additionalCost: String?, notes: String?, supplierSnapshot: String?) -> Unit,
    onSelectSupplier: (String?) -> Unit,
    onAddLine: () -> Unit,
    onRemoveLine: (String) -> Unit,
    onSelectLineItem: (String, InventoryItemRecord) -> Unit,
    onUpdateLineFields: (String, String?, String?) -> Unit,
    onReview: () -> Unit,
    onBackToEdit: () -> Unit,
    onSubmitConfirm: () -> Unit,
    onDismiss: () -> Unit,
    onOpenAddAlcohol: ((String?) -> Unit)? = null,
    onSelectLineType: ((String, PurchaseInventoryTypeFilter) -> Unit)? = null,
    onUpdateLineSearch: ((String, String) -> Unit)? = null,
    onOpenAddMasterItem: ((InventoryCategory, String?) -> Unit)? = null
) {
    BackHandler(enabled = true) {
        if (form.showConfirmation) onBackToEdit() else onDismiss()
    }

    val fieldColors = posOutlinedTextFieldColors()
    val selectableItems = remember(activeItems) { activeItems.filter { it.isActive } }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        containerColor = posElevatedSurfaceColor(),
        title = {
            Text(
                text = if (form.showConfirmation) "Konfirmasi Penerimaan Pembelian" else "Catat Nota Pembelian"
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .testTag("t06_purchase_form_dialog"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (form.showConfirmation) {
                    Text(
                        text = "Periksa ringkasan penerimaan sebelum disimpan. Nota yang sudah POSTED bersifat permanen (koreksi hanya via append-only).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Nomor Nota: ${form.purchaseNumberRaw.trim().ifEmpty { "(Otomatis oleh sistem)" }}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = "Supplier: ${form.supplierNameSnapshotRaw.trim().ifEmpty { "Tanpa Supplier" }}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (form.notesRaw.trim().isNotEmpty()) {
                                Text(
                                    text = "Catatan: ${form.notesRaw.trim()}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            T05SubtleDivider()
                            form.lines.forEach { line ->
                                val preview = form.preview.linePreviews[line.draftId]
                                Text(
                                    text = "${line.itemName}: ${line.quantityRaw.trim()} ${unitTypeShortLabel(line.unitType)}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                                if (preview != null) {
                                    Text(
                                        text = "Beli ${formatRupiahIdr(preview.purchasePriceTotal)} + Alokasi ${formatRupiahIdr(preview.allocatedAdditionalCost)} = Modal ${formatRupiahIdr(preview.acquisitionCostTotal)} (${formatUnitCostScaledIdr(preview.unitCostScaled, preview.unitType)})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            T05SubtleDivider()
                            Text(
                                text = "Total Harga Beli: ${formatRupiahIdr(form.preview.totalPurchasePrice)}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "Biaya Tambahan: ${formatRupiahIdr(form.preview.additionalCost)}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "Total Biaya Perolehan: ${formatRupiahIdr(form.preview.grandTotalAcquisitionCost)}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = posSuccessInkColor()
                            )
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = form.purchaseNumberRaw,
                        onValueChange = { onUpdateHeader(it, null, null, null) },
                        label = { Text("Nomor Nota Pembelian (Opsional)") },
                        placeholder = { Text("Kosongkan untuk otomatis PO-...") },
                        singleLine = true,
                        isError = form.fieldErrors.containsKey("purchase_number"),
                        supportingText = form.fieldErrors["purchase_number"]?.let { err -> { Text(err) } },
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("t06_purchase_number_input")
                    )

                    if (suppliers.isNotEmpty()) {
                        Text(
                            text = "Pilih Supplier Aktif (Opsional)",
                            style = MaterialTheme.typography.labelLarge
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = form.selectedSupplierId == null,
                                onClick = { onSelectSupplier(null) },
                                label = { Text("Manual / Tanpa") },
                                colors = posFilterChipColors(),
                                border = posFilterChipBorder(form.selectedSupplierId == null),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                            suppliers.forEach { supplier ->
                                val selected = form.selectedSupplierId == supplier.id
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectSupplier(supplier.id) },
                                    label = { Text(supplier.supplierName) },
                                    colors = posFilterChipColors(),
                                    border = posFilterChipBorder(selected),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("t06_supplier_chip_${supplier.id}")
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = form.supplierNameSnapshotRaw,
                        onValueChange = { onUpdateHeader(null, null, null, it) },
                        label = { Text("Nama Supplier (Opsional)") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("t06_purchase_supplier_input")
                    )

                    OutlinedTextField(
                        value = form.additionalCostRaw,
                        onValueChange = { onUpdateHeader(null, it.filter(Char::isDigit), null, null) },
                        label = { Text("Biaya Tambahan / Ongkir (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        isError = form.fieldErrors.containsKey("additional_cost") || form.preview.allocationError != null,
                        supportingText = {
                            val err = form.fieldErrors["additional_cost"] ?: form.preview.allocationError
                            if (err != null) Text(err) else Text("Dialokasikan proporsional ke seluruh baris.")
                        },
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("t06_purchase_additional_cost_input")
                    )

                    OutlinedTextField(
                        value = form.notesRaw,
                        onValueChange = { onUpdateHeader(null, null, it, null) },
                        label = { Text("Catatan Nota (Opsional)") },
                        maxLines = 2,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("t06_purchase_notes_input")
                    )

                    Text(
                        text = "Daftar Item Diterima",
                        style = MaterialTheme.typography.titleMedium
                    )

                    form.lines.forEachIndexed { index, line ->
                        PurchaseLineEditorCard(
                            index = index,
                            line = line,
                            preview = form.preview.linePreviews[line.draftId],
                            selectableItems = selectableItems,
                            canRemove = form.lines.size > 1,
                            itemError = form.fieldErrors["${line.draftId}_item"],
                            qtyError = form.fieldErrors["${line.draftId}_qty"],
                            priceError = form.fieldErrors["${line.draftId}_price"],
                            onSelectType = { type -> onSelectLineType?.invoke(line.draftId, type) },
                            onSearchChange = { query -> onUpdateLineSearch?.invoke(line.draftId, query) },
                            onSelectItem = { onSelectLineItem(line.draftId, it) },
                            onQuantityChange = { onUpdateLineFields(line.draftId, it, null) },
                            onPriceChange = { onUpdateLineFields(line.draftId, null, it) },
                            onCreateMasterItem = when {
                                !line.inventoryTypeFilter.canCreateMasterItem -> null
                                onOpenAddMasterItem != null -> {
                                    { onOpenAddMasterItem(line.inventoryTypeFilter.category, line.draftId) }
                                }
                                line.inventoryTypeFilter == PurchaseInventoryTypeFilter.ALCOHOL && onOpenAddAlcohol != null -> {
                                    { onOpenAddAlcohol(line.draftId) }
                                }
                                else -> null
                            },
                            onRemove = { onRemoveLine(line.draftId) }
                        )
                    }

                    OutlinedButton(
                        onClick = onAddLine,
                        enabled = !isSubmitting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("t06_purchase_add_line_button")
                    ) {
                        Icon(imageVector = Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tambah Baris Item")
                    }

                    if (onOpenAddMasterItem != null || onOpenAddAlcohol != null) {
                        OutlinedButton(
                            onClick = {
                                val targetLine = form.lines.lastOrNull()
                                val targetCategory = if (targetLine?.inventoryTypeFilter?.canCreateMasterItem == true) {
                                    targetLine.inventoryTypeFilter.category
                                } else {
                                    InventoryCategory.ALCOHOL
                                }
                                if (onOpenAddMasterItem != null) {
                                    onOpenAddMasterItem(targetCategory, targetLine?.draftId)
                                } else {
                                    onOpenAddAlcohol?.invoke(targetLine?.draftId)
                                }
                            },
                            enabled = !isSubmitting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("t06_purchase_add_alcohol_button")
                        ) {
                            Icon(imageVector = Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Buat Master Item Baru")
                        }
                    }

                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Pratinjau Alokasi Biaya",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                text = "Total Harga Beli: ${formatRupiahIdr(form.preview.totalPurchasePrice)}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "Total Biaya Tambahan: ${formatRupiahIdr(form.preview.additionalCost)}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "Grand Total Perolehan: ${formatRupiahIdr(form.preview.grandTotalAcquisitionCost)}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = posSuccessInkColor()
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (form.showConfirmation) {
                Button(
                    onClick = onSubmitConfirm,
                    enabled = !isSubmitting,
                    colors = posPrimaryButtonColors(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("t06_purchase_submit_button")
                ) {
                    Text(if (isSubmitting) "Menyimpan..." else "Konfirmasi Simpan Pembelian")
                }
            } else {
                Button(
                    onClick = onReview,
                    enabled = !isSubmitting,
                    colors = posPrimaryButtonColors(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("t06_purchase_review_button")
                ) {
                    Text("Tinjau & Konfirmasi")
                }
            }
        },
        dismissButton = {
            if (form.showConfirmation) {
                TextButton(
                    onClick = onBackToEdit,
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("t06_purchase_back_edit_button")
                ) {
                    Text("Ubah Input")
                }
            } else {
                TextButton(
                    onClick = onDismiss,
                    enabled = !isSubmitting,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Batal")
                }
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun PurchaseLineEditorCard(
    index: Int,
    line: PurchaseFormLineDraft,
    preview: PurchaseLinePreview?,
    selectableItems: List<InventoryItemRecord>,
    canRemove: Boolean,
    itemError: String?,
    qtyError: String?,
    priceError: String?,
    onSelectType: (PurchaseInventoryTypeFilter) -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectItem: (InventoryItemRecord) -> Unit,
    onQuantityChange: (String) -> Unit,
    onPriceChange: (String) -> Unit,
    onCreateMasterItem: (() -> Unit)?,
    onRemove: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val fieldColors = posOutlinedTextFieldColors()
    val chipColors = posFilterChipColors()
    val typeFilter = line.inventoryTypeFilter
    val lockedUnitLabel = unitTypeShortLabel(typeFilter.lockedUnit).uppercase()

    val itemsInType = remember(selectableItems, typeFilter) {
        selectableItems.filter { it.inventoryCategory == typeFilter.category }
    }
    val filteredItems = remember(itemsInType, line.searchQuery) {
        val q = line.searchQuery.trim()
        if (q.isEmpty()) itemsInType else itemsInType.filter { it.itemName.contains(q, ignoreCase = true) }
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Baris #${index + 1}",
                        style = MaterialTheme.typography.labelLarge
                    )
                    T05StatusChip(
                        text = "Satuan: $lockedUnitLabel",
                        severity = MessageSeverity.INFO
                    )
                }
                if (canRemove) {
                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier.testTag("t06_purchase_remove_line_$index")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Hapus baris pembelian",
                            tint = posErrorInkColor()
                        )
                    }
                }
            }

            Text(
                text = "1. Pilih Jenis Inventori",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PurchaseInventoryTypeFilter.entries.forEach { option ->
                    val selected = option == typeFilter
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectType(option) },
                        label = { Text(option.label) },
                        colors = chipColors,
                        border = posFilterChipBorder(selected = selected),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("t06_purchase_line_${index}_type_${option.name.lowercase()}")
                    )
                }
            }

            Text(
                text = if (typeFilter == PurchaseInventoryTypeFilter.BIBIT_PARFUM) {
                    "2. Cari Aroma dari Katalog Toko (satuan otomatis ML)"
                } else {
                    "2. Cari Master Item ${typeFilter.label} (satuan otomatis $lockedUnitLabel)"
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = line.searchQuery,
                onValueChange = onSearchChange,
                placeholder = {
                    Text(
                        if (typeFilter == PurchaseInventoryTypeFilter.BIBIT_PARFUM) {
                            "Cari aroma parfum..."
                        } else {
                            "Cari ${typeFilter.label.lowercase()}..."
                        }
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Cari item",
                        modifier = Modifier.size(18.dp)
                    )
                },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("t06_purchase_line_search_$index")
            )

            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { expanded = !expanded }
            ) {
                OutlinedTextField(
                    value = if (line.itemName.isBlank()) {
                        "Pilih ${typeFilter.label}"
                    } else {
                        "${line.itemName} ($lockedUnitLabel)"
                    },
                    onValueChange = {},
                    readOnly = true,
                    label = {
                        Text(
                            if (typeFilter == PurchaseInventoryTypeFilter.BIBIT_PARFUM) {
                                "Aroma Terpilih"
                            } else {
                                "Master Item Terpilih"
                            }
                        )
                    },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    isError = itemError != null,
                    supportingText = itemError?.let { err -> { Text(err) } },
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .testTag("t06_purchase_line_item_$index")
                )
                ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    containerColor = posDropdownMenuContainerColor(),
                    border = posDropdownMenuBorder(),
                    modifier = Modifier.testTag("t06_purchase_line_dropdown_menu_$index")
                ) {
                    if (filteredItems.isEmpty()) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (itemsInType.isEmpty()) {
                                        if (typeFilter == PurchaseInventoryTypeFilter.BIBIT_PARFUM) {
                                            "Belum ada aroma bibit aktif di katalog toko."
                                        } else {
                                            "Belum ada master item ${typeFilter.label}. Buat terlebih dahulu."
                                        }
                                    } else {
                                        "Tidak ada item cocok dengan \"${line.searchQuery.trim()}\"."
                                    },
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            enabled = false,
                            onClick = {}
                        )
                    } else {
                        filteredItems.take(50).forEach { item ->
                            val isSelected = item.id.value == line.inventoryItemId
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
                                    .testTag("t06_purchase_line_${index}_option_${item.id.value}"),
                                onClick = {
                                    onSelectItem(item)
                                    expanded = false
                                }
                            )
                        }
                    }
                }
            }

            if (itemsInType.isEmpty()) {
                Text(
                    text = if (typeFilter == PurchaseInventoryTypeFilter.BIBIT_PARFUM) {
                        "Belum ada bibit parfum di katalog toko. Aktifkan aroma dari Katalog Pusat atau tambah di menu Katalog terlebih dahulu."
                    } else {
                        "Belum ada Master Item kategori ${typeFilter.label}. Buat Master Item terlebih dahulu sebelum memilih."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (filteredItems.isEmpty()) {
                Text(
                    text = "Tidak ditemukan item \"${line.searchQuery.trim()}\" pada kategori ${typeFilter.label}.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (filteredItems.size > 50) {
                Text(
                    text = "Menampilkan 50 dari ${filteredItems.size} item. Persempit kata kunci pencarian.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (onCreateMasterItem != null) {
                OutlinedButton(
                    onClick = onCreateMasterItem,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("t06_purchase_line_${index}_create_master_button")
                ) {
                    Icon(imageVector = Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Buat Master Item ${typeFilter.label} ($lockedUnitLabel)")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = line.quantityRaw,
                    onValueChange = { onQuantityChange(it.filter(Char::isDigit)) },
                    label = { Text("Qty ($lockedUnitLabel)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    isError = qtyError != null,
                    supportingText = qtyError?.let { err -> { Text(err) } },
                    colors = fieldColors,
                    modifier = Modifier
                        .weight(0.42f)
                        .testTag("t06_purchase_line_qty_$index")
                )
                OutlinedTextField(
                    value = line.purchasePriceTotalRaw,
                    onValueChange = { onPriceChange(it.filter(Char::isDigit)) },
                    label = { Text("Harga Beli (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    isError = priceError != null,
                    supportingText = priceError?.let { err -> { Text(err) } },
                    colors = fieldColors,
                    modifier = Modifier
                        .weight(0.58f)
                        .testTag("t06_purchase_line_price_$index")
                )
            }

            if (preview != null) {
                Text(
                    text = "Alokasi ongkir: +${formatRupiahIdr(preview.allocatedAdditionalCost)} • Modal batch: ${formatRupiahIdr(preview.acquisitionCostTotal)} • ${formatUnitCostScaledIdr(preview.unitCostScaled, preview.unitType)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = posSuccessInkColor()
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AddAlcoholItemDialog(
    form: AlcoholItemFormState,
    isSubmitting: Boolean,
    onNameChange: (String) -> Unit,
    onCategoryChange: ((InventoryCategory) -> Unit)? = null,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(enabled = true) { if (!isSubmitting) onDismiss() }

    val displayName = CreateMasterInventoryItemUseCase.categoryDisplayName(form.category)
    val unitUpper = unitTypeShortLabel(form.lockedUnit).uppercase()
    val placeholderText = when (form.category) {
        InventoryCategory.ALCOHOL -> "Contoh: Alkohol 96%, Alkohol Food Grade"
        InventoryCategory.DPG -> "Contoh: DPG A, DPG B"
        InventoryCategory.FIXATIVE -> "Contoh: Fixative A"
        InventoryCategory.OTHER -> "Contoh: Botol 30 ML, Spray, Tutup Botol"
        else -> "Nama item"
    }
    val masterOptions = listOf(
        InventoryCategory.ALCOHOL to "Alkohol",
        InventoryCategory.DPG to "DPG",
        InventoryCategory.FIXATIVE to "Fixative",
        InventoryCategory.OTHER to "Lainnya"
    )

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        containerColor = posElevatedSurfaceColor(),
        title = {
            Text(
                if (form.category == InventoryCategory.ALCOHOL) {
                    "Tambah Master Item Alkohol"
                } else {
                    "Tambah Master Item $displayName"
                }
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("t06_alcohol_form_dialog"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (onCategoryChange != null) {
                    Text(
                        text = "Kategori Master Item",
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        masterOptions.forEach { (cat, label) ->
                            val selected = form.category == cat
                            FilterChip(
                                selected = selected,
                                onClick = { onCategoryChange(cat) },
                                label = { Text(label) },
                                colors = posFilterChipColors(),
                                border = posFilterChipBorder(selected = selected),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("t06_master_cat_${cat.name.lowercase()}")
                            )
                        }
                    }
                }

                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = posInfoSoftContainerColor(),
                    border = BorderStroke(1.dp, posInfoBorderColor())
                ) {
                    Text(
                        text = "Satuan otomatis terkunci ke $unitUpper dan item dapat digunakan berulang kali di nota pembelian berikutnya tanpa membuat duplikat (stok awal 0).",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                OutlinedTextField(
                    value = form.nameRaw,
                    onValueChange = onNameChange,
                    label = { Text("Nama Item ${displayName.replaceFirstChar { it.uppercase() }} *") },
                    placeholder = { Text(placeholderText) },
                    singleLine = true,
                    isError = form.fieldError != null,
                    supportingText = {
                        Text(form.fieldError ?: "Nama wajib diisi dan tidak boleh duplikat dalam kategori sama.")
                    },
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t06_alcohol_name_input")
                )

                Text(
                    text = "Kategori: ${displayName.replaceFirstChar { it.uppercase() }} • Satuan Dasar: $unitUpper (otomatis) • Komponen Resep: ${if (form.isRecipeComponent) "Ya" else "Tidak"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onSubmit,
                enabled = !isSubmitting,
                colors = posPrimaryButtonColors(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t06_alcohol_submit_button")
            ) {
                Text(if (isSubmitting) "Menyimpan..." else "Simpan Master Item")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSubmitting,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t06_alcohol_cancel_button")
            ) {
                Text("Batal")
            }
        }
    )
}
