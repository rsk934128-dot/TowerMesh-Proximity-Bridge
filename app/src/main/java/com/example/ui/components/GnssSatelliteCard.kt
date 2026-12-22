package com.example.ui.components

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.GpsNotFixed
import androidx.compose.material.icons.rounded.GpsOff
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SatelliteAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.GnssSatelliteMonitor
import com.example.core.GnssSnapshot
import com.example.core.SatelliteInfo
import com.example.ui.UiStrings
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.QueueAmber
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.TelemetryCyan
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun GnssSatelliteCard(
    strings: UiStrings,
    snapshot: GnssSnapshot,
    onToggleGnss: () -> Unit,
    onRequestPermissions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val statusAccent = when {
        !snapshot.hasPermission -> QueueAmber
        !snapshot.isGpsEnabled -> AlertCoral
        snapshot.hasFix && snapshot.usedInFixCount > 0 -> SignalEmerald
        snapshot.isListening -> TelemetryCyan
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val statusText = when {
        !snapshot.hasPermission -> strings.gnssPermRequired
        !snapshot.isGpsEnabled -> strings.gnssGpsOff
        snapshot.hasFix && snapshot.usedInFixCount > 0 -> strings.gnssFixLocked
        snapshot.isListening -> strings.gnssSearching
        else -> strings.gnssStandby
    }
    val statusIcon = when {
        !snapshot.isGpsEnabled -> Icons.Rounded.GpsOff
        snapshot.hasFix -> Icons.Rounded.GpsFixed
        else -> Icons.Rounded.GpsNotFixed
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .border(1.dp, statusAccent.copy(alpha = 0.38f), RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SatelliteAlt,
                        contentDescription = null,
                        tint = statusAccent,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = strings.gnssTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                StatusPill(
                    text = statusText,
                    accentColor = statusAccent,
                    icon = statusIcon,
                    leadingDot = snapshot.isListening,
                    modifier = Modifier.testTag("gnss_status_pill")
                )
            }

            // Sky Plot + Core Metrics
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SatelliteSkyPlot(
                    satellites = snapshot.satellites,
                    ringColor = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier
                        .size(132.dp)
                        .testTag("gnss_sky_plot")
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GnssMetricRow(
                        label = strings.gnssVisibleLabel,
                        value = "${snapshot.totalSatellites}",
                        color = TelemetryCyan
                    )
                    GnssMetricRow(
                        label = strings.gnssUsedInFixLabel,
                        value = "${snapshot.usedInFixCount}",
                        color = SignalEmerald
                    )
                    GnssMetricRow(
                        label = strings.gnssAvgSignalLabel,
                        value = if (snapshot.averageCn0DbHz > 0f) {
                            "${"%.1f".format(snapshot.averageCn0DbHz)} dB-Hz"
                        } else "—",
                        color = QueueAmber
                    )
                    GnssMetricRow(
                        label = strings.gnssAccuracyLabel,
                        value = snapshot.accuracyMeters?.let { "±${"%.1f".format(it)}m" } ?: "—",
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Coordinates Strip
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "LAT  ${snapshot.latitude?.let { "%.6f".format(it) } ?: "—"}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFont,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (snapshot.hasFix) SignalEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "LON  ${snapshot.longitude?.let { "%.6f".format(it) } ?: "—"}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFont,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (snapshot.hasFix) SignalEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "ALT  ${snapshot.altitudeMeters?.let { "${"%.1f".format(it)}m" } ?: "—"}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = snapshot.fixTimestamp?.let { formatTimeShort(it) } ?: "--:--:--",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Constellation chips
            if (snapshot.constellationCounts.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    snapshot.constellationCounts.entries.sortedByDescending { it.value }.forEach { (name, count) ->
                        StatusPill(
                            text = "$name: $count",
                            accentColor = TelemetryCyan,
                            leadingDot = false
                        )
                    }
                }
            }

            // Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!snapshot.hasPermission) {
                    Button(
                        onClick = onRequestPermissions,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("gnss_permission_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(strings.grantPermissions)
                    }
                } else {
                    Button(
                        onClick = onToggleGnss,
                        colors = if (snapshot.isListening) {
                            ButtonDefaults.buttonColors(
                                containerColor = QueueAmber,
                                contentColor = Color(0xFF2B1800)
                            )
                        } else {
                            ButtonDefaults.buttonColors(
                                containerColor = SignalEmerald,
                                contentColor = Color(0xFF02261A)
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("gnss_toggle_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = if (snapshot.isListening) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (snapshot.isListening) strings.gnssStopBtn else strings.gnssStartBtn,
                            maxLines = 1,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                if (!snapshot.isGpsEnabled) {
                    OutlinedButton(
                        onClick = {
                            runCatching { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("gnss_open_settings_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.gnssEnableGpsBtn, maxLines = 1)
                    }
                } else if (snapshot.hasFix) {
                    OutlinedButton(
                        onClick = {
                            val lat = snapshot.latitude ?: return@OutlinedButton
                            val lon = snapshot.longitude ?: return@OutlinedButton
                            val text = "CellMesh GPS Fix: %.6f, %.6f (Sat: %d/%d, Acc: %sm)".format(
                                lat,
                                lon,
                                snapshot.usedInFixCount,
                                snapshot.totalSatellites,
                                snapshot.accuracyMeters?.let { "%.1f".format(it) } ?: "—"
                            )
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, text)
                            }
                            runCatching { context.startActivity(Intent.createChooser(share, strings.gnssShareCoords)) }
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("gnss_share_coords_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.gnssShareCoords, maxLines = 1)
                    }
                }
            }

            if (!snapshot.statusMessage.isNullOrBlank()) {
                Text(
                    text = snapshot.statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = QueueAmber
                )
            }

            // Top Satellites List
            if (snapshot.satellites.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    snapshot.satellites.take(8).forEach { sat ->
                        SatelliteRow(sat = sat)
                    }
                }
            }

            Text(
                text = strings.gnssOfflineNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SatelliteSkyPlot(
    satellites: List<SatelliteInfo>,
    ringColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.aspectRatio(1f)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension / 2f - 6f

        // Background disc
        drawCircle(color = ringColor.copy(alpha = 0.12f), radius = radius, center = center)
        // Horizon, 30°, and 60° elevation rings
        drawCircle(color = ringColor.copy(alpha = 0.55f), radius = radius, center = center, style = Stroke(1.5f))
        drawCircle(color = ringColor.copy(alpha = 0.35f), radius = radius * 0.66f, center = center, style = Stroke(1f))
        drawCircle(color = ringColor.copy(alpha = 0.35f), radius = radius * 0.33f, center = center, style = Stroke(1f))

        // Compass crosshairs
        drawLine(
            color = ringColor.copy(alpha = 0.35f),
            start = Offset(center.x, center.y - radius),
            end = Offset(center.x, center.y + radius),
            strokeWidth = 1f
        )
        drawLine(
            color = ringColor.copy(alpha = 0.35f),
            start = Offset(center.x - radius, center.y),
            end = Offset(center.x + radius, center.y),
            strokeWidth = 1f
        )

        // Plot satellites by azimuth (0° = North) & elevation (90° = center)
        satellites.forEach { sat ->
            val el = sat.elevationDeg.coerceIn(0f, 90f)
            val dist = radius * (1f - (el / 90f))
            val rad = Math.toRadians(sat.azimuthDeg.toDouble() - 90.0)
            val x = center.x + (dist * cos(rad)).toFloat()
            val y = center.y + (dist * sin(rad)).toFloat()
            val dotColor = when {
                sat.usedInFix -> SignalEmerald
                sat.cn0DbHz >= 25f -> TelemetryCyan
                else -> QueueAmber
            }
            if (sat.usedInFix) {
                drawCircle(color = dotColor.copy(alpha = 0.28f), radius = 9f, center = Offset(x, y))
            }
            drawCircle(color = dotColor, radius = if (sat.usedInFix) 5f else 4f, center = Offset(x, y))
        }
    }
}

@Composable
private fun GnssMetricRow(label: String, value: String, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = JetBrainsMonoFont,
                fontWeight = FontWeight.Bold
            ),
            color = color
        )
    }
}

@Composable
private fun SatelliteRow(sat: SatelliteInfo) {
    val barColor = when {
        sat.usedInFix -> SignalEmerald
        sat.cn0DbHz >= 25f -> TelemetryCyan
        else -> QueueAmber
    }
    val fraction = (sat.cn0DbHz / 50f).coerceIn(0.05f, 1f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "${sat.constellation.take(3)}-${sat.svid}",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFont,
                fontWeight = FontWeight.Bold
            ),
            color = barColor,
            modifier = Modifier.width(56.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(6.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(barColor)
            )
        }
        Text(
            text = "${"%.0f".format(sat.cn0DbHz)} dB",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "${"%.0f".format(sat.elevationDeg)}°/${"%.0f".format(sat.azimuthDeg)}°",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = if (sat.usedInFix) "FIX" else GnssSatelliteMonitor.signalQualityLabel(sat.cn0DbHz).take(3),
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFont,
                fontWeight = FontWeight.Bold
            ),
            color = barColor
        )
    }
}
