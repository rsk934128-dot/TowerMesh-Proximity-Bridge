package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.CellMeshDatabase
import com.example.data.CellMeshRepository
import com.example.data.CellTowerLogEntity
import com.example.data.MeshMessageEntity
import com.example.data.MessageStatus
import com.example.data.NearbyPeerEntity
import com.example.data.SyncStatus
import com.example.data.TransportMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RoomStoreForwardTest {

    private lateinit var database: CellMeshDatabase
    private lateinit var repository: CellMeshRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, CellMeshDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = CellMeshRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `store and forward tower logs track pending retry and synced states`() = runTest {
        val ids = repository.insertTowerLogs(
            listOf(
                CellTowerLogEntity(
                    mcc = "470",
                    mnc = "01",
                    lacOrTac = "2140",
                    cellId = "1001",
                    pci = "12",
                    radioType = "LTE",
                    dbm = -82,
                    signalLevel = 3,
                    isRegistered = true,
                    operatorName = "GP",
                    deviceSignature = "CM-TEST1"
                ),
                CellTowerLogEntity(
                    mcc = "470",
                    mnc = "02",
                    lacOrTac = "2140",
                    cellId = "1002",
                    pci = "14",
                    radioType = "5G NR",
                    dbm = -95,
                    signalLevel = 2,
                    isRegistered = false,
                    operatorName = "Robi",
                    deviceSignature = "CM-TEST1"
                )
            )
        )

        assertEquals(2, repository.getPendingTowerLogs().size)

        // Simulate failed sync batch -> retryCount increments and status becomes FAILED
        repository.recordSyncBatchResult(
            towerIds = listOf(ids[0]),
            messageIds = emptyList(),
            success = false,
            eventSummary = "Sync Failed",
            eventDetail = "Timeout"
        )
        val afterFail = repository.towerLogs.first().first { it.id == ids[0] }
        assertEquals(SyncStatus.FAILED, afterFail.syncStatus)
        assertEquals(1, afterFail.retryCount)
        assertNotNull(afterFail.lastSyncAttemptAt)

        // Simulate successful retry -> syncedAt set, removed from pending queue
        repository.recordSyncBatchResult(
            towerIds = ids,
            messageIds = emptyList(),
            success = true,
            eventSummary = "Sync OK",
            eventDetail = "HTTP 200"
        )
        assertEquals(0, repository.getPendingTowerLogs().size)
        val afterSync = repository.towerLogs.first().first { it.id == ids[0] }
        assertEquals(SyncStatus.SYNCED, afterSync.syncStatus)
        assertNotNull(afterSync.syncedAt)
    }

    @Test
    fun `peer messages deduplicate packetId respect ttl expiry and track hops`() = runTest {
        val now = System.currentTimeMillis()
        val firstId = repository.insertMeshMessage(
            MeshMessageEntity(
                packetId = "PKT-DEDUP-1",
                senderSignature = "CM-ALPHA",
                targetPeerName = "BROADCAST",
                targetTowerKey = "470-01-2140-1001",
                payload = "Emergency status OK",
                transportMode = TransportMode.BLE_P2P
            )
        )
        assertTrue(firstId > 0L)

        // Duplicate packetId must be ignored to prevent BLE relay loops
        val dupId = repository.insertMeshMessage(
            MeshMessageEntity(
                packetId = "PKT-DEDUP-1",
                senderSignature = "CM-ALPHA",
                targetPeerName = "BROADCAST",
                targetTowerKey = "470-01-2140-1001",
                payload = "Duplicate payload",
                transportMode = TransportMode.BLE_P2P
            )
        )
        assertEquals(-1L, dupId)

        // Expired message should not appear in retryable queue and should be pruned
        repository.insertMeshMessage(
            MeshMessageEntity(
                packetId = "PKT-EXPIRED-1",
                senderSignature = "CM-ALPHA",
                targetPeerName = "BROADCAST",
                targetTowerKey = "470-01-2140-1001",
                payload = "Old expired packet",
                expiresAt = now - 10_000L
            )
        )

        val retryable = repository.getPendingMessages()
        assertEquals(1, retryable.size)
        assertEquals("PKT-DEDUP-1", retryable.first().packetId)

        repository.markMessageRelayed(firstId)
        val relayed = repository.findMessageByPacketId("PKT-DEDUP-1")
        assertNotNull(relayed)
        assertEquals(MessageStatus.RELAYED_BLE, relayed?.status)
        assertEquals(1, relayed?.hopCount)

        repository.pruneExpiredAndStale()
        assertEquals(1, repository.meshMessages.first().size)
    }

    @Test
    fun `sandbox cleanup preserves real records and same-tower peer matching works`() = runTest {
        val targetTower = "470-01-2140-1001"
        repository.insertTowerLogs(
            listOf(
                CellTowerLogEntity(
                    mcc = "470", mnc = "01", lacOrTac = "2140", cellId = "1001",
                    pci = "10", radioType = "LTE", dbm = -80, signalLevel = 4,
                    isRegistered = true, operatorName = "GP", deviceSignature = "CM-1",
                    isSandbox = false
                ),
                CellTowerLogEntity(
                    mcc = "470", mnc = "01", lacOrTac = "2140", cellId = "9999",
                    pci = "99", radioType = "LTE", dbm = -75, signalLevel = 4,
                    isRegistered = false, operatorName = "SB", deviceSignature = "CM-1",
                    isSandbox = true
                )
            )
        )

        repository.upsertPeers(
            listOf(
                NearbyPeerEntity("AA:BB:CC:DD:EE:01", "Peer-1", -60, targetTower, true, true, isSandbox = false),
                NearbyPeerEntity("AA:BB:CC:DD:EE:02", "Peer-SB", -65, targetTower, true, true, isSandbox = true)
            )
        )

        assertEquals(2, repository.observeSameTowerPeers(targetTower).first().size)

        repository.clearSandboxData()

        assertEquals(1, repository.towerLogs.first().size)
        assertEquals("1001", repository.towerLogs.first().first().cellId)
        assertEquals(1, repository.observeSameTowerPeers(targetTower).first().size)
        assertEquals("Peer-1", repository.observeSameTowerPeers(targetTower).first().first().displayName)

        val summary = repository.queueSummary.first()
        assertEquals(1, summary.pendingTowers)
        assertEquals(0, summary.pendingMessages)
    }

    @Test
    fun `telemetry dao supports single insert time range latest registered and avg signal queries`() = runTest {
        val baseTime = 1_700_000_000_000L
        repository.insertTelemetry(
            CellTowerLogEntity(
                mcc = "470", mnc = "01", lacOrTac = "2140", cellId = "5001",
                pci = "12", radioType = "LTE", dbm = -80, signalLevel = 4,
                isRegistered = true, operatorName = "GP", deviceSignature = "CM-OFFLINE",
                timestamp = baseTime
            )
        )
        repository.insertTelemetry(
            CellTowerLogEntity(
                mcc = "470", mnc = "01", lacOrTac = "2140", cellId = "5001",
                pci = "12", radioType = "LTE", dbm = -90, signalLevel = 3,
                isRegistered = true, operatorName = "GP", deviceSignature = "CM-OFFLINE",
                timestamp = baseTime + 60_000L
            )
        )
        repository.insertTelemetry(
            CellTowerLogEntity(
                mcc = "470", mnc = "02", lacOrTac = "2140", cellId = "5002",
                pci = "20", radioType = "GSM", dbm = -100, signalLevel = 1,
                isRegistered = false, operatorName = "Robi", deviceSignature = "CM-OFFLINE",
                timestamp = baseTime + 300_000L
            )
        )

        assertEquals(3, repository.totalTowerLogCount.first())
        val latest = repository.latestRegisteredTower.first()
        assertNotNull(latest)
        assertEquals("5001", latest?.cellId)
        assertEquals(-90, latest?.dbm)

        val window = repository.observeTowersByTimeRange(baseTime, baseTime + 120_000L).first()
        assertEquals(2, window.size)

        val avgDbm = repository.observeAverageSignalDbm("5001").first()
        assertEquals(-85.0, avgDbm ?: 0.0, 0.01)
    }

    @Test
    fun `migration 1 to 2 preserves offline telemetry backfills ttl and deduplicates packetId`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_${System.nanoTime()}.db"
        val ts = 1_700_000_000_000L

        // Build legacy v1 SQLite database directly without v2 columns/indices
        val rawHelper = object : android.database.sqlite.SQLiteOpenHelper(context, dbName, null, 1) {
            override fun onCreate(db: android.database.sqlite.SQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE cell_tower_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        mcc TEXT NOT NULL,
                        mnc TEXT NOT NULL,
                        lacOrTac TEXT NOT NULL,
                        cellId TEXT NOT NULL,
                        pci TEXT NOT NULL,
                        radioType TEXT NOT NULL,
                        dbm INTEGER NOT NULL,
                        signalLevel INTEGER NOT NULL,
                        isRegistered INTEGER NOT NULL,
                        operatorName TEXT NOT NULL,
                        deviceSignature TEXT NOT NULL,
                        matchedPeerCount INTEGER NOT NULL,
                        timestamp INTEGER NOT NULL,
                        syncStatus TEXT NOT NULL,
                        isSandbox INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE mesh_messages (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        packetId TEXT NOT NULL,
                        senderSignature TEXT NOT NULL,
                        targetPeerName TEXT NOT NULL,
                        targetTowerKey TEXT NOT NULL,
                        payload TEXT NOT NULL,
                        transportMode TEXT NOT NULL,
                        status TEXT NOT NULL,
                        hopCount INTEGER NOT NULL,
                        retryCount INTEGER NOT NULL,
                        timestamp INTEGER NOT NULL,
                        isIncoming INTEGER NOT NULL,
                        isSandbox INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE nearby_peers (
                        address TEXT PRIMARY KEY NOT NULL,
                        displayName TEXT NOT NULL,
                        rssi INTEGER NOT NULL,
                        matchedTowerKey TEXT NOT NULL,
                        isSameApp INTEGER NOT NULL,
                        isSameTower INTEGER NOT NULL,
                        lastSeen INTEGER NOT NULL,
                        isSandbox INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE sync_events (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        eventType TEXT NOT NULL,
                        summary TEXT NOT NULL,
                        detail TEXT NOT NULL,
                        recordCount INTEGER NOT NULL,
                        isSuccess INTEGER NOT NULL,
                        timestamp INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }

            override fun onUpgrade(db: android.database.sqlite.SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        val legacyDb = rawHelper.writableDatabase
        legacyDb.execSQL(
            """
            INSERT INTO cell_tower_logs
            (mcc, mnc, lacOrTac, cellId, pci, radioType, dbm, signalLevel, isRegistered, operatorName, deviceSignature, matchedPeerCount, timestamp, syncStatus, isSandbox)
            VALUES ('470', '01', '2140', '8888', '7', 'LTE', -84, 3, 1, 'GP', 'CM-LEGACY', 1, $ts, 'PENDING', 0)
            """.trimIndent()
        )
        legacyDb.execSQL(
            """
            INSERT INTO mesh_messages
            (packetId, senderSignature, targetPeerName, targetTowerKey, payload, transportMode, status, hopCount, retryCount, timestamp, isIncoming, isSandbox)
            VALUES ('PKT-LEG-1', 'CM-LEGACY', 'BROADCAST', '470-01-2140-8888', 'Legacy msg', 'AUTO_HYBRID', 'QUEUED_OFFLINE', 0, 0, $ts, 0, 0)
            """.trimIndent()
        )
        legacyDb.execSQL(
            """
            INSERT INTO mesh_messages
            (packetId, senderSignature, targetPeerName, targetTowerKey, payload, transportMode, status, hopCount, retryCount, timestamp, isIncoming, isSandbox)
            VALUES ('PKT-LEG-1', 'CM-LEGACY', 'BROADCAST', '470-01-2140-8888', 'Duplicate legacy msg', 'AUTO_HYBRID', 'QUEUED_OFFLINE', 0, 0, ${ts + 5000}, 0, 0)
            """.trimIndent()
        )
        legacyDb.close()
        rawHelper.close()

        // Open v2 Room database using explicit MIGRATION_1_2 (no destructive fallback!)
        val migratedDb = Room.databaseBuilder(context, CellMeshDatabase::class.java, dbName)
            .addMigrations(*CellMeshDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()

        try {
            val migratedRepo = CellMeshRepository(migratedDb)
            val towers = migratedRepo.towerLogs.first()
            assertEquals(1, towers.size)
            assertEquals("8888", towers.first().cellId)
            assertEquals(0, towers.first().retryCount)

            val msgs = migratedRepo.meshMessages.first()
            assertEquals(1, msgs.size)
            assertEquals("Legacy msg", msgs.first().payload)
            assertEquals(ts + MeshMessageEntity.DEFAULT_TTL_MS, msgs.first().expiresAt)
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }
}
