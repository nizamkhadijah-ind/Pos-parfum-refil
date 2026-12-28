package com.sumberbarokah.posparfumrefill.data.repository

import com.sumberbarokah.posparfumrefill.domain.auth.AuthRepository
import com.sumberbarokah.posparfumrefill.domain.auth.AuthUserRecord
import com.sumberbarokah.posparfumrefill.domain.auth.BootstrapAuthorizationProof
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.LockoutPolicy
import com.sumberbarokah.posparfumrefill.domain.auth.OwnerBootstrapAuthorizer
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.auth.PinHasher
import com.sumberbarokah.posparfumrefill.domain.auth.UserCredentialRecord
import com.sumberbarokah.posparfumrefill.domain.auth.UserPermissionOverride
import com.sumberbarokah.posparfumrefill.domain.auth.VerifiedAuthContext
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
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
    private val bootstrapAuthorizer: OwnerBootstrapAuthorizer? = null,
    initialUsers: List<AuthUserRecord> = emptyList(),
    initialCredentials: List<UserCredentialRecord> = emptyList(),
    initialOverrides: List<UserPermissionOverride> = emptyList()
) : AuthRepository {

    private val mutex = Mutex()
    private val usersByKey = initialUsers.associateBy { key(it.tenantId, it.id) }.toMutableMap()
    private val credentialsByKey = initialCredentials.associateBy { key(it.tenantId, it.userId) }.toMutableMap()
    private val permissionOverrides = initialOverrides.toMutableList()
    private val bootstrappedTenants = mutableSetOf<String>()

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
                isAuthenticated = true,
                deviceFingerprint = context.deviceFingerprint
            )

            validateSessionContext(
                session = session,
                expectedTenantId = context.tenantId,
                expectedDeviceId = context.deviceId
            )
        }
    }

    override suspend fun createCredential(
        actorSession: SessionContext,
        targetTenantId: TenantId,
        targetUserId: UserId,
        pin: CharArray
    ): DomainResult<UserCredentialRecord> {
        val authCheck = actorSession.requireAuthenticated()
        if (authCheck is DomainResult.Failure) return authCheck

        val tenantCheck = actorSession.requireTenant(targetTenantId)
        if (tenantCheck is DomainResult.Failure) return tenantCheck

        val roleCheck = actorSession.requireRole(UserRole.OWNER)
        if (roleCheck is DomainResult.Failure) return roleCheck

        val permCheck = actorSession.requirePermission("MANAGE_USERS")
        if (permCheck is DomainResult.Failure) return permCheck

        val pinCopy = pin.copyOf()
        try {
            val formatCheck = pinHasher.validatePinFormat(pinCopy)
            if (formatCheck is DomainResult.Failure) return formatCheck

            val preCheckFailure = mutex.withLock {
                validateCredentialActorAndTarget(actorSession, targetTenantId, targetUserId)
            }
            if (preCheckFailure != null) return preCheckFailure

            val hashResult = pinHasher.hashPin(pinCopy)
            if (hashResult is DomainResult.Failure) return hashResult
            val output = (hashResult as DomainResult.Success).data

            return mutex.withLock {
                val recheckFailure = validateCredentialActorAndTarget(actorSession, targetTenantId, targetUserId)
                if (recheckFailure != null) return@withLock recheckFailure

                val lookupKey = key(targetTenantId, targetUserId)
                val existing = credentialsByKey[lookupKey]
                val now = clockProvider.nowEpochMillis()
                val record = UserCredentialRecord(
                    id = existing?.id ?: UUID.randomUUID().toString(),
                    tenantId = targetTenantId,
                    userId = targetUserId,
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
        } finally {
            pinCopy.fill('\u0000')
        }
    }

    override suspend fun changeOwnerPin(
        actorSession: SessionContext,
        currentPin: CharArray,
        newPin: CharArray
    ): DomainResult<UserCredentialRecord> {
        val authCheck = actorSession.requireAuthenticated()
        if (authCheck is DomainResult.Failure) return authCheck

        val roleCheck = actorSession.requireRole(UserRole.OWNER)
        if (roleCheck is DomainResult.Failure) return roleCheck

        val currentPinCopy = currentPin.copyOf()
        val newPinCopy = newPin.copyOf()
        try {
            val currentFormatCheck = pinHasher.validatePinFormat(currentPinCopy)
            if (currentFormatCheck is DomainResult.Failure) return currentFormatCheck

            val newFormatCheck = pinHasher.validatePinFormat(newPinCopy)
            if (newFormatCheck is DomainResult.Failure) return newFormatCheck

            val lookupKey = key(actorSession.tenantId, actorSession.userId)
            val snapshot = mutex.withLock {
                val now = clockProvider.nowEpochMillis()
                AuthLookupSnapshot(
                    user = usersByKey[lookupKey],
                    credential = credentialsByKey[lookupKey],
                    nowEpochMillis = now
                )
            }

            val ownerUser = snapshot.user ?: return genericInvalidCredentialFailure()
            if (ownerUser.tenantId != actorSession.tenantId || ownerUser.role != UserRole.OWNER) {
                return DomainResult.Failure(
                    code = ErrorCode.PERMISSION_DENIED,
                    safeMessage = "Penggantian PIN pemilik hanya diizinkan untuk akun OWNER aktif.",
                    retryable = false
                )
            }
            if (!ownerUser.isActive) {
                return inactiveAccountFailure()
            }

            val existingCredential = snapshot.credential ?: return genericInvalidCredentialFailure()
            val lockedUntil = existingCredential.lockedUntilEpochMillis
            if (lockedUntil != null && lockedUntil > snapshot.nowEpochMillis) {
                return lockedOutFailure()
            }

            val verifyResult = pinHasher.verifyPin(
                pin = currentPinCopy,
                expectedHash = existingCredential.pinHash,
                salt = existingCredential.salt,
                kdfName = existingCredential.kdfName,
                kdfParameters = existingCredential.kdfParameters
            )

            val pinMatched = verifyResult is DomainResult.Success && verifyResult.data
            if (!pinMatched) {
                return mutex.withLock {
                    val nowAfter = clockProvider.nowEpochMillis()
                    val currentUser = usersByKey[lookupKey] ?: return@withLock genericInvalidCredentialFailure()
                    if (!currentUser.isActive || currentUser.role != UserRole.OWNER) {
                        return@withLock inactiveAccountFailure()
                    }
                    val currentCredential = credentialsByKey[lookupKey] ?: return@withLock genericInvalidCredentialFailure()
                    val currentLockedUntil = currentCredential.lockedUntilEpochMillis
                    if (currentLockedUntil != null && currentLockedUntil > nowAfter) {
                        return@withLock lockedOutFailure()
                    }
                    val nextAttempts = currentCredential.failedAttempts + 1
                    val lockDuration = lockoutPolicy.lockoutDurationMillis(nextAttempts)
                    val nextLockedUntil = lockDuration?.let { nowAfter + it }
                    credentialsByKey[lookupKey] = currentCredential.copy(
                        failedAttempts = nextAttempts,
                        lockedUntilEpochMillis = nextLockedUntil,
                        updatedAtEpochMillis = nowAfter
                    )
                    if (nextLockedUntil != null) {
                        lockedOutFailure()
                    } else {
                        genericInvalidCredentialFailure()
                    }
                }
            }

            val hashResult = pinHasher.hashPin(newPinCopy)
            if (hashResult is DomainResult.Failure) return hashResult
            val output = (hashResult as DomainResult.Success).data

            return mutex.withLock {
                val nowCommit = clockProvider.nowEpochMillis()
                val currentUser = usersByKey[lookupKey] ?: return@withLock genericInvalidCredentialFailure()
                if (currentUser.tenantId != actorSession.tenantId || currentUser.role != UserRole.OWNER) {
                    return@withLock DomainResult.Failure(
                        code = ErrorCode.PERMISSION_DENIED,
                        safeMessage = "Penggantian PIN pemilik hanya diizinkan untuk akun OWNER aktif.",
                        retryable = false
                    )
                }
                if (!currentUser.isActive) {
                    return@withLock inactiveAccountFailure()
                }
                val currentCredential = credentialsByKey[lookupKey] ?: return@withLock genericInvalidCredentialFailure()
                val currentLockedUntil = currentCredential.lockedUntilEpochMillis
                if (currentLockedUntil != null && currentLockedUntil > nowCommit) {
                    return@withLock lockedOutFailure()
                }
                val updated = UserCredentialRecord(
                    id = currentCredential.id,
                    tenantId = currentCredential.tenantId,
                    userId = currentCredential.userId,
                    pinHash = output.pinHash.copyOf(),
                    salt = output.salt.copyOf(),
                    kdfName = output.kdfName,
                    kdfParameters = output.kdfParameters,
                    failedAttempts = 0,
                    lockedUntilEpochMillis = null,
                    updatedAtEpochMillis = nowCommit
                )
                credentialsByKey[lookupKey] = updated
                DomainResult.Success(updated)
            }
        } finally {
            currentPinCopy.fill('\u0000')
            newPinCopy.fill('\u0000')
        }
    }

    override suspend fun bootstrapOwnerCredential(
        proof: BootstrapAuthorizationProof,
        pin: CharArray
    ): DomainResult<UserCredentialRecord> {
        val authorizer = bootstrapAuthorizer
            ?: return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Otorisasi bootstrap pemilik belum dikonfigurasi.",
                retryable = false
            )

        val pinCopy = pin.copyOf()
        try {
            return mutex.withLock {
                val now = clockProvider.nowEpochMillis()
                val tenantId = proof.tenantId
                val ownerUserId = proof.ownerUserId

                val verifyProofResult = authorizer.verify(
                    proof = proof,
                    tenantId = tenantId,
                    ownerUserId = ownerUserId,
                    nowEpochMillis = now
                )
                if (verifyProofResult is DomainResult.Failure) return@withLock verifyProofResult

                if (bootstrappedTenants.contains(tenantId.value) || hasOwnerCredential(tenantId)) {
                    return@withLock DomainResult.Failure(
                        code = ErrorCode.PERMISSION_DENIED,
                        safeMessage = "Bootstrap pemilik sudah selesai dan tidak dapat dijalankan ulang.",
                        retryable = false
                    )
                }

                val lookupKey = key(tenantId, ownerUserId)
                val targetUser = usersByKey[lookupKey]
                    ?: return@withLock DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Akun pemilik tidak ditemukan pada toko aktif.",
                        retryable = false
                    )
                if (targetUser.tenantId != tenantId) {
                    return@withLock DomainResult.Failure(
                        code = ErrorCode.TENANT_MISMATCH,
                        safeMessage = "Akun pemilik tidak termasuk dalam toko aktif.",
                        retryable = false
                    )
                }
                if (targetUser.role != UserRole.OWNER || !targetUser.isActive) {
                    return@withLock DomainResult.Failure(
                        code = ErrorCode.PERMISSION_DENIED,
                        safeMessage = "Bootstrap hanya diizinkan untuk akun pemilik (OWNER) aktif.",
                        retryable = false
                    )
                }

                val formatCheck = pinHasher.validatePinFormat(pinCopy)
                if (formatCheck is DomainResult.Failure) return@withLock formatCheck

                val hashResult = pinHasher.hashPin(pinCopy)
                if (hashResult is DomainResult.Failure) return@withLock hashResult
                val output = (hashResult as DomainResult.Success).data

                val record = UserCredentialRecord(
                    id = UUID.randomUUID().toString(),
                    tenantId = tenantId,
                    userId = ownerUserId,
                    pinHash = output.pinHash.copyOf(),
                    salt = output.salt.copyOf(),
                    kdfName = output.kdfName,
                    kdfParameters = output.kdfParameters,
                    failedAttempts = 0,
                    lockedUntilEpochMillis = null,
                    updatedAtEpochMillis = clockProvider.nowEpochMillis()
                )
                authorizer.markConsumed(proof)
                bootstrappedTenants.add(tenantId.value)
                credentialsByKey[lookupKey] = record
                DomainResult.Success(record)
            }
        } finally {
            pinCopy.fill('\u0000')
        }
    }

    private fun validateCredentialActorAndTarget(
        actorSession: SessionContext,
        targetTenantId: TenantId,
        targetUserId: UserId
    ): DomainResult.Failure? {
        val actorUser = usersByKey[key(actorSession.tenantId, actorSession.userId)]
        if (actorUser == null || !actorUser.isActive || actorUser.role != UserRole.OWNER || actorUser.tenantId != targetTenantId) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Sesi pemilik tidak valid untuk mengelola credential.",
                retryable = false
            )
        }

        val target = usersByKey[key(targetTenantId, targetUserId)]
            ?: return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Akun pengguna tidak ditemukan pada toko aktif.",
                retryable = false
            )
        if (target.tenantId != targetTenantId) {
            return DomainResult.Failure(
                code = ErrorCode.TENANT_MISMATCH,
                safeMessage = "Akun tidak termasuk dalam toko aktif.",
                retryable = false
            )
        }
        if (target.role == UserRole.OWNER) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Credential pemilik (OWNER) tidak dapat diganti melalui pembuatan credential biasa.",
                retryable = false
            )
        }
        return null
    }

    private fun hasOwnerCredential(tenantId: TenantId): Boolean =
        credentialsByKey.values.any { credential ->
            if (credential.tenantId != tenantId) return@any false
            val user = usersByKey[key(credential.tenantId, credential.userId)]
            user?.role == UserRole.OWNER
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
