package com.pragya.calls

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ShieldBanner(screeningEnabled: Boolean, lastCheck: Long) {
    val bg = remember { Brush.horizontalGradient(listOf(Color(0xFF0B3D2E), Color(0xFF1B1464))) }
    val lastText = remember(lastCheck) {
        if (lastCheck > 0L)
            "Last check: " + SimpleDateFormat("h:mm a, d MMM", Locale.getDefault()).format(Date(lastCheck))
        else "No calls screened yet"
    }
    val soft = Color(0xFFCFCFE8)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(bg).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(64.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center
            ) { Text(if (screeningEnabled) "\uD83D\uDEE1\uFE0F" else "\u26A0\uFE0F", fontSize = 34.sp) }
            Spacer(Modifier.width(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(L("PRAGYA SHIELD"), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text(
                    if (screeningEnabled) "\u2714 Your phone is protected" else "\u26A0 Protection is off",
                    fontSize = 15.sp, fontWeight = FontWeight.Bold,
                    color = if (screeningEnabled) Color(0xFF69F0AE) else Color(0xFFFFB74D)
                )
                Text(
                    if (screeningEnabled) "Automatic Call Screening is ON" else "Automatic Call Screening is OFF",
                    color = Color.White, fontSize = 12.sp
                )
                Box(
                    Modifier.clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) { Text(L("\uD83D\uDD52 ") + lastText, color = soft, fontSize = 11.sp) }
            }
        }
        Text(L("Never share OTP, UPI PIN, CVV or passwords on a call."), color = soft, fontSize = 10.sp)
    }
}

@Composable
fun ShieldStatsCard(screeningEnabled: Boolean, blocked: Int, spam: Int, screened: Int) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ShStat(
            Modifier.weight(1f), "\u2705", if (screeningEnabled) "ON" else "OFF", "Protection",
            if (screeningEnabled) Color(0xFF2E7D32) else Color(0xFFE65100)
        )
        ShStat(Modifier.weight(1f), "\uD83D\uDEAB", blocked.toString(), "Blocked")
        ShStat(Modifier.weight(1f), "\u26A0\uFE0F", spam.toString(), "Spam")
        ShStat(Modifier.weight(1f), "\uD83D\uDCDE", screened.toString(), "Screened")
    }
}
