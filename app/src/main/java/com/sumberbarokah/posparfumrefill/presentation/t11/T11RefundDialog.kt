package com.sumberbarokah.posparfumrefill.presentation.t11

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentMethod
import com.sumberbarokah.posparfumrefill.domain.refund.RefundCalculator
import com.sumberbarokah.posparfumrefill.domain.refund.RefundMode
import com.sumberbarokah.posparfumrefill.presentation.theme.posElevatedSurfaceColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posPrimaryButtonColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posSuccessInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posWarningInkColor

@Composable
fun T11RefundDialog(
    form: T11RefundFormState,
    isSubmitting: Boolean,
    onSelectMode: (RefundMode) -> Unit,
    onToggleLineSelected: (String, Boolean) -> Unit,
    onUpdateLineQuantity: (String, Int) -> Unit,
    onToggleLineRestock: (String, Boolean) -> Unit,
    onUpdateLineRestockQuantity: (String, Int) -> Unit,
    onAddPaymentRow: () -> Unit,
    onRemovePaymentRow: (String) -> Unit,
    onUpdatePaymentMethod: (String, PaymentMethod) -> Unit,
    onUpdatePaymentAmount: (String, String) -> Unit,
    onUpdatePaymentReference: (String, String) -> Unit,
    onFillRemaining: (String) -> Unit,
    onSelectCashSession: (String) -> Unit,
    onUpdateReason: (String) -> Unit,
    onProceedToConfirm: () -> Unit,
    onBackFromConfirm: () -> Unit,
    onSubmitConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 600.dp)
                .testTag("t11_refund_dialog"),
            shape = MaterialTheme.shapes.extraLarge,
            color = posElevatedSurfaceColor(),
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (form.showConfirmationStep) {
                        "Konfirmasi Refund ${form.transactionNumber}"
                    } else {
                        "Refund Transaksi ${form.transactionNumber}"
                    },
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = "Nominal refund dihitung otomatis dari snapshot harga & alokasi diskon transaksi asal (tidak menerima nominal bebas).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                form.validationError?.let { errorMsg ->
                    Surface(
                        modifier = Modifier.fillMaxWidth().testTag("t11_refund_error_box"),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            text = errorMsg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (form.showConfirmationStep) {
                    RefundConfirmationStep(
                        form = form,
                        isSubmitting = isSubmitting,
                        onBack = onBackFromConfirm,
                        onConfirm = onSubmitConfirm
                    )
                } else {
                    RefundFormEditorStep(
                        form = form,
                        onSelectMode = onSelectMode,
                        onToggleLineSelected = onToggleLineSelected,
                        onUpdateLineQuantity = onUpdateLineQuantity,
                        onToggleLineRestock = onToggleLineRestock,
                        onUpdateLineRestockQuantity = onUpdateLineRestockQuantity,
                        onAddPaymentRow = onAddPaymentRow,
                        onRemovePaymentRow = onRemovePaymentRow,
                        onUpdatePaymentMethod = onUpdatePaymentMethod,
                        onUpdatePaymentAmount = onUpdatePaymentAmount,
                        onUpdatePaymentReference = onUpdatePaymentReference,
                        onFillRemaining = onFillRemaining,
                        onSelectCashSession = onSelectCashSession,
                        onUpdateReason = onUpdateReason,
                        onProceedToConfirm = onProceedToConfirm,
                        onDismiss = onDismiss
                    )
                }
            }
        }
    }
}

@Composable
private fun RefundFormEditorStep(
    form: T11RefundFormState,
    onSelectMode: (RefundMode) -> Unit,
    onToggleLineSelected: (String, Boolean) -> Unit,
    onUpdateLineQuantity: (String, Int) -> Unit,
    onToggleLineRestock: (String, Boolean) -> Unit,
    onUpdateLineRestockQuantity: (String, Int) -> Unit,
    onAddPaymentRow: () -> Unit,
    onRemovePaymentRow: (String) -> Unit,
    onUpdatePaymentMethod: (String, PaymentMethod) -> Unit,
    onUpdatePaymentAmount: (String, String) -> Unit,
    onUpdatePaymentReference: (String, String) -> Unit,
    onFillRemaining: (String) -> Unit,
    onSelectCashSession: (String) -> Unit,
    onUpdateReason: (String) -> Unit,
    onProceedToConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    // 1. Mode Selection
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = form.mode == RefundMode.FULL,
            onClick = { onSelectMode(RefundMode.FULL) },
            label = { Text("Refund Penuh") },
            modifier = Modifier.heightIn(min = 48.dp).testTag("t11_mode_full_chip")
        )
        FilterChip(
            selected = form.mode == RefundMode.PARTIAL,
            onClick = { onSelectMode(RefundMode.PARTIAL) },
            label = { Text("Refund Sebagian") },
            modifier = Modifier.heightIn(min = 48.dp).testTag("t11_mode_partial_chip")
        )
    }

    // 2. Items Picker
    Text(
        text = "Item & Kuantitas (Batas sisa: ${RefundCalculator.formatRupiah(Rupiah(form.remainingTransactionCap))})",
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
    )
    form.lines.forEach { line ->
        Surface(
            modifier = Modifier.fillMaxWidth().testTag("t11_refund_line_${line.saleLineId}"),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (form.mode == RefundMode.PARTIAL) {
                        Checkbox(
                            checked = line.selected,
                            onCheckedChange = { onToggleLineSelected(line.saleLineId, it) },
                            modifier = Modifier.testTag("t11_line_check_${line.saleLineId}")
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = line.itemNameSnapshot,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = "${line.itemType.name} • Sisa: ${line.remainingQuantity} • Nilai sisa: ${RefundCalculator.formatRupiah(Rupiah(line.remainingAmountSnapshot))}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (line.selected) {
                        Text(
                            text = RefundCalculator.formatRupiah(Rupiah(line.previewRefundAmount)),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                if (line.selected && form.mode == RefundMode.PARTIAL) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Qty refund:", style = MaterialTheme.typography.labelMedium)
                        OutlinedButton(
                            onClick = { onUpdateLineQuantity(line.saleLineId, line.refundQuantity - 1) },
                            enabled = line.refundQuantity > 1,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("-") }
                        Text(
                            text = "${line.refundQuantity} / ${line.remainingQuantity}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        OutlinedButton(
                            onClick = { onUpdateLineQuantity(line.saleLineId, line.refundQuantity + 1) },
                            enabled = line.refundQuantity < line.remainingQuantity,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("+") }
                    }
                }

                if (line.selected) {
                    if (line.isPhysicalReturnable) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Barang fisik diterima & layak jual (restock)",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = line.restockApproved,
                                onCheckedChange = { onToggleLineRestock(line.saleLineId, it) },
                                modifier = Modifier.testTag("t11_restock_switch_${line.saleLineId}")
                            )
                        }
                        if (line.restockApproved) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Qty restock:", style = MaterialTheme.typography.labelMedium)
                                OutlinedButton(
                                    onClick = { onUpdateLineRestockQuantity(line.saleLineId, line.restockQuantity - 1) },
                                    enabled = line.restockQuantity > 1,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) { Text("-") }
                                Text(
                                    text = "${line.restockQuantity} / ${line.refundQuantity}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                OutlinedButton(
                                    onClick = { onUpdateLineRestockQuantity(line.saleLineId, line.restockQuantity + 1) },
                                    enabled = line.restockQuantity < line.refundQuantity,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) { Text("+") }
                            }
                        }
                    } else {
                        Text(
                            text = "Bahan refill/bibit murni tidak otomatis kembali ke stok.",
                            style = MaterialTheme.typography.labelSmall,
                            color = posWarningInkColor()
                        )
                    }
                }
            }
        }
    }

    // Total Preview
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Total Refund (Snapshot)",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
            )
            Text(
                text = RefundCalculator.formatRupiah(Rupiah(form.computedTotalRefund)),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("t11_computed_total_text")
            )
        }
    }

    // 3. Payment Method Breakdown
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Metode Pengembalian Dana",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
        )
        TextButton(
            onClick = onAddPaymentRow,
            modifier = Modifier.heightIn(min = 48.dp).testTag("t11_add_payment_button")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.size(4.dp))
            Text("Tambah Metode")
        }
    }

    form.payments.forEach { pay ->
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PaymentMethod.entries.forEach { method ->
                            FilterChip(
                                selected = pay.method == method,
                                onClick = { onUpdatePaymentMethod(pay.rowId, method) },
                                label = { Text(method.name) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    if (form.payments.size > 1) {
                        IconButton(onClick = { onRemovePaymentRow(pay.rowId) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Hapus metode")
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = pay.amountRaw,
                        onValueChange = { onUpdatePaymentAmount(pay.rowId, it) },
                        label = { Text("Nominal (Rp)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f).testTag("t11_payment_amount_${pay.method.name.lowercase()}")
                    )
                    OutlinedButton(
                        onClick = { onFillRemaining(pay.rowId) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Pas")
                    }
                }
                OutlinedTextField(
                    value = pay.referenceNote,
                    onValueChange = { onUpdatePaymentReference(pay.rowId, it) },
                    label = { Text("Catatan referensi (opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    Text(
        text = if (form.paymentDifference == 0L) {
            "Total metode sesuai dengan nilai refund."
        } else {
            "Selisih metode terhadap nilai refund: ${RefundCalculator.formatRupiah(Rupiah(kotlin.math.abs(form.paymentDifference)))}"
        },
        style = MaterialTheme.typography.labelSmall,
        color = if (form.paymentDifference == 0L) posSuccessInkColor() else posWarningInkColor()
    )

    // 4. Open Cash Session Picker (required if CASH payment exists)
    if (form.hasCashPayment) {
        Text(
            text = "Pilih Sesi Kasir Aktif (OPEN) untuk Refund Tunai",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
        )
        if (form.openCashSessions.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth().testTag("t11_no_open_session_warning"),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.errorContainer
            ) {
                Text(
                    text = "Belum ada sesi kas OPEN pada toko ini. Buka sesi kas terlebih dahulu sebelum refund CASH.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(10.dp)
                )
            }
        } else {
            form.openCashSessions.forEach { opt ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectCashSession(opt.sessionId) }
                        .testTag("t11_cash_session_${opt.sessionId}"),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = if (form.selectedCashSessionId == opt.sessionId) 1.5.dp else 1.dp,
                        color = if (form.selectedCashSessionId == opt.sessionId) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = form.selectedCashSessionId == opt.sessionId,
                            onClick = { onSelectCashSession(opt.sessionId) }
                        )
                        Column {
                            Text(
                                text = "Kasir: ${opt.cashierName}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = "Modal awal: ${RefundCalculator.formatRupiah(opt.openingCash)} • Status: OPEN",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    // 5. Mandatory Reason
    OutlinedTextField(
        value = form.reason,
        onValueChange = onUpdateReason,
        label = { Text("Alasan Refund (wajib)") },
        minLines = 2,
        maxLines = 4,
        modifier = Modifier.fillMaxWidth().testTag("t11_reason_input")
    )

    Spacer(modifier = Modifier.height(4.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(
            onClick = onDismiss,
            modifier = Modifier.heightIn(min = 48.dp)
        ) {
            Text("Batal")
        }
        Spacer(modifier = Modifier.size(8.dp))
        Button(
            onClick = onProceedToConfirm,
            colors = posPrimaryButtonColors(),
            modifier = Modifier.heightIn(min = 48.dp).testTag("t11_review_refund_button")
        ) {
            Text("Tinjau Ringkasan")
        }
    }
}

@Composable
private fun RefundConfirmationStep(
    form: T11RefundFormState,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onConfirm: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("t11_refund_summary_box"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Mode: ${if (form.mode == RefundMode.FULL) "Refund Penuh" else "Refund Sebagian"}", style = MaterialTheme.typography.bodyMedium)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            form.lines.filter { it.selected }.forEach { line ->
                Text(
                    text = "• ${line.itemNameSnapshot} x${line.refundQuantity} = ${RefundCalculator.formatRupiah(Rupiah(line.previewRefundAmount))}" +
                        if (line.restockApproved) " (Restock ${line.restockQuantity})" else " (Tanpa restock)",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                text = "Total Refund: ${RefundCalculator.formatRupiah(Rupiah(form.computedTotalRefund))}",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            form.payments.forEach { pay ->
                Text(
                    text = "Metode ${pay.method.name}: ${RefundCalculator.formatRupiah(Rupiah(pay.parsedAmount))}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (form.hasCashPayment) {
                Text(
                    text = "Sesi Kas OPEN: ${form.selectedCashSession?.cashierName ?: "-"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "Alasan: ${form.reason.trim()}",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(
            onClick = onBack,
            enabled = !isSubmitting,
            modifier = Modifier.heightIn(min = 48.dp)
        ) {
            Text("Ubah")
        }
        Spacer(modifier = Modifier.size(8.dp))
        Button(
            onClick = onConfirm,
            enabled = !isSubmitting,
            colors = posPrimaryButtonColors(),
            modifier = Modifier.heightIn(min = 48.dp).testTag("t11_confirm_refund_button")
        ) {
            Text(if (isSubmitting) "Memproses..." else "Konfirmasi Refund")
        }
    }
}
