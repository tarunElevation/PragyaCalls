package com.pragya.calls

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

const val UPDATE_URL = "https://github.com/tarunElevation/PragyaCalls/releases/download/latest/update.json"

class UpdateInfo(val code: Long, val name: String, val apk: String, val notes: String)

private var gateChecked = false
private val gateInfo = mutableStateOf<UpdateInfo?>(null)
private val gateBusy = mutableStateOf(false)
private val gateProgress = mutableIntStateOf(0)
private val gateDismissed = mutableStateOf(false)
private val gateScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

private fun fetchUpdate(ctx: android.content.Context): UpdateInfo? {
    return try {
        val conn = URL(UPDATE_URL + "?t=" + System.currentTimeMillis()).openConnection() as HttpURLConnection
        conn.useCaches = false
        conn.instanceFollowRedirects = true
        conn.setRequestProperty("User-Agent", "PragyaCalls")
        conn.setRequestProperty("Cache-Control", "no-cache")
        conn.connectTimeout = 15000
        conn.readTimeout = 15000
        val txt = conn.inputStream.bufferedReader().use { it.readText() }
        val j = JSONObject(txt)
        val cur = PackageInfoCompat.getLongVersionCode(ctx.packageManager.getPackageInfo(ctx.packageName, 0))
        val code = j.getLong("versionCode")
        if (code > cur) UpdateInfo(code, j.optString("versionName"), j.getString("apk"), j.optString("notes")) else null
    } catch (e: Exception) {
        null
    }
}

private fun downloadApk(ctx: android.content.Context, url: String): File? {
    return try {
        val f = File(ctx.cacheDir, "update.apk")
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15000
        conn.readTimeout = 30000
        if (conn.responseCode != 200) return null
        val total = conn.contentLengthLong
        gateProgress.intValue = if (total > 0) 0 else -1
        conn.inputStream.use { i ->
            f.outputStream().use { o ->
                val buf = ByteArray(16384)
                var done = 0L
                var lastP = -1
                while (true) {
                    val n = i.read(buf)
                    if (n == -1) break
                    o.write(buf, 0, n)
                    done += n
                    if (total > 0) {
                        val p = (done * 100 / total).toInt()
                        if (p != lastP) { lastP = p; gateProgress.intValue = p }
                    }
                }
            }
        }
        f
    } catch (e: Exception) {
        null
    }
}

private fun installApk(ctx: android.content.Context, f: File) {
    val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)
    val i = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, "application/vnd.android.package-archive")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    ctx.startActivity(i)
}

@Composable
fun UpdateGate() {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) {
        while (true) {
            if (!gateBusy.value) {
                val r = withContext(Dispatchers.IO) { fetchUpdate(ctx) }
                if (r != null) {
                    if (gateInfo.value?.code != r.code) gateDismissed.value = false
                    gateInfo.value = r
                }
            }
            delay(20000)
        }
    }
    val u = gateInfo.value
    if (u == null || gateDismissed.value) return
    val busy = gateBusy.value
    val p = gateProgress.intValue
    val appCtx = ctx.applicationContext

    AlertDialog(
        onDismissRequest = { if (!busy) gateDismissed.value = true },
        title = { Text("NEW UPDATE AVAILABLE · v" + u.name, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) },
        text = {
            Column {
                if (!busy) {
                    Text(u.notes, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                } else {
                    Text(if (p >= 0) "DOWNLOADING... $p%" else "DOWNLOADING...", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    if (p >= 0) {
                        LinearProgressIndicator(
                            progress = { p / 100f },
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                if (!appCtx.packageManager.canRequestPackageInstalls()) {
                    Toast.makeText(ctx, "Allow install permission, then come back and tap Update", Toast.LENGTH_LONG).show()
                    ctx.startActivity(
                        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + appCtx.packageName))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                } else {
                    gateBusy.value = true
                    gateProgress.intValue = 0
                    gateScope.launch {
                        val f = withContext(Dispatchers.IO) { downloadApk(appCtx, u.apk) }
                        gateBusy.value = false
                        if (f == null) {
                            Toast.makeText(appCtx, "Download failed. Check internet and try again", Toast.LENGTH_LONG).show()
                        } else {
                            gateDismissed.value = true
                            installApk(appCtx, f)
                        }
                    }
                }
            }) { Text("Update") }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = { gateDismissed.value = true }) { Text("Later") }
        }
    )
}
