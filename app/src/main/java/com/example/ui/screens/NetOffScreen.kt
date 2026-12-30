package com.example.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.AirplanemodeInactive
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.CallReceived
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import android.net.Uri
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Devices
import com.example.core.DeviceRadioStatus
import com.example.core.EmergencyServiceState
import com.example.core.LanNetworkInfo
import com.example.core.LanPeerBeacon
import com.example.core.PairLinkPayload
import com.example.core.PeerLockAction
import com.example.core.PingAckResult
import com.example.core.PingAckStatus
import com.example.core.SecurityShieldReport
import com.example.core.SignalType
import com.example.core.SimBridgeSnapshot
import com.example.core.SimSnapshot
import com.example.data.MeshMessageEntity
import com.example.data.NearbyPeerEntity
import com.example.data.RadarSettings
import com.example.service.BleServiceStats
import com.example.ui.UiStrings
import com.example.ui.components.LinkAndPrivacyTestCard
import com.example.ui.components.SimBridgeStatusCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatTimeShort
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.QueueAmber
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.TelemetryCyan

private enum class NetOffFilter { ALL, TX, RX, RELAY }

@Composable
fun NetOffScreen(
    strings: UiStrings,
    settings: RadarSettings,
    radioStatus: DeviceRadioStatus,
    lanInfo: LanNetworkInfo,
    isLanListening: Boolean,
    isBleServiceRunning: Boolean,
    bleServiceStats: BleServiceStats,
    relayedCount: Int,
    emergencyServiceState: EmergencyServiceState,
    lanPeers: List<LanPeerBeacon>,
    nearbyPeers: List<NearbyPeerEntity>,
    messages: List<MeshMessageEntity>,
    pingAckHistory: List<PingAckResult>,
    ackedPacketIds: Map<String, Long>,
    lastSignalStatus: String?,
    onToggleAlwaysActive: (Boolean) -> Unit,
    onRefreshStatus: () -> Unit,
    onScanDevices: () -> Unit,
    onBroadcastEmergencySos: () -> Unit,
    onSendNetOffSignal: (SignalType, String, String) -> Unit,
    onToggleRadioTest: (Boolean) -> Unit = {},
    onRotateVirtualTestId: () -> Unit = {},
    securityShield: SecurityShieldReport = SecurityShieldReport(),
    simSnapshot: SimSnapshot = SimSnapshot(),
    simBridgeState: SimBridgeSnapshot = SimBridgeSnapshot(),
    onToggleSimBridgeFailover: (Boolean) -> Unit = {},
    onToggleEcoMode: (Boolean) -> Unit = {},
    onPairPeer: (PairLinkPayload) -> Unit = {},
    onUnlinkPeer: () -> Unit = {},
    onToggleRemoteLockConsent: (Boolean) -> Unit = {},
    onSendRemoteLock: (PeerLockAction) -> Unit = {},
    onLocalOverrideUnlock: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var targetDraft by remember { mutableStateOf("") }
    var messageDraft by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(NetOffFilter.ALL) }

    val txCount = remember(messages) {
        messages.count { !it.isIncoming && !it.transportMode.startsWith("RELAY_") }
    }
    val rxCount = remember(messages) {
        messages.count { it.isIncoming }
    }
    val totalRelayCount = remember(messages, relayedCount) {
        maxOf(relayedCount, messages.count { it.transportMode.startsWith("RELAY_") })
    }

    val filteredMessages = remember(messages, filter) {
        when (filter) {
            NetOffFilter.ALL -> messages
            NetOffFilter.TX -> messages.filter { !it.isIncoming && !it.transportMode.startsWith("RELAY_") }
            NetOffFilter.RX -> messages.filter { it.isIncoming }
            NetOffFilter.RELAY -> messages.filter { it.transportMode.startsWith("RELAY_") }
        }
    }

    val isFullDuplexActive = isLanListening && (isBleServiceRunning || radioStatus.isHotspotOrLanReady)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + Refresh
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.netOffTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = strings.netOffSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onRefreshStatus,
                    modifier = Modifier.testTag("netoff_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = strings.netOffRefreshStatus,
                        tint = TelemetryCyan
                    )
                }
            }
        }

        // Virtual Node ID (IMEI-style software identifier) Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier
                        .border(1.dp, TelemetryCyan.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Fingerprint,
                                contentDescription = null,
                                tint = TelemetryCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = strings.netOffNodeIdLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        StatusPill(
                            text = if (radioStatus.hasActiveOfflineRadio) strings.netOffRadioReady else strings.netOffRadioMissing,
                            accentColor = if (radioStatus.hasActiveOfflineRadio) SignalEmerald else QueueAmber,
                            leadingDot = radioStatus.hasActiveOfflineRadio
                        )
                    }

                    val nodeMatches = com.example.core.SimLockManager.isNodeIdentityMatched(settings)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = settings.effectiveNodeId,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFont,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (settings.sandboxModeEnabled) QueueAmber else SignalEmerald,
                            maxLines = 1,
                            modifier = Modifier.testTag("virtual_node_id_text")
                        )
                        Text(
                            text = "Caller ID: ${settings.virtualCallerId}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                            color = TelemetryCyan
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                text = if (settings.sandboxModeEnabled) strings.radioTestOnBadge else strings.radioTestOffBadge,
                                accentColor = if (settings.sandboxModeEnabled) QueueAmber else TelemetryCyan,
                                leadingDot = settings.sandboxModeEnabled,
                                modifier = Modifier.testTag("virtual_node_mode_pill")
                            )
                            StatusPill(
                                text = if (lanInfo.isHotspotInterface) "HOTSPOT" else if (lanInfo.isAvailable) "LAN" else "BT-ONLY",
                                accentColor = if (lanInfo.isHotspotInterface) SignalEmerald else TelemetryCyan,
                                leadingDot = false
                            )
                            if (settings.singleNodeLockEnabled) {
                                StatusPill(
                                    text = if (nodeMatches) strings.singleNodeMatchedPill else strings.singleNodeMismatchPill,
                                    accentColor = if (nodeMatches) SignalEmerald else AlertCoral,
                                    leadingDot = true,
                                    modifier = Modifier.testTag("netoff_single_lock_status_pill")
                                )
                            }
                            if (settings.imeiLockEnabled && settings.lockedImeiMask.isNotBlank()) {
                                StatusPill(
                                    text = "IMEI: ${settings.lockedImeiMask.takeLast(4)} ✓",
                                    accentColor = SignalEmerald,
                                    leadingDot = false,
                                    modifier = Modifier.testTag("netoff_imei_lock_pill")
                                )
                            }
                        }
                    }

                    // Radio Network Test (ON / OFF) switch for virtual IMEI-style Node ID testing
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (settings.sandboxModeEnabled) QueueAmber.copy(alpha = 0.12f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            )
                            .border(
                                1.dp,
                                if (settings.sandboxModeEnabled) QueueAmber.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(12.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = strings.radioTestToggleTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = strings.radioTestToggleDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.sandboxModeEnabled,
                            onCheckedChange = onToggleRadioTest,
                            modifier = Modifier.testTag("radio_network_test_switch")
                        )
                    }

                    if (settings.sandboxModeEnabled) {
                        OutlinedButton(
                            onClick = onRotateVirtualTestId,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("rotate_virtual_test_id_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.radioTestRotateIdBtn, maxLines = 1)
                        }
                    }

                    Text(
                        text = strings.netOffNodeIdNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // SIM-Parallel Bridge Layer (separate app-level connection layer beside the SIM)
        item {
            SimBridgeStatusCard(
                strings = strings,
                snapshot = simBridgeState,
                onToggleAutoFailover = onToggleSimBridgeFailover,
                onToggleEcoMode = onToggleEcoMode
            )
        }

        // Link & Carrier Privacy Test Lab (Zero-IMEI pairing link + live privacy self-audit)
        item {
            LinkAndPrivacyTestCard(
                strings = strings,
                language = settings.language,
                settings = settings,
                securityShield = securityShield,
                simSnapshot = simSnapshot,
                serviceState = emergencyServiceState,
                onPingLinkedPeer = { peerCallerId ->
                    onSendNetOffSignal(SignalType.PING, "Linked privacy test ping", peerCallerId)
                },
                onPairPeer = onPairPeer,
                onUnlinkPeer = onUnlinkPeer,
                onToggleRemoteLockConsent = onToggleRemoteLockConsent,
                onSendRemoteLock = onSendRemoteLock,
                onLocalOverrideUnlock = onLocalOverrideUnlock
            )
        }

        // Emergency Service State & Multi-Device Net-Off Roster Card
        item {
            val (stateLabel, stateAccent) = when (emergencyServiceState) {
                EmergencyServiceState.EMERGENCY_ONLY -> strings.emergencyStateEmergencyOnly to QueueAmber
                EmergencyServiceState.IN_SERVICE -> strings.emergencyStateInService to SignalEmerald
                EmergencyServiceState.OUT_OF_SERVICE -> strings.emergencyStateOutOfService to AlertCoral
                EmergencyServiceState.POWER_OFF -> strings.emergencyStatePowerOff to AlertCoral
                EmergencyServiceState.UNKNOWN -> strings.emergencyStateUnknown to MaterialTheme.colorScheme.onSurfaceVariant
            }
            val bleOnlyPeers = remember(nearbyPeers, lanPeers) {
                val lanIds = lanPeers.map { it.callerId.uppercase() }.toSet()
                nearbyPeers.filter { !it.address.startsWith("LAN:") && it.displayName.uppercase() !in lanIds }
            }
            val totalDevices = lanPeers.size + bleOnlyPeers.size

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier
                        .border(1.dp, stateAccent.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.emergencySectionTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        StatusPill(
                            text = "$totalDevices",
                            accentColor = TelemetryCyan,
                            icon = Icons.Rounded.Devices,
                            leadingDot = totalDevices > 0,
                            modifier = Modifier.testTag("multi_device_count_pill")
                        )
                    }

                    StatusPill(
                        text = stateLabel,
                        accentColor = stateAccent,
                        leadingDot = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("emergency_service_state_pill")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onBroadcastEmergencySos,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AlertCoral,
                                contentColor = Color(0xFF330608)
                            ),
                            modifier = Modifier
                                .weight(1.2f)
                                .height(48.dp)
                                .testTag("emergency_broadcast_sos_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Warning, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(strings.emergencyBroadcastSosBtn, maxLines = 1, style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:999")))
                                }
                            },
                            modifier = Modifier
                                .weight(0.95f)
                                .height(48.dp)
                                .testTag("emergency_dial_999_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.emergencyDial999Btn, maxLines = 1, style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${strings.multiDeviceRosterTitle} ($totalDevices)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        OutlinedButton(
                            onClick = onScanDevices,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("multi_device_scan_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.multiDeviceScanBtn, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    if (totalDevices == 0) {
                        Text(
                            text = strings.multiDeviceRosterEmpty,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            lanPeers.forEach { peer ->
                                DetectedDeviceRow(
                                    callerId = peer.callerId,
                                    subtitle = "${peer.virtualNodeId} • ${peer.serviceState} • ${peer.sourceIp}",
                                    transportTag = "Hotspot/LAN",
                                    accent = SignalEmerald,
                                    rssiLabel = peer.signalDbm?.let { "$it dBm" } ?: "LAN",
                                    pingLabel = strings.pingDeviceBtn,
                                    onPing = { onSendNetOffSignal(SignalType.PING, "Live reachability ping", peer.callerId) }
                                )
                            }
                            bleOnlyPeers.forEach { peer ->
                                DetectedDeviceRow(
                                    callerId = peer.displayName,
                                    subtitle = "${peer.matchedTowerKey} • ${peer.address}",
                                    transportTag = if (peer.isSameTower) "BLE • Same Tower" else "BLE P2P",
                                    accent = if (peer.isSameTower) SignalEmerald else TelemetryCyan,
                                    rssiLabel = "${peer.rssi} dBm"
                                )
                            }
                        }
                    }

                    Text(
                        text = strings.emergencyHardwareNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Always-Active Simultaneous TX / RX Control Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier
                        .border(
                            1.dp,
                            (if (isFullDuplexActive) SignalEmerald else QueueAmber).copy(alpha = 0.4f),
                            RoundedCornerShape(20.dp)
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WifiTethering,
                            contentDescription = null,
                            tint = if (settings.netOffAlwaysActive) SignalEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(26.dp)
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = strings.netOffAlwaysActiveTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = strings.netOffAlwaysActiveDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.netOffAlwaysActive,
                            onCheckedChange = onToggleAlwaysActive,
                            modifier = Modifier.testTag("netoff_always_active_switch")
                        )
                    }

                    // Live TX / RX / Relay Counters
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DuplexCounterCard(
                            label = strings.netOffTxLabel,
                            count = txCount,
                            detail = if (lanInfo.isAvailable || bleServiceStats.isAdvertising) "ACTIVE" else "WAIT",
                            accent = SignalEmerald,
                            icon = Icons.AutoMirrored.Rounded.Send,
                            modifier = Modifier.weight(1f)
                        )
                        DuplexCounterCard(
                            label = strings.netOffRxLabel,
                            count = rxCount,
                            detail = if (isLanListening || bleServiceStats.isScanning) "LISTEN" else "OFF",
                            accent = TelemetryCyan,
                            icon = Icons.Rounded.CallReceived,
                            modifier = Modifier.weight(1f)
                        )
                        DuplexCounterCard(
                            label = strings.netOffRelayLabel,
                            count = totalRelayCount,
                            detail = if (settings.autoRelayEnabled) "MAX 3" else "OFF",
                            accent = QueueAmber,
                            icon = Icons.Rounded.Hub,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Airplane Mode & Spare Power Readiness Strip
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusPill(
                            text = if (radioStatus.isAirplaneModeOn) strings.netOffAirplaneOn else strings.netOffAirplaneOff,
                            accentColor = if (radioStatus.isAirplaneModeOn) QueueAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                            icon = if (radioStatus.isAirplaneModeOn) Icons.Rounded.AirplanemodeActive else Icons.Rounded.AirplanemodeInactive,
                            leadingDot = false
                        )
                        StatusPill(
                            text = if (radioStatus.isBluetoothOn) "BT ON" else "BT OFF",
                            accentColor = if (radioStatus.isBluetoothOn) TelemetryCyan else QueueAmber,
                            icon = if (radioStatus.isBluetoothOn) Icons.Rounded.Bluetooth else Icons.Rounded.BluetoothDisabled,
                            leadingDot = radioStatus.isBluetoothOn
                        )
                        StatusPill(
                            text = if (lanInfo.isHotspotInterface) "Hotspot ${lanInfo.localIp}" else if (lanInfo.isAvailable) "LAN ${lanInfo.localIp}" else "LAN OFF",
                            accentColor = if (lanInfo.isAvailable) SignalEmerald else QueueAmber,
                            icon = Icons.Rounded.Wifi,
                            leadingDot = lanInfo.isAvailable
                        )
                        if (radioStatus.batteryPercent >= 0) {
                            StatusPill(
                                text = "${strings.netOffBatteryLabel} ${radioStatus.batteryPercent}%",
                                accentColor = if (radioStatus.isPowerHealthyForRelay) SignalEmerald else AlertCoral,
                                icon = if (radioStatus.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                                leadingDot = false
                            )
                        }
                        if (radioStatus.isPowerSaveMode) {
                            StatusPill(
                                text = strings.netOffPowerSaver,
                                accentColor = QueueAmber,
                                leadingDot = false
                            )
                        }
                    }

                    Text(
                        text = if (radioStatus.isPowerHealthyForRelay) strings.netOffPowerReadyHint else strings.netOffPowerSaveHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (radioStatus.isPowerHealthyForRelay) SignalEmerald else QueueAmber
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("open_bt_settings_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(strings.netOffOpenBt, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = {
                                runCatching { context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("open_wifi_settings_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(strings.netOffOpenWifi, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = {
                                runCatching { context.startActivity(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)) }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("open_airplane_settings_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(strings.netOffOpenAirplane, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // Offline App-to-App Direct Composer
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp
            ) {
                Column(
                    modifier = Modifier
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = strings.netOffComposerTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    OutlinedTextField(
                        value = targetDraft,
                        onValueChange = { targetDraft = it },
                        placeholder = { Text(strings.targetCallerIdHint, maxLines = 1) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFont),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("netoff_target_input")
                    )
                    OutlinedTextField(
                        value = messageDraft,
                        onValueChange = { messageDraft = it },
                        placeholder = { Text(strings.netOffMessageHint) },
                        minLines = 2,
                        maxLines = 3,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("netoff_message_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                onSendNetOffSignal(SignalType.RING, messageDraft, targetDraft)
                                messageDraft = ""
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SignalEmerald,
                                contentColor = Color(0xFF02261A)
                            ),
                            modifier = Modifier
                                .weight(1.2f)
                                .height(48.dp)
                                .testTag("netoff_send_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(strings.netOffSendPacketBtn, maxLines = 1, style = MaterialTheme.typography.labelLarge)
                        }
                        Button(
                            onClick = {
                                onSendNetOffSignal(SignalType.SOS, messageDraft, targetDraft)
                                messageDraft = ""
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AlertCoral,
                                contentColor = Color(0xFF330608)
                            ),
                            modifier = Modifier
                                .weight(0.9f)
                                .height(48.dp)
                                .testTag("netoff_sos_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Warning, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("SOS", maxLines = 1, style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = {
                                onSendNetOffSignal(SignalType.PING, messageDraft, targetDraft)
                            },
                            modifier = Modifier
                                .weight(0.85f)
                                .height(48.dp)
                                .testTag("netoff_ping_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Sensors, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.sendPingBtn, maxLines = 1, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    if (!lastSignalStatus.isNullOrBlank()) {
                        StatusPill(
                            text = lastSignalStatus,
                            accentColor = SignalEmerald,
                            leadingDot = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (pingAckHistory.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                .padding(10.dp)
                                .testTag("ping_ack_history_card"),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = strings.pingAckTitle,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            pingAckHistory.take(4).forEach { entry ->
                                val (statusText, statusColor) = when (entry.status) {
                                    PingAckStatus.WAITING -> strings.pingAckWaiting to QueueAmber
                                    PingAckStatus.ACKED -> "${strings.pingAckConfirmed} • ${entry.rttMs ?: 1} ms" to SignalEmerald
                                    PingAckStatus.TIMEOUT -> strings.pingAckTimeout to AlertCoral
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${entry.packetId} → ${entry.responderCallerId ?: entry.targetCallerId}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        modifier = Modifier.weight(1f).padding(end = 6.dp)
                                    )
                                    StatusPill(
                                        text = statusText,
                                        accentColor = statusColor,
                                        leadingDot = entry.status == PingAckStatus.WAITING
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Stream header + TX / RX / Relay filter chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${strings.netOffStreamTitle} (${filteredMessages.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        NetOffFilter.ALL to strings.netOffFilterAll,
                        NetOffFilter.TX to strings.netOffFilterTx,
                        NetOffFilter.RX to strings.netOffFilterRx,
                        NetOffFilter.RELAY to strings.netOffFilterRelay
                    ).forEach { (item, label) ->
                        FilterChip(
                            selected = filter == item,
                            onClick = { filter = item },
                            label = { Text(label) },
                            modifier = Modifier.testTag("netoff_filter_${item.name.lowercase()}")
                        )
                    }
                }
            }
        }

        if (filteredMessages.isEmpty()) {
            item {
                Text(
                    text = strings.netOffStreamEmpty,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
        } else {
            items(filteredMessages.take(40), key = { it.id }) { msg ->
                val isRelay = msg.transportMode.startsWith("RELAY_")
                val accent = when {
                    isRelay -> QueueAmber
                    msg.isIncoming -> TelemetryCyan
                    else -> SignalEmerald
                }
                val dirLabel = when {
                    isRelay -> "RELAY H${msg.hopCount}"
                    msg.isIncoming -> "RX"
                    else -> "TX"
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier
                            .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val ackRtt = ackedPacketIds[msg.packetId]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(
                                    text = dirLabel,
                                    accentColor = accent,
                                    leadingDot = false
                                )
                                if (ackRtt != null) {
                                    StatusPill(
                                        text = "ACK ✓ ${ackRtt}ms",
                                        accentColor = SignalEmerald,
                                        leadingDot = false
                                    )
                                }
                            }
                            Text(
                                text = "${msg.packetId} • ${formatTimeShort(msg.timestamp)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = msg.payload,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${msg.senderSignature} → ${msg.targetPeerName} • ${msg.transportMode}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DuplexCounterCard(
    label: String,
    count: Int,
    detail: String,
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(accent.copy(alpha = 0.1f))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        Text(
            text = "$count",
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = JetBrainsMonoFont,
                fontWeight = FontWeight.Bold
            ),
            color = accent
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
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

@Composable
private fun DetectedDeviceRow(
    callerId: String,
    subtitle: String,
    transportTag: String,
    accent: Color,
    rssiLabel: String,
    pingLabel: String? = null,
    onPing: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = callerId,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = JetBrainsMonoFont,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                StatusPill(
                    text = transportTag,
                    accentColor = accent,
                    leadingDot = false
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = rssiLabel,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMonoFont,
                    fontWeight = FontWeight.Bold
                ),
                color = accent
            )
            if (onPing != null && pingLabel != null) {
                OutlinedButton(
                    onClick = onPing,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("ping_peer_$callerId"),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                ) {
                    Text(pingLabel, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
        }
    }
}
