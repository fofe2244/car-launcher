package com.carlauncher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Starts recording as soon as the car (head unit) boots or the app is updated, even if CarPlay opens first. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) { DriveService.startInBackground(ctx) }
}
