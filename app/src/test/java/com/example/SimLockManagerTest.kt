package com.example

import com.example.core.HardwareSimState
import com.example.core.SignalType
import com.example.core.SimLockCheckStatus
import com.example.core.SimLockManager
import com.example.core.SimSnapshot
import com.example.data.RadarSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SimLockManagerTest {

    @Test
    fun `formatMccMnc and fingerprint normalize cleanly and deterministically`() {
        assertEquals("470-02", SimLockManager.formatMccMnc("47002"))
        assertEquals("470-01", SimLockManager.formatMccMnc("4701"))
        assertEquals("", SimLockManager.formatMccMnc("470"))

        val fp1 = SimLockManager.computeFingerprint("470-02", "bd", "Robi")
        val fp2 = SimLockManager.computeFingerprint("470-02", "BD", "robi")
        val fp3 = SimLockManager.computeFingerprint("470-01", "BD", "Grameenphone")
        assertTrue(fp1.matches(Regex("^SL-[0-9A-F]{8}$")))
        assertEquals(fp1, fp2)
        assertNotEquals(fp1, fp3)
    }

    @Test
    fun `evaluateStatus detects matched missing mismatch and hardware lock states`() {
        val robiFp = SimLockManager.computeFingerprint("470-02", "BD", "Robi")
        val robiSnap = SimSnapshot(
            simState = HardwareSimState.READY,
            mccMnc = "470-02",
            operatorName = "Robi",
            countryIso = "BD",
            fingerprint = robiFp
        )
        val gpSnap = SimSnapshot(
            simState = HardwareSimState.READY,
            mccMnc = "470-01",
            operatorName = "Grameenphone",
            countryIso = "BD",
            fingerprint = SimLockManager.computeFingerprint("470-01", "BD", "Grameenphone")
        )
        val absentSnap = SimSnapshot(simState = HardwareSimState.ABSENT, operatorName = "No SIM")
        val hwLockedSnap = SimSnapshot(simState = HardwareSimState.PIN_LOCKED, operatorName = "Locked")

        val simLockedSettings = RadarSettings(
            simLockEnabled = true,
            lockedSimFingerprint = robiFp,
            lockedOperatorMccMnc = "470-02",
            lockedOperatorLabel = "Robi"
        )

        assertEquals(SimLockCheckStatus.DISABLED, SimLockManager.evaluateStatus(robiSnap, RadarSettings()))
        assertEquals(SimLockCheckStatus.MATCHED, SimLockManager.evaluateStatus(robiSnap, simLockedSettings))
        assertEquals(SimLockCheckStatus.OPERATOR_MISMATCH, SimLockManager.evaluateStatus(gpSnap, simLockedSettings))
        assertEquals(SimLockCheckStatus.SIM_MISSING, SimLockManager.evaluateStatus(absentSnap, simLockedSettings))
        assertEquals(SimLockCheckStatus.HARDWARE_LOCKED, SimLockManager.evaluateStatus(hwLockedSnap, simLockedSettings))

        // Operator-only lock works even with No SIM using observed tower MCC-MNC
        val opOnlySettings = RadarSettings(
            simLockEnabled = true,
            lockedSimFingerprint = "",
            lockedOperatorMccMnc = "470-02",
            lockedOperatorLabel = "Robi"
        )
        assertEquals(
            SimLockCheckStatus.MATCHED,
            SimLockManager.evaluateStatus(absentSnap, opOnlySettings, observedTowerMccMnc = "470-02")
        )
        assertEquals(
            SimLockCheckStatus.OPERATOR_MISMATCH,
            SimLockManager.evaluateStatus(absentSnap, opOnlySettings, observedTowerMccMnc = "470-01")
        )
    }

    @Test
    fun `pin hashing and verification enforce 4 to 6 digits with salt`() {
        assertFalse(SimLockManager.isValidPin("123"))
        assertFalse(SimLockManager.isValidPin("12ab"))
        assertFalse(SimLockManager.isValidPin("1234567"))
        assertTrue(SimLockManager.isValidPin("2580"))
        assertTrue(SimLockManager.isValidPin("987654"))

        val hash = SimLockManager.hashPin("2580", "CM-SALT1")
        assertNotEquals("2580", hash)
        assertTrue(SimLockManager.verifyPin("2580", hash, "CM-SALT1"))
        assertFalse(SimLockManager.verifyPin("2581", hash, "CM-SALT1"))
        assertFalse(SimLockManager.verifyPin("2580", hash, "CM-OTHER"))
    }

    @Test
    fun `singleNodeLock verifies node identity and enforces 1 to 1 peer filter with sos bypass`() {
        val unlocked = RadarSettings(virtualNodeId = "99-1234-567890-123")
        assertTrue(SimLockManager.isNodeIdentityMatched(unlocked))
        assertTrue(SimLockManager.isSignalAllowedBySingleLock("CM-ANYONE", SignalType.RING, unlocked))

        val locked = RadarSettings(
            virtualNodeId = "99-1234-567890-123",
            singleNodeLockEnabled = true,
            lockedNodeId = "99-1234-567890-123",
            lockedPeerCallerId = "CM-PEER1"
        )
        assertTrue(SimLockManager.isNodeIdentityMatched(locked))
        assertFalse(SimLockManager.isNodeIdentityMatched(locked.copy(virtualNodeId = "99-9999-000000-000")))

        assertTrue(SimLockManager.isSignalAllowedBySingleLock("CM-PEER1", SignalType.RING, locked))
        assertTrue(SimLockManager.isSignalAllowedBySingleLock("cm-peer1", SignalType.PING, locked))
        assertFalse(SimLockManager.isSignalAllowedBySingleLock("CM-STRANGER", SignalType.RING, locked))
        assertFalse(SimLockManager.isSignalAllowedBySingleLock("CM-STRANGER", SignalType.PING, locked))
        // Emergency SOS must always bypass single-peer filter for safety
        assertTrue(SimLockManager.isSignalAllowedBySingleLock("CM-STRANGER", SignalType.SOS, locked))
    }

    @Test
    fun `radioNetworkTest switches effectiveNodeId and updates singleNodeLock match state`() {
        val liveId = "99-1111-222222-333"
        val testId = "99-4444-555555-666"
        val liveSettings = RadarSettings(
            virtualNodeId = liveId,
            sandboxModeEnabled = false,
            virtualTestNodeId = testId,
            singleNodeLockEnabled = true,
            lockedNodeId = liveId
        )
        assertEquals(liveId, liveSettings.effectiveNodeId)
        assertTrue(SimLockManager.isNodeIdentityMatched(liveSettings))

        val testModeSettings = liveSettings.copy(sandboxModeEnabled = true)
        assertEquals(testId, testModeSettings.effectiveNodeId)
        assertFalse(SimLockManager.isNodeIdentityMatched(testModeSettings))

        // Restoring Radio Network Test to OFF brings back the live Node ID match
        val restored = testModeSettings.copy(sandboxModeEnabled = false, virtualTestNodeId = "")
        assertEquals(liveId, restored.effectiveNodeId)
        assertTrue(SimLockManager.isNodeIdentityMatched(restored))
    }

    @Test
    fun `imei validation masking hashing and verification use Luhn and salt`() {
        val validImei = "490154203237518" // standard Luhn-valid 15-digit test vector
        val formattedValid = "49-015420-323751-8"
        val badCheckDigit = "490154203237519"
        val tooShort = "49015420323751"

        assertTrue(SimLockManager.isValidImei(validImei))
        assertTrue(SimLockManager.isValidImei(formattedValid))
        assertFalse(SimLockManager.isValidImei(badCheckDigit))
        assertFalse(SimLockManager.isValidImei(tooShort))
        assertFalse(SimLockManager.isValidImei("49015420323751A"))

        assertEquals("••-••••-••••-7518", SimLockManager.imeiMask(validImei))

        val hash = SimLockManager.hashImei(formattedValid, "CM-TEST1")
        assertFalse(hash.contains("490154"))
        assertTrue(SimLockManager.verifyImei(validImei, hash, "CM-TEST1"))
        assertFalse(SimLockManager.verifyImei(badCheckDigit, hash, "CM-TEST1"))
        assertFalse(SimLockManager.verifyImei(validImei, hash, "CM-OTHER"))
    }
}
