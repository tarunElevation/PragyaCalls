package com.pragya.calls

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SettingsScreen(dark: Boolean, isDefault: Boolean, onSetDefault: () -> Unit, onToggle: (Boolean) -> Unit, onBack: () -> Unit) {
    BackHandler { onBack() }
    val s = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("pragya_settings", 0) }
    var autoRec by remember {
        val allowed = ctx.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val saved = prefs.getBoolean("auto_record", false)
        if (saved && !allowed) prefs.edit().putBoolean("auto_record", false).apply()
        mutableStateOf(saved && allowed)
    }
    var announce by remember {
        val allowed = ctx.checkSelfPermission(android.Manifest.permission.READ_CONTACTS) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val saved = prefs.getBoolean("announce_calls", false)
        if (saved && !allowed) prefs.edit().putBoolean("announce_calls", false).apply()
        mutableStateOf(saved && allowed)
    }
    var autoRedial by remember { mutableStateOf(prefs.getBoolean("auto_redial", false)) }

    var loc by remember {
        val allowed = LocationConsent.hasFine(ctx)
        val saved = LocationConsent.enabled(ctx)
        if (saved && !allowed) LocationConsent.setEnabled(ctx, false)
        mutableStateOf(saved && allowed)
    }
    var pendingPermission by remember { mutableStateOf<String?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        when (pendingPermission) {
            "record" -> {
                val allowed = result[android.Manifest.permission.RECORD_AUDIO] == true
                autoRec = allowed
                prefs.edit().putBoolean("auto_record", allowed).apply()
                if (!allowed) android.widget.Toast.makeText(ctx, "Microphone permission is required for call recording.", android.widget.Toast.LENGTH_LONG).show()
            }
            "announce" -> {
                val allowed = result[android.Manifest.permission.READ_CONTACTS] == true
                announce = allowed
                prefs.edit().putBoolean("announce_calls", allowed).apply()
                if (!allowed) android.widget.Toast.makeText(ctx, "Contacts permission is required to speak saved caller names.", android.widget.Toast.LENGTH_LONG).show()
            }
            "location" -> {
                val allowed = result[android.Manifest.permission.ACCESS_FINE_LOCATION] == true
                loc = allowed
                LocationConsent.setEnabled(ctx, allowed)
                if (!allowed) android.widget.Toast.makeText(ctx, "Precise location permission is required for call location sharing.", android.widget.Toast.LENGTH_LONG).show()
            }
        }
        pendingPermission = null
    }
    var showTheme by remember { mutableStateOf(false) }
    if (showTheme) AlertDialog(
        onDismissRequest = { showTheme = false },
        title = { Text("Interface style", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                listOf(
                    "classic" to ("Pragya Classic" to "Current Pragya look with refreshed colors"),
                    "nothing" to ("Nothing Inspired" to "Minimal monochrome black and white"),
                    "premium" to ("Pragya Premium" to "Graphite, violet and metallic gold"),
                    "frosted" to ("Frosted Glass" to "Cool glass surfaces, translucent panels and soft highlights"),
                    "material" to ("Material You" to "Modern Android surfaces with balanced dynamic-style colors")
                ).forEach { (key, pair) ->
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            ThemePrefs.setMode(ctx, key)
                            showTheme = false
                        }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = ThemePrefs.mode == key, onClick = {
                            ThemePrefs.setMode(ctx, key)
                            showTheme = false
                        })
                        val swatch = when (key) {
                            "nothing" -> Color(0xFFEAEAEA)
                            "premium" -> Color(0xFFD8B875)
                            "frosted" -> Color(0xFF8ED8FF)
                            "material" -> Color(0xFFB9C7FF)
                            else -> Color(0xFF2E9E78)
                        }
                        Box(Modifier.size(18.dp).clip(androidx.compose.foundation.shape.CircleShape).background(swatch))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(pair.first, fontWeight = FontWeight.SemiBold)
                            Text(pair.second, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { showTheme = false }) { Text("DONE") } }
    )
    var showLang by remember { mutableStateOf(false) }
    var showMsg by remember { mutableStateOf(false) }
    var showPragyaAi by remember { mutableStateOf(false) }
    if (showPragyaAi) PragyaAiChatDialog { showPragyaAi = false }
    var showAbout by remember { mutableStateOf(false) }
    var showPhoto by remember { mutableStateOf(false) }
    var showPhotoInfo by remember { mutableStateOf(false) }
    if (showPhoto) CardDialog("My Pragya photo", { showPhoto = false }) { PragyaPhotoCard() }
    if (showPhotoInfo) AlertDialog(
        onDismissRequest = { showPhotoInfo = false },
        title = { Text(L("My Pragya photo")) },
        text = { Text(L("Pragya users you call will see this photo, even if your number is not saved. We send one SMS to your own number to verify it. Normal SMS charges may apply.")) },
        confirmButton = { TextButton(onClick = { showPhotoInfo = false }) { Text(L("DONE")) } }
    )
    var showUssd by remember { mutableStateOf(false) }
    if (showAbout) androidx.compose.ui.window.Dialog(
        onDismissRequest = { showAbout = false },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.statusBarsPadding()) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("←", fontSize = 26.sp, modifier = Modifier.clickable { showAbout = false }.padding(8.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(L("About"), fontSize = 24.sp, fontWeight = FontWeight.Bold)
                }
                Box(Modifier.weight(1f)) { AboutTab(isDefault, onSetDefault) }
            }
        }
    }
    var showLock by remember { mutableStateOf(false) }
    var showSos by remember { mutableStateOf(false) }
    var showData by remember { mutableStateOf(false) }
    var showAdmin by remember { mutableStateOf(false) }
    var isAdmin by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.getIdToken(true)
            ?.addOnSuccessListener { isAdmin = it.claims["admin"] == true }
    }
    if (showAdmin) CardDialog("Admin moderation", { showAdmin = false }) { AdminModerationCard() }
    if (showLang) LangDialog { showLang = false }
    if (showMsg) MessageSettingsDialog { showMsg = false }
    if (showLock) AppLockDialog { showLock = false }
    if (showSos) CardDialog("Emergency SOS", { showSos = false }) { ShieldSosCard() }
    if (showData) CardDialog("Data & privacy", { showData = false }) { ShieldDataCard() }
    if (showUssd) { UssdScreen { showUssd = false } } else Column(
        Modifier.fillMaxSize().background(s.background).statusBarsPadding()
            .verticalScroll(rememberScrollState())
    ) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            shape = PragyaThemeTokens.cardShape,
            colors = CardDefaults.cardColors(containerColor = s.surfaceVariant)
        ) {
            Column(Modifier.fillMaxWidth().padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("←", fontSize = 26.sp, color = s.onSurface,
                        modifier = Modifier.clickable { onBack() }.padding(end = 14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("प्रज्ञा एआई", color = s.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(L("Settings"), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = s.onSurface)
                    }
                    Surface(shape = PragyaThemeTokens.buttonShape, color = s.surface) {
                        Text(if (isDefault) "DEFAULT DIALER" else "APP SETTINGS", color = s.primary, fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp), fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("Control calls, privacy and your caller profile from one place.", color = s.onSurfaceVariant, fontSize = 13.sp)
            }
        }
        TaruTransferCard()
        SettingSection("General")
        SettingRow(Icons.Filled.Palette, Color(0xFFD8B875), "Interface style", when (ThemePrefs.mode) {
            "nothing" -> "Nothing Inspired"
            "premium" -> "Pragya Premium"
            "frosted" -> "Frosted Glass"
            "material" -> "Material You"
            else -> "Pragya Classic"
        }, onClick = { showTheme = true })
        SettingRow(Icons.Filled.DarkMode, Color(0xFF5E5CE6), "Dark mode", "", dark, onToggle)
        SettingRow(Icons.Filled.Language, Color(0xFF0A84FF), "App language", "English / हिंदी / Phone language", onClick = { showLang = true })
        SettingSection("Calls")
        SettingRow(Icons.Filled.Call, Color(0xFF34C759), "Auto redial", "Retry unanswered outgoing calls up to 3 times", autoRedial, { enabled ->
            autoRedial = enabled
            AutoRedial.set(ctx, enabled)
        })
        SettingRow(Icons.Filled.Mic, Color(0xFFFF3B30), "Auto record all calls", "Starts with a beep when a call connects", autoRec, { v ->
            if (v && ctx.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                pendingPermission = "record"
                permissionLauncher.launch(arrayOf(android.Manifest.permission.RECORD_AUDIO))
            } else {
                autoRec = v
                prefs.edit().putBoolean("auto_record", v).apply()
            }
        })
        SettingRow(Icons.Filled.RecordVoiceOver, Color(0xFFFF9500), "Call announcer", "Speak only the saved caller name", announce, { v ->
            if (v && ctx.checkSelfPermission(android.Manifest.permission.READ_CONTACTS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                pendingPermission = "announce"
                permissionLauncher.launch(arrayOf(android.Manifest.permission.READ_CONTACTS))
            } else {
                announce = v
                prefs.edit().putBoolean("announce_calls", v).apply()
            }
        })
        SettingRow(Icons.Filled.LocationOn, Color(0xFF34C759), "Share location during call", "Only with a Pragya Calls user", loc, { v ->
            if (v && ctx.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                pendingPermission = "location"
                permissionLauncher.launch(arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION))
            } else {
                loc = v
                LocationConsent.setEnabled(ctx, v)
            }
        })
        LockPopupRowV2()
        SettingSection("Pragya AI")
        SettingRow(Icons.Filled.AutoAwesome, Color(0xFFD8B875), "AI Assistant", "Hindi / English chat · cloud use requires consent", onClick = { showPragyaAi = true })
        SettingSection("Messages")
        SettingRow(Icons.Filled.Sms, Color(0xFF30B0C7), "Message settings", "OTP popup, auto-hide old OTPs", onClick = { showMsg = true })
        SettingSection("Profile")
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { SettingRow(Icons.Filled.Person, Color(0xFFFF2D55), "My Pragya photo", "Shown when you call Pragya users", onClick = { showPhoto = true }) }
            IconButton(onClick = { showPhotoInfo = true }) { Icon(Icons.Filled.Info, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        SettingSection("Backup & Restore")
    CardDialogBackupEntry()
        SettingSection("Advanced")
        SettingRow(Icons.Filled.Lock, Color(0xFF5856D6), "App Lock", "Fingerprint or phone lock", onClick = { showLock = true })
        SettingRow(Icons.Filled.Warning, Color(0xFFFF3B30), "Emergency SOS", "Trusted contacts and location SMS", onClick = { showSos = true })
        SettingRow(Icons.Filled.DeleteForever, Color(0xFF8E8E93), "Data & privacy", "Manage reports and delete data stored on this phone", onClick = { showData = true })
        if (isAdmin) SettingRow(Icons.Filled.AdminPanelSettings, Color(0xFFB9A8FF), "Admin moderation", "Review caller name suggestions and profile reports", onClick = { showAdmin = true })
        SettingSection("More apps")
        SettingRow(Icons.Filled.PlayArrow, Color(0xFFB9A8FF), "MXTc Video Player", "Optional: our video player", onClick = { openMxtc(ctx) })
        SettingSection("Tools")
        SettingRow(Icons.Filled.Dialpad, Color(0xFF34C759), "USSD codes", "Balance, IMEI, call forwarding", onClick = { showUssd = true })
        SettingSection("About")
        SettingRow(Icons.Filled.Info, Color(0xFF0A84FF), "About प्रज्ञा एआई", "TARU Transfer, Telegram, USSD codes", onClick = { showAbout = true })
        SettingSection("Help")
        SettingRow(Icons.Filled.PlayArrow, Color(0xFFFF0000), "Help videos", "Watch guides on YouTube", onClick = {
            try { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://youtube.com/@tarunchauhan-q5k?si=tiy6xdLKQvp-_P1F")).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
        })
        Spacer(Modifier.height(40.dp))
    }
}


@Composable
private fun CardDialogBackupEntry() {
    var open by remember { mutableStateOf(false) }
    SettingRow(Icons.Filled.Backup, Color(0xFF30B0C7), "Backup & Restore", "Export or restore app settings and local lists", onClick = { open = true })
    if (open) CardDialog("Backup & Restore", { open = false }) { PragyaBackupRestoreCard() }
}

@Composable
fun LangDialog(onClose: () -> Unit) {
    val ctx = LocalContext.current
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(L("App language"), fontWeight = FontWeight.Bold) },
        text = {
            Column {
                listOf("auto" to L("Phone language"), "en" to "English", "hi" to "हिंदी").forEach { (k, label) ->
                    Row(
                        Modifier.fillMaxWidth().clickable { Lang.set(ctx, k); onClose() }.padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = Lang.mode.value == k, onClick = { Lang.set(ctx, k); onClose() })
                        Spacer(Modifier.width(8.dp))
                        Text(label, fontSize = 16.sp)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(L("DONE")) } }
    )
}

@Composable
fun CardDialog(title: String, onClose: () -> Unit, content: @Composable () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(L(title), fontWeight = FontWeight.Bold) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { content() } },
        confirmButton = { TextButton(onClick = onClose) { Text(L("DONE")) } }
    )
}

@Composable
fun AppLockDialog(onClose: () -> Unit) {
    val ctx = LocalContext.current
    var mode by remember { mutableStateOf(AppLock.mode(ctx)) }
    fun choose(m: String) {
        if (m == mode) return
        val act = AppLock.activity(ctx) ?: return
        if (m == "none") {
            AppLock.prompt(act, mode, "Confirm to turn off lock") { AppLock.setMode(ctx, "none"); mode = "none" }
            return
        }
        if (!AppLock.available(ctx, m)) {
            android.widget.Toast.makeText(ctx, "Set a screen lock or fingerprint in phone Settings first", android.widget.Toast.LENGTH_LONG).show()
            return
        }
        AppLock.prompt(act, m, "Confirm to turn on lock") { AppLock.setMode(ctx, m); mode = m }
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(L("App Lock"), fontWeight = FontWeight.Bold) },
        text = {
            Column {
                listOf(
                    Triple("none", "Off", "\uD83D\uDD13"),
                    Triple("bio", "Fingerprint / Face", "\uD83D\uDC46"),
                    Triple("phone", "Phone PIN / pattern", "\uD83D\uDD22")
                ).forEach { (m, label, emoji) ->
                    Row(
                        Modifier.fillMaxWidth().clickable { choose(m) }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(emoji, fontSize = 24.sp)
                        Spacer(Modifier.width(14.dp))
                        Text(L(label), fontSize = 16.sp, modifier = Modifier.weight(1f))
                        RadioButton(selected = mode == m, onClick = { choose(m) })
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(L("DONE")) } }
    )
}

@Composable
fun LockPopupRow() {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("pragya_settings", 0) }
    var style by remember { mutableStateOf(prefs.getInt("lock_popup_style", 3)) }
    var open by remember { mutableStateOf(false) }
    val names = listOf("Full screen", "Center card", "Bottom card", "Top banner")
    SettingRow(Icons.Filled.Lock, Color(0xFF0A84FF), "Lock screen popup", names[style], onClick = { open = true })
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        title = { Text("Lock screen popup") },
        text = {
            Column {
                names.forEachIndexed { i, n ->
                    Row(Modifier.fillMaxWidth().clickable { style = i; prefs.edit().putInt("lock_popup_style", i).apply() }, verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.RadioButton(selected = style == i, onClick = { style = i; prefs.edit().putInt("lock_popup_style", i).apply() })
                        Text(n)
                    }
                }
                if (android.os.Build.VERSION.SDK_INT >= 34 && !ctx.getSystemService(android.app.NotificationManager::class.java).canUseFullScreenIntent()) {
                    TextButton(onClick = {
                        try { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, android.net.Uri.parse("package:" + ctx.packageName))) } catch (_: Exception) {}
                    }) { Text("Allow lock screen popup") }
                }
            }
        },
        confirmButton = { TextButton(onClick = { open = false }) { Text("DONE") } }
    )
}
