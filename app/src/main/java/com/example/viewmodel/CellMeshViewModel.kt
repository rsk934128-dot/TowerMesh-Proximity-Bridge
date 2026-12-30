package com.example.viewmodel

import android.app.Application
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.BleProximityManager
import com.example.core.BleStatus
import com.example.core.CellScanStatus
import com.example.core.CellTowerScanner
import com.example.core.DeviceRadioMonitor
import com.example.core.DeviceRadioStatus
import com.example.core.EmergencyServiceState
import com.example.core.GnssSatelliteMonitor
import com.example.core.GnssSnapshot
import com.example.core.HybridSyncEngine
import com.example.core.ImeiSecurityVault
import com.example.core.ImeiUnlockResult
import com.example.core.IncomingSignalAlert
import com.example.core.SecurityShieldReport
import com.example.core.ShieldIntegrityState
import com.example.core.LanNetworkInfo
import com.example.core.LanPeerBeacon
import com.example.core.LanRouteResult
import com.example.core.LocalLanSignalTransport
import com.example.core.NetworkMonitor
import com.example.core.NetworkStatus
import com.example.core.PairLinkPayload
import com.example.core.PeerAckPacket
import com.example.core.PeerLockAction
import com.example.core.PeerLockCommand
import com.example.core.PingAckResult
import com.example.core.PingAckStatus
import com.example.core.SignalAlertManager
import com.example.core.SignalType
import com.example.core.SimBridgeLayer
import com.example.core.SimBridgeSnapshot
import com.example.core.SimLockCheckStatus
import com.example.core.SimLockManager
import com.example.core.SimSnapshot
import com.example.data.AppLanguage
import com.example.data.CellMeshDatabase
import com.example.data.CellMeshRepository
import com.example.data.CellTowerLogEntity
import com.example.data.MeshMessageEntity
import com.example.data.MessageStatus
import com.example.data.NearbyPeerEntity
import com.example.data.RadarPreferences
import com.example.data.RadarSettings
import com.example.data.SyncEventEntity
import com.example.data.SyncStatus
import com.example.data.ThemeMode
import com.example.data.TransportMode
import com.example.service.BleMeshForegroundService
import com.example.service.BleServiceStats
import com.example.service.RadarForegroundService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

data class RadarUiState(
    val scanStatus: CellScanStatus = CellScanStatus.NO_CELL_INFO,
    val liveTowers: List<CellTowerLogEntity> = emptyList(),
    val hasSim: Boolean = false,
    val operatorName: String = "—",
    val simStateLabel: String = "UNKNOWN",
    val isScanning: Boolean = false,
    val isSyncing: Boolean = false,
    val lastScanAt: Long? = null,
    val lastSyncMessage: String? = null,
    val lastSyncSuccess: Boolean? = null,
    val hasLocationPermission: Boolean = false,
    val hasBlePermissions: Boolean = false
)

class CellMeshViewModel(application: Application) : AndroidViewModel(application) {
    private val context = application.applicationContext
    private val db = CellMeshDatabase.getInstance(context)
    private val repository = CellMeshRepository(db)
    private val prefs = RadarPreferences(context)
    private val cellScanner = CellTowerScanner(context)
    private val networkMonitor = NetworkMonitor(context)
    private val syncEngine = HybridSyncEngine()
    private val signalAlertManager = SignalAlertManager.getInstance(context)
    private val gnssMonitor = GnssSatelliteMonitor(context)

    private val lanTransport = LocalLanSignalTransport(
        onPeerBeacon = { beacon -> handleLanPeerDiscovered(beacon) },
        onAckReceived = { ack -> handleAckReceived(ack) },
        onLockCommandReceived = { cmd -> handleIncomingLockCommand(cmd) },
        onRouteResult = { route ->
            when (route) {
                is LanRouteResult.Deliver -> {
                    handleIncomingSignal(route.alert, hops = route.hops)
                    sendAutoAckForDelivery(route.alert)
                }
                is LanRouteResult.Forward -> handleRelayForward(route)
                LanRouteResult.Ignore -> Unit
            }
        }
    )

    private val bleManager = BleProximityManager(
        context = context,
        onPeersDiscovered = { discovered ->
            viewModelScope.launch {
                repository.upsertPeers(discovered)
            }
        },
        onSignalAlertReceived = { incoming ->
            handleIncomingSignal(incoming)
        }
    )

    val settings: StateFlow<RadarSettings> = prefs.settings
    private val vaultSigningKey: ImeiSecurityVault.SigningKey by lazy {
        ImeiSecurityVault.getOrCreateSigningKey(settings.value.deviceSignature)
    }
    private val _securityShield = MutableStateFlow(SecurityShieldReport())
    val securityShield: StateFlow<SecurityShieldReport> = _securityShield.asStateFlow()
    private val _simBridgeState = MutableStateFlow(SimBridgeSnapshot())
    val simBridgeState: StateFlow<SimBridgeSnapshot> = _simBridgeState.asStateFlow()
    val networkStatus: StateFlow<NetworkStatus> = networkMonitor.status
    val isBleServiceRunning: StateFlow<Boolean> = BleMeshForegroundService.isRunning
    val bleServiceStats: StateFlow<BleServiceStats> = BleMeshForegroundService.stats
    val bleStatus: StateFlow<BleStatus> = combine(
        BleMeshForegroundService.isRunning,
        BleMeshForegroundService.stats,
        bleManager.status
    ) { running, stats, localStatus ->
        if (running) stats.bleStatus else localStatus
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), bleManager.status.value)
    val bleStatusMessage: StateFlow<String?> = combine(
        BleMeshForegroundService.isRunning,
        BleMeshForegroundService.stats,
        bleManager.statusMessage
    ) { running, stats, localMsg ->
        if (running) stats.statusMessage else localMsg
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val isServiceRunning: StateFlow<Boolean> = RadarForegroundService.isRunning
    val activeIncomingAlert: StateFlow<IncomingSignalAlert?> = signalAlertManager.activeAlert
    val isLanListening: StateFlow<Boolean> = lanTransport.isListening
    val lanInfo: StateFlow<LanNetworkInfo> = lanTransport.lanInfo
    val lanPeers: StateFlow<List<LanPeerBeacon>> = lanTransport.detectedPeers

    private val _emergencyServiceState = MutableStateFlow(cellScanner.readEmergencyServiceState())
    val emergencyServiceState: StateFlow<EmergencyServiceState> = _emergencyServiceState.asStateFlow()
    val gnssSnapshot: StateFlow<GnssSnapshot> = gnssMonitor.snapshot

    private val _relayedCount = MutableStateFlow(0)
    val relayedCount: StateFlow<Int> = _relayedCount.asStateFlow()

    private val _deviceRadioStatus = MutableStateFlow(
        DeviceRadioMonitor.read(context, lanTransport.lanInfo.value)
    )
    val deviceRadioStatus: StateFlow<DeviceRadioStatus> = _deviceRadioStatus.asStateFlow()

    private var peerHeartbeatJob: Job? = null

    private val _lastSignalStatus = MutableStateFlow<String?>(null)
    val lastSignalStatus: StateFlow<String?> = _lastSignalStatus.asStateFlow()

    private val _pingAckHistory = MutableStateFlow<List<PingAckResult>>(emptyList())
    val pingAckHistory: StateFlow<List<PingAckResult>> = _pingAckHistory.asStateFlow()

    private val _ackedPacketIds = MutableStateFlow<Map<String, Long>>(emptyMap())
    val ackedPacketIds: StateFlow<Map<String, Long>> = _ackedPacketIds.asStateFlow()

    private val pendingPingSentTimes = java.util.concurrent.ConcurrentHashMap<String, Long>()

    private val _simSnapshot = MutableStateFlow(SimLockManager.readSnapshot(context))
    val simSnapshot: StateFlow<SimSnapshot> = _simSnapshot.asStateFlow()

    private val _simLockStatus = MutableStateFlow(
        SimLockManager.evaluateStatus(_simSnapshot.value, settings.value)
    )
    val simLockStatus: StateFlow<SimLockCheckStatus> = _simLockStatus.asStateFlow()

    private val _isAppLockedBySimGuard = MutableStateFlow(false)
    val isAppLockedBySimGuard: StateFlow<Boolean> = _isAppLockedBySimGuard.asStateFlow()

    private var simGuardManuallyUnlocked = false

    val towerLogs: StateFlow<List<CellTowerLogEntity>> = repository.towerLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pendingTowerCount: StateFlow<Int> = repository.pendingTowerCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val meshMessages: StateFlow<List<MeshMessageEntity>> = repository.meshMessages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pendingMessageCount: StateFlow<Int> = repository.pendingMessageCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val nearbyPeers: StateFlow<List<NearbyPeerEntity>> = repository.nearbyPeers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val syncEvents: StateFlow<List<SyncEventEntity>> = repository.syncEvents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _radarState = MutableStateFlow(RadarUiState())
    val radarState: StateFlow<RadarUiState> = _radarState.asStateFlow()

    private var wasOnline = false

    init {
        networkMonitor.start()
        wasOnline = networkMonitor.status.value.isOnline
        lanTransport.startListening(
            scope = viewModelScope,
            myCallerId = { settings.value.virtualCallerId },
            myActiveTowerKey = { _radarState.value.liveTowers.firstOrNull()?.towerKey ?: "NO-CELL" }
        )
        refreshPermissionsAndScan(logToDb = false)
        refreshRadioStatus()
        startPeerHeartbeatLoop()
        if (settings.value.netOffAlwaysActive && bleManager.hasBlePermissions() && !BleMeshForegroundService.isRunning.value) {
            startBleDiscoveryService()
        }

        viewModelScope.launch {
            networkMonitor.status.collect { current ->
                if (current.isOnline != wasOnline) {
                    val becameOnline = current.isOnline
                    wasOnline = becameOnline
                    repository.logEvent(
                        type = if (becameOnline) "ONLINE" else "OFFLINE",
                        summary = if (becameOnline) "Network Restored (${current.transport.name})" else "Offline Mode Activated",
                        detail = if (becameOnline) "Store-and-Forward auto-sync ready" else "Queueing telemetry locally in Room DB"
                    )
                    if (becameOnline && settings.value.autoSyncEnabled) {
                        triggerHybridSync(isAuto = true)
                    }
                }
                refreshSimBridgeState()
            }
        }
    }

    fun refreshPermissionsAndScan(logToDb: Boolean = true) {
        val hasLoc = cellScanner.hasLocationPermission()
        val hasBle = bleManager.hasBlePermissions()
        bleManager.refreshState()
        gnssMonitor.refreshPermissionState()
        _radarState.update {
            it.copy(
                hasLocationPermission = hasLoc,
                hasBlePermissions = hasBle
            )
        }
        performCellScan(logToDb = logToDb)
    }

    fun toggleGnssMonitor() {
        if (gnssMonitor.snapshot.value.isListening) {
            gnssMonitor.stop()
        } else {
            gnssMonitor.start()
        }
    }

    fun performCellScan(logToDb: Boolean = true) {
        viewModelScope.launch {
            _radarState.update { it.copy(isScanning = true) }
            val result = cellScanner.scan(settings.value.deviceSignature)
            val displayTowers = if (result.towers.isNotEmpty()) {
                result.towers
            } else if (settings.value.sandboxModeEnabled) {
                buildSandboxTowers()
            } else {
                emptyList()
            }

            if (logToDb && displayTowers.isNotEmpty()) {
                repository.insertTowerLogs(displayTowers.take(6))
                val primary = displayTowers.first()
                repository.logEvent(
                    type = "SCAN",
                    summary = if (primary.isSandbox) "Sandbox Cell Snapshot Logged" else "Cell Tower Captured",
                    detail = "${primary.radioType} • MCC ${primary.mcc} MNC ${primary.mnc} • CI ${primary.cellId} (${primary.dbm} dBm)",
                    recordCount = displayTowers.take(6).size
                )
            }

            if (displayTowers.isNotEmpty() && BleMeshForegroundService.isRunning.value) {
                refreshBleBeaconContext(
                    callerId = settings.value.virtualCallerId,
                    towerKey = displayTowers.first().towerKey
                )
            }

            _radarState.update {
                it.copy(
                    scanStatus = if (displayTowers.isNotEmpty() && result.towers.isEmpty()) CellScanStatus.OK else result.status,
                    liveTowers = displayTowers,
                    hasSim = result.hasSim,
                    operatorName = result.operatorName,
                    simStateLabel = result.simStateLabel,
                    isScanning = false,
                    lastScanAt = System.currentTimeMillis(),
                    hasLocationPermission = cellScanner.hasLocationPermission(),
                    hasBlePermissions = bleManager.hasBlePermissions()
                )
            }
            refreshSimLockState()
        }
    }

    fun toggleBleBridge() {
        if (BleMeshForegroundService.isRunning.value) {
            val intent = Intent(context, BleMeshForegroundService::class.java).apply {
                action = BleMeshForegroundService.ACTION_STOP
            }
            context.startService(intent)
        } else {
            startBleDiscoveryService()
        }
        refreshRadioStatus()
    }

    private fun startBleDiscoveryService() {
        val activeTowerKey = _radarState.value.liveTowers.firstOrNull()?.towerKey ?: "NO-CELL"
        val intent = Intent(context, BleMeshForegroundService::class.java).apply {
            action = BleMeshForegroundService.ACTION_START
            putExtra(BleMeshForegroundService.EXTRA_CALLER_ID, settings.value.virtualCallerId)
            putExtra(BleMeshForegroundService.EXTRA_TOWER_KEY, activeTowerKey)
        }
        runCatching { ContextCompat.startForegroundService(context, intent) }
        if (settings.value.sandboxModeEnabled) {
            injectSandboxPeers(activeTowerKey)
        }
    }

    fun refreshRadioStatus() {
        val lan = lanTransport.refreshLanInfo()
        lanTransport.pruneStalePeers()
        _deviceRadioStatus.value = DeviceRadioMonitor.read(context, lan)
        _emergencyServiceState.value = cellScanner.readEmergencyServiceState()
        refreshSimLockState()
        viewModelScope.launch {
            broadcastPeerHelloNow()
        }
    }

    fun refreshSimLockState() {
        val snap = SimLockManager.readSnapshot(context)
        _simSnapshot.value = snap
        val observedTowerMccMnc = _radarState.value.liveTowers.firstOrNull()?.let {
            if (it.mcc != "—" && it.mnc != "—") "${it.mcc}-${it.mnc}" else ""
        }.orEmpty()
        val status = SimLockManager.evaluateStatus(snap, settings.value, observedTowerMccMnc)
        _simLockStatus.value = status
        val integrity = ImeiSecurityVault.verifyIntegrity(settings.value, vaultSigningKey)
        val offlineRestricted = ImeiSecurityVault.isOfflineCarrierRestricted(
            serviceState = _emergencyServiceState.value,
            isAirplaneModeOn = _deviceRadioStatus.value.isAirplaneModeOn,
            simState = snap.simState
        )
        val bypassForOffline = ImeiSecurityVault.shouldBypassSimGuardInOfflineMode(
            simLockStatus = status,
            simState = snap.simState,
            offlineCarrierRestricted = offlineRestricted,
            integrityState = integrity
        )
        val mismatch = status == SimLockCheckStatus.SIM_MISSING ||
            status == SimLockCheckStatus.OPERATOR_MISMATCH
        val pinProtected = settings.value.simPinLockHash.isNotBlank()
        _isAppLockedBySimGuard.value = settings.value.simLockEnabled &&
            mismatch &&
            pinProtected &&
            !simGuardManuallyUnlocked &&
            !bypassForOffline
        refreshSecurityShield()
    }

    fun lockToCurrentSim(): Boolean {
        val snap = SimLockManager.readSnapshot(context)
        _simSnapshot.value = snap
        if (!snap.hasSim) return false
        simGuardManuallyUnlocked = false
        prefs.setSimLock(
            fingerprint = snap.fingerprint,
            mccMnc = snap.mccMnc,
            label = snap.operatorName
        )
        refreshImeiSealIfLocked()
        refreshSimLockState()
        viewModelScope.launch {
            repository.logEvent(
                type = "SIM_LOCK",
                summary = "SIM Lock Enabled (${snap.operatorName})",
                detail = "Fingerprint ${snap.fingerprint} • MCC-MNC ${snap.mccMnc.ifBlank { "—" }}"
            )
        }
        return true
    }

    fun lockToOperator(mccMnc: String, label: String) {
        simGuardManuallyUnlocked = false
        prefs.setSimLock(
            fingerprint = "",
            mccMnc = mccMnc,
            label = label
        )
        refreshImeiSealIfLocked()
        refreshSimLockState()
        viewModelScope.launch {
            repository.logEvent(
                type = "SIM_LOCK",
                summary = "Operator Lock Enabled ($label)",
                detail = "Pinned MCC-MNC $mccMnc"
            )
        }
    }

    fun disableSimLock() {
        if (blockIfPeerChangeLocked("SIM Lock disable")) return
        simGuardManuallyUnlocked = false
        prefs.clearSimLock()
        refreshImeiSealIfLocked()
        refreshSimLockState()
        viewModelScope.launch {
            repository.logEvent(
                type = "SIM_LOCK",
                summary = "SIM / Operator Lock Disabled",
                detail = "App unlocked for any SIM or operator"
            )
        }
    }

    fun setSimGuardPin(pin: String): Boolean {
        if (!SimLockManager.isValidPin(pin)) return false
        val hash = SimLockManager.hashPin(pin, settings.value.deviceSignature)
        prefs.setSimPinHash(hash)
        simGuardManuallyUnlocked = true
        refreshSimLockState()
        return true
    }

    fun removeSimGuardPin() {
        prefs.setSimPinHash("")
        simGuardManuallyUnlocked = false
        refreshSimLockState()
    }

    fun unlockSimGuardWithPin(pin: String): Boolean {
        val ok = SimLockManager.verifyPin(
            inputPin = pin,
            expectedHash = settings.value.simPinLockHash,
            salt = settings.value.deviceSignature
        )
        if (ok) {
            simGuardManuallyUnlocked = true
            _isAppLockedBySimGuard.value = false
        }
        return ok
    }

    fun enableSingleNodeLock(peerCallerId: String) {
        val nodeId = settings.value.effectiveNodeId
        prefs.setSingleNodeLock(nodeId = nodeId, peerCallerId = peerCallerId)
        refreshSecurityShield()
        val cleanPeer = peerCallerId.trim().uppercase()
        viewModelScope.launch {
            repository.logEvent(
                type = "SIM_LOCK",
                summary = "Single Node Lock Enabled",
                detail = if (cleanPeer.isNotBlank()) {
                    "Locked to $nodeId • 1-to-1 peer $cleanPeer"
                } else {
                    "Locked to single Node ID $nodeId"
                }
            )
        }
    }

    fun disableSingleNodeLock() {
        if (blockIfPeerChangeLocked("Single Node Lock disable")) return
        prefs.clearSingleNodeLock()
        refreshSecurityShield()
        viewModelScope.launch {
            repository.logEvent(
                type = "SIM_LOCK",
                summary = "Single Node Lock Disabled",
                detail = "Accepting RING/PING from any nearby peer"
            )
        }
    }

    private fun computeShieldReport(current: RadarSettings, nowMs: Long = System.currentTimeMillis()): SecurityShieldReport {
        val integrity = ImeiSecurityVault.verifyIntegrity(current, vaultSigningKey)
        val bindingToken = ImeiSecurityVault.computeDeviceBindingToken(current, vaultSigningKey)
        val offlineRestricted = ImeiSecurityVault.isOfflineCarrierRestricted(
            serviceState = _emergencyServiceState.value,
            isAirplaneModeOn = _deviceRadioStatus.value.isAirplaneModeOn,
            simState = _simSnapshot.value.simState
        )
        return ImeiSecurityVault.evaluateShield(
            settings = current,
            integrityState = integrity,
            nowMs = nowMs,
            deviceBindingToken = bindingToken,
            offlineContinuityActive = offlineRestricted
        )
    }

    private fun refreshSecurityShield() {
        _securityShield.value = computeShieldReport(settings.value)
        refreshSimBridgeState()
    }

    private fun refreshSimBridgeState() {
        val current = settings.value
        val lan = lanTransport.lanInfo.value
        val bleReady = _deviceRadioStatus.value.isBluetoothOn || BleMeshForegroundService.isRunning.value
        val (usedMb, maxMb) = SimBridgeLayer.readAppRamUsageMb()
        val snapshot = SimBridgeLayer.evaluate(
            simSnapshot = _simSnapshot.value,
            serviceState = _emergencyServiceState.value,
            internetOnline = networkMonitor.status.value.isOnline,
            lanInfo = lan,
            isBleReady = bleReady,
            bindingToken = _securityShield.value.deviceBindingToken,
            autoFailoverEnabled = current.simBridgeAutoFailover,
            ecoRadioModeEnabled = current.ecoRadioModeEnabled,
            netOffAlwaysActive = current.netOffAlwaysActive,
            appRamUsedMb = usedMb,
            appRamMaxMb = maxMb
        )
        _simBridgeState.value = snapshot
    }

    fun setEcoRadioMode(enabled: Boolean) {
        prefs.setEcoRadioMode(enabled)
        if (enabled) {
            // Trim cached ping history and stale peers to reduce heap pressure
            _pingAckHistory.update { it.take(6) }
            lanTransport.pruneStalePeers()
        }
        // Restart heartbeat loop so the updated Eco/Normal interval takes effect immediately
        peerHeartbeatJob?.cancel()
        peerHeartbeatJob = null
        startPeerHeartbeatLoop()
        refreshSimBridgeState()
        viewModelScope.launch {
            repository.logEvent(
                type = "SCAN",
                summary = if (enabled) "Eco Radio & Low-RAM Mode Enabled" else "Eco Radio Mode Disabled",
                detail = "Heartbeat interval: ${_simBridgeState.value.heartbeatSeconds}s"
            )
        }
    }

    fun setSimBridgeAutoFailover(enabled: Boolean) {
        if (!enabled && blockIfPeerChangeLocked("Auto-Failover Bridge pause")) return
        prefs.setSimBridgeAutoFailover(enabled)
        refreshSimBridgeState()
        if (enabled && !_simBridgeState.value.simLayerReady) {
            lanTransport.startListening(
                scope = viewModelScope,
                myCallerId = { settings.value.virtualCallerId },
                myActiveTowerKey = { _radarState.value.liveTowers.firstOrNull()?.towerKey ?: "NO-CELL" }
            )
        }
        viewModelScope.launch {
            repository.logEvent(
                type = "BLE_SERVICE_START",
                summary = if (enabled) "SIM-Parallel Bridge Failover Enabled" else "SIM-Parallel Bridge Failover Paused",
                detail = "Route: ${_simBridgeState.value.routeMode.name}"
            )
        }
    }

    private fun blockIfPeerChangeLocked(actionLabel: String): Boolean {
        if (!settings.value.isChangeLockedByPeer) return false
        val peer = settings.value.pairedPeerCallerId.ifBlank { "paired peer" }
        _lastSignalStatus.value = "Locked by $peer — blocked: $actionLabel"
        viewModelScope.launch {
            repository.logEvent(
                type = "SIM_LOCK",
                summary = "Blocked by Paired Device Lock",
                detail = "Action '$actionLabel' blocked while locked by $peer"
            )
        }
        return true
    }

    fun savePairedPeer(peer: PairLinkPayload) {
        if (blockIfPeerChangeLocked("Change paired device")) return
        prefs.savePairedPeer(
            callerId = peer.callerId,
            nodeId = peer.nodeId,
            bindToken = peer.bindToken
        )
        _lastSignalStatus.value = "Paired with ${peer.callerId} (${peer.bindToken})"
        viewModelScope.launch {
            repository.logEvent(
                type = "BLE_RELAY",
                summary = "Paired Peer Saved (${peer.callerId})",
                detail = "Node ${peer.nodeId} • ${peer.bindToken}"
            )
        }
    }

    fun clearPairedPeer() {
        if (blockIfPeerChangeLocked("Unlink paired device")) return
        val oldPeer = settings.value.pairedPeerCallerId
        prefs.clearPairedPeer()
        _lastSignalStatus.value = "Unlinked $oldPeer"
        viewModelScope.launch {
            repository.logEvent(
                type = "BLE_RELAY",
                summary = "Paired Peer Unlinked",
                detail = "Removed pairing with $oldPeer"
            )
        }
    }

    fun setRemoteLockConsent(enabled: Boolean) {
        if (!enabled && blockIfPeerChangeLocked("Disable remote lock consent")) return
        prefs.setRemoteLockEnabled(enabled)
        viewModelScope.launch {
            repository.logEvent(
                type = "SIM_LOCK",
                summary = if (enabled) "Paired Change Lock Consent Enabled" else "Paired Change Lock Consent Disabled",
                detail = "Authorized peer: ${settings.value.pairedPeerCallerId.ifBlank { "none" }}"
            )
        }
    }

    fun localOverridePeerChangeLock() {
        val peer = settings.value.pairedPeerCallerId
        prefs.setChangeLockedByPeer(false)
        _lastSignalStatus.value = "Local owner unlock cleared lock from $peer"
        viewModelScope.launch {
            repository.logEvent(
                type = "SIM_LOCK",
                summary = "Local Owner Override Unlock",
                detail = "Cleared change lock placed by $peer"
            )
        }
    }

    fun sendRemoteLockCommand(action: PeerLockAction) {
        val target = settings.value.pairedPeerCallerId.trim().uppercase()
        if (target.isBlank()) return
        viewModelScope.launch {
            val packetId = "LCK-${UUID.randomUUID().toString().take(8).uppercase()}"
            val sent = lanTransport.broadcastLockCommand(
                packetId = packetId,
                senderCallerId = settings.value.virtualCallerId,
                targetCallerId = target,
                action = action,
                deviceSig = settings.value.deviceSignature
            )
            _lastSignalStatus.value = if (sent) {
                "${action.code} → $target sent (waiting ACK)"
            } else {
                "Hotspot/LAN unavailable — cannot send ${action.code} to $target"
            }
            repository.logEvent(
                type = "SIM_LOCK",
                summary = "Sent ${action.code} to $target",
                detail = "Packet $packetId • LAN=${if (sent) "ok" else "off"}"
            )
        }
    }

    fun handleIncomingLockCommand(cmd: PeerLockCommand) {
        val current = settings.value
        val authorizedPeer = current.pairedPeerCallerId.trim().uppercase()
        if (!current.remoteLockEnabled || authorizedPeer.isBlank() ||
            !cmd.senderCallerId.equals(authorizedPeer, ignoreCase = true)
        ) {
            return
        }
        val shouldLock = cmd.action == PeerLockAction.LOCK
        prefs.setChangeLockedByPeer(shouldLock)
        _lastSignalStatus.value = if (shouldLock) {
            "Changes LOCKED by ${cmd.senderCallerId} ✓"
        } else {
            "Changes UNLOCKED by ${cmd.senderCallerId} ✓"
        }
        viewModelScope.launch {
            val primaryDbm = _radarState.value.liveTowers.firstOrNull()?.dbm
            lanTransport.broadcastAck(
                refPacketId = cmd.packetId,
                responderCallerId = current.virtualCallerId,
                targetCallerId = cmd.senderCallerId,
                origTs = cmd.timestamp,
                signalDbm = primaryDbm
            )
            repository.logEvent(
                type = "SIM_LOCK",
                summary = if (shouldLock) "Change Lock ON by ${cmd.senderCallerId}" else "Change Lock OFF by ${cmd.senderCallerId}",
                detail = "Verified packet ${cmd.packetId} over Hotspot/LAN"
            )
        }
    }

    private fun refreshImeiSealIfLocked() {
        val current = settings.value
        if (!current.imeiLockEnabled || current.lockedImeiHash.isBlank()) {
            refreshSecurityShield()
            return
        }
        val seal = ImeiSecurityVault.computeIntegritySeal(
            imeiHash = current.lockedImeiHash,
            virtualNodeId = current.virtualNodeId,
            lockedOperatorMccMnc = current.lockedOperatorMccMnc,
            deviceSignature = current.deviceSignature,
            signingKey = vaultSigningKey
        )
        prefs.updateImeiIntegritySeal(seal, vaultSigningKey.isHardwareKeystore)
        refreshSecurityShield()
    }

    fun setScreenPrivacy(enabled: Boolean) {
        prefs.setScreenPrivacy(enabled)
        refreshSecurityShield()
    }

    fun lockWithImei(inputImei: String): Boolean {
        if (!SimLockManager.isValidImei(inputImei)) return false
        val current = settings.value
        val digest = ImeiSecurityVault.computeImeiDigest(inputImei, current.deviceSignature, vaultSigningKey)
        val mask = SimLockManager.imeiMask(inputImei)
        val seal = ImeiSecurityVault.computeIntegritySeal(
            imeiHash = digest,
            virtualNodeId = current.virtualNodeId,
            lockedOperatorMccMnc = current.lockedOperatorMccMnc,
            deviceSignature = current.deviceSignature,
            signingKey = vaultSigningKey
        )
        prefs.setImeiLockWithSeal(
            hash = digest,
            mask = mask,
            seal = seal,
            isKeystoreBacked = vaultSigningKey.isHardwareKeystore
        )
        refreshSecurityShield()
        viewModelScope.launch {
            repository.logEvent(
                type = "SIM_LOCK",
                summary = "IMEI Shield Lock Enabled",
                detail = "Keystore=${vaultSigningKey.isHardwareKeystore} • Masked $mask"
            )
        }
        return true
    }

    fun verifyAndUnlockImei(inputImei: String): ImeiUnlockResult {
        val now = System.currentTimeMillis()
        val current = settings.value
        val cooldownSec = ImeiSecurityVault.remainingCooldownSeconds(current.imeiLockoutUntilMs, now)
        if (cooldownSec > 0L) {
            refreshSecurityShield()
            return ImeiUnlockResult.RateLimited(cooldownSec)
        }

        val integrity = ImeiSecurityVault.verifyIntegrity(current, vaultSigningKey)
        if (integrity == ShieldIntegrityState.TAMPERED) {
            refreshSecurityShield()
            viewModelScope.launch {
                repository.logEvent(
                    type = "SIM_LOCK",
                    summary = "IMEI Seal Tamper Alert",
                    detail = "Integrity seal mismatch detected during unlock attempt"
                )
            }
            return ImeiUnlockResult.Tampered
        }

        val ok = ImeiSecurityVault.verifyImeiDigest(
            rawImei = inputImei,
            expectedHash = current.lockedImeiHash,
            deviceSalt = current.deviceSignature,
            signingKey = vaultSigningKey
        )
        if (!ok) {
            val attempts = current.failedImeiAttempts + 1
            val lockoutMs = ImeiSecurityVault.nextLockoutDurationMs(attempts)
            val lockoutUntil = if (lockoutMs > 0L) now + lockoutMs else 0L
            prefs.recordFailedImeiAttempt(attempts, lockoutUntil)
            refreshSecurityShield()
            return if (lockoutMs > 0L) {
                viewModelScope.launch {
                    repository.logEvent(
                        type = "SIM_LOCK",
                        summary = "IMEI Unlock Cooldown Triggered",
                        detail = "Blocked for ${lockoutMs / 1000L}s after $attempts failed attempts"
                    )
                }
                ImeiUnlockResult.RateLimited(lockoutMs / 1000L)
            } else {
                val left = (ImeiSecurityVault.COOLDOWN_THRESHOLD - attempts).coerceAtLeast(0)
                ImeiUnlockResult.Mismatch(attemptsUsed = attempts, remainingBeforeCooldown = left)
            }
        }

        val oldMask = current.lockedImeiMask
        prefs.clearImeiLock()
        refreshSecurityShield()
        viewModelScope.launch {
            repository.logEvent(
                type = "SIM_LOCK",
                summary = "IMEI Shield Lock Unlocked",
                detail = "Verified & cleared masked IMEI $oldMask"
            )
        }
        return ImeiUnlockResult.Success
    }

    fun scanEmergencyMeshDevices() {
        refreshRadioStatus()
        performCellScan(logToDb = false)
        if (!BleMeshForegroundService.isRunning.value && bleManager.hasBlePermissions()) {
            startBleDiscoveryService()
        }
    }

    private fun startPeerHeartbeatLoop() {
        if (peerHeartbeatJob?.isActive == true) return
        peerHeartbeatJob = viewModelScope.launch {
            while (isActive) {
                broadcastPeerHelloNow()
                lanTransport.pruneStalePeers()
                delay(
                    SimBridgeLayer.heartbeatIntervalMs(
                        ecoModeEnabled = settings.value.ecoRadioModeEnabled,
                        netOffAlwaysActive = settings.value.netOffAlwaysActive
                    )
                )
            }
        }
    }

    private suspend fun broadcastPeerHelloNow() {
        val primaryTower = _radarState.value.liveTowers.firstOrNull()
        lanTransport.broadcastPeerHello(
            callerId = settings.value.virtualCallerId,
            virtualNodeId = settings.value.effectiveNodeId,
            towerKey = primaryTower?.towerKey ?: "NO-CELL",
            serviceState = _emergencyServiceState.value,
            signalDbm = primaryTower?.dbm,
            deviceSig = settings.value.deviceSignature
        )
    }

    private fun handleLanPeerDiscovered(beacon: LanPeerBeacon) {
        val myTower = _radarState.value.liveTowers.firstOrNull()?.towerKey ?: "NO-CELL"
        val sameTower = myTower != "NO-CELL" && beacon.towerKey != "NO-CELL" && beacon.towerKey == myTower
        viewModelScope.launch {
            repository.upsertPeers(
                listOf(
                    NearbyPeerEntity(
                        address = "LAN:${beacon.callerId.uppercase()}",
                        displayName = beacon.callerId,
                        rssi = beacon.signalDbm ?: -60,
                        matchedTowerKey = beacon.towerKey,
                        isSameApp = true,
                        isSameTower = sameTower,
                        lastSeen = beacon.lastSeenAt,
                        isSandbox = false
                    )
                )
            )
        }
    }

    fun broadcastEmergencySos(note: String = "") {
        val cleanNote = note.trim().ifBlank {
            "Emergency SOS (${_emergencyServiceState.value.code}) from ${settings.value.virtualCallerId}"
        }
        sendRingSignal(
            signalType = SignalType.SOS,
            note = cleanNote,
            targetCallerId = "BROADCAST"
        )
    }

    fun toggleNetOffAlwaysActive(enabled: Boolean) {
        prefs.setNetOffAlwaysActive(enabled)
        if (enabled) {
            prefs.setAutoRelay(true)
            lanTransport.startListening(
                scope = viewModelScope,
                myCallerId = { settings.value.virtualCallerId },
                myActiveTowerKey = { _radarState.value.liveTowers.firstOrNull()?.towerKey ?: "NO-CELL" }
            )
            if (!BleMeshForegroundService.isRunning.value) {
                startBleDiscoveryService()
            }
            viewModelScope.launch {
                repository.logEvent(
                    type = "BLE_SERVICE_START",
                    summary = "Always-Active Net-Off Mode Enabled",
                    detail = "Node ${settings.value.effectiveNodeId} • Simultaneous Hotspot/LAN + BLE TX/RX"
                )
            }
        } else {
            if (BleMeshForegroundService.isRunning.value) {
                val intent = Intent(context, BleMeshForegroundService::class.java).apply {
                    action = BleMeshForegroundService.ACTION_STOP
                }
                context.startService(intent)
            }
            viewModelScope.launch {
                repository.logEvent(
                    type = "BLE_SERVICE_STOP",
                    summary = "Always-Active Net-Off Mode Paused",
                    detail = "Node ${settings.value.effectiveNodeId} returned to manual standby"
                )
            }
        }
        refreshRadioStatus()
    }

    private fun refreshBleBeaconContext(callerId: String, towerKey: String) {
        if (!BleMeshForegroundService.isRunning.value) return
        val intent = Intent(context, BleMeshForegroundService::class.java).apply {
            action = BleMeshForegroundService.ACTION_REFRESH_BEACON
            putExtra(BleMeshForegroundService.EXTRA_CALLER_ID, callerId)
            putExtra(BleMeshForegroundService.EXTRA_TOWER_KEY, towerKey)
        }
        context.startService(intent)
    }

    private fun dispatchBleAlert(
        senderCallerId: String,
        towerKey: String,
        signalType: SignalType,
        packetId: String,
        targetCallerId: String
    ): Boolean {
        if (BleMeshForegroundService.isRunning.value) {
            val intent = Intent(context, BleMeshForegroundService::class.java).apply {
                action = BleMeshForegroundService.ACTION_BROADCAST_ALERT
                putExtra(BleMeshForegroundService.EXTRA_CALLER_ID, senderCallerId)
                putExtra(BleMeshForegroundService.EXTRA_TOWER_KEY, towerKey)
                putExtra(BleMeshForegroundService.EXTRA_SIGNAL_TYPE, signalType.code)
                putExtra(BleMeshForegroundService.EXTRA_PACKET_ID, packetId)
                putExtra(BleMeshForegroundService.EXTRA_TARGET_CALLER_ID, targetCallerId)
            }
            context.startService(intent)
            return bleManager.hasBlePermissions()
        }
        return bleManager.broadcastAlertSignal(
            deviceSignature = senderCallerId,
            activeTowerKey = towerKey,
            signalType = signalType,
            packetId = packetId,
            targetCallerId = targetCallerId
        )
    }

    fun toggleForegroundService() {
        val intent = Intent(context, RadarForegroundService::class.java)
        if (isServiceRunning.value) {
            intent.action = RadarForegroundService.ACTION_STOP
            runCatching { context.startService(intent) }
        } else {
            intent.action = RadarForegroundService.ACTION_START
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }
    }

    fun sendMeshMessage(
        payload: String,
        targetPeerName: String,
        transportMode: String
    ) {
        val clean = payload.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val activeTowerKey = _radarState.value.liveTowers.firstOrNull()?.towerKey ?: "NO-CELL"
            val isBleActive = bleStatus.value == BleStatus.ACTIVE_BRIDGE ||
                bleStatus.value == BleStatus.SCANNING ||
                bleStatus.value == BleStatus.ADVERTISING
            val hasMatchingPeer = nearbyPeers.value.any { it.isSameTower || it.isSameApp }

            val initialStatus = when {
                transportMode == TransportMode.BLE_P2P && isBleActive && hasMatchingPeer -> MessageStatus.RELAYED_BLE
                else -> MessageStatus.QUEUED_OFFLINE
            }

            val msg = MeshMessageEntity(
                packetId = "PKT-${UUID.randomUUID().toString().take(8).uppercase()}",
                senderSignature = settings.value.deviceSignature,
                targetPeerName = targetPeerName.ifBlank { "BROADCAST" },
                targetTowerKey = activeTowerKey,
                payload = clean,
                transportMode = transportMode,
                status = initialStatus,
                hopCount = if (initialStatus == MessageStatus.RELAYED_BLE) 1 else 0,
                isSandbox = settings.value.sandboxModeEnabled && _radarState.value.liveTowers.any { it.isSandbox }
            )
            repository.insertMeshMessage(msg)
            repository.logEvent(
                type = if (initialStatus == MessageStatus.RELAYED_BLE) "BLE_RELAY" else "OFFLINE",
                summary = if (initialStatus == MessageStatus.RELAYED_BLE) "D2D Packet Queued & Relayed" else "Packet Queued (Store & Forward)",
                detail = "${msg.packetId} -> ${msg.targetPeerName} (${transportMode})",
                recordCount = 1
            )

            // If online & cloud/auto requested, immediately attempt sync
            if (networkStatus.value.isOnline &&
                (transportMode == TransportMode.CLOUD_SYNC || transportMode == TransportMode.AUTO_HYBRID) &&
                settings.value.autoSyncEnabled
            ) {
                triggerHybridSync(isAuto = true)
            }
        }
    }

    fun triggerHybridSync(isAuto: Boolean = false) {
        if (_radarState.value.isSyncing) return
        viewModelScope.launch {
            _radarState.update { it.copy(isSyncing = true) }
            val pendingTowers = repository.getPendingTowerLogs()
            val pendingMsgs = repository.getPendingMessages()

            if (pendingTowers.isEmpty() && pendingMsgs.isEmpty()) {
                _radarState.update {
                    it.copy(
                        isSyncing = false,
                        lastSyncMessage = "All records synced",
                        lastSyncSuccess = true
                    )
                }
                return@launch
            }

            if (!networkStatus.value.isOnline) {
                val msg = "Offline: ${pendingTowers.size + pendingMsgs.size} items held in local queue"
                _radarState.update {
                    it.copy(
                        isSyncing = false,
                        lastSyncMessage = msg,
                        lastSyncSuccess = false
                    )
                }
                if (!isAuto) {
                    repository.logEvent(
                        type = "SYNC_FAIL",
                        summary = "Sync Deferred (Offline)",
                        detail = msg,
                        recordCount = pendingTowers.size + pendingMsgs.size,
                        isSuccess = false
                    )
                }
                return@launch
            }

            val result = syncEngine.uploadBatch(
                endpointUrl = settings.value.syncEndpoint,
                deviceSignature = settings.value.deviceSignature,
                towers = pendingTowers,
                messages = pendingMsgs
            )

            if (result.success) {
                repository.recordSyncBatchResult(
                    towerIds = pendingTowers.map { it.id },
                    messageIds = pendingMsgs.map { it.id },
                    success = true,
                    eventSummary = "Hybrid Sync Complete",
                    eventDetail = "${result.detail} • ${pendingTowers.size} towers, ${pendingMsgs.size} msgs"
                )
            } else {
                repository.recordSyncBatchResult(
                    towerIds = pendingTowers.map { it.id },
                    messageIds = pendingMsgs.map { it.id },
                    success = false,
                    eventSummary = "Sync Failed (Retained Locally)",
                    eventDetail = "${settings.value.syncEndpoint} • ${result.detail}"
                )
            }

            _radarState.update {
                it.copy(
                    isSyncing = false,
                    lastSyncMessage = result.detail,
                    lastSyncSuccess = result.success
                )
            }
        }
    }

    fun buildExportJson(): String {
        val towers = towerLogs.value.take(50)
        val messages = meshMessages.value.take(50)
        return syncEngine.buildBatchPayloadJson(settings.value.deviceSignature, towers, messages)
    }

    fun buildSingleMessageJson(msg: MeshMessageEntity): String {
        return syncEngine.buildBatchPayloadJson(settings.value.deviceSignature, emptyList(), listOf(msg))
    }

    fun deleteTowerLog(id: Long) {
        viewModelScope.launch { repository.deleteTowerLog(id) }
    }

    fun clearSyncedLogs() {
        viewModelScope.launch { repository.clearSyncedTowerLogs() }
    }

    fun deleteMessage(id: Long) {
        viewModelScope.launch { repository.deleteMessage(id) }
    }

    fun clearSyncHistory() {
        viewModelScope.launch { repository.clearSyncEvents() }
    }

    fun setEndpoint(url: String) = prefs.updateEndpoint(url)
    fun setAutoSync(enabled: Boolean) = prefs.setAutoSync(enabled)
    fun setAutoRelay(enabled: Boolean) = prefs.setAutoRelay(enabled)
    fun setScanInterval(seconds: Int) = prefs.setScanInterval(seconds)
    fun setLanguage(language: AppLanguage) = prefs.setLanguage(language)
    fun setThemeMode(mode: ThemeMode) = prefs.setThemeMode(mode)

    fun setSandboxMode(enabled: Boolean) {
        prefs.setSandboxMode(enabled)
        viewModelScope.launch {
            if (enabled) {
                val towers = buildSandboxTowers()
                repository.insertTowerLogs(towers)
                injectSandboxPeers(towers.first().towerKey)
                repository.logEvent(
                    type = "SCAN",
                    summary = "Sandbox Mode Enabled",
                    detail = "Virtual Test Node ${settings.value.effectiveNodeId} • test towers & peers loaded",
                    recordCount = towers.size
                )
                performCellScan(logToDb = false)
                broadcastPeerHelloNow()
            } else {
                repository.clearSandboxData()
                repository.logEvent(
                    type = "SCAN",
                    summary = "Sandbox Mode Disabled",
                    detail = "Test records cleared • restored Node ${settings.value.effectiveNodeId}"
                )
                performCellScan(logToDb = false)
                broadcastPeerHelloNow()
            }
        }
    }

    fun rotateVirtualTestNodeId() {
        if (!settings.value.sandboxModeEnabled) return
        if (blockIfPeerChangeLocked("Rotate virtual Node ID")) return
        val nextId = prefs.rotateVirtualTestNodeId()
        viewModelScope.launch {
            repository.logEvent(
                type = "SCAN",
                summary = "Virtual Test Node ID Rotated",
                detail = "Active test Node ID: $nextId"
            )
            broadcastPeerHelloNow()
        }
    }

    private fun buildSandboxTowers(): List<CellTowerLogEntity> {
        val now = System.currentTimeMillis()
        val sig = settings.value.deviceSignature
        return listOf(
            CellTowerLogEntity(
                mcc = "470",
                mnc = "01",
                lacOrTac = "2140",
                cellId = "4892104",
                pci = "182",
                radioType = "LTE",
                dbm = -76,
                signalLevel = 4,
                isRegistered = true,
                operatorName = "SANDBOX • GP-BD",
                deviceSignature = sig,
                matchedPeerCount = 2,
                timestamp = now,
                syncStatus = SyncStatus.PENDING,
                isSandbox = true
            ),
            CellTowerLogEntity(
                mcc = "470",
                mnc = "02",
                lacOrTac = "2140",
                cellId = "4892109",
                pci = "204",
                radioType = "5G NR",
                dbm = -88,
                signalLevel = 3,
                isRegistered = false,
                operatorName = "SANDBOX • Robi-BD",
                deviceSignature = sig,
                matchedPeerCount = 1,
                timestamp = now - 5_000,
                syncStatus = SyncStatus.PENDING,
                isSandbox = true
            ),
            CellTowerLogEntity(
                mcc = "470",
                mnc = "03",
                lacOrTac = "2138",
                cellId = "77412",
                pci = "41",
                radioType = "GSM",
                dbm = -99,
                signalLevel = 2,
                isRegistered = false,
                operatorName = "SANDBOX • BL-BD",
                deviceSignature = sig,
                matchedPeerCount = 0,
                timestamp = now - 12_000,
                syncStatus = SyncStatus.PENDING,
                isSandbox = true
            )
        )
    }

    private fun injectSandboxPeers(activeTowerKey: String) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val peers = listOf(
                NearbyPeerEntity(
                    address = "SB:01:A4:9F:12:01",
                    displayName = "CM-9F12 (Sandbox)",
                    rssi = -58,
                    matchedTowerKey = activeTowerKey,
                    isSameApp = true,
                    isSameTower = true,
                    lastSeen = now,
                    isSandbox = true
                ),
                NearbyPeerEntity(
                    address = "SB:02:B7:3C:88:04",
                    displayName = "CM-3C88 (Sandbox)",
                    rssi = -71,
                    matchedTowerKey = activeTowerKey,
                    isSameApp = true,
                    isSameTower = true,
                    lastSeen = now - 4_000,
                    isSandbox = true
                ),
                NearbyPeerEntity(
                    address = "SB:03:D1:55:21:09",
                    displayName = "Node-D155 (Sandbox)",
                    rssi = -84,
                    matchedTowerKey = "470-02-2140-4892109",
                    isSameApp = true,
                    isSameTower = false,
                    lastSeen = now - 14_000,
                    isSandbox = true
                )
            )
            repository.upsertPeers(peers)
        }
    }

    private fun handleIncomingSignal(alert: IncomingSignalAlert, hops: Int = 1) {
        if (!SimLockManager.isSignalAllowedBySingleLock(alert.senderSignature, alert.signalType, settings.value)) {
            viewModelScope.launch {
                repository.logEvent(
                    type = "SIM_LOCK",
                    summary = "Blocked by Single Node Lock",
                    detail = "Ignored ${alert.signalType.code} from ${alert.senderSignature} (locked peer: ${settings.value.lockedPeerCallerId})"
                )
            }
            return
        }
        if (!signalAlertManager.markAndCheckNew(alert.packetId)) return
        signalAlertManager.triggerIncomingAlert(alert, forceShow = true)
        viewModelScope.launch {
            repository.insertMeshMessage(
                MeshMessageEntity(
                    packetId = alert.packetId,
                    senderSignature = alert.senderSignature,
                    targetPeerName = alert.targetCallerId.ifBlank { settings.value.virtualCallerId },
                    targetTowerKey = alert.towerKey,
                    payload = "[${alert.signalType.code}] ${alert.note.ifBlank { "Incoming signal alert" }}",
                    transportMode = alert.transport,
                    status = MessageStatus.RELAYED_BLE,
                    hopCount = hops.coerceAtLeast(0),
                    isIncoming = true
                )
            )
            repository.logEvent(
                type = "BLE_RELAY",
                summary = "Incoming ${alert.signalType.code} from ${alert.senderSignature}",
                detail = "${alert.transport} • Tower ${alert.towerKey}",
                recordCount = 1
            )
        }
    }

    private fun handleRelayForward(route: LanRouteResult.Forward) {
        if (!settings.value.autoRelayEnabled) return
        if (!signalAlertManager.markAndCheckNew(route.packetId)) return
        _relayedCount.update { it + 1 }
        viewModelScope.launch {
            val lanForwarded = lanTransport.broadcastSignal(
                packetId = route.packetId,
                senderCallerId = route.senderCallerId,
                towerKey = route.towerKey,
                signalType = route.signalType,
                note = route.note,
                targetCallerId = route.targetCallerId,
                senderSignalDbm = route.senderSignalDbm,
                hops = route.nextHopCount
            )
            val bleForwarded = dispatchBleAlert(
                senderCallerId = route.senderCallerId,
                towerKey = route.towerKey,
                signalType = route.signalType,
                packetId = route.packetId,
                targetCallerId = route.targetCallerId
            )
            repository.insertMeshMessage(
                MeshMessageEntity(
                    packetId = route.packetId,
                    senderSignature = route.senderCallerId,
                    targetPeerName = route.targetCallerId,
                    targetTowerKey = route.towerKey,
                    payload = "[RELAY ${route.signalType.code}] ${route.note}",
                    transportMode = "RELAY_HOP_${route.nextHopCount}",
                    status = MessageStatus.RELAYED_BLE,
                    hopCount = route.nextHopCount
                )
            )
            repository.logEvent(
                type = "BLE_RELAY",
                summary = "Auto-relayed ${route.packetId} → ${route.targetCallerId} (hop ${route.nextHopCount})",
                detail = "LAN=${if (lanForwarded) "ok" else "off"} • BLE=${if (bleForwarded) "ok" else "off"}",
                recordCount = 1
            )
        }
    }

    fun setVirtualCallerId(callerId: String) {
        if (blockIfPeerChangeLocked("Change Virtual Caller ID")) return
        prefs.setVirtualCallerId(callerId)
        val activeTowerKey = _radarState.value.liveTowers.firstOrNull()?.towerKey ?: "NO-CELL"
        refreshBleBeaconContext(settings.value.virtualCallerId, activeTowerKey)
    }

    fun sendRingSignal(
        signalType: SignalType,
        note: String = "",
        targetCallerId: String = "BROADCAST"
    ) {
        viewModelScope.launch {
            val packetId = "SIG-${UUID.randomUUID().toString().take(8).uppercase()}"
            val primaryTower = _radarState.value.liveTowers.firstOrNull()
            val activeTower = primaryTower?.towerKey ?: "NO-CELL"
            val senderId = settings.value.virtualCallerId
            val cleanTarget = targetCallerId.trim().uppercase().ifBlank { "BROADCAST" }
            val cleanNote = note.trim().ifBlank {
                when (signalType) {
                    SignalType.SOS -> "Emergency SOS Signal"
                    SignalType.RING -> "Ringtone Alert Signal"
                    SignalType.PING -> "Reachability Ping"
                }
            }

            // 1. Offline-first persistence in Room DB
            repository.insertMeshMessage(
                MeshMessageEntity(
                    packetId = packetId,
                    senderSignature = senderId,
                    targetPeerName = cleanTarget,
                    targetTowerKey = activeTower,
                    payload = "[${signalType.code}] $cleanNote",
                    transportMode = "SIGNAL_${signalType.code}",
                    status = MessageStatus.QUEUED_OFFLINE
                )
            )

            // Track live delivery ACK + RTT for PING (and delivery confirmation for RING/SOS)
            val sentAtMs = System.currentTimeMillis()
            pendingPingSentTimes[packetId] = sentAtMs
            if (signalType == SignalType.PING) {
                _pingAckHistory.update { existing ->
                    (listOf(
                        PingAckResult(
                            packetId = packetId,
                            targetCallerId = cleanTarget,
                            status = PingAckStatus.WAITING,
                            sentAtMs = sentAtMs
                        )
                    ) + existing).take(8)
                }
                viewModelScope.launch {
                    delay(6_000L)
                    var timedOut = false
                    _pingAckHistory.update { list ->
                        list.map { item ->
                            if (item.packetId == packetId && item.status == PingAckStatus.WAITING) {
                                timedOut = true
                                item.copy(status = PingAckStatus.TIMEOUT)
                            } else {
                                item
                            }
                        }
                    }
                    if (timedOut) {
                        _lastSignalStatus.value = "PING → $cleanTarget • No ACK (6s timeout)"
                    }
                }
            }

            // 2. Primary Net-Off transport: Hotspot / Wi-Fi LAN UDP broadcast with Caller ID targeting & IC radio dBm
            val currentLan = lanTransport.refreshLanInfo()
            val lanSent = lanTransport.broadcastSignal(
                packetId = packetId,
                senderCallerId = senderId,
                towerKey = activeTower,
                signalType = signalType,
                note = cleanNote,
                targetCallerId = cleanTarget,
                senderSignalDbm = primaryTower?.dbm,
                hops = 0,
                deviceSig = settings.value.deviceSignature,
                nodeId = settings.value.effectiveNodeId
            )

            // 3. Fallback / dual Net-Off transport: targeted BLE alert beacon burst (zero internet / zero SIM)
            val bleSent = dispatchBleAlert(
                senderCallerId = senderId,
                towerKey = activeTower,
                signalType = signalType,
                packetId = packetId,
                targetCallerId = cleanTarget
            )

            val lanLabel = when {
                lanSent && currentLan.isHotspotInterface -> "Hotspot ✓"
                lanSent -> "LAN ✓"
                else -> "Wi-Fi off"
            }
            val summary = buildString {
                append("${signalType.code} → $cleanTarget • ")
                append(lanLabel)
                append(" • ")
                append(if (bleSent) "BLE ✓" else "BLE off")
                append(" • Room DB ✓")
            }
            _lastSignalStatus.value = summary

            repository.logEvent(
                type = if (bleSent || lanSent) "BLE_RELAY" else "OFFLINE",
                summary = "Signal ${signalType.code} ($senderId → $cleanTarget)",
                detail = summary,
                recordCount = 1
            )

            // 4. Online hybrid sync if internet is available
            if (networkStatus.value.isOnline && settings.value.autoSyncEnabled) {
                triggerHybridSync(isAuto = true)
            }
        }
    }

    private fun sendAutoAckForDelivery(alert: IncomingSignalAlert) {
        viewModelScope.launch {
            val primaryDbm = _radarState.value.liveTowers.firstOrNull()?.dbm
            lanTransport.broadcastAck(
                refPacketId = alert.packetId,
                responderCallerId = settings.value.virtualCallerId,
                targetCallerId = alert.senderSignature,
                origTs = 0L,
                signalDbm = primaryDbm
            )
        }
    }

    private fun handleAckReceived(ack: PeerAckPacket) {
        val now = System.currentTimeMillis()
        val localSentAt = pendingPingSentTimes[ack.refPacketId]
        val rttMs = when {
            localSentAt != null -> (now - localSentAt).coerceAtLeast(1L)
            ack.origTs > 0L -> (now - ack.origTs).coerceAtLeast(1L)
            else -> 1L
        }
        _ackedPacketIds.update { it + (ack.refPacketId to rttMs) }
        _pingAckHistory.update { list ->
            val exists = list.any { it.packetId == ack.refPacketId }
            if (exists) {
                list.map { item ->
                    if (item.packetId == ack.refPacketId) {
                        item.copy(
                            status = PingAckStatus.ACKED,
                            responderCallerId = ack.responderCallerId,
                            rttMs = rttMs,
                            ackedAtMs = now
                        )
                    } else {
                        item
                    }
                }
            } else {
                (listOf(
                    PingAckResult(
                        packetId = ack.refPacketId,
                        targetCallerId = ack.responderCallerId,
                        responderCallerId = ack.responderCallerId,
                        rttMs = rttMs,
                        status = PingAckStatus.ACKED,
                        sentAtMs = localSentAt ?: now,
                        ackedAtMs = now
                    )
                ) + list).take(8)
            }
        }
        _lastSignalStatus.value = "ACK ✓ from ${ack.responderCallerId} • ${rttMs} ms (${ack.refPacketId})"
        viewModelScope.launch {
            repository.logEvent(
                type = "BLE_RELAY",
                summary = "Delivery ACK from ${ack.responderCallerId} (${rttMs} ms)",
                detail = "Confirmed packet ${ack.refPacketId} over Hotspot/LAN",
                recordCount = 1
            )
        }
    }

    fun triggerTestIncomingRing(signalType: SignalType = SignalType.RING) {
        val primaryTower = _radarState.value.liveTowers.firstOrNull()
        val towerKey = primaryTower?.towerKey ?: "470-01-2140-4892104"
        val alert = IncomingSignalAlert(
            packetId = "TEST-${UUID.randomUUID().toString().take(6).uppercase()}",
            senderSignature = "CM-CALLER-99",
            signalType = signalType,
            transport = "TEST RING",
            towerKey = towerKey,
            isSameTower = true,
            note = when (signalType) {
                SignalType.SOS -> "Test emergency SOS alert & ringtone"
                SignalType.RING -> "Test incoming Virtual Caller ID ringtone"
                SignalType.PING -> "Test mesh ping notification"
            },
            targetCallerId = settings.value.virtualCallerId,
            senderSignalDbm = primaryTower?.dbm ?: -78
        )
        handleIncomingSignal(alert)
    }

    fun silenceIncomingAlert() {
        signalAlertManager.silenceAlert()
    }

    fun replyAckToAlert(alert: IncomingSignalAlert) {
        signalAlertManager.silenceAlert()
        sendRingSignal(
            signalType = SignalType.PING,
            note = "ACK received from ${settings.value.virtualCallerId}",
            targetCallerId = alert.senderSignature
        )
    }

    override fun onCleared() {
        peerHeartbeatJob?.cancel()
        networkMonitor.stop()
        lanTransport.stopListening()
        bleManager.stopAlertBroadcast()
        gnssMonitor.stop()
        signalAlertManager.silenceAlert()
        super.onCleared()
    }
}
