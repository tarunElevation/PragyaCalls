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
