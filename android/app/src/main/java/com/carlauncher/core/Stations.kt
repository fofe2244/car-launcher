package com.carlauncher.core

import java.util.Locale

/** An FM station. The logo is assets/logos/[id].png when present. */
data class Station(val id: String, val ar: String, val en: String) { fun name(arabic: Boolean) = if (arabic) ar else en }
data class Tuned(val mhz: Double, val station: Station?) { val label get() = String.format(Locale.US, "%.1f FM", mhz) }

/**
 * Turns a frequency into a station, offline. The same frequency can be another station in another city, so the nearest
 * city decides. Sources (Dec 2026): mixfm-sa.com/frequency, alarabiya.fm, alifaliffm.com, mbc.net, and the Streema / radio-saudi.com
 * directories for the rest. Frequencies on which sources disagree are left out: showing the number beats a wrong name.
 */
object Stations {
    private val rotana = Station("rotana", "روتانا FM", "Rotana FM"); private val ufm = Station("ufm", "يو FM", "UFM"); private val alif = Station("alif", "ألف ألف FM", "Alif Alif FM")
    private val panorama = Station("panorama", "بانوراما FM", "Panorama FM"); private val mix = Station("mix", "مكس FM", "Mix FM"); private val loud = Station("loud", "MBC LOUD", "MBC LOUD")
    private val quran = Station("quran", "إذاعة القرآن الكريم", "Holy Quran Radio"); private val asharq = Station("asharq", "الشرق بلومبرغ", "Asharq Bloomberg")
    private val mbc = Station("mbc", "MBC FM", "MBC FM"); private val arabiya = Station("arabiya", "العربية FM", "Al Arabiya FM")

    private class City(val lat: Double, val lon: Double, vararg val list: Pair<Double, Station>)
    private val cities = listOf(
        City(24.71, 46.68, 88.0 to rotana, 90.0 to ufm, 94.0 to alif, 96.0 to panorama, 98.0 to mix, 99.0 to loud, 100.0 to quran, 101.0 to asharq, 102.0 to mbc, 103.5 to arabiya),
        City(21.54, 39.17, 88.0 to rotana, 94.3 to loud, 101.0 to alif, 105.5 to mix, 105.7 to asharq, 106.6 to arabiya),
        City(26.42, 50.09, 88.5 to loud, 98.0 to mix, 99.7 to asharq, 102.8 to arabiya, 107.5 to alif),
        City(24.47, 39.61, 98.0 to mix), City(21.42, 39.83, 106.0 to mix), City(24.09, 38.06, 106.0 to mix), City(18.22, 42.50, 106.0 to mix), City(21.27, 40.42, 101.4 to mix),
        City(17.49, 44.13, 101.0 to mix), City(25.38, 49.59, 98.9 to mix), City(29.97, 40.21, 103.0 to mix), City(24.15, 47.31, 103.0 to mix), City(28.38, 36.57, 93.0 to mix),
        City(26.33, 43.97, 105.5 to mix), City(27.52, 41.69, 98.0 to mix), City(16.89, 42.55, 98.4 to mix), City(27.01, 49.66, 98.4 to mix), City(30.98, 41.04, 106.0 to mix),
        City(25.90, 45.35, 106.2 to mix), City(20.01, 41.47, 106.4 to mix),
    )

    /** Nearest first, so a small town's own frequency wins and the big city 100 km away still fills the gaps. */
    fun at(mhz: Double, lat: Double, lon: Double): Station? = cities.map { it to Astro.distanceM(lat, lon, it.lat, it.lon) }.filter { it.second < 120_000 }.sortedBy { it.second }
        .firstNotNullOfOrNull { (c, _) -> c.list.firstOrNull { kotlin.math.abs(it.first - mhz) < 0.06 }?.second }

    private val MHZ = Regex("(?<![\\d.,])(8[7-9]|9\\d|10[0-8])[.,](\\d{1,2})(?!\\d)")
    /** The first FM frequency in what the radio app shows ("FM1 88.00MHz"). */
    fun parse(text: String): Double? = MHZ.find(text)?.let { "${it.groupValues[1]}.${it.groupValues[2]}".toDouble() }?.takeIf { it in 87.5..108.0 }
}
