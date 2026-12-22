package com.sumberbarokah.posparfumrefill.presentation.t13

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.R
import com.sumberbarokah.posparfumrefill.domain.backup.BackupMetadata
import com.sumberbarokah.posparfumrefill.domain.backup.BackupTrigger
import com.sumberbarokah.posparfumrefill.domain.backup.RestoreValidationReport
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.t05.T05EmptyStateCard
import com.sumberbarokah.posparfumrefill.presentation.t05.T05SectionCard
import com.sumberbarokah.posparfumrefill.presentation.t05.T05SectionGroup
import com.sumberbarokah.posparfumrefill.presentation.t05.T05StatusChip
import com.sumberbarokah.posparfumrefill.presentation.theme.posErrorInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posOutlinedTextFieldColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posPrimaryButtonColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posSuccessInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posWarningInkColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun T13BackupScreen(
    state: T13BackupUiState,
    isWide: Boolean,
    onRefresh: () -> Unit,
    onInitializeRecoveryKey: () -> Unit,
    onCreateManualBackup: () -> Unit,
    onExportBackup: (String?) -> Unit,
    onSelectExternalRestore: () -> Unit,
    onRestoreFromLocal: (BackupMetadata) -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val maxWidth = if (isWide) 920.dp else 640.dp
    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("t13_backup_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = maxWidth)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            state.banner?.let { banner ->
                T13FeedbackBanner(banner = banner, onDismiss = onDismissBanner)
            }

            if (!state.isOwner) {
                T05EmptyStateCard(
                    title = "Khusus Pemilik Toko (OWNER)",
                    subtitle = "Fitur backup terenkripsi, ekspor, dan restore data hanya dapat diakses oleh akun Pemilik Toko.",
                    testTag = "t13_owner_only_notice"
                )
                return@Column
            }

            val status = state.status
            val recoveryInitialized = status?.recoveryKeyStatus?.initialized == true

            // 1. Recovery Key status card
            T05SectionGroup(
                title = "Kunci Pemulihan (Recovery Key OWNER)",
                subtitle = "Digunakan untuk memulihkan arsip backup terenkripsi lintas perangkat. Kunci ini tidak pernah disimpan di database atau berkas backup."
            ) {
                T05SectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (recoveryInitialized) Icons.Rounded.CheckCircle else Icons.Rounded.Lock,
                                contentDescription = "Status recovery key",
                                tint = if (recoveryInitialized) posSuccessInkColor() else posWarningInkColor(),
                                modifier = Modifier.size(22.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = if (recoveryInitialized) "Recovery Key Aktif" else "Belum Diinisialisasi",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (recoveryInitialized) {
                                        "ID Kunci: ${status?.recoveryKeyStatus?.keyId.orEmpty()} • Tidak dapat ditampilkan ulang"
                                    } else {
                                        "Buat satu kali dan simpan secara offline sebelum backup."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        T05StatusChip(
                            text = if (recoveryInitialized) "Siap" else "Wajib",
                            severity = if (recoveryInitialized) MessageSeverity.SUCCESS else MessageSeverity.WARNING
                        )
                    }

                    if (!recoveryInitialized) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = onInitializeRecoveryKey,
                            enabled = !state.isBusy && !state.isLoading,
                            colors = posPrimaryButtonColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("t13_init_recovery_key_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Buat Recovery Key (Satu Kali)")
                        }
                    }
                }
            }

            // 2. Status & actions
            T05SectionGroup(
                title = "Status & Aksi Backup",
                subtitle = "Backup otomatis berjalan maksimal 1x sehari bila ada perubahan data. Maksimal ${status?.maxGenerations ?: 3} generasi lokal terenkripsi."
            ) {
                T05SectionCard {
                    if (state.isLoading && status == null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    } else {
                        val latest = status?.latestBackup
                        BackupInfoRow(
                            label = "Backup Terakhir",
                            value = if (latest != null) formatBackupDate(latest.createdAtEpochMillis) else "Belum ada"
                        )
                        BackupInfoRow(
                            label = "Generasi Lokal Tersimpan",
                            value = "${status?.backups?.size ?: 0} / ${status?.maxGenerations ?: 3}"
                        )
                        BackupInfoRow(
                            label = "Perubahan Belum Dicadangkan",
                            value = if (status?.hasPendingChanges == true) "Ada perubahan baru" else "Tidak ada"
                        )
                        if (status?.lastBackupStatus != null) {
                            BackupInfoRow(
                                label = "Status Proses Terakhir",
                                value = if (status.lastBackupStatus == "SUCCEEDED") "Berhasil" else "Gagal (${status.lastBackupStatus.removePrefix("FAILED:")})"
                            )
                        }
                        if (status?.lastRestoreAtEpochMillis != null) {
                            BackupInfoRow(
                                label = "Restore Terakhir",
                                value = formatBackupDate(status.lastRestoreAtEpochMillis)
                            )
                        }
                        if (status?.lastRestoreRequiresDeviceReauth == true) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = posWarningInkColor().copy(alpha = 0.10f),
                                border = BorderStroke(1.dp, posWarningInkColor().copy(alpha = 0.40f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Warning,
                                        contentDescription = "Perlu otorisasi QR",
                                        tint = posWarningInkColor(),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Hasil restore berasal dari perangkat lain. Diperlukan otorisasi QR Platform Administrator untuk mengaktifkan perangkat ini.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onCreateManualBackup,
                        enabled = recoveryInitialized && !state.isBusy && !state.isLoading,
                        colors = posPrimaryButtonColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("t13_create_manual_backup_button")
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_backup_upload),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(if (state.isBusy) "Memproses..." else "Buat Backup Manual Sekarang")
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onExportBackup(null) },
                            enabled = recoveryInitialized && !state.isBusy && !state.isLoading,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("t13_export_latest_button")
                        ) {
                            Text("Ekspor File")
                        }
                        OutlinedButton(
                            onClick = onSelectExternalRestore,
                            enabled = !state.isBusy && !state.isLoading,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("t13_restore_external_button")
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_backup_restore),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Restore File")
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    TextButton(
                        onClick = onRefresh,
                        enabled = !state.isBusy,
                        modifier = Modifier
                            .align(Alignment.End)
                            .heightIn(min = 48.dp)
                            .testTag("t13_refresh_status_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Muat Ulang Status")
                    }
                }
            }

            // 3. Local backup generations (max 3)
            T05SectionGroup(
                title = "Generasi Backup Lokal (Maks. 3)",
                subtitle = "Semua arsip terenkripsi AES-256-GCM dan terikat pemeriksaan integritas SHA-256."
            ) {
                val list = status?.backups.orEmpty()
                if (list.isEmpty()) {
                    T05EmptyStateCard(
                        title = "Belum Ada Generasi Backup",
                        subtitle = "Setelah recovery key aktif, buat backup manual atau tunggu backup otomatis harian setelah ada perubahan data.",
                        testTag = "t13_empty_backups_card"
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        list.forEachIndexed { index, meta ->
                            BackupGenerationCard(
                                index = index,
                                metadata = meta,
                                isBusy = state.isBusy,
                                onExport = { onExportBackup(meta.backupId) },
                                onRestore = { onRestoreFromLocal(meta) }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun BackupGenerationCard(
    index: Int,
    metadata: BackupMetadata,
    isBusy: Boolean,
    onExport: () -> Unit,
    onRestore: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("t13_backup_card_$index"),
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (index == 0) "Generasi Terbaru" else "Generasi #${index + 1}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = formatBackupDate(metadata.createdAtEpochMillis),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                T05StatusChip(
                    text = if (metadata.trigger == BackupTrigger.AUTO_DAILY) "Otomatis" else "Manual",
                    severity = if (metadata.trigger == BackupTrigger.AUTO_DAILY) MessageSeverity.INFO else MessageSeverity.SUCCESS
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            Text(
                text = "App v${metadata.appVersion} • Skema v${metadata.schemaVersion} • ${maxOf(1L, metadata.payloadSizeBytes / 1024L)} KB",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onExport,
                    enabled = !isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("t13_export_gen_$index")
                ) {
                    Text("Ekspor")
                }
                Button(
                    onClick = onRestore,
                    enabled = !isBusy,
                    colors = posPrimaryButtonColors(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("t13_restore_gen_$index")
                ) {
                    Text("Restore")
                }
            }
        }
    }
}

@Composable
fun OneTimeRecoveryKeyDialog(
    state: OneTimeRecoveryKeyDialogState,
    onAcknowledgedChange: (Boolean) -> Unit,
    onConfirmDone: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { /* Mandatory acknowledgement before dismissing one-time key */ },
        icon = {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = "Recovery Key satu kali",
                tint = posWarningInkColor()
            )
        },
        title = { Text("Simpan Recovery Key Anda") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Kunci ini hanya ditampilkan SATU KALI dan TIDAK pernah disimpan di aplikasi, database, maupun berkas backup. Catat atau simpan di tempat aman secara offline.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    SelectionContainer {
                        Text(
                            text = state.displayKey,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp)
                                .testTag("t13_one_time_recovery_key_text")
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Checkbox(
                        checked = state.acknowledgedSavedOffline,
                        onCheckedChange = onAcknowledgedChange,
                        modifier = Modifier.testTag("t13_recovery_key_ack_checkbox")
                    )
                    Text(
                        text = "Saya sudah mencatat dan menyimpan recovery key ini secara offline.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmDone,
                enabled = state.acknowledgedSavedOffline,
                colors = posPrimaryButtonColors(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t13_recovery_key_done_button")
            ) {
                Text("Saya Mengerti & Tutup")
            }
        }
    )
}

@Composable
fun RestoreConfirmationDialog(
    state: RestoreDialogState,
    onKeyChange: (String) -> Unit,
    onConfirmedChange: (Boolean) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    var showKey by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!state.isSubmitting) onDismiss() },
        icon = {
            Icon(
                painter = painterResource(R.drawable.ic_backup_restore),
                contentDescription = "Restore database",
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Pulihkan Data Backup") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Sumber: ${state.sourceLabel}",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Restore akan diuji di database staging terlebih dahulu. Database aktif hanya diganti bila seluruh verifikasi lolos. Restore ke perangkat baru tidak mengaktifkan perangkat baru secara otomatis.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = state.recoveryKeyInput,
                    onValueChange = onKeyChange,
                    label = { Text("Recovery Key OWNER") },
                    singleLine = true,
                    enabled = !state.isSubmitting,
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    trailingIcon = {
                        IconButton(
                            onClick = { showKey = !showKey },
                            modifier = Modifier.testTag("t13_restore_toggle_key_visibility")
                        ) {
                            Icon(
                                imageVector = if (showKey) Icons.Rounded.Info else Icons.Rounded.Lock,
                                contentDescription = if (showKey) "Sembunyikan kunci" else "Tampilkan kunci"
                            )
                        }
                    },
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t13_restore_key_input")
                )
                state.inlineError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = posErrorInkColor(),
                        modifier = Modifier.testTag("t13_restore_error_text")
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Checkbox(
                        checked = state.confirmedReplaceData,
                        onCheckedChange = onConfirmedChange,
                        enabled = !state.isSubmitting,
                        modifier = Modifier.testTag("t13_restore_confirm_checkbox")
                    )
                    Text(
                        text = "Saya memahami database aktif akan diganti bila seluruh validasi staging lolos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onSubmit,
                enabled = !state.isSubmitting && state.confirmedReplaceData && state.recoveryKeyInput.isNotBlank(),
                colors = posPrimaryButtonColors(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t13_restore_submit_button")
            ) {
                Text(if (state.isSubmitting) "Memvalidasi..." else "Validasi & Restore")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !state.isSubmitting,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t13_restore_cancel_button")
            ) {
                Text("Batal")
            }
        }
    )
}

@Composable
fun RestoreReportDialog(
    report: RestoreValidationReport,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = if (report.requiresDeviceReauthorization) Icons.Rounded.Warning else Icons.Rounded.CheckCircle,
                contentDescription = "Hasil restore",
                tint = if (report.requiresDeviceReauthorization) posWarningInkColor() else posSuccessInkColor()
            )
        },
        title = { Text("Hasil Verifikasi Restore") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Backup: ${report.backupId}\nSkema: v${report.schemaVersion} • App: v${report.appVersion}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (report.requiresDeviceReauthorization) {
                        "Data berhasil dipulihkan. Binding perangkat berbeda terdeteksi sehingga perangkat ini TIDAK diaktifkan otomatis. Silakan lakukan otorisasi QR Platform Administrator."
                    } else {
                        "Seluruh validasi integritas, skema, tenant, foreign key, ledger/FIFO, transaksi, dan rantai hash audit lolos. Data siap digunakan."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Pemeriksaan lolos: ${report.checksPassed.size} tahap",
                    style = MaterialTheme.typography.labelMedium,
                    color = posSuccessInkColor()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = posPrimaryButtonColors(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t13_restore_report_close_button")
            ) {
                Text("Tutup")
            }
        }
    )
}

@Composable
private fun BackupInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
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
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun T13FeedbackBanner(
    banner: T13Banner,
    onDismiss: () -> Unit
) {
    val accent = when (banner.severity) {
        MessageSeverity.SUCCESS -> posSuccessInkColor()
        MessageSeverity.WARNING -> posWarningInkColor()
        MessageSeverity.ERROR -> posErrorInkColor()
        MessageSeverity.INFO -> MaterialTheme.colorScheme.primary
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("t13_feedback_banner"),
        shape = MaterialTheme.shapes.medium,
        color = accent.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (banner.severity == MessageSeverity.ERROR) Icons.Rounded.Warning else Icons.Rounded.Info,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = banner.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("OK")
            }
        }
    }
}

private fun formatBackupDate(epochMillis: Long): String {
    val fmt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag("id-ID"))
    return fmt.format(Date(epochMillis))
}
