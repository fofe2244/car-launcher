package com.carlauncher.core

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.File
import kotlin.math.*

/** Something to slow down for: a speed camera, or a speed bump the user marked. */
data class CameraAlert(val meters: Int, val limit: Int?, val bump: Boolean = false)
/** A fuel station or mosque. [name] is null when the map only knows that it exists. */
data class Place(val name: String?, val nameEn: String?, val lat: Double, val lon: Double, val meters: Int, val bearing: Double)

/**
 * Offline speed limits + speed cameras (OpenStreetMap, ODbL), shipped as assets/roads.sqlite.
 * All queries run off the main thread (the engine calls them from Dispatchers.IO).
 */
class RoadDb(private val ctx: Context) {
    private var db: SQLiteDatabase? = null
    private val dbVersion = 2

    @Synchronized private fun open(): SQLiteDatabase? {
        db?.let { return it }
        return try {
            val f = File(ctx.filesDir, "roads_v$dbVersion.sqlite")
            if (!f.exists() || f.length() < 1000) {
                val tmp = File(ctx.filesDir, "roads.tmp")
                ctx.assets.open("roads.sqlite").use { inp -> tmp.outputStream().use { inp.copyTo(it, 1 shl 16) } }
                tmp.renameTo(f)
                for (v in 1 until dbVersion) File(ctx.filesDir, "roads_v$v.sqlite").delete()
            }
            SQLiteDatabase.openDatabase(f.path, null, SQLiteDatabase.OPEN_READONLY).also { db = it }
        } catch (t: Throwable) { null }
    }

    private fun cells(lat: Double, lon: Double): String {
        val cy = floor(lat / 0.01).toInt(); val cx = floor(lon / 0.01).toInt()
        val out = ArrayList<Long>(9)
        for (dy in -1..1) for (dx in -1..1) out += (cy + dy).toLong() * 100000 + (cx + dx)
        return out.joinToString(",")
    }

    /** Speed limit of the nearest road segment within 40 m, preferring one aligned with the heading. */
    fun limitAt(lat: Double, lon: Double, heading: Double?): Int? {
        val d = open() ?: return null
        val k = cos(lat * PI / 180)
        var best = Double.MAX_VALUE; var bestSp: Int? = null
        d.rawQuery("SELECT lat1,lon1,lat2,lon2,maxspeed FROM segments WHERE cell IN (${cells(lat, lon)})", null).use { c ->
            while (c.moveToNext()) {
                val ax = (c.getDouble(1) - lon) * k; val ay = c.getDouble(0) - lat
                val bx = (c.getDouble(3) - lon) * k; val by = c.getDouble(2) - lat
                val dx = bx - ax; val dy = by - ay
                val len2 = dx * dx + dy * dy
                val t = if (len2 == 0.0) 0.0 else (-(ax * dx + ay * dy) / len2).coerceIn(0.0, 1.0)
                var dist = hypot(ax + t * dx, ay + t * dy) * 111_000
                if (dist > 40) continue
                if (heading != null && len2 > 0) {
                    val segBearing = (atan2(dx, dy) * 180 / PI + 360) % 360
                    val diff = Astro.angleDiff(segBearing, heading)
                    val aligned = min(diff, 180 - diff)          // roads are usually two-way
                    if (aligned > 40) dist += 25                // a crossing road: penalise
                }
                if (dist < best) { best = dist; bestSp = c.getInt(4) }
            }
        }
        return bestSp
    }

    /** Nearest camera ahead (within 900 m and ±30° of the heading). */
    fun cameraAhead(lat: Double, lon: Double, heading: Double): CameraAlert? {
        val d = open() ?: return null
        var best: CameraAlert? = null
        d.rawQuery("SELECT lat,lon,maxspeed,direction,exact FROM cameras WHERE cell IN (${cells(lat, lon)})", null).use { c ->
            while (c.moveToNext()) {
                val cl = c.getDouble(0); val co = c.getDouble(1)
                val dist = Astro.distanceM(lat, lon, cl, co)
                if (dist > 900 || dist < 5) continue
                if (Astro.angleDiff(Astro.bearing(lat, lon, cl, co), heading) > 30) continue
                if (!c.isNull(3)) {
                    val df = Astro.angleDiff(c.getDouble(3), heading)
                    // exact: the travel direction it watches. Otherwise only the lens axis is known (most face oncoming traffic),
                    // so all it can rule out is a camera on a crossing road.
                    if (if (c.getInt(4) == 1) df > 70 else min(df, 180 - df) > 50) continue
                }
                if (best == null || dist < best!!.meters) {
                    best = CameraAlert(dist.roundToInt(), if (c.isNull(2)) null else c.getInt(2))
                }
            }
        }
        return best
    }

    /** The [n] nearest places of a kind ("f" fuel, "m" mosque), nearest first; the search box grows until it holds enough. */
    fun places(kind: String, lat: Double, lon: Double, n: Int): List<Place> {
        val d = open() ?: return emptyList()
        val k = cos(lat * PI / 180)
        for (r in doubleArrayOf(0.02, 0.08, 0.3, 1.2)) {
            val out = d.rawQuery("SELECT name,name_en,lat,lon FROM places WHERE kind=? AND lat BETWEEN ${lat - r} AND ${lat + r} AND lon BETWEEN ${lon - r / k} AND ${lon + r / k}", arrayOf(kind)).use { c ->
                List(c.count) {
                    c.moveToNext(); val la = c.getDouble(2); val lo = c.getDouble(3)
                    Place(c.getString(0), c.getString(1), la, lo, Astro.distanceM(lat, lon, la, lo).roundToInt(), Astro.bearing(lat, lon, la, lo))
                }
            }.filter { it.meters <= r * 111_000 }.sortedBy { it.meters }
            if (out.size >= n || r > 1) return out.take(n)
        }
        return emptyList()
    }

    /** Cameras inside a box, as lat to lon. */
    fun camerasIn(la1: Double, lo1: Double, la2: Double, lo2: Double): List<Pair<Double, Double>> = open()?.rawQuery("SELECT lat,lon FROM cameras WHERE lat BETWEEN $la1 AND $la2 AND lon BETWEEN $lo1 AND $lo2", null)?.use { c -> List(c.count) { c.moveToNext(); c.getDouble(0) to c.getDouble(1) } } ?: emptyList()

    /** Road lines inside a box, as [lat1, lon1, lat2, lon2]: the faint map behind a trip. Empty when the box is too large to be useful. */
    fun lines(la1: Double, lo1: Double, la2: Double, lo2: Double, max: Int = 6000): List<DoubleArray> {
        val d = open() ?: return emptyList()
        if (la2 - la1 > 0.5 || lo2 - lo1 > 0.8) return emptyList()
        val x1 = floor(lo1 / 0.01).toInt(); val x2 = floor(lo2 / 0.01).toInt()
        val major = if ((la2 - la1) * (lo2 - lo1) > .006) " AND maxspeed >= 70" else ""      // a long trip: main roads only, so the map covers all of it
        val out = ArrayList<DoubleArray>()
        for (cy in floor(la1 / 0.01).toInt()..floor(la2 / 0.01).toInt()) {
            val base = cy.toLong() * 100000
            d.rawQuery("SELECT lat1,lon1,lat2,lon2,maxspeed FROM segments WHERE cell BETWEEN ${base + x1} AND ${base + x2}$major", null).use { c ->
                while (c.moveToNext() && out.size < max) out += doubleArrayOf(c.getDouble(0), c.getDouble(1), c.getDouble(2), c.getDouble(3), c.getDouble(4))
            }
        }
        return out
    }
}
