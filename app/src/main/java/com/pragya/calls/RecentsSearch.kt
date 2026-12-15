package com.pragya.calls

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

fun recentsQ(list: List<LogEntry>, q: String, contacts: List<Contact>): List<LogEntry> {
    val qn = q.trim().lowercase()
    if (qn.isEmpty()) return list
    val qd = q.filter { it.isDigit() }
    return list.filter { e ->
        val nm = (Util.matchContactName(e.number, contacts) ?: e.name).lowercase()
        nm.contains(qn) || (qd.isNotEmpty() && e.number.filter { c -> c.isDigit() }.contains(qd))
    }
}

@Composable
fun RecentsSearchBox(q: String, onChange: (String) -> Unit) {
    val s = MaterialTheme.colorScheme
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).height(44.dp)
            .border(1.dp, s.outline, RoundedCornerShape(22.dp)).padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        if (q.isEmpty()) Text(L("Search name or number"), fontSize = 14.sp, color = s.onSurfaceVariant)
        BasicTextField(
            value = q,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(fontSize = 14.sp, color = s.onSurface),
            cursorBrush = SolidColor(s.primary),
            modifier = Modifier.fillMaxWidth().padding(end = 36.dp)
        )
        Box(Modifier.align(Alignment.CenterEnd)) { SearchMic { onChange(it) } }
    }
}
