package com.sumberbarokah.posparfumrefill.presentation.t17

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.domain.loyalty.CustomerLoyaltySummary
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.promotion.PromotionRuleRecord
import com.sumberbarokah.posparfumrefill.presentation.t05.formatRupiahId
import com.sumberbarokah.posparfumrefill.presentation.theme.posPrimaryButtonColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posSuccessInkColor

@Composable
fun T17PromotionLoyaltyScreen(
    state: T17UiState,
    onSelectTab: (T17Tab) -> Unit,
    onRefresh: () -> Unit,
    onOpenCreatePromotion: () -> Unit,
    onOpenEditPromotion: (PromotionRuleRecord) -> Unit,
    onTogglePromotionActive: (PromotionRuleRecord) -> Unit,
    onUpdateConfigForm: ((LoyaltyConfigFormState) -> LoyaltyConfigFormState) -> Unit,
    onSaveConfig: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("t17_promotion_loyalty_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    T17Tab.entries.forEach { tab ->
                        FilterChip(
                            selected = state.selectedTab == tab,
                            onClick = { onSelectTab(tab) },
                            label = { Text(tab.label) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t17_tab_${tab.name.lowercase()}")
                        )
                    }
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("t17_refresh_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Muat ulang promosi dan loyalitas")
                }
            }

            if (!state.isOwner) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t17_cashier_readonly_notice")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "Mode baca-saja Kasir. Promosi diterapkan otomatis saat checkout dan hanya OWNER yang dapat mengubah aturan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            state.banner?.let { banner ->
                Surface(
                    color = if (banner.isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = banner.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (banner.isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissBanner) {
                            Icon(Icons.Rounded.Close, contentDescription = "Tutup pesan")
                        }
                    }
                }
            }

            if (state.isLoading) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator()
                }
            } else {
                when (state.selectedTab) {
                    T17Tab.PROMOTIONS -> PromotionsTabContent(
                        state = state,
                        onOpenCreatePromotion = onOpenCreatePromotion,
                        onOpenEditPromotion = onOpenEditPromotion,
                        onTogglePromotionActive = onTogglePromotionActive
                    )

                    T17Tab.LOYALTY -> LoyaltyConfigTabContent(
                        state = state,
                        onUpdateConfigForm = onUpdateConfigForm,
                        onSaveConfig = onSaveConfig
                    )
                }
            }
        }
    }
}

@Composable
private fun PromotionsTabContent(
    state: T17UiState,
    onOpenCreatePromotion: () -> Unit,
    onOpenEditPromotion: (PromotionRuleRecord) -> Unit,
    onTogglePromotionActive: (PromotionRuleRecord) -> Unit
) {
    if (state.isOwner) {
        Button(
            onClick = onOpenCreatePromotion,
            colors = posPrimaryButtonColors(),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("t17_create_promotion_button")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Tambah Aturan Promosi")
        }
    }

    if (state.rules.isEmpty()) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Info, contentDescription = null)
                Text(
                    text = "Belum ada aturan promosi. Promosi aktif dievaluasi otomatis saat checkout tanpa stacking secara bawaan.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            state.rules.forEach { rule ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t17_promo_card_${rule.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rule.name,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "${rule.promotionType.displayLabel} • ${rule.stackingPolicy.promotionUiLabel()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = if (rule.isActive) "AKTIF" else "NONAKTIF",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (rule.isActive) posSuccessInkColor() else MaterialTheme.colorScheme.error
                            )
                        }

                        val benefitSummary = buildString {
                            if (rule.benefit.fixedAmountRupiah > 0L) {
                                append("Diskon ").append(formatRupiahId(Rupiah(rule.benefit.fixedAmountRupiah)))
                            }
                            if (rule.benefit.percentagePoints > 0) {
                                if (isNotEmpty()) append(" • ")
                                append("Diskon ${rule.benefit.percentagePoints}%")
                            }
                            if (rule.benefit.bonusQuantityMl > 0 && rule.benefit.bonusProductId == null) {
                                if (isNotEmpty()) append(" • ")
                                append("Gratis ${rule.benefit.bonusQuantityMl} ml")
                            }
                            if (!rule.benefit.bonusProductId.isNullOrBlank()) {
                                if (isNotEmpty()) append(" • ")
                                val qtyText = if (rule.benefit.bonusQuantityMl > 0) {
                                    "${rule.benefit.bonusQuantityMl} ml"
                                } else {
                                    "${rule.benefit.bonusQuantityUnits} unit"
                                }
                                append("Bonus produk (${rule.benefit.bonusProductId}: $qtyText)")
                            }
                            if (!rule.benefit.bonusLabel.isNullOrBlank()) {
                                if (isNotEmpty()) append(" • ")
                                append(rule.benefit.bonusLabel)
                            }
                            if (rule.benefit.rewardPointsBonus > 0L) {
                                if (isNotEmpty()) append(" • ")
                                append("+${rule.benefit.rewardPointsBonus} poin")
                            }
                        }
                        if (benefitSummary.isNotBlank()) {
                            Text(
                                text = benefitSummary,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium)
                            )
                        }
                        Text(
                            text = "Prioritas ${rule.priority} • Min. belanja ${formatRupiahId(Rupiah(rule.conditions.minSubtotalRupiah))}" +
                                (rule.quota?.let { " • Kuota $it" } ?: ""),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (state.isOwner) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onOpenEditPromotion(rule) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("t17_edit_promo_${rule.id}")
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Ubah")
                                }
                                OutlinedButton(
                                    onClick = { onTogglePromotionActive(rule) },
                                    enabled = !state.isSubmitting,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("t17_toggle_promo_${rule.id}")
                                ) {
                                    Text(if (rule.isActive) "Nonaktifkan" else "Aktifkan")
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
private fun LoyaltyConfigTabContent(
    state: T17UiState,
    onUpdateConfigForm: ((LoyaltyConfigFormState) -> LoyaltyConfigFormState) -> Unit,
    onSaveConfig: () -> Unit
) {
    val form = state.configForm
    val editable = state.isOwner && !state.isSubmitting

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("t17_loyalty_config_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Program BISI (Kunjungan Refill)",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Aktifkan Program BISI", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = form.bisiEnabled,
                    enabled = editable,
                    onCheckedChange = { checked -> onUpdateConfigForm { it.copy(bisiEnabled = checked) } }
                )
            }
            OutlinedTextField(
                value = form.bisiRequiredVisitsRaw,
                onValueChange = { v -> onUpdateConfigForm { it.copy(bisiRequiredVisitsRaw = v.filter(Char::isDigit)) } },
                label = { Text("Jumlah Kunjungan per 1 Reward (Default: 10)") },
                enabled = editable,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = form.bisiRewardLabel,
                onValueChange = { v -> onUpdateConfigForm { it.copy(bisiRewardLabel = v) } },
                label = { Text("Label Reward BISI") },
                enabled = editable,
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = form.bisiMaxFreeRefillMlRaw,
                onValueChange = { v -> onUpdateConfigForm { it.copy(bisiMaxFreeRefillMlRaw = v.filter(Char::isDigit)) } },
                label = { Text("Maks. Volume Refill Gratis BISI (ml)") },
                placeholder = { Text("Belum dikonfigurasi (penukaran diblokir)") },
                supportingText = {
                    Text("Kelebihan volume di atas batas ini otomatis dihitung sebagai refill berbayar saat checkout.")
                },
                enabled = editable,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("t17_bisi_max_free_ml_input")
            )
            val configuredLimit = form.bisiMaxFreeRefillMlRaw.trim().toIntOrNull()
            if (configuredLimit == null || configuredLimit <= 0) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t17_bisi_limit_unconfigured_banner")
                ) {
                    Text(
                        text = "Batas maksimal ml gratis BISI belum diatur. Penukaran reward BISI saat checkout diblokir sampai Pemilik Toko mengaturnya.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text(
                text = "Poin Loyalitas (Non-Tunai)",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Aktifkan Perolehan Poin", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = form.pointsEnabled,
                    enabled = editable,
                    onCheckedChange = { checked -> onUpdateConfigForm { it.copy(pointsEnabled = checked) } },
                    modifier = Modifier.testTag("t17_points_enabled_switch")
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = form.earnSpendUnitRaw,
                    onValueChange = { v -> onUpdateConfigForm { it.copy(earnSpendUnitRaw = v.filter(Char::isDigit)) } },
                    label = { Text("Kelipatan Belanja (Rp)") },
                    enabled = editable,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = form.pointsPerUnitRaw,
                    onValueChange = { v -> onUpdateConfigForm { it.copy(pointsPerUnitRaw = v.filter(Char::isDigit)) } },
                    label = { Text("Poin Didapat") },
                    enabled = editable,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = form.pointExpiryDaysRaw,
                onValueChange = { v -> onUpdateConfigForm { it.copy(pointExpiryDaysRaw = v.filter(Char::isDigit)) } },
                label = { Text("Masa Berlaku Poin (Hari, kosong = tidak kedaluwarsa)") },
                enabled = editable,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = form.rewardCatalogLabel,
                    onValueChange = { v -> onUpdateConfigForm { it.copy(rewardCatalogLabel = v) } },
                    label = { Text("Nama Hadiah Poin") },
                    enabled = editable,
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = form.rewardPointsCostRaw,
                    onValueChange = { v -> onUpdateConfigForm { it.copy(rewardPointsCostRaw = v.filter(Char::isDigit)) } },
                    label = { Text("Biaya Poin") },
                    enabled = editable,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }

            if (state.isOwner) {
                Button(
                    onClick = onSaveConfig,
                    enabled = !state.isSubmitting,
                    colors = posPrimaryButtonColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("t17_save_loyalty_config_button")
                ) {
                    Text("Simpan Konfigurasi Loyalitas")
                }
            }
        }
    }
}

/**
 * Bagian ringkasan loyalitas & progres BISI untuk ditampilkan di detail pelanggan T16.
 */
@Composable
fun CustomerLoyaltySection(
    summary: CustomerLoyaltySummary,
    isOwner: Boolean,
    onOpenAdjustPoints: (() -> Unit)? = null,
    onOpenRedeemPoints: (() -> Unit)? = null,
    onOpenRedeemBisi: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("t17_customer_loyalty_section")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Loyalitas & Program BISI",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Saldo Poin: ${summary.pointBalance}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                Text("Hak BISI: ${summary.bisiRewardBalance}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
            }
            Text(
                text = "Kunjungan Refill Aktif: ${summary.activeBisiVisits} (Progres siklus: ${summary.bisiCycleProgress}/${summary.bisiRequiredVisits})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val bisiLimitInfo = summary.config.bisiMaxFreeRefillMl?.takeIf { it > 0 }?.let {
                "Maks. refill gratis BISI: $it ml (kelebihan ml ditagih sebagai refill berbayar saat checkout)"
            } ?: "Batas maksimal ml gratis BISI belum dikonfigurasi Pemilik Toko (penukaran diblokir)"
            Text(
                text = bisiLimitInfo,
                style = MaterialTheme.typography.labelSmall,
                color = if ((summary.config.bisiMaxFreeRefillMl ?: 0) > 0) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.error
                },
                modifier = Modifier.testTag("t17_customer_bisi_limit_info")
            )
            Text(
                text = "Penukaran reward BISI dilakukan langsung saat checkout transaksi refill.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("t17_customer_bisi_checkout_hint")
            )
            LinearProgressIndicator(
                progress = {
                    if (summary.bisiRequiredVisits > 0) {
                        (summary.bisiCycleProgress.toFloat() / summary.bisiRequiredVisits.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            if (isOwner) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (onOpenAdjustPoints != null) {
                        OutlinedButton(
                            onClick = onOpenAdjustPoints,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("t17_customer_adjust_points_button")
                        ) {
                            Text("Ubah Poin")
                        }
                    }
                    if (onOpenRedeemPoints != null) {
                        OutlinedButton(
                            onClick = onOpenRedeemPoints,
                            enabled = summary.pointBalance > 0L,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("t17_customer_redeem_points_button")
                        ) {
                            Text("Tukar Poin")
                        }
                    }
                    if (onOpenRedeemBisi != null) {
                        OutlinedButton(
                            onClick = onOpenRedeemBisi,
                            enabled = summary.bisiRewardBalance > 0L,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("t17_customer_redeem_bisi_button")
                        ) {
                            Text("Tukar BISI")
                        }
                    }
                }
            }

            if (summary.pointHistory.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = "Histori Poin (${summary.pointHistory.size})",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
                summary.pointHistory.take(5).forEach { entry ->
                    Text(
                        text = "${if (entry.pointsDelta > 0) "+" else ""}${entry.pointsDelta} poin • ${entry.movementType.displayLabel} • ${entry.reason}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (summary.rewardHistory.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = "Histori Reward BISI (${summary.rewardHistory.size})",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
                summary.rewardHistory.take(5).forEach { entry ->
                    Text(
                        text = "${if (entry.rewardDelta > 0) "+" else ""}${entry.rewardDelta} • ${entry.rewardType.displayLabel} • ${entry.reason}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
