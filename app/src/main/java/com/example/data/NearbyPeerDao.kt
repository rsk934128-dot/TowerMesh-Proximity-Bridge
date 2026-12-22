package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NearbyPeerDao {

    @Query("SELECT * FROM nearby_peers ORDER BY isSameApp DESC, isSameTower DESC, rssi DESC")
    fun observeNearbyPeers(): Flow<List<NearbyPeerEntity>>

    @Query(
        """
        SELECT * FROM nearby_peers
        WHERE matchedTowerKey = :towerKey AND isSameTower = 1
        ORDER BY rssi DESC
        """
    )
    fun observeSameTowerPeers(towerKey: String): Flow<List<NearbyPeerEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPeers(peers: List<NearbyPeerEntity>)

    @Query("DELETE FROM nearby_peers WHERE isSandbox = 1")
    suspend fun clearSandbox()

    @Query("DELETE FROM nearby_peers WHERE lastSeen < :cutoff AND isSandbox = 0")
    suspend fun pruneStalePeers(cutoff: Long): Int
}
