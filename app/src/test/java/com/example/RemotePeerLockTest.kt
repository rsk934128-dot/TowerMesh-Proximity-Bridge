package com.example

import android.app.Application
import androidx.lifecycle.ViewModelStore
import com.example.core.LocalLanSignalTransport
import com.example.core.PairLinkPayload
import com.example.core.PeerLockAction
import com.example.core.PeerLockCommand
import com.example.viewmodel.CellMeshViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RemotePeerLockTest {

    @Test
    fun `lock command verifies valid signature and rejects tampered or wrong-target packets`() {
        val json = LocalLanSignalTransport.serializeLockCommand(
            packetId = "LCK-1001",
            senderCallerId = "CM-CTRL01",
            targetCallerId = "CM-PEER02",
            action = PeerLockAction.LOCK,
            deviceSig = "CM-CTRL01",
            ts = 1_700_000_000_000L
        )
        val parsed = LocalLanSignalTransport.parseLockCommand(json, myCallerId = "CM-PEER02")
        assertNotNull(parsed)
        assertEquals(PeerLockAction.LOCK, parsed?.action)
        assertEquals("CM-CTRL01", parsed?.senderCallerId)

        // Wrong recipient must be ignored
        assertNull(LocalLanSignalTransport.parseLockCommand(json, myCallerId = "CM-OTHER3"))

        // Tampered action must fail authTag verification
        val tampered = json.replace("\"LOCK\"", "\"UNLOCK\"")
        assertNull(LocalLanSignalTransport.parseLockCommand(tampered, myCallerId = "CM-PEER02"))

        // Unsigned packet must be rejected
        val unsigned = """{"protocol":"cellmesh-lock-v1","packetId":"LCK-1","sender":"CM-CTRL01","target":"CM-PEER02","action":"LOCK","devSig":"CM-CTRL01","ts":1}"""
        assertNull(LocalLanSignalTransport.parseLockCommand(unsigned, myCallerId = "CM-PEER02"))
    }

    @Test
    fun `viewModel enforces consent authorized sender and blocks in-app changes when locked`() {
        val app: Application = RuntimeEnvironment.getApplication()
        val vm = CellMeshViewModel(app)
        try {
            val originalCallerId = vm.settings.value.virtualCallerId
            vm.savePairedPeer(
                PairLinkPayload(
                    callerId = "CM-CTRL99",
                    nodeId = "99-1111-222222-333",
                    bindToken = "BND-AAAA1111",
                    tag = "test"
                )
            )

            val lockFromCtrl = PeerLockCommand(
                packetId = "LCK-2001",
                senderCallerId = "CM-CTRL99",
                targetCallerId = originalCallerId,
                action = PeerLockAction.LOCK,
                deviceSig = "CM-CTRL99",
                timestamp = System.currentTimeMillis()
            )
            // Without consent, lock command is ignored
            vm.handleIncomingLockCommand(lockFromCtrl)
            assertFalse(vm.settings.value.isChangeLockedByPeer)

            // Enable explicit consent, then unauthorized sender must still be ignored
            vm.setRemoteLockConsent(true)
            val lockFromStranger = lockFromCtrl.copy(senderCallerId = "CM-EVIL00")
            vm.handleIncomingLockCommand(lockFromStranger)
            assertFalse(vm.settings.value.isChangeLockedByPeer)

            // Authorized paired controller locks changes
            vm.handleIncomingLockCommand(lockFromCtrl)
            assertTrue(vm.settings.value.isChangeLockedByPeer)

            // Sensitive in-app changes must be blocked while locked
            vm.setVirtualCallerId("CM-HACKED")
            assertEquals(originalCallerId, vm.settings.value.virtualCallerId)
            vm.clearPairedPeer()
            assertEquals("CM-CTRL99", vm.settings.value.pairedPeerCallerId)
            vm.setSimBridgeAutoFailover(false)
            assertTrue(vm.settings.value.simBridgeAutoFailover)

            // Authorized UNLOCK clears lock
            val unlockFromCtrl = lockFromCtrl.copy(packetId = "LCK-2002", action = PeerLockAction.UNLOCK)
            vm.handleIncomingLockCommand(unlockFromCtrl)
            assertFalse(vm.settings.value.isChangeLockedByPeer)

            // Local owner override also clears lock safely
            vm.handleIncomingLockCommand(lockFromCtrl)
            assertTrue(vm.settings.value.isChangeLockedByPeer)
            vm.localOverridePeerChangeLock()
            assertFalse(vm.settings.value.isChangeLockedByPeer)
        } finally {
            val store = ViewModelStore()
            store.put("vm", vm)
            store.clear()
        }
    }
}
