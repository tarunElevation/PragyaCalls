package com.pragya.calls

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.location.LocationManager
import android.telecom.Call
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date
import java.util.Locale

private const val LIVE_MS = 45_000L

private fun myShareStatus(c: Context): String {
    val m = LocationConsent.mode(c)
    if (m == 0) return L("Off in Settings")
    if (!LocationConsent.hasFine(c)) return L("Location permission needed")
    val lm = c.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    if (!LocationManagerCompat.isLocationEnabled(lm)) return L("GPS is off")
    if (m == 1 && !PeerLoc.allowed.value) return L("Waiting for your OK")
    return if (LiveLocationService.instance != null) L("ON, only during this call") else L("Starting...")
}

@Composable
fun LocationCallUi(call: Call?) {
    val ctx = LocalContext.current
    val s = MaterialTheme.colorScheme
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    var card by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) { delay(1000); now = System.currentTimeMillis() }
    }
    val f = PeerLoc.fix.value
    val live = f != null && now - f.fixTs < LIVE_MS

    if (PeerLoc.ask.value && !PeerLoc.allowed.value && call != null) {
        AlertDialog(
            onDismissRequest = { PeerLoc.ask.value = false },
            title = { Text(L("Share your location?")) },
            text = { Text(L("Share your live location with this person during this call only? It stops when the call ends."), fontSize = 14.sp) },
            confirmButton = {
                TextButton(onClick = {
                    PeerLoc.allowed.value = true
                    PeerLoc.ask.value = false
                    LocationShare.allowThisCall(ctx, call)
                }) { Text(L("Share")) }
            },
            dismissButton = { TextButton(onClick = { PeerLoc.ask.value = false }) { Text(L("Not now")) } }
        )
    }

    if (PeerLoc.peer.value == 2) {
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier.size(40.dp).clip(CircleShape)
                .background(if (live) Color(0xFF2EB67D) else s.surfaceVariant)
                .clickable { card = true },
            contentAlignment = Alignment.Center
        ) { Text("\uD83D\uDCCD", fontSize = 18.sp) }
    }

    if (card) {
        AlertDialog(
            onDismissRequest = { card = false },
            confirmButton = { TextButton(onClick = { card = false }) { Text(L("Close")) } },
            title = { Text(L("Other person's location")) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (f == null) {
                        Text(L("No location yet. The other person may have sharing off, GPS off, or no internet."), fontSize = 14.sp)
                    } else {
                        val bmp = f.map
                        if (bmp != null) {
                            Image(bmp.asImageBitmap(), null, Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(14.dp)), contentScale = ContentScale.Crop)
                        } else {
                            Text(L("Map not available (no internet)"), fontSize = 12.sp, color = s.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(if (live) L("Live") else L("Paused - old location"), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(String.format(Locale.US, "%.6f, %.6f", f.lat, f.lng), fontSize = 15.sp)
                        val a = f.acc
                        if (a != null) Text(L("GPS accuracy") + " \u00B1" + Math.round(a) + " m", fontSize = 14.sp)
                        Text(L("Approximate address") + ": " + (f.addr ?: L("not available")), fontSize = 14.sp)
                        Text(L("The address is only a guess from map data."), fontSize = 11.sp, color = s.onSurfaceVariant)
                        Text(
                            L("Last updated") + " " + DateFormat.getTimeInstance(DateFormat.MEDIUM).format(Date(f.fixTs)) +
                                " (" + ((now - f.fixTs) / 1000) + " s)",
                            fontSize = 14.sp
                        )
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = {
                            try {
                                val uri = Uri.parse("geo:${f.lat},${f.lng}?q=${f.lat},${f.lng}")
                                ctx.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            } catch (_: Exception) {
                                android.widget.Toast.makeText(ctx, L("No map app is available"), android.widget.Toast.LENGTH_LONG).show()
                            }
                        }) { Text(L("Open in Google Maps")) }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(L("Your sharing") + ": " + myShareStatus(ctx), fontSize = 13.sp, color = s.onSurfaceVariant)
                }
            }
        )
    }
}
