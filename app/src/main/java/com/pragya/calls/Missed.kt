package com.pragya.calls

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.telecom.Call
import android.telecom.DisconnectCause

fun showMissedNotif(ctx: Context, call: Call) {
    val d = call.details ?: return
    if (d.disconnectCause?.code != DisconnectCause.MISSED) return
    val number = d.handle?.schemeSpecificPart ?: ""
    val name = try { Util.lookupName(ctx, number) } catch (e: Exception) { null } ?: number.ifEmpty { "Unknown" }
    val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    if (Build.VERSION.SDK_INT >= 26) {
        nm.createNotificationChannel(NotificationChannel("missed", "Missed calls", NotificationManager.IMPORTANCE_HIGH))
    }
    val pi = PendingIntent.getActivity(
        ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
    val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(ctx, "missed") else Notification.Builder(ctx)
    b.setSmallIcon(android.R.drawable.sym_call_missed)
        .setContentTitle("Missed call")
        .setContentText(name)
        .setContentIntent(pi)
        .setAutoCancel(true)
    nm.notify(number.hashCode(), b.build())
}
