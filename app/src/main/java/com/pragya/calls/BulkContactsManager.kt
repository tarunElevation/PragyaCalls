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

private fun createContactsVcf(context: Context, contacts: List<Contact>): String {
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


private fun duplicateContactGroups(contacts: List<Contact>): List<List<Contact>> {
    return contacts.filter { it.id > 0L && it.number.isNotBlank() }
        .groupBy { it.number.filter(Char::isDigit).takeLast(10) }
        .filter { (key, rows) -> key.length >= 7 && rows.map { it.id }.distinct().size > 1 }
        .values.map { rows -> rows.distinctBy { it.id } }
}

private fun linkDuplicateContacts(context: Context, group: List<Contact>): Int {
    val ids = group.map { it.id }.filter { it > 0L }.distinct()
    if (ids.size < 2) return 0
    fun rawIds(contactId: Long): List<Long> {
        val out = mutableListOf<Long>()
        context.contentResolver.query(
            ContactsContract.RawContacts.CONTENT_URI,
            arrayOf(ContactsContract.RawContacts._ID),
            ContactsContract.RawContacts.CONTACT_ID + " = ?",
            arrayOf(contactId.toString()),
            null
        )?.use { cursor -> while (cursor.moveToNext()) out += cursor.getLong(0) }
        return out
    }
    val raw = ids.flatMap(::rawIds).distinct()
    if (raw.size < 2) return 0
    val anchor = raw.first()
    val ops = ArrayList<ContentProviderOperation>()
    raw.drop(1).forEach { other ->
        ops.add(
            ContentProviderOperation.newInsert(ContactsContract.AggregationExceptions.CONTENT_URI)
                .withValue(ContactsContract.AggregationExceptions.TYPE, ContactsContract.AggregationExceptions.TYPE_KEEP_TOGETHER)
                .withValue(ContactsContract.AggregationExceptions.RAW_CONTACT_ID1, anchor)
                .withValue(ContactsContract.AggregationExceptions.RAW_CONTACT_ID2, other)
                .build()
        )
    }
    context.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
    return ids.size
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
    var backupOnly by remember { mutableStateOf(false) }
    var showDuplicates by remember { mutableStateOf(false) }
    val duplicates = remember(grouped) { duplicateContactGroups(grouped) }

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
            val vcf = createContactsVcf(context, contacts.filter { c -> toBackup.any { it.id == c.id } })
            val saved = runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(vcf) }
                    ?: error("Could not open the backup file")
            }
            saved.onSuccess {
                if (backupOnly) {
                    backupOnly = false
                    Toast.makeText(context, "Contact backup exported successfully.", Toast.LENGTH_LONG).show()
                } else {
                    pendingIds = toBackup.map { it.id }.toSet()
                    backupReady = true
                }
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
                        backupOnly = false
                        saveBackup.launch("PragyaCalls-Contacts-Backup.vcf")
                    }
                ) { Text(if (busy) "Working…" else "Backup & delete selected") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { showDuplicates = true }) { Text("Find duplicates") }
                    TextButton(
                        enabled = grouped.isNotEmpty(),
                        onClick = {
                            selectedIds = grouped.map { it.id }.toSet()
                            backupOnly = true
                            saveBackup.launch("PragyaCalls-Contacts-Backup.vcf")
                        }
                    ) { Text("Export all") }
                    TextButton(onClick = { showManager = false }) { Text("Close") }
                }
            }
        )
    }

    if (showDuplicates) {
        AlertDialog(
            onDismissRequest = { showDuplicates = false },
            title = { Text("Possible duplicate contacts") },
            text = {
                Column {
                    if (duplicates.isEmpty()) {
                        Text("No contacts with the same phone number were found.")
                    } else {
                        Text("${duplicates.size} possible duplicate group(s) found. Review each group before linking.")
                        LazyColumn(Modifier.heightIn(max = 300.dp)) {
                            items(duplicates) { group ->
                                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                                    group.forEach { contact ->
                                        Text("${contact.name} · ${contact.number}", fontSize = 13.sp)
                                    }
                                    TextButton(
                                        enabled = !busy,
                                        onClick = {
                                            scope.launch {
                                                busy = true
                                                val result = withContext(Dispatchers.IO) {
                                                    runCatching { linkDuplicateContacts(context, group) }
                                                }
                                                busy = false
                                                result.onSuccess {
                                                    Toast.makeText(context, "Linked duplicate records. Check the contact details.", Toast.LENGTH_LONG).show()
                                                    showDuplicates = false
                                                    showManager = false
                                                    onReload()
                                                }.onFailure {
                                                    Toast.makeText(context, "Could not link: ${it.message}", Toast.LENGTH_LONG).show()
                                                }
                                            }
                                        }
                                    ) { Text("Link these records") }
                                }
                                HorizontalDivider()
                            }
                        }
                    }
                    Text(
                        "Linking combines records in the Contacts app; it does not erase either number. Only link records you recognize as the same person.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = { TextButton(onClick = { showDuplicates = false }) { Text("Done") } }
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
