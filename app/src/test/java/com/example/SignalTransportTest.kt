package com.example

import com.example.core.BleProximityManager
import com.example.core.LanRouteResult
import com.example.core.LocalLanSignalTransport
import com.example.core.SignalType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SignalTransportTest {

    @Test
    fun `ble alert beacon encodes decodes matches tower and filters self`() {
        val tower = "470-01-2140-4892104"
        val encoded = BleProximityManager.encodeAlertBeacon(
            signalType = SignalType.SOS,
            deviceSignature = "CM-ALPHA1",
            towerKey = tower,
            packetId = "SIG-12AB9"
        )

        // Same device must ignore its own alert beacon
        val selfEcho = BleProximityManager.decodeAlertBeacon(
            payload = encoded,
            myDeviceSignature = "CM-ALPHA1",
            myTowerKey = tower
        )
        assertNull(selfEcho)

        // Another device under the same tower receives SOS with isSameTower = true
        val received = BleProximityManager.decodeAlertBeacon(
            payload = encoded,
            myDeviceSignature = "CM-BRAVO2",
            myTowerKey = tower
        )
        assertNotNull(received)
        assertEquals(SignalType.SOS, received?.signalType)
        assertEquals("BLE P2P", received?.transport)
        assertTrue(received?.isSameTower == true)
    }

    @Test
    fun `lan udp signal packet serializes parses matches tower and ignores self echo`() {
        val tower = "470-03-1122-77412"
        val json = LocalLanSignalTransport.serializeSignalPacket(
            packetId = "SIG-9999",
            senderCallerId = "CM-NODE1",
            towerKey = tower,
            signalType = SignalType.RING,
            note = "Call me back",
            targetCallerId = "BROADCAST",
            senderSignalDbm = -79
        )

        assertNull(LocalLanSignalTransport.parseSignalPacket(json, "CM-NODE1", tower))

        val parsed = LocalLanSignalTransport.parseSignalPacket(json, "CM-NODE2", tower)
        assertNotNull(parsed)
        assertEquals(SignalType.RING, parsed?.signalType)
        assertEquals("Hotspot / LAN", parsed?.transport)
        assertEquals("Call me back", parsed?.note)
        assertEquals(-79, parsed?.senderSignalDbm)
        assertTrue(parsed?.isSameTower == true)

        // Targeted direct ring must only trigger on the matching Virtual Caller ID
        val directJson = LocalLanSignalTransport.serializeSignalPacket(
            packetId = "SIG-DIRECT-1",
            senderCallerId = "CM-NODE1",
            towerKey = tower,
            signalType = SignalType.RING,
            note = "Direct ring",
            targetCallerId = "CM-VIP01",
            senderSignalDbm = -72
        )
        assertNull(LocalLanSignalTransport.parseSignalPacket(directJson, "CM-OTHER", tower))
        val matched = LocalLanSignalTransport.parseSignalPacket(directJson, "CM-VIP01", tower)
        assertNotNull(matched)
        assertEquals("CM-VIP01", matched?.targetCallerId)
        assertEquals(-72, matched?.senderSignalDbm)
    }

    @Test
    fun `multi hop lan relay forwards targeted packet and respects max hops`() {
        val tower = "470-01-2140-4892104"
        // Node A sends RING targeted at Node C (hops = 0)
        val hop0Json = LocalLanSignalTransport.serializeSignalPacket(
            packetId = "SIG-HOP-1",
            senderCallerId = "CM-NODE-A",
            towerKey = tower,
            signalType = SignalType.RING,
            note = "Multi-hop ping",
            targetCallerId = "CM-NODE-C",
            senderSignalDbm = -81,
            hops = 0
        )

        // Node B is an intermediate peer -> must Forward with nextHopCount = 1
        val nodeBRoute = LocalLanSignalTransport.routeIncomingPacket(hop0Json, "CM-NODE-B", tower)
        assertTrue(nodeBRoute is LanRouteResult.Forward)
        val forward = nodeBRoute as LanRouteResult.Forward
        assertEquals(1, forward.nextHopCount)
        assertEquals("CM-NODE-C", forward.targetCallerId)

        // Node B re-broadcasts with hops = 1 -> Node C receives Deliver with Hotspot Relay label
        val hop1Json = LocalLanSignalTransport.serializeSignalPacket(
            packetId = forward.packetId,
            senderCallerId = forward.senderCallerId,
            towerKey = forward.towerKey,
            signalType = forward.signalType,
            note = forward.note,
            targetCallerId = forward.targetCallerId,
            senderSignalDbm = forward.senderSignalDbm,
            hops = forward.nextHopCount
        )
        val nodeCRoute = LocalLanSignalTransport.routeIncomingPacket(hop1Json, "CM-NODE-C", tower)
        assertTrue(nodeCRoute is LanRouteResult.Deliver)
        val delivered = nodeCRoute as LanRouteResult.Deliver
        assertEquals(1, delivered.hops)
        assertEquals("Hotspot Relay (Hop 1)", delivered.alert.transport)
        assertEquals("CM-NODE-C", delivered.alert.targetCallerId)

        // Packet reaching MAX_HOPS for another Caller ID must be ignored
        val maxHopJson = LocalLanSignalTransport.serializeSignalPacket(
            packetId = "SIG-HOP-MAX",
            senderCallerId = "CM-NODE-A",
            towerKey = tower,
            signalType = SignalType.SOS,
            note = "Expired hop",
            targetCallerId = "CM-NODE-C",
            hops = LocalLanSignalTransport.MAX_HOPS
        )
        val ignored = LocalLanSignalTransport.routeIncomingPacket(maxHopJson, "CM-NODE-B", tower)
        assertTrue(ignored is LanRouteResult.Ignore)
    }

    @Test
    fun `ble targeted alert beacon delivers only to matching caller id`() {
        val tower = "470-01-2140-4892104"
        val encoded = BleProximityManager.encodeAlertBeacon(
            signalType = SignalType.RING,
            deviceSignature = "CM-ALPHA1",
            towerKey = tower,
            packetId = "SIG-TGT-7",
            targetCallerId = "CM-TARGET9"
        )

        // Bystander must not trigger ring for someone else's targeted BLE beacon
        val bystander = BleProximityManager.decodeAlertBeacon(
            payload = encoded,
            myDeviceSignature = "CM-OTHER5",
            myTowerKey = tower
        )
        assertNull(bystander)

        // Intended recipient matches targetHash and receives RING
        val recipient = BleProximityManager.decodeAlertBeacon(
            payload = encoded,
            myDeviceSignature = "CM-TARGET9",
            myTowerKey = tower
        )
        assertNotNull(recipient)
        assertEquals(SignalType.RING, recipient?.signalType)
        assertEquals("CM-TARGET9", recipient?.targetCallerId)
        assertTrue(recipient?.isSameTower == true)
    }
}
