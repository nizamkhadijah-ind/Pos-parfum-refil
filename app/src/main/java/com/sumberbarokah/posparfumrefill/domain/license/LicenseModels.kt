package com.sumberbarokah.posparfumrefill.domain.license

import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.tenant.DeviceBindingStatus

/**
 * Daftar entitlement fitur lokal untuk evaluasi paket BIASA, PREMIUM, DEMO,
 * GRACE_PERIOD, RECOVERY_MODE, dan EXPIRED.
 */
enum class LicenseEntitlement {
    POS_TRANSACTION,
    VIEW_HISTORY,
    EXPORT_REPORT,
    EXPORT_BACKUP,
    RENEW_LICENSE,
    LOCAL_CATALOG,
    CENTRAL_CATALOG,
    ADVANCED_REPORTS,
    MULTI_USER_MANAGEMENT,
    PROMOTIONS_AND_DISCOUNTS,
    CUSTOMER_LOYALTY,
    SHIFT_CASH_MANAGEMENT,
    STOCK_MANAGEMENT
}

/**
 * Jenis permintaan QR dua arah sesuai docs/02-ARCHITECTURE.md 18.8.
 */
enum class QrRequestType {
    REGISTER_TENANT,
    ACTIVATE_TRIAL,
    ACTIVATE_LICENSE,
    RENEW_LICENSE,
    TRANSFER_DEVICE,
    REVOKE_DEVICE,
    RECOVER_LICENSE,
    SYNC_LICENSE_STATUS
}

/**
 * Representasi domain tabel license_state.
 * Tidak menyimpan private signing key.
 */
data class LicenseStateRecord(
    val id: String,
    val tenantId: TenantId,
    val planCode: PlanCode,
    val subscriptionStatus: SubscriptionStatus,
    val demoStartedAtEpochMillis: Long?,
    val demoExpiresAtEpochMillis: Long?,
    val paidPeriodStartedAtEpochMillis: Long?,
    val paidPeriodExpiresAtEpochMillis: Long?,
    val graceExpiresAtEpochMillis: Long?,
    val recoveryMode: Boolean,
    val lastVerifiedAtEpochMillis: Long,
    val lastTrustedTimeEpochMillis: Long,
    val lastSequence: Long,
    val lastPayload: ByteArray?,
    val lastSignature: ByteArray?,
    val clockAnomaly: Boolean,
    val updatedAtEpochMillis: Long
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LicenseStateRecord) return false
        return id == other.id &&
            tenantId == other.tenantId &&
            planCode == other.planCode &&
            subscriptionStatus == other.subscriptionStatus &&
            demoStartedAtEpochMillis == other.demoStartedAtEpochMillis &&
            demoExpiresAtEpochMillis == other.demoExpiresAtEpochMillis &&
            paidPeriodStartedAtEpochMillis == other.paidPeriodStartedAtEpochMillis &&
            paidPeriodExpiresAtEpochMillis == other.paidPeriodExpiresAtEpochMillis &&
            graceExpiresAtEpochMillis == other.graceExpiresAtEpochMillis &&
            recoveryMode == other.recoveryMode &&
            lastVerifiedAtEpochMillis == other.lastVerifiedAtEpochMillis &&
            lastTrustedTimeEpochMillis == other.lastTrustedTimeEpochMillis &&
            lastSequence == other.lastSequence &&
            ((lastPayload == null && other.lastPayload == null) ||
                (lastPayload != null && other.lastPayload != null && lastPayload.contentEquals(other.lastPayload))) &&
            ((lastSignature == null && other.lastSignature == null) ||
                (lastSignature != null && other.lastSignature != null && lastSignature.contentEquals(other.lastSignature))) &&
            clockAnomaly == other.clockAnomaly &&
            updatedAtEpochMillis == other.updatedAtEpochMillis
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + tenantId.hashCode()
        result = 31 * result + planCode.hashCode()
        result = 31 * result + subscriptionStatus.hashCode()
        result = 31 * result + lastSequence.hashCode()
        result = 31 * result + clockAnomaly.hashCode()
        result = 31 * result + updatedAtEpochMillis.hashCode()
        return result
    }

    override fun toString(): String =
        "LicenseStateRecord(id=$id, tenantId=${tenantId.value}, planCode=$planCode, " +
            "subscriptionStatus=$subscriptionStatus, lastSequence=$lastSequence, " +
            "clockAnomaly=$clockAnomaly, recoveryMode=$recoveryMode, " +
            "lastPayload=[REDACTED], lastSignature=[REDACTED])"
}

/**
 * Representasi domain tabel used_license_challenge.
 */
data class UsedLicenseChallengeRecord(
    val id: String,
    val tenantId: TenantId,
    val challengeId: String,
    val sequenceNumber: Long,
    val usedAtEpochMillis: Long,
    val payloadHash: String
)

/**
 * Permintaan QR lisensi yang dibuat oleh POS dan ditampilkan ke Administrator Platform.
 * Masa berlaku challenge dibatasi maksimal 10 menit.
 */
data class QrLicenseRequest(
    val schemaVersion: String,
    val requestId: String,
    val challengeId: String,
    val issuedAtEpochMillis: Long,
    val expiresAtEpochMillis: Long,
    val productId: String,
    val tenantId: TenantId,
    val deviceId: DeviceId,
    val deviceFingerprint: String,
    val requestType: QrRequestType,
    val currentSequence: Long,
    val deviceSigningPublicKeySpkiB64: String? = null,
    val deviceSigningKeyFingerprintSha256: String? = null,
    val requestEcdhPublicKeySpkiB64: String? = null,
    val pairingCode: String? = null,
    val requestSignature: ByteArray? = null,
    val catalogVersion: String? = null,
    val catalogAssetSha256: String? = null
)

/**
 * Konteks permintaan aktif yang diharapkan saat POS menerima QR balasan.
 */
data class PendingQrRequest(
    val requestId: String,
    val challengeId: String,
    val expiresAtEpochMillis: Long,
    val productId: String,
    val tenantId: TenantId,
    val deviceId: DeviceId,
    val deviceFingerprint: String,
    val requestType: QrRequestType,
    val deviceSigningKeyFingerprintSha256: String? = null,
    val catalogVersion: String? = null,
    val catalogAssetSha256: String? = null,
) {
    companion object {
        fun fromRequest(request: QrLicenseRequest): PendingQrRequest = PendingQrRequest(
            requestId = request.requestId,
            challengeId = request.challengeId,
            expiresAtEpochMillis = request.expiresAtEpochMillis,
            productId = request.productId,
            tenantId = request.tenantId,
            deviceId = request.deviceId,
            deviceFingerprint = request.deviceFingerprint,
            requestType = request.requestType,
            deviceSigningKeyFingerprintSha256 = request.deviceSigningKeyFingerprintSha256,
            catalogVersion = request.catalogVersion,
            catalogAssetSha256 = request.catalogAssetSha256,
        )
    }
}

/**
 * Payload respons QR lisensi bertanda tangan dari Administrator Platform.
 * Seluruh masa berlaku menggunakan tanggal absolut (validUntilEpochMillis), bukan "+30 hari".
 */
data class QrCatalogKeyEnvelope(
    val envelopeVersion: String,
    val adminEphemeralPublicKeySpkiB64Url: String,
    val saltB64Url: String,
    val ivB64Url: String,
    val ciphertextWithTagB64Url: String,
    val catalogVersion: String,
    val catalogAssetSha256: String,
    val keyFingerprintSha256: String,
)

data class QrLicenseResponse(
    val schemaVersion: String,
    val responseId: String,
    val requestId: String,
    val challengeId: String,
    val productId: String,
    val tenantId: TenantId,
    val deviceId: DeviceId,
    val licenseId: String,
    val planCode: PlanCode,
    val subscriptionStatus: SubscriptionStatus,
    val entitlements: Set<String>,
    val issuedAtEpochMillis: Long,
    val validFromEpochMillis: Long,
    val validUntilEpochMillis: Long,
    val sequenceNumber: Long,
    val keyId: String,
    val signature: ByteArray,
    val catalogVersion: String? = null,
    val catalogAssetSha256: String? = null,
    val catalogKeyB64: String? = null,
    val catalogEnvelope: QrCatalogKeyEnvelope? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is QrLicenseResponse) return false
        return schemaVersion == other.schemaVersion &&
            responseId == other.responseId &&
            requestId == other.requestId &&
            challengeId == other.challengeId &&
            productId == other.productId &&
            tenantId == other.tenantId &&
            deviceId == other.deviceId &&
            licenseId == other.licenseId &&
            planCode == other.planCode &&
            subscriptionStatus == other.subscriptionStatus &&
            entitlements == other.entitlements &&
            issuedAtEpochMillis == other.issuedAtEpochMillis &&
            validFromEpochMillis == other.validFromEpochMillis &&
            validUntilEpochMillis == other.validUntilEpochMillis &&
            sequenceNumber == other.sequenceNumber &&
            keyId == other.keyId &&
            signature.contentEquals(other.signature) &&
            catalogVersion == other.catalogVersion &&
            catalogAssetSha256 == other.catalogAssetSha256 &&
            catalogKeyB64 == other.catalogKeyB64 &&
            catalogEnvelope == other.catalogEnvelope
    }

    override fun hashCode(): Int {
        var result = responseId.hashCode()
        result = 31 * result + requestId.hashCode()
        result = 31 * result + challengeId.hashCode()
        result = 31 * result + sequenceNumber.hashCode()
        result = 31 * result + keyId.hashCode()
        result = 31 * result + signature.contentHashCode()
        result = 31 * result + (catalogEnvelope?.hashCode() ?: 0)
        return result
    }

    override fun toString(): String =
        "QrLicenseResponse(responseId=$responseId, requestId=$requestId, productId=$productId, " +
            "tenantId=${tenantId.value}, deviceId=${deviceId.value}, planCode=$planCode, " +
            "subscriptionStatus=$subscriptionStatus, sequenceNumber=$sequenceNumber, keyId=$keyId, " +
            "catalogVersion=$catalogVersion, catalogKey=[REDACTED], catalogEnvelope=[REDACTED], signature=[REDACTED])"
}

/**
 * Perubahan device_binding yang ikut dieksekusi atomik saat QR response sah diterapkan.
 * Konstruktor dibatasi internal agar hanya dibuat oleh jalur verifikasi QR.
 */
@ConsistentCopyVisibility
data class LicenseDeviceBindingMutation internal constructor(
    val newActiveFingerprint: String? = null,
    val authorizationReference: String,
    val revokeOnly: Boolean = false,
    val replaceStatus: DeviceBindingStatus = DeviceBindingStatus.REPLACED
)

/**
 * Hasil evaluasi jam perangkat terhadap waktu tepercaya terakhir.
 */
data class ClockEvaluationResult(
    val isRollbackDetected: Boolean,
    val effectiveClockAnomaly: Boolean,
    val nextTrustedTimeEpochMillis: Long
)

/**
 * Hasil evaluasi menyeluruh status langganan, demo, grace, recovery, dan entitlement.
 */
data class LicenseEvaluation(
    val effectiveStatus: SubscriptionStatus,
    val planCode: PlanCode,
    val clockAnomaly: Boolean,
    val recoveryMode: Boolean,
    val entitlements: Set<LicenseEntitlement>,
    val isTransactionAllowed: Boolean,
    val isDemoActive: Boolean,
    val graceExpiresAtEpochMillis: Long?,
    val isNotYetActive: Boolean = false
)

/**
 * Entri kunci publik tepercaya untuk verifikasi tanda tangan QR.
 * Hanya menyimpan kunci publik (X.509 SPKI bytes) — DILARANG menyimpan private key.
 */
data class TrustedPublicKeyEntry(
    val keyId: String,
    val algorithm: String,
    val spkiPublicKeyBytes: ByteArray,
    val revoked: Boolean = false
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TrustedPublicKeyEntry) return false
        return keyId == other.keyId &&
            algorithm == other.algorithm &&
            spkiPublicKeyBytes.contentEquals(other.spkiPublicKeyBytes) &&
            revoked == other.revoked
    }

    override fun hashCode(): Int {
        var result = keyId.hashCode()
        result = 31 * result + algorithm.hashCode()
        result = 31 * result + spkiPublicKeyBytes.contentHashCode()
        result = 31 * result + revoked.hashCode()
        return result
    }
}

/**
 * Kontrak repositori domain untuk lisensi, replay challenge, anomali waktu, dan audit trail.
 */
interface LicenseRepository {
    suspend fun getLicenseState(tenantId: TenantId): LicenseStateRecord?
    suspend fun isChallengeUsed(tenantId: TenantId, challengeId: String): Boolean
    suspend fun isSequenceUsed(tenantId: TenantId, sequenceNumber: Long): Boolean

    /**
     * Menerapkan perubahan lisensi, pencatatan challenge anti-replay, pembaruan binding perangkat
     * (bila ada), metadata lokal nonrahasia, dan audit_log secara atomik.
     */
    suspend fun applyVerifiedQrLicenseAtomic(
        newState: LicenseStateRecord,
        usedChallenge: UsedLicenseChallengeRecord,
        deviceBindingMutation: LicenseDeviceBindingMutation?,
        actorUserId: UserId? = null,
        auditAction: String,
        auditSummary: String
    ): DomainResult<LicenseStateRecord>

    /**
     * Menyimpan deteksi anomali jam tanpa pernah menurunkan last_trusted_time.
     */
    suspend fun recordClockAnomalyAtomic(
        tenantId: TenantId,
        detectedAtEpochMillis: Long,
        reason: String
    ): DomainResult<LicenseStateRecord>
}
