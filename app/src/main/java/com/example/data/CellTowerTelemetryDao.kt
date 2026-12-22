package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CellTowerTelemetryDao {

    @Query("SELECT * FROM cell_tower_logs ORDER BY timestamp DESC LIMIT :limit")
    fun observeTowerLogs(limit: Int = 250): Flow<List<CellTowerLogEntity>>

    @Query(
        """
        SELECT * FROM cell_tower_logs
        WHERE mcc = :mcc AND mnc = :mnc AND lacOrTac = :lacOrTac AND cellId = :cellId
        ORDER BY timestamp DESC LIMIT :limit
        """
    )
    fun observeHistoryForTower(
        mcc: String,
        mnc: String,
        lacOrTac: String,
        cellId: String,
        limit: Int = 50
    ): Flow<List<CellTowerLogEntity>>

    @Query("SELECT COUNT(*) FROM cell_tower_logs WHERE syncStatus != :syncedStatus")
    fun observePendingCount(syncedStatus: String = SyncStatus.SYNCED): Flow<Int>

    @Query("SELECT COUNT(*) FROM cell_tower_logs WHERE syncStatus = :failedStatus")
    fun observeFailedCount(failedStatus: String = SyncStatus.FAILED): Flow<Int>

    @Query(
        """
        SELECT * FROM cell_tower_logs
        WHERE syncStatus != :syncedStatus AND retryCount < :maxRetries
        ORDER BY timestamp ASC LIMIT :limit
        """
    )
    suspend fun getRetryableTowerLogs(
        maxRetries: Int = 5,
        limit: Int = 100,
        syncedStatus: String = SyncStatus.SYNCED
    ): List<CellTowerLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTelemetry(entry: CellTowerLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTowerLogs(logs: List<CellTowerLogEntity>): List<Long>

    @Query("SELECT * FROM cell_tower_logs WHERE isRegistered = 1 ORDER BY timestamp DESC LIMIT 1")
    fun observeLatestRegistered(): Flow<CellTowerLogEntity?>

    @Query(
        """
        SELECT * FROM cell_tower_logs
        WHERE timestamp BETWEEN :startTime AND :endTime
        ORDER BY timestamp DESC
        """
    )
    fun observeByTimeRange(startTime: Long, endTime: Long): Flow<List<CellTowerLogEntity>>

    @Query("SELECT COUNT(*) FROM cell_tower_logs")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT AVG(dbm) FROM cell_tower_logs WHERE cellId = :cellId")
    fun observeAverageSignalDbm(cellId: String): Flow<Double?>

    @Query(
        """
        UPDATE cell_tower_logs
        SET syncStatus = :syncedStatus, syncedAt = :syncedAt, lastSyncAttemptAt = :syncedAt
        WHERE id IN (:ids)
        """
    )
    suspend fun markSynced(
        ids: List<Long>,
        syncedAt: Long = System.currentTimeMillis(),
        syncedStatus: String = SyncStatus.SYNCED
    )

    @Query(
        """
        UPDATE cell_tower_logs
        SET syncStatus = :failedStatus, retryCount = retryCount + 1, lastSyncAttemptAt = :attemptAt
        WHERE id IN (:ids)
        """
    )
    suspend fun markFailed(
        ids: List<Long>,
        attemptAt: Long = System.currentTimeMillis(),
        failedStatus: String = SyncStatus.FAILED
    )

    @Query("DELETE FROM cell_tower_logs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM cell_tower_logs WHERE syncStatus = :syncedStatus")
    suspend fun clearSynced(syncedStatus: String = SyncStatus.SYNCED)

    @Query("DELETE FROM cell_tower_logs WHERE syncStatus = :syncedStatus AND timestamp < :cutoff")
    suspend fun pruneOldSynced(cutoff: Long, syncedStatus: String = SyncStatus.SYNCED): Int

    @Query("DELETE FROM cell_tower_logs WHERE isSandbox = 1")
    suspend fun clearSandbox()
}
