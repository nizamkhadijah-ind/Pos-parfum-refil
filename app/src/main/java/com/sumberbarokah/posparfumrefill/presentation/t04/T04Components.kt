package com.sumberbarokah.posparfumrefill.presentation.t04

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.R
import com.sumberbarokah.posparfumrefill.domain.license.LicenseEntitlement
import com.sumberbarokah.posparfumrefill.domain.license.QrRequestType
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.presentation.theme.PosError
import com.sumberbarokah.posparfumrefill.presentation.theme.PosSuccess
import com.sumberbarokah.posparfumrefill.presentation.theme.PosWarning
import com.sumberbarokah.posparfumrefill.presentation.theme.posBrandAccentColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posBrandIdentityColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posErrorInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posInfoBorderColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posInfoSoftContainerColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posPrimaryButtonColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posSuccessInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posWarningInkColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ID_LOCALE = Locale.Builder().setLanguage("id").setRegion("ID").build()

internal fun formatDateTimeId(epochMillis: Long?): String {
    if (epochMillis == null || epochMillis <= 0L) return "-"
    val formatter = SimpleDateFormat("dd MMM yyyy, HH:mm", ID_LOCALE)
    return formatter.format(Date(epochMillis))
}

internal fun formatRemainingDuration(remainingMillis: Long): String {
    val clamped = remainingMillis.coerceAtLeast(0L)
    val totalSeconds = clamped / 1_000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(ID_LOCALE, "%02d:%02d", minutes, seconds)
}

internal fun qrRequestTypeLabel(type: QrRequestType): String = when (type) {
    QrRequestType.REGISTER_TENANT -> "Registrasi Toko"
    QrRequestType.ACTIVATE_TRIAL -> "Aktivasi Demo 14 Hari"
    QrRequestType.ACTIVATE_LICENSE -> "Aktivasi Lisensi Berbayar"
    QrRequestType.RENEW_LICENSE -> "Perpanjangan Lisensi"
    QrRequestType.TRANSFER_DEVICE -> "Pindahkan Perangkat"
    QrRequestType.REVOKE_DEVICE -> "Cabut Perangkat"
    QrRequestType.RECOVER_LICENSE -> "Pulihkan Lisensi"
    QrRequestType.SYNC_LICENSE_STATUS -> "Pemeriksaan Status & Masa Berlaku"
}

internal fun subscriptionStatusLabel(status: SubscriptionStatus, isNotYetActive: Boolean): String =
    when {
        isNotYetActive -> "Belum Aktif"
        status == SubscriptionStatus.DEMO -> "Demo Gratis (Premium)"
        status == SubscriptionStatus.ACTIVE -> "Langganan Aktif"
        status == SubscriptionStatus.GRACE_PERIOD -> "Masa Tenggang 30 Hari"
        status == SubscriptionStatus.RECOVERY_MODE -> "Recovery Mode"
        status == SubscriptionStatus.EXPIRED -> "Kedaluwarsa"
        else -> status.name
    }

internal fun entitlementLabel(entitlement: LicenseEntitlement): String = when (entitlement) {
    LicenseEntitlement.POS_TRANSACTION -> "Transaksi POS Baru"
    LicenseEntitlement.VIEW_HISTORY -> "Lihat Riwayat Transaksi"
    LicenseEntitlement.EXPORT_REPORT -> "Ekspor Laporan"
    LicenseEntitlement.EXPORT_BACKUP -> "Ekspor Backup Data"
    LicenseEntitlement.RENEW_LICENSE -> "Perpanjangan / Revalidasi Lisensi"
    LicenseEntitlement.LOCAL_CATALOG -> "Katalog Lokal Toko"
    LicenseEntitlement.CENTRAL_CATALOG -> "Katalog Parfum Pusat (Premium)"
    LicenseEntitlement.ADVANCED_REPORTS -> "Laporan Analisis Lanjutan (Premium)"
    LicenseEntitlement.MULTI_USER_MANAGEMENT -> "Manajemen Multi-Pengguna"
    LicenseEntitlement.PROMOTIONS_AND_DISCOUNTS -> "Promosi & Diskon Lanjutan (Premium)"
    LicenseEntitlement.CUSTOMER_LOYALTY -> "Pelanggan & Loyalitas (Premium)"
    LicenseEntitlement.SHIFT_CASH_MANAGEMENT -> "Manajemen Sesi Kas"
    LicenseEntitlement.STOCK_MANAGEMENT -> "Pengelolaan Stok"
}

@Composable
internal fun T04AdaptiveContainer(
    modifier: Modifier = Modifier,
    supportingPane: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
    ) {
        val isWideTablet = maxWidth >= 840.dp && supportingPane != null
        if (isWideTablet) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.42f)
                        .widthIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    supportingPane()
                }
                Column(
                    modifier = Modifier
                        .weight(0.58f)
                        .widthIn(max = 600.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    content = content
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (supportingPane != null) {
                        supportingPane()
                    }
                    content()
                }
            }
        }
    }
}

@Composable
internal fun T04BrandHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, posBrandIdentityColor()),
                color = posBrandIdentityColor()
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_emerald_1797781090080),
                    contentDescription = stringResource(R.string.bootstrap_icon_description),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(MaterialTheme.shapes.medium)
                )
            }
            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                OfflineModeChip()
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
internal fun OfflineModeChip(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = "Mode offline lokal",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = stringResource(R.string.t04_offline_badge),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun T04StepIndicator(
    currentStep: Int,
    modifier: Modifier = Modifier
) {
    val steps = listOf(
        1 to "Toko",
        2 to "PIN Pemilik",
        3 to "Aktivasi QR",
        4 to "Masuk"
    )
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        steps.forEach { (step, label) ->
            val active = step == currentStep
            val completed = step < currentStep
            val badgeColor = when {
                completed -> PosSuccess
                active -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.outline
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(badgeColor),
                    contentAlignment = Alignment.Center
                ) {
                    if (completed) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Selesai",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Text(
                            text = step.toString(),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (active) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (active || completed) {
                        MaterialTheme.colorScheme.onBackground
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
internal fun T04SectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!title.isNullOrBlank()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }
            content()
        }
    }
}

@Composable
internal fun T04StatusChip(
    text: String,
    severity: MessageSeverity,
    modifier: Modifier = Modifier
) {
    val successInk = posSuccessInkColor()
    val warningInk = posWarningInkColor()
    val errorInk = posErrorInkColor()
    val (bgColor, borderColor, iconTint, textTint, icon) = when (severity) {
        MessageSeverity.SUCCESS -> ChipPalette(
            bgColor = PosSuccess.copy(alpha = 0.12f),
            borderColor = PosSuccess.copy(alpha = 0.35f),
            iconTint = successInk,
            textTint = successInk,
            icon = Icons.Rounded.CheckCircle
        )
        MessageSeverity.WARNING -> ChipPalette(
            bgColor = PosWarning.copy(alpha = 0.12f),
            borderColor = PosWarning.copy(alpha = 0.35f),
            iconTint = warningInk,
            textTint = warningInk,
            icon = Icons.Rounded.Warning
        )
        MessageSeverity.ERROR -> ChipPalette(
            bgColor = PosError.copy(alpha = 0.12f),
            borderColor = PosError.copy(alpha = 0.35f),
            iconTint = errorInk,
            textTint = errorInk,
            icon = Icons.Rounded.Warning
        )
        MessageSeverity.INFO -> ChipPalette(
            bgColor = posInfoSoftContainerColor(),
            borderColor = posInfoBorderColor(),
            iconTint = posBrandAccentColor(),
            textTint = MaterialTheme.colorScheme.onPrimaryContainer,
            icon = Icons.Rounded.Info
        )
    }
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = bgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = text,
                tint = iconTint,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = textTint
            )
        }
    }
}

private data class ChipPalette(
    val bgColor: Color,
    val borderColor: Color,
    val iconTint: Color,
    val textTint: Color,
    val icon: ImageVector
)

private data class BannerPalette(
    val bgColor: Color,
    val borderColor: Color,
    val tint: Color,
    val icon: ImageVector
)

@Composable
internal fun T04FeedbackBannerView(
    banner: FeedbackBanner,
    onDismiss: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val successInk = posSuccessInkColor()
    val warningInk = posWarningInkColor()
    val errorInk = posErrorInkColor()
    val (bgColor, borderColor, tint, icon) = when (banner.severity) {
        MessageSeverity.SUCCESS -> BannerPalette(
            bgColor = PosSuccess.copy(alpha = 0.10f),
            borderColor = PosSuccess.copy(alpha = 0.45f),
            tint = successInk,
            icon = Icons.Rounded.CheckCircle
        )
        MessageSeverity.WARNING -> BannerPalette(
            bgColor = PosWarning.copy(alpha = 0.10f),
            borderColor = PosWarning.copy(alpha = 0.45f),
            tint = warningInk,
            icon = Icons.Rounded.Warning
        )
        MessageSeverity.ERROR -> BannerPalette(
            bgColor = PosError.copy(alpha = 0.10f),
            borderColor = PosError.copy(alpha = 0.45f),
            tint = errorInk,
            icon = Icons.Rounded.Warning
        )
        MessageSeverity.INFO -> BannerPalette(
            bgColor = posInfoSoftContainerColor(),
            borderColor = posInfoBorderColor(),
            tint = posBrandAccentColor(),
            icon = Icons.Rounded.Info
        )
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("feedback_banner"),
        shape = MaterialTheme.shapes.medium,
        color = bgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = if (onDismiss != null) 4.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = banner.severity.name,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = banner.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (onDismiss != null) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("dismiss_banner_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Tutup pesan",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun T04InfoRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = valueColor
        )
    }
}

@Composable
internal fun T04PrimaryButton(
    text: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    icon: ImageVector? = null
) {
    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        shape = MaterialTheme.shapes.medium,
        colors = posPrimaryButtonColors(),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .testTag(testTag)
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = Color.White
            )
            Spacer(modifier = Modifier.width(10.dp))
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
        )
    }
}

@Composable
internal fun T04SecondaryButton(
    text: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(
            width = 1.dp,
            color = if (enabled) {
                MaterialTheme.colorScheme.outline
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .testTag(testTag)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge
        )
    }
}
