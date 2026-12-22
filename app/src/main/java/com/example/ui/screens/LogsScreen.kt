package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storage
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
import com.example.core.SignalQuality
import com.example.data.CellTowerLogEntity
import com.example.data.SyncStatus
import com.example.ui.UiStrings
import com.example.ui.components.SignalBars
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDateTime
import com.example.ui.components.shareJsonPacket
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.QueueAmber
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.TelemetryCyan

private enum class LogFilter { ALL, PENDING, SYNCED, SANDBOX }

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
    var selectedLog by remember { mutableStateOf<CellTowerLogEntity?>(null) }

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

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = strings.logsTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // Search input
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(strings.searchLogsHint) },
                leadingIcon = {
                    Icon(imageVector = Icons.Rounded.Search, contentDescription = null)
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("logs_search_input")
            )
        }

        // Filter Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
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

        // Actions row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        shareJsonPacket(
                            context = context,
                            title = "CellMesh Logs Export",
                            json = onExportAllJson()
                        )
                    },
                    enabled = logs.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("export_logs_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.exportJson, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onClearSynced,
                    enabled = logs.any { it.syncStatus == SyncStatus.SYNCED },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("clear_synced_logs_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.clearSynced, maxLines = 1)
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

    // Tower Detail Modal Bottom Sheet
    selectedLog?.let { log ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
                    val carrierLabel = CellTowerLookup.displayOperator(log.mcc, log.mnc, log.operatorName)
                    val quality = CellTowerLookup.classifySignal(log.radioType, log.dbm)
                    val qualityLabel = when (quality) {
                        SignalQuality.EXCELLENT -> strings.signalExcellent
                        SignalQuality.GOOD -> strings.signalGood
                        SignalQuality.FAIR -> strings.signalFair
                        SignalQuality.WEAK -> strings.signalWeak
                    }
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
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.delete)
                    }
                    Button(
                        onClick = {
                            val resolved = CellTowerLookup.resolveCarrier(log.mcc, log.mnc) ?: log.operatorName
                            val quality = CellTowerLookup.classifySignal(log.radioType, log.dbm).name
                            val readableTime = CellTowerLookup.formatReadableTimestamp(log.timestamp)
                            val snippet = """
                                {
                                  "towerKey": "${log.towerKey}",
                                  "carrierName": "$resolved",
                                  "radioType": "${log.radioType}",
                                  "dbm": ${log.dbm},
                                  "signalQuality": "$quality",
                                  "operator": "${log.operatorName}",
                                  "deviceSignature": "${log.deviceSignature}",
                                  "timestamp": ${log.timestamp},
                                  "formattedTime": "$readableTime",
                                  "isSandbox": ${log.isSandbox}
                                }
                            """.trimIndent()
                            shareJsonPacket(context, "CellMesh Tower ${log.cellId}", snippet)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.sharePacket)
                    }
                }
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
    val qualityText = when (signalQuality) {
        SignalQuality.EXCELLENT -> strings.signalExcellent
        SignalQuality.GOOD -> strings.signalGood
        SignalQuality.FAIR -> strings.signalFair
        SignalQuality.WEAK -> strings.signalWeak
    }
    val qualityColor = when (signalQuality) {
        SignalQuality.EXCELLENT -> SignalEmerald
        SignalQuality.GOOD -> TelemetryCyan
        SignalQuality.FAIR -> QueueAmber
        SignalQuality.WEAK -> AlertCoral
    }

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
