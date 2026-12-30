package com.example

import com.example.core.EmergencyServiceState
import com.example.core.HardwareSimState
import com.example.core.ImeiSecurityVault
import com.example.core.LanRouteResult
import com.example.core.LocalLanSignalTransport
import com.example.core.ShieldIntegrityState
import com.example.core.ShieldLevel
import com.example.core.SignalType
import com.example.core.SimLockCheckStatus
import com.example.data.RadarSettings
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
@Config(sdk = [35])
class ImeiSecurityVaultTest {

    private val testKey = ImeiSecurityVault.getOrCreateSigningKey("CM-UNIT-SALT")
    private val validImei = "490154203237518"

    @Test
    fun `hmac digest verifies matching imei and rejects wrong imei or salt`() {
        val digest = ImeiSecurityVault.computeImeiDigest(validImei, "CM-UNIT-SALT", testKey)
        assertFalse(digest.contains("490154"))
        assertTrue(ImeiSecurityVault.verifyImeiDigest(validImei, digest, "CM-UNIT-SALT", testKey))
        assertFalse(ImeiSecurityVault.verifyImeiDigest("490154203237519", digest, "CM-UNIT-SALT", testKey))
        assertFalse(ImeiSecurityVault.verifyImeiDigest(validImei, digest, "CM-OTHER-SALT", testKey))
    }

    @Test
    fun `integrity seal detects tampering with hash nodeId or operator lock`() {
        val digest = ImeiSecurityVault.computeImeiDigest(validImei, "CM-UNIT-SALT", testKey)
        val seal = ImeiSecurityVault.computeIntegritySeal(
            imeiHash = digest,
            virtualNodeId = "99-1234-567890-123",
            lockedOperatorMccMnc = "470-02",
            deviceSignature = "CM-UNIT-SALT",
            signingKey = testKey
        )
        val validSettings = RadarSettings(
            deviceSignature = "CM-UNIT-SALT",
            virtualNodeId = "99-1234-567890-123",
            lockedOperatorMccMnc = "470-02",
            imeiLockEnabled = true,
            lockedImeiHash = digest,
            imeiIntegritySeal = seal
        )

        assertEquals(ShieldIntegrityState.VALID, ImeiSecurityVault.verifyIntegrity(validSettings, testKey))
        assertEquals(
            ShieldIntegrityState.TAMPERED,
            ImeiSecurityVault.verifyIntegrity(validSettings.copy(virtualNodeId = "99-9999-000000-000"), testKey)
        )
        assertEquals(
            ShieldIntegrityState.TAMPERED,
            ImeiSecurityVault.verifyIntegrity(validSettings.copy(lockedOperatorMccMnc = "470-01"), testKey)
        )
        assertEquals(
            ShieldIntegrityState.TAMPERED,
            ImeiSecurityVault.verifyIntegrity(validSettings.copy(imeiIntegritySeal = ""), testKey)
        )
    }

    @Test
    fun `cooldown escalation and shield scoring evaluate all security states`() {
        assertEquals(0L, ImeiSecurityVault.nextLockoutDurationMs(4))
        assertEquals(30_000L, ImeiSecurityVault.nextLockoutDurationMs(5))
        assertEquals(30_000L, ImeiSecurityVault.nextLockoutDurationMs(7))
        assertEquals(120_000L, ImeiSecurityVault.nextLockoutDurationMs(8))
        assertEquals(10L, ImeiSecurityVault.remainingCooldownSeconds(20_000L, 10_500L))
        assertEquals(0L, ImeiSecurityVault.remainingCooldownSeconds(10_000L, 10_500L))

        val base = RadarSettings(virtualNodeId = "99-1234-567890-123")
        assertEquals(ShieldLevel.BASIC, ImeiSecurityVault.evaluateShield(base, ShieldIntegrityState.UNSET).level)

        val strong = base.copy(
            simLockEnabled = true,
            imeiLockEnabled = true,
            singleNodeLockEnabled = true,
            lockedNodeId = "99-1234-567890-123",
            screenPrivacyEnabled = true
        )
        val strongReport = ImeiSecurityVault.evaluateShield(strong, ShieldIntegrityState.VALID)
        assertEquals(4, strongReport.activeLayers)
        assertEquals(ShieldLevel.STRONG, strongReport.level)

        assertEquals(
            ShieldLevel.TAMPERED,
            ImeiSecurityVault.evaluateShield(strong, ShieldIntegrityState.TAMPERED).level
        )
        assertEquals(
            ShieldLevel.COOLDOWN,
            ImeiSecurityVault.evaluateShield(
                strong.copy(imeiLockoutUntilMs = 60_000L),
                ShieldIntegrityState.VALID,
                nowMs = 40_000L
            ).level
        )
    }

    @Test
    fun `device binding token and offline continuity bypass behave safely`() {
        val s1 = RadarSettings(
            deviceSignature = "CM-DEV1",
            virtualNodeId = "99-1111-222222-333",
            lockedOperatorMccMnc = "470-02",
            lockedImeiHash = "abc123"
        )
        val t1 = ImeiSecurityVault.computeDeviceBindingToken(s1, testKey)
        val t2 = ImeiSecurityVault.computeDeviceBindingToken(s1.copy(deviceSignature = "CM-DEV2"), testKey)
        assertTrue(t1.startsWith("BND-"))
        assertEquals(12, t1.length)
        assertNotEquals(t1, t2)

        assertTrue(
            ImeiSecurityVault.isOfflineCarrierRestricted(
                serviceState = EmergencyServiceState.EMERGENCY_ONLY,
                isAirplaneModeOn = false,
                simState = HardwareSimState.ABSENT
            )
        )
        assertFalse(
            ImeiSecurityVault.isOfflineCarrierRestricted(
                serviceState = EmergencyServiceState.IN_SERVICE,
                isAirplaneModeOn = false,
                simState = HardwareSimState.READY
            )
        )

        // Bypasses SIM_MISSING when carrier is offline/restricted, but NEVER on tamper or real SIM swap
        assertTrue(
            ImeiSecurityVault.shouldBypassSimGuardInOfflineMode(
                simLockStatus = SimLockCheckStatus.SIM_MISSING,
                simState = HardwareSimState.ABSENT,
                offlineCarrierRestricted = true,
                integrityState = ShieldIntegrityState.VALID
            )
        )
        assertFalse(
            ImeiSecurityVault.shouldBypassSimGuardInOfflineMode(
                simLockStatus = SimLockCheckStatus.OPERATOR_MISMATCH,
                simState = HardwareSimState.READY,
                offlineCarrierRestricted = true,
                integrityState = ShieldIntegrityState.VALID
            )
        )
        assertFalse(
            ImeiSecurityVault.shouldBypassSimGuardInOfflineMode(
                simLockStatus = SimLockCheckStatus.SIM_MISSING,
                simState = HardwareSimState.ABSENT,
                offlineCarrierRestricted = true,
                integrityState = ShieldIntegrityState.TAMPERED
            )
        )
    }

    @Test
    fun `signed offline lan packets verify intact payloads and reject tampering`() {
        val helloJson = LocalLanSignalTransport.serializePeerHello(
            callerId = "CM-PEER1",
            virtualNodeId = "99-1234-567890-123",
            towerKey = "470-02-2104-8287",
            serviceState = EmergencyServiceState.EMERGENCY_ONLY,
            signalDbm = -91,
            deviceSig = "CM-SIG1"
        )
        val parsedHello = LocalLanSignalTransport.parsePeerHello(helloJson, myCallerId = "CM-ME")
        assertNotNull(parsedHello)
        assertTrue(parsedHello!!.isAuthVerified)

        val tamperedHello = helloJson.replace("470-02-2104-8287", "470-01-9999-0000")
        assertNull(LocalLanSignalTransport.parsePeerHello(tamperedHello, myCallerId = "CM-ME"))

        val sigJson = LocalLanSignalTransport.serializeSignalPacket(
            packetId = "PKT-99",
            senderCallerId = "CM-PEER1",
            towerKey = "470-02-2104-8287",
            signalType = SignalType.RING,
            note = "Emergency check",
            targetCallerId = "CM-ME",
            senderSignalDbm = -88,
            deviceSig = "CM-SIG1",
            nodeId = "99-1234-567890-123"
        )
        val routeOk = LocalLanSignalTransport.routeIncomingPacket(sigJson, myCallerId = "CM-ME", myTowerKey = "470-02-2104-8287")
        assertTrue(routeOk is LanRouteResult.Deliver)

        val tamperedSig = sigJson.replace("Emergency check", "Spoofed payload")
        val routeBad = LocalLanSignalTransport.routeIncomingPacket(tamperedSig, myCallerId = "CM-ME", myTowerKey = "470-02-2104-8287")
        assertTrue(routeBad is LanRouteResult.Ignore)
    }
}
