package com.sumberbarokah.posparfumrefill.data.repository

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteException
import androidx.room.withTransaction
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.UserCredentialEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.UserPermissionEntity
import com.sumberbarokah.posparfumrefill.domain.auth.AuthUserRecord
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.LockoutPolicy
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.auth.PinHasher
import com.sumberbarokah.posparfumrefill.domain.auth.UserPermissionOverride
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.domain.user.CreateCashierInput
import com.sumberbarokah.posparfumrefill.domain.user.ManagedCashierRecord
import com.sumberbarokah.posparfumrefill.domain.user.ResetCashierPinInput
import com.sumberbarokah.posparfumrefill.domain.user.SetCashierActiveInput
import com.sumberbarokah.posparfumrefill.domain.user.UpdateCashierNameInput
import com.sumberbarokah.posparfumrefill.domain.user.UpdateCashierPermissionsInput
import com.sumberbarokah.posparfumrefill.domain.user.UserManagementRepository
import com.sumberbarokah.posparfumrefill.domain.user.validateCashierDisplayName
import com.sumberbarokah.posparfumrefill.domain.user.validateCashierPermissions
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

/**
 * Implementasi offline UserManagementRepository berbasis Room terenkripsi (T05-USER-01).
 * - Hanya mengelola akun CASHIER milik tenant aktif oleh OWNER aktif.
 * - Tidak membuat OWNER baru, tidak mempromosikan CASHIER menjadi OWNER,
 *   tidak menonaktifkan/mengubah OWNER, dan tidak menghapus permanen histori.
 * - Setiap mutasi dan audit_log hash-chain dieksekusi dalam satu transaksi database.
 * - Tidak pernah menyimpan atau mencatat PIN plaintext, pin_hash, atau salt.
 */
class RoomUserManagementRepository(
    private val database: PosParfumDatabase,
    private val pinHasher: PinHasher,
    private val clockProvider: ClockProvider,
    private val lockoutPolicy: LockoutPolicy = LockoutPolicy(),
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) : UserManagementRepository {

    private val mutex = Mutex()
    private val tenantDao get() = database.tenantCoreDao()
    private val auditDao get() = database.onboardingLicenseDao()

    override suspend fun listCashiers(actorSession: SessionContext): DomainResult<List<ManagedCashierRecord>> {
        val guard = checkSessionGuard(actorSession, allowRecoveryMode = true, requireResetPermission = false)
        if (guard is DomainResult.Failure) return guard

        return try {
            val tenantId = actorSession.tenantId.value
            val actor = tenantDao.getUser(tenantId, actorSession.userId.value)
            if (actor == null || actor.tenantId != tenantId || actor.role != UserRole.OWNER || actor.isActive != 1) {
                return DomainResult.Failure(
                    code = ErrorCode.PERMISSION_DENIED,
                    safeMessage = "Hanya pemilik toko aktif yang dapat melihat daftar kasir.",
                    retryable = false
                )
            }

            val cashiers = tenantDao.getUsersByTenantAndRole(tenantId, UserRole.CASHIER)
            val allPermissions = tenantDao.getPermissionsByTenant(tenantId).groupBy { it.userId }
            val result = cashiers.map { entity ->
                val cred = tenantDao.getCredential(tenantId, entity.id)
                val overrides = allPermissions[entity.id].orEmpty().map { it.toOverride() }
                buildManagedCashierRecord(entity, overrides, cred)
            }
            DomainResult.Success(result)
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal memuat daftar akun kasir dari database lokal.",
                retryable = true
            )
        }
    }

    override suspend fun createCashier(
        actorSession: SessionContext,
        input: CreateCashierInput
    ): DomainResult<ManagedCashierRecord> {
        val guard = checkSessionGuard(actorSession, allowRecoveryMode = false, requireResetPermission = false)
        if (guard is DomainResult.Failure) return guard

        val nameCheck = validateCashierDisplayName(input.displayName)
        if (nameCheck is DomainResult.Failure) return nameCheck
        val cleanName = (nameCheck as DomainResult.Success).data

        val permCheck = validateCashierPermissions(input.initialAllowedPermissions)
        if (permCheck is DomainResult.Failure) return permCheck
        val allowedSet = (permCheck as DomainResult.Success).data

        val pinCopy = input.pinCharsCopy()
        return try {
            val formatCheck = pinHasher.validatePinFormat(pinCopy)
            if (formatCheck is DomainResult.Failure) return formatCheck

            val hashResult = pinHasher.hashPin(pinCopy)
            if (hashResult is DomainResult.Failure) return hashResult
            val hashOutput = (hashResult as DomainResult.Success).data

            mutex.withLock {
                try {
                    var outcome: DomainResult<ManagedCashierRecord>? = null
                    database.withTransaction {
                        val actorCheck = requireLiveActiveOwner(actorSession)
                        if (actorCheck is DomainResult.Failure) {
                            outcome = actorCheck
                            return@withTransaction
                        }

                        val now = clockProvider.nowEpochMillis()
                        val tenantId = actorSession.tenantId.value
                        val userId = idGenerator()
                        val userEntity = AppUserEntity(
                            id = userId,
                            tenantId = tenantId,
                            displayName = cleanName,
                            role = UserRole.CASHIER,
                            isActive = 1,
                            createdAt = now,
                            updatedAt = now
                        )
                        tenantDao.insertUser(userEntity)

                        val credentialEntity = UserCredentialEntity(
                            id = idGenerator(),
                            tenantId = tenantId,
                            userId = userId,
                            pinHash = hashOutput.pinHash.copyOf(),
                            salt = hashOutput.salt.copyOf(),
                            kdfName = hashOutput.kdfName,
                            kdfParameters = hashOutput.kdfParameters,
                            failedAttempts = 0,
                            lockedUntil = null,
                            updatedAt = now
                        )
                        tenantDao.insertCredential(credentialEntity)

                        val persistedOverrides = mutableListOf<UserPermissionOverride>()
                        PermissionCatalog.CASHIER_ALLOWED_PERMISSIONS.sorted().forEach { code ->
                            val isAllowed = allowedSet.contains(code)
                            val permEntity = UserPermissionEntity(
                                id = idGenerator(),
                                tenantId = tenantId,
                                userId = userId,
                                permissionCode = code,
                                isAllowed = if (isAllowed) 1 else 0,
                                updatedBy = actorSession.userId.value,
                                updatedAt = now
                            )
                            tenantDao.insertPermission(permEntity)
                            persistedOverrides += permEntity.toOverride()
                        }

                        AuditHashChain.append(
                            dao = auditDao,
                            tenantId = tenantId,
                            actorUserId = actorSession.userId.value,
                            action = "CASHIER_CREATED",
                            objectType = "app_user",
                            objectId = userId,
                            reason = "OWNER_MANAGED",
                            changeSummary = "role=CASHIER;is_active=1;display_name=${sanitizeAuditValue(cleanName)};allowed_count=${allowedSet.size}",
                            occurredAt = now,
                            idGenerator = idGenerator
                        )

                        outcome = DomainResult.Success(
                            buildManagedCashierRecord(userEntity, persistedOverrides, credentialEntity)
                        )
                    }
                    outcome ?: writeFailure("Gagal membuat akun kasir.")
                } catch (_: SQLiteConstraintException) {
                    DomainResult.Failure(
                        code = ErrorCode.IDEMPOTENCY_CONFLICT,
                        safeMessage = "Akun kasir gagal disimpan karena konflik data.",
                        retryable = false
                    )
                } catch (_: SQLiteException) {
                    writeFailure("Gagal menyimpan akun kasir ke database lokal.")
                }
            }
        } finally {
            pinCopy.fill('\u0000')
        }
    }

    override suspend fun updateCashierDisplayName(
        actorSession: SessionContext,
        input: UpdateCashierNameInput
    ): DomainResult<ManagedCashierRecord> {
        val guard = checkSessionGuard(actorSession, allowRecoveryMode = false, requireResetPermission = false)
        if (guard is DomainResult.Failure) return guard

        val nameCheck = validateCashierDisplayName(input.displayName)
        if (nameCheck is DomainResult.Failure) return nameCheck
        val cleanName = (nameCheck as DomainResult.Success).data

        return mutex.withLock {
            try {
                var outcome: DomainResult<ManagedCashierRecord>? = null
                database.withTransaction {
                    val actorCheck = requireLiveActiveOwner(actorSession)
                    if (actorCheck is DomainResult.Failure) {
                        outcome = actorCheck
                        return@withTransaction
                    }

                    val targetCheck = requireCashierTarget(actorSession.tenantId.value, input.targetUserId.value)
                    if (targetCheck is DomainResult.Failure) {
                        outcome = targetCheck
                        return@withTransaction
                    }
                    val target = (targetCheck as DomainResult.Success).data
                    val now = clockProvider.nowEpochMillis()
                    val updated = target.copy(
                        displayName = cleanName,
                        updatedAt = now
                    )
                    tenantDao.updateUser(updated)

                    AuditHashChain.append(
                        dao = auditDao,
                        tenantId = actorSession.tenantId.value,
                        actorUserId = actorSession.userId.value,
                        action = "CASHIER_NAME_UPDATED",
                        objectType = "app_user",
                        objectId = target.id,
                        reason = "OWNER_MANAGED",
                        changeSummary = "old_name=${sanitizeAuditValue(target.displayName)};new_name=${sanitizeAuditValue(cleanName)}",
                        occurredAt = now,
                        idGenerator = idGenerator
                    )

                    val cred = tenantDao.getCredential(actorSession.tenantId.value, target.id)
                    val overrides = tenantDao.getPermissionsForUser(actorSession.tenantId.value, target.id)
                        .map { it.toOverride() }
                    outcome = DomainResult.Success(buildManagedCashierRecord(updated, overrides, cred))
                }
                outcome ?: writeFailure("Gagal memperbarui nama tampilan kasir.")
            } catch (_: SQLiteException) {
                writeFailure("Gagal memperbarui nama tampilan kasir.")
            }
        }
    }

    override suspend fun setCashierActive(
        actorSession: SessionContext,
        input: SetCashierActiveInput
    ): DomainResult<ManagedCashierRecord> {
        val guard = checkSessionGuard(actorSession, allowRecoveryMode = false, requireResetPermission = false)
        if (guard is DomainResult.Failure) return guard

        return mutex.withLock {
            try {
                var outcome: DomainResult<ManagedCashierRecord>? = null
                database.withTransaction {
                    val actorCheck = requireLiveActiveOwner(actorSession)
                    if (actorCheck is DomainResult.Failure) {
                        outcome = actorCheck
                        return@withTransaction
                    }

                    val tenantId = actorSession.tenantId.value
                    val targetCheck = requireCashierTarget(tenantId, input.targetUserId.value)
                    if (targetCheck is DomainResult.Failure) {
                        outcome = targetCheck
                        return@withTransaction
                    }
                    val target = (targetCheck as DomainResult.Success).data

                    if (!input.isActive && tenantDao.countActiveOwners(tenantId) < 1) {
                        outcome = DomainResult.Failure(
                            code = ErrorCode.PERMISSION_DENIED,
                            safeMessage = "Minimal satu akun pemilik (OWNER) aktif harus selalu tersedia.",
                            retryable = false
                        )
                        return@withTransaction
                    }

                    val now = clockProvider.nowEpochMillis()
                    val updated = target.copy(
                        isActive = if (input.isActive) 1 else 0,
                        updatedAt = now
                    )
                    tenantDao.updateUser(updated)

                    AuditHashChain.append(
                        dao = auditDao,
                        tenantId = tenantId,
                        actorUserId = actorSession.userId.value,
                        action = if (input.isActive) "CASHIER_ACTIVATED" else "CASHIER_DEACTIVATED",
                        objectType = "app_user",
                        objectId = target.id,
                        reason = "OWNER_MANAGED",
                        changeSummary = "role=CASHIER;is_active=${updated.isActive}",
                        occurredAt = now,
                        idGenerator = idGenerator
                    )

                    val cred = tenantDao.getCredential(tenantId, target.id)
                    val overrides = tenantDao.getPermissionsForUser(tenantId, target.id).map { it.toOverride() }
                    outcome = DomainResult.Success(buildManagedCashierRecord(updated, overrides, cred))
                }
                outcome ?: writeFailure("Gagal memperbarui status akun kasir.")
            } catch (_: SQLiteException) {
                writeFailure("Gagal memperbarui status akun kasir.")
            }
        }
    }

    override suspend fun resetCashierPin(
        actorSession: SessionContext,
        input: ResetCashierPinInput
    ): DomainResult<ManagedCashierRecord> {
        val guard = checkSessionGuard(actorSession, allowRecoveryMode = false, requireResetPermission = true)
        if (guard is DomainResult.Failure) return guard

        val ownerPinCopy = input.ownerPinCharsCopy()
        val newPinCopy = input.newCashierPinCharsCopy()
        return try {
            val ownerFormat = pinHasher.validatePinFormat(ownerPinCopy)
            if (ownerFormat is DomainResult.Failure) return ownerFormat
            val newFormat = pinHasher.validatePinFormat(newPinCopy)
            if (newFormat is DomainResult.Failure) return newFormat

            val tenantId = actorSession.tenantId.value
            val actor = tenantDao.getUser(tenantId, actorSession.userId.value)
            if (actor == null || actor.tenantId != tenantId || actor.role != UserRole.OWNER || actor.isActive != 1) {
                return DomainResult.Failure(
                    code = ErrorCode.PERMISSION_DENIED,
                    safeMessage = "Hanya pemilik toko aktif yang dapat mereset PIN kasir.",
                    retryable = false
                )
            }
            val ownerCred = tenantDao.getCredential(tenantId, actor.id)
                ?: return DomainResult.Failure(
                    code = ErrorCode.PERMISSION_DENIED,
                    safeMessage = "Autentikasi pemilik tidak valid.",
                    retryable = false
                )

            val nowCheck = clockProvider.nowEpochMillis()
            val ownerLockedUntil = ownerCred.lockedUntil
            if (ownerLockedUntil != null && ownerLockedUntil > nowCheck) {
                return lockedOutFailure(ownerLockedUntil - nowCheck)
            }

            val verifyOwner = pinHasher.verifyPin(
                pin = ownerPinCopy,
                expectedHash = ownerCred.pinHash,
                salt = ownerCred.salt,
                kdfName = ownerCred.kdfName,
                kdfParameters = ownerCred.kdfParameters
            )
            if (verifyOwner !is DomainResult.Success || !verifyOwner.data) {
                return recordFailedOwnerAuth(tenantId, actor.id)
            }

            val hashResult = pinHasher.hashPin(newPinCopy)
            if (hashResult is DomainResult.Failure) return hashResult
            val output = (hashResult as DomainResult.Success).data

            mutex.withLock {
                try {
                    var outcome: DomainResult<ManagedCashierRecord>? = null
                    database.withTransaction {
                        val actorCheck = requireLiveActiveOwner(actorSession)
                        if (actorCheck is DomainResult.Failure) {
                            outcome = actorCheck
                            return@withTransaction
                        }
                        val targetCheck = requireCashierTarget(tenantId, input.targetUserId.value)
                        if (targetCheck is DomainResult.Failure) {
                            outcome = targetCheck
                            return@withTransaction
                        }
                        val target = (targetCheck as DomainResult.Success).data

                        val now = clockProvider.nowEpochMillis()
                        val latestOwnerCred = tenantDao.getCredential(tenantId, actor.id)
                        if (latestOwnerCred != null && (latestOwnerCred.failedAttempts > 0 || latestOwnerCred.lockedUntil != null)) {
                            tenantDao.updateCredential(
                                latestOwnerCred.copy(
                                    failedAttempts = 0,
                                    lockedUntil = null,
                                    updatedAt = now
                                )
                            )
                        }

                        val existingTargetCred = tenantDao.getCredential(tenantId, target.id)
                        val newCredEntity = UserCredentialEntity(
                            id = existingTargetCred?.id ?: idGenerator(),
                            tenantId = tenantId,
                            userId = target.id,
                            pinHash = output.pinHash.copyOf(),
                            salt = output.salt.copyOf(),
                            kdfName = output.kdfName,
                            kdfParameters = output.kdfParameters,
                            failedAttempts = 0,
                            lockedUntil = null,
                            updatedAt = now
                        )
                        if (existingTargetCred == null) {
                            tenantDao.insertCredential(newCredEntity)
                        } else {
                            tenantDao.updateCredential(newCredEntity)
                        }

                        AuditHashChain.append(
                            dao = auditDao,
                            tenantId = tenantId,
                            actorUserId = actorSession.userId.value,
                            action = "CASHIER_PIN_RESET",
                            objectType = "user_credential",
                            objectId = newCredEntity.id,
                            reason = "OWNER_VERIFIED_RESET",
                            changeSummary = "target_user=${target.id};kdf=${output.kdfName};lockout_cleared=true",
                            occurredAt = now,
                            idGenerator = idGenerator
                        )

                        val overrides = tenantDao.getPermissionsForUser(tenantId, target.id).map { it.toOverride() }
                        outcome = DomainResult.Success(buildManagedCashierRecord(target, overrides, newCredEntity))
                    }
                    outcome ?: writeFailure("Gagal mereset PIN kasir.")
                } catch (_: SQLiteException) {
                    writeFailure("Gagal mereset PIN kasir pada database lokal.")
                }
            }
        } finally {
            ownerPinCopy.fill('\u0000')
            newPinCopy.fill('\u0000')
        }
    }

    override suspend fun updateCashierPermissions(
        actorSession: SessionContext,
        input: UpdateCashierPermissionsInput
    ): DomainResult<ManagedCashierRecord> {
        val guard = checkSessionGuard(actorSession, allowRecoveryMode = false, requireResetPermission = false)
        if (guard is DomainResult.Failure) return guard

        val permCheck = validateCashierPermissions(input.allowedPermissions)
        if (permCheck is DomainResult.Failure) return permCheck
        val allowedSet = (permCheck as DomainResult.Success).data

        return mutex.withLock {
            try {
                var outcome: DomainResult<ManagedCashierRecord>? = null
                database.withTransaction {
                    val actorCheck = requireLiveActiveOwner(actorSession)
                    if (actorCheck is DomainResult.Failure) {
                        outcome = actorCheck
                        return@withTransaction
                    }

                    val tenantId = actorSession.tenantId.value
                    val targetCheck = requireCashierTarget(tenantId, input.targetUserId.value)
                    if (targetCheck is DomainResult.Failure) {
                        outcome = targetCheck
                        return@withTransaction
                    }
                    val target = (targetCheck as DomainResult.Success).data

                    val now = clockProvider.nowEpochMillis()
                    val persistedOverrides = mutableListOf<UserPermissionOverride>()
                    val allowedSorted = mutableListOf<String>()
                    val deniedSorted = mutableListOf<String>()

                    PermissionCatalog.CASHIER_ALLOWED_PERMISSIONS.sorted().forEach { code ->
                        val isAllowed = allowedSet.contains(code)
                        if (isAllowed) allowedSorted += code else deniedSorted += code

                        val existing = tenantDao.getPermission(tenantId, target.id, code)
                        val entity = if (existing != null) {
                            existing.copy(
                                isAllowed = if (isAllowed) 1 else 0,
                                updatedBy = actorSession.userId.value,
                                updatedAt = now
                            ).also { tenantDao.updatePermission(it) }
                        } else {
                            UserPermissionEntity(
                                id = idGenerator(),
                                tenantId = tenantId,
                                userId = target.id,
                                permissionCode = code,
                                isAllowed = if (isAllowed) 1 else 0,
                                updatedBy = actorSession.userId.value,
                                updatedAt = now
                            ).also { tenantDao.insertPermission(it) }
                        }
                        persistedOverrides += entity.toOverride()
                    }

                    AuditHashChain.append(
                        dao = auditDao,
                        tenantId = tenantId,
                        actorUserId = actorSession.userId.value,
                        action = "CASHIER_PERMISSIONS_UPDATED",
                        objectType = "user_permission",
                        objectId = target.id,
                        reason = "OWNER_MANAGED",
                        changeSummary = "allowed=${allowedSorted.joinToString(",")};denied=${deniedSorted.joinToString(",")}",
                        occurredAt = now,
                        idGenerator = idGenerator
                    )

                    val cred = tenantDao.getCredential(tenantId, target.id)
                    outcome = DomainResult.Success(buildManagedCashierRecord(target, persistedOverrides, cred))
                }
                outcome ?: writeFailure("Gagal memperbarui hak akses kasir.")
            } catch (_: SQLiteException) {
                writeFailure("Gagal memperbarui hak akses kasir.")
            }
        }
    }

    private suspend fun recordFailedOwnerAuth(
        tenantId: String,
        ownerUserId: String
    ): DomainResult.Failure = mutex.withLock {
        var result: DomainResult.Failure = DomainResult.Failure(
            code = ErrorCode.PERMISSION_DENIED,
            safeMessage = "PIN pemilik tidak sesuai. Reset PIN kasir dibatalkan.",
            retryable = false
        )
        try {
            database.withTransaction {
                val now = clockProvider.nowEpochMillis()
                val latest = tenantDao.getCredential(tenantId, ownerUserId) ?: return@withTransaction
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
                AuditHashChain.append(
                    dao = auditDao,
                    tenantId = tenantId,
                    actorUserId = ownerUserId,
                    action = if (nextLocked != null) "OWNER_REAUTH_LOCKED" else "OWNER_REAUTH_FAILED",
                    objectType = "app_user",
                    objectId = ownerUserId,
                    reason = "CASHIER_PIN_RESET_VERIFICATION",
                    changeSummary = "failed_attempts=$nextAttempts;locked=${nextLocked != null}",
                    occurredAt = now,
                    idGenerator = idGenerator
                )
                result = if (nextLocked != null) {
                    lockedOutFailure(nextLocked - now)
                } else {
                    DomainResult.Failure(
                        code = ErrorCode.PERMISSION_DENIED,
                        safeMessage = "PIN pemilik tidak sesuai. Reset PIN kasir dibatalkan.",
                        retryable = false
                    )
                }
            }
        } catch (_: SQLiteException) {
            // Keep safe permission denied response
        }
        result
    }

    private fun checkSessionGuard(
        actorSession: SessionContext,
        allowRecoveryMode: Boolean,
        requireResetPermission: Boolean
    ): DomainResult<Unit> {
        val authCheck = actorSession.requireAuthenticated()
        if (authCheck is DomainResult.Failure) return authCheck
        val roleCheck = actorSession.requireRole(UserRole.OWNER)
        if (roleCheck is DomainResult.Failure) return roleCheck
        val permCheck = actorSession.requirePermission("MANAGE_USERS")
        if (permCheck is DomainResult.Failure) return permCheck
        if (requireResetPermission) {
            val resetCheck = actorSession.requirePermission("RESET_USER_PIN")
            if (resetCheck is DomainResult.Failure) return resetCheck
        }
        if (!allowRecoveryMode && actorSession.licenseState.subscriptionStatus == SubscriptionStatus.RECOVERY_MODE) {
            return DomainResult.Failure(
                code = ErrorCode.LICENSE_EXPIRED,
                safeMessage = "Perubahan akun kasir tidak tersedia saat Recovery Mode.",
                retryable = false
            )
        }
        return DomainResult.Success(Unit)
    }

    private suspend fun requireLiveActiveOwner(actorSession: SessionContext): DomainResult<AppUserEntity> {
        val tenantId = actorSession.tenantId.value
        val actor = tenantDao.getUser(tenantId, actorSession.userId.value)
        if (actor == null || actor.tenantId != tenantId || actor.role != UserRole.OWNER || actor.isActive != 1) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Akun pemilik tidak aktif atau tidak memiliki hak akses.",
                retryable = false
            )
        }
        return DomainResult.Success(actor)
    }

    private suspend fun requireCashierTarget(
        tenantId: String,
        targetUserId: String
    ): DomainResult<AppUserEntity> {
        val target = tenantDao.getUser(tenantId, targetUserId)
            ?: return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Akun kasir tidak ditemukan pada toko aktif.",
                retryable = false
            )
        if (target.tenantId != tenantId) {
            return DomainResult.Failure(
                code = ErrorCode.TENANT_MISMATCH,
                safeMessage = "Akun kasir tidak termasuk dalam toko aktif.",
                retryable = false
            )
        }
        if (target.role != UserRole.CASHIER) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Akun pemilik (OWNER) dilindungi dan tidak dapat diubah melalui modul ini.",
                retryable = false
            )
        }
        return DomainResult.Success(target)
    }

    private fun buildManagedCashierRecord(
        entity: AppUserEntity,
        overrides: List<UserPermissionOverride>,
        credential: UserCredentialEntity?
    ): ManagedCashierRecord {
        val effective = PermissionCatalog.CASHIER_ALLOWED_PERMISSIONS.toMutableSet()
        overrides.forEach { override ->
            if (override.tenantId.value != entity.tenantId || override.userId.value != entity.id) return@forEach
            val code = PermissionCatalog.normalize(override.permissionCode)
            if (!PermissionCatalog.CASHIER_ALLOWED_PERMISSIONS.contains(code)) return@forEach
            if (override.isAllowed) {
                effective.add(code)
            } else {
                effective.remove(code)
            }
        }
        return ManagedCashierRecord(
            user = AuthUserRecord(
                id = UserId(entity.id),
                tenantId = TenantId(entity.tenantId),
                displayName = entity.displayName,
                role = entity.role,
                isActive = entity.isActive == 1,
                createdAtEpochMillis = entity.createdAt,
                updatedAtEpochMillis = entity.updatedAt
            ),
            allowedPermissions = effective.toSet(),
            hasCredential = credential != null,
            failedAttempts = credential?.failedAttempts ?: 0,
            lockedUntilEpochMillis = credential?.lockedUntil
        )
    }

    private fun sanitizeAuditValue(raw: String): String =
        raw.trim().replace("|", "/").replace(";", ",").replace("\n", " ").replace("\r", " ")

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
            safeMessage = "Terlalu banyak percobaan PIN pemilik salah. Coba lagi dalam $durationText.",
            retryable = false
        )
    }

    private fun writeFailure(message: String): DomainResult.Failure = DomainResult.Failure(
        code = ErrorCode.DATABASE_WRITE_FAILED,
        safeMessage = message,
        retryable = true
    )
}

private fun UserPermissionEntity.toOverride(): UserPermissionOverride = UserPermissionOverride(
    tenantId = TenantId(tenantId),
    userId = UserId(userId),
    permissionCode = permissionCode,
    isAllowed = isAllowed == 1
)
