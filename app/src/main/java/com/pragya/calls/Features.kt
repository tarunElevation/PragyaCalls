package com.pragya.calls

import androidx.compose.runtime.mutableStateOf

object AutoRedial {
    val on = mutableStateOf(false)
    var tries = 0
    const val MAX_TRIES = 3
    fun set(context: android.content.Context, enabled: Boolean) {
        on.value = enabled
        tries = 0
        context.getSharedPreferences("pragya_settings", 0).edit()
            .putBoolean("auto_redial", enabled).apply()
    }
    fun restore(context: android.content.Context) {
        on.value = context.getSharedPreferences("pragya_settings", 0)
            .getBoolean("auto_redial", false)
    }
}

fun callWarning(n: String): String? {
    var d = n.filter { it.isDigit() }
    if ((d.length == 12 || d.length == 14) && d.startsWith("91")) d = d.substring(2)
    NumberCountry.warning(n)?.let { return it }
    return when {
        d.startsWith("1600") -> "\u2139 Bank/service call - never share OTP, PIN or CVV"
        d.length == 10 && d.startsWith("140") -> "\u26A0 Telemarketing call (140 series)"
        isForeign(n) -> "\u26A0 Foreign number. Police, CBI or banks never call from foreign numbers. Be careful."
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

private val CC = linkedMapOf(
    "971" to "UAE", "966" to "Saudi Arabia", "974" to "Qatar", "968" to "Oman", "965" to "Kuwait",
    "973" to "Bahrain", "880" to "Bangladesh", "977" to "Nepal", "234" to "Nigeria", "254" to "Kenya",
    "255" to "Tanzania", "91" to "India", "92" to "Pakistan", "94" to "Sri Lanka", "44" to "UK",
    "61" to "Australia", "49" to "Germany", "33" to "France", "86" to "China", "81" to "Japan",
    "65" to "Singapore", "60" to "Malaysia", "66" to "Thailand", "62" to "Indonesia", "20" to "Egypt",
    "27" to "South Africa", "7" to "Russia", "1" to "USA/Canada"
)

private val STD = linkedMapOf(
    "141" to "Jaipur", "522" to "Lucknow", "172" to "Chandigarh", "120" to "Noida/Ghaziabad",
    "124" to "Gurugram", "161" to "Ludhiana", "183" to "Amritsar", "135" to "Dehradun",
    "562" to "Agra", "542" to "Varanasi", "712" to "Nagpur", "755" to "Bhopal", "731" to "Indore",
    "612" to "Patna", "674" to "Bhubaneswar", "471" to "Thiruvananthapuram", "484" to "Kochi",
    "11" to "Delhi", "22" to "Mumbai", "33" to "Kolkata", "44" to "Chennai", "40" to "Hyderabad",
    "80" to "Bengaluru", "20" to "Pune", "79" to "Ahmedabad"
)

fun areaOf(n: String): String? {
    val raw = n.trim()
    var d = raw.filter { it.isDigit() }
    if (d.length < 6) return null
    var intl = false
    if (raw.startsWith("+")) intl = true
    else if (raw.startsWith("00")) { intl = true; d = d.drop(2) }
    else if (d.length == 12 && d.startsWith("91")) intl = true
    if (intl) {
        val e = CC.entries.firstOrNull { d.startsWith(it.key) } ?: return null
        val rest = d.drop(e.key.length)
        if (e.key == "91") {
            if (rest.length == 10 && rest[0] in '6'..'9') return "India \u00B7 Mobile"
            val s = STD.entries.firstOrNull { rest.startsWith(it.key) }
            return if (s != null) s.value + ", India" else "India"
        }
        return e.value
    }
    if (d.length == 10 && d[0] in '6'..'9') return "India \u00B7 Mobile"
    if (d.startsWith("0")) {
        val rest = d.drop(1)
        val s = STD.entries.firstOrNull { rest.startsWith(it.key) }
        if (s != null) return s.value + ", India"
    }
    return null
}

fun isForeign(n: String): Boolean {
    val raw = n.trim()
    val d = raw.filter { it.isDigit() }
    if (!(raw.startsWith("+") || raw.startsWith("00"))) return false
    val digits = if (raw.startsWith("00")) d.drop(2) else d
    if (digits.isEmpty()) return false
    return !digits.startsWith("91")
}
