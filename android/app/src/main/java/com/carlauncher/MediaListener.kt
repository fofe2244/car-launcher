package com.carlauncher

import android.service.notification.NotificationListenerService

/** Exists only so the user can grant "notification access", which lets us read now-playing info from MediaSessions. */
class MediaListener : NotificationListenerService() {
    // The system binds this at every boot, so it is a second chance to start recording if the boot broadcast is blocked.
    override fun onListenerConnected() { DriveService.startInBackground(this) }
}
