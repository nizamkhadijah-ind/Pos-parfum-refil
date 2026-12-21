package com.sumberbarokah.posparfumrefill.domain.inventory

import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

/**
 * Menegakkan otorisasi OWNER untuk penyesuaian stok:
 * - Sesi terautentikasi & transaksi lisensi aktif (`DEMO`/`ACTIVE`, bebas clock anomaly)
 * - Peran wajib `OWNER`
 * - Memiliki izin `ADJUST_STOCK`
 */
internal fun checkStockAdjustmentOwnerSession(session: SessionContext): DomainResult<Unit> {
    val authCheck = session.requireAuthenticated()
    if (authCheck is DomainResult.Failure) return authCheck

    val txAllowed = session.requireTransactionAllowed()
    if (txAllowed is DomainResult.Failure) return txAllowed

    val roleCheck = session.requireRole(UserRole.OWNER)
    if (roleCheck is DomainResult.Failure) return roleCheck

    return session.requirePermission(InventoryCostConstants.PERMISSION_ADJUST_STOCK)
}

/**
 * Use case pencatatan penyesuaian stok OWNER (`IN` maupun `OUT`) secara atomik dan idempotent.
 */
class CreateStockAdjustmentUseCase(
    private val repository: StockAdjustmentRepository
) {
    suspend fun execute(
        actorSession: SessionContext,
        input: CreateStockAdjustmentInput
    ): DomainResult<CreateStockAdjustmentResult> {
        val guard = checkStockAdjustmentOwnerSession(actorSession)
        if (guard is DomainResult.Failure) return guard

        val validation = StockAdjustmentCalculator.validateAndNormalizeCreateInput(input)
        if (validation is DomainResult.Failure) return validation

        return repository.createStockAdjustment(actorSession, input)
    }
}

/**
 * Use case pembacaan histori penyesuaian stok OWNER (keseluruhan toko atau per item inventori).
 */
class GetStockAdjustmentHistoryUseCase(
    private val repository: StockAdjustmentRepository
) {
    suspend fun execute(
        actorSession: SessionContext,
        inventoryItemId: String? = null
    ): DomainResult<StockAdjustmentHistoryResult> {
        val guard = checkStockAdjustmentOwnerSession(actorSession)
        if (guard is DomainResult.Failure) return guard

        val cleanItemId = inventoryItemId?.let { raw ->
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "ID item inventori filter tidak boleh kosong.",
                    fieldErrors = mapOf("inventory_item_id" to FieldValidationCode.REQUIRED),
                    retryable = false
                )
            }
            trimmed
        }

        return repository.getStockAdjustmentHistory(actorSession, cleanItemId)
    }
}
