package com.example

import com.example.core.LocalLanSignalTransport
import com.example.core.TowerAnalytics
import com.example.data.CellTowerLogEntity
import com.example.data.SyncStatus
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TowerAnalyticsTest {

    private fun sampleLogs(): List<CellTowerLogEntity> = listOf(
        CellTowerLogEntity(
            id = 1,
            mcc = "470",
            mnc = "02",
            lacOrTac = "2104",
            cellId = "8287",
            pci = "12",
            radioType = "GSM",
            dbm = -95,
            signalLevel = 2,
            isRegistered = false,
            operatorName = "No SIM",
            deviceSignature = "CM-NODE1",
            timestamp = 1797970000000L,
            syncStatus = SyncStatus.PENDING,
            isSandbox = false
        ),
        CellTowerLogEntity(
            id = 2,
            mcc = "470",
            mnc = "02",
            lacOrTac = "2104",
            cellId = "8287",
            pci = "12",
            radioType = "GSM",
            dbm = -89,
            signalLevel = 3,
            isRegistered = false,
            operatorName = "No SIM",
            deviceSignature = "CM-NODE1",
            timestamp = 1797970507918L,
            syncStatus = SyncStatus.SYNCED,
            isSandbox = false
        ),
        CellTowerLogEntity(
            id = 3,
            mcc = "470",
            mnc = "01",
            lacOrTac = "2140",
            cellId = "4892104",
            pci = "182",
            radioType = "LTE",
            dbm = -76,
            signalLevel = 4,
            isRegistered = true,
            operatorName = "SANDBOX, \"GP\"",
            deviceSignature = "CM-NODE1",
            timestamp = 1797970300000L,
            syncStatus = SyncStatus.PENDING,
            isSandbox = true
        )
    )

    @Test
    fun `groupByTower groups duplicates computes min max avg and trend delta`() {
        val groups = TowerAnalytics.groupByTower(sampleLogs())
        assertEquals(2, groups.size)

        // Most recent tower comes first (470-02-2104-8287)
        val robi = groups.first()
        assertEquals("470-02-2104-8287", robi.towerKey)
        assertEquals("Robi (No SIM)", robi.carrierLabel)
        assertEquals(2, robi.sampleCount)
        assertEquals(-95, robi.minDbm)
        assertEquals(-89, robi.maxDbm)
        assertEquals(-92.0, robi.avgDbm, 0.01)
        assertEquals(6, robi.trendDeltaDbm)
        assertEquals(-95, robi.samples.first().dbm)
        assertEquals(-89, robi.samples.last().dbm)
    }

    @Test
    fun `buildOverview aggregates live sandbox and carrier stats accurately`() {
        val overview = TowerAnalytics.buildOverview(sampleLogs())
        assertEquals(2, overview.uniqueTowers)
        assertEquals(3, overview.totalSamples)
        assertEquals(2, overview.liveSamples)
        assertEquals(1, overview.sandboxSamples)
        assertEquals(-76, overview.strongestDbm)
        assertEquals("Robi", overview.carrierStats.first().carrierName)
        assertEquals(2, overview.carrierStats.first().sampleCount)
    }

    @Test
    fun `buildLogsJson and buildCsvExport produce valid escaped outputs`() {
        val logs = sampleLogs()
        val json = TowerAnalytics.buildLogsJson("CM-NODE1", logs)
        val root = JSONObject(json)
        assertEquals("CellMesh", root.getString("app"))
        assertEquals(3, root.getInt("count"))
        val arr = root.getJSONArray("towerLogs")
        assertEquals(3, arr.length())
        assertEquals("Robi", arr.getJSONObject(0).getString("carrierName"))
        assertEquals("FAIR", arr.getJSONObject(0).getString("signalQuality"))

        val csv = TowerAnalytics.buildCsvExport(logs)
        val lines = csv.lines()
        assertEquals(4, lines.size)
        assertTrue(lines.first().startsWith("towerKey,carrierName,radioType"))
        assertTrue(csv.contains("\"SANDBOX, \"\"GP\"\"\""))
    }

    @Test
    fun `ack packet serializes parses matches target and ignores self echo`() {
        val json = LocalLanSignalTransport.serializeAckPacket(
            refPacketId = "SIG-PING1",
            responderCallerId = "CM-PEER2",
            targetCallerId = "CM-PEER1",
            origTs = 1797970507000L,
            signalDbm = -78
        )

        // Responder ignores its own echo
        assertNull(LocalLanSignalTransport.parseAckPacket(json, "CM-PEER2"))
        // Unrelated bystander ignores someone else's ACK
        assertNull(LocalLanSignalTransport.parseAckPacket(json, "CM-OTHER"))

        // Intended sender receives ACK
        val ack = LocalLanSignalTransport.parseAckPacket(json, "CM-PEER1", "192.168.43.12")
        assertNotNull(ack)
        assertEquals("SIG-PING1", ack?.refPacketId)
        assertEquals("CM-PEER2", ack?.responderCallerId)
        assertEquals(-78, ack?.signalDbm)
        assertEquals("192.168.43.12", ack?.sourceIp)
    }
}
