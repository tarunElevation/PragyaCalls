package com.pragya.calls

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.app.role.RoleManager
import android.content.Intent
import android.os.Build
import android.provider.Telephony
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class PmMsg(val id: Long, val sender: String, val body: String, val date: Long, val cat: String)

private val GOV_S = listOf("GOV", "GOI", "UIDAI", "AADHA", "EPFO", "IRCTC", "INCTAX", "ITDEPT", "NICSMS", "UMANG", "MYGOV", "PMKISN", "PARIVA", "DIGLCK", "CBDT", "GSTN", "NPCI", "DLOCKR")
private val GOV_B = listOf("aadhaar", "aadhar", "income tax", "e-challan", "epfo", "pension", "government of india", "uidai", "ration card", "pm kisan", "digilocker")
private val OTP_B = listOf("otp", "one time password", "verification code")
private val BANK_S = listOf("HDFC", "SBI", "ICICI", "AXIS", "KOTAK", "PNB", "CANBNK", "UNION", "IDFC", "YESBNK", "INDUS", "PAYTM", "PHONEPE", "GPAY", "BHIM", "AUBANK", "FEDERL", "UCOBNK", "JIOPAY")
private val TXN_B = listOf("debited", "credited", "a/c", "balance", "withdrawn", "upi ref", "txn")
private val BANK_B = listOf("account", "bank", "neft", "imps", "emi", "credit card", "upi")
private val SPAM_B = listOf("offer", "winner", "lottery", "congratulations", "click", "free", "discount", "sale", "cashback", "limited time", "apply now", "exclusive", "subscribe", "pre-approved", "instant loan", "t&c")

private fun has(t: String, keys: List<String>) = keys.any { t.contains(it) }

fun classify(sender: String, body: String): String {
    val s = sender.uppercase(Locale.ROOT)
    val b = body.lowercase(Locale.ROOT)
    if (s.endsWith("-P")) return "Spam"
    if (b.contains("http") && has(b, listOf("kyc", "blocked", "suspend", "expire", "verify your", "update your pan", "claim", "prize", "lottery", "winner"))) return "Fraud"
    if (has(s, GOV_S) || has(b, GOV_B)) return "Govt"
    if (has(b, OTP_B)) return "OTP"
    val txn = has(b, TXN_B)
    if (has(s, BANK_S) || txn || has(b, BANK_B)) {
        return if (has(b, SPAM_B) && !txn) "Spam" else "Bank"
    }
    val numeric = s.all { it.isDigit() || it == '+' }
    if (has(b, SPAM_B) || (numeric && b.contains("http"))) return "Spam"
    return "Other"
}

private fun loadSms(ctx: Context): List<PmMsg> {
    val out = ArrayList<PmMsg>()
    try {
        ctx.contentResolver.query(
            Uri.parse("content://sms/inbox"),
            arrayOf("_id", "address", "body", "date"), null, null, "date DESC"
        )?.use { c ->
            while (c.moveToNext() && out.size < 500) {
                val sender = c.getString(1) ?: "Unknown"
                val body = c.getString(2) ?: ""
                val cat = classify(sender, body)
                val dt = c.getLong(3)
                if (!(cat == "OTP" && MsgPrefs.otpExpired(ctx, dt))) out.add(PmMsg(c.getLong(0), sender, body, dt, cat))
            }
        }
    } catch (_: Exception) {}
    return out
}

private fun catColor(c: String) = when (c) {
    "Bank" -> Color(0xFF1565C0)
    "Govt" -> Color(0xFFEF6C00)
    "OTP" -> Color(0xFF6A1B9A)
    "Spam" -> Color(0xFFC62828)
    "Fraud" -> Color(0xFFAD1457)
    else -> Color(0xFF757575)
}

fun catIcon(c: String) = when (c) {
    "Bank" -> "🏦"
    "Govt" -> "🏛️"
    "OTP" -> "🔐"
    "Spam" -> "🚫"
    "Fraud" -> "⚠️"
    "Other" -> "💬"
    else -> "📩"
}

@Composable
fun MessagesTab() {
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var roleTick by remember { mutableStateOf(0) }
    val isDefaultSms = remember(roleTick) { SmsStore.isDefault(ctx) }
    var granted by remember(roleTick) {
        mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED)
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) roleTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        granted = ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
        roleTick++
    }
    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        roleTick++
    }
    fun requestSmsRole() {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                val rm = ctx.getSystemService(RoleManager::class.java)
                if (rm.isRoleAvailable(RoleManager.ROLE_SMS)) {
                    roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_SMS))
                }
            } else {
                roleLauncher.launch(
                    Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT)
                        .putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, ctx.packageName)
                )
            }
        } catch (_: Exception) {
            Toast.makeText(ctx, L("Could not open SMS app selection"), Toast.LENGTH_LONG).show()
        }
    }

    if (!isDefaultSms) {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                Modifier.size(76.dp).background(Color(0xFF30204C), RoundedCornerShape(24.dp)),
                contentAlignment = Alignment.Center
            ) { Text("💬", fontSize = 38.sp) }
            Spacer(Modifier.height(18.dp))
            Text(L("Make Pragya your messaging app"), fontWeight = FontWeight.Bold, fontSize = 21.sp)
            Spacer(Modifier.height(8.dp))
            Text(
                L("Choose PragyaCalls as the default SMS app to view and manage your messages here."),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 14.sp
            )
            Spacer(Modifier.height(18.dp))
            Button(onClick = { requestSmsRole() }, shape = RoundedCornerShape(16.dp)) {
                Text(L("Set as default SMS app"))
            }
            TextButton(onClick = { roleTick++ }) { Text(L("Check again")) }
        }
        return
    }

    if (!granted) {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("🔐", fontSize = 42.sp)
            Spacer(Modifier.height(12.dp))
            Text(L("Allow access to view messages"), fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Spacer(Modifier.height(8.dp))
            Text(L("SMS access is requested only after PragyaCalls is selected as your default messaging app."),
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            Spacer(Modifier.height(16.dp))
            Button(onClick = {
                permissionLauncher.launch(arrayOf(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS, Manifest.permission.SEND_SMS))
            }) { Text(L("Allow SMS access")) }
        }
        return
    }

    var all by remember { mutableStateOf<List<PmMsg>?>(null) }
    var filter by remember { mutableStateOf("All") }
    var query by remember { mutableStateOf("") }
    var showSettings by remember { mutableStateOf(false) }
    var chatWith by remember { mutableStateOf<String?>(null) }
    if (showSettings) MessageSettingsDialog { showSettings = false }
    chatWith?.let { SmsChatDialog(it) { chatWith = null; roleTick++ } }
    LaunchedEffect(granted, roleTick) { all = withContext(Dispatchers.IO) { loadSms(ctx) } }
    val list = all
    val df = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(L("Messages"), fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Text(L("Your conversations, in one place"), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { roleTick++ }) { Text("↻", fontSize = 23.sp) }
            IconButton(onClick = { showSettings = true }) { Text("⚙", fontSize = 21.sp) }
            IconButton(onClick = { chatWith = "" }) { Text("＋", fontSize = 25.sp, color = MaterialTheme.colorScheme.primary) }
        }
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(L("Search messages or numbers")) },
            leadingIcon = { Text("⌕", fontSize = 22.sp) },
            singleLine = true,
            shape = RoundedCornerShape(18.dp)
        )
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            val counts = list.orEmpty().groupingBy { it.cat }.eachCount()
            items(listOf("All", "Bank", "Govt", "OTP", "Fraud", "Other", "Spam")) { f ->
                val n = if (f == "All") list.orEmpty().count { it.cat != "Spam" } else (counts[f] ?: 0)
                FilterChip(selected = filter == f, onClick = { filter = f },
                    label = { Text(catIcon(f) + " " + f + " · " + n) })
            }
        }
        Spacer(Modifier.height(6.dp))
        if (list == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            val shown = list.filter { m ->
                (filter == "All" && m.cat != "Spam" || filter == m.cat) &&
                    (query.isBlank() || m.sender.contains(query, true) || m.body.contains(query, true))
            }
            if (shown.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (query.isBlank()) "✉" else "⌕", fontSize = 42.sp)
                        Text(if (query.isBlank()) L("No messages yet") else L("No matching messages"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 12.dp)) {
                    items(shown, key = { it.id }) { m ->
                        val color = catColor(m.cat)
                        Card(
                            Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { chatWith = m.sender },
                            shape = PragyaThemeTokens.cardShape,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (ThemePrefs.mode == "frosted") 0.78f else 1f))
                        ) {
                            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier.size(46.dp).background(color.copy(alpha = 0.16f), RoundedCornerShape(15.dp)),
                                    contentAlignment = Alignment.Center
                                ) { Text(catIcon(m.cat), fontSize = 22.sp) }
                                Spacer(Modifier.width(11.dp))
                                Column(Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(m.sender, fontWeight = FontWeight.Bold, maxLines = 1,
                                            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                        Text(df.format(Date(m.date)), fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(m.body, fontSize = 13.sp, maxLines = 2,
                                        overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.height(5.dp))
                                    Text(m.cat, color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
