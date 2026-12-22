package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.example.data.CellTowerLogEntity
import com.example.data.NearbyPeerEntity
import com.example.ui.theme.QueueAmber
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.TelemetryCyan
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun RadarCanvas(
    towers: List<CellTowerLogEntity>,
    peers: List<NearbyPeerEntity>,
    isOnline: Boolean,
    isActiveSweep: Boolean,
    modifier: Modifier = Modifier
) {
    val sweepColor = if (isOnline) SignalEmerald else QueueAmber
    val ringColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    val surfaceGlow = MaterialTheme.colorScheme.surface.copy(alpha = 0.25f)

    val transition = rememberInfiniteTransition(label = "radar_sweep")
    val sweepAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isActiveSweep) 2800 else 5600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep_angle"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Box(
        modifier = modifier.aspectRatio(1f),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val radius = (minOf(w, h) / 2f) - 10.dp.toPx()
            val center = Offset(w / 2f, h / 2f)

            // Subtle ambient radial background
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        sweepColor.copy(alpha = 0.14f),
                        surfaceGlow,
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )

            // Concentric signal rings (strong -> weak dBm)
            listOf(0.28f, 0.54f, 0.78f, 1.0f).forEachIndexed { idx, factor ->
                drawCircle(
                    color = if (idx == 3) sweepColor.copy(alpha = 0.35f) else ringColor,
                    radius = radius * factor,
                    center = center,
                    style = Stroke(width = if (idx == 3) 1.6.dp.toPx() else 1.dp.toPx())
                )
            }

            // Crosshair lines
            drawLine(
                color = ringColor.copy(alpha = 0.45f),
                start = Offset(center.x - radius, center.y),
                end = Offset(center.x + radius, center.y),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = ringColor.copy(alpha = 0.45f),
                start = Offset(center.x, center.y - radius),
                end = Offset(center.x, center.y + radius),
                strokeWidth = 1.dp.toPx()
            )

            // Diagonal ticks on outer ring
            for (deg in 0 until 360 step 30) {
                val rad = deg * PI / 180.0
                val inner = radius * if (deg % 90 == 0) 0.90f else 0.95f
                drawLine(
                    color = sweepColor.copy(alpha = if (deg % 90 == 0) 0.5f else 0.25f),
                    start = Offset(center.x + (cos(rad) * inner).toFloat(), center.y + (sin(rad) * inner).toFloat()),
                    end = Offset(center.x + (cos(rad) * radius).toFloat(), center.y + (sin(rad) * radius).toFloat()),
                    strokeWidth = 1.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Rotating radar sweep sector
            rotate(degrees = sweepAngle, pivot = center) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to Color.Transparent,
                        0.72f to Color.Transparent,
                        0.96f to sweepColor.copy(alpha = 0.28f),
                        1.0f to sweepColor.copy(alpha = 0.55f),
                        center = center
                    ),
                    startAngle = 270f,
                    sweepAngle = 95f,
                    useCenter = true,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f)
                )
                drawLine(
                    color = sweepColor.copy(alpha = 0.92f),
                    start = center,
                    end = Offset(center.x, center.y - radius),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Cell tower blips positioned by signal strength (stronger = closer)
            towers.take(8).forEachIndexed { idx, tower ->
                val norm = ((-tower.dbm).coerceIn(50, 125) - 50) / 75f
                val dist = radius * (0.24f + norm * 0.62f)
                val angleDeg = (abs(tower.cellId.hashCode() + idx * 71) % 360).toDouble()
                val rad = angleDeg * PI / 180.0
                val pt = Offset(
                    x = center.x + (cos(rad) * dist).toFloat(),
                    y = center.y + (sin(rad) * dist).toFloat()
                )
                val blipColor = when {
                    tower.isRegistered -> SignalEmerald
                    tower.radioType.startsWith("5G") -> TelemetryCyan
                    else -> QueueAmber
                }

                // Connection link from device center to registered tower
                if (tower.isRegistered) {
                    drawLine(
                        color = blipColor.copy(alpha = 0.35f),
                        start = center,
                        end = pt,
                        strokeWidth = 1.2.dp.toPx()
                    )
                    drawCircle(
                        color = blipColor.copy(alpha = 0.25f * pulse),
                        radius = 15.dp.toPx() * pulse,
                        center = pt
                    )
                }
                drawCircle(
                    color = blipColor,
                    radius = if (tower.isRegistered) 6.5.dp.toPx() else 4.8.dp.toPx(),
                    center = pt
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.85f),
                    radius = if (tower.isRegistered) 2.5.dp.toPx() else 1.8.dp.toPx(),
                    center = pt
                )
            }

            // Nearby BLE / Cell-Matched peer nodes
            peers.take(10).forEachIndexed { idx, peer ->
                val norm = ((-peer.rssi).coerceIn(40, 100) - 40) / 60f
                val dist = radius * (0.18f + norm * 0.68f)
                val angleDeg = (abs(peer.address.hashCode() + idx * 53) % 360).toDouble()
                val rad = angleDeg * PI / 180.0
                val pt = Offset(
                    x = center.x + (cos(rad) * dist).toFloat(),
                    y = center.y + (sin(rad) * dist).toFloat()
                )
                val peerColor = if (peer.isSameTower) TelemetryCyan else Color(0xFFA78BFA)
                if (peer.isSameTower) {
                    drawLine(
                        color = peerColor.copy(alpha = 0.3f),
                        start = center,
                        end = pt,
                        strokeWidth = 1.dp.toPx()
                    )
                }
                drawCircle(
                    color = peerColor.copy(alpha = 0.25f * pulse),
                    radius = 10.dp.toPx(),
                    center = pt
                )
                drawCircle(
                    color = peerColor,
                    radius = 4.dp.toPx(),
                    center = pt
                )
            }

            // Center self device marker
            drawCircle(
                color = sweepColor.copy(alpha = 0.22f * pulse),
                radius = 14.dp.toPx() * pulse,
                center = center
            )
            drawCircle(
                color = sweepColor,
                radius = 6.dp.toPx(),
                center = center
            )
            drawCircle(
                color = Color.White,
                radius = 2.4.dp.toPx(),
                center = center
            )
        }
    }
}
