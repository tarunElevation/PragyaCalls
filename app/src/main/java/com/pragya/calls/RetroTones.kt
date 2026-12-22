package com.pragya.calls

import android.content.Context
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private class Tone(val name: String, val notes: List<Int>, val ms: Int, val wave: Int, val color: Long)

private val tones = listOf(
    Tone("Pragya Soulful", listOf(69,72,76,74,0,72,71,69,64,0), 320, 1, 0xFF6A5AE0),
    Tone("Pragya Keypad", listOf(84,79,84,79,88,0,0,0), 90, 0, 0xFF0A84FF),
    Tone("Pragya Village", listOf(62,66,69,74,0,69,66,62), 220, 2, 0xFF1FA855),
    Tone("Pragya Bell", listOf(88,0,83,0,80,0,0,0), 250, 1, 0xFFE8890C),
    Tone("Pragya Arcade", listOf(48,55,60,64,67,72,76,79,0,0), 60, 0, 0xFFD6336C))

private fun wav(t: Tone): ByteArray {
    val rate = 22050
    val len = rate * t.ms / 1000
    val loops = maxOf(1, 12000 / (t.ms * t.notes.size))
    val size = len * t.notes.size * loops * 2
    val b = java.nio.ByteBuffer.allocate(44 + size).order(java.nio.ByteOrder.LITTLE_ENDIAN)
    b.put("RIFF".toByteArray()).putInt(36 + size).put("WAVEfmt ".toByteArray()).putInt(16)
    b.putShort(1).putShort(1).putInt(rate).putInt(rate * 2).putShort(2).putShort(16)
    b.put("data".toByteArray()).putInt(size)
    repeat(loops) { for (n in t.notes) for (i in 0 until len) {
        val x = (i * 440.0 * Math.pow(2.0, (n - 69) / 12.0) / rate) % 1.0
        val s = when (t.wave) {
            0 -> if (x < 0.5) 0.5 else -0.5
            1 -> Math.sin(2 * Math.PI * x) * (1.0 - i.toDouble() / len)
            else -> 4 * Math.abs(x - 0.5) - 1
        }
        val fade = minOf(1.0, i / 200.0, (len - i) / 200.0)
        b.putShort(if (n == 0) 0.toShort() else (s * fade * 14000).toInt().toShort())
    } }
    return b.array()
}

private fun toast(ctx: Context, m: String) = Toast.makeText(ctx, m, Toast.LENGTH_LONG).show()

private fun save(ctx: Context, name: String, mime: String, data: () -> ByteArray) {
    try {
        if (android.os.Build.VERSION.SDK_INT < 29) { toast(ctx, "Android 10+ needed"); return }
        val v = android.content.ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Ringtones/")
            put(MediaStore.Audio.Media.IS_RINGTONE, 1)
        }
        val uri = ctx.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, v) ?: return
        ctx.contentResolver.openOutputStream(uri)?.use { it.write(data()) }
        toast(ctx, "Saved. Now choose it under Ringtone")
        ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_SOUND_SETTINGS))
    } catch (e: Exception) { toast(ctx, "Error: ${e.message}") }
}

@Composable
fun RetroToneRow() {
    val ctx = LocalContext.current
    var open by remember { mutableStateOf(false) }
    val player = remember { android.media.MediaPlayer() }
    DisposableEffect(Unit) { onDispose { player.release() } }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u ->
        if (u != null) try {
            val name = ctx.contentResolver.query(u, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "My tone"
            val bytes = ctx.contentResolver.openInputStream(u)!!.use { it.readBytes() }
            save(ctx, name, ctx.contentResolver.getType(u) ?: "audio/mpeg") { bytes }
        } catch (e: Exception) { toast(ctx, "Error: ${e.message}") }
    }
    fun play(t: Tone) {
        try {
            val f = java.io.File(ctx.cacheDir, "preview.wav")
            f.writeBytes(wav(t))
            player.reset(); player.setDataSource(f.path); player.prepare(); player.start()
        } catch (e: Exception) { toast(ctx, "Error: ${e.message}") }
    }
    fun close() { player.reset(); open = false }
    SettingRow(Icons.Filled.Notifications, Color(0xFF6A5AE0), "Ringtones", "Retro style", onClick = { open = true })
    if (open) AlertDialog(
        onDismissRequest = { close() },
        title = { Text("🎵 Ringtones") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                tones.forEach { t ->
                    val c = Color(t.color)
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 5.dp)
                            .background(Brush.horizontalGradient(listOf(c, c.copy(alpha = 0.6f))), RoundedCornerShape(18.dp))
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { play(t) }) { Text("▶", color = Color.White, fontSize = 20.sp) }
                        Text(t.name, Modifier.weight(1f), color = Color.White, fontSize = 15.sp)
                        TextButton(onClick = { close(); save(ctx, t.name + ".wav", "audio/x-wav") { wav(t) } }) { Text("Use", color = Color.White) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { player.reset(); pick.launch("audio/*") }) { Text("＋ अपनी file जोड़ें") } },
        dismissButton = { TextButton(onClick = { close() }) { Text("Close") } }
    )
}
