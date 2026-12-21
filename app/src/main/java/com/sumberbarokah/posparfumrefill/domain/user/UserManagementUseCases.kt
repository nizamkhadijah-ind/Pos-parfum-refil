package com.sumberbarokah.posparfumrefill.domain.user

import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

private const val MAX_DISPLAY_NAME_LENGTH = 80
private const val MIN_PIN_LENGTH = 6

private fun requireOwnerUserManagementAccess(
    session: SessionContext,
    requireResetPinPermission: Boolean = false,
    allowInRecoveryMode: Boolean = false
): DomainResult<Unit> {
    val authCheck = session.requireAuthenticated()
    if (authCheck is DomainResult.Failure) return authCheck

    val roleCheck = session.requireRole(UserRole.OWNER)
    if (roleCheck is DomainResult.Failure) return roleCheck

    val manageCheck = session.requirePermission("MANAGE_USERS")
    if (manageCheck is DomainResult.Failure) return manageCheck

    if (requireResetPinPermission) {
        val resetCheck = session.requirePermission("RESET_USER_PIN")
        if (resetCheck is DomainResult.Failure) return resetCheck
    }

    if (!allowInRecoveryMode && session.licenseState.subscriptionStatus == SubscriptionStatus.RECOVERY_MODE) {
        return DomainResult.Failure(
            code = ErrorCode.LICENSE_EXPIRED,
            safeMessage = "Perubahan akun kasir tidak tersedia saat Recovery Mode.",
            retryable = false
        )
    }

    return DomainResult.Success(Unit)
}

internal fun validateCashierDisplayName(rawName: String): DomainResult<String> {
    val trimmed = rawName.trim()
    if (trimmed.isEmpty()) {
        return DomainResult.Failure(
            code = ErrorCode.FIELD_REQUIRED,
            safeMessage = "Nama tampilan kasir wajib diisi.",
            fieldErrors = mapOf("display_name" to FieldValidationCode.REQUIRED),
            retryable = false
        )
    }
    if (trimmed.length > MAX_DISPLAY_NAME_LENGTH) {
        return DomainResult.Failure(
            code = ErrorCode.VALIDATION_ERROR,
            safeMessage = "Nama tampilan maksimal $MAX_DISPLAY_NAME_LENGTH karakter.",
            fieldErrors = mapOf("display_name" to FieldValidationCode.OUT_OF_RANGE),
            retryable = false
        )
    }
    return DomainResult.Success(trimmed)
}

internal fun validatePinInput(pin: CharArray, fieldKey: String, label: String): DomainResult<Unit> {
    if (pin.size < MIN_PIN_LENGTH) {
        return DomainResult.Failure(
            code = ErrorCode.VALIDATION_ERROR,
            safeMessage = "$label minimal harus terdiri dari $MIN_PIN_LENGTH digit angka.",
            fieldErrors = mapOf(fieldKey to FieldValidationCode.OUT_OF_RANGE),
            retryable = false
        )
    }
    if (pin.any { !it.isDigit() }) {
        return DomainResult.Failure(
            code = ErrorCode.VALIDATION_ERROR,
            safeMessage = "$label hanya boleh berisi angka.",
            fieldErrors = mapOf(fieldKey to FieldValidationCode.MUST_BE_INTEGER),
            retryable = false
        )
    }
    return DomainResult.Success(Unit)
}

internal fun validateCashierPermissions(requestedCodes: Set<String>): DomainResult<Set<String>> {
    val normalized = requestedCodes.mapTo(linkedSetOf()) { PermissionCatalog.normalize(it) }
    val forbidden = normalized.filter { !PermissionCatalog.CASHIER_ALLOWED_PERMISSIONS.contains(it) }
    if (forbidden.isNotEmpty()) {
        val containsOwnerOnly = forbidden.any { PermissionCatalog.isOwnerOnly(it) }
        return DomainResult.Failure(
            code = ErrorCode.PERMISSION_DENIED,
            safeMessage = if (containsOwnerOnly) {
                "Hak khusus pemilik toko tidak dapat diberikan kepada akun kasir."
            } else {
                "Terdapat izin tidak dikenal yang tidak boleh diberikan kepada akun kasir."
            },
            fieldErrors = mapOf("permissions" to FieldValidationCode.OUT_OF_RANGE),
            retryable = false
        )
    }
    return DomainResult.Success(normalized)
}

class ListCashierAccountsUseCase(
    private val repository: UserManagementRepository
) {
    suspend fun execute(session: SessionContext): DomainResult<List<ManagedCashierRecord>> {
        val access = requireOwnerUserManagementAccess(session, allowInRecoveryMode = true)
        if (access is DomainResult.Failure) return access
        return repository.listCashiers(session)
    }
}

class CreateCashierAccountUseCase(
    private val repository: UserManagementRepository
) {
    suspend fun execute(
        session: SessionContext,
        input: CreateCashierInput
    ): DomainResult<ManagedCashierRecord> {
        val access = requireOwnerUserManagementAccess(session)
        if (access is DomainResult.Failure) return access

        val nameCheck = validateCashierDisplayName(input.displayName)
        if (nameCheck is DomainResult.Failure) return nameCheck

        val pinCopy = input.pinCharsCopy()
        return try {
            val pinCheck = validatePinInput(pinCopy, "pin", "PIN kasir")
            if (pinCheck is DomainResult.Failure) return pinCheck

            val permCheck = validateCashierPermissions(input.initialAllowedPermissions)
            if (permCheck is DomainResult.Failure) return permCheck

            val sanitized = CreateCashierInput(
                displayName = (nameCheck as DomainResult.Success).data,
                pin = pinCopy,
                initialAllowedPermissions = (permCheck as DomainResult.Success).data
            )
            try {
                repository.createCashier(session, sanitized)
            } finally {
                sanitized.clearSensitive()
            }
        } finally {
            pinCopy.fill('\u0000')
        }
    }
}

class UpdateCashierDisplayNameUseCase(
    private val repository: UserManagementRepository
) {
    suspend fun execute(
        session: SessionContext,
        input: UpdateCashierNameInput
    ): DomainResult<ManagedCashierRecord> {
        val access = requireOwnerUserManagementAccess(session)
        if (access is DomainResult.Failure) return access

        val nameCheck = validateCashierDisplayName(input.displayName)
        if (nameCheck is DomainResult.Failure) return nameCheck

        return repository.updateCashierDisplayName(
            actorSession = session,
            input = input.copy(displayName = (nameCheck as DomainResult.Success).data)
        )
    }
}

class SetCashierActiveStatusUseCase(
    private val repository: UserManagementRepository
) {
    suspend fun execute(
        session: SessionContext,
        input: SetCashierActiveInput
    ): DomainResult<ManagedCashierRecord> {
        val access = requireOwnerUserManagementAccess(session)
        if (access is DomainResult.Failure) return access

        return repository.setCashierActive(session, input)
    }
}

class ResetCashierPinUseCase(
    private val repository: UserManagementRepository
) {
    suspend fun execute(
        session: SessionContext,
        input: ResetCashierPinInput
    ): DomainResult<ManagedCashierRecord> {
        val access = requireOwnerUserManagementAccess(
            session = session,
            requireResetPinPermission = true
        )
        if (access is DomainResult.Failure) return access

        val ownerPinCopy = input.ownerPinCharsCopy()
        val newPinCopy = input.newCashierPinCharsCopy()
        return try {
            val ownerPinCheck = validatePinInput(ownerPinCopy, "owner_pin", "PIN pemilik")
            if (ownerPinCheck is DomainResult.Failure) return ownerPinCheck

            val newPinCheck = validatePinInput(newPinCopy, "new_pin", "PIN baru kasir")
            if (newPinCheck is DomainResult.Failure) return newPinCheck

            repository.resetCashierPin(session, input)
        } finally {
            ownerPinCopy.fill('\u0000')
            newPinCopy.fill('\u0000')
        }
    }
}

class UpdateCashierPermissionsUseCase(
    private val repository: UserManagementRepository
) {
    suspend fun execute(
        session: SessionContext,
        input: UpdateCashierPermissionsInput
    ): DomainResult<ManagedCashierRecord> {
        val access = requireOwnerUserManagementAccess(session)
        if (access is DomainResult.Failure) return access

        val permCheck = validateCashierPermissions(input.allowedPermissions)
        if (permCheck is DomainResult.Failure) return permCheck

        return repository.updateCashierPermissions(
            actorSession = session,
            input = input.copy(allowedPermissions = (permCheck as DomainResult.Success).data)
        )
    }
}
