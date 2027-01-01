package com.pragya.calls

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.functions.FirebaseFunctions

private data class AiChatLine(val user: Boolean, val text: String)

@Composable
fun PragyaAiChatDialog(onClose: () -> Unit) {
    val ctx = LocalContext.current
    var input by remember { mutableStateOf("") }
    var consent by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val lines = remember { mutableStateListOf<AiChatLine>() }

    AlertDialog(
        onDismissRequest = onClose,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("प्रज्ञा एआई", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(min = 240.dp, max = 520.dp)) {
                Text("हिंदी या English में अपना प्रश्न लिखें।", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                LazyColumn(Modifier.weight(1f, fill = false).fillMaxWidth()) {
                    items(lines) { line ->
                        Surface(
                            Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = if (line.user) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(line.text, Modifier.padding(12.dp), color = if (line.user) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
                OutlinedTextField(
                    value = input, onValueChange = { input = it.take(4000) },
                    modifier = Modifier.fillMaxWidth(), label = { Text("अपना प्रश्न लिखें") },
                    enabled = !busy, minLines = 2, maxLines = 4
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = consent, onCheckedChange = { consent = it }, enabled = !busy)
                    Text("मैं समझता/समझती हूँ कि प्रश्न Google Gemini सर्वर पर भेजा जाएगा।", fontSize = 11.sp)
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                enabled = !busy && input.isNotBlank() && consent,
                onClick = {
                    val question = input.trim()
                    busy = true
                    error = null
                    lines.add(AiChatLine(true, question))
                    input = ""
                    val auth = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
                    if (auth == null) {
                        lines.removeAt(lines.lastIndex)
                        input = question
                        error = "AI उपयोग करने के लिए पहले ऐप में सुरक्षित साइन-इन आवश्यक है।"
                        busy = false
                    } else {
                        FirebaseFunctions.getInstance("asia-south1")
                            .getHttpsCallable("pragyaAi")
                            .call(hashMapOf("task" to "chat", "input" to question, "language" to "auto", "cloudConsent" to true))
                            .addOnSuccessListener { result ->
                                val answer = (result.data as? Map<*, *>)?.get("text")?.toString()
                                lines.add(AiChatLine(false, answer?.takeIf { it.isNotBlank() } ?: "उत्तर उपलब्ध नहीं है।"))
                                busy = false
                            }
                            .addOnFailureListener { e ->
                                error = e.localizedMessage ?: "AI सेवा अभी उपलब्ध नहीं है।"
                                busy = false
                            }
                    }
                }
            ) { Text("भेजें") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("बंद करें") } }
    )
}
