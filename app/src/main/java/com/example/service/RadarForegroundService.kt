package com.example.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.telephony.CellInfo
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.core.CellScanStatus
import com.example.core.CellTowerScanner
import com.example.core.NetworkMonitor
import com.example.data.CellMeshDatabase
import com.example.data.CellMeshRepository
import com.example.data.CellTowerLogEntity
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
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class ServiceTelemetryStats(
    val isRunning: Boolean = false,
    val loggedCount: Int = 0,
    val lastTowerSummary: String? = null,
    val lastScanStatus: CellScanStatus? = null,
    val lastUpdatedAt: Long? = null
)

class RadarForegroundService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var scanJob: Job? = null
    private var isStopping = false

    private lateinit var scanner: CellTowerScanner
    private lateinit var networkMonitor: NetworkMonitor
    private lateinit var repository: CellMeshRepository
    private lateinit var prefs: RadarPreferences
    private var telephonyManager: TelephonyManager? = null

    private var telephonyCallback: TelephonyCallback? = null
    @Suppress("DEPRECATION")
    private var legacyPhoneListener: PhoneStateListener? = null
    private var lastLoggedSignature: String? = null
    private var lastLoggedAtMs: Long = 0L

    override fun onCreate() {
        super.onCreate()
        scanner = CellTowerScanner(this)
        networkMonitor = NetworkMonitor(this)
        repository = CellMeshRepository(CellMeshDatabase.getInstance(this))
        prefs = RadarPreferences(this)
        telephonyManager = getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopRadar()
            return START_NOT_STICKY
        }

        isStopping = false
        val notification = buildNotification(
            title = getString(R.string.app_name),
            body = "Radar active • Listening to TelephonyManager"
        )
        startForegroundSafely(notification)
        _isRunning.value = true
        _stats.value = _stats.value.copy(isRunning = true)

        if (scanJob == null) {
            registerLiveCellListener()
            serviceScope.launch {
                repository.pruneExpiredAndStale()
                repository.logEvent(
                    type = "SERVICE_START",
                    summary = "Foreground Radar Started",
                    detail = "TelephonyManager live listener & periodic Room DB logging active"
                )
            }
            scanJob = serviceScope.launch {
                while (isActive) {
                    val settings = prefs.settings.value
                    val result = scanner.scanFresh(settings.deviceSignature)
                    if (result.status == CellScanStatus.OK && result.towers.isNotEmpty()) {
                        persistTowersIfChanged(result.towers.take(MAX_TOWERS_PER_SNAPSHOT), force = true)
                    } else {
                        _stats.value = _stats.value.copy(
                            lastScanStatus = result.status,
                            lastUpdatedAt = System.currentTimeMillis()
                        )
                    }
                    updateNotification(
                        status = result.status,
                        towerCount = result.towers.size,
                        intervalSeconds = settings.scanIntervalSeconds
                    )
                    delay(settings.scanIntervalSeconds * 1000L)
                }
            }
        }
        return START_STICKY
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    private fun registerLiveCellListener() {
        val tm = telephonyManager ?: return
        if (!scanner.hasLocationPermission()) return

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val callback = CellInfoTelephonyCallback { cellInfos ->
                    val mapped = scanner.mapCellInfoList(cellInfos, prefs.settings.value.deviceSignature)
                    if (mapped.isNotEmpty()) {
                        serviceScope.launch {
                            persistTowersIfChanged(mapped.take(MAX_TOWERS_PER_SNAPSHOT), force = false)
                        }
                    }
                }
                tm.registerTelephonyCallback(ContextCompat.getMainExecutor(this), callback)
                telephonyCallback = callback
            } else {
                val listener = object : PhoneStateListener() {
                    override fun onCellInfoChanged(cellInfo: MutableList<CellInfo>?) {
                        val mapped = scanner.mapCellInfoList(cellInfo, prefs.settings.value.deviceSignature)
                        if (mapped.isNotEmpty()) {
                            serviceScope.launch {
                                persistTowersIfChanged(mapped.take(MAX_TOWERS_PER_SNAPSHOT), force = false)
                            }
                        }
                    }
                }
                tm.listen(listener, PhoneStateListener.LISTEN_CELL_INFO)
                legacyPhoneListener = listener
            }
        } catch (_: SecurityException) {
            // Permission revoked mid-session; polling loop reports status gracefully
        } catch (_: Exception) {
            // Device radio does not support callback push
        }
    }

    @Suppress("DEPRECATION")
    private fun unregisterLiveCellListener() {
        val tm = telephonyManager ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                telephonyCallback?.let { tm.unregisterTelephonyCallback(it) }
                telephonyCallback = null
            } else {
                legacyPhoneListener?.let { tm.listen(it, PhoneStateListener.LISTEN_NONE) }
                legacyPhoneListener = null
            }
        } catch (_: Exception) {
            // Safe cleanup
        }
    }

    private suspend fun persistTowersIfChanged(towers: List<CellTowerLogEntity>, force: Boolean) {
        val primary = towers.firstOrNull() ?: return
        val signature = towers.joinToString(";") { "${it.towerKey}:${it.dbm / 4}" }
        val now = System.currentTimeMillis()
        val recentlyLoggedSame = signature == lastLoggedSignature && (now - lastLoggedAtMs) < MIN_CALLBACK_GAP_MS
        if (!force && recentlyLoggedSame) return

        repository.insertTowerLogs(towers)
        lastLoggedSignature = signature
        lastLoggedAtMs = now

        val summary = "${primary.radioType} CI ${primary.cellId} (${primary.dbm} dBm)"
        val updated = _stats.value.copy(
            isRunning = true,
            loggedCount = _stats.value.loggedCount + towers.size,
            lastTowerSummary = summary,
            lastScanStatus = CellScanStatus.OK,
            lastUpdatedAt = now
        )
        _stats.value = updated
        updateNotification(
            status = CellScanStatus.OK,
            towerCount = towers.size,
            intervalSeconds = prefs.settings.value.scanIntervalSeconds
        )
    }

    private fun updateNotification(status: CellScanStatus, towerCount: Int, intervalSeconds: Int) {
        val net = networkMonitor.readCurrentStatus()
        val modeLabel = if (net.isOnline) "Online" else "Offline Store-and-Forward"
        val body = if (towerCount > 0) {
            "Tracking $towerCount tower(s) • Logged ${_stats.value.loggedCount} • ${intervalSeconds}s"
        } else {
            "Standing by (${status.name.lowercase().replace('_', ' ')})"
        }
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID, buildNotification("CellMesh • $modeLabel", body))
    }

    private fun startForegroundSafely(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val type = if (
                scanner.hasLocationPermission() &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
            ) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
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

    private fun stopRadar() {
        if (isStopping) return
        isStopping = true
        unregisterLiveCellListener()
        scanJob?.cancel()
        scanJob = null
        _isRunning.value = false
        _stats.value = _stats.value.copy(isRunning = false)

        // Commit stop audit event before terminating serviceScope in onDestroy()
        serviceScope.launch {
            try {
                repository.logEvent(
                    type = "SERVICE_STOP",
                    summary = "Foreground Radar Stopped",
                    detail = "Session logged ${_stats.value.loggedCount} tower snapshot(s)"
                )
            } finally {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    override fun onDestroy() {
        unregisterLiveCellListener()
        scanJob?.cancel()
        _isRunning.value = false
        _stats.value = _stats.value.copy(isRunning = false)
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_desc)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(title: String, body: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, RadarForegroundService::class.java).apply { action = ACTION_STOP },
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

    @RequiresApi(Build.VERSION_CODES.S)
    private class CellInfoTelephonyCallback(
        private val onUpdate: (List<CellInfo>) -> Unit
    ) : TelephonyCallback(), TelephonyCallback.CellInfoListener {
        override fun onCellInfoChanged(cellInfo: MutableList<CellInfo>) {
            onUpdate(cellInfo)
        }
    }

    companion object {
        const val CHANNEL_ID = "cellmesh_radar_channel"
        const val NOTIF_ID = 4102
        const val ACTION_START = "com.example.action.START_RADAR"
        const val ACTION_STOP = "com.example.action.STOP_RADAR"

        private const val MAX_TOWERS_PER_SNAPSHOT = 6
        private const val MIN_CALLBACK_GAP_MS = 8_000L

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _stats = MutableStateFlow(ServiceTelemetryStats())
        val stats: StateFlow<ServiceTelemetryStats> = _stats.asStateFlow()
    }
}
