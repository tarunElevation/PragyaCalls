package com.pragya.calls

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext

private fun protectionNumberKey(number: String): String =
    number.filter { it.isDigit() }.takeLast(10)

@Composable
fun CallerProtectionCard(
    number: String,
    contactName: String?
) {
    val context = LocalContext.current
    val key = protectionNumberKey(number)
    val prefs = remember {
        context.getSharedPreferences(
            "pragya_protection",
            android.content.Context.MODE_PRIVATE
        )
    }
    var blocked by remember(key) {
        mutableStateOf(
            key.isNotEmpty() &&
            (prefs.getStringSet("manual_block_list", emptySet()) ?: emptySet())
                .any { protectionNumberKey(it) == key }
        )
    }
    var spam by remember(key) {
        mutableStateOf(key.isNotEmpty() && isSpam(context, number))
    }

    if (number.isBlank()) return

    val cs = MaterialTheme.colorScheme

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = cs.surface.copy(alpha = 0.96f)
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Text(
                L("🛡 Pragya Shield"),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = cs.primary
            )

            val label = when {
                spam -> "⚠ Reported as spam on this device"
                contactName != null -> "✓ Saved contact — identity not independently verified"
                else -> "❔ Unknown number — not automatically considered spam"
            }

            Text(label, fontSize = 13.sp, color = cs.onSurface)

            if (spam) {
                Text(
                    L("This number was reported locally. It is not a community-wide verification."),
                    fontSize = 11.sp,
                    color = cs.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    enabled = key.isNotEmpty(),
                    onClick = {
                        val current = (
                            prefs.getStringSet("manual_block_list", emptySet())
                                ?: emptySet()
                        ).toMutableSet()

                        if (blocked) {
                            current.removeAll {
                                protectionNumberKey(it) == key
                            }
                        } else {
                            current.add(number)
                        }

                        prefs.edit()
                            .putStringSet("manual_block_list", current)
                            .apply()

                        blocked = !blocked
                    }
                ) {
                    Text(if (blocked) "Unblock" else "Block")
                }

                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    enabled = key.isNotEmpty(),
                    onClick = {
                        toggleSpam(context, number)
                        spam = isSpam(context, number)
                    }
                ) {
                    Text(if (spam) "Remove report" else "Report spam")
                }
            }

            Text(
                if (blocked)
                    "Blocked in your personal list. Automatic call rejection is not enabled."
                else
                    "Never share OTP, UPI PIN, CVV or passwords with callers.",
                fontSize = 11.sp,
                color = cs.onSurfaceVariant
            )
        }
    }
}
