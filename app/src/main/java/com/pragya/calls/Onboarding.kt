package com.pragya.calls

import android.app.Activity
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.android.gms.auth.api.credentials.Credential
import com.google.android.gms.auth.api.credentials.CredentialPickerConfig
import com.google.android.gms.auth.api.credentials.Credentials
import com.google.android.gms.auth.api.credentials.HintRequest

object Profile {
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("profile", 0)
    fun isDone(c: Context) = prefs(c).getBoolean("done", false)
    fun name(c: Context) = prefs(c).getString("name", "") ?: ""
    fun email(c: Context) = prefs(c).getString("email", "") ?: ""
    fun phone(c: Context) = prefs(c).getString("phone", "") ?: ""
    fun savePhone(c: Context, phone: String) {
        prefs(c).edit().putString("phone", phone).apply()
    }
    fun save(c: Context, name: String, email: String) {
        prefs(c).edit()
            .putString("name", name)
            .putString("email", email)
            .putBoolean("done", true)
            .putLong("time", System.currentTimeMillis())
            .apply()
    }
}

@Composable
private fun FeatureRow(text: String, color: Color) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(L("\u2714"), fontSize = 16.sp, fontWeight = FontWeight.Black, color = color)
        Spacer(Modifier.width(10.dp))
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun OnboardingGate() {
    val ctx = LocalContext.current
    var done by remember { mutableStateOf(Profile.isDone(ctx)) }
    if (done) return

    val s = MaterialTheme.colorScheme
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf("email") }
    var emailPicked by remember { mutableStateOf(false) }
    var agree by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var asked by rememberSaveable { mutableStateOf(false) }
    var phoneAsked by rememberSaveable { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        val data = r.data
        if (r.resultCode == Activity.RESULT_OK && data != null) {
            @Suppress("DEPRECATION")
            val cred = data.getParcelableExtra<Credential>(Credential.EXTRA_KEY)
            if (mode == "phone") {
                cred?.id?.let { phone = it }
            } else {
                cred?.id?.let { email = it; error = ""; emailPicked = true }
                cred?.name?.let { if (name.isBlank()) name = it }
            }
        }
    }

    fun pick(m: String) {
        mode = m
        try {
            val b = HintRequest.Builder()
                .setHintPickerConfig(CredentialPickerConfig.Builder().setShowCancelButton(true).build())
            if (m == "phone") b.setPhoneNumberIdentifierSupported(true) else b.setEmailAddressIdentifierSupported(true)
            val pi = Credentials.getClient(ctx).getHintPickerIntent(b.build())
            launcher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
        } catch (e: Exception) { }
    }

    LaunchedEffect(Unit) {
        if (!asked) { asked = true; pick("email") }
    }
    LaunchedEffect(emailPicked) {
        if (emailPicked && phone.isBlank() && !phoneAsked) { phoneAsked = true; pick("phone") }
    }

    Dialog(
        onDismissRequest = { },
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false, usePlatformDefaultWidth = false)
    ) {
        Surface(Modifier.fillMaxSize(), color = s.background) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
                Spacer(Modifier.height(24.dp))
                Text(L("Welcome to Pragya Calls"), fontSize = 26.sp, fontWeight = FontWeight.Black, color = s.onBackground)
                Spacer(Modifier.height(6.dp))
                Text(L("Set up your profile to get started"), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = s.onSurfaceVariant)
                Spacer(Modifier.height(20.dp))

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = "" },
                    label = { Text(L("Enter your name"), fontWeight = FontWeight.Black) },
                    textStyle = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Black),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it; error = "" },
                    label = { Text(L("Enter your email ID"), fontWeight = FontWeight.Black) },
                    textStyle = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Black),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(onClick = { pick("email") }) {
                    Text(L("Pick email from this phone"), fontWeight = FontWeight.Black)
                }
                Spacer(Modifier.height(4.dp))
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(L("Enter your mobile number"), fontWeight = FontWeight.Black) },
                    textStyle = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Black),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(onClick = { pick("phone") }) {
                    Text(L("Pick my number from this phone"), fontWeight = FontWeight.Black)
                }

                Spacer(Modifier.height(8.dp))
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(s.surfaceVariant).padding(14.dp)) {
                    Text(L("Free for you"), fontSize = 16.sp, fontWeight = FontWeight.Black, color = s.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    FeatureRow("Spam call warning", Color(0xFF2EB67D))
                    FeatureRow("Caller name from your contacts", Color(0xFF2EB67D))
                    FeatureRow("Call recording where supported", Color(0xFF2EB67D))
                    FeatureRow("Call summary after calls", Color(0xFF2EB67D))
                }

                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = agree, onCheckedChange = { agree = it; error = "" })
                    Text(L("I agree to save my name and email on this phone"), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }

                if (error.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(error, fontSize = 13.sp, fontWeight = FontWeight.Black, color = s.error)
                }

                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = {
                        val em = email.trim()
                        val nm = name.trim()
                        if (nm.isEmpty()) error = "Enter your name"
                        else if (!android.util.Patterns.EMAIL_ADDRESS.matcher(em).matches()) error = "Enter a valid email ID"
                        else if (!agree) error = "Tick the box to continue"
                        else {
                            Profile.save(ctx, nm, em)
                            Profile.savePhone(ctx, phone.trim())
                            done = true
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(16.dp)
                ) { Text(L("Continue"), fontSize = 18.sp, fontWeight = FontWeight.Black) }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
