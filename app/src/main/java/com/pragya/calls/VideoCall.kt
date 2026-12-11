package com.pragya.calls

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import java.util.UUID

object VideoCall {
    fun newLink() = "https://meet.jit.si/PragyaCalls-" +
        UUID.randomUUID().toString().take(10)

    fun sendLink(c: Context, name: String, number: String, link: String) {
        var p = number.filter { it.isDigit() }
        if (p.length == 10) p = "91$p"
        val msg = "$name, join me on a video call: $link"
        val i = Intent(Intent.ACTION_VIEW,
            Uri.parse("https://wa.me/$p?text=" + Uri.encode(msg)))
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        c.startActivity(i)
    }

    fun join(c: Context, link: String) {
        val i = Intent(Intent.ACTION_VIEW, Uri.parse(link))
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        c.startActivity(i)
    }
}

@Composable
fun VideoCallButton(name: String, number: String) {
    val c = LocalContext.current
    var link by remember { mutableStateOf<String?>(null) }

    TextButton(onClick = {
        val l = VideoCall.newLink()
        link = l
        VideoCall.sendLink(c, name, number, l)
    }) { Text("📹") }

    link?.let { l ->
        AlertDialog(
            onDismissRequest = { link = null },
            title = { Text(L("Video call")) },
            text = { Text(L("Link sent? Now join the call.")) },
            confirmButton = {
                TextButton(onClick = { VideoCall.join(c, l); link = null }) { Text(L("Join")) }
            },
            dismissButton = {
                TextButton(onClick = { link = null }) { Text(L("Cancel")) }
            }
        )
    }
}
