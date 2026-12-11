package com.pragya.calls

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.ContactsContract
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

fun loadPhoto(ctx: Context, number: String): ImageBitmap? =
    loadPhoto0(ctx, number) ?: try { loadWaPhotoNum(ctx, number)?.asImageBitmap() } catch (_: Exception) { null } ?: try { loadPragyaPhoto(ctx, number)?.asImageBitmap() } catch (_: Exception) { null }

private fun loadPhoto0(ctx: Context, number: String): ImageBitmap? {
    if (number.isBlank()) return null
    return try {
        val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
        val photoUri = ctx.contentResolver.query(uri, arrayOf("photo_uri"), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        } ?: return null
        ctx.contentResolver.openInputStream(Uri.parse(photoUri))?.use {
            BitmapFactory.decodeStream(it)?.asImageBitmap()
        }
    } catch (e: Exception) {
        null
    }
}

@Composable
fun ContactPhoto(photo: ImageBitmap?, name: String, size: Dp, modifier: Modifier = Modifier) {
    val ring = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
    Box(
        modifier
            .size(size + 6.dp)
            .clip(CircleShape)
            .background(ring)
            .padding(3.dp)
    ) {
        if (photo != null) {
            Image(
                bitmap = photo,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape)
            )
        } else {
            SceneryAvatar(name, Modifier.fillMaxSize().clip(CircleShape))
        }
    }
}

private fun chatDigits(n: String): String {
    var d = n.filter { it.isDigit() }
    if (d.length == 11 && d.startsWith("0")) d = d.drop(1)
    if (d.length == 10) d = "91$d"
    return d
}

private fun openLink(ctx: Context, url: String, label: String) {
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        Toast.makeText(ctx, "$label not available", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun ChatChip(label: String, onClick: () -> Unit) {
    val s = MaterialTheme.colorScheme
    Box(
        Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(s.surfaceVariant)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(label, fontSize = 13.sp, color = s.onSurfaceVariant)
    }
}

@Composable
fun ChatRow(number: String) {
    val ctx = LocalContext.current
    val d = chatDigits(number)
    if (d.length < 8) return
    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        LogoChip(R.drawable.ic_whatsapp, "WhatsApp") { openLink(ctx, "https://wa.me/$d", "WhatsApp") }
        LogoChip(R.drawable.ic_telegram, "Telegram") { openLink(ctx, "https://t.me/+$d", "Telegram") }
    }
}
