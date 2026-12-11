package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.service.LiveNotificationItem
import com.example.ui.components.HudGlassCard
import com.example.ui.components.HudSectionHeader
import com.example.ui.components.StatusPillChip
import com.example.viewmodel.CommsUiState

@Composable
fun CommsScreen(
    commsState: CommsUiState,
    notifications: List<LiveNotificationItem>,
    screenContext: String,
    autoReadEnabled: Boolean,
    speakingStyle: String,
    onToggleAutoRead: (Boolean) -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onRefreshEnvironment: () -> Unit,
    onReadNotificationAloud: (LiveNotificationItem) -> Unit,
    onDraftAutoReply: (LiveNotificationItem) -> Unit,
    onUpdateDraftText: (String) -> Unit,
    onSendDraftedReply: () -> Unit,
    onUpdateCallScreenInputs: (String, String) -> Unit,
    onGenerateCallScreening: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onDialContact: (String) -> Unit,
    onSmsContact: (String, String) -> Unit
) {
    var contactFilter by remember { mutableStateOf("") }
    var quickDialNumber by remember { mutableStateOf("") }

    val filteredContacts = remember(commsState.contacts, contactFilter) {
        if (contactFilter.isBlank()) commsState.contacts.take(15)
        else commsState.contacts.filter {
            it.name.contains(contactFilter, ignoreCase = true) ||
                it.phoneNumber.contains(contactFilter)
        }.take(15)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 760.dp)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 14.dp, bottom = 24.dp)
    ) {
        // Screen Awareness & Notification Bridge Header
        item {
            HudGlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HudSectionHeader(
                        title = "Screen & Comms Awareness",
                        subtitle = screenContext,
                        icon = Icons.Default.Visibility
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPillChip(
                        label = if (commsState.notificationAccessEnabled) "LISTENER ACTIVE" else "ACCESS REQUIRED",
                        color = if (commsState.notificationAccessEnabled) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.secondary
                        }
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onRefreshEnvironment) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh comms status",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (!commsState.notificationAccessEnabled) {
                            Button(
                                onClick = onOpenNotificationAccess,
                                modifier = Modifier.testTag("grant_notification_access_button")
                            ) {
                                Text("Enable Access")
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-Read Incoming Alerts", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Jarvis announces incoming messages aloud automatically",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = autoReadEnabled,
                        onCheckedChange = onToggleAutoRead,
                        modifier = Modifier.testTag("auto_read_notifications_switch")
                    )
                }
            }
        }

        // AI Auto-Reply Composer (appears when drafting a reply to a live notification)
        if (commsState.activeDraftTarget != null) {
            item {
                val target = commsState.activeDraftTarget
                HudGlassCard(accentColor = MaterialTheme.colorScheme.tertiary) {
                    HudSectionHeader(
                        title = "AI Reply to ${target.sender}",
                        subtitle = "Styled in \"$speakingStyle\" • ${target.appLabel}",
                        icon = Icons.Default.AutoAwesome,
                        accentColor = MaterialTheme.colorScheme.tertiary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Incoming: \"${target.message}\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    if (commsState.isDraftingReply) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text("Drafting reply in your personal tone…", style = MaterialTheme.typography.bodyMedium)
                        }
                    } else {
                        OutlinedTextField(
                            value = commsState.draftedReply,
                            onValueChange = onUpdateDraftText,
                            label = { Text("Reply text") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auto_reply_text_field")
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = onSendDraftedReply,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("send_auto_reply_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (target.canDirectReply) "Send Direct Inline Reply" else "Open SMS with Reply")
                        }
                    }
                }
            }
        }

        if (!commsState.commsError.isNullOrBlank()) {
            item {
                Text(
                    text = commsState.commsError,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }

        // Live Notifications & Incoming Messages Stream
        item {
            HudSectionHeader(
                title = "Live Notifications & Messages",
                subtitle = "${notifications.size} captured on device",
                icon = Icons.Default.NotificationsActive
            )
        }

        if (notifications.isEmpty()) {
            item {
                HudGlassCard {
                    Text(
                        text = if (commsState.notificationAccessEnabled) {
                            "Standing by for incoming notifications. New WhatsApp, SMS, and app messages will appear here with instant voice readout & AI auto-reply."
                        } else {
                            "Enable Notification Access above so Jarvis can read incoming messages aloud and send instant replies in your speaking style."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(notifications.take(12), key = { it.key }) { notif ->
                HudGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${notif.sender} • ${notif.appLabel}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = notif.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onReadNotificationAloud(notif) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Read Aloud")
                        }
                        FilledTonalButton(
                            onClick = { onDraftAutoReply(notif) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("AI Auto-Reply")
                        }
                    }
                }
            }
        }

        // Smart Call Screening Assistant
        item {
            HudGlassCard(accentColor = MaterialTheme.colorScheme.secondary) {
                HudSectionHeader(
                    title = "Smart Call Screening",
                    subtitle = "Handle unknown callers with Jarvis screening scripts",
                    icon = Icons.Default.PhoneInTalk,
                    accentColor = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = commsState.callScreenCaller,
                    onValueChange = { onUpdateCallScreenInputs(it, commsState.callScreenContext) },
                    label = { Text("Caller Name or Unknown Number") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("call_screen_caller_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = commsState.callScreenContext,
                    onValueChange = { onUpdateCallScreenInputs(commsState.callScreenCaller, it) },
                    label = { Text("Situation (e.g. In a meeting / Delivery / Spam check)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onGenerateCallScreening,
                    enabled = !commsState.isGeneratingCallScreen,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("generate_call_screen_button")
                ) {
                    if (commsState.isGeneratingCallScreen) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text("Generate & Speak Screening Response")
                }
                if (commsState.callScreenResult.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = commsState.callScreenResult,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }

        // Contacts & Voice Dialer / Quick SMS
        item {
            HudGlassCard {
                HudSectionHeader(
                    title = "Contacts & Voice Dialer",
                    subtitle = "Biometric-protected dial & instant SMS launcher",
                    icon = Icons.Default.Contacts
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = quickDialNumber,
                        onValueChange = { quickDialNumber = it },
                        label = { Text("Phone number or contact") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_dial_input")
                    )
                    IconButton(
                        onClick = { if (quickDialNumber.isNotBlank()) onDialContact(quickDialNumber) },
                        modifier = Modifier.testTag("quick_dial_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Call,
                            contentDescription = "Dial number",
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    IconButton(
                        onClick = { if (quickDialNumber.isNotBlank()) onSmsContact(quickDialNumber, "") },
                        modifier = Modifier.testTag("quick_sms_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Message,
                            contentDescription = "Send SMS",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (!commsState.hasContactsPermission) {
                    OutlinedButton(
                        onClick = onRequestContactsPermission,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("grant_contacts_permission_button")
                    ) {
                        Icon(Icons.Default.Contacts, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Grant Contacts Access for Voice Calling")
                    }
                } else {
                    OutlinedTextField(
                        value = contactFilter,
                        onValueChange = { contactFilter = it },
                        label = { Text("Search ${commsState.contacts.size} device contacts…") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    filteredContacts.forEach { contact ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(contact.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    contact.phoneNumber,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row {
                                IconButton(onClick = { onDialContact(contact.phoneNumber) }) {
                                    Icon(
                                        Icons.Default.Call,
                                        contentDescription = "Call ${contact.name}",
                                        tint = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                                IconButton(onClick = { onSmsContact(contact.phoneNumber, "") }) {
                                    Icon(
                                        Icons.Default.Message,
                                        contentDescription = "Message ${contact.name}",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
