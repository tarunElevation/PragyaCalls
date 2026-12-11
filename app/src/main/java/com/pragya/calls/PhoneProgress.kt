package com.pragya.calls

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun PhoneProgress(progress: Int) {
    if (progress < 0) {
        Column {
            Text(L("DOWNLOADING..."))
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp))
        }
        return
    }
    val cs = MaterialTheme.colorScheme
    val p = progress.coerceIn(0, 100)
    val f by animateFloatAsState(
        targetValue = p / 100f,
        animationSpec = tween(400, easing = LinearEasing),
        label = "phoneProg"
    )
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 8.dp).height(74.dp)) {
        val w = maxWidth
        val icon = 30.dp
        val lab = 52.dp
        val x = (w - icon) * f
        val lx = (x + icon / 2 - lab / 2).coerceIn(0.dp, maxOf(0.dp, w - lab))
        Icon(
            Icons.Filled.Call,
            null,
            tint = Color(0xFF3DDC84),
            modifier = Modifier.offset(x = x).size(icon)
        )
        Box(
            Modifier.offset(y = 36.dp).fillMaxWidth().height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(cs.surfaceVariant)
        )
        Box(
            Modifier.offset(y = 36.dp).width(w * f).height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFF7B4FD6))
        )
        Text(
            L("$p%"),
            modifier = Modifier.offset(x = lx, y = 50.dp).width(lab),
            textAlign = TextAlign.Center,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
