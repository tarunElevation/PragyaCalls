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

internal fun openRecentLink(ctx: android.content.Context, action: String, uri: String) {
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
                val cc = when (ThemePrefs.mode) {
                    "nothing" -> androidx.compose.ui.graphics.Color(0xFFEAEAEA)
                    "premium" -> androidx.compose.ui.graphics.Color(0xFFD8B875)
                    else -> androidx.compose.ui.graphics.Color(
                        listOf(0xFFE53935, 0xFF1E88E5, 0xFF7E57C2, 0xFF5E35B1)[i]
                    )
                }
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
                            CallLog.Calls.MISSED_TYPE -> 0xFFFFB3BA
                            CallLog.Calls.INCOMING_TYPE -> 0xFFB9A8FF
                            CallLog.Calls.OUTGOING_TYPE -> 0xFFA9A8B3
                            else -> 0xFF757575
                        }
                    )
                    val dur = if (e.duration > 0) " · ${e.duration / 60}m ${e.duration % 60}s" else ""
                    val sim = if (e.sim > 0) " · SIM ${e.sim}" else ""
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 3.dp)
.clip(RoundedCornerShape(20.dp))
.background(s.surfaceVariant)
.clickable { openIdx = if (openIdx == idx) -1 else idx }
.padding(horizontal = 14.dp, vertical = 12.dp),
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
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
colors = ButtonDefaults.buttonColors(containerColor = s.primaryContainer, contentColor = s.primary)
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
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
colors = ButtonDefaults.buttonColors(containerColor = s.primaryContainer, contentColor = s.primary)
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
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
colors = ButtonDefaults.buttonColors(containerColor = s.primaryContainer, contentColor = s.primary)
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
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
colors = ButtonDefaults.buttonColors(containerColor = s.primaryContainer, contentColor = s.primary)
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


