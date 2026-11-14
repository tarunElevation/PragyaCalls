package com.pragya.calls

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.telecom.Call
import android.telecom.CallAudioState
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val DTMF_ROWS = listOf(
    listOf("1", "2", "3"),
    listOf("4", "5", "6"),
    listOf("7", "8", "9"),
    listOf("*", "0", "#")
)

class CallActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { PragyaTheme { CallScreen(onClose = { finish() }) } }
    }
}

private fun sendDtmf(call: Call, c: Char) {
    call.playDtmfTone(c)
    Handler(Looper.getMainLooper()).postDelayed({ call.stopDtmfTone() }, 150)
}

private fun fmtTime(s: Long): String = "%02d:%02d".format(s / 60, s % 60)

@Composable
fun CallBtn(icon: String, label: String, on: Boolean, onClick: () -> Unit) {
    val s = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(if (on) s.primary else s.surfaceVariant)
                .clickable { onClick() },
            contentAlignment = Alignment.Center
        ) { Text(icon, fontSize = 24.sp) }
        Spacer(Modifier.height(6.dp))
        Text(label, fontSize = 12.sp, color = s.onBackground)
    }
}

@Composable
fun BigBtn(label: String, color: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .size(84.dp)
            .clip(CircleShape)
            .background(color)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) { Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
}

@Composable
fun CallScreen(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val s = MaterialTheme.colorScheme
    val call = CallState.call.value
    val state = CallState.state.value
    val muted = CallState.muted.value
    val speaker = CallState.speaker.value
    var showPad by remember { mutableStateOf(false) }
    var typed by remember { mutableStateOf("") }
    var seconds by remember { mutableStateOf(0L) }
    var contactName by remember { mutableStateOf<String?>(null) }
    var lastNumber by remember { mutableStateOf("") }
    var photo by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    val number = call?.details?.handle?.schemeSpecificPart ?: ""

    LaunchedEffect(number) {
        if (number.isNotEmpty()) {
            lastNumber = number
            contactName = withContext(Dispatchers.IO) { Util.lookupName(ctx, number) }
            photo = withContext(Dispatchers.IO) { loadPhoto(ctx, number) }
        }
    }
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

    val ringing = state == Call.STATE_RINGING
    val calling = ringing || state == Call.STATE_DIALING || state == Call.STATE_CONNECTING
    val pulse = rememberInfiniteTransition(label = "pulse")
    val scale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = if (calling) 1.12f else 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "scale"
    )
    val title = contactName ?: lastNumber
    val status = when (state) {
        Call.STATE_RINGING -> "Incoming call"
        Call.STATE_DIALING, Call.STATE_CONNECTING -> "Calling..."
        Call.STATE_ACTIVE -> fmtTime(seconds)
        Call.STATE_HOLDING -> "On hold · " + fmtTime(seconds)
        Call.STATE_DISCONNECTED -> "Call ended"
        else -> ""
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(s.primaryContainer, s.background)))
    ) {
        Column(
            Modifier.fillMaxSize().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(40.dp))
            ContactPhoto(photo, title, 120.dp, Modifier.scale(scale))
            Spacer(Modifier.height(20.dp))
            Text(title, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = s.onBackground, maxLines = 1)
            if (contactName != null) {
                Text(lastNumber, fontSize = 14.sp, color = s.onSurfaceVariant)
            }
            Spacer(Modifier.height(6.dp))
            Text(status, fontSize = 18.sp, color = s.onSurfaceVariant)
            ChatRow(lastNumber)
            Spacer(Modifier.weight(1f))

            if (ringing) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    BigBtn("Decline", Color(0xFFE5484D)) { call?.reject(false, null) }
                    BigBtn("Answer", Color(0xFF2EB67D)) { call?.answer(0) }
                }
            } else {
                if (showPad) {
                    Text(typed, fontSize = 26.sp, color = s.onBackground, maxLines = 1)
                    DTMF_ROWS.forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            row.forEach { k ->
                                TextButton(
                                    onClick = {
                                        typed += k
                                        if (call != null) sendDtmf(call, k[0])
                                    },
                                    modifier = Modifier.size(72.dp)
                                ) { Text(k, fontSize = 26.sp, color = s.onBackground) }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    CallBtn(if (muted) "🔇" else "🎤", "Mute", muted) {
                        PragyaInCallService.instance?.setMuted(!muted)
                    }
                    CallBtn("⌨", "Keypad", showPad) { showPad = !showPad }
                    CallBtn("🔊", "Speaker", speaker) {
                        PragyaInCallService.instance?.setAudioRoute(
                            if (speaker) CallAudioState.ROUTE_EARPIECE else CallAudioState.ROUTE_SPEAKER
                        )
                    }
                    CallBtn("⏸", "Hold", state == Call.STATE_HOLDING) {
                        if (state == Call.STATE_HOLDING) call?.unhold() else call?.hold()
                    }
                }
                Spacer(Modifier.height(24.dp))
                Box(
                    Modifier
                        .fillMaxWidth(0.7f)
                        .height(60.dp)
                        .clip(RoundedCornerShape(30.dp))
                        .background(Color(0xFFE5484D))
                        .clickable { call?.disconnect() },
                    contentAlignment = Alignment.Center
                ) { Text("End call", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
