package com.sumberbarokah.posparfumrefill.presentation.t05

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sumberbarokah.posparfumrefill.R
import com.sumberbarokah.posparfumrefill.domain.catalog.DailySalesPoint
import com.sumberbarokah.posparfumrefill.domain.catalog.DashboardSalesSummary
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.presentation.theme.LocalPosDarkTheme
import com.sumberbarokah.posparfumrefill.presentation.theme.PosAccentGreen
import com.sumberbarokah.posparfumrefill.presentation.theme.PosCardMainRadius
import com.sumberbarokah.posparfumrefill.presentation.theme.PosError
import com.sumberbarokah.posparfumrefill.presentation.theme.PosIconContainerRadius
import com.sumberbarokah.posparfumrefill.presentation.theme.PosPrimaryDark
import com.sumberbarokah.posparfumrefill.presentation.theme.PosPrimaryLight
import com.sumberbarokah.posparfumrefill.presentation.theme.PosSelectedNavDark
import com.sumberbarokah.posparfumrefill.presentation.theme.PosTextOnPrimary
import com.sumberbarokah.posparfumrefill.presentation.theme.PosTextSecondary
import com.sumberbarokah.posparfumrefill.presentation.theme.posBorderSubtleColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posChartBarColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posChartBarHighlightColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posChartGridLineColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posErrorInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posPrimaryButtonColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posSuccessInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posSurfaceSoftColor
import kotlin.math.ceil

@Composable
internal fun SalesChartCard(
    summary: DashboardSalesSummary?,
    isLoading: Boolean,
    errorMessage: String?,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalPosDarkTheme.current
    val points = summary?.dailySalesLast7Days.orEmpty()
    val hasSales = summary?.hasSalesLast7Days == true && points.isNotEmpty()
    val total7DaysIdr = points.sumOf { it.totalSalesIdr }
    var selectedBarIndex by remember(points) { mutableStateOf<Int?>(null) }
    val selectedPoint = selectedBarIndex?.let { points.getOrNull(it) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("t05_home_sales_chart_card"),
        shape = RoundedCornerShape(PosCardMainRadius),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = if (isDark) 0.dp else 1.5.dp,
        border = BorderStroke(1.dp, posBorderSubtleColor())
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
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Penjualan 7 Hari Terakhir",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 19.sp,
                            lineHeight = 24.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (hasSales) {
                            "Total 7 hari: ${formatRupiahId(Rupiah(total7DaysIdr))} • Mode Offline"
                        } else {
                            "Ringkasan transaksi lokal (offline)"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                summary?.sevenDayTrendPercent?.let { trendPct ->
                    val isPositive = trendPct >= 0
                    val isDark = LocalPosDarkTheme.current
                    val pillBg = when {
                        isPositive && isDark -> PosSelectedNavDark
                        isPositive -> PosPrimaryLight
                        else -> PosError.copy(alpha = 0.12f)
                    }
                    val pillTextColor = if (isPositive) posSuccessInkColor() else posErrorInkColor()
                    val arrow = if (isPositive) "↑" else "↓"
                    val formatted = if (trendPct > 0) "+$trendPct%" else "$trendPct%"
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = pillBg,
                        modifier = Modifier.testTag("t05_home_chart_trend_badge")
                    ) {
                        Text(
                            text = "$arrow $formatted",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = pillTextColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            when {
                errorMessage != null && summary == null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(posSurfaceSoftColor())
                            .padding(16.dp)
                            .testTag("t05_home_chart_error"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Grafik penjualan gagal dimuat",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onRetry,
                            colors = posPrimaryButtonColors(),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t05_home_chart_retry_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Muat Ulang")
                        }
                    }
                }

                isLoading && summary == null -> {
                    ChartLoadingSkeleton(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("t05_home_chart_loading")
                    )
                }

                !hasSales -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(156.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(posSurfaceSoftColor())
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("t05_home_chart_empty"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(PosIconContainerRadius))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_wallet_sales),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Belum ada data penjualan",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Data penjualan akan muncul setelah transaksi tercatat",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                else -> {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        SevenDayRoundedBarChart(
                            points = points,
                            selectedIndex = selectedBarIndex,
                            onSelectIndex = { idx ->
                                selectedBarIndex = if (selectedBarIndex == idx) null else idx
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (selectedPoint != null) {
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 2.dp, end = 2.dp)
                                    .testTag("t05_home_chart_tooltip"),
                                shape = RoundedCornerShape(10.dp),
                                color = PosPrimaryDark,
                                shadowElevation = 3.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${selectedPoint.dayShortLabel}, ${selectedPoint.dateLabel}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                        color = PosTextOnPrimary.copy(alpha = 0.88f)
                                    )
                                    Text(
                                        text = formatRupiahId(Rupiah(selectedPoint.totalSalesIdr)),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = PosTextOnPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartLoadingSkeleton(modifier: Modifier = Modifier) {
    val barColor = posChartGridLineColor()
    Row(
        modifier = modifier
            .height(156.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(posSurfaceSoftColor())
            .padding(horizontal = 18.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.Bottom
    ) {
        val heights = listOf(0.45f, 0.72f, 0.55f, 0.85f, 0.60f, 0.90f, 0.75f)
        heights.forEach { fraction ->
            Box(
                modifier = Modifier
                    .width(20.dp)
                    .fillMaxHeight(fraction)
                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                    .background(barColor)
            )
        }
    }
}

@Composable
private fun SevenDayRoundedBarChart(
    points: List<DailySalesPoint>,
    selectedIndex: Int?,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalPosDarkTheme.current
    val maxSales = remember(points) {
        computeNiceMaxScale(points.maxOfOrNull { it.totalSalesIdr } ?: 0L)
    }
    val gridColor = posChartGridLineColor()
    val barColor = posChartBarColor()
    val highlightColor = posChartBarHighlightColor()
    val selectedBarColor = if (isDark) PosAccentGreen else PosAccentGreen
    val mutedAxisColor = if (isDark) MaterialTheme.colorScheme.onSurfaceVariant else PosTextSecondary

    Column(
        modifier = modifier
            .semantics {
                contentDescription = "Grafik batang penjualan 7 hari terakhir. Ketuk batang hari untuk melihat detail nominal."
            },
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Column(
                modifier = Modifier
                    .width(52.dp)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatCompactRupiah(maxSales),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 12.sp,
                        lineHeight = 15.sp
                    ),
                    color = mutedAxisColor,
                    maxLines = 1
                )
                Text(
                    text = formatCompactRupiah(maxSales / 2L),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 12.sp,
                        lineHeight = 15.sp
                    ),
                    color = mutedAxisColor,
                    maxLines = 1
                )
                Text(
                    text = "Rp 0",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 12.sp,
                        lineHeight = 15.sp
                    ),
                    color = mutedAxisColor,
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("t05_home_chart_canvas")
                    .pointerInput(points) {
                        detectTapGestures { offset ->
                            if (points.isNotEmpty() && size.width > 0) {
                                val slotWidth = size.width.toFloat() / points.size.toFloat()
                                val tappedIdx = (offset.x / slotWidth).toInt().coerceIn(0, points.lastIndex)
                                onSelectIndex(tappedIdx)
                            }
                        }
                    }
            ) {
                val canvasW = size.width
                val canvasH = size.height
                val strokePx = 1.dp.toPx()

                // 4 subtle horizontal gridlines (#E7ECE8 in Light mode)
                listOf(0f, canvasH / 3f, (canvasH * 2f) / 3f, canvasH - strokePx * 0.5f).forEach { y ->
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(canvasW, y),
                        strokeWidth = strokePx
                    )
                }

                if (points.isEmpty()) return@Canvas

                val count = points.size
                val slotW = canvasW / count.toFloat()
                val minBarPx = minOf(22.dp.toPx(), slotW * 0.72f)
                val maxBarPx = 28.dp.toPx().coerceAtLeast(minBarPx)
                val barWidth = (slotW * 0.72f).coerceIn(minBarPx, maxBarPx)
                val topRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())

                points.forEachIndexed { idx, point ->
                    val centerX = slotW * idx + slotW * 0.5f
                    val leftX = centerX - barWidth * 0.5f
                    val isSelected = selectedIndex == idx
                    val isTodayHighlight = selectedIndex == null && point.isToday

                    if (point.totalSalesIdr <= 0L) {
                        val zeroHeight = 3.dp.toPx()
                        val zeroPath = Path().apply {
                            addRoundRect(
                                RoundRect(
                                    left = leftX,
                                    top = canvasH - zeroHeight,
                                    right = leftX + barWidth,
                                    bottom = canvasH,
                                    topLeftCornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                                    topRightCornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                                )
                            )
                        }
                        drawPath(
                            path = zeroPath,
                            color = if (isSelected) selectedBarColor else gridColor
                        )
                    } else {
                        val fraction = (point.totalSalesIdr.toFloat() / maxSales.toFloat()).coerceIn(0.06f, 1f)
                        val barH = (canvasH * fraction).coerceAtLeast(10.dp.toPx())
                        val topY = canvasH - barH
                        val resolvedColor = when {
                            isSelected -> selectedBarColor
                            isTodayHighlight -> highlightColor
                            else -> barColor
                        }
                        val barPath = Path().apply {
                            addRoundRect(
                                RoundRect(
                                    left = leftX,
                                    top = topY,
                                    right = leftX + barWidth,
                                    bottom = canvasH,
                                    topLeftCornerRadius = topRadius,
                                    topRightCornerRadius = topRadius
                                )
                            )
                        }
                        drawPath(path = barPath, color = resolvedColor)
                    }
                }
            }
        }

        // X-axis day labels aligned with Canvas slots
        Row(modifier = Modifier.fillMaxWidth()) {
            Spacer(modifier = Modifier.width(60.dp))
            Row(modifier = Modifier.weight(1f)) {
                points.forEachIndexed { idx, point ->
                    val isSelected = selectedIndex == idx
                    val isEmphasized = isSelected || (selectedIndex == null && point.isToday)
                    Text(
                        text = point.dayShortLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 12.sp,
                            lineHeight = 15.sp,
                            fontWeight = if (isEmphasized) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isEmphasized) MaterialTheme.colorScheme.primary else mutedAxisColor,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

internal fun computeNiceMaxScale(rawMaxIdr: Long): Long {
    if (rawMaxIdr <= 0L) return 100_000L
    val padded = (rawMaxIdr * 1.15).toLong()
    val step = when {
        padded <= 10_000L -> 2_000L
        padded <= 50_000L -> 10_000L
        padded <= 200_000L -> 50_000L
        padded <= 1_000_000L -> 200_000L
        padded <= 5_000_000L -> 500_000L
        else -> 1_000_000L
    }
    return ceil(padded.toDouble() / step.toDouble()).toLong().coerceAtLeast(1L) * step
}

internal fun formatCompactRupiah(amount: Long): String = when {
    amount <= 0L -> "Rp 0"
    amount >= 1_000_000L -> {
        val millions = amount / 1_000_000.0
        if (amount % 1_000_000L == 0L) "${amount / 1_000_000L}jt" else String.format("%.1fjt", millions)
    }
    amount >= 1_000L -> "${amount / 1_000L}rb"
    else -> "Rp $amount"
}
