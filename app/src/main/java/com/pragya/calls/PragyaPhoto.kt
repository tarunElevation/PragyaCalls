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
import com.google.firebase.firestore.SetOptions
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.TimeUnit

object MyPhoto {
    private fun sp(c: Context) = c.applicationContext.getSharedPreferences("my_photo", Context.MODE_PRIVATE)
    fun num10(s: String) = s.filter { it.isDigit() }.takeLast(10)
    fun verifiedNum(c: Context) = sp(c).getString("vnum", "") ?: ""
    fun markVerified(c: Context, number: String) { sp(c).edit().putString("vnum", num10(number)).apply() }
    fun uploaded(c: Context) = sp(c).getBoolean("uploaded", false)





    private fun ownerVerified(c: Context, number: String): Boolean {
        val expected = PhoneVerification.e164(number) ?: return false
        val current = FirebaseAuth.getInstance().currentUser ?: return false
        return current.phoneNumber == expected && num10(current.phoneNumber ?: "") == num10(number)
    }

    data class CallerProfile(val name: String?, val email: String?, val photoShared: Boolean)

    fun saveCallerProfile(
        c: Context, name: String, email: String,
        shareName: Boolean, shareEmail: Boolean, sharePhoto: Boolean
    ): Boolean {
        return try {
            val n = verifiedNum(c)
            if (n.length != 10 || !auth() || !ownerVerified(c, n)) return false
            val cleanName = name.trim().take(60)
            val cleanEmail = email.trim().take(120)
            if (shareName && cleanName.length < 2) return false
            if (shareEmail && !android.util.Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) return false
            val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return false
            val data = hashMapOf<String, Any>(
                "uid" to uid,
                "ts" to System.currentTimeMillis(),
                "displayName" to if (shareName) cleanName else "",
                "email" to if (shareEmail) cleanEmail else "",
                "shareName" to shareName,
                "shareEmail" to shareEmail,
                "sharePhoto" to sharePhoto
            )
            val profileRef = FirebaseFirestore.getInstance().collection("photos").document(n)
            Tasks.await(profileRef.set(data, SetOptions.merge()), 20, TimeUnit.SECONDS)
            if (!sharePhoto) {
                Tasks.await(profileRef.update("p", com.google.firebase.firestore.FieldValue.delete()), 20, TimeUnit.SECONDS)
                sp(c).edit().putBoolean("uploaded", false).apply()
            }
            true
        } catch (_: Exception) { false }
    }

    fun loadCallerProfile(ctx: Context, number: String): CallerProfile? {
        val n = num10(number)
        if (n.length != 10 || isSpam(ctx, number)) return null
        return try {
            val a = FirebaseAuth.getInstance()
            if (a.currentUser == null) Tasks.await(a.signInAnonymously(), 8, TimeUnit.SECONDS)
            val d = Tasks.await(FirebaseFirestore.getInstance().collection("photos").document(n).get(), 8, TimeUnit.SECONDS)
            if (!d.exists()) return null
            CallerProfile(
                d.getString("displayName")?.takeIf { d.getBoolean("shareName") == true && it.isNotBlank() },
                d.getString("email")?.takeIf { d.getBoolean("shareEmail") == true && it.isNotBlank() },
                d.getBoolean("sharePhoto") == true || (d.getBoolean("sharePhoto") == null && !d.getString("p").isNullOrBlank())
            )
        } catch (_: Exception) { null }
    }

    fun suggestCallerName(ctx: Context, number: String, suggestedName: String): Boolean {
        val n = num10(number)
        val clean = suggestedName.trim().take(60)
        if (n.length != 10 || clean.length < 2 || clean.any { it.isISOControl() }) return false
        return try {
            val a = FirebaseAuth.getInstance()
            if (a.currentUser == null) Tasks.await(a.signInAnonymously(), 10, TimeUnit.SECONDS)
            val uid = a.currentUser?.uid ?: return false
            val id = java.security.MessageDigest.getInstance("SHA-256")
                .digest((uid + ":" + n).toByteArray()).joinToString("") { "%02x".format(it) }
            Tasks.await(FirebaseFirestore.getInstance().collection("caller_name_suggestions").document(n)
                .collection("items").document(id).set(mapOf(
                    "suggestedName" to clean, "reporterUid" to uid,
                    "createdAt" to System.currentTimeMillis(), "status" to "pending"
                )), 15, TimeUnit.SECONDS)
            true
        } catch (_: Exception) { false }
    }

    fun reportCallerProfile(ctx: Context, number: String, reason: String): Boolean {
        val n = num10(number)
        val allowed = setOf("wrong_name", "wrong_photo", "wrong_email", "impersonation", "other")
        if (n.length != 10 || reason !in allowed) return false
        return try {
            val a = FirebaseAuth.getInstance()
            if (a.currentUser == null) Tasks.await(a.signInAnonymously(), 10, TimeUnit.SECONDS)
            val uid = a.currentUser?.uid ?: return false
            val id = java.security.MessageDigest.getInstance("SHA-256")
                .digest((uid + ":" + n + ":" + reason).toByteArray()).joinToString("") { "%02x".format(it) }
            Tasks.await(FirebaseFirestore.getInstance().collection("caller_profile_reports").document(id)
                .set(mapOf("number" to n, "reason" to reason, "reporterUid" to uid,
                    "createdAt" to System.currentTimeMillis(), "status" to "pending")), 15, TimeUnit.SECONDS)
            true
        } catch (_: Exception) { false }
    }

    private fun auth(): Boolean {
        val a = FirebaseAuth.getInstance()
        if (a.currentUser == null) Tasks.await(a.signInAnonymously(), 15, TimeUnit.SECONDS)
        return a.currentUser != null
    }

    fun upload(c: Context, uri: Uri): Boolean {
        try {
            val n = verifiedNum(c)
            if (n.length != 10 || !auth() || !ownerVerified(c, n)) return false
            val src = c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: return false
            val side = minOf(src.width, src.height)
            val sq = Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
            val small = Bitmap.createScaledBitmap(sq, 128, 128, true)
            val out = ByteArrayOutputStream()
            small.compress(Bitmap.CompressFormat.JPEG, 70, out)
            val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return false
            Tasks.await(FirebaseFirestore.getInstance().collection("photos").document(n)
                .set(mapOf("p" to b64, "uid" to uid, "ts" to System.currentTimeMillis(), "sharePhoto" to true), SetOptions.merge()), 20, TimeUnit.SECONDS)
            sp(c).edit().putBoolean("uploaded", true).apply()
            return true
        } catch (_: Exception) { return false }
    }

    fun remove(c: Context): Boolean {
        try {
            val n = verifiedNum(c)
            if (n.length != 10 || !auth() || !ownerVerified(c, n)) return false
            Tasks.await(
                FirebaseFirestore.getInstance().collection("photos").document(n)
                    .update(mapOf("p" to com.google.firebase.firestore.FieldValue.delete(), "sharePhoto" to false, "ts" to System.currentTimeMillis())),
                20, TimeUnit.SECONDS
            )
            sp(c).edit().putBoolean("uploaded", false).apply()
            return true
        } catch (_: Exception) { return false }
    }

    fun deleteCallerProfile(c: Context): Boolean {
        try {
            val n = verifiedNum(c)
            if (n.length != 10 || !auth() || !ownerVerified(c, n)) return false
            Tasks.await(FirebaseFirestore.getInstance().collection("photos").document(n).delete(), 20, TimeUnit.SECONDS)
            sp(c).edit().putBoolean("uploaded", false).apply()
            File(File(c.filesDir, "pragya_photos"), "$n.jpg").delete()
            File(File(c.filesDir, "pragya_photos"), "$n.none").delete()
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
    if (f.exists() && now - f.lastModified() < 3600_000L) return BitmapFactory.decodeFile(f.path)
    if (miss.exists() && now - miss.lastModified() < 600_000L) return null
    return try {
        val a = FirebaseAuth.getInstance()
        if (a.currentUser == null) Tasks.await(a.signInAnonymously(), 10, TimeUnit.SECONDS)
        val d = Tasks.await(FirebaseFirestore.getInstance().collection("photos").document(n).get(), 8, TimeUnit.SECONDS)
        val p = d.getString("p")
        val sharePhoto = d.getBoolean("sharePhoto")
        if (sharePhoto == false || (sharePhoto == null && p.isNullOrEmpty())) { f.delete(); miss.writeText(""); null }
        else if (p.isNullOrEmpty()) { f.delete(); miss.writeText(""); null }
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
