package com.pragya.calls

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun last10(s: String) = s.filter { it.isDigit() }.takeLast(10)

private fun fullDigits(s: String): String {
    val d = s.filter { it.isDigit() }
    return when {
        d.length == 10 -> "91" + d
        d.length == 11 && d.startsWith("0") -> "91" + d.drop(1)
        else -> d
    }
}

private fun openUrl(ctx: Context, url: String) {
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
    }
}

private fun moreInfo(ctx: Context, id: Long): List<Pair<String, String>> {
    val out = ArrayList<Pair<String, String>>()
    if (id == 0L) return out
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
                when (mt) {
                    ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE -> out.add("Address" to v)
                    ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE -> out.add("Company" to v)
                    ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE -> out.add("Note" to v)
                    ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE -> out.add("Date" to v)
                }
            }
        }
    } catch (e: Exception) {
    }
    return out
}

@Composable
private fun Badge(text: String, color: Color) {
    Box(
        Modifier.size(34.dp).clip(CircleShape).background(color),
        contentAlignment = Alignment.Center
    ) { Text(text, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun Card(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp)
            .clip(RoundedCornerShape(PragyaThemeTokens.cardRadius))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(20.dp),
        content = content
    )
}

@Composable
fun ContactDetailScreen(c: Contact, all: List<Contact>, onBack: () -> Unit, onCall: (String) -> Unit, onReload: () -> Unit = {}) {
    val s = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("pragya_social", Context.MODE_PRIVATE) }
    val igKey = "ig_" + last10(c.number)
    var shownName by remember(c.id) { mutableStateOf(c.name) }
    var emails by remember(c.id) { mutableStateOf(emptyList<String>()) }
    var info by remember(c.id) { mutableStateOf(emptyList<Pair<String, String>>()) }
    var log by remember(c.id) { mutableStateOf(emptyList<LogEntry>()) }
    var photo by remember(c.id) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    var ig by remember(c.id) { mutableStateOf(prefs.getString(igKey, "") ?: "") }
    var showIg by remember { mutableStateOf(false) }
    var tmp by remember { mutableStateOf("") }
    val numbers = remember(c, all) {
        val same = if (c.id != 0L) all.filter { it.id == c.id } else listOf(c)
        same.map { it.number }.distinctBy { n -> n.filter { ch -> ch.isDigit() } }
    }
    LaunchedEffect(c.id) {
        emails = withContext(Dispatchers.IO) { Util.loadEmails(ctx, c.id) }
        info = withContext(Dispatchers.IO) { moreInfo(ctx, c.id) }
        photo = withContext(Dispatchers.IO) { loadPhoto(ctx, c.number) }
        log = withContext(Dispatchers.IO) {
            val keys = numbers.map { last10(it) }
            Util.loadLog(ctx).filter { keys.contains(last10(it.number)) }.take(20)
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        // green top bar with ad
        Column(
            Modifier.fillMaxWidth().background(s.primaryContainer).padding(8.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    L("\u2190"),
                    color = s.onPrimaryContainer,
                    fontSize = 24.sp,
                    modifier = Modifier.clickable { onBack() }.padding(8.dp)
                )
                Text(
                    L("IN YOUR CONTACTS"),
                    color = s.onPrimaryContainer,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(40.dp))
            }
            NameRing(c.name) { NativeAdCard(Modifier.fillMaxWidth()) }
        }
        Column(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            ContactPhoto(photo, c.name, 96.dp)
            Spacer(Modifier.height(10.dp))
            Text(shownName, fontSize = 26.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp, color = s.onBackground)
        }
        Spacer(Modifier.height(12.dp))

        ContactActionsRow(c, numbers, onBack) { n -> shownName = n; onReload() }
        // numbers
        Card {
            numbers.forEach { n ->
                Row(
                    Modifier.fillMaxWidth().clickable { onCall(n) }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(L("Phone"), fontSize = 12.sp, color = s.onSurfaceVariant)
                        Text(n, fontSize = 18.sp, color = s.onBackground)
                    }
                    Text(L("\uD83D\uDCDE"), fontSize = 22.sp)
                }
            }
        }

        // More info
        Card {
            Text(L("More info"), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp, color = s.onBackground)
            Spacer(Modifier.height(6.dp))
            if (info.isEmpty()) {
                Text(L("No extra info saved in this contact."), fontSize = 14.sp, color = s.onSurfaceVariant)
            } else {
                info.forEach { (k, v) ->
                    Text(k, fontSize = 12.sp, color = s.onSurfaceVariant)
                    Text(v, fontSize = 16.sp, color = s.onBackground)
                    Spacer(Modifier.height(8.dp))
                }
            }
        }

        // Email
        Card {
            Text(L("Email"), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp, color = s.onBackground)
            Spacer(Modifier.height(6.dp))
            if (emails.isEmpty()) {
                Text(L("No email saved."), fontSize = 14.sp, color = s.onSurfaceVariant)
            } else {
                emails.forEach { e ->
                    Text(
                        L("\u2709  ") + e,
                        fontSize = 16.sp,
                        color = s.onBackground,
                        modifier = Modifier.fillMaxWidth().clickable { openUrl(ctx, "mailto:" + e) }.padding(vertical = 6.dp)
                    )
                }
            }
        }

        // WhatsApp | Instagram | Telegram
        val full = fullDigits(numbers.firstOrNull() ?: c.number)
        Card {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(
                    Modifier.weight(1f).clickable { openUrl(ctx, "https://wa.me/" + full) },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    WaLogo()
                    Text(L("WhatsApp"), fontSize = 12.sp, color = s.onBackground)
                }
                Box(Modifier.width(1.dp).height(44.dp).background(s.onSurfaceVariant))
                Column(
                    Modifier.weight(1f).clickable {
                        if (ig.isBlank()) { tmp = ""; showIg = true }
                        else openUrl(ctx, "https://instagram.com/" + ig)
                    },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    IgLogo()
                    Text(L("Instagram"), fontSize = 12.sp, color = s.onBackground)
                    Text(
                        if (ig.isBlank()) "Add ID" else "@" + ig + " \u270E",
                        fontSize = 11.sp,
                        color = s.primary,
                        modifier = Modifier.clickable { tmp = ig; showIg = true }
                    )
                }
                Box(Modifier.width(1.dp).height(44.dp).background(s.onSurfaceVariant))
                Column(
                    Modifier.weight(1f).clickable { openUrl(ctx, "https://t.me/+" + full) },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    TgLogo()
                    Text(L("Telegram"), fontSize = 12.sp, color = s.onBackground)
                }
            }
        }

        // Call history
        Card {
            Text(L("Call History"), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp, color = s.onBackground)
            Spacer(Modifier.height(6.dp))
            if (log.isEmpty()) {
                Text(L("No calls yet."), fontSize = 14.sp, color = s.onSurfaceVariant)
            } else {
                log.forEach { e ->
                    val type = when (e.type) { 1 -> "Incoming"; 2 -> "Outgoing"; 3 -> "Missed"; else -> "Other" }
                    val time = java.text.SimpleDateFormat("dd MMM, hh:mm a", java.util.Locale.getDefault())
                        .format(java.util.Date(e.date))
                    Column(Modifier.padding(vertical = 5.dp)) {
                        Text(time, fontSize = 16.sp, color = s.onBackground)
                        Text(type + " \u00B7 " + e.duration + "s", fontSize = 12.sp, color = s.onSurfaceVariant)
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showIg) {
        AlertDialog(
            onDismissRequest = { showIg = false },
            title = { Text(L("Instagram username")) },
            text = {
                OutlinedTextField(value = tmp, onValueChange = { tmp = it }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    val u = tmp.trim().removePrefix("@")
                    prefs.edit().putString(igKey, u).apply()
                    ig = u
                    showIg = false
                }) { Text(L("Save")) }
            },
            dismissButton = { TextButton(onClick = { showIg = false }) { Text(L("Cancel")) } }
        )
    }
}


@Composable
private fun WaLogo() {
    Canvas(Modifier.size(40.dp)) {
        val w = size.width
        drawCircle(Color(0xFF25D366))
        drawCircle(Color.White, radius = w * 0.30f, center = Offset(w * 0.5f, w * 0.48f), style = Stroke(w * 0.07f))
        val tail = Path().apply {
            moveTo(w * 0.22f, w * 0.80f)
            lineTo(w * 0.30f, w * 0.62f)
            lineTo(w * 0.42f, w * 0.74f)
            close()
        }
        drawPath(tail, Color.White)
        val ph = Path().apply {
            moveTo(w * 0.40f, w * 0.38f)
            quadraticBezierTo(w * 0.42f, w * 0.58f, w * 0.62f, w * 0.60f)
        }
        drawPath(ph, Color.White, style = Stroke(w * 0.09f, cap = StrokeCap.Round))
    }
}

@Composable
private fun IgLogo() {
    Canvas(Modifier.size(40.dp)) {
        val w = size.width
        drawRoundRect(
            brush = Brush.linearGradient(
                listOf(Color(0xFFFEDA75), Color(0xFFFA7E1E), Color(0xFFD62976), Color(0xFF962FBF), Color(0xFF4F5BD5)),
                start = Offset(0f, w), end = Offset(w, 0f)
            ),
            cornerRadius = CornerRadius(w * 0.28f, w * 0.28f)
        )
        drawRoundRect(
            Color.White,
            topLeft = Offset(w * 0.22f, w * 0.22f),
            size = Size(w * 0.56f, w * 0.56f),
            cornerRadius = CornerRadius(w * 0.16f, w * 0.16f),
            style = Stroke(w * 0.06f)
        )
        drawCircle(Color.White, radius = w * 0.14f, center = Offset(w * 0.5f, w * 0.5f), style = Stroke(w * 0.06f))
        drawCircle(Color.White, radius = w * 0.035f, center = Offset(w * 0.68f, w * 0.32f))
    }
}

@Composable
private fun TgLogo() {
    Canvas(Modifier.size(40.dp)) {
        val w = size.width
        drawCircle(Color(0xFF229ED9))
        val plane = Path().apply {
            moveTo(w * 0.23f, w * 0.49f)
            lineTo(w * 0.77f, w * 0.28f)
            lineTo(w * 0.64f, w * 0.74f)
            lineTo(w * 0.48f, w * 0.60f)
            lineTo(w * 0.40f, w * 0.70f)
            lineTo(w * 0.40f, w * 0.57f)
            close()
        }
        drawPath(plane, Color.White)
    }
}
