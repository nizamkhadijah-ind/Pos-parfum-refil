package com.aistudio.posparfum

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider
import com.aistudio.posparfum.domain.model.SubscriptionStatus
import com.aistudio.posparfum.domain.result.DomainResult
import com.aistudio.posparfum.presentation.t04.T04AppContainer
import com.aistudio.posparfum.presentation.t04.T04RootScreen
import com.aistudio.posparfum.presentation.t04.T04Screen
import com.aistudio.posparfum.presentation.t04.T04ViewModel
import com.aistudio.posparfum.presentation.t05.T05RootScreen
import com.aistudio.posparfum.presentation.t05.T05ViewModel
import com.aistudio.posparfum.presentation.theme.PosParfumTheme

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
                var showT05Workspace by remember { mutableStateOf(false) }
                val activeSession = t04State.activeSession

                LaunchedEffect(activeSession, t04State.currentScreen, t04State.licenseSummary?.status) {
                    if (activeSession == null ||
                        !activeSession.isAuthenticated ||
                        t04State.currentScreen != T04Screen.LICENSE_STATUS ||
                        t04State.licenseSummary?.status == SubscriptionStatus.RECOVERY_MODE
                    ) {
                        showT05Workspace = false
                    }
                }

                if (showT05Workspace && activeSession != null && activeSession.isAuthenticated) {
                    val t05Deps = remember(activeSession.tenantId, activeSession.userId) {
                        (container.openT05Dependencies() as? DomainResult.Success)?.data
                    }
                    if (t05Deps != null) {
                        val sessionKey = "t05_${activeSession.tenantId.value}_${activeSession.userId.value}_${activeSession.role.name}"
                        val t05ViewModel = ViewModelProvider(
                            this,
                            T05ViewModel.Factory(
                                deps = t05Deps,
                                session = activeSession,
                                storeName = t04State.tenant?.storeName.orEmpty()
                            )
                        )[sessionKey, T05ViewModel::class.java]

                        T05RootScreen(
                            viewModel = t05ViewModel,
                            onExitWorkspace = { showT05Workspace = false }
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
                        onOpenOperationalWorkspace = {
                            if (activeSession?.isAuthenticated == true) {
                                showT05Workspace = true
                            }
                        }
                    )
                }
            }
        }
    }
}
