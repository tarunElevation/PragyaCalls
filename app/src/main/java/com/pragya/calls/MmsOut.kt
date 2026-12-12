package com.pragya.calls

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.provider.Telephony
import android.telephony.SmsManager
import java.io.ByteArrayOutputStream
import java.io.File

class MmsSentReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (resultCode != android.app.Activity.RESULT_OK) {
            android.widget.Toast.makeText(ctx, L("MMS could not be sent"), android.widget.Toast.LENGTH_LONG).show()
        }
        val n = intent.getStringExtra("file") ?: ""
        if (n.isNotEmpty()) try { File(File(ctx.cacheDir, "mms"), n).delete() } catch (_: Exception) {}
    }
}

object MmsOut {
    private fun uv(n: Int): ByteArray {
        var v = n
        val l = ArrayList<Int>()
        l.add(v and 0x7F); v = v shr 7
        while (v > 0) { l.add((v and 0x7F) or 0x80); v = v shr 7 }
        return l.reversed().map { it.toByte() }.toByteArray()
    }
    private fun z(s: String): ByteArray = s.toByteArray(Charsets.UTF_8) + byteArrayOf(0)
    private fun b(vararg x: Int): ByteArray = ByteArray(x.size) { x[it].toByte() }
    private fun part(h: ByteArray, d: ByteArray): ByteArray = uv(h.size) + uv(d.size) + h + d

    private fun jpeg(ctx: Context, uri: Uri): ByteArray? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
        var ss = 1
        while (o.outWidth / ss > 2000 || o.outHeight / ss > 2000) ss *= 2
        val o2 = BitmapFactory.Options().apply { inSampleSize = ss }
        var src = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o2) } ?: return null
        val rot = try {
            ctx.contentResolver.openInputStream(uri)?.use {
                when (android.media.ExifInterface(it).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)) { 6 -> 90f; 3 -> 180f; 8 -> 270f; else -> 0f }
            } ?: 0f
        } catch (_: Exception) { 0f }
        if (rot != 0f) src = Bitmap.createBitmap(src, 0, 0, src.width, src.height, Matrix().apply { postRotate(rot) }, true)
        var side = 1024
        while (side >= 256) {
            val k = minOf(1f, side.toFloat() / maxOf(src.width, src.height))
            val bm = Bitmap.createScaledBitmap(src, (src.width * k).toInt().coerceAtLeast(1), (src.height * k).toInt().coerceAtLeast(1), true)
            var q = 85
            while (q >= 45) {
                val out = ByteArrayOutputStream()
                bm.compress(Bitmap.CompressFormat.JPEG, q, out)
                if (out.size() <= 280_000) return out.toByteArray()
                q -= 10
            }
            side = side * 3 / 4
        }
        return null
    }

    fun send(ctx: Context, to: String, text: String, img: Uri?): Boolean {
        try {
            val num = to.filter { it.isDigit() || it == '+' }
            if (num.length < 5) return false
            val data = ArrayList<ByteArray>()
            if (text.isNotEmpty()) {
                val ct = z("text/plain") + b(0x81, 0xEA)
                data.add(part(b(ct.size) + ct + b(0x8E) + z("text.txt") + b(0xC0) + z("<text>"), text.toByteArray(Charsets.UTF_8)))
            }
            var jpg: ByteArray? = null
            if (img != null) {
                jpg = jpeg(ctx, img) ?: return false
                data.add(part(z("image/jpeg") + b(0x8E) + z("photo.jpg") + b(0xC0) + z("<photo>"), jpg))
            }
            if (data.isEmpty()) return false
            val pdu = ByteArrayOutputStream()
            pdu.write(b(0x8C, 0x80))
            pdu.write(b(0x98)); pdu.write(z("T" + System.currentTimeMillis()))
            pdu.write(b(0x8D, 0x92))
            pdu.write(b(0x89, 0x01, 0x81))
            pdu.write(b(0x97)); pdu.write(z("$num/TYPE=PLMN"))
            pdu.write(b(0x86, 0x81, 0x90, 0x81))
            pdu.write(b(0x84, 0xA3))
            pdu.write(uv(data.size))
            data.forEach { pdu.write(it) }
            val name = "out_" + java.util.UUID.randomUUID() + ".pdu"
            val dir = File(ctx.cacheDir, "mms").apply { mkdirs() }
            File(dir, name).writeBytes(pdu.toByteArray())
            val uri = Uri.parse("content://" + ctx.packageName + ".mmsfile/" + name)
            val fl = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val pi = PendingIntent.getBroadcast(ctx, name.hashCode(), Intent(ctx, MmsSentReceiver::class.java).putExtra("file", name), fl)
            val sm = if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(SmsManager::class.java) else @Suppress("DEPRECATION") SmsManager.getDefault()
            sm.sendMultimediaMessage(ctx, uri, null, null, pi)
            saveSent(ctx, num, text, jpg)
            return true
        } catch (_: Exception) { return false }
    }

    private fun saveSent(ctx: Context, num: String, text: String, jpg: ByteArray?) {
        try {
            val cr = ctx.contentResolver
            val tid = Telephony.Threads.getOrCreateThreadId(ctx, setOf(num))
            val now = System.currentTimeMillis() / 1000
            val v = ContentValues().apply {
                put(Telephony.Mms.THREAD_ID, tid); put(Telephony.Mms.DATE, now); put(Telephony.Mms.DATE_SENT, now)
                put(Telephony.Mms.MESSAGE_BOX, Telephony.Mms.MESSAGE_BOX_SENT)
                put(Telephony.Mms.READ, 1); put(Telephony.Mms.SEEN, 1)
                put(Telephony.Mms.MESSAGE_TYPE, 128); put(Telephony.Mms.MMS_VERSION, 18)
                put(Telephony.Mms.CONTENT_TYPE, "application/vnd.wap.multipart.related")
            }
            val id = (cr.insert(Telephony.Mms.CONTENT_URI, v) ?: return).lastPathSegment ?: return
            if (text.isNotEmpty()) {
                val pv = ContentValues().apply {
                    put(Telephony.Mms.Part.MSG_ID, id); put(Telephony.Mms.Part.CONTENT_TYPE, "text/plain")
                    put(Telephony.Mms.Part.CHARSET, 106); put(Telephony.Mms.Part.TEXT, text)
                }
                cr.insert(Uri.parse("content://mms/$id/part"), pv)
            }
            if (jpg != null) {
                val pv = ContentValues().apply {
                    put(Telephony.Mms.Part.MSG_ID, id); put(Telephony.Mms.Part.CONTENT_TYPE, "image/jpeg")
                    put(Telephony.Mms.Part.NAME, "photo.jpg")
                }
                val pu = cr.insert(Uri.parse("content://mms/$id/part"), pv)
                if (pu != null) cr.openOutputStream(pu)?.use { it.write(jpg) }
            }
            val av = ContentValues().apply {
                put(Telephony.Mms.Addr.ADDRESS, num); put(Telephony.Mms.Addr.TYPE, 151)
                put(Telephony.Mms.Addr.CHARSET, 106); put(Telephony.Mms.Addr.MSG_ID, id)
            }
            cr.insert(Uri.parse("content://mms/$id/addr"), av)
        } catch (_: Exception) {}
    }
}
