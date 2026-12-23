package com.sumberbarokah.posparfumrefill.presentation.t05

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.R
import com.sumberbarokah.posparfumrefill.domain.cart.CartCatalogOption
import com.sumberbarokah.posparfumrefill.domain.catalog.AliasNormalizer
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogSearchItem
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogSortOption
import com.sumberbarokah.posparfumrefill.domain.catalog.ProductType
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.theme.posBrandAccentColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posElevatedSurfaceColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipBorder
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posOutlinedTextFieldColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posPrimaryButtonColors

internal fun filterAndSortCatalogItems(
    items: List<CatalogSearchItem>,
    isOwner: Boolean,
    selectedTypeFilter: ProductType?,
    unpricedOnly: Boolean,
    selectedGenderFilter: String?,
    selectedFamilyFilter: String?,
    includeInactive: Boolean,
    sortOption: CatalogSortOption
): List<CatalogSearchItem> {
    val allowInactive = isOwner && includeInactive
    val filtered = items.filter { item ->
        val matchActive = allowInactive || item.isActive
        val matchType = selectedTypeFilter == null || item.productType == selectedTypeFilter
        val matchUnpriced = !unpricedOnly || item.activeSellPrice == null
        val matchGender = selectedGenderFilter == null ||
            item.gender?.trim()?.equals(selectedGenderFilter, ignoreCase = true) == true
        val matchFamily = selectedFamilyFilter == null ||
            item.fragranceFamily?.trim()?.equals(selectedFamilyFilter, ignoreCase = true) == true
        matchActive && matchType && matchUnpriced && matchGender && matchFamily
    }
    return when (sortOption) {
        CatalogSortOption.DEFAULT -> filtered
        CatalogSortOption.NAME_ASC -> filtered.sortedWith(
            compareBy<CatalogSearchItem> { it.productName.lowercase() }.thenBy { it.productId.value }
        )
        CatalogSortOption.NAME_DESC -> filtered.sortedWith(
            compareByDescending<CatalogSearchItem> { it.productName.lowercase() }.thenBy { it.productId.value }
        )
        CatalogSortOption.PRICE_ASC -> filtered.sortedWith(
            compareBy<CatalogSearchItem>(
                { it.activeSellPrice == null },
                { it.activeSellPrice?.amount ?: Long.MAX_VALUE },
                { it.productName.lowercase() }
            )
        )
        CatalogSortOption.PRICE_DESC -> filtered.sortedWith(
            compareBy<CatalogSearchItem>(
                { it.activeSellPrice == null },
                { -(it.activeSellPrice?.amount ?: Long.MIN_VALUE) },
                { it.productName.lowercase() }
            )
        )
    }
}

internal fun catalogSortOptionLabel(option: CatalogSortOption): String = when (option) {
    CatalogSortOption.DEFAULT -> "Bawaan"
    CatalogSortOption.NAME_ASC -> "Nama A–Z"
    CatalogSortOption.NAME_DESC -> "Nama Z–A"
    CatalogSortOption.PRICE_ASC -> "Harga Termurah"
    CatalogSortOption.PRICE_DESC -> "Harga Termahal"
}

@Composable
internal fun UnifiedSearchFilterRow(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    activeFilterCount: Int,
    onOpenFilterSheet: () -> Unit,
    searchInputTag: String,
    searchClearTag: String,
    filterButtonTag: String,
    placeholder: String = "Cari parfum, brand, gender, keluarga aroma, atau notes…",
    modifier: Modifier = Modifier
) {
    val hasActiveFilters = activeFilterCount > 0
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = {
                Text(
                    text = placeholder,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Cari parfum atau aroma",
                    tint = posBrandAccentColor()
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onSearchQueryChange("") },
                        modifier = Modifier.testTag(searchClearTag)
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
                .weight(1f)
                .testTag(searchInputTag)
        )

        if (hasActiveFilters) {
            FilledTonalButton(
                onClick = onOpenFilterSheet,
                shape = MaterialTheme.shapes.large,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                border = BorderStroke(1.dp, posBrandAccentColor()),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .heightIn(min = 52.dp)
                    .testTag(filterButtonTag)
            ) {
                FilterButtonContent(activeFilterCount = activeFilterCount, highlighted = true)
            }
        } else {
            OutlinedButton(
                onClick = onOpenFilterSheet,
                shape = MaterialTheme.shapes.large,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .heightIn(min = 52.dp)
                    .testTag(filterButtonTag)
            ) {
                FilterButtonContent(activeFilterCount = 0, highlighted = false)
            }
        }
    }
}

@Composable
private fun FilterButtonContent(
    activeFilterCount: Int,
    highlighted: Boolean
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_filter_sliders),
            contentDescription = "Buka panel filter",
            tint = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = "Filter",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            softWrap = false
        )
        if (activeFilterCount > 0) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .padding(horizontal = 6.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = activeFilterCount.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}

@Composable
internal fun ActiveCatalogFilterChipsRow(
    state: T05UiState,
    onClearType: () -> Unit,
    onClearUnpriced: () -> Unit,
    onClearGender: () -> Unit,
    onClearFamily: () -> Unit,
    onClearIncludeInactive: () -> Unit,
    onClearSort: () -> Unit,
    onResetAllFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!state.hasActiveCatalogFilter) return

    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .testTag("t05_active_filter_chips_row"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(vertical = 2.dp)
    ) {
        state.selectedTypeFilter?.let { type ->
            item(key = "active_type") {
                RemovableActiveFilterChip(
                    label = productTypeLabel(type),
                    onRemove = onClearType,
                    testTag = "t05_active_chip_type"
                )
            }
        }

        if (state.unpricedOnly) {
            item(key = "active_unpriced") {
                RemovableActiveFilterChip(
                    label = "Harga Belum Diatur",
                    onRemove = onClearUnpriced,
                    testTag = "t05_active_chip_unpriced"
                )
            }
        }

        state.selectedGenderFilter?.let { gender ->
            item(key = "active_gender") {
                RemovableActiveFilterChip(
                    label = "Gender: $gender",
                    onRemove = onClearGender,
                    testTag = "t05_active_chip_gender"
                )
            }
        }

        state.selectedFamilyFilter?.let { family ->
            item(key = "active_family") {
                RemovableActiveFilterChip(
                    label = "Aroma: $family",
                    onRemove = onClearFamily,
                    testTag = "t05_active_chip_family"
                )
            }
        }

        if (state.effectiveIncludeInactive) {
            item(key = "active_inactive") {
                RemovableActiveFilterChip(
                    label = "Termasuk Nonaktif",
                    onRemove = onClearIncludeInactive,
                    testTag = "t05_active_chip_inactive"
                )
            }
        }

        if (state.sortOption != CatalogSortOption.DEFAULT) {
            item(key = "active_sort") {
                RemovableActiveFilterChip(
                    label = "Urut: ${catalogSortOptionLabel(state.sortOption)}",
                    onRemove = onClearSort,
                    testTag = "t05_active_chip_sort"
                )
            }
        }

        item(key = "active_reset_all") {
            FilterChip(
                selected = false,
                onClick = onResetAllFilters,
                label = { Text("Reset Filter") },
                colors = posFilterChipColors(),
                border = posFilterChipBorder(selected = false),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t05_active_chip_reset")
            )
        }
    }
}

@Composable
private fun RemovableActiveFilterChip(
    label: String,
    onRemove: () -> Unit,
    testTag: String
) {
    FilterChip(
        selected = true,
        onClick = onRemove,
        label = {
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        trailingIcon = {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Hapus filter $label",
                modifier = Modifier.size(16.dp)
            )
        },
        colors = posFilterChipColors(),
        border = posFilterChipBorder(selected = true),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun CatalogFilterBottomSheet(
    state: T05UiState,
    onApplyFilters: (
        productType: ProductType?,
        unpricedOnly: Boolean,
        gender: String?,
        family: String?,
        includeInactive: Boolean,
        sortOption: CatalogSortOption
    ) -> Unit,
    onResetAllFilters: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var draftType by remember { mutableStateOf(state.selectedTypeFilter) }
    var draftUnpricedOnly by remember { mutableStateOf(state.unpricedOnly) }
    var draftGender by remember { mutableStateOf(state.selectedGenderFilter) }
    var draftFamily by remember { mutableStateOf(state.selectedFamilyFilter) }
    var draftIncludeInactive by remember { mutableStateOf(state.effectiveIncludeInactive) }
    var draftSort by remember { mutableStateOf(state.sortOption) }

    val previewCount = remember(
        state.queryMatchedCatalogItems,
        state.isOwner,
        draftType,
        draftUnpricedOnly,
        draftGender,
        draftFamily,
        draftIncludeInactive,
        draftSort
    ) {
        filterAndSortCatalogItems(
            items = state.queryMatchedCatalogItems,
            isOwner = state.isOwner,
            selectedTypeFilter = draftType,
            unpricedOnly = draftUnpricedOnly,
            selectedGenderFilter = draftGender,
            selectedFamilyFilter = draftFamily,
            includeInactive = draftIncludeInactive,
            sortOption = draftSort
        ).size
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = posElevatedSurfaceColor()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .testTag("t05_filter_bottom_sheet")
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Filter & Urutkan Katalog",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val queryInfo = if (state.searchQuery.isNotBlank()) {
                        "Untuk pencarian \"${state.searchQuery.trim()}\""
                    } else {
                        "Katalog aktif toko"
                    }
                    Text(
                        text = queryInfo,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                T05StatusChip(
                    text = "$previewCount hasil",
                    severity = if (previewCount > 0) MessageSeverity.INFO else MessageSeverity.WARNING,
                    modifier = Modifier.testTag("t05_filter_preview_count")
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("t05_filter_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Tutup panel filter"
                    )
                }
            }

            T05SubtleDivider()

            // Scrollable criteria body
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Pengurutan
                FilterSectionBlock(title = "Urutkan") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CatalogSortOption.entries.forEach { option ->
                            val selected = draftSort == option
                            FilterChip(
                                selected = selected,
                                onClick = { draftSort = option },
                                label = { Text(catalogSortOptionLabel(option)) },
                                colors = posFilterChipColors(),
                                border = posFilterChipBorder(selected = selected),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("t05_sort_${option.name.lowercase()}")
                            )
                        }
                    }
                }

                // 2. Jenis Produk / Parfum
                FilterSectionBlock(title = "Jenis Produk & Parfum") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val allTypesSelected = draftType == null
                        FilterChip(
                            selected = allTypesSelected,
                            onClick = { draftType = null },
                            label = { Text("Semua Jenis") },
                            colors = posFilterChipColors(),
                            border = posFilterChipBorder(selected = allTypesSelected),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t05_filter_all")
                        )
                        ProductType.entries.forEach { type ->
                            val selected = draftType == type
                            FilterChip(
                                selected = selected,
                                onClick = { draftType = if (selected) null else type },
                                label = { Text(productTypeLabel(type)) },
                                colors = posFilterChipColors(),
                                border = posFilterChipBorder(selected = selected),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("t05_filter_${type.name.lowercase()}")
                            )
                        }
                    }
                }

                // 3. Gender
                if (state.availableGenders.isNotEmpty()) {
                    FilterSectionBlock(title = "Gender") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val allGenders = draftGender == null
                            FilterChip(
                                selected = allGenders,
                                onClick = { draftGender = null },
                                label = { Text("Semua Gender") },
                                colors = posFilterChipColors(),
                                border = posFilterChipBorder(selected = allGenders),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("t05_filter_gender_all")
                            )
                            state.availableGenders.forEach { gender ->
                                val selected = draftGender.equals(gender, ignoreCase = true)
                                FilterChip(
                                    selected = selected,
                                    onClick = { draftGender = if (selected) null else gender },
                                    label = { Text(gender) },
                                    colors = posFilterChipColors(),
                                    border = posFilterChipBorder(selected = selected),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("t05_filter_gender_${gender.lowercase()}")
                                )
                            }
                        }
                    }
                }

                // 4. Keluarga Aroma
                if (state.availableFragranceFamilies.isNotEmpty()) {
                    FilterSectionBlock(title = "Keluarga Aroma") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val allFamilies = draftFamily == null
                            FilterChip(
                                selected = allFamilies,
                                onClick = { draftFamily = null },
                                label = { Text("Semua Aroma") },
                                colors = posFilterChipColors(),
                                border = posFilterChipBorder(selected = allFamilies),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("t05_filter_family_all")
                            )
                            state.availableFragranceFamilies.forEach { family ->
                                val selected = draftFamily.equals(family, ignoreCase = true)
                                FilterChip(
                                    selected = selected,
                                    onClick = { draftFamily = if (selected) null else family },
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
                }

                // 5. Status Harga
                FilterSectionBlock(title = "Status Harga Jual") {
                    val unpricedLabel = if (state.unpricedActiveCatalogCount > 0) {
                        "Hanya Harga Belum Diatur (${state.unpricedActiveCatalogCount})"
                    } else {
                        "Hanya Harga Belum Diatur"
                    }
                    FilterChip(
                        selected = draftUnpricedOnly,
                        onClick = { draftUnpricedOnly = !draftUnpricedOnly },
                        label = { Text(unpricedLabel) },
                        colors = posFilterChipColors(),
                        border = posFilterChipBorder(selected = draftUnpricedOnly),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("t05_filter_unpriced")
                    )
                }

                // 6. Status Aktif / Nonaktif (KHUSUS OWNER)
                if (state.isOwner) {
                    FilterSectionBlock(title = "Status Katalog (Khusus Pemilik)") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Tampilkan item nonaktif",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Sertakan parfum atau barang yang dinonaktifkan toko",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Switch(
                                    checked = draftIncludeInactive,
                                    onCheckedChange = { draftIncludeInactive = it },
                                    modifier = Modifier.testTag("t05_include_inactive_switch")
                                )
                            }
                        }
                    }
                }
            }

            T05SubtleDivider()

            // Sticky Bottom Bar: Reset & Terapkan
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        draftType = null
                        draftUnpricedOnly = false
                        draftGender = null
                        draftFamily = null
                        draftIncludeInactive = false
                        draftSort = CatalogSortOption.DEFAULT
                        onResetAllFilters()
                    },
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("t05_filter_reset_button")
                ) {
                    Text(
                        text = "Reset",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                }

                Button(
                    onClick = {
                        onApplyFilters(
                            draftType,
                            draftUnpricedOnly,
                            draftGender,
                            draftFamily,
                            if (state.isOwner) draftIncludeInactive else false,
                            draftSort
                        )
                        onDismiss()
                    },
                    colors = posPrimaryButtonColors(),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .weight(1.4f)
                        .heightIn(min = 48.dp)
                        .testTag("t05_filter_apply_button")
                ) {
                    Text(
                        text = "Terapkan ($previewCount)",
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
private fun FilterSectionBlock(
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

internal fun filterAndSortCartOptions(
    options: List<CartCatalogOption>,
    searchQuery: String,
    selectedType: ProductType?,
    selectedGender: String?,
    selectedFamily: String?,
    sortOption: CatalogSortOption
): List<CartCatalogOption> {
    val tokens = AliasNormalizer.normalize(searchQuery)
        .split(' ')
        .filter { it.isNotEmpty() }
    val filtered = options.filter { opt ->
        val matchType = selectedType == null || opt.productType == selectedType
        val matchGender = selectedGender == null ||
            opt.gender?.trim()?.equals(selectedGender, ignoreCase = true) == true
        val matchFamily = selectedFamily == null ||
            opt.fragranceFamily?.trim()?.equals(selectedFamily, ignoreCase = true) == true
        val matchQuery = if (tokens.isEmpty()) {
            true
        } else {
            val haystack = AliasNormalizer.normalize(
                listOfNotNull(
                    opt.productName,
                    opt.localDisplayName,
                    opt.brand,
                    opt.gender,
                    opt.fragranceFamily,
                    opt.searchKeywords,
                    productTypeLabel(opt.productType)
                ).joinToString(" ")
            )
            tokens.all { token -> haystack.contains(token) }
        }
        matchType && matchGender && matchFamily && matchQuery
    }
    return when (sortOption) {
        CatalogSortOption.DEFAULT -> filtered
        CatalogSortOption.NAME_ASC -> filtered.sortedWith(
            compareBy<CartCatalogOption> { it.productName.lowercase() }.thenBy { it.productId.value }
        )
        CatalogSortOption.NAME_DESC -> filtered.sortedWith(
            compareByDescending<CartCatalogOption> { it.productName.lowercase() }.thenBy { it.productId.value }
        )
        CatalogSortOption.PRICE_ASC -> filtered.sortedWith(
            compareBy<CartCatalogOption> { it.sellPrice.amount }.thenBy { it.productName.lowercase() }
        )
        CatalogSortOption.PRICE_DESC -> filtered.sortedWith(
            compareByDescending<CartCatalogOption> { it.sellPrice.amount }.thenBy { it.productName.lowercase() }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun OrderCatalogFilterBottomSheet(
    options: List<CartCatalogOption>,
    searchQuery: String,
    selectedType: ProductType?,
    selectedGender: String?,
    selectedFamily: String?,
    sortOption: CatalogSortOption,
    onApplyFilters: (
        productType: ProductType?,
        gender: String?,
        family: String?,
        sortOption: CatalogSortOption
    ) -> Unit,
    onResetAllFilters: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var draftType by remember { mutableStateOf(selectedType) }
    var draftGender by remember { mutableStateOf(selectedGender) }
    var draftFamily by remember { mutableStateOf(selectedFamily) }
    var draftSort by remember { mutableStateOf(sortOption) }

    val availableGenders = remember(options) {
        options.mapNotNull { it.gender?.trim()?.takeIf(String::isNotEmpty) }
            .distinct()
            .sorted()
    }
    val availableFamilies = remember(options) {
        options.mapNotNull { it.fragranceFamily?.trim()?.takeIf(String::isNotEmpty) }
            .distinct()
            .sorted()
    }
    val sellableTypes = remember {
        ProductType.entries.filter { it != ProductType.MATERIAL }
    }

    val previewCount = remember(options, searchQuery, draftType, draftGender, draftFamily, draftSort) {
        filterAndSortCartOptions(
            options = options,
            searchQuery = searchQuery,
            selectedType = draftType,
            selectedGender = draftGender,
            selectedFamily = draftFamily,
            sortOption = draftSort
        ).size
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = posElevatedSurfaceColor()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .testTag("t07_add_filter_sheet")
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
                        text = "Filter Pilihan Parfum",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val queryInfo = if (searchQuery.isNotBlank()) {
                        "Untuk pencarian \"${searchQuery.trim()}\""
                    } else {
                        "Berlaku setelah Anda memasukkan pencarian"
                    }
                    Text(
                        text = queryInfo,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                T05StatusChip(
                    text = "$previewCount hasil",
                    severity = if (previewCount > 0) MessageSeverity.INFO else MessageSeverity.WARNING,
                    modifier = Modifier.testTag("t07_filter_preview_count")
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("t07_filter_close_button")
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
                FilterSectionBlock(title = "Urutkan") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CatalogSortOption.entries.forEach { option ->
                            val selected = draftSort == option
                            FilterChip(
                                selected = selected,
                                onClick = { draftSort = option },
                                label = { Text(catalogSortOptionLabel(option)) },
                                colors = posFilterChipColors(),
                                border = posFilterChipBorder(selected = selected),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("t07_sort_${option.name.lowercase()}")
                            )
                        }
                    }
                }

                FilterSectionBlock(title = "Jenis Produk & Parfum") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val allTypesSelected = draftType == null
                        FilterChip(
                            selected = allTypesSelected,
                            onClick = { draftType = null },
                            label = { Text("Semua Jenis") },
                            colors = posFilterChipColors(),
                            border = posFilterChipBorder(selected = allTypesSelected),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t07_filter_all")
                        )
                        sellableTypes.forEach { type ->
                            val selected = draftType == type
                            FilterChip(
                                selected = selected,
                                onClick = { draftType = if (selected) null else type },
                                label = { Text(productTypeLabel(type)) },
                                colors = posFilterChipColors(),
                                border = posFilterChipBorder(selected = selected),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("t07_filter_${type.name.lowercase()}")
                            )
                        }
                    }
                }

                if (availableGenders.isNotEmpty()) {
                    FilterSectionBlock(title = "Gender") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val allGenders = draftGender == null
                            FilterChip(
                                selected = allGenders,
                                onClick = { draftGender = null },
                                label = { Text("Semua Gender") },
                                colors = posFilterChipColors(),
                                border = posFilterChipBorder(selected = allGenders),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("t07_filter_gender_all")
                            )
                            availableGenders.forEach { gender ->
                                val selected = draftGender.equals(gender, ignoreCase = true)
                                FilterChip(
                                    selected = selected,
                                    onClick = { draftGender = if (selected) null else gender },
                                    label = { Text(gender) },
                                    colors = posFilterChipColors(),
                                    border = posFilterChipBorder(selected = selected),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("t07_filter_gender_${gender.lowercase()}")
                                )
                            }
                        }
                    }
                }

                if (availableFamilies.isNotEmpty()) {
                    FilterSectionBlock(title = "Keluarga Aroma") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val allFamilies = draftFamily == null
                            FilterChip(
                                selected = allFamilies,
                                onClick = { draftFamily = null },
                                label = { Text("Semua Aroma") },
                                colors = posFilterChipColors(),
                                border = posFilterChipBorder(selected = allFamilies),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("t07_filter_family_all")
                            )
                            availableFamilies.forEach { family ->
                                val selected = draftFamily.equals(family, ignoreCase = true)
                                FilterChip(
                                    selected = selected,
                                    onClick = { draftFamily = if (selected) null else family },
                                    label = { Text(family) },
                                    colors = posFilterChipColors(),
                                    border = posFilterChipBorder(selected = selected),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("t07_filter_family_${family.lowercase()}")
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
                        draftType = null
                        draftGender = null
                        draftFamily = null
                        draftSort = CatalogSortOption.DEFAULT
                        onResetAllFilters()
                    },
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("t07_filter_reset_button")
                ) {
                    Text(
                        text = "Reset",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                }

                Button(
                    onClick = {
                        onApplyFilters(draftType, draftGender, draftFamily, draftSort)
                        onDismiss()
                    },
                    colors = posPrimaryButtonColors(),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .weight(1.4f)
                        .heightIn(min = 48.dp)
                        .testTag("t07_filter_apply_button")
                ) {
                    Text(
                        text = "Terapkan ($previewCount)",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
