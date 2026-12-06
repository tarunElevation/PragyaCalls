package com.pragya.calls

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

fun dayLabel(t: Long, fmt: SimpleDateFormat): String {
    val now = Calendar.getInstance()
    val c = Calendar.getInstance().apply { timeInMillis = t }
    val tm = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(t))
    val same = now.get(Calendar.YEAR) == c.get(Calendar.YEAR)
    val diff = now.get(Calendar.DAY_OF_YEAR) - c.get(Calendar.DAY_OF_YEAR)
    return when {
        same && diff == 0 -> "Today, $tm"
        same && diff == 1 -> "Yesterday, $tm"
        else -> fmt.format(Date(t))
    }
}
