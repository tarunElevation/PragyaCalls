package com.pragya.calls

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import java.security.MessageDigest

object CommunitySpam {
    private const val TTL = 6 * 60 * 60 * 1000L

    private fun key(n: String): String {
        val d = n.filter { it.isDigit() }.takeLast(10)
        if (d.length != 10) return ""
        val b = MessageDigest.getInstance("SHA-256").digest(("pragya:" + d).toByteArray())
        return b.joinToString("") { "%02x".format(it) }
    }

    private fun sp(ctx: Context) = ctx.getSharedPreferences("pragya_community", Context.MODE_PRIVATE)

    private fun withAuth(go: (String) -> Unit) {
        try {
            val auth = FirebaseAuth.getInstance()
            val user = auth.currentUser
            if (user != null) go(user.uid)
            else auth.signInAnonymously().addOnSuccessListener { result ->
                result.user?.uid?.let(go)
            }
        } catch (_: Exception) { }
    }

    // One immutable vote per authenticated installation and hashed phone number.
    // The public aggregate is written only by the trusted Cloud Function.
    fun report(ctx: Context, n: String) {
        val hash = key(n)
        if (hash.isEmpty()) return
        val prefs = sp(ctx)
        if (prefs.getBoolean("vote_sent_$hash", false)) return
        withAuth { uid ->
            val app = ctx.applicationContext
            FirebaseFirestore.getInstance().collection("spam").document(hash)
                .collection("votes").document(uid)
                .set(mapOf("createdAt" to FieldValue.serverTimestamp()))
                .addOnSuccessListener {
                    sp(app).edit().putBoolean("vote_sent_$hash", true).apply()
                }
                .addOnFailureListener {
                    // A denied duplicate vote is also remembered locally.
                    if (it.message?.contains("PERMISSION_DENIED") == true ||
                        it.message?.contains("already exists", true) == true) {
                        sp(app).edit().putBoolean("vote_sent_$hash", true).apply()
                    }
                }
        }
    }

    // Returns null until the first server count has been fetched.
    fun count(ctx: Context, n: String): Int? {
        val hash = key(n)
        if (hash.isEmpty()) return null
        val prefs = sp(ctx)
        val at = prefs.getLong("t_$hash", 0L)
        if (at == 0L || System.currentTimeMillis() - at > TTL) refresh(ctx.applicationContext, hash)
        return if (at == 0L) null else prefs.getInt("c_$hash", 0)
    }

    private fun refresh(app: Context, hash: String) {
        withAuth {
            FirebaseFirestore.getInstance().collection("spam").document(hash).get()
                .addOnSuccessListener { doc ->
                    sp(app).edit()
                        .putInt("c_$hash", (doc.getLong("count") ?: 0L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
                        .putLong("t_$hash", System.currentTimeMillis())
                        .apply()
                }
        }
    }
}
