package com.pragya.calls

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun PopupPreview(style: Int, selected: Boolean, onClick: () -> Unit) {
    val accent = Color(0xFF5DD6B0)
    val mock = if (selected) accent else Color(0xFF8FA3AD)
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier.width(60.dp).height(106.dp)
            .clip(shape)
            .background(Color(0xFF10161C))
            .border(if (selected) 2.dp else 1.dp, if (selected) accent else Color(0xFF5A6670), shape)
            .clickable { onClick() }
    ) {
        val r = RoundedCornerShape(4.dp)
        when (style) {
            0 -> Box(Modifier.fillMaxSize().padding(5.dp).background(mock, r))
            1 -> Box(Modifier.align(Alignment.Center).fillMaxWidth().height(46.dp).padding(horizontal = 6.dp).background(mock, r))
            2 -> Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(46.dp).padding(start = 6.dp, end = 6.dp, bottom = 6.dp).background(mock, r))
            else -> Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(22.dp).padding(start = 6.dp, end = 6.dp, top = 6.dp).background(mock, r))
        }
    }
}

@Composable
fun LockPopupRowV2() {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("pragya_settings", 0) }
    var style by remember { mutableStateOf(prefs.getInt("lock_popup_style", 3)) }
    var open by remember { mutableStateOf(false) }
    val names = listOf("Full screen", "Center card", "Bottom card", "Top banner")
    fun pick(i: Int) { style = i; prefs.edit().putInt("lock_popup_style", i).apply() }
    SettingRow(Icons.Filled.Lock, Color(0xFF0A84FF), "Lock screen popup", names[style], onClick = { open = true })
    RetroToneRow()
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        title = { Text("Lock screen popup") },
        text = {
            Column {
                names.forEachIndexed { i, n ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 6.dp).clickable { pick(i) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = style == i, onClick = { pick(i) })
                        Text(n, Modifier.weight(1f))
                        PopupPreview(i, style == i) { pick(i) }
                    }
                }
                if (android.os.Build.VERSION.SDK_INT >= 34 && !ctx.getSystemService(android.app.NotificationManager::class.java).canUseFullScreenIntent()) {
                    TextButton(onClick = {
                        try { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, android.net.Uri.parse("package:" + ctx.packageName))) } catch (_: Exception) {}
                    }) { Text("Allow lock screen popup") }
                }
            }
        },
        confirmButton = { TextButton(onClick = { open = false }) { Text("DONE") } }
    )
}
