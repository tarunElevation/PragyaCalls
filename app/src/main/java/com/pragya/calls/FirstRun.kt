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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
            title = { Text(L("Set Pragya as your Phone & SMS app")) },
            text = { Text(L("Calls and messages in one app.\n\nAndroid will ask twice: first Phone, then SMS. Tap Yes both times.")) },
            confirmButton = { TextButton(onClick = { stage = 1 }) { Text(L("SET UP")) } },
            dismissButton = { TextButton(onClick = { finishRoles() }) { Text(L("LATER")) } }
        )
    }

    if (ready && rolesDone && !ytDone && !sp.getBoolean("yt_asked", false)) {
        val hide = { sp.edit().putBoolean("yt_asked", true).commit(); ytDone = true }
        AlertDialog(
            onDismissRequest = { hide() },
            shape = RoundedCornerShape(28.dp),
            containerColor = Color(0xFF15161C),
            icon = {
                Box(
                    Modifier.size(64.dp).clip(CircleShape).background(Color(0xFFFF0033)),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(38.dp)) }
            },
            title = {
                Text(L("Join us on YouTube"), fontWeight = FontWeight.ExtraBold, fontSize = 22.sp,
                    color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            },
            text = {
                Text(L("Help videos, new updates and quick support, all on our channel."),
                    fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color(0xFFB8BCC8),
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                Column(Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            hide()
                            try {
                                ctx.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("https://youtube.com/@tarunchauhan-q5k?si=tiy6xdLKQvp-_P1F"))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            } catch (_: Exception) {}
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF0033), contentColor = Color.White),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    ) { Text(L("Subscribe"), fontWeight = FontWeight.ExtraBold, fontSize = 17.sp) }
                    TextButton(onClick = { hide() }, modifier = Modifier.fillMaxWidth()) {
                        Text(L("Maybe later"), fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color(0xFF9AA0AE))
                    }
                }
            }
        )
    }
}
