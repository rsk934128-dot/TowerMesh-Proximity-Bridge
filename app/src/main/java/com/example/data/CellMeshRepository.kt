package com.example.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow

class CellMeshRepository(private val database: CellMeshDatabase) {
    private val towerDao = database.cellTowerTelemetryDao()
    private val messageDao = database.peerMessageDao()
    private val peerDao = database.nearbyPeerDao()
    private val auditDao = database.syncAuditDao()

    val towerLogs: Flow<List<CellTowerLogEntity>> = towerDao.observeTowerLogs()
    val pendingTowerCount: Flow<Int> = towerDao.observePendingCount()

    val meshMessages: Flow<List<MeshMessageEntity>> = messageDao.observeMessages()
    val pendingMessageCount: Flow<Int> = messageDao.observePendingCount()

    val nearbyPeers: Flow<List<NearbyPeerEntity>> = peerDao.observeNearbyPeers()
    val syncEvents: Flow<List<SyncEventEntity>> = auditDao.observeSyncEvents()
    val queueSummary: Flow<SyncQueueSummary> = auditDao.observeQueueSummary()

    fun observeTowerHistory(
        mcc: String,
        mnc: String,
        lacOrTac: String,
        cellId: String
    ): Flow<List<CellTowerLogEntity>> = towerDao.observeHistoryForTower(mcc, mnc, lacOrTac, cellId)

    fun observeSameTowerPeers(towerKey: String): Flow<List<NearbyPeerEntity>> =
        peerDao.observeSameTowerPeers(towerKey)

    val latestRegisteredTower: Flow<CellTowerLogEntity?> = towerDao.observeLatestRegistered()
    val totalTowerLogCount: Flow<Int> = towerDao.observeTotalCount()

    fun observeTowersByTimeRange(startTime: Long, endTime: Long): Flow<List<CellTowerLogEntity>> =
        towerDao.observeByTimeRange(startTime, endTime)

    fun observeAverageSignalDbm(cellId: String): Flow<Double?> =
        towerDao.observeAverageSignalDbm(cellId)

    suspend fun getPendingTowerLogs(maxRetries: Int = 5): List<CellTowerLogEntity> =
        towerDao.getRetryableTowerLogs(maxRetries = maxRetries)

    suspend fun insertTelemetry(entry: CellTowerLogEntity): Long =
        towerDao.insertTelemetry(entry)

    suspend fun insertTowerLogs(logs: List<CellTowerLogEntity>): List<Long> {
        if (logs.isEmpty()) return emptyList()
        return towerDao.insertTowerLogs(logs)
    }

    suspend fun deleteTowerLog(id: Long) = towerDao.deleteById(id)

    suspend fun clearSyncedTowerLogs() = towerDao.clearSynced()

    suspend fun clearSandboxData() {
        database.withTransaction {
            towerDao.clearSandbox()
            messageDao.clearSandbox()
            peerDao.clearSandbox()
        }
    }

    suspend fun getPendingMessages(maxRetries: Int = 5): List<MeshMessageEntity> =
        messageDao.getRetryableMessages(now = System.currentTimeMillis(), maxRetries = maxRetries)

    /**
     * Inserts a mesh message only if packetId is not already present (deduplication for BLE multi-hop).
     * Returns the inserted row ID, or -1L if the packet was already stored.
     */
    suspend fun insertMeshMessage(message: MeshMessageEntity): Long =
        messageDao.insertIfAbsent(message)

    suspend fun findMessageByPacketId(packetId: String): MeshMessageEntity? =
        messageDao.findByPacketId(packetId)

    suspend fun markMessageRelayed(id: Long) = messageDao.markRelayed(id)

    suspend fun deleteMessage(id: Long) = messageDao.deleteById(id)

    /**
     * Atomically marks a Store-and-Forward sync batch as synced or failed with retry counter bump.
     */
    suspend fun recordSyncBatchResult(
        towerIds: List<Long>,
        messageIds: List<Long>,
        success: Boolean,
        eventSummary: String,
        eventDetail: String
    ) {
        val now = System.currentTimeMillis()
        database.withTransaction {
            if (success) {
                if (towerIds.isNotEmpty()) towerDao.markSynced(towerIds, syncedAt = now)
                if (messageIds.isNotEmpty()) messageDao.markSynced(messageIds, syncedAt = now)
            } else {
                if (towerIds.isNotEmpty()) towerDao.markFailed(towerIds, attemptAt = now)
                if (messageIds.isNotEmpty()) messageDao.markFailed(messageIds, attemptAt = now)
            }
            auditDao.insertSyncEvent(
                SyncEventEntity(
                    eventType = if (success) "SYNC_OK" else "SYNC_FAIL",
                    summary = eventSummary,
                    detail = eventDetail,
                    recordCount = towerIds.size + messageIds.size,
                    isSuccess = success,
                    timestamp = now
                )
            )
        }
    }

    suspend fun upsertPeers(peers: List<NearbyPeerEntity>) {
        if (peers.isNotEmpty()) peerDao.upsertPeers(peers)
    }

    suspend fun pruneExpiredAndStale(
        stalePeerAgeMs: Long = 10 * 60 * 1000L,
        oldSyncedTowerAgeMs: Long = 14L * 24L * 60L * 60L * 1000L
    ) {
        val now = System.currentTimeMillis()
        database.withTransaction {
            messageDao.pruneExpiredUnsynced(now = now)
            peerDao.pruneStalePeers(cutoff = now - stalePeerAgeMs)
            towerDao.pruneOldSynced(cutoff = now - oldSyncedTowerAgeMs)
        }
    }

    suspend fun logEvent(
        type: String,
        summary: String,
        detail: String,
        recordCount: Int = 0,
        isSuccess: Boolean = true
    ) {
        auditDao.insertSyncEvent(
            SyncEventEntity(
                eventType = type,
                summary = summary,
                detail = detail,
                recordCount = recordCount,
                isSuccess = isSuccess
            )
        )
    }

    suspend fun clearSyncEvents() = auditDao.clearSyncEvents()
}
