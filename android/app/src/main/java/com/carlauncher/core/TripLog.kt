package com.carlauncher.core

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import java.util.concurrent.Executors

/**
 * Splits driving into trips by itself: a trip starts when the car moves and ends after [GAP] without moving
 * (a fuel stop with the ignition off stays one trip). Everything runs on one background thread, and unsaved
 * data is never older than ~10 s because the unit loses power with the ignition.
 */
class TripLog(private val db: UserDb) {
    private val io = Executors.newSingleThreadExecutor { r -> Thread(r, "trips").apply { priority = Thread.MIN_PRIORITY } }
    /** Goes up when the saved list changes, so an open screen reloads. */
    var rev by mutableIntStateOf(0); private set
    /** The trip in progress (also shown live). */
    @Volatile var current: Trip? = null; private set

    private val buf = ArrayList<TripPoint>()
    private var last: TripPoint? = null; private var lastHdg = 0f
    private var savedAt = 0L; private var moving = false
    private var brakeAt = 0L; private var launchAt = 0L; private var turnAt = 0L

    init { io.execute { runCatching { val now = Clock.now(); if (!Clock.wrong) db.prune(now - 366L * 86_400_000); current = db.trips(1).firstOrNull() } } }

    /** One GPS fix. [t] = steady time since boot, [utc] = real time, [km]/[sec] = distance and time since the previous fix. */
    fun onFix(t: Long, utc: Long, lat: Double, lon: Double, v: Float, hdg: Float, gLong: Float, gLat: Float, km: Double, sec: Double, limit: Int?, margin: Int) {
        io.execute { runCatching { step(t, utc, lat, lon, v, hdg, gLong, gLat, km, sec, limit, margin) } }
    }

    private fun step(t: Long, utc: Long, lat: Double, lon: Double, v: Float, hdg: Float, gLong: Float, gLat: Float, km: Double, sec: Double, limit: Int?, margin: Int) {
        var c = current
        if (v < 5f) {   // standing (or GPS drift while parked)
            if (moving) { moving = false; if (c != null) flush(c, t) }
            return
        }
        if (c == null || utc - c.end > GAP || utc < c.start) {
            if (c != null && c.km < MIN_KM) db.deleteTrip(c.id)     // moved within a car park
            c = Trip(start = utc, end = utc, la1 = lat, lo1 = lon, la2 = lat, lo2 = lon)
            c = c.copy(id = db.insertTrip(c)); buf.clear(); last = null; savedAt = t
        }
        moving = true
        var b = c.brakes; var a = c.launches; var r = c.turns
        if (v > 12f || gLong < 0) {
            if (gLong < -Score.BRAKE_G && gLong > -MAX_G && t - brakeAt > EVENT) { b++; brakeAt = t }
            if (gLong > Score.LAUNCH_G && gLong < MAX_G && t - launchAt > EVENT) { a++; launchAt = t }
        }
        if (v > 20f && kotlin.math.abs(gLat) in Score.TURN_G..MAX_G && t - turnAt > EVENT) { r++; turnAt = t }
        c = c.copy(end = utc, km = c.km + km, sec = c.sec + sec, max = maxOf(c.max, v), brakes = b, launches = a, turns = r,
            limitSec = c.limitSec + if (limit != null) sec else 0.0, overSec = c.overSec + if (limit != null && v > limit + margin + 0.5f) sec else 0.0, la2 = lat, lo2 = lon)
        current = c
        val l = last
        val d = if (l == null) 1e9 else Astro.distanceM(l.lat, l.lon, lat, lon)
        if (d >= (if (v > 80) 100 else 45) || d >= 12 && Astro.angleDiff(hdg.toDouble(), lastHdg.toDouble()) > 12) { TripPoint(lat, lon, v).let { buf += it; last = it }; lastHdg = hdg }
        if (t - savedAt > 10_000) flush(c, t)
    }

    private fun flush(c: Trip, t: Long) { db.saveTrip(c, buf); buf.clear(); savedAt = t; rev++ }
    fun save() { io.execute { runCatching { current?.let { if (buf.isNotEmpty()) flush(it, savedAt) } } } }
    fun delete(id: Long) { io.execute { runCatching { db.deleteTrip(id); if (current?.id == id) { current = null; buf.clear() }; rev++ } } }
    fun deleteAll() { io.execute { runCatching { db.deleteAllTrips(); current = null; buf.clear(); rev++ } } }

    // ---------------------------------------------------------------- reading (call off the main thread)
    fun list(): List<Trip> = db.trips(200).filter { it.km >= MIN_KM }
    fun points(id: Long) = db.points(id)
    fun sum(from: Long): TripSum {
        val l = db.trips(5000, from).filter { it.km >= MIN_KM }
        val scored = l.filter { it.score != null }; val km = scored.sumOf { it.km }
        return TripSum(l.size, l.sumOf { it.km }, l.sumOf { it.sec }, l.maxOfOrNull { it.max } ?: 0f, if (km > 0) (scored.sumOf { it.score!! * it.km } / km).toInt() else null)
    }

    companion object { const val GAP = 5 * 60_000L; const val MIN_KM = 0.3; private const val MAX_G = 1.2f /* more than tyres can do: a GPS jump */; private const val EVENT = 4000L }
}
