package com.pragya.calls

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.ContactsContract
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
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

private fun ccLink(v: String): String = if (v.startsWith("http")) v else "https://" + v

private fun loadCcPhoto(ctx: Context, id: Long): Bitmap? {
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

@Composable
private fun CcIcon(label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(34.dp).clip(CircleShape).background(Color(0x40FFFFFF)).clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
    }
}

@Composable
private fun CcCard(c: Contact, onOpen: () -> Unit, onCall: () -> Unit) {
    val ctx = LocalContext.current
    val photo by produceState<Bitmap?>(null, c.id) {
        value = withContext(Dispatchers.IO) { loadCcPhoto(ctx, c.id) }
    }
    val info by produceState(CcInfo(), c.id) {
        value = withContext(Dispatchers.IO) { loadCcInfo(ctx, c.id) }
    }
    Column(
        Modifier.fillMaxWidth().height(250.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF7B4FD6))
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier.size(92.dp).clip(CircleShape).background(Color(0xFFD94F6B)).clickable { onOpen() },
            contentAlignment = Alignment.Center
        ) {
            val p = photo
            if (p != null) {
                Image(p.asImageBitmap(), c.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Avatar(c.name, 92.dp)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            c.name, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White,
            maxLines = 1, textAlign = TextAlign.Center
        )
        Text(
            c.number, fontSize = 15.sp, color = Color.White,
            modifier = Modifier.clickable { onCall() }.padding(vertical = 4.dp)
        )
        Text("Connect Via", fontSize = 12.sp, color = Color(0xCCFFFFFF))
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CcIcon("💬") { ccSend(ctx, "sms:" + c.number) }
            val em = info.email
            if (em != null) CcIcon("✉") { ccSend(ctx, "mailto:" + em) }
            CcIcon("W") { ccOpen(ctx, "https://wa.me/" + ccDigits(c.number)) }
            CcIcon("IG") {
                ccOpen(ctx, info.insta ?: ("https://www.google.com/search?q=instagram+" + Uri.encode(c.name)))
            }
            CcIcon("f") {
                ccOpen(ctx, info.fb ?: ("https://www.facebook.com/search/top?q=" + Uri.encode(c.name)))
            }
        }
    }
}

@Composable
private fun CcInfoBox(title: String, value: String, onClick: (() -> Unit)? = null) {
    val s = MaterialTheme.colorSche
cd ~/PragyaCalls/app/src/main/java/com/pragya/calls
cat > ContactCards.kt << 'EOF'
package com.pragya.calls

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.ContactsContract
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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

private fun ccLink(v: String): String = if (v.startsWith("http")) v else "https://" + v

private fun loadCcPhoto(ctx: Context, id: Long): Bitmap? {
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

@Composable
private fun CcIcon(label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(34.dp).clip(CircleShape).background(Color(0x40FFFFFF)).clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
    }
}

@Composable
private fun CcCard(c: Contact, onOpen: () -> Unit, onCall: () -> Unit) {
    val ctx = LocalContext.current
    val photo by produceState<Bitmap?>(null, c.id) {
        value = withContext(Dispatchers.IO) { loadCcPhoto(ctx, c.id) }
    }
    val info by produceState(CcInfo(), c.id) {
        value = withContext(Dispatchers.IO) { loadCcInfo(ctx, c.id) }
    }
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF7B4FD6))
            .padding(vertical = 14.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(84.dp).clip(CircleShape).background(Color(0xFFD94F6B)).clickable { onOpen() },
            contentAlignment = Alignment.Center
        ) {
            val p = photo
            if (p != null) {
                Image(p.asImageBitmap(), c.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Avatar(c.name, 84.dp)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            c.name, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White,
            maxLines = 1, textAlign = TextAlign.Center
        )
        Text(
            c.number, fontSize = 15.sp, color = Color.White,
            modifier = Modifier.clickable { onCall() }.padding(vertical = 3.dp)
        )
        Text("Connect Via", fontSize = 12.sp, color = Color(0xCCFFFFFF))
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CcIcon("💬") { ccSend(ctx, "sms:" + c.number) }
            val em = info.email
            if (em != null) CcIcon("✉") { ccSend(ctx, "mailto:" + em) }
            CcIcon("W") { ccOpen(ctx, "https://wa.me/" + ccDigits(c.number)) }
            CcIcon("IG") {
                ccOpen(ctx, info.insta ?: ("https://www.google.com/search?q=instagram+" + Uri.encode(c.name)))
            }
            CcIcon("f") {
                ccOpen(ctx, info.fb ?: ("https://www.facebook.com/search/top?q=" + Uri.encode(c.name)))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ContactsListCards(
    contacts: List<Contact>,
    onOpen: (Contact) -> Unit,
    onCall: (String) -> Unit,
    onReload: () -> Unit = {}
) {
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
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    LaunchedEffect(q) { listState.scrollToItem(0) }
    val current by remember {
        derivedStateOf {
            listState.layoutInfo.visibleItemsInfo.minByOrNull { abs(it.offset) }?.index ?: 0
        }
    }
    Column(Modifier.fillMaxSize()) {
        Text(
            "Contacts", fontSize = 26.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp), textAlign = TextAlign.Center
        )
        OutlinedTextField(
            value = q,
            onValueChange = { q = it },
            placeholder = { Text("Search contacts") },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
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
            val c = shown[current.coerceIn(0, shown.lastIndex)]
            val numbers = remember(c.id, contacts) {
                val l = contacts.filter { it.id == c.id }.map { it.number }.distinct()
                if (l.isEmpty()) listOf(c.number) else l
            }
            Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                CcCard(c, { onOpen(c) }, { onCall(c.number) })
            }
            key(c.id) {
                ContactActionsRow(c, numbers, { onReload() }, { onReload() })
            }
            Spacer(Modifier.height(6.dp))
            LazyColumn(
                state = listState,
                flingBehavior = rememberSnapFlingBehavior(listState),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(shown) { i, item ->
                    val sel = i == current
                    Row(
                        Modifier.fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 3.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (sel) Color(0xFF7B4FD6) else Color.Transparent)
                            .clickable { scope.launch { listState.animateScrollToItem(i) } }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Avatar(item.name, 40.dp)
                        Text(
                            item.name,
                            modifier = Modifier.weight(1f).padding(end = 40.dp),
                            textAlign = TextAlign.Center,
                            fontSize = 16.sp,
                            maxLines = 1,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                            color = if (sel) Color.White else s.onSurface
                        )
                    }
                }
                item { Spacer(Modifier.height(300.dp)) }
            }
        }
    }
}
