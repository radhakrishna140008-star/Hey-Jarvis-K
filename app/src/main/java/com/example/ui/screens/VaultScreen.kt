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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.CommandLogItem
import com.example.data.JarvisSettings
import com.example.data.SmartMemoryItem
import com.example.engine.VoiceOption
import com.example.security.BiometricHardwareStatus
import com.example.security.CryptoVault
import com.example.ui.components.HudGlassCard
import com.example.ui.components.HudSectionHeader
import com.example.ui.components.StatusPillChip
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SPEAKING_STYLE_PRESETS = listOf(
    "Adaptive Mirror",
    "Hinglish Casual",
    "Stark British Wit",
    "Warm Friendly",
    "Crisp Executive"
)

@Composable
fun VaultScreen(
    settings: JarvisSettings,
    memories: List<SmartMemoryItem>,
    commandLogs: List<CommandLogItem>,
    availableVoices: List<VoiceOption>,
    biometricStatus: BiometricHardwareStatus,
    onAddMemory: (String, String, String) -> Unit,
    onDeleteMemory: (Long) -> Unit,
    onDeleteLog: (Long) -> Unit,
    onClearAllLogs: () -> Unit,
    onUpdateWakeWord: (String) -> Unit,
    onToggleBiometricGuard: (Boolean) -> Unit,
    onToggleOfflineOnly: (Boolean) -> Unit,
    onToggleProactiveAlerts: (Boolean) -> Unit,
    onUpdateBatteryThreshold: (Int) -> Unit,
    onSelectSpeakingStyle: (String) -> Unit,
    onUpdateUserStyleSample: (String) -> Unit,
    onUpdateTtsPitch: (Float) -> Unit,
    onUpdateTtsRate: (Float) -> Unit,
    onSelectTtsVoice: (String) -> Unit
) {
    var showAddMemoryDialog by remember { mutableStateOf(false) }
    var wakeWordInput by remember(settings.wakeWord) { mutableStateOf(settings.wakeWord) }
    var styleSampleInput by remember(settings.userStyleSample) { mutableStateOf(settings.userStyleSample) }
    val timeFormatter = remember { SimpleDateFormat("MMM d • HH:mm", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 760.dp)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 14.dp, bottom = 24.dp)
    ) {
        // 1. Smart Memory System
        item {
            HudGlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HudSectionHeader(
                        title = "Smart Memory Matrix",
                        subtitle = "${memories.size} encrypted facts auto-recalled by Jarvis",
                        icon = Icons.Default.Psychology
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { showAddMemoryDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_memory_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save New Memory Fact")
                }
                Spacer(modifier = Modifier.height(10.dp))
                if (memories.isEmpty()) {
                    Text(
                        text = "Tell Jarvis anything (e.g., \"Remember my gate code is 4820\" or \"Yaad rakhna mera gym 7 baje hai\") and it will auto-save, encrypt, and recall it whenever you ask.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    memories.take(12).forEach { mem ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = mem.topic,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        StatusPillChip(
                                            label = mem.category.uppercase(),
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = mem.content,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = "KEYSTORE ${mem.ivFingerprint}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onDeleteMemory(mem.id) }) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Delete memory",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Wake Word, Speaking Style Mimicry & Natural Voice Synthesis
        item {
            HudGlassCard(accentColor = MaterialTheme.colorScheme.secondary) {
                HudSectionHeader(
                    title = "Voice Persona & Wake Word",
                    subtitle = "Talk like you talk • Custom wake phrase • Natural TTS",
                    icon = Icons.Default.RecordVoiceOver,
                    accentColor = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.height(12.dp))

                // Custom Wake Word Field
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = wakeWordInput,
                        onValueChange = { wakeWordInput = it },
                        label = { Text("Custom Wake Word") },
                        leadingIcon = { Icon(Icons.Default.Hearing, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("wake_word_input")
                    )
                    Button(
                        onClick = { onUpdateWakeWord(wakeWordInput) },
                        modifier = Modifier.testTag("save_wake_word_button")
                    ) {
                        Text("Save")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "CONVERSATION & REPLY STYLE",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SPEAKING_STYLE_PRESETS) { preset ->
                        FilterChip(
                            selected = settings.speakingStylePreset == preset,
                            onClick = { onSelectSpeakingStyle(preset) },
                            label = { Text(preset, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = styleSampleInput,
                    onValueChange = {
                        styleSampleInput = it
                        onUpdateUserStyleSample(it)
                    },
                    label = { Text("How You Talk Sample (Jarvis mirrors your phrasing & vibe)") },
                    placeholder = { Text("e.g. Bro chill kar, 5 min mein call karta hoon, scene sorted hai!") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("user_style_sample_input"),
                    maxLines = 3
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "NATURAL VOICE ENGINE (PITCH ${"%.2f".format(settings.ttsPitch)} • SPEED ${"%.2f".format(settings.ttsRate)}x)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Slider(
                    value = settings.ttsPitch,
                    onValueChange = onUpdateTtsPitch,
                    valueRange = 0.7f..1.35f
                )
                Slider(
                    value = settings.ttsRate,
                    onValueChange = onUpdateTtsRate,
                    valueRange = 0.7f..1.45f
                )

                if (availableVoices.isNotEmpty()) {
                    Text(
                        text = "INSTALLED NEURAL / SYSTEM VOICES",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(availableVoices, key = { it.id }) { voice ->
                            FilterChip(
                                selected = settings.ttsVoiceName == voice.id,
                                onClick = { onSelectTtsVoice(voice.id) },
                                label = { Text(voice.displayName, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }
        }

        // 3. Biometrics, Offline Security & Proactive Alerts
        item {
            HudGlassCard(accentColor = MaterialTheme.colorScheme.tertiary) {
                HudSectionHeader(
                    title = "Security & Proactive Protocols",
                    subtitle = biometricStatus.label,
                    icon = Icons.Default.Fingerprint,
                    accentColor = MaterialTheme.colorScheme.tertiary
                )
                Spacer(modifier = Modifier.height(10.dp))

                SecurityToggleRow(
                    title = "Biometric Command Guard",
                    subtitle = "Require Face/Fingerprint before critical commands, calls & smart home triggers",
                    checked = settings.biometricGuardEnabled,
                    onCheckedChange = onToggleBiometricGuard,
                    tag = "biometric_guard_switch"
                )
                SecurityToggleRow(
                    title = "Offline-Only Security Mode",
                    subtitle = "Use on-device offline speech recognition & local interpreter (zero cloud calls)",
                    checked = settings.offlineOnlyMode,
                    onCheckedChange = onToggleOfflineOnly,
                    tag = "offline_only_switch"
                )
                SecurityToggleRow(
                    title = "Proactive System Alerts",
                    subtitle = "Warn automatically on low battery, thermal spikes & unread messages",
                    checked = settings.proactiveAlertsEnabled,
                    onCheckedChange = onToggleProactiveAlerts,
                    tag = "proactive_alerts_switch"
                )

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "LOW BATTERY PROACTIVE ALERT AT ${settings.lowBatteryThreshold}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.tertiary
                )
                Slider(
                    value = settings.lowBatteryThreshold.toFloat(),
                    onValueChange = { onUpdateBatteryThreshold(it.toInt()) },
                    valueRange = 10f..45f
                )
            }
        }

        // 4. AES-256-GCM Encrypted Command Logs
        item {
            HudGlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HudSectionHeader(
                        title = "Encrypted Command Vault",
                        subtitle = if (CryptoVault.isHardwareKeystoreActive) {
                            "Android Keystore • AES-256-GCM Active"
                        } else {
                            "Local AES-256-GCM Active"
                        },
                        icon = Icons.Default.Lock
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPillChip(
                        label = "${commandLogs.size} ENCRYPTED LOGS",
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (commandLogs.isNotEmpty()) {
                        OutlinedButton(
                            onClick = onClearAllLogs,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.testTag("clear_vault_logs_button")
                        ) {
                            Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Purge Vault")
                        }
                    }
                }
            }
        }

        if (commandLogs.isEmpty()) {
            item {
                HudGlassCard {
                    Text(
                        text = "No voice commands logged yet. Every command you issue is encrypted locally with a unique AES-256-GCM initialization vector.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(commandLogs.take(25), key = { it.id }) { log ->
                HudGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = log.command,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = log.response,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${log.ivFingerprint} • ${log.actionSummary} • ${timeFormatter.format(Date(log.timestamp))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = "CIPHER: ${log.ciphertextPreview}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onDeleteLog(log.id) }) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Delete log entry",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddMemoryDialog) {
        AddMemoryDialog(
            onDismiss = { showAddMemoryDialog = false },
            onSave = { topic, content, category ->
                onAddMemory(topic, content, category)
                showAddMemoryDialog = false
            }
        )
    }
}

@Composable
private fun SecurityToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}

@Composable
private fun AddMemoryDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var topic by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Personal") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "STORE ENCRYPTED MEMORY",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("Topic (e.g. Locker PIN, Bike Parking)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Details Jarvis Should Remember") },
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("Personal", "Work", "Reminder", "Preference", "Security")) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (topic.isNotBlank() && content.isNotBlank()) {
                        onSave(topic, content, category)
                    }
                },
                modifier = Modifier.testTag("confirm_add_memory_button")
            ) {
                Text("Encrypt & Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
