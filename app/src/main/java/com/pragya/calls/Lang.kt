package com.pragya.calls

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

object Lang {
    val hi = mutableStateOf(Locale.getDefault().language == "hi")
    val mode = mutableStateOf("auto")
    private fun sp(c: Context) = c.getSharedPreferences("pm_lang", Context.MODE_PRIVATE)
    fun init(c: Context) {
        mode.value = sp(c).getString("lang", "auto") ?: "auto"
        refresh()
    }
    fun set(c: Context, m: String) {
        sp(c).edit().putString("lang", m).apply()
        mode.value = m
        refresh()
    }
    private fun refresh() {
        hi.value = when (mode.value) {
            "hi" -> true
            "en" -> false
            else -> Locale.getDefault().language == "hi"
        }
    }
}

fun L(en: String): String = if (Lang.hi.value) (HI_TEXT[en] ?: en) else en

@Composable
fun LanguageCard() {
    val ctx = LocalContext.current
    val s = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(vertical = 8.dp)
            .clip(RoundedCornerShape(20.dp)).background(s.surfaceVariant).padding(16.dp)
    ) {
        Text(L("App language"), fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = s.onSurface)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("auto" to L("Phone language"), "en" to "English", "hi" to "हिंदी").forEach { (k, label) ->
                val on = Lang.mode.value == k
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                        .background(if (on) s.primary else s.surface)
                        .clickable { Lang.set(ctx, k) }.padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (on) s.onPrimary else s.onSurface)
                }
            }
        }
    }
}
