package com.sumberbarokah.posparfumrefill.presentation.t04

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.platform.qr.SimulatedQrLicenseOption
import com.sumberbarokah.posparfumrefill.presentation.theme.posBrandAccentColor

@Composable
internal fun OnboardingActivationScreen(
    state: T04UiState,
    onStartDemoTrial: () -> Unit,
    onStartPaidLicense: () -> Unit,
    onBackToChoice: () -> Unit,
    onGenerateQrRequest: () -> Unit,
    onQrResponseChange: (String) -> Unit,
    onQrResponseScanned: (String) -> Unit,
    onQrScanFailed: (String) -> Unit,
    onSubmitQrResponse: () -> Unit,
    onSelectDebugSimulationOption: (SimulatedQrLicenseOption) -> Unit,
    onSimulateDebugQrResponse: () -> Unit,
    onGoToLogin: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val qrSnapshot = rememberQrRequestStatusSnapshot(state)
    val step = state.onboardingActivationStep

    val (headerTitle, headerSubtitle) = when (step) {
        OnboardingActivationStep.CHOICE ->
            "Mulai Gunakan POS Parfum" to "Pilih cara memulai penggunaan aplikasi sesuai kebutuhan toko Anda."
        OnboardingActivationStep.DEMO_QR ->
            "Aktivasi Demo Gratis" to "Untuk mulai menggunakan POS Parfum, pindai kode QR ini melalui aplikasi Administrator."
        OnboardingActivationStep.PAID_QR ->
            "Aktivasi Lisensi Berbayar" to "Untuk mengaktifkan lisensi berbayar toko Anda, pindai kode QR ini melalui aplikasi Administrator."
    }

    T04AdaptiveContainer(
        modifier = modifier.testTag("device_activation_screen"),
        supportingPane = {
            T04BrandHeader(
                title = headerTitle,
                subtitle = headerSubtitle
            )
            T04StepIndicator(currentStep = 3)
            StoreAndDeviceStatusCard(
                state = state,
                qrSnapshot = qrSnapshot
            )
            if (step != OnboardingActivationStep.CHOICE) {
                T04SecondaryButton(
                    text = "Pilih Cara Aktivasi Lain",
                    onClick = onBackToChoice,
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    testTag = "back_to_onboarding_choice_button"
                )
            }
        }
    ) {
        if (state.banner != null) {
            T04FeedbackBannerView(banner = state.banner, onDismiss = onDismissBanner)
        }

        if (!state.hasTrustedPublicKey) {
            T04FeedbackBannerView(
                banner = FeedbackBanner(
                    message = "Kunci verifikasi Administrator belum tersedia pada build ini. Balasan tidak dapat diverifikasi sampai build resmi digunakan.",
                    severity = MessageSeverity.WARNING
                )
            )
        }

        when (step) {
            OnboardingActivationStep.CHOICE -> OnboardingChoiceCards(
                hasUsedDemo = state.hasUsedDemo,
                isSubmitting = state.isSubmitting,
                onStartDemoTrial = onStartDemoTrial,
                onStartPaidLicense = onStartPaidLicense
            )
            OnboardingActivationStep.DEMO_QR,
            OnboardingActivationStep.PAID_QR -> OnboardingQrFlowContent(
                state = state,
                qrSnapshot = qrSnapshot,
                onRetryOrRenewQr = onGenerateQrRequest,
                onQrResponseChange = onQrResponseChange,
                onQrResponseScanned = onQrResponseScanned,
                onQrScanFailed = onQrScanFailed,
                onSubmitQrResponse = onSubmitQrResponse,
                onSelectDebugSimulationOption = onSelectDebugSimulationOption,
                onSimulateDebugQrResponse = onSimulateDebugQrResponse,
                onGoToLogin = onGoToLogin
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun OnboardingChoiceCards(
    hasUsedDemo: Boolean,
    isSubmitting: Boolean,
    onStartDemoTrial: () -> Unit,
    onStartPaidLicense: () -> Unit
) {
    val accent = posBrandAccentColor()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("onboarding_demo_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, accent),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                T04StatusChip(
                    text = "GRATIS 14 HARI",
                    severity = MessageSeverity.SUCCESS,
                    modifier = Modifier.testTag("onboarding_demo_badge")
                )
            }

            Text(
                text = "Coba Gratis 14 Hari",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = "Gunakan seluruh fitur Premium selama 14 hari: katalog parfum pusat, asisten racik aroma, essential oil, promosi & loyalitas, serta laporan analisis lanjutan.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            T04PrimaryButton(
                text = "Mulai Demo Gratis",
                onClick = onStartDemoTrial,
                enabled = !hasUsedDemo,
                isLoading = isSubmitting,
                icon = Icons.AutoMirrored.Rounded.ArrowForward,
                testTag = "onboarding_start_demo_button"
            )

            Text(
                text = if (hasUsedDemo) {
                    "Masa percobaan demo 14 hari sudah pernah digunakan untuk toko ini."
                } else {
                    "Tidak memerlukan pembayaran untuk memulai masa percobaan."
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("onboarding_paid_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Sudah Berlangganan?",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = "Aktifkan lisensi berbayar untuk toko Anda melalui aplikasi Administrator.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            T04SecondaryButton(
                text = "Aktivasi Lisensi Berbayar",
                onClick = onStartPaidLicense,
                enabled = !isSubmitting,
                icon = Icons.Rounded.Lock,
                testTag = "onboarding_start_paid_button"
            )

            Text(
                text = "Gunakan pilihan ini jika Anda sudah memiliki lisensi dan ingin langsung mengaktifkan aplikasi tanpa menggunakan masa demo.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun OnboardingQrFlowContent(
    state: T04UiState,
    qrSnapshot: QrRequestStatusSnapshot,
    onRetryOrRenewQr: () -> Unit,
    onQrResponseChange: (String) -> Unit,
    onQrResponseScanned: (String) -> Unit,
    onQrScanFailed: (String) -> Unit,
    onSubmitQrResponse: () -> Unit,
    onSelectDebugSimulationOption: (SimulatedQrLicenseOption) -> Unit,
    onSimulateDebugQrResponse: () -> Unit,
    onGoToLogin: () -> Unit
) {
    val pending = state.pendingQr

    val (onboardingStatusLabel, onboardingStatusSeverity) = when {
        state.isSubmitting -> "Permintaan sedang diproses" to MessageSeverity.INFO
        pending != null && qrSnapshot.isPendingExpired -> "QR kedaluwarsa" to MessageSeverity.ERROR
        pending != null && !qrSnapshot.isPendingUsed -> "Menunggu persetujuan administrator" to MessageSeverity.INFO
        else -> "Menunggu permintaan QR" to MessageSeverity.WARNING
    }

    T04SectionCard(
        title = "Permintaan QR Aktivasi",
        modifier = Modifier.testTag("onboarding_qr_flow_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("onboarding_qr_status_panel"),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (pending != null && !qrSnapshot.isPendingExpired && !qrSnapshot.isPendingUsed && !state.isSubmitting) {
                T04StatusChip(
                    text = "QR aktif",
                    severity = MessageSeverity.SUCCESS,
                    modifier = Modifier.testTag("onboarding_qr_active_chip")
                )
            }
            T04StatusChip(
                text = onboardingStatusLabel,
                severity = onboardingStatusSeverity,
                modifier = Modifier.testTag("onboarding_qr_state_chip")
            )
        }

        if (pending == null && state.qrGenerationError.isNullOrBlank()) {
            Text(
                text = "Permintaan QR belum dibuat. Tekan tombol di bawah untuk membuat kode QR.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            T04PrimaryButton(
                text = "Buat Kode QR Aktivasi",
                onClick = onRetryOrRenewQr,
                isLoading = state.isSubmitting,
                icon = Icons.Rounded.CheckCircle,
                testTag = "generate_qr_request_button"
            )
        } else {
            QrRequestResultBlock(
                state = state,
                qrSnapshot = qrSnapshot,
                onRetryOrRenewQr = onRetryOrRenewQr,
                showFourStepGuide = true
            )
        }
    }

    AdminReplyVerificationCard(
        state = state,
        qrSnapshot = qrSnapshot,
        onQrResponseChange = onQrResponseChange,
        onQrResponseScanned = onQrResponseScanned,
        onQrScanFailed = onQrScanFailed,
        onSubmitQrResponse = onSubmitQrResponse
    )

    DebugQrSimulatorSlot.Content(
        isAvailable = state.isDebugSimulationAvailable,
        hasPendingRequest = pending != null,
        isSubmitting = state.isSubmitting,
        selectedOption = state.selectedDebugSimulationOption,
        onSelectOption = onSelectDebugSimulationOption,
        onSimulateAndVerify = onSimulateDebugQrResponse
    )

    if (state.canNavigateToLogin && state.returnScreenFromActivation == null) {
        T04SecondaryButton(
            text = "Lanjut Masuk",
            onClick = onGoToLogin,
            testTag = "go_to_login_button"
        )
    }
}
