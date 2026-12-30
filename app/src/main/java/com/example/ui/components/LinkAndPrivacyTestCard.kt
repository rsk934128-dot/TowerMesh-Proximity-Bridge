package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.EmergencyServiceState
import com.example.core.LinkPairingHelper
import com.example.core.PairLinkPayload
import com.example.core.PeerLockAction
import com.example.core.PrivacyAuditCheck
import com.example.core.SecurityShieldReport
import com.example.core.SimSnapshot
import com.example.data.AppLanguage
import com.example.data.RadarSettings
import com.example.ui.UiStrings
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.TelemetryCyan

@Composable
fun LinkAndPrivacyTestCard(
    strings: UiStrings,
    language: AppLanguage,
    settings: RadarSettings,
    securityShield: SecurityShieldReport,
    simSnapshot: SimSnapshot,
    serviceState: EmergencyServiceState,
    onPingLinkedPeer: (String) -> Unit,
    onPairPeer: (PairLinkPayload) -> Unit = {},
    onUnlinkPeer: () -> Unit = {},
    onToggleRemoteLockConsent: (Boolean) -> Unit = {},
    onSendRemoteLock: (PeerLockAction) -> Unit = {},
    onLocalOverrideUnlock: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val myLink = remember(settings.virtualCallerId, settings.effectiveNodeId, securityShield.deviceBindingToken) {
        LinkPairingHelper.buildPairLink(
            callerId = settings.virtualCallerId,
            nodeId = settings.effectiveNodeId,
            bindToken = securityShield.deviceBindingToken
        )
    }

    var copiedNotice by remember { mutableStateOf(false) }
    var pasteInput by remember { mutableStateOf("") }
    var linkError by remember { mutableStateOf<String?>(null) }
    var auditResults by remember { mutableStateOf<List<PrivacyAuditCheck>>(emptyList()) }
    var lastAuditAt by remember { mutableStateOf<Long?>(null) }

    val linkedPeer = remember(settings.pairedPeerCallerId, settings.pairedPeerNodeId, settings.pairedPeerBindToken) {
        if (settings.pairedPeerCallerId.isNotBlank()) {
            PairLinkPayload(
                callerId = settings.pairedPeerCallerId,
                nodeId = settings.pairedPeerNodeId.ifBlank { "99-0000-000000-000" },
                bindToken = settings.pairedPeerBindToken.ifBlank { "BND-PAIRED" },
                tag = ""
            )
        } else {
            null
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("link_privacy_test_card"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .border(1.dp, TelemetryCyan.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Title
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Link,
                    contentDescription = null,
                    tint = TelemetryCyan,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.linkTestTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = strings.linkTestSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Shareable zero-IMEI link box
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = strings.linkMyCodeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = myLink,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFont,
                        fontWeight = FontWeight.Medium
                    ),
                    color = SignalEmerald,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("my_pair_link_text")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("CellMesh Pair Link", myLink))
                            copiedNotice = true
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("copy_pair_link_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(if (copiedNotice) strings.linkCopiedLabel else strings.linkCopyBtn, maxLines = 1)
                    }
                    Button(
                        onClick = {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, myLink)
                            }
                            runCatching { context.startActivity(Intent.createChooser(intent, strings.linkShareBtn)) }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("share_pair_link_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(strings.linkShareBtn, maxLines = 1)
                    }
                }
            }

            // Paste & connect peer link
            OutlinedTextField(
                value = pasteInput,
                onValueChange = {
                    pasteInput = it
                    linkError = null
                },
                placeholder = { Text(strings.linkPasteHint, maxLines = 1) },
                singleLine = true,
                textStyle = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("paste_pair_link_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val parsed = LinkPairingHelper.parseAndVerifyPairLink(pasteInput)
                        if (parsed != null) {
                            onPairPeer(parsed)
                            linkError = null
                        } else {
                            linkError = strings.linkInvalidMsg
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("verify_pair_link_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(strings.linkVerifyConnectBtn, maxLines = 1)
                }
                linkedPeer?.let { peer ->
                    Button(
                        onClick = { onPingLinkedPeer(peer.callerId) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SignalEmerald,
                            contentColor = Color(0xFF02261A)
                        ),
                        modifier = Modifier
                            .weight(0.9f)
                            .height(48.dp)
                            .testTag("ping_linked_peer_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Sensors, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.linkConnectedPingBtn, maxLines = 1)
                    }
                }
            }

            linkError?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelSmall,
                    color = AlertCoral
                )
            }

            linkedPeer?.let { peer ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SignalEmerald.copy(alpha = 0.12f))
                        .border(1.dp, SignalEmerald.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(12.dp)
                        .testTag("linked_peer_verified_box"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = SignalEmerald, modifier = Modifier.size(18.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${strings.linkConnectedPrefix} ${peer.callerId}",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFont),
                                color = SignalEmerald
                            )
                            Text(
                                text = "${peer.nodeId} • ${peer.bindToken}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = onUnlinkPeer,
                            enabled = !settings.isChangeLockedByPeer,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("unlink_paired_peer_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Rounded.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.remoteLockUnlinkBtn, maxLines = 1)
                        }
                    }

                    // Cross-Device Change Lock controls (mutually consented over Hotspot/LAN)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onSendRemoteLock(PeerLockAction.LOCK) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AlertCoral,
                                contentColor = Color(0xFF330608)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("send_remote_lock_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.remoteLockSendBtn, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onSendRemoteLock(PeerLockAction.UNLOCK) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("send_remote_unlock_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.remoteUnlockSendBtn, maxLines = 1)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.65f))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.remoteLockConsentTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = strings.remoteLockConsentDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.remoteLockEnabled,
                            onCheckedChange = onToggleRemoteLockConsent,
                            enabled = !settings.isChangeLockedByPeer,
                            modifier = Modifier.testTag("remote_lock_consent_switch")
                        )
                    }

                    Text(
                        text = strings.remoteLockHonestNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (settings.isChangeLockedByPeer) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(AlertCoral.copy(alpha = 0.14f))
                        .border(1.dp, AlertCoral.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                        .padding(12.dp)
                        .testTag("remote_lock_active_banner"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = AlertCoral, modifier = Modifier.size(20.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.remoteLockActiveBanner,
                            style = MaterialTheme.typography.labelMedium,
                            color = AlertCoral
                        )
                        Text(
                            text = settings.pairedPeerCallerId,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    OutlinedButton(
                        onClick = onLocalOverrideUnlock,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("remote_lock_local_override_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(strings.remoteLockLocalOverrideBtn, maxLines = 1)
                    }
                }
            }

            // Live Carrier Exposure & Privacy Self-Audit
            OutlinedButton(
                onClick = {
                    auditResults = LinkPairingHelper.runLivePrivacyAudit(
                        settings = settings,
                        simSnapshot = simSnapshot,
                        serviceState = serviceState,
                        integrityState = securityShield.integrityState,
                        bindToken = securityShield.deviceBindingToken
                    )
                    lastAuditAt = System.currentTimeMillis()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("run_privacy_audit_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.linkRunAuditBtn, maxLines = 1)
            }

            if (auditResults.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                        .padding(12.dp)
                        .testTag("privacy_audit_results_box"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    lastAuditAt?.let { ts ->
                        Text(
                            text = "${strings.linkAuditTimePrefix} ${formatTimeShort(ts)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                            color = TelemetryCyan
                        )
                    }
                    auditResults.forEach { check ->
                        val isBn = language == AppLanguage.BN
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = if (check.passed) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = if (check.passed) SignalEmerald else AlertCoral,
                                modifier = Modifier.size(17.dp).padding(top = 2.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isBn) check.labelBn else check.labelEn,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (check.passed) MaterialTheme.colorScheme.onSurface else AlertCoral
                                )
                                Text(
                                    text = if (isBn) check.detailBn else check.detailEn,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = strings.linkCarrierTruthNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
