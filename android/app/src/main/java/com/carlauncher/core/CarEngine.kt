package com.carlauncher.core

import android.annotation.SuppressLint
import android.content.Context
import android.location.GnssStatus
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.location.OnNmeaMessageListener
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.*

data class CarState(
    val speed: Float = 0f,            // km/h, smoothed for display
    val hasFix: Boolean = false,
    val heading: Float = 0f,
    val altitude: Float? = null,      // metres above sea level
    val grade: Float = 0f,            // %
    val gLong: Float = 0f,
    val gLat: Float = 0f,
    val sats: Int = 0,
    val satsInView: Int = 0,
    val lat: Double = 24.7136,
    val lon: Double = 46.6753,
    val tripKm: Double = 0.0,
    val tripSec: Long = 0,
    val tripMax: Float = 0f,
    val odoKm: Double = 0.0,
    val altHist: List<Float> = emptyList(),
    val track: List<DoubleArray> = emptyList(),   // [lat, lon]
    val roadLimit: Int? = null,
    val camera: CameraAlert? = null,
    val avgZone: AvgState? = null,    // inside a Saher average-speed section
    val run0100: Float? = null,
    val last0100: Float? = null,
    val best0100: Float? = null,
    val armed0100: Boolean = false,   // the user pressed "new run": waiting for a full stop + launch
    val day: Astro.Day? = null,
    val now: Long = System.currentTimeMillis(),
    val simulated: Boolean = false,
)

/**
 * Turns GPS (or the demo simulation) into everything the dashboards show.
 * Heavy work (DB lookups) runs on Dispatchers.IO; the 10 Hz loop only does arithmetic.
 */
class CarEngine(private val ctx: Context, private val prefs: Prefs) {
    private val _state = MutableStateFlow(CarState())
    val state: StateFlow<CarState> = _state
    val roads = RoadDb(ctx)
    private val userDb = UserDb(ctx)
    val trips = TripLog(userDb)
    val marks = RoadMarks(userDb)
    /** Last real fix as (lat, lon), or null before the first one since start. */
    val here: Pair<Double, Double>? get() = if (realFix) lat to lon else null
    val headingNow: Float? get() = gpsBearing
    val limitNow: Int? get() = roadLimit
    @Volatile var movedAt = 0L; private set      // steady time of the last real movement
    private val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private var scope: CoroutineScope? = null
    private val main = Handler(Looper.getMainLooper())

    // raw GPS
    @Volatile private var gpsSpeed = 0f
    private val fixSignal = kotlinx.coroutines.channels.Channel<Unit>(kotlinx.coroutines.channels.Channel.CONFLATED)
    @Volatile private var gpsBearing: Float? = null
    @Volatile private var lastFixAt = 0L
    @Volatile private var lat = 24.7136
    @Volatile private var lon = 46.6753
    @Volatile private var mslAlt: Float? = null
    @Volatile private var ellAlt: Float? = null
    @Volatile private var sats = 0
    @Volatile private var inView = 0
    private var prevFix: Location? = null; private var prevAt = 0L

    // integrators
    // distance measured by the GPS listener, waiting for the next tick to add it (guarded by lock)
    private val lock = Any(); private val meter = Odometer()
    private var pendTripKm = 0.0; private var pendSec = 0.0; private var pendOdoKm = 0.0; private var simOdo = 0.0
    private var lastAskAt = 0L; @Volatile private var realFix = false; private var savedOdo = -1.0; private var wasMoving = false
    private var tripKm = 0.0; private var tripSec = 0.0; private var tripMax = 0f; private var odo = 0.0
    private var last0100: Float? = null; private var run: Float? = null; private var best0100: Float? = null
    @Volatile private var armed = false
    private var gLong = 0f; private var gLat = 0f; private var grade = 0f
    private var shownSpeed = 0f; private var shownHeading = 0f
    private val altHist = ArrayList<Float>(); private val track = ArrayList<DoubleArray>()
    private var gradeRefAlt: Float? = null; private var gradeRefKm = 0.0
    private var roadLimit: Int? = null; private var camera: CameraAlert? = null
    private var day: Astro.Day? = null; private var dayKey = -1
    private var ticks = 0L
    private val sim = Simulator()

    init {
        prefs.loadTrip().let { tripKm = it.first; tripSec = it.second.toDouble(); tripMax = it.third }
        odo = prefs.loadOdo(); loadAccRange()
        prefs.lastPos()?.let { lat = it.first; lon = it.second; Clock.fixZone(lat, lon) }
        Clock.lastGood = prefs.lastGoodTime
        meter.setReference(prefs.odoPos()); shownHeading = prefs.heading; _state.value = _state.value.copy(heading = shownHeading)
    }

    /** New 0–100 run: cancels any run in progress; timing starts when the car pulls away from a stop. */
    fun arm0100() { armed = true; run = null }
    fun reset0100() { armed = false; run = null; last0100 = null; best0100 = null; prefs.saveAcc(accF, accT, null, null) }
    private var accF = 0; private var accT = 100
    private fun loadAccRange() { accF = prefs.accFrom; accT = prefs.accTo; last0100 = prefs.loadAccLast(accF, accT); best0100 = prefs.loadAccBest(accF, accT); run = null }

    /** The user types the car's real odometer reading; from then on GPS distance keeps adding to it. */
    fun setOdo(km: Double) {
        synchronized(lock) { odo = km.coerceAtLeast(0.0); pendOdoKm = 0.0; simOdo = 0.0; if (!realFix) prefs.clearOdoPos() }
        meter.setReference(null); save()
    }

    fun resetTrip() { tripKm = 0.0; tripSec = 0.0; tripMax = 0f; save() }

    private fun save() {
        savedOdo = odo
        prefs.saveTrip(tripKm, tripSec.toLong(), tripMax, odo, if (realFix) lat to lon else null, if (Clock.synced) Clock.now() else 0L)
    }

    fun start() {
        if (scope != null) return
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        scope = s
        startGps()
        // 10 Hz heartbeat, but a new GPS fix wakes the loop at once so the speed shows the same instant it arrives.
        s.launch {
            var last = android.os.SystemClock.elapsedRealtime()
            while (isActive) {
                kotlinx.coroutines.withTimeoutOrNull(100) { fixSignal.receive() }
                val now = android.os.SystemClock.elapsedRealtime()
                tick(((now - last) / 1000f).coerceIn(0.001f, 0.5f)); last = now
            }
        }
        s.launch(Dispatchers.IO) {
            marks.load()
            var seen = 0L
            while (isActive) {
                if (!prefs.simulate && lastFixAt != seen && android.os.SystemClock.elapsedRealtime() - lastFixAt < 5000) {
                    seen = lastFixAt   // one lookup per new position
                    val h = if (shownSpeed > 8) shownHeading.toDouble() else null
                    roadLimit = runCatching { roads.limitAt(lat, lon, h) }.getOrNull()
                    camera = if (prefs.cameraAlerts && h != null) runCatching { listOfNotNull(roads.cameraAhead(lat, lon, h), marks.ahead(lat, lon, h)).minByOrNull { it.meters } }.getOrNull() else null
                }
                // Fixes stopped although we had some (a system clock jump can make Android stop delivering them): ask again.
                val el = android.os.SystemClock.elapsedRealtime()
                if (!prefs.simulate && lastFixAt > 0 && el - lastFixAt > 20_000 && el - lastAskAt > 60_000) { lastAskAt = el; stopGps(); startGps() }
                delay(500)
            }
        }
    }

    fun stop() {
        scope?.cancel(); scope = null
        stopGps(); save(); trips.save()
    }

    // ---------------------------------------------------------------- GPS
    private var prevBrg: Float? = null; private var anchor: Location? = null; private var moved: Float? = null
    /** The receiver's own bearing. Some receivers send none (or a constant 0): then the direction between positions ≥ 10 m apart. */
    private fun course(l: Location): Float? {
        val a = anchor
        if (a == null) anchor = l
        else { val d = Astro.distanceM(a.latitude, a.longitude, l.latitude, l.longitude); if (d >= 10) { moved = if (d < 300) Astro.bearing(a.latitude, a.longitude, l.latitude, l.longitude).toFloat() else null; anchor = l } }
        return if (l.hasBearing() && l.bearing != 0f) l.bearing else moved ?: if (l.hasBearing()) l.bearing else null
    }
    private val locListener = object : LocationListener {
        override fun onLocationChanged(l: Location) {
            val now = android.os.SystemClock.elapsedRealtime()
            val at = (l.elapsedRealtimeNanos / 1_000_000).let { if (now - it in 0..10_000) it else now }   // some GPS drivers fill this in wrongly
            Clock.onFix(l.time, at); Clock.fixZone(l.latitude, l.longitude)
            val p = prevFix
            val v = if (l.hasSpeed()) l.speed * 3.6f else 0f
            val brg = course(l); val pb = prevBrg; prevBrg = brg
            if (p != null) {
                // time between the measurements themselves (GPS time); arrival times jitter and would distort G
                val dt = (l.time - p.time).let { if (it in 50..3000) it else at - prevAt } / 1000f
                if (dt in 0.05f..3f) {
                    // A 1 Hz receiver shows each G reading as is; only fast receivers (noisier per fix) get ~0.3 s of averaging.
                    val k = (dt / 0.3f).coerceIn(0.2f, 1f)
                    val dv = (v - gpsSpeed) / 3.6f / dt
                    gLong += (dv / 9.81f - gLong) * k
                    if (brg != null && pb != null && v > 8) {
                        var dTh = brg - pb; if (dTh > 180) dTh -= 360; if (dTh < -180) dTh += 360
                        val lat = (v / 3.6f) * (dTh * PI.toFloat() / 180f) / dt / 9.81f
                        gLat += (lat - gLat) * k
                    } else gLat *= 1 - k
                }
            }
            gpsSpeed = if (v < 2f) 0f else v
            val steps = meter.onFix(at, l.latitude, l.longitude, gpsSpeed, if (l.hasAccuracy()) l.accuracy else 20f)
            synchronized(lock) { for (st in steps) { pendOdoKm += st.km; if (st.trip) { pendTripKm += st.km; pendSec += st.sec } } }
            if (brg != null && v > 5) { gpsBearing = brg; prefs.heading = brg }
            if (l.hasAltitude()) ellAlt = l.altitude.toFloat()
            if (!prefs.simulate) {
                val km = steps.sumOf { if (it.trip) it.km else 0.0 }; val hd = gpsBearing ?: 0f
                if (gpsSpeed >= 5f) movedAt = now
                marks.onFix(at, l.latitude, l.longitude, gpsSpeed, hd, km)
                if (prefs.tripLog && !Clock.wrong) trips.onFix(at, Clock.now(), l.latitude, l.longitude, gpsSpeed, hd, gLong, gLat, km, steps.sumOf { if (it.trip) it.sec else 0.0 }, roadLimit, prefs.margin)
            }
            lat = l.latitude; lon = l.longitude; lastFixAt = now; prevFix = l; prevAt = at; realFix = true
            fixSignal.trySend(Unit)
        }
        @Deprecated("old API") override fun onStatusChanged(p: String?, s: Int, e: Bundle?) {}
        override fun onProviderEnabled(p: String) {}
        override fun onProviderDisabled(p: String) {}
    }

    private val gnssCb by lazy {
        if (Build.VERSION.SDK_INT >= 24) object : GnssStatus.Callback() {
            override fun onSatelliteStatusChanged(st: GnssStatus) {
                var u = 0
                for (i in 0 until st.satelliteCount) if (st.usedInFix(i)) u++
                sats = u; inView = st.satelliteCount
            }
        } else null
    }

    private val nmea by lazy {
        if (Build.VERSION.SDK_INT >= 24) OnNmeaMessageListener { msg, _ ->
            if (msg.length > 6 && msg.substring(3, 6) == "GGA") {
                val f = msg.split(',')
                if (f.size > 9) f[9].toFloatOrNull()?.let { mslAlt = it }
                if (Build.VERSION.SDK_INT < 24 && f.size > 7) f[7].toIntOrNull()?.let { sats = it }
            }
        } else null
    }

    @SuppressLint("MissingPermission")
    private fun startGps() {
        main.post {
            try {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 0L, 0f, locListener, Looper.getMainLooper())
                if (Build.VERSION.SDK_INT >= 24) {
                    gnssCb?.let { lm.registerGnssStatusCallback(it as GnssStatus.Callback, main) }
                    nmea?.let { lm.addNmeaListener(it as OnNmeaMessageListener, main) }
                }
            } catch (_: SecurityException) { } catch (_: Throwable) { }
        }
    }

    private fun stopGps() {
        main.post {
            try {
                lm.removeUpdates(locListener)
                if (Build.VERSION.SDK_INT >= 24) {
                    gnssCb?.let { lm.unregisterGnssStatusCallback(it as GnssStatus.Callback) }
                    nmea?.let { lm.removeNmeaListener(it as OnNmeaMessageListener) }
                }
            } catch (_: Throwable) { }
        }
    }

    fun onPermissionGranted() { if (scope != null) startGps() }

    // ---------------------------------------------------------------- 10 Hz loop
    private fun tick(dt: Float) {
        val now = Clock.now()
        val simOn = prefs.simulate
        val fix: Boolean
        var target: Float
        if (simOn) {
            sim.step(dt)
            target = sim.v; fix = true
            gLong = sim.gl; gLat = sim.gt
            shownHeading = sim.hdg
            roadLimit = sim.limit
            camera = sim.camera()
            sats = 12; inView = 18
            mslAlt = sim.alt
        } else {
            fix = lastFixAt > 0 && android.os.SystemClock.elapsedRealtime() - lastFixAt < 3000
            target = if (fix) gpsSpeed else 0f
            gpsBearing?.let { shownHeading = (it + 360) % 360 }   // instant, like the speed; the UI only glides the needle
            if (!fix) { gLong *= 0.9f; gLat *= 0.9f }
        }
        val prev = shownSpeed
        shownSpeed = target   // instant: no smoothing lag on the speed
        if (shownSpeed < 0.3f) shownSpeed = 0f
        val v = shownSpeed

        // trip
        synchronized(lock) {
            odo += pendOdoKm; tripKm += pendTripKm; tripSec += pendSec
            pendOdoKm = 0.0; pendTripKm = 0.0; pendSec = 0.0
        }
        if (simOn && v > 2) {   // the demo drive must never change the car's real odometer
            val km = v / 3600.0 * dt
            tripKm += km; simOdo += km; tripSec += dt
        } else if (!simOn) simOdo = 0.0
        if (v > 2) tripMax = max(tripMax, v)
        // acceleration timer over the user's range (accF → accT km/h); crossing times are interpolated inside the tick
        if (prefs.accFrom != accF || prefs.accTo != accT) loadAccRange()
        val startAt = if (accF == 0) 0.5f else accF.toFloat()
        if (run == null && prev < startAt && v >= startAt && v > prev) {
            run = dt * (v - startAt) / (v - prev)            // time already spent past the start speed
        } else run?.let { r ->
            val nr = r + dt
            run = when {
                v >= accT -> {
                    val fin = nr - dt * (v - accT) / (v - prev).coerceAtLeast(0.01f)
                    last0100 = fin; armed = false
                    if (best0100 == null || fin < best0100!!) best0100 = fin
                    prefs.saveAcc(accF, accT, last0100, best0100); null
                }
                v < startAt - (if (accF == 0) 0f else 3f) -> null   // stopped or dropped back below the start speed
                else -> nr
            }
        }

        val alt = mslAlt ?: ellAlt
        // grade: Δalt / Δdistance over ≥ 40 m
        if (alt != null) {
            val ref = gradeRefAlt
            if (ref == null) { gradeRefAlt = alt; gradeRefKm = tripKm }
            else {
                val dkm = tripKm - gradeRefKm
                if (dkm >= 0.04) {
                    val g = ((alt - ref) / (dkm * 1000)).toFloat() * 100
                    grade = grade * 0.7f + g.coerceIn(-25f, 25f) * 0.3f
                    gradeRefAlt = alt; gradeRefKm = tripKm
                }
            }
        }
        ticks++
        if (ticks % 50 == 0L && alt != null) { altHist += alt; if (altHist.size > 50) altHist.removeAt(0) }
        val curLat = if (simOn) sim.lat else lat
        val curLon = if (simOn) sim.lon else lon
        if (ticks % 10 == 0L && (fix || simOn)) {
            val last = track.lastOrNull()
            if (last == null || Astro.distanceM(last[0], last[1], curLat, curLon) > 15) {
                track += doubleArrayOf(curLat, curLon); if (track.size > 400) track.removeAt(0)
            }
        }
        // The unit loses power with the ignition, without warning: save on every stop, every 100 m, and once a minute.
        val moving = v > 2
        if (wasMoving && !moving && !simOn && realFix && !Clock.wrong) prefs.savePark(lat, lon, now)
        if ((wasMoving && !moving) || abs(odo - savedOdo) >= 0.1 || ticks % 600 == 0L) save()
        wasMoving = moving

        val cal = Clock.cal()
        val key = (cal.get(java.util.Calendar.DAY_OF_YEAR) * 1000 + (curLat * 10).toInt()) * 100 + cal.get(java.util.Calendar.ZONE_OFFSET) / 900_000
        if (key != dayKey) { day = Astro.day(curLat, curLon, cal); dayKey = key }

        // Snap tiny values to zero so a parked car produces identical states:
        // MutableStateFlow drops equal values, so nothing recomposes or redraws until something really changes.
        if (abs(gLong) < 0.01f) gLong = 0f
        if (abs(gLat) < 0.01f) gLat = 0f
        if (abs(grade) < 0.05f) grade = 0f
        _state.value = CarState(
            speed = v, hasFix = fix, heading = shownHeading, altitude = alt, grade = grade,
            gLong = gLong, gLat = gLat, sats = sats, satsInView = inView, lat = curLat, lon = curLon,
            tripKm = tripKm, tripSec = tripSec.toLong(), tripMax = tripMax, odoKm = odo + simOdo,
            altHist = if (ticks % 50 == 0L || _state.value.altHist.isEmpty()) altHist.toList() else _state.value.altHist,
            track = if (ticks % 10 == 0L || _state.value.track.isEmpty()) track.toList() else _state.value.track,
            roadLimit = roadLimit, camera = camera, avgZone = if (simOn) null else marks.avg, run0100 = run, last0100 = last0100, best0100 = best0100, armed0100 = armed,
            day = day, now = now - now % 60_000, simulated = simOn,   // minute resolution is enough for the clock
        )
    }
}

/** The same demo drive as the design prototypes: city then highway, with a camera every 1.6 km. */
class Simulator {
    private val plan = listOf(
        floatArrayOf(3f, 0f, 0f, 60f), floatArrayOf(7f, 50f, 0f, 60f), floatArrayOf(5f, 50f, 0f, 60f), floatArrayOf(3f, 25f, 22f, 60f),
        floatArrayOf(6f, 60f, 0f, 70f), floatArrayOf(5f, 0f, 0f, 70f), floatArrayOf(3f, 0f, 0f, 70f), floatArrayOf(7f, 45f, 0f, 50f),
        floatArrayOf(3f, 20f, -24f, 50f), floatArrayOf(6f, 55f, 0f, 70f), floatArrayOf(5f, 0f, 0f, 70f),
        floatArrayOf(3f, 0f, 0f, 80f), floatArrayOf(12f, 100f, 0f, 120f), floatArrayOf(8f, 118f, 0f, 120f), floatArrayOf(7f, 136f, 0f, 120f),
        floatArrayOf(6f, 112f, 3f, 120f), floatArrayOf(8f, 120f, 0f, 120f), floatArrayOf(5f, 80f, -5f, 80f), floatArrayOf(6f, 0f, 0f, 80f),
    )
    private val total = plan.sumOf { it[0].toDouble() }.toFloat()
    private var st = 0f
    var v = 0f; var gl = 0f; var gt = 0f; var hdg = 312f; var dist = 0.0; var limit = 60
    var lat = 24.7136; var lon = 46.6753
    val alt get() = (612 + 18 * sin(dist * 1.3) + 6 * sin(dist * 4.1)).toFloat()

    fun step(dt: Float) {
        st = (st + dt) % total
        var a = 0f; var seg = plan[0]
        for (p in plan) { if (st < a + p[0]) { seg = p; break }; a += p[0] }
        val tgt = seg[1] + if (seg[1] > 0) sin(st * 0.9f) * 1.5f else 0f
        val nv = if (v < tgt) min(tgt, v + 10.8f * dt) else max(tgt, v - 14.4f * dt)
        val acc = (nv - v) / 3.6f / dt
        val turn = if (nv > 5) seg[2] else 0f
        gl = gl * 0.8f + (acc / 9.81f) * 0.2f
        gt = gt * 0.8f + ((nv / 3.6f) * (turn * PI.toFloat() / 180f) / 9.81f) * 0.2f
        hdg = (hdg + turn * dt + 360) % 360
        val dk = nv / 3600.0 * dt
        dist += dk
        lat += dk / 111.0 * cos(hdg * PI / 180); lon += dk / (111.0 * cos(lat * PI / 180)) * sin(hdg * PI / 180)
        v = nv; limit = seg[3].toInt()
    }

    fun camera(): CameraAlert? {
        val m = ((1.6 - dist % 1.6) * 1000).roundToInt()
        return if (m < 700) CameraAlert(m, limit) else null
    }
}
