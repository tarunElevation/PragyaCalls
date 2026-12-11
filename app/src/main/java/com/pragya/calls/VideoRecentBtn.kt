package com.pragya.calls

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun VideoRecentBtn(name: String, number: String, modifier: Modifier = Modifier) {
    val c = LocalContext.current
    var link by remember { mutableStateOf<String?>(null) }
    val col = Color(0xFFFFB74D)
    OutlinedButton(
        onClick = {
            val l = VideoCall.newLink()
            link = l
            VideoCall.sendLink(c, name, number, l)
        },
        modifier = modifier,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = col),
        border = BorderStroke(1.dp, col.copy(alpha = 0.6f))
    ) {
        Icon(Icons.Filled.Videocam, "Video", modifier = Modifier.size(26.dp))
    }
    link?.let { l ->
        AlertDialog(
            onDismissRequest = { link = null },
            title = { Text(L("Video call")) },
            text = { Text(L("Link sent? Now join the call.")) },
            confirmButton = { TextButton(onClick = { VideoCall.join(c, l); link = null }) { Text(L("Join")) } },
            dismissButton = { TextButton(onClick = { link = null }) { Text(L("Cancel")) } }
        )
    }
}
