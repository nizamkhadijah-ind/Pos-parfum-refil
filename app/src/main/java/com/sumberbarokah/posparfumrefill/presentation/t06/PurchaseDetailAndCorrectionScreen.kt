package com.sumberbarokah.posparfumrefill.presentation.t06

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseCorrectionHistoryItem
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseCorrectionStatus
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseDetailLineView
import com.sumberbarokah.posparfumrefill.domain.inventory.PurchaseDetailResult
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.t05.T05Banner
import com.sumberbarokah.posparfumrefill.presentation.t05.T05BannerView
import com.sumberbarokah.posparfumrefill.presentation.t05.T05EmptyStateCard
import com.sumberbarokah.posparfumrefill.presentation.t05.T05SectionCard
import com.sumberbarokah.posparfumrefill.presentation.t05.T05SectionGroup
import com.sumberbarokah.posparfumrefill.presentation.t05.T05StatusChip
import com.sumberbarokah.posparfumrefill.presentation.t05.T05SubtleDivider
import com.sumberbarokah.posparfumrefill.presentation.t05.inventoryCategoryLabel
import com.sumberbarokah.posparfumrefill.presentation.theme.PosError
import com.sumberbarokah.posparfumrefill.presentation.theme.PosWarning
import com.sumberbarokah.posparfumrefill.presentation.theme.posElevatedSurfaceColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posErrorInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posInfoBorderColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posInfoSoftContainerColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posOutlinedTextFieldColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posPrimaryButtonColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posSuccessInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posWarningInkColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PurchaseDetailAndCorrectionScreen(
    detail: PurchaseDetailResult,
    isLoadingDetail: Boolean,
    banner: T05Banner?,
    isWide: Boolean,
    onBack: () -> Unit,
    onOpenCorrection: (PurchaseDetailResult) -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = true) { onBack() }

    val purchase = detail.history.originalPurchase
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("t06_purchase_detail_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = if (isWide) 880.dp else 600.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (banner != null) {
                T05BannerView(banner = banner, onDismiss = onDismissBanner)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("t06_purchase_detail_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Kembali ke daftar pembelian"
                    )
                }
                Text(
                    text = "Detail Nota ${purchase.purchaseNumber}",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                if (isLoadingDetail) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp))
                }
            }

            T05SectionCard(title = "Header Nota Asli (Permanen / Tidak Dapat Diubah)") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    T05StatusChip(text = purchase.status, severity = MessageSeverity.SUCCESS)
                    T05StatusChip(text = "Read-Only Permanen", severity = MessageSeverity.INFO)
                }
                Text(
                    text = "Tanggal Pembelian: ${formatEpochMillisId(purchase.purchaseAtEpochMillis)}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Supplier Awal: ${purchase.supplierNameSnapshot ?: "-"}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Supplier Efektif: ${detail.history.effectiveSupplierNameSnapshot ?: "-"}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Text(
                    text = "Biaya Tambahan: ${formatRupiahIdr(purchase.additionalCost)}",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (!purchase.notes.isNullOrBlank()) {
                    Text(
                        text = "Catatan Awal: ${purchase.notes}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!detail.history.effectiveNotes.isNullOrBlank() &&
                    detail.history.effectiveNotes != purchase.notes
                ) {
                    Text(
                        text = "Catatan Efektif: ${detail.history.effectiveNotes}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }

                T05SubtleDivider()

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricBlock("Modal Awal Nota", formatRupiahIdr(detail.totalInitialAcquisitionCost))
                    MetricBlock("Modal Efektif Nota", formatRupiahIdr(detail.totalEffectiveAcquisitionCost))
                    MetricBlock(
                        "Modal Efektif Tersisa",
                        formatRupiahIdr(detail.totalCurrentRemainingValue),
                        highlight = true
                    )
                }

                Button(
                    onClick = { onOpenCorrection(detail) },
                    colors = posPrimaryButtonColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("t06_open_correction_button")
                ) {
                    Icon(imageVector = Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ajukan Koreksi Append-Only")
                }
            }

            T05SectionGroup(
                title = "Baris Nota & Status Batch Inventori",
                subtitle = "Membedakan biaya perolehan awal vs nilai modal efektif tersisa saat ini."
            ) {
                detail.linesWithItemInfo.forEach { lineView ->
                    PurchaseDetailLineCard(lineView = lineView)
                }
            }

            T05SectionGroup(
                title = "Riwayat Koreksi Nota (Append-Only)",
                subtitle = "Setiap pengajuan koreksi tercatat lengkap beserta alasan, pelaku, dan dampak nilai."
            ) {
                if (detail.history.corrections.isEmpty()) {
                    T05EmptyStateCard(
                        title = "Belum Ada Koreksi",
                        subtitle = "Nota ini belum memiliki riwayat koreksi.",
                        testTag = "t06_correction_history_empty"
                    )
                } else {
                    detail.history.corrections.forEach { item ->
                        PurchaseCorrectionHistoryCard(item = item)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun MetricBlock(
    label: String,
    value: String,
    highlight: Boolean = false
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = if (highlight) posSuccessInkColor() else MaterialTheme.colorScheme.onSurface
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PurchaseDetailLineCard(lineView: PurchaseDetailLineView) {
    val snap = lineView.snapshot
    val origLine = snap.purchaseLine
    val batch = snap.originalBatch
    val unitSuffix = unitTypeShortLabel(origLine.unitType)

    T05SectionCard(modifier = Modifier.testTag("t06_detail_line_${origLine.id}")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = lineView.itemName,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = inventoryCategoryLabel(lineView.itemCategory),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            T05StatusChip(
                text = "Sisa ${batch.remainingQuantity} $unitSuffix",
                severity = if (batch.remainingQuantity > 0) MessageSeverity.SUCCESS else MessageSeverity.WARNING
            )
        }

        Surface(
            shape = MaterialTheme.shapes.medium,
            color = posInfoSoftContainerColor(),
            border = BorderStroke(1.dp, posInfoBorderColor())
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Biaya Perolehan Awal",
                    style = MaterialTheme.typography.labelLarge
                )
                Text(
                    text = "Qty Awal: ${origLine.quantity} $unitSuffix • Harga Beli: ${formatRupiahIdr(origLine.purchasePriceTotal)} + Alokasi: ${formatRupiahIdr(origLine.allocatedAdditionalCost)}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Modal Awal: ${formatRupiahIdr(origLine.acquisitionCostTotal)} • Harga Satuan Awal: ${formatUnitCostScaledIdr(batch.unitCostScaled, batch.unitType)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MetricBlock("Qty Efektif", "${snap.effectiveQuantity} $unitSuffix")
            MetricBlock("Terpakai", "${snap.consumedQuantity} $unitSuffix")
            MetricBlock("Modal Efektif", formatRupiahIdr(snap.effectiveAcquisitionCostTotal))
            MetricBlock(
                "Nilai Modal Efektif Tersisa",
                formatRupiahIdr(batch.remainingAcquisitionCostTotal),
                highlight = true
            )
        }

        if (snap.totalRemainingInventoryValueDelta != 0L || snap.totalConsumedCogsDelta != 0L) {
            Text(
                text = "Dampak Koreksi — Delta Nilai Sisa: ${formatSignedRupiahIdr(snap.totalRemainingInventoryValueDelta)} • Delta HPP Terpakai: ${formatSignedRupiahIdr(snap.totalConsumedCogsDelta)}",
                style = MaterialTheme.typography.labelMedium,
                color = posWarningInkColor()
            )
        }
    }
}

@Composable
private fun PurchaseCorrectionHistoryCard(item: PurchaseCorrectionHistoryItem) {
    val c = item.correction
    val isApplied = c.status == PurchaseCorrectionStatus.APPLIED
    T05SectionCard(modifier = Modifier.testTag("t06_correction_card_${c.id}")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = c.correctionNumber,
                style = MaterialTheme.typography.titleMedium
            )
            T05StatusChip(
                text = c.status.name,
                severity = if (isApplied) MessageSeverity.SUCCESS else MessageSeverity.ERROR
            )
        }
        Text(
            text = "Oleh ${item.actorDisplayName ?: c.createdBy.value} • ${formatEpochMillisId(c.appliedAtEpochMillis ?: c.createdAtEpochMillis)}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "Alasan: ${c.reason}",
            style = MaterialTheme.typography.bodyMedium
        )
        if (!isApplied && !item.rejectionDetail.isNullOrBlank()) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = PosError.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, PosError.copy(alpha = 0.35f))
            ) {
                Text(
                    text = "Ditolak: ${item.rejectionDetail}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = posErrorInkColor(),
                    modifier = Modifier.padding(10.dp)
                )
            }
        }
        if (c.oldSupplierSnapshot != c.newSupplierSnapshot) {
            Text(
                text = "Supplier: ${c.oldSupplierSnapshot ?: "-"} → ${c.newSupplierSnapshot ?: "-"}",
                style = MaterialTheme.typography.labelMedium
            )
        }
        if (c.oldNotes != c.newNotes) {
            Text(
                text = "Catatan: ${c.oldNotes ?: "-"} → ${c.newNotes ?: "-"}",
                style = MaterialTheme.typography.labelMedium
            )
        }
        item.lines.forEach { lineView ->
            val cl = lineView.correctionLine
            val unitSuffix = unitTypeShortLabel(lineView.unitType)
            Text(
                text = "${purchaseCorrectionFieldLabel(cl.fieldCode)}: ${cl.oldValue} → ${cl.newValue} | Sisa batch: ${cl.remainingQuantityBefore} → ${cl.remainingQuantityAfter} $unitSuffix",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Delta nilai sisa: ${formatSignedRupiahIdr(cl.remainingInventoryValueDelta)} • Delta HPP terpakai: ${formatSignedRupiahIdr(cl.consumedCogsDelta)}${cl.ledgerId?.let { " • Ledger: ${it.take(8)}" } ?: ""}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun PurchaseCorrectionDialog(
    dialog: PurchaseCorrectionDialogState,
    isSubmitting: Boolean,
    onUpdateHeader: (supplier: String?, notes: String?, reason: String?, ownerPin: String?) -> Unit,
    onUpdateLine: (purchaseLineId: String, newQty: String?, newPrice: String?) -> Unit,
    onGoToStockAdjustment: () -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(enabled = true) { if (!isSubmitting) onDismiss() }
    val fieldColors = posOutlinedTextFieldColors()

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        containerColor = posElevatedSurfaceColor(),
        title = { Text("Koreksi Append-Only ${dialog.purchaseNumber}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .testTag("t06_correction_dialog"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = posInfoSoftContainerColor(),
                    border = BorderStroke(1.dp, posInfoBorderColor())
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(imageVector = Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Hanya supplier, catatan, kuantitas, dan harga beli baris yang dapat dikoreksi. Identitas item tidak dapat diubah.",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                if (!dialog.consumedWarning.isNullOrBlank()) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = PosWarning.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, PosWarning.copy(alpha = 0.45f)),
                        modifier = Modifier.testTag("t06_corr_consumed_warning")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Warning,
                                    contentDescription = "Peringatan stok terpakai",
                                    tint = posWarningInkColor(),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = dialog.consumedWarning,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            OutlinedButton(
                                onClick = onGoToStockAdjustment,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("t06_corr_goto_stock_adjustment")
                            ) {
                                Text("Buka Penyesuaian Stok")
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = dialog.supplierNameSnapshotRaw,
                    onValueChange = { onUpdateHeader(it, null, null, null) },
                    label = { Text("Supplier Efektif (Opsional)") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t06_corr_supplier_input")
                )

                OutlinedTextField(
                    value = dialog.notesRaw,
                    onValueChange = { onUpdateHeader(null, it, null, null) },
                    label = { Text("Catatan Efektif (Opsional)") },
                    maxLines = 2,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t06_corr_notes_input")
                )

                dialog.lineDrafts.forEachIndexed { index, draft ->
                    val unitSuffix = unitTypeShortLabel(draft.unitType)
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "${draft.itemName} (Identitas terkunci)",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Efektif saat ini: ${draft.effectiveQuantity} $unitSuffix (Terpakai: ${draft.consumedQuantity} $unitSuffix) • Harga: ${formatRupiahIdr(draft.effectivePurchasePriceTotal)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = draft.newQuantityRaw,
                                    onValueChange = { onUpdateLine(draft.purchaseLineId, it.filter(Char::isDigit), null) },
                                    label = { Text("Qty Baru ($unitSuffix)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    isError = dialog.fieldErrors.containsKey("${draft.purchaseLineId}_qty"),
                                    supportingText = dialog.fieldErrors["${draft.purchaseLineId}_qty"]?.let { e -> { Text(e) } },
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .weight(0.42f)
                                        .testTag("t06_corr_line_qty_$index")
                                )
                                OutlinedTextField(
                                    value = draft.newPurchasePriceTotalRaw,
                                    onValueChange = { onUpdateLine(draft.purchaseLineId, null, it.filter(Char::isDigit)) },
                                    label = { Text("Harga Beli Baru (Rp)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    isError = dialog.fieldErrors.containsKey("${draft.purchaseLineId}_price"),
                                    supportingText = dialog.fieldErrors["${draft.purchaseLineId}_price"]?.let { e -> { Text(e) } },
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .weight(0.58f)
                                        .testTag("t06_corr_line_price_$index")
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = dialog.reasonRaw,
                    onValueChange = { onUpdateHeader(null, null, it, null) },
                    label = { Text("Alasan Koreksi (Wajib)") },
                    isError = dialog.fieldErrors.containsKey("reason"),
                    supportingText = dialog.fieldErrors["reason"]?.let { err -> { Text(err) } },
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t06_corr_reason_input")
                )

                OutlinedTextField(
                    value = dialog.ownerPinRaw,
                    onValueChange = { onUpdateHeader(null, null, null, it.filter(Char::isDigit)) },
                    label = { Text("PIN Pemilik / OWNER (Wajib)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    isError = dialog.fieldErrors.containsKey("owner_pin"),
                    supportingText = dialog.fieldErrors["owner_pin"]?.let { err -> { Text(err) } },
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t06_corr_owner_pin_input")
                )

                dialog.fieldErrors["correction"]?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodyMedium,
                        color = posErrorInkColor(),
                        modifier = Modifier.testTag("t06_corr_general_error")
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
                    .testTag("t06_corr_submit_button")
            ) {
                Text(if (isSubmitting) "Memproses..." else "Kirim Koreksi")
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
