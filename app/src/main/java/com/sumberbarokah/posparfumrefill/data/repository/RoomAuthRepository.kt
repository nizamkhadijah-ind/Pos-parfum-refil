package com.sumberbarokah.posparfumrefill.data.repository

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteException
import androidx.room.withTransaction
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.UserCredentialEntity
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
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

/**
 * Implementasi produksi AuthRepository berbasis Room (PosParfumDatabase terenkripsi).
 * - Menyimpan app_user, user_credential (hash KDF + salt saja), dan audit_log hash chain.
 * - Lockout progresif (failed_attempts, locked_until) bertahan lintas restart aplikasi.
 * - Tidak pernah menyimpan atau mencatat PIN plaintext, hash, salt, atau secret.
 * - Tidak mengubah DefaultAuthRepository (T02) atau schema database versi 2.
 */
class RoomAuthRepository(
    private val database: PosParfumDatabase,
    private val pinHasher: PinHasher,
    private val clockProvider: ClockProvider,
    private val lockoutPolicy: LockoutPolicy = LockoutPolicy(),
    private val bootstrapAuthorizer: OwnerBootstrapAuthorizer? = null,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) : AuthRepository {

    private val mutex = Mutex()
    private val tenantDao get() = database.tenantCoreDao()
    private val auditDao get() = database.onboardingLicenseDao()

    suspend fun getUsersByTenant(tenantId: TenantId): List<AuthUserRecord> =
        tenantDao.observeUsersByTenant(tenantId.value).first().map { it.toDomain() }

    suspend fun hasOwnerAccount(tenantId: TenantId): Boolean =
        tenantDao.observeUsersByTenant(tenantId.value).first().any { it.role == UserRole.OWNER }

    suspend fun hasOwnerCredential(tenantId: TenantId): Boolean {
        val owners = tenantDao.observeUsersByTenant(tenantId.value).first()
            .filter { it.role == UserRole.OWNER }
        return owners.any { owner -> tenantDao.getCredential(tenantId.value, owner.id) != null }
    }

    suspend fun getCredentialStatus(
        tenantId: TenantId,
        userId: UserId
    ): Pair<Int, Long?>? {
        val cred = tenantDao.getCredential(tenantId.value, userId.value) ?: return null
        return cred.failedAttempts to cred.lockedUntil
    }

    /**
     * Membuat akun OWNER awal secara atomik hanya bila tenant ada dan belum memiliki OWNER.
     * Dipakai saat onboarding T04 sebelum bootstrapOwnerCredential.
     */
    suspend fun createInitialOwnerAccountAtomic(
        tenantId: TenantId,
        displayName: String
    ): DomainResult<AuthUserRecord> {
        val trimmedName = displayName.trim()
        if (trimmedName.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Nama pemilik toko wajib diisi.",
                fieldErrors = mapOf("owner_display_name" to FieldValidationCode.REQUIRED),
                retryable = false
            )
        }

        return mutex.withLock {
            try {
                var created: AuthUserRecord? = null
                var failure: DomainResult.Failure? = null
                database.withTransaction {
                    val tenant = tenantDao.getTenantById(tenantId.value)
                    if (tenant == null) {
                        failure = DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Data toko belum terdaftar. Selesaikan onboarding toko terlebih dahulu.",
                            retryable = false
                        )
                        return@withTransaction
                    }

                    val existingUsers = tenantDao.observeUsersByTenant(tenantId.value).first()
                    val existingOwner = existingUsers.firstOrNull { it.role == UserRole.OWNER }
                    if (existingOwner != null) {
                        val existingCred = tenantDao.getCredential(tenantId.value, existingOwner.id)
                        if (existingCred != null) {
                            failure = DomainResult.Failure(
                                code = ErrorCode.PERMISSION_DENIED,
                                safeMessage = "Akun pemilik sudah memiliki PIN aktif dan tidak dapat dibuat ulang.",
                                retryable = false
                            )
                        } else {
                            // Owner account was created earlier without a credential yet; allow completing PIN bootstrap.
                            created = existingOwner.toDomain()
                        }
                        return@withTransaction
                    }

                    val now = clockProvider.nowEpochMillis()
                    val ownerEntity = AppUserEntity(
                        id = idGenerator(),
                        tenantId = tenantId.value,
                        displayName = trimmedName,
                        role = UserRole.OWNER,
                        isActive = 1,
                        createdAt = now,
                        updatedAt = now
                    )
                    tenantDao.insertUser(ownerEntity)
                    AuditHashChain.append(
                        dao = auditDao,
                        tenantId = tenantId.value,
                        actorUserId = ownerEntity.id,
                        action = "OWNER_ACCOUNT_CREATED",
                        objectType = "app_user",
                        objectId = ownerEntity.id,
                        reason = "INITIAL_ONBOARDING",
                        changeSummary = "role=OWNER;active=1",
                        occurredAt = now,
                        idGenerator = idGenerator
                    )
                    created = ownerEntity.toDomain()
                }
                failure ?: created?.let { DomainResult.Success(it) } ?: DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Gagal membuat akun pemilik toko.",
                    retryable = false
                )
            } catch (_: SQLiteConstraintException) {
                DomainResult.Failure(
                    code = ErrorCode.IDEMPOTENCY_CONFLICT,
                    safeMessage = "Akun pemilik sudah terdaftar.",
                    retryable = false
                )
            } catch (_: SQLiteException) {
                DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Gagal menyimpan akun pemilik ke database lokal.",
                    retryable = true
                )
            }
        }
    }

    override suspend fun authenticate(
        userId: UserId,
        pin: CharArray,
        context: VerifiedAuthContext
    ): DomainResult<SessionContext> {
        val formatCheck = pinHasher.validatePinFormat(pin)
        if (formatCheck is DomainResult.Failure) return formatCheck

        val pinCopy = pin.copyOf()
        try {
            val nowBefore = clockProvider.nowEpochMillis()
            val (userEntity, credentialEntity) = try {
                val user = tenantDao.getUser(context.tenantId.value, userId.value)
                val cred = if (user != null) tenantDao.getCredential(context.tenantId.value, userId.value) else null
                user to cred
            } catch (_: SQLiteException) {
                return DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Gagal membaca data akun dari database lokal.",
                    retryable = true
                )
            }

            val user = userEntity ?: return genericInvalidCredentialFailure()
            if (user.tenantId != context.tenantId.value) {
                return genericInvalidCredentialFailure()
            }
            if (user.isActive != 1) {
                return inactiveAccountFailure()
            }

            val credential = credentialEntity ?: return genericInvalidCredentialFailure()
            val lockedUntil = credential.lockedUntil
            if (lockedUntil != null && lockedUntil > nowBefore) {
                return lockedOutFailure(lockedUntil - nowBefore)
            }

            val verifyResult = pinHasher.verifyPin(
                pin = pinCopy,
                expectedHash = credential.pinHash,
                salt = credential.salt,
                kdfName = credential.kdfName,
                kdfParameters = credential.kdfParameters
            )

            val matched = verifyResult is DomainResult.Success && verifyResult.data
            return finalizeAuthentication(
                tenantId = context.tenantId,
                userId = userId,
                pinMatched = matched,
                context = context
            )
        } finally {
            pinCopy.fill('\u0000')
        }
    }

    private suspend fun finalizeAuthentication(
        tenantId: TenantId,
        userId: UserId,
        pinMatched: Boolean,
        context: VerifiedAuthContext
    ): DomainResult<SessionContext> = mutex.withLock {
        try {
            var outcome: DomainResult<SessionContext>? = null
            database.withTransaction {
                val nowAfter = clockProvider.nowEpochMillis()
                val currentUser = tenantDao.getUser(tenantId.value, userId.value)
                if (currentUser == null || currentUser.tenantId != tenantId.value) {
                    outcome = genericInvalidCredentialFailure()
                    return@withTransaction
                }
                if (currentUser.isActive != 1) {
                    outcome = inactiveAccountFailure()
                    return@withTransaction
                }

                val currentCredential = tenantDao.getCredential(tenantId.value, userId.value)
                if (currentCredential == null) {
                    outcome = genericInvalidCredentialFailure()
                    return@withTransaction
                }

                val currentLockedUntil = currentCredential.lockedUntil
                if (currentLockedUntil != null && currentLockedUntil > nowAfter) {
                    outcome = lockedOutFailure(currentLockedUntil - nowAfter)
                    return@withTransaction
                }

                if (!pinMatched) {
                    val nextAttempts = currentCredential.failedAttempts + 1
                    val lockDuration = lockoutPolicy.lockoutDurationMillis(nextAttempts)
                    val nextLockedUntil = lockDuration?.let { nowAfter + it }
                    tenantDao.updateCredential(
                        currentCredential.copy(
                            failedAttempts = nextAttempts,
                            lockedUntil = nextLockedUntil,
                            updatedAt = nowAfter
                        )
                    )
                    AuditHashChain.append(
                        dao = auditDao,
                        tenantId = tenantId.value,
                        actorUserId = userId.value,
                        action = if (nextLockedUntil != null) "LOGIN_LOCKED" else "LOGIN_FAILED",
                        objectType = "app_user",
                        objectId = userId.value,
                        reason = "INVALID_PIN",
                        changeSummary = "failed_attempts=$nextAttempts;locked=${nextLockedUntil != null}",
                        occurredAt = nowAfter,
                        idGenerator = idGenerator
                    )
                    outcome = if (nextLockedUntil != null) {
                        lockedOutFailure(nextLockedUntil - nowAfter)
                    } else {
                        genericInvalidCredentialFailure()
                    }
                    return@withTransaction
                }

                tenantDao.updateCredential(
                    currentCredential.copy(
                        failedAttempts = 0,
                        lockedUntil = null,
                        updatedAt = nowAfter
                    )
                )
                AuditHashChain.append(
                    dao = auditDao,
                    tenantId = tenantId.value,
                    actorUserId = userId.value,
                    action = "LOGIN_SUCCESS",
                    objectType = "app_user",
                    objectId = userId.value,
                    reason = "PIN_VERIFIED",
                    changeSummary = "role=${currentUser.role.name}",
                    occurredAt = nowAfter,
                    idGenerator = idGenerator
                )

                val storedOverrides = tenantDao.getPermissionsForUser(tenantId.value, userId.value)
                    .map { entity ->
                        UserPermissionOverride(
                            tenantId = TenantId(entity.tenantId),
                            userId = UserId(entity.userId),
                            permissionCode = entity.permissionCode,
                            isAllowed = entity.isAllowed == 1
                        )
                    }

                val effectivePermissions = resolveEffectivePermissions(
                    role = currentUser.role,
                    overrides = storedOverrides,
                    tenantId = tenantId,
                    userId = userId
                )

                val session = SessionContext(
                    tenantId = context.tenantId,
                    userId = userId,
                    role = currentUser.role,
                    deviceId = context.deviceId,
                    licenseState = context.licenseState,
                    effectivePermissions = effectivePermissions,
                    isAuthenticated = true,
                    deviceFingerprint = context.deviceFingerprint
                )
                outcome = validateSessionContext(
                    session = session,
                    expectedTenantId = context.tenantId,
                    expectedDeviceId = context.deviceId
                )
            }
            outcome ?: genericInvalidCredentialFailure()
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal memproses autentikasi pada database lokal.",
                retryable = true
            )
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
            val formatCheck = pinHasher.validatePinFormat(pinCopy)
            if (formatCheck is DomainResult.Failure) return formatCheck

            val hashResult = pinHasher.hashPin(pinCopy)
            if (hashResult is DomainResult.Failure) return hashResult
            val hashOutput = (hashResult as DomainResult.Success).data

            return mutex.withLock {
                try {
                    var outcome: DomainResult<UserCredentialRecord>? = null
                    database.withTransaction {
                        val now = clockProvider.nowEpochMillis()
                        val tenantId = proof.tenantId
                        val ownerUserId = proof.ownerUserId

                        val verifyProofResult = authorizer.verify(
                            proof = proof,
                            tenantId = tenantId,
                            ownerUserId = ownerUserId,
                            nowEpochMillis = now
                        )
                        if (verifyProofResult is DomainResult.Failure) {
                            outcome = verifyProofResult
                            return@withTransaction
                        }

                        val users = tenantDao.observeUsersByTenant(tenantId.value).first()
                        val hasExistingOwnerCred = users
                            .filter { it.role == UserRole.OWNER }
                            .any { tenantDao.getCredential(tenantId.value, it.id) != null }
                        if (hasExistingOwnerCred) {
                            outcome = DomainResult.Failure(
                                code = ErrorCode.PERMISSION_DENIED,
                                safeMessage = "PIN pemilik sudah dibuat dan tidak dapat di-bootstrap ulang.",
                                retryable = false
                            )
                            return@withTransaction
                        }

                        val targetUser = tenantDao.getUser(tenantId.value, ownerUserId.value)
                        if (targetUser == null) {
                            outcome = DomainResult.Failure(
                                code = ErrorCode.VALIDATION_ERROR,
                                safeMessage = "Akun pemilik tidak ditemukan pada toko aktif.",
                                retryable = false
                            )
                            return@withTransaction
                        }
                        if (targetUser.tenantId != tenantId.value) {
                            outcome = DomainResult.Failure(
                                code = ErrorCode.TENANT_MISMATCH,
                                safeMessage = "Akun pemilik tidak termasuk dalam toko aktif.",
                                retryable = false
                            )
                            return@withTransaction
                        }
                        if (targetUser.role != UserRole.OWNER || targetUser.isActive != 1) {
                            outcome = DomainResult.Failure(
                                code = ErrorCode.PERMISSION_DENIED,
                                safeMessage = "Bootstrap hanya diizinkan untuk akun pemilik (OWNER) aktif.",
                                retryable = false
                            )
                            return@withTransaction
                        }

                        val entity = UserCredentialEntity(
                            id = idGenerator(),
                            tenantId = tenantId.value,
                            userId = ownerUserId.value,
                            pinHash = hashOutput.pinHash.copyOf(),
                            salt = hashOutput.salt.copyOf(),
                            kdfName = hashOutput.kdfName,
                            kdfParameters = hashOutput.kdfParameters,
                            failedAttempts = 0,
                            lockedUntil = null,
                            updatedAt = now
                        )
                        tenantDao.insertCredential(entity)
                        AuditHashChain.append(
                            dao = auditDao,
                            tenantId = tenantId.value,
                            actorUserId = ownerUserId.value,
                            action = "OWNER_PIN_BOOTSTRAPPED",
                            objectType = "user_credential",
                            objectId = entity.id,
                            reason = "INITIAL_ONBOARDING",
                            changeSummary = "kdf=${hashOutput.kdfName}",
                            occurredAt = now,
                            idGenerator = idGenerator
                        )
                        authorizer.markConsumed(proof)
                        outcome = DomainResult.Success(entity.toDomain())
                    }
                    outcome ?: DomainResult.Failure(
                        code = ErrorCode.DATABASE_WRITE_FAILED,
                        safeMessage = "Gagal menyimpan PIN pemilik.",
                        retryable = false
                    )
                } catch (_: SQLiteConstraintException) {
                    DomainResult.Failure(
                        code = ErrorCode.IDEMPOTENCY_CONFLICT,
                        safeMessage = "PIN pemilik sudah tersimpan sebelumnya.",
                        retryable = false
                    )
                } catch (_: SQLiteException) {
                    DomainResult.Failure(
                        code = ErrorCode.DATABASE_WRITE_FAILED,
                        safeMessage = "Gagal menyimpan credential pemilik ke database lokal.",
                        retryable = true
                    )
                }
            }
        } finally {
            pinCopy.fill('\u0000')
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

            val hashResult = pinHasher.hashPin(pinCopy)
            if (hashResult is DomainResult.Failure) return hashResult
            val output = (hashResult as DomainResult.Success).data

            return mutex.withLock {
                try {
                    var outcome: DomainResult<UserCredentialRecord>? = null
                    database.withTransaction {
                        val actor = tenantDao.getUser(actorSession.tenantId.value, actorSession.userId.value)
                        if (actor == null || actor.isActive != 1 || actor.role != UserRole.OWNER || actor.tenantId != targetTenantId.value) {
                            outcome = DomainResult.Failure(
                                code = ErrorCode.PERMISSION_DENIED,
                                safeMessage = "Sesi pemilik tidak valid untuk mengelola credential.",
                                retryable = false
                            )
                            return@withTransaction
                        }
                        val target = tenantDao.getUser(targetTenantId.value, targetUserId.value)
                        if (target == null) {
                            outcome = DomainResult.Failure(
                                code = ErrorCode.VALIDATION_ERROR,
                                safeMessage = "Akun pengguna tidak ditemukan pada toko aktif.",
                                retryable = false
                            )
                            return@withTransaction
                        }
                        if (target.role == UserRole.OWNER) {
                            outcome = DomainResult.Failure(
                                code = ErrorCode.PERMISSION_DENIED,
                                safeMessage = "PIN pemilik tidak dapat diganti melalui pembuatan credential biasa.",
                                retryable = false
                            )
                            return@withTransaction
                        }
                        val now = clockProvider.nowEpochMillis()
                        val existing = tenantDao.getCredential(targetTenantId.value, targetUserId.value)
                        val entity = UserCredentialEntity(
                            id = existing?.id ?: idGenerator(),
                            tenantId = targetTenantId.value,
                            userId = targetUserId.value,
                            pinHash = output.pinHash.copyOf(),
                            salt = output.salt.copyOf(),
                            kdfName = output.kdfName,
                            kdfParameters = output.kdfParameters,
                            failedAttempts = 0,
                            lockedUntil = null,
                            updatedAt = now
                        )
                        if (existing == null) {
                            tenantDao.insertCredential(entity)
                        } else {
                            tenantDao.updateCredential(entity)
                        }
                        AuditHashChain.append(
                            dao = auditDao,
                            tenantId = targetTenantId.value,
                            actorUserId = actorSession.userId.value,
                            action = "USER_CREDENTIAL_UPDATED",
                            objectType = "user_credential",
                            objectId = entity.id,
                            reason = "OWNER_MANAGED",
                            changeSummary = "target_user=${targetUserId.value};role=${target.role.name}",
                            occurredAt = now,
                            idGenerator = idGenerator
                        )
                        outcome = DomainResult.Success(entity.toDomain())
                    }
                    outcome ?: DomainResult.Failure(
                        code = ErrorCode.DATABASE_WRITE_FAILED,
                        safeMessage = "Gagal menyimpan credential pengguna.",
                        retryable = false
                    )
                } catch (_: SQLiteException) {
                    DomainResult.Failure(
                        code = ErrorCode.DATABASE_WRITE_FAILED,
                        safeMessage = "Gagal menyimpan credential pengguna.",
                        retryable = true
                    )
                }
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
            val curFmt = pinHasher.validatePinFormat(currentPinCopy)
            if (curFmt is DomainResult.Failure) return curFmt
            val newFmt = pinHasher.validatePinFormat(newPinCopy)
            if (newFmt is DomainResult.Failure) return newFmt

            val existing = tenantDao.getCredential(actorSession.tenantId.value, actorSession.userId.value)
                ?: return genericInvalidCredentialFailure()
            val owner = tenantDao.getUser(actorSession.tenantId.value, actorSession.userId.value)
                ?: return genericInvalidCredentialFailure()
            if (owner.role != UserRole.OWNER || owner.isActive != 1) {
                return inactiveAccountFailure()
            }
            val nowCheck = clockProvider.nowEpochMillis()
            if (existing.lockedUntil != null && existing.lockedUntil > nowCheck) {
                return lockedOutFailure(existing.lockedUntil - nowCheck)
            }

            val verifyResult = pinHasher.verifyPin(
                pin = currentPinCopy,
                expectedHash = existing.pinHash,
                salt = existing.salt,
                kdfName = existing.kdfName,
                kdfParameters = existing.kdfParameters
            )
            if (verifyResult !is DomainResult.Success || !verifyResult.data) {
                return mutex.withLock {
                    var failResult: DomainResult.Failure = genericInvalidCredentialFailure()
                    database.withTransaction {
                        val now = clockProvider.nowEpochMillis()
                        val latest = tenantDao.getCredential(actorSession.tenantId.value, actorSession.userId.value)
                            ?: return@withTransaction
                        val nextAttempts = latest.failedAttempts + 1
                        val lockDur = lockoutPolicy.lockoutDurationMillis(nextAttempts)
                        val nextLocked = lockDur?.let { now + it }
                        tenantDao.updateCredential(
                            latest.copy(
                                failedAttempts = nextAttempts,
                                lockedUntil = nextLocked,
                                updatedAt = now
                            )
                        )
                        failResult = if (nextLocked != null) {
                            lockedOutFailure(nextLocked - now)
                        } else {
                            genericInvalidCredentialFailure()
                        }
                    }
                    failResult
                }
            }

            val hashResult = pinHasher.hashPin(newPinCopy)
            if (hashResult is DomainResult.Failure) return hashResult
            val output = (hashResult as DomainResult.Success).data

            return mutex.withLock {
                try {
                    var outcome: DomainResult<UserCredentialRecord>? = null
                    database.withTransaction {
                        val now = clockProvider.nowEpochMillis()
                        val latest = tenantDao.getCredential(actorSession.tenantId.value, actorSession.userId.value)
                        if (latest == null) {
                            outcome = genericInvalidCredentialFailure()
                            return@withTransaction
                        }
                        val updated = latest.copy(
                            pinHash = output.pinHash.copyOf(),
                            salt = output.salt.copyOf(),
                            kdfName = output.kdfName,
                            kdfParameters = output.kdfParameters,
                            failedAttempts = 0,
                            lockedUntil = null,
                            updatedAt = now
                        )
                        tenantDao.updateCredential(updated)
                        AuditHashChain.append(
                            dao = auditDao,
                            tenantId = actorSession.tenantId.value,
                            actorUserId = actorSession.userId.value,
                            action = "OWNER_PIN_CHANGED",
                            objectType = "user_credential",
                            objectId = updated.id,
                            reason = "OWNER_INITIATED",
                            changeSummary = "kdf=${output.kdfName}",
                            occurredAt = now,
                            idGenerator = idGenerator
                        )
                        outcome = DomainResult.Success(updated.toDomain())
                    }
                    outcome ?: genericInvalidCredentialFailure()
                } catch (_: SQLiteException) {
                    DomainResult.Failure(
                        code = ErrorCode.DATABASE_WRITE_FAILED,
                        safeMessage = "Gagal memperbarui PIN pemilik.",
                        retryable = true
                    )
                }
            }
        } finally {
            currentPinCopy.fill('\u0000')
            newPinCopy.fill('\u0000')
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
            try {
                var outcome: DomainResult<AuthUserRecord>? = null
                database.withTransaction {
                    val target = tenantDao.getUser(actorSession.tenantId.value, targetUserId.value)
                    if (target == null) {
                        outcome = DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Akun pengguna tidak ditemukan pada toko aktif.",
                            retryable = false
                        )
                        return@withTransaction
                    }
                    if (!isActive && target.role == UserRole.OWNER && target.isActive == 1) {
                        val activeOwners = tenantDao.observeUsersByTenant(actorSession.tenantId.value).first()
                            .count { it.role == UserRole.OWNER && it.isActive == 1 }
                        if (activeOwners <= 1) {
                            outcome = DomainResult.Failure(
                                code = ErrorCode.VALIDATION_ERROR,
                                safeMessage = "Minimal satu akun pemilik (OWNER) aktif harus selalu tersedia.",
                                retryable = false
                            )
                            return@withTransaction
                        }
                    }
                    val now = clockProvider.nowEpochMillis()
                    val updated = target.copy(
                        isActive = if (isActive) 1 else 0,
                        updatedAt = now
                    )
                    tenantDao.updateUser(updated)
                    AuditHashChain.append(
                        dao = auditDao,
                        tenantId = actorSession.tenantId.value,
                        actorUserId = actorSession.userId.value,
                        action = if (isActive) "USER_ACTIVATED" else "USER_DEACTIVATED",
                        objectType = "app_user",
                        objectId = target.id,
                        reason = "OWNER_MANAGED",
                        changeSummary = "is_active=${updated.isActive}",
                        occurredAt = now,
                        idGenerator = idGenerator
                    )
                    outcome = DomainResult.Success(updated.toDomain())
                }
                outcome ?: DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Gagal memperbarui status akun pengguna.",
                    retryable = false
                )
            } catch (_: SQLiteException) {
                DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Gagal memperbarui status akun pengguna.",
                    retryable = true
                )
            }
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
                if (!PermissionCatalog.isRegistered(normalized)) return@forEach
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

    private fun genericInvalidCredentialFailure(): DomainResult.Failure = DomainResult.Failure(
        code = ErrorCode.PERMISSION_DENIED,
        safeMessage = "Identitas pengguna atau PIN tidak sesuai.",
        retryable = false
    )

    private fun inactiveAccountFailure(): DomainResult.Failure = DomainResult.Failure(
        code = ErrorCode.PERMISSION_DENIED,
        safeMessage = "Akun sedang dinonaktifkan. Hubungi pemilik toko.",
        retryable = false
    )

    private fun lockedOutFailure(remainingMillis: Long): DomainResult.Failure {
        val remainingSeconds = ((remainingMillis + 999L) / 1_000L).coerceAtLeast(1L)
        val durationText = if (remainingSeconds >= 60L) {
            val minutes = (remainingSeconds + 59L) / 60L
            "$minutes menit"
        } else {
            "$remainingSeconds detik"
        }
        return DomainResult.Failure(
            code = ErrorCode.PERMISSION_DENIED,
            safeMessage = "Terlalu banyak percobaan PIN salah. Akun terkunci sementara sekitar $durationText lagi.",
            retryable = false
        )
    }
}

private fun AppUserEntity.toDomain(): AuthUserRecord = AuthUserRecord(
    id = UserId(id),
    tenantId = TenantId(tenantId),
    displayName = displayName,
    role = role,
    isActive = isActive == 1,
    createdAtEpochMillis = createdAt,
    updatedAtEpochMillis = updatedAt
)

private fun UserCredentialEntity.toDomain(): UserCredentialRecord = UserCredentialRecord(
    id = id,
    tenantId = TenantId(tenantId),
    userId = UserId(userId),
    pinHash = pinHash.copyOf(),
    salt = salt.copyOf(),
    kdfName = kdfName,
    kdfParameters = kdfParameters,
    failedAttempts = failedAttempts,
    lockedUntilEpochMillis = lockedUntil,
    updatedAtEpochMillis = updatedAt
)
