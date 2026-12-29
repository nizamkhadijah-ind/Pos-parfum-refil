package com.sumberbarokah.posparfumrefill.presentation.t17

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogSearchItem
import com.sumberbarokah.posparfumrefill.domain.promotion.PromotionType
import com.sumberbarokah.posparfumrefill.domain.promotion.StackingPolicy

internal fun PromotionType.uiLabel(): String = when (this) {
    PromotionType.FIXED_DISCOUNT -> "Potongan Harga Tetap"
    PromotionType.PERCENTAGE_DISCOUNT -> "Potongan Persentase"
    PromotionType.PRODUCT_DISCOUNT -> "Potongan Produk/Aroma"
    PromotionType.FREE_REFILL -> "Gratis Isi Ulang/Parfum"
    PromotionType.BONUS_FRAGRANCE -> "Bonus Aroma/Parfum"
    PromotionType.MIN_PURCHASE_GIFT -> "Hadiah Minimal Belanja"
    PromotionType.BUNDLING -> "Paket Bundling"
    PromotionType.LOYALTY_REWARD -> "Hadiah Loyalitas"
}

internal fun StackingPolicy.promotionUiLabel(): String = when (this) {
    StackingPolicy.NON_STACKABLE -> "Tidak dapat digabung (Disarankan)"
    StackingPolicy.STACKABLE -> "Dapat digabung"
}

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
                text = if (state.editingId == null) "Buat Promosi" else "Ubah Promosi",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Bagian 1: Informasi Promosi
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Informasi Promosi",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )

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
                        text = "Bentuk Promosi",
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
                                onClick = {
                                    onUpdate { current ->
                                        when (type) {
                                            PromotionType.FIXED_DISCOUNT -> current.copy(
                                                promotionType = type,
                                                percentageRaw = "",
                                                maxDiscountRaw = ""
                                            )
                                            PromotionType.PERCENTAGE_DISCOUNT -> current.copy(
                                                promotionType = type,
                                                fixedAmountRaw = ""
                                            )
                                            else -> current.copy(promotionType = type)
                                        }
                                    }
                                },
                                label = { Text(type.uiLabel()) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("t17_promo_type_${type.name.lowercase()}")
                            )
                        }
                    }

                    Text(
                        text = "Tentukan manfaat yang diperoleh pelanggan, seperti potongan harga, isi ulang gratis, produk bonus, atau poin loyalitas.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                val showFixedInput = state.promotionType != PromotionType.PERCENTAGE_DISCOUNT ||
                    state.fixedAmountRaw.isNotBlank()
                val showPercentageInput = state.promotionType != PromotionType.FIXED_DISCOUNT ||
                    state.percentageRaw.isNotBlank()
                val showMaxDiscountInput = state.promotionType != PromotionType.FIXED_DISCOUNT ||
                    state.maxDiscountRaw.isNotBlank()
                val showBonusProductFields = state.promotionType in setOf(
                    PromotionType.FREE_REFILL,
                    PromotionType.BONUS_FRAGRANCE,
                    PromotionType.MIN_PURCHASE_GIFT,
                    PromotionType.LOYALTY_REWARD
                ) || state.bonusProductId.isNotBlank() ||
                    state.bonusQuantityMlRaw.isNotBlank() ||
                    state.bonusQuantityUnitsRaw.isNotBlank() ||
                    state.bonusLabel.isNotBlank()
                val showRewardPointsField = state.promotionType == PromotionType.LOYALTY_REWARD ||
                    state.rewardPointsBonusRaw.isNotBlank()
                val showTargetProductsField = state.promotionType == PromotionType.PRODUCT_DISCOUNT ||
                    state.targetProductIdsRaw.isNotBlank()
                val showBundleProductsField = state.promotionType == PromotionType.BUNDLING ||
                    state.bundleProductIdsRaw.isNotBlank()

                if (showFixedInput) {
                    OutlinedTextField(
                        value = state.fixedAmountRaw,
                        onValueChange = { v -> onUpdate { it.copy(fixedAmountRaw = v.filter(Char::isDigit)) } },
                        label = {
                            Text(
                                if (state.promotionType == PromotionType.FIXED_DISCOUNT) {
                                    "Potongan Harga Tetap (Rp)"
                                } else {
                                    "Potongan Harga Tetap (Rp, opsional)"
                                }
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("t17_promo_fixed_input")
                    )
                }

                if (showPercentageInput) {
                    OutlinedTextField(
                        value = state.percentageRaw,
                        onValueChange = { v -> onUpdate { it.copy(percentageRaw = v.filter(Char::isDigit)) } },
                        label = {
                            Text(
                                if (state.promotionType == PromotionType.PERCENTAGE_DISCOUNT) {
                                    "Potongan Persentase (0-100%)"
                                } else {
                                    "Potongan Persentase (0-100%, opsional)"
                                }
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("t17_promo_pct_input")
                    )
                }

                if (showMaxDiscountInput) {
                    OutlinedTextField(
                        value = state.maxDiscountRaw,
                        onValueChange = { v -> onUpdate { it.copy(maxDiscountRaw = v.filter(Char::isDigit)) } },
                        label = { Text("Maks. Potongan (Rp, opsional)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("t17_promo_max_discount_input")
                    )
                }

                if (showBonusProductFields) {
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
                }

                if (showRewardPointsField) {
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
                }

                if (showBonusProductFields) {
                    OutlinedTextField(
                        value = state.bonusLabel,
                        onValueChange = { v -> onUpdate { it.copy(bonusLabel = v) } },
                        label = { Text("Label Bonus / Hadiah / Isi Ulang Gratis") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Bagian 2: Ketentuan Promosi
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Ketentuan Promosi",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Text(
                        text = "Aturan Penggabungan",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text = "Tentukan apakah manfaat promosi ini dapat digunakan bersama diskon atau promosi lainnya.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val useHorizontalLayout = maxWidth >= 380.dp
                        if (useHorizontalLayout) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StackingPolicy.entries.forEach { policy ->
                                    StackingPolicyOption(
                                        label = policy.promotionUiLabel(),
                                        isSelected = state.stackingPolicy == policy,
                                        onClick = { onUpdate { it.copy(stackingPolicy = policy) } },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("t17_stacking_policy_${policy.name.lowercase()}")
                                    )
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StackingPolicy.entries.forEach { policy ->
                                    StackingPolicyOption(
                                        label = policy.promotionUiLabel(),
                                        isSelected = state.stackingPolicy == policy,
                                        onClick = { onUpdate { it.copy(stackingPolicy = policy) } },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("t17_stacking_policy_${policy.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = state.minSubtotalRaw,
                        onValueChange = { v -> onUpdate { it.copy(minSubtotalRaw = v.filter(Char::isDigit)) } },
                        label = { Text("Minimal Belanja (Rp)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = state.minRefillMlRaw,
                        onValueChange = { v -> onUpdate { it.copy(minRefillMlRaw = v.filter(Char::isDigit)) } },
                        label = { Text("Minimal Isi Ulang (ml)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (showTargetProductsField) {
                        OutlinedTextField(
                            value = state.targetProductIdsRaw,
                            onValueChange = { v -> onUpdate { it.copy(targetProductIdsRaw = v) } },
                            label = { Text("ID Produk Sasaran (pisah koma)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (showBundleProductsField) {
                        OutlinedTextField(
                            value = state.bundleProductIdsRaw,
                            onValueChange = { v -> onUpdate { it.copy(bundleProductIdsRaw = v) } },
                            label = { Text("ID Produk Paket (min. 2, pisah koma)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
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
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Bagian 3: Batas Penggunaan
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Batas Penggunaan",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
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

                    OutlinedTextField(
                        value = state.maxPerCustomerRaw,
                        onValueChange = { v -> onUpdate { it.copy(maxPerCustomerRaw = v.filter(Char::isDigit)) } },
                        label = { Text("Batas Penggunaan per Pelanggan") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = state.durationDaysRaw,
                        onValueChange = { v -> onUpdate { it.copy(durationDaysRaw = v.filter(Char::isDigit)) } },
                        label = { Text("Lama Promosi (Hari)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Status Aktif", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = state.isActive,
                            onCheckedChange = { checked -> onUpdate { it.copy(isActive = checked) } }
                        )
                    }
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
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .size(16.dp)
                            .testTag("t17_promo_save_progress"),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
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
private fun StackingPolicyOption(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .semantics {
                selected = isSelected
                role = Role.RadioButton
            }
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            RadioButton(
                selected = isSelected,
                onClick = null
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = if (isSelected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 2
            )
        }
    }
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
