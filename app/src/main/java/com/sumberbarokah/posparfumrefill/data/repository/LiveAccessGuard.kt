package com.sumberbarokah.posparfumrefill.data.repository

import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.DeviceBindingEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LicenseStateEntity
import com.sumberbarokah.posparfumrefill.domain.license.LicenseEntitlement
import com.sumberbarokah.posparfumrefill.domain.license.LicensePolicyEvaluator
import com.sumberbarokah.posparfumrefill.domain.license.LicenseStateRecord
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

/**
 * Penjaga otorisasi live DB terpusat untuk pembacaan & operasi T11/T12/T14.
 * Memverifikasi status toko, status user aktif, override permission di `user_permission`,
 * device binding aktif, serta status & entitlement lisensi live dari `license_state`.
 */
internal object LiveAccessGuard {

    suspend fun verify(
        database: PosParfumDatabase,
        session: SessionContext,
        nowEpochMillis: Long,
        requireOwner: Boolean,
        requiredPermissions: Set<String>,
        requiredEntitlement: LicenseEntitlement,
        expectedMonotonicWallTimeMillis: Long? = null
    ): DomainResult<Unit> {
        val auth = session.requireAuthenticated()
        if (auth is DomainResult.Failure) return auth

        if (requireOwner && session.role != UserRole.OWNER) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Tindakan ini hanya diizinkan untuk Pemilik Toko (OWNER).",
                retryable = false
            )
        }

        for (perm in requiredPermissions) {
            val check = session.requirePermission(perm)
            if (check is DomainResult.Failure) return check
        }

        val tenantId = session.tenantId.value
        val userId = session.userId.value
        val tenantDao = database.tenantCoreDao()
        val onboardingDao = database.onboardingLicenseDao()

        val tenant = tenantDao.getTenantById(tenantId)
            ?: return DomainResult.Failure(
                code = ErrorCode.SESSION_INVALID,
                safeMessage = "Data toko aktif tidak ditemukan. Silakan masuk kembali.",
                retryable = false
            )
        if (tenant.status != TenantStatus.ACTIVE) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Status toko tidak aktif.",
                retryable = false
            )
        }

        val actor = tenantDao.getUser(tenantId, userId)
            ?: return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Akun pengguna tidak ditemukan pada toko aktif.",
                retryable = false
            )
        if (actor.tenantId != tenantId || actor.role != session.role || actor.isActive != 1) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Akun pengguna tidak aktif atau tidak sesuai dengan sesi aktif.",
                retryable = false
            )
        }
        if (requireOwner && actor.role != UserRole.OWNER) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Hanya Pemilik Toko (OWNER) yang diizinkan.",
                retryable = false
            )
        }

        for (perm in requiredPermissions) {
            val override = tenantDao.getPermission(tenantId, userId, perm)
            if (override != null && override.isAllowed == 0) {
                return DomainResult.Failure(
                    code = ErrorCode.PERMISSION_DENIED,
                    safeMessage = "Izin '$perm' untuk akun ini sedang dinonaktifkan.",
                    retryable = false
                )
            }
        }

        val dbLicense = onboardingDao.getLicenseStateByTenant(tenantId)
        if (dbLicense != null) {
            val eval = LicensePolicyEvaluator.evaluate(
                state = dbLicense.toGuardRecord(),
                nowEpochMillis = nowEpochMillis,
                expectedMonotonicWallTimeMillis = expectedMonotonicWallTimeMillis
            )
            val entitlementCheck = LicensePolicyEvaluator.requireEntitlement(
                evaluation = eval,
                entitlement = requiredEntitlement
            )
            if (entitlementCheck is DomainResult.Failure) {
                return entitlementCheck
            }
        }

        val bindings = onboardingDao.getDeviceBindingsByTenant(tenantId)
        if (!matchesActiveDeviceBinding(bindings, session)) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Perangkat ini tidak memiliki binding aktif untuk mengakses data toko.",
                retryable = false
            )
        }

        return DomainResult.Success(Unit)
    }

    /**
     * Memastikan tenant memiliki tepat satu `device_binding` berstatus ACTIVE yang cocok
     * dengan fingerprint perangkat sesi aktif (SHA-256 penuh dari instalasi lokal).
     * Bila `deviceFingerprint` belum diisi pada konstruksi sesi lama/unit test, dibandingkan
     * terhadap `session.deviceId.value` secara fail-closed (tidak cocok dengan hash 64-hex
     * apabila `deviceId` berformat `dev-<16 hex>`).
     */
    internal fun matchesActiveDeviceBinding(
        bindings: List<DeviceBindingEntity>,
        session: SessionContext
    ): Boolean {
        if (bindings.isEmpty()) return true
        val activeBindings = bindings.filter { it.bindingStatus == "ACTIVE" }
        if (activeBindings.size != 1) return false
        val boundFingerprint = activeBindings.single().deviceFingerprint
        val sessionFingerprint = session.deviceFingerprint?.trim()?.takeIf { it.isNotEmpty() }
        return if (sessionFingerprint != null) {
            boundFingerprint == sessionFingerprint
        } else {
            boundFingerprint == session.deviceId.value
        }
    }

    private fun LicenseStateEntity.toGuardRecord(): LicenseStateRecord = LicenseStateRecord(
        id = id,
        tenantId = TenantId(tenantId),
        planCode = planCode,
        subscriptionStatus = subscriptionStatus,
        demoStartedAtEpochMillis = demoStartedAt,
        demoExpiresAtEpochMillis = demoExpiresAt,
        paidPeriodStartedAtEpochMillis = paidPeriodStartedAt,
        paidPeriodExpiresAtEpochMillis = paidPeriodExpiresAt,
        graceExpiresAtEpochMillis = graceExpiresAt,
        recoveryMode = recoveryMode == 1,
        lastVerifiedAtEpochMillis = lastVerifiedAt,
        lastTrustedTimeEpochMillis = lastTrustedTime,
        lastSequence = lastSequence,
        lastPayload = lastPayload?.copyOf(),
        lastSignature = lastSignature?.copyOf(),
        clockAnomaly = clockAnomaly == 1,
        updatedAtEpochMillis = updatedAt
    )
}
