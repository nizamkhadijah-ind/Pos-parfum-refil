package com.sumberbarokah.posparfumrefill.presentation.t04

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sumberbarokah.posparfumrefill.domain.license.LicensePolicyEvaluator
import com.sumberbarokah.posparfumrefill.domain.license.PendingQrRequest
import com.sumberbarokah.posparfumrefill.domain.license.QrPayloadSerializer
import com.sumberbarokah.posparfumrefill.domain.license.QrRequestType
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.tenant.DeviceBindingStatus
import com.sumberbarokah.posparfumrefill.domain.tenant.RegisterTenantInput
import com.sumberbarokah.posparfumrefill.domain.tenant.UpdateStoreProfileInput
import com.sumberbarokah.posparfumrefill.platform.qr.SimulatedQrLicenseOption
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * ViewModel MVVM/UDF untuk seluruh alur T04:
 * - Pemeriksaan database terenkripsi & status instalasi lokal
 * - Onboarding tenant baru (Tenant ID immutable, store_profile 1:1)
 * - Setup akun OWNER & bootstrap PIN ter-hash (PBKDF2)
 * - Permintaan & verifikasi QR lisensi resmi (fail-closed)
 * - Login pengguna terdaftar + lockout progresif + deteksi clock rollback
 * - Tampilan status lisensi, demo 14 hari, grace 30 hari, Recovery Mode, dan entitlement
 */
class T04ViewModel(
    private val dependenciesLoader: () -> DomainResult<T04Dependencies>,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val onClose: (() -> Unit)? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(T04UiState(currentScreen = T04Screen.LOADING))
    val uiState: StateFlow<T04UiState> = _uiState.asStateFlow()

    @Volatile
    private var deps: T04Dependencies? = null

    init {
        initialize()
    }

    fun initialize() {
        _uiState.update {
            it.copy(
                currentScreen = T04Screen.LOADING,
                databaseErrorMessage = null,
                banner = null,
                isSubmitting = false
            )
        }
        viewModelScope.launch {
            val loaded = withContext(ioDispatcher) { dependenciesLoader() }
            when (loaded) {
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            currentScreen = T04Screen.DATABASE_ERROR,
                            databaseErrorMessage = loaded.safeMessage,
                            isSubmitting = false
                        )
                    }
                }
                is DomainResult.Success -> {
                    deps = loaded.data
                    refreshLocalState(preserveSession = false)
                }
            }
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(banner = null) }
    }

    // --- Onboarding Form ---

    fun updateOnboardingStoreName(value: String) = _uiState.update {
        it.copy(
            onboardingForm = it.onboardingForm.copy(
                storeName = value,
                fieldErrors = it.onboardingForm.fieldErrors - "store_name"
            )
        )
    }

    fun updateOnboardingOwnerName(value: String) = _uiState.update {
        it.copy(
            onboardingForm = it.onboardingForm.copy(
                ownerName = value,
                fieldErrors = it.onboardingForm.fieldErrors - "owner_name"
            )
        )
    }

    fun updateOnboardingWhatsapp(value: String) = _uiState.update {
        it.copy(
            onboardingForm = it.onboardingForm.copy(
                whatsapp = value,
                fieldErrors = it.onboardingForm.fieldErrors - "whatsapp"
            )
        )
    }

    fun updateOnboardingStoreAddress(value: String) = _uiState.update {
        it.copy(onboardingForm = it.onboardingForm.copy(storeAddress = value))
    }

    fun updateOnboardingStorePhone(value: String) = _uiState.update {
        it.copy(onboardingForm = it.onboardingForm.copy(storePhone = value))
    }

    fun updateOnboardingStoreWhatsapp(value: String) = _uiState.update {
        it.copy(onboardingForm = it.onboardingForm.copy(storeWhatsapp = value))
    }

    fun updateOnboardingReceiptStoreName(value: String) = _uiState.update {
        it.copy(onboardingForm = it.onboardingForm.copy(receiptStoreName = value))
    }

    fun submitOnboarding() {
        val currentDeps = deps ?: return
        if (_uiState.value.isSubmitting) return

        val form = _uiState.value.onboardingForm
        _uiState.update { it.copy(isSubmitting = true, banner = null) }

        viewModelScope.launch {
            val existingTenantRes = withContext(ioDispatcher) {
                currentDeps.installationStore.getInstalledTenantId()
            }
            if (existingTenantRes is DomainResult.Success && existingTenantRes.data != null) {
                refreshLocalState(
                    preserveSession = false,
                    bannerAfter = FeedbackBanner(
                        message = "Toko terdaftar. Lanjutkan buat akun & PIN pemilik.",
                        severity = MessageSeverity.SUCCESS
                    )
                )
                return@launch
            }

            val result = withContext(ioDispatcher) {
                currentDeps.registerTenantUseCase.execute(
                    RegisterTenantInput(
                        storeName = form.storeName,
                        ownerName = form.ownerName,
                        whatsapp = form.whatsapp,
                        storeAddress = form.storeAddress,
                        storePhone = form.storePhone,
                        storeWhatsapp = form.storeWhatsapp,
                        receiptStoreName = form.receiptStoreName
                    )
                )
            }

            when (result) {
                is DomainResult.Failure -> {
                    val mappedErrors = mapFieldErrors(result.fieldErrors)
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            onboardingForm = it.onboardingForm.copy(fieldErrors = mappedErrors),
                            banner = FeedbackBanner(
                                message = result.safeMessage,
                                severity = MessageSeverity.ERROR,
                                errorCode = result.code
                            )
                        )
                    }
                }
                is DomainResult.Success -> {
                    val onboarded = result.data
                    val now = currentDeps.clockProvider()
                    val savePointer = withContext(ioDispatcher) {
                        currentDeps.installationStore.saveActiveTenantId(onboarded.tenant.id, now)
                    }
                    if (savePointer is DomainResult.Failure) {
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                banner = FeedbackBanner(
                                    message = savePointer.safeMessage,
                                    severity = MessageSeverity.WARNING,
                                    errorCode = savePointer.code
                                )
                            )
                        }
                        return@launch
                    }

                    refreshLocalState(
                        preserveSession = false,
                        bannerAfter = FeedbackBanner(
                            message = "Toko terdaftar. Lanjutkan buat akun & PIN pemilik.",
                            severity = MessageSeverity.SUCCESS
                        )
                    )
                }
            }
        }
    }

    // --- OWNER Account & PIN Bootstrap ---

    fun updateOwnerDisplayName(value: String) = _uiState.update {
        it.copy(
            ownerSetupForm = it.ownerSetupForm.copy(
                displayName = value,
                fieldErrors = it.ownerSetupForm.fieldErrors - "owner_display_name"
            )
        )
    }

    fun updateOwnerPin(value: String) {
        val digitsOnly = value.filter { it.isDigit() }
        _uiState.update {
            it.copy(
                ownerSetupForm = it.ownerSetupForm.copy(
                    pin = digitsOnly,
                    fieldErrors = it.ownerSetupForm.fieldErrors - "pin"
                )
            )
        }
    }

    fun updateOwnerConfirmPin(value: String) {
        val digitsOnly = value.filter { it.isDigit() }
        _uiState.update {
            it.copy(
                ownerSetupForm = it.ownerSetupForm.copy(
                    confirmPin = digitsOnly,
                    fieldErrors = it.ownerSetupForm.fieldErrors - "confirm_pin"
                )
            )
        }
    }

    fun submitOwnerSetup() {
        val currentDeps = deps ?: return
        val tenant = _uiState.value.tenant ?: return
        if (_uiState.value.isSubmitting) return

        val form = _uiState.value.ownerSetupForm
        val localErrors = linkedMapOf<String, String>()
        if (form.displayName.trim().isEmpty()) {
            localErrors["owner_display_name"] = "Nama pemilik wajib diisi."
        }
        if (form.pin.length < MIN_PIN_LENGTH) {
            localErrors["pin"] = "PIN minimal $MIN_PIN_LENGTH digit angka."
        } else if (form.pin.any { !it.isDigit() }) {
            localErrors["pin"] = "PIN hanya boleh berisi angka."
        }
        if (form.confirmPin.isEmpty() && form.pin.isNotEmpty()) {
            localErrors["confirm_pin"] = "Ulangi PIN pemilik untuk konfirmasi."
        } else if (form.confirmPin != form.pin) {
            localErrors["confirm_pin"] = "Konfirmasi PIN tidak sama dengan PIN."
        }

        if (localErrors.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    ownerSetupForm = it.ownerSetupForm.copy(fieldErrors = localErrors),
                    banner = FeedbackBanner(
                        message = "Periksa kembali data akun dan PIN pemilik.",
                        severity = MessageSeverity.ERROR,
                        errorCode = ErrorCode.VALIDATION_ERROR
                    )
                )
            }
            return
        }

        _uiState.update { it.copy(isSubmitting = true, banner = null) }

        val pinChars = form.pin.toCharArray()
        viewModelScope.launch {
            try {
                val result = withContext(ioDispatcher) {
                    val ownerAccountResult = currentDeps.authRepository.createInitialOwnerAccountAtomic(
                        tenantId = tenant.id,
                        displayName = form.displayName
                    )
                    if (ownerAccountResult is DomainResult.Failure) return@withContext ownerAccountResult
                    val ownerUser = (ownerAccountResult as DomainResult.Success).data

                    val proof = currentDeps.bootstrapAuthorizer.issueProof(
                        tenantId = tenant.id,
                        ownerUserId = ownerUser.id,
                        expiresAtEpochMillis = currentDeps.clockProvider() + BOOTSTRAP_PROOF_TTL_MILLIS
                    )
                    currentDeps.authRepository.bootstrapOwnerCredential(proof, pinChars)
                }

                when (result) {
                    is DomainResult.Failure -> {
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                ownerSetupForm = it.ownerSetupForm.copy(
                                    pin = "",
                                    confirmPin = "",
                                    fieldErrors = mapFieldErrors(result.fieldErrors)
                                ),
                                banner = FeedbackBanner(
                                    message = result.safeMessage,
                                    severity = MessageSeverity.ERROR,
                                    errorCode = result.code
                                )
                            )
                        }
                    }
                    is DomainResult.Success -> {
                        _uiState.update {
                            it.copy(ownerSetupForm = OwnerSetupFormState())
                        }
                        refreshLocalState(
                            preserveSession = false,
                            bannerAfter = FeedbackBanner(
                                message = "Akun dan PIN pemilik tersimpan aman. Lanjutkan aktivasi perangkat melalui QR resmi.",
                                severity = MessageSeverity.SUCCESS
                            )
                        )
                    }
                }
            } finally {
                pinChars.fill('\u0000')
            }
        }
    }

    // --- QR Activation & Revalidation ---

    fun startDemoTrialOnboarding() {
        val current = _uiState.value
        if (current.hasUsedDemo) {
            _uiState.update {
                it.copy(
                    banner = FeedbackBanner(
                        message = "Masa percobaan demo 14 hari sudah pernah digunakan untuk toko ini.",
                        severity = MessageSeverity.ERROR,
                        errorCode = ErrorCode.PERMISSION_DENIED
                    )
                )
            }
            return
        }
        val currentDeps = deps
        val clockNow = currentDeps?.clockProvider?.invoke() ?: current.currentTimeEpochMillis
        val existingPending = current.pendingQr
        val hasValidDemoQr = existingPending != null &&
            !existingPending.isUsed &&
            clockNow < existingPending.expiresAtEpochMillis &&
            existingPending.pendingRequest.requestType == QrRequestType.ACTIVATE_TRIAL

        _uiState.update {
            it.copy(
                onboardingActivationStep = OnboardingActivationStep.DEMO_QR,
                selectedQrRequestType = QrRequestType.ACTIVATE_TRIAL,
                qrGenerationError = null,
                banner = null
            )
        }
        if (!hasValidDemoQr && currentDeps != null) {
            generateQrRequest()
        }
    }

    fun startPaidLicenseOnboarding() {
        val current = _uiState.value
        val currentDeps = deps
        val clockNow = currentDeps?.clockProvider?.invoke() ?: current.currentTimeEpochMillis
        val existingPending = current.pendingQr
        val hasValidPaidQr = existingPending != null &&
            !existingPending.isUsed &&
            clockNow < existingPending.expiresAtEpochMillis &&
            existingPending.pendingRequest.requestType == QrRequestType.ACTIVATE_LICENSE

        _uiState.update {
            it.copy(
                onboardingActivationStep = OnboardingActivationStep.PAID_QR,
                selectedQrRequestType = QrRequestType.ACTIVATE_LICENSE,
                qrGenerationError = null,
                banner = null
            )
        }
        if (!hasValidPaidQr && currentDeps != null) {
            generateQrRequest()
        }
    }

    fun backToOnboardingActivationChoice() {
        _uiState.update {
            it.copy(
                onboardingActivationStep = OnboardingActivationStep.CHOICE,
                qrGenerationError = null,
                banner = null
            )
        }
    }

    fun startPaidSubscriptionFromManagement() {
        val current = _uiState.value
        val currentDeps = deps
        val clockNow = currentDeps?.clockProvider?.invoke() ?: current.currentTimeEpochMillis
        val existingPending = current.pendingQr
        val hasValidPaidQr = existingPending != null &&
            !existingPending.isUsed &&
            clockNow < existingPending.expiresAtEpochMillis &&
            existingPending.pendingRequest.requestType == QrRequestType.ACTIVATE_LICENSE

        _uiState.update {
            it.copy(
                selectedQrRequestType = QrRequestType.ACTIVATE_LICENSE,
                qrGenerationError = null,
                banner = null
            )
        }
        if (!hasValidPaidQr && currentDeps != null) {
            generateQrRequest()
        }
    }

    fun continueToLoginAfterDemo() {
        if (!_uiState.value.canNavigateToLogin) {
            _uiState.update {
                it.copy(
                    currentScreen = T04Screen.DEVICE_ACTIVATION,
                    demoSuccessUi = null,
                    banner = FeedbackBanner(
                        message = "Perangkat dan lisensi belum terverifikasi. Selesaikan aktivasi QR terlebih dahulu.",
                        severity = MessageSeverity.WARNING,
                        errorCode = ErrorCode.QR_BINDING_MISMATCH
                    )
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                currentScreen = T04Screen.LOGIN,
                demoSuccessUi = null,
                returnScreenFromActivation = null,
                banner = null
            )
        }
    }

    fun selectQrRequestType(type: QrRequestType) {
        if (type == QrRequestType.ACTIVATE_TRIAL && _uiState.value.hasUsedDemo) {
            _uiState.update {
                it.copy(
                    banner = FeedbackBanner(
                        message = "Masa percobaan demo 14 hari sudah pernah digunakan untuk toko ini.",
                        severity = MessageSeverity.ERROR,
                        errorCode = ErrorCode.PERMISSION_DENIED
                    )
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                selectedQrRequestType = type,
                qrGenerationError = null,
                banner = null
            )
        }
    }

    fun updateQrResponseInput(value: String) {
        _uiState.update {
            it.copy(
                qrResponseInput = value,
                qrVerificationStatus = if (value.isNotBlank() && it.qrVerificationStatus?.state == QrVerificationResultState.FAILED) {
                    QrVerificationStatusUi(
                        state = QrVerificationResultState.WAITING,
                        title = "Menunggu kode balasan.",
                        detail = "Tekan Verifikasi Aktivasi untuk memproses kode yang dimasukkan."
                    )
                } else {
                    it.qrVerificationStatus
                }
            )
        }
    }

    fun onQrResponseScanned(scannedCode: String) {
        val trimmed = scannedCode.trim()
        if (trimmed.isEmpty()) {
            onQrScanFailed("Kode QR kosong dan tidak dapat diproses.")
            return
        }
        _uiState.update {
            it.copy(
                qrResponseInput = trimmed,
                banner = null,
                qrVerificationStatus = QrVerificationStatusUi(
                    state = QrVerificationResultState.WAITING,
                    title = "Menunggu kode balasan.",
                    detail = "Kode balasan berhasil dipindai. Tekan Verifikasi Aktivasi untuk menerapkan."
                )
            )
        }
    }

    fun onQrScanFailed(message: String) {
        _uiState.update {
            it.copy(
                qrVerificationStatus = QrVerificationStatusUi(
                    state = QrVerificationResultState.FAILED,
                    title = "Pemindaian Gagal",
                    detail = message
                ),
                banner = FeedbackBanner(
                    message = message,
                    severity = MessageSeverity.WARNING
                )
            )
        }
    }

    fun generateQrRequest() {
        val currentDeps = deps ?: return
        if (_uiState.value.isSubmitting) return
        val tenant = _uiState.value.tenant
        if (tenant == null) {
            val message = "Data toko belum tersedia untuk membuat permintaan aktivasi."
            _uiState.update {
                it.copy(
                    qrGenerationError = message,
                    banner = FeedbackBanner(
                        message = message,
                        severity = MessageSeverity.ERROR,
                        errorCode = ErrorCode.VALIDATION_ERROR
                    )
                )
            }
            return
        }

        val requestType = _uiState.value.selectedQrRequestType
        if (requestType == QrRequestType.ACTIVATE_TRIAL && _uiState.value.hasUsedDemo) {
            val message = "Masa percobaan demo 14 hari sudah pernah digunakan untuk toko ini."
            _uiState.update {
                it.copy(
                    qrGenerationError = message,
                    banner = FeedbackBanner(
                        message = message,
                        severity = MessageSeverity.ERROR,
                        errorCode = ErrorCode.PERMISSION_DENIED
                    )
                )
            }
            return
        }

        val existingPending = _uiState.value.pendingQr
        val currentClock = currentDeps.clockProvider()
        if (existingPending != null &&
            !existingPending.isUsed &&
            currentClock < existingPending.expiresAtEpochMillis &&
            existingPending.pendingRequest.requestType == requestType
        ) {
            _uiState.update {
                it.copy(
                    banner = FeedbackBanner(
                        message = "Permintaan QR masih aktif dan berlaku. Gunakan QR tersebut hingga masa berlakunya berakhir.",
                        severity = MessageSeverity.INFO
                    )
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                isSubmitting = true,
                qrGenerationError = null,
                banner = null
            )
        }

        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                currentDeps.createQrLicenseRequestUseCase.execute(
                    tenantId = tenant.id,
                    requestType = requestType
                )
            }

            when (result) {
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            qrGenerationError = result.safeMessage,
                            banner = FeedbackBanner(
                                message = result.safeMessage,
                                severity = MessageSeverity.ERROR,
                                errorCode = result.code
                            )
                        )
                    }
                }
                is DomainResult.Success -> {
                    val req = result.data
                    val wire = runCatching { QrPayloadSerializer.encodeRequestForPos(req) }.getOrNull()
                    if (wire.isNullOrBlank()) {
                        val message = "Kode permintaan QR gagal disusun. Silakan coba lagi."
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                qrGenerationError = message,
                                banner = FeedbackBanner(
                                    message = message,
                                    severity = MessageSeverity.ERROR,
                                    errorCode = ErrorCode.VALIDATION_ERROR
                                )
                            )
                        }
                        return@launch
                    }
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            isLastQrRequestUsed = false,
                            qrGenerationError = null,
                            pendingQr = PendingQrUiState(
                                pendingRequest = PendingQrRequest.fromRequest(req),
                                wirePayload = wire,
                                issuedAtEpochMillis = req.issuedAtEpochMillis,
                                expiresAtEpochMillis = req.expiresAtEpochMillis,
                                currentSequence = req.currentSequence,
                                pairingCode = req.pairingCode,
                                isUsed = false
                            ),
                            qrVerificationStatus = QrVerificationStatusUi(
                                state = QrVerificationResultState.WAITING,
                                title = "Menunggu kode balasan.",
                                detail = "Pindai QR di atas di aplikasi Administrator, lalu masukkan balasan di sini."
                            ),
                            banner = FeedbackBanner(
                                message = "Permintaan aktivasi berhasil dibuat dan berlaku 10 menit.",
                                severity = MessageSeverity.SUCCESS
                            )
                        )
                    }
                }
            }
        }
    }

    fun submitQrResponse() {
        val currentDeps = deps ?: return
        if (_uiState.value.isSubmitting) return

        val pending = _uiState.value.pendingQr?.pendingRequest
        if (pending == null) {
            val message = "Buat permintaan aktivasi terlebih dahulu sebelum memverifikasi balasan."
            _uiState.update {
                it.copy(
                    qrVerificationStatus = QrVerificationStatusUi(
                        state = QrVerificationResultState.FAILED,
                        title = "Belum Ada Permintaan Aktif",
                        detail = message
                    ),
                    banner = FeedbackBanner(
                        message = message,
                        severity = MessageSeverity.ERROR,
                        errorCode = ErrorCode.VALIDATION_ERROR
                    )
                )
            }
            return
        }

        val rawResponse = _uiState.value.qrResponseInput.trim()
        if (rawResponse.isEmpty()) {
            val message = "Pindai QR balasan atau tempelkan kode balasan dari Administrator."
            _uiState.update {
                it.copy(
                    qrVerificationStatus = QrVerificationStatusUi(
                        state = QrVerificationResultState.FAILED,
                        title = "Kode Balasan Kosong",
                        detail = message
                    ),
                    banner = FeedbackBanner(
                        message = message,
                        severity = MessageSeverity.ERROR,
                        errorCode = ErrorCode.FIELD_REQUIRED
                    )
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                isSubmitting = true,
                banner = null,
                qrVerificationStatus = QrVerificationStatusUi(
                    state = QrVerificationResultState.VERIFYING,
                    title = "Memeriksa kode balasan...",
                    detail = "Sedang memeriksa tanda tangan dan kecocokan balasan administrator..."
                )
            )
        }

        viewModelScope.launch {
            val wasAuthenticated = _uiState.value.activeSession != null
            val actorId = _uiState.value.activeSession?.userId
            val result = withContext(ioDispatcher) {
                currentDeps.verifyAndApplyQrResponseUseCase.executeWire(
                    wirePayload = rawResponse,
                    pendingRequest = pending,
                    actorUserId = actorId
                )
            }

            when (result) {
                is DomainResult.Failure -> {
                    val isReplay = result.code == ErrorCode.QR_REPLAY
                    val isExpired = result.code == ErrorCode.QR_EXPIRED
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            pendingQr = if (isReplay) it.pendingQr?.copy(isUsed = true) else it.pendingQr,
                            isLastQrRequestUsed = if (isReplay) true else it.isLastQrRequestUsed,
                            qrVerificationStatus = QrVerificationStatusUi(
                                state = if (isExpired) {
                                    QrVerificationResultState.EXPIRED
                                } else {
                                    QrVerificationResultState.FAILED
                                },
                                title = when {
                                    isExpired -> "Kode balasan sudah kedaluwarsa."
                                    isReplay -> "Permintaan sudah pernah digunakan."
                                    else -> "Kode balasan tidak valid."
                                },
                                detail = result.safeMessage
                            ),
                            banner = FeedbackBanner(
                                message = result.safeMessage,
                                severity = MessageSeverity.ERROR,
                                errorCode = result.code
                            )
                        )
                    }
                }
                is DomainResult.Success -> {
                    val isInitialDemoActivation = !wasAuthenticated &&
                        pending.requestType == QrRequestType.ACTIVATE_TRIAL &&
                        result.data.subscriptionStatus == SubscriptionStatus.DEMO
                    _uiState.update {
                        it.copy(
                            pendingQr = null,
                            isLastQrRequestUsed = true,
                            qrGenerationError = null,
                            qrResponseInput = "",
                            qrVerificationStatus = QrVerificationStatusUi(
                                state = QrVerificationResultState.SUCCESS,
                                title = "Aktivasi berhasil.",
                                detail = "Perangkat dan lisensi berhasil diverifikasi."
                            )
                        )
                    }
                    refreshLocalState(
                        preserveSession = wasAuthenticated,
                        routeToDemoSuccess = isInitialDemoActivation,
                        bannerAfter = if (isInitialDemoActivation) {
                            null
                        } else {
                            FeedbackBanner(
                                message = "Lisensi dan pengikatan perangkat berhasil diverifikasi.",
                                severity = MessageSeverity.SUCCESS
                            )
                        }
                    )
                }
            }
        }
    }

    fun selectDebugSimulationOption(option: SimulatedQrLicenseOption) {
        if (deps?.qrDebugBridge?.isDebugSimulationAvailable != true) return
        _uiState.update {
            it.copy(
                selectedDebugSimulationOption = option,
                banner = null
            )
        }
    }

    fun simulateDebugQrResponse() {
        val currentDeps = deps ?: return
        val bridge = currentDeps.qrDebugBridge ?: return
        if (!bridge.isDebugSimulationAvailable || _uiState.value.isSubmitting) return

        val pendingState = _uiState.value.pendingQr
        if (pendingState == null) {
            _uiState.update {
                it.copy(
                    banner = FeedbackBanner(
                        message = "Buat permintaan aktivasi terlebih dahulu sebelum menjalankan simulasi DEBUG.",
                        severity = MessageSeverity.ERROR,
                        errorCode = ErrorCode.VALIDATION_ERROR
                    )
                )
            }
            return
        }

        val option = _uiState.value.selectedDebugSimulationOption
        _uiState.update {
            it.copy(
                isSubmitting = true,
                banner = null,
                qrVerificationStatus = QrVerificationStatusUi(
                    state = QrVerificationResultState.VERIFYING,
                    title = "Memeriksa kode balasan...",
                    detail = "Sedang memverifikasi balasan simulasi..."
                )
            )
        }

        viewModelScope.launch {
            val wasAuthenticated = _uiState.value.activeSession != null
            val actorId = _uiState.value.activeSession?.userId
            val wirePayload = withContext(ioDispatcher) {
                bridge.simulateSignedResponseWire(
                    pendingRequest = pendingState.pendingRequest,
                    currentSequence = pendingState.currentSequence,
                    option = option,
                    nowEpochMillis = currentDeps.clockProvider()
                )
            }

            if (wirePayload.isNullOrBlank()) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        qrVerificationStatus = QrVerificationStatusUi(
                            state = QrVerificationResultState.FAILED,
                            title = "Simulasi Tidak Tersedia",
                            detail = "Simulator QR hanya tersedia pada build DEBUG."
                        ),
                        banner = FeedbackBanner(
                            message = "Simulator QR hanya tersedia pada build DEBUG.",
                            severity = MessageSeverity.ERROR,
                            errorCode = ErrorCode.PERMISSION_DENIED
                        )
                    )
                }
                return@launch
            }

            val result = withContext(ioDispatcher) {
                currentDeps.verifyAndApplyQrResponseUseCase.executeWire(
                    wirePayload = wirePayload,
                    pendingRequest = pendingState.pendingRequest,
                    actorUserId = actorId
                )
            }

            when (result) {
                is DomainResult.Failure -> {
                    val isReplay = result.code == ErrorCode.QR_REPLAY
                    val isExpired = result.code == ErrorCode.QR_EXPIRED
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            pendingQr = if (isReplay) it.pendingQr?.copy(isUsed = true) else it.pendingQr,
                            isLastQrRequestUsed = if (isReplay) true else it.isLastQrRequestUsed,
                            qrResponseInput = wirePayload,
                            qrVerificationStatus = QrVerificationStatusUi(
                                state = if (isExpired) {
                                    QrVerificationResultState.EXPIRED
                                } else {
                                    QrVerificationResultState.FAILED
                                },
                                title = when {
                                    isExpired -> "Kode balasan sudah kedaluwarsa."
                                    isReplay -> "Permintaan sudah pernah digunakan."
                                    else -> "Kode balasan tidak valid."
                                },
                                detail = result.safeMessage
                            ),
                            banner = FeedbackBanner(
                                message = result.safeMessage,
                                severity = MessageSeverity.ERROR,
                                errorCode = result.code
                            )
                        )
                    }
                }
                is DomainResult.Success -> {
                    val isInitialDemoActivation = !wasAuthenticated &&
                        pendingState.pendingRequest.requestType == QrRequestType.ACTIVATE_TRIAL &&
                        result.data.subscriptionStatus == SubscriptionStatus.DEMO
                    _uiState.update {
                        it.copy(
                            pendingQr = null,
                            isLastQrRequestUsed = true,
                            qrGenerationError = null,
                            qrResponseInput = "",
                            qrVerificationStatus = QrVerificationStatusUi(
                                state = QrVerificationResultState.SUCCESS,
                                title = "Aktivasi berhasil.",
                                detail = "Perangkat dan lisensi berhasil diverifikasi."
                            )
                        )
                    }
                    refreshLocalState(
                        preserveSession = wasAuthenticated,
                        routeToDemoSuccess = isInitialDemoActivation,
                        bannerAfter = bridge.debugSuccessBannerMessage?.let { msg ->
                            FeedbackBanner(
                                message = msg,
                                severity = MessageSeverity.SUCCESS
                            )
                        }
                    )
                }
            }
        }
    }

    fun openDeviceActivationFromGate() {
        val current = _uiState.value
        val suggestedType = when {
            current.deviceActivationState != DeviceActivationState.ACTIVE_MATCHED -> QrRequestType.TRANSFER_DEVICE
            current.licenseSummary?.clockAnomaly == true -> QrRequestType.SYNC_LICENSE_STATUS
            current.licenseSummary?.status == SubscriptionStatus.DEMO &&
                current.licenseState?.paidPeriodStartedAtEpochMillis == null -> QrRequestType.ACTIVATE_LICENSE
            else -> QrRequestType.RENEW_LICENSE
        }
        _uiState.update {
            it.copy(
                currentScreen = T04Screen.DEVICE_ACTIVATION,
                selectedQrRequestType = suggestedType,
                qrGenerationError = null,
                qrVerificationStatus = null,
                returnScreenFromActivation = it.currentScreen,
                banner = null
            )
        }
    }

    fun closeDeviceActivationBack() {
        val returnScreen = _uiState.value.returnScreenFromActivation ?: return
        if (returnScreen == T04Screen.LICENSE_STATUS && _uiState.value.activeSession?.isAuthenticated == true) {
            _uiState.update {
                it.copy(
                    currentScreen = T04Screen.LICENSE_STATUS,
                    returnScreenFromActivation = null,
                    banner = null
                )
            }
        } else if (returnScreen == T04Screen.LOGIN && _uiState.value.canNavigateToLogin) {
            _uiState.update {
                it.copy(
                    currentScreen = T04Screen.LOGIN,
                    returnScreenFromActivation = null,
                    banner = null
                )
            }
        }
    }

    fun goToLoginIfAllowed() {
        if (!_uiState.value.canNavigateToLogin) {
            _uiState.update {
                it.copy(
                    banner = FeedbackBanner(
                        message = "Perangkat dan lisensi belum terverifikasi. Selesaikan aktivasi QR terlebih dahulu.",
                        severity = MessageSeverity.WARNING,
                        errorCode = ErrorCode.QR_BINDING_MISMATCH
                    )
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                currentScreen = T04Screen.LOGIN,
                returnScreenFromActivation = null,
                banner = null
            )
        }
    }

    // --- Login ---

    fun selectLoginUser(userId: UserId) = _uiState.update {
        it.copy(
            loginForm = it.loginForm.copy(
                selectedUserId = userId,
                pin = "",
                fieldErrors = emptyMap()
            ),
            banner = null
        )
    }

    fun updateLoginPin(value: String) {
        val digitsOnly = value.filter { it.isDigit() }
        _uiState.update {
            it.copy(
                loginForm = it.loginForm.copy(
                    pin = digitsOnly,
                    fieldErrors = it.loginForm.fieldErrors - "pin"
                )
            )
        }
    }

    fun submitLogin() {
        val currentDeps = deps ?: return
        val state = _uiState.value
        if (state.isSubmitting) return

        val tenant = state.tenant ?: return
        if (!state.canNavigateToLogin) {
            _uiState.update {
                it.copy(
                    currentScreen = T04Screen.DEVICE_ACTIVATION,
                    banner = FeedbackBanner(
                        message = "Aktivasi perangkat dan lisensi QR diperlukan sebelum masuk.",
                        severity = MessageSeverity.WARNING,
                        errorCode = ErrorCode.QR_BINDING_MISMATCH
                    )
                )
            }
            return
        }

        val selectedUserId = state.loginForm.selectedUserId
        if (selectedUserId == null) {
            _uiState.update {
                it.copy(
                    loginForm = it.loginForm.copy(fieldErrors = mapOf("user_id" to "Pilih pengguna terlebih dahulu.")),
                    banner = FeedbackBanner(
                        message = "Pilih akun pengguna sebelum masuk.",
                        severity = MessageSeverity.ERROR,
                        errorCode = ErrorCode.FIELD_REQUIRED
                    )
                )
            }
            return
        }

        val pinRaw = state.loginForm.pin
        if (pinRaw.length < MIN_PIN_LENGTH) {
            _uiState.update {
                it.copy(
                    loginForm = it.loginForm.copy(
                        pin = "",
                        fieldErrors = mapOf("pin" to "PIN minimal $MIN_PIN_LENGTH digit angka.")
                    ),
                    banner = FeedbackBanner(
                        message = "PIN minimal $MIN_PIN_LENGTH digit angka.",
                        severity = MessageSeverity.ERROR,
                        errorCode = ErrorCode.VALIDATION_ERROR
                    )
                )
            }
            return
        }

        val pinChars = pinRaw.toCharArray()
        _uiState.update {
            it.copy(
                isSubmitting = true,
                banner = null,
                loginForm = it.loginForm.copy(pin = "")
            )
        }

        viewModelScope.launch {
            try {
                val authOutcome = withContext(ioDispatcher) {
                    val now = currentDeps.clockProvider()
                    val deviceId = currentDeps.deviceFingerprintProvider.currentDeviceId()
                    val deviceFingerprint = currentDeps.deviceFingerprintProvider.currentDeviceFingerprint()

                    val bindingCheck = currentDeps.validateDeviceBindingUseCase.execute(tenant.id)
                    if (bindingCheck is DomainResult.Failure) {
                        return@withContext bindingCheck
                    }

                    var latestLicense = currentDeps.licenseRepository.getLicenseState(tenant.id)
                        ?: return@withContext DomainResult.Failure(
                            code = ErrorCode.LICENSE_EXPIRED,
                            safeMessage = "Status lisensi belum tersedia. Lakukan aktivasi QR terlebih dahulu.",
                            retryable = false
                        )

                    val eval = LicensePolicyEvaluator.evaluate(
                        state = latestLicense,
                        nowEpochMillis = now,
                        expectedMonotonicWallTimeMillis = currentDeps.monotonicExpectedWallTimeProvider()
                    )
                    if (eval.clockAnomaly && !latestLicense.clockAnomaly) {
                        val anomalySaved = currentDeps.licenseRepository.recordClockAnomalyAtomic(
                            tenantId = tenant.id,
                            detectedAtEpochMillis = now,
                            reason = "CLOCK_ROLLBACK_DETECTED_AT_LOGIN"
                        )
                        if (anomalySaved is DomainResult.Success) {
                            latestLicense = anomalySaved.data
                        }
                    }

                    val snapshot = LicensePolicyEvaluator.toSessionSnapshot(
                        evaluation = eval,
                        verifiedAtEpochMillis = latestLicense.lastVerifiedAtEpochMillis
                    )
                    val verifiedContext = com.sumberbarokah.posparfumrefill.domain.auth.VerifiedAuthContext(
                        tenantId = tenant.id,
                        deviceId = deviceId,
                        licenseState = snapshot,
                        deviceFingerprint = deviceFingerprint
                    )
                    currentDeps.authRepository.authenticate(
                        userId = selectedUserId,
                        pin = pinChars,
                        context = verifiedContext
                    )
                }

                when (authOutcome) {
                    is DomainResult.Failure -> {
                        if (authOutcome.code == ErrorCode.QR_BINDING_MISMATCH) {
                            refreshLocalState(
                                preserveSession = false,
                                bannerAfter = FeedbackBanner(
                                    message = authOutcome.safeMessage,
                                    severity = MessageSeverity.ERROR,
                                    errorCode = authOutcome.code
                                )
                            )
                        } else {
                            _uiState.update {
                                it.copy(
                                    isSubmitting = false,
                                    banner = FeedbackBanner(
                                        message = authOutcome.safeMessage,
                                        severity = MessageSeverity.ERROR,
                                        errorCode = authOutcome.code
                                    )
                                )
                            }
                        }
                    }
                    is DomainResult.Success -> {
                        val session = authOutcome.data
                        _uiState.update {
                            it.copy(
                                activeSession = session,
                                isSubmitting = false,
                                loginForm = it.loginForm.copy(pin = "", fieldErrors = emptyMap()),
                                banner = null
                            )
                        }
                        refreshLocalState(preserveSession = true)
                    }
                }
            } finally {
                pinChars.fill('\u0000')
            }
        }
    }

    fun logout() {
        _uiState.update {
            it.copy(
                activeSession = null,
                loginForm = it.loginForm.copy(pin = "", fieldErrors = emptyMap()),
                returnScreenFromActivation = null,
                banner = FeedbackBanner(
                    message = "Anda telah keluar dari sesi.",
                    severity = MessageSeverity.INFO
                )
            )
        }
        viewModelScope.launch {
            refreshLocalState(preserveSession = false)
        }
    }

    // --- Store Profile Update (OWNER-only) ---

    fun openStoreProfileEdit() {
        val current = _uiState.value
        if (!current.isOwnerSession) {
            _uiState.update {
                it.copy(
                    banner = FeedbackBanner(
                        message = "Hanya pemilik toko (OWNER) yang dapat mengubah profil toko.",
                        severity = MessageSeverity.ERROR,
                        errorCode = ErrorCode.PERMISSION_DENIED
                    )
                )
            }
            return
        }
        val profile = current.storeProfile
        _uiState.update {
            it.copy(
                currentScreen = T04Screen.STORE_PROFILE_EDIT,
                storeProfileForm = StoreProfileFormState(
                    storeAddress = profile?.storeAddress.orEmpty(),
                    storePhone = profile?.storePhone.orEmpty(),
                    storeWhatsapp = profile?.storeWhatsapp.orEmpty(),
                    receiptStoreName = profile?.receiptStoreName.orEmpty()
                ),
                banner = null
            )
        }
    }

    fun closeStoreProfileEdit() {
        _uiState.update {
            it.copy(
                currentScreen = T04Screen.LICENSE_STATUS,
                banner = null
            )
        }
    }

    fun updateStoreProfileField(
        storeAddress: String = _uiState.value.storeProfileForm.storeAddress,
        storePhone: String = _uiState.value.storeProfileForm.storePhone,
        storeWhatsapp: String = _uiState.value.storeProfileForm.storeWhatsapp,
        receiptStoreName: String = _uiState.value.storeProfileForm.receiptStoreName
    ) {
        _uiState.update {
            it.copy(
                storeProfileForm = it.storeProfileForm.copy(
                    storeAddress = storeAddress,
                    storePhone = storePhone,
                    storeWhatsapp = storeWhatsapp,
                    receiptStoreName = receiptStoreName
                )
            )
        }
    }

    fun submitStoreProfileUpdate() {
        val currentDeps = deps ?: return
        val session = _uiState.value.activeSession ?: return
        val tenant = _uiState.value.tenant ?: return
        if (_uiState.value.isSubmitting) return

        val form = _uiState.value.storeProfileForm
        _uiState.update { it.copy(isSubmitting = true, banner = null) }

        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                currentDeps.updateStoreProfileUseCase.execute(
                    session = session,
                    input = UpdateStoreProfileInput(
                        tenantId = tenant.id,
                        storeAddress = form.storeAddress,
                        storePhone = form.storePhone,
                        storeWhatsapp = form.storeWhatsapp,
                        receiptStoreName = form.receiptStoreName
                    )
                )
            }
            when (result) {
                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            banner = FeedbackBanner(
                                message = result.safeMessage,
                                severity = MessageSeverity.ERROR,
                                errorCode = result.code
                            )
                        )
                    }
                }
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            storeProfile = result.data,
                            currentScreen = T04Screen.LICENSE_STATUS,
                            banner = FeedbackBanner(
                                message = "Profil toko berhasil diperbarui.",
                                severity = MessageSeverity.SUCCESS
                            )
                        )
                    }
                }
            }
        }
    }

    // --- Internal State Synchronization ---

    fun refreshStatus() {
        viewModelScope.launch {
            refreshLocalState(preserveSession = _uiState.value.activeSession != null)
        }
    }

    private suspend fun refreshLocalState(
        preserveSession: Boolean,
        bannerAfter: FeedbackBanner? = null,
        routeToDemoSuccess: Boolean = false
    ) {
        val currentDeps = deps ?: return
        val now = currentDeps.clockProvider()
        val deviceId = currentDeps.deviceFingerprintProvider.currentDeviceId()
        val fpShort = currentDeps.deviceFingerprintProvider.currentDeviceFingerprint().take(12)

        val snapshot = withContext(ioDispatcher) {
            val tenantIdRes = currentDeps.installationStore.getInstalledTenantId()
            if (tenantIdRes is DomainResult.Failure) {
                return@withContext LoadedSnapshot.Error(tenantIdRes.safeMessage)
            }
            val tenantId = (tenantIdRes as DomainResult.Success).data
                ?: return@withContext LoadedSnapshot.NoTenant

            val tenant = currentDeps.tenantRepository.getTenantById(tenantId)
                ?: return@withContext LoadedSnapshot.NoTenant
            val storeProfile = currentDeps.tenantRepository.getStoreProfileByTenant(tenantId)
            val users = currentDeps.authRepository.getUsersByTenant(tenantId)
            val hasOwnerCred = currentDeps.authRepository.hasOwnerCredential(tenantId)

            val allBindings = currentDeps.tenantRepository.getDeviceBindings(tenantId)
            val activeBindings = allBindings.filter { it.status == DeviceBindingStatus.ACTIVE }
            val currentFp = currentDeps.deviceFingerprintProvider.currentDeviceFingerprint()

            val (activationState, activeBinding, deviceMsg) = when {
                activeBindings.isEmpty() && allBindings.isEmpty() -> Triple(
                    DeviceActivationState.UNACTIVATED,
                    null,
                    "Perangkat ini belum diaktifkan untuk toko ini. Diperlukan otorisasi QR resmi dari administrator."
                )
                activeBindings.isEmpty() -> Triple(
                    DeviceActivationState.REVOKED_OR_REPLACED,
                    null,
                    "Binding perangkat sebelumnya sudah dicabut atau diganti. Diperlukan aktivasi/transfer QR baru."
                )
                activeBindings.size > 1 -> Triple(
                    DeviceActivationState.MULTIPLE_ACTIVE_CONFLICT,
                    null,
                    "Ditemukan lebih dari satu binding perangkat aktif. Diperlukan verifikasi ulang QR resmi."
                )
                activeBindings.single().deviceFingerprint != currentFp -> Triple(
                    DeviceActivationState.DEVICE_MISMATCH,
                    activeBindings.single(),
                    "Data berasal dari perangkat lain. Perangkat ini tidak diaktifkan otomatis; lakukan transfer perangkat melalui QR resmi."
                )
                else -> Triple(
                    DeviceActivationState.ACTIVE_MATCHED,
                    activeBindings.single(),
                    "Perangkat terikat sah pada toko ini."
                )
            }

            var licenseState = currentDeps.licenseRepository.getLicenseState(tenantId)
            var licenseSummary: LicenseSummaryUi? = null
            if (licenseState != null) {
                val evaluation = LicensePolicyEvaluator.evaluate(
                    state = licenseState,
                    nowEpochMillis = now,
                    expectedMonotonicWallTimeMillis = currentDeps.monotonicExpectedWallTimeProvider()
                )
                if (evaluation.clockAnomaly && !licenseState.clockAnomaly) {
                    val savedAnomaly = currentDeps.licenseRepository.recordClockAnomalyAtomic(
                        tenantId = tenantId,
                        detectedAtEpochMillis = now,
                        reason = "CLOCK_ROLLBACK_DETECTED"
                    )
                    if (savedAnomaly is DomainResult.Success) {
                        licenseState = savedAnomaly.data
                    }
                }
                licenseSummary = LicenseSummaryUi.from(
                    record = licenseState,
                    evaluation = evaluation,
                    nowEpochMillis = now
                )
            }

            LoadedSnapshot.Loaded(
                tenant = tenant,
                storeProfile = storeProfile,
                users = users,
                hasOwnerCredential = hasOwnerCred,
                activeBinding = activeBinding,
                activationState = activationState,
                deviceStatusMessage = deviceMsg,
                licenseState = licenseState,
                licenseSummary = licenseSummary
            )
        }

        when (snapshot) {
            is LoadedSnapshot.Error -> {
                _uiState.update {
                    it.copy(
                        currentScreen = T04Screen.DATABASE_ERROR,
                        databaseErrorMessage = snapshot.message,
                        isSubmitting = false
                    )
                }
            }
            LoadedSnapshot.NoTenant -> {
                _uiState.update {
                    it.copy(
                        currentScreen = T04Screen.ONBOARDING,
                        isSubmitting = false,
                        productId = currentDeps.productId,
                        hasTrustedPublicKey = currentDeps.hasTrustedPublicKey,
                        isDebugSimulationAvailable = currentDeps.qrDebugBridge?.isDebugSimulationAvailable == true,
                        currentDeviceId = deviceId,
                        currentDeviceFingerprintShort = fpShort,
                        currentTimeEpochMillis = now,
                        tenant = null,
                        storeProfile = null,
                        users = emptyList(),
                        hasOwnerCredential = false,
                        activeDeviceBinding = null,
                        deviceActivationState = DeviceActivationState.UNACTIVATED,
                        licenseState = null,
                        licenseSummary = null,
                        activeSession = null,
                        banner = bannerAfter ?: it.banner
                    )
                }
            }
            is LoadedSnapshot.Loaded -> {
                val previous = _uiState.value
                val validSession = if (preserveSession &&
                    previous.activeSession?.isAuthenticated == true &&
                    previous.activeSession.tenantId == snapshot.tenant.id &&
                    snapshot.activationState == DeviceActivationState.ACTIVE_MATCHED &&
                    snapshot.licenseSummary != null &&
                    snapshot.licenseState != null
                ) {
                    previous.activeSession.copy(
                        licenseState = com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot(
                            planCode = snapshot.licenseSummary.planCode,
                            subscriptionStatus = snapshot.licenseSummary.status,
                            activeEntitlements = snapshot.licenseSummary.entitlements.mapTo(linkedSetOf()) { e -> e.name },
                            clockAnomaly = snapshot.licenseSummary.clockAnomaly,
                            verifiedAtEpochMillis = snapshot.licenseState.lastVerifiedAtEpochMillis
                        )
                    )
                } else {
                    null
                }

                val demoSuccessData = if (
                    routeToDemoSuccess &&
                    validSession == null &&
                    snapshot.hasOwnerCredential &&
                    snapshot.activationState == DeviceActivationState.ACTIVE_MATCHED &&
                    snapshot.licenseState != null &&
                    snapshot.licenseSummary != null &&
                    snapshot.licenseSummary.status == SubscriptionStatus.DEMO
                ) {
                    DemoActivationSuccessUi(
                        startedAtEpochMillis = snapshot.licenseState.demoStartedAtEpochMillis
                            ?: snapshot.licenseState.lastVerifiedAtEpochMillis,
                        expiresAtEpochMillis = snapshot.licenseState.demoExpiresAtEpochMillis
                            ?: snapshot.licenseSummary.demoExpiresAtEpochMillis
                            ?: now,
                        remainingDays = snapshot.licenseSummary.remainingDays ?: 14L
                    )
                } else {
                    null
                }

                val nextScreen = when {
                    !snapshot.hasOwnerCredential -> T04Screen.OWNER_SETUP
                    snapshot.activationState != DeviceActivationState.ACTIVE_MATCHED -> T04Screen.DEVICE_ACTIVATION
                    snapshot.licenseState == null -> T04Screen.DEVICE_ACTIVATION
                    validSession != null -> T04Screen.LICENSE_STATUS
                    demoSuccessData != null -> T04Screen.DEMO_SUCCESS
                    else -> T04Screen.LOGIN
                }

                val prefilledOwnerName = previous.ownerSetupForm.displayName
                    .ifBlank { snapshot.tenant.ownerName }
                val defaultSelectedUser = previous.loginForm.selectedUserId
                    ?.takeIf { id -> snapshot.users.any { it.id == id } }
                    ?: snapshot.users.firstOrNull { it.role == UserRole.OWNER && it.isActive }?.id
                    ?: snapshot.users.firstOrNull()?.id

                val defaultQrType = when {
                    snapshot.activationState == DeviceActivationState.DEVICE_MISMATCH ||
                        snapshot.activationState == DeviceActivationState.REVOKED_OR_REPLACED -> QrRequestType.TRANSFER_DEVICE
                    snapshot.licenseSummary?.clockAnomaly == true -> QrRequestType.SYNC_LICENSE_STATUS
                    snapshot.licenseSummary?.status == SubscriptionStatus.DEMO &&
                        snapshot.licenseState?.paidPeriodStartedAtEpochMillis == null -> QrRequestType.ACTIVATE_LICENSE
                    snapshot.licenseState != null -> QrRequestType.RENEW_LICENSE
                    else -> previous.selectedQrRequestType
                }

                _uiState.update {
                    it.copy(
                        currentScreen = nextScreen,
                        isSubmitting = false,
                        productId = currentDeps.productId,
                        hasTrustedPublicKey = currentDeps.hasTrustedPublicKey,
                        isDebugSimulationAvailable = currentDeps.qrDebugBridge?.isDebugSimulationAvailable == true,
                        currentDeviceId = deviceId,
                        currentDeviceFingerprintShort = fpShort,
                        currentTimeEpochMillis = now,
                        tenant = snapshot.tenant,
                        storeProfile = snapshot.storeProfile,
                        users = snapshot.users,
                        hasOwnerCredential = snapshot.hasOwnerCredential,
                        activeDeviceBinding = snapshot.activeBinding,
                        deviceActivationState = snapshot.activationState,
                        deviceStatusMessage = snapshot.deviceStatusMessage,
                        licenseState = snapshot.licenseState,
                        licenseSummary = snapshot.licenseSummary,
                        activeSession = validSession,
                        onboardingActivationStep = if (snapshot.licenseState == null) {
                            previous.onboardingActivationStep
                        } else {
                            OnboardingActivationStep.CHOICE
                        },
                        demoSuccessUi = demoSuccessData,
                        selectedQrRequestType = defaultQrType,
                        returnScreenFromActivation = null,
                        ownerSetupForm = if (!snapshot.hasOwnerCredential) {
                            it.ownerSetupForm.copy(displayName = prefilledOwnerName)
                        } else {
                            it.ownerSetupForm
                        },
                        loginForm = it.loginForm.copy(selectedUserId = defaultSelectedUser),
                        banner = bannerAfter ?: if (snapshot.licenseSummary?.clockAnomaly == true && nextScreen == T04Screen.LOGIN) {
                            FeedbackBanner(
                                message = "Perubahan waktu perangkat terdeteksi. Transaksi baru dikunci sementara hingga revalidasi QR selesai.",
                                severity = MessageSeverity.WARNING,
                                errorCode = ErrorCode.CLOCK_ANOMALY
                            )
                        } else {
                            null
                        }
                    )
                }
            }
        }
    }

    private fun mapFieldErrors(errors: Map<String, FieldValidationCode>): Map<String, String> =
        errors.mapValues { (field, code) ->
            when (field) {
                "store_name" -> "Nama toko wajib diisi."
                "owner_name", "owner_display_name" -> "Nama pemilik wajib diisi."
                "whatsapp" -> when (code) {
                    FieldValidationCode.REQUIRED -> "Nomor WhatsApp wajib diisi."
                    else -> "Format nomor WhatsApp tidak valid (8–16 digit, boleh diawali +)."
                }
                "pin" -> when (code) {
                    FieldValidationCode.MUST_BE_INTEGER -> "PIN hanya boleh berisi angka."
                    else -> "PIN minimal $MIN_PIN_LENGTH digit angka."
                }
                else -> "Input belum valid."
            }
        }

    private sealed interface LoadedSnapshot {
        data object NoTenant : LoadedSnapshot
        data class Error(val message: String) : LoadedSnapshot
        data class Loaded(
            val tenant: com.sumberbarokah.posparfumrefill.domain.tenant.TenantProfile,
            val storeProfile: com.sumberbarokah.posparfumrefill.domain.tenant.StoreProfile?,
            val users: List<com.sumberbarokah.posparfumrefill.domain.auth.AuthUserRecord>,
            val hasOwnerCredential: Boolean,
            val activeBinding: com.sumberbarokah.posparfumrefill.domain.tenant.DeviceBindingRecord?,
            val activationState: DeviceActivationState,
            val deviceStatusMessage: String,
            val licenseState: com.sumberbarokah.posparfumrefill.domain.license.LicenseStateRecord?,
            val licenseSummary: LicenseSummaryUi?
        ) : LoadedSnapshot
    }

    override fun onCleared() {
        super.onCleared()
        onClose?.invoke()
    }

    class Factory(
        private val dependenciesLoader: () -> DomainResult<T04Dependencies>,
        private val onClose: (() -> Unit)? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(T04ViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            return T04ViewModel(
                dependenciesLoader = dependenciesLoader,
                onClose = onClose
            ) as T
        }
    }

    companion object {
        const val MIN_PIN_LENGTH = 6
        private const val BOOTSTRAP_PROOF_TTL_MILLIS = 5L * 60L * 1_000L
    }
}
