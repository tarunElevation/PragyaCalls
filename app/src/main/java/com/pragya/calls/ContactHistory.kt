package com.pragya.calls

import android.content.Context
import android.provider.CallLog.Calls

fun showContactHistory(ctx: Context, name: String, numbers: List<String>) {
    fun key(n: String) = n.filter { it.isDigit() }.takeLast(10)
    val keys = numbers.map { key(it) }.filter { it.isNotEmpty() }.toSet()
    var count = 0
    var total = 0L
    val last = StringBuilder()
    val msg = try {
        ctx.contentResolver.query(Calls.CONTENT_URI, arrayOf(Calls.NUMBER, Calls.DURATION, Calls.DATE), null, null, Calls.DATE + " DESC")?.use {
            while (it.moveToNext()) {
                if (key(it.getString(0) ?: "") !in keys) continue
                count++
                total += it.getLong(1)
                if (count <= 5) last.append("\n").append(java.text.DateFormat.getDateTimeInstance().format(java.util.Date(it.getLong(2))))
            }
        }
        "Calls: " + count + "\nTalk time: " + android.text.format.DateUtils.formatElapsedTime(total) + "\n" + last
    } catch (e: Exception) { "Call log permission needed" }
    android.app.AlertDialog.Builder(ctx).setTitle(name).setMessage(msg).setPositiveButton("OK", null).show()
}
