package com.example.engine

import android.Manifest
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.provider.ContactsContract
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat

data class DeviceDiagnostics(
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val batteryTempC: Float = 0f,
    val batteryVoltageMv: Int = 0,
    val ramUsedMb: Long = 0L,
    val ramTotalMb: Long = 0L,
    val storageUsedGb: Float = 0f,
    val storageTotalGb: Float = 0f,
    val networkLabel: String = "Checking...",
    val isOnline: Boolean = true,
    val cpuCores: Int = Runtime.getRuntime().availableProcessors(),
    val deviceModel: String = "${Build.MANUFACTURER} ${Build.MODEL}",
    val androidVersion: String = "Android ${Build.VERSION.RELEASE}",
    val uptimeMinutes: Long = 0L,
    val mediaVolumePercent: Int = 50,
    val ringVolumePercent: Int = 50,
    val flashlightOn: Boolean = false
)

data class ProactiveAlert(
    val id: String,
    val title: String,
    val detail: String,
    val severity: String // "CRITICAL", "WARNING", "INFO"
)

data class ContactEntry(
    val name: String,
    val phoneNumber: String
)

class DeviceControlManager(private val context: Context) {

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private var torchCameraId: String? = null
    private var currentTorchState: Boolean = false

    init {
        torchCameraId = findFlashCameraId()
    }

    private fun findFlashCameraId(): String? {
        return try {
            cameraManager?.cameraIdList?.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
            }
        } catch (e: Exception) {
            Log.w("DeviceControl", "Camera torch discovery failed", e)
            null
        }
    }

    fun readDiagnostics(): DeviceDiagnostics {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) (level * 100) / scale else 100
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val voltageMv = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0

        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)
        val totalRamMb = memInfo.totalMem / (1024L * 1024L)
        val availRamMb = memInfo.availMem / (1024L * 1024L)
        val usedRamMb = (totalRamMb - availRamMb).coerceAtLeast(0L)

        val statFs = StatFs(Environment.getDataDirectory().path)
        val totalStorageBytes = statFs.totalBytes.toDouble()
        val availStorageBytes = statFs.availableBytes.toDouble()
        val gbDiv = 1024.0 * 1024.0 * 1024.0
        val totalStorageGb = (totalStorageBytes / gbDiv).toFloat()
        val usedStorageGb = ((totalStorageBytes - availStorageBytes) / gbDiv).toFloat().coerceAtLeast(0f)

        val (online, netLabel) = resolveNetworkState()

        val mediaMax = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 15
        val mediaCur = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
        val ringMax = audioManager?.getStreamMaxVolume(AudioManager.STREAM_RING)?.coerceAtLeast(1) ?: 7
        val ringCur = audioManager?.getStreamVolume(AudioManager.STREAM_RING) ?: 0

        return DeviceDiagnostics(
            batteryPercent = batteryPct,
            isCharging = charging,
            batteryTempC = tempTenths / 10f,
            batteryVoltageMv = voltageMv,
            ramUsedMb = usedRamMb,
            ramTotalMb = totalRamMb,
            storageUsedGb = usedStorageGb,
            storageTotalGb = totalStorageGb,
            networkLabel = netLabel,
            isOnline = online,
            uptimeMinutes = SystemClock.elapsedRealtime() / 60_000L,
            mediaVolumePercent = (mediaCur * 100) / mediaMax,
            ringVolumePercent = (ringCur * 100) / ringMax,
            flashlightOn = currentTorchState
        )
    }

    private fun resolveNetworkState(): Pair<Boolean, String> {
        val cm = connectivityManager ?: return Pair(false, "Unknown")
        val network = cm.activeNetwork ?: return Pair(false, "Offline")
        val caps = cm.getNetworkCapabilities(network) ?: return Pair(false, "Offline")
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> Pair(true, "Wi-Fi Linked")
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> Pair(true, "Cellular Data")
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> Pair(true, "Ethernet")
            else -> Pair(true, "Connected")
        }
    }

    fun evaluateProactiveAlerts(
        diag: DeviceDiagnostics,
        lowBatteryThreshold: Int,
        unreadNotifCount: Int
    ): List<ProactiveAlert> {
        val alerts = mutableListOf<ProactiveAlert>()
        if (!diag.isCharging && diag.batteryPercent <= lowBatteryThreshold) {
            alerts += ProactiveAlert(
                id = "low_battery",
                title = "Power Reserve Critical (${diag.batteryPercent}%)",
                detail = "Battery is below $lowBatteryThreshold%. Connect charger or enable Battery Saver.",
                severity = "CRITICAL"
            )
        }
        if (diag.batteryTempC >= 40.5f) {
            alerts += ProactiveAlert(
                id = "thermal_warn",
                title = "Thermal Spike (${diag.batteryTempC}°C)",
                detail = "Device battery temperature is elevated. Reduce heavy workloads.",
                severity = "WARNING"
            )
        }
        if (diag.storageTotalGb > 0f && (diag.storageUsedGb / diag.storageTotalGb) >= 0.9f) {
            alerts += ProactiveAlert(
                id = "storage_low",
                title = "Storage Near Capacity",
                detail = "Over 90% of internal storage is utilized.",
                severity = "WARNING"
            )
        }
        if (!diag.isOnline) {
            alerts += ProactiveAlert(
                id = "network_offline",
                title = "Offline Security Posture",
                detail = "No active network link. Local offline command engine is active.",
                severity = "INFO"
            )
        }
        if (unreadNotifCount > 0) {
            alerts += ProactiveAlert(
                id = "unread_comms",
                title = "$unreadNotifCount Incoming Comms Alert(s)",
                detail = "Say 'read my notifications' or open Comms to reply in your voice style.",
                severity = "INFO"
            )
        }
        return alerts
    }

    fun setFlashlight(enable: Boolean): Result<Boolean> {
        val camId = torchCameraId ?: findFlashCameraId().also { torchCameraId = it }
            ?: return Result.failure(IllegalStateException("No rear flashlight hardware available on this device."))
        return try {
            cameraManager?.setTorchMode(camId, enable)
            currentTorchState = enable
            Result.success(enable)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun setMediaVolumePercent(percent: Int): Int {
        val clamped = percent.coerceIn(0, 100)
        val max = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: return clamped
        val target = ((clamped / 100f) * max).toInt().coerceIn(0, max)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        return clamped
    }

    fun setRingVolumePercent(percent: Int): Int {
        val clamped = percent.coerceIn(0, 100)
        val max = audioManager?.getStreamMaxVolume(AudioManager.STREAM_RING) ?: return clamped
        val target = ((clamped / 100f) * max).toInt().coerceIn(0, max)
        try {
            audioManager.setStreamVolume(AudioManager.STREAM_RING, target, 0)
        } catch (_: SecurityException) {
            // Do Not Disturb mode may restrict ring volume adjustments
        }
        return clamped
    }

    fun openSystemSettings(section: String): Boolean {
        val action = when (section.lowercase()) {
            "wifi", "wi-fi" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "display", "brightness" -> Settings.ACTION_DISPLAY_SETTINGS
            "sound", "volume" -> Settings.ACTION_SOUND_SETTINGS
            "battery" -> Intent.ACTION_POWER_USAGE_SUMMARY
            "notifications", "notification_access" -> Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS
            "security", "biometrics" -> Settings.ACTION_SECURITY_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        return try {
            val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            try {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    fun isNotificationListenerEnabled(): Boolean {
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            .orEmpty()
        return flat.contains(context.packageName)
    }

    fun hasContactsPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    fun loadContacts(query: String = ""): List<ContactEntry> {
        if (!hasContactsPermission()) return emptyList()
        val results = mutableListOf<ContactEntry>()
        val seen = mutableSetOf<String>()
        val selection = if (query.isNotBlank()) {
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
        } else null
        val selectionArgs = if (query.isNotBlank()) arrayOf("%$query%") else null

        try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                selection,
                selectionArgs,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext() && results.size < 60) {
                    val name = cursor.getString(nameIdx).orEmpty().trim()
                    val num = cursor.getString(numIdx).orEmpty().trim()
                    if (name.isNotBlank() && num.isNotBlank() && seen.add("$name|$num")) {
                        results += ContactEntry(name, num)
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("DeviceControl", "Contacts lookup failed", e)
        }
        return results
    }

    fun launchDialer(phoneOrQuery: String): Boolean {
        val number = if (phoneOrQuery.any { it.isDigit() }) {
            phoneOrQuery.filter { it.isDigit() || it == '+' }
        } else {
            loadContacts(phoneOrQuery).firstOrNull()?.phoneNumber ?: return false
        }
        return try {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun launchSmsComposer(phoneOrQuery: String, messageBody: String): Boolean {
        val number = if (phoneOrQuery.any { it.isDigit() }) {
            phoneOrQuery.filter { it.isDigit() || it == '+' }
        } else {
            loadContacts(phoneOrQuery).firstOrNull()?.phoneNumber.orEmpty()
        }
        return try {
            val uri = Uri.parse("smsto:$number")
            val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
                putExtra("sms_body", messageBody)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
