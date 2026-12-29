package com.carlauncher

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.carlauncher.core.Core

/**
 * Lets the user grant "notification access", which gives us now-playing info from MediaSessions. Of the notifications themselves
 * only the head unit's radio app is read (its text holds the tuned frequency); every other app's are ignored.
 */
class MediaListener : NotificationListenerService() {
    // The system binds this at every boot, so it is a second chance to start recording if the boot broadcast is blocked.
    override fun onListenerConnected() {
        DriveService.startInBackground(this)
        Core.init(this); runCatching { activeNotifications?.forEach { onNotificationPosted(it) } }
    }
    override fun onNotificationPosted(n: StatusBarNotification) {
        if (n.packageName != radioPkg()) return
        val e = n.notification.extras
        radioText = listOf(Notification.EXTRA_TITLE, Notification.EXTRA_TEXT, Notification.EXTRA_SUB_TEXT, Notification.EXTRA_BIG_TEXT).mapNotNull { e.getCharSequence(it)?.toString() }.joinToString(" ")
    }
    override fun onNotificationRemoved(n: StatusBarNotification) { if (n.packageName == radioPkg()) radioText = null }

    companion object {
        @Volatile var radioText: String? = null; private set
        fun radioPkg(): String? = runCatching { Core.prefs.radioCmp?.substringBefore('/') }.getOrNull()
    }
}
