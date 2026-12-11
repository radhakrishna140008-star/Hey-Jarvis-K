package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.engine.VoiceEngineState
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun HudGlassCard(
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.28f)),
        tonalElevation = 4.dp
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        listOf(
                            accentColor.copy(alpha = 0.06f),
                            Color.Transparent
                        )
                    )
                )
                .padding(16.dp),
            content = content
        )
    }
}

@Composable
fun HudSectionHeader(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun StatusPillChip(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * Interactive Stark-HUD Holographic Arc Reactor Voice Core with rotating segmented rings
 * and real-time voice amplitude modulation.
 */
@Composable
fun ArcReactorVoiceCore(
    voiceState: VoiceEngineState,
    isThinking: Boolean,
    amplitude: Float,
    isOfflineMode: Boolean,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    diameter: Dp = 188.dp
) {
    val primaryColor = when {
        isThinking -> MaterialTheme.colorScheme.secondary
        voiceState == VoiceEngineState.LISTENING -> MaterialTheme.colorScheme.primary
        voiceState == VoiceEngineState.SPEAKING -> MaterialTheme.colorScheme.tertiary
        voiceState == VoiceEngineState.WAKE_ARMED -> MaterialTheme.colorScheme.secondary
        isOfflineMode -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }
    val secondaryColor = MaterialTheme.colorScheme.secondary

    val infinite = rememberInfiniteTransition(label = "arc_reactor")
    val outerAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isThinking || voiceState == VoiceEngineState.LISTENING) 4200 else 11000,
                easing = LinearEasing
            )
        ),
        label = "outer_angle"
    )
    val innerAngle by infinite.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (voiceState == VoiceEngineState.SPEAKING) 3200 else 7800,
                easing = LinearEasing
            )
        ),
        label = "inner_angle"
    )
    val idlePulse by infinite.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "idle_pulse"
    )

    val animatedAmp by animateFloatAsState(
        targetValue = amplitude.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = 280f),
        label = "amp_spring"
    )

    val actionDesc = when {
        voiceState == VoiceEngineState.LISTENING -> "Stop listening"
        voiceState == VoiceEngineState.SPEAKING -> "Stop Jarvis voice"
        else -> "Activate Jarvis voice command"
    }

    Box(
        modifier = modifier
            .size(diameter)
            .clip(CircleShape)
            .testTag("arc_reactor_voice_button")
            .semantics { contentDescription = actionDesc }
            .clickable(role = Role.Button, onClick = onTap),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension / 2f
            val dynamicBoost = 1f + (animatedAmp * 0.14f)

            // Outer radial holographic glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.28f * idlePulse),
                        primaryColor.copy(alpha = 0.06f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxR
                ),
                radius = maxR
            )

            // Rotating outer segmented HUD ring
            rotate(degrees = outerAngle, pivot = center) {
                val rOuter = maxR * 0.88f
                val arcSize = Size(rOuter * 2f, rOuter * 2f)
                val topLeft = Offset(center.x - rOuter, center.y - rOuter)
                for (i in 0 until 4) {
                    drawArc(
                        color = primaryColor.copy(alpha = 0.72f),
                        startAngle = i * 90f + 10f,
                        sweepAngle = 62f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            // Counter-rotating telemetry tick ring
            rotate(degrees = innerAngle, pivot = center) {
                val rTicks = maxR * 0.73f
                val tickCount = 24
                for (i in 0 until tickCount) {
                    val angleRad = Math.toRadians((i * (360.0 / tickCount)))
                    val len = if (i % 3 == 0) 9.dp.toPx() else 4.dp.toPx()
                    val start = Offset(
                        center.x + (rTicks - len) * cos(angleRad).toFloat(),
                        center.y + (rTicks - len) * sin(angleRad).toFloat()
                    )
                    val end = Offset(
                        center.x + rTicks * cos(angleRad).toFloat(),
                        center.y + rTicks * sin(angleRad).toFloat()
                    )
                    drawLine(
                        color = if (i % 6 == 0) secondaryColor.copy(alpha = 0.85f)
                        else primaryColor.copy(alpha = 0.42f),
                        start = start,
                        end = end,
                        strokeWidth = if (i % 3 == 0) 2.2.dp.toPx() else 1.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // Reactive voice pulse ring
            val coreR = maxR * 0.46f * dynamicBoost
            drawCircle(
                color = primaryColor.copy(alpha = 0.18f),
                radius = coreR * 1.15f,
                center = center
            )
            drawCircle(
                color = primaryColor.copy(alpha = 0.9f),
                radius = coreR,
                center = center,
                style = Stroke(width = 2.5.dp.toPx())
            )
        }

        // Central tactile icon badge
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(
                            primaryColor.copy(alpha = 0.34f),
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            val icon = when {
                voiceState == VoiceEngineState.LISTENING -> Icons.Default.GraphicEq
                voiceState == VoiceEngineState.SPEAKING -> Icons.Default.Stop
                else -> Icons.Default.Mic
            }
            Icon(
                imageVector = icon,
                contentDescription = actionDesc,
                tint = primaryColor,
                modifier = Modifier.size(30.dp)
            )
        }
    }
}

@Composable
fun TelemetryRingGauge(
    label: String,
    valueText: String,
    subText: String,
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = 180f),
        label = "gauge_progress"
    )
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(86.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 7.dp.toPx()
                val inset = stroke / 2f
                val arcSize = Size(size.width - stroke, size.height - stroke)
                drawArc(
                    color = color.copy(alpha = 0.16f),
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                drawArc(
                    color = color,
                    startAngle = 135f,
                    sweepAngle = 270f * animatedProgress,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = color
        )
        Text(
            text = subText,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
