package com.sumberbarokah.posparfumrefill.presentation.t04

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.sumberbarokah.posparfumrefill.platform.qr.SimulatedQrLicenseOption

/**
 * Stub kosong KHUSUS source set RELEASE.
 * Memastikan tidak ada tombol, label, maupun kode simulator DEBUG pada build RELEASE.
 */
internal object DebugQrSimulatorSlot {
    @Composable
    fun Content(
        isAvailable: Boolean,
        hasPendingRequest: Boolean,
        isSubmitting: Boolean,
        selectedOption: SimulatedQrLicenseOption,
        onSelectOption: (SimulatedQrLicenseOption) -> Unit,
        onSimulateAndVerify: () -> Unit,
        modifier: Modifier = Modifier
    ) {
        // No-op in RELEASE builds
    }
}
