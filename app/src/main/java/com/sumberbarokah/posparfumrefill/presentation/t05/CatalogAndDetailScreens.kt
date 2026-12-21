package com.sumberbarokah.posparfumrefill.presentation.t05

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogItemDetail
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogSearchItem
import com.sumberbarokah.posparfumrefill.domain.catalog.ProductType
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryBalanceSummary
import com.sumberbarokah.posparfumrefill.domain.model.RecipeId
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.pricing.PriceType
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.t06.T06InventoryUiState
import com.sumberbarokah.posparfumrefill.presentation.theme.posActiveMenuColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posBrandAccentColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posErrorInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipBorder
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posOutlinedTextFieldColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posPrimaryButtonColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posSuccessInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posWarningInkColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CatalogScreen(
    state: T05UiState,
    t06State: T06InventoryUiState? = null,
    onSearchQueryChange: (String) -> Unit,
    onSelectTypeFilter: (ProductType?) -> Unit,
    onToggleUnpricedOnly: (Boolean) -> Unit,
    onSelectGenderFilter: (String?) -> Unit,
    onSelectFamilyFilter: (String?) -> Unit,
    onResetAllFilters: () -> Unit,
    onToggleIncludeInactive: (Boolean) -> Unit,
    onOpenCreateCatalog: () -> Unit,
    onOpenServicePricing: () -> Unit,
    onOpenProductDetail: (CatalogSearchItem) -> Unit,
    onRetryLoad: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasActiveFilter = state.selectedTypeFilter != null ||
        state.unpricedOnly ||
        state.selectedGenderFilter != null ||
        state.selectedFamilyFilter != null
    val balancesByItemId = if (state.isOwner && t06State != null) {
        t06State.balances.associateBy { it.item.id }
    } else {
        emptyMap()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (state.banner != null) {
            T05BannerView(banner = state.banner, onDismiss = onDismissBanner)
        }

        // Pencarian berdasarkan Brand, Nama Parfum, Gender, Keluarga Aroma, Notes, Musim, dan Waktu Pemakaian
        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text("Cari parfum, brand, gender, keluarga aroma, atau notes…") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Cari katalog",
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            trailingIcon = {
                if (state.searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onSearchQueryChange("") },
                        modifier = Modifier.testTag("t05_search_clear_button")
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
                .testTag("t05_search_input")
        )

        // Baris filter jenis produk
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 2.dp)
        ) {
            item {
                val selected = state.selectedTypeFilter == null && !state.unpricedOnly &&
                    state.selectedGenderFilter == null && state.selectedFamilyFilter == null
                FilterChip(
                    selected = selected,
                    onClick = onResetAllFilters,
                    label = { Text("Semua") },
                    colors = posFilterChipColors(),
                    border = posFilterChipBorder(selected = selected),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("t05_filter_all")
                )
            }
            item {
                val label = if (state.unpricedActiveCatalogCount > 0) {
                    "Harga Belum Diatur (${state.unpricedActiveCatalogCount})"
                } else {
                    "Harga Belum Diatur"
                }
                FilterChip(
                    selected = state.unpricedOnly,
                    onClick = { onToggleUnpricedOnly(!state.unpricedOnly) },
                    label = { Text(label) },
                    colors = posFilterChipColors(),
                    border = posFilterChipBorder(selected = state.unpricedOnly),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("t05_filter_unpriced")
                )
            }
            items(ProductType.entries) { type ->
                val selected = state.selectedTypeFilter == type
                FilterChip(
                    selected = selected,
                    onClick = { onSelectTypeFilter(if (selected) null else type) },
                    label = { Text(productTypeLabel(type)) },
                    colors = posFilterChipColors(),
                    border = posFilterChipBorder(selected = selected),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("t05_filter_${type.name.lowercase()}")
                )
            }
        }

        // Baris filter atribut aroma nyata yang memang tersedia di katalog
        if (state.availableGenders.isNotEmpty() || state.availableFragranceFamilies.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 1.dp)
            ) {
                items(state.availableGenders, key = { "gender_$it" }) { gender ->
                    val selected = state.selectedGenderFilter.equals(gender, ignoreCase = true)
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectGenderFilter(if (selected) null else gender) },
                        label = { Text("Gender: $gender") },
                        colors = posFilterChipColors(),
                        border = posFilterChipBorder(selected = selected),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("t05_filter_gender_${gender.lowercase()}")
                    )
                }
                items(state.availableFragranceFamilies, key = { "family_$it" }) { family ->
                    val selected = state.selectedFamilyFilter.equals(family, ignoreCase = true)
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectFamilyFilter(if (selected) null else family) },
                        label = { Text(family) },
                        colors = posFilterChipColors(),
                        border = posFilterChipBorder(selected = selected),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("t05_filter_family_${family.lowercase()}")
                    )
                }
            }
        }

        if (state.isOwner) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenCreateCatalog,
                    colors = posPrimaryButtonColors(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("t05_add_catalog_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tambah Katalog")
                }

                OutlinedButton(
                    onClick = onOpenServicePricing,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("t05_service_pricing_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Build,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cuci Metanol")
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Switch(
                        checked = state.includeInactive,
                        onCheckedChange = onToggleIncludeInactive,
                        modifier = Modifier.testTag("t05_include_inactive_switch")
                    )
                    Text(
                        text = "Nonaktif",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Identitas parfum terpisah dari harga, stok & pemasok toko.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (state.catalogItems.isNotEmpty()) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${state.catalogItems.size} item",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        when {
            state.isLoading && state.catalogItems.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("t05_catalog_loading"),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            state.catalogError != null && state.catalogItems.isEmpty() -> {
                T05EmptyStateCard(
                    title = "Gagal Memuat Katalog",
                    subtitle = state.catalogError,
                    testTag = "t05_catalog_error_state",
                    action = {
                        Button(
                            onClick = onRetryLoad,
                            colors = posPrimaryButtonColors(),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t05_catalog_retry_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Muat Ulang")
                        }
                    }
                )
            }
            state.catalogItems.isEmpty() -> {
                val emptySubtitle = when {
                    state.searchQuery.isNotBlank() ->
                        "Tidak ada parfum cocok dengan \"${state.searchQuery}\". Pencarian tidak membuat aroma baru secara otomatis."
                    hasActiveFilter ->
                        "Tidak ada item yang memenuhi kombinasi filter aktif. Reset filter untuk menampilkan seluruh katalog."
                    state.isOwner ->
                        "Belum ada item katalog lokal. Tambahkan parfum, bibit, botol, atau bahan racikan terlebih dahulu."
                    else ->
                        "Belum ada item katalog aktif yang tersedia untuk ditampilkan."
                }
                T05EmptyStateCard(
                    title = "Katalog Kosong",
                    subtitle = emptySubtitle,
                    testTag = "t05_catalog_empty_state",
                    action = when {
                        hasActiveFilter -> {
                            {
                                TextButton(
                                    onClick = onResetAllFilters,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Reset Filter")
                                }
                            }
                        }
                        state.isOwner && state.searchQuery.isBlank() -> {
                            {
                                Button(
                                    onClick = onOpenCreateCatalog,
                                    colors = posPrimaryButtonColors(),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Tambah Item Pertama")
                                }
                            }
                        }
                        else -> null
                    }
                )
            }
            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("t05_catalog_list"),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(state.catalogItems, key = { it.productId.value }) { item ->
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
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CatalogItemCard(
    item: CatalogSearchItem,
    selected: Boolean,
    inventoryBalance: InventoryBalanceSummary? = null,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("t05_catalog_item_${item.productId.value}"),
        shape = MaterialTheme.shapes.large,
        color = if (selected) {
            posActiveMenuColor()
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
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Bagian 1: Identitas Parfum (ID Parfum/PMTX & UUID disembunyikan)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = item.productName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val brandAndType = listOfNotNull(
                        item.brand?.takeIf { it.isNotBlank() },
                        productTypeLabel(item.productType)
                    )
                    Text(
                        text = brandAndType.joinToString(" • "),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!item.isActive) {
                    Spacer(modifier = Modifier.width(8.dp))
                    T05StatusChip(
                        text = "Nonaktif",
                        severity = MessageSeverity.ERROR
                    )
                }
            }

            if (item.productType.supportsFragranceProfile) {
                val metaBadges = listOfNotNull(
                    item.gender?.takeIf { it.isNotBlank() },
                    item.fragranceFamily?.takeIf { it.isNotBlank() },
                    item.seasonRecommendation?.takeIf { it.isNotBlank() }?.let { "Musim: $it" },
                    item.timeOfDayRecommendation?.takeIf { it.isNotBlank() }?.let { "Waktu: $it" }
                )
                if (metaBadges.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        metaBadges.forEach { badge ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                            ) {
                                Text(
                                    text = badge,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }

                // Tampilkan notes asli apa adanya tanpa mengubah angka voting menjadi persentase
                item.overallNotes?.takeIf { it.isNotBlank() }?.let { notes ->
                    Text(
                        text = notes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            T05SubtleDivider()

            // Bagian 2: Informasi Operasional Toko (terpisah dari identitas katalog)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val priceLabel = when {
                        item.activeSellPrice == null -> "Harga belum diatur"
                        item.activeSellPrice == Rupiah.ZERO && item.activePriceType == PriceType.MATERIAL_SELL_PER_ML ->
                            "Gratis (Rp 0/ml)"
                        else -> "${formatRupiahId(item.activeSellPrice)}${priceTypeUnitSuffix(item.activePriceType)}"
                    }
                    Text(
                        text = priceLabel,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (item.activeSellPrice == null) posWarningInkColor() else MaterialTheme.colorScheme.primary
                    )
                    if (inventoryBalance != null) {
                        val unitLabel = inventoryBalance.item.unitType.name.lowercase()
                        val stockLine = buildString {
                            append("Stok: ${inventoryBalance.totalRemainingQuantity} $unitLabel")
                            inventoryBalance.latestSupplierName?.takeIf { it.isNotBlank() }?.let {
                                append(" • Pemasok: $it")
                            }
                        }
                        Text(
                            text = stockLine,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Detail",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CatalogDetailPane(
    detail: CatalogItemDetail,
    state: T05UiState,
    inventoryBalance: InventoryBalanceSummary? = null,
    onBack: () -> Unit,
    onOpenEdit: (CatalogItemDetail) -> Unit,
    onOpenPriceEditor: (CatalogItemDetail) -> Unit,
    onOpenPurchases: (() -> Unit)? = null,
    onOpenStockInventory: (() -> Unit)? = null,
    onToggleActive: (CatalogItemDetail) -> Unit,
    onAttemptDelete: (CatalogItemDetail) -> Unit,
    onSelectPreviewRecipe: (RecipeId) -> Unit,
    onSetPureSeedMode: (Boolean) -> Unit,
    onUpdateCapacityMl: (String) -> Unit,
    onUpdateActualFillMl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = detail.fragranceProfile

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("t05_detail_pane"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header menampilkan Nama Parfum resmi (bukan PMTX / UUID)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("t05_detail_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Tutup detail produk"
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = detail.product.productName,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${detail.product.brand?.takeIf { it.isNotBlank() } ?: "Tanpa brand"} • ${productTypeLabel(detail.product.productType)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            T05StatusChip(
                text = if (detail.product.isActive) "Aktif" else "Nonaktif",
                severity = if (detail.product.isActive) MessageSeverity.SUCCESS else MessageSeverity.ERROR
            )
        }

        if (detail.isUsedInTransactions) {
            T05StatusChip(
                text = "Sudah pernah dipakai transaksi (hanya dapat dinonaktifkan, tidak dihapus)",
                severity = MessageSeverity.WARNING
            )
        }

        // Bagian 1: Identitas Parfum (Standar 11 Kolom — ID Parfum/PMTX & UUID disembunyikan)
        T05SectionCard(
            title = "Identitas Parfum",
            modifier = Modifier.testTag("t05_detail_identity_section")
        ) {
            DetailRow("Brand", detail.product.brand?.takeIf { it.isNotBlank() } ?: "-")
            DetailRow("Nama Parfum", detail.product.productName)
            if (detail.product.productType.supportsFragranceProfile || profile != null) {
                DetailRow("Gender", profile?.gender?.takeIf { it.isNotBlank() } ?: "-")
                DetailRow("Karakter / Keluarga Aroma", profile?.fragranceFamily?.takeIf { it.isNotBlank() } ?: "-")
                DetailRow("Top Notes", profile?.topNotes?.takeIf { it.isNotBlank() } ?: "-")
                DetailRow("Middle Notes", profile?.middleNotes?.takeIf { it.isNotBlank() } ?: "-")
                DetailRow("Base Notes", profile?.baseNotes?.takeIf { it.isNotBlank() } ?: "-")
                DetailRow("Keseluruhan Notes", profile?.overallNotes?.takeIf { it.isNotBlank() } ?: "-")
                DetailRow("Rekomendasi Musim", profile?.seasonRecommendation?.takeIf { it.isNotBlank() } ?: "-")
                DetailRow("Waktu Pemakaian", profile?.timeOfDayRecommendation?.takeIf { it.isNotBlank() } ?: "-")
            }
        }

        // Bagian 2: Informasi Operasional Toko (terpisah dari identitas katalog pusat)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("t05_detail_operational_section"),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Informasi Operasional Toko",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Terpisah dari identitas katalog pusat (harga jual, stok & pemasok).",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                val activePrice = detail.activePricing
                if (activePrice == null) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Harga Jual",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Belum diatur",
                            style = MaterialTheme.typography.titleLarge,
                            color = posWarningInkColor()
                        )
                    }
                } else {
                    val priceText = if (activePrice.isFreeForCustomer && activePrice.priceType == PriceType.MATERIAL_SELL_PER_ML) {
                        "Gratis (Rp 0/ml)"
                    } else {
                        "${formatRupiahId(activePrice.sellPrice)}${priceTypeUnitSuffix(activePrice.priceType)}"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Harga Jual",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = priceText,
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        T05StatusChip(
                            text = priceTypeDisplayLabel(activePrice.priceType),
                            severity = MessageSeverity.INFO
                        )
                    }
                }

                if (state.isOwner) {
                    T05SubtleDivider()
                    val unitLabel = (detail.linkedInventoryItem?.unitType ?: detail.product.productType.defaultUnitType)
                        .name.lowercase()
                    DetailRow(
                        label = "Stok Tersisa",
                        value = if (inventoryBalance != null) {
                            "${inventoryBalance.totalRemainingQuantity} $unitLabel (${inventoryBalance.activeBatchCount} batch aktif)"
                        } else {
                            "Belum ada catatan stok"
                        }
                    )
                    DetailRow(
                        label = "Pemasok Pembelian Terakhir",
                        value = inventoryBalance?.latestSupplierName?.takeIf { it.isNotBlank() }
                            ?: "Belum tercatat dari pembelian"
                    )
                    if (detail.pricingHistory.size > 1) {
                        Text(
                            text = "${detail.pricingHistory.size} versi riwayat harga tersimpan untuk histori struk.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    T05SubtleDivider()
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onOpenPriceEditor(detail) },
                            colors = posPrimaryButtonColors(),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t05_detail_price_button")
                        ) {
                            Text("Atur Harga Jual")
                        }
                        OutlinedButton(
                            onClick = { onOpenEdit(detail) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t05_detail_edit_button")
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Edit Katalog")
                        }
                        if (onOpenPurchases != null) {
                            OutlinedButton(
                                onClick = onOpenPurchases,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("t05_detail_purchase_button")
                            ) {
                                Text("Pembelian")
                            }
                        }
                        if (onOpenStockInventory != null) {
                            OutlinedButton(
                                onClick = onOpenStockInventory,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("t05_detail_stock_button")
                            ) {
                                Text("Kelola Stok")
                            }
                        }
                        OutlinedButton(
                            onClick = { onToggleActive(detail) },
                            enabled = !state.isSubmitting,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t05_detail_toggle_active_button")
                        ) {
                            Text(if (detail.product.isActive) "Nonaktifkan" else "Aktifkan")
                        }
                        OutlinedButton(
                            onClick = { onAttemptDelete(detail) },
                            enabled = !state.isSubmitting,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t05_detail_delete_button")
                        ) {
                            val errorInk = posErrorInkColor()
                            Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp), tint = errorInk)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Hapus", color = errorInk)
                        }
                    }
                }
            }
        }

        if (detail.product.productType.supportsFragranceProfile) {
            RefillPreviewSection(
                state = state,
                onSelectRecipe = onSelectPreviewRecipe,
                onSetPureSeedMode = onSetPureSeedMode,
                onUpdateCapacityMl = onUpdateCapacityMl,
                onUpdateActualFillMl = onUpdateActualFillMl
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RefillPreviewSection(
    state: T05UiState,
    onSelectRecipe: (RecipeId) -> Unit,
    onSetPureSeedMode: (Boolean) -> Unit,
    onUpdateCapacityMl: (String) -> Unit,
    onUpdateActualFillMl: (String) -> Unit
) {
    val previewState = state.refillPreview
    val activeRecipes = state.recipes.filter { it.isActive }

    T05SectionCard(title = "Simulasi Takaran Refill & Bibit Murni") {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = !previewState.isPureSeedMode,
                onClick = { onSetPureSeedMode(false) },
                label = { Text("Pakai Resep") },
                colors = posFilterChipColors(),
                border = posFilterChipBorder(selected = !previewState.isPureSeedMode),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t05_preview_mode_recipe")
            )
            FilterChip(
                selected = previewState.isPureSeedMode,
                onClick = { onSetPureSeedMode(true) },
                label = { Text("Bibit Murni (Tanpa Resep)") },
                colors = posFilterChipColors(),
                border = posFilterChipBorder(selected = previewState.isPureSeedMode),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t05_preview_mode_pure")
            )
        }

        if (!previewState.isPureSeedMode) {
            if (activeRecipes.isEmpty()) {
                Text(
                    text = "Belum ada resep racikan aktif. Gunakan mode Bibit Murni atau buat resep terlebih dahulu.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = posWarningInkColor()
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    activeRecipes.forEach { recipe ->
                        val recipeSelected = previewState.selectedRecipeId == recipe.id
                        FilterChip(
                            selected = recipeSelected,
                            onClick = { onSelectRecipe(recipe.id) },
                            label = { Text("${recipe.recipeName} (v${recipe.versionNumber})") },
                            colors = posFilterChipColors(),
                            border = posFilterChipBorder(selected = recipeSelected),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t05_preview_recipe_${recipe.id.value}")
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = previewState.containerCapacityMlRaw,
                onValueChange = onUpdateCapacityMl,
                label = { Text("Kapasitas (ml)") },
                singleLine = true,
                isError = previewState.fieldErrors.containsKey("container_capacity_ml"),
                supportingText = previewState.fieldErrors["container_capacity_ml"]?.let { err -> { Text(err) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = posOutlinedTextFieldColors(),
                modifier = Modifier
                    .weight(1f)
                    .testTag("t05_capacity_ml_input")
            )
            OutlinedTextField(
                value = previewState.actualFillMlRaw,
                onValueChange = onUpdateActualFillMl,
                label = { Text("Isi Aktual (ml)") },
                singleLine = true,
                isError = previewState.fieldErrors.containsKey("actual_fill_ml"),
                supportingText = previewState.fieldErrors["actual_fill_ml"]?.let { err -> { Text(err) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = posOutlinedTextFieldColors(),
                modifier = Modifier
                    .weight(1f)
                    .testTag("t05_actual_fill_ml_input")
            )
        }

        previewState.errorMessage?.let { err ->
            Text(
                text = err,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("t05_preview_error_text")
            )
        }

        previewState.preview?.let { preview ->
            T05SubtleDivider()
            preview.components.forEach { line ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${line.allocated.componentName} (${line.allocated.percentage.value}%)",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (line.exceedsCashierUsageLimit) {
                            Text(
                                text = "Melebihi batas kasir (${line.cashierUsageLimitMl?.value ?: 0} ml)",
                                style = MaterialTheme.typography.labelMedium,
                                color = posWarningInkColor()
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${line.allocated.quantityMl.value} ml",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        val billLabel = if (line.isFreeForCustomer) "Gratis" else formatRupiahId(line.billedAmount)
                        Text(
                            text = billLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Total Terukur (${preview.totalAllocatedMl} ml)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = formatRupiahId(preview.totalBilledAmount),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = posSuccessInkColor(),
                        modifier = Modifier.testTag("t05_preview_total_billed")
                    )
                }
            }
            Text(
                text = "Simulasi pembulatan Largest Remainder (ml bulat). Keranjang dan checkout tersedia pada tahap T07.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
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
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun priceTypeDisplayLabel(type: PriceType): String = when (type) {
    PriceType.SEED_SELL_PER_ML -> "Harga Bibit / ml"
    PriceType.MATERIAL_SELL_PER_ML -> "Harga Bahan / ml"
    PriceType.UNIT_SELL -> "Harga Satuan / pcs"
}
