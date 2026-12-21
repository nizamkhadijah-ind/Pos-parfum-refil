package com.sumberbarokah.posparfumrefill.presentation.t07

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.presentation.theme.PosSuccess
import com.sumberbarokah.posparfumrefill.presentation.theme.posOutlinedTextFieldColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posPrimaryButtonColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posSuccessInkColor

/**
 * Layar konfigurasi khusus OWNER untuk tabel methanol_wash_config.
 *
 * Aturan bisnis:
 * - Hanya OWNER yang boleh membuka atau mengubah konfigurasi.
 * - Tidak ada kolom harga layanan karena cuci botol selalu gratis bagi pelanggan.
 * - Perubahan konfigurasi tidak mengubah snapshot keranjang yang sudah dibuat sebelumnya.
 */
@Composable
fun MethanolWashConfigScreen(
    state: T07UiState,
    isWide: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onMlPerBottleChange: (String) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val form = state.ownerWashConfigForm

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("t07_wash_config_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = if (isWide) 680.dp else 600.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!state.isOwner) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t07_wash_config_denied"),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Akses ditolak",
                            tint = MaterialTheme.colorScheme.error
                        )
                        Column {
                            Text(
                                text = "Khusus Pemilik Toko",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Hanya akun OWNER yang dapat membuka dan mengubah pengaturan layanan cuci botol metanol.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                return@Column
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Pengaturan Cuci Botol Metanol",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Layanan cuci botol selalu gratis bagi pelanggan. Tidak ada harga jual layanan.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Aktifkan Layanan Cuci Botol",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (form.enabled) {
                                    "Kasir dapat memilih cuci botol gratis pada item REFILL dan BOTOL."
                                } else {
                                    "Pilihan cuci botol baru tidak dapat diaktifkan oleh kasir."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = form.enabled,
                            onCheckedChange = onToggleEnabled,
                            enabled = !form.isSaving,
                            modifier = Modifier.testTag("t07_wash_config_enabled_switch")
                        )
                    }

                    OutlinedTextField(
                        value = form.mlPerBottleRaw,
                        onValueChange = onMlPerBottleChange,
                        label = { Text("Takaran metanol per botol (ml)") },
                        placeholder = { Text("Contoh: 5") },
                        supportingText = {
                            Text(
                                text = if (form.enabled) {
                                    "Wajib bilangan bulat positif (> 0 ml). Tidak ditampilkan ke pelanggan."
                                } else {
                                    "Nilai integer ml per botol (disimpan untuk saat layanan diaktifkan kembali)."
                                }
                            )
                        },
                        isError = form.fieldError != null,
                        singleLine = true,
                        enabled = !form.isSaving,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = posOutlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("t07_wash_config_ml_input")
                    )

                    if (form.fieldError != null) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("t07_wash_config_error"),
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.10f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.40f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Warning,
                                    contentDescription = "Kesalahan validasi",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = form.fieldError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    if (form.lastSavedMessage != null) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("t07_wash_config_success"),
                            shape = MaterialTheme.shapes.medium,
                            color = PosSuccess.copy(alpha = 0.10f),
                            border = BorderStroke(1.dp, PosSuccess.copy(alpha = 0.40f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Tersimpan",
                                    tint = posSuccessInkColor(),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = form.lastSavedMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onSave,
                        enabled = !form.isSaving,
                        colors = posPrimaryButtonColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("t07_wash_config_save_button")
                    ) {
                        if (form.isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Menyimpan...")
                        } else {
                            Text("Simpan Konfigurasi")
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Text(
                    text = "Catatan: Perubahan konfigurasi hanya berlaku untuk pilihan cuci botol baru. Snapshot keranjang yang sudah tersimpan tidak ikut berubah. Pengurangan stok dan pencatatan HPP metanol dilakukan atomik saat checkout (T09).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
