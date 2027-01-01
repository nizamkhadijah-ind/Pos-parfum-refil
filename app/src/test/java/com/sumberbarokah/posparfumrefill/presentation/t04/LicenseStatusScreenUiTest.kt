package com.sumberbarokah.posparfumrefill.presentation.t04

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.sumberbarokah.posparfumrefill.domain.auth.AuthUserRecord
import com.sumberbarokah.posparfumrefill.domain.license.LicenseEntitlement
import com.sumberbarokah.posparfumrefill.domain.license.LicensePolicyEvaluator
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.domain.tenant.DeviceBindingRecord
import com.sumberbarokah.posparfumrefill.domain.tenant.DeviceBindingStatus
import com.sumberbarokah.posparfumrefill.domain.tenant.StoreProfile
import com.sumberbarokah.posparfumrefill.domain.tenant.TenantProfile
import com.sumberbarokah.posparfumrefill.presentation.theme.PosParfumTheme
import com.sumberbarokah.posparfumrefill.presentation.theme.PosThemeMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LicenseStatusScreenUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun storeIdentityImmediate_deviceDetailsExpandable_heroValidity_andFourCategoryReadOnlyEntitlements() {
        val now = 1_760_000_000_000L
        val state = sampleLicenseStatusState(
            now = now,
            status = SubscriptionStatus.ACTIVE,
            planCode = PlanCode.BIASA
        )

        var workspaceClicks = 0
        var activationClicks = 0
        var profileClicks = 0
        var refreshClicks = 0
        var logoutClicks = 0

        composeRule.setContent {
            PosParfumTheme {
                LicenseStatusScreen(
                    state = state,
                    onOpenActivation = { activationClicks++ },
                    onOpenStoreProfile = { profileClicks++ },
                    onRefreshStatus = { refreshClicks++ },
                    onLogout = { logoutClicks++ },
                    onDismissBanner = {},
                    onOpenOperationalWorkspace = { workspaceClicks++ }
                )
            }
        }
        composeRule.waitForIdle()

        // 1. Store identity visible immediately
        composeRule.onNodeWithText("Identitas Toko").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Budi Santoso (OWNER)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Toko Melati Parfum").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("TKO01").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Melati Struk").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Jl. Melati No. 10").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("+6281999888777").performScrollTo().assertIsDisplayed()

        // Technical device details initially collapsed, then expanded cleanly
        composeRule.onNodeWithTag("license_status_device_details_content").assertDoesNotExist()
        composeRule.onNodeWithTag("license_status_device_details_toggle")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("license_status_device_details_content")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("tenant-ui-99887766").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("dev-ui-00112233").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("QR-REF-2027-UNTRUNCATED-001").performScrollTo().assertIsDisplayed()

        // 2. Hero Sisa Masa Berlaku
        composeRule.onNodeWithTag("license_status_remaining_days_hero")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNode(
            hasText("30 hari", substring = false) and
                hasAnyAncestor(hasTestTag("license_status_remaining_days_hero")),
            useUnmergedTree = true
        ).assertIsDisplayed()

        // 3. All 4 entitlement categories and all 13 entitlements rendered read-only
        composeRule.onNodeWithText("A. Fitur Operasional").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("B. Katalog dan Penjualan").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("C. Laporan dan Pengelolaan").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("D. Fitur Premium").performScrollTo().assertIsDisplayed()

        LicenseEntitlement.entries.forEach { entitlement ->
            composeRule.onNodeWithText(entitlementLabel(entitlement))
                .performScrollTo()
                .assertIsDisplayed()
        }
        // BIASA plan has 8 Aktif & 5 Tidak Aktif, and zero "Terkunci" labels
        composeRule.onAllNodesWithText("Aktif").assertCountEquals(9) // 8 entitlements + 1 device status row
        composeRule.onAllNodesWithText("Tidak Aktif").assertCountEquals(5)
        composeRule.onAllNodesWithText("Terkunci").assertCountEquals(0)

        // 4. App readiness plain Indonesian without technical jargon
        composeRule.onNodeWithText("Kesiapan Aplikasi").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("license_status_app_readiness_card")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("Siap Digunakan").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithText("Cakupan Modul Terverifikasi").assertCountEquals(0)
        composeRule.onAllNodesWithText("T05", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("T07", substring = true).assertCountEquals(0)

        // 5. All action buttons & testTags work
        composeRule.onNodeWithTag("status_open_t05_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("status_open_activation_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("status_edit_profile_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("status_refresh_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("status_logout_button").performScrollTo().performClick()

        assertEquals(1, workspaceClicks)
        assertEquals(1, activationClicks)
        assertEquals(1, profileClicks)
        assertEquals(1, refreshClicks)
        assertEquals(1, logoutClicks)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1000dp-h800dp")
    fun demoPlanAndClockAnomaly_reflectRealStateInReadinessAndHero() {
        val now = 1_760_000_000_000L
        val demoAnomalyState = sampleLicenseStatusState(
            now = now,
            status = SubscriptionStatus.DEMO,
            planCode = PlanCode.PREMIUM,
            clockAnomaly = true
        )

        composeRule.setContent {
            PosParfumTheme(themeMode = PosThemeMode.DARK) {
                LicenseStatusScreen(
                    state = demoAnomalyState,
                    onOpenActivation = {},
                    onOpenStoreProfile = {},
                    onRefreshStatus = {},
                    onLogout = {},
                    onDismissBanner = {},
                    onOpenOperationalWorkspace = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Demo Gratis (Premium)").assertIsDisplayed()
        composeRule.onNodeWithText("Paket PREMIUM").assertIsDisplayed()
        composeRule.onNodeWithText("14 hari").assertIsDisplayed()
        composeRule.onNodeWithText("Terbatas (Anomali Waktu)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("license_status_app_readiness_card")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun recoveryMode_showsExportBackupAndHidesWorkspaceReturnButton() {
        val now = 1_760_000_000_000L
        val recoveryState = sampleLicenseStatusState(
            now = now,
            status = SubscriptionStatus.RECOVERY_MODE,
            planCode = PlanCode.BIASA
        )
        var exportClicks = 0

        composeRule.setContent {
            PosParfumTheme {
                LicenseStatusScreen(
                    state = recoveryState,
                    onOpenActivation = {},
                    onOpenStoreProfile = {},
                    onRefreshStatus = {},
                    onLogout = {},
                    onDismissBanner = {},
                    onOpenOperationalWorkspace = {},
                    onOpenRecoveryExportBackup = { exportClicks++ }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onAllNodesWithText("Kembali ke Beranda Workspace").assertCountEquals(0)
        composeRule.onNodeWithText("Mode Pemulihan").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("status_recovery_export_backup_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Ekspor Backup Data", substring = false)
            .performClick()
        assertEquals(1, exportClicks)
    }

    private fun sampleLicenseStatusState(
        now: Long,
        status: SubscriptionStatus,
        planCode: PlanCode,
        clockAnomaly: Boolean = false
    ): T04UiState {
        val day = 86_400_000L
        val entitlements = LicensePolicyEvaluator.resolveEntitlements(
            planCode = planCode,
            effectiveStatus = status,
            clockAnomaly = clockAnomaly
        )
        val tenantId = TenantId("tenant-ui-99887766")
        val ownerId = UserId("user-owner-1")
        val remaining = when (status) {
            SubscriptionStatus.DEMO -> 14L
            SubscriptionStatus.ACTIVE -> 30L
            SubscriptionStatus.GRACE_PERIOD -> 15L
            SubscriptionStatus.RECOVERY_MODE,
            SubscriptionStatus.EXPIRED -> null
        }

        return T04UiState(
            currentScreen = T04Screen.LICENSE_STATUS,
            currentDeviceId = DeviceId("dev-ui-00112233"),
            deviceActivationState = DeviceActivationState.ACTIVE_MATCHED,
            tenant = TenantProfile(
                id = tenantId,
                tenantCode = "TKO01",
                storeName = "Toko Melati Parfum",
                ownerName = "Budi Santoso",
                whatsapp = "+6281234567890",
                status = TenantStatus.ACTIVE,
                registeredAtEpochMillis = now - 10 * day,
                createdAtEpochMillis = now - 10 * day,
                updatedAtEpochMillis = now - 10 * day
            ),
            storeProfile = StoreProfile(
                id = "profile-1",
                tenantId = tenantId,
                storeAddress = "Jl. Melati No. 10",
                storePhone = "021555123",
                storeWhatsapp = "+6281999888777",
                receiptStoreName = "Melati Struk",
                createdAtEpochMillis = now - 10 * day,
                updatedAtEpochMillis = now - 10 * day
            ),
            users = listOf(
                AuthUserRecord(
                    id = ownerId,
                    tenantId = tenantId,
                    displayName = "Budi Santoso",
                    role = UserRole.OWNER,
                    isActive = true,
                    createdAtEpochMillis = now - 10 * day,
                    updatedAtEpochMillis = now - 10 * day
                )
            ),
            hasOwnerCredential = true,
            activeDeviceBinding = DeviceBindingRecord(
                id = "bind-1",
                tenantId = tenantId,
                deviceFingerprint = "fp-hash-full",
                status = DeviceBindingStatus.ACTIVE,
                boundAtEpochMillis = now - 10 * day,
                revokedAtEpochMillis = null,
                authorizationReference = "QR-REF-2027-UNTRUNCATED-001",
                createdAtEpochMillis = now - 10 * day
            ),
            activeSession = SessionContext(
                tenantId = tenantId,
                userId = ownerId,
                role = UserRole.OWNER,
                deviceId = DeviceId("dev-ui-00112233"),
                isAuthenticated = true,
                licenseState = LicenseEntitlementSnapshot(
                    planCode = planCode,
                    subscriptionStatus = status,
                    activeEntitlements = entitlements.mapTo(linkedSetOf()) { it.name },
                    clockAnomaly = clockAnomaly,
                    verifiedAtEpochMillis = now
                ),
                effectivePermissions = emptySet()
            ),
            licenseSummary = LicenseSummaryUi(
                status = status,
                planCode = planCode,
                isDemoActive = status == SubscriptionStatus.DEMO,
                isTransactionAllowed = !clockAnomaly && (status == SubscriptionStatus.ACTIVE || status == SubscriptionStatus.DEMO),
                isNotYetActive = false,
                recoveryMode = status == SubscriptionStatus.RECOVERY_MODE,
                clockAnomaly = clockAnomaly,
                demoExpiresAtEpochMillis = if (status == SubscriptionStatus.DEMO) now + 14 * day else null,
                paidPeriodStartedAtEpochMillis = if (status == SubscriptionStatus.ACTIVE) now - day else null,
                paidPeriodExpiresAtEpochMillis = if (status == SubscriptionStatus.ACTIVE) now + 30 * day else null,
                graceExpiresAtEpochMillis = if (status == SubscriptionStatus.GRACE_PERIOD) now + 15 * day else null,
                lastVerifiedAtEpochMillis = now - 3_600_000L,
                lastSequence = 4L,
                remainingDays = remaining,
                entitlements = entitlements
            )
        )
    }
}
