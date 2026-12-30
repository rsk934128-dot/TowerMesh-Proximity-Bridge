package com.example.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.nio.charset.StandardCharsets

data class LanNetworkInfo(
    val isAvailable: Boolean = false,
    val isHotspotInterface: Boolean = false,
    val interfaceName: String = "—",
    val localIp: String = "—"
)

data class LanPeerBeacon(
    val callerId: String,
    val virtualNodeId: String,
    val towerKey: String,
    val serviceState: String = EmergencyServiceState.UNKNOWN.code,
    val signalDbm: Int? = null,
    val sourceIp: String = "—",
    val lastSeenAt: Long = System.currentTimeMillis(),
    val isAuthVerified: Boolean = false
)

data class PeerAckPacket(
    val refPacketId: String,
    val responderCallerId: String,
    val targetCallerId: String,
    val origTs: Long,
    val ackTs: Long,
    val signalDbm: Int? = null,
    val sourceIp: String = "—"
)

enum class PeerLockAction(val code: String) {
    LOCK("LOCK"),
    UNLOCK("UNLOCK");

    companion object {
        fun fromCode(code: String?): PeerLockAction? = when (code?.trim()?.uppercase()) {
            "LOCK" -> LOCK
            "UNLOCK" -> UNLOCK
            else -> null
        }
    }
}

data class PeerLockCommand(
    val packetId: String,
    val senderCallerId: String,
    val targetCallerId: String,
    val action: PeerLockAction,
    val deviceSig: String,
    val timestamp: Long,
    val sourceIp: String = "—"
)

enum class PingAckStatus {
    WAITING,
    ACKED,
    TIMEOUT
}

data class PingAckResult(
    val packetId: String,
    val targetCallerId: String,
    val responderCallerId: String? = null,
    val rttMs: Long? = null,
    val status: PingAckStatus = PingAckStatus.WAITING,
    val sentAtMs: Long = System.currentTimeMillis(),
    val ackedAtMs: Long? = null
)

sealed class LanRouteResult {
    data class Deliver(val alert: IncomingSignalAlert, val hops: Int) : LanRouteResult()
    data class Forward(
        val packetId: String,
        val senderCallerId: String,
        val targetCallerId: String,
        val towerKey: String,
        val signalType: SignalType,
        val note: String,
        val senderSignalDbm: Int?,
        val nextHopCount: Int
    ) : LanRouteResult()
    data object Ignore : LanRouteResult()
}

/**
 * Zero-internet Wi-Fi / Mobile Hotspot UDP broadcast transport with identifier-based
 * multi-hop relaying. Priority order for Net-Off delivery:
 * 1) Hotspot / Wi-Fi LAN broadcast
 * 2) BLE P2P beacon fallback
 * 3) Intermediate peer auto-relay (matched by Virtual Caller ID, capped at MAX_HOPS)
 */
class LocalLanSignalTransport(
    private val port: Int = DEFAULT_PORT,
    private val onPeerBeacon: (LanPeerBeacon) -> Unit = {},
    private val onAckReceived: (PeerAckPacket) -> Unit = {},
    private val onLockCommandReceived: (PeerLockCommand) -> Unit = {},
    private val onRouteResult: (LanRouteResult) -> Unit
) {
    private var listenJob: Job? = null
    private var socket: DatagramSocket? = null
    private val peerRoster = LinkedHashMap<String, LanPeerBeacon>()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _lanInfo = MutableStateFlow(detectLanNetworkInfo())
    val lanInfo: StateFlow<LanNetworkInfo> = _lanInfo.asStateFlow()

    private val _detectedPeers = MutableStateFlow<List<LanPeerBeacon>>(emptyList())
    val detectedPeers: StateFlow<List<LanPeerBeacon>> = _detectedPeers.asStateFlow()

    fun refreshLanInfo(): LanNetworkInfo {
        val info = detectLanNetworkInfo()
        _lanInfo.value = info
        return info
    }

    fun startListening(
        scope: CoroutineScope,
        myCallerId: () -> String,
        myActiveTowerKey: () -> String
    ) {
        if (listenJob?.isActive == true) return
        refreshLanInfo()
        listenJob = scope.launch(Dispatchers.IO) {
            try {
                val sock = DatagramSocket(null).apply {
                    reuseAddress = true
                    broadcast = true
                    bind(InetSocketAddress(port))
                }
                socket = sock
                _isListening.value = true

                val buffer = ByteArray(2048)
                while (isActive && !sock.isClosed) {
                    val packet = DatagramPacket(buffer, buffer.size)
                    sock.receive(packet)
                    val jsonText = String(packet.data, packet.offset, packet.length, StandardCharsets.UTF_8)
                    val callerId = myCallerId()
                    val srcIp = packet.address?.hostAddress ?: "—"
                    val ack = parseAckPacket(jsonText, callerId, srcIp)
                    if (ack != null) {
                        onAckReceived(ack)
                        continue
                    }
                    val lockCmd = parseLockCommand(jsonText, callerId, srcIp)
                    if (lockCmd != null) {
                        onLockCommandReceived(lockCmd)
                        continue
                    }
                    val hello = parsePeerHello(jsonText, callerId, srcIp)
                    if (hello != null) {
                        recordDiscoveredPeer(hello)
                        onPeerBeacon(hello)
                        continue
                    }
                    val route = routeIncomingPacket(jsonText, callerId, myActiveTowerKey())
                    if (route !is LanRouteResult.Ignore) {
                        onRouteResult(route)
                    }
                }
            } catch (_: Exception) {
                // Socket closed or port unavailable on device
            } finally {
                _isListening.value = false
                socket?.close()
                socket = null
            }
        }
    }

    fun stopListening() {
        listenJob?.cancel()
        listenJob = null
        try {
            socket?.close()
        } catch (_: Exception) {
        }
        socket = null
        _isListening.value = false
    }

    suspend fun broadcastSignal(
        packetId: String,
        senderCallerId: String,
        towerKey: String,
        signalType: SignalType,
        note: String,
        targetCallerId: String = "BROADCAST",
        senderSignalDbm: Int? = null,
        hops: Int = 0,
        deviceSig: String = "",
        nodeId: String = ""
    ): Boolean = withContext(Dispatchers.IO) {
        refreshLanInfo()
        val payload = serializeSignalPacket(
            packetId = packetId,
            senderCallerId = senderCallerId,
            towerKey = towerKey,
            signalType = signalType,
            note = note,
            targetCallerId = targetCallerId,
            senderSignalDbm = senderSignalDbm,
            hops = hops,
            deviceSig = deviceSig,
            nodeId = nodeId
        ).toByteArray(StandardCharsets.UTF_8)

        val targets = linkedSetOf(InetAddress.getByName("255.255.255.255"))
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces != null && interfaces.hasMoreElements()) {
                val ni = interfaces.nextElement()
                if (!ni.isUp || ni.isLoopback) continue
                for (addr in ni.interfaceAddresses) {
                    addr.broadcast?.let { targets.add(it) }
                }
            }
        } catch (_: Exception) {
        }

        var sentAny = false
        try {
            DatagramSocket().use { sendSocket ->
                sendSocket.broadcast = true
                for (target in targets) {
                    try {
                        sendSocket.send(DatagramPacket(payload, payload.size, target, port))
                        sentAny = true
                    } catch (_: Exception) {
                    }
                }
            }
        } catch (_: Exception) {
        }
        sentAny
    }

    private fun recordDiscoveredPeer(beacon: LanPeerBeacon) {
        synchronized(peerRoster) {
            val cutoff = System.currentTimeMillis() - PEER_STALE_MS
            peerRoster.entries.removeAll { it.value.lastSeenAt < cutoff }
            peerRoster[beacon.callerId.uppercase()] = beacon
            _detectedPeers.value = peerRoster.values.sortedByDescending { it.lastSeenAt }
        }
    }

    fun pruneStalePeers() {
        synchronized(peerRoster) {
            val cutoff = System.currentTimeMillis() - PEER_STALE_MS
            val removed = peerRoster.entries.removeAll { it.value.lastSeenAt < cutoff }
            if (removed) {
                _detectedPeers.value = peerRoster.values.sortedByDescending { it.lastSeenAt }
            }
        }
    }

    suspend fun broadcastPeerHello(
        callerId: String,
        virtualNodeId: String,
        towerKey: String,
        serviceState: EmergencyServiceState,
        signalDbm: Int? = null,
        deviceSig: String = ""
    ): Boolean = withContext(Dispatchers.IO) {
        refreshLanInfo()
        val payload = serializePeerHello(
            callerId = callerId,
            virtualNodeId = virtualNodeId,
            towerKey = towerKey,
            serviceState = serviceState,
            signalDbm = signalDbm,
            deviceSig = deviceSig
        ).toByteArray(StandardCharsets.UTF_8)
        sendUdpBroadcast(payload)
    }

    suspend fun broadcastAck(
        refPacketId: String,
        responderCallerId: String,
        targetCallerId: String,
        origTs: Long = 0L,
        signalDbm: Int? = null
    ): Boolean = withContext(Dispatchers.IO) {
        val payload = serializeAckPacket(
            refPacketId = refPacketId,
            responderCallerId = responderCallerId,
            targetCallerId = targetCallerId,
            origTs = origTs,
            signalDbm = signalDbm
        ).toByteArray(StandardCharsets.UTF_8)
        sendUdpBroadcast(payload)
    }

    suspend fun broadcastLockCommand(
        packetId: String,
        senderCallerId: String,
        targetCallerId: String,
        action: PeerLockAction,
        deviceSig: String
    ): Boolean = withContext(Dispatchers.IO) {
        refreshLanInfo()
        val payload = serializeLockCommand(
            packetId = packetId,
            senderCallerId = senderCallerId,
            targetCallerId = targetCallerId,
            action = action,
            deviceSig = deviceSig
        ).toByteArray(StandardCharsets.UTF_8)
        sendUdpBroadcast(payload)
    }

    private fun sendUdpBroadcast(payload: ByteArray): Boolean {
        val targets = linkedSetOf(InetAddress.getByName("255.255.255.255"))
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces != null && interfaces.hasMoreElements()) {
                val ni = interfaces.nextElement()
                if (!ni.isUp || ni.isLoopback) continue
                for (addr in ni.interfaceAddresses) {
                    addr.broadcast?.let { targets.add(it) }
                }
            }
        } catch (_: Exception) {
        }

        var sentAny = false
        try {
            DatagramSocket().use { sendSocket ->
                sendSocket.broadcast = true
                for (target in targets) {
                    try {
                        sendSocket.send(DatagramPacket(payload, payload.size, target, port))
                        sentAny = true
                    } catch (_: Exception) {
                    }
                }
            }
        } catch (_: Exception) {
        }
        return sentAny
    }

    companion object {
        const val DEFAULT_PORT = 49152
        const val MAX_HOPS = 3
        private const val PEER_STALE_MS = 60_000L

        fun serializePeerHello(
            callerId: String,
            virtualNodeId: String,
            towerKey: String,
            serviceState: EmergencyServiceState,
            signalDbm: Int? = null,
            deviceSig: String = ""
        ): String {
            val ts = System.currentTimeMillis()
            val cleanSig = deviceSig.trim()
            return JSONObject().apply {
                put("protocol", "cellmesh-hello-v1")
                put("callerId", callerId)
                put("nodeId", virtualNodeId)
                put("towerKey", towerKey)
                put("serviceState", serviceState.code)
                if (signalDbm != null) put("dbm", signalDbm)
                put("ts", ts)
                if (cleanSig.isNotBlank()) {
                    put("devSig", cleanSig)
                    val fields = "HELLO|$cleanSig|$callerId|$virtualNodeId|$towerKey|${serviceState.code}|$ts"
                    put("authTag", ImeiSecurityVault.computeOfflinePacketTag(fields))
                }
            }.toString()
        }

        fun parsePeerHello(
            jsonText: String,
            myCallerId: String,
            sourceIp: String = "—"
        ): LanPeerBeacon? {
            return try {
                val obj = JSONObject(jsonText)
                if (obj.optString("protocol") != "cellmesh-hello-v1") return null
                val callerId = obj.optString("callerId").trim().takeIf { it.isNotBlank() } ?: return null
                if (callerId.equals(myCallerId.trim(), ignoreCase = true)) return null
                val nodeId = obj.optString("nodeId", "—").ifBlank { "—" }
                val towerKey = obj.optString("towerKey", "NO-CELL").ifBlank { "NO-CELL" }
                val serviceState = obj.optString("serviceState", EmergencyServiceState.UNKNOWN.code)
                val authTag = obj.optString("authTag", "").trim()
                val devSig = obj.optString("devSig", "").trim()
                val ts = obj.optLong("ts", 0L)
                val verified = if (authTag.isNotBlank()) {
                    val fields = "HELLO|$devSig|$callerId|$nodeId|$towerKey|$serviceState|$ts"
                    if (!ImeiSecurityVault.verifyOfflinePacketTag(fields, authTag)) return null
                    true
                } else {
                    false
                }
                LanPeerBeacon(
                    callerId = callerId,
                    virtualNodeId = nodeId,
                    towerKey = towerKey,
                    serviceState = serviceState,
                    signalDbm = if (obj.has("dbm")) obj.optInt("dbm") else null,
                    sourceIp = sourceIp,
                    lastSeenAt = System.currentTimeMillis(),
                    isAuthVerified = verified
                )
            } catch (_: Exception) {
                null
            }
        }

        fun serializeAckPacket(
            refPacketId: String,
            responderCallerId: String,
            targetCallerId: String,
            origTs: Long = 0L,
            signalDbm: Int? = null
        ): String {
            return JSONObject().apply {
                put("protocol", "cellmesh-ack-v1")
                put("refPacketId", refPacketId)
                put("sender", responderCallerId)
                put("target", targetCallerId.trim().uppercase())
                put("origTs", origTs)
                put("ackTs", System.currentTimeMillis())
                if (signalDbm != null) put("dbm", signalDbm)
            }.toString()
        }

        fun parseAckPacket(
            jsonText: String,
            myCallerId: String,
            sourceIp: String = "—"
        ): PeerAckPacket? {
            return try {
                val obj = JSONObject(jsonText)
                if (obj.optString("protocol") != "cellmesh-ack-v1") return null
                val refPacketId = obj.optString("refPacketId").trim().takeIf { it.isNotBlank() } ?: return null
                val responder = obj.optString("sender").trim().takeIf { it.isNotBlank() } ?: return null
                if (responder.equals(myCallerId.trim(), ignoreCase = true)) return null
                val target = obj.optString("target").trim()
                if (target.isNotBlank() && !target.equals(myCallerId.trim(), ignoreCase = true)) return null
                PeerAckPacket(
                    refPacketId = refPacketId,
                    responderCallerId = responder,
                    targetCallerId = target,
                    origTs = obj.optLong("origTs", 0L),
                    ackTs = obj.optLong("ackTs", System.currentTimeMillis()),
                    signalDbm = if (obj.has("dbm")) obj.optInt("dbm") else null,
                    sourceIp = sourceIp
                )
            } catch (_: Exception) {
                null
            }
        }

        fun serializeLockCommand(
            packetId: String,
            senderCallerId: String,
            targetCallerId: String,
            action: PeerLockAction,
            deviceSig: String,
            ts: Long = System.currentTimeMillis()
        ): String {
            val cleanSender = senderCallerId.trim().uppercase()
            val cleanTarget = targetCallerId.trim().uppercase()
            val cleanSig = deviceSig.trim()
            val fields = "LOCK|$cleanSig|$packetId|$cleanSender|$cleanTarget|${action.code}|$ts"
            val authTag = ImeiSecurityVault.computeOfflinePacketTag(fields)
            return JSONObject().apply {
                put("protocol", "cellmesh-lock-v1")
                put("packetId", packetId)
                put("sender", cleanSender)
                put("target", cleanTarget)
                put("action", action.code)
                put("devSig", cleanSig)
                put("ts", ts)
                put("authTag", authTag)
            }.toString()
        }

        /**
         * Verifies a signed cross-device change-lock packet addressed strictly to this device.
         * Unsigned or tampered packets are always rejected.
         */
        fun parseLockCommand(
            jsonText: String,
            myCallerId: String,
            sourceIp: String = "—"
        ): PeerLockCommand? {
            return try {
                val obj = JSONObject(jsonText)
                if (obj.optString("protocol") != "cellmesh-lock-v1") return null
                val packetId = obj.optString("packetId").trim().takeIf { it.isNotBlank() } ?: return null
                val sender = obj.optString("sender").trim().uppercase().takeIf { it.isNotBlank() } ?: return null
                if (sender.equals(myCallerId.trim(), ignoreCase = true)) return null
                val target = obj.optString("target").trim().uppercase().takeIf { it.isNotBlank() } ?: return null
                if (!target.equals(myCallerId.trim(), ignoreCase = true)) return null
                val action = PeerLockAction.fromCode(obj.optString("action")) ?: return null
                val devSig = obj.optString("devSig").trim().takeIf { it.isNotBlank() } ?: return null
                val ts = obj.optLong("ts", 0L)
                val authTag = obj.optString("authTag").trim().takeIf { it.isNotBlank() } ?: return null
                val fields = "LOCK|$devSig|$packetId|$sender|$target|${action.code}|$ts"
                if (!ImeiSecurityVault.verifyOfflinePacketTag(fields, authTag)) return null
                PeerLockCommand(
                    packetId = packetId,
                    senderCallerId = sender,
                    targetCallerId = target,
                    action = action,
                    deviceSig = devSig,
                    timestamp = ts,
                    sourceIp = sourceIp
                )
            } catch (_: Exception) {
                null
            }
        }

        fun detectLanNetworkInfo(): LanNetworkInfo {
            return try {
                val interfaces = NetworkInterface.getNetworkInterfaces() ?: return LanNetworkInfo()
                var fallbackWifi: LanNetworkInfo? = null
                while (interfaces.hasMoreElements()) {
                    val ni = interfaces.nextElement()
                    if (!ni.isUp || ni.isLoopback) continue
                    val name = ni.name.lowercase()
                    val ipv4 = ni.inetAddresses.toList()
                        .filterIsInstance<Inet4Address>()
                        .firstOrNull { !it.isLoopbackAddress }
                        ?.hostAddress ?: continue
                    val isHotspot = name.startsWith("ap") ||
                        name.startsWith("swlan") ||
                        name.startsWith("wlan1") ||
                        name.startsWith("rndis") ||
                        ipv4.startsWith("192.168.43.") ||
                        ipv4.startsWith("192.168.49.")
                    if (isHotspot) {
                        return LanNetworkInfo(
                            isAvailable = true,
                            isHotspotInterface = true,
                            interfaceName = ni.name,
                            localIp = ipv4
                        )
                    }
                    if (fallbackWifi == null && (name.startsWith("wlan") || name.startsWith("eth"))) {
                        fallbackWifi = LanNetworkInfo(
                            isAvailable = true,
                            isHotspotInterface = false,
                            interfaceName = ni.name,
                            localIp = ipv4
                        )
                    }
                }
                fallbackWifi ?: LanNetworkInfo()
            } catch (_: Exception) {
                LanNetworkInfo()
            }
        }

        fun serializeSignalPacket(
            packetId: String,
            senderCallerId: String,
            towerKey: String,
            signalType: SignalType,
            note: String,
            targetCallerId: String = "BROADCAST",
            senderSignalDbm: Int? = null,
            hops: Int = 0,
            deviceSig: String = "",
            nodeId: String = ""
        ): String {
            val cleanTarget = targetCallerId.trim().uppercase().ifBlank { "BROADCAST" }
            val cleanNote = note.take(120)
            val ts = System.currentTimeMillis()
            val cleanSig = deviceSig.trim()
            val cleanNode = nodeId.trim()
            return JSONObject().apply {
                put("protocol", "cellmesh-signal-v1")
                put("packetId", packetId)
                put("sender", senderCallerId)
                put("target", cleanTarget)
                put("towerKey", towerKey)
                put("signalType", signalType.code)
                put("note", cleanNote)
                put("hops", hops)
                if (senderSignalDbm != null) put("dbm", senderSignalDbm)
                put("ts", ts)
                if (cleanSig.isNotBlank()) {
                    put("devSig", cleanSig)
                    put("nodeId", cleanNode)
                    val fields = "SIG|$cleanSig|$cleanNode|$packetId|$senderCallerId|$cleanTarget|$towerKey|${signalType.code}|$cleanNote|$ts"
                    put("authTag", ImeiSecurityVault.computeOfflinePacketTag(fields))
                }
            }.toString()
        }

        /**
         * Routes an incoming JSON packet using the target Virtual Caller ID:
         * - Self-echo or tampered authTag -> Ignore
         * - BROADCAST or matching myCallerId -> Deliver
         * - Different targetCallerId with hops < MAX_HOPS -> Forward (multi-hop relay)
         */
        fun routeIncomingPacket(
            jsonText: String,
            myCallerId: String,
            myTowerKey: String
        ): LanRouteResult {
            return try {
                val obj = JSONObject(jsonText)
                if (obj.optString("protocol") != "cellmesh-signal-v1") return LanRouteResult.Ignore
                val sender = obj.optString("sender").takeIf { it.isNotBlank() } ?: return LanRouteResult.Ignore
                if (sender.equals(myCallerId, ignoreCase = true)) return LanRouteResult.Ignore

                val packetId = obj.optString("packetId").takeIf { it.isNotBlank() } ?: return LanRouteResult.Ignore
                val target = obj.optString("target", "BROADCAST").trim().uppercase().ifBlank { "BROADCAST" }
                val peerTower = obj.optString("towerKey", "NO-CELL")
                val signalType = SignalType.fromCode(obj.optString("signalType"))
                val note = obj.optString("note", "")
                val hops = obj.optInt("hops", 0).coerceAtLeast(0)
                val dbm = if (obj.has("dbm")) obj.optInt("dbm") else null
                val authTag = obj.optString("authTag", "").trim()
                if (authTag.isNotBlank()) {
                    val devSig = obj.optString("devSig", "").trim()
                    val nodeId = obj.optString("nodeId", "").trim()
                    val ts = obj.optLong("ts", 0L)
                    val fields = "SIG|$devSig|$nodeId|$packetId|$sender|$target|$peerTower|${signalType.code}|$note|$ts"
                    if (!ImeiSecurityVault.verifyOfflinePacketTag(fields, authTag)) {
                        return LanRouteResult.Ignore
                    }
                }

                val isForMe = target == "BROADCAST" || target.equals(myCallerId.trim(), ignoreCase = true)
                if (isForMe) {
                    val sameTower = myTowerKey.isNotBlank() && myTowerKey != "NO-CELL" && peerTower == myTowerKey
                    LanRouteResult.Deliver(
                        alert = IncomingSignalAlert(
                            packetId = packetId,
                            senderSignature = sender,
                            signalType = signalType,
                            transport = if (hops > 0) "Hotspot Relay (Hop $hops)" else "Hotspot / LAN",
                            towerKey = peerTower,
                            isSameTower = sameTower,
                            note = note,
                            targetCallerId = target,
                            senderSignalDbm = dbm
                        ),
                        hops = hops
                    )
                } else if (hops < MAX_HOPS) {
                    LanRouteResult.Forward(
                        packetId = packetId,
                        senderCallerId = sender,
                        targetCallerId = target,
                        towerKey = peerTower,
                        signalType = signalType,
                        note = note,
                        senderSignalDbm = dbm,
                        nextHopCount = hops + 1
                    )
                } else {
                    LanRouteResult.Ignore
                }
            } catch (_: Exception) {
                LanRouteResult.Ignore
            }
        }

        /** Convenience wrapper returning the alert only when this device is the target recipient. */
        fun parseSignalPacket(
            jsonText: String,
            myCallerId: String,
            myTowerKey: String
        ): IncomingSignalAlert? {
            return (routeIncomingPacket(jsonText, myCallerId, myTowerKey) as? LanRouteResult.Deliver)?.alert
        }
    }
}
