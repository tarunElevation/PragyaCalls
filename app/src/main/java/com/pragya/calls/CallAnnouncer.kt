package com.pragya.calls

import android.content.Context
import android.speech.tts.TextToSpeech
import android.telecom.Call
import java.util.Locale

object CallAnnouncer {
    private var tts: TextToSpeech? = null

    fun start(ctx: Context, call: Call) {
        try {
            val app = ctx.applicationContext
            val on = app.getSharedPreferences("pragya_settings", 0).getBoolean("announce_calls", false)
            if (!on) return
            if (call.state != Call.STATE_RINGING) return
            val number = call.details.handle?.schemeSpecificPart.orEmpty()
            if (number.isEmpty()) return
            val info = lookupNumber(app, number)
            if (info.spam) return
            val name = info.name
            if (name.isNullOrBlank()) return
            val text = if (Lang.hi.value) name + " का कॉल आ रहा है" else "Call from " + name
            stop()
            tts = TextToSpeech(app) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.language = if (Lang.hi.value) Locale("hi", "IN") else Locale("en", "IN")
                    tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "pragya_announce")
                }
            }
        } catch (e: Exception) { }
    }

    fun stop() {
        try { tts?.stop(); tts?.shutdown() } catch (e: Exception) { }
        tts = null
    }
}
