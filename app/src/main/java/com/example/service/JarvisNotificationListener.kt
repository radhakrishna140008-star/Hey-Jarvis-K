package com.example.service

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class LiveNotificationItem(
    val key: String,
    val packageName: String,
    val appLabel: String,
    val sender: String,
    val message: String,
    val timestamp: Long,
    val canDirectReply: Boolean,
    val replyAction: Notification.Action? = null,
    val isRead: Boolean = false
)

object LiveNotificationBus {
    private val _notifications = MutableStateFlow<List<LiveNotificationItem>>(emptyList())
    val notifications: StateFlow<List<LiveNotificationItem>> = _notifications.asStateFlow()

    private val _activeScreenContext = MutableStateFlow("Jarvis Core HUD active")
    val activeScreenContext: StateFlow<String> = _activeScreenContext.asStateFlow()

    fun pushNotification(item: LiveNotificationItem) {
        _notifications.update { existing ->
            (listOf(item) + existing.filterNot { it.key == item.key }).take(30)
        }
        _activeScreenContext.value = "Latest activity: ${item.appLabel} — ${item.sender}"
    }

    fun removeByKey(key: String) {
        _notifications.update { list -> list.filterNot { it.key == key } }
    }

    fun markAllRead() {
        _notifications.update { list -> list.map { it.copy(isRead = true) } }
    }

    fun sendDirectReply(context: Context, item: LiveNotificationItem, replyText: String): Boolean {
        val action = item.replyAction ?: return false
        val remoteInputs = action.remoteInputs ?: return false
        if (remoteInputs.isEmpty()) return false
        return try {
            val intent = Intent()
            val bundle = Bundle()
            remoteInputs.forEach { input ->
                bundle.putCharSequence(input.resultKey, replyText)
            }
            RemoteInput.addResultsToIntent(remoteInputs, intent, bundle)
            action.actionIntent.send(context, 0, intent)
            _notifications.update { list ->
                list.map { if (it.key == item.key) it.copy(isRead = true) else it }
            }
            true
        } catch (e: PendingIntent.CanceledException) {
            Log.e("NotificationBus", "Direct reply intent cancelled", e)
            false
        } catch (e: Exception) {
            Log.e("NotificationBus", "Direct reply failed", e)
            false
        }
    }
}

class JarvisNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        try {
            activeNotifications?.forEach { sbn -> publish(sbn) }
        } catch (e: Exception) {
            Log.w("JarvisNotifListener", "Could not read initial active notifications", e)
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        if (sbn.packageName == packageName) return
        publish(sbn)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn ?: return
        LiveNotificationBus.removeByKey(sbn.key)
    }

    private fun publish(sbn: StatusBarNotification) {
        val notification = sbn.notification ?: return
        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()?.trim().orEmpty()

        if (title.isBlank() && text.isBlank()) return

        val appLabel = try {
            val appInfo = packageManager.getApplicationInfo(sbn.packageName, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        } catch (_: Exception) {
            sbn.packageName.substringAfterLast('.')
        }

        val replyAction = notification.actions?.firstOrNull { action ->
            !action.remoteInputs.isNullOrEmpty()
        }

        LiveNotificationBus.pushNotification(
            LiveNotificationItem(
                key = sbn.key,
                packageName = sbn.packageName,
                appLabel = appLabel,
                sender = title.ifBlank { appLabel },
                message = text,
                timestamp = sbn.postTime,
                canDirectReply = replyAction != null,
                replyAction = replyAction
            )
        )
    }
}
