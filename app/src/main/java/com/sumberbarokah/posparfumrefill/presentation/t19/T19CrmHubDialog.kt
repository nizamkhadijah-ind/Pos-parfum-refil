package com.sumberbarokah.posparfumrefill.presentation.t19

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerFileFormat
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerImportField
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerImportRowState
import com.sumberbarokah.posparfumrefill.domain.customer.segment.CustomerSegmentRecord
import com.sumberbarokah.posparfumrefill.presentation.theme.posElevatedSurfaceColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posErrorInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipBorder
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posOutlinedTextFieldColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posPrimaryButtonColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posSuccessInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posWarningInkColor

@Composable
fun T19CrmHubDialog(
    state: T19CrmUiState,
    onSelectTab: (T19CrmTab) -> Unit,
    onDismiss: () -> Unit,
    onOpenCreateSegment: () -> Unit,
    onOpenEditSegment: (CustomerSegmentRecord) -> Unit,
    onToggleSegmentActive: (CustomerSegmentRecord) -> Unit,
    onPickImportFile: () -> Unit,
    onUpdateMapping: (Int, CustomerImportField) -> Unit,
    onRefreshPreview: () -> Unit,
    onExecuteImport: () -> Unit,
    onClearImportDraft: () -> Unit,
    onRefreshJobs: () -> Unit,
    onOpenJobDetail: (String) -> Unit,
    onCloseJobDetail: () -> Unit,
    onRetryFailedRows: (String) -> Unit,
    onUpdateExportFormat: (CustomerFileFormat) -> Unit,
    onUpdateExportActiveOnly: (Boolean) -> Unit,
    onRequestExport: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = posElevatedSurfaceColor(),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .padding(vertical = 24.dp)
                .testTag("t19_crm_hub_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Kelola CRM Lanjutan",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Segmen, Impor Offline CSV/XLSX, dan Ekspor",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("t19_hub_close_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup Kelola CRM")
                    }
                }

                TabRow(selectedTabIndex = state.activeHubTab.ordinal) {
                    T19CrmTab.entries.forEach { tab ->
                        Tab(
                            selected = state.activeHubTab == tab,
                            onClick = { onSelectTab(tab) },
                            text = { Text(tab.label) },
                            modifier = Modifier.testTag("t19_hub_tab_${tab.name.lowercase()}")
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (state.activeHubTab) {
                        T19CrmTab.SEGMENTS -> SegmentsTabContent(
                            segments = state.segments,
                            isLoading = state.isLoadingSegments,
                            isSubmitting = state.isSubmitting,
                            onOpenCreate = onOpenCreateSegment,
                            onOpenEdit = onOpenEditSegment,
                            onToggleActive = onToggleSegmentActive
                        )
                        T19CrmTab.IMPORT -> ImportTabContent(
                            importState = state.importState,
                            onPickFile = onPickImportFile,
                            onUpdateMapping = onUpdateMapping,
                            onRefreshPreview = onRefreshPreview,
                            onExecuteImport = onExecuteImport,
                            onClearDraft = onClearImportDraft,
                            onRefreshJobs = onRefreshJobs,
                            onOpenJobDetail = onOpenJobDetail,
                            onCloseJobDetail = onCloseJobDetail,
                            onRetryFailed = onRetryFailedRows
                        )
                        T19CrmTab.EXPORT -> ExportTabContent(
                            exportState = state.exportState,
                            onFormatChange = onUpdateExportFormat,
                            onActiveOnlyChange = onUpdateExportActiveOnly,
                            onRequestExport = onRequestExport
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SegmentsTabContent(
    segments: List<CustomerSegmentRecord>,
    isLoading: Boolean,
    isSubmitting: Boolean,
    onOpenCreate: () -> Unit,
    onOpenEdit: (CustomerSegmentRecord) -> Unit,
    onToggleActive: (CustomerSegmentRecord) -> Unit
) {
    Button(
        onClick = onOpenCreate,
        colors = posPrimaryButtonColors(),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("t19_create_segment_button")
    ) {
        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Buat Segmen Baru")
    }

    if (isLoading) {
        CircularProgressIndicator(modifier = Modifier.size(24.dp))
    } else if (segments.isEmpty()) {
        Text(
            text = "Belum ada segmen pelanggan. Tambahkan segmen untuk mengelompokkan pelanggan secara manual.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("t19_hub_segments_empty")
        )
    } else {
        segments.forEach { seg ->
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("t19_segment_card_${seg.id}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = seg.segmentName,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        seg.description?.takeIf { it.isNotBlank() }?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        val statusColor = if (seg.isActive) posSuccessInkColor() else posWarningInkColor()
                        Text(
                            text = "${seg.memberCount} anggota • ${if (seg.isActive) "Aktif" else "Nonaktif"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor
                        )
                    }
                    IconButton(
                        onClick = { onOpenEdit(seg) },
                        enabled = !isSubmitting,
                        modifier = Modifier.testTag("t19_edit_segment_${seg.id}")
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Ubah segmen", modifier = Modifier.size(18.dp))
                    }
                    TextButton(
                        onClick = { onToggleActive(seg) },
                        enabled = !isSubmitting,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("t19_toggle_active_segment_${seg.id}")
                    ) {
                        Text(if (seg.isActive) "Nonaktifkan" else "Aktifkan")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ImportTabContent(
    importState: T19ImportUiState,
    onPickFile: () -> Unit,
    onUpdateMapping: (Int, CustomerImportField) -> Unit,
    onRefreshPreview: () -> Unit,
    onExecuteImport: () -> Unit,
    onClearDraft: () -> Unit,
    onRefreshJobs: () -> Unit,
    onOpenJobDetail: (String) -> Unit,
    onCloseJobDetail: () -> Unit,
    onRetryFailed: (String) -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Aturan Impor Offline",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = "• Nomor member CST selalu dibuat otomatis oleh aplikasi.\n• Duplikat WhatsApp dilewati tanpa menimpa profil lama.\n• Persetujuan pemasaran WhatsApp tidak pernah aktif otomatis.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    Button(
        onClick = onPickFile,
        enabled = !importState.isParsing && !importState.isExecuting,
        colors = posPrimaryButtonColors(),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("t19_pick_import_file_button")
    ) {
        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(if (importState.isParsing) "Membaca File..." else "Pilih File CSV / XLSX")
    }

    importState.errorMessage?.let { err ->
        Text(
            text = err,
            style = MaterialTheme.typography.bodySmall,
            color = posErrorInkColor(),
            modifier = Modifier.testTag("t19_import_error")
        )
    }

    val table = importState.parsedTable
    val mapping = importState.mapping
    if (table != null && mapping != null) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${table.fileName} (${table.rows.size} baris)",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onClearDraft, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Ganti")
                    }
                }

                if (table.detectedMemberNumberColumn) {
                    Text(
                        text = "Kolom nomor member/CST terdeteksi dan akan diabaikan otomatis.",
                        style = MaterialTheme.typography.labelSmall,
                        color = posWarningInkColor()
                    )
                }
                if (table.detectedConsentColumn) {
                    Text(
                        text = "Kolom persetujuan pemasaran terdeteksi dan akan diabaikan (selalu nonaktif saat impor).",
                        style = MaterialTheme.typography.labelSmall,
                        color = posWarningInkColor()
                    )
                }

                Text(
                    text = "Pemetaan Kolom",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                )
                table.headers.forEachIndexed { idx, header ->
                    var expanded by remember(idx, header) { mutableStateOf(false) }
                    val field = mapping.fieldFor(idx)
                    ExposedDropdownMenuBox(
                        expanded = expanded,
                        onExpandedChange = { expanded = it }
                    ) {
                        OutlinedTextField(
                            value = field.label,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Kolom: $header") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                            colors = posOutlinedTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .testTag("t19_map_col_$idx")
                        )
                        ExposedDropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false }
                        ) {
                            CustomerImportField.entries.forEach { target ->
                                DropdownMenuItem(
                                    text = { Text(target.label) },
                                    onClick = {
                                        onUpdateMapping(idx, target)
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onRefreshPreview,
                    enabled = !importState.isLoadingPreview && mapping.nameColumnIndex != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("t19_preview_import_button")
                ) {
                    Text(if (importState.isLoadingPreview) "Menyiapkan Preview..." else "Perbarui Preview Validasi")
                }

                importState.preview?.let { preview ->
                    HorizontalDivider()
                    Text(
                        text = "Preview: ${preview.validCount} valid • ${preview.duplicateCount} duplikat • ${preview.invalidCount} gagal",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.testTag("t19_import_preview_summary")
                    )
                    if (preview.existingJob != null) {
                        Text(
                            text = "File ini memiliki fingerprint yang sama dengan riwayat impor sebelumnya (${preview.existingJob.status.label}). Tidak akan membuat duplikasi.",
                            style = MaterialTheme.typography.labelSmall,
                            color = posWarningInkColor()
                        )
                    }
                    preview.rows.take(10).forEach { row ->
                        val tint = when {
                            row.willImport -> posSuccessInkColor()
                            row.isDuplicate -> posWarningInkColor()
                            else -> posErrorInkColor()
                        }
                        Text(
                            text = "Baris ${row.rowNumber}: ${row.rawName.ifBlank { "(Kosong)" }} — ${row.statusLabel}${row.issueMessage?.let { " ($it)" }.orEmpty()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = tint
                        )
                    }
                    if (preview.rows.size > 10) {
                        Text(
                            text = "...dan ${preview.rows.size - 10} baris lainnya.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Button(
                        onClick = onExecuteImport,
                        enabled = !importState.isExecuting,
                        colors = posPrimaryButtonColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("t19_execute_import_button")
                    ) {
                        Text(if (importState.isExecuting) "Mengimpor..." else "Impor Baris Valid")
                    }
                }
            }
        }
    }

    HorizontalDivider()
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "Riwayat Impor",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
        )
        IconButton(onClick = onRefreshJobs, modifier = Modifier.testTag("t19_refresh_import_jobs_button")) {
            Icon(Icons.Rounded.Refresh, contentDescription = "Muat ulang riwayat impor")
        }
    }

    val detail = importState.selectedJobDetail
    if (detail != null) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("t19_import_job_detail_card")
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = detail.job.fileNameSnapshot,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onCloseJobDetail, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Tutup")
                    }
                }
                Text(
                    text = "${detail.job.successRows} berhasil • ${detail.job.skippedCount} duplikat • ${detail.job.failedRows} gagal",
                    style = MaterialTheme.typography.bodySmall
                )
                if (detail.job.failedRows > 0) {
                    Button(
                        onClick = { onRetryFailed(detail.job.id) },
                        enabled = !importState.isExecuting,
                        colors = posPrimaryButtonColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("t19_retry_failed_rows_button")
                    ) {
                        Text(if (importState.isExecuting) "Memproses..." else "Retry Hanya Baris Gagal (${detail.job.failedRows})")
                    }
                }
                detail.rows.take(25).forEach { r ->
                    val tint = when (r.status) {
                        CustomerImportRowState.IMPORTED -> posSuccessInkColor()
                        CustomerImportRowState.SKIPPED_DUPLICATE -> posWarningInkColor()
                        CustomerImportRowState.PENDING -> MaterialTheme.colorScheme.onSurfaceVariant
                        CustomerImportRowState.FAILED -> posErrorInkColor()
                    }
                    val codeSuffix = r.errorCode?.let { " [$it]" }.orEmpty()
                    val summarySuffix = r.errorSummary?.let { " — $it" }.orEmpty()
                    Text(
                        text = "Baris ${r.sourceRowNumber}: ${r.status.label}$codeSuffix$summarySuffix",
                        style = MaterialTheme.typography.labelSmall,
                        color = tint
                    )
                }
            }
        }
    } else if (importState.isLoadingJobs) {
        CircularProgressIndicator(modifier = Modifier.size(20.dp))
    } else if (importState.jobs.isEmpty()) {
        Text(
            text = "Belum ada riwayat impor pelanggan.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    } else {
        importState.jobs.forEach { job ->
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenJobDetail(job.id) }
                    .testTag("t19_import_job_${job.id}")
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = job.fileNameSnapshot,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text = "${job.status.label} • ${job.successRows} masuk, ${job.skippedCount} duplikat, ${job.failedRows} gagal",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ExportTabContent(
    exportState: T19ExportDialogState,
    onFormatChange: (CustomerFileFormat) -> Unit,
    onActiveOnlyChange: (Boolean) -> Unit,
    onRequestExport: () -> Unit
) {
    Text(
        text = "Pilih Format Berkas",
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CustomerFileFormat.entries.forEach { fmt ->
            val selected = exportState.format == fmt
            FilterChip(
                selected = selected,
                onClick = { onFormatChange(fmt) },
                colors = posFilterChipColors(),
                border = posFilterChipBorder(selected = selected, enabled = true),
                label = { Text(fmt.displayLabel) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t19_export_format_${fmt.code.lowercase()}")
            )
        }
    }

    Text(
        text = "Cakupan Data",
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(false to "Semua Pelanggan", true to "Aktif Saja").forEach { (onlyActive, label) ->
            val selected = exportState.activeOnly == onlyActive
            FilterChip(
                selected = selected,
                onClick = { onActiveOnlyChange(onlyActive) },
                colors = posFilterChipColors(),
                border = posFilterChipBorder(selected = selected, enabled = true),
                label = { Text(label) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t19_export_scope_${if (onlyActive) "active" else "all"}")
            )
        }
    }

    Text(
        text = "Hanya pemilik toko (OWNER) yang dapat mengekspor data pelanggan. Konfirmasi wajib sebelum berkas dibuat, dan aktivitas dicatat di audit log tanpa menyimpan data pribadi berlebihan.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    exportState.errorMessage?.let { err ->
        Text(text = err, style = MaterialTheme.typography.bodySmall, color = posErrorInkColor())
    }

    Button(
        onClick = onRequestExport,
        enabled = !exportState.isExporting,
        colors = posPrimaryButtonColors(),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("t19_request_export_button")
    ) {
        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(if (exportState.isExporting) "Menyiapkan Berkas..." else "Ekspor Data Pelanggan")
    }
}
