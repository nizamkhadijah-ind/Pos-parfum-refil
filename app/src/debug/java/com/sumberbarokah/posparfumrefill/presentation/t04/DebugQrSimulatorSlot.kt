package com.sumberbarokah.posparfumrefill.presentation.t04

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.platform.qr.SimulatedQrLicenseOption
import com.sumberbarokah.posparfumrefill.presentation.theme.PosWarning
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipBorder
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posWarningInkColor

/**
 * UI Simulator QR Response KHUSUS source set DEBUG.
 * Tidak dikompilasi ke build RELEASE.
 */
internal object DebugQrSimulatorSlot {

    @OptIn(ExperimentalLayoutApi::class)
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
        if (!isAvailable) return

        Surface(
            modifier = modifier
                .fillMaxWidth()
                .testTag("debug_qr_simulator_card"),
            shape = MaterialTheme.shapes.large,
            color = PosWarning.copy(alpha = 0.08f),
            border = BorderStroke(1.5.dp, PosWarning.copy(alpha = 0.65f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val warningInk = posWarningInkColor()
                    Icon(
                        imageVector = Icons.Rounded.Warning,
                        contentDescription = "Peringatan simulasi debug",
                        tint = warningInk,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "SIMULASI DEBUG — BUKAN LISENSI PRODUKSI",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = warningInk,
                        modifier = Modifier.testTag("debug_simulator_warning_label")
                    )
                }

                Text(
                    text = "Alat uji sementara khusus build DEBUG. Respons dibuat dari QR Request aktif, ditandatangani ECDSA P-256 runtime, lalu diverifikasi dan disimpan melalui jalur VerifyAndApplyQrResponseUseCase normal.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SimulatedQrLicenseOption.entries.forEach { option ->
                        val selected = selectedOption == option
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectOption(option) },
                            label = { Text(optionLabel(option)) },
                            colors = posFilterChipColors(),
                            border = posFilterChipBorder(selected = selected),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("debug_sim_option_${option.name.lowercase()}")
                        )
                    }
                }

                T04PrimaryButton(
                    text = "Simulasikan & Verifikasi QR Response",
                    onClick = onSimulateAndVerify,
                    isLoading = isSubmitting,
                    enabled = hasPendingRequest && !isSubmitting,
                    icon = Icons.Rounded.Build,
                    testTag = "debug_simulate_qr_button"
                )
            }
        }
    }

    private fun optionLabel(option: SimulatedQrLicenseOption): String = when (option) {
        SimulatedQrLicenseOption.DEMO_14_DAYS -> "Demo 14 Hari (Premium)"
        SimulatedQrLicenseOption.BIASA_30_DAYS -> "Aktif Biasa 30 Hari"
        SimulatedQrLicenseOption.PREMIUM_30_DAYS -> "Aktif Premium 30 Hari"
    }
}
