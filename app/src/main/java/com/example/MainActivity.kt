package com.example

import android.Manifest
import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.WifiTethering
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.SignalType
import com.example.data.AppLanguage
import com.example.ui.components.IncomingSignalDialog
import com.example.ui.components.SimLockOverlayDialog
import com.example.ui.screens.LogsScreen
import com.example.ui.screens.NetOffScreen
import com.example.ui.screens.PeersScreen
import com.example.ui.screens.RadarScreen
import com.example.ui.screens.SyncScreen
import com.example.ui.stringsFor
import com.example.ui.theme.CellMeshTheme
import com.example.viewmodel.CellMeshViewModel

enum class CellMeshTab(
    val route: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    RADAR("radar", Icons.Rounded.Radar, Icons.Outlined.Radar),
    PEERS("peers", Icons.Rounded.Hub, Icons.Outlined.Hub),
    NET_OFF("net_off", Icons.Rounded.WifiTethering, Icons.Outlined.WifiTethering),
    LOGS("logs", Icons.Rounded.Storage, Icons.Outlined.Storage),
    SYNC("sync", Icons.Rounded.CloudSync, Icons.Outlined.CloudSync)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CellMeshApp()
        }
    }
}

@Composable
fun CellMeshApp(vm: CellMeshViewModel = viewModel()) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val radarState by vm.radarState.collectAsStateWithLifecycle()
    val networkStatus by vm.networkStatus.collectAsStateWithLifecycle()
    val bleStatus by vm.bleStatus.collectAsStateWithLifecycle()
    val bleStatusMessage by vm.bleStatusMessage.collectAsStateWithLifecycle()
    val isBleServiceRunning by vm.isBleServiceRunning.collectAsStateWithLifecycle()
    val bleServiceStats by vm.bleServiceStats.collectAsStateWithLifecycle()
    val isServiceRunning by vm.isServiceRunning.collectAsStateWithLifecycle()
    val towerLogs by vm.towerLogs.collectAsStateWithLifecycle()
    val pendingTowerCount by vm.pendingTowerCount.collectAsStateWithLifecycle()
    val meshMessages by vm.meshMessages.collectAsStateWithLifecycle()
    val pendingMessageCount by vm.pendingMessageCount.collectAsStateWithLifecycle()
    val nearbyPeers by vm.nearbyPeers.collectAsStateWithLifecycle()
    val syncEvents by vm.syncEvents.collectAsStateWithLifecycle()
    val activeIncomingAlert by vm.activeIncomingAlert.collectAsStateWithLifecycle()
    val isLanListening by vm.isLanListening.collectAsStateWithLifecycle()
    val lanInfo by vm.lanInfo.collectAsStateWithLifecycle()
    val relayedCount by vm.relayedCount.collectAsStateWithLifecycle()
    val emergencyServiceState by vm.emergencyServiceState.collectAsStateWithLifecycle()
    val gnssSnapshot by vm.gnssSnapshot.collectAsStateWithLifecycle()
    val lanPeers by vm.lanPeers.collectAsStateWithLifecycle()
    val deviceRadioStatus by vm.deviceRadioStatus.collectAsStateWithLifecycle()
    val lastSignalStatus by vm.lastSignalStatus.collectAsStateWithLifecycle()
    val pingAckHistory by vm.pingAckHistory.collectAsStateWithLifecycle()
    val ackedPacketIds by vm.ackedPacketIds.collectAsStateWithLifecycle()
    val simSnapshot by vm.simSnapshot.collectAsStateWithLifecycle()
    val simLockStatus by vm.simLockStatus.collectAsStateWithLifecycle()
    val isAppLockedBySimGuard by vm.isAppLockedBySimGuard.collectAsStateWithLifecycle()
    val securityShield by vm.securityShield.collectAsStateWithLifecycle()
    val simBridgeState by vm.simBridgeState.collectAsStateWithLifecycle()

    val hostActivity = LocalContext.current as? Activity
    val shouldProtectScreen = settings.screenPrivacyEnabled || isAppLockedBySimGuard
    DisposableEffect(hostActivity, shouldProtectScreen) {
        val window = hostActivity?.window
        if (shouldProtectScreen) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            if (!settings.screenPrivacyEnabled) {
                window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    val strings = stringsFor(settings.language)
    var currentTab by rememberSaveable { mutableStateOf(CellMeshTab.RADAR) }

    val requiredPermissions = buildList {
        add(Manifest.permission.ACCESS_FINE_LOCATION)
        add(Manifest.permission.ACCESS_COARSE_LOCATION)
        add(Manifest.permission.READ_PHONE_STATE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(Manifest.permission.BLUETOOTH_SCAN)
            add(Manifest.permission.BLUETOOTH_CONNECT)
            add(Manifest.permission.BLUETOOTH_ADVERTISE)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }.toTypedArray()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        vm.refreshPermissionsAndScan(logToDb = true)
    }

    if (currentTab != CellMeshTab.RADAR) {
        BackHandler { currentTab = CellMeshTab.RADAR }
    }

    val pendingTotal = pendingTowerCount + pendingMessageCount

    CellMeshTheme(themeMode = settings.themeMode) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpanded = maxWidth >= 600.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (!isExpanded) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            CellMeshTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                val label = when (tab) {
                                    CellMeshTab.RADAR -> strings.navRadar
                                    CellMeshTab.PEERS -> strings.navPeers
                                    CellMeshTab.NET_OFF -> strings.navNetOff
                                    CellMeshTab.LOGS -> strings.navLogs
                                    CellMeshTab.SYNC -> strings.navSync
                                }
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    modifier = Modifier.testTag("nav_${tab.route}"),
                                    icon = {
                                        TabIconWithBadge(
                                            tab = tab,
                                            selected = selected,
                                            label = label,
                                            pendingCount = pendingTotal
                                        )
                                    },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isExpanded) {
                        NavigationRail(
                            modifier = Modifier.fillMaxHeight(),
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            CellMeshTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                val label = when (tab) {
                                    CellMeshTab.RADAR -> strings.navRadar
                                    CellMeshTab.PEERS -> strings.navPeers
                                    CellMeshTab.NET_OFF -> strings.navNetOff
                                    CellMeshTab.LOGS -> strings.navLogs
                                    CellMeshTab.SYNC -> strings.navSync
                                }
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    modifier = Modifier.testTag("nav_rail_${tab.route}"),
                                    icon = {
                                        TabIconWithBadge(
                                            tab = tab,
                                            selected = selected,
                                            label = label,
                                            pendingCount = pendingTotal
                                        )
                                    },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        val contentModifier = Modifier
                            .fillMaxHeight()
                            .widthIn(max = 760.dp)

                        when (currentTab) {
                            CellMeshTab.RADAR -> RadarScreen(
                                strings = strings,
                                settings = settings,
                                radarState = radarState,
                                networkStatus = networkStatus,
                                peers = nearbyPeers,
                                pendingTowerCount = pendingTowerCount,
                                pendingMessageCount = pendingMessageCount,
                                isServiceRunning = isServiceRunning,
                                isLanListening = isLanListening,
                                lanInfo = lanInfo,
                                relayedCount = relayedCount,
                                gnssSnapshot = gnssSnapshot,
                                lastSignalStatus = lastSignalStatus,
                                onScanNow = { vm.performCellScan(logToDb = true) },
                                onToggleService = { vm.toggleForegroundService() },
                                onToggleGnss = { vm.toggleGnssMonitor() },
                                onRequestPermissions = { permissionLauncher.launch(requiredPermissions) },
                                onToggleSandbox = { vm.setSandboxMode(it) },
                                onToggleLanguage = {
                                    val next = if (settings.language == AppLanguage.BN) AppLanguage.EN else AppLanguage.BN
                                    vm.setLanguage(next)
                                },
                                onSendSignal = { type, target -> vm.sendRingSignal(type, targetCallerId = target) },
                                onTestRing = { vm.triggerTestIncomingRing(SignalType.RING) },
                                modifier = contentModifier
                            )

                            CellMeshTab.PEERS -> PeersScreen(
                                strings = strings,
                                bleStatus = bleStatus,
                                bleStatusMessage = bleStatusMessage,
                                isBleServiceRunning = isBleServiceRunning,
                                bleServiceStats = bleServiceStats,
                                peers = nearbyPeers,
                                messages = meshMessages,
                                myCallerId = settings.virtualCallerId,
                                isLanListening = isLanListening,
                                lanInfo = lanInfo,
                                relayedCount = relayedCount,
                                lastSignalStatus = lastSignalStatus,
                                onToggleBleBridge = { vm.toggleBleBridge() },
                                onRequestPermissions = { permissionLauncher.launch(requiredPermissions) },
                                onSendSignal = { type, target -> vm.sendRingSignal(type, targetCallerId = target) },
                                onTestRing = { vm.triggerTestIncomingRing(SignalType.RING) },
                                onSendMessage = { text, target, mode ->
                                    vm.sendMeshMessage(text, target, mode)
                                },
                                onDeleteMessage = { vm.deleteMessage(it) },
                                onBuildShareJson = { vm.buildSingleMessageJson(it) },
                                modifier = contentModifier
                            )

                            CellMeshTab.NET_OFF -> NetOffScreen(
                                strings = strings,
                                settings = settings,
                                radioStatus = deviceRadioStatus,
                                lanInfo = lanInfo,
                                isLanListening = isLanListening,
                                isBleServiceRunning = isBleServiceRunning,
                                bleServiceStats = bleServiceStats,
                                relayedCount = relayedCount,
                                emergencyServiceState = emergencyServiceState,
                                lanPeers = lanPeers,
                                nearbyPeers = nearbyPeers,
                                messages = meshMessages,
                                pingAckHistory = pingAckHistory,
                                ackedPacketIds = ackedPacketIds,
                                lastSignalStatus = lastSignalStatus,
                                onToggleAlwaysActive = { vm.toggleNetOffAlwaysActive(it) },
                                onRefreshStatus = { vm.refreshRadioStatus() },
                                onScanDevices = { vm.scanEmergencyMeshDevices() },
                                onBroadcastEmergencySos = { vm.broadcastEmergencySos() },
                                onSendNetOffSignal = { type, note, target ->
                                    vm.sendRingSignal(signalType = type, note = note, targetCallerId = target)
                                },
                                onToggleRadioTest = { vm.setSandboxMode(it) },
                                onRotateVirtualTestId = { vm.rotateVirtualTestNodeId() },
                                securityShield = securityShield,
                                simSnapshot = simSnapshot,
                                simBridgeState = simBridgeState,
                                onToggleSimBridgeFailover = { vm.setSimBridgeAutoFailover(it) },
                                onToggleEcoMode = { vm.setEcoRadioMode(it) },
                                onPairPeer = { vm.savePairedPeer(it) },
                                onUnlinkPeer = { vm.clearPairedPeer() },
                                onToggleRemoteLockConsent = { vm.setRemoteLockConsent(it) },
                                onSendRemoteLock = { vm.sendRemoteLockCommand(it) },
                                onLocalOverrideUnlock = { vm.localOverridePeerChangeLock() },
                                modifier = contentModifier
                            )

                            CellMeshTab.LOGS -> LogsScreen(
                                strings = strings,
                                logs = towerLogs,
                                onDeleteLog = { vm.deleteTowerLog(it) },
                                onClearSynced = { vm.clearSyncedLogs() },
                                onExportAllJson = { vm.buildExportJson() },
                                modifier = contentModifier
                            )

                            CellMeshTab.SYNC -> SyncScreen(
                                strings = strings,
                                settings = settings,
                                radarState = radarState,
                                networkStatus = networkStatus,
                                pendingTowerCount = pendingTowerCount,
                                pendingMessageCount = pendingMessageCount,
                                syncEvents = syncEvents,
                                onSyncNow = { vm.triggerHybridSync(isAuto = false) },
                                onSetAutoSync = { vm.setAutoSync(it) },
                                onSetAutoRelay = { vm.setAutoRelay(it) },
                                onSaveEndpoint = { vm.setEndpoint(it) },
                                onSaveCallerId = { vm.setVirtualCallerId(it) },
                                onSetScanInterval = { vm.setScanInterval(it) },
                                onSetSandboxMode = { vm.setSandboxMode(it) },
                                onSetLanguage = { vm.setLanguage(it) },
                                onSetThemeMode = { vm.setThemeMode(it) },
                                onClearHistory = { vm.clearSyncHistory() },
                                simSnapshot = simSnapshot,
                                simLockStatus = simLockStatus,
                                onLockCurrentSim = { vm.lockToCurrentSim() },
                                onLockOperator = { code, label -> vm.lockToOperator(code, label) },
                                onDisableSimLock = { vm.disableSimLock() },
                                onSaveSimPin = { vm.setSimGuardPin(it) },
                                onRemoveSimPin = { vm.removeSimGuardPin() },
                                onEnableSingleNodeLock = { vm.enableSingleNodeLock(it) },
                                onDisableSingleNodeLock = { vm.disableSingleNodeLock() },
                                onLockImei = { vm.lockWithImei(it) },
                                onUnlockImei = { vm.verifyAndUnlockImei(it) },
                                securityShield = securityShield,
                                onSetScreenPrivacy = { vm.setScreenPrivacy(it) },
                                modifier = contentModifier
                            )
                        }
                    }
                }
            }
        }

        // Full-screen pulsing incoming ring / SOS / ping overlay
        activeIncomingAlert?.let { alert ->
            IncomingSignalDialog(
                alert = alert,
                strings = strings,
                onSilence = { vm.silenceIncomingAlert() },
                onReplyAck = { vm.replyAckToAlert(alert) }
            )
        }

        // PIN-gated SIM Guard unlock overlay when a locked SIM/operator is missing or swapped
        if (isAppLockedBySimGuard) {
            SimLockOverlayDialog(
                strings = strings,
                lockStatus = simLockStatus,
                lockedLabel = settings.lockedOperatorLabel.ifBlank { settings.lockedOperatorMccMnc },
                onUnlock = { pin -> vm.unlockSimGuardWithPin(pin) }
            )
        }
    }
}

@Composable
private fun TabIconWithBadge(
    tab: CellMeshTab,
    selected: Boolean,
    label: String,
    pendingCount: Int
) {
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    if (tab == CellMeshTab.SYNC && pendingCount > 0) {
        BadgedBox(
            badge = {
                Badge {
                    Text(if (pendingCount > 99) "99+" else "$pendingCount")
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = label)
    }
}
