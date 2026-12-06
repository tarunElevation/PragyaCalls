package com.pragya.calls

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ShieldRulesCard() {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val prefs = remember { ctx.getSharedPreferences("pragya_protection", Context.MODE_PRIVATE) }
    var level by remember { mutableStateOf(prefs.getInt("block_level", 0)) }
    var foreign by remember { mutableStateOf(prefs.getBoolean("silence_foreign", false)) }
    var white by remember {
        mutableStateOf(prefs.getStringSet("whitelist_numbers", emptySet())?.toSet() ?: emptySet())
    }
    var input by remember { mutableStateOf("") }

    Card(shape = RoundedCornerShape(28.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Blocking level", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            listOf(
                0 to "Block List and reported spam only",
                1 to "Also block numbers not in my contacts"
            ).forEach { (v, label) ->
                Row(
                    Modifier.fillMaxWidth().clickable {
                        level = v
                        prefs.edit().putInt("block_level", v).apply()
                    },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = level == v, onClick = {
                        level = v
                        prefs.edit().putInt("block_level", v).apply()
                    })
                    Text(label, fontSize = 14.sp)
                }
            }
            Text(
                "Level 2 needs the Contacts permission. Without it, nothing is blocked by mistake.",
                color = cs.onSurfaceVariant, fontSize = 12.sp
            )

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Silence foreign numbers", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(
                        "Calls from outside +91 will not ring (Android 10+). They stay in your call log.",
                        color = cs.onSurfaceVariant, fontSize = 12.sp
                    )
                }
                Switch(checked = foreign, onCheckedChange = {
                    foreign = it
                    prefs.edit().putBoolean("silence_foreign", it).apply()
                })
            }

            Text("Whitelist", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(
                "These numbers are always allowed, even if blocked or reported as spam.",
                color = cs.onSurfaceVariant, fontSize = 13.sp
            )
            OutlinedTextField(
                value = input, onValueChange = { input = it.take(16) },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("Number to always allow") },
                shape = RoundedCornerShape(20.dp)
            )
            Button(
                onClick = {
                    white = white + input.trim()
                    prefs.edit().putStringSet("whitelist_numbers", white).apply()
                    input = ""
                },
                enabled = input.filter { it.isDigit() }.length >= 7,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Add to whitelist") }
            white.sorted().forEach { n ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(n, modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        white = white - n
                        prefs.edit().putStringSet("whitelist_numbers", white).apply()
                    }) { Text("Remove") }
                }
            }
        }
    }
}
