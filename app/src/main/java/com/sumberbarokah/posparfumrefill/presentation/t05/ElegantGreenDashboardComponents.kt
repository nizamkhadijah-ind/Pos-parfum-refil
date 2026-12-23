package com.sumberbarokah.posparfumrefill.presentation.t05

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sumberbarokah.posparfumrefill.R
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.presentation.t04.LicenseSummaryUi
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.theme.LocalPosDarkTheme
import com.sumberbarokah.posparfumrefill.presentation.theme.PosCardStatRadius
import com.sumberbarokah.posparfumrefill.presentation.theme.PosCtaRadius
import com.sumberbarokah.posparfumrefill.presentation.theme.PosError
import com.sumberbarokah.posparfumrefill.presentation.theme.PosPrimaryDark
import com.sumberbarokah.posparfumrefill.presentation.theme.PosPrimaryDeep
import com.sumberbarokah.posparfumrefill.presentation.theme.PosPrimaryLight
import com.sumberbarokah.posparfumrefill.presentation.theme.PosSearchBarRadius
import com.sumberbarokah.posparfumrefill.presentation.theme.PosSelectedNavDark
import com.sumberbarokah.posparfumrefill.presentation.theme.PosTextMuted
import com.sumberbarokah.posparfumrefill.presentation.theme.PosTextOnPrimary
import com.sumberbarokah.posparfumrefill.presentation.theme.PosWarning
import com.sumberbarokah.posparfumrefill.presentation.theme.posBorderSubtleColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posBrandAccentColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posElevatedSurfaceColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posErrorInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posInfoSoftContainerColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posPrimaryButtonColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posStatIconColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posSuccessInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posWarningInkColor

internal data class DashboardAlertItem(
    val id: String,
    val title: String,
    val message: String,
    val severity: MessageSeverity,
    val onActionClick: (() -> Unit)? = null,
    val actionLabel: String? = null
)

internal fun buildRealDashboardAlerts(
    licenseSummary: LicenseSummaryUi?,
    isOwner: Boolean,
    pendingApprovalCount: Int,
    onOpenPendingApprovals: (() -> Unit)? = null,
    onOpenLicenseStatus: (() -> Unit)? = null
): List<DashboardAlertItem> {
    val alerts = mutableListOf<DashboardAlertItem>()

    when {
        licenseSummary?.clockAnomaly == true -> {
            alerts += DashboardAlertItem(
                id = "license_clock_anomaly",
                title = "Periksa Waktu Perangkat",
                message = "Waktu perangkat terdeteksi mundur. Revalidasi lisensi QR disarankan.",
                severity = MessageSeverity.WARNING,
                onActionClick = onOpenLicenseStatus,
                actionLabel = "Cek Lisensi"
            )
        }
        licenseSummary?.status == SubscriptionStatus.GRACE_PERIOD -> {
            alerts += DashboardAlertItem(
                id = "license_grace",
                title = "Masa Tenggang Lisensi",
                message = "Masa tenggang lisensi sedang berjalan. Perpanjang via QR agar operasional tetap lancar.",
                severity = MessageSeverity.WARNING,
                onActionClick = onOpenLicenseStatus,
                actionLabel = "Status Lisensi"
            )
        }
        licenseSummary?.status == SubscriptionStatus.EXPIRED -> {
            alerts += DashboardAlertItem(
                id = "license_expired",
                title = "Lisensi Berakhir",
                message = "Masa berlaku lisensi berakhir. Segera perpanjang lisensi melalui menu Lainnya.",
                severity = MessageSeverity.ERROR,
                onActionClick = onOpenLicenseStatus,
                actionLabel = "Perpanjang"
            )
        }
    }

    if (isOwner && pendingApprovalCount > 0) {
        alerts += DashboardAlertItem(
            id = "pending_stock_approvals",
            title = "$pendingApprovalCount Persetujuan Bahan Menunggu",
            message = "Ada permintaan pemakaian bahan melebihi batas kasir yang perlu diputuskan Pemilik.",
            severity = MessageSeverity.INFO,
            onActionClick = onOpenPendingApprovals,
            actionLabel = "Tinjau"
        )
    }

    return alerts
}

@Composable
internal fun AppHeader(
    userDisplayName: String,
    isOwner: Boolean,
    unreadAlertCount: Int,
    isWide: Boolean,
    onOpenNotifications: () -> Unit,
    onOpenAccountSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val headerBrush = Brush.verticalGradient(
        colors = listOf(PosPrimaryDark, PosPrimaryDeep)
    )
    val maxContentWidth = if (isWide) 880.dp else 600.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .testTag("t05_home_app_header")
            .clip(RoundedCornerShape(bottomStart = 22.dp, bottomEnd = 22.dp))
            .background(headerBrush)
            .statusBarsPadding()
            .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 12.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = maxContentWidth)
        ) {
            // Toolbar: tinggi 56dp, logo 36x36dp, nama aplikasi utuh tanpa terpotong, badge 12sp
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("t05_home_identity_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_launcher_emerald_1797781090080),
                            contentDescription = "Logo Pos Parfum Refill",
                            modifier = Modifier
                                .size(26.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                    }
                    Row(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 18.sp,
                                lineHeight = 24.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = PosTextOnPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("t05_home_app_name")
                        )
                        T05RoleBadge(
                            isOwner = isOwner,
                            modifier = Modifier.testTag("t05_header_role_badge")
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier.testTag("t05_home_notification_button")
                    ) {
                        Box(contentAlignment = Alignment.TopEnd) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = if (unreadAlertCount > 0) {
                                    "Notifikasi ($unreadAlertCount aktif)"
                                } else {
                                    "Notifikasi"
                                },
                                tint = PosTextOnPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                            if (unreadAlertCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(PosError)
                                        .testTag("t05_home_notification_badge")
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onOpenAccountSheet,
                        modifier = Modifier.testTag("t05_account_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AccountCircle,
                            contentDescription = "Informasi akun dan profil pengguna",
                            tint = PosTextOnPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Sapaan: baris pertama 15sp, jarak 4dp, nama pengguna dinamis 23sp
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("t05_home_greeting_area"),
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
            ) {
                Text(
                    text = "Assalamu'alaikum,",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 15.sp,
                        lineHeight = 18.sp
                    ),
                    color = PosTextOnPrimary.copy(alpha = 0.86f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = userDisplayName.ifBlank { if (isOwner) "Pemilik Toko" else "Kasir" },
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = 23.sp,
                        lineHeight = 27.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = PosTextOnPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("t05_home_greeting_name")
                )
            }
        }
    }
}

@Composable
internal fun SubscriptionStatusStrip(
    licenseSummary: LicenseSummaryUi?,
    isWide: Boolean,
    onOpenDetail: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalPosDarkTheme.current
    val maxContentWidth = if (isWide) 880.dp else 600.dp
    val severity = licenseSummarySeverity(licenseSummary)

    val remainingText = when {
        licenseSummary == null -> "Offline Lokal"
        licenseSummary.clockAnomaly -> "Periksa Waktu"
        licenseSummary.isNotYetActive -> "Belum Aktif"
        licenseSummary.status == SubscriptionStatus.EXPIRED -> "Kedaluwarsa"
        licenseSummary.status == SubscriptionStatus.RECOVERY_MODE -> "Recovery Mode"
        licenseSummary.remainingDays != null -> {
            if (licenseSummary.remainingDays <= 0L) "Berakhir hari ini" else "${licenseSummary.remainingDays} hari tersisa"
        }
        licenseSummary.status == SubscriptionStatus.GRACE_PERIOD -> "Masa Tenggang"
        else -> "Aktif"
    }

    val statusBadgeText = when {
        licenseSummary == null -> "Lokal"
        licenseSummary.clockAnomaly -> "Waktu"
        licenseSummary.isNotYetActive -> "Menunggu"
        licenseSummary.status == SubscriptionStatus.DEMO -> "Demo"
        licenseSummary.status == SubscriptionStatus.ACTIVE -> when (licenseSummary.planCode) {
            PlanCode.PREMIUM -> "Premium"
            PlanCode.BIASA -> "Aktif"
        }
        licenseSummary.status == SubscriptionStatus.GRACE_PERIOD -> "Tenggang"
        licenseSummary.status == SubscriptionStatus.RECOVERY_MODE -> "Recovery"
        licenseSummary.status == SubscriptionStatus.EXPIRED -> "Habis"
        else -> "Lokal"
    }

    val badgeBg = when (severity) {
        MessageSeverity.SUCCESS -> if (isDark) PosSelectedNavDark else PosPrimaryLight
        MessageSeverity.INFO -> posInfoSoftContainerColor()
        MessageSeverity.WARNING -> PosWarning.copy(alpha = if (isDark) 0.22f else 0.14f)
        MessageSeverity.ERROR -> PosError.copy(alpha = if (isDark) 0.24f else 0.12f)
    }
    val badgeInk = when (severity) {
        MessageSeverity.SUCCESS -> posSuccessInkColor()
        MessageSeverity.INFO -> posBrandAccentColor()
        MessageSeverity.WARNING -> posWarningInkColor()
        MessageSeverity.ERROR -> posErrorInkColor()
    }
    val clockTint = when (severity) {
        MessageSeverity.WARNING -> posWarningInkColor()
        MessageSeverity.ERROR -> posErrorInkColor()
        MessageSeverity.SUCCESS, MessageSeverity.INFO -> posBrandAccentColor()
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .testTag("t05_home_subscription_strip"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = maxContentWidth)
                .heightIn(min = 64.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_clock_status),
                contentDescription = "Status masa aktif langganan",
                tint = clockTint,
                modifier = Modifier.size(32.dp)
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Status Langganan",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 13.sp,
                        lineHeight = 16.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = remainingText,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 18.sp,
                            lineHeight = 22.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = badgeBg,
                        modifier = Modifier.testTag("t05_home_subscription_badge")
                    ) {
                        Text(
                            text = statusBadgeText,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 13.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = badgeInk,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button, onClick = onOpenDetail)
                    .padding(horizontal = 8.dp)
                    .testTag("t05_home_subscription_detail_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Detail",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 15.sp,
                        lineHeight = 19.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = posBrandAccentColor()
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Lihat detail langganan",
                    tint = posBrandAccentColor(),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = posBorderSubtleColor())
    }
}

@Composable
internal fun DashboardSearchBar(
    query: String,
    activeFilterCount: Int,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onOpenFilter: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalPosDarkTheme.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp, max = 56.dp)
            .testTag("t05_home_search_bar"),
        shape = RoundedCornerShape(PosSearchBarRadius),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = if (isDark) 0.dp else 2.dp,
        border = BorderStroke(1.dp, posBorderSubtleColor())
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "Cari produk atau aroma",
                tint = posBrandAccentColor(),
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                cursorBrush = SolidColor(posBrandAccentColor()),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                modifier = Modifier
                    .weight(1f)
                    .testTag("t05_home_search_input"),
                decorationBox = { innerTextField ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (query.isEmpty()) {
                            Text(
                                text = "Cari produk atau aroma…",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp
                                ),
                                color = if (isDark) MaterialTheme.colorScheme.onSurfaceVariant else PosTextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        innerTextField()
                    }
                }
            )
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.testTag("t05_home_search_clear")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Hapus pencarian",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            IconButton(
                onClick = onOpenFilter,
                modifier = Modifier.testTag("t05_home_filter_button")
            ) {
                Box(contentAlignment = Alignment.TopEnd) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_filter_sliders),
                        contentDescription = "Filter katalog",
                        tint = if (activeFilterCount > 0) {
                            posBrandAccentColor()
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp)
                    )
                    if (activeFilterCount > 0) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(posBrandAccentColor())
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun DashboardStatisticCard(
    label: String,
    value: String,
    supporting: String,
    iconPainter: Painter,
    lightIconContainer: Color,
    lightIconTint: Color,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    iconTag: String? = null,
    textColumnTag: String? = null,
    onClick: (() -> Unit)? = null
) {
    val isDark = LocalPosDarkTheme.current
    val (iconBg, iconTint) = posStatIconColors(lightIconContainer, lightIconTint)
    val clickModifier = if (onClick != null) {
        Modifier
            .heightIn(min = 84.dp)
            .clickable(role = Role.Button, onClick = onClick)
    } else {
        Modifier.heightIn(min = 84.dp)
    }
    val (valueFontSize, valueLineHeight) = when {
        value.length >= 15 -> 12.sp to 16.sp
        value.length >= 12 -> 13.sp to 17.sp
        value.length >= 9 -> 14.5.sp to 19.sp
        else -> 17.sp to 21.sp
    }

    Surface(
        modifier = modifier.then(clickModifier),
        shape = RoundedCornerShape(PosCardStatRadius),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = if (isDark) 0.dp else 1.5.dp,
        border = BorderStroke(1.dp, posBorderSubtleColor())
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconBg)
                    .then(if (iconTag != null) Modifier.testTag(iconTag) else Modifier),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = iconPainter,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .then(if (textColumnTag != null) Modifier.testTag(textColumnTag) else Modifier),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = valueFontSize,
                        lineHeight = valueLineHeight,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.2).sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = valueColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = supporting,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun PrimaryActionButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(PosCtaRadius),
        colors = posPrimaryButtonColors(),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .semantics {
                if (!enabled) disabled()
            }
            .testTag("t05_home_add_order_button")
    ) {
        Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = null,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 17.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.SemiBold
            )
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DashboardNotificationsSheet(
    alerts: List<DashboardAlertItem>,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = posElevatedSurfaceColor()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .testTag("t05_home_notifications_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Notifikasi Toko",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Tutup notifikasi"
                    )
                }
            }

            if (alerts.isEmpty()) {
                T05EmptyStateCard(
                    title = "Tidak ada notifikasi baru",
                    subtitle = "Status lisensi dan antrean persetujuan toko dalam kondisi normal.",
                    testTag = "t05_home_notifications_empty"
                )
            } else {
                alerts.forEach { alert ->
                    val isWarning = alert.severity == MessageSeverity.WARNING || alert.severity == MessageSeverity.ERROR
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, posBorderSubtleColor())
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = if (isWarning) Icons.Rounded.Warning else Icons.Rounded.Info,
                                contentDescription = null,
                                tint = if (isWarning) posWarningInkColor() else posBrandAccentColor(),
                                modifier = Modifier.size(22.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = alert.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = alert.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            val actionClick = alert.onActionClick
                            val actionLabel = alert.actionLabel
                            if (actionClick != null && !actionLabel.isNullOrBlank()) {
                                Button(
                                    onClick = {
                                        onDismiss()
                                        actionClick()
                                    },
                                    colors = posPrimaryButtonColors(),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(actionLabel)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
