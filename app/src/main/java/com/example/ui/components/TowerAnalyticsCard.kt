package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.SignalQuality
import com.example.core.TowerAnalyticsOverview
import com.example.core.CellTowerLookup
import com.example.data.CellTowerLogEntity
import com.example.ui.UiStrings
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.QueueAmber
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.TelemetryCyan
import kotlin.math.roundToInt

fun signalQualityColor(quality: SignalQuality): Color = when (quality) {
    SignalQuality.EXCELLENT -> SignalEmerald
    SignalQuality.GOOD -> TelemetryCyan
    SignalQuality.FAIR -> QueueAmber
    SignalQuality.WEAK -> AlertCoral
}

fun signalQualityLabel(quality: SignalQuality, strings: UiStrings): String = when (quality) {
    SignalQuality.EXCELLENT -> strings.signalExcellent
    SignalQuality.GOOD -> strings.signalGood
    SignalQuality.FAIR -> strings.signalFair
    SignalQuality.WEAK -> strings.signalWeak
}

@Composable
fun TowerAnalyticsOverviewCard(
    overview: TowerAnalyticsOverview,
    strings: UiStrings,
    modifier: Modifier = Modifier
) {
    val avgColor = overview.avgDbm?.let {
        signalQualityColor(CellTowerLookup.classifySignal("LTE", it))
    } ?: MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .border(1.dp, TelemetryCyan.copy(alpha = 0.28f), RoundedCornerShape(18.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Analytics,
                        contentDescription = null,
                        tint = TelemetryCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = strings.analyticsTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (overview.liveSamples > 0) {
                        StatusPill(
                            text = "LIVE ${overview.liveSamples}",
                            accentColor = SignalEmerald,
                            leadingDot = true
                        )
                    }
                    if (overview.sandboxSamples > 0) {
                        StatusPill(
                            text = "SANDBOX ${overview.sandboxSamples}",
                            accentColor = QueueAmber,
                            leadingDot = false
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnalyticsTile(
                    label = strings.analyticsUniqueTowers,
                    value = overview.uniqueTowers.toString(),
                    accent = TelemetryCyan,
                    modifier = Modifier.weight(1f)
                )
                AnalyticsTile(
                    label = strings.analyticsReadings,
                    value = overview.totalSamples.toString(),
                    accent = SignalEmerald,
                    modifier = Modifier.weight(1f)
                )
                AnalyticsTile(
                    label = strings.analyticsAvgSignal,
                    value = overview.avgDbm?.let { "$it dBm" } ?: "—",
                    accent = avgColor,
                    modifier = Modifier.weight(1f)
                )
            }

            if (overview.carrierStats.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    overview.carrierStats.take(6).forEach { stat ->
                        val chipColor = signalQualityColor(
                            CellTowerLookup.classifySignal("LTE", stat.avgDbm.roundToInt())
                        )
                        StatusPill(
                            text = "${stat.carrierName} • ${stat.uniqueTowers}T • ${stat.avgDbm.roundToInt()} dBm",
                            accentColor = chipColor,
                            leadingDot = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.09f))
            .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
            .padding(vertical = 8.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = JetBrainsMonoFont,
                fontWeight = FontWeight.Bold
            ),
            color = accent,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

/**
 * Draws a responsive Compose Canvas signal strength trend chart (dBm over capture samples).
 * Handles single-sample points gracefully and scales dynamically to the container size.
 */
@Composable
fun SignalTrendChart(
    samples: List<CellTowerLogEntity>,
    accentColor: Color,
    height: Dp = 92.dp,
    showReferenceLabels: Boolean = true,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    val minRange = if (samples.isEmpty()) -115f else minOf(-115f, samples.minOf { it.dbm }.toFloat() - 6f)
    val maxRange = if (samples.isEmpty()) -60f else maxOf(-60f, samples.maxOf { it.dbm }.toFloat() + 6f)
    val span = (maxRange - minRange).coerceAtLeast(10f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(height - 16.dp)) {
            val w = size.width
            val h = size.height
            val padH = 6.dp.toPx()
            val padV = 6.dp.toPx()
            val plotW = (w - padH * 2).coerceAtLeast(1f)
            val plotH = (h - padV * 2).coerceAtLeast(1f)

            // Reference threshold lines (-75, -90, -105 dBm)
            val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            listOf(-75f, -90f, -105f).forEach { ref ->
                val normY = ((maxRange - ref) / span).coerceIn(0f, 1f)
                val y = padV + normY * plotH
                drawLine(
                    color = gridColor.copy(alpha = 0.65f),
                    start = Offset(padH, y),
                    end = Offset(w - padH, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dash
                )
            }

            if (samples.isEmpty()) return@Canvas

            val points = samples.mapIndexed { idx, s ->
                val x = if (samples.size == 1) {
                    w / 2f
                } else {
                    padH + (idx.toFloat() / (samples.size - 1).toFloat()) * plotW
                }
                val normY = ((maxRange - s.dbm.toFloat()) / span).coerceIn(0f, 1f)
                val y = padV + normY * plotH
                Offset(x, y)
            }

            if (points.size >= 2) {
                val linePath = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    for (i in 1 until points.size) {
                        val prev = points[i - 1]
                        val cur = points[i]
                        val midX = (prev.x + cur.x) / 2f
                        cubicTo(midX, prev.y, midX, cur.y, cur.x, cur.y)
                    }
                }
                val fillPath = Path().apply {
                    addPath(linePath)
                    lineTo(points.last().x, h - padV)
                    lineTo(points.first().x, h - padV)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(accentColor.copy(alpha = 0.32f), accentColor.copy(alpha = 0.02f)),
                        startY = padV,
                        endY = h - padV
                    )
                )
                drawPath(
                    path = linePath,
                    color = accentColor,
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            points.forEachIndexed { idx, pt ->
                val isLast = idx == points.lastIndex
                drawCircle(
                    color = accentColor.copy(alpha = if (isLast) 0.25f else 0.14f),
                    radius = if (isLast) 6.5.dp.toPx() else 4.dp.toPx(),
                    center = pt
                )
                drawCircle(
                    color = if (isLast) accentColor else accentColor.copy(alpha = 0.85f),
                    radius = if (isLast) 3.4.dp.toPx() else 2.2.dp.toPx(),
                    center = pt
                )
            }
        }

        if (showReferenceLabels) {
            Column(
                modifier = Modifier.align(Alignment.TopStart),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "${maxRange.roundToInt()} dBm",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                    color = labelColor.copy(alpha = 0.8f)
                )
            }
            Text(
                text = "${minRange.roundToInt()} dBm",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                color = labelColor.copy(alpha = 0.8f),
                modifier = Modifier.align(Alignment.BottomStart)
            )
        }
    }
}
