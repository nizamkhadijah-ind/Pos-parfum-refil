package com.sumberbarokah.posparfumrefill.presentation.t17

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerProfileRecord
import com.sumberbarokah.posparfumrefill.domain.loyalty.LoyaltyCalculator
import com.sumberbarokah.posparfumrefill.domain.loyalty.CustomerLoyaltySummary
import com.sumberbarokah.posparfumrefill.domain.loyalty.LoyaltyConfigRecord
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.promotion.PromotionBenefit
import com.sumberbarokah.posparfumrefill.domain.promotion.PromotionConditions
import com.sumberbarokah.posparfumrefill.domain.promotion.PromotionRuleRecord
import com.sumberbarokah.posparfumrefill.domain.promotion.PromotionType
import com.sumberbarokah.posparfumrefill.domain.promotion.StackingPolicy
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t09.BisiRefillLineOptionUi
import com.sumberbarokah.posparfumrefill.presentation.t09.PaymentDraftRow
import com.sumberbarokah.posparfumrefill.presentation.t09.T09CheckoutDialog
import com.sumberbarokah.posparfumrefill.presentation.t09.T09CheckoutUiState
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
        composeRule.onNodeWithText("Program Loyalitas").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("t17_refresh_button").fetchSemanticsNodes().size)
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
    fun customerLoyaltySection_displaysBisiProgressLimitHintAndHidesOutOfCheckoutRedeemButton() {
        val summary = CustomerLoyaltySummary(
            customerId = "c-1",
            config = LoyaltyConfigRecord.defaultFor(TenantId("t-ui")).copy(bisiMaxFreeRefillMl = 25),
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
                    isOwner = true,
                    onOpenAdjustPoints = {},
                    onOpenRedeemPoints = {},
                    onOpenRedeemBisi = null
                )
            }
        }

        composeRule.onNodeWithText("Program Loyalitas").assertIsDisplayed()
        composeRule.onNodeWithText("Saldo Poin").assertIsDisplayed()
        composeRule.onNodeWithText("12").assertIsDisplayed()
        composeRule.onNodeWithText("Reward Tersedia").assertIsDisplayed()
        composeRule.onNodeWithText("1").assertIsDisplayed()
        composeRule.onNodeWithText("Progres Kunjungan").assertIsDisplayed()
        composeRule.onNodeWithText("7 dari 10 kunjungan").assertIsDisplayed()
        composeRule.onNodeWithText("Gunakan Poin").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("BISI", substring = true, ignoreCase = true).fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("t17_customer_bisi_limit_info").assertIsDisplayed()
        composeRule.onNodeWithTag("t17_customer_bisi_checkout_hint").assertIsDisplayed()
        composeRule.onNodeWithTag("t17_customer_adjust_points_button").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("t17_customer_redeem_bisi_button").fetchSemanticsNodes().size)
    }

    @Test
    fun customerLoyaltySection_showsExactUnconfiguredFreeRefillMessageWithoutBisi() {
        val summary = CustomerLoyaltySummary(
            customerId = "c-1",
            config = LoyaltyConfigRecord.defaultFor(TenantId("t-ui")).copy(bisiMaxFreeRefillMl = null),
            pointBalance = 0L,
            activeBisiVisits = 0,
            bisiCycleProgress = 0,
            bisiRequiredVisits = 10,
            bisiRewardBalance = 0L,
            pointHistory = emptyList(),
            visitHistory = emptyList(),
            rewardHistory = emptyList()
        )

        composeRule.setContent {
            PosParfumTheme {
                CustomerLoyaltySection(
                    summary = summary,
                    isOwner = true,
                    onOpenAdjustPoints = {},
                    onOpenRedeemPoints = {},
                    onOpenRedeemBisi = null
                )
            }
        }

        composeRule.onNodeWithText("0 dari 10 kunjungan").assertIsDisplayed()
        composeRule.onNodeWithText(
            "Batas isi ulang gratis belum diatur oleh pemilik toko. Penukaran reward belum dapat dilakukan."
        ).assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("BISI", substring = true, ignoreCase = true).fetchSemanticsNodes().size)
    }

    @Test
    fun loyaltyTab_showsBisiMaxFreeMlInputAndUnconfiguredWarningWhenEmpty() {
        composeRule.setContent {
            PosParfumTheme {
                T17PromotionLoyaltyScreen(
                    state = T17UiState(
                        isOwner = true,
                        selectedTab = T17Tab.LOYALTY,
                        configForm = LoyaltyConfigFormState(bisiMaxFreeRefillMlRaw = "")
                    ),
                    onSelectTab = {},
                    onOpenCreatePromotion = {},
                    onOpenEditPromotion = {},
                    onTogglePromotionActive = {},
                    onUpdateConfigForm = {},
                    onSaveConfig = {},
                    onDismissBanner = {}
                )
            }
        }

        composeRule.onNodeWithTag("t17_bisi_max_free_ml_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("t17_bisi_limit_unconfigured_banner").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun loyaltyTab_hidesUnconfiguredWarningWhenBisiMaxFreeMlConfigured() {
        composeRule.setContent {
            PosParfumTheme {
                T17PromotionLoyaltyScreen(
                    state = T17UiState(
                        isOwner = true,
                        selectedTab = T17Tab.LOYALTY,
                        configForm = LoyaltyConfigFormState(bisiMaxFreeRefillMlRaw = "30")
                    ),
                    onSelectTab = {},
                    onOpenCreatePromotion = {},
                    onOpenEditPromotion = {},
                    onTogglePromotionActive = {},
                    onUpdateConfigForm = {},
                    onSaveConfig = {},
                    onDismissBanner = {}
                )
            }
        }

        composeRule.onNodeWithTag("t17_bisi_max_free_ml_input").performScrollTo().assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("t17_bisi_limit_unconfigured_banner").fetchSemanticsNodes().size)
    }

    @Test
    fun t09CheckoutDialog_showsBisiBlockedNoticeWhenOwnerHasNotConfiguredLimit() {
        val state = sampleCheckoutState(
            bisiMaxFreeRefillMl = null,
            redeemBisiReward = false
        )
        composeRule.setContent {
            PosParfumTheme {
                T09CheckoutDialog(
                    state = state,
                    onUpdateCustomerName = {},
                    onUpdateCustomerContact = {},
                    onAddPaymentRow = {},
                    onRemovePaymentRow = {},
                    onUpdatePaymentMethod = { _, _ -> },
                    onUpdatePaymentAmount = { _, _ -> },
                    onUpdatePaymentReferenceNote = { _, _ -> },
                    onFillRemaining = {},
                    onSubmitCheckout = {},
                    onRequestUsageApproval = {},
                    onDismiss = {},
                    onToggleRedeemBisi = {},
                    onSelectBisiCartLine = {}
                )
            }
        }

        composeRule.onNodeWithTag("t09_bisi_redemption_card").assertIsDisplayed()
        composeRule.onNodeWithTag("t09_bisi_blocked_notice").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("t09_redeem_bisi_switch").fetchSemanticsNodes().size)
    }

    @Test
    fun t09CheckoutDialog_showsBisiSwitchAndOverLimitAllocationPreviewWhenConfigured() {
        val alloc = LoyaltyCalculator.allocateBisiRefill(
            totalFillMl = 30,
            maxFreeRefillMl = 20,
            unitPricePerMlRupiah = 2_000L
        )
        val state = sampleCheckoutState(
            bisiMaxFreeRefillMl = 20,
            redeemBisiReward = true,
            allocationPreview = alloc
        )
        composeRule.setContent {
            PosParfumTheme {
                T09CheckoutDialog(
                    state = state,
                    onUpdateCustomerName = {},
                    onUpdateCustomerContact = {},
                    onAddPaymentRow = {},
                    onRemovePaymentRow = {},
                    onUpdatePaymentMethod = { _, _ -> },
                    onUpdatePaymentAmount = { _, _ -> },
                    onUpdatePaymentReferenceNote = { _, _ -> },
                    onFillRemaining = {},
                    onSubmitCheckout = {},
                    onRequestUsageApproval = {},
                    onDismiss = {},
                    onToggleRedeemBisi = {},
                    onSelectBisiCartLine = {}
                )
            }
        }

        composeRule.onNodeWithTag("t09_bisi_redemption_card").assertIsDisplayed()
        composeRule.onNodeWithTag("t09_redeem_bisi_switch").assertIsDisplayed()
        composeRule.onNodeWithTag("t09_bisi_allocation_preview").assertIsDisplayed()
    }

    @Test
    fun promotionFormDialog_fixedDiscountShowsOnlyNominalAndUpdatedLabels() {
        composeRule.setContent {
            PosParfumTheme {
                PromotionFormDialog(
                    state = PromotionFormDialogState(promotionType = PromotionType.FIXED_DISCOUNT),
                    isSubmitting = false,
                    onUpdate = {},
                    onSubmit = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithText("Buat Promosi").assertIsDisplayed()
        composeRule.onNodeWithText("Informasi Promosi").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Bentuk Promosi").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Potongan Harga Tetap").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Potongan Persentase").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(
            "Tentukan manfaat yang diperoleh pelanggan, seperti potongan harga, isi ulang gratis, produk bonus, atau poin loyalitas."
        ).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("t17_promo_fixed_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Ketentuan Promosi").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Aturan Penggabungan").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Tidak dapat digabung (Disarankan)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Dapat digabung").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Minimal Belanja (Rp)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Minimal Isi Ulang (ml)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Batas Penggunaan").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Batas Penggunaan per Pelanggan").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Lama Promosi (Hari)").performScrollTo().assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("t17_promo_pct_input").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("t17_promo_max_discount_input").fetchSemanticsNodes().size)
    }

    @Test
    fun promotionFormDialog_percentageDiscountShowsPercentAndMaxDiscountHidingNominal() {
        composeRule.setContent {
            PosParfumTheme {
                PromotionFormDialog(
                    state = PromotionFormDialogState(promotionType = PromotionType.PERCENTAGE_DISCOUNT),
                    isSubmitting = false,
                    onUpdate = {},
                    onSubmit = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("t17_promo_pct_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("t17_promo_max_discount_input").performScrollTo().assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("t17_promo_fixed_input").fetchSemanticsNodes().size)
    }

    @Test
    fun promotionFormDialog_submittingShowsProgressIndicatorOnSaveButton() {
        composeRule.setContent {
            PosParfumTheme {
                PromotionFormDialog(
                    state = PromotionFormDialogState(promotionType = PromotionType.FIXED_DISCOUNT),
                    isSubmitting = true,
                    onUpdate = {},
                    onSubmit = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("t17_promo_save_button").assertIsDisplayed()
        composeRule.onNodeWithTag("t17_promo_save_progress", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Simpan", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Batal").assertIsDisplayed()
    }

    private fun sampleCheckoutState(
        bisiMaxFreeRefillMl: Int?,
        redeemBisiReward: Boolean,
        allocationPreview: com.sumberbarokah.posparfumrefill.domain.loyalty.BisiRefillAllocation? = null
    ): T09CheckoutUiState {
        val tenantId = TenantId("t-ui")
        val session = SessionContext(
            tenantId = tenantId,
            userId = UserId("cashier-1"),
            role = UserRole.CASHIER,
            deviceId = DeviceId("dev-1"),
            effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.CASHIER),
            isAuthenticated = true,
            licenseState = LicenseEntitlementSnapshot(
                planCode = PlanCode.BIASA,
                subscriptionStatus = SubscriptionStatus.ACTIVE,
                activeEntitlements = setOf("POS_TRANSACTION"),
                clockAnomaly = false,
                verifiedAtEpochMillis = 1_000L
            )
        )
        val customer = CustomerProfileRecord(
            id = "cust-1",
            tenantId = tenantId,
            memberNumber = "CST000001",
            name = "Budi",
            normalizedPhone = "628123456789",
            address = null,
            whatsappMarketingConsent = false,
            isActive = true,
            createdAtEpochMillis = 1_000L,
            updatedAtEpochMillis = 1_000L
        )
        val grandTotal = if (allocationPreview != null) Rupiah(allocationPreview.paidExcessSubtotalRupiah) else Rupiah(60_000L)
        return T09CheckoutUiState(
            session = session,
            cartId = "cart-1",
            showCheckoutDialog = true,
            selectedCustomer = customer,
            paymentRows = listOf(PaymentDraftRow(id = "p-1", amountRaw = grandTotal.amount.toString())),
            grossTotal = Rupiah(60_000L),
            discountTotal = Rupiah(allocationPreview?.freeValueRupiah ?: 0L),
            grandTotal = grandTotal,
            bisiEnabled = true,
            bisiMaxFreeRefillMl = bisiMaxFreeRefillMl,
            customerBisiRewardBalance = 1L,
            bisiEligibleRefillLines = listOf(
                BisiRefillLineOptionUi(
                    cartLineId = "cl-1",
                    productName = "Aroma Oud",
                    fillMl = 30,
                    unitPricePerMlRupiah = 2_000L
                )
            ),
            redeemBisiReward = redeemBisiReward,
            selectedBisiCartLineId = "cl-1",
            bisiAllocationPreview = allocationPreview
        )
    }
}
