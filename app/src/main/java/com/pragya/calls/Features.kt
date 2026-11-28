package com.pragya.calls

import androidx.compose.runtime.mutableStateOf

object AutoRedial {
    val on = mutableStateOf(false)
    var tries = 0
}

fun callWarning(n: String): String? {
    var d = n.filter { it.isDigit() }
    if ((d.length == 12 || d.length == 14) && d.startsWith("91")) d = d.substring(2)
    return when {
        d.startsWith("1600") -> "\u2139 Bank/service call - OTP, PIN, CVV कभी न बताएँ"
        d.length == 10 && d.startsWith("140") -> "\u26A0 Telemarketing call (140 series)"
        else -> null
    }
}

fun startRecorder(f: java.io.File): android.media.MediaRecorder? {
    val sources = intArrayOf(
        android.media.MediaRecorder.AudioSource.VOICE_COMMUNICATION,
        android.media.MediaRecorder.AudioSource.MIC,
        android.media.MediaRecorder.AudioSource.VOICE_RECOGNITION
    )
    for (src in sources) {
        val r = android.media.MediaRecorder()
        try {
            r.setAudioSource(src)
            r.setOutputFormat(android.media.MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(android.media.MediaRecorder.AudioEncoder.AAC)
            r.setAudioSamplingRate(44100)
            r.setAudioEncodingBitRate(128000)
            r.setOutputFile(f.absolutePath)
            r.prepare()
            r.start()
            return r
        } catch (e: Exception) {
            try { r.release() } catch (x: Exception) { }
        }
    }
    return null
}
