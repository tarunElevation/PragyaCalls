package com.pragya.calls

import android.content.Context
import android.content.Intent
import android.provider.CalendarContract as Cal
import android.widget.Toast
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import java.util.Calendar

private fun addEvent(ctx: Context, title: String, start: Long, yearly: Boolean) {
    val i = Intent(Intent.ACTION_INSERT).setData(Cal.Events.CONTENT_URI)
        .putExtra(Cal.Events.TITLE, title)
        .putExtra(Cal.EXTRA_EVENT_BEGIN_TIME, start)
        .putExtra(Cal.EXTRA_EVENT_END_TIME, start + if (yearly) 86400000L else 900000L)
    if (yearly) i.putExtra(Cal.EXTRA_EVENT_ALL_DAY, true).putExtra(Cal.Events.RRULE, "FREQ=YEARLY")
    try { ctx.startActivity(i) } catch (e: Exception) { Toast.makeText(ctx, "No calendar app", Toast.LENGTH_SHORT).show() }
}

@Composable
fun ContactMoreItems(name: String, numbers: List<String>, close: () -> Unit) {
    val ctx = LocalContext.current
    DropdownMenuItem(text = { Text(L("Email")) }, onClick = {
        close()
        val email = numbers.asSequence().flatMap { Util.lookupEmailsForNumber(ctx, it).asSequence() }.firstOrNull()
        if (email.isNullOrBlank()) {
            Toast.makeText(ctx, L("No email is saved for this contact"), Toast.LENGTH_SHORT).show()
        } else {
            try { ctx.startActivity(Intent(Intent.ACTION_SENDTO, android.net.Uri.parse("mailto:" + android.net.Uri.encode(email)))) }
            catch (_: Exception) { Toast.makeText(ctx, L("No email app found"), Toast.LENGTH_SHORT).show() }
        }
    })
    DropdownMenuItem(text = { Text(L("Call history")) }, onClick = { close(); showContactHistory(ctx, name, numbers) })
    DropdownMenuItem(text = { Text(L("Remind me to call")) }, onClick = {
        close(); addEvent(ctx, "Call " + name, System.currentTimeMillis() + 3600000L, false)
    })
    DropdownMenuItem(text = { Text(L("Birthday reminder")) }, onClick = {
        close()
        val now = Calendar.getInstance()
        android.app.DatePickerDialog(ctx, { _, y, m, d ->
            val day = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
            day.clear()
            day.set(y, m, d)
            addEvent(ctx, "Birthday: " + name, day.timeInMillis, true)
        }, now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH)).show()
    })
}
