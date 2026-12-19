package com.aistudio.posparfum.domain.auth

import com.aistudio.posparfum.domain.model.DeviceId
import com.aistudio.posparfum.domain.model.TenantId
import com.aistudio.posparfum.domain.model.UserId
import com.aistudio.posparfum.domain.model.UserRole
import com.aistudio.posparfum.domain.result.DomainResult
import com.aistudio.posparfum.domain.session.SessionContext

/**
 * Kontrak repository autentikasi, credential PIN, manajemen status aktif akun,
 * resolusi permission, dan validasi konteks sesi tenant.
 */
interface AuthRepository {
    suspend fun authenticate(
        userId: UserId,
        pin: CharArray,
        context: VerifiedAuthContext
    ): DomainResult<SessionContext>

    suspend fun createCredential(
        actorSession: SessionContext,
        targetTenantId: TenantId,
        targetUserId: UserId,
        pin: CharArray
    ): DomainResult<UserCredentialRecord>

    suspend fun changeOwnerPin(
        actorSession: SessionContext,
        currentPin: CharArray,
        newPin: CharArray
    ): DomainResult<UserCredentialRecord>

    suspend fun bootstrapOwnerCredential(
        proof: BootstrapAuthorizationProof,
        pin: CharArray
    ): DomainResult<UserCredentialRecord>

    suspend fun setUserActive(
        actorSession: SessionContext,
        targetUserId: UserId,
        isActive: Boolean
    ): DomainResult<AuthUserRecord>

    fun resolveEffectivePermissions(
        role: UserRole,
        overrides: List<UserPermissionOverride>,
        tenantId: TenantId,
        userId: UserId
    ): Set<String>

    fun validateSessionContext(
        session: SessionContext,
        expectedTenantId: TenantId,
        expectedDeviceId: DeviceId
    ): DomainResult<SessionContext>
}
