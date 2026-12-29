package com.pragya.calls

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import java.util.concurrent.Executors
import java.util.concurrent.ConcurrentHashMap
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService

class PragyaInCallService : InCallService() {

    private val profileExecutor = Executors.newSingleThreadExecutor()
    private val requestedProfiles = ConcurrentHashMap.newKeySet<String>()
    private val profileCache = ConcurrentHashMap<String, Pair<String?, Bitmap?>>()

    companion object {
        var instance: PragyaInCallService? = null
        const val CH = "pragya_ongoing"
        const val NID = 4242
        const val ACT_HANG = "com.pragya.calls.HANGUP"
    }

    private val hangReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) {
            try { CallState.call.value?.disconnect() } catch (e: Exception) { }
        }
    }

    private val callback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            if (state == Call.STATE_RINGING) CallAnnouncer.start(this@PragyaInCallService, call)
            else CallAnnouncer.stop()
            try { LocationShare.onState(this@PragyaInCallService, call, state) } catch (e: Exception) { }
            if (state == Call.STATE_ACTIVE && pendingOpen) {
                pendingOpen = false
                try { startActivity(Intent(this@PragyaInCallService, CallActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)) } catch (e: Exception) { }
            }
            if (CallState.call.value === call) CallState.state.value = state
            if (state == Call.STATE_ACTIVE && !CallState.recording.value &&
                getSharedPreferences("pragya_settings", 0).getBoolean("auto_record", false)) {
                toggleRecord(this@PragyaInCallService)
            }
            updateNotif()
        }
    }

    private fun updateNotif() {
        try {
            val nm = getSystemService(NotificationManager::class.java)
            val c = CallState.call.value
            if (c == null || c.state == Call.STATE_DISCONNECTED) { nm.cancel(NID); return }
            if (c.state == Call.STATE_RINGING) { ringNotif(c); return }
            nm.createNotificationChannel(NotificationChannel(CH, "Ongoing call", NotificationManager.IMPORTANCE_LOW))
            val fl = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            val open = PendingIntent.getActivity(
                this, 0,
                Intent(this, CallActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                fl
            )
            val hang = PendingIntent.getBroadcast(this, 1, Intent(ACT_HANG).setPackage(packageName), fl)
            val num = c.details.handle?.schemeSpecificPart ?: ""
            val b = Notification.Builder(this, CH)
                .setSmallIcon(android.R.drawable.sym_action_call)
                .setContentTitle(if (num.isEmpty()) "Ongoing call" else num)
                .setOngoing(true)
                .setCategory(Notification.CATEGORY_CALL)
                .setContentIntent(open)
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Hang up", hang)
            val t = c.details.connectTimeMillis
            if (t > 0) b.setUsesChronometer(true).setWhen(t).setShowWhen(true)
            else b.setContentText("Calling...")
            if (Build.VERSION.SDK_INT >= 30) startForeground(NID, b.build(), android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE) else startForeground(NID, b.build())
        } catch (e: Exception) { }
    }

    @Volatile private var pendingOpen = false

    private val ansReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) {
            val call = CallState.call.value ?: return
            if (i?.action == "com.pragya.calls.ACT_ANSWER") { pendingOpen = true; call.answer(0) } else call.reject(false, null)
        }
    }

    fun quietRing() {
        val c = CallState.call.value ?: return
        if (c.state != Call.STATE_RINGING) return
        try { stopForeground(true) } catch (e: Exception) { }
        ringNotif(c)
    }

    private fun ringNotif(c: Call) {
        val number = c.details.handle?.schemeSpecificPart.orEmpty()
        val key = MyPhoto.num10(number)
        if (key.length == 10 && requestedProfiles.add(key)) {
            profileExecutor.execute {
                val profile = try { MyPhoto.loadCallerProfile(applicationContext, number) } catch (_: Exception) { null }
                val sharedPhoto = if (profile?.photoShared == true) {
                    try { loadPragyaPhoto(applicationContext, number) } catch (_: Exception) { null }
                } else null
                profileCache[key] = Pair(profile?.name, sharedPhoto)
                Handler(Looper.getMainLooper()).post {
                    val active = CallState.call.value
                    if (active === c && c.state == Call.STATE_RINGING) ringNotif(c)
                }
            }
        }
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("pragya_incoming", "Incoming calls", NotificationManager.IMPORTANCE_HIGH))
        nm.createNotificationChannel(NotificationChannel("pragya_quiet", "Call screen open", NotificationManager.IMPORTANCE_LOW))
        val fl = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val full = PendingIntent.getActivity(this, 10, Intent(this, CallActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP), fl)
        val ans = PendingIntent.getBroadcast(this, 11, Intent("com.pragya.calls.ACT_ANSWER").setPackage(packageName), fl)
        val dec = PendingIntent.getBroadcast(this, 12, Intent("com.pragya.calls.ACT_DECLINE").setPackage(packageName), fl)
        val num = c.details.handle?.schemeSpecificPart ?: ""
        val nm2 = try { Util.lookupName(this, num) } catch (e: Exception) { null }
        val shared = profileCache[MyPhoto.num10(num)]
        val name = nm2?.takeIf { it.isNotBlank() } ?: shared?.first?.takeIf { it.isNotBlank() }
            ?: (if (num.isEmpty()) "Unknown" else num)
        val sharedPhoto = shared?.second
        val b = Notification.Builder(this, if (CallActivity.visible) "pragya_quiet" else "pragya_incoming")
            .setSmallIcon(android.R.drawable.sym_action_call)
            .setCategory(Notification.CATEGORY_CALL)
            .setOngoing(true)
            .setFullScreenIntent(full, true)
            .setContentIntent(full)
        if (Build.VERSION.SDK_INT >= 31) {
            val personBuilder = android.app.Person.Builder().setName(name).setImportant(true)
            if (sharedPhoto != null) personBuilder.setIcon(Icon.createWithBitmap(sharedPhoto))
            val person = personBuilder.build()
            if (sharedPhoto != null) b.setLargeIcon(sharedPhoto)
            b.setStyle(Notification.CallStyle.forIncomingCall(person, dec, ans))
        } else {
            b.setContentTitle(name).setContentText("Incoming call")
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Decline", dec)
                .addAction(android.R.drawable.sym_action_call, "Accept", ans)
            if (sharedPhoto != null) b.setLargeIcon(sharedPhoto)
        }
        try { if (Build.VERSION.SDK_INT >= 30) startForeground(NID, b.build(), android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE) else startForeground(NID, b.build()) } catch (e: Exception) { nm.notify(NID, b.build()) }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        val f = IntentFilter(ACT_HANG)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(hangReceiver, f, Context.RECEIVER_NOT_EXPORTED)
        else registerReceiver(hangReceiver, f)
        val f2 = IntentFilter().apply { addAction("com.pragya.calls.ACT_ANSWER"); addAction("com.pragya.calls.ACT_DECLINE") }
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(ansReceiver, f2, Context.RECEIVER_NOT_EXPORTED) else registerReceiver(ansReceiver, f2)
    }

    override fun onDestroy() {
        instance = null
        try { unregisterReceiver(hangReceiver) } catch (e: Exception) { }
        try { unregisterReceiver(ansReceiver) } catch (e: Exception) { }
        try { getSystemService(NotificationManager::class.java).cancel(NID) } catch (e: Exception) { }
        profileExecutor.shutdownNow()
        requestedProfiles.clear()
        profileCache.clear()
        super.onDestroy()
    }

    override fun onCallAudioStateChanged(audioState: CallAudioState?) {
        if (audioState == null) return
        CallState.muted.value = audioState.isMuted
        CallState.speaker.value = audioState.route == CallAudioState.ROUTE_SPEAKER
    }

    override fun onCallAdded(call: Call) {
        LocationShare.onAdded(this, call)
        call.registerCallback(callback)
        CallAnnouncer.start(this, call)
        CallState.calls.value = CallState.calls.value + call
        CallState.call.value = call
        CallState.state.value = call.state
        callAudioState?.let {
            CallState.muted.value = it.isMuted
            CallState.speaker.value = it.route == CallAudioState.ROUTE_SPEAKER
        }
        updateNotif()
        if (call.state != Call.STATE_RINGING || !getSystemService(android.os.PowerManager::class.java).isInteractive || getSystemService(android.app.KeyguardManager::class.java).isKeyguardLocked) {
            startActivity(Intent(this, CallActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        }
    }

    override fun onCallRemoved(call: Call) {
        LocationShare.onRemoved(this, call)
        val removedNumber = call.details.handle?.schemeSpecificPart.orEmpty()
        val removedKey = MyPhoto.num10(removedNumber)
        if (removedKey.length == 10) {
            requestedProfiles.remove(removedKey)
            profileCache.remove(removedKey)
        }
        call.unregisterCallback(callback)
        CallAnnouncer.stop()
        try { showMissedNotif(this, call) } catch (e: Exception) { }
        stopRecording()
        val rest = CallState.calls.value - call
        CallState.calls.value = rest
        if (CallState.call.value === call) {
            if (rest.isNotEmpty()) {
                CallState.call.value = rest.last()
                CallState.state.value = rest.last().state
            } else {
                CallState.call.value = null
                CallState.state.value = Call.STATE_DISCONNECTED
            }
        }
        updateNotif()
    }
}
