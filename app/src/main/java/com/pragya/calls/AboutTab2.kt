package com.pragya.calls

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private fun launchTaru(ctx: Context, feature: String) {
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
private fun TaruFeature(icon: String, label: String, mod: Modifier, onClick: () -> Unit) {
    val s = MaterialTheme.colorScheme
    Column(
        mod.clip(RoundedCornerShape(14.dp)).background(s.surfaceVariant).clickable { onClick() }
            .padding(vertical = 10.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(icon, fontSize = 22.sp)
        Spacer(Modifier.height(4.dp))
        Text(
            label, fontSize = 10.sp, lineHeight = 12.sp, textAlign = TextAlign.Center,
            color = s.onSurfaceVariant, maxLines = 2
        )
    }
}

@Composable
fun AboutTab(isDefault: Boolean, onSetDefault: () -> Unit) {
    val s = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val ver = remember {
        try {
            ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: ""
        } catch (e: Exception) {
            ""
        }
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(12.dp))
        Avatar("P", 96.dp)
        Spacer(Modifier.height(8.dp))
        Text(L("PragyaCalls"), fontSize = 30.sp, fontWeight = FontWeight.Bold, color = s.onBackground)
        Text(L("Version") + " $ver", fontSize = 14.sp, color = s.onSurfaceVariant)
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { launchTaru(ctx, "home") }, shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth().height(56.dp)
        ) { Text(L("🔁 TARU Transfer"), fontSize = 16.sp) }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TaruFeature("✅", "Select & Share", Modifier.weight(1f)) { launchTaru(ctx, "select_share") }
            TaruFeature("🚀", "Share All", Modifier.weight(1f)) { launchTaru(ctx, "share_all") }
            TaruFeature("💾", "Save VCF", Modifier.weight(1f)) { launchTaru(ctx, "save_vcf") }
            TaruFeature("📥", "Import VCF", Modifier.weight(1f)) { launchTaru(ctx, "import_vcf") }
            TaruFeature("📁", "Send Files", Modifier.weight(1f)) { launchTaru(ctx, "send_files") }
        }
        Spacer(Modifier.height(20.dp))
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(s.surfaceVariant).padding(18.dp)
        ) {
            Text(
                L("📞 Call screen with Accept / Decline\n🕘 Recents with filters\n👤 Contacts with search\n🔢 Keypad with DTMF\n🎤 Mute · 🔊 Speaker · ⏸ Hold"),
                color = s.onSurfaceVariant,
                fontSize = 15.sp,
                lineHeight = 26.sp
            )
        }
        Spacer(Modifier.height(16.dp))
        if (isDefault) {
            Text(L("✅ Default dialer"), color = s.primary, fontSize = 15.sp)
        } else {
            Text(
                L("Set as default dialer"),
                color = s.primary,
                fontSize = 15.sp,
                modifier = Modifier.clickable { onSetDefault() }.padding(8.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { ctx.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://t.me/+ZTPKdvtRXy44MzNl")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(28.dp), colors = ButtonDefaults.buttonColors(containerColor = androidx.compose.ui.graphics.Color(0xFF229ED9), contentColor = androidx.compose.ui.graphics.Color.White)
        ) { Text(L("✈ JOIN TELEGRAM"), fontSize = 16.sp, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(16.dp))
        PragyaPhotoCard()
        LanguageCard()
        YoutubeHelpCard()
        Spacer(Modifier.height(16.dp))
        NativeAdCard()
        Spacer(Modifier.height(24.dp))
        UssdCodesCard()
        Spacer(Modifier.height(12.dp))
        AutoRecordSwitch()
        Spacer(Modifier.height(12.dp))
        AnnounceSwitch()
        Spacer(Modifier.height(12.dp))
        LocationSwitch()
        Spacer(Modifier.height(16.dp))
        Text(
            L("Created by T@run Chauhan"), fontSize = 16.sp,
            fontWeight = FontWeight.Medium, color = s.onBackground
        )
    }
}
// ENDC
