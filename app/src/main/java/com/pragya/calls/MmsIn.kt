package com.pragya.calls

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.Telephony
import android.telephony.SmsManager
import java.io.File

class MmsFileProvider : ContentProvider() {
    override fun onCreate() = true
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        val name = File(uri.lastPathSegment ?: return null).name
        val f = File(File(context!!.cacheDir, "mms"), name)
        f.parentFile?.mkdirs()
        val m = if (mode.contains("w")) ParcelFileDescriptor.MODE_WRITE_ONLY or ParcelFileDescriptor.MODE_CREATE or ParcelFileDescriptor.MODE_TRUNCATE
                else ParcelFileDescriptor.MODE_READ_ONLY
        return ParcelFileDescriptor.open(f, m)
    }
    override fun query(u: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor? = null
    override fun getType(u: Uri): String? = null
    override fun insert(u: Uri, v: ContentValues?): Uri? = null
    override fun delete(u: Uri, s: String?, a: Array<out String>?) = 0
    override fun update(u: Uri, v: ContentValues?, s: String?, a: Array<out String>?) = 0
}

class MmsDownloadedReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val rc = resultCode
        val pending = goAsync()
        Thread {
            try { MmsIn.onDownloaded(ctx, intent, rc) } catch (_: Exception) {}
            pending.finish()
        }.start()
    }
}

object MmsIn {
    @Suppress("DEPRECATION")
    private fun sm(ctx: Context, sub: Int): SmsManager {
        val base = if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(SmsManager::class.java) else SmsManager.getDefault()
        if (sub < 0) return base
        return if (Build.VERSION.SDK_INT >= 31) base.createForSubscriptionId(sub) else SmsManager.getSmsManagerForSubscriptionId(sub)
    }

    fun onPush(ctx: Context, intent: Intent) {
        try {
            val pdu = intent.getByteArrayExtra("data") ?: return
            if (pdu.size < 3 || pdu[0] != 0x8C.toByte() || pdu[1] != 0x82.toByte()) return
            val url = MmsPdu.contentLocation(pdu) ?: return
            val sub = intent.getIntExtra("android.telephony.extra.SUBSCRIPTION_INDEX", intent.getIntExtra("subscription", -1))
            val name = "in_" + java.util.UUID.randomUUID() + ".pdu"
            val uri = Uri.parse("content://" + ctx.packageName + ".mmsfile/" + name)
            val di = Intent(ctx, MmsDownloadedReceiver::class.java).putExtra("file", name)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val pi = PendingIntent.getBroadcast(ctx, name.hashCode(), di, flags)
            sm(ctx, sub).downloadMultimediaMessage(ctx, url, uri, null, pi)
        } catch (_: Exception) {
            SmsNotify.show(ctx, "MMS", L("MMS could not be downloaded"), true)
        }
    }

    fun onDownloaded(ctx: Context, intent: Intent, rc: Int) {
        val name = intent.getStringExtra("file") ?: return
        val f = File(File(ctx.cacheDir, "mms"), name)
        try {
            if (rc != android.app.Activity.RESULT_OK || !f.exists() || f.length() == 0L) {
                SmsNotify.show(ctx, "MMS", L("MMS could not be downloaded"), true); return
            }
            val m = MmsPdu.parse(f.readBytes())
            if (m == null) { SmsNotify.show(ctx, "MMS", L("MMS could not be read"), true); return }
            save(ctx, m)
            val txt = m.parts.filter { it.type.startsWith("text/plain") }.joinToString("\n") { MmsPdu.text(it) }
            val img = m.parts.any { it.type.startsWith("image/") }
            val show = listOf(if (img) "📷 " + L("Photo") else "", txt).filter { it.isNotBlank() }.joinToString(" ")
            SmsNotify.show(ctx, m.from.ifEmpty { "MMS" }, show.ifEmpty { "MMS" }, true)
        } finally { f.delete() }
    }

    private fun save(ctx: Context, m: MmsMsg) {
        val cr = ctx.contentResolver
        val own = setOf(Profile.phone(ctx), MyPhoto.verifiedNum(ctx)).map { MyPhoto.num10(it) }.filter { it.length == 10 }.toSet()
        val others = if (m.to.size <= 1) emptyList() else m.to.filter { MyPhoto.num10(it) !in own }
        val thread = (listOf(m.from) + others).filter { it.isNotBlank() }.toSet()
        val tid = try { Telephony.Threads.getOrCreateThreadId(ctx, thread) } catch (_: Exception) { 0L }
        val v = ContentValues().apply {
            put(Telephony.Mms.THREAD_ID, tid)
            put(Telephony.Mms.DATE, m.date / 1000); put(Telephony.Mms.DATE_SENT, m.date / 1000)
            put(Telephony.Mms.MESSAGE_BOX, Telephony.Mms.MESSAGE_BOX_INBOX)
            put(Telephony.Mms.READ, 0); put(Telephony.Mms.SEEN, 0)
            put(Telephony.Mms.MESSAGE_TYPE, 132); put(Telephony.Mms.MMS_VERSION, 18)
            put(Telephony.Mms.CONTENT_TYPE, "application/vnd.wap.multipart.related")
            if (m.subject.isNotEmpty()) put(Telephony.Mms.SUBJECT, m.subject)
        }
        val mu = cr.insert(Telephony.Mms.CONTENT_URI, v) ?: return
        val id = mu.lastPathSegment ?: return
        for (p in m.parts) {
            try {
                val pv = ContentValues().apply {
                    put(Telephony.Mms.Part.MSG_ID, id); put(Telephony.Mms.Part.CONTENT_TYPE, p.type); put(Telephony.Mms.Part.CHARSET, p.charset)
                    if (p.type.startsWith("text/plain")) put(Telephony.Mms.Part.TEXT, MmsPdu.text(p))
                }
                val pu = cr.insert(Uri.parse("content://mms/$id/part"), pv) ?: continue
                if (!p.type.startsWith("text/")) cr.openOutputStream(pu)?.use { it.write(p.data) }
            } catch (_: Exception) {}
        }
        for (a in (listOf(m.from) + m.to).filter { it.isNotBlank() }.toSet()) {
            try {
                val av = ContentValues().apply {
                    put(Telephony.Mms.Addr.ADDRESS, a); put(Telephony.Mms.Addr.TYPE, if (a == m.from) 137 else 151)
                    put(Telephony.Mms.Addr.CHARSET, 106); put(Telephony.Mms.Addr.MSG_ID, id)
                }
                cr.insert(Uri.parse("content://mms/$id/addr"), av)
            } catch (_: Exception) {}
        }
    }
}
