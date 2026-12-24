package com.sumberbarokah.posparfumrefill.presentation.t17

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.sumberbarokah.posparfumrefill.domain.loyalty.CustomerLoyaltySummary
import com.sumberbarokah.posparfumrefill.domain.loyalty.LoyaltyConfigRecord
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.promotion.PromotionBenefit
import com.sumberbarokah.posparfumrefill.domain.promotion.PromotionConditions
import com.sumberbarokah.posparfumrefill.domain.promotion.PromotionRuleRecord
import com.sumberbarokah.posparfumrefill.domain.promotion.PromotionType
import com.sumberbarokah.posparfumrefill.domain.promotion.StackingPolicy
import com.sumberbarokah.posparfumrefill.presentation.theme.PosParfumTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class T17PromotionLoyaltyUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleRule = PromotionRuleRecord(
        id = "rule-1",
        tenantId = TenantId("t-ui"),
        name = "Promo Weekend",
        promotionType = PromotionType.FIXED_DISCOUNT,
        conditions = PromotionConditions(minSubtotalRupiah = 30_000L),
        benefit = PromotionBenefit(fixedAmountRupiah = 5_000L),
        priority = 1,
        stackingPolicy = StackingPolicy.NON_STACKABLE,
        quota = 50,
        startsAtEpochMillis = 1_000L,
        endsAtEpochMillis = null,
        isActive = true,
        createdBy = "owner-1",
        createdAtEpochMillis = 1_000L,
        updatedAtEpochMillis = 1_000L
    )

    @Test
    fun ownerView_showsCreateEditToggleAndSaveConfigControls() {
        composeRule.setContent {
            PosParfumTheme {
                T17PromotionLoyaltyScreen(
                    state = T17UiState(isOwner = true, rules = listOf(sampleRule)),
                    onSelectTab = {},
                    onRefresh = {},
                    onOpenCreatePromotion = {},
                    onOpenEditPromotion = {},
                    onTogglePromotionActive = {},
                    onUpdateConfigForm = {},
                    onSaveConfig = {},
                    onDismissBanner = {}
                )
            }
        }

        composeRule.onNodeWithTag("t17_create_promotion_button").assertIsDisplayed()
        composeRule.onNodeWithTag("t17_promo_card_rule-1").assertIsDisplayed()
        composeRule.onNodeWithTag("t17_edit_promo_rule-1").assertIsDisplayed()
        composeRule.onNodeWithTag("t17_toggle_promo_rule-1").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("t17_cashier_readonly_notice").fetchSemanticsNodes().size)
    }

    @Test
    fun cashierView_showsReadOnlyNoticeAndHidesMutations() {
        composeRule.setContent {
            PosParfumTheme {
                T17PromotionLoyaltyScreen(
                    state = T17UiState(isOwner = false, rules = listOf(sampleRule)),
                    onSelectTab = {},
                    onRefresh = {},
                    onOpenCreatePromotion = {},
                    onOpenEditPromotion = {},
                    onTogglePromotionActive = {},
                    onUpdateConfigForm = {},
                    onSaveConfig = {},
                    onDismissBanner = {}
                )
            }
        }

        composeRule.onNodeWithTag("t17_cashier_readonly_notice").assertIsDisplayed()
        composeRule.onNodeWithText("Promo Weekend").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("t17_create_promotion_button").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("t17_edit_promo_rule-1").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("t17_toggle_promo_rule-1").fetchSemanticsNodes().size)
    }

    @Test
    fun customerLoyaltySection_displaysBisiProgressAndGatesOwnerActions() {
        val summary = CustomerLoyaltySummary(
            customerId = "c-1",
            config = LoyaltyConfigRecord.defaultFor(TenantId("t-ui")),
            pointBalance = 12L,
            activeBisiVisits = 7,
            bisiCycleProgress = 7,
            bisiRequiredVisits = 10,
            bisiRewardBalance = 1L,
            pointHistory = emptyList(),
            visitHistory = emptyList(),
            rewardHistory = emptyList()
        )

        composeRule.setContent {
            PosParfumTheme {
                CustomerLoyaltySection(
                    summary = summary,
                    isOwner = false,
                    onOpenAdjustPoints = {},
                    onOpenRedeemPoints = {},
                    onOpenRedeemBisi = {}
                )
            }
        }

        composeRule.onNodeWithText("Saldo Poin: 12").assertIsDisplayed()
        composeRule.onNodeWithText("Hak BISI: 1").assertIsDisplayed()
        composeRule.onNodeWithText("Kunjungan Refill Aktif: 7 (Progres siklus: 7/10)").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("t17_customer_adjust_points_button").fetchSemanticsNodes().size)
    }
}
