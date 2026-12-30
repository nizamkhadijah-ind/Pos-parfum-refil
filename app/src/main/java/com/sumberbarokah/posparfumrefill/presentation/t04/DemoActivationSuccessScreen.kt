package com.sumberbarokah.posparfumrefill.presentation.t04

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.HorizontalDivider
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
import com.sumberbarokah.posparfumrefill.presentation.theme.PosSuccess
import com.sumberbarokah.posparfumrefill.presentation.theme.posSuccessInkColor

@Composable
internal fun DemoActivationSuccessScreen(
    state: T04UiState,
    onContinueToLogin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val summary = state.licenseSummary
    val demoUi = state.demoSuccessUi ?: DemoActivationSuccessUi(
        startedAtEpochMillis = state.licenseState?.demoStartedAtEpochMillis
            ?: state.licenseState?.lastVerifiedAtEpochMillis
            ?: state.currentTimeEpochMillis,
        expiresAtEpochMillis = summary?.demoExpiresAtEpochMillis
            ?: state.licenseState?.demoExpiresAtEpochMillis
            ?: state.currentTimeEpochMillis,
        remainingDays = summary?.remainingDays ?: 14L
    )

    T04AdaptiveContainer(
        modifier = modifier.testTag("demo_success_screen"),
        supportingPane = {
            T04BrandHeader(
                title = "Aktivasi Demo Selesai",
                subtitle = "Perangkat dan lisensi percobaan toko Anda sudah terverifikasi."
            )
            T04StepIndicator(currentStep = 4)
        }
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = PosSuccess.copy(alpha = 0.08f),
            border = BorderStroke(1.5.dp, PosSuccess.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Demo berhasil diaktifkan",
                        tint = posSuccessInkColor(),
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = "Demo Berhasil Diaktifkan!",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = posSuccessInkColor(),
                        modifier = Modifier.testTag("demo_success_title")
                    )
                }

                Text(
                    text = "Selamat datang di POS Parfum. Toko Anda sekarang dapat menggunakan seluruh fitur Premium selama 14 hari.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("demo_success_description")
                )
            }
        }

        T04SectionCard(
            title = "Informasi Masa Percobaan",
            modifier = Modifier.testTag("demo_success_info_card")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Status",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                T04StatusChip(
                    text = "Demo Aktif",
                    severity = MessageSeverity.SUCCESS,
                    modifier = Modifier.testTag("demo_success_status_value")
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            T04InfoRow(
                label = "Tanggal Mulai",
                value = formatDateTimeId(demoUi.startedAtEpochMillis),
                modifier = Modifier.testTag("demo_success_start_date")
            )
            T04InfoRow(
                label = "Tanggal Berakhir",
                value = formatDateTimeId(demoUi.expiresAtEpochMillis),
                modifier = Modifier.testTag("demo_success_end_date")
            )
            T04InfoRow(
                label = "Sisa Masa Demo",
                value = "${demoUi.remainingDays} hari",
                modifier = Modifier.testTag("demo_success_remaining_days")
            )
        }

        T04PrimaryButton(
            text = "Lanjut Masuk",
            onClick = onContinueToLogin,
            icon = Icons.AutoMirrored.Rounded.ArrowForward,
            testTag = "demo_success_continue_login_button"
        )

        Text(
            text = "Anda dapat melihat masa berlaku demo dan informasi berlangganan kapan saja melalui menu Pengaturan.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("demo_success_settings_note")
        )

        Spacer(modifier = Modifier.height(12.dp))
    }
}
