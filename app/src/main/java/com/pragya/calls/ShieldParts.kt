package com.pragya.calls

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal fun shieldKey(raw: String): String =
    raw.filter { it.isDigit() }.takeLast(10)

@Composable
fun ShieldNumberDialog(
    title: String,
    hint: String,
    numbers: Set<String>,
    onChange: (Set<String>) -> Unit,
    onClose: () -> Unit
) {
    var text by remember { mutableStateOf("") }
    val cs = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onClose) { Text(L("Done")) } },
        title = { Text(title) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(hint, fontSize = 12.sp, color = cs.onSurfaceVariant)
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(24) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(L("Phone number")) }
                )
                Button(
                    onClick = { onChange(numbers + text.trim()); text = "" },
                    enabled = shieldKey(text).length >= 7,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(L("Add")) }
                if (numbers.isEmpty()) {
                    Text(L("No numbers saved yet."), color = cs.onSurfaceVariant)
                }
                numbers.sorted().forEach { n ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(n, modifier = Modifier.weight(1f))
                        TextButton(onClick = { onChange(numbers - n) }) { Text(L("Remove")) }
                    }
                }
            }
        }
    )
}

@Composable
fun ShieldStat(modifier: Modifier, value: String, label: String, color: Color = Color.Unspecified) {
    val cs = MaterialTheme.colorScheme
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = color)
        Text(label, fontSize = 11.sp, color = cs.onSurfaceVariant)
    }
}

@Composable
fun ShieldTile(
    modifier: Modifier,
    icon: String,
    label: String,
    checked: Boolean,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = cs.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(icon, fontSize = 20.sp)
            Spacer(Modifier.width(8.dp))
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
        }
    }
}
