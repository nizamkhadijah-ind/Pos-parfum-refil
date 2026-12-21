package com.sumberbarokah.posparfumrefill.domain.inventory

import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

internal fun checkInventoryReadOwnerSession(
    session: SessionContext,
    requireManagePurchases: Boolean = false
): DomainResult<Unit> {
    val authCheck = session.requireAuthenticated()
    if (authCheck is DomainResult.Failure) return authCheck
    val roleCheck = session.requireRole(UserRole.OWNER)
    if (roleCheck is DomainResult.Failure) return roleCheck
    val costPerm = session.requirePermission(InventoryCostConstants.PERMISSION_VIEW_COST_PRICE)
    if (costPerm is DomainResult.Failure) return costPerm
    if (requireManagePurchases) {
        val purchasePerm = session.requirePermission(InventoryCostConstants.PERMISSION_MANAGE_PURCHASES)
        if (purchasePerm is DomainResult.Failure) return purchasePerm
    }
    return DomainResult.Success(Unit)
}

class ListSuppliersUseCase(
    private val repository: InventoryReadRepository
) {
    suspend fun execute(actorSession: SessionContext): DomainResult<List<SupplierSummary>> {
        val guard = checkInventoryReadOwnerSession(actorSession, requireManagePurchases = true)
        if (guard is DomainResult.Failure) return guard
        return repository.listSuppliers(actorSession)
    }
}

class ListPurchasesUseCase(
    private val repository: InventoryReadRepository
) {
    suspend fun execute(actorSession: SessionContext): DomainResult<List<PurchaseListItem>> {
        val guard = checkInventoryReadOwnerSession(actorSession, requireManagePurchases = true)
        if (guard is DomainResult.Failure) return guard
        return repository.listPurchases(actorSession)
    }
}

class GetPurchaseDetailUseCase(
    private val repository: InventoryReadRepository
) {
    suspend fun execute(
        actorSession: SessionContext,
        purchaseId: String
    ): DomainResult<PurchaseDetailResult> {
        val guard = checkInventoryReadOwnerSession(actorSession, requireManagePurchases = true)
        if (guard is DomainResult.Failure) return guard

        val cleanId = purchaseId.trim()
        if (cleanId.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "ID nota pembelian wajib diisi.",
                fieldErrors = mapOf("purchase_id" to FieldValidationCode.REQUIRED),
                retryable = false
            )
        }
        return repository.getPurchaseDetail(actorSession, cleanId)
    }
}

class GetInventoryBalancesUseCase(
    private val repository: InventoryReadRepository
) {
    suspend fun execute(
        actorSession: SessionContext,
        includeInactiveItems: Boolean = true
    ): DomainResult<List<InventoryBalanceSummary>> {
        val guard = checkInventoryReadOwnerSession(actorSession, requireManagePurchases = false)
        if (guard is DomainResult.Failure) return guard
        return repository.getInventoryBalances(actorSession, includeInactiveItems)
    }
}

class GetInventoryLedgerUseCase(
    private val repository: InventoryReadRepository
) {
    suspend fun execute(
        actorSession: SessionContext,
        inventoryItemId: String? = null,
        limit: Int = 200
    ): DomainResult<List<InventoryLedgerEntryView>> {
        val guard = checkInventoryReadOwnerSession(actorSession, requireManagePurchases = false)
        if (guard is DomainResult.Failure) return guard

        val cleanItemId = inventoryItemId?.let { raw ->
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Filter item inventori tidak boleh kosong.",
                    fieldErrors = mapOf("inventory_item_id" to FieldValidationCode.REQUIRED),
                    retryable = false
                )
            }
            trimmed
        }
        if (limit <= 0 || limit > 1000) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Batas baris ledger tidak valid.",
                fieldErrors = mapOf("limit" to FieldValidationCode.OUT_OF_RANGE),
                retryable = false
            )
        }
        return repository.getInventoryLedger(actorSession, cleanItemId, limit)
    }
}
