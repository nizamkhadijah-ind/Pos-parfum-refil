package com.sumberbarokah.posparfumrefill.presentation.t06

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryItemRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.StockAdjustmentCategory
import com.sumberbarokah.posparfumrefill.domain.inventory.StockAdjustmentDirection
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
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
import com.sumberbarokah.posparfumrefill.presentation.theme.posErrorInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipBorder
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posInfoBorderColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posInfoSoftContainerColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posOutlinedTextFieldColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posPrimaryButtonColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posSuccessInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posWarningInkColor

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun StockAdjustmentScreen(
    state: T06InventoryUiState,
    isWide: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onSelectItem: (InventoryItemRecord) -> Unit,
    onSelectDirection: (StockAdjustmentDirection) -> Unit,
    onSelectCategory: (StockAdjustmentCategory) -> Unit,
    onUpdateFields: (qty: String?, cost: String?, reason: String?, ownerPin: String?) -> Unit,
    onReview: () -> Unit,
    onBackToEdit: () -> Unit,
    onSubmitConfirm: () -> Unit,
    onStartNewAdjustment: () -> Unit,
    onRefresh: () -> Unit,
    onDismissBanner: () -> Unit,
    onDismissSuccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeItems = remember(state.activeItems) { state.activeItems.filter { it.isActive } }
    val form = state.adjustmentForm
    val fieldColors = posOutlinedTextFieldColors()
    val chipColors = posFilterChipColors()
    var itemDropdownExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("t06_stock_adjustment_screen"),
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

            state.lastAdjustmentSuccess?.let { summary ->
                val unit = unitTypeShortLabel(summary.unitType).uppercase()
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
                                contentDescription = "Penyesuaian berhasil",
                                tint = posSuccessInkColor()
                            )
                            Text(
                                text = "Penyesuaian ${summary.direction.name}: ${summary.itemName}",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f)
                            )
                            T05StatusChip(text = "${summary.quantity} $unit", severity = MessageSeverity.SUCCESS)
                        }
                        Text(
                            text = "Saldo: ${summary.balanceBefore} → ${summary.balanceAfter} $unit • Total biaya/HPP: ${formatRupiahIdr(summary.totalCostIdr)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onStartNewAdjustment,
                                colors = posPrimaryButtonColors(),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("t06_adj_new_button")
                            ) {
                                Icon(imageVector = Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Buat Penyesuaian Baru")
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
                            text = "Penyesuaian Stok",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Khusus Pemilik (OWNER). Pilih item yang sudah terdaftar untuk koreksi stok masuk (IN) bermodal atau keluar (OUT) FIFO. Setiap penyesuaian tercatat di ledger append-only.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("t06_adj_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Muat ulang data penyesuaian stok"
                        )
                    }
                }

                when {
                    activeItems.isEmpty() -> {
                        T05EmptyStateCard(
                            title = "Belum Ada Item Inventori Terdaftar",
                            subtitle = "Penyesuaian stok hanya berlaku untuk item yang sudah terdaftar di toko. Buat item melalui Katalog atau Manajemen Stok → Tambah Stok terlebih dahulu.",
                            testTag = "t06_adj_no_items"
                        )
                    }
                    form == null -> {
                        Button(
                            onClick = onStartNewAdjustment,
                            colors = posPrimaryButtonColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("t06_adj_start_button")
                        ) {
                            Icon(imageVector = Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Catat Penyesuaian Stok Baru")
                        }
                    }
                    form.showConfirmation -> {
                        val unitUpper = unitTypeShortLabel(form.unitType).uppercase()
                        Text(
                            text = "Ringkasan Konfirmasi Penyesuaian",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = posInfoSoftContainerColor(),
                            border = BorderStroke(1.dp, posInfoBorderColor()),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("t06_adj_confirmation_summary")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Item: ${form.itemName} ($unitUpper)",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = "Arah: ${if (form.direction == StockAdjustmentDirection.IN) "IN (Stok Masuk)" else "OUT (Stok Keluar FIFO)"}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = "Kategori Alasan: ${stockCategoryLabel(form.category)}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = "Alasan: ${form.reasonDetailRaw.trim()}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                T05SubtleDivider()
                                Text(
                                    text = "Saldo Saat Ini: ${form.currentRemainingQuantity} $unitUpper",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = "Perubahan: ${if (form.direction == StockAdjustmentDirection.IN) "+" else "-"}${form.quantityRaw.trim()} $unitUpper",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                                form.projectedBalanceAfter?.let { after ->
                                    Text(
                                        text = "Saldo Setelah Penyesuaian: $after $unitUpper",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (after >= 0) posSuccessInkColor() else posErrorInkColor()
                                    )
                                }
                                if (form.direction == StockAdjustmentDirection.IN) {
                                    val cost = form.parsedCost ?: 0L
                                    Text(
                                        text = "Total Biaya Perolehan Batch Baru: ${formatRupiahIdr(cost)}",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = posSuccessInkColor()
                                    )
                                    form.previewInUnitCostScaled?.let { scaled ->
                                        Text(
                                            text = "Estimasi HPP/unit batch baru: ${formatUnitCostScaledIdr(scaled, form.unitType)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "Biaya/HPP keluar akan dihitung otomatis menggunakan FIFO dari batch tertua.",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = posWarningInkColor()
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Penyesuaian bersifat permanen di ledger append-only dan tidak membuat transaksi pembelian palsu.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onBackToEdit,
                                enabled = !state.isSubmitting,
                                modifier = Modifier
                                    .weight(0.4f)
                                    .heightIn(min = 48.dp)
                                    .testTag("t06_adj_back_edit_button")
                            ) {
                                Text("Ubah Input")
                            }
                            Button(
                                onClick = onSubmitConfirm,
                                enabled = !state.isSubmitting,
                                colors = posPrimaryButtonColors(),
                                modifier = Modifier
                                    .weight(0.6f)
                                    .heightIn(min = 48.dp)
                                    .testTag("t06_adj_submit_button")
                            ) {
                                Text(if (state.isSubmitting) "Menyimpan..." else "Konfirmasi Simpan")
                            }
                        }
                    }
                    else -> {
                        val unitUpper = unitTypeShortLabel(form.unitType).uppercase()
                        val filteredItems = remember(activeItems, form.searchQuery) {
                            val q = form.searchQuery.trim()
                            if (q.isEmpty()) activeItems else activeItems.filter { it.itemName.contains(q, ignoreCase = true) }
                        }

                        Text(
                            text = "1. Cari & Pilih Item Terdaftar",
                            style = MaterialTheme.typography.labelLarge
                        )

                        OutlinedTextField(
                            value = form.searchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = { Text("Cari nama item inventori...") },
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
                                .testTag("t06_adj_item_search_input")
                        )

                        ExposedDropdownMenuBox(
                            expanded = itemDropdownExpanded,
                            onExpandedChange = { itemDropdownExpanded = !itemDropdownExpanded }
                        ) {
                            OutlinedTextField(
                                value = if (form.itemName.isBlank()) {
                                    "Pilih item inventori terdaftar"
                                } else {
                                    "${form.itemName} ($unitUpper)"
                                },
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Item Inventori") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = itemDropdownExpanded) },
                                isError = form.fieldErrors.containsKey("inventory_item_id"),
                                supportingText = form.fieldErrors["inventory_item_id"]?.let { err -> { Text(err) } },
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
                                if (filteredItems.isEmpty()) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "Tidak ada item cocok dengan \"${form.searchQuery.trim()}\".",
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        },
                                        enabled = false,
                                        onClick = {}
                                    )
                                } else {
                                    filteredItems.take(50).forEach { item ->
                                        val isSelected = item.id.value == form.inventoryItemId
                                        val bal = state.balances.firstOrNull { it.item.id == item.id }?.totalRemainingQuantity ?: 0
                                        val itemUnit = unitTypeShortLabel(item.unitType).uppercase()
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "${item.itemName} • ${inventoryCategoryLabel(item.inventoryCategory)} (Saldo: $bal $itemUnit)",
                                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                                )
                                            },
                                            trailingIcon = if (isSelected) {
                                                { Icon(imageVector = Icons.Rounded.Check, contentDescription = "Item terpilih") }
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
                        }

                        if (filteredItems.isEmpty()) {
                            Text(
                                text = "Tidak ditemukan item \"${form.searchQuery.trim()}\". Penyesuaian stok tidak dapat membuat item baru.",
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

                        if (!form.inventoryItemId.isNullOrBlank()) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = posInfoSoftContainerColor(),
                                border = BorderStroke(1.dp, posInfoBorderColor())
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "Saldo Saat Ini",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "${form.currentRemainingQuantity} $unitUpper",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            modifier = Modifier.testTag("t06_adj_current_balance")
                                        )
                                    }
                                    T05StatusChip(
                                        text = "Satuan Tetap: $unitUpper",
                                        severity = MessageSeverity.INFO
                                    )
                                }
                            }
                        }

                        Text(text = "2. Pilih Arah Penyesuaian", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                StockAdjustmentDirection.OUT to "OUT (Kurangi Stok)",
                                StockAdjustmentDirection.IN to "IN (Tambah Stok)"
                            ).forEach { (dir, label) ->
                                val selected = form.direction == dir
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectDirection(dir) },
                                    label = { Text(label) },
                                    colors = chipColors,
                                    border = posFilterChipBorder(selected),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("t06_adj_dir_${dir.name.lowercase()}")
                                )
                            }
                        }

                        Text(text = "3. Kategori Alasan", style = MaterialTheme.typography.labelLarge)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StockAdjustmentCategory.entries.forEach { cat ->
                                val allowed = cat.supportsDirection(form.direction)
                                val selected = form.category == cat
                                FilterChip(
                                    selected = selected,
                                    enabled = allowed,
                                    onClick = { onSelectCategory(cat) },
                                    label = { Text(stockCategoryLabel(cat)) },
                                    colors = chipColors,
                                    border = posFilterChipBorder(selected, allowed),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("t06_adj_cat_${cat.name.lowercase()}")
                                )
                            }
                        }
                        if (form.direction == StockAdjustmentDirection.IN) {
                            Text(
                                text = "DAMAGED / LOST / EXPIRED hanya berlaku untuk stok keluar (OUT).",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        OutlinedTextField(
                            value = form.quantityRaw,
                            onValueChange = { onUpdateFields(it.filter(Char::isDigit), null, null, null) },
                            label = { Text("Kuantitas ($unitUpper)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            isError = form.fieldErrors.containsKey("quantity"),
                            supportingText = {
                                val err = form.fieldErrors["quantity"]
                                if (err != null) {
                                    Text(err)
                                } else {
                                    form.projectedBalanceAfter?.let { after ->
                                        val prefix = if (after < 0) "Peringatan: stok tidak boleh negatif! " else ""
                                        Text("${prefix}Proyeksi saldo: ${form.currentRemainingQuantity} → $after $unitUpper")
                                    }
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
                                label = { Text("Total Biaya Perolehan (Rp) *") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                isError = form.fieldErrors.containsKey("acquisition_cost_total"),
                                supportingText = {
                                    val err = form.fieldErrors["acquisition_cost_total"]
                                    if (err != null) {
                                        Text(err)
                                    } else {
                                        val preview = form.previewInUnitCostScaled?.let {
                                            "Estimasi modal batch baru: ${formatUnitCostScaledIdr(it, form.unitType)}"
                                        } ?: "Wajib > 0 untuk membentuk batch baru tanpa membuat pembelian palsu."
                                        Text(preview)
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
                                color = posWarningInkColor().copy(alpha = 0.10f),
                                border = BorderStroke(1.dp, posWarningInkColor().copy(alpha = 0.40f))
                            ) {
                                Text(
                                    text = "Pengurangan stok OUT akan memotong batch tertua secara FIFO dan menghitung HPP otomatis.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = posWarningInkColor(),
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        OutlinedTextField(
                            value = form.reasonDetailRaw,
                            onValueChange = { onUpdateFields(null, null, it, null) },
                            label = { Text("Detail Alasan Penyesuaian *") },
                            maxLines = 2,
                            isError = form.fieldErrors.containsKey("reason_detail"),
                            supportingText = form.fieldErrors["reason_detail"]?.let { err -> { Text(err) } },
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("t06_adj_reason_input")
                        )

                        OutlinedTextField(
                            value = form.ownerPinRaw,
                            onValueChange = { onUpdateFields(null, null, null, it.filter(Char::isDigit).take(12)) },
                            label = { Text("PIN Pemilik (OWNER) *") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            isError = form.fieldErrors.containsKey("owner_pin"),
                            supportingText = form.fieldErrors["owner_pin"]?.let { err -> { Text(err) } },
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("t06_adj_pin_input")
                        )

                        Button(
                            onClick = onReview,
                            enabled = !state.isSubmitting,
                            colors = posPrimaryButtonColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("t06_adj_review_button")
                        ) {
                            Text("Tinjau Ringkasan Penyesuaian")
                        }
                    }
                }
            }

            Text(
                text = "Riwayat Penyesuaian Stok",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 4.dp)
            )

            if (state.adjustmentHistory.isEmpty()) {
                T05EmptyStateCard(
                    title = "Belum Ada Riwayat Penyesuaian",
                    subtitle = "Penyesuaian stok masuk (IN) bermodal maupun keluar (OUT) FIFO akan tercatat di sini secara append-only.",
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
                        unitLabel = unitTypeShortLabel(itemUnits[itemId] ?: UnitType.ML)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
