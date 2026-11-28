package com.pragya.calls

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val SUMMARY_SECONDS = 30

private fun launch(ctx: Context, i: Intent) {
    try {
        ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        android.widget.Toast.makeText(ctx, "App not found", android.widget.Toast.LENGTH_SHORT).show()
    }
}

private fun openProfile(ctx: Context, number: String) {
    try {
        val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
        val proj = arrayOf(ContactsContract.PhoneLookup._ID, ContactsContract.PhoneLookup.LOOKUP_KEY)
        ctx.contentResolver.query(uri, proj, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val cu = ContactsContract.Contacts.getLookupUri(c.getLong(0), c.getString(1))
                launch(ctx, Intent(Intent.ACTION_VIEW, cu))
                return
            }
        }
        launch(
            ctx,
            Intent(Intent.ACTION_INSERT)
                .setType(ContactsContract.Contacts.CONTENT_TYPE)
                .putExtra(ContactsContract.Intents.Insert.PHONE, number)
        )
    } catch (e: Exception) {
        android.widget.Toast.makeText(ctx, "Profile not found", android.widget.Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun SumBtn(icon: String, label: String, bg: Color, fg: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(bg).clickable { onClick() }.padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(icon, fontSize = 26.sp)
        Spacer(Modifier.height(4.dp))
        Text(label, fontSize = 14.sp, fontWeight = FontWeight.Black, color = fg)
    }
}

@Composable
fun CallSummaryScreenOld(name: String, number: String, seconds: Long, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val s = MaterialTheme.colorScheme
    val progress = remember { Animatable(1f) }
    val endTime = remember { SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date()) }
    LaunchedEffect(Unit) {
        progress.animateTo(0f, tween(SUMMARY_SECONDS * 1000, easing = LinearEasing))
        onClose()
    }
    val durText = if (seconds <= 0L) "Not connected" else "%dm %02ds".format(seconds / 60, seconds % 60)
    val ringColor = s.primary
    val ringBg = s.outline.copy(alpha = 0.4f)

    Column(
        Modifier.fillMaxSize().background(s.background).verticalScroll(rememberScrollState()).padding(16.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Call ended", fontSize = 16.sp, fontWeight = FontWeight.Black, color = s.onSurfaceVariant)
            Box(Modifier.size(40.dp).clip(CircleShape).clickable { onClose() }, contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val w = 3.dp.toPx()
                    val tl = Offset(w / 2, w / 2)
                    val sz = Size(size.width - w, size.height - w)
                    drawArc(color = ringBg, startAngle = 0f, sweepAngle = 360f, useCenter = false, topLeft = tl, size = sz, style = Stroke(w))
                    drawArc(color = ringColor, startAngle = -90f, sweepAngle = 360f * progress.value, useCenter = false, topLeft = tl, size = sz, style = Stroke(w, cap = StrokeCap.Round))
                }
                Text("\u2715", fontSize = 18.sp, fontWeight = FontWeight.Black, color = s.onBackground)
            }
        }

        Spacer(Modifier.height(12.dp))

        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(s.surfaceVariant).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.size(72.dp).clip(CircleShape).background(s.primaryContainer), contentAlignment = Alignment.Center) {
                Text(
                    name.trim().firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "#",
                    fontSize = 28.sp, fontWeight = FontWeight.Black, color = s.onPrimaryContainer
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(name, fontSize = 24.sp, fontWeight = FontWeight.Black, color = s.onBackground, maxLines = 1, textAlign = TextAlign.Center)
            if (name != number) Text(number, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = s.onSurfaceVariant)
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(s.background).padding(10.dp)) {
                    Text("Duration", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = s.onSurfaceVariant)
                    Text(durText, fontSize = 16.sp, fontWeight = FontWeight.Black, color = s.onBackground)
                }
                Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(s.background).padding(10.dp)) {
                    Text("Time", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = s.onSurfaceVariant)
                    Text(endTime, fontSize = 16.sp, fontWeight = FontWeight.Black, color = s.onBackground)
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Box(
            Modifier.fillMaxWidth().height(60.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFF2EB67D))
                .clickable {
                    try {
                        ctx.startActivity(Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(number))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } catch (e: Exception) {
                        launch(ctx, Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number))))
                    }
                    onClose()
                },
            contentAlignment = Alignment.Center
        ) { Text("\uD83D\uDCDE  Call again", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black) }

        Spacer(Modifier.height(12.dp))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SumBtn("\uD83D\uDCAC", "Message", s.primaryContainer, s.onPrimaryContainer, Modifier.weight(1f)) {
                launch(ctx, Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(number))))
            }
            SumBtn("\uD83D\uDC64", "View profile", s.secondaryContainer, s.onSecondaryContainer, Modifier.weight(1f)) {
                openProfile(ctx, number)
            }
            Box(Modifier.weight(1f).height(86.dp).clip(RoundedCornerShape(16.dp)).background(s.tertiaryContainer), contentAlignment = Alignment.Center) { VideoCallButton(name, number) }
        }

        Spacer(Modifier.height(16.dp))
        NativeAdCard()
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun CallSummaryScreen(name: String, number: String, seconds: Long, onClose: () -> Unit, photoIn: ImageBitmap? = null) {
    val ctx = LocalContext.current
    val s = MaterialTheme.colorScheme
    val progress = remember { Animatable(1f) }
    val endTime = remember { SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date()) }
    var photo by remember { mutableStateOf(photoIn) }
    LaunchedEffect(number) {
        if (photo == null && number.isNotEmpty()) {
            photo = withContext(Dispatchers.IO) { loadPhotoX(ctx, number) }
        }
    }
    LaunchedEffect(Unit) {
        progress.animateTo(0f, tween(SUMMARY_SECONDS * 1000, easing = LinearEasing))
        onClose()
    }
    val durText = if (seconds <= 0L) "Not connected" else "%dm %02ds".format(seconds / 60, seconds % 60)
    val ringColor = s.primary
    val ringBg = s.outline.copy(alpha = 0.4f)
    val green = Color(0xFF2EB67D)

    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(s.primaryContainer.copy(alpha = 0.55f), s.background)))
            .verticalScroll(rememberScrollState()).padding(16.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Call ended", fontSize = 16.sp, fontWeight = FontWeight.Black, color = s.onSurfaceVariant)
            Box(Modifier.size(40.dp).clip(CircleShape).clickable { onClose() }, contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val w = 3.dp.toPx()
                    val tl = Offset(w / 2, w / 2)
                    val sz = Size(size.width - w, size.height - w)
                    drawArc(color = ringBg, startAngle = 0f, sweepAngle = 360f, useCenter = false, topLeft = tl, size = sz, style = Stroke(w))
                    drawArc(color = ringColor, startAngle = -90f, sweepAngle = 360f * progress.value, useCenter = false, topLeft = tl, size = sz, style = Stroke(w, cap = StrokeCap.Round))
                }
                Text("\u2715", fontSize = 18.sp, fontWeight = FontWeight.Black, color = s.onBackground)
            }
        }

        Spacer(Modifier.height(14.dp))

        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                .background(Brush.verticalGradient(listOf(s.surfaceVariant, s.surfaceVariant.copy(alpha = 0.6f))))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val glow = Brush.sweepGradient(0f to s.primary, 0.5f to s.tertiary, 1f to s.primary)
            Box(
                Modifier.size(116.dp).drawBehind {
                    val w = 4.dp.toPx()
                    drawArc(brush = glow, startAngle = 0f, sweepAngle = 360f, useCenter = false,
                        topLeft = Offset(w / 2, w / 2), size = Size(size.width - w, size.height - w), style = Stroke(w))
                },
                contentAlignment = Alignment.Center
            ) { ContactPhoto(photo, name, 100.dp) }
            Spacer(Modifier.height(12.dp))
            Text(name, fontSize = 26.sp, fontWeight = FontWeight.Black, color = s.onBackground, maxLines = 1, textAlign = TextAlign.Center)
            if (name != number) {
                Spacer(Modifier.height(6.dp))
                Text(number, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = s.onSurfaceVariant,
                    modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(s.background.copy(alpha = 0.45f))
                        .padding(horizontal = 14.dp, vertical = 4.dp))
            }
            areaOf(number)?.let { a -> Text("\uD83D\uDCCD " + a, fontSize = 13.sp, color = s.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp)) }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(s.background).padding(12.dp)) {
                    Text("Duration", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = s.onSurfaceVariant)
                    Text(durText, fontSize = 16.sp, fontWeight = FontWeight.Black, color = s.onBackground)
                }
                Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(s.background).padding(12.dp)) {
                    Text("Time", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = s.onSurfaceVariant)
                    Text(endTime, fontSize = 16.sp, fontWeight = FontWeight.Black, color = s.onBackground)
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        NativeAdCard()
        Spacer(Modifier.height(10.dp))

        Box(
            Modifier.fillMaxWidth().height(60.dp).clip(RoundedCornerShape(30.dp))
                .background(Brush.horizontalGradient(listOf(green, Color(0xFF1FA26B))))
                .clickable {
                    try {
                        ctx.startActivity(Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(number))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } catch (e: Exception) {
                        launch(ctx, Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number))))
                    }
                    onClose()
                },
            contentAlignment = Alignment.Center
        ) { Text("\uD83D\uDCDE  Call again", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black) }

        Spacer(Modifier.height(12.dp))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SumBtn("\uD83D\uDCAC", "Message", s.primaryContainer, s.onPrimaryContainer, Modifier.weight(1f)) {
                launch(ctx, Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(number))))
            }
            SumBtn("\uD83D\uDC64", "View profile", s.secondaryContainer, s.onSecondaryContainer, Modifier.weight(1f)) {
                openProfile(ctx, number)
            }
            Box(Modifier.weight(1f).height(86.dp).clip(RoundedCornerShape(16.dp)).background(s.tertiaryContainer), contentAlignment = Alignment.Center) { VideoCallButton(name, number) }
        }

        Spacer(Modifier.height(16.dp))
        CallNoteBox(number)
        NativeAdCard()
        Spacer(Modifier.height(16.dp))
    }
}
