package com.pragya.calls

import android.Manifest
import android.content.ContentProviderOperation
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun vcfEscape(value: String): String =
    value.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace("\n", "\\n")

private fun createContactsVcf(contacts: List<Contact>): String {
    return contacts.filter { it.id != 0L }.groupBy { it.id }.values.joinToString("\n") { rows ->
        val first = rows.first()
        buildString {
            append("BEGIN:VCARD\r\nVERSION:3.0\r\n")
            append("FN;CHARSET=UTF-8:").append(vcfEscape(first.name)).append("\r\n")
            rows.map { it.number.trim() }.filter { it.isNotBlank() }.distinct().forEach {
                append("TEL:").append(it.replace("\r", "").replace("\n", "")).append("\r\n")
            }
            append("END:VCARD")
        }
    }
}

private fun deleteContactsInBatches(context: Context, ids: Set<Long>): Int {
    var removed = 0
    ids.filter { it > 0L }.distinct().chunked(80).forEach { batch ->
        val ops = ArrayList<ContentProviderOperation>(batch.size)
        batch.forEach { id ->
            val uri = android.content.ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, id)
            ops += ContentProviderOperation.newDelete(uri).withYieldAllowed(true).build()
        }
        val results = context.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
        removed += results.count { it.count == null || (it.count ?: 0) > 0 }
    }
    return removed
}

@Composable
fun BulkContactsManagerButton(contacts: List<Contact>, onReload: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val grouped = remember(contacts) {
        contacts.filter { it.id > 0L }.groupBy { it.id }.values
            .map { it.first() }
            .sortedBy { it.name.lowercase() }
    }
    var showManager by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(emptySet<Long>()) }
    var pendingIds by remember { mutableStateOf(emptySet<Long>()) }
    var backupReady by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    val writePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) {
            Toast.makeText(context, "Contacts write permission is required.", Toast.LENGTH_LONG).show()
        } else if (pendingIds.isNotEmpty()) {
            scope.launch {
                busy = true
                val result = withContext(Dispatchers.IO) {
                    runCatching { deleteContactsInBatches(context, pendingIds) }
                }
                busy = false
                result.onSuccess { count ->
                    Toast.makeText(context, "$count contacts deleted. A VCF backup was saved.", Toast.LENGTH_LONG).show()
                    pendingIds = emptySet()
                    backupReady = false
                    selectedIds = emptySet()
                    showManager = false
                    onReload()
                }.onFailure {
                    Toast.makeText(context, "Delete failed: ${it.message ?: "unknown error"}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val saveBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/x-vcard")) { uri ->
        if (uri == null) {
            Toast.makeText(context, "Backup cancelled. No contacts were deleted.", Toast.LENGTH_LONG).show()
        } else {
            val toBackup = grouped.filter { it.id in selectedIds }
            val vcf = createContactsVcf(contacts.filter { c -> toBackup.any { it.id == c.id } })
            val saved = runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(vcf) }
                    ?: error("Could not open the backup file")
            }
            saved.onSuccess {
                pendingIds = toBackup.map { it.id }.toSet()
                backupReady = true
            }.onFailure {
                Toast.makeText(context, "Backup failed. Nothing was deleted: ${it.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    TextButton(onClick = {
        selectedIds = emptySet()
        showManager = true
    }) { Text("Manage") }

    if (showManager) {
        AlertDialog(
            onDismissRequest = { if (!busy) showManager = false },
            title = { Text("Manage contacts") },
            text = {
                Column {
                    Text("${grouped.size} saved contacts", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = grouped.isNotEmpty() && selectedIds.size == grouped.size,
                            onCheckedChange = { selectedIds = if (it) grouped.map { c -> c.id }.toSet() else emptySet() }
                        )
                        Text("Select all")
                        Spacer(Modifier.weight(1f))
                        Text("${selectedIds.size} selected", fontSize = 12.sp)
                    }
                    HorizontalDivider()
                    LazyColumn(Modifier.heightIn(max = 330.dp)) {
                        items(grouped, key = { it.id }) { contact ->
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = contact.id in selectedIds,
                                    onCheckedChange = { checked ->
                                        selectedIds = if (checked) selectedIds + contact.id else selectedIds - contact.id
                                    }
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(contact.name, maxLines = 1, fontWeight = FontWeight.Medium)
                                    Text(contact.number, maxLines = 1, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Delete करने से पहले VCF backup बनेगा। Google या अन्य synced account के contacts हटने पर बदलाव दूसरे devices पर भी sync हो सकता है।",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = selectedIds.isNotEmpty() && !busy,
                    onClick = {
                        val count = selectedIds.size
                        saveBackup.launch("PragyaCalls-Contacts-Backup.vcf")
                    }
                ) { Text(if (busy) "Working…" else "Backup & delete selected") }
            },
            dismissButton = {
                TextButton(onClick = { showManager = false }) { Text("Close") }
            }
        )
    }

    if (backupReady) {
        AlertDialog(
            onDismissRequest = { backupReady = false; pendingIds = emptySet() },
            title = { Text("Confirm contact deletion") },
            text = {
                Text(
                    "The VCF backup has been saved. Permanently remove ${pendingIds.size} selected contact(s) from this device now? If these contacts are synced, deletion may also sync to that account. Import the saved VCF to restore them."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    backupReady = false
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
                        scope.launch {
                            busy = true
                            val result = withContext(Dispatchers.IO) { runCatching { deleteContactsInBatches(context, pendingIds) } }
                            busy = false
                            result.onSuccess { count ->
                                Toast.makeText(context, "$count contacts deleted. Backup is saved.", Toast.LENGTH_LONG).show()
                                pendingIds = emptySet()
                                selectedIds = emptySet()
                                showManager = false
                                onReload()
                            }.onFailure {
                                Toast.makeText(context, "Delete failed: ${it.message}", Toast.LENGTH_LONG).show()
                            }
                        }
                    } else {
                        writePermission.launch(Manifest.permission.WRITE_CONTACTS)
                    }
                }) { Text("Delete now", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { backupReady = false; pendingIds = emptySet() }) { Text("Keep contacts") }
            }
        )
    }
}
