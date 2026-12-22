package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SyncAuditDao {

    @Query("SELECT * FROM sync_events ORDER BY timestamp DESC LIMIT :limit")
    fun observeSyncEvents(limit: Int = 100): Flow<List<SyncEventEntity>>

    @Query(
        """
        SELECT
            (SELECT COUNT(*) FROM cell_tower_logs WHERE syncStatus != :towerSynced) AS pendingTowers,
            (SELECT COUNT(*) FROM cell_tower_logs WHERE syncStatus = :towerFailed) AS failedTowers,
            (SELECT COUNT(*) FROM mesh_messages WHERE status != :msgSynced) AS pendingMessages,
            (SELECT COUNT(*) FROM mesh_messages WHERE status = :msgFailed) AS failedMessages
        """
    )
    fun observeQueueSummary(
        towerSynced: String = SyncStatus.SYNCED,
        towerFailed: String = SyncStatus.FAILED,
        msgSynced: String = MessageStatus.SYNCED_CLOUD,
        msgFailed: String = MessageStatus.FAILED
    ): Flow<SyncQueueSummary>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSyncEvent(event: SyncEventEntity)

    @Query("DELETE FROM sync_events")
    suspend fun clearSyncEvents()
}
