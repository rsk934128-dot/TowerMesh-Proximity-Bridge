package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.SyncAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.BridgeRouteMode
import com.example.core.SimBridgeSnapshot
import com.example.ui.UiStrings
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.QueueAmber
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.TelemetryCyan

@Composable
fun SimBridgeStatusCard(
    strings: UiStrings,
    snapshot: SimBridgeSnapshot,
    onToggleAutoFailover: (Boolean) -> Unit,
    onToggleEcoMode: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val (modeLabel, modeAccent) = when (snapshot.routeMode) {
        BridgeRouteMode.DUAL_BRIDGE -> strings.bridgeModeDual to SignalEmerald
        BridgeRouteMode.OFFLINE_MESH_BRIDGE -> strings.bridgeModeOffline to TelemetryCyan
        BridgeRouteMode.SIM_CLOUD_ONLY -> strings.bridgeModeSimOnly to QueueAmber
        BridgeRouteMode.STANDBY_NO_LINK -> strings.bridgeModeStandby to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sim_bridge_status_card"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .border(1.dp, modeAccent.copy(alpha = 0.42f), RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.bridgeTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = strings.bridgeSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(
                    text = modeLabel,
                    accentColor = modeAccent,
                    leadingDot = snapshot.routeMode != BridgeRouteMode.STANDBY_NO_LINK,
                    modifier = Modifier.testTag("sim_bridge_mode_pill")
                )
            }

            // Dual-Layer Parallel Visual Diagram: SIM Layer <---> CellMesh Parallel Layer
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BridgeEndpointBox(
                    icon = Icons.Rounded.SimCard,
                    title = strings.bridgeSimLayerLabel,
                    status = if (snapshot.simLayerReady) snapshot.simLabel else snapshot.cellularState.code,
                    detail = snapshot.simMccMnc.ifBlank { if (snapshot.internetOnline) "INET" else "NO SIM" },
                    accent = if (snapshot.simLayerReady) SignalEmerald else QueueAmber,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Rounded.SyncAlt,
                    contentDescription = null,
                    tint = modeAccent,
                    modifier = Modifier.size(22.dp)
                )
                BridgeEndpointBox(
                    icon = Icons.Rounded.Hub,
                    title = strings.bridgeMeshLayerLabel,
                    status = when {
                        snapshot.parallelLanReady && snapshot.parallelBleReady -> "LAN + BLE"
                        snapshot.parallelLanReady -> "LAN / AP"
                        snapshot.parallelBleReady -> "BLE P2P"
                        else -> "OFF"
                    },
                    detail = snapshot.bindingToken.ifBlank { "BND-READY" },
                    accent = if (snapshot.parallelMeshReady) TelemetryCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }

            if (snapshot.failoverEngaged) {
                StatusPill(
                    text = strings.bridgeFailoverActivePill,
                    accentColor = SignalEmerald,
                    leadingDot = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sim_bridge_failover_pill")
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.bridgeFailoverToggleTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = strings.bridgeFailoverToggleDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = snapshot.autoFailoverEnabled,
                    onCheckedChange = onToggleAutoFailover,
                    modifier = Modifier.testTag("sim_bridge_failover_switch")
                )
            }

            // Eco Radio & Low-RAM optimization strip
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (snapshot.ecoRadioModeEnabled) SignalEmerald.copy(alpha = 0.1f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    )
                    .border(
                        1.dp,
                        if (snapshot.ecoRadioModeEnabled) SignalEmerald.copy(alpha = 0.4f)
                        else MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(12.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.bridgeEcoTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = strings.bridgeEcoDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = snapshot.ecoRadioModeEnabled,
                        onCheckedChange = onToggleEcoMode,
                        modifier = Modifier.testTag("eco_radio_mode_switch")
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusPill(
                        text = if (snapshot.ecoRadioModeEnabled) strings.bridgeEcoBadge else "BEACON ${snapshot.heartbeatSeconds}s",
                        accentColor = if (snapshot.ecoRadioModeEnabled) SignalEmerald else TelemetryCyan,
                        leadingDot = snapshot.ecoRadioModeEnabled,
                        modifier = Modifier.testTag("sim_bridge_interval_pill")
                    )
                    if (snapshot.appRamMaxMb > 0) {
                        StatusPill(
                            text = "RAM ${snapshot.appRamUsedMb}/${snapshot.appRamMaxMb} MB",
                            accentColor = TelemetryCyan,
                            leadingDot = false,
                            modifier = Modifier.testTag("sim_bridge_ram_pill")
                        )
                    }
                }
            }

            Text(
                text = strings.bridgeHonestNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BridgeEndpointBox(
    icon: ImageVector,
    title: String,
    status: String,
    detail: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(accent.copy(alpha = 0.1f))
            .border(1.dp, accent.copy(alpha = 0.38f), RoundedCornerShape(14.dp))
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Text(
            text = status,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = JetBrainsMonoFont,
                fontWeight = FontWeight.Bold
            ),
            color = accent,
            maxLines = 1
        )
        Text(
            text = detail,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}
