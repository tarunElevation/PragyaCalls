package com.pragya.calls

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import android.provider.MediaStore

private val tones = listOf(
    "Pragya Keypad" to listOf(72,76,79,76,81,79,0,72),
    "Pragya Village" to listOf(67,69,74,0,72,69,67,0),
    "Pragya Arcade" to listOf(60,64,67,72,71,67,74,0))

private fun wav(notes: List<Int>): ByteArray {
    val rate = 22050
    val len = rate / 7
    val size = len * notes.size * 8 * 2
    val b = java.nio.ByteBuffer.allocate(44 + size).order(java.nio.ByteOrder.LITTLE_ENDIAN)
    b.put("RIFF".toByteArray()).putInt(36 + size).put("WAVEfmt ".toByteArray()).putInt(16)
    b.putShort(1).putShort(1).putInt(rate).putInt(rate * 2).putShort(2).putShort(16)
    b.put("data".toByteArray()).putInt(size)
    repeat(8) { for (n in notes) for (i in 0 until len) {
        val f = 440.0 * Math.pow(2.0, (n - 69) / 12.0)
        val v = if (n == 0 || i > len * 0.88) 0 else if ((i * f / rate) % 1.0 < 0.5) 7000 else -7000
        b.putShort(v.toShort())
    } }
    return b.array()
}

private fun saveTone(ctx: android.content.Context, name: String, notes: List<Int>) {
    try {
        if (android.os.Build.VERSION.SDK_INT < 29) return
        val v = android.content.ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "$name.wav")
            put(MediaStore.MediaColumns.MIME_TYPE, "audio/x-wav")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Ringtones/")
            put(MediaStore.Audio.Media.IS_RINGTONE, 1)
        }
        val uri = ctx.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, v) ?: return
        ctx.contentResolver.openOutputStream(uri)?.use { it.write(wav(notes)) }
        android.widget.Toast.makeText(ctx, "Saved. Choose $name in Ringtone settings", android.widget.Toast.LENGTH_LONG).show()
        ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_SOUND_SETTINGS))
    } catch (e: Exception) {
        android.widget.Toast.makeText(ctx, "Error: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
    }
}

@Composable
fun RetroToneRow() {
    val ctx = LocalContext.current
    var open by remember { mutableStateOf(false) }
    SettingRow(Icons.Filled.Notifications, Color(0xFF1FA855), "Retro ringtones", "3 tones", onClick = { open = true })
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        title = { Text("Retro ringtones") },
        text = { Column { tones.forEach { (n, notes) ->
            Text(n, Modifier.fillMaxWidth().clickable { open = false; saveTone(ctx, n, notes) }.padding(14.dp))
        } } },
        confirmButton = { TextButton(onClick = { open = false }) { Text("Close") } }
    )
}
