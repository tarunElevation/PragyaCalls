package com.pragya.calls

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun YoutubeHelpCard() {
    val ctx = LocalContext.current
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0x2243D9A3)),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color(0xFF43D9A3)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(L("📺 NEED HELP? FACING A PROBLEM WITH THE APP?"), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            Spacer(Modifier.height(6.dp))
            Text(L("WATCH OUR STEP-BY-STEP VIDEO GUIDES ON YOUTUBE"), color = Color(0xFF43D9A3), fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
            Spacer(Modifier.height(4.dp))
            Text(L("Learn every feature, setup help and tips."), fontSize = 12.sp)
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    try {
                        ctx.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse("https://youtube.com/@tarunchauhan-q5k?si=tiy6xdLKQvp-_P1F"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    } catch (_: Exception) {}
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF0000), contentColor = Color.White),
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text(L("▶️ WATCH ON YOUTUBE"), fontWeight = FontWeight.ExtraBold) }
        }
    }
}
