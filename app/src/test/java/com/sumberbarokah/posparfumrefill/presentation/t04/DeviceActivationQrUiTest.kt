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
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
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
    fun activeQrRequest_rendersClearHierarchy_threeStatuses_squareQr_andCollapsibleCodeDetail() {
        val now = System.currentTimeMillis()
        val request = sampleV2Request(issuedAt = now, expiresAt = now + 540_000L)
        val wire = QrPayloadSerializer.encodeRequestToWire(request)

        val state = sampleActivationState(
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

        // 1. Header & Three Separated Statuses
        composeRule.onNodeWithText("Aktivasi & Lisensi")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("Status Toko dan Perangkat")
            .performScrollTo()
            .assertIsDisplayed()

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

        // 2. Permintaan Aktivasi Card & Status
        composeRule.onNodeWithTag("qr_request_result_title")
            .performScrollTo()
            .assertTextContains("Permintaan Aktivasi", substring = false)

        composeRule.onNodeWithTag("qr_request_status_chip")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNode(
            hasText("QR Aktif · Sisa", substring = true) and hasAnyAncestor(hasTestTag("qr_request_status_chip")),
            useUnmergedTree = true
        ).assertIsDisplayed()

        composeRule.onNodeWithTag("qr_request_expiry_text")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Berlaku hingga:", substring = true)

        composeRule.onNodeWithTag("qr_scan_instruction_text")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains(
                "Pindai kode QR ini menggunakan aplikasi Administrator untuk memproses permintaan aktivasi.",
                substring = false
            )

        // Generate new button disabled while active same-type QR exists
        composeRule.onNodeWithTag("generate_qr_request_button")
            .performScrollTo()
            .assertIsNotEnabled()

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

        // Long wire code hidden by default, shown on Lihat Detail Kode click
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

        // 3. Verifikasi Balasan Administrator section
        composeRule.onNodeWithText("Verifikasi Balasan Administrator")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("verify_admin_instruction_text")
            .performScrollTo()
            .assertTextContains(
                "Setelah permintaan disetujui administrator, pindai QR balasan atau tempelkan kode balasan yang diterima.",
                substring = false
            )
        composeRule.onNodeWithTag("scan_qr_response_button")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("pick_qr_image_button")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("qr_response_input")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("verify_qr_response_button")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun groupedRequestTypes_andSwitchingTypeReEnablesGenerateButton() {
        val now = System.currentTimeMillis()
        val request = sampleV2Request(issuedAt = now, expiresAt = now + 540_000L)
        val wire = QrPayloadSerializer.encodeRequestToWire(request)

        var currentState by mutableStateOf(
            sampleActivationState(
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
                    onDismissBanner = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Aktivasi").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Pengelolaan Lisensi").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Pengelolaan Perangkat").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("qr_type_chip_sync_license_status")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Pemeriksaan Status & Masa Berlaku", substring = false)
        composeRule.onNodeWithTag("qr_type_chip_recover_license")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Pulihkan Lisensi", substring = false)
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
        val activeState = T04UiState(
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
            isLastQrRequestUsed = true,
            qrVerificationStatus = QrVerificationStatusUi(
                state = QrVerificationResultState.SUCCESS,
                title = "Berhasil",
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
            hasText("Berhasil", substring = true) and hasAnyAncestor(hasTestTag("qr_verification_status_card")),
            useUnmergedTree = true
        ).assertIsDisplayed()
    }

    @Test
    fun compactPhoneScreen_320dp_doesNotClipQrImage() {
        val now = System.currentTimeMillis()
        val request = sampleV2Request(issuedAt = now, expiresAt = now + 540_000L)
        val wire = QrPayloadSerializer.encodeRequestToWire(request)

        val state = sampleActivationState(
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

        val state = sampleActivationState(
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

        val state = sampleActivationState(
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

        val state = sampleActivationState(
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
            sampleActivationState(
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

    private fun sampleActivationState(
        pendingQr: PendingQrUiState?,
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
            selectedQrRequestType = QrRequestType.ACTIVATE_TRIAL,
            pendingQr = pendingQr,
            qrGenerationError = qrGenerationError,
            isDebugSimulationAvailable = false,
            selectedDebugSimulationOption = SimulatedQrLicenseOption.DEMO_14_DAYS
        )
    }

    private fun sampleV2Request(issuedAt: Long, expiresAt: Long): QrLicenseRequest {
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
            requestType = QrRequestType.ACTIVATE_TRIAL,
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
