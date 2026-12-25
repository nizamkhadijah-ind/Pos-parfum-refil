package com.sumberbarokah.posparfumrefill.presentation.t19

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerPhoneNormalizer
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerFileFormat
import com.sumberbarokah.posparfumrefill.domain.customer.preference.CustomerProductOption
import com.sumberbarokah.posparfumrefill.domain.customer.preference.FragrancePreferenceType
import com.sumberbarokah.posparfumrefill.domain.customer.segment.CustomerSegmentRecord
import com.sumberbarokah.posparfumrefill.presentation.theme.posErrorInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipBorder
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posOutlinedTextFieldColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posPrimaryButtonColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posWarningInkColor

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AddPreferenceDialog(
    state: T19PreferenceDialogState,
    productOptions: List<CustomerProductOption>,
    isSubmitting: Boolean,
    onUpdate: ((T19PreferenceDialogState) -> T19PreferenceDialogState) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    var productExpanded by remember { mutableStateOf(false) }
    val selectedProduct = productOptions.firstOrNull { it.productId == state.selectedProductId }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Preferensi Aroma") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Pelanggan: ${state.customerName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Tipe Preferensi",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FragrancePreferenceType.entries.forEach { type ->
                        val selected = state.selectedType == type
                        FilterChip(
                            selected = selected,
                            onClick = { onUpdate { it.copy(selectedType = type, errorMessage = null) } },
                            colors = posFilterChipColors(),
                            border = posFilterChipBorder(selected = selected, enabled = true),
                            label = { Text(type.label) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t19_pref_type_${type.code.lowercase()}")
                        )
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = productExpanded,
                    onExpandedChange = { productExpanded = it }
                ) {
                    OutlinedTextField(
                        value = selectedProduct?.let { p ->
                            p.productName + (p.brand?.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty())
                        } ?: "Tanpa produk tertentu (opsional)",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Produk / Aroma Terkait (Opsional)") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = productExpanded) },
                        colors = posOutlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .testTag("t19_pref_product_dropdown")
                    )
                    ExposedDropdownMenu(
                        expanded = productExpanded,
                        onDismissRequest = { productExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Tanpa produk tertentu") },
                            onClick = {
                                onUpdate { it.copy(selectedProductId = null, errorMessage = null) }
                                productExpanded = false
                            }
                        )
                        productOptions.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        option.productName +
                                            (option.brand?.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty())
                                    )
                                },
                                onClick = {
                                    onUpdate { it.copy(selectedProductId = option.productId, errorMessage = null) }
                                    productExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = state.preferenceText,
                    onValueChange = { txt ->
                        onUpdate { it.copy(preferenceText = txt.take(200), errorMessage = null) }
                    },
                    label = { Text("Catatan Preferensi") },
                    placeholder = { Text("Mis. manis lembut, tahan lama, untuk kantor") },
                    minLines = 2,
                    maxLines = 4,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t19_pref_text_input")
                )

                state.errorMessage?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = posErrorInkColor(),
                        modifier = Modifier.testTag("t19_pref_error")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onSubmit,
                enabled = !isSubmitting,
                colors = posPrimaryButtonColors(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t19_pref_submit_button")
            ) {
                Text(if (isSubmitting) "Menyimpan..." else "Simpan")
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

@Composable
fun SegmentFormDialog(
    state: T19SegmentFormState,
    isSubmitting: Boolean,
    onUpdate: ((T19SegmentFormState) -> T19SegmentFormState) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (state.isEditMode) "Ubah Segmen" else "Buat Segmen Baru") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = state.name,
                    onValueChange = { txt -> onUpdate { it.copy(name = txt.take(80), errorMessage = null) } },
                    label = { Text("Nama Segmen (Wajib & Unik)") },
                    singleLine = true,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t19_segment_name_input")
                )
                OutlinedTextField(
                    value = state.description,
                    onValueChange = { txt -> onUpdate { it.copy(description = txt.take(200), errorMessage = null) } },
                    label = { Text("Deskripsi (Opsional)") },
                    minLines = 2,
                    maxLines = 3,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t19_segment_desc_input")
                )
                state.errorMessage?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = posErrorInkColor(),
                        modifier = Modifier.testTag("t19_segment_error")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onSubmit,
                enabled = !isSubmitting,
                colors = posPrimaryButtonColors(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t19_segment_submit_button")
            ) {
                Text(if (isSubmitting) "Menyimpan..." else "Simpan")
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

@Composable
fun ManageCustomerSegmentsDialog(
    state: T19ManageCustomerSegmentsState,
    allSegments: List<CustomerSegmentRecord>,
    assignedSegments: List<CustomerSegmentRecord>,
    isSubmitting: Boolean,
    onToggleMembership: (CustomerSegmentRecord, Boolean) -> Unit,
    onOpenCreateSegment: () -> Unit,
    onDismiss: () -> Unit
) {
    val assignedIds = remember(assignedSegments) { assignedSegments.map { it.id }.toSet() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Atur Segmen Pelanggan") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Pelanggan: ${state.customerName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (allSegments.isEmpty()) {
                    Text(
                        text = "Belum ada segmen. Buat segmen terlebih dahulu.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(
                        onClick = onOpenCreateSegment,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Buat Segmen Baru")
                    }
                } else {
                    allSegments.forEach { seg ->
                        val assigned = seg.id in assignedIds
                        val canToggle = seg.isActive || assigned
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isSubmitting && canToggle) {
                                    onToggleMembership(seg, assigned)
                                }
                                .testTag("t19_toggle_segment_${seg.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = assigned,
                                    enabled = !isSubmitting && canToggle,
                                    onCheckedChange = { onToggleMembership(seg, assigned) }
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (seg.isActive) seg.segmentName else "${seg.segmentName} (Nonaktif)",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                                    )
                                    seg.description?.takeIf { it.isNotBlank() }?.let { desc ->
                                        Text(
                                            text = desc,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                state.errorMessage?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = posErrorInkColor()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = posPrimaryButtonColors(),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Selesai")
            }
        }
    )
}

@Composable
fun MergeCustomerDialog(
    state: T19MergeDialogState,
    isSubmitting: Boolean,
    onSearchChange: (String) -> Unit,
    onSelectSource: (String) -> Unit,
    onReasonChange: (String) -> Unit,
    onAdoptPhoneChange: (Boolean) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    val filteredCandidates = remember(state.candidates, state.searchQuery) {
        val q = state.searchQuery.trim().lowercase()
        if (q.isEmpty()) state.candidates
        else state.candidates.filter {
            it.name.lowercase().contains(q) ||
                it.memberNumber.lowercase().contains(q) ||
                (it.normalizedPhone?.contains(q) == true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Gabung Profil Pelanggan") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Profil Utama (Dipertahankan)",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${state.targetCustomer.memberNumber} • ${state.targetCustomer.name}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }

                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchChange,
                    label = { Text("Cari profil sumber duplikat") },
                    singleLine = true,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t19_merge_search_input")
                )

                Text(
                    text = "Pilih Profil Sumber (akan dinonaktifkan)",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                )

                if (filteredCandidates.isEmpty()) {
                    Text(
                        text = "Tidak ada kandidat profil lain yang dapat digabung.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        filteredCandidates.take(20).forEach { candidate ->
                            val selected = state.selectedSourceCustomerId == candidate.id
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !isSubmitting) { onSelectSource(candidate.id) }
                                    .testTag("t19_merge_source_${candidate.memberNumber}")
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = "${candidate.memberNumber} • ${candidate.name}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    Text(
                                        text = candidate.normalizedPhone?.let(CustomerPhoneNormalizer::formatForDisplay)
                                            ?: "WhatsApp tidak diisi",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                if (state.isLoadingPreview) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text("Menghitung ringkasan relasi...", style = MaterialTheme.typography.bodySmall)
                    }
                }

                state.preview?.let { preview ->
                    HorizontalDivider()
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("t19_merge_preview_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Ringkasan Penggabungan",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text("• Transaksi dipindah: ${preview.transactionsToReassign}", style = MaterialTheme.typography.bodySmall)
                            Text("• Preferensi aroma dipindah: ${preview.preferencesToMove}", style = MaterialTheme.typography.bodySmall)
                            Text("• Segmen dipindah: ${preview.segmentsToMove}", style = MaterialTheme.typography.bodySmall)
                            Text("• Poin loyalti ditransfer (append-only): ${preview.sourcePointsBalance}", style = MaterialTheme.typography.bodySmall)
                            Text("• Hak BISI ditransfer (append-only): ${preview.sourceBisiRewardBalance}", style = MaterialTheme.typography.bodySmall)
                            if (preview.sourceHistoricalVisitsCount > 0) {
                                Text(
                                    text = "• ${preview.sourceHistoricalVisitsCount} jejak kunjungan historis tetap tercatat immutable pada ${preview.sourceMemberNumber}.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = posWarningInkColor()
                                )
                            }
                            Text(
                                text = "Snapshot struk & nomor ${preview.sourceMemberNumber} tidak diubah dan tidak dipakai ulang. Jika terjadi gagal, semua dibatalkan (rollback).",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (preview.canAdoptSourcePhone) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onAdoptPhoneChange(!state.adoptSourcePhoneIfTargetEmpty) }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = state.adoptSourcePhoneIfTargetEmpty,
                                onCheckedChange = onAdoptPhoneChange,
                                modifier = Modifier.testTag("t19_merge_adopt_phone_checkbox")
                            )
                            Text(
                                text = "Gunakan nomor WhatsApp dari profil sumber (profil utama belum memiliki nomor).",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = state.reason,
                    onValueChange = { onReasonChange(it.take(200)) },
                    label = { Text("Alasan Penggabungan (Wajib)") },
                    placeholder = { Text("Mis. duplikat data pelanggan yang sama") },
                    minLines = 2,
                    maxLines = 3,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t19_merge_reason_input")
                )

                state.errorMessage?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = posErrorInkColor(),
                        modifier = Modifier.testTag("t19_merge_error")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onSubmit,
                enabled = !isSubmitting && state.selectedSourceCustomerId != null && state.reason.isNotBlank() && state.preview != null,
                colors = posPrimaryButtonColors(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t19_merge_submit_button")
            ) {
                Text(if (isSubmitting) "Menggabungkan..." else "Gabungkan Profil")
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

@Composable
fun ExportConfirmDialog(
    format: CustomerFileFormat,
    activeOnly: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Konfirmasi Ekspor Pelanggan") },
        text = {
            Text(
                text = "Anda akan mengekspor data ${if (activeOnly) "pelanggan aktif" else "seluruh pelanggan"} dalam format ${format.displayLabel}. Aktivitas ekspor akan dicatat pada log audit tanpa menyimpan detail pribadi berlebihan.",
                style = MaterialTheme.typography.bodySmall
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = posPrimaryButtonColors(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t19_export_confirm_button")
            ) {
                Text("Ya, Ekspor")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Batal")
            }
        }
    )
}
