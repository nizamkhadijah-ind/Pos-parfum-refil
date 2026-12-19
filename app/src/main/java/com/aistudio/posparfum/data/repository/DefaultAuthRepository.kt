package com.aistudio.posparfum.data.repository

import com.aistudio.posparfum.domain.auth.AuthRepository
import com.aistudio.posparfum.domain.auth.AuthUserRecord
import com.aistudio.posparfum.domain.auth.ClockProvider
import com.aistudio.posparfum.domain.auth.LockoutPolicy
import com.aistudio.posparfum.domain.auth.PermissionCatalog
import com.aistudio.posparfum.domain.auth.PinHasher
import com.aistudio.posparfum.domain.auth.UserCredentialRecord
import com.aistudio.posparfum.domain.auth.UserPermissionOverride
import com.aistudio.posparfum.domain.auth.VerifiedAuthContext
import com.aistudio.posparfum.domain.model.DeviceId
import com.aistudio.posparfum.domain.model.TenantId
import com.aistudio.posparfum.domain.model.UserId
import com.aistudio.posparfum.domain.model.UserRole
import com.aistudio.posparfum.domain.result.DomainResult
import com.aistudio.posparfum.domain.result.ErrorCode
import com.aistudio.posparfum.domain.session.SessionContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

/**
 * Implementasi AuthRepository in-memory untuk fondasi keamanan T02.
 * Database Room terenkripsi dan persistensi credential berada pada cakupan T03.
 * Seluruh pembaruan failed_attempts, locked_until, dan status aktif akun dilindungi Mutex
 * untuk mencegah race condition.
 */
class DefaultAuthRepository(
    private val pinHasher: PinHasher,
    private val clockProvider: ClockProvider,
    private val lockoutPolicy: LockoutPolicy = LockoutPolicy(),
    initialUsers: List<AuthUserRecord> = emptyList(),
    initialCredentials: List<UserCredentialRecord> = emptyList(),
    initialOverrides: List<UserPermissionOverride> = emptyList()
) : AuthRepository {

    private val mutex = Mutex()
    private val usersByKey = initialUsers.associateBy { key(it.tenantId, it.id) }.toMutableMap()
    private val credentialsByKey = initialCredentials.associateBy { key(it.tenantId, it.userId) }.toMutableMap()
    private val permissionOverrides = initialOverrides.toMutableList()

    override suspend fun authenticate(
        userId: UserId,
        pin: CharArray,
        context: VerifiedAuthContext
    ): DomainResult<SessionContext> {
        val formatCheck = pinHasher.validatePinFormat(pin)
        if (formatCheck is DomainResult.Failure) {
            return formatCheck
        }

        val pinCopy = pin.copyOf()
        try {
            val nowBefore = clockProvider.nowEpochMillis()
            val lookupKey = key(context.tenantId, userId)

            val snapshot = mutex.withLock {
                val user = usersByKey[lookupKey]
                val credential = credentialsByKey[lookupKey]
                AuthLookupSnapshot(
                    user = user,
                    credential = credential,
                    nowEpochMillis = nowBefore
                )
            }

            val user = snapshot.user ?: return genericInvalidCredentialFailure()
            if (user.tenantId != context.tenantId) {
                return genericInvalidCredentialFailure()
            }
            if (!user.isActive) {
                return inactiveAccountFailure()
            }

            val credential = snapshot.credential ?: return genericInvalidCredentialFailure()
            val lockedUntil = credential.lockedUntilEpochMillis
            if (lockedUntil != null && lockedUntil > snapshot.nowEpochMillis) {
                return lockedOutFailure()
            }

            val verifyResult = pinHasher.verifyPin(
                pin = pinCopy,
                expectedHash = credential.pinHash,
                salt = credential.salt,
                kdfName = credential.kdfName,
                kdfParameters = credential.kdfParameters
            )

            return when (verifyResult) {
                is DomainResult.Failure -> genericInvalidCredentialFailure()
                is DomainResult.Success -> finalizeAuthentication(
                    lookupKey = lookupKey,
                    pinMatched = verifyResult.data,
                    context = context
                )
            }
        } finally {
            pinCopy.fill('\u0000')
        }
    }

    private suspend fun finalizeAuthentication(
        lookupKey: UserKey,
        pinMatched: Boolean,
        context: VerifiedAuthContext
    ): DomainResult<SessionContext> {
        return mutex.withLock {
            val nowAfter = clockProvider.nowEpochMillis()
            val currentUser = usersByKey[lookupKey] ?: return@withLock genericInvalidCredentialFailure()
            if (!currentUser.isActive) {
                return@withLock inactiveAccountFailure()
            }

            val currentCredential = credentialsByKey[lookupKey] ?: return@withLock genericInvalidCredentialFailure()
            val currentLockedUntil = currentCredential.lockedUntilEpochMillis
            if (currentLockedUntil != null && currentLockedUntil > nowAfter) {
                return@withLock lockedOutFailure()
            }

            if (!pinMatched) {
                val nextAttempts = currentCredential.failedAttempts + 1
                val lockDuration = lockoutPolicy.lockoutDurationMillis(nextAttempts)
                val nextLockedUntil = lockDuration?.let { nowAfter + it }
                credentialsByKey[lookupKey] = currentCredential.copy(
                    failedAttempts = nextAttempts,
                    lockedUntilEpochMillis = nextLockedUntil,
                    updatedAtEpochMillis = nowAfter
                )
                return@withLock if (nextLockedUntil != null) {
                    lockedOutFailure()
                } else {
                    genericInvalidCredentialFailure()
                }
            }

            credentialsByKey[lookupKey] = currentCredential.copy(
                failedAttempts = 0,
                lockedUntilEpochMillis = null,
                updatedAtEpochMillis = nowAfter
            )

            val effectivePermissions = resolveEffectivePermissions(
                role = currentUser.role,
                overrides = permissionOverrides.toList(),
                tenantId = currentUser.tenantId,
                userId = currentUser.id
            )

            val session = SessionContext(
                tenantId = context.tenantId,
                userId = currentUser.id,
                role = currentUser.role,
                deviceId = context.deviceId,
                licenseState = context.licenseState,
                effectivePermissions = effectivePermissions,
                isAuthenticated = true
            )

            validateSessionContext(
                session = session,
                expectedTenantId = context.tenantId,
                expectedDeviceId = context.deviceId
            )
        }
    }

    override suspend fun createCredential(
        userId: UserId,
        tenantId: TenantId,
        pin: CharArray
    ): DomainResult<UserCredentialRecord> {
        val hashResult = pinHasher.hashPin(pin)
        if (hashResult is DomainResult.Failure) return hashResult
        val output = (hashResult as DomainResult.Success).data

        return mutex.withLock {
            val lookupKey = key(tenantId, userId)
            val user = usersByKey[lookupKey]
                ?: return@withLock DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Akun pengguna tidak ditemukan pada toko aktif.",
                    retryable = false
                )
            if (user.tenantId != tenantId) {
                return@withLock DomainResult.Failure(
                    code = ErrorCode.TENANT_MISMATCH,
                    safeMessage = "Akun tidak termasuk dalam toko aktif.",
                    retryable = false
                )
            }

            val existing = credentialsByKey[lookupKey]
            val now = clockProvider.nowEpochMillis()
            val record = UserCredentialRecord(
                id = existing?.id ?: UUID.randomUUID().toString(),
                tenantId = tenantId,
                userId = userId,
                pinHash = output.pinHash.copyOf(),
                salt = output.salt.copyOf(),
                kdfName = output.kdfName,
                kdfParameters = output.kdfParameters,
                failedAttempts = 0,
                lockedUntilEpochMillis = null,
                updatedAtEpochMillis = now
            )
            credentialsByKey[lookupKey] = record
            DomainResult.Success(record)
        }
    }

    override suspend fun setUserActive(
        actorSession: SessionContext,
        targetUserId: UserId,
        isActive: Boolean
    ): DomainResult<AuthUserRecord> {
        val authCheck = actorSession.requireAuthenticated()
        if (authCheck is DomainResult.Failure) return authCheck

        val roleCheck = actorSession.requireRole(UserRole.OWNER)
        if (roleCheck is DomainResult.Failure) return roleCheck

        val permCheck = actorSession.requirePermission("MANAGE_USERS")
        if (permCheck is DomainResult.Failure) return permCheck

        return mutex.withLock {
            val lookupKey = key(actorSession.tenantId, targetUserId)
            val target = usersByKey[lookupKey]
                ?: return@withLock DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Akun pengguna tidak ditemukan pada toko aktif.",
                    retryable = false
                )

            if (target.tenantId != actorSession.tenantId) {
                return@withLock DomainResult.Failure(
                    code = ErrorCode.TENANT_MISMATCH,
                    safeMessage = "Akun tidak termasuk dalam toko aktif.",
                    retryable = false
                )
            }

            if (!isActive && target.role == UserRole.OWNER && target.isActive) {
                val activeOwnerCount = usersByKey.values.count {
                    it.tenantId == actorSession.tenantId &&
                        it.role == UserRole.OWNER &&
                        it.isActive
                }
                if (activeOwnerCount <= 1) {
                    return@withLock DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Minimal satu akun pemilik (OWNER) aktif harus selalu tersedia.",
                        retryable = false
                    )
                }
            }

            val updated = target.copy(
                isActive = isActive,
                updatedAtEpochMillis = clockProvider.nowEpochMillis()
            )
            usersByKey[lookupKey] = updated
            DomainResult.Success(updated)
        }
    }

    override fun resolveEffectivePermissions(
        role: UserRole,
        overrides: List<UserPermissionOverride>,
        tenantId: TenantId,
        userId: UserId
    ): Set<String> {
        val resolved = PermissionCatalog.defaultPermissionsFor(role).toMutableSet()

        overrides
            .asSequence()
            .filter { it.tenantId == tenantId && it.userId == userId }
            .forEach { override ->
                val normalized = PermissionCatalog.normalize(override.permissionCode)
                if (!PermissionCatalog.isRegistered(normalized)) {
                    return@forEach
                }
                if (override.isAllowed) {
                    if (PermissionCatalog.isOwnerOnly(normalized) && role != UserRole.OWNER) {
                        return@forEach
                    }
                    resolved.add(normalized)
                } else {
                    resolved.remove(normalized)
                }
            }

        return resolved.toSet()
    }

    override fun validateSessionContext(
        session: SessionContext,
        expectedTenantId: TenantId,
        expectedDeviceId: DeviceId
    ): DomainResult<SessionContext> {
        val authResult = session.requireAuthenticated()
        if (authResult is DomainResult.Failure) return authResult

        val tenantResult = session.requireTenant(expectedTenantId)
        if (tenantResult is DomainResult.Failure) return tenantResult

        if (session.deviceId != expectedDeviceId) {
            return DomainResult.Failure(
                code = ErrorCode.SESSION_INVALID,
                safeMessage = "Sesi tidak cocok dengan perangkat yang terdaftar.",
                retryable = false
            )
        }

        if (session.licenseState.verifiedAtEpochMillis <= 0L) {
            return DomainResult.Failure(
                code = ErrorCode.SESSION_INVALID,
                safeMessage = "Konteks lisensi sesi belum terverifikasi.",
                retryable = false
            )
        }

        return DomainResult.Success(session)
    }

    internal suspend fun getCredentialSnapshot(
        tenantId: TenantId,
        userId: UserId
    ): UserCredentialRecord? = mutex.withLock {
        credentialsByKey[key(tenantId, userId)]
    }

    private fun key(tenantId: TenantId, userId: UserId): UserKey =
        UserKey(tenantId.value, userId.value)

    private fun genericInvalidCredentialFailure(): DomainResult.Failure = DomainResult.Failure(
        code = ErrorCode.PERMISSION_DENIED,
        safeMessage = "ID pengguna atau PIN tidak valid.",
        retryable = false
    )

    private fun inactiveAccountFailure(): DomainResult.Failure = DomainResult.Failure(
        code = ErrorCode.PERMISSION_DENIED,
        safeMessage = "Akun tidak dapat digunakan. Silakan hubungi pemilik toko.",
        retryable = false
    )

    private fun lockedOutFailure(): DomainResult.Failure = DomainResult.Failure(
        code = ErrorCode.PERMISSION_DENIED,
        safeMessage = "Terlalu banyak percobaan gagal. Silakan coba lagi beberapa saat lagi.",
        retryable = false
    )

    private data class UserKey(val tenantId: String, val userId: String)

    private data class AuthLookupSnapshot(
        val user: AuthUserRecord?,
        val credential: UserCredentialRecord?,
        val nowEpochMillis: Long
    )
}
