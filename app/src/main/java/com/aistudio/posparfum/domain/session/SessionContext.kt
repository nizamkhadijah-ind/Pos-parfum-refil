package com.aistudio.posparfum.domain.session

import com.aistudio.posparfum.domain.model.DeviceId
import com.aistudio.posparfum.domain.model.PlanCode
import com.aistudio.posparfum.domain.model.SubscriptionStatus
import com.aistudio.posparfum.domain.model.TenantId
import com.aistudio.posparfum.domain.model.UserId
import com.aistudio.posparfum.domain.model.UserRole
import com.aistudio.posparfum.domain.result.DomainResult
import com.aistudio.posparfum.domain.result.ErrorCode

/**
 * Ringkasan status lisensi dan entitlement hasil verifikasi lokal.
 */
data class LicenseEntitlementSnapshot(
    val planCode: PlanCode?,
    val subscriptionStatus: SubscriptionStatus,
    val activeEntitlements: Set<String> = emptySet(),
    val clockAnomaly: Boolean = false,
    val verifiedAtEpochMillis: Long
)

/**
 * Konteks sesi terautentikasi yang diterima use case domain (docs/05-API-CONTRACT.md Bagian 3).
 * Role dan tenant tidak boleh dipercaya dari input UI mentah; permission bersifat deny-by-default.
 */
data class SessionContext(
    val tenantId: TenantId,
    val userId: UserId,
    val role: UserRole,
    val deviceId: DeviceId,
    val licenseState: LicenseEntitlementSnapshot,
    val effectivePermissions: Set<String> = emptySet(),
    val isAuthenticated: Boolean = true
) {
    fun hasPermission(permissionCode: String): Boolean =
        isAuthenticated && permissionCode.isNotBlank() && effectivePermissions.contains(permissionCode)

    fun hasEntitlement(entitlementCode: String): Boolean =
        isAuthenticated &&
            !licenseState.clockAnomaly &&
            (licenseState.subscriptionStatus == SubscriptionStatus.DEMO ||
                licenseState.subscriptionStatus == SubscriptionStatus.ACTIVE) &&
            entitlementCode.isNotBlank() &&
            licenseState.activeEntitlements.contains(entitlementCode)

    fun requireAuthenticated(): DomainResult<SessionContext> =
        if (isAuthenticated) {
            DomainResult.Success(this)
        } else {
            DomainResult.Failure(
                code = ErrorCode.SESSION_INVALID,
                safeMessage = "Sesi pengguna tidak valid. Silakan masuk kembali.",
                retryable = false
            )
        }

    fun requireTenant(targetTenantId: TenantId): DomainResult<TenantId> {
        val authResult = requireAuthenticated()
        if (authResult is DomainResult.Failure) return authResult

        return if (tenantId == targetTenantId) {
            DomainResult.Success(tenantId)
        } else {
            DomainResult.Failure(
                code = ErrorCode.TENANT_MISMATCH,
                safeMessage = "Data tidak termasuk dalam toko yang sedang aktif.",
                retryable = false
            )
        }
    }

    fun requireRole(requiredRole: UserRole): DomainResult<UserRole> {
        val authResult = requireAuthenticated()
        if (authResult is DomainResult.Failure) return authResult

        return if (role == requiredRole) {
            DomainResult.Success(role)
        } else {
            DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Akun ini tidak memiliki hak untuk melakukan tindakan tersebut.",
                retryable = false
            )
        }
    }

    fun requirePermission(permissionCode: String): DomainResult<Unit> {
        val authResult = requireAuthenticated()
        if (authResult is DomainResult.Failure) return authResult

        return if (hasPermission(permissionCode)) {
            DomainResult.Success(Unit)
        } else {
            DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Izin untuk tindakan ini belum diberikan.",
                retryable = false
            )
        }
    }

    fun requireTransactionAllowed(): DomainResult<Unit> {
        val authResult = requireAuthenticated()
        if (authResult is DomainResult.Failure) return authResult

        if (licenseState.clockAnomaly) {
            return DomainResult.Failure(
                code = ErrorCode.CLOCK_ANOMALY,
                safeMessage = "Perubahan waktu perangkat terdeteksi. Validasi ulang lisensi diperlukan sebelum transaksi baru.",
                retryable = false
            )
        }

        return when (licenseState.subscriptionStatus) {
            SubscriptionStatus.DEMO,
            SubscriptionStatus.ACTIVE -> DomainResult.Success(Unit)

            SubscriptionStatus.GRACE_PERIOD,
            SubscriptionStatus.RECOVERY_MODE,
            SubscriptionStatus.EXPIRED -> DomainResult.Failure(
                code = ErrorCode.LICENSE_EXPIRED,
                safeMessage = "Masa aktif langganan atau demo tidak mengizinkan transaksi baru.",
                retryable = false
            )
        }
    }

    fun requireEntitlement(entitlementCode: String): DomainResult<Unit> {
        val txAllowed = requireTransactionAllowed()
        if (txAllowed is DomainResult.Failure) {
            return txAllowed
        }

        return if (entitlementCode.isNotBlank() && licenseState.activeEntitlements.contains(entitlementCode)) {
            DomainResult.Success(Unit)
        } else {
            DomainResult.Failure(
                code = ErrorCode.ENTITLEMENT_REQUIRED,
                safeMessage = "Fitur ini memerlukan paket atau entitlement aktif.",
                retryable = false
            )
        }
    }
}
