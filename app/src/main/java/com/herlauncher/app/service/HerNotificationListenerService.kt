package com.herlauncher.app.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppNotificationBadge(
    val packageName: String,
    val count: Int,
    val latestTitle: String,
    val latestText: String,
    val postTime: Long
)

class HerNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        syncActiveNotifications()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        syncActiveNotifications()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        syncActiveNotifications()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        _badges.value = emptyMap()
    }

    private fun syncActiveNotifications() {
        val active = runCatching { activeNotifications }.getOrNull() ?: return
        val grouped = linkedMapOf<String, MutableList<StatusBarNotification>>()

        for (sbn in active) {
            val n = sbn.notification ?: continue
            val isOngoing = (n.flags and Notification.FLAG_ONGOING_EVENT) != 0
            val isGroupSummary = (n.flags and Notification.FLAG_GROUP_SUMMARY) != 0
            if (isOngoing || isGroupSummary) continue
            grouped.getOrPut(sbn.packageName) { mutableListOf() }.add(sbn)
        }

        val map = buildMap {
            for ((pkg, list) in grouped) {
                val newest = list.maxByOrNull { it.postTime } ?: continue
                val extras = newest.notification?.extras
                val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
                val text = (extras?.getCharSequence(Notification.EXTRA_TEXT)
                    ?: extras?.getCharSequence(Notification.EXTRA_BIG_TEXT))
                    ?.toString()?.trim().orEmpty()
                put(
                    pkg,
                    AppNotificationBadge(
                        packageName = pkg,
                        count = list.size,
                        latestTitle = title,
                        latestText = text,
                        postTime = newest.postTime
                    )
                )
            }
        }
        _badges.value = map
    }

    companion object {
        private val _badges = MutableStateFlow<Map<String, AppNotificationBadge>>(emptyMap())
        val badges: StateFlow<Map<String, AppNotificationBadge>> = _badges.asStateFlow()

        fun isEnabled(context: Context): Boolean {
            val flat = runCatching {
                Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            }.getOrNull().orEmpty()
            val expected = ComponentName(context, HerNotificationListenerService::class.java).flattenToString()
            return flat.split(':').any { it.equals(expected, ignoreCase = true) || it.contains(context.packageName) }
        }
    }
}
