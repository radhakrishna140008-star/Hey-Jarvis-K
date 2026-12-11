package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SmartHomeDevice
import com.example.engine.DeviceDiagnostics
import com.example.ui.components.HudGlassCard
import com.example.ui.components.HudSectionHeader
import com.example.ui.components.StatusPillChip
import com.example.ui.components.TelemetryRingGauge

@Composable
fun SystemsScreen(
    diagnostics: DeviceDiagnostics,
    appBrightness: Float,
    smartDevices: List<SmartHomeDevice>,
    onToggleFlashlight: () -> Unit,
    onMediaVolumeChange: (Int) -> Unit,
    onRingVolumeChange: (Int) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onOpenSettings: (String) -> Unit,
    onAddSmartDevice: (SmartHomeDevice) -> Unit,
    onTriggerSmartDevice: (SmartHomeDevice, Boolean) -> Unit,
    onDeleteSmartDevice: (Long) -> Unit
) {
    var showAddDeviceDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 760.dp)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 14.dp, bottom = 24.dp)
    ) {
        // Hero Schematic Banner with Live Device Identity
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(142.dp),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hud_banner_1796917160499),
                        contentDescription = "Holographic diagnostics schematic",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.background.copy(alpha = 0.88f),
                                        MaterialTheme.colorScheme.background.copy(alpha = 0.45f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "SYSTEM DIAGNOSTICS",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            StatusPillChip(
                                label = diagnostics.networkLabel.uppercase(),
                                color = if (diagnostics.isOnline) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.error
                                }
                            )
                        }
                        Column {
                            Text(
                                text = diagnostics.deviceModel,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${diagnostics.androidVersion} • ${diagnostics.cpuCores} CPU CORES • UPTIME ${diagnostics.uptimeMinutes}m",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Real-Time Telemetry Ring Gauges
        item {
            HudGlassCard {
                HudSectionHeader(
                    title = "Real-Time Telemetry",
                    subtitle = "Live hardware sensors refreshed every 3.5s",
                    icon = Icons.Default.DeveloperBoard
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    val battColor = when {
                        diagnostics.batteryPercent <= 20 -> MaterialTheme.colorScheme.error
                        diagnostics.isCharging -> MaterialTheme.colorScheme.tertiary
                        else -> MaterialTheme.colorScheme.primary
                    }
                    TelemetryRingGauge(
                        label = if (diagnostics.isCharging) "Charging" else "Battery",
                        valueText = "${diagnostics.batteryPercent}%",
                        subText = "${diagnostics.batteryTempC}°C • ${diagnostics.batteryVoltageMv}mV",
                        progress = diagnostics.batteryPercent / 100f,
                        color = battColor
                    )

                    val ramPct = if (diagnostics.ramTotalMb > 0) {
                        diagnostics.ramUsedMb.toFloat() / diagnostics.ramTotalMb.toFloat()
                    } else 0f
                    TelemetryRingGauge(
                        label = "Memory",
                        valueText = "${(ramPct * 100).toInt()}%",
                        subText = "${diagnostics.ramUsedMb}/${diagnostics.ramTotalMb}MB",
                        progress = ramPct,
                        color = MaterialTheme.colorScheme.secondary
                    )

                    val storagePct = if (diagnostics.storageTotalGb > 0f) {
                        diagnostics.storageUsedGb / diagnostics.storageTotalGb
                    } else 0f
                    TelemetryRingGauge(
                        label = "Storage",
                        valueText = "${(storagePct * 100).toInt()}%",
                        subText = "${"%.0f".format(diagnostics.storageUsedGb)}/${"%.0f".format(diagnostics.storageTotalGb)}GB",
                        progress = storagePct,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
        }

        // Direct Device Operations & Hardware Controls
        item {
            HudGlassCard(accentColor = MaterialTheme.colorScheme.secondary) {
                HudSectionHeader(
                    title = "Device Control Deck",
                    subtitle = "Instant hardware execution & OS shortcuts",
                    icon = Icons.Default.Settings,
                    accentColor = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.height(14.dp))

                // Rear Torch Toggle Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (diagnostics.flashlightOn) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                            contentDescription = "Flashlight toggle",
                            tint = if (diagnostics.flashlightOn) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column {
                            Text("Rear Flashlight Torch", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (diagnostics.flashlightOn) "Beam Active" else "Standby",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = diagnostics.flashlightOn,
                        onCheckedChange = { onToggleFlashlight() },
                        modifier = Modifier.testTag("flashlight_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onSecondary,
                            checkedTrackColor = MaterialTheme.colorScheme.secondary
                        )
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Media Volume Slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Media Volume", style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(
                        text = "${diagnostics.mediaVolumePercent}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = diagnostics.mediaVolumePercent.toFloat(),
                    onValueChange = { onMediaVolumeChange(it.toInt()) },
                    valueRange = 0f..100f,
                    modifier = Modifier.testTag("media_volume_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary
                    )
                )

                // Ring Volume Slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ring & Alerts Volume", style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(
                        text = "${diagnostics.ringVolumePercent}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                Slider(
                    value = diagnostics.ringVolumePercent.toFloat(),
                    onValueChange = { onRingVolumeChange(it.toInt()) },
                    valueRange = 0f..100f,
                    modifier = Modifier.testTag("ring_volume_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.tertiary,
                        activeTrackColor = MaterialTheme.colorScheme.tertiary
                    )
                )

                // HUD Screen Brightness Slider
                val displayBright = if (appBrightness < 0f) 0.7f else appBrightness
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Brightness6,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("HUD Display Luminance", style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(
                        text = "${(displayBright * 100).toInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Slider(
                    value = displayBright,
                    onValueChange = onBrightnessChange,
                    valueRange = 0.08f..1f,
                    modifier = Modifier.testTag("brightness_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.secondary,
                        activeTrackColor = MaterialTheme.colorScheme.secondary
                    )
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Quick Android OS Settings Panel Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SystemQuickAction("Wi-Fi", Icons.Default.Wifi, Modifier.weight(1f)) {
                        onOpenSettings("wifi")
                    }
                    SystemQuickAction("Bluetooth", Icons.Default.Bluetooth, Modifier.weight(1f)) {
                        onOpenSettings("bluetooth")
                    }
                    SystemQuickAction("Battery", Icons.Default.BatteryChargingFull, Modifier.weight(1f)) {
                        onOpenSettings("battery")
                    }
                    SystemQuickAction("Security", Icons.Default.Security, Modifier.weight(1f)) {
                        onOpenSettings("security")
                    }
                }
            }
        }

        // Third-Party Smart Home Integrations Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                HudSectionHeader(
                    title = "Smart Home Matrix",
                    subtitle = "Custom REST / Home Assistant / Webhook devices",
                    icon = Icons.Default.Home
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = { showAddDeviceDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_smart_device_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add Smart Home Endpoint / API Key")
            }
        }

        if (smartDevices.isEmpty()) {
            item {
                HudGlassCard {
                    Text(
                        text = "No Smart Home Endpoints Linked",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Connect Home Assistant, IFTTT webhooks, Philips Hue Bridge, or local ESP32/Tasmota endpoints with encrypted API tokens. Once added, control them by voice (e.g., \"Turn on Living Room Lights\").",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(smartDevices, key = { it.id }) { device ->
                SmartHomeDeviceCard(
                    device = device,
                    onToggle = { targetOn -> onTriggerSmartDevice(device, targetOn) },
                    onDelete = { onDeleteSmartDevice(device.id) }
                )
            }
        }
    }

    if (showAddDeviceDialog) {
        AddSmartDeviceDialog(
            onDismiss = { showAddDeviceDialog = false },
            onSave = { device ->
                onAddSmartDevice(device)
                showAddDeviceDialog = false
            }
        )
    }
}

@Composable
private fun SystemQuickAction(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.height(54.dp),
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(4.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.height(2.dp))
            Text(label, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun SmartHomeDeviceCard(
    device: SmartHomeDevice,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val accent = if (device.isOn) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
    HudGlassCard(accentColor = accent) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = device.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    StatusPillChip(
                        label = if (device.isOn) "ON" else "OFF",
                        color = accent
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${device.room} • ${device.httpMethod} • ${device.endpointUrl}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                if (device.apiKey.isNotBlank()) {
                    Text(
                        text = "API TOKEN: AES-256 ENCRYPTED (${device.authHeaderName})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Text(
                    text = "Last: ${device.lastStatus}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { onToggle(!device.isOn) },
                    modifier = Modifier.testTag("toggle_smart_device_${device.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.PowerSettingsNew,
                        contentDescription = "Trigger ${device.name}",
                        tint = accent
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_smart_device_${device.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Delete ${device.name}",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun AddSmartDeviceDialog(
    onDismiss: () -> Unit,
    onSave: (SmartHomeDevice) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var room by remember { mutableStateOf("Living Room") }
    var endpointUrl by remember { mutableStateOf("https://") }
    var httpMethod by remember { mutableStateOf("POST") }
    var authHeader by remember { mutableStateOf("Authorization") }
    var apiKey by remember { mutableStateOf("") }
    var payloadOn by remember { mutableStateOf("""{"state":"ON"}""") }
    var payloadOff by remember { mutableStateOf("""{"state":"OFF"}""") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "LINK SMART HOME DEVICE",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Device Name (e.g. Lab Lights)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = room,
                    onValueChange = { room = it },
                    label = { Text("Room / Zone") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = endpointUrl,
                    onValueChange = { endpointUrl = it },
                    label = { Text("Webhook / REST Endpoint URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("POST", "PUT", "GET").forEach { m ->
                        OutlinedButton(
                            onClick = { httpMethod = m },
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(
                                1.dp,
                                if (httpMethod == m) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            )
                        ) {
                            Text(m, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                OutlinedTextField(
                    value = authHeader,
                    onValueChange = { authHeader = it },
                    label = { Text("Auth Header (Authorization / X-API-Key)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("API Key / Bearer Token (Encrypted locally)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (httpMethod != "GET") {
                    OutlinedTextField(
                        value = payloadOn,
                        onValueChange = { payloadOn = it },
                        label = { Text("ON JSON Body") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = payloadOff,
                        onValueChange = { payloadOff = it },
                        label = { Text("OFF JSON Body") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank() && endpointUrl.startsWith("http")) {
                        onSave(
                            SmartHomeDevice(
                                name = name,
                                room = room,
                                deviceType = "Webhook",
                                endpointUrl = endpointUrl,
                                httpMethod = httpMethod,
                                authHeaderName = authHeader,
                                apiKey = apiKey,
                                payloadOn = payloadOn,
                                payloadOff = payloadOff
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("confirm_add_smart_device_button")
            ) {
                Text("Encrypt & Link")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
