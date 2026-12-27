package com.sumberbarokah.posparfumrefill.presentation.t14

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.domain.report.BasicReportCalculator
import com.sumberbarokah.posparfumrefill.domain.report.advanced.AdvancedReportCalculator
import com.sumberbarokah.posparfumrefill.domain.report.advanced.AdvancedReportConstants
import com.sumberbarokah.posparfumrefill.domain.report.advanced.ExpiryBatchItem
import com.sumberbarokah.posparfumrefill.domain.report.advanced.ExpiryReportSummary
import com.sumberbarokah.posparfumrefill.domain.report.advanced.ReorderUrgency
import com.sumberbarokah.posparfumrefill.domain.report.advanced.RepeatPurchaseSummary
import com.sumberbarokah.posparfumrefill.domain.report.advanced.TrappedCapitalSummary
import com.sumberbarokah.posparfumrefill.presentation.t05.T05EmptyStateCard
import com.sumberbarokah.posparfumrefill.presentation.theme.posErrorInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posInfoBorderColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posInfoSoftContainerColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posSuccessInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posWarningInkColor
import java.time.ZoneId

@Composable
internal fun T23ExpiryReportTab(
    expiry: ExpiryReportSummary,
    thresholdDays: Int,
    onSelectThreshold: (Int) -> Unit,
    zoneId: ZoneId,
    isWide: Boolean
) {
    val totalBatches = expiry.expiredBatchCount + expiry.expiringSoonBatchCount +
        expiry.safeBatchCount + expiry.noExpiryBatchCount

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Configurable threshold chips
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Batas peringatan kedaluwarsa",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AdvancedReportConstants.EXPIRY_THRESHOLD_OPTIONS.forEach { days ->
                    FilterChip(
                        selected = thresholdDays == days,
                        onClick = { onSelectThreshold(days) },
                        label = { Text("$days hari") },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("t23_expiry_threshold_$days")
                    )
                }
            }
        }

        if (totalBatches == 0) {
            T05EmptyStateCard(
                title = "Belum Ada Batch Stok Aktif",
                subtitle = "Catat penerimaan pembelian beserta tanggal kedaluwarsa (bila diketahui) untuk memantau risiko kedaluwarsa stok.",
                testTag = "t23_expiry_empty_state"
            )
            return@Column
        }

        val summaryCard: @Composable () -> Unit = {
            T23SectionCard(
                title = "Ringkasan Risiko Kedaluwarsa",
                subtitle = "$totalBatches batch aktif bersisa • Ambang segera: ≤ $thresholdDays hari",
                testTag = "t23_card_expiry_summary"
            ) {
                T23MetricRow(
                    label = "Kedaluwarsa (${expiry.expiredBatchCount} batch)",
                    value = BasicReportCalculator.formatRupiah(expiry.expiredValue),
                    emphasize = expiry.expiredBatchCount > 0,
                    valueColor = if (expiry.expiredBatchCount > 0) posErrorInkColor() else MaterialTheme.colorScheme.onSurface,
                    valueTestTag = "t23_expired_value"
                )
                T23MetricRow(
                    label = "Segera Kedaluwarsa ≤$thresholdDays hr (${expiry.expiringSoonBatchCount} batch)",
                    value = BasicReportCalculator.formatRupiah(expiry.expiringSoonValue),
                    valueColor = if (expiry.expiringSoonBatchCount > 0) posWarningInkColor() else MaterialTheme.colorScheme.onSurface,
                    valueTestTag = "t23_expiring_soon_value"
                )
                T23MetricRow(
                    label = "Aman >$thresholdDays hr (${expiry.safeBatchCount} batch)",
                    value = BasicReportCalculator.formatRupiah(expiry.safeValue),
                    valueColor = posSuccessInkColor()
                )
                T23MetricRow(
                    label = "Tanpa Tanggal Kedaluwarsa (${expiry.noExpiryBatchCount} batch)",
                    value = BasicReportCalculator.formatRupiah(expiry.noExpiryValue),
                    valueTestTag = "t23_no_expiry_value"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = expiry.disclaimerNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        val expiredCard: @Composable () -> Unit = {
            T23SectionCard(
                title = "Batch Sudah Kedaluwarsa",
                subtitle = "${expiry.expiredBatches.size} batch ditampilkan (urut paling lama lewat)",
                testTag = "t23_card_expired_batches"
            ) {
                if (expiry.expiredBatches.isEmpty()) {
                    Text(
                        text = "Tidak ada batch bersisa yang melewati tanggal kedaluwarsa.",
                        style = MaterialTheme.typography.bodySmall,
                        color = posSuccessInkColor()
                    )
                } else {
                    expiry.expiredBatches.forEachIndexed { idx, batch ->
                        if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ExpiryBatchRowView(batch = batch, zoneId = zoneId, isExpired = true)
                    }
                }
            }
        }

        val soonCard: @Composable () -> Unit = {
            T23SectionCard(
                title = "Batch Mendekati Kedaluwarsa",
                subtitle = "Kedaluwarsa dalam ≤ $thresholdDays hari ke depan",
                testTag = "t23_card_expiring_soon_batches"
            ) {
                if (expiry.expiringSoonBatches.isEmpty()) {
                    Text(
                        text = "Tidak ada batch yang mendekati kedaluwarsa dalam $thresholdDays hari ke depan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = posSuccessInkColor()
                    )
                } else {
                    expiry.expiringSoonBatches.forEachIndexed { idx, batch ->
                        if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ExpiryBatchRowView(batch = batch, zoneId = zoneId, isExpired = false)
                    }
                }
            }
        }

        summaryCard()
        if (isWide) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(modifier = Modifier.weight(1f)) { expiredCard() }
                Box(modifier = Modifier.weight(1f)) { soonCard() }
            }
        } else {
            expiredCard()
            soonCard()
        }
    }
}

@Composable
private fun ExpiryBatchRowView(
    batch: ExpiryBatchItem,
    zoneId: ZoneId,
    isExpired: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = batch.itemName,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
            )
            Text(
                text = "Batch #${batch.batchId.takeLast(6)} • Sisa ${AdvancedReportCalculator.formatQuantity(batch.remainingQuantity.toLong(), batch.unitType)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "ED: ${formatEpochShortDate(batch.expiryDateEpochMillis, zoneId)}" +
                    (batch.daysUntilExpiry?.let { d ->
                        if (isExpired) " (lewat ${kotlin.math.abs(d)} hari)" else " (sisa $d hari)"
                    } ?: ""),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = if (isExpired) posErrorInkColor() else posWarningInkColor()
            )
        }
        Text(
            text = BasicReportCalculator.formatRupiah(batch.remainingCost),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            color = if (isExpired) posErrorInkColor() else posWarningInkColor()
        )
    }
}

@Composable
internal fun T23RepeatPurchaseTab(
    repeat: RepeatPurchaseSummary,
    reorderCoverDays: Int,
    onSelectReorderThreshold: (Int) -> Unit,
    isWide: Boolean
) {
    val customerCard: @Composable () -> Unit = {
        T23SectionCard(
            title = "Analisis Pembelian Ulang Pelanggan",
            subtitle = "Periode ${repeat.periodDays} hari • Hanya pelanggan terdaftar (non-batal)",
            testTag = "t23_card_repeat_customers"
        ) {
            T23MetricRow(
                label = "Tingkat Pembelian Ulang (Repeat Rate)",
                value = AdvancedReportCalculator.formatBasisPointsPercent(repeat.repeatRateBasisPoints),
                emphasize = true,
                valueColor = MaterialTheme.colorScheme.primary,
                valueTestTag = "t23_repeat_rate_value"
            )
            T23MetricRow(
                label = "Pelanggan Kembali (≥ 2 transaksi)",
                value = "${repeat.repeatCustomers} pelanggan",
                valueColor = posSuccessInkColor(),
                valueTestTag = "t23_repeat_customer_count"
            )
            T23MetricRow(
                label = "Pelanggan 1 Transaksi",
                value = "${repeat.singleOrderCustomers} pelanggan"
            )
            T23MetricRow(
                label = "Pendapatan Pelanggan Kembali",
                value = BasicReportCalculator.formatSignedRupiahIdr(repeat.repeatCustomerRevenueIdr)
            )
            T23MetricRow(
                label = "Transaksi Terdaftar / Pelanggan Umum",
                value = "${repeat.registeredCustomerOrdersInPeriod} / ${repeat.walkInOrdersInPeriod}"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            if (repeat.topRepeatCustomers.isEmpty()) {
                Text(
                    text = "Belum ada pelanggan terdaftar dengan ≥ 2 transaksi pada periode ini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                repeat.topRepeatCustomers.forEachIndexed { idx, c ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = c.customerName,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = "${c.memberNumber} • ${c.orderCount} transaksi" +
                                    (c.averageDaysBetweenOrders?.let { " • jeda rata-rata $it hari" } ?: ""),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = BasicReportCalculator.formatSignedRupiahIdr(c.netSpentIdr),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }

    val reorderCard: @Composable () -> Unit = {
        T23SectionCard(
            title = "Rekomendasi Pembelian Ulang Stok",
            subtitle = "Habis: ${repeat.outOfStockAttentionCount} • Cakupan ≤$reorderCoverDays hr: ${repeat.lowCoverAttentionCount}",
            testTag = "t23_card_reorder_watchlist"
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AdvancedReportConstants.REORDER_COVER_OPTIONS.forEach { days ->
                    FilterChip(
                        selected = reorderCoverDays == days,
                        onClick = { onSelectReorderThreshold(days) },
                        label = { Text("≤ $days hari") },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("t23_reorder_threshold_$days")
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            if (repeat.reorderRecommendations.isEmpty()) {
                Text(
                    text = "Tidak ada item yang habis atau di bawah cakupan $reorderCoverDays hari berdasarkan laju pemakaian periode ini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = posSuccessInkColor()
                )
            } else {
                repeat.reorderRecommendations.forEachIndexed { idx, rec ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = rec.itemName,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                modifier = Modifier.weight(1f)
                            )
                            T23StatusBadge(
                                label = if (rec.urgency == ReorderUrgency.OUT_OF_STOCK) "HABIS" else "TIPIS",
                                color = if (rec.urgency == ReorderUrgency.OUT_OF_STOCK) posErrorInkColor() else posWarningInkColor(),
                                containerColor = if (rec.urgency == ReorderUrgency.OUT_OF_STOCK) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer
                                }
                            )
                        }
                        Text(
                            text = rec.rationale,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (rec.suggestedReorderQuantity > 0L) {
                            Text(
                                text = "Saran restock (target 30 hari): ${AdvancedReportCalculator.formatQuantity(rec.suggestedReorderQuantity, rec.unitType)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }

    if (isWide) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(modifier = Modifier.weight(1f)) { customerCard() }
            Box(modifier = Modifier.weight(1f)) { reorderCard() }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            customerCard()
            reorderCard()
        }
    }
}

@Composable
internal fun T23TrappedCapitalTab(
    trapped: TrappedCapitalSummary
) {
    if (trapped.totalInventoryValue.amount == 0L) {
        T05EmptyStateCard(
            title = "Belum Ada Nilai Modal Persediaan",
            subtitle = "Catat pembelian stok terlebih dahulu untuk menganalisis proporsi modal tertahan pada stok kedaluwarsa, segera kedaluwarsa, dan lambat terjual.",
            testTag = "t23_trapped_empty_state"
        )
        return
    }

    val expiredColor = posErrorInkColor()
    val soonColor = posWarningInkColor()
    val slowColor = MaterialTheme.colorScheme.tertiary
    val healthyColor = posSuccessInkColor()

    fun bucketColor(code: String): Color = when (code) {
        "EXPIRED" -> expiredColor
        "EXPIRING_SOON" -> soonColor
        "SLOW_MOVING" -> slowColor
        else -> healthyColor
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        T23SectionCard(
            title = "Proporsi Nilai Modal Tertahan",
            subtitle = "Porsi tertahan: ${AdvancedReportCalculator.formatBasisPointsPercent(trapped.trappedShareBasisPoints)} dari total persediaan FIFO",
            testTag = "t23_card_trapped_capital"
        ) {
            T23MetricRow(
                label = "Total Modal Tertahan",
                value = BasicReportCalculator.formatRupiah(trapped.totalTrappedCapital),
                emphasize = true,
                valueColor = posWarningInkColor(),
                valueTestTag = "t23_trapped_total_value"
            )
            T23MetricRow(
                label = "Modal Stok Aktif Sehat",
                value = BasicReportCalculator.formatRupiah(trapped.healthyActiveCapital),
                valueColor = posSuccessInkColor()
            )
            T23MetricRow(
                label = "Total Nilai Persediaan (FIFO)",
                value = BasicReportCalculator.formatRupiah(trapped.totalInventoryValue),
                emphasize = true,
                valueColor = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(4.dp))
            // Visual proportional bar (zero Float/Double in domain — pure Canvas rendering)
            val totalDouble = trapped.totalInventoryValue.amount.toFloat().coerceAtLeast(1f)
            val segments = trapped.buckets.map { it.amount.amount.toFloat() / totalDouble to bucketColor(it.code) }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp)
                    .testTag("t23_trapped_bar_chart")
            ) {
                var startX = 0f
                segments.forEach { (fraction, color) ->
                    val segWidth = (size.width * fraction).coerceAtLeast(0f)
                    if (segWidth > 0f) {
                        drawRect(
                            color = color,
                            topLeft = Offset(startX, 0f),
                            size = Size(segWidth, size.height)
                        )
                        startX += segWidth
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            trapped.buckets.forEach { bucket ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = bucket.label,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = bucketColor(bucket.code)
                        )
                        Text(
                            text = "${bucket.batchOrItemCount} batch aktif • ${AdvancedReportCalculator.formatBasisPointsPercent(bucket.shareBasisPoints)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = BasicReportCalculator.formatRupiah(bucket.amount),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = posInfoSoftContainerColor(),
                border = BorderStroke(1.dp, posInfoBorderColor())
            ) {
                Text(
                    text = trapped.note,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }
    }
}
