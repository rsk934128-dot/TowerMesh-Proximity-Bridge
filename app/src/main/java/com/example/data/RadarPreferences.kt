package com.example.data

import android.content.Context
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest
import java.util.UUID

enum class AppLanguage(val code: String) {
    BN("bn"),
    EN("en");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            if (code == "en") EN else BN
    }
}

enum class ThemeMode(val key: String) {
    DARK("dark"),
    LIGHT("light"),
    SYSTEM("system");

    companion object {
        fun fromKey(key: String?): ThemeMode = when (key) {
            "light" -> LIGHT
            "system" -> SYSTEM
            else -> DARK
        }
    }
}

data class RadarSettings(
    val syncEndpoint: String = DEFAULT_SYNC_ENDPOINT,
    val autoSyncEnabled: Boolean = true,
    val scanIntervalSeconds: Int = 30,
    val sandboxModeEnabled: Boolean = false,
    val language: AppLanguage = AppLanguage.BN,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val deviceSignature: String = "CM-000000",
    val virtualCallerId: String = "CM-000000",
    val virtualNodeId: String = "99-0000-000000-000",
    val autoRelayEnabled: Boolean = true,
    val netOffAlwaysActive: Boolean = false
) {
    companion object {
        const val DEFAULT_SYNC_ENDPOINT = "https://api.payguide-bd.com/v1/sync"
    }
}

class RadarPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<RadarSettings> = _settings.asStateFlow()

    private fun loadSettings(): RadarSettings {
        val signature = prefs.getString(KEY_DEVICE_SIG, null) ?: generateDeviceSignature().also {
            prefs.edit().putString(KEY_DEVICE_SIG, it).apply()
        }
        val callerId = prefs.getString(KEY_CALLER_ID, null)?.takeIf { it.isNotBlank() } ?: signature.also {
            prefs.edit().putString(KEY_CALLER_ID, it).apply()
        }
        return RadarSettings(
            syncEndpoint = prefs.getString(KEY_ENDPOINT, RadarSettings.DEFAULT_SYNC_ENDPOINT)
                ?: RadarSettings.DEFAULT_SYNC_ENDPOINT,
            autoSyncEnabled = prefs.getBoolean(KEY_AUTO_SYNC, true),
            scanIntervalSeconds = prefs.getInt(KEY_SCAN_INTERVAL, 30).coerceIn(10, 120),
            sandboxModeEnabled = prefs.getBoolean(KEY_SANDBOX, false),
            language = AppLanguage.fromCode(prefs.getString(KEY_LANG, "bn")),
            themeMode = ThemeMode.fromKey(prefs.getString(KEY_THEME, "dark")),
            deviceSignature = signature,
            virtualCallerId = callerId,
            virtualNodeId = generateVirtualNodeId(signature),
            autoRelayEnabled = prefs.getBoolean(KEY_AUTO_RELAY, true),
            netOffAlwaysActive = prefs.getBoolean(KEY_NET_OFF_ALWAYS_ACTIVE, false)
        )
    }

    fun updateEndpoint(url: String) {
        val trimmed = url.trim()
        prefs.edit().putString(KEY_ENDPOINT, trimmed).apply()
        _settings.value = _settings.value.copy(syncEndpoint = trimmed)
    }

    fun setVirtualCallerId(callerId: String) {
        val sanitized = callerId.trim().uppercase().take(16).ifBlank { _settings.value.deviceSignature }
        prefs.edit().putString(KEY_CALLER_ID, sanitized).apply()
        _settings.value = _settings.value.copy(virtualCallerId = sanitized)
    }

    fun setAutoRelay(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_RELAY, enabled).apply()
        _settings.value = _settings.value.copy(autoRelayEnabled = enabled)
    }

    fun setNetOffAlwaysActive(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NET_OFF_ALWAYS_ACTIVE, enabled).apply()
        _settings.value = _settings.value.copy(netOffAlwaysActive = enabled)
    }

    fun setAutoSync(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_SYNC, enabled).apply()
        _settings.value = _settings.value.copy(autoSyncEnabled = enabled)
    }

    fun setScanInterval(seconds: Int) {
        val clamped = seconds.coerceIn(10, 120)
        prefs.edit().putInt(KEY_SCAN_INTERVAL, clamped).apply()
        _settings.value = _settings.value.copy(scanIntervalSeconds = clamped)
    }

    fun setSandboxMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SANDBOX, enabled).apply()
        _settings.value = _settings.value.copy(sandboxModeEnabled = enabled)
    }

    fun setLanguage(language: AppLanguage) {
        prefs.edit().putString(KEY_LANG, language.code).apply()
        _settings.value = _settings.value.copy(language = language)
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.key).apply()
        _settings.value = _settings.value.copy(themeMode = mode)
    }

    private fun generateDeviceSignature(): String {
        val raw = "${Build.MANUFACTURER}-${Build.MODEL}-${UUID.randomUUID()}"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        val hex = digest.take(4).joinToString("") { "%02X".format(it) }
        return "CM-$hex"
    }

    companion object {
        private const val PREFS_NAME = "cellmesh_prefs"
        private const val KEY_ENDPOINT = "sync_endpoint"
        private const val KEY_AUTO_SYNC = "auto_sync"
        private const val KEY_AUTO_RELAY = "auto_relay"
        private const val KEY_NET_OFF_ALWAYS_ACTIVE = "net_off_always_active"
        private const val KEY_SCAN_INTERVAL = "scan_interval"
        private const val KEY_SANDBOX = "sandbox_mode"
        private const val KEY_LANG = "app_language"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_DEVICE_SIG = "device_signature"
        private const val KEY_CALLER_ID = "virtual_caller_id"

        /**
         * Derives a safe, software-only 15-digit IMEI-style mesh address from the app's
         * own generated device signature (never reads privileged hardware IMEI).
         */
        fun generateVirtualNodeId(deviceSignature: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest("cellmesh-node:$deviceSignature".toByteArray())
            val digits = buildString {
                append("99") // Private/virtual non-GSMA prefix so it never mimics a real TAC
                for (b in digest) {
                    if (length >= 15) break
                    append(((b.toInt() and 0xFF) % 10))
                }
            }.padEnd(15, '0')
            return "${digits.substring(0, 2)}-${digits.substring(2, 6)}-${digits.substring(6, 12)}-${digits.substring(12, 15)}"
        }
    }
}
