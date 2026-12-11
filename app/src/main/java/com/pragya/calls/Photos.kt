package com.pragya.calls

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.ContactsContract
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun loadPhotoX(ctx: Context, number: String): ImageBitmap? =
    loadPhotoX0(ctx, number) ?: try { loadWaPhotoNum(ctx, number)?.asImageBitmap() } catch (_: Exception) { null } ?: try { loadPragyaPhoto(ctx, number)?.asImageBitmap() } catch (_: Exception) { null }

private fun loadPhotoX0(ctx: Context, number: String): ImageBitmap? {
    if (number.isBlank()) return null
    return try {
        val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
        var id = 0L
        var lookup: String? = null
        val uris = ArrayList<String>()
        ctx.contentResolver.query(uri, arrayOf("_id", "lookup", "photo_uri", "photo_thumb_uri"), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                id = c.getLong(0)
                lookup = c.getString(1)
                c.getString(2)?.let { uris.add(it) }
                c.getString(3)?.let { uris.add(it) }
            }
        }
        if (id == 0L) return null
        for (u in uris) {
            try {
                val b = ctx.contentResolver.openInputStream(Uri.parse(u))?.use { BitmapFactory.decodeStream(it) }
                if (b != null) return b.asImageBitmap()
            } catch (e: Exception) { }
        }
        val cu = ContactsContract.Contacts.getLookupUri(id, lookup)
        ContactsContract.Contacts.openContactPhotoInputStream(ctx.contentResolver, cu, true)?.use {
            BitmapFactory.decodeStream(it)?.asImageBitmap()
        }
    } catch (e: Exception) {
        null
    }
}

private val photoCache = HashMap<String, ImageBitmap?>()

@Composable
fun PhotoAvatar(name: String, number: String, size: Dp, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val key = number.filter { it.isDigit() }.takeLast(10)
    var photo by remember(key) { mutableStateOf(photoCache[key]) }
    LaunchedEffect(key) {
        if (key.isNotEmpty() && !photoCache.containsKey(key)) {
            val p = withContext(Dispatchers.IO) { loadPhotoX(ctx, number) }
            if (p != null) photoCache[key] = p
            photo = p
        }
    }
    val p = photo
    if (p != null) ContactPhoto(p, name, size, modifier) else Avatar(name, size, modifier)
}
