package com.pragya.calls

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ShieldBlockCard(blocked: Set<String>, onOpen: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val top = blocked.sorted().take(3)
    Card(shape = RoundedCornerShape(20.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ShIcon("\uD83D\uDEAB", Color(0xFFE53935))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(L("My block list"), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(blocked.size.toString() + " saved", fontSize = 11.sp, color = cs.onSurfaceVariant)
                }
                TextButton(onClick = onOpen, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text(L("View all"), fontSize = 12.sp)
                }
            }
            if (top.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    top.forEach { n ->
                        Text(
                            n,
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                                .background(cs.surfaceVariant).padding(horizontal = 6.dp, vertical = 6.dp),
                            fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
            Button(onClick = onOpen, modifier = Modifier.fillMaxWidth().height(40.dp)) { Text(L("+ Block number")) }
        }
    }
}
