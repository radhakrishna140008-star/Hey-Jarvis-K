package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.jarvisDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "jarvis_core_prefs"
)

data class JarvisSettings(
    val wakeWord: String = "Hey Jarvis",
    val wakeWordArmed: Boolean = false,
    val offlineOnlyMode: Boolean = false,
    val biometricGuardEnabled: Boolean = true,
    val ttsEnabled: Boolean = true,
    val ttsPitch: Float = 1.0f,
    val ttsRate: Float = 1.04f,
    val ttsVoiceName: String = "",
    val speakingStylePreset: String = "Adaptive Mirror",
    val userStyleSample: String = "",
    val proactiveAlertsEnabled: Boolean = true,
    val lowBatteryThreshold: Int = 20,
    val autoReadNotifications: Boolean = false
)

class JarvisPreferencesRepository(private val context: Context) {

    private object Keys {
        val WAKE_WORD = stringPreferencesKey("wake_word")
        val WAKE_WORD_ARMED = booleanPreferencesKey("wake_word_armed")
        val OFFLINE_ONLY = booleanPreferencesKey("offline_only")
        val BIOMETRIC_GUARD = booleanPreferencesKey("biometric_guard")
        val TTS_ENABLED = booleanPreferencesKey("tts_enabled")
        val TTS_PITCH = floatPreferencesKey("tts_pitch")
        val TTS_RATE = floatPreferencesKey("tts_rate")
        val TTS_VOICE = stringPreferencesKey("tts_voice")
        val SPEAKING_STYLE = stringPreferencesKey("speaking_style")
        val USER_STYLE_SAMPLE = stringPreferencesKey("user_style_sample")
        val PROACTIVE_ALERTS = booleanPreferencesKey("proactive_alerts")
        val LOW_BATTERY_THRESHOLD = intPreferencesKey("low_battery_threshold")
        val AUTO_READ_NOTIFICATIONS = booleanPreferencesKey("auto_read_notifications")
    }

    val settings: Flow<JarvisSettings> = context.jarvisDataStore.data.map { prefs ->
        JarvisSettings(
            wakeWord = prefs[Keys.WAKE_WORD] ?: "Hey Jarvis",
            wakeWordArmed = prefs[Keys.WAKE_WORD_ARMED] ?: false,
            offlineOnlyMode = prefs[Keys.OFFLINE_ONLY] ?: false,
            biometricGuardEnabled = prefs[Keys.BIOMETRIC_GUARD] ?: true,
            ttsEnabled = prefs[Keys.TTS_ENABLED] ?: true,
            ttsPitch = prefs[Keys.TTS_PITCH] ?: 1.0f,
            ttsRate = prefs[Keys.TTS_RATE] ?: 1.04f,
            ttsVoiceName = prefs[Keys.TTS_VOICE] ?: "",
            speakingStylePreset = prefs[Keys.SPEAKING_STYLE] ?: "Adaptive Mirror",
            userStyleSample = prefs[Keys.USER_STYLE_SAMPLE] ?: "",
            proactiveAlertsEnabled = prefs[Keys.PROACTIVE_ALERTS] ?: true,
            lowBatteryThreshold = prefs[Keys.LOW_BATTERY_THRESHOLD] ?: 20,
            autoReadNotifications = prefs[Keys.AUTO_READ_NOTIFICATIONS] ?: false
        )
    }

    suspend fun updateWakeWord(value: String) {
        context.jarvisDataStore.edit { it[Keys.WAKE_WORD] = value.trim().ifBlank { "Hey Jarvis" } }
    }

    suspend fun setWakeWordArmed(armed: Boolean) {
        context.jarvisDataStore.edit { it[Keys.WAKE_WORD_ARMED] = armed }
    }

    suspend fun setOfflineOnlyMode(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.OFFLINE_ONLY] = enabled }
    }

    suspend fun setBiometricGuard(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.BIOMETRIC_GUARD] = enabled }
    }

    suspend fun setTtsEnabled(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.TTS_ENABLED] = enabled }
    }

    suspend fun setTtsPitch(pitch: Float) {
        context.jarvisDataStore.edit { it[Keys.TTS_PITCH] = pitch.coerceIn(0.6f, 1.5f) }
    }

    suspend fun setTtsRate(rate: Float) {
        context.jarvisDataStore.edit { it[Keys.TTS_RATE] = rate.coerceIn(0.6f, 1.6f) }
    }

    suspend fun setTtsVoiceName(name: String) {
        context.jarvisDataStore.edit { it[Keys.TTS_VOICE] = name }
    }

    suspend fun setSpeakingStylePreset(preset: String) {
        context.jarvisDataStore.edit { it[Keys.SPEAKING_STYLE] = preset }
    }

    suspend fun setUserStyleSample(sample: String) {
        context.jarvisDataStore.edit { it[Keys.USER_STYLE_SAMPLE] = sample }
    }

    suspend fun setProactiveAlerts(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.PROACTIVE_ALERTS] = enabled }
    }

    suspend fun setLowBatteryThreshold(threshold: Int) {
        context.jarvisDataStore.edit { it[Keys.LOW_BATTERY_THRESHOLD] = threshold.coerceIn(10, 50) }
    }

    suspend fun setAutoReadNotifications(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.AUTO_READ_NOTIFICATIONS] = enabled }
    }
}
