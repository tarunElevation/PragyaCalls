package com.pragya.calls

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
private fun Opt(selected: Boolean, label: String, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(label, fontSize = 12.sp) })
}

@Composable
fun MessageSettingsDialog(onClose: () -> Unit) {
    val ctx = LocalContext.current
    var popup by remember { mutableStateOf(MsgPrefs.otpPopup(ctx)) }
    var pmin by remember { mutableStateOf(MsgPrefs.otpPopupMin(ctx)) }
    var keep by remember { mutableStateOf(MsgPrefs.otpKeepMin(ctx)) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(L("⚙️ Message settings"), fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(L("🔐 OTP popup"), Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Switch(checked = popup, onCheckedChange = { popup = it; MsgPrefs.setOtpPopup(ctx, it) })
                }
                if (popup) {
                    Text(L("Popup stays for"), fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1 to "1 min", 2 to "2 min", 5 to "5 min").forEach { (v, l) ->
                            Opt(pmin == v, l) { pmin = v; MsgPrefs.setOtpPopupMin(ctx, v) }
                        }
                    }
                }
                Text(L("🗑️ Auto-hide old OTPs"), fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to "Never", 60 to "1 hr", 1440 to "1 day", 10080 to "7 days").forEach { (v, l) ->
                        Opt(keep == v, l) { keep = v; MsgPrefs.setOtpKeepMin(ctx, v) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(L("DONE")) } }
    )
}
