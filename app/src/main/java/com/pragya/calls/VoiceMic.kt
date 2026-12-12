package com.pragya.calls

import android.app.Activity
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val YES = listOf("yes", "yeah", "yep", "haan", "हाँ", "हां", "हा", "call", "कॉल", "लगाओ")
private val NO = listOf("no", "nahi", "nahin", "नहीं", "नही", "cancel", "stop", "मत")
private val POLICE = listOf("police", "पुलिस", "पोलिस", "thana", "थाना")
private val AMB = listOf("ambulance", "ambulence", "एम्बुलेंस", "एंबुलेंस", "अम्बुलेंस")

private fun has(t: String, l: List<String>) = l.any { t.contains(it) }

private fun listenIntent(): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
    putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (Lang.hi.value) "hi-IN" else "en-IN")
    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
    putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak now")
}

@Composable
fun MicButton(contacts: List<Contact>, onNumber: (String) -> Unit) {
    val ctx = LocalContext.current
    var pending by remember { mutableStateOf<String?>(null) }
    var mode by remember { mutableStateOf("cmd") }
    val holder = remember { arrayOfNulls<ActivityResultLauncher<Intent>>(1) }

    fun listen() {
        try { holder[0]?.launch(listenIntent()) }
        catch (e: Exception) { Toast.makeText(ctx, "Voice input not available", Toast.LENGTH_SHORT).show() }
    }
    fun callNow(num: String) {
        try {
            ctx.startActivity(Intent(Intent.ACTION_CALL, Uri.parse("tel:$num")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) { Toast.makeText(ctx, "Cannot call", Toast.LENGTH_SHORT).show() }
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val all = (res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS) ?: arrayListOf<String>()).map { it.lowercase().trim() }
        val picked: String? = if (mode == "ans") {
            all.firstOrNull { has(it, NO) } ?: all.firstOrNull { has(it, YES) }
        } else {
            all.firstOrNull { has(it, POLICE) || has(it, AMB) }
                ?: all.firstOrNull { a -> contacts.any { c -> c.name.length > 1 && a.contains(c.name.lowercase()) } }
        }
        val text = picked ?: all.firstOrNull() ?: ""
        val wasAnswer = mode == "ans"
        mode = "cmd"
        if (res.resultCode == Activity.RESULT_OK && text.isNotEmpty()) {
            if (wasAnswer) {
                if (has(text, NO)) pending = null
                else if (has(text, YES)) {
                    val k = pending
                    pending = null
                    if (k != null) callNow(if (k == "police") "112" else "108")
                }
            } else {
                val kind = when {
                    has(text, POLICE) -> "police"
                    has(text, AMB) -> "ambulance"
                    else -> null
                }
                if (kind != null) {
                    pending = kind
                    try { ToneGenerator(AudioManager.STREAM_MUSIC, 100).startTone(ToneGenerator.TONE_PROP_BEEP, 400) } catch (e: Exception) { }
                    mode = "ans"
                    listen()
                } else {
                    val digits = text.filter { it.isDigit() }
                    val spoken = text.removePrefix("call ").trim()
                    val c = contacts.firstOrNull { it.name.lowercase().contains(spoken) }
                    if (digits.length >= 3) onNumber(digits)
                    else if (c != null) onNumber(c.number.filter { it.isDigit() || it == '+' })
                    else Toast.makeText(ctx, "Not found: $text", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    holder[0] = launcher

    IconButton(onClick = { mode = "cmd"; listen() }) {
        Icon(Icons.Filled.Mic, "Voice", tint = Color(0xFF64B5F6))
    }

    pending?.let { k ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(L("Emergency")) },
            text = { Text(if (k == "police") "Do you want me to call the police?" else "Do you want me to call an ambulance?") },
            confirmButton = {
                TextButton(onClick = { pending = null; callNow(if (k == "police") "112" else "108") }) { Text(L("Yes, call")) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        val q = if (k == "police") "police station" else "hospital"
                        try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(q))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: Exception) { }
                    }) { Text(L("Map")) }
                    TextButton(onClick = { pending = null }) { Text(L("No")) }
                }
            }
        )
    }
}
