package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.JarvisSettings
import com.example.engine.DeviceDiagnostics
import com.example.engine.ProactiveAlert
import com.example.engine.VoiceEngineState
import com.example.ui.components.ArcReactorVoiceCore
import com.example.ui.components.StatusPillChip
import com.example.viewmodel.ChatTurn

private val QUICK_COMMAND_PRESETS = listOf(
    "System diagnostics report",
    "Turn on flashlight",
    "Remember my Wi-Fi code is Stark2026",
    "Read my notifications",
    "Screen an unknown caller",
    "Mera battery status batao"
)

@Composable
fun CoreHudScreen(
    voiceState: VoiceEngineState,
    voiceAmplitude: Float,
    partialTranscript: String,
    isProcessingAi: Boolean,
    settings: JarvisSettings,
    diagnostics: DeviceDiagnostics,
    proactiveAlerts: List<ProactiveAlert>,
    chatTurns: List<ChatTurn>,
    memoryCount: Int,
    onTapVoiceCore: () -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onToggleOfflineMode: (Boolean) -> Unit,
    onToggleTts: (Boolean) -> Unit,
    onSubmitCommand: (String) -> Unit
) {
    var commandText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val isKeyboardOpen = WindowInsets.ime.getBottom(density) > 0
    val coreDiameter by animateDpAsState(
        targetValue = if (isKeyboardOpen) 78.dp else 156.dp,
        animationSpec = spring(stiffness = 320f),
        label = "mobile_core_diameter"
    )

    LaunchedEffect(chatTurns.size) {
        if (chatTurns.isNotEmpty()) {
            listState.animateScrollToItem(chatTurns.lastIndex)
        }
    }

    val coreStatusText = when {
        isProcessingAi -> "NEURAL SYNTHESIS…"
        voiceState == VoiceEngineState.LISTENING -> "CAPTURING VOICE…"
        voiceState == VoiceEngineState.SPEAKING -> "VOCAL OUTPUT ACTIVE"
        voiceState == VoiceEngineState.WAKE_ARMED -> "WAKE ARMED: \"${settings.wakeWord.uppercase()}\""
        settings.offlineOnlyMode -> "OFFLINE SECURE STANDBY"
        else -> "STANDBY • TAP CORE TO SPEAK"
    }

    val coreStatusColor = when {
        isProcessingAi -> MaterialTheme.colorScheme.secondary
        voiceState == VoiceEngineState.SPEAKING -> MaterialTheme.colorScheme.tertiary
        settings.offlineOnlyMode -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .widthIn(max = 720.dp)
            .padding(horizontal = 16.dp)
    ) {
        // Top HUD Header Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "JARVIS CORE",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "BATT ${diagnostics.batteryPercent}% • ${diagnostics.networkLabel.uppercase()} • $memoryCount MEMORIES",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusPillChip(
                label = if (settings.biometricGuardEnabled) "BIO-LOCK" else "OPEN",
                color = if (settings.biometricGuardEnabled) {
                    MaterialTheme.colorScheme.tertiary
                } else {
                    MaterialTheme.colorScheme.secondary
                }
            )
        }

        // Proactive Alerts Strip (auto-hidden when keyboard is open on mobile to save space)
        AnimatedVisibility(visible = proactiveAlerts.isNotEmpty() && !isKeyboardOpen) {
            val alert = proactiveAlerts.firstOrNull()
            if (alert != null) {
                val alertColor = when (alert.severity) {
                    "CRITICAL" -> MaterialTheme.colorScheme.error
                    "WARNING" -> MaterialTheme.colorScheme.secondary
                    else -> MaterialTheme.colorScheme.primary
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = alertColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, alertColor.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Proactive alert",
                            tint = alertColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = alert.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = alertColor
                            )
                            Text(
                                text = alert.detail,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Holographic Arc Reactor Voice Hub
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = if (isKeyboardOpen) 2.dp else 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ArcReactorVoiceCore(
                voiceState = voiceState,
                isThinking = isProcessingAi,
                amplitude = voiceAmplitude,
                isOfflineMode = settings.offlineOnlyMode,
                onTap = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onTapVoiceCore()
                },
                diameter = coreDiameter
            )

            Spacer(modifier = Modifier.height(6.dp))

            StatusPillChip(
                label = coreStatusText,
                color = coreStatusColor
            )

            if (partialTranscript.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "\"$partialTranscript\"",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Mode Control Chips: Wake Word, Offline Secure, Voice Output
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 4.dp)
            ) {
                item {
                    FilterChip(
                        selected = settings.wakeWordArmed,
                        onClick = { onToggleWakeWord(!settings.wakeWordArmed) },
                        label = {
                            Text(
                                text = "Wake: ${settings.wakeWord}",
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Hearing,
                                contentDescription = "Toggle wake word",
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.secondary,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.secondary
                        ),
                        modifier = Modifier.testTag("wake_word_chip")
                    )
                }
                item {
                    FilterChip(
                        selected = settings.offlineOnlyMode,
                        onClick = { onToggleOfflineMode(!settings.offlineOnlyMode) },
                        label = {
                            Text(
                                text = if (settings.offlineOnlyMode) "Offline Secure" else "Cloud + Offline",
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (settings.offlineOnlyMode) Icons.Default.WifiOff else Icons.Default.Shield,
                                contentDescription = "Toggle offline mode",
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.error,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.testTag("offline_mode_chip")
                    )
                }
                item {
                    FilterChip(
                        selected = settings.ttsEnabled,
                        onClick = { onToggleTts(!settings.ttsEnabled) },
                        label = {
                            Text(
                                text = if (settings.ttsEnabled) "Voice On" else "Muted",
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (settings.ttsEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                contentDescription = "Toggle voice output",
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.tertiary,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.tertiary
                        ),
                        modifier = Modifier.testTag("tts_toggle_chip")
                    )
                }
            }
        }

        if (isProcessingAi) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }

        // Conversation & Command Log Stream
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 6.dp)
        ) {
            items(chatTurns, key = { it.id }) { turn ->
                ChatTurnBubble(turn = turn)
            }
        }

        // Quick Command Suggestions
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(QUICK_COMMAND_PRESETS) { preset ->
                AssistChip(
                    onClick = { onSubmitCommand(preset) },
                    label = {
                        Text(
                            text = preset,
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        labelColor = MaterialTheme.colorScheme.onSurface
                    )
                )
            }
        }

        // Command Input Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = commandText,
                onValueChange = { commandText = it },
                modifier = Modifier
                    .weight(1f)
                    .testTag("command_input_field"),
                placeholder = {
                    Text(
                        text = "Command Jarvis (English / Hinglish)…",
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        if (commandText.isNotBlank()) {
                            onSubmitCommand(commandText)
                            commandText = ""
                        }
                    }
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                )
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(52.dp)
            ) {
                IconButton(
                    onClick = {
                        if (commandText.isNotBlank()) {
                            onSubmitCommand(commandText)
                            commandText = ""
                        }
                    },
                    modifier = Modifier.testTag("send_command_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send command",
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatTurnBubble(turn: ChatTurn) {
    val isUser = turn.isUser
    val alignment = if (isUser) Alignment.End else Alignment.Start
    val accent = when {
        turn.isError -> MaterialTheme.colorScheme.error
        isUser -> MaterialTheme.colorScheme.secondary
        turn.isOffline -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 320.dp),
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp
            ),
            color = if (isUser) {
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
            } else {
                MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
            },
            border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isUser) "OPERATOR" else "JARVIS",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                    if (turn.isOffline) {
                        Text(
                            text = "• OFFLINE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = turn.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (turn.actionBadge.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accent.copy(alpha = 0.14f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if ("BIOMETRIC" in turn.actionBadge) Icons.Default.Fingerprint else Icons.Default.Memory,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = turn.actionBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = accent
                            )
                        }
                    }
                }
            }
        }
    }
}
