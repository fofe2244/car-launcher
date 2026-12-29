package com.carlauncher

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.SystemClock
import android.view.View
import androidx.compose.ui.graphics.asAndroidPath
import com.carlauncher.ui.Str
import kotlin.math.cos
import kotlin.math.sin

/**
 * The floating speed dial shown over other apps: a small twin of the Ultra theme's gauge with the limit sign on its shoulder.
 * A camera, bump, average-speed, prayer or radio line slides out as a dark capsule beside it.
 * Plain View + Canvas (no Compose in a service window): cheap to draw, redrawn only when values change.
 */
class OverlayView(ctx: Context) : View(ctx) {
    // Sized as a share of the screen (1280 units across), like the launcher itself: head units report arbitrary densities.
    private val d = resources.displayMetrics.let { maxOf(it.widthPixels, it.heightPixels) } / 1280f
    private fun font(id: Int) = androidx.core.content.res.ResourcesCompat.getFont(context, id) ?: Typeface.DEFAULT_BOLD
    private val num = font(R.font.inter_600); private val word = font(R.font.plex_bold)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG); private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val bmp = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val r = RectF(); private val src = android.graphics.Rect(); private val clip = Path()

    private var t: Str? = null
    /** Station whose logo leads the capsule (null = an ordinary warning). */
    var logo: String? = null
        set(v) { if (v != field) { field = v; pic = v?.let { runCatching { context.assets.open("logos/$it.png").use { s -> android.graphics.BitmapFactory.decodeStream(s) } }.getOrNull() }; invalidate() } }
    private var pic: android.graphics.Bitmap? = null
    /** Accent of the theme in use. */
    var acc = Color.rgb(31, 209, 178)
        set(v) { if (v != field) { field = v; shaders(); invalidate() } }
    private var speed = 0; private var limit = 0; private var over = false
    private var row: Row? = null; private var rowW = 0f

    /** What the capsule says. With [value] it is a big number and [unit] under a small [title]; without, [title] and a second line in [unit]. [left] 1 → 0 empties the ring. */
    data class Row(val title: String, val value: String?, val unit: String, val limit: Int? = null, val left: Float? = null, val alarm: Boolean = false, val icon: String = "")

    private val size = 148 * d; private val c0 = size / 2; private val rad = 68 * d; private val hub = 45 * d
    private lateinit var face: Shader; private lateinit var metal: Shader; private lateinit var red: Shader; private lateinit var rim: Shader
    init { shaders() }

    private fun shaders() {
        fun k(f: Float) = Color.rgb((Color.red(acc) * f).toInt(), (Color.green(acc) * f).toInt(), (Color.blue(acc) * f).toInt())
        fun g(vararg c: Int) = LinearGradient(0f, c0 - rad, 0f, c0 + rad, c, null, Shader.TileMode.CLAMP)
        face = g(k(.10f), k(.30f)); metal = g(Color.WHITE, Color.rgb(185, 196, 196), k(.55f)); red = g(Color.rgb(255, 106, 94), Color.rgb(179, 23, 15)); rim = g(Color.rgb(125, 133, 139), Color.rgb(35, 40, 44))
    }

    fun update(t: Str, speed: Int, limit: Int, over: Boolean, row: Row?) {
        val same = this.t?.ar == t.ar && speed == this.speed && limit == this.limit && over == this.over && row == this.row
        // the capsule grows in steps, so a shrinking distance does not resize the window on every fix
        val rw = if (row == null) 0f else {
            text.typeface = word; text.textSize = 20 * d; val u = text.measureText(row.unit); text.textSize = 18 * d; val tw = text.measureText(row.title); text.textSize = 24 * d; val big = text.measureText(row.title)
            val w = if (row.value == null) maxOf(big, u * .9f).coerceAtMost(360 * d) else maxOf(tw, num(row.value.map { '0' }.joinToString("")) + u + 8 * d, 130 * d)
            kotlin.math.ceil((w + 132 * d) / (24 * d)) * 24 * d
        }
        val sizeChange = rw != rowW; rowW = rw
        this.t = t; this.speed = speed; this.limit = limit; this.over = over; this.row = row
        if (sizeChange) requestLayout()
        if (!same) invalidate()
    }

    private val base get() = size + 26 * d
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) = setMeasuredDimension((base + if (row != null) rowW else 0f).toInt(), size.toInt())

    private fun at(rr: Float, deg: Float, f: (Float, Float) -> Unit) { val a = Math.toRadians(deg.toDouble()); f(c0 + rr * cos(a).toFloat(), c0 + rr * sin(a).toFloat()) }

    private fun sign(c: Canvas, x: Float, y: Float, q: Float, v: Int) {
        fill.shader = null; fill.color = Color.WHITE; c.drawCircle(x, y, q, fill); line.shader = null; line.color = Color.rgb(229, 38, 48); line.strokeWidth = q * .2f; c.drawCircle(x, y, q * .9f, line)
        text.textAlign = Paint.Align.CENTER; text.typeface = num; text.textSize = q * (if (v >= 100) .7f else .85f); text.color = Color.rgb(17, 17, 17); c.drawText("$v", x, y + text.textSize * .36f, text)
    }
    private fun glyph(c: Canvas, path: String, x: Float, y: Float, s: Float, color: Int) {
        val p = Path(androidx.compose.ui.graphics.vector.PathParser().parsePathString(path).toPath().asAndroidPath()); line.shader = null; line.color = color; line.strokeWidth = 2f; line.strokeCap = Paint.Cap.ROUND
        c.save(); c.translate(x - s / 2, y - s / 2); c.scale(s / 24, s / 24); c.drawPath(p, line); c.restore(); line.strokeCap = Paint.Cap.BUTT
    }
    /** Sets the paint for the big number and returns its width. */
    private fun num(v: String): Float { text.typeface = num; text.textSize = 40 * d; return text.measureText(v) }
    private fun fit(v: String) = android.text.TextUtils.ellipsize(v, android.text.TextPaint(text), 360 * d, android.text.TextUtils.TruncateAt.END).toString()

    override fun onDraw(c: Canvas) {
        val t = t ?: return
        // a slow breath on the rim while over the limit (redraws itself ~30 fps only in that state)
        val pulse = if (over) 0.5f + 0.5f * sin(SystemClock.uptimeMillis() / 260.0).toFloat() else 0f

        row?.let { m ->
            // the same capsule as inside the launcher: one body colour, a ring that empties with the distance, one big number
            val h = 92 * d; val top = c0 - h / 2; val right = base + rowW - 2 * d; val hot = m.alarm
            r.set(c0, top, right, top + h); fill.shader = LinearGradient(0f, top, 0f, top + h, if (hot) Color.rgb(255, 75, 62) else Color.rgb(42, 43, 47), if (hot) Color.rgb(196, 25, 15) else Color.rgb(21, 22, 24), Shader.TileMode.CLAMP)
            c.drawRoundRect(r, h / 2, h / 2, fill); fill.shader = null
            val ix = right - 10 * d - 36 * d; val ir = 36 * d; val b = pic
            if (b != null) { r.set(ix - ir, c0 - ir, ix + ir, c0 + ir); src.set(0, 0, b.width, b.height); clip.reset(); clip.addCircle(ix, c0, ir, Path.Direction.CW); c.save(); c.clipPath(clip); fill.color = Color.WHITE; c.drawPaint(fill); c.drawBitmap(b, src, r, bmp); c.restore() }
            else if (m.limit != null || m.left != null) {
                val rr = ir - 2.5f * d; r.set(ix - rr, c0 - rr, ix + rr, c0 + rr); line.shader = null; line.strokeWidth = 5 * d; line.color = Color.argb(44, 255, 255, 255); c.drawCircle(ix, c0, rr, line)
                line.color = if (hot) Color.WHITE else Color.rgb(255, 214, 10); line.strokeCap = Paint.Cap.ROUND; c.drawArc(r, -90f, 360f * (m.left ?: 1f).coerceIn(0f, 1f), false, line); line.strokeCap = Paint.Cap.BUTT
                if (m.limit != null) sign(c, ix, c0, 28 * d, m.limit) else { fill.color = Color.rgb(255, 214, 10); c.drawCircle(ix, c0, 28 * d, fill); glyph(c, com.carlauncher.ui.Ico.BUMP, ix, c0, 34 * d, Color.rgb(17, 17, 17)) }
            } else { fill.color = Color.argb(56, Color.red(acc), Color.green(acc), Color.blue(acc)); c.drawCircle(ix, c0, ir, fill); glyph(c, m.icon, ix, c0, 36 * d, acc) }
            val x = ix - ir - 18 * d
            text.textAlign = Paint.Align.RIGHT
            if (m.value == null) { text.typeface = word; text.textSize = 24 * d; text.color = Color.WHITE; val two = m.unit.isNotEmpty(); c.drawText(fit(m.title), x, c0 + (if (two) -4 else 8) * d, text); if (two) { text.textSize = 18 * d; text.color = Color.rgb(180, 183, 189); c.drawText(fit(m.unit), x, c0 + 24 * d, text) } }
            else {
                text.typeface = word; text.textSize = 18 * d; text.color = if (hot) Color.WHITE else Color.rgb(180, 183, 189); c.drawText(m.title, x, c0 - 13 * d, text)
                // number then unit in reading order: Arabic puts the unit on the left, English on the right
                val nw = num(m.value); val rtl = t.ar; text.typeface = word; text.textSize = 20 * d; val uw = text.measureText(m.unit)
                text.color = Color.argb(200, 255, 255, 255); c.drawText(m.unit, if (rtl) x - nw - 8 * d else x, c0 + 28 * d, text)
                num(m.value); text.color = Color.WHITE; c.drawText(m.value, if (rtl) x else x - uw - 8 * d, c0 + 28 * d, text)
            }
            text.textAlign = Paint.Align.CENTER
        }

        // dial
        fill.shader = face; c.drawCircle(c0, c0, rad, fill)
        val f = (speed / 220f).coerceIn(0f, 1f); val mid = (rad - 3 * d + hub) / 2; r.set(c0 - mid, c0 - mid, c0 + mid, c0 + mid)
        if (f > 0f) { line.shader = if (over) red else metal; line.strokeWidth = rad - 3 * d - hub; c.drawArc(r, 135f, 270f * f, false, line) }
        line.shader = null
        for (i in 0..22) {
            val on = i / 22f <= f; val big = i % 4 == 0; val a = 135f + 270f * i / 22f
            line.color = if (on && !over) Color.argb(if (big) 230 else 110, 0, 0, 0) else Color.argb(if (big) 235 else 110, 255, 255, 255); line.strokeWidth = (if (big) 2.2f else 1.3f) * d
            at(rad - (if (big) 12 else 8) * d, a) { x, y -> at(rad - 3 * d, a) { x2, y2 -> c.drawLine(x, y, x2, y2, line) } }
        }
        val la = 135f + 270f * (limit / 220f).coerceIn(0f, 1f)
        line.color = if (over) Color.WHITE else Color.rgb(255, 69, 58); line.strokeWidth = 4 * d; at(rad - 14 * d, la) { x, y -> at(rad, la) { x2, y2 -> c.drawLine(x, y, x2, y2, line) } }
        line.shader = rim; line.strokeWidth = 2.5f * d; c.drawCircle(c0, c0, rad, line); line.shader = null
        if (over) { line.color = Color.argb((90 + 165 * pulse).toInt(), 255, 69, 58); line.strokeWidth = 4 * d; c.drawCircle(c0, c0, rad + 2 * d, line) }

        // hub: the number
        fill.shader = null; fill.color = Color.rgb(3, 4, 5); c.drawCircle(c0, c0, hub, fill)
        line.color = if (over) Color.rgb(255, 69, 58) else acc; line.strokeWidth = 2.5f * d; r.set(c0 - hub + 4 * d, c0 - hub + 4 * d, c0 + hub - 4 * d, c0 + hub - 4 * d); c.drawArc(r, 150f, 240f, false, line)
        text.typeface = num; text.textSize = (if (speed >= 100) 36 else 43) * d; text.color = if (over) Color.rgb(255, 92, 82) else Color.WHITE; c.drawText("$speed", c0, c0 + 11 * d, text)
        text.typeface = word; text.textSize = 12.5f * d; text.color = Color.rgb(160, 164, 170); c.drawText(t.kmh, c0, c0 + 29 * d, text)

        // limit sign on the dial's shoulder, unless the capsule is already showing the one that matters
        if (row?.limit == null) { val sx = base - 29 * d; val sy = size - 29 * d; fill.color = Color.rgb(3, 4, 5); c.drawCircle(sx, sy, 29 * d, fill); sign(c, sx, sy, 27 * d, limit) }
        if (over) postInvalidateDelayed(33)
    }
}
