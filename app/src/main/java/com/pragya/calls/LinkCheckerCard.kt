package com.pragya.calls

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ShieldLinkCard() {
    val cs = MaterialTheme.colorScheme
    var text by remember { mutableStateOf("") }
    var flags by remember { mutableStateOf<List<String>?>(null) }

    Card(shape = RoundedCornerShape(28.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("\uD83D\uDD17", fontSize = 24.sp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Link & message checker", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text("Looks for warning signs on this phone", fontSize = 12.sp, color = cs.onSurfaceVariant)
                }
                Text("Offline", fontSize = 11.sp, color = cs.primary)
            }
            OutlinedTextField(
                value = text,
                onValueChange = { text = it; flags = null },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 6,
                label = { Text("Paste link or message") }
            )
            Button(
                onClick = { flags = LinkRules.check(text) },
                enabled = text.isNotBlank()
            ) { Text("Check") }
            flags?.let { f ->
                if (f.isEmpty()) {
                    Text(
                        "\u2714 No warning signs found. This does not mean it is safe.",
                        fontSize = 13.sp
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Warning signs: " + f.size, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = cs.error)
                        f.forEach {
                            Text("\u26A0 " + it, fontSize = 13.sp, color = cs.error)
                        }
                    }
                }
                Text(
                    "Checked on this phone only. The link is not opened or verified.",
                    fontSize = 11.sp,
                    color = cs.onSurfaceVariant
                )
            }
        }
    }
}
