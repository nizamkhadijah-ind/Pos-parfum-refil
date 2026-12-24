package com.sumberbarokah.posparfumrefill.presentation.t17

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogSearchItem
import com.sumberbarokah.posparfumrefill.domain.promotion.PromotionType
import com.sumberbarokah.posparfumrefill.domain.promotion.StackingPolicy

@Composable
fun PromotionFormDialog(
    state: PromotionFormDialogState,
    isSubmitting: Boolean,
    onUpdate: ((PromotionFormDialogState) -> PromotionFormDialogState) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
    catalogOptions: List<CatalogSearchItem> = emptyList()
) {
    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        modifier = Modifier.testTag("t17_promotion_form_dialog"),
        title = {
            Text(
                text = if (state.editingId == null) "Tambah Aturan Promosi" else "Ubah Aturan Promosi",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = state.name,
                    onValueChange = { v -> onUpdate { it.copy(name = v) } },
                    label = { Text("Nama Promosi") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t17_promo_name_input")
                )

                Text(
                    text = "Jenis Promosi",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PromotionType.entries.forEach { type ->
                        FilterChip(
                            selected = state.promotionType == type,
                            onClick = { onUpdate { it.copy(promotionType = type) } },
                            label = { Text(type.displayLabel) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                Text(
                    text = "Kebijakan Penggabungan",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StackingPolicy.entries.forEach { policy ->
                        FilterChip(
                            selected = state.stackingPolicy == policy,
                            onClick = { onUpdate { it.copy(stackingPolicy = policy) } },
                            label = { Text(policy.displayLabel) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                Text(
                    text = "Wajib isi manfaat nyata (diskon Rp/%, ml gratis, produk bonus berstok, atau bonus poin).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = state.fixedAmountRaw,
                    onValueChange = { v -> onUpdate { it.copy(fixedAmountRaw = v.filter(Char::isDigit)) } },
                    label = { Text("Diskon Nominal (Rp, opsional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t17_promo_fixed_input")
                )

                OutlinedTextField(
                    value = state.percentageRaw,
                    onValueChange = { v -> onUpdate { it.copy(percentageRaw = v.filter(Char::isDigit)) } },
                    label = { Text("Diskon Persen (0-100, opsional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t17_promo_pct_input")
                )

                OutlinedTextField(
                    value = state.maxDiscountRaw,
                    onValueChange = { v -> onUpdate { it.copy(maxDiscountRaw = v.filter(Char::isDigit)) } },
                    label = { Text("Maks. Diskon (Rp, opsional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = state.bonusProductId,
                    onValueChange = { v -> onUpdate { it.copy(bonusProductId = v) } },
                    label = { Text("ID Produk Bonus Stok (opsional, untuk bonus/hadiah)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t17_promo_bonus_product_input")
                )
                if (catalogOptions.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        catalogOptions.take(12).forEach { opt ->
                            FilterChip(
                                selected = state.bonusProductId == opt.productId.value,
                                onClick = {
                                    onUpdate {
                                        val nextId = if (it.bonusProductId == opt.productId.value) "" else opt.productId.value
                                        it.copy(
                                            bonusProductId = nextId,
                                            bonusLabel = if (it.bonusLabel.isBlank() && nextId.isNotEmpty()) "Bonus ${opt.productName}" else it.bonusLabel
                                        )
                                    }
                                },
                                label = { Text("${opt.productName} (${opt.unitType.name.lowercase()})") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = state.bonusQuantityMlRaw,
                        onValueChange = { v -> onUpdate { it.copy(bonusQuantityMlRaw = v.filter(Char::isDigit)) } },
                        label = { Text("Bonus/Gratis (ml)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("t17_promo_bonus_ml_input")
                    )
                    OutlinedTextField(
                        value = state.bonusQuantityUnitsRaw,
                        onValueChange = { v -> onUpdate { it.copy(bonusQuantityUnitsRaw = v.filter(Char::isDigit)) } },
                        label = { Text("Bonus Unit") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("t17_promo_bonus_units_input")
                    )
                }

                OutlinedTextField(
                    value = state.rewardPointsBonusRaw,
                    onValueChange = { v -> onUpdate { it.copy(rewardPointsBonusRaw = v.filter(Char::isDigit)) } },
                    label = { Text("Bonus Poin Loyalitas (member)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t17_promo_bonus_points_input")
                )

                OutlinedTextField(
                    value = state.bonusLabel,
                    onValueChange = { v -> onUpdate { it.copy(bonusLabel = v) } },
                    label = { Text("Label Bonus / Hadiah / Refill Gratis") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = state.minSubtotalRaw,
                    onValueChange = { v -> onUpdate { it.copy(minSubtotalRaw = v.filter(Char::isDigit)) } },
                    label = { Text("Minimum Belanja (Rp)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = state.minRefillMlRaw,
                    onValueChange = { v -> onUpdate { it.copy(minRefillMlRaw = v.filter(Char::isDigit)) } },
                    label = { Text("Minimum Refill (ml)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = state.targetProductIdsRaw,
                    onValueChange = { v -> onUpdate { it.copy(targetProductIdsRaw = v) } },
                    label = { Text("ID Produk Sasaran (pisah koma)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = state.bundleProductIdsRaw,
                    onValueChange = { v -> onUpdate { it.copy(bundleProductIdsRaw = v) } },
                    label = { Text("ID Produk Bundle (min. 2, pisah koma)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = state.priorityRaw,
                        onValueChange = { v -> onUpdate { it.copy(priorityRaw = v.filter { c -> c.isDigit() || c == '-' }) } },
                        label = { Text("Prioritas") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = state.quotaRaw,
                        onValueChange = { v -> onUpdate { it.copy(quotaRaw = v.filter(Char::isDigit)) } },
                        label = { Text("Kuota Total") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = state.maxPerCustomerRaw,
                        onValueChange = { v -> onUpdate { it.copy(maxPerCustomerRaw = v.filter(Char::isDigit)) } },
                        label = { Text("Maks/Pelanggan") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = state.durationDaysRaw,
                        onValueChange = { v -> onUpdate { it.copy(durationDaysRaw = v.filter(Char::isDigit)) } },
                        label = { Text("Durasi (Hari)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Khusus Member Terdaftar", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = state.registeredCustomerOnly,
                        onCheckedChange = { checked -> onUpdate { it.copy(registeredCustomerOnly = checked) } }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Aktif", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = state.isActive,
                        onCheckedChange = { checked -> onUpdate { it.copy(isActive = checked) } }
                    )
                }

                if (!state.errorMessage.isNullOrBlank()) {
                    Text(
                        text = state.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onSubmit,
                enabled = !isSubmitting,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t17_promo_save_button")
            ) {
                Text("Simpan")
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
fun ManualPointAdjustDialog(
    state: ManualPointAdjustDialogState,
    isSubmitting: Boolean,
    onUpdate: ((ManualPointAdjustDialogState) -> ManualPointAdjustDialogState) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        modifier = Modifier.testTag("t17_adjust_points_dialog"),
        title = { Text("Penyesuaian Poin: ${state.customerName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = state.deltaRaw,
                    onValueChange = { v -> onUpdate { it.copy(deltaRaw = v.filter { c -> c.isDigit() || c == '-' }) } },
                    label = { Text("Perubahan Poin (+ atau -)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = state.reason,
                    onValueChange = { v -> onUpdate { it.copy(reason = v) } },
                    label = { Text("Alasan Wajib") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (!state.errorMessage.isNullOrBlank()) {
                    Text(state.errorMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onSubmit,
                enabled = !isSubmitting,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Batal")
            }
        }
    )
}

@Composable
fun RedeemPointsDialog(
    state: RedeemPointsDialogState,
    isSubmitting: Boolean,
    onUpdate: ((RedeemPointsDialogState) -> RedeemPointsDialogState) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        modifier = Modifier.testTag("t17_redeem_points_dialog"),
        title = { Text("Tukar Poin: ${state.customerName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Saldo tersedia: ${state.availablePoints} poin", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = state.pointsRaw,
                    onValueChange = { v -> onUpdate { it.copy(pointsRaw = v.filter(Char::isDigit)) } },
                    label = { Text("Jumlah Poin") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = state.rewardLabel,
                    onValueChange = { v -> onUpdate { it.copy(rewardLabel = v) } },
                    label = { Text("Nama Hadiah / Reward") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!state.errorMessage.isNullOrBlank()) {
                    Text(state.errorMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = onSubmit, enabled = !isSubmitting, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Tukar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Batal")
            }
        }
    )
}

@Composable
fun RedeemBisiDialog(
    state: RedeemBisiDialogState,
    isSubmitting: Boolean,
    onUpdate: ((RedeemBisiDialogState) -> RedeemBisiDialogState) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        modifier = Modifier.testTag("t17_redeem_bisi_dialog"),
        title = { Text("Tukar Reward BISI: ${state.customerName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Hak reward BISI tersedia: ${state.availableRewards}", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = state.reason,
                    onValueChange = { v -> onUpdate { it.copy(reason = v) } },
                    label = { Text("Catatan Penukaran") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (!state.errorMessage.isNullOrBlank()) {
                    Text(state.errorMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = onSubmit, enabled = !isSubmitting, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Tukar 1x Reward")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Batal")
            }
        }
    )
}
