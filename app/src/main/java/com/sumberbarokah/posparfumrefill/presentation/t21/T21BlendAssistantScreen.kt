package com.sumberbarokah.posparfumrefill.presentation.t21

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendAromaCandidate
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendAromaFilter
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendAssistantConstants
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendFormulaStatus
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendFormulaVersionRecord
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendSourceType
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerPhoneNormalizer
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerProfileRecord
import com.sumberbarokah.posparfumrefill.domain.knowledge.FragranceKnowledgeContextItem
import com.sumberbarokah.posparfumrefill.domain.knowledge.KnowledgeVerificationStatus
import com.sumberbarokah.posparfumrefill.presentation.t05.T05BannerView
import com.sumberbarokah.posparfumrefill.presentation.theme.PosWarning
import com.sumberbarokah.posparfumrefill.presentation.theme.posElevatedSurfaceColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posErrorInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipBorder
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posInfoSoftContainerColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posOutlinedTextFieldColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posPrimaryButtonColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posSuccessInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posWarningInkColor

@Composable
fun T21BlendAssistantScreen(
    state: T21BlendAssistantUiState,
    isWide: Boolean,
    onSelectPhoneTab: (T21SectionTab) -> Unit,
    onAromaQueryChange: (String) -> Unit,
    onSelectAromaFilter: (BlendAromaFilter) -> Unit,
    onAddAroma: (BlendAromaCandidate) -> Unit,
    onRemoveComponent: (String) -> Unit,
    onUpdateComponentPercentage: (String, String) -> Unit,
    onUpdateFormulaName: (String) -> Unit,
    onUpdateTargetTotalMl: (String) -> Unit,
    onUpdateTestNotes: (String) -> Unit,
    onStartNewDraft: () -> Unit,
    onSaveFormula: () -> Unit,
    onOpenCustomerPicker: () -> Unit,
    onDismissCustomerPicker: () -> Unit,
    onCustomerSearchChange: (String) -> Unit,
    onSelectCustomer: (CustomerProfileRecord?) -> Unit,
    onToggleIncludeArchived: () -> Unit,
    onRefreshFormulas: () -> Unit,
    onSelectFormula: (String) -> Unit,
    onLoadVersionIntoDraft: (BlendFormulaVersionRecord) -> Unit,
    onSetFormulaStatus: (String, BlendFormulaStatus) -> Unit,
    onRefreshAromas: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("t21_blend_assistant_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExperimentalDisclaimerCard()
            CustomerModeSelectorBar(
                selectedCustomer = state.selectedCustomer,
                showSaveRequiresCustomerNotice = state.showSaveRequiresCustomerNotice,
                onOpenCustomerPicker = onOpenCustomerPicker,
                onClearCustomer = { onSelectCustomer(null) }
            )
            state.banner?.let { banner ->
                T05BannerView(banner = banner, onDismiss = onDismissBanner)
            }
        }

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                BlendComposerPane(
                    state = state,
                    onAromaQueryChange = onAromaQueryChange,
                    onSelectAromaFilter = onSelectAromaFilter,
                    onAddAroma = onAddAroma,
                    onRemoveComponent = onRemoveComponent,
                    onUpdateComponentPercentage = onUpdateComponentPercentage,
                    onUpdateFormulaName = onUpdateFormulaName,
                    onUpdateTargetTotalMl = onUpdateTargetTotalMl,
                    onUpdateTestNotes = onUpdateTestNotes,
                    onStartNewDraft = onStartNewDraft,
                    onSaveFormula = onSaveFormula,
                    onRefreshAromas = onRefreshAromas,
                    modifier = Modifier
                        .weight(0.56f)
                        .fillMaxHeight()
                )
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                T21BlendFormulaHistoryPane(
                    state = state,
                    onToggleIncludeArchived = onToggleIncludeArchived,
                    onRefreshFormulas = onRefreshFormulas,
                    onSelectFormula = onSelectFormula,
                    onLoadVersionIntoDraft = onLoadVersionIntoDraft,
                    onSetFormulaStatus = onSetFormulaStatus,
                    modifier = Modifier
                        .weight(0.44f)
                        .fillMaxHeight()
                )
            }
        } else {
            TabRow(selectedTabIndex = state.selectedPhoneTab.ordinal) {
                Tab(
                    selected = state.selectedPhoneTab == T21SectionTab.COMPOSER,
                    onClick = { onSelectPhoneTab(T21SectionTab.COMPOSER) },
                    text = { Text("Racik Aroma") },
                    modifier = Modifier.testTag("t21_tab_composer")
                )
                Tab(
                    selected = state.selectedPhoneTab == T21SectionTab.FORMULAS,
                    onClick = { onSelectPhoneTab(T21SectionTab.FORMULAS) },
                    text = {
                        val count = state.customerFormulas.size
                        Text(if (count > 0) "Formula ($count)" else "Formula")
                    },
                    modifier = Modifier.testTag("t21_tab_formulas")
                )
            }
            when (state.selectedPhoneTab) {
                T21SectionTab.COMPOSER -> {
                    BlendComposerPane(
                        state = state,
                        onAromaQueryChange = onAromaQueryChange,
                        onSelectAromaFilter = onSelectAromaFilter,
                        onAddAroma = onAddAroma,
                        onRemoveComponent = onRemoveComponent,
                        onUpdateComponentPercentage = onUpdateComponentPercentage,
                        onUpdateFormulaName = onUpdateFormulaName,
                        onUpdateTargetTotalMl = onUpdateTargetTotalMl,
                        onUpdateTestNotes = onUpdateTestNotes,
                        onStartNewDraft = onStartNewDraft,
                        onSaveFormula = onSaveFormula,
                        onRefreshAromas = onRefreshAromas,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }

                T21SectionTab.FORMULAS -> {
                    T21BlendFormulaHistoryPane(
                        state = state,
                        onToggleIncludeArchived = onToggleIncludeArchived,
                        onRefreshFormulas = onRefreshFormulas,
                        onSelectFormula = onSelectFormula,
                        onLoadVersionIntoDraft = onLoadVersionIntoDraft,
                        onSetFormulaStatus = onSetFormulaStatus,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }
        }
    }

    if (state.showCustomerPickerDialog) {
        T21CustomerPickerDialog(
            query = state.customerSearchQuery,
            customers = state.customerOptions,
            isLoading = state.isLoadingCustomers,
            selectedCustomerId = state.selectedCustomer?.id,
            onQueryChange = onCustomerSearchChange,
            onSelectCustomer = onSelectCustomer,
            onDismiss = onDismissCustomerPicker
        )
    }
}

@Composable
private fun ExperimentalDisclaimerCard() {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = PosWarning.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, PosWarning.copy(alpha = 0.38f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("t21_disclaimer_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = "Informasi catatan formula eksperimental",
                tint = posWarningInkColor(),
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = BlendAssistantConstants.EXPERIMENTAL_DISCLAIMER,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun CustomerModeSelectorBar(
    selectedCustomer: CustomerProfileRecord?,
    showSaveRequiresCustomerNotice: Boolean,
    onOpenCustomerPicker: () -> Unit,
    onClearCustomer: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (selectedCustomer != null) posInfoSoftContainerColor() else posElevatedSurfaceColor(),
        border = BorderStroke(
            width = 1.dp,
            color = if (showSaveRequiresCustomerNotice) {
                posWarningInkColor()
            } else if (selectedCustomer != null) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("t21_customer_selector_bar")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = null,
                    tint = if (selectedCustomer != null) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (selectedCustomer != null) {
                            "${selectedCustomer.memberNumber} — ${selectedCustomer.name}"
                        } else {
                            "Mode Eksplorasi (Draft Sementara)"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (selectedCustomer != null) {
                            "Formula & riwayat versi tersimpan ke profil pelanggan ini"
                        } else {
                            "Draft tidak tersimpan permanen. Pilih pelanggan aktif untuk menyimpan."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = onOpenCustomerPicker,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("t21_pick_customer_button")
                ) {
                    Text(if (selectedCustomer != null) "Ganti" else "Pilih Pelanggan")
                }
                if (selectedCustomer != null) {
                    IconButton(
                        onClick = onClearCustomer,
                        modifier = Modifier.testTag("t21_clear_customer_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Lepas tautan pelanggan")
                    }
                }
            }
            if (showSaveRequiresCustomerNotice && selectedCustomer == null) {
                Text(
                    text = "Formula tidak dapat disimpan tanpa pelanggan aktif. Ketuk \"Pilih Pelanggan\" di atas.",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = posWarningInkColor(),
                    modifier = Modifier.testTag("t21_save_requires_customer_notice")
                )
            }
        }
    }
}

@Composable
private fun BlendComposerPane(
    state: T21BlendAssistantUiState,
    onAromaQueryChange: (String) -> Unit,
    onSelectAromaFilter: (BlendAromaFilter) -> Unit,
    onAddAroma: (BlendAromaCandidate) -> Unit,
    onRemoveComponent: (String) -> Unit,
    onUpdateComponentPercentage: (String, String) -> Unit,
    onUpdateFormulaName: (String) -> Unit,
    onUpdateTargetTotalMl: (String) -> Unit,
    onUpdateTestNotes: (String) -> Unit,
    onStartNewDraft: () -> Unit,
    onSaveFormula: () -> Unit,
    onRefreshAromas: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("t21_composer_pane"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = posElevatedSurfaceColor(),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("t21_composition_section")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.editingFormulaId != null) {
                                "Edit Draft Versi Baru"
                            } else {
                                "Rancangan Formula Campuran"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        if (state.editingFormulaId != null && state.editingBaseVersionNumber != null) {
                            Text(
                                text = "Berbasis versi v${state.editingBaseVersionNumber} • simpan menambah versi baru",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    if (state.editingFormulaId != null || state.draftComponents.isNotEmpty() || state.formulaNameInput.isNotBlank()) {
                        TextButton(
                            onClick = onStartNewDraft,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t21_new_formula_button")
                        ) {
                            Text("Reset Draf")
                        }
                    }
                }

                OutlinedTextField(
                    value = state.formulaNameInput,
                    onValueChange = onUpdateFormulaName,
                    label = { Text("Nama Formula *") },
                    placeholder = { Text("Mis. Signature Fresh Oud") },
                    singleLine = true,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t21_formula_name_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = state.targetTotalMlRaw,
                        onValueChange = onUpdateTargetTotalMl,
                        label = { Text("Target Total ml (Opsional)") },
                        placeholder = { Text("30") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = posOutlinedTextFieldColors(),
                        modifier = Modifier
                            .weight(0.45f)
                            .testTag("t21_target_ml_input")
                    )
                    OutlinedTextField(
                        value = state.testNotesInput,
                        onValueChange = onUpdateTestNotes,
                        label = { Text("Catatan Uji") },
                        placeholder = { Text("Preferensi top segar") },
                        singleLine = true,
                        colors = posOutlinedTextFieldColors(),
                        modifier = Modifier
                            .weight(0.55f)
                            .testTag("t21_test_notes_input")
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Komposisi Aroma (${state.draftComponents.size})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (state.isCompositionValid) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = posSuccessInkColor(),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = "Total: ${state.liveTotalPercentage}%",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = when {
                                state.isCompositionValid -> posSuccessInkColor()
                                state.liveTotalPercentage > 100 -> posErrorInkColor()
                                else -> posWarningInkColor()
                            },
                            modifier = Modifier.testTag("t21_live_total_percentage")
                        )
                    }
                }

                state.compositionValidationMessage?.let { validationMsg ->
                    Text(
                        text = validationMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.liveTotalPercentage > 100) posErrorInkColor() else posWarningInkColor(),
                        modifier = Modifier.testTag("t21_composition_validation")
                    )
                }

                if (state.draftComponents.isEmpty()) {
                    Text(
                        text = "Belum ada aroma dipilih. Cari dan tambahkan minimal 2 aroma dari daftar di bawah.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("t21_draft_empty_state")
                    )
                } else {
                    state.draftComponents.forEachIndexed { index, item ->
                        DraftComponentRowCard(
                            index = index,
                            item = item,
                            allocatedMl = state.liveAllocationsByKey[item.identityKey],
                            rawMaterialContexts = state.rawMaterialContextByKey[item.identityKey].orEmpty(),
                            onPercentageChange = { raw -> onUpdateComponentPercentage(item.identityKey, raw) },
                            onRemove = { onRemoveComponent(item.identityKey) }
                        )
                    }
                }

                Button(
                    onClick = onSaveFormula,
                    enabled = !state.isSubmitting && state.isCompositionValid,
                    colors = posPrimaryButtonColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("t21_save_formula_button")
                ) {
                    Text(
                        text = when {
                            state.isSubmitting -> "Menyimpan..."
                            state.editingFormulaId != null -> "Simpan Versi Baru"
                            else -> "Simpan Formula ke Pelanggan"
                        }
                    )
                }
            }
        }

        Surface(
            shape = MaterialTheme.shapes.large,
            color = posElevatedSurfaceColor(),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("t21_aroma_search_section")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Cari Aroma Katalog",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    IconButton(
                        onClick = onRefreshAromas,
                        modifier = Modifier.testTag("t21_refresh_aromas_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Muat ulang daftar aroma")
                    }
                }

                OutlinedTextField(
                    value = state.aromaQuery,
                    onValueChange = onAromaQueryChange,
                    label = { Text("Cari nama parfum, brand, atau notes") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = if (state.aromaQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { onAromaQueryChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Kosongkan pencarian aroma")
                            }
                        }
                    } else null,
                    singleLine = true,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t21_aroma_search_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        Triple(BlendAromaFilter.ALL, "Semua", "t21_filter_all"),
                        Triple(BlendAromaFilter.LOCAL_PRODUCT, "Lokal", "t21_filter_local"),
                        Triple(BlendAromaFilter.CENTRAL_CATALOG, "Katalog Pusat", "t21_filter_central")
                    ).forEach { (filter, label, tag) ->
                        val selected = state.aromaFilter == filter
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectAromaFilter(filter) },
                            colors = posFilterChipColors(),
                            border = posFilterChipBorder(selected = selected, enabled = true),
                            label = { Text(label) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag(tag)
                        )
                    }
                }

                state.centralCatalogNotice?.let { notice ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("t21_central_notice")
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = notice,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (state.isLoadingAromas) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.testTag("t21_aroma_loading"))
                    }
                } else if (state.aromaCandidates.isEmpty()) {
                    Text(
                        text = if (state.aromaQuery.isNotBlank()) {
                            "Tidak ada aroma yang cocok dengan \"${state.aromaQuery}\"."
                        } else {
                            "Belum ada aroma aktif tersedia pada sumber yang dipilih."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("t21_aroma_empty")
                    )
                } else {
                    val selectedKeys = state.draftComponents.map { it.identityKey }.toSet()
                    state.aromaCandidates.forEachIndexed { index, candidate ->
                        AromaCandidateCard(
                            index = index,
                            candidate = candidate,
                            alreadySelected = candidate.identityKey in selectedKeys,
                            onAdd = { onAddAroma(candidate) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DraftComponentRowCard(
    index: Int,
    item: T21DraftComponentUi,
    allocatedMl: Int?,
    rawMaterialContexts: List<FragranceKnowledgeContextItem>,
    onPercentageChange: (String) -> Unit,
    onRemove: () -> Unit
) {
    val candidate = item.candidate
    val sourceLabel = if (candidate.sourceType == BlendSourceType.CENTRAL_CATALOG) {
        "Katalog Pusat"
    } else {
        "Lokal"
    }
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("t21_component_card_$index")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${index + 1}. ${candidate.aromaName}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = listOfNotNull(sourceLabel, candidate.brand, candidate.fragranceFamily)
                            .joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (allocatedMl != null) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = posInfoSoftContainerColor()
                    ) {
                        Text(
                            text = "$allocatedMl ml",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("t21_component_ml_$index")
                        )
                    }
                }
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.testTag("t21_component_remove_$index")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Hapus aroma ${candidate.aromaName}",
                        tint = posErrorInkColor()
                    )
                }
            }

            if (candidate.hasAnyNotes) {
                AromaNotesBlock(candidate = candidate)
            }

            if (rawMaterialContexts.isNotEmpty()) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t21_iff_context_$index")
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Konteks Bahan Baku (IFF 14th Edition • bukan notes produk)",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        rawMaterialContexts.forEach { ctx ->
                            val meta = listOfNotNull(
                                ctx.ingredientName,
                                ctx.odorFamily,
                                ctx.locator?.let { "Loc: $it" },
                                if (ctx.verificationStatus == KnowledgeVerificationStatus.CONFLICT) {
                                    "KONFLIK"
                                } else if (ctx.verificationStatus == KnowledgeVerificationStatus.INCOMPLETE) {
                                    "TIDAK LENGKAP"
                                } else {
                                    ctx.verificationStatus.name
                                }
                            ).joinToString(" • ")
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = item.percentageRaw,
                onValueChange = onPercentageChange,
                label = { Text("Persentase (%) *") },
                placeholder = { Text("1–100") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = posOutlinedTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("t21_component_pct_$index")
            )
        }
    }
}

@Composable
private fun AromaCandidateCard(
    index: Int,
    candidate: BlendAromaCandidate,
    alreadySelected: Boolean,
    onAdd: () -> Unit
) {
    val sourceLabel = if (candidate.sourceType == BlendSourceType.CENTRAL_CATALOG) {
        "Katalog Pusat"
    } else {
        "Katalog Lokal"
    }
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("t21_aroma_candidate_$index")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = candidate.aromaName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = listOfNotNull(sourceLabel, candidate.brand, candidate.fragranceFamily)
                        .joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                if (candidate.hasAnyNotes) {
                    AromaNotesBlock(candidate = candidate)
                } else {
                    Text(
                        text = "Notes aroma belum dilengkapi",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedButton(
                onClick = onAdd,
                enabled = !alreadySelected,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t21_add_aroma_$index")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (alreadySelected) "Dipilih" else "Tambah")
            }
        }
    }
}

@Composable
private fun AromaNotesBlock(candidate: BlendAromaCandidate) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        candidate.topNotes?.let {
            Text(
                text = "Top: $it",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        candidate.middleNotes?.let {
            Text(
                text = "Middle: $it",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        candidate.baseNotes?.let {
            Text(
                text = "Base: $it",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        candidate.overallNotes?.let {
            Text(
                text = "Overall: $it",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun T21CustomerPickerDialog(
    query: String,
    customers: List<CustomerProfileRecord>,
    isLoading: Boolean,
    selectedCustomerId: String?,
    onQueryChange: (String) -> Unit,
    onSelectCustomer: (CustomerProfileRecord?) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("t21_customer_picker_dialog"),
        title = { Text("Pilih Pelanggan Aktif") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    label = { Text("Cari CST, nama, atau WhatsApp") },
                    singleLine = true,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t21_customer_picker_search")
                )

                OutlinedButton(
                    onClick = { onSelectCustomer(null) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("t21_customer_pick_guest")
                ) {
                    Text("Mode Eksplorasi (Tanpa Pelanggan)")
                }

                if (isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else if (customers.isEmpty()) {
                    Text(
                        text = "Tidak ada pelanggan aktif yang cocok.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(customers, key = { it.id }) { customer ->
                            val isSelected = customer.id == selectedCustomerId
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = if (isSelected) {
                                    posInfoSoftContainerColor()
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable { onSelectCustomer(customer) }
                                    .testTag("t21_customer_pick_${customer.memberNumber}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "${customer.memberNumber} — ${customer.name}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    Text(
                                        text = customer.normalizedPhone?.let(CustomerPhoneNormalizer::formatForDisplay)
                                            ?: "Tanpa WhatsApp",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup")
            }
        }
    )
}
