package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.MenuPerformanceRow
import com.example.data.model.MonthComparisonSummary
import com.example.ui.components.formatCompactRupiah
import com.example.ui.components.formatRupiah
import com.example.ui.theme.CopperAmber
import com.example.ui.theme.EspressoCardBorder
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.InfoSteel
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SageEmerald
import java.util.Locale

@Composable
fun SegmentDonutChart(
    minumanAmount: Long,
    billiardAmount: Long,
    modifier: Modifier = Modifier
) {
    val total = (minumanAmount + billiardAmount).coerceAtLeast(1L)
    val minumanSweep = (minumanAmount.toFloat() / total.toFloat()) * 360f
    val billiardSweep = 360f - minumanSweep

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Komposisi Pendapatan: Minuman vs Billiard",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(124.dp)
                ) {
                    Canvas(modifier = Modifier.size(116.dp)) {
                        val strokeWidth = 22.dp.toPx()
                        val diameter = size.minDimension - strokeWidth
                        val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                        val arcSize = Size(diameter, diameter)

                        if (minumanAmount + billiardAmount <= 0L) {
                            drawArc(
                                color = EspressoCardBorder,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                            )
                        } else {
                            drawArc(
                                color = GoldPrimary,
                                startAngle = -90f,
                                sweepAngle = minumanSweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                            )
                            drawArc(
                                color = InfoSteel,
                                startAngle = -90f + minumanSweep,
                                sweepAngle = billiardSweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Total",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatCompactRupiah(minumanAmount + billiardAmount),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = GoldPrimary
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LegendAmountRow(
                        color = GoldPrimary,
                        label = "Minuman (Bar + Online)",
                        amount = minumanAmount,
                        percent = (minumanAmount.toDouble() / total.toDouble()) * 100.0
                    )
                    LegendAmountRow(
                        color = InfoSteel,
                        label = "Billiard",
                        amount = billiardAmount,
                        percent = (billiardAmount.toDouble() / total.toDouble()) * 100.0
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendAmountRow(
    color: Color,
    label: String,
    amount: Long,
    percent: Double
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(color, CircleShape)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = "${formatRupiah(amount)} (${String.format(Locale.US, "%.1f%%", percent)})",
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.SemiBold
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun TopMenuBarChart(
    menuRows: List<MenuPerformanceRow>,
    modifier: Modifier = Modifier
) {
    val topItems = menuRows.filter { it.totalRevenue > 0L }.take(7)
    val maxVal = topItems.maxOfOrNull { it.totalRevenue }?.coerceAtLeast(1L) ?: 1L

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Menu Terlaris (Top ${topItems.size})",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            if (topItems.isEmpty()) {
                Text(
                    text = "Belum ada penjualan menu tercatat pada bulan ini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                topItems.forEach { item ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${item.menuName} (${item.totalQty}x)",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = formatCompactRupiah(item.totalRevenue),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (item.segment.name == "MINUMAN") GoldPrimary else InfoSteel
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (item.totalRevenue.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp),
                            color = if (item.segment.name == "MINUMAN") GoldPrimary else InfoSteel,
                            trackColor = EspressoCardBorder
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DailyTrendLineChart(
    title: String,
    seriesA: List<Pair<Int, Long>>,
    seriesB: List<Pair<Int, Long>>,
    labelA: String,
    labelB: String,
    colorA: Color = GoldPrimary,
    colorB: Color = InfoSteel,
    modifier: Modifier = Modifier
) {
    val allVals = (seriesA.map { it.second } + seriesB.map { it.second }).filter { it >= 0L }
    val maxVal = (allVals.maxOrNull() ?: 1L).coerceAtLeast(1L)
    val maxDay = ((seriesA.map { it.first } + seriesB.map { it.first }).maxOrNull() ?: 30).coerceAtLeast(2)

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(10.dp).background(colorA, CircleShape))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(labelA, style = MaterialTheme.typography.labelSmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(10.dp).background(colorB, CircleShape))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(labelB, style = MaterialTheme.typography.labelSmall)
                }
            }
            Spacer(modifier = Modifier.height(10.dp))

            if (seriesA.isEmpty() && seriesB.isEmpty()) {
                Text(
                    text = "Belum ada data harian untuk digambar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(155.dp)
                ) {
                    val leftPad = 8.dp.toPx()
                    val rightPad = 8.dp.toPx()
                    val topPad = 10.dp.toPx()
                    val bottomPad = 12.dp.toPx()
                    val w = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                    val h = (size.height - topPad - bottomPad).coerceAtLeast(1f)

                    // Horizontal reference lines
                    for (i in 0..3) {
                        val y = topPad + h * (i / 3f)
                        drawLine(
                            color = EspressoCardBorder.copy(alpha = 0.65f),
                            start = Offset(leftPad, y),
                            end = Offset(leftPad + w, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    fun drawSeries(points: List<Pair<Int, Long>>, color: Color) {
                        if (points.isEmpty()) return
                        val sorted = points.sortedBy { it.first }
                        val path = Path()
                        sorted.forEachIndexed { idx, (day, amount) ->
                            val xRatio = ((day - 1).toFloat() / (maxDay - 1).coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                            val yRatio = (amount.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                            val px = leftPad + xRatio * w
                            val py = topPad + h * (1f - yRatio)
                            if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                            drawCircle(color = color, radius = 3.5.dp.toPx(), center = Offset(px, py))
                        }
                        if (sorted.size >= 2) {
                            drawPath(path = path, color = color, style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round))
                        }
                    }

                    drawSeries(seriesA, colorA)
                    drawSeries(seriesB, colorB)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Tgl 1",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Puncak: ${formatCompactRupiah(maxVal)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Tgl $maxDay",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun ComparisonGroupedBarChart(
    comparison: MonthComparisonSummary,
    modifier: Modifier = Modifier
) {
    val rows = comparison.indicators.take(5)
    val maxAbs = rows.maxOfOrNull { maxOf(kotlin.math.abs(it.monthAValue), kotlin.math.abs(it.monthBValue)) }
        ?.coerceAtLeast(1L) ?: 1L

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Grafik Perbandingan: ${comparison.monthALabel} vs ${comparison.monthBLabel}",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(10.dp).background(CopperAmber, CircleShape))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(comparison.monthALabel, style = MaterialTheme.typography.labelSmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(10.dp).background(SageEmerald, CircleShape))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(comparison.monthBLabel, style = MaterialTheme.typography.labelSmall)
                }
            }

            rows.forEach { ind ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = ind.label,
                        style = MaterialTheme.typography.labelMedium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LinearProgressIndicator(
                            progress = { (kotlin.math.abs(ind.monthAValue).toFloat() / maxAbs.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier.weight(1f).height(7.dp),
                            color = CopperAmber,
                            trackColor = EspressoCardBorder
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = formatCompactRupiah(ind.monthAValue),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = CopperAmber
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LinearProgressIndicator(
                            progress = { (kotlin.math.abs(ind.monthBValue).toFloat() / maxAbs.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier.weight(1f).height(7.dp),
                            color = SageEmerald,
                            trackColor = EspressoCardBorder
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = formatCompactRupiah(ind.monthBValue),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = SageEmerald
                        )
                    }
                }
            }
        }
    }
}
