package com.example.core

import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import android.provider.Settings

data class DeviceRadioStatus(
    val isAirplaneModeOn: Boolean = false,
    val isBluetoothOn: Boolean = false,
    val isHotspotOrLanReady: Boolean = false,
    val batteryPercent: Int = -1,
    val isCharging: Boolean = false,
    val isPowerSaveMode: Boolean = false
) {
    val hasActiveOfflineRadio: Boolean get() = isBluetoothOn || isHotspotOrLanReady

    val isPowerHealthyForRelay: Boolean
        get() = isCharging || (!isPowerSaveMode && (batteryPercent < 0 || batteryPercent >= 20))
}

object DeviceRadioMonitor {
    fun read(context: Context, lanInfo: LanNetworkInfo): DeviceRadioStatus {
        val appContext = context.applicationContext
        val airplaneMode = try {
            Settings.Global.getInt(
                appContext.contentResolver,
                Settings.Global.AIRPLANE_MODE_ON,
                0
            ) != 0
        } catch (_: Exception) {
            false
        }

        val btOn = try {
            val bm = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            bm?.adapter?.isEnabled == true
        } catch (_: Exception) {
            false
        }

        var batteryPct = -1
        var charging = false
        try {
            val batteryIntent = appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            if (batteryIntent != null) {
                val level = batteryIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = batteryIntent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                if (level >= 0 && scale > 0) {
                    batteryPct = (level * 100) / scale
                }
                val status = batteryIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL
            }
        } catch (_: Exception) {
        }

        val powerSave = try {
            val pm = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
            pm?.isPowerSaveMode == true
        } catch (_: Exception) {
            false
        }

        return DeviceRadioStatus(
            isAirplaneModeOn = airplaneMode,
            isBluetoothOn = btOn,
            isHotspotOrLanReady = lanInfo.isAvailable,
            batteryPercent = batteryPct,
            isCharging = charging,
            isPowerSaveMode = powerSave
        )
    }
}
