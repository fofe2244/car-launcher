package com.carlauncher.core

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** One drive. Everything in it is measured from GPS; the user never enters anything. */
data class Trip(
    val id: Long = 0, val start: Long = 0, val end: Long = 0, val km: Double = 0.0, val sec: Double = 0.0, val max: Float = 0f,
    val brakes: Int = 0, val launches: Int = 0, val turns: Int = 0,
    val limitSec: Double = 0.0,   // seconds driven where the road limit is known
    val overSec: Double = 0.0,    // of those, seconds over limit + margin
    val la1: Double = 0.0, val lo1: Double = 0.0, val la2: Double = 0.0, val lo2: Double = 0.0,
) {
    val avg get() = if (sec > 10) km / (sec / 3600) else 0.0
    /** 0–100, or null while the drive is too short to judge. */
    val score: Int? get() = if (km < MIN_SCORE_KM) null else Score.of(km, brakes, launches, turns, limitSec, overSec)
    companion object { const val MIN_SCORE_KM = 1.0 }
}

/**
 * Driving score: starts at 100 and loses points for
 *  - harsh events per 10 km (a hard brake weighs more than a hard launch or a hard corner), at most 60
 *  - the share of time spent over the limit, counted only on roads whose limit is known, at most 40
 */
object Score {
    const val BRAKE_G = 0.35f; const val LAUNCH_G = 0.32f; const val TURN_G = 0.40f
    fun of(km: Double, brakes: Int, launches: Int, turns: Int, limitSec: Double, overSec: Double): Int {
        val per10 = (brakes * 1.0 + launches * 0.7 + turns * 0.7) / maxOf(km, 5.0) * 10
        val harsh = (per10 * 8).coerceAtMost(60.0)
        val over = if (limitSec < 30) 0.0 else (overSec / limitSec * 100).coerceAtMost(40.0)
        return (100 - harsh - over).toInt().coerceIn(0, 100)
    }
}

data class TripPoint(val lat: Double, val lon: Double, val v: Float)
data class TripSum(val count: Int, val km: Double, val sec: Double, val max: Float, val score: Int?)

/** Something the user marked while driving. */
data class Mark(val id: Long, val bump: Boolean, val lat: Double, val lon: Double, val heading: Float?, val limit: Int?)
/** A Saher average-speed section the user marked: entered at 1 (driving towards [heading]), left at 2. */
data class Zone(val id: Long, val la1: Double, val lo1: Double, val heading: Float, val la2: Double, val lo2: Double, val limit: Int, val km: Double)

/** The user's own data (trips, marks, average-speed sections). Stays on this device; kept apart from the shipped road database. */
class UserDb(ctx: Context) : SQLiteOpenHelper(ctx, "user.sqlite", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE trips(id INTEGER PRIMARY KEY AUTOINCREMENT, t1 INTEGER, t2 INTEGER, km REAL, sec REAL, vmax REAL, brakes INTEGER, launches INTEGER, turns INTEGER, limitSec REAL, overSec REAL, la1 REAL, lo1 REAL, la2 REAL, lo2 REAL)")
        db.execSQL("CREATE TABLE points(trip INTEGER, lat REAL, lon REAL, v REAL)")
        db.execSQL("CREATE INDEX points_trip ON points(trip)")
        db.execSQL("CREATE TABLE marks(id INTEGER PRIMARY KEY AUTOINCREMENT, bump INTEGER, lat REAL, lon REAL, heading REAL, maxspeed INTEGER)")
        db.execSQL("CREATE TABLE zones(id INTEGER PRIMARY KEY AUTOINCREMENT, la1 REAL, lo1 REAL, heading REAL, la2 REAL, lo2 REAL, maxspeed INTEGER, km REAL)")
    }
    override fun onUpgrade(db: SQLiteDatabase, o: Int, n: Int) {}

    // ---------------------------------------------------------------- trips
    private fun row(t: Trip) = ContentValues().apply {
        put("t1", t.start); put("t2", t.end); put("km", t.km); put("sec", t.sec); put("vmax", t.max); put("brakes", t.brakes); put("launches", t.launches); put("turns", t.turns)
        put("limitSec", t.limitSec); put("overSec", t.overSec); put("la1", t.la1); put("lo1", t.lo1); put("la2", t.la2); put("lo2", t.lo2)
    }
    private fun trip(c: Cursor) = Trip(c.getLong(0), c.getLong(1), c.getLong(2), c.getDouble(3), c.getDouble(4), c.getFloat(5), c.getInt(6), c.getInt(7), c.getInt(8),
        c.getDouble(9), c.getDouble(10), c.getDouble(11), c.getDouble(12), c.getDouble(13), c.getDouble(14))

    fun insertTrip(t: Trip): Long = writableDatabase.insert("trips", null, row(t))
    fun saveTrip(t: Trip, pts: List<TripPoint>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.update("trips", row(t), "id=?", arrayOf("${t.id}"))
            for (p in pts) db.execSQL("INSERT INTO points VALUES(?,?,?,?)", arrayOf<Any>(t.id, p.lat, p.lon, p.v))
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }
    fun deleteTrip(id: Long) { writableDatabase.run { delete("points", "trip=?", arrayOf("$id")); delete("trips", "id=?", arrayOf("$id")) } }
    fun deleteAllTrips() { writableDatabase.run { delete("points", null, null); delete("trips", null, null) } }
    /** Paths are the bulky part: drop those older than a year, keep the trip rows. */
    fun prune(before: Long) { writableDatabase.execSQL("DELETE FROM points WHERE trip IN (SELECT id FROM trips WHERE t2 < $before)") }

    fun trips(limit: Int, from: Long = 0): List<Trip> = readableDatabase.rawQuery("SELECT * FROM trips WHERE t1>=? ORDER BY t1 DESC LIMIT $limit", arrayOf("$from")).use { c -> List(c.count) { c.moveToNext(); trip(c) } }
    fun points(id: Long): List<TripPoint> = readableDatabase.rawQuery("SELECT lat,lon,v FROM points WHERE trip=? ORDER BY rowid", arrayOf("$id")).use { c -> List(c.count) { c.moveToNext(); TripPoint(c.getDouble(0), c.getDouble(1), c.getFloat(2)) } }

    // ---------------------------------------------------------------- marks + zones
    fun marks(): List<Mark> = readableDatabase.rawQuery("SELECT id,bump,lat,lon,heading,maxspeed FROM marks ORDER BY id DESC", null).use { c ->
        List(c.count) { c.moveToNext(); Mark(c.getLong(0), c.getInt(1) == 1, c.getDouble(2), c.getDouble(3), if (c.isNull(4)) null else c.getFloat(4), if (c.isNull(5)) null else c.getInt(5)) } }
    fun addMark(m: Mark): Long = writableDatabase.insert("marks", null, ContentValues().apply { put("bump", if (m.bump) 1 else 0); put("lat", m.lat); put("lon", m.lon); put("heading", m.heading); put("maxspeed", m.limit) })
    fun deleteMark(id: Long) { writableDatabase.delete("marks", "id=?", arrayOf("$id")) }

    fun zones(): List<Zone> = readableDatabase.rawQuery("SELECT * FROM zones ORDER BY id DESC", null).use { c ->
        List(c.count) { c.moveToNext(); Zone(c.getLong(0), c.getDouble(1), c.getDouble(2), c.getFloat(3), c.getDouble(4), c.getDouble(5), c.getInt(6), c.getDouble(7)) } }
    fun addZone(z: Zone): Long = writableDatabase.insert("zones", null, ContentValues().apply { put("la1", z.la1); put("lo1", z.lo1); put("heading", z.heading); put("la2", z.la2); put("lo2", z.lo2); put("maxspeed", z.limit); put("km", z.km) })
    fun setZoneLimit(id: Long, limit: Int) { writableDatabase.update("zones", ContentValues().apply { put("maxspeed", limit) }, "id=?", arrayOf("$id")) }
    fun deleteZone(id: Long) { writableDatabase.delete("zones", "id=?", arrayOf("$id")) }
}
