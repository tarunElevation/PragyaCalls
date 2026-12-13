package com.pragya.calls

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val USSD_TABS = listOf(
    "All" to listOf("*99#", "*#06#", "*#21#", "##002#", "*333#", "*1#", "*282#", "*123#", "*124#"),
    "Phone" to listOf("*#06#", "*#21#", "##002#"),
    "Bank" to listOf("*99#"),
    "Jio" to listOf("*333#", "*1#"),
    "Airtel" to listOf("*282#"),
    "BSNL" to listOf("*123#", "*124#")
)
private val USSD_USE = mapOf(
    "*99#" to "Bank balance, send money (UPI without internet)",
    "*#06#" to "Show your phone IMEI number",
    "*#21#" to "Check if calls are being forwarded",
    "##002#" to "Cancel all call forwarding",
    "*333#" to "Jio: check balance",
    "*1#" to "Jio: show your own number",
    "*282#" to "Airtel: show your own number",
    "*123#" to "BSNL: check balance",
    "*124#" to "BSNL: check data balance"
)

@Composable
fun UssdScreen(onBack: () -> Unit) {
    BackHandler { onBack() }
    val s = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    var tab by remember { mutableStateOf(0) }
    Column(Modifier.fillMaxSize().background(s.background).statusBarsPadding()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("\u2190", fontSize = 26.sp, color = s.onBackground,
                modifier = Modifier.clickable { onBack() }.padding(8.dp))
            Spacer(Modifier.width(8.dp))
            Text("\uD83D\uDCDE " + L("USSD codes"), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = s.onBackground)
        }
        Row(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            USSD_TABS.forEachIndexed { i, (name, _) ->
                FilterChip(selected = tab == i, onClick = { tab = i }, label = { Text(L(name), maxLines = 1, softWrap = false) })
            }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            USSD_TABS[tab].second.forEach { code ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(s.surfaceVariant)
                        .clickable {
                            try {
                                ctx.startActivity(
                                    Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(code)))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            } catch (e: Exception) { }
                        }.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(code, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold,
                        fontSize = 20.sp, color = s.primary, modifier = Modifier.width(96.dp))
                    Text(L(USSD_USE[code] ?: ""), fontSize = 13.sp, color = s.onSurface, modifier = Modifier.weight(1f))
                }
            }
            Text(
                "\u26A0\uFE0F " + L("Never dial a code a stranger gives you."),
                fontSize = 13.sp, color = s.error, modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}
