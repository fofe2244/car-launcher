@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.carlauncher.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.carlauncher.core.Brightness
import kotlin.math.roundToInt

// ---------------------------------------------------------------- icons (24×24 stroke paths)
object Ico {
    const val MAP = "M3 6l6-3 6 3 6-3v15l-6 3-6-3-6 3zM9 3v15M15 6v15"
    const val CARPLAY = "M9.5 2h5A2.5 2.5 0 0 1 17 4.5v15a2.5 2.5 0 0 1-2.5 2.5h-5A2.5 2.5 0 0 1 7 19.5v-15A2.5 2.5 0 0 1 9.5 2zM11 18h2"
    const val PHONE = "M5 4h4l2 5-2.5 1.5a11 11 0 0 0 5 5L15 13l5 2v4a2 2 0 0 1-2 2A16 16 0 0 1 3 6a2 2 0 0 1 2-2z"
    const val MUSIC = "M9 18V5l12-2v13M3 18a3 3 0 1 0 6 0a3 3 0 1 0-6 0M15 16a3 3 0 1 0 6 0a3 3 0 1 0-6 0"
    const val APPS = "M5 3h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2zM16 3h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2h-3a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2zM5 14h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-3a2 2 0 0 1 2-2zM16 14h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2h-3a2 2 0 0 1-2-2v-3a2 2 0 0 1 2-2z"
    const val SETTINGS = "M4 7h10M18 7h2M4 17h4M12 17h8M14 7a2 2 0 1 0 4 0a2 2 0 1 0-4 0M8 17a2 2 0 1 0 4 0a2 2 0 1 0-4 0"
    const val SUN = "M8 12a4 4 0 1 0 8 0a4 4 0 1 0-8 0M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"
    const val CLOSE = "M6 6l12 12M18 6L6 18"
    const val CAMERA = "M5 7h10a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V9a2 2 0 0 1 2-2zM17 10l4-2v8l-4-2M7.5 12a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0-5 0"
    const val MOON = "M20 14.5A8 8 0 0 1 9.5 4a8 8 0 1 0 10.5 10.5z"
    const val PLAY = "M7 4l13 8-13 8z"
    const val PAUSE = "M7 4h2a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1H7a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1zM15 4h2a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1h-2a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1z"
    const val NEXT = "M5 5l10 7-10 7zM17 5h2v14h-2z"
    const val PREV = "M19 5L9 12l10 7zM5 5h2v14H5z"
    private val cache = HashMap<String, Path>()
    fun path(d: String): Path = cache.getOrPut(d) { PathParser().parsePathString(d).toPath() }
}

@Composable
fun Icon(d: String, color: Color, size: Dp = 24.dp, fill: Boolean = false, stroke: Float = 1.8f) {
    Canvas(Modifier.size(size)) {
        val k = this.size.minDimension / 24f
        scale(k, k, pivot = Offset.Zero) {
            if (fill) drawPath(Ico.path(d), color)
            else drawPath(Ico.path(d), color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

// ---------------------------------------------------------------- basics
fun Modifier.card(p: Pal, r: Dp = 22.dp, color: Color = p.card) =
    this.clip(RoundedCornerShape(r)).background(color).border(1.dp, p.line, RoundedCornerShape(r))

/** Instant press feedback (scale + dim) without ripple cost. */
@Composable
fun Modifier.tap(onLong: (() -> Unit)? = null, onClick: () -> Unit): Modifier {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    return this.scale(if (pressed) 0.96f else 1f).let {
        if (onLong != null) it.combinedClickable(interactionSource = src, indication = null, onLongClick = onLong, onClick = onClick)
        else it.clickable(src, null, onClick = onClick)
    }
}

@Composable
fun T(text: String, size: TextUnit, color: Color = LocalPal.current.txt, font: FontFamily = Fonts.text,
      weight: FontWeight = FontWeight.Normal, modifier: Modifier = Modifier, lh: TextUnit = TextUnit.Unspecified) {
    val ar = hasArabic(text)
    val shown = remember(text, font) { if (ar) arabicText(text, font) else AnnotatedString(text) }
    // Tajawal's own line box is too tight for Arabic marks and descenders: give every line room so rows never touch.
    val line = if (lh != TextUnit.Unspecified) lh else if (font == Fonts.text) size * 1.4f else TextUnit.Unspecified
    Text(shown, modifier, style = TextStyle(color = color, fontSize = size, fontFamily = font, fontWeight = weight, lineHeight = line, lineHeightStyle = CENTER_LINE,
        textDirection = if (ar) TextDirection.Rtl else TextDirection.Ltr), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
}

private val CENTER_LINE = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)
private val NUMBER = Regex("[+\\-]?\\d[\\d.,:]*(?:–\\d+)?[°%]?")
private val ARABIC = Regex("[\\u0600-\\u06FF][\\u0600-\\u06FF/ ]*")
fun hasArabic(s: String) = s.any { it in '\u0600'..'\u06FF' }

/**
 * Arabic copy with numbers in it. Each number is isolated so its sign, ° or % stays on the correct side ("68°", never "°68"),
 * and Arabic words always use Tajawal: the number fonts have no Arabic and would fall back to the system's.
 */
fun arabicText(s: String, font: FontFamily): AnnotatedString = buildAnnotatedString {
    val iso = NUMBER.replace(s) { "\u2066${it.value}\u2069" }
    append(iso)
    if (font != Fonts.text) ARABIC.findAll(iso).forEach { addStyle(SpanStyle(fontFamily = Fonts.text, fontStyle = FontStyle.Normal, fontWeight = FontWeight.Medium), it.range.first, it.range.last + 1) }
}

/** Numbers never mirror: wrap gauges and digits in LTR. */
@Composable
fun Ltr(content: @Composable () -> Unit) = CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr, content = content)

// ---------------------------------------------------------------- top bar
@Composable
fun TopBar(v: View, ctl: Ctl, num: FontFamily) {
    val p = LocalPal.current; val t = LocalStr.current
    Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(verticalAlignment = Alignment.Bottom) {
            Ltr { Row(verticalAlignment = Alignment.Bottom) { T(v.clock, 38.sp, font = num, weight = FontWeight.SemiBold, lh = 38.sp); Spacer(Modifier.width(4.dp)); T(v.ampm, 15.sp, p.mut, modifier = Modifier.padding(bottom = 4.dp)) } }
            Spacer(Modifier.width(14.dp))
            Box(Modifier.width(1.dp).height(34.dp).background(p.line))
            Spacer(Modifier.width(14.dp))
            Column { T(v.date, 15.sp); T(v.hijri, 13.sp, p.mut) }
        }
        Spacer(Modifier.weight(1f))
        Row(Modifier.clip(RoundedCornerShape(99.dp)).background(p.card).border(1.dp, p.line, RoundedCornerShape(99.dp)).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(Ico.MOON, p.acc, 16.dp); Spacer(Modifier.width(8.dp))
            T(v.prName, 15.sp); Spacer(Modifier.width(6.dp)); T(v.prTime, 15.sp, weight = FontWeight.Bold)
            T("  ·  ${t.inW} ${v.prIn}", 13.sp, p.mut)
        }
        Spacer(Modifier.weight(1f))
        if (v.s.simulated) { T(t.sim, 12.sp, p.onAcc, weight = FontWeight.Bold, modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(p.acc).padding(horizontal = 8.dp, vertical = 2.dp)); Spacer(Modifier.width(10.dp)) }
        AccelChip(ctl, v.accLabel)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.size(8.dp).clip(CircleShape).background(if (v.s.hasFix) Color(0xFF2FD9A0) else Color(0xFFE5484D)))
        Spacer(Modifier.width(6.dp)); T(v.satsTxt, 13.sp, p.mut); Spacer(Modifier.width(12.dp))
        val oilWarn = v.maintDue.isNotEmpty()
        Ltr { T((if (oilWarn) "🛢 " else "") + "${v.odo} ${t.km}", 14.sp, if (oilWarn) Color(0xFF111111) else p.txt, weight = FontWeight.Bold,
            modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(if (oilWarn) Color(0xFFFFB020) else p.card).border(1.dp, p.line, RoundedCornerShape(99.dp)).tap { ctl.sheet = Sheet.OIL }.padding(horizontal = 12.dp, vertical = 8.dp)) }
        Spacer(Modifier.width(12.dp))
        LangToggle(ctl)
    }
}

/** "0–100" button: opens the acceleration timer from any layout. */
@Composable
fun AccelChip(ctl: Ctl, label: String) {
    val p = LocalPal.current
    Row(Modifier.height(40.dp).clip(RoundedCornerShape(99.dp)).background(p.card).border(1.dp, p.acc.copy(alpha = .6f), RoundedCornerShape(99.dp)).tap { ctl.sheet = Sheet.ACCEL }.padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon("M13 2L4 14h7l-1 8 9-12h-7z", p.acc, 18.dp, stroke = 2f); Spacer(Modifier.width(6.dp)); Ltr { T(label, 15.sp, weight = FontWeight.Bold) }
    }
}

@Composable
fun LangToggle(ctl: Ctl) {
    val p = LocalPal.current; val ar = ctl.prefs.arabic
    Row(Modifier.clip(RoundedCornerShape(99.dp)).background(p.card).border(1.dp, p.line, RoundedCornerShape(99.dp)).padding(3.dp)) {
        listOf(true to "ع", false to "EN").forEach { (isAr, lab) ->
            val on = ar == isAr
            Box(Modifier.size(46.dp, 34.dp).clip(RoundedCornerShape(99.dp)).background(if (on) p.acc else Color.Transparent).tap { ctl.prefs.setArabicOn(isAr) },
                contentAlignment = Alignment.Center) { T(lab, 14.sp, if (on) p.onAcc else p.mut, weight = FontWeight.Bold) }
        }
    }
}

// ---------------------------------------------------------------- brightness
/** Brightness slider + auto/manual chip, shown at the top of the settings sheet. */
@Composable
fun BrightCard(ctl: Ctl, modifier: Modifier = Modifier) {
    val p = LocalPal.current; val t = LocalStr.current
    Column(modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Ico.SUN, p.acc, 22.dp); Spacer(Modifier.width(10.dp))
            T(t.brightness, 16.sp)
            Spacer(Modifier.width(10.dp))
            Ltr { T("${(ctl.level * 100).roundToInt()}%", 20.sp, weight = FontWeight.SemiBold) }
            Spacer(Modifier.weight(1f)); AutoChip(ctl)
        }
        Spacer(Modifier.height(4.dp))
        Ltr {
            val colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = p.acc, inactiveTrackColor = p.line, activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent)
            Slider(value = ctl.level, onValueChange = { ctl.setManual(it) }, valueRange = 0.05f..1f, modifier = Modifier.fillMaxWidth().height(48.dp),
                colors = colors, thumb = { Box(Modifier.size(30.dp).clip(CircleShape).background(Color.White).border(3.dp, p.acc, CircleShape)) })
        }
    }
}

@Composable
private fun AutoChip(ctl: Ctl) {
    val p = LocalPal.current; val t = LocalStr.current
    val auto = ctl.autoActive
    val lab = if (auto) "${t.auto} · ${t.phases[ctl.autoPhase.ordinal]}" else if (ctl.prefs.autoBright) "${t.manual} → ${t.auto}" else t.manual
    T(lab, 13.sp, if (auto) p.onAcc else p.txt, weight = FontWeight.Bold,
        modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(if (auto) p.acc else p.line).tap { ctl.toggleAuto() }.padding(horizontal = 16.dp, vertical = 10.dp))
}

// ---------------------------------------------------------------- dock
@Composable
fun Dock(ctl: Ctl, modifier: Modifier = Modifier, row: Boolean = false, r: Dp = 20.dp, iconColor: Color? = null, transparent: Boolean = false) {
    val p = LocalPal.current; val t = LocalStr.current
    val items = listOf(
        Triple(Ico.CARPLAY, t.carplay, ctl.openCarplay), Triple(Ico.APPS, t.apps) { ctl.sheet = Sheet.APPS }, Triple(Ico.SETTINGS, t.settings) { ctl.sheet = Sheet.SETTINGS },
    )
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items.forEachIndexed { i, (ic, lab, act) ->
            val long: (() -> Unit)? = if (i == 0) { { ctl.sheet = Sheet.PICK_CARPLAY } } else null
            val m = Modifier.weight(1f).fillMaxHeight().let { if (transparent) it.clip(RoundedCornerShape(r)).border(1.dp, p.acc.copy(alpha = .4f), RoundedCornerShape(r)) else it.card(p, r) }.tap(long, act)
            if (row) Row(m, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Icon(ic, iconColor ?: p.txt, 20.dp); Spacer(Modifier.width(8.dp)); T(lab, 14.sp, iconColor ?: p.txt)
            } else Column(m, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(ic, iconColor ?: p.txt, 26.dp); Spacer(Modifier.height(6.dp)); T(lab, 13.sp, iconColor ?: p.txt)
            }
        }
    }
}

// ---------------------------------------------------------------- trip stats (replaces the old route-path card)
@Composable
fun TripStats(v: View, big: Boolean = false, onReset: (() -> Unit)? = null) {
    val p = LocalPal.current; val t = LocalStr.current
    Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.SpaceEvenly) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            T(t.trip, 14.sp, p.mut); Spacer(Modifier.weight(1f))
            if (onReset != null) T(t.reset, 13.sp, modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(p.card2).tap(onClick = onReset).padding(horizontal = 14.dp, vertical = 6.dp))
        }
        listOf(listOf(t.distance to "${v.dist} ${t.km}", t.duration to v.dur), listOf(t.avg to "${v.avg} ${t.kmh}", t.top to "${v.vmax} ${t.kmh}")).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { (lab, value) ->
                    Column(Modifier.weight(1f)) { T(lab, 13.sp, p.mut); Ltr { T(value, if (big) 30.sp else 24.sp, weight = FontWeight.Bold) } }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- small pieces
@Composable
fun LimitSign(limit: Int, over: Boolean, size: Dp = 46.dp, num: FontFamily = Fonts.text) {
    Box(Modifier.size(size).clip(CircleShape).background(if (over) Color(0xFFE5484D) else Color.White)
        .border(size * 0.11f, Color(0xFFE5484D), CircleShape), contentAlignment = Alignment.Center) {
        T("$limit", (size.value * 0.4f).sp, if (over) Color.White else Color(0xFF111111), font = num, weight = FontWeight.Bold)
    }
}

@Composable
fun CameraBanner(v: View, modifier: Modifier = Modifier) {
    val cam = v.s.camera ?: return
    val t = LocalStr.current
    val lim = cam.limit ?: v.limit
    val fast = v.s.speed > lim + 0.5f
    Box(modifier.widthIn(min = 400.dp).width(IntrinsicSize.Max).clip(RoundedCornerShape(20.dp)).background(Color(0xFF15171B)).border(2.dp, Color(0xFFF5C542), RoundedCornerShape(20.dp))) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            LimitSign(lim, fast, 56.dp)
            Spacer(Modifier.width(12.dp))
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFF5C542)), contentAlignment = Alignment.Center) { Icon(Ico.CAMERA, Color(0xFF111111), 26.dp, stroke = 2f) }
            Spacer(Modifier.width(12.dp))
            Column {
                T("${if (cam.average) t.avgCam else t.saher} · ${cam.meters} ${t.m}", 17.sp, Color(0xFFF4F5F7), weight = FontWeight.Bold)
                if (fast) T(t.slowDown, 14.sp, Color(0xFFFF6B6F), weight = FontWeight.Bold) else T(t.roadDb, 12.sp, Color(0xFF9AA1AC))
            }
        }
        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(((900 - cam.meters) / 900f).coerceIn(0f, 1f)).height(3.dp).background(Color(0xFFF5C542)))
    }
}

/** Altitude sparkline. */
fun DrawScope.spark(h: List<Float>, color: Color, fillAlpha: Float = 0.15f) {
    if (h.size < 2) return
    val lo = h.min(); val hi = h.max(); val rg = maxOf(8f, hi - lo)
    val path = Path()
    h.forEachIndexed { i, a ->
        val x = i / (h.size - 1f) * size.width; val y = size.height - 4 - (a - lo) / rg * (size.height - 8)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    val fill = Path().apply { addPath(path); lineTo(size.width, size.height); lineTo(0f, size.height); close() }
    drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = fillAlpha), Color.Transparent)))
    drawPath(path, color, style = Stroke(2.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Recent GPS track ("trip path"), heading-up, current position fixed near the bottom. */
fun DrawScope.trackPath(v: View, line: Color, acc: Color, me: Color, metersPerPx: Float = 2.2f) {
    val tr = v.s.track
    val cx = size.width / 2; val cy = size.height * 0.72f
    // grid
    val step = 60f
    var gx = cx % step; while (gx < size.width) { drawLine(line, Offset(gx, 0f), Offset(gx, size.height), 1f); gx += step }
    var gy = cy % step; while (gy < size.height) { drawLine(line, Offset(0f, gy), Offset(size.width, gy), 1f); gy += step }
    if (tr.size >= 2) {
        val h = Math.toRadians(Live.heading.toDouble()); val k = Math.cos(Math.toRadians(v.s.lat))
        val path = Path()
        tr.forEachIndexed { i, pt ->
            val dx = (pt[1] - v.s.lon) * 111_320 * k; val dy = (pt[0] - v.s.lat) * 110_540
            val rx = dx * Math.cos(h) - dy * Math.sin(h); val ry = dx * Math.sin(h) + dy * Math.cos(h)
            val x = cx + (rx / metersPerPx).toFloat(); val y = cy - (ry / metersPerPx).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.lineTo(cx, cy)
        drawPath(path, acc, style = Stroke(7f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
    val arrow = Path().apply { moveTo(cx, cy - 16); lineTo(cx + 12, cy + 12); lineTo(cx, cy + 5); lineTo(cx - 12, cy + 12); close() }
    drawCircle(me.copy(alpha = .18f), 30f, Offset(cx, cy))
    drawPath(arrow, me)
}

/** G-ball: rings + dot. */
fun DrawScope.gBall(v: View, line: Color, acc: Color) {
    val c = center; val r = size.minDimension / 2 - 2
    drawCircle(line, r, c, style = Stroke(1.5f)); drawCircle(line, r / 2, c, style = Stroke(1.5f))
    drawLine(line, Offset(c.x - r, c.y), Offset(c.x + r, c.y)); drawLine(line, Offset(c.x, c.y - r), Offset(c.x, c.y + r))
    val gx = (Live.gLat.coerceIn(-1f, 1f)) * r * 0.85f; val gy = -(Live.gLong.coerceIn(-1f, 1f)) * r * 0.85f
    drawCircle(acc, r * 0.14f, Offset(c.x + gx, c.y + gy))
}

/** Compass rose with N marker and Qibla dot; rotates so heading is up. */
fun DrawScope.miniCompass(v: View, line: Color, acc: Color, txt: Color) {
    val c = center; val r = size.minDimension / 2 - 4
    drawCircle(line, r, c, style = Stroke(2f))
    val rot = -Live.heading
    for (d in 0 until 360 step 30) {
        val a = Math.toRadians((d + rot - 90).toDouble())
        val r1 = if (d % 90 == 0) r - 10 else r - 6
        drawLine(if (d == 0) acc else line, Offset(c.x + (r1 * Math.cos(a)).toFloat(), c.y + (r1 * Math.sin(a)).toFloat()),
            Offset(c.x + (r * Math.cos(a)).toFloat(), c.y + (r * Math.sin(a)).toFloat()), if (d == 0) 4f else 2f)
    }
    val qa = Math.toRadians((Live.qRel(v.qibla) - 90).toDouble())
    drawCircle(Color(0xFFE8C872), r * 0.1f, Offset(c.x + ((r - 14) * Math.cos(qa)).toFloat(), c.y + ((r - 14) * Math.sin(qa)).toFloat()))
    val arrow = Path().apply { moveTo(c.x, c.y - r * 0.45f); lineTo(c.x + r * 0.2f, c.y + r * 0.25f); lineTo(c.x, c.y + r * 0.12f); lineTo(c.x - r * 0.2f, c.y + r * 0.25f); close() }
    drawPath(arrow, acc)
}

@Composable
fun Label(text: String) = T(text, 14.sp, LocalPal.current.mut)
