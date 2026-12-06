package com.pragya.calls

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ShieldBlockCard(blocked: Set<String>, onOpen: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Card(shape = RoundedCornerShape(28.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("\uD83D\uDEAB", fontSize = 24.sp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("My block list", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text(blocked.size.toString() + " saved", fontSize = 12.sp, color = cs.onSurfaceVariant)
                }
                TextButton(onClick = onOpen) { Text("View all") }
            }
            blocked.sorted().take(3).forEach { n -> Text(n, fontSize = 14.sp) }
            Button(onClick = onOpen, modifier = Modifier.fillMaxWidth()) { Text("Block number") }
        }
    }
}
