package com.sumberbarokah.posparfumrefill.presentation.t05

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.R
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun T05RootScreen(
    viewModel: T05ViewModel,
    onExitWorkspace: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()

    val hasAnyModalOpen = state.servicePricingEditor != null ||
        state.usageLimitEditor != null ||
        state.priceEditor != null ||
        state.aliasEditor != null ||
        state.showRecipeForm ||
        state.showCatalogForm

    BackHandler(enabled = true) {
        when {
            state.servicePricingEditor != null -> viewModel.closeServicePricingEditor()
            state.usageLimitEditor != null -> viewModel.closeUsageLimitEditor()
            state.priceEditor != null -> viewModel.closePriceEditor()
            state.aliasEditor != null -> viewModel.closeAliasEditor()
            state.showRecipeForm -> viewModel.closeRecipeForm()
            state.showCatalogForm -> viewModel.closeCatalogForm()
            state.selectedDetail != null -> viewModel.closeProductDetail()
            else -> onExitWorkspace()
        }
    }

    val availableTabs = if (state.isOwner) {
        listOf(T05Tab.CATALOG, T05Tab.RECIPES, T05Tab.USAGE_LIMITS)
    } else {
        listOf(T05Tab.CATALOG)
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("t05_root_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = state.storeName.ifBlank { stringResource(R.string.app_name) },
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = stringResource(R.string.t05_workspace_subtitle),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (state.selectedDetail != null && !hasAnyModalOpen) {
                                viewModel.closeProductDetail()
                            } else if (!hasAnyModalOpen) {
                                onExitWorkspace()
                            }
                        },
                        modifier = Modifier.testTag("t05_exit_workspace_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Kembali ke status lisensi"
                        )
                    }
                },
                actions = {
                    Row(
                        modifier = Modifier.padding(end = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        T05StatusChip(
                            text = state.session.role.name,
                            severity = if (state.isOwner) MessageSeverity.INFO else MessageSeverity.SUCCESS
                        )
                    }
                }
            )
        },
        bottomBar = {
            BoxWithConstraints {
                if (maxWidth < 840.dp && availableTabs.size > 1) {
                    NavigationBar(modifier = Modifier.navigationBarsPadding()) {
                        availableTabs.forEach { tab ->
                            NavigationBarItem(
                                selected = state.selectedTab == tab,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab),
                                        contentDescription = tabLabel(tab)
                                    )
                                },
                                label = { Text(tabLabel(tab)) },
                                modifier = Modifier.testTag("t05_nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val isWide = maxWidth >= 840.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (isWide && availableTabs.size > 1) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        availableTabs.forEach { tab ->
                            NavigationRailItem(
                                selected = state.selectedTab == tab,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab),
                                        contentDescription = tabLabel(tab)
                                    )
                                },
                                label = { Text(tabLabel(tab)) },
                                modifier = Modifier.testTag("t05_rail_${tab.name.lowercase()}")
                            )
                        }
                    }
                    VerticalDivider(color = MaterialTheme.colorScheme.outline)
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (state.selectedTab) {
                        T05Tab.CATALOG -> {
                            val detail = state.selectedDetail
                            if (isWide) {
                                Row(modifier = Modifier.fillMaxSize()) {
                                    CatalogScreen(
                                        state = state,
                                        onSearchQueryChange = viewModel::updateSearchQuery,
                                        onSelectTypeFilter = viewModel::selectProductTypeFilter,
                                        onToggleIncludeInactive = viewModel::toggleIncludeInactive,
                                        onOpenCreateCatalog = viewModel::openCreateCatalogForm,
                                        onOpenServicePricing = viewModel::openServicePricingEditor,
                                        onOpenProductDetail = { viewModel.openProductDetail(it.productId) },
                                        onRetryLoad = viewModel::loadAll,
                                        onDismissBanner = viewModel::clearBanner,
                                        modifier = Modifier.weight(0.52f)
                                    )
                                    VerticalDivider(color = MaterialTheme.colorScheme.outline)
                                    if (detail != null) {
                                        CatalogDetailPane(
                                            detail = detail,
                                            state = state,
                                            onBack = viewModel::closeProductDetail,
                                            onOpenEdit = viewModel::openEditCatalogForm,
                                            onOpenAliasEditor = viewModel::openAliasEditor,
                                            onOpenPriceEditor = viewModel::openPriceEditor,
                                            onToggleActive = {
                                                viewModel.toggleProductActive(it.product.id, !it.product.isActive)
                                            },
                                            onAttemptDelete = { viewModel.attemptDeleteProduct(it.product.id) },
                                            onSelectPreviewRecipe = viewModel::selectPreviewRecipe,
                                            onSetPureSeedMode = viewModel::setPreviewPureSeedMode,
                                            onUpdateCapacityMl = viewModel::updatePreviewCapacityMl,
                                            onUpdateActualFillMl = viewModel::updatePreviewActualFillMl,
                                            modifier = Modifier.weight(0.48f)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .weight(0.48f)
                                                .fillMaxHeight()
                                                .padding(24.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            T05EmptyStateCard(
                                                title = "Pilih Item Katalog",
                                                subtitle = "Ketuk salah satu item di sebelah kiri untuk melihat detail notes, alias, harga jual, dan simulasi racikan.",
                                                testTag = "t05_detail_placeholder"
                                            )
                                        }
                                    }
                                }
                            } else if (detail != null) {
                                CatalogDetailPane(
                                    detail = detail,
                                    state = state,
                                    onBack = viewModel::closeProductDetail,
                                    onOpenEdit = viewModel::openEditCatalogForm,
                                    onOpenAliasEditor = viewModel::openAliasEditor,
                                    onOpenPriceEditor = viewModel::openPriceEditor,
                                    onToggleActive = {
                                        viewModel.toggleProductActive(it.product.id, !it.product.isActive)
                                    },
                                    onAttemptDelete = { viewModel.attemptDeleteProduct(it.product.id) },
                                    onSelectPreviewRecipe = viewModel::selectPreviewRecipe,
                                    onSetPureSeedMode = viewModel::setPreviewPureSeedMode,
                                    onUpdateCapacityMl = viewModel::updatePreviewCapacityMl,
                                    onUpdateActualFillMl = viewModel::updatePreviewActualFillMl
                                )
                            } else {
                                CatalogScreen(
                                    state = state,
                                    onSearchQueryChange = viewModel::updateSearchQuery,
                                    onSelectTypeFilter = viewModel::selectProductTypeFilter,
                                    onToggleIncludeInactive = viewModel::toggleIncludeInactive,
                                    onOpenCreateCatalog = viewModel::openCreateCatalogForm,
                                    onOpenServicePricing = viewModel::openServicePricingEditor,
                                    onOpenProductDetail = { viewModel.openProductDetail(it.productId) },
                                    onRetryLoad = viewModel::loadAll,
                                    onDismissBanner = viewModel::clearBanner
                                )
                            }
                        }

                        T05Tab.RECIPES -> {
                            if (state.isOwner) {
                                RecipesScreen(
                                    state = state,
                                    onOpenCreateRecipe = viewModel::openCreateRecipeForm,
                                    onOpenEditRecipe = viewModel::openEditRecipeForm,
                                    onToggleRecipeActive = viewModel::toggleRecipeActive,
                                    onDismissBanner = viewModel::clearBanner
                                )
                            }
                        }

                        T05Tab.USAGE_LIMITS -> {
                            if (state.isOwner) {
                                UsageLimitsScreen(
                                    state = state,
                                    onOpenEditor = viewModel::openUsageLimitEditor,
                                    onDismissBanner = viewModel::clearBanner
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.showCatalogForm && state.isOwner) {
        CatalogItemFormDialog(
            form = state.catalogForm,
            isSubmitting = state.isSubmitting,
            onUpdateForm = viewModel::updateCatalogForm,
            onSubmit = viewModel::submitCatalogForm,
            onDismiss = viewModel::closeCatalogForm
        )
    }

    state.aliasEditor?.takeIf { state.isOwner }?.let { editor ->
        AliasEditorDialog(
            editor = editor,
            isSubmitting = state.isSubmitting,
            onChangeText = viewModel::updateAliasEditorText,
            onSubmit = viewModel::submitAliasEditor,
            onDismiss = viewModel::closeAliasEditor
        )
    }

    state.priceEditor?.takeIf { state.isOwner }?.let { editor ->
        PriceEditorDialog(
            editor = editor,
            isSubmitting = state.isSubmitting,
            onChangePrice = viewModel::updatePriceEditorValue,
            onSubmit = viewModel::submitPriceEditor,
            onDismiss = viewModel::closePriceEditor
        )
    }

    state.servicePricingEditor?.takeIf { state.isOwner }?.let { editor ->
        ServicePricingEditorDialog(
            editor = editor,
            isSubmitting = state.isSubmitting,
            onUpdate = viewModel::updateServicePricingEditor,
            onSubmit = viewModel::submitServicePricingEditor,
            onDismiss = viewModel::closeServicePricingEditor
        )
    }

    if (state.showRecipeForm && state.isOwner) {
        RecipeFormDialog(
            form = state.recipeForm,
            candidates = state.recipeComponentCandidates,
            isSubmitting = state.isSubmitting,
            onUpdateName = viewModel::updateRecipeName,
            onAddCandidate = viewModel::addRecipeComponentCandidate,
            onRemoveRow = viewModel::removeRecipeComponentRow,
            onUpdatePercentage = viewModel::updateRecipeComponentPercentage,
            onSubmit = viewModel::submitRecipeForm,
            onDismiss = viewModel::closeRecipeForm
        )
    }

    state.usageLimitEditor?.takeIf { state.isOwner }?.let { editor ->
        UsageLimitEditorDialog(
            editor = editor,
            isSubmitting = state.isSubmitting,
            onChangeMaxMl = viewModel::updateUsageLimitMaxMl,
            onChangeActive = viewModel::updateUsageLimitActive,
            onSubmit = viewModel::submitUsageLimitEditor,
            onDismiss = viewModel::closeUsageLimitEditor
        )
    }
}

private fun tabLabel(tab: T05Tab): String = when (tab) {
    T05Tab.CATALOG -> "Katalog"
    T05Tab.RECIPES -> "Resep"
    T05Tab.USAGE_LIMITS -> "Batas Bahan"
}

private fun tabIcon(tab: T05Tab): ImageVector = when (tab) {
    T05Tab.CATALOG -> Icons.Rounded.ShoppingCart
    T05Tab.RECIPES -> Icons.Rounded.Build
    T05Tab.USAGE_LIMITS -> Icons.Rounded.Settings
}
