package com.carlauncher.core

import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Self-update from the Cloudflare update site (version.json + car.apk, deployed by tools/publish_update.sh).
 * check() compares versionCode; install() downloads and hands the APK to PackageInstaller
 * (Android shows one "Update?" confirmation, then the launcher restarts on the new version).
 */
object Updater {
    /** Update server (static Cloudflare Worker, see cloudflare/). Forks: point this at your own deployment. */
    val SERVERS = listOf("https://car-launcher-updates.nasaq-server.workers.dev")
    const val DEFAULT_SERVER = ""   // kept for callers; "" means "use SERVERS"
    @Volatile private var activeServer = SERVERS[0]

    enum class St { IDLE, CHECKING, LATEST, AVAILABLE, DOWNLOADING, INSTALLING, NEED_PERMISSION, OFFLINE, FAILED }

    var state by mutableStateOf(St.IDLE); private set
    var newName by mutableStateOf(""); private set
    var progress by mutableStateOf(0f); private set
    var error by mutableStateOf(""); private set

    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private const val ACTION = "com.carlauncher.INSTALL_RESULT"
    private var receiverOn = false

    fun installedCode(ctx: Context): Long {
        val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        @Suppress("DEPRECATION") return if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else pi.versionCode.toLong()
    }

    fun installedName(ctx: Context): String = ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "?"

    private fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply { connectTimeout = 6000; readTimeout = 20000; useCaches = false }

    /** quiet = background check at start: only changes state when an update exists. */
    fun check(ctx: Context, server: String, quiet: Boolean = false) {
        if (state == St.CHECKING || state == St.DOWNLOADING || state == St.INSTALLING) return
        if (!quiet) state = St.CHECKING
        io.launch {
            runCatching {
                var j: JSONObject? = null; var last: Throwable? = null
                for (srv in (if (server.isNotEmpty()) listOf(server) else SERVERS)) {
                    val r = runCatching { JSONObject(open("$srv/version.json").inputStream.bufferedReader().use { it.readText() }) }
                    if (r.isSuccess) { j = r.getOrNull(); activeServer = srv; break } else last = r.exceptionOrNull()
                }
                if (j == null) throw last ?: IllegalStateException("no server")
                val code = j.getLong("versionCode")
                newName = j.optString("versionName", code.toString())
                state = if (code > installedCode(ctx)) St.AVAILABLE else if (quiet && state == St.IDLE) St.IDLE else St.LATEST
            }.onFailure { if (!quiet) { error = it.message ?: ""; state = St.OFFLINE } }
        }
    }

    fun install(act: Activity, server: String) {
        if (Build.VERSION.SDK_INT >= 26 && !act.packageManager.canRequestPackageInstalls()) {
            state = St.NEED_PERMISSION
            runCatching { act.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${act.packageName}"))) }
            return
        }
        state = St.DOWNLOADING; progress = 0f
        io.launch {
            runCatching {
                // Download to cache, then hand the file to the system installer (ACTION_VIEW): the most widely supported
                // path on head units. The PackageInstaller-session confirm dialog closed itself on the test emulator.
                val dir = java.io.File(act.cacheDir, "updates").apply { mkdirs() }
                val file = java.io.File(dir, "car.apk")
                val c = open("${server.ifEmpty { activeServer }}/car.apk")
                val total = c.contentLengthLong   // -1 when the server streams it (Cloudflare): no percentage then
                file.outputStream().use { out ->
                    c.inputStream.use { inp ->
                        val buf = ByteArray(64 * 1024); var done = 0L
                        while (true) {
                            val n = inp.read(buf); if (n < 0) break
                            out.write(buf, 0, n); done += n; progress = if (total > 0) done.toFloat() / total else 0f
                        }
                    }
                }
                if (file.length() < 1_000_000) error("download too small")
                if (file.length() != c.contentLengthLong && c.contentLengthLong > 0) error("incomplete download")
                val uri = androidx.core.content.FileProvider.getUriForFile(act, "${act.packageName}.files", file)
                withContext(Dispatchers.Main) {
                    state = St.INSTALLING
                    @Suppress("DEPRECATION")
                    act.startActivity(Intent(Intent.ACTION_INSTALL_PACKAGE).setData(uri)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                        .putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true))
                    state = St.AVAILABLE   // if the user cancels, the button is still there
                }
            }.onFailure { withContext(Dispatchers.Main) { error = it.message ?: ""; state = St.FAILED } }
        }
    }

    private fun registerReceiver(app: Context) {
        if (receiverOn) return
        receiverOn = true
        val r = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                when (i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
                    PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                        @Suppress("DEPRECATION") val confirm = i.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                        confirm?.let { runCatching { c.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
                    }
                    PackageInstaller.STATUS_SUCCESS -> state = St.LATEST
                    else -> { error = i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: ""; state = St.FAILED }
                }
            }
        }
        if (Build.VERSION.SDK_INT >= 33) app.registerReceiver(r, IntentFilter(ACTION), Context.RECEIVER_NOT_EXPORTED)
        else app.registerReceiver(r, IntentFilter(ACTION))
    }
}
