package com.pragya.calls

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

object LocationConsent {
    private fun prefs(c: Context) = c.getSharedPreferences("pragya_settings", 0)
    fun shown(c: Context) = prefs(c).getBoolean("loc_consent_shown", false)
    fun enabled(c: Context) = prefs(c).getBoolean("share_location", false)
    fun markShown(c: Context) = prefs(c).edit().putBoolean("loc_consent_shown", true).apply()
    fun setEnabled(c: Context, v: Boolean) = prefs(c).edit().putBoolean("share_location", v).apply()
    fun mode(c: Context): Int = prefs(c).getInt("loc_mode", if (prefs(c).getBoolean("share_location", false)) 2 else 0)
    fun setMode(c: Context, m: Int) {
        prefs(c).edit().putInt("loc_mode", m).putBoolean("share_location", m != 0).putBoolean("loc_consent_shown", true).apply()
    }
    fun hasFine(c: Context) =
        c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
}

@Composable
fun LocationConsentDialog() {
    val ctx = LocalContext.current
    LocationShare.register(ctx)
    var show by remember {
        mutableStateOf(!LocationConsent.shown(ctx) || (LocationConsent.enabled(ctx) && !LocationConsent.hasFine(ctx)))
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }
    if (!show) return
    AlertDialog(
        onDismissRequest = { },
        title = { Text(L("Location during call")) },
        text = { Text(L("Your precise location will be shown to the person you call if they have Pragya Calls. It is shared only during the call.")) },
        confirmButton = {
            TextButton(onClick = {
                LocationConsent.markShown(ctx)
                LocationConsent.setEnabled(ctx, true)
                val p = arrayListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                if (Build.VERSION.SDK_INT >= 33) p.add(Manifest.permission.POST_NOTIFICATIONS)
                launcher.launch(p.toTypedArray())
                show = false
            }) { Text(L("Allow")) }
        },
        dismissButton = {
            TextButton(onClick = {
                LocationConsent.markShown(ctx)
                LocationConsent.setEnabled(ctx, false)
                show = false
            }) { Text(L("Not now")) }
        }
    )
}
