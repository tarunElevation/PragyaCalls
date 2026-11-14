package com.pragya.calls

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.CallLog
import android.telecom.TelecomManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {

    private var pendingNumber: String? = null
    private val tick = mutableStateOf(0)

    private val permLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
            tick.value++
            if (res[Manifest.permission.CALL_PHONE] == true) pendingNumber?.let { startCall(it) }
            pendingNumber = null
        }

    private val roleLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { tick.value++ }

    private fun granted(p: String) =
        ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED

    private fun placeCall(number: String) {
        if (number.isBlank()) return
        if (granted(Manifest.permission.CALL_PHONE)) {
            startCall(number)
        } else {
            pendingNumber = number
            permLauncher.launch(arrayOf(Manifest.permission.CALL_PHONE))
        }
    }

    private fun startCall(number: String) {
        startActivity(Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(number))))
    }

    private fun isDefaultDialer(): Boolean {
        return if (Build.VERSION.SDK_INT >= 29) {
            getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_DIALER)
        } else {
            getSystemService(TelecomManager::class.java).defaultDialerPackage == packageName
        }
    }

    private fun askDefaultDialer() {
        if (Build.VERSION.SDK_INT >= 29) {
            val rm = getSystemService(RoleManager::class.java)
            if (rm.isRoleAvailable(RoleManager.ROLE_DIALER) && !rm.isRoleHeld(RoleManager.ROLE_DIALER)) {
                roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_DIALER))
            }
        } else {
            val i = Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER)
                .putExtra(TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME, packageName)
            startActivity(i)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val need = listOf(
            Manifest.permission.CALL_PHONE,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.READ_CALL_LOG
        ).filter { !granted(it) }
        if (need.isNotEmpty()) permLauncher.launch(need.toTypedArray())

        val start = intent?.data?.schemeSpecificPart ?: ""
        setContent {
            PragyaTheme {
                AppRoot(
                    startNumber = start,
                    tick = tick.value,
                    isDefault = isDefaultDialer(),
                    onCall = { placeCall(it) },
                    onSetDefault = { askDefaultDialer() }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        tick.value++
    }
}

@Composable
fun PragyaTheme(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val scheme = if (Build.VERSION.SDK_INT >= 31) dynamicDarkColorScheme(ctx) else darkColorScheme()
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
fun Avatar(text: String, size: Dp, modifier: Modifier = Modifier) {
    val ch = text.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "?"
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Text(
            ch,
            fontSize = (size.value / 2.2f).sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}

@Composable
fun AppRoot(
    startNumber: String,
    tick: Int,
    isDefault: Boolean,
    onCall: (String) -> Unit,
    onSetDefault: () -> Unit
) {
    val ctx = LocalContext.current
    var tab by remember { mutableStateOf(0) }
    var number by remember { mutableStateOf(startNumber) }
    var contacts by remember { mutableStateOf(emptyList<Contact>()) }
    var log by remember { mutableStateOf(emptyList<LogEntry>()) }

    LaunchedEffect(tick) {
        contacts = withContext(Dispatchers.IO) { Util.loadContacts(ctx) }
        log = withContext(Dispatchers.IO) { Util.loadLog(ctx) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar {
                val items = listOf("⌨" to "Keypad", "🕘" to "Recents", "👤" to "Contacts", "ℹ" to "About")
                items.forEachIndexed { i, item ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = { Text(item.first, fontSize = 20.sp) },
                        label = { Text(item.second) }
                    )
                }
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> KeypadTab(number, contacts, { number = it }, isDefault, onCall, onSetDefault)
                1 -> RecentsTab(log, onCall) { number = it; tab = 0 }
                2 -> ContactsTab(contacts, onCall)
                else -> AboutTab(isDefault, onSetDefault)
            }
        }
    }
}

private val KEYROWS = listOf(
    listOf("1" to "", "2" to "ABC", "3" to "DEF"),
    listOf("4" to "GHI", "5" to "JKL", "6" to "MNO"),
    listOf("7" to "PQRS", "8" to "TUV", "9" to "WXYZ"),
    listOf("*" to "", "0" to "+", "#" to "")
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun KeyButton(main: String, sub: String, onClick: () -> Unit, onLong: (() -> Unit)? = null) {
    val s = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(76.dp)
            .clip(CircleShape)
            .background(s.surfaceVariant)
            .combinedClickable(onClick = onClick, onLongClick = onLong),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(main, fontSize = 28.sp, color = s.onSurfaceVariant)
            if (sub.isNotEmpty()) {
                Text(sub, fontSize = 9.sp, color = s.onSurfaceVariant.copy(alpha = 0.7f))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun KeypadTab(
    number: String,
    contacts: List<Contact>,
    onChange: (String) -> Unit,
    isDefault: Boolean,
    onCall: (String) -> Unit,
    onSetDefault: () -> Unit
) {
    val s = MaterialTheme.colorScheme
    val match = remember(number, contacts) {
        val d = number.filter { it.isDigit() }
        if (d.length < 3) null
        else contacts.firstOrNull { it.number.filter { c -> c.isDigit() }.contains(d) }
    }
    Column(
        Modifier.fillMaxSize().padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(12.dp))
        if (!isDefault) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(s.tertiaryContainer)
                    .clickable { onSetDefault() }
                    .padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "⚠ Tap here to set PragyaCalls as default dialer",
                    color = s.onTertiaryContainer,
                    fontSize = 14.sp
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        Text(
            if (number.isEmpty()) "Enter number" else number,
            fontSize = if (number.length > 12) 26.sp else 36.sp,
            color = if (number.isEmpty()) s.onSurfaceVariant else s.onBackground,
            maxLines = 1
        )
        Text(
            match?.name ?: " ",
            fontSize = 16.sp,
            color = s.primary,
            maxLines = 1
        )
        Spacer(Modifier.weight(1f))
        KEYROWS.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                row.forEach { k ->
                    KeyButton(
                        main = k.first,
                        sub = k.second,
                        onClick = { onChange(number + k.first) },
                        onLong = if (k.first == "0") ({ onChange(number + "+") }) else null
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(Modifier.size(76.dp))
            Box(
                Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(s.primary)
                    .clickable { onCall(number) },
                contentAlignment = Alignment.Center
            ) { Text("📞", fontSize = 30.sp) }
            Box(
                Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .combinedClickable(
                        onClick = { if (number.isNotEmpty()) onChange(number.dropLast(1)) },
                        onLongClick = { onChange("") }
                    ),
                contentAlignment = Alignment.Center
            ) { Text("⌫", fontSize = 26.sp, color = s.onBackground) }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun RecentsTab(log: List<LogEntry>, onCall: (String) -> Unit, onFill: (String) -> Unit) {
    val s = MaterialTheme.colorScheme
    val fmt = remember { SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()) }
    if (log.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Text(
                "No recent calls.\nIf this stays empty, allow the Call log permission in app settings.",
                textAlign = TextAlign.Center,
                color = s.onSurfaceVariant
            )
        }
        return
    }
    LazyColumn(Modifier.fillMaxSize()) {
        items(log) { e ->
            val title = if (e.name.isNotBlank()) e.name else if (e.number.isBlank()) "Unknown" else e.number
            val kind = when (e.type) {
                CallLog.Calls.INCOMING_TYPE -> "↙" to "Incoming"
                CallLog.Calls.OUTGOING_TYPE -> "↗" to "Outgoing"
                CallLog.Calls.MISSED_TYPE -> "✖" to "Missed"
                CallLog.Calls.REJECTED_TYPE -> "⛔" to "Declined"
                else -> "•" to "Call"
            }
            val dur = if (e.duration > 0) " · ${e.duration / 60}m ${e.duration % 60}s" else ""
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onCall(e.number) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Avatar(title, 44.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        title,
                        fontSize = 16.sp,
                        maxLines = 1,
                        color = if (e.type == CallLog.Calls.MISSED_TYPE) s.error else s.onBackground
                    )
                    Text(
                        "${kind.first} ${kind.second} · ${fmt.format(Date(e.date))}$dur",
                        fontSize = 12.sp,
                        color = s.onSurfaceVariant
                    )
                }
                Text(
                    "✎",
                    fontSize = 20.sp,
                    color = s.onSurfaceVariant,
                    modifier = Modifier.clickable { onFill(e.number) }.padding(10.dp)
                )
            }
        }
    }
}

@Composable
fun ContactsTab(contacts: List<Contact>, onCall: (String) -> Unit) {
    val s = MaterialTheme.colorScheme
    var q by remember { mutableStateOf("") }
    val shown = remember(q, contacts) {
        val digits = q.filter { it.isDigit() }
        if (q.isBlank()) contacts
        else contacts.filter {
            it.name.contains(q, ignoreCase = true) ||
                (digits.isNotEmpty() && it.number.filter { c -> c.isDigit() }.contains(digits))
        }
    }
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = q,
            onValueChange = { q = it },
            placeholder = { Text("Search contacts") },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth().padding(12.dp)
        )
        if (shown.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    "No contacts found.\nAllow the Contacts permission if this stays empty.",
                    textAlign = TextAlign.Center,
                    color = s.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                items(shown) { c ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onCall(c.number) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Avatar(c.name, 44.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c.name, fontSize = 16.sp, maxLines = 1, color = s.onBackground)
                            Text(c.number, fontSize = 13.sp, color = s.onSurfaceVariant)
                        }
                        Text("📞", fontSize = 18.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun AboutTab(isDefault: Boolean, onSetDefault: () -> Unit) {
    val s = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val ver = remember {
        try {
            ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: ""
        } catch (e: Exception) {
            ""
        }
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(24.dp))
        Avatar("P", 96.dp)
        Spacer(Modifier.height(16.dp))
        Text("PragyaCalls", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = s.onBackground)
        Text("Version $ver", fontSize = 15.sp, color = s.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(s.surfaceVariant).padding(18.dp)
        ) {
            Text(
                "📞 Apni call screen\n🕘 Recents (call history)\n👤 Contacts + search\n🔢 IVR keypad (DTMF)\n🎤 Mute · 🔊 Speaker · ⏸ Hold",
                color = s.onSurfaceVariant,
                fontSize = 15.sp,
                lineHeight = 26.sp
            )
        }
        Spacer(Modifier.height(16.dp))
        if (isDefault) {
            Text("✅ Default dialer", color = s.primary, fontSize = 15.sp)
        } else {
            Text(
                "Set as default dialer",
                color = s.primary,
                fontSize = 15.sp,
                modifier = Modifier.clickable { onSetDefault() }.padding(8.dp)
            )
        }
        Spacer(Modifier.height(32.dp))
        Text("Created by T@run Chauhan", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = s.onBackground)
    }
}
