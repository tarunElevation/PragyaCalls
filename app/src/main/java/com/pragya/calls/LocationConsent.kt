package com.pragya.calls

import android.content.Context
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

object LocationConsent {
    private fun prefs(c: Context) = c.getSharedPreferences("pragya_settings", 0)
    fun shown(c: Context) = prefs(c).getBoolean("loc_consent_shown", false)
    fun enabled(c: Context) = prefs(c).getBoolean("share_location", false)
    fun markShown(c: Context) = prefs(c).edit().putBoolean("loc_consent_shown", true).apply()
    fun setEnabled(c: Context, v: Boolean) = prefs(c).edit().putBoolean("share_location", v).apply()
}

@Composable
fun LocationConsentDialog() {
    val ctx = LocalContext.current
    var show by remember { mutableStateOf(!LocationConsent.shown(ctx)) }
    if (!show) return
    AlertDialog(
        onDismissRequest = { },
        title = { Text("कॉल पर लोकेशन") },
        text = { Text("कॉल करने पर आपकी लोकेशन उस व्यक्ति को दिखेगी जिसके फ़ोन में Pragya Calls है। आप इसे Settings में कभी भी बंद कर सकते हैं।") },
        confirmButton = {
            TextButton(onClick = {
                LocationConsent.markShown(ctx)
                LocationConsent.setEnabled(ctx, true)
                show = false
            }) { Text("मंज़ूर है") }
        },
        dismissButton = {
            TextButton(onClick = {
                LocationConsent.markShown(ctx)
                LocationConsent.setEnabled(ctx, false)
                show = false
            }) { Text("अभी नहीं") }
        }
    )
}
