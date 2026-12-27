package com.sumberbarokah.posparfumrefill.presentation.t14

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.domain.report.BasicFinancialReport
import com.sumberbarokah.posparfumrefill.domain.report.BasicReportCalculator
import com.sumberbarokah.posparfumrefill.domain.report.BasicReportPeriodBoundary
import com.sumberbarokah.posparfumrefill.domain.report.ReportPeriodPreset
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.t05.T05EmptyStateCard
import com.sumberbarokah.posparfumrefill.presentation.theme.posErrorInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posOutlinedTextFieldColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posPrimaryButtonColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posSuccessInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posWarningInkColor
import java.time.ZoneId

@Composable
fun T14BasicReportScreen(
    state: T14ReportUiState,
    isWide: Boolean,
    onSelectPreset: (ReportPeriodPreset) -> Unit,
    onUpdateCustomDates: (String, String) -> Unit,
    onApplyCustomRange: () -> Unit,
    onRefresh: () -> Unit,
    onDismissBanner: () -> Unit,
    onSelectTab: (ReportTab) -> Unit = {},
    onSelectExpiryThreshold: (Int) -> Unit = {},
    onSelectReorderThreshold: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val maxContentWidth = if (isWide) 880.dp else 600.dp
    val zone = remember(state.zoneId) {
        try {
            ZoneId.of(state.zoneId)
        } catch (_: Exception) {
            ZoneId.systemDefault()
        }
    }
    val rangeLabel = remember(state.appliedStartEpochMillis, state.appliedEndEpochMillis, zone) {
        BasicReportPeriodBoundary.formatRangeLabel(
            startEpochMillis = state.appliedStartEpochMillis,
            endEpochMillis = state.appliedEndEpochMillis,
            zoneId = zone
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("t14_report_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = maxContentWidth),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!state.canViewReport) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t14_report_locked_card"),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Laporan khusus pemilik",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(24.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Akses Terbatas — Khusus Pemilik Toko (OWNER)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = "Laporan penjualan bersih, HPP FIFO, laba kotor, biaya operasional, laba operasional, dan nilai persediaan hanya dapat dilihat oleh OWNER aktif.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
                return@Column
            }

            // Header bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Laporan Keuangan & Stok",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Periode: $rangeLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("t14_report_period_label")
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("t14_report_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Muat ulang laporan"
                    )
                }
            }

            // Period selector chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PresetChip(
                    label = "Hari Ini",
                    selected = state.selectedPreset == ReportPeriodPreset.TODAY,
                    onClick = { onSelectPreset(ReportPeriodPreset.TODAY) },
                    testTag = "t14_period_today"
                )
                PresetChip(
                    label = "7 Hari",
                    selected = state.selectedPreset == ReportPeriodPreset.LAST_7_DAYS,
                    onClick = { onSelectPreset(ReportPeriodPreset.LAST_7_DAYS) },
                    testTag = "t14_period_7days"
                )
                PresetChip(
                    label = "Bulan Ini",
                    selected = state.selectedPreset == ReportPeriodPreset.THIS_MONTH,
                    onClick = { onSelectPreset(ReportPeriodPreset.THIS_MONTH) },
                    testTag = "t14_period_month"
                )
                PresetChip(
                    label = "Custom",
                    selected = state.selectedPreset == ReportPeriodPreset.CUSTOM,
                    onClick = { onSelectPreset(ReportPeriodPreset.CUSTOM) },
                    testTag = "t14_period_custom"
                )
            }

            if (state.selectedPreset == ReportPeriodPreset.CUSTOM) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = state.customStartDateIso,
                                onValueChange = { onUpdateCustomDates(it, state.customEndDateIso) },
                                label = { Text("Mulai (YYYY-MM-DD)") },
                                singleLine = true,
                                colors = posOutlinedTextFieldColors(),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("t14_custom_start_input")
                            )
                            OutlinedTextField(
                                value = state.customEndDateIso,
                                onValueChange = { onUpdateCustomDates(state.customStartDateIso, it) },
                                label = { Text("Akhir (YYYY-MM-DD)") },
                                singleLine = true,
                                colors = posOutlinedTextFieldColors(),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("t14_custom_end_input")
                            )
                        }
                        Button(
                            onClick = onApplyCustomRange,
                            colors = posPrimaryButtonColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("t14_apply_custom_button")
                        ) {
                            Text("Terapkan Rentang Tanggal")
                        }
                    }
                }
            }

            // T23 Advanced Report tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReportTab.entries.forEach { tab ->
                    PresetChip(
                        label = tab.label,
                        selected = state.selectedTab == tab,
                        onClick = { onSelectTab(tab) },
                        testTag = tab.testTag
                    )
                }
            }

            state.banner?.let { banner ->
                T14BannerCard(banner = banner, onDismiss = onDismissBanner)
            }

            when {
                state.isLoading && state.report == null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
                state.report != null -> {
                    val report = state.report
                    val advanced = state.advancedReport
                    when (state.selectedTab) {
                        ReportTab.OVERVIEW -> {
                            if (report.isEmptyPeriod) {
                                T05EmptyStateCard(
                                    title = "Belum Ada Aktivitas pada Periode Ini",
                                    subtitle = "Tidak ada penjualan, refund, koreksi pembelian, atau biaya operasional pada rentang tanggal yang dipilih. Nilai persediaan saat ini tetap ditampilkan di bawah.",
                                    testTag = "t14_report_empty_period"
                                )
                            }
                            ReportBody(report = report, isWide = isWide)
                            if (advanced != null) {
                                T23ReconciliationCard(reconciliation = advanced.reconciliation)
                            }
                        }
                        ReportTab.STOCK -> {
                            if (advanced != null) {
                                T23StockReportTab(
                                    stock = advanced.stockReport,
                                    zoneId = zone,
                                    isWide = isWide
                                )
                            }
                        }
                        ReportTab.PERFORMANCE -> {
                            if (advanced != null) {
                                T23PerformanceTab(
                                    perf = advanced.salesPerformance,
                                    zoneId = zone,
                                    isWide = isWide
                                )
                            }
                        }
                        ReportTab.EXPIRY -> {
                            if (advanced != null) {
                                T23ExpiryReportTab(
                                    expiry = advanced.expiryReport,
                                    thresholdDays = state.expiryWarningDays,
                                    onSelectThreshold = onSelectExpiryThreshold,
                                    zoneId = zone,
                                    isWide = isWide
                                )
                            }
                        }
                        ReportTab.REPEAT -> {
                            if (advanced != null) {
                                T23RepeatPurchaseTab(
                                    repeat = advanced.repeatPurchase,
                                    reorderCoverDays = state.reorderCoverDays,
                                    onSelectReorderThreshold = onSelectReorderThreshold,
                                    isWide = isWide
                                )
                            }
                        }
                        ReportTab.TRAPPED_CAPITAL -> {
                            if (advanced != null) {
                                T23TrappedCapitalTab(trapped = advanced.trappedCapital)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ReportBody(
    report: BasicFinancialReport,
    isWide: Boolean
) {
    val salesSection: @Composable () -> Unit = {
        ReportSectionCard(
            title = "Penjualan & Refund",
            subtitle = "${report.settledTransactionCount} transaksi • ${report.refundCount} refund",
            testTag = "t14_card_sales"
        ) {
            ReportMetricRow(
                label = "Penjualan Kotor",
                value = BasicReportCalculator.formatRupiah(report.grossSales),
                valueTestTag = "t14_gross_sales_value"
            )
            ReportMetricRow(
                label = "Diskon Transaksi",
                value = "- ${BasicReportCalculator.formatRupiah(report.discountTotal)}",
                valueColor = posWarningInkColor(),
                valueTestTag = "t14_discount_value"
            )
            ReportMetricRow(
                label = "Total Refund",
                value = "- ${BasicReportCalculator.formatRupiah(report.refundTotal)}",
                valueColor = posWarningInkColor(),
                valueTestTag = "t14_refund_value"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ReportMetricRow(
                label = "Penjualan Bersih",
                value = BasicReportCalculator.formatSignedRupiahIdr(report.netSalesIdr),
                emphasize = true,
                valueColor = if (report.netSalesIdr >= 0L) posSuccessInkColor() else posErrorInkColor(),
                valueTestTag = "t14_net_sales_value"
            )
        }
    }

    val hppSection: @Composable () -> Unit = {
        ReportSectionCard(
            title = "HPP (FIFO) & Laba Kotor",
            subtitle = "Mencakup bahan refill, cuci botol gratis, item fisik, restock, & koreksi pembelian APPLIED",
            testTag = "t14_card_hpp"
        ) {
            ReportMetricRow(
                label = "HPP Penjualan FIFO",
                value = BasicReportCalculator.formatRupiah(report.fifoCogsBase),
                valueTestTag = "t14_fifo_cogs_base_value"
            )
            ReportMetricRow(
                label = "Restock Fisik Refund",
                value = "- ${BasicReportCalculator.formatRupiah(report.refundRestockCogsOffset)}",
                valueColor = posSuccessInkColor(),
                valueTestTag = "t14_restock_offset_value"
            )
            ReportMetricRow(
                label = "Delta Koreksi Pembelian APPLIED (${report.appliedPurchaseCorrectionCount})",
                value = BasicReportCalculator.formatSignedRupiahIdr(report.consumedCogsDeltaAdjustmentIdr),
                valueTestTag = "t14_correction_cogs_delta_value"
            )
            ReportMetricRow(
                label = "Total HPP",
                value = BasicReportCalculator.formatRupiah(report.totalHpp),
                emphasize = true,
                valueTestTag = "t14_hpp_value"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ReportMetricRow(
                label = "Laba Kotor",
                value = BasicReportCalculator.formatSignedRupiahIdr(report.grossProfitIdr),
                emphasize = true,
                valueColor = if (report.grossProfitIdr >= 0L) posSuccessInkColor() else posErrorInkColor(),
                valueTestTag = "t14_gross_profit_value"
            )
        }
    }

    val opexSection: @Composable () -> Unit = {
        ReportSectionCard(
            title = "Biaya Operasional & Laba Operasional",
            subtitle = "Hanya beban kas operasional (tidak menghitung refund kas & prive pemilik sebagai beban)",
            testTag = "t14_card_opex"
        ) {
            ReportMetricRow(
                label = "Pengeluaran Operasional Kas",
                value = BasicReportCalculator.formatRupiah(report.operationalExpenseCash)
            )
            ReportMetricRow(
                label = "Pengeluaran Operasional Lainnya",
                value = BasicReportCalculator.formatRupiah(report.otherOperationalOut)
            )
            ReportMetricRow(
                label = "Total Biaya Operasional",
                value = BasicReportCalculator.formatRupiah(report.operationalExpenses),
                emphasize = true,
                valueColor = posWarningInkColor(),
                valueTestTag = "t14_opex_value"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ReportMetricRow(
                label = "Laba Operasional",
                value = BasicReportCalculator.formatSignedRupiahIdr(report.operatingProfitIdr),
                emphasize = true,
                valueColor = if (report.operatingProfitIdr >= 0L) posSuccessInkColor() else posErrorInkColor(),
                valueTestTag = "t14_operating_profit_value"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ReportMetricRow(
                label = "Prive / Pengambilan Pemilik (Informasional)",
                value = BasicReportCalculator.formatRupiah(report.ownerWithdrawals),
                valueTestTag = "t14_owner_withdrawal_value"
            )
        }
    }

    val inventorySection: @Composable () -> Unit = {
        ReportSectionCard(
            title = "Nilai Persediaan & Rekonsiliasi",
            subtitle = "${report.activeInventoryItemCount} item inventori aktif",
            testTag = "t14_card_inventory"
        ) {
            ReportMetricRow(
                label = "Nilai Persediaan Saat Ini (FIFO)",
                value = BasicReportCalculator.formatRupiah(report.inventoryValue),
                emphasize = true,
                valueColor = MaterialTheme.colorScheme.primary,
                valueTestTag = "t14_inventory_value"
            )
            ReportMetricRow(
                label = "Delta Persediaan Koreksi APPLIED (Periode)",
                value = BasicReportCalculator.formatSignedRupiahIdr(report.appliedRemainingInventoryValueDeltaInPeriodIdr),
                valueTestTag = "t14_correction_inv_delta_value"
            )
            ReportMetricRow(
                label = "Penyesuaian Stok Keluar Non-Penjualan",
                value = BasicReportCalculator.formatRupiah(report.stockAdjustmentOutCostInPeriod),
                valueTestTag = "t14_stock_adj_out_value"
            )
            Text(
                text = report.inventoryValuationNote,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (isWide) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) { salesSection() }
                Box(modifier = Modifier.weight(1f)) { hppSection() }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) { opexSection() }
                Box(modifier = Modifier.weight(1f)) { inventorySection() }
            }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            salesSection()
            hppSection()
            opexSection()
            inventorySection()
        }
    }
}

@Composable
private fun PresetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    )
}

@Composable
private fun ReportSectionCard(
    title: String,
    subtitle: String,
    testTag: String,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            content()
        }
    }
}

@Composable
private fun ReportMetricRow(
    label: String,
    value: String,
    emphasize: Boolean = false,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    valueTestTag: String? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (emphasize) {
                MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
            } else {
                MaterialTheme.typography.bodySmall
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        )
        Text(
            text = value,
            style = if (emphasize) {
                MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            } else {
                MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
            },
            color = valueColor,
            modifier = if (valueTestTag != null) Modifier.testTag(valueTestTag) else Modifier
        )
    }
}

@Composable
private fun T14BannerCard(
    banner: T14ReportBanner,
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
        modifier = Modifier
            .fillMaxWidth()
            .testTag("t14_report_banner"),
        shape = MaterialTheme.shapes.medium,
        color = bgColor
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
                    contentDescription = "Tutup pesan laporan",
                    tint = fgColor,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
