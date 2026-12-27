package com.pragya.calls

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.provider.ContactsContract
import android.widget.Toast
import android.content.ContentProviderOperation
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

fun saveNumber(ctx: Context, number: String) {
    val i = Intent(Intent.ACTION_INSERT, ContactsContract.Contacts.CONTENT_URI)
        .putExtra(ContactsContract.Intents.Insert.PHONE, number)
    try { ctx.startActivity(i) } catch (e: Exception) {
        Toast.makeText(ctx, "Contacts app not found", Toast.LENGTH_SHORT).show()
    }
}

private fun contactUri(id: Long) =
    ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, id)

private fun isStarred(ctx: Context, id: Long): Boolean = try {
    ctx.contentResolver.query(
        contactUri(id), arrayOf(ContactsContract.Contacts.STARRED), null, null, null
    )?.use { it.moveToFirst() && it.getInt(0) == 1 } ?: false
} catch (e: Exception) { false }

private fun vcard(name: String, numbers: List<String>): String {
    val sb = StringBuilder("BEGIN:VCARD\nVERSION:3.0\nFN:").append(name).append("\n")
    numbers.forEach { sb.append("TEL:").append(it.filter { c -> c.isDigit() || c == '+' }).append("\n") }
    return sb.append("END:VCARD").toString()
}

private fun qrBitmap(text: String): Bitmap {
    val m = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 600, 600)
    val bmp = Bitmap.createBitmap(600, 600, Bitmap.Config.RGB_565)
    for (x in 0 until 600) for (y in 0 until 600)
        bmp.setPixel(x, y, if (m.get(x, y)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt())
    return bmp
}

fun updateContact(ctx: Context, id: Long, name: String, number: String): Boolean = try {
    val ops = ArrayList<ContentProviderOperation>()
    ops.add(ContentProviderOperation.newUpdate(ContactsContract.Data.CONTENT_URI)
        .withSelection(ContactsContract.Data.CONTACT_ID + "=? AND " + ContactsContract.Data.MIMETYPE + "=?",
            arrayOf(id.toString(), ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE))
        .withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, name).build())
    ops.add(ContentProviderOperation.newUpdate(ContactsContract.Data.CONTENT_URI)
        .withSelection(ContactsContract.Data.CONTACT_ID + "=? AND " + ContactsContract.Data.MIMETYPE + "=?",
            arrayOf(id.toString(), ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE))
        .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, number).build())
    ctx.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
    true
} catch (e: Exception) { false }

@Composable
fun ContactActionsRow(c: Contact, numbers: List<String>, onBack: () -> Unit, part: Int = 0, onSaved: (String) -> Unit = {}) {
    val ctx = LocalContext.current
    val s = MaterialTheme.colorScheme
    var starred by remember(c.id) { mutableStateOf(isStarred(ctx, c.id)) }
    var showQr by remember { mutableStateOf(false) }
    var showDel by remember { mutableStateOf(false) }
    var showEdit by remember { mutableStateOf(false) }
    var eName by remember { mutableStateOf(c.name) }
    var savedName by remember(c.id) { mutableStateOf(c.name) }
    var eNum by remember { mutableStateOf(numbers.firstOrNull() ?: "") }
val ctxS = androidx.compose.ui.platform.LocalContext.current
var eIg by remember { mutableStateOf(ctxS.getSharedPreferences("pragya_social", 0).getString("ig_" + c.id, "") ?: "") }
var eFb by remember { mutableStateOf(ctxS.getSharedPreferences("pragya_social", 0).getString("fb_" + c.id, "") ?: "") }
    var eEm by remember { mutableStateOf("") }
    val photoPick = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri: android.net.Uri? ->
        if (uri != null) {
            try { saveCcPhoto(ctx, c.id, uri); Toast.makeText(ctx, "Photo saved", Toast.LENGTH_SHORT).show(); onSaved(savedName) }
            catch (e: Exception) { Toast.makeText(ctx, "Could not save photo", Toast.LENGTH_SHORT).show() }
        }
    }
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) pending?.invoke()
        else Toast.makeText(ctx, "Contacts write permission needed", Toast.LENGTH_SHORT).show()
        pending = null
    }
    fun withWrite(action: () -> Unit) {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.WRITE_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED) action()
        else { pending = action; permLauncher.launch(Manifest.permission.WRITE_CONTACTS) }
    }

    @Composable
    fun Item(icon: String, label: String, tint: Color? = null, onClick: () -> Unit) {
        Column(
            Modifier.width(72.dp).clip(RoundedCornerShape(16.dp)).clickable { onClick() }.padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                Modifier.size(56.dp).clip(RoundedCornerShape(18.dp))
                    .background((tint ?: s.primary).copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) { Text(icon, fontSize = 22.sp, color = tint ?: s.onBackground) }
            Spacer(Modifier.height(4.dp))
            Text(label, fontSize = 11.sp, color = tint ?: s.onBackground)
        }
    }

    @Composable
    fun ItemOld(icon: String, label: String, onClick: () -> Unit) {
        Column(
            Modifier.clickable { onClick() }.padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(icon, fontSize = 22.sp)
            Text(label, fontSize = 11.sp, color = s.onBackground)
        }
    }

    @Composable
    fun CItem(icon: String, tint: Color?, onClick: () -> Unit) {
        val small = part == 3
        val bg = if (tint != null) Color(0xFF3A1414) else Color(0xFF333338)
        val mod = if (small) Modifier.size(30.dp) else Modifier.width(LocalCcTile.current).height(40.dp)
        Box(mod.clip(RoundedCornerShape(if (small) 9.dp else 10.dp)).background(bg).clickable { onClick() }, contentAlignment = Alignment.Center) {
            val isz = if (small) 16.dp else 20.dp
            when (icon) {
                "\uD83D\uDDD1" -> Icon(Icons.Default.Delete, null, tint = Color(0xFFFF8A80), modifier = Modifier.size(isz))
                "📤" -> Icon(Icons.Default.Share, null, tint = Color.White, modifier = Modifier.size(isz))
                "✏" -> Icon(Icons.Default.Edit, null, tint = Color.White, modifier = Modifier.size(isz))
                "⭐" -> Icon(Icons.Default.Star, null, tint = Color(0xFFFFC107), modifier = Modifier.size(isz))
                "☆" -> Icon(Icons.Default.Star, null, tint = Color(0xFF9E9E9E), modifier = Modifier.size(isz))
                "\u22EE" -> Icon(Icons.Default.MoreVert, null, tint = Color.White, modifier = Modifier.size(isz))
                else -> Text(if (icon == "▦") "QR" else icon, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
    @Composable
    fun Item2(icon: String, label: String, tint: Color? = null, onClick: () -> Unit) {
        if (part == 0) Item(icon, label, tint, onClick) else CItem(icon, if (tint != null) Color(0xFFFFCDD2) else null, onClick)
    }
    Row(if (part == 0) Modifier.fillMaxWidth().padding(vertical = 8.dp) else Modifier, horizontalArrangement = if (part == 0) Arrangement.SpaceEvenly else Arrangement.spacedBy(if (part == 3) 5.dp else 6.dp), verticalAlignment = Alignment.CenterVertically) {
        val doShare: () -> Unit = {
            val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, c.name + "\n" + numbers.joinToString("\n"))
            ctx.startActivity(Intent.createChooser(send, "Share contact"))
        }
        if (part == 0 || part == 1 || part == 3) Item2("✏", "Edit") { eName = savedName; eNum = numbers.firstOrNull() ?: ""; eIg = ctxS.getSharedPreferences("pragya_social", 0).getString("ig_" + c.id, "") ?: ""; eFb = ctxS.getSharedPreferences("pragya_social", 0).getString("fb_" + c.id, "") ?: ""; eEm = ctxS.getSharedPreferences("pragya_social", 0).getString("em_" + c.id, "") ?: ""; showEdit = true }
        if (part == 0 || part == 1 || part == 3) Item2(if (starred) "⭐" else "☆", "Favorite") {
            withWrite {
                val v = ContentValues().put(ContactsContract.Contacts.STARRED, if (starred) 0 else 1).let {
                    ContentValues().apply { put(ContactsContract.Contacts.STARRED, if (starred) 0 else 1) }
                }
                try {
                    ctx.contentResolver.update(contactUri(c.id), v, null, null)
                    starred = !starred
                } catch (e: Exception) { Toast.makeText(ctx, "Failed", Toast.LENGTH_SHORT).show() }
            }
        }
        if (part == 0 || part == 2 || part == 4) Item2("\uD83D\uDDD1", "Delete", Color(0xFFE53935)) { showDel = true }
        var moreOpen by remember { mutableStateOf(false) }
        if (part == 4) { Item2("📤", "Share") { doShare() } } else if (part == 3) Box {
            Item2("\u22EE", "More") { moreOpen = true }
            DropdownMenu(expanded = moreOpen, onDismissRequest = { moreOpen = false }) {
                DropdownMenuItem(text = { Text(L("QR code")) }, onClick = { moreOpen = false; showQr = true })
                ContactMoreItems(savedName, numbers) { moreOpen = false }
            }
        } else if (part == 0 || part == 2) Box {
            Item2("\u22EE", "More") { moreOpen = true }
            DropdownMenu(expanded = moreOpen, onDismissRequest = { moreOpen = false }) {
                DropdownMenuItem(text = { Text(L("Share")) }, onClick = { moreOpen = false; doShare() })
                DropdownMenuItem(text = { Text(L("QR code")) }, onClick = { moreOpen = false; showQr = true })
                ContactMoreItems(savedName, numbers) { moreOpen = false }
            }
        }
        
    }

    if (showEdit) {
        AlertDialog(
            onDismissRequest = { showEdit = false },
            title = { Text(L("Edit contact")) },
            text = {
                Column {
                    OutlinedTextField(value = eName, onValueChange = { eName = it }, label = { Text(L("Name")) }, singleLine = true)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = eNum, onValueChange = { eNum = it }, label = { Text(L("Number")) }, singleLine = true)
Spacer(Modifier.height(8.dp))
OutlinedTextField(value = eIg, onValueChange = { eIg = it }, label = { Text(L("Instagram ID")) }, singleLine = true)
Spacer(Modifier.height(8.dp))
OutlinedTextField(value = eFb, onValueChange = { eFb = it }, label = { Text(L("Facebook ID")) }, singleLine = true)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = eEm, onValueChange = { eEm = it }, label = { Text(L("Email")) }, singleLine = true)
                    Spacer(Modifier.height(8.dp))
                    androidx.compose.material3.OutlinedButton(onClick = { photoPick.launch("image/*") }, modifier = Modifier.fillMaxWidth()) { Text(L("Change photo")) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showEdit = false
ctxS.getSharedPreferences("pragya_social", 0).edit().putString("ig_" + c.id, eIg.trim()).putString("fb_" + c.id, eFb.trim()).putString("em_" + c.id, eEm.trim()).apply()
                    withWrite {
                        if (updateContact(ctx, c.id, eName.trim(), eNum.trim()))
                            run { savedName = eName.trim(); Toast.makeText(ctx, "Saved", Toast.LENGTH_SHORT).show(); onSaved(eName.trim()) }
                        else Toast.makeText(ctx, "Could not save", Toast.LENGTH_SHORT).show()
                    }
                }) { Text(L("Save")) }
            },
            dismissButton = { TextButton(onClick = { showEdit = false }) { Text(L("Cancel")) } }
        )
    }
    if (showQr) {
        AlertDialog(
            onDismissRequest = { showQr = false },
            confirmButton = { TextButton(onClick = { showQr = false }) { Text(L("Close")) } },
            title = { Text(c.name) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val bmp = remember(c.id) { qrBitmap(vcard(c.name, numbers)) }
                    Image(bmp.asImageBitmap(), "QR", Modifier.size(240.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(L("Scan with camera to save this contact"), fontSize = 12.sp, textAlign = TextAlign.Center)
                }
            }
        )
    }
    if (showDel) {
        AlertDialog(
            onDismissRequest = { showDel = false },
            title = { Text(L("Delete contact?")) },
            text = { Text(c.name + " will be removed from your phone.") },
            confirmButton = {
                TextButton(onClick = {
                    showDel = false
                    withWrite {
                        try {
                            val rows = ctx.contentResolver.delete(contactUri(c.id), null, null)
                            android.util.Log.d("PragyaDelete", "rows=" + rows + " id=" + c.id)
                            if (rows > 0) {
                                Toast.makeText(ctx, "Deleted", Toast.LENGTH_SHORT).show()
                                onBack()
                            } else {
                                Toast.makeText(ctx, "Not deleted (rows=0)", Toast.LENGTH_LONG).show()
                            }
                        } catch (e: Exception) { Toast.makeText(ctx, "Failed: " + e.message, Toast.LENGTH_LONG).show() }
                    }
                }) { Text(L("Delete")) }
            },
            dismissButton = { TextButton(onClick = { showDel = false }) { Text(L("Cancel")) } }
        )
    }
}
