package com.carlauncher.diag

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.location.GnssStatus
import android.location.GpsStatus
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.location.OnNmeaMessageListener
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.DisplayMetrics
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale

private const val TAG = "CarDiag"

private val Bg = Color(0xFF0B0D10)
private val Card = Color(0xFF15191F)
private val Accent = Color(0xFFFF7A1A)
private val Ok = Color(0xFF2FD9A0)
private val Bad = Color(0xFFFF5A5A)
private val Dim = Color(0xFF8A94A3)

/** Everything the screen shows. Updated from listeners on the main thread. */
class DiagState {
    var screen by mutableStateOf<List<Pair<String, String>>>(emptyList())
    var device by mutableStateOf<List<Pair<String, String>>>(emptyList())
    var sensors by mutableStateOf<List<Sensor>>(emptyList())

    var permission by mutableStateOf(false)
    var gpsEnabled by mutableStateOf(false)
    var hasGpsProvider by mutableStateOf(false)
    var location by mutableStateOf<Location?>(null)
    var fixAtMs by mutableLongStateOf(0L)
    var satsInView by mutableIntStateOf(-1)
    var satsUsed by mutableIntStateOf(-1)
    var constellations by mutableStateOf("")
    var bestCn0 by mutableFloatStateOf(0f)
    var nmeaCount by mutableIntStateOf(0)
    var mslAltitude by mutableStateOf<Double?>(null)
}

class DiagActivity : ComponentActivity() {

    private val state = DiagState()
    private lateinit var lm: LocationManager
    private val main = Handler(Looper.getMainLooper())
    private var listening = false
    private var lastSave = 0L

    private val locListener = object : LocationListener {
        override fun onLocationChanged(loc: Location) {
            state.location = loc
            state.fixAtMs = SystemClock.elapsedRealtime()
            saveReportThrottled()
        }
        override fun onProviderEnabled(provider: String) { state.gpsEnabled = true }
        override fun onProviderDisabled(provider: String) { state.gpsEnabled = false }
        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    }

    private var gnssCallback: Any? = null      // GnssStatus.Callback on API 24+
    private var nmeaListener: Any? = null      // OnNmeaMessageListener on API 24+
    @Suppress("DEPRECATION")
    private var gpsStatusListener: GpsStatus.Listener? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        readStatic()
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                DiagScreen(state, onHomeSettings = ::openHomeSettings, onSave = { saveReport(true) })
            }
        }
    }

    override fun onResume() {
        super.onResume()
        readStatic()
        state.hasGpsProvider = lm.allProviders.contains(LocationManager.GPS_PROVIDER)
        state.gpsEnabled = runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)
        if (hasLocationPermission()) startGps()
        else if (Build.VERSION.SDK_INT >= 23) requestPermissions(
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), 1
        )
    }

    override fun onPause() {
        super.onPause()
        stopGps()
        saveReport(false)
    }

    override fun onRequestPermissionsResult(code: Int, perms: Array<String>, results: IntArray) {
        super.onRequestPermissionsResult(code, perms, results)
        if (hasLocationPermission()) startGps()
    }

    private fun hasLocationPermission(): Boolean {
        val ok = Build.VERSION.SDK_INT < 23 ||
            checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        state.permission = ok
        return ok
    }

    // ---------- static info: screen, device, sensors ----------

    @Suppress("DEPRECATION")
    private fun readStatic() {
        val dm = DisplayMetrics()
        val display = windowManager.defaultDisplay
        display.getRealMetrics(dm)
        val app = resources.displayMetrics
        val cfg = resources.configuration
        state.screen = listOf(
            "الدقة الحقيقية · Resolution" to "${dm.widthPixels} × ${dm.heightPixels} px",
            "مساحة التطبيق · App area" to "${app.widthPixels} × ${app.heightPixels} px",
            "الكثافة · Density" to "${dm.densityDpi} dpi  (×${fmt(dm.density, 2)})",
            "بالـ dp · Size in dp" to "${cfg.screenWidthDp} × ${cfg.screenHeightDp} dp",
            "أصغر عرض · Smallest width" to "sw${cfg.smallestScreenWidthDp}dp",
            "معدل التحديث · Refresh" to "${fmt(display.refreshRate, 0)} Hz",
            "الاتجاه · Orientation" to if (dm.widthPixels >= dm.heightPixels) "أفقي · Landscape" else "عمودي · Portrait",
        )
        state.device = listOf(
            "أندرويد · Android" to "${Build.VERSION.RELEASE}  (API ${Build.VERSION.SDK_INT})",
            "الشركة · Maker" to Build.MANUFACTURER,
            "الموديل · Model" to Build.MODEL,
            "الجهاز · Device" to Build.DEVICE,
            "اللوحة · Board / HW" to "${Build.BOARD} / ${Build.HARDWARE}",
            "المعالج · ABI" to (if (Build.VERSION.SDK_INT >= 21) Build.SUPPORTED_ABIS.joinToString() else ""),
            "البناء · Build" to Build.DISPLAY,
        )
        val sm = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        state.sensors = sm.getSensorList(Sensor.TYPE_ALL)
    }

    // ---------- GPS ----------

    @SuppressLint("MissingPermission")
    private fun startGps() {
        if (listening || !state.hasGpsProvider) return
        listening = true
        runCatching {
            lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)?.let { state.location = it }
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, locListener, Looper.getMainLooper())
        }.onFailure { Log.w(TAG, "location updates failed", it) }

        if (Build.VERSION.SDK_INT >= 24) {
            val cb = object : GnssStatus.Callback() {
                override fun onSatelliteStatusChanged(s: GnssStatus) {
                    var used = 0; var best = 0f
                    val byType = sortedMapOf<String, Int>()
                    for (i in 0 until s.satelliteCount) {
                        if (s.usedInFix(i)) used++
                        best = maxOf(best, s.getCn0DbHz(i))
                        val n = constellationName(s.getConstellationType(i))
                        byType[n] = (byType[n] ?: 0) + 1
                    }
                    state.satsInView = s.satelliteCount
                    state.satsUsed = used
                    state.bestCn0 = best
                    state.constellations = byType.entries.joinToString("  ") { "${it.key} ${it.value}" }
                }
            }
            runCatching { lm.registerGnssStatusCallback(cb, main) }
            gnssCallback = cb

            val nmea = OnNmeaMessageListener { msg, _ -> onNmea(msg) }
            runCatching { lm.addNmeaListener(nmea, main) }
            nmeaListener = nmea
        } else {
            @Suppress("DEPRECATION")
            val l = GpsStatus.Listener {
                val st = lm.getGpsStatus(null) ?: return@Listener
                var inView = 0; var used = 0
                for (sat in st.satellites) { inView++; if (sat.usedInFix()) used++ }
                state.satsInView = inView
                state.satsUsed = used
            }
            @Suppress("DEPRECATION")
            runCatching { lm.addGpsStatusListener(l) }
            gpsStatusListener = l
        }
    }

    private fun stopGps() {
        if (!listening) return
        listening = false
        runCatching { lm.removeUpdates(locListener) }
        if (Build.VERSION.SDK_INT >= 24) {
            (gnssCallback as? GnssStatus.Callback)?.let { runCatching { lm.unregisterGnssStatusCallback(it) } }
            (nmeaListener as? OnNmeaMessageListener)?.let { runCatching { lm.removeNmeaListener(it) } }
        } else {
            @Suppress("DEPRECATION")
            gpsStatusListener?.let { runCatching { lm.removeGpsStatusListener(it) } }
        }
    }

    /** GGA field 9 is the altitude above mean sea level (what CLAUDE.md asks for). */
    private fun onNmea(msg: String) {
        state.nmeaCount++
        if (msg.length > 6 && msg.substring(3, 6) == "GGA") {
            val f = msg.split(',')
            f.getOrNull(9)?.toDoubleOrNull()?.let { state.mslAltitude = it }
        }
    }

    private fun constellationName(t: Int) = when (t) {
        GnssStatus.CONSTELLATION_GPS -> "GPS"
        GnssStatus.CONSTELLATION_GLONASS -> "GLONASS"
        GnssStatus.CONSTELLATION_BEIDOU -> "BeiDou"
        GnssStatus.CONSTELLATION_GALILEO -> "Galileo"
        GnssStatus.CONSTELLATION_QZSS -> "QZSS"
        GnssStatus.CONSTELLATION_SBAS -> "SBAS"
        else -> "Other"
    }

    // ---------- actions ----------

    private fun openHomeSettings() {
        val intents = listOf(Intent(Settings.ACTION_HOME_SETTINGS), Intent(Settings.ACTION_SETTINGS))
        for (i in intents) {
            if (runCatching { startActivity(i) }.isSuccess) return
        }
    }

    private fun saveReportThrottled() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastSave > 5000) { lastSave = now; saveReport(false) }
    }

    /** Writes the report to /sdcard/Android/data/com.carlauncher/files/diag.txt and to logcat. */
    private fun saveReport(log: Boolean) {
        val text = buildReport(state)
        runCatching { File(getExternalFilesDir(null), "diag.txt").writeText(text) }
        if (log) text.lines().forEach { Log.i(TAG, it) }
    }
}

// ---------- report text ----------

fun buildReport(s: DiagState): String = buildString {
    appendLine("== Car Launcher diagnostics ==")
    s.device.forEach { appendLine("${it.first}: ${it.second}") }
    s.screen.forEach { appendLine("${it.first}: ${it.second}") }
    appendLine("GPS provider: ${s.hasGpsProvider}, enabled: ${s.gpsEnabled}, permission: ${s.permission}")
    appendLine("Satellites in view/used: ${s.satsInView}/${s.satsUsed}  ${s.constellations}  best C/N0 ${fmt(s.bestCn0, 0)}")
    appendLine("NMEA messages: ${s.nmeaCount}, MSL altitude: ${s.mslAltitude}")
    s.location?.let {
        appendLine("Fix: ${it.latitude}, ${it.longitude} acc ${it.accuracy} m, alt(ellipsoid) ${it.altitude}, speed ${it.speed} m/s, bearing ${it.bearing}")
    }
    appendLine("Sensors (${s.sensors.size}):")
    s.sensors.forEach { appendLine("  type ${it.type}  ${it.name}  (${it.vendor})") }
}

fun fmt(v: Float, d: Int) = String.format(Locale.US, "%.${d}f", v)
fun fmt(v: Double, d: Int) = String.format(Locale.US, "%.${d}f", v)

// ---------- UI ----------

@Composable
fun DiagScreen(s: DiagState, onHomeSettings: () -> Unit, onSave: () -> Unit) {
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = SystemClock.elapsedRealtime() } }

    Column(
        Modifier.fillMaxSize().background(Bg).padding(16.dp).verticalScroll(rememberScrollState())
    ) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text("تشخيص الشاشة · Diagnostics", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f))
            Button(onClick = onSave, colors = ButtonDefaults.buttonColors(containerColor = Card)) {
                Text("حفظ التقرير", color = Color.White)
            }
            Spacer(Modifier.width(8.dp))
            Button(onClick = onHomeSettings, colors = ButtonDefaults.buttonColors(containerColor = Accent)) {
                Text("اختيار اللانشر الافتراضي", color = Color.Black)
            }
        }
        Spacer(Modifier.height(12.dp))

        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Section("الشاشة · Screen") { s.screen.forEach { KV(it.first, it.second) } }
                Section("الجهاز · Device") { s.device.forEach { KV(it.first, it.second) } }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Section("الـGPS") { GpsBlock(s, now) }
                Section("الحساسات · Sensors (${s.sensors.size})") { SensorsBlock(s.sensors) }
            }
        }
    }
}

@Composable
private fun GpsBlock(s: DiagState, now: Long) {
    KV("مزوّد GPS · Provider", if (s.hasGpsProvider) "موجود" else "غير موجود", if (s.hasGpsProvider) Ok else Bad)
    KV("الإذن · Permission", if (s.permission) "مسموح" else "غير مسموح", if (s.permission) Ok else Bad)
    KV("الـGPS مفعّل · Enabled", if (s.gpsEnabled) "نعم" else "لا", if (s.gpsEnabled) Ok else Bad)

    val age = if (s.fixAtMs > 0) (now - s.fixAtMs) / 1000 else -1
    val (fixText, fixColor) = when {
        age in 0..3 -> "متصل · Fix (${age}s)" to Ok
        age > 3 -> "آخر إشارة قبل ${age}s" to Accent
        else -> "يبحث… · Searching" to Accent
    }
    KV("حالة الإشارة · Fix", fixText, fixColor)
    KV("الأقمار · Satellites",
        if (s.satsInView < 0) "—" else "${s.satsUsed} مستخدم / ${s.satsInView} ظاهر")
    if (s.constellations.isNotEmpty()) KV("الأنظمة · Systems", s.constellations)
    if (s.bestCn0 > 0) KV("أقوى إشارة · Best C/N0", "${fmt(s.bestCn0, 0)} dB-Hz")
    KV("رسائل NMEA", if (s.nmeaCount > 0) "${s.nmeaCount}" else "لا يوجد", if (s.nmeaCount > 0) Ok else Dim)
    s.location?.let { l ->
        KV("الإحداثيات · Position", "${fmt(l.latitude, 5)}, ${fmt(l.longitude, 5)}")
        KV("الدقة · Accuracy", "±${fmt(l.accuracy, 0)} m")
        KV("السرعة · Speed", "${fmt(l.speed * 3.6f, 1)} km/h")
        KV("الاتجاه · Bearing", if (l.hasBearing()) "${fmt(l.bearing, 0)}°" else "—")
        KV("الارتفاع (إهليلجي) · Alt WGS84", if (l.hasAltitude()) "${fmt(l.altitude, 0)} m" else "—")
    }
    s.mslAltitude?.let { KV("الارتفاع عن البحر · Alt MSL", "${fmt(it, 0)} m", Ok) }
}

@Composable
private fun SensorsBlock(list: List<Sensor>) {
    fun has(t: Int) = list.any { it.type == t }
    val key = listOf(
        "تسارع · Accelerometer" to Sensor.TYPE_ACCELEROMETER,
        "مغناطيسي/بوصلة · Magnetometer" to Sensor.TYPE_MAGNETIC_FIELD,
        "جيروسكوب · Gyroscope" to Sensor.TYPE_GYROSCOPE,
        "ضغط/بارومتر · Barometer" to Sensor.TYPE_PRESSURE,
        "إضاءة · Light" to Sensor.TYPE_LIGHT,
    )
    key.forEach { (name, t) -> KV(name, if (has(t)) "موجود ✓" else "غير موجود ✗", if (has(t)) Ok else Bad) }
    Spacer(Modifier.height(8.dp))
    if (list.isEmpty()) Text("لا توجد حساسات", color = Dim, fontSize = 13.sp)
    list.forEach {
        Text("• ${it.name}  (type ${it.type})", color = Dim, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(bottom = 12.dp)
            .background(Card, RoundedCornerShape(14.dp)).padding(14.dp)
    ) {
        Text(title, color = Accent, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        content()
    }
}

@Composable
private fun KV(k: String, v: String, color: Color = Color.White) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(k, color = Dim, fontSize = 14.sp, modifier = Modifier.weight(1f))
        // values stay LTR so numbers like "1280 × 720" read correctly
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Text(v, color = color, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
    }
}
