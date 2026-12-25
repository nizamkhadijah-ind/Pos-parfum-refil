package com.sumberbarokah.posparfumrefill.presentation.t18

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryItemRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.NonSaleStockOutCategory
import com.sumberbarokah.posparfumrefill.domain.inventory.nonsale.NonSaleStockOutRecord
import com.sumberbarokah.posparfumrefill.domain.stockopname.StockOpnameDetail
import com.sumberbarokah.posparfumrefill.presentation.t05.T05SubtleDivider
import com.sumberbarokah.posparfumrefill.presentation.theme.PosError
import com.sumberbarokah.posparfumrefill.presentation.theme.posDropdownItemColors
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

@Composable
internal fun CreateStockOpnameDialog(
    reason: String,
    isSubmitting: Boolean,
    onReasonChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = {
            Text(
                text = "Mulai Stock Opname Baru",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Saat dimulai, sistem menyimpan snapshot saldo resmi untuk seluruh item inventori aktif. Transaksi selama opname tetap aman dan direkonsiliasi saat persetujuan.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = onReasonChange,
                    label = { Text("Alasan / Jadwal Opname *") },
                    placeholder = { Text("Contoh: Opname akhir bulan Maret") },
                    singleLine = false,
                    minLines = 2,
                    maxLines = 4,
                    enabled = !isSubmitting,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t18_opname_create_reason_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !isSubmitting && reason.trim().isNotEmpty(),
                colors = posPrimaryButtonColors(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t18_opname_create_confirm_button")
            ) {
                Text(if (isSubmitting) "Memulai..." else "Mulai Opname")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSubmitting,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t18_opname_create_cancel_button")
            ) {
                Text("Batal")
            }
        }
    )
}

@Composable
internal fun ApproveStockOpnameDialog(
    detail: StockOpnameDetail,
    positiveCostInputs: Map<String, String>,
    approvalNote: String,
    ownerPin: String,
    isSubmitting: Boolean,
    onPositiveCostChange: (String, String) -> Unit,
    onNoteChange: (String) -> Unit,
    onPinChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val positiveLines = detail.lines.filter { (it.variance ?: 0) > 0 }
    val negativeLines = detail.lines.filter { (it.variance ?: 0) < 0 }
    val unchangedCount = detail.lines.count { (it.variance ?: 0) == 0 }
    val allPositiveCostsValid = positiveLines.all { line ->
        (positiveCostInputs[line.inventoryItemId.value]?.toLongOrNull() ?: 0L) > 0L
    }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = {
            Text(
                text = "Setujui Stock Opname",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = posInfoSoftContainerColor(),
                    border = BorderStroke(1.dp, posInfoBorderColor()),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Ringkasan Koreksi Ledger",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "Selisih lebih (IN): ${positiveLines.size} item",
                            style = MaterialTheme.typography.bodySmall,
                            color = posSuccessInkColor()
                        )
                        Text(
                            text = "Selisih kurang (OUT FIFO): ${negativeLines.size} item",
                            style = MaterialTheme.typography.bodySmall,
                            color = posWarningInkColor()
                        )
                        Text(
                            text = "Sesuai (tanpa koreksi): $unchangedCount item",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Pergerakan setelah batas waktu selesai hitung tetap dipertahankan.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (positiveLines.isNotEmpty()) {
                    Text(
                        text = "Total Nilai Modal Selisih Positif (Wajib > 0)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Untuk setiap selisih lebih (IN), OWNER wajib mengisi total nilai modal Rupiah positif. Sistem tidak mengisi HPP default.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    positiveLines.forEach { line ->
                        val itemId = line.inventoryItemId.value
                        val qtyPlus = line.variance ?: 0
                        OutlinedTextField(
                            value = positiveCostInputs[itemId].orEmpty(),
                            onValueChange = { onPositiveCostChange(itemId, it) },
                            label = {
                                Text(
                                    text = "${line.itemName} (+$qtyPlus ${line.unitType.name.lowercase()})",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            placeholder = { Text("Total modal Rupiah, mis. 50000") },
                            prefix = { Text("Rp ") },
                            singleLine = true,
                            enabled = !isSubmitting,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = posOutlinedTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("t18_opname_positive_cost_$itemId")
                        )
                    }
                    T05SubtleDivider()
                }

                OutlinedTextField(
                    value = approvalNote,
                    onValueChange = onNoteChange,
                    label = { Text("Catatan Persetujuan (Opsional)") },
                    singleLine = false,
                    maxLines = 3,
                    enabled = !isSubmitting,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t18_opname_approve_note_input")
                )

                OutlinedTextField(
                    value = ownerPin,
                    onValueChange = onPinChange,
                    label = { Text("PIN Pemilik (OWNER) *") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    enabled = !isSubmitting,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t18_opname_approve_pin_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !isSubmitting && allPositiveCostsValid && ownerPin.isNotBlank(),
                colors = posPrimaryButtonColors(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t18_opname_approve_confirm_button")
            ) {
                Text(if (isSubmitting) "Memposting..." else "Setujui & Posting")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSubmitting,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t18_opname_approve_cancel_button")
            ) {
                Text("Batal")
            }
        }
    )
}

@Composable
internal fun ReasonInputDialog(
    title: String,
    description: String,
    label: String,
    confirmLabel: String,
    reason: String,
    isSubmitting: Boolean,
    isDestructive: Boolean = true,
    inputTestTag: String,
    confirmTestTag: String,
    dismissTestTag: String,
    onReasonChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = {
            Text(text = title, style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = onReasonChange,
                    label = { Text(label) },
                    minLines = 2,
                    maxLines = 4,
                    enabled = !isSubmitting,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(inputTestTag)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !isSubmitting && reason.trim().isNotEmpty(),
                colors = if (isDestructive) {
                    ButtonDefaults.buttonColors(
                        containerColor = PosError,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                } else {
                    posPrimaryButtonColors()
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag(confirmTestTag)
            ) {
                Text(if (isSubmitting) "Memproses..." else confirmLabel)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSubmitting,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag(dismissTestTag)
            ) {
                Text("Batal")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun NonSaleStockOutFormDialog(
    items: List<InventoryItemRecord>,
    selectedItemId: String,
    quantityInput: String,
    selectedCategory: NonSaleStockOutCategory,
    reasonDetailInput: String,
    canApprove: Boolean,
    directApproveByOwner: Boolean,
    directApproveOwnerPin: String,
    isSubmitting: Boolean,
    onUpdateFields: (
        itemId: String?,
        qty: String?,
        category: NonSaleStockOutCategory?,
        reasonDetail: String?,
        directApprove: Boolean?,
        ownerPin: String?
    ) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedItem = items.firstOrNull { it.id.value == selectedItemId }
    val qtyValid = (quantityInput.toIntOrNull() ?: 0) > 0
    val pinOk = !directApproveByOwner || !canApprove || directApproveOwnerPin.isNotBlank()
    val canSubmit = !isSubmitting &&
        selectedItem != null &&
        qtyValid &&
        reasonDetailInput.trim().isNotEmpty() &&
        pinOk

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = {
            Text(
                text = if (canApprove) "Catat Pengeluaran Non-Penjualan" else "Ajukan Pengeluaran Non-Penjualan",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Pengeluaran ini mencatat ledger NON_SALE_OUT melalui alokasi FIFO tanpa membuat transaksi penjualan atau pembayaran.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { if (!isSubmitting) expanded = !expanded }
                ) {
                    OutlinedTextField(
                        value = selectedItem?.let { "${it.itemName} (${it.unitType.name.lowercase()})" } ?: "Pilih item inventori",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Item Inventori *") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        colors = posOutlinedTextFieldColors(),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("t18_nonsale_item_dropdown")
                    )
                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                        containerColor = posDropdownMenuContainerColor(),
                        border = posDropdownMenuBorder()
                    ) {
                        items.forEach { item ->
                            val isSelected = item.id.value == selectedItemId
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "${item.itemName} (${item.inventoryCategory.name} • ${item.unitType.name.lowercase()})",
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                },
                                colors = posDropdownItemColors(selected = isSelected),
                                onClick = {
                                    onUpdateFields(item.id.value, null, null, null, null, null)
                                    expanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = quantityInput,
                    onValueChange = { onUpdateFields(null, it, null, null, null, null) },
                    label = { Text("Kuantitas Keluar *") },
                    suffix = { selectedItem?.let { Text(it.unitType.name.lowercase()) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    enabled = !isSubmitting,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t18_nonsale_qty_input")
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Kategori Pengeluaran *",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        NonSaleStockOutCategory.entries.forEach { category ->
                            val isSelected = selectedCategory == category
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    onUpdateFields(null, null, category, null, null, null)
                                },
                                label = { Text(category.displayLabel) },
                                colors = posFilterChipColors(),
                                border = posFilterChipBorder(selected = isSelected),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("t18_nonsale_cat_${category.name}")
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = reasonDetailInput,
                    onValueChange = { onUpdateFields(null, null, null, it, null, null) },
                    label = { Text("Alasan Rinci *") },
                    placeholder = { Text("Contoh: Botol pecah saat penataan rak etalase") },
                    minLines = 2,
                    maxLines = 4,
                    enabled = !isSubmitting,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t18_nonsale_reason_input")
                )

                if (canApprove) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(
                            checked = directApproveByOwner,
                            onCheckedChange = { checked ->
                                onUpdateFields(null, null, null, null, checked, null)
                            },
                            enabled = !isSubmitting,
                            modifier = Modifier.testTag("t18_nonsale_direct_approve_checkbox")
                        )
                        Text(
                            text = "Langsung setujui & posting ledger (OWNER)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (directApproveByOwner) {
                        OutlinedTextField(
                            value = directApproveOwnerPin,
                            onValueChange = { onUpdateFields(null, null, null, null, null, it) },
                            label = { Text("PIN Pemilik (OWNER) *") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            enabled = !isSubmitting,
                            colors = posOutlinedTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("t18_nonsale_direct_pin_input")
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = canSubmit,
                colors = posPrimaryButtonColors(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t18_nonsale_form_confirm_button")
            ) {
                Text(
                    when {
                        isSubmitting -> "Menyimpan..."
                        canApprove && directApproveByOwner -> "Setujui & Posting"
                        else -> "Kirim Pengajuan"
                    }
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSubmitting,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t18_nonsale_form_cancel_button")
            ) {
                Text("Batal")
            }
        }
    )
}

@Composable
internal fun ApproveNonSaleStockOutDialog(
    target: NonSaleStockOutRecord,
    ownerPin: String,
    isSubmitting: Boolean,
    onPinChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = {
            Text(
                text = "Setujui Pengeluaran Non-Sale",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = target.itemName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Kuantitas: ${target.quantity} ${target.unitType.name.lowercase()}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "Kategori: ${target.reasonCategory.displayLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Alasan: ${target.reasonDetail}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Diajukan oleh: ${target.requestedByName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = "Persetujuan memposting ledger NON_SALE_OUT menggunakan alokasi batch FIFO dan tidak membuat penjualan atau pembayaran.",
                    style = MaterialTheme.typography.bodySmall,
                    color = posErrorInkColor()
                )
                OutlinedTextField(
                    value = ownerPin,
                    onValueChange = onPinChange,
                    label = { Text("PIN Pemilik (OWNER) *") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    enabled = !isSubmitting,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t18_nonsale_approve_pin_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !isSubmitting && ownerPin.isNotBlank(),
                colors = posPrimaryButtonColors(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t18_nonsale_approve_confirm_button")
            ) {
                Text(if (isSubmitting) "Memposting..." else "Setujui & Posting")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSubmitting,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t18_nonsale_approve_cancel_button")
            ) {
                Text("Batal")
            }
        }
    )
}
