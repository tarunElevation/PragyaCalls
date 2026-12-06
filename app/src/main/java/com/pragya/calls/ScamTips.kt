package com.pragya.calls

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ScamTip(show: Boolean) {
    if (!show) return
    Column(
        Modifier.padding(top = 10.dp).fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x33FFA000))
            .padding(12.dp)
    ) {
        Text("\u26A0 अनजान नंबर: सावधान रहें", color = Color(0xFFFFA000), fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Text(
            "• पुलिस/CBI/ED फ़ोन पर \"डिजिटल अरेस्ट\" नहीं करती\n• OTP, PIN, CVV, KYC लिंक किसी को न दें\n• लोन ऐप की धमकी से न डरें, पहले जाँचें",
            color = Color(0xFFE0E0E0), fontSize = 12.sp
        )
    }
}
