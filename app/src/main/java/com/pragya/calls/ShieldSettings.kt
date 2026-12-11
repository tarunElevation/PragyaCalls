package com.pragya.calls

import android.content.Context
import android.os.Build
import androidx.compose.foundation.layout.*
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
fun ShieldSettingsCard(
    screeningEnabled: Boolean,
    screeningCanToggle: Boolean,
    onScreeningToggle: () -> Unit,
    whiteCount: Int,
    onWhitelist: () -> Unit
) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val prefs = remember { ctx.getSharedPreferences("pragya_protection", Context.MODE_PRIVATE) }
    var blockUnknown by remember { mutableStateOf(prefs.getInt("block_level", 0) == 1) }
    var useList by remember { mutableStateOf(prefs.getBoolean("use_block_list", true)) }
    var useSpam by remember { mutableStateOf(prefs.getBoolean("use_spam", true)) }
    var foreign by remember { mutableStateOf(prefs.getBoolean("silence_foreign", false)) }

    Card(shape = RoundedCornerShape(20.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ShIcon("\u2699\uFE0F", Color(0xFF7B4FD6))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(L("Protection settings"), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(L("Customize your security preferences"), fontSize = 11.sp, color = cs.onSurfaceVariant)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ShTile(Modifier.weight(1f), "\u2705", "Auto screening", screeningEnabled, screeningCanToggle) {
                    onScreeningToggle()
                }
                ShTile(Modifier.weight(1f), "\uD83D\uDEAB", "Block unknown", blockUnknown) {
                    blockUnknown = it
                    prefs.edit().putInt("block_level", if (it) 1 else 0).apply()
                }
                ShTile(Modifier.weight(1f), "\uD83D\uDC65", "Use block list", useList) {
                    useList = it
                    prefs.edit().putBoolean("use_block_list", it).apply()
                }
                ShTile(Modifier.weight(1f), "\u26A0\uFE0F", "Spam protection", useSpam) {
                    useSpam = it
                    prefs.edit().putBoolean("use_spam", it).apply()
                }
                ShTile(Modifier.weight(1f), "\uD83C\uDF0D", "Silence foreign", foreign, Build.VERSION.SDK_INT >= 29) {
                    foreign = it
                    prefs.edit().putBoolean("silence_foreign", it).apply()
                }
            }
            Text(
                L("Block unknown needs the Contacts permission. Silence foreign needs Android 10 or newer."),
                fontSize = 10.sp, color = cs.onSurfaceVariant
            )
            OutlinedButton(onClick = onWhitelist, modifier = Modifier.fillMaxWidth().height(40.dp)) {
                Text(L("Whitelist") + " ($whiteCount)")
            }
        }
    }
}
