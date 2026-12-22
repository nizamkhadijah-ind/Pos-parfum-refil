package com.sumberbarokah.posparfumrefill.presentation.t10

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.domain.cash.CashMovementCategory
import com.sumberbarokah.posparfumrefill.domain.cash.CashMovementDirection
import com.sumberbarokah.posparfumrefill.domain.cash.CashSessionCalculator
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.presentation.t05.formatRupiahId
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
fun CashMovementDialog(
    form: CashMovementFormState,
    isSubmitting: Boolean,
    onSelectDirection: (CashMovementDirection) -> Unit,
    onSelectCategory: (CashMovementCategory) -> Unit,
    onChangeAmountRaw: (String) -> Unit,
    onChangeReason: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    val categories = if (form.direction == CashMovementDirection.IN) {
        CashMovementCategory.MANUAL_IN_CATEGORIES
    } else {
        CashMovementCategory.MANUAL_OUT_CATEGORIES
    }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        containerColor = posElevatedSurfaceColor(),
        title = { Text("Catat Pergerakan Kas") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Arah Pergerakan Kas",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CashMovementDirection.entries.forEach { dir ->
                        val selected = form.direction == dir
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectDirection(dir) },
                            colors = posFilterChipColors(),
                            border = posFilterChipBorder(selected = selected),
                            label = {
                                Text(if (dir == CashMovementDirection.IN) "Kas Masuk (IN)" else "Kas Keluar (OUT)")
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t10_movement_dir_${dir.name.lowercase()}")
                        )
                    }
                }

                Text(
                    text = "Kategori",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { cat ->
                        val selected = form.category == cat
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectCategory(cat) },
                            colors = posFilterChipColors(),
                            border = posFilterChipBorder(selected = selected),
                            label = { Text(cat.labelId) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t10_movement_cat_${cat.name.lowercase()}")
                        )
                    }
                }

                OutlinedTextField(
                    value = form.amountRaw,
                    onValueChange = onChangeAmountRaw,
                    label = { Text("Nominal (Rp bulat > 0)") },
                    prefix = { Text("Rp ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t10_movement_amount_input")
                )

                OutlinedTextField(
                    value = form.reason,
                    onValueChange = onChangeReason,
                    label = { Text("Alasan / Keterangan Wajib") },
                    placeholder = { Text("Mis. Beli plastik/kresek toko atau tambah uang kembalian") },
                    minLines = 2,
                    maxLines = 3,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t10_movement_reason_input")
                )

                if (form.errorMessage != null) {
                    Text(
                        text = form.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = posErrorInkColor(),
                        modifier = Modifier.testTag("t10_movement_error")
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
                    .testTag("t10_movement_submit_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text("Simpan Pergerakan")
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
fun CloseCashSessionDialog(
    form: CloseCashSessionFormState,
    isSubmitting: Boolean,
    onChangePhysicalCashRaw: (String) -> Unit,
    onChangeVarianceReason: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    val previewVariance = form.previewVariance
    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        containerColor = posElevatedSurfaceColor(),
        title = { Text("Tutup Sesi Kas") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = posInfoSoftContainerColor(),
                    border = BorderStroke(1.dp, posInfoBorderColor())
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Kas Ekspektasi Laci",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatRupiahId(Rupiah(form.expectedCashAmount)),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Setelah ditutup, sesi kas berstatus CLOSED dan tidak dapat dibuka kembali.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                OutlinedTextField(
                    value = form.physicalCashRaw,
                    onValueChange = onChangePhysicalCashRaw,
                    label = { Text("Uang Fisik Dihitung (Rp >= 0)") },
                    prefix = { Text("Rp ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t10_close_physical_input")
                )

                if (previewVariance != null) {
                    val varianceColor = when {
                        previewVariance == 0L -> posSuccessInkColor()
                        previewVariance > 0L -> posWarningInkColor()
                        else -> posErrorInkColor()
                    }
                    val varianceLabel = when {
                        previewVariance == 0L -> "Sesuai (Selisih Rp 0)"
                        previewVariance > 0L -> "Lebih ${CashSessionCalculator.formatRupiahSigned(previewVariance)}"
                        else -> "Kurang ${CashSessionCalculator.formatRupiahSigned(previewVariance)}"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Pratinjau Selisih",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = varianceLabel,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = varianceColor,
                            modifier = Modifier.testTag("t10_close_variance_preview")
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                OutlinedTextField(
                    value = form.varianceReason,
                    onValueChange = onChangeVarianceReason,
                    label = {
                        Text(
                            if (form.requiresVarianceReason) {
                                "Alasan Selisih (Wajib diisi)"
                            } else {
                                "Catatan Penutupan (Opsional)"
                            }
                        )
                    },
                    placeholder = {
                        Text(
                            if (form.requiresVarianceReason) {
                                "Jelaskan penyebab selisih kas fisik vs ekspektasi"
                            } else {
                                "Catatan shift jika diperlukan"
                            }
                        )
                    },
                    isError = form.requiresVarianceReason && form.varianceReason.trim().isEmpty(),
                    minLines = 2,
                    maxLines = 3,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t10_close_reason_input")
                )

                if (form.errorMessage != null) {
                    Text(
                        text = form.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = posErrorInkColor(),
                        modifier = Modifier.testTag("t10_close_error")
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
                    .testTag("t10_close_submit_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text("Konfirmasi Tutup Kas")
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
fun OwnerCashCorrectionDialog(
    form: OwnerCorrectionFormState,
    isSubmitting: Boolean,
    onChangeCorrectedPhysicalRaw: (String) -> Unit,
    onChangeReason: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        containerColor = posElevatedSurfaceColor(),
        title = { Text("Catat Koreksi Pemilik (Append-Only)") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = posInfoSoftContainerColor(),
                    border = BorderStroke(1.dp, posInfoBorderColor())
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Riwayat asli sesi tertutup tetap utuh dan tidak diubah langsung. Koreksi disimpan sebagai catatan penyesuaian berantai (audit trail).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Kas fisik tercatat saat ini: ${formatRupiahId(Rupiah(form.currentPhysicalCash))}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                OutlinedTextField(
                    value = form.correctedPhysicalCashRaw,
                    onValueChange = onChangeCorrectedPhysicalRaw,
                    label = { Text("Nominal Kas Fisik Hasil Koreksi (Rp >= 0)") },
                    prefix = { Text("Rp ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t10_owner_corr_amount_input")
                )

                form.previewNewVariance?.let { newVar ->
                    Text(
                        text = "Selisih baru terhadap ekspektasi: ${CashSessionCalculator.formatRupiahSigned(newVar)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedTextField(
                    value = form.reason,
                    onValueChange = onChangeReason,
                    label = { Text("Alasan Koreksi Wajib") },
                    placeholder = { Text("Mis. Verifikasi ulang uang kembalian atau salah hitung lembar") },
                    minLines = 2,
                    maxLines = 3,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t10_owner_corr_reason_input")
                )

                if (form.errorMessage != null) {
                    Text(
                        text = form.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = posErrorInkColor(),
                        modifier = Modifier.testTag("t10_owner_corr_error")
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
                    .testTag("t10_owner_corr_submit_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text("Simpan Koreksi")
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
