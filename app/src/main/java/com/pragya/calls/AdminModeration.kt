package com.pragya.calls

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class AdminEntry(
    val ref: DocumentReference,
    val type: String,
    val number: String,
    val detail: String,
    val reason: String
)

@Composable
fun AdminModerationCard() {
    val auth = FirebaseAuth.getInstance()
    val db = FirebaseFirestore.getInstance()
    var admin by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }
    var entries by remember { mutableStateOf(emptyList<AdminEntry>()) }
    var message by remember { mutableStateOf("Checking administrator access…") }

    fun loadQueue() {
        refreshing = true
        val found = mutableListOf<AdminEntry>()
        var remaining = 2
        fun finishOne() {
            remaining--
            if (remaining == 0) {
                entries = found.sortedBy { it.type }
                refreshing = false
                loading = false
                message = if (found.isEmpty()) "No pending reports or suggestions." else ""
            }
        }
        db.collection("caller_profile_reports").whereEqualTo("status", "pending").limit(40).get()
            .addOnSuccessListener { snap ->
                snap.documents.forEach { d ->
                    found.add(AdminEntry(d.reference, "Profile report", d.getString("number") ?: "Unknown",
                        d.getString("reason") ?: "other", "Review caller profile"))
                }
                finishOne()
            }.addOnFailureListener { message = "Could not load reports. Check Firestore rules."; finishOne() }
        db.collectionGroup("items").whereEqualTo("status", "pending").limit(40).get()
            .addOnSuccessListener { snap ->
                snap.documents.forEach { d ->
                    val number = d.reference.parent.parent?.id ?: "Unknown"
                    found.add(AdminEntry(d.reference, "Name suggestion", number,
                        d.getString("suggestedName") ?: "", "Suggested caller name"))
                }
                finishOne()
            }.addOnFailureListener { message = "Could not load suggestions. Check Firestore rules and collection-group access."; finishOne() }
    }

    LaunchedEffect(Unit) {
        val user = auth.currentUser
        if (user == null) {
            loading = false
            message = "Sign in before opening moderation."
        } else {
            user.getIdToken(true).addOnSuccessListener { token ->
                admin = token.claims["admin"] == true
                if (admin) loadQueue() else {
                    loading = false
                    message = "This account does not have the administrator claim."
                }
            }.addOnFailureListener {
                loading = false
                message = "Could not verify administrator access."
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                Text("Secure moderation", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("Only accounts with a Firebase admin custom claim can read or review submissions.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (loading || refreshing) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        if (admin) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { loadQueue() }, enabled = !refreshing) { Text("Refresh queue") }
            }
            entries.forEach { entry ->
                Card(shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(entry.type.uppercase(), color = MaterialTheme.colorScheme.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text(entry.number, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(entry.detail, fontSize = 14.sp)
                        Text(entry.reason, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                entry.ref.update(mapOf("status" to "approved", "reviewedAt" to FieldValue.serverTimestamp(),
                                    "reviewedBy" to (auth.currentUser?.uid ?: "")))
                                    .addOnSuccessListener { entries = entries - entry }
                                    .addOnFailureListener { message = "Approval failed. Check admin claim and rules." }
                            }) { Text("Approve") }
                            OutlinedButton(onClick = {
                                entry.ref.update(mapOf("status" to "rejected", "reviewedAt" to FieldValue.serverTimestamp(),
                                    "reviewedBy" to (auth.currentUser?.uid ?: "")))
                                    .addOnSuccessListener { entries = entries - entry }
                                    .addOnFailureListener { message = "Rejection failed. Check admin claim and rules." }
                            }) { Text("Reject") }
                        }
                    }
                }
            }
        }
    }
}
