package com.sumberbarokah.posparfumrefill.presentation.t09

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.sumberbarokah.posparfumrefill.domain.cart.CUSTOMER_LABEL_FREE_METHANOL_WASH
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutAttemptSummary
import com.sumberbarokah.posparfumrefill.domain.checkout.SettledTransactionSummary
import com.sumberbarokah.posparfumrefill.domain.checkout.StockUsageApprovalRecord
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerPhoneNormalizer
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerProfileRecord
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentMethod
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.t05.formatRupiahId
import com.sumberbarokah.posparfumrefill.presentation.theme.PosSuccess
import com.sumberbarokah.posparfumrefill.presentation.theme.posElevatedSurfaceColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posErrorInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipBorder
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posOutlinedTextFieldColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posPrimaryButtonColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posSuccessInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posWarningInkColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun T09CheckoutDialog(
    state: T09CheckoutUiState,
    onUpdateCustomerName: (String) -> Unit,
    onUpdateCustomerContact: (String) -> Unit,
    onAddPaymentRow: () -> Unit,
    onRemovePaymentRow: (String) -> Unit,
    onUpdatePaymentMethod: (String, PaymentMethod) -> Unit,
    onUpdatePaymentAmount: (String, String) -> Unit,
    onUpdatePaymentReferenceNote: (String, String) -> Unit,
    onFillRemaining: (String) -> Unit,
    onSubmitCheckout: () -> Unit,
    onRequestUsageApproval: (UsageApprovalCandidateUi) -> Unit,
    onDismiss: () -> Unit,
    onOpenReceipt: ((String) -> Unit)? = null,
    onSearchCustomers: ((String) -> Unit)? = null,
    onSelectRegisteredCustomer: ((CustomerProfileRecord) -> Unit)? = null,
    onClearRegisteredCustomer: (() -> Unit)? = null,
    onToggleRedeemBisi: ((Boolean) -> Unit)? = null,
    onSelectBisiCartLine: ((String) -> Unit)? = null
) {
    val settled = state.lastSettledTransaction

    AlertDialog(
        onDismissRequest = { if (!state.isSubmitting && settled == null) onDismiss() },
        properties = DialogProperties(dismissOnClickOutside = settled == null),
        containerColor = posElevatedSurfaceColor(),
        modifier = Modifier.testTag("t09_checkout_dialog"),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (settled != null) Icons.Rounded.CheckCircle else Icons.Rounded.ShoppingCart,
                    contentDescription = null,
                    tint = if (settled != null) posSuccessInkColor() else MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (settled != null) "Transaksi Selesai" else "Pembayaran & Checkout",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            }
        },
        text = {
            if (settled != null) {
                SettledTransactionReceiptBody(summary = settled)
            } else {
                CheckoutPaymentFormBody(
                    state = state,
                    onUpdateCustomerName = onUpdateCustomerName,
                    onUpdateCustomerContact = onUpdateCustomerContact,
                    onAddPaymentRow = onAddPaymentRow,
                    onRemovePaymentRow = onRemovePaymentRow,
                    onUpdatePaymentMethod = onUpdatePaymentMethod,
                    onUpdatePaymentAmount = onUpdatePaymentAmount,
                    onUpdatePaymentReferenceNote = onUpdatePaymentReferenceNote,
                    onFillRemaining = onFillRemaining,
                    onRequestUsageApproval = onRequestUsageApproval,
                    onSearchCustomers = onSearchCustomers,
                    onSelectRegisteredCustomer = onSelectRegisteredCustomer,
                    onClearRegisteredCustomer = onClearRegisteredCustomer,
                    onToggleRedeemBisi = onToggleRedeemBisi,
                    onSelectBisiCartLine = onSelectBisiCartLine
                )
            }
        },
        confirmButton = {
            if (settled != null) {
                Button(
                    onClick = onDismiss,
                    colors = posPrimaryButtonColors(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("t09_checkout_done_button")
                ) {
                    Text("Tutup")
                }
            } else {
                val exactMatch = state.remainingPaymentBalance == 0L
                Button(
                    onClick = onSubmitCheckout,
                    enabled = !state.isSubmitting && exactMatch,
                    colors = posPrimaryButtonColors(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("t09_submit_checkout_button")
                ) {
                    if (state.isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Memproses...")
                    } else {
                        Text("Bayar & Selesaikan")
                    }
                }
            }
        },
        dismissButton = {
            if (settled == null) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !state.isSubmitting,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("t09_cancel_checkout_button")
                ) {
                    Text("Batal")
                }
            } else if (onOpenReceipt != null) {
                OutlinedButton(
                    onClick = { onOpenReceipt(settled.transactionId) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("t09_open_receipt_button")
                ) {
                    Text("Lihat Struk")
                }
            }
        }
    )
}

@Composable
private fun CheckoutPaymentFormBody(
    state: T09CheckoutUiState,
    onUpdateCustomerName: (String) -> Unit,
    onUpdateCustomerContact: (String) -> Unit,
    onAddPaymentRow: () -> Unit,
    onRemovePaymentRow: (String) -> Unit,
    onUpdatePaymentMethod: (String, PaymentMethod) -> Unit,
    onUpdatePaymentAmount: (String, String) -> Unit,
    onUpdatePaymentReferenceNote: (String, String) -> Unit,
    onFillRemaining: (String) -> Unit,
    onRequestUsageApproval: (UsageApprovalCandidateUi) -> Unit,
    onSearchCustomers: ((String) -> Unit)? = null,
    onSelectRegisteredCustomer: ((CustomerProfileRecord) -> Unit)? = null,
    onClearRegisteredCustomer: (() -> Unit)? = null,
    onToggleRedeemBisi: ((Boolean) -> Unit)? = null,
    onSelectBisiCartLine: ((String) -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Ringkasan angka pelanggan (tanpa volume ml metanol/HPP)
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SummaryAmountRow(label = "Subtotal Kotor", amount = state.grossTotal)
                if (state.discountTotal.amount > 0L) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Diskon (${state.discountName ?: "Promo"})",
                            style = MaterialTheme.typography.bodySmall,
                            color = posSuccessInkColor(),
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "-${formatRupiahId(state.discountTotal)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = posSuccessInkColor()
                        )
                    }
                }
                if (state.appliedPromotions.isNotEmpty() || state.bonusItemsPreview.isNotEmpty() || state.bonusPointsPreview > 0L) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.testTag("t09_promo_preview_box")
                    ) {
                        state.appliedPromotions.forEach { promo ->
                            val details = buildList {
                                if (promo.actualDiscountRupiah > 0L) {
                                    add("-${formatRupiahId(Rupiah(promo.actualDiscountRupiah))}")
                                }
                                promo.grantedBonusItem?.let { item ->
                                    val qtyTxt = if (item.quantityMl > 0) "${item.quantityMl} ml" else "${item.quantityUnits} unit"
                                    add("Bonus ${item.label ?: qtyTxt}")
                                }
                                if (promo.rewardPointsBonus > 0L) {
                                    add("+${promo.rewardPointsBonus} poin")
                                }
                            }.joinToString(" • ")
                            if (details.isNotEmpty()) {
                                Text(
                                    text = "Promo ${promo.rule.name}: $details",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = posSuccessInkColor()
                                )
                            }
                        }
                    }
                }
                if (state.hasFreeWashSelected) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = CUSTOMER_LABEL_FREE_METHANOL_WASH,
                            style = MaterialTheme.typography.bodySmall,
                            color = posSuccessInkColor()
                        )
                        Text(
                            text = "Gratis",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = posSuccessInkColor()
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Grand Total",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = formatRupiahId(state.grandTotal),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("t09_dialog_grand_total")
                    )
                }
            }
        }

        // Pilihan Pelanggan Terdaftar (T16) — opsional; default tetap Pelanggan Umum
        if (onSearchCustomers != null && onSelectRegisteredCustomer != null && onClearRegisteredCustomer != null) {
            val selectedMember = state.selectedCustomer
            if (selectedMember != null) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.30f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t09_selected_customer_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Member: ${selectedMember.memberNumber}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = selectedMember.name,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = onClearRegisteredCustomer,
                            enabled = !state.isSubmitting,
                            modifier = Modifier.testTag("t09_clear_selected_customer_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Ganti ke Pelanggan Umum"
                            )
                        }
                    }
                }
            } else {
                OutlinedTextField(
                    value = state.customerSearchQuery,
                    onValueChange = onSearchCustomers,
                    label = { Text("Cari Member CST / Nama / WA (Opsional)") },
                    singleLine = true,
                    enabled = !state.isSubmitting,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t09_customer_search_input")
                )
                if (state.customerSearchResults.isNotEmpty()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.testTag("t09_customer_search_results")
                    ) {
                        state.customerSearchResults.take(5).forEach { candidate ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                onClick = { onSelectRegisteredCustomer(candidate) },
                                enabled = !state.isSubmitting,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("t09_pick_customer_${candidate.memberNumber}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${candidate.memberNumber} • ${candidate.name}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        candidate.normalizedPhone?.let { phone ->
                                            Text(
                                                text = CustomerPhoneNormalizer.formatForDisplay(phone),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Pilih",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Penukaran Reward BISI terintegrasi Checkout
        if (state.selectedCustomer != null && state.customerBisiRewardBalance > 0L) {
            val maxFreeMl = state.bisiMaxFreeRefillMl
            val isLimitConfigured = maxFreeMl != null && maxFreeMl > 0
            val canToggleBisi = state.bisiEnabled && isLimitConfigured && state.bisiEligibleRefillLines.isNotEmpty()
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = if (state.redeemBisiReward) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                },
                border = BorderStroke(
                    1.dp,
                    if (isLimitConfigured) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                    else MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("t09_bisi_redemption_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Reward BISI Tersedia: ${state.customerBisiRewardBalance}x (${state.bisiRewardLabel})",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    if (!state.bisiEnabled) {
                        Text(
                            text = "Program BISI sedang dinonaktifkan oleh Pemilik Toko.",
                            style = MaterialTheme.typography.bodySmall,
                            color = posErrorInkColor()
                        )
                    } else if (!isLimitConfigured) {
                        Text(
                            text = "Penukaran BISI diblokir: Pemilik Toko belum mengatur batas maksimal ml gratis BISI.",
                            style = MaterialTheme.typography.bodySmall,
                            color = posErrorInkColor(),
                            modifier = Modifier.testTag("t09_bisi_blocked_notice")
                        )
                    } else if (state.bisiEligibleRefillLines.isEmpty()) {
                        Text(
                            text = "Tambahkan item refill parfum ke keranjang untuk menukar reward BISI.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Tukar 1x Reward BISI",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = "Maks. gratis ${maxFreeMl} ml; kelebihan volume menjadi refill berbayar.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = state.redeemBisiReward,
                                enabled = canToggleBisi && !state.isSubmitting && onToggleRedeemBisi != null,
                                onCheckedChange = { checked -> onToggleRedeemBisi?.invoke(checked) },
                                modifier = Modifier.testTag("t09_redeem_bisi_switch")
                            )
                        }

                        if (state.redeemBisiReward && state.bisiEligibleRefillLines.size > 1 && onSelectBisiCartLine != null) {
                            Text(
                                text = "Pilih item refill untuk reward BISI:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            state.bisiEligibleRefillLines.forEach { option ->
                                FilterChip(
                                    selected = option.cartLineId == state.selectedBisiCartLineId,
                                    enabled = !state.isSubmitting,
                                    onClick = { onSelectBisiCartLine(option.cartLineId) },
                                    label = { Text("${option.productName} (${option.fillMl} ml)") },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("t09_bisi_line_${option.cartLineId}")
                                )
                            }
                        }

                        state.bisiAllocationPreview?.takeIf { state.redeemBisiReward }?.let { alloc ->
                            val excessText = if (alloc.paidExcessMl > 0) {
                                " • Kelebihan berbayar: ${alloc.paidExcessMl} ml (${formatRupiahId(Rupiah(alloc.paidExcessSubtotalRupiah))})"
                            } else {
                                " • Penuh gratis (Rp 0 untuk item ini)"
                            }
                            Text(
                                text = "Gratis BISI: ${alloc.freeRefillMl} ml (-${formatRupiahId(Rupiah(alloc.freeValueRupiah))})$excessText",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = posSuccessInkColor(),
                                modifier = Modifier.testTag("t09_bisi_allocation_preview")
                            )
                        }
                    }
                }
            }
        }

        // Data Pelanggan Opsional (snapshot)
        if (state.selectedCustomer == null) {
            OutlinedTextField(
                value = state.customerName,
                onValueChange = onUpdateCustomerName,
                label = { Text("Nama Pelanggan (Opsional)") },
                placeholder = { Text("Default: Pelanggan Umum") },
                singleLine = true,
                enabled = !state.isSubmitting,
                colors = posOutlinedTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("t09_customer_name_input")
            )
        }
        OutlinedTextField(
            value = state.customerContact,
            onValueChange = onUpdateCustomerContact,
            label = { Text("Kontak Struk / No. HP (Opsional)") },
            singleLine = true,
            enabled = !state.isSubmitting,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            colors = posOutlinedTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("t09_customer_contact_input")
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Metode Pembayaran",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
            )
            if (state.paymentRows.size < 5) {
                TextButton(
                    onClick = onAddPaymentRow,
                    enabled = !state.isSubmitting,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("t09_add_split_payment_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Tambah Split")
                }
            }
        }

        state.paymentRows.forEachIndexed { index, row ->
            PaymentRowCard(
                index = index,
                row = row,
                canRemove = state.paymentRows.size > 1,
                isSubmitting = state.isSubmitting,
                showFillRemaining = state.remainingPaymentBalance != 0L,
                onSelectMethod = { method -> onUpdatePaymentMethod(row.id, method) },
                onChangeAmount = { raw -> onUpdatePaymentAmount(row.id, raw) },
                onChangeNote = { note -> onUpdatePaymentReferenceNote(row.id, note) },
                onFillRemaining = { onFillRemaining(row.id) },
                onRemove = { onRemovePaymentRow(row.id) }
            )
        }

        // Balance status
        val remaining = state.remainingPaymentBalance
        val balanceColor = if (remaining == 0L) posSuccessInkColor() else posErrorInkColor()
        val balanceLabel = when {
            remaining == 0L -> "Pembayaran pas (${formatRupiahId(Rupiah(state.totalEnteredPayment))})"
            remaining > 0L -> "Kurang bayar: ${formatRupiahId(Rupiah(remaining))}"
            else -> "Kelebihan bayar: ${formatRupiahId(Rupiah(-remaining))} (total wajib pas)"
        }
        Text(
            text = balanceLabel,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = balanceColor,
            modifier = Modifier.testTag("t09_payment_balance_status")
        )

        if (!state.errorMessage.isNullOrBlank()) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("t09_checkout_error_box")
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = state.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = posErrorInkColor()
                    )
                    if (state.canRequestUsageApproval && state.approvalCandidates.isNotEmpty()) {
                        Text(
                            text = "Ajukan persetujuan batas pemakaian ke Pemilik Toko:",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        state.approvalCandidates.forEach { candidate ->
                            OutlinedButton(
                                onClick = { onRequestUsageApproval(candidate) },
                                enabled = !state.isRequestingApproval,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("t09_request_approval_${candidate.cartLineId}")
                            ) {
                                Text("Ajukan Approval: ${candidate.productName}")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentRowCard(
    index: Int,
    row: PaymentDraftRow,
    canRemove: Boolean,
    isSubmitting: Boolean,
    showFillRemaining: Boolean,
    onSelectMethod: (PaymentMethod) -> Unit,
    onChangeAmount: (String) -> Unit,
    onChangeNote: (String) -> Unit,
    onFillRemaining: () -> Unit,
    onRemove: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("t09_payment_row_$index")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Pembayaran #${index + 1}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
                if (canRemove) {
                    IconButton(
                        onClick = onRemove,
                        enabled = !isSubmitting,
                        modifier = Modifier.testTag("t09_remove_payment_row_$index")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Hapus baris pembayaran",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PaymentMethod.entries.forEach { method ->
                    val selected = row.method == method
                    FilterChip(
                        selected = selected,
                        enabled = !isSubmitting,
                        onClick = { onSelectMethod(method) },
                        colors = posFilterChipColors(),
                        border = posFilterChipBorder(selected = selected, enabled = !isSubmitting),
                        label = { Text(paymentMethodLabel(method)) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("t09_payment_method_${index}_${method.name}")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = row.amountRaw,
                    onValueChange = onChangeAmount,
                    label = { Text("Nominal (Rp)") },
                    singleLine = true,
                    enabled = !isSubmitting,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("t09_payment_amount_$index")
                )
                if (showFillRemaining) {
                    OutlinedButton(
                        onClick = onFillRemaining,
                        enabled = !isSubmitting,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("t09_fill_remaining_$index")
                    ) {
                        Text("Pas-kan")
                    }
                }
            }

            if (row.method != PaymentMethod.CASH) {
                Text(
                    text = "Catat bukti pembayaran ${paymentMethodLabel(row.method)} secara manual (tidak terhubung ke gateway).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedTextField(
                value = row.referenceNote,
                onValueChange = onChangeNote,
                label = { Text("Catatan Referensi (Opsional)") },
                singleLine = true,
                enabled = !isSubmitting,
                colors = posOutlinedTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("t09_payment_note_$index")
            )
        }
    }
}

@Composable
private fun SettledTransactionReceiptBody(summary: SettledTransactionSummary) {
    val dateText = SimpleDateFormat("dd MMM yyyy HH:mm", Locale("id", "ID"))
        .format(Date(summary.settledAtEpochMillis))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .testTag("t09_checkout_success_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = PosSuccess.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, PosSuccess.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = summary.transactionNumber,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = posSuccessInkColor(),
                    modifier = Modifier.testTag("t09_settled_trx_number")
                )
                Text(
                    text = "$dateText • Kasir: ${summary.cashierNameSnapshot}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val memberSnap = summary.customerMemberNumberSnapshot?.trim()?.takeIf { it.isNotEmpty() }
                if (memberSnap != null) {
                    Text(
                        text = "No. Member: $memberSnap",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("t09_settled_member_number")
                    )
                }
                val customCustomerName = summary.customerNameSnapshot
                    .trim()
                    .takeIf { it.isNotEmpty() && !it.equals("Pelanggan Umum", ignoreCase = true) }
                if (customCustomerName != null) {
                    Text(
                        text = "Pelanggan: $customCustomerName",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        summary.lines.forEach { line ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${line.itemNameSnapshot} (${line.quantity} ${line.unitType.name.lowercase()})",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium)
                    )
                    if (line.services.isNotEmpty()) {
                        Text(
                            text = "${line.services.first().customerDisplayLabel}: Gratis",
                            style = MaterialTheme.typography.labelSmall,
                            color = posSuccessInkColor()
                        )
                    }
                }
                Text(
                    text = formatRupiahId(line.netTotal),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        SummaryAmountRow(label = "Subtotal Kotor", amount = summary.grossTotal)
        if (summary.discountTotal.amount > 0L) {
            val discountLabel = summary.discountApplication?.policyNameSnapshot
                ?: summary.promotionApplications.firstOrNull()?.promotionNameSnapshot
                ?: "Promo"
            SummaryAmountRow(
                label = "Diskon ($discountLabel)",
                amount = summary.discountTotal,
                prefix = "-"
            )
        }
        summary.promotionApplications.forEach { promo ->
            if (!promo.rewardReference.isNullOrBlank()) {
                Text(
                    text = "Promo: ${promo.promotionNameSnapshot} (${promo.rewardReference})",
                    style = MaterialTheme.typography.labelSmall,
                    color = posSuccessInkColor()
                )
            }
        }
        if (summary.earnedLoyaltyPoints > 0L || summary.bisiVisitRecorded || summary.bisiRewardEarned || summary.bisiRewardRedeemed) {
            val loyaltyNote = buildString {
                if (summary.earnedLoyaltyPoints > 0L) {
                    append("+${summary.earnedLoyaltyPoints} poin loyalitas")
                }
                if (summary.bisiVisitRecorded) {
                    if (isNotEmpty()) append(" • ")
                    append("+1 kunjungan BISI")
                }
                if (summary.bisiRewardEarned) {
                    if (isNotEmpty()) append(" • ")
                    append("Reward BISI tercapai!")
                }
            }
            if (loyaltyNote.isNotBlank()) {
                Text(
                    text = loyaltyNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = posSuccessInkColor()
                )
            }
            if (summary.bisiRewardRedeemed) {
                val excessSuffix = (summary.bisiPaidExcessMl ?: 0).takeIf { it > 0 }?.let {
                    " • Kelebihan berbayar: $it ml"
                }.orEmpty()
                Text(
                    text = "Reward BISI ditukar: ${summary.bisiFreeRefillMl ?: 0} ml gratis (maks. ${summary.bisiMaxFreeRefillMlSnapshot ?: 0} ml)$excessSuffix",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = posSuccessInkColor(),
                    modifier = Modifier.testTag("t09_settled_bisi_summary")
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Total Dibayar",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = formatRupiahId(summary.grandTotal),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            text = "Rincian Pembayaran",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
        )
        summary.payments.forEach { pay ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = buildString {
                        append(paymentMethodLabel(pay.method))
                        if (!pay.referenceNote.isNullOrBlank()) {
                            append(" (${pay.referenceNote})")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = formatRupiahId(pay.amount),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium)
                )
            }
        }
    }
}

@Composable
fun T09OpenAttemptReconcileBanner(
    attempt: CheckoutAttemptSummary,
    isReconciling: Boolean,
    onReconcile: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("t09_reconcile_banner"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, posWarningInkColor().copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Warning,
                    contentDescription = "Status checkout tertunda",
                    tint = posWarningInkColor()
                )
                Text(
                    text = "Checkout Sebelumnya Tertunda (${attempt.status.name})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = "Sesi checkout sebelumnya belum selesai tercatat. Lakukan verifikasi/rekonsiliasi sebelum mengubah atau checkout ulang keranjang.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onReconcile,
                enabled = !isReconciling,
                colors = posPrimaryButtonColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("t09_reconcile_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isReconciling) "Memeriksa..." else "Rekonsiliasi Status Checkout")
            }
        }
    }
}

@Composable
fun T09OwnerPendingApprovalsCard(
    approvals: List<StockUsageApprovalRecord>,
    isMutating: Boolean,
    onRefresh: () -> Unit,
    onApprove: (String) -> Unit,
    onReject: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("t09_owner_approvals_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Persetujuan Kelebihan Batas Kasir (${approvals.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("t09_refresh_approvals_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Muat ulang permintaan persetujuan"
                    )
                }
            }
            if (approvals.isEmpty()) {
                Text(
                    text = "Tidak ada permintaan pemakaian bahan yang menunggu persetujuan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                approvals.forEach { record ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Permintaan ${record.requestedMl.value} ml (${record.inventoryItemId.value})",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = "Kasir: ${record.cashierUserId.value} • ${record.reason ?: "-"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onReject(record.id) },
                                    enabled = !isMutating,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("t09_reject_approval_${record.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Tolak")
                                }
                                Button(
                                    onClick = { onApprove(record.id) },
                                    enabled = !isMutating,
                                    colors = posPrimaryButtonColors(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("t09_approve_approval_${record.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Setujui")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryAmountRow(
    label: String,
    amount: Rupiah,
    prefix: String = ""
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "$prefix${formatRupiahId(amount)}",
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium)
        )
    }
}

private fun paymentMethodLabel(method: PaymentMethod): String = when (method) {
    PaymentMethod.CASH -> "Tunai"
    PaymentMethod.TRANSFER -> "Transfer"
    PaymentMethod.QRIS -> "QRIS"
}
