package com.carlauncher.ui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.carlauncher.R

@Immutable
data class Pal(val acc: Color, val bg: Color, val card: Color, val card2: Color, val line: Color, val mut: Color, val txt: Color, val light: Boolean) {
    val onAcc: Color get() = Color(0xFF0A0A0A)
}

data class Accent(val color: Color, val ar: String, val en: String)
data class Bg(val c: List<Long>, val ar: String, val en: String)

val ACCENTS = listOf(
    Accent(Color(0xFFFF8A3D), "برتقالي", "Orange"), Accent(Color(0xFF4FA8FF), "أزرق", "Blue"),
    Accent(Color(0xFF2FD9A0), "نعناعي", "Mint"), Accent(Color(0xFFE2C08D), "شمباني", "Champagne"),
    Accent(Color(0xFFFF4D5E), "أحمر", "Red"), Accent(Color(0xFF9B7CFF), "بنفسجي", "Violet"),
    Accent(Color(0xFF3FD0E0), "سماوي", "Cyan"), Accent(Color(0xFFF5C542), "ذهبي", "Gold"),
    Accent(Color(0xFFFF5FA2), "وردي", "Pink"), Accent(Color(0xFFB4E33D), "ليموني", "Lime"),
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
)

const val VICE = 13   // paints its own day / sunset / night scene, so auto day/night must not switch its sheets to white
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
)

fun palette(layout: Int, accent: Int, bg: Int): Pal {
    val l = LAYOUTS[layout.coerceIn(0, LAYOUTS.lastIndex)]
    val a = ACCENTS[(if (accent >= 0) accent else l.accent).coerceIn(0, ACCENTS.lastIndex)].color
    val bIdx = (if (bg >= 0) bg else l.bg).coerceIn(0, BGS.lastIndex)
    val b = BGS[bIdx].c.map { Color(it) }
    return Pal(a, b[0], b[1], b[2], b[3], b[4], b[5], bIdx == 4)
}

object Fonts {
    val text = FontFamily(Font(R.font.tajawal_regular, FontWeight.Normal), Font(R.font.tajawal_medium, FontWeight.Medium), Font(R.font.tajawal_bold, FontWeight.Bold))
    val orbit = FontFamily(Font(R.font.saira_condensed, FontWeight.SemiBold))
    val tech = FontFamily(Font(R.font.rajdhani, FontWeight.SemiBold))
    val calm = FontFamily(Font(R.font.barlow_light, FontWeight.Light))
    val split = FontFamily(Font(R.font.saira_semi, FontWeight.SemiBold))
    val classic = FontFamily(Font(R.font.barlow_condensed, FontWeight.SemiBold))
    val rally = FontFamily(Font(R.font.michroma, FontWeight.Normal))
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
    val sounds = if (ar) listOf("نغمة", "بيب", "جرس هادئ", "إنذار حاد", "صوت ينطق") else listOf("Chime", "Beeps", "Soft bell", "Sharp alarm", "Spoken")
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
