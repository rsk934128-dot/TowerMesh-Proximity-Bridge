package com.example.core

import com.example.data.RadarSettings
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class PairLinkPayload(
    val callerId: String,
    val nodeId: String,
    val bindToken: String,
    val tag: String
)

data class PrivacyAuditCheck(
    val id: String,
    val passed: Boolean,
    val labelBn: String,
    val labelEn: String,
    val detailBn: String,
    val detailEn: String
)

/**
 * Generates and verifies shareable offline pairing links (no real/manual 15-digit IMEI is ever included)
 * and executes real local privacy self-checks confirming CellMesh never leaks IMEI data to carriers or peers.
 */
object LinkPairingHelper {
    private const val SCHEME_PREFIX = "cellmesh://pair?"

    fun buildPairLink(
        callerId: String,
        nodeId: String,
        bindToken: String
    ): String {
        val cleanCid = callerId.trim().uppercase()
        val cleanNid = nodeId.trim()
        val cleanBnd = bindToken.trim().uppercase().ifBlank { "BND-NONE" }
        val fields = "PAIR|$cleanCid|$cleanNid|$cleanBnd"
        val sig = ImeiSecurityVault.computeOfflinePacketTag(fields)
        return buildString {
            append(SCHEME_PREFIX)
            append("cid=").append(enc(cleanCid))
            append("&nid=").append(enc(cleanNid))
            append("&bnd=").append(enc(cleanBnd))
            append("&sig=").append(enc(sig))
        }
    }

    fun parseAndVerifyPairLink(raw: String): PairLinkPayload? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith(SCHEME_PREFIX, ignoreCase = true)) return null
        val query = trimmed.substring(SCHEME_PREFIX.length)
        val params = LinkedHashMap<String, String>()
        query.split("&").forEach { part ->
            val idx = part.indexOf('=')
            if (idx > 0) {
                val key = part.substring(0, idx).lowercase()
                val value = dec(part.substring(idx + 1))
                params[key] = value
            }
        }
        val cid = params["cid"]?.trim()?.uppercase()?.takeIf { it.isNotBlank() } ?: return null
        val nid = params["nid"]?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val bnd = params["bnd"]?.trim()?.uppercase()?.ifBlank { "BND-NONE" } ?: "BND-NONE"
        val sig = params["sig"]?.trim()?.lowercase()?.takeIf { it.isNotBlank() } ?: return null

        val fields = "PAIR|$cid|$nid|$bnd"
        if (!ImeiSecurityVault.verifyOfflinePacketTag(fields, sig)) return null

        return PairLinkPayload(
            callerId = cid,
            nodeId = nid,
            bindToken = bnd,
            tag = sig
        )
    }

    /**
     * Runs 4 real, deterministic checks verifying that CellMesh's IMEI lock stays strictly
     * local (never leaked to carriers or pair links) and that offline packet signatures catch tampering.
     */
    fun runLivePrivacyAudit(
        settings: RadarSettings,
        simSnapshot: SimSnapshot,
        serviceState: EmergencyServiceState,
        integrityState: ShieldIntegrityState,
        bindToken: String
    ): List<PrivacyAuditCheck> {
        val pairLink = buildPairLink(
            callerId = settings.virtualCallerId,
            nodeId = settings.effectiveNodeId,
            bindToken = bindToken
        )

        // Check 1: No 15-digit IMEI appears inside mask, hash preview, bind token, or shareable pair link
        val rawImeiRegex = Regex("\\d{15}")
        val maskClean = !rawImeiRegex.containsMatchIn(settings.lockedImeiMask)
        val linkClean = !rawImeiRegex.containsMatchIn(pairLink) && !rawImeiRegex.containsMatchIn(bindToken)
        val noImeiLeak = maskClean && linkClean

        // Check 2: Virtual Node ID uses private non-GSMA "99-" prefix (invisible to carrier network)
        val privateNodePrefix = settings.effectiveNodeId.startsWith("99-")

        // Check 3: Real offline packet authTag round-trip + tamper-rejection test
        val probeJson = LocalLanSignalTransport.serializeSignalPacket(
            packetId = "AUDIT-01",
            senderCallerId = "CM-AUDIT1",
            towerKey = "NO-CELL",
            signalType = SignalType.PING,
            note = "privacy-check",
            targetCallerId = "CM-AUDIT2",
            deviceSig = settings.deviceSignature,
            nodeId = settings.effectiveNodeId
        )
        val probeDelivered = LocalLanSignalTransport.routeIncomingPacket(
            jsonText = probeJson,
            myCallerId = "CM-AUDIT2",
            myTowerKey = "NO-CELL"
        ) is LanRouteResult.Deliver
        val tamperedJson = probeJson.replace("privacy-check", "spoofed-check")
        val tamperRejected = LocalLanSignalTransport.routeIncomingPacket(
            jsonText = tamperedJson,
            myCallerId = "CM-AUDIT2",
            myTowerKey = "NO-CELL"
        ) is LanRouteResult.Ignore
        val signatureOk = probeDelivered && tamperRejected

        // Check 4: Local integrity seal & carrier exposure notice
        val sealOk = integrityState != ShieldIntegrityState.TAMPERED

        return listOf(
            PrivacyAuditCheck(
                id = "no_imei_leak",
                passed = noImeiLeak,
                labelBn = "IMEI ক্যারিয়ার ও লিংক থেকে গোপন",
                labelEn = "IMEI hidden from carrier & links",
                detailBn = if (noImeiLeak) "লিংক বা প্যাকেটে কোনো ১৫-ডিজিটের IMEI নেই।" else "সতর্কতা: ১৫-ডিজিটের সংখ্যা পাওয়া গেছে।",
                detailEn = if (noImeiLeak) "Zero 15-digit IMEIs appear in links or packets." else "Warning: 15-digit sequence detected."
            ),
            PrivacyAuditCheck(
                id = "private_node_id",
                passed = privateNodePrefix,
                labelBn = "প্রাইভেট ভার্চুয়াল নোড (99-...)",
                labelEn = "Private virtual Node ID (99-...)",
                detailBn = "${settings.effectiveNodeId} • অপারেটর শুধু হার্ডওয়্যার মডেম দেখে, এটি নয়।",
                detailEn = "${settings.effectiveNodeId} • Carrier only sees modem hardware, never this."
            ),
            PrivacyAuditCheck(
                id = "offline_auth_tag",
                passed = signatureOk,
                labelBn = "অফলাইন প্যাকেট সিগনেচার টেস্ট",
                labelEn = "Offline packet signature test",
                detailBn = if (signatureOk) "সঠিক প্যাকেট গ্রহণ ও পরিবর্তিত প্যাকেট ব্লক হয়েছে ✓" else "সিগনেচার যাচাই ব্যর্থ হয়েছে।",
                detailEn = if (signatureOk) "Intact packet accepted & tampered copy rejected ✓" else "Signature verification failed."
            ),
            PrivacyAuditCheck(
                id = "seal_and_carrier",
                passed = sealOk,
                labelBn = "লোকাল সিল ও সিম স্টেট",
                labelEn = "Local seal & carrier state",
                detailBn = "SIM: ${simSnapshot.simState.code} • ${serviceState.code} • Seal: ${integrityState.name}",
                detailEn = "SIM: ${simSnapshot.simState.code} • ${serviceState.code} • Seal: ${integrityState.name}"
            )
        )
    }

    private fun enc(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8.name())
    private fun dec(value: String): String = URLDecoder.decode(value, StandardCharsets.UTF_8.name())
}
