package com.pragya.calls

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay

@Composable
fun FirstRunGate() {
    val ctx = LocalContext.current
    val sp = remember { ctx.getSharedPreferences("firstrun", Context.MODE_PRIVATE) }
    var ready by remember { mutableStateOf(false) }
    var rolesDone by remember { mutableStateOf(sp.getBoolean("roles_asked", false)) }
    var ytDone by remember { mutableStateOf(sp.getBoolean("yt_asked", false)) }
    var stage by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        while (!Profile.isDone(ctx)) delay(500)
        ready = true
    }

    fun rm(): RoleManager? = if (Build.VERSION.SDK_INT >= 29) ctx.getSystemService(RoleManager::class.java) else null
    fun finishRoles() {
        sp.edit().putBoolean("roles_asked", true).apply()
        rolesDone = true
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { stage++ }
    LaunchedEffect(stage) {
        val r = rm()
        when (stage) {
            1 -> {
                if (r != null && r.isRoleAvailable(RoleManager.ROLE_DIALER) && !r.isRoleHeld(RoleManager.ROLE_DIALER))
                    launcher.launch(r.createRequestRoleIntent(RoleManager.ROLE_DIALER))
                else stage = 2
            }
            2 -> {
                if (r != null && r.isRoleAvailable(RoleManager.ROLE_SMS) && !r.isRoleHeld(RoleManager.ROLE_SMS))
                    launcher.launch(r.createRequestRoleIntent(RoleManager.ROLE_SMS))
                else stage = 3
            }
            3 -> finishRoles()
        }
    }

    if (ready && !rolesDone && stage == 0) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("Set Pragya as your Phone & SMS app") },
            text = { Text("कॉल और मैसेज दोनों एक ही ऐप में।\nCalls and messages in one app.\n\nAndroid दो बार पूछेगा: पहले Phone, फिर SMS। दोनों में Yes दबाएँ।") },
            confirmButton = { TextButton(onClick = { stage = 1 }) { Text("SET UP") } },
            dismissButton = { TextButton(onClick = { finishRoles() }) { Text("LATER") } }
        )
    }

    if (ready && rolesDone && !ytDone) {
        AlertDialog(
            onDismissRequest = { sp.edit().putBoolean("yt_asked", true).apply(); ytDone = true },
            title = { Text("📺 Subscribe on YouTube") },
            text = { Text("कोई दिक्कत हो तो हमारे चैनल पर संपर्क करें। अपडेट और हेल्प वीडियो वहीं मिलेंगे।\n\nAny problem? Contact us on our channel. Updates and help videos are posted there.") },
            confirmButton = {
                TextButton(onClick = {
                    sp.edit().putBoolean("yt_asked", true).apply()
                    ytDone = true
                    try {
                        ctx.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse("https://youtube.com/@tarunchauhan-q5k?si=tiy6xdLKQvp-_P1F"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    } catch (_: Exception) {}
                }) { Text("SUBSCRIBE") }
            },
            dismissButton = {
                TextButton(onClick = { sp.edit().putBoolean("yt_asked", true).apply(); ytDone = true }) { Text("LATER") }
            }
        )
    }
}
