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
import android.speech.tts.UtteranceProgressListener
import com.carlauncher.R
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Sound alerts, offline. The sounds are our own, rendered by tools/make_sounds.py.
 * Styles: 0 silk, 1 sport, 2 brass, 3 royal, 4 silk followed by a spoken sentence (sound only if the device has no voice).
 * Plays as navigation guidance so music ducks instead of stopping.
 */
class Alerts(private val ctx: Context) {
    enum class Kind { CAMERA, OVER, NOTICE }

    private val thread = HandlerThread("alerts").apply { start() }
    private val bg = Handler(thread.looper)
    private val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val attrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    private val cache = HashMap<Int, ByteArray>()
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

    fun play(kind: Kind, style: Int, speech: String, arabic: Boolean) { bg.post { runCatching { run(kind, style, speech, arabic) } } }

    /** Settings → Test: the camera sound, then the slow-down sound. */
    fun test(style: Int, speech: String, arabic: Boolean) { bg.removeCallbacksAndMessages(null); play(Kind.CAMERA, style, speech, arabic); if (style != 4) play(Kind.OVER, style, "", arabic) }

    /** On the alert thread. Music dips first, then the sound (and the sentence, in the spoken style), then music returns. */
    private fun run(kind: Kind, style: Int, speech: String, arabic: Boolean) {
        val voice = style == 4 && speech.isNotEmpty(); if (voice) ensureTts()
        focused {
            Thread.sleep(60)
            val say = voice && canSpeak(arabic)
            sound(kind, if (style == 4) 0 else style, if (say) 650 else 0)
            if (say) speak(speech, arabic)
        }
    }

    private fun speak(text: String, arabic: Boolean) {
        val t = tts ?: return; val done = CountDownLatch(1)
        t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) { done.countDown() }
            @Deprecated("Deprecated in Java") override fun onError(id: String?) { done.countDown() }
        })
        t.language = if (arabic) Locale("ar") else Locale.US; t.setSpeechRate(.96f)
        if (t.speak(text, TextToSpeech.QUEUE_FLUSH, null, "alert") == TextToSpeech.SUCCESS) done.await(9, TimeUnit.SECONDS)
    }

    private fun data(kind: Kind, style: Int): ByteArray = cache.getOrPut(kind.ordinal * 10 + style) {
        val id = FILES[style.coerceIn(0, 3)][kind.ordinal]
        ctx.resources.openRawResource(id).use { it.readBytes() }.let { it.copyOfRange(44, it.size) }       // plain 44-byte WAV header, see tools/make_sounds.py
    }

    /** Plays to the end, or for [cut] ms when the voice should start over the tail. */
    @Suppress("DEPRECATION")
    private fun sound(kind: Kind, style: Int, cut: Int) {
        val d = data(kind, style); val full = d.size * 1000L / (RATE * 4)
        val fmt = AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build()
        val track = AudioTrack(attrs, fmt, d.size, AudioTrack.MODE_STATIC, AudioManager.AUDIO_SESSION_ID_GENERATE)
        track.write(d, 0, d.size); track.play()
        if (cut > 0) { Thread.sleep(cut.toLong()); bg.postDelayed({ track.release() }, full) } else { Thread.sleep(full + 60); track.release() }
    }

    @Suppress("DEPRECATION")
    private inline fun focused(block: () -> Unit) {
        val focus: Any? = if (Build.VERSION.SDK_INT >= 26) {
            AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(attrs).build().also { am.requestAudioFocus(it) }
        } else { am.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK); null }
        try { block() } finally { if (Build.VERSION.SDK_INT >= 26) am.abandonAudioFocusRequest(focus as AudioFocusRequest) else am.abandonAudioFocus(null) }
    }

    fun release() { tts?.shutdown(); thread.quitSafely() }

    private companion object {
        const val RATE = 44100
        /** By style, then by [Kind]. */
        val FILES = arrayOf(
            intArrayOf(R.raw.silk_camera, R.raw.silk_over, R.raw.silk_notice), intArrayOf(R.raw.sport_camera, R.raw.sport_over, R.raw.sport_notice),
            intArrayOf(R.raw.brass_camera, R.raw.brass_over, R.raw.brass_notice), intArrayOf(R.raw.royal_camera, R.raw.royal_over, R.raw.royal_notice))
    }
}
