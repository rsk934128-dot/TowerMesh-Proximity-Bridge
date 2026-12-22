package com.example

import com.example.core.CellTowerLookup
import com.example.core.SignalQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class CellTowerLookupTest {

    @Test
    fun `resolves bangladesh mcc mnc carriers accurately including unpadded mnc`() {
        assertEquals("Grameenphone", CellTowerLookup.resolveCarrier("470", "01"))
        assertEquals("Grameenphone", CellTowerLookup.resolveCarrier("470", "1"))
        assertEquals("Robi", CellTowerLookup.resolveCarrier("470", "02"))
        assertEquals("Banglalink", CellTowerLookup.resolveCarrier("470", "03"))
        assertEquals("Teletalk", CellTowerLookup.resolveCarrier("470", "04"))
        assertEquals("Airtel (Robi)", CellTowerLookup.resolveCarrier("470", "07"))
        assertNull(CellTowerLookup.resolveCarrier("999", "99"))
        assertNull(CellTowerLookup.resolveCarrier("—", "—"))
    }

    @Test
    fun `displayOperator enriches no sim readings using mcc mnc`() {
        assertEquals("Robi (No SIM)", CellTowerLookup.displayOperator("470", "02", "No SIM"))
        assertEquals("Grameenphone", CellTowerLookup.displayOperator("470", "01", "SIM Ready"))
        assertEquals("MCC 470-99 (BD • No SIM)", CellTowerLookup.displayOperator("470", "99", "No SIM"))
        assertEquals("No SIM", CellTowerLookup.displayOperator("—", "—", "No SIM"))
    }

    @Test
    fun `classifySignal uses radio specific dbm thresholds`() {
        // Real captured GSM -91 dBm tower must be classified as FAIR
        assertEquals(SignalQuality.EXCELLENT, CellTowerLookup.classifySignal("GSM", -70))
        assertEquals(SignalQuality.GOOD, CellTowerLookup.classifySignal("GSM", -82))
        assertEquals(SignalQuality.FAIR, CellTowerLookup.classifySignal("GSM", -91))
        assertEquals(SignalQuality.WEAK, CellTowerLookup.classifySignal("GSM", -102))

        assertEquals(SignalQuality.EXCELLENT, CellTowerLookup.classifySignal("LTE", -80))
        assertEquals(SignalQuality.GOOD, CellTowerLookup.classifySignal("LTE", -91))
        assertEquals(SignalQuality.FAIR, CellTowerLookup.classifySignal("5G NR", -104))
        assertEquals(SignalQuality.WEAK, CellTowerLookup.classifySignal("LTE", -115))
    }

    @Test
    fun `formats epoch timestamp with year and timezone`() {
        val ts = 1797970507918L
        val utc = CellTowerLookup.formatReadableTimestamp(ts, TimeZone.getTimeZone("UTC"))
        val bst = CellTowerLookup.formatReadableTimestamp(ts, TimeZone.getTimeZone("GMT+6"))
        assertTrue("Expected Dec 2026 UTC, got $utc", utc.contains("22 Dec 2026, 20:15:07"))
        assertTrue("Expected Dec 2026 BST, got $bst", bst.contains("23 Dec 2026, 02:15:07"))
        assertEquals("2026-12-22T20:15:07Z", CellTowerLookup.formatIsoUtc(ts))
    }
}
