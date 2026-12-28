package com.pragya.calls

import android.net.Uri
import android.content.ContextWrapper
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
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
    var displayName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var shareName by remember { mutableStateOf(false) }
    var shareEmail by remember { mutableStateOf(false) }
    var sharePhoto by remember { mutableStateOf(false) }
    var profileLoaded by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(verified) {
        if (verified.length == 10 && !profileLoaded) {
            val p = withContext(Dispatchers.IO) { MyPhoto.loadCallerProfile(ctx, verified) }
            displayName = p?.name ?: ""
            email = p?.email ?: ""
            shareName = p?.name != null
            shareEmail = p?.email != null
            sharePhoto = p?.photoShared == true
            profileLoaded = true
        }
    }

    fun hostActivity(): android.app.Activity? {
        var c: android.content.Context? = ctx
        while (c is ContextWrapper) {
            if (c is android.app.Activity) return c
            c = c.baseContext
        }
        return c as? android.app.Activity
    }
    fun requestPhoneCode() {
        val activity = hostActivity()
        if (activity == null) { authError = "Could not access this screen."; return }
        waiting = true; authError = ""
        PhoneVerification.start(activity, number,
            onCodeSent = { id -> verificationId = id; waiting = false },
            onVerified = { verified = MyPhoto.verifiedNum(ctx); waiting = false; verificationId = ""; otp = ""; profileLoaded = false },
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

    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Remove shared caller profile?") },
        text = { Text("This deletes the caller profile stored for your verified number from PragyaCalls. It does not delete your phone contacts or call history.") },
        confirmButton = {
            TextButton(onClick = {
                confirmDelete = false
                scope.launch {
                    busy = true
                    val ok = withContext(Dispatchers.IO) { MyPhoto.deleteCallerProfile(ctx) }
                    busy = false
                    if (ok) {
                        uploaded = false
                        displayName = ""
                        email = ""
                        shareName = false
                        shareEmail = false
                        sharePhoto = false
                        profileLoaded = true
                    }
                    Toast.makeText(ctx, if (ok) "Shared caller profile deleted" else "Could not delete profile. Check verification and internet.", Toast.LENGTH_LONG).show()
                }
            }) { Text("Delete profile", color = s.error) }
        },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
    )
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        val isVer = verified.isNotEmpty() && verified == MyPhoto.num10(number)
        Card(
            modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF191923))
        ) {
            Column(Modifier.fillMaxWidth().padding(18.dp)) {
                Text("PRAGYA CALLER PROFILE", color = Color(0xFFB9A8FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(7.dp))
                Text("Your identity. Your choice.", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text("Verify your number, then choose exactly which details callers can see.", color = Color(0xFFB9B7C5), fontSize = 12.sp)
                Spacer(Modifier.height(10.dp))
                Surface(color = if (isVer) Color(0xFF173A31) else Color(0xFF3A3020), shape = RoundedCornerShape(50)) {
                    Text(if (isVer) "✓ NUMBER VERIFIED" else "NUMBER NOT VERIFIED",
                        color = if (isVer) Color(0xFF8FE0B5) else Color(0xFFFFD18A),
                        fontSize = 10.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                }
            }
        }
        if (!isVer) {
            OutlinedTextField(number, { number = it; waiting = false }, label = { Text(L("Your mobile number")) },
                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Button(onClick = { requestPhoneCode() }, enabled = !waiting && MyPhoto.num10(number).length == 10,
                modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp)) {
                Text(if (waiting) L("Waiting for SMS…") else L("Verify my number"), fontWeight = FontWeight.Bold)
            }
            if (verificationId.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(otp, { otp = it.filter(Char::isDigit).take(6) }, label = { Text(L("6-digit verification code")) },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                Button(onClick = {
                    waiting = true
                    PhoneVerification.verify(ctx, verificationId, otp, number,
                        onVerified = { verified = MyPhoto.verifiedNum(ctx); waiting = false; verificationId = ""; otp = ""; profileLoaded = false },
                        onError = { error -> authError = error; waiting = false })
                }, enabled = !waiting && otp.length == 6, modifier = Modifier.fillMaxWidth()) {
                    Text(if (waiting) L("Verifying…") else L("Verify OTP"))
                }
                TextButton(onClick = { requestPhoneCode() }, enabled = !waiting) { Text(L("Resend OTP")) }
            }
        } else {
            Text("✓ $verified", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = s.onSurface)
            Spacer(Modifier.height(10.dp))
            Text("Your verified caller profile", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            OutlinedTextField(displayName, { displayName = it.take(60) }, label = { Text("Real name") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Share my name with PragyaCalls users", modifier = Modifier.weight(1f))
                Switch(shareName, { shareName = it })
            }
            OutlinedTextField(email, { email = it.take(120) }, label = { Text("Email address") },
                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Share my email with callers", modifier = Modifier.weight(1f))
                Switch(shareEmail, { shareEmail = it })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Share my profile photo with callers", modifier = Modifier.weight(1f))
                Switch(sharePhoto, { sharePhoto = it })
            }
            Text("Only details you choose to share will appear for your verified number. You can turn sharing off or remove your photo.", fontSize = 12.sp, color = s.onSurfaceVariant)
            Button(onClick = {
                scope.launch {
                    busy = true
                    val ok = withContext(Dispatchers.IO) { MyPhoto.saveCallerProfile(ctx, displayName, email, shareName, shareEmail, sharePhoto) }
                    busy = false
                    Toast.makeText(ctx, if (ok) "Caller profile saved" else "Could not save. Check name, email and internet.", Toast.LENGTH_LONG).show()
                }
            }, enabled = !busy && (!shareName || displayName.trim().length >= 2) &&
                (!shareEmail || android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()),
                modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Text(if (busy) "Saving…" else "Save caller profile")
            }
            Spacer(Modifier.height(8.dp))
            Button(onClick = { if (sharePhoto) picker.launch("image/*") else Toast.makeText(ctx, "First allow profile photo sharing above.", Toast.LENGTH_SHORT).show() },
                enabled = !busy && sharePhoto, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp)) {
                Text(if (busy) L("Saving…") else L("Choose profile photo"), fontWeight = FontWeight.Bold)
            }
            if (uploaded) TextButton(onClick = {
                scope.launch { busy = true; val ok = withContext(Dispatchers.IO) { MyPhoto.remove(ctx) }; busy = false; if (ok) uploaded = false }
            }, modifier = Modifier.fillMaxWidth()) { Text(L("Remove my photo"), fontWeight = FontWeight.Bold) }
            TextButton(onClick = { confirmDelete = true }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text("Delete shared caller profile", color = s.error, fontWeight = FontWeight.Bold)
            }
        }
        if (authError.isNotEmpty()) Text(authError, color = s.error)
    }
}
