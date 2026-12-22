package com.example.ui.screens

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.BleStatus
import com.example.core.LanNetworkInfo
import com.example.service.BleServiceStats
import com.example.data.MeshMessageEntity
import com.example.data.MessageStatus
import com.example.data.NearbyPeerEntity
import com.example.data.TransportMode
import com.example.ui.UiStrings
import com.example.ui.components.StatusPill
import com.example.ui.components.formatTimeShort
import com.example.ui.components.shareJsonPacket
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.QueueAmber
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.TelemetryCyan
import com.example.core.SignalType
import com.example.ui.components.SignalControlCard
import kotlin.math.pow

@Composable
fun PeersScreen(
    strings: UiStrings,
    bleStatus: BleStatus,
    bleStatusMessage: String?,
    isBleServiceRunning: Boolean,
    bleServiceStats: BleServiceStats,
    peers: List<NearbyPeerEntity>,
    messages: List<MeshMessageEntity>,
    myCallerId: String,
    isLanListening: Boolean,
    lanInfo: LanNetworkInfo,
    relayedCount: Int,
    lastSignalStatus: String?,
    onToggleBleBridge: () -> Unit,
    onRequestPermissions: () -> Unit,
    onSendSignal: (SignalType, String) -> Unit,
    onTestRing: () -> Unit,
    onSendMessage: (payload: String, targetPeer: String, transportMode: String) -> Unit,
    onDeleteMessage: (Long) -> Unit,
    onBuildShareJson: (MeshMessageEntity) -> String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var draftText by remember { mutableStateOf("") }
    var selectedTarget by remember { mutableStateOf("BROADCAST") }
    var selectedTransport by remember { mutableStateOf(TransportMode.AUTO_HYBRID) }

    val isBleActive = isBleServiceRunning ||
        bleStatus == BleStatus.SCANNING ||
        bleStatus == BleStatus.ADVERTISING ||
        bleStatus == BleStatus.ACTIVE_BRIDGE

    val bleColor = when (bleStatus) {
        BleStatus.ACTIVE_BRIDGE, BleStatus.SCANNING, BleStatus.ADVERTISING -> SignalEmerald
        BleStatus.BLUETOOTH_OFF, BleStatus.ERROR -> QueueAmber
        else -> TelemetryCyan
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = strings.peersTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // BLE Proximity Bridge Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier
                        .border(1.dp, bleColor.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(bleColor.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = when (bleStatus) {
                                        BleStatus.ACTIVE_BRIDGE, BleStatus.SCANNING, BleStatus.ADVERTISING -> Icons.Rounded.BluetoothConnected
                                        BleStatus.BLUETOOTH_OFF, BleStatus.UNAVAILABLE -> Icons.Rounded.BluetoothDisabled
                                        else -> Icons.Rounded.Bluetooth
                                    },
                                    contentDescription = null,
                                    tint = bleColor
                                )
                            }
                            Column {
                                Text(
                                    text = strings.cellMatchingTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                StatusPill(
                                    text = bleStatus.name.replace('_', ' '),
                                    accentColor = bleColor,
                                    leadingDot = isBleActive,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }
                    }

                    if (isBleServiceRunning) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPill(
                                text = strings.bleServiceRunning,
                                accentColor = SignalEmerald,
                                icon = Icons.Rounded.Hub,
                                modifier = Modifier.testTag("ble_service_status_pill")
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StatusPill(
                                    text = "${strings.bleScanningLabel}: ${if (bleServiceStats.isScanning) "ON" else "OFF"}",
                                    accentColor = if (bleServiceStats.isScanning) SignalEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                    leadingDot = bleServiceStats.isScanning
                                )
                                StatusPill(
                                    text = "${strings.bleAdvertisingLabel}: ${if (bleServiceStats.isAdvertising) "ON" else "OFF"}",
                                    accentColor = if (bleServiceStats.isAdvertising) TelemetryCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                    leadingDot = bleServiceStats.isAdvertising
                                )
                                if (bleServiceStats.discoveredPeerCount > 0) {
                                    StatusPill(
                                        text = "${strings.bleSameAppCountLabel}: ${bleServiceStats.sameAppPeerCount} • ${strings.bleSameTowerCountLabel}: ${bleServiceStats.sameTowerPeerCount}",
                                        accentColor = TelemetryCyan,
                                        leadingDot = false
                                    )
                                }
                            }
                        }
                    }

                    if (!bleStatusMessage.isNullOrBlank()) {
                        Text(
                            text = bleStatusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = QueueAmber
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        when (bleStatus) {
                            BleStatus.PERMISSION_REQUIRED -> {
                                Button(
                                    onClick = onRequestPermissions,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("ble_permission_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(strings.grantPermissions)
                                }
                            }
                            BleStatus.BLUETOOTH_OFF -> {
                                Button(
                                    onClick = {
                                        try {
                                            context.startActivity(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                                        } catch (_: Exception) {
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("ble_enable_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(strings.bleEnableBt)
                                }
                            }
                            else -> {
                                Button(
                                    onClick = onToggleBleBridge,
                                    enabled = bleStatus != BleStatus.UNAVAILABLE,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("ble_bridge_toggle_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isBleActive) Icons.Rounded.BluetoothDisabled else Icons.Rounded.Hub,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isBleActive) strings.bleBridgeStop else strings.bleBridgeStart)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Any-Network Ring & Signal Card
        item {
            SignalControlCard(
                strings = strings,
                myCallerId = myCallerId,
                isLanListening = isLanListening,
                lastSignalStatus = lastSignalStatus,
                onSendSignal = onSendSignal,
                onTestRing = onTestRing,
                lanInfo = lanInfo,
                relayedCount = relayedCount
            )
        }

        // Nearby Peers List
        if (peers.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Devices,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = strings.noPeersTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = strings.noPeersDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(peers, key = { it.address }) { peer ->
                PeerCard(
                    peer = peer,
                    isSelected = selectedTarget == peer.displayName,
                    strings = strings,
                    onClick = {
                        selectedTarget = if (selectedTarget == peer.displayName) "BROADCAST" else peer.displayName
                    }
                )
            }
        }

        // Store & Forward Composer
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = strings.composerTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Text(
                        text = "${strings.targetLabel}: ${if (selectedTarget == "BROADCAST") strings.broadcastAll else selectedTarget}",
                        style = MaterialTheme.typography.labelMedium,
                        color = TelemetryCyan
                    )

                    // Transport Mode Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val options = listOf(
                            TransportMode.AUTO_HYBRID to strings.transportAuto,
                            TransportMode.BLE_P2P to strings.transportBle,
                            TransportMode.CELL_MATCH to strings.transportCell,
                            TransportMode.CLOUD_SYNC to strings.transportCloud
                        )
                        options.forEach { (mode, label) ->
                            FilterChip(
                                selected = selectedTransport == mode,
                                onClick = { selectedTransport = mode },
                                label = { Text(label, style = MaterialTheme.typography.labelLarge) },
                                modifier = Modifier.testTag("transport_chip_${mode.lowercase()}")
                            )
                        }
                    }

                    OutlinedTextField(
                        value = draftText,
                        onValueChange = { draftText = it },
                        placeholder = { Text(strings.messageHint) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mesh_message_input"),
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp)
                    )

                    Button(
                        onClick = {
                            if (draftText.isNotBlank()) {
                                onSendMessage(draftText, selectedTarget, selectedTransport)
                                draftText = ""
                            }
                        },
                        enabled = draftText.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("send_mesh_message_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(strings.sendQueue, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // Messages Queue Header
        item {
            Text(
                text = "${strings.messagesFeedTitle} (${messages.size})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (messages.isEmpty()) {
            item {
                Text(
                    text = strings.noMessagesDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            }
        } else {
            items(messages, key = { it.id }) { msg ->
                MeshMessageCard(
                    message = msg,
                    strings = strings,
                    onShare = {
                        shareJsonPacket(
                            context = context,
                            title = "CellMesh Packet ${msg.packetId}",
                            json = onBuildShareJson(msg)
                        )
                    },
                    onDelete = { onDeleteMessage(msg.id) }
                )
            }
        }
    }
}

@Composable
private fun PeerCard(
    peer: NearbyPeerEntity,
    isSelected: Boolean,
    strings: UiStrings,
    onClick: () -> Unit
) {
    val approxMeters = 10.0.pow((-59 - peer.rssi) / 22.0).coerceIn(0.5, 95.0)
    val accent = when {
        peer.isSameTower -> SignalEmerald
        peer.isSameApp -> TelemetryCyan
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("peer_card_${peer.address}"),
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) accent.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .border(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) accent else MaterialTheme.colorScheme.outlineVariant,
                    shape = RoundedCornerShape(16.dp)
                )
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = peer.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (peer.isSameTower) {
                        StatusPill(
                            text = strings.sameTowerBadge,
                            accentColor = SignalEmerald,
                            icon = Icons.Rounded.CellTower,
                            leadingDot = false
                        )
                    }
                    if (peer.isSameApp) {
                        StatusPill(
                            text = strings.sameAppBadge,
                            accentColor = TelemetryCyan,
                            leadingDot = false
                        )
                    }
                    if (peer.isSandbox) {
                        StatusPill(
                            text = strings.sandboxBadge,
                            accentColor = QueueAmber,
                            leadingDot = false
                        )
                    }
                }
                Text(
                    text = "Tower: ${peer.matchedTowerKey} • ${peer.address}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${peer.rssi} dBm",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFont,
                        fontWeight = FontWeight.Bold
                    ),
                    color = accent
                )
                Text(
                    text = "~${"%.1f".format(approxMeters)}m",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MeshMessageCard(
    message: MeshMessageEntity,
    strings: UiStrings,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val statusColor = when (message.status) {
        MessageStatus.SYNCED_CLOUD -> SignalEmerald
        MessageStatus.RELAYED_BLE -> TelemetryCyan
        else -> QueueAmber
    }
    val statusIcon = when (message.status) {
        MessageStatus.SYNCED_CLOUD -> Icons.Rounded.CloudDone
        MessageStatus.RELAYED_BLE -> Icons.Rounded.BluetoothConnected
        else -> Icons.Rounded.Schedule
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    text = message.status.replace('_', ' '),
                    accentColor = statusColor,
                    icon = statusIcon,
                    leadingDot = false
                )
                Text(
                    text = "${message.packetId} • ${formatTimeShort(message.timestamp)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = message.payload,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "→ ${message.targetPeerName}  |  ${message.transportMode}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Row {
                    IconButton(
                        onClick = onShare,
                        modifier = Modifier.testTag("share_message_${message.packetId}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = strings.sharePacket,
                            tint = TelemetryCyan,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_message_${message.packetId}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = strings.delete,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}
