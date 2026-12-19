package com.carlauncher.core

/**
 * Periodic maintenance checklist. Each item is due by distance (km), by time (months), or whichever comes first.
 * Intervals are sensible defaults for a 2012 Corolla; the last-done odometer/date per item lives in Prefs.
 * Oil is handled separately (its own interval, type and cost) but shares the same due logic.
 */
object Maint {
    data class Item(val id: String, val ar: String, val en: String, val km: Int, val months: Int)

    val items = listOf(
        Item("air", "فلتر الهواء", "Air filter", 20_000, 12),
        Item("cabin", "فلتر المكيف", "Cabin (A/C) filter", 15_000, 12),
        Item("plugs", "البواجي", "Spark plugs", 40_000, 0),
        Item("brakefl", "زيت الفرامل", "Brake fluid", 40_000, 24),
        Item("coolant", "سائل الرديتر", "Coolant", 40_000, 24),
        Item("atf", "زيت القير", "Transmission fluid", 60_000, 0),
        Item("rotate", "تدوير الكفرات", "Tire rotation", 10_000, 0),
        Item("pressure", "فحص ضغط الكفرات", "Tire pressure check", 0, 1),
        Item("pads", "فحص الفحمات", "Brake pads check", 20_000, 12),
        Item("battery", "فحص البطارية", "Battery check", 0, 12),
        Item("wipers", "المساحات", "Wiper blades", 0, 12),
        Item("inspect", "الفحص الدوري", "Periodic inspection (MVPI)", 0, 12),
    )

    data class Status(val kmLeft: Int?, val daysLeft: Int?, val due: Boolean, val recorded: Boolean)

    private const val DAY = 86_400_000L

    fun status(km: Int, months: Int, lastKm: Float, lastTime: Long, odo: Double, now: Long = System.currentTimeMillis()): Status {
        if (lastKm < 0 && lastTime <= 0) return Status(null, null, false, false)
        val kmLeft = if (km > 0 && lastKm >= 0) (lastKm + km - odo).toInt() else null
        val daysLeft = if (months > 0 && lastTime > 0) ((lastTime + months * 30L * DAY - now) / DAY).toInt() else null
        val due = (kmLeft != null && kmLeft <= maxOf(500, km / 10)) || (daysLeft != null && daysLeft <= maxOf(3, months * 30 / 10))
        return Status(kmLeft, daysLeft, due, true)
    }

    fun itemStatus(p: Prefs, it: Item, odo: Double) = status(it.km, it.months, p.maintKm(it.id), p.maintTime(it.id), odo)
    fun oilStatus(p: Prefs, odo: Double) = status(p.oilInterval, 0, p.oilLast, 0, odo)

    /** Names of everything due now (oil first), in the app language. */
    fun dueNames(p: Prefs, odo: Double, ar: Boolean): List<String> {
        val out = ArrayList<String>()
        if (oilStatus(p, odo).due) out += if (ar) "تغيير الزيت" else "Oil change"
        items.forEach { if (itemStatus(p, it, odo).due) out += if (ar) it.ar else it.en }
        return out
    }
}
