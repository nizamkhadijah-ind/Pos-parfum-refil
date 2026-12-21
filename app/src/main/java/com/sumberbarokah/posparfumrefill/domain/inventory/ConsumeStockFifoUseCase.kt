package com.sumberbarokah.posparfumrefill.domain.inventory

import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

/**
 * Menegakkan aturan otorisasi sesi dan izin berdasarkan jenis pergerakan stok keluar.
 * Tidak mempercayai tenant/user/role dari input UI.
 */
internal fun checkStockConsumptionSession(
    session: SessionContext,
    movementType: StockConsumptionMovementType
): DomainResult<Unit> {
    val authCheck = session.requireAuthenticated()
    if (authCheck is DomainResult.Failure) return authCheck

    val txAllowed = session.requireTransactionAllowed()
    if (txAllowed is DomainResult.Failure) return txAllowed

    return when (movementType) {
        StockConsumptionMovementType.SALE_OUT,
        StockConsumptionMovementType.REFILL_USE,
        StockConsumptionMovementType.WASH_USE -> {
            session.requirePermission(InventoryCostConstants.PERMISSION_CREATE_SALE)
        }

        StockConsumptionMovementType.ADJUSTMENT_OUT -> {
            val roleCheck = session.requireRole(UserRole.OWNER)
            if (roleCheck is DomainResult.Failure) return roleCheck
            session.requirePermission(InventoryCostConstants.PERMISSION_ADJUST_STOCK)
        }

        StockConsumptionMovementType.NON_SALE_OUT -> {
            val roleCheck = session.requireRole(UserRole.OWNER)
            if (roleCheck is DomainResult.Failure) return roleCheck
            session.requirePermission(InventoryCostConstants.PERMISSION_APPROVE_NON_SALE_STOCK_OUT)
        }
    }
}

/**
 * Menentukan apakah sesi aktor berhak melihat rincian harga modal dan HPP.
 */
internal fun canViewStockCost(session: SessionContext): Boolean =
    session.isAuthenticated &&
        session.role == UserRole.OWNER &&
        session.hasPermission(InventoryCostConstants.PERMISSION_VIEW_COST_PRICE)

/**
 * Use case konsumsi stok berbasis FIFO dan perhitungan HPP (T06 tahap 2).
 */
class ConsumeStockFifoUseCase(
    private val repository: StockConsumptionRepository
) {
    suspend fun execute(
        actorSession: SessionContext,
        input: ConsumeStockInput
    ): DomainResult<ConsumeStockResult> {
        val guard = checkStockConsumptionSession(actorSession, input.movementType)
        if (guard is DomainResult.Failure) return guard

        val validation = validateAndNormalizeConsumeStockInput(input)
        if (validation is DomainResult.Failure) return validation

        return repository.consumeStockFifo(actorSession, input)
    }
}
