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
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

private const val UPDATE_URL = "https://github.com/tarunElevation/PragyaCalls/releases/download/latest/update.json"

private data class UpdateInfo(
    val code: Long,
    val name: String,
    val apk: String,
    val notes: String
)

private data class UpdateCheck(
    val update: UpdateInfo?,
    val current: Long,
    val latest: Long,
    val error: String? = null
)

private const val UPDATE_PREFS = "pragya_update_gate"
private const val DEFERRED_VERSION = "deferred_version_code"

private fun deferUpdate(ctx: android.content.Context, code: Long) {
    ctx.getSharedPreferences(UPDATE_PREFS, android.content.Context.MODE_PRIVATE)
        .edit().putLong(DEFERRED_VERSION, code).apply()
}

private fun isDeferred(ctx: android.content.Context, code: Long): Boolean =
    ctx.getSharedPreferences(UPDATE_PREFS, android.content.Context.MODE_PRIVATE)
        .getLong(DEFERRED_VERSION, 0L) >= code

private val gateInfo = mutableStateOf<UpdateInfo?>(null)
private val gateMessage = mutableStateOf<String?>(null)
private val gateBusy = mutableStateOf(false)
private val gateProgress = mutableIntStateOf(0)
private val gateDismissed = mutableStateOf(false)
private val gateScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

private fun fetchUpdate(ctx: android.content.Context): UpdateCheck {
    var conn: HttpURLConnection? = null
    return try {
        val current = PackageInfoCompat.getLongVersionCode(
            ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        )
        conn = URL(UPDATE_URL + "?t=" + System.currentTimeMillis())
            .openConnection() as HttpURLConnection
        conn.connectTimeout = 20000
        conn.readTimeout = 20000
        conn.useCaches = false
        conn.instanceFollowRedirects = true
        conn.setRequestProperty("User-Agent", "PragyaCalls-Android")
        conn.setRequestProperty("Cache-Control", "no-cache")
        val response = conn.responseCode
        if (response != 200) {
            return UpdateCheck(null, current, 0, "Update server HTTP $response")
        }
        val json = conn.inputStream.bufferedReader().use { it.readText() }
        val obj = JSONObject(json)
        val latest = obj.getLong("versionCode")
        val name = obj.optString("versionName", latest.toString())
        val apk = obj.getString("apk")
        if (!apk.startsWith("https://")) {
            return UpdateCheck(null, current, latest, "Invalid APK download URL")
        }
        val update = if (latest > current) {
            UpdateInfo(latest, name, apk, obj.optString("notes", "New PragyaCalls update available"))
        } else null
        UpdateCheck(update, current, latest)
    } catch (e: Exception) {
        UpdateCheck(null, 0, 0, e.message ?: e.javaClass.simpleName)
    } finally {
        conn?.disconnect()
    }
}

private suspend fun downloadApk(ctx: android.content.Context, url: String, expectedCode: Long): File? =
    withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val target = File(ctx.cacheDir, "pragya_update.apk")
            val temp = File(ctx.cacheDir, "pragya_update.apk.part")
            conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 20000
            conn.readTimeout = 60000
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", "PragyaCalls-Android")
            if (conn.responseCode != 200) return@withContext null
            val total = conn.contentLengthLong
            var done = 0L
            gateProgress.intValue = if (total > 0) 0 else -1
            conn.inputStream.use { input ->
                temp.outputStream().use { output ->
                    val buffer = ByteArray(16384)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        done += count
                        if (total > 0) {
                            gateProgress.intValue = (done * 100 / total).toInt()
                        }
                    }
                }
            }
            if (temp.length() < 100000) {
                temp.delete()
                return@withContext null
            }
            @Suppress("DEPRECATION")
            val downloadedInfo = ctx.packageManager.getPackageArchiveInfo(temp.absolutePath, 0)
            if (downloadedInfo == null || downloadedInfo.packageName != ctx.packageName ||
                PackageInfoCompat.getLongVersionCode(downloadedInfo) < expectedCode) {
                temp.delete()
                return@withContext null
            }
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            target
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

private fun installApk(ctx: android.content.Context, file: File) {
    val uri = FileProvider.getUriForFile(
        ctx, ctx.packageName + ".fileprovider", file
    )
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, "application/vnd.android.package-archive")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    ctx.startActivity(intent)
}

@Composable
fun UpdateGate() {
    val ctx = LocalContext.current
    val appCtx = ctx.applicationContext

    LaunchedEffect(Unit) {
        while (true) {
            if (!gateBusy.value) {
                val result = withContext(Dispatchers.IO) { fetchUpdate(appCtx) }
                val update = result.update
                if (update != null) {
                    if (isDeferred(appCtx, update.code)) {
                        gateInfo.value = null
                        gateMessage.value = null
                        gateDismissed.value = true
                    } else {
                        if (gateInfo.value?.code != update.code) {
                            gateDismissed.value = false
                        }
                        gateInfo.value = update
                        gateMessage.value = null
                    }
                } else if (result.error != null) {
                    gateInfo.value = null
                    gateMessage.value = "Update check failed: ${result.error}"
                    gateDismissed.value = false
                } else {
                    gateInfo.value = null
                    gateMessage.value = null
                }
            }
            delay(60000)
        }
    }

    val update = gateInfo.value
    val message: String? = gateMessage.value
    if (gateDismissed.value) return

    if (update != null) {
        val busy = gateBusy.value
        val progress = gateProgress.intValue
        AlertDialog(
            onDismissRequest = { if (!busy) { deferUpdate(appCtx, update.code); gateDismissed.value = true } },
            title = { Text(L("NEW UPDATE AVAILABLE") + " · v${update.name}") },
            text = {
                Column {
                    if (busy) {
                        PhoneProgress(progress)
                    } else {
                        Text(update.notes)
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    if (!appCtx.packageManager.canRequestPackageInstalls()) {
                        Toast.makeText(ctx, "Allow install permission, then tap Update again", Toast.LENGTH_LONG).show()
                        ctx.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                Uri.parse("package:${appCtx.packageName}")
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    } else {
                        gateBusy.value = true
                        gateProgress.intValue = 0
                        gateScope.launch {
                            val file = downloadApk(appCtx, update.apk, update.code)
                    if (file != null) { gateProgress.intValue = 100; delay(600) }
                            gateBusy.value = false
                            if (file == null) {
                                Toast.makeText(appCtx, "Download failed. Check your internet and tap Update to retry.", Toast.LENGTH_LONG).show()
                            } else {
                                gateDismissed.value = true
                                try {
                                    installApk(appCtx, file)
                                } catch (e: Exception) {
                                    Toast.makeText(appCtx, "Installer error: ${e.message}", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    }
                }) { Text(if (busy) "Downloading..." else "Update") }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = {
                    deferUpdate(appCtx, update.code)
                    gateDismissed.value = true
                }) {
                    Text(L("Later"))
                }
            }
        )
    } else if (message != null) {
        AlertDialog(
            onDismissRequest = { gateDismissed.value = true },
            title = { Text(L("PragyaCalls Update Check")) },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = { gateDismissed.value = true }) {
                    Text(L("OK"))
                }
            }
        )
    }
}
