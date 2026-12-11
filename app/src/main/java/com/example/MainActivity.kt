package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.DeveloperBoard
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.engine.VoiceEngineState
import com.example.security.BiometricAuthHelper
import com.example.security.configureAppCheck
import com.example.ui.screens.CommsScreen
import com.example.ui.screens.CoreHudScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.SystemsScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.JarvisHudTheme
import com.example.viewmodel.JarvisTab
import com.example.viewmodel.JarvisViewModel

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or ViewModels
        configureAppCheck(this, intent)

        // STEP 2: Full-bleed edge-to-edge dark HUD presentation
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        setContent {
            JarvisHudTheme {
                JarvisRootApp(activity = this)
            }
        }
    }
}

private data class NavTabSpec(
    val tab: JarvisTab,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val NAV_TABS = listOf(
    NavTabSpec(JarvisTab.CORE, Icons.Filled.GraphicEq, Icons.Outlined.GraphicEq),
    NavTabSpec(JarvisTab.SYSTEMS, Icons.Filled.DeveloperBoard, Icons.Outlined.DeveloperBoard),
    NavTabSpec(JarvisTab.COMMS, Icons.Filled.Call, Icons.Outlined.Call),
    NavTabSpec(JarvisTab.STUDIO, Icons.Filled.AutoFixHigh, Icons.Outlined.AutoFixHigh),
    NavTabSpec(JarvisTab.VAULT, Icons.Filled.Lock, Icons.Outlined.Lock)
)

@Composable
private fun JarvisRootApp(
    activity: FragmentActivity,
    viewModel: JarvisViewModel = viewModel()
) {
    val context = LocalContext.current
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()
    val proactiveAlerts by viewModel.proactiveAlerts.collectAsStateWithLifecycle()
    val chatTurns by viewModel.chatTurns.collectAsStateWithLifecycle()
    val isProcessingAi by viewModel.isProcessingAi.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val voiceAmplitude by viewModel.voiceAmplitude.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val availableVoices by viewModel.availableVoices.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val commandLogs by viewModel.commandLogs.collectAsStateWithLifecycle()
    val smartDevices by viewModel.smartDevices.collectAsStateWithLifecycle()
    val liveNotifications by viewModel.liveNotifications.collectAsStateWithLifecycle()
    val screenContext by viewModel.activeScreenContext.collectAsStateWithLifecycle()
    val studioState by viewModel.studioState.collectAsStateWithLifecycle()
    val commsState by viewModel.commsState.collectAsStateWithLifecycle()
    val appBrightness by viewModel.screenBrightness.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val pendingBiometric by viewModel.pendingBiometric.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val biometricStatus = remember(context) { BiometricAuthHelper.checkStatus(context) }

    var pendingVoiceAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val audioPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            pendingVoiceAction?.invoke()
        } else {
            viewModel.cancelPendingBiometric("Microphone permission denied")
        }
        pendingVoiceAction = null
    }

    val contactsPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshCommsEnvironment()
    }

    fun runWithMicPermission(action: () -> Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            action()
        } else {
            pendingVoiceAction = action
            audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Apply live HUD screen luminance adjustment to window
    LaunchedEffect(appBrightness) {
        if (appBrightness > 0f) {
            val lp = activity.window.attributes
            lp.screenBrightness = appBrightness
            activity.window.attributes = lp
        }
    }

    // Show toast/snackbar status notifications
    LaunchedEffect(statusBanner) {
        statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    // Trigger AndroidX BiometricPrompt when a protected command awaits authorization
    LaunchedEffect(pendingBiometric) {
        val req = pendingBiometric ?: return@LaunchedEffect
        BiometricAuthHelper.authenticate(
            activity = activity,
            title = req.title,
            subtitle = req.description,
            onSuccess = { viewModel.confirmPendingBiometric() },
            onError = { err -> viewModel.cancelPendingBiometric(err) }
        )
    }

    // System Back button on secondary tabs returns to Core HUD
    BackHandler(enabled = selectedTab != JarvisTab.CORE) {
        viewModel.selectTab(JarvisTab.CORE)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp
        val density = LocalDensity.current
        val isImeVisible = WindowInsets.ime.getBottom(density) > 0

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail && !isImeVisible) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 8.dp
                    ) {
                        NAV_TABS.forEach { spec ->
                            val selected = selectedTab == spec.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(spec.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) spec.selectedIcon else spec.unselectedIcon,
                                        contentDescription = spec.tab.title
                                    )
                                },
                                label = {
                                    Text(
                                        text = spec.tab.title,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_tab_${spec.tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        NAV_TABS.forEach { spec ->
                            val selected = selectedTab == spec.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(spec.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) spec.selectedIcon else spec.unselectedIcon,
                                        contentDescription = spec.tab.title
                                    )
                                },
                                label = {
                                    Text(
                                        text = spec.tab.title,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag("rail_tab_${spec.tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    when (selectedTab) {
                        JarvisTab.CORE -> CoreHudScreen(
                            voiceState = voiceState,
                            voiceAmplitude = voiceAmplitude,
                            partialTranscript = partialTranscript,
                            isProcessingAi = isProcessingAi,
                            settings = settings,
                            diagnostics = diagnostics,
                            proactiveAlerts = proactiveAlerts,
                            chatTurns = chatTurns,
                            memoryCount = memories.size,
                            onTapVoiceCore = {
                                when (voiceState) {
                                    VoiceEngineState.LISTENING -> viewModel.stopVoiceListening()
                                    VoiceEngineState.SPEAKING -> viewModel.stopSpeaking()
                                    else -> runWithMicPermission { viewModel.startVoiceListening() }
                                }
                            },
                            onToggleWakeWord = { enable ->
                                if (enable) {
                                    runWithMicPermission { viewModel.toggleWakeWordArmed(true) }
                                } else {
                                    viewModel.toggleWakeWordArmed(false)
                                }
                            },
                            onToggleOfflineMode = viewModel::setOfflineOnlyMode,
                            onToggleTts = viewModel::setTtsEnabled,
                            onSubmitCommand = viewModel::submitCommand
                        )

                        JarvisTab.SYSTEMS -> SystemsScreen(
                            diagnostics = diagnostics,
                            appBrightness = appBrightness,
                            smartDevices = smartDevices,
                            onToggleFlashlight = viewModel::toggleFlashlightManual,
                            onMediaVolumeChange = viewModel::setMediaVolume,
                            onRingVolumeChange = viewModel::setRingVolume,
                            onBrightnessChange = viewModel::setAppBrightness,
                            onOpenSettings = viewModel::openAndroidSettings,
                            onAddSmartDevice = viewModel::addOrUpdateSmartDevice,
                            onTriggerSmartDevice = { dev, targetOn ->
                                viewModel.triggerSmartDevice(dev, targetOn)
                            },
                            onDeleteSmartDevice = viewModel::deleteSmartDevice
                        )

                        JarvisTab.COMMS -> CommsScreen(
                            commsState = commsState,
                            notifications = liveNotifications,
                            screenContext = screenContext,
                            autoReadEnabled = settings.autoReadNotifications,
                            speakingStyle = settings.speakingStylePreset,
                            onToggleAutoRead = viewModel::setAutoReadNotifications,
                            onOpenNotificationAccess = { viewModel.openAndroidSettings("notifications") },
                            onRefreshEnvironment = viewModel::refreshCommsEnvironment,
                            onReadNotificationAloud = viewModel::readNotificationAloud,
                            onDraftAutoReply = { item -> viewModel.draftAutoReply(item) },
                            onUpdateDraftText = viewModel::updateDraftedReplyText,
                            onSendDraftedReply = viewModel::sendDraftedReply,
                            onUpdateCallScreenInputs = viewModel::updateCallScreenInputs,
                            onGenerateCallScreening = viewModel::generateCallScreening,
                            onRequestContactsPermission = {
                                contactsPermLauncher.launch(Manifest.permission.READ_CONTACTS)
                            },
                            onDialContact = viewModel::dialContact,
                            onSmsContact = viewModel::openSms
                        )

                        JarvisTab.STUDIO -> StudioScreen(
                            studioState = studioState,
                            onPhotoPicked = viewModel::onPhotoPicked,
                            onUpdatePhotoAdjustments = viewModel::updatePhotoAdjustments,
                            onUpdatePhotoPrompt = viewModel::updatePhotoCommandPrompt,
                            onRunAiPhotoEdit = viewModel::runAiPhotoEdit,
                            onExportPhoto = viewModel::exportEditedPhoto,
                            onVideoPicked = viewModel::onVideoPicked,
                            onUpdateVideoTrim = viewModel::updateVideoTrimRange,
                            onUpdateVideoPrompt = viewModel::updateVideoCommandPrompt,
                            onRunAiVideoPlan = viewModel::runAiVideoPlan,
                            onExportTrimmedVideo = viewModel::exportTrimmedVideo
                        )

                        JarvisTab.VAULT -> VaultScreen(
                            settings = settings,
                            memories = memories,
                            commandLogs = commandLogs,
                            availableVoices = availableVoices,
                            biometricStatus = biometricStatus,
                            onAddMemory = viewModel::addManualMemory,
                            onDeleteMemory = viewModel::deleteMemory,
                            onDeleteLog = viewModel::deleteCommandLog,
                            onClearAllLogs = viewModel::clearAllEncryptedLogs,
                            onUpdateWakeWord = viewModel::updateWakeWord,
                            onToggleBiometricGuard = viewModel::setBiometricGuard,
                            onToggleOfflineOnly = viewModel::setOfflineOnlyMode,
                            onToggleProactiveAlerts = viewModel::setProactiveAlerts,
                            onUpdateBatteryThreshold = viewModel::setLowBatteryThreshold,
                            onSelectSpeakingStyle = viewModel::setSpeakingStylePreset,
                            onUpdateUserStyleSample = viewModel::setUserStyleSample,
                            onUpdateTtsPitch = viewModel::setTtsPitch,
                            onUpdateTtsRate = viewModel::setTtsRate,
                            onSelectTtsVoice = viewModel::setTtsVoiceName
                        )
                    }
                }
            }
        }
    }
}
