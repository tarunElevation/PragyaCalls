package com.pragya.calls

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun CallNoteBox(number: String) {
    val ctx = LocalContext.current
    val key = number.filter { it.isDigit() }.takeLast(10)
    val sp = ctx.getSharedPreferences("pragya_notes", Context.MODE_PRIVATE)
    var note by remember { mutableStateOf(sp.getString(key, "") ?: "") }
    Spacer(Modifier.height(12.dp))
    OutlinedTextField(
        value = note,
        onValueChange = { note = it; sp.edit().putString(key, it).apply() },
        label = { Text(L("\u270D Call note")) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        maxLines = 4
    )
}
