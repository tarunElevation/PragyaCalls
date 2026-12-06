package com.pragya.calls

import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.CallScreeningService

class PragyaCallScreeningService : CallScreeningService() {

    private fun key(raw: String): String =
        raw.filter { it.isDigit() }.takeLast(10)

    // If permission is missing or lookup fails, treat as known (never block by mistake).
    private fun inContacts(number: String): Boolean {
        if (checkSelfPermission(android.Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return true
        return try {
            val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
            contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup._ID), null, null, null)
                ?.use { it.count > 0 } ?: true
        } catch (e: Exception) {
            true
        }
    }

    private fun allow(details: Call.Details) {
        respondToCall(details, CallResponse.Builder().build())
    }

    private fun reject(details: Call.Details) {
        respondToCall(
            details,
            CallResponse.Builder()
                .setDisallowCall(true)
                .setRejectCall(true)
                .setSkipCallLog(false)
                .setSkipNotification(false)
                .build()
        )
    }

    override fun onScreenCall(details: Call.Details) {
        val number = details.handle?.schemeSpecificPart.orEmpty()
        val normalized = key(number)

        // Never reject calls when the number is unavailable or too short.
        if (normalized.length < 7) {
            allow(details)
            return
        }

        val prefs = getSharedPreferences("pragya_protection", MODE_PRIVATE)
        prefs.edit().putInt("screened_count", prefs.getInt("screened_count", 0) + 1).putLong("last_screen_time", System.currentTimeMillis()).apply()
        val blocked = prefs.getStringSet("manual_block_list", emptySet()) ?: emptySet()
        val whitelist = prefs.getStringSet("whitelist_numbers", emptySet()) ?: emptySet()
        val spamNumbers = (getSharedPreferences("pragya_spam", MODE_PRIVATE)
            .getStringSet("nums", emptySet()) ?: emptySet())

        // 1. Whitelist always wins
        if (whitelist.any { key(it) == normalized }) {
            allow(details)
            return
        }

        // 2. Manual block list and reported spam
        val useList = prefs.getBoolean("use_block_list", true)
        val useSpam = prefs.getBoolean("use_spam", true)
        if ((useList && blocked.any { key(it) == normalized }) || (useSpam && spamNumbers.any { key(it) == normalized })) {
            reject(details)
            return
        }

        // 3. Level 1: block numbers not in contacts
        if (prefs.getInt("block_level", 0) == 1 && !inContacts(number)) {
            reject(details)
            return
        }

        // 4. Foreign number: silence the ring (Android 10+)
        val isForeign = number.startsWith("+") && !number.startsWith("+91")
        if (isForeign && prefs.getBoolean("silence_foreign", false) && Build.VERSION.SDK_INT >= 29) {
            respondToCall(details, CallResponse.Builder().setSilenceCall(true).build())
            return
        }

        allow(details)
    }
}
