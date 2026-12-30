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
    val netOffAlwaysActive: Boolean = false,
    val simLockEnabled: Boolean = false,
    val lockedSimFingerprint: String = "",
    val lockedOperatorMccMnc: String = "",
    val lockedOperatorLabel: String = "",
    val simPinLockHash: String = "",
    val singleNodeLockEnabled: Boolean = false,
    val lockedNodeId: String = "",
    val lockedPeerCallerId: String = "",
    val virtualTestNodeId: String = "",
    val imeiLockEnabled: Boolean = false,
    val lockedImeiHash: String = "",
    val lockedImeiMask: String = "",
    val imeiIntegritySeal: String = "",
    val imeiKeyBackedByKeystore: Boolean = false,
    val failedImeiAttempts: Int = 0,
    val imeiLockoutUntilMs: Long = 0L,
    val screenPrivacyEnabled: Boolean = false,
    val simBridgeAutoFailover: Boolean = true,
    val ecoRadioModeEnabled: Boolean = false,
    val pairedPeerCallerId: String = "",
    val pairedPeerNodeId: String = "",
    val pairedPeerBindToken: String = "",
    val remoteLockEnabled: Boolean = false,
    val isChangeLockedByPeer: Boolean = false
) {
    /**
     * Active software IMEI-style Node ID: switches to the labeled virtual test ID
     * while Radio Network Test (Sandbox) mode is ON, and restores the device's
     * persistent Node ID when turned OFF.
     */
    val effectiveNodeId: String
        get() = if (sandboxModeEnabled && virtualTestNodeId.isNotBlank()) virtualTestNodeId else virtualNodeId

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
            netOffAlwaysActive = prefs.getBoolean(KEY_NET_OFF_ALWAYS_ACTIVE, false),
            simLockEnabled = prefs.getBoolean(KEY_SIM_LOCK_ENABLED, false),
            lockedSimFingerprint = prefs.getString(KEY_SIM_LOCK_FP, "") ?: "",
            lockedOperatorMccMnc = prefs.getString(KEY_SIM_LOCK_OP, "") ?: "",
            lockedOperatorLabel = prefs.getString(KEY_SIM_LOCK_LABEL, "") ?: "",
            simPinLockHash = prefs.getString(KEY_SIM_PIN_HASH, "") ?: "",
            singleNodeLockEnabled = prefs.getBoolean(KEY_SINGLE_NODE_LOCK, false),
            lockedNodeId = prefs.getString(KEY_LOCKED_NODE_ID, "") ?: "",
            lockedPeerCallerId = prefs.getString(KEY_LOCKED_PEER_ID, "") ?: "",
            virtualTestNodeId = prefs.getString(KEY_VIRTUAL_TEST_NODE_ID, "") ?: "",
            imeiLockEnabled = prefs.getBoolean(KEY_IMEI_LOCK_ENABLED, false),
            lockedImeiHash = prefs.getString(KEY_LOCKED_IMEI_HASH, "") ?: "",
            lockedImeiMask = prefs.getString(KEY_LOCKED_IMEI_MASK, "") ?: "",
            imeiIntegritySeal = prefs.getString(KEY_IMEI_INTEGRITY_SEAL, "") ?: "",
            imeiKeyBackedByKeystore = prefs.getBoolean(KEY_IMEI_KEYSTORE_BACKED, false),
            failedImeiAttempts = prefs.getInt(KEY_FAILED_IMEI_ATTEMPTS, 0),
            imeiLockoutUntilMs = prefs.getLong(KEY_IMEI_LOCKOUT_UNTIL, 0L),
            screenPrivacyEnabled = prefs.getBoolean(KEY_SCREEN_PRIVACY, false),
            simBridgeAutoFailover = prefs.getBoolean(KEY_SIM_BRIDGE_FAILOVER, true),
            ecoRadioModeEnabled = prefs.getBoolean(KEY_ECO_RADIO_MODE, false),
            pairedPeerCallerId = prefs.getString(KEY_PAIRED_PEER_CALLER_ID, "") ?: "",
            pairedPeerNodeId = prefs.getString(KEY_PAIRED_PEER_NODE_ID, "") ?: "",
            pairedPeerBindToken = prefs.getString(KEY_PAIRED_PEER_BIND_TOKEN, "") ?: "",
            remoteLockEnabled = prefs.getBoolean(KEY_REMOTE_LOCK_ENABLED, false),
            isChangeLockedByPeer = prefs.getBoolean(KEY_IS_CHANGE_LOCKED_BY_PEER, false)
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

    fun setSimLock(fingerprint: String, mccMnc: String, label: String) {
        prefs.edit()
            .putBoolean(KEY_SIM_LOCK_ENABLED, true)
            .putString(KEY_SIM_LOCK_FP, fingerprint.trim())
            .putString(KEY_SIM_LOCK_OP, mccMnc.trim())
            .putString(KEY_SIM_LOCK_LABEL, label.trim())
            .apply()
        _settings.value = _settings.value.copy(
            simLockEnabled = true,
            lockedSimFingerprint = fingerprint.trim(),
            lockedOperatorMccMnc = mccMnc.trim(),
            lockedOperatorLabel = label.trim()
        )
    }

    fun clearSimLock() {
        prefs.edit()
            .putBoolean(KEY_SIM_LOCK_ENABLED, false)
            .remove(KEY_SIM_LOCK_FP)
            .remove(KEY_SIM_LOCK_OP)
            .remove(KEY_SIM_LOCK_LABEL)
            .apply()
        _settings.value = _settings.value.copy(
            simLockEnabled = false,
            lockedSimFingerprint = "",
            lockedOperatorMccMnc = "",
            lockedOperatorLabel = ""
        )
    }

    fun setSimPinHash(hash: String) {
        prefs.edit().putString(KEY_SIM_PIN_HASH, hash).apply()
        _settings.value = _settings.value.copy(simPinLockHash = hash)
    }

    fun setSingleNodeLock(nodeId: String, peerCallerId: String) {
        val cleanNode = nodeId.trim()
        val cleanPeer = peerCallerId.trim().uppercase()
        prefs.edit()
            .putBoolean(KEY_SINGLE_NODE_LOCK, true)
            .putString(KEY_LOCKED_NODE_ID, cleanNode)
            .putString(KEY_LOCKED_PEER_ID, cleanPeer)
            .apply()
        _settings.value = _settings.value.copy(
            singleNodeLockEnabled = true,
            lockedNodeId = cleanNode,
            lockedPeerCallerId = cleanPeer
        )
    }

    fun clearSingleNodeLock() {
        prefs.edit()
            .putBoolean(KEY_SINGLE_NODE_LOCK, false)
            .remove(KEY_LOCKED_NODE_ID)
            .remove(KEY_LOCKED_PEER_ID)
            .apply()
        _settings.value = _settings.value.copy(
            singleNodeLockEnabled = false,
            lockedNodeId = "",
            lockedPeerCallerId = ""
        )
    }

    fun setImeiLockWithSeal(
        hash: String,
        mask: String,
        seal: String,
        isKeystoreBacked: Boolean
    ) {
        prefs.edit()
            .putBoolean(KEY_IMEI_LOCK_ENABLED, true)
            .putString(KEY_LOCKED_IMEI_HASH, hash)
            .putString(KEY_LOCKED_IMEI_MASK, mask)
            .putString(KEY_IMEI_INTEGRITY_SEAL, seal)
            .putBoolean(KEY_IMEI_KEYSTORE_BACKED, isKeystoreBacked)
            .putInt(KEY_FAILED_IMEI_ATTEMPTS, 0)
            .putLong(KEY_IMEI_LOCKOUT_UNTIL, 0L)
            .apply()
        _settings.value = _settings.value.copy(
            imeiLockEnabled = true,
            lockedImeiHash = hash,
            lockedImeiMask = mask,
            imeiIntegritySeal = seal,
            imeiKeyBackedByKeystore = isKeystoreBacked,
            failedImeiAttempts = 0,
            imeiLockoutUntilMs = 0L
        )
    }

    fun updateImeiIntegritySeal(seal: String, isKeystoreBacked: Boolean) {
        prefs.edit()
            .putString(KEY_IMEI_INTEGRITY_SEAL, seal)
            .putBoolean(KEY_IMEI_KEYSTORE_BACKED, isKeystoreBacked)
            .apply()
        _settings.value = _settings.value.copy(
            imeiIntegritySeal = seal,
            imeiKeyBackedByKeystore = isKeystoreBacked
        )
    }

    fun recordFailedImeiAttempt(attempts: Int, lockoutUntilMs: Long) {
        prefs.edit()
            .putInt(KEY_FAILED_IMEI_ATTEMPTS, attempts)
            .putLong(KEY_IMEI_LOCKOUT_UNTIL, lockoutUntilMs)
            .apply()
        _settings.value = _settings.value.copy(
            failedImeiAttempts = attempts,
            imeiLockoutUntilMs = lockoutUntilMs
        )
    }

    fun setScreenPrivacy(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SCREEN_PRIVACY, enabled).apply()
        _settings.value = _settings.value.copy(screenPrivacyEnabled = enabled)
    }

    fun setSimBridgeAutoFailover(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SIM_BRIDGE_FAILOVER, enabled).apply()
        _settings.value = _settings.value.copy(simBridgeAutoFailover = enabled)
    }

    fun setEcoRadioMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ECO_RADIO_MODE, enabled).apply()
        _settings.value = _settings.value.copy(ecoRadioModeEnabled = enabled)
    }

    fun savePairedPeer(callerId: String, nodeId: String, bindToken: String) {
        val cid = callerId.trim().uppercase()
        val nid = nodeId.trim()
        val bnd = bindToken.trim().uppercase()
        prefs.edit()
            .putString(KEY_PAIRED_PEER_CALLER_ID, cid)
            .putString(KEY_PAIRED_PEER_NODE_ID, nid)
            .putString(KEY_PAIRED_PEER_BIND_TOKEN, bnd)
            .apply()
        _settings.value = _settings.value.copy(
            pairedPeerCallerId = cid,
            pairedPeerNodeId = nid,
            pairedPeerBindToken = bnd
        )
    }

    fun clearPairedPeer() {
        prefs.edit()
            .remove(KEY_PAIRED_PEER_CALLER_ID)
            .remove(KEY_PAIRED_PEER_NODE_ID)
            .remove(KEY_PAIRED_PEER_BIND_TOKEN)
            .putBoolean(KEY_REMOTE_LOCK_ENABLED, false)
            .putBoolean(KEY_IS_CHANGE_LOCKED_BY_PEER, false)
            .apply()
        _settings.value = _settings.value.copy(
            pairedPeerCallerId = "",
            pairedPeerNodeId = "",
            pairedPeerBindToken = "",
            remoteLockEnabled = false,
            isChangeLockedByPeer = false
        )
    }

    fun setRemoteLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_REMOTE_LOCK_ENABLED, enabled).apply()
        _settings.value = _settings.value.copy(remoteLockEnabled = enabled)
    }

    fun setChangeLockedByPeer(locked: Boolean) {
        prefs.edit().putBoolean(KEY_IS_CHANGE_LOCKED_BY_PEER, locked).apply()
        _settings.value = _settings.value.copy(isChangeLockedByPeer = locked)
    }

    fun clearImeiLock() {
        prefs.edit()
            .putBoolean(KEY_IMEI_LOCK_ENABLED, false)
            .remove(KEY_LOCKED_IMEI_HASH)
            .remove(KEY_LOCKED_IMEI_MASK)
            .remove(KEY_IMEI_INTEGRITY_SEAL)
            .putBoolean(KEY_IMEI_KEYSTORE_BACKED, false)
            .putInt(KEY_FAILED_IMEI_ATTEMPTS, 0)
            .putLong(KEY_IMEI_LOCKOUT_UNTIL, 0L)
            .apply()
        _settings.value = _settings.value.copy(
            imeiLockEnabled = false,
            lockedImeiHash = "",
            lockedImeiMask = "",
            imeiIntegritySeal = "",
            imeiKeyBackedByKeystore = false,
            failedImeiAttempts = 0,
            imeiLockoutUntilMs = 0L
        )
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
        if (enabled) {
            val testId = _settings.value.virtualTestNodeId.ifBlank { generateVirtualTestNodeId() }
            prefs.edit()
                .putBoolean(KEY_SANDBOX, true)
                .putString(KEY_VIRTUAL_TEST_NODE_ID, testId)
                .apply()
            _settings.value = _settings.value.copy(
                sandboxModeEnabled = true,
                virtualTestNodeId = testId
            )
        } else {
            prefs.edit()
                .putBoolean(KEY_SANDBOX, false)
                .remove(KEY_VIRTUAL_TEST_NODE_ID)
                .apply()
            _settings.value = _settings.value.copy(
                sandboxModeEnabled = false,
                virtualTestNodeId = ""
            )
        }
    }

    fun rotateVirtualTestNodeId(): String {
        val nextId = generateVirtualTestNodeId()
        prefs.edit().putString(KEY_VIRTUAL_TEST_NODE_ID, nextId).apply()
        _settings.value = _settings.value.copy(virtualTestNodeId = nextId)
        return nextId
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
        private const val KEY_SIM_LOCK_ENABLED = "sim_lock_enabled"
        private const val KEY_SIM_LOCK_FP = "sim_lock_fingerprint"
        private const val KEY_SIM_LOCK_OP = "sim_lock_operator"
        private const val KEY_SIM_LOCK_LABEL = "sim_lock_label"
        private const val KEY_SIM_PIN_HASH = "sim_pin_hash"
        private const val KEY_SINGLE_NODE_LOCK = "single_node_lock"
        private const val KEY_LOCKED_NODE_ID = "locked_node_id"
        private const val KEY_LOCKED_PEER_ID = "locked_peer_caller_id"
        private const val KEY_VIRTUAL_TEST_NODE_ID = "virtual_test_node_id"
        private const val KEY_IMEI_LOCK_ENABLED = "imei_lock_enabled"
        private const val KEY_LOCKED_IMEI_HASH = "locked_imei_hash"
        private const val KEY_LOCKED_IMEI_MASK = "locked_imei_mask"
        private const val KEY_IMEI_INTEGRITY_SEAL = "imei_integrity_seal"
        private const val KEY_IMEI_KEYSTORE_BACKED = "imei_keystore_backed"
        private const val KEY_FAILED_IMEI_ATTEMPTS = "failed_imei_attempts"
        private const val KEY_IMEI_LOCKOUT_UNTIL = "imei_lockout_until_ms"
        private const val KEY_SCREEN_PRIVACY = "screen_privacy_enabled"
        private const val KEY_SIM_BRIDGE_FAILOVER = "sim_bridge_auto_failover"
        private const val KEY_ECO_RADIO_MODE = "eco_radio_mode_enabled"
        private const val KEY_PAIRED_PEER_CALLER_ID = "paired_peer_caller_id"
        private const val KEY_PAIRED_PEER_NODE_ID = "paired_peer_node_id"
        private const val KEY_PAIRED_PEER_BIND_TOKEN = "paired_peer_bind_token"
        private const val KEY_REMOTE_LOCK_ENABLED = "remote_lock_enabled"
        private const val KEY_IS_CHANGE_LOCKED_BY_PEER = "is_change_locked_by_peer"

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

        /**
         * Generates a fresh private 99-prefixed virtual Node ID for Radio Network Test mode.
         */
        fun generateVirtualTestNodeId(seed: String = UUID.randomUUID().toString()): String {
            return generateVirtualNodeId("TEST-$seed")
        }
    }
}
