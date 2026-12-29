package com.pragya.calls

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.unit.sp

@Composable
fun AnnounceSwitch() {
    val ctx = LocalContext.current
    val sc = MaterialTheme.colorScheme
    val prefs = remember { ctx.getSharedPreferences("pragya_settings", 0) }
    var on by remember { mutableStateOf(prefs.getBoolean("announce_calls", false) && ctx.checkSelfPermission(android.Manifest.permission.READ_CONTACTS) == android.content.pm.PackageManager.PERMISSION_GRANTED) }
    val contactsPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        on = granted
        prefs.edit().putBoolean("announce_calls", granted).apply()
    }
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(L("Call announcer"), fontSize = 16.sp, color = sc.onBackground)
            Text(L("Speak the saved name when a call comes in"), fontSize = 12.sp, color = sc.onSurfaceVariant)
        }
        Switch(
            checked = on,
            onCheckedChange = { v ->
                if (v && ctx.checkSelfPermission(android.Manifest.permission.READ_CONTACTS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    contactsPermission.launch(android.Manifest.permission.READ_CONTACTS)
                } else {
                    on = v
                    prefs.edit().putBoolean("announce_calls", v).apply()
                }
            }
        )
    }
}
