package com.sumberbarokah.posparfumrefill.presentation.t04

import com.sumberbarokah.posparfumrefill.domain.auth.AuthUserRecord
import com.sumberbarokah.posparfumrefill.domain.license.LicenseEntitlement
import com.sumberbarokah.posparfumrefill.domain.license.LicenseEvaluation
import com.sumberbarokah.posparfumrefill.domain.license.LicenseStateRecord
import com.sumberbarokah.posparfumrefill.domain.license.PendingQrRequest
import com.sumberbarokah.posparfumrefill.domain.license.QrRequestType
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.domain.tenant.DeviceBindingRecord
import com.sumberbarokah.posparfumrefill.domain.tenant.StoreProfile
import com.sumberbarokah.posparfumrefill.domain.tenant.TenantProfile
import com.sumberbarokah.posparfumrefill.platform.qr.SimulatedQrLicenseOption

/**
 * Layar alur T04 (Onboarding, Setup OWNER, Aktivasi QR, Login, Status Lisensi).
 * Tidak mencakup dashboard POS, katalog, keranjang, atau transaksi (T05+).
 */
enum class T04Screen {
    LOADING,
    DATABASE_ERROR,
    ONBOARDING,
    OWNER_SETUP,
    DEVICE_ACTIVATION,
    DEMO_SUCCESS,
    LOGIN,
    LICENSE_STATUS,
    STORE_PROFILE_EDIT
}

enum class OnboardingActivationStep {
    CHOICE,
    DEMO_QR,
    PAID_QR
}

enum class DeviceActivationState {
    UNACTIVATED,
    ACTIVE_MATCHED,
    DEVICE_MISMATCH,
    MULTIPLE_ACTIVE_CONFLICT,
    REVOKED_OR_REPLACED
}

enum class MessageSeverity {
    INFO,
    SUCCESS,
    WARNING,
    ERROR
}

data class FeedbackBanner(
    val message: String,
    val severity: MessageSeverity,
    val errorCode: ErrorCode? = null
)

data class OnboardingFormState(
    val storeName: String = "",
    val ownerName: String = "",
    val whatsapp: String = "",
    val storeAddress: String = "",
    val storePhone: String = "",
    val storeWhatsapp: String = "",
    val receiptStoreName: String = "",
    val fieldErrors: Map<String, String> = emptyMap()
)

data class OwnerSetupFormState(
    val displayName: String = "",
    val pin: String = "",
    val confirmPin: String = "",
    val fieldErrors: Map<String, String> = emptyMap()
)

data class StoreProfileFormState(
    val storeAddress: String = "",
    val storePhone: String = "",
    val storeWhatsapp: String = "",
    val receiptStoreName: String = "",
    val fieldErrors: Map<String, String> = emptyMap()
)

data class PendingQrUiState(
    val pendingRequest: PendingQrRequest,
    val wirePayload: String,
    val issuedAtEpochMillis: Long,
    val expiresAtEpochMillis: Long,
    val currentSequence: Long,
    val pairingCode: String? = null,
    val isUsed: Boolean = false
)

enum class QrVerificationResultState {
    WAITING,
    VERIFYING,
    SUCCESS,
    EXPIRED,
    FAILED
}

data class QrVerificationStatusUi(
    val state: QrVerificationResultState,
    val title: String,
    val detail: String
)

data class DemoActivationSuccessUi(
    val startedAtEpochMillis: Long,
    val expiresAtEpochMillis: Long,
    val remainingDays: Long
)

data class LoginFormState(
    val selectedUserId: UserId? = null,
    val pin: String = "",
    val fieldErrors: Map<String, String> = emptyMap()
)

data class LicenseSummaryUi(
    val status: SubscriptionStatus,
    val planCode: PlanCode,
    val isDemoActive: Boolean,
    val isTransactionAllowed: Boolean,
    val isNotYetActive: Boolean,
    val recoveryMode: Boolean,
    val clockAnomaly: Boolean,
    val demoExpiresAtEpochMillis: Long?,
    val paidPeriodStartedAtEpochMillis: Long?,
    val paidPeriodExpiresAtEpochMillis: Long?,
    val graceExpiresAtEpochMillis: Long?,
    val lastVerifiedAtEpochMillis: Long,
    val lastSequence: Long,
    val remainingDays: Long?,
    val entitlements: Set<LicenseEntitlement>
) {
    companion object {
        private const val DAY_MILLIS = 24L * 60L * 60L * 1_000L

        fun from(
            record: LicenseStateRecord,
            evaluation: LicenseEvaluation,
            nowEpochMillis: Long
        ): LicenseSummaryUi {
            val referenceNow = maxOf(nowEpochMillis, record.lastTrustedTimeEpochMillis)
            val targetExpiry = when (evaluation.effectiveStatus) {
                SubscriptionStatus.DEMO -> record.demoExpiresAtEpochMillis
                SubscriptionStatus.ACTIVE -> record.paidPeriodExpiresAtEpochMillis
                SubscriptionStatus.GRACE_PERIOD -> evaluation.graceExpiresAtEpochMillis
                SubscriptionStatus.RECOVERY_MODE,
                SubscriptionStatus.EXPIRED -> null
            }
            val remainingDays = targetExpiry?.let { expiry ->
                val diff = expiry - referenceNow
                if (diff <= 0L) 0L else (diff + DAY_MILLIS - 1L) / DAY_MILLIS
            }
            return LicenseSummaryUi(
                status = evaluation.effectiveStatus,
                planCode = evaluation.planCode,
                isDemoActive = evaluation.isDemoActive,
                isTransactionAllowed = evaluation.isTransactionAllowed,
                isNotYetActive = evaluation.isNotYetActive,
                recoveryMode = evaluation.recoveryMode,
                clockAnomaly = evaluation.clockAnomaly,
                demoExpiresAtEpochMillis = record.demoExpiresAtEpochMillis,
                paidPeriodStartedAtEpochMillis = record.paidPeriodStartedAtEpochMillis,
                paidPeriodExpiresAtEpochMillis = record.paidPeriodExpiresAtEpochMillis,
                graceExpiresAtEpochMillis = evaluation.graceExpiresAtEpochMillis,
                lastVerifiedAtEpochMillis = record.lastVerifiedAtEpochMillis,
                lastSequence = record.lastSequence,
                remainingDays = remainingDays,
                entitlements = evaluation.entitlements
            )
        }
    }
}

data class T04UiState(
    val currentScreen: T04Screen = T04Screen.LOADING,
    val isSubmitting: Boolean = false,
    val databaseErrorMessage: String? = null,
    val banner: FeedbackBanner? = null,
    val productId: String = "",
    val hasTrustedPublicKey: Boolean = false,
    val currentDeviceId: DeviceId? = null,
    val currentDeviceFingerprintShort: String = "",
    val tenant: TenantProfile? = null,
    val storeProfile: StoreProfile? = null,
    val users: List<AuthUserRecord> = emptyList(),
    val hasOwnerCredential: Boolean = false,
    val activeDeviceBinding: DeviceBindingRecord? = null,
    val deviceActivationState: DeviceActivationState = DeviceActivationState.UNACTIVATED,
    val deviceStatusMessage: String? = null,
    val licenseState: LicenseStateRecord? = null,
    val licenseSummary: LicenseSummaryUi? = null,
    val activeSession: SessionContext? = null,
    val currentTimeEpochMillis: Long = 0L,
    val onboardingForm: OnboardingFormState = OnboardingFormState(),
    val ownerSetupForm: OwnerSetupFormState = OwnerSetupFormState(),
    val storeProfileForm: StoreProfileFormState = StoreProfileFormState(),
    val onboardingActivationStep: OnboardingActivationStep = OnboardingActivationStep.CHOICE,
    val demoSuccessUi: DemoActivationSuccessUi? = null,
    val selectedQrRequestType: QrRequestType = QrRequestType.ACTIVATE_TRIAL,
    val pendingQr: PendingQrUiState? = null,
    val isLastQrRequestUsed: Boolean = false,
    val qrGenerationError: String? = null,
    val qrResponseInput: String = "",
    val qrVerificationStatus: QrVerificationStatusUi? = null,
    val isDebugSimulationAvailable: Boolean = false,
    val selectedDebugSimulationOption: SimulatedQrLicenseOption = SimulatedQrLicenseOption.DEMO_14_DAYS,
    val loginForm: LoginFormState = LoginFormState(),
    val returnScreenFromActivation: T04Screen? = null
) {
    val activeUser: AuthUserRecord?
        get() = activeSession?.let { session -> users.firstOrNull { it.id == session.userId } }

    val hasUsedDemo: Boolean
        get() = licenseState?.demoStartedAtEpochMillis != null

    val isOnboardingActivationMode: Boolean
        get() = licenseState == null && deviceActivationState == DeviceActivationState.UNACTIVATED

    val canNavigateToLogin: Boolean
        get() = tenant != null &&
            hasOwnerCredential &&
            deviceActivationState == DeviceActivationState.ACTIVE_MATCHED &&
            licenseState != null

    val isOwnerSession: Boolean
        get() = activeSession?.isAuthenticated == true && activeSession.role == UserRole.OWNER

    val isStoreActivated: Boolean
        get() = tenant != null &&
            tenant.status == TenantStatus.ACTIVE &&
            licenseState != null &&
            licenseSummary != null &&
            !licenseSummary.isNotYetActive &&
            licenseSummary.status != SubscriptionStatus.EXPIRED &&
            licenseSummary.status != SubscriptionStatus.RECOVERY_MODE

    val storeActivationStatusLabel: String
        get() = if (isStoreActivated) "Aktif" else "Belum Diaktifkan"

    val deviceRegistrationStatusLabel: String
        get() = when {
            deviceActivationState == DeviceActivationState.ACTIVE_MATCHED -> "Aktif"
            pendingQr != null && !pendingQr.isUsed -> "Menunggu Aktivasi"
            else -> "Belum Terdaftar"
        }
}
