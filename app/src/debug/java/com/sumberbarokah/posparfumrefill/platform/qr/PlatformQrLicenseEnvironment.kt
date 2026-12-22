package com.sumberbarokah.posparfumrefill.platform.qr

import com.sumberbarokah.posparfumrefill.domain.license.LicensePolicyEvaluator
import com.sumberbarokah.posparfumrefill.domain.license.PendingQrRequest
import com.sumberbarokah.posparfumrefill.domain.license.QrLicenseResponse
import com.sumberbarokah.posparfumrefill.domain.license.QrPayloadSerializer
import com.sumberbarokah.posparfumrefill.domain.license.TrustedPublicKeyEntry
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.UUID

/**
 * Implementasi KHUSUS DEBUG untuk pengujian alur QR Response di perangkat fisik
 * sebelum Platform Administrator App tersedia.
 *
 * Keamanan & Batas:
 * - Hanya ada di source set `src/debug` (tidak ikut terkompilasi ke APK RELEASE).
 * - Private key ECDSA P-256 dibuat di memori runtime saja; tidak pernah disimpan ke
 *   Room, SharedPreferences, file, log, maupun repository.
 * - Response tetap ditandatangani ECDSA P-256 (SHA256withECDSA) dan diproses melalui
 *   encode/decode serta VerifyAndApplyQrResponseUseCase yang sama persis dengan jalur normal.
 */
object PlatformQrLicenseEnvironment {

    private const val DEBUG_KEY_ID = "debug-sim-p256-runtime"
    private const val CURVE_NAME = "secp256r1"
    private const val DAY_MILLIS = 24L * 60L * 60L * 1_000L
    private const val PAID_SIMULATION_DAYS = 30L

    private val runtimeDebugKeyPair: KeyPair by lazy {
        val generator = KeyPairGenerator.getInstance(EcdsaQrSignatureVerifier.KEY_ALGORITHM_EC)
        generator.initialize(ECGenParameterSpec(CURVE_NAME))
        generator.generateKeyPair()
    }

    val bridge: QrLicenseDebugBridge = object : QrLicenseDebugBridge {
        override val isDebugSimulationAvailable: Boolean = true
        override val debugSuccessBannerMessage: String =
            "SIMULASI DEBUG — BUKAN LISENSI PRODUKSI: Verifikasi QR & penyimpanan lokal berhasil."

        override fun trustedPublicKeysForBuild(): List<TrustedPublicKeyEntry> = listOf(
            TrustedPublicKeyEntry(
                keyId = DEBUG_KEY_ID,
                algorithm = EcdsaQrSignatureVerifier.SUPPORTED_ALGORITHM,
                spkiPublicKeyBytes = runtimeDebugKeyPair.public.encoded,
                revoked = false
            )
        )

        override fun simulateSignedResponseWire(
            pendingRequest: PendingQrRequest,
            currentSequence: Long,
            option: SimulatedQrLicenseOption,
            nowEpochMillis: Long
        ): String {
            val (planCode, status, validUntil) = when (option) {
                SimulatedQrLicenseOption.DEMO_14_DAYS -> Triple(
                    PlanCode.PREMIUM,
                    SubscriptionStatus.DEMO,
                    LicensePolicyEvaluator.calculateDemoExpiresAt(nowEpochMillis)
                )
                SimulatedQrLicenseOption.BIASA_30_DAYS -> Triple(
                    PlanCode.BIASA,
                    SubscriptionStatus.ACTIVE,
                    nowEpochMillis + PAID_SIMULATION_DAYS * DAY_MILLIS
                )
                SimulatedQrLicenseOption.PREMIUM_30_DAYS -> Triple(
                    PlanCode.PREMIUM,
                    SubscriptionStatus.ACTIVE,
                    nowEpochMillis + PAID_SIMULATION_DAYS * DAY_MILLIS
                )
            }

            val entitlements = LicensePolicyEvaluator
                .resolveEntitlements(
                    planCode = planCode,
                    effectiveStatus = status,
                    clockAnomaly = false
                )
                .mapTo(linkedSetOf()) { it.name }

            val includeCatalogKey =
                com.sumberbarokah.posparfumrefill.domain.license.LicenseEntitlement.CENTRAL_CATALOG.name in entitlements
            val nextSequence = maxOf(currentSequence + 1L, 1L)
            val unsigned = QrLicenseResponse(
                schemaVersion = QrPayloadSerializer.SUPPORTED_SCHEMA_VERSION,
                responseId = "dbg-res-${UUID.randomUUID()}",
                requestId = pendingRequest.requestId,
                challengeId = pendingRequest.challengeId,
                productId = pendingRequest.productId,
                tenantId = pendingRequest.tenantId,
                deviceId = pendingRequest.deviceId,
                licenseId = "dbg-lic-${pendingRequest.tenantId.value.take(12)}",
                planCode = planCode,
                subscriptionStatus = status,
                entitlements = entitlements,
                issuedAtEpochMillis = nowEpochMillis,
                validFromEpochMillis = nowEpochMillis,
                validUntilEpochMillis = validUntil,
                sequenceNumber = nextSequence,
                keyId = DEBUG_KEY_ID,
                signature = ByteArray(0),
                catalogVersion = if (includeCatalogKey) {
                    com.sumberbarokah.posparfumrefill.platform.centralcatalog.DebugCentralCatalogKeyMaterial.CATALOG_VERSION
                } else {
                    null
                },
                catalogAssetSha256 = if (includeCatalogKey) {
                    com.sumberbarokah.posparfumrefill.platform.centralcatalog.DebugCentralCatalogKeyMaterial.CIPHERTEXT_SHA256
                } else {
                    null
                },
                catalogKeyB64 = if (includeCatalogKey) {
                    com.sumberbarokah.posparfumrefill.platform.centralcatalog.DebugCentralCatalogKeyMaterial.DEBUG_ONLY_CONTENT_KEY_B64
                } else {
                    null
                }
            )

            val canonicalBytes = QrPayloadSerializer.canonicalResponseBytes(unsigned)
            val signer = Signature.getInstance(EcdsaQrSignatureVerifier.SUPPORTED_ALGORITHM)
            signer.initSign(runtimeDebugKeyPair.private)
            signer.update(canonicalBytes)
            val signatureBytes = signer.sign()

            return QrPayloadSerializer.encodeResponseToWire(
                unsigned.copy(signature = signatureBytes)
            )
        }
    }
}
