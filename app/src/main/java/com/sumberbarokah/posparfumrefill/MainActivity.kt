package com.sumberbarokah.posparfumrefill

import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.ViewModelProvider
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.presentation.t04.DeviceActivationState
import com.sumberbarokah.posparfumrefill.presentation.t04.T04AppContainer
import com.sumberbarokah.posparfumrefill.presentation.t04.T04RootScreen
import com.sumberbarokah.posparfumrefill.presentation.t04.T04Screen
import com.sumberbarokah.posparfumrefill.presentation.t04.T04ViewModel
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.presentation.t05.T05RootScreen
import com.sumberbarokah.posparfumrefill.presentation.t05.T05ViewModel
import com.sumberbarokah.posparfumrefill.presentation.t05.UserManagementViewModel
import com.sumberbarokah.posparfumrefill.presentation.t06.T06InventoryViewModel
import com.sumberbarokah.posparfumrefill.presentation.t07.T07CartViewModel
import com.sumberbarokah.posparfumrefill.presentation.t08.T08DiscountViewModel
import com.sumberbarokah.posparfumrefill.presentation.t09.T09CheckoutViewModel
import com.sumberbarokah.posparfumrefill.presentation.t10.T10CashViewModel
import com.sumberbarokah.posparfumrefill.presentation.t11.T11RefundViewModel
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.sumberbarokah.posparfumrefill.domain.backup.BackupConstants
import com.sumberbarokah.posparfumrefill.presentation.t12.T12ReceiptViewModel
import com.sumberbarokah.posparfumrefill.presentation.t13.T13BackupViewModel
import com.sumberbarokah.posparfumrefill.presentation.t14.T14ReportViewModel
import com.sumberbarokah.posparfumrefill.presentation.t15.T15CentralCatalogViewModel
import com.sumberbarokah.posparfumrefill.presentation.t16.T16CustomerViewModel
import com.sumberbarokah.posparfumrefill.presentation.t17.T17PromotionLoyaltyViewModel
import com.sumberbarokah.posparfumrefill.presentation.t18.T18NonSaleStockOutViewModel
import com.sumberbarokah.posparfumrefill.presentation.t18.T18StockOpnameViewModel
import com.sumberbarokah.posparfumrefill.presentation.t19.T19CrmViewModel
import com.sumberbarokah.posparfumrefill.presentation.t21.T21BlendAssistantViewModel
import com.sumberbarokah.posparfumrefill.presentation.t22.T22EssentialOilViewModel
import com.sumberbarokah.posparfumrefill.presentation.theme.PosBackgroundDark
import com.sumberbarokah.posparfumrefill.presentation.theme.PosBackgroundLight
import com.sumberbarokah.posparfumrefill.presentation.theme.PosParfumTheme
import com.sumberbarokah.posparfumrefill.presentation.theme.PosSelectionText
import com.sumberbarokah.posparfumrefill.presentation.theme.PosThemeMode
import com.sumberbarokah.posparfumrefill.presentation.theme.ThemePreferences
import com.sumberbarokah.posparfumrefill.presentation.theme.isPosDarkThemeActive

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: T04ViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        val themePreferences = ThemePreferences(applicationContext)
        val initialThemeMode = themePreferences.loadThemeMode()
        val initialSystemDark =
            (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        val initialDarkTheme = when (initialThemeMode) {
            PosThemeMode.LIGHT -> false
            PosThemeMode.DARK -> true
            PosThemeMode.SYSTEM -> initialSystemDark
        }
        applyWindowBrandAppearance(initialDarkTheme, useJadeChrome = false)

        super.onCreate(savedInstanceState)

        val container = T04AppContainer(applicationContext)
        viewModel = ViewModelProvider(
            this,
            T04ViewModel.Factory(
                dependenciesLoader = container::openDependencies,
                onClose = container::close
            )
        )[T04ViewModel::class.java]

        setContent {
            var themeMode by remember { mutableStateOf(initialThemeMode) }
            val activeDarkTheme = isPosDarkThemeActive(themeMode)

            PosParfumTheme(themeMode = themeMode) {
                val t04State by viewModel.uiState.collectAsState()
                var stayInLicenseStatus by rememberSaveable { mutableStateOf(false) }
                var dbGeneration by remember { mutableStateOf(0) }
                var pendingPostRestoreReload by remember { mutableStateOf(false) }
                val activeSession = t04State.activeSession

                val authenticatedSession = activeSession?.takeIf {
                    it.isAuthenticated &&
                        t04State.currentScreen == T04Screen.LICENSE_STATUS &&
                        t04State.deviceActivationState == DeviceActivationState.ACTIVE_MATCHED &&
                        t04State.licenseSummary != null &&
                        t04State.licenseSummary?.status != SubscriptionStatus.RECOVERY_MODE
                }

                val isWorkspaceVisible = authenticatedSession != null && !stayInLicenseStatus

                LaunchedEffect(activeDarkTheme, isWorkspaceVisible) {
                    applyWindowBrandAppearance(
                        useDarkTheme = activeDarkTheme,
                        useJadeChrome = isWorkspaceVisible
                    )
                }

                LaunchedEffect(activeSession, t04State.licenseSummary?.status) {
                    if (activeSession == null ||
                        !activeSession.isAuthenticated ||
                        t04State.licenseSummary?.status == SubscriptionStatus.RECOVERY_MODE
                    ) {
                        stayInLicenseStatus = false
                    }
                }

                if (isWorkspaceVisible) {
                    val t05Deps = remember(authenticatedSession.tenantId, authenticatedSession.userId, dbGeneration) {
                        (container.openT05Dependencies() as? DomainResult.Success)?.data
                    }
                    if (t05Deps != null) {
                        val sessionKey = "t05_${authenticatedSession.tenantId.value}_${authenticatedSession.userId.value}_${authenticatedSession.role.name}_g$dbGeneration"
                        val t05ViewModel = ViewModelProvider(
                            this,
                            T05ViewModel.Factory(
                                deps = t05Deps,
                                session = authenticatedSession,
                                storeName = t04State.tenant?.storeName.orEmpty()
                            )
                        )[sessionKey, T05ViewModel::class.java]

                        val userMgmtDeps = remember(authenticatedSession.tenantId, authenticatedSession.userId, dbGeneration) {
                            (container.openUserManagementDependencies() as? DomainResult.Success)?.data
                        }
                        val userMgmtViewModel = userMgmtDeps?.let { deps ->
                            ViewModelProvider(
                                this,
                                UserManagementViewModel.Factory(
                                    deps = deps,
                                    session = authenticatedSession
                                )
                            )["user_mgmt_$sessionKey", UserManagementViewModel::class.java]
                        }

                        val t06Deps = remember(authenticatedSession.tenantId, authenticatedSession.userId, authenticatedSession.role, dbGeneration) {
                            if (authenticatedSession.role == UserRole.OWNER) {
                                (container.openT06InventoryDependencies() as? DomainResult.Success)?.data
                            } else {
                                null
                            }
                        }
                        val t06ViewModel = t06Deps?.let { deps ->
                            ViewModelProvider(
                                this,
                                T06InventoryViewModel.Factory(
                                    deps = deps,
                                    session = authenticatedSession
                                )
                            )["t06_inv_$sessionKey", T06InventoryViewModel::class.java]
                        }

                        val t07Deps = remember(authenticatedSession.tenantId, authenticatedSession.userId, authenticatedSession.role, dbGeneration) {
                            (container.openT07Dependencies() as? DomainResult.Success)?.data
                        }
                        val t07ViewModel = t07Deps?.let { deps ->
                            ViewModelProvider(
                                this,
                                T07CartViewModel.Factory(
                                    deps = deps,
                                    session = authenticatedSession
                                )
                            )["t07_cart_$sessionKey", T07CartViewModel::class.java]
                        }

                        val t08Deps = remember(authenticatedSession.tenantId, authenticatedSession.userId, authenticatedSession.role, dbGeneration) {
                            (container.openT08Dependencies() as? DomainResult.Success)?.data
                        }
                        val t08ViewModel = t08Deps?.let { deps ->
                            ViewModelProvider(
                                this,
                                T08DiscountViewModel.Factory(
                                    deps = deps,
                                    session = authenticatedSession
                                )
                            )["t08_discount_$sessionKey", T08DiscountViewModel::class.java]
                        }

                        val t09Deps = remember(authenticatedSession.tenantId, authenticatedSession.userId, authenticatedSession.role, dbGeneration) {
                            (container.openT09Dependencies() as? DomainResult.Success)?.data
                        }
                        val t09ViewModel = t09Deps?.let { deps ->
                            ViewModelProvider(
                                this,
                                T09CheckoutViewModel.Factory(
                                    deps = deps,
                                    session = authenticatedSession
                                )
                            )["t09_checkout_$sessionKey", T09CheckoutViewModel::class.java]
                        }

                        val t10Deps = remember(authenticatedSession.tenantId, authenticatedSession.userId, authenticatedSession.role, dbGeneration) {
                            (container.openT10Dependencies() as? DomainResult.Success)?.data
                        }
                        val t10ViewModel = t10Deps?.let { deps ->
                            ViewModelProvider(
                                this,
                                T10CashViewModel.Factory(
                                    deps = deps,
                                    session = authenticatedSession
                                )
                            )["t10_cash_$sessionKey", T10CashViewModel::class.java]
                        }

                        val t11Deps = remember(authenticatedSession.tenantId, authenticatedSession.userId, authenticatedSession.role, dbGeneration) {
                            (container.openT11Dependencies() as? DomainResult.Success)?.data
                        }
                        val t11ViewModel = t11Deps?.let { deps ->
                            ViewModelProvider(
                                this,
                                T11RefundViewModel.Factory(
                                    deps = deps,
                                    session = authenticatedSession
                                )
                            )["t11_refund_$sessionKey", T11RefundViewModel::class.java]
                        }

                        val t12Deps = remember(authenticatedSession.tenantId, authenticatedSession.userId, authenticatedSession.role, dbGeneration) {
                            (container.openT12Dependencies() as? DomainResult.Success)?.data
                        }
                        val t12ViewModel = t12Deps?.let { deps ->
                            ViewModelProvider(
                                this,
                                T12ReceiptViewModel.Factory(
                                    deps = deps,
                                    session = authenticatedSession
                                )
                            )["t12_receipt_$sessionKey", T12ReceiptViewModel::class.java]
                        }

                        val t13Deps = remember(authenticatedSession.tenantId, authenticatedSession.userId, authenticatedSession.role, dbGeneration) {
                            if (authenticatedSession.role == UserRole.OWNER) {
                                (container.openT13Dependencies(
                                    onRestoreCompleted = {
                                        pendingPostRestoreReload = true
                                    }
                                ) as? DomainResult.Success)?.data
                            } else {
                                null
                            }
                        }
                        val t13ViewModel = t13Deps?.let { deps ->
                            ViewModelProvider(
                                this,
                                T13BackupViewModel.Factory(
                                    deps = deps,
                                    session = authenticatedSession
                                )
                            )["t13_backup_$sessionKey", T13BackupViewModel::class.java]
                        }
                        val t13UiState = t13ViewModel?.uiState?.collectAsState()?.value
                        LaunchedEffect(pendingPostRestoreReload, t13UiState?.lastRestoreReport) {
                            if (pendingPostRestoreReload && t13UiState?.lastRestoreReport == null) {
                                pendingPostRestoreReload = false
                                stayInLicenseStatus = false
                                dbGeneration += 1
                                viewModel.initialize()
                            }
                        }

                        val t14Deps = remember(authenticatedSession.tenantId, authenticatedSession.userId, authenticatedSession.role, dbGeneration) {
                            if (authenticatedSession.role == UserRole.OWNER) {
                                (container.openT14Dependencies() as? DomainResult.Success)?.data
                            } else {
                                null
                            }
                        }
                        val t14ViewModel = t14Deps?.let { deps ->
                            ViewModelProvider(
                                this,
                                T14ReportViewModel.Factory(
                                    deps = deps,
                                    session = authenticatedSession
                                )
                            )["t14_report_$sessionKey", T14ReportViewModel::class.java]
                        }

                        val t15Deps = remember(authenticatedSession.tenantId, authenticatedSession.userId, authenticatedSession.role, dbGeneration) {
                            if (authenticatedSession.role == UserRole.OWNER) {
                                (container.openT15Dependencies() as? DomainResult.Success)?.data
                            } else {
                                null
                            }
                        }
                        val t15ViewModel = t15Deps?.let { deps ->
                            ViewModelProvider(
                                this,
                                T15CentralCatalogViewModel.Factory(
                                    deps = deps,
                                    session = authenticatedSession
                                )
                            )["t15_central_$sessionKey", T15CentralCatalogViewModel::class.java]
                        }

                        val t16Deps = remember(authenticatedSession.tenantId, authenticatedSession.userId, authenticatedSession.role, dbGeneration) {
                            (container.openT16Dependencies() as? DomainResult.Success)?.data
                        }
                        val t16ViewModel = t16Deps?.let { deps ->
                            ViewModelProvider(
                                this,
                                T16CustomerViewModel.Factory(
                                    deps = deps,
                                    session = authenticatedSession
                                )
                            )["t16_customer_$sessionKey", T16CustomerViewModel::class.java]
                        }

                        val t17Deps = remember(authenticatedSession.tenantId, authenticatedSession.userId, authenticatedSession.role, dbGeneration) {
                            (container.openT17Dependencies() as? DomainResult.Success)?.data
                        }
                        val t17ViewModel = t17Deps?.let { deps ->
                            ViewModelProvider(
                                this,
                                T17PromotionLoyaltyViewModel.Factory(
                                    deps = deps,
                                    session = authenticatedSession
                                )
                            )["t17_promo_loyalty_$sessionKey", T17PromotionLoyaltyViewModel::class.java]
                        }

                        val t18Deps = remember(authenticatedSession.tenantId, authenticatedSession.userId, authenticatedSession.role, dbGeneration) {
                            (container.openT18Dependencies() as? DomainResult.Success)?.data
                        }
                        val t18OpnameViewModel = t18Deps?.let { deps ->
                            ViewModelProvider(
                                this,
                                T18StockOpnameViewModel.Factory(
                                    deps = deps,
                                    session = authenticatedSession
                                )
                            )["t18_stock_opname_$sessionKey", T18StockOpnameViewModel::class.java]
                        }
                        val t18NonSaleViewModel = t18Deps?.let { deps ->
                            ViewModelProvider(
                                this,
                                T18NonSaleStockOutViewModel.Factory(
                                    deps = deps,
                                    session = authenticatedSession
                                )
                            )["t18_non_sale_out_$sessionKey", T18NonSaleStockOutViewModel::class.java]
                        }

                        val t19Deps = remember(authenticatedSession.tenantId, authenticatedSession.userId, authenticatedSession.role, dbGeneration) {
                            (container.openT19Dependencies() as? DomainResult.Success)?.data
                        }
                        val t19ViewModel = t19Deps?.let { deps ->
                            ViewModelProvider(
                                this,
                                T19CrmViewModel.Factory(
                                    deps = deps,
                                    session = authenticatedSession
                                )
                            )["t19_crm_$sessionKey", T19CrmViewModel::class.java]
                        }

                        val t21Deps = remember(authenticatedSession.tenantId, authenticatedSession.userId, dbGeneration) {
                            (container.openT21Dependencies() as? DomainResult.Success)?.data
                        }
                        val t21ViewModel = t21Deps?.let { deps ->
                            ViewModelProvider(
                                this,
                                T21BlendAssistantViewModel.Factory(
                                    deps = deps,
                                    session = authenticatedSession
                                )
                            )["t21_blend_$sessionKey", T21BlendAssistantViewModel::class.java]
                        }

                        val t22Deps = remember(authenticatedSession.tenantId, authenticatedSession.userId, authenticatedSession.role, dbGeneration) {
                            if (authenticatedSession.role == UserRole.OWNER) {
                                (container.openT22Dependencies() as? DomainResult.Success)?.data
                            } else {
                                null
                            }
                        }
                        val t22ViewModel = t22Deps?.let { deps ->
                            ViewModelProvider(
                                this,
                                T22EssentialOilViewModel.Factory(
                                    deps = deps,
                                    session = authenticatedSession
                                )
                            )["t22_essential_oil_$sessionKey", T22EssentialOilViewModel::class.java]
                        }

                        T05RootScreen(
                            viewModel = t05ViewModel,
                            onExitWorkspace = { stayInLicenseStatus = true },
                            userDisplayName = t04State.activeUser?.displayName.orEmpty(),
                            licenseSummary = t04State.licenseSummary,
                            currentThemeMode = themeMode,
                            onSelectThemeMode = { selectedMode ->
                                themeMode = selectedMode
                                themePreferences.saveThemeMode(selectedMode)
                            },
                            onOpenLicenseStatus = { stayInLicenseStatus = true },
                            onOpenQrActivation = { viewModel.openDeviceActivationFromGate() },
                            onOpenStoreProfile = { viewModel.openStoreProfileEdit() },
                            onLogout = {
                                t15ViewModel?.clearSensitiveCacheOnLock()
                                stayInLicenseStatus = false
                                viewModel.logout()
                            },
                            userManagementViewModel = userMgmtViewModel,
                            t06ViewModel = t06ViewModel,
                            t07ViewModel = t07ViewModel,
                            t08ViewModel = t08ViewModel,
                            t09ViewModel = t09ViewModel,
                            t10ViewModel = t10ViewModel,
                            t11ViewModel = t11ViewModel,
                            t12ViewModel = t12ViewModel,
                            t13ViewModel = t13ViewModel,
                            t14ViewModel = t14ViewModel,
                            t15ViewModel = t15ViewModel,
                            t16ViewModel = t16ViewModel,
                            t17ViewModel = t17ViewModel,
                            t18OpnameViewModel = t18OpnameViewModel,
                            t18NonSaleViewModel = t18NonSaleViewModel,
                            t19ViewModel = t19ViewModel,
                            t21ViewModel = t21ViewModel,
                            t22ViewModel = t22ViewModel
                        )
                    } else {
                        T04RootScreen(
                            viewModel = viewModel,
                            onOpenOperationalWorkspace = null
                        )
                    }
                } else {
                    val recoveryOwnerSession = activeSession?.takeIf {
                        it.isAuthenticated &&
                            it.role == UserRole.OWNER &&
                            t04State.licenseSummary?.status == SubscriptionStatus.RECOVERY_MODE
                    }
                    val recoveryT13Deps = remember(recoveryOwnerSession?.tenantId, recoveryOwnerSession?.userId) {
                        if (recoveryOwnerSession != null) {
                            (container.openT13Dependencies() as? DomainResult.Success)?.data
                        } else {
                            null
                        }
                    }
                    val recoveryT13Vm = recoveryT13Deps?.let { deps ->
                        recoveryOwnerSession?.let { session ->
                            ViewModelProvider(
                                this,
                                T13BackupViewModel.Factory(
                                    deps = deps,
                                    session = session
                                )
                            )["t13_recovery_${session.tenantId.value}_${session.userId.value}", T13BackupViewModel::class.java]
                        }
                    }
                    val recoveryState = recoveryT13Vm?.uiState?.collectAsState()?.value
                    var pendingRecoveryBackupId by remember { mutableStateOf<String?>(null) }
                    val recoveryExportLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.CreateDocument(BackupConstants.ARCHIVE_MIME_TYPE)
                    ) { uri ->
                        val bId = pendingRecoveryBackupId
                        pendingRecoveryBackupId = null
                        recoveryT13Vm?.exportBackupToUri(backupId = bId, uriString = uri?.toString())
                    }
                    LaunchedEffect(recoveryState?.pendingExport) {
                        val req = recoveryState?.pendingExport ?: return@LaunchedEffect
                        pendingRecoveryBackupId = req.backupId
                        recoveryT13Vm?.onExportLauncherConsumed()
                        try {
                            recoveryExportLauncher.launch(req.suggestedFileName)
                        } catch (_: android.content.ActivityNotFoundException) {
                            pendingRecoveryBackupId = null
                            recoveryT13Vm?.exportBackupToUri(backupId = req.backupId, uriString = null)
                        }
                    }
                    T04RootScreen(
                        viewModel = viewModel,
                        onOpenOperationalWorkspace = if (authenticatedSession != null) {
                            { stayInLicenseStatus = false }
                        } else {
                            null
                        },
                        onOpenRecoveryExportBackup = recoveryT13Vm?.let { vm ->
                            {
                                vm.loadStatus()
                                vm.requestExportBackup(null)
                            }
                        }
                    )
                    recoveryState?.banner?.let { banner ->
                        AlertDialog(
                            onDismissRequest = { recoveryT13Vm?.clearBanner() },
                            title = { Text("Ekspor Backup Data") },
                            text = { Text(banner.message) },
                            confirmButton = {
                                TextButton(onClick = { recoveryT13Vm?.clearBanner() }) {
                                    Text("Tutup")
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    private fun applyWindowBrandAppearance(useDarkTheme: Boolean, useJadeChrome: Boolean) {
        val backgroundColor = if (useDarkTheme) {
            PosBackgroundDark.toArgb()
        } else {
            PosBackgroundLight.toArgb()
        }
        window.setBackgroundDrawable(ColorDrawable(backgroundColor))
        if (useDarkTheme || useJadeChrome) {
            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
                navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
            )
        } else {
            val lightFallbackScrim = PosSelectionText.copy(alpha = 0.50f).toArgb()
            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.light(
                    AndroidColor.TRANSPARENT,
                    lightFallbackScrim
                ),
                navigationBarStyle = SystemBarStyle.light(
                    AndroidColor.TRANSPARENT,
                    lightFallbackScrim
                )
            )
        }
    }
}

