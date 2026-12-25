package com.carlauncher.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar
import java.util.Random
import kotlin.math.*

// Theme 14 · Vice: a neon beach city seen like an open-world game HUD. Everything is drawn here; no game artwork is used.
// The scene is painted once into a bitmap, so a frame only costs one image draw plus the gauge.

private enum class Scene { DAY, SUNSET, NIGHT }

private val PINK = Color(0xFFFF4F9A); private val PEACH = Color(0xFFFFA25C); private val VIOLET = Color(0xFFA45CFF)
private val CASH = Color(0xFF6BE58A)

/** Pink sky around sunrise and sunset, blue beach by day, neon by night. With auto day/night off it is always sunset. */
private fun sceneFor(v: View): Scene {
    if (!v.p.autoTheme) return Scene.SUNSET
    val c = Calendar.getInstance().apply { timeInMillis = v.s.now }
    val m = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
    val rise = v.s.day?.sunrise ?: 360; val set = v.s.day?.maghrib ?: 1080
    return when { m in (rise - 45)..(rise + 45) || m in (set - 75)..(set + 60) -> Scene.SUNSET; m in rise..set -> Scene.DAY; else -> Scene.NIGHT }
}

// ---------------------------------------------------------------- scene painting (once per size / time of day)
private fun DrawScope.palm(x: Float, base: Float, h: Float, lean: Float, col: Color) {
    val top = Offset(x + lean, base - h); val w = h * 0.028f
    drawPath(Path().apply {
        moveTo(x - w, base); quadraticTo(x + lean * 0.15f - w * .8f, base - h * .55f, top.x - w * .45f, top.y)
        lineTo(top.x + w * .45f, top.y); quadraticTo(x + lean * 0.15f + w * .8f, base - h * .55f, x + w, base); close()
    }, col)
    val len = h * 0.42f
    for (deg in intArrayOf(-200, -178, -152, -122, -90, -58, -28, -2, 20)) {
        val a = Math.toRadians(deg.toDouble()); val dx = cos(a).toFloat(); val dy = sin(a).toFloat()
        val ctrl = Offset(top.x + dx * len * .55f, top.y + dy * len * .55f - len * .16f)
        val end = Offset(top.x + dx * len, top.y + dy * len * .62f + len * .34f)
        var prev = top
        for (i in 1..22) {
            val t = i / 22f; val u = 1 - t
            val pt = Offset(u * u * top.x + 2 * u * t * ctrl.x + t * t * end.x, u * u * top.y + 2 * u * t * ctrl.y + t * t * end.y)
            drawLine(col, prev, pt, h * .010f * (1.2f - t), StrokeCap.Round)
            val leaf = len * .30f * sin(PI.toFloat() * (t * .86f + .10f))   // leaflets: longest mid-frond, hanging down
            drawLine(col, pt, Offset(pt.x + dx * leaf * .45f, pt.y + leaf), h * .008f, StrokeCap.Round)
            drawLine(col, pt, Offset(pt.x + dx * leaf * .75f, pt.y + leaf * .35f), h * .007f, StrokeCap.Round)
            prev = pt
        }
    }
}

private fun DrawScope.towers(seed: Long, horizon: Float, minH: Float, maxH: Float, body: Color, lit: Color?, neon: Boolean) {
    val r = Random(seed); var x = -20f
    while (x < size.width) {
        val w = 34f + r.nextFloat() * 46f; val h = minH + r.nextFloat() * (maxH - minH); val y = horizon - h
        drawRect(body, Offset(x, y), Size(w, h))
        when (r.nextInt(4)) {   // stepped deco crowns, spires, flat roofs
            0 -> { drawRect(body, Offset(x + w * .2f, y - 12), Size(w * .6f, 13f)); drawRect(body, Offset(x + w * .38f, y - 24), Size(w * .24f, 13f)) }
            1 -> drawLine(body, Offset(x + w / 2, y - 30), Offset(x + w / 2, y), 3f)
            2 -> drawRoundRect(body, Offset(x, y - 10), Size(w, 24f), CornerRadius(12f))
        }
        if (lit != null) {
            var wy = y + 10
            while (wy < horizon - 8) { var wx = x + 6; while (wx < x + w - 6) { if (r.nextFloat() < .42f) drawRect(lit.copy(alpha = .35f + r.nextFloat() * .55f), Offset(wx, wy), Size(4f, 5f)); wx += 9 }; wy += 12 }
        }
        if (neon && r.nextInt(3) == 0) { val c = listOf(PINK, Color(0xFF35E0E8), PEACH)[r.nextInt(3)]; drawLine(c.copy(alpha = .3f), Offset(x, y), Offset(x + w, y), 9f); drawLine(c, Offset(x, y), Offset(x + w, y), 2.5f) }
        x += w + r.nextFloat() * 10f
    }
}

private fun DrawScope.paintScene(sc: Scene) {
    val w = size.width; val h = size.height; val hz = h * .70f; val sun = Offset(w / 2, h * .47f)
    val sky = when (sc) {
        Scene.DAY -> listOf(0xFF1764AD, 0xFF2F9CCB, 0xFF86D3D6, 0xFFFFD9B4)
        Scene.SUNSET -> listOf(0xFF2A1458, 0xFF8A2C86, 0xFFF0548C, 0xFFFFB071)
        Scene.NIGHT -> listOf(0xFF070516, 0xFF1A0D3D, 0xFF4A1866, 0xFF9A2C7C)
    }.map { Color(it) }
    drawRect(Brush.verticalGradient(sky, 0f, hz), size = Size(w, hz))
    val r = Random(6)
    if (sc == Scene.NIGHT) repeat(110) { drawCircle(Color.White.copy(alpha = .2f + r.nextFloat() * .6f), .6f + r.nextFloat() * 1.1f, Offset(r.nextFloat() * w, r.nextFloat() * hz * .7f)) }
    // glow + the sun (moon at night), which sits right behind the speedometer
    val glow = when (sc) { Scene.DAY -> Color(0xFFFFF2C4); Scene.SUNSET -> Color(0xFFFFC46B); Scene.NIGHT -> Color(0xFFFF5FB0) }
    drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = .75f), glow.copy(alpha = 0f)), sun, w * .36f), w * .36f, sun)
    val disc = when (sc) { Scene.DAY -> listOf(Color(0xFFFFFBE6), Color(0xFFFFE08A)); Scene.SUNSET -> listOf(Color(0xFFFFE58A), Color(0xFFFF6F91)); Scene.NIGHT -> listOf(Color(0xFFFF9BD0), Color(0xFF8A3BD0)) }
    drawCircle(Brush.verticalGradient(disc, sun.y - 250, sun.y + 200), 246f, sun)
    // long flat clouds
    val cl = if (sc == Scene.DAY) Color.White.copy(alpha = .32f) else if (sc == Scene.SUNSET) Color(0xFFFFC2B0).copy(alpha = .22f) else Color(0xFFFF7FC8).copy(alpha = .10f)
    repeat(16) { val cw = 120f + r.nextFloat() * 260f; val cx = r.nextFloat() * w - 80; val cy = h * .14f + r.nextFloat() * h * .40f; drawRoundRect(cl, Offset(cx, cy), Size(cw, 9f), CornerRadius(5f)); drawRoundRect(cl, Offset(cx + cw * .2f, cy - 8), Size(cw * .5f, 9f), CornerRadius(5f)) }
    // skyline
    when (sc) {
        Scene.DAY -> { towers(11, hz, 40f, 130f, Color(0xFF9CCFD6), null, false); towers(23, hz, 20f, 90f, Color(0xFFF2B8B5), Color.White, false) }
        Scene.SUNSET -> { towers(11, hz, 50f, 150f, Color(0xFFB23A7E), null, false); towers(23, hz, 24f, 100f, Color(0xFF4B1B5E), Color(0xFFFFD27A), false) }
        Scene.NIGHT -> { towers(11, hz, 50f, 150f, Color(0xFF2E1250), Color(0xFFFFB3E0), false); towers(23, hz, 24f, 100f, Color(0xFF12082A), Color(0xFFFFD27A), true) }
    }
    // sea with the sun's reflection
    val sea = when (sc) { Scene.DAY -> listOf(0xFF39B7C4, 0xFF0E5E86); Scene.SUNSET -> listOf(0xFFE8608A, 0xFF3A1560); Scene.NIGHT -> listOf(0xFF5A1C72, 0xFF0A0620) }.map { Color(it) }
    drawRect(Brush.verticalGradient(sea, hz, h), Offset(0f, hz), Size(w, h - hz))
    var y = hz + 6; var k = 0
    while (y < h) {
        val spread = 150f + (y - hz) * 1.1f
        repeat(4) { val lw = 40f + r.nextFloat() * 130f; drawRoundRect(glow.copy(alpha = .42f * (1 - (y - hz) / (h - hz) * .7f)), Offset(sun.x - spread + r.nextFloat() * 2 * spread - lw / 2, y), Size(lw, 2f + k * .22f), CornerRadius(3f)) }
        y += 8 + k * 1.1f; k++
    }
    val leaf = when (sc) { Scene.DAY -> Color(0xFF0F4A4A); Scene.SUNSET -> Color(0xFF1E0A34); Scene.NIGHT -> Color(0xFF05030F) }
    palm(-6f, h + 10, h * .80f, 78f, leaf); palm(w * .335f, h + 10, h * .46f, -34f, leaf)
    palm(w + 4, h + 10, h * .84f, -70f, leaf); palm(w * .668f, h + 10, h * .50f, 30f, leaf)
    drawRect(Brush.verticalGradient(listOf(Color(0xFF12061F).copy(alpha = .62f), Color.Transparent), 0f, h * .20f), size = Size(w, h * .20f))   // keeps the top bar readable
}

// ---------------------------------------------------------------- HUD pieces
private val STAR = "M12 1.8l3.1 6.6 7.1.9-5.2 5 1.3 7.1L12 17.9l-6.3 3.5 1.3-7.1-5.2-5 7.1-.9z"

/** Text in the HUD style: slanted, with a hard shadow so it reads over the scene. */
@Composable
private fun Hud(text: String, size: TextUnit, brush: Brush? = null, color: Color = Color.White, modifier: Modifier = Modifier) {
    val sh = Shadow(Color(0xCC12061F), Offset(0f, 3f), 6f)
    val base = if (brush != null) TextStyle(brush = brush) else TextStyle(color = color)
    val ar = hasArabic(text)
    val shown = remember(text) { if (ar) arabicText(text, Fonts.orbit) else androidx.compose.ui.text.AnnotatedString(text) }
    androidx.compose.material3.Text(shown, modifier, style = base.copy(textDirection = if (ar) androidx.compose.ui.text.style.TextDirection.Rtl else androidx.compose.ui.text.style.TextDirection.Ltr, fontSize = size, lineHeight = size, fontFamily = Fonts.orbit, fontWeight = FontWeight.SemiBold, fontStyle = FontStyle.Italic, shadow = sh), maxLines = 1, softWrap = false)
}

/** Wanted level: one star when the over-speed alert starts, one more for every further 10 km/h. */
private fun stars(v: View) = if (!v.over) 0 else (1 + ((v.s.speed - v.limit - v.p.margin) / 10f).toInt()).coerceIn(1, 5)

@Composable
private fun Wanted(n: Int, modifier: Modifier) {
    // The blink exists only while speeding, so a normal drive has no running animation.
    val blink = if (n > 0) rememberInfiniteTransition(label = "wanted").animateFloat(1f, .35f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "a") else null
    Ltr { Row(modifier, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        for (i in 4 downTo 0) Canvas(Modifier.padding(horizontal = 5.dp).size(36.dp)) {
            val k = size.minDimension / 24f
            drawContext.transform.scale(k, k, Offset.Zero)
            if (i < n) drawPath(Ico.path(STAR), Color.White, alpha = blink?.value ?: 1f)
            else { drawPath(Ico.path(STAR), Color(0x33000000)); drawPath(Ico.path(STAR), Color.White.copy(alpha = .45f), style = Stroke(1.3f, join = StrokeJoin.Round)) }
        }
    } }
}

/** Red and blue light on the screen edges while speeding. */
@Composable
private fun PoliceLights() {
    val a = rememberInfiniteTransition(label = "police").animateFloat(0f, 1f, infiniteRepeatable(tween(520), RepeatMode.Reverse), label = "p")
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width * .16f
        drawRect(Brush.horizontalGradient(listOf(Color(0xFFFF2D46), Color.Transparent), 0f, w), size = Size(w, size.height), alpha = .55f * a.value)
        drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFF2D6BFF)), size.width - w, size.width), Offset(size.width - w, 0f), Size(w, size.height), alpha = .55f * (1 - a.value))
    }
}

private fun DrawScope.gauge(tm: TextMeasurer, v: View, p: Pal) {
    val c = center; val w = 24f; val r = size.minDimension / 2 - w
    val tl = Offset(c.x - r, c.y - r); val sz = Size(2 * r, 2 * r)
    drawCircle(Color(0xD0150828), r + w * .9f, c)
    drawArc(Color.White.copy(alpha = .13f), 135f, 270f, false, tl, sz, style = Stroke(w, cap = StrokeCap.Round))
    val f = (Live.speed / 240f).coerceIn(0f, 1f)
    if (f > .002f) {
        val b = if (v.over) SolidColor(RED) else Brush.linearGradient(listOf(PEACH, p.acc, VIOLET), Offset(tl.x, c.y + r), Offset(tl.x + 2 * r, c.y - r * .3f))
        drawArc(b, 135f, 270f * f, false, tl, sz, alpha = .28f, style = Stroke(w * 1.9f, cap = StrokeCap.Round))
        drawArc(b, 135f, 270f * f, false, tl, sz, style = Stroke(w, cap = StrokeCap.Round))
    }
    for (k in 0..240 step 10) {
        val a = 135f + k / 240f * 270f; val big = k % 40 == 0
        drawLine(Color.White.copy(alpha = if (big) .9f else .35f), polar(c, r - w / 2 - (if (big) 18 else 10), a), polar(c, r - w / 2 - 5, a), if (big) 3f else 1.5f)
        if (big) label(tm, "$k", polar(c, r - w / 2 - 38, a), Color(0xFFE6D3F2), 17f, Fonts.orbit)
    }
    val la = 135f + (v.limit / 240f).coerceIn(0f, 1f) * 270f
    drawLine(Color.White, polar(c, r - w / 2 - 4, la), polar(c, r + w / 2 + 6, la), 9f, StrokeCap.Round)
    drawLine(RED, polar(c, r - w / 2 - 3, la), polar(c, r + w / 2 + 5, la), 5f, StrokeCap.Round)
}

/** Heading-up radar: N/E/S/W on the rim, gold blip = Qibla, yellow blip = speed camera ahead. */
private fun DrawScope.radar(tm: TextMeasurer, v: View, p: Pal, dirs: List<String>) {
    val c = center; val r = size.minDimension / 2 - 5
    drawCircle(Color(0xC8150828), r, c)
    for (i in 1..3) drawCircle(Color.White.copy(alpha = .10f), r * i / 3.4f, c, style = Stroke(1.5f))
    // forward view cone
    drawArc(Brush.radialGradient(listOf(p.acc.copy(alpha = .5f), Color.Transparent), c, r * .9f), -120f, 60f, true, Offset(c.x - r, c.y - r), Size(2 * r, 2 * r))
    drawCircle(Brush.linearGradient(listOf(PEACH, p.acc, VIOLET)), r, c, style = Stroke(6f))
    val rot = -Live.heading - 90
    for (d in 0 until 360 step 15) if (d % 90 != 0) drawLine(Color.White.copy(alpha = if (d % 45 == 0) .7f else .3f), polar(c, r - 16, d + rot), polar(c, r - 7, d + rot), 2f)
    dirs.forEachIndexed { i, s ->
        val at = polar(c, r - 24, i * 90 + rot)
        if (i == 0) drawCircle(p.acc, 15f, at)
        label(tm, s, at, if (i == 0) Color(0xFF14061F) else Color.White, 17f, Fonts.text, FontWeight.Bold)
    }
    val q = polar(c, r - 52, Live.qRel(v.qibla) - 90)
    drawCircle(GOLD.copy(alpha = .3f), 14f, q); drawCircle(GOLD, 7f, q)
    v.s.camera?.let { cam ->
        val at = Offset(c.x, c.y - (r - 56) * (cam.meters / 700f).coerceIn(.18f, 1f))
        drawCircle(Color(0xFFFFC400).copy(alpha = .35f), 17f, at); drawCircle(Color(0xFFFFC400), 9f, at); drawCircle(Color(0xFF14061F), 3.5f, at)
    }
    drawPath(Path().apply { moveTo(c.x, c.y - 17); lineTo(c.x + 13, c.y + 14); lineTo(c.x, c.y + 6); lineTo(c.x - 13, c.y + 14); close() }, Color.White)
}

// ================================================================ 14 · Vice
@Composable
internal fun ViceL(v: View, ctl: Ctl) {
    val t = LocalStr.current; val base = LocalPal.current; val tm = rememberTextMeasurer(cacheSize = 64); val sc = sceneFor(v)
    // Dark glass over the picture in every scene, so white text always reads.
    val p = remember(base.acc) { Pal(base.acc, Color(0xFF150828), Color(0xB8180A2E), Color(0x33FFFFFF), Color(0x38FFFFFF), Color(0xFFE0CDEE), Color.White, false) }
    val warm = remember(p.acc) { Brush.horizontalGradient(listOf(PEACH, p.acc)) }
    val dirs = remember(t.ar) { if (t.ar) listOf("ش", "ق", "ج", "غ") else listOf("N", "E", "S", "W") }
    Box(Modifier.fillMaxSize().drawWithCache {
        val img = ImageBitmap(size.width.toInt().coerceAtLeast(1), size.height.toInt().coerceAtLeast(1))
        // painted in 1280-wide units so it looks the same on any screen
        val k = size.width / 1280f
        CanvasDrawScope().draw(this, layoutDirection, Canvas(img), size) { drawContext.transform.scale(k, k, Offset.Zero); drawContext.size = Size(1280f, size.height / k); paintScene(sc) }
        onDrawBehind { drawImage(img) }
    }) {
        val n = stars(v)
        if (n > 0) PoliceLights()
        CompositionLocalProvider(LocalPal provides p) {
            Frame(v, ctl, Fonts.orbit, dockH = 72.dp, dockRow = true) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    // radar + where the car points
                    Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
                        Ltr { Canvas(Modifier.size(330.dp)) { radar(tm, v, p, dirs) } }
                        Row(Modifier.fillMaxWidth().card(p, 18.dp).padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) { Row(verticalAlignment = Alignment.CenterVertically) { Ltr { Hud("${v.hdg}°", 38.sp) }; Spacer(Modifier.width(10.dp)); T(v.hdgName, 16.sp) }; Spacer(Modifier.height(4.dp)); T("${t.qibla} ${v.qRel}", 15.sp, GOLD, weight = FontWeight.Bold) }
                            Column(horizontalAlignment = Alignment.End) { T(t.altitude, 13.sp, p.mut); Spacer(Modifier.height(4.dp)); Ltr { Hud("${v.alt} ${t.m}", 26.sp) }; T(v.gradeTxt, 13.sp, p.mut) }
                        }
                    }
                    // speed
                    Column(Modifier.width(450.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Box(contentAlignment = Alignment.Center) {
                            Ltr { Canvas(Modifier.size(446.dp)) { gauge(tm, v, p) } }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Ltr { Hud("${v.speed}", 150.sp, brush = if (v.over) null else Brush.verticalGradient(listOf(Color.White, Color(0xFFFFD0E4))), color = Color(0xFFFF6B70)) }
                                T(t.kmh, 17.sp, p.mut)
                            }
                            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 26.dp)) { LimitSign(v.limit, v.over, 66.dp, Fonts.orbit) }
                        }
                    }
                    // wanted level, trip, radio
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Wanted(n, Modifier.fillMaxWidth().height(60.dp).card(p, 18.dp))
                        Column(Modifier.weight(1f).fillMaxWidth().card(p, 18.dp).padding(18.dp), verticalArrangement = Arrangement.SpaceBetween) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(5.dp, 22.dp).clip(RoundedCornerShape(3.dp)).background(warm)); Spacer(Modifier.width(10.dp)); T(t.trip, 18.sp, weight = FontWeight.Bold)
                                Spacer(Modifier.weight(1f)); T(t.reset, 14.sp, modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(p.card2).tap { ctl.resetTrip() }.padding(horizontal = 16.dp, vertical = 9.dp))
                            }
                            Ltr { Hud("${v.dist} ${t.km}", 46.sp, color = CASH) }
                            Row(Modifier.fillMaxWidth()) {
                                listOf(t.duration to v.dur, t.avg to v.avg, t.top to v.vmax).forEach { (l, x) -> Column(Modifier.weight(1f)) { T(l, 13.sp, p.mut); Spacer(Modifier.height(4.dp)); Ltr { Hud(x, 26.sp) } } }
                            }
                        }
                        Row(Modifier.fillMaxWidth().height(116.dp).card(p, 18.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(56.dp).clip(CircleShape).background(warm).tap { ctl.sheet = Sheet.MUSIC }, contentAlignment = Alignment.Center) { Icon(Ico.MUSIC, Color(0xFF14061F), 28.dp, stroke = 2.2f) }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) { T(ctl.nowPlaying.title ?: t.nothing, 16.sp, weight = FontWeight.Bold); T(ctl.nowPlaying.artist ?: t.radio, 13.sp, p.mut) }
                            MediaButtons(ctl, 42.dp)
                        }
                    }
                }
            }
        }
    }
}
