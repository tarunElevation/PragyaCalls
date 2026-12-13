package com.pragya.calls

import androidx.compose.ui.Alignment
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
fun ProtectionHub() {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val prefs = remember { context.getSharedPreferences("pragya_protection", Context.MODE_PRIVATE) }
    val spamPrefs = remember { context.getSharedPreferences("pragya_spam", Context.MODE_PRIVATE) }

    val roleManager = remember {
        if (Build.VERSION.SDK_INT >= 29)
            context.getSystemService(RoleManager::class.java)
        else null
    }

    var screeningEnabled by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT >= 29 &&
                roleManager?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true
        )
    }

    val roleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        screeningEnabled =
            Build.VERSION.SDK_INT >= 29 &&
                roleManager?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true
    }

    var screened by remember { mutableStateOf(prefs.getInt("screened_count", 0)) }
    var lastCheck by remember { mutableStateOf(prefs.getLong("last_screen_time", 0L)) }
    var spamCount by remember {
        mutableStateOf((spamPrefs.getStringSet("nums", emptySet()) ?: emptySet()).size)
    }

    LaunchedEffect(roleManager) {
        while (true) {
            screeningEnabled = Build.VERSION.SDK_INT >= 29 &&
                roleManager?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true
            screened = prefs.getInt("screened_count", 0)
            lastCheck = prefs.getLong("last_screen_time", 0L)
            spamCount = (spamPrefs.getStringSet("nums", emptySet()) ?: emptySet()).size
            delay(700)
        }
    }

    var blocked by remember {
        mutableStateOf(prefs.getStringSet("manual_block_list", emptySet())?.toSet() ?: emptySet())
    }
    var white by remember {
        mutableStateOf(prefs.getStringSet("whitelist_numbers", emptySet())?.toSet() ?: emptySet())
    }
    var showBlock by remember { mutableStateOf(false) }
    var showWhite by remember { mutableStateOf(false) }

    if (showBlock) {
        ShieldNumberDialog(
            title = "My block list",
            hint = "When Call Screening is on, these numbers are rejected.",
            numbers = blocked,
            onChange = {
                blocked = it
                prefs.edit().putStringSet("manual_block_list", it).apply()
            },
            onClose = { showBlock = false }
        )
    }
    if (showWhite) {
        ShieldNumberDialog(
            title = "Whitelist",
            hint = "These numbers are always allowed, even if blocked or reported as spam.",
            numbers = white,
            onChange = {
                white = it
                prefs.edit().putStringSet("whitelist_numbers", it).apply()
            },
            onClose = { showWhite = false }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(cs.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { ShieldBanner(screeningEnabled, lastCheck) }
        item { ShieldStatsCard(screeningEnabled, blocked.size, spamCount, screened) }
        item { ShieldCheckerCard() }
        item { ShieldLinkCard() }
        item { ShieldBlockCard(blocked) { showBlock = true } }
        item {
            ShieldSettingsCard(
                screeningEnabled = screeningEnabled,
                screeningCanToggle = Build.VERSION.SDK_INT >= 29 &&
                    (screeningEnabled || roleManager?.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) == true),
                onScreeningToggle = {
                    if (screeningEnabled) {
                        context.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
                    } else if (Build.VERSION.SDK_INT >= 29 &&
                        roleManager?.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) == true
                    ) {
                        roleLauncher.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING))
                    }
                },
                whiteCount = white.size,
                onWhitelist = { showWhite = true }
            )
        }
        item {
            var showHow by remember { mutableStateOf(false) }
            if (showHow) AlertDialog(
                onDismissRequest = { showHow = false },
                title = { Text(L("How protection works")) },
                text = {
                    Text(
                        "\u2022 " + L("Whitelisted numbers always ring.") + "\n" +
                        "\u2022 " + L("Block list and spam reports are rejected.") + "\n" +
                        "\u2022 " + L("Block unknown rejects numbers not in your contacts.") + "\n" +
                        "\u2022 " + L("Silence foreign mutes calls from outside +91.") + "\n" +
                        "\u2022 " + L("Everything stays on this phone.")
                    )
                },
                confirmButton = { TextButton(onClick = { showHow = false }) { Text(L("DONE")) } }
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(L("Protection settings"), fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = { showHow = true }) { Icon(Icons.Filled.Info, null) }
            }
        }
    }
}
