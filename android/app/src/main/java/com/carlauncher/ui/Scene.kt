package com.carlauncher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import com.carlauncher.core.Astro
import com.carlauncher.core.Clock
import com.carlauncher.core.Core
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.*

/*
 * The live road behind the Ultra dials. Nothing in it is decoration: the streets are the shipped OpenStreetMap roads around the car,
 * seen from above and behind it; cameras, bumps, fuel stations and mosques stand where they really are; the sun, the moon's phase and
 * the colour of the sky follow the clock and the position. All offline.
 */
private class Thing(val kind: Char, val x: Float, val y: Float)          // c camera, b bump, f fuel, m mosque

/** Everything within about 1.5 km, in metres east/north of an origin. */
private class World(val lat: Double, val lon: Double, val seg: FloatArray, val wide: FloatArray, val things: List<Thing>) {
    private val k = cos(lat * PI / 180) * 111_320
    fun x(lo: Double) = ((lo - lon) * k).toFloat()
    fun y(la: Double) = ((la - lat) * 110_900).toFloat()
    val n get() = wide.size

    /** The road we are on, followed forward through its joints: points in metres, starting beside the car. */
    fun ahead(px: Float, py: Float, hdg: Float): FloatArray {
        val hx = sin(hdg * PI.toFloat() / 180); val hy = cos(hdg * PI.toFloat() / 180)
        var best = -1; var bd = 28f; var fwd = true
        for (i in 0 until n) {
            val ax = seg[i * 4]; val ay = seg[i * 4 + 1]; val dx = seg[i * 4 + 2] - ax; val dy = seg[i * 4 + 3] - ay; val l = hypot(dx, dy); if (l < 1f) continue
            val al = (dx * hx + dy * hy) / l; if (abs(al) < .8f) continue
            val t = (((px - ax) * dx + (py - ay) * dy) / (l * l)).coerceIn(0f, 1f); val d = hypot(ax + t * dx - px, ay + t * dy - py) + (1 - abs(al)) * 20
            if (d < bd) { bd = d; best = i; fwd = al > 0 }
        }
        if (best < 0) return FloatArray(0)
        val out = ArrayList<Float>(); out += px; out += py
        var cur = best; var len = 0f; val used = HashSet<Int>()
        while (len < 1100 && used.add(cur) && out.size < 160) {
            val o = cur * 4; val sx = if (fwd) seg[o] else seg[o + 2]; val sy = if (fwd) seg[o + 1] else seg[o + 3]; val ex = if (fwd) seg[o + 2] else seg[o]; val ey = if (fwd) seg[o + 3] else seg[o + 1]
            out += ex; out += ey; val l = hypot(ex - sx, ey - sy); len += l
            var nb = -1; var na = .75f; var nf = true
            for (i in 0 until n) if (i !in used) {
                val a = i * 4; val s = hypot(seg[a] - ex, seg[a + 1] - ey) < 3f; val e = hypot(seg[a + 2] - ex, seg[a + 3] - ey) < 3f; if (!s && !e) continue
                val dx = (seg[a + 2] - seg[a]) * (if (s) 1 else -1); val dy = (seg[a + 3] - seg[a + 1]) * (if (s) 1 else -1); val m = hypot(dx, dy); if (m < .5f || l < .5f) continue
                val c = (dx * (ex - sx) + dy * (ey - sy)) / (m * l); if (c > na) { na = c; nb = i; nf = s }
            }
            if (nb < 0) break; cur = nb; fwd = nf
        }
        return out.toFloatArray()
    }
}

/** Corner cutting, twice: the mapped joints become the curve a driver would take. */
private fun round(p: FloatArray): FloatArray { var a = p; repeat(2) { val n = a.size / 2; if (n < 3) return a; val o = ArrayList<Float>(a.size * 2); o += a[0]; o += a[1]
    for (i in 0 until n - 1) { val x = a[i * 2]; val y = a[i * 2 + 1]; val u = a[i * 2 + 2]; val v = a[i * 2 + 3]; o += x * .75f + u * .25f; o += y * .75f + v * .25f; o += x * .25f + u * .75f; o += y * .25f + v * .75f }
    o += a[n * 2 - 2]; o += a[n * 2 - 1]; a = o.toFloatArray() }; return a }

private fun load(lat: Double, lon: Double): World {
    val r = Core.engine.roads; val k = cos(lat * PI / 180); val dla = .015; val dlo = .015 / k
    val o = World(lat, lon, FloatArray(0), FloatArray(0), emptyList())
    val l = runCatching { r.lines(lat - dla, lon - dlo, lat + dla, lon + dlo) }.getOrDefault(emptyList())
        .sortedBy { a -> min(hypot(o.x(a[1]), o.y(a[0])), min(hypot(o.x(a[3]), o.y(a[2])), hypot(o.x((a[1] + a[3]) / 2), o.y((a[0] + a[2]) / 2)))) }.take(900)
    val s = FloatArray(l.size * 4); val w = FloatArray(l.size)
    l.forEachIndexed { i, a -> s[i * 4] = o.x(a[1]); s[i * 4 + 1] = o.y(a[0]); s[i * 4 + 2] = o.x(a[3]); s[i * 4 + 3] = o.y(a[2]); w[i] = if (a[4] >= 100) 15f else if (a[4] >= 70) 12f else 8.5f }
    val things = ArrayList<Thing>()
    runCatching { r.camerasIn(lat - dla, lon - dlo, lat + dla, lon + dlo).forEach { things += Thing('c', o.x(it.second), o.y(it.first)) } }
    Core.engine.marks.marks.forEach { if (abs(it.lat - lat) < dla && abs(it.lon - lon) < dlo) things += Thing(if (it.bump) 'b' else 'c', o.x(it.lon), o.y(it.lat)) }
    runCatching { r.places("f", lat, lon, 14).forEach { if (it.meters < 1500) things += Thing('f', o.x(it.lon), o.y(it.lat)) } }
    runCatching { r.places("m", lat, lon, 26).forEach { if (it.meters < 1200) things += Thing('m', o.x(it.lon), o.y(it.lat)) } }
    return World(lat, lon, s, w, things)
}

// ---------------------------------------------------------------- sky
private class Sky(val sunAlt: Float, val sunAz: Float, val moonAlt: Float, val moonAz: Float, val age: Int)

/** Sun and moon as seen from here now, degrees. The moon is placed from its Hijri age, which is good to a few degrees. */
private fun skyAt(lat: Double, lon: Double): Sky {
    val ms = Clock.now(); val d = ms / 86_400_000.0 - 10957.5                       // days since J2000
    val g = Math.toRadians(357.529 + 0.98560028 * d); val q = 280.459 + 0.98564736 * d
    val sunL = q + 1.915 * sin(g) + .020 * sin(2 * g); val e = Math.toRadians(23.44); val gmst = 280.46062 + 360.98564737 * d
    fun place(ecl: Double): Pair<Float, Float> {
        val l = Math.toRadians(ecl); val ra = atan2(cos(e) * sin(l), cos(l)); val dec = asin(sin(e) * sin(l))
        val h = Math.toRadians(gmst + lon) - ra; val f = Math.toRadians(lat)
        val alt = asin(sin(f) * sin(dec) + cos(f) * cos(dec) * cos(h)); val az = atan2(-sin(h), tan(dec) * cos(f) - sin(f) * cos(h))
        return Math.toDegrees(alt).toFloat() to ((Math.toDegrees(az) + 360) % 360).toFloat()
    }
    val age = runCatching { Astro.hijri()?.first }.getOrNull() ?: 14
    val s = place(sunL); val m = place(sunL + (age + .3) * 12.19)
    return Sky(s.first, s.second, m.first, m.second, age)
}

private val SKY = listOf(      // sun altitude → zenith, middle, horizon
    -16f to Triple(Color(0xFF010206), Color(0xFF050A18), Color(0xFF0E1D33)), -8f to Triple(Color(0xFF050818), Color(0xFF1B1D45), Color(0xFF6A3B62)),
    -2f to Triple(Color(0xFF101A3C), Color(0xFF5A3A6E), Color(0xFFF08A54)), 5f to Triple(Color(0xFF2B5C96), Color(0xFF8FA6BE), Color(0xFFFFC98A)), 14f to Triple(Color(0xFF3C86CF), Color(0xFF8FC0EA), Color(0xFFDDEBF5)))
private fun skyColors(alt: Float): Triple<Color, Color, Color> {
    if (alt <= SKY[0].first) return SKY[0].second; if (alt >= SKY.last().first) return SKY.last().second
    val i = SKY.indexOfLast { it.first <= alt }; val a = SKY[i]; val b = SKY[i + 1]; val f = (alt - a.first) / (b.first - a.first)
    return Triple(lerp(a.second.first, b.second.first, f), lerp(a.second.second, b.second.second, f), lerp(a.second.third, b.second.third, f))
}
private val STARS = kotlin.random.Random(7).let { r -> List(150) { Triple(r.nextFloat() * 360, 3 + r.nextFloat() * 27, r.nextFloat()) } }

// ---------------------------------------------------------------- camera: metres → screen (1280-wide units)
private const val HZ = 236f; private const val F = 700f; private const val UP = 16f; private const val BACK = 54f; private const val FAR = 1300f
private fun wrap(a: Float) = ((a % 360) + 540) % 360 - 180

@Composable
internal fun LiveRoad(v: View, ctl: Ctl, modifier: Modifier, car: Boolean = true) {
    val p = LocalPal.current; val st = rememberUpdatedState(v)
    var world by remember { mutableStateOf<World?>(null) }; var sky by remember { mutableStateOf(Sky(-30f, 270f, 40f, 180f, 14)) }
    var frame by remember { mutableIntStateOf(0) }
    val eye = remember { FloatArray(3) }                 // x, y, heading as drawn
    var path by remember { mutableStateOf(FloatArray(0)) }
    fun pos(): Pair<Double, Double> { val s = st.value.s; return if (s.simulated) s.lat to s.lon else Core.engine.here ?: ctl.prefs.lastPos() ?: (s.lat to s.lon) }

    LaunchedEffect(Unit) {
        while (true) {
            val (la, lo) = pos(); val w = world; val rev = Core.engine.marks.marks.size
            if (w == null || Astro.distanceM(la, lo, w.lat, w.lon) > 350 || rev != markRev) {
                markRev = rev; val nw = withContext(Dispatchers.IO) { load(la, lo) }
                if (w != null) { eye[0] += nw.x(w.lon); eye[1] += nw.y(w.lat) } else { eye[0] = 0f; eye[1] = 0f; eye[2] = st.value.s.heading }
                world = nw; path = FloatArray(0)
            }
            sky = skyAt(la, lo); delay(1000)
        }
    }
    // Glides between GPS fixes by dead reckoning, at half the display rate; stops drawing completely once the car has settled.
    LaunchedEffect(Unit) {
        var lastLa = 0.0; var lastLo = 0.0; var fixAt = 0L; var prev = 0L; var turn = 0; var pathAt = 0L; var last = 0L; var gap = 16f; var every = 2
        while (true) {
            val now = withFrameNanos { it }; 
            // a head unit that cannot keep up gets fewer scene frames, so the numbers and touches stay instant
            if (last != 0L) gap += (((now - last) / 1e6f).coerceAtMost(100f) - gap) * .02f; last = now
            every = if (gap > 34) 5 else if (gap > 23) 3 else if (gap < 19) 2 else every
            if (++turn % every != 0) continue
            val w = world; if (w == null) { delay(100); continue }
            val dt = ((now - prev) / 1e9f).coerceIn(0f, .2f); prev = now
            val (la, lo) = pos(); if (la != lastLa || lo != lastLo) { lastLa = la; lastLo = lo; fixAt = now }
            val spd = Live.speed / 3.6f; val h = st.value.s.heading; val lead = spd * ((now - fixAt) / 1e9f).coerceIn(0f, 1.6f); val hr = h * PI.toFloat() / 180
            val tx = w.x(lo) + sin(hr) * lead; val ty = w.y(la) + cos(hr) * lead
            val ex = tx - eye[0]; val ey = ty - eye[1]; val eh = wrap(h - eye[2])
            if (hypot(ex, ey) > 120) { eye[0] = tx; eye[1] = ty; eye[2] = h }
            else { eye[0] += sin(hr) * spd * dt; eye[1] += cos(hr) * spd * dt; val g = 1 - exp(-dt * 2.6f); eye[0] += (tx - eye[0]) * g; eye[1] += (ty - eye[1]) * g; eye[2] += eh * (1 - exp(-dt * 3.2f)) }
            if (now - pathAt > 700_000_000L) { pathAt = now; path = round(w.ahead(eye[0], eye[1], eye[2])) }
            frame++
            if (spd < .3f && hypot(ex, ey) < .4f && abs(eh) < .3f) { delay(400); last = 0L }
        }
    }

    val a = remember { Path() }; val b = remember { Path() }
    Canvas(modifier) {
        frame                                            // redraw on every step
        val u = size.width / 1280f
        scale(u, u, Offset.Zero) { paint(p, world, sky, eye, path, st.value, size.height / u, a, b, car) }
    }
}
private var markRev = -1

private fun DrawScope.paint(p: Pal, w: World?, sky: Sky, eye: FloatArray, way: FloatArray, v: View, height: Float, edge: Path, body: Path, car: Boolean) {
    val hdg = eye[2]; val cx = 640f
    // By day the light theme gets the true sky. The dark theme keeps the same colours, sunk so white text always reads.
    val alt = if (p.light) max(sky.sunAlt, 6f) else sky.sunAlt; val c = skyColors(alt); val dim = if (p.light) 0f else (.35f + .3f * ((sky.sunAlt + 2) / 16).coerceIn(0f, 1f))
    fun tone(x: Color) = if (p.light) lerp(x, Color.White, .35f) else lerp(x, Color.Black, dim)
    val zen = tone(c.first); val mid = tone(c.second); val hor = lerp(c.third, if (p.light) Color.White else Color.Black, if (p.light) .2f else dim * .8f)
    drawRect(Brush.verticalGradient(0f to zen, .62f to mid, 1f to hor, startY = 0f, endY = HZ), size = Size(1280f, HZ + 1))

    fun skyX(az: Float) = cx + wrap(az - hdg) * 13f
    fun skyY(al: Float) = HZ - al * 6.6f
    val dark = ((-sky.sunAlt - 5) / 9).coerceIn(0f, 1f)
    if (dark > 0 && !p.light) for (s in STARS) { val x = skyX(s.first); if (x > -5 && x < 1285) drawCircle(Color.White.copy(alpha = dark * (.25f + .7f * s.third * s.third)), .8f + 1.3f * s.third * s.third, Offset(x, skyY(s.second))) }
    // moon: the lit part follows the Hijri day
    if (sky.moonAlt > 0 && !p.light) { val x = skyX(sky.moonAz); val y = skyY(sky.moonAlt.coerceAtMost(29f)); if (x > -60 && x < 1340) {
        val r = 15f; val lit = .35f + .65f * dark; val at = Offset(x, y); val ph = (sky.age / 29.53f).coerceIn(0f, 1f)
        drawCircle(Brush.radialGradient(listOf(Color(0xFFDFE8FF).copy(alpha = .22f * lit), Color.Transparent), at, 64f), 64f, at); drawCircle(Color(0xFF1A2233).copy(alpha = lit), r, at)
        val k = cos(2 * PI.toFloat() * ph); val side = if (ph < .5f) 1f else -1f      // waxing: lit on the right
        body.reset(); for (i in 0..24) { val t = PI.toFloat() * i / 24; val px = x + side * r * sin(t); val py = y - r * cos(t); if (i == 0) body.moveTo(px, py) else body.lineTo(px, py) }
        for (i in 24 downTo 0) { val t = PI.toFloat() * i / 24; body.lineTo(x + side * r * k * sin(t), y - r * cos(t)) }; body.close(); drawPath(body, Color(0xFFF4F1E4).copy(alpha = lit))
    } }
    if (sky.sunAlt > -14) { val x = skyX(sky.sunAz); val y = skyY(sky.sunAlt.coerceIn(-3f, 29f)); val warm = lerp(Color(0xFFFF9A5A), Color(0xFFFFF3D6), (sky.sunAlt / 14).coerceIn(0f, 1f)); val s = ((sky.sunAlt + 14) / 14).coerceIn(0f, 1f) * ((105 - abs(wrap(sky.sunAz - hdg))) / 40).coerceIn(0f, 1f)      // nothing when it is behind us
        drawRect(Brush.radialGradient(listOf(warm.copy(alpha = (if (p.light) .8f else .5f) * s), Color.Transparent), Offset(x, y), 420f), size = Size(1280f, HZ)); if (sky.sunAlt > -.8f) drawCircle(lerp(warm, Color.White, .5f), 17f, Offset(x, y)) }

    // ground, hazy where it meets the sky
    val soil = if (p.light) Color(0xFFD9DEE2) else lerp(Color(0xFF04070A), mix(p.acc, .16f), .55f)
    drawRect(Brush.verticalGradient(0f to lerp(hor, soil, .25f), .16f to soil, 1f to if (p.light) Color(0xFFC9D0D6) else Color(0xFF020304), startY = HZ, endY = height), Offset(0f, HZ), Size(1280f, height - HZ))
    drawRect(Brush.verticalGradient(listOf(Color.Transparent, hor.copy(alpha = .9f), Color.Transparent), HZ - 5, HZ + 5), Offset(0f, HZ - 5), Size(1280f, 10f))
    w ?: return
    val a = hdg * PI.toFloat() / 180; val sn = sin(a); val cs = cos(a)
    fun rx(x: Float, y: Float) = (x - eye[0]) * cs - (y - eye[1]) * sn
    fun rz(x: Float, y: Float) = (x - eye[0]) * sn + (y - eye[1]) * cs + BACK
    val near = 13f
    fun sx(x: Float, z: Float) = cx + x * F / z
    fun sy(z: Float) = HZ + UP * F / z

    // survey dots fixed to the ground, so motion shows even where no road is mapped
    val dot = if (p.light) Color(0xFF7C8790) else lerp(p.acc, Color.White, .3f); val g = 40f; val gx = floor(eye[0] / g); val gy = floor(eye[1] / g)
    for (i in -9..9) for (j in -9..9) { val x = (gx + i) * g; val y = (gy + j) * g; val z = rz(x, y); if (z < near || z > 380) continue; val px = sx(rx(x, y), z); if (px < 0 || px > 1280) continue
        drawCircle(dot.copy(alpha = .30f * (1 - z / 380)), (90f / z).coerceIn(.7f, 3f), Offset(px, sy(z))) }

    /** One stretch of road as a quad on the ground, clipped at the near plane. */
    fun quad(to: Path, x1: Float, z1: Float, x2: Float, z2: Float, wd: Float) {
        var ax = x1; var az = z1; var bx = x2; var bz = z2
        if (az < near && bz < near || az > FAR && bz > FAR) return
        if (az < near) { val t = (near - az) / (bz - az); ax += (bx - ax) * t; az = near }; if (bz < near) { val t = (near - bz) / (az - bz); bx += (ax - bx) * t; bz = near }
        val dx = bx - ax; val dz = bz - az; val l = hypot(dx, dz); if (l < .3f) return
        val nx = -dz / l * wd / 2; val nz = dx / l * wd / 2; val ox = dx / l * wd * .22f; val oz = dz / l * wd * .22f
        fun pt(x: Float, z: Float, first: Boolean = false) { val zz = max(z, near * .8f); val X = sx(x, zz); val Y = sy(zz); if (first) to.moveTo(X, Y) else to.lineTo(X, Y) }
        pt(ax + nx - ox, az + nz - oz, true); pt(bx + nx + ox, bz + nz + oz); pt(bx - nx + ox, bz - nz + oz); pt(ax - nx - ox, az - nz - oz); to.close()
    }
    val kerb = if (p.light) Color(0xFF8E99A3) else lerp(p.acc, Color.White, .35f); val tar = if (p.light) Color(0xFFF6F8F9) else Color(0xFF12181C)
    // three depth bands: far roads fade into the haze
    for (band in 0..2) {
        val lo = floatArrayOf(480f, 170f, -999f)[band]; val hi = floatArrayOf(FAR, 480f, 170f)[band]; val al = floatArrayOf(.25f, .6f, 1f)[band]
        edge.reset(); body.reset(); edge.fillType = PathFillType.NonZero; body.fillType = PathFillType.NonZero
        for (i in 0 until w.n) {
            val o = i * 4; val x1 = rx(w.seg[o], w.seg[o + 1]); val z1 = rz(w.seg[o], w.seg[o + 1]); val x2 = rx(w.seg[o + 2], w.seg[o + 3]); val z2 = rz(w.seg[o + 2], w.seg[o + 3])
            val m = (max(z1, near) + max(z2, near)) / 2; if (max(z1, z2) < near || m < lo || m >= hi) continue
            quad(edge, x1, z1, x2, z2, w.wide[i] + if (band == 2) 1.6f else 3f); quad(body, x1, z1, x2, z2, w.wide[i])
        }
        drawPath(edge, kerb.copy(alpha = al * .55f)); drawPath(body, lerp(soil, tar, al))
    }
    // our own road, lit up ahead
    if (way.size >= 4) {
        val hue = if (v.over) Color(0xFFFF453A) else p.acc
        for (pass in 0..1) { edge.reset(); edge.fillType = PathFillType.NonZero
            for (i in 0 until way.size / 2 - 1) quad(edge, rx(way[i * 2], way[i * 2 + 1]), rz(way[i * 2], way[i * 2 + 1]), rx(way[i * 2 + 2], way[i * 2 + 3]), rz(way[i * 2 + 2], way[i * 2 + 3]), if (pass == 0) 10f else 3.6f)
            drawPath(edge, Brush.verticalGradient(0f to hue.copy(alpha = .15f), .25f to hue.copy(alpha = if (pass == 0) .28f else 1f), 1f to (if (pass == 0) hue.copy(alpha = .12f) else lerp(hue, Color.White, .35f)), startY = HZ, endY = 520f), alpha = if (car) 1f else .5f) }
    }
    // landmarks, far to near
    w.things.mapNotNull { t -> val z = rz(t.x, t.y); val x = rx(t.x, t.y); if (z < 30 || z > 950 || abs(x) > z * 1.1f + 60) null else Triple(t, x, z) }.sortedByDescending { it.third }.forEach { (t, x, z) -> landmark(t.kind, sx(x, z), sy(z), F / z, (1.15f - z / 950).coerceIn(.15f, 1f), p, body) }

    if (!car) return
    // the car: an arrowhead lying on the asphalt
    fun g(x: Float, y: Float) = Offset(sx(x, BACK + y), sy(BACK + y))
    val o = g(0f, 0f); drawOval(Brush.radialGradient(listOf(p.acc.copy(alpha = .55f), Color.Transparent), o, 92f), Offset(o.x - 92, o.y - 38), Size(184f, 76f))
    fun arrow(lift: Float, k: Color) { body.reset(); listOf(g(0f, 5.4f), g(2.5f, -4.6f), g(0f, -2.4f), g(-2.5f, -4.6f)).forEachIndexed { i, q -> if (i == 0) body.moveTo(q.x, q.y - lift) else body.lineTo(q.x, q.y - lift) }; body.close(); drawPath(body, k); drawPath(body, k, style = Stroke(4f, join = StrokeJoin.Round)) }
    arrow(0f, Color.Black.copy(alpha = .5f)); arrow(7f, mix(p.acc, .6f)); arrow(10f, Color.White)
}

/** [s] = pixels per metre there; heights are exaggerated far away so things stay legible. */
private fun DrawScope.landmark(kind: Char, x: Float, y: Float, s: Float, al: Float, p: Pal, t: Path) {
    when (kind) {
        'c' -> { val h = max(9f * s, 30f); val k = Color(0xFFFFD60A)
            drawOval(k.copy(alpha = .35f * al), Offset(x - h * .7f, y - h * .16f), Size(h * 1.4f, h * .32f)); drawLine(Color.White.copy(alpha = al), Offset(x, y), Offset(x, y - h), max(1.5f, h * .05f))
            drawRoundRect(k.copy(alpha = al), Offset(x - h * .27f, y - h * 1.2f), Size(h * .54f, h * .36f), androidx.compose.ui.geometry.CornerRadius(h * .08f)); drawCircle(Color.Black.copy(alpha = al), h * .1f, Offset(x, y - h * 1.02f)) }
        'b' -> { val w = max(12f * s, 26f); val h = max(1.8f * s * .5f, 5f); for (i in 0 until 6) drawRect(if (i % 2 == 0) Color(0xFFFFD60A) else Color(0xFF111111), Offset(x - w / 2 + w * i / 6, y - h), Size(w / 6 + .5f, h)) }
        'f' -> { val h = max(11f * s, 26f); val r = h * .34f; val c = Offset(x, y - h); drawLine(Color(0xFFFF9F0A).copy(alpha = al * .7f), Offset(x, y), c, max(1.2f, h * .04f)); drawCircle(Color(0xFFFF9F0A).copy(alpha = al), r, c)
            translate(c.x - r * .62f, c.y - r * .62f) { scale(r * 1.24f / 24, r * 1.24f / 24, Offset.Zero) { drawPath(Ico.path(Ico.FUEL), Color.White.copy(alpha = al), style = Stroke(2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)) } } }
        else -> { val h = max(20f * s, 16f); val w = h * .62f; val k = (if (p.light) Color(0xFF6E7C88) else Color(0xFF9FB4C4)).copy(alpha = al * .75f)     // dome and minaret
            t.reset(); t.moveTo(x - w * .5f, y); t.lineTo(x - w * .5f, y - h * .3f); t.lineTo(x - w * .4f, y - h * .3f); t.cubicTo(x - w * .42f, y - h * .56f, x - w * .16f, y - h * .6f, x - w * .08f, y - h * .7f)
            t.cubicTo(x, y - h * .6f, x + w * .26f, y - h * .56f, x + w * .24f, y - h * .3f); t.lineTo(x + w * .32f, y - h * .3f); t.lineTo(x + w * .32f, y - h * .84f); t.lineTo(x + w * .4f, y - h); t.lineTo(x + w * .48f, y - h * .84f); t.lineTo(x + w * .48f, y); t.close()
            drawPath(t, k); if (!p.light) drawCircle(Color(0xFF7CFFB0).copy(alpha = al), max(1f, h * .035f), Offset(x + w * .4f, y - h * .8f)) }
    }
}
