package com.example

import com.example.core.EmergencyServiceState
import com.example.core.HardwareSimState
import com.example.core.LinkPairingHelper
import com.example.core.ShieldIntegrityState
import com.example.core.SimSnapshot
import com.example.data.RadarSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LinkPairingHelperTest {

    @Test
    fun `buildPairLink excludes raw IMEI and verifies intact payloads while rejecting tampering`() {
        val link = LinkPairingHelper.buildPairLink(
            callerId = "CM-1A2B",
            nodeId = "99-1234-567890-123",
            bindToken = "BND-A1B2C3D4"
        )
        assertTrue(link.startsWith("cellmesh://pair?"))
        assertFalse(Regex("\\d{15}").containsMatchIn(link))

        val parsed = LinkPairingHelper.parseAndVerifyPairLink(link)
        assertNotNull(parsed)
        assertEquals("CM-1A2B", parsed!!.callerId)
        assertEquals("99-1234-567890-123", parsed.nodeId)
        assertEquals("BND-A1B2C3D4", parsed.bindToken)

        // Tampering any parameter breaks the signature tag
        assertNull(LinkPairingHelper.parseAndVerifyPairLink(link.replace("CM-1A2B", "CM-9999")))
        assertNull(LinkPairingHelper.parseAndVerifyPairLink(link.replace("BND-A1B2C3D4", "BND-00000000")))
        assertNull(LinkPairingHelper.parseAndVerifyPairLink("https://example.com/not-a-link"))
    }

    @Test
    fun `runLivePrivacyAudit passes cleanly when valid and flags tampered seals`() {
        val settings = RadarSettings(
            deviceSignature = "CM-DEV1",
            virtualCallerId = "CM-1A2B",
            virtualNodeId = "99-1234-567890-123",
            lockedImeiMask = "••-••••-••••-7518"
        )
        val sim = SimSnapshot(simState = HardwareSimState.ABSENT, operatorName = "No SIM")

        val validChecks = LinkPairingHelper.runLivePrivacyAudit(
            settings = settings,
            simSnapshot = sim,
            serviceState = EmergencyServiceState.EMERGENCY_ONLY,
            integrityState = ShieldIntegrityState.VALID,
            bindToken = "BND-A1B2C3D4"
        )
        assertEquals(4, validChecks.size)
        assertTrue(validChecks.all { it.passed })

        val tamperedChecks = LinkPairingHelper.runLivePrivacyAudit(
            settings = settings,
            simSnapshot = sim,
            serviceState = EmergencyServiceState.EMERGENCY_ONLY,
            integrityState = ShieldIntegrityState.TAMPERED,
            bindToken = "BND-A1B2C3D4"
        )
        assertFalse(tamperedChecks.first { it.id == "seal_and_carrier" }.passed)
    }
}
