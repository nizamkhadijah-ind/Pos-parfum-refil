package com.sumberbarokah.posparfumrefill.presentation.t04

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.sumberbarokah.posparfumrefill.R
import com.sumberbarokah.posparfumrefill.domain.license.QrRequestType
import com.sumberbarokah.posparfumrefill.platform.qr.QrCameraScannerDialog
import com.sumberbarokah.posparfumrefill.platform.qr.QrCodeDecoder
import com.sumberbarokah.posparfumrefill.platform.qr.QrCodeEncodeResult
import com.sumberbarokah.posparfumrefill.platform.qr.QrCodeEncoder
import com.sumberbarokah.posparfumrefill.platform.qr.QrDecodeResult
import com.sumberbarokah.posparfumrefill.platform.qr.SimulatedQrLicenseOption
import com.sumberbarokah.posparfumrefill.presentation.theme.PosError
import com.sumberbarokah.posparfumrefill.presentation.theme.PosSuccess
import com.sumberbarokah.posparfumrefill.presentation.theme.PosWarning
import com.sumberbarokah.posparfumrefill.presentation.theme.posBrandAccentColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posErrorInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipBorder
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posInfoBorderColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posInfoSoftContainerColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posOutlinedTextFieldColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posSuccessInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posWarningInkColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    modifier: Modifier = Modifier,
    onQrResponseScanned: (String) -> Unit = {},
    onQrScanFailed: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val coroutineScope = rememberCoroutineScope()
    val tenant = state.tenant
    val pending = state.pendingQr

    var copiedPayload by remember(pending?.wirePayload) { mutableStateOf(false) }
    var showWirePayloadDetail by remember(pending?.wirePayload) { mutableStateOf(false) }
    var showTechnicalDeviceInfo by remember { mutableStateOf(false) }
    var showCameraScannerDialog by remember { mutableStateOf(false) }
    var isDecodingImage by remember { mutableStateOf(false) }

    var nowTick by remember(pending?.expiresAtEpochMillis, pending?.isUsed) {
        mutableLongStateOf(System.currentTimeMillis())
    }
    LaunchedEffect(pending?.expiresAtEpochMillis, pending?.isUsed) {
        val expiresAt = pending?.expiresAtEpochMillis ?: return@LaunchedEffect
        if (pending.isUsed) return@LaunchedEffect
        while (System.currentTimeMillis() <= expiresAt) {
            nowTick = System.currentTimeMillis()
            delay(1_000L)
        }
        nowTick = System.currentTimeMillis()
    }

    val pickQrImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            isDecodingImage = true
            val decodeResult = withContext(Dispatchers.IO) {
                QrCodeDecoder.decodeUri(context, uri)
            }
            isDecodingImage = false
            when (decodeResult) {
                is QrDecodeResult.Success -> onQrResponseScanned(decodeResult.rawText)
                is QrDecodeResult.Failure -> onQrScanFailed(decodeResult.message)
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showCameraScannerDialog = true
        } else {
            onQrScanFailed(
                "Izin kamera ditolak. Gunakan Pilih Gambar QR atau tempelkan kode balasan secara manual."
            )
        }
    }

    if (showCameraScannerDialog) {
        QrCameraScannerDialog(
            onQrScanned = { scanned ->
                showCameraScannerDialog = false
                onQrResponseScanned(scanned)
            },
            onPickFromGallery = {
                showCameraScannerDialog = false
                pickQrImageLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onDismiss = { showCameraScannerDialog = false }
        )
    }

    val remainingMillis = pending?.let { it.expiresAtEpochMillis - nowTick } ?: 0L
    val isPendingExpired = pending != null && remainingMillis <= 0L
    val isPendingUsed = pending?.isUsed == true

    val qrRequestStatusText = when {
        pending != null && (isPendingUsed || state.isLastQrRequestUsed) -> "Sudah Digunakan"
        pending != null && isPendingExpired -> "Kedaluwarsa"
        pending != null -> "QR Aktif · Sisa ${formatRemainingDuration(remainingMillis)}"
        state.isLastQrRequestUsed -> "Sudah Digunakan"
        else -> "Belum Dibuat"
    }
    val qrRequestStatusSeverity = when {
        pending != null && (isPendingUsed || state.isLastQrRequestUsed) -> MessageSeverity.SUCCESS
        pending != null && isPendingExpired -> MessageSeverity.ERROR
        pending != null -> MessageSeverity.INFO
        state.isLastQrRequestUsed -> MessageSeverity.SUCCESS
        else -> MessageSeverity.WARNING
    }

    val canCreateNewRequest = pending == null ||
        isPendingExpired ||
        isPendingUsed ||
        state.selectedQrRequestType != pending.pendingRequest.requestType

    val storeStatusSeverity = if (state.isStoreActivated) MessageSeverity.SUCCESS else MessageSeverity.WARNING
    val deviceStatusSeverity = when (state.deviceActivationState) {
        DeviceActivationState.ACTIVE_MATCHED -> MessageSeverity.SUCCESS
        DeviceActivationState.DEVICE_MISMATCH,
        DeviceActivationState.MULTIPLE_ACTIVE_CONFLICT,
        DeviceActivationState.REVOKED_OR_REPLACED -> MessageSeverity.ERROR
        DeviceActivationState.UNACTIVATED -> if (pending != null && !isPendingUsed) MessageSeverity.INFO else MessageSeverity.WARNING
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
                T04SectionCard(title = "Status Toko dan Perangkat") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tenant.storeName,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Kode Toko: ${tenant.tenantCode}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                    StatusSummaryRow(
                        label = "Status Toko",
                        statusText = state.storeActivationStatusLabel,
                        severity = storeStatusSeverity,
                        badgeTestTag = "store_activation_status_badge"
                    )
                    StatusSummaryRow(
                        label = "Status Perangkat",
                        statusText = state.deviceRegistrationStatusLabel,
                        severity = deviceStatusSeverity,
                        badgeTestTag = "device_registration_status_badge"
                    )
                    StatusSummaryRow(
                        label = "Status Permintaan QR",
                        statusText = qrRequestStatusText,
                        severity = qrRequestStatusSeverity,
                        badgeTestTag = "qr_request_overview_status_badge"
                    )

                    if (state.licenseSummary != null) {
                        Text(
                            text = "Lisensi: ${subscriptionStatusLabel(state.licenseSummary.status, state.licenseSummary.isNotYetActive)} • Paket ${state.licenseSummary.planCode.name}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (state.deviceActivationState != DeviceActivationState.ACTIVE_MATCHED &&
                        !state.deviceStatusMessage.isNullOrBlank()
                    ) {
                        Text(
                            text = state.deviceStatusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    TextButton(
                        onClick = { showTechnicalDeviceInfo = !showTechnicalDeviceInfo },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("toggle_technical_device_info_button")
                    ) {
                        Text(
                            text = if (showTechnicalDeviceInfo) {
                                "Sembunyikan Info Teknis Perangkat"
                            } else {
                                "Info Teknis Perangkat"
                            },
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Start
                        )
                        Icon(
                            imageVector = if (showTechnicalDeviceInfo) {
                                Icons.Rounded.KeyboardArrowUp
                            } else {
                                Icons.Rounded.KeyboardArrowDown
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    if (showTechnicalDeviceInfo) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                T04InfoRow(label = "ID Toko", value = tenant.id.value)
                                T04InfoRow(label = "ID Perangkat", value = state.currentDeviceId?.value ?: "-")
                                T04InfoRow(label = "ID Produk", value = state.productId.ifBlank { "-" })
                            }
                        }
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
                    message = "Kunci verifikasi Administrator belum tersedia pada build ini. Balasan tidak dapat diverifikasi sampai build resmi digunakan.",
                    severity = MessageSeverity.WARNING
                )
            )
        }

        T04SectionCard(title = "Buat Permintaan Aktivasi") {
            Text(
                text = "Pilih jenis permintaan sesuai kebutuhan toko atau perangkat. Setiap QR berlaku maksimal 10 menit.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            RequestTypeGroup(
                groupTitle = "Aktivasi",
                types = listOf(
                    QrRequestType.ACTIVATE_TRIAL,
                    QrRequestType.ACTIVATE_LICENSE
                ),
                selectedType = state.selectedQrRequestType,
                onSelectType = onSelectRequestType
            )

            RequestTypeGroup(
                groupTitle = "Pengelolaan Lisensi",
                types = listOf(
                    QrRequestType.RENEW_LICENSE,
                    QrRequestType.SYNC_LICENSE_STATUS,
                    QrRequestType.RECOVER_LICENSE
                ),
                selectedType = state.selectedQrRequestType,
                onSelectType = onSelectRequestType
            )

            RequestTypeGroup(
                groupTitle = "Pengelolaan Perangkat",
                types = listOf(QrRequestType.TRANSFER_DEVICE),
                selectedType = state.selectedQrRequestType,
                onSelectType = onSelectRequestType
            )

            T04PrimaryButton(
                text = if (pending == null) "Buat Permintaan Aktivasi" else "Buat Permintaan Baru",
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

            if (!state.qrGenerationError.isNullOrBlank()) {
                QrErrorNoticeCard(
                    title = "Gagal Membuat Permintaan Aktivasi",
                    message = state.qrGenerationError,
                    cardTestTag = "qr_request_error_card",
                    messageTestTag = "qr_request_error_text",
                    retryTestTag = "retry_qr_request_button",
                    isSubmitting = state.isSubmitting,
                    onRetry = onGenerateQrRequest
                )
            }

            if (pending != null) {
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
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Permintaan Aktivasi",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("qr_request_result_title")
                                )
                                Text(
                                    text = qrRequestTypeLabel(pending.pendingRequest.requestType),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            T04StatusChip(
                                text = qrRequestStatusText,
                                severity = qrRequestStatusSeverity,
                                modifier = Modifier.testTag("qr_request_status_chip")
                            )
                        }

                        Text(
                            text = if (isPendingExpired) {
                                "Berlaku hingga: ${formatDateTimeId(pending.expiresAtEpochMillis)} (Kedaluwarsa)"
                            } else {
                                "Berlaku hingga: ${formatDateTimeId(pending.expiresAtEpochMillis)}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isPendingExpired) {
                                posErrorInkColor()
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.testTag("qr_request_expiry_text")
                        )

                        Text(
                            text = when {
                                isPendingUsed -> "Permintaan QR ini sudah digunakan. Buat permintaan baru jika perlu melakukan proses lagi."
                                isPendingExpired -> "Permintaan QR telah kedaluwarsa. Tekan Perbarui QR sebelum memindai di aplikasi Administrator."
                                else -> "Pindai kode QR ini menggunakan aplikasi Administrator untuk memproses permintaan aktivasi."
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
                                    val qrBoxSize = minOf(maxWidth, 248.dp)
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
                                                contentDescription = "Kode QR permintaan aktivasi untuk dipindai aplikasi Administrator",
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
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Kode Verifikasi Perangkat",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = pending.pairingCode,
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("qr_device_pairing_code")
                                    )
                                    Text(
                                        text = "Cocokkan kode ini pada Aplikasi Administrator sebelum perangkat diikat.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }

                        if (isPendingExpired || isPendingUsed) {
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
                                text = if (copiedPayload) "Kode Permintaan Tersalin" else "Salin Kode Permintaan",
                                onClick = {
                                    clipboard.setText(AnnotatedString(pending.wirePayload))
                                    copiedPayload = true
                                },
                                icon = Icons.Rounded.Share,
                                testTag = "copy_qr_request_button"
                            )

                            TextButton(
                                onClick = { showWirePayloadDetail = !showWirePayloadDetail },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("toggle_qr_code_detail_button")
                            ) {
                                Text(
                                    text = if (showWirePayloadDetail) {
                                        "Sembunyikan Detail Kode"
                                    } else {
                                        "Lihat Detail Kode"
                                    }
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = if (showWirePayloadDetail) {
                                        Icons.Rounded.KeyboardArrowUp
                                    } else {
                                        Icons.Rounded.KeyboardArrowDown
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            if (showWirePayloadDetail) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    SelectionContainer {
                                        Text(
                                            text = pending.wirePayload,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontFamily = FontFamily.Monospace
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(10.dp)
                                                .testTag("qr_request_detail_code_text")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        T04SectionCard(title = "Verifikasi Balasan Administrator") {
            Text(
                text = "Setelah permintaan disetujui administrator, pindai QR balasan atau tempelkan kode balasan yang diterima.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("verify_admin_instruction_text")
            )

            val activeVerificationStatus = state.qrVerificationStatus ?: when {
                pending != null && isPendingExpired -> QrVerificationStatusUi(
                    state = QrVerificationResultState.EXPIRED,
                    title = "Kedaluwarsa",
                    detail = "Permintaan QR telah kedaluwarsa. Perbarui QR sebelum memproses balasan baru."
                )
                pending != null -> QrVerificationStatusUi(
                    state = QrVerificationResultState.WAITING,
                    title = "Menunggu Balasan",
                    detail = "Pindai QR balasan dari aplikasi Administrator atau tempelkan kode balasan di bawah."
                )
                else -> QrVerificationStatusUi(
                    state = QrVerificationResultState.WAITING,
                    title = "Menunggu Permintaan",
                    detail = "Buat permintaan aktivasi terlebih dahulu sebelum memverifikasi balasan."
                )
            }

            VerificationStatusCard(status = activeVerificationStatus)

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val useVerticalButtons = maxWidth < 360.dp
                if (useVerticalButtons) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ScanResponseActionButton(
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    showCameraScannerDialog = true
                                } else {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            enabled = !state.isSubmitting && !isDecodingImage,
                            modifier = Modifier.fillMaxWidth()
                        )
                        PickQrImageActionButton(
                            onClick = {
                                pickQrImageLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !state.isSubmitting && !isDecodingImage,
                            isDecoding = isDecodingImage,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ScanResponseActionButton(
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    showCameraScannerDialog = true
                                } else {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            enabled = !state.isSubmitting && !isDecodingImage,
                            modifier = Modifier.weight(1f)
                        )
                        PickQrImageActionButton(
                            onClick = {
                                pickQrImageLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !state.isSubmitting && !isDecodingImage,
                            isDecoding = isDecodingImage,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = state.qrResponseInput,
                onValueChange = onQrResponseChange,
                label = { Text("Kode Balasan Administrator") },
                placeholder = { Text("Tempelkan kode balasan yang diterima dari Aplikasi Administrator") },
                minLines = 3,
                maxLines = 5,
                shape = MaterialTheme.shapes.small,
                colors = posOutlinedTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("qr_response_input")
            )

            T04PrimaryButton(
                text = "Verifikasi Balasan",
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
private fun StatusSummaryRow(
    label: String,
    statusText: String,
    severity: MessageSeverity,
    badgeTestTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        T04StatusChip(
            text = statusText,
            severity = severity,
            modifier = Modifier.testTag(badgeTestTag)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RequestTypeGroup(
    groupTitle: String,
    types: List<QrRequestType>,
    selectedType: QrRequestType,
    onSelectType: (QrRequestType) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = groupTitle,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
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
}

@Composable
private fun ScanResponseActionButton(
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag("scan_qr_response_button")
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "Pindai QR Balasan",
            style = MaterialTheme.typography.labelLarge,
            maxLines = 2,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun PickQrImageActionButton(
    onClick: () -> Unit,
    enabled: Boolean,
    isDecoding: Boolean,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag("pick_qr_image_button")
    ) {
        Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = if (isDecoding) "Membaca QR..." else "Pilih Gambar QR",
            style = MaterialTheme.typography.labelLarge,
            maxLines = 2,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun VerificationStatusCard(
    status: QrVerificationStatusUi,
    modifier: Modifier = Modifier
) {
    val successInk = posSuccessInkColor()
    val warningInk = posWarningInkColor()
    val errorInk = posErrorInkColor()
    val infoInk = posBrandAccentColor()

    val (bgColor, borderColor, inkColor, badgeText, icon) = when (status.state) {
        QrVerificationResultState.SUCCESS -> VerificationCardStyle(
            bgColor = PosSuccess.copy(alpha = 0.10f),
            borderColor = PosSuccess.copy(alpha = 0.40f),
            inkColor = successInk,
            badgeText = "Berhasil",
            icon = Icons.Rounded.CheckCircle
        )
        QrVerificationResultState.EXPIRED -> VerificationCardStyle(
            bgColor = PosError.copy(alpha = 0.08f),
            borderColor = PosError.copy(alpha = 0.40f),
            inkColor = errorInk,
            badgeText = "Kedaluwarsa",
            icon = Icons.Rounded.Warning
        )
        QrVerificationResultState.FAILED -> VerificationCardStyle(
            bgColor = PosError.copy(alpha = 0.08f),
            borderColor = PosError.copy(alpha = 0.40f),
            inkColor = errorInk,
            badgeText = "Gagal",
            icon = Icons.Rounded.Warning
        )
        QrVerificationResultState.VERIFYING -> VerificationCardStyle(
            bgColor = posInfoSoftContainerColor(),
            borderColor = posInfoBorderColor(),
            inkColor = infoInk,
            badgeText = "Memeriksa",
            icon = Icons.Rounded.Info
        )
        QrVerificationResultState.WAITING -> VerificationCardStyle(
            bgColor = PosWarning.copy(alpha = 0.08f),
            borderColor = PosWarning.copy(alpha = 0.35f),
            inkColor = warningInk,
            badgeText = "Menunggu",
            icon = Icons.Rounded.Info
        )
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("qr_verification_status_card"),
        shape = MaterialTheme.shapes.medium,
        color = bgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = badgeText,
                    tint = inkColor,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "$badgeText • ${status.title}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = inkColor
                )
            }
            Text(
                text = status.detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private data class VerificationCardStyle(
    val bgColor: Color,
    val borderColor: Color,
    val inkColor: Color,
    val badgeText: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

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
