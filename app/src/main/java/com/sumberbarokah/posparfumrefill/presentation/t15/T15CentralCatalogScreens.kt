package com.sumberbarokah.posparfumrefill.presentation.t15

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogAccessState
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogDisplayItem
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.UnpricedCentralCatalogItem
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.t05.T05StatusChip
import com.sumberbarokah.posparfumrefill.presentation.t05.T05SubtleDivider
import com.sumberbarokah.posparfumrefill.presentation.t05.UnifiedSearchFilterRow
import com.sumberbarokah.posparfumrefill.presentation.theme.posElevatedSurfaceColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipBorder
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posPrimaryButtonColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posSuccessInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posWarningInkColor

/**
 * Layar Katalog Pusat Tertanam Premium (T15) — read-only untuk isi parfum.
 * Kode PMTX dan UUID tidak pernah ditampilkan di antarmuka pengguna.
 */
@Composable
fun T15CentralCatalogScreen(
    state: T15UiState,
    isWide: Boolean,
    onRefresh: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectStatusFilter: (Boolean?) -> Unit,
    onSelectGender: (String?) -> Unit,
    onSelectFamily: (String?) -> Unit,
    onSelectSeason: (String?) -> Unit,
    onSelectTime: (String?) -> Unit,
    onResetFilters: () -> Unit,
    onLoadNextPage: () -> Unit,
    onOpenDetail: (CentralCatalogDisplayItem) -> Unit,
    onCloseDetail: () -> Unit,
    onToggleSelection: (CentralCatalogDisplayItem, Boolean) -> Unit,
    onOpenUnpricedScreen: () -> Unit,
    onOpenQrActivation: (() -> Unit)?,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier,
    onApplyFilters: ((Boolean?, String?, String?, String?, String?) -> Unit)? = null
) {
    var showFilterSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        onRefresh()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("t15_central_catalog_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = if (isWide) 920.dp else 640.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            state.banner?.let { banner ->
                T15BannerCard(banner = banner, onDismiss = onDismissBanner)
            }

            when (val access = state.accessState) {
                null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
                is CentralCatalogAccessState.LockedNoEntitlement -> {
                    T15LockedStateCard(
                        title = "Katalog Pusat Terkunci",
                        message = access.message,
                        actionLabel = if (onOpenQrActivation != null) "Aktivasi / Perpanjang QR" else null,
                        onAction = onOpenQrActivation,
                        testTag = "t15_locked_entitlement_card"
                    )
                }
                is CentralCatalogAccessState.LockedTrustUnavailable -> {
                    T15LockedStateCard(
                        title = "Katalog Pusat Belum Tersedia",
                        message = access.message,
                        actionLabel = "Muat Ulang Status",
                        onAction = onRefresh,
                        testTag = "t15_locked_trust_card"
                    )
                }
                is CentralCatalogAccessState.NotProvisioned -> {
                    T15LockedStateCard(
                        title = "Verifikasi Lisensi Diperlukan",
                        message = access.message,
                        actionLabel = if (onOpenQrActivation != null) "Aktivasi / Verifikasi QR" else null,
                        onAction = onOpenQrActivation,
                        testTag = "t15_not_provisioned_card"
                    )
                }
                is CentralCatalogAccessState.CorruptAsset -> {
                    T15LockedStateCard(
                        title = "Integritas Katalog Gagal Diverifikasi",
                        message = access.message,
                        actionLabel = "Coba Lagi",
                        onAction = onRefresh,
                        testTag = "t15_corrupt_asset_card"
                    )
                }
                is CentralCatalogAccessState.Unlocked -> {
                    // Header metadata + simulation badge (from debug bridge only, never hardcoded in main)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Katalog Pusat Tertanam (${access.recordCount} parfum)",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Versi ${access.catalogVersion} • Offline & read-only",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (state.unpricedItems.isNotEmpty()) {
                                    OutlinedButton(
                                        onClick = onOpenUnpricedScreen,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("t15_open_unpriced_chip")
                                    ) {
                                        Text("${state.unpricedItems.size} Belum Berharga")
                                    }
                                }
                            }
                            if (access.isSimulationBadgeVisible && !access.simulationBadgeText.isNullOrBlank()) {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = posWarningInkColor().copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = access.simulationBadgeText,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = posWarningInkColor(),
                                        modifier = Modifier
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                            .testTag("t15_simulation_badge")
                                    )
                                }
                            }
                        }
                    }

                    // Kolom pencarian berpasangan dengan tombol Filter (kriteria filter dibuka melalui modal sheet)
                    UnifiedSearchFilterRow(
                        searchQuery = state.searchQuery,
                        onSearchQueryChange = onSearchQueryChange,
                        activeFilterCount = state.activeFilterCount,
                        onOpenFilterSheet = { showFilterSheet = true },
                        searchInputTag = "t15_search_input",
                        searchClearTag = "t15_clear_search",
                        filterButtonTag = "t15_filter_button",
                        placeholder = "Cari nama, brand, karakter, notes, musim, waktu…"
                    )

                    // Counter row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Menampilkan ${state.items.size} dari ${state.totalMatching} hasil",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (state.isLoading) {
                            CircularProgressIndicator(modifier = Modifier.height(18.dp).width(18.dp), strokeWidth = 2.dp)
                        }
                    }

                    // Perfume list
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .testTag("t15_catalog_list"),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(bottom = 12.dp)
                    ) {
                        if (state.items.isEmpty() && !state.isLoading) {
                            item {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = MaterialTheme.shapes.large,
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "Tidak ada parfum yang cocok",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Ubah kata kunci pencarian atau reset filter untuk melihat seluruh katalog pusat.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                        items(state.items, key = { it.uuidInternal }) { item ->
                            CentralCatalogRowCard(
                                item = item,
                                isMutating = state.isMutating,
                                onClick = { onOpenDetail(item) },
                                onToggle = { checked -> onToggleSelection(item, checked) }
                            )
                        }
                        if (state.hasNextPage) {
                            item {
                                OutlinedButton(
                                    onClick = onLoadNextPage,
                                    enabled = !state.isLoading,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("t15_load_more_button")
                                ) {
                                    Text("Muat Lebih Banyak")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    state.selectedDetailItem?.let { detail ->
        CentralCatalogDetailDialog(
            item = detail,
            isMutating = state.isMutating,
            onDismiss = onCloseDetail,
            onToggle = { checked -> onToggleSelection(detail, checked) }
        )
    }

    if (showFilterSheet && state.accessState is CentralCatalogAccessState.Unlocked) {
        CentralCatalogFilterBottomSheet(
            state = state,
            onApply = { status, gender, family, season, time ->
                if (onApplyFilters != null) {
                    onApplyFilters(status, gender, family, season, time)
                } else {
                    if (status != state.selectedStatusFilter) onSelectStatusFilter(status)
                    if (gender != state.selectedGender) onSelectGender(gender)
                    if (family != state.selectedFamily) onSelectFamily(family)
                    if (season != state.selectedSeason) onSelectSeason(season)
                    if (time != state.selectedTime) onSelectTime(time)
                }
            },
            onReset = {
                if (onApplyFilters != null) {
                    onApplyFilters(null, null, null, null, null)
                } else {
                    onResetFilters()
                }
            },
            onDismiss = { showFilterSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CentralCatalogFilterBottomSheet(
    state: T15UiState,
    onApply: (
        selectedStatusFilter: Boolean?,
        selectedGender: String?,
        selectedFamily: String?,
        selectedSeason: String?,
        selectedTime: String?
    ) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var draftStatus by remember { mutableStateOf(state.selectedStatusFilter) }
    var draftGender by remember { mutableStateOf(state.selectedGender) }
    var draftFamily by remember { mutableStateOf(state.selectedFamily) }
    var draftSeason by remember { mutableStateOf(state.selectedSeason) }
    var draftTime by remember { mutableStateOf(state.selectedTime) }

    val draftActiveCount = listOfNotNull(
        draftStatus,
        draftGender,
        draftFamily,
        draftSeason,
        draftTime
    ).size

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = posElevatedSurfaceColor()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .testTag("t15_filter_bottom_sheet")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Filter Katalog Pusat",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (state.searchQuery.isNotBlank()) {
                            "Untuk pencarian \"${state.searchQuery.trim()}\""
                        } else {
                            "Saring parfum dari katalog pusat"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                T05StatusChip(
                    text = if (draftActiveCount > 0) "$draftActiveCount aktif" else "Semua",
                    severity = if (draftActiveCount > 0) MessageSeverity.INFO else MessageSeverity.INFO,
                    modifier = Modifier.testTag("t15_filter_active_badge")
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("t15_filter_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Tutup panel filter"
                    )
                }
            }

            T05SubtleDivider()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                T15FilterSection(title = "Status Pilihan Toko") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = draftStatus == null,
                            onClick = { draftStatus = null },
                            label = { Text("Semua") },
                            colors = posFilterChipColors(),
                            border = posFilterChipBorder(selected = draftStatus == null),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t15_filter_status_all")
                        )
                        FilterChip(
                            selected = draftStatus == true,
                            onClick = { draftStatus = if (draftStatus == true) null else true },
                            label = { Text("Dipilih Toko") },
                            colors = posFilterChipColors(),
                            border = posFilterChipBorder(selected = draftStatus == true),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t15_filter_status_selected")
                        )
                        FilterChip(
                            selected = draftStatus == false,
                            onClick = { draftStatus = if (draftStatus == false) null else false },
                            label = { Text("Belum Dipilih") },
                            colors = posFilterChipColors(),
                            border = posFilterChipBorder(selected = draftStatus == false),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t15_filter_status_unselected")
                        )
                    }
                }

                if (state.availableGenders.isNotEmpty()) {
                    T15FilterSection(title = "Gender") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = draftGender == null,
                                onClick = { draftGender = null },
                                label = { Text("Semua Gender") },
                                colors = posFilterChipColors(),
                                border = posFilterChipBorder(selected = draftGender == null),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("t15_filter_gender_all")
                            )
                            state.availableGenders.forEach { g ->
                                val selected = draftGender == g
                                FilterChip(
                                    selected = selected,
                                    onClick = { draftGender = if (selected) null else g },
                                    label = { Text(g.replaceFirstChar { it.uppercase() }) },
                                    colors = posFilterChipColors(),
                                    border = posFilterChipBorder(selected = selected),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("t15_filter_gender_${g.lowercase()}")
                                )
                            }
                        }
                    }
                }

                if (state.availableTimes.isNotEmpty()) {
                    T15FilterSection(title = "Waktu Pemakaian") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = draftTime == null,
                                onClick = { draftTime = null },
                                label = { Text("Semua Waktu") },
                                colors = posFilterChipColors(),
                                border = posFilterChipBorder(selected = draftTime == null),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("t15_filter_time_all")
                            )
                            state.availableTimes.forEach { t ->
                                val selected = draftTime == t
                                FilterChip(
                                    selected = selected,
                                    onClick = { draftTime = if (selected) null else t },
                                    label = { Text(t) },
                                    colors = posFilterChipColors(),
                                    border = posFilterChipBorder(selected = selected),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("t15_filter_time_${t.lowercase()}")
                                )
                            }
                        }
                    }
                }

                if (state.availableSeasons.isNotEmpty()) {
                    T15FilterSection(title = "Rekomendasi Musim") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = draftSeason == null,
                                onClick = { draftSeason = null },
                                label = { Text("Semua Musim") },
                                colors = posFilterChipColors(),
                                border = posFilterChipBorder(selected = draftSeason == null),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("t15_filter_season_all")
                            )
                            state.availableSeasons.forEach { s ->
                                val selected = draftSeason == s
                                FilterChip(
                                    selected = selected,
                                    onClick = { draftSeason = if (selected) null else s },
                                    label = { Text(s) },
                                    colors = posFilterChipColors(),
                                    border = posFilterChipBorder(selected = selected),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("t15_filter_season_${s.lowercase()}")
                                )
                            }
                        }
                    }
                }

                if (state.availableFamilies.isNotEmpty()) {
                    T15FilterSection(title = "Keluarga Aroma") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = draftFamily == null,
                                onClick = { draftFamily = null },
                                label = { Text("Semua Aroma") },
                                colors = posFilterChipColors(),
                                border = posFilterChipBorder(selected = draftFamily == null),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("t15_filter_family_all")
                            )
                            state.availableFamilies.forEach { f ->
                                val selected = draftFamily == f
                                FilterChip(
                                    selected = selected,
                                    onClick = { draftFamily = if (selected) null else f },
                                    label = { Text(f) },
                                    colors = posFilterChipColors(),
                                    border = posFilterChipBorder(selected = selected),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("t15_filter_family_${f.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }

            T05SubtleDivider()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        draftStatus = null
                        draftGender = null
                        draftFamily = null
                        draftSeason = null
                        draftTime = null
                        onReset()
                    },
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("t15_filter_reset_button")
                ) {
                    Text(
                        text = "Reset",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                }

                Button(
                    onClick = {
                        onApply(draftStatus, draftGender, draftFamily, draftSeason, draftTime)
                        onDismiss()
                    },
                    colors = posPrimaryButtonColors(),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .weight(1.4f)
                        .heightIn(min = 48.dp)
                        .testTag("t15_filter_apply_button")
                ) {
                    Text(
                        text = if (draftActiveCount > 0) "Terapkan ($draftActiveCount)" else "Terapkan",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun T15FilterSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        content()
    }
}

@Composable
private fun CentralCatalogRowCard(
    item: CentralCatalogDisplayItem,
    isMutating: Boolean,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit
) {
    val isSelected = item.isSelectedByTenant
    val successInk = posSuccessInkColor()
    val metaLine = listOf(item.gender, item.fragranceFamily)
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .joinToString(" • ")
        .ifEmpty { "Profil aroma standar" }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("t15_catalog_item_card"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) {
                successInk.copy(alpha = 0.40f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 84.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = item.brand.ifBlank { "Tanpa Brand" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.displayOverallNotes.isNotBlank()) {
                    Text(
                        text = item.displayOverallNotes,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (isSelected) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = successInk.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, successInk.copy(alpha = 0.30f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable(enabled = !isMutating, onClick = onClick)
                        .testTag("t15_added_item_status")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = successInk,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Sudah ditambahkan",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = successInk,
                            maxLines = 1
                        )
                    }
                }
            } else {
                OutlinedButton(
                    onClick = { onToggle(true) },
                    enabled = !isMutating,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("t15_add_item_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = "Tambahkan",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun CentralCatalogDetailDialog(
    item: CentralCatalogDisplayItem,
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onToggle: (Boolean) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = item.brand.ifBlank { "Katalog Pusat" },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DetailRow("Gender", item.gender)
                DetailRow("Karakter / Keluarga Aroma", item.fragranceFamily)
                HorizontalDivider()
                DetailRow("Top Notes", item.topNotes)
                DetailRow("Middle Notes", item.middleNotes)
                DetailRow("Base Notes", item.baseNotes)
                DetailRow("Keseluruhan Notes", item.displayOverallNotes)
                HorizontalDivider()
                DetailRow("Rekomendasi Musim", item.seasonRecommendation)
                DetailRow("Waktu Pemakaian", item.timeOfDayRecommendation)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Data katalog pusat bersifat read-only. Anda dapat mengatur harga jual dan stok lokal setelah parfum diaktifkan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onToggle(!item.isSelectedByTenant) },
                enabled = !isMutating,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t15_detail_toggle_button")
            ) {
                Text(if (item.isSelectedByTenant) "Nonaktifkan" else "Aktifkan di Toko")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Tutup")
            }
        }
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value.trim().ifEmpty { "-" },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/**
 * Layar Daftar Harga Belum Diatur (T15) untuk parfum katalog pusat aktif.
 * Mendukung pengaturan harga satuan maupun massal (bulk integer Rupiah per ml).
 */
@Composable
fun T15UnpricedCentralCatalogScreen(
    state: T15UiState,
    isWide: Boolean,
    onRefresh: () -> Unit,
    onToggleCheck: (ProductId) -> Unit,
    onToggleSelectAll: () -> Unit,
    onBulkPriceChange: (String) -> Unit,
    onApplyBulkPrice: () -> Unit,
    onIndividualPriceChange: (ProductId, String) -> Unit,
    onApplyIndividualPrice: (ProductId) -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(Unit) {
        onRefresh()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("t15_unpriced_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = if (isWide) 920.dp else 640.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            state.banner?.let { banner ->
                T15BannerCard(banner = banner, onDismiss = onDismissBanner)
            }

            if (state.unpricedItems.isNotEmpty()) {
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
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Pengaturan Harga Massal",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                            TextButton(
                                onClick = onToggleSelectAll,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                val allChecked = state.checkedUnpricedProductIds.size == state.unpricedItems.size
                                Text(if (allChecked) "Batal Pilih Semua" else "Pilih Semua")
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = state.bulkPriceInput,
                                onValueChange = onBulkPriceChange,
                                label = { Text("Harga / ml (Rp)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("t15_bulk_price_input")
                            )
                            Button(
                                onClick = onApplyBulkPrice,
                                enabled = !state.isMutating && state.checkedUnpricedProductIds.isNotEmpty(),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("t15_apply_bulk_price_button")
                            ) {
                                Text("Terapkan (${state.checkedUnpricedProductIds.size})")
                            }
                        }
                    }
                }
            }

            if (state.isLoading && state.unpricedItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else if (state.unpricedItems.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = posSuccessInkColor()
                        )
                        Text(
                            text = "Semua parfum aktif sudah memiliki harga jual",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Parfum katalog pusat yang Anda aktifkan dan diberi harga siap dipakai di transaksi kasir.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("t15_unpriced_list"),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(state.unpricedItems, key = { it.productId.value }) { item ->
                        UnpricedItemCard(
                            item = item,
                            checked = item.productId in state.checkedUnpricedProductIds,
                            priceRaw = state.individualPriceInputs[item.productId].orEmpty(),
                            isMutating = state.isMutating,
                            onToggleCheck = { onToggleCheck(item.productId) },
                            onPriceChange = { onIndividualPriceChange(item.productId, it) },
                            onSave = { onApplyIndividualPrice(item.productId) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UnpricedItemCard(
    item: UnpricedCentralCatalogItem,
    checked: Boolean,
    priceRaw: String,
    isMutating: Boolean,
    onToggleCheck: () -> Unit,
    onPriceChange: (String) -> Unit,
    onSave: () -> Unit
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
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = { onToggleCheck() },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.brand.orEmpty().ifBlank { "Katalog Pusat" },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = item.productName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = priceRaw,
                    onValueChange = onPriceChange,
                    label = { Text("Rp / ml") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = onSave,
                    enabled = !isMutating && priceRaw.isNotBlank(),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Simpan")
                }
            }
        }
    }
}

@Composable
private fun T15LockedStateCard(
    title: String,
    message: String,
    actionLabel: String?,
    onAction: (() -> Unit)?,
    testTag: String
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
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = title,
                tint = posWarningInkColor()
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && onAction != null) {
                Button(
                    onClick = onAction,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
private fun T15BannerCard(
    banner: T15Banner,
    onDismiss: () -> Unit
) {
    val accent = when (banner.severity) {
        MessageSeverity.SUCCESS -> posSuccessInkColor()
        MessageSeverity.WARNING -> posWarningInkColor()
        MessageSeverity.ERROR -> MaterialTheme.colorScheme.error
        MessageSeverity.INFO -> MaterialTheme.colorScheme.primary
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("t15_banner"),
        shape = MaterialTheme.shapes.medium,
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = banner.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Tutup pesan")
            }
        }
    }
}
