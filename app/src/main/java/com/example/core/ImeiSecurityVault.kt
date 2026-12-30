package com.example.core

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.example.data.RadarSettings
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

enum class ShieldIntegrityState {
    UNSET,
    VALID,
    TAMPERED
}

enum class ShieldLevel {
    BASIC,
    MEDIUM,
    STRONG,
    COOLDOWN,
    TAMPERED
}

sealed class ImeiUnlockResult {
    data object Success : ImeiUnlockResult()
    data class Mismatch(val attemptsUsed: Int, val remainingBeforeCooldown: Int) : ImeiUnlockResult()
    data class RateLimited(val remainingSeconds: Long) : ImeiUnlockResult()
    data object Tampered : ImeiUnlockResult()
}

data class SecurityShieldReport(
    val layerSimActive: Boolean = false,
    val layerImeiActive: Boolean = false,
    val layerNodeActive: Boolean = false,
    val layerPrivacyActive: Boolean = false,
    val integrityState: ShieldIntegrityState = ShieldIntegrityState.UNSET,
    val isKeystoreBacked: Boolean = false,
    val cooldownSecondsRemaining: Long = 0L,
    val level: ShieldLevel = ShieldLevel.BASIC,
    val deviceBindingToken: String = "",
    val offlineContinuityActive: Boolean = false
) {
    val activeLayers: Int
        get() = listOf(layerSimActive, layerImeiActive, layerNodeActive, layerPrivacyActive).count { it }
}

/**
 * Defense-in-depth local vault for CellMesh's manual 15-digit IMEI Lock:
 * 1. Hardware-backed Android Keystore HMAC-SHA256 key when running on Android devices.
 * 2. Tamper-evident multi-layer integrity seal binding IMEI hash + Node ID + Operator MCC-MNC.
 * 3. Persistent brute-force lockout cooldown after repeated failed unlock attempts.
 */
object ImeiSecurityVault {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "cellmesh_imei_shield_hmac_v1"
    private const val HMAC_ALGO = "HmacSHA256"

    const val COOLDOWN_THRESHOLD = 5
    const val COOLDOWN_SHORT_MS = 30_000L
    const val COOLDOWN_LONG_MS = 120_000L

    data class SigningKey(
        val key: SecretKey,
        val isHardwareKeystore: Boolean
    )

    fun getOrCreateSigningKey(fallbackSalt: String): SigningKey {
        val ksKey = runCatching {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) {
                existing
            } else {
                val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, ANDROID_KEYSTORE)
                val spec = KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
                ).build()
                generator.init(spec)
                generator.generateKey()
            }
        }.getOrNull()

        if (ksKey != null) {
            return SigningKey(key = ksKey, isHardwareKeystore = true)
        }

        // Fallback used only on non-Android JVM unit tests or restricted environments without AndroidKeyStore
        val derived = MessageDigest.getInstance("SHA-256")
            .digest("cellmesh-vault-fallback:$fallbackSalt".toByteArray())
        return SigningKey(key = SecretKeySpec(derived, HMAC_ALGO), isHardwareKeystore = false)
    }

    fun hmacHex(message: String, signingKey: SigningKey): String {
        val bytes = message.toByteArray(Charsets.UTF_8)
        val raw = runCatching {
            val mac = Mac.getInstance(HMAC_ALGO).apply { init(signingKey.key) }
            mac.doFinal(bytes)
        }.getOrElse {
            val fallbackKeyBytes = MessageDigest.getInstance("SHA-256")
                .digest("cellmesh-vault-runtime-fallback".toByteArray(Charsets.UTF_8))
            val mac = Mac.getInstance(HMAC_ALGO).apply {
                init(SecretKeySpec(fallbackKeyBytes, HMAC_ALGO))
            }
            mac.doFinal(bytes)
        }
        return raw.joinToString("") { "%02x".format(it) }
    }

    fun computeImeiDigest(rawImei: String, deviceSalt: String, signingKey: SigningKey): String {
        val digits = rawImei.filter(Char::isDigit)
        return hmacHex("imei:$deviceSalt:$digits", signingKey)
    }

    fun verifyImeiDigest(
        rawImei: String,
        expectedHash: String,
        deviceSalt: String,
        signingKey: SigningKey
    ): Boolean {
        if (expectedHash.isBlank() || !SimLockManager.isValidImei(rawImei)) return false
        val actual = computeImeiDigest(rawImei, deviceSalt, signingKey).toByteArray(Charsets.UTF_8)
        val expected = expectedHash.toByteArray(Charsets.UTF_8)
        return MessageDigest.isEqual(actual, expected)
    }

    /**
     * Binds the IMEI lock hash together with the app's Node ID, SIM operator lock, and device signature.
     * Any external edit to one of these values invalidates the seal.
     */
    fun computeIntegritySeal(
        imeiHash: String,
        virtualNodeId: String,
        lockedOperatorMccMnc: String,
        deviceSignature: String,
        signingKey: SigningKey
    ): String {
        val payload = listOf(
            "seal-v1",
            imeiHash.trim(),
            virtualNodeId.trim(),
            lockedOperatorMccMnc.trim(),
            deviceSignature.trim()
        ).joinToString("|")
        return hmacHex(payload, signingKey)
    }

    fun verifyIntegrity(settings: RadarSettings, signingKey: SigningKey): ShieldIntegrityState {
        if (!settings.imeiLockEnabled || settings.lockedImeiHash.isBlank()) {
            return ShieldIntegrityState.UNSET
        }
        if (settings.imeiIntegritySeal.isBlank()) {
            return ShieldIntegrityState.TAMPERED
        }
        val expected = computeIntegritySeal(
            imeiHash = settings.lockedImeiHash,
            virtualNodeId = settings.virtualNodeId,
            lockedOperatorMccMnc = settings.lockedOperatorMccMnc,
            deviceSignature = settings.deviceSignature,
            signingKey = signingKey
        ).toByteArray(Charsets.UTF_8)
        val actual = settings.imeiIntegritySeal.toByteArray(Charsets.UTF_8)
        return if (MessageDigest.isEqual(actual, expected)) {
            ShieldIntegrityState.VALID
        } else {
            ShieldIntegrityState.TAMPERED
        }
    }

    fun remainingCooldownSeconds(lockoutUntilMs: Long, nowMs: Long = System.currentTimeMillis()): Long {
        if (lockoutUntilMs <= nowMs) return 0L
        return ((lockoutUntilMs - nowMs) + 999L) / 1000L
    }

    fun nextLockoutDurationMs(failedAttempts: Int): Long = when {
        failedAttempts >= COOLDOWN_THRESHOLD + 3 -> COOLDOWN_LONG_MS
        failedAttempts >= COOLDOWN_THRESHOLD -> COOLDOWN_SHORT_MS
        else -> 0L
    }

    /**
     * Produces a short, deterministic binding token proving the app's device signature
     * is bound to its Node ID, optional IMEI lock hash, and SIM operator lock.
     */
    fun computeDeviceBindingToken(settings: RadarSettings, signingKey: SigningKey): String {
        val payload = listOf(
            "bind-v1",
            settings.deviceSignature.trim(),
            settings.virtualNodeId.trim(),
            settings.lockedImeiHash.trim(),
            settings.lockedOperatorMccMnc.trim()
        ).joinToString("|")
        val hex = hmacHex(payload, signingKey).take(8).uppercase()
        return "BND-$hex"
    }

    /**
     * True when the device has no active cellular carrier service (e.g. No SIM,
     * Airplane Mode, Emergency-Only, Out-of-Service, or modem network lock).
     */
    fun isOfflineCarrierRestricted(
        serviceState: EmergencyServiceState,
        isAirplaneModeOn: Boolean,
        simState: HardwareSimState
    ): Boolean {
        if (isAirplaneModeOn) return true
        return serviceState == EmergencyServiceState.EMERGENCY_ONLY ||
            serviceState == EmergencyServiceState.OUT_OF_SERVICE ||
            serviceState == EmergencyServiceState.POWER_OFF ||
            simState == HardwareSimState.ABSENT ||
            simState == HardwareSimState.NETWORK_LOCKED
    }

    /**
     * Allows local Hotspot/LAN + BLE emergency mesh to keep working uninterrupted when
     * cellular carrier service is missing/restricted in offline mode — while still enforcing
     * PIN locks on real unauthorized SIM swaps (READY + OPERATOR_MISMATCH) and tampered seals.
     */
    fun shouldBypassSimGuardInOfflineMode(
        simLockStatus: SimLockCheckStatus,
        simState: HardwareSimState,
        offlineCarrierRestricted: Boolean,
        integrityState: ShieldIntegrityState
    ): Boolean {
        if (integrityState == ShieldIntegrityState.TAMPERED) return false
        if (simLockStatus == SimLockCheckStatus.OPERATOR_MISMATCH && simState == HardwareSimState.READY) {
            return false
        }
        return offlineCarrierRestricted && simLockStatus == SimLockCheckStatus.SIM_MISSING
    }

    /**
     * Computes a compact 12-hex-char integrity tag bound to the sender's device signature
     * and packet payload so tampered offline LAN/Hotspot packets can be rejected.
     */
    fun computeOfflinePacketTag(fields: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("cellmesh-offline-sig-v1|$fields".toByteArray(Charsets.UTF_8))
        return digest.take(6).joinToString("") { "%02x".format(it) }
    }

    fun verifyOfflinePacketTag(fields: String, expectedTag: String): Boolean {
        val clean = expectedTag.trim().lowercase()
        if (clean.isBlank()) return false
        val actual = computeOfflinePacketTag(fields).toByteArray(Charsets.UTF_8)
        val expected = clean.toByteArray(Charsets.UTF_8)
        return MessageDigest.isEqual(actual, expected)
    }

    fun evaluateShield(
        settings: RadarSettings,
        integrityState: ShieldIntegrityState,
        nowMs: Long = System.currentTimeMillis(),
        deviceBindingToken: String = "",
        offlineContinuityActive: Boolean = false
    ): SecurityShieldReport {
        val cooldownSec = remainingCooldownSeconds(settings.imeiLockoutUntilMs, nowMs)
        val layerSim = settings.simLockEnabled
        val layerImei = settings.imeiLockEnabled && integrityState == ShieldIntegrityState.VALID
        val layerNode = settings.singleNodeLockEnabled && SimLockManager.isNodeIdentityMatched(settings)
        val layerPrivacy = settings.screenPrivacyEnabled && integrityState != ShieldIntegrityState.TAMPERED
        val active = listOf(layerSim, layerImei, layerNode, layerPrivacy).count { it }

        val level = when {
            integrityState == ShieldIntegrityState.TAMPERED -> ShieldLevel.TAMPERED
            cooldownSec > 0L -> ShieldLevel.COOLDOWN
            active >= 3 -> ShieldLevel.STRONG
            active == 2 -> ShieldLevel.MEDIUM
            else -> ShieldLevel.BASIC
        }

        return SecurityShieldReport(
            layerSimActive = layerSim,
            layerImeiActive = layerImei,
            layerNodeActive = layerNode,
            layerPrivacyActive = layerPrivacy,
            integrityState = integrityState,
            isKeystoreBacked = settings.imeiKeyBackedByKeystore,
            cooldownSecondsRemaining = cooldownSec,
            level = level,
            deviceBindingToken = deviceBindingToken,
            offlineContinuityActive = offlineContinuityActive
        )
    }
}
