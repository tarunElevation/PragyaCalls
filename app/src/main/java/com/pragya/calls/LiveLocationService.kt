package com.pragya.calls

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationAvailability
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.Tasks
import java.util.Collections
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class LiveLocationService : Service() {
    companion object {
        private const val CH = "pragya_live_loc"
        private const val NID = 7792
        private const val ACT_STOP = "com.pragya.calls.STOP_LIVE_LOCATION"
        private const val X_FROM = "from"
        private const val X_TO = "to"
        @Volatile var instance: LiveLocationService? = null
            private set

        fun start(c: Context, from: String, to: String) {
            try {
                ContextCompat.startForegroundService(
                    c, Intent(c, LiveLocationService::class.java).putExtra(X_FROM, from).putExtra(X_TO, to)
                )
            } catch (e: Exception) {
                LocationShare.toast(c, L("Could not start live location in the background"))
            }
        }

        fun stop(to: String) { instance?.remove(to) }
    }

    private val targets: MutableSet<String> = Collections.synchronizedSet(HashSet<String>())
    private var me = ""
    private var client: FusedLocationProviderClient? = null
    private var cb: LocationCallback? = null
    private val io = Executors.newSingleThreadExecutor()

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, flags: Int, startId: Int): Int {
        if (i?.action == ACT_STOP) {
            stopAll()
            return START_NOT_STICKY
        }
        instance = this
        if (!goForeground()) { stopSelf(); return START_NOT_STICKY }
        val to = i?.getStringExtra(X_TO)
        val from = i?.getStringExtra(X_FROM)
        if (to.isNullOrEmpty() || from.isNullOrEmpty()) { stopSelf(); return START_NOT_STICKY }
        me = from
        targets.add(to)
        if (cb == null) beginUpdates()
        return START_NOT_STICKY
    }

    private fun goForeground(): Boolean = try {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel(CH, L("Sharing live location"), NotificationManager.IMPORTANCE_LOW)
            )
        }
        val stopPi = PendingIntent.getService(
            this, 9, Intent(this, LiveLocationService::class.java).setAction(ACT_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CH) else Notification.Builder(this)
        @Suppress("DEPRECATION")
        b.setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle(L("Sharing your live location"))
            .setContentText(L("Shared only during this call"))
            .setOngoing(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, L("Stop sharing"), stopPi)
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NID, b.build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } else {
            startForeground(NID, b.build())
        }
        true
    } catch (e: Exception) { false }

    private fun beginUpdates() {
        val fused = LocationServices.getFusedLocationProviderClient(this)
        client = fused
        val req = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5000L)
            .setMinUpdateIntervalMillis(2000L)
            .setWaitForAccurateLocation(false)
            .build()
        val c = object : LocationCallback() {
            @Suppress("DEPRECATION")
            override fun onLocationResult(r: LocationResult) {
                val x = r.lastLocation ?: return
                val ageMs = (SystemClock.elapsedRealtimeNanos() - x.elapsedRealtimeNanos) / 1_000_000L
                if (ageMs > 20_000L || !x.hasAccuracy() || x.accuracy > 100f || x.isFromMockProvider) {
                    publish(searching())
                    return
                }
                val now = System.currentTimeMillis()
                publish(mapOf(
                    "status" to "live",
                    "lat" to x.latitude, "lng" to x.longitude,
                    "acc" to x.accuracy.toDouble(),
                    "fixTs" to (now - ageMs),
                    "ts" to now
                ))
            }
            override fun onLocationAvailability(a: LocationAvailability) {
                if (!a.isLocationAvailable) publish(searching())
            }
        }
        cb = c
        try {
            fused.requestLocationUpdates(req, c, Looper.getMainLooper())
        } catch (e: SecurityException) { stopSelf() }
    }

    private fun searching(): Map<String, Any?> =
        mapOf("status" to "searching", "ts" to System.currentTimeMillis())

    private fun publish(data: Map<String, Any?>) {
        val snapshot = targets.toList()
        if (snapshot.isEmpty()) return
        val from = me
        try {
            io.execute {
                try {
                    if (!LocationShare.auth()) return@execute
                    for (t in snapshot) {
                        Tasks.await(
                            LocationShare.db().collection("loc").document(t).set(data + ("from" to from) + ("fromUid" to (com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: ""))),
                            10, TimeUnit.SECONDS
                        )
                    }
                } catch (_: Exception) { }
            }
        } catch (_: Exception) { }
    }

    private fun deleteRemote(targetList: List<String>) {
        if (targetList.isEmpty()) return
        try {
            io.execute {
                try {
                    if (LocationShare.auth()) {
                        for (target in targetList.distinct()) {
                            Tasks.await(
                                LocationShare.db().collection("loc").document(target).delete(),
                                10, TimeUnit.SECONDS
                            )
                        }
                    }
                } catch (_: Exception) { }
            }
        } catch (_: Exception) { }
    }

    fun remove(to: String) {
        targets.remove(to)
        deleteRemote(listOf(to))
        if (targets.isEmpty()) stopSelf()
    }

    private fun stopAll() {
        val ending = targets.toList()
        targets.clear()
        deleteRemote(ending)
        stopSelf()
    }

    override fun onDestroy() {
        instance = null
        try { cb?.let { client?.removeLocationUpdates(it) } } catch (_: Exception) { }
        val left = targets.toList()
        try {
            io.execute {
                try {
                    if (left.isNotEmpty() && LocationShare.auth()) {
                        for (t in left) Tasks.await(LocationShare.db().collection("loc").document(t).delete(), 10, TimeUnit.SECONDS)
                    }
                } catch (_: Exception) { }
            }
            io.shutdown()
        } catch (_: Exception) { }
        super.onDestroy()
    }
}
