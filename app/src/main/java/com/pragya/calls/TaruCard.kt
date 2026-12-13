package com.pragya.calls

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private fun goTaru(ctx: Context, feature: String) {
    try {
        val i = Intent(ctx, Class.forName("com.contacttransfer.app.MainActivity"))
        i.putExtra("feature", feature)
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(i)
    } catch (e: Exception) {
        Toast.makeText(ctx, "Error: " + e.message, Toast.LENGTH_LONG).show()
    }
}

@Composable
private fun TaruTile(icon: ImageVector, color: Color, label: String, mod: Modifier, onClick: () -> Unit) {
    Column(mod.clickable { onClick() }.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(46.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(label, fontSize = 11.sp, maxLines = 1, softWrap = false, textAlign = TextAlign.Center, color = Color.White)
    }
}

@Composable
fun TaruTransferCard() {
    val ctx = LocalContext.current
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFF0F766E), Color(0xFF1B1464))))
            .padding(16.dp)
    ) {
        Row(Modifier.clickable { goTaru(ctx, "home") }, verticalAlignment = Alignment.CenterVertically) {
            Text("\uD83D\uDD01", fontSize = 26.sp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("TARU Transfer", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text(L("Move contacts and files fast"), fontSize = 12.sp, color = Color(0xFFCFCFE8))
            }
            Text("\u203A", fontSize = 26.sp, color = Color.White)
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            TaruTile(Icons.Filled.CheckCircle, Color(0xFF34C759), "Select", Modifier.weight(1f)) { goTaru(ctx, "select_share") }
            TaruTile(Icons.Filled.Share, Color(0xFFFF9500), "Share all", Modifier.weight(1f)) { goTaru(ctx, "share_all") }
            TaruTile(Icons.Filled.Save, Color(0xFF0A84FF), "Save", Modifier.weight(1f)) { goTaru(ctx, "save_vcf") }
            TaruTile(Icons.Filled.Download, Color(0xFFAF52DE), "Import", Modifier.weight(1f)) { goTaru(ctx, "import_vcf") }
            TaruTile(Icons.Filled.Folder, Color(0xFFFF3B30), "Files", Modifier.weight(1f)) { goTaru(ctx, "send_files") }
        }
    }
}
