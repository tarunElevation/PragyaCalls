package com.pragya.calls

import android.content.Context
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.io.File

private val Gold = Color(0xFFE7C27D)
private val Ink = Color(0xFF0A0D18)
private val Panel = Color(0xFF151A2B)

private val builtIn = listOf(
    "Pragya Keypad" to listOf(84,79,84,79,88,0,0,0),
    "Pragya Village" to listOf(62,66,69,74,0,69,66,62),
    "Pragya Arcade" to listOf(48,55,60,64,67,72,76,79,0,0))

private fun wav(notes: List<Int>): ByteArray {
    val rate = 22050
    val len = rate / 7
    val size = len * notes.size * 8 * 2
    val b = java.nio.ByteBuffer.allocate(44 + size).order(java.nio.ByteOrder.LITTLE_ENDIAN)
    b.put("RIFF".toByteArray()).putInt(36 + size).put("WAVEfmt ".toByteArray()).putInt(16)
    b.putShort(1).putShort(1).putInt(rate).putInt(rate * 2).putShort(2).putShort(16)
    b.put("data".toByteArray()).putInt(size)
    repeat(8) { for (n in notes) for (i in 0 until len) {
        val x = (i * 440.0 * Math.pow(2.0, (n - 69) / 12.0) / rate) % 1.0
        val v = if (n == 0 || i > len * 0.88) 0 else if (x < 0.5) 7000 else -7000
        b.putShort(v.toShort())
    } }
    return b.array()
}

private fun toast(ctx: Context, m: String) = Toast.makeText(ctx, m, Toast.LENGTH_LONG).show()

private fun myDir(ctx: Context) = File(ctx.filesDir, "mytones").apply { mkdirs() }

private fun allTones(ctx: Context): List<Pair<String, File>> {
    val mine = (myDir(ctx).listFiles() ?: emptyArray<File>())
        .sortedBy { if (it.name.startsWith("soulful", true)) "" else it.name.lowercase() }
        .map { it.nameWithoutExtension to it }
    val made = builtIn.map { (n, notes) ->
        val f = File(ctx.cacheDir, "$n.wav")
        if (!f.exists()) f.writeBytes(wav(notes))
        n to f
    }
    return mine + made
}

private fun apply(ctx: Context, f: File) {
    try {
        if (android.os.Build.VERSION.SDK_INT < 29) { toast(ctx, "Android 10+ needed"); return }
        val mime = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.extension.lowercase()) ?: "audio/mpeg"
        val v = android.content.ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, f.name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Ringtones/")
            put(MediaStore.Audio.Media.IS_RINGTONE, 1)
        }
        val uri = ctx.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, v) ?: return
        ctx.contentResolver.openOutputStream(uri)?.use { out -> f.inputStream().use { it.copyTo(out) } }
        toast(ctx, "Saved. Ringtone में ${f.nameWithoutExtension} चुनें")
        ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_SOUND_SETTINGS))
    } catch (e: Exception) { toast(ctx, "Error: ${e.message}") }
}

@Composable
fun RetroToneRow() {
    var open by remember { mutableStateOf(false) }
    SettingRow(Icons.Filled.Notifications, Color(0xFFB8893E), "Ringtones", "Premium collection", onClick = { open = true })
    if (open) Dialog(onDismissRequest = { open = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        ToneScreen { open = false }
    }
}

@Composable
private fun ToneScreen(close: () -> Unit) {
    val ctx = LocalContext.current
    var list by remember { mutableStateOf(allTones(ctx)) }
    var sel by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(false) }
    val player = remember { android.media.MediaPlayer() }
    DisposableEffect(Unit) { onDispose { player.release() } }
    fun stop() { player.reset(); playing = false }
    fun play() {
        try {
            player.reset(); player.setDataSource(list[sel].second.path); player.prepare(); player.start()
            player.setOnCompletionListener { playing = false }
            playing = true
        } catch (e: Exception) { toast(ctx, "Error: ${e.message}") }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        uris.forEach { u ->
            try {
                val name = ctx.contentResolver.query(u, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "My tone.mp3"
                ctx.contentResolver.openInputStream(u)!!.use { i -> File(myDir(ctx), name.replace("/", "_")).outputStream().use { i.copyTo(it) } }
            } catch (e: Exception) { toast(ctx, "Error: ${e.message}") }
        }
        list = allTones(ctx); sel = 0
    }
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF1B2140), Ink))).systemBarsPadding().padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("‹", color = Gold, fontSize = 34.sp, modifier = Modifier.clickable { close() }.padding(end = 14.dp))
            Text("Ringtones", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("+ Add", color = Gold, fontSize = 15.sp, modifier = Modifier.clip(CircleShape).border(1.dp, Gold, CircleShape).clickable { stop(); pick.launch("audio/*") }.padding(horizontal = 14.dp, vertical = 8.dp))
        }
        Column(Modifier.fillMaxWidth().padding(vertical = 18.dp).background(Panel, RoundedCornerShape(28.dp)).border(1.dp, Gold.copy(alpha = 0.45f), RoundedCornerShape(28.dp)).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(84.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Gold, Color(0xFFB8893E)))).clickable { if (playing) stop() else play() }, contentAlignment = Alignment.Center) {
                Text(if (playing) "■" else "▶", color = Ink, fontSize = 32.sp)
            }
            Text(list[sel].first, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.padding(top = 12.dp))
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            list.forEachIndexed { i, t ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(16.dp)).background(if (i == sel) Color(0xFF252B45) else Color.Transparent).clickable { sel = i; play() }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("♪", color = Gold, fontSize = 20.sp, modifier = Modifier.padding(end = 14.dp))
                    Text(t.first, color = Color.White, fontSize = 16.sp, maxLines = 1, modifier = Modifier.weight(1f))
                    if (i == sel) Text("✓", color = Gold, fontSize = 18.sp)
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(54.dp).clip(CircleShape).background(Gold).clickable { stop(); apply(ctx, list[sel].second) }, contentAlignment = Alignment.Center) {
            Text("Ringtone लगाएँ", color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
    }
}
