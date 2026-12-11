package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.SmartHomeDevice
import com.example.data.SmartMemoryItem
import com.example.engine.DeviceDiagnostics
import com.example.service.LiveNotificationItem
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val AI_TAG = "JarvisAiRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_EDIT_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class JarvisCommandResponse(
    val reply: String,
    val actionType: String,
    val actionTarget: String,
    val actionValue: String,
    val newMemoryTopic: String,
    val newMemoryContent: String,
    val newMemoryCategory: String,
    val requiresBiometric: Boolean
)

class JarvisAiRepository {

    private val commandSchema = Schema.obj(
        properties = mapOf(
            "reply" to Schema.string(
                description = "Natural conversational reply spoken aloud to the user in their exact speaking style and language (English, Hindi, or Hinglish)."
            ),
            "actionType" to Schema.enumeration(
                values = listOf(
                    "NONE",
                    "TOGGLE_FLASHLIGHT",
                    "SET_VOLUME",
                    "OPEN_SETTINGS",
                    "DIAL_CONTACT",
                    "DRAFT_SMS",
                    "TRIGGER_SMART_DEVICE",
                    "DIAGNOSTICS_REPORT",
                    "READ_NOTIFICATIONS",
                    "OPEN_STUDIO_PHOTO_EDIT",
                    "SCREEN_CALL"
                ),
                description = "System action to execute on device."
            ),
            "actionTarget" to Schema.string(
                description = "Target name: contact name, smart home device name, settings panel (wifi/bluetooth/display/sound/battery/notifications), caller name, or photo edit prompt."
            ),
            "actionValue" to Schema.string(
                description = "Parameter value: 'on'/'off', volume 0-100, SMS body text, or call screening script."
            ),
            "newMemoryTopic" to Schema.string(
                description = "Short topic if the user asked Jarvis to remember a fact or revealed important personal info; empty string otherwise."
            ),
            "newMemoryContent" to Schema.string(
                description = "The exact fact to store in long-term smart memory; empty string if none."
            ),
            "newMemoryCategory" to Schema.string(
                description = "Memory category: Personal, Work, Reminder, Preference, or Security."
            ),
            "requiresBiometric" to Schema.boolean(
                description = "True for critical operations like smart home overrides, dialing/messaging, or sensitive system controls."
            )
        ),
        optionalProperties = listOf(
            "actionTarget",
            "actionValue",
            "newMemoryTopic",
            "newMemoryContent",
            "newMemoryCategory"
        )
    )

    private fun buildCommandModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = commandSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private fun buildTextModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryCommandModel by lazy {
        buildCommandModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackCommandModel by lazy {
        buildCommandModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val primaryTextModel by lazy {
        buildTextModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackTextModel by lazy {
        buildTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val imageEditModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(AI_TAG, "Primary model timed out; failing over to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(AI_TAG, "Primary model transient failure; failing over to flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun processCommand(
        userInput: String,
        recentHistory: List<Pair<String, String>>,
        diagnostics: DeviceDiagnostics,
        memories: List<SmartMemoryItem>,
        smartDevices: List<SmartHomeDevice>,
        notifications: List<LiveNotificationItem>,
        speakingStylePreset: String,
        userStyleSample: String
    ): JarvisCommandResponse {
        val memoryBlock = if (memories.isEmpty()) {
            "None saved yet."
        } else {
            memories.take(25).joinToString("\n") { "- [${it.category}] ${it.topic}: ${it.content}" }
        }

        val devicesBlock = if (smartDevices.isEmpty()) {
            "No third-party smart home devices registered yet."
        } else {
            smartDevices.joinToString("\n") { "- ${it.name} (Room: ${it.room}, Currently: ${if (it.isOn) "ON" else "OFF"})" }
        }

        val notifBlock = if (notifications.isEmpty()) {
            "No active notifications."
        } else {
            notifications.take(6).joinToString("\n") { "- [${it.appLabel}] ${it.sender}: ${it.message}" }
        }

        val historyBlock = recentHistory.takeLast(6).joinToString("\n") { (role, text) ->
            "$role: $text"
        }

        val styleInstructions = buildString {
            append("Communication Style Preset: $speakingStylePreset. ")
            if (userStyleSample.isNotBlank()) {
                append("Mirror the user's personal phrasing, slang, and cadence shown in this sample: \"$userStyleSample\". ")
            }
            append("Always match the user's language automatically (if they speak Hinglish or Hindi, reply naturally in Hinglish/Hindi; if English, reply in English). Keep replies crisp, human, emotionally natural, and suitable for speaking aloud.")
        }

        val prompt = """
            You are Jarvis, an ultra-capable personal holographic AI assistant running on the user's Android device.
            $styleInstructions

            LIVE DEVICE TELEMETRY:
            - Battery: ${diagnostics.batteryPercent}% (${if (diagnostics.isCharging) "Charging" else "On Battery"}, ${diagnostics.batteryTempC}°C)
            - RAM: ${diagnostics.ramUsedMb}/${diagnostics.ramTotalMb} MB
            - Storage: ${"%.1f".format(diagnostics.storageUsedGb)}/${"%.1f".format(diagnostics.storageTotalGb)} GB
            - Network: ${diagnostics.networkLabel}
            - Media Volume: ${diagnostics.mediaVolumePercent}% | Flashlight: ${if (diagnostics.flashlightOn) "ON" else "OFF"}

            LONG-TERM SMART MEMORY (recall automatically whenever relevant):
            $memoryBlock

            REGISTERED SMART HOME DEVICES:
            $devicesBlock

            ACTIVE NOTIFICATIONS / SCREEN CONTEXT:
            $notifBlock

            RECENT CONVERSATION:
            $historyBlock

            USER COMMAND:
            "$userInput"

            INSTRUCTIONS:
            1. If the user shares any personal fact, preference, date, code, reminder, or asks you to remember something, extract it into newMemoryTopic, newMemoryContent, and newMemoryCategory so it is saved automatically.
            2. If the user asks about something stored in LONG-TERM SMART MEMORY, recall it accurately in your reply.
            3. If the user asks to control flashlight, volume, settings, call someone, send a message, toggle a smart home device, check diagnostics, read notifications, screen a call, or edit a photo, choose the matching actionType, actionTarget, and actionValue.
            4. Mark requiresBiometric = true for smart home triggers, calls, SMS drafts, and system overrides.
        """.trimIndent()

        val rawJson = runWithFallback(primaryCommandModel, fallbackCommandModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("Gemini returned an empty response.")
        }

        val json = JSONObject(rawJson)
        return JarvisCommandResponse(
            reply = json.optString("reply", "Command processed, sir."),
            actionType = json.optString("actionType", "NONE"),
            actionTarget = json.optString("actionTarget", ""),
            actionValue = json.optString("actionValue", ""),
            newMemoryTopic = json.optString("newMemoryTopic", ""),
            newMemoryContent = json.optString("newMemoryContent", ""),
            newMemoryCategory = json.optString("newMemoryCategory", "Personal"),
            requiresBiometric = json.optBoolean("requiresBiometric", false)
        )
    }

    suspend fun draftReplyInUserStyle(
        sender: String,
        incomingMessage: String,
        speakingStylePreset: String,
        userStyleSample: String,
        userHint: String = ""
    ): String {
        val prompt = """
            Draft a single concise reply message to $sender for their message: "$incomingMessage".
            Match the user's personal talking style ($speakingStylePreset).
            ${if (userStyleSample.isNotBlank()) "User's real talking sample to mimic closely: \"$userStyleSample\"" else ""}
            ${if (userHint.isNotBlank()) "Additional instruction from user: $userHint" else ""}
            Output ONLY the ready-to-send reply text with no quotes or explanation.
        """.trimIndent()

        return runWithFallback(primaryTextModel, fallbackTextModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString().trim()
        }
    }

    suspend fun generateCallScreeningScript(
        callerLabel: String,
        reasonOrContext: String,
        speakingStylePreset: String
    ): String {
        val prompt = """
            You are Jarvis acting as a smart call screening assistant for the user.
            An unknown or incoming caller ("$callerLabel") is calling. Context: "$reasonOrContext".
            Generate:
            1) A polite, confident 2-sentence screening greeting Jarvis speaks to identify the caller's purpose.
            2) Three quick suggested response options for the user (Accept, Busy/Callback, Decline politely) in "$speakingStylePreset" style.
            Keep it concise and cleanly formatted.
        """.trimIndent()

        return runWithFallback(primaryTextModel, fallbackTextModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString().trim()
        }
    }

    suspend fun editPhotoWithAi(
        sourceBitmap: Bitmap,
        editCommand: String
    ): Bitmap {
        val response = withTimeout(IMAGE_EDIT_TIMEOUT_MS) {
            imageEditModel.generateContent(
                content {
                    image(sourceBitmap)
                    text("Edit this photo according to the user's command while keeping natural quality and framing: $editCommand")
                }
            )
        }
        val imagePart = response.candidates.firstOrNull()
            ?.content?.parts?.filterIsInstance<ImagePart>()
            ?.firstOrNull()
        return imagePart?.image
            ?: throw IllegalStateException("Image model did not return an edited image. Check Blaze billing or try a clearer prompt.")
    }

    suspend fun generateVideoEditPlan(
        videoCommand: String,
        durationSec: Float,
        resolution: String
    ): String {
        val prompt = """
            The user wants to edit a ${"%.1f".format(durationSec)}-second video ($resolution) with this command: "$videoCommand".
            Give a crisp 3-step edit summary: recommended trim timestamps (in seconds), pacing/caption suggestion, and export tip. Keep under 90 words.
        """.trimIndent()

        return runWithFallback(primaryTextModel, fallbackTextModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString().trim()
        }
    }

    /**
     * Deterministic local offline command interpreter used strictly when the user enables
     * Offline Secure Mode (zero network egress).
     */
    fun parseOfflineCommand(
        userInput: String,
        diagnostics: DeviceDiagnostics,
        memories: List<SmartMemoryItem>,
        smartDevices: List<SmartHomeDevice>
    ): JarvisCommandResponse {
        val lower = userInput.lowercase().trim()
        return when {
            "flashlight" in lower || "torch" in lower -> {
                val enable = "off" !in lower && "band" !in lower
                JarvisCommandResponse(
                    reply = if (enable) "Offline protocol: activating rear torch." else "Offline protocol: turning flashlight off.",
                    actionType = "TOGGLE_FLASHLIGHT",
                    actionTarget = "flashlight",
                    actionValue = if (enable) "on" else "off",
                    newMemoryTopic = "",
                    newMemoryContent = "",
                    newMemoryCategory = "Personal",
                    requiresBiometric = false
                )
            }
            "volume" in lower || "awaz" in lower -> {
                val digits = Regex("\\d+").find(lower)?.value?.toIntOrNull()?.coerceIn(0, 100)
                    ?: if ("mute" in lower || "silent" in lower) 0 else if ("max" in lower || "full" in lower) 100 else 65
                JarvisCommandResponse(
                    reply = "Offline protocol: setting media volume to $digits percent.",
                    actionType = "SET_VOLUME",
                    actionTarget = "media",
                    actionValue = digits.toString(),
                    newMemoryTopic = "",
                    newMemoryContent = "",
                    newMemoryCategory = "Personal",
                    requiresBiometric = false
                )
            }
            "battery" in lower || "status" in lower || "diagnostic" in lower || "ram" in lower -> {
                JarvisCommandResponse(
                    reply = "Offline diagnostics: battery at ${diagnostics.batteryPercent}%, temperature ${diagnostics.batteryTempC}°C, RAM ${diagnostics.ramUsedMb} of ${diagnostics.ramTotalMb} MB used.",
                    actionType = "DIAGNOSTICS_REPORT",
                    actionTarget = "system",
                    actionValue = "",
                    newMemoryTopic = "",
                    newMemoryContent = "",
                    newMemoryCategory = "Personal",
                    requiresBiometric = false
                )
            }
            lower.startsWith("remember ") || lower.startsWith("yaad rakh") -> {
                val fact = userInput.substringAfter(" ", userInput).trim()
                JarvisCommandResponse(
                    reply = "Locked in encrypted local memory: \"$fact\".",
                    actionType = "NONE",
                    actionTarget = "",
                    actionValue = "",
                    newMemoryTopic = fact.take(36),
                    newMemoryContent = fact,
                    newMemoryCategory = "Personal",
                    requiresBiometric = false
                )
            }
            "call " in lower || "dial " in lower -> {
                val target = userInput.substringAfter("call ", userInput.substringAfter("dial ", "")).trim()
                JarvisCommandResponse(
                    reply = "Offline dialer ready for $target.",
                    actionType = "DIAL_CONTACT",
                    actionTarget = target,
                    actionValue = "",
                    newMemoryTopic = "",
                    newMemoryContent = "",
                    newMemoryCategory = "Personal",
                    requiresBiometric = true
                )
            }
            "wifi" in lower || "bluetooth" in lower || "settings" in lower -> {
                val section = when {
                    "wifi" in lower -> "wifi"
                    "bluetooth" in lower -> "bluetooth"
                    else -> "settings"
                }
                JarvisCommandResponse(
                    reply = "Opening Android $section settings.",
                    actionType = "OPEN_SETTINGS",
                    actionTarget = section,
                    actionValue = "",
                    newMemoryTopic = "",
                    newMemoryContent = "",
                    newMemoryCategory = "Personal",
                    requiresBiometric = false
                )
            }
            "notification" in lower || "message" in lower -> {
                JarvisCommandResponse(
                    reply = "Scanning active local notifications.",
                    actionType = "READ_NOTIFICATIONS",
                    actionTarget = "",
                    actionValue = "",
                    newMemoryTopic = "",
                    newMemoryContent = "",
                    newMemoryCategory = "Personal",
                    requiresBiometric = false
                )
            }
            else -> {
                val matchedDevice = smartDevices.firstOrNull { lower.contains(it.name.lowercase()) }
                if (matchedDevice != null) {
                    val enable = "off" !in lower && "band" !in lower
                    JarvisCommandResponse(
                        reply = "Executing smart home command for ${matchedDevice.name} (${if (enable) "ON" else "OFF"}).",
                        actionType = "TRIGGER_SMART_DEVICE",
                        actionTarget = matchedDevice.name,
                        actionValue = if (enable) "on" else "off",
                        newMemoryTopic = "",
                        newMemoryContent = "",
                        newMemoryCategory = "Personal",
                        requiresBiometric = true
                    )
                } else {
                    val matchedMemory = memories.firstOrNull { mem ->
                        lower.split(" ").any { word ->
                            word.length > 3 && (mem.topic.lowercase().contains(word) || mem.content.lowercase().contains(word))
                        }
                    }
                    val reply = if (matchedMemory != null) {
                        "From your encrypted local memory (${matchedMemory.topic}): ${matchedMemory.content}"
                    } else {
                        "Offline Secure Mode active. I can toggle flashlight, adjust volume, read diagnostics, dial contacts, open settings, or recall saved memories. Disable Offline Mode for full Gemini conversational intelligence."
                    }
                    JarvisCommandResponse(
                        reply = reply,
                        actionType = "NONE",
                        actionTarget = "",
                        actionValue = "",
                        newMemoryTopic = "",
                        newMemoryContent = "",
                        newMemoryCategory = "Personal",
                        requiresBiometric = false
                    )
                }
            }
        }
    }
}
