package com.pragya.calls

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Marquee strip with contact name (rainbow) above the ad card. Not clickable. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NameRing(name: String, content: @Composable () -> Unit) {
    val label = "  " + name.trim().ifEmpty { "PragyaCalls" } + "  \uD83C\uDF39  "
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = (label + label + label),
            modifier = Modifier
                .fillMaxWidth()
                .basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 0, velocity = 60.dp),
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            maxLines = 1,
            softWrap = false,
        )
        content()
    }
}
