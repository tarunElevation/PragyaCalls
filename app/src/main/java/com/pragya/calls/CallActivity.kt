package com.pragya.calls

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import android.widget.Toast
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.telecom.Call
import android.telecom.CallAudioState
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.CallMerge
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.SwapCalls
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val DTMF_ROWS = listOf(
    listOf("1", "2", "3"),
    listOf("4", "5", "6"),
    listOf("7", "8", "9"),
    listOf("*", "0", "#")
)

class CallActivity : ComponentActivity() {
    companion object { @Volatile var visible = false }
    override fun onStart() { super.onStart(); visible = true; PragyaInCallService.instance?.quietRing() }
    override fun onStop() { visible = false; super.onStop() }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { PragyaTheme { IncomingEntry(onClose = { finish() }) } }
    }
}

private fun sendDtmf(call: Call, c: Char) {
    call.playDtmfTone(c)
    Handler(Looper.getMainLooper()).postDelayed({ call.stopDtmfTone() }, 150)
}

private fun fmtTime(s: Long): String = "%02d:%02d".format(s / 60, s % 60)

@Composable
fun CallBtn(icon: String, label: String, on: Boolean, onClick: () -> Unit) {
    val s = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(64.dp).clip(CircleShape)
                .background(if (on) s.primary else s.onBackground.copy(alpha = 0.35f)),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier.size(60.dp).clip(CircleShape)
                    .background(if (on) s.primary else s.surfaceVariant)
                    .clickable { onClick() },
                contentAlignment = Alignment.Center
            ) { Text(icon, fontSize = 26.sp) }
        }
        Spacer(Modifier.height(6.dp))
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = s.onBackground)
    }
}

@Composable
fun BigBtn(label: String, color: Color, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(100.dp).clip(CircleShape).background(color.copy(alpha = 0.28f)),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier.size(78.dp).clip(CircleShape).background(color).clickable { onClick() },
                contentAlignment = Alignment.Center
            ) {
                Text(if (label == "Answer") "\u2706" else "\u2716", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(label, color = MaterialTheme.colorScheme.onBackground, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun CallScreen(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val s = MaterialTheme.colorScheme
    val call = CallState.call.value
    val state = CallState.state.value
    val muted = CallState.muted.value
    val speaker = CallState.speaker.value
    var showPad by remember { mutableStateOf(false) }
    var spamTick by remember { mutableStateOf(0) }
    var typed by remember { mutableStateOf("") }
    var summary by remember { mutableStateOf(false) }
    var seconds by remember { mutableStateOf(0L) }
    var contactName by remember { mutableStateOf<String?>(null) }
    var contactEmail by remember { mutableStateOf<String?>(null) }
    var lastNumber by remember { mutableStateOf("") }
    var photo by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    var byCaller by remember { mutableStateOf(false) }
    var outgoingCall by remember { mutableStateOf(false) }
    val number = call?.details?.handle?.schemeSpecificPart ?: ""

    LaunchedEffect(Unit) { AutoRedial.restore(ctx) }
    LaunchedEffect(call) {
        outgoingCall = if (android.os.Build.VERSION.SDK_INT >= 29 && call != null) {
            call.details.callDirection == Call.Details.DIRECTION_OUTGOING
        } else false
    }

    LaunchedEffect(number) {
        if (number.isNotEmpty()) {
            photo = null; contactName = null; contactEmail = null; byCaller = false
            lastNumber = number
            val caller = withContext(Dispatchers.IO) { Util.lookupCallerContact(ctx, number) }
            val publicProfile = withContext(Dispatchers.IO) { MyPhoto.loadCallerProfile(ctx, number) }
            contactName = caller?.name?.takeIf { it.isNotBlank() && it != number } ?: publicProfile?.name
            contactEmail = caller?.emails?.firstOrNull() ?: publicProfile?.email
            photo = withContext(Dispatchers.IO) { loadPhotoX(ctx, number) }
            if (contactName == null && publicProfile?.name == null) {
                // Unknown caller remains explicitly unknown; community suggestions are never auto-trusted.
            }
            byCaller = photo != null && contactName == null && withContext(Dispatchers.IO) { pragyaPhotoOnly(ctx, number) }
        }
    }
    LaunchedEffect(state) {
        if (state == Call.STATE_ACTIVE || state == Call.STATE_HOLDING) {
            while (true) {
                val ct = call?.details?.connectTimeMillis ?: 0L
                if (ct > 0) seconds = (System.currentTimeMillis() - ct) / 1000
                delay(500)
            }
        }
    }
    LaunchedEffect(state, call) {
        if (call == null || state == Call.STATE_DISCONNECTED) {
            delay(800)
            stopRecording()
            if (AutoRedial.on.value && outgoingCall && seconds <= 0L && lastNumber.isNotEmpty() && AutoRedial.tries < AutoRedial.MAX_TRIES) {
                AutoRedial.tries++
                val attempt = AutoRedial.tries
                delay(2500)
                try {
                    ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_CALL,
                        android.net.Uri.parse("tel:" + android.net.Uri.encode(lastNumber)))
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                    onClose()
                } catch (e: Exception) {
                    AutoRedial.set(ctx, false)
                    android.widget.Toast.makeText(ctx, "Auto redial could not start. Check phone permission.", android.widget.Toast.LENGTH_LONG).show()
                    summary = true
                }
            } else {
                val exhausted = AutoRedial.tries >= AutoRedial.MAX_TRIES
                AutoRedial.tries = 0
                if (seconds > 0L || exhausted) AutoRedial.set(ctx, false)
                if (lastNumber.isNotEmpty()) summary = true else onClose()
            }
        }
    }

    val ringing = state == Call.STATE_RINGING
    val calling = ringing || state == Call.STATE_DIALING || state == Call.STATE_CONNECTING
    val pulse = rememberInfiniteTransition(label = "pulse")
    val scale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = if (calling) 1.12f else 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "scale"
    )
    val spin by pulse.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1000, easing = LinearEasing)),
        label = "spin"
    )
    val dialing = state == Call.STATE_DIALING || state == Call.STATE_CONNECTING
    val title = contactName ?: lastNumber
    val status = when (state) {
        Call.STATE_RINGING -> "Incoming call"
        Call.STATE_DIALING, Call.STATE_CONNECTING -> "Calling..."
        Call.STATE_ACTIVE -> fmtTime(seconds)
        Call.STATE_HOLDING -> "On hold · " + fmtTime(seconds)
        Call.STATE_DISCONNECTED -> "Call ended"
        else -> ""
    }

    if (summary) { CallSummaryScreen(title, lastNumber, seconds, onClose, photo); return }

    if (ringing) {
        IncomingScreen(title, lastNumber, contactName, photo, { call?.reject(false, null) }, { call?.answer(0) }, { call?.disconnect() })
        return
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(s.background)
    ) {
        if (ThemePrefs.mode == "premium" && photo != null) {
            Image(
                bitmap = photo!!,
                contentDescription = title,
                modifier = Modifier.fillMaxSize().alpha(0.30f),
                contentScale = ContentScale.Crop
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, s.background.copy(alpha = 0.88f), s.background)
                    )
                )
            )
        }
        Column(
            Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(24.dp))
                val ringCol = if (state == Call.STATE_ACTIVE) s.primary else s.primary
                Box(
                    Modifier.size(124.dp).drawBehind {
                        val w = 5.dp.toPx()
                        val tl = Offset(w / 2, w / 2)
                        val sz = Size(size.width - w, size.height - w)
                        if (dialing) {
                            drawArc(ringCol.copy(alpha = 0.25f), 0f, 360f, false, tl, sz, style = Stroke(w))
                            drawArc(ringCol, spin, 100f, false, tl, sz, style = Stroke(w, cap = StrokeCap.Round))
                        } else if (state == Call.STATE_ACTIVE) {
                            drawArc(ringCol, 0f, 360f, false, tl, sz, style = Stroke(w))
                        }
                    },
                    contentAlignment = Alignment.Center
                ) { ContactPhoto(photo, title, 96.dp, Modifier.scale(scale)) }
                if (byCaller) Text(L("Photo set by caller"), fontSize = 11.sp, color = s.onSurfaceVariant)
                Spacer(Modifier.height(14.dp))
                Text(
                    title,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    fontSize = if (title.length > 28) 24.sp else if (title.length > 18) 27.sp else 30.sp,
                    lineHeight = if (title.length > 28) 29.sp else 35.sp,
                    fontWeight = FontWeight.Bold,
                    color = s.onBackground,
                    softWrap = true,
                    maxLines = 6,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Clip,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                if (contactName != null) {
                    Text(lastNumber, fontSize = 14.sp, color = s.onSurfaceVariant)
                    contactEmail?.let { email ->
                        Text(
                            email,
                            fontSize = 13.sp,
                            color = s.primary,
                            modifier = Modifier.clickable {
                                try {
                                    ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_SENDTO, android.net.Uri.parse("mailto:" + android.net.Uri.encode(email))))
                                } catch (_: Exception) { }
                            }
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                if (contactName == null && lastNumber.isNotEmpty()) Text(L("\u2753 Unknown number"), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = s.error)
                callWarning(lastNumber)?.let { w -> Text(w, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFFA000)) }
                if (lastNumber.isNotBlank()) {
                    var showCallerReport by remember(lastNumber) { mutableStateOf(false) }
                    TextButton(onClick = { showCallerReport = true }) { Text("Suggest name / Report caller info") }
                    if (showCallerReport) {
                        var suggested by remember(lastNumber) { mutableStateOf("") }
                        var reason by remember(lastNumber) { mutableStateOf("wrong_name") }
                        AlertDialog(
                            onDismissRequest = { showCallerReport = false },
                            title = { Text("Caller information") },
                            text = {
                                Column {
                                    OutlinedTextField(suggested, { suggested = it.take(60) }, label = { Text("Suggested name (optional)") })
                                    listOf("wrong_name", "wrong_photo", "wrong_email", "impersonation", "other").forEach { key ->
                                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                            RadioButton(selected = reason == key, onClick = { reason = key })
                                            Text(key.replace('_', ' '))
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    val hasSuggestion = suggested.trim().length >= 2
                                    val ok = if (hasSuggestion) MyPhoto.suggestCallerName(ctx, lastNumber, suggested) else true
                                    val reported = MyPhoto.reportCallerProfile(ctx, lastNumber, reason)
                                    Toast.makeText(ctx, if (ok && reported) "Sent for review" else "Could not submit. Try again.", Toast.LENGTH_SHORT).show()
                                    showCallerReport = false
                                }) { Text("Submit for review") }
                            },
                            dismissButton = { TextButton(onClick = { showCallerReport = false }) { Text("Cancel") } }
                        )
                    }
                }

                                ScamTip(contactName == null && lastNumber.isNotEmpty())
                areaOf(lastNumber)?.let { a -> Text(L("\uD83D\uDCCD ") + a, fontSize = 14.sp, color = s.onSurfaceVariant) }
                Text(status + (if (spamTick >= 0 && isSpam(ctx, number)) "  \u26A0 Spam" else ""), fontSize = 18.sp, color = s.onSurfaceVariant)
                LocationCallUi(call)
                ChatRow(lastNumber)
                Spacer(Modifier.height(18.dp))

                if (!ringing) {
                    if (showPad) {
                        Text(typed, fontSize = 26.sp, color = s.onBackground, maxLines = 1)
                        DTMF_ROWS.forEach { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                row.forEach { k ->
                                    TextButton(
                                        onClick = {
                                            typed += k
                                            if (call != null) sendDtmf(call, k[0])
                                        },
                                        modifier = Modifier.size(64.dp)
                                    ) { Text(k, fontSize = 24.sp, color = s.onBackground) }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    ActivePanel(title, lastNumber, muted, speaker, showPad, { showPad = !showPad }, { call?.disconnect() })
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        CallIconBtn(Icons.Filled.Pause, "Hold", state == Call.STATE_HOLDING) {
                            if (state == Call.STATE_HOLDING) call?.unhold() else call?.hold()
                        }
                        CallIconBtn(Icons.Filled.Add, "Add call", false) {
                            ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_DIAL).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                        if (CallState.calls.value.size >= 2 && state == Call.STATE_ACTIVE && CallState.calls.value.any { it.state == Call.STATE_HOLDING }) {
                            CallIconBtn(Icons.Filled.CallMerge, "Merge", false) {
                                val l = CallState.calls.value
                                try { l[l.size - 2].conference(l.last()) } catch (e: Exception) { }
                            }
                        }
                        if (CallState.calls.value.size >= 2) {
                            CallIconBtn(Icons.Filled.SwapCalls, "Swap", false) {
                                val l = CallState.calls.value
                                val act = l.firstOrNull { it.state == Call.STATE_ACTIVE }
                                val held = l.firstOrNull { it.state == Call.STATE_HOLDING }
                                act?.hold(); held?.unhold()
                            }
                        }
                        MoreMenu(buildList<Pair<String, () -> Unit>> {
                            add(Pair<String, () -> Unit>("\uD83D\uDCF6  Redial with other SIM", {
                                try {
                                    val tm = ctx.getSystemService(android.telecom.TelecomManager::class.java)
                                    val accts = tm.callCapablePhoneAccounts
                                    val cur = call?.details?.accountHandle
                                    val other = accts.firstOrNull { it != cur }
                                    if (accts.size < 2 || other == null || number.isEmpty()) {
                                        android.widget.Toast.makeText(ctx, "Only one SIM available", android.widget.Toast.LENGTH_SHORT).show()
                                    } else {
                                        call?.disconnect()
                                        val ex = android.os.Bundle()
                                        ex.putParcelable(android.telecom.TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, other)
                                        tm.placeCall(android.net.Uri.parse("tel:" + android.net.Uri.encode(number)), ex)
                                    }
                                } catch (e: Exception) {
                                    android.widget.Toast.makeText(ctx, "Could not switch SIM", android.widget.Toast.LENGTH_SHORT).show()
                                }
                                Unit
                            }))
                            add(Pair<String, () -> Unit>(if (AutoRedial.on.value) "\u2705  Auto redial ON" else "\uD83D\uDD01  Auto redial", {
                                AutoRedial.on.value = !AutoRedial.on.value
                                AutoRedial.tries = 0
                                Unit
                            }))
                            add(Pair<String, () -> Unit>(if (CallState.recording.value) "\u23F9  Stop recording" else "\u23FA  Record call", {
                                toggleRecord(ctx)
                                Unit
                            }))
                            add(Pair<String, () -> Unit>(if (spamTick >= 0 && isSpam(ctx, number)) "\u2705  Remove spam tag" else "\uD83D\uDEAB  Mark as spam", {
                                toggleSpam(ctx, number)
                                spamTick++
                                Unit
                            }))
                        })
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }

            if (ringing) {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    BigBtn("Decline", Color(0xFFE5484D)) { call?.reject(false, null) }
                    BigBtn("Answer", Color(0xFF2EB67D)) { call?.answer(0) }
                }
            } else if (false) {
                Box(
                    Modifier
                        .padding(top = 8.dp, bottom = 12.dp)
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFE5484D))
                        .clickable { call?.disconnect() },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Filled.CallEnd, "End call", tint = Color.White, modifier = Modifier.size(32.dp)) }
            }
        }

        ShieldPopup(
            number = lastNumber,
            contactName = contactName,
            modifier = Modifier.align(Alignment.TopCenter).padding(12.dp),
            onBlocked = { call?.disconnect() }
        )
        RecordNoticeDialog(
            onForce = { doRecord(ctx) },
            onAllow = { (ctx as? android.app.Activity)?.requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), 77) }
        )
    }
}

private var recorder: android.media.MediaRecorder? = null

fun stopRecording() {
    try { recorder?.stop() } catch (e: Exception) { }
    try { recorder?.release() } catch (e: Exception) { }
    exportRecording()
    recorder = null
    CallState.recording.value = false
}

fun toggleRecord(ctx: android.content.Context) {
    if (CallState.recording.value) { doRecord(ctx); return }
    val sp = ctx.getSharedPreferences("pragya_settings", android.content.Context.MODE_PRIVATE)
    if (!sp.getBoolean("rec_notice_seen", false)) {
        sp.edit().putBoolean("rec_notice_seen", true).apply()
        RecordNotice.otherSide()
        return
    }
    doRecord(ctx)
}

fun doRecord(ctx: android.content.Context) {
    if (CallState.recording.value) {
        stopRecording()
        android.widget.Toast.makeText(ctx, "Recording saved", android.widget.Toast.LENGTH_SHORT).show()
        return
    }
    if (ctx.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
        RecordNotice.permission()
        
        return
    }
    try {
        try {
            android.media.ToneGenerator(android.media.AudioManager.STREAM_VOICE_CALL, 100)
                .startTone(android.media.ToneGenerator.TONE_PROP_BEEP, 300)
        } catch (e: Exception) { }
        val dir = java.io.File(ctx.getExternalFilesDir(null), "PragyaRecordings")
        dir.mkdirs()
        val f = java.io.File(dir, "rec_" + recNumber() + "_" + System.currentTimeMillis() + ".m4a")
        recFile = f
        recCtx = ctx.applicationContext
        val r = startRecorder(f) ?: throw Exception("no source")
        recorder = r
        CallState.recording.value = true
        android.widget.Toast.makeText(ctx, "Recording started — turn on speaker to record the other person", android.widget.Toast.LENGTH_LONG).show()
    } catch (e: Exception) {
        recorder = null
        CallState.recording.value = false
        RecordNotice.deviceLimit()
    }
}

private fun spamKey(n: String): String = n.filter { it.isDigit() }.takeLast(10)

fun isSpam(ctx: android.content.Context, n: String): Boolean {
    val set = ctx.getSharedPreferences("pragya_spam", android.content.Context.MODE_PRIVATE).getStringSet("nums", emptySet()) ?: emptySet()
    return spamKey(n).isNotEmpty() && set.contains(spamKey(n))
}

fun toggleSpam(ctx: android.content.Context, n: String) {
    val k = spamKey(n)
    if (k.isEmpty()) return
    val sp = ctx.getSharedPreferences("pragya_spam", android.content.Context.MODE_PRIVATE)
    val set = (sp.getStringSet("nums", emptySet()) ?: emptySet()).toMutableSet()
    val msg = if (set.contains(k)) { set.remove(k); "Spam tag removed" } else { set.add(k); try { CommunitySpam.report(ctx, n) } catch (e: Exception) { }; "Marked as spam" }
    sp.edit().putStringSet("nums", set).apply()
    android.widget.Toast.makeText(ctx, msg, android.widget.Toast.LENGTH_SHORT).show()
}


@Composable
fun MoreMenu(items: List<Pair<String, () -> Unit>>) {
    val ctx = LocalContext.current
    val sc = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    Box {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(sc.surfaceVariant)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { open = true },
                            onLongPress = { android.widget.Toast.makeText(ctx, "More options", android.widget.Toast.LENGTH_SHORT).show() }
                        )
                    },
                contentAlignment = Alignment.Center
            ) { Text(L("\u22EE"), fontSize = 28.sp, color = sc.onSurfaceVariant) }
            Spacer(Modifier.height(6.dp))
            Text(L("More"), fontSize = 12.sp, color = sc.onBackground)
        }
        androidx.compose.material3.DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            items.forEach { (label, act) ->
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(label) },
                    onClick = { open = false; act() }
                )
            }
        }
    }
}


@Composable
fun AutoRecordSwitch() {
    val ctx = LocalContext.current
    val sc = MaterialTheme.colorScheme
    val prefs = remember { ctx.getSharedPreferences("pragya_settings", 0) }
    var on by remember { mutableStateOf(prefs.getBoolean("auto_record", false)) }
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(L("Auto record all calls"), fontSize = 16.sp, color = sc.onBackground)
            Text(L("Starts with a beep when a call connects"), fontSize = 12.sp, color = sc.onSurfaceVariant)
        }
        androidx.compose.material3.Switch(
            checked = on,
            onCheckedChange = { v ->
                on = v
                prefs.edit().putBoolean("auto_record", v).apply()
                if (v && ctx.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    (ctx as? android.app.Activity)?.requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), 78)
                }
            }
        )
    }
}

@Composable
fun IncomingEntry(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val style = remember { ctx.getSharedPreferences("pragya_settings", 0).getInt("lock_popup_style", 3) }
    val call = CallState.call.value
    val state = CallState.state.value
    var rang by remember { mutableStateOf(false) }
    val ringing = style != 0 && call != null && state == Call.STATE_RINGING
    LaunchedEffect(ringing, call, state) {
        if (ringing) rang = true
        else if (rang) { if (call == null || state == Call.STATE_DISCONNECTED) onClose() else rang = false }
    }
    if (ringing && call != null) IncomingPopup(style, call)
    else if (!rang) CallScreen(onClose = onClose)
}

@Composable
fun IncomingPopup(style: Int, call: Call) {
    val ctx = LocalContext.current
    val s = MaterialTheme.colorScheme
    val number = call.details.handle?.schemeSpecificPart ?: ""
    var name by remember(number) { mutableStateOf(number.ifEmpty { "Unknown" }) }
    var photo by remember(number) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(number) {
        if (number.isNotEmpty()) {
            val localName = withContext(Dispatchers.IO) { Util.lookupName(ctx, number) }
            val sharedProfile = withContext(Dispatchers.IO) { MyPhoto.loadCallerProfile(ctx, number) }
            name = localName?.takeIf { it.isNotBlank() && it != number }
                ?: sharedProfile?.name?.takeIf { it.isNotBlank() }
                ?: number.ifBlank { "Unknown caller" }
            photo = withContext(Dispatchers.IO) { loadPhotoX(ctx, number) }
        }
    }
    val green = Color(0xFF1FA855)
    val red = Color(0xFFE5383B)
    val face: @Composable (Int) -> Unit = { size ->
        Box(Modifier.size(size.dp).clip(CircleShape).background(s.primary), contentAlignment = Alignment.Center) {
            val p = photo
            if (p != null) Image(p, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Text(name.take(1), fontSize = (size / 2).sp, color = s.onPrimary)
        }
    }
    Box(
        Modifier.fillMaxSize().background(s.background).statusBarsPadding().navigationBarsPadding().padding(16.dp),
        contentAlignment = when (style) { 1 -> Alignment.Center; 2 -> Alignment.BottomCenter; else -> Alignment.TopCenter }
    ) {
        Surface(Modifier.fillMaxWidth(), shape = PragyaThemeTokens.cardShape, color = s.surface) {
            if (style == 3) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    face(52)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(name, fontSize = 16.sp, lineHeight = 19.sp, fontWeight = FontWeight.Bold, color = s.onSurface, maxLines = 2, softWrap = true, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        Text("Incoming call", fontSize = 13.sp, color = s.onSurface)
                    }
                    Box(Modifier.size(52.dp).clip(CircleShape).background(red).clickable { call.reject(false, null) }, contentAlignment = Alignment.Center) { Text("\u2716", color = Color.White, fontSize = 22.sp) }
                    Spacer(Modifier.width(12.dp))
                    Box(Modifier.size(52.dp).clip(CircleShape).background(green).clickable { call.answer(0) }, contentAlignment = Alignment.Center) { Text("\u2706", color = Color.White, fontSize = 24.sp) }
                }
            } else {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    face(if (style == 1) 120 else 80)
                    Spacer(Modifier.height(12.dp))
                    Text(name, modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp), fontSize = if (name.length > 28) 20.sp else 24.sp, lineHeight = if (name.length > 28) 25.sp else 30.sp, fontWeight = FontWeight.Bold, color = s.onSurface, maxLines = 6, softWrap = true, textAlign = androidx.compose.ui.text.style.TextAlign.Center, overflow = androidx.compose.ui.text.style.TextOverflow.Clip)
                    Text(number, fontSize = 15.sp, color = s.onSurface)
                    Spacer(Modifier.height(24.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        BigBtn("Decline", red) { call.reject(false, null) }
                        BigBtn("Answer", green) { call.answer(0) }
                    }
                }
            }
        }
    }
}
