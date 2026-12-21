package com.sumberbarokah.posparfumrefill.presentation.t08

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountPolicyRecord
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountTargetScope
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountType
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.t05.T05EmptyStateCard
import com.sumberbarokah.posparfumrefill.presentation.t05.formatRupiahId
import com.sumberbarokah.posparfumrefill.presentation.theme.PosSuccess
import com.sumberbarokah.posparfumrefill.presentation.theme.posPrimaryButtonColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posSuccessInkColor
import java.time.Instant
import java.time.ZoneId

/**
 * Layar manajemen Diskon Dasar khusus OWNER (T08).
 *
 * Aturan bisnis:
 * - KASIR dilarang membuka/membuat/mengubah/menonaktifkan policy diskon.
 * - Tidak ada opsi stacking atau pengubahan histori transaksi lama.
 */
@Composable
fun DiscountPolicyOwnerScreen(
    state: T08UiState,
    isWide: Boolean,
    onRefresh: () -> Unit,
    onOpenCreate: () -> Unit,
    onOpenEdit: (DiscountPolicyRecord) -> Unit,
    onDeactivate: (String) -> Unit,
    onDismissBanner: () -> Unit,
    onUpdateForm: ((DiscountPolicyFormState) -> DiscountPolicyFormState) -> Unit,
    onToggleTargetProduct: (ProductId) -> Unit,
    onApplyEndDatePresetDays: (Long?) -> Unit,
    onSubmitForm: () -> Unit,
    onCloseForm: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("t08_discount_owner_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = if (isWide) 820.dp else 600.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!state.isOwner) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t08_discount_owner_denied"),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Akses ditolak",
                            tint = MaterialTheme.colorScheme.error
                        )
                        Column {
                            Text(
                                text = "Khusus Pemilik Toko",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Hanya akun OWNER yang dapat membuat, mengubah, atau menonaktifkan policy diskon.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                return@Column
            }

            if (state.banner != null) {
                T08BannerCard(banner = state.banner, onDismiss = onDismissBanner)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Policy Diskon Dasar",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Maksimal 1 policy per transaksi (tanpa stacking). Diskon hanya memotong item sasaran.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("t08_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Muat ulang daftar policy diskon"
                    )
                }
            }

            Button(
                onClick = onOpenCreate,
                colors = posPrimaryButtonColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("t08_create_policy_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Buat Policy Diskon Baru")
            }

            when {
                state.isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
                state.policies.isEmpty() -> {
                    T05EmptyStateCard(
                        title = "Belum Ada Policy Diskon",
                        subtitle = "Tambahkan policy diskon nominal (FIXED) atau persentase (PERCENTAGE) lengkap dengan periode dan item sasaran.",
                        testTag = "t08_empty_state"
                    )
                }
                else -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        state.policies.forEach { policy ->
                            DiscountPolicyCard(
                                policy = policy,
                                onEdit = { onOpenEdit(policy) },
                                onDeactivate = { onDeactivate(policy.id) }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (state.showForm && state.isOwner) {
        DiscountPolicyFormDialog(
            form = state.form,
            targetOptions = state.targetProductOptions,
            onUpdateForm = onUpdateForm,
            onToggleTargetProduct = onToggleTargetProduct,
            onApplyEndDatePresetDays = onApplyEndDatePresetDays,
            onSubmit = onSubmitForm,
            onDismiss = onCloseForm
        )
    }
}

@Composable
private fun DiscountPolicyCard(
    policy: DiscountPolicyRecord,
    onEdit: () -> Unit,
    onDeactivate: () -> Unit
) {
    val zoneId = ZoneId.systemDefault()
    val startStr = Instant.ofEpochMilli(policy.startsAtEpochMillis)
        .atZone(zoneId)
        .toLocalDate()
        .format(T08DiscountViewModel.DATE_FORMATTER)
    val endStr = policy.endsAtEpochMillis?.let {
        Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate().format(T08DiscountViewModel.DATE_FORMATTER)
    } ?: "Tanpa batas"
    val valueText = when (policy.discountType) {
        DiscountType.FIXED -> formatRupiahId(Rupiah(policy.value))
        DiscountType.PERCENTAGE -> "${policy.value}%"
    }
    val scopeText = when (policy.conditions.scope) {
        DiscountTargetScope.ALL_SUPPORTED_ITEMS -> "Semua item yang didukung"
        DiscountTargetScope.SELECTED_PRODUCTS -> "${policy.conditions.targetProductIds.size} produk terpilih"
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("t08_policy_card_${policy.id}"),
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
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = policy.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$valueText (${policy.discountType.name})",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                val badgeColor = if (policy.isActive) PosSuccess else MaterialTheme.colorScheme.outline
                val badgeTextColor = if (policy.isActive) posSuccessInkColor() else MaterialTheme.colorScheme.onSurfaceVariant
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = badgeColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = if (policy.isActive) "Aktif" else "Nonaktif",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = badgeTextColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Sasaran: $scopeText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Periode: $startStr s/d $endStr",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                policy.conditions.minEligibleSubtotal?.let { min ->
                    Text(
                        text = "Syarat minimal subtotal sasaran: ${formatRupiahId(min)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("t08_policy_edit_${policy.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ubah")
                }
                if (policy.isActive) {
                    OutlinedButton(
                        onClick = onDeactivate,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("t08_policy_deactivate_${policy.id}")
                    ) {
                        Text(
                            text = "Nonaktifkan",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun T08BannerCard(
    banner: T08Banner,
    onDismiss: () -> Unit
) {
    val accent = when (banner.severity) {
        MessageSeverity.SUCCESS -> PosSuccess
        MessageSeverity.ERROR -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("t08_banner"),
        shape = MaterialTheme.shapes.medium,
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = banner.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Tutup pesan"
                )
            }
        }
    }
}
