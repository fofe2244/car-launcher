package com.carlauncher.core

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** User settings. Compose-observable and persisted in SharedPreferences. */
class Prefs(ctx: Context) {
    private val sp: SharedPreferences = ctx.getSharedPreferences("launcher", Context.MODE_PRIVATE)

    // v0.12 introduced the Glass theme as the default: existing installs switch to it once, and can switch back.
    init { if (!sp.contains("glass")) sp.edit().putBoolean("glass", true).putInt("layout", 14).putInt("accent", -1).putInt("bg", -1).apply() }
    var layout by mutableIntStateOf(sp.getInt("layout", 14)); private set
    var accent by mutableIntStateOf(sp.getInt("accent", -1)); private set      // -1 = the layout's own default
    var background by mutableIntStateOf(sp.getInt("bg", -1)); private set
    var arabic by mutableStateOf(sp.getBoolean("ar", true)); private set
    var margin by mutableIntStateOf(sp.getInt("margin", 10)); private set
    var fallbackLimit by mutableIntStateOf(sp.getInt("fallback", 120)); private set
    var autoBright by mutableStateOf(sp.getBoolean("autoB", true)); private set
    var simulate by mutableStateOf(sp.getBoolean("sim", false)); private set
    var cameraAlerts by mutableStateOf(sp.getBoolean("cams", true)); private set
    var soundStyle by mutableIntStateOf(sp.getInt("sound", 0)); private set
    var camSound by mutableStateOf(sp.getBoolean("camSound", true)); private set
    var overSound by mutableStateOf(sp.getBoolean("overSound", true)); private set
    var overlayOn by mutableStateOf(sp.getBoolean("overlay", true)); private set
    var overlayAlways by mutableStateOf(sp.getBoolean("overlayAlways", false)); private set
    val overlayX get() = sp.getInt("ovX", 24)
    val overlayY get() = sp.getInt("ovY", 90)
    fun setOverlayOnV(v: Boolean) { overlayOn = v; sp.edit().putBoolean("overlay", v).apply() }
    fun setOverlayAlwaysV(v: Boolean) { overlayAlways = v; sp.edit().putBoolean("overlayAlways", v).apply() }
    fun setOverlayPos(x: Int, y: Int) { sp.edit().putInt("ovX", x).putInt("ovY", y).apply() }
    // Oil change: interval, odometer at the last change, oil type, bottles, prices (defaults = the user's car).
    var oilInterval by mutableIntStateOf(sp.getInt("oilInt", 5000)); private set
    var oilLast by mutableFloatStateOf(sp.getFloat("oilLast", -1f)); private set
    var oilType by mutableStateOf(sp.getString("oilType", "Castrol GTX 20W50 (غطاء أبيض)")!!); private set
    var oilQty by mutableFloatStateOf(sp.getFloat("oilQty", 4.5f)); private set
    var oilPrice by mutableFloatStateOf(sp.getFloat("oilPrice", 22f)); private set
    var oilFilter by mutableFloatStateOf(sp.getFloat("oilFilter", 30f)); private set
    fun setOilIntervalV(v: Int) { oilInterval = v.coerceIn(1000, 30000); sp.edit().putInt("oilInt", oilInterval).apply() }
    fun setOilLastV(v: Float) { oilLast = v; sp.edit().putFloat("oilLast", v).apply() }
    fun setOilTypeV(v: String) { oilType = v; sp.edit().putString("oilType", v).apply() }
    fun setOilQtyV(v: Float) { oilQty = v; sp.edit().putFloat("oilQty", v).apply() }
    fun setOilPriceV(v: Float) { oilPrice = v; sp.edit().putFloat("oilPrice", v).apply() }
    fun setOilFilterV(v: Float) { oilFilter = v; sp.edit().putFloat("oilFilter", v).apply() }
    // Maintenance checklist: last-done odometer + date per item; maintRev makes Compose re-read after a change.
    var maintAlerts by mutableStateOf(sp.getBoolean("maintAlerts", true)); private set
    var maintRev by mutableIntStateOf(0); private set
    fun setMaintAlertsV(v: Boolean) { maintAlerts = v; sp.edit().putBoolean("maintAlerts", v).apply() }
    fun maintKm(id: String) = sp.getFloat("m_${id}_km", -1f)
    fun maintTime(id: String) = sp.getLong("m_${id}_t", 0L)
    fun setMaintDone(id: String, km: Float, time: Long) { sp.edit().putFloat("m_${id}_km", km).putLong("m_${id}_t", time).apply(); maintRev++ }
    fun clearMaint(id: String) { sp.edit().remove("m_${id}_km").remove("m_${id}_t").apply(); maintRev++ }
    var lastMaintNotify: Long
        get() = sp.getLong("maintNotified", 0L)
        set(v) { sp.edit().putLong("maintNotified", v).apply() }
    // Automatic trip log + prayer reminder while driving (minutes before the adhan).
    /** The moving 3D road behind the Ultra dials. */
    var liveRoad by mutableStateOf(sp.getBoolean("liveRoad", true)); private set
    fun setLiveRoadOn(v: Boolean) { liveRoad = v; sp.edit().putBoolean("liveRoad", v).apply() }
    var tripLog by mutableStateOf(sp.getBoolean("tripLog", true)); private set
    var prayerAlert by mutableStateOf(sp.getBoolean("prayerAlert", true)); private set
    var prayerBefore by mutableIntStateOf(sp.getInt("prayerBefore", 15)); private set
    fun setTripLogOn(v: Boolean) { tripLog = v; sp.edit().putBoolean("tripLog", v).apply() }
    fun setPrayerAlertOn(v: Boolean) { prayerAlert = v; sp.edit().putBoolean("prayerAlert", v).apply() }
    fun setPrayerBeforeMin(v: Int) { prayerBefore = v; sp.edit().putInt("prayerBefore", v).apply() }
    /** Which prayer alerts were already given, so a restart does not repeat them. */
    var prayerDone: String
        get() = sp.getString("prayerDone", "")!!
        set(v) { sp.edit().putString("prayerDone", v).apply() }
    // Where the car last stopped.
    var park by mutableStateOf(if (sp.contains("parkT")) Triple(Double.fromBits(sp.getLong("parkLa", 0)), Double.fromBits(sp.getLong("parkLo", 0)), sp.getLong("parkT", 0)) else null); private set
    fun savePark(la: Double, lo: Double, t: Long) { park = Triple(la, lo, t); sp.edit().putLong("parkLa", la.toBits()).putLong("parkLo", lo.toBits()).putLong("parkT", t).apply() }
    var autoTheme by mutableStateOf(sp.getBoolean("autoTheme", false)); private set
    var fontScale by mutableFloatStateOf(sp.getFloat("font", 1f)); private set
    var manualBright by mutableFloatStateOf(sp.getFloat("manualB", 0.7f)); private set
    var carplayPkg by mutableStateOf(sp.getString("carplay", null)); private set
    var mapsPkg by mutableStateOf(sp.getString("maps", null)); private set

    fun setLayoutIdx(v: Int) { layout = v; accent = -1; background = -1; sp.edit().putInt("layout", v).putInt("accent", -1).putInt("bg", -1).apply() }
    fun setAccentIdx(v: Int) { accent = v; sp.edit().putInt("accent", v).apply() }
    fun setBackgroundIdx(v: Int) { background = v; sp.edit().putInt("bg", v).apply() }
    fun setArabicOn(v: Boolean) { arabic = v; sp.edit().putBoolean("ar", v).apply() }
    fun setMarginKmh(v: Int) { margin = v.coerceIn(0, 20); sp.edit().putInt("margin", margin).apply() }
    fun setFallbackKmh(v: Int) { fallbackLimit = v.coerceIn(40, 160); sp.edit().putInt("fallback", fallbackLimit).apply() }
    fun setAutoBrightOn(v: Boolean) { autoBright = v; sp.edit().putBoolean("autoB", v).apply() }
    fun setSimulateOn(v: Boolean) { simulate = v; sp.edit().putBoolean("sim", v).apply() }
    fun setCameraAlertsOn(v: Boolean) { cameraAlerts = v; sp.edit().putBoolean("cams", v).apply() }
    fun setSoundStyleIdx(v: Int) { soundStyle = v; sp.edit().putInt("sound", v).apply() }
    fun setCamSoundOn(v: Boolean) { camSound = v; sp.edit().putBoolean("camSound", v).apply() }
    fun setOverSoundOn(v: Boolean) { overSound = v; sp.edit().putBoolean("overSound", v).apply() }
    fun setAutoThemeOn(v: Boolean) { autoTheme = v; sp.edit().putBoolean("autoTheme", v).apply() }
    fun setFontScaleV(v: Float) { fontScale = v.coerceIn(0.9f, 1.4f); sp.edit().putFloat("font", fontScale).apply() }
    fun setManualBrightness(v: Float) { manualBright = v; sp.edit().putFloat("manualB", v).apply() }
    fun setCarplayPackage(v: String?) { carplayPkg = v; sp.edit().putString("carplay", v).apply() }
    /** The radio screen to open (package/activity). */
    var radioCmp: String?
        get() = sp.getString("radio", null)
        set(v) { sp.edit().putString("radio", v).apply() }
    fun setMapsPackage(v: String?) { mapsPkg = v; sp.edit().putString("maps", v).apply() }

    // Trip + odometer survive restarts.
    fun loadTrip(): Triple<Double, Long, Float> = Triple(sp.getFloat("tripKm", 0f).toDouble(), sp.getLong("tripSec", 0), sp.getFloat("tripMax", 0f))
    fun loadOdo(): Double = if (sp.contains("odoD")) Double.fromBits(sp.getLong("odoD", 0)) else sp.getFloat("odo", 0f).toDouble()
    // Acceleration timer: the user picks the speed range (from → to). Last/best are kept per range; 0–100 keeps the old keys.
    var accFrom by mutableIntStateOf(sp.getInt("accFrom", 0)); private set
    var accTo by mutableIntStateOf(sp.getInt("accTo", 100)); private set
    fun setAccRange(from: Int, to: Int) {
        val f = from.coerceIn(0, 250); val t = to.coerceIn(f + 10, 300)
        accFrom = f; accTo = t; sp.edit().putInt("accFrom", f).putInt("accTo", t).apply()
    }
    private fun accKey(kind: String, f: Int, t: Int) = if (f == 0 && t == 100) (if (kind == "b") "b0100" else "t0100") else "acc_${kind}_${f}_$t"
    fun loadAccLast(f: Int, t: Int): Float? = sp.getFloat(accKey("t", f, t), -1f).takeIf { it > 0 }
    fun loadAccBest(f: Int, t: Int): Float? = sp.getFloat(accKey("b", f, t), -1f).takeIf { it > 0 }
    fun saveAcc(f: Int, t: Int, last: Float?, best: Float?) { sp.edit().putFloat(accKey("t", f, t), last ?: -1f).putFloat(accKey("b", f, t), best ?: -1f).apply() }
    val lastGoodTime get() = sp.getLong("goodTime", 0L)
    /** Position that belongs to the saved odometer value; the gap to the next start is distance the launcher missed. */
    fun odoPos(): Pair<Double, Double>? = if (sp.contains("odoLat")) sp.getFloat("odoLat", 0f).toDouble() to sp.getFloat("odoLon", 0f).toDouble() else null
    fun clearOdoPos() { sp.edit().remove("odoLat").remove("odoLon").apply() }
    var bgAsked: Boolean
        get() = sp.getBoolean("bgAsked", false)
        set(v) { sp.edit().putBoolean("bgAsked", v).apply() }
    /** Direction the car was parked in, so the road and compass start right. */
    @Volatile var heading = sp.getFloat("hdg", 0f)
    fun saveTrip(km: Double, sec: Long, max: Float, odo: Double, pos: Pair<Double, Double>?, goodTime: Long) {
        val e = sp.edit().putLong("odoD", odo.toBits()).putFloat("hdg", heading)
        pos?.let { (la, lo) -> e.putFloat("odoLat", la.toFloat()).putFloat("odoLon", lo.toFloat()).putFloat("lat", la.toFloat()).putFloat("lon", lo.toFloat()) }
        if (goodTime > 0) e.putLong("goodTime", goodTime)
        e.putFloat("tripKm", km.toFloat()).putLong("tripSec", sec).putFloat("tripMax", max).putFloat("odo", odo.toFloat()).apply()
    }
    fun lastPos(): Pair<Double, Double>? {
        val la = sp.getFloat("lat", 999f); val lo = sp.getFloat("lon", 999f)
        return if (la > 900) null else la.toDouble() to lo.toDouble()
    }
}
