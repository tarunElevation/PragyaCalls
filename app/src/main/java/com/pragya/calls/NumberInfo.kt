package com.pragya.calls

import android.content.Context

data class NumberInfo(
    val name: String?,
    val place: String?,
    val carrier: String?,
    val warning: String?,
    val spam: Boolean
)

private val CARRIER_HINTS = mapOf<String, String>()

fun carrierGuess(n: String): String? {
    var d = n.filter { it.isDigit() }
    if (d.length == 12 && d.startsWith("91")) d = d.substring(2)
    if (d.length != 10) return null
    val p4 = d.substring(0, 4)
    return CARRIER_HINTS[p4]
}

fun lookupNumber(ctx: Context, n: String): NumberInfo {
    val name = try { Util.lookupName(ctx, n) } catch (e: Exception) { null }
    return NumberInfo(
        name = name,
        place = areaOf(n),
        carrier = carrierGuess(n),
        warning = callWarning(n) ?: (if (name == null) "ℹ अनजान नंबर। डिजिटल अरेस्ट जैसी कोई चीज़ नहीं होती। KYC, लोन या इनाम के लिए OTP, लिंक या ऐप इंस्टॉल करने को कहे तो कॉल काट दें।" else null),
        spam = isSpam(ctx, n)
    )
}
