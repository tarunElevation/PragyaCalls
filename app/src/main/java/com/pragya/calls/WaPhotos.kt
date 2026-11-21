package com.pragya.calls

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.provider.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import java.io.File

fun loadWaPhoto(ctx: Context, id: Long): Bitmap? {
    if (id == 0L) return null
    return try {
        val f = File(File(ctx.filesDir, "wa_photos"), "$id.png")
        if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
    } catch (e: Exception) {
        null
    }
}

@Composable
fun WaAccessPrompt() {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("pragya_social", Context.MODE_PRIVATE) }
    var show by remember {
        mutableStateOf(
            !prefs.getBoolean("wa_asked", false) &&
                !NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)
        )
    }
    if (show) {
        AlertDialog(
            onDismissRequest = {
                prefs.edit().putBoolean("wa_asked", true).apply()
                show = false
            },
            title = { Text("WhatsApp फ़ोटो") },
            text = {
                Text("कॉन्टैक्ट की WhatsApp फ़ोटो दिखाने के लिए Notification access चाहिए। अगली स्क्रीन में PragyaCalls को ON कर दीजिए।")
            },
            confirmButton = {
                TextButton(onClick = {
                    prefs.edit().putBoolean("wa_asked", true).apply()
                    show = false
                    try {
                        ctx.startActivity(
                            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    } catch (e: Exception) {
                    }
                }) { Text("Allow") }
            },
            dismissButton = {
                TextButton(onClick = {
                    prefs.edit().putBoolean("wa_asked", true).apply()
                    show = false
                }) { Text("बाद में") }
            }
        )
    }
}
// ENDB
