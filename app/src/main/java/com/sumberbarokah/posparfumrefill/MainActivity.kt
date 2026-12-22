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
import com.sumberbarokah.posparfumrefill.presentation.t12.T12ReceiptViewModel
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
                    val t05Deps = remember(authenticatedSession.tenantId, authenticatedSession.userId) {
                        (container.openT05Dependencies() as? DomainResult.Success)?.data
                    }
                    if (t05Deps != null) {
                        val sessionKey = "t05_${authenticatedSession.tenantId.value}_${authenticatedSession.userId.value}_${authenticatedSession.role.name}"
                        val t05ViewModel = ViewModelProvider(
                            this,
                            T05ViewModel.Factory(
                                deps = t05Deps,
                                session = authenticatedSession,
                                storeName = t04State.tenant?.storeName.orEmpty()
                            )
                        )[sessionKey, T05ViewModel::class.java]

                        val userMgmtDeps = remember(authenticatedSession.tenantId, authenticatedSession.userId) {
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

                        val t06Deps = remember(authenticatedSession.tenantId, authenticatedSession.userId, authenticatedSession.role) {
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

                        val t07Deps = remember(authenticatedSession.tenantId, authenticatedSession.userId, authenticatedSession.role) {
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

                        val t08Deps = remember(authenticatedSession.tenantId, authenticatedSession.userId, authenticatedSession.role) {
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

                        val t09Deps = remember(authenticatedSession.tenantId, authenticatedSession.userId, authenticatedSession.role) {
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

                        val t10Deps = remember(authenticatedSession.tenantId, authenticatedSession.userId, authenticatedSession.role) {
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

                        val t11Deps = remember(authenticatedSession.tenantId, authenticatedSession.userId, authenticatedSession.role) {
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

                        val t12Deps = remember(authenticatedSession.tenantId, authenticatedSession.userId, authenticatedSession.role) {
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
                            t12ViewModel = t12ViewModel
                        )
                    } else {
                        T04RootScreen(
                            viewModel = viewModel,
                            onOpenOperationalWorkspace = null
                        )
                    }
                } else {
                    T04RootScreen(
                        viewModel = viewModel,
                        onOpenOperationalWorkspace = if (authenticatedSession != null) {
                            { stayInLicenseStatus = false }
                        } else {
                            null
                        }
                    )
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

