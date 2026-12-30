package com.example

import com.example.core.BridgeRouteMode
import com.example.core.EmergencyServiceState
import com.example.core.HardwareSimState
import com.example.core.LanNetworkInfo
import com.example.core.SimBridgeLayer
import com.example.core.SimSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SimBridgeLayerTest {

    @Test
    fun `evaluate switches smoothly between dual offline sim-only and standby bridge modes`() {
        val activeSim = SimSnapshot(
            simState = HardwareSimState.READY,
            mccMnc = "470-02",
            operatorName = "Robi"
        )
        val noSim = SimSnapshot(simState = HardwareSimState.ABSENT, operatorName = "No SIM")
        val lanUp = LanNetworkInfo(isAvailable = true, isHotspotInterface = true, interfaceName = "ap0", localIp = "192.168.43.1")
        val lanDown = LanNetworkInfo(isAvailable = false)

        val dual = SimBridgeLayer.evaluate(
            simSnapshot = activeSim,
            serviceState = EmergencyServiceState.IN_SERVICE,
            internetOnline = true,
            lanInfo = lanUp,
            isBleReady = true,
            bindingToken = "BND-12345678",
            autoFailoverEnabled = true
        )
        assertEquals(BridgeRouteMode.DUAL_BRIDGE, dual.routeMode)
        assertFalse(dual.failoverEngaged)

        val offline = SimBridgeLayer.evaluate(
            simSnapshot = noSim,
            serviceState = EmergencyServiceState.EMERGENCY_ONLY,
            internetOnline = false,
            lanInfo = lanUp,
            isBleReady = false,
            bindingToken = "BND-12345678",
            autoFailoverEnabled = true
        )
        assertEquals(BridgeRouteMode.OFFLINE_MESH_BRIDGE, offline.routeMode)
        assertTrue(offline.failoverEngaged)

        val simOnly = SimBridgeLayer.evaluate(
            simSnapshot = activeSim,
            serviceState = EmergencyServiceState.IN_SERVICE,
            internetOnline = true,
            lanInfo = lanDown,
            isBleReady = false,
            bindingToken = "BND-12345678",
            autoFailoverEnabled = true
        )
        assertEquals(BridgeRouteMode.SIM_CLOUD_ONLY, simOnly.routeMode)
        assertFalse(simOnly.failoverEngaged)

        val standby = SimBridgeLayer.evaluate(
            simSnapshot = noSim,
            serviceState = EmergencyServiceState.POWER_OFF,
            internetOnline = false,
            lanInfo = lanDown,
            isBleReady = false,
            bindingToken = "BND-12345678",
            autoFailoverEnabled = true
        )
        assertEquals(BridgeRouteMode.STANDBY_NO_LINK, standby.routeMode)
        assertFalse(standby.failoverEngaged)
    }

    @Test
    fun `ecoRadioMode throttles heartbeat interval to 30s and reports heap ram bounds`() {
        assertEquals(6_000L, SimBridgeLayer.heartbeatIntervalMs(ecoModeEnabled = false, netOffAlwaysActive = true))
        assertEquals(15_000L, SimBridgeLayer.heartbeatIntervalMs(ecoModeEnabled = false, netOffAlwaysActive = false))
        assertEquals(30_000L, SimBridgeLayer.heartbeatIntervalMs(ecoModeEnabled = true, netOffAlwaysActive = true))
        assertEquals(30_000L, SimBridgeLayer.heartbeatIntervalMs(ecoModeEnabled = true, netOffAlwaysActive = false))

        val (usedMb, maxMb) = SimBridgeLayer.readAppRamUsageMb()
        assertTrue(usedMb >= 0)
        assertTrue(maxMb >= usedMb)
    }
}
