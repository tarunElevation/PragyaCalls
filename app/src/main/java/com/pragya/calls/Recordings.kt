package com.pragya.calls

import android.content.Context
import android.media.MediaPlayer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

var recFile: File? = null
var recCtx: Context? = null

private fun numKey(n: String): String = n.filter { it.isDigit() }.takeLast(10)

fun recNumber(): String {
    val n = try { CallState.call.value?.details?.handle?.schemeSpecificPart } catch (e: Exception) { null }
    return (n ?: "").filter { it.isDigit() }.ifEmpty { "x" }
}

fun recordingsFor(ctx: Context, number: String): List<File> {
    val k = numKey(number)
    if (k.isEmpty()) return emptyList()
    val files = File(ctx.getExternalFilesDir(null), "PragyaRecordings").listFiles() ?: return emptyList()
    return files.filter { f ->
        val p = f.name.removeSuffix(".enc").removeSuffix(".m4a").split("_")
        p.size >= 3 && p[0] == "rec" && numKey(p[1]) == k
    }.sortedByDescending { it.lastModified() }
}

private fun timeOf(f: File): Long =
    f.name.removeSuffix(".enc").removeSuffix(".m4a").substringAfterLast("_").toLongOrNull() ?: f.lastModified()

fun exportRecording() {
    val f = recFile ?: return
    val c = recCtx ?: return
    recFile = null
    try {
        if (f.length() < 1024) { f.delete(); return }
        RecCrypto.encryptFile(f)
        return
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            val v = android.content.ContentValues()
            v.put(android.provider.MediaStore.Audio.Media.DISPLAY_NAME, f.name)
            v.put(android.provider.MediaStore.Audio.Media.MIME_TYPE, "audio/mp4")
            v.put(android.provider.MediaStore.Audio.Media.RELATIVE_PATH, "Music/PragyaCalls")
            val uri = c.contentResolver.insert(android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, v) ?: return
            c.contentResolver.openOutputStream(uri)?.use { out -> f.inputStream().use { it.copyTo(out) } }
        }
    } catch (e: Exception) { }
}

@Composable
fun RecordingsDialog(number: String, title: String, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val files = remember(number) { recordingsFor(ctx, number) }
    var playing by remember { mutableStateOf<String?>(null) }
    var paused by remember { mutableStateOf(false) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    val fmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }

    fun stopPlay() {
        RecCrypto.clearCache(ctx)
        try { player?.stop() } catch (e: Exception) { }
        try { player?.release() } catch (e: Exception) { }
        player = null
        playing = null
        paused = false
    }

    fun toggle(f: File) {
        if (playing == f.name) {
            val p = player
            if (p != null) {
                if (p.isPlaying) { p.pause(); paused = true } else { p.start(); paused = false }
            }
            return
        }
        stopPlay()
        try {
            val p = MediaPlayer()
            val src = if (RecCrypto.isEnc(f)) (RecCrypto.decryptToCache(ctx, f) ?: throw Exception("decrypt")) else f
            p.setDataSource(src.absolutePath)
            p.prepare()
            p.setOnCompletionListener { stopPlay() }
            p.start()
            player = p
            playing = f.name
            paused = false
        } catch (e: Exception) {
            android.widget.Toast.makeText(ctx, "Cannot play this recording", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    DisposableEffect(Unit) { onDispose { stopPlay() } }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text(L("Close")) } },
        title = { Text(L("Recordings")) },
        text = {
            if (files.isEmpty()) {
                Text(L("No recordings yet"))
            } else {
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(files) { f ->
                        Card(Modifier.fillMaxWidth().padding(vertical = 5.dp).clickable { toggle(f) }) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(if (playing == f.name && !paused) "⏸" else "▶", fontSize = 24.sp)
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                                    Text(fmt.format(Date(timeOf(f))), fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    )
}
