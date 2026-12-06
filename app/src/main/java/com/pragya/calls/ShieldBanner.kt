package com.pragya.calls

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
    Box(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFF0B3D2E), Color(0xFF1B1464))))
            .padding(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("PRAGYA SHIELD", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Text(
                if (screeningEnabled) "\u2714 Your phone is protected" else "\u26A0 Protection is off",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = if (screeningEnabled) Color(0xFF69F0AE) else Color(0xFFFFB74D)
            )
            Text(
                if (screeningEnabled) "Automatic Call Screening is ON" else "Automatic Call Screening is OFF",
                color = Color.White,
                fontSize = 13.sp
            )
            Text(
                if (lastCheck > 0L)
                    "Last check: " + SimpleDateFormat("h:mm a, d MMM", Locale.getDefault()).format(Date(lastCheck))
                else "No calls screened yet",
                color = Color(0xFFCFCFE8),
                fontSize = 12.sp
            )
            Text(
                "Never share OTP, UPI PIN, CVV or passwords on a call.",
                color = Color(0xFFCFCFE8),
                fontSize = 12.sp
            )
        }
    }
}

@Composable
fun ShieldStatsCard(screeningEnabled: Boolean, blocked: Int, spam: Int, screened: Int) {
    Card(shape = RoundedCornerShape(28.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
            ShieldStat(
                Modifier.weight(1f),
                if (screeningEnabled) "ON" else "OFF",
                "Protection",
                if (screeningEnabled) Color(0xFF2E7D32) else Color(0xFFE65100)
            )
            ShieldStat(Modifier.weight(1f), blocked.toString(), "Blocked")
            ShieldStat(Modifier.weight(1f), spam.toString(), "Spam")
            ShieldStat(Modifier.weight(1f), screened.toString(), "Screened")
        }
    }
}
