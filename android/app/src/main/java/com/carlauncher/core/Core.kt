package com.carlauncher.core

import android.content.Context

/**
 * One engine for the whole app. The launcher screen and DriveService (which keeps GPS, trip, sound alerts
 * and the floating warning running while another app such as CarPlay/ZLink is open) share it.
 */
object Core {
    lateinit var prefs: Prefs; private set
    lateinit var engine: CarEngine; private set
    lateinit var alerts: Alerts; private set
    /** True while the launcher itself is on screen: the floating overlay stays hidden then. */
    @Volatile var uiVisible = false

    fun init(ctx: Context) {
        if (::engine.isInitialized) return
        val app = ctx.applicationContext
        prefs = Prefs(app)
        engine = CarEngine(app, prefs)
        alerts = Alerts(app)
        if (prefs.soundStyle == 4) alerts.ensureTts()
    }
}
