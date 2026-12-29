package com.pragya.calls

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import android.telecom.Call
import java.util.Locale

/**
 * Announces only the saved caller name. A call is announced once, when it enters
 * RINGING; the engine is released as soon as the call is answered or ends.
 */
object CallAnnouncer {
    private var tts: TextToSpeech? = null
    private var announcedCall: Call? = null
    private var generation: Int = 0

    @Synchronized
    fun start(ctx: Context, call: Call) {
        val app = ctx.applicationContext
        if (!app.getSharedPreferences("pragya_settings", 0)
                .getBoolean("announce_calls", false)) return
        if (call.state != Call.STATE_RINGING || announcedCall === call) return

        val number = call.details.handle?.schemeSpecificPart.orEmpty()
        if (number.isBlank()) return

        // Use the device's saved contact name only. Never speak a number,
        // caller category, prefix, or explanatory sentence.
        val name = try { Util.lookupName(app, number) } catch (_: Exception) { null }
            ?: try { myProfileName(app, number) } catch (_: Exception) { null }
        val spokenName = name?.trim()?.takeIf { it.isNotEmpty() } ?: return

        stopLocked()
        announcedCall = call
        val request = generation
        val engine = TextToSpeech(app) { status ->
            synchronized(this) {
                if (request != generation || announcedCall !== call ||
                    call.state != Call.STATE_RINGING ||
                    !app.getSharedPreferences("pragya_settings", 0)
                        .getBoolean("announce_calls", false)) {
                    try { engineSafeStopAndShutdown(this@CallAnnouncer.tts, null) } catch (_: Exception) { }
                    return@synchronized
                }
                if (status != TextToSpeech.SUCCESS) {
                    stopLocked()
                    return@synchronized
                }
                val voiceLocale = if (Lang.hi.value) Locale("hi", "IN") else Locale.getDefault()
                val languageResult = try { engine.setLanguage(voiceLocale) } catch (_: Exception) { TextToSpeech.LANG_NOT_SUPPORTED }
                if (languageResult == TextToSpeech.LANG_MISSING_DATA ||
                    languageResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                    try { engine.setLanguage(Locale.getDefault()) } catch (_: Exception) { }
                }
                try {
                    engine.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    engine.speak(spokenName, TextToSpeech.QUEUE_FLUSH, null, "pragya_caller_name")
                } catch (_: Exception) {
                    stopLocked()
                }
            }
        }
        tts = engine
    }

    @Synchronized
    fun stop() = stopLocked()

    private fun stopLocked() {
        generation++
        val old = tts
        tts = null
        announcedCall = null
        try { old?.stop(); old?.shutdown() } catch (_: Exception) { }
    }

    // Kept separate to safely ignore a late TTS initialization callback.
    private fun engineSafeStopAndShutdown(engine: TextToSpeech?, unused: Nothing?) {
        try { engine?.stop(); engine?.shutdown() } catch (_: Exception) { }
    }
}
