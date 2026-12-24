package com.sumberbarokah.posparfumrefill.domain.loyalty

import com.sumberbarokah.posparfumrefill.domain.model.TenantId

enum class LoyaltyPointMovementType(val displayLabel: String) {
    EARN("Perolehan Transaksi"),
    REDEEM("Penukaran Poin"),
    REFUND_REVERSAL("Pembalikan Refund"),
    MANUAL_ADJUSTMENT("Penyesuaian Manual"),
    EXPIRY("Kedaluwarsa");

    companion object {
        fun fromRaw(raw: String): LoyaltyPointMovementType? =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
    }
}

enum class LoyaltyVisitStatus(val displayLabel: String) {
    ACTIVE("Aktif"),
    REVERSED("Dibatalkan (Refund)");

    companion object {
        fun fromRaw(raw: String): LoyaltyVisitStatus? =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
    }
}

enum class LoyaltyRewardType(val displayLabel: String) {
    EARN("Hak Reward Tercapai"),
    REDEEM("Reward Ditukar"),
    REFUND_REVERSAL("Pembalikan Reward (Refund)");

    companion object {
        fun fromRaw(raw: String): LoyaltyRewardType? =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
    }
}

/**
 * Konfigurasi loyalitas poin & program BISI per tenant.
 * Default PRD: poin nonaktif hingga OWNER mengatur rasio; masa berlaku null (tidak kedaluwarsa).
 * Program BISI default: 10 transaksi refill qualifying = 1x refill gratis.
 */
data class LoyaltyConfigRecord(
    val tenantId: TenantId,
    val pointsEnabled: Boolean = false,
    val earnSpendUnitRupiah: Long = 10_000L,
    val pointsPerSpendUnit: Long = 1L,
    val redeemPointValueRupiah: Long = 0L,
    val rewardCatalogLabel: String? = null,
    val rewardPointsCost: Long = 0L,
    val pointExpiryDays: Int? = null,
    val bisiEnabled: Boolean = true,
    val bisiRequiredVisits: Int = DEFAULT_BISI_REQUIRED_VISITS,
    val bisiRewardLabel: String = DEFAULT_BISI_REWARD_LABEL,
    val bisiMaxFreeRefillMl: Int? = null,
    val updatedBy: String? = null,
    val updatedAtEpochMillis: Long = 0L
) {
    companion object {
        const val PROGRAM_CODE_BISI = "BISI"
        const val DEFAULT_BISI_REQUIRED_VISITS = 10
        const val DEFAULT_BISI_REWARD_LABEL = "Gratis 1x Refill (BISI)"

        fun defaultFor(tenantId: TenantId, nowEpochMillis: Long = 0L): LoyaltyConfigRecord =
            LoyaltyConfigRecord(
                tenantId = tenantId,
                pointsEnabled = false,
                earnSpendUnitRupiah = 10_000L,
                pointsPerSpendUnit = 1L,
                redeemPointValueRupiah = 0L,
                rewardCatalogLabel = null,
                rewardPointsCost = 0L,
                pointExpiryDays = null,
                bisiEnabled = true,
                bisiRequiredVisits = DEFAULT_BISI_REQUIRED_VISITS,
                bisiRewardLabel = DEFAULT_BISI_REWARD_LABEL,
                bisiMaxFreeRefillMl = null,
                updatedBy = null,
                updatedAtEpochMillis = nowEpochMillis
            )
    }
}

data class LoyaltyPointLedgerRecord(
    val id: String,
    val tenantId: TenantId,
    val customerId: String,
    val transactionId: String?,
    val movementType: LoyaltyPointMovementType,
    val pointsDelta: Long,
    val reason: String,
    val actorUserId: String,
    val occurredAtEpochMillis: Long,
    val expiresAtEpochMillis: Long?,
    val idempotencyKey: String
)

data class LoyaltyVisitRecord(
    val id: String,
    val tenantId: TenantId,
    val customerId: String,
    val transactionId: String,
    val visitStatus: LoyaltyVisitStatus,
    val createdAtEpochMillis: Long,
    val reversedAtEpochMillis: Long?,
    val reversalRefundId: String?
)

data class LoyaltyRewardLedgerRecord(
    val id: String,
    val tenantId: TenantId,
    val customerId: String,
    val programCode: String,
    val rewardType: LoyaltyRewardType,
    val rewardDelta: Long,
    val rewardLabelSnapshot: String,
    val sourceTransactionId: String?,
    val sourceRefundId: String?,
    val cycleNumber: Int?,
    val bisiMaxFreeRefillMlSnapshot: Int? = null,
    val freeRefillMlSnapshot: Int? = null,
    val totalRefillMlSnapshot: Int? = null,
    val paidExcessMlSnapshot: Int? = null,
    val reason: String,
    val actorUserId: String,
    val occurredAtEpochMillis: Long,
    val idempotencyKey: String
)

/**
 * Ringkasan saldo & histori loyalitas pelanggan (semua saldo dihitung dari ledger append-only).
 */
data class CustomerLoyaltySummary(
    val customerId: String,
    val config: LoyaltyConfigRecord,
    val pointBalance: Long,
    val activeBisiVisits: Int,
    val bisiCycleProgress: Int,
    val bisiRequiredVisits: Int,
    val bisiRewardBalance: Long,
    val pointHistory: List<LoyaltyPointLedgerRecord>,
    val visitHistory: List<LoyaltyVisitRecord>,
    val rewardHistory: List<LoyaltyRewardLedgerRecord>
)

data class UpdateLoyaltyConfigInput(
    val pointsEnabled: Boolean,
    val earnSpendUnitRupiah: Long,
    val pointsPerSpendUnit: Long,
    val redeemPointValueRupiah: Long,
    val rewardCatalogLabel: String?,
    val rewardPointsCost: Long,
    val pointExpiryDays: Int?,
    val bisiEnabled: Boolean,
    val bisiRequiredVisits: Int = LoyaltyConfigRecord.DEFAULT_BISI_REQUIRED_VISITS,
    val bisiRewardLabel: String = LoyaltyConfigRecord.DEFAULT_BISI_REWARD_LABEL,
    val bisiMaxFreeRefillMl: Int? = null
)

data class ManualPointAdjustmentInput(
    val customerId: String,
    val pointsDelta: Long,
    val reason: String,
    val idempotencyKey: String
)

data class RedeemPointsInput(
    val customerId: String,
    val pointsToRedeem: Long,
    val rewardLabel: String,
    val idempotencyKey: String
)

data class RedeemBisiRewardInput(
    val customerId: String,
    val reason: String,
    val idempotencyKey: String,
    val sourceTransactionId: String? = null,
    val requestedRefillMl: Int? = null
)
