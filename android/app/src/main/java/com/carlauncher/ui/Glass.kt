package com.carlauncher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carlauncher.core.Core

import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import com.carlauncher.core.Place
import kotlinx.coroutines.launch

// ================================================================ 15 · Ultra: two round gauges with a page you swipe between them
private val G_RED = Color(0xFFFF453A); private val G_GREEN = Color(0xFF30D158); private val G_GOLD = Color(0xFFFFD60A); private val G_ORANGE = Color(0xFFFF9F0A)
private const val MAX = 220f

@Composable
private fun Modifier.glass(r: Dp = 34.dp): Modifier {
    val light = LocalPal.current.light
    return clip(RoundedCornerShape(r)).background(if (light) Color.White.copy(alpha = .8f) else Color(0xFF1C1C1E).copy(alpha = .82f))
}

@Composable
internal fun GlassL(v: View, ctl: Ctl) {
    val p = LocalPal.current; val dir = LocalLayoutDirection.current
    val near = nearFuel(v, ctl)
    Box(Modifier.fillMaxSize()) {
        if (ctl.prefs.liveRoad) LiveRoad(v, ctl, Modifier.fillMaxSize()) else Box(Modifier.fillMaxSize().backdrop(p))
        // keeps the clock and the bottom line readable over any sky or road
        Canvas(Modifier.fillMaxSize()) { val k = if (p.light) Color.White else Color.Black; drawRect(Brush.verticalGradient(0f to k.copy(alpha = .5f), .13f to Color.Transparent, .76f to Color.Transparent, 1f to k.copy(alpha = .8f))) }
        // gauges never mirror; the page between them follows the language
        Ltr {
            Row(Modifier.fillMaxSize().padding(start = 22.dp, end = 22.dp, top = 54.dp, bottom = 112.dp), verticalAlignment = Alignment.CenterVertically) {
                SpeedDial(v, ctl, Modifier.size(462.dp))
                CompositionLocalProvider(LocalLayoutDirection provides dir) { Center(v, ctl, near, Modifier.weight(1f).height(462.dp)) }
                CompassDial(v, ctl, Modifier.size(462.dp))
            }
        }
        Status(v, ctl, Modifier.align(Alignment.TopCenter))
        Bottom(v, ctl, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun Status(v: View, ctl: Ctl, m: Modifier) {
    val p = LocalPal.current; val t = LocalStr.current
    Row(m.fillMaxWidth().height(62.dp).padding(horizontal = 30.dp), verticalAlignment = Alignment.CenterVertically) {
        Ltr { Row(verticalAlignment = Alignment.Bottom) { T(v.clock, 30.sp, font = Fonts.inter, weight = FontWeight.SemiBold, lh = 36.sp); Spacer(Modifier.width(5.dp)); T(v.ampm, 14.sp, p.mut, modifier = Modifier.padding(bottom = 3.dp)) } }
        Spacer(Modifier.weight(1f))
        if (v.s.simulated) { T(t.sim, 13.sp, p.onAcc, weight = FontWeight.Bold, modifier = Modifier.clip(CircleShape).background(p.acc).padding(horizontal = 12.dp, vertical = 3.dp)); Spacer(Modifier.width(14.dp)) }
        T(v.date, 16.sp, weight = FontWeight.Medium); T("   ${v.hijri}", 15.sp, p.mut)
        Spacer(Modifier.width(16.dp))
        Box(Modifier.size(9.dp).clip(CircleShape).background(if (v.s.hasFix) G_GREEN else G_RED))
        if (!v.s.hasFix) { Spacer(Modifier.width(8.dp)); T(t.noFix, 14.sp, p.mut) }
    }
}

// ---------------------------------------------------------------- dials
/** The face of a dial: dark disc, thin rim, inner hub. Static, so it sits in its own cached layer. */
internal fun DrawScope.face(p: Pal, r: Float) {
    drawCircle(Brush.verticalGradient(if (p.light) listOf(Color.White, Color(0xFFE6EAEF)) else listOf(mix(p.acc, .10f), mix(p.acc, .30f)), center.y - r, center.y + r), r)
    drawCircle(Brush.verticalGradient(if (p.light) listOf(Color(0xFFC9CED6), Color(0xFFEDF0F3)) else listOf(Color(0xFF6E767C), Color(0xFF23282C)), center.y - r, center.y + r), r, style = Stroke(3f))
}
internal fun DrawScope.hub(p: Pal, hub: Float, ring: Color) {
    drawCircle(if (p.light) Color(0xFFFDFDFE) else Color(0xFF020303), hub)
    drawArc(Brush.verticalGradient(listOf(ring, ring.copy(alpha = .25f)), center.y - hub, center.y + hub), 150f, 240f, false, Offset(center.x - hub + 8, center.y - hub + 8), Size(2 * hub - 16, 2 * hub - 16), style = Stroke(4.5f, cap = StrokeCap.Round))
}
/** Picks the ink for a mark at angle [a]: [on] inside the bright wedge, [out] outside. Only a number sitting on the wedge's edge is drawn in both, clipped; everything else stays a plain draw, which is what a weak GPU likes. */
internal inline fun DrawScope.ink(r: Float, from: Float, sweep: Float, a: Float, text: Boolean, out: Color, on: Color, draw: DrawScope.(Color) -> Unit) {
    val d = ((a - from) % 360 + 360) % 360
    val edge = kotlin.math.abs(d - sweep)
    if (!text || sweep < .3f || edge > 8f && d > 4f && d < 352f) { draw(if (d <= sweep && sweep >= .3f) on else out); return }
    val w = Path().apply { moveTo(center.x, center.y); arcTo(Rect(center, r + 2), from, sweep, false); close() }
    clipPath(w, ClipOp.Difference) { draw(out) }; clipPath(w) { draw(on) }
}
internal fun mix(c: Color, k: Float) = Color(c.red * k, c.green * k, c.blue * k)
private fun DrawScope.label(l: TextLayoutResult, at: Offset, c: Color) = drawText(l, c, Offset(at.x - l.size.width / 2f, at.y - l.size.height / 2f))

/** Needle sweep when the launcher starts, like an instrument cluster waking up. Runs once. */
private object Wake { var done = false; val k = androidx.compose.animation.core.Animatable(0f) }

@Composable
private fun SpeedDial(v: View, ctl: Ctl, m: Modifier) {
    val p = LocalPal.current; val t = LocalStr.current; val tm = rememberTextMeasurer(24)
    val nums = remember { (0..MAX.toInt() step 20).map { tm.measure("$it", TextStyle(fontFamily = Fonts.inter, fontWeight = FontWeight.SemiBold, fontSize = 19.sp)) } }
    val over = v.over; val limit = v.limit
    LaunchedEffect(Unit) { if (!Wake.done) { Wake.done = true; kotlinx.coroutines.delay(250); Wake.k.animateTo(1f, androidx.compose.animation.core.tween(850)); Wake.k.animateTo(0f, androidx.compose.animation.core.tween(750)) } }
    Box(m, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) { face(p, size.minDimension / 2 - 4) }
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2 - 12; val h = r * .56f; val w = r - h; val mid = (r + h) / 2
            val f = maxOf(Live.speed / MAX, Wake.k.value).coerceIn(0f, 1f)
            // the swept wedge: bright metal, or red over the limit
            val fill = if (over) listOf(Color(0xFFFF6A5E), Color(0xFFB3170F)) else if (p.light) listOf(p.acc, mix(p.acc, .72f)) else listOf(Color.White, Color(0xFFB9C4C4), mix(p.acc, .55f))
            if (f > .001f) drawArc(Brush.verticalGradient(fill, center.y - r, center.y + r), 135f, 270f * f, false, Offset(center.x - mid, center.y - mid), Size(2 * mid, 2 * mid), style = Stroke(w))
            val out = if (p.light) Color(0xFF2A2D31) else Color.White; val on = if (over || p.light) Color.White else Color.Black
            for (i in 0..44) {
                val a = 135f + 270f * i / 44f; val big = i % 4 == 0
                ink(r, 135f, 270f * f, a, false, out, on) { drawLine(it.copy(alpha = if (big) .95f else .5f), polar(center, r - (if (big) 15 else 9), a), polar(center, r - 1, a), if (big) 3f else 1.8f) }
                val la = if (i == 0) a + 7 else a      // the 0 sits just inside, clear of the wedge's straight edge
                if (big) ink(r, 135f, 270f * f, la, true, out, on) { label(nums[i / 4], polar(center, r - 38, la), it) }
            }
            // the road's limit, on the rim
            val la = 135f + (limit / MAX).coerceIn(0f, 1f) * 270f
            drawLine(if (over) Color.White else G_RED, polar(center, r - 20, la), polar(center, r + 5, la), 7f, StrokeCap.Round)
            hub(p, h, if (over) G_RED else p.acc)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            T("${v.speed}", 112.sp, if (over) G_RED else p.txt, Fonts.inter, FontWeight.SemiBold, lh = 112.sp)
            T(t.kmh, 19.sp, p.mut, weight = FontWeight.Medium)
        }
        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp)) { LimitSign(limit, over, 74.dp, Fonts.inter) }
    }
}

/** Direction of travel. The rose turns under a fixed pointer; the gold dot is the Qibla. */
@Composable
private fun CompassDial(v: View, ctl: Ctl, m: Modifier) {
    val p = LocalPal.current; val t = LocalStr.current; val tm = rememberTextMeasurer(24)
    val names = remember(t) { (0 until 8).map { i -> val main = i % 2 == 0
        tm.measure(if (main) t.rose[i / 2] else "${i * 45}", TextStyle(fontFamily = if (main) Fonts.text else Fonts.inter, fontWeight = if (main) FontWeight.Bold else FontWeight.SemiBold, fontSize = if (main) 27.sp else 17.sp)) } }
    Box(m, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) { face(p, size.minDimension / 2 - 4) }
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2 - 12; val h = r * .56f; val w = r - h; val mid = (r + h) / 2; val head = Live.heading + Wake.k.value * 180
            // the way we are facing
            drawArc(Brush.verticalGradient(if (p.light) listOf(p.acc, mix(p.acc, .8f)) else listOf(Color.White, Color(0xFFB9C4C4)), center.y - r, center.y), 247.5f, 45f, false, Offset(center.x - mid, center.y - mid), Size(2 * mid, 2 * mid), style = Stroke(w))
            val out = if (p.light) Color(0xFF2A2D31) else Color.White; val on = if (p.light) Color.White else Color.Black
            for (i in 0 until 72) {
                val a = i * 5 - head - 90; val big = i % 9 == 0
                ink(r, 247.5f, 45f, a, false, out, on) { drawLine(if (i == 0) G_RED else it.copy(alpha = if (big) .95f else .45f), polar(center, r - (if (big) 15 else 9), a), polar(center, r - 1, a), if (big) 3.5f else 1.8f) }
                if (big) ink(r, 247.5f, 45f, a, true, out, on) { label(names[i / 9], polar(center, r - 45, a), if (i == 0) G_RED else it.copy(alpha = if (i % 18 == 0) 1f else .65f)) }
            }
            val q = polar(center, r - 5, Live.qRel(v.qibla) - 90)
            drawCircle(Color.Black.copy(alpha = .55f), 15f, q); drawCircle(G_GOLD, 10f, q)
            hub(p, h, p.acc)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            T(v.hdgName, 40.sp, weight = FontWeight.Bold)
            T("${v.hdg}°", 25.sp, p.mut, Fonts.inter, FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(9.dp).clip(CircleShape).background(G_GOLD)); Spacer(Modifier.width(7.dp)); T("${t.qibla} ${v.qRel}", 15.sp, p.mut, weight = FontWeight.Medium) }
        }
    }
}

// ---------------------------------------------------------------- the page between the dials
@Composable
private fun Center(v: View, ctl: Ctl, near: Place?, m: Modifier) {
    val p = LocalPal.current; val radio = ctl.nowPlaying.radio
    val st = rememberPagerState { 5 }; val scope = rememberCoroutineScope()
    // a station was just recognised: bring its logo up at once
    LaunchedEffect(radio?.label) { if (radio != null) st.animateScrollToPage(2) }
    Column(m, horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(st, Modifier.weight(1f).fillMaxWidth(), pageSpacing = 20.dp) { i -> 
            // page 0 leaves the road clear; the others lay a dark sheet of glass over it
            if (i > 0) Box(Modifier.fillMaxSize().padding(bottom = 4.dp).clip(RoundedCornerShape(34.dp)).background(if (p.light) Color.White.copy(alpha = .94f) else Color(0xFF0A0E10).copy(alpha = .94f)).padding(horizontal = 6.dp)) { when (i) { 1 -> TripPage(v, ctl); 2 -> RadioPage(ctl); 3 -> NearPage(v, ctl, near); else -> PrayerPage(v) } } }
        Row {
            listOf(Ico.ROAD, Ico.ROUTE, Ico.RADIO, Ico.PIN, Ico.MOON).forEachIndexed { i, ic ->
                val on = st.currentPage == i
                Box(Modifier.size(60.dp, 56.dp).tap { scope.launch { st.animateScrollToPage(i) } }, contentAlignment = Alignment.Center) {
                    Box(Modifier.size(44.dp).clip(CircleShape).background(if (on) p.txt.copy(alpha = .22f) else (if (p.light) Color.White else Color.Black).copy(alpha = .45f)), contentAlignment = Alignment.Center) { Icon(ic, if (on) p.txt else p.txt.copy(alpha = .65f), 23.dp, stroke = 2f) }
                }
            }
        }
    }
}

@Composable
private fun Page(title: String, onTap: (() -> Unit)?, content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxSize().clip(RoundedCornerShape(30.dp)).let { if (onTap != null) it.tap(onClick = onTap) else it }.padding(horizontal = 6.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        T(title, 21.sp, weight = FontWeight.Bold); Spacer(Modifier.height(12.dp)); content()
    }

@Composable
private fun Line(icon: String, label: String, value: String, on: Boolean = false, tint: Color? = null, onTap: (() -> Unit)? = null) {
    val p = LocalPal.current
    Row(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(16.dp)).background(if (on) p.txt.copy(alpha = .12f) else Color.Transparent).let { if (onTap != null) it.tap(onClick = onTap) else it }.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, tint ?: p.txt, 23.dp, stroke = 2f); Spacer(Modifier.width(11.dp)); T(label, 18.sp, weight = FontWeight.Medium); Spacer(Modifier.weight(1f)); Spacer(Modifier.width(8.dp)); T(value, 18.sp, if (on) p.txt else p.mut, weight = FontWeight.Medium)
    }
}

@Composable
internal fun TripPage(v: View, ctl: Ctl) {
    val t = LocalStr.current; val score = if (v.s.simulated) null else Core.engine.trips.current?.score
    Page(t.trip, { ctl.hubTab = 0; ctl.sheet = Sheet.HUB }) {
        Line(Ico.ROUTE, t.distance, "${v.dist} ${t.km}"); Line(Ico.CLOCK, t.duration, v.dur); Line(Ico.GAUGE, t.avg, "${v.avg} ${t.kmh}")
        if (score != null) Line(Ico.STAR, t.driving, "$score", tint = scoreColor(score)) else Line(Ico.GAUGE, t.top, "${v.vmax} ${t.kmh}")
        Box(Modifier.height(48.dp).tap { ctl.resetTrip() }.padding(horizontal = 18.dp), contentAlignment = Alignment.Center) { T(t.reset, 16.sp, LocalPal.current.acc, weight = FontWeight.Medium) }
    }
}

@Composable
internal fun RadioPage(ctl: Ctl) {
    val p = LocalPal.current; val t = LocalStr.current; val r = ctl.nowPlaying.radio
    Column(Modifier.fillMaxSize().tap({ ctl.system("radiopick") }) { ctl.system("radio") }, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(218.dp).clip(RoundedCornerShape(30.dp)).background(Brush.verticalGradient(listOf(Color(0xFFFF7A6B), Color(0xFFE8271C)))), contentAlignment = Alignment.Center) { if (r != null) StationLogo(r) else Icon(Ico.RADIO, Color.White, 104.dp, stroke = 1.3f) }
        Spacer(Modifier.height(12.dp))
        T(r?.let { it.station?.name(t.ar) ?: it.label } ?: t.radio, 25.sp, weight = FontWeight.Bold)
        T(if (r == null) t.tapToOpen else if (r.station != null) r.label else t.onAir, 16.sp, p.mut)
        if (r != null) Ltr { Row(Modifier.padding(top = 6.dp)) { Plain(Ico.PREV) { ctl.media("prev") }; Spacer(Modifier.width(34.dp)); Plain(Ico.NEXT) { ctl.media("next") } } }
    }
}

@Composable
private fun Plain(icon: String, onClick: () -> Unit) = Box(Modifier.size(58.dp).clip(CircleShape).background(LocalPal.current.txt.copy(alpha = .1f)).tap(onClick = onClick), contentAlignment = Alignment.Center) { Icon(icon, LocalPal.current.txt, 27.dp, fill = true) }

/** Nearest fuel station, refreshed every 10 s off the UI thread. */
@Composable
internal fun nearFuel(v: View, ctl: Ctl): Place? {
    val s = rememberUpdatedState(v.s); var near by remember { mutableStateOf<Place?>(null) }
    LaunchedEffect(Unit) {
        while (true) {
            val x = s.value; val at = if (x.simulated) x.lat to x.lon else Core.engine.here ?: ctl.prefs.lastPos()
            if (at != null) near = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { Core.engine.roads.places("f", at.first, at.second, 1).firstOrNull() }.getOrNull() }
            kotlinx.coroutines.delay(10_000)
        }
    }
    return near
}

@Composable
internal fun NearPage(v: View, ctl: Ctl, n: Place?) {
    val p = LocalPal.current; val t = LocalStr.current; val rel = n?.let { ((it.bearing - v.s.heading) % 360 + 360) % 360 }
    fun open(tab: Int, mosque: Boolean = false) { ctl.hubTab = tab; ctl.nearMosque = mosque; ctl.sheet = Sheet.HUB }
    Page(t.nearby, null) {
        Column(Modifier.fillMaxWidth().glass(26.dp).tap { open(2) }.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Ico.FUEL, G_ORANGE, 30.dp, stroke = 2f); Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) { T((if (t.ar) n?.name else n?.nameEn) ?: t.fuel, 18.sp, weight = FontWeight.Bold); if (n == null || rel == null) T(t.noFix, 15.sp, p.mut) else T("${distTxt(t, n.meters)} · ${t.side(rel)}", 15.sp, p.mut) }
                if (rel != null) Ltr { Canvas(Modifier.size(42.dp)) { withArrow(rel.toFloat(), G_ORANGE) } }
            }
        }
        Spacer(Modifier.height(8.dp))
        Line(Ico.MOON, t.mosques, "", tint = Color(0xFF30B0C7)) { open(2, true) }
        Line(Ico.PIN, t.parked, "", tint = Color(0xFF0A84FF)) { open(1) }
        Line(Ico.PIN_ADD, t.markHere, "", tint = G_GREEN) { ctl.openMark() }
    }
}

@Composable
internal fun PrayerPage(v: View) {
    val t = LocalStr.current
    Page("${v.prName} · ${t.inW} ${v.prIn}", null) { v.prayerTimes.forEachIndexed { i, x -> Line(Ico.MOON, t.prayers[i], v.hm(x), on = i == v.nextIdx, tint = Color(0xFF30B0C7)) } }
}

// ---------------------------------------------------------------- bottom: odometer · three apps · mark
@Composable
private fun Bottom(v: View, ctl: Ctl, m: Modifier) {
    val p = LocalPal.current; val t = LocalStr.current; val due = v.maintDue.isNotEmpty()
    Box(m.fillMaxWidth().height(116.dp).padding(horizontal = 30.dp)) {
        Row(Modifier.align(Alignment.CenterStart).height(56.dp).tap { ctl.sheet = Sheet.OIL }, verticalAlignment = Alignment.CenterVertically) {
            if (due) { Box(Modifier.size(9.dp).clip(CircleShape).background(G_ORANGE)); Spacer(Modifier.width(9.dp)) }
            T("${v.odo} ${t.km}", 19.sp, weight = FontWeight.Medium)
        }
        Dock(ctl, Modifier.align(Alignment.Center).height(100.dp))
        T("${t.altitude} ${v.alt} ${t.m}", 19.sp, p.txt, weight = FontWeight.Medium, modifier = Modifier.align(Alignment.CenterEnd))
    }
}
