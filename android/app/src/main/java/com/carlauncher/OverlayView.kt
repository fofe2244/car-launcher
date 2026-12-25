package com.carlauncher

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.SystemClock
import android.view.View
import com.carlauncher.ui.Str

/**
 * The floating warning shown over other apps: speed-limit sign + current speed, and a Saher camera row.
 * Plain View + Canvas (no Compose in a service window): cheap to draw, redrawn only when values change.
 */
class OverlayView(ctx: Context) : View(ctx) {
    // Sized as a share of the screen (1280 units across), like the launcher itself: head units report arbitrary densities.
    private val d = resources.displayMetrics.let { maxOf(it.widthPixels, it.heightPixels) } / 1280f
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = androidx.core.content.res.ResourcesCompat.getFont(ctx, R.font.tajawal_bold) ?: Typeface.DEFAULT_BOLD }
    private val r = RectF()

    private var t: Str? = null
    private var speed = 0; private var limit = 0; private var over = false
    private var camM: Int? = null; private var camLim = 0; private var avg = false; private var camFast = false

    fun update(t: Str, speed: Int, limit: Int, over: Boolean, camM: Int?, camLim: Int, avg: Boolean, camFast: Boolean) {
        val sizeChange = (camM == null) != (this.camM == null) || this.t?.ar != t.ar
        val same = !sizeChange && speed == this.speed && limit == this.limit && over == this.over && camM == this.camM && camLim == this.camLim && camFast == this.camFast
        this.t = t; this.speed = speed; this.limit = limit; this.over = over; this.camM = camM; this.camLim = camLim; this.avg = avg; this.camFast = camFast
        if (sizeChange) requestLayout()
        if (!same || over || camFast) invalidate()
    }

    private val w get() = (if (camM != null) 300 else 190) * d
    private val h get() = (if (camM != null) 150 else 96) * d

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) = setMeasuredDimension(w.toInt(), h.toInt())

    override fun onDraw(c: Canvas) {
        val t = t ?: return
        val alarm = over || camFast
        // pulse while over the limit (redraws itself ~30 fps only in that state)
        val pulse = if (alarm) (0.5f + 0.5f * kotlin.math.sin(SystemClock.uptimeMillis() / 160.0).toFloat()) else 0f
        r.set(0f, 0f, w, h)
        fill.style = Paint.Style.FILL
        fill.color = if (alarm) Color.argb(235, (120 + 80 * pulse).toInt(), 18, 24) else Color.argb(225, 18, 20, 26)
        c.drawRoundRect(r, 22 * d, 22 * d, fill)
        fill.style = Paint.Style.STROKE; fill.strokeWidth = 2 * d
        fill.color = if (alarm) Color.rgb(255, 77, 94) else Color.argb(90, 255, 255, 255)
        c.drawRoundRect(r, 22 * d, 22 * d, fill)

        // speed-limit sign
        val cx = 48 * d; val cy = 48 * d; val rad = 34 * d
        fill.style = Paint.Style.FILL; fill.color = Color.WHITE; c.drawCircle(cx, cy, rad, fill)
        fill.style = Paint.Style.STROKE; fill.strokeWidth = 7 * d; fill.color = Color.rgb(226, 35, 46); c.drawCircle(cx, cy, rad - 3.5f * d, fill)
        text.color = Color.rgb(17, 17, 17); text.textSize = (if (limit >= 100) 24 else 28) * d
        c.drawText("$limit", cx, cy + text.textSize * 0.36f, text)

        // current speed
        val sx = 96 * d + (w - 96 * d) / 2
        text.color = if (alarm) Color.WHITE else Color.rgb(244, 245, 247); text.textSize = 44 * d
        c.drawText("$speed", sx, 56 * d, text)
        text.textSize = 13 * d; text.color = Color.argb(200, 255, 255, 255)
        c.drawText(if (over) t.slowDown else t.kmh, sx, 80 * d, text)

        // Saher camera row
        camM?.let { m ->
            fill.style = Paint.Style.FILL; fill.color = Color.rgb(255, 196, 0)
            r.set(10 * d, 100 * d, w - 10 * d, h - 10 * d); c.drawRoundRect(r, 14 * d, 14 * d, fill)
            text.color = Color.rgb(17, 17, 17); text.textSize = 19 * d
            c.drawText("📷 ${if (avg) t.avgCam else t.saher} · $m ${t.m} · $camLim", w / 2, 132 * d, text)
        }
        if (alarm) postInvalidateDelayed(33)
    }
}
