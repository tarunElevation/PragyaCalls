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
import androidx.compose.ui.unit.sp

@Composable
fun LocationSwitch() {
    val ctx = LocalContext.current
    val sc = MaterialTheme.colorScheme
    var on by remember { mutableStateOf(LocationConsent.enabled(ctx)) }
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(L("Share location during call"), fontSize = 16.sp, color = sc.onBackground)
            Text(L("Only your choice is saved for now; location is not sent"), fontSize = 12.sp, color = sc.onSurfaceVariant)
        }
        Switch(
            checked = on,
            onCheckedChange = { v ->
                on = v
                LocationConsent.setEnabled(ctx, v)
                if (v && ctx.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    (ctx as? android.app.Activity)?.requestPermissions(
                        arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION), 79
                    )
                }
            }
        )
    }
}
