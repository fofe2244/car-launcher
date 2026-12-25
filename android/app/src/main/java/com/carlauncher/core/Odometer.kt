package com.carlauncher.core

/**
 * Distance from GPS fixes. Works fix by fix, so a busy CPU (CarPlay in front) can delay it but not make it lose distance.
 *  - normal driving: average speed × time between two fixes
 *  - signal lost (tunnel, underpass): straight line between the fixes on each side
 *  - launcher was not running / first minute without a fix: line from where the odometer last stopped to here,
 *    × [ROAD] because roads are not straight. An estimate, and it goes to the odometer only, not the trip.
 */
class Odometer {
    class Step(val km: Double, val sec: Double, val trip: Boolean)

    private var has = false; private var t = 0L; private var la = 0.0; private var lo = 0.0; private var v = 0f
    private var ref: Pair<Double, Double>? = null
    private var cand: Triple<Long, Double, Double>? = null

    /** Where the odometer was last saved (null = unknown, or the user has just typed the reading). */
    fun setReference(p: Pair<Double, Double>?) { ref = p; cand = null }

    fun onFix(tMs: Long, lat: Double, lon: Double, kmh: Float, accM: Float): List<Step> {
        val out = ArrayList<Step>(2)
        // Missed distance since the last session: needs two good fixes that agree, so one wild fix can't add kilometres.
        ref?.let { r ->
            if (accM <= 50f) {
                val c = cand
                if (c != null && plausible(Astro.distanceM(c.second, c.third, lat, lon), tMs - c.first)) {
                    val m = Astro.distanceM(r.first, r.second, c.second, c.third)
                    if (m in 150.0..1_500_000.0) out += Step(m / 1000 * ROAD, 0.0, false)
                    ref = null; cand = null
                } else cand = Triple(tMs, lat, lon)
            }
        }
        val dt = tMs - t
        if (!has) { keep(tMs, lat, lon, kmh); return out }
        if (dt <= 0) return out
        if (dt <= 3000) {
            if (kmh > 0f || v > 0f) out += Step((kmh + v) / 2 / 3600.0 * dt / 1000, dt / 1000.0, true)
        } else {
            if (accM > 50f) return out                // wait for a good fix; the gap is still measured from the last one
            val m = Astro.distanceM(la, lo, lat, lon)
            val short = dt < 600_000
            if (plausible(m, dt) && m >= (if (dt < 60_000) 20.0 else 150.0))
                out += Step(m / 1000 * (if (short) 1.0 else ROAD), if (short) dt / 1000.0 else 0.0, short)
        }
        keep(tMs, lat, lon, kmh)
        return out
    }

    private fun plausible(m: Double, dtMs: Long) = dtMs > 0 && m / (dtMs / 1000.0) < 70   // ≤ 250 km/h
    private fun keep(tMs: Long, lat: Double, lon: Double, kmh: Float) { has = true; t = tMs; la = lat; lo = lon; v = kmh }

    companion object { const val ROAD = 1.25 }
}
