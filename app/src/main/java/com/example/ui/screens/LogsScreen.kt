package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingFlat
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.CellTowerLookup
import com.example.core.TowerAnalytics
import com.example.core.TowerGroupSummary
import com.example.data.CellTowerLogEntity
import com.example.data.SyncStatus
import com.example.ui.UiStrings
import com.example.ui.components.SignalBars
import com.example.ui.components.SignalTrendChart
import com.example.ui.components.StatusPill
import com.example.ui.components.TowerAnalyticsOverviewCard
import com.example.ui.components.copyTextToClipboard
import com.example.ui.components.formatDateTime
import com.example.ui.components.shareJsonPacket
import com.example.ui.components.shareTextPacket
import com.example.ui.components.signalQualityColor
import com.example.ui.components.signalQualityLabel
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.QueueAmber
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.TelemetryCyan
import kotlin.math.roundToInt

private enum class LogFilter { ALL, PENDING, SYNCED, SANDBOX }
private enum class LogViewMode { GROUPED, TIMELINE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogsScreen(
    strings: UiStrings,
    logs: List<CellTowerLogEntity>,
    onDeleteLog: (Long) -> Unit,
    onClearSynced: () -> Unit,
    onExportAllJson: () -> String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(LogFilter.ALL) }
    var viewMode by remember { mutableStateOf(LogViewMode.GROUPED) }
    var selectedGroupKey by remember { mutableStateOf<String?>(null) }
    var selectedLog by remember { mutableStateOf<CellTowerLogEntity?>(null) }

    val deviceSig = remember(logs) { logs.firstOrNull()?.deviceSignature ?: "CM-NODE" }

    val filteredLogs by remember(logs, query, activeFilter) {
        derivedStateOf {
            logs.filter { log ->
                val matchesFilter = when (activeFilter) {
                    LogFilter.ALL -> true
                    LogFilter.PENDING -> log.syncStatus != SyncStatus.SYNCED
                    LogFilter.SYNCED -> log.syncStatus == SyncStatus.SYNCED
                    LogFilter.SANDBOX -> log.isSandbox
                }
                val q = query.trim()
                val resolvedCarrier = CellTowerLookup.displayOperator(log.mcc, log.mnc, log.operatorName)
                val matchesQuery = q.isEmpty() ||
                    log.cellId.contains(q, ignoreCase = true) ||
                    log.mcc.contains(q, ignoreCase = true) ||
                    log.mnc.contains(q, ignoreCase = true) ||
                    log.lacOrTac.contains(q, ignoreCase = true) ||
                    log.operatorName.contains(q, ignoreCase = true) ||
                    resolvedCarrier.contains(q, ignoreCase = true) ||
                    log.radioType.contains(q, ignoreCase = true)
                matchesFilter && matchesQuery
            }
        }
    }

    val groupedTowers by remember(filteredLogs) {
        derivedStateOf { TowerAnalytics.groupByTower(filteredLogs) }
    }
    val overview by remember(filteredLogs) {
        derivedStateOf { TowerAnalytics.buildOverview(filteredLogs) }
    }
    val selectedGroup = remember(groupedTowers, selectedGroupKey) {
        selectedGroupKey?.let { key -> groupedTowers.firstOrNull { it.towerKey == key } }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.logsTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                IconButton(
                    onClick = onClearSynced,
                    enabled = logs.any { it.syncStatus == SyncStatus.SYNCED },
                    modifier = Modifier.testTag("clear_synced_logs_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = strings.clearSynced,
                        tint = if (logs.any { it.syncStatus == SyncStatus.SYNCED }) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                        }
                    )
                }
            }
        }

        // Analytics Overview Card
        if (filteredLogs.isNotEmpty()) {
            item {
                TowerAnalyticsOverviewCard(
                    overview = overview,
                    strings = strings,
                    modifier = Modifier.testTag("tower_analytics_overview_card")
                )
            }
        }

        // Search input
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(strings.searchLogsHint) },
                leadingIcon = { Icon(imageVector = Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("logs_search_input")
            )
        }

        // Filter Chips + View Mode toggle
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = viewMode == LogViewMode.GROUPED,
                    onClick = { viewMode = LogViewMode.GROUPED },
                    label = { Text(strings.analyticsViewGrouped) },
                    modifier = Modifier.testTag("log_view_grouped")
                )
                FilterChip(
                    selected = viewMode == LogViewMode.TIMELINE,
                    onClick = { viewMode = LogViewMode.TIMELINE },
                    label = { Text(strings.analyticsViewTimeline) },
                    modifier = Modifier.testTag("log_view_timeline")
                )
                listOf(
                    LogFilter.ALL to strings.filterAll,
                    LogFilter.PENDING to strings.filterPending,
                    LogFilter.SYNCED to strings.filterSynced,
                    LogFilter.SANDBOX to strings.filterSandbox
                ).forEach { (filter, label) ->
                    FilterChip(
                        selected = activeFilter == filter,
                        onClick = { activeFilter = filter },
                        label = { Text(label) },
                        modifier = Modifier.testTag("log_filter_${filter.name.lowercase()}")
                    )
                }
            }
        }

        // Export & Copy bar (Valid JSON, CSV, One-Tap Copy)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val validJson = if (filteredLogs.size == logs.size) {
                            onExportAllJson()
                        } else {
                            TowerAnalytics.buildLogsJson(deviceSig, filteredLogs)
                        }
                        shareTextPacket(context, "CellMesh Tower Telemetry JSON", validJson, "application/json")
                    },
                    enabled = filteredLogs.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("export_logs_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("JSON", maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        val csv = TowerAnalytics.buildCsvExport(filteredLogs)
                        shareTextPacket(context, "CellMesh Tower Telemetry CSV", csv, "text/csv")
                    },
                    enabled = filteredLogs.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("export_csv_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(strings.exportCsv, maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        val validJson = TowerAnalytics.buildLogsJson(deviceSig, filteredLogs)
                        copyTextToClipboard(context, "CellMesh Logs JSON", validJson)
                        Toast.makeText(context, strings.copiedToast, Toast.LENGTH_SHORT).show()
                    },
                    enabled = filteredLogs.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("copy_logs_json_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(strings.copyJson, maxLines = 1)
                }
            }
        }

        if (filteredLogs.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Storage,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = strings.noLogsTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = strings.noLogsDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else if (viewMode == LogViewMode.GROUPED) {
            items(groupedTowers, key = { it.towerKey }) { group ->
                GroupedTowerCard(
                    group = group,
                    strings = strings,
                    onClick = { selectedGroupKey = group.towerKey }
                )
            }
        } else {
            items(filteredLogs, key = { it.id }) { log ->
                TowerLogRow(
                    log = log,
                    strings = strings,
                    onClick = { selectedLog = log },
                    onDelete = { onDeleteLog(log.id) }
                )
            }
        }
    }

    // Grouped Tower Detail Modal Bottom Sheet (Full Trend Chart + Stats + JSON/Copy)
    selectedGroup?.let { group ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val quality = CellTowerLookup.classifySignal(group.radioType, group.latest.dbm)
        val qualityColor = signalQualityColor(quality)
        ModalBottomSheet(
            onDismissRequest = { selectedGroupKey = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${group.carrierLabel} • ${group.radioType}",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = group.towerKey,
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFont),
                            color = TelemetryCyan
                        )
                    }
                    StatusPill(
                        text = "${group.sampleCount}x",
                        accentColor = TelemetryCyan,
                        leadingDot = false
                    )
                }

                // Full interactive signal trend chart
                Text(
                    text = strings.analyticsTrendTitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SignalTrendChart(
                    samples = group.samples,
                    accentColor = qualityColor,
                    height = 148.dp,
                    showReferenceLabels = true
                )
                if (group.sampleCount < 2) {
                    Text(
                        text = strings.analyticsNeedMoreSamples,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Min / Avg / Max summary row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MiniStatBox(strings.analyticsMin, "${group.minDbm} dBm", AlertCoral, Modifier.weight(1f))
                    MiniStatBox(strings.analyticsAvg, "${group.avgDbm.roundToInt()} dBm", TelemetryCyan, Modifier.weight(1f))
                    MiniStatBox(strings.analyticsMax, "${group.maxDbm} dBm", SignalEmerald, Modifier.weight(1f))
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DetailLine("MCC / MNC", "${group.mcc} / ${group.mnc}")
                    DetailLine("LAC / TAC", group.lacOrTac)
                    DetailLine("Cell ID / PCI", "${group.cellId} / ${group.pci}")
                    DetailLine("Latest", "${group.latest.dbm} dBm (${signalQualityLabel(quality, strings)})")
                    DetailLine("Captured", CellTowerLookup.formatReadableTimestamp(group.latest.timestamp))
                    DetailLine("Epoch (ms)", group.latest.timestamp.toString())
                    DetailLine("Sync Status", group.latest.syncStatus)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onDeleteLog(group.latest.id)
                            if (group.sampleCount <= 1) selectedGroupKey = null
                        },
                        modifier = Modifier
                            .weight(0.9f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.delete, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            val json = TowerAnalytics.buildLogsJson(group.latest.deviceSignature, group.samples)
                            copyTextToClipboard(context, "CellMesh Tower ${group.cellId}", json)
                            Toast.makeText(context, strings.copiedToast, Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier
                            .weight(0.9f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.copyJson, maxLines = 1)
                    }
                    Button(
                        onClick = {
                            val json = TowerAnalytics.buildLogsJson(group.latest.deviceSignature, group.samples)
                            shareJsonPacket(context, "CellMesh Tower ${group.cellId}", json)
                        },
                        modifier = Modifier
                            .weight(1.1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("JSON", maxLines = 1)
                    }
                }
            }
        }
    }

    // Individual Timeline Log Detail Modal Bottom Sheet
    selectedLog?.let { log ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val carrierLabel = CellTowerLookup.displayOperator(log.mcc, log.mnc, log.operatorName)
        val quality = CellTowerLookup.classifySignal(log.radioType, log.dbm)
        val qualityLabel = signalQualityLabel(quality, strings)
        val singleJson = remember(log) { TowerAnalytics.buildLogsJson(log.deviceSignature, listOf(log)) }

        ModalBottomSheet(
            onDismissRequest = { selectedLog = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = strings.towerDetailTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DetailLine("Tower Key", log.towerKey)
                    DetailLine("Cell ID", log.cellId)
                    DetailLine("MCC / MNC", "${log.mcc} / ${log.mnc}")
                    DetailLine("Carrier", carrierLabel)
                    DetailLine("LAC / TAC", log.lacOrTac)
                    DetailLine("PCI / BSIC", log.pci)
                    DetailLine("Radio", log.radioType)
                    DetailLine("Signal", "${log.dbm} dBm ($qualityLabel • Level ${log.signalLevel}/4)")
                    DetailLine("SIM / Raw", log.operatorName)
                    DetailLine("Device Sig", log.deviceSignature)
                    DetailLine("Captured", CellTowerLookup.formatReadableTimestamp(log.timestamp))
                    DetailLine("Epoch (ms)", log.timestamp.toString())
                    DetailLine("Sync Status", log.syncStatus)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onDeleteLog(log.id)
                            selectedLog = null
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.delete, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            copyTextToClipboard(context, "CellMesh Tower ${log.cellId}", singleJson)
                            Toast.makeText(context, strings.copiedToast, Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.copyJson, maxLines = 1)
                    }
                    Button(
                        onClick = { shareJsonPacket(context, "CellMesh Tower ${log.cellId}", singleJson) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("JSON", maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupedTowerCard(
    group: TowerGroupSummary,
    strings: UiStrings,
    onClick: () -> Unit
) {
    val quality = CellTowerLookup.classifySignal(group.radioType, group.latest.dbm)
    val qualityColor = signalQualityColor(quality)
    val qualityText = signalQualityLabel(quality, strings)
    val trendIcon = when {
        group.trendDeltaDbm > 0 -> Icons.Rounded.TrendingUp
        group.trendDeltaDbm < 0 -> Icons.Rounded.TrendingDown
        else -> Icons.Rounded.TrendingFlat
    }
    val trendColor = when {
        group.trendDeltaDbm > 0 -> SignalEmerald
        group.trendDeltaDbm < 0 -> AlertCoral
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val trendLabel = when {
        group.sampleCount < 2 -> "—"
        group.trendDeltaDbm > 0 -> "+${group.trendDeltaDbm} dBm"
        else -> "${group.trendDeltaDbm} dBm"
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("grouped_tower_card_${group.towerKey}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .border(1.dp, qualityColor.copy(alpha = 0.28f), RoundedCornerShape(18.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        text = group.radioType,
                        accentColor = TelemetryCyan,
                        icon = Icons.Rounded.CellTower,
                        leadingDot = false
                    )
                    StatusPill(
                        text = "${group.sampleCount}x",
                        accentColor = SignalEmerald,
                        leadingDot = false
                    )
                    if (group.hasSandbox) {
                        StatusPill(text = strings.sandboxBadge, accentColor = QueueAmber, leadingDot = false)
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = trendIcon,
                        contentDescription = null,
                        tint = trendColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = trendLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFont,
                            fontWeight = FontWeight.Bold
                        ),
                        color = trendColor
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "${group.carrierLabel} • CI ${group.cellId}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "MCC ${group.mcc}-${group.mnc} • LAC ${group.lacOrTac} • ${formatDateTime(group.latest.timestamp)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    SignalBars(level = group.latest.signalLevel, activeColor = qualityColor)
                    Text(
                        text = "${group.latest.dbm} dBm • $qualityText",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFont,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = qualityColor
                    )
                }
            }

            // Inline mini signal trend chart
            SignalTrendChart(
                samples = group.samples,
                accentColor = qualityColor,
                height = 70.dp,
                showReferenceLabels = false
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${strings.analyticsMin} ${group.minDbm}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${strings.analyticsAvg} ${group.avgDbm.roundToInt()} dBm",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFont,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = TelemetryCyan
                )
                Text(
                    text = "${strings.analyticsMax} ${group.maxDbm}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TowerLogRow(
    log: CellTowerLogEntity,
    strings: UiStrings,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val statusColor = when (log.syncStatus) {
        SyncStatus.SYNCED -> SignalEmerald
        SyncStatus.FAILED -> AlertCoral
        else -> QueueAmber
    }
    val statusIcon = when (log.syncStatus) {
        SyncStatus.SYNCED -> Icons.Rounded.CheckCircle
        SyncStatus.FAILED -> Icons.Rounded.ErrorOutline
        else -> Icons.Rounded.Schedule
    }
    val resolvedCarrier = CellTowerLookup.displayOperator(log.mcc, log.mnc, log.operatorName)
    val signalQuality = CellTowerLookup.classifySignal(log.radioType, log.dbm)
    val qualityText = signalQualityLabel(signalQuality, strings)
    val qualityColor = signalQualityColor(signalQuality)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("tower_log_row_${log.id}"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        text = log.radioType,
                        accentColor = TelemetryCyan,
                        icon = Icons.Rounded.CellTower,
                        leadingDot = false
                    )
                    StatusPill(
                        text = log.syncStatus,
                        accentColor = statusColor,
                        icon = statusIcon,
                        leadingDot = false
                    )
                    if (log.isSandbox) {
                        StatusPill(text = strings.sandboxBadge, accentColor = QueueAmber, leadingDot = false)
                    }
                }
                Text(
                    text = "CI ${log.cellId}  •  MCC ${log.mcc} / MNC ${log.mnc} / LAC ${log.lacOrTac}",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFont,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "$resolvedCarrier  •  ${formatDateTime(log.timestamp)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                SignalBars(level = log.signalLevel, activeColor = qualityColor)
                Text(
                    text = "${log.dbm} dBm",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Text(
                    text = qualityText,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = qualityColor
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_log_${log.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = strings.delete,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
private fun MiniStatBox(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(accent.copy(alpha = 0.09f))
            .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
            .padding(vertical = 7.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = JetBrainsMonoFont,
                fontWeight = FontWeight.Bold
            ),
            color = accent
        )
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
