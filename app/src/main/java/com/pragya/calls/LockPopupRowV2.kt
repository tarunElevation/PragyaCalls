package com.pragya.calls

import androidx.compose.foundation.Image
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

@Composable
fun LockPopupRowV2() {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("pragya_settings", 0) }
    var style by remember { mutableStateOf(prefs.getInt("lock_popup_style", 3)) }
    var open by remember { mutableStateOf(false) }
    val names = listOf("Full screen", "Center card", "Bottom card", "Top banner")
    val keys = listOf("popup_full_screen", "popup_center_card", "popup_bottom_card", "popup_top_banner")
    val teal = Color(0xFF5ED3A6)
    val choose = { i: Int -> style = i; prefs.edit().putInt("lock_popup_style", i).apply() }

    SettingRow(Icons.Filled.Lock, Color(0xFF0A84FF), "Lock screen popup", names[style], onClick = { open = true })
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        title = { Text("Lock screen popup") },
        text = {
            Column {
                names.forEachIndexed { i, n ->
                    val sel = style == i
                    val resId = remember(keys[i]) { ctx.resources.getIdentifier(keys[i], "drawable", ctx.packageName) }
                    Row(
                        Modifier.fillMaxWidth().clickable { choose(i) }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = sel, onClick = null)
                        Spacer(Modifier.width(12.dp))
                        Text(n, Modifier.weight(1f))
                        Box(
                            Modifier.width(56.dp).height(100.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF111820))
                                .border(if (sel) 2.dp else 1.dp, if (sel) teal else Color(0x44FFFFFF), RoundedCornerShape(8.dp))
                        ) {
                            if (resId != 0) Image(painterResource(resId), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        }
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
