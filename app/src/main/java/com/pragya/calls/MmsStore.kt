package com.pragya.calls

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.Telephony

object MmsStore {
    fun merged(ctx: Context, address: String): List<ChatMsg> {
        val sms = SmsStore.thread(ctx, address)
        val m = try { mms(ctx, address) } catch (_: Exception) { emptyList() }
        return if (m.isEmpty()) sms else (sms + m).sortedBy { it.date }
    }

    private fun mms(ctx: Context, address: String): List<ChatMsg> {
        val out = ArrayList<ChatMsg>()
        if (address.isBlank()) return out
        val tid = Telephony.Threads.getOrCreateThreadId(ctx, address)
        val cr = ctx.contentResolver
        cr.query(Uri.parse("content://mms"), arrayOf("_id", "date", "msg_box"),
            "thread_id=?", arrayOf(tid.toString()), "date ASC")?.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                val date = c.getLong(1) * 1000
                val box = c.getInt(2)
                var img: String? = null
                val sb = StringBuilder()
                cr.query(Uri.parse("content://mms/part"), arrayOf("_id", "ct", "text"),
                    "mid=?", arrayOf(id.toString()), null)?.use { p ->
                    while (p.moveToNext()) {
                        val ct = p.getString(1) ?: ""
                        if (ct.startsWith("text/plain")) {
                            val t = p.getString(2) ?: ""
                            if (t.isNotBlank()) { if (sb.isNotEmpty()) sb.append("\n"); sb.append(t) }
                        } else if (ct.startsWith("image/") && img == null) {
                            img = "content://mms/part/" + p.getLong(0)
                        }
                    }
                }
                if (img == null && sb.isEmpty()) sb.append("MMS")
                out.add(ChatMsg(-id, sb.toString(), date, box == 2, img))
            }
        }
        return out
    }
}

fun loadMmsImg(ctx: Context, u: String): Bitmap? = try {
    val uri = Uri.parse(u)
    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
    var s = 1
    while (o.outWidth / s > 800) s *= 2
    val o2 = BitmapFactory.Options().apply { inSampleSize = s }
    ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o2) }
} catch (_: Exception) { null }
