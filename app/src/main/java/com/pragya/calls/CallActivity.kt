package com.pragya.calls

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.telecom.Call
import android.telecom.CallAudioState
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private val Bg = Color(0xFF0E1621)
private val Accent = Color(0xFF1E90FF)
private val Red = Color(0xFFE5484D)
private val Green = Color(0xFF2EB67D)
private val Off = Color(0xFF17212F)

private val padKeys = listOf(
    listOf("1", "2", "3"),
    listOf("4", "5", "6"),
    listOf("7", "8", "9"),
    listOf("*", "0", "#")
)

class CallActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { CallScreen(onClose = { finish() }) }
    }
}

private fun sendDtmf(call: Call, c: Char) {
    call.playDtmfTone(c)
    Handler(Looper.getMainLooper()).postDelayed({ call.stopDtmfTone() }, 150)
}

private fun fmt(s: Long): String = "%02d:%02d".format(s / 60, s % 60)

@Composable
fun Ctl(label: String, on: Boolean, color: Color = Accent, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.size(72.dp),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = if (on) color else Off),
        contentPadding = PaddingValues(0.dp)
    ) {
        Text(label, color = Color.White, fontSize = 12.sp)
    }
}

@Suppress("DEPRECATION")
@Composable
fun CallScreen(onClose: () -> Unit) {
    val call = CallState.call.value
    val state = CallState.state.value
    val muted = CallState.muted.value
    val speaker = CallState.speaker.value
    var showPad by remember { mutableStateOf(false) }
    var typed by remember { mutableStateOf("") }
    var seconds by remember { mutableStateOf(0L) }

    LaunchedEffect(state) {
        if (state == Call.STATE_ACTIVE || state == Call.STATE_HOLDING) {
            while (true) {
                val ct = call?.details?.connectTimeMillis ?: 0L
                if (ct > 0) seconds = (System.currentTimeMillis() - ct) / 1000
                delay(500)
            }
        }
    }
    LaunchedEffect(state, call) {
        if (call == null || state == Call.STATE_DISCONNECTED) {
            delay(800)
            onClose()
        }
    }

    val number = call?.details?.handle?.schemeSpecificPart ?: ""
    val name = call?.details?.callerDisplayName?.takeIf { it.isNotBlank() } ?: number
    val status = when (state) {
        Call.STATE_RINGING -> "Incoming call"
        Call.STATE_DIALING, Call.STATE_CONNECTING -> "Calling..."
        Call.STATE_ACTIVE -> fmt(seconds)
        Call.STATE_HOLDING -> "On hold"
        Call.STATE_DISCONNECTED -> "Call ended"
        else -> ""
    }

    Column(
        modifier = Modifier.fillMaxSize().background(Bg).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(48.dp))
        Text(name, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(status, color = Color.Gray, fontSize = 18.sp)
        Spacer(Modifier.weight(1f))

        if (state == Call.STATE_RINGING) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
                Ctl("Decline", true, Red) { call?.reject(false, null) }
                Ctl("Answer", true, Green) { call?.answer(0) }
            }
        } else {
            if (showPad) {
                Text(typed, color = Color.White, fontSize = 26.sp)
                padKeys.forEach { row ->
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
                        row.forEach { k ->
                            TextButton(
                                onClick = {
                                    typed += k
                                    if (call != null) sendDtmf(call, k[0])
                                },
                                modifier = Modifier.size(72.dp)
                            ) { Text(k, color = Color.White, fontSize = 26.sp) }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
                Ctl("Mute", muted) { PragyaInCallService.instance?.setMuted(!muted) }
                Ctl("Keypad", showPad) { showPad = !showPad }
                Ctl("Speaker", speaker) {
                    PragyaInCallService.instance?.setAudioRoute(
                        if (speaker) CallAudioState.ROUTE_EARPIECE else CallAudioState.ROUTE_SPEAKER
                    )
                }
                Ctl("Hold", state == Call.STATE_HOLDING) {
                    if (state == Call.STATE_HOLDING) call?.unhold() else call?.hold()
                }
            }
            Spacer(Modifier.height(20.dp))
            Ctl("End", true, Red) { call?.disconnect() }
        }
        Spacer(Modifier.height(24.dp))
    }
}
