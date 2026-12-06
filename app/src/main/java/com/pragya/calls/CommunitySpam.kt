package com.pragya.calls

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.security.MessageDigest

object CommunitySpam {
    private const val TTL = 6 * 60 * 60 * 1000L

    private fun key(n: String): String {
        val d = n.filter { it.isDigit() }.takeLast(10)
        if (d.length < 10) return ""
        val b = MessageDigest.getInstance("SHA-256").digest(("pragya:" + d).toByteArray())
        return b.joinToString("") { "%02x".format(it) }
    }

    private fun sp(ctx: Context) = ctx.getSharedPreferences("pragya_community", Context.MODE_PRIVATE)

    private fun withAuth(go: () -> Unit) {
        try {
            val a = FirebaseAuth.getInstance()
            if (a.currentUser != null) go()
            else a.signInAnonymously().addOnSuccessListener { go() }
        } catch (e: Exception) { }
    }

    // हर फोन से हर नंबर की रिपोर्ट एक बार ही जाती है
    fun report(ctx: Context, n: String) {
        val h = key(n)
        if (h.isEmpty()) return
        val p = sp(ctx)
        if (p.getBoolean("sent_$h", false)) return
        val app = ctx.applicationContext
        withAuth {
            try {
                val ref = FirebaseFirestore.getInstance().collection("spam").document(h)
                ref.get().addOnSuccessListener { d ->
                    val task = if (d.exists()) ref.update("count", (d.getLong("count") ?: 0L) + 1)
                    else ref.set(mapOf("count" to 1L))
                    task.addOnSuccessListener { sp(app).edit().putBoolean("sent_$h", true).apply() }
                }
            } catch (e: Exception) { }
        }
    }

    // कैश से तुरंत; पुराना हो तो पीछे से ताज़ा। None = अभी पता नहीं
    fun count(ctx: Context, n: String): Int? {
        val h = key(n)
        if (h.isEmpty()) return null
        val p = sp(ctx)
        val at = p.getLong("t_$h", 0L)
        if (System.currentTimeMillis() - at > TTL) refresh(ctx.applicationContext, h)
        return if (at == 0L) null else p.getInt("c_$h", 0)
    }

    private fun refresh(app: Context, h: String) {
        withAuth {
            try {
                FirebaseFirestore.getInstance().collection("spam").document(h).get().addOnSuccessListener { d ->
                    sp(app).edit().putInt("c_$h", (d.getLong("count") ?: 0L).toInt())
                        .putLong("t_$h", System.currentTimeMillis()).apply()
                }
            } catch (e: Exception) { }
        }
    }
}
