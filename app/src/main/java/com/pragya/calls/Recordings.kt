package com.pragya.calls

import android.content.Context
import android.media.MediaPlayer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
        val p = f.name.removeSuffix(".m4a").split("_")
        p.size >= 3 && p[0] == "rec" && numKey(p[1]) == k
    }.sortedByDescending { it.lastModified() }
}

private fun timeOf(f: File): Long =
    f.name.removeSuffix(".m4a").substringAfterLast("_").toLongOrNull() ?: f.lastModified()

@Composable
fun RecordingsDialog(number: String, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val files = remember(number) { recordingsFor(ctx, number) }
    var playing by remember { mutableStateOf<String?>(null) }
    var paused by remember { mutableStateOf(false) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    val fmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }

    fun stopPlay() {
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
            p.setDataSource(f.absolutePath)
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
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        title = { Text("Recordings") },
        text = {
            if (files.isEmpty()) {
                Text("No recordings yet")
            } else {
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(files) { f ->
                        Row(
                            Modifier.fillMaxWidth().clickable { toggle(f) }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(if (playing == f.name && !paused) "⏸" else "▶", fontSize = 22.sp)
                            Spacer(Modifier.width(12.dp))
                            Text(fmt.format(Date(timeOf(f))), fontSize = 14.sp)
                        }
                    }
                }
            }
        }
    )
}
