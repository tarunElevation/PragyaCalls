package com.pragya.calls

import android.Manifest
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object PeerLoc {
    class Fix(val lat: Double, val lng: Double, val acc: Double?, val fixTs: Long, val addr: String?, val map: Bitmap?)
    val peer = mutableStateOf(0)
    val ask = mutableStateOf(false)
    val allowed = mutableStateOf(false)
    val fix = mutableStateOf<Fix?>(null)
    fun set(lat: Double, lng: Double, acc: Double?, fixTs: Long, addr: String?, map: Bitmap?) {
        fix.value = Fix(lat, lng, acc, fixTs, addr, map)
    }
    fun pause() { fix.value = null }
    fun clear() {
        fix.value = null
        peer.value = 0
        ask.value = false
        allowed.value = false
    }
}

private fun locPerms(): Array<String> {
    val p = arrayListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    if (Build.VERSION.SDK_INT >= 33) p.add(Manifest.permission.POST_NOTIFICATIONS)
    return p.toTypedArray()
}

@Composable
fun LocationConsentDialog2() {
    val ctx = LocalContext.current
    LocationShare.register(ctx)
    var show by remember {
        mutableStateOf(!LocationConsent.shown(ctx) || (LocationConsent.mode(ctx) != 0 && !LocationConsent.hasFine(ctx)))
    }
    var pendingMode by remember { mutableStateOf<Int?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val requested = pendingMode
        if (requested != null) {
            val allowed = result[Manifest.permission.ACCESS_FINE_LOCATION] == true
            LocationConsent.setMode(ctx, if (allowed) requested else 0)
            if (!allowed) android.widget.Toast.makeText(ctx, "Precise location permission was not granted. Location sharing stays off.", android.widget.Toast.LENGTH_LONG).show()
            pendingMode = null
            show = false
        }
    }
    if (!show) return
    val pick: (Int) -> Unit = { m ->
        if (m == 0 || LocationConsent.hasFine(ctx)) {
            LocationConsent.setMode(ctx, m)
            show = false
        } else {
            pendingMode = m
            launcher.launch(locPerms())
        }
    }
    AlertDialog(
        onDismissRequest = { },
        title = { Text(L("Share location during calls?")) },
        text = {
            Column {
                Text(L("During a call, your live location is shown to the other person only if they also use Pragya Calls. It is shared only while the call is on and stops when the call ends. You can change this any time in Settings."), fontSize = 14.sp)
                Spacer(Modifier.height(12.dp))
                Button(onClick = { pick(2) }, modifier = Modifier.fillMaxWidth()) { Text(L("Share automatically")) }
                Spacer(Modifier.height(8.dp))
                Button(onClick = { pick(1) }, modifier = Modifier.fillMaxWidth()) { Text(L("Ask me on each call")) }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { pick(0) }, modifier = Modifier.fillMaxWidth()) { Text(L("Not now")) }
            }
        },
        confirmButton = { }
    )
}

@Composable
fun LocationModePicker() {
    val ctx = LocalContext.current
    val sc = MaterialTheme.colorScheme
    var mode by remember { mutableStateOf(LocationConsent.mode(ctx)) }
    var pendingMode by remember { mutableStateOf<Int?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val requested = pendingMode
        if (requested != null) {
            val allowed = result[Manifest.permission.ACCESS_FINE_LOCATION] == true
            mode = if (allowed) requested else LocationConsent.mode(ctx)
            if (allowed) LocationConsent.setMode(ctx, requested)
            else android.widget.Toast.makeText(ctx, "Precise location permission is required. Sharing remains off.", android.widget.Toast.LENGTH_LONG).show()
            pendingMode = null
        }
    }
    Column(Modifier.fillMaxWidth()) {
        Text(L("Share location during calls"), fontSize = 16.sp, color = sc.onBackground)
        Text(L("Shared only during a call, only with Pragya Calls users, and stops when the call ends."), fontSize = 12.sp, color = sc.onSurfaceVariant)
        listOf(0 to "Off", 1 to "Ask me on each call", 2 to "Share automatically").forEach { (m, label) ->
            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp).clickable {
                    if (m == 0 || LocationConsent.hasFine(ctx)) {
                        mode = m
                        LocationConsent.setMode(ctx, m)
                    } else {
                        pendingMode = m
                        launcher.launch(locPerms())
                    }
                },
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = mode == m, onClick = null)
                Text(L(label), fontSize = 15.sp, color = sc.onBackground, modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}
