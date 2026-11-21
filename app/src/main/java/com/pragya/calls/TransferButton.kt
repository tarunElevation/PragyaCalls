package com.pragya.calls

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun TransferButton() {
    val ctx = LocalContext.current
    Button(
        onClick = {
            val i = ctx.packageManager.getLaunchIntentForPackage("com.contacttransfer.app")
            if (i != null) {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(i)
            } else {
                Toast.makeText(ctx, "TARU Transfer app install nahi hai", Toast.LENGTH_LONG).show()
            }
        },
        modifier = Modifier.fillMaxWidth().height(52.dp)
    ) {
        Text("🔁 TARU Transfer", fontSize = 16.sp)
    }
}
