package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PeerMessageDao {

    @Query("SELECT * FROM mesh_messages ORDER BY timestamp DESC LIMIT :limit")
    fun observeMessages(limit: Int = 150): Flow<List<MeshMessageEntity>>

    @Query(
        """
        SELECT * FROM mesh_messages
        WHERE targetTowerKey = :towerKey
        ORDER BY timestamp DESC LIMIT :limit
        """
    )
    fun observeMessagesForTower(towerKey: String, limit: Int = 100): Flow<List<MeshMessageEntity>>

    @Query("SELECT COUNT(*) FROM mesh_messages WHERE status != :syncedStatus")
    fun observePendingCount(syncedStatus: String = MessageStatus.SYNCED_CLOUD): Flow<Int>

    @Query("SELECT COUNT(*) FROM mesh_messages WHERE status = :failedStatus")
    fun observeFailedCount(failedStatus: String = MessageStatus.FAILED): Flow<Int>

    @Query(
        """
        SELECT * FROM mesh_messages
        WHERE status != :syncedStatus
          AND retryCount < :maxRetries
          AND expiresAt > :now
        ORDER BY timestamp ASC LIMIT :limit
        """
    )
    suspend fun getRetryableMessages(
        now: Long = System.currentTimeMillis(),
        maxRetries: Int = 5,
        limit: Int = 100,
        syncedStatus: String = MessageStatus.SYNCED_CLOUD
    ): List<MeshMessageEntity>

    @Query("SELECT * FROM mesh_messages WHERE packetId = :packetId LIMIT 1")
    suspend fun findByPacketId(packetId: String): MeshMessageEntity?

    /**
     * Uses IGNORE strategy on the unique packetId index so relayed BLE/mesh
     * duplicates never overwrite or loop infinitely. Returns -1L if duplicate.
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(message: MeshMessageEntity): Long

    @Query(
        """
        UPDATE mesh_messages
        SET status = :syncedStatus, syncedAt = :syncedAt, lastRetryAt = :syncedAt
        WHERE id IN (:ids)
        """
    )
    suspend fun markSynced(
        ids: List<Long>,
        syncedAt: Long = System.currentTimeMillis(),
        syncedStatus: String = MessageStatus.SYNCED_CLOUD
    )

    @Query(
        """
        UPDATE mesh_messages
        SET status = :failedStatus, retryCount = retryCount + 1, lastRetryAt = :attemptAt
        WHERE id IN (:ids)
        """
    )
    suspend fun markFailed(
        ids: List<Long>,
        attemptAt: Long = System.currentTimeMillis(),
        failedStatus: String = MessageStatus.FAILED
    )

    @Query(
        """
        UPDATE mesh_messages
        SET status = :relayedStatus, hopCount = hopCount + 1
        WHERE id = :id
        """
    )
    suspend fun markRelayed(
        id: Long,
        relayedStatus: String = MessageStatus.RELAYED_BLE
    )

    @Query("DELETE FROM mesh_messages WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM mesh_messages WHERE expiresAt <= :now AND status != :syncedStatus")
    suspend fun pruneExpiredUnsynced(
        now: Long = System.currentTimeMillis(),
        syncedStatus: String = MessageStatus.SYNCED_CLOUD
    ): Int

    @Query("DELETE FROM mesh_messages WHERE isSandbox = 1")
    suspend fun clearSandbox()
}
