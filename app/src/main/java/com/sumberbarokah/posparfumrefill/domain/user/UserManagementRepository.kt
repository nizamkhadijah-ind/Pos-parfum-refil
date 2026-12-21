package com.sumberbarokah.posparfumrefill.domain.user

import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

/**
 * Kontrak repository pengelolaan akun KASIR oleh OWNER (T05-USER-01).
 * Seluruh operasi bersifat offline pada Room terenkripsi tanpa penghapusan permanen.
 */
interface UserManagementRepository {
    suspend fun listCashiers(actorSession: SessionContext): DomainResult<List<ManagedCashierRecord>>

    suspend fun createCashier(
        actorSession: SessionContext,
        input: CreateCashierInput
    ): DomainResult<ManagedCashierRecord>

    suspend fun updateCashierDisplayName(
        actorSession: SessionContext,
        input: UpdateCashierNameInput
    ): DomainResult<ManagedCashierRecord>

    suspend fun setCashierActive(
        actorSession: SessionContext,
        input: SetCashierActiveInput
    ): DomainResult<ManagedCashierRecord>

    suspend fun resetCashierPin(
        actorSession: SessionContext,
        input: ResetCashierPinInput
    ): DomainResult<ManagedCashierRecord>

    suspend fun updateCashierPermissions(
        actorSession: SessionContext,
        input: UpdateCashierPermissionsInput
    ): DomainResult<ManagedCashierRecord>
}
