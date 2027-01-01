package com.sumberbarokah.posparfumrefill.presentation.t15

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogMetadataParser
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.t05.T05StatusChip
import com.sumberbarokah.posparfumrefill.presentation.t05.T05SubtleDivider
import com.sumberbarokah.posparfumrefill.presentation.theme.posBrandAccentColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posElevatedSurfaceColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posOutlinedTextFieldColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posPrimaryButtonColors

private val NON_ALNUM_REGEX = Regex("[^a-z0-9]+")

internal fun centralFilterTagSlug(raw: String): String =
    CentralCatalogMetadataParser.normalizeKey(raw)
        .replace(NON_ALNUM_REGEX, "_")
        .trim('_')

private data class ActiveFilterSummaryItem(
    val key: String,
    val label: String,
    val testTag: String,
    val onRemove: () -> Unit
)

@Composable
internal fun ActiveCentralFilterSummary(
    state: T15UiState,
    onRemoveStatus: () -> Unit,
    onRemoveGender: () -> Unit,
    onRemoveTime: (String) -> Unit,
    onRemoveSeason: (String) -> Unit,
    onRemoveFamily: (String) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeItems = remember(
        state.selectedStatusFilter,
        state.selectedGender,
        state.effectiveSelectedTimes,
        state.effectiveSelectedSeasons,
        state.effectiveSelectedFamilies
    ) {
        buildList {
            state.selectedStatusFilter?.let { selected ->
                val label = if (selected) "Dipilih di Toko" else "Belum Dipilih"
                add(
                    ActiveFilterSummaryItem(
                        key = "status",
                        label = label,
                        testTag = "t15_summary_remove_status",
                        onRemove = onRemoveStatus
                    )
                )
            }
            state.selectedGender?.takeIf { it.isNotBlank() }?.let { gender ->
                val label = CentralCatalogMetadataParser.formatDisplayLabel(gender)
                add(
                    ActiveFilterSummaryItem(
                        key = "gender_$gender",
                        label = label,
                        testTag = "t15_summary_remove_gender",
                        onRemove = onRemoveGender
                    )
                )
            }
            state.effectiveSelectedTimes.forEach { time ->
                add(
                    ActiveFilterSummaryItem(
                        key = "time_$time",
                        label = CentralCatalogMetadataParser.formatDisplayLabel(time),
                        testTag = "t15_summary_remove_time_${centralFilterTagSlug(time)}",
                        onRemove = { onRemoveTime(time) }
                    )
                )
            }
            state.effectiveSelectedSeasons.forEach { season ->
                add(
                    ActiveFilterSummaryItem(
                        key = "season_$season",
                        label = CentralCatalogMetadataParser.formatDisplayLabel(season),
                        testTag = "t15_summary_remove_season_${centralFilterTagSlug(season)}",
                        onRemove = { onRemoveSeason(season) }
                    )
                )
            }
            state.effectiveSelectedFamilies.forEach { family ->
                add(
                    ActiveFilterSummaryItem(
                        key = "family_$family",
                        label = CentralCatalogMetadataParser.formatDisplayLabel(family),
                        testTag = "t15_summary_remove_family_${centralFilterTagSlug(family)}",
                        onRemove = { onRemoveFamily(family) }
                    )
                )
            }
        }
    }

    if (activeItems.isEmpty()) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("t15_active_filter_summary"),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Filter aktif (${activeItems.size})",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(
                onClick = onClearAll,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t15_summary_reset_button")
            ) {
                Text(
                    text = "Reset",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                )
            }
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(end = 4.dp)
        ) {
            items(activeItems, key = { it.key }) { item ->
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(start = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(
                            onClick = item.onRemove,
                            modifier = Modifier.testTag(item.testTag)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Hapus filter ${item.label}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CentralCatalogFilterBottomSheet(
    state: T15UiState,
    onApply: (
        selectedStatusFilter: Boolean?,
        selectedGender: String?,
        selectedFamilies: Set<String>,
        selectedSeasons: Set<String>,
        selectedTimes: Set<String>
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var draftStatus by remember { mutableStateOf(state.selectedStatusFilter) }
    var draftGender by remember { mutableStateOf(state.selectedGender) }
    var draftTimes by remember { mutableStateOf(state.effectiveSelectedTimes) }
    var draftSeasons by remember { mutableStateOf(state.effectiveSelectedSeasons) }
    var draftFamilies by remember { mutableStateOf(state.effectiveSelectedFamilies) }
    var familySearchQuery by remember { mutableStateOf("") }

    val draftActiveCount = (if (draftStatus != null) 1 else 0) +
        (if (!draftGender.isNullOrBlank()) 1 else 0) +
        draftTimes.size +
        draftSeasons.size +
        draftFamilies.size

    val filteredFamilyOptions = remember(state.availableFamilies, familySearchQuery) {
        val q = CentralCatalogMetadataParser.normalizeKey(familySearchQuery)
        if (q.isEmpty()) {
            state.availableFamilies
        } else {
            state.availableFamilies.filter {
                CentralCatalogMetadataParser.normalizeKey(it).contains(q)
            }
        }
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
                .testTag("t15_filter_bottom_sheet")
        ) {
            // Header: Judul, jumlah filter aktif, Reset (draft saja), tombol Tutup
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Filter Katalog Pusat",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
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
                    text = if (draftActiveCount > 0) "$draftActiveCount aktif" else "0 aktif",
                    severity = MessageSeverity.INFO,
                    modifier = Modifier.testTag("t15_filter_active_badge")
                )
                TextButton(
                    onClick = {
                        draftStatus = null
                        draftGender = null
                        draftTimes = emptySet()
                        draftSeasons = emptySet()
                        draftFamilies = emptySet()
                        familySearchQuery = ""
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("t15_filter_reset_button")
                ) {
                    Text(
                        text = "Reset",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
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
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Status Pilihan Toko (pilihan tunggal)
                T15FilterGroupSection(
                    title = "Status Pilihan Toko",
                    subtitle = "Pilih satu"
                ) {
                    FilterRadioRow(
                        label = "Semua",
                        selected = draftStatus == null,
                        onClick = { draftStatus = null },
                        testTag = "t15_filter_status_all"
                    )
                    FilterRadioRow(
                        label = "Dipilih di Toko",
                        selected = draftStatus == true,
                        onClick = { draftStatus = true },
                        testTag = "t15_filter_status_selected"
                    )
                    FilterRadioRow(
                        label = "Belum Dipilih",
                        selected = draftStatus == false,
                        onClick = { draftStatus = false },
                        testTag = "t15_filter_status_unselected"
                    )
                }

                T05SubtleDivider()

                // 2. Gender (pilihan tunggal)
                if (state.availableGenders.isNotEmpty()) {
                    T15FilterGroupSection(
                        title = "Gender",
                        subtitle = "Pilih satu"
                    ) {
                        FilterRadioRow(
                            label = "Semua Gender",
                            selected = draftGender == null,
                            onClick = { draftGender = null },
                            testTag = "t15_filter_gender_all"
                        )
                        state.availableGenders.forEach { gender ->
                            val selected = draftGender.equals(gender, ignoreCase = true)
                            FilterRadioRow(
                                label = CentralCatalogMetadataParser.formatDisplayLabel(gender),
                                selected = selected,
                                onClick = { draftGender = gender },
                                testTag = "t15_filter_gender_${centralFilterTagSlug(gender)}"
                            )
                        }
                    }
                    T05SubtleDivider()
                }

                // 3. Waktu Pemakaian (multi-pilihan checkbox, OR)
                if (state.availableTimes.isNotEmpty()) {
                    T15FilterGroupSection(
                        title = "Waktu Pemakaian",
                        subtitle = if (draftTimes.isNotEmpty()) "${draftTimes.size} dipilih" else "Pilih satu atau lebih"
                    ) {
                        FilterCheckboxRow(
                            label = "Semua Waktu",
                            checked = draftTimes.isEmpty(),
                            onToggle = { draftTimes = emptySet() },
                            testTag = "t15_filter_time_all"
                        )
                        state.availableTimes.forEach { time ->
                            val checked = draftTimes.any { it.equals(time, ignoreCase = true) }
                            FilterCheckboxRow(
                                label = CentralCatalogMetadataParser.formatDisplayLabel(time),
                                checked = checked,
                                onToggle = { draftTimes = toggleCaseInsensitive(draftTimes, time) },
                                testTag = "t15_filter_time_${centralFilterTagSlug(time)}"
                            )
                        }
                    }
                    T05SubtleDivider()
                }

                // 4. Rekomendasi Musim (multi-pilihan checkbox, OR)
                if (state.availableSeasons.isNotEmpty()) {
                    T15FilterGroupSection(
                        title = "Rekomendasi Musim",
                        subtitle = if (draftSeasons.isNotEmpty()) "${draftSeasons.size} dipilih" else "Pilih satu atau lebih"
                    ) {
                        FilterCheckboxRow(
                            label = "Semua Musim",
                            checked = draftSeasons.isEmpty(),
                            onToggle = { draftSeasons = emptySet() },
                            testTag = "t15_filter_season_all"
                        )
                        state.availableSeasons.forEach { season ->
                            val checked = draftSeasons.any { it.equals(season, ignoreCase = true) }
                            FilterCheckboxRow(
                                label = CentralCatalogMetadataParser.formatDisplayLabel(season),
                                checked = checked,
                                onToggle = { draftSeasons = toggleCaseInsensitive(draftSeasons, season) },
                                testTag = "t15_filter_season_${centralFilterTagSlug(season)}"
                            )
                        }
                    }
                    T05SubtleDivider()
                }

                // 5. Keluarga Aroma (multi-pilihan checkbox per istilah individual + pencarian istilah)
                if (state.availableFamilies.isNotEmpty()) {
                    T15FilterGroupSection(
                        title = "Keluarga Aroma",
                        subtitle = if (draftFamilies.isNotEmpty()) {
                            "${draftFamilies.size} dari ${state.availableFamilies.size} dipilih"
                        } else {
                            "${state.availableFamilies.size} istilah tersedia"
                        }
                    ) {
                        OutlinedTextField(
                            value = familySearchQuery,
                            onValueChange = { familySearchQuery = it },
                            placeholder = {
                                Text(
                                    text = "Cari istilah keluarga aroma…",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = "Cari istilah keluarga aroma",
                                    tint = posBrandAccentColor(),
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = {
                                if (familySearchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { familySearchQuery = "" },
                                        modifier = Modifier.testTag("t15_filter_family_search_clear")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Bersihkan pencarian istilah aroma"
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            colors = posOutlinedTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                                .testTag("t15_filter_family_search")
                        )

                        FilterCheckboxRow(
                            label = "Semua Aroma",
                            checked = draftFamilies.isEmpty(),
                            onToggle = { draftFamilies = emptySet() },
                            testTag = "t15_filter_family_all"
                        )

                        if (filteredFamilyOptions.isEmpty()) {
                            Text(
                                text = "Tidak ada istilah keluarga aroma yang cocok.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("t15_filter_family_empty_search")
                            )
                        } else {
                            filteredFamilyOptions.forEach { family ->
                                val checked = draftFamilies.any { it.equals(family, ignoreCase = true) }
                                FilterCheckboxRow(
                                    label = CentralCatalogMetadataParser.formatDisplayLabel(family),
                                    checked = checked,
                                    onToggle = { draftFamilies = toggleCaseInsensitive(draftFamilies, family) },
                                    testTag = "t15_filter_family_${centralFilterTagSlug(family)}"
                                )
                            }
                        }
                    }
                }
            }

            T05SubtleDivider()

            // Footer: Tombol Terapkan yang jelas
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Button(
                    onClick = {
                        onApply(draftStatus, draftGender, draftFamilies, draftSeasons, draftTimes)
                        onDismiss()
                    },
                    colors = posPrimaryButtonColors(),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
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

private fun toggleCaseInsensitive(current: Set<String>, target: String): Set<String> {
    val existing = current.firstOrNull { it.equals(target, ignoreCase = true) }
    return if (existing != null) current - existing else current + target
}

@Composable
private fun T15FilterGroupSection(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        content()
    }
}

@Composable
private fun FilterRadioRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 4.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        RadioButton(
            selected = selected,
            onClick = null
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        )
    }
}

@Composable
private fun FilterCheckboxRow(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Checkbox, onClick = onToggle)
            .padding(horizontal = 4.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = null
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        )
    }
}
