package com.example.core

import com.example.data.CellTowerLogEntity
import com.example.data.SyncStatus
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

data class TowerGroupSummary(
    val towerKey: String,
    val mcc: String,
    val mnc: String,
    val lacOrTac: String,
    val cellId: String,
    val pci: String,
    val radioType: String,
    val carrierLabel: String,
    val latest: CellTowerLogEntity,
    val samples: List<CellTowerLogEntity>, // Oldest -> Newest for trend plotting
    val sampleCount: Int,
    val minDbm: Int,
    val maxDbm: Int,
    val avgDbm: Double,
    val trendDeltaDbm: Int,
    val hasSandbox: Boolean,
    val hasPending: Boolean
)

data class CarrierSummaryStat(
    val carrierName: String,
    val uniqueTowers: Int,
    val sampleCount: Int,
    val avgDbm: Double,
    val bestDbm: Int
)

data class TowerAnalyticsOverview(
    val uniqueTowers: Int = 0,
    val totalSamples: Int = 0,
    val avgDbm: Int? = null,
    val strongestDbm: Int? = null,
    val liveSamples: Int = 0,
    val sandboxSamples: Int = 0,
    val carrierStats: List<CarrierSummaryStat> = emptyList()
)

object TowerAnalytics {

    /**
     * Groups tower log entries by their canonical towerKey, sorting groups by most recent capture
     * and samples chronologically (oldest -> newest) for trend chart plotting.
     */
    fun groupByTower(logs: List<CellTowerLogEntity>): List<TowerGroupSummary> {
        if (logs.isEmpty()) return emptyList()
        return logs
            .groupBy { it.towerKey }
            .map { (key, groupLogs) ->
                val chronological = groupLogs.sortedBy { it.timestamp }
                val latest = chronological.last()
                val minDbm = chronological.minOf { it.dbm }
                val maxDbm = chronological.maxOf { it.dbm }
                val avgDbm = chronological.map { it.dbm }.average()
                val trendDelta = if (chronological.size >= 2) {
                    latest.dbm - chronological.first().dbm
                } else {
                    0
                }
                TowerGroupSummary(
                    towerKey = key,
                    mcc = latest.mcc,
                    mnc = latest.mnc,
                    lacOrTac = latest.lacOrTac,
                    cellId = latest.cellId,
                    pci = latest.pci,
                    radioType = latest.radioType,
                    carrierLabel = CellTowerLookup.displayOperator(latest.mcc, latest.mnc, latest.operatorName),
                    latest = latest,
                    samples = chronological,
                    sampleCount = chronological.size,
                    minDbm = minDbm,
                    maxDbm = maxDbm,
                    avgDbm = avgDbm,
                    trendDeltaDbm = trendDelta,
                    hasSandbox = chronological.any { it.isSandbox },
                    hasPending = chronological.any { it.syncStatus != SyncStatus.SYNCED }
                )
            }
            .sortedByDescending { it.latest.timestamp }
    }

    fun buildOverview(logs: List<CellTowerLogEntity>): TowerAnalyticsOverview {
        if (logs.isEmpty()) return TowerAnalyticsOverview()
        val groups = groupByTower(logs)
        val carrierStats = logs
            .groupBy { log ->
                CellTowerLookup.resolveCarrier(log.mcc, log.mnc)
                    ?: log.operatorName.ifBlank { "Unknown" }
            }
            .map { (name, items) ->
                CarrierSummaryStat(
                    carrierName = name,
                    uniqueTowers = items.map { it.towerKey }.distinct().size,
                    sampleCount = items.size,
                    avgDbm = items.map { it.dbm }.average(),
                    bestDbm = items.maxOf { it.dbm }
                )
            }
            .sortedByDescending { it.sampleCount }

        return TowerAnalyticsOverview(
            uniqueTowers = groups.size,
            totalSamples = logs.size,
            avgDbm = logs.map { it.dbm }.average().roundToInt(),
            strongestDbm = logs.maxOf { it.dbm },
            liveSamples = logs.count { !it.isSandbox },
            sandboxSamples = logs.count { it.isSandbox },
            carrierStats = carrierStats
        )
    }

    /**
     * Produces a valid, self-contained JSON document wrapping the supplied tower logs array.
     */
    fun buildLogsJson(deviceSignature: String, logs: List<CellTowerLogEntity>): String {
        val root = JSONObject()
        root.put("app", "CellMesh")
        root.put("schema", "tower-telemetry-v2")
        root.put("deviceSignature", deviceSignature)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("exportedAtFormatted", CellTowerLookup.formatReadableTimestamp(System.currentTimeMillis()))
        root.put("count", logs.size)

        val arr = JSONArray()
        logs.forEach { log ->
            arr.put(
                JSONObject().apply {
                    put("towerKey", log.towerKey)
                    put("mcc", log.mcc)
                    put("mnc", log.mnc)
                    put("lacOrTac", log.lacOrTac)
                    put("cellId", log.cellId)
                    put("pci", log.pci)
                    put("radioType", log.radioType)
                    put("carrierName", CellTowerLookup.resolveCarrier(log.mcc, log.mnc) ?: log.operatorName)
                    put("dbm", log.dbm)
                    put("signalQuality", CellTowerLookup.classifySignal(log.radioType, log.dbm).name)
                    put("signalLevel", log.signalLevel)
                    put("isRegistered", log.isRegistered)
                    put("operator", log.operatorName)
                    put("deviceSignature", log.deviceSignature)
                    put("syncStatus", log.syncStatus)
                    put("isSandbox", log.isSandbox)
                    put("timestamp", log.timestamp)
                    put("formattedTime", CellTowerLookup.formatReadableTimestamp(log.timestamp))
                    put("isoUtc", CellTowerLookup.formatIsoUtc(log.timestamp))
                }
            )
        }
        root.put("towerLogs", arr)
        return root.toString(2)
    }

    /**
     * Produces an RFC-4180 compliant CSV export ready for Excel / Google Sheets.
     */
    fun buildCsvExport(logs: List<CellTowerLogEntity>): String {
        val sb = StringBuilder()
        sb.appendLine(
            "towerKey,carrierName,radioType,mcc,mnc,lacOrTac,cellId,pci,dbm,signalQuality,signalLevel,isRegistered,operatorRaw,deviceSignature,syncStatus,isSandbox,timestampEpochMs,isoUtc"
        )
        logs.forEach { log ->
            val carrier = CellTowerLookup.resolveCarrier(log.mcc, log.mnc) ?: log.operatorName
            val quality = CellTowerLookup.classifySignal(log.radioType, log.dbm).name
            val fields = listOf(
                log.towerKey,
                carrier,
                log.radioType,
                log.mcc,
                log.mnc,
                log.lacOrTac,
                log.cellId,
                log.pci,
                log.dbm.toString(),
                quality,
                log.signalLevel.toString(),
                log.isRegistered.toString(),
                log.operatorName,
                log.deviceSignature,
                log.syncStatus,
                log.isSandbox.toString(),
                log.timestamp.toString(),
                CellTowerLookup.formatIsoUtc(log.timestamp)
            )
            sb.appendLine(fields.joinToString(",") { escapeCsv(it) })
        }
        return sb.toString().trimEnd()
    }

    private fun escapeCsv(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        return if (needsQuotes) "\"${value.replace("\"", "\"\"")}\"" else value
    }
}
