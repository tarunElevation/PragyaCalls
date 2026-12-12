package com.pragya.calls

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*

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

    fun sp(k: String, v: Boolean) = prefs.edit().putBoolean(k, v).apply()
    Card(shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            SettingRow(androidx.compose.material.icons.Icons.Filled.Shield, Color(0xFF34C759), "Auto screening", "Check incoming calls",
                screeningEnabled, { if (screeningCanToggle) onScreeningToggle() })
            SettingRow(androidx.compose.material.icons.Icons.Filled.Block, Color(0xFFFF3B30), "Block unknown", "Reject numbers not in contacts",
                blockUnknown, { blockUnknown = it; prefs.edit().putInt("block_level", if (it) 1 else 0).apply() })
            SettingRow(androidx.compose.material.icons.Icons.Filled.People, Color(0xFFFF9500), "Use block list", "",
                useList, { useList = it; sp("use_block_list", it) })
            SettingRow(androidx.compose.material.icons.Icons.Filled.Warning, Color(0xFFAF52DE), "Spam protection", "",
                useSpam, { useSpam = it; sp("use_spam", it) })
            if (Build.VERSION.SDK_INT >= 29) SettingRow(androidx.compose.material.icons.Icons.Filled.Public, Color(0xFF0A84FF), "Silence foreign", "Mute calls from outside +91",
                foreign, { foreign = it; sp("silence_foreign", it) })
            SettingRow(androidx.compose.material.icons.Icons.Filled.CheckCircle, Color(0xFF30B0C7), "Whitelist ($whiteCount)", "Always allowed numbers",
                onClick = onWhitelist)
        }
    }
}
