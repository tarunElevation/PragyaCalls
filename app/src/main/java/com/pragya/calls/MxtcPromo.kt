package com.pragya.calls

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext

fun openMxtc(ctx: Context) {
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/tarunElevation/TCPlayer/releases/latest")))
    } catch (_: Exception) {}
}

@Composable
fun MxtcPromo() {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("pragya_settings", 0) }
    var show by remember {
        val installed = ctx.packageManager.getLaunchIntentForPackage("com.tarunchauhan.tcplayer") != null
        mutableStateOf(!installed && !prefs.getBoolean("mxtc_asked", false))
    }
    if (!show) return
    fun done() { prefs.edit().putBoolean("mxtc_asked", true).apply(); show = false }
    AlertDialog(
        onDismissRequest = { done() },
        title = { Text(L("Get MXTc Video Player?")) },
        text = { Text(L("Optional app from the same developer. It opens the download page; you choose whether to install.")) },
        confirmButton = { TextButton(onClick = { done(); openMxtc(ctx) }) { Text(L("Get")) } },
        dismissButton = { TextButton(onClick = { done() }) { Text(L("Not now")) } }
    )
}
