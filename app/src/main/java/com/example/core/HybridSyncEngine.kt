package com.example.core

import com.example.data.CellTowerLogEntity
import com.example.data.MeshMessageEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class SyncAttemptResult(
    val success: Boolean,
    val httpCode: Int? = null,
    val syncedTowerCount: Int = 0,
    val syncedMessageCount: Int = 0,
    val detail: String
)

class HybridSyncEngine {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    fun isValidEndpoint(url: String): Boolean {
        val trimmed = url.trim()
        return (trimmed.startsWith("https://") || trimmed.startsWith("http://")) &&
            trimmed.length > 10 &&
            !trimmed.contains(" ")
    }

    fun buildBatchPayloadJson(
        deviceSignature: String,
        towers: List<CellTowerLogEntity>,
        messages: List<MeshMessageEntity>
    ): String {
        val root = JSONObject()
        root.put("app", "CellMesh")
        root.put("protocol", "hybrid-store-forward-v1")
        root.put("deviceSignature", deviceSignature)
        root.put("exportedAt", System.currentTimeMillis())

        val towerArray = JSONArray()
        towers.forEach { t ->
            towerArray.put(
                JSONObject().apply {
                    put("mcc", t.mcc)
                    put("mnc", t.mnc)
                    put("lacOrTac", t.lacOrTac)
                    put("cellId", t.cellId)
                    put("pci", t.pci)
                    put("radioType", t.radioType)
                    put("dbm", t.dbm)
                    put("signalLevel", t.signalLevel)
                    put("isRegistered", t.isRegistered)
                    put("operatorName", t.operatorName)
                    put("carrierName", CellTowerLookup.resolveCarrier(t.mcc, t.mnc) ?: t.operatorName)
                    put("signalQuality", CellTowerLookup.classifySignal(t.radioType, t.dbm).name)
                    put("matchedPeerCount", t.matchedPeerCount)
                    put("timestamp", t.timestamp)
                    put("formattedTime", CellTowerLookup.formatReadableTimestamp(t.timestamp))
                    put("isSandbox", t.isSandbox)
                }
            )
        }
        root.put("towerLogs", towerArray)

        val messageArray = JSONArray()
        messages.forEach { m ->
            messageArray.put(
                JSONObject().apply {
                    put("packetId", m.packetId)
                    put("senderSignature", m.senderSignature)
                    put("targetPeerName", m.targetPeerName)
                    put("targetTowerKey", m.targetTowerKey)
                    put("payload", m.payload)
                    put("transportMode", m.transportMode)
                    put("hopCount", m.hopCount)
                    put("timestamp", m.timestamp)
                    put("isSandbox", m.isSandbox)
                }
            )
        }
        root.put("meshMessages", messageArray)
        return root.toString(2)
    }

    suspend fun uploadBatch(
        endpointUrl: String,
        deviceSignature: String,
        towers: List<CellTowerLogEntity>,
        messages: List<MeshMessageEntity>
    ): SyncAttemptResult = withContext(Dispatchers.IO) {
        if (!isValidEndpoint(endpointUrl)) {
            return@withContext SyncAttemptResult(
                success = false,
                detail = "Invalid endpoint URL"
            )
        }
        if (towers.isEmpty() && messages.isEmpty()) {
            return@withContext SyncAttemptResult(
                success = true,
                httpCode = 200,
                detail = "Queue already synced"
            )
        }

        val json = buildBatchPayloadJson(deviceSignature, towers, messages)
        val request = Request.Builder()
            .url(endpointUrl.trim())
            .header("X-CellMesh-Device", deviceSignature)
            .header("Accept", "application/json")
            .post(json.toRequestBody(jsonMediaType))
            .build()

        return@withContext try {
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    SyncAttemptResult(
                        success = true,
                        httpCode = response.code,
                        syncedTowerCount = towers.size,
                        syncedMessageCount = messages.size,
                        detail = "HTTP ${response.code} OK"
                    )
                } else {
                    SyncAttemptResult(
                        success = false,
                        httpCode = response.code,
                        detail = "HTTP ${response.code} ${response.message}"
                    )
                }
            }
        } catch (e: Exception) {
            SyncAttemptResult(
                success = false,
                detail = e.localizedMessage ?: e.javaClass.simpleName
            )
        }
    }
}
