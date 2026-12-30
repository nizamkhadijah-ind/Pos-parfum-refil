package com.sumberbarokah.posparfumrefill.presentation.t04

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.R
import com.sumberbarokah.posparfumrefill.domain.license.QrRequestType
import com.sumberbarokah.posparfumrefill.platform.qr.QrCodeEncodeResult
import com.sumberbarokah.posparfumrefill.platform.qr.QrCodeEncoder
import com.sumberbarokah.posparfumrefill.platform.qr.SimulatedQrLicenseOption
import com.sumberbarokah.posparfumrefill.presentation.theme.PosError
import com.sumberbarokah.posparfumrefill.presentation.theme.posErrorInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipBorder
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posOutlinedTextFieldColors
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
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
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    val tenant = state.tenant
    val pending = state.pendingQr
    var copiedPayload by remember(pending?.wirePayload) { mutableStateOf(false) }

    var nowTick by remember(pending?.expiresAtEpochMillis) {
        mutableLongStateOf(System.currentTimeMillis())
    }
    LaunchedEffect(pending?.expiresAtEpochMillis) {
        val expiresAt = pending?.expiresAtEpochMillis ?: return@LaunchedEffect
        while (System.currentTimeMillis() <= expiresAt) {
            nowTick = System.currentTimeMillis()
            delay(1_000L)
        }
        nowTick = System.currentTimeMillis()
    }

    val requestTypes = listOf(
        QrRequestType.ACTIVATE_TRIAL,
        QrRequestType.ACTIVATE_LICENSE,
        QrRequestType.RENEW_LICENSE,
        QrRequestType.TRANSFER_DEVICE,
        QrRequestType.SYNC_LICENSE_STATUS,
        QrRequestType.RECOVER_LICENSE
    )

    val deviceSeverity = when (state.deviceActivationState) {
        DeviceActivationState.ACTIVE_MATCHED -> MessageSeverity.SUCCESS
        DeviceActivationState.DEVICE_MISMATCH,
        DeviceActivationState.MULTIPLE_ACTIVE_CONFLICT,
        DeviceActivationState.REVOKED_OR_REPLACED -> MessageSeverity.ERROR
        DeviceActivationState.UNACTIVATED -> MessageSeverity.WARNING
    }

    val deviceLabel = when (state.deviceActivationState) {
        DeviceActivationState.ACTIVE_MATCHED -> "Perangkat Aktif"
        DeviceActivationState.DEVICE_MISMATCH -> "Perangkat Tidak Cocok"
        DeviceActivationState.MULTIPLE_ACTIVE_CONFLICT -> "Konflik Binding Perangkat"
        DeviceActivationState.REVOKED_OR_REPLACED -> "Perangkat Dicabut/Diganti"
        DeviceActivationState.UNACTIVATED -> "Belum Diaktifkan"
    }

    T04AdaptiveContainer(
        modifier = modifier.testTag("device_activation_screen"),
        supportingPane = {
            T04BrandHeader(
                title = stringResource(R.string.t04_activation_title),
                subtitle = stringResource(R.string.t04_activation_subtitle)
            )
            if (state.returnScreenFromActivation == null) {
                T04StepIndicator(currentStep = 3)
            }
            if (tenant != null) {
                T04SectionCard(title = "Status Toko & Perangkat") {
                    T04StatusChip(text = deviceLabel, severity = deviceSeverity)
                    if (!state.deviceStatusMessage.isNullOrBlank()) {
                        Text(
                            text = state.deviceStatusMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    T04InfoRow(label = "Nama Toko", value = tenant.storeName)
                    T04InfoRow(label = "Kode Toko", value = tenant.tenantCode)
                    T04InfoRow(label = "Tenant ID (Permanen)", value = tenant.id.value)
                    T04InfoRow(label = "Device ID Lokal", value = state.currentDeviceId?.value ?: "-")
                    T04InfoRow(label = "Product ID", value = state.productId.ifBlank { "-" })
                    if (state.licenseSummary != null) {
                        T04InfoRow(
                            label = "Status Lisensi Tersimpan",
                            value = "${subscriptionStatusLabel(state.licenseSummary.status, state.licenseSummary.isNotYetActive)} • Paket ${state.licenseSummary.planCode.name}"
                        )
                    }
                }
            }
        }
    ) {
        if (state.banner != null) {
            T04FeedbackBannerView(banner = state.banner, onDismiss = onDismissBanner)
        }

        if (!state.hasTrustedPublicKey) {
            T04FeedbackBannerView(
                banner = FeedbackBanner(
                    message = "Kunci publik verifikasi Platform Administrator belum dikonfigurasi pada build ini. Respons QR tidak dapat diverifikasi dan aktivasi ditolak secara aman (fail-closed).",
                    severity = MessageSeverity.WARNING
                )
            )
        }

        T04SectionCard(title = "1. Buat Permintaan QR (POS → Admin)") {
            Text(
                text = "Pilih jenis permintaan resmi. Challenge acak 32-byte berlaku maksimal 10 menit.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                requestTypes.forEach { type ->
                    val selected = state.selectedQrRequestType == type
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectRequestType(type) },
                        label = { Text(qrRequestTypeLabel(type)) },
                        colors = posFilterChipColors(),
                        border = posFilterChipBorder(selected = selected),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("qr_type_chip_${type.name.lowercase()}")
                    )
                }
            }

            T04PrimaryButton(
                text = if (pending == null) "Buat Permintaan QR" else "Buat Ulang Permintaan QR",
                onClick = onGenerateQrRequest,
                isLoading = state.isSubmitting,
                icon = Icons.Rounded.Refresh,
                testTag = "generate_qr_request_button"
            )

            if (!state.qrGenerationError.isNullOrBlank()) {
                QrErrorNoticeCard(
                    title = "Gagal Membuat Permintaan QR",
                    message = state.qrGenerationError,
                    cardTestTag = "qr_request_error_card",
                    messageTestTag = "qr_request_error_text",
                    retryTestTag = "retry_qr_request_button",
                    isSubmitting = state.isSubmitting,
                    onRetry = onGenerateQrRequest
                )
            }

            if (pending != null) {
                val remaining = pending.expiresAtEpochMillis - nowTick
                val isExpired = remaining <= 0L
                val encodeResult = remember(pending.wirePayload) {
                    QrCodeEncoder.encode(pending.wirePayload)
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("qr_request_result_card"),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = qrRequestTypeLabel(pending.pendingRequest.requestType),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            T04StatusChip(
                                text = if (isExpired) "Kedaluwarsa" else "Aktif • Sisa ${formatRemainingDuration(remaining)}",
                                severity = if (isExpired) MessageSeverity.ERROR else MessageSeverity.INFO,
                                modifier = Modifier.testTag("qr_request_status_chip")
                            )
                        }

                        Text(
                            text = if (isExpired) {
                                "Berlaku hingga: ${formatDateTimeId(pending.expiresAtEpochMillis)} (Kedaluwarsa)"
                            } else {
                                "Berlaku hingga: ${formatDateTimeId(pending.expiresAtEpochMillis)}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isExpired) {
                                posErrorInkColor()
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.testTag("qr_request_expiry_text")
                        )

                        Text(
                            text = if (isExpired) {
                                "QR Request telah kedaluwarsa. Tekan Perbarui QR sebelum memindai di Aplikasi Administrator Platform."
                            } else {
                                "Pindai QR Code ini melalui Aplikasi Administrator Platform untuk memproses aktivasi atau pembaruan lisensi."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("qr_scan_instruction_text")
                        )

                        when (encodeResult) {
                            is QrCodeEncodeResult.Success -> {
                                val qrBitmap = remember(encodeResult.matrix) {
                                    QrCodeEncoder.toImageBitmap(encodeResult.matrix)
                                }
                                BoxWithConstraints(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val qrBoxSize = minOf(maxWidth, 256.dp)
                                    Surface(
                                        modifier = Modifier
                                            .size(qrBoxSize)
                                            .testTag("qr_request_code_container"),
                                        shape = MaterialTheme.shapes.medium,
                                        color = Color.White,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(12.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Image(
                                                bitmap = qrBitmap,
                                                contentDescription = "QR Code permintaan lisensi untuk dipindai Aplikasi Administrator Platform",
                                                contentScale = ContentScale.Fit,
                                                filterQuality = FilterQuality.None,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .aspectRatio(1f)
                                                    .testTag("qr_request_image")
                                            )
                                        }
                                    }
                                }
                            }
                            is QrCodeEncodeResult.Failure -> {
                                QrErrorNoticeCard(
                                    title = "QR Code Gagal Ditampilkan",
                                    message = encodeResult.message,
                                    cardTestTag = "qr_render_error_card",
                                    messageTestTag = "qr_render_error_text",
                                    retryTestTag = "retry_qr_render_button",
                                    isSubmitting = state.isSubmitting,
                                    onRetry = onGenerateQrRequest
                                )
                            }
                        }

                        if (!pending.pairingCode.isNullOrBlank()) {
                            Text(
                                text = "Kode pencocokan perangkat: ${pending.pairingCode}",
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("qr_device_pairing_code")
                            )
                            Text(
                                text = "Cocokkan kode ini dengan kode pada Aplikasi Administrator sebelum perangkat diikat.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        if (isExpired) {
                            T04PrimaryButton(
                                text = "Perbarui QR",
                                onClick = onGenerateQrRequest,
                                isLoading = state.isSubmitting,
                                icon = Icons.Rounded.Refresh,
                                testTag = "renew_qr_request_button"
                            )
                        }

                        if (pending.wirePayload.isNotBlank()) {
                            T04SecondaryButton(
                                text = if (copiedPayload) "Informasi Permintaan Tersalin" else "Salin Informasi Permintaan",
                                onClick = {
                                    clipboard.setText(AnnotatedString(pending.wirePayload))
                                    copiedPayload = true
                                },
                                icon = Icons.Rounded.Share,
                                testTag = "copy_qr_request_button"
                            )
                        }
                    }
                }
            }
        }

        T04SectionCard(title = "2. Verifikasi Balasan QR (Admin → POS)") {
            Text(
                text = "Tempelkan payload POSQR-RES|v1|... atau POSQR-RES|v2|... resmi dari Aplikasi Administrator Platform. Pemindaian kamera QR belum tersedia karena library scanner belum disetujui pada build ini.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = state.qrResponseInput,
                onValueChange = onQrResponseChange,
                label = { Text("Payload QR Balasan Resmi") },
                placeholder = { Text("POSQR-RES|v1|... atau POSQR-RES|v2|...") },
                minLines = 3,
                maxLines = 6,
                shape = MaterialTheme.shapes.small,
                colors = posOutlinedTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("qr_response_input")
            )

            T04PrimaryButton(
                text = "Verifikasi & Terapkan Lisensi",
                onClick = onSubmitQrResponse,
                isLoading = state.isSubmitting,
                enabled = pending != null && state.qrResponseInput.isNotBlank(),
                icon = Icons.Rounded.CheckCircle,
                testTag = "verify_qr_response_button"
            )
        }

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
                text = "Lanjut ke Halaman Masuk",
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

@Composable
private fun QrErrorNoticeCard(
    title: String,
    message: String,
    cardTestTag: String,
    messageTestTag: String,
    retryTestTag: String,
    isSubmitting: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val errorInk = posErrorInkColor()
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag(cardTestTag),
        shape = MaterialTheme.shapes.medium,
        color = PosError.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, PosError.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Warning,
                    contentDescription = title,
                    tint = errorInk,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = errorInk
                )
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag(messageTestTag)
            )
            T04PrimaryButton(
                text = "Coba Lagi",
                onClick = onRetry,
                isLoading = isSubmitting,
                icon = Icons.Rounded.Refresh,
                testTag = retryTestTag
            )
        }
    }
}

