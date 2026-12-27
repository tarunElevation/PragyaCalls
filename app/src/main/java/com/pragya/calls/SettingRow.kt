package com.pragya.calls

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import androidx.compose.foundation.shape.RoundedCornerShape

@Composable
fun SettingSection(title: String) {
    Text(
        L(title), fontSize = 14.sp, fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 4.dp)
    )
}

@Composable
fun SettingRow(
    icon: ImageVector, color: Color, title: String, sub: String = "",
    checked: Boolean? = null, onCheck: ((Boolean) -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    val s = MaterialTheme.colorScheme
    val click = onClick ?: if (checked != null && onCheck != null) ({ onCheck(!checked) }) else null
    Row(
        Modifier.fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(s.surfaceVariant)
            .then(if (click != null) Modifier.clickable { click() } else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(s.primary.copy(alpha = 0.19f)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, tint = s.primary, modifier = Modifier.size(22.dp)) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(L(title), fontSize = 16.sp, color = s.onBackground)
            if (sub.isNotEmpty()) Text(L(sub), fontSize = 12.sp, color = s.onSurfaceVariant)
        }
        if (checked != null && onCheck != null) {
            Switch(checked = checked, onCheckedChange = onCheck)
        } else if (onClick != null) {
            Text("›", fontSize = 24.sp, color = s.onSurfaceVariant)
        }
    }
}
