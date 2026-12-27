package com.pragya.calls

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != "android.provider.Telephony.SMS_RECEIVED") return
        if (SmsStore.isDefault(ctx)) return
        val msgs = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        if (msgs.isEmpty()) return
        val sender = msgs[0].originatingAddress ?: "Unknown"
        val body = msgs.joinToString("") { it.messageBody ?: "" }
        MyPhoto.onSms(ctx, body)
        SmsNotify.show(ctx, sender, body, false)
    }
}
