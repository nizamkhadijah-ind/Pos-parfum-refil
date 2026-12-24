package com.sumberbarokah.posparfumrefill.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.sumberbarokah.posparfumrefill.data.local.entity.LoyaltyConfigEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LoyaltyPointLedgerEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LoyaltyRewardLedgerEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LoyaltyVisitEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PromotionApplicationEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PromotionRuleEntity

@Dao
interface PromotionLoyaltyDao {

    // ---------- Promotion Rules ----------

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPromotionRule(entity: PromotionRuleEntity)

    @Update
    suspend fun updatePromotionRule(entity: PromotionRuleEntity): Int

    @Query(
        """
        SELECT * FROM promotion_rule
        WHERE tenant_id = :tenantId AND id = :ruleId
        LIMIT 1
        """
    )
    suspend fun getPromotionRuleById(tenantId: String, ruleId: String): PromotionRuleEntity?

    @Query(
        """
        SELECT * FROM promotion_rule
        WHERE tenant_id = :tenantId
        ORDER BY is_active DESC, priority DESC, created_at DESC
        LIMIT :limit
        """
    )
    suspend fun listPromotionRules(tenantId: String, limit: Int = 200): List<PromotionRuleEntity>

    @Query(
        """
        SELECT * FROM promotion_rule
        WHERE tenant_id = :tenantId
          AND is_active = 1
          AND starts_at <= :nowEpochMillis
          AND (ends_at IS NULL OR ends_at >= :nowEpochMillis)
        ORDER BY priority DESC, id ASC
        """
    )
    suspend fun listActivePromotionRulesAt(
        tenantId: String,
        nowEpochMillis: Long
    ): List<PromotionRuleEntity>

    // ---------- Promotion Applications (Snapshots) ----------

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPromotionApplication(entity: PromotionApplicationEntity)

    @Query(
        """
        SELECT * FROM promotion_application
        WHERE tenant_id = :tenantId AND transaction_id = :transactionId
        ORDER BY created_at ASC, id ASC
        """
    )
    suspend fun getPromotionApplicationsByTransaction(
        tenantId: String,
        transactionId: String
    ): List<PromotionApplicationEntity>

    @Query(
        """
        SELECT COUNT(*) FROM promotion_application
        WHERE tenant_id = :tenantId AND promotion_rule_id = :ruleId
        """
    )
    suspend fun countPromotionUsageTotal(tenantId: String, ruleId: String): Int

    @Query(
        """
        SELECT COUNT(*) FROM promotion_application
        WHERE tenant_id = :tenantId AND promotion_rule_id = :ruleId AND customer_id = :customerId
        """
    )
    suspend fun countPromotionUsageForCustomer(
        tenantId: String,
        ruleId: String,
        customerId: String
    ): Int

    // ---------- Loyalty Config ----------

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLoyaltyConfig(entity: LoyaltyConfigEntity)

    @Query(
        """
        SELECT * FROM loyalty_config
        WHERE tenant_id = :tenantId
        LIMIT 1
        """
    )
    suspend fun getLoyaltyConfig(tenantId: String): LoyaltyConfigEntity?

    // ---------- Loyalty Point Ledger (Append-Only) ----------

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPointLedgerIgnore(entity: LoyaltyPointLedgerEntity): Long

    @Query(
        """
        SELECT * FROM loyalty_point_ledger
        WHERE tenant_id = :tenantId AND idempotency_key = :idempotencyKey
        LIMIT 1
        """
    )
    suspend fun getPointLedgerByIdempotencyKey(
        tenantId: String,
        idempotencyKey: String
    ): LoyaltyPointLedgerEntity?

    @Query(
        """
        SELECT COALESCE(SUM(points_delta), 0) FROM loyalty_point_ledger
        WHERE tenant_id = :tenantId AND customer_id = :customerId
        """
    )
    suspend fun getPointBalance(tenantId: String, customerId: String): Long

    @Query(
        """
        SELECT COALESCE(SUM(points_delta), 0) FROM loyalty_point_ledger
        WHERE tenant_id = :tenantId
          AND customer_id = :customerId
          AND transaction_id = :transactionId
          AND movement_type = 'EARN'
        """
    )
    suspend fun getEarnedPointsForTransaction(
        tenantId: String,
        customerId: String,
        transactionId: String
    ): Long

    @Query(
        """
        SELECT COALESCE(SUM(-points_delta), 0) FROM loyalty_point_ledger
        WHERE tenant_id = :tenantId
          AND customer_id = :customerId
          AND transaction_id = :transactionId
          AND movement_type = 'REFUND_REVERSAL'
        """
    )
    suspend fun getReversedPointsForTransaction(
        tenantId: String,
        customerId: String,
        transactionId: String
    ): Long

    @Query(
        """
        SELECT * FROM loyalty_point_ledger
        WHERE tenant_id = :tenantId AND customer_id = :customerId
        ORDER BY occurred_at DESC, rowid DESC
        LIMIT :limit
        """
    )
    suspend fun listPointLedger(
        tenantId: String,
        customerId: String,
        limit: Int = 100
    ): List<LoyaltyPointLedgerEntity>

    // ---------- Loyalty Visit (BISI) ----------

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertVisitIgnore(entity: LoyaltyVisitEntity): Long

    @Query(
        """
        SELECT * FROM loyalty_visit
        WHERE tenant_id = :tenantId AND transaction_id = :transactionId
        LIMIT 1
        """
    )
    suspend fun getVisitByTransaction(
        tenantId: String,
        transactionId: String
    ): LoyaltyVisitEntity?

    @Query(
        """
        SELECT COUNT(*) FROM loyalty_visit
        WHERE tenant_id = :tenantId AND customer_id = :customerId AND visit_status = 'ACTIVE'
        """
    )
    suspend fun countActiveVisits(tenantId: String, customerId: String): Int

    @Query(
        """
        SELECT * FROM loyalty_visit
        WHERE tenant_id = :tenantId AND customer_id = :customerId
        ORDER BY created_at DESC, rowid DESC
        LIMIT :limit
        """
    )
    suspend fun listVisits(
        tenantId: String,
        customerId: String,
        limit: Int = 100
    ): List<LoyaltyVisitEntity>

    @Query(
        """
        UPDATE loyalty_visit
        SET visit_status = 'REVERSED',
            reversed_at = :reversedAt,
            reversal_refund_id = :refundId
        WHERE tenant_id = :tenantId
          AND transaction_id = :transactionId
          AND visit_status = 'ACTIVE'
        """
    )
    suspend fun reverseVisitForRefund(
        tenantId: String,
        transactionId: String,
        reversedAt: Long,
        refundId: String
    ): Int

    // ---------- Loyalty Reward Ledger (BISI, Append-Only) ----------

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRewardLedgerIgnore(entity: LoyaltyRewardLedgerEntity): Long

    @Query(
        """
        SELECT * FROM loyalty_reward_ledger
        WHERE tenant_id = :tenantId AND idempotency_key = :idempotencyKey
        LIMIT 1
        """
    )
    suspend fun getRewardLedgerByIdempotencyKey(
        tenantId: String,
        idempotencyKey: String
    ): LoyaltyRewardLedgerEntity?

    @Query(
        """
        SELECT COALESCE(SUM(reward_delta), 0) FROM loyalty_reward_ledger
        WHERE tenant_id = :tenantId AND customer_id = :customerId AND program_code = :programCode
        """
    )
    suspend fun getRewardBalance(
        tenantId: String,
        customerId: String,
        programCode: String = "BISI"
    ): Long

    @Query(
        """
        SELECT COALESCE(SUM(
            CASE
                WHEN reward_type = 'EARN' THEN reward_delta
                WHEN reward_type = 'REFUND_REVERSAL' THEN reward_delta
                ELSE 0
            END
        ), 0)
        FROM loyalty_reward_ledger
        WHERE tenant_id = :tenantId AND customer_id = :customerId AND program_code = :programCode
        """
    )
    suspend fun getNetEarnedRewards(
        tenantId: String,
        customerId: String,
        programCode: String = "BISI"
    ): Long

    @Query(
        """
        SELECT * FROM loyalty_reward_ledger
        WHERE tenant_id = :tenantId AND customer_id = :customerId AND program_code = :programCode
        ORDER BY occurred_at DESC, rowid DESC
        LIMIT :limit
        """
    )
    suspend fun listRewardLedger(
        tenantId: String,
        customerId: String,
        programCode: String = "BISI",
        limit: Int = 100
    ): List<LoyaltyRewardLedgerEntity>

    @Query(
        """
        SELECT * FROM loyalty_reward_ledger
        WHERE tenant_id = :tenantId
          AND customer_id = :customerId
          AND program_code = :programCode
          AND reward_type = 'EARN'
        ORDER BY occurred_at DESC, rowid DESC
        LIMIT 1
        """
    )
    suspend fun getLatestEarnedReward(
        tenantId: String,
        customerId: String,
        programCode: String = "BISI"
    ): LoyaltyRewardLedgerEntity?

    @Query(
        """
        SELECT * FROM loyalty_reward_ledger
        WHERE tenant_id = :tenantId
          AND source_transaction_id = :transactionId
          AND reward_type = 'REDEEM'
        ORDER BY occurred_at DESC, rowid DESC
        LIMIT 1
        """
    )
    suspend fun getRedeemedRewardByTransaction(
        tenantId: String,
        transactionId: String
    ): LoyaltyRewardLedgerEntity?
}
