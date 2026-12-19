package com.carlauncher.core

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

/** Screen brightness by time of day: Fajr 40% → Day 100% → Maghrib 55% → Night 25%, 10-minute fades. */
object Brightness {
    enum class Phase { FAJR, DAY, MAGHRIB, NIGHT }

    data class Auto(val level: Float, val phase: Phase, val phaseStart: Int)

    private fun level(p: Phase) = when (p) { Phase.FAJR -> 0.40f; Phase.DAY -> 1.0f; Phase.MAGHRIB -> 0.55f; Phase.NIGHT -> 0.25f }

    fun auto(day: Astro.Day?, minuteOfDay: Float): Auto {
        val d = day ?: Astro.Day(312, 395, 715, 895, 1035, 1125)
        val marks = listOf(d.fajr to Phase.FAJR, (d.sunrise + 15) to Phase.DAY, d.maghrib to Phase.MAGHRIB, d.isha to Phase.NIGHT)
        var cur = marks.last(); var prev = marks[marks.size - 2]
        for (i in marks.indices) if (minuteOfDay >= marks[i].first) { cur = marks[i]; prev = marks[(i + marks.size - 1) % marks.size] }
        if (minuteOfDay < marks[0].first) { cur = marks.last(); prev = marks[marks.size - 2] }
        var since = minuteOfDay - cur.first; if (since < 0) since += 1440
        val k = (since / 10f).coerceIn(0f, 1f)
        val lv = level(prev.second) + (level(cur.second) - level(prev.second)) * k
        return Auto(lv, cur.second, cur.first)
    }

    fun canWriteSystem(a: Activity) = Build.VERSION.SDK_INT < 23 || Settings.System.canWrite(a)

    fun requestWrite(a: Activity) {
        if (Build.VERSION.SDK_INT >= 23) runCatching {
            a.startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + a.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    private var lastApplied = -1f

    /** Sets the system brightness when allowed (so it also applies over Maps/CarPlay); else only this window. */
    fun apply(a: Activity, level: Float) {
        val lv = level.coerceIn(0.05f, 1f)
        if (kotlin.math.abs(lv - lastApplied) < 0.004f) return
        lastApplied = lv
        if (canWriteSystem(a)) {
            runCatching {
                val cr = a.contentResolver
                Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, (lv * 255).toInt().coerceIn(3, 255))
            }
            val p = a.window.attributes; p.screenBrightness = -1f; a.window.attributes = p
        } else {
            val p = a.window.attributes; p.screenBrightness = lv; a.window.attributes = p
        }
    }
}
