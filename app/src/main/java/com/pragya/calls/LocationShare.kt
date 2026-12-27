package com.pragya.calls

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.location.Geocoder
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.telecom.Call
import android.widget.Toast
import androidx.core.location.LocationManagerCompat
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.net.HttpURLConnection
import java.net.URL
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object LocationShare {
    private const val NID = 7791
    private const val MAX_FIX_AGE_MS = 45_000L
    private val jobs = HashMap<Call, Thread>()
    private val outs = HashSet<Call>()
    @Volatile private var registered = false
    @Volatile private var lastTry = 0L
    @Volatile private var addrKey: String? = null
    @Volatile private var addrVal: String? = null
    private var rawKey = ""
    private var raw: Bitmap? = null

    internal fun db() = FirebaseFirestore.getInstance()

    internal fun auth(): Boolean {
        val a = FirebaseAuth.getInstance()
        if (a.currentUser == null) Tasks.await(a.signInAnonymously(), 15, TimeUnit.SECONDS)
        return a.currentUser != null
    }

    internal fun toast(c: Context, msg: String) {
        Handler(Looper.getMainLooper()).post { Toast.makeText(c, msg, Toast.LENGTH_LONG).show() }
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
                        .set(mapOf("ts" to System.currentTimeMillis(), "uid" to (FirebaseAuth.getInstance().currentUser?.uid ?: ""))), 15, TimeUnit.SECONDS)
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
            if (call.state == Call.STATE_ACTIVE) begin(app, call)
        } catch (_: Exception) { }
    }

    @Synchronized
    private fun oldAdded(c: Context, call: Call) {
        try {
            val app = c.applicationContext
            register(app)
            val me = MyPhoto.verifiedNum(app)
            val o = num(call)
            if (me.length != 10 || o.length != 10 || jobs.containsKey(call) || outs.contains(call)) return
            val out = call.state != Call.STATE_RINGING
            if (out) {
                if (!LocationConsent.enabled(app)) return
                outs.add(call)
                Thread { try { startSending(app, call, me, o) } catch (_: Exception) { } }.start()
            } else {
                val t = Thread { try { watch(app, me, o) } catch (_: Exception) { } }
                jobs[call] = t
                t.start()
            }
        } catch (_: Exception) { }
    }

    @Synchronized
    fun onRemoved(c: Context, call: Call) {
        try {
            val app = c.applicationContext
            jobs.remove(call)?.interrupt()
            outs.remove(call)
            (app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(NID)
            val me = MyPhoto.verifiedNum(app)
            val o = num(call)
            PeerLoc.clear()
            if (o.length == 10) LiveLocationService.stop(o)
            if (me.length != 10 || o.length != 10) return
            Thread {
                try {
                    if (auth()) Tasks.await(db().collection("loc").document(me).delete(), 10, TimeUnit.SECONDS)
                } catch (_: Exception) { }
            }.start()
        } catch (_: Exception) { }
    }

    @Synchronized
    private fun oldRemoved(c: Context, call: Call) {
        try {
            val app = c.applicationContext
            jobs.remove(call)?.interrupt()
            val out = outs.remove(call)
            (app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(NID)
            val me = MyPhoto.verifiedNum(app)
            val o = num(call)
            if (out && o.length == 10) LiveLocationService.stop(o)
            if (me.length != 10 || o.length != 10) return
            Thread {
                try {
                    if (auth()) Tasks.await(db().collection("loc")
                        .document(if (out) o else me).delete(), 10, TimeUnit.SECONDS)
                } catch (_: Exception) { }
            }.start()
        } catch (_: Exception) { }
    }

    @Synchronized
    fun onState(c: Context, call: Call, state: Int) {
        try { if (state == Call.STATE_ACTIVE) begin(c.applicationContext, call) } catch (_: Exception) { }
    }

    private fun begin(app: Context, call: Call) {
        val me = MyPhoto.verifiedNum(app)
        val o = num(call)
        if (me.length != 10 || o.length != 10 || jobs.containsKey(call)) return
        PeerLoc.clear()
        val t = Thread {
            try { runCall(app, call, me, o) }
            catch (_: InterruptedException) { }
            catch (_: Exception) { if (PeerLoc.peer.value == 0) PeerLoc.peer.value = 3 }
        }
        jobs[call] = t
        t.start()
    }

    private fun runCall(app: Context, call: Call, me: String, o: String) {
        if (!auth()) { PeerLoc.peer.value = 3; return }
        val u = Tasks.await(db().collection("users").document(o).get(), 10, TimeUnit.SECONDS)
        if (!u.exists()) { PeerLoc.peer.value = 1; return }
        PeerLoc.peer.value = 2
        val m = LocationConsent.mode(app)
        if (m == 2) { PeerLoc.allowed.value = true; sendNow(app, call, me, o) }
        else if (m == 1) PeerLoc.ask.value = true
        watch(app, me, o)
    }

    private fun sendNow(app: Context, call: Call, me: String, o: String) {
        synchronized(this) { outs.add(call) }
        startSending(app, call, me, o)
    }

    fun allowThisCall(c: Context, call: Call) {
        val app = c.applicationContext
        val me = MyPhoto.verifiedNum(app)
        val o = num(call)
        if (me.length != 10 || o.length != 10) return
        Thread { try { sendNow(app, call, me, o) } catch (_: Exception) { } }.start()
    }

    private fun startSending(app: Context, call: Call, me: String, o: String) {
        if (!auth()) return
        val u = Tasks.await(db().collection("users").document(o).get(), 10, TimeUnit.SECONDS)
        if (!u.exists()) return
        if (app.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            toast(app, L("Precise location permission is needed to share live location"))
            return
        }
        val lm = app.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        if (!LocationManagerCompat.isLocationEnabled(lm)) {
            toast(app, L("Turn on GPS to share live location"))
            return
        }
        val still = synchronized(this) { outs.contains(call) }
        if (!still) return
        LiveLocationService.start(app, me, o)
    }

    private fun watch(c: Context, me: String, o: String) {
        if (!auth()) return
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        var shown = false
        var lastFix = 0L
        while (!Thread.currentThread().isInterrupted) {
            if (false && Build.VERSION.SDK_INT >= 23 &&
                nm.activeNotifications.none { it.id == NID }) return
            try {
                val d = Tasks.await(db().collection("loc").document(me).get(), 10, TimeUnit.SECONDS)
                if (d.exists() && d.getString("from") == o) {
                    val lat = d.getDouble("lat")
                    val lng = d.getDouble("lng")
                    val acc = d.getDouble("acc")
                    val fix = d.getLong("fixTs") ?: 0L
                    val live = d.getString("status") == "live" && lat != null && lng != null &&
                        fix > 0L && System.currentTimeMillis() - fix < MAX_FIX_AGE_MS
                    if (live) {
                        PeerLoc.set(lat!!, lng!!, acc, fix, address(c, lat, lng), mapPreview(lat, lng))
                        shown = true; lastFix = fix
                    } else if (shown) {
                        PeerLoc.pause()
                    }
                } else if (shown) { PeerLoc.pause(); shown = false }
            } catch (e: InterruptedException) {
                return
            } catch (_: Exception) { }
            if (shown && System.currentTimeMillis() - lastFix >= MAX_FIX_AGE_MS) { PeerLoc.pause(); shown = false }
            Thread.sleep(8000)
        }
    }

    private fun ensureChannel(nm: NotificationManager) {
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel("pragya_loc", L("Location during call"), NotificationManager.IMPORTANCE_HIGH)
            )
        }
    }

    private fun builder(c: Context): Notification.Builder =
        if (Build.VERSION.SDK_INT >= 26) Notification.Builder(c, "pragya_loc") else Notification.Builder(c)

    private fun post(c: Context, nm: NotificationManager, o: String, lat: Double, lng: Double, acc: Double?, fixTs: Long) {
        ensureChannel(nm)
        val lines = ArrayList<String>()
        lines.add(String.format(Locale.US, "%.6f, %.6f", lat, lng))
        if (acc != null) lines.add(L("Accuracy") + " ±" + Math.round(acc) + " m")
        address(c, lat, lng)?.let { lines.add(it) }
        lines.add(L("Last updated") + " " + DateFormat.getTimeInstance(DateFormat.MEDIUM).format(Date(fixTs)))
        val body = lines.joinToString("\n")
        val i = Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lng?q=$lat,$lng($o)"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pi = PendingIntent.getActivity(c, 7, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val b = builder(c)
        b.setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("$o " + L("is sharing location"))
            .setContentText(lines[0])
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
        val map = mapPreview(lat, lng)
        if (map != null) b.setStyle(Notification.BigPictureStyle().bigPicture(map).setSummaryText(body))
        else b.setStyle(Notification.BigTextStyle().bigText(body))
        nm.notify(NID, b.build())
    }

    private fun postWaiting(c: Context, nm: NotificationManager, o: String) {
        ensureChannel(nm)
        val b = builder(c)
        b.setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("$o " + L("location paused"))
            .setContentText(L("Waiting for a fresh GPS fix"))
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
        nm.notify(NID, b.build())
    }

    @Suppress("DEPRECATION")
    private fun address(c: Context, lat: Double, lng: Double): String? {
        val k = String.format(Locale.US, "%.4f,%.4f", lat, lng)
        if (k == addrKey) return addrVal
        val a = try {
            if (Geocoder.isPresent()) Geocoder(c, Locale.getDefault()).getFromLocation(lat, lng, 1)?.firstOrNull()?.getAddressLine(0) else null
        } catch (_: Exception) { null }
        if (a != null) { addrKey = k; addrVal = a }
        return a
    }

    private fun mapPreview(lat: Double, lng: Double): Bitmap? {
        try {
            val z = 16
            val n = 1 shl z
            val xf = (lng + 180.0) / 360.0 * n
            val lr = Math.toRadians(lat)
            val yf = (1.0 - Math.log(Math.tan(lr) + 1.0 / Math.cos(lr)) / Math.PI) / 2.0 * n
            val tx = xf.toInt()
            val ty = yf.toInt()
            val key = "$z/$tx/$ty"
            if (key != rawKey || raw == null) {
                val cn = URL("https://tile.openstreetmap.org/$key.png").openConnection() as HttpURLConnection
                cn.connectTimeout = 6000
                cn.readTimeout = 6000
                cn.setRequestProperty("User-Agent", "PragyaCalls/1.0 (live location preview)")
                raw = cn.inputStream.use { BitmapFactory.decodeStream(it) }
                rawKey = key
            }
            val base = raw ?: return null
            val out = base.copy(Bitmap.Config.ARGB_8888, true)
            val cv = Canvas(out)
            val px = ((xf - tx) * out.width).toFloat()
            val py = ((yf - ty) * out.height).toFloat()
            cv.drawCircle(px, py, 15f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            cv.drawCircle(px, py, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(229, 56, 59) })
            return out
        } catch (_: Exception) {
            return null
        }
    }
}
