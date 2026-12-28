package com.sumberbarokah.posparfumrefill.presentation.t10

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.domain.cash.CashMovementDirection
import com.sumberbarokah.posparfumrefill.domain.cash.CashSessionCalculator
import com.sumberbarokah.posparfumrefill.domain.cash.CashSessionStatus
import com.sumberbarokah.posparfumrefill.domain.cash.CashSessionSummary
import com.sumberbarokah.posparfumrefill.domain.cash.OpenCashSessionLockInfo
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.t05.T05EmptyStateCard
import com.sumberbarokah.posparfumrefill.presentation.t05.T05SectionGroup
import com.sumberbarokah.posparfumrefill.presentation.t05.formatRupiahId
import com.sumberbarokah.posparfumrefill.presentation.theme.PosWarning
import com.sumberbarokah.posparfumrefill.presentation.theme.posActiveMenuColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posBrandAccentColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posErrorInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posInfoBorderColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posInfoSoftContainerColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posOutlinedTextFieldColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posPrimaryButtonColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posSuccessInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posWarningInkColor
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val CASH_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern(
    "dd MMM yyyy, HH:mm",
    Locale.Builder().setLanguage("id").setRegion("ID").build()
)

@Composable
fun T10CashScreen(
    state: T10CashUiState,
    isWide: Boolean,
    onRefresh: () -> Unit,
    onDismissBanner: () -> Unit,
    onUpdateOpeningCashRaw: (String) -> Unit,
    onSubmitOpenSession: () -> Unit,
    onOpenMovementDialog: (CashMovementDirection) -> Unit,
    onOpenCloseDialog: () -> Unit,
    onSelectSession: (String) -> Unit,
    onOpenOwnerCorrection: (CashSessionSummary) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("t10_cash_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = if (isWide) 840.dp else 600.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            state.banner?.let { banner ->
                T10BannerCard(banner = banner, onDismiss = onDismissBanner)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Buka dan Tutup Sesi Kas",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Catat kas awal, pergerakan kas, hitung kas ekspektasi (tunai saja), dan tutup shift.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("t10_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Muat ulang data sesi kas"
                    )
                }
            }

            if (state.isLoading && state.activeState == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else {
                val ownActive = state.ownActiveSummary
                val lockingOpen = state.activeState?.lockingOpenSession

                when {
                    ownActive != null -> {
                        ActiveCashSessionCard(
                            summary = ownActive,
                            canRecordMovement = state.canRecordMovement,
                            canCloseSession = state.canManageOwnSession,
                            onOpenMovementIn = { onOpenMovementDialog(CashMovementDirection.IN) },
                            onOpenMovementOut = { onOpenMovementDialog(CashMovementDirection.OUT) },
                            onOpenCloseDialog = onOpenCloseDialog
                        )
                    }
                    lockingOpen != null -> {
                        LockingOpenSessionBanner(lockInfo = lockingOpen)
                    }
                    else -> {
                        OpenCashSessionCard(
                            openingCashRaw = state.openingCashRaw,
                            canOpenSession = state.canManageOwnSession,
                            isSubmitting = state.isSubmitting,
                            onUpdateOpeningCashRaw = onUpdateOpeningCashRaw,
                            onSubmitOpenSession = onSubmitOpenSession
                        )
                    }
                }
            }

            state.selectedSummary?.let { summary ->
                CashSessionSummaryDetailSection(
                    summary = summary,
                    canOwnerCorrect = state.canOwnerCorrect && summary.session.status == CashSessionStatus.CLOSED,
                    onOpenOwnerCorrection = { onOpenOwnerCorrection(summary) }
                )
            }

            T05SectionGroup(
                title = if (state.isOwner) "Riwayat Sesi Kas Toko" else "Riwayat Sesi Kas Saya",
                subtitle = if (state.isOwner) {
                    "Pemilik toko dapat melihat seluruh sesi kas dan mencatat koreksi pada sesi yang sudah ditutup.\nKoreksi disimpan sebagai catatan baru tanpa menghapus riwayat sebelumnya."
                } else {
                    "Menampilkan sesi kas yang Anda buka. Ketuk untuk melihat rincian pergerakan."
                },
                modifier = Modifier.testTag("t10_session_history_list")
            ) {
                if (state.sessionHistory.isEmpty()) {
                    T05EmptyStateCard(
                        title = "Belum Ada Riwayat Sesi Kas",
                        subtitle = "Buka sesi kas untuk mulai mencatat kas awal, penjualan tunai, dan penutupan shift.",
                        testTag = "t10_history_empty"
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.sessionHistory.forEach { item ->
                            val isSelected = state.selectedSummary?.session?.id == item.session.id
                            CashSessionHistoryRow(
                                summary = item,
                                selected = isSelected,
                                onClick = { onSelectSession(item.session.id) }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun OpenCashSessionCard(
    openingCashRaw: String,
    canOpenSession: Boolean,
    isSubmitting: Boolean,
    onUpdateOpeningCashRaw: (String) -> Unit,
    onSubmitOpenSession: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("t10_open_session_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Buka Sesi Kas Baru",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Setiap kasir membuka dan menutup sesi sendiri. Masukkan jumlah uang tunai awal di laci kas.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!canOpenSession) {
                Text(
                    text = "Izin MANAGE_OWN_CASH_SESSION belum diaktifkan untuk akun ini.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = posErrorInkColor()
                )
            } else {
                OutlinedTextField(
                    value = openingCashRaw,
                    onValueChange = onUpdateOpeningCashRaw,
                    label = { Text("Kas Awal (Rp)") },
                    supportingText = {
                        Text("Masukkan jumlah uang tunai yang tersedia di laci kas saat mulai bertugas.")
                    },
                    prefix = { Text("Rp ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t10_open_cash_input")
                )

                Button(
                    onClick = onSubmitOpenSession,
                    enabled = !isSubmitting,
                    colors = posPrimaryButtonColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("t10_open_session_button")
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text("Buka Sesi Kas")
                }
            }
        }
    }
}

@Composable
private fun LockingOpenSessionBanner(lockInfo: OpenCashSessionLockInfo) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("t10_locking_session_banner"),
        shape = MaterialTheme.shapes.large,
        color = PosWarning.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, PosWarning.copy(alpha = 0.45f))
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
                contentDescription = "Sesi kas terkunci oleh kasir lain",
                tint = posWarningInkColor()
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Sesi Kas Milik ${lockInfo.cashierName} Masih Terbuka",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Dibuka sejak ${formatCashTime(lockInfo.openedAtEpochMillis)}. Sesi aktif tidak dapat diambil alih. Minta kasir tersebut menutup sesi sebelum Anda membuka sesi baru.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveCashSessionCard(
    summary: CashSessionSummary,
    canRecordMovement: Boolean,
    canCloseSession: Boolean,
    onOpenMovementIn: () -> Unit,
    onOpenMovementOut: () -> Unit,
    onOpenCloseDialog: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("t10_active_session_card"),
        shape = MaterialTheme.shapes.large,
        color = posInfoSoftContainerColor(),
        border = BorderStroke(1.dp, posInfoBorderColor())
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Sesi Kas Aktif • ${summary.session.cashierName}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Dibuka ${formatCashTime(summary.session.openedAtEpochMillis)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusBadge(status = summary.session.status)
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Ekspektasi Kas Laci Saat Ini",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formatRupiahId(summary.expectedCash),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = posBrandAccentColor(),
                    modifier = Modifier.testTag("t10_expected_cash_text")
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (canRecordMovement) {
                    OutlinedButton(
                        onClick = onOpenMovementIn,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("t10_open_movement_in_button")
                    ) {
                        Text("+ Kas Masuk")
                    }
                    OutlinedButton(
                        onClick = onOpenMovementOut,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("t10_open_movement_out_button")
                    ) {
                        Text("- Kas Keluar")
                    }
                }
                if (canCloseSession) {
                    Button(
                        onClick = onOpenCloseDialog,
                        colors = posPrimaryButtonColors(),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("t10_open_close_session_button")
                    ) {
                        Text("Tutup Kas")
                    }
                }
            }
        }
    }
}

@Composable
private fun CashSessionSummaryDetailSection(
    summary: CashSessionSummary,
    canOwnerCorrect: Boolean,
    onOpenOwnerCorrection: () -> Unit
) {
    T05SectionGroup(
        title = "Rincian Sesi (${summary.session.cashierName})",
        subtitle = "Dibuka ${formatCashTime(summary.session.openedAtEpochMillis)}" +
            (summary.session.closedAtEpochMillis?.let { " • Ditutup ${formatCashTime(it)}" } ?: " • Masih OPEN"),
        modifier = Modifier.testTag("t10_summary_detail_section")
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SummaryKeyValueRow("Kas Awal", formatRupiahId(summary.session.openingCash))
                SummaryKeyValueRow(
                    "Penjualan Tunai (CASH)",
                    "+ ${formatRupiahId(summary.cashSalesTotal)}",
                    valueColor = posSuccessInkColor()
                )
                SummaryKeyValueRow(
                    "Kas Masuk Non-Penjualan",
                    "+ ${formatRupiahId(summary.nonSaleCashInTotal)}",
                    valueColor = posSuccessInkColor()
                )
                SummaryKeyValueRow(
                    "Kas Keluar Non-Penjualan",
                    "- ${formatRupiahId(summary.nonSaleCashOutTotal)}",
                    valueColor = posWarningInkColor()
                )
                SummaryKeyValueRow(
                    "Refund Tunai (CASH)",
                    "- ${formatRupiahId(summary.cashRefundsTotal)}",
                    valueColor = posErrorInkColor()
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                SummaryKeyValueRow(
                    "Kas Ekspektasi Laci",
                    formatRupiahId(summary.expectedCash),
                    bold = true,
                    valueColor = posBrandAccentColor()
                )

                if (summary.session.status == CashSessionStatus.CLOSED) {
                    val originalPhysical = summary.session.physicalCash ?: Rupiah.ZERO
                    val originalVariance = summary.session.variance ?: 0L
                    SummaryKeyValueRow(
                        "Kas Fisik Tercatat",
                        formatRupiahId(originalPhysical),
                        bold = true
                    )
                    SummaryKeyValueRow(
                        "Selisih Awal",
                        CashSessionCalculator.formatRupiahSigned(originalVariance),
                        bold = true,
                        valueColor = varianceColor(originalVariance)
                    )
                    summary.session.varianceReason?.let { reason ->
                        Text(
                            text = "Alasan selisih: $reason",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (summary.nonCashSalesTotal.amount > 0L || summary.nonCashRefundsTotal.amount > 0L) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Text(
                        text = "Info Non-Tunai (Tidak Memengaruhi Kas Laci): Transfer ${formatRupiahId(summary.transferSalesTotal)} • QRIS ${formatRupiahId(summary.qrisSalesTotal)}" +
                            if (summary.nonCashRefundsTotal.amount > 0L) {
                                " • Refund Non-Tunai ${formatRupiahId(summary.nonCashRefundsTotal)}"
                            } else {
                                ""
                            },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("t10_non_cash_info_text")
                    )
                }

                if (canOwnerCorrect) {
                    OutlinedButton(
                        onClick = onOpenOwnerCorrection,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("t10_owner_correction_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Catat Koreksi Pemilik (Audit Trail)")
                    }
                }
            }
        }

        if (summary.corrections.isNotEmpty()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("t10_owner_corrections_card"),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Riwayat Koreksi Pemilik (${summary.corrections.size})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    summary.corrections.forEachIndexed { idx, corr ->
                        if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "${corr.actorName} • ${formatCashTime(corr.occurredAtEpochMillis)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Kas fisik: ${formatRupiahId(corr.oldPhysicalCash)} → ${formatRupiahId(corr.newPhysicalCash)} (Selisih baru: ${CashSessionCalculator.formatRupiahSigned(corr.newVariance)})",
                                style = MaterialTheme.typography.bodySmall,
                                color = posBrandAccentColor()
                            )
                            Text(
                                text = "Alasan: ${corr.reason}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("t10_movements_card"),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Buku Pergerakan Kas (${summary.movements.size})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (summary.movements.isEmpty()) {
                    Text(
                        text = "Belum ada pergerakan kas pada sesi ini.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    summary.movements.forEachIndexed { idx, mv ->
                        if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${mv.category.labelId} • ${mv.reason}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${mv.actorName} • ${formatCashTime(mv.occurredAtEpochMillis)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = (if (mv.direction == CashMovementDirection.IN) "+ " else "- ") + formatRupiahId(mv.amount),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (mv.direction == CashMovementDirection.IN) posSuccessInkColor() else posErrorInkColor()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CashSessionHistoryRow(
    summary: CashSessionSummary,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .testTag("t10_history_item_${summary.session.id}"),
        shape = MaterialTheme.shapes.large,
        color = if (selected) posActiveMenuColor() else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) posBrandAccentColor() else MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = summary.session.cashierName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatCashTime(summary.session.openedAtEpochMillis),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Ekspektasi: ${formatRupiahId(summary.expectedCash)}" +
                        (summary.effectivePhysicalCash?.let { " • Fisik: ${formatRupiahId(it)}" } ?: ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusBadge(status = summary.session.status)
        }
    }
}

@Composable
private fun SummaryKeyValueRow(
    label: String,
    value: String,
    bold: Boolean = false,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (bold) {
                MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
            } else {
                MaterialTheme.typography.bodyMedium
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = if (bold) {
                MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
            } else {
                MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
            },
            color = valueColor
        )
    }
}

@Composable
private fun StatusBadge(status: CashSessionStatus) {
    val bgColor = if (status == CashSessionStatus.OPEN) {
        posSuccessInkColor().copy(alpha = 0.14f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val textColor = if (status == CashSessionStatus.OPEN) {
        posSuccessInkColor()
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        shape = MaterialTheme.shapes.small,
        color = bgColor
    ) {
        Text(
            text = status.name,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = textColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun T10BannerCard(
    banner: T10Banner,
    onDismiss: () -> Unit
) {
    val borderColor = when (banner.severity) {
        MessageSeverity.SUCCESS -> posSuccessInkColor()
        MessageSeverity.WARNING -> posWarningInkColor()
        MessageSeverity.ERROR -> posErrorInkColor()
        MessageSeverity.INFO -> posBrandAccentColor()
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("t10_banner"),
        shape = MaterialTheme.shapes.medium,
        color = borderColor.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, borderColor.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = "Notifikasi sesi kas",
                tint = borderColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = banner.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Tutup notifikasi"
                )
            }
        }
    }
}

@Composable
private fun varianceColor(variance: Long): Color = when {
    variance == 0L -> posSuccessInkColor()
    variance > 0L -> posWarningInkColor()
    else -> posErrorInkColor()
}

private fun formatCashTime(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(CASH_TIME_FORMATTER)
