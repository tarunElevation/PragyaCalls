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
    CARRIER_HINTS[p4]?.let { return it }
    return try {
        val u = com.google.i18n.phonenumbers.PhoneNumberUtil.getInstance()
        val num = u.parse("+91" + d, "IN")
        val c = com.google.i18n.phonenumbers.PhoneNumberToCarrierMapper.getInstance().getNameForNumber(num, java.util.Locale.ENGLISH)
        if (c.isNullOrBlank()) null else c
    } catch (e: Exception) { null }
}

fun lookupNumber(ctx: Context, n: String): NumberInfo {
    val name = try { Util.lookupName(ctx, n) } catch (e: Exception) { null } ?: myProfileName(ctx, n)
    return NumberInfo(
        name = name,
        place = areaOf(n),
        carrier = carrierGuess(n),
        warning = callWarning(n) ?: (if (name == null) "ℹ Unknown number. There is no such thing as \"digital arrest\". Never share OTP or PIN." else null),
        spam = isSpam(ctx, n)
    )
}


fun myProfileName(ctx: Context, n: String): String? {
    val want = n.filter { it.isDigit() }.takeLast(10)
    if (want.length < 10) return null
    return try {
        val uri = android.net.Uri.withAppendedPath(android.provider.ContactsContract.Profile.CONTENT_URI, "data")
        val cur = ctx.contentResolver.query(
            uri,
            arrayOf(android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER, android.provider.ContactsContract.Data.DISPLAY_NAME),
            android.provider.ContactsContract.Data.MIMETYPE + "=?",
            arrayOf(android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE), null
        )
        var res: String? = null
        cur?.use { while (it.moveToNext()) {
            val num = (it.getString(0) ?: "").filter { c -> c.isDigit() }.takeLast(10)
            if (num == want) { res = it.getString(1); break }
        } }
        res
    } catch (e: Exception) { null }
}
