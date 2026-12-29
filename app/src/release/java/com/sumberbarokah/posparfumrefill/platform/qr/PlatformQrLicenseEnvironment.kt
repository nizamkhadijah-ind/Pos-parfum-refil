package com.sumberbarokah.posparfumrefill.platform.qr

import com.sumberbarokah.posparfumrefill.domain.license.PendingQrRequest
import com.sumberbarokah.posparfumrefill.domain.license.TrustedPublicKeyEntry
import java.util.Base64

/**
 * Implementasi KHUSUS RELEASE untuk verifikasi QR lisensi.
 *
 * Hanya public key ECDSA P-256 Platform Administrator yang dipaketkan.
 * Private key tetap non-exportable di Android Keystore perangkat Administrator.
 * Simulator DEBUG tetap dinonaktifkan pada build RELEASE.
 */
object PlatformQrLicenseEnvironment {

    private const val ADMIN_KEY_ID = "adm-a88d1f1c78ca"
    private const val ADMIN_SIGNATURE_ALGORITHM = "SHA256withECDSA"
    private const val ADMIN_PUBLIC_KEY_SPKI_BASE64 =
        "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEXf2fLc/5ITm8UKHbyo3Bqst8whI6" +
            "cwzv/OaWmRIOj2A4A4JWmoMAdNSvwtsVdFN1WrHaYANz/rioK5kM7TenaQ=="

    private val trustedAdministratorKey = TrustedPublicKeyEntry(
        keyId = ADMIN_KEY_ID,
        algorithm = ADMIN_SIGNATURE_ALGORITHM,
        spkiPublicKeyBytes = Base64.getDecoder().decode(ADMIN_PUBLIC_KEY_SPKI_BASE64),
        revoked = false
    )

    val bridge: QrLicenseDebugBridge = object : QrLicenseDebugBridge {
        override val isDebugSimulationAvailable: Boolean = false

        override fun trustedPublicKeysForBuild(): List<TrustedPublicKeyEntry> =
            listOf(trustedAdministratorKey)

        override fun simulateSignedResponseWire(
            pendingRequest: PendingQrRequest,
            currentSequence: Long,
            option: SimulatedQrLicenseOption,
            nowEpochMillis: Long
        ): String? = null
    }
}
