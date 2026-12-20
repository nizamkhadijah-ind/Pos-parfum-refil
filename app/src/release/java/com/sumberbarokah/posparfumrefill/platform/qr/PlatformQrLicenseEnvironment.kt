package com.sumberbarokah.posparfumrefill.platform.qr

import com.sumberbarokah.posparfumrefill.domain.license.PendingQrRequest
import com.sumberbarokah.posparfumrefill.domain.license.TrustedPublicKeyEntry

/**
 * Implementasi KHUSUS RELEASE untuk verifikasi QR lisensi.
 *
 * Isolasi Keamanan:
 * - Tidak memuat private signing key, keypair generator, signer, maupun simulator DEBUG.
 * - Saat public key resmi Platform Administrator belum tersedia, `trustedPublicKeysForBuild()`
 *   dikosongkan agar seluruh verifikasi QR pada build RELEASE tetap fail-closed.
 */
object PlatformQrLicenseEnvironment {

    val bridge: QrLicenseDebugBridge = object : QrLicenseDebugBridge {
        override val isDebugSimulationAvailable: Boolean = false

        override fun trustedPublicKeysForBuild(): List<TrustedPublicKeyEntry> = emptyList()

        override fun simulateSignedResponseWire(
            pendingRequest: PendingQrRequest,
            currentSequence: Long,
            option: SimulatedQrLicenseOption,
            nowEpochMillis: Long
        ): String? = null
    }
}
