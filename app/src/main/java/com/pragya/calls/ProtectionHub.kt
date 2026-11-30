package com.pragya.calls

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ProtectionHub() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("pragya_protection", android.content.Context.MODE_PRIVATE) }
    var blocked by remember { mutableStateOf(prefs.getStringSet("manual_block_list", emptySet())?.toSet() ?: emptySet()) }
    var input by remember { mutableStateOf("") }
    var warningNumber by remember { mutableStateOf("") }
    var warning by remember { mutableStateOf<String?>(null) }
    val cs = MaterialTheme.colorScheme

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(cs.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Protection Center", fontSize = 25.sp, fontWeight = FontWeight.Bold, color = cs.onBackground)
            Text("Simple tools to help you stay safer on calls.", color = cs.onSurfaceVariant, fontSize = 13.sp)
        }
        item {
            Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = cs.primaryContainer)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("🛡  Pragya Shield", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = cs.onPrimaryContainer)
                    Text("Never share OTP, UPI PIN, CVV or passwords on a call—even if the caller claims to be from a bank or government office.", color = cs.onPrimaryContainer)
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("Check a number", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    OutlinedTextField(value = warningNumber, onValueChange = { warningNumber = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Phone number") })
                    Button(onClick = { warning = callWarning(warningNumber) ?: areaOf(warningNumber)?.let { "Number pattern suggests: $it. This is not a verified caller identity." } ?: "No local warning found. This does not prove the caller is safe." }, modifier = Modifier.fillMaxWidth()) { Text("Check number") }
                    warning?.let { Text(it, color = cs.onSurfaceVariant, fontSize = 13.sp) }
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("My block list", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text("A personal list saved on this phone. It does not automatically reject calls yet.", color = cs.onSurfaceVariant, fontSize = 12.sp)
                    OutlinedTextField(value = input, onValueChange = { input = it.take(24) }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Number to save") })
                    Button(onClick = {
                        val n = input.trim()
                        if (n.length >= 3) {
                            blocked = blocked + n
                            prefs.edit().putStringSet("manual_block_list", blocked).apply()
                            input = ""
                        }
                    }, modifier = Modifier.fillMaxWidth(), enabled = input.trim().length >= 3) { Text("Save number") }
                    if (blocked.isEmpty()) Text("No numbers saved yet.", color = cs.onSurfaceVariant)
                    blocked.sorted().forEach { n ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(n, modifier = Modifier.weight(1f))
                            TextButton(onClick = {
                                blocked = blocked - n
                                prefs.edit().putStringSet("manual_block_list", blocked).apply()
                            }) { Text("Remove") }
                        }
                    }
                }
            }
        }
        item {
            Text("Coming in future integrations", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = cs.onBackground)
            FeatureStatusCard("Live Caller ID & community reports", "Needs a verified number-reputation service and abuse controls.")
            FeatureStatusCard("Automatic call screening & spam blocking", "Needs Android Call Screening role, user approval and tested screening service.")
            FeatureStatusCard("Family Guard", "Needs secure accounts, device linking, consent and push-notification backend.")
            FeatureStatusCard("AI call assistant & transcription", "Needs a selected on-device model or an authenticated AI service, plus call consent.")
            FeatureStatusCard("VoIP calling & cloud backup", "Needs signaling/media infrastructure, secure storage and account services.")
        }
        item {
            Text("Privacy first", fontWeight = FontWeight.Bold, color = cs.onBackground)
            Text("PragyaCalls does not claim that an unverified number is safe or that planned online services are active. Recording, screening and sharing features must be enabled transparently with the required permissions and consent.", color = cs.onSurfaceVariant, fontSize = 12.sp)
        }
    }
}

@Composable
private fun FeatureStatusCard(title: String, detail: String) {
    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            Text("PLANNED", color = MaterialTheme.colorScheme.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}
