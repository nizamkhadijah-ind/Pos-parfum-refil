package com.sumberbarokah.posparfumrefill.presentation.t04

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.sumberbarokah.posparfumrefill.domain.license.QrRequestType
import com.sumberbarokah.posparfumrefill.platform.qr.SimulatedQrLicenseOption

@Composable
internal fun DeviceActivationScreen(
    state: T04UiState,
    onSelectRequestType: (QrRequestType) -> Unit,
    onGenerateQrRequest: () -> Unit,
    onQrResponseChange: (String) -> Unit,
    onSubmitQrResponse: () -> Unit,
    onSelectDebugSimulationOption: (SimulatedQrLicenseOption) -> Unit,
    onSimulateDebugQrResponse: () -> Unit,
    onGoToLogin: () -> Unit,
    onBack: (() -> Unit)?,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier,
    onQrResponseScanned: (String) -> Unit = {},
    onQrScanFailed: (String) -> Unit = {},
    onStartDemoTrial: () -> Unit = {
        onSelectRequestType(QrRequestType.ACTIVATE_TRIAL)
        onGenerateQrRequest()
    },
    onStartPaidLicense: () -> Unit = {
        onSelectRequestType(QrRequestType.ACTIVATE_LICENSE)
        onGenerateQrRequest()
    },
    onBackToOnboardingChoice: () -> Unit = {},
    onSubscribeFromDemo: () -> Unit = {
        onSelectRequestType(QrRequestType.ACTIVATE_LICENSE)
        onGenerateQrRequest()
    }
) {
    if (state.isOnboardingActivationMode) {
        OnboardingActivationScreen(
            state = state,
            onStartDemoTrial = onStartDemoTrial,
            onStartPaidLicense = onStartPaidLicense,
            onBackToChoice = onBackToOnboardingChoice,
            onGenerateQrRequest = onGenerateQrRequest,
            onQrResponseChange = onQrResponseChange,
            onQrResponseScanned = onQrResponseScanned,
            onQrScanFailed = onQrScanFailed,
            onSubmitQrResponse = onSubmitQrResponse,
            onSelectDebugSimulationOption = onSelectDebugSimulationOption,
            onSimulateDebugQrResponse = onSimulateDebugQrResponse,
            onGoToLogin = onGoToLogin,
            onDismissBanner = onDismissBanner,
            modifier = modifier
        )
    } else {
        LicenseManagementScreen(
            state = state,
            onSelectRequestType = onSelectRequestType,
            onSubscribeFromDemo = onSubscribeFromDemo,
            onGenerateQrRequest = onGenerateQrRequest,
            onQrResponseChange = onQrResponseChange,
            onQrResponseScanned = onQrResponseScanned,
            onQrScanFailed = onQrScanFailed,
            onSubmitQrResponse = onSubmitQrResponse,
            onSelectDebugSimulationOption = onSelectDebugSimulationOption,
            onSimulateDebugQrResponse = onSimulateDebugQrResponse,
            onGoToLogin = onGoToLogin,
            onBack = onBack,
            onDismissBanner = onDismissBanner,
            modifier = modifier
        )
    }
}
