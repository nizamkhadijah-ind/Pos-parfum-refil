package com.sumberbarokah.posparfumrefill.domain.checkout

import com.sumberbarokah.posparfumrefill.domain.discount.DiscountApplicationRecord
import com.sumberbarokah.posparfumrefill.domain.promotion.PromotionApplicationRecord
import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.Milliliter
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.RecipeId
import com.sumberbarokah.posparfumrefill.domain.model.RecipePercentage
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentLineInput
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentRecord
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

enum class CheckoutAttemptStatus {
    PROCESSING,
    NEEDS_VERIFICATION,
    SUCCEEDED,
    FAILED,
    CANCELLED;

    companion object {
        fun fromRaw(raw: String): CheckoutAttemptStatus? =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
    }
}

enum class SaleTransactionStatus {
    SETTLED,
    CANCELLED,
    REFUNDED,
    PARTIALLY_REFUNDED;

    companion object {
        fun fromRaw(raw: String): SaleTransactionStatus? =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
    }
}

enum class StockUsageApprovalStatus {
    PENDING,
    APPROVED,
    REJECTED;

    companion object {
        fun fromRaw(raw: String): StockUsageApprovalStatus? =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
    }
}

/**
 * Input domain untuk checkout atomik T09 (docs/05-API-CONTRACT.md 5.1).
 * Tenant, actor, dan permission berasal dari SessionContext.
 */
data class CheckoutCartInput(
    val cartId: String,
    val checkoutAttemptId: String,
    val selectedDiscountPolicyId: String? = null,
    val customerId: String? = null,
    val customerName: String? = null,
    val customerContact: String? = null,
    val payments: List<PaymentLineInput>,
    val redeemBisiReward: Boolean = false,
    val redeemBisiCartLineId: String? = null
)

data class CheckoutAttemptSummary(
    val id: String,
    val tenantId: TenantId,
    val cartId: String,
    val idempotencyKey: String,
    val payloadHash: String,
    val status: CheckoutAttemptStatus,
    val resultTransactionId: String?,
    val errorCode: String?,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long
)

/**
 * Snapshot komponen baris penjualan.
 * `costAmount` bernilai null (redacted) bila aktor tidak memiliki hak `VIEW_COST_PRICE`.
 */
data class SaleLineComponentSummary(
    val id: String,
    val saleLineId: String,
    val recipeId: RecipeId?,
    val recipeVersion: Int?,
    val inventoryItemId: InventoryItemId,
    val componentNameSnapshot: String,
    val percentageSnapshot: RecipePercentage,
    val quantityMl: Milliliter,
    val sellPricePerMlSnapshot: Rupiah,
    val billedAmount: Rupiah,
    val costAmount: Long?,
    val componentOrder: Int
)

/**
 * Ringkasan layanan gratis pada baris penjualan (cuci botol metanol).
 * `mlPerBottle`, `totalMl`, dan `costAmount` hanya diisi untuk sesi yang berhak (`OWNER` + `VIEW_COST_PRICE`),
 * dan selalu null/redacted untuk `CASHIER` atau tampilan pelanggan.
 */
data class SaleLineServiceSummary(
    val id: String,
    val saleLineId: String,
    val serviceCode: String,
    val serviceNameSnapshot: String,
    val bottleCount: Int,
    val servicePricePerBottle: Rupiah,
    val totalCharge: Rupiah,
    val customerDisplayLabel: String,
    val mlPerBottle: Int?,
    val totalMl: Int?,
    val costAmount: Long?
)

data class SaleLineSummary(
    val id: String,
    val transactionId: String,
    val sourceCartLineId: String,
    val lineOrder: Int,
    val itemType: SaleItemType,
    val productId: ProductId?,
    val itemNameSnapshot: String,
    val quantity: Int,
    val unitType: UnitType,
    val unitPriceSnapshot: Rupiah,
    val subtotal: Rupiah,
    val discountAllocated: Rupiah,
    val netTotal: Rupiah,
    val components: List<SaleLineComponentSummary> = emptyList(),
    val services: List<SaleLineServiceSummary> = emptyList()
)

data class SettledTransactionSummary(
    val transactionId: String,
    val tenantId: TenantId,
    val transactionNumber: String,
    val cartId: String,
    val checkoutAttemptId: String,
    val customerId: String? = null,
    val customerMemberNumberSnapshot: String? = null,
    val customerNameSnapshot: String,
    val customerContactSnapshot: String?,
    val cashierUserId: UserId,
    val cashierNameSnapshot: String,
    val storeNameSnapshot: String,
    val storeAddressSnapshot: String?,
    val storePhoneSnapshot: String?,
    val status: SaleTransactionStatus,
    val grossTotal: Rupiah,
    val discountTotal: Rupiah,
    val grandTotal: Rupiah,
    val settledAtEpochMillis: Long,
    val lines: List<SaleLineSummary>,
    val payments: List<PaymentRecord>,
    val discountApplication: DiscountApplicationRecord?,
    val isCostRedacted: Boolean,
    val isIdempotentReplay: Boolean = false,
    val promotionApplications: List<PromotionApplicationRecord> = emptyList(),
    val earnedLoyaltyPoints: Long = 0L,
    val bisiVisitRecorded: Boolean = false,
    val bisiRewardEarned: Boolean = false,
    val bisiRewardRedeemed: Boolean = false,
    val bisiMaxFreeRefillMlSnapshot: Int? = null,
    val bisiFreeRefillMl: Int? = null,
    val bisiPaidExcessMl: Int? = null
)

data class RequestStockUsageApprovalInput(
    val cartId: String,
    val cartLineId: String,
    val inventoryItemId: InventoryItemId,
    val requestedMl: Int,
    val reason: String? = null
)

data class DecideStockUsageApprovalInput(
    val approvalId: String,
    val approve: Boolean,
    val reason: String? = null
)

data class StockUsageApprovalRecord(
    val id: String,
    val tenantId: TenantId,
    val requestReference: String,
    val inventoryItemId: InventoryItemId,
    val requestedMl: Milliliter,
    val cashierUserId: UserId,
    val status: StockUsageApprovalStatus,
    val decidedBy: UserId?,
    val decidedAtEpochMillis: Long?,
    val reason: String?,
    val createdAtEpochMillis: Long
)

sealed interface CheckoutReconciliationOutcome {
    data class RecoveredSettledTransaction(
        val transaction: SettledTransactionSummary
    ) : CheckoutReconciliationOutcome

    data class RolledBackUncommittedAttempt(
        val attempt: CheckoutAttemptSummary,
        val cartRestoredToActive: Boolean
    ) : CheckoutReconciliationOutcome

    data object NothingToReconcile : CheckoutReconciliationOutcome
}

interface CheckoutRepository {
    suspend fun checkoutCart(
        session: SessionContext,
        input: CheckoutCartInput
    ): DomainResult<SettledTransactionSummary>

    suspend fun getOpenCheckoutAttemptForCart(
        session: SessionContext,
        cartId: String
    ): DomainResult<CheckoutAttemptSummary?>

    suspend fun reconcileCheckoutAttempt(
        session: SessionContext,
        checkoutAttemptId: String
    ): DomainResult<CheckoutReconciliationOutcome>

    suspend fun requestStockUsageApproval(
        session: SessionContext,
        input: RequestStockUsageApprovalInput
    ): DomainResult<StockUsageApprovalRecord>

    suspend fun decideStockUsageApproval(
        session: SessionContext,
        input: DecideStockUsageApprovalInput
    ): DomainResult<StockUsageApprovalRecord>

    suspend fun listPendingStockUsageApprovals(
        session: SessionContext
    ): DomainResult<List<StockUsageApprovalRecord>>
}
