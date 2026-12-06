package com.pragya.calls

import com.google.i18n.phonenumbers.PhoneNumberUtil
import java.util.Locale

object NumberCountry {
    private fun parse(n: String): com.google.i18n.phonenumbers.Phonenumber.PhoneNumber? {
        val raw = n.trim()
        val s = if (raw.startsWith("00")) "+" + raw.drop(2) else raw
        if (!s.startsWith("+")) return null
        return try { PhoneNumberUtil.getInstance().parse(s, null) } catch (e: Exception) { null }
    }

    // देश का नाम (ऑफ़लाइन), भारत या बिना + वाले नंबर के लिए null
    fun countryName(n: String): String? {
        val num = parse(n) ?: return null
        val u = PhoneNumberUtil.getInstance()
        val region = u.getRegionCodeForNumber(num) ?: return null
        if (region == "IN") return null
        val name = Locale("", region).getDisplayCountry(Locale.ENGLISH)
        return if (name.isNullOrBlank()) null else name
    }

    // प्रीमियम रेट या शेयर्ड कॉस्ट वाला नंबर
    fun isPremium(n: String): Boolean {
        val num = parse(n) ?: return false
        val t = PhoneNumberUtil.getInstance().getNumberType(num)
        return t == PhoneNumberUtil.PhoneNumberType.PREMIUM_RATE ||
            t == PhoneNumberUtil.PhoneNumberType.SHARED_COST
    }

    fun warning(n: String): String? {
        if (isPremium(n)) return "\u26A0 Premium-rate number. Calling back may cost you money."
        val c = countryName(n) ?: return null
        return "\u26A0 International call from $c. Police, CBI or banks never call from foreign numbers. Be careful."
    }
}
