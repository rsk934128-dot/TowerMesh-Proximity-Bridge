package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.SimCardAlert
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.ImeiUnlockResult
import com.example.core.SimLockCheckStatus
import com.example.core.SimLockManager
import com.example.core.SimSnapshot
import com.example.data.RadarSettings
import com.example.ui.UiStrings
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.QueueAmber
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.TelemetryCyan

@Composable
fun SimLockCard(
    strings: UiStrings,
    settings: RadarSettings,
    simSnapshot: SimSnapshot,
    lockStatus: SimLockCheckStatus,
    onLockCurrentSim: () -> Boolean,
    onLockOperator: (String, String) -> Unit,
    onDisableLock: () -> Unit,
    onSavePin: (String) -> Boolean,
    onRemovePin: () -> Unit,
    onEnableSingleNodeLock: (String) -> Unit = {},
    onDisableSingleNodeLock: () -> Unit = {},
    onLockImei: (String) -> Boolean = { false },
    onUnlockImei: (String) -> ImeiUnlockResult = { ImeiUnlockResult.Mismatch(0, 5) },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var pinDraft by remember { mutableStateOf("") }
    var pinFeedback by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var singlePeerDraft by remember(settings.lockedPeerCallerId) { mutableStateOf(settings.lockedPeerCallerId) }
    var imeiDraft by remember { mutableStateOf("") }
    var imeiFeedback by remember { mutableStateOf<Pair<String, Boolean>?>(null) }

    val (statusText, statusAccent) = when (lockStatus) {
        SimLockCheckStatus.DISABLED -> strings.simLockStatusOff to MaterialTheme.colorScheme.onSurfaceVariant
        SimLockCheckStatus.MATCHED -> strings.simLockStatusMatched to SignalEmerald
        SimLockCheckStatus.SIM_MISSING -> strings.simLockStatusMissing to QueueAmber
        SimLockCheckStatus.OPERATOR_MISMATCH -> strings.simLockStatusMismatch to AlertCoral
        SimLockCheckStatus.HARDWARE_LOCKED -> strings.simLockStatusHardware to AlertCoral
    }

    val quickOperators = remember {
        listOf(
            "470-01" to "Grameenphone",
            "470-02" to "Robi",
            "470-03" to "Banglalink",
            "470-04" to "Teletalk"
        )
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sim_lock_card"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .border(1.dp, statusAccent.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (lockStatus == SimLockCheckStatus.OPERATOR_MISMATCH ||
                            lockStatus == SimLockCheckStatus.HARDWARE_LOCKED
                        ) Icons.Rounded.SimCardAlert else Icons.Rounded.SimCard,
                        contentDescription = null,
                        tint = statusAccent,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = strings.simLockTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = strings.simLockSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusPill(
                    text = statusText,
                    accentColor = statusAccent,
                    leadingDot = settings.simLockEnabled,
                    modifier = Modifier.testTag("sim_lock_status_pill")
                )
                StatusPill(
                    text = "SIM: ${simSnapshot.simState.code}",
                    accentColor = if (simSnapshot.hasSim) SignalEmerald else QueueAmber,
                    leadingDot = false
                )
                if (simSnapshot.fingerprint.isNotBlank()) {
                    StatusPill(
                        text = simSnapshot.fingerprint,
                        accentColor = TelemetryCyan,
                        leadingDot = false
                    )
                }
            }

            // Current SIM / Locked Target Info
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Active SIM: ${simSnapshot.operatorName}${if (simSnapshot.mccMnc.isNotBlank()) " (${simSnapshot.mccMnc})" else ""}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFont),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (settings.simLockEnabled) {
                    Text(
                        text = "Locked To: ${settings.lockedOperatorLabel.ifBlank { settings.lockedOperatorMccMnc }} ${if (settings.lockedSimFingerprint.isNotBlank()) "• ${settings.lockedSimFingerprint}" else "(MCC-MNC)"}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                        color = statusAccent
                    )
                }
            }

            // Lock Current SIM / Disable Lock buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val locked = onLockCurrentSim()
                        if (!locked) {
                            pinFeedback = strings.simLockStatusMissing to false
                        }
                    },
                    enabled = simSnapshot.hasSim,
                    modifier = Modifier
                        .weight(1.3f)
                        .height(48.dp)
                        .testTag("lock_current_sim_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(strings.simLockCurrentSimBtn, maxLines = 1)
                }
                if (settings.simLockEnabled) {
                    OutlinedButton(
                        onClick = onDisableLock,
                        modifier = Modifier
                            .weight(0.9f)
                            .height(48.dp)
                            .testTag("disable_sim_lock_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.simLockDisableBtn, maxLines = 1)
                    }
                }
            }

            // Quick Operator MCC-MNC Lock chips (works even with No SIM)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickOperators.forEach { (code, name) ->
                    val selected = settings.simLockEnabled && settings.lockedOperatorMccMnc == code
                    FilterChip(
                        selected = selected,
                        onClick = { onLockOperator(code, name) },
                        label = { Text("$name $code") },
                        modifier = Modifier.testTag("lock_operator_${code.replace("-", "_")}")
                    )
                }
            }

            // Optional 4–6 digit Guard PIN setup
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = pinDraft,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pinDraft = it },
                    placeholder = { Text(strings.simLockPinHint) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sim_guard_pin_input")
                )
                OutlinedButton(
                    onClick = {
                        if (SimLockManager.isValidPin(pinDraft) && onSavePin(pinDraft)) {
                            pinDraft = ""
                            pinFeedback = "PIN ✓" to true
                        } else {
                            pinFeedback = strings.simLockPinHint to false
                        }
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("save_sim_guard_pin_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(strings.simLockSavePinBtn, maxLines = 1)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                pinFeedback?.let { (msg, ok) ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (ok) SignalEmerald else AlertCoral
                    )
                } ?: Spacer(Modifier.width(1.dp))

                if (settings.simPinLockHash.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            onRemovePin()
                            pinFeedback = null
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("remove_sim_guard_pin_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(strings.simLockRemovePinBtn, maxLines = 1)
                    }
                }
            }

            // Single Node ID Lock (IMEI-style software ID + optional 1-to-1 peer lock)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .border(
                        1.dp,
                        if (settings.singleNodeLockEnabled) SignalEmerald.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(14.dp)
                    )
                    .padding(12.dp)
                    .testTag("single_node_lock_section"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.singleNodeLockTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    val nodeMatched = SimLockManager.isNodeIdentityMatched(settings)
                    if (settings.singleNodeLockEnabled) {
                        StatusPill(
                            text = if (nodeMatched) strings.singleNodeMatchedPill else strings.singleNodeMismatchPill,
                            accentColor = if (nodeMatched) SignalEmerald else AlertCoral,
                            leadingDot = true,
                            modifier = Modifier.testTag("single_node_match_pill")
                        )
                    }
                }
                Text(
                    text = "Node ID: ${settings.effectiveNodeId}${if (settings.sandboxModeEnabled) " (${strings.radioTestOnBadge})" else ""}",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFont,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (settings.sandboxModeEnabled) QueueAmber else TelemetryCyan
                )
                if (settings.singleNodeLockEnabled && settings.lockedNodeId.isNotBlank() &&
                    settings.lockedNodeId != settings.effectiveNodeId
                ) {
                    Text(
                        text = "Locked To: ${settings.lockedNodeId}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                        color = AlertCoral
                    )
                }
                OutlinedTextField(
                    value = singlePeerDraft,
                    onValueChange = { singlePeerDraft = it.uppercase().take(16) },
                    placeholder = { Text(strings.singleNodeLockPeerHint, maxLines = 1) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFont),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("single_node_peer_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onEnableSingleNodeLock(singlePeerDraft) },
                        modifier = Modifier
                            .weight(1.25f)
                            .height(48.dp)
                            .testTag("enable_single_node_lock_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(strings.singleNodeLockOnBtn, maxLines = 1)
                    }
                    if (settings.singleNodeLockEnabled) {
                        OutlinedButton(
                            onClick = onDisableSingleNodeLock,
                            modifier = Modifier
                                .weight(0.85f)
                                .height(48.dp)
                                .testTag("disable_single_node_lock_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.singleNodeLockOffBtn, maxLines = 1)
                        }
                    }
                }
                Text(
                    text = strings.singleNodeLockNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Manual 15-Digit IMEI Lock (Luhn-validated, stored locally as salted SHA-256 hash + masked last 4)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .border(
                        1.dp,
                        if (settings.imeiLockEnabled) SignalEmerald.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(14.dp)
                    )
                    .padding(12.dp)
                    .testTag("imei_lock_section"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.imeiLockTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    if (settings.imeiLockEnabled) {
                        StatusPill(
                            text = strings.imeiLockActivePill,
                            accentColor = SignalEmerald,
                            leadingDot = true,
                            modifier = Modifier.testTag("imei_lock_active_pill")
                        )
                    }
                }

                if (settings.imeiLockEnabled) {
                    Text(
                        text = "IMEI: ${settings.lockedImeiMask}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFont,
                            fontWeight = FontWeight.Bold
                        ),
                        color = SignalEmerald,
                        modifier = Modifier.testTag("imei_lock_masked_text")
                    )
                }

                OutlinedTextField(
                    value = imeiDraft,
                    onValueChange = { raw ->
                        val digits = raw.filter(Char::isDigit).take(15)
                        imeiDraft = digits
                        imeiFeedback = null
                    },
                    placeholder = {
                        Text(
                            if (settings.imeiLockEnabled) strings.imeiLockVerifyHint else strings.imeiLockInputHint,
                            maxLines = 1
                        )
                    },
                    supportingText = {
                        val validLuhn = imeiDraft.length == 15 && SimLockManager.isValidImei(imeiDraft)
                        Text(
                            text = "${imeiDraft.length}/15${if (validLuhn) " ✓" else ""}",
                            color = if (validLuhn) SignalEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFont),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(if (settings.imeiLockEnabled) "imei_verify_input" else "imei_lock_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!settings.imeiLockEnabled) {
                        Button(
                            onClick = {
                                if (onLockImei(imeiDraft)) {
                                    imeiDraft = ""
                                    imeiFeedback = strings.imeiLockSavedMsg to true
                                } else {
                                    imeiFeedback = strings.imeiLockInvalidMsg to false
                                }
                            },
                            modifier = Modifier
                                .weight(1.35f)
                                .height(48.dp)
                                .testTag("lock_imei_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(strings.imeiLockBtn, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:*%2306%23")))
                                }
                            },
                            modifier = Modifier
                                .weight(0.75f)
                                .height(48.dp)
                                .testTag("open_imei_dialer_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(strings.imeiLockDialerBtn, maxLines = 1)
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                when (val result = onUnlockImei(imeiDraft)) {
                                    ImeiUnlockResult.Success -> {
                                        imeiDraft = ""
                                        imeiFeedback = null
                                    }
                                    is ImeiUnlockResult.RateLimited -> {
                                        imeiFeedback = "${strings.imeiCooldownMsg} ${result.remainingSeconds}s" to false
                                    }
                                    ImeiUnlockResult.Tampered -> {
                                        imeiFeedback = strings.imeiTamperedMsg to false
                                    }
                                    is ImeiUnlockResult.Mismatch -> {
                                        imeiFeedback = "${strings.imeiAttemptsLeftPrefix} ${result.remainingBeforeCooldown}" to false
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("unlock_imei_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(strings.imeiLockVerifyUnlockBtn, maxLines = 1)
                        }
                    }
                }

                imeiFeedback?.let { (msg, ok) ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (ok) SignalEmerald else AlertCoral
                    )
                }

                Text(
                    text = strings.imeiLockNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Honest Android System SIM Lock Settings shortcut
            OutlinedButton(
                onClick = {
                    val opened = runCatching {
                        context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
                    }.isSuccess
                    if (!opened) {
                        runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("open_android_sim_lock_settings_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.simLockOpenSystemBtn, maxLines = 1)
            }

            Text(
                text = strings.simLockHardwareNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun SimLockOverlayDialog(
    strings: UiStrings,
    lockStatus: SimLockCheckStatus,
    lockedLabel: String,
    onUnlock: (String) -> Boolean
) {
    var pinInput by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.5.dp, AlertCoral.copy(alpha = 0.6f), RoundedCornerShape(22.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.Warning,
                    contentDescription = null,
                    tint = AlertCoral,
                    modifier = Modifier.size(34.dp)
                )
                Text(
                    text = strings.simLockUnlockTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${if (lockStatus == SimLockCheckStatus.SIM_MISSING) strings.simLockStatusMissing else strings.simLockStatusMismatch} ($lockedLabel)",
                    style = MaterialTheme.typography.bodySmall,
                    color = AlertCoral
                )
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = {
                        if (it.length <= 6 && it.all(Char::isDigit)) {
                            pinInput = it
                            showError = false
                        }
                    },
                    placeholder = { Text(strings.simLockPinHint) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    isError = showError,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sim_guard_unlock_input")
                )
                if (showError) {
                    Text(
                        text = strings.simLockWrongPin,
                        style = MaterialTheme.typography.labelSmall,
                        color = AlertCoral
                    )
                }
                Button(
                    onClick = {
                        val ok = onUnlock(pinInput)
                        if (!ok) {
                            showError = true
                            pinInput = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SignalEmerald),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("sim_guard_unlock_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.simLockUnlockBtn)
                }
            }
        }
    }
}
