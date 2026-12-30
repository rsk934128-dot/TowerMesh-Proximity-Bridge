package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.SimCardAlert
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.LanNetworkInfo
import com.example.core.NetworkStatus
import com.example.core.NetworkTransport
import com.example.data.AppLanguage
import com.example.data.CellTowerLogEntity
import com.example.data.NearbyPeerEntity
import com.example.data.RadarSettings
import com.example.ui.UiStrings
import com.example.ui.components.MetricStatCard
import com.example.ui.components.RadarCanvas
import com.example.core.CellTowerLookup
import com.example.core.GnssSnapshot
import com.example.core.SignalQuality
import com.example.core.SignalType
import com.example.ui.components.GnssSatelliteCard
import com.example.ui.components.SignalBars
import com.example.ui.components.SignalControlCard
import com.example.ui.components.formatDateTime
import com.example.ui.components.StatusPill
import com.example.ui.components.formatTimeShort
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.QueueAmber
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.TelemetryCyan
import com.example.viewmodel.RadarUiState

@Composable
fun RadarScreen(
    strings: UiStrings,
    settings: RadarSettings,
    radarState: RadarUiState,
    networkStatus: NetworkStatus,
    peers: List<NearbyPeerEntity>,
    pendingTowerCount: Int,
    pendingMessageCount: Int,
    isServiceRunning: Boolean,
    isLanListening: Boolean,
    lanInfo: LanNetworkInfo,
    relayedCount: Int,
    gnssSnapshot: GnssSnapshot,
    lastSignalStatus: String?,
    onScanNow: () -> Unit,
    onToggleService: () -> Unit,
    onToggleGnss: () -> Unit,
    onRequestPermissions: () -> Unit,
    onToggleSandbox: (Boolean) -> Unit,
    onToggleLanguage: () -> Unit,
    onSendSignal: (SignalType, String) -> Unit,
    onTestRing: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isOnline = networkStatus.isOnline
    val modeAccent = if (isOnline) SignalEmerald else QueueAmber

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Brand Header + Language Switch
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CellMesh",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = strings.appSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = onToggleLanguage,
                    modifier = Modifier.testTag("language_toggle_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Translate,
                        contentDescription = "Switch Language",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (settings.language == AppLanguage.BN) "EN" else "বাং",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        // Live Connectivity + SIM Status Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    text = if (isOnline) strings.onlineAutoSync else strings.offlineStoreForward,
                    accentColor = modeAccent,
                    icon = if (isOnline) {
                        if (networkStatus.transport == NetworkTransport.WIFI) Icons.Rounded.Wifi
                        else Icons.Rounded.CloudDone
                    } else Icons.Rounded.CloudOff,
                    modifier = Modifier.weight(1f)
                )
                StatusPill(
                    text = if (radarState.hasSim) strings.simReady else strings.noSim,
                    accentColor = if (radarState.hasSim) TelemetryCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                    icon = if (radarState.hasSim) Icons.Rounded.SimCard else Icons.Rounded.SimCardAlert,
                    leadingDot = false
                )
            }
        }

        // Sandbox Banner
        item {
            AnimatedVisibility(visible = settings.sandboxModeEnabled) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = QueueAmber.copy(alpha = 0.14f)
                ) {
                    Row(
                        modifier = Modifier
                            .border(1.dp, QueueAmber.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Science,
                            contentDescription = null,
                            tint = QueueAmber,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = strings.sandboxBanner,
                            style = MaterialTheme.typography.bodySmall,
                            color = QueueAmber,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Interactive Radar Scope Hero Card with atmospheric backdrop
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp))
                        .clip(RoundedCornerShape(24.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_radar_banner_1797939859827),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .matchParentSize()
                            .alpha(0.16f)
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = settings.deviceSignature,
                                style = MaterialTheme.typography.labelMedium,
                                color = TelemetryCyan
                            )
                            Text(
                                text = radarState.lastScanAt?.let { formatTimeShort(it) } ?: "--:--:--",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(Modifier.height(6.dp))

                        RadarCanvas(
                            towers = radarState.liveTowers,
                            peers = peers,
                            isOnline = isOnline,
                            isActiveSweep = radarState.isScanning || isServiceRunning,
                            modifier = Modifier
                                .fillMaxWidth(0.76f)
                                .padding(vertical = 4.dp)
                        )

                        Spacer(Modifier.height(10.dp))

                        // Legend row
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LegendDot(color = SignalEmerald, label = "Registered")
                            LegendDot(color = TelemetryCyan, label = "Same Tower")
                            LegendDot(color = QueueAmber, label = "Neighbor")
                        }

                        Spacer(Modifier.height(14.dp))

                        // Primary action buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onScanNow,
                                enabled = !radarState.isScanning,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("scan_now_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                if (radarState.isScanning) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (radarState.isScanning) strings.scanning else strings.scanNow,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }

                            FilledTonalButton(
                                onClick = onToggleService,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("toggle_service_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = if (isServiceRunning)
                                        QueueAmber.copy(alpha = 0.22f)
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (isServiceRunning) QueueAmber
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            ) {
                                Icon(
                                    imageVector = if (isServiceRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (isServiceRunning) strings.stopBgRadar else strings.startBgRadar,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1
                                )
                            }
                        }

                        if (isServiceRunning) {
                            Spacer(Modifier.height(8.dp))
                            StatusPill(
                                text = strings.bgRadarRunning,
                                accentColor = SignalEmerald,
                                icon = Icons.Rounded.Radar
                            )
                        }
                    }
                }
            }
        }

        // 2x2 Summary Metrics
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricStatCard(
                        label = strings.statTowers,
                        value = radarState.liveTowers.size.toString(),
                        accent = SignalEmerald,
                        icon = Icons.Rounded.CellTower,
                        modifier = Modifier.weight(1f)
                    )
                    MetricStatCard(
                        label = strings.statPeers,
                        value = peers.size.toString(),
                        accent = TelemetryCyan,
                        icon = Icons.Rounded.Hub,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricStatCard(
                        label = strings.statQueuedLogs,
                        value = pendingTowerCount.toString(),
                        accent = QueueAmber,
                        icon = Icons.Rounded.Storage,
                        modifier = Modifier.weight(1f)
                    )
                    MetricStatCard(
                        label = strings.statPendingMsgs,
                        value = pendingMessageCount.toString(),
                        accent = QueueAmber,
                        icon = Icons.Rounded.MarkEmailUnread,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Any-Network Ring & Signal Control Card
        item {
            SignalControlCard(
                strings = strings,
                myCallerId = settings.virtualCallerId,
                isLanListening = isLanListening,
                lastSignalStatus = lastSignalStatus,
                onSendSignal = onSendSignal,
                onTestRing = onTestRing,
                lanInfo = lanInfo,
                relayedCount = relayedCount
            )
        }

        // Offline GPS Location & GNSS Satellite Checker
        item {
            GnssSatelliteCard(
                strings = strings,
                snapshot = gnssSnapshot,
                onToggleGnss = onToggleGnss,
                onRequestPermissions = onRequestPermissions
            )
        }

        // Permission Card if missing
        if (!radarState.hasLocationPermission || !radarState.hasBlePermissions) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = TelemetryCyan.copy(alpha = 0.1f)
                ) {
                    Column(
                        modifier = Modifier
                            .border(1.dp, TelemetryCyan.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Security,
                                contentDescription = null,
                                tint = TelemetryCyan
                            )
                            Text(
                                text = strings.permCardTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = strings.permCardDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onRequestPermissions,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("grant_permissions_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(strings.grantPermissions)
                        }
                    }
                }
            }
        }

        // Active Cell Tower Section Header
        item {
            Text(
                text = strings.activeTowerTitle,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (radarState.liveTowers.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CellTower,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = strings.noTowerTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = strings.noTowerDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!settings.sandboxModeEnabled) {
                            OutlinedButton(
                                onClick = { onToggleSandbox(true) },
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .height(48.dp)
                                    .testTag("enable_sandbox_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Science,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(strings.trySandboxHint)
                            }
                        }
                    }
                }
            }
        } else {
            itemsIndexed(
                items = radarState.liveTowers,
                key = { index, tower -> "$index-${tower.towerKey}-${tower.pci}-${tower.isRegistered}-${tower.isSandbox}" }
            ) { _, tower ->
                LiveTowerCard(tower = tower, strings = strings)
            }
        }
    }
}

@Composable
private fun LegendDot(color: androidx.compose.ui.graphics.Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LiveTowerCard(tower: CellTowerLogEntity, strings: UiStrings) {
    val accent = when {
        tower.isSandbox -> QueueAmber
        tower.isRegistered -> SignalEmerald
        else -> TelemetryCyan
    }
    val resolvedCarrier = CellTowerLookup.displayOperator(tower.mcc, tower.mnc, tower.operatorName)
    val signalQuality = CellTowerLookup.classifySignal(tower.radioType, tower.dbm)
    val qualityLabel = when (signalQuality) {
        SignalQuality.EXCELLENT -> strings.signalExcellent
        SignalQuality.GOOD -> strings.signalGood
        SignalQuality.FAIR -> strings.signalFair
        SignalQuality.WEAK -> strings.signalWeak
    }
    val qualityColor = when (signalQuality) {
        SignalQuality.EXCELLENT -> SignalEmerald
        SignalQuality.GOOD -> TelemetryCyan
        SignalQuality.FAIR -> QueueAmber
        SignalQuality.WEAK -> AlertCoral
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .border(
                    width = 1.dp,
                    color = if (tower.isRegistered) accent.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
                    shape = RoundedCornerShape(18.dp)
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        text = tower.radioType,
                        accentColor = accent,
                        leadingDot = false
                    )
                    StatusPill(
                        text = if (tower.isRegistered) strings.registeredLabel else strings.neighborLabel,
                        accentColor = if (tower.isRegistered) SignalEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                        leadingDot = tower.isRegistered
                    )
                    if (tower.isSandbox) {
                        StatusPill(
                            text = strings.sandboxBadge,
                            accentColor = QueueAmber,
                            leadingDot = false
                        )
                    }
                }
                SignalBars(level = tower.signalLevel, activeColor = accent)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "CELL ID  ${tower.cellId}",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMonoFont,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$resolvedCarrier  •  ${formatDateTime(tower.timestamp)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "${tower.dbm} dBm",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMonoFont,
                            fontWeight = FontWeight.Bold
                        ),
                        color = qualityColor
                    )
                    StatusPill(
                        text = qualityLabel,
                        accentColor = qualityColor,
                        leadingDot = false
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TelemetryField(label = "MCC", value = tower.mcc)
                TelemetryField(label = "MNC", value = tower.mnc)
                TelemetryField(label = "LAC/TAC", value = tower.lacOrTac)
                TelemetryField(label = "PCI", value = tower.pci)
            }
        }
    }
}

@Composable
private fun TelemetryField(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
