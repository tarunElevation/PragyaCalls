package com.pragya.calls

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.telephony.SmsManager
import android.util.Base64
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.TimeUnit

object MyPhoto {
    private fun sp(c: Context) = c.applicationContext.getSharedPreferences("my_photo", Context.MODE_PRIVATE)
    fun num10(s: String) = s.filter { it.isDigit() }.takeLast(10)
    fun verifiedNum(c: Context) = sp(c).getString("vnum", "") ?: ""
    fun uploaded(c: Context) = sp(c).getBoolean("uploaded", false)

    fun sendCode(c: Context, number: String): Boolean {
        val n = num10(number)
        if (n.length != 10) return false
        val code = (100000..999999).random().toString()
        sp(c).edit().putString("pnum", n).putString("pcode", code).putLong("pts", System.currentTimeMillis()).apply()
        return try {
            val sm = if (Build.VERSION.SDK_INT >= 31) c.getSystemService(SmsManager::class.java)
                     else @Suppress("DEPRECATION") SmsManager.getDefault()
            sm.sendTextMessage(number, null, "Pragya code: $code", null, null)
            true
        } catch (_: Exception) { false }
    }

    fun onSms(c: Context, body: String) {
        val code = sp(c).getString("pcode", "") ?: ""
        if (code.isEmpty()) return
        if (System.currentTimeMillis() - sp(c).getLong("pts", 0) > 10 * 60_000L) return
        if (body.contains("Pragya code: $code")) {
            sp(c).edit().putString("vnum", sp(c).getString("pnum", "")).remove("pcode").apply()
        }
    }

    private fun auth(): Boolean {
        val a = FirebaseAuth.getInstance()
        if (a.currentUser == null) Tasks.await(a.signInAnonymously(), 15, TimeUnit.SECONDS)
        return a.currentUser != null
    }

    fun upload(c: Context, uri: Uri): Boolean {
        try {
            val n = verifiedNum(c)
            if (n.length != 10 || !auth()) return false
            val src = c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: return false
            val side = minOf(src.width, src.height)
            val sq = Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
            val small = Bitmap.createScaledBitmap(sq, 128, 128, true)
            val out = ByteArrayOutputStream()
            small.compress(Bitmap.CompressFormat.JPEG, 70, out)
            val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return false
            Tasks.await(FirebaseFirestore.getInstance().collection("photos").document(n)
                .set(mapOf("p" to b64, "uid" to uid, "ts" to System.currentTimeMillis())), 20, TimeUnit.SECONDS)
            sp(c).edit().putBoolean("uploaded", true).apply()
            return true
        } catch (_: Exception) { return false }
    }

    fun remove(c: Context): Boolean {
        try {
            val n = verifiedNum(c)
            if (n.length != 10 || !auth()) return false
            Tasks.await(FirebaseFirestore.getInstance().collection("photos").document(n).delete(), 20, TimeUnit.SECONDS)
            sp(c).edit().putBoolean("uploaded", false).apply()
            return true
        } catch (_: Exception) { return false }
    }
}

fun loadPragyaPhoto(ctx: Context, number: String): Bitmap? {
    val n = MyPhoto.num10(number)
    if (n.length != 10) return null
    if (isSpam(ctx, number)) return null
    val dir = File(ctx.filesDir, "pragya_photos").apply { mkdirs() }
    val f = File(dir, "$n.jpg")
    val miss = File(dir, "$n.none")
    val day = 24 * 3600_000L
    val now = System.currentTimeMillis()
    if (f.exists() && now - f.lastModified() < day) return BitmapFactory.decodeFile(f.path)
    if (miss.exists() && now - miss.lastModified() < day) return null
    return try {
        val a = FirebaseAuth.getInstance()
        if (a.currentUser == null) Tasks.await(a.signInAnonymously(), 10, TimeUnit.SECONDS)
        val d = Tasks.await(FirebaseFirestore.getInstance().collection("photos").document(n).get(), 8, TimeUnit.SECONDS)
        val p = d.getString("p")
        if (p.isNullOrEmpty()) { f.delete(); miss.writeText(""); null }
        else {
            val bytes = Base64.decode(p, Base64.NO_WRAP)
            f.writeBytes(bytes); miss.delete()
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }
    } catch (_: Exception) { if (f.exists()) BitmapFactory.decodeFile(f.path) else null }
}

fun pragyaPhotoOnly(ctx: Context, number: String): Boolean {
    val n = MyPhoto.num10(number)
    if (n.length != 10) return false
    if (File(File(ctx.filesDir, "wa_photos_num"), "$n.png").exists()) return false
    return File(File(ctx.filesDir, "pragya_photos"), "$n.jpg").exists()
}
