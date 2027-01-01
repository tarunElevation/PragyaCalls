package com.pragya.calls

import androidx.compose.ui.graphics.luminance

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.ContactsContract
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class CcInfo(val email: String? = null, val insta: String? = null, val fb: String? = null)

private fun ccDigits(s: String): String {
    val d = s.filter { it.isDigit() }
    return when {
        d.length == 10 -> "91" + d
        d.length == 11 && d.startsWith("0") -> "91" + d.drop(1)
        else -> d
    }
}

private fun ccOpen(ctx: Context, url: String) {
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
    }
}

private fun ccSend(ctx: Context, uri: String) {
    try {
        ctx.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse(uri)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
    }
}

private fun ccAddContact(ctx: Context) {
    try {
        val i = Intent(Intent.ACTION_INSERT, ContactsContract.Contacts.CONTENT_URI)
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(i)
    } catch (e: Exception) {
    }
}

private fun ccLink(v: String): String = if (v.startsWith("http")) v else "https://" + v

private fun ccGetId(ctx: Context, kind: String, id: Long): String =
    ctx.getSharedPreferences("pragya_social", Context.MODE_PRIVATE).getString(kind + "_" + id, "") ?: ""

private fun ccSocialUrl(kind: String, v: String): String {
    val x = v.trim()
    if (x.startsWith("http")) return x
    val u = x.removePrefix("@")
    return if (kind == "ig") "https://www.instagram.com/" + u else "https://www.facebook.com/" + u
}

private fun loadCcPhoto(ctx: Context, id: Long): Bitmap? {
    java.io.File(ctx.filesDir, "ccphoto_" + id + ".jpg").let { f -> if (f.exists()) android.graphics.BitmapFactory.decodeFile(f.path)?.let { return it } }
    if (id == 0L) return null
    return try {
        val uri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, id)
        ContactsContract.Contacts.openContactPhotoInputStream(ctx.contentResolver, uri, true)?.use {
            BitmapFactory.decodeStream(it)
        }
    } catch (e: Exception) {
        null
    }
}

private fun loadCcInfo(ctx: Context, id: Long): CcInfo {
    if (id == 0L) return CcInfo()
    var email: String? = null
    var insta: String? = null
    var fb: String? = null
    try {
        ctx.contentResolver.query(
            ContactsContract.Data.CONTENT_URI,
            arrayOf(ContactsContract.Data.MIMETYPE, ContactsContract.Data.DATA1),
            ContactsContract.Data.CONTACT_ID + " = ?",
            arrayOf(id.toString()),
            null
        )?.use { c ->
            while (c.moveToNext()) {
                val mt = c.getString(0) ?: continue
                val v = c.getString(1) ?: continue
                if (v.isBlank()) continue
                if (mt == ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE) {
                    if (email == null) email = v
                } else {
                    val low = v.lowercase()
                    if (low.contains("instagram")) insta = ccLink(v)
                    if (low.contains("facebook") || low.contains("fb.com")) fb = ccLink(v)
                }
            }
        }
    } catch (e: Exception) {
    }
    return CcInfo(email, insta, fb)
}
// END1

@Composable
private fun CcIcon(label: String, onClick: () -> Unit) {
    val bg = when (label) { "💬", "f" -> ccTheme(Color(0xFF0F2A4D), Color(0xFFD6E6FF)); "W" -> ccTheme(Color(0xFF123018), Color(0xFFD8F2DD)); "IG" -> ccTheme(Color(0xFF3A1414), Color(0xFFFAD8D8)); else -> ccTheme(Color(0xFF333338), Color(0xFFE6E6EA)) }
    Box(
        Modifier.width(LocalCcTile.current).height(40.dp).clip(RoundedCornerShape(10.dp)).background(bg).clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.size(22.dp)) { BrandIcon(label) }
    }
}

@Composable
private fun CcSearch(q: String, onChange: (String) -> Unit) {
    val s = MaterialTheme.colorScheme
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp).height(44.dp)
            .border(1.dp, s.outline, RoundedCornerShape(22.dp)).padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        if (q.isEmpty()) Text(L("Search contacts"), fontSize = 14.sp, color = s.onSurfaceVariant)
        BasicTextField(
            value = q,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(fontSize = 14.sp, color = s.onSurface),
            cursorBrush = SolidColor(s.primary),
            modifier = Modifier.fillMaxWidth().padding(end = 36.dp)
        )
        Box(Modifier.align(Alignment.CenterEnd)) { SearchMic { onChange(it) } }
    }
}

@Composable
private fun CcCard(c: Contact, onOpen: () -> Unit, onCall: () -> Unit, left: @Composable () -> Unit = {}, right: @Composable () -> Unit = {}) {
    val ctx = LocalContext.current
    val s = MaterialTheme.colorScheme
    val photo by produceState<Bitmap?>(ccPhotoCache.get(c.id to ccPhotoVer.value), c.id, ccPhotoVer.value) {
        val key = c.id to ccPhotoVer.value
        val hit = ccPhotoCache.get(key)
        if (hit != null) { value = hit } else {
            kotlinx.coroutines.delay(120)
            val b = withContext(Dispatchers.IO) { loadCcPhoto(ctx, c.id) ?: loadWaPhoto(ctx, c.id) }
            if (b != null) ccPhotoCache.put(key, b)
            value = b
        }
    }
    val info by produceState(ccInfoCache.get(c.id) ?: CcInfo(), c.id) {
        val hit = ccInfoCache.get(c.id)
        if (hit != null) { value = hit } else {
            kotlinx.coroutines.delay(120)
            val r = withContext(Dispatchers.IO) { loadCcInfo(ctx, c.id) }
            ccInfoCache.put(c.id, r)
            value = r
        }
    }
    val msgOpen = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val emAsk = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val emText = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    val emPrefs = ctx.getSharedPreferences("pragya_social", Context.MODE_PRIVATE)
    val sendEmail: () -> Unit = {
        val em = emPrefs.getString("em_" + c.id, "") ?: ""
        if (em.isBlank()) { emText.value = ""; emAsk.value = true } else ccSend(ctx, "mailto:" + em)
    }
    if (emAsk.value) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { emAsk.value = false },
            title = { Text(L("Add email")) },
            text = {
                androidx.compose.material3.OutlinedTextField(
                    value = emText.value, onValueChange = { emText.value = it },
                    singleLine = true, placeholder = { Text(L("name@gmail.com")) }
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    val e = emText.value.trim()
                    if (e.contains("@")) {
                        emPrefs.edit().putString("em_" + c.id, e).apply()
                        emAsk.value = false
                        ccSend(ctx, "mailto:" + e)
                    } else {
                        Toast.makeText(ctx, "Enter a valid email", Toast.LENGTH_SHORT).show()
                    }
                }) { Text(L("Save")) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { emAsk.value = false }) { Text(L("Cancel")) }
            }
        )
    }
    val big = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    if (big.value) {
        androidx.compose.ui.window.Dialog(onDismissRequest = { big.value = false }) {
            Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(PragyaThemeTokens.cardShape).clickable { big.value = false }, contentAlignment = Alignment.Center) {
                val bp = photo
                if (bp != null) Image(bp.asImageBitmap(), c.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Avatar(c.name, 280.dp)
            }
        }
    }
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        val w = (maxWidth - 92.dp) / 4.5f
        val pw = w * 1.5f
        androidx.compose.runtime.CompositionLocalProvider(LocalCcTile provides w) {
            Row(
                Modifier.fillMaxWidth().clip(PragyaThemeTokens.cardShape)
                    .background(s.surfaceVariant.copy(alpha = if (ThemePrefs.mode == "frosted") 0.76f else 1f)).padding(8.dp)
            ) {
                Column(Modifier.width(w * 3 + 12.dp)) {
                    Row(Modifier.height(40.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            c.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = s.onSurface,
                            maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, false)
                        )
                        Spacer(Modifier.width(6.dp))
                        left()
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CcIcon("f") {
                            val saved = ccGetId(ctx, "fb", c.id).ifBlank { info.fb ?: "" }
                            if (saved.isBlank()) {
                                Toast.makeText(ctx, "No Facebook ID — add it in Edit", Toast.LENGTH_LONG).show()
                            } else {
                                ccOpen(ctx, ccSocialUrl("fb", saved))
                            }
                        }
                        CcIcon("W") { ccOpen(ctx, "https://wa.me/" + ccDigits(c.number)) }
                        CcIcon("IG") {
                            val saved = ccGetId(ctx, "ig", c.id).ifBlank { info.insta ?: "" }
                            if (saved.isBlank()) {
                                Toast.makeText(ctx, "No Instagram ID — add it in Edit", Toast.LENGTH_LONG).show()
                            } else {
                                ccOpen(ctx, ccSocialUrl("ig", saved))
                            }
                        }
                        VideoCallButton(c.name, c.number)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box {
                            CcIcon("💬") { msgOpen.value = true }
                            androidx.compose.material3.DropdownMenu(
                                expanded = msgOpen.value,
                                onDismissRequest = { msgOpen.value = false },
                                modifier = Modifier.width(170.dp).background(s.surface, PragyaThemeTokens.buttonShape)
                            ) {
                                androidx.compose.material3.DropdownMenuItem(
                                    text = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(Modifier.size(22.dp)) { BrandIcon("💬") }
                                            Spacer(Modifier.width(12.dp))
                                            Text(L("SMS"), color = ccTheme(Color.White, Color.Black), fontSize = 15.sp)
                                        }
                                    },
                                    onClick = { msgOpen.value = false; ccSend(ctx, "sms:" + c.number) }
                                )
                                androidx.compose.material3.DropdownMenuItem(
                                    text = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Default.Email, null, tint = Color(0xFFFFB300), modifier = Modifier.size(22.dp))
                                            Spacer(Modifier.width(12.dp))
                                            Text(L("Email"), color = ccTheme(Color.White, Color.Black), fontSize = 15.sp)
                                        }
                                    },
                                    onClick = { msgOpen.value = false; sendEmail() }
                                )
                            }
                        }
                        right()
                    }
                }
                Spacer(Modifier.width(6.dp))
                Box(
                    Modifier.width(pw).height(132.dp).clip(PragyaThemeTokens.cardShape)
                        .background(ccTheme(Color(0xFF333338), Color(0xFFE6E6EA))).clickable { big.value = true },
                    contentAlignment = Alignment.Center
                ) {
                    val p = photo
                    if (p != null) {
                        Image(p.asImageBitmap(), c.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    } else {
                        Avatar(c.name, pw)
                    }
                }
                Spacer(Modifier.width(6.dp))
                Box(
                    Modifier.width(52.dp).height(132.dp).clip(PragyaThemeTokens.buttonShape)
                        .background(ccTheme(Color(0xFF123018), Color(0xFFD8F2DD))).clickable { onCall() },
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Default.Call, null, tint = Color(0xFF3DDC84), modifier = Modifier.size(28.dp))
                }
            }
        }
    }
}
// END2

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ContactsListCards(
    contacts: List<Contact>,
    onOpen: (Contact) -> Unit,
    onCall: (String) -> Unit,
    onReload: () -> Unit = {}
) {
    val s = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    WaAccessPrompt()
    var q by remember { mutableStateOf("") }
    val shown = remember(q, contacts) {
        val digits = q.filter { it.isDigit() }
        if (q.isBlank()) contacts
        else contacts.filter {
            it.name.contains(q, ignoreCase = true) ||
                (digits.isNotEmpty() && it.number.filter { c -> c.isDigit() }.contains(digits))
        }
    }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var selIdx by remember { mutableStateOf(0) }
    var userDrag by remember { mutableStateOf(false) }
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect {
            if (it is androidx.compose.foundation.interaction.DragInteraction.Start) userDrag = true
        }
    }
    LaunchedEffect(q) { selIdx = 0; listState.scrollToItem(0) }
    LaunchedEffect(listState) {
        androidx.compose.runtime.snapshotFlow { listState.isScrollInProgress }.collect { moving ->
            if (!moving && userDrag) {
                userDrag = false
                val n = listState.layoutInfo.visibleItemsInfo.minByOrNull { abs(it.offset) }?.index
                if (n != null) selIdx = n.coerceIn(0, (shown.size - 1).coerceAtLeast(0))
            }
        }
    }
    LaunchedEffect(listState) {
        androidx.compose.runtime.snapshotFlow {
            if (listState.isScrollInProgress) listState.layoutInfo.visibleItemsInfo.minByOrNull { abs(it.offset) }?.index else null
        }.collect { n ->
            if (n != null) selIdx = n.coerceIn(0, (shown.size - 1).coerceAtLeast(0))
        }
    }
    val current = selIdx
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(top = 6.dp, start = 12.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                L("Contacts"), fontSize = 26.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            BulkContactsManagerButton(contacts, onReload)
            LocalContactGroupsButton(contacts)
            Box(
                Modifier.size(40.dp).clip(PragyaThemeTokens.buttonShape)
                    .background(s.primary).clickable { ccAddContact(ctx) },
                contentAlignment = Alignment.Center
            ) {
                Text("+", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
        Spacer(Modifier.height(4.dp))
        CcSearch(q) { q = it }
        if (shown.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    L("No contacts found.\nAllow the Contacts permission if this stays empty."),
                    textAlign = TextAlign.Center,
                    color = s.onSurfaceVariant
                )
            }
        } else if (ThemePrefs.mode == "premium") {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(shown, key = { it.id }) { item ->
                    PremiumContactTile(
                        contact = item,
                        onOpen = { onOpen(item) },
                        onCall = { onCall(item.number) }
                    )
                }
            }
        } else if (ThemePrefs.mode == "nothing") {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                items(shown, key = { it.id }) { item ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 2.dp)
                            .clip(PragyaThemeTokens.cardShape)
                            .background(s.surfaceVariant)
                            .clickable { onOpen(item) }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Avatar(item.name, 38.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.name, color = s.onSurface, fontWeight = FontWeight.Medium, maxLines = 1)
                            Text(item.number, color = s.onSurfaceVariant, fontSize = 12.sp, maxLines = 1)
                        }
                        IconButton(onClick = { onCall(item.number) }) {
                            Icon(Icons.Filled.Call, contentDescription = "Call", tint = s.onSurface)
                        }
                    }
                }
            }
        } else if (ThemePrefs.mode == "material") {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(shown, key = { it.id }) { item ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { onOpen(item) },
                        shape = PragyaThemeTokens.cardShape,
                        colors = CardDefaults.cardColors(containerColor = s.surfaceVariant)
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Avatar(item.name, 46.dp)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(item.name, color = s.onSurface, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Text(item.number, color = s.onSurfaceVariant, fontSize = 12.sp, maxLines = 1)
                            }
                            IconButton(onClick = { onCall(item.number) }) {
                                Icon(Icons.Filled.Call, contentDescription = "Call", tint = s.primary)
                            }
                            IconButton(onClick = { onOpen(item) }) {
                                Icon(Icons.Filled.Info, contentDescription = "Details", tint = s.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        } else {
            val c = shown[current.coerceIn(0, shown.lastIndex)]
            val numbers = remember(c.id, contacts) {
                val l = contacts.filter { it.id == c.id }.map { it.number }.distinct()
                if (l.isEmpty()) listOf(c.number) else l
            }
            Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                CcCard(c, { onOpen(c) }, { onCall(c.number) },
                    left = { key(c.id) { ContactActionsRow(c, numbers, { onReload() }, 3, { onReload() }) } },
                    right = { key(c.id) { ContactActionsRow(c, numbers, { onReload() }, 4, { onReload() }) } })
            }
            
            Spacer(Modifier.height(6.dp))
            LazyColumn(
                state = listState,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 0.40f).dp),
                flingBehavior = rememberSnapFlingBehavior(listState),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(shown) { i, item ->
                    val sel = i == current
                    Row(
                        Modifier.fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 3.dp)
                            .clip(PragyaThemeTokens.cardShape)
                            .background(if (sel) s.primary else s.surfaceVariant.copy(alpha = if (ThemePrefs.mode == "frosted") 0.42f else 0f))
                            .clickable { selIdx = i; scope.launch { listState.animateScrollToItem(i) } }
                            .padding(horizontal = 14.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CcLetterBox(shown, i)
                                Avatar(item.name, 34.dp)
                        Column(
                            modifier = Modifier.weight(1f).padding(end = 62.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                item.name,
                                textAlign = TextAlign.Center,
                                fontSize = 16.sp,
                                maxLines = 1,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                                color = if (sel) s.onPrimary else s.onSurface
                            )
                            Text(
                                item.number,
                                textAlign = TextAlign.Center,
                                fontSize = 13.sp,
                                maxLines = 1,
                                fontWeight = FontWeight.Bold,
                                color = if (sel) Color.White else s.onSurface
                            )
                        }
                    }
                }
                item { Spacer(Modifier.height(1.dp)) }
            }
        }
    }
}
// END3

val LocalCcTile = androidx.compose.runtime.compositionLocalOf { 64.dp }

val ccPhotoVer = androidx.compose.runtime.mutableStateOf(0)

fun saveCcPhoto(ctx: Context, id: Long, uri: android.net.Uri) {
    val src = ctx.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it) } ?: return
    val sc = minOf(1f, 600f / maxOf(src.width, src.height))
    val bmp = if (sc < 1f) Bitmap.createScaledBitmap(src, (src.width * sc).toInt(), (src.height * sc).toInt(), true) else src
    java.io.File(ctx.filesDir, "ccphoto_" + id + ".jpg").outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
    ccPhotoVer.value = ccPhotoVer.value + 1
}


private val ccPhotoCache = android.util.LruCache<Pair<Long, Int>, Bitmap>(40)
private val ccInfoCache = android.util.LruCache<Long, CcInfo>(200)

@androidx.compose.runtime.Composable
fun ccTheme(dark: Color, light: Color): Color =
    if (androidx.compose.material3.MaterialTheme.colorScheme.background.luminance() < 0.5f) dark else light


private fun ccKey(n: String): Char {
    val c = n.trim().firstOrNull()?.uppercaseChar() ?: '#'
    return if (c.isLetter()) c else '#'
}

@Composable
private fun CcLetterBox(shown: List<Contact>, i: Int) {
    val k = ccKey(shown[i].name)
    val first = i == 0 || ccKey(shown[i - 1].name) != k
    Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
        if (first) {
            Text(
                k.toString(),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}


@Composable
private fun PremiumContactTile(contact: Contact, onOpen: () -> Unit, onCall: () -> Unit) {
    val ctx = LocalContext.current
    val photo by produceState<Bitmap?>(null, contact.id, ccPhotoVer.value) {
        value = withContext(Dispatchers.IO) {
            loadCcPhoto(ctx, contact.id) ?: loadWaPhoto(ctx, contact.id)
        }
    }
    val scheme = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onOpen() },
        shape = PragyaThemeTokens.cardShape,
        colors = CardDefaults.cardColors(containerColor = scheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                Modifier.size(94.dp).clip(CircleShape)
                    .background(scheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (photo != null) {
                    Image(photo!!.asImageBitmap(), contact.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    Avatar(contact.name, 88.dp)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                contact.name,
                color = scheme.onSurface,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                minLines = 2,
                textAlign = TextAlign.Center,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            Text(
                contact.number,
                color = scheme.onSurfaceVariant,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onOpen,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                ) { Text("Details", fontSize = 11.sp, maxLines = 1) }
                Button(
                    onClick = onCall,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Filled.Call, null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Call", fontSize = 11.sp)
                }
            }
        }
    }
}
