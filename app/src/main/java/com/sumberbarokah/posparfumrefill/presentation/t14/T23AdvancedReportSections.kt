package com.sumberbarokah.posparfumrefill.presentation.t14

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.report.BasicReportCalculator
import com.sumberbarokah.posparfumrefill.domain.report.advanced.AdvancedReconciliationSummary
import com.sumberbarokah.posparfumrefill.domain.report.advanced.AdvancedReportCalculator
import com.sumberbarokah.posparfumrefill.domain.report.advanced.SalesPerformanceSummary
import com.sumberbarokah.posparfumrefill.domain.report.advanced.StockReportSummary
import com.sumberbarokah.posparfumrefill.presentation.t05.T05EmptyStateCard
import com.sumberbarokah.posparfumrefill.presentation.theme.posErrorInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posInfoBorderColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posInfoSoftContainerColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posSuccessInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posSurfaceSoftColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posWarningInkColor
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ID_SHORT_DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern(
    "dd MMM yyyy",
    Locale.Builder().setLanguage("id").setRegion("ID").build()
)

internal fun formatEpochShortDate(epochMillis: Long?, zoneId: ZoneId): String {
    if (epochMillis == null) return "—"
    return Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate().format(ID_SHORT_DATE_FMT)
}

@Composable
internal fun T23SectionCard(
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
internal fun T23MetricRow(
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
internal fun T23StatusBadge(
    label: String,
    color: Color,
    containerColor: Color,
    testTag: String? = null
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = containerColor,
        modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
internal fun T23ReconciliationCard(
    reconciliation: AdvancedReconciliationSummary,
    modifier: Modifier = Modifier
) {
    val allReconciled = reconciliation.financialFormulaReconciled && reconciliation.inventoryPartitionReconciled
    T23SectionCard(
        title = "Rekonsiliasi HPP, Laba & Modal",
        subtitle = "Semua angka dihitung di SQLite lokal dari ledger, FIFO, diskon, refund, & kas operasional",
        testTag = "t23_card_reconciliation"
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("t23_reconciliation_status"),
            shape = MaterialTheme.shapes.medium,
            color = if (allReconciled) posInfoSoftContainerColor() else MaterialTheme.colorScheme.errorContainer,
            border = BorderStroke(
                1.dp,
                if (allReconciled) posInfoBorderColor() else MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
            )
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (allReconciled) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                    contentDescription = if (allReconciled) "Rekonsiliasi sesuai" else "Perlu pemeriksaan rekonsiliasi",
                    tint = if (allReconciled) posSuccessInkColor() else posErrorInkColor(),
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (allReconciled) {
                        "Rekonsiliasi rumus keuangan & partisi modal persediaan terverifikasi 100%."
                    } else {
                        "Terdapat selisih rekonsiliasi internal. Muat ulang laporan atau periksa ledger."
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        T23MetricRow(
            label = "Margin Kotor",
            value = AdvancedReportCalculator.formatBasisPointsPercent(reconciliation.grossMarginBasisPoints),
            valueTestTag = "t23_gross_margin_value"
        )
        T23MetricRow(
            label = "Margin Laba Operasional",
            value = AdvancedReportCalculator.formatBasisPointsPercent(reconciliation.netProfitMarginBasisPoints),
            valueTestTag = "t23_operating_margin_value"
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        T23MetricRow(
            label = "Penyesuaian Stok Keluar (ADJUSTMENT_OUT)",
            value = BasicReportCalculator.formatRupiah(reconciliation.stockAdjustmentOutCost),
            valueTestTag = "t23_adj_out_cost_value"
        )
        T23MetricRow(
            label = "Pengeluaran Non-Penjualan (NON_SALE_OUT)",
            value = BasicReportCalculator.formatRupiah(reconciliation.nonSaleStockOutCost),
            valueTestTag = "t23_non_sale_out_cost_value"
        )
        T23MetricRow(
            label = "Total Kehilangan/Keluar Non-Penjualan",
            value = BasicReportCalculator.formatRupiah(reconciliation.totalNonSaleLossCost),
            emphasize = true,
            valueColor = posWarningInkColor(),
            valueTestTag = "t23_total_non_sale_loss_value"
        )
        T23MetricRow(
            label = "Penyesuaian Masuk (ADJUSTMENT_IN, Info)",
            value = BasicReportCalculator.formatRupiah(reconciliation.stockAdjustmentInCostInformational)
        )
        T23MetricRow(
            label = "Refund Kas Keluar (Info, sudah potong Omzet)",
            value = BasicReportCalculator.formatRupiah(reconciliation.refundCashOutInformational)
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        T23MetricRow(
            label = "Modal Tertahan (Kedaluwarsa + Segera + Mati)",
            value = BasicReportCalculator.formatRupiah(reconciliation.trappedCapitalTotal),
            valueColor = posWarningInkColor(),
            valueTestTag = "t23_recon_trapped_value"
        )
        T23MetricRow(
            label = "Modal Stok Aktif Sehat",
            value = BasicReportCalculator.formatRupiah(reconciliation.healthyActiveCapitalTotal),
            valueColor = posSuccessInkColor()
        )
        T23MetricRow(
            label = "Total Nilai Persediaan (FIFO)",
            value = BasicReportCalculator.formatRupiah(reconciliation.currentInventoryValue),
            emphasize = true,
            valueColor = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
internal fun T23StockReportTab(
    stock: StockReportSummary,
    zoneId: ZoneId,
    isWide: Boolean
) {
    if (stock.activeItemCount == 0 && stock.totalInventoryValue.amount == 0L && stock.nonSaleMovementsInPeriod.isEmpty()) {
        T05EmptyStateCard(
            title = "Belum Ada Data Stok Aktif",
            subtitle = "Tambahkan item inventori dan catat pembelian stok untuk melihat laporan stok per kategori, batch aktif, serta pergerakan non-penjualan.",
            testTag = "t23_stock_empty_state"
        )
        return
    }

    val summaryCard: @Composable () -> Unit = {
        T23SectionCard(
            title = "Ringkasan Stok & Nilai Persediaan",
            subtitle = "${stock.activeItemCount} item aktif • ${stock.activeBatchCount} batch bersisa",
            testTag = "t23_card_stock_summary"
        ) {
            T23MetricRow(
                label = "Total Nilai Persediaan (FIFO)",
                value = BasicReportCalculator.formatRupiah(stock.totalInventoryValue),
                emphasize = true,
                valueColor = MaterialTheme.colorScheme.primary,
                valueTestTag = "t23_stock_total_value"
            )
            T23MetricRow(
                label = "Item Stok Habis (0)",
                value = "${stock.outOfStockItemCount} item",
                valueColor = if (stock.outOfStockItemCount > 0) posErrorInkColor() else posSuccessInkColor(),
                valueTestTag = "t23_stock_oos_count"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            if (stock.categories.isEmpty()) {
                Text(
                    text = "Belum ada kategori inventori aktif.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                stock.categories.forEach { cat ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = AdvancedReportCalculator.categoryLabel(cat.inventoryCategory),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${cat.itemCount} item • ${cat.activeBatchCount} batch" +
                                    if (cat.outOfStockItemCount > 0) " • ${cat.outOfStockItemCount} habis" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = BasicReportCalculator.formatRupiah(cat.totalInventoryValue),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }

    val nonSaleCard: @Composable () -> Unit = {
        T23SectionCard(
            title = "Pergerakan Non-Penjualan & Penyesuaian",
            subtitle = "Adjust IN: ${stock.adjustmentInCountInPeriod} • Adjust OUT: ${stock.adjustmentOutCountInPeriod} • Non-Sale OUT: ${stock.nonSaleOutCountInPeriod}",
            testTag = "t23_card_non_sale_movements"
        ) {
            T23MetricRow(
                label = "Total Biaya Penyesuaian Keluar",
                value = BasicReportCalculator.formatRupiah(stock.adjustmentOutCostInPeriod)
            )
            T23MetricRow(
                label = "Total Biaya Non-Sale Stock Out",
                value = BasicReportCalculator.formatRupiah(stock.nonSaleOutCostInPeriod),
                valueColor = posWarningInkColor()
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            if (stock.nonSaleMovementsInPeriod.isEmpty()) {
                Text(
                    text = "Tidak ada penyesuaian stok atau pengeluaran non-penjualan pada periode ini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                stock.nonSaleMovementsInPeriod.forEach { entry ->
                    val typeLabel = when (entry.movementType) {
                        "NON_SALE_OUT" -> "Non-Sale Keluar"
                        "ADJUSTMENT_OUT" -> "Penyesuaian Keluar"
                        "ADJUSTMENT_IN" -> "Penyesuaian Masuk"
                        else -> entry.movementType
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$typeLabel • ${AdvancedReportCalculator.reasonLabel(entry.reasonCategory)}",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${entry.entryCount} entri • Qty ${entry.totalQuantity}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = BasicReportCalculator.formatRupiah(entry.totalCost),
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = if (entry.movementType == "ADJUSTMENT_IN") posSuccessInkColor() else posWarningInkColor()
                        )
                    }
                }
            }
        }
    }

    val topItemsCard: @Composable () -> Unit = {
        T23SectionCard(
            title = "Item Stok Bernilai Tertinggi",
            subtitle = "Daftar terbatas (${stock.topValueItems.size} item teratas) agar pemakaian memori tetap hemat",
            testTag = "t23_card_top_stock_items"
        ) {
            if (stock.topValueItems.isEmpty()) {
                Text(
                    text = "Belum ada item stok tercatat.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                stock.topValueItems.forEachIndexed { idx, item ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = item.itemName,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${AdvancedReportCalculator.categoryLabel(item.inventoryCategory)} • Sisa ${AdvancedReportCalculator.formatQuantity(item.remainingQuantity, item.unitType)} • ${item.activeBatchCount} batch",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (item.expiredBatchCount > 0 || item.expiringSoonBatchCount > 0) {
                                Text(
                                    text = buildString {
                                        if (item.expiredBatchCount > 0) append("${item.expiredBatchCount} batch kedaluwarsa")
                                        if (item.expiredBatchCount > 0 && item.expiringSoonBatchCount > 0) append(" • ")
                                        if (item.expiringSoonBatchCount > 0) append("${item.expiringSoonBatchCount} segera kedaluwarsa")
                                        item.earliestExpiryEpochMillis?.let { append(" (terawal ${formatEpochShortDate(it, zoneId)})") }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (item.expiredBatchCount > 0) posErrorInkColor() else posWarningInkColor()
                                )
                            }
                        }
                        Text(
                            text = BasicReportCalculator.formatRupiah(item.remainingValue),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (isWide) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(modifier = Modifier.weight(1f)) { summaryCard() }
                Box(modifier = Modifier.weight(1f)) { nonSaleCard() }
            }
        } else {
            summaryCard()
            nonSaleCard()
        }
        topItemsCard()
    }
}

@Composable
internal fun T23PerformanceTab(
    perf: SalesPerformanceSummary,
    zoneId: ZoneId,
    isWide: Boolean
) {
    val noSales = perf.bestSellingAromas.isEmpty() && perf.bestSellingProducts.isEmpty() && perf.deadStockCount == 0
    if (noSales) {
        T05EmptyStateCard(
            title = "Belum Ada Data Performa Produk & Aroma",
            subtitle = "Transaksi penjualan yang selesai (non-batal) dan stok aktif akan muncul di sini sesuai periode yang dipilih.",
            testTag = "t23_perf_empty_state"
        )
        return
    }

    val summaryBanner: @Composable () -> Unit = {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = posSurfaceSoftColor(),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Total Volume Bibit Bersih", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        AdvancedReportCalculator.formatQuantity(perf.totalNetAromaVolumeMl, "ML"),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.testTag("t23_total_net_aroma_ml")
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Item Fisik Bersih", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "${perf.totalNetProductUnits} unit",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Dikecualikan", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "${perf.cancelledTransactionCountInPeriod} batal • ${perf.voidedRefundCountInPeriod} rfd void",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    val bestAromaCard: @Composable () -> Unit = {
        T23SectionCard(
            title = "Aroma Terlaris (Volume Bibit Bersih)",
            subtitle = "Menghitung volume ml bibit setelah dikurangi refund proporsional; transaksi batal dikecualikan",
            testTag = "t23_card_best_aromas"
        ) {
            if (perf.bestSellingAromas.isEmpty()) {
                Text("Belum ada penjualan refill aroma pada periode ini.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                perf.bestSellingAromas.forEachIndexed { idx, a ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${idx + 1}. ${a.itemName}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                "${a.transactionCount} transaksi • Sisa stok ${a.remainingQuantityMl} ml" +
                                    if (a.refundedQuantityMl > 0) " • Refund -${a.refundedQuantityMl} ml" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                "${a.netQuantityMl} ml",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = posSuccessInkColor()
                            )
                            Text(
                                BasicReportCalculator.formatRupiah(a.netBilledAmount),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    val bestProductsCard: @Composable () -> Unit = {
        T23SectionCard(
            title = "Produk Fisik Terlaris",
            subtitle = "Botol, kemasan, atau produk jadi di luar refill (setelah dikurangi refund)",
            testTag = "t23_card_best_products"
        ) {
            if (perf.bestSellingProducts.isEmpty()) {
                Text("Belum ada penjualan produk fisik pada periode ini.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                perf.bestSellingProducts.forEachIndexed { idx, p ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${idx + 1}. ${p.itemName}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                            Text(
                                "${p.transactionCount} transaksi" +
                                    if (p.refundedQuantity > 0) " • Refund -${p.refundedQuantity} ${p.unitType.lowercase(Locale.ROOT)}" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                AdvancedReportCalculator.formatQuantity(p.netQuantity, p.unitType),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                BasicReportCalculator.formatSignedRupiahIdr(p.netRevenueIdr),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    val deadStockCard: @Composable () -> Unit = {
        T23SectionCard(
            title = "Stok Lambat / Tanpa Penjualan",
            subtitle = "${perf.deadStockCount} item aktif bersisa tanpa penjualan pada periode • Nilai ${BasicReportCalculator.formatRupiah(perf.deadStockValueTotal)}",
            testTag = "t23_card_dead_stock"
        ) {
            if (perf.deadStockItems.isEmpty()) {
                Text("Seluruh item stok aktif tercatat memiliki pergerakan penjualan pada periode ini.", style = MaterialTheme.typography.bodySmall, color = posSuccessInkColor())
            } else {
                perf.deadStockItems.forEachIndexed { idx, d ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(d.itemName, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                            Text(
                                "${AdvancedReportCalculator.categoryLabel(d.inventoryCategory)} • Sisa ${AdvancedReportCalculator.formatQuantity(d.remainingQuantity, d.unitType)} • " +
                                    if (d.lastSaleEpochMillis != null) "Terakhir terjual ${formatEpochShortDate(d.lastSaleEpochMillis, zoneId)}" else "Belum pernah terjual",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            BasicReportCalculator.formatRupiah(d.remainingValue),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = posWarningInkColor()
                        )
                    }
                }
            }
        }
    }

    val slowAromaCard: @Composable () -> Unit = {
        T23SectionCard(
            title = "Aroma Paling Sedikit Terjual",
            subtitle = "Aroma dengan penjualan bersih > 0 ml diurutkan dari volume terendah",
            testTag = "t23_card_slow_aromas"
        ) {
            if (perf.slowMovingAromas.isEmpty()) {
                Text("Belum ada penjualan refill aroma pada periode ini.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                perf.slowMovingAromas.take(10).forEachIndexed { idx, a ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(a.itemName, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
                            Text(
                                "Sisa ${a.remainingQuantityMl} ml (${BasicReportCalculator.formatRupiah(a.remainingValue)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            "${a.netQuantityMl} ml",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = posWarningInkColor()
                        )
                    }
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        summaryBanner()
        if (isWide) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(modifier = Modifier.weight(1f)) { bestAromaCard() }
                Box(modifier = Modifier.weight(1f)) { bestProductsCard() }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(modifier = Modifier.weight(1f)) { slowAromaCard() }
                Box(modifier = Modifier.weight(1f)) { deadStockCard() }
            }
        } else {
            bestAromaCard()
            bestProductsCard()
            slowAromaCard()
            deadStockCard()
        }
    }
}
