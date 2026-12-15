package com.pragya.calls

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.ContactsContract
import android.telephony.TelephonyManager
import android.util.LruCache
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import com.google.i18n.phonenumbers.PhoneNumberUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

object PhotoKey {
    private val util = PhoneNumberUtil.getInstance()

    fun region(ctx: Context): String {
        val tm = ctx.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val r = (tm?.networkCountryIso?.takeIf { it.length == 2 }
            ?: tm?.simCountryIso?.takeIf { it.length == 2 }
            ?: Locale.getDefault().country).uppercase()
        return if (r.length == 2) r else "IN"
    }

    fun isHome(number: String, region: String): Boolean = try {
        util.parse(number.trim(), region).countryCode == util.getCountryCodeForRegion(region)
    } catch (_: Exception) { false }

    /** E.164 form, or null when the input is not a real phone number. */
    fun key(number: String, region: String): String? {
        val raw = number.trim()
        if (raw.isEmpty() || raw.any { it.isLetter() }) return null
        return try {
            val p = util.parse(raw, region)
            if (util.isPossibleNumber(p)) util.format(p, PhoneNumberUtil.PhoneNumberFormat.E164) else null
        } catch (_: Exception) { null }
    }
}

object PhotoCache {
    private class E(val bmp: Bitmap?, val ts: Long)
    private val lru = LruCache<String, E>(30)
    private const val HIT_TTL = 5 * 60_000L
    private const val MISS_TTL = 30_000L

    /** (wasCached, bitmap). bitmap == null with wasCached == true means "known no photo". */
    fun get(key: String): Pair<Boolean, Bitmap?> {
        val e = lru.get(key) ?: return false to null
        val ttl = if (e.bmp != null) HIT_TTL else MISS_TTL
        return if (System.currentTimeMillis() - e.ts < ttl) true to e.bmp else false to null
    }

    fun put(key: String, bmp: Bitmap?) { lru.put(key, E(bmp, System.currentTimeMillis())) }
}

fun loadPhotoX(ctx: Context, number: String): ImageBitmap? {
    val app = ctx.applicationContext
    val key = PhotoKey.key(number, PhotoKey.region(app)) ?: return null
    val (hit, cached) = PhotoCache.get(key)
    if (hit) return cached?.asImageBitmap()
    val bmp: Bitmap? = contactBitmap(app, number, key)
        ?: try { if (PhotoKey.isHome(number, PhotoKey.region(app))) loadWaPhotoNum(app, number) else null } catch (_: Exception) { null }
        ?: try { if (PhotoKey.isHome(number, PhotoKey.region(app))) loadPragyaPhoto(app, number) else null } catch (_: Exception) { null }
    PhotoCache.put(key, bmp)
    return bmp?.asImageBitmap()
}

/** Only accepts a contact whose own saved number normalizes to exactly the same E.164. */
private fun contactBitmap(ctx: Context, number: String, key: String): Bitmap? {
    val region = PhotoKey.region(ctx)
    return try {
        val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
        val proj = arrayOf(
            ContactsContract.PhoneLookup._ID,
            ContactsContract.PhoneLookup.LOOKUP_KEY,
            ContactsContract.PhoneLookup.PHOTO_URI,
            ContactsContract.PhoneLookup.PHOTO_THUMBNAIL_URI,
            ContactsContract.PhoneLookup.NUMBER
        )
        ctx.contentResolver.query(uri, proj, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                if (PhotoKey.key(c.getString(4) ?: "", region) != key) continue
                val b = openPhoto(ctx, c.getLong(0), c.getString(1), c.getString(2), c.getString(3))
                if (b != null) return b
            }
            null
        }
    } catch (e: Exception) { null }
}

private fun openPhoto(ctx: Context, id: Long, lookup: String?, photo: String?, thumb: String?): Bitmap? {
    val cr = ctx.contentResolver
    for (u in listOfNotNull(photo, thumb)) {
        try {
            val b = cr.openInputStream(Uri.parse(u))?.use { it.readBytes() }?.let { decode(it) }
            if (b != null) return b
        } catch (_: Exception) { }
    }
    return try {
        val cu = ContactsContract.Contacts.getLookupUri(id, lookup)
        ContactsContract.Contacts.openContactPhotoInputStream(cr, cu, true)?.use { it.readBytes() }?.let { decode(it) }
    } catch (_: Exception) { null }
}

private fun decode(bytes: ByteArray): Bitmap? {
    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
    var s = 1
    while (o.outWidth / (s * 2) >= 384 && o.outHeight / (s * 2) >= 384) s *= 2
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = s })
}

@Composable
fun PhotoAvatar(name: String, number: String, size: Dp, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val key = remember(number) { PhotoKey.key(number, PhotoKey.region(ctx)) ?: "" }
    var photo by remember(key) {
        mutableStateOf(if (key.isEmpty()) null else PhotoCache.get(key).second?.asImageBitmap())
    }
    LaunchedEffect(key) {
        photo = if (key.isEmpty()) null else withContext(Dispatchers.IO) { loadPhotoX(ctx, number) }
    }
    val p = photo
    if (p != null) ContactPhoto(p, name, size, modifier) else Avatar(name, size, modifier)
}
