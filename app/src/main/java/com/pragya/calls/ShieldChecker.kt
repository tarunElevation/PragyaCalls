package com.pragya.calls

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ShieldCheckerCard() {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var number by remember { mutableStateOf("") }
    var info by remember { mutableStateOf<NumberInfo?>(null) }

    Card(shape = RoundedCornerShape(28.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("\uD83D\uDD0D", fontSize = 24.sp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Smart number checker", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text("Checks your lists on this phone", fontSize = 12.sp, color = cs.onSurfaceVariant)
                }
                Text("Offline", fontSize = 11.sp, color = cs.primary)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = number,
                    onValueChange = { number = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    label = { Text("Phone number") }
                )
                Spacer(Modifier.width(8.dp))
                Button(onClick = { info = lookupNumber(ctx, number) }) { Text("Check") }
            }
            info?.let { r ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("\uD83D\uDC64 " + (r.name ?: "Unknown (not saved)"), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("\uD83D\uDCCD " + (r.place ?: "Location unknown"), fontSize = 13.sp, color = cs.onSurfaceVariant)
                    Text(
                        "\uD83D\uDCF6 " + (r.carrier?.let { "Probable: $it (may have changed)" } ?: "Carrier unknown"),
                        fontSize = 13.sp,
                        color = cs.onSurfaceVariant
                    )
                    Text(
                        when {
                            r.spam -> "\u26A0 You reported this as spam"
                            r.warning != null -> r.warning.toString()
                            else -> "\u2714 No warning. This does not mean it is safe."
                        },
                        fontSize = 13.sp,
                        color = if (r.spam || r.warning != null) cs.error else cs.onSurface
                    )
                    Text("Estimated from number pattern, identity not verified.", fontSize = 11.sp, color = cs.onSurfaceVariant)
                }
            }
        }
    }
}
