package com.sumberbarokah.posparfumrefill.presentation.t05

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.R
import com.sumberbarokah.posparfumrefill.domain.catalog.AromaSalesPerformance
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogSortOption
import com.sumberbarokah.posparfumrefill.domain.catalog.ProductType
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.presentation.t04.LicenseSummaryUi
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.theme.PosCardMainRadius
import com.sumberbarokah.posparfumrefill.presentation.theme.PosStatCustomerContainer
import com.sumberbarokah.posparfumrefill.presentation.theme.PosStatCustomerTint
import com.sumberbarokah.posparfumrefill.presentation.theme.PosStatSalesContainer
import com.sumberbarokah.posparfumrefill.presentation.theme.PosStatSalesTint
import com.sumberbarokah.posparfumrefill.presentation.theme.PosStatStockContainer
import com.sumberbarokah.posparfumrefill.presentation.theme.PosStatStockTint
import com.sumberbarokah.posparfumrefill.presentation.theme.PosStatTxContainer
import com.sumberbarokah.posparfumrefill.presentation.theme.PosStatTxTint
import com.sumberbarokah.posparfumrefill.presentation.theme.PosThemeMode
import com.sumberbarokah.posparfumrefill.presentation.theme.PosWarning
import com.sumberbarokah.posparfumrefill.presentation.theme.posBorderSubtleColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posBrandAccentColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posErrorInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posInfoSoftContainerColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posSuccessInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posWarningInkColor
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DASHBOARD_TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern(
    "dd MMM, HH:mm",
    Locale.Builder().setLanguage("id").setRegion("ID").build()
)

@Composable
internal fun WorkspaceBerandaScreen(
    state: T05UiState,
    licenseSummary: LicenseSummaryUi?,
    isWide: Boolean,
    onOpenCatalogInLainnya: () -> Unit,
    onOpenUnpricedCatalog: () -> Unit,
    onOpenRecipes: (() -> Unit)? = null,
    onOpenPurchases: (() -> Unit)? = null,
    onOpenStockInventory: (() -> Unit)? = null,
    onOpenReports: (() -> Unit)? = null,
    onOpenCart: (() -> Unit)? = null,
    onOpenCashSession: (() -> Unit)? = null,
    cashSessionSubtitle: String? = null,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier,
    userDisplayName: String = "",
    pendingApprovalCount: Int = 0,
    onOpenAccountSheet: (() -> Unit)? = null,
    onOpenPendingApprovals: (() -> Unit)? = null,
    onOpenLicenseStatus: (() -> Unit)? = null,
    onOpenHistory: (() -> Unit)? = null,
    onSearchQueryChange: (String) -> Unit = {},
    onSubmitSearch: () -> Unit = {},
    onApplyCatalogFilters: (
        productType: ProductType?,
        unpricedOnly: Boolean,
        gender: String?,
        family: String?,
        includeInactive: Boolean,
        sortOption: CatalogSortOption
    ) -> Unit = { _, _, _, _, _, _ -> },
    onResetAllFilters: () -> Unit = {},
    onRetryLoad: () -> Unit = {}
) {
    val salesSummary = state.dashboardSalesSummary
    val unpricedCount = state.unpricedActiveCatalogCount
    var showNotificationsSheet by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }

    val alerts = remember(licenseSummary, state.isOwner, pendingApprovalCount) {
        buildRealDashboardAlerts(
            licenseSummary = licenseSummary,
            isOwner = state.isOwner,
            pendingApprovalCount = pendingApprovalCount,
            onOpenPendingApprovals = onOpenPendingApprovals,
            onOpenLicenseStatus = onOpenLicenseStatus
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .testTag("t05_home_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Header Hijau (toolbar + sapaan)
        AppHeader(
            userDisplayName = userDisplayName,
            isOwner = state.isOwner,
            unreadAlertCount = alerts.size,
            isWide = isWide,
            onOpenNotifications = { showNotificationsSheet = true },
            onOpenAccountSheet = { onOpenAccountSheet?.invoke() }
        )

        // 2. Status Langganan Horizontal (64dp)
        SubscriptionStatusStrip(
            licenseSummary = licenseSummary,
            isWide = isWide,
            onOpenDetail = { onOpenLicenseStatus?.invoke() }
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = if (isWide) 880.dp else 600.dp)
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (state.banner != null) {
                T05BannerView(banner = state.banner, onDismiss = onDismissBanner)
            }

            val warningNotice = when {
                licenseSummary?.clockAnomaly == true ->
                    "Waktu perangkat terdeteksi mundur. Revalidasi lisensi QR disarankan."
                licenseSummary?.status == SubscriptionStatus.GRACE_PERIOD ->
                    "Masa tenggang lisensi sedang berjalan. Perpanjang via QR agar operasional tetap lancar."
                licenseSummary?.status == SubscriptionStatus.EXPIRED ->
                    "Masa berlaku lisensi berakhir. Segera perpanjang lisensi melalui menu Lainnya."
                else -> null
            }
            if (warningNotice != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = PosWarning.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, PosWarning.copy(alpha = 0.38f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = "Peringatan lisensi",
                            tint = posWarningInkColor(),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = warningNotice,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // 3. Search Bar & Filter Katalog
            DashboardSearchBar(
                query = state.searchQuery,
                activeFilterCount = state.activeCatalogFilterCount,
                onQueryChange = onSearchQueryChange,
                onSubmit = onSubmitSearch,
                onOpenFilter = { showFilterSheet = true }
            )

            // 4. Empat Kartu Statistik Horizontal dalam Grid 2 Kolom (jarak horizontal & vertikal 12dp)
            val todayTotal = salesSummary?.todaySalesTotalIdr ?: 0L
            val monthTotal = salesSummary?.monthSalesTotalIdr ?: 0L
            val todayTx = salesSummary?.todayTransactionCount ?: 0
            val monthTx = salesSummary?.monthTransactionCount ?: 0
            val stockCounts = salesSummary?.stockStatusCounts

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("t05_home_sales_section"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    DashboardStatisticCard(
                        label = "Penjualan Hari Ini",
                        value = if (todayTx > 0) formatRupiahId(Rupiah(todayTotal)) else "Rp 0",
                        supporting = "$todayTx transaksi hari ini",
                        iconPainter = painterResource(id = R.drawable.ic_wallet_sales),
                        lightIconContainer = PosStatSalesContainer,
                        lightIconTint = PosStatSalesTint,
                        valueColor = if (todayTx > 0) posSuccessInkColor() else MaterialTheme.colorScheme.onSurface,
                        iconTag = "t05_home_today_sales_card_icon",
                        textColumnTag = "t05_home_today_sales_card_text",
                        onClick = onOpenHistory,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("t05_home_today_sales_card")
                    )
                    DashboardStatisticCard(
                        label = "Transaksi",
                        value = "$todayTx transaksi",
                        supporting = "Bulan ini: $monthTx transaksi",
                        iconPainter = painterResource(id = R.drawable.ic_receipt_outline),
                        lightIconContainer = PosStatTxContainer,
                        lightIconTint = PosStatTxTint,
                        iconTag = "t05_home_transactions_card_icon",
                        textColumnTag = "t05_home_transactions_card_text",
                        onClick = onOpenHistory,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("t05_home_transactions_card")
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    DashboardStatisticCard(
                        label = "Omzet Bulan Ini",
                        value = if (monthTx > 0) formatRupiahId(Rupiah(monthTotal)) else "Rp 0",
                        supporting = "$monthTx transaksi bulan ini",
                        iconPainter = painterResource(id = R.drawable.ic_wallet_sales),
                        lightIconContainer = PosStatCustomerContainer,
                        lightIconTint = PosStatCustomerTint,
                        valueColor = if (monthTx > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        iconTag = "t05_home_month_sales_card_icon",
                        textColumnTag = "t05_home_month_sales_card_text",
                        onClick = onOpenReports ?: onOpenHistory,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("t05_home_month_sales_card")
                    )
                    DashboardStatisticCard(
                        label = "Stok Habis",
                        value = stockCounts?.let { "${it.outOfStockItemCount} item" } ?: "0 item",
                        supporting = when {
                            stockCounts == null -> "Data stok belum tersedia"
                            stockCounts.activeItemCount == 0 -> "Belum ada bahan aktif"
                            stockCounts.outOfStockItemCount == 0 -> "Semua (${stockCounts.activeItemCount}) tersedia"
                            else -> "dari ${stockCounts.activeItemCount} bahan aktif"
                        },
                        iconPainter = painterResource(id = R.drawable.ic_inventory_box),
                        lightIconContainer = PosStatStockContainer,
                        lightIconTint = PosStatStockTint,
                        valueColor = if ((stockCounts?.outOfStockItemCount ?: 0) > 0) {
                            posWarningInkColor()
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        iconTag = "t05_home_stock_card_icon",
                        textColumnTag = "t05_home_stock_card_text",
                        onClick = onOpenStockInventory,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("t05_home_stock_card")
                    )
                }
            }

            // 2. Grafik Penjualan 7 Hari Terakhir
            SalesChartCard(
                summary = salesSummary,
                isLoading = state.isLoading,
                errorMessage = state.dashboardSalesError,
                onRetry = onRetryLoad
            )

            // 3. Tombol Utama (+ Tambah Pesanan) tepat di bawah grafik
            PrimaryActionButton(
                text = "Tambah Pesanan",
                enabled = onOpenCart != null,
                onClick = { onOpenCart?.invoke() }
            )

            if (salesSummary != null && salesSummary.hasSalesThisMonth) {
                AromaHighlightsCard(
                    topAroma = salesSummary.topSellingAroma,
                    leastAroma = salesSummary.leastSellingAroma,
                    performanceList = salesSummary.aromaPerformanceList
                )

                if (salesSummary.recentTransactions.isNotEmpty()) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("t05_home_recent_transactions"),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(PosCardMainRadius),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, posBorderSubtleColor())
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Transaksi Terakhir",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            salesSummary.recentTransactions.forEachIndexed { idx, tx ->
                                if (idx > 0) T05SubtleDivider()
                                val timeLabel = Instant.ofEpochMilli(tx.settledAtEpochMillis)
                                    .atZone(ZoneId.systemDefault())
                                    .format(DASHBOARD_TIME_FORMAT)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = tx.transactionNumber,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = timeLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = formatRupiahId(Rupiah(tx.grandTotalIdr)),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = posSuccessInkColor()
                                    )
                                }
                            }
                        }
                    }
                }
            }



                // 3. Akses Cepat Operasional (hanya modul yang benar-benar ada)
                T05SectionGroup(
                    title = "Akses Cepat",
                    subtitle = "Modul aktif dapat langsung dibuka sesuai izin akun Anda."
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QuickShortcutTile(
                                title = "Katalog Parfum",
                                subtitle = "Daftar & detail",
                                icon = Icons.Rounded.ShoppingCart,
                                enabled = true,
                                onClick = onOpenCatalogInLainnya,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("t05_home_shortcut_catalog")
                            )
                            QuickShortcutTile(
                                title = "Kelola Harga",
                                subtitle = if (unpricedCount > 0) "$unpricedCount belum diatur" else "Semua harga siap",
                                icon = Icons.Rounded.Edit,
                                enabled = true,
                                badgeWarning = unpricedCount > 0,
                                onClick = onOpenUnpricedCatalog,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("t05_home_shortcut_pricing")
                            )
                        }

                        if (state.isOwner && (onOpenStockInventory != null || onOpenRecipes != null || onOpenReports != null)) {
                            if (onOpenStockInventory != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    QuickShortcutTile(
                                        title = "Manajemen Stok",
                                        subtitle = "Tambah stok & saldo FIFO",
                                        icon = Icons.Rounded.Add,
                                        enabled = true,
                                        onClick = onOpenStockInventory,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("t05_home_shortcut_stock")
                                    )
                                    if (onOpenRecipes != null) {
                                        QuickShortcutTile(
                                            title = "Resep Racikan",
                                            subtitle = "Formula bibit & bahan",
                                            icon = Icons.Rounded.Build,
                                            enabled = true,
                                            onClick = onOpenRecipes,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("t05_home_shortcut_recipes")
                                        )
                                    }
                                }
                            }
                            if (onOpenReports != null || (onOpenStockInventory == null && onOpenRecipes != null)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (onOpenStockInventory == null && onOpenRecipes != null) {
                                        QuickShortcutTile(
                                            title = "Resep Racikan",
                                            subtitle = "Formula bibit & bahan",
                                            icon = Icons.Rounded.Build,
                                            enabled = true,
                                            onClick = onOpenRecipes,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("t05_home_shortcut_recipes")
                                        )
                                    }
                                    if (onOpenReports != null) {
                                        QuickShortcutTile(
                                            title = "Laporan",
                                            subtitle = "Penjualan & laba",
                                            icon = Icons.Rounded.Info,
                                            enabled = true,
                                            onClick = onOpenReports,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("t05_home_shortcut_reports")
                                        )
                                    }
                                }
                            }
                        }

                        // Modul belum tersedia — jujur dinonaktifkan, bukan link palsu
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QuickShortcutTile(
                                title = "Transaksi",
                                subtitle = if (onOpenCart != null) "Keranjang & cuci gratis" else "Belum tersedia",
                                icon = Icons.Rounded.List,
                                enabled = onOpenCart != null,
                                onClick = { onOpenCart?.invoke() },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("t05_home_shortcut_cart")
                            )
                            QuickShortcutTile(
                                title = "Sesi Kas",
                                subtitle = cashSessionSubtitle ?: if (onOpenCashSession != null) "Buka / tutup kas" else "Belum tersedia",
                                icon = Icons.Rounded.DateRange,
                                enabled = onOpenCashSession != null,
                                onClick = { onOpenCashSession?.invoke() },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("t05_home_shortcut_cash_session")
                            )
                        }
                    }
                }

        }
    }

    if (showNotificationsSheet) {
        DashboardNotificationsSheet(
            alerts = alerts,
            onDismiss = { showNotificationsSheet = false }
        )
    }

    if (showFilterSheet) {
        CatalogFilterBottomSheet(
            state = state,
            onApplyFilters = { productType, unpricedOnly, gender, family, includeInactive, sortOption ->
                onApplyCatalogFilters(
                    productType,
                    unpricedOnly,
                    gender,
                    family,
                    includeInactive,
                    sortOption
                )
                showFilterSheet = false
                onSubmitSearch()
            },
            onResetAllFilters = onResetAllFilters,
            onDismiss = { showFilterSheet = false }
        )
    }
}

@Composable
private fun AromaHighlightsCard(
    topAroma: AromaSalesPerformance?,
    leastAroma: AromaSalesPerformance?,
    performanceList: List<AromaSalesPerformance>
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("t05_home_aroma_performance_card"),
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
            Text(
                text = "Performa Aroma Bulan Ini",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (topAroma != null) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowUp,
                                contentDescription = "Aroma paling laris",
                                tint = posSuccessInkColor(),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Paling Laris",
                                style = MaterialTheme.typography.labelMedium,
                                color = posSuccessInkColor()
                            )
                        }
                        Text(
                            text = topAroma.aromaName,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${topAroma.totalQuantity} ${topAroma.unitType.lowercase()} • ${formatRupiahId(Rupiah(topAroma.totalNetSalesIdr))}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Aroma paling sedikit terjual",
                            tint = posWarningInkColor(),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Paling Sedikit",
                            style = MaterialTheme.typography.labelMedium,
                            color = posWarningInkColor()
                        )
                    }
                    if (leastAroma != null) {
                        Text(
                            text = leastAroma.aromaName,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${leastAroma.totalQuantity} ${leastAroma.unitType.lowercase()} • ${formatRupiahId(Rupiah(leastAroma.totalNetSalesIdr))}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = "Belum cukup pembanding",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (performanceList.isNotEmpty()) {
                val maxQty = performanceList.maxOf { it.totalQuantity }.coerceAtLeast(1)
                T05SubtleDivider()
                performanceList.forEach { item ->
                    val ratio = (item.totalQuantity.toFloat() / maxQty.toFloat()).coerceIn(0f, 1f)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.aromaName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${item.totalQuantity} ${item.unitType.lowercase()}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        LinearProgressIndicator(
                            progress = { ratio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickShortcutTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeWarning: Boolean = false
) {
    val accent = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
        badgeWarning -> posWarningInkColor()
        else -> MaterialTheme.colorScheme.primary
    }
    Surface(
        modifier = modifier
            .heightIn(min = 64.dp)
            .semantics { if (!enabled) disabled() }
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        shape = MaterialTheme.shapes.large,
        color = if (enabled) {
            MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.50f)
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (enabled) {
                if (badgeWarning) posWarningInkColor().copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (enabled) 1f else 0.65f)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (enabled) icon else Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (badgeWarning && enabled) posWarningInkColor() else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun HomeFactualMetric(
    label: String,
    value: String,
    highlightColor: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = highlightColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun WorkspaceLainnyaScreen(
    state: T05UiState,
    licenseSummary: LicenseSummaryUi?,
    currentThemeMode: PosThemeMode,
    isWide: Boolean,
    activeCashierCount: Int? = null,
    totalCashierCount: Int? = null,
    centralUnpricedCount: Int = 0,
    onSelectCategory: (LainnyaCategory) -> Unit,
    onRequestLogout: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeCatalogCount = if (state.allActiveCatalogCount > 0) {
        state.allActiveCatalogCount
    } else {
        state.catalogItems.count { it.isActive }
    }
    val categories = LainnyaCategory.entries

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("t05_lainnya_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = if (isWide) 880.dp else 600.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            if (state.banner != null) {
                T05BannerView(banner = state.banner, onDismiss = onDismissBanner)
            }

            T05SectionGroup(
                title = "Kategori Pengaturan",
                subtitle = if (state.isOwner) {
                    "Kelola pengaturan toko, karyawan, produk, transaksi, stok, dan laporan."
                } else {
                    "Pilih kategori untuk melihat menu yang tersedia. Fitur bertanda Khusus Pemilik hanya untuk OWNER."
                },
                modifier = Modifier.testTag("t05_lainnya_categories_group")
            ) {
                if (isWide) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        categories.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                pair.forEach { category ->
                                    LainnyaCategoryItemRow(
                                        category = category,
                                        state = state,
                                        licenseSummary = licenseSummary,
                                        currentThemeMode = currentThemeMode,
                                        activeCashierCount = activeCashierCount,
                                        totalCashierCount = totalCashierCount,
                                        activeCatalogCount = activeCatalogCount,
                                        centralUnpricedCount = centralUnpricedCount,
                                        onClick = { onSelectCategory(category) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        categories.forEach { category ->
                            LainnyaCategoryItemRow(
                                category = category,
                                state = state,
                                licenseSummary = licenseSummary,
                                currentThemeMode = currentThemeMode,
                                activeCashierCount = activeCashierCount,
                                totalCashierCount = totalCashierCount,
                                activeCatalogCount = activeCatalogCount,
                                centralUnpricedCount = centralUnpricedCount,
                                onClick = { onSelectCategory(category) }
                            )
                        }
                    }
                }
            }

            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            )

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("t05_lainnya_logout_card"),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    T05AccountMenuRow(
                        title = "Keluar dari Sesi",
                        subtitle = "Kunci workspace dan kembali ke layar masuk PIN",
                        icon = Icons.AutoMirrored.Rounded.ExitToApp,
                        destructive = true,
                        onClick = onRequestLogout,
                        modifier = Modifier.testTag("t05_account_logout_button")
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun LainnyaCategoryItemRow(
    category: LainnyaCategory,
    state: T05UiState,
    licenseSummary: LicenseSummaryUi?,
    currentThemeMode: PosThemeMode,
    activeCashierCount: Int?,
    totalCashierCount: Int?,
    activeCatalogCount: Int,
    centralUnpricedCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (icon, accentColor, badgeText) = when (category) {
        LainnyaCategory.STORE_SETTINGS -> Triple(
            Icons.Rounded.Settings,
            posBrandAccentColor(),
            licenseSummary?.let { licenseSummaryChipText(it) }
        )

        LainnyaCategory.EMPLOYEES_ACCESS -> Triple(
            Icons.Rounded.Person,
            posBrandAccentColor(),
            when {
                !state.isOwner -> "Khusus Pemilik"
                totalCashierCount != null && totalCashierCount > 0 ->
                    "${activeCashierCount ?: 0}/$totalCashierCount aktif"
                else -> null
            }
        )

        LainnyaCategory.PRODUCTS_RECIPES -> Triple(
            Icons.Rounded.ShoppingCart,
            MaterialTheme.colorScheme.primary,
            when {
                state.isOwner && centralUnpricedCount > 0 -> "$centralUnpricedCount belum berharga"
                !state.isLoading && activeCatalogCount > 0 -> "$activeCatalogCount produk"
                else -> null
            }
        )

        LainnyaCategory.FRAGRANCE_INTELLIGENCE -> Triple(
            Icons.Rounded.Star,
            posBrandAccentColor(),
            null
        )

        LainnyaCategory.TRANSACTIONS_SERVICES -> Triple(
            Icons.Rounded.Build,
            posSuccessInkColor(),
            null
        )

        LainnyaCategory.PURCHASES_INVENTORY -> Triple(
            Icons.Rounded.List,
            posWarningInkColor(),
            if (!state.isOwner) "Khusus Pemilik" else null
        )

        LainnyaCategory.REPORTS -> Triple(
            Icons.Rounded.Info,
            MaterialTheme.colorScheme.primary,
            if (!state.isOwner) "Khusus Pemilik" else null
        )

        LainnyaCategory.APPEARANCE -> Triple(
            Icons.Rounded.Edit,
            posBrandAccentColor(),
            themeModeShortLabel(currentThemeMode)
        )
    }

    T05ActionListRow(
        title = category.title,
        subtitle = category.description,
        icon = icon,
        onClick = onClick,
        accentColor = accentColor,
        badgeText = badgeText,
        modifier = modifier.testTag(category.testTag)
    )
}

@Composable
internal fun WorkspaceLainnyaCategoryDetailScreen(
    category: LainnyaCategory,
    state: T05UiState,
    licenseSummary: LicenseSummaryUi?,
    currentThemeMode: PosThemeMode,
    isWide: Boolean,
    onSelectThemeMode: ((PosThemeMode) -> Unit)?,
    onOpenCatalog: () -> Unit,
    onOpenRecipes: () -> Unit,
    onOpenUsageLimits: () -> Unit,
    onOpenLicenseStatus: () -> Unit,
    onOpenUsers: (() -> Unit)? = null,
    activeCashierCount: Int? = null,
    totalCashierCount: Int? = null,
    onOpenPurchases: (() -> Unit)? = null,
    onOpenStockInventory: (() -> Unit)? = null,
    onOpenStockAdjustment: (() -> Unit)? = null,
    onOpenStockOpname: (() -> Unit)? = null,
    onOpenNonSaleStockOut: (() -> Unit)? = null,
    canPerformStockOpname: Boolean = false,
    canRequestNonSaleOut: Boolean = false,
    onOpenReports: (() -> Unit)? = null,
    onOpenMethanolWashConfig: (() -> Unit)? = null,
    methanolWashConfigSubtitle: String? = null,
    onOpenDiscounts: (() -> Unit)? = null,
    discountsSubtitle: String? = null,
    onOpenPromotionsLoyalty: (() -> Unit)? = null,
    promotionsLoyaltySubtitle: String? = null,
    onOpenCashSession: (() -> Unit)? = null,
    cashSessionSubtitle: String? = null,
    onOpenBackupRestore: (() -> Unit)? = null,
    backupRestoreSubtitle: String? = null,
    onOpenCentralCatalog: (() -> Unit)? = null,
    onOpenCentralUnpriced: (() -> Unit)? = null,
    centralUnpricedCount: Int = 0,
    onOpenBlendAssistant: (() -> Unit)? = null,
    isEssentialOilModuleEnabled: Boolean = false,
    onToggleEssentialOilModule: ((Boolean) -> Unit)? = null,
    onOpenEssentialOilAssistant: (() -> Unit)? = null,
    onOpenQrActivation: (() -> Unit)?,
    onOpenStoreProfile: (() -> Unit)?,
    onOwnerOnlyLockedClick: (String) -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isCatalogUnfiltered = state.searchQuery.isBlank() && state.selectedTypeFilter == null
    val activeCatalogCount = if (state.allActiveCatalogCount > 0) state.allActiveCatalogCount else state.catalogItems.count { it.isActive }
    val activeRecipesCount = state.recipes.count { it.isActive }
    val activeLimitsCount = state.usageLimits.count { it.isActive }
    val cashierBadge = when {
        totalCashierCount != null && totalCashierCount > 0 ->
            "${activeCashierCount ?: 0}/$totalCashierCount aktif"
        else -> "Kelola Kasir"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("t05_lainnya_category_detail_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = if (isWide) 880.dp else 600.dp)
                .testTag("t05_lainnya_category_detail_${category.name.lowercase()}"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (state.banner != null) {
                T05BannerView(banner = state.banner, onDismiss = onDismissBanner)
            }

            when (category) {
                LainnyaCategory.STORE_SETTINGS -> {
                    T05SectionGroup(
                        title = category.title,
                        subtitle = if (state.isOwner) {
                            "Kelola profil toko, format struk, status lisensi, aktivasi QR, dan backup data."
                        } else {
                            "Kasir dapat memantau status lisensi. Pengaturan bertanda Khusus Pemilik hanya untuk OWNER."
                        },
                        modifier = Modifier.testTag("t05_lainnya_account_group")
                    ) {
                        T05ActionListRow(
                            title = "Profil Toko & Struk",
                            subtitle = "Atur identitas toko, alamat, kontak, dan tampilan struk.",
                            icon = Icons.Rounded.Edit,
                            onClick = { onOpenStoreProfile?.invoke() },
                            accentColor = posBrandAccentColor(),
                            enabled = state.isOwner && onOpenStoreProfile != null,
                            lockedLabel = if (state.isOwner) null else "Khusus Pemilik",
                            onDisabledClick = { onOwnerOnlyLockedClick("Profil Toko & Struk") },
                            modifier = Modifier.testTag("t05_account_profile_button")
                        )

                        T05ActionListRow(
                            title = "Status Lisensi",
                            subtitle = "Lihat paket aktif, masa berlaku, dan informasi perangkat.",
                            icon = Icons.Rounded.Info,
                            onClick = onOpenLicenseStatus,
                            badgeText = licenseSummaryChipText(licenseSummary),
                            accentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("t05_exit_workspace_button")
                        )

                        T05ActionListRow(
                            title = "Aktivasi & Perpanjangan",
                            subtitle = "Buat QR aktivasi atau ajukan perpanjangan lisensi.",
                            icon = Icons.Rounded.Refresh,
                            onClick = { onOpenQrActivation?.invoke() },
                            accentColor = posSuccessInkColor(),
                            enabled = state.isOwner && onOpenQrActivation != null,
                            lockedLabel = if (state.isOwner) null else "Khusus Pemilik",
                            onDisabledClick = { onOwnerOnlyLockedClick("Aktivasi & Perpanjangan") },
                            modifier = Modifier.testTag("t05_account_qr_button")
                        )

                        T05ActionListRow(
                            title = "Cadangkan & Pulihkan Data",
                            subtitle = backupRestoreSubtitle
                                ?: "Kelola pencadangan dan pemulihan data toko.",
                            icon = Icons.Rounded.Lock,
                            onClick = { onOpenBackupRestore?.invoke() },
                            accentColor = posWarningInkColor(),
                            enabled = state.isOwner && onOpenBackupRestore != null,
                            lockedLabel = if (state.isOwner) null else "Khusus Pemilik",
                            onDisabledClick = { onOwnerOnlyLockedClick("Cadangkan & Pulihkan Data") },
                            modifier = Modifier.testTag("t13_lainnya_backup_restore")
                        )
                    }
                }

                LainnyaCategory.EMPLOYEES_ACCESS -> {
                    T05SectionGroup(
                        title = category.title,
                        subtitle = if (state.isOwner) {
                            "Kelola akun kasir, PIN individual minimal 6 digit, status aktif/nonaktif, dan izin khusus."
                        } else {
                            "Pengelolaan pengguna, PIN kasir, dan hak akses hanya tersedia untuk Pemilik Toko (OWNER)."
                        },
                        modifier = Modifier.testTag("t05_lainnya_users_group")
                    ) {
                        T05ActionListRow(
                            title = "Pengguna & Hak Akses",
                            subtitle = "Kelola akun kasir, PIN individual, ubah nama, reset PIN, status akun, dan hak akses",
                            icon = Icons.Rounded.Person,
                            onClick = { onOpenUsers?.invoke() },
                            badgeText = if (state.isOwner) cashierBadge else null,
                            accentColor = posBrandAccentColor(),
                            enabled = state.isOwner && onOpenUsers != null,
                            emphasized = state.isOwner,
                            lockedLabel = if (state.isOwner) null else "Khusus Pemilik",
                            onDisabledClick = { onOwnerOnlyLockedClick("Pengguna & Hak Akses") },
                            modifier = Modifier.testTag("t05_lainnya_users")
                        )
                    }
                }

                LainnyaCategory.PRODUCTS_RECIPES -> {
                    T05SectionGroup(
                        title = category.title,
                        subtitle = if (state.isOwner) {
                            "Kelola katalog toko, katalog pusat premium, harga jual, resep racikan, dan batas takaran bahan."
                        } else {
                            "Kasir dapat membuka Katalog Toko & simulasi takaran. Pengaturan bertanda Khusus Pemilik hanya untuk OWNER."
                        },
                        modifier = Modifier.testTag("t05_lainnya_ops_group")
                    ) {
                        T05ActionListRow(
                            title = "Katalog Toko",
                            subtitle = "Kelola daftar parfum, merek, karakter aroma, harga jual, dan informasi produk.",
                            icon = Icons.Rounded.ShoppingCart,
                            onClick = onOpenCatalog,
                            badgeText = if (!state.isLoading && isCatalogUnfiltered) "$activeCatalogCount aktif" else null,
                            emphasized = true,
                            modifier = Modifier.testTag("t05_lainnya_catalog")
                        )

                        if (onOpenCentralCatalog != null) {
                            T05ActionListRow(
                                title = "Katalog Pusat Premium",
                                subtitle = "Jelajahi katalog parfum bawaan aplikasi dan pilih produk yang ingin ditampilkan di Katalog Toko.",
                                icon = Icons.Rounded.Search,
                                onClick = onOpenCentralCatalog,
                                accentColor = posBrandAccentColor(),
                                enabled = state.isOwner,
                                lockedLabel = if (state.isOwner) null else "Khusus Pemilik",
                                onDisabledClick = { onOwnerOnlyLockedClick("Katalog Pusat Premium") },
                                modifier = Modifier.testTag("t15_lainnya_central_catalog")
                            )
                        }

                        if (onOpenCentralUnpriced != null) {
                            T05ActionListRow(
                                title = "Harga Jual Belum Diatur",
                                subtitle = "Atur harga jual per ml untuk parfum katalog pusat yang telah dipilih.",
                                icon = Icons.Rounded.Edit,
                                onClick = onOpenCentralUnpriced,
                                badgeText = if (state.isOwner && centralUnpricedCount > 0) "$centralUnpricedCount item" else null,
                                accentColor = posWarningInkColor(),
                                enabled = state.isOwner,
                                lockedLabel = if (state.isOwner) null else "Khusus Pemilik",
                                onDisabledClick = { onOwnerOnlyLockedClick("Harga Jual Belum Diatur") },
                                modifier = Modifier.testTag("t15_lainnya_central_unpriced")
                            )
                        }

                        T05ActionListRow(
                            title = "Resep Racikan",
                            subtitle = "Buat dan kelola formula racikan dengan total komposisi maksimal 100%.",
                            icon = Icons.Rounded.Build,
                            onClick = onOpenRecipes,
                            badgeText = if (state.isOwner && !state.isLoading) "$activeRecipesCount aktif" else null,
                            accentColor = posSuccessInkColor(),
                            enabled = state.isOwner,
                            lockedLabel = if (state.isOwner) null else "Khusus Pemilik",
                            onDisabledClick = { onOwnerOnlyLockedClick("Resep Racikan") },
                            modifier = Modifier.testTag("t05_lainnya_recipes")
                        )

                        T05ActionListRow(
                            title = "Batas Takaran Bahan",
                            subtitle = "Atur batas maksimal penggunaan bahan per baris transaksi kasir.",
                            icon = Icons.Rounded.Settings,
                            onClick = onOpenUsageLimits,
                            badgeText = if (state.isOwner && !state.isLoading) "$activeLimitsCount diatur" else null,
                            accentColor = posWarningInkColor(),
                            enabled = state.isOwner,
                            lockedLabel = if (state.isOwner) null else "Khusus Pemilik",
                            onDisabledClick = { onOwnerOnlyLockedClick("Batas Takaran Bahan") },
                            modifier = Modifier.testTag("t05_lainnya_usage_limits")
                        )
                    }
                }

                LainnyaCategory.FRAGRANCE_INTELLIGENCE -> {
                    T05SectionGroup(
                        title = category.title,
                        subtitle = if (state.isOwner) {
                            "Teknologi dan bantuan cerdas untuk eksplorasi serta formulasi aroma."
                        } else {
                            "Kasir dapat menggunakan Asisten Racik Aroma. Essential Oil Intelligence khusus Pemilik Toko (OWNER)."
                        },
                        modifier = Modifier.testTag("t05_lainnya_fragrance_intelligence_group")
                    ) {
                        if (onOpenBlendAssistant != null) {
                            T05ActionListRow(
                                title = "Asisten Racik Aroma",
                                subtitle = "Bantu menyusun kombinasi aroma, menghitung takaran bahan, dan menyimpan rancangan racikan.",
                                icon = Icons.Rounded.Star,
                                onClick = onOpenBlendAssistant,
                                accentColor = posBrandAccentColor(),
                                enabled = true,
                                modifier = Modifier.testTag("t21_lainnya_blend_assistant")
                            )
                        }

                        if (state.isOwner && onToggleEssentialOilModule != null) {
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("t22_lainnya_essential_oil_toggle")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Aktifkan Modul Essential Oil (OWNER)",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        Text(
                                            text = if (isEssentialOilModuleEnabled) {
                                                "Aktif khusus OWNER • terpisah dari POS"
                                            } else {
                                                "Nonaktif • sembunyikan Essential Oil Intelligence"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = isEssentialOilModuleEnabled,
                                        onCheckedChange = onToggleEssentialOilModule,
                                        modifier = Modifier.testTag("t22_lainnya_essential_oil_switch")
                                    )
                                }
                            }
                        }

                        if (state.isOwner && isEssentialOilModuleEnabled && onOpenEssentialOilAssistant != null) {
                            T05ActionListRow(
                                title = "Essential Oil Intelligence",
                                subtitle = "Jelajahi informasi essential oil dan gunakan bantuan cerdas untuk formulasi aroma berbasis essential oil.",
                                icon = Icons.Rounded.Star,
                                onClick = onOpenEssentialOilAssistant,
                                accentColor = posBrandAccentColor(),
                                enabled = true,
                                modifier = Modifier.testTag("t22_lainnya_essential_oil_assistant")
                            )
                        }
                    }
                }

                LainnyaCategory.TRANSACTIONS_SERVICES -> {
                    T05SectionGroup(
                        title = category.title,
                        subtitle = if (state.isOwner) {
                            "Atur diskon dasar, cuci botol gratis, dan sesi kas kasir."
                        } else {
                            "Kasir dapat mengelola Sesi Kas Kasir. Pengaturan tarif & diskon hanya tersedia untuk OWNER."
                        },
                        modifier = Modifier.testTag("t05_lainnya_transactions_group")
                    ) {
                        if (onOpenDiscounts != null) {
                            T05ActionListRow(
                                title = "Diskon Dasar (OWNER)",
                                subtitle = discountsSubtitle
                                    ?: "Atur policy diskon FIXED/PERCENTAGE, periode, dan item sasaran",
                                icon = Icons.Rounded.Settings,
                                onClick = onOpenDiscounts,
                                accentColor = MaterialTheme.colorScheme.primary,
                                enabled = state.isOwner,
                                lockedLabel = if (state.isOwner) null else "Khusus Pemilik",
                                onDisabledClick = { onOwnerOnlyLockedClick("Diskon Dasar (OWNER)") },
                                modifier = Modifier.testTag("t08_lainnya_discounts")
                            )
                        }

                        if (onOpenPromotionsLoyalty != null) {
                            T05ActionListRow(
                                title = "Promosi & Loyalitas (T17)",
                                subtitle = promotionsLoyaltySubtitle
                                    ?: "Aturan promosi otomatis, poin loyalitas, dan program kunjungan BISI",
                                icon = Icons.Rounded.Star,
                                onClick = onOpenPromotionsLoyalty,
                                accentColor = posBrandAccentColor(),
                                enabled = true,
                                modifier = Modifier.testTag("t17_lainnya_promotions_loyalty")
                            )
                        }

                        if (onOpenMethanolWashConfig != null) {
                            T05ActionListRow(
                                title = "Cuci Botol Gratis (T07)",
                                subtitle = methanolWashConfigSubtitle
                                    ?: "Atur aktif/nonaktif & takaran ml metanol per botol (selalu gratis)",
                                icon = Icons.Rounded.Settings,
                                onClick = onOpenMethanolWashConfig,
                                accentColor = posSuccessInkColor(),
                                enabled = state.isOwner,
                                lockedLabel = if (state.isOwner) null else "Khusus Pemilik",
                                onDisabledClick = { onOwnerOnlyLockedClick("Cuci Botol Gratis (T07)") },
                                modifier = Modifier.testTag("t07_lainnya_methanol_wash_config")
                            )
                        }

                        if (onOpenCashSession != null) {
                            T05ActionListRow(
                                title = "Sesi Kas Kasir (T10)",
                                subtitle = cashSessionSubtitle
                                    ?: "Buka kas awal, kas masuk/keluar, ekspektasi tunai, dan tutup shift",
                                icon = Icons.Rounded.DateRange,
                                onClick = onOpenCashSession,
                                accentColor = posBrandAccentColor(),
                                enabled = true,
                                modifier = Modifier.testTag("t10_lainnya_cash_session")
                            )
                        }
                    }
                }

                LainnyaCategory.PURCHASES_INVENTORY -> {
                    T05SectionGroup(
                        title = category.title,
                        subtitle = if (state.isOwner) {
                            "Kelola pembelian, pantau persediaan, dan catat setiap perubahan stok."
                        } else {
                            "Akses Manajemen Stok, nilai modal, dan penyesuaian stok hanya tersedia untuk Pemilik Toko (OWNER)."
                        },
                        modifier = Modifier.testTag("t05_lainnya_inventory_group")
                    ) {
                        T05ActionListRow(
                            title = "Catat Pembelian",
                            subtitle = "Catat pembelian berbagai jenis stok dan simpan nota penerimaan barang.",
                            icon = Icons.Rounded.Add,
                            onClick = { onOpenPurchases?.invoke() },
                            accentColor = posSuccessInkColor(),
                            enabled = state.isOwner && onOpenPurchases != null,
                            lockedLabel = if (state.isOwner) null else "Khusus Pemilik",
                            onDisabledClick = { onOwnerOnlyLockedClick("Catat Pembelian") },
                            modifier = Modifier.testTag("t05_lainnya_purchases")
                        )

                        T05ActionListRow(
                            title = "Saldo & Riwayat Stok",
                            subtitle = "Lihat jumlah stok, batch FIFO, dan riwayat pergerakan stok.",
                            icon = Icons.Rounded.List,
                            onClick = { onOpenStockInventory?.invoke() },
                            accentColor = MaterialTheme.colorScheme.primary,
                            enabled = state.isOwner && onOpenStockInventory != null,
                            emphasized = state.isOwner,
                            lockedLabel = if (state.isOwner) null else "Khusus Pemilik",
                            onDisabledClick = { onOwnerOnlyLockedClick("Saldo & Riwayat Stok") },
                            modifier = Modifier.testTag("t05_lainnya_stock_inventory")
                        )

                        T05ActionListRow(
                            title = "Penyesuaian Stok",
                            subtitle = "Koreksi jumlah stok masuk atau keluar beserta alasannya.",
                            icon = Icons.Rounded.Settings,
                            onClick = { onOpenStockAdjustment?.invoke() },
                            accentColor = posWarningInkColor(),
                            enabled = state.isOwner && onOpenStockAdjustment != null,
                            lockedLabel = if (state.isOwner) null else "Khusus Pemilik",
                            onDisabledClick = { onOwnerOnlyLockedClick("Penyesuaian Stok") },
                            modifier = Modifier.testTag("t05_lainnya_stock_adjustment")
                        )

                        val opnameAllowed = state.isOwner || canPerformStockOpname
                        T05ActionListRow(
                            title = "Stok Opname",
                            subtitle = "Hitung stok fisik dan cocokkan hasilnya dengan catatan sistem.",
                            icon = Icons.Rounded.List,
                            onClick = { onOpenStockOpname?.invoke() },
                            accentColor = posBrandAccentColor(),
                            enabled = opnameAllowed && onOpenStockOpname != null,
                            lockedLabel = if (opnameAllowed) null else "Perlu Izin",
                            onDisabledClick = { onOwnerOnlyLockedClick("Stok Opname") },
                            modifier = Modifier.testTag("t05_lainnya_stock_opname")
                        )

                        val nonSaleAllowed = state.isOwner || canRequestNonSaleOut
                        T05ActionListRow(
                            title = "Pengeluaran Non-Penjualan",
                            subtitle = "Catat stok yang digunakan, rusak, tumpah, hilang, atau dijadikan tester.",
                            icon = Icons.Rounded.Settings,
                            onClick = { onOpenNonSaleStockOut?.invoke() },
                            accentColor = posErrorInkColor(),
                            enabled = nonSaleAllowed && onOpenNonSaleStockOut != null,
                            lockedLabel = if (nonSaleAllowed) null else "Perlu Izin",
                            onDisabledClick = { onOwnerOnlyLockedClick("Pengeluaran Non-Penjualan") },
                            modifier = Modifier.testTag("t05_lainnya_non_sale_out")
                        )
                    }
                }

                LainnyaCategory.REPORTS -> {
                    T05SectionGroup(
                        title = category.title,
                        subtitle = if (state.isOwner) {
                            "Pantau penjualan bersih, HPP FIFO, laba kotor/operasional, dan nilai persediaan."
                        } else {
                            "Laporan keuangan dan valuasi persediaan hanya tersedia untuk Pemilik Toko (OWNER)."
                        },
                        modifier = Modifier.testTag("t05_lainnya_reports_group")
                    ) {
                        T05ActionListRow(
                            title = "Laporan Keuangan & Stok",
                            subtitle = "Penjualan bersih, HPP FIFO, laba kotor/operasional & nilai persediaan",
                            icon = Icons.Rounded.Info,
                            onClick = { onOpenReports?.invoke() },
                            accentColor = MaterialTheme.colorScheme.primary,
                            enabled = state.isOwner && onOpenReports != null,
                            lockedLabel = if (state.isOwner) null else "Khusus Pemilik",
                            onDisabledClick = { onOwnerOnlyLockedClick("Laporan Keuangan & Stok") },
                            modifier = Modifier.testTag("t14_lainnya_reports")
                        )
                    }
                }

                LainnyaCategory.APPEARANCE -> {
                    T05SectionGroup(
                        title = category.title,
                        subtitle = "Pilih tema Light (Elegant Green), Dark (Elegant Green), atau System perangkat.",
                        modifier = Modifier.testTag("t05_lainnya_theme_group")
                    ) {
                        val themeOptions = listOf(
                            Triple(
                                PosThemeMode.LIGHT,
                                "Tema Light" to "Tampilan terang Elegant Green untuk pencahayaan cerah",
                                "t05_theme_light"
                            ),
                            Triple(
                                PosThemeMode.DARK,
                                "Tema Dark" to "Tampilan gelap Elegant Green yang nyaman di ruang redup",
                                "t05_theme_dark"
                            ),
                            Triple(
                                PosThemeMode.SYSTEM,
                                "Tema System" to "Ikuti pengaturan tema Sistem perangkat secara otomatis",
                                "t05_theme_system"
                            )
                        )
                        themeOptions.forEach { (mode, copy, tag) ->
                            val selected = currentThemeMode == mode
                            val canSelect = onSelectThemeMode != null
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 64.dp)
                                    .clickable(enabled = canSelect) {
                                        onSelectThemeMode?.invoke(mode)
                                    }
                                    .testTag(tag),
                                shape = MaterialTheme.shapes.large,
                                color = if (selected) {
                                    posInfoSoftContainerColor()
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) {
                                        posBrandAccentColor()
                                    } else {
                                        MaterialTheme.colorScheme.outline
                                    }
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    RadioButton(
                                        selected = selected,
                                        onClick = if (canSelect) {
                                            { onSelectThemeMode?.invoke(mode) }
                                        } else {
                                            null
                                        }
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = copy.first,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = copy.second,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "${copy.first} aktif",
                                            tint = posBrandAccentColor(),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

private fun themeModeShortLabel(mode: PosThemeMode): String = when (mode) {
    PosThemeMode.LIGHT -> "Light"
    PosThemeMode.DARK -> "Dark"
    PosThemeMode.SYSTEM -> "System"
}
