package com.carlauncher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carlauncher.core.*
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt

private val GOOD = Color(0xFF2FD9A0); private val WARN = Color(0xFFFFB020); private val BAD = Color(0xFFE5484D); private val SLOW = Color(0xFF4FA8FF)
internal fun scoreColor(s: Int) = if (s >= 85) GOOD else if (s >= 65) WARN else BAD
private fun kmTxt(km: Double) = String.format(Locale.US, if (km < 100) "%.1f" else "%,.0f", km)
/** "42 min" under an hour, then "1:05". */
private fun durTxt(t: Str, sec: Double) = if (sec < 3600) "${maxOf(1, (sec / 60).roundToInt())} ${t.minW}" else "${(sec / 3600).toInt()}:${((sec / 60).toInt() % 60).toString().padStart(2, '0')}"
private fun cal(t: Long) = Calendar.getInstance().apply { timeInMillis = t }
private fun hm(t: Str, ms: Long): String { val c = cal(ms); val h = c.get(Calendar.HOUR).let { if (it == 0) 12 else it }; return "$h:${c.get(Calendar.MINUTE).toString().padStart(2, '0')} ${if (c.get(Calendar.AM_PM) == 0) t.am else t.pm}" }
private fun dayTxt(t: Str, ms: Long): String {
    val a = cal(ms); val n = Clock.cal()
    fun k(c: Calendar) = c.get(Calendar.YEAR) * 1000 + c.get(Calendar.DAY_OF_YEAR)
    if (k(a) == k(n)) return t.today
    n.add(Calendar.DAY_OF_YEAR, -1); if (k(a) == k(n)) return t.yesterday
    return "${t.days[a.get(Calendar.DAY_OF_WEEK) - 1]} ${a.get(Calendar.DAY_OF_MONTH)} ${t.months[a.get(Calendar.MONTH)]}"
}
internal fun distTxt(t: Str, m: Int) = if (m < 1000) "${m / 10 * 10} ${t.m}" else "${kmTxt(m / 1000.0)} ${t.km}"

@Composable
private fun Chip(label: String, on: Boolean, onClick: () -> Unit) {
    val p = LocalPal.current
    Box(Modifier.height(48.dp).clip(CircleShape).background(if (on) p.acc else p.card2).tap(onClick = onClick).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
        T(label, 16.sp, if (on) p.onAcc else p.txt, weight = FontWeight.Bold)
    }
}

/** Tabs shown in the sheet's title row. */
@Composable
internal fun HubTabs(ctl: Ctl) {
    val t = LocalStr.current
    // segmented control
    val p = LocalPal.current
    if (Fonts.modern) Row(Modifier.clip(CircleShape).background(p.card2).padding(4.dp)) {
        listOf(t.trips, t.parked, t.nearby, t.myMarks).forEachIndexed { i, l ->
            val on = ctl.hubTab == i
            Box(Modifier.width(150.dp).height(44.dp).clip(CircleShape).background(if (on) (if (p.light) Color.White else Color(0xFF6A6A70)) else Color.Transparent).tap { ctl.hubTab = i }, contentAlignment = Alignment.Center) { T(l, 16.sp, weight = if (on) FontWeight.Bold else FontWeight.Medium) }
        }
    } else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { listOf(t.trips, t.parked, t.nearby, t.myMarks).forEachIndexed { i, l -> Chip(l, ctl.hubTab == i) { ctl.hubTab = i } } }
}

@Composable
internal fun HubBody(ctl: Ctl, v: View) {
    when (ctl.hubTab) { 0 -> TripsTab(ctl); 1 -> ParkTab(ctl, v); 2 -> NearbyTab(ctl, v); else -> MarksTab(ctl) }
}

@Composable
private fun Empty(text: String) = Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { T(text, 18.sp, LocalPal.current.mut) }

// ================================================================ trips
private class TripsData(val list: List<Trip>, val week: TripSum, val month: TripSum)

@Composable
private fun TripsTab(ctl: Ctl) {
    val p = LocalPal.current; val t = LocalStr.current; val log = Core.engine.trips
    var data by remember { mutableStateOf<TripsData?>(null) }
    LaunchedEffect(log.rev) {
        data = withContext(Dispatchers.IO) {
            val c = Clock.cal().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
            val month = (c.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }.timeInMillis
            c.add(Calendar.DAY_OF_YEAR, -6)
            runCatching { TripsData(log.list(), log.sum(c.timeInMillis), log.sum(month)) }.getOrNull()
        }
    }
    val d = data ?: return
    var sel by remember { mutableStateOf(-1L) }
    var ask by remember { mutableStateOf(0L) }      // delete confirmation: trip id, or -1 for everything
    val cur = d.list.firstOrNull { it.id == sel } ?: d.list.firstOrNull()
    if (cur == null) { Empty(if (ctl.prefs.tripLog) t.noTrips else t.tripLogOff); return }
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.width(410.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) { Sum(t.week, d.week, Modifier.weight(1f)); Sum(t.month, d.month, Modifier.weight(1f)) }
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(d.list, key = { it.id }) { x ->
                    val on = x.id == cur.id
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (on) p.acc.copy(alpha = .2f) else p.card2).tap { sel = x.id; ask = 0 }.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            T(dayTxt(t, x.start), 16.sp, weight = FontWeight.Bold)
                            T("${hm(t, x.start)} · ${kmTxt(x.km)} ${t.km} · ${durTxt(t, x.sec)}", 14.sp, p.mut)
                        }
                        x.score?.let { s -> Ltr { T("$s", 24.sp, scoreColor(s), weight = FontWeight.Bold) } }
                    }
                }
                item { if (ask == -1L) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Btn(t.yesDeleteAll) { log.deleteAll(); ask = 0 }; Chip(t.cancel, false) { ask = 0 } } else Chip(t.deleteAll, false) { ask = -1 } }
            }
        }
        TripDetail(cur, Modifier.weight(1f).fillMaxHeight(), ask == cur.id, { ask = if (it) cur.id else 0 }) { log.delete(cur.id); ask = 0; sel = -1 }
    }
}

@Composable
private fun Sum(label: String, s: TripSum, m: Modifier) {
    val p = LocalPal.current; val t = LocalStr.current
    Column(m.clip(RoundedCornerShape(16.dp)).background(p.card2).padding(horizontal = 14.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { T(label, 14.sp, p.mut); Spacer(Modifier.weight(1f)); s.score?.let { Ltr { T("$it", 18.sp, scoreColor(it), weight = FontWeight.Bold) } } }
        T("${kmTxt(s.km)} ${t.km}", 22.sp, weight = FontWeight.Bold)
        T("${t.trips} ${s.count} · ${durTxt(t, s.sec)}", 13.sp, p.mut)
    }
}

private class PathData(val pts: List<TripPoint>, val roads: List<DoubleArray>)

@Composable
private fun TripDetail(x: Trip, m: Modifier, asking: Boolean, ask: (Boolean) -> Unit, delete: () -> Unit) {
    val p = LocalPal.current; val t = LocalStr.current; val e = Core.engine
    val path by produceState<PathData?>(null, x.id, x.end) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val pts = e.trips.points(x.id)
                if (pts.size < 2) PathData(pts, emptyList()) else {
                    val a = pts.minOf { it.lat }; val b = pts.maxOf { it.lat }; val c = pts.minOf { it.lon }; val d = pts.maxOf { it.lon }
                    val g = maxOf(b - a, d - c, 0.005) * 0.5
                    PathData(pts, e.roads.lines(a - g, c - g, b + g, d + g))
                }
            }.getOrNull()
        }
    }
    Column(m, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(18.dp)).background(p.card2)) {
            path?.let { d ->
                if (d.pts.size < 2) Empty(t.noPath)
                else Spacer(Modifier.fillMaxSize().drawWithCache {
                    val a = d.pts.minOf { it.lat }; val b = d.pts.maxOf { it.lat }; val c = d.pts.minOf { it.lon }; val e2 = d.pts.maxOf { it.lon }
                    val k = cos(Math.toRadians((a + b) / 2)); val pad = 34f
                    val s = minOf((size.width - 2 * pad) / maxOf((e2 - c) * k, 1e-4), (size.height - 2 * pad) / maxOf(b - a, 1e-4))
                    fun at(la: Double, lo: Double) = Offset((size.width / 2 + (lo - (c + e2) / 2) * k * s).toFloat(), (size.height / 2 - (la - (a + b) / 2) * s).toFloat())
                    val roads = Path().apply { d.roads.forEach { r -> val q = at(r[0], r[1]); val w = at(r[2], r[3]); moveTo(q.x, q.y); lineTo(w.x, w.y) } }
                    val cols = listOf(SLOW, GOOD, WARN, BAD); val lines = List(4) { Path() }
                    for (i in 1 until d.pts.size) { val q = at(d.pts[i - 1].lat, d.pts[i - 1].lon); val w = at(d.pts[i].lat, d.pts[i].lon); lines[bucket(d.pts[i].v)].run { moveTo(q.x, q.y); lineTo(w.x, w.y) } }
                    val st = at(d.pts.first().lat, d.pts.first().lon); val en = at(d.pts.last().lat, d.pts.last().lon)
                    onDrawBehind {
                        drawPath(roads, p.mut.copy(alpha = .28f), style = Stroke(1.5f))
                        lines.forEachIndexed { i, l -> drawPath(l, cols[i], style = Stroke(6f, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
                        drawCircle(p.card2, 11f, st); drawCircle(p.txt, 8f, st, style = Stroke(4f))
                        drawCircle(p.card2, 13f, en); drawCircle(p.txt, 9f, en)
                    }
                })
            }
            Ltr {
                Row(Modifier.align(Alignment.BottomCenter).padding(8.dp).clip(RoundedCornerShape(99.dp)).background(p.card.copy(alpha = .85f)).padding(horizontal = 12.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf(SLOW to "0–50", GOOD to "50–90", WARN to "90–120", BAD to "120+").forEach { (c, l) -> Box(Modifier.size(9.dp).clip(CircleShape).background(c)); Spacer(Modifier.width(5.dp)); T(l, 12.sp, p.mut); Spacer(Modifier.width(12.dp)) }
                    T(t.kmh, 12.sp, p.mut)
                }
            }
        }
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.card2).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf(t.distance to "${kmTxt(x.km)} ${t.km}", t.duration to durTxt(t, x.sec), t.avg to "${x.avg.roundToInt()}", t.top to "${x.max.roundToInt()}").forEach { (l, y) -> Column(Modifier.weight(1f)) { T(l, 13.sp, p.mut); T(y, 20.sp, weight = FontWeight.Bold) } }
            if (asking) { Btn(t.yesDelete, delete); Spacer(Modifier.width(8.dp)); Chip(t.cancel, false) { ask(false) } }
            else Box(Modifier.size(44.dp).clip(CircleShape).background(p.line).tap { ask(true) }, contentAlignment = Alignment.Center) { Icon(Ico.TRASH, p.mut, 22.dp) }
        }
        ScoreRow(x)
    }
}

private fun bucket(v: Float) = if (v < 50) 0 else if (v < 90) 1 else if (v <= 120) 2 else 3

/** The automatic driving score and what took points off. */
@Composable
private fun ScoreRow(x: Trip) {
    val p = LocalPal.current; val t = LocalStr.current; val s = x.score
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.card2).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (s == null) { T(t.tooShort, 15.sp, p.mut); return@Row }
        val c = scoreColor(s)
        Ltr {
            Box(Modifier.size(70.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val w = 7f; val sz = Size(size.width - w, size.height - w)
                    drawArc(p.line, 0f, 360f, false, Offset(w / 2, w / 2), sz, style = Stroke(w)); drawArc(c, -90f, 3.6f * s, false, Offset(w / 2, w / 2), sz, style = Stroke(w, cap = StrokeCap.Round))
                }
                T("$s", 25.sp, weight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1.1f)) { T(t.score, 13.sp, p.mut); T(t.scoreWord(s), 18.sp, c, weight = FontWeight.Bold) }
        val over = if (x.limitSec < 30) "--" else "${(x.overSec / x.limitSec * 100).roundToInt()}%"
        listOf(t.hardBrake to "${x.brakes}", t.hardLaunch to "${x.launches}", t.hardTurn to "${x.turns}", t.overTime to over).forEach { (l, y) ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) { T(y, 20.sp, if (y == "0" || y == "0%" || y == "--") p.txt else WARN, weight = FontWeight.Bold); T(l, 12.sp, p.mut) }
        }
    }
}

// ================================================================ QR to the phone
/** Google Maps link as a QR code: the phone's camera opens it (the head unit itself is offline and CarPlay runs on the phone). */
@Composable
private fun QrPane(ctl: Ctl, title: String, sub: String, lat: Double, lon: Double, m: Modifier) {
    val p = LocalPal.current; val t = LocalStr.current
    val la = String.format(Locale.US, "%.6f", lat); val lo = String.format(Locale.US, "%.6f", lon)
    val qr = remember(la, lo) { runCatching { QRCodeWriter().encode("https://www.google.com/maps/search/?api=1&query=$la,$lo", BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 2)) }.getOrNull() }
    Column(m.clip(RoundedCornerShape(18.dp)).background(p.card2).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) { T(title, 20.sp, weight = FontWeight.Bold); T(sub, 14.sp, p.mut) }
        Ltr {
            Canvas(Modifier.size(256.dp).clip(RoundedCornerShape(14.dp)).background(Color.White)) {
                qr?.let { q ->
                    val c = kotlin.math.floor(size.width / q.width); val off = (size.width - c * q.width) / 2
                    for (y in 0 until q.height) for (x in 0 until q.width) if (q.get(x, y)) drawRect(Color.Black, Offset(off + x * c, off + y * c), Size(c, c))
                }
            }
        }
        T(t.scanQr, 14.sp, p.mut)
        Btn(t.openMap) { ctl.system("geo:$la,$lo") }
    }
}

// ================================================================ where did I park
@Composable
private fun ParkTab(ctl: Ctl, v: View) {
    val p = LocalPal.current; val t = LocalStr.current
    val now = ctl.prefs.park
    val past by produceState(emptyList<Trip>(), Core.engine.trips.rev) { value = withContext(Dispatchers.IO) { runCatching { Core.engine.trips.list().take(20) }.getOrDefault(emptyList()) } }
    if (now == null) { Empty(t.noPark); return }
    // the current stop first, then where earlier trips ended
    val spots = remember(now, past) { listOf(now) + past.filter { Astro.distanceM(it.la2, it.lo2, now.first, now.second) > 60 }.map { Triple(it.la2, it.lo2, it.end) } }
    var sel by remember(now) { mutableIntStateOf(0) }
    val s = spots[sel.coerceAtMost(spots.lastIndex)]
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        LazyColumn(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexedSpots(spots) { i, x ->
                val c = i == sel
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (c) p.acc.copy(alpha = .2f) else p.card2).tap { sel = i }.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Ico.PIN, if (i == 0) p.acc else p.mut, 28.dp); Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) { T(if (i == 0) t.lastStop else dayTxt(t, x.third), if (i == 0) 20.sp else 16.sp, weight = FontWeight.Bold); T(if (i == 0) "${dayTxt(t, x.third)} ${hm(t, x.third)}" else hm(t, x.third), 14.sp, p.mut) }
                    if (v.s.hasFix && !v.s.simulated) T(distTxt(t, Astro.distanceM(v.s.lat, v.s.lon, x.first, x.second).toInt()), 15.sp, p.mut)
                }
            }
            item { T(t.parkHint, 13.sp, p.mut) }
        }
        QrPane(ctl, if (sel == 0) t.lastStop else dayTxt(t, s.third), hm(t, s.third), s.first, s.second, Modifier.width(430.dp).fillMaxHeight())
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.itemsIndexedSpots(l: List<Triple<Double, Double, Long>>, row: @Composable (Int, Triple<Double, Double, Long>) -> Unit) = items(l.size) { row(it, l[it]) }

// ================================================================ nearest fuel / mosque
@Composable
private fun NearbyTab(ctl: Ctl, v: View) {
    val p = LocalPal.current; val t = LocalStr.current
    val mosque = ctl.nearMosque
    var list by remember(mosque) { mutableStateOf<List<Place>?>(null) }
    var sel by remember(mosque) { mutableStateOf<Place?>(null) }
    val sim = v.s.simulated; val state = rememberUpdatedState(v.s)
    LaunchedEffect(mosque, sim) {
        while (true) {
            val s = state.value
            val at = if (sim) s.lat to s.lon else Core.engine.here ?: ctl.prefs.lastPos()
            if (at != null) list = withContext(Dispatchers.IO) { runCatching { Core.engine.roads.places(if (mosque) "m" else "f", at.first, at.second, 15) }.getOrDefault(emptyList()) }
            delay(5000)
        }
    }
    val generic = if (mosque) t.mosque else t.fuel
    fun name(x: Place) = (if (t.ar) x.name else x.nameEn) ?: generic
    val l = list
    val cur = l?.firstOrNull { sel != null && it.lat == sel!!.lat && it.lon == sel!!.lon } ?: l?.firstOrNull()
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Chip(t.fuels, !mosque) { ctl.nearMosque = false }; Chip(t.mosques, mosque) { ctl.nearMosque = true } }
            if (l == null || l.isEmpty()) Empty(if (l == null) t.noFix else t.noneNear)
            else LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(l) { x ->
                    val rel = ((x.bearing - v.s.heading) % 360 + 360) % 360
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (x === cur) p.acc.copy(alpha = .2f) else p.card2).tap { sel = x }.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Ltr { Canvas(Modifier.size(34.dp)) { withArrow(rel.toFloat(), p.acc) } }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) { T(name(x), 18.sp, weight = FontWeight.Bold); T(t.side(rel), 14.sp, p.mut) }
                        T(distTxt(t, x.meters), 20.sp, weight = FontWeight.Bold)
                    }
                }
                item { T("${t.straight} · ${t.osm}", 12.sp, p.mut) }
            }
        }
        if (cur != null) QrPane(ctl, name(cur), distTxt(t, cur.meters), cur.lat, cur.lon, Modifier.width(430.dp).fillMaxHeight())
    }
}

internal fun androidx.compose.ui.graphics.drawscope.DrawScope.withArrow(deg: Float, c: Color) {
    val r = size.minDimension / 2; val o = center
    drawCircle(c.copy(alpha = .16f), r, o)
    drawPath(Path().apply { listOf(0f to .68f, 145f to .6f, 180f to .2f, 215f to .6f).forEachIndexed { i, (a, k) -> val q = polar(o, r * k, a + deg - 90); if (i == 0) moveTo(q.x, q.y) else lineTo(q.x, q.y) }; close() }, c)
}

// ================================================================ my marks
@Composable
private fun MarksTab(ctl: Ctl) {
    val p = LocalPal.current; val t = LocalStr.current; val rm = Core.engine.marks
    val here = Core.engine.here
    if (rm.marks.isEmpty() && rm.zones.isEmpty()) { Empty(t.noMarks); return }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(rm.zones, key = { "z${it.id}" }) { z ->
            MarkRow(Ico.TIMER, t.avgCam, "${kmTxt(z.km)} ${t.km}" + dist(t, here, z.la1, z.lo1), { rm.delete(z) }) { T(t.limit, 14.sp, p.mut); Spacer(Modifier.width(8.dp)); Stepper("${z.limit}", { rm.setLimit(z, z.limit - 10) }, { rm.setLimit(z, z.limit + 10) }) }
        }
        items(rm.marks, key = { "m${it.id}" }) { m ->
            MarkRow(if (m.bump) Ico.BUMP else Ico.CAMERA, if (m.bump) t.bump else t.saher, (m.limit?.takeIf { !m.bump }?.let { "${t.limit} $it" } ?: t.myMark) + dist(t, here, m.lat, m.lon), { rm.delete(m) }) {}
        }
    }
}
private fun dist(t: Str, here: Pair<Double, Double>?, la: Double, lo: Double) = here?.let { " · " + distTxt(t, Astro.distanceM(it.first, it.second, la, lo).toInt()) } ?: ""

@Composable
private fun MarkRow(icon: String, title: String, sub: String, onDelete: () -> Unit, extra: @Composable () -> Unit) {
    val p = LocalPal.current; val t = LocalStr.current
    var ask by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.card2).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, p.acc, 30.dp); Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) { T(title, 18.sp, weight = FontWeight.Bold); T(sub, 14.sp, p.mut) }
        extra(); Spacer(Modifier.width(14.dp))
        if (ask) { Btn(t.yesDelete, onDelete); Spacer(Modifier.width(8.dp)); Chip(t.cancel, false) { ask = false } }
        else Box(Modifier.size(46.dp).clip(CircleShape).background(p.line).tap { ask = true }, contentAlignment = Alignment.Center) { Icon(Ico.TRASH, p.mut, 22.dp) }
    }
}

// ================================================================ mark something here
/** Position, heading and limit frozen at the moment the button was pressed: the car keeps moving while the user picks. */
class MarkSpot(val lat: Double, val lon: Double, val heading: Float?, val limit: Int?, val t: Long)

@Composable
internal fun MarkBody(ctl: Ctl) {
    val p = LocalPal.current; val t = LocalStr.current; val rm = Core.engine.marks
    val s = ctl.markSpot
    if (s == null) { Empty(t.noFix); return }
    fun done(msg: String) { ctl.sheet = Sheet.NONE; ctl.system("toast:$msg") }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(Modifier.fillMaxWidth().weight(1.5f), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            BigBtn(Ico.CAMERA, t.camera, Modifier.weight(1f), Color(0xFFFFD60A)) { rm.add(false, s.lat, s.lon, s.heading, s.limit); done("${t.saved}: ${t.camera}") }
            BigBtn(Ico.BUMP, t.bump, Modifier.weight(1f), p.acc) { rm.add(true, s.lat, s.lon, s.heading, null); done("${t.saved}: ${t.bump}") }
        }
        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            if (rm.measuring) BigBtn(Ico.TIMER, t.zoneEnd, Modifier.weight(1f), Color(0xFFFF453A)) { rm.endZone(s.t, s.lat, s.lon); done(t.saved) }
            else BigBtn(Ico.TIMER, t.zoneStart, Modifier.weight(1f), Color(0xFF4DA6FF)) { val h = s.heading; if (h == null) done(t.needMove) else { rm.startZone(s.t, s.lat, s.lon, h, s.limit ?: ctl.prefs.fallbackLimit); done(t.zoneStarted) } }
        }
        T(t.markHint, 14.sp, p.mut)
    }
}

@Composable
private fun BigBtn(icon: String, label: String, m: Modifier, glow: Color, onClick: () -> Unit) {
    // dark glass lit from behind the icon, one colour per meaning
    val p = LocalPal.current
    Column(m.fillMaxHeight().clip(RoundedCornerShape(32.dp)).background(p.card2).background(Brush.radialGradient(listOf(glow.copy(alpha = if (p.light) .30f else .24f), Color.Transparent), radius = 420f)).tap(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(92.dp).clip(CircleShape).background(Brush.verticalGradient(listOf(lerp(glow, Color.White, .25f), glow))), contentAlignment = Alignment.Center) { Icon(icon, Color(0xFF101214), 50.dp, stroke = 2f) }
        Spacer(Modifier.height(12.dp)); T(label, 25.sp, weight = FontWeight.Bold)
    }
}

// ================================================================ banners
@Composable
fun Banners(v: View, ctl: Ctl, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) { CameraBanner(v); AvgBanner(v); NoticeBanner() }
}

/** Live average inside a Saher average-speed section. */
@Composable
private fun AvgBanner(v: View) {
    val a = v.s.avgZone ?: return; val t = LocalStr.current; val e = Core.engine; val marking = !a.done && a.leftM == null
    Island(a.over) {
        RingSign(a.limit, a.leftM?.let { it / (it + a.km.toFloat() * 1000 + 1) } ?: 1f, a.over)
        Spacer(Modifier.width(18.dp))
        Column { T(t.yourAvg, 15.sp, if (a.over) Color.White else Color(0xFFB4B7BD), weight = FontWeight.Medium, lh = 20.sp); Big(if (a.km < 0.05) "--" else "${a.avg}", "") }
        Spacer(Modifier.width(26.dp))
        Column {
            T(if (a.done) t.zoneDone else if (a.leftM != null) "${t.leftW} ${distTxt(t, a.leftM)}" else "${kmTxt(a.km)} ${t.km}", 18.sp, Color.White, weight = FontWeight.Bold, lh = 26.sp)
            T(if (a.done) (if (a.over) t.zoneOver else t.zoneOk) else if (a.keep != null) t.keepTxt(a.keep) else if (a.over) t.slowDown else t.zoneOk, 15.sp, if (a.over) Color.White.copy(alpha = .85f) else Color(0xFF30D158), weight = FontWeight.Medium, lh = 22.sp)
        }
        if (marking) {
            Spacer(Modifier.width(20.dp))
            Box(Modifier.height(54.dp).clip(CircleShape).background(Color.White).tap { e.here?.let { (la, lo) -> e.marks.endZone(android.os.SystemClock.elapsedRealtime(), la, lo) } }.padding(horizontal = 20.dp), contentAlignment = Alignment.Center) { T(t.zoneEnd, 16.sp, Color(0xFF111111), weight = FontWeight.Bold) }
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(54.dp).clip(CircleShape).background(Color.White.copy(alpha = .18f)).tap { e.marks.cancel() }, contentAlignment = Alignment.Center) { Icon(Ico.CLOSE, Color.White, 20.dp, stroke = 2.2f) }
        }
    }
}

@Composable
private fun NoticeBanner() {
    val n = Core.notice ?: return; val acc = LocalPal.current.acc
    Island(false, Modifier.tap { Core.notice = null }) {
        Box(Modifier.size(64.dp).clip(CircleShape).background(acc.copy(alpha = .2f)), contentAlignment = Alignment.Center) { if (n.radio != null) StationLogo(n.radio) else Icon(if (n.info) Ico.CHECK else Ico.MOON, acc, 32.dp, stroke = 2f) }
        Spacer(Modifier.width(18.dp))
        Column { T(n.title, 21.sp, Color.White, weight = FontWeight.Bold, lh = 30.sp); if (n.sub.isNotEmpty()) T(n.sub, 15.sp, Color(0xFFB4B7BD), lh = 21.sp) }
    }
}
