package com.example

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.service.RadarForegroundService
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RadarForegroundServiceTest {

    @Test
    fun `foreground service starts tracks running state and stops cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val controller = Robolectric.buildService(
            RadarForegroundService::class.java,
            Intent(context, RadarForegroundService::class.java).apply {
                action = RadarForegroundService.ACTION_START
            }
        ).create().startCommand(0, 1)

        assertTrue(RadarForegroundService.isRunning.value)
        assertTrue(RadarForegroundService.stats.value.isRunning)

        controller.withIntent(
            Intent(context, RadarForegroundService::class.java).apply {
                action = RadarForegroundService.ACTION_STOP
            }
        ).startCommand(0, 2)

        assertFalse(RadarForegroundService.isRunning.value)
        controller.destroy()
    }
}
