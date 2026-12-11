package com.pragya.calls

import android.content.Intent
import android.telecom.Call
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
fun CallBanner() {
    val ctx = LocalContext.current
    val c = CallState.call.value
    val st = CallState.state.value
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(c) {
        while (true) {
            delay(1000)
            now = System.currentTimeMillis()
        }
    }
    if (c == null || st == Call.STATE_DISCONNECTED) return
    val t = try { c.details.connectTimeMillis } catch (e: Exception) { 0L }
    val label = if (t > 0) {
        val sec = ((now - t) / 1000).coerceAtLeast(0)
        String.format("%02d:%02d", sec / 60, sec % 60)
    } else "Calling..."
    Row(
        Modifier
            .fillMaxWidth()
            .background(Color(0xFF2E7D32))
            .clickable {
                ctx.startActivity(
                    Intent(ctx, CallActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                )
            }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(L("📞 Call in progress") + " · $label", color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(L("Return ›"), color = Color.White, fontSize = 13.sp)
    }
}
