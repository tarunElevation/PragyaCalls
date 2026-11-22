package com.pragya.calls

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

const val UPDATE_URL = "https://github.com/tarunElevation/PragyaCalls/releases/download/latest/update.json"

class UpdateInfo(val code: Long, val name: String, val apk: String, val notes: String)

private fun fetchUpdate(ctx: android.content.Context): UpdateInfo? {
    return try {
        val conn = URL(UPDATE_URL).openConnection() as HttpURLConnection
        conn.connectTimeout = 8000
        conn.readTimeout = 8000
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
        conn.inputStream.use { i -> f.outputStream().use { o -> i.copyTo(o) } }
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
    val scope = rememberCoroutineScope()
    var info by remember { mutableStateOf<UpdateInfo?>(null) }
    var busy by remember { mutableStateOf(false) }
    var dismissed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        info = withContext(Dispatchers.IO) { fetchUpdate(ctx) }
    }
    val u = info
    if (u == null || dismissed) return
    AlertDialog(
        onDismissRequest = { if (!busy) dismissed = true },
        title = { Text("नया अपडेट उपलब्ध · v" + u.name) },
        text = { Text(if (busy) "डाउनलोड हो रहा है, कृपया रुकिए..." else u.notes) },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                if (!ctx.packageManager.canRequestPackageInstalls()) {
                    Toast.makeText(ctx, "इस ऐप को इंस्टॉल की इजाज़त दीजिए, फिर वापस आकर Update दबाइए", Toast.LENGTH_LONG).show()
                    ctx.startActivity(
                        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + ctx.packageName))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                } else {
                    busy = true
                    scope.launch {
                        val f = withContext(Dispatchers.IO) { downloadApk(ctx, u.apk) }
                        busy = false
                        if (f == null) {
                            Toast.makeText(ctx, "डाउनलोड नहीं हो पाया, नेट चेक करके फिर कोशिश कीजिए", Toast.LENGTH_LONG).show()
                        } else {
                            dismissed = true
                            installApk(ctx, f)
                        }
                    }
                }
            }) { Text("Update") }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = { dismissed = true }) { Text("बाद में") }
        }
    )
}
