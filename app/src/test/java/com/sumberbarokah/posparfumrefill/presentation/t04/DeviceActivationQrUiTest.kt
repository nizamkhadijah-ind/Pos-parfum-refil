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
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.domain.license.PendingQrRequest
import com.sumberbarokah.posparfumrefill.domain.license.QrLicenseRequest
import com.sumberbarokah.posparfumrefill.domain.license.QrPayloadSerializer
import com.sumberbarokah.posparfumrefill.domain.license.QrRequestType
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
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
    fun activeQrRequest_rendersSquareQrImage_supportingInfoAndPairingCode() {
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

        composeRule.onNodeWithTag("qr_request_status_chip")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNode(
            hasText("Aktif • Sisa", substring = true) and hasAnyAncestor(hasTestTag("qr_request_status_chip")),
            useUnmergedTree = true
        ).assertIsDisplayed()

        composeRule.onNodeWithTag("qr_request_expiry_text")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Berlaku hingga:", substring = true)

        composeRule.onNodeWithTag("qr_scan_instruction_text")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Aplikasi Administrator Platform", substring = true)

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
        var uiState by mutableStateOf(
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
