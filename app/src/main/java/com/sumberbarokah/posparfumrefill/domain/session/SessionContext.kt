package com.sumberbarokah.posparfumrefill.domain.session

import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode

import java.util.Locale

/**
 * Klasifikasi terpusat permission OWNER-only sesuai PRD, Database Schema, dan API Contract.
 * Permission override tidak boleh memberikan hak berikut kepada CASHIER.
 */
object PermissionPolicy {
    val OWNER_ONLY_PERMISSIONS: Set<String> = setOf(
        "MANAGE_PRICING",
        "MANAGE_LOCAL_CATALOG",
        "MANAGE_CENTRAL_CATALOG",
        "MANAGE_RECIPES",
        "MANAGE_SERVICE_PRICING",
        "MANAGE_PURCHASES",
        "ADJUST_STOCK",
        "APPROVE_STOCK_OPNAME",
        "APPROVE_NON_SALE_STOCK_OUT",
        "MANAGE_CASHIER_USAGE_LIMIT",
        "APPROVE_STOCK_USAGE",
        "MANAGE_DISCOUNTS",
        "MANAGE_PROMOTIONS",
        "MANAGE_LOYALTY",
        "ADJUST_LOYALTY_POINTS",
        "REDEEM_LOYALTY_REWARD",
        "CREATE_REFUND",
        "ADJUST_CASH_SESSION",
        "MANAGE_USERS",
        "RESET_USER_PIN",
        "MANAGE_STORE_PROFILE",
        "VIEW_FINANCIAL_REPORTS",
        "VIEW_COST_PRICE",
        "MANAGE_BACKUP_RESTORE",
        "EXPORT_CUSTOMERS",
        "MERGE_CUSTOMERS",
        "MANAGE_CUSTOMERS",
        "LINK_ANONYMOUS_TRANSACTION",
        "MANAGE_LICENSE"
    )

    fun isOwnerOnly(permissionCode: String): Boolean =
        OWNER_ONLY_PERMISSIONS.contains(permissionCode.trim().uppercase(Locale.ROOT))
}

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
    val isAuthenticated: Boolean = true,
    val deviceFingerprint: String? = null
) {
    fun hasPermission(permissionCode: String): Boolean {
        if (!isAuthenticated || permissionCode.isBlank()) return false
        val normalized = permissionCode.trim()
        if (PermissionPolicy.isOwnerOnly(normalized) && role != UserRole.OWNER) {
            return false
        }
        return effectivePermissions.contains(normalized)
    }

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

        val normalized = permissionCode.trim()
        if (normalized.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Izin untuk tindakan ini belum diberikan.",
                retryable = false
            )
        }

        if (PermissionPolicy.isOwnerOnly(normalized) && role != UserRole.OWNER) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Tindakan ini hanya dapat dilakukan oleh pemilik toko.",
                retryable = false
            )
        }

        return if (effectivePermissions.contains(normalized)) {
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
