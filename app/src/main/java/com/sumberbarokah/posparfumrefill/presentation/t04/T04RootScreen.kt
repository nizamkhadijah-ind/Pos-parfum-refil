package com.sumberbarokah.posparfumrefill.presentation.t04

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.R
import com.sumberbarokah.posparfumrefill.presentation.theme.PosError

@Composable
fun T04RootScreen(
    viewModel: T04ViewModel,
    modifier: Modifier = Modifier,
    onOpenOperationalWorkspace: (() -> Unit)? = null,
    onOpenRecoveryExportBackup: (() -> Unit)? = null
) {
    val state by viewModel.uiState.collectAsState()

    BackHandler(
        enabled = state.currentScreen == T04Screen.STORE_PROFILE_EDIT ||
            (state.currentScreen == T04Screen.DEVICE_ACTIVATION && (
                (state.isOnboardingActivationMode && state.onboardingActivationStep != OnboardingActivationStep.CHOICE) ||
                    state.returnScreenFromActivation != null
                )) ||
            (state.currentScreen == T04Screen.LICENSE_STATUS && onOpenOperationalWorkspace != null)
    ) {
        when (state.currentScreen) {
            T04Screen.STORE_PROFILE_EDIT -> viewModel.closeStoreProfileEdit()
            T04Screen.DEVICE_ACTIVATION -> {
                if (state.isOnboardingActivationMode && state.onboardingActivationStep != OnboardingActivationStep.CHOICE) {
                    viewModel.backToOnboardingActivationChoice()
                } else {
                    viewModel.closeDeviceActivationBack()
                }
            }
            T04Screen.LICENSE_STATUS -> onOpenOperationalWorkspace?.invoke()
            else -> Unit
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("t04_root_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
        ) {
            when (state.currentScreen) {
                T04Screen.LOADING -> LoadingScreen()
                T04Screen.DATABASE_ERROR -> DatabaseErrorScreen(
                    message = state.databaseErrorMessage
                        ?: "Database lokal terenkripsi tidak dapat dibuka saat ini.",
                    onRetry = viewModel::initialize
                )
                T04Screen.ONBOARDING -> OnboardingScreen(
                    state = state,
                    onStoreNameChange = viewModel::updateOnboardingStoreName,
                    onOwnerNameChange = viewModel::updateOnboardingOwnerName,
                    onWhatsappChange = viewModel::updateOnboardingWhatsapp,
                    onStoreAddressChange = viewModel::updateOnboardingStoreAddress,
                    onStorePhoneChange = viewModel::updateOnboardingStorePhone,
                    onStoreWhatsappChange = viewModel::updateOnboardingStoreWhatsapp,
                    onReceiptStoreNameChange = viewModel::updateOnboardingReceiptStoreName,
                    onSubmit = viewModel::submitOnboarding,
                    onDismissBanner = viewModel::clearBanner
                )
                T04Screen.OWNER_SETUP -> OwnerSetupScreen(
                    state = state,
                    onDisplayNameChange = viewModel::updateOwnerDisplayName,
                    onPinChange = viewModel::updateOwnerPin,
                    onConfirmPinChange = viewModel::updateOwnerConfirmPin,
                    onSubmit = viewModel::submitOwnerSetup,
                    onDismissBanner = viewModel::clearBanner
                )
                T04Screen.DEVICE_ACTIVATION -> DeviceActivationScreen(
                    state = state,
                    onSelectRequestType = viewModel::selectQrRequestType,
                    onGenerateQrRequest = viewModel::generateQrRequest,
                    onQrResponseChange = viewModel::updateQrResponseInput,
                    onQrResponseScanned = viewModel::onQrResponseScanned,
                    onQrScanFailed = viewModel::onQrScanFailed,
                    onSubmitQrResponse = viewModel::submitQrResponse,
                    onSelectDebugSimulationOption = viewModel::selectDebugSimulationOption,
                    onSimulateDebugQrResponse = viewModel::simulateDebugQrResponse,
                    onGoToLogin = viewModel::goToLoginIfAllowed,
                    onBack = state.returnScreenFromActivation?.let { { viewModel.closeDeviceActivationBack() } },
                    onDismissBanner = viewModel::clearBanner,
                    onStartDemoTrial = viewModel::startDemoTrialOnboarding,
                    onStartPaidLicense = viewModel::startPaidLicenseOnboarding,
                    onBackToOnboardingChoice = viewModel::backToOnboardingActivationChoice,
                    onSubscribeFromDemo = viewModel::startPaidSubscriptionFromManagement
                )
                T04Screen.DEMO_SUCCESS -> DemoActivationSuccessScreen(
                    state = state,
                    onContinueToLogin = viewModel::continueToLoginAfterDemo
                )
                T04Screen.LOGIN -> LoginScreen(
                    state = state,
                    onSelectUser = viewModel::selectLoginUser,
                    onPinChange = viewModel::updateLoginPin,
                    onSubmitLogin = viewModel::submitLogin,
                    onOpenActivation = viewModel::openDeviceActivationFromGate,
                    onDismissBanner = viewModel::clearBanner
                )
                T04Screen.LICENSE_STATUS -> LicenseStatusScreen(
                    state = state,
                    onOpenActivation = viewModel::openDeviceActivationFromGate,
                    onOpenStoreProfile = viewModel::openStoreProfileEdit,
                    onRefreshStatus = viewModel::refreshStatus,
                    onLogout = viewModel::logout,
                    onDismissBanner = viewModel::clearBanner,
                    onOpenOperationalWorkspace = onOpenOperationalWorkspace,
                    onOpenRecoveryExportBackup = onOpenRecoveryExportBackup
                )
                T04Screen.STORE_PROFILE_EDIT -> StoreProfileEditScreen(
                    state = state,
                    onAddressChange = { viewModel.updateStoreProfileField(storeAddress = it) },
                    onReceiptNameChange = { viewModel.updateStoreProfileField(receiptStoreName = it) },
                    onPhoneChange = { viewModel.updateStoreProfileField(storePhone = it) },
                    onWhatsappChange = { viewModel.updateStoreProfileField(storeWhatsapp = it) },
                    onSave = viewModel::submitStoreProfileUpdate,
                    onBack = viewModel::closeStoreProfileEdit,
                    onDismissBanner = viewModel::clearBanner
                )
            }
        }
    }
}

@Composable
private fun LoadingScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .testTag("loading_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(44.dp),
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = stringResource(R.string.t04_loading_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun DatabaseErrorScreen(
    message: String,
    onRetry: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .testTag("database_error_screen"),
        contentAlignment = Alignment.Center
    ) {
        T04SectionCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Warning,
                    contentDescription = "Peringatan kesalahan database",
                    tint = PosError,
                    modifier = Modifier.size(40.dp)
                )
                Text(
                    text = stringResource(R.string.t04_db_error_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Data lokal tidak dihapus otomatis demi menjaga keamanan catatan toko.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                T04PrimaryButton(
                    text = "Coba Lagi",
                    onClick = onRetry,
                    icon = Icons.Rounded.Refresh,
                    testTag = "db_error_retry_button"
                )
            }
        }
    }
}
