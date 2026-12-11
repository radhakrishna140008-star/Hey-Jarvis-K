package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.engine.PhotoFilterPreset
import com.example.ui.components.HudGlassCard
import com.example.ui.components.HudSectionHeader
import com.example.ui.components.StatusPillChip
import com.example.viewmodel.MediaAiState
import com.example.viewmodel.StudioUiState

@Composable
fun StudioScreen(
    studioState: StudioUiState,
    onPhotoPicked: (Uri) -> Unit,
    onUpdatePhotoAdjustments: (PhotoFilterPreset, Float, Float, Float) -> Unit,
    onUpdatePhotoPrompt: (String) -> Unit,
    onRunAiPhotoEdit: () -> Unit,
    onExportPhoto: () -> Unit,
    onVideoPicked: (Uri) -> Unit,
    onUpdateVideoTrim: (Long, Long) -> Unit,
    onUpdateVideoPrompt: (String) -> Unit,
    onRunAiVideoPlan: () -> Unit,
    onExportTrimmedVideo: () -> Unit
) {
    var modeIndex by remember { mutableIntStateOf(0) } // 0 = Photo Studio, 1 = Video Studio

    // Zero-permission Android Photo Picker (Play Policy compliant)
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(onPhotoPicked) }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(onVideoPicked) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 760.dp)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 14.dp, bottom = 24.dp)
    ) {
        item {
            HudSectionHeader(
                title = "Command Media Studio",
                subtitle = "AI photo edits, HUD color grading & lossless MP4 video trim",
                icon = Icons.Default.AutoFixHigh
            )
            Spacer(modifier = Modifier.height(10.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = modeIndex == 0,
                    onClick = { modeIndex = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("studio_photo_mode_tab")
                ) {
                    Text("Photo Editor")
                }
                SegmentedButton(
                    selected = modeIndex == 1,
                    onClick = { modeIndex = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("studio_video_mode_tab")
                ) {
                    Text("Video Editor")
                }
            }
        }

        if (studioState.exportMessage.isNotBlank()) {
            item {
                StatusPillChip(
                    label = studioState.exportMessage,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }

        if (modeIndex == 0) {
            // --- PHOTO COMMAND EDITOR ---
            item {
                HudGlassCard {
                    Button(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pick_photo_button")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (studioState.editedPhoto == null) "Select Photo from Gallery" else "Change Photo")
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    val displayBitmap = studioState.editedPhoto
                    if (displayBitmap != null) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(250.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Image(
                                    bitmap = displayBitmap.asImageBitmap(),
                                    contentDescription = "Edited photo preview",
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(14.dp)),
                                    contentScale = ContentScale.Fit
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // AI Photo Edit Command Input
                        OutlinedTextField(
                            value = studioState.photoCommandPrompt,
                            onValueChange = onUpdatePhotoPrompt,
                            label = { Text("Voice / Text Edit Command (e.g. Cyberpunk neon lighting)") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("photo_ai_command_input")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = onRunAiPhotoEdit,
                            enabled = studioState.photoAiState !is MediaAiState.Loading &&
                                studioState.photoCommandPrompt.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("run_ai_photo_edit_button")
                        ) {
                            if (studioState.photoAiState is MediaAiState.Loading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Synthesizing AI Edit (30-60s)…")
                            } else {
                                Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Apply Gemini AI Photo Edit")
                            }
                        }

                        when (val st = studioState.photoAiState) {
                            is MediaAiState.Success -> {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(st.message, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
                            }
                            is MediaAiState.Error -> {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(st.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                            }
                            else -> {}
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Instant On-Device Filter Presets
                        Text(
                            text = "INSTANT ON-DEVICE FILTERS",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(PhotoFilterPreset.entries) { preset ->
                                FilterChip(
                                    selected = studioState.activeFilter == preset,
                                    onClick = {
                                        onUpdatePhotoAdjustments(
                                            preset,
                                            studioState.brightness,
                                            studioState.contrast,
                                            studioState.rotation
                                        )
                                    },
                                    label = { Text(preset.label, style = MaterialTheme.typography.labelMedium) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Brightness", style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = studioState.brightness,
                            onValueChange = {
                                onUpdatePhotoAdjustments(studioState.activeFilter, it, studioState.contrast, studioState.rotation)
                            },
                            valueRange = -0.6f..0.6f
                        )
                        Text("Contrast", style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = studioState.contrast,
                            onValueChange = {
                                onUpdatePhotoAdjustments(studioState.activeFilter, studioState.brightness, it, studioState.rotation)
                            },
                            valueRange = 0.5f..1.8f
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    onUpdatePhotoAdjustments(
                                        studioState.activeFilter,
                                        studioState.brightness,
                                        studioState.contrast,
                                        (studioState.rotation + 90f) % 360f
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.RotateRight, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Rotate 90°")
                            }
                            FilledTonalButton(
                                onClick = onExportPhoto,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("export_photo_button")
                            ) {
                                Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save Photo")
                            }
                        }
                    } else {
                        Text(
                            text = "Select any photo using the secure Android Photo Picker. Apply instant on-device color grades, rotate, or command Jarvis to edit your photo with Gemini AI.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            // --- VIDEO COMMAND EDITOR ---
            item {
                HudGlassCard(accentColor = MaterialTheme.colorScheme.secondary) {
                    Button(
                        onClick = {
                            videoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pick_video_button")
                    ) {
                        Icon(Icons.Default.Movie, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (studioState.selectedVideo == null) "Select Video to Edit" else "Change Video")
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    val video = studioState.selectedVideo
                    if (video != null) {
                        video.thumbnail?.let { thumb ->
                            Image(
                                bitmap = thumb.asImageBitmap(),
                                contentDescription = "Selected video frame preview",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp)
                                    .clip(RoundedCornerShape(14.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            StatusPillChip(
                                label = "${video.width}x${video.height}",
                                color = MaterialTheme.colorScheme.primary
                            )
                            StatusPillChip(
                                label = "TOTAL ${"%.1f".format(video.durationMs / 1000f)}s",
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        val durationF = video.durationMs.coerceAtLeast(1000L).toFloat()
                        val startF = studioState.trimStartMs.toFloat().coerceIn(0f, durationF)
                        val endF = studioState.trimEndMs.toFloat().coerceIn(startF, durationF)

                        Text(
                            text = "LOSSLESS TRIM RANGE: ${"%.1f".format(startF / 1000f)}s → ${"%.1f".format(endF / 1000f)}s",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        RangeSlider(
                            value = startF..endF,
                            onValueChange = { range ->
                                onUpdateVideoTrim(range.start.toLong(), range.endInclusive.toLong())
                            },
                            valueRange = 0f..durationF
                        )

                        Button(
                            onClick = onExportTrimmedVideo,
                            enabled = studioState.videoAiState !is MediaAiState.Loading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("export_trimmed_video_button")
                        ) {
                            Icon(Icons.Default.ContentCut, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Trim & Export MP4 to Gallery")
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        OutlinedTextField(
                            value = studioState.videoCommandPrompt,
                            onValueChange = onUpdateVideoPrompt,
                            label = { Text("AI Video Direction (e.g. Best 10s Reel hook & cut plan)") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("video_ai_command_input")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FilledTonalButton(
                            onClick = onRunAiVideoPlan,
                            enabled = studioState.videoAiState !is MediaAiState.Loading &&
                                studioState.videoCommandPrompt.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("run_ai_video_plan_button")
                        ) {
                            if (studioState.videoAiState is MediaAiState.Loading) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text("Generate AI Edit Blueprint")
                        }

                        if (studioState.videoEditPlan.isNotBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                            ) {
                                Text(
                                    text = studioState.videoEditPlan,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        if (studioState.videoAiState is MediaAiState.Error) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = studioState.videoAiState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    } else {
                        Text(
                            text = "Select any MP4 video via the Android Photo Picker to inspect frame resolution, perform lossless on-device MediaMuxer trimming, or get AI pacing & cut plans.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
