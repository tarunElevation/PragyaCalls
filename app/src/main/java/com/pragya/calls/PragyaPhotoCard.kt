package com.pragya.calls

import android.net.Uri
import android.content.ContextWrapper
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

    var verificationId by remember { mutableStateOf("") }
    var otp by remember { mutableStateOf("") }
    var authError by remember { mutableStateOf("") }

    fun hostActivity(): android.app.Activity? {
        var c: android.content.Context? = ctx
        while (c is android.content.ContextWrapper) {
            if (c is android.app.Activity) return c
            c = c.baseContext
        }
        return c as? android.app.Activity
    }

    fun requestPhoneCode() {
        val activity = hostActivity()
        if (activity == null) {
            authError = "Could not access this screen."
            return
        }
        waiting = true
        authError = ""
        PhoneVerification.start(activity, number,
            onCodeSent = { id -> verificationId = id; waiting = false },
            onVerified = {
                verified = MyPhoto.verifiedNum(ctx)
                waiting = false
                verificationId = ""
                otp = ""
            },
            onError = { error -> authError = error; waiting = false }
        )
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
        Modifier.fillMaxWidth().padding(vertical = 4.dp)
    ) {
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
                onClick = { requestPhoneCode() },
                enabled = !waiting && MyPhoto.num10(number).length == 10,
                modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp)
            ) { Text(if (waiting) L("Waiting for SMS…") else L("Verify my number"), fontWeight = FontWeight.Bold) }
        } else {
            if (verificationId.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = otp,
                        onValueChange = { otp = it.filter(Char::isDigit).take(6) },
                        label = { Text(L("6-digit verification code")) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            waiting = true
                            PhoneVerification.verify(ctx, verificationId, otp, number,
                                onVerified = {
                                    verified = MyPhoto.verifiedNum(ctx)
                                    waiting = false
                                    verificationId = ""
                                    otp = ""
                                },
                                onError = { error -> authError = error; waiting = false }
                            )
                        },
                        enabled = !waiting && otp.length == 6,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (waiting) L("Verifying…") else L("Verify OTP")) }
                    TextButton(onClick = { requestPhoneCode() }, enabled = !waiting) {
                        Text(L("Resend OTP"))
                    }
                }
                if (authError.isNotEmpty()) Text(authError, color = s.error)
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
