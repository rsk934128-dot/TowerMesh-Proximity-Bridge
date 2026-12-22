package com.example

import android.telephony.ServiceState
import com.example.core.DeviceRadioStatus
import com.example.core.EmergencyServiceState
import com.example.core.LocalLanSignalTransport
import com.example.data.RadarPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NetOffNodeTest {

    @Test
    fun `virtual node id is deterministic 15 digit imei style with virtual prefix`() {
        val id1 = RadarPreferences.generateVirtualNodeId("CM-ALPHA1")
        val id2 = RadarPreferences.generateVirtualNodeId("CM-ALPHA1")
        val id3 = RadarPreferences.generateVirtualNodeId("CM-BRAVO2")

        assertEquals(id1, id2)
        assertNotEquals(id1, id3)
        assertTrue(id1.matches(Regex("^99-\\d{4}-\\d{6}-\\d{3}$")))
    }

    @Test
    fun `device radio status accurately evaluates offline radio and spare power`() {
        val airplaneNoRadios = DeviceRadioStatus(
            isAirplaneModeOn = true,
            isBluetoothOn = false,
            isHotspotOrLanReady = false,
            batteryPercent = 82,
            isCharging = false,
            isPowerSaveMode = false
        )
        assertFalse(airplaneNoRadios.hasActiveOfflineRadio)
        assertTrue(airplaneNoRadios.isPowerHealthyForRelay)

        val airplaneWithBt = airplaneNoRadios.copy(isBluetoothOn = true)
        assertTrue(airplaneWithBt.hasActiveOfflineRadio)

        val lowBatteryNotCharging = airplaneWithBt.copy(batteryPercent = 12, isCharging = false)
        assertFalse(lowBatteryNotCharging.isPowerHealthyForRelay)

        val lowBatteryCharging = lowBatteryNotCharging.copy(isCharging = true)
        assertTrue(lowBatteryCharging.isPowerHealthyForRelay)

        val powerSaver = airplaneWithBt.copy(batteryPercent = 65, isPowerSaveMode = true, isCharging = false)
        assertFalse(powerSaver.isPowerHealthyForRelay)
    }

    @Test
    fun `emergency service state maps telephony constants safely`() {
        assertEquals(
            EmergencyServiceState.EMERGENCY_ONLY,
            EmergencyServiceState.fromTelephonyState(ServiceState.STATE_EMERGENCY_ONLY)
        )
        assertEquals(
            EmergencyServiceState.IN_SERVICE,
            EmergencyServiceState.fromTelephonyState(ServiceState.STATE_IN_SERVICE)
        )
        assertEquals(
            EmergencyServiceState.OUT_OF_SERVICE,
            EmergencyServiceState.fromTelephonyState(ServiceState.STATE_OUT_OF_SERVICE)
        )
        assertEquals(
            EmergencyServiceState.POWER_OFF,
            EmergencyServiceState.fromTelephonyState(ServiceState.STATE_POWER_OFF)
        )
        assertEquals(
            EmergencyServiceState.UNKNOWN,
            EmergencyServiceState.fromTelephonyState(null)
        )
    }

    @Test
    fun `peer hello discovers multiple net off devices and ignores self echo`() {
        val tower = "470-01-2140-4892104"
        val node1Hello = LocalLanSignalTransport.serializePeerHello(
            callerId = "CM-NODE-1",
            virtualNodeId = "99-1111-222222-333",
            towerKey = tower,
            serviceState = EmergencyServiceState.EMERGENCY_ONLY,
            signalDbm = -74
        )
        val node2Hello = LocalLanSignalTransport.serializePeerHello(
            callerId = "CM-NODE-2",
            virtualNodeId = "99-4444-555555-666",
            towerKey = tower,
            serviceState = EmergencyServiceState.IN_SERVICE,
            signalDbm = -82
        )

        // Self-echo must be ignored
        assertNull(LocalLanSignalTransport.parsePeerHello(node1Hello, "CM-NODE-1", "192.168.43.10"))

        // Observer device discovers both peer devices
        val peer1 = LocalLanSignalTransport.parsePeerHello(node1Hello, "CM-OBSERVER", "192.168.43.10")
        val peer2 = LocalLanSignalTransport.parsePeerHello(node2Hello, "CM-OBSERVER", "192.168.43.22")

        assertNotNull(peer1)
        assertNotNull(peer2)
        assertEquals("CM-NODE-1", peer1?.callerId)
        assertEquals("99-1111-222222-333", peer1?.virtualNodeId)
        assertEquals("EMERGENCY_ONLY", peer1?.serviceState)
        assertEquals(-74, peer1?.signalDbm)
        assertEquals("192.168.43.10", peer1?.sourceIp)

        assertEquals("CM-NODE-2", peer2?.callerId)
        assertEquals("IN_SERVICE", peer2?.serviceState)

        // Invalid payload safely returns null
        assertNull(LocalLanSignalTransport.parsePeerHello("{}", "CM-OBSERVER", "192.168.43.99"))
    }
}
