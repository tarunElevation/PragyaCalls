package com.pragya.calls

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject

private val PRAGYA_BACKUP_PREFS = listOf(
    "pragya", "pragya_notes", "pragya_protection", "pragya_settings",
    "pragya_social", "pragya_spam", "profile"
)

private fun createPragyaBackup(ctx: Context): String {
    val root = JSONObject()
    root.put("format", "PragyaCallsBackup")
    root.put("version", 1)
    root.put("createdAt", System.currentTimeMillis())
    val all = JSONObject()
    PRAGYA_BACKUP_PREFS.forEach { name ->
        val prefs = ctx.getSharedPreferences(name, Context.MODE_PRIVATE)
        val values = JSONObject()
        prefs.all.forEach { (key, value) ->
            val item = JSONObject()
            when (value) {
                is String -> { item.put("type", "string"); item.put("value", value) }
                is Boolean -> { item.put("type", "boolean"); item.put("value", value) }
                is Int -> { item.put("type", "int"); item.put("value", value) }
                is Long -> { item.put("type", "long"); item.put("value", value) }
                is Float -> { item.put("type", "float"); item.put("value", value.toDouble()) }
                is Set<*> -> {
                    item.put("type", "strings")
                    val arr = JSONArray()
                    value.filterIsInstance<String>().forEach { arr.put(it) }
                    item.put("value", arr)
                }
            }
            if (item.has("type")) values.put(key, item)
        }
        all.put(name, values)
    }
    root.put("preferences", all)
    return root.toString(2)
}

private fun restorePragyaBackup(ctx: Context, raw: String): Pair<Int, Int> {
    val root = JSONObject(raw)
    require(root.optString("format") == "PragyaCallsBackup") { "यह PragyaCalls बैकअप फ़ाइल नहीं है।" }
    require(root.optInt("version") == 1) { "यह बैकअप संस्करण समर्थित नहीं है।" }
    val all = root.getJSONObject("preferences")
    var restored = 0
    var skipped = 0
    PRAGYA_BACKUP_PREFS.forEach { name ->
        if (!all.has(name)) return@forEach
        val values = all.getJSONObject(name)
        val editor = ctx.getSharedPreferences(name, Context.MODE_PRIVATE).edit()
        val keys = values.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            try {
                val item = values.getJSONObject(key)
                when (item.getString("type")) {
                    "string" -> editor.putString(key, item.getString("value"))
                    "boolean" -> editor.putBoolean(key, item.getBoolean("value"))
                    "int" -> editor.putInt(key, item.getInt("value"))
                    "long" -> editor.putLong(key, item.getLong("value"))
                    "float" -> editor.putFloat(key, item.getDouble("value").toFloat())
                    "strings" -> {
                        val arr = item.getJSONArray("value")
                        val set = linkedSetOf<String>()
                        for (i in 0 until arr.length()) set.add(arr.getString(i))
                        editor.putStringSet(key, set)
                    }
                    else -> { skipped++; continue }
                }
                restored++
            } catch (_: Exception) { skipped++ }
        }
        check(editor.commit()) { "सेटिंग सहेजी नहीं जा सकीं।" }
    }
    return restored to skipped
}

@Composable
fun PragyaBackupRestoreCard() {
    val ctx = LocalContext.current
    var pendingRestore by remember { mutableStateOf(false) }
    var confirmRestore by remember { mutableStateOf<Uri?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val ok = runCatching {
                ctx.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                    it.write(createPragyaBackup(ctx))
                } ?: error("फ़ाइल नहीं लिखी जा सकी")
            }.isSuccess
            Toast.makeText(ctx, if (ok) "बैकअप सुरक्षित हो गया" else "बैकअप नहीं बन सका", Toast.LENGTH_LONG).show()
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) confirmRestore = uri
    }

    if (confirmRestore != null) {
        AlertDialog(
            onDismissRequest = { confirmRestore = null },
            title = { Text("बैकअप वापस लाएँ?") },
            text = { Text("यह PragyaCalls की सुरक्षित की गई सेटिंग, नोट, ब्लॉक सूची और स्थानीय पसंद को मौजूदा जानकारी में मिलाएगा। फ़ोन के संपर्क और कॉल सूची नहीं बदलेंगे।") },
            confirmButton = {
                TextButton(onClick = {
                    val uri = confirmRestore
                    confirmRestore = null
                    val result = runCatching {
                        val raw = ctx.contentResolver.openInputStream(uri!!)?.bufferedReader()?.use { it.readText() }
                            ?: error("फ़ाइल पढ़ी नहीं जा सकी")
                        restorePragyaBackup(ctx, raw)
                    }
                    val msg = result.fold(
                        { "वापस आई जानकारी: ${it.first}; छोड़ी गई: ${it.second}. कुछ बदलाव लागू करने के लिए ऐप फिर खोलें।" },
                        { it.message ?: "बैकअप वापस नहीं आ सका" }
                    )
                    Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
                }) { Text("वापस लाएँ") }
            },
            dismissButton = { TextButton(onClick = { confirmRestore = null }) { Text("रद्द करें") } }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("इस फ़ोन में सुरक्षित PragyaCalls जानकारी का बैकअप बनाएँ या पहले से बनी फ़ाइल वापस लाएँ।", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(
            onClick = { exportLauncher.launch("PragyaCalls-Backup.json") },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Filled.Backup, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("बैकअप बनाएँ")
        }
        OutlinedButton(
            onClick = { importLauncher.launch(arrayOf("application/json", "text/*")) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Filled.Restore, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("बैकअप वापस लाएँ")
        }
    }
}
