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
import androidx.compose.ui.draw.drawWithCache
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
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
    const val CHEVD = "M6 9.500l6 6 6-6"
    const val CHECK = "M5 12.500l4.700 4.700L19 7.500"
    const val ROAD = "M8.500 3L4 21M15.500 3L20 21M12 4v3M12 10.500v3M12 17v3"
    const val CLOCK = "M12 3a9 9 0 1 0 0 18a9 9 0 0 0 0-18M12 7v5l3.500 2"
    const val GAUGE = "M4.500 18a9 9 0 1 1 15 0M12 14l4-5"
    const val STAR = "M12 3.500l2.600 5.400 5.900.8-4.300 4.100 1 5.900L12 16.900 6.800 19.700l1-5.900L3.500 9.700l5.900-.8z"
    const val FUEL = "M5 21V5a2 2 0 0 1 2-2h5a2 2 0 0 1 2 2v16M3.500 21h12M7.500 6.500h4v4h-4zM14 12h1.500a1.500 1.500 0 0 1 1.500 1.500V16a1.500 1.500 0 0 0 3 0V9l-3-3"
    const val REDO = "M20 11A8 8 0 1 0 18 17.500M20 5v6h-6"
    const val RADIO = "M4 9h16a1 1 0 0 1 1 1v9a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1v-9a1 1 0 0 1 1-1zM6 9l11-6M5.500 14.500a2.500 2.500 0 1 0 5 0a2.500 2.500 0 1 0-5 0M14 13h4M14 16.500h4"
    const val ROUTE = "M4 19a2 2 0 1 0 4 0a2 2 0 1 0-4 0M16 5a2 2 0 1 0 4 0a2 2 0 1 0-4 0M8 19h8.5a3.5 3.5 0 0 0 0-7h-9a3.5 3.5 0 0 1 0-7H16"
    const val PIN = "M12 21s7-6.2 7-11.5A7 7 0 0 0 5 9.500C5 14.800 12 21 12 21zM9.500 9.500a2.500 2.500 0 1 0 5 0a2.500 2.500 0 1 0-5 0"
    const val PIN_ADD = "M12 21s7-6.2 7-11.5A7 7 0 0 0 5 9.500C5 14.800 12 21 12 21zM12 6.500v6M9 9.500h6"
    const val TRASH = "M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13M10 11v5M14 11v5"
    const val TIMER = "M4 14a8 8 0 1 0 16 0a8 8 0 1 0-16 0M12 14l3-4M9 2h6M12 2v4"
    const val BUMP = "M2 18h20M4 18c2.500 0 3-7 8-7s5.500 7 8 7M12 3v4M10 5.500l2 2 2-2"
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
    this.clip(RoundedCornerShape(r + 6.dp)).background(if (color != p.card || color.alpha < 1f) SolidColor(color) else if (p.light) SolidColor(Color.White.copy(alpha = .86f))
        else Brush.verticalGradient(listOf(lerp(p.card, Color.White, .055f).copy(alpha = .96f), p.card.copy(alpha = .92f))))

/** Page background: the theme's colour falling to near-black with its accent glowing up from below the dock. */
fun Modifier.backdrop(p: Pal) = drawWithCache {
    val base = Brush.verticalGradient(if (p.light) listOf(lerp(p.bg, Color.White, .75f), p.bg) else listOf(lerp(p.bg, Color.Black, .55f), p.bg))
    val glow = Brush.radialGradient(listOf(p.acc.copy(alpha = if (p.light) .16f else .20f), Color.Transparent), Offset(size.width / 2, size.height * 1.1f), size.width * .62f)
    onDrawBehind { drawRect(base); drawRect(glow) }
}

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
fun T(text: String, asked: TextUnit, color: Color = LocalPal.current.txt, font: FontFamily = Fonts.text,
      weight: FontWeight = FontWeight.Normal, modifier: Modifier = Modifier, lh: TextUnit = TextUnit.Unspecified) {
    // Read at arm's length from a moving car: small print is lifted (12 → 15, 14 → 16.4), unless the user already chose larger text.
    val size = if (asked.value < 18f && LocalDensity.current.fontScale < 1.15f) (asked.value * .7f + 6.6f).coerceAtMost(18f).sp else asked
    val ar = hasArabic(text)
    val shown = remember(text, font, Fonts.modern, asked) { if (ar) arabicText(text, font, asked.value >= 20f && MEASURE.matches(text), if (asked.value < 28f) .8f else .66f) else AnnotatedString(text) }
    // Tajawal's own line box is too tight for Arabic marks and descenders: give every line room so rows never touch.
    val line = if (lh != TextUnit.Unspecified) lh else if (font == Fonts.text) size * 1.4f else TextUnit.Unspecified
    Text(shown, modifier, style = TextStyle(color = color, fontSize = size, fontFamily = font, fontWeight = weight, lineHeight = line, lineHeightStyle = CENTER_LINE,
        textDirection = if (ar) TextDirection.Rtl else TextDirection.Ltr), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
}

private val CENTER_LINE = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)
internal val MEASURE = Regex("[\\d.,:°-]+ [\\u0600-\\u06FF/ ]+")
private val NUMBER = Regex("[+\\-]?\\d[\\d.,:]*(?:–\\d+)?[°%]?")
private val ARABIC = Regex("[\\u0600-\\u06FF][\\u0600-\\u06FF/ ]*")
fun hasArabic(s: String) = s.any { it in '\u0600'..'\u06FF' }

/**
 * Arabic copy with numbers in it. Each number is isolated so its sign, ° or % stays on the correct side ("68°", never "°68"),
 * and Arabic words always use Tajawal: the number fonts have no Arabic and would fall back to the system's.
 */
fun arabicText(s: String, font: FontFamily, measure: Boolean = false, scale: Float = .66f): AnnotatedString = buildAnnotatedString {
    val iso = NUMBER.replace(s) { "\u2066${it.value}\u2069" }
    append(iso)
    // in "612 م" the figure leads: Arabic letters look bigger than digits of the same size
    if (measure) ARABIC.findAll(iso).forEach { addStyle(SpanStyle(fontFamily = Fonts.text, fontStyle = FontStyle.Normal, fontWeight = FontWeight.Medium, fontSize = scale.em), it.range.first, it.range.last + 1) }
    else if (font != Fonts.text) ARABIC.findAll(iso).forEach { addStyle(SpanStyle(fontFamily = Fonts.text, fontStyle = FontStyle.Normal, fontWeight = FontWeight.Medium), it.range.first, it.range.last + 1) }
}

/** Numbers never mirror: wrap gauges and digits in LTR. */
@Composable
fun Ltr(content: @Composable () -> Unit) = CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr, content = content)

// ---------------------------------------------------------------- top bar
@Composable
fun TopBar(v: View, ctl: Ctl, num: FontFamily) {
    val p = LocalPal.current; val t = LocalStr.current
    Row(Modifier.fillMaxWidth().height(50.dp), verticalAlignment = Alignment.CenterVertically) {
        Ltr { Row(verticalAlignment = Alignment.Bottom) { T(v.clock, 32.sp, font = Fonts.inter, weight = FontWeight.SemiBold, lh = 38.sp); Spacer(Modifier.width(5.dp)); T(v.ampm, 14.sp, p.mut, modifier = Modifier.padding(bottom = 4.dp)) } }
        Spacer(Modifier.width(18.dp)); T(v.date, 16.sp, weight = FontWeight.Medium); T("   ${v.hijri}", 15.sp, p.mut)
        Spacer(Modifier.weight(1f))
        if (v.s.simulated) { T(t.sim, 12.sp, p.onAcc, weight = FontWeight.Bold, modifier = Modifier.clip(CircleShape).background(p.acc).padding(horizontal = 10.dp, vertical = 2.dp)); Spacer(Modifier.width(16.dp)) }
        Icon(Ico.MOON, p.acc, 18.dp, stroke = 2f); Spacer(Modifier.width(7.dp)); T("${v.prName} ${v.prTime}", 16.sp, weight = FontWeight.Medium)
        Spacer(Modifier.width(10.dp)); AccelChip(ctl, v.accLabel)
        Row(Modifier.height(50.dp).tap { ctl.sheet = Sheet.OIL }.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (v.maintDue.isNotEmpty()) { Box(Modifier.size(9.dp).clip(CircleShape).background(Color(0xFFFF9F0A))); Spacer(Modifier.width(8.dp)) }
            T("${v.odo} ${t.km}", 16.sp, weight = FontWeight.Medium)
        }
        Spacer(Modifier.width(8.dp)); Box(Modifier.size(9.dp).clip(CircleShape).background(if (v.s.hasFix) Color(0xFF30D158) else Color(0xFFFF453A)))
    }
}

/** "0–100" button: opens the acceleration timer from any layout. */
@Composable
fun AccelChip(ctl: Ctl, label: String) {
    val p = LocalPal.current
    Row(Modifier.height(50.dp).tap { ctl.sheet = Sheet.ACCEL }.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon("M13 2L4 14h7l-1 8 9-12h-7z", p.acc, 18.dp, stroke = 2f); Spacer(Modifier.width(6.dp)); Ltr { T(label, 16.sp, weight = FontWeight.Medium) }
    }
}

@Composable
fun LangToggle(ctl: Ctl) {
    val p = LocalPal.current; val ar = ctl.prefs.arabic
    Row(Modifier.clip(RoundedCornerShape(99.dp)).background(p.card2).padding(3.dp)) {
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
                colors = colors, thumb = { Box(Modifier.size(30.dp).clip(CircleShape).background(Color.White)) })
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
class DockItem(val icon: String, val label: String, val a: Color, val b: Color, val long: (() -> Unit)? = null, val act: () -> Unit)

/** The three apps in one floating capsule; [row] puts the label beside the icon when the dock is short. */
@Composable
fun Dock(ctl: Ctl, modifier: Modifier = Modifier, row: Boolean = false) {
    val p = LocalPal.current; val t = LocalStr.current
    val items = listOf(
        DockItem(Ico.CARPLAY, t.carplay, Color(0xFF5BE17A), Color(0xFF1FA93C), { ctl.sheet = Sheet.PICK_CARPLAY }) { ctl.openCarplay() },
        DockItem(Ico.APPS, t.apps, Color(0xFF8C93FF), Color(0xFF4A4FD0)) { ctl.sheet = Sheet.APPS },
        DockItem(Ico.SETTINGS, t.settings, Color(0xFFA6ABB5), Color(0xFF636872)) { ctl.sheet = Sheet.SETTINGS },
    )
    @Composable fun tile(x: DockItem, s: Dp) = Box(Modifier.size(s).clip(RoundedCornerShape(s * .27f)).background(Brush.verticalGradient(listOf(x.a, x.b))), contentAlignment = Alignment.Center) { Icon(x.icon, Color.White, s * .55f, stroke = 1.9f) }
    Box(modifier, contentAlignment = Alignment.Center) {
        Row(Modifier.fillMaxHeight().clip(RoundedCornerShape(32.dp)).background(if (p.light) Color.White.copy(alpha = .8f) else Color(0xFF1C1C1E).copy(alpha = .82f)).padding(horizontal = 22.dp), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
            items.forEach { x ->
                if (row) Row(Modifier.fillMaxHeight().tap(x.long, x.act).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) { tile(x, 46.dp); Spacer(Modifier.width(12.dp)); T(x.label, 16.sp, weight = FontWeight.Medium) }
                else Column(Modifier.width(92.dp).fillMaxHeight().tap(x.long, x.act), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) { tile(x, 56.dp); Spacer(Modifier.height(2.dp)); T(x.label, 13.sp, weight = FontWeight.Medium) }
            }
        }
    }
}

/** Radio tile: the station's logo and name; tap opens the radio, hold picks which app that is. */
@Composable
fun RadioTile(ctl: Ctl, modifier: Modifier) {
    val p = LocalPal.current; val t = LocalStr.current; val r = ctl.nowPlaying.radio
    BoxWithConstraints(modifier.tap({ ctl.system("radiopick") }) { ctl.system("radio") }) {
        val art = (maxHeight - 32.dp).coerceIn(48.dp, 104.dp)
        Row(Modifier.fillMaxSize().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(art).clip(RoundedCornerShape(art * .24f)).background(Brush.verticalGradient(listOf(Color(0xFFFF7A6B), Color(0xFFE8271C)))), contentAlignment = Alignment.Center) { if (r != null) StationLogo(r) else Icon(Ico.RADIO, Color.White, art * .56f, stroke = 1.6f) }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) { T(r?.let { it.station?.name(t.ar) ?: it.label } ?: t.radio, 20.sp, weight = FontWeight.Bold); T(if (r == null) t.tapToOpen else if (r.station != null) r.label else t.onAir, 15.sp, p.mut) }
        }
    }
}

// ---------------------------------------------------------------- trip stats (replaces the old route-path card)
@Composable
fun TripStats(v: View, big: Boolean = false, onReset: (() -> Unit)? = null) {
    val p = LocalPal.current; val t = LocalStr.current
    Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.SpaceEvenly) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            T(t.trip, 20.sp, weight = FontWeight.Bold); Spacer(Modifier.weight(1f))
            if (onReset != null) T(t.reset, 13.sp, modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(p.card2).tap(onClick = onReset).padding(horizontal = 14.dp, vertical = 6.dp))
        }
        listOf(listOf(t.distance to "${v.dist} ${t.km}", t.duration to v.dur), listOf(t.avg to "${v.avg} ${t.kmh}", t.top to "${v.vmax} ${t.kmh}")).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { (lab, value) ->
                    Column(Modifier.weight(1f)) {
                        T(lab, 15.sp, p.mut)
                        // the figure leads, its unit whispers
                        Row(verticalAlignment = Alignment.Bottom) { Ltr { T(value.substringBefore(' '), if (big) 44.sp else 32.sp, font = Fonts.inter, weight = FontWeight.SemiBold) }; if (' ' in value) { Spacer(Modifier.width(8.dp)); T(value.substringAfter(' '), 17.sp, p.mut, modifier = Modifier.padding(bottom = if (big) 7.dp else 3.dp)) } }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- radio station logo
private val logos = HashMap<String, ImageBitmap?>()

/** The station's logo filling its box; a coloured badge with the name's first letters when there is no picture. */
@Composable
fun StationLogo(r: com.carlauncher.core.Tuned, modifier: Modifier = Modifier) {
    val ctx = androidx.compose.ui.platform.LocalContext.current; val s = r.station
    val img = remember(s?.id) { if (s == null) null else logos.getOrPut(s.id) { runCatching { ctx.assets.open("logos/${s.id}.png").use { android.graphics.BitmapFactory.decodeStream(it).asImageBitmap() } }.getOrNull() } }
    if (img != null) Image(img, s?.en, modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop, filterQuality = FilterQuality.High)
    else Box(modifier.fillMaxSize().background(LocalPal.current.acc), contentAlignment = Alignment.Center) { if (s == null) Icon(Ico.RADIO, LocalPal.current.onAcc, 28.dp) else T(s.name(LocalStr.current.ar).removePrefix("إذاعة ").take(6), 13.sp, LocalPal.current.onAcc, weight = FontWeight.Bold) }
}

/** What the music tile shows: the station when the radio is on, otherwise [other]. */
@Composable
fun MediaArt(ctl: Ctl, other: @Composable () -> Unit) { val r = ctl.nowPlaying.radio; if (r != null) StationLogo(r) else other() }

// ---------------------------------------------------------------- small pieces
@Composable
fun LimitSign(limit: Int, over: Boolean, size: Dp = 46.dp, num: FontFamily = Fonts.text) {
    Box(Modifier.size(size).clip(CircleShape).background(if (over) Color(0xFFE5484D) else Color.White)
        .border(size * 0.11f, Color(0xFFE5484D), CircleShape), contentAlignment = Alignment.Center) {
        T("$limit", (size.value * 0.4f).sp, if (over) Color.White else Color(0xFF111111), font = num, weight = FontWeight.Bold)
    }
}

/** The floating capsule every live message uses: no frame, no stripes. It turns red as a whole when the driver has to act. */
@Composable
fun Island(alarm: Boolean, modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) =
    Row(modifier.height(80.dp).clip(CircleShape).background(Brush.verticalGradient(if (alarm) listOf(Color(0xFFFF4B3E), Color(0xFFC4190F)) else listOf(Color(0xFF2A2B2F), Color(0xFF151618)))).padding(start = 8.dp, end = 30.dp),
        verticalAlignment = Alignment.CenterVertically, content = content)

/** Limit sign inside a ring that empties as the distance runs out ([left] 1 → 0). */
@Composable
fun RingSign(limit: Int?, left: Float, alarm: Boolean) {
    val f = androidx.compose.animation.core.animateFloatAsState(left.coerceIn(0f, 1f), androidx.compose.animation.core.tween(900, easing = androidx.compose.animation.core.LinearEasing), label = "ring")
    Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
        Ltr { Canvas(Modifier.fillMaxSize()) {
            val w = size.width * .07f; val o = Offset(w / 2, w / 2); val sz = androidx.compose.ui.geometry.Size(size.width - w, size.height - w)
            drawArc(Color.White.copy(alpha = .16f), 0f, 360f, false, o, sz, style = Stroke(w)); drawArc(if (alarm) Color.White else Color(0xFFFFD60A), -90f, 360f * f.value, false, o, sz, style = Stroke(w, cap = StrokeCap.Round))
        } }
        if (limit != null) LimitSign(limit, false, 49.dp, Fonts.inter)
        else Box(Modifier.size(49.dp).clip(CircleShape).background(Color(0xFFFFD60A)), contentAlignment = Alignment.Center) { Icon(Ico.BUMP, Color(0xFF111111), 30.dp, stroke = 2f) }
    }
}

/** A big number with its unit, as in "158 m". */
@Composable
fun Big(value: String, unit: String, color: Color = Color.White) = Row(verticalAlignment = Alignment.Bottom) {
    Ltr { T(value, 36.sp, color, Fonts.inter, FontWeight.SemiBold, lh = 38.sp) }; if (unit.isNotEmpty()) { Spacer(Modifier.width(6.dp)); T(unit, 17.sp, color.copy(alpha = .75f), weight = FontWeight.Medium, modifier = Modifier.padding(bottom = 2.dp)) }
}

@Composable
fun CameraBanner(v: View, modifier: Modifier = Modifier) {
    val cam = v.s.camera ?: return
    val t = LocalStr.current; val lim = cam.limit ?: v.limit
    val fast = v.s.speed > lim + (if (cam.bump) 5f else 0.5f); val span = if (cam.bump) 250f else 900f
    Island(fast, modifier) {
        RingSign(if (cam.bump) null else lim, cam.meters / span, fast)
        Spacer(Modifier.width(18.dp))
        Column(Modifier.widthIn(min = 128.dp)) {
            T(if (fast) t.slowDown else if (cam.bump) t.bump else t.saher, 15.sp, if (fast) Color.White else Color(0xFFB4B7BD), weight = if (fast) FontWeight.Bold else FontWeight.Medium, lh = 20.sp)
            Big("${cam.meters}", t.m)
        }
    }
}

/** Altitude sparkline. */
fun DrawScope.spark(h: List<Float>, color: Color, fillAlpha: Float = 0.15f) {
    if (h.size < 2) { drawLine(color.copy(alpha = .22f), Offset(0f, size.height * .6f), Offset(size.width, size.height * .6f), 3f, StrokeCap.Round); return }
    val span = h.max() - h.min(); val rg = maxOf(12f, span) * 1.25f; val lo = h.min() - (rg - span) / 2
    val path = Path()
    h.forEachIndexed { i, a ->
        val x = i / (h.size - 1f) * size.width; val y = size.height - 4 - (a - lo) / rg * (size.height - 8)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    val fill = Path().apply { addPath(path); lineTo(size.width, size.height); lineTo(0f, size.height); close() }
    drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = fillAlpha), Color.Transparent)))
    drawPath(path, Brush.horizontalGradient(listOf(color.copy(alpha = .15f), color)), style = Stroke(3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    val end = Offset(size.width - 5, size.height - 4 - (h.last() - lo) / rg * (size.height - 8)); drawCircle(color.copy(alpha = .3f), 11f, end); drawCircle(Color.White, 5f, end)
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
