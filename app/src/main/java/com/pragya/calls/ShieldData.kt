package com.pragya.calls

import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File

private val APP_PREFS = listOf(
    "pragya", "pragya_notes", "pragya_protection", "pragya_settings",
    "pragya_social", "pragya_spam", "profile"
)

private fun markNotSpam(ctx: Context, raw: String): String {
    val k = shieldKey(raw)
    if (k.length < 7) return "Enter a valid number"
    val p = ctx.getSharedPreferences("pragya_protection", Context.MODE_PRIVATE)
    val sp = ctx.getSharedPreferences("pragya_spam", Context.MODE_PRIVATE)
    val spam = (sp.getStringSet("nums", emptySet()) ?: emptySet()).filter { shieldKey(it) != k }.toSet()
    val block = (p.getStringSet("manual_block_list", emptySet()) ?: emptySet()).filter { shieldKey(it) != k }.toSet()
    var white = p.getStringSet("whitelist_numbers", emptySet()) ?: emptySet()
    if (white.none { shieldKey(it) == k }) white = white + raw.trim()
    sp.edit().putStringSet("nums", spam).apply()
    p.edit().putStringSet("manual_block_list", block).putStringSet("whitelist_numbers", white).apply()
    return "Done. This number will ring from now on."
}

private fun wipeAppData(ctx: Context) {
    try {
        File(ctx.getExternalFilesDir(null), "PragyaRecordings").listFiles()?.forEach { it.delete() }
    } catch (e: Exception) { }
    try {
        File(ctx.filesDir, "wa_photos").deleteRecursively(); File(ctx.filesDir, "wa_photos_num").deleteRecursively(); File(ctx.filesDir, "pragya_photos").deleteRecursively()
        ctx.filesDir.listFiles()?.filter { it.name.startsWith("ccphoto_") }?.forEach { it.delete() }
    } catch (e: Exception) { }
    try {
        if (Build.VERSION.SDK_INT >= 29) {
            ctx.contentResolver.delete(
                android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                "relative_path LIKE ?", arrayOf("Music/PragyaCalls%")
            )
        }
    } catch (e: Exception) { }
    APP_PREFS.forEach { n ->
        try { ctx.getSharedPreferences(n, Context.MODE_PRIVATE).edit().clear().commit() } catch (e: Exception) { }
    }
}

private fun findActivity(c: Context): android.app.Activity? {
    var x: Context? = c
    while (x is ContextWrapper) {
        if (x is android.app.Activity) return x
        x = x.baseContext
    }
    return null
}

@Composable
fun ShieldDataCard() {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var num by remember { mutableStateOf("") }
    var askDelete by remember { mutableStateOf(false) }

    if (askDelete) {
        AlertDialog(
            onDismissRequest = { askDelete = false },
            title = { Text(L("Delete all app data?")) },
            text = {
                Text(L("This removes everything PragyaCalls saved on this phone: block list, whitelist, spam reports, notes, recordings, photos and settings. Your phone contacts and call log are not touched. This cannot be undone."))
            },
            confirmButton = {
                TextButton(onClick = {
                    askDelete = false
                    wipeAppData(ctx)
                    Toast.makeText(ctx, "App data deleted", Toast.LENGTH_LONG).show()
                    findActivity(ctx)?.finishAffinity()
                }) { Text(L("Delete everything"), color = cs.error) }
            },
            dismissButton = { TextButton(onClick = { askDelete = false }) { Text(L("Cancel")) } }
        )
    }

    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("\u2705 " + L("Not spam"), fontWeight = FontWeight.Bold, fontSize = 16.sp)
        OutlinedTextField(
            value = num, onValueChange = { num = it.take(24) },
            modifier = Modifier.fillMaxWidth(), singleLine = true,
            label = { Text(L("Phone number")) }, shape = RoundedCornerShape(16.dp)
        )
        Button(
            onClick = {
                val msg = markNotSpam(ctx, num)
                if (msg.startsWith("Done")) num = ""
                Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
            },
            enabled = num.filter { it.isDigit() }.length >= 7,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) { Text(L("Allow this number")) }
        HorizontalDivider(Modifier.padding(vertical = 6.dp))
        Text("\uD83D\uDDD1\uFE0F " + L("Delete my data"), fontWeight = FontWeight.Bold, fontSize = 16.sp)
        OutlinedButton(
            onClick = { askDelete = true },
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) { Text(L("Delete all app data"), color = cs.error) }
    }
}
