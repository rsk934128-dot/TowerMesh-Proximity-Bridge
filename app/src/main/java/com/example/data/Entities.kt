package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object SyncStatus {
    const val PENDING = "PENDING"
    const val SYNCED = "SYNCED"
    const val FAILED = "FAILED"
}

object MessageStatus {
    const val QUEUED_OFFLINE = "QUEUED_OFFLINE"
    const val RELAYED_BLE = "RELAYED_BLE"
    const val SYNCED_CLOUD = "SYNCED_CLOUD"
    const val FAILED = "FAILED"
}

object TransportMode {
    const val AUTO_HYBRID = "AUTO_HYBRID"
    const val BLE_P2P = "BLE_P2P"
    const val CELL_MATCH = "CELL_MATCH"
    const val CLOUD_SYNC = "CLOUD_SYNC"
}

@Entity(
    tableName = "cell_tower_logs",
    indices = [
        Index(value = ["syncStatus"]),
        Index(value = ["timestamp"]),
        Index(value = ["cellId"]),
        Index(value = ["mcc", "mnc", "lacOrTac", "cellId"]),
        Index(value = ["isSandbox"])
    ]
)
data class CellTowerLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mcc: String,
    val mnc: String,
    val lacOrTac: String,
    val cellId: String,
    val pci: String,
    val radioType: String,
    val dbm: Int,
    val signalLevel: Int, // 0..4
    val isRegistered: Boolean,
    val operatorName: String,
    val deviceSignature: String,
    val matchedPeerCount: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val syncStatus: String = SyncStatus.PENDING,
    val retryCount: Int = 0,
    val lastSyncAttemptAt: Long? = null,
    val syncedAt: Long? = null,
    val isSandbox: Boolean = false
) {
    val towerKey: String get() = "$mcc-$mnc-$lacOrTac-$cellId"
}

@Entity(
    tableName = "mesh_messages",
    indices = [
        Index(value = ["packetId"], unique = true),
        Index(value = ["status"]),
        Index(value = ["timestamp"]),
        Index(value = ["targetTowerKey"]),
        Index(value = ["expiresAt"]),
        Index(value = ["isSandbox"])
    ]
)
data class MeshMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packetId: String,
    val senderSignature: String,
    val targetPeerName: String, // "BROADCAST" or specific peer
    val targetTowerKey: String,
    val payload: String,
    val transportMode: String = TransportMode.AUTO_HYBRID,
    val status: String = MessageStatus.QUEUED_OFFLINE,
    val hopCount: Int = 0,
    val retryCount: Int = 0,
    val lastRetryAt: Long? = null,
    val syncedAt: Long? = null,
    val expiresAt: Long = System.currentTimeMillis() + DEFAULT_TTL_MS,
    val timestamp: Long = System.currentTimeMillis(),
    val isIncoming: Boolean = false,
    val isSandbox: Boolean = false
) {
    companion object {
        const val DEFAULT_TTL_MS: Long = 7L * 24L * 60L * 60L * 1000L // 7 days
    }
}

@Entity(
    tableName = "nearby_peers",
    indices = [
        Index(value = ["matchedTowerKey"]),
        Index(value = ["lastSeen"]),
        Index(value = ["isSameTower"]),
        Index(value = ["isSandbox"])
    ]
)
data class NearbyPeerEntity(
    @PrimaryKey val address: String,
    val displayName: String,
    val rssi: Int,
    val matchedTowerKey: String,
    val isSameApp: Boolean,
    val isSameTower: Boolean,
    val lastSeen: Long = System.currentTimeMillis(),
    val isSandbox: Boolean = false
)

@Entity(
    tableName = "sync_events",
    indices = [
        Index(value = ["timestamp"]),
        Index(value = ["eventType"])
    ]
)
data class SyncEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eventType: String, // ONLINE, OFFLINE, SYNC_OK, SYNC_FAIL, BLE_RELAY, SERVICE_START, SERVICE_STOP, SCAN
    val summary: String,
    val detail: String,
    val recordCount: Int = 0,
    val isSuccess: Boolean = true,
    val timestamp: Long = System.currentTimeMillis()
)

data class SyncQueueSummary(
    val pendingTowers: Int = 0,
    val failedTowers: Int = 0,
    val pendingMessages: Int = 0,
    val failedMessages: Int = 0
) {
    val totalPending: Int get() = pendingTowers + pendingMessages
}
