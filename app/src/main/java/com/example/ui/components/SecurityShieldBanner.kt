package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.SecurityShieldReport
import com.example.core.ShieldIntegrityState
import com.example.core.ShieldLevel
import com.example.ui.UiStrings
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.QueueAmber
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.TelemetryCyan

@Composable
fun SecurityShieldBanner(
    strings: UiStrings,
    report: SecurityShieldReport,
    screenPrivacyEnabled: Boolean,
    onToggleScreenPrivacy: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val (levelLabel, accent) = when (report.level) {
        ShieldLevel.STRONG -> strings.shieldLevelStrong to SignalEmerald
        ShieldLevel.MEDIUM -> strings.shieldLevelMedium to TelemetryCyan
        ShieldLevel.BASIC -> strings.shieldLevelBasic to QueueAmber
        ShieldLevel.COOLDOWN -> "${strings.shieldLevelCooldown} (${report.cooldownSecondsRemaining}s)" to AlertCoral
        ShieldLevel.TAMPERED -> strings.shieldLevelTampered to AlertCoral
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("security_shield_banner"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (report.integrityState == ShieldIntegrityState.TAMPERED) {
                        Icons.Rounded.Warning
                    } else {
                        Icons.Rounded.Shield
                    },
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(24.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.shieldTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${report.activeLayers}/4 • $levelLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusPill(
                    text = levelLabel,
                    accentColor = accent,
                    leadingDot = true,
                    modifier = Modifier.testTag("security_shield_level_pill")
                )
                StatusPill(
                    text = if (report.isKeystoreBacked) strings.shieldKeystoreBadge else strings.shieldAppHmacBadge,
                    accentColor = if (report.isKeystoreBacked) SignalEmerald else TelemetryCyan,
                    leadingDot = false
                )
                if (report.deviceBindingToken.isNotBlank()) {
                    StatusPill(
                        text = report.deviceBindingToken,
                        accentColor = TelemetryCyan,
                        leadingDot = false,
                        modifier = Modifier.testTag("device_binding_pill")
                    )
                }
                if (report.offlineContinuityActive) {
                    StatusPill(
                        text = strings.shieldOfflineMeshBadge,
                        accentColor = SignalEmerald,
                        leadingDot = true,
                        modifier = Modifier.testTag("offline_continuity_pill")
                    )
                }
                if (report.integrityState == ShieldIntegrityState.VALID) {
                    StatusPill(
                        text = strings.shieldSealValidBadge,
                        accentColor = SignalEmerald,
                        leadingDot = false
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ShieldLayerRow(strings.shieldLayer1Sim, report.layerSimActive)
                ShieldLayerRow(strings.shieldLayer2Imei, report.layerImeiActive)
                ShieldLayerRow(strings.shieldLayer3Node, report.layerNodeActive)
                ShieldLayerRow(strings.shieldLayer4Privacy, report.layerPrivacyActive)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = strings.screenPrivacyTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = strings.screenPrivacyDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = screenPrivacyEnabled,
                    onCheckedChange = onToggleScreenPrivacy,
                    modifier = Modifier.testTag("screen_privacy_switch")
                )
            }

            Text(
                text = strings.shieldCarrierNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ShieldLayerRow(label: String, active: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (active) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (active) SignalEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
