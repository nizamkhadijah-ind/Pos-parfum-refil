package com.sumberbarokah.posparfumrefill.domain.promotion

import com.sumberbarokah.posparfumrefill.domain.loyalty.CustomerLoyaltySummary
import com.sumberbarokah.posparfumrefill.domain.loyalty.LoyaltyConfigRecord
import com.sumberbarokah.posparfumrefill.domain.loyalty.LoyaltyPointLedgerRecord
import com.sumberbarokah.posparfumrefill.domain.loyalty.LoyaltyRewardLedgerRecord
import com.sumberbarokah.posparfumrefill.domain.loyalty.ManualPointAdjustmentInput
import com.sumberbarokah.posparfumrefill.domain.loyalty.RedeemBisiRewardInput
import com.sumberbarokah.posparfumrefill.domain.loyalty.RedeemPointsInput
import com.sumberbarokah.posparfumrefill.domain.loyalty.UpdateLoyaltyConfigInput
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

interface PromotionLoyaltyRepository {
    suspend fun listPromotionRules(
        session: SessionContext
    ): DomainResult<List<PromotionRuleRecord>>

    suspend fun savePromotionRule(
        session: SessionContext,
        input: SavePromotionRuleInput
    ): DomainResult<PromotionRuleRecord>

    suspend fun setPromotionRuleActive(
        session: SessionContext,
        ruleId: String,
        isActive: Boolean
    ): DomainResult<PromotionRuleRecord>

    suspend fun getLoyaltyConfig(
        session: SessionContext
    ): DomainResult<LoyaltyConfigRecord>

    suspend fun updateLoyaltyConfig(
        session: SessionContext,
        input: UpdateLoyaltyConfigInput
    ): DomainResult<LoyaltyConfigRecord>

    suspend fun getCustomerLoyaltySummary(
        session: SessionContext,
        customerId: String
    ): DomainResult<CustomerLoyaltySummary>

    suspend fun adjustLoyaltyPoints(
        session: SessionContext,
        input: ManualPointAdjustmentInput
    ): DomainResult<LoyaltyPointLedgerRecord>

    suspend fun redeemLoyaltyPoints(
        session: SessionContext,
        input: RedeemPointsInput
    ): DomainResult<LoyaltyPointLedgerRecord>

    suspend fun redeemBisiReward(
        session: SessionContext,
        input: RedeemBisiRewardInput
    ): DomainResult<LoyaltyRewardLedgerRecord>
}

class ListPromotionRulesUseCase(private val repository: PromotionLoyaltyRepository) {
    suspend operator fun invoke(session: SessionContext): DomainResult<List<PromotionRuleRecord>> {
        if (session.role != UserRole.OWNER && session.role != UserRole.CASHIER) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Anda tidak memiliki izin melihat daftar promosi."
            )
        }
        return repository.listPromotionRules(session)
    }
}

class SavePromotionRuleUseCase(private val repository: PromotionLoyaltyRepository) {
    suspend operator fun invoke(
        session: SessionContext,
        input: SavePromotionRuleInput
    ): DomainResult<PromotionRuleRecord> {
        if (!session.hasPermission("MANAGE_PROMOTIONS")) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Hanya OWNER yang dapat membuat atau mengubah aturan promosi."
            )
        }
        return repository.savePromotionRule(session, input)
    }
}

class SetPromotionRuleActiveUseCase(private val repository: PromotionLoyaltyRepository) {
    suspend operator fun invoke(
        session: SessionContext,
        ruleId: String,
        isActive: Boolean
    ): DomainResult<PromotionRuleRecord> {
        if (!session.hasPermission("MANAGE_PROMOTIONS")) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Hanya OWNER yang dapat mengaktifkan atau menonaktifkan promosi."
            )
        }
        return repository.setPromotionRuleActive(session, ruleId, isActive)
    }
}

class GetLoyaltyConfigUseCase(private val repository: PromotionLoyaltyRepository) {
    suspend operator fun invoke(session: SessionContext): DomainResult<LoyaltyConfigRecord> {
        if (session.role != UserRole.OWNER && session.role != UserRole.CASHIER) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Anda tidak memiliki izin melihat konfigurasi loyalitas."
            )
        }
        return repository.getLoyaltyConfig(session)
    }
}

class UpdateLoyaltyConfigUseCase(private val repository: PromotionLoyaltyRepository) {
    suspend operator fun invoke(
        session: SessionContext,
        input: UpdateLoyaltyConfigInput
    ): DomainResult<LoyaltyConfigRecord> {
        if (!session.hasPermission("MANAGE_LOYALTY")) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Hanya OWNER yang dapat mengubah konfigurasi loyalitas dan program BISI."
            )
        }
        return repository.updateLoyaltyConfig(session, input)
    }
}

class GetCustomerLoyaltySummaryUseCase(private val repository: PromotionLoyaltyRepository) {
    suspend operator fun invoke(
        session: SessionContext,
        customerId: String
    ): DomainResult<CustomerLoyaltySummary> {
        if (session.role != UserRole.OWNER && session.role != UserRole.CASHIER) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Anda tidak memiliki izin melihat ringkasan loyalitas pelanggan."
            )
        }
        return repository.getCustomerLoyaltySummary(session, customerId)
    }
}

class AdjustLoyaltyPointsUseCase(private val repository: PromotionLoyaltyRepository) {
    suspend operator fun invoke(
        session: SessionContext,
        input: ManualPointAdjustmentInput
    ): DomainResult<LoyaltyPointLedgerRecord> {
        if (!session.hasPermission("ADJUST_LOYALTY_POINTS")) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Hanya OWNER yang dapat melakukan penyesuaian poin manual."
            )
        }
        return repository.adjustLoyaltyPoints(session, input)
    }
}

class RedeemLoyaltyPointsUseCase(private val repository: PromotionLoyaltyRepository) {
    suspend operator fun invoke(
        session: SessionContext,
        input: RedeemPointsInput
    ): DomainResult<LoyaltyPointLedgerRecord> {
        if (!session.hasPermission("REDEEM_LOYALTY_REWARD")) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Hanya OWNER yang dapat menukar poin loyalitas."
            )
        }
        return repository.redeemLoyaltyPoints(session, input)
    }
}

class RedeemBisiRewardUseCase(private val repository: PromotionLoyaltyRepository) {
    suspend operator fun invoke(
        session: SessionContext,
        input: RedeemBisiRewardInput
    ): DomainResult<LoyaltyRewardLedgerRecord> {
        if (!session.hasPermission("REDEEM_LOYALTY_REWARD")) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Hanya OWNER yang dapat menukar reward program BISI."
            )
        }
        return repository.redeemBisiReward(session, input)
    }
}
