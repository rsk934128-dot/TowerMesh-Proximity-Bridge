package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.ImeiUnlockResult
import com.example.core.NetworkStatus
import com.example.core.SecurityShieldReport
import com.example.core.SimLockCheckStatus
import com.example.core.SimSnapshot
import com.example.data.AppLanguage
import com.example.data.RadarSettings
import com.example.data.SyncEventEntity
import com.example.data.ThemeMode
import com.example.ui.UiStrings
import com.example.ui.components.SecurityShieldBanner
import com.example.ui.components.SimLockCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDateTime
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.QueueAmber
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.TelemetryCyan
import com.example.viewmodel.RadarUiState

@Composable
fun SyncScreen(
    strings: UiStrings,
    settings: RadarSettings,
    radarState: RadarUiState,
    networkStatus: NetworkStatus,
    pendingTowerCount: Int,
    pendingMessageCount: Int,
    syncEvents: List<SyncEventEntity>,
    onSyncNow: () -> Unit,
    onSetAutoSync: (Boolean) -> Unit,
    onSetAutoRelay: (Boolean) -> Unit,
    onSaveEndpoint: (String) -> Unit,
    onSaveCallerId: (String) -> Unit,
    onSetScanInterval: (Int) -> Unit,
    onSetSandboxMode: (Boolean) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onClearHistory: () -> Unit,
    simSnapshot: SimSnapshot = SimSnapshot(),
    simLockStatus: SimLockCheckStatus = SimLockCheckStatus.DISABLED,
    onLockCurrentSim: () -> Boolean = { false },
    onLockOperator: (String, String) -> Unit = { _, _ -> },
    onDisableSimLock: () -> Unit = {},
    onSaveSimPin: (String) -> Boolean = { false },
    onRemoveSimPin: () -> Unit = {},
    onEnableSingleNodeLock: (String) -> Unit = {},
    onDisableSingleNodeLock: () -> Unit = {},
    onLockImei: (String) -> Boolean = { false },
    onUnlockImei: (String) -> ImeiUnlockResult = { ImeiUnlockResult.Mismatch(0, 5) },
    securityShield: SecurityShieldReport = SecurityShieldReport(),
    onSetScreenPrivacy: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var endpointDraft by remember(settings.syncEndpoint) { mutableStateOf(settings.syncEndpoint) }
    var endpointFeedback by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var callerIdDraft by remember(settings.virtualCallerId) { mutableStateOf(settings.virtualCallerId) }
    var callerIdSaved by remember { mutableStateOf(false) }

    val totalPending = pendingTowerCount + pendingMessageCount
    val modeColor = if (networkStatus.isOnline) SignalEmerald else QueueAmber

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = strings.syncCenterTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // 4-Layer IMEI Security Shield summary + FLAG_SECURE privacy toggle
        item {
            SecurityShieldBanner(
                strings = strings,
                report = securityShield,
                screenPrivacyEnabled = settings.screenPrivacyEnabled,
                onToggleScreenPrivacy = onSetScreenPrivacy
            )
        }

        // Software SIM Lock & Operator Guard Card
        item {
            SimLockCard(
                strings = strings,
                settings = settings,
                simSnapshot = simSnapshot,
                lockStatus = simLockStatus,
                onLockCurrentSim = onLockCurrentSim,
                onLockOperator = onLockOperator,
                onDisableLock = onDisableSimLock,
                onSavePin = onSaveSimPin,
                onRemovePin = onRemoveSimPin,
                onEnableSingleNodeLock = onEnableSingleNodeLock,
                onDisableSingleNodeLock = onDisableSingleNodeLock,
                onLockImei = onLockImei,
                onUnlockImei = onUnlockImei
            )
        }

        // Store-and-Forward Visual Pipeline Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier
                        .border(1.dp, modeColor.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.syncPipelineTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        StatusPill(
                            text = if (networkStatus.isOnline) networkStatus.transport.name else "OFFLINE",
                            accentColor = modeColor,
                            icon = if (networkStatus.isOnline) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                            leadingDot = false
                        )
                    }

                    // 3-Stage Pipeline
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PipelineNode(
                            icon = Icons.Rounded.CellTower,
                            title = strings.stageCapture,
                            value = "${radarState.liveTowers.size}",
                            color = TelemetryCyan,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        PipelineNode(
                            icon = Icons.Rounded.Storage,
                            title = strings.stageQueue,
                            value = "$totalPending",
                            color = if (totalPending > 0) QueueAmber else SignalEmerald,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        PipelineNode(
                            icon = Icons.Rounded.CloudSync,
                            title = strings.stageSync,
                            value = if (networkStatus.isOnline) "READY" else "HOLD",
                            color = modeColor,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Network diagnostics strip
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        DiagnosticRow(strings.deviceSigLabel, settings.deviceSignature)
                        DiagnosticRow(strings.carrierLabel, radarState.operatorName)
                        DiagnosticRow(
                            strings.networkLabel,
                            if (networkStatus.isOnline) "${networkStatus.transport.name} (Validated: ${networkStatus.isValidated})" else "No Internet"
                        )
                    }

                    if (!radarState.lastSyncMessage.isNullOrBlank()) {
                        StatusPill(
                            text = radarState.lastSyncMessage,
                            accentColor = if (radarState.lastSyncSuccess == true) SignalEmerald else AlertCoral,
                            icon = if (radarState.lastSyncSuccess == true) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                            leadingDot = false,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Button(
                        onClick = onSyncNow,
                        enabled = !radarState.isSyncing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sync_now_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (radarState.isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (radarState.isSyncing) strings.syncing else "${strings.syncNow} ($totalPending)",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }

        // Settings Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Auto-Sync toggle
                    SettingsToggleRow(
                        title = strings.autoSyncTitle,
                        description = strings.autoSyncDesc,
                        checked = settings.autoSyncEnabled,
                        onCheckedChange = onSetAutoSync,
                        tag = "auto_sync_switch"
                    )

                    // Auto-Relay (Mesh Bridge) toggle
                    SettingsToggleRow(
                        title = strings.autoRelayTitle,
                        description = strings.autoRelayDesc,
                        checked = settings.autoRelayEnabled,
                        onCheckedChange = onSetAutoRelay,
                        icon = Icons.Rounded.Hub,
                        accent = TelemetryCyan,
                        tag = "auto_relay_switch"
                    )

                    // Sandbox Mode toggle
                    SettingsToggleRow(
                        title = strings.sandboxToggleTitle,
                        description = strings.sandboxToggleDesc,
                        checked = settings.sandboxModeEnabled,
                        onCheckedChange = onSetSandboxMode,
                        icon = Icons.Rounded.Science,
                        accent = QueueAmber,
                        tag = "sandbox_mode_switch"
                    )

                    // Virtual Caller ID Editor
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = strings.callerIdTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = callerIdDraft,
                                onValueChange = {
                                    callerIdDraft = it
                                    callerIdSaved = false
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("caller_id_input"),
                                textStyle = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFont),
                                shape = RoundedCornerShape(12.dp)
                            )
                            Button(
                                onClick = {
                                    onSaveCallerId(callerIdDraft)
                                    callerIdSaved = true
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("save_caller_id_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(strings.saveEndpoint)
                            }
                        }
                        if (callerIdSaved) {
                            Text(
                                text = strings.callerIdSaved,
                                style = MaterialTheme.typography.bodySmall,
                                color = SignalEmerald
                            )
                        }
                    }

                    // Endpoint URL Editor
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = strings.endpointTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = endpointDraft,
                                onValueChange = {
                                    endpointDraft = it
                                    endpointFeedback = null
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("endpoint_url_input"),
                                textStyle = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFont),
                                shape = RoundedCornerShape(12.dp)
                            )
                            Button(
                                onClick = {
                                    val clean = endpointDraft.trim()
                                    if (clean.startsWith("https://") || clean.startsWith("http://")) {
                                        onSaveEndpoint(clean)
                                        endpointFeedback = strings.endpointSaved to true
                                    } else {
                                        endpointFeedback = strings.invalidUrl to false
                                    }
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("save_endpoint_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(strings.saveEndpoint)
                            }
                        }
                        endpointFeedback?.let { (msg, ok) ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (ok) SignalEmerald else AlertCoral
                            )
                        }
                    }

                    // Scan interval selector
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "${strings.intervalTitle}: ${settings.scanIntervalSeconds}s",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(10, 30, 60).forEach { sec ->
                                FilterChip(
                                    selected = settings.scanIntervalSeconds == sec,
                                    onClick = { onSetScanInterval(sec) },
                                    label = { Text("${sec}s") },
                                    modifier = Modifier.testTag("interval_chip_${sec}")
                                )
                            }
                        }
                    }

                    // Language selector
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = strings.languageTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = settings.language == AppLanguage.BN,
                                onClick = { onSetLanguage(AppLanguage.BN) },
                                label = { Text("বাংলা") },
                                modifier = Modifier.testTag("lang_chip_bn")
                            )
                            FilterChip(
                                selected = settings.language == AppLanguage.EN,
                                onClick = { onSetLanguage(AppLanguage.EN) },
                                label = { Text("English") },
                                modifier = Modifier.testTag("lang_chip_en")
                            )
                        }
                    }

                    // Theme selector
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = strings.themeTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = settings.themeMode == ThemeMode.DARK,
                                onClick = { onSetThemeMode(ThemeMode.DARK) },
                                label = { Text(strings.themeDark) },
                                modifier = Modifier.testTag("theme_chip_dark")
                            )
                            FilterChip(
                                selected = settings.themeMode == ThemeMode.LIGHT,
                                onClick = { onSetThemeMode(ThemeMode.LIGHT) },
                                label = { Text(strings.themeLight) },
                                modifier = Modifier.testTag("theme_chip_light")
                            )
                            FilterChip(
                                selected = settings.themeMode == ThemeMode.SYSTEM,
                                onClick = { onSetThemeMode(ThemeMode.SYSTEM) },
                                label = { Text(strings.themeSystem) },
                                modifier = Modifier.testTag("theme_chip_system")
                            )
                        }
                    }
                }
            }
        }

        // Sync Audit History
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.historyTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (syncEvents.isNotEmpty()) {
                    TextButton(
                        onClick = onClearHistory,
                        modifier = Modifier.testTag("clear_sync_history_button")
                    ) {
                        Text(strings.clearHistory)
                    }
                }
            }
        }

        if (syncEvents.isEmpty()) {
            item {
                Text(
                    text = strings.noHistoryDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
        } else {
            items(syncEvents, key = { it.id }) { event ->
                val accent = if (event.isSuccess) SignalEmerald else AlertCoral
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = event.summary,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = event.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = formatDateTime(event.timestamp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PipelineNode(
    icon: ImageVector,
    title: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(color.copy(alpha = 0.1f))
            .border(1.dp, color.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = JetBrainsMonoFont,
                fontWeight = FontWeight.Bold
            ),
            color = color
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFont),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
    icon: ImageVector? = null,
    accent: Color = SignalEmerald
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}
