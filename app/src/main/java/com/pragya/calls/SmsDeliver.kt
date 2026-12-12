package com.pragya.calls

import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.provider.Telephony
import androidx.core.app.NotificationCompat

object SmsNotify {
    fun show(ctx: Context, sender: String, body: String, normalToo: Boolean) {
        try {
            val cat = classify(sender, body)
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val launch = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName) ?: Intent()
            val pi = PendingIntent.getActivity(ctx, 0, launch, PendingIntent.FLAG_IMMUTABLE)
            val code = if (cat == "OTP") Regex("\\b\\d{4,8}\\b").find(body)?.value else null
            if (code != null && MsgPrefs.otpPopup(ctx)) {
                if (Build.VERSION.SDK_INT >= 26) {
                    nm.createNotificationChannel(NotificationChannel("pm_otp", "OTP", NotificationManager.IMPORTANCE_HIGH))
                }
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
                return
            }
            if (!normalToo) return
            if (Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(NotificationChannel("pm_msg", "Messages", NotificationManager.IMPORTANCE_HIGH))
            }
            val n = NotificationCompat.Builder(ctx, "pm_msg")
                .setSmallIcon(android.R.drawable.ic_dialog_email)
                .setContentTitle(catIcon(cat) + " " + sender)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build()
            nm.notify((sender + body).hashCode(), n)
        } catch (_: Exception) {}
    }
}

class SmsDeliverReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_DELIVER_ACTION) return
        val msgs = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        if (msgs.isEmpty()) return
        val sender = msgs[0].originatingAddress ?: "Unknown"
        val body = msgs.joinToString("") { it.messageBody ?: "" }
        MyPhoto.onSms(ctx, body)
        try {
            val v = ContentValues()
            v.put("address", sender)
            v.put("body", body)
            v.put("date", System.currentTimeMillis())
            v.put("read", 0)
            v.put("type", 1)
            ctx.contentResolver.insert(Telephony.Sms.Inbox.CONTENT_URI, v)
        } catch (_: Exception) {}
        SmsNotify.show(ctx, sender, body, true)
    }
}

class MmsReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) { MmsIn.onPush(ctx, intent) }
}

class RespondViaMessageService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            val to = intent?.data?.schemeSpecificPart?.substringBefore('?') ?: ""
            val text = intent?.getStringExtra(Intent.EXTRA_TEXT) ?: ""
            if (to.isNotBlank() && text.isNotBlank()) SmsStore.send(this, to, text)
        } catch (_: Exception) {}
        stopSelf(startId)
        return START_NOT_STICKY
    }
}

class SmsComposeActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val to = intent?.data?.schemeSpecificPart?.substringBefore('?') ?: ""
        startActivity(
            Intent(this, MainActivity::class.java).putExtra("sms_to", to)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        )
        finish()
    }
}
