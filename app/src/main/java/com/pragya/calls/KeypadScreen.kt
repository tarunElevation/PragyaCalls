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

internal val KEYROWS = listOf(
    listOf("1" to "", "2" to "ABC", "3" to "DEF"),
    listOf("4" to "GHI", "5" to "JKL", "6" to "MNO"),
    listOf("7" to "PQRS", "8" to "TUV", "9" to "WXYZ"),
    listOf("*" to "", "0" to "+", "#" to "")
)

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
    val panel = when (ThemePrefs.mode) {
        "nothing" -> Color(0xFF202020)
        "premium" -> Color(0xFF29252B)
        "frosted" -> Color(0xCC203B4A)
        "material" -> s.surfaceVariant
        else -> s.primaryContainer
    }
    val digits = number.filter { it.isDigit() }
    val shown = remember(digits, contacts) {
        if (digits.length < 2) emptyList<Contact>()
        else contacts.filter {
            (digits.length >= 3 && it.number.filter { c -> c.isDigit() }.contains(digits)) ||
                Util.t9Match(it.name, digits)
        }
    }

    val bgTop = s.background
    val bgBot = when (ThemePrefs.mode) {
        "nothing" -> s.surface
        "premium" -> s.surfaceVariant
        "frosted" -> s.surface.copy(alpha = 0.78f)
        "material" -> s.surfaceVariant
        else -> s.surface
    }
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
                        .clip(PragyaThemeTokens.buttonShape)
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
                        .clip(PragyaThemeTokens.buttonShape)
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
                    Text(
                        dn,
                        modifier = Modifier.weight(1f),
                        fontSize = 17.sp,
                        lineHeight = 21.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = s.onBackground,
                        maxLines = 3,
                        softWrap = true,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            }
            var numMenu by remember { mutableStateOf(false) }
            val clipMgr = androidx.compose.ui.platform.LocalClipboardManager.current
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Text(
                    if (number.isEmpty()) "Enter number" else number,
                    modifier = Modifier.fillMaxWidth()
                        .clip(PragyaThemeTokens.cardShape)
                        .background(if (ThemePrefs.mode == "frosted") s.surface.copy(alpha = 0.62f) else s.surfaceVariant)
                        .combinedClickable(onClick = {}, onLongClick = { numMenu = true })
                        .padding(horizontal = 12.dp, vertical = 24.dp),
                    textAlign = TextAlign.Center,
                    fontSize = when {
                        number.length <= 10 -> 36.sp
                        number.length <= 13 -> 30.sp
                        number.length <= 16 -> 25.sp
                        number.length <= 20 -> 21.sp
                        else -> 18.sp
                    },
                    fontWeight = FontWeight.SemiBold,
                    color = if (number.isEmpty()) s.onSurfaceVariant else s.onBackground,
                    maxLines = 1,
                    softWrap = false,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Clip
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
                    .clip(PragyaThemeTokens.cardShape)
                    .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(s.primary, s.tertiary)))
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

