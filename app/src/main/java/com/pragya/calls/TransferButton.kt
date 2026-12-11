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
            try {
                val i = Intent(ctx, Class.forName("com.contacttransfer.app.MainActivity"))
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(i)
            } catch (e: Exception) {
                Toast.makeText(ctx, "Error: " + e.message, Toast.LENGTH_LONG).show()
            }
        },
        modifier = Modifier.fillMaxWidth().height(52.dp)
    ) {
        Text(L("🔁 TARU Transfer"), fontSize = 16.sp)
    }
}
