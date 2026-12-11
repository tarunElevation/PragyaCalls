package com.pragya.calls

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val USSD_LIST = listOf(
    "*99#" to "CHECK BANK BALANCE, SEND MONEY (UPI WITHOUT INTERNET)",
    "*#06#" to "SHOW YOUR PHONE IMEI NUMBER",
    "*#21#" to "CHECK IF YOUR CALLS ARE BEING FORWARDED",
    "##002#" to "CANCEL ALL CALL FORWARDING",
    "*333#" to "JIO: CHECK BALANCE",
    "*1#" to "JIO: SHOW YOUR OWN NUMBER",
    "*282#" to "AIRTEL: SHOW YOUR OWN NUMBER",
    "*123#" to "BSNL: CHECK BALANCE",
    "*124#" to "BSNL: CHECK DATA BALANCE"
)

@Composable
fun UssdCodesCard() {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    Card(shape = RoundedCornerShape(28.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Dialpad, contentDescription = null, tint = cs.primary)
                Spacer(Modifier.width(10.dp))
                Text(L("Useful USSD codes (India)"), fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
            Text(
                L("Tap a code to open the dialer. You press call yourself."),
                fontSize = 12.sp, color = cs.onSurfaceVariant
            )
            USSD_LIST.forEach { (code, use) ->
                Row(
                    Modifier.fillMaxWidth().clickable {
                        try {
                            ctx.startActivity(
                                Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(code)))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        } catch (e: Exception) { }
                    }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        code, fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold, fontSize = 15.sp,
                        color = cs.primary, modifier = Modifier.width(78.dp)
                    )
                    Text(use, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.weight(1f))
                }
            }
            Text(
                L("Never dial a code that a stranger tells you on a call. Some codes forward your calls to them."),
                fontSize = 12.sp, color = cs.error
            )
            Text(
                L("Not every bank or operator supports every code, and codes can change. If one fails, use your operator's app."),
                fontSize = 11.sp, color = cs.onSurfaceVariant
            )
        }
    }
}
