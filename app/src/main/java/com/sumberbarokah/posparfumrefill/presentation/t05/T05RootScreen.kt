package com.sumberbarokah.posparfumrefill.presentation.t05

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sumberbarokah.posparfumrefill.R
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogSearchItem
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryCategory
import com.sumberbarokah.posparfumrefill.presentation.t04.LicenseSummaryUi
import com.sumberbarokah.posparfumrefill.presentation.t06.AddAlcoholItemDialog
import com.sumberbarokah.posparfumrefill.presentation.t06.PurchaseCorrectionDialog
import com.sumberbarokah.posparfumrefill.presentation.t06.PurchaseDetailAndCorrectionScreen
import com.sumberbarokah.posparfumrefill.presentation.t06.PurchaseFormDialog
import com.sumberbarokah.posparfumrefill.presentation.t06.PurchaseReceiptsScreen
import com.sumberbarokah.posparfumrefill.presentation.t06.StockAdjustmentScreen
import com.sumberbarokah.posparfumrefill.presentation.t06.StockInventoryAndAdjustmentScreen
import com.sumberbarokah.posparfumrefill.presentation.t06.T06InventoryViewModel
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountCartLineInput
import com.sumberbarokah.posparfumrefill.presentation.t07.MethanolWashConfigScreen
import com.sumberbarokah.posparfumrefill.presentation.t07.T07CartScreen
import com.sumberbarokah.posparfumrefill.presentation.t07.T07CartViewModel
import com.sumberbarokah.posparfumrefill.presentation.t08.DiscountPolicyOwnerScreen
import com.sumberbarokah.posparfumrefill.presentation.t08.T08DiscountViewModel
import com.sumberbarokah.posparfumrefill.presentation.t09.T09CheckoutDialog
import com.sumberbarokah.posparfumrefill.presentation.t09.T09CheckoutViewModel
import com.sumberbarokah.posparfumrefill.presentation.t10.CashMovementDialog
import com.sumberbarokah.posparfumrefill.presentation.t10.CloseCashSessionDialog
import com.sumberbarokah.posparfumrefill.presentation.t10.OwnerCashCorrectionDialog
import com.sumberbarokah.posparfumrefill.presentation.t10.T10CashScreen
import com.sumberbarokah.posparfumrefill.presentation.t10.T10CashViewModel
import com.sumberbarokah.posparfumrefill.presentation.t11.T11HistoryAndDetailScreen
import com.sumberbarokah.posparfumrefill.presentation.t11.T11RefundDialog
import com.sumberbarokah.posparfumrefill.presentation.t11.T11RefundViewModel
import com.sumberbarokah.posparfumrefill.presentation.t12.T12ReceiptDialog
import com.sumberbarokah.posparfumrefill.presentation.t12.T12ReceiptViewModel
import com.sumberbarokah.posparfumrefill.domain.backup.BackupConstants
import com.sumberbarokah.posparfumrefill.presentation.t13.OneTimeRecoveryKeyDialog
import com.sumberbarokah.posparfumrefill.presentation.t13.RestoreConfirmationDialog
import com.sumberbarokah.posparfumrefill.presentation.t13.RestoreReportDialog
import com.sumberbarokah.posparfumrefill.presentation.t13.T13BackupScreen
import com.sumberbarokah.posparfumrefill.presentation.t13.T13BackupViewModel
import com.sumberbarokah.posparfumrefill.presentation.t14.T14BasicReportScreen
import com.sumberbarokah.posparfumrefill.presentation.t14.T14ReportViewModel
import com.sumberbarokah.posparfumrefill.presentation.t15.T15CentralCatalogScreen
import com.sumberbarokah.posparfumrefill.presentation.t15.T15CentralCatalogViewModel
import com.sumberbarokah.posparfumrefill.presentation.t15.T15UnpricedCentralCatalogScreen
import com.sumberbarokah.posparfumrefill.presentation.t16.CustomerFormDialog
import com.sumberbarokah.posparfumrefill.presentation.t16.CustomerStatusConfirmDialog
import com.sumberbarokah.posparfumrefill.presentation.t16.LinkAnonymousTransactionDialog
import com.sumberbarokah.posparfumrefill.presentation.t16.T16CustomerScreen
import com.sumberbarokah.posparfumrefill.presentation.t16.T16CustomerViewModel
import com.sumberbarokah.posparfumrefill.presentation.t17.ManualPointAdjustDialog
import com.sumberbarokah.posparfumrefill.presentation.t17.PromotionFormDialog
import com.sumberbarokah.posparfumrefill.presentation.t17.RedeemPointsDialog
import com.sumberbarokah.posparfumrefill.presentation.t17.T17PromotionLoyaltyScreen
import com.sumberbarokah.posparfumrefill.presentation.t17.T17PromotionLoyaltyViewModel
import com.sumberbarokah.posparfumrefill.presentation.t18.ApproveNonSaleStockOutDialog
import com.sumberbarokah.posparfumrefill.presentation.t18.ApproveStockOpnameDialog
import com.sumberbarokah.posparfumrefill.presentation.t18.CreateStockOpnameDialog
import com.sumberbarokah.posparfumrefill.presentation.t18.NonSaleStockOutFormDialog
import com.sumberbarokah.posparfumrefill.presentation.t18.ReasonInputDialog
import com.sumberbarokah.posparfumrefill.presentation.t18.T18NonSaleStockOutScreen
import com.sumberbarokah.posparfumrefill.presentation.t18.T18NonSaleStockOutViewModel
import com.sumberbarokah.posparfumrefill.presentation.t18.T18StockOpnameScreen
import com.sumberbarokah.posparfumrefill.presentation.t18.T18StockOpnameViewModel
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerExportResult
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerImportExportConstants
import com.sumberbarokah.posparfumrefill.presentation.t19.AddPreferenceDialog
import com.sumberbarokah.posparfumrefill.presentation.t19.ExportConfirmDialog
import com.sumberbarokah.posparfumrefill.presentation.t19.ManageCustomerSegmentsDialog
import com.sumberbarokah.posparfumrefill.presentation.t19.MergeCustomerDialog
import com.sumberbarokah.posparfumrefill.presentation.t19.SegmentFormDialog
import com.sumberbarokah.posparfumrefill.presentation.t19.T19CrmHubDialog
import com.sumberbarokah.posparfumrefill.presentation.t19.T19CrmViewModel
import com.sumberbarokah.posparfumrefill.presentation.t19.T19MergeCustomerAction
import com.sumberbarokah.posparfumrefill.presentation.t19.T19MergedCustomerBanner
import com.sumberbarokah.posparfumrefill.presentation.t19.T19PreferencesAndSegmentsContent
import com.sumberbarokah.posparfumrefill.presentation.t21.T21BlendAssistantScreen
import com.sumberbarokah.posparfumrefill.presentation.t21.T21BlendAssistantViewModel
import com.sumberbarokah.posparfumrefill.presentation.t22.T22EssentialOilRoute
import com.sumberbarokah.posparfumrefill.presentation.t22.T22EssentialOilUiState
import com.sumberbarokah.posparfumrefill.presentation.t22.T22EssentialOilViewModel
import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowInsetsControllerCompat
import com.sumberbarokah.posparfumrefill.presentation.theme.LocalPosDarkTheme
import com.sumberbarokah.posparfumrefill.presentation.theme.PosAccentGreen
import com.sumberbarokah.posparfumrefill.presentation.theme.PosAccentLight
import com.sumberbarokah.posparfumrefill.presentation.theme.PosThemeMode
import com.sumberbarokah.posparfumrefill.presentation.theme.posElevatedSurfaceColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posPrimaryButtonColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posShellChromeColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posShellContentColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posShellDisabledContentColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posShellSelectedIndicatorColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun T05RootScreen(
    viewModel: T05ViewModel,
    onExitWorkspace: () -> Unit,
    modifier: Modifier = Modifier,
    userDisplayName: String = "",
    licenseSummary: LicenseSummaryUi? = null,
    currentThemeMode: PosThemeMode = PosThemeMode.LIGHT,
    onSelectThemeMode: ((PosThemeMode) -> Unit)? = null,
    onOpenLicenseStatus: (() -> Unit)? = null,
    onOpenQrActivation: (() -> Unit)? = null,
    onOpenStoreProfile: (() -> Unit)? = null,
    onLogout: (() -> Unit)? = null,
    userManagementViewModel: UserManagementViewModel? = null,
    t06ViewModel: T06InventoryViewModel? = null,
    t07ViewModel: T07CartViewModel? = null,
    t08ViewModel: T08DiscountViewModel? = null,
    t09ViewModel: T09CheckoutViewModel? = null,
    t10ViewModel: T10CashViewModel? = null,
    t11ViewModel: T11RefundViewModel? = null,
    t12ViewModel: T12ReceiptViewModel? = null,
    t13ViewModel: T13BackupViewModel? = null,
    t14ViewModel: T14ReportViewModel? = null,
    t15ViewModel: T15CentralCatalogViewModel? = null,
    t16ViewModel: T16CustomerViewModel? = null,
    t17ViewModel: T17PromotionLoyaltyViewModel? = null,
    t18OpnameViewModel: T18StockOpnameViewModel? = null,
    t18NonSaleViewModel: T18NonSaleStockOutViewModel? = null,
    t19ViewModel: T19CrmViewModel? = null,
    t21ViewModel: T21BlendAssistantViewModel? = null,
    t22ViewModel: T22EssentialOilViewModel? = null
) {
    val state by viewModel.uiState.collectAsState()
    val userMgmtState = userManagementViewModel?.uiState?.collectAsState()?.value
    val t06State = t06ViewModel?.uiState?.collectAsState()?.value
    val t07State = t07ViewModel?.uiState?.collectAsState()?.value
    val t08State = t08ViewModel?.uiState?.collectAsState()?.value
    val t09State = t09ViewModel?.uiState?.collectAsState()?.value
    val t10State = t10ViewModel?.uiState?.collectAsState()?.value
    val t11State = t11ViewModel?.uiState?.collectAsState()?.value
    val t12State = t12ViewModel?.uiState?.collectAsState()?.value
    val t13State = t13ViewModel?.uiState?.collectAsState()?.value
    val t14State = t14ViewModel?.uiState?.collectAsState()?.value
    val t15State = t15ViewModel?.uiState?.collectAsState()?.value
    val t16State = t16ViewModel?.uiState?.collectAsState()?.value
    val t17State = t17ViewModel?.uiState?.collectAsState()?.value
    val t18OpnameState = t18OpnameViewModel?.uiState?.collectAsState()?.value
    val t18NonSaleState = t18NonSaleViewModel?.uiState?.collectAsState()?.value
    val t19State = t19ViewModel?.uiState?.collectAsState()?.value
    val t21State = t21ViewModel?.uiState?.collectAsState()?.value
    val t22State = t22ViewModel?.uiState?.collectAsState()?.value
    val ioScope = rememberCoroutineScope()

    LaunchedEffect(t16State?.selectedDetail?.profile?.id, t17ViewModel, t19ViewModel) {
        val selectedId = t16State?.selectedDetail?.profile?.id
        if (selectedId != null) {
            t17ViewModel?.loadCustomerLoyalty(selectedId)
            t19ViewModel?.loadCustomerCrm(selectedId)
        } else {
            t17ViewModel?.clearCustomerLoyalty()
            t19ViewModel?.clearCustomerCrm()
        }
    }

    val localContext = LocalContext.current
    var pendingCustomerExport by remember { mutableStateOf<CustomerExportResult?>(null) }
    val customerImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null || t19ViewModel == null) return@rememberLauncherForActivityResult
        ioScope.launch {
            val readResult = withContext(Dispatchers.IO) {
                runCatching {
                    val resolver = localContext.contentResolver
                    var fileName = "impor_pelanggan.csv"
                    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                        if (c.moveToFirst()) {
                            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (idx >= 0) {
                                c.getString(idx)?.takeIf { it.isNotBlank() }?.let { fileName = it }
                            }
                        }
                    }
                    val maxBytes = CustomerImportExportConstants.MAX_FILE_BYTES
                    val out = ByteArrayOutputStream()
                    resolver.openInputStream(uri)?.use { input ->
                        val buffer = ByteArray(8192)
                        var total = 0
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            total += read
                            if (total > maxBytes) {
                                throw IllegalStateException("Ukuran file melebihi batas maksimal 5 MB.")
                            }
                            out.write(buffer, 0, read)
                        }
                    } ?: throw IllegalStateException("Tidak dapat membuka file yang dipilih.")
                    fileName to out.toByteArray()
                }
            }
            readResult.onSuccess { (fileName, bytes) ->
                t19ViewModel.onImportFilePicked(fileName, bytes)
            }.onFailure { err ->
                t19ViewModel.onImportFileReadError(
                    err.message?.takeIf { it.isNotBlank() } ?: "Gagal membaca file impor."
                )
            }
        }
    }
    val customerExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val payload = pendingCustomerExport
        pendingCustomerExport = null
        if (uri == null || payload == null) return@rememberLauncherForActivityResult
        ioScope.launch {
            val writeResult = withContext(Dispatchers.IO) {
                runCatching {
                    localContext.contentResolver.openOutputStream(uri)?.use { os ->
                        os.write(payload.bytes)
                        os.flush()
                    } ?: throw IllegalStateException("Gagal membuka lokasi tujuan file.")
                }
            }
            writeResult.onSuccess {
                t19ViewModel?.onExportSavedToUri(
                    success = true,
                    message = "Ekspor ${payload.rowCount} pelanggan (${payload.format.code}) berhasil disimpan."
                )
            }.onFailure {
                t19ViewModel?.onExportSavedToUri(
                    success = false,
                    message = "Gagal menyimpan file ekspor pelanggan."
                )
            }
        }
    }
    LaunchedEffect(t19State?.pendingExportFile) {
        val payload = t19State?.pendingExportFile ?: return@LaunchedEffect
        pendingCustomerExport = payload
        t19ViewModel?.onPendingExportConsumed()
        try {
            customerExportLauncher.launch(payload.fileName)
        } catch (_: ActivityNotFoundException) {
            pendingCustomerExport = null
            t19ViewModel?.onExportSavedToUri(
                success = false,
                message = "Tidak ada aplikasi penyimpan file (SAF) yang tersedia di perangkat."
            )
        }
    }
    val pdfCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        t12ViewModel?.exportPdfToUri(uri?.toString())
    }
    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        t12ViewModel?.onBluetoothPermissionResult(granted)
    }
    var pendingExportBackupId by remember { mutableStateOf<String?>(null) }
    val backupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(BackupConstants.ARCHIVE_MIME_TYPE)
    ) { uri ->
        val backupId = pendingExportBackupId
        pendingExportBackupId = null
        t13ViewModel?.exportBackupToUri(backupId = backupId, uriString = uri?.toString())
    }
    val backupImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        t13ViewModel?.onExternalBackupSelected(uri?.toString())
    }

    LaunchedEffect(t13ViewModel, state.isOwner) {
        if (state.isOwner && t13ViewModel != null) {
            t13ViewModel.loadStatus()
            t13ViewModel.triggerAutoBackupIfDue()
        }
    }

    LaunchedEffect(t13State?.pendingExport) {
        val req = t13State?.pendingExport ?: return@LaunchedEffect
        pendingExportBackupId = req.backupId
        t13ViewModel?.onExportLauncherConsumed()
        try {
            backupExportLauncher.launch(req.suggestedFileName)
        } catch (_: ActivityNotFoundException) {
            pendingExportBackupId = null
            t13ViewModel?.exportBackupToUri(backupId = req.backupId, uriString = null)
        }
    }

    LaunchedEffect(t13State?.openExternalPickerRequested) {
        if (t13State?.openExternalPickerRequested != true) return@LaunchedEffect
        t13ViewModel?.onExternalPickerConsumed()
        try {
            backupImportLauncher.launch(arrayOf("*/*"))
        } catch (_: ActivityNotFoundException) {
            t13ViewModel?.onExternalBackupSelected(null)
        }
    }

    LaunchedEffect(t12State?.pendingPdfFileName) {
        val suggestedName = t12State?.pendingPdfFileName ?: return@LaunchedEffect
        t12ViewModel?.onPdfLauncherConsumed()
        try {
            pdfCreateLauncher.launch(suggestedName)
        } catch (_: ActivityNotFoundException) {
            t12ViewModel?.exportPdfToUri(null)
        }
    }

    LaunchedEffect(t12State?.pendingShareText) {
        val shareText = t12State?.pendingShareText ?: return@LaunchedEffect
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
            t12State?.snapshot?.transactionNumber?.let { trxNo ->
                putExtra(Intent.EXTRA_SUBJECT, "Struk $trxNo")
            }
        }
        val hasShareTarget = sendIntent.resolveActivity(localContext.packageManager) != null
        val launched = if (hasShareTarget) {
            try {
                val chooser = Intent.createChooser(sendIntent, "Bagikan Struk")
                localContext.startActivity(chooser)
                true
            } catch (_: ActivityNotFoundException) {
                false
            } catch (_: Exception) {
                false
            }
        } else {
            false
        }
        t12ViewModel?.onShareIntentConsumed(launched)
    }

    var destination by rememberSaveable(state.session.userId.value, state.session.role.name) {
        mutableStateOf(MainWorkspaceDestination.BERANDA)
    }
    var lainnyaSubScreen by rememberSaveable(state.session.userId.value, state.session.role.name) {
        mutableStateOf(LainnyaSubScreen.MENU)
    }
    var selectedLainnyaCategory by rememberSaveable(state.session.userId.value, state.session.role.name) {
        mutableStateOf<LainnyaCategory?>(null)
    }
    var showAccountSheet by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    fun showOwnerOnlyNotice(featureName: String) {
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar("Menu $featureName khusus untuk Pemilik Toko.")
        }
    }

    LaunchedEffect(state.isOwner, t22State?.moduleEnabled) {
        if (!state.isOwner &&
            (lainnyaSubScreen == LainnyaSubScreen.RECIPES ||
                lainnyaSubScreen == LainnyaSubScreen.USAGE_LIMITS ||
                lainnyaSubScreen == LainnyaSubScreen.METHANOL_WASH_CONFIG ||
                lainnyaSubScreen == LainnyaSubScreen.DISCOUNTS ||
                lainnyaSubScreen == LainnyaSubScreen.USERS ||
                lainnyaSubScreen == LainnyaSubScreen.PURCHASES ||
                lainnyaSubScreen == LainnyaSubScreen.STOCK_INVENTORY ||
                lainnyaSubScreen == LainnyaSubScreen.STOCK_ADJUSTMENT ||
                lainnyaSubScreen == LainnyaSubScreen.REPORTS ||
                lainnyaSubScreen == LainnyaSubScreen.BACKUP_RESTORE ||
                lainnyaSubScreen == LainnyaSubScreen.CENTRAL_CATALOG ||
                lainnyaSubScreen == LainnyaSubScreen.CENTRAL_UNPRICED ||
                lainnyaSubScreen == LainnyaSubScreen.ESSENTIAL_OIL_ASSISTANT)
        ) {
            lainnyaSubScreen = LainnyaSubScreen.MENU
            selectedLainnyaCategory = null
            viewModel.selectTab(T05Tab.CATALOG)
        } else if (lainnyaSubScreen == LainnyaSubScreen.ESSENTIAL_OIL_ASSISTANT &&
            t22State?.isLoadingModuleStatus == false &&
            t22State.moduleEnabled != true
        ) {
            lainnyaSubScreen = LainnyaSubScreen.MENU
            selectedLainnyaCategory = null
        }
    }

    var previousLainnyaSubScreen by remember { mutableStateOf(lainnyaSubScreen) }
    LaunchedEffect(destination, lainnyaSubScreen) {
        val leftCentralFlow = (previousLainnyaSubScreen == LainnyaSubScreen.CENTRAL_CATALOG ||
            previousLainnyaSubScreen == LainnyaSubScreen.CENTRAL_UNPRICED) &&
            (destination != MainWorkspaceDestination.LAINNYA ||
                (lainnyaSubScreen != LainnyaSubScreen.CENTRAL_CATALOG &&
                    lainnyaSubScreen != LainnyaSubScreen.CENTRAL_UNPRICED))
        if (leftCentralFlow) {
            viewModel.loadAll()
            t15ViewModel?.loadUnpricedItems()
        }
        previousLainnyaSubScreen = lainnyaSubScreen
    }

    LaunchedEffect(t07State?.cartLines, t08ViewModel) {
        if (t08ViewModel != null) {
            val mappedLines = t07State?.cartLines.orEmpty().mapIndexed { index, line ->
                DiscountCartLineInput(
                    cartLineId = line.id,
                    productId = line.productId,
                    lineOrder = index,
                    lineSubtotal = line.subtotal
                )
            }
            t08ViewModel.evaluateForCart(mappedLines)
        }
    }

    LaunchedEffect(t07State?.cartId, t09ViewModel) {
        t09ViewModel?.refreshOpenAttemptForCart(t07State?.cartId)
    }

    fun refreshVisibleTransactionModule() {
        when (destination) {
            MainWorkspaceDestination.TRANSAKSI -> {
                t07ViewModel?.refreshOperationalData()
                t09ViewModel?.refreshOpenAttemptForCart(t07State?.cartId)
            }
            MainWorkspaceDestination.RIWAYAT -> {
                t11ViewModel?.loadTransactions()
            }
            MainWorkspaceDestination.LAINNYA -> {
                when (lainnyaSubScreen) {
                    LainnyaSubScreen.CATEGORY_DETAIL -> {
                        if (selectedLainnyaCategory == LainnyaCategory.TRANSACTIONS_SERVICES) {
                            t07ViewModel?.refreshOperationalData()
                            if (state.isOwner) t08ViewModel?.loadOwnerData()
                            t17ViewModel?.loadAll()
                            t10ViewModel?.loadAll()
                        }
                    }
                    LainnyaSubScreen.DISCOUNTS -> if (state.isOwner) t08ViewModel?.loadOwnerData()
                    LainnyaSubScreen.PROMOTIONS_LOYALTY -> t17ViewModel?.loadAll()
                    LainnyaSubScreen.METHANOL_WASH_CONFIG -> t07ViewModel?.refreshOperationalData()
                    LainnyaSubScreen.CASH_SESSION -> t10ViewModel?.loadAll()
                    LainnyaSubScreen.USAGE_LIMITS -> t09ViewModel?.loadPendingApprovals()
                    else -> Unit
                }
            }
            else -> Unit
        }
    }

    LaunchedEffect(destination, lainnyaSubScreen, selectedLainnyaCategory) {
        refreshVisibleTransactionModule()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, destination, lainnyaSubScreen, selectedLainnyaCategory) {
        var skippedInitialResume = false
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (skippedInitialResume) {
                    refreshVisibleTransactionModule()
                } else {
                    skippedInitialResume = true
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(t08State?.dataVersion, t17State?.dataVersion) {
        val t08Ver = t08State?.dataVersion ?: 0
        val t17Ver = t17State?.dataVersion ?: 0
        if (t08Ver > 0 || t17Ver > 0) {
            t07ViewModel?.refreshOperationalData()
            val mappedLines = t07State?.cartLines.orEmpty().mapIndexed { index, line ->
                DiscountCartLineInput(
                    cartLineId = line.id,
                    productId = line.productId,
                    lineOrder = index,
                    lineSubtotal = line.subtotal
                )
            }
            t08ViewModel?.evaluateForCart(mappedLines)
        }
    }

    fun isBottomDestinationEnabled(dest: MainWorkspaceDestination): Boolean =
        dest == MainWorkspaceDestination.BERANDA ||
            dest == MainWorkspaceDestination.LAINNYA ||
            (dest == MainWorkspaceDestination.TRANSAKSI && t07ViewModel != null) ||
            (dest == MainWorkspaceDestination.RIWAYAT && t11ViewModel != null) ||
            (dest == MainWorkspaceDestination.PELANGGAN && t16ViewModel != null)

    fun navigateBottom(target: MainWorkspaceDestination) {
        if (!isBottomDestinationEnabled(target)) return
        if (target == MainWorkspaceDestination.LAINNYA) {
            destination = MainWorkspaceDestination.LAINNYA
            lainnyaSubScreen = LainnyaSubScreen.MENU
            selectedLainnyaCategory = null
            viewModel.closeProductDetail()
            t06ViewModel?.closePurchaseDetail()
        } else {
            if (destination == MainWorkspaceDestination.LAINNYA) {
                lainnyaSubScreen = LainnyaSubScreen.MENU
                selectedLainnyaCategory = null
                viewModel.closeProductDetail()
                t06ViewModel?.closePurchaseDetail()
            }
            destination = target
            if (target == MainWorkspaceDestination.BERANDA) {
                if (state.selectedDetail != null) {
                    viewModel.closeProductDetail()
                }
                viewModel.loadAll()
            } else if (target == MainWorkspaceDestination.TRANSAKSI) {
                t07ViewModel?.refreshOperationalData()
                t09ViewModel?.refreshOpenAttemptForCart(t07State?.cartId)
            } else if (target == MainWorkspaceDestination.RIWAYAT) {
                t11ViewModel?.loadTransactions()
            } else if (target == MainWorkspaceDestination.PELANGGAN) {
                t16ViewModel?.loadCustomers()
            }
        }
    }

    fun openLainnyaCategory(category: LainnyaCategory) {
        destination = MainWorkspaceDestination.LAINNYA
        selectedLainnyaCategory = category
        lainnyaSubScreen = LainnyaSubScreen.CATEGORY_DETAIL
    }

    fun navigateBackFromLainnyaSubScreen() {
        if ((lainnyaSubScreen == LainnyaSubScreen.PURCHASES ||
                lainnyaSubScreen == LainnyaSubScreen.STOCK_INVENTORY) &&
            t06State?.selectedPurchaseDetail != null
        ) {
            t06ViewModel.closePurchaseDetail()
        } else if (lainnyaSubScreen == LainnyaSubScreen.STOCK_OPNAME &&
            t18OpnameState?.selectedDetail != null
        ) {
            t18OpnameViewModel.closeDetail()
        } else if (lainnyaSubScreen == LainnyaSubScreen.CATEGORY_DETAIL) {
            selectedLainnyaCategory = null
            lainnyaSubScreen = LainnyaSubScreen.MENU
        } else {
            viewModel.closeProductDetail()
            lainnyaSubScreen = if (selectedLainnyaCategory != null) {
                LainnyaSubScreen.CATEGORY_DETAIL
            } else {
                LainnyaSubScreen.MENU
            }
        }
    }

    fun openLainnyaSubScreen(target: LainnyaSubScreen, preserveCategory: Boolean = false) {
        if (!state.isOwner &&
            (target == LainnyaSubScreen.RECIPES ||
                target == LainnyaSubScreen.USAGE_LIMITS ||
                target == LainnyaSubScreen.METHANOL_WASH_CONFIG ||
                target == LainnyaSubScreen.DISCOUNTS ||
                target == LainnyaSubScreen.USERS ||
                target == LainnyaSubScreen.PURCHASES ||
                target == LainnyaSubScreen.STOCK_INVENTORY ||
                target == LainnyaSubScreen.STOCK_ADJUSTMENT ||
                target == LainnyaSubScreen.REPORTS ||
                target == LainnyaSubScreen.BACKUP_RESTORE ||
                target == LainnyaSubScreen.CENTRAL_CATALOG ||
                target == LainnyaSubScreen.CENTRAL_UNPRICED ||
                target == LainnyaSubScreen.ESSENTIAL_OIL_ASSISTANT)
        ) {
            showOwnerOnlyNotice(
                when (target) {
                    LainnyaSubScreen.RECIPES -> "Resep Racikan"
                    LainnyaSubScreen.USAGE_LIMITS -> "Batas Pemakaian Bahan"
                    LainnyaSubScreen.METHANOL_WASH_CONFIG -> "Cuci Botol Gratis"
                    LainnyaSubScreen.DISCOUNTS -> "Diskon Dasar"
                    LainnyaSubScreen.USERS -> "Pengguna & Hak Akses"
                    LainnyaSubScreen.PURCHASES -> "Catat Pembelian"
                    LainnyaSubScreen.STOCK_INVENTORY -> "Manajemen Stok"
                    LainnyaSubScreen.STOCK_ADJUSTMENT -> "Penyesuaian Stok"
                    LainnyaSubScreen.REPORTS -> "Laporan Keuangan & Stok"
                    LainnyaSubScreen.BACKUP_RESTORE -> "Backup & Restore Data"
                    LainnyaSubScreen.CENTRAL_CATALOG -> "Katalog Pusat Premium"
                    LainnyaSubScreen.CENTRAL_UNPRICED -> "Harga Belum Diatur"
                    LainnyaSubScreen.ESSENTIAL_OIL_ASSISTANT -> "Asisten Essential Oil"
                    LainnyaSubScreen.MENU,
                    LainnyaSubScreen.CATEGORY_DETAIL,
                    LainnyaSubScreen.CATALOG,
                    LainnyaSubScreen.STOCK_OPNAME,
                    LainnyaSubScreen.NON_SALE_STOCK_OUT,
                    LainnyaSubScreen.CASH_SESSION,
                    LainnyaSubScreen.PROMOTIONS_LOYALTY,
                    LainnyaSubScreen.BLEND_ASSISTANT -> "Pengaturan Pemilik"
                }
            )
            return
        }
        if (target == LainnyaSubScreen.ESSENTIAL_OIL_ASSISTANT &&
            (t22ViewModel == null || t22State?.moduleEnabled != true)
        ) {
            coroutineScope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar("Modul Asisten Essential Oil belum diaktifkan.")
            }
            return
        }
        if (target == LainnyaSubScreen.STOCK_OPNAME && !state.isOwner && t18OpnameState?.canPerform != true) {
            showOwnerOnlyNotice("Stock Opname")
            return
        }
        if (target == LainnyaSubScreen.NON_SALE_STOCK_OUT && !state.isOwner && t18NonSaleState?.canRequest != true) {
            showOwnerOnlyNotice("Pengeluaran Non-Penjualan")
            return
        }
        if (!preserveCategory) {
            selectedLainnyaCategory = null
        }
        destination = MainWorkspaceDestination.LAINNYA
        lainnyaSubScreen = target
        when (target) {
            LainnyaSubScreen.CATALOG -> {
                viewModel.selectTab(T05Tab.CATALOG)
                viewModel.loadAll()
            }
            LainnyaSubScreen.RECIPES -> {
                viewModel.selectTab(T05Tab.RECIPES)
                viewModel.loadAll()
                t06ViewModel?.loadAll()
            }
            LainnyaSubScreen.USAGE_LIMITS -> t09ViewModel?.loadPendingApprovals()
            LainnyaSubScreen.METHANOL_WASH_CONFIG -> t07ViewModel?.loadAll()
            LainnyaSubScreen.DISCOUNTS -> t08ViewModel?.loadOwnerData()
            LainnyaSubScreen.USERS -> userManagementViewModel?.loadCashiers()
            LainnyaSubScreen.PURCHASES -> {
                t06ViewModel?.closePurchaseDetail()
                t06ViewModel?.loadAll()
            }
            LainnyaSubScreen.STOCK_INVENTORY -> {
                t06ViewModel?.closePurchaseDetail()
                t06ViewModel?.loadAll()
            }
            LainnyaSubScreen.STOCK_ADJUSTMENT -> {
                t06ViewModel?.loadAll()
                t06ViewModel?.openStockAdjustmentPage()
            }
            LainnyaSubScreen.STOCK_OPNAME -> t18OpnameViewModel?.loadList()
            LainnyaSubScreen.NON_SALE_STOCK_OUT -> t18NonSaleViewModel?.loadAll()
            LainnyaSubScreen.REPORTS -> t14ViewModel?.loadReport()
            LainnyaSubScreen.CASH_SESSION -> t10ViewModel?.loadAll()
            LainnyaSubScreen.BACKUP_RESTORE -> t13ViewModel?.loadStatus()
            LainnyaSubScreen.PROMOTIONS_LOYALTY -> t17ViewModel?.loadAll()
            LainnyaSubScreen.BLEND_ASSISTANT -> t21ViewModel?.loadAll()
            LainnyaSubScreen.ESSENTIAL_OIL_ASSISTANT -> t22ViewModel?.refreshModuleStatus()
            else -> target.toT05TabOrNull()?.let { viewModel.selectTab(it) }
        }
    }

    LaunchedEffect(state.showRecipeForm, t06ViewModel) {
        if (state.showRecipeForm) {
            t06ViewModel?.loadAll()
        }
    }

    LaunchedEffect(t06State?.inventoryCatalogVersion, t15State?.dataVersion) {
        val t06Version = t06State?.inventoryCatalogVersion ?: 0
        val t15Version = t15State?.dataVersion ?: 0
        if (t06Version > 0 || t15Version > 0) {
            viewModel.loadAll()
        }
    }

    LaunchedEffect(
        t06State?.inventoryCatalogVersion,
        state.catalogDataVersion,
        t15State?.dataVersion,
        t08State?.dataVersion
    ) {
        val hasChange = (t06State?.inventoryCatalogVersion ?: 0) > 0 ||
            state.catalogDataVersion > 0 ||
            (t15State?.dataVersion ?: 0) > 0 ||
            (t08State?.dataVersion ?: 0) > 0
        if (hasChange) {
            t07ViewModel?.refreshOperationalData()
        }
    }

    val openLicenseAction = onOpenLicenseStatus ?: onExitWorkspace

    BackHandler(enabled = true) {
        when {
            showLogoutConfirm -> showLogoutConfirm = false
            showAccountSheet -> showAccountSheet = false
            userManagementViewModel != null && userMgmtState?.hasOpenDialog == true -> {
                userManagementViewModel.closeTopDialog()
            }
            t06ViewModel != null && t06State?.hasOpenDialog == true -> {
                t06ViewModel.closeTopDialog()
            }
            t07ViewModel != null && t07State?.showAddItemDialog == true -> {
                t07ViewModel.closeAddItemDialog()
            }
            t12ViewModel != null && t12State?.isDialogOpen == true -> {
                t12ViewModel.dismissDialog()
            }
            t09ViewModel != null && t09State?.showCheckoutDialog == true -> {
                t09ViewModel.dismissCheckoutDialog()
            }
            t10ViewModel != null && t10State?.hasOpenDialog == true -> {
                t10ViewModel.closeTopDialog()
            }
            t13ViewModel != null && t13State?.hasOpenDialog == true -> {
                t13ViewModel.closeTopDialog()
            }
            t19ViewModel != null && t19State?.hasOpenDialog == true -> {
                t19ViewModel.closeTopDialog()
            }
            t21ViewModel != null && t21State?.hasOpenDialog == true -> {
                t21ViewModel.dismissCustomerPickerDialog()
            }
            t22ViewModel != null && t22State?.hasOpenDialog == true -> {
                if (t22State.referenceForm != null) {
                    t22ViewModel.dismissReferenceDialog()
                } else {
                    t22ViewModel.dismissIngredientDialog()
                }
            }
            t16ViewModel != null && t16State?.hasOpenDialog == true -> {
                t16ViewModel.closeTopDialog()
            }
            t17ViewModel != null && t17State?.hasOpenDialog == true -> {
                t17ViewModel.closeTopDialog()
            }
            t11ViewModel != null && t11State?.hasOpenDialog == true -> {
                t11ViewModel.dismissRefundDialog()
            }
            t08ViewModel != null && t08State?.showForm == true -> {
                t08ViewModel.closeForm()
            }
            state.usageLimitEditor != null -> viewModel.closeUsageLimitEditor()
            state.priceEditor != null -> viewModel.closePriceEditor()
            state.aliasEditor != null -> viewModel.closeAliasEditor()
            state.showRecipeForm -> viewModel.closeRecipeForm()
            state.showCatalogForm -> viewModel.closeCatalogForm()
            state.selectedDetail != null -> viewModel.closeProductDetail()
            destination == MainWorkspaceDestination.PELANGGAN && t16State?.selectedDetail != null -> {
                t16ViewModel?.closeCustomerDetail()
            }
            destination == MainWorkspaceDestination.RIWAYAT && t11State?.selectedDetail != null -> {
                t11ViewModel?.closeTransactionDetail()
            }
            (lainnyaSubScreen == LainnyaSubScreen.PURCHASES ||
                lainnyaSubScreen == LainnyaSubScreen.STOCK_INVENTORY) &&
                t06State?.selectedPurchaseDetail != null -> {
                t06ViewModel.closePurchaseDetail()
            }
            lainnyaSubScreen == LainnyaSubScreen.STOCK_ADJUSTMENT && t06State?.adjustmentForm?.showConfirmation == true -> {
                t06ViewModel.backFromStockAdjustmentConfirmation()
            }
            lainnyaSubScreen == LainnyaSubScreen.STOCK_OPNAME && t18OpnameState?.selectedDetail != null -> {
                t18OpnameViewModel.closeDetail()
            }
            destination == MainWorkspaceDestination.LAINNYA && lainnyaSubScreen != LainnyaSubScreen.MENU -> {
                navigateBackFromLainnyaSubScreen()
            }
            destination != MainWorkspaceDestination.BERANDA -> navigateBottom(MainWorkspaceDestination.BERANDA)
            else -> showLogoutConfirm = true
        }
    }

    val roleDisplayText = if (state.isOwner) "Pemilik" else "Kasir"
    val effectiveDisplayName = userDisplayName.ifBlank { roleDisplayText }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("t05_root_screen")
    ) {
        val isWide = maxWidth >= 840.dp
        val isPhoneDetailView = !isWide && state.selectedDetail != null &&
            (destination == MainWorkspaceDestination.BERANDA ||
                (destination == MainWorkspaceDestination.LAINNYA && lainnyaSubScreen == LainnyaSubScreen.CATALOG))
        val isInLainnyaSubPage = destination == MainWorkspaceDestination.LAINNYA &&
            lainnyaSubScreen != LainnyaSubScreen.MENU

        val shellChromeColor = posShellChromeColor()
        val shellContentColor = posShellContentColor()
        val shellDisabledContentColor = posShellDisabledContentColor()
        val shellSelectedIndicatorColor = posShellSelectedIndicatorColor()
        val navDividerColor = shellContentColor.copy(alpha = 0.24f)
        val isDark = LocalPosDarkTheme.current
        val currentView = LocalView.current

        LaunchedEffect(isPhoneDetailView, isDark) {
            val window = currentView.context.findActivityOrNull()?.window ?: return@LaunchedEffect
            val useLightStatusIcons = isDark || !isPhoneDetailView
            val controller = WindowInsetsControllerCompat(window, currentView)
            controller.isAppearanceLightStatusBars = !useLightStatusIcons
            controller.isAppearanceLightNavigationBars = !useLightStatusIcons
        }

        val navRailColors = NavigationRailItemDefaults.colors(
            selectedIconColor = PosAccentLight,
            selectedTextColor = shellContentColor,
            indicatorColor = shellSelectedIndicatorColor,
            unselectedIconColor = shellContentColor.copy(alpha = 0.72f),
            unselectedTextColor = shellContentColor.copy(alpha = 0.72f),
            disabledIconColor = shellDisabledContentColor.copy(alpha = 0.45f),
            disabledTextColor = shellDisabledContentColor.copy(alpha = 0.45f)
        )

        val isBerandaDashboard = destination == MainWorkspaceDestination.BERANDA && !isPhoneDetailView
        val scaffoldInsets = if (isBerandaDashboard) {
            WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
        } else {
            WindowInsets.safeDrawing
        }

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = scaffoldInsets,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                if (!isPhoneDetailView && !isBerandaDashboard) {
                    Surface(
                        color = shellChromeColor,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp
                    ) {
                        Column {
                            TopAppBar(
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = shellChromeColor,
                                    scrolledContainerColor = shellChromeColor,
                                    titleContentColor = shellContentColor,
                                    navigationIconContentColor = shellContentColor,
                                    actionIconContentColor = shellContentColor
                                ),
                                navigationIcon = {
                                    if (isInLainnyaSubPage) {
                                        IconButton(
                                            onClick = ::navigateBackFromLainnyaSubScreen,
                                            modifier = Modifier.testTag("t05_lainnya_sub_back")
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                                contentDescription = "Kembali ke menu sebelumnya"
                                            )
                                        }
                                    }
                                },
                                title = {
                                    if (isInLainnyaSubPage) {
                                        Column {
                                            Text(
                                                text = lainnyaSubScreenTitle(lainnyaSubScreen, selectedLainnyaCategory),
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = state.storeName.ifBlank { stringResource(R.string.app_name) },
                                                style = MaterialTheme.typography.labelMedium,
                                                color = shellContentColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    } else {
                                        // Store Name + read-only Role badge side-by-side (TC-UI-04)
                                        Column {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = state.storeName.ifBlank { stringResource(R.string.app_name) },
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = shellContentColor,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier
                                                        .weight(1f, fill = false)
                                                        .testTag("t05_header_store_name")
                                                )
                                                T05RoleBadge(
                                                    isOwner = state.isOwner,
                                                    modifier = Modifier.testTag("t05_header_role_badge")
                                                )
                                            }
                                            Text(
                                                text = "$effectiveDisplayName • Offline Lokal",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = shellContentColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                },
                                actions = {
                                    Row(
                                        modifier = Modifier.padding(end = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (!isInLainnyaSubPage) {
                                            T05StatusChip(
                                                text = licenseSummaryChipText(licenseSummary),
                                                severity = licenseSummarySeverity(licenseSummary),
                                                onJadeHeader = true,
                                                modifier = Modifier.widthIn(max = 136.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { showAccountSheet = true },
                                            modifier = Modifier.testTag("t05_account_menu_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.AccountCircle,
                                                contentDescription = "Informasi akun dan profil pengguna",
                                                tint = shellContentColor
                                            )
                                        }
                                    }
                                }
                            )
                            HorizontalDivider(thickness = 1.dp, color = navDividerColor)
                        }
                    }
                }
            },
            bottomBar = {
                if (!isWide && !isPhoneDetailView) {
                    Surface(
                        color = shellChromeColor,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                        ) {
                            HorizontalDivider(thickness = 1.dp, color = navDividerColor)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(64.dp)
                                    .selectableGroup()
                                    .padding(horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MainWorkspaceDestination.entries.forEach { dest ->
                                    val selected = destination == dest
                                    val itemEnabled = isBottomDestinationEnabled(dest)
                                    val iconTint = when {
                                        !itemEnabled -> shellDisabledContentColor.copy(alpha = 0.45f)
                                        selected -> PosAccentLight
                                        else -> shellContentColor.copy(alpha = 0.72f)
                                    }
                                    val labelColor = when {
                                        !itemEnabled -> shellDisabledContentColor.copy(alpha = 0.45f)
                                        selected -> shellContentColor
                                        else -> shellContentColor.copy(alpha = 0.72f)
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .selectable(
                                                selected = selected,
                                                enabled = itemEnabled,
                                                role = Role.Tab,
                                                onClick = { navigateBottom(dest) }
                                            )
                                            .testTag("t05_nav_${dest.name.lowercase()}"),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(32.dp)
                                                .height(2.5.dp)
                                                .clip(CircleShape)
                                                .background(if (selected) PosAccentGreen else Color.Transparent)
                                        )
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(vertical = 2.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (selected) shellSelectedIndicatorColor else Color.Transparent
                                                    )
                                                    .padding(horizontal = 12.dp, vertical = 2.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = mainDestinationIcon(dest, selected),
                                                    contentDescription = mainDestinationContentDescription(
                                                        dest,
                                                        itemEnabled
                                                    ),
                                                    tint = iconTint,
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = mainDestinationLabel(dest),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 11.sp,
                                                    lineHeight = 14.sp,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = labelColor,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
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
                if (isWide) {
                    NavigationRail(
                        containerColor = shellChromeColor,
                        windowInsets = WindowInsets(0),
                        modifier = Modifier
                            .fillMaxHeight()
                            .then(if (isBerandaDashboard) Modifier.statusBarsPadding() else Modifier)
                    ) {
                        Spacer(modifier = Modifier.height(8.dp))
                        MainWorkspaceDestination.entries.forEach { dest ->
                            val selected = destination == dest
                            val itemEnabled = isBottomDestinationEnabled(dest)
                            NavigationRailItem(
                                selected = selected,
                                enabled = itemEnabled,
                                onClick = { navigateBottom(dest) },
                                alwaysShowLabel = true,
                                colors = navRailColors,
                                icon = {
                                    Icon(
                                        imageVector = mainDestinationIcon(dest, selected),
                                        contentDescription = mainDestinationContentDescription(dest, itemEnabled),
                                        modifier = Modifier.size(22.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = mainDestinationLabel(dest),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 11.sp,
                                            lineHeight = 14.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("t05_rail_${dest.name.lowercase()}")
                            )
                        }
                    }
                    VerticalDivider(thickness = 1.dp, color = navDividerColor)
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    when (destination) {
                        MainWorkspaceDestination.BERANDA -> {
                            WorkspaceBerandaScreen(
                                state = state,
                                licenseSummary = licenseSummary,
                                isWide = isWide,
                                onOpenCatalogInLainnya = { openLainnyaSubScreen(LainnyaSubScreen.CATALOG) },
                                onOpenUnpricedCatalog = {
                                    viewModel.resetAllCatalogFilters()
                                    viewModel.toggleUnpricedFilter(true)
                                    openLainnyaSubScreen(LainnyaSubScreen.CATALOG)
                                },
                                onOpenRecipes = if (state.isOwner) {
                                    { openLainnyaSubScreen(LainnyaSubScreen.RECIPES) }
                                } else {
                                    null
                                },
                                onOpenStockInventory = if (state.isOwner && t06ViewModel != null) {
                                    { openLainnyaSubScreen(LainnyaSubScreen.STOCK_INVENTORY) }
                                } else {
                                    null
                                },
                                onOpenReports = if (state.isOwner && t14ViewModel != null) {
                                    { openLainnyaSubScreen(LainnyaSubScreen.REPORTS) }
                                } else {
                                    null
                                },
                                onOpenCart = if (t07ViewModel != null) {
                                    { navigateBottom(MainWorkspaceDestination.TRANSAKSI) }
                                } else {
                                    null
                                },
                                onOpenCashSession = if (t10ViewModel != null) {
                                    { openLainnyaSubScreen(LainnyaSubScreen.CASH_SESSION) }
                                } else {
                                    null
                                },
                                cashSessionSubtitle = t10State?.let { cs ->
                                    when {
                                        cs.ownActiveSummary != null -> "Aktif • ${formatRupiahId(cs.ownActiveSummary!!.expectedCash)}"
                                        cs.activeState?.lockingOpenSession != null -> "Terkunci (${cs.activeState!!.lockingOpenSession!!.cashierName})"
                                        else -> "Belum ada sesi aktif"
                                    }
                                },
                                onDismissBanner = viewModel::clearBanner,
                                userDisplayName = effectiveDisplayName,
                                pendingApprovalCount = if (state.isOwner) t09State?.pendingApprovals?.size ?: 0 else 0,
                                onOpenAccountSheet = { showAccountSheet = true },
                                onOpenPendingApprovals = if (state.isOwner) {
                                    { openLainnyaSubScreen(LainnyaSubScreen.USAGE_LIMITS) }
                                } else {
                                    null
                                },
                                onOpenLicenseStatus = openLicenseAction,
                                onOpenHistory = if (t11ViewModel != null) {
                                    { navigateBottom(MainWorkspaceDestination.RIWAYAT) }
                                } else {
                                    null
                                },
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onSubmitSearch = { openLainnyaSubScreen(LainnyaSubScreen.CATALOG) },
                                onApplyCatalogFilters = viewModel::applyCatalogFilters,
                                onResetAllFilters = viewModel::resetAllCatalogFilters,
                                onRetryLoad = viewModel::loadAll
                            )
                        }

                        MainWorkspaceDestination.LAINNYA -> {
                            when (lainnyaSubScreen) {
                                LainnyaSubScreen.MENU -> {
                                    WorkspaceLainnyaScreen(
                                        state = state,
                                        licenseSummary = licenseSummary,
                                        currentThemeMode = currentThemeMode,
                                        isWide = isWide,
                                        activeCashierCount = userMgmtState?.cashiers?.count { it.user.isActive },
                                        totalCashierCount = userMgmtState?.cashiers?.size,
                                        centralUnpricedCount = t15State?.unpricedItems?.size ?: 0,
                                        onSelectCategory = ::openLainnyaCategory,
                                        onRequestLogout = { showLogoutConfirm = true },
                                        onDismissBanner = viewModel::clearBanner
                                    )
                                }

                                LainnyaSubScreen.CATEGORY_DETAIL -> {
                                    val activeCategory = selectedLainnyaCategory
                                    if (activeCategory == null) {
                                        WorkspaceLainnyaScreen(
                                            state = state,
                                            licenseSummary = licenseSummary,
                                            currentThemeMode = currentThemeMode,
                                            isWide = isWide,
                                            activeCashierCount = userMgmtState?.cashiers?.count { it.user.isActive },
                                            totalCashierCount = userMgmtState?.cashiers?.size,
                                            centralUnpricedCount = t15State?.unpricedItems?.size ?: 0,
                                            onSelectCategory = ::openLainnyaCategory,
                                            onRequestLogout = { showLogoutConfirm = true },
                                            onDismissBanner = viewModel::clearBanner
                                        )
                                    } else {
                                        WorkspaceLainnyaCategoryDetailScreen(
                                            category = activeCategory,
                                            state = state,
                                            licenseSummary = licenseSummary,
                                            currentThemeMode = currentThemeMode,
                                            isWide = isWide,
                                            onSelectThemeMode = onSelectThemeMode,
                                            onOpenCatalog = {
                                                openLainnyaSubScreen(LainnyaSubScreen.CATALOG, preserveCategory = true)
                                            },
                                            onOpenRecipes = {
                                                openLainnyaSubScreen(LainnyaSubScreen.RECIPES, preserveCategory = true)
                                            },
                                            onOpenUsageLimits = {
                                                openLainnyaSubScreen(LainnyaSubScreen.USAGE_LIMITS, preserveCategory = true)
                                            },
                                            onOpenLicenseStatus = openLicenseAction,
                                            onOpenUsers = if (userManagementViewModel != null) {
                                                { openLainnyaSubScreen(LainnyaSubScreen.USERS, preserveCategory = true) }
                                            } else {
                                                null
                                            },
                                            activeCashierCount = userMgmtState?.cashiers?.count { it.user.isActive },
                                            totalCashierCount = userMgmtState?.cashiers?.size,
                                            onOpenPurchases = if (t06ViewModel != null) {
                                                { openLainnyaSubScreen(LainnyaSubScreen.PURCHASES, preserveCategory = true) }
                                            } else {
                                                null
                                            },
                                            onOpenStockInventory = if (t06ViewModel != null) {
                                                { openLainnyaSubScreen(LainnyaSubScreen.STOCK_INVENTORY, preserveCategory = true) }
                                            } else {
                                                null
                                            },
                                            onOpenStockAdjustment = if (t06ViewModel != null) {
                                                { openLainnyaSubScreen(LainnyaSubScreen.STOCK_ADJUSTMENT, preserveCategory = true) }
                                            } else {
                                                null
                                            },
                                            onOpenStockOpname = if (t18OpnameViewModel != null) {
                                                { openLainnyaSubScreen(LainnyaSubScreen.STOCK_OPNAME, preserveCategory = true) }
                                            } else {
                                                null
                                            },
                                            onOpenNonSaleStockOut = if (t18NonSaleViewModel != null) {
                                                { openLainnyaSubScreen(LainnyaSubScreen.NON_SALE_STOCK_OUT, preserveCategory = true) }
                                            } else {
                                                null
                                            },
                                            canPerformStockOpname = t18OpnameState?.canPerform == true,
                                            canRequestNonSaleOut = t18NonSaleState?.canRequest == true,
                                            onOpenReports = if (t14ViewModel != null) {
                                                { openLainnyaSubScreen(LainnyaSubScreen.REPORTS, preserveCategory = true) }
                                            } else {
                                                null
                                            },
                                            onOpenMethanolWashConfig = if (t07ViewModel != null) {
                                                { openLainnyaSubScreen(LainnyaSubScreen.METHANOL_WASH_CONFIG, preserveCategory = true) }
                                            } else {
                                                null
                                            },
                                            methanolWashConfigSubtitle = t07State?.takeIf { state.isOwner }?.ownerWashConfigForm?.let { form ->
                                                if (form.hasLoadedConfig) {
                                                    if (form.enabled && form.mlPerBottleRaw.isNotBlank()) {
                                                        "Aktif • ${form.mlPerBottleRaw} ml/botol (selalu gratis)"
                                                    } else {
                                                        "Nonaktif • layanan selalu gratis"
                                                    }
                                                } else {
                                                    null
                                                }
                                            },
                                            onOpenDiscounts = if (t08ViewModel != null) {
                                                { openLainnyaSubScreen(LainnyaSubScreen.DISCOUNTS, preserveCategory = true) }
                                            } else {
                                                null
                                            },
                                            discountsSubtitle = t08State?.takeIf { state.isOwner }?.let { ds ->
                                                val activeCount = ds.policies.count { it.isActive }
                                                if (activeCount == 0) {
                                                    "Belum ada aturan diskon aktif."
                                                } else {
                                                    "$activeCount aturan diskon aktif"
                                                }
                                            },
                                            onOpenPromotionsLoyalty = if (t17ViewModel != null) {
                                                { openLainnyaSubScreen(LainnyaSubScreen.PROMOTIONS_LOYALTY, preserveCategory = true) }
                                            } else {
                                                null
                                            },
                                            promotionsLoyaltySubtitle = t17State?.let { ts ->
                                                val activeCount = ts.rules.count { it.isActive }
                                                if (activeCount == 0) {
                                                    "Belum ada promosi aktif."
                                                } else {
                                                    "$activeCount promosi aktif • Poin & loyalitas"
                                                }
                                            },
                                            onOpenCashSession = if (t10ViewModel != null) {
                                                { openLainnyaSubScreen(LainnyaSubScreen.CASH_SESSION, preserveCategory = true) }
                                            } else {
                                                null
                                            },
                                            cashSessionSubtitle = t10State?.let { cs ->
                                                when {
                                                    cs.ownActiveSummary != null -> "Sesi aktif • Ekspektasi ${formatRupiahId(cs.ownActiveSummary!!.expectedCash)}"
                                                    cs.activeState?.lockingOpenSession != null -> "Terkunci oleh ${cs.activeState!!.lockingOpenSession!!.cashierName}"
                                                    else -> "Kelola pembukaan kas, pergerakan kas, dan penutupan sesi kasir."
                                                }
                                            },
                                            onOpenQrActivation = onOpenQrActivation,
                                            onOpenStoreProfile = onOpenStoreProfile,
                                            onOpenBackupRestore = if (t13ViewModel != null) {
                                                { openLainnyaSubScreen(LainnyaSubScreen.BACKUP_RESTORE, preserveCategory = true) }
                                            } else {
                                                null
                                            },
                                            backupRestoreSubtitle = t13State?.takeIf { state.isOwner }?.let { bs ->
                                                val st = bs.status
                                                when {
                                                    st == null -> "Backup otomatis harian, enkripsi lokal, ekspor & restore terverifikasi"
                                                    !st.recoveryKeyStatus.initialized -> "Recovery key OWNER belum diaktifkan"
                                                    st.backups.isEmpty() -> "Recovery key aktif • belum ada arsip backup"
                                                    else -> "${st.backups.size}/${st.maxGenerations} generasi backup tersimpan"
                                                }
                                            },
                                            onOpenCentralCatalog = if (t15ViewModel != null) {
                                                { openLainnyaSubScreen(LainnyaSubScreen.CENTRAL_CATALOG, preserveCategory = true) }
                                            } else {
                                                null
                                            },
                                            onOpenCentralUnpriced = if (t15ViewModel != null) {
                                                { openLainnyaSubScreen(LainnyaSubScreen.CENTRAL_UNPRICED, preserveCategory = true) }
                                            } else {
                                                null
                                            },
                                            centralUnpricedCount = t15State?.unpricedItems?.size ?: 0,
                                            onOpenBlendAssistant = if (t21ViewModel != null) {
                                                { openLainnyaSubScreen(LainnyaSubScreen.BLEND_ASSISTANT, preserveCategory = true) }
                                            } else {
                                                null
                                            },
                                            isEssentialOilModuleEnabled = state.isOwner && t22State?.moduleEnabled == true,
                                            onToggleEssentialOilModule = if (state.isOwner && t22ViewModel != null) {
                                                { enabled -> t22ViewModel.setModuleEnabled(enabled) }
                                            } else {
                                                null
                                            },
                                            onOpenEssentialOilAssistant = if (state.isOwner && t22ViewModel != null && t22State?.moduleEnabled == true) {
                                                { openLainnyaSubScreen(LainnyaSubScreen.ESSENTIAL_OIL_ASSISTANT, preserveCategory = true) }
                                            } else {
                                                null
                                            },
                                            onOwnerOnlyLockedClick = ::showOwnerOnlyNotice,
                                            onDismissBanner = viewModel::clearBanner
                                        )
                                    }
                                }

                                LainnyaSubScreen.CATALOG -> {
                                    val detail = state.selectedDetail
                                    if (isWide) {
                                        Row(modifier = Modifier.fillMaxSize()) {
                                            CatalogScreen(
                                                state = state,
                                                t06State = if (state.isOwner) t06State else null,
                                                onSearchQueryChange = viewModel::updateSearchQuery,
                                                onSelectTypeFilter = viewModel::selectProductTypeFilter,
                                                onToggleUnpricedOnly = viewModel::toggleUnpricedFilter,
                                                onSelectGenderFilter = viewModel::selectGenderFilter,
                                                onSelectFamilyFilter = viewModel::selectFamilyFilter,
                                                onSetSortOption = viewModel::setSortOption,
                                                onApplyCatalogFilters = viewModel::applyCatalogFilters,
                                                onResetAllFilters = viewModel::resetAllCatalogFilters,
                                                onToggleIncludeInactive = viewModel::toggleIncludeInactive,
                                                onOpenCreateCatalog = viewModel::openCreateCatalogForm,
                                                   onOpenProductDetail = { viewModel.openProductDetail(it.productId) },
                                                onRetryLoad = viewModel::loadAll,
                                                onDismissBanner = viewModel::clearBanner,
                                                modifier = Modifier.weight(0.50f)
                                            )
                                            VerticalDivider(color = MaterialTheme.colorScheme.outline)
                                            if (detail != null) {
                                                val detailBalance = if (state.isOwner) {
                                                    detail.linkedInventoryItem?.id?.let { itemId ->
                                                        t06State?.balances?.firstOrNull { it.item.id == itemId }
                                                    }
                                                } else {
                                                    null
                                                }
                                                CatalogDetailPane(
                                                    detail = detail,
                                                    state = state,
                                                    inventoryBalance = detailBalance,
                                                    onBack = viewModel::closeProductDetail,
                                                    onOpenEdit = viewModel::openEditCatalogForm,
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
                                                        subtitle = "Ketuk salah satu item di sebelah kiri untuk melihat identitas parfum, notes, harga jual, dan simulasi takaran.",
                                                        testTag = "t05_detail_placeholder"
                                                    )
                                                }
                                            }
                                        }
                                    } else if (detail != null) {
                                        val detailBalance = if (state.isOwner) {
                                            detail.linkedInventoryItem?.id?.let { itemId ->
                                                t06State?.balances?.firstOrNull { it.item.id == itemId }
                                            }
                                        } else {
                                            null
                                        }
                                        CatalogDetailPane(
                                            detail = detail,
                                            state = state,
                                            inventoryBalance = detailBalance,
                                            onBack = viewModel::closeProductDetail,
                                            onOpenEdit = viewModel::openEditCatalogForm,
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
                                            t06State = if (state.isOwner) t06State else null,
                                            onSearchQueryChange = viewModel::updateSearchQuery,
                                            onSelectTypeFilter = viewModel::selectProductTypeFilter,
                                            onToggleUnpricedOnly = viewModel::toggleUnpricedFilter,
                                            onSelectGenderFilter = viewModel::selectGenderFilter,
                                            onSelectFamilyFilter = viewModel::selectFamilyFilter,
                                            onSetSortOption = viewModel::setSortOption,
                                            onApplyCatalogFilters = viewModel::applyCatalogFilters,
                                            onResetAllFilters = viewModel::resetAllCatalogFilters,
                                            onToggleIncludeInactive = viewModel::toggleIncludeInactive,
                                            onOpenCreateCatalog = viewModel::openCreateCatalogForm,
                                            onOpenProductDetail = { viewModel.openProductDetail(it.productId) },
                                            onRetryLoad = viewModel::loadAll,
                                            onDismissBanner = viewModel::clearBanner
                                        )
                                    }
                                }

                                LainnyaSubScreen.RECIPES -> {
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

                                LainnyaSubScreen.USAGE_LIMITS -> {
                                    if (state.isOwner) {
                                        UsageLimitsScreen(
                                            state = state,
                                            onOpenEditor = viewModel::openUsageLimitEditor,
                                            onDismissBanner = viewModel::clearBanner,
                                            pendingApprovals = t09State?.pendingApprovals.orEmpty(),
                                            isMutatingApproval = t09State?.isMutatingApproval == true,
                                            t09Banner = t09State?.banner,
                                            onDismissT09Banner = t09ViewModel?.let { vm -> vm::clearBanner },
                                            onApproveUsage = t09ViewModel?.let { vm ->
                                                { approvalId -> vm.decideApproval(approvalId, approve = true) }
                                            },
                                            onRejectUsage = t09ViewModel?.let { vm ->
                                                { approvalId -> vm.decideApproval(approvalId, approve = false) }
                                            }
                                        )
                                    }
                                }

                                LainnyaSubScreen.METHANOL_WASH_CONFIG -> {
                                    if (state.isOwner && t07ViewModel != null && t07State != null) {
                                        MethanolWashConfigScreen(
                                            state = t07State,
                                            isWide = isWide,
                                            onToggleEnabled = t07ViewModel::toggleOwnerWashEnabled,
                                            onMlPerBottleChange = t07ViewModel::updateOwnerWashMlInput,
                                            onSave = t07ViewModel::saveOwnerWashConfig
                                        )
                                    }
                                }

                                LainnyaSubScreen.DISCOUNTS -> {
                                    if (state.isOwner && t08ViewModel != null && t08State != null) {
                                        DiscountPolicyOwnerScreen(
                                            state = t08State,
                                            isWide = isWide,
                                            onOpenCreate = t08ViewModel::openCreateForm,
                                            onOpenEdit = t08ViewModel::openEditForm,
                                            onDeactivate = t08ViewModel::deactivatePolicy,
                                            onDismissBanner = t08ViewModel::clearBanner,
                                            onUpdateForm = t08ViewModel::updateForm,
                                            onToggleTargetProduct = t08ViewModel::toggleTargetProduct,
                                            onSetHasNoEndDate = t08ViewModel::setHasNoEndDate,
                                            onApplyEndDatePresetDays = t08ViewModel::applyEndDatePresetDays,
                                            onSubmitForm = t08ViewModel::submitForm,
                                            onCloseForm = t08ViewModel::closeForm
                                        )
                                    }
                                }

                                LainnyaSubScreen.PROMOTIONS_LOYALTY -> {
                                    if (t17ViewModel != null && t17State != null) {
                                        T17PromotionLoyaltyScreen(
                                            state = t17State,
                                            onSelectTab = t17ViewModel::selectTab,
                                            onOpenCreatePromotion = t17ViewModel::openCreatePromotionDialog,
                                            onOpenEditPromotion = t17ViewModel::openEditPromotionDialog,
                                            onTogglePromotionActive = t17ViewModel::togglePromotionActive,
                                            onUpdateConfigForm = t17ViewModel::updateConfigForm,
                                            onSaveConfig = t17ViewModel::saveLoyaltyConfig,
                                            onDismissBanner = t17ViewModel::clearBanner
                                        )
                                    }
                                }

                                LainnyaSubScreen.USERS -> {
                                    if (state.isOwner && userManagementViewModel != null && userMgmtState != null) {
                                        UserManagementScreen(
                                            state = userMgmtState,
                                            isWide = isWide,
                                            onOpenCreate = userManagementViewModel::openCreateDialog,
                                            onOpenRename = userManagementViewModel::openRenameDialog,
                                            onOpenPermissions = userManagementViewModel::openPermissionsDialog,
                                            onOpenResetPin = userManagementViewModel::openResetPinDialog,
                                            onOpenToggleActive = userManagementViewModel::openToggleActiveDialog,
                                            onRefresh = userManagementViewModel::loadCashiers,
                                            onDismissBanner = userManagementViewModel::clearBanner
                                        )
                                    }
                                }

                                LainnyaSubScreen.PURCHASES -> {
                                    if (state.isOwner && t06ViewModel != null && t06State != null) {
                                        val detail = t06State.selectedPurchaseDetail
                                        if (detail != null) {
                                            PurchaseDetailAndCorrectionScreen(
                                                detail = detail,
                                                isLoadingDetail = t06State.isLoadingDetail,
                                                banner = t06State.banner,
                                                isWide = isWide,
                                                onBack = t06ViewModel::closePurchaseDetail,
                                                onOpenCorrection = t06ViewModel::openCorrectionDialog,
                                                onDismissBanner = t06ViewModel::clearBanner
                                            )
                                        } else {
                                            PurchaseReceiptsScreen(
                                                state = t06State,
                                                isWide = isWide,
                                                onOpenPurchaseForm = t06ViewModel::openPurchaseForm,
                                                onOpenPurchaseDetail = t06ViewModel::openPurchaseDetail,
                                                onRefresh = t06ViewModel::loadAll,
                                                onDismissBanner = t06ViewModel::clearBanner,
                                                onDismissSuccess = t06ViewModel::dismissLastPurchaseSuccess,
                                                onOpenAddAlcohol = { t06ViewModel.openAlcoholForm(null) }
                                            )
                                        }
                                    }
                                }

                                LainnyaSubScreen.STOCK_INVENTORY -> {
                                    if (state.isOwner && t06ViewModel != null && t06State != null) {
                                        val detail = t06State.selectedPurchaseDetail
                                        if (detail != null) {
                                            PurchaseDetailAndCorrectionScreen(
                                                detail = detail,
                                                isLoadingDetail = t06State.isLoadingDetail,
                                                banner = t06State.banner,
                                                isWide = isWide,
                                                onBack = t06ViewModel::closePurchaseDetail,
                                                onOpenCorrection = t06ViewModel::openCorrectionDialog,
                                                onDismissBanner = t06ViewModel::clearBanner
                                            )
                                        } else {
                                            StockInventoryAndAdjustmentScreen(
                                                state = t06State,
                                                isWide = isWide,
                                                onSelectTab = t06ViewModel::selectStockTab,
                                                onSelectItemFilter = t06ViewModel::selectItemFilter,
                                                onOpenAdjustmentForm = {
                                                    openLainnyaSubScreen(LainnyaSubScreen.STOCK_ADJUSTMENT, preserveCategory = true)
                                                },
                                                onRefresh = t06ViewModel::loadAll,
                                                onDismissBanner = t06ViewModel::clearBanner,
                                                onDismissSuccess = t06ViewModel::dismissLastAdjustmentSuccess,
                                                onOpenPurchaseForm = { t06ViewModel.openPurchaseForm() },
                                                onOpenPurchaseDetail = t06ViewModel::openPurchaseDetail,
                                                onDismissPurchaseSuccess = t06ViewModel::dismissLastPurchaseSuccess
                                            )
                                        }
                                    }
                                }

                                LainnyaSubScreen.STOCK_ADJUSTMENT -> {
                                    if (state.isOwner && t06ViewModel != null && t06State != null) {
                                        StockAdjustmentScreen(
                                            state = t06State,
                                            isWide = isWide,
                                            onSearchQueryChange = t06ViewModel::updateAdjustmentSearchQuery,
                                            onSelectItem = t06ViewModel::selectAdjustmentItem,
                                            onSelectDirection = t06ViewModel::selectAdjustmentDirection,
                                            onSelectCategory = t06ViewModel::selectAdjustmentCategory,
                                            onUpdateFields = t06ViewModel::updateAdjustmentFields,
                                            onReview = t06ViewModel::reviewStockAdjustment,
                                            onBackToEdit = t06ViewModel::backFromStockAdjustmentConfirmation,
                                            onSubmitConfirm = t06ViewModel::submitStockAdjustment,
                                            onStartNewAdjustment = { t06ViewModel.openStockAdjustmentPage(forceReset = true) },
                                            onRefresh = t06ViewModel::loadAll,
                                            onDismissBanner = t06ViewModel::clearBanner,
                                            onDismissSuccess = t06ViewModel::dismissLastAdjustmentSuccess
                                        )
                                    }
                                }

                                LainnyaSubScreen.STOCK_OPNAME -> {
                                    if (t18OpnameViewModel != null && t18OpnameState != null) {
                                        T18StockOpnameScreen(
                                            state = t18OpnameState,
                                            isWide = isWide,
                                            onSelectStatusFilter = t18OpnameViewModel::selectStatusFilter,
                                            onOpenCreateDialog = t18OpnameViewModel::openCreateDialog,
                                            onOpenDetail = t18OpnameViewModel::openDetail,
                                            onCloseDetail = t18OpnameViewModel::closeDetail,
                                            onUpdateCountInput = t18OpnameViewModel::updateCountInput,
                                            onSaveDraftCounts = t18OpnameViewModel::saveDraftCounts,
                                            onCompleteCounting = t18OpnameViewModel::completeCounting,
                                            onOpenApproveDialog = t18OpnameViewModel::openApproveDialog,
                                            onOpenRejectDialog = t18OpnameViewModel::openRejectDialog,
                                            onOpenCancelDialog = t18OpnameViewModel::openCancelDialog,
                                            onRefresh = t18OpnameViewModel::loadList,
                                            onDismissBanner = t18OpnameViewModel::clearBanner
                                        )
                                    }
                                }

                                LainnyaSubScreen.NON_SALE_STOCK_OUT -> {
                                    if (t18NonSaleViewModel != null && t18NonSaleState != null) {
                                        T18NonSaleStockOutScreen(
                                            state = t18NonSaleState,
                                            isWide = isWide,
                                            onSelectStatusFilter = t18NonSaleViewModel::selectStatusFilter,
                                            onOpenFormDialog = t18NonSaleViewModel::openFormDialog,
                                            onOpenApproveDialog = t18NonSaleViewModel::openApproveDialog,
                                            onOpenRejectDialog = t18NonSaleViewModel::openRejectDialog,
                                            onRefresh = t18NonSaleViewModel::loadAll,
                                            onDismissBanner = t18NonSaleViewModel::clearBanner
                                        )
                                    }
                                }

                                LainnyaSubScreen.REPORTS -> {
                                    if (state.isOwner && t14ViewModel != null && t14State != null) {
                                        T14BasicReportScreen(
                                            state = t14State,
                                            isWide = isWide,
                                            onSelectPreset = t14ViewModel::selectPreset,
                                            onUpdateCustomDates = t14ViewModel::updateCustomDates,
                                            onApplyCustomRange = t14ViewModel::applyCustomRange,
                                            onRefresh = t14ViewModel::loadReport,
                                            onDismissBanner = t14ViewModel::clearBanner,
                                            onSelectTab = t14ViewModel::selectTab,
                                            onSelectExpiryThreshold = t14ViewModel::selectExpiryThreshold,
                                            onSelectReorderThreshold = t14ViewModel::selectReorderThreshold
                                        )
                                    }
                                }

                                LainnyaSubScreen.CASH_SESSION -> {
                                    if (t10ViewModel != null && t10State != null) {
                                        T10CashScreen(
                                            state = t10State,
                                            isWide = isWide,
                                            onDismissBanner = t10ViewModel::clearBanner,
                                            onUpdateOpeningCashRaw = t10ViewModel::updateOpeningCashRaw,
                                            onSubmitOpenSession = t10ViewModel::submitOpenCashSession,
                                            onOpenMovementDialog = t10ViewModel::openMovementDialog,
                                            onOpenCloseDialog = t10ViewModel::openCloseSessionDialog,
                                            onSelectSession = t10ViewModel::selectSession,
                                            onOpenOwnerCorrection = t10ViewModel::openOwnerCorrectionDialog
                                        )
                                    }
                                }

                                LainnyaSubScreen.BACKUP_RESTORE -> {
                                    if (state.isOwner && t13ViewModel != null && t13State != null) {
                                        T13BackupScreen(
                                            state = t13State,
                                            isWide = isWide,
                                            onRefresh = t13ViewModel::loadStatus,
                                            onInitializeRecoveryKey = t13ViewModel::initializeRecoveryKeyOnce,
                                            onCreateManualBackup = t13ViewModel::createManualBackup,
                                            onExportBackup = t13ViewModel::requestExportBackup,
                                            onSelectExternalRestore = t13ViewModel::requestOpenExternalBackupPicker,
                                            onRestoreFromLocal = { meta ->
                                                t13ViewModel.openRestoreFromLocal(meta.backupId, meta.fileName)
                                            },
                                            onDismissBanner = t13ViewModel::clearBanner
                                        )
                                    }
                                }

                                LainnyaSubScreen.CENTRAL_CATALOG -> {
                                    if (state.isOwner && t15ViewModel != null && t15State != null) {
                                        T15CentralCatalogScreen(
                                            state = t15State,
                                            isWide = isWide,
                                            onRefresh = t15ViewModel::refreshAll,
                                            onSearchQueryChange = t15ViewModel::updateSearchQuery,
                                            onSelectStatusFilter = t15ViewModel::selectStatusFilter,
                                            onSelectGender = t15ViewModel::selectGender,
                                            onSelectFamily = t15ViewModel::selectFamily,
                                            onSelectSeason = t15ViewModel::selectSeason,
                                            onSelectTime = t15ViewModel::selectTime,
                                            onResetFilters = t15ViewModel::resetFilters,
                                            onLoadNextPage = t15ViewModel::loadNextPage,
                                            onOpenDetail = t15ViewModel::openDetail,
                                            onCloseDetail = t15ViewModel::closeDetail,
                                            onToggleSelection = t15ViewModel::toggleSelection,
                                            onOpenUnpricedScreen = {
                                                openLainnyaSubScreen(LainnyaSubScreen.CENTRAL_UNPRICED, preserveCategory = true)
                                            },
                                            onOpenQrActivation = onOpenQrActivation,
                                            onDismissBanner = t15ViewModel::clearBanner,
                                            onApplyFilters = t15ViewModel::applyFilters
                                        )
                                    }
                                }

                                LainnyaSubScreen.CENTRAL_UNPRICED -> {
                                    if (state.isOwner && t15ViewModel != null && t15State != null) {
                                        T15UnpricedCentralCatalogScreen(
                                            state = t15State,
                                            isWide = isWide,
                                            onRefresh = t15ViewModel::loadUnpricedItems,
                                            onToggleCheck = t15ViewModel::toggleUnpricedCheck,
                                            onToggleSelectAll = t15ViewModel::toggleSelectAllUnpriced,
                                            onBulkPriceChange = t15ViewModel::updateBulkPriceInput,
                                            onApplyBulkPrice = t15ViewModel::applyBulkPrice,
                                            onIndividualPriceChange = t15ViewModel::updateIndividualPriceInput,
                                            onApplyIndividualPrice = t15ViewModel::applyIndividualPrice,
                                            onDismissBanner = t15ViewModel::clearBanner
                                        )
                                    }
                                }

                                LainnyaSubScreen.BLEND_ASSISTANT -> {
                                    if (t21ViewModel != null && t21State != null) {
                                        T21BlendAssistantRoute(
                                            viewModel = t21ViewModel,
                                            state = t21State,
                                            isWide = isWide
                                        )
                                    }
                                }

                                LainnyaSubScreen.ESSENTIAL_OIL_ASSISTANT -> {
                                    if (state.isOwner && t22ViewModel != null && t22State != null && t22State.moduleEnabled) {
                                        T22EssentialOilRoute(
                                            viewModel = t22ViewModel,
                                            state = t22State,
                                            isWide = isWide
                                        )
                                    }
                                }
                            }
                        }

                        MainWorkspaceDestination.TRANSAKSI -> {
                            if (t07ViewModel != null && t07State != null) {
                                val appliedDiscount = t08State?.appliedDiscountAmount
                                    ?: com.sumberbarokah.posparfumrefill.domain.model.Rupiah.ZERO
                                val refreshAfterSaleOrReconcile: () -> Unit = {
                                    t07ViewModel.loadAll()
                                    viewModel.loadAll()
                                    t06ViewModel?.loadAll()
                                    t08ViewModel?.selectPolicyForCart(null)
                                    t10ViewModel?.loadAll()
                                    t11ViewModel?.loadTransactions()
                                    t14ViewModel?.loadReport()
                                    t17ViewModel?.loadAll()
                                }
                                T07CartScreen(
                                    state = t07State,
                                    isWide = isWide,
                                    onOpenAddItem = t07ViewModel::openAddItemDialog,
                                    onCloseAddItem = t07ViewModel::closeAddItemDialog,
                                    onAddCatalogItem = t07ViewModel::addCatalogItemToCart,
                                    onUpdateQuantity = t07ViewModel::updateLineQuantity,
                                    onToggleWash = t07ViewModel::setLineMethanolWash,
                                    onRemoveLine = t07ViewModel::removeLine,
                                    onDismissBanner = t07ViewModel::clearBanner,
                                    eligibleDiscounts = t08State?.eligibleOptions.orEmpty(),
                                    selectedDiscountPolicyId = t08State?.selectedPolicyId,
                                    appliedDiscountAmount = appliedDiscount,
                                    appliedDiscountName = t08State?.appliedDiscountName,
                                    discountErrorMessage = t08State?.cartValidationError,
                                    onSelectDiscountPolicy = t08ViewModel?.let { vm ->
                                        { selectedId -> vm.selectPolicyForCart(selectedId) }
                                    },
                                    openCheckoutAttempt = t09State?.openAttemptToReconcile,
                                    isReconcilingCheckout = t09State?.isReconciling == true,
                                    t09Banner = t09State?.banner,
                                    onDismissT09Banner = t09ViewModel?.let { vm -> vm::clearBanner },
                                    onReconcileCheckout = t09ViewModel?.let { vm ->
                                        { vm.reconcilePendingAttempt(onCompleted = refreshAfterSaleOrReconcile) }
                                    },
                                    onOpenCheckout = t09ViewModel?.let { vm ->
                                        {
                                            val cartId = t07State.cartId
                                            if (cartId != null) {
                                                vm.openCheckoutDialog(
                                                    cartId = cartId,
                                                    grossTotal = t07State.grandTotal,
                                                    discountTotal = appliedDiscount,
                                                    discountName = t08State?.appliedDiscountName,
                                                    selectedDiscountPolicyId = t08State?.selectedPolicyId,
                                                    hasFreeWashSelected = t07State.hasAnyWashSelected,
                                                    cartLines = t07State.cartLines,
                                                    catalogOptions = t07State.catalogOptions
                                                )
                                            }
                                        }
                                    }
                                )
                            }
                        }

                        MainWorkspaceDestination.RIWAYAT -> {
                            if (t11ViewModel != null && t11State != null) {
                                T11HistoryAndDetailScreen(
                                    state = t11State,
                                    isWide = isWide,
                                    onSelectTransaction = t11ViewModel::openTransactionDetail,
                                    onCloseDetail = t11ViewModel::closeTransactionDetail,
                                    onOpenRefundDialog = t11ViewModel::openRefundDialog,
                                    onDismissBanner = t11ViewModel::clearBanner,
                                    onOpenReceipt = t12ViewModel?.let { vm ->
                                        { txId -> vm.openReceipt(txId, openedFromHistory = true) }
                                    },
                                    onSearchQueryChange = t11ViewModel::updateHistorySearchQuery,
                                    onSelectStatusFilter = t11ViewModel::selectHistoryStatusFilter,
                                    onSelectPaymentFilter = t11ViewModel::selectHistoryPaymentFilter,
                                    onSelectPeriodPreset = t11ViewModel::selectHistoryPeriodPreset,
                                    onUpdateCustomDates = t11ViewModel::updateHistoryCustomDates,
                                    onApplyCustomDates = t11ViewModel::applyHistoryCustomDateRange,
                                    onClearFilters = t11ViewModel::clearHistoryFilters
                                )
                            }
                        }

                        MainWorkspaceDestination.PELANGGAN -> {
                            if (t16ViewModel != null && t16State != null) {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    t19State?.banner?.let { crmBanner ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                                .testTag("t19_crm_banner")
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = crmBanner.message,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                TextButton(onClick = { t19ViewModel?.clearBanner() }) {
                                                    Text("Tutup")
                                                }
                                            }
                                        }
                                    }
                                    T16CustomerScreen(
                                        state = t16State,
                                        isWide = isWide,
                                        onSearchChange = t16ViewModel::updateSearchQuery,
                                        onSelectFilter = t16ViewModel::selectStatusFilter,
                                        onRefresh = t16ViewModel::loadCustomers,
                                        onOpenCreate = t16ViewModel::openCreateForm,
                                        onSelectCustomer = t16ViewModel::openCustomerDetail,
                                        onCloseDetail = t16ViewModel::closeCustomerDetail,
                                        onOpenEdit = t16ViewModel::openEditForm,
                                        onRequestSetActive = t16ViewModel::requestSetCustomerActive,
                                        onOpenLinkAnonymous = t16ViewModel::openLinkAnonymousDialog,
                                        onOpenReceipt = t12ViewModel?.let { vm ->
                                            { txId -> vm.openReceipt(txId, openedFromHistory = true) }
                                        },
                                        loyaltySummary = t17State?.customerLoyaltySummary,
                                        onOpenAdjustPoints = if (t17ViewModel != null && state.isOwner) {
                                            {
                                                t16State.selectedDetail?.profile?.let { profile ->
                                                    t17ViewModel.openAdjustPointsDialog(profile.id, profile.name)
                                                }
                                            }
                                        } else null,
                                        onOpenRedeemPoints = if (t17ViewModel != null && state.isOwner) {
                                            {
                                                val profile = t16State.selectedDetail?.profile
                                                val bal = t17State?.customerLoyaltySummary?.pointBalance ?: 0L
                                                if (profile != null) {
                                                    t17ViewModel.openRedeemPointsDialog(profile.id, profile.name, bal)
                                                }
                                            }
                                        } else null,
                                        onOpenRedeemBisi = null,
                                        onOpenCrmHub = if (t19ViewModel != null && state.isOwner) {
                                            { t19ViewModel.openCrmHub() }
                                        } else null,
                                        crmNoticeContent = if (t19State != null) {
                                            { profile ->
                                                val mergedInfo = if (t19State.selectedCustomerId == profile.id) {
                                                    t19State.mergedIntoInfo
                                                } else {
                                                    null
                                                }
                                                T19MergedCustomerBanner(
                                                    mergedIntoInfo = mergedInfo,
                                                    onOpenTargetProfile = { targetId -> t16ViewModel.openCustomerDetail(targetId) }
                                                )
                                            }
                                        } else null,
                                        crmActivityContent = if (t19ViewModel != null && t19State != null) {
                                            { profile ->
                                                T19PreferencesAndSegmentsContent(
                                                    profile = profile,
                                                    isOwner = state.isOwner,
                                                    isLoading = t19State.isLoadingCustomerCrm,
                                                    preferences = if (t19State.selectedCustomerId == profile.id) t19State.preferences else emptyList(),
                                                    assignedSegments = if (t19State.selectedCustomerId == profile.id) t19State.assignedSegments else emptyList(),
                                                    mergedIntoInfo = if (t19State.selectedCustomerId == profile.id) t19State.mergedIntoInfo else null,
                                                    onOpenAddPreference = { t19ViewModel.openAddPreferenceDialog(profile.id, profile.name) },
                                                    onDeletePreference = { prefId -> t19ViewModel.deletePreference(prefId, profile.id) },
                                                    onOpenManageSegments = { t19ViewModel.openManageCustomerSegmentsDialog(profile.id, profile.name) }
                                                )
                                            }
                                        } else null,
                                        crmAdvancedActionsContent = if (t19ViewModel != null && t19State != null) {
                                            { profile ->
                                                T19MergeCustomerAction(
                                                    profile = profile,
                                                    isOwner = state.isOwner,
                                                    mergedIntoInfo = if (t19State.selectedCustomerId == profile.id) t19State.mergedIntoInfo else null,
                                                    onOpenMergeCustomer = { t19ViewModel.openMergeDialog(profile, t16State.customers) }
                                                )
                                            }
                                        } else null,
                                        onDismissBanner = t16ViewModel::clearBanner,
                                        onOpenBlendAssistant = if (t21ViewModel != null) {
                                            { profile ->
                                                t21ViewModel.openForCustomer(profile)
                                                selectedLainnyaCategory = LainnyaCategory.FRAGRANCE_INTELLIGENCE
                                                destination = MainWorkspaceDestination.LAINNYA
                                                lainnyaSubScreen = LainnyaSubScreen.BLEND_ASSISTANT
                                            }
                                        } else null,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAccountSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val roleFullLabel = if (state.isOwner) "Pemilik Toko (OWNER)" else "Kasir"
        val resolvedStoreName = state.storeName.ifBlank { stringResource(R.string.app_name) }
        ModalBottomSheet(
            onDismissRequest = { showAccountSheet = false },
            sheetState = sheetState,
            containerColor = posElevatedSurfaceColor()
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
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Informasi Akun",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Identitas pengguna, peran, toko, dan status lisensi aktif.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                T05SectionCard {
                    AccountIdentityInfoRow(
                        label = "Nama Pengguna",
                        value = effectiveDisplayName,
                        valueTestTag = "t05_account_sheet_name"
                    )
                    T05SubtleDivider()
                    AccountIdentityInfoRow(
                        label = "Peran Pengguna",
                        value = roleFullLabel,
                        valueTestTag = "t05_account_sheet_role"
                    )
                    T05SubtleDivider()
                    AccountIdentityInfoRow(
                        label = "Nama Toko",
                        value = resolvedStoreName,
                        valueTestTag = "t05_account_sheet_store"
                    )
                    T05SubtleDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Status Lisensi",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        T05StatusChip(
                            text = licenseSummaryChipText(licenseSummary),
                            severity = licenseSummarySeverity(licenseSummary),
                            modifier = Modifier
                                .semantics(mergeDescendants = true) {}
                                .testTag("t05_account_sheet_license_status")
                        )
                    }
                }
            }
        }
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            containerColor = posElevatedSurfaceColor(),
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
                    colors = posPrimaryButtonColors(),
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
        val editingBalance = state.selectedDetail
            ?.takeIf { it.product.id == state.catalogForm.editingProductId }
            ?.linkedInventoryItem
            ?.id
            ?.let { itemId -> t06State?.balances?.firstOrNull { it.item.id == itemId } }
        CatalogItemFormDialog(
            form = state.catalogForm,
            isSubmitting = state.isSubmitting,
            inventoryBalance = editingBalance,
            onUpdateForm = viewModel::updateCatalogForm,
            onSubmit = viewModel::submitCatalogForm,
            onDismiss = viewModel::closeCatalogForm,
            hasExistingDpg = state.mlInventoryItems.any { it.inventoryCategory == InventoryCategory.DPG },
            hasExistingFixative = state.mlInventoryItems.any { it.inventoryCategory == InventoryCategory.FIXATIVE }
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


    if (state.showRecipeForm && state.isOwner) {
        RecipeFormDialog(
            form = state.recipeForm,
            candidates = state.recipeComponentCandidates,
            isSubmitting = state.isSubmitting,
            onUpdateName = viewModel::updateRecipeName,
            onAddGenericSeed = viewModel::addGenericSeedComponent,
            onAddCandidate = viewModel::addRecipeComponentCandidate,
            onRemoveRow = viewModel::removeRecipeComponentRow,
            onUpdatePercentage = viewModel::updateRecipeComponentPercentage,
            onSubmit = viewModel::submitRecipeForm,
            onDismiss = viewModel::closeRecipeForm,
            balances = t06State?.balances,
            isLoadingBalances = t06State?.isLoading ?: false,
            stockError = t06State?.stockError,
            onConvertLegacySeed = viewModel::convertLegacySeedToGeneric,
            onAddStockForIngredient = t06ViewModel?.let { vm ->
                { ingredientItemId ->
                    viewModel.closeRecipeForm()
                    selectedLainnyaCategory = LainnyaCategory.PURCHASES_INVENTORY
                    openLainnyaSubScreen(LainnyaSubScreen.STOCK_INVENTORY, preserveCategory = true)
                    vm.openPurchaseForm(preselectedItemId = ingredientItemId.value)
                }
            }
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

    if (state.isOwner && userManagementViewModel != null && userMgmtState != null) {
        UserManagementDialogsHost(
            viewModel = userManagementViewModel,
            state = userMgmtState
        )
    }

    if (state.isOwner && t06ViewModel != null && t06State != null) {
        t06State.purchaseForm?.let { form ->
            PurchaseFormDialog(
                form = form,
                activeItems = t06State.activeItems,
                suppliers = t06State.suppliers,
                isSubmitting = t06State.isSubmitting,
                onUpdateHeader = t06ViewModel::updatePurchaseHeader,
                onSelectSupplier = t06ViewModel::selectPurchaseSupplier,
                onAddLine = t06ViewModel::addPurchaseLine,
                onRemoveLine = t06ViewModel::removePurchaseLine,
                onSelectLineItem = t06ViewModel::selectPurchaseLineItem,
                onUpdateLineFields = t06ViewModel::updatePurchaseLineFields,
                onReview = t06ViewModel::reviewPurchaseForm,
                onBackToEdit = t06ViewModel::backFromPurchaseConfirmation,
                onSubmitConfirm = t06ViewModel::submitPurchase,
                onDismiss = t06ViewModel::closePurchaseForm,
                onOpenAddAlcohol = { targetDraftId -> t06ViewModel.openAlcoholForm(targetDraftId) },
                onSelectLineType = t06ViewModel::selectPurchaseLineType,
                onUpdateLineSearch = t06ViewModel::updatePurchaseLineSearch,
                onOpenAddMasterItem = { category, targetDraftId ->
                    t06ViewModel.openMasterItemForm(category, targetDraftId)
                }
            )
        }

        t06State.alcoholForm?.let { form ->
            AddAlcoholItemDialog(
                form = form,
                isSubmitting = t06State.isSubmitting,
                onNameChange = t06ViewModel::updateAlcoholName,
                onCategoryChange = t06ViewModel::updateMasterItemCategory,
                onSubmit = t06ViewModel::submitAlcoholForm,
                onDismiss = t06ViewModel::closeAlcoholForm
            )
        }

        t06State.correctionDialog?.let { dialog ->
            PurchaseCorrectionDialog(
                dialog = dialog,
                isSubmitting = t06State.isSubmitting,
                onUpdateHeader = t06ViewModel::updateCorrectionHeader,
                onUpdateLine = t06ViewModel::updateCorrectionLine,
                onGoToStockAdjustment = {
                    t06ViewModel.closeCorrectionDialog()
                    t06ViewModel.closePurchaseDetail()
                    selectedLainnyaCategory = LainnyaCategory.PURCHASES_INVENTORY
                    openLainnyaSubScreen(LainnyaSubScreen.STOCK_ADJUSTMENT, preserveCategory = true)
                    t06ViewModel.openStockAdjustmentPage(forceReset = true)
                },
                onSubmit = t06ViewModel::submitCorrection,
                onDismiss = t06ViewModel::closeCorrectionDialog
            )
        }
    }

    if (t09ViewModel != null && t09State != null && t09State.showCheckoutDialog) {
        T09CheckoutDialog(
            state = t09State,
            onUpdateCustomerName = t09ViewModel::updateCustomerName,
            onUpdateCustomerContact = t09ViewModel::updateCustomerContact,
            onAddPaymentRow = t09ViewModel::addPaymentRow,
            onRemovePaymentRow = t09ViewModel::removePaymentRow,
            onUpdatePaymentMethod = t09ViewModel::updatePaymentMethod,
            onUpdatePaymentAmount = t09ViewModel::updatePaymentAmount,
            onUpdatePaymentReferenceNote = t09ViewModel::updatePaymentReferenceNote,
            onFillRemaining = t09ViewModel::fillRemainingOnRow,
            onSubmitCheckout = {
                t09ViewModel.submitCheckout(
                    onSettled = {
                        t07ViewModel?.loadAll()
                        viewModel.loadAll()
                        t06ViewModel?.loadAll()
                        t08ViewModel?.selectPolicyForCart(null)
                        t10ViewModel?.loadAll()
                        t11ViewModel?.loadTransactions()
                        t14ViewModel?.loadReport()
                        t17ViewModel?.loadAll()
                    }
                )
            },
            onRequestUsageApproval = { candidate ->
                t09ViewModel.requestApprovalForCandidate(candidate)
            },
            onDismiss = t09ViewModel::dismissCheckoutDialog,
            onOpenReceipt = t12ViewModel?.let { vm ->
                { txId ->
                    t09ViewModel.dismissCheckoutDialog()
                    vm.openReceipt(txId, openedFromHistory = false)
                }
            },
            onSearchCustomers = t09ViewModel::updateCustomerSearchQuery,
            onSelectRegisteredCustomer = t09ViewModel::selectRegisteredCustomer,
            onClearRegisteredCustomer = t09ViewModel::clearRegisteredCustomer,
            onToggleRedeemBisi = t09ViewModel::setRedeemBisiReward,
            onSelectBisiCartLine = t09ViewModel::selectBisiCartLine
        )
    }

    if (t10ViewModel != null && t10State != null) {
        if (t10State.showMovementDialog) {
            CashMovementDialog(
                form = t10State.movementForm,
                isSubmitting = t10State.isSubmitting,
                onSelectDirection = t10ViewModel::updateMovementDirection,
                onSelectCategory = t10ViewModel::updateMovementCategory,
                onChangeAmountRaw = t10ViewModel::updateMovementAmountRaw,
                onChangeReason = t10ViewModel::updateMovementReason,
                onSubmit = t10ViewModel::submitCashMovement,
                onDismiss = t10ViewModel::closeMovementDialog
            )
        }
        if (t10State.showCloseDialog) {
            CloseCashSessionDialog(
                form = t10State.closeForm,
                isSubmitting = t10State.isSubmitting,
                onChangePhysicalCashRaw = t10ViewModel::updateClosePhysicalCashRaw,
                onChangeVarianceReason = t10ViewModel::updateCloseVarianceReason,
                onSubmit = t10ViewModel::submitCloseCashSession,
                onDismiss = t10ViewModel::closeCloseSessionDialog
            )
        }
        if (t10State.showOwnerCorrectionDialog && t10State.canOwnerCorrect) {
            OwnerCashCorrectionDialog(
                form = t10State.ownerCorrectionForm,
                isSubmitting = t10State.isSubmitting,
                onChangeCorrectedPhysicalRaw = t10ViewModel::updateOwnerCorrectionPhysicalRaw,
                onChangeReason = t10ViewModel::updateOwnerCorrectionReason,
                onSubmit = t10ViewModel::submitOwnerCashCorrection,
                onDismiss = t10ViewModel::closeOwnerCorrectionDialog
            )
        }
    }

    if (t11ViewModel != null && t11State != null && t11State.canCreateRefund) {
        t11State.refundForm?.let { form ->
            T11RefundDialog(
                form = form,
                isSubmitting = t11State.isSubmitting,
                onSelectMode = t11ViewModel::selectRefundMode,
                onToggleLineSelected = t11ViewModel::toggleLineSelected,
                onUpdateLineQuantity = t11ViewModel::updateLineQuantity,
                onToggleLineRestock = t11ViewModel::toggleLineRestock,
                onUpdateLineRestockQuantity = t11ViewModel::updateLineRestockQuantity,
                onAddPaymentRow = t11ViewModel::addPaymentRow,
                onRemovePaymentRow = t11ViewModel::removePaymentRow,
                onUpdatePaymentMethod = t11ViewModel::updatePaymentMethod,
                onUpdatePaymentAmount = t11ViewModel::updatePaymentAmount,
                onUpdatePaymentReference = t11ViewModel::updatePaymentReference,
                onFillRemaining = t11ViewModel::fillRemainingOnPaymentRow,
                onSelectCashSession = t11ViewModel::selectCashSession,
                onUpdateReason = t11ViewModel::updateReason,
                onProceedToConfirm = t11ViewModel::proceedToConfirmation,
                onBackFromConfirm = t11ViewModel::backFromConfirmation,
                onSubmitConfirm = {
                    t11ViewModel.submitRefund(
                        onRefundCompleted = {
                            t06ViewModel?.loadAll()
                            t07ViewModel?.refreshOperationalData()
                            t10ViewModel?.loadAll()
                            viewModel.loadAll()
                            t14ViewModel?.loadReport()
                        }
                    )
                },
                onDismiss = t11ViewModel::dismissRefundDialog
            )
        }
    }

    if (t12ViewModel != null && t12State != null && t12State.isDialogOpen) {
        T12ReceiptDialog(
            state = t12State,
            onSelectPaperWidth = t12ViewModel::selectPaperWidth,
            onSelectPrinter = t12ViewModel::selectPrinter,
            onRefreshPrinters = t12ViewModel::refreshPrinters,
            onRequestBluetoothPermission = {
                val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Manifest.permission.BLUETOOTH_CONNECT
                } else {
                    Manifest.permission.BLUETOOTH
                }
                bluetoothPermissionLauncher.launch(permission)
            },
            onShare = t12ViewModel::requestShareReceipt,
            onExportPdf = t12ViewModel::requestPdfExport,
            onPrint = t12ViewModel::printReceipt,
            onDismissBanner = t12ViewModel::clearBanner,
            onDismiss = t12ViewModel::dismissDialog
        )
    }

    if (state.isOwner && t13ViewModel != null && t13State != null) {
        t13State.oneTimeRecoveryKeyDialog?.let { dialogState ->
            OneTimeRecoveryKeyDialog(
                state = dialogState,
                onAcknowledgedChange = t13ViewModel::setRecoveryKeyAcknowledged,
                onConfirmDone = t13ViewModel::dismissOneTimeRecoveryKeyDialog
            )
        }
        t13State.restoreDialog?.let { dialogState ->
            RestoreConfirmationDialog(
                state = dialogState,
                onKeyChange = t13ViewModel::updateRestoreRecoveryKey,
                onConfirmedChange = t13ViewModel::updateRestoreConfirmed,
                onSubmit = t13ViewModel::submitRestore,
                onDismiss = t13ViewModel::dismissRestoreDialog
            )
        }
        t13State.lastRestoreReport?.let { report ->
            RestoreReportDialog(
                report = report,
                onDismiss = t13ViewModel::dismissRestoreReport
            )
        }
    }

    if (t16ViewModel != null && t16State != null && state.isOwner) {
        t16State.formDialog?.let { form ->
            CustomerFormDialog(
                form = form,
                isSubmitting = t16State.isSubmitting,
                onNameChange = t16ViewModel::updateFormName,
                onPhoneChange = t16ViewModel::updateFormPhone,
                onAddressChange = t16ViewModel::updateFormAddress,
                onConsentChange = t16ViewModel::updateFormMarketingConsent,
                onSubmit = t16ViewModel::submitCustomerForm,
                onDismiss = t16ViewModel::closeFormDialog
            )
        }
        t16State.statusConfirmDialog?.let { confirm ->
            CustomerStatusConfirmDialog(
                state = confirm,
                isSubmitting = t16State.isSubmitting,
                onReasonChange = t16ViewModel::updateStatusReason,
                onConfirm = t16ViewModel::confirmSetCustomerActive,
                onDismiss = t16ViewModel::dismissStatusConfirmDialog
            )
        }
        t16State.linkAnonymousDialog?.let { linkDialog ->
            LinkAnonymousTransactionDialog(
                state = linkDialog,
                isSubmitting = t16State.isSubmitting,
                onSearchChange = t16ViewModel::updateLinkSearchQuery,
                onSelectTransaction = t16ViewModel::selectUnlinkedTransaction,
                onReasonChange = t16ViewModel::updateLinkReason,
                onSubmit = {
                    t16ViewModel.submitLinkAnonymousTransaction(
                        onLinked = {
                            t11ViewModel?.loadTransactions(forceRefresh = true)
                        }
                    )
                },
                onDismiss = t16ViewModel::dismissLinkAnonymousDialog
            )
        }
    }
    if (t19ViewModel != null && t19State != null && state.isOwner) {
        if (t19State.showCrmHub) {
            T19CrmHubDialog(
                state = t19State,
                onSelectTab = t19ViewModel::selectHubTab,
                onDismiss = t19ViewModel::closeCrmHub,
                onOpenCreateSegment = t19ViewModel::openCreateSegmentDialog,
                onOpenEditSegment = t19ViewModel::openEditSegmentDialog,
                onToggleSegmentActive = t19ViewModel::toggleSegmentActive,
                onPickImportFile = {
                    try {
                        customerImportLauncher.launch(
                            arrayOf(
                                "text/csv",
                                "text/comma-separated-values",
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                "*/*"
                            )
                        )
                    } catch (_: ActivityNotFoundException) {
                        t19ViewModel.onImportFileReadError("Tidak ada pemilih file (SAF) yang tersedia di perangkat.")
                    }
                },
                onUpdateMapping = t19ViewModel::updateColumnMapping,
                onRefreshPreview = t19ViewModel::refreshImportPreview,
                onExecuteImport = {
                    t19ViewModel.executeImport(
                        onCustomersChanged = { t16ViewModel?.loadCustomers() }
                    )
                },
                onClearImportDraft = t19ViewModel::clearImportDraft,
                onRefreshJobs = t19ViewModel::loadImportJobs,
                onOpenJobDetail = t19ViewModel::openImportJobDetail,
                onCloseJobDetail = t19ViewModel::closeImportJobDetail,
                onRetryFailedRows = { jobId ->
                    t19ViewModel.retryFailedRows(
                        jobId = jobId,
                        onCustomersChanged = { t16ViewModel?.loadCustomers() }
                    )
                },
                onUpdateExportFormat = t19ViewModel::updateExportFormat,
                onUpdateExportActiveOnly = t19ViewModel::updateExportActiveOnly,
                onRequestExport = t19ViewModel::openExportConfirmDialog
            )
        }
        t19State.preferenceDialog?.let { dlg ->
            AddPreferenceDialog(
                state = dlg,
                productOptions = t19State.productOptions,
                isSubmitting = t19State.isSubmitting,
                onUpdate = t19ViewModel::updatePreferenceDialog,
                onSubmit = t19ViewModel::submitAddPreference,
                onDismiss = t19ViewModel::dismissPreferenceDialog
            )
        }
        t19State.segmentFormDialog?.let { dlg ->
            SegmentFormDialog(
                state = dlg,
                isSubmitting = t19State.isSubmitting,
                onUpdate = t19ViewModel::updateSegmentForm,
                onSubmit = t19ViewModel::submitSegmentForm,
                onDismiss = t19ViewModel::dismissSegmentFormDialog
            )
        }
        t19State.manageSegmentsDialog?.let { dlg ->
            ManageCustomerSegmentsDialog(
                state = dlg,
                allSegments = t19State.segments,
                assignedSegments = t19State.assignedSegments,
                isSubmitting = t19State.isSubmitting,
                onToggleMembership = { seg, assigned ->
                    t19ViewModel.toggleCustomerSegmentMembership(seg, dlg.customerId, assigned)
                },
                onOpenCreateSegment = t19ViewModel::openCreateSegmentDialog,
                onDismiss = t19ViewModel::dismissManageCustomerSegmentsDialog
            )
        }
        t19State.mergeDialog?.let { dlg ->
            MergeCustomerDialog(
                state = dlg,
                isSubmitting = t19State.isSubmitting,
                onSearchChange = t19ViewModel::updateMergeSearchQuery,
                onSelectSource = t19ViewModel::selectMergeSource,
                onReasonChange = t19ViewModel::updateMergeReason,
                onAdoptPhoneChange = t19ViewModel::updateMergeAdoptPhone,
                onSubmit = {
                    t19ViewModel.submitMerge(
                        onMergeCompleted = { res ->
                            t16ViewModel?.loadCustomers()
                            t16ViewModel?.openCustomerDetail(res.targetCustomerId)
                            t17ViewModel?.loadCustomerLoyalty(res.targetCustomerId)
                            t11ViewModel?.loadTransactions(forceRefresh = true)
                        }
                    )
                },
                onDismiss = t19ViewModel::dismissMergeDialog
            )
        }
        if (t19State.showExportConfirmDialog) {
            ExportConfirmDialog(
                format = t19State.exportState.format,
                activeOnly = t19State.exportState.activeOnly,
                onConfirm = t19ViewModel::confirmExport,
                onDismiss = t19ViewModel::dismissExportConfirmDialog
            )
        }
    }
    if (t17ViewModel != null && t17State != null && state.isOwner) {
        t17State.promotionFormDialog?.let { dlg ->
            PromotionFormDialog(
                state = dlg,
                isSubmitting = t17State.isSubmitting,
                onUpdate = t17ViewModel::updatePromotionForm,
                onSubmit = t17ViewModel::submitPromotionForm,
                onDismiss = t17ViewModel::dismissPromotionDialog,
                catalogOptions = t17State.catalogOptions
            )
        }
        t17State.adjustPointsDialog?.let { dlg ->
            ManualPointAdjustDialog(
                state = dlg,
                isSubmitting = t17State.isSubmitting,
                onUpdate = t17ViewModel::updateAdjustPointsDialog,
                onSubmit = t17ViewModel::submitAdjustPoints,
                onDismiss = t17ViewModel::dismissAdjustPointsDialog
            )
        }
        t17State.redeemPointsDialog?.let { dlg ->
            RedeemPointsDialog(
                state = dlg,
                isSubmitting = t17State.isSubmitting,
                onUpdate = t17ViewModel::updateRedeemPointsDialog,
                onSubmit = t17ViewModel::submitRedeemPoints,
                onDismiss = t17ViewModel::dismissRedeemPointsDialog
            )
        }
    }
    if (t18OpnameViewModel != null && t18OpnameState != null) {
        if (t18OpnameState.showCreateDialog) {
            CreateStockOpnameDialog(
                reason = t18OpnameState.createReason,
                isSubmitting = t18OpnameState.isSubmitting,
                onReasonChange = t18OpnameViewModel::updateCreateReason,
                onConfirm = t18OpnameViewModel::submitCreateOpname,
                onDismiss = t18OpnameViewModel::dismissCreateDialog
            )
        }
        val activeDetail = t18OpnameState.selectedDetail
        if (t18OpnameState.showApproveDialog && activeDetail != null && t18OpnameState.canApprove) {
            ApproveStockOpnameDialog(
                detail = activeDetail,
                positiveCostInputs = t18OpnameState.positiveCostInputs,
                approvalNote = t18OpnameState.approveNote,
                ownerPin = t18OpnameState.approveOwnerPin,
                isSubmitting = t18OpnameState.isSubmitting,
                onPositiveCostChange = t18OpnameViewModel::updatePositiveCostInput,
                onNoteChange = t18OpnameViewModel::updateApproveNote,
                onPinChange = t18OpnameViewModel::updateApproveOwnerPin,
                onConfirm = {
                    t18OpnameViewModel.submitApproveOpname()
                    t06ViewModel?.loadAll()
                },
                onDismiss = t18OpnameViewModel::dismissApproveDialog
            )
        }
        if (t18OpnameState.showRejectDialog && t18OpnameState.canApprove) {
            ReasonInputDialog(
                title = "Tolak Stock Opname",
                description = "Hasil hitung tidak akan mengubah saldo stok resmi. Masukkan alasan penolakan.",
                label = "Alasan Penolakan *",
                confirmLabel = "Tolak Opname",
                reason = t18OpnameState.rejectReason,
                isSubmitting = t18OpnameState.isSubmitting,
                inputTestTag = "t18_opname_reject_reason_input",
                confirmTestTag = "t18_opname_reject_confirm_button",
                dismissTestTag = "t18_opname_reject_cancel_button",
                onReasonChange = t18OpnameViewModel::updateRejectReason,
                onConfirm = t18OpnameViewModel::submitRejectOpname,
                onDismiss = t18OpnameViewModel::dismissRejectDialog
            )
        }
        if (t18OpnameState.showCancelDialog && t18OpnameState.canPerform) {
            ReasonInputDialog(
                title = "Batalkan Sesi Opname",
                description = "Sesi opname yang dibatalkan tidak akan mengubah saldo stok resmi.",
                label = "Alasan Pembatalan *",
                confirmLabel = "Batalkan Sesi",
                reason = t18OpnameState.cancelReason,
                isSubmitting = t18OpnameState.isSubmitting,
                inputTestTag = "t18_opname_cancel_reason_input",
                confirmTestTag = "t18_opname_cancel_confirm_button",
                dismissTestTag = "t18_opname_cancel_cancel_button",
                onReasonChange = t18OpnameViewModel::updateCancelReason,
                onConfirm = t18OpnameViewModel::submitCancelOpname,
                onDismiss = t18OpnameViewModel::dismissCancelDialog
            )
        }
    }
    if (t18NonSaleViewModel != null && t18NonSaleState != null) {
        if (t18NonSaleState.showFormDialog) {
            NonSaleStockOutFormDialog(
                items = t18NonSaleState.items,
                selectedItemId = t18NonSaleState.selectedItemId,
                quantityInput = t18NonSaleState.quantityInput,
                selectedCategory = t18NonSaleState.selectedCategory,
                reasonDetailInput = t18NonSaleState.reasonDetailInput,
                canApprove = t18NonSaleState.canApprove,
                directApproveByOwner = t18NonSaleState.directApproveByOwner,
                directApproveOwnerPin = t18NonSaleState.directApproveOwnerPin,
                isSubmitting = t18NonSaleState.isSubmitting,
                onUpdateFields = t18NonSaleViewModel::updateFormFields,
                onConfirm = {
                    t18NonSaleViewModel.submitForm()
                    t06ViewModel?.loadAll()
                },
                onDismiss = t18NonSaleViewModel::dismissFormDialog
            )
        }
        t18NonSaleState.approveTarget?.let { target ->
            if (t18NonSaleState.canApprove) {
                ApproveNonSaleStockOutDialog(
                    target = target,
                    ownerPin = t18NonSaleState.approveOwnerPin,
                    isSubmitting = t18NonSaleState.isSubmitting,
                    onPinChange = t18NonSaleViewModel::updateApprovePin,
                    onConfirm = {
                        t18NonSaleViewModel.submitApprove()
                        t06ViewModel?.loadAll()
                    },
                    onDismiss = t18NonSaleViewModel::dismissApproveDialog
                )
            }
        }
        t18NonSaleState.rejectTarget?.let {
            if (t18NonSaleState.canApprove) {
                ReasonInputDialog(
                    title = "Tolak Pengeluaran Non-Sale",
                    description = "Pengajuan ditolak dan tidak memposting ledger NON_SALE_OUT.",
                    label = "Alasan Penolakan *",
                    confirmLabel = "Tolak Pengajuan",
                    reason = t18NonSaleState.rejectReason,
                    isSubmitting = t18NonSaleState.isSubmitting,
                    inputTestTag = "t18_nonsale_reject_reason_input",
                    confirmTestTag = "t18_nonsale_reject_confirm_button",
                    dismissTestTag = "t18_nonsale_reject_cancel_button",
                    onReasonChange = t18NonSaleViewModel::updateRejectReason,
                    onConfirm = t18NonSaleViewModel::submitReject,
                    onDismiss = t18NonSaleViewModel::dismissRejectDialog
                )
            }
        }
    }
}

private fun mainDestinationLabel(destination: MainWorkspaceDestination): String = when (destination) {
    MainWorkspaceDestination.BERANDA -> "Beranda"
    MainWorkspaceDestination.TRANSAKSI -> "Transaksi"
    MainWorkspaceDestination.RIWAYAT -> "Riwayat"
    MainWorkspaceDestination.PELANGGAN -> "Pelanggan"
    MainWorkspaceDestination.LAINNYA -> "Lainnya"
}

private fun mainDestinationContentDescription(
    destination: MainWorkspaceDestination,
    enabled: Boolean
): String {
    val label = mainDestinationLabel(destination)
    return if (enabled) label else "$label (Belum tersedia)"
}

private fun mainDestinationIcon(
    destination: MainWorkspaceDestination,
    selected: Boolean
): ImageVector = when (destination) {
    MainWorkspaceDestination.BERANDA -> Icons.Outlined.Home
    MainWorkspaceDestination.TRANSAKSI -> Icons.Outlined.ShoppingCart
    MainWorkspaceDestination.RIWAYAT -> Icons.Outlined.DateRange
    MainWorkspaceDestination.PELANGGAN -> Icons.Outlined.Person
    MainWorkspaceDestination.LAINNYA -> Icons.Outlined.Menu
}

private fun lainnyaSubScreenTitle(
    subScreen: LainnyaSubScreen,
    selectedCategory: LainnyaCategory?
): String = when (subScreen) {
    LainnyaSubScreen.MENU -> "Lainnya"
    LainnyaSubScreen.CATEGORY_DETAIL -> selectedCategory?.title ?: "Kategori Pengaturan"
    LainnyaSubScreen.CATALOG -> "Katalog & Harga Jual"
    LainnyaSubScreen.RECIPES -> "Resep Racikan"
    LainnyaSubScreen.USAGE_LIMITS -> "Batas Pemakaian Bahan"
    LainnyaSubScreen.METHANOL_WASH_CONFIG -> "Cuci Botol Gratis"
    LainnyaSubScreen.DISCOUNTS -> "Diskon Dasar"
    LainnyaSubScreen.USERS -> "Pengguna & Hak Akses"
    LainnyaSubScreen.PURCHASES -> "Catat Pembelian"
    LainnyaSubScreen.STOCK_INVENTORY -> "Manajemen Stok"
    LainnyaSubScreen.STOCK_ADJUSTMENT -> "Penyesuaian Stok"
    LainnyaSubScreen.STOCK_OPNAME -> "Stock Opname"
    LainnyaSubScreen.NON_SALE_STOCK_OUT -> "Pengeluaran Non-Penjualan"
    LainnyaSubScreen.REPORTS -> "Laporan Keuangan & Stok"
    LainnyaSubScreen.CASH_SESSION -> "Sesi Kas Kasir"
    LainnyaSubScreen.BACKUP_RESTORE -> "Backup & Restore Data"
    LainnyaSubScreen.CENTRAL_CATALOG -> "Katalog Pusat Premium"
    LainnyaSubScreen.CENTRAL_UNPRICED -> "Harga Belum Diatur"
    LainnyaSubScreen.PROMOTIONS_LOYALTY -> "Promosi & Loyalitas"
    LainnyaSubScreen.BLEND_ASSISTANT -> "Asisten Racik Aroma"
    LainnyaSubScreen.ESSENTIAL_OIL_ASSISTANT -> "Asisten Essential Oil"
}

@Composable
private fun AccountIdentityInfoRow(
    label: String,
    value: String,
    valueTestTag: String
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.testTag(valueTestTag)
        )
    }
}

@Composable
private fun T21BlendAssistantRoute(
    viewModel: T21BlendAssistantViewModel,
    state: com.sumberbarokah.posparfumrefill.presentation.t21.T21BlendAssistantUiState,
    isWide: Boolean
) {
    T21BlendAssistantScreen(
        state = state,
        isWide = isWide,
        onSelectPhoneTab = viewModel::selectPhoneTab,
        onAromaQueryChange = viewModel::updateAromaQuery,
        onSelectAromaFilter = viewModel::selectAromaFilter,
        onAddAroma = viewModel::addAromaCandidate,
        onRemoveComponent = viewModel::removeComponent,
        onUpdateComponentPercentage = viewModel::updateComponentPercentage,
        onUpdateFormulaName = viewModel::updateFormulaName,
        onUpdateTargetTotalMl = viewModel::updateTargetTotalMl,
        onUpdateTestNotes = viewModel::updateTestNotes,
        onStartNewDraft = viewModel::startNewFormulaDraft,
        onSaveFormula = viewModel::saveFormula,
        onOpenCustomerPicker = viewModel::openCustomerPickerDialog,
        onDismissCustomerPicker = viewModel::dismissCustomerPickerDialog,
        onCustomerSearchChange = viewModel::updateCustomerSearchQuery,
        onSelectCustomer = viewModel::selectCustomer,
        onToggleIncludeArchived = viewModel::toggleIncludeArchivedFormulas,
        onRefreshFormulas = {
            state.selectedCustomer?.let { c -> viewModel.loadCustomerFormulas(c.id) }
        },
        onSelectFormula = viewModel::openFormulaDetail,
        onLoadVersionIntoDraft = viewModel::loadVersionIntoDraft,
        onSetFormulaStatus = viewModel::setFormulaStatus,
        onRefreshAromas = viewModel::searchAromas,
        onDismissBanner = viewModel::clearBanner
    )
}

private tailrec fun Context.findActivityOrNull(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivityOrNull()
    else -> null
}
