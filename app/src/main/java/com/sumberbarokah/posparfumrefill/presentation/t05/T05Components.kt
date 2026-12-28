package com.sumberbarokah.posparfumrefill.presentation.t05

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryCategory
import com.sumberbarokah.posparfumrefill.domain.catalog.ProductType
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.pricing.PriceType
import com.sumberbarokah.posparfumrefill.presentation.t04.LicenseSummaryUi
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import androidx.compose.ui.graphics.lerp
import com.sumberbarokah.posparfumrefill.presentation.theme.PosError
import com.sumberbarokah.posparfumrefill.presentation.theme.PosHeaderMenuContent
import com.sumberbarokah.posparfumrefill.presentation.theme.PosPrimaryAction
import com.sumberbarokah.posparfumrefill.presentation.theme.PosSelectionAccent
import com.sumberbarokah.posparfumrefill.presentation.theme.PosSuccess
import com.sumberbarokah.posparfumrefill.presentation.theme.PosThemeMode
import com.sumberbarokah.posparfumrefill.presentation.theme.PosWarning
import com.sumberbarokah.posparfumrefill.presentation.theme.posBrandAccentColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posBrandIdentityColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posErrorInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipBorder
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posInfoBorderColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posInfoSoftContainerColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posSuccessInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posWarningInkColor
import java.text.NumberFormat
import java.util.Locale

private val ID_LOCALE: Locale = Locale.Builder().setLanguage("id").setRegion("ID").build()

internal fun formatRupiahId(rupiah: Rupiah): String {
    val formatter = NumberFormat.getIntegerInstance(ID_LOCALE)
    return "Rp ${formatter.format(rupiah.amount)}"
}

internal fun productTypeLabel(type: ProductType): String = when (type) {
    ProductType.FRAGRANCE -> "Parfum / Aroma"
    ProductType.SEED -> "Bibit Parfum"
    ProductType.BOTTLE -> "Botol"
    ProductType.PERFUME_BAG -> "Kantong Parfum"
    ProductType.ACCESSORY -> "Aksesori"
    ProductType.MATERIAL -> "Bahan Campuran"
}

internal fun inventoryCategoryLabel(category: InventoryCategory): String = when (category) {
    InventoryCategory.SEED -> "Bibit (ML)"
    InventoryCategory.ALCOHOL -> "Alkohol (ML)"
    InventoryCategory.DPG -> "DPG (ML)"
    InventoryCategory.FIXATIVE -> "Fixative (ML)"
    InventoryCategory.METANOL -> "Metanol (ML)"
    InventoryCategory.BOTTLE -> "Botol (PCS)"
    InventoryCategory.PERFUME_BAG -> "Kantong (PCS)"
    InventoryCategory.ACCESSORY -> "Aksesori (PCS)"
    InventoryCategory.OTHER -> "Lainnya"
}

internal fun priceTypeUnitSuffix(priceType: PriceType?): String = when (priceType) {
    PriceType.SEED_SELL_PER_ML,
    PriceType.MATERIAL_SELL_PER_ML -> "/ml"
    PriceType.UNIT_SELL -> "/pcs"
    null -> ""
}

internal fun licenseSummaryChipText(summary: LicenseSummaryUi?): String = when {
    summary == null -> "Offline Lokal"
    summary.clockAnomaly -> "Periksa Waktu"
    summary.isNotYetActive -> "Belum Aktif"
    summary.status == SubscriptionStatus.DEMO ->
        summary.remainingDays?.let { "Demo • $it hari" } ?: "Demo 14 Hari"
    summary.status == SubscriptionStatus.ACTIVE ->
        summary.remainingDays?.let { "Aktif • $it hr" } ?: "Lisensi Aktif"
    summary.status == SubscriptionStatus.GRACE_PERIOD ->
        summary.remainingDays?.let { "Tenggang • $it hr" } ?: "Masa Tenggang"
    summary.status == SubscriptionStatus.EXPIRED -> "Lisensi Berakhir"
    summary.status == SubscriptionStatus.RECOVERY_MODE -> "Recovery Mode"
    else -> "Offline Lokal"
}

internal fun licenseSummarySeverity(summary: LicenseSummaryUi?): MessageSeverity = when {
    summary == null -> MessageSeverity.INFO
    summary.clockAnomaly -> MessageSeverity.WARNING
    summary.isNotYetActive -> MessageSeverity.WARNING
    summary.status == SubscriptionStatus.ACTIVE -> MessageSeverity.SUCCESS
    summary.status == SubscriptionStatus.DEMO -> MessageSeverity.INFO
    summary.status == SubscriptionStatus.GRACE_PERIOD -> MessageSeverity.WARNING
    summary.status == SubscriptionStatus.RECOVERY_MODE -> MessageSeverity.WARNING
    summary.status == SubscriptionStatus.EXPIRED -> MessageSeverity.ERROR
    else -> MessageSeverity.INFO
}

@Composable
internal fun T05SectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (title != null) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            content()
        }
    }
}

@Composable
internal fun T05SectionGroup(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 20.sp,
                    lineHeight = 25.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        content()
    }
}

@Composable
internal fun T05RoleBadge(
    isOwner: Boolean,
    modifier: Modifier = Modifier
) {
    val brandIdentity = posBrandIdentityColor()
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = if (isOwner) brandIdentity else PosPrimaryAction,
        border = BorderStroke(
            width = 1.dp,
            color = if (isOwner) {
                PosSelectionAccent.copy(alpha = 0.70f)
            } else {
                PosHeaderMenuContent.copy(alpha = 0.65f)
            }
        )
    ) {
        Text(
            text = if (isOwner) "OWNER" else "KASIR",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 12.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.Bold
            ),
            color = PosHeaderMenuContent,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@Composable
internal fun T05ThemeSelectorRow(
    currentThemeMode: PosThemeMode,
    onSelectThemeMode: (PosThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val options = listOf(
        Triple(PosThemeMode.SYSTEM, "Sistem", "t05_theme_system"),
        Triple(PosThemeMode.LIGHT, "Terang", "t05_theme_light"),
        Triple(PosThemeMode.DARK, "Gelap", "t05_theme_dark")
    )
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { (mode, label, tag) ->
            val selected = currentThemeMode == mode
            FilterChip(
                selected = selected,
                onClick = { onSelectThemeMode(mode) },
                label = {
                    Text(
                        text = label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    )
                },
                colors = posFilterChipColors(),
                border = posFilterChipBorder(selected = selected),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag(tag)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun T05ActionListRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    badgeText: String? = null,
    emphasized: Boolean = false,
    enabled: Boolean = true,
    lockedLabel: String? = null,
    onDisabledClick: (() -> Unit)? = null
) {
    val resolvedAccent = if (!enabled) MaterialTheme.colorScheme.onSurfaceVariant else accentColor
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .semantics {
                if (!enabled) disabled()
            }
            .clickable {
                if (enabled) onClick() else onDisabledClick?.invoke()
            },
        shape = MaterialTheme.shapes.large,
        color = when {
            !enabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            emphasized -> posInfoSoftContainerColor()
            else -> MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (emphasized && enabled) 1.2.dp else 1.dp,
            color = when {
                !enabled -> MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                emphasized -> posInfoBorderColor()
                else -> MaterialTheme.colorScheme.outline
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (enabled) 1f else 0.68f)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(resolvedAccent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = resolvedAccent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                    if (!enabled && !lockedLabel.isNullOrBlank()) {
                        T05StatusChip(
                            text = lockedLabel,
                            severity = MessageSeverity.WARNING,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                    } else if (!badgeText.isNullOrBlank()) {
                        T05StatusChip(
                            text = badgeText,
                            severity = MessageSeverity.INFO,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = if (enabled) Icons.AutoMirrored.Rounded.KeyboardArrowRight else Icons.Rounded.Lock,
                contentDescription = if (enabled) "Buka $title" else "$title khusus pemilik",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
internal fun T05AccountMenuRow(
    title: String,
    subtitle: String? = null,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    destructive: Boolean = false,
    enabled: Boolean = true,
    lockedLabel: String? = null,
    onDisabledClick: (() -> Unit)? = null,
    trailingChip: (@Composable () -> Unit)? = null
) {
    val errorInk = posErrorInkColor()
    val tint = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
        destructive -> errorInk
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(MaterialTheme.shapes.medium)
            .semantics {
                if (!enabled) disabled()
            }
            .clickable {
                if (enabled) onClick() else onDisabledClick?.invoke()
            }
            .alpha(if (enabled) 1f else 0.65f)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = when {
                !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
                destructive -> errorInk
                else -> MaterialTheme.colorScheme.primary
            },
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = tint
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        when {
            !enabled && !lockedLabel.isNullOrBlank() -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    T05StatusChip(
                        text = lockedLabel,
                        severity = MessageSeverity.WARNING
                    )
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "$title khusus pemilik",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            trailingChip != null -> trailingChip()
            else -> {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
internal fun T05StatusChip(
    text: String,
    severity: MessageSeverity,
    modifier: Modifier = Modifier,
    onJadeHeader: Boolean = false
) {
    val successInk = posSuccessInkColor()
    val warningInk = posWarningInkColor()
    val errorInk = posErrorInkColor()
    val (bgColor, borderColor, textColor) = if (onJadeHeader) {
        when (severity) {
            MessageSeverity.INFO -> Triple(
                PosPrimaryAction,
                PosHeaderMenuContent.copy(alpha = 0.65f),
                PosHeaderMenuContent
            )
            MessageSeverity.SUCCESS -> Triple(
                PosSuccess,
                PosHeaderMenuContent.copy(alpha = 0.70f),
                PosHeaderMenuContent
            )
            MessageSeverity.WARNING -> Triple(
                lerp(PosWarning, Color.Black, 0.18f),
                PosHeaderMenuContent.copy(alpha = 0.70f),
                PosHeaderMenuContent
            )
            MessageSeverity.ERROR -> Triple(
                PosError,
                PosHeaderMenuContent.copy(alpha = 0.75f),
                PosHeaderMenuContent
            )
        }
    } else {
        when (severity) {
            MessageSeverity.INFO -> Triple(
                posInfoSoftContainerColor(),
                posInfoBorderColor(),
                MaterialTheme.colorScheme.onPrimaryContainer
            )
            MessageSeverity.SUCCESS -> Triple(
                PosSuccess.copy(alpha = 0.12f),
                PosSuccess.copy(alpha = 0.30f),
                successInk
            )
            MessageSeverity.WARNING -> Triple(
                PosWarning.copy(alpha = 0.12f),
                PosWarning.copy(alpha = 0.30f),
                warningInk
            )
            MessageSeverity.ERROR -> Triple(
                PosError.copy(alpha = 0.12f),
                PosError.copy(alpha = 0.30f),
                errorInk
            )
        }
    }
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = bgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = textColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
internal fun T05BannerView(
    banner: T05Banner,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val successInk = posSuccessInkColor()
    val warningInk = posWarningInkColor()
    val errorInk = posErrorInkColor()
    val (bgColor, borderColor, accent, icon) = when (banner.severity) {
        MessageSeverity.INFO -> BannerTint(
            bgColor = posInfoSoftContainerColor(),
            borderColor = posInfoBorderColor(),
            accent = posBrandAccentColor(),
            icon = Icons.Rounded.Info
        )
        MessageSeverity.SUCCESS -> BannerTint(
            bgColor = PosSuccess.copy(alpha = 0.10f),
            borderColor = PosSuccess.copy(alpha = 0.35f),
            accent = successInk,
            icon = Icons.Rounded.CheckCircle
        )
        MessageSeverity.WARNING -> BannerTint(
            bgColor = PosWarning.copy(alpha = 0.10f),
            borderColor = PosWarning.copy(alpha = 0.35f),
            accent = warningInk,
            icon = Icons.Rounded.Warning
        )
        MessageSeverity.ERROR -> BannerTint(
            bgColor = PosError.copy(alpha = 0.10f),
            borderColor = PosError.copy(alpha = 0.35f),
            accent = errorInk,
            icon = Icons.Rounded.Warning
        )
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("t05_banner"),
        shape = MaterialTheme.shapes.medium,
        color = bgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = "Status informasi",
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = banner.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                banner.errorCode?.let { code ->
                    Text(
                        text = code.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = accent
                    )
                }
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("t05_banner_dismiss_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Tutup pemberitahuan",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private data class BannerTint(
    val bgColor: Color,
    val borderColor: Color,
    val accent: Color,
    val icon: ImageVector
)

@Composable
internal fun T05EmptyStateCard(
    title: String,
    subtitle: String,
    action: (@Composable () -> Unit)? = null,
    testTag: String = "t05_empty_state"
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = "Informasi kosong",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (action != null) {
                Spacer(modifier = Modifier.height(4.dp))
                action()
            }
        }
    }
}

@Composable
internal fun T05SubtleDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
    )
}
