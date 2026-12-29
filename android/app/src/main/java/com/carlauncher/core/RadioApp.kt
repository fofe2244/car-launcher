package com.carlauncher.core

import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.ComponentInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.InputStream

/**
 * The head unit's own FM radio. The tuner sits behind the maker's app, which is often left out of the normal app list,
 * so look through every installed package for a screen we are allowed to open.
 */
object RadioApp {
    data class Found(val label: String, val component: String, val score: Int)

    private val NAME = Regex("radio|tuner|راديو|(^|[^a-z])fm([^a-z]|$)", RegexOption.IGNORE_CASE)
    // "radio" in these means the mobile network, not FM
    private val SKIP = Regex("^android$|telephony|\\.phone$|\\.settings|systemui|qcril|\\.ims|bluetooth|networkstack|cellbroadcast|\\.shell$|providers\\.", RegexOption.IGNORE_CASE)

    @Suppress("DEPRECATION")
    private fun packages(ctx: Context) = ctx.packageManager.getInstalledApplications(0).filter { it.packageName != ctx.packageName && it.enabled && !SKIP.containsMatchIn(it.packageName) }
    private fun label(pm: PackageManager, a: ApplicationInfo) = runCatching { a.loadLabel(pm).toString() }.getOrDefault(a.packageName)

    /** Best guess first. Slow (asks about every package): call off the main thread. */
    @Suppress("DEPRECATION")
    fun find(ctx: Context): List<Found> {
        val pm = ctx.packageManager; val out = ArrayList<Found>()
        for (a in packages(ctx)) {
            val lab = label(pm, a); val named = NAME.containsMatchIn(a.packageName) || NAME.containsMatchIn(lab)
            val acts = runCatching { pm.getPackageInfo(a.packageName, PackageManager.GET_ACTIVITIES).activities }.getOrNull() ?: continue
            val launch = pm.getLaunchIntentForPackage(a.packageName)?.component?.className
            for (x in acts) {
                if (!x.exported || !x.enabled || x.permission != null) continue
                val hit = NAME.containsMatchIn(x.name.substringAfterLast('.')) || NAME.containsMatchIn(runCatching { x.loadLabel(pm).toString() }.getOrDefault(""))
                if (!hit && !(named && (x.name == launch || launch == null))) continue
                out += Found(lab, ComponentName(a.packageName, x.name).flattenToString(), (if (named) 4 else 0) + (if (hit) 2 else 0) + if (x.name == launch) 3 else 0)
            }
        }
        return out.sortedByDescending { it.score }.distinctBy { it.component.substringBefore('/') }
    }

    fun open(ctx: Context, component: String): Boolean = runCatching {
        ctx.startActivity(Intent(Intent.ACTION_MAIN).setComponent(ComponentName.unflattenFromString(component)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
    }.getOrDefault(false)

    /**
     * Saves what is needed to build our own radio screen into Download/CarLauncher-Radio: a list of the radio-related apps with
     * their screens and services, and copies of those apps' APKs. Nothing personal, and nothing is sent anywhere.
     */
    @Suppress("DEPRECATION")
    fun export(ctx: Context): Int {
        val pm = ctx.packageManager; val sb = StringBuilder("${Build.MANUFACTURER} ${Build.MODEL} ${Build.DEVICE} · Android ${Build.VERSION.RELEASE} · ${Build.DISPLAY}\n"); var n = 0
        val flags = PackageManager.GET_ACTIVITIES or PackageManager.GET_SERVICES or PackageManager.GET_RECEIVERS or PackageManager.GET_PROVIDERS
        for (a in packages(ctx)) {
            val pi = runCatching { pm.getPackageInfo(a.packageName, flags) }.getOrNull()
            // One list type: arrays of the four different classes in one list made R8 emit code Android refuses to load.
            val parts = ArrayList<Pair<String, ComponentInfo>>()
            pi?.activities?.forEach { parts += "activity" to it }; pi?.services?.forEach { parts += "service" to it }
            pi?.receivers?.forEach { parts += "receiver" to it }; pi?.providers?.forEach { parts += "provider" to it }
            val hit = NAME.containsMatchIn(a.packageName) || NAME.containsMatchIn(label(pm, a)) || parts.any { NAME.containsMatchIn(it.second.name.substringAfterLast('.')) }
            val system = a.flags and ApplicationInfo.FLAG_SYSTEM != 0
            if (system) sb.append("${if (hit) "* " else "  "}${a.packageName} · ${label(pm, a)}\n")   // the user's own apps are not listed
            if (!hit || !system) continue
            parts.forEach { (k, c) -> sb.append("      $k ${c.name}${if (c.exported) " exported" else ""}\n") }
            File(a.publicSourceDir).takeIf { it.length() < 150_000_000 }?.let { f -> runCatching { f.inputStream().use { save(ctx, a.packageName + ".apk", it) }; n++ } }
        }
        save(ctx, "radio-report.txt", sb.toString().byteInputStream())
        return n
    }

    private const val DIR = "CarLauncher-Radio"
    private fun save(ctx: Context, name: String, data: InputStream) {
        if (Build.VERSION.SDK_INT >= 29) {
            val r = ctx.contentResolver; val col = MediaStore.Downloads.EXTERNAL_CONTENT_URI
            r.delete(col, "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.RELATIVE_PATH}=?", arrayOf(name, "Download/$DIR/"))
            val u = r.insert(col, ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name); put(MediaStore.MediaColumns.MIME_TYPE, if (name.endsWith("apk")) "application/vnd.android.package-archive" else "text/plain"); put(MediaStore.MediaColumns.RELATIVE_PATH, "Download/$DIR/")
            })!!
            r.openOutputStream(u)!!.use { data.copyTo(it, 1 shl 16) }
        } else File(ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), DIR).apply { mkdirs() }.resolve(name).outputStream().use { data.copyTo(it, 1 shl 16) }
    }
}
