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
import com.example.core.IncomingSignalAlert
import com.example.core.LanNetworkInfo
import com.example.core.LanPeerBeacon
import com.example.core.LanRouteResult
import com.example.core.LocalLanSignalTransport
import com.example.core.NetworkMonitor
import com.example.core.NetworkStatus
import com.example.core.SignalAlertManager
import com.example.core.SignalType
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
        onRouteResult = { route ->
            when (route) {
                is LanRouteResult.Deliver -> handleIncomingSignal(route.alert, hops = route.hops)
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
        ContextCompat.startForegroundService(context, intent)
        if (settings.value.sandboxModeEnabled) {
            injectSandboxPeers(activeTowerKey)
        }
    }

    fun refreshRadioStatus() {
        val lan = lanTransport.refreshLanInfo()
        lanTransport.pruneStalePeers()
        _deviceRadioStatus.value = DeviceRadioMonitor.read(context, lan)
        _emergencyServiceState.value = cellScanner.readEmergencyServiceState()
        viewModelScope.launch {
            broadcastPeerHelloNow()
        }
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
                delay(if (settings.value.netOffAlwaysActive) 6_000L else 15_000L)
            }
        }
    }

    private suspend fun broadcastPeerHelloNow() {
        val primaryTower = _radarState.value.liveTowers.firstOrNull()
        lanTransport.broadcastPeerHello(
            callerId = settings.value.virtualCallerId,
            virtualNodeId = settings.value.virtualNodeId,
            towerKey = primaryTower?.towerKey ?: "NO-CELL",
            serviceState = _emergencyServiceState.value,
            signalDbm = primaryTower?.dbm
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
                    detail = "Node ${settings.value.virtualNodeId} • Simultaneous Hotspot/LAN + BLE TX/RX"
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
                    detail = "Node ${settings.value.virtualNodeId} returned to manual standby"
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
            context.startService(intent)
        } else {
            intent.action = RadarForegroundService.ACTION_START
            ContextCompat.startForegroundService(context, intent)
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
                    detail = "Explicitly labeled test towers & peer nodes loaded",
                    recordCount = towers.size
                )
                performCellScan(logToDb = false)
            } else {
                repository.clearSandboxData()
                repository.logEvent(
                    type = "SCAN",
                    summary = "Sandbox Mode Disabled",
                    detail = "Sandbox test records cleared"
                )
                performCellScan(logToDb = false)
            }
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
                hops = 0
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
