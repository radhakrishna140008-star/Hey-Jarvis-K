package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.JarvisAiRepository
import com.example.ai.JarvisCommandResponse
import com.example.data.CommandLogItem
import com.example.data.JarvisPreferencesRepository
import com.example.data.JarvisSettings
import com.example.data.JarvisVaultRepository
import com.example.data.SmartHomeDevice
import com.example.data.SmartMemoryItem
import com.example.data.local.JarvisDatabase
import com.example.engine.ContactEntry
import com.example.engine.DeviceControlManager
import com.example.engine.DeviceDiagnostics
import com.example.engine.MediaStudioEngine
import com.example.engine.PhotoFilterPreset
import com.example.engine.ProactiveAlert
import com.example.engine.SmartHomeController
import com.example.engine.VideoInspection
import com.example.engine.VoiceEngine
import com.example.engine.VoiceEngineState
import com.example.engine.VoiceOption
import com.example.service.LiveNotificationBus
import com.example.service.LiveNotificationItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val VM_TAG = "JarvisViewModel"

enum class JarvisTab(val title: String) {
    CORE("Core"),
    SYSTEMS("Systems"),
    COMMS("Comms"),
    STUDIO("Studio"),
    VAULT("Vault")
}

data class ChatTurn(
    val id: Long = System.nanoTime(),
    val isUser: Boolean,
    val text: String,
    val actionBadge: String = "",
    val isOffline: Boolean = false,
    val isError: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

data class PendingBiometricRequest(
    val title: String,
    val description: String,
    val onAuthorized: () -> Unit
)

sealed interface MediaAiState {
    data object Idle : MediaAiState
    data object Loading : MediaAiState
    data class Success(val message: String) : MediaAiState
    data class Error(val message: String) : MediaAiState
}

data class StudioUiState(
    val selectedPhotoUri: Uri? = null,
    val originalPhoto: Bitmap? = null,
    val editedPhoto: Bitmap? = null,
    val activeFilter: PhotoFilterPreset = PhotoFilterPreset.ORIGINAL,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val rotation: Float = 0f,
    val photoCommandPrompt: String = "",
    val photoAiState: MediaAiState = MediaAiState.Idle,
    val selectedVideo: VideoInspection? = null,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,
    val videoCommandPrompt: String = "",
    val videoEditPlan: String = "",
    val videoAiState: MediaAiState = MediaAiState.Idle,
    val exportMessage: String = ""
)

data class CommsUiState(
    val contacts: List<ContactEntry> = emptyList(),
    val hasContactsPermission: Boolean = false,
    val notificationAccessEnabled: Boolean = false,
    val activeDraftTarget: LiveNotificationItem? = null,
    val draftedReply: String = "",
    val isDraftingReply: Boolean = false,
    val callScreenCaller: String = "",
    val callScreenContext: String = "",
    val callScreenResult: String = "",
    val isGeneratingCallScreen: Boolean = false,
    val commsError: String? = null
)

class JarvisViewModel(application: Application) : AndroidViewModel(application) {

    private val db = JarvisDatabase.getInstance(application)
    private val vaultRepo = JarvisVaultRepository(
        db.commandLogDao(),
        db.memoryDao(),
        db.smartDeviceDao()
    )
    private val prefsRepo = JarvisPreferencesRepository(application)
    private val aiRepo = JarvisAiRepository()
    private val deviceControl = DeviceControlManager(application)
    private val smartHomeController = SmartHomeController()
    private val mediaStudio = MediaStudioEngine(application)
    val voiceEngine = VoiceEngine(application)

    private val _selectedTab = MutableStateFlow(JarvisTab.CORE)
    val selectedTab: StateFlow<JarvisTab> = _selectedTab.asStateFlow()

    val settings: StateFlow<JarvisSettings> = prefsRepo.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = JarvisSettings()
    )

    val commandLogs: StateFlow<List<CommandLogItem>> = vaultRepo.commandLogs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val memories: StateFlow<List<SmartMemoryItem>> = vaultRepo.memories.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val smartDevices: StateFlow<List<SmartHomeDevice>> = vaultRepo.smartDevices.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val voiceState: StateFlow<VoiceEngineState> = voiceEngine.state
    val voiceAmplitude: StateFlow<Float> = voiceEngine.amplitude
    val partialTranscript: StateFlow<String> = voiceEngine.partialTranscript
    val availableVoices: StateFlow<List<VoiceOption>> = voiceEngine.availableVoices

    val liveNotifications: StateFlow<List<LiveNotificationItem>> = LiveNotificationBus.notifications
    val activeScreenContext: StateFlow<String> = LiveNotificationBus.activeScreenContext

    private val _diagnostics = MutableStateFlow(deviceControl.readDiagnostics())
    val diagnostics: StateFlow<DeviceDiagnostics> = _diagnostics.asStateFlow()

    val proactiveAlerts: StateFlow<List<ProactiveAlert>> = combine(
        _diagnostics,
        settings,
        liveNotifications
    ) { diag, cfg, notifs ->
        if (!cfg.proactiveAlertsEnabled) emptyList()
        else deviceControl.evaluateProactiveAlerts(
            diag = diag,
            lowBatteryThreshold = cfg.lowBatteryThreshold,
            unreadNotifCount = notifs.count { !it.isRead }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _chatTurns = MutableStateFlow(
        listOf(
            ChatTurn(
                isUser = false,
                text = "Jarvis Core online. Holographic telemetry linked, local AES-256 vault active. Speak or type any command — English, Hindi, or Hinglish.",
                actionBadge = "SYSTEMS NOMINAL"
            )
        )
    )
    val chatTurns: StateFlow<List<ChatTurn>> = _chatTurns.asStateFlow()

    private val _isProcessingAi = MutableStateFlow(false)
    val isProcessingAi: StateFlow<Boolean> = _isProcessingAi.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _pendingBiometric = MutableStateFlow<PendingBiometricRequest?>(null)
    val pendingBiometric: StateFlow<PendingBiometricRequest?> = _pendingBiometric.asStateFlow()

    private val _screenBrightness = MutableStateFlow(-1f) // -1f = system default
    val screenBrightness: StateFlow<Float> = _screenBrightness.asStateFlow()

    private val _studioState = MutableStateFlow(StudioUiState())
    val studioState: StateFlow<StudioUiState> = _studioState.asStateFlow()

    private val _commsState = MutableStateFlow(
        CommsUiState(
            hasContactsPermission = deviceControl.hasContactsPermission(),
            notificationAccessEnabled = deviceControl.isNotificationListenerEnabled()
        )
    )
    val commsState: StateFlow<CommsUiState> = _commsState.asStateFlow()

    private var lastAnnouncedAlertId: String? = null
    private var lastAutoReadNotifKey: String? = null

    init {
        voiceEngine.configureCallbacks(
            onCommand = { spoken -> submitCommand(spoken) },
            onWake = {
                _statusBanner.value = "Wake word detected — listening for command"
                if (settings.value.ttsEnabled) {
                    voiceEngine.speak("Yes, listening.")
                }
            },
            onError = { err -> _statusBanner.value = err }
        )

        observeSettingsSync()
        startDiagnosticsLoop()
        observeAutoReadNotifications()
        refreshCommsEnvironment()
    }

    private fun observeSettingsSync() {
        viewModelScope.launch {
            settings.collect { cfg ->
                voiceEngine.updateRecognitionPrefs(cfg.wakeWord, cfg.offlineOnlyMode)
                voiceEngine.applyTtsConfig(cfg.ttsPitch, cfg.ttsRate, cfg.ttsVoiceName)
            }
        }
    }

    private fun startDiagnosticsLoop() {
        viewModelScope.launch {
            while (isActive) {
                val snap = deviceControl.readDiagnostics()
                _diagnostics.value = snap
                val cfg = settings.value
                if (cfg.proactiveAlertsEnabled && !snap.isCharging && snap.batteryPercent <= cfg.lowBatteryThreshold) {
                    val alertId = "low_batt_${snap.batteryPercent}"
                    if (lastAnnouncedAlertId != alertId && snap.batteryPercent % 5 == 0) {
                        lastAnnouncedAlertId = alertId
                        val alertText = "Proactive alert: battery is down to ${snap.batteryPercent} percent."
                        _statusBanner.value = alertText
                        if (cfg.ttsEnabled) voiceEngine.speak(alertText)
                    }
                }
                delay(3_500L)
            }
        }
    }

    private fun observeAutoReadNotifications() {
        viewModelScope.launch {
            liveNotifications.collect { list ->
                val newest = list.firstOrNull { !it.isRead } ?: return@collect
                if (settings.value.autoReadNotifications && newest.key != lastAutoReadNotifKey) {
                    lastAutoReadNotifKey = newest.key
                    if (settings.value.ttsEnabled) {
                        voiceEngine.speak("New message from ${newest.sender} on ${newest.appLabel}: ${newest.message}")
                    }
                }
            }
        }
    }

    fun selectTab(tab: JarvisTab) {
        _selectedTab.value = tab
        if (tab == JarvisTab.COMMS) {
            refreshCommsEnvironment()
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun toggleWakeWordArmed(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setWakeWordArmed(enabled)
            voiceEngine.setWakeWordMonitoring(enabled)
            _statusBanner.value = if (enabled) {
                "Wake word \"${settings.value.wakeWord}\" armed"
            } else {
                "Wake word standby disabled"
            }
        }
    }

    fun startVoiceListening() {
        voiceEngine.startDirectCommandCapture()
    }

    fun stopVoiceListening() {
        voiceEngine.stopCapture()
    }

    fun stopSpeaking() {
        voiceEngine.stopSpeaking()
    }

    fun submitCommand(rawInput: String) {
        val command = rawInput.trim()
        if (command.isBlank() || _isProcessingAi.value) return

        _chatTurns.update { it + ChatTurn(isUser = true, text = command) }
        _isProcessingAi.value = true

        viewModelScope.launch {
            val cfg = settings.value
            val currentDiag = deviceControl.readDiagnostics()
            _diagnostics.value = currentDiag
            val useOffline = cfg.offlineOnlyMode || !currentDiag.isOnline

            try {
                val result: JarvisCommandResponse = if (useOffline) {
                    aiRepo.parseOfflineCommand(
                        userInput = command,
                        diagnostics = currentDiag,
                        memories = memories.value,
                        smartDevices = smartDevices.value
                    )
                } else {
                    val historyPairs = _chatTurns.value.takeLast(8).map {
                        (if (it.isUser) "User" else "Jarvis") to it.text
                    }
                    aiRepo.processCommand(
                        userInput = command,
                        recentHistory = historyPairs,
                        diagnostics = currentDiag,
                        memories = memories.value,
                        smartDevices = smartDevices.value,
                        notifications = liveNotifications.value,
                        speakingStylePreset = cfg.speakingStylePreset,
                        userStyleSample = cfg.userStyleSample
                    )
                }

                // Auto-save extracted smart memory if present
                var memoryBadge = ""
                if (result.newMemoryContent.isNotBlank()) {
                    val topic = result.newMemoryTopic.ifBlank { result.newMemoryContent.take(32) }
                    vaultRepo.saveMemory(
                        topic = topic,
                        content = result.newMemoryContent,
                        category = result.newMemoryCategory.ifBlank { "Personal" }
                    )
                    memoryBadge = " • MEMORY SAVED"
                }

                val executeAction: (Boolean) -> Unit = { bioVerified ->
                    val actionResult = dispatchSystemAction(result)
                    val combinedBadge = buildString {
                        if (actionResult.isNotBlank()) append(actionResult)
                        else if (result.actionType != "NONE") append(result.actionType)
                        if (memoryBadge.isNotBlank()) append(memoryBadge)
                        if (bioVerified) append(" • BIOMETRIC VERIFIED")
                    }
                    _chatTurns.update {
                        it + ChatTurn(
                            isUser = false,
                            text = result.reply,
                            actionBadge = combinedBadge,
                            isOffline = useOffline
                        )
                    }
                    if (cfg.ttsEnabled) {
                        voiceEngine.speak(result.reply)
                    }
                    viewModelScope.launch {
                        vaultRepo.logCommand(
                            command = command,
                            response = result.reply,
                            actionSummary = combinedBadge.ifBlank { "CONVERSATION" },
                            isOffline = useOffline,
                            biometricVerified = bioVerified
                        )
                    }
                }

                val needsBiometricGate = cfg.biometricGuardEnabled &&
                    result.requiresBiometric &&
                    result.actionType != "NONE" &&
                    result.actionType != "DIAGNOSTICS_REPORT"

                if (needsBiometricGate) {
                    _pendingBiometric.value = PendingBiometricRequest(
                        title = "Authorize ${result.actionType.replace('_', ' ')}",
                        description = "Command: $command",
                        onAuthorized = { executeAction(true) }
                    )
                } else {
                    executeAction(false)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(VM_TAG, "AI command timed out", e)
                val msg = "Response timed out. Check connection or switch to Offline Secure Mode."
                _chatTurns.update { it + ChatTurn(isUser = false, text = msg, isError = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "AI command failed", e)
                val msg = e.localizedMessage ?: "Command processing failed."
                _chatTurns.update { it + ChatTurn(isUser = false, text = "Error: $msg", isError = true) }
            } finally {
                _isProcessingAi.value = false
            }
        }
    }

    private fun dispatchSystemAction(cmd: JarvisCommandResponse): String {
        return when (cmd.actionType) {
            "TOGGLE_FLASHLIGHT" -> {
                val enable = cmd.actionValue.lowercase() !in listOf("off", "false", "0")
                val res = deviceControl.setFlashlight(enable)
                _diagnostics.value = deviceControl.readDiagnostics()
                if (res.isSuccess) "TORCH ${if (enable) "ON" else "OFF"}"
                else "TORCH UNAVAILABLE"
            }
            "SET_VOLUME" -> {
                val pct = cmd.actionValue.toIntOrNull() ?: 60
                deviceControl.setMediaVolumePercent(pct)
                _diagnostics.value = deviceControl.readDiagnostics()
                "VOLUME $pct%"
            }
            "OPEN_SETTINGS" -> {
                deviceControl.openSystemSettings(cmd.actionTarget)
                "OPENED ${cmd.actionTarget.uppercase().ifBlank { "SETTINGS" }}"
            }
            "DIAL_CONTACT" -> {
                val ok = deviceControl.launchDialer(cmd.actionTarget)
                if (ok) "DIALING ${cmd.actionTarget}" else "CONTACT NOT FOUND — OPEN COMMS"
            }
            "DRAFT_SMS" -> {
                val ok = deviceControl.launchSmsComposer(cmd.actionTarget, cmd.actionValue)
                if (ok) "SMS COMPOSER OPENED" else "SMS LAUNCH FAILED"
            }
            "TRIGGER_SMART_DEVICE" -> {
                val device = smartDevices.value.firstOrNull {
                    it.name.equals(cmd.actionTarget, ignoreCase = true) ||
                        it.name.lowercase().contains(cmd.actionTarget.lowercase())
                }
                if (device != null) {
                    val enable = cmd.actionValue.lowercase() !in listOf("off", "false", "0")
                    triggerSmartDevice(device, enable, bypassBiometric = true)
                    "SMART HOME: ${device.name.uppercase()}"
                } else {
                    "DEVICE NOT CONFIGURED"
                }
            }
            "DIAGNOSTICS_REPORT" -> {
                _diagnostics.value = deviceControl.readDiagnostics()
                "TELEMETRY REFRESHED"
            }
            "READ_NOTIFICATIONS" -> {
                val unread = liveNotifications.value.take(3)
                if (unread.isNotEmpty() && settings.value.ttsEnabled) {
                    val summary = unread.joinToString(". ") { "${it.sender} on ${it.appLabel} says ${it.message}" }
                    voiceEngine.speak(summary)
                }
                LiveNotificationBus.markAllRead()
                "NOTIFICATIONS READ (${unread.size})"
            }
            "OPEN_STUDIO_PHOTO_EDIT" -> {
                _studioState.update { it.copy(photoCommandPrompt = cmd.actionTarget.ifBlank { cmd.actionValue }) }
                _selectedTab.value = JarvisTab.STUDIO
                "STUDIO PHOTO EDITOR READY"
            }
            "SCREEN_CALL" -> {
                _commsState.update {
                    it.copy(
                        callScreenCaller = cmd.actionTarget.ifBlank { "Unknown Caller" },
                        callScreenResult = cmd.actionValue
                    )
                }
                _selectedTab.value = JarvisTab.COMMS
                "CALL SCREENING ACTIVE"
            }
            else -> ""
        }
    }

    fun confirmPendingBiometric() {
        val pending = _pendingBiometric.value
        _pendingBiometric.value = null
        pending?.onAuthorized?.invoke()
    }

    fun cancelPendingBiometric(reason: String) {
        _pendingBiometric.value = null
        _statusBanner.value = "Biometric gate cancelled: $reason"
    }

    fun requestProtectedAction(title: String, description: String, action: () -> Unit) {
        if (settings.value.biometricGuardEnabled) {
            _pendingBiometric.value = PendingBiometricRequest(title, description, action)
        } else {
            action()
        }
    }

    // --- Direct Device Hardware Controls ---

    fun toggleFlashlightManual() {
        val target = !_diagnostics.value.flashlightOn
        val res = deviceControl.setFlashlight(target)
        _diagnostics.value = deviceControl.readDiagnostics()
        if (res.isFailure) {
            _statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "Flashlight unavailable"
        }
    }

    fun setMediaVolume(percent: Int) {
        deviceControl.setMediaVolumePercent(percent)
        _diagnostics.value = deviceControl.readDiagnostics()
    }

    fun setRingVolume(percent: Int) {
        deviceControl.setRingVolumePercent(percent)
        _diagnostics.value = deviceControl.readDiagnostics()
    }

    fun setAppBrightness(value: Float) {
        _screenBrightness.value = value.coerceIn(0.05f, 1.0f)
    }

    fun openAndroidSettings(section: String) {
        deviceControl.openSystemSettings(section)
    }

    // --- Smart Home Integrations ---

    fun addOrUpdateSmartDevice(device: SmartHomeDevice) {
        viewModelScope.launch {
            vaultRepo.saveSmartDevice(device)
            _statusBanner.value = "Smart device '${device.name}' saved in encrypted vault"
        }
    }

    fun deleteSmartDevice(id: Long) {
        viewModelScope.launch {
            vaultRepo.deleteSmartDevice(id)
        }
    }

    fun triggerSmartDevice(device: SmartHomeDevice, targetOn: Boolean, bypassBiometric: Boolean = false) {
        val runTrigger = {
            viewModelScope.launch {
                val execResult = smartHomeController.triggerDevice(device, targetOn)
                val updated = device.copy(
                    isOn = if (execResult.success) targetOn else device.isOn,
                    lastStatus = execResult.message,
                    lastTriggeredAt = System.currentTimeMillis()
                )
                vaultRepo.saveSmartDevice(updated)
                _statusBanner.value = "${device.name}: ${execResult.message}"
                vaultRepo.logCommand(
                    command = "Smart Home Trigger: ${device.name} -> ${if (targetOn) "ON" else "OFF"}",
                    response = execResult.message,
                    actionSummary = "SMART_HOME_${if (execResult.success) "OK" else "ERR"}",
                    isOffline = false,
                    biometricVerified = !bypassBiometric && settings.value.biometricGuardEnabled
                )
            }
        }

        if (!bypassBiometric && settings.value.biometricGuardEnabled) {
            _pendingBiometric.value = PendingBiometricRequest(
                title = "Authorize Smart Home",
                description = "Switch ${device.name} ${if (targetOn) "ON" else "OFF"}",
                onAuthorized = { runTrigger() }
            )
        } else {
            runTrigger()
        }
    }

    // --- Comms, Contacts, Notification Reader & Smart Call Screening ---

    fun refreshCommsEnvironment() {
        val hasPerm = deviceControl.hasContactsPermission()
        val notifEnabled = deviceControl.isNotificationListenerEnabled()
        val loadedContacts = if (hasPerm) deviceControl.loadContacts() else emptyList()
        _commsState.update {
            it.copy(
                hasContactsPermission = hasPerm,
                notificationAccessEnabled = notifEnabled,
                contacts = loadedContacts
            )
        }
    }

    fun dialContact(phoneOrName: String) {
        requestProtectedAction("Authorize Call", "Dial $phoneOrName") {
            val ok = deviceControl.launchDialer(phoneOrName)
            if (!ok) _statusBanner.value = "Could not resolve phone number for $phoneOrName"
        }
    }

    fun openSms(phoneOrName: String, body: String) {
        deviceControl.launchSmsComposer(phoneOrName, body)
    }

    fun readNotificationAloud(item: LiveNotificationItem) {
        voiceEngine.speak("From ${item.sender} on ${item.appLabel}: ${item.message}")
    }

    fun draftAutoReply(item: LiveNotificationItem, customHint: String = "") {
        _commsState.update {
            it.copy(activeDraftTarget = item, isDraftingReply = true, commsError = null)
        }
        viewModelScope.launch {
            try {
                val cfg = settings.value
                val reply = aiRepo.draftReplyInUserStyle(
                    sender = item.sender,
                    incomingMessage = item.message,
                    speakingStylePreset = cfg.speakingStylePreset,
                    userStyleSample = cfg.userStyleSample,
                    userHint = customHint
                )
                _commsState.update { it.copy(draftedReply = reply, isDraftingReply = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Draft reply failed", e)
                _commsState.update {
                    it.copy(
                        isDraftingReply = false,
                        commsError = e.localizedMessage ?: "Failed to draft AI reply."
                    )
                }
            }
        }
    }

    fun updateDraftedReplyText(text: String) {
        _commsState.update { it.copy(draftedReply = text) }
    }

    fun sendDraftedReply() {
        val state = _commsState.value
        val target = state.activeDraftTarget ?: return
        val replyText = state.draftedReply.trim()
        if (replyText.isBlank()) return

        if (target.canDirectReply) {
            val sent = LiveNotificationBus.sendDirectReply(getApplication(), target, replyText)
            _statusBanner.value = if (sent) "Direct reply sent to ${target.sender}" else "Direct reply failed — opening SMS fallback"
            if (!sent) deviceControl.launchSmsComposer(target.sender, replyText)
        } else {
            deviceControl.launchSmsComposer(target.sender, replyText)
        }
        _commsState.update { it.copy(activeDraftTarget = null, draftedReply = "") }
    }

    fun updateCallScreenInputs(caller: String, context: String) {
        _commsState.update { it.copy(callScreenCaller = caller, callScreenContext = context) }
    }

    fun generateCallScreening() {
        val caller = _commsState.value.callScreenCaller.trim().ifBlank { "Unknown Caller" }
        val ctx = _commsState.value.callScreenContext.trim().ifBlank { "Unrecognized number calling" }
        _commsState.update { it.copy(isGeneratingCallScreen = true, commsError = null) }
        viewModelScope.launch {
            try {
                val script = aiRepo.generateCallScreeningScript(
                    callerLabel = caller,
                    reasonOrContext = ctx,
                    speakingStylePreset = settings.value.speakingStylePreset
                )
                _commsState.update { it.copy(callScreenResult = script, isGeneratingCallScreen = false) }
                if (settings.value.ttsEnabled) {
                    voiceEngine.speak(script.lines().firstOrNull().orEmpty())
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Call screening generation failed", e)
                _commsState.update {
                    it.copy(
                        isGeneratingCallScreen = false,
                        commsError = e.localizedMessage ?: "Failed to generate call screening script."
                    )
                }
            }
        }
    }

    // --- Photo & Video Command Studio ---

    fun onPhotoPicked(uri: Uri) {
        viewModelScope.launch {
            val bmp = mediaStudio.decodeScaledBitmap(uri)
            if (bmp != null) {
                _studioState.update {
                    it.copy(
                        selectedPhotoUri = uri,
                        originalPhoto = bmp,
                        editedPhoto = bmp,
                        activeFilter = PhotoFilterPreset.ORIGINAL,
                        brightness = 0f,
                        contrast = 1f,
                        rotation = 0f,
                        photoAiState = MediaAiState.Idle,
                        exportMessage = ""
                    )
                }
            } else {
                _studioState.update { it.copy(photoAiState = MediaAiState.Error("Could not load selected photo.")) }
            }
        }
    }

    fun updatePhotoAdjustments(
        preset: PhotoFilterPreset = _studioState.value.activeFilter,
        brightness: Float = _studioState.value.brightness,
        contrast: Float = _studioState.value.contrast,
        rotation: Float = _studioState.value.rotation
    ) {
        val src = _studioState.value.originalPhoto ?: return
        _studioState.update {
            it.copy(activeFilter = preset, brightness = brightness, contrast = contrast, rotation = rotation)
        }
        viewModelScope.launch {
            val processed = mediaStudio.applyLocalPhotoAdjustments(src, preset, brightness, contrast, rotation)
            _studioState.update { it.copy(editedPhoto = processed) }
        }
    }

    fun updatePhotoCommandPrompt(prompt: String) {
        _studioState.update { it.copy(photoCommandPrompt = prompt) }
    }

    fun runAiPhotoEdit() {
        val currentBmp = _studioState.value.editedPhoto ?: _studioState.value.originalPhoto ?: return
        val prompt = _studioState.value.photoCommandPrompt.trim()
        if (prompt.isBlank()) return

        _studioState.update { it.copy(photoAiState = MediaAiState.Loading, exportMessage = "") }
        viewModelScope.launch {
            try {
                val resultBmp = aiRepo.editPhotoWithAi(currentBmp, prompt)
                _studioState.update {
                    it.copy(
                        editedPhoto = resultBmp,
                        photoAiState = MediaAiState.Success("AI edit applied: \"$prompt\"")
                    )
                }
                vaultRepo.logCommand(
                    command = "Studio Photo Edit: $prompt",
                    response = "AI generative edit completed",
                    actionSummary = "STUDIO_PHOTO_AI",
                    isOffline = false,
                    biometricVerified = false
                )
            } catch (e: TimeoutCancellationException) {
                _studioState.update {
                    it.copy(photoAiState = MediaAiState.Error("Photo edit timed out after 60 seconds. Please retry."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "AI photo edit failed", e)
                _studioState.update {
                    it.copy(photoAiState = MediaAiState.Error(e.localizedMessage ?: "AI photo editing failed."))
                }
            }
        }
    }

    fun exportEditedPhoto() {
        val bmp = _studioState.value.editedPhoto ?: return
        viewModelScope.launch {
            val res = mediaStudio.savePhotoToGallery(bmp)
            _studioState.update {
                it.copy(
                    exportMessage = res.fold(
                        onSuccess = { name -> "Saved to Pictures/JarvisStudio/$name" },
                        onFailure = { err -> "Export failed: ${err.localizedMessage}" }
                    )
                )
            }
        }
    }

    fun onVideoPicked(uri: Uri) {
        viewModelScope.launch {
            val info = mediaStudio.inspectVideo(uri)
            if (info != null) {
                _studioState.update {
                    it.copy(
                        selectedVideo = info,
                        trimStartMs = 0L,
                        trimEndMs = info.durationMs,
                        videoEditPlan = "",
                        videoAiState = MediaAiState.Idle,
                        exportMessage = ""
                    )
                }
            } else {
                _studioState.update { it.copy(videoAiState = MediaAiState.Error("Could not inspect selected video.")) }
            }
        }
    }

    fun updateVideoTrimRange(startMs: Long, endMs: Long) {
        _studioState.update { it.copy(trimStartMs = startMs, trimEndMs = endMs) }
    }

    fun updateVideoCommandPrompt(prompt: String) {
        _studioState.update { it.copy(videoCommandPrompt = prompt) }
    }

    fun runAiVideoPlan() {
        val video = _studioState.value.selectedVideo ?: return
        val cmd = _studioState.value.videoCommandPrompt.trim()
        if (cmd.isBlank()) return
        _studioState.update { it.copy(videoAiState = MediaAiState.Loading) }
        viewModelScope.launch {
            try {
                val plan = aiRepo.generateVideoEditPlan(
                    videoCommand = cmd,
                    durationSec = video.durationMs / 1000f,
                    resolution = "${video.width}x${video.height}"
                )
                _studioState.update {
                    it.copy(
                        videoEditPlan = plan,
                        videoAiState = MediaAiState.Success("AI video edit blueprint ready")
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _studioState.update {
                    it.copy(videoAiState = MediaAiState.Error(e.localizedMessage ?: "Video AI plan failed."))
                }
            }
        }
    }

    fun exportTrimmedVideo() {
        val st = _studioState.value
        val video = st.selectedVideo ?: return
        _studioState.update { it.copy(videoAiState = MediaAiState.Loading, exportMessage = "") }
        viewModelScope.launch {
            val res = mediaStudio.trimVideoLossless(video.uri, st.trimStartMs, st.trimEndMs)
            res.fold(
                onSuccess = { fileName ->
                    _studioState.update {
                        it.copy(
                            videoAiState = MediaAiState.Success("Trimmed clip saved!"),
                            exportMessage = "Saved to Movies/JarvisStudio/$fileName"
                        )
                    }
                },
                onFailure = { err ->
                    _studioState.update {
                        it.copy(videoAiState = MediaAiState.Error(err.localizedMessage ?: "Video trim failed."))
                    }
                }
            )
        }
    }

    // --- Smart Memory & Encrypted Vault Controls ---

    fun addManualMemory(topic: String, content: String, category: String) {
        if (topic.isBlank() || content.isBlank()) return
        viewModelScope.launch {
            vaultRepo.saveMemory(topic, content, category)
            _statusBanner.value = "Encrypted memory stored"
        }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch { vaultRepo.deleteMemory(id) }
    }

    fun deleteCommandLog(id: Long) {
        viewModelScope.launch { vaultRepo.deleteCommandLog(id) }
    }

    fun clearAllEncryptedLogs() {
        requestProtectedAction("Clear Encrypted Vault", "Permanently wipe all voice command logs") {
            viewModelScope.launch {
                vaultRepo.clearAllLogs()
                _statusBanner.value = "Encrypted command logs purged"
            }
        }
    }

    // --- Preferences Updates ---

    fun updateWakeWord(word: String) = viewModelScope.launch { prefsRepo.updateWakeWord(word) }
    fun setOfflineOnlyMode(enabled: Boolean) = viewModelScope.launch { prefsRepo.setOfflineOnlyMode(enabled) }
    fun setBiometricGuard(enabled: Boolean) = viewModelScope.launch { prefsRepo.setBiometricGuard(enabled) }
    fun setTtsEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepo.setTtsEnabled(enabled) }
    fun setTtsPitch(pitch: Float) = viewModelScope.launch { prefsRepo.setTtsPitch(pitch) }
    fun setTtsRate(rate: Float) = viewModelScope.launch { prefsRepo.setTtsRate(rate) }
    fun setTtsVoiceName(id: String) = viewModelScope.launch {
        prefsRepo.setTtsVoiceName(id)
        voiceEngine.applyTtsConfig(settings.value.ttsPitch, settings.value.ttsRate, id)
        voiceEngine.speak("Voice synthesis calibrated and ready.")
    }
    fun setSpeakingStylePreset(preset: String) = viewModelScope.launch { prefsRepo.setSpeakingStylePreset(preset) }
    fun setUserStyleSample(sample: String) = viewModelScope.launch { prefsRepo.setUserStyleSample(sample) }
    fun setProactiveAlerts(enabled: Boolean) = viewModelScope.launch { prefsRepo.setProactiveAlerts(enabled) }
    fun setLowBatteryThreshold(pct: Int) = viewModelScope.launch { prefsRepo.setLowBatteryThreshold(pct) }
    fun setAutoReadNotifications(enabled: Boolean) = viewModelScope.launch { prefsRepo.setAutoReadNotifications(enabled) }

    override fun onCleared() {
        super.onCleared()
        voiceEngine.release()
    }
}
