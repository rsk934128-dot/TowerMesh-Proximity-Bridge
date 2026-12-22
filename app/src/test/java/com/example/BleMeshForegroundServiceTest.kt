package com.example

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.core.BleProximityManager
import com.example.core.SignalType
import com.example.service.BleMeshForegroundService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.charset.StandardCharsets

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BleMeshForegroundServiceTest {

    @Test
    fun `peer beacon codec fits legacy ble limits and sanitizes delimiter`() {
        val towerKey = "470-01-2140-4892104"
        val encoded = BleProximityManager.encodePeerBeacon("CM|ALPHA-9999", towerKey)
        assertTrue(encoded.toByteArray(StandardCharsets.UTF_8).size <= 20)

        val decoded = BleProximityManager.decodePeerBeacon(encoded)
        assertNotNull(decoded)
        assertEquals("CMALPHA-99", decoded?.callerId)
        assertEquals(BleProximityManager.shortTowerHash(towerKey), decoded?.towerHash)

        assertNull(BleProximityManager.decodePeerBeacon(""))
        assertNull(BleProximityManager.decodePeerBeacon("|ABC"))
    }

    @Test
    fun `ble mesh foreground service starts refreshes alerts and stops cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val startIntent = Intent(context, BleMeshForegroundService::class.java).apply {
            action = BleMeshForegroundService.ACTION_START
            putExtra(BleMeshForegroundService.EXTRA_CALLER_ID, "CM-TEST01")
            putExtra(BleMeshForegroundService.EXTRA_TOWER_KEY, "470-01-2140-4892104")
        }

        val controller = Robolectric.buildService(BleMeshForegroundService::class.java, startIntent)
            .create()
            .startCommand(0, 1)

        assertTrue(BleMeshForegroundService.isRunning.value)
        assertTrue(BleMeshForegroundService.stats.value.isRunning)

        // Refresh active Caller ID and Cell Tower hash without crashing
        val refreshIntent = Intent(context, BleMeshForegroundService::class.java).apply {
            action = BleMeshForegroundService.ACTION_REFRESH_BEACON
            putExtra(BleMeshForegroundService.EXTRA_CALLER_ID, "CM-TEST02")
            putExtra(BleMeshForegroundService.EXTRA_TOWER_KEY, "470-02-2140-4892109")
        }
        controller.get().onStartCommand(refreshIntent, 0, 2)
        assertTrue(BleMeshForegroundService.isRunning.value)

        // Dispatch targeted alert burst safely (returns false gracefully if BT hardware/perms absent)
        val alertIntent = Intent(context, BleMeshForegroundService::class.java).apply {
            action = BleMeshForegroundService.ACTION_BROADCAST_ALERT
            putExtra(BleMeshForegroundService.EXTRA_CALLER_ID, "CM-TEST02")
            putExtra(BleMeshForegroundService.EXTRA_TOWER_KEY, "470-02-2140-4892109")
            putExtra(BleMeshForegroundService.EXTRA_SIGNAL_TYPE, SignalType.RING.code)
            putExtra(BleMeshForegroundService.EXTRA_PACKET_ID, "SIG-BLE-TEST")
            putExtra(BleMeshForegroundService.EXTRA_TARGET_CALLER_ID, "CM-PEER99")
        }
        controller.get().onStartCommand(alertIntent, 0, 3)

        // Stop cleanly
        val stopIntent = Intent(context, BleMeshForegroundService::class.java).apply {
            action = BleMeshForegroundService.ACTION_STOP
        }
        controller.get().onStartCommand(stopIntent, 0, 4)

        assertFalse(BleMeshForegroundService.isRunning.value)
        assertFalse(BleMeshForegroundService.stats.value.isRunning)
        controller.destroy()
    }
}
