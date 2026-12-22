package com.example.core

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class SignalType(val code: String) {
    PING("PING"),
    RING("RING"),
    SOS("SOS");

    companion object {
        fun fromCode(code: String?): SignalType = when (code?.uppercase()) {
            "SOS" -> SOS
            "PING" -> PING
            else -> RING
        }
    }
}

data class IncomingSignalAlert(
    val packetId: String,
    val senderSignature: String,
    val signalType: SignalType,
    val transport: String, // "BLE P2P", "Wi-Fi LAN", "TEST RING"
    val towerKey: String,
    val isSameTower: Boolean,
    val note: String,
    val targetCallerId: String = "BROADCAST",
    val senderSignalDbm: Int? = null,
    val receivedAt: Long = System.currentTimeMillis()
)

class SignalAlertManager(context: Context) {
    private val appContext = context.applicationContext
    private val seenPacketIds = LinkedHashSet<String>()

    private var activeRingtone: Ringtone? = null
    private var activeToneGenerator: ToneGenerator? = null

    private val _activeAlert = MutableStateFlow<IncomingSignalAlert?>(null)
    val activeAlert: StateFlow<IncomingSignalAlert?> = _activeAlert.asStateFlow()

    init {
        createAlertChannel()
    }

    /**
     * Marks packetId as seen; returns true if it is new, false if duplicate.
     */
    @Synchronized
    fun markAndCheckNew(packetId: String): Boolean {
        if (seenPacketIds.contains(packetId)) return false
        seenPacketIds.add(packetId)
        if (seenPacketIds.size > 200) {
            val iter = seenPacketIds.iterator()
            if (iter.hasNext()) {
                iter.next()
                iter.remove()
            }
        }
        return true
    }

    fun triggerIncomingAlert(alert: IncomingSignalAlert, forceShow: Boolean = false) {
        if (!forceShow && !markAndCheckNew(alert.packetId)) return
        _activeAlert.value = alert
        startRingtoneAndVibration(alert.signalType)
        postAlertNotification(alert)
    }

    fun silenceAlert() {
        stopRingtone()
        stopVibration()
        cancelAlertNotification()
        _activeAlert.value = null
    }

    private fun startRingtoneAndVibration(type: SignalType) {
        stopRingtone()
        stopVibration()

        // Play system ringtone / notification sound
        try {
            val uri = when (type) {
                SignalType.SOS -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                SignalType.RING -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                SignalType.PING -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            }
            val ringtone = RingtoneManager.getRingtone(appContext, uri)
            if (ringtone != null) {
                ringtone.audioAttributes = AudioAttributes.Builder()
                    .setUsage(
                        if (type == SignalType.SOS) AudioAttributes.USAGE_ALARM
                        else AudioAttributes.USAGE_NOTIFICATION_RINGTONE
                    )
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ringtone.isLooping = type != SignalType.PING
                }
                ringtone.play()
                activeRingtone = ringtone
            } else {
                playToneFallback(type)
            }
        } catch (_: Exception) {
            playToneFallback(type)
        }

        // Vibrate pattern matching signal urgency
        try {
            val vibrator = getVibrator() ?: return
            if (!vibrator.hasVibrator()) return
            val pattern = when (type) {
                SignalType.SOS -> longArrayOf(0, 300, 150, 300, 150, 600, 250)
                SignalType.RING -> longArrayOf(0, 500, 350, 500, 350)
                SignalType.PING -> longArrayOf(0, 180, 120, 180)
            }
            val repeatIndex = if (type == SignalType.PING) -1 else 0
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, repeatIndex))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(pattern, repeatIndex)
            }
        } catch (_: Exception) {
            // Device may lack vibrator hardware
        }
    }

    private fun playToneFallback(type: SignalType) {
        try {
            val tg = ToneGenerator(AudioManager.STREAM_RING, 85)
            tg.startTone(
                if (type == SignalType.SOS) ToneGenerator.TONE_CDMA_EMERGENCY_RINGBACK
                else ToneGenerator.TONE_PROP_BEEP2,
                if (type == SignalType.PING) 350 else 1200
            )
            activeToneGenerator = tg
        } catch (_: Exception) {
        }
    }

    private fun stopRingtone() {
        try {
            activeRingtone?.stop()
        } catch (_: Exception) {
        }
        activeRingtone = null
        try {
            activeToneGenerator?.stopTone()
            activeToneGenerator?.release()
        } catch (_: Exception) {
        }
        activeToneGenerator = null
    }

    private fun stopVibration() {
        try {
            getVibrator()?.cancel()
        } catch (_: Exception) {
        }
    }

    private fun getVibrator(): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    private fun createAlertChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                ALERT_CHANNEL_ID,
                "CellMesh Ring & Signal Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "High-priority alerts for incoming offline/online Ring, Ping, and SOS signals."
                enableVibration(true)
            }
            val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.createNotificationChannel(channel)
        }
    }

    private fun postAlertNotification(alert: IncomingSignalAlert) {
        try {
            val openIntent = PendingIntent.getActivity(
                appContext,
                201,
                Intent(appContext, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val title = when (alert.signalType) {
                SignalType.SOS -> "SOS Signal • ${alert.senderSignature}"
                SignalType.RING -> "Incoming Ring • ${alert.senderSignature}"
                SignalType.PING -> "Mesh Ping • ${alert.senderSignature}"
            }
            val body = buildString {
                append(alert.transport)
                if (alert.isSameTower) append(" • Same Tower")
                if (alert.note.isNotBlank()) append(" — ${alert.note}")
            }
            val notif = NotificationCompat.Builder(appContext, ALERT_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_phone_call)
                .setContentTitle(title)
                .setContentText(body)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setAutoCancel(true)
                .setContentIntent(openIntent)
                .build()

            val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.notify(ALERT_NOTIF_ID, notif)
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS not yet granted on API 33+
        }
    }

    private fun cancelAlertNotification() {
        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.cancel(ALERT_NOTIF_ID)
    }

    companion object {
        const val ALERT_CHANNEL_ID = "cellmesh_alert_channel"
        const val ALERT_NOTIF_ID = 4205

        @Volatile
        private var INSTANCE: SignalAlertManager? = null

        fun getInstance(context: Context): SignalAlertManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: SignalAlertManager(context).also { INSTANCE = it }
            }
        }
    }
}
