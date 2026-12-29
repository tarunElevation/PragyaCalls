package com.pragya.calls

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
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
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted = it[Manifest.permission.READ_SMS] == true }
    if (!granted) {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("💬", fontSize = 48.sp)
            Spacer(Modifier.height(12.dp))
            Text(L("Allow access to view messages"), fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.height(16.dp))
            Button(onClick = { launcher.launch(arrayOf(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS, Manifest.permission.SEND_SMS)) }) { Text(L("Allow SMS access")) }
        }
        return
    }

    var all by remember { mutableStateOf<List<PmMsg>?>(null) }
    var filter by remember { mutableStateOf("All") }
    LaunchedEffect(granted) { all = withContext(Dispatchers.IO) { loadSms(ctx) } }
    val list = all
    if (list == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val counts = list.groupingBy { it.cat }.eachCount()
    val shown = if (filter == "All") list.filter { it.cat != "Spam" } else list.filter { it.cat == filter }
    val df = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        var showSettings by remember { mutableStateOf(false) }
        if (showSettings) MessageSettingsDialog { showSettings = false }
        var chatWith by remember { mutableStateOf<String?>(null) }
        chatWith?.let { SmsChatDialog(it) { chatWith = null } }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(L("Messages"), fontSize = if (ThemePrefs.mode == "nothing") 23.sp else 22.sp, fontWeight = FontWeight.Bold, letterSpacing = if (ThemePrefs.mode == "nothing") 0.8.sp else 0.sp, modifier = Modifier.weight(1f).padding(vertical = 8.dp))
            TextButton(onClick = { showSettings = true }) { Text("⚙️", fontSize = 20.sp) }
            TextButton(onClick = { chatWith = "" }) { Text("✏️", fontSize = 20.sp) }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("All", "Bank", "Govt", "OTP", "Fraud", "Other", "Spam")) { f ->
                val n = if (f == "All") list.count { it.cat != "Spam" } else (counts[f] ?: 0)
                FilterChip(
                    selected = filter == f,
                    onClick = { filter = f },
                    label = { Text(catIcon(f) + " " + f + " (" + n + ")") }
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        if (shown.isEmpty()) Text(L("No messages"), modifier = Modifier.padding(16.dp))
        LazyColumn(Modifier.fillMaxSize()) {
            items(shown, key = { it.id }) { m ->
                var open by remember { mutableStateOf(false) }
                val c = catColor(m.cat)
                Card(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { chatWith = m.sender },
                    shape = PragyaThemeTokens.cardShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (ThemePrefs.mode == "frosted") 0.78f else 1f))
                ) {
                    Row(Modifier.height(IntrinsicSize.Min)) {
                        Box(Modifier.width(6.dp).fillMaxHeight().background(c))
                        Column(Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    m.sender, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                                Text(catIcon(m.cat) + " " + m.cat, color = c, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Text(df.format(Date(m.date)), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                m.body, fontSize = 13.sp,
                                maxLines = if (open) 30 else 3, overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
