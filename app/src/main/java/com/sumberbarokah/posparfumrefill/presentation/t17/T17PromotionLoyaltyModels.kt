package com.sumberbarokah.posparfumrefill.presentation.t17

import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogSearchItem
import com.sumberbarokah.posparfumrefill.domain.catalog.SearchCatalogUseCase
import com.sumberbarokah.posparfumrefill.domain.loyalty.CustomerLoyaltySummary
import com.sumberbarokah.posparfumrefill.domain.loyalty.LoyaltyConfigRecord
import com.sumberbarokah.posparfumrefill.domain.promotion.AdjustLoyaltyPointsUseCase
import com.sumberbarokah.posparfumrefill.domain.promotion.GetCustomerLoyaltySummaryUseCase
import com.sumberbarokah.posparfumrefill.domain.promotion.GetLoyaltyConfigUseCase
import com.sumberbarokah.posparfumrefill.domain.promotion.ListPromotionRulesUseCase
import com.sumberbarokah.posparfumrefill.domain.promotion.PromotionRuleRecord
import com.sumberbarokah.posparfumrefill.domain.promotion.PromotionType
import com.sumberbarokah.posparfumrefill.domain.promotion.RedeemBisiRewardUseCase
import com.sumberbarokah.posparfumrefill.domain.promotion.RedeemLoyaltyPointsUseCase
import com.sumberbarokah.posparfumrefill.domain.promotion.SavePromotionRuleUseCase
import com.sumberbarokah.posparfumrefill.domain.promotion.SetPromotionRuleActiveUseCase
import com.sumberbarokah.posparfumrefill.domain.promotion.StackingPolicy
import com.sumberbarokah.posparfumrefill.domain.promotion.UpdateLoyaltyConfigUseCase

data class T17Dependencies(
    val listPromotionRulesUseCase: ListPromotionRulesUseCase,
    val savePromotionRuleUseCase: SavePromotionRuleUseCase,
    val setPromotionRuleActiveUseCase: SetPromotionRuleActiveUseCase,
    val getLoyaltyConfigUseCase: GetLoyaltyConfigUseCase,
    val updateLoyaltyConfigUseCase: UpdateLoyaltyConfigUseCase,
    val getCustomerLoyaltySummaryUseCase: GetCustomerLoyaltySummaryUseCase,
    val adjustLoyaltyPointsUseCase: AdjustLoyaltyPointsUseCase,
    val redeemLoyaltyPointsUseCase: RedeemLoyaltyPointsUseCase,
    val redeemBisiRewardUseCase: RedeemBisiRewardUseCase,
    val searchCatalogUseCase: SearchCatalogUseCase? = null
)

enum class T17Tab(val label: String) {
    PROMOTIONS("Promosi"),
    LOYALTY("Program Loyalitas")
}

data class T17Banner(
    val message: String,
    val isError: Boolean
)

data class PromotionFormDialogState(
    val editingId: String? = null,
    val name: String = "",
    val promotionType: PromotionType = PromotionType.FIXED_DISCOUNT,
    val stackingPolicy: StackingPolicy = StackingPolicy.NON_STACKABLE,
    val priorityRaw: String = "0",
    val fixedAmountRaw: String = "",
    val percentageRaw: String = "",
    val maxDiscountRaw: String = "",
    val bonusLabel: String = "",
    val bonusProductId: String = "",
    val bonusQuantityMlRaw: String = "",
    val bonusQuantityUnitsRaw: String = "",
    val giftValueEstimateRaw: String = "",
    val rewardPointsBonusRaw: String = "",
    val minSubtotalRaw: String = "0",
    val minTotalQtyRaw: String = "0",
    val minRefillMlRaw: String = "0",
    val targetProductIdsRaw: String = "",
    val bundleProductIdsRaw: String = "",
    val registeredCustomerOnly: Boolean = false,
    val quotaRaw: String = "",
    val maxPerCustomerRaw: String = "",
    val durationDaysRaw: String = "30",
    val isActive: Boolean = true,
    val startsAtEpochMillis: Long = 0L,
    val errorMessage: String? = null
)

data class LoyaltyConfigFormState(
    val pointsEnabled: Boolean = false,
    val earnSpendUnitRaw: String = "10000",
    val pointsPerUnitRaw: String = "1",
    val redeemPointValueRaw: String = "0",
    val rewardCatalogLabel: String = "",
    val rewardPointsCostRaw: String = "0",
    val pointExpiryDaysRaw: String = "",
    val bisiEnabled: Boolean = true,
    val bisiRequiredVisitsRaw: String = "10",
    val bisiRewardLabel: String = LoyaltyConfigRecord.DEFAULT_BISI_REWARD_LABEL,
    val bisiMaxFreeRefillMlRaw: String = ""
)

data class ManualPointAdjustDialogState(
    val customerId: String,
    val customerName: String,
    val deltaRaw: String = "",
    val reason: String = "",
    val errorMessage: String? = null
)

data class RedeemPointsDialogState(
    val customerId: String,
    val customerName: String,
    val availablePoints: Long,
    val pointsRaw: String = "",
    val rewardLabel: String = "",
    val errorMessage: String? = null
)

data class RedeemBisiDialogState(
    val customerId: String,
    val customerName: String,
    val availableRewards: Long,
    val reason: String = "Penukaran reward BISI",
    val errorMessage: String? = null
)

data class T17UiState(
    val isOwner: Boolean = false,
    val selectedTab: T17Tab = T17Tab.PROMOTIONS,
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val rules: List<PromotionRuleRecord> = emptyList(),
    val catalogOptions: List<CatalogSearchItem> = emptyList(),
    val loyaltyConfig: LoyaltyConfigRecord? = null,
    val configForm: LoyaltyConfigFormState = LoyaltyConfigFormState(),
    val customerLoyaltySummary: CustomerLoyaltySummary? = null,
    val isLoadingCustomerLoyalty: Boolean = false,
    val promotionFormDialog: PromotionFormDialogState? = null,
    val adjustPointsDialog: ManualPointAdjustDialogState? = null,
    val redeemPointsDialog: RedeemPointsDialogState? = null,
    val redeemBisiDialog: RedeemBisiDialogState? = null,
    val banner: T17Banner? = null,
    val dataVersion: Int = 0
) {
    val hasOpenDialog: Boolean
        get() = promotionFormDialog != null ||
            adjustPointsDialog != null ||
            redeemPointsDialog != null ||
            redeemBisiDialog != null
}
