package com.example

import android.content.Context
import android.location.GnssStatus
import androidx.test.core.app.ApplicationProvider
import com.example.core.GnssSatelliteMonitor
import com.example.core.SatelliteInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GnssSatelliteMonitorTest {

    @Test
    fun `constellation names and signal quality labels map accurately`() {
        assertEquals("GPS", GnssSatelliteMonitor.constellationName(GnssStatus.CONSTELLATION_GPS))
        assertEquals("GLONASS", GnssSatelliteMonitor.constellationName(GnssStatus.CONSTELLATION_GLONASS))
        assertEquals("GALILEO", GnssSatelliteMonitor.constellationName(GnssStatus.CONSTELLATION_GALILEO))
        assertEquals("BEIDOU", GnssSatelliteMonitor.constellationName(GnssStatus.CONSTELLATION_BEIDOU))
        assertEquals("IRNSS", GnssSatelliteMonitor.constellationName(GnssStatus.CONSTELLATION_IRNSS))
        assertEquals("OTHER", GnssSatelliteMonitor.constellationName(999))

        assertEquals("STRONG", GnssSatelliteMonitor.signalQualityLabel(41f))
        assertEquals("GOOD", GnssSatelliteMonitor.signalQualityLabel(32f))
        assertEquals("FAIR", GnssSatelliteMonitor.signalQualityLabel(22f))
        assertEquals("WEAK", GnssSatelliteMonitor.signalQualityLabel(10f))
    }

    @Test
    fun `summarize computes satellite counts used in fix and average cn0`() {
        val sats = listOf(
            SatelliteInfo(svid = 12, constellation = "GPS", cn0DbHz = 40f, elevationDeg = 60f, azimuthDeg = 30f, usedInFix = true),
            SatelliteInfo(svid = 18, constellation = "GPS", cn0DbHz = 30f, elevationDeg = 42f, azimuthDeg = 140f, usedInFix = true),
            SatelliteInfo(svid = 7, constellation = "GLONASS", cn0DbHz = 20f, elevationDeg = 25f, azimuthDeg = 270f, usedInFix = false)
        )
        val summary = GnssSatelliteMonitor.summarize(sats)
        assertEquals(3, summary.totalSatellites)
        assertEquals(2, summary.usedInFixCount)
        assertEquals(30f, summary.averageCn0DbHz, 0.01f)
        assertEquals(2, summary.constellationCounts["GPS"])
        assertEquals(1, summary.constellationCounts["GLONASS"])
    }

    @Test
    fun `monitor handles missing location permission safely without crashing`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val monitor = GnssSatelliteMonitor(context)
        monitor.start()
        assertFalse(monitor.snapshot.value.isListening)
        assertFalse(monitor.snapshot.value.hasPermission)
        monitor.stop()
    }
}
