package com.carlauncher.core

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.File
import kotlin.math.*

data class CameraAlert(val meters: Int, val limit: Int?, val average: Boolean)

/**
 * Offline speed limits + speed cameras (OpenStreetMap, ODbL), shipped as assets/roads.sqlite.
 * All queries run off the main thread (the engine calls them from Dispatchers.IO).
 */
class RoadDb(private val ctx: Context) {
    private var db: SQLiteDatabase? = null
    private val dbVersion = 1

    private fun open(): SQLiteDatabase? {
        db?.let { return it }
        return try {
            val f = File(ctx.filesDir, "roads_v$dbVersion.sqlite")
            if (!f.exists() || f.length() < 1000) {
                val tmp = File(ctx.filesDir, "roads.tmp")
                ctx.assets.open("roads.sqlite").use { inp -> tmp.outputStream().use { inp.copyTo(it, 1 shl 16) } }
                tmp.renameTo(f)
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
        d.rawQuery("SELECT lat,lon,maxspeed,direction,kind FROM cameras WHERE cell IN (${cells(lat, lon)})", null).use { c ->
            while (c.moveToNext()) {
                val cl = c.getDouble(0); val co = c.getDouble(1)
                val dist = Astro.distanceM(lat, lon, cl, co)
                if (dist > 900 || dist < 5) continue
                if (Astro.angleDiff(Astro.bearing(lat, lon, cl, co), heading) > 30) continue
                val dir = c.getString(3)?.toDoubleOrNull()
                if (dir != null && Astro.angleDiff(dir, heading) > 70) continue   // faces the other carriageway
                if (best == null || dist < best!!.meters) {
                    best = CameraAlert(dist.roundToInt(), if (c.isNull(2)) null else c.getInt(2), c.getString(4) == "average")
                }
            }
        }
        return best
    }
}
