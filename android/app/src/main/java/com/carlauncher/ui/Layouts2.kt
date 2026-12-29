package com.carlauncher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Themes 8–13. Gauges read Live.* only inside draw code (draw-only invalidation, no recomposition at 60 FPS).

/** Horizontal speed bar 0–240 with the limit marker. */
private fun DrawScope.speedBar(v: View, p: Pal, h: Float = size.height) {
    val r = CornerRadius(h / 2, h / 2)
    drawRoundRect((if (v.over) RED else p.acc).copy(alpha = .18f), size = Size(size.width, h), cornerRadius = r)
    val f = (Live.speed / 240f).coerceIn(0f, 1f)
    if (f > 0.004f) drawRoundRect(if (v.over) SolidColor(RED) else Brush.horizontalGradient(listOf(p.acc, lerp(p.acc, Color.White, if (p.light) 0f else .6f)), 0f, size.width * f), size = Size(size.width * f, h), cornerRadius = r)
    val lx = size.width * (v.limit / 240f).coerceIn(0f, 1f)
    drawLine(RED, Offset(lx, -6f), Offset(lx, h + 6f), 5f, StrokeCap.Round)
}

// ================================================================ 8 · Pulse — giant number + bar
@Composable
internal fun PulseL(v: View, ctl: Ctl) {
    val p = LocalPal.current; val t = LocalStr.current; val n = Fonts.orbit
    Frame(v, ctl, n) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                HeadingCard(v, n, Modifier.weight(1f).fillMaxWidth()); AltCard(v, n, Modifier.weight(1f).fillMaxWidth())
            }
            Column(Modifier.width(480.dp).fillMaxHeight().card(p, 28.dp).padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Ltr { T("${v.speed}", 190.sp, if (v.over) RED else p.txt, n, FontWeight.SemiBold, lh = 190.sp) }
                T(t.kmh, 18.sp, p.mut)
                Spacer(Modifier.height(22.dp))
                Ltr { Canvas(Modifier.fillMaxWidth().height(18.dp)) { speedBar(v, p) } }
                Spacer(Modifier.height(22.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LimitSign(v.limit, v.over, 52.dp, n); Spacer(Modifier.width(14.dp))
                    Column { T(t.limit, 13.sp, p.mut); T(if (v.limitFromMap) t.roadDb else "${t.odometer} ${v.odo} ${t.km}", 15.sp) }
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                TripCard(v, ctl, n, Modifier.weight(1.4f).fillMaxWidth())
                Row(Modifier.weight(1f).fillMaxWidth().card(p).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Label(t.gforce); Ltr { T(v.f2(v.gTot) + " G", 38.sp, font = n, weight = FontWeight.SemiBold) } }
                    Canvas(Modifier.size(84.dp)) { gBall(v, p.line, p.acc) }
                }
            }
        }
    }
}

// ================================================================ 9 · Minimal — only what matters
@Composable
internal fun MinimalL(v: View, ctl: Ctl) {
    val p = LocalPal.current; val t = LocalStr.current; val n = Fonts.calm
    Frame(v, ctl, Fonts.text, dockH = 72.dp, dockRow = true) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Ltr { T("${v.speed}", 230.sp, if (v.over) RED else p.txt, n, FontWeight.Light, lh = 230.sp) }
                Spacer(Modifier.width(26.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally) { LimitSign(v.limit, v.over, 64.dp, Fonts.text); Spacer(Modifier.height(8.dp)); T(t.kmh, 16.sp, p.mut) }
            }
            Ltr { Canvas(Modifier.width(700.dp).height(4.dp)) { speedBar(v, p) } }
            Spacer(Modifier.height(26.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(44.dp)) {
                listOf(t.trip to "${v.dist} ${t.km}", t.duration to v.dur, t.avg to v.avg, t.top to v.vmax, t.heading to "${v.hdg}° ${v.hdgName}").forEach { (l, value) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) { T(l, 13.sp, p.mut); Ltr { T(value, 24.sp) } }
                }
            }
        }
    }
}

// ================================================================ 10 · Neon — outlined glow
@Composable
internal fun NeonL(v: View, ctl: Ctl) {
    val p = LocalPal.current; val t = LocalStr.current; val n = Fonts.tech
    val glow = Modifier.clip(RoundedCornerShape(28.dp)).background(if (p.light) Color.White.copy(alpha = .8f) else Color(0xFF08070F).copy(alpha = .86f)).background(Brush.horizontalGradient(listOf(p.acc.copy(alpha = .22f), p.acc.copy(alpha = .05f))))
    @Composable fun chip(l: String, value: String, mod: Modifier, c: Color = p.txt) =
        Column(mod.then(glow).padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.Center) { T(l, 13.sp, p.acc); Ltr { T(value, 34.sp, c, n, FontWeight.SemiBold) } }
    Frame(v, ctl, n) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                chip(t.heading, "${v.hdg}° ${v.hdgName}", Modifier.weight(1f).fillMaxWidth())
                chip(t.qibla, v.qRel, Modifier.weight(1f).fillMaxWidth(), GOLD)
                chip("${t.altitude} · ${v.gradeTxt}", "${v.alt} ${t.m}", Modifier.weight(1f).fillMaxWidth())
                chip(t.gforce, v.f2(v.gTot) + " G", Modifier.weight(1f).fillMaxWidth())
            }
            Box(Modifier.width(460.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
                Ltr { Canvas(Modifier.size(440.dp)) {
                    drawCircle(Brush.radialGradient(listOf(p.acc.copy(alpha = .30f), Color.Transparent), center, size.minDimension / 2), size.minDimension / 2)
                    segRing(Live.speed / 240f, p, if (v.over) RED else p.acc, segs = 60)
                } }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    T("${v.speed}", 130.sp, if (v.over) RED else p.txt, n, FontWeight.SemiBold, lh = 130.sp); T(t.kmh, 16.sp, p.mut)
                    Spacer(Modifier.height(10.dp)); LimitSign(v.limit, v.over, 44.dp, n)
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                chip(t.distance, "${v.dist} ${t.km}", Modifier.weight(1f).fillMaxWidth())
                chip(t.duration, v.dur, Modifier.weight(1f).fillMaxWidth())
                chip(t.avg, "${v.avg} ${t.kmh}", Modifier.weight(1f).fillMaxWidth())
                chip(t.top, "${v.vmax} ${t.kmh}", Modifier.weight(1f).fillMaxWidth())
            }
        }
    }
}

// ================================================================ 11 · Grid — six equal tiles
@Composable
internal fun GridL(v: View, ctl: Ctl) {
    val p = LocalPal.current; val t = LocalStr.current; val n = Fonts.split; val tm = rememberTextMeasurer(cacheSize = 64)
    val tile = Modifier.fillMaxHeight().card(p, 24.dp)
    Frame(v, ctl, n, dockH = 84.dp) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(tile.weight(1f), contentAlignment = Alignment.Center) {
                    Ltr { Canvas(Modifier.size(210.dp)) { speedArc(tm, v, p, n, 16f, labels = false) } }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) { T("${v.speed}", 76.sp, if (v.over) RED else p.txt, n, FontWeight.SemiBold, lh = 76.sp); T(t.kmh, 13.sp, p.mut) }
                }
                Column(tile.weight(1f).padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly) {
                    LimitSign(v.limit, v.over, 128.dp, n)
                    val cam = v.s.camera
                    T(if (cam != null) "${if (cam.bump) t.bump else t.saher} · ${cam.meters} ${t.m}" else if (v.limitFromMap) t.roadDb else t.limit, 15.sp, if (cam != null) Color(0xFFFFC400) else p.mut, weight = FontWeight.Bold)
                }
                Row(tile.weight(1f).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Label(t.heading); Ltr { T("${v.hdg}°", 50.sp, font = n, weight = FontWeight.SemiBold) }; T(v.hdgName, 13.sp, p.mut); T("${t.qibla} ${v.qRel}", 13.sp, GOLD) }
                    Canvas(Modifier.size(96.dp)) { miniCompass(v, p.line, p.acc, p.txt) }
                }
            }
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(tile.weight(1f).padding(18.dp)) {
                    Row { Label(t.altitude); Spacer(Modifier.weight(1f)); T(v.gradeTxt, 14.sp, if (v.grade >= 0) Color(0xFF2FD9A0) else Color(0xFFFF8A3D)) }
                    Ltr { T("${v.alt} ${t.m}", 46.sp, font = n, weight = FontWeight.SemiBold) }
                    Canvas(Modifier.fillMaxWidth().weight(1f)) { spark(v.s.altHist, p.acc) }
                }
                Box(tile.weight(1f)) { TripStats(v) }
                Column(tile.weight(1f).padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    T(v.prName, 26.sp, p.acc, weight = FontWeight.Bold)
                    Ltr { T(v.prTime, 66.sp, font = n, weight = FontWeight.SemiBold, lh = 74.sp) }
                    T("${t.inW} ${v.prIn}", 14.sp, p.mut)
                }
            }
        }
    }
}

// ================================================================ 12 · Horizon — wide 180° gauge
private fun DrawScope.halfArc(tm: TextMeasurer, v: View, p: Pal) {
    val w = 30f; val r = minOf(size.width / 2, size.height) - w - 30f
    val c = Offset(size.width / 2, size.height - 6f)
    val tl = Offset(c.x - r, c.y - r); val sz = Size(2 * r, 2 * r)
    drawArc(p.acc.copy(alpha = .16f), 180f, 180f, false, tl, sz, style = Stroke(w, cap = StrokeCap.Butt))
    val f = (Live.speed / 240f).coerceIn(0f, 1f)
    if (f > 0.002f) drawArc(sweep(p, v.over, r, tinted = true, cy = c.y), 180f, 180f * f, false, tl, sz, style = Stroke(w, cap = StrokeCap.Butt))
    for (k in 0..240 step 20) {
        val a = 180f + k / 240f * 180f; val big = k % 40 == 0
        drawLine(if (big) p.txt else p.mut, polar(c, r - w / 2 - (if (big) 20 else 10), a), polar(c, r - w / 2 - 4, a), if (big) 3f else 1.5f)
        if (big) label(tm, "$k", polar(c, r + w / 2 + 18, a), p.mut, 16f, Fonts.split)
    }
    val la = 180f + (v.limit / 240f).coerceIn(0f, 1f) * 180f
    drawLine(RED, polar(c, r - w / 2 - 2, la), polar(c, r + w / 2 + 2, la), 6f, StrokeCap.Round)
}

@Composable
internal fun AeroL(v: View, ctl: Ctl) {
    val p = LocalPal.current; val t = LocalStr.current; val n = Fonts.split; val tm = rememberTextMeasurer(cacheSize = 64)
    Frame(v, ctl, n) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Ltr { Canvas(Modifier.fillMaxSize()) { halfArc(tm, v, p) } }
            Column(Modifier.align(Alignment.BottomCenter), horizontalAlignment = Alignment.CenterHorizontally) {
                LimitSign(v.limit, v.over, 64.dp, n); Spacer(Modifier.height(4.dp))
                Ltr { T("${v.speed}", 176.sp, if (v.over) RED else p.txt, n, FontWeight.SemiBold, lh = 176.sp) }
                T(t.kmh, 15.sp, p.mut)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.height(96.dp).fillMaxWidth().card(p).padding(horizontal = 22.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            listOf(t.heading to "${v.hdg}° ${v.hdgName}", t.qibla to v.qRel, t.altitude to "${v.alt} ${t.m}", t.distance to "${v.dist} ${t.km}",
                t.duration to v.dur, t.avg to v.avg, t.top to v.vmax).forEach { (l, value) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) { T(l, 12.sp, p.mut); Ltr { T(value, 26.sp, if (l == t.qibla) GOLD else p.txt, n, FontWeight.SemiBold) } }
            }
        }
    }
}

// ================================================================ 13 · Data — speed + a clear list of readings
@Composable
internal fun DataL(v: View, ctl: Ctl) {
    val p = LocalPal.current; val t = LocalStr.current; val n = Fonts.classic; val tm = rememberTextMeasurer(cacheSize = 64)
    Frame(v, ctl, n) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.weight(1f).fillMaxHeight().card(p, 26.dp), contentAlignment = Alignment.Center) {
                Ltr { Canvas(Modifier.size(400.dp)) { speedArc(tm, v, p, n, 22f) } }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    T("${v.speed}", 94.sp, if (v.over) RED else p.txt, n, FontWeight.SemiBold, lh = 96.sp); T(t.kmh, 16.sp, p.mut)
                }
                Box(Modifier.padding(top = 296.dp)) { LimitSign(v.limit, v.over, 62.dp, n) }
            }
            val rows = listOf(
                t.distance to "${v.dist} ${t.km}", t.duration to v.dur, t.avg to "${v.avg} ${t.kmh}", t.top to "${v.vmax} ${t.kmh}",
                t.heading to "${v.hdg}° ${v.hdgName}", t.qibla to v.qRel, t.altitude to "${v.alt} ${t.m}", t.pitch to v.gradeTxt,
                t.gforce to v.f2(v.gTot) + " G", t.odometer to "${v.odo} ${t.km}",
            )
            Column(Modifier.weight(1f).fillMaxHeight().card(p, 26.dp).padding(horizontal = 22.dp, vertical = 12.dp), verticalArrangement = Arrangement.SpaceEvenly) {
                rows.forEachIndexed { i, (l, value) ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        T(l, 17.sp, p.mut); Spacer(Modifier.weight(1f)); Ltr { T(value, 22.sp, if (l == t.qibla) GOLD else p.txt, n, FontWeight.SemiBold) }
                    }
                    if (i < rows.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
                }
            }
        }
    }
}
