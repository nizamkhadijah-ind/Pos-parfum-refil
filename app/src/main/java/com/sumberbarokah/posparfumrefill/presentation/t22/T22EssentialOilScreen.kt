package com.sumberbarokah.posparfumrefill.presentation.t22

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilConstants
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilFormulaComponentSnapshot
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilFormulaDetail
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilFormulaSummary
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilFormulaType
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilFormulaVersionRecord
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilIngredientDetail
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilIngredientSummary
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilRecordStatus
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilSafetyReferenceRecord
import com.sumberbarokah.posparfumrefill.domain.essentialoil.EssentialOilSourceType
import com.sumberbarokah.posparfumrefill.domain.essentialoil.ExposureContext
import com.sumberbarokah.posparfumrefill.domain.essentialoil.IngredientSafetySummaryStatus
import com.sumberbarokah.posparfumrefill.domain.essentialoil.SafetyReviewStatus
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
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
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val T22_TIMESTAMP_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern(
    "dd MMM yyyy, HH:mm",
    Locale.Builder().setLanguage("id").setRegion("ID").build()
)

@Composable
fun T22EssentialOilRoute(
    viewModel: T22EssentialOilViewModel,
    state: T22EssentialOilUiState,
    isWide: Boolean,
    modifier: Modifier = Modifier
) {
    T22EssentialOilScreen(
        state = state,
        isWide = isWide,
        onToggleModuleEnabled = viewModel::setModuleEnabled,
        onSelectTab = viewModel::selectTab,
        onIngredientQueryChange = viewModel::updateIngredientQuery,
        onSelectIngredientStatusFilter = viewModel::selectIngredientStatusFilter,
        onRefreshIngredients = viewModel::loadIngredients,
        onSelectIngredient = viewModel::openIngredientDetail,
        onOpenCreateIngredient = viewModel::openCreateIngredientDialog,
        onOpenEditIngredient = viewModel::openEditIngredientDialog,
        onUpdateIngredientForm = viewModel::updateIngredientForm,
        onSubmitIngredientForm = viewModel::submitIngredientForm,
        onDismissIngredientForm = viewModel::dismissIngredientDialog,
        onOpenAddReference = viewModel::openAddReferenceDialog,
        onOpenEditReference = viewModel::openEditReferenceDialog,
        onUpdateReferenceForm = viewModel::updateReferenceForm,
        onSubmitReferenceForm = viewModel::submitReferenceForm,
        onDismissReferenceForm = viewModel::dismissReferenceDialog,
        onSelectFormulaType = viewModel::selectFormulaType,
        onUpdateFormulaName = viewModel::updateFormulaName,
        onUpdateIntendedPurpose = viewModel::updateIntendedPurpose,
        onSelectExposureContext = viewModel::selectExposureContext,
        onUpdateTargetTotalMl = viewModel::updateTargetTotalMl,
        onUpdateFormulaNotes = viewModel::updateFormulaNotes,
        onUpdateTestNotes = viewModel::updateTestNotes,
        onAddIngredientToDraft = viewModel::addIngredientToDraft,
        onRemoveDraftComponent = viewModel::removeDraftComponent,
        onUpdateComponentPercentage = viewModel::updateDraftComponentPercentage,
        onMoveComponentUp = viewModel::moveDraftComponentUp,
        onMoveComponentDown = viewModel::moveDraftComponentDown,
        onStartNewDraft = viewModel::startNewFormulaDraft,
        onSaveFormula = viewModel::saveFormula,
        onPrepareAiContextPreview = viewModel::prepareAiContextBoundaryPreview,
        onFormulaQueryChange = viewModel::updateFormulaQuery,
        onSelectFormulaStatusFilter = viewModel::selectFormulaStatusFilter,
        onRefreshFormulas = viewModel::loadFormulas,
        onSelectFormula = viewModel::openFormulaDetail,
        onLoadVersionIntoDraft = viewModel::loadVersionIntoDraft,
        onSetFormulaStatus = viewModel::setFormulaStatus,
        onDismissBanner = viewModel::clearBanner,
        modifier = modifier
    )
}

@Composable
fun T22EssentialOilScreen(
    state: T22EssentialOilUiState,
    isWide: Boolean,
    onToggleModuleEnabled: (Boolean) -> Unit,
    onSelectTab: (T22WorkspaceTab) -> Unit,
    onIngredientQueryChange: (String) -> Unit,
    onSelectIngredientStatusFilter: (EssentialOilRecordStatus?) -> Unit,
    onRefreshIngredients: () -> Unit,
    onSelectIngredient: (String) -> Unit,
    onOpenCreateIngredient: () -> Unit,
    onOpenEditIngredient: (EssentialOilIngredientSummary) -> Unit,
    onUpdateIngredientForm: ((T22IngredientFormState) -> T22IngredientFormState) -> Unit,
    onSubmitIngredientForm: () -> Unit,
    onDismissIngredientForm: () -> Unit,
    onOpenAddReference: (EssentialOilIngredientSummary) -> Unit,
    onOpenEditReference: (String, EssentialOilSafetyReferenceRecord) -> Unit,
    onUpdateReferenceForm: ((T22ReferenceFormState) -> T22ReferenceFormState) -> Unit,
    onSubmitReferenceForm: () -> Unit,
    onDismissReferenceForm: () -> Unit,
    onSelectFormulaType: (EssentialOilFormulaType) -> Unit,
    onUpdateFormulaName: (String) -> Unit,
    onUpdateIntendedPurpose: (String) -> Unit,
    onSelectExposureContext: (ExposureContext) -> Unit,
    onUpdateTargetTotalMl: (String) -> Unit,
    onUpdateFormulaNotes: (String) -> Unit,
    onUpdateTestNotes: (String) -> Unit,
    onAddIngredientToDraft: (EssentialOilIngredientSummary) -> Unit,
    onRemoveDraftComponent: (String) -> Unit,
    onUpdateComponentPercentage: (String, String) -> Unit,
    onMoveComponentUp: (String) -> Unit,
    onMoveComponentDown: (String) -> Unit,
    onStartNewDraft: () -> Unit,
    onSaveFormula: () -> Unit,
    onPrepareAiContextPreview: () -> Unit,
    onFormulaQueryChange: (String) -> Unit,
    onSelectFormulaStatusFilter: (EssentialOilRecordStatus?) -> Unit,
    onRefreshFormulas: () -> Unit,
    onSelectFormula: (String) -> Unit,
    onLoadVersionIntoDraft: (EssentialOilFormulaVersionRecord) -> Unit,
    onSetFormulaStatus: (String, EssentialOilRecordStatus) -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (state.session.role != UserRole.OWNER) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp)
                .testTag("t22_owner_only_locked"),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = posElevatedSurfaceColor(),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Akses khusus OWNER",
                        tint = posWarningInkColor(),
                        modifier = Modifier.size(32.dp)
                    )
                    Text(
                        text = "Modul Asisten Essential Oil khusus OWNER",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Akun Kasir tidak memiliki izin melihat atau mengubah data Essential Oil.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("t22_essential_oil_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ModuleHeaderCard(
                moduleEnabled = state.moduleEnabled,
                isSubmitting = state.isSubmitting,
                onToggleModuleEnabled = onToggleModuleEnabled
            )

            NonDismissableBoundaryBanner(
                cloudAiNotice = state.moduleStatus.cloudAiNotice
            )

            state.banner?.let { banner ->
                T05BannerView(banner = banner, onDismiss = onDismissBanner)
            }
        }

        if (state.isLoadingModuleStatus) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(modifier = Modifier.testTag("t22_module_loading"))
            }
        } else if (!state.moduleEnabled) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = posElevatedSurfaceColor(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t22_module_disabled_card")
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Modul Essential Oil Belum Diaktifkan",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Aktifkan modul khusus OWNER ini untuk mengelola master bahan essential oil, referensi keselamatan eksternal, serta formula eksperimental Blending & Layering.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { onToggleModuleEnabled(true) },
                            enabled = !state.isSubmitting,
                            colors = posPrimaryButtonColors(),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t22_enable_module_button")
                        ) {
                            Text("Aktifkan Modul Essential Oil")
                        }
                    }
                }
            }
        } else {
            TabRow(selectedTabIndex = state.selectedTab.ordinal) {
                Tab(
                    selected = state.selectedTab == T22WorkspaceTab.INGREDIENTS,
                    onClick = { onSelectTab(T22WorkspaceTab.INGREDIENTS) },
                    text = { Text(T22WorkspaceTab.INGREDIENTS.label) },
                    modifier = Modifier.testTag("t22_tab_ingredients")
                )
                Tab(
                    selected = state.selectedTab == T22WorkspaceTab.BUILDER,
                    onClick = { onSelectTab(T22WorkspaceTab.BUILDER) },
                    text = { Text(T22WorkspaceTab.BUILDER.label) },
                    modifier = Modifier.testTag("t22_tab_builder")
                )
                Tab(
                    selected = state.selectedTab == T22WorkspaceTab.FORMULAS,
                    onClick = { onSelectTab(T22WorkspaceTab.FORMULAS) },
                    text = {
                        val count = state.formulas.size
                        Text(if (count > 0) "Riwayat ($count)" else T22WorkspaceTab.FORMULAS.label)
                    },
                    modifier = Modifier.testTag("t22_tab_formulas")
                )
            }

            when (state.selectedTab) {
                T22WorkspaceTab.INGREDIENTS -> {
                    IngredientsWorkspace(
                        state = state,
                        isWide = isWide,
                        onQueryChange = onIngredientQueryChange,
                        onSelectStatusFilter = onSelectIngredientStatusFilter,
                        onRefresh = onRefreshIngredients,
                        onSelectIngredient = onSelectIngredient,
                        onOpenCreate = onOpenCreateIngredient,
                        onOpenEdit = onOpenEditIngredient,
                        onOpenAddReference = onOpenAddReference,
                        onOpenEditReference = onOpenEditReference,
                        onUseInDraft = { summary ->
                            onAddIngredientToDraft(summary)
                            onSelectTab(T22WorkspaceTab.BUILDER)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }

                T22WorkspaceTab.BUILDER -> {
                    FormulaBuilderWorkspace(
                        state = state,
                        isWide = isWide,
                        onSelectFormulaType = onSelectFormulaType,
                        onUpdateFormulaName = onUpdateFormulaName,
                        onUpdateIntendedPurpose = onUpdateIntendedPurpose,
                        onSelectExposureContext = onSelectExposureContext,
                        onUpdateTargetTotalMl = onUpdateTargetTotalMl,
                        onUpdateFormulaNotes = onUpdateFormulaNotes,
                        onUpdateTestNotes = onUpdateTestNotes,
                        onAddIngredientToDraft = onAddIngredientToDraft,
                        onRemoveDraftComponent = onRemoveDraftComponent,
                        onUpdateComponentPercentage = onUpdateComponentPercentage,
                        onMoveComponentUp = onMoveComponentUp,
                        onMoveComponentDown = onMoveComponentDown,
                        onStartNewDraft = onStartNewDraft,
                        onSaveFormula = onSaveFormula,
                        onPrepareAiContextPreview = onPrepareAiContextPreview,
                        onOpenIngredientsTab = { onSelectTab(T22WorkspaceTab.INGREDIENTS) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }

                T22WorkspaceTab.FORMULAS -> {
                    FormulaHistoryWorkspace(
                        state = state,
                        isWide = isWide,
                        onQueryChange = onFormulaQueryChange,
                        onSelectStatusFilter = onSelectFormulaStatusFilter,
                        onRefresh = onRefreshFormulas,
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

    state.ingredientForm?.let { form ->
        T22IngredientFormDialog(
            form = form,
            isSubmitting = state.isSubmitting,
            onUpdateForm = onUpdateIngredientForm,
            onSubmit = onSubmitIngredientForm,
            onDismiss = onDismissIngredientForm
        )
    }

    state.referenceForm?.let { form ->
        T22SafetyReferenceDialog(
            form = form,
            isSubmitting = state.isSubmitting,
            onUpdateForm = onUpdateReferenceForm,
            onSubmit = onSubmitReferenceForm,
            onDismiss = onDismissReferenceForm
        )
    }
}

@Composable
private fun ModuleHeaderCard(
    moduleEnabled: Boolean,
    isSubmitting: Boolean,
    onToggleModuleEnabled: (Boolean) -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = posElevatedSurfaceColor(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("t22_module_header_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Asisten Essential Oil (Khusus OWNER)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = if (moduleEnabled) {
                        "Aktif • Terpisah dari katalog, resep refill, stok, & kasir POS"
                    } else {
                        "Nonaktif • Tersembunyi bagi kasir dan terkunci"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = moduleEnabled,
                onCheckedChange = { checked -> if (!isSubmitting) onToggleModuleEnabled(checked) },
                enabled = !isSubmitting,
                modifier = Modifier.testTag("t22_module_toggle_switch")
            )
        }
    }
}

@Composable
private fun NonDismissableBoundaryBanner(cloudAiNotice: String) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = PosWarning.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, PosWarning.copy(alpha = 0.42f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("t22_boundary_notice_card")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = "Batasan eksperimental dan tinjauan OWNER",
                    tint = posWarningInkColor(),
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = EssentialOilConstants.EXPERIMENTAL_DISCLAIMER,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = cloudAiNotice,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun IngredientsWorkspace(
    state: T22EssentialOilUiState,
    isWide: Boolean,
    onQueryChange: (String) -> Unit,
    onSelectStatusFilter: (EssentialOilRecordStatus?) -> Unit,
    onRefresh: () -> Unit,
    onSelectIngredient: (String) -> Unit,
    onOpenCreate: () -> Unit,
    onOpenEdit: (EssentialOilIngredientSummary) -> Unit,
    onOpenAddReference: (EssentialOilIngredientSummary) -> Unit,
    onOpenEditReference: (String, EssentialOilSafetyReferenceRecord) -> Unit,
    onUseInDraft: (EssentialOilIngredientSummary) -> Unit,
    modifier: Modifier = Modifier
) {
    if (isWide) {
        Row(modifier = modifier) {
            IngredientsListPane(
                state = state,
                onQueryChange = onQueryChange,
                onSelectStatusFilter = onSelectStatusFilter,
                onRefresh = onRefresh,
                onSelectIngredient = onSelectIngredient,
                onOpenCreate = onOpenCreate,
                modifier = Modifier
                    .weight(0.46f)
                    .fillMaxHeight()
            )
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            IngredientDetailPane(
                detail = state.selectedIngredientDetail,
                isLoading = state.isLoadingIngredientDetail,
                onOpenEdit = onOpenEdit,
                onOpenAddReference = onOpenAddReference,
                onOpenEditReference = onOpenEditReference,
                onUseInDraft = onUseInDraft,
                modifier = Modifier
                    .weight(0.54f)
                    .fillMaxHeight()
            )
        }
    } else {
        Column(
            modifier = modifier
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp)
        ) {
            IngredientsListPane(
                state = state,
                onQueryChange = onQueryChange,
                onSelectStatusFilter = onSelectStatusFilter,
                onRefresh = onRefresh,
                onSelectIngredient = onSelectIngredient,
                onOpenCreate = onOpenCreate,
                scrollable = false,
                modifier = Modifier.fillMaxWidth()
            )
            state.selectedIngredientDetail?.let {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                IngredientDetailPane(
                    detail = it,
                    isLoading = state.isLoadingIngredientDetail,
                    onOpenEdit = onOpenEdit,
                    onOpenAddReference = onOpenAddReference,
                    onOpenEditReference = onOpenEditReference,
                    onUseInDraft = onUseInDraft,
                    scrollable = false,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun IngredientsListPane(
    state: T22EssentialOilUiState,
    onQueryChange: (String) -> Unit,
    onSelectStatusFilter: (EssentialOilRecordStatus?) -> Unit,
    onRefresh: () -> Unit,
    onSelectIngredient: (String) -> Unit,
    onOpenCreate: () -> Unit,
    modifier: Modifier = Modifier,
    scrollable: Boolean = true
) {
    val containerModifier = if (scrollable) {
        modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    } else {
        modifier.padding(16.dp)
    }

    Column(
        modifier = containerModifier.testTag("t22_ingredients_pane"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Master Bahan Essential Oil",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onRefresh,
                modifier = Modifier.testTag("t22_refresh_ingredients_button")
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Muat ulang bahan essential oil")
            }
            Button(
                onClick = onOpenCreate,
                colors = posPrimaryButtonColors(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t22_add_ingredient_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Tambah Bahan")
            }
        }

        OutlinedTextField(
            value = state.ingredientQuery,
            onValueChange = onQueryChange,
            label = { Text("Cari nama umum, botani, INCI, atau sinonim") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = if (state.ingredientQuery.isNotEmpty()) {
                {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Kosongkan pencarian bahan")
                    }
                }
            } else null,
            singleLine = true,
            colors = posOutlinedTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("t22_ingredient_search_input")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                Triple(null, "Semua", "t22_ing_filter_all"),
                Triple(EssentialOilRecordStatus.ACTIVE, "Aktif", "t22_ing_filter_active"),
                Triple(EssentialOilRecordStatus.ARCHIVED, "Arsip", "t22_ing_filter_archived")
            ).forEach { (filterStatus, label, tag) ->
                val selected = state.ingredientStatusFilter == filterStatus
                FilterChip(
                    selected = selected,
                    onClick = { onSelectStatusFilter(filterStatus) },
                    colors = posFilterChipColors(),
                    border = posFilterChipBorder(selected = selected, enabled = true),
                    label = { Text(label) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag(tag)
                )
            }
        }

        if (state.isLoadingIngredients) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(modifier = Modifier.testTag("t22_ingredients_loading"))
            }
        } else if (state.ingredients.isEmpty()) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("t22_ingredients_empty")
            ) {
                Text(
                    text = if (state.ingredientQuery.isNotBlank()) {
                        "Tidak ada bahan yang cocok dengan \"${state.ingredientQuery}\"."
                    } else {
                        "Belum ada bahan essential oil. Ketuk \"Tambah Bahan\" untuk mulai mencatat."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            state.ingredients.forEach { item ->
                val selected = state.selectedIngredientDetail?.ingredient?.id == item.id
                IngredientSummaryCard(
                    item = item,
                    selected = selected,
                    onClick = { onSelectIngredient(item.id) }
                )
            }
        }
    }
}

@Composable
private fun IngredientSummaryCard(
    item: EssentialOilIngredientSummary,
    selected: Boolean,
    onClick: () -> Unit
) {
    val isArchived = item.status == EssentialOilRecordStatus.ARCHIVED
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f) else posElevatedSurfaceColor(),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .testTag("t22_ingredient_card_${item.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.commonName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isArchived) "ARSIP" else "AKTIF",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (isArchived) posWarningInkColor() else posSuccessInkColor()
                )
            }

            val botanicalLine = listOfNotNull(
                item.botanicalName?.let { "Botani: $it" },
                item.inciName?.let { "INCI: $it" }
            ).joinToString(" • ")
            Text(
                text = botanicalLine.ifBlank { "Identitas botani/INCI belum dilengkapi" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            SafetySummaryPill(
                status = item.safetyAssessment.summaryStatus,
                referenceCount = item.safetyAssessment.referenceCount,
                modifier = Modifier.testTag("t22_ingredient_safety_badge_${item.id}")
            )
        }
    }
}

@Composable
private fun SafetySummaryPill(
    status: IngredientSafetySummaryStatus,
    referenceCount: Int,
    modifier: Modifier = Modifier
) {
    val isReviewed = status == IngredientSafetySummaryStatus.OWNER_REVIEWED_NOT_CERTIFIED
    val tint = when (status) {
        IngredientSafetySummaryStatus.CONFLICT -> posErrorInkColor()
        IngredientSafetySummaryStatus.OWNER_REVIEWED_NOT_CERTIFIED -> MaterialTheme.colorScheme.primary
        else -> posWarningInkColor()
    }
    val text = if (isReviewed) {
        "${EssentialOilConstants.REVIEWED_NON_CERTIFICATION_LABEL} ($referenceCount ref)"
    } else {
        "${status.displayLabel} ($referenceCount ref)"
    }
    Surface(
        shape = MaterialTheme.shapes.small,
        color = tint.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.36f)),
        modifier = modifier
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = tint,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun IngredientDetailPane(
    detail: EssentialOilIngredientDetail?,
    isLoading: Boolean,
    onOpenEdit: (EssentialOilIngredientSummary) -> Unit,
    onOpenAddReference: (EssentialOilIngredientSummary) -> Unit,
    onOpenEditReference: (String, EssentialOilSafetyReferenceRecord) -> Unit,
    onUseInDraft: (EssentialOilIngredientSummary) -> Unit,
    modifier: Modifier = Modifier,
    scrollable: Boolean = true
) {
    val containerModifier = if (scrollable) {
        modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    } else {
        modifier.padding(16.dp)
    }

    if (isLoading) {
        Box(
            modifier = containerModifier,
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
        return
    }

    if (detail == null) {
        Box(
            modifier = containerModifier,
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Pilih salah satu bahan essential oil untuk melihat identitas lengkap dan referensi keselamatannya.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
        return
    }

    val item = detail.ingredient
    val assessment = item.safetyAssessment

    Column(
        modifier = containerModifier.testTag("t22_ingredient_detail_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = posElevatedSurfaceColor(),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.commonName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Status: ${if (item.status == EssentialOilRecordStatus.ACTIVE) "Aktif" else "Arsip"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = { onOpenEdit(item) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("t22_edit_ingredient_button")
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Edit")
                    }
                }

                SafetySummaryPill(
                    status = assessment.summaryStatus,
                    referenceCount = assessment.referenceCount
                )

                if (assessment.hasWarning) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = PosWarning.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, posWarningInkColor()),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("t22_ingredient_warning_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Warning,
                                    contentDescription = "Peringatan referensi keselamatan",
                                    tint = posWarningInkColor(),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "${EssentialOilConstants.UNVERIFIED_NOTICE_PREFIX}: Periksa Referensi Bahan",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = posWarningInkColor()
                                )
                            }
                            assessment.warnings.forEach { warn ->
                                Text(
                                    text = "• $warn",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                MetadataRow("Nama Botani", item.botanicalName)
                MetadataRow("Nama INCI", item.inciName)
                MetadataRow("Sinonim", item.synonyms)
                MetadataRow("Asal / Origin", item.originInfo)
                MetadataRow("Bagian Tanaman", item.plantPart)
                MetadataRow("Metode Ekstraksi", item.extractionMethod)
                MetadataRow("Karakter Aroma", item.aromaCharacter)
                MetadataRow("Supplier", item.supplierName)
                MetadataRow("Brand", item.brandName)
                MetadataRow("Catatan Bahan", item.ingredientNotes)

                if (item.status == EssentialOilRecordStatus.ACTIVE) {
                    Button(
                        onClick = { onUseInDraft(item) },
                        colors = posPrimaryButtonColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("t22_use_ingredient_in_draft_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tambahkan ke Susun Formula")
                    }
                }
            }
        }

        Surface(
            shape = MaterialTheme.shapes.large,
            color = posElevatedSurfaceColor(),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("t22_references_section")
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
                            text = "Referensi Keselamatan Eksternal",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Sumber SDS/Dokumen Teknis/Standar Resmi (bukan katalog IFF)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = { onOpenAddReference(item) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("t22_add_reference_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Referensi")
                    }
                }

                if (detail.references.isEmpty()) {
                    Text(
                        text = "Belum ada referensi keselamatan tercatat. Bahan akan ditandai Tanpa Referensi saat disusun.",
                        style = MaterialTheme.typography.bodySmall,
                        color = posWarningInkColor(),
                        modifier = Modifier.testTag("t22_references_empty")
                    )
                } else {
                    detail.references.forEach { ref ->
                        SafetyReferenceCard(
                            reference = ref,
                            onEdit = { onOpenEditReference(item.commonName, ref) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetadataRow(label: String, value: String?) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.38f)
        )
        Text(
            text = value?.takeIf { it.isNotBlank() } ?: "— (Belum diisi)",
            style = MaterialTheme.typography.bodySmall,
            color = if (value.isNullOrBlank()) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            modifier = Modifier.weight(0.62f)
        )
    }
}

@Composable
private fun SafetyReferenceCard(
    reference: EssentialOilSafetyReferenceRecord,
    onEdit: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("t22_reference_card_${reference.id}")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = reference.documentTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text = "${reference.sourceType.displayLabel} • ${reference.publisherName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("t22_edit_reference_${reference.id}")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit referensi ${reference.documentTitle}")
                }
            }

            Text(
                text = "Status: ${reference.reviewStatus.displayLabel}",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = when (reference.reviewStatus) {
                    SafetyReviewStatus.REVIEWED -> MaterialTheme.colorScheme.primary
                    SafetyReviewStatus.CONFLICT -> posErrorInkColor()
                    else -> posWarningInkColor()
                }
            )
            MetadataRow("Versi Dokumen", reference.documentVersion)
            MetadataRow("Locator / Halaman", reference.referenceLocator)
            MetadataRow("URL Sumber", reference.sourceUrl)
            MetadataRow("Catatan Tinjauan", reference.reviewNotes)

            if (reference.completenessWarnings.isNotEmpty()) {
                Text(
                    text = "Kelengkapan: ${reference.completenessWarnings.joinToString("; ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = posWarningInkColor()
                )
            }
        }
    }
}

@Composable
private fun FormulaBuilderWorkspace(
    state: T22EssentialOilUiState,
    isWide: Boolean,
    onSelectFormulaType: (EssentialOilFormulaType) -> Unit,
    onUpdateFormulaName: (String) -> Unit,
    onUpdateIntendedPurpose: (String) -> Unit,
    onSelectExposureContext: (ExposureContext) -> Unit,
    onUpdateTargetTotalMl: (String) -> Unit,
    onUpdateFormulaNotes: (String) -> Unit,
    onUpdateTestNotes: (String) -> Unit,
    onAddIngredientToDraft: (EssentialOilIngredientSummary) -> Unit,
    onRemoveDraftComponent: (String) -> Unit,
    onUpdateComponentPercentage: (String, String) -> Unit,
    onMoveComponentUp: (String) -> Unit,
    onMoveComponentDown: (String) -> Unit,
    onStartNewDraft: () -> Unit,
    onSaveFormula: () -> Unit,
    onPrepareAiContextPreview: () -> Unit,
    onOpenIngredientsTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("t22_builder_pane"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (state.draftSafetyWarnings.isNotEmpty() || state.draftSafetyNoticePreview.isNotBlank()) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = PosWarning.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, posWarningInkColor()),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("t22_draft_safety_warning_banner")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = "Peringatan keselamatan komposisi",
                            tint = posWarningInkColor(),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (state.draftSafetyNoticePreview.isNotBlank()) {
                                state.draftSafetyNoticePreview
                            } else {
                                EssentialOilConstants.UNVERIFIED_NOTICE_PREFIX
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = posWarningInkColor()
                        )
                    }
                    state.draftSafetyWarnings.forEach { warn ->
                        Text(
                            text = "• $warn",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        Surface(
            shape = MaterialTheme.shapes.large,
            color = posElevatedSurfaceColor(),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("t22_formula_editor_card")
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
                                "Susun Versi Baru (v${(state.editingBaseVersionNumber ?: 0) + 1})"
                            } else {
                                "Rancangan Formula Essential Oil"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = if (state.editingFormulaId != null) {
                                "Versi lama tetap immutable • tipe formula terkunci sesuai v1"
                            } else {
                                "Pilih metode Blending (% rasio) atau Layering (urutan langkah)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (state.editingFormulaId != null || state.draftComponents.isNotEmpty() || state.formulaNameInput.isNotBlank()) {
                        TextButton(
                            onClick = onStartNewDraft,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t22_reset_draft_button")
                        ) {
                            Text("Reset Draf")
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        Triple(EssentialOilFormulaType.BLENDING, "Blending (%)", "t22_formula_type_blending"),
                        Triple(EssentialOilFormulaType.LAYERING, "Layering (Urutan)", "t22_formula_type_layering")
                    ).forEach { (type, label, tag) ->
                        val selected = state.formulaType == type
                        FilterChip(
                            selected = selected,
                            enabled = state.editingFormulaId == null,
                            onClick = { onSelectFormulaType(type) },
                            colors = posFilterChipColors(),
                            border = posFilterChipBorder(
                                selected = selected,
                                enabled = state.editingFormulaId == null
                            ),
                            label = { Text(label) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag(tag)
                        )
                    }
                }

                OutlinedTextField(
                    value = state.formulaNameInput,
                    onValueChange = onUpdateFormulaName,
                    label = { Text("Nama Formula *") },
                    placeholder = { Text("Mis. Lavender Bergamot Diffuser") },
                    singleLine = true,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t22_formula_name_input")
                )

                Text(
                    text = "Konteks Paparan",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExposureContext.entries.forEach { ctx ->
                        val selected = state.exposureContext == ctx
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectExposureContext(ctx) },
                            colors = posFilterChipColors(),
                            border = posFilterChipBorder(selected = selected, enabled = true),
                            label = { Text(ctx.displayLabel) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t22_exposure_${ctx.name}")
                        )
                    }
                }

                OutlinedTextField(
                    value = state.intendedPurposeInput,
                    onValueChange = onUpdateIntendedPurpose,
                    label = { Text("Tujuan Eksperimen (Opsional)") },
                    placeholder = { Text("Mis. Eksperimen aroma relaksasi ruangan") },
                    singleLine = true,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t22_intended_purpose_input")
                )

                if (state.formulaType == EssentialOilFormulaType.BLENDING) {
                    OutlinedTextField(
                        value = state.targetTotalMlRaw,
                        onValueChange = onUpdateTargetTotalMl,
                        label = { Text("Target Total Volume ml (Opsional)") },
                        placeholder = { Text("30") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = posOutlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("t22_target_volume_input")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = state.formulaNotesInput,
                        onValueChange = onUpdateFormulaNotes,
                        label = { Text("Catatan Formula") },
                        singleLine = true,
                        colors = posOutlinedTextFieldColors(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("t22_formula_notes_input")
                    )
                    OutlinedTextField(
                        value = state.testNotesInput,
                        onValueChange = onUpdateTestNotes,
                        label = { Text("Catatan Uji") },
                        singleLine = true,
                        colors = posOutlinedTextFieldColors(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("t22_test_notes_input")
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (state.formulaType == EssentialOilFormulaType.BLENDING) {
                            "Komposisi Blending (${state.draftComponents.size})"
                        } else {
                            "Urutan Layering (${state.draftComponents.size})"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    if (state.formulaType == EssentialOilFormulaType.BLENDING) {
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
                                modifier = Modifier.testTag("t22_live_total_percentage")
                            )
                        }
                    }
                }

                state.compositionValidationMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.formulaType == EssentialOilFormulaType.BLENDING && state.liveTotalPercentage > 100) {
                            posErrorInkColor()
                        } else {
                            posWarningInkColor()
                        },
                        modifier = Modifier.testTag("t22_composition_validation_message")
                    )
                }

                if (state.draftComponents.isEmpty()) {
                    Text(
                        text = if (state.formulaType == EssentialOilFormulaType.BLENDING) {
                            "Belum ada bahan dipilih. Pilih minimal 2 bahan berbeda dari daftar di bawah."
                        } else {
                            "Belum ada bahan dipilih. Pilih minimal 1 bahan dari daftar di bawah untuk urutan layering."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("t22_draft_empty_state")
                    )
                } else {
                    state.draftComponents.forEachIndexed { idx, row ->
                        DraftEssentialOilComponentCard(
                            index = idx,
                            totalCount = state.draftComponents.size,
                            formulaType = state.formulaType,
                            row = row,
                            allocatedMl = state.liveAllocationsByIngredientId[row.ingredientId],
                            onPercentageChange = { raw -> onUpdateComponentPercentage(row.ingredientId, raw) },
                            onMoveUp = { onMoveComponentUp(row.ingredientId) },
                            onMoveDown = { onMoveComponentDown(row.ingredientId) },
                            onRemove = { onRemoveDraftComponent(row.ingredientId) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onSaveFormula,
                        enabled = !state.isSubmitting && state.isCompositionValid,
                        colors = posPrimaryButtonColors(),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("t22_save_formula_button")
                    ) {
                        Text(
                            text = when {
                                state.isSubmitting -> "Menyimpan..."
                                state.editingFormulaId != null -> "Simpan Versi Baru"
                                else -> "Simpan Formula"
                            }
                        )
                    }
                    OutlinedButton(
                        onClick = onPrepareAiContextPreview,
                        enabled = !state.isSubmitting && state.draftComponents.isNotEmpty(),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("t22_prepare_ai_context_button")
                    ) {
                        Text("Konteks AI (Offline)")
                    }
                }

                state.aiBoundaryPreview?.let { preview ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = posInfoSoftContainerColor(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("t22_ai_boundary_preview_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Persiapan Konteks AI Gateway (Gateway Belum Aktif)",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = preview.boundaryNotice,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "Bahan disiapkan: ${preview.selectedIngredients.size} item • Konteks: ${preview.exposureContext.displayLabel} • Cloud siap: ${preview.cloudGatewayReady}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        Surface(
            shape = MaterialTheme.shapes.large,
            color = posElevatedSurfaceColor(),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("t22_builder_ingredient_picker_card")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Pilih Bahan Aktif Essential Oil",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    TextButton(
                        onClick = onOpenIngredientsTab,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Kelola Bahan")
                    }
                }

                val activeIngredients = state.ingredients.filter { it.status == EssentialOilRecordStatus.ACTIVE }
                if (activeIngredients.isEmpty()) {
                    Text(
                        text = "Belum ada bahan essential oil aktif. Tambahkan bahan di tab Master Bahan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val selectedIds = state.draftComponents.map { it.ingredientId }.toSet()
                    val columns = if (isWide) 2 else 1
                    activeIngredients.chunked(columns).forEach { chunk ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            chunk.forEach { ing ->
                                val picked = ing.id in selectedIds
                                OutlinedButton(
                                    onClick = { onAddIngredientToDraft(ing) },
                                    enabled = !picked,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("t22_pick_ingredient_${ing.id}")
                                ) {
                                    Text(
                                        text = if (picked) "${ing.commonName} (Dipilih)" else "+ ${ing.commonName}",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (chunk.size < columns) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DraftEssentialOilComponentCard(
    index: Int,
    totalCount: Int,
    formulaType: EssentialOilFormulaType,
    row: T22DraftComponentUi,
    allocatedMl: Int?,
    onPercentageChange: (String) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit
) {
    val item = row.ingredient
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("t22_draft_component_${item.id}")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (formulaType == EssentialOilFormulaType.LAYERING) {
                            "Urutan ${index + 1}. ${item.commonName}"
                        } else {
                            "${index + 1}. ${item.commonName}"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        modifier = if (formulaType == EssentialOilFormulaType.LAYERING) {
                            Modifier.testTag("t22_layer_order_${item.id}")
                        } else {
                            Modifier
                        }
                    )
                    SafetySummaryPill(
                        status = item.safetyAssessment.summaryStatus,
                        referenceCount = item.safetyAssessment.referenceCount
                    )
                }

                if (formulaType == EssentialOilFormulaType.BLENDING && allocatedMl != null) {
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
                                .testTag("t22_component_ml_${item.id}")
                        )
                    }
                }

                if (formulaType == EssentialOilFormulaType.LAYERING) {
                    IconButton(
                        onClick = onMoveUp,
                        enabled = index > 0,
                        modifier = Modifier.testTag("t22_move_up_${item.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = "Naikkan urutan ${item.commonName}"
                        )
                    }
                    IconButton(
                        onClick = onMoveDown,
                        enabled = index < totalCount - 1,
                        modifier = Modifier.testTag("t22_move_down_${item.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Turunkan urutan ${item.commonName}"
                        )
                    }
                }

                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.testTag("t22_remove_component_${item.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Hapus ${item.commonName} dari draft",
                        tint = posErrorInkColor()
                    )
                }
            }

            if (formulaType == EssentialOilFormulaType.BLENDING) {
                OutlinedTextField(
                    value = row.percentageRaw,
                    onValueChange = onPercentageChange,
                    label = { Text("Persentase (%) *") },
                    placeholder = { Text("1–100") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t22_component_pct_${item.id}")
                )
            }
        }
    }
}

@Composable
private fun FormulaHistoryWorkspace(
    state: T22EssentialOilUiState,
    isWide: Boolean,
    onQueryChange: (String) -> Unit,
    onSelectStatusFilter: (EssentialOilRecordStatus?) -> Unit,
    onRefresh: () -> Unit,
    onSelectFormula: (String) -> Unit,
    onLoadVersionIntoDraft: (EssentialOilFormulaVersionRecord) -> Unit,
    onSetFormulaStatus: (String, EssentialOilRecordStatus) -> Unit,
    modifier: Modifier = Modifier
) {
    if (isWide) {
        Row(modifier = modifier) {
            FormulaListPane(
                state = state,
                onQueryChange = onQueryChange,
                onSelectStatusFilter = onSelectStatusFilter,
                onRefresh = onRefresh,
                onSelectFormula = onSelectFormula,
                modifier = Modifier
                    .weight(0.46f)
                    .fillMaxHeight()
            )
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            FormulaDetailPane(
                detail = state.selectedFormulaDetail,
                isLoading = state.isLoadingFormulaDetail,
                isSubmitting = state.isSubmitting,
                onLoadVersionIntoDraft = onLoadVersionIntoDraft,
                onSetFormulaStatus = onSetFormulaStatus,
                modifier = Modifier
                    .weight(0.54f)
                    .fillMaxHeight()
            )
        }
    } else {
        Column(
            modifier = modifier
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp)
        ) {
            FormulaListPane(
                state = state,
                onQueryChange = onQueryChange,
                onSelectStatusFilter = onSelectStatusFilter,
                onRefresh = onRefresh,
                onSelectFormula = onSelectFormula,
                scrollable = false,
                modifier = Modifier.fillMaxWidth()
            )
            state.selectedFormulaDetail?.let { detail ->
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                FormulaDetailPane(
                    detail = detail,
                    isLoading = state.isLoadingFormulaDetail,
                    isSubmitting = state.isSubmitting,
                    onLoadVersionIntoDraft = onLoadVersionIntoDraft,
                    onSetFormulaStatus = onSetFormulaStatus,
                    scrollable = false,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun FormulaListPane(
    state: T22EssentialOilUiState,
    onQueryChange: (String) -> Unit,
    onSelectStatusFilter: (EssentialOilRecordStatus?) -> Unit,
    onRefresh: () -> Unit,
    onSelectFormula: (String) -> Unit,
    modifier: Modifier = Modifier,
    scrollable: Boolean = true
) {
    val containerModifier = if (scrollable) {
        modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    } else {
        modifier.padding(16.dp)
    }

    Column(
        modifier = containerModifier.testTag("t22_formulas_pane"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Riwayat Formula Essential Oil",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onRefresh,
                modifier = Modifier.testTag("t22_refresh_formulas_button")
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Muat ulang formula essential oil")
            }
        }

        OutlinedTextField(
            value = state.formulaQuery,
            onValueChange = onQueryChange,
            label = { Text("Cari nama atau tujuan formula") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = if (state.formulaQuery.isNotEmpty()) {
                {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Kosongkan pencarian formula")
                    }
                }
            } else null,
            singleLine = true,
            colors = posOutlinedTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("t22_formula_search_input")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                Triple(null, "Semua", "t22_formula_filter_all"),
                Triple(EssentialOilRecordStatus.ACTIVE, "Aktif", "t22_formula_filter_active"),
                Triple(EssentialOilRecordStatus.ARCHIVED, "Arsip", "t22_formula_filter_archived")
            ).forEach { (status, label, tag) ->
                val selected = state.formulaStatusFilter == status
                FilterChip(
                    selected = selected,
                    onClick = { onSelectStatusFilter(status) },
                    colors = posFilterChipColors(),
                    border = posFilterChipBorder(selected = selected, enabled = true),
                    label = { Text(label) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag(tag)
                )
            }
        }

        if (state.isLoadingFormulas) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else if (state.formulas.isEmpty()) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("t22_formulas_empty")
            ) {
                Text(
                    text = "Belum ada formula essential oil tersimpan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            state.formulas.forEach { summary ->
                FormulaSummaryCard(
                    summary = summary,
                    selected = state.selectedFormulaDetail?.summary?.id == summary.id,
                    onClick = { onSelectFormula(summary.id) }
                )
            }
        }
    }
}

@Composable
private fun FormulaSummaryCard(
    summary: EssentialOilFormulaSummary,
    selected: Boolean,
    onClick: () -> Unit
) {
    val isArchived = summary.status == EssentialOilRecordStatus.ARCHIVED
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f) else posElevatedSurfaceColor(),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .testTag("t22_formula_card_${summary.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = summary.formulaName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isArchived) "ARSIP • v${summary.latestVersionNumber}" else "v${summary.latestVersionNumber}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (isArchived) posWarningInkColor() else posSuccessInkColor()
                )
            }
            Text(
                text = "${summary.formulaType.displayLabel} • ${summary.exposureContext.displayLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            if (summary.latestCompositionPreview.isNotBlank()) {
                Text(
                    text = summary.latestCompositionPreview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (summary.hasSafetyWarning) {
                Text(
                    text = EssentialOilConstants.UNVERIFIED_NOTICE_PREFIX,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = posWarningInkColor()
                )
            }
        }
    }
}

@Composable
private fun FormulaDetailPane(
    detail: EssentialOilFormulaDetail?,
    isLoading: Boolean,
    isSubmitting: Boolean,
    onLoadVersionIntoDraft: (EssentialOilFormulaVersionRecord) -> Unit,
    onSetFormulaStatus: (String, EssentialOilRecordStatus) -> Unit,
    modifier: Modifier = Modifier,
    scrollable: Boolean = true
) {
    val containerModifier = if (scrollable) {
        modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    } else {
        modifier.padding(16.dp)
    }

    if (isLoading) {
        Box(modifier = containerModifier, contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    if (detail == null) {
        Box(modifier = containerModifier, contentAlignment = Alignment.Center) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Pilih formula di daftar untuk meninjau seluruh riwayat versi immutable.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
        return
    }

    val summary = detail.summary
    val isArchived = summary.status == EssentialOilRecordStatus.ARCHIVED

    Column(
        modifier = containerModifier.testTag("t22_formula_detail_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = posElevatedSurfaceColor(),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = summary.formulaName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "${summary.formulaType.displayLabel} • ${summary.exposureContext.displayLabel} • ${detail.versions.size} versi",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            val next = if (isArchived) EssentialOilRecordStatus.ACTIVE else EssentialOilRecordStatus.ARCHIVED
                            onSetFormulaStatus(summary.id, next)
                        },
                        enabled = !isSubmitting,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = if (isArchived) posSuccessInkColor() else posWarningInkColor()
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("t22_toggle_formula_status_button")
                    ) {
                        Text(if (isArchived) "Aktifkan" else "Arsipkan")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Text(
                    text = "Riwayat Versi (Read-Only / Append-Only)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                )

                detail.versions.forEach { version ->
                    VersionHistoryCard(
                        version = version,
                        isArchived = isArchived,
                        isSubmitting = isSubmitting,
                        onLoadVersionIntoDraft = { onLoadVersionIntoDraft(version) }
                    )
                }
            }
        }
    }
}

@Composable
private fun VersionHistoryCard(
    version: EssentialOilFormulaVersionRecord,
    isArchived: Boolean,
    isSubmitting: Boolean,
    onLoadVersionIntoDraft: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("t22_version_card_${version.versionNumber}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "v${version.versionNumber} • ${version.formulaNameSnapshot}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (version.formulaTypeSnapshot == EssentialOilFormulaType.BLENDING) {
                        version.targetTotalMl?.let { "$it ml" } ?: "Rasio %"
                    } else {
                        "Urutan Layering"
                    },
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                )
            }

            Text(
                text = "${version.exposureContextSnapshot.displayLabel} • ${formatTimestamp(version.createdAtEpochMillis)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            version.intendedPurposeSnapshot?.let {
                Text(
                    text = "Tujuan: $it",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Surface(
                shape = MaterialTheme.shapes.small,
                color = PosWarning.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, posWarningInkColor().copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("t22_version_safety_notice_${version.versionNumber}")
            ) {
                Text(
                    text = version.safetyNoticeSnapshot,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(8.dp)
                )
            }

            version.components.sortedBy { it.componentOrder }.forEach { comp ->
                VersionComponentSnapshotRow(
                    formulaType = version.formulaTypeSnapshot,
                    component = comp
                )
            }

            version.formulaNotes?.let {
                Text(
                    text = "Catatan formula: $it",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            version.testNotes?.let {
                Text(
                    text = "Catatan uji: $it",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            if (!isArchived) {
                OutlinedButton(
                    onClick = onLoadVersionIntoDraft,
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("t22_load_version_button_${version.versionNumber}")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Muat ke Draft (Versi Baru)")
                }
            }
        }
    }
}

@Composable
private fun VersionComponentSnapshotRow(
    formulaType: EssentialOilFormulaType,
    component: EssentialOilFormulaComponentSnapshot
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (formulaType == EssentialOilFormulaType.LAYERING) {
                    "Urutan ${component.componentOrder}. ${component.commonNameSnapshot}"
                } else {
                    "${component.componentOrder}. ${component.commonNameSnapshot}"
                },
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                modifier = Modifier.weight(1f)
            )
            if (formulaType == EssentialOilFormulaType.BLENDING && component.percentage != null) {
                Text(
                    text = buildString {
                        append("${component.percentage}%")
                        component.calculatedVolumeMl?.let { append(" (${it} ml)") }
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        val meta = listOfNotNull(
            component.botanicalNameSnapshot,
            component.inciNameSnapshot,
            component.safetyStatusSnapshot.displayLabel
        ).joinToString(" • ")
        Text(
            text = meta,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun T22IngredientFormDialog(
    form: T22IngredientFormState,
    isSubmitting: Boolean,
    onUpdateForm: ((T22IngredientFormState) -> T22IngredientFormState) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("t22_ingredient_dialog"),
        title = {
            Text(if (form.editingIngredientId == null) "Tambah Bahan Essential Oil" else "Edit Bahan Essential Oil")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = form.commonName,
                    onValueChange = { v -> onUpdateForm { it.copy(commonName = v) } },
                    label = { Text("Nama Umum *") },
                    singleLine = true,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t22_ing_form_common_name")
                )
                OutlinedTextField(
                    value = form.botanicalName,
                    onValueChange = { v -> onUpdateForm { it.copy(botanicalName = v) } },
                    label = { Text("Nama Botani") },
                    singleLine = true,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t22_ing_form_botanical_name")
                )
                OutlinedTextField(
                    value = form.inciName,
                    onValueChange = { v -> onUpdateForm { it.copy(inciName = v) } },
                    label = { Text("Nama INCI") },
                    singleLine = true,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t22_ing_form_inci_name")
                )
                OutlinedTextField(
                    value = form.synonyms,
                    onValueChange = { v -> onUpdateForm { it.copy(synonyms = v) } },
                    label = { Text("Sinonim / Alias") },
                    singleLine = true,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t22_ing_form_synonyms")
                )
                OutlinedTextField(
                    value = form.originInfo,
                    onValueChange = { v -> onUpdateForm { it.copy(originInfo = v) } },
                    label = { Text("Asal / Origin") },
                    singleLine = true,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t22_ing_form_origin")
                )
                OutlinedTextField(
                    value = form.plantPart,
                    onValueChange = { v -> onUpdateForm { it.copy(plantPart = v) } },
                    label = { Text("Bagian Tanaman") },
                    singleLine = true,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t22_ing_form_plant_part")
                )
                OutlinedTextField(
                    value = form.extractionMethod,
                    onValueChange = { v -> onUpdateForm { it.copy(extractionMethod = v) } },
                    label = { Text("Metode Ekstraksi") },
                    singleLine = true,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t22_ing_form_extraction")
                )
                OutlinedTextField(
                    value = form.aromaCharacter,
                    onValueChange = { v -> onUpdateForm { it.copy(aromaCharacter = v) } },
                    label = { Text("Karakter Aroma") },
                    singleLine = true,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t22_ing_form_aroma")
                )
                OutlinedTextField(
                    value = form.supplierName,
                    onValueChange = { v -> onUpdateForm { it.copy(supplierName = v) } },
                    label = { Text("Supplier") },
                    singleLine = true,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t22_ing_form_supplier")
                )
                OutlinedTextField(
                    value = form.brandName,
                    onValueChange = { v -> onUpdateForm { it.copy(brandName = v) } },
                    label = { Text("Brand") },
                    singleLine = true,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t22_ing_form_brand")
                )
                OutlinedTextField(
                    value = form.ingredientNotes,
                    onValueChange = { v -> onUpdateForm { it.copy(ingredientNotes = v) } },
                    label = { Text("Catatan Bahan") },
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t22_ing_form_notes")
                )

                if (form.editingIngredientId != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EssentialOilRecordStatus.entries.forEach { st ->
                            val selected = form.status == st
                            FilterChip(
                                selected = selected,
                                onClick = { onUpdateForm { it.copy(status = st) } },
                                colors = posFilterChipColors(),
                                border = posFilterChipBorder(selected = selected, enabled = true),
                                label = { Text(if (st == EssentialOilRecordStatus.ACTIVE) "Aktif" else "Arsip") },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("t22_ing_form_status_${st.name}")
                            )
                        }
                    }
                }

                form.errorMessage?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = posErrorInkColor(),
                        modifier = Modifier.testTag("t22_ing_form_error")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onSubmit,
                enabled = !isSubmitting,
                colors = posPrimaryButtonColors(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t22_ing_form_submit")
            ) {
                Text(if (isSubmitting) "Menyimpan..." else "Simpan")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t22_ing_form_cancel")
            ) {
                Text("Batal")
            }
        }
    )
}

@Composable
private fun T22SafetyReferenceDialog(
    form: T22ReferenceFormState,
    isSubmitting: Boolean,
    onUpdateForm: ((T22ReferenceFormState) -> T22ReferenceFormState) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("t22_reference_dialog"),
        title = {
            Text(
                if (form.editingReferenceId == null) {
                    "Tambah Referensi Keselamatan"
                } else {
                    "Edit Referensi Keselamatan"
                }
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Bahan: ${form.ingredientCommonName} • Catatan: Katalog IFF tidak diterima sebagai referensi keselamatan essential oil.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EssentialOilSourceType.entries.forEach { src ->
                        val selected = form.sourceType == src
                        FilterChip(
                            selected = selected,
                            onClick = { onUpdateForm { it.copy(sourceType = src) } },
                            colors = posFilterChipColors(),
                            border = posFilterChipBorder(selected = selected, enabled = true),
                            label = { Text(src.displayLabel) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t22_ref_source_${src.name}")
                        )
                    }
                }

                OutlinedTextField(
                    value = form.publisherName,
                    onValueChange = { v -> onUpdateForm { it.copy(publisherName = v) } },
                    label = { Text("Penerbit / Sumber *") },
                    singleLine = true,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t22_ref_form_publisher")
                )
                OutlinedTextField(
                    value = form.documentTitle,
                    onValueChange = { v -> onUpdateForm { it.copy(documentTitle = v) } },
                    label = { Text("Judul Dokumen *") },
                    singleLine = true,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t22_ref_form_title")
                )
                OutlinedTextField(
                    value = form.documentVersion,
                    onValueChange = { v -> onUpdateForm { it.copy(documentVersion = v) } },
                    label = { Text("Versi / Tanggal Dokumen") },
                    singleLine = true,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t22_ref_form_version")
                )
                OutlinedTextField(
                    value = form.referenceLocator,
                    onValueChange = { v -> onUpdateForm { it.copy(referenceLocator = v) } },
                    label = { Text("Bagian / Halaman / Locator") },
                    singleLine = true,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t22_ref_form_locator")
                )
                OutlinedTextField(
                    value = form.sourceUrl,
                    onValueChange = { v -> onUpdateForm { it.copy(sourceUrl = v) } },
                    label = { Text("URL Sumber (Opsional)") },
                    singleLine = true,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t22_ref_form_url")
                )

                Text(
                    text = "Status Tinjauan OWNER",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SafetyReviewStatus.entries.forEach { st ->
                        val selected = form.reviewStatus == st
                        FilterChip(
                            selected = selected,
                            onClick = { onUpdateForm { it.copy(reviewStatus = st) } },
                            colors = posFilterChipColors(),
                            border = posFilterChipBorder(selected = selected, enabled = true),
                            label = { Text(st.displayLabel) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t22_ref_status_${st.name}")
                        )
                    }
                }

                if (form.reviewStatus == SafetyReviewStatus.REVIEWED) {
                    Text(
                        text = EssentialOilConstants.REVIEWED_NON_CERTIFICATION_LABEL,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                OutlinedTextField(
                    value = form.reviewNotes,
                    onValueChange = { v -> onUpdateForm { it.copy(reviewNotes = v) } },
                    label = { Text("Catatan Tinjauan OWNER") },
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t22_ref_form_notes")
                )

                form.errorMessage?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = posErrorInkColor(),
                        modifier = Modifier.testTag("t22_ref_form_error")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onSubmit,
                enabled = !isSubmitting,
                colors = posPrimaryButtonColors(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t22_ref_form_submit")
            ) {
                Text(if (isSubmitting) "Menyimpan..." else "Simpan")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t22_ref_form_cancel")
            ) {
                Text("Batal")
            }
        }
    )
}

private fun formatTimestamp(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .format(T22_TIMESTAMP_FORMAT)
