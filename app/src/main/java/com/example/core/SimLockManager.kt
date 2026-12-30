package com.example.core

import android.content.Context
import android.telephony.TelephonyManager
import com.example.data.RadarSettings
import java.security.MessageDigest
import java.util.Locale

enum class HardwareSimState(val code: String) {
    READY("READY"),
    ABSENT("ABSENT"),
    PIN_LOCKED("PIN_LOCKED"),
    PUK_LOCKED("PUK_LOCKED"),
    NETWORK_LOCKED("NET_LOCKED"),
    UNKNOWN("UNKNOWN");

    val isHardwareLocked: Boolean
        get() = this == PIN_LOCKED || this == PUK_LOCKED || this == NETWORK_LOCKED

    companion object {
        fun fromTelephonySimState(state: Int): HardwareSimState = when (state) {
            TelephonyManager.SIM_STATE_READY -> READY
            TelephonyManager.SIM_STATE_ABSENT -> ABSENT
            TelephonyManager.SIM_STATE_PIN_REQUIRED -> PIN_LOCKED
            TelephonyManager.SIM_STATE_PUK_REQUIRED -> PUK_LOCKED
            TelephonyManager.SIM_STATE_NETWORK_LOCKED -> NETWORK_LOCKED
            else -> UNKNOWN
        }
    }
}

enum class SimLockCheckStatus {
    DISABLED,
    MATCHED,
    SIM_MISSING,
    OPERATOR_MISMATCH,
    HARDWARE_LOCKED
}

data class SimSnapshot(
    val simState: HardwareSimState = HardwareSimState.UNKNOWN,
    val mccMnc: String = "",
    val operatorName: String = "No SIM",
    val countryIso: String = "",
    val fingerprint: String = ""
) {
    val hasSim: Boolean get() = simState == HardwareSimState.READY
}

/**
 * Software SIM & Operator Lock guard using only non-privileged Android TelephonyManager APIs.
 * Never reads privileged IMSI/ICCID and never attempts to alter hardware carrier/modem locks.
 */
object SimLockManager {

    fun readSnapshot(context: Context): SimSnapshot {
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            ?: return SimSnapshot(simState = HardwareSimState.UNKNOWN, operatorName = "No Telephony")

        val simState = try {
            HardwareSimState.fromTelephonySimState(tm.simState)
        } catch (_: SecurityException) {
            HardwareSimState.UNKNOWN
        }

        val rawSimOp = try {
            tm.simOperator?.trim().orEmpty()
        } catch (_: SecurityException) {
            ""
        }
        val rawNetOp = try {
            tm.networkOperator?.trim().orEmpty()
        } catch (_: SecurityException) {
            ""
        }
        val effectiveCode = rawSimOp.ifBlank { rawNetOp }
        val normalizedMccMnc = formatMccMnc(effectiveCode)

        val countryIso = try {
            tm.simCountryIso?.trim()?.uppercase(Locale.ROOT).orEmpty()
        } catch (_: SecurityException) {
            ""
        }

        val simName = try {
            tm.simOperatorName?.trim()?.takeIf { it.isNotBlank() }
                ?: tm.networkOperatorName?.trim()?.takeIf { it.isNotBlank() }
        } catch (_: SecurityException) {
            null
        }

        val parts = normalizedMccMnc.split("-")
        val resolvedName = if (parts.size == 2) {
            CellTowerLookup.displayOperator(parts[0], parts[1], simName ?: if (simState == HardwareSimState.READY) "Active Carrier" else "No SIM")
        } else {
            simName ?: if (simState == HardwareSimState.READY) "Active Carrier" else "No SIM"
        }

        val fingerprint = if (simState == HardwareSimState.READY || normalizedMccMnc.isNotBlank()) {
            computeFingerprint(normalizedMccMnc, countryIso, resolvedName)
        } else {
            ""
        }

        return SimSnapshot(
            simState = simState,
            mccMnc = normalizedMccMnc,
            operatorName = resolvedName,
            countryIso = countryIso,
            fingerprint = fingerprint
        )
    }

    fun formatMccMnc(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return if (digits.length >= 4) {
            "${digits.substring(0, 3)}-${CellTowerLookup.normalizeMnc(digits.substring(3))}"
        } else {
            ""
        }
    }

    fun computeFingerprint(mccMnc: String, countryIso: String, operatorName: String): String {
        val seed = "${mccMnc.trim()}|${countryIso.trim().uppercase(Locale.ROOT)}|${operatorName.trim().lowercase(Locale.ROOT)}"
        val digest = MessageDigest.getInstance("SHA-256").digest("cellmesh-simlock:$seed".toByteArray())
        val hex = digest.take(4).joinToString("") { "%02X".format(it) }
        return "SL-$hex"
    }

    fun evaluateStatus(
        snapshot: SimSnapshot,
        settings: RadarSettings,
        observedTowerMccMnc: String = ""
    ): SimLockCheckStatus {
        if (!settings.simLockEnabled) return SimLockCheckStatus.DISABLED
        if (snapshot.simState.isHardwareLocked) return SimLockCheckStatus.HARDWARE_LOCKED

        val lockedMccMnc = settings.lockedOperatorMccMnc.trim()
        val lockedFp = settings.lockedSimFingerprint.trim()

        // Operator-only lock (works even with No SIM by checking live tower MCC-MNC)
        if (lockedMccMnc.isNotBlank() && lockedFp.isBlank()) {
            val activeOp = snapshot.mccMnc.ifBlank { observedTowerMccMnc.trim() }
            return when {
                activeOp.isBlank() -> SimLockCheckStatus.SIM_MISSING
                activeOp.equals(lockedMccMnc, ignoreCase = true) -> SimLockCheckStatus.MATCHED
                else -> SimLockCheckStatus.OPERATOR_MISMATCH
            }
        }

        // Full SIM fingerprint lock
        if (!snapshot.hasSim) return SimLockCheckStatus.SIM_MISSING
        if (lockedMccMnc.isNotBlank() && snapshot.mccMnc.isNotBlank() &&
            !snapshot.mccMnc.equals(lockedMccMnc, ignoreCase = true)
        ) {
            return SimLockCheckStatus.OPERATOR_MISMATCH
        }
        if (lockedFp.isNotBlank() && snapshot.fingerprint.isNotBlank() &&
            !snapshot.fingerprint.equals(lockedFp, ignoreCase = true)
        ) {
            return SimLockCheckStatus.OPERATOR_MISMATCH
        }
        return SimLockCheckStatus.MATCHED
    }

    fun isValidPin(pin: String): Boolean {
        val clean = pin.trim()
        return clean.length in 4..6 && clean.all { it.isDigit() }
    }

    fun hashPin(pin: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("cellmesh-pin:$salt:${pin.trim()}".toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun verifyPin(inputPin: String, expectedHash: String, salt: String): Boolean {
        if (expectedHash.isBlank() || !isValidPin(inputPin)) return false
        return hashPin(inputPin, salt) == expectedHash
    }

    /**
     * Checks that the installation's private 15-digit software Node ID matches the locked ID.
     */
    fun isNodeIdentityMatched(settings: RadarSettings): Boolean {
        if (!settings.singleNodeLockEnabled || settings.lockedNodeId.isBlank()) return true
        return settings.effectiveNodeId == settings.lockedNodeId
    }

    /**
     * Enforces optional single-peer (1-to-1) lock for incoming RING/PING alerts.
     * Emergency SOS broadcasts are always allowed through for safety.
     */
    fun isSignalAllowedBySingleLock(
        senderCallerId: String,
        signalType: SignalType,
        settings: RadarSettings
    ): Boolean {
        if (!settings.singleNodeLockEnabled) return true
        val lockedPeer = settings.lockedPeerCallerId.trim()
        if (lockedPeer.isBlank()) return true
        if (signalType == SignalType.SOS) return true
        return senderCallerId.trim().equals(lockedPeer, ignoreCase = true)
    }

    /**
     * Validates a user-entered 15-digit IMEI using the standard Luhn (mod 10) checksum.
     * Never reads hardware IMEI via privileged Android APIs.
     */
    fun isValidImei(raw: String): Boolean {
        val digits = raw.filter { it.isDigit() }
        if (digits.length != 15) return false
        var sum = 0
        for (i in 0 until 15) {
            var d = digits[i] - '0'
            if (i % 2 == 1) {
                d *= 2
                if (d > 9) d -= 9
            }
            sum += d
        }
        return sum % 10 == 0
    }

    /**
     * Returns a privacy-safe masked display keeping only the last 4 digits.
     */
    fun imeiMask(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        val last4 = digits.takeLast(4).padStart(4, '•')
        return "••-••••-••••-$last4"
    }

    fun hashImei(raw: String, salt: String): String {
        val digits = raw.filter { it.isDigit() }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("cellmesh-imei:$salt:$digits".toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun verifyImei(input: String, expectedHash: String, salt: String): Boolean {
        if (expectedHash.isBlank() || !isValidImei(input)) return false
        val actual = hashImei(input, salt).toByteArray()
        val expected = expectedHash.toByteArray()
        return MessageDigest.isEqual(actual, expected)
    }
}
