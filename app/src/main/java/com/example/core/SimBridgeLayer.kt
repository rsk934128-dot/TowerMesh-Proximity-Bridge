package com.example.core

enum class BridgeRouteMode {
    /** Both cellular/internet SIM layer and local Hotspot/LAN or BLE parallel layer are active. */
    DUAL_BRIDGE,
    /** Only SIM/cellular/internet cloud sync layer is reachable right now. */
    SIM_CLOUD_ONLY,
    /** Cellular/SIM is absent or restricted — running on the independent CellMesh parallel layer. */
    OFFLINE_MESH_BRIDGE,
    /** Neither cellular internet nor local BT/Wi-Fi/Hotspot link is currently active. */
    STANDBY_NO_LINK
}

data class SimBridgeSnapshot(
    val simLayerReady: Boolean = false,
    val simLabel: String = "No SIM",
    val simMccMnc: String = "",
    val cellularState: EmergencyServiceState = EmergencyServiceState.UNKNOWN,
    val internetOnline: Boolean = false,
    val parallelLanReady: Boolean = false,
    val parallelBleReady: Boolean = false,
    val bindingToken: String = "",
    val routeMode: BridgeRouteMode = BridgeRouteMode.STANDBY_NO_LINK,
    val autoFailoverEnabled: Boolean = true,
    val failoverEngaged: Boolean = false,
    val ecoRadioModeEnabled: Boolean = false,
    val heartbeatSeconds: Int = 15,
    val appRamUsedMb: Int = 0,
    val appRamMaxMb: Int = 0
) {
    val parallelMeshReady: Boolean
        get() = parallelLanReady || parallelBleReady
}

/**
 * Evaluates CellMesh's separate application-level parallel bridge layer alongside
 * the device's physical SIM/cellular layer using only non-privileged Android status APIs.
 */
object SimBridgeLayer {

    const val HEARTBEAT_ECO_MS = 30_000L
    const val HEARTBEAT_STANDARD_MS = 15_000L
    const val HEARTBEAT_FAST_MS = 6_000L

    fun heartbeatIntervalMs(ecoModeEnabled: Boolean, netOffAlwaysActive: Boolean): Long = when {
        ecoModeEnabled -> HEARTBEAT_ECO_MS
        netOffAlwaysActive -> HEARTBEAT_FAST_MS
        else -> HEARTBEAT_STANDARD_MS
    }

    fun readAppRamUsageMb(runtime: Runtime = Runtime.getRuntime()): Pair<Int, Int> {
        val usedBytes = (runtime.totalMemory() - runtime.freeMemory()).coerceAtLeast(0L)
        val maxBytes = runtime.maxMemory().coerceAtLeast(1L)
        val usedMb = (usedBytes / (1024L * 1024L)).toInt()
        val maxMb = (maxBytes / (1024L * 1024L)).toInt()
        return usedMb to maxMb
    }

    fun evaluate(
        simSnapshot: SimSnapshot,
        serviceState: EmergencyServiceState,
        internetOnline: Boolean,
        lanInfo: LanNetworkInfo,
        isBleReady: Boolean,
        bindingToken: String,
        autoFailoverEnabled: Boolean,
        ecoRadioModeEnabled: Boolean = false,
        netOffAlwaysActive: Boolean = false,
        appRamUsedMb: Int = 0,
        appRamMaxMb: Int = 0
    ): SimBridgeSnapshot {
        val simReady = simSnapshot.hasSim &&
            (serviceState == EmergencyServiceState.IN_SERVICE || serviceState == EmergencyServiceState.UNKNOWN)
        val cloudPathUp = internetOnline || simReady
        val parallelLan = lanInfo.isAvailable
        val parallelMeshUp = parallelLan || isBleReady

        val routeMode = when {
            cloudPathUp && parallelMeshUp -> BridgeRouteMode.DUAL_BRIDGE
            !cloudPathUp && parallelMeshUp -> BridgeRouteMode.OFFLINE_MESH_BRIDGE
            cloudPathUp && !parallelMeshUp -> BridgeRouteMode.SIM_CLOUD_ONLY
            else -> BridgeRouteMode.STANDBY_NO_LINK
        }

        val failoverEngaged = autoFailoverEnabled && !simReady && parallelMeshUp
        val intervalSec = (heartbeatIntervalMs(ecoRadioModeEnabled, netOffAlwaysActive) / 1000L).toInt()

        return SimBridgeSnapshot(
            simLayerReady = simReady,
            simLabel = simSnapshot.operatorName,
            simMccMnc = simSnapshot.mccMnc,
            cellularState = serviceState,
            internetOnline = internetOnline,
            parallelLanReady = parallelLan,
            parallelBleReady = isBleReady,
            bindingToken = bindingToken,
            routeMode = routeMode,
            autoFailoverEnabled = autoFailoverEnabled,
            failoverEngaged = failoverEngaged,
            ecoRadioModeEnabled = ecoRadioModeEnabled,
            heartbeatSeconds = intervalSec,
            appRamUsedMb = appRamUsedMb,
            appRamMaxMb = appRamMaxMb
        )
    }
}
