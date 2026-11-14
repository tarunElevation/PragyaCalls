package com.pragya.calls

import android.content.Context
import android.media.AudioManager
import android.os.Bundle
import android.telecom.Call
import android.telecom.CallAudioState
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
private val Card = Color(0xFF17212F)
private val Accent = Color(0xFF1E90FF)
private val Green = Color(0xFF2E7D32)
private val Red = Color(0xFFD32F2F)

class CallActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { CallScreen(onFinish = { finish() }) }
    }
}

@Composable
fun CallScreen(onFinish: () -> Unit) {
    val call by CallState.call
    val state by CallState.state
    var muted by remember { mutableStateOf(false) }
    var speaker by remember { mutableStateOf(false) }
    var held by remember { mutableStateOf(false) }
    var showPad by remember { mutableStateOf(false) }
    var seconds by remember { mutableStateOf(0) }

    LaunchedEffect(call) { if (call == null) { delay(800); onFinish() } }
    LaunchedEffect(state) {
        if (state == Call.STATE_ACTIVE) {
            seconds = 0
            while (true) { delay(1000); seconds++ }
        }
    }

    val number = call?.details?.handle?.schemeSpecificPart ?: ""
    val name = call?.details?.callerDisplayName ?: ""
    val statusText = when (state) {
        Call.STATE_RINGING -> "Incoming call"
        Call.STATE_DIALING, Call.STATE_CONNECTING -> "Calling..."
        Call.STATE_ACTIVE -> "%02d:%02d".format(seconds / 60, seconds % 60)
        Call.STATE_HOLDING -> "On hold"
        Call.STATE_DISCONNECTED -> "Call ended"
        else -> ""
    }

    Column(
        Modifier.fillMaxSize().background(Bg).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(60.dp))
        Box(
            Modifier.size(110.dp).background(Card, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                (name.ifEmpty { number }).take(1).uppercase(),
                color = Color.White, fontSize = 44.sp
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(
            name.ifEmpty { number.ifEmpty { "Unknown" } },
            color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold
        )
        if (name.isNotEmpty()) Text(number, color = Color.Gray, fontSize = 16.sp)
        Spacer(Modifier.height(8.dp))
        Text(statusText, color = Accent, fontSize = 18.sp)

        Spacer(Modifier.weight(1f))

        if (state == Call.STATE_RINGING) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                BigBtn("Decline", Red) { call?.reject(false, null) }
                BigBtn("Answer", Green) { call?.answer(0) }
            }
        } else {
            if (showPad) {
                val keys = listOf("1","2","3","4","5","6","7","8","9","*","0","#")
                keys.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        row.forEach { k ->
                            TextButton(
                                onClick = { call?.playDtmfTone(k[0]); call?.stopDtmfTone() },
                                modifier = Modifier.size(72.dp)
                            ) { Text(k, color = Color.White, fontSize = 24.sp) }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                SmallBtn(if (muted) "Unmute" else "Mute", muted) {
                    muted = !muted
                    PragyaInCallService.instance?.setMuted(muted)
                }
                SmallBtn("Speaker", speaker) {
                    speaker = !speaker
                    PragyaInCallService.instance?.setAudioRoute(
                        if (speaker) CallAudioState.ROUTE_SPEAKER else CallAudioState.ROUTE_EARPIECE
                    )
                }
                SmallBtn(if (held) "Resume" else "Hold", held) {
                    held = !held
                    if (held) call?.hold() else call?.unhold()
                }
                SmallBtn("Keypad", showPad) { showPad = !showPad }
            }
            Spacer(Modifier.height(24.dp))
            BigBtn("End", Red) { call?.disconnect() }
        }
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
fun BigBtn(label: String, color: Color, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.size(84.dp),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = color),
        contentPadding = PaddingValues(0.dp)
    ) { Text(label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
}

@Composable
fun SmallBtn(label: String, on: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = if (on) Accent else Card),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp)
    ) { Text(label, color = Color.White, fontSize = 12.sp) }
}
