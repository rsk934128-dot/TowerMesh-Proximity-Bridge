package com.example.core

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.CellIdentityGsm
import android.telephony.CellIdentityLte
import android.telephony.CellIdentityNr
import android.telephony.CellIdentityWcdma
import android.telephony.CellInfo
import android.telephony.CellInfoGsm
import android.telephony.CellInfoLte
import android.telephony.CellInfoNr
import android.telephony.CellInfoWcdma
import android.telephony.ServiceState
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.example.data.CellTowerLogEntity

enum class EmergencyServiceState(val code: String) {
    IN_SERVICE("IN_SERVICE"),
    EMERGENCY_ONLY("EMERGENCY_ONLY"),
    OUT_OF_SERVICE("OUT_OF_SERVICE"),
    POWER_OFF("POWER_OFF"),
    UNKNOWN("UNKNOWN");

    companion object {
        fun fromCode(code: String?): EmergencyServiceState =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: UNKNOWN

        fun fromTelephonyState(state: Int?): EmergencyServiceState = when (state) {
            ServiceState.STATE_IN_SERVICE -> IN_SERVICE
            ServiceState.STATE_EMERGENCY_ONLY -> EMERGENCY_ONLY
            ServiceState.STATE_OUT_OF_SERVICE -> OUT_OF_SERVICE
            ServiceState.STATE_POWER_OFF -> POWER_OFF
            else -> UNKNOWN
        }
    }
}

enum class CellScanStatus {
    OK,
    PERMISSION_REQUIRED,
    NO_CELL_INFO,
    RADIO_UNAVAILABLE,
    ERROR
}

data class CellScanResult(
    val status: CellScanStatus,
    val towers: List<CellTowerLogEntity>,
    val hasSim: Boolean,
    val operatorName: String,
    val simStateLabel: String,
    val emergencyServiceState: EmergencyServiceState = EmergencyServiceState.UNKNOWN,
    val errorMessage: String? = null
)

class CellTowerScanner(private val context: Context) {

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun getSimInfo(): Triple<Boolean, String, String> {
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            ?: return Triple(false, "Unavailable", "NO_TELEPHONY")
        val simState = try {
            tm.simState
        } catch (_: SecurityException) {
            TelephonyManager.SIM_STATE_UNKNOWN
        }
        val hasSim = simState == TelephonyManager.SIM_STATE_READY
        val simLabel = when (simState) {
            TelephonyManager.SIM_STATE_READY -> "READY"
            TelephonyManager.SIM_STATE_ABSENT -> "ABSENT"
            TelephonyManager.SIM_STATE_PIN_REQUIRED -> "PIN_LOCKED"
            TelephonyManager.SIM_STATE_PUK_REQUIRED -> "PUK_LOCKED"
            TelephonyManager.SIM_STATE_NETWORK_LOCKED -> "NET_LOCKED"
            else -> "UNKNOWN"
        }
        val operator = try {
            tm.networkOperatorName?.takeIf { it.isNotBlank() }
                ?: tm.simOperatorName?.takeIf { it.isNotBlank() }
                ?: if (hasSim) "Active Carrier" else "No SIM"
        } catch (_: SecurityException) {
            if (hasSim) "SIM Ready" else "No SIM"
        }
        return Triple(hasSim, operator, simLabel)
    }

    /**
     * Reads OS cellular emergency availability (IN_SERVICE, EMERGENCY_ONLY, OUT_OF_SERVICE, POWER_OFF)
     * strictly read-only — never intercepts or injects into system emergency calls.
     */
    @SuppressLint("MissingPermission")
    fun readEmergencyServiceState(): EmergencyServiceState {
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            ?: return EmergencyServiceState.UNKNOWN
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return EmergencyServiceState.UNKNOWN
        }
        return try {
            EmergencyServiceState.fromTelephonyState(tm.serviceState?.state)
        } catch (_: SecurityException) {
            EmergencyServiceState.UNKNOWN
        } catch (_: Exception) {
            EmergencyServiceState.UNKNOWN
        }
    }

    @SuppressLint("MissingPermission")
    fun scan(deviceSignature: String): CellScanResult {
        val (hasSim, operatorName, simLabel) = getSimInfo()
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            ?: return CellScanResult(
                status = CellScanStatus.RADIO_UNAVAILABLE,
                towers = emptyList(),
                hasSim = false,
                operatorName = "Unavailable",
                simStateLabel = "NO_TELEPHONY"
            )

        if (!hasLocationPermission()) {
            return CellScanResult(
                status = CellScanStatus.PERMISSION_REQUIRED,
                towers = emptyList(),
                hasSim = hasSim,
                operatorName = operatorName,
                simStateLabel = simLabel
            )
        }

        return try {
            val rawCells: List<CellInfo>? = tm.allCellInfo
            buildScanResult(rawCells, hasSim, operatorName, simLabel, deviceSignature)
        } catch (se: SecurityException) {
            CellScanResult(
                status = CellScanStatus.PERMISSION_REQUIRED,
                towers = emptyList(),
                hasSim = hasSim,
                operatorName = operatorName,
                simStateLabel = simLabel,
                errorMessage = se.localizedMessage
            )
        } catch (e: Exception) {
            CellScanResult(
                status = CellScanStatus.ERROR,
                towers = emptyList(),
                hasSim = hasSim,
                operatorName = operatorName,
                simStateLabel = simLabel,
                errorMessage = e.localizedMessage
            )
        }
    }

    /**
     * Requests a fresh modem scan via TelephonyManager.requestCellInfoUpdate on Android 10+
     * and maps the returned CellInfo list immediately; falls back to cached getAllCellInfo()
     * on older APIs, timeouts, or modem errors.
     */
    @SuppressLint("MissingPermission")
    suspend fun scanFresh(deviceSignature: String): CellScanResult {
        val (hasSim, operatorName, simLabel) = getSimInfo()
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            ?: return CellScanResult(
                status = CellScanStatus.RADIO_UNAVAILABLE,
                towers = emptyList(),
                hasSim = false,
                operatorName = "Unavailable",
                simStateLabel = "NO_TELEPHONY"
            )

        if (!hasLocationPermission()) {
            return CellScanResult(
                status = CellScanStatus.PERMISSION_REQUIRED,
                towers = emptyList(),
                hasSim = hasSim,
                operatorName = operatorName,
                simStateLabel = simLabel
            )
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return scan(deviceSignature)
        }

        return kotlinx.coroutines.withTimeoutOrNull(5_000L) {
            kotlinx.coroutines.suspendCancellableCoroutine { cont ->
                try {
                    tm.requestCellInfoUpdate(
                        ContextCompat.getMainExecutor(context),
                        object : TelephonyManager.CellInfoCallback() {
                            override fun onCellInfo(cellInfo: MutableList<CellInfo>) {
                                if (cont.isActive) {
                                    cont.resumeWith(
                                        Result.success(
                                            buildScanResult(cellInfo, hasSim, operatorName, simLabel, deviceSignature)
                                        )
                                    )
                                }
                            }

                            override fun onError(errorCode: Int, detail: Throwable?) {
                                if (cont.isActive) {
                                    cont.resumeWith(Result.success(scan(deviceSignature)))
                                }
                            }
                        }
                    )
                } catch (_: SecurityException) {
                    if (cont.isActive) {
                        cont.resumeWith(
                            Result.success(
                                CellScanResult(
                                    status = CellScanStatus.PERMISSION_REQUIRED,
                                    towers = emptyList(),
                                    hasSim = hasSim,
                                    operatorName = operatorName,
                                    simStateLabel = simLabel
                                )
                            )
                        )
                    }
                } catch (_: Exception) {
                    if (cont.isActive) {
                        cont.resumeWith(Result.success(scan(deviceSignature)))
                    }
                }
            }
        } ?: scan(deviceSignature)
    }

    fun mapCellInfoList(rawCells: List<CellInfo>?, deviceSignature: String): List<CellTowerLogEntity> {
        if (rawCells.isNullOrEmpty()) return emptyList()
        val (_, operatorName, _) = getSimInfo()
        val now = System.currentTimeMillis()
        return rawCells.mapNotNull { info ->
            mapCellInfo(info, operatorName, deviceSignature, now)
        }.sortedWith(compareByDescending<CellTowerLogEntity> { it.isRegistered }.thenByDescending { it.dbm })
    }

    private fun buildScanResult(
        rawCells: List<CellInfo>?,
        hasSim: Boolean,
        operatorName: String,
        simLabel: String,
        deviceSignature: String
    ): CellScanResult {
        val serviceState = readEmergencyServiceState()
        if (rawCells.isNullOrEmpty()) {
            return CellScanResult(
                status = CellScanStatus.NO_CELL_INFO,
                towers = emptyList(),
                hasSim = hasSim,
                operatorName = operatorName,
                simStateLabel = simLabel,
                emergencyServiceState = serviceState
            )
        }
        val now = System.currentTimeMillis()
        val mapped = rawCells.mapNotNull { info ->
            mapCellInfo(info, operatorName, deviceSignature, now)
        }.sortedWith(compareByDescending<CellTowerLogEntity> { it.isRegistered }.thenByDescending { it.dbm })

        return CellScanResult(
            status = if (mapped.isNotEmpty()) CellScanStatus.OK else CellScanStatus.NO_CELL_INFO,
            towers = mapped,
            hasSim = hasSim,
            operatorName = operatorName,
            simStateLabel = simLabel,
            emergencyServiceState = serviceState
        )
    }

    private fun mapCellInfo(
        info: CellInfo,
        operatorFallback: String,
        deviceSignature: String,
        timestamp: Long
    ): CellTowerLogEntity? {
        return when {
            info is CellInfoLte -> {
                val id: CellIdentityLte = info.cellIdentity
                val ss = info.cellSignalStrength
                val mcc = id.mccStringCompat()
                val mnc = id.mncStringCompat()
                val ci = id.ci.takeIf { it != Int.MAX_VALUE && it >= 0 }?.toString() ?: return null
                val tac = id.tac.takeIf { it != Int.MAX_VALUE && it >= 0 }?.toString() ?: "—"
                val pci = id.pci.takeIf { it != Int.MAX_VALUE && it >= 0 }?.toString() ?: "—"
                val dbm = ss.dbm.coerceIn(-140, -30)
                CellTowerLogEntity(
                    mcc = mcc,
                    mnc = mnc,
                    lacOrTac = tac,
                    cellId = ci,
                    pci = pci,
                    radioType = "LTE",
                    dbm = dbm,
                    signalLevel = ss.level.coerceIn(0, 4),
                    isRegistered = info.isRegistered,
                    operatorName = CellTowerLookup.displayOperator(mcc, mnc, operatorFallback),
                    deviceSignature = deviceSignature,
                    timestamp = timestamp
                )
            }

            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && info is CellInfoNr -> {
                val id = info.cellIdentity as? CellIdentityNr ?: return null
                val ss = info.cellSignalStrength
                val mcc = id.mccString ?: "—"
                val mnc = id.mncString ?: "—"
                val nci = id.nci.takeIf { it != Long.MAX_VALUE && it >= 0L }?.toString() ?: return null
                val tac = id.tac.takeIf { it != Int.MAX_VALUE && it >= 0 }?.toString() ?: "—"
                val pci = id.pci.takeIf { it != Int.MAX_VALUE && it >= 0 }?.toString() ?: "—"
                CellTowerLogEntity(
                    mcc = mcc,
                    mnc = mnc,
                    lacOrTac = tac,
                    cellId = nci,
                    pci = pci,
                    radioType = "5G NR",
                    dbm = ss.dbm.coerceIn(-140, -30),
                    signalLevel = ss.level.coerceIn(0, 4),
                    isRegistered = info.isRegistered,
                    operatorName = CellTowerLookup.displayOperator(mcc, mnc, operatorFallback),
                    deviceSignature = deviceSignature,
                    timestamp = timestamp
                )
            }

            info is CellInfoGsm -> {
                val id: CellIdentityGsm = info.cellIdentity
                val ss = info.cellSignalStrength
                val mcc = id.mccStringCompat()
                val mnc = id.mncStringCompat()
                val cid = id.cid.takeIf { it != Int.MAX_VALUE && it >= 0 }?.toString() ?: return null
                val lac = id.lac.takeIf { it != Int.MAX_VALUE && it >= 0 }?.toString() ?: "—"
                CellTowerLogEntity(
                    mcc = mcc,
                    mnc = mnc,
                    lacOrTac = lac,
                    cellId = cid,
                    pci = id.bsic.takeIf { it != Int.MAX_VALUE && it >= 0 }?.toString() ?: "—",
                    radioType = "GSM",
                    dbm = ss.dbm.coerceIn(-120, -40),
                    signalLevel = ss.level.coerceIn(0, 4),
                    isRegistered = info.isRegistered,
                    operatorName = CellTowerLookup.displayOperator(mcc, mnc, operatorFallback),
                    deviceSignature = deviceSignature,
                    timestamp = timestamp
                )
            }

            info is CellInfoWcdma -> {
                val id: CellIdentityWcdma = info.cellIdentity
                val ss = info.cellSignalStrength
                val mcc = id.mccStringCompat()
                val mnc = id.mncStringCompat()
                val cid = id.cid.takeIf { it != Int.MAX_VALUE && it >= 0 }?.toString() ?: return null
                val lac = id.lac.takeIf { it != Int.MAX_VALUE && it >= 0 }?.toString() ?: "—"
                CellTowerLogEntity(
                    mcc = mcc,
                    mnc = mnc,
                    lacOrTac = lac,
                    cellId = cid,
                    pci = id.psc.takeIf { it != Int.MAX_VALUE && it >= 0 }?.toString() ?: "—",
                    radioType = "WCDMA",
                    dbm = ss.dbm.coerceIn(-125, -40),
                    signalLevel = ss.level.coerceIn(0, 4),
                    isRegistered = info.isRegistered,
                    operatorName = CellTowerLookup.displayOperator(mcc, mnc, operatorFallback),
                    deviceSignature = deviceSignature,
                    timestamp = timestamp
                )
            }

            else -> null
        }
    }

    @Suppress("DEPRECATION")
    private fun CellIdentityLte.mccStringCompat(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) mccString ?: "—"
        else mcc.takeIf { it != Int.MAX_VALUE && it > 0 }?.toString() ?: "—"

    @Suppress("DEPRECATION")
    private fun CellIdentityLte.mncStringCompat(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) mncString ?: "—"
        else mnc.takeIf { it != Int.MAX_VALUE && it >= 0 }?.toString()?.padStart(2, '0') ?: "—"

    @Suppress("DEPRECATION")
    private fun CellIdentityGsm.mccStringCompat(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) mccString ?: "—"
        else mcc.takeIf { it != Int.MAX_VALUE && it > 0 }?.toString() ?: "—"

    @Suppress("DEPRECATION")
    private fun CellIdentityGsm.mncStringCompat(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) mncString ?: "—"
        else mnc.takeIf { it != Int.MAX_VALUE && it >= 0 }?.toString()?.padStart(2, '0') ?: "—"

    @Suppress("DEPRECATION")
    private fun CellIdentityWcdma.mccStringCompat(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) mccString ?: "—"
        else mcc.takeIf { it != Int.MAX_VALUE && it > 0 }?.toString() ?: "—"

    @Suppress("DEPRECATION")
    private fun CellIdentityWcdma.mncStringCompat(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) mncString ?: "—"
        else mnc.takeIf { it != Int.MAX_VALUE && it >= 0 }?.toString()?.padStart(2, '0') ?: "—"
}
