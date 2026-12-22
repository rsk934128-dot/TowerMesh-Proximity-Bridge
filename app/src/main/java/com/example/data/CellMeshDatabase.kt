package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CellTowerLogEntity::class,
        MeshMessageEntity::class,
        NearbyPeerEntity::class,
        SyncEventEntity::class
    ],
    version = CellMeshDatabase.DATABASE_VERSION,
    exportSchema = false
)
abstract class CellMeshDatabase : RoomDatabase() {
    abstract fun cellTowerTelemetryDao(): CellTowerTelemetryDao
    abstract fun peerMessageDao(): PeerMessageDao
    abstract fun nearbyPeerDao(): NearbyPeerDao
    abstract fun syncAuditDao(): SyncAuditDao

    companion object {
        const val DATABASE_NAME = "cellmesh_store_forward.db"
        const val DATABASE_VERSION = 2

        /**
         * Non-destructive migration from schema v1 -> v2:
         * - Adds Store-and-Forward retry/sync metadata columns to cell_tower_logs and mesh_messages
         * - Backfills 7-day TTL expiresAt for existing offline messages
         * - Deduplicates any legacy packetId collisions before adding the unique relay index
         * - Creates query indices across all four tables
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // cell_tower_logs: add retry/sync columns
                db.execSQL("ALTER TABLE cell_tower_logs ADD COLUMN retryCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE cell_tower_logs ADD COLUMN lastSyncAttemptAt INTEGER")
                db.execSQL("ALTER TABLE cell_tower_logs ADD COLUMN syncedAt INTEGER")

                db.execSQL("CREATE INDEX IF NOT EXISTS index_cell_tower_logs_syncStatus ON cell_tower_logs (syncStatus)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_cell_tower_logs_timestamp ON cell_tower_logs (timestamp)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_cell_tower_logs_cellId ON cell_tower_logs (cellId)")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_cell_tower_logs_mcc_mnc_lacOrTac_cellId " +
                        "ON cell_tower_logs (mcc, mnc, lacOrTac, cellId)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_cell_tower_logs_isSandbox ON cell_tower_logs (isSandbox)")

                // mesh_messages: add retry/sync/TTL columns and backfill expiresAt
                db.execSQL("ALTER TABLE mesh_messages ADD COLUMN lastRetryAt INTEGER")
                db.execSQL("ALTER TABLE mesh_messages ADD COLUMN syncedAt INTEGER")
                db.execSQL("ALTER TABLE mesh_messages ADD COLUMN expiresAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "UPDATE mesh_messages SET expiresAt = timestamp + ${MeshMessageEntity.DEFAULT_TTL_MS} " +
                        "WHERE expiresAt = 0"
                )

                // Deduplicate legacy rows by keeping the earliest row per packetId before creating unique index
                db.execSQL(
                    """
                    DELETE FROM mesh_messages
                    WHERE id NOT IN (
                        SELECT MIN(id) FROM mesh_messages GROUP BY packetId
                    )
                    """.trimIndent()
                )

                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_mesh_messages_packetId ON mesh_messages (packetId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_mesh_messages_status ON mesh_messages (status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_mesh_messages_timestamp ON mesh_messages (timestamp)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_mesh_messages_targetTowerKey ON mesh_messages (targetTowerKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_mesh_messages_expiresAt ON mesh_messages (expiresAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_mesh_messages_isSandbox ON mesh_messages (isSandbox)")

                // nearby_peers indices
                db.execSQL("CREATE INDEX IF NOT EXISTS index_nearby_peers_matchedTowerKey ON nearby_peers (matchedTowerKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_nearby_peers_lastSeen ON nearby_peers (lastSeen)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_nearby_peers_isSameTower ON nearby_peers (isSameTower)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_nearby_peers_isSandbox ON nearby_peers (isSandbox)")

                // sync_events indices
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sync_events_timestamp ON sync_events (timestamp)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sync_events_eventType ON sync_events (eventType)")
            }
        }

        val ALL_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2)

        @Volatile
        private var INSTANCE: CellMeshDatabase? = null

        fun getInstance(context: Context): CellMeshDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CellMeshDatabase::class.java,
                    DATABASE_NAME
                )
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .addMigrations(*ALL_MIGRATIONS)
                    .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
