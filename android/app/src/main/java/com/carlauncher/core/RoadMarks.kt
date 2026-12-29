package com.carlauncher.core

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt

/** Live state of a Saher average-speed section. */
data class AvgState(
    val avg: Int, val limit: Int, val km: Double,
    val leftM: Int? = null,       // metres to the end; null while the user is still marking the section
    val keep: Int? = null,        // over the limit: the speed that brings the average back by the end (null = not needed)
    val done: Boolean = false,    // just left the section: final result, shown for a few seconds
) { val over get() = avg > limit }

/** What the user marked on the road: cameras, speed bumps and average-speed sections, plus the live average inside a section. */
class RoadMarks(private val db: UserDb) {
    var marks by mutableStateOf<List<Mark>>(emptyList()); private set
    var zones by mutableStateOf<List<Zone>>(emptyList()); private set
    @Volatile var avg: AvgState? = null; private set

    private class Run(val zone: Zone?, val la: Double, val lo: Double, var hdg: Float, val t0: Long, val limit: Int) { var km = 0.0; var near = 1e9; var aimed = false }
    private var run: Run? = null
    private var doneAt = 0L; private var lastEnd = 0L; private var lastZone = -1L

    fun load() { runCatching { marks = db.marks(); zones = db.zones() } }

    fun add(bump: Boolean, lat: Double, lon: Double, hdg: Float?, limit: Int?) { runCatching { db.addMark(Mark(0, bump, lat, lon, hdg, limit)); marks = db.marks() } }
    fun delete(m: Mark) { runCatching { db.deleteMark(m.id); marks = db.marks() } }
    fun delete(z: Zone) { runCatching { db.deleteZone(z.id); zones = db.zones() } }
    fun setLimit(z: Zone, v: Int) { runCatching { db.setZoneLimit(z.id, v.coerceIn(30, 160)); zones = db.zones() } }

    // ---------------------------------------------------------------- average speed
    val measuring get() = run != null
    @Synchronized fun startZone(t: Long, lat: Double, lon: Double, hdg: Float, limit: Int) { run = Run(null, lat, lon, hdg, t, limit); avg = AvgState(0, limit, 0.0) }

    /** The user passed the end sign: keep the section, so it runs by itself next time. False when nothing was being measured. */
    @Synchronized fun endZone(t: Long, lat: Double, lon: Double): Boolean {
        val r = run ?: return false
        if (r.zone == null && r.km >= 0.3) runCatching { val id = db.addZone(Zone(0, r.la, r.lo, r.hdg, lat, lon, r.limit, r.km)); lastZone = id; zones = db.zones() }
        finish(r, t); return true
    }
    @Synchronized fun cancel() { run = null; avg = null }

    private fun finish(r: Run, t: Long) { avg = AvgState(speed(r, t), r.limit, r.km, done = true); doneAt = t; lastEnd = t; r.zone?.let { lastZone = it.id }; run = null }
    private fun speed(r: Run, t: Long) = (t - r.t0).let { ms -> if (ms < 1000) 0 else (r.km / (ms / 3_600_000.0)).roundToInt() }

    /** One GPS fix ([t] = steady ms). */
    @Synchronized fun onFix(t: Long, lat: Double, lon: Double, v: Float, hdg: Float, km: Double) {
        val r = run
        if (r == null) {
            if (avg?.done == true && t - doneAt > 12_000) avg = null
            if (v > 20) zones.firstOrNull { z -> (z.id != lastZone || t - lastEnd > 60_000) && Astro.distanceM(lat, lon, z.la1, z.lo1) < 60 && Astro.angleDiff(hdg.toDouble(), z.heading.toDouble()) < 50 }
                ?.let { run = Run(it, lat, lon, hdg, t, it.limit); avg = AvgState(v.roundToInt(), it.limit, 0.0, (it.km * 1000).roundToInt()) }
            return
        }
        r.km += km
        val z = r.zone
        if (z == null) {
            // the direction comes from the first metres driven: the heading at the press itself may be missing or stale
            if (!r.aimed && r.km > 0.06) { r.hdg = Astro.bearing(r.la, r.lo, lat, lon).toFloat(); r.aimed = true }
            if (r.km > 150 || t - r.t0 > 3 * 3_600_000L) { cancel(); return }     // the end was never marked
            avg = AvgState(speed(r, t), r.limit, r.km); return
        }
        // End: within 60 m of it, or the closest point is already behind us (a fix can be 40 m apart at speed).
        val d = Astro.distanceM(lat, lon, z.la2, z.lo2)
        if (r.km > z.km * 0.8 && (d < 25 || r.near < 80 && d > r.near)) { finish(r, t); return }
        r.near = minOf(r.near, d)
        if (r.km > z.km * 1.15 + 0.5) { cancel(); return }      // turned off before the end
        val a = speed(r, t); val left = (z.km - r.km).coerceAtLeast(0.0)
        val hLeft = z.km / z.limit - (t - r.t0) / 3_600_000.0     // time budget left if the average is to end at the limit
        val keep = if (a <= z.limit || left < 0.05) null else if (hLeft <= 0) 0 else (left / hLeft).toInt() / 5 * 5
        avg = AvgState(a, z.limit, r.km, (left * 1000).roundToInt(), keep)
    }

    /** Nearest mark ahead: cameras from 900 m (same driving direction), bumps from 250 m (either direction). */
    fun ahead(lat: Double, lon: Double, hdg: Double): CameraAlert? {
        var best: CameraAlert? = null
        for (m in marks) {
            if (kotlin.math.abs(m.lat - lat) > 0.01 || kotlin.math.abs(m.lon - lon) > 0.012) continue
            val d = Astro.distanceM(lat, lon, m.lat, m.lon)
            if (d < 8 || d > (if (m.bump) 250 else 900) || d >= (best?.meters ?: 9999)) continue
            if (Astro.angleDiff(Astro.bearing(lat, lon, m.lat, m.lon), hdg) > 30) continue
            if (!m.bump && m.heading != null && Astro.angleDiff(m.heading.toDouble(), hdg) > 60) continue
            best = CameraAlert(d.roundToInt(), if (m.bump) BUMP_KMH else m.limit, m.bump)
        }
        return best
    }
    companion object { const val BUMP_KMH = 30 }
}
