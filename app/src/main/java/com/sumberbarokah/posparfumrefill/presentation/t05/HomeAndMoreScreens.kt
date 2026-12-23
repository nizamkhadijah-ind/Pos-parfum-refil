package com.sumberbarokah.posparfumrefill.presentation.t05

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.domain.catalog.AromaSalesPerformance
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogSearchItem
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogSortOption
import com.sumberbarokah.posparfumrefill.domain.catalog.ProductType
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.presentation.t04.LicenseSummaryUi
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.t06.T06InventoryUiState
import com.sumberbarokah.posparfumrefill.presentation.theme.PosThemeMode
import com.sumberbarokah.posparfumrefill.presentation.theme.PosWarning
import com.sumberbarokah.posparfumrefill.presentation.theme.posBrandAccentColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posPrimaryButtonColors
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WorkspaceBerandaScreen(
    state: T05UiState,
    licenseSummary: LicenseSummaryUi?,
    isWide: Boolean,
    t06State: T06InventoryUiState? = null,
    onSearchQueryChange: (String) -> Unit,
    onSelectTypeFilter: (ProductType?) -> Unit,
    onToggleUnpricedOnly: (Boolean) -> Unit,
    onSelectGenderFilter: (String?) -> Unit,
    onSelectFamilyFilter: (String?) -> Unit,
    onToggleIncludeInactive: (Boolean) -> Unit,
    onSetSortOption: (CatalogSortOption) -> Unit,
    onApplyCatalogFilters: (
        productType: ProductType?,
        unpricedOnly: Boolean,
        gender: String?,
        family: String?,
        includeInactive: Boolean,
        sortOption: CatalogSortOption
    ) -> Unit,
    onResetAllFilters: () -> Unit,
    onOpenProductDetail: (CatalogSearchItem) -> Unit,
    onOpenCatalogInLainnya: () -> Unit,
    onOpenUnpricedCatalog: () -> Unit,
    onOpenQuickCreateCatalog: () -> Unit,
    onOpenRecipes: (() -> Unit)? = null,
    onOpenPurchases: (() -> Unit)? = null,
    onOpenStockInventory: (() -> Unit)? = null,
    onOpenReports: (() -> Unit)? = null,
    onOpenCart: (() -> Unit)? = null,
    onOpenCashSession: (() -> Unit)? = null,
    cashSessionSubtitle: String? = null,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showFilterSheet by remember { mutableStateOf(false) }
    val activeRecipesCount = state.recipes.count { it.isActive }
    val salesSummary = state.dashboardSalesSummary
    val activeCatalogCount = if (state.allActiveCatalogCount > 0 || state.hasActiveCatalogFilter) {
        state.allActiveCatalogCount
    } else {
        state.catalogItems.count { it.isActive }
    }
    val unpricedCount = state.unpricedActiveCatalogCount
    val balancesByItemId = if (state.isOwner && t06State != null) {
        t06State.balances.associateBy { it.item.id }
    } else {
        emptyMap()
    }
    val isSearchOrFilterActive = state.searchQuery.isNotBlank() || state.hasActiveCatalogFilter

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("t05_home_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = if (isWide) 880.dp else 600.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (state.banner != null) {
                T05BannerView(banner = state.banner, onDismiss = onDismissBanner)
            }

            // Kolom pencarian & tombol Filter dalam satu baris (terintegrasi dengan Katalog Toko)
            UnifiedSearchFilterRow(
                searchQuery = state.searchQuery,
                onSearchQueryChange = onSearchQueryChange,
                activeFilterCount = state.activeCatalogFilterCount,
                onOpenFilterSheet = { showFilterSheet = true },
                searchInputTag = "t05_home_search_input",
                searchClearTag = "t05_home_search_clear",
                filterButtonTag = "t05_home_filter_button",
                placeholder = "Cari parfum, brand, notes, musim…"
            )

            ActiveCatalogFilterChipsRow(
                state = state,
                onClearType = { onSelectTypeFilter(null) },
                onClearUnpriced = { onToggleUnpricedOnly(false) },
                onClearGender = { onSelectGenderFilter(null) },
                onClearFamily = { onSelectFamilyFilter(null) },
                onClearIncludeInactive = { onToggleIncludeInactive(false) },
                onClearSort = { onSetSortOption(CatalogSortOption.DEFAULT) },
                onResetAllFilters = onResetAllFilters
            )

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

            if (isSearchOrFilterActive) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Hasil Katalog Toko (${state.catalogItems.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.testTag("t05_home_search_result_count")
                    )
                    TextButton(
                        onClick = onOpenCatalogInLainnya,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("t05_home_open_catalog_filter")
                    ) {
                        Text("Buka Katalog")
                    }
                }

                when {
                    state.isLoading && state.catalogItems.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                    state.catalogItems.isEmpty() -> {
                        val emptySubtitle = when {
                            state.searchQuery.isNotBlank() && state.hasActiveCatalogFilter ->
                                "Tidak ada item cocok dengan \"${state.searchQuery}\" dan kombinasi filter aktif. Pencarian tidak membuat aroma baru secara otomatis."
                            state.searchQuery.isNotBlank() ->
                                "Tidak ada item cocok dengan \"${state.searchQuery}\". Pencarian tidak membuat aroma baru secara otomatis."
                            else ->
                                "Tidak ada item yang memenuhi kombinasi filter aktif. Reset filter untuk melihat katalog toko."
                        }
                        T05EmptyStateCard(
                            title = "Parfum Tidak Ditemukan",
                            subtitle = emptySubtitle,
                            testTag = "t05_home_search_empty",
                            action = if (state.hasActiveCatalogFilter) {
                                {
                                    TextButton(
                                        onClick = onResetAllFilters,
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("Reset Filter")
                                    }
                                }
                            } else {
                                null
                            }
                        )
                    }
                    else -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.catalogItems.forEach { item ->
                                CatalogItemCard(
                                    item = item,
                                    selected = state.selectedDetail?.product?.id == item.productId,
                                    inventoryBalance = item.linkedInventoryItemId?.let { balancesByItemId[it] },
                                    onClick = { onOpenProductDetail(item) }
                                )
                            }
                        }
                    }
                }
            } else {
                // 1. Ringkasan Penjualan (sama struktur untuk semua pengguna, data nyata dari DB)
                T05SectionGroup(
                    title = "Ringkasan Penjualan",
                    subtitle = "Data aktual transaksi selesai dari penyimpanan lokal toko.",
                    modifier = Modifier.testTag("t05_home_sales_section")
                ) {
                    when {
                        state.dashboardSalesError != null -> {
                            T05EmptyStateCard(
                                title = "Ringkasan Penjualan Belum Dapat Dimuat",
                                subtitle = state.dashboardSalesError,
                                testTag = "t05_home_sales_error"
                            )
                        }
                        state.isLoading && salesSummary == null -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                        else -> {
                            val todayTotal = salesSummary?.todaySalesTotalIdr ?: 0L
                            val monthTotal = salesSummary?.monthSalesTotalIdr ?: 0L
                            val todayTx = salesSummary?.todayTransactionCount ?: 0
                            val monthTx = salesSummary?.monthTransactionCount ?: 0

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                DashboardMetricCard(
                                    label = "Hari Ini",
                                    value = if (todayTx > 0) formatRupiahId(Rupiah(todayTotal)) else "Belum ada",
                                    supporting = if (todayTx > 0) "$todayTx transaksi" else "0 transaksi",
                                    highlightColor = if (todayTx > 0) posSuccessInkColor() else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("t05_home_today_sales_card")
                                )
                                DashboardMetricCard(
                                    label = "Bulan Ini",
                                    value = if (monthTx > 0) formatRupiahId(Rupiah(monthTotal)) else "Belum ada",
                                    supporting = if (monthTx > 0) "$monthTx transaksi" else "0 transaksi",
                                    highlightColor = if (monthTx > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("t05_home_month_sales_card")
                                )
                            }

                            if (salesSummary == null || !salesSummary.hasSalesThisMonth) {
                                T05EmptyStateCard(
                                    title = "Belum Ada Transaksi Penjualan",
                                    subtitle = "Ringkasan omzet, aroma paling laris, aroma paling sedikit terjual, dan transaksi terakhir akan muncul otomatis setelah transaksi selesai tercatat.",
                                    testTag = "t05_home_sales_empty"
                                )
                            } else {
                                // Performa aroma nyata dari transaksi bulan ini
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
                        }
                    }
                }

                // 2. Kesiapan Katalog, Harga & Stok (data nyata yang memang sudah tersedia)
                T05SectionGroup(
                    title = "Operasional Katalog & Harga",
                    subtitle = "Informasi nyata dari katalog lokal dan inventori perangkat."
                ) {
                    if (state.isLoading && activeCatalogCount == 0 && state.catalogItems.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    } else if (activeCatalogCount == 0 && state.selectedTypeFilter == null) {
                        T05EmptyStateCard(
                            title = "Katalog Aktif Masih Kosong",
                            subtitle = if (state.isOwner) {
                                "Tambahkan parfum, bibit, botol, atau bahan racikan lokal untuk mulai mengelola harga dan stok toko."
                            } else {
                                "Belum ada item katalog aktif. Hubungi Pemilik Toko untuk menambahkan katalog."
                            },
                            testTag = "t05_home_empty_catalog",
                            action = if (state.isOwner) {
                                {
                                    Button(
                                        onClick = onOpenQuickCreateCatalog,
                                        colors = posPrimaryButtonColors(),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("t05_home_quick_add_catalog")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Tambah Parfum / Item")
                                    }
                                }
                            } else null
                        )
                    } else {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    val successInk = posSuccessInkColor()
                                    val warningInk = posWarningInkColor()
                                    HomeFactualMetric(
                                        label = "Katalog Aktif",
                                        value = "$activeCatalogCount item",
                                        highlightColor = MaterialTheme.colorScheme.onSurface
                                    )
                                    HomeFactualMetric(
                                        label = "Harga Belum Diatur",
                                        value = "$unpricedCount item",
                                        highlightColor = if (unpricedCount > 0) warningInk else successInk
                                    )
                                    HomeFactualMetric(
                                        label = "Resep Aktif",
                                        value = "$activeRecipesCount resep",
                                        highlightColor = successInk
                                    )
                                }

                                if (unpricedCount > 0) {
                                    T05SubtleDivider()
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (state.isOwner) {
                                                "$unpricedCount item belum memiliki harga jual per ml/pcs."
                                            } else {
                                                "$unpricedCount item belum memiliki harga jual dari Pemilik Toko."
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = posWarningInkColor(),
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(
                                            onClick = onOpenUnpricedCatalog,
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("t05_home_open_unpriced_button")
                                        ) {
                                            Text("Lihat Item")
                                        }
                                    }
                                }

                                // Stok nyata hanya ditampilkan untuk OWNER ketika data modul T06 tersedia
                                if (state.isOwner && t06State != null) {
                                    val balances = t06State.balances.filter { it.item.isActive }
                                    val outOfStockCount = balances.count { it.totalRemainingQuantity <= 0 }
                                    val withStockCount = balances.count { it.totalRemainingQuantity > 0 }
                                    T05SubtleDivider()
                                    if (balances.isEmpty() || t06State.purchases.isEmpty() && balances.all { it.totalBatchCount == 0 }) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Stok fisik belum tercatat. Catat penerimaan melalui Pembelian & Stok.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (onOpenPurchases != null) {
                                                TextButton(
                                                    onClick = onOpenPurchases,
                                                    modifier = Modifier
                                                        .heightIn(min = 48.dp)
                                                        .testTag("t05_home_open_purchase_empty")
                                                ) {
                                                    Text("Pembelian")
                                                }
                                            }
                                        }
                                    } else {
                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            HomeFactualMetric(
                                                label = "Item Berstok",
                                                value = "$withStockCount item",
                                                highlightColor = posSuccessInkColor()
                                            )
                                            HomeFactualMetric(
                                                label = "Stok Kosong (0)",
                                                value = "$outOfStockCount item",
                                                highlightColor = if (outOfStockCount > 0) posWarningInkColor() else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (state.selectedTypeFilter != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Filter katalog aktif: ${productTypeLabel(state.selectedTypeFilter)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TextButton(
                                    onClick = onResetAllFilters,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("t05_home_reset_type_filter")
                                ) {
                                    Text("Reset Filter")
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

                        if (state.isOwner && (onOpenPurchases != null || onOpenStockInventory != null || onOpenRecipes != null || onOpenReports != null)) {
                            if (onOpenPurchases != null || onOpenStockInventory != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (onOpenPurchases != null) {
                                        QuickShortcutTile(
                                            title = "Pembelian",
                                            subtitle = "Stok & pemasok",
                                            icon = Icons.Rounded.Add,
                                            enabled = true,
                                            onClick = onOpenPurchases,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("t05_home_shortcut_purchases")
                                        )
                                    }
                                    if (onOpenStockInventory != null) {
                                        QuickShortcutTile(
                                            title = "Stok & Batch",
                                            subtitle = "Saldo & koreksi",
                                            icon = Icons.Rounded.Settings,
                                            enabled = true,
                                            onClick = onOpenStockInventory,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("t05_home_shortcut_stock")
                                        )
                                    }
                                }
                            }
                            if (onOpenRecipes != null || onOpenReports != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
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

            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showFilterSheet) {
        CatalogFilterBottomSheet(
            state = state,
            onApplyFilters = onApplyCatalogFilters,
            onResetAllFilters = onResetAllFilters,
            onDismiss = { showFilterSheet = false }
        )
    }
}

@Composable
private fun DashboardMetricCard(
    label: String,
    value: String,
    supporting: String,
    highlightColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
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
            Text(
                text = supporting,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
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
    onSelectThemeMode: ((PosThemeMode) -> Unit)?,
    onOpenCatalog: () -> Unit,
    onOpenRecipes: () -> Unit,
    onOpenUsageLimits: () -> Unit,
    onOpenServicePricing: () -> Unit,
    onOpenLicenseStatus: () -> Unit,
    onOpenUsers: (() -> Unit)? = null,
    activeCashierCount: Int? = null,
    totalCashierCount: Int? = null,
    onOpenPurchases: (() -> Unit)? = null,
    onOpenStockInventory: (() -> Unit)? = null,
    onOpenReports: (() -> Unit)? = null,
    onOpenMethanolWashConfig: (() -> Unit)? = null,
    methanolWashConfigSubtitle: String? = null,
    onOpenDiscounts: (() -> Unit)? = null,
    discountsSubtitle: String? = null,
    onOpenCashSession: (() -> Unit)? = null,
    cashSessionSubtitle: String? = null,
    onOpenBackupRestore: (() -> Unit)? = null,
    backupRestoreSubtitle: String? = null,
    onOpenCentralCatalog: (() -> Unit)? = null,
    onOpenCentralUnpriced: (() -> Unit)? = null,
    centralUnpricedCount: Int = 0,
    onOpenQrActivation: (() -> Unit)?,
    onOpenStoreProfile: (() -> Unit)?,
    onRequestLogout: () -> Unit,
    onOwnerOnlyLockedClick: (String) -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isCatalogUnfiltered = state.searchQuery.isBlank() && state.selectedTypeFilter == null
    val activeCatalogCount = if (state.allActiveCatalogCount > 0) state.allActiveCatalogCount else state.catalogItems.count { it.isActive }
    val activeRecipesCount = state.recipes.count { it.isActive }
    val activeLimitsCount = state.usageLimits.count { it.isActive }
    val washPricing = state.servicePricing
    val washSubtitle = if (washPricing != null) {
        val statusText = if (washPricing.isActive) "Aktif" else "Nonaktif"
        "${washPricing.methanolMlPerBottle.value} ml/botol • ${formatRupiahId(washPricing.sellPricePerUnit)}/botol ($statusText)"
    } else {
        "Atur takaran tetap metanol & harga cuci botol"
    }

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

            if (state.isOwner) {
                val cashierBadge = when {
                    totalCashierCount != null && totalCashierCount > 0 ->
                        "${activeCashierCount ?: 0}/$totalCashierCount aktif"
                    else -> "Kelola Kasir"
                }
                T05SectionGroup(
                    title = "Karyawan & Hak Akses",
                    subtitle = "Tambah kasir dengan PIN individual, ubah nama, reset PIN, status aktif, dan izin khusus.",
                    modifier = Modifier.testTag("t05_lainnya_users_group")
                ) {
                    T05ActionListRow(
                        title = "Pengguna & Hak Akses",
                        subtitle = "Kelola akun kasir, status aktif, reset PIN, dan izin individual",
                        icon = Icons.Rounded.Person,
                        onClick = { onOpenUsers?.invoke() },
                        badgeText = cashierBadge,
                        accentColor = posBrandAccentColor(),
                        enabled = onOpenUsers != null,
                        emphasized = true,
                        modifier = Modifier.testTag("t05_lainnya_users")
                    )
                }
            }

            T05SectionGroup(
                title = "Pengelolaan Katalog & Racikan",
                subtitle = if (state.isOwner) {
                    "Akses penuh pemilik untuk katalog, harga jual, resep, batas bahan, dan layanan cuci botol."
                } else {
                    "Kasir dapat membuka Katalog & simulasi takaran. Pengaturan bertanda Khusus Pemilik hanya untuk OWNER."
                },
                modifier = Modifier.testTag("t05_lainnya_ops_group")
            ) {
                T05ActionListRow(
                    title = "Katalog & Harga Jual",
                    subtitle = "Cari parfum, brand, gender, notes, harga jual, dan simulasi takaran refill",
                    icon = Icons.Rounded.ShoppingCart,
                    onClick = onOpenCatalog,
                    badgeText = if (!state.isLoading && isCatalogUnfiltered) "$activeCatalogCount aktif" else null,
                    emphasized = true,
                    modifier = Modifier.testTag("t05_lainnya_catalog")
                )

                if (onOpenCentralCatalog != null) {
                    T05ActionListRow(
                        title = "Katalog Pusat Premium",
                        subtitle = "Jelajahi katalog parfum tertanam offline (read-only) & aktifkan pilihan toko",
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
                        title = "Harga Belum Diatur",
                        subtitle = "Atur harga jual per ml satuan atau massal untuk parfum katalog pusat aktif",
                        icon = Icons.Rounded.Edit,
                        onClick = onOpenCentralUnpriced,
                        badgeText = if (state.isOwner && centralUnpricedCount > 0) "$centralUnpricedCount item" else null,
                        accentColor = posWarningInkColor(),
                        enabled = state.isOwner,
                        lockedLabel = if (state.isOwner) null else "Khusus Pemilik",
                        onDisabledClick = { onOwnerOnlyLockedClick("Harga Belum Diatur") },
                        modifier = Modifier.testTag("t15_lainnya_central_unpriced")
                    )
                }

                T05ActionListRow(
                    title = "Resep Racikan",
                    subtitle = "Susun formula persentase bahan (total 100%) dan versi resep",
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
                    title = "Batas Pemakaian Bahan Kasir",
                    subtitle = "Tetapkan batas maksimal ml bahan per baris transaksi",
                    icon = Icons.Rounded.Settings,
                    onClick = onOpenUsageLimits,
                    badgeText = if (state.isOwner && !state.isLoading) "$activeLimitsCount diatur" else null,
                    accentColor = posWarningInkColor(),
                    enabled = state.isOwner,
                    lockedLabel = if (state.isOwner) null else "Khusus Pemilik",
                    onDisabledClick = { onOwnerOnlyLockedClick("Batas Pemakaian Bahan") },
                    modifier = Modifier.testTag("t05_lainnya_usage_limits")
                )

                T05ActionListRow(
                    title = "Layanan Cuci Botol Metanol",
                    subtitle = washSubtitle,
                    icon = Icons.Rounded.Build,
                    onClick = onOpenServicePricing,
                    accentColor = MaterialTheme.colorScheme.primary,
                    enabled = state.isOwner,
                    lockedLabel = if (state.isOwner) null else "Khusus Pemilik",
                    onDisabledClick = { onOwnerOnlyLockedClick("Layanan Cuci Metanol") },
                    modifier = Modifier.testTag("t05_lainnya_service_pricing")
                )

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

            T05SectionGroup(
                title = "Pembelian & Persediaan",
                subtitle = if (state.isOwner) {
                    "Catat nota pembelian multi-item, koreksi append-only, pantau batch FIFO, dan penyesuaian stok."
                } else {
                    "Akses pembelian, nilai modal, dan penyesuaian stok hanya tersedia untuk Pemilik Toko (OWNER)."
                },
                modifier = Modifier.testTag("t05_lainnya_inventory_group")
            ) {
                T05ActionListRow(
                    title = "Pembelian & Penerimaan Stok",
                    subtitle = "Catat nota masuk multi-item, alokasi biaya tambahan, dan koreksi append-only",
                    icon = Icons.Rounded.ShoppingCart,
                    onClick = { onOpenPurchases?.invoke() },
                    accentColor = posSuccessInkColor(),
                    enabled = state.isOwner && onOpenPurchases != null,
                    lockedLabel = if (state.isOwner) null else "Khusus Pemilik",
                    onDisabledClick = { onOwnerOnlyLockedClick("Pembelian & Penerimaan Stok") },
                    modifier = Modifier.testTag("t05_lainnya_purchases")
                )

                T05ActionListRow(
                    title = "Stok, Batch & Penyesuaian",
                    subtitle = "Saldo batch FIFO, riwayat ledger, penyesuaian masuk bermodal & keluar FIFO",
                    icon = Icons.Rounded.Settings,
                    onClick = { onOpenStockInventory?.invoke() },
                    accentColor = posWarningInkColor(),
                    enabled = state.isOwner && onOpenStockInventory != null,
                    lockedLabel = if (state.isOwner) null else "Khusus Pemilik",
                    onDisabledClick = { onOwnerOnlyLockedClick("Stok & Penyesuaian") },
                    modifier = Modifier.testTag("t05_lainnya_stock_inventory")
                )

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

            if (onSelectThemeMode != null) {
                T05SectionGroup(
                    title = "Tampilan Aplikasi",
                    subtitle = "Pilih tema Terang (Imperial Jade), Gelap (Classic Jade), atau ikuti Sistem perangkat.",
                    modifier = Modifier.testTag("t05_lainnya_theme_group")
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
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
                            Text(
                                text = "Tema Warna Aplikasi",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            T05ThemeSelectorRow(
                                currentThemeMode = currentThemeMode,
                                onSelectThemeMode = onSelectThemeMode
                            )
                        }
                    }
                }
            }

            T05SectionGroup(
                title = "Akun, Lisensi & Toko",
                modifier = Modifier.testTag("t05_lainnya_account_group")
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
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
                            title = "Status Lisensi & Hak Akses",
                            subtitle = "Paket aktif, sisa masa berlaku, dan diagnostik perangkat",
                            icon = Icons.Rounded.Info,
                            onClick = onOpenLicenseStatus,
                            trailingChip = {
                                T05StatusChip(
                                    text = licenseSummaryChipText(licenseSummary),
                                    severity = licenseSummarySeverity(licenseSummary)
                                )
                            },
                            modifier = Modifier.testTag("t05_exit_workspace_button")
                        )

                        if (!state.isOwner) {
                            T05SubtleDivider()
                            T05AccountMenuRow(
                                title = "Pengguna & Hak Akses",
                                subtitle = "Kelola akun kasir, status aktif, reset PIN, dan izin individual",
                                icon = Icons.Rounded.Person,
                                onClick = { onOwnerOnlyLockedClick("Pengguna & Hak Akses") },
                                enabled = false,
                                lockedLabel = "Khusus Pemilik",
                                onDisabledClick = { onOwnerOnlyLockedClick("Pengguna & Hak Akses") },
                                modifier = Modifier.testTag("t05_lainnya_users")
                            )
                        }

                        T05SubtleDivider()
                        T05AccountMenuRow(
                            title = "Aktivasi / Perpanjang QR",
                            subtitle = "Buat permintaan QR atau revalidasi status lisensi",
                            icon = Icons.Rounded.Refresh,
                            onClick = { onOpenQrActivation?.invoke() },
                            enabled = state.isOwner && onOpenQrActivation != null,
                            lockedLabel = if (state.isOwner) null else "Khusus Pemilik",
                            onDisabledClick = { onOwnerOnlyLockedClick("Aktivasi / Perpanjang QR") },
                            modifier = Modifier.testTag("t05_account_qr_button")
                        )

                        T05SubtleDivider()
                        T05AccountMenuRow(
                            title = "Edit Profil Toko & Struk",
                            subtitle = "Alamat toko, nama tampilan struk, dan nomor kontak",
                            icon = Icons.Rounded.Edit,
                            onClick = { onOpenStoreProfile?.invoke() },
                            enabled = state.isOwner && onOpenStoreProfile != null,
                            lockedLabel = if (state.isOwner) null else "Khusus Pemilik",
                            onDisabledClick = { onOwnerOnlyLockedClick("Edit Profil Toko & Struk") },
                            modifier = Modifier.testTag("t05_account_profile_button")
                        )

                        T05SubtleDivider()
                        T05AccountMenuRow(
                            title = "Backup & Restore Data",
                            subtitle = backupRestoreSubtitle
                                ?: "Backup terenkripsi otomatis/manual, ekspor file, dan pemulihan aman",
                            icon = Icons.Rounded.Lock,
                            onClick = { onOpenBackupRestore?.invoke() },
                            enabled = state.isOwner && onOpenBackupRestore != null,
                            lockedLabel = if (state.isOwner) null else "Khusus Pemilik",
                            onDisabledClick = { onOwnerOnlyLockedClick("Backup & Restore Data") },
                            modifier = Modifier.testTag("t13_lainnya_backup_restore")
                        )

                        T05SubtleDivider()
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
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
