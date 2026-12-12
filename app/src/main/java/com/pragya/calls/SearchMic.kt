package com.pragya.calls

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun SearchMic(onText: (String) -> Unit) {
    val ctx = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val t = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim() ?: ""
            if (t.isNotEmpty()) onText(t)
        }
    }
    IconButton(
        onClick = {
            val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (Lang.hi.value) "hi-IN" else "en-IN")
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Say a name or number")
            }
            try { launcher.launch(i) }
            catch (e: Exception) { Toast.makeText(ctx, "Voice input not available on this phone", Toast.LENGTH_SHORT).show() }
        },
        modifier = Modifier.size(36.dp)
    ) {
        Icon(Icons.Filled.Mic, "Search by voice", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
    }
}
