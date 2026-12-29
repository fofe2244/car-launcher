package com.carlauncher.ui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.carlauncher.R

@Immutable
data class Pal(val acc: Color, val bg: Color, val card: Color, val card2: Color, val line: Color, val mut: Color, val txt: Color, val light: Boolean) {
    /** White on deep accents, near-black on bright ones. */
    val onAcc: Color get() = if (acc.luminance() < .27f) Color.White else Color(0xFF0A0A0A)
}

data class Accent(val color: Color, val ar: String, val en: String)
data class Bg(val c: List<Long>, val ar: String, val en: String)

val ACCENTS = listOf(
    Accent(Color(0xFFFF8A3D), "برتقالي", "Orange"), Accent(Color(0xFF4FA8FF), "أزرق", "Blue"),
    Accent(Color(0xFF2FD9A0), "نعناعي", "Mint"), Accent(Color(0xFFE2C08D), "شمباني", "Champagne"),
    Accent(Color(0xFFFF4D5E), "أحمر", "Red"), Accent(Color(0xFF9B7CFF), "بنفسجي", "Violet"),
    Accent(Color(0xFF3FD0E0), "سماوي", "Cyan"), Accent(Color(0xFFF5C542), "ذهبي", "Gold"),
    Accent(Color(0xFFFF5FA2), "وردي", "Pink"), Accent(Color(0xFFB4E33D), "ليموني", "Lime"),
    Accent(Color(0xFF1FD1B2), "زمردي", "Emerald"),
)
val BGS = listOf(
    Bg(listOf(0xFF08090C, 0xFF0F1318, 0xFF161B22, 0xFF1F252E, 0xFF8C96A5, 0xFFE9EDF2), "فحمي", "Charcoal"),
    Bg(listOf(0xFF15171B, 0xFF1D2026, 0xFF262A31, 0xFF30353D, 0xFF9AA3AE, 0xFFEEF1F4), "رمادي", "Graphite"),
    Bg(listOf(0xFF060B16, 0xFF0C1424, 0xFF132038, 0xFF1C2B46, 0xFF8797B2, 0xFFE6EEF8), "كحلي", "Navy"),
    Bg(listOf(0xFF000000, 0xFF0B0B0C, 0xFF151517, 0xFF222225, 0xFF8F8F94, 0xFFF4F4F5), "أسود", "Black"),
    Bg(listOf(0xFFE9EDF2, 0xFFFFFFFF, 0xFFF1F4F8, 0xFFD5DBE3, 0xFF5A6473, 0xFF10141A), "نهاري", "Day"),
    Bg(listOf(0xFF07100D, 0xFF0D1A15, 0xFF14251E, 0xFF1D3329, 0xFF86A397, 0xFFE6F2EC), "أخضر داكن", "Forest"),
    Bg(listOf(0xFF12080B, 0xFF1C0F13, 0xFF27161B, 0xFF352027, 0xFFAA8F97, 0xFFF4E9EC), "عنابي", "Burgundy"),
    Bg(listOf(0xFF150828, 0xFF1F0E38, 0xFF2D184C, 0xFF432866, 0xFFBBA3D0, 0xFFF9EFFC), "ليل فايس", "Vice night"),
    Bg(listOf(0xFF0B0F17, 0xFF1C1C1E, 0xFF2C2C2E, 0xFF3A3A3C, 0xFFA1A1A8, 0xFFFFFFFF), "ألترا ليلي", "Ultra night"),
    Bg(listOf(0xFFE9EEF4, 0xFFF2F2F7, 0xFFFFFFFF, 0xFFE0E0E6, 0xFF63636A, 0xFF0B0B0D), "ألترا نهاري", "Ultra day"),
)

const val VICE = 13   // paints its own day / sunset / night scene, so auto day/night must not switch its sheets to white
const val GLASS = 14; const val GLASS_NIGHT = 8; const val GLASS_DAY = 9
/** The dashboards, with their default accent/background (index into ACCENTS/BGS). */
data class LayoutDef(val ar: String, val en: String, val accent: Int, val bg: Int)
val LAYOUTS = listOf(
    LayoutDef("مدار (رياضي)", "Orbit (sport)", 0, 0),
    LayoutDef("كوكبت", "Cockpit", 1, 2),
    LayoutDef("هادئ", "Calm", 3, 1),
    LayoutDef("تقسيم الشاشة", "Split", 2, 0),
    LayoutDef("كلاسيك (إبر)", "Classic (needles)", 7, 2),
    LayoutDef("بطاقات", "Widgets", 1, 4),
    LayoutDef("رالي", "Rally", 4, 0),
    LayoutDef("نبض", "Pulse", 8, 0),
    LayoutDef("بسيط", "Minimal", 3, 3),
    LayoutDef("نيون", "Neon", 5, 3),
    LayoutDef("شبكة", "Grid", 6, 1),
    LayoutDef("أفق", "Horizon", 9, 2),
    LayoutDef("بيانات", "Data", 2, 5),
    LayoutDef("فايس (ساحل ونيون)", "Vice (neon coast)", 8, 7),
    LayoutDef("ألترا (عدادين)", "Ultra (twin dials)", 10, 8),
)

fun palette(layout: Int, accent: Int, bg: Int): Pal {
    val l = LAYOUTS[layout.coerceIn(0, LAYOUTS.lastIndex)]
    val a = ACCENTS[(if (accent >= 0) accent else l.accent).coerceIn(0, ACCENTS.lastIndex)].color
    val bIdx = (if (bg >= 0) bg else l.bg).coerceIn(0, BGS.lastIndex)
    val b = BGS[bIdx].c.map { Color(it) }
    return Pal(a, b[0], b[1], b[2], b[3], b[4], b[5], bIdx == 4 || bIdx == GLASS_DAY).let { it.copy(mut = androidx.compose.ui.graphics.lerp(it.mut, it.txt, .22f)) }      // secondary text stays readable in daylight
}

object Fonts {
    /** The Glass theme writes everything, sheets included, in a more modern face. */
    var modern by mutableStateOf(true)
    val text get() = if (modern) plex else tajawal
    private val plex = FontFamily(Font(R.font.plex_regular, FontWeight.Normal), Font(R.font.plex_medium, FontWeight.Medium), Font(R.font.plex_bold, FontWeight.Bold))
    val inter = FontFamily(Font(R.font.inter_200, FontWeight.ExtraLight), Font(R.font.inter_300, FontWeight.Light), Font(R.font.inter_600, FontWeight.SemiBold))
    private val tajawal = FontFamily(Font(R.font.tajawal_regular, FontWeight.Normal), Font(R.font.tajawal_medium, FontWeight.Medium), Font(R.font.tajawal_bold, FontWeight.Bold))
    val vice = FontFamily(Font(R.font.saira_condensed, FontWeight.SemiBold))
    val orbit get() = inter
    val tech get() = inter
    val calm get() = inter
    val split get() = inter
    val classic get() = inter
    val rally get() = inter
}

val LocalPal = staticCompositionLocalOf { palette(0, -1, -1) }
val LocalStr = staticCompositionLocalOf { Str(true) }

/** UI copy in both languages. */
class Str(val ar: Boolean) {
    private fun s(a: String, e: String) = if (ar) a else e
    val kmh = s("كم/س", "km/h"); val km = s("كم", "km"); val m = s("م", "m")
    val heading = s("الاتجاه", "Heading"); val qibla = s("القبلة", "Qibla"); val altitude = s("الارتفاع", "Altitude")
    val aboveSea = s("م فوق سطح البحر", "m above sea level"); val gforce = s("قوة التسارع", "G-force")
    val long = s("طولي", "long"); val lat = s("جانبي", "lat"); val trip = s("الرحلة", "Trip"); val reset = s("تصفير", "Reset")
    val distance = s("المسافة", "Distance"); val duration = s("المدة", "Time"); val avg = s("المتوسط", "Avg"); val top = s("الأعلى", "Max")
    val brightness = s("إضاءة الشاشة", "Brightness"); val auto = s("تلقائي", "Auto"); val manual = s("يدوي", "Manual")
    val maps = s("الخرائط", "Maps"); val carplay = "CarPlay"; val phone = s("الهاتف", "Phone"); val music = s("الموسيقى", "Music"); val radio = s("الراديو", "Radio")
    val apps = s("التطبيقات", "Apps"); val settings = s("الإعدادات", "Settings"); val inW = s("بعد", "in"); val minW = s("د", "min")
    val sats = s("قمر", "sats"); val limit = s("الحد", "Limit"); val odometer = s("العداد", "Odometer")
    val noFix = s("بانتظار GPS", "Waiting for GPS"); val left = s("يسارك", "left"); val right = s("يمينك", "right"); val ahead = s("أمامك", "ahead")
    val rose = if (ar) listOf("ش", "ق", "ج", "غ") else listOf("N", "E", "S", "W"); val driving = s("تقييم السواقة", "Driving score")
    val gLook = s("الشاشة", "Display"); val gAlerts = s("التنبيهات", "Alerts"); val gCar = s("السيارة", "Car"); val gSystem = s("النظام", "System")
    val liveRoad = s("الطريق الحي خلف العدادات", "Live road behind the dials")
    val pickRadio = s("اختر برنامج الراديو", "Pick the radio app"); val tapToOpen = s("اضغط وافتح", "Tap to open"); val onAir = s("على الهواء", "ON AIR"); val nowPlaying = s("يشتغل الآن", "NOW PLAYING"); val prayerW = s("الصلاة", "Prayer"); val openRadio = s("افتح الراديو", "Open radio")
    val radioNone = s("ما لقيت برنامج الراديو، اختره من القائمة", "Radio app not found, pick it from the list"); val radioData = s("بيانات راديو الشاشة (لتصميم راديو خاص)", "Head unit radio data (to build our own radio)")
    val radioSave = s("احفظها في التنزيلات", "Save to Downloads"); val radioSaving = s("جاري الحفظ…", "Saving…"); val saveFailed = s("فشل الحفظ", "Could not save")
    fun radioSaved(n: Int) = if (ar) "انحفظت في التنزيلات، مجلد CarLauncher-Radio، ملفات: ${n + 1}" else "Saved ${n + 1} files to Download/CarLauncher-Radio"
    val trips = s("المشاوير", "Trips"); val parked = s("وين وقفت", "Where I parked"); val nearby = s("القريب مني", "Nearby"); val myMarks = s("علاماتي", "My marks")
    val today = s("اليوم", "Today"); val yesterday = s("أمس", "Yesterday"); val week = s("آخر 7 أيام", "Last 7 days"); val month = s("هذا الشهر", "This month")
    val noTrips = s("ما فيه مشاوير للحين، أول مشوار ينحفظ لحاله", "No trips yet. The first one is saved by itself"); val tripLogOff = s("سجل المشاوير مقفل من الإعدادات", "Trip log is off in Settings")
    val tripLog = s("سجل المشاوير (محفوظ في الشاشة فقط)", "Trip log (kept on this device only)"); val noPath = s("المسار غير محفوظ", "Path not saved")
    val deleteAll = s("امسح كل المشاوير", "Delete all trips"); val yesDeleteAll = s("نعم، امسح الكل", "Yes, delete all"); val yesDelete = s("احذف", "Delete")
    val score = s("تقييم السواقة", "Driving score"); val tooShort = s("مشوار قصير، ما ينحسب له تقييم", "Too short for a score")
    fun scoreWord(x: Int) = if (x >= 95) s("ممتاز", "Excellent") else if (x >= 85) s("جيد جداً", "Very good") else if (x >= 65) s("جيد", "Good") else s("يحتاج هدوء", "Take it easier")
    val hardBrake = s("فرملة قوية", "Hard brakes"); val hardLaunch = s("انطلاق قوي", "Hard starts"); val hardTurn = s("لفّة قوية", "Hard turns"); val overTime = s("فوق الحد", "Over limit")
    val scanQr = s("صوّر المربع بكاميرا الجوال وتفتح لك الخرائط", "Scan with your phone to open Maps"); val openMap = s("افتح في خرائط الشاشة", "Open in this screen's maps"); val noMapApp = s("ما فيه تطبيق خرائط على الشاشة", "No maps app on this device")
    val lastStop = s("آخر موقف", "Last stop"); val noPark = s("أول ما توقف السيارة ينحفظ مكانها هنا", "Saved here as soon as the car stops")
    val parkHint = s("ينحفظ لحاله كل ما وقفت. صوّر المربع قبل ما تنزل", "Saved at every stop. Scan the code before you leave the car")
    val fuel = s("محطة بنزين", "Fuel station"); val fuels = s("محطات البنزين", "Fuel stations"); val mosque = s("مسجد", "Mosque"); val mosques = s("المساجد", "Mosques")
    val noneNear = s("ما فيه شي قريب في البيانات", "Nothing nearby in the data"); val straight = s("المسافة خط مستقيم", "Straight-line distance")
    fun side(rel: Double) = if (rel < 45 || rel >= 315) s("قدامك", "Ahead") else if (rel < 135) s("على يمينك", "On your right") else if (rel < 225) s("وراك", "Behind you") else s("على يسارك", "On your left")
    val markHere = s("أضف علامة", "Mark here"); val markTitle = s("وش الموجود هنا؟", "What is here?"); val camera = s("كاميرا", "Camera"); val bump = s("مطب", "Speed bump"); val myMark = s("من علاماتك", "Your mark")
    val saved = s("انحفظ", "Saved"); val noMarks = s("ما فيه علامات. اضغط «أضف علامة» وأنت عند الكاميرا أو المطب", "No marks yet. Tap \"Mark here\" at a camera or a bump")
    val markHint = s("المكان انحفظ لحظة ما ضغطت الزر، خذ راحتك في الاختيار", "The spot was taken the moment you pressed the button")
    val zoneStart = s("بداية متوسط السرعة", "Average-speed start"); val zoneEnd = s("النهاية هنا", "End is here"); val zoneStarted = s("بدأ حساب المتوسط. اضغط «النهاية هنا» عند آخر كاميرا", "Measuring. Tap \"End is here\" at the last camera")
    val needMove = s("لازم السيارة تكون ماشية", "The car must be moving"); val yourAvg = s("متوسطك", "Your average"); val leftW = s("باقي", "left"); val zoneRec = s("يحسب المتوسط", "Measuring"); val zoneDone = s("انتهى متوسط السرعة", "Section finished")
    val zoneOk = s("متوسطك تحت الحد", "Your average is under the limit"); val zoneOver = s("متوسطك فوق الحد", "Your average is over the limit")
    fun keepTxt(k: Int) = if (k < 40) s("خفّف السرعة قدر ما تقدر بأمان", "Slow down as far as is safe") else if (ar) "امش على $k عشان ينزل متوسطك" else "Hold $k to bring the average down"
    fun sayZone(l: Int) = if (ar) "بداية متوسط السرعة، الحد $l" else "Average speed section, limit $l"
    fun sayAvgOver(a: Int) = if (ar) "متوسطك $a، خفف السرعة" else "Your average is $a, slow down"
    val sayBump = s("مطب قدامك", "Speed bump ahead")
    val prayerAlert = s("تنبيه الصلاة وأنت تسوق", "Prayer reminder while driving")
    fun mins(n: Int) = if (!ar) "$n min" else when (n) { 1 -> "دقيقة"; 2 -> "دقيقتين"; in 3..10 -> "$n دقائق"; else -> "$n دقيقة" }
    fun beforeTxt(n: Int) = if (ar) "قبل ${mins(n)}" else "${mins(n)} before"
    fun prayerSoon(name: String, n: Int) = if (ar) "باقي ${mins(n)} على $name" else "$name in ${mins(n)}"
    fun prayerNow(name: String) = if (ar) "حان وقت $name" else "Time for $name"
    val jumuah = s("الجمعة", "Jumu'ah"); fun nearestMosque(n: String?, d: String) = if (ar) "أقرب مسجد: ${n?.plus(" · ") ?: ""}$d" else "Nearest mosque: ${n?.plus(" · ") ?: ""}$d"
    val saher = s("كاميرا ساهر", "Speed camera"); val avgCam = s("ساهر متوسط السرعة", "Average-speed camera")
    val slowDown = s("خفّف السرعة", "Slow down"); val roadDb = s("حد الطريق من الخريطة", "Road limit from map")
    val t0100 = s("0–100 كم/س", "0–100 km/h"); val last = s("الأخير", "Last"); val prayersT = s("أوقات الصلاة", "Prayer times")
    val newRun = s("قياس جديد", "New run"); val best = s("الأفضل", "Best"); val ready = s("جاهز · وقّف السيارة تماماً ثم انطلق", "Ready · come to a full stop, then launch")
    val timing = s("يحسب الآن…", "Timing…"); val auto0100 = s("يبدأ تلقائياً كل ما تنطلق من الوقوف", "Starts by itself whenever you pull away from a stop")
    val accRange = s("نطاق السرعة", "Speed range"); val from = s("من", "From"); val to = s("إلى", "To")
    fun readyRolling(f: Int) = if (ar) "جاهز · يبدأ العد لما تعدّي $f" else "Ready · timing starts when you pass $f"
    fun autoRolling(f: Int) = if (ar) "يبدأ تلقائياً لما تعدّي $f كم/س وأنت تسارع" else "Starts by itself when you accelerate past $f km/h"
    val safety = s("جرّب في مكان آمن ومسموح فقط", "Only try this where it is safe and legal")
    val sound = s("صوت التنبيه", "Alert sound"); val test = s("تجربة", "Test")
    val camSound = s("صوت كاميرات ساهر", "Speed camera sound"); val overSound = s("صوت تجاوز السرعة", "Over-speed sound")
    val sounds = if (ar) listOf("حريري", "رياضي", "نحاسي", "ملكي", "حريري + كلام") else listOf("Silk", "Sport", "Brass", "Royal", "Silk + voice")
    val noVoice = s("ما فيه صوت عربي في الجهاز، بيشتغل بالنغمة", "No voice for this language on the device; using the chime")
    fun sayCamera(m: Int, lim: Int) = if (ar) "كاميرا ساهر بعد $m متر، الحد $lim" else "Speed camera in $m meters, limit $lim"
    fun sayOver(lim: Int) = if (ar) "تجاوزت السرعة، الحد $lim" else "Over the speed limit, $lim"
    val sayAvg = s("بداية ساهر متوسط السرعة", "Average speed camera ahead")
    val autoRec = s("تسجيل العداد من أول تشغيل السيارة", "Record from the moment the car starts")
    val autoRecOn = s("شغّال ✓", "On ✓")
    val autoRecLast = s("الخطوة الأخيرة", "Last step")
    val clockWait = s("الوقت من GPS…", "Time from GPS…")
    val autoRecAllow = s("فعّل", "Turn on")
    val autoRecHint = s("اختر «السماح طوال الوقت» عشان يسجّل العداد حتى لو فتح كاربلاي أول", "Choose \"Allow all the time\" so the odometer records even when CarPlay opens first")
    val bgRunning = s("يتابع السرعة وساهر في الخلفية", "Watching speed and cameras in the background")
    val overlay = s("تحذير فوق التطبيقات (كاربلاي وغيره)", "Warning over other apps (CarPlay etc.)")
    val overlayAlways = s("اعرض السرعة دائماً فوق التطبيقات", "Always show speed over other apps")
    val allowOverlay = s("اسمح بالظهور فوق التطبيقات", "Allow display over apps")
    val maint = s("الصيانة", "Maintenance"); val maintAlerts = s("تنبيهات الصيانة", "Maintenance alerts"); val done = s("تم الآن", "Done now")
    val checklist = s("قائمة الصيانة الدورية", "Periodic maintenance checklist"); val notRecorded = s("سجّل آخر مرة", "Not recorded yet")
    val every = s("كل", "every"); val monthsW = s("شهر", "months"); val lastDone = s("آخر مرة", "Last"); val maintDueT = s("صيانة مطلوبة", "Maintenance due")
    fun daysLeftTxt(d: Int) = if (d >= 0) (if (ar) "باقي $d يوم" else "$d days left") else (if (ar) "متأخر ${-d} يوم!" else "${-d} days overdue!")
    val oil = s("تغيير الزيت", "Oil change"); val oilEvery = s("التغيير كل", "Change every"); val oilLastAt = s("عداد آخر تغيير", "Odometer at last change")
    val oilNow = s("غيّرت الزيت الآن", "I changed it now"); val oilType = s("نوع الزيت", "Oil type"); val oilQty = s("عدد الحبات", "Bottles")
    val oilPrice = s("سعر الحبة", "Price per bottle"); val oilFilter = s("سعر الفلتر", "Filter price"); val total = s("المجموع", "Total"); val sar = s("ريال", "SAR")
    val oilNext = s("التغيير الجاي عند", "Next change at"); val oilUnset = s("اكتب عداد آخر تغيير أو اضغط \"غيّرت الزيت الآن\"", "Enter the odometer at the last change, or tap \"I changed it now\"")
    fun oilLeftTxt(k: Int) = if (k >= 0) (if (ar) "باقي $k كم" else "$k km left") else (if (ar) "متأخر ${-k} كم!" else "${-k} km overdue!")
    val oilSoon = s("قرب موعد تغيير الزيت", "Oil change due soon"); val bottle = s("حبة", "bottle"); val filter = s("فلتر", "filter")
    val carOdo = s("عداد السيارة (كم)", "Car odometer (km)"); val edit = s("تعديل", "Edit"); val save = s("حفظ", "Save"); val cancel = s("إلغاء", "Cancel")
    val odoHint = s("اكتب الرقم اللي في عداد سيارتك", "Type the number on your car's odometer")
    val stockLauncher = s("الرجوع للانشر الأصلي", "Back to stock launcher")
    val autoTheme = s("نهاري / ليلي تلقائي حسب الوقت", "Auto day / night by time")
    val fontSize = s("حجم الخط", "Text size")
    val fontSizes = if (ar) listOf("صغير", "عادي", "كبير", "كبير جداً", "أكبر") else listOf("Small", "Normal", "Large", "Extra large", "Largest")
    val updates = s("التحديثات", "Updates"); val version = s("الإصدار", "Version")
    val checkUpd = s("تحقق من تحديث", "Check for update"); val installUpd = s("ثبّت التحديث", "Install update")
    fun updState(st: String, name: String, pct: Int) = when (st) {
        "CHECKING" -> s("جاري التحقق…", "Checking…"); "LATEST" -> s("عندك آخر نسخة", "You're up to date")
        "AVAILABLE" -> if (ar) "فيه تحديث جديد: $name" else "Update available: $name"
        "DOWNLOADING" -> if (pct <= 0) s("جاري التنزيل…", "Downloading…") else if (ar) "جاري التنزيل $pct%" else "Downloading $pct%"
        "INSTALLING" -> s("جاري التثبيت… وافق على الرسالة", "Installing… accept the prompt")
        "NEED_PERMISSION" -> s("اسمح للانشر بتثبيت التطبيقات، وارجع اضغط مرة ثانية", "Allow the launcher to install apps, then tap again")
        "OFFLINE" -> s("ما فيه اتصال بالإنترنت، جرّب بعدين", "No internet connection, try again later")
        "FAILED" -> s("فشل التحديث", "Update failed"); else -> ""
    }
    val pitch = s("الميل", "Grade"); val route = s("مسار الرحلة", "Trip path"); val sim = s("محاكاة", "SIM")
    val layout = s("التصميم", "Layout"); val accent = s("لون الواجهة", "Accent"); val background = s("الخلفية", "Background")
    val language = s("اللغة", "Language"); val margin = s("هامش تنبيه السرعة", "Speed alert margin")
    val fallback = s("الحد إذا الطريق ما له بيانات", "Limit when road has no data"); val cams = s("تنبيه كاميرات ساهر", "Speed camera alerts")
    val autoB = s("الإضاءة التلقائية حسب الوقت", "Auto brightness by time"); val simMode = s("وضع المحاكاة (تجربة بدون قيادة)", "Simulation mode (demo drive)")
    val defLauncher = s("اختيار اللانشر الافتراضي", "Choose default launcher"); val sysBright = s("السماح بتغيير إضاءة النظام", "Allow system brightness")
    val diag = s("شاشة التشخيص", "Diagnostics"); val close = s("إغلاق", "Close"); val pickApp = s("اختر التطبيق لهذا الزر", "Pick the app for this button")
    val longPress = s("اضغط مطولاً لتغيير التطبيق", "Long-press to change the app"); val notifAccess = s("اسمح بقراءة الموسيقى", "Allow now-playing access")
    val nothing = s("لا يوجد تشغيل", "Nothing playing"); val osm = "© OpenStreetMap contributors"
    val prayers = if (ar) listOf("الفجر", "الظهر", "العصر", "المغرب", "العشاء") else listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha")
    val phases = if (ar) listOf("الفجر", "النهار", "المغرب", "الليل") else listOf("Fajr", "Day", "Maghrib", "Night")
    val am = s("ص", "AM"); val pm = s("م", "PM")
    val days = if (ar) listOf("الأحد", "الإثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت") else listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
    val months = if (ar) listOf("يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو", "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر")
        else listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    fun compass(h: Float): String {
        val i = (((h % 360) + 360) % 360 / 45f).let { Math.round(it) % 8 }
        return (if (ar) listOf("شمال", "شمال شرقي", "شرق", "جنوب شرقي", "جنوب", "جنوب غربي", "غرب", "شمال غربي")
        else listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW"))[i]
    }
}
