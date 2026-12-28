package com.pragya.calls

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CallLog
import android.telephony.SubscriptionManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat

data class Contact(val name: String, val number: String, val id: Long = 0L)
data class LogEntry(val name: String, val number: String, val type: Int, val date: Long, val duration: Long, val sim: Int = 0)

object Util {
    private fun has(ctx: Context, p: String) =
        ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED

    data class CallerContact(val name: String, val contactId: Long, val emails: List<String>)

    private fun normalizedPhone(ctx: Context, value: String): String? =
        PhotoKey.key(value, PhotoKey.region(ctx))

    fun lookupCallerContact(ctx: Context, number: String): CallerContact? {
        if (number.isBlank() || !has(ctx, Manifest.permission.READ_CONTACTS)) return null
        val wanted = normalizedPhone(ctx, number) ?: return null
        return try {
            var match: Pair<String, Long>? = null
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number)
            )
            ctx.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME, ContactsContract.PhoneLookup._ID, ContactsContract.PhoneLookup.NUMBER),
                null, null, null
            )?.use { c ->
                while (c.moveToNext()) {
                    val candidate = normalizedPhone(ctx, c.getString(2) ?: "")
                    if (candidate == wanted) {
                        match = (c.getString(0) ?: "") to c.getLong(1)
                        if (!match!!.first.isBlank()) break
                    }
                }
            }
            // PhoneLookup can miss matches when the incoming number and saved number use
            // different country-code or trunk-prefix formats. Compare normalized E.164 values.
            if (match == null || match!!.first.isBlank()) {
                ctx.contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    arrayOf(
                        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                        ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                        ContactsContract.CommonDataKinds.Phone.NUMBER
                    ), null, null, null
                )?.use { c ->
                    while (c.moveToNext()) {
                        if (normalizedPhone(ctx, c.getString(2) ?: "") == wanted) {
                            match = (c.getString(0) ?: "") to c.getLong(1)
                            if (!match!!.first.isBlank()) break
                        }
                    }
                }
            }
            val found = match ?: return null
            val emails = loadEmails(ctx, found.second)
            CallerContact(found.first.ifBlank { number }, found.second, emails)
        } catch (_: Exception) { null }
    }

    fun lookupEmailsForNumber(ctx: Context, number: String): List<String> =
        lookupCallerContact(ctx, number)?.emails ?: emptyList()

    fun lookupName(ctx: Context, number: String): String? =
        lookupCallerContact(ctx, number)?.name

    fun loadContacts(ctx: Context): List<Contact> {
        if (!has(ctx, Manifest.permission.READ_CONTACTS)) return emptyList()
        val out = ArrayList<Contact>()
        try {
            ctx.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.CONTACT_ID
                ),
                null, null,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " COLLATE NOCASE ASC"
            )?.use { c ->
                while (c.moveToNext()) {
                    out.add(Contact(c.getString(0) ?: "", c.getString(1) ?: "", c.getLong(2)))
                }
            }
        } catch (e: Exception) {
        }
        return out.distinctBy { it.name + it.number.filter { ch -> ch.isDigit() } }
    }

    fun loadEmails(ctx: Context, contactId: Long): List<String> {
        if (contactId == 0L || !has(ctx, Manifest.permission.READ_CONTACTS)) return emptyList()
        val out = ArrayList<String>()
        try {
            ctx.contentResolver.query(
                ContactsContract.CommonDataKinds.Email.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Email.ADDRESS),
                ContactsContract.CommonDataKinds.Email.CONTACT_ID + " = ?",
                arrayOf(contactId.toString()),
                null
            )?.use { c ->
                while (c.moveToNext()) {
                    c.getString(0)?.let { out.add(it) }
                }
            }
        } catch (e: Exception) {
        }
        return out.distinct()
    }

    private fun t9Digit(ch: Char): Char? = when (ch.lowercaseChar()) {
        'a', 'b', 'c' -> '2'
        'd', 'e', 'f' -> '3'
        'g', 'h', 'i' -> '4'
        'j', 'k', 'l' -> '5'
        'm', 'n', 'o' -> '6'
        'p', 'q', 'r', 's' -> '7'
        't', 'u', 'v' -> '8'
        'w', 'x', 'y', 'z' -> '9'
        in '0'..'9' -> ch
        else -> null
    }

    // true if the typed digits spell the start of any word of the name (7-2-6 -> "Ram")
    fun t9Match(name: String, digits: String): Boolean {
        if (digits.isEmpty()) return false
        val codes = name.split(' ', '.', '-', '_')
            .filter { it.isNotEmpty() }
            .map { w -> w.mapNotNull { t9Digit(it) }.joinToString("") }
        if (codes.any { it.startsWith(digits) }) return true
        return codes.joinToString("").startsWith(digits)
    }

    fun matchContactName(number: String, contacts: List<Contact>): String? {
        val digits = number.filter { it.isDigit() }
        if (digits.isEmpty()) return null
        return contacts.firstOrNull { c ->
            val cDigits = c.number.filter { it.isDigit() }
            cDigits.isNotEmpty() && (cDigits.endsWith(digits) || digits.endsWith(cDigits))
        }?.name
    }

    private fun activeSubs(ctx: Context): List<android.telephony.SubscriptionInfo> = try {
        if (!has(ctx, Manifest.permission.READ_PHONE_STATE)) emptyList()
        else {
            val sm = ctx.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as SubscriptionManager
            sm.activeSubscriptionInfoList ?: emptyList()
        }
    } catch (e: Exception) { emptyList() }

    private fun slotOf(subs: List<android.telephony.SubscriptionInfo>, accountId: String?): Int {
        if (accountId.isNullOrBlank()) return 0
        val m = subs.firstOrNull { it.subscriptionId.toString() == accountId || it.iccId == accountId }
        return if (m != null) m.simSlotIndex + 1 else 0
    }

    fun loadLog(ctx: Context): List<LogEntry> {
        if (!has(ctx, Manifest.permission.READ_CALL_LOG)) return emptyList()
        val out = ArrayList<LogEntry>()
        val subs = activeSubs(ctx)
        try {
            ctx.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(
                    CallLog.Calls.NUMBER, CallLog.Calls.CACHED_NAME, CallLog.Calls.TYPE,
                    CallLog.Calls.DATE, CallLog.Calls.DURATION, CallLog.Calls.PHONE_ACCOUNT_ID
                ),
                null, null, CallLog.Calls.DATE + " DESC"
            )?.use { c ->
                var n = 0
                while (c.moveToNext() && n < 200) {
                    val rawNumber = c.getString(0) ?: ""
                    val cachedName = c.getString(1) ?: ""
                    out.add(
                        LogEntry(
                            name = cachedName,
                            number = rawNumber,
                            type = c.getInt(2),
                            date = c.getLong(3),
                            duration = c.getLong(4),
                            sim = slotOf(subs, c.getString(5))
                        )
                    )
                    n++
                }
            }
        } catch (e: Exception) {
        }
        return out
    }
}
