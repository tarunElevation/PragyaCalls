package com.pragya.calls

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile

import android.Manifest
import android.app.role.RoleManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Telephony
import android.telephony.SmsManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ChatMsg(val id: Long, val body: String, val date: Long, val sent: Boolean, val img: String? = null)

@Suppress("DEPRECATION")
private fun smsManager(ctx: Context): SmsManager =
    if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(SmsManager::class.java) else SmsManager.getDefault()

object SmsStore {
    fun isDefault(ctx: Context) = Telephony.Sms.getDefaultSmsPackage(ctx) == ctx.packageName

    fun thread(ctx: Context, address: String): List<ChatMsg> {
        val out = ArrayList<ChatMsg>()
        val digits = address.filter { it.isDigit() }
        val key = if (digits.length >= 10) digits.takeLast(10) else address
        try {
            ctx.contentResolver.query(
                Uri.parse("content://sms"),
                arrayOf("_id", "body", "date", "type"),
                "address LIKE ?", arrayOf("%" + key), "date ASC"
            )?.use { c ->
                while (c.moveToNext()) {
                    val type = c.getInt(3)
                    if (type == 1 || type == 2) out.add(ChatMsg(c.getLong(0), c.getString(1) ?: "", c.getLong(2), type == 2))
                }
            }
        } catch (_: Exception) {}
        return out
    }

    fun send(ctx: Context, to: String, body: String) {
        val sm = smsManager(ctx)
        sm.sendMultipartTextMessage(to, null, sm.divideMessage(body), null, null)
        try {
            val v = ContentValues()
            v.put("address", to)
            v.put("body", body)
            v.put("date", System.currentTimeMillis())
            v.put("type", 2)
            v.put("read", 1)
            ctx.contentResolver.insert(Uri.parse("content://sms/sent"), v)
        } catch (_: Exception) {}
    }
}

@Composable
fun SmsChatDialog(address0: String, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val s = MaterialTheme.colorScheme
    var to by remember { mutableStateOf(address0) }
    var text by remember { mutableStateOf("") }
    var tick by remember { mutableStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) tick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val isDef = SmsStore.isDefault(ctx)
    val msgs = remember(tick, to) { if (to.isBlank()) emptyList() else MmsStore.merged(ctx, to) }
    val listState = rememberLazyListState()
    val df = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
    LaunchedEffect(msgs.size) { if (msgs.isNotEmpty()) listState.scrollToItem(msgs.size - 1) }

    var pendingImg by remember { mutableStateOf<Uri?>(null) }
    val imgPick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u: Uri? -> if (u != null) pendingImg = u }
    fun doSend() {
        val n = to.trim()
        val b = text.trim()
        if (n.isEmpty() || (b.isEmpty() && pendingImg == null)) return
        try {
            val pi0 = pendingImg
            if (pi0 != null) { pendingImg = null; val bb = b; Thread { val okk = MmsOut.send(ctx, n, bb, pi0); android.os.Handler(android.os.Looper.getMainLooper()).post { if (!okk) Toast.makeText(ctx, L("MMS could not be sent"), Toast.LENGTH_LONG).show(); tick++ } }.start() } else SmsStore.send(ctx, n, b)
            text = ""
            tick++
        } catch (e: Exception) {
            Toast.makeText(ctx, "Send failed: " + e.message, Toast.LENGTH_LONG).show()
        }
    }
    val sendPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) doSend() }
    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { tick++ }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = s.background) {
            Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onClose) { Text("←", fontSize = 22.sp) }
                    Box(Modifier.size(42.dp).background(s.primaryContainer, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) { Text("💬", fontSize = 21.sp) }
                    Spacer(Modifier.width(10.dp))
                    if (address0.isEmpty()) {
                        OutlinedTextField(
                            to, { to = it }, label = { Text(L("To (number)")) }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Column(Modifier.weight(1f)) {
                            Text(to, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text(if (isDef) L("SMS conversation") else L("Default SMS app required"), fontSize = 11.sp, color = s.onSurfaceVariant)
                        }
                    }
                }
                if (!isDef) {
                    Card(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0x33FFB74D))
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text(L("Set PragyaCalls as your default SMS app"), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(L("Once selected, return here and this notice will disappear automatically."), fontSize = 12.sp, color = s.onSurfaceVariant)
                            Spacer(Modifier.height(6.dp))
                            Button(onClick = {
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
                                } catch (_: Exception) {}
                            }) { Text(L("Set as default SMS app")) }
                        }
                    }
                }
                LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp), state = listState) {
                    items(msgs, key = { it.id }) { m ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            horizontalArrangement = if (m.sent) Arrangement.End else Arrangement.Start
                        ) {
                            Column(
                                Modifier.widthIn(max = 280.dp)
                                    .background(if (m.sent) Color(0xFF1B5E20) else s.surfaceVariant, RoundedCornerShape(16.dp))
                                    .padding(10.dp)
                            ) {
                                Column {
if (m.img != null) {
val bmp = remember(m.img) { loadMmsImg(ctx, m.img) }
if (bmp != null) androidx.compose.foundation.Image(bitmap = bmp.asImageBitmap(), contentDescription = null, modifier = Modifier.width(200.dp))
}
if (m.body.isNotBlank()) Text(m.body, fontSize = 14.sp, color = if (m.sent) Color.White else s.onSurfaceVariant)
}
                                Text(
                                    df.format(Date(m.date)), fontSize = 10.sp,
                                    color = if (m.sent) Color(0xFFB9F6CA) else s.onSurfaceVariant.copy(alpha = 0.7f)
                                )
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(8.dp).background(s.surfaceVariant, RoundedCornerShape(24.dp)).padding(horizontal = 4.dp, vertical = 3.dp), verticalAlignment = Alignment.Bottom) {
                    IconButton(onClick = { imgPick.launch("image/*") }) { Icon(Icons.Filled.AttachFile, L("Attach photo"), tint = if (pendingImg != null) s.primary else s.onSurfaceVariant) }
                    OutlinedTextField(
                        text, { text = it }, placeholder = { Text(L("Message")) },
                        modifier = Modifier.weight(1f), maxLines = 4, shape = RoundedCornerShape(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = {
                        if (!isDef) {
                            Toast.makeText(ctx, "Set Pragya as default SMS app first", Toast.LENGTH_SHORT).show()
                        } else if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED) {
                            doSend()
                        } else {
                            sendPerm.launch(Manifest.permission.SEND_SMS)
                        }
                    }, shape = PragyaThemeTokens.buttonShape) { Text("➤") }
                }
            }
        }
    }
}
