package com.carlauncher

import android.Manifest
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import android.view.View as AView
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.carlauncher.core.CarEngine
import com.carlauncher.core.Prefs
import com.carlauncher.diag.DiagActivity
import com.carlauncher.ui.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private lateinit var prefs: Prefs
    private lateinit var engine: CarEngine
    private lateinit var ctl: Ctl
    private var apps by mutableStateOf<List<AppEntry>>(emptyList())
    private var controller: MediaController? = null
    private val alerts get() = com.carlauncher.core.Core.alerts

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.carlauncher.core.Core.init(this)
        prefs = com.carlauncher.core.Core.prefs
        engine = com.carlauncher.core.Core.engine
        ctl = Ctl(prefs,
            openMaps = { openMaps() }, openCarplay = { openCarplay() }, openPhone = { openPhone() },
            resetTrip = { engine.resetTrip() }, arm0100 = { engine.arm0100() }, reset0100 = { engine.reset0100() }, media = { media(it) }, launchPkg = { launch(it) }, system = { system(it) })
        com.carlauncher.core.Updater.check(applicationContext, com.carlauncher.core.Updater.DEFAULT_SERVER, quiet = true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        immersive()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { ctl.sheet = Sheet.NONE }   // a launcher never exits on Back
        })
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), 1)

        setContent {
            val raw by engine.state.collectAsState()
            // The engine updates 10×/s; these glide between updates so needles move at the display's 60 FPS.
            // When parked the state stops changing, the animations settle, and nothing is redrawn.
            val glide = androidx.compose.animation.core.tween<Float>(60, easing = androidx.compose.animation.core.LinearEasing)
            Live.speedS = androidx.compose.animation.core.animateFloatAsState(raw.speed, glide, label = "speed")
            val hdgTarget = remember { floatArrayOf(raw.heading) }   // plain holder: unwraps 359°→1° so the needle takes the short way
            val unwrapped = remember(raw.heading) {
                val cur = hdgTarget[0]; var d = raw.heading - ((cur % 360) + 360) % 360
                if (d > 180) d -= 360; if (d < -180) d += 360
                (cur + d).also { hdgTarget[0] = it }
            }
            Live.headingS = androidx.compose.animation.core.animateFloatAsState(unwrapped, glide, label = "hdg")
            Live.gLongS = androidx.compose.animation.core.animateFloatAsState(raw.gLong, glide, label = "gl")
            Live.gLatS = androidx.compose.animation.core.animateFloatAsState(raw.gLat, glide, label = "gt")
            val s = raw   // texts use the 10 Hz values; gauges read Live.* in their draw code
            // Auto day/night: light background from sunrise to maghrib, the chosen (dark) background otherwise.
            val isDay = raw.day?.let { d -> val c = java.util.Calendar.getInstance().apply { timeInMillis = raw.now }; val m = c.get(java.util.Calendar.HOUR_OF_DAY) * 60 + c.get(java.util.Calendar.MINUTE); m >= d.sunrise && m < d.maghrib }
                ?: (com.carlauncher.core.Clock.cal().get(java.util.Calendar.HOUR_OF_DAY) in 6..17)
            val bgNow = if (!prefs.autoTheme || prefs.layout == com.carlauncher.ui.VICE) prefs.background else if (prefs.layout == GLASS) (if (isDay) GLASS_DAY else GLASS_NIGHT) else if (isDay) 4 else {
                val chosen = if (prefs.background >= 0) prefs.background else LAYOUTS[prefs.layout.coerceIn(0, LAYOUTS.lastIndex)].bg
                if (chosen == 4) 0 else chosen
            }
            val pal = palette(prefs.layout, prefs.accent, bgNow)
            val str = remember(prefs.arabic) { Str(prefs.arabic) }
            LaunchedEffect(Unit) {
                apps = loadApps()
                while (true) {
                    ctl.day = engine.state.value.day
                    com.carlauncher.core.Brightness.apply(this@MainActivity, ctl.updateBrightness())
                    refreshMedia()
                    delay(1000)
                }
            }
            LaunchedEffect(com.carlauncher.core.Updater.state) {
                if (com.carlauncher.core.Updater.state == com.carlauncher.core.Updater.St.AVAILABLE)
                    say(str.updState("AVAILABLE", com.carlauncher.core.Updater.newName, 0) + " · " + str.settings)
            }
            LaunchedEffect(ctl.sheet) { if (ctl.sheet == Sheet.APPS || ctl.sheet == Sheet.PICK_CARPLAY || ctl.sheet == Sheet.PICK_MAPS) apps = loadApps() }
            // Everything is laid out on a 1280-dp-wide canvas, then scaled to the real screen.
            BoxWithConstraints(Modifier.fillMaxSize().backdrop(pal)) {
                val d = LocalDensity.current
                val scale = constraints.maxWidth / 1280f
                CompositionLocalProvider(
                    LocalDensity provides Density(scale, prefs.fontScale), LocalPal provides pal, LocalStr provides str,
                    LocalLayoutDirection provides if (prefs.arabic) LayoutDirection.Rtl else LayoutDirection.Ltr,
                ) {
                    val v = View(s, prefs, str)
                    Box(Modifier.fillMaxSize()) {
                        // the living road and sky behind every theme, in its own colour; Ultra draws its own, Vice has its city
                        if (prefs.liveRoad && prefs.layout != com.carlauncher.ui.GLASS && prefs.layout != com.carlauncher.ui.VICE) {
                            com.carlauncher.ui.LiveRoad(v, ctl, Modifier.fillMaxSize(), car = false)
                            Box(Modifier.fillMaxSize().background(if (pal.light) androidx.compose.ui.graphics.Color.White.copy(alpha = .35f) else androidx.compose.ui.graphics.Color.Black.copy(alpha = .30f)))
                        }
                        Dashboard(prefs.layout, v, ctl)
                        SheetHost(ctl, apps, v)
                        Banners(v, ctl, Modifier.align(Alignment.TopCenter).padding(top = 6.dp))
                    }
                }
            }
        }
    }

    /** Long press on the floating card (over CarPlay) lands here: mark the spot straight away. */
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); if (intent.getBooleanExtra("mark", false)) ctl.openMark() }

    // The engine lives in DriveService so speed, trip and Saher alerts keep going (with the floating warning) while CarPlay etc. is open.
    override fun onStart() { super.onStart(); com.carlauncher.core.Core.uiVisible = true; startDrive(); DriveService.start(this, refresh = true) }
    override fun onStop() { super.onStop(); com.carlauncher.core.Core.uiVisible = false; DriveService.start(this, refresh = true) }
    override fun onResume() { super.onResume(); immersive(); ctl.notifAllowed = notifAllowed(); ctl.overlayAllowed = Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this)
        ctl.bgAllowed = DriveService.hasBackgroundLocation(this); ctl.battAllowed = battAllowed()
        // Ask once by itself: without it the odometer misses every drive where CarPlay opens before the launcher.
        if (!ctl.bgAllowed && !prefs.bgAsked && DriveService.hasLocation(this)) { prefs.bgAsked = true; askAutoRecord() }
    }
    private fun battAllowed() = Build.VERSION.SDK_INT < 23 || (getSystemService(Context.POWER_SERVICE) as android.os.PowerManager).isIgnoringBatteryOptimizations(packageName)
    /** Step 1: location "all the time". Step 2: keep the head unit from stopping the recorder to save power. */
    @SuppressLint("BatteryLife")
    private fun askAutoRecord() {
        if (!DriveService.hasBackgroundLocation(this)) {
            android.widget.Toast.makeText(this, Str(prefs.arabic).autoRecHint, android.widget.Toast.LENGTH_LONG).show()
            requestPermissions(arrayOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION), 2)
        } else if (!battAllowed()) startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
    }
    private fun startDrive() {
        val hasLoc = Build.VERSION.SDK_INT < 23 || checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (hasLoc) DriveService.start(this) else engine.start()   // without location a foreground location service is not allowed
    }
    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); if (hasFocus) immersive() }

    override fun onRequestPermissionsResult(rc: Int, perms: Array<String>, res: IntArray) {
        super.onRequestPermissionsResult(rc, perms, res)
        engine.onPermissionGranted(); startDrive()
    }

    @Suppress("DEPRECATION")
    private fun immersive() {
        window.decorView.systemUiVisibility = (AView.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or AView.SYSTEM_UI_FLAG_FULLSCREEN or AView.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            or AView.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or AView.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or AView.SYSTEM_UI_FLAG_LAYOUT_STABLE)
    }

    // ---------------------------------------------------------------- apps
    private val iconCache = HashMap<String, androidx.compose.ui.graphics.ImageBitmap?>()

    private suspend fun loadApps(): List<AppEntry> = withContext(Dispatchers.IO) {
        val pm = packageManager
        val list = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        list.filter { it.activityInfo.packageName != packageName }.map { ri ->
            val pkg = ri.activityInfo.packageName
            val icon = iconCache.getOrPut(pkg) {
                runCatching {
                    // rendered at the exact pixel size it is shown at (76 of 1280 units), so it is never rescaled
                    val dr = ri.loadIcon(pm); val sz = Math.round(maxOf(resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels) * 76 / 1280f).coerceAtLeast(48)
                    val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
                    dr.setBounds(0, 0, sz, sz); dr.draw(Canvas(bmp)); bmp.asImageBitmap()
                }.getOrNull()
            }
            AppEntry(ri.loadLabel(pm).toString(), pkg, icon)
        }.distinctBy { it.pkg }.sortedBy { it.label.lowercase() }
    }

    private fun launch(pkg: String): Boolean {
        val i = packageManager.getLaunchIntentForPackage(pkg) ?: return false
        return runCatching { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }.getOrDefault(false)
    }

    private fun openMaps() {
        val mine = prefs.mapsPkg
        if (mine != null && launch(mine)) return
        if (launch("com.google.android.apps.maps")) return
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { ctl.sheet = Sheet.PICK_MAPS }
    }

    private val carplayGuesses = listOf("com.zjinnova.zlink", "com.zjinnova.zlink.car", "net.easyconn", "com.autokit.carplay", "com.carlinkit.android",
        "com.suding.speedplay", "com.ts.carplay", "com.syu.carlink", "cn.manstep.phonemirrorBox", "com.link.carplay")

    private fun openCarplay() {
        prefs.carplayPkg?.let { if (launch(it)) return }
        for (g in carplayGuesses) if (launch(g)) { prefs.setCarplayPackage(g); return }
        ctl.sheet = Sheet.PICK_CARPLAY
    }

    // ---------------------------------------------------------------- radio
    private fun openRadio(pick: Boolean) {
        val mine = prefs.radioCmp
        if (!pick && mine != null && startRadio(mine)) return
        lifecycleScope.launch {
            val found = withContext(Dispatchers.IO) { runCatching { com.carlauncher.core.RadioApp.find(this@MainActivity) }.onFailure { android.util.Log.e("CarRadio", "find", it) }.getOrDefault(emptyList()).also { l -> android.util.Log.i("CarRadio", l.toString()) } }
            if (!pick) for (f in found) if (startRadio(f.component)) { prefs.radioCmp = f.component; return@launch }
            apps = loadApps()
            ctl.radios = found.map { AppEntry(it.label, it.component, null) }
            if (found.isEmpty()) say(Str(prefs.arabic).radioNone)
            ctl.sheet = Sheet.PICK_RADIO
        }
    }
    private fun startRadio(c: String) = if ('/' in c) com.carlauncher.core.RadioApp.open(this, c) else launch(c)
    private fun exportRadio() {
        val t = Str(prefs.arabic)
        say(t.radioSaving)
        lifecycleScope.launch {
            val n = withContext(Dispatchers.IO) { runCatching { com.carlauncher.core.RadioApp.export(applicationContext) }.getOrNull() }
            say(if (n == null) t.saveFailed else t.radioSaved(n))
        }
    }

    private fun openPhone() {
        runCatching { startActivity(Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    /** A short message in the launcher's own capsule; Android's plain toast only when another app is in front. */
    private fun say(text: String) {
        val core = com.carlauncher.core.Core
        if (!core.uiVisible) { android.widget.Toast.makeText(this, text, android.widget.Toast.LENGTH_LONG).show(); return }
        val n = com.carlauncher.core.Notice(text, "", info = true); core.notice = n
        window.decorView.postDelayed({ if (core.notice === n) core.notice = null }, 4000)
    }

    private fun system(what: String) {
        if (what.startsWith("toast:")) { say(what.drop(6)); return }
        if (what == "radio" || what == "radiopick") { openRadio(what == "radiopick"); return }
        if (what == "radioexport") { exportRadio(); return }
        if (what.startsWith("radio:")) { what.drop(6).let { prefs.radioCmp = it; startRadio(it) }; return }
        if (what.startsWith("geo:")) {
            runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("$what?q=${what.drop(4)}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                .onFailure { say(Str(prefs.arabic).noMapApp) }
            return
        }
        runCatching {
            when (what) {
                // Stop being the default home app, then ask Android for the home screen: it shows the launcher chooser,
                // where the user picks the head unit's original launcher ("Always"). Falls back to the Home settings page.
                "stock" -> {
                    packageManager.clearPackagePreferredActivities(packageName)
                    runCatching { startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        .onFailure { startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
                "home" -> startActivity(Intent(if (Build.VERSION.SDK_INT >= 21) Settings.ACTION_HOME_SETTINGS else Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                "write" -> com.carlauncher.core.Brightness.requestWrite(this)
                "notif" -> startActivity(Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                "diag" -> startActivity(Intent(this, DiagActivity::class.java))
                "overlay" -> if (Build.VERSION.SDK_INT >= 23) startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                "autorec" -> askAutoRecord()
                "check" -> com.carlauncher.core.Updater.check(this, com.carlauncher.core.Updater.DEFAULT_SERVER)
                "update" -> com.carlauncher.core.Updater.install(this, com.carlauncher.core.Updater.DEFAULT_SERVER)
                "sound" -> {
                    val t = Str(prefs.arabic)
                    if (prefs.soundStyle == 4 && !alerts.canSpeak(prefs.arabic)) { alerts.ensureTts(); say(t.noVoice) }
                    alerts.test(prefs.soundStyle, t.sayCamera(400, 120), prefs.arabic)
                }
            }
        }
    }

    // ---------------------------------------------------------------- media
    private fun notifAllowed(): Boolean {
        val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners") ?: return false
        return flat.contains(packageName)
    }

    private fun refreshMedia() {
        if (!ctl.notifAllowed) return
        val c = runCatching {
            val msm = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            msm.getActiveSessions(ComponentName(this, MediaListener::class.java)).let { l -> l.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: l.firstOrNull() }
        }.getOrNull()
        controller = c
        val md = c?.metadata
        val playing = c?.playbackState?.state == PlaybackState.STATE_PLAYING
        // Radio: the frequency comes from the radio app's media session, or else its notification. Another app playing wins.
        val rp = MediaListener.radioPkg()
        val fm = if (rp == null) null else if (c?.packageName == rp) com.carlauncher.core.Stations.parse(listOf(MediaMetadata.METADATA_KEY_TITLE, MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_ALBUM,
            MediaMetadata.METADATA_KEY_DISPLAY_TITLE, MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE).mapNotNull { md?.getString(it) }.joinToString(" ")) ?: MediaListener.radioText?.let { com.carlauncher.core.Stations.parse(it) }
            else if (!playing) MediaListener.radioText?.let { com.carlauncher.core.Stations.parse(it) } else null
        if (fm != null) {
            val s = engine.state.value; val tuned = com.carlauncher.core.Tuned(fm, com.carlauncher.core.Stations.at(fm, s.lat, s.lon))
            val name = tuned.station?.name(prefs.arabic) ?: tuned.label
            if (ctl.nowPlaying.radio != tuned) {   // a new station: show it at once, over the radio app too
                if (prefs.layout != GLASS || ctl.sheet != Sheet.NONE || !com.carlauncher.core.Core.uiVisible) {
                val n = com.carlauncher.core.Notice(name, if (tuned.station != null) tuned.label else Str(prefs.arabic).radio, tuned)
                com.carlauncher.core.Core.notice = n
                window.decorView.postDelayed({ if (com.carlauncher.core.Core.notice === n) com.carlauncher.core.Core.notice = null; DriveService.start(this, refresh = true) }, 6000)
                DriveService.start(this, refresh = true) }
            }
            ctl.nowPlaying = NowPlaying(name, if (tuned.station != null) tuned.label else Str(prefs.arabic).radio, true, 0f, tuned)
            return
        }
        ctl.nowPlaying = NowPlaying(md?.getString(MediaMetadata.METADATA_KEY_TITLE), md?.getString(MediaMetadata.METADATA_KEY_ARTIST), playing, 0f)
    }

    private fun media(cmd: String) {
        val c = controller
        if (c != null) {
            val tc = c.transportControls
            when (cmd) { "play" -> if (c.playbackState?.state == PlaybackState.STATE_PLAYING) tc.pause() else tc.play(); "next" -> tc.skipToNext(); "prev" -> tc.skipToPrevious() }
        } else {
            val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val code = when (cmd) { "next" -> KeyEvent.KEYCODE_MEDIA_NEXT; "prev" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS; else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE }
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code)); am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        }
        window.decorView.postDelayed({ refreshMedia() }, 400)
    }
}
