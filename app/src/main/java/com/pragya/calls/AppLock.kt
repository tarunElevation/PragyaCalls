package com.pragya.calls

import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner

object AppLock {
    var lastStop = 0L

    private fun sp(ctx: Context) = ctx.getSharedPreferences("pragya_settings", Context.MODE_PRIVATE)
    fun mode(ctx: Context): String = sp(ctx).getString("app_lock", "none") ?: "none"
    fun setMode(ctx: Context, m: String) { sp(ctx).edit().putString("app_lock", m).apply() }

    fun auth(mode: String): Int =
        if (mode == "phone" && Build.VERSION.SDK_INT >= 30) Authenticators.BIOMETRIC_WEAK or Authenticators.DEVICE_CREDENTIAL
        else Authenticators.BIOMETRIC_WEAK

    fun available(ctx: Context, mode: String): Boolean =
        BiometricManager.from(ctx).canAuthenticate(auth(mode)) == BiometricManager.BIOMETRIC_SUCCESS

    fun activity(ctx: Context): FragmentActivity? {
        var c: Context = ctx
        while (c is ContextWrapper) { if (c is FragmentActivity) return c; c = c.baseContext }
        return null
    }

    fun prompt(act: FragmentActivity, mode: String, title: String, onOk: () -> Unit) {
        try {
            val p = BiometricPrompt(act, ContextCompat.getMainExecutor(act),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { onOk() }
                })
            val b = BiometricPrompt.PromptInfo.Builder().setTitle(title).setAllowedAuthenticators(auth(mode))
            if (!(mode == "phone" && Build.VERSION.SDK_INT >= 30)) b.setNegativeButtonText("Cancel")
            p.authenticate(b.build())
        } catch (e: Exception) { }
    }
}

@Composable
fun AppLockGate() {
    val ctx = LocalContext.current
    val act = remember { AppLock.activity(ctx) } ?: return
    var locked by remember { mutableStateOf(AppLock.mode(ctx) != "none") }

    DisposableEffect(act) {
        val o = object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) { AppLock.lastStop = System.currentTimeMillis() }
            override fun onStart(owner: LifecycleOwner) {
                val away = System.currentTimeMillis() - AppLock.lastStop
                if (AppLock.lastStop > 0 && away > 30000 && AppLock.mode(act) != "none") locked = true
            }
        }
        act.lifecycle.addObserver(o)
        onDispose { act.lifecycle.removeObserver(o) }
    }

    fun ask() {
        val m = AppLock.mode(act)
        if (m == "none") { locked = false; return }
        AppLock.prompt(act, m, "Unlock PragyaCalls") { locked = false }
    }

    LaunchedEffect(locked) { if (locked) ask() }

    if (locked) {
        Dialog(
            onDismissRequest = {},
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false, usePlatformDefaultWidth = false)
        ) {
            Box(Modifier.fillMaxSize().background(Color(0xFF0E1015)), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(L("PragyaCalls is locked"), fontSize = 20.sp, color = Color.White)
                    Spacer(Modifier.height(20.dp))
                    Button(onClick = { ask() }) { Text(L("Unlock")) }
                }
            }
        }
    }
}
