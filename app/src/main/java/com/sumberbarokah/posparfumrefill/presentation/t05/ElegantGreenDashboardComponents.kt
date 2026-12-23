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
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.presentation.t04.LicenseSummaryUi
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.theme.LocalPosDarkTheme
import com.sumberbarokah.posparfumrefill.presentation.theme.PosAccentGreen
import com.sumberbarokah.posparfumrefill.presentation.theme.PosAccentLight
import com.sumberbarokah.posparfumrefill.presentation.theme.PosCardMainRadius
import com.sumberbarokah.posparfumrefill.presentation.theme.PosCardStatRadius
import com.sumberbarokah.posparfumrefill.presentation.theme.PosCtaRadius
import com.sumberbarokah.posparfumrefill.presentation.theme.PosError
import com.sumberbarokah.posparfumrefill.presentation.theme.PosIconContainerRadius
import com.sumberbarokah.posparfumrefill.presentation.theme.PosPrimaryDark
import com.sumberbarokah.posparfumrefill.presentation.theme.PosPrimaryDeep
import com.sumberbarokah.posparfumrefill.presentation.theme.PosSearchBarRadius
import com.sumberbarokah.posparfumrefill.presentation.theme.PosTextOnPrimary
import com.sumberbarokah.posparfumrefill.presentation.theme.PosTextSecondary
import com.sumberbarokah.posparfumrefill.presentation.theme.PosWarning
import com.sumberbarokah.posparfumrefill.presentation.theme.posBorderSubtleColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posBrandAccentColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posElevatedSurfaceColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posPrimaryButtonColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posStatIconColors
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
    storeName: String,
    userDisplayName: String,
    isOwner: Boolean,
    licenseSummary: LicenseSummaryUi?,
    unreadAlertCount: Int,
    searchQuery: String,
    activeFilterCount: Int,
    isWide: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onOpenFilterSheet: () -> Unit,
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
            .testTag("t05_home_app_header"),
        contentAlignment = Alignment.TopCenter
    ) {
        // Backdrop hijau gelap berakhir di tengah Search Bar (split-edge) agar tinggi area hijau berkurang nyata
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(bottom = 26.dp)
                .clip(RoundedCornerShape(bottomStart = 22.dp, bottomEnd = 22.dp))
                .background(headerBrush)
                .testTag("t05_home_header_backdrop")
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = maxContentWidth)
                .statusBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            // A. Baris Identitas Aplikasi: tinggi 52–56dp, logo 36–40dp, nama 19–20sp, badge 12–13sp, ikon 22–24dp
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp, max = 56.dp)
                    .testTag("t05_home_identity_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                                .clip(RoundedCornerShape(7.dp))
                        )
                    }
                    Row(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 19.5.sp,
                                lineHeight = 24.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = PosTextOnPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        T05RoleBadge(
                            isOwner = isOwner,
                            modifier = Modifier.testTag("t05_header_role_badge")
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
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
                                modifier = Modifier.size(23.dp)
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
                            contentDescription = "Menu akun, profil toko, dan lisensi",
                            tint = PosTextOnPrimary,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // C. Area Sapaan: 40–48dp ("Assalamu'alaikum," 14–15sp + nama 18–20sp, jarak 2dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 40.dp, max = 48.dp)
                    .testTag("t05_home_greeting_area"),
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
            ) {
                Text(
                    text = "Assalamu'alaikum,",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp,
                        lineHeight = 16.sp
                    ),
                    color = PosTextOnPrimary.copy(alpha = 0.86f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = userDisplayName.ifBlank { if (isOwner) "Pemilik Toko" else "Kasir" },
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = 18.5.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = PosTextOnPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("t05_home_greeting_name")
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // B. Kartu Identitas Toko: ringkas <= 84dp (target ~62dp), ikon 40dp, padding horizontal 12dp
            StoreIdentityCard(
                storeName = storeName.ifBlank { stringResource(R.string.app_name) },
                licenseSummary = licenseSummary,
                onClick = onOpenAccountSheet
            )

            Spacer(modifier = Modifier.height(8.dp))

            // D. Search Bar Dashboard: 52–56dp, menjembatani tepi bawah header hijau dan konten
            DashboardSearchBar(
                searchQuery = searchQuery,
                activeFilterCount = activeFilterCount,
                onSearchQueryChange = onSearchQueryChange,
                onSearchSubmit = onSearchSubmit,
                onOpenFilterSheet = onOpenFilterSheet
            )
        }
    }
}

@Composable
internal fun StoreIdentityCard(
    storeName: String,
    licenseSummary: LicenseSummaryUi?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val severity = licenseSummarySeverity(licenseSummary)
    val indicatorColor = when (severity) {
        MessageSeverity.SUCCESS -> PosAccentGreen
        MessageSeverity.INFO -> PosAccentLight
        MessageSeverity.WARNING -> PosWarning
        MessageSeverity.ERROR -> PosError
    }
    val statusText = licenseSummaryChipText(licenseSummary)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp, max = 84.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("t05_home_store_card"),
        shape = RoundedCornerShape(PosCardMainRadius),
        color = Color(0xFF146846).copy(alpha = 0.56f),
        border = BorderStroke(1.dp, PosAccentLight.copy(alpha = 0.28f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(PosAccentLight.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_storefront_outline),
                    contentDescription = null,
                    tint = PosTextOnPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = storeName,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 16.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = PosTextOnPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("t05_header_store_name")
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(indicatorColor)
                    )
                    Text(
                        text = "$statusText • Offline Lokal",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.5.sp,
                            lineHeight = 16.sp
                        ),
                        color = PosTextOnPrimary.copy(alpha = 0.90f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Buka identitas toko dan lisensi",
                tint = PosTextOnPrimary.copy(alpha = 0.86f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
internal fun DashboardSearchBar(
    searchQuery: String,
    activeFilterCount: Int,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onOpenFilterSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalPosDarkTheme.current
    val textColor = MaterialTheme.colorScheme.onSurface
    val accentColor = posBrandAccentColor()

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp, max = 56.dp)
            .testTag("t05_home_search_bar"),
        shape = RoundedCornerShape(PosSearchBarRadius),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = if (isDark) 0.dp else 3.dp,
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
                contentDescription = "Cari parfum atau aroma",
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )

            Spacer(modifier = Modifier.width(10.dp))

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (searchQuery.isEmpty()) {
                    Text(
                        text = "Cari parfum atau aroma...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isDark) MaterialTheme.colorScheme.onSurfaceVariant else PosTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = textColor),
                    cursorBrush = SolidColor(accentColor),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearchSubmit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                        .testTag("t05_home_search_input")
                )
            }

            if (searchQuery.isNotEmpty()) {
                IconButton(
                    onClick = { onSearchQueryChange("") },
                    modifier = Modifier.testTag("t05_home_search_clear_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Bersihkan pencarian",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            IconButton(
                onClick = onOpenFilterSheet,
                modifier = Modifier.testTag("t05_home_filter_button")
            ) {
                Box(contentAlignment = Alignment.TopEnd) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_filter_sliders),
                        contentDescription = "Filter pencarian parfum",
                        tint = if (activeFilterCount > 0) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    if (activeFilterCount > 0) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(accentColor)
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
    onClick: (() -> Unit)? = null
) {
    val isDark = LocalPosDarkTheme.current
    val (iconBg, iconTint) = posStatIconColors(lightIconContainer, lightIconTint)
    val clickModifier = if (onClick != null) {
        Modifier
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }
    val valueFontSize = when {
        value.length >= 14 -> 18.sp
        value.length >= 12 -> 20.sp
        else -> 22.sp
    }

    Surface(
        modifier = modifier.then(clickModifier),
        shape = RoundedCornerShape(PosCardStatRadius),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = if (isDark) 0.dp else 1.5.dp,
        border = BorderStroke(1.dp, posBorderSubtleColor())
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = iconPainter,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = valueFontSize,
                        lineHeight = 26.sp,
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
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.5.sp,
                        lineHeight = 16.sp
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
            .heightIn(min = 52.dp)
            .semantics {
                if (!enabled) disabled()
            }
            .testTag("t05_home_add_order_button")
    ) {
        Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = null,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge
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
