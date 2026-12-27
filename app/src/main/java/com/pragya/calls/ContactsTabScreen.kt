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


