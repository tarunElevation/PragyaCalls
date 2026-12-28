package com.pragya.calls

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private fun sosLocation(ctx: Context): String? {
    if (ctx.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
        ctx.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) return null
    return try {
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val l = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            .mapNotNull { try { lm.getLastKnownLocation(it) } catch (e: SecurityException) { null } }
            .maxByOrNull { it.time }
        if (l == null) null else "https://maps.google.com/?q=" + l.latitude + "," + l.longitude
    } catch (e: Exception) { null }
}

private fun normalizeSosNumber(raw: String): String? {
    val digits = raw.filter { it.isDigit() }
    val local = when {
        digits.length == 10 -> digits
        digits.length == 12 && digits.startsWith("91") -> digits.drop(2)
        digits.length == 11 && digits.startsWith("0") -> digits.drop(1)
        else -> return null
    }
    return if (local.firstOrNull() in '6'..'9') "+91$local" else null
}

@Composable
fun ShieldSosCard() {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val prefs = remember { ctx.getSharedPreferences("pragya_protection", Context.MODE_PRIVATE) }
    var trusted by remember { mutableStateOf(prefs.getStringSet("trusted_numbers", emptySet())?.toSet() ?: emptySet()) }
    var input by remember { mutableStateOf("") }
    Card(shape = RoundedCornerShape(28.dp)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(L("Emergency SOS"), fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(L("Add trusted contacts. SOS opens your SMS app with your location ready, you just tap Send."), color = cs.onSurfaceVariant, fontSize = 13.sp)
            OutlinedTextField(
                value = input, onValueChange = { input = it.take(16) },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                label = { Text(L("Trusted contact number")) }, shape = RoundedCornerShape(20.dp)
            )
            Button(
                onClick = {
                    normalizeSosNumber(input)?.let { n ->
                        trusted = trusted + n
                        prefs.edit().putStringSet("trusted_numbers", trusted).apply()
                        input = ""
                    }
                },
                enabled = normalizeSosNumber(input) != null && normalizeSosNumber(input) !in trusted,
                modifier = Modifier.fillMaxWidth()
            ) { Text(L("Add trusted contact")) }
            trusted.sorted().forEach { n ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(n, modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        trusted = trusted - n
                        prefs.edit().putStringSet("trusted_numbers", trusted).apply()
                    }) { Text(L("Remove")) }
                }
            }
            Button(
                onClick = {
                    if (ctx.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                        (ctx as? android.app.Activity)?.requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 81)
                        android.widget.Toast.makeText(ctx, "Allow location, then tap SOS again", android.widget.Toast.LENGTH_LONG).show()
                    } else {
                        val loc = sosLocation(ctx)
                        val body = "SOS! I need help. " + (if (loc != null) "My location: " + loc else "Location not available.")
                        try {
                            ctx.startActivity(
                                Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + trusted.joinToString(";")))
                                    .putExtra("sms_body", body).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        } catch (e: Exception) { }
                    }
                },
                enabled = trusted.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935), contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().height(56.dp)
            ) { Text(L("Send SOS to trusted contacts"), fontWeight = FontWeight.Bold) }
            OutlinedButton(
                onClick = { ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:112")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) },
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text(L("Call 112")) }
        }
    }
}
