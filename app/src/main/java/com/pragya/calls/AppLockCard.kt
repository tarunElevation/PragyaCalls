package com.pragya.calls

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AppLockCard() {
    val ctx = LocalContext.current
    val s = MaterialTheme.colorScheme
    var mode by remember { mutableStateOf(AppLock.mode(ctx)) }

    fun choose(m: String) {
        if (m == mode) return
        val act = AppLock.activity(ctx) ?: return
        if (m == "none") {
            AppLock.prompt(act, mode, "Confirm to turn off lock") { AppLock.setMode(ctx, "none"); mode = "none" }
            return
        }
        if (!AppLock.available(ctx, m)) {
            Toast.makeText(ctx, "Set a screen lock or fingerprint in phone Settings first", Toast.LENGTH_LONG).show()
            return
        }
        AppLock.prompt(act, m, "Confirm to turn on lock") { AppLock.setMode(ctx, m); mode = m }
    }

    @Composable
    fun Opt(label: String, m: String, mod: Modifier) {
        FilterChip(selected = mode == m, onClick = { choose(m) }, label = { Text(label, fontSize = 13.sp) }, modifier = mod)
    }

    Card(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = s.surfaceVariant)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(L("App Lock"), fontSize = 16.sp, color = s.onSurface)
            Text(L("Ask for identity when opening PragyaCalls. Incoming calls are never locked."), fontSize = 12.sp, color = s.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Opt("None", "none", Modifier.weight(1f))
                Opt("Biometric", "bio", Modifier.weight(1f))
                Opt("Phone lock", "phone", Modifier.weight(1f))
            }
        }
    }
}
