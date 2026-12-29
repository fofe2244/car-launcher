package com.carlauncher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*

internal val RED = Color(0xFFE5484D)
internal val GOLD = Color(0xFFE8C872)

@Composable
fun Dashboard(layout: Int, v: View, ctl: Ctl) {
    when (layout) {
        1 -> CockpitL(v, ctl); 2 -> CalmL(v, ctl); 3 -> SplitL(v, ctl); 4 -> ClassicL(v, ctl)
        5 -> WidgetsL(v, ctl); 6 -> RallyL(v, ctl); 7 -> PulseL(v, ctl); 8 -> MinimalL(v, ctl)
        9 -> NeonL(v, ctl); 10 -> GridL(v, ctl); 11 -> AeroL(v, ctl); 12 -> DataL(v, ctl); VICE -> ViceL(v, ctl); GLASS -> GlassL(v, ctl); else -> OrbitL(v, ctl)
    }
}

/** Shared frame: top bar, the layout's body, bottom dock (brightness lives in Settings). */
@Composable
internal fun Frame(v: View, ctl: Ctl, num: FontFamily, dockH: Dp = 100.dp, dockRow: Boolean = false,
                  top: (@Composable () -> Unit)? = null, body: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (top != null) top() else TopBar(v, ctl, num)
        Column(Modifier.weight(1f).fillMaxWidth(), content = body)
        Dock(ctl, Modifier.fillMaxWidth().height(dockH), row = dockRow)
    }
}

internal fun DrawScope.label(tm: TextMeasurer, s: String, at: Offset, color: Color, size: Float, font: FontFamily, weight: FontWeight = FontWeight.SemiBold) {
    val r = tm.measure(s, TextStyle(color = color, fontSize = size.sp, fontFamily = font, fontWeight = weight))
    drawText(r, topLeft = Offset(at.x - r.size.width / 2f, at.y - r.size.height / 2f))
}

internal fun polar(c: Offset, r: Float, deg: Float) = Offset(c.x + r * cos(Math.toRadians(deg.toDouble())).toFloat(), c.y + r * sin(Math.toRadians(deg.toDouble())).toFloat())

/** Metal fill of a swept gauge: bright at the top, sinking into the accent. Red over the limit. */
internal fun DrawScope.sweep(p: Pal, over: Boolean, r: Float, tinted: Boolean = false, cy: Float = center.y) = Brush.verticalGradient(
    if (over) listOf(Color(0xFFFF6A5E), Color(0xFFB3170F)) else if (tinted || p.light) listOf(lerp(p.acc, Color.White, if (p.light) .12f else .45f), p.acc, mix(p.acc, .72f)) else listOf(Color.White, Color(0xFFB9C4C4), mix(p.acc, .55f)), cy - r, cy + r)

/** 270° speed gauge, 0–240 km/h. With [labels]: a full instrument face with a metal wedge. Without: a slim luminous ring for small tiles. */
internal fun DrawScope.speedArc(tm: TextMeasurer, v: View, p: Pal, font: FontFamily, width: Float = 26f, labels: Boolean = true) {
    val f = (Live.speed / 240f).coerceIn(0f, 1f); val la = 135f + (v.limit / 240f).coerceIn(0f, 1f) * 270f
    if (!labels) {
        val c = center; val w = width * .8f; val r = size.minDimension / 2 - width; val tl = Offset(c.x - r, c.y - r); val sz = Size(2 * r, 2 * r); val st = Stroke(w, cap = StrokeCap.Round)
        drawArc((if (v.over) RED else p.acc).copy(alpha = .18f), 135f, 270f, false, tl, sz, style = st)
        if (f > .002f) drawArc(sweep(p, v.over, r, tinted = true), 135f, 270f * f, false, tl, sz, style = st)
        drawLine(if (v.over) Color.White else RED, polar(c, r - w / 2 - 3, la), polar(c, r + w / 2 + 3, la), 5f, StrokeCap.Round)
        return
    }
    val full = size.minDimension / 2; val r = full - 12; val h = r * .57f; val m = (r + h) / 2
    face(p, full - 4)
    if (f > .001f) drawArc(sweep(p, v.over, r), 135f, 270f * f, false, Offset(center.x - m, center.y - m), Size(2 * m, 2 * m), style = Stroke(r - h))
    val out = if (p.light) Color(0xFF2A2D31) else Color.White; val on = if (v.over || p.light) Color.White else Color.Black
    for (k in 0..240 step 5) {
        val a = 135f + k / 240f * 270f; val big = k % 20 == 0
        ink(r, 135f, 270f * f, a, false, out, on) { drawLine(it.copy(alpha = if (big) .95f else .45f), polar(center, r - (if (big) 14 else 8), a), polar(center, r - 1, a), if (big) 2.8f else 1.6f) }
        val at = if (k == 0) a + 7 else a
        if (big) ink(r, 135f, 270f * f, at, true, out, on) { label(tm, "$k", polar(center, r - 34, at), it, 16f, font) }
    }
    drawLine(if (v.over) Color.White else RED, polar(center, r - 18, la), polar(center, r + 5, la), 6f, StrokeCap.Round)
    hub(p, h, if (v.over) RED else p.acc)
}

// ================================================================ 1 · Orbit
@Composable
private fun OrbitL(v: View, ctl: Ctl) {
    val p = LocalPal.current; val t = LocalStr.current; val n = Fonts.orbit; val tm = rememberTextMeasurer(cacheSize = 96)
    Frame(v, ctl, n) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(Modifier.weight(1f).fillMaxWidth().card(p).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Label(t.gforce)
                        Ltr { T(v.f2(v.gTot) + " G", 46.sp, font = n, weight = FontWeight.SemiBold) }
                        T("${t.long} ${v.f2(v.s.gLong)} · ${t.lat} ${v.f2(v.s.gLat)}", 13.sp, p.mut)
                    }
                    Canvas(Modifier.size(100.dp)) { gBall(v, p.line, p.acc) }
                }
                TripCard(v, ctl, n, Modifier.weight(1f).fillMaxWidth())
            }
            Box(Modifier.width(420.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
                Ltr { Canvas(Modifier.size(420.dp)) { speedArc(tm, v, p, n) } }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    T("${v.speed}", 96.sp, if (v.over) RED else p.txt, n, FontWeight.SemiBold, lh = 98.sp)
                    T(t.kmh, 16.sp, p.mut)
                }
                Box(Modifier.align(Alignment.Center).padding(top = 318.dp)) { LimitSign(v.limit, v.over, 62.dp, n) }
            }
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                HeadingCard(v, n, Modifier.weight(1f).fillMaxWidth())
                AltCard(v, n, Modifier.weight(1f).fillMaxWidth())
            }
        }
    }
}

@Composable
internal fun TripCard(v: View, ctl: Ctl, n: FontFamily, modifier: Modifier) {
    val p = LocalPal.current; val t = LocalStr.current
    Column(modifier.card(p).padding(18.dp), verticalArrangement = Arrangement.SpaceBetween) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label(t.trip); Spacer(Modifier.weight(1f))
            T(t.reset, 13.sp, modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(p.card2).tap { ctl.resetTrip() }.padding(horizontal = 12.dp, vertical = 6.dp))
        }
        Row { Stat(t.distance, v.dist, t.km, n, Modifier.weight(1f)); Stat(t.duration, v.dur, "", n, Modifier.weight(1f)) }
        Row { Stat(t.avg, v.avg, "", n, Modifier.weight(1f)); Stat(t.top, v.vmax, "", n, Modifier.weight(1f)) }
    }
}

@Composable
internal fun Stat(lab: String, value: String, unit: String, n: FontFamily, modifier: Modifier = Modifier, size: Int = 30) {
    val p = LocalPal.current
    Column(modifier) { T(lab, 12.sp, p.mut); Row(verticalAlignment = Alignment.Bottom) { Ltr { T(value, size.sp, font = n, weight = FontWeight.SemiBold) }; if (unit.isNotEmpty()) { Spacer(Modifier.width(4.dp)); T(unit, 13.sp, p.mut) } } }
}

@Composable
internal fun HeadingCard(v: View, n: FontFamily, modifier: Modifier) {
    val p = LocalPal.current; val t = LocalStr.current
    Row(modifier.card(p).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Label(t.heading)
            Ltr { T("${v.hdg}°", 50.sp, font = n, weight = FontWeight.SemiBold) }
            T(v.hdgName, 14.sp, p.mut)
            T("${t.qibla} ${v.qRel}", 14.sp, GOLD)
        }
        Canvas(Modifier.size(110.dp)) { miniCompass(v, p.line, p.acc, p.txt) }
    }
}

@Composable
internal fun AltCard(v: View, n: FontFamily, modifier: Modifier) {
    val p = LocalPal.current; val t = LocalStr.current
    Column(modifier.card(p).padding(18.dp)) {
        Row { Label(t.altitude); Spacer(Modifier.weight(1f)); T("${t.pitch} ${v.gradeTxt}", 14.sp, if (v.grade >= 0) Color(0xFF2FD9A0) else Color(0xFFFF8A3D)) }
        Row(verticalAlignment = Alignment.Bottom) { Ltr { T(v.alt, 50.sp, font = n, weight = FontWeight.SemiBold) }; Spacer(Modifier.width(6.dp)); T(t.aboveSea, 13.sp, p.mut, modifier = Modifier.padding(bottom = 8.dp)) }
        Canvas(Modifier.fillMaxWidth().weight(1f)) { spark(v.s.altHist, p.acc) }
    }
}

// ================================================================ 2 · Cockpit (two segmented gauges + trip path)
internal fun DrawScope.segRing(frac: Float, p: Pal, color: Color, segs: Int = 40, center0: Boolean = false) {
    val c = center; val r = size.minDimension / 2 - 14
    for (i in 0 until segs) {
        val a = 135f + i * 270f / segs
        val on = if (center0) { val mid = segs / 2; val k = (frac * mid).roundToInt(); if (k >= 0) i in mid until mid + k else i in mid + k until mid } else i < (frac * segs).roundToInt()
        // lit segments brighten towards the tip
        drawLine(if (on) lerp(color, Color.White, if (p.light) 0f else .55f * i / segs) else color.copy(alpha = .13f), polar(c, r - 22, a + 1.5f), polar(c, r, a + 1.5f), if (segs > 50) 7f else 9f, StrokeCap.Round)
    }
}

@Composable
private fun CockpitL(v: View, ctl: Ctl) {
    val p = LocalPal.current; val t = LocalStr.current; val n = Fonts.tech
    Frame(v, ctl, n) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.width(330.dp).fillMaxHeight().card(p), contentAlignment = Alignment.Center) {
                Ltr { Canvas(Modifier.size(300.dp)) { segRing(Live.speed / 240f, p, if (v.over) RED else p.acc) } }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    T("${v.speed}", 96.sp, if (v.over) RED else p.txt, n, FontWeight.SemiBold, lh = 96.sp); T(t.kmh, 15.sp, p.mut)
                    Spacer(Modifier.height(8.dp)); LimitSign(v.limit, v.over, 40.dp, n)
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.weight(1f).fillMaxWidth().card(p)) {
                    TripStats(v, big = true)
                }
                Row(Modifier.height(120.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(Modifier.weight(1f).fillMaxHeight().card(p).padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.Center) { Label(t.heading); Ltr { T("${v.hdg}°", 34.sp, font = n, weight = FontWeight.SemiBold) }; T(v.hdgName, 13.sp, p.mut) }
                    Column(Modifier.weight(1f).fillMaxHeight().card(p).padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.Center) { Label(t.qibla); T(v.qRel, 25.sp, GOLD, weight = FontWeight.Bold) }
                    Column(Modifier.weight(1f).fillMaxHeight().card(p).padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.Center) { Label(t.altitude); Ltr { T("${v.alt} ${t.m}", 30.sp, font = n, weight = FontWeight.SemiBold) }; T(v.gradeTxt, 13.sp, p.mut) }
                }
            }
            Box(Modifier.width(330.dp).fillMaxHeight().card(p), contentAlignment = Alignment.Center) {
                Ltr { Canvas(Modifier.size(300.dp)) { segRing(Live.gLong.coerceIn(-1f, 1f), p, if (Live.gLong < 0) Color(0xFFFF8A3D) else p.acc, center0 = true) } }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Ltr { T(v.f2(v.s.gLong), 72.sp, font = n, weight = FontWeight.SemiBold, lh = 72.sp) }; T("G · ${t.long}", 15.sp, p.mut)
                    Spacer(Modifier.height(4.dp)); T("${t.lat} ${v.f2(v.s.gLat)}", 14.sp, p.mut)
                }
            }
        }
    }
}

// ================================================================ 3 · Calm
@Composable
private fun CalmL(v: View, ctl: Ctl) {
    val p = LocalPal.current; val t = LocalStr.current; val n = Fonts.calm
    Frame(v, ctl, Fonts.text, dockH = 84.dp, dockRow = true) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Column(Modifier.weight(1.4f).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                Ltr {
                    Row(verticalAlignment = Alignment.Bottom) {
                        T("${v.speed}", 210.sp, if (v.over) RED else p.txt, n, FontWeight.Light, lh = 200.sp)
                        Spacer(Modifier.width(12.dp)); Column(Modifier.padding(bottom = 34.dp)) { T(t.kmh, 20.sp, p.mut); Spacer(Modifier.height(10.dp)); LimitSign(v.limit, v.over, 48.dp) }
                    }
                }
                Ltr {
                    Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(p.card2)) {
                        val barC = if (v.over) RED else p.acc
                        Box(Modifier.fillMaxSize().drawBehind { drawRect(barC, size = Size(size.width * (Live.speed / 200f).coerceIn(0f, 1f), size.height)) })
                        Box(Modifier.fillMaxWidth((v.limit / 200f).coerceIn(0f, 1f)).fillMaxHeight()) { Box(Modifier.align(Alignment.CenterEnd).width(3.dp).fillMaxHeight().background(RED)) }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(36.dp)) {
                    Stat(t.heading, "${v.hdg}° ${v.hdgName}", "", Fonts.text, size = 22)
                    Stat(t.altitude, "${v.alt} ${t.m}", "", Fonts.text, size = 22)
                    Stat(t.trip, "${v.dist} ${t.km}", "", Fonts.text, size = 22)
                    Column { T(t.qibla, 12.sp, p.mut); T(v.qRel, 22.sp, GOLD) }
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.weight(1f).fillMaxWidth().card(p, 26.dp)) {
                    TripStats(v, big = true)
                }
                RadioTile(ctl, Modifier.height(120.dp).fillMaxWidth().card(p, 26.dp))
            }
        }
    }
}

@Composable
fun MediaButtons(ctl: Ctl, s: Dp) {
    val p = LocalPal.current
    Ltr {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(s).clip(CircleShape).background(p.card2).tap { ctl.media("prev") }, contentAlignment = Alignment.Center) { Icon(Ico.PREV, p.txt, s * 0.45f, fill = true) }
            Box(Modifier.size(s * 1.15f).clip(CircleShape).background(p.acc).tap { ctl.media("play") }, contentAlignment = Alignment.Center) { Icon(if (ctl.nowPlaying.playing) Ico.PAUSE else Ico.PLAY, p.onAcc, s * 0.5f, fill = true) }
            Box(Modifier.size(s).clip(CircleShape).background(p.card2).tap { ctl.media("next") }, contentAlignment = Alignment.Center) { Icon(Ico.NEXT, p.txt, s * 0.45f, fill = true) }
        }
    }
}

// ================================================================ 4 · Split (big launcher window for Maps/CarPlay + gauge strip)
@Composable
private fun SplitL(v: View, ctl: Ctl) {
    val p = LocalPal.current; val t = LocalStr.current; val n = Fonts.split; val tm = rememberTextMeasurer(cacheSize = 96)
    Frame(v, ctl, n, dockH = 72.dp, dockRow = true) {
        Ltr {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(Modifier.width(300.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.weight(1f).fillMaxWidth().card(p), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.size(250.dp)) { speedArc(tm, v, p, n, 18f, labels = false) }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) { T("${v.speed}", 84.sp, if (v.over) RED else p.txt, n, FontWeight.SemiBold, lh = 84.sp); T("${t.kmh} · ${t.limit} ${v.limit}", 13.sp, p.mut) }
                    }
                    Row(Modifier.heightIn(min = 110.dp).fillMaxWidth().card(p).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Canvas(Modifier.size(80.dp)) { miniCompass(v, p.line, p.acc, p.txt) }
                        Spacer(Modifier.width(12.dp))
                        Column { T("${v.hdg}° ${v.hdgName}", 22.sp, font = n, weight = FontWeight.SemiBold); T("${t.qibla} ${v.qRel}", 13.sp, GOLD); T("${v.alt} ${t.m} · ${v.gradeTxt}", 13.sp, p.mut) }
                    }
                }
                CompositionLocalDir {
                    val near = nearFuel(v, ctl)
                    listOf<@Composable () -> Unit>({ TripPage(v, ctl) }, { RadioPage(ctl) }, { NearPage(v, ctl, near) }).forEach { page -> Box(Modifier.weight(1f).fillMaxHeight().card(p, 24.dp).padding(12.dp)) { page() } }
                }
            }
        }
    }
}

// ================================================================ 5 · Classic (analog needles)
internal fun DrawScope.dial(tm: TextMeasurer, p: Pal, font: FontFamily, maxV: Int, major: Int, minor: Int, value: Float, red: Int?) {
    val c = center; val full = size.minDimension / 2; val r = full - 10
    face(p, full - 4)
    if (red != null) { val a1 = 135f + red.toFloat() / maxV * 270f; drawArc(RED, a1, 405f - a1, false, Offset(c.x - r + 4, c.y - r + 4), Size(2 * r - 8, 2 * r - 8), style = Stroke(4f)) }
    var k = 0
    while (k <= maxV) {
        val a = 135f + k.toFloat() / maxV * 270f; val big = k % major == 0
        drawLine(p.txt.copy(alpha = if (big) .95f else .4f), polar(c, r - (if (big) 28 else 20), a), polar(c, r - 10, a), if (big) 3.2f else 1.6f)
        if (big) label(tm, "$k", polar(c, r - 50, a), p.txt, 20f, font)
        k += minor
    }
    drawCircle(Brush.radialGradient(listOf(p.acc.copy(alpha = .22f), Color.Transparent), c, r * .62f), r * .62f, c)
    // needle: white blade with an accent spine, under a domed cap
    rotate(135f + (value / maxV).coerceIn(0f, 1.02f) * 270f, c) {
        drawPath(Path().apply { moveTo(c.x - 34, c.y - 5); lineTo(c.x + r - 24, c.y - 1.6f); lineTo(c.x + r - 24, c.y + 1.6f); lineTo(c.x - 34, c.y + 5); close() }, if (p.light) p.acc else Color.White)
        drawLine(p.acc, Offset(c.x + r * .45f, c.y), Offset(c.x + r - 24, c.y), 3.4f)
    }
    drawCircle(Brush.verticalGradient(listOf(Color(0xFF8B9299), Color(0xFF16181A)), c.y - 24, c.y + 24), 24f, c); drawCircle(Color(0xFF0A0B0C), 18f, c); drawCircle(p.acc, 5f, c)
}

internal fun DrawScope.rose(tm: TextMeasurer, v: View, p: Pal, font: FontFamily) {
    val c = center; val full = size.minDimension / 2; val r = full - 10; val rot = -Live.heading - 90
    face(p, full - 4)
    for (d in 0 until 360 step 5) { val big = d % 30 == 0; drawLine(if (d == 0) RED else p.txt.copy(alpha = if (big) .95f else .35f), polar(c, r - (if (big) 28 else 18), d + rot), polar(c, r - 8, d + rot), if (big) 3f else 1.5f) }
    v.t.rose.forEachIndexed { i, s -> label(tm, s, polar(c, r - 54, i * 90 + rot), if (i == 0) RED else p.txt, 27f, Fonts.text, FontWeight.Bold) }
    val q = polar(c, r - 14, Live.qRel(v.qibla) - 90); drawCircle(Color.Black.copy(alpha = .5f), 14f, q); drawCircle(Color(0xFFFFD60A), 9.5f, q)
    drawPath(Path().apply { moveTo(c.x, c.y - r + 26); lineTo(c.x + 11, c.y - r + 2); lineTo(c.x - 11, c.y - r + 2); close() }, p.acc)
    hub(p, r * .5f, p.acc)
}

@Composable
private fun ClassicL(v: View, ctl: Ctl) {
    val p = LocalPal.current; val t = LocalStr.current; val n = Fonts.classic; val tm = rememberTextMeasurer(cacheSize = 96)
    Frame(v, ctl, n) {
        Ltr {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(430.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) { dial(tm, p, n, 240, 20, 10, Live.speed, v.limit) }
                    Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 58.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        T("${v.speed}", 46.sp, if (v.over) RED else p.txt, n, FontWeight.SemiBold, lh = 46.sp); T(t.kmh, 13.sp, p.mut)
                    }
                }
                CompositionLocalDir {
                    Column(Modifier.width(300.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.fillMaxWidth().card(p, 18.dp).padding(horizontal = 18.dp, vertical = 12.dp)) {
                            Label(t.trip); Row(verticalAlignment = Alignment.Bottom) { T(v.dist, 40.sp, font = n, weight = FontWeight.SemiBold); Spacer(Modifier.width(4.dp)); T(t.km, 15.sp, p.mut) }
                            T("${v.dur} · ${t.avg} ${v.avg} · ${t.top} ${v.vmax}", 13.sp, p.mut)
                        }
                        Column(Modifier.fillMaxWidth().card(p, 18.dp).padding(horizontal = 18.dp, vertical = 12.dp)) {
                            Label(t.altitude); Row(verticalAlignment = Alignment.Bottom) { T(v.alt, 40.sp, font = n, weight = FontWeight.SemiBold); Spacer(Modifier.width(6.dp)); T(v.gradeTxt, 15.sp, if (v.grade >= 0) Color(0xFF2FD9A0) else Color(0xFFFF8A3D)) }
                            Canvas(Modifier.fillMaxWidth().height(36.dp)) { spark(v.s.altHist, p.acc, 0f) }
                        }
                        Row(Modifier.fillMaxWidth().card(p, 18.dp).padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Label(t.gforce); Spacer(Modifier.weight(1f)); T("${v.f2(v.gTot)} G", 34.sp, font = n, weight = FontWeight.SemiBold)
                        }
                        Box(Modifier.fillMaxWidth().height(48.dp).clip(CircleShape).background(p.card2).tap { ctl.resetTrip() }, contentAlignment = Alignment.Center) { T("${t.reset} · ${t.trip}", 14.sp) }
                    }
                }
                Box(Modifier.size(430.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) { rose(tm, v, p, n) }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CompositionLocalDir { T(v.hdgName, 32.sp, weight = FontWeight.Bold) }
                        T("${v.hdg}°", 24.sp, p.mut, n, FontWeight.SemiBold)
                        CompositionLocalDir { T("${t.qibla} ${v.qRel}", 14.sp, p.mut) }
                    }
                }
            }
        }
    }
}

/** Restores the app's text direction inside an LTR gauge row. */
@Composable
internal fun CompositionLocalDir(content: @Composable () -> Unit) {
    val ar = LocalStr.current.ar
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides if (ar) androidx.compose.ui.unit.LayoutDirection.Rtl else androidx.compose.ui.unit.LayoutDirection.Ltr, content = content)
}

@Composable
private fun WidgetsL(v: View, ctl: Ctl) {
    val p = LocalPal.current; val t = LocalStr.current; val n = Fonts.text; val tm = rememberTextMeasurer(cacheSize = 96)
    val tile = Modifier.fillMaxHeight().card(p, 26.dp)
    Column(Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        TopBar(v, ctl, n)
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(tile.weight(1f), contentAlignment = Alignment.Center) {
                Ltr { Canvas(Modifier.size(230.dp)) { speedArc(tm, v, p, n, 22f, labels = false) } }
                Column(horizontalAlignment = Alignment.CenterHorizontally) { T("${v.speed}", 70.sp, if (v.over) RED else p.txt, n, FontWeight.Medium, lh = 70.sp); T("${t.kmh} · ${t.limit} ${v.limit}", 14.sp, p.mut) }
            }
            Box(tile.weight(2f)) { TripStats(v, big = true, onReset = ctl.resetTrip) }
            Column(tile.weight(1f).padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.SpaceBetween) {
                T(t.prayersT, 14.sp, p.mut)
                v.prayerTimes.forEachIndexed { i, m ->
                    val on = i == v.nextIdx
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (on) p.acc else Color.Transparent).padding(horizontal = 10.dp, vertical = 2.dp)) {
                        T(t.prayers[i], 15.sp, if (on) p.onAcc else p.txt, weight = if (on) FontWeight.Bold else FontWeight.Normal); Spacer(Modifier.weight(1f)); T(v.hm(m), 15.sp, if (on) p.onAcc else p.txt)
                    }
                }
            }
        }
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(tile.weight(1f).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Label(t.heading); T("${v.hdg}°", 44.sp, weight = FontWeight.Medium); T(v.hdgName, 13.sp, p.mut); T("${t.qibla} ${v.qRel}", 13.sp, Color(0xFFC9A44C)) }
                Canvas(Modifier.size(100.dp)) { miniCompass(v, p.line, p.acc, p.txt) }
            }
            Row(tile.weight(2f).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(Triple(t.altitude, v.alt, "${t.m} · ${v.gradeTxt}"), Triple(t.gforce, v.f2(v.gTot), "G"), Triple(t.odometer, v.odo, t.km)).forEach { (l, x, u) ->
                    Column(Modifier.weight(1f)) { Label(l); T(x, 38.sp, weight = FontWeight.Medium); T(u, 14.sp, p.mut) }
                }
            }
            RadioTile(ctl, tile.weight(1f))
        }
        Dock(ctl, Modifier.fillMaxWidth().height(70.dp), row = true)
    }
}

// ================================================================ 8 · Rally
@Composable
private fun RallyL(v: View, ctl: Ctl) {
    val p = LocalPal.current; val t = LocalStr.current; val n = Fonts.rally
    Frame(v, ctl, n, dockH = 72.dp, dockRow = true) {
        Ltr {
            Canvas(Modifier.fillMaxWidth().height(104.dp)) {
                val segs = 48; val gap = 4f; val w = (size.width - gap * (segs - 1)) / segs
                for (i in 0 until segs) {
                    val h = 26f + i * (size.height - 26f) / segs
                    val kmh = i * 5
                    val col = if (Live.speed >= kmh + 2.5f) (if (kmh >= v.limit) RED else lerp(mix(p.acc, .6f), lerp(p.acc, Color.White, .75f), (kmh / Live.speed.coerceAtLeast(1f)).let { it * it * it })) else (if (kmh >= v.limit) RED.copy(alpha = .2f) else p.txt.copy(alpha = .09f))
                    drawRoundRect(col, Offset(i * (w + gap), size.height - h), Size(w, h), androidx.compose.ui.geometry.CornerRadius(w / 2.6f))
                }
            }
            Row(Modifier.fillMaxWidth()) { listOf(0, 40, 80, 120, 160, 200, 240).forEachIndexed { i, k -> T("$k", 12.sp, p.mut, n); if (i < 6) Spacer(Modifier.weight(1f)) } }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.width(300.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f).fillMaxWidth().card(p, 20.dp).tap { ctl.sheet = Sheet.ACCEL }.padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Label("${v.accLabel} ${t.kmh}"); Ltr { T(v.run0100 + " s", 44.sp, p.acc, n, FontWeight.SemiBold) }; T("${t.last} ${v.last0100} s", 14.sp, p.mut)
                }
                Row(Modifier.weight(1f).fillMaxWidth().card(p, 20.dp).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Label(t.gforce); Ltr { T(v.f2(v.gTot), 38.sp, font = n, weight = FontWeight.SemiBold) }; T("${t.long} ${v.f2(v.s.gLong)} · ${t.lat} ${v.f2(v.s.gLat)}", 12.sp, p.mut) }
                    Canvas(Modifier.size(90.dp)) { gBall(v, p.line, p.acc) }
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                T("${v.speed}", 176.sp, if (v.over) RED else p.txt, n, FontWeight.SemiBold, lh = 176.sp)
                T("${t.kmh} · ${t.limit} ${v.limit} · ${t.odometer} ${v.odo}", 17.sp, p.mut)
            }
            Column(Modifier.width(300.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f).fillMaxWidth().card(p, 20.dp).padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    T("${t.heading} · ${t.qibla} ${v.qRel}", 14.sp, GOLD); Ltr { T("${v.hdg}°", 44.sp, font = n, weight = FontWeight.SemiBold) }; T(v.hdgName, 14.sp, p.mut)
                }
                Column(Modifier.weight(1f).fillMaxWidth().card(p, 20.dp).tap { ctl.resetTrip() }.padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Label("${t.trip} · ${t.reset}"); Row(verticalAlignment = Alignment.Bottom) { Ltr { T(v.dist, 40.sp, font = n, weight = FontWeight.SemiBold) }; T("  ${t.km} · ${v.dur}", 14.sp, p.mut) }
                    T("${t.avg} ${v.avg} · ${t.top} ${v.vmax} · ${v.alt} ${t.m}", 14.sp, p.mut)
                }
            }
        }
    }
}
