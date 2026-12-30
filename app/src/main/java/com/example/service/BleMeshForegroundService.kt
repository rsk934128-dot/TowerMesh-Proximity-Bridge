package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Binder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.core.BleProximityManager
import com.example.core.BleStatus
import com.example.core.IncomingSignalAlert
import com.example.core.SignalAlertManager
import com.example.core.SignalType
import com.example.data.CellMeshDatabase
import com.example.data.CellMeshRepository
import com.example.data.MeshMessageEntity
import com.example.data.MessageStatus
import com.example.data.NearbyPeerEntity
import com.example.data.RadarPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class BleServiceStats(
    val isRunning: Boolean = false,
    val bleStatus: BleStatus = BleStatus.IDLE,
    val isScanning: Boolean = false,
    val isAdvertising: Boolean = false,
    val discoveredPeerCount: Int = 0,
    val sameAppPeerCount: Int = 0,
    val sameTowerPeerCount: Int = 0,
    val lastPeerSummary: String? = null,
    val statusMessage: String? = null,
    val lastUpdatedAt: Long? = null
)

/**
 * Foreground Service managing continuous Bluetooth LE advertising and scanning
 * to discover nearby CellMesh and general BLE peer devices for offline P2P communication.
 */
class BleMeshForegroundService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val binder = LocalBinder()

    private lateinit var repository: CellMeshRepository
    private lateinit var prefs: RadarPreferences
    private lateinit var signalAlertManager: SignalAlertManager
    private lateinit var bleManager: BleProximityManager

    private var maintenanceJob: Job? = null
    private var statusObserverJob: Job? = null
    private var isStopping = false
    private var receiverRegistered = false
    private var activeCallerId = ""
    private var activeTowerKey = "NO-CELL"

    private val bluetoothStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != BluetoothAdapter.ACTION_STATE_CHANGED) return
            val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
            when (state) {
                BluetoothAdapter.STATE_OFF, BluetoothAdapter.STATE_TURNING_OFF -> {
                    bleManager.onAdapterStateChanged(isEnabled = false)
                    syncStatsAndNotification()
                }
                BluetoothAdapter.STATE_ON -> {
                    bleManager.onAdapterStateChanged(isEnabled = true)
                    syncStatsAndNotification()
                }
            }
        }
    }

    inner class LocalBinder : Binder() {
        fun getService(): BleMeshForegroundService = this@BleMeshForegroundService
    }

    override fun onCreate() {
        super.onCreate()
        repository = CellMeshRepository(CellMeshDatabase.getInstance(this))
        prefs = RadarPreferences(this)
        signalAlertManager = SignalAlertManager.getInstance(this)
        bleManager = BleProximityManager(
            context = this,
            onPeersDiscovered = { peers -> handlePeersDiscovered(peers) },
            onSignalAlertReceived = { alert -> handleIncomingBleAlert(alert) }
        )
        createNotificationChannel()
        registerBluetoothReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopBleService()
                return START_NOT_STICKY
            }
            ACTION_REFRESH_BEACON -> {
                val callerId = intent.getStringExtra(EXTRA_CALLER_ID) ?: prefs.settings.value.virtualCallerId
                val towerKey = intent.getStringExtra(EXTRA_TOWER_KEY) ?: activeTowerKey
                activeCallerId = callerId
                activeTowerKey = towerKey
                bleManager.updateContext(activeCallerId, activeTowerKey)
                syncStatsAndNotification()
                return START_STICKY
            }
            ACTION_BROADCAST_ALERT -> {
                val callerId = intent.getStringExtra(EXTRA_CALLER_ID) ?: activeCallerId.ifBlank { prefs.settings.value.virtualCallerId }
                val towerKey = intent.getStringExtra(EXTRA_TOWER_KEY) ?: activeTowerKey
                val signalCode = intent.getStringExtra(EXTRA_SIGNAL_TYPE) ?: SignalType.RING.code
                val packetId = intent.getStringExtra(EXTRA_PACKET_ID) ?: "SIG-BLE"
                val targetCallerId = intent.getStringExtra(EXTRA_TARGET_CALLER_ID) ?: "BROADCAST"
                val sent = bleManager.broadcastAlertSignal(
                    deviceSignature = callerId,
                    activeTowerKey = towerKey,
                    signalType = SignalType.fromCode(signalCode),
                    packetId = packetId,
                    targetCallerId = targetCallerId
                )
                _lastAlertBroadcastSucceeded.value = sent
                return START_STICKY
            }
        }

        isStopping = false
        activeCallerId = intent?.getStringExtra(EXTRA_CALLER_ID)?.takeIf { it.isNotBlank() }
            ?: prefs.settings.value.virtualCallerId
        activeTowerKey = intent?.getStringExtra(EXTRA_TOWER_KEY)?.takeIf { it.isNotBlank() }
            ?: "NO-CELL"

        val notification = buildNotification(
            title = getString(R.string.app_name),
            body = "BLE P2P discovery starting..."
        )
        startForegroundSafely(notification)
        _isRunning.value = true

        bleManager.startBridge(activeCallerId, activeTowerKey)
        observeBleManagerState()
        syncStatsAndNotification()

        if (maintenanceJob == null) {
            serviceScope.launch {
                repository.logEvent(
                    type = "BLE_SERVICE_START",
                    summary = "BLE P2P Discovery Service Started",
                    detail = "Caller ID $activeCallerId • Tower $activeTowerKey • Status ${bleManager.status.value.name}"
                )
            }
            maintenanceJob = serviceScope.launch {
                while (isActive) {
                    delay(MAINTENANCE_INTERVAL_MS)
                    val latestTower = repository.latestRegisteredTower.firstOrNull()?.towerKey
                    if (!latestTower.isNullOrBlank() && latestTower != activeTowerKey) {
                        activeTowerKey = latestTower
                        bleManager.updateContext(prefs.settings.value.virtualCallerId, activeTowerKey)
                    }
                    bleManager.pruneStaleBuffer(STALE_PEER_AGE_MS)
                    repository.pruneExpiredAndStale(stalePeerAgeMs = STALE_PEER_AGE_MS)
                    syncStatsAndNotification()
                }
            }
        }

        return START_STICKY
    }

    private fun observeBleManagerState() {
        if (statusObserverJob != null) return
        statusObserverJob = serviceScope.launch {
            launch {
                bleManager.status.collect { syncStatsAndNotification() }
            }
            launch {
                bleManager.statusMessage.collect { syncStatsAndNotification() }
            }
        }
    }

    private fun handlePeersDiscovered(peers: List<NearbyPeerEntity>) {
        if (peers.isEmpty()) return
        val topPeer = peers.maxByOrNull { it.rssi }
        val summary = topPeer?.let { "${it.displayName} (${it.rssi} dBm)" }
        _stats.value = _stats.value.copy(
            isRunning = true,
            discoveredPeerCount = peers.size,
            sameAppPeerCount = peers.count { it.isSameApp },
            sameTowerPeerCount = peers.count { it.isSameTower },
            lastPeerSummary = summary,
            lastUpdatedAt = System.currentTimeMillis()
        )
        serviceScope.launch {
            repository.upsertPeers(peers)
        }
        updateNotification(buildStatusBody())
    }

    private fun handleIncomingBleAlert(alert: IncomingSignalAlert) {
        if (!signalAlertManager.markAndCheckNew(alert.packetId)) return
        signalAlertManager.triggerIncomingAlert(alert, forceShow = true)
        serviceScope.launch {
            repository.insertMeshMessage(
                MeshMessageEntity(
                    packetId = alert.packetId,
                    senderSignature = alert.senderSignature,
                    targetPeerName = alert.targetCallerId.ifBlank { prefs.settings.value.virtualCallerId },
                    targetTowerKey = alert.towerKey,
                    payload = "[${alert.signalType.code}] ${alert.note.ifBlank { "Incoming BLE P2P alert" }}",
                    transportMode = alert.transport,
                    status = MessageStatus.RELAYED_BLE,
                    hopCount = 1,
                    isIncoming = true
                )
            )
            repository.logEvent(
                type = "BLE_RELAY",
                summary = "Incoming BLE ${alert.signalType.code} from ${alert.senderSignature}",
                detail = "${alert.transport} • Tower ${alert.towerKey}",
                recordCount = 1
            )
        }
    }

    private fun syncStatsAndNotification() {
        val peers = bleManager.snapshotPeers()
        val currentStatus = bleManager.status.value
        _stats.value = BleServiceStats(
            isRunning = _isRunning.value,
            bleStatus = currentStatus,
            isScanning = bleManager.isScanningState.value,
            isAdvertising = bleManager.isAdvertisingState.value,
            discoveredPeerCount = peers.size,
            sameAppPeerCount = peers.count { it.isSameApp },
            sameTowerPeerCount = peers.count { it.isSameTower },
            lastPeerSummary = _stats.value.lastPeerSummary,
            statusMessage = bleManager.statusMessage.value,
            lastUpdatedAt = System.currentTimeMillis()
        )
        updateNotification(buildStatusBody())
    }

    private fun buildStatusBody(): String {
        val s = _stats.value
        return when (s.bleStatus) {
            BleStatus.ACTIVE_BRIDGE ->
                "Scanning & Advertising • ${s.discoveredPeerCount} peer(s) (${s.sameAppPeerCount} CellMesh)"
            BleStatus.SCANNING ->
                "Scanning BLE peers • ${s.discoveredPeerCount} found"
            BleStatus.ADVERTISING ->
                "Advertising beacon • Waiting for peers"
            BleStatus.BLUETOOTH_OFF ->
                "Bluetooth is off — Turn on BT to resume"
            BleStatus.PERMISSION_REQUIRED ->
                "Bluetooth permission required"
            BleStatus.UNAVAILABLE ->
                "BLE hardware unavailable on this device"
            BleStatus.ERROR ->
                s.statusMessage ?: "BLE service error"
            BleStatus.IDLE ->
                "BLE P2P bridge standing by"
        }
    }

    private fun startForegroundSafely(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val type = if (
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                bleManager.hasBlePermissions()
            ) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            }
            val started = runCatching {
                startForeground(NOTIF_ID, notification, type)
            }.isSuccess || runCatching {
                startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            }.isSuccess
            if (!started) {
                stopSelf()
            }
        } else {
            runCatching { startForeground(NOTIF_ID, notification) }.onFailure { stopSelf() }
        }
    }

    private fun stopBleService() {
        if (isStopping) return
        isStopping = true
        val peerCount = _stats.value.discoveredPeerCount
        maintenanceJob?.cancel()
        maintenanceJob = null
        statusObserverJob?.cancel()
        statusObserverJob = null
        bleManager.stopBridge()
        unregisterBluetoothReceiver()

        _isRunning.value = false
        _stats.value = _stats.value.copy(
            isRunning = false,
            isScanning = false,
            isAdvertising = false,
            bleStatus = BleStatus.IDLE,
            lastUpdatedAt = System.currentTimeMillis()
        )

        serviceScope.launch {
            try {
                repository.logEvent(
                    type = "BLE_SERVICE_STOP",
                    summary = "BLE P2P Discovery Service Stopped",
                    detail = "Discovered $peerCount peer(s) during session"
                )
            } finally {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun registerBluetoothReceiver() {
        if (receiverRegistered) return
        try {
            val filter = IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED)
            ContextCompat.registerReceiver(
                this,
                bluetoothStateReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            receiverRegistered = true
        } catch (_: Exception) {
        }
    }

    private fun unregisterBluetoothReceiver() {
        if (!receiverRegistered) return
        try {
            unregisterReceiver(bluetoothStateReceiver)
        } catch (_: Exception) {
        }
        receiverRegistered = false
    }

    private fun updateNotification(body: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID, buildNotification("CellMesh • BLE P2P", body))
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.ble_notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.ble_notif_channel_desc)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(title: String, body: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            10,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            11,
            Intent(this, BleMeshForegroundService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle(title)
            .setContentText(body)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(0, getString(R.string.notif_action_stop), stopIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    override fun onDestroy() {
        maintenanceJob?.cancel()
        statusObserverJob?.cancel()
        bleManager.stopBridge()
        unregisterBluetoothReceiver()
        _isRunning.value = false
        _stats.value = _stats.value.copy(
            isRunning = false,
            isScanning = false,
            isAdvertising = false
        )
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder = binder

    companion object {
        const val CHANNEL_ID = "cellmesh_ble_mesh_channel"
        const val NOTIF_ID = 4103

        const val ACTION_START = "com.example.action.START_BLE_MESH"
        const val ACTION_STOP = "com.example.action.STOP_BLE_MESH"
        const val ACTION_REFRESH_BEACON = "com.example.action.REFRESH_BLE_BEACON"
        const val ACTION_BROADCAST_ALERT = "com.example.action.BROADCAST_BLE_ALERT"

        const val EXTRA_CALLER_ID = "extra_caller_id"
        const val EXTRA_TOWER_KEY = "extra_tower_key"
        const val EXTRA_SIGNAL_TYPE = "extra_signal_type"
        const val EXTRA_PACKET_ID = "extra_packet_id"
        const val EXTRA_TARGET_CALLER_ID = "extra_target_caller_id"

        private const val MAINTENANCE_INTERVAL_MS = 30_000L
        private const val STALE_PEER_AGE_MS = 10L * 60L * 1000L

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _stats = MutableStateFlow(BleServiceStats())
        val stats: StateFlow<BleServiceStats> = _stats.asStateFlow()

        private val _lastAlertBroadcastSucceeded = MutableStateFlow(false)
        val lastAlertBroadcastSucceeded: StateFlow<Boolean> = _lastAlertBroadcastSucceeded.asStateFlow()
    }
}
