package com.sumberbarokah.posparfumrefill.presentation.t16

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerDetailRecord
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerProfileRecord
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerTransactionSummary
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.presentation.t19.T19MergeCustomerAction
import com.sumberbarokah.posparfumrefill.presentation.t19.T19PreferencesAndSegmentsContent
import com.sumberbarokah.posparfumrefill.presentation.theme.PosParfumTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class T16CustomerUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val ownerSession = SessionContext(
        tenantId = TenantId("t-ui-1"),
        userId = UserId("u-owner"),
        role = UserRole.OWNER,
        deviceId = DeviceId("dev-1"),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.OWNER),
        isAuthenticated = true,
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.BIASA,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION", "VIEW_HISTORY"),
            verifiedAtEpochMillis = 1_000L
        )
    )

    private val cashierSession = ownerSession.copy(
        userId = UserId("u-cashier"),
        role = UserRole.CASHIER,
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.CASHIER)
    )

    private val sampleCustomer = CustomerProfileRecord(
        id = "c-1",
        tenantId = TenantId("t-ui-1"),
        memberNumber = "CST000001",
        name = "Sari Melati",
        normalizedPhone = "6281234567890",
        address = "Jl. Kenanga 5",
        whatsappMarketingConsent = false,
        isActive = true,
        createdAtEpochMillis = 1_767_300_000_000L,
        updatedAtEpochMillis = 1_767_300_000_000L
    )

    @Test
    fun ownerScreen_showsFixedCstWithoutFormatConfigOrT19Controls() {
        var addClicked = false
        composeRule.setContent {
            PosParfumTheme {
                T16CustomerScreen(
                    state = T16CustomerUiState(
                        session = ownerSession,
                        customers = listOf(sampleCustomer)
                    ),
                    isWide = false,
                    onSearchChange = {},
                    onSelectFilter = {},
                    onOpenCreate = { addClicked = true },
                    onSelectCustomer = {},
                    onCloseDetail = {},
                    onOpenEdit = {},
                    onRequestSetActive = { _, _ -> },
                    onOpenLinkAnonymous = {},
                    onDismissBanner = {}
                )
            }
        }

        composeRule.onNodeWithText("Format nomor member tetap: CST").assertIsDisplayed()
        composeRule.onNodeWithTag("t16_customer_card_CST000001").assertIsDisplayed()
        // No prefix/start/digit configuration UI and no T19 merge/export/import UI
        assertEquals(0, composeRule.onAllNodesWithText("Prefix", substring = true).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("Gabung", substring = true).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("CSV", substring = true).fetchSemanticsNodes().size)

        assertEquals(0, composeRule.onAllNodesWithTag("t16_refresh_button").fetchSemanticsNodes().size)
        assertEquals(
            0,
            composeRule.onAllNodesWithContentDescription("Muat ulang daftar pelanggan").fetchSemanticsNodes().size
        )

        composeRule.onNodeWithTag("t16_add_customer_button").performClick()
        assertTrue(addClicked)
    }

    @Test
    fun cashierScreen_showsReadOnlyBadgeAndHidesAddButton() {
        composeRule.setContent {
            PosParfumTheme {
                T16CustomerScreen(
                    state = T16CustomerUiState(
                        session = cashierSession,
                        customers = listOf(sampleCustomer)
                    ),
                    isWide = false,
                    onSearchChange = {},
                    onSelectFilter = {},
                    onOpenCreate = {},
                    onSelectCustomer = {},
                    onCloseDetail = {},
                    onOpenEdit = {},
                    onRequestSetActive = { _, _ -> },
                    onOpenLinkAnonymous = {},
                    onDismissBanner = {}
                )
            }
        }

        composeRule.onNodeWithTag("t16_cashier_readonly_badge").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("Tambah").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("t16_refresh_button").fetchSemanticsNodes().size)
    }

    @Test
    fun createFormDialog_showsReadOnlyCstAndConsentDefaultUnchecked() {
        composeRule.setContent {
            PosParfumTheme {
                CustomerFormDialog(
                    form = CustomerFormState(
                        editingCustomerId = null,
                        readOnlyMemberNumber = null,
                        whatsappMarketingConsent = false
                    ),
                    isSubmitting = false,
                    onNameChange = {},
                    onPhoneChange = {},
                    onAddressChange = {},
                    onConsentChange = {},
                    onSubmit = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("t16_member_number_readonly").assertIsDisplayed()
        composeRule.onNodeWithText("Otomatis (format CST...)").assertIsDisplayed()
        composeRule.onNodeWithTag("t16_customer_consent_checkbox").assertIsOff()
    }

    @Test
    fun ownerList_showsKelolaPelangganWithoutCrmLabel() {
        composeRule.setContent {
            PosParfumTheme {
                T16CustomerScreen(
                    state = T16CustomerUiState(
                        session = ownerSession,
                        customers = listOf(sampleCustomer)
                    ),
                    isWide = false,
                    onSearchChange = {},
                    onSelectFilter = {},
                    onOpenCreate = {},
                    onSelectCustomer = {},
                    onCloseDetail = {},
                    onOpenEdit = {},
                    onRequestSetActive = { _, _ -> },
                    onOpenLinkAnonymous = {},
                    onOpenCrmHub = {},
                    onDismissBanner = {}
                )
            }
        }

        composeRule.onNodeWithText("Kelola Pelanggan").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("CRM", substring = true, ignoreCase = true).fetchSemanticsNodes().size)
    }

    @Test
    fun detailPane_keepsActivitiesCollapsedInitiallyAndExposesSecondaryAndBlendActions() {
        val sampleTx = CustomerTransactionSummary(
            transactionId = "tx-1",
            transactionNumber = "TRX-001",
            status = "SETTLED",
            customerId = sampleCustomer.id,
            customerMemberNumberSnapshot = sampleCustomer.memberNumber,
            customerNameSnapshot = sampleCustomer.name,
            customerContactSnapshot = sampleCustomer.normalizedPhone,
            grandTotal = 50_000L,
            settledAtEpochMillis = 1_767_300_000_000L
        )
        val detail = CustomerDetailRecord(
            profile = sampleCustomer,
            recentTransactions = listOf(sampleTx)
        )

        composeRule.setContent {
            PosParfumTheme {
                T16CustomerScreen(
                    state = T16CustomerUiState(
                        session = ownerSession,
                        customers = listOf(sampleCustomer),
                        selectedDetail = detail
                    ),
                    isWide = false,
                    onSearchChange = {},
                    onSelectFilter = {},
                    onOpenCreate = {},
                    onSelectCustomer = {},
                    onCloseDetail = {},
                    onOpenEdit = {},
                    onRequestSetActive = { _, _ -> },
                    onOpenLinkAnonymous = {},
                    onOpenReceipt = {},
                    crmActivityContent = { profile ->
                        T19PreferencesAndSegmentsContent(
                            profile = profile,
                            isOwner = true,
                            isLoading = false,
                            preferences = emptyList(),
                            assignedSegments = emptyList(),
                            mergedIntoInfo = null,
                            onOpenAddPreference = {},
                            onDeletePreference = {},
                            onOpenManageSegments = {}
                        )
                    },
                    crmAdvancedActionsContent = { profile ->
                        T19MergeCustomerAction(
                            profile = profile,
                            isOwner = true,
                            mergedIntoInfo = null,
                            onOpenMergeCustomer = {}
                        )
                    },
                    onOpenBlendAssistant = {},
                    onDismissBanner = {}
                )
            }
        }

        // Judul & informasi utama langsung terlihat
        composeRule.onNodeWithText("Profil Pelanggan").assertIsDisplayed()
        composeRule.onNodeWithText("Sari Melati").assertIsDisplayed()
        composeRule.onNodeWithText("CST000001").assertIsDisplayed()
        composeRule.onNodeWithText("Persetujuan pemasaran WA").assertIsDisplayed()

        // Tidak ada istilah CRM / BISI / kode milestone di UI
        assertEquals(0, composeRule.onAllNodesWithText("CRM", substring = true, ignoreCase = true).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("BISI", substring = true, ignoreCase = true).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("T16", substring = true).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("T19", substring = true).fetchSemanticsNodes().size)

        // Aktivitas Pelanggan default tertutup
        assertEquals(0, composeRule.onAllNodesWithText("TRX-001").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("Belum ada preferensi aroma yang dicatat.").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("Pelanggan belum dimasukkan ke segmen mana pun.").fetchSemanticsNodes().size)

        // Expand Riwayat Transaksi Terkait
        composeRule.onNodeWithTag("t16_transactions_toggle").performScrollTo().performClick()
        composeRule.onNodeWithText("TRX-001").performScrollTo().assertIsDisplayed()

        // Pengelolaan Lanjutan & Asisten Racik Aroma tetap tersedia
        composeRule.onNodeWithText("Pengelolaan Lanjutan").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Gabungkan Profil Duplikat").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Hubungkan Transaksi Lama").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Asisten Racik Aroma Pelanggan").performScrollTo().assertIsDisplayed()
    }
}
