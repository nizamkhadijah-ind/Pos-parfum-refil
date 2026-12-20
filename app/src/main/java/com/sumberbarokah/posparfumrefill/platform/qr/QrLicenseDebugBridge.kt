package com.sumberbarokah.posparfumrefill.platform.qr

import com.sumberbarokah.posparfumrefill.domain.license.PendingQrRequest
import com.sumberbarokah.posparfumrefill.domain.license.TrustedPublicKeyEntry

/**
 * Pilihan skenario lisensi untuk simulator QR khusus build DEBUG.
 * Bukan konfigurasi produksi dan tidak mengotorisasi transaksi di luar validasi domain normal.
 */
enum class SimulatedQrLicenseOption {
    DEMO_14_DAYS,
    BIASA_30_DAYS,
    PREMIUM_30_DAYS
}

/**
 * Kontrak isolasi build variant untuk verifikasi & simulasi QR lisensi.
 * Source set `main` hanya mendefinisikan kontrak antarmuka tanpa private key atau signer.
 * Implementasi konkret disediakan terpisah oleh `src/debug` dan `src/release`.
 */
interface QrLicenseDebugBridge {
    val isDebugSimulationAvailable: Boolean
    val debugSuccessBannerMessage: String?
        get() = null

    fun trustedPublicKeysForBuild(): List<TrustedPublicKeyEntry>

    fun simulateSignedResponseWire(
        pendingRequest: PendingQrRequest,
        currentSequence: Long,
        option: SimulatedQrLicenseOption,
        nowEpochMillis: Long
    ): String?
}
