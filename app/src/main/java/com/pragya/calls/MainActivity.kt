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
    var mode by mutableStateOf("classic")
    private var loaded = false

    fun load(ctx: android.content.Context) {
        if (loaded) return
        loaded = true
        val p = ctx.getSharedPreferences("pragya", android.content.Context.MODE_PRIVATE)
        if (p.contains("dark")) dark = p.getBoolean("dark", false)
        mode = p.getString("interface_mode", "classic") ?: "classic"
    }

    fun set(ctx: android.content.Context, v: Boolean) {
        dark = v
        ctx.getSharedPreferences("pragya", android.content.Context.MODE_PRIVATE)
            .edit().putBoolean("dark", v).apply()
    }

    fun setMode(ctx: android.content.Context, value: String) {
        mode = value
        ctx.getSharedPreferences("pragya", android.content.Context.MODE_PRIVATE)
            .edit().putString("interface_mode", value).apply()
    }
}

@Composable
fun isDarkNow(): Boolean = ThemePrefs.dark ?: true

@Composable
fun PragyaTheme(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    remember { ThemePrefs.load(ctx) }
    val dark = isDarkNow()
    val mode = ThemePrefs.mode
    val scheme = when (mode) {
        "nothing" -> androidx.compose.material3.darkColorScheme(
            primary = Color(0xFFF4F4F4), onPrimary = Color(0xFF111111),
            primaryContainer = Color(0xFF303030), onPrimaryContainer = Color(0xFFFFFFFF),
            secondary = Color(0xFFBDBDBD), secondaryContainer = Color(0xFF292929),
            onSecondaryContainer = Color(0xFFF2F2F2), tertiary = Color(0xFFE0E0E0),
            background = Color(0xFF080808), onBackground = Color(0xFFF5F5F5),
            surface = Color(0xFF141414), onSurface = Color(0xFFF5F5F5),
            surfaceVariant = Color(0xFF242424), onSurfaceVariant = Color(0xFFC5C5C5),
            outline = Color(0xFF626262), error = Color(0xFFFF6B6B)
        )
        "premium" -> androidx.compose.material3.darkColorScheme(
            primary = Color(0xFFD8B875), onPrimary = Color(0xFF17130B),
            primaryContainer = Color(0xFF3A3020), onPrimaryContainer = Color(0xFFFFE9B8),
            secondary = Color(0xFFB59AF7), secondaryContainer = Color(0xFF30264B),
            onSecondaryContainer = Color(0xFFE8DDFF), tertiary = Color(0xFF55C7B3),
            background = Color(0xFF08090D), onBackground = Color(0xFFF5F2EA),
            surface = Color(0xFF13151B), onSurface = Color(0xFFF5F2EA),
            surfaceVariant = Color(0xFF20232B), onSurfaceVariant = Color(0xFFC0C2CA),
            outline = Color(0xFF55515A), error = Color(0xFFFF7777)
        )
        "frosted" -> androidx.compose.material3.darkColorScheme(
            primary = Color(0xFF8ED8FF), onPrimary = Color(0xFF062033),
            primaryContainer = Color(0xFF18384B), onPrimaryContainer = Color(0xFFDDF4FF),
            secondary = Color(0xFFC6B8FF), secondaryContainer = Color(0xFF302B49),
            onSecondaryContainer = Color(0xFFECE6FF), tertiary = Color(0xFF8FE3CE),
            background = Color(0xFF09131C), onBackground = Color(0xFFEAF6FC),
            surface = Color(0xCC142431), onSurface = Color(0xFFEAF6FC),
            surfaceVariant = Color(0xB3203644), onSurfaceVariant = Color(0xFFB8CBD6),
            outline = Color(0xFF496373), error = Color(0xFFFF8A9A)
        )
        "material" -> if (dark) androidx.compose.material3.darkColorScheme(
            primary = Color(0xFFB9C7FF), onPrimary = Color(0xFF17264D),
            primaryContainer = Color(0xFF304477), onPrimaryContainer = Color(0xFFE0E7FF),
            secondary = Color(0xFFC1C5DD), secondaryContainer = Color(0xFF41465B),
            onSecondaryContainer = Color(0xFFE0E2F9), tertiary = Color(0xFFE6B9D5),
            background = Color(0xFF111318), onBackground = Color(0xFFE2E2E9),
            surface = Color(0xFF191B22), onSurface = Color(0xFFE2E2E9),
            surfaceVariant = Color(0xFF444750), onSurfaceVariant = Color(0xFFC4C6D0),
            outline = Color(0xFF8E909A), error = Color(0xFFFFB4AB)
        ) else androidx.compose.material3.lightColorScheme(
            primary = Color(0xFF405B9A), onPrimary = Color.White,
            primaryContainer = Color(0xFFDCE2FF), onPrimaryContainer = Color(0xFF001849),
            secondary = Color(0xFF585E71), secondaryContainer = Color(0xFFDEE2F8),
            onSecondaryContainer = Color(0xFF151B2C), tertiary = Color(0xFF76536D),
            background = Color(0xFFF9F9FF), onBackground = Color(0xFF191B22),
            surface = Color(0xFFF9F9FF), onSurface = Color(0xFF191B22),
            surfaceVariant = Color(0xFFE1E2EC), onSurfaceVariant = Color(0xFF444750),
            outline = Color(0xFF747782), error = Color(0xFFBA1A1A)
        )
        else -> if (dark) AmoledColors else lightColorScheme(
            primary = Color(0xFF2E9E78), onPrimary = Color.White,
            primaryContainer = Color(0xFFE6DDFF), onPrimaryContainer = Color(0xFF1E0F4D),
            secondaryContainer = Color(0xFFDCE8FF), onSecondaryContainer = Color(0xFF0E2145),
            tertiaryContainer = Color(0xFFFFDDF4), onTertiaryContainer = Color(0xFF3A0F33),
            background = Color(0xFFF7F5FC), surface = Color.White,
            surfaceVariant = Color(0xFFECE8F7), onSurfaceVariant = Color(0xFF5B5870))
    }
    MaterialTheme(typography = if (mode == "material") androidx.compose.material3.Typography() else PragyaType, shapes = PragyaShapes, colorScheme = scheme, content = content)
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
    MxtcPromo()
    Box(Modifier.fillMaxSize()) {
    Scaffold(
        topBar = {
            TopBar(
                showContacts = tab == 3,
                onAddContact = {
                    try {
                        ctx.startActivity(Intent(Intent.ACTION_INSERT, android.provider.ContactsContract.Contacts.CONTENT_URI).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } catch (e: Exception) {
                        Toast.makeText(ctx, "Unable to open Contacts", Toast.LENGTH_SHORT).show()
                    }
                },
                onSettings = { showSettings = true }
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            val navSurface = when (ThemePrefs.mode) {
                "nothing" -> Color(0xFF080808)
                "premium" -> Color(0xFF101116)
                "frosted" -> Color(0xCC142431)
                else -> MaterialTheme.colorScheme.surface
            }
            NavigationBar(
                containerColor = navSurface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = if (ThemePrefs.mode == "nothing") 0.dp else 3.dp
            ) {
                val items = listOf("⌨" to "Keypad", "🕘" to "Recents", "🛡" to "Shield", "👤" to "Contacts", "💬" to "Messages")
                items.forEachIndexed { i, item ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = { Icon(navIcon(item.second), contentDescription = null) },
                        label = { Text(item.second, maxLines = 1, softWrap = false, fontSize = if (ThemePrefs.mode == "nothing") 10.sp else 11.sp, letterSpacing = if (ThemePrefs.mode == "nothing") 0.6.sp else 0.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
fun TopBar(
    showContacts: Boolean = false,
    onAddContact: () -> Unit = {},
    onSettings: () -> Unit
) {
    val s = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            L("PragyaCalls"),
            fontSize = if (ThemePrefs.mode == "nothing") 17.sp else 19.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = if (ThemePrefs.mode == "nothing") 1.2.sp else (-0.2).sp,
            color = s.onBackground,
            modifier = Modifier.weight(1f)
        )
        if (showContacts) {
            Text(
                L("Contacts"),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = s.onBackground,
                modifier = Modifier.padding(end = 2.dp)
            )
            IconButton(onClick = onAddContact) {
                Icon(Icons.Filled.Add, contentDescription = "Add contact", tint = s.onBackground)
            }
        }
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


fun navIcon(label: String): androidx.compose.ui.graphics.vector.ImageVector = when (label) {
    "Keypad" -> androidx.compose.material.icons.Icons.Filled.Dialpad
    "Recents" -> androidx.compose.material.icons.Icons.Filled.History
    "Shield" -> androidx.compose.material.icons.Icons.Filled.Shield
    "Contacts" -> androidx.compose.material.icons.Icons.Filled.Person
    "Messages" -> androidx.compose.material.icons.Icons.Filled.Chat
    else -> androidx.compose.material.icons.Icons.Filled.Info
}
