package com.pragya.calls

object LinkRules {
    private val shorteners = setOf(
        "bit.ly", "tinyurl.com", "t.co", "goo.gl", "cutt.ly", "rb.gy",
        "is.gd", "shorturl.at", "ow.ly", "tiny.cc", "rebrand.ly"
    )
    private val badTlds = listOf(
        ".xyz", ".top", ".click", ".icu", ".buzz", ".live", ".cfd",
        ".sbs", ".rest", ".gq", ".tk", ".ml", ".cf"
    )
    private val brands = listOf(
        "sbi", "hdfc", "icici", "axis", "paytm", "phonepe", "gpay", "upi",
        "irctc", "amazon", "flipkart", "aadhaar", "uidai", "incometax", "epfo", "npci"
    )
    private val phrases = listOf("digital arrest", "click here", "pan card")
    private val words = setOf(
        "otp", "kyc", "cbi", "arrest", "blocked", "suspended", "expired",
        "urgent", "immediately", "lottery", "prize", "winner", "refund",
        "reward", "cvv", "pin", "password", "anydesk", "teamviewer", "apk", "gift"
    )
    private val ipRe = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")
    private val domRe = Regex("^[a-z0-9-]+(\\.[a-z0-9-]+)+(/.*)?$")

    private fun isLink(t: String): Boolean =
        t.contains("://") || t.startsWith("www.") || domRe.matches(t)

    private fun hostOf(t: String): String {
        var h = t.substringAfter("://")
        h = h.substringBefore("/").substringBefore("?").substringBefore("#")
        h = h.substringAfterLast("@")
        return h.substringBefore(":")
    }

    fun check(text: String): List<String> {
        val low = text.lowercase()
        val out = LinkedHashSet<String>()
        val tokens = low.split(Regex("\\s+"))
            .map { it.trim(',', ';', ')', '(', '"', '<', '>').trimEnd('.') }
            .filter { it.isNotEmpty() }
        for (t in tokens) {
            if (!isLink(t)) continue
            val host = hostOf(t)
            if (host.isEmpty()) continue
            val core = host.removePrefix("www.")
            if (ipRe.matches(host)) out.add("Link uses an IP address, not a name")
            if (shorteners.contains(core)) out.add("Short link hides the real address")
            if (t.startsWith("http://")) out.add("Link has no https")
            if (badTlds.any { core.endsWith(it) }) {
                out.add("Unusual link ending (." + core.substringAfterLast('.') + ")")
            }
            if (core.contains("xn--")) out.add("Look-alike characters in address")
            if (t.substringBefore("/").contains("@")) out.add("Link has @ before the address")
            if (core.count { it == '.' } >= 3 || core.count { it == '-' } >= 3) {
                out.add("Address has too many dots or hyphens")
            }
            if (brands.any { core.contains(it) } && core.contains("-")) {
                out.add("Bank/service name inside the address. Open the official app yourself")
            }
            if (t.substringBefore("?").endsWith(".apk")) out.add("Link downloads an APK file")
        }
        val ws = Regex("[a-z0-9]+").findAll(low).map { it.value }.toSet()
        val hit = words.filter { ws.contains(it) } + phrases.filter { low.contains(it) }
        if (hit.isNotEmpty()) {
            out.add("Pressure or money words: " + hit.take(5).joinToString(", "))
        }
        return out.toList()
    }
}
