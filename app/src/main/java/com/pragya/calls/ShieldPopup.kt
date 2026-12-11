package com.pragya.calls

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
fun ShieldPopup(
    number: String,
    contactName: String?,
    modifier: Modifier = Modifier,
    onBlocked: () -> Unit = {}
) {
    val ctx = LocalContext.current
    val key = number.filter { it.isDigit() }.takeLast(10)
    var visible by remember(key) { mutableStateOf(true) }
    var tick by remember(key) { mutableStateOf(0) }
    val spam = remember(key, tick) { isSpam(ctx, number) }
    val warn = callWarning(number)
    val community = remember(key) { try { CommunitySpam.count(ctx, number) ?: 0 } catch (e: Exception) { 0 } }
    val local = number.removePrefix("+91").removePrefix("0")
    val telemarketing = contactName == null && local.startsWith("140")
    val suspicious = spam || warn != null || telemarketing || community >= 3

    LaunchedEffect(key, suspicious) {
        visible = true
        if (!suspicious) {
            delay(5000)
            visible = false
        }
    }

    val dark = Color(0xFF1B1B1B)
    AnimatedVisibility(
        visible = visible && key.isNotEmpty(),
        modifier = modifier,
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut()
    ) {
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (suspicious) Color(0xFFFFEBEE) else Color(0xFFE8F5E9)
            ),
            elevation = CardDefaults.cardElevation(8.dp)
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(L("\uD83D\uDEE1 Pragya Shield"), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2E7D5B))
                if (suspicious) {
                    Text(L("\u26A0 This number may be spam"), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFFC62828))
                    val reason = warn ?: if (spam) "You reported this number as spam before" else "Numbers starting with 140 are usually telemarketing calls"
                    Text(reason, fontSize = 13.sp, color = dark)
                    if (community >= 1) Text("\uD83D\uDC65 $community " + L("community reports"), fontSize = 12.sp, color = dark)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val prefs = ctx.getSharedPreferences("pragya_protection", android.content.Context.MODE_PRIVATE)
                                val cur = (prefs.getStringSet("manual_block_list", emptySet()) ?: emptySet()).toMutableSet()
                                if (cur.none { it.filter { c -> c.isDigit() }.takeLast(10) == key }) cur.add(number)
                                prefs.edit().putStringSet("manual_block_list", cur).apply()
                                if (!isSpam(ctx, number)) toggleSpam(ctx, number)
                                tick++
                                visible = false
                                onBlocked()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE5484D))
                        ) { Text(L("Block"), color = Color.White) }
                        OutlinedButton(onClick = { visible = false }) { Text(L("Ignore"), color = dark) }
                    }
                } else {
                    Text(
                        if (contactName != null) "\u2713 Saved contact — identity not independently verified"
                        else "\u2754 Unknown number — no spam signs found",
                        fontSize = 13.sp, color = dark
                    )
                    Text(L("Never share OTP, UPI PIN, CVV or password with anyone."), fontSize = 11.sp, color = Color(0xFF555555))
                }
            }
        }
    }
}
