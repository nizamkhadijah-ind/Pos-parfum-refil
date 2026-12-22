package com.sumberbarokah.posparfumrefill.presentation.t12

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.ui.res.painterResource
import com.sumberbarokah.posparfumrefill.R
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sumberbarokah.posparfumrefill.domain.receipt.BluetoothAvailability
import com.sumberbarokah.posparfumrefill.domain.receipt.PairedPrinterDevice
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptConstants
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptPaperWidth
import com.sumberbarokah.posparfumrefill.domain.receipt.ThermalLine
import com.sumberbarokah.posparfumrefill.domain.receipt.ThermalLineAlign
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.theme.posElevatedSurfaceColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipBorder
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posPrimaryButtonColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posSuccessInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posWarningInkColor

@Composable
fun T12ReceiptDialog(
    state: T12ReceiptUiState,
    onSelectPaperWidth: (ReceiptPaperWidth) -> Unit,
    onSelectPrinter: (String) -> Unit,
    onRefreshPrinters: () -> Unit,
    onRequestBluetoothPermission: () -> Unit,
    onShare: () -> Unit,
    onExportPdf: () -> Unit,
    onPrint: () -> Unit,
    onDismissBanner: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!state.isPrinting && !state.isExportingPdf) onDismiss() },
        containerColor = posElevatedSurfaceColor(),
        modifier = Modifier.testTag("t12_receipt_dialog"),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Struk Transaksi",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    state.snapshot?.let { snap ->
                        Text(
                            text = snap.transactionNumber,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (state.snapshot != null) {
                    ReceiptCopyBadge(isCopy = state.isCopy)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                state.banner?.let { banner ->
                    T12BannerCard(banner = banner, onDismiss = onDismissBanner)
                }

                when {
                    state.isLoading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                    state.snapshot == null -> {
                        Text(
                            text = "Struk tidak dapat dimuat.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    else -> {
                        // Pilihan lebar kertas (baseline 58 mm, opsi 80 mm)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Ukuran Kertas",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ReceiptPaperWidth.entries.forEach { width ->
                                    val selected = state.paperWidth == width
                                    FilterChip(
                                        selected = selected,
                                        enabled = !state.isBusy,
                                        onClick = { onSelectPaperWidth(width) },
                                        colors = posFilterChipColors(),
                                        border = posFilterChipBorder(selected = selected, enabled = !state.isBusy),
                                        label = { Text(width.label) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("t12_paper_width_${width.name}")
                                    )
                                }
                            }
                        }

                        // Preview struk monospaced (mirror dari ReceiptFormatter.buildThermalLines)
                        ReceiptPaperPreviewCard(
                            lines = state.previewLines,
                            paperWidth = state.paperWidth
                        )

                        // Catatan privasi kontak pelanggan
                        if (!state.snapshot.customerContactSnapshot.isNullOrBlank()) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("t12_privacy_note")
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Info,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = ReceiptConstants.PRIVACY_CONTACT_NOTE,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        // Tombol Bagikan & Simpan PDF
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onShare,
                                enabled = !state.isBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("t12_share_receipt_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Bagikan", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = onExportPdf,
                                enabled = !state.isBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("t12_export_pdf_button")
                            ) {
                                if (state.isExportingPdf) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_receipt_pdf),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Bagian Printer Bluetooth Classic SPP (paired-only)
                        BluetoothPrinterSection(
                            state = state,
                            onSelectPrinter = onSelectPrinter,
                            onRefreshPrinters = onRefreshPrinters,
                            onRequestBluetoothPermission = onRequestBluetoothPermission
                        )

                        Button(
                            onClick = onPrint,
                            enabled = !state.isBusy &&
                                state.bluetoothAvailability == BluetoothAvailability.READY &&
                                state.selectedPrinter != null &&
                                state.selectedPrinter?.isBleOnly == false,
                            colors = posPrimaryButtonColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("t12_print_bluetooth_button")
                        ) {
                            if (state.isPrinting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Mencetak...")
                            } else {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_receipt_print),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    if (state.isCopy) {
                                        "Cetak Ulang (SALINAN)"
                                    } else {
                                        "Cetak Bluetooth (${state.paperWidth.label})"
                                    }
                                )
                            }
                        }

                        val historyNote = buildString {
                            append("Dicetak: ${state.snapshot.printCount}x • PDF: ${state.snapshot.pdfExportCount}x")
                        }
                        Text(
                            text = historyNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !state.isPrinting && !state.isExportingPdf,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t12_close_receipt_button")
            ) {
                Text("Tutup")
            }
        }
    )
}

@Composable
private fun ReceiptCopyBadge(isCopy: Boolean) {
    val bgColor = if (isCopy) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val textColor = if (isCopy) posWarningInkColor() else posSuccessInkColor()
    Surface(
        shape = MaterialTheme.shapes.small,
        color = bgColor,
        modifier = Modifier.testTag("t12_copy_badge")
    ) {
        Text(
            text = if (isCopy) ReceiptConstants.LABEL_COPY else ReceiptConstants.LABEL_ORIGINAL,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = textColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun ReceiptPaperPreviewCard(
    lines: List<ThermalLine>,
    paperWidth: ReceiptPaperWidth
) {
    val fontSize = if (paperWidth == ReceiptPaperWidth.MM_80) 8.5.sp else 10.sp
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = Color.White,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("t12_receipt_preview")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White)
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            lines.forEach { line ->
                Text(
                    text = line.text,
                    fontFamily = FontFamily.Monospace,
                    fontSize = if (line.doubleHeight) fontSize * 1.15f else fontSize,
                    lineHeight = if (line.doubleHeight) fontSize * 1.35f else fontSize * 1.25f,
                    fontWeight = if (line.bold) FontWeight.Bold else FontWeight.Normal,
                    color = Color(0xFF111827),
                    textAlign = if (line.align == ThermalLineAlign.CENTER) TextAlign.Center else TextAlign.Start,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun BluetoothPrinterSection(
    state: T12ReceiptUiState,
    onSelectPrinter: (String) -> Unit,
    onRefreshPrinters: () -> Unit,
    onRequestBluetoothPermission: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Printer Thermal Bluetooth (SPP)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                )
                Text(
                    text = "Hanya perangkat yang sudah dipasangkan (paired)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onRefreshPrinters,
                enabled = !state.isBusy,
                modifier = Modifier.testTag("t12_refresh_printers_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Muat ulang daftar printer Bluetooth"
                )
            }
        }

        when (state.bluetoothAvailability) {
            BluetoothAvailability.UNSUPPORTED -> {
                PrinterInfoNote("Perangkat ini tidak mendukung Bluetooth Classic SPP. Gunakan fitur Bagikan atau Simpan PDF.")
            }
            BluetoothAvailability.DISABLED -> {
                PrinterInfoNote("Bluetooth sedang nonaktif. Aktifkan Bluetooth di perangkat lalu ketuk ikon muat ulang.")
            }
            BluetoothAvailability.PERMISSION_REQUIRED -> {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PrinterInfoNote("Izin Bluetooth diperlukan untuk membaca daftar printer yang sudah dipasangkan.")
                    OutlinedButton(
                        onClick = onRequestBluetoothPermission,
                        enabled = !state.isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("t12_request_bt_permission_button")
                    ) {
                        Text("Berikan Izin Bluetooth")
                    }
                }
            }
            BluetoothAvailability.NO_PAIRED_DEVICES -> {
                PrinterInfoNote("Belum ada printer yang dipasangkan. Pasangkan printer thermal 58 mm/80 mm di Pengaturan Bluetooth Android lalu muat ulang.")
            }
            BluetoothAvailability.READY -> {
                state.pairedPrinters.forEach { device ->
                    PairedPrinterRow(
                        device = device,
                        selected = state.selectedPrinterAddress.equals(device.address, ignoreCase = true),
                        enabled = !state.isBusy && !device.isBleOnly,
                        onClick = { onSelectPrinter(device.address) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PairedPrinterRow(
    device: PairedPrinterDevice,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag("t12_printer_row_${device.address}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(
                selected = selected,
                enabled = enabled,
                onClick = if (enabled) onClick else null
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = if (device.isBleOnly) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (device.isBleOnly) {
                        "${device.address} • BLE-only (tidak didukung SPP)"
                    } else {
                        device.address
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (device.isBleOnly) posWarningInkColor() else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PrinterInfoNote(text: String) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(10.dp)
        )
    }
}

@Composable
private fun T12BannerCard(
    banner: T12Banner,
    onDismiss: () -> Unit
) {
    val bgColor = when (banner.severity) {
        MessageSeverity.ERROR -> MaterialTheme.colorScheme.errorContainer
        MessageSeverity.WARNING -> MaterialTheme.colorScheme.secondaryContainer
        MessageSeverity.SUCCESS,
        MessageSeverity.INFO -> MaterialTheme.colorScheme.primaryContainer
    }
    val fgColor = when (banner.severity) {
        MessageSeverity.ERROR -> MaterialTheme.colorScheme.onErrorContainer
        MessageSeverity.WARNING -> MaterialTheme.colorScheme.onSecondaryContainer
        MessageSeverity.SUCCESS,
        MessageSeverity.INFO -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = bgColor,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("t12_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = banner.message,
                style = MaterialTheme.typography.bodySmall,
                color = fgColor,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Tutup pesan",
                    tint = fgColor,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
