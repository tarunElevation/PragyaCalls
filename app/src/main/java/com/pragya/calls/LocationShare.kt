package com.pragya.calls

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.telecom.Call
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.util.concurrent.TimeUnit

object LocationShare {
    private const val NID = 7791
    private val jobs = HashMap<Call, Thread>()
    private val outs = HashSet<Call>()
    @Volatile private var registered = false
    @Volatile private var lastTry = 0L

    private fun db() = FirebaseFirestore.getInstance()

    private fun auth(): Boolean {
        val a = FirebaseAuth.getInstance()
        if (a.currentUser == null) Tasks.await(a.signInAnonymously(), 15, TimeUnit.SECONDS)
        return a.currentUser != null
    }

    private fun num(call: Call): String =
        MyPhoto.num10(call.details?.handle?.schemeSpecificPart ?: "")

    fun register(c: Context) {
        val now = System.currentTimeMillis()
        if (registered || now - lastTry < 60000) return
        lastTry = now
        val app = c.applicationContext
        Thread {
            try {
                val me = MyPhoto.verifiedNum(app)
                if (me.length == 10 && auth()) {
                    Tasks.await(db().collection("users").document(me)
                        .set(mapOf("ts" to System.currentTimeMillis())), 15, TimeUnit.SECONDS)
                    registered = true
                }
            } catch (_: Exception) { }
        }.start()
    }

    @Synchronized
    fun onAdded(c: Context, call: Call) {
        try {
            val app = c.applicationContext
            register(app)
            val me = MyPhoto.verifiedNum(app)
            val o = num(call)
            if (me.length != 10 || o.length != 10 || jobs.containsKey(call)) return
            val out = call.state != Call.STATE_RINGING
            if (out && !LocationConsent.enabled(app)) return
            if (out) outs.add(call)
            val t = Thread {
                try { if (out) send(app, o) else watch(app, me, o) } catch (_: Exception) { }
            }
            jobs[call] = t
            t.start()
        } catch (_: Exception) { }
    }

    @Synchronized
    fun onRemoved(c: Context, call: Call) {
        try {
            val app = c.applicationContext
            jobs.remove(call)?.interrupt()
            val out = outs.remove(call)
            (app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(NID)
            val me = MyPhoto.verifiedNum(app)
            val o = num(call)
            if (me.length != 10 || o.length != 10) return
            Thread {
                try {
                    if (auth()) Tasks.await(db().collection("loc")
                        .document(if (out) o else me).delete(), 10, TimeUnit.SECONDS)
                } catch (_: Exception) { }
            }.start()
        } catch (_: Exception) { }
    }

    private fun send(c: Context, o: String) {
        if (!auth()) return
        val me = MyPhoto.verifiedNum(c)
        val u = Tasks.await(db().collection("users").document(o).get(), 10, TimeUnit.SECONDS)
        if (!u.exists()) return
        val fine = c.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = c.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) return
        val lm = c.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        var last: Location? = null
        val l = object : LocationListener {
            override fun onLocationChanged(x: Location) { last = x }
            override fun onProviderEnabled(p: String) { }
            override fun onProviderDisabled(p: String) { }
            override fun onStatusChanged(p: String?, s: Int, e: Bundle?) { }
        }
        try {
            for (p in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) {
                try {
                    if (lm.isProviderEnabled(p)) {
                        lm.requestLocationUpdates(p, 5000L, 0f, l, Looper.getMainLooper())
                        val k = lm.getLastKnownLocation(p)
                        val cur = last
                        if (k != null && (cur == null || k.time > cur.time)) last = k
                    }
                } catch (_: SecurityException) { }
            }
            while (!Thread.currentThread().isInterrupted) {
                val x = last
                if (x != null) {
                    Tasks.await(db().collection("loc").document(o).set(mapOf(
                        "from" to me, "lat" to x.latitude, "lng" to x.longitude,
                        "ts" to System.currentTimeMillis())), 10, TimeUnit.SECONDS)
                }
                Thread.sleep(8000)
            }
        } finally {
            try { lm.removeUpdates(l) } catch (_: Exception) { }
        }
    }

    private fun watch(c: Context, me: String, o: String) {
        if (!auth()) return
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        var shown = false
        while (!Thread.currentThread().isInterrupted) {
            if (shown && Build.VERSION.SDK_INT >= 23 &&
                nm.activeNotifications.none { it.id == NID }) return
            val d = Tasks.await(db().collection("loc").document(me).get(), 10, TimeUnit.SECONDS)
            val ts = d.getLong("ts") ?: 0L
            val lat = d.getDouble("lat")
            val lng = d.getDouble("lng")
            if (d.exists() && d.getString("from") == o && lat != null && lng != null &&
                System.currentTimeMillis() - ts < 60000L) {
                post(c, nm, o, lat, lng)
                shown = true
            }
            Thread.sleep(8000)
        }
    }

    private fun post(c: Context, nm: NotificationManager, o: String, lat: Double, lng: Double) {
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel("pragya_loc", L("Location during call"), NotificationManager.IMPORTANCE_HIGH))
        }
        val i = Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lng?q=$lat,$lng($o)"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pi = PendingIntent.getActivity(c, 7, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(c, "pragya_loc") else Notification.Builder(c)
        b.setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("$o " + L("is sharing location"))
            .setContentText(L("Tap to view on map. Swipe to ignore."))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
        nm.notify(NID, b.build())
    }
}
