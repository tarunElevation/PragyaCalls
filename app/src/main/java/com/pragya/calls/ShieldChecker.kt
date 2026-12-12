package com.pragya.calls

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ShieldCheckerCard() {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var number by remember { mutableStateOf("") }
    var info by remember { mutableStateOf<NumberInfo?>(null) }

    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = cs.surfaceVariant)) {
        Column(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ShIcon("\uD83D\uDD0D", Color(0xFF30B0C7))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(L("Smart number checker"), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(L("Check any number"), fontSize = 11.sp, color = cs.onSurfaceVariant)
                }
                Box(
                    Modifier.clip(RoundedCornerShape(10.dp)).background(cs.primary.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) { Text(L("Offline"), fontSize = 10.sp, color = cs.primary) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicTextField(
                    value = number,
                    onValueChange = { number = it },
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 14.sp, color = cs.onSurface),
                    cursorBrush = SolidColor(cs.primary),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.weight(1f).height(44.dp)
                        .border(1.dp, cs.outline, RoundedCornerShape(22.dp))
                        .padding(horizontal = 14.dp),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (number.isEmpty()) Text(L("Enter phone number\u2026"), fontSize = 14.sp, color = cs.onSurfaceVariant)
                            inner()
                        }
                    }
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { info = lookupNumber(ctx, number) },
                    modifier = Modifier.height(44.dp),
                    contentPadding = PaddingValues(horizontal = 18.dp)
                ) { Text(L("Check")) }
            }
            info?.let { r ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(L("\uD83D\uDC64 ") + (r.name ?: "Unknown (not saved)"), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(L("\uD83D\uDCCD ") + (r.place ?: "Location unknown"), fontSize = 13.sp, color = cs.onSurfaceVariant)
                    Text(
                        L("\uD83D\uDCF6 ") + (r.carrier?.let { "Probable: $it (may have changed)" } ?: "Carrier unknown"),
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
                    Text(L("Estimated from number pattern, identity not verified."), fontSize = 11.sp, color = cs.onSurfaceVariant)
                }
            }
        }
    }
}
