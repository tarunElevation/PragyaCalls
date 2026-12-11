package com.pragya.calls

import android.content.Context

object MsgPrefs {
    private fun sp(c: Context) = c.getSharedPreferences("pm_msgs", Context.MODE_PRIVATE)
    fun otpKeepMin(c: Context) = sp(c).getInt("otp_keep_min", 1440)
    fun setOtpKeepMin(c: Context, v: Int) = sp(c).edit().putInt("otp_keep_min", v).apply()
    fun otpPopup(c: Context) = sp(c).getBoolean("otp_popup", true)
    fun setOtpPopup(c: Context, v: Boolean) = sp(c).edit().putBoolean("otp_popup", v).apply()
    fun otpPopupMin(c: Context) = sp(c).getInt("otp_popup_min", 2)
    fun setOtpPopupMin(c: Context, v: Int) = sp(c).edit().putInt("otp_popup_min", v).apply()
    fun otpExpired(c: Context, date: Long): Boolean {
        val k = otpKeepMin(c)
        return k > 0 && System.currentTimeMillis() - date > k * 60_000L
    }
}
