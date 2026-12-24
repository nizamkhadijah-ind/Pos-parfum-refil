package com.sumberbarokah.posparfumrefill.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Tabel aturan promosi T17 (docs/03-DATABASE-SCHEMA.md §8.3 — schema v9).
 * Tidak menggunakan Float/Double untuk nominal uang; nilai moneter/kuota disimpan sebagai INTEGER.
 */
@Entity(
    tableName = "promotion_rule",
    foreignKeys = [
        ForeignKey(
            entity = TenantEntity::class,
            parentColumns = ["id"],
            childColumns = ["tenant_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = AppUserEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "created_by"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "is_active", "starts_at"]),
        Index(value = ["tenant_id", "created_by"])
    ]
)
data class PromotionRuleEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "promotion_type") val promotionType: String,
    @ColumnInfo(name = "conditions_json") val conditionsJson: String,
    @ColumnInfo(name = "benefit_json") val benefitJson: String,
    @ColumnInfo(name = "priority", defaultValue = "0") val priority: Int = 0,
    @ColumnInfo(name = "stacking_policy", defaultValue = "'NON_STACKABLE'") val stackingPolicy: String = "NON_STACKABLE",
    @ColumnInfo(name = "quota") val quota: Int? = null,
    @ColumnInfo(name = "starts_at") val startsAt: Long,
    @ColumnInfo(name = "ends_at") val endsAt: Long? = null,
    @ColumnInfo(name = "is_active", defaultValue = "1") val isActive: Int = 1,
    @ColumnInfo(name = "created_by") val createdBy: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)

/**
 * Tabel snapshot penerapan promosi T17 pada transaksi settled (append-only).
 * Perubahan aturan promosi di masa depan tidak pernah mengubah histori ini.
 */
@Entity(
    tableName = "promotion_application",
    foreignKeys = [
        ForeignKey(
            entity = SaleTransactionEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "transaction_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = PromotionRuleEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "promotion_rule_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "transaction_id"]),
        Index(value = ["tenant_id", "transaction_id", "promotion_rule_id"], unique = true),
        Index(value = ["tenant_id", "promotion_rule_id", "customer_id"])
    ]
)
data class PromotionApplicationEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "transaction_id") val transactionId: String,
    @ColumnInfo(name = "promotion_rule_id") val promotionRuleId: String?,
    @ColumnInfo(name = "promotion_name_snapshot") val promotionNameSnapshot: String,
    @ColumnInfo(name = "type_snapshot") val typeSnapshot: String,
    @ColumnInfo(name = "conditions_snapshot") val conditionsSnapshot: String,
    @ColumnInfo(name = "benefit_snapshot") val benefitSnapshot: String,
    @ColumnInfo(name = "actual_discount", defaultValue = "0") val actualDiscount: Long = 0L,
    @ColumnInfo(name = "reward_reference") val rewardReference: String? = null,
    @ColumnInfo(name = "customer_id") val customerId: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long
)

/**
 * Konfigurasi loyalitas poin & program BISI per tenant (schema v9).
 * Default PRD: poin nonaktif sampai OWNER menetapkan rasio; masa berlaku NULL (tidak kedaluwarsa).
 * Program BISI default: 10 transaksi refill qualifying = 1x refill gratis.
 */
@Entity(
    tableName = "loyalty_config",
    foreignKeys = [
        ForeignKey(
            entity = TenantEntity::class,
            parentColumns = ["id"],
            childColumns = ["tenant_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ]
)
data class LoyaltyConfigEntity(
    @PrimaryKey
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "points_enabled", defaultValue = "0") val pointsEnabled: Int = 0,
    @ColumnInfo(name = "earn_spend_unit_rupiah", defaultValue = "10000") val earnSpendUnitRupiah: Long = 10_000L,
    @ColumnInfo(name = "points_per_spend_unit", defaultValue = "1") val pointsPerSpendUnit: Long = 1L,
    @ColumnInfo(name = "redeem_point_value_rupiah", defaultValue = "0") val redeemPointValueRupiah: Long = 0L,
    @ColumnInfo(name = "reward_catalog_label") val rewardCatalogLabel: String? = null,
    @ColumnInfo(name = "reward_points_cost", defaultValue = "0") val rewardPointsCost: Long = 0L,
    @ColumnInfo(name = "point_expiry_days") val pointExpiryDays: Int? = null,
    @ColumnInfo(name = "bisi_enabled", defaultValue = "1") val bisiEnabled: Int = 1,
    @ColumnInfo(name = "bisi_required_visits", defaultValue = "10") val bisiRequiredVisits: Int = 10,
    @ColumnInfo(name = "bisi_reward_label", defaultValue = "'Gratis 1x Refill (BISI)'") val bisiRewardLabel: String = "Gratis 1x Refill (BISI)",
    @ColumnInfo(name = "bisi_max_free_refill_ml") val bisiMaxFreeRefillMl: Int? = null,
    @ColumnInfo(name = "updated_by") val updatedBy: String? = null,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)

/**
 * Ledger append-only poin loyalitas (docs/03-DATABASE-SCHEMA.md §9.4 — schema v9).
 * Saldo poin SELALU dihitung dari SUM(points_delta), tidak pernah disimpan sebagai kolom mutable.
 */
@Entity(
    tableName = "loyalty_point_ledger",
    foreignKeys = [
        ForeignKey(
            entity = CustomerProfileEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "customer_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = SaleTransactionEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "transaction_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = AppUserEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "actor_user_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "idempotency_key"], unique = true),
        Index(value = ["tenant_id", "customer_id", "occurred_at"]),
        Index(value = ["tenant_id", "transaction_id"]),
        Index(value = ["tenant_id", "actor_user_id"])
    ]
)
data class LoyaltyPointLedgerEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "customer_id") val customerId: String,
    @ColumnInfo(name = "transaction_id") val transactionId: String? = null,
    @ColumnInfo(name = "movement_type") val movementType: String,
    @ColumnInfo(name = "points_delta") val pointsDelta: Long,
    @ColumnInfo(name = "reason") val reason: String,
    @ColumnInfo(name = "actor_user_id") val actorUserId: String,
    @ColumnInfo(name = "occurred_at") val occurredAt: Long,
    @ColumnInfo(name = "expires_at") val expiresAt: Long? = null,
    @ColumnInfo(name = "idempotency_key") val idempotencyKey: String
)

/**
 * Pencatatan kunjungan BISI qualifying per transaksi (docs/03-DATABASE-SCHEMA.md §9.5 — schema v9).
 * UNIQUE(tenant_id, transaction_id) menjamin 1 transaksi settled = tepat 1 kunjungan.
 */
@Entity(
    tableName = "loyalty_visit",
    foreignKeys = [
        ForeignKey(
            entity = CustomerProfileEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "customer_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = SaleTransactionEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "transaction_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "transaction_id"], unique = true),
        Index(value = ["tenant_id", "customer_id", "visit_status"])
    ]
)
data class LoyaltyVisitEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "customer_id") val customerId: String,
    @ColumnInfo(name = "transaction_id") val transactionId: String,
    @ColumnInfo(name = "visit_status") val visitStatus: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "reversed_at") val reversedAt: Long? = null,
    @ColumnInfo(name = "reversal_refund_id") val reversalRefundId: String? = null
)

/**
 * Ledger append-only hak reward BISI (terpisah dari poin loyalitas).
 * Saldo reward SELALU dihitung dari SUM(reward_delta).
 */
@Entity(
    tableName = "loyalty_reward_ledger",
    foreignKeys = [
        ForeignKey(
            entity = CustomerProfileEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "customer_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = SaleTransactionEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "source_transaction_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = AppUserEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "actor_user_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "idempotency_key"], unique = true),
        Index(value = ["tenant_id", "customer_id", "program_code", "occurred_at"]),
        Index(value = ["tenant_id", "source_transaction_id"]),
        Index(value = ["tenant_id", "actor_user_id"])
    ]
)
data class LoyaltyRewardLedgerEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "customer_id") val customerId: String,
    @ColumnInfo(name = "program_code", defaultValue = "'BISI'") val programCode: String = "BISI",
    @ColumnInfo(name = "reward_type") val rewardType: String,
    @ColumnInfo(name = "reward_delta") val rewardDelta: Long,
    @ColumnInfo(name = "reward_label_snapshot") val rewardLabelSnapshot: String,
    @ColumnInfo(name = "source_transaction_id") val sourceTransactionId: String? = null,
    @ColumnInfo(name = "source_refund_id") val sourceRefundId: String? = null,
    @ColumnInfo(name = "cycle_number") val cycleNumber: Int? = null,
    @ColumnInfo(name = "bisi_max_free_refill_ml_snapshot") val bisiMaxFreeRefillMlSnapshot: Int? = null,
    @ColumnInfo(name = "free_refill_ml_snapshot") val freeRefillMlSnapshot: Int? = null,
    @ColumnInfo(name = "total_refill_ml_snapshot") val totalRefillMlSnapshot: Int? = null,
    @ColumnInfo(name = "paid_excess_ml_snapshot") val paidExcessMlSnapshot: Int? = null,
    @ColumnInfo(name = "reason") val reason: String,
    @ColumnInfo(name = "actor_user_id") val actorUserId: String,
    @ColumnInfo(name = "occurred_at") val occurredAt: Long,
    @ColumnInfo(name = "idempotency_key") val idempotencyKey: String
)
