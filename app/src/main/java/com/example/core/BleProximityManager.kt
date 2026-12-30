package com.example.core

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelUuid
import androidx.core.content.ContextCompat
import com.example.data.NearbyPeerEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.charset.StandardCharsets
import java.util.UUID

enum class BleStatus {
    IDLE,
    SCANNING,
    ADVERTISING,
    ACTIVE_BRIDGE,
    BLUETOOTH_OFF,
    UNAVAILABLE,
    PERMISSION_REQUIRED,
    ERROR
}

class BleProximityManager(
    context: Context,
    private val onPeersDiscovered: (List<NearbyPeerEntity>) -> Unit,
    private val onSignalAlertReceived: (IncomingSignalAlert) -> Unit = {}
) {
    private val bluetoothManager =
        context.applicationContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? = bluetoothManager?.adapter
    private val appContext = context.applicationContext

    private val _status = MutableStateFlow(evaluateInitialStatus())
    val status: StateFlow<BleStatus> = _status.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isScanningState = MutableStateFlow(false)
    val isScanningState: StateFlow<Boolean> = _isScanningState.asStateFlow()

    private val _isAdvertisingState = MutableStateFlow(false)
    val isAdvertisingState: StateFlow<Boolean> = _isAdvertisingState.asStateFlow()

    private var isScanning = false
    private var isAdvertising = false
    private var currentTowerKey = "NO-CELL"
    private var localDeviceSignature = ""
    private var lastFlushAtMs = 0L
    private var lastPeerCount = 0

    private val peerBuffer = LinkedHashMap<String, NearbyPeerEntity>()

    private val alertAdvertiseCallback = object : AdvertiseCallback() {
        override fun onStartSuccess(settingsInEffect: AdvertiseSettings?) {
            // Burst broadcast active
        }

        override fun onStartFailure(errorCode: Int) {
            _statusMessage.value = "BLE signal burst failed ($errorCode)"
        }
    }

    private val scanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val address = device.address ?: return
            val record = result.scanRecord

            // Check for incoming Ring / SOS / Ping alert beacon first
            val alertBytes = record?.getServiceData(CELLMESH_ALERT_PARCEL_UUID)
            if (alertBytes != null) {
                val decoded = String(alertBytes, StandardCharsets.UTF_8)
                val parsedAlert = decodeAlertBeacon(decoded, localDeviceSignature, currentTowerKey)
                if (parsedAlert != null) {
                    onSignalAlertReceived(parsedAlert)
                }
            }

            val serviceData = record?.getServiceData(CELLMESH_PARCEL_UUID)
            val isSameApp = serviceData != null || alertBytes != null ||
                (record?.serviceUuids?.contains(CELLMESH_PARCEL_UUID) == true)

            var displayName = try {
                record?.deviceName ?: device.name ?: "BLE-${address.takeLast(5)}"
            } catch (_: SecurityException) {
                "BLE-${address.takeLast(5)}"
            }

            var peerTowerKey = "UNKNOWN"
            if (serviceData != null) {
                val decoded = String(serviceData, StandardCharsets.UTF_8)
                val beacon = decodePeerBeacon(decoded)
                if (beacon != null) {
                    if (beacon.callerId.isNotBlank()) displayName = beacon.callerId
                    if (beacon.towerHash.isNotBlank()) peerTowerKey = beacon.towerHash
                }
            }

            val sameTower = currentTowerKey != "NO-CELL" &&
                peerTowerKey != "UNKNOWN" &&
                peerTowerKey == shortTowerHash(currentTowerKey)

            val isNewPeer = !peerBuffer.containsKey(address)
            val peer = NearbyPeerEntity(
                address = address,
                displayName = displayName,
                rssi = result.rssi,
                matchedTowerKey = if (sameTower) currentTowerKey else peerTowerKey,
                isSameApp = isSameApp,
                isSameTower = sameTower,
                lastSeen = System.currentTimeMillis(),
                isSandbox = false
            )
            peerBuffer[address] = peer

            val now = System.currentTimeMillis()
            val shouldFlush = isNewPeer ||
                peerBuffer.size != lastPeerCount ||
                (now - lastFlushAtMs) >= MIN_FLUSH_INTERVAL_MS
            if (shouldFlush) {
                lastFlushAtMs = now
                lastPeerCount = peerBuffer.size
                onPeersDiscovered(peerBuffer.values.toList())
            }
        }

        override fun onScanFailed(errorCode: Int) {
            isScanning = false
            _statusMessage.value = "BLE scan error ($errorCode)"
            updateStatus()
        }
    }

    private val advertiseCallback = object : AdvertiseCallback() {
        override fun onStartSuccess(settingsInEffect: AdvertiseSettings?) {
            isAdvertising = true
            _statusMessage.value = null
            updateStatus()
        }

        override fun onStartFailure(errorCode: Int) {
            isAdvertising = false
            _statusMessage.value = "BLE beacon error ($errorCode)"
            updateStatus()
        }
    }

    fun hasBlePermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.BLUETOOTH_SCAN) ==
                PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(appContext, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(appContext, Manifest.permission.BLUETOOTH_ADVERTISE) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        }
    }

    private fun evaluateInitialStatus(): BleStatus {
        val bt = adapter ?: return BleStatus.UNAVAILABLE
        if (!hasBlePermissions()) return BleStatus.PERMISSION_REQUIRED
        val enabled = runCatching { bt.isEnabled }.getOrDefault(false)
        if (!enabled) return BleStatus.BLUETOOTH_OFF
        return BleStatus.IDLE
    }

    fun refreshState() {
        if (!isScanning && !isAdvertising) {
            _status.value = evaluateInitialStatus()
        }
    }

    @SuppressLint("MissingPermission")
    fun startBridge(deviceSignature: String, activeTowerKey: String) {
        currentTowerKey = activeTowerKey
        localDeviceSignature = deviceSignature
        if (adapter == null) {
            _status.value = BleStatus.UNAVAILABLE
            return
        }
        if (!hasBlePermissions()) {
            _status.value = BleStatus.PERMISSION_REQUIRED
            return
        }
        if (!adapter.isEnabled) {
            _status.value = BleStatus.BLUETOOTH_OFF
            return
        }

        // Start BLE Scan
        try {
            val scanner = adapter.bluetoothLeScanner
            if (scanner != null && !isScanning) {
                val settings = ScanSettings.Builder()
                    .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                    .build()
                scanner.startScan(null, settings, scanCallback)
                isScanning = true
            }
        } catch (e: Exception) {
            _statusMessage.value = e.localizedMessage
            isScanning = false
        }

        // Start BLE Advertising beacon with device signature + short tower hash
        startPeerAdvertising(deviceSignature, activeTowerKey)
        updateStatus()
    }

    @SuppressLint("MissingPermission")
    private fun startPeerAdvertising(deviceSignature: String, activeTowerKey: String) {
        val adapterRef = adapter ?: return
        if (!hasBlePermissions() || !adapterRef.isEnabled) return
        try {
            val advertiser = adapterRef.bluetoothLeAdvertiser
            if (advertiser != null && !isAdvertising) {
                val beaconPayload = encodePeerBeacon(deviceSignature, activeTowerKey)
                    .toByteArray(StandardCharsets.UTF_8)
                val settings = AdvertiseSettings.Builder()
                    .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_BALANCED)
                    .setConnectable(false)
                    .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_MEDIUM)
                    .build()
                val data = AdvertiseData.Builder()
                    .setIncludeDeviceName(false)
                    .addServiceUuid(CELLMESH_PARCEL_UUID)
                    .addServiceData(CELLMESH_PARCEL_UUID, beaconPayload)
                    .build()
                advertiser.startAdvertising(settings, data, advertiseCallback)
            }
        } catch (e: Exception) {
            _statusMessage.value = e.localizedMessage
            isAdvertising = false
        }
    }

    /**
     * Updates the advertised Virtual Caller ID / active Cell Tower hash on the fly.
     */
    @SuppressLint("MissingPermission")
    fun updateContext(deviceSignature: String, activeTowerKey: String) {
        val changed = (deviceSignature.isNotBlank() && deviceSignature != localDeviceSignature) ||
            (activeTowerKey.isNotBlank() && activeTowerKey != currentTowerKey)
        if (deviceSignature.isNotBlank()) localDeviceSignature = deviceSignature
        if (activeTowerKey.isNotBlank()) currentTowerKey = activeTowerKey
        if (changed && isAdvertising && hasBlePermissions() && adapter?.isEnabled == true) {
            try {
                adapter?.bluetoothLeAdvertiser?.stopAdvertising(advertiseCallback)
            } catch (_: Exception) {
            }
            isAdvertising = false
            startPeerAdvertising(localDeviceSignature, currentTowerKey)
            updateStatus()
        }
    }

    fun onAdapterStateChanged(isEnabled: Boolean) {
        if (!isEnabled) {
            isScanning = false
            isAdvertising = false
            _statusMessage.value = "Bluetooth turned off"
            updateStatus()
        } else {
            _statusMessage.value = null
            if (localDeviceSignature.isNotBlank()) {
                startBridge(localDeviceSignature, currentTowerKey)
            } else {
                refreshState()
            }
        }
    }

    fun snapshotPeers(): List<NearbyPeerEntity> = peerBuffer.values.toList()

    fun pruneStaleBuffer(maxAgeMs: Long): List<NearbyPeerEntity> {
        val cutoff = System.currentTimeMillis() - maxAgeMs
        val removed = peerBuffer.entries.removeAll { it.value.lastSeen < cutoff }
        if (removed) {
            lastPeerCount = peerBuffer.size
        }
        return peerBuffer.values.toList()
    }

    /**
     * Broadcasts a compact Ring / SOS / Ping alert beacon over BLE advertising
     * so nearby CellMesh phones ring immediately with zero internet or SIM card.
     */
    @SuppressLint("MissingPermission")
    fun broadcastAlertSignal(
        deviceSignature: String,
        activeTowerKey: String,
        signalType: SignalType,
        packetId: String,
        targetCallerId: String = "BROADCAST"
    ): Boolean {
        localDeviceSignature = deviceSignature
        currentTowerKey = activeTowerKey
        if (adapter == null || !hasBlePermissions() || !adapter.isEnabled) return false
        val advertiser = adapter.bluetoothLeAdvertiser ?: return false
        return try {
            val payload = encodeAlertBeacon(signalType, deviceSignature, activeTowerKey, packetId, targetCallerId)
                .toByteArray(StandardCharsets.UTF_8)
            val settings = AdvertiseSettings.Builder()
                .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
                .setConnectable(false)
                .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
                .setTimeout(10_000)
                .build()
            val data = AdvertiseData.Builder()
                .setIncludeDeviceName(false)
                .addServiceData(CELLMESH_ALERT_PARCEL_UUID, payload)
                .build()
            advertiser.stopAdvertising(alertAdvertiseCallback)
            advertiser.startAdvertising(settings, data, alertAdvertiseCallback)
            true
        } catch (_: Exception) {
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun stopAlertBroadcast() {
        try {
            if (hasBlePermissions()) {
                adapter?.bluetoothLeAdvertiser?.stopAdvertising(alertAdvertiseCallback)
            }
        } catch (_: Exception) {
        }
    }

    @SuppressLint("MissingPermission")
    fun stopBridge() {
        stopAlertBroadcast()
        try {
            if (isScanning && hasBlePermissions()) {
                adapter?.bluetoothLeScanner?.stopScan(scanCallback)
            }
        } catch (_: Exception) {
        }
        try {
            if (isAdvertising && hasBlePermissions()) {
                adapter?.bluetoothLeAdvertiser?.stopAdvertising(advertiseCallback)
            }
        } catch (_: Exception) {
        }
        isScanning = false
        isAdvertising = false
        updateStatus()
    }

    private fun updateStatus() {
        _isScanningState.value = isScanning
        _isAdvertisingState.value = isAdvertising
        _status.value = when {
            adapter == null -> BleStatus.UNAVAILABLE
            !hasBlePermissions() -> BleStatus.PERMISSION_REQUIRED
            !adapter.isEnabled -> BleStatus.BLUETOOTH_OFF
            isScanning && isAdvertising -> BleStatus.ACTIVE_BRIDGE
            isScanning -> BleStatus.SCANNING
            isAdvertising -> BleStatus.ADVERTISING
            !_statusMessage.value.isNullOrBlank() -> BleStatus.ERROR
            else -> BleStatus.IDLE
        }
    }

    data class PeerBeaconPayload(
        val callerId: String,
        val towerHash: String
    )

    companion object {
        val CELLMESH_UUID: UUID = UUID.fromString("0000c311-0000-1000-8000-00805f9b34fb")
        val CELLMESH_PARCEL_UUID = ParcelUuid(CELLMESH_UUID)

        val CELLMESH_ALERT_UUID: UUID = UUID.fromString("0000c312-0000-1000-8000-00805f9b34fb")
        val CELLMESH_ALERT_PARCEL_UUID = ParcelUuid(CELLMESH_ALERT_UUID)

        private const val MIN_FLUSH_INTERVAL_MS = 1_500L

        fun shortTowerHash(towerKey: String): String {
            return if (towerKey.isBlank() || towerKey == "NO-CELL") "NONE"
            else Integer.toHexString(towerKey.hashCode()).uppercase().take(6)
        }

        fun shortIdHash(id: String): String {
            return if (id.isBlank() || id.equals("BROADCAST", ignoreCase = true)) "*"
            else Integer.toHexString(id.trim().uppercase().hashCode()).uppercase().take(4)
        }

        /**
         * Encodes a compact peer discovery beacon payload (<= 17 bytes UTF-8) for legacy BLE advertising.
         */
        fun encodePeerBeacon(callerId: String, towerKey: String): String {
            val cleanId = callerId.trim().replace("|", "").take(10).ifBlank { "CELLMESH" }
            return "$cleanId|${shortTowerHash(towerKey)}"
        }

        /**
         * Decodes a CellMesh peer discovery beacon payload advertised over CELLMESH_PARCEL_UUID.
         */
        fun decodePeerBeacon(payload: String): PeerBeaconPayload? {
            if (payload.isBlank()) return null
            val parts = payload.split("|")
            val callerId = parts.getOrNull(0)?.trim().orEmpty()
            if (callerId.isBlank()) return null
            val towerHash = parts.getOrNull(1)?.trim().orEmpty().ifBlank { "UNKNOWN" }
            return PeerBeaconPayload(callerId = callerId, towerHash = towerHash)
        }

        fun encodeAlertBeacon(
            signalType: SignalType,
            deviceSignature: String,
            towerKey: String,
            packetId: String,
            targetCallerId: String = "BROADCAST"
        ): String {
            val code = when (signalType) {
                SignalType.SOS -> "S"
                SignalType.PING -> "P"
                SignalType.RING -> "R"
            }
            val sig = deviceSignature.take(6)
            val hash = shortTowerHash(towerKey).take(4)
            val nonce = packetId.takeLast(4)
            val targetHash = shortIdHash(targetCallerId)
            return if (targetHash == "*") "$code|$sig|$hash|$nonce"
            else "$code|$sig|$hash|$nonce|$targetHash"
        }

        fun decodeAlertBeacon(
            payload: String,
            myDeviceSignature: String,
            myTowerKey: String
        ): IncomingSignalAlert? {
            val parts = payload.split("|")
            if (parts.size < 4) return null
            val type = when (parts[0]) {
                "S" -> SignalType.SOS
                "P" -> SignalType.PING
                "R" -> SignalType.RING
                else -> return null
            }
            val sender = parts[1].takeIf { it.isNotBlank() } ?: return null
            if (myDeviceSignature.isNotBlank() &&
                sender.equals(myDeviceSignature.take(6), ignoreCase = true)
            ) return null

            val targetHash = parts.getOrNull(4) ?: "*"
            if (targetHash != "*" && myDeviceSignature.isNotBlank() &&
                targetHash != shortIdHash(myDeviceSignature)
            ) {
                return null
            }

            val towerHash = parts[2]
            val nonce = parts[3].takeIf { it.isNotBlank() } ?: return null
            val sameTower = myTowerKey != "NO-CELL" &&
                towerHash != "NONE" &&
                towerHash == shortTowerHash(myTowerKey).take(4)
            return IncomingSignalAlert(
                packetId = "BLE-$sender-$nonce",
                senderSignature = sender,
                signalType = type,
                transport = "BLE P2P",
                towerKey = if (sameTower) myTowerKey else towerHash,
                isSameTower = sameTower,
                note = "",
                targetCallerId = if (targetHash == "*") "BROADCAST" else myDeviceSignature
            )
        }
    }
}
