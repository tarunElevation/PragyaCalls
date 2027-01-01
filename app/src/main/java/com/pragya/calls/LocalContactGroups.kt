package com.pragya.calls

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast

@Composable
fun LocalContactGroupsButton(contacts: List<Contact>) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("pragya_contact_groups", Context.MODE_PRIVATE) }
    val valid = remember(contacts) { contacts.filter { it.id > 0L }.distinctBy { it.id } }
    var open by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(emptySet<Long>()) }
    var refresh by remember { mutableIntStateOf(0) }
    val groups = remember(refresh) {
        prefs.all.keys.filter { it.startsWith("group:") }.map { it.removePrefix("group:") }.sorted()
    }
    TextButton(onClick = { selected = emptySet(); open = true }) { Text("Groups") }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text("Contact groups") },
            text = {
                Column {
                    Text("Create a local group and select the contacts to add. These labels stay on this device.")
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Group name") }, singleLine = true)
                    if (groups.isNotEmpty()) {
                        Text("Existing groups", fontSize = 12.sp)
                        groups.forEach { group ->
                            val members = prefs.getStringSet("group:" + group, emptySet())?.size ?: 0
                            TextButton(onClick = {
                                val ids = prefs.getStringSet("group:" + group, emptySet()) ?: emptySet()
                                selected = ids.mapNotNull { it.toLongOrNull() }.toSet()
                                name = group
                            }) { Text(group + " · " + members + " contacts") }
                        }
                    }
                    LazyColumn(Modifier.heightIn(max = 260.dp)) {
                        items(valid, key = { it.id }) { contact ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                Checkbox(checked = contact.id in selected, onCheckedChange = {
                                    selected = if (it) selected + contact.id else selected - contact.id
                                })
                                Column {
                                    Text(contact.name, maxLines = 1)
                                    Text(contact.number, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = name.trim().isNotEmpty() && selected.isNotEmpty(), onClick = {
                    val safeName = name.trim().take(40)
                    prefs.edit().putStringSet("group:" + safeName, selected.map { it.toString() }.toSet()).apply()
                    refresh++
                    open = false
                    Toast.makeText(context, "Saved group: " + safeName, Toast.LENGTH_SHORT).show()
                }) { Text("Save group") }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Close") } }
        )
    }
}
