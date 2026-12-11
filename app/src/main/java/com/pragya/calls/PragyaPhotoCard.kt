package com.pragya.calls

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PragyaPhotoCard() {
    val ctx = LocalContext.current
    val s = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var number by remember { mutableStateOf(MyPhoto.verifiedNum(ctx).ifEmpty { Profile.phone(ctx) }) }
    var verified by remember { mutableStateOf(MyPhoto.verifiedNum(ctx)) }
    var waiting by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var uploaded by remember { mutableStateOf(MyPhoto.uploaded(ctx)) }

    LaunchedEffect(waiting) {
        var t = 0
        while (waiting && t < 80) {
            delay(1500); t++
            val v = MyPhoto.verifiedNum(ctx)
            if (v.isNotEmpty() && v == MyPhoto.num10(number)) { verified = v; waiting = false }
        }
        if (waiting) { waiting = false; Toast.makeText(ctx, L("SMS not received. Try again."), Toast.LENGTH_SHORT).show() }
    }
    val perms = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r[android.Manifest.permission.SEND_SMS] == true) {
            if (MyPhoto.sendCode(ctx, number)) waiting = true
            else Toast.makeText(ctx, L("Could not send SMS"), Toast.LENGTH_SHORT).show()
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) scope.launch {
            busy = true
            val ok = withContext(Dispatchers.IO) { MyPhoto.upload(ctx, uri) }
            busy = false
            if (ok) uploaded = true
            Toast.makeText(ctx, if (ok) L("Photo saved") else L("Could not save. Check internet."), Toast.LENGTH_SHORT).show()
        }
    }

    Column(
        Modifier.fillMaxWidth().padding(vertical = 8.dp)
            .clip(RoundedCornerShape(20.dp)).background(s.surfaceVariant).padding(16.dp)
    ) {
        Text(L("My Pragya photo"), fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = s.onSurface)
        Spacer(Modifier.height(4.dp))
        Text(L("Pragya users you call will see this photo, even if your number is not saved."),
            fontSize = 13.sp, fontWeight = FontWeight.Bold, color = s.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        val isVer = verified.isNotEmpty() && verified == MyPhoto.num10(number)
        if (!isVer) {
            OutlinedTextField(
                value = number, onValueChange = { number = it; waiting = false },
                label = { Text(L("Your mobile number")) }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { perms.launch(arrayOf(android.Manifest.permission.SEND_SMS, android.Manifest.permission.RECEIVE_SMS)) },
                enabled = !waiting && MyPhoto.num10(number).length == 10,
                modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp)
            ) { Text(if (waiting) L("Waiting for SMS…") else L("Verify my number"), fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(6.dp))
            Text(L("We send one SMS to your own number. Normal SMS charges may apply."),
                fontSize = 12.sp, color = s.onSurfaceVariant)
        } else {
            Text("✅ $verified", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = s.onSurface)
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { picker.launch("image/*") }, enabled = !busy,
                modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp)
            ) { Text(if (busy) L("Saving…") else L("Choose photo"), fontWeight = FontWeight.Bold) }
            if (uploaded) TextButton(
                onClick = { scope.launch { busy = true; val ok = withContext(Dispatchers.IO) { MyPhoto.remove(ctx) }; busy = false; if (ok) uploaded = false } },
                modifier = Modifier.fillMaxWidth()
            ) { Text(L("Remove my photo"), fontWeight = FontWeight.Bold) }
        }
    }
}
