package com.carlauncher.ui

import com.carlauncher.core.Maint

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.carlauncher.core.Astro
import com.carlauncher.core.Brightness
import com.carlauncher.core.CarState
import com.carlauncher.core.Clock
import com.carlauncher.core.Prefs
import java.util.Calendar
import kotlin.math.roundToInt

/**
 * 60 FPS values (speed, heading, G) gliding between the engine's 10 Hz updates.
 * Read them only inside draw code: then only the gauges redraw each frame, nothing recomposes.
 */
object Live {
    var speedS: androidx.compose.runtime.State<Float> = androidx.compose.runtime.mutableFloatStateOf(0f)
    var headingS: androidx.compose.runtime.State<Float> = androidx.compose.runtime.mutableFloatStateOf(0f)
    var gLongS: androidx.compose.runtime.State<Float> = androidx.compose.runtime.mutableFloatStateOf(0f)
    var gLatS: androidx.compose.runtime.State<Float> = androidx.compose.runtime.mutableFloatStateOf(0f)
    val speed get() = speedS.value
    val heading get() = ((headingS.value % 360) + 360) % 360
    val gLong get() = gLongS.value
    val gLat get() = gLatS.value
    fun qRel(qibla: Double): Float = (((qibla - heading) % 360 + 540) % 360 - 180).toFloat()
}

enum class Sheet { NONE, APPS, SETTINGS, MUSIC, PICK_CARPLAY, PICK_MAPS, PICK_RADIO, ACCEL, OIL, HUB, MARK }

data class NowPlaying(val title: String?, val artist: String?, val playing: Boolean, val position: Float, val radio: com.carlauncher.core.Tuned? = null)

/** UI-side controller: the actions the dashboards trigger, plus brightness + sheet state. */
class Ctl(
    val prefs: Prefs,
    val openMaps: () -> Unit,
    val openCarplay: () -> Unit,
    val openPhone: () -> Unit,
    val resetTrip: () -> Unit,
    val arm0100: () -> Unit,
    val reset0100: () -> Unit,
    val media: (String) -> Unit,              // "play", "next", "prev"
    val launchPkg: (String) -> Unit,
    val system: (String) -> Unit,             // "home", "write", "notif", "diag", "perm"
) {
    var sheet by mutableStateOf(Sheet.NONE)
    var hubTab by mutableStateOf(0)               // trips, parked, nearby, my marks
    var radios by mutableStateOf<List<AppEntry>>(emptyList())   // radio screens found on this unit (pkg holds package/activity)
    var nearMosque by mutableStateOf(false)
    var markSpot: MarkSpot? = null; private set
    /** Freeze the position now, then let the user say what is here. */
    fun openMark() {
        val e = com.carlauncher.core.Core.engine
        markSpot = e.here?.let { (la, lo) -> MarkSpot(la, lo, e.headingNow, e.limitNow, android.os.SystemClock.elapsedRealtime()) }
        sheet = Sheet.MARK
    }
    var level by mutableFloatStateOf(1f)          // brightness currently applied 0..1
    var autoPhase by mutableStateOf(Brightness.Phase.DAY)
    var overridePhaseStart by mutableStateOf(-1)  // manual slider pauses auto until the next phase
    var nowPlaying by mutableStateOf(NowPlaying(null, null, false, 0f))
    var notifAllowed by mutableStateOf(false)
    var overlayAllowed by mutableStateOf(true)
    var bgAllowed by mutableStateOf(true)      // location "all the time": needed to record when CarPlay opens first
    var battAllowed by mutableStateOf(true)

    val autoActive get() = prefs.autoBright && overridePhaseStart < 0

    fun setManual(v: Float) {
        level = v
        prefs.setManualBrightness(v)
        if (prefs.autoBright) overridePhaseStart = currentAuto().phaseStart
    }

    fun toggleAuto() {
        if (prefs.autoBright && overridePhaseStart >= 0) { overridePhaseStart = -1; return }
        prefs.setAutoBrightOn(!prefs.autoBright); overridePhaseStart = -1
    }

    var day: Astro.Day? = null
    fun currentAuto(): Brightness.Auto {
        val c = Clock.cal()
        return Brightness.auto(day, c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE) + c.get(Calendar.SECOND) / 60f)
    }

    /** Called about once a second by the activity; returns the level to apply. */
    fun updateBrightness(): Float {
        val a = currentAuto()
        autoPhase = a.phase
        if (overridePhaseStart >= 0 && a.phaseStart != overridePhaseStart) overridePhaseStart = -1
        level = if (autoActive) a.level else if (prefs.autoBright) level else prefs.manualBright
        return level
    }
}

/** Everything the dashboards print, derived once per frame from CarState. */
class View(val s: CarState, val p: Prefs, val t: Str) {
    val speed = s.speed.roundToInt()
    val limit = s.roadLimit ?: p.fallbackLimit
    val limitFromMap = s.roadLimit != null
    val over = s.speed > limit + p.margin + 0.5f
    val hdg = s.heading.roundToInt() % 360
    val hdgName = t.compass(s.heading)
    val qibla = Astro.qibla(s.lat, s.lon)
    val qRelDeg: Float = (((qibla - s.heading) % 360 + 540) % 360 - 180).toFloat()
    val qRel = when { kotlin.math.abs(qRelDeg) < 8 -> t.ahead; qRelDeg < 0 -> "${t.left} ${(-qRelDeg).roundToInt()}°"; else -> "${t.right} ${qRelDeg.roundToInt()}°" }
    val alt = s.altitude?.roundToInt()?.toString() ?: "--"
    val grade = s.grade.roundToInt()
    val gradeTxt = (if (grade > 0) "↑ " else if (grade < 0) "↓ " else "") + kotlin.math.abs(grade) + "%"
    val gTot = kotlin.math.sqrt(s.gLong * s.gLong + s.gLat * s.gLat)
    fun f2(x: Float) = String.format(java.util.Locale.US, "%.2f", x)
    fun f1(x: Double) = String.format(java.util.Locale.US, "%.1f", x)
    val dist = if (s.tripKm < 100) String.format(java.util.Locale.US, "%.2f", s.tripKm) else f1(s.tripKm)   // moves every 10 m
    val dur = "${s.tripSec / 3600}:${(s.tripSec / 60 % 60).toString().padStart(2, '0')}"
    val avg = if (s.tripSec > 30) (s.tripKm / (s.tripSec / 3600.0)).roundToInt().toString() else "--"
    val vmax = s.tripMax.roundToInt().toString()
    val odo = String.format(java.util.Locale.US, "%,d", s.odoKm.toLong())

    private val cal = Calendar.getInstance().apply { timeInMillis = s.now }
    private val minute = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    /** Shows dashes while the unit's clock is known to be wrong (until the first GPS fix brings the real time). */
    val clock: String = if (Clock.wrong) "--:--" else run { val h = cal.get(Calendar.HOUR).let { if (it == 0) 12 else it }; "$h:${cal.get(Calendar.MINUTE).toString().padStart(2, '0')}" }
    val ampm = if (Clock.wrong) "" else if (cal.get(Calendar.AM_PM) == 0) t.am else t.pm
    val date = if (Clock.wrong) t.clockWait else "${t.days[cal.get(Calendar.DAY_OF_WEEK) - 1]} ${cal.get(Calendar.DAY_OF_MONTH)} ${t.months[cal.get(Calendar.MONTH)]}"
    val hijri: String = if (Clock.wrong) "" else Astro.hijri(cal)?.let { (d, m, y) -> if (t.ar) "$d ${Astro.hijriAr[m - 1]} ${y}هـ" else "$d ${Astro.hijriEn[m - 1]} $y AH" } ?: ""
    fun hm(mins: Int): String { val m = ((mins % 1440) + 1440) % 1440; val h = (m / 60) % 12; return "${if (h == 0) 12 else h}:${(m % 60).toString().padStart(2, '0')}" }
    val prayerTimes: List<Int> = s.day?.prayers() ?: listOf(312, 715, 895, 1035, 1125)
    val nextIdx = prayerTimes.indexOfFirst { it > minute }.let { if (it < 0) 0 else it }
    val prName = t.prayers[nextIdx]
    val prTime = hm(prayerTimes[nextIdx])
    val prIn: String = if (Clock.wrong) "--" else run {
        var d = prayerTimes[nextIdx] - minute; if (d < 0) d += 1440
        if (d >= 60) "${d / 60}:${(d % 60).toString().padStart(2, '0')}" else "$d ${t.minW}"
    }
    val satsTxt = if (s.hasFix) "${s.sats} ${t.sats}" else t.noFix
    /** km left until the next oil change (negative = overdue), or null when no last change is recorded. */
    val oilLeft: Int? = if (p.oilLast >= 0) (p.oilLast + p.oilInterval - s.odoKm).roundToInt() else null
    val oilDue = oilLeft != null && oilLeft <= 500
    /** Everything due for maintenance (oil included); empty when the user turned maintenance alerts off. */
    val maintDue: List<String> = if (p.maintAlerts) { p.maintRev; Maint.dueNames(p, s.odoKm, t.ar) } else emptyList()
    val accLabel = "${p.accFrom}–${p.accTo}"
    val run0100 = s.run0100?.let { String.format(java.util.Locale.US, "%.1f", it) } ?: "--"
    val last0100 = s.last0100?.let { String.format(java.util.Locale.US, "%.1f", it) } ?: "--"
    val best0100 = s.best0100?.let { String.format(java.util.Locale.US, "%.1f", it) } ?: "--"
}
