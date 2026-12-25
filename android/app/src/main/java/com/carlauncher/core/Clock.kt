package com.carlauncher.core

import java.util.Calendar
import java.util.TimeZone

/**
 * The right time even when the head unit's own clock is wrong. Many units lose their clock when the car is switched off
 * and only correct it once they are online. Satellites carry exact time, so after the first GPS fix we trust that instead.
 * (Apps are not allowed to change the system clock, so this only fixes what the launcher shows.)
 */
object Clock {
    /** GPS time minus time-since-boot; steady even if the system clock jumps. 0 = no fix yet. */
    @Volatile private var base = 0L
    /** Latest moment known to be true (from an earlier drive): a system clock earlier than this is certainly wrong. */
    @Volatile var lastGood = 0L
    private const val FLOOR = 1_798_000_000_000L   // Dec 2026: rejects receivers with the GPS week-rollover bug

    val synced get() = base != 0L
    val wrong get() = !synced && System.currentTimeMillis() < maxOf(lastGood - 60_000, FLOOR)
    fun now(): Long = if (base != 0L) base + android.os.SystemClock.elapsedRealtime() else System.currentTimeMillis()
    fun cal(): Calendar = Calendar.getInstance().apply { timeInMillis = now() }

    fun onFix(utc: Long, elapsedMs: Long) {
        if (utc < FLOOR) return
        val b = utc - elapsedMs
        if (kotlin.math.abs(b - base) > 700) base = b
    }

    /** Head units are often left on China time. Inside Saudi Arabia (and its +3 neighbours) use +3 whatever the unit says. */
    fun fixZone(lat: Double, lon: Double) {
        val inside = lat in 16.4..32.2 && lon in (if (lat > 28) 36.0 else 34.9)..51.5
        if (inside && TimeZone.getDefault().getOffset(now()) != 3 * 3_600_000) TimeZone.setDefault(TimeZone.getTimeZone("Asia/Riyadh"))
    }
}
