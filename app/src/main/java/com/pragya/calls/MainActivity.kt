package com.pragya.calls

import androidx.compose.material.icons.filled.*

import androidx.compose.foundation.border

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.Switch
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.telephony.TelephonyManager
import android.widget.Toast
import android.provider.CallLog
import android.telecom.TelecomManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import com.google.android.gms.ads.MobileAds
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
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

class MainActivity : androidx.fragment.app.FragmentActivity() {

    private var pendingNumber: String? = null
    private val tick = mutableStateOf(0)
    private val dialogMsg = mutableStateOf<Pair<String, String>?>(null)

    private val permLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
            tick.value++
            if (res[Manifest.permission.CALL_PHONE] == true) pendingNumber?.let { placeCall(it) }
            pendingNumber = null
        }

    private val roleLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            tick.value++
            if (isDefaultDialer() && !granted(Manifest.permission.READ_CALL_LOG)) {
                permLauncher.launch(arrayOf(Manifest.permission.READ_CALL_LOG))
            }
        }

    private fun granted(p: String) =
        ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED

    private fun placeCall(raw: String) {
        val number = raw.trim()
        if (number.isBlank()) return
        if (!granted(Manifest.permission.CALL_PHONE)) {
            pendingNumber = number
            permLauncher.launch(arrayOf(Manifest.permission.CALL_PHONE))
            return
        }
        val isCode = number.length >= 3 && (number.startsWith("*") || number.startsWith("#")) && number.endsWith("#")
        when {
            number == "*#06#" -> showImei()
            number.startsWith("*#*#") && number.endsWith("#*#*") -> sendSecretCode(number)
            isCode && (number.startsWith("*#") || number.startsWith("#") || number.startsWith("**")) -> startCall(number)
            isCode -> runUssd(number)
            else -> startCall(number)
        }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()

    private fun runUssd(code: String) {
        try {
            val tm = getSystemService(TelephonyManager::class.java)
            toast("Running $code ...")
            tm.sendUssdRequest(
                code,
                object : TelephonyManager.UssdResponseCallback() {
                    override fun onReceiveUssdResponse(
                        telephonyManager: TelephonyManager, request: String, response: CharSequence
                    ) {
                        dialogMsg.value = request to response.toString()
                    }

                    override fun onReceiveUssdResponseFailed(
                        telephonyManager: TelephonyManager, request: String, failureCode: Int
                    ) {
                        startCall(request)
                    }
                },
                Handler(Looper.getMainLooper())
            )
        } catch (e: Exception) {
            startCall(code)
        }
    }

    private fun showImei() {
        val sb = StringBuilder()
        try {
            val tm = getSystemService(TelephonyManager::class.java)
            for (i in 0 until maxOf(1, tm.phoneCount)) {
                val imei = tm.getImei(i)
                if (!imei.isNullOrBlank()) sb.append("IMEI ").append(i + 1).append(": ").append(imei).append("\n")
            }
        } catch (e: Exception) {
        }
        if (sb.isNotEmpty()) {
            dialogMsg.value = "IMEI" to sb.toString().trim()
        } else {
            toast("Android does not let apps read the IMEI. Opening About phone...")
            try {
                startActivity(Intent(Settings.ACTION_DEVICE_INFO_SETTINGS))
            } catch (e: Exception) {
            }
        }
    }

    private fun sendSecretCode(number: String) {
        val code = number.removePrefix("*#*#").removeSuffix("#*#*")
        try {
            sendBroadcast(
                Intent("android.provider.Telephony.SECRET_CODE", Uri.parse("android_secret_code://$code"))
            )
            toast("Secret code sent. It only works on some phones with a third-party dialer.")
        } catch (e: Exception) {
            toast("This secret code can only be run from the phone's own dialer.")
        }
    }

    private fun showSimPicker(number: String, accts: List<android.telecom.PhoneAccountHandle>, names: List<String>) {
        val d = resources.displayMetrics.density
        fun px(v: Int) = (v * d).toInt()
        val dlg = android.app.Dialog(this)
        dlg.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        val box = android.widget.LinearLayout(this)
        box.orientation = android.widget.LinearLayout.VERTICAL
        box.setPadding(px(20), px(20), px(20), px(12))
        box.background = android.graphics.drawable.GradientDrawable().apply { setColor(0xFF161B2E.toInt()); cornerRadius = 28 * d }
        fun add(label: String, c1: Int, c2: Int, onTap: () -> Unit) {
            val t = android.widget.TextView(this)
            t.text = label
            t.textSize = 18f
            t.setTextColor(-1)
            t.typeface = android.graphics.Typeface.DEFAULT_BOLD
            t.gravity = android.view.Gravity.CENTER
            t.setPadding(px(16), px(18), px(16), px(18))
            t.background = android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(c1, c2)).apply { cornerRadius = 20 * d }
            t.setOnClickListener { dlg.dismiss(); onTap() }
            val lp = android.widget.LinearLayout.LayoutParams(-1, -2)
            lp.topMargin = px(12)
            box.addView(t, lp)
        }
        val head = android.widget.TextView(this)
        head.text = L("Call with")
        head.textSize = 20f
        head.setTextColor(-1)
        head.gravity = android.view.Gravity.CENTER
        box.addView(head)
        names.forEachIndexed { i, n ->
            val c1 = if (i == 0) 0xFF0A84FF.toInt() else 0xFF1FA855.toInt()
            val c2 = if (i == 0) 0xFF5E5CE6.toInt() else 0xFF0FB5A6.toInt()
            add("\uD83D\uDCF6  " + n.replace(" · ", "\n"), c1, c2) { placeWith(number, accts[i]) }
        }
        add(L("Cancel"), 0xFF3A3F52.toInt(), 0xFF3A3F52.toInt()) { }
        dlg.setContentView(box)
        dlg.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0))
        dlg.show()
        dlg.window?.setLayout((resources.displayMetrics.widthPixels * 0.88).toInt(), -2)
    }

    private fun startCall(number: String) {
        if (checkSelfPermission(android.Manifest.permission.READ_PHONE_STATE) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.READ_PHONE_STATE), 82)
            placeWith(number, null)
            return
        }
        val tm = getSystemService(TelecomManager::class.java)
        val accts = try { tm.callCapablePhoneAccounts } catch (_: Exception) { emptyList() }
        if (accts.size < 2) { placeWith(number, null); return }
        val names = accts.mapIndexed { i, h -> "SIM " + (i + 1) + " · " + (try { tm.getPhoneAccount(h)?.label?.toString() } catch (_: Exception) { null } ?: "") }
        showSimPicker(number, accts, names)
    }

    private fun placeWith(number: String, h: android.telecom.PhoneAccountHandle?) {
        val uri = Uri.parse("tel:" + Uri.encode(number))
        try {
            val tm = getSystemService(TelecomManager::class.java)
            val ex = Bundle()
            if (h != null) ex.putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, h)
            tm.placeCall(uri, ex)
        } catch (_: Exception) { startActivity(Intent(Intent.ACTION_CALL, uri)) }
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
            roleLauncher.launch(i)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Lang.init(this)
        MobileAds.initialize(this) {}
        val need = listOfNotNull(
            Manifest.permission.CALL_PHONE,
            Manifest.permission.READ_CONTACTS,
            if (isDefaultDialer()) Manifest.permission.READ_CALL_LOG else null
        ).filter { !granted(it) }
        if (need.isNotEmpty()) permLauncher.launch(need.toTypedArray())

        val start = intent?.data?.schemeSpecificPart ?: ""
        val smsTo = intent?.getStringExtra("sms_to") ?: ""
        setContent {
            PragyaTheme {
                AppLockGate()
                AppRoot(
                    startNumber = start,
                    smsTo = smsTo,
                    tick = tick.value,
                    isDefault = isDefaultDialer(),
                    onCall = { placeCall(it) },
                    onSetDefault = { askDefaultDialer() }
                )
                val msg = dialogMsg.value
                if (msg != null) {
                    AlertDialog(
                        onDismissRequest = { dialogMsg.value = null },
                        confirmButton = { TextButton(onClick = { dialogMsg.value = null }) { Text(L("OK")) } },
                        title = { Text(msg.first) },
                        text = { Text(msg.second) }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        tick.value++
        Thread { try { RecCrypto.migrateOld(applicationContext) } catch (e: Exception) { } }.start()
    }
}

object ThemePrefs {
    var dark by mutableStateOf<Boolean?>(null)
    private var loaded = false

    fun load(ctx: android.content.Context) {
        if (loaded) return
        loaded = true
        val p = ctx.getSharedPreferences("pragya", android.content.Context.MODE_PRIVATE)
        if (p.contains("dark")) dark = p.getBoolean("dark", false)
    }

    fun set(ctx: android.content.Context, v: Boolean) {
        dark = v
        ctx.getSharedPreferences("pragya", android.content.Context.MODE_PRIVATE)
            .edit().putBoolean("dark", v).apply()
    }
}

@Composable
fun isDarkNow(): Boolean = ThemePrefs.dark ?: isSystemInDarkTheme()

@Composable
fun PragyaTheme(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    remember { ThemePrefs.load(ctx) }
    val dark = isDarkNow()
    MaterialTheme(
        colorScheme = if (dark) darkColorScheme(
            primary = Color(0xFF5CCFA6), onPrimary = Color(0xFF00382A),
            primaryContainer = Color(0xFF2A1B4D), onPrimaryContainer = Color(0xFFEDE7FF),
            secondary = Color(0xFF7FB2FF), secondaryContainer = Color(0xFF1F2A44), onSecondaryContainer = Color(0xFFE3ECFF),
            tertiary = Color(0xFFB388FF), tertiaryContainer = Color(0xFF3A1F3A), onTertiaryContainer = Color(0xFFFFE3FF),
            background = Color(0xFF0A0A0F), onBackground = Color(0xFFF2F0FA),
            surface = Color(0xFF14121F), onSurface = Color(0xFFF2F0FA),
            surfaceVariant = Color(0xFF1E1A33), onSurfaceVariant = Color(0xFFB4B1C7),
            outline = Color(0xFF4A4660), error = Color(0xFFFF6B6B))
        else lightColorScheme(
            primary = Color(0xFF2E9E78), onPrimary = Color.White,
            primaryContainer = Color(0xFFE6DDFF), onPrimaryContainer = Color(0xFF1E0F4D),
            secondaryContainer = Color(0xFFDCE8FF), onSecondaryContainer = Color(0xFF0E2145),
            tertiaryContainer = Color(0xFFFFDDF4), onTertiaryContainer = Color(0xFF3A0F33),
            background = Color(0xFFF7F5FC), surface = Color.White,
            surfaceVariant = Color(0xFFECE8F7), onSurfaceVariant = Color(0xFF5B5870)),
        content = content
    )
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
// PRAGYA_PROTECTION_HUB_V1
fun AppRoot(
    startNumber: String,
    tick: Int,
    isDefault: Boolean,
    onCall: (String) -> Unit,
    onSetDefault: () -> Unit,
    smsTo: String = ""
) {
    val ctx = LocalContext.current
    var tab by remember { mutableStateOf(if (smsTo.isNotEmpty()) 4 else 0) }
    var smsOpen by remember { mutableStateOf(smsTo) }
    var showSettings by remember { mutableStateOf(false) }
    if (smsOpen.isNotEmpty()) SmsChatDialog(smsOpen) { smsOpen = "" }
    var number by remember { mutableStateOf(startNumber) }
    var contacts by remember { mutableStateOf(emptyList<Contact>()) }
    var log by remember { mutableStateOf(emptyList<LogEntry>()) }

    var reloadKey by remember { mutableStateOf(0) }
    LaunchedEffect(tick, reloadKey) {
        contacts = withContext(Dispatchers.IO) { Util.loadContacts(ctx) }
        log = withContext(Dispatchers.IO) { Util.loadLog(ctx) }
    }

    UpdateGate()
    OnboardingGate()
    FirstRunGate()
    LocationConsentDialog2()
    Box(Modifier.fillMaxSize()) {
    Scaffold(
        topBar = { TopBar { showSettings = true } },
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar {
                val items = listOf("⌨" to "Keypad", "🕘" to "Recents", "🛡" to "Shield", "👤" to "Contacts", "💬" to "Messages")
                items.forEachIndexed { i, item ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = { Icon(navIcon(item.second), contentDescription = null) },
                        label = { Text(item.second, maxLines = 1, softWrap = false, fontSize = 11.sp) }
                    )
                }
            }
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            CallBanner()
            Box(Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                0 -> Box(Modifier.fillMaxSize()) {
                    KeypadTab(number, contacts, { number = it }, isDefault, onCall, onSetDefault)
                    Box(Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 4.dp)) { MicButton(contacts) { number = it } }
                }
                1 -> RecentsTab(log, contacts, isDefault, onCall) { number = it; tab = 0 }
                2 -> ProtectionHub()
                3 -> ContactsTab(contacts, onCall, { reloadKey++ })
                4 -> MessagesTab()
                else -> Unit
            }
            }
        }
    }
    if (showSettings) {
        SettingsScreen(isDarkNow(), isDefault, onSetDefault, { ThemePrefs.set(ctx, it) }) { showSettings = false }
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

@Composable
fun TopBar(onSettings: () -> Unit) {
    val s = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            L("PragyaCalls"),
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = s.onBackground,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onSettings) {
            Icon(Icons.Filled.Settings, contentDescription = "Settings", tint = s.onBackground)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DialKey(main: String, sub: String, onClick: () -> Unit, onLong: (() -> Unit)? = null, mod: Modifier = Modifier) {
    Box(
        mod
            .height(72.dp)
            .border(0.5.dp, Color.White.copy(alpha = 0.28f))
            .combinedClickable(onClick = onClick, onLongClick = onLong),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(main, fontSize = 30.sp, fontWeight = FontWeight.Normal, color = Color.White)
            Text(
                if (sub.isEmpty()) " " else sub,
                fontSize = 10.sp,
                color = Color.White.copy(alpha = 0.9f)
            )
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
    val dark = isDarkNow()
    val panel = if (dark) Color(0xFF2E5C52) else Color(0xFF7FC4B5)
    val digits = number.filter { it.isDigit() }
    val shown = remember(digits, contacts) {
        if (digits.length < 2) emptyList<Contact>()
        else contacts.filter {
            (digits.length >= 3 && it.number.filter { c -> c.isDigit() }.contains(digits)) ||
                Util.t9Match(it.name, digits)
        }
    }

    val bgTop = if (dark) Color(0xFF0E2F3A) else Color(0xFFE3F3F9)
    val bgBot = if (dark) Color(0xFF123F40) else Color(0xFFD5F1EE)
    Column(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(bgTop, bgBot)))) {
        Column(
            Modifier.fillMaxWidth().height(110.dp).background(if (shown.isNotEmpty()) panel else Color.Transparent)
        ) {
            if (shown.isNotEmpty()) Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(26.dp).clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.3f)),
                    contentAlignment = Alignment.Center
                ) { Text("✆", fontSize = 14.sp, color = Color.White) }
                Spacer(Modifier.width(10.dp))
                Text(
                    L("Contacts"),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textDecoration = TextDecoration.Underline
                )
            }
            if (false) {
                Text(
                    if (contacts.isEmpty()) "No contacts.\nAllow Contacts permission." else "No match",
                    color = Color.White,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(14.dp)
                )
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(shown) { c ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onChange(c.number.filter { it.isDigit() || it == '+' }) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier.size(34.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.3f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    c.name.trim().firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "#",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(c.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                                Text(c.number, color = Color.White.copy(alpha = 0.9f), fontSize = 11.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        Column(
            Modifier.fillMaxWidth().weight(1f).padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!isDefault) {
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(s.tertiaryContainer)
                        .clickable { onSetDefault() }
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(L("⚠ Set as default dialer"), color = s.onTertiaryContainer, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
            if (number.isNotEmpty()) {
                val ctxSave = LocalContext.current
                Row(
                    Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(s.primaryContainer)
                        .clickable { saveNumber(ctxSave, number) }
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("➕", fontSize = 16.sp)
                    Spacer(Modifier.width(6.dp))
                    Text(L("Save contact"), fontSize = 14.sp, color = s.onPrimaryContainer)
                }
                Spacer(Modifier.height(6.dp))
            }
            val dialCtx = LocalContext.current
            var dialPhoto by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
            var dialName by remember { mutableStateOf<String?>(null) }
            LaunchedEffect(number) {
                dialPhoto = null
                dialName = null
                if (PhotoKey.key(number, PhotoKey.region(dialCtx)) != null) {
                    kotlinx.coroutines.delay(350)
                    dialName = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Util.lookupName(dialCtx, number) }
                    if (dialName != null) dialPhoto = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { loadPhotoX(dialCtx, number) }
                }
            }
            val dn = dialName
            if (dn != null) {
                Row(Modifier.padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    ContactPhoto(dialPhoto, dn, 48.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(dn, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = s.onBackground)
                }
            }
            var numMenu by remember { mutableStateOf(false) }
            val clipMgr = androidx.compose.ui.platform.LocalClipboardManager.current
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Text(
                    if (number.isEmpty()) "Enter number" else number,
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(if (dark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.75f))
                        .combinedClickable(onClick = {}, onLongClick = { numMenu = true })
                        .padding(horizontal = 12.dp, vertical = 24.dp),
                    textAlign = TextAlign.Center,
                    fontSize = 36.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (number.isEmpty()) s.onSurfaceVariant else s.onBackground,
                    maxLines = 1
                )
                DropdownMenu(
                    expanded = numMenu,
                    onDismissRequest = { numMenu = false },
                    modifier = Modifier
                        .background(Color(0xFFF2FBFA), RoundedCornerShape(18.dp))
                        .border(1.dp, Color(0xFF0183B7).copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                ) {
                    if (number.isNotEmpty()) DropdownMenuItem(
                        text = { Text(L("Copy"), fontWeight = FontWeight.Bold, color = Color(0xFF05506B)) },
                        leadingIcon = { Text("📋") },
                        onClick = { clipMgr.setText(androidx.compose.ui.text.AnnotatedString(number)); numMenu = false }
                    )
                    DropdownMenuItem(
                        text = { Text(L("Paste"), fontWeight = FontWeight.Bold, color = Color(0xFF05506B)) },
                        leadingIcon = { Text("📥") },
                        onClick = {
                            val t = clipMgr.getText()?.text ?: ""
                            onChange(number + t.filter { it.isDigit() || it == '+' || it == '*' || it == '#' })
                            numMenu = false
                        }
                    )
                    if (number.isNotEmpty()) DropdownMenuItem(
                        text = { Text(L("Clear"), fontWeight = FontWeight.Bold, color = Color(0xFFD32F2F)) },
                        leadingIcon = { Text("🧹") },
                        onClick = { onChange(""); numMenu = false }
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Column(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF0183B7), Color(0xFF05B0B0))))
            ) {
                KEYROWS.forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { k ->
                            DialKey(
                                main = k.first,
                                sub = k.second,
                                onClick = { onChange(number + k.first) },
                                onLong = if (k.first == "0") ({ onChange(number + "+") }) else null,
                                mod = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (number.isNotEmpty()) {
                    val ctx2 = LocalContext.current
                    Box(
                        Modifier.size(56.dp).clip(CircleShape).clickable { saveNumber(ctx2, number) },
                        contentAlignment = Alignment.Center
                    ) { Text("➕", fontSize = 24.sp) }
                } else Spacer(Modifier.size(56.dp))
                Box(
                    Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(s.primary)
                        .clickable { onCall(number) },
                    contentAlignment = Alignment.Center
                ) { Text("📞", fontSize = 26.sp) }
                Box(
                    Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .combinedClickable(
                            onClick = { if (number.isNotEmpty()) onChange(number.dropLast(1)) },
                            onLongClick = { onChange("") }
                        ),
                    contentAlignment = Alignment.Center
                ) { Text("⌫", fontSize = 24.sp, color = s.onBackground) }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

private fun openRecentLink(ctx: android.content.Context, action: String, uri: String) {
    try {
        ctx.startActivity(Intent(action, Uri.parse(uri)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        android.widget.Toast.makeText(ctx, "App not found", android.widget.Toast.LENGTH_SHORT).show()
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun RecentsTab(log: List<LogEntry>, contacts: List<Contact>, isDefault: Boolean, onCall: (String) -> Unit, onFill: (String) -> Unit) {
    val s = MaterialTheme.colorScheme
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val fmt = remember { SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()) }
    var filter by remember { mutableStateOf(3) }
    var openIdx by remember { mutableStateOf(-1) }
    var hidden by remember { mutableStateOf(setOf<Long>()) }
    var openKey by remember { mutableStateOf("") }
    var rq by remember { mutableStateOf("") }
    val labels = listOf("Missed", "Incoming", "Outgoing", "All")
    val shown = remember(log, filter) {
        when (filter) {
            0 -> log.filter { it.type == CallLog.Calls.MISSED_TYPE }
            1 -> log.filter { it.type == CallLog.Calls.INCOMING_TYPE }
            2 -> log.filter { it.type == CallLog.Calls.OUTGOING_TYPE }
            else -> log
        }
    }
    if (log.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Text(
                L("No recent calls.\nIf this stays empty, allow the Call log permission in app settings."),
                textAlign = TextAlign.Center,
                color = s.onSurfaceVariant
            )
        }
        return
    }
    Column(Modifier.fillMaxSize()) {
        RecentsSearchBox(rq) { rq = it }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
            labels.forEachIndexed { i, l ->
                val cc = androidx.compose.ui.graphics.Color(
                    listOf(0xFFE53935, 0xFF1E88E5, 0xFF7E57C2, 0xFF5E35B1)[i]
                )
                FilterChip(
                    selected = filter == i,
                    onClick = { filter = i; openIdx = -1 }, shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
                    label = { Text(l) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = cc.copy(alpha = 0.10f),
                        labelColor = cc,
                        selectedContainerColor = cc,
                        selectedLabelColor = androidx.compose.ui.graphics.Color.White
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true, selected = filter == i,
                        borderColor = cc.copy(alpha = 0.5f),
                        selectedBorderColor = cc
                    )
                )
                Spacer(Modifier.width(8.dp))
            }
        
            Spacer(Modifier.weight(1f))
            var menuAll by remember { mutableStateOf(false) }
            var confirmRecAll by remember { mutableStateOf(false) }
            Box {
                Text("⋮", fontSize = 22.sp, color = s.onSurfaceVariant,
                    modifier = Modifier.clickable { menuAll = true }.padding(horizontal = 10.dp, vertical = 6.dp))
                DropdownMenu(expanded = menuAll, onDismissRequest = { menuAll = false }) {
                    DropdownMenuItem(
                        text = { Text(L("Delete all recents"), color = androidx.compose.ui.graphics.Color(0xFFE53935)) },
                        onClick = { menuAll = false; confirmRecAll = true }
                    )
                }
            }
            if (confirmRecAll) {
                AlertDialog(
                    onDismissRequest = { confirmRecAll = false },
                    title = { Text(L("Delete all recents?")) },
                    confirmButton = {
                        TextButton(onClick = {
                            confirmRecAll = false
                            val perm = "android.permission.WRITE_CALL_LOG"
                            if (!isDefault) {
                                android.widget.Toast.makeText(ctx, "Set PragyaCalls as your default phone app to delete call history", android.widget.Toast.LENGTH_LONG).show()
                            } else if (ctx.checkSelfPermission(perm) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                (ctx as? android.app.Activity)?.requestPermissions(arrayOf(perm), 79)
                                android.widget.Toast.makeText(ctx, "Allow permission, then try again", android.widget.Toast.LENGTH_LONG).show()
                            } else {
                                try {
                                    ctx.contentResolver.delete(CallLog.Calls.CONTENT_URI, null, null)
                                    hidden = hidden + log.map { it.date }
                                    android.widget.Toast.makeText(ctx, "All recents deleted ✔", android.widget.Toast.LENGTH_SHORT).show()
                                } catch (ex: Exception) {
                                    android.widget.Toast.makeText(ctx, "Failed: " + ex.message, android.widget.Toast.LENGTH_LONG).show()
                                }
                            }
                        }) { Text(L("Delete all"), color = androidx.compose.ui.graphics.Color(0xFFE53935)) }
                    },
                    dismissButton = { TextButton(onClick = { confirmRecAll = false }) { Text(L("Cancel")) } }
                )
            }
}
        if (recentsQ(shown, rq, contacts).isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text("${L(labels[filter])}: " + L("No calls"), color = s.onSurfaceVariant)
            }
        } else LazyColumn(Modifier.fillMaxSize()) {
            itemsIndexed(
                recentsQ(shown, rq, contacts).filter { it.date !in hidden }
                    .groupBy { if (it.number.isBlank()) it.date.toString() else it.number.filter { c -> c.isDigit() }.takeLast(10) }
                    .entries.toList()
            ) { gi, en ->
                Column {
                    RecentGroupCard(
                        en.value, contacts, fmt, openKey == en.key,
                        { openKey = if (openKey == en.key) "" else en.key }, isDefault,
                        onCall, onFill, { d -> hidden = hidden + d }
                    )
                    if ((gi + 1) % 8 == 0) NativeAdCard()
                }
            }
            itemsIndexed(emptyList<LogEntry>()) { idx, e ->
                Column {
                    val title = Util.matchContactName(e.number, contacts) ?: e.name.takeIf { it.isNotBlank() } ?: e.number.takeIf { it.isNotBlank() } ?: "Unknown"
                    val kind = when (e.type) {
                        CallLog.Calls.INCOMING_TYPE -> "↙" to "Incoming"
                        CallLog.Calls.OUTGOING_TYPE -> "↗" to "Outgoing"
                        CallLog.Calls.MISSED_TYPE -> "✖" to "Missed"
                        CallLog.Calls.REJECTED_TYPE -> "⛔" to "Declined"
                        else -> "•" to "Call"
                    }
                    val kindColor = androidx.compose.ui.graphics.Color(
                        when (e.type) {
                            CallLog.Calls.MISSED_TYPE -> 0xFFE53935
                            CallLog.Calls.INCOMING_TYPE -> 0xFF1E88E5
                            CallLog.Calls.OUTGOING_TYPE -> 0xFF7E57C2
                            else -> 0xFF757575
                        }
                    )
                    val dur = if (e.duration > 0) " · ${e.duration / 60}m ${e.duration % 60}s" else ""
                    val sim = if (e.sim > 0) " · SIM ${e.sim}" else ""
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { openIdx = if (openIdx == idx) -1 else idx }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PhotoAvatar(title, e.number, 44.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                title,
                                fontSize = 16.sp,
                                maxLines = 1,
                                color = if (e.type == CallLog.Calls.MISSED_TYPE) s.error else s.onBackground
                            )
                            Text(
                                "${kind.first} ${kind.second} · ${fmt.format(Date(e.date))}$dur$sim",
                                fontSize = 12.sp,
                                color = kindColor
                            )
                        }
                        Text(
                            "✎",
                            fontSize = 20.sp,
                            color = s.onSurfaceVariant,
                            modifier = Modifier.clickable { onFill(e.number) }.padding(10.dp)
                        )
                    }
                    if (openIdx == idx && e.number.isNotBlank()) {
                        val digits = e.number.filter { it.isDigit() }
                        val wa = if (digits.length == 10) "91$digits" else digits
                        val cCall = androidx.compose.ui.graphics.Color(0xFF81C784)
                        val cWa = androidx.compose.ui.graphics.Color(0xFF25D366)
                        val cMsg = androidx.compose.ui.graphics.Color(0xFF64B5F6)
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                            androidx.compose.material3.Button(
                                onClick = { onCall(e.number) },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = cCall, contentColor = androidx.compose.ui.graphics.Color.White)
                            ) {
                                androidx.compose.material3.Icon(
                                    androidx.compose.ui.res.painterResource(R.drawable.ic_call),
                                    contentDescription = "Call",
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            androidx.compose.material3.Button(
                                onClick = { openRecentLink(ctx, Intent.ACTION_VIEW, "https://wa.me/$wa") },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = androidx.compose.ui.graphics.Color.White, contentColor = androidx.compose.ui.graphics.Color.Black)
                            ) {
                                androidx.compose.material3.Icon(
                                    androidx.compose.ui.res.painterResource(R.drawable.ic_whatsapp),
                                    contentDescription = "WhatsApp",
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            androidx.compose.material3.Button(
                                onClick = { openRecentLink(ctx, Intent.ACTION_SENDTO, "smsto:${e.number}") },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = cMsg, contentColor = androidx.compose.ui.graphics.Color.White)
                            ) {
                                androidx.compose.material3.Icon(
                                    androidx.compose.ui.res.painterResource(R.drawable.ic_message),
                                    contentDescription = "Message",
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        Spacer(Modifier.width(8.dp))
                        var showRec by remember { mutableStateOf(false) }
                        val cRec = androidx.compose.ui.graphics.Color(0xFFB0BEC5)
                        androidx.compose.material3.Button(
                            onClick = { showRec = true },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = cRec, contentColor = androidx.compose.ui.graphics.Color(0xFF333333))
                        ) {
                            Text("🎙", fontSize = 18.sp)
                        }
                        if (showRec) RecordingsDialog(e.number, title) { showRec = false }
                        Spacer(Modifier.width(8.dp))
                        var menuOpen by remember { mutableStateOf(false) }
                        val cDel = androidx.compose.ui.graphics.Color(0xFFE53935)
                        Box(Modifier.weight(1f)) {
                            OutlinedButton(
                                onClick = { menuOpen = true },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = s.onBackground),
                                border = androidx.compose.foundation.BorderStroke(1.dp, s.onSurfaceVariant.copy(alpha = 0.5f))
                            ) { Text(L("\u22EE"), fontSize = 18.sp) }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text(L("Delete"), color = cDel) },
                                    onClick = {
                                        menuOpen = false
                                        val perm = "android.permission.WRITE_CALL_LOG"
                                        if (!isDefault) {
                                android.widget.Toast.makeText(ctx, "Set PragyaCalls as your default phone app to delete call history", android.widget.Toast.LENGTH_LONG).show()
                            } else if (ctx.checkSelfPermission(perm) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                            (ctx as? android.app.Activity)?.requestPermissions(arrayOf(perm), 79)
                                            android.widget.Toast.makeText(ctx, "Allow permission, then press Delete again", android.widget.Toast.LENGTH_LONG).show()
                                        } else {
                                            try {
                                                val n = ctx.contentResolver.delete(
                                                    android.provider.CallLog.Calls.CONTENT_URI,
                                                    "date=? AND number=?", arrayOf(e.date.toString(), e.number))
                                                if (n > 0) {
                                                    hidden = hidden + e.date
                                                    android.widget.Toast.makeText(ctx, "Call log deleted \u2714", android.widget.Toast.LENGTH_SHORT).show()
                                                } else android.widget.Toast.makeText(ctx, "Not deleted", android.widget.Toast.LENGTH_SHORT).show()
                                            } catch (ex: Exception) {
                                                android.widget.Toast.makeText(ctx, "Failed: " + ex.message, android.widget.Toast.LENGTH_LONG).show()
                                            }
                                        }
                                    }
                                )
                            }
                        }
                        }
                    }
                    if ((idx + 1) % 8 == 0) NativeAdCard()
                }
            }
        }
    }
}

@Composable
fun ContactsList(contacts: List<Contact>, onOpen: (Contact) -> Unit, onCall: (String) -> Unit) {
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
            placeholder = { Text(L("Search contacts")) },
            trailingIcon = { SearchMic { q = it } },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth().padding(12.dp)
        )
        if (shown.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    L("No contacts found.\nAllow the Contacts permission if this stays empty."),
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
                            .padding(horizontal = 12.dp, vertical = 5.dp).clip(RoundedCornerShape(18.dp)).background(brush = androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(androidx.compose.ui.graphics.Color(0xFFFFD9E0), androidx.compose.ui.graphics.Color(0xFFF7B2C3)))).clickable { onOpen(c) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HeartAvatar(c.name)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c.name, fontSize = 16.sp, maxLines = 1, fontWeight = FontWeight.Bold, color = androidx.compose.ui.graphics.Color(0xFF1B1B1F))
                            Text(c.number, fontSize = 13.sp, color = androidx.compose.ui.graphics.Color(0xFF3A3A3F))
                        }
                        Text("📞", fontSize = 20.sp, modifier = Modifier.clickable { onCall(c.number) }.padding(8.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun AboutTabOld(isDefault: Boolean, onSetDefault: () -> Unit) {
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
        Text(L("PragyaCalls"), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = s.onBackground)
        Text(L("Version") + " $ver", fontSize = 15.sp, color = s.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(s.surfaceVariant).padding(18.dp)
        ) {
            Text(
                L("📞 Apni call screen\n🕘 Recents (call history)\n👤 Contacts + search\n🔢 IVR keypad (DTMF)\n🎤 Mute · 🔊 Speaker · ⏸ Hold"),
                color = s.onSurfaceVariant,
                fontSize = 15.sp,
                lineHeight = 26.sp
            )
        }
        Spacer(Modifier.height(16.dp))
        if (isDefault) {
            Text(L("✅ Default dialer"), color = s.primary, fontSize = 15.sp)
        } else {
            Text(
                L("Set as default dialer"),
                color = s.primary,
                fontSize = 15.sp,
                modifier = Modifier.clickable { onSetDefault() }.padding(8.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        TransferButton()
        Spacer(Modifier.height(16.dp))
        NativeAdCard()
        Spacer(Modifier.height(32.dp))
        AutoRecordSwitch()
        Spacer(Modifier.height(12.dp))
        AnnounceSwitch()
        Spacer(Modifier.height(12.dp))
        LocationModePicker()
        Spacer(Modifier.height(16.dp))
        Text(L("Created by T@run Chauhan"), fontSize = 16.sp, fontWeight = FontWeight.Medium, color = s.onBackground)
    }
}


@Composable
fun ContactsTab(contacts: List<Contact>, onCall: (String) -> Unit, onReload: () -> Unit) {
    var selected by remember { mutableStateOf<Contact?>(null) }
    val sel = selected
    if (sel == null) {
        ContactsListCards(contacts, { selected = it }, onCall, onReload)
    } else {
        BackHandler { selected = null }
        ContactDetailScreen(sel, contacts, { selected = null; onReload() }, onCall, onReload)
    }
}

@Composable
fun ContactDetail(c: Contact, all: List<Contact>, onBack: () -> Unit, onCall: (String) -> Unit) {
    val s = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    var emails by remember(c.id) { mutableStateOf(emptyList<String>()) }
    var photo by remember(c.id) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    val numbers = remember(c, all) {
        val same = if (c.id != 0L) all.filter { it.id == c.id } else listOf(c)
        same.map { it.number }.distinctBy { n -> n.filter { ch -> ch.isDigit() } }
    }
    LaunchedEffect(c.id) {
        emails = withContext(Dispatchers.IO) { Util.loadEmails(ctx, c.id) }
        photo = withContext(Dispatchers.IO) { loadPhotoX(ctx, c.number) }
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth()) {
            Text(
                L("\u2190 Back"),
                color = s.primary,
                fontSize = 16.sp,
                modifier = Modifier.clickable { onBack() }.padding(8.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        ContactPhoto(photo, c.name, 96.dp)
        Spacer(Modifier.height(12.dp))
        Text(c.name, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = s.onBackground)
        Spacer(Modifier.height(20.dp))
        numbers.forEach { n ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(s.surfaceVariant)
                    .clickable { onCall(n) }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(L("Phone"), fontSize = 12.sp, color = s.onSurfaceVariant)
                    Text(n, fontSize = 18.sp, color = s.onBackground)
                }
                Text(L("\uD83D\uDCDE"), fontSize = 22.sp)
            }
            Spacer(Modifier.height(8.dp))
        }
        ChatRow(numbers.first())
        Spacer(Modifier.height(20.dp))
        Text(L("Email"), fontSize = 13.sp, color = s.onSurfaceVariant, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        if (emails.isEmpty()) {
            Text(
                L("No email saved. Add it in Google Contacts and it will show here."),
                fontSize = 14.sp,
                color = s.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            emails.forEach { e ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(s.surfaceVariant)
                        .clickable {
                            try {
                                ctx.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + e)))
                            } catch (ex: Exception) {
                            }
                        }
                        .padding(16.dp)
                ) { Text(L("\u2709  ") + e, fontSize = 16.sp, color = s.onBackground) }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}


@Composable
fun HeartAvatar(text: String) {
    val ch = text.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "?"
    Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
        Text(L("\u2665"), fontSize = 50.sp, color = androidx.compose.ui.graphics.Color(0xFFFF8FAB))
        Text(
            ch,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
            color = androidx.compose.ui.graphics.Color(0xFF1B1B1F)
        )
    }
}


@Composable
fun RecentGroupCard(
    g: List<LogEntry>, contacts: List<Contact>, fmt: SimpleDateFormat, open: Boolean,
    onToggle: () -> Unit, isDefault: Boolean, onCall: (String) -> Unit, onFill: (String) -> Unit, onDeleted: (Long) -> Unit
) {
    val s = MaterialTheme.colorScheme
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val top = g.first()
    val title = Util.matchContactName(top.number, contacts) ?: top.name.takeIf { it.isNotBlank() } ?: top.number.takeIf { it.isNotBlank() } ?: "Unknown"
    fun kindOf(t: Int) = when (t) {
        CallLog.Calls.INCOMING_TYPE -> "↙ Incoming"
        CallLog.Calls.OUTGOING_TYPE -> "↗ Outgoing"
        CallLog.Calls.MISSED_TYPE -> "✖ Missed"
        CallLog.Calls.REJECTED_TYPE -> "⛔ Declined"
        else -> "• Call"
    }
    fun colorOf(t: Int) = androidx.compose.ui.graphics.Color(
        when (t) {
            CallLog.Calls.MISSED_TYPE -> 0xFFE53935
            CallLog.Calls.INCOMING_TYPE -> 0xFF1E88E5
            CallLog.Calls.OUTGOING_TYPE -> 0xFF7E57C2
            else -> 0xFF757575
        }
    )
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(18.dp)).background(s.surfaceVariant)
    ) {
        Row(
            Modifier.fillMaxWidth().clickable { onToggle() }.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PhotoAvatar(title, top.number, 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                    color = if (top.type == CallLog.Calls.MISSED_TYPE) s.error else s.onBackground)
                areaOf(top.number)?.let { Text(it, fontSize = 11.sp, color = s.onSurfaceVariant) }
                Text(kindOf(top.type) + " · " + dayLabel(top.date, fmt) +
                    (if (g.size > 1) " (" + g.size + ")" else ""),
                    fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colorOf(top.type), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            Icon(androidx.compose.material.icons.Icons.Filled.Edit, contentDescription = L("Edit"), tint = s.onSurfaceVariant, modifier = Modifier.clickable { onFill(top.number) }.padding(12.dp).size(24.dp))
            var confirmTop by remember { mutableStateOf(false) }
            Icon(androidx.compose.material.icons.Icons.Filled.Delete, contentDescription = L("Delete"), tint = androidx.compose.ui.graphics.Color(0xFFE53935), modifier = Modifier.clickable { confirmTop = true }.padding(12.dp).size(24.dp))
            if (confirmTop) {
                AlertDialog(
                    onDismissRequest = { confirmTop = false },
                    title = { Text(L("Delete all ") + g.size + " calls?") },
                    text = { Text(title) },
                    confirmButton = {
                        TextButton(onClick = {
                            confirmTop = false
                            val perm = "android.permission.WRITE_CALL_LOG"
                            if (!isDefault) {
                                android.widget.Toast.makeText(ctx, "Set PragyaCalls as your default phone app to delete call history", android.widget.Toast.LENGTH_LONG).show()
                            } else if (ctx.checkSelfPermission(perm) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                (ctx as? android.app.Activity)?.requestPermissions(arrayOf(perm), 79)
                                android.widget.Toast.makeText(ctx, "Allow permission, then press Delete again", android.widget.Toast.LENGTH_LONG).show()
                            } else {
                                var count = 0
                                g.toList().forEach { x ->
                                    try {
                                        val n = ctx.contentResolver.delete(
                                            CallLog.Calls.CONTENT_URI, "date=? AND number=?",
                                            arrayOf(x.date.toString(), x.number))
                                        if (n > 0) { count++; onDeleted(x.date) }
                                    } catch (ex: Exception) { }
                                }
                                android.widget.Toast.makeText(ctx,
                                    if (count > 0) "Call log deleted \u2714 (" + count + ")" else "Not deleted",
                                    android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }) { Text(L("Delete all"), color = androidx.compose.ui.graphics.Color(0xFFE53935)) }
                    },
                    dismissButton = { TextButton(onClick = { confirmTop = false }) { Text(L("Cancel")) } }
                )
            }
        }
        if (top.number.isNotBlank()) {
            val digits = top.number.filter { it.isDigit() }
            val wa = if (digits.length == 10) "91" + digits else digits
            val cCall = androidx.compose.ui.graphics.Color(0xFF81C784)
            val cWa = androidx.compose.ui.graphics.Color(0xFF25D366)
            val cMsg = androidx.compose.ui.graphics.Color(0xFF64B5F6)
            val cRec = androidx.compose.ui.graphics.Color(0xFFB0BEC5)
            var showRec by remember { mutableStateOf(false) }
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                OutlinedButton(onClick = { onCall(top.number) }, modifier = Modifier.weight(1f).height(48.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = cCall.copy(alpha = 0.16f), contentColor = cCall),
                    border = androidx.compose.foundation.BorderStroke(1.dp, cCall.copy(alpha = 0.6f))) {
                    androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_call), "Call", Modifier.size(24.dp))
                }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = { openRecentLink(ctx, Intent.ACTION_VIEW, "https://wa.me/" + wa) }, modifier = Modifier.weight(1f).height(48.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = cWa.copy(alpha = 0.16f), contentColor = cWa),
                    border = androidx.compose.foundation.BorderStroke(1.dp, cWa.copy(alpha = 0.6f))) {
                    Box(Modifier.size(26.dp)) { BrandIcon("W") }
                }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = { openRecentLink(ctx, Intent.ACTION_SENDTO, "smsto:" + top.number) }, modifier = Modifier.weight(1f).height(48.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = cMsg.copy(alpha = 0.16f), contentColor = cMsg),
                    border = androidx.compose.foundation.BorderStroke(1.dp, cMsg.copy(alpha = 0.6f))) {
                    androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_message), "Message", Modifier.size(24.dp))
                }
                Spacer(Modifier.width(8.dp))
                VideoRecentBtn(title, top.number, Modifier.weight(1f).height(48.dp))
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = { showRec = true }, modifier = Modifier.weight(1f).height(48.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = cRec.copy(alpha = 0.16f), contentColor = cRec),
                    border = androidx.compose.foundation.BorderStroke(1.dp, cRec.copy(alpha = 0.6f))) {
                    androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.Mic, "Recordings", Modifier.size(24.dp))
                }
                if (showRec) RecordingsDialog(top.number, title) { showRec = false }
            }
        }
        if (open && top.number.isNotBlank()) {
            g.forEach { e ->
                androidx.compose.runtime.key(e.date) {
                    var menu by remember { mutableStateOf(false) }
                    val dur = if (e.duration > 0) " · " + (e.duration / 60) + "m " + (e.duration % 60) + "s" else ""
                    val sim = if (e.sim > 0) " · SIM " + e.sim else ""
                    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(kindOf(e.type) + " · " + fmt.format(Date(e.date)) + dur + sim,
                            fontSize = 12.sp, color = colorOf(e.type), modifier = Modifier.weight(1f))
                        Box {
                            Text("⋮", fontSize = 20.sp, color = s.onSurfaceVariant,
                                modifier = Modifier.clickable { menu = true }.padding(horizontal = 14.dp, vertical = 8.dp))
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(
                                    text = { Text(L("Delete"), color = androidx.compose.ui.graphics.Color(0xFFE53935)) },
                                    onClick = {
                                        menu = false
                                        val perm = "android.permission.WRITE_CALL_LOG"
                                        if (!isDefault) {
                                android.widget.Toast.makeText(ctx, "Set PragyaCalls as your default phone app to delete call history", android.widget.Toast.LENGTH_LONG).show()
                            } else if (ctx.checkSelfPermission(perm) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                            (ctx as? android.app.Activity)?.requestPermissions(arrayOf(perm), 79)
                                            android.widget.Toast.makeText(ctx, "Allow permission, then press Delete again", android.widget.Toast.LENGTH_LONG).show()
                                        } else {
                                            try {
                                                val n = ctx.contentResolver.delete(
                                                    CallLog.Calls.CONTENT_URI, "date=? AND number=?",
                                                    arrayOf(e.date.toString(), e.number))
                                                if (n > 0) {
                                                    onDeleted(e.date)
                                                    android.widget.Toast.makeText(ctx, "Call log deleted ✔", android.widget.Toast.LENGTH_SHORT).show()
                                                } else android.widget.Toast.makeText(ctx, "Not deleted", android.widget.Toast.LENGTH_SHORT).show()
                                            } catch (ex: Exception) {
                                                android.widget.Toast.makeText(ctx, "Failed: " + ex.message, android.widget.Toast.LENGTH_LONG).show()
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
            var confirmAll by remember { mutableStateOf(false) }
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                OutlinedButton(
                    onClick = { confirmAll = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = androidx.compose.ui.graphics.Color(0xFFE53935)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, androidx.compose.ui.graphics.Color(0xFFE53935).copy(alpha = 0.6f))
                ) { Text(L("Delete all ") + g.size + " calls", fontSize = 14.sp) }
            }
            if (confirmAll) {
                AlertDialog(
                    onDismissRequest = { confirmAll = false },
                    title = { Text(L("Delete all ") + g.size + " calls?") },
                    text = { Text(title) },
                    confirmButton = {
                        TextButton(onClick = {
                            confirmAll = false
                            val perm = "android.permission.WRITE_CALL_LOG"
                            if (!isDefault) {
                                android.widget.Toast.makeText(ctx, "Set PragyaCalls as your default phone app to delete call history", android.widget.Toast.LENGTH_LONG).show()
                            } else if (ctx.checkSelfPermission(perm) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                (ctx as? android.app.Activity)?.requestPermissions(arrayOf(perm), 79)
                                android.widget.Toast.makeText(ctx, "Allow permission, then press Delete again", android.widget.Toast.LENGTH_LONG).show()
                            } else {
                                var count = 0
                                g.toList().forEach { x ->
                                    try {
                                        val n = ctx.contentResolver.delete(
                                            CallLog.Calls.CONTENT_URI, "date=? AND number=?",
                                            arrayOf(x.date.toString(), x.number))
                                        if (n > 0) { count++; onDeleted(x.date) }
                                    } catch (ex: Exception) { }
                                }
                                android.widget.Toast.makeText(ctx,
                                    if (count > 0) "Call log deleted \u2714 (" + count + ")" else "Not deleted",
                                    android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }) { Text(L("Delete all"), color = androidx.compose.ui.graphics.Color(0xFFE53935)) }
                    },
                    dismissButton = { TextButton(onClick = { confirmAll = false }) { Text(L("Cancel")) } }
                )
            }
        }
    }
}


fun navIcon(label: String): androidx.compose.ui.graphics.vector.ImageVector = when (label) {
    "Keypad" -> androidx.compose.material.icons.Icons.Filled.Dialpad
    "Recents" -> androidx.compose.material.icons.Icons.Filled.History
    "Shield" -> androidx.compose.material.icons.Icons.Filled.Shield
    "Contacts" -> androidx.compose.material.icons.Icons.Filled.Person
    "Messages" -> androidx.compose.material.icons.Icons.Filled.Chat
    else -> androidx.compose.material.icons.Icons.Filled.Info
}
