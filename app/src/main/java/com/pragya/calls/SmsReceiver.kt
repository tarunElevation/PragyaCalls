package com.pragya.calls

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Telephony
import androidx.core.app.NotificationCompat

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != "android.provider.Telephony.SMS_RECEIVED") return
        val msgs = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        if (msgs.isEmpty()) return
        val sender = msgs[0].originatingAddress ?: "Unknown"
        val body = msgs.joinToString("") { it.messageBody ?: "" }
        if (classify(sender, body) != "OTP") return
        if (!MsgPrefs.otpPopup(ctx)) return
        val code = Regex("\\b\\d{4,8}\\b").find(body)?.value ?: return
        try {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(NotificationChannel("pm_otp", "OTP", NotificationManager.IMPORTANCE_HIGH))
            }
            val launch = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName) ?: Intent()
            val pi = PendingIntent.getActivity(ctx, 0, launch, PendingIntent.FLAG_IMMUTABLE)
            val n = NotificationCompat.Builder(ctx, "pm_otp")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("🔐 OTP: $code")
                .setContentText("$sender · $body")
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setContentIntent(pi)
                .setAutoCancel(true)
                .setTimeoutAfter(MsgPrefs.otpPopupMin(ctx) * 60_000L)
                .build()
            nm.notify(code.hashCode(), n)
        } catch (_: Exception) {}
    }
}
