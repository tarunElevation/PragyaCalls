package com.pragya.calls

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.provider.ContactsContract
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.io.File
import java.io.FileOutputStream

class WaPhotoService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        try {
            if (sbn == null) return
            val pkg = sbn.packageName
            if (pkg != "com.whatsapp" && pkg != "com.whatsapp.w4b") return
            val n = sbn.notification ?: return
            val ex = n.extras ?: return
            if (ex.getBoolean("android.isGroupConversation", false)) return
            val title = ex.getCharSequence("android.title")?.toString()?.trim() ?: return
            if (title.isEmpty() || title == "WhatsApp") return
            val icon = n.getLargeIcon() ?: return
            val d = icon.loadDrawable(this) ?: return
            val bmp = toBmp(d) ?: return
            val id = findId(title)
            if (id != null) { save(id, bmp); return }
            val num = numFrom(title, n.shortcutId, sbn.tag) ?: return
            saveNum(num, bmp)
        } catch (e: Exception) {
        }
    }

    private fun toBmp(d: Drawable): Bitmap? {
        if (d is BitmapDrawable && d.bitmap != null) return d.bitmap
        val w = d.intrinsicWidth.coerceIn(1, 256)
        val h = d.intrinsicHeight.coerceIn(1, 256)
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        d.setBounds(0, 0, w, h)
        d.draw(c)
        return b
    }

    private fun findId(title: String): Long? {
        val isNum = title.count { it.isDigit() } >= 7 && title.all { it.isDigit() || it in "+ -()" }
        if (isNum) {
            val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(title))
            contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup._ID), null, null, null)?.use {
                if (it.moveToFirst()) return it.getLong(0)
            }
            return null
        }
        contentResolver.query(
            ContactsContract.Contacts.CONTENT_URI,
            arrayOf(ContactsContract.Contacts._ID),
            ContactsContract.Contacts.DISPLAY_NAME + " = ?",
            arrayOf(title),
            null
        )?.use {
            if (it.moveToFirst()) return it.getLong(0)
        }
        return null
    }

    private fun numFrom(title: String, shortcut: String?, tag: String?): String? {
        for (s in listOf(shortcut, tag)) {
            val m = s?.let { Regex("^(\\d{10,15})@s\\.whatsapp\\.net").find(it) }
            if (m != null) return m.groupValues[1].takeLast(10)
        }
        val isNum = title.count { it.isDigit() } >= 10 && title.all { it.isDigit() || it in "+ -()" }
        return if (isNum) title.filter { it.isDigit() }.takeLast(10) else null
    }

    private fun saveNum(num: String, b: Bitmap) {
        val dir = File(filesDir, "wa_photos_num")
        dir.mkdirs()
        FileOutputStream(File(dir, "$num.png")).use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun save(id: Long, b: Bitmap) {
        val dir = File(filesDir, "wa_photos")
        dir.mkdirs()
        FileOutputStream(File(dir, "$id.png")).use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
fun loadWaPhotoNum(ctx: android.content.Context, number: String): Bitmap? {
    val d = number.filter { it.isDigit() }.takeLast(10)
    if (d.length < 10) return null
    val f = File(File(ctx.filesDir, "wa_photos_num"), "$d.png")
    return try { if (f.exists()) android.graphics.BitmapFactory.decodeFile(f.path) else null } catch (_: Exception) { null }
}
// ENDA
