package com.sumberbarokah.posparfumrefill

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.presentation.t04.DeviceActivationState
import com.sumberbarokah.posparfumrefill.presentation.t04.T04AppContainer
import com.sumberbarokah.posparfumrefill.presentation.t04.T04RootScreen
import com.sumberbarokah.posparfumrefill.presentation.t04.T04Screen
import com.sumberbarokah.posparfumrefill.presentation.t04.T04ViewModel
import com.sumberbarokah.posparfumrefill.presentation.t05.T05RootScreen
import com.sumberbarokah.posparfumrefill.presentation.t05.T05ViewModel
import com.sumberbarokah.posparfumrefill.presentation.theme.PosParfumTheme

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: T04ViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = T04AppContainer(applicationContext)
        viewModel = ViewModelProvider(
            this,
            T04ViewModel.Factory(
                dependenciesLoader = container::openDependencies,
                onClose = container::close
            )
        )[T04ViewModel::class.java]

        setContent {
            PosParfumTheme {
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

                LaunchedEffect(activeSession, t04State.licenseSummary?.status) {
                    if (activeSession == null ||
                        !activeSession.isAuthenticated ||
                        t04State.licenseSummary?.status == SubscriptionStatus.RECOVERY_MODE
                    ) {
                        stayInLicenseStatus = false
                    }
                }

                if (authenticatedSession != null && !stayInLicenseStatus) {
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

                        T05RootScreen(
                            viewModel = t05ViewModel,
                            onExitWorkspace = { stayInLicenseStatus = true },
                            userDisplayName = t04State.activeUser?.displayName.orEmpty(),
                            licenseSummary = t04State.licenseSummary,
                            onOpenLicenseStatus = { stayInLicenseStatus = true },
                            onOpenQrActivation = { viewModel.openDeviceActivationFromGate() },
                            onOpenStoreProfile = { viewModel.openStoreProfileEdit() },
                            onLogout = {
                                stayInLicenseStatus = false
                                viewModel.logout()
                            }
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
}
