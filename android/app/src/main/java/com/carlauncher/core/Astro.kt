package com.carlauncher.core

import android.os.Build
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.*

/** Offline astronomy: Umm al-Qura prayer times, sunrise/sunset, Qibla and Hijri date. */
object Astro {
    data class Day(val fajr: Int, val sunrise: Int, val dhuhr: Int, val asr: Int, val maghrib: Int, val isha: Int) {
        /** Minutes after local midnight, in prayer order (sunrise excluded). */
        fun prayers() = listOf(fajr, dhuhr, asr, maghrib, isha)
    }

    private fun d2r(d: Double) = d * PI / 180
    private fun r2d(r: Double) = r * 180 / PI
    private fun fixAngle(a: Double) = (a % 360 + 360) % 360
    private fun fixHour(a: Double) = (a % 24 + 24) % 24

    private fun julian(y: Int, m: Int, d: Int): Double {
        var yy = y; var mm = m
        if (mm <= 2) { yy -= 1; mm += 12 }
        val a = floor(yy / 100.0); val b = 2 - a + floor(a / 4)
        return floor(365.25 * (yy + 4716)) + floor(30.6001 * (mm + 1)) + d + b - 1524.5
    }

    /** returns (declination°, equation of time in hours) */
    private fun sun(jd: Double): Pair<Double, Double> {
        val dd = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * dd)
        val q = fixAngle(280.459 + 0.98564736 * dd)
        val l = fixAngle(q + 1.915 * sin(d2r(g)) + 0.020 * sin(d2r(2 * g)))
        val e = 23.439 - 0.00000036 * dd
        val ra = r2d(atan2(cos(d2r(e)) * sin(d2r(l)), cos(d2r(l)))) / 15
        val eqt = q / 15 - fixHour(ra)
        val decl = r2d(asin(sin(d2r(e)) * sin(d2r(l))))
        return decl to eqt
    }

    fun day(lat: Double, lon: Double, cal: Calendar = Clock.cal()): Day {
        val tz = cal.timeZone.getOffset(cal.timeInMillis) / 3_600_000.0
        val jd = julian(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH)) - lon / (15 * 24)
        fun noon(t: Double) = fixHour(12 - sun(jd + t).second)
        fun angleTime(angle: Double, t: Double, ccw: Boolean): Double {
            val decl = sun(jd + t).first
            val c = (-sin(d2r(angle)) - sin(d2r(decl)) * sin(d2r(lat))) / (cos(d2r(decl)) * cos(d2r(lat)))
            val tt = r2d(acos(c.coerceIn(-1.0, 1.0))) / 15
            return noon(t) + if (ccw) -tt else tt
        }
        fun asrTime(t: Double): Double {
            val decl = sun(jd + t).first
            val angle = -r2d(atan(1 / (1 + tan(d2r(abs(lat - decl))))))
            return angleTime(angle, t, false)
        }
        fun loc(h: Double) = ((h + tz - lon / 15) * 60).roundToInt()
        val fajr = loc(angleTime(18.5, 5 / 24.0, true))
        val sunrise = loc(angleTime(0.833, 6 / 24.0, true))
        val dhuhr = loc(noon(12 / 24.0)) + 1
        val asr = loc(asrTime(13 / 24.0))
        val maghrib = loc(angleTime(0.833, 18 / 24.0, false))
        val isha = maghrib + if (hijri(cal)?.second == 9) 120 else 90
        return Day(fajr, sunrise, dhuhr, asr, maghrib, isha)
    }

    fun qibla(lat: Double, lon: Double): Double {
        val kLat = d2r(21.4225); val kLon = d2r(39.8262)
        val p = d2r(lat); val dl = kLon - d2r(lon)
        return fixAngle(r2d(atan2(sin(dl), cos(p) * tan(kLat) - sin(p) * cos(dl))))
    }

    /** (day, month 1..12, year) using Umm al-Qura where the platform has it (API 24+). */
    fun hijri(cal: Calendar = Clock.cal()): Triple<Int, Int, Int>? {
        if (Build.VERSION.SDK_INT < 24) return null
        return try {
            val ic = android.icu.util.IslamicCalendar(android.icu.util.TimeZone.getTimeZone(cal.timeZone.id))
            ic.calculationType = android.icu.util.IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
            ic.timeInMillis = cal.timeInMillis
            Triple(ic.get(android.icu.util.Calendar.DAY_OF_MONTH), ic.get(android.icu.util.Calendar.MONTH) + 1, ic.get(android.icu.util.Calendar.YEAR))
        } catch (t: Throwable) { null }
    }

    val hijriAr = listOf("محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة")
    val hijriEn = listOf("Muharram", "Safar", "Rabi I", "Rabi II", "Jumada I", "Jumada II", "Rajab", "Sha'ban", "Ramadan", "Shawwal", "Dhu al-Qadah", "Dhu al-Hijjah")

    fun distanceM(la1: Double, lo1: Double, la2: Double, lo2: Double): Double {
        val r = 6371000.0
        val dLa = d2r(la2 - la1); val dLo = d2r(lo2 - lo1)
        val a = sin(dLa / 2).pow(2) + cos(d2r(la1)) * cos(d2r(la2)) * sin(dLo / 2).pow(2)
        return 2 * r * asin(sqrt(a))
    }

    fun bearing(la1: Double, lo1: Double, la2: Double, lo2: Double): Double {
        val p1 = d2r(la1); val p2 = d2r(la2); val dl = d2r(lo2 - lo1)
        return fixAngle(r2d(atan2(sin(dl) * cos(p2), cos(p1) * sin(p2) - sin(p1) * cos(p2) * cos(dl))))
    }

    fun angleDiff(a: Double, b: Double): Double { val d = abs(fixAngle(a) - fixAngle(b)); return if (d > 180) 360 - d else d }
}
