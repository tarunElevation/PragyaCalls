package com.pragya.calls

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.telecom.CallAudioState

private val PanelBg = Color(0xFF1B1B1F)
private val BtnBg = Color(0xFF26252B)
private val BtnOn = Color(0xFF5B46A8)
private val RedC = Color(0xFFD32F2F)

@Composable
private fun PanelBtn(icon: ImageVector, label: String, on: Boolean, tint: Color = Color.White, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(64.dp).clip(CircleShape).background(if (on) BtnOn else BtnBg).clickable { onClick() },
            contentAlignment = Alignment.Center
        ) { Icon(icon, label, tint = tint, modifier = Modifier.size(28.dp)) }
        Spacer(Modifier.height(6.dp))
        Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun ActivePanel(
    name: String, number: String, muted: Boolean, speaker: Boolean, pad: Boolean,
    onKeypad: () -> Unit, onEnd: () -> Unit
) {
    val ctx = LocalContext.current
    var link by remember { mutableStateOf<String?>(null) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(PanelBg).padding(vertical = 20.dp, horizontal = 8.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(Modifier.fillMaxWidth()) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                PanelBtn(Icons.Filled.VolumeUp, "Speaker", speaker) {
                    PragyaInCallService.instance?.setAudioRoute(
                        if (speaker) CallAudioState.ROUTE_EARPIECE else CallAudioState.ROUTE_SPEAKER
                    )
                }
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                PanelBtn(Icons.Filled.Videocam, "Video", false) {
                    val l = VideoCall.newLink()
                    VideoCall.sendLink(ctx, name, number, l)
                    link = l
                }
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                PanelBtn(if (muted) Icons.Filled.MicOff else Icons.Filled.Mic, "Mute", muted) {
                    PragyaInCallService.instance?.setMuted(!muted)
                }
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                val rec = CallState.recording.value
                PanelBtn(Icons.Filled.FiberManualRecord, "Call Record", rec, Color(0xFFFF5252)) { toggleRecord(ctx) }
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                PanelBtn(Icons.Filled.Dialpad, "Keypad", pad) { onKeypad() }
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(64.dp).clip(CircleShape).background(RedC).clickable { onEnd() },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Filled.CallEnd, "End", tint = Color.White, modifier = Modifier.size(30.dp)) }
                    Spacer(Modifier.height(6.dp))
                    Text(L("End"), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
    link?.let { l ->
        AlertDialog(
            onDismissRequest = { link = null },
            confirmButton = { TextButton(onClick = { VideoCall.join(ctx, l); link = null }) { Text(L("Join")) } },
            text = { Text(L("Video call link sent")) }
        )
    }
}

@Composable
fun IncomingScreen(
    title: String, number: String, contactName: String?, photo: ImageBitmap?,
    onDecline: () -> Unit, onAnswer: () -> Unit, onBlocked: () -> Unit
) {
    val s = MaterialTheme.colorScheme
    val premium = ThemePrefs.mode == "premium"
    Box(Modifier.fillMaxSize().background(if (premium) Brush.verticalGradient(listOf(Color(0xFF09090C), Color(0xFF050507))) else Brush.verticalGradient(listOf(Color(0xFF2A1B4D), Color(0xFF0A0A0F))))) {
        if (premium && photo != null) {
            Image(
                bitmap = photo,
                contentDescription = title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alpha = 0.34f
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(listOf(Color(0x33000000), Color(0xDD050507), Color(0xFF050507)))
                )
            )
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(24.dp))
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0xFF000000), Color(0xFF16112E))))
                    .padding(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Call, null, tint = Color.White, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(title, modifier = Modifier.fillMaxWidth(), color = Color.White, fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold, maxLines = 3, softWrap = true, overflow = TextOverflow.Clip)
                        Text(if (contactName != null) number else "Incoming call", color = Color(0xFF8A8A8A), fontSize = 14.sp, maxLines = 1)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    ContactPhoto(photo, title, 84.dp, Modifier)
                    Spacer(Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(60.dp).clip(CircleShape).background(RedC).clickable { onDecline() }, contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.CallEnd, "Decline", tint = Color.White, modifier = Modifier.size(26.dp))
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(L("Decline"), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(18.dp))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(60.dp).clip(CircleShape).background(BtnOn).clickable { onAnswer() }, contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Call, "Accept", tint = Color.White, modifier = Modifier.size(26.dp))
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(L("Accept"), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            ShieldPopup(number = number, contactName = contactName, modifier = Modifier.fillMaxWidth(), onBlocked = onBlocked)
            Spacer(Modifier.height(12.dp))
            if (contactName == null && number.isNotEmpty()) Text(L("\u2753 Unknown number"), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = s.error)
            callWarning(number)?.let { w -> Text(w, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFFA000)) }
            ScamTip(contactName == null && number.isNotEmpty())
            areaOf(number)?.let { a -> Text(L("\uD83D\uDCCD ") + a, fontSize = 14.sp, color = Color(0xFFBDBDBD)) }
            ChatRow(number)
        }
    }
}
