package com.sumberbarokah.posparfumrefill.presentation.t05

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogSearchItem
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.presentation.t04.LicenseSummaryUi
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.theme.PosThemeMode
import com.sumberbarokah.posparfumrefill.presentation.theme.PosWarning
import com.sumberbarokah.posparfumrefill.presentation.theme.posBrandAccentColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posOutlinedTextFieldColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posPrimaryButtonColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posSuccessInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posWarningInkColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WorkspaceBerandaScreen(
    state: T05UiState,
    licenseSummary: LicenseSummaryUi?,
    isWide: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onResetTypeFilter: () -> Unit,
    onOpenProductDetail: (CatalogSearchItem) -> Unit,
    onOpenCatalogInLainnya: () -> Unit,
    onOpenQuickCreateCatalog: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeCatalogCount = state.catalogItems.count { it.isActive }
    val activeRecipesCount = state.recipes.count { it.isActive }
    val activeLimitsCount = state.usageLimits.count { it.isActive }
    val washPricing = state.servicePricing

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (state.banner != null) {
                T05BannerView(banner = state.banner, onDismiss = onDismissBanner)
            }

            // Prominent top search bar per docs/04-UI-UX-DESIGN.md Section 4.2 & TC-UI-05
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("Cari produk / aroma parfum...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Cari produk atau aroma",
                        tint = posBrandAccentColor()
                    )
                },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onSearchQueryChange("") },
                            modifier = Modifier.testTag("t05_home_search_clear")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Bersihkan pencarian"
                            )
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                colors = posOutlinedTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("t05_home_search_input")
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

            if (state.searchQuery.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Hasil Katalog (${state.catalogItems.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(
                        onClick = onOpenCatalogInLainnya,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("t05_home_open_catalog_filter")
                    ) {
                        Text("Filter Lengkap")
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
                        T05EmptyStateCard(
                            title = "Produk Tidak Ditemukan",
                            subtitle = "Tidak ada item cocok dengan \"${state.searchQuery}\". Pencarian tidak membuat aroma baru secara otomatis.",
                            testTag = "t05_home_search_empty"
                        )
                    }
                    else -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.catalogItems.forEach { item ->
                                CatalogItemCard(
                                    item = item,
                                    selected = state.selectedDetail?.product?.id == item.productId,
                                    onClick = { onOpenProductDetail(item) }
                                )
                            }
                        }
                    }
                }
            } else {
                // Factual operational summary from loaded T05 local data only (no dummy numbers)
                T05SectionGroup(
                    title = "Ringkasan Katalog & Kesiapan Toko",
                    subtitle = "Data nyata dari penyimpanan lokal perangkat."
                ) {
                    if (state.isLoading && state.catalogItems.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    } else if (state.selectedTypeFilter != null) {
                        T05EmptyStateCard(
                            title = "Filter Kategori Aktif",
                            subtitle = "Daftar katalog sedang difilter ke kategori ${productTypeLabel(state.selectedTypeFilter)} (${activeCatalogCount} item aktif cocok). Reset filter untuk melihat ringkasan katalog lengkap.",
                            testTag = "t05_home_filtered_summary",
                            action = {
                                TextButton(
                                    onClick = onResetTypeFilter,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("t05_home_reset_type_filter")
                                ) {
                                    Text("Tampilkan Semua")
                                }
                            }
                        )
                    } else if (activeCatalogCount == 0) {
                        T05EmptyStateCard(
                            title = "Katalog Aktif Masih Kosong",
                            subtitle = if (state.isOwner) {
                                "Tambahkan bibit parfum, botol, atau bahan racikan lokal terlebih dahulu melalui menu Lainnya → Katalog."
                            } else {
                                "Belum ada item katalog aktif yang siap dicari. Hubungi Pemilik Toko untuk menambah katalog."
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
                                        Text("Tambah Item Pertama")
                                    }
                                }
                            } else {
                                null
                            }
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
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    val successInk = posSuccessInkColor()
                                    HomeFactualMetric(
                                        label = "Katalog Aktif",
                                        value = "$activeCatalogCount item",
                                        highlightColor = MaterialTheme.colorScheme.onSurface
                                    )
                                    HomeFactualMetric(
                                        label = "Resep Aktif",
                                        value = "$activeRecipesCount resep",
                                        highlightColor = successInk
                                    )
                                    if (state.isOwner) {
                                        HomeFactualMetric(
                                            label = "Batas Bahan",
                                            value = "$activeLimitsCount aktif",
                                            highlightColor = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    HomeFactualMetric(
                                        label = "Cuci Metanol",
                                        value = when {
                                            washPricing == null -> "Belum diatur"
                                            washPricing.isActive -> "Aktif (${washPricing.methanolMlPerBottle.value} ml)"
                                            else -> "Nonaktif"
                                        },
                                        highlightColor = if (washPricing?.isActive == true) successInk else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                T05SubtleDivider()

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (state.isOwner) {
                                            "Kelola katalog, resep, batas bahan, dan tema di menu Lainnya."
                                        } else {
                                            "Buka Katalog untuk melihat harga jual dan simulasi takaran refill."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    TextButton(
                                        onClick = onOpenCatalogInLainnya,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("t05_home_shortcut_catalog")
                                    ) {
                                        Text("Buka Katalog")
                                    }
                                }
                            }
                        }
                    }
                }

                // Honest status note for upcoming modules disabled on bottom navigation
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = "Informasi status modul",
                            tint = posBrandAccentColor(),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Menu Transaksi, Riwayat, dan Pelanggan dinonaktifkan hingga modul terkait tersedia. Pencarian katalog, simulasi takaran, dan pengelolaan toko aktif sesuai izin role.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun HomeFactualMetric(
    label: String,
    value: String,
    highlightColor: androidx.compose.ui.graphics.Color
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
    onOpenPurchases: (() -> Unit)? = null,
    onOpenStockInventory: (() -> Unit)? = null,
    onOpenQrActivation: (() -> Unit)?,
    onOpenStoreProfile: (() -> Unit)?,
    onRequestLogout: () -> Unit,
    onOwnerOnlyLockedClick: (String) -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isCatalogUnfiltered = state.searchQuery.isBlank() && state.selectedTypeFilter == null
    val activeCatalogCount = state.catalogItems.count { it.isActive }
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

            // All operational & OWNER-only items remain visible to both OWNER and KASIR;
            // OWNER-only items render disabled with "Khusus Pemilik" & lock icon on KASIR.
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
                    subtitle = "Cari parfum, notes, alias, harga jual, dan simulasi takaran refill",
                    icon = Icons.Rounded.ShoppingCart,
                    onClick = onOpenCatalog,
                    badgeText = if (!state.isLoading && isCatalogUnfiltered) "$activeCatalogCount aktif" else null,
                    emphasized = true,
                    modifier = Modifier.testTag("t05_lainnya_catalog")
                )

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

                        T05SubtleDivider()
                        T05AccountMenuRow(
                            title = "Pengguna & Hak Akses",
                            subtitle = "Kelola akun kasir, status aktif, reset PIN, dan izin individual",
                            icon = Icons.Rounded.Person,
                            onClick = { onOpenUsers?.invoke() },
                            enabled = state.isOwner && onOpenUsers != null,
                            lockedLabel = if (state.isOwner) null else "Khusus Pemilik",
                            onDisabledClick = { onOwnerOnlyLockedClick("Pengguna & Hak Akses") },
                            modifier = Modifier.testTag("t05_lainnya_users")
                        )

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
