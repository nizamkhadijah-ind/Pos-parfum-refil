package com.sumberbarokah.posparfumrefill.presentation.t04

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.domain.license.QrRequestType
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.platform.qr.SimulatedQrLicenseOption
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipBorder
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posInfoBorderColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posInfoSoftContainerColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LicenseManagementScreen(
    state: T04UiState,
    onSelectRequestType: (QrRequestType) -> Unit,
    onSubscribeFromDemo: () -> Unit,
    onGenerateQrRequest: () -> Unit,
    onQrResponseChange: (String) -> Unit,
    onQrResponseScanned: (String) -> Unit,
    onQrScanFailed: (String) -> Unit,
    onSubmitQrResponse: () -> Unit,
    onSelectDebugSimulationOption: (SimulatedQrLicenseOption) -> Unit,
    onSimulateDebugQrResponse: () -> Unit,
    onGoToLogin: () -> Unit,
    onBack: (() -> Unit)?,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val qrSnapshot = rememberQrRequestStatusSnapshot(state)
    val pending = state.pendingQr
    val canCreateNewRequest = pending == null ||
        qrSnapshot.isPendingExpired ||
        qrSnapshot.isPendingUsed ||
        state.selectedQrRequestType != pending.pendingRequest.requestType

    val summary = state.licenseSummary
    val licenseState = state.licenseState
    val showActivatePaidOption = licenseState == null ||
        summary?.status == SubscriptionStatus.DEMO ||
        licenseState.paidPeriodStartedAtEpochMillis == null

    val licenseManagementTypes = buildList {
        if (showActivatePaidOption) add(QrRequestType.ACTIVATE_LICENSE)
        add(QrRequestType.RENEW_LICENSE)
        add(QrRequestType.SYNC_LICENSE_STATUS)
        add(QrRequestType.RECOVER_LICENSE)
    }

    T04AdaptiveContainer(
        modifier = modifier.testTag("device_activation_screen"),
        supportingPane = {
            T04BrandHeader(
                title = "Pengelolaan Lisensi & Perangkat",
                subtitle = "Kelola masa berlaku lisensi dan perangkat yang digunakan untuk menjalankan POS Parfum."
            )
            if (state.returnScreenFromActivation == null && state.licenseState == null) {
                T04StepIndicator(currentStep = 3)
            }
            StoreAndDeviceStatusCard(
                state = state,
                qrSnapshot = qrSnapshot
            )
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

        // A. Informasi Lisensi
        if (summary != null) {
            val isDemo = summary.status == SubscriptionStatus.DEMO || summary.isDemoActive
            val periodStart = summary.paidPeriodStartedAtEpochMillis ?: licenseState?.demoStartedAtEpochMillis
            val periodEnd = summary.paidPeriodExpiresAtEpochMillis ?: summary.demoExpiresAtEpochMillis

            T04SectionCard(
                title = "Informasi Lisensi",
                modifier = Modifier.testTag("license_info_section")
            ) {
                T04InfoRow(
                    label = "Status Lisensi",
                    value = subscriptionStatusLabel(summary.status, summary.isNotYetActive)
                )
                T04InfoRow(
                    label = "Jenis Lisensi",
                    value = "Paket ${summary.planCode.name}"
                )
                T04InfoRow(
                    label = "Tanggal Mulai",
                    value = formatDateTimeId(periodStart)
                )
                T04InfoRow(
                    label = "Tanggal Berakhir",
                    value = formatDateTimeId(periodEnd)
                )
                if (summary.remainingDays != null) {
                    T04InfoRow(
                        label = "Sisa Masa Berlaku",
                        value = "${summary.remainingDays} hari"
                    )
                }

                if (isDemo) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("management_demo_notice_card"),
                        shape = MaterialTheme.shapes.medium,
                        color = posInfoSoftContainerColor(),
                        border = BorderStroke(1.dp, posInfoBorderColor())
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Anda sedang menggunakan Demo Gratis 14 Hari.",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Aktifkan lisensi berbayar agar toko dapat terus menggunakan POS Parfum setelah masa demo berakhir.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            T04PrimaryButton(
                                text = "Berlangganan Sekarang",
                                onClick = onSubscribeFromDemo,
                                isLoading = state.isSubmitting,
                                icon = Icons.Rounded.CheckCircle,
                                testTag = "management_subscribe_now_button"
                            )
                        }
                    }
                }
            }
        }

        // B. Pengelolaan Lisensi & C. Pengelolaan Perangkat
        T04SectionCard(title = "Pilih Tindakan QR Lisensi & Perangkat") {
            Text(
                text = "Pilih jenis permintaan sesuai kebutuhan toko atau perangkat. Setiap QR berlaku maksimal 10 menit.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("license_management_section"),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Pengelolaan Lisensi",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                ManagementRequestChipGroup(
                    types = licenseManagementTypes,
                    selectedType = state.selectedQrRequestType,
                    onSelectType = onSelectRequestType
                )
                Text(
                    text = managementTypeDescription(state.selectedQrRequestType),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("management_selected_action_hint")
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("device_management_section"),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Pengelolaan Perangkat",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                ManagementRequestChipGroup(
                    types = listOf(QrRequestType.TRANSFER_DEVICE),
                    selectedType = state.selectedQrRequestType,
                    onSelectType = onSelectRequestType
                )
                Text(
                    text = "Gunakan fitur ini jika Anda ingin memindahkan lisensi ke perangkat lain sesuai ketentuan aktivasi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            T04PrimaryButton(
                text = if (pending == null) "Buat Permintaan QR" else "Buat Permintaan Baru",
                onClick = onGenerateQrRequest,
                enabled = canCreateNewRequest,
                isLoading = state.isSubmitting,
                icon = Icons.Rounded.Refresh,
                testTag = "generate_qr_request_button"
            )

            if (!canCreateNewRequest) {
                Text(
                    text = "Permintaan QR saat ini masih aktif. Pindai QR di bawah atau tunggu masa berlaku selesai sebelum membuat permintaan baru.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("active_qr_reuse_hint")
                )
            }

            QrRequestResultBlock(
                state = state,
                qrSnapshot = qrSnapshot,
                onRetryOrRenewQr = onGenerateQrRequest,
                showFourStepGuide = false
            )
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

        if (onBack != null) {
            T04SecondaryButton(
                text = "Kembali",
                onClick = onBack,
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                testTag = "activation_back_button"
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManagementRequestChipGroup(
    types: List<QrRequestType>,
    selectedType: QrRequestType,
    onSelectType: (QrRequestType) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        types.forEach { type ->
            val selected = selectedType == type
            FilterChip(
                selected = selected,
                onClick = { onSelectType(type) },
                label = { Text(qrRequestTypeLabel(type)) },
                colors = posFilterChipColors(),
                border = posFilterChipBorder(selected = selected),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("qr_type_chip_${type.name.lowercase()}")
            )
        }
    }
}

private fun managementTypeDescription(type: QrRequestType): String = when (type) {
    QrRequestType.ACTIVATE_LICENSE ->
        "Aktifkan lisensi berbayar untuk beralih dari masa demo atau mengaktifkan paket toko."
    QrRequestType.RENEW_LICENSE ->
        "Ajukan perpanjangan masa berlaku lisensi berbayar melalui aplikasi Administrator."
    QrRequestType.SYNC_LICENSE_STATUS ->
        "Periksa dan sinkronkan ulang status lisensi serta masa berlaku pada perangkat ini."
    QrRequestType.RECOVER_LICENSE ->
        "Pulihkan status lisensi toko setelah instal ulang atau pemulihan cadangan data."
    QrRequestType.TRANSFER_DEVICE ->
        "Gunakan fitur ini jika Anda ingin memindahkan lisensi ke perangkat lain sesuai ketentuan aktivasi."
    else ->
        "Pilih tindakan lisensi yang sesuai dengan kebutuhan toko Anda."
}
