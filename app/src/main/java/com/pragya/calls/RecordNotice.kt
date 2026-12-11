package com.pragya.calls

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

class RecNotice(val tag: String, val title: String, val body: String, val canForce: Boolean)

object RecordNotice {
    val current = mutableStateOf<RecNotice?>(null)

    fun permission() {
        current.value = RecNotice(
            "PERMISSION", "Microphone access needed",
            "Call recording uses your phone's microphone. Without this permission Android will not let any app capture audio, so recording cannot begin. Allow it once and tap Record again.",
            false
        )
    }

    fun deviceLimit() {
        current.value = RecNotice(
            "DEVICE LIMIT", "Recording could not start",
            "Your phone did not allow the microphone to open. This usually happens when another app is using the microphone, or when the phone maker restricts audio capture during calls on this Android version. Close other voice apps and try again.",
            false
        )
    }

    fun otherSide() {
        current.value = RecNotice(
            "GOOD TO KNOW", "Before you record",
            "On most phones Android does not let apps capture the other person's voice directly. Your voice is recorded through the microphone. To also capture the other person, turn on the speaker so their voice reaches the microphone.\n\nPlease take the other person's consent and follow your local law before recording a call.",
            true
        )
    }
}

@Composable
fun RecordNoticeDialog(onForce: () -> Unit, onAllow: () -> Unit) {
    val n = RecordNotice.current.value ?: return
    val gold = Color(0xFFD4B26A)
    Dialog(onDismissRequest = { RecordNotice.current.value = null }) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF14161C),
            border = BorderStroke(1.dp, Color(0x33D4B26A))
        ) {
            Column(Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.clip(RoundedCornerShape(50)).background(Color(0x22D4B26A))
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(n.tag, fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.SemiBold, color = gold)
                }
                Spacer(Modifier.height(14.dp))
                Text(n.title, fontSize = 20.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Medium, color = Color.White, textAlign = TextAlign.Center)
                Spacer(Modifier.height(10.dp))
                Text(n.body, fontSize = 13.sp, lineHeight = 20.sp, color = Color(0xFFB8BDC9), textAlign = TextAlign.Center)
                Spacer(Modifier.height(20.dp))
                if (n.tag == "PERMISSION") {
                    Button(
                        onClick = { RecordNotice.current.value = null; onAllow() },
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = gold, contentColor = Color(0xFF14161C)),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text(L("Allow microphone"), fontWeight = FontWeight.SemiBold) }
                } else if (n.canForce) {
                    Button(
                        onClick = { RecordNotice.current.value = null; onForce() },
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = gold, contentColor = Color(0xFF14161C)),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text(L("Record anyway"), fontWeight = FontWeight.SemiBold) }
                }
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = { RecordNotice.current.value = null }) {
                    Text(if (n.canForce || n.tag == "PERMISSION") "Not now" else "Got it", color = Color(0xFF8E94A3))
                }
            }
        }
    }
}
