package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RingVolume
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.LanNetworkInfo
import com.example.core.SignalType
import com.example.ui.UiStrings
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.TelemetryCyan

@Composable
fun SignalControlCard(
    strings: UiStrings,
    myCallerId: String,
    isLanListening: Boolean,
    lastSignalStatus: String?,
    onSendSignal: (SignalType, String) -> Unit,
    onTestRing: () -> Unit,
    lanInfo: LanNetworkInfo = LanNetworkInfo(),
    relayedCount: Int = 0,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var targetInput by remember { mutableStateOf("") }
    val isDialablePhone = remember(targetInput) {
        val clean = targetInput.trim()
        clean.length >= 6 && clean.all { it.isDigit() || it == '+' || it == '-' }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .border(1.dp, SignalEmerald.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.signalCenterTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                val badgeText = when {
                    lanInfo.isHotspotInterface -> strings.hotspotReadyBadge
                    lanInfo.isAvailable -> strings.lanReadyBadge
                    isLanListening -> strings.lanListeningBadge
                    else -> null
                }
                if (badgeText != null) {
                    StatusPill(
                        text = badgeText,
                        accentColor = if (lanInfo.isHotspotInterface) SignalEmerald else TelemetryCyan,
                        icon = Icons.Rounded.WifiTethering,
                        leadingDot = lanInfo.isHotspotInterface,
                        modifier = Modifier.testTag("lan_status_badge")
                    )
                }
            }

            // Net-Off Relay Route Priority & Counter
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.relayRouteLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                if (relayedCount > 0) {
                    Text(
                        text = "${strings.relayedCountLabel}: $relayedCount",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFont,
                            fontWeight = FontWeight.Bold
                        ),
                        color = TelemetryCyan,
                        modifier = Modifier.testTag("relayed_count_label")
                    )
                }
            }

            // Virtual Caller ID identity strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Badge,
                        contentDescription = null,
                        tint = TelemetryCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = strings.myCallerIdLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = myCallerId,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFont,
                        fontWeight = FontWeight.Bold
                    ),
                    color = SignalEmerald
                )
            }

            // Optional direct Caller ID or SIM dial number input
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = targetInput,
                    onValueChange = { targetInput = it },
                    placeholder = { Text(strings.targetCallerIdHint, maxLines = 1) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFont),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("target_caller_id_input")
                )
                if (isDialablePhone) {
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${targetInput.trim()}"))
                            context.startActivity(intent)
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("dial_sim_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.dialSimBtn, maxLines = 1)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onSendSignal(SignalType.RING, targetInput) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SignalEmerald,
                        contentColor = Color(0xFF02261A)
                    ),
                    modifier = Modifier
                        .weight(1.2f)
                        .height(48.dp)
                        .testTag("send_ring_signal_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(strings.sendRingBtn, maxLines = 1, style = MaterialTheme.typography.labelLarge)
                }

                Button(
                    onClick = { onSendSignal(SignalType.SOS, targetInput) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AlertCoral,
                        contentColor = Color(0xFF330608)
                    ),
                    modifier = Modifier
                        .weight(1.1f)
                        .height(48.dp)
                        .testTag("send_sos_signal_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Warning, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(strings.sendSosBtn, maxLines = 1, style = MaterialTheme.typography.labelLarge)
                }

                OutlinedButton(
                    onClick = { onSendSignal(SignalType.PING, targetInput) },
                    modifier = Modifier
                        .weight(0.85f)
                        .height(48.dp)
                        .testTag("send_ping_signal_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Sensors, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.sendPingBtn, maxLines = 1, style = MaterialTheme.typography.labelLarge)
                }
            }

            OutlinedButton(
                onClick = onTestRing,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("test_ringtone_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.RingVolume, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.testRingBtn, style = MaterialTheme.typography.labelLarge)
            }

            if (!lastSignalStatus.isNullOrBlank()) {
                StatusPill(
                    text = lastSignalStatus,
                    accentColor = SignalEmerald,
                    leadingDot = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Text(
                text = strings.callerIdHardwareNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
