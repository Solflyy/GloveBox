package com.diolog.tracker.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diolog.tracker.R
import com.diolog.tracker.domain.BikeBrainEngine
import com.diolog.tracker.domain.MileageCalculator
import com.diolog.tracker.domain.ReportProgressPoint
import com.diolog.tracker.domain.ReportRange
import kotlin.math.roundToInt

/**
 * Screen 9: Reports & Statistics matching Month / 3 Months / Year selector, period pager, and smooth line graph.
 */
@Composable
fun ReportsStatisticsScreen(
    uiState: MainUiState,
    onBack: () -> Unit,
    onExportCsv: () -> Unit
) {
    var selectedRange by remember { mutableStateOf(ReportRange.MONTH) }
    var periodOffset by remember { mutableIntStateOf(0) }

    val stats = remember(uiState.fuelEntries, uiState.summary.mileageByEntryId, selectedRange, periodOffset) {
        MileageCalculator.calculateReport(
            fuelEntries = uiState.fuelEntries,
            mileageByEntryId = uiState.summary.mileageByEntryId,
            range = selectedRange,
            periodOffset = periodOffset
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GbBackground)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            GbScreenTopBar(
                title = "Reports & Statistics",
                onBack = onBack
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Month | 3 Months | Year segmented bar
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(30.dp))
                            .background(GbSurface)
                            .border(1.dp, GbOutline.copy(alpha = 0.55f), RoundedCornerShape(30.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ReportRange.entries.forEach { range ->
                            val active = range == selectedRange
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 42.dp)
                                    .clip(RoundedCornerShape(26.dp))
                                    .background(if (active) GbPrimary else Color.Transparent)
                                    .clickable {
                                        selectedRange = range
                                        periodOffset = 0
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = range.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) GbOnPrimary else GbTextSecondary
                                )
                            }
                        }
                    }
                }

                // Period navigation row: <   December 2026   >
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable { periodOffset += 1 },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("<", fontSize = 20.sp, color = GbTextPrimary, fontWeight = FontWeight.Medium)
                        }

                        Text(
                            text = stats.periodLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = GbTextPrimary
                        )

                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable(enabled = periodOffset > 0) {
                                    if (periodOffset > 0) periodOffset -= 1
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = ">",
                                fontSize = 20.sp,
                                color = if (periodOffset > 0) GbTextPrimary else GbTextSecondary.copy(alpha = 0.35f),
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                // Top 2 cards: Total Distance | Avg. Mileage
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ReportStatTile(
                            iconRes = R.drawable.gb_ic_fuel,
                            bigValue = if (stats.totalDistanceKm > 0) "${stats.totalDistanceKm.roundToInt()} km" else "0 km",
                            label = "Total Distance",
                            modifier = Modifier.weight(1f)
                        )
                        ReportStatTile(
                            iconRes = R.drawable.gb_ic_chart,
                            bigValue = stats.averageMileageKmPerL?.let { "${BikeBrainEngine.fmt1(it)} km/L" } ?: "--",
                            label = "Avg. Mileage",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Mileage Progress (km/L) amber line chart card
                item {
                    MileageProgressLineCard(points = stats.progressPoints)
                }

                // Bottom 2 cards: Total Spent | Refills
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ReportStatTile(
                            iconRes = R.drawable.gb_ic_document,
                            bigValue = "₹${formatCleanNumber(stats.totalSpentInr)}",
                            label = "Total Spent",
                            modifier = Modifier.weight(1f)
                        )
                        ReportStatTile(
                            iconRes = R.drawable.gb_ic_fuel,
                            bigValue = stats.refillCount.toString(),
                            label = "Refills",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    GbSecondaryButton(
                        text = "Export Fuel Log CSV",
                        iconRes = R.drawable.ic_share,
                        onClick = onExportCsv,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun ReportStatTile(
    iconRes: Int,
    bigValue: String,
    label: String,
    modifier: Modifier = Modifier
) {
    GloveBoxCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                painterResource(iconRes),
                contentDescription = null,
                tint = GbPrimary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = bigValue,
                style = NumericMonoLarge.copy(fontSize = 22.sp),
                color = GbTextPrimary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = GbTextSecondary
            )
        }
    }
}

@Composable
private fun MileageProgressLineCard(points: List<ReportProgressPoint>) {
    val validValues = points.mapNotNull { it.mileageKmPerL }
    val minVal = ((validValues.minOrNull() ?: 20.0) - 5.0).coerceAtLeast(5.0)
    val maxVal = ((validValues.maxOrNull() ?: 50.0) + 5.0).coerceAtLeast(minVal + 15.0)

    GloveBoxCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Mileage Progress (km/L)",
                style = MaterialTheme.typography.titleMedium,
                color = GbTextPrimary
            )

            if (validValues.isEmpty()) {
                Text(
                    text = "Log at least 2 full-tank entries to view the mileage curve.",
                    style = MaterialTheme.typography.bodySmall,
                    color = GbTextSecondary
                )
            } else {
                val plottedIndices = points.mapIndexedNotNull { idx, p ->
                    p.mileageKmPerL?.let { idx to it }
                }
                val yTicks = listOf(
                    maxVal.roundToInt(),
                    ((minVal + (maxVal - minVal) * 0.66).roundToInt()),
                    ((minVal + (maxVal - minVal) * 0.33).roundToInt()),
                    minVal.roundToInt()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .width(28.dp)
                            .height(140.dp)
                            .padding(vertical = 8.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        yTicks.forEach { tick ->
                            Text(
                                text = tick.toString(),
                                style = NumericMonoSmall.copy(fontSize = 11.sp),
                                color = GbTextSecondary
                            )
                        }
                    }

                    Canvas(
                        modifier = Modifier
                            .weight(1f)
                            .height(140.dp)
                    ) {
                        val leftPad = 14f
                        val rightPad = 14f
                        val topPad = 14f
                        val bottomPad = 14f
                        val plotW = size.width - leftPad - rightPad
                        val plotH = size.height - topPad - bottomPad

                        for (g in 0..3) {
                            val gy = topPad + (plotH * g / 3f)
                            drawLine(
                                color = Color.White.copy(alpha = 0.08f),
                                start = Offset(leftPad, gy),
                                end = Offset(size.width - rightPad, gy),
                                strokeWidth = 1.5f
                            )
                        }

                        val stepX = if (points.size > 1) plotW / (points.size - 1).toFloat() else plotW
                        val coords = plottedIndices.map { (idx, v) ->
                            val frac = ((v - minVal) / (maxVal - minVal)).toFloat().coerceIn(0f, 1f)
                            Offset(
                                x = leftPad + idx * stepX,
                                y = topPad + plotH * (1f - frac)
                            )
                        }

                        if (coords.size >= 2) {
                            val areaPath = Path().apply {
                                moveTo(coords.first().x, topPad + plotH)
                                coords.forEach { pt -> lineTo(pt.x, pt.y) }
                                lineTo(coords.last().x, topPad + plotH)
                                close()
                            }
                            drawPath(
                                path = areaPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(GbPrimary.copy(alpha = 0.30f), Color.Transparent),
                                    startY = topPad,
                                    endY = topPad + plotH
                                )
                            )

                            val linePath = Path().apply {
                                moveTo(coords.first().x, coords.first().y)
                                for (i in 1 until coords.size) {
                                    lineTo(coords[i].x, coords[i].y)
                                }
                            }
                            drawPath(
                                path = linePath,
                                color = GbPrimary,
                                style = Stroke(width = 5f, cap = StrokeCap.Round)
                            )
                        }

                        coords.forEach { pt ->
                            drawCircle(color = GbPrimary.copy(alpha = 0.25f), radius = 12f, center = pt)
                            drawCircle(color = GbPrimary, radius = 6f, center = pt)
                            drawCircle(color = GbTextPrimary, radius = 2.5f, center = pt)
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 28.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val labelStride = if (points.size > 6) 2 else 1
                    points.forEachIndexed { idx, point ->
                        Text(
                            text = if (idx % labelStride == 0) point.label else "",
                            style = MaterialTheme.typography.labelMedium,
                            color = GbTextSecondary
                        )
                    }
                }
            }
        }
    }
}
