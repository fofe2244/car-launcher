package com.carlauncher.core

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.speech.tts.TextToSpeech
import java.util.Locale
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/**
 * Sound alerts for speed cameras and over-speed. All tones are synthesised (no audio files, works offline).
 * Styles: 0 chime, 1 beeps, 2 soft bell, 3 sharp alarm, 4 spoken (TextToSpeech; falls back to chime if no voice).
 * Plays as navigation guidance so music ducks instead of stopping.
 */
class Alerts(private val ctx: Context) {
    enum class Kind { CAMERA, OVER }

    private val rate = 22050
    private val thread = HandlerThread("alerts").apply { start() }
    private val bg = Handler(thread.looper)
    private val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val attrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    private val cache = HashMap<String, ShortArray>()
    private var tts: TextToSpeech? = null
    @Volatile private var ttsReady = false
    @Volatile private var ttsArabic = false

    fun ensureTts() {
        if (tts != null) return
        tts = TextToSpeech(ctx.applicationContext) { st ->
            if (st == TextToSpeech.SUCCESS) {
                val t = tts ?: return@TextToSpeech
                t.setAudioAttributes(attrs)
                ttsArabic = t.isLanguageAvailable(Locale("ar")) >= TextToSpeech.LANG_AVAILABLE
                ttsReady = true
            }
        }
    }

    /** True when the spoken style can really speak in this language on this device. */
    fun canSpeak(arabic: Boolean) = ttsReady && (!arabic || ttsArabic)

    fun play(kind: Kind, style: Int, speech: String, arabic: Boolean) {
        if (style == 4) {
            ensureTts()
            if (canSpeak(arabic)) {
                val t = tts!!
                t.language = if (arabic) Locale("ar") else Locale.US
                t.speak(speech, TextToSpeech.QUEUE_FLUSH, null, "alert")
                return
            }
        }
        val st = if (style == 4) 0 else style
        bg.post { runCatching { playPcm(pcm(kind, st)) } }
    }

    // ---------------------------------------------------------------- synthesis
    private data class Note(val f1: Double, val f2: Double, val ms: Int, val gap: Int, val decay: Double)

    private fun pattern(kind: Kind, style: Int): List<Note> = when (style) {
        1 -> if (kind == Kind.CAMERA) List(3) { Note(1200.0, 0.0, 110, 90, 0.0) } else List(2) { Note(1600.0, 0.0, 160, 120, 0.0) }
        2 -> if (kind == Kind.CAMERA) listOf(Note(880.0, 1760.0, 700, 0, 5.0)) else listOf(Note(660.0, 1320.0, 450, 80, 7.0), Note(660.0, 1320.0, 450, 0, 7.0))
        3 -> if (kind == Kind.CAMERA) List(4) { i -> Note(if (i % 2 == 0) 950.0 else 1250.0, 0.0, 140, 20, 0.0) } else List(6) { i -> Note(if (i % 2 == 0) 1400.0 else 1900.0, 0.0, 110, 10, 0.0) }
        else -> if (kind == Kind.CAMERA) listOf(Note(784.0, 1568.0, 260, 40, 4.0), Note(1047.0, 2094.0, 420, 0, 3.5))
                else listOf(Note(1047.0, 2094.0, 220, 60, 4.0), Note(784.0, 1568.0, 220, 60, 4.0), Note(1047.0, 2094.0, 220, 0, 4.0))
    }

    private fun pcm(kind: Kind, style: Int): ShortArray = cache.getOrPut("$kind$style") {
        val notes = pattern(kind, style)
        val total = notes.sumOf { (it.ms + it.gap) * rate / 1000 }
        val out = ShortArray(total + rate / 20)
        var pos = 0
        for (n in notes) {
            val len = n.ms * rate / 1000
            for (i in 0 until len) {
                val t = i.toDouble() / rate
                val attack = min(1.0, i / (rate * 0.006))
                val release = min(1.0, (len - i) / (rate * 0.012))
                val env = attack * release * (if (n.decay > 0) exp(-n.decay * t) else 1.0)
                var s = sin(2 * PI * n.f1 * t)
                if (n.f2 > 0) s = s * 0.75 + sin(2 * PI * n.f2 * t) * 0.25
                out[pos + i] = (s * env * 0.8 * Short.MAX_VALUE).toInt().toShort()
            }
            pos += len + n.gap * rate / 1000
        }
        out
    }

    @Suppress("DEPRECATION")
    private fun playPcm(data: ShortArray) {
        val fmt = AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
        val track = AudioTrack(attrs, fmt, data.size * 2, AudioTrack.MODE_STATIC, AudioManager.AUDIO_SESSION_ID_GENERATE)
        track.write(data, 0, data.size)
        val focus: Any? = if (Build.VERSION.SDK_INT >= 26) {
            AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(attrs).build().also { am.requestAudioFocus(it) }
        } else { am.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK); null }
        track.play()
        Thread.sleep(data.size * 1000L / rate + 80)
        track.release()
        if (Build.VERSION.SDK_INT >= 26) am.abandonAudioFocusRequest(focus as AudioFocusRequest) else am.abandonAudioFocus(null)
    }

    fun release() { tts?.shutdown(); thread.quitSafely() }
}
