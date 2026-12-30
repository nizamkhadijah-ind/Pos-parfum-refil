package com.sumberbarokah.posparfumrefill.presentation.t04

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.domain.license.LicenseEntitlement
import com.sumberbarokah.posparfumrefill.domain.license.LicenseStateRecord
import com.sumberbarokah.posparfumrefill.domain.license.PendingQrRequest
import com.sumberbarokah.posparfumrefill.domain.license.QrLicenseRequest
import com.sumberbarokah.posparfumrefill.domain.license.QrPayloadSerializer
import com.sumberbarokah.posparfumrefill.domain.license.QrRequestType
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.tenant.TenantProfile
import com.sumberbarokah.posparfumrefill.platform.qr.QrCodeEncodeResult
import com.sumberbarokah.posparfumrefill.platform.qr.QrCodeEncoder
import com.sumberbarokah.posparfumrefill.platform.qr.SimulatedQrLicenseOption
import com.sumberbarokah.posparfumrefill.presentation.theme.PosParfumTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Base64

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DeviceActivationQrUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun onboardingChoiceScreen_displaysOnlyDemoAndPaidChoices_andHidesManagementActions() {
        var demoClicks = 0
        var paidClicks = 0
        val state = sampleOnboardingState(step = OnboardingActivationStep.CHOICE)

        composeRule.setContent {
            PosParfumTheme {
                DeviceActivationScreen(
                    state = state,
                    onSelectRequestType = {},
                    onGenerateQrRequest = {},
                    onQrResponseChange = {},
                    onSubmitQrResponse = {},
                    onSelectDebugSimulationOption = {},
                    onSimulateDebugQrResponse = {},
                    onGoToLogin = {},
                    onBack = null,
                    onDismissBanner = {},
                    onStartDemoTrial = { demoClicks++ },
                    onStartPaidLicense = { paidClicks++ }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Mulai Gunakan POS Parfum").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_demo_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("GRATIS 14 HARI").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Coba Gratis 14 Hari").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Tidak memerlukan pembayaran untuk memulai masa percobaan.")
            .performScrollTo()
            .assertIsDisplayed()

        composeRule.onNodeWithTag("onboarding_paid_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Sudah Berlangganan?").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_start_paid_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Aktivasi Lisensi Berbayar", substring = false)

        // Management actions MUST NOT appear during initial onboarding
        composeRule.onAllNodesWithText("Perpanjangan Lisensi").assertCountEquals(0)
        composeRule.onAllNodesWithText("Pemeriksaan Status & Masa Berlaku").assertCountEquals(0)
        composeRule.onAllNodesWithText("Pulihkan Lisensi").assertCountEquals(0)
        composeRule.onAllNodesWithText("Pindahkan Perangkat").assertCountEquals(0)

        composeRule.onNodeWithTag("onboarding_start_demo_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("onboarding_start_paid_button").performScrollTo().performClick()
        assertEquals(1, demoClicks)
        assertEquals(1, paidClicks)
    }

    @Test
    fun paidOnboardingFlow_showsPaidTitleAndHidesManagementActions() {
        val now = System.currentTimeMillis()
        val request = sampleV2Request(
            issuedAt = now,
            expiresAt = now + 540_000L,
            type = QrRequestType.ACTIVATE_LICENSE
        )
        val wire = QrPayloadSerializer.encodeRequestToWire(request)
        var backClicks = 0

        val state = sampleOnboardingState(
            step = OnboardingActivationStep.PAID_QR,
            pendingQr = PendingQrUiState(
                pendingRequest = PendingQrRequest.fromRequest(request),
                wirePayload = wire,
                issuedAtEpochMillis = request.issuedAtEpochMillis,
                expiresAtEpochMillis = request.expiresAtEpochMillis,
                currentSequence = request.currentSequence,
                pairingCode = request.pairingCode
            )
        )

        composeRule.setContent {
            PosParfumTheme {
                DeviceActivationScreen(
                    state = state,
                    onSelectRequestType = {},
                    onGenerateQrRequest = {},
                    onQrResponseChange = {},
                    onSubmitQrResponse = {},
                    onSelectDebugSimulationOption = {},
                    onSimulateDebugQrResponse = {},
                    onGoToLogin = {},
                    onBack = null,
                    onDismissBanner = {},
                    onBackToOnboardingChoice = { backClicks++ }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onAllNodesWithText("Aktivasi Lisensi Berbayar").onFirst().performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("qr_request_image").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithText("Perpanjangan Lisensi").assertCountEquals(0)
        composeRule.onAllNodesWithText("Pulihkan Lisensi").assertCountEquals(0)
        composeRule.onAllNodesWithText("Pindahkan Perangkat").assertCountEquals(0)
        composeRule.onNodeWithTag("back_to_onboarding_choice_button").performScrollTo().performClick()
        assertEquals(1, backClicks)
    }

    @Test
    fun verificationStatusMessages_matchTugasEContractAcrossAllStates() {
        val statuses = listOf(
            QrVerificationStatusUi(QrVerificationResultState.WAITING, "Menunggu kode balasan.", "Menunggu input."),
            QrVerificationStatusUi(QrVerificationResultState.VERIFYING, "Memeriksa kode balasan...", "Sedang memeriksa."),
            QrVerificationStatusUi(QrVerificationResultState.SUCCESS, "Aktivasi berhasil.", "Berhasil diterapkan."),
            QrVerificationStatusUi(QrVerificationResultState.FAILED, "Kode balasan tidak valid.", "Tanda tangan tidak cocok."),
            QrVerificationStatusUi(QrVerificationResultState.EXPIRED, "Kode balasan sudah kedaluwarsa.", "QR lewat 10 menit."),
            QrVerificationStatusUi(QrVerificationResultState.FAILED, "Permintaan sudah pernah digunakan.", "Challenge replay.")
        )
        var activeIndex by mutableIntStateOf(0)

        composeRule.setContent {
            PosParfumTheme {
                VerificationStatusCard(status = statuses[activeIndex])
            }
        }

        statuses.forEachIndexed { index, expected ->
            activeIndex = index
            composeRule.waitForIdle()
            composeRule.onNodeWithText(expected.title).assertIsDisplayed()
        }
    }

    @Test
    fun onboardingDemoQr_rendersClearHierarchy_threeStatuses_squareQr_fourStepGuide_andVerification() {
        val now = System.currentTimeMillis()
        val request = sampleV2Request(issuedAt = now, expiresAt = now + 540_000L)
        val wire = QrPayloadSerializer.encodeRequestToWire(request)

        val state = sampleOnboardingState(
            step = OnboardingActivationStep.DEMO_QR,
            pendingQr = PendingQrUiState(
                pendingRequest = PendingQrRequest.fromRequest(request),
                wirePayload = wire,
                issuedAtEpochMillis = request.issuedAtEpochMillis,
                expiresAtEpochMillis = request.expiresAtEpochMillis,
                currentSequence = request.currentSequence,
                pairingCode = request.pairingCode
            )
        )

        composeRule.setContent {
            PosParfumTheme {
                DeviceActivationScreen(
                    state = state,
                    onSelectRequestType = {},
                    onGenerateQrRequest = {},
                    onQrResponseChange = {},
                    onSubmitQrResponse = {},
                    onSelectDebugSimulationOption = {},
                    onSimulateDebugQrResponse = {},
                    onGoToLogin = {},
                    onBack = null,
                    onDismissBanner = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Aktivasi Demo Gratis").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Status Toko dan Perangkat").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("store_activation_status_badge").performScrollTo().assertIsDisplayed()
        composeRule.onNode(
            hasText("Belum Diaktifkan", substring = false) and hasAnyAncestor(hasTestTag("store_activation_status_badge")),
            useUnmergedTree = true
        ).assertIsDisplayed()
        composeRule.onNodeWithTag("device_registration_status_badge").performScrollTo().assertIsDisplayed()
        composeRule.onNode(
            hasText("Menunggu Aktivasi", substring = false) and hasAnyAncestor(hasTestTag("device_registration_status_badge")),
            useUnmergedTree = true
        ).assertIsDisplayed()
        composeRule.onNodeWithTag("qr_request_overview_status_badge").performScrollTo().assertIsDisplayed()
        composeRule.onNode(
            hasText("QR Aktif · Sisa", substring = true) and hasAnyAncestor(hasTestTag("qr_request_overview_status_badge")),
            useUnmergedTree = true
        ).assertIsDisplayed()

        composeRule.onNodeWithTag("onboarding_qr_active_chip").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_qr_state_chip").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("qr_request_result_title")
            .performScrollTo()
            .assertTextContains("Permintaan Aktivasi", substring = false)
        composeRule.onNodeWithTag("qr_request_expiry_text")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Berlaku hingga:", substring = true)
        composeRule.onNodeWithTag("qr_four_step_guide").performScrollTo().assertIsDisplayed()

        val qrBounds = composeRule.onNodeWithTag("qr_request_image")
            .performScrollTo()
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot
        assertTrue(qrBounds.width > 0f)
        assertEquals(qrBounds.width, qrBounds.height, 1f)

        composeRule.onNodeWithTag("qr_device_pairing_code")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("48291037", substring = true)

        composeRule.onNodeWithTag("copy_qr_request_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Salin Kode Permintaan", substring = false)

        composeRule.onNodeWithTag("qr_request_detail_code_text").assertDoesNotExist()
        composeRule.onNodeWithTag("toggle_qr_code_detail_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("qr_request_detail_code_text")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("POSQR-REQ|v2|", substring = true)

        // Verifikasi Balasan Administrator section (Tugas E)
        composeRule.onNodeWithText("Verifikasi Balasan Administrator").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("verify_admin_instruction_text")
            .performScrollTo()
            .assertTextContains(
                "Masukkan kode balasan atau pindai QR yang diberikan administrator untuk menyelesaikan proses aktivasi.",
                substring = false
            )
        composeRule.onNodeWithTag("scan_qr_response_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("pick_qr_image_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("qr_response_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("verify_qr_response_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Verifikasi Aktivasi", substring = false)
    }

    @Test
    fun demoSuccessScreen_displaysRealDates_continueToLogin_andNoPaidUpsell() {
        val now = 1_760_000_000_000L
        val end = now + 14L * 86_400_000L
        var continueClicks = 0

        val state = sampleManagementState(now = now).copy(
            currentScreen = T04Screen.DEMO_SUCCESS,
            demoSuccessUi = DemoActivationSuccessUi(
                startedAtEpochMillis = now,
                expiresAtEpochMillis = end,
                remainingDays = 14L
            )
        )

        composeRule.setContent {
            PosParfumTheme {
                DemoActivationSuccessScreen(
                    state = state,
                    onContinueToLogin = { continueClicks++ }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("demo_success_title")
            .performScrollTo()
            .assertTextContains("Demo Berhasil Diaktifkan!", substring = false)
        composeRule.onNodeWithTag("demo_success_description")
            .performScrollTo()
            .assertTextContains(
                "Selamat datang di POS Parfum. Toko Anda sekarang dapat menggunakan seluruh fitur Premium selama 14 hari.",
                substring = false
            )
        composeRule.onNodeWithTag("demo_success_status_value").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Demo Aktif").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("demo_success_start_date").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("demo_success_end_date").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("demo_success_remaining_days")
            .performScrollTo()
            .assertTextContains("14 hari", substring = true)
        composeRule.onNodeWithTag("demo_success_settings_note")
            .performScrollTo()
            .assertTextContains(
                "Anda dapat melihat masa berlaku demo dan informasi berlangganan kapan saja melalui menu Pengaturan.",
                substring = false
            )

        // Tidak ada penawaran berlangganan pada layar konfirmasi demo berhasil
        composeRule.onAllNodesWithText("Berlangganan Sekarang").assertCountEquals(0)

        composeRule.onNodeWithTag("demo_success_continue_login_button")
            .performScrollTo()
            .assertTextContains("Lanjut Masuk", substring = false)
            .performClick()
        assertEquals(1, continueClicks)
    }

    @Test
    fun managementScreen_groupedLicenseAndDeviceSections_switchingTypeReEnablesGenerate_andSubscribeFromDemo() {
        val now = System.currentTimeMillis()
        val request = sampleV2Request(
            issuedAt = now,
            expiresAt = now + 540_000L,
            type = QrRequestType.RENEW_LICENSE
        )
        val wire = QrPayloadSerializer.encodeRequestToWire(request)
        var subscribeClicks = 0

        var currentState by mutableStateOf(
            sampleManagementState(
                now = now,
                selectedType = QrRequestType.RENEW_LICENSE,
                pendingQr = PendingQrUiState(
                    pendingRequest = PendingQrRequest.fromRequest(request),
                    wirePayload = wire,
                    issuedAtEpochMillis = request.issuedAtEpochMillis,
                    expiresAtEpochMillis = request.expiresAtEpochMillis,
                    currentSequence = request.currentSequence,
                    pairingCode = request.pairingCode
                )
            )
        )

        composeRule.setContent {
            PosParfumTheme {
                DeviceActivationScreen(
                    state = currentState,
                    onSelectRequestType = { selected ->
                        currentState = currentState.copy(selectedQrRequestType = selected)
                    },
                    onGenerateQrRequest = {},
                    onQrResponseChange = {},
                    onSubmitQrResponse = {},
                    onSelectDebugSimulationOption = {},
                    onSimulateDebugQrResponse = {},
                    onGoToLogin = {},
                    onBack = null,
                    onDismissBanner = {},
                    onSubscribeFromDemo = { subscribeClicks++ }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Pengelolaan Lisensi & Perangkat").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("license_info_section").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Anda sedang menggunakan Demo Gratis 14 Hari.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("management_subscribe_now_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertEquals(1, subscribeClicks)

        composeRule.onNodeWithText("Pengelolaan Lisensi").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Pengelolaan Perangkat").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("qr_type_chip_renew_license").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("qr_type_chip_sync_license_status")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Pemeriksaan Status & Masa Berlaku", substring = false)
        composeRule.onNodeWithTag("qr_type_chip_recover_license")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Pulihkan Lisensi", substring = false)

        // Generate disabled while active same-type QR exists
        composeRule.onNodeWithTag("generate_qr_request_button").performScrollTo().assertIsNotEnabled()

        composeRule.onNodeWithTag("qr_type_chip_transfer_device")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Pindahkan Perangkat", substring = false)
            .performClick()

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("generate_qr_request_button")
            .performScrollTo()
            .assertIsEnabled()
    }

    @Test
    fun activeStoreAndUsedQr_displaysSeparatedActiveAndUsedStatuses() {
        val now = System.currentTimeMillis()
        val activeState = sampleManagementState(now = now).copy(
            isLastQrRequestUsed = true,
            qrVerificationStatus = QrVerificationStatusUi(
                state = QrVerificationResultState.SUCCESS,
                title = "Aktivasi berhasil.",
                detail = "Perangkat dan lisensi berhasil diverifikasi."
            )
        )

        composeRule.setContent {
            PosParfumTheme {
                DeviceActivationScreen(
                    state = activeState,
                    onSelectRequestType = {},
                    onGenerateQrRequest = {},
                    onQrResponseChange = {},
                    onSubmitQrResponse = {},
                    onSelectDebugSimulationOption = {},
                    onSimulateDebugQrResponse = {},
                    onGoToLogin = {},
                    onBack = null,
                    onDismissBanner = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("store_activation_status_badge").performScrollTo().assertIsDisplayed()
        composeRule.onNode(
            hasText("Aktif", substring = false) and hasAnyAncestor(hasTestTag("store_activation_status_badge")),
            useUnmergedTree = true
        ).assertIsDisplayed()
        composeRule.onNodeWithTag("device_registration_status_badge").performScrollTo().assertIsDisplayed()
        composeRule.onNode(
            hasText("Aktif", substring = false) and hasAnyAncestor(hasTestTag("device_registration_status_badge")),
            useUnmergedTree = true
        ).assertIsDisplayed()
        composeRule.onNodeWithTag("qr_request_overview_status_badge").performScrollTo().assertIsDisplayed()
        composeRule.onNode(
            hasText("Sudah Digunakan", substring = false) and hasAnyAncestor(hasTestTag("qr_request_overview_status_badge")),
            useUnmergedTree = true
        ).assertIsDisplayed()
        composeRule.onNodeWithTag("qr_verification_status_card")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNode(
            hasText("Aktivasi berhasil.", substring = false) and hasAnyAncestor(hasTestTag("qr_verification_status_card")),
            useUnmergedTree = true
        ).assertIsDisplayed()
    }

    @Test
    fun compactPhoneScreen_320dp_doesNotClipQrImage() {
        val now = System.currentTimeMillis()
        val request = sampleV2Request(issuedAt = now, expiresAt = now + 540_000L)
        val wire = QrPayloadSerializer.encodeRequestToWire(request)

        val state = sampleOnboardingState(
            step = OnboardingActivationStep.DEMO_QR,
            pendingQr = PendingQrUiState(
                pendingRequest = PendingQrRequest.fromRequest(request),
                wirePayload = wire,
                issuedAtEpochMillis = request.issuedAtEpochMillis,
                expiresAtEpochMillis = request.expiresAtEpochMillis,
                currentSequence = request.currentSequence,
                pairingCode = request.pairingCode
            )
        )

        composeRule.setContent {
            PosParfumTheme {
                Box(modifier = Modifier.width(320.dp).height(640.dp)) {
                    DeviceActivationScreen(
                        state = state,
                        onSelectRequestType = {},
                        onGenerateQrRequest = {},
                        onQrResponseChange = {},
                        onSubmitQrResponse = {},
                        onSelectDebugSimulationOption = {},
                        onSimulateDebugQrResponse = {},
                        onGoToLogin = {},
                        onBack = null,
                        onDismissBanner = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val rootBounds = composeRule.onNodeWithTag("device_activation_screen")
            .fetchSemanticsNode()
            .boundsInRoot
        val containerBounds = composeRule.onNodeWithTag("qr_request_code_container")
            .performScrollTo()
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot
        val imageBounds = composeRule.onNodeWithTag("qr_request_image")
            .performScrollTo()
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot

        assertEquals(containerBounds.width, containerBounds.height, 1f)
        assertEquals(imageBounds.width, imageBounds.height, 1f)
        assertTrue(containerBounds.left >= rootBounds.left - 0.5f)
        assertTrue(containerBounds.right <= rootBounds.right + 0.5f)
    }

    @Test
    fun tabletWideScreen_900dp_rendersTwoPaneWithVisibleQrAndVerification() {
        val now = System.currentTimeMillis()
        val request = sampleV2Request(issuedAt = now, expiresAt = now + 540_000L)
        val wire = QrPayloadSerializer.encodeRequestToWire(request)

        val state = sampleOnboardingState(
            step = OnboardingActivationStep.DEMO_QR,
            pendingQr = PendingQrUiState(
                pendingRequest = PendingQrRequest.fromRequest(request),
                wirePayload = wire,
                issuedAtEpochMillis = request.issuedAtEpochMillis,
                expiresAtEpochMillis = request.expiresAtEpochMillis,
                currentSequence = request.currentSequence,
                pairingCode = request.pairingCode
            )
        )

        composeRule.setContent {
            PosParfumTheme {
                Box(modifier = Modifier.width(900.dp).height(720.dp)) {
                    DeviceActivationScreen(
                        state = state,
                        onSelectRequestType = {},
                        onGenerateQrRequest = {},
                        onQrResponseChange = {},
                        onSubmitQrResponse = {},
                        onSelectDebugSimulationOption = {},
                        onSimulateDebugQrResponse = {},
                        onGoToLogin = {},
                        onBack = null,
                        onDismissBanner = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Status Toko dan Perangkat").assertIsDisplayed()
        composeRule.onNodeWithTag("qr_request_image").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("verify_qr_response_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun expiredQrRequest_displaysExpiredStatusAndCallsRenewAction() {
        val now = System.currentTimeMillis()
        val request = sampleV2Request(issuedAt = now - 700_000L, expiresAt = now - 60_000L)
        val wire = QrPayloadSerializer.encodeRequestToWire(request)
        var renewClicks by mutableIntStateOf(0)

        val state = sampleOnboardingState(
            step = OnboardingActivationStep.DEMO_QR,
            pendingQr = PendingQrUiState(
                pendingRequest = PendingQrRequest.fromRequest(request),
                wirePayload = wire,
                issuedAtEpochMillis = request.issuedAtEpochMillis,
                expiresAtEpochMillis = request.expiresAtEpochMillis,
                currentSequence = request.currentSequence,
                pairingCode = request.pairingCode
            )
        )

        composeRule.setContent {
            PosParfumTheme {
                DeviceActivationScreen(
                    state = state,
                    onSelectRequestType = {},
                    onGenerateQrRequest = { renewClicks++ },
                    onQrResponseChange = {},
                    onSubmitQrResponse = {},
                    onSelectDebugSimulationOption = {},
                    onSimulateDebugQrResponse = {},
                    onGoToLogin = {},
                    onBack = null,
                    onDismissBanner = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("qr_request_status_chip")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNode(
            hasText("Kedaluwarsa", substring = false) and hasAnyAncestor(hasTestTag("qr_request_status_chip")),
            useUnmergedTree = true
        ).assertIsDisplayed()

        composeRule.onNodeWithTag("renew_qr_request_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        assertEquals(1, renewClicks)
    }

    @Test
    fun blankWirePayload_showsRenderErrorAndRetryButton() {
        val now = System.currentTimeMillis()
        val request = sampleV2Request(issuedAt = now, expiresAt = now + 540_000L)
        var retryClicks by mutableIntStateOf(0)

        val state = sampleOnboardingState(
            step = OnboardingActivationStep.DEMO_QR,
            pendingQr = PendingQrUiState(
                pendingRequest = PendingQrRequest.fromRequest(request),
                wirePayload = "   ",
                issuedAtEpochMillis = request.issuedAtEpochMillis,
                expiresAtEpochMillis = request.expiresAtEpochMillis,
                currentSequence = request.currentSequence,
                pairingCode = request.pairingCode
            )
        )

        composeRule.setContent {
            PosParfumTheme {
                DeviceActivationScreen(
                    state = state,
                    onSelectRequestType = {},
                    onGenerateQrRequest = { retryClicks++ },
                    onQrResponseChange = {},
                    onSubmitQrResponse = {},
                    onSelectDebugSimulationOption = {},
                    onSimulateDebugQrResponse = {},
                    onGoToLogin = {},
                    onBack = null,
                    onDismissBanner = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("qr_request_image").assertDoesNotExist()
        composeRule.onNodeWithTag("qr_render_error_card")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("retry_qr_render_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        assertEquals(1, retryClicks)
    }

    @Test
    fun qrGenerationError_showsRetryCardAndTriggersRegeneration() {
        var retryClicks by mutableIntStateOf(0)
        val uiState by mutableStateOf(
            sampleOnboardingState(
                step = OnboardingActivationStep.DEMO_QR,
                pendingQr = null,
                qrGenerationError = "Metadata katalog belum tersedia untuk permintaan QR."
            )
        )

        composeRule.setContent {
            PosParfumTheme {
                DeviceActivationScreen(
                    state = uiState,
                    onSelectRequestType = {},
                    onGenerateQrRequest = { retryClicks++ },
                    onQrResponseChange = {},
                    onSubmitQrResponse = {},
                    onSelectDebugSimulationOption = {},
                    onSimulateDebugQrResponse = {},
                    onGoToLogin = {},
                    onBack = null,
                    onDismissBanner = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("qr_request_error_card")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("qr_request_error_text")
            .performScrollTo()
            .assertTextContains("Metadata katalog belum tersedia", substring = true)
        composeRule.onNodeWithTag("retry_qr_request_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        assertEquals(1, retryClicks)
    }

    @Test
    fun toImageBitmap_hasWhiteQuietZoneAndPureBlackAndWhiteModules() {
        ApplicationProvider.getApplicationContext<Context>()
        val now = System.currentTimeMillis()
        val wire = QrPayloadSerializer.encodeRequestToWire(
            sampleV2Request(issuedAt = now, expiresAt = now + 540_000L)
        )
        val encoded = QrCodeEncoder.encode(wire) as QrCodeEncodeResult.Success
        val bitmap = QrCodeEncoder.toImageBitmap(encoded.matrix)
        val pixelMap = bitmap.toPixelMap()

        assertEquals(encoded.matrix.size + QrCodeEncoder.DEFAULT_QUIET_ZONE_MODULES * 2, pixelMap.width)
        assertEquals(pixelMap.width, pixelMap.height)
        assertEquals(Color.White, pixelMap[0, 0])
        assertEquals(Color.White, pixelMap[pixelMap.width - 1, pixelMap.height - 1])

        var sawBlack = false
        for (y in 0 until pixelMap.height) {
            for (x in 0 until pixelMap.width) {
                val pixel = pixelMap[x, y]
                assertTrue(pixel == Color.White || pixel == Color.Black)
                if (pixel == Color.Black) sawBlack = true
            }
        }
        assertTrue(sawBlack)
    }

    private fun sampleOnboardingState(
        step: OnboardingActivationStep,
        pendingQr: PendingQrUiState? = null,
        qrGenerationError: String? = null
    ): T04UiState {
        return T04UiState(
            currentScreen = T04Screen.DEVICE_ACTIVATION,
            productId = "pos-parfum-matrix",
            hasTrustedPublicKey = true,
            currentDeviceId = DeviceId("dev-ui-001"),
            deviceActivationState = DeviceActivationState.UNACTIVATED,
            tenant = TenantProfile(
                id = TenantId("tenant-ui-001"),
                tenantCode = "TKO01",
                storeName = "Toko Melati Parfum",
                ownerName = "Rini",
                whatsapp = "+6281234567890",
                status = TenantStatus.ACTIVE,
                registeredAtEpochMillis = 1_760_000_000_000L,
                createdAtEpochMillis = 1_760_000_000_000L,
                updatedAtEpochMillis = 1_760_000_000_000L
            ),
            onboardingActivationStep = step,
            selectedQrRequestType = if (step == OnboardingActivationStep.PAID_QR) {
                QrRequestType.ACTIVATE_LICENSE
            } else {
                QrRequestType.ACTIVATE_TRIAL
            },
            pendingQr = pendingQr,
            qrGenerationError = qrGenerationError,
            isDebugSimulationAvailable = false,
            selectedDebugSimulationOption = SimulatedQrLicenseOption.DEMO_14_DAYS
        )
    }

    private fun sampleManagementState(
        now: Long,
        selectedType: QrRequestType = QrRequestType.ACTIVATE_LICENSE,
        pendingQr: PendingQrUiState? = null
    ): T04UiState {
        return T04UiState(
            currentScreen = T04Screen.DEVICE_ACTIVATION,
            productId = "pos-parfum-matrix",
            hasTrustedPublicKey = true,
            currentDeviceId = DeviceId("dev-ui-001"),
            deviceActivationState = DeviceActivationState.ACTIVE_MATCHED,
            tenant = TenantProfile(
                id = TenantId("tenant-ui-001"),
                tenantCode = "TKO01",
                storeName = "Toko Melati Parfum",
                ownerName = "Rini",
                whatsapp = "+6281234567890",
                status = TenantStatus.ACTIVE,
                registeredAtEpochMillis = now - 86_400_000L,
                createdAtEpochMillis = now - 86_400_000L,
                updatedAtEpochMillis = now - 86_400_000L
            ),
            licenseState = LicenseStateRecord(
                id = "lic-1",
                tenantId = TenantId("tenant-ui-001"),
                planCode = PlanCode.PREMIUM,
                subscriptionStatus = SubscriptionStatus.DEMO,
                demoStartedAtEpochMillis = now - 1_000L,
                demoExpiresAtEpochMillis = now + 13 * 86_400_000L,
                paidPeriodStartedAtEpochMillis = null,
                paidPeriodExpiresAtEpochMillis = null,
                graceExpiresAtEpochMillis = null,
                recoveryMode = false,
                lastVerifiedAtEpochMillis = now,
                lastTrustedTimeEpochMillis = now,
                lastSequence = 1L,
                lastPayload = null,
                lastSignature = null,
                clockAnomaly = false,
                updatedAtEpochMillis = now
            ),
            licenseSummary = LicenseSummaryUi(
                status = SubscriptionStatus.DEMO,
                planCode = PlanCode.PREMIUM,
                isDemoActive = true,
                isTransactionAllowed = true,
                isNotYetActive = false,
                recoveryMode = false,
                clockAnomaly = false,
                demoExpiresAtEpochMillis = now + 13 * 86_400_000L,
                paidPeriodStartedAtEpochMillis = null,
                paidPeriodExpiresAtEpochMillis = null,
                graceExpiresAtEpochMillis = null,
                lastVerifiedAtEpochMillis = now,
                lastSequence = 1L,
                remainingDays = 13L,
                entitlements = setOf(LicenseEntitlement.POS_TRANSACTION)
            ),
            selectedQrRequestType = selectedType,
            pendingQr = pendingQr
        )
    }

    private fun sampleV2Request(
        issuedAt: Long,
        expiresAt: Long,
        type: QrRequestType = QrRequestType.ACTIVATE_TRIAL
    ): QrLicenseRequest {
        val sampleSpki = Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(91) { (it + 3).toByte() })
        val sampleSig = ByteArray(70) { (it + 11).toByte() }
        return QrLicenseRequest(
            schemaVersion = "v2",
            requestId = "req-ui-001",
            challengeId = "ch-ui-001",
            issuedAtEpochMillis = issuedAt,
            expiresAtEpochMillis = expiresAt,
            productId = "pos-parfum-matrix",
            tenantId = TenantId("tenant-ui-001"),
            deviceId = DeviceId("dev-ui-001"),
            deviceFingerprint = "fp-ui-001",
            requestType = type,
            currentSequence = 0L,
            deviceSigningPublicKeySpkiB64 = sampleSpki,
            deviceSigningKeyFingerprintSha256 = "c".repeat(64),
            requestEcdhPublicKeySpkiB64 = sampleSpki,
            catalogVersion = "2026.12.28-prod.1",
            catalogAssetSha256 = "d".repeat(64),
            pairingCode = "48291037",
            requestSignature = sampleSig
        )
    }
}
