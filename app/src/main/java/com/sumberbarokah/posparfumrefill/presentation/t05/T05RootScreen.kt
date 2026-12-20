package com.sumberbarokah.posparfumrefill.presentation.t05

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.R
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.presentation.t04.LicenseSummaryUi
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.theme.PosError
import com.sumberbarokah.posparfumrefill.presentation.theme.PosSuccess
import com.sumberbarokah.posparfumrefill.presentation.theme.PosWarning

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun T05RootScreen(
    viewModel: T05ViewModel,
    onExitWorkspace: () -> Unit,
    modifier: Modifier = Modifier,
    userDisplayName: String = "",
    licenseSummary: LicenseSummaryUi? = null,
    onOpenLicenseStatus: (() -> Unit)? = null,
    onOpenQrActivation: (() -> Unit)? = null,
    onOpenStoreProfile: (() -> Unit)? = null,
    onLogout: (() -> Unit)? = null
) {
    val state by viewModel.uiState.collectAsState()

    var destination by rememberSaveable(state.session.userId.value, state.session.role.name) {
        mutableStateOf(WorkspaceDestination.HOME)
    }
    var showAccountSheet by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(state.isOwner) {
        if (!state.isOwner &&
            (destination == WorkspaceDestination.RECIPES || destination == WorkspaceDestination.USAGE_LIMITS)
        ) {
            destination = WorkspaceDestination.HOME
            viewModel.selectTab(T05Tab.CATALOG)
        }
    }

    fun navigateTo(target: WorkspaceDestination) {
        val resolved = if (!state.isOwner &&
            (target == WorkspaceDestination.RECIPES || target == WorkspaceDestination.USAGE_LIMITS)
        ) {
            WorkspaceDestination.HOME
        } else {
            target
        }
        if (destination == WorkspaceDestination.CATALOG && resolved != WorkspaceDestination.CATALOG) {
            // Keep catalog state; detail can stay or close gracefully when jumping away on phone
        }
        destination = resolved
        resolved.toT05TabOrNull()?.let { viewModel.selectTab(it) }
    }

    val openLicenseAction = onOpenLicenseStatus ?: onExitWorkspace

    BackHandler(enabled = true) {
        when {
            showLogoutConfirm -> showLogoutConfirm = false
            showAccountSheet -> showAccountSheet = false
            state.servicePricingEditor != null -> viewModel.closeServicePricingEditor()
            state.usageLimitEditor != null -> viewModel.closeUsageLimitEditor()
            state.priceEditor != null -> viewModel.closePriceEditor()
            state.aliasEditor != null -> viewModel.closeAliasEditor()
            state.showRecipeForm -> viewModel.closeRecipeForm()
            state.showCatalogForm -> viewModel.closeCatalogForm()
            state.selectedDetail != null && destination == WorkspaceDestination.CATALOG -> viewModel.closeProductDetail()
            destination != WorkspaceDestination.HOME -> navigateTo(WorkspaceDestination.HOME)
            else -> showLogoutConfirm = true
        }
    }

    val availableDestinations = if (state.isOwner) {
        listOf(
            WorkspaceDestination.HOME,
            WorkspaceDestination.CATALOG,
            WorkspaceDestination.RECIPES,
            WorkspaceDestination.USAGE_LIMITS
        )
    } else {
        listOf(
            WorkspaceDestination.HOME,
            WorkspaceDestination.CATALOG
        )
    }

    val roleLabel = if (state.isOwner) "Pemilik" else "Kasir"
    val effectiveDisplayName = userDisplayName.ifBlank { roleLabel }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("t05_root_screen")
    ) {
        val isWide = maxWidth >= 840.dp
        val isPhoneDetailView = !isWide &&
            destination == WorkspaceDestination.CATALOG &&
            state.selectedDetail != null

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                if (!isPhoneDetailView) {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            titleContentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        title = {
                            Column {
                                Text(
                                    text = state.storeName.ifBlank { stringResource(R.string.app_name) },
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$effectiveDisplayName • $roleLabel",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        actions = {
                            Row(
                                modifier = Modifier.padding(end = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                T05StatusChip(
                                    text = licenseSummaryChipText(licenseSummary),
                                    severity = licenseSummarySeverity(licenseSummary)
                                )
                                IconButton(
                                    onClick = { showAccountSheet = true },
                                    modifier = Modifier.testTag("t05_account_menu_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AccountCircle,
                                        contentDescription = "Menu akun, profil toko, dan lisensi",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    )
                }
            },
            bottomBar = {
                if (!isWide && !isPhoneDetailView && availableDestinations.size > 1) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        availableDestinations.forEach { dest ->
                            val selected = destination == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest) },
                                icon = {
                                    Icon(
                                        imageVector = destinationIcon(dest, selected),
                                        contentDescription = destinationLabel(dest)
                                    )
                                },
                                label = {
                                    Text(
                                        text = destinationLabel(dest),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("t05_nav_${dest.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWide && availableDestinations.size > 1) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.height(8.dp))
                        availableDestinations.forEach { dest ->
                            val selected = destination == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest) },
                                alwaysShowLabel = true,
                                icon = {
                                    Icon(
                                        imageVector = destinationIcon(dest, selected),
                                        contentDescription = destinationLabel(dest)
                                    )
                                },
                                label = { Text(destinationLabel(dest)) },
                                modifier = Modifier.testTag("t05_rail_${dest.name.lowercase()}")
                            )
                        }
                    }
                    VerticalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    when (destination) {
                        WorkspaceDestination.HOME -> {
                            WorkspaceHomeScreen(
                                state = state,
                                userDisplayName = effectiveDisplayName,
                                licenseSummary = licenseSummary,
                                isWide = isWide,
                                onOpenCatalog = { navigateTo(WorkspaceDestination.CATALOG) },
                                onOpenRecipes = { navigateTo(WorkspaceDestination.RECIPES) },
                                onOpenUsageLimits = { navigateTo(WorkspaceDestination.USAGE_LIMITS) },
                                onOpenQuickCreateCatalog = {
                                    navigateTo(WorkspaceDestination.CATALOG)
                                    viewModel.openCreateCatalogForm()
                                },
                                onOpenServicePricing = viewModel::openServicePricingEditor,
                                onOpenLicenseStatus = openLicenseAction,
                                onOpenQrActivation = onOpenQrActivation,
                                onOpenStoreProfile = onOpenStoreProfile,
                                onRequestLogout = { showLogoutConfirm = true },
                                onDismissBanner = viewModel::clearBanner
                            )
                        }

                        WorkspaceDestination.CATALOG -> {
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
                                        modifier = Modifier.weight(0.50f)
                                    )
                                    VerticalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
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
                                            modifier = Modifier.weight(0.50f)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .weight(0.50f)
                                                .fillMaxHeight()
                                                .padding(24.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            T05EmptyStateCard(
                                                title = "Pilih Item Katalog",
                                                subtitle = "Ketuk salah satu item di sebelah kiri untuk melihat detail notes, alias, harga jual, dan simulasi takaran.",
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

                        WorkspaceDestination.RECIPES -> {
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

                        WorkspaceDestination.USAGE_LIMITS -> {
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

    if (showAccountSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAccountSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp)
                    .testTag("t05_account_sheet"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = effectiveDisplayName,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${if (state.isOwner) "Pemilik Toko (OWNER)" else "Kasir"} • ${state.storeName.ifBlank { stringResource(R.string.app_name) }}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    T05StatusChip(
                        text = licenseSummaryChipText(licenseSummary),
                        severity = licenseSummarySeverity(licenseSummary)
                    )
                }

                T05SubtleDivider()

                T05AccountMenuRow(
                    title = "Status Lisensi & Hak Akses",
                    subtitle = "Lihat paket aktif, sisa masa berlaku, dan mode offline",
                    icon = Icons.Rounded.Info,
                    onClick = {
                        showAccountSheet = false
                        openLicenseAction()
                    },
                    modifier = Modifier.testTag("t05_exit_workspace_button")
                )

                if (state.isOwner && onOpenQrActivation != null) {
                    T05AccountMenuRow(
                        title = "Aktivasi / Perpanjang QR",
                        subtitle = "Buat permintaan QR atau revalidasi lisensi",
                        icon = Icons.Rounded.Refresh,
                        onClick = {
                            showAccountSheet = false
                            onOpenQrActivation()
                        },
                        modifier = Modifier.testTag("t05_account_qr_button")
                    )
                }

                if (state.isOwner && onOpenStoreProfile != null) {
                    T05AccountMenuRow(
                        title = "Edit Profil Toko & Struk",
                        subtitle = "Alamat toko, nama struk, dan nomor kontak",
                        icon = Icons.Rounded.Edit,
                        onClick = {
                            showAccountSheet = false
                            onOpenStoreProfile()
                        },
                        modifier = Modifier.testTag("t05_account_profile_button")
                    )
                }

                T05SubtleDivider()

                T05AccountMenuRow(
                    title = "Keluar dari Sesi",
                    subtitle = "Kunci workspace dan kembali ke layar masuk PIN",
                    icon = Icons.AutoMirrored.Rounded.ExitToApp,
                    destructive = true,
                    onClick = {
                        showAccountSheet = false
                        if (onLogout != null) {
                            showLogoutConfirm = true
                        } else {
                            onExitWorkspace()
                        }
                    },
                    modifier = Modifier.testTag("t05_account_logout_button")
                )
            }
        }
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text("Keluar dari Sesi?") },
            text = {
                Text(
                    text = "Anda akan keluar dari workspace operasional dan kembali ke layar masuk PIN.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutConfirm = false
                        if (onLogout != null) {
                            onLogout()
                        } else {
                            onExitWorkspace()
                        }
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("t05_confirm_logout_button")
                ) {
                    Text("Keluar Sesi")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showLogoutConfirm = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Batal")
                }
            }
        )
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WorkspaceHomeScreen(
    state: T05UiState,
    userDisplayName: String,
    licenseSummary: LicenseSummaryUi?,
    isWide: Boolean,
    onOpenCatalog: () -> Unit,
    onOpenRecipes: () -> Unit,
    onOpenUsageLimits: () -> Unit,
    onOpenQuickCreateCatalog: () -> Unit,
    onOpenServicePricing: () -> Unit,
    onOpenLicenseStatus: () -> Unit,
    onOpenQrActivation: (() -> Unit)?,
    onOpenStoreProfile: (() -> Unit)?,
    onRequestLogout: () -> Unit,
    onDismissBanner: () -> Unit
) {
    val activeCatalogCount = state.catalogItems.count { it.isActive }
    val activeRecipesCount = state.recipes.count { it.isActive }
    val activeLimitsCount = state.usageLimits.count { it.isActive }

    Column(
        modifier = Modifier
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

            // Compact identity & factual status block
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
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
                                text = "Halo, $userDisplayName",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${if (state.isOwner) "Pemilik Toko (OWNER)" else "Kasir"} • ${state.storeName.ifBlank { stringResource(R.string.app_name) }}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        T05StatusChip(
                            text = "Offline Lokal",
                            severity = MessageSeverity.INFO
                        )
                        T05StatusChip(
                            text = licenseSummaryChipText(licenseSummary),
                            severity = licenseSummarySeverity(licenseSummary)
                        )
                    }

                    val warningNotice = when {
                        licenseSummary?.clockAnomaly == true ->
                            "Waktu perangkat terdeteksi mundur. Revalidasi lisensi QR disarankan."
                        licenseSummary?.status == SubscriptionStatus.GRACE_PERIOD ->
                            "Masa tenggang lisensi sedang berjalan. Perpanjang via QR agar operasional tetap lancar."
                        licenseSummary?.status == SubscriptionStatus.EXPIRED ->
                            "Masa berlaku lisensi berakhir. Segera perpanjang lisensi melalui menu QR."
                        else -> null
                    }
                    if (warningNotice != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = PosWarning,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = warningNotice,
                                style = MaterialTheme.typography.labelMedium,
                                color = PosWarning,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Main operational actions tailored strictly by role & implemented modules (T05)
            T05SectionGroup(
                title = if (state.isOwner) "Kelola Operasional Toko" else "Menu Kasir Tersedia",
                subtitle = if (state.isOwner) {
                    "Pilih modul katalog, harga jual, resep racikan, dan batas pemakaian kasir."
                } else {
                    "Cari aroma parfum aktif, cek harga jual, dan hitung simulasi takaran refill."
                }
            ) {
                if (state.isOwner) {
                    T05ActionListRow(
                        title = "Katalog & Harga Jual",
                        subtitle = "Cari parfum, bibit, botol, kelola alias, dan atur harga jual per ml/pcs",
                        icon = Icons.Rounded.ShoppingCart,
                        onClick = onOpenCatalog,
                        badgeText = if (!state.isLoading) "$activeCatalogCount aktif" else null,
                        emphasized = true,
                        modifier = Modifier.testTag("t05_home_shortcut_catalog")
                    )

                    if (isWide) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            T05ActionListRow(
                                title = "Resep Racikan",
                                subtitle = "Susun formula persentase bahan (total 100%) dan versi resep",
                                icon = Icons.Rounded.Build,
                                onClick = onOpenRecipes,
                                badgeText = if (!state.isLoading) "$activeRecipesCount aktif" else null,
                                accentColor = PosSuccess,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("t05_home_shortcut_recipes")
                            )
                            T05ActionListRow(
                                title = "Batas Bahan Kasir",
                                subtitle = "Tetapkan batas maksimal ml bahan per baris transaksi",
                                icon = Icons.Rounded.Settings,
                                onClick = onOpenUsageLimits,
                                badgeText = if (!state.isLoading) "$activeLimitsCount diatur" else null,
                                accentColor = PosWarning,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("t05_home_shortcut_usage_limits")
                            )
                        }
                    } else {
                        T05ActionListRow(
                            title = "Resep Racikan",
                            subtitle = "Susun formula persentase bahan (total 100%) dan versi resep",
                            icon = Icons.Rounded.Build,
                            onClick = onOpenRecipes,
                            badgeText = if (!state.isLoading) "$activeRecipesCount aktif" else null,
                            accentColor = PosSuccess,
                            modifier = Modifier.testTag("t05_home_shortcut_recipes")
                        )
                        T05ActionListRow(
                            title = "Batas Bahan Kasir",
                            subtitle = "Tetapkan batas maksimal ml bahan per baris transaksi",
                            icon = Icons.Rounded.Settings,
                            onClick = onOpenUsageLimits,
                            badgeText = if (!state.isLoading) "$activeLimitsCount diatur" else null,
                            accentColor = PosWarning,
                            modifier = Modifier.testTag("t05_home_shortcut_usage_limits")
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Tindakan Cepat Pemilik",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onOpenQuickCreateCatalog,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t05_home_quick_add_catalog")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tambah Item Katalog")
                        }
                        OutlinedButton(
                            onClick = onOpenServicePricing,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t05_home_quick_service_pricing")
                        ) {
                            Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Layanan Cuci Metanol")
                        }
                    }
                } else {
                    T05ActionListRow(
                        title = "Buka Katalog & Simulasi Takaran",
                        subtitle = "Cari parfum berdasarkan nama, merk, alias, atau notes serta hitung komposisi refill",
                        icon = Icons.Rounded.ShoppingCart,
                        onClick = onOpenCatalog,
                        badgeText = if (!state.isLoading) "$activeCatalogCount tersedia" else null,
                        emphasized = true,
                        modifier = Modifier.testTag("t05_home_shortcut_catalog")
                    )

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = PosSuccess,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Akses kasir mencakup pencarian katalog aktif, harga jual, dan simulasi takaran refill. Modul keranjang & checkout POS tersedia pada tahap berikutnya.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Secondary Account & License section (grouped cleanly in one surface)
            T05SectionGroup(title = "Akun & Toko") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        T05AccountMenuRow(
                            title = "Status Lisensi & Hak Akses",
                            subtitle = "Paket aktif, sisa masa berlaku, dan rincian akses",
                            icon = Icons.Rounded.Info,
                            onClick = onOpenLicenseStatus,
                            trailingChip = {
                                T05StatusChip(
                                    text = licenseSummaryChipText(licenseSummary),
                                    severity = licenseSummarySeverity(licenseSummary)
                                )
                            },
                            modifier = Modifier.testTag("t05_home_license_status_row")
                        )
                        if (state.isOwner && onOpenQrActivation != null) {
                            T05SubtleDivider()
                            T05AccountMenuRow(
                                title = "Aktivasi / Perpanjang QR",
                                subtitle = "Kelola atau perbarui lisensi toko via QR",
                                icon = Icons.Rounded.Refresh,
                                onClick = onOpenQrActivation,
                                modifier = Modifier.testTag("t05_home_qr_row")
                            )
                        }
                        if (state.isOwner && onOpenStoreProfile != null) {
                            T05SubtleDivider()
                            T05AccountMenuRow(
                                title = "Profil Toko & Struk",
                                subtitle = "Ubah alamat, nama struk, dan nomor telepon/WhatsApp",
                                icon = Icons.Rounded.Edit,
                                onClick = onOpenStoreProfile,
                                modifier = Modifier.testTag("t05_home_store_profile_row")
                            )
                        }
                        T05SubtleDivider()
                        T05AccountMenuRow(
                            title = "Keluar dari Sesi",
                            subtitle = "Kembali ke layar masuk PIN",
                            icon = Icons.AutoMirrored.Rounded.ExitToApp,
                            destructive = true,
                            onClick = onRequestLogout,
                            modifier = Modifier.testTag("t05_home_logout_row")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

private fun destinationLabel(destination: WorkspaceDestination): String = when (destination) {
    WorkspaceDestination.HOME -> "Beranda"
    WorkspaceDestination.CATALOG -> "Katalog"
    WorkspaceDestination.RECIPES -> "Resep"
    WorkspaceDestination.USAGE_LIMITS -> "Batas Bahan"
}

private fun destinationIcon(destination: WorkspaceDestination, selected: Boolean): ImageVector =
    when (destination) {
        WorkspaceDestination.HOME -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
        WorkspaceDestination.CATALOG -> if (selected) Icons.Rounded.ShoppingCart else Icons.Outlined.ShoppingCart
        WorkspaceDestination.RECIPES -> Icons.Rounded.Build
        WorkspaceDestination.USAGE_LIMITS -> if (selected) Icons.Rounded.Settings else Icons.Outlined.Settings
    }
