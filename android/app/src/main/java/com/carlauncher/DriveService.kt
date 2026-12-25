package com.carlauncher

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import com.carlauncher.core.Alerts
import com.carlauncher.core.CarState
import com.carlauncher.core.Core
import com.carlauncher.ui.Str
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Keeps the car engine alive in the background: GPS, trip/odometer, Saher + over-speed sound alerts,
 * and a floating warning drawn over other apps (CarPlay/ZLink, maps…) when the launcher isn't on screen.
 */
class DriveService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var wm: WindowManager? = null
    private var overlay: OverlayView? = null
    private var lp: WindowManager.LayoutParams? = null
    // alert state
    private var camAlerted = false; private var camUrgent = false; private var wasOver = false; private var lastOverAt = 0L; private var lastAlertAt = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Core.init(this)
        startInForeground()
        Core.engine.start()
        scope.launch { Core.engine.state.collect { s -> watchAlerts(s); updateOverlay(s) } }
        scope.launch { while (true) { checkMaintenance(); kotlinx.coroutines.delay(30 * 60_000L) } }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startInForeground()   // again from the visible launcher: that lifts Android's background-location limit on a boot start
        if (intent?.action == ACTION_REFRESH) updateOverlay(Core.engine.state.value)
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel(); removeOverlay(); Core.engine.stop()
        super.onDestroy()
    }

    private fun startInForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel(CH, "Car Launcher", NotificationManager.IMPORTANCE_MIN).apply { setShowBadge(false) })
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE)
        val t = Str(Core.prefs.arabic)
        @Suppress("DEPRECATION")
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CH) else Notification.Builder(this)
        val n = b.setSmallIcon(android.R.drawable.ic_menu_mylocation).setContentTitle("Car Launcher").setContentText(t.bgRunning)
            .setContentIntent(open).setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION) else startForeground(1, n)
    }

    // ---------------------------------------------------------------- floating warning
    private fun canOverlay() = Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this)

    private fun updateOverlay(s: CarState) {
        val pr = Core.prefs
        val limit = s.roadLimit ?: pr.fallbackLimit
        val over = s.speed > limit + pr.margin + 0.5f
        val cam = if (pr.cameraAlerts) s.camera else null
        val want = pr.overlayOn && !Core.uiVisible && canOverlay() && (pr.overlayAlways || over || cam != null)
        if (!want) { removeOverlay(); return }
        val v = overlay ?: addOverlay() ?: return
        v.update(Str(pr.arabic), s.speed.toInt(), limit, over, cam?.meters, cam?.limit ?: limit, cam?.average == true, cam != null && s.speed > (cam.limit ?: limit) + 0.5f)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun addOverlay(): OverlayView? = runCatching {
        val w = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        @Suppress("DEPRECATION")
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE
        val p = WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.START
            x = Core.prefs.overlayX; y = Core.prefs.overlayY
        }
        val v = OverlayView(this)
        // drag to move (position is remembered); a tap opens the launcher
        var downX = 0f; var downY = 0f; var startX = 0; var startY = 0; var moved = false
        v.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { downX = e.rawX; downY = e.rawY; startX = p.x; startY = p.y; moved = false }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX; val dy = e.rawY - downY
                    if (abs(dx) + abs(dy) > 12) moved = true
                    if (moved) { p.x = startX + dx.toInt(); p.y = startY + dy.toInt(); runCatching { w.updateViewLayout(v, p) } }
                }
                MotionEvent.ACTION_UP -> if (moved) Core.prefs.setOverlayPos(p.x, p.y)
                    else startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            true
        }
        w.addView(v, p)
        wm = w; lp = p; overlay = v
        v
    }.getOrNull()

    private fun removeOverlay() {
        overlay?.let { v -> runCatching { wm?.removeView(v) } }
        overlay = null
    }

    // ---------------------------------------------------------------- maintenance reminder
    /** At most once every 20 h: a notification listing what is due (oil, filters…). Off when the user turns maintenance alerts off. */
    private fun checkMaintenance() {
        val pr = Core.prefs
        if (!pr.maintAlerts) return
        val due = com.carlauncher.core.Maint.dueNames(pr, Core.engine.state.value.odoKm, pr.arabic)
        if (com.carlauncher.core.Clock.wrong) return
        val now = com.carlauncher.core.Clock.now()
        if (due.isEmpty() || now - pr.lastMaintNotify < 20 * 3_600_000L) return
        pr.lastMaintNotify = now
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel(CH_MAINT, Str(pr.arabic).maint, NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(this, 1, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE)
        @Suppress("DEPRECATION")
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CH_MAINT) else Notification.Builder(this)
        val n = b.setSmallIcon(android.R.drawable.ic_dialog_alert).setContentTitle("🔧 " + Str(pr.arabic).maintDueT)
            .setContentText(due.joinToString(" · ")).setStyle(Notification.BigTextStyle().bigText(due.joinToString("\n")))
            .setContentIntent(open).setAutoCancel(true).build()
        runCatching { nm.notify(2, n) }
        Core.alerts.play(Alerts.Kind.CAMERA, if (pr.soundStyle == 4) 0 else pr.soundStyle, "", pr.arabic)
    }

    // ---------------------------------------------------------------- sound alerts
    /** Camera: once when it comes into range, again (urgent) inside 250 m if still too fast. Over-speed: on crossing, then every 20 s. */
    private fun watchAlerts(s: CarState) {
        val pr = Core.prefs; val alerts = Core.alerts
        val t = Str(pr.arabic); val now = android.os.SystemClock.elapsedRealtime()
        val limit = s.roadLimit ?: pr.fallbackLimit
        val cam = s.camera
        if (cam == null || !pr.cameraAlerts) { camAlerted = false; camUrgent = false }
        else if (pr.camSound) {
            val camLim = cam.limit ?: limit
            if (!camAlerted) {
                camAlerted = true; lastAlertAt = now
                val m = ((cam.meters + 25) / 50) * 50
                alerts.play(Alerts.Kind.CAMERA, pr.soundStyle, if (cam.average) t.sayAvg else t.sayCamera(m, camLim), pr.arabic)
            } else if (!camUrgent && cam.meters < 250 && s.speed > camLim + 0.5f) {
                camUrgent = true; lastAlertAt = now
                alerts.play(Alerts.Kind.OVER, pr.soundStyle, t.slowDown, pr.arabic)
            }
        }
        val over = s.speed > limit + pr.margin + 0.5f
        if (over && pr.overSound && (!wasOver || now - lastOverAt > 20_000) && now - lastAlertAt > 3_000) {
            lastOverAt = now; lastAlertAt = now
            alerts.play(Alerts.Kind.OVER, pr.soundStyle, t.sayOver(limit), pr.arabic)
        }
        wasOver = over
    }

    companion object {
        private const val CH = "drive"
        private const val CH_MAINT = "maint"
        const val ACTION_REFRESH = "com.carlauncher.REFRESH_OVERLAY"
        fun hasLocation(ctx: Context) = Build.VERSION.SDK_INT < 23 || ctx.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
        fun hasBackgroundLocation(ctx: Context) = Build.VERSION.SDK_INT < 29 || ctx.checkSelfPermission(android.Manifest.permission.ACCESS_BACKGROUND_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
        /** Boot start. Without "allow all the time" Android gives a background-started service no GPS (and Android 14+ refuses it). */
        fun startInBackground(ctx: Context) {
            if (hasLocation(ctx) && (Build.VERSION.SDK_INT < 34 || hasBackgroundLocation(ctx))) start(ctx)
        }
        fun start(ctx: Context, refresh: Boolean = false) {
            val i = Intent(ctx, DriveService::class.java).apply { if (refresh) action = ACTION_REFRESH }
            runCatching { if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i) }
        }
    }
}
