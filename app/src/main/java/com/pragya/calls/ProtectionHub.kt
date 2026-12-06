package com.pragya.calls

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private fun shieldNumberKey(raw: String): String =
    raw.filter { it.isDigit() }.takeLast(10)

@Composable
fun ProtectionHub() {
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences("pragya_protection", Context.MODE_PRIVATE)
    }

    val roleManager = remember {
        if (Build.VERSION.SDK_INT >= 29)
            context.getSystemService(RoleManager::class.java)
        else null
    }

    var screeningEnabled by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT >= 29 &&
                roleManager?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true
        )
    }

    val roleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        screeningEnabled =
            Build.VERSION.SDK_INT >= 29 &&
                roleManager?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true
    }

    LaunchedEffect(roleManager) {
        while (true) {
            screeningEnabled = Build.VERSION.SDK_INT >= 29 &&
                roleManager?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true
            delay(700)
        }
    }

    var blocked by remember {
        mutableStateOf(
            prefs.getStringSet("manual_block_list", emptySet())?.toSet()
                ?: emptySet()
        )
    }
    var input by remember { mutableStateOf("") }
    var warningNumber by remember { mutableStateOf("") }
    var info by remember { mutableStateOf<NumberInfo?>(null) }
    val ctx = androidx.compose.ui.platform.LocalContext.current

    val cs = MaterialTheme.colorScheme

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(cs.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                "Protection Center",
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold,
                color = cs.onBackground
            )
            Text(
                "Pragya Shield — call protection tools",
                color = cs.onSurfaceVariant,
                fontSize = 13.sp
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = cs.primaryContainer
                )
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "🛡 Pragya Shield",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = cs.onPrimaryContainer
                    )
                    Text(
                        "Never share OTP, UPI PIN, CVV or passwords on a call.",
                        color = cs.onPrimaryContainer
                    )
                    Text(
                        if (screeningEnabled)
                            "● Automatic Call Screening is ENABLED"
                        else
                            "○ Automatic Call Screening is OFF",
                        color = cs.onPrimaryContainer,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    val infoOpen = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
                    androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text("Automatic Call Screening", fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.weight(1f))
                        androidx.compose.material3.TextButton(onClick = { infoOpen.value = true }) { Text("\u24D8", fontSize = 22.sp) }
                    }
                    if (infoOpen.value) androidx.compose.material3.AlertDialog(
                        onDismissRequest = { infoOpen.value = false },
                        confirmButton = { androidx.compose.material3.TextButton(onClick = { infoOpen.value = false }) { Text("OK") } },
                        title = { Text("Automatic Call Screening") },
                        text = { Text("Allow PragyaCalls to check incoming calls against your personal Block List and locally reported spam numbers.") }
                    )

                    Button(
                        onClick = {
                            if (screeningEnabled) {
                                context.startActivity(
                                    Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
                                )
                            } else if (Build.VERSION.SDK_INT >= 29 &&
                                roleManager?.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) == true
                            ) {
                                roleLauncher.launch(
                                    roleManager.createRequestRoleIntent(
                                        RoleManager.ROLE_CALL_SCREENING
                                    )
                                )
                            }
                        },
                        enabled = Build.VERSION.SDK_INT >= 29 &&
                            (screeningEnabled || roleManager?.isRoleAvailable(
                                RoleManager.ROLE_CALL_SCREENING
                            ) == true),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (screeningEnabled) "Disable Call Screening"
                            else "Enable Call Screening"
                        )
                    }

                    if (Build.VERSION.SDK_INT < 29) {
                        Text(
                            "Automatic screening requires Android 10 or newer.",
                            color = cs.error,
                            fontSize = 12.sp
                        )
                    } else if (!screeningEnabled) {
                        Text(
                            "Android will ask you to approve the Call Screening role.",
                            color = cs.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Text("Check a number", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    OutlinedTextField(
                        value = warningNumber,
                        onValueChange = { warningNumber = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Phone number") }
                    )
                    Button(
                        onClick = {
                            info = lookupNumber(ctx, warningNumber)
                            },
                            modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Check number")
                    }
                    info?.let { r ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("\uD83D\uDC64 " + (r.name ?: "Unknown (not saved)"), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("\uD83D\uDCCD " + (r.place ?: "Location unknown"), fontSize = 13.sp, color = cs.onSurfaceVariant)
                            Text("\uD83D\uDCF6 " + (r.carrier?.let { "Probable: $it (may have changed)" } ?: "Carrier unknown"), fontSize = 13.sp, color = cs.onSurfaceVariant)
                            Text(
                                when {
                                    r.spam -> "\u26A0 You reported this as spam"
                                    r.warning != null -> r.warning.toString()
                                    else -> "\u2714 No warning. This does not mean it is safe."
                                },
                                fontSize = 13.sp,
                                color = if (r.spam || r.warning != null) cs.error else cs.onSurface
                            )
                            Text("Estimated from number pattern, identity not verified.", fontSize = 11.sp, color = cs.onSurfaceVariant)
                        }
                    }
            }
        }
        }

        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("My block list", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text(
                        "When Call Screening is enabled, matching numbers can be automatically rejected.",
                        color = cs.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it.take(24) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Number to block") }
                    )
                    Button(
                        onClick = {
                            val n = input.trim()
                            if (shieldNumberKey(n).length >= 7) {
                                blocked = blocked + n
                                prefs.edit()
                                    .putStringSet("manual_block_list", blocked)
                                    .apply()
                                input = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = shieldNumberKey(input).length >= 7
                    ) {
                        Text("Add to Block List")
                    }

                    if (blocked.isEmpty()) {
                        Text("No numbers saved yet.", color = cs.onSurfaceVariant)
                    }

                    blocked.sorted().forEach { n ->
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(n, modifier = Modifier.weight(1f))
                            TextButton(
                                onClick = {
                                    blocked = blocked - n
                                    prefs.edit()
                                        .putStringSet("manual_block_list", blocked)
                                        .apply()
                                }
                            ) {
                                Text("Remove")
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("How protection works", fontWeight = FontWeight.Bold)
                    Text(
                        "• Block List matches are rejected by Android Call Screening.\n" +
                            "• Numbers reported as spam on this phone are also rejected.\n" +
                            "• Other calls are allowed through.\n" +
                            "• Local reports are not shared with a community database.\n" +
                            "• Caller identity is not independently verified.",
                        color = cs.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}
