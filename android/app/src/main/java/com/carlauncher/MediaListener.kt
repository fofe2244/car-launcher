package com.carlauncher

import android.service.notification.NotificationListenerService

/** Exists only so the user can grant "notification access", which lets us read now-playing info from MediaSessions. */
class MediaListener : NotificationListenerService()
