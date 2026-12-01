package com.pragya.calls

import android.telecom.Call
import android.telecom.CallScreeningService

class PragyaCallScreeningService : CallScreeningService() {

    private fun key(raw: String): String =
        raw.filter { it.isDigit() }.takeLast(10)

    override fun onScreenCall(details: Call.Details) {
        val number = details.handle?.schemeSpecificPart.orEmpty()
        val normalized = key(number)

        // Never reject calls when the number is unavailable or too short.
        if (normalized.length < 7) {
            respondToCall(details, CallResponse.Builder().build())
            return
        }

        val prefs = getSharedPreferences(
            "pragya_protection",
            MODE_PRIVATE
        )
        val blocked = prefs.getStringSet(
            "manual_block_list",
            emptySet()
        ) ?: emptySet()

        val spamPrefs = getSharedPreferences(
            "pragya_spam",
            MODE_PRIVATE
        )
        val spamNumbers = spamPrefs.getStringSet(
            "nums",
            emptySet()
        ) ?: emptySet()

        val isBlocked = blocked.any { key(it) == normalized }
        val isReportedSpam = spamNumbers.any { key(it) == normalized }

        if (isBlocked || isReportedSpam) {
            val response = CallResponse.Builder()
                .setDisallowCall(true)
                .setRejectCall(true)
                .setSkipCallLog(false)
                .setSkipNotification(false)
                .build()

            respondToCall(details, response)
        } else {
            respondToCall(details, CallResponse.Builder().build())
        }
    }
}
