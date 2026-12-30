package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.ui.viewmodel.RegistrationRequestModel

@Composable
fun AdminRegistrationScreen(
    requests: List<RegistrationRequestModel>,
    onRefresh: () -> Unit,
    onCreateInvitation: ((Boolean, String) -> Unit) -> Unit,
    onApprove: (String, (Boolean, String) -> Unit) -> Unit,
    onReject: (String, (Boolean, String) -> Unit) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var invitationLink by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var confirmRequest by remember { mutableStateOf<RegistrationRequestModel?>(null) }
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Registration Requests", style = MaterialTheme.typography.titleLarge)
                    Text("Invitation-only • No OTP • Main Admin approval only", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            busy = true
                            onCreateInvitation { ok, message ->
                                busy = false
                                if (ok) invitationLink = message else statusMessage = message
                            }
                        }, enabled = !busy) { Icon(Icons.Default.Link, null); Spacer(Modifier.width(6.dp)); Text("Create Invitation") }
                        OutlinedButton(onClick = onRefresh, enabled = !busy) { Icon(Icons.Default.Refresh, null); Spacer(Modifier.width(4.dp)); Text("Refresh") }
                    }
                    if (invitationLink.isNotBlank()) {
                        Text("Share this private invitation link:", style = MaterialTheme.typography.labelMedium)
                        SelectionContainer { Text(invitationLink, style = MaterialTheme.typography.bodySmall) }
                        OutlinedButton(onClick = { clipboard.setText(AnnotatedString(invitationLink)); statusMessage = "Invitation link copied." }) {
                            Icon(Icons.Default.ContentCopy, null); Spacer(Modifier.width(6.dp)); Text("Copy invitation")
                        }
                    }
                    if (statusMessage.isNotBlank()) Text(statusMessage, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item { Text("Pending: ${requests.size}", style = MaterialTheme.typography.titleMedium) }
        if (requests.isEmpty()) item { Text("No pending registration requests.") }
        items(requests, key = { it.requestId }) { request ->
            Card {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(request.name, style = MaterialTheme.typography.titleMedium)
                    Text("Mobile: ${request.mobile}")
                    Text("Submitted: ${request.submittedAt}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            busy = true
                            onApprove(request.requestId) { ok, message ->
                                busy = false
                                statusMessage = message
                                if (ok) onRefresh()
                            }
                        }, enabled = !busy) { Text("Approve") }
                        OutlinedButton(onClick = { confirmRequest = request }, enabled = !busy) { Text("Reject", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
    }
    confirmRequest?.let { request ->
        AlertDialog(
            onDismissRequest = { confirmRequest = null },
            title = { Text("Reject registration?") },
            text = { Text("The applicant can correct the details and reapply using the same invitation link.") },
            confirmButton = {
                TextButton(onClick = {
                    busy = true
                    confirmRequest = null
                    onReject(request.requestId) { ok, message ->
                        busy = false
                        statusMessage = message
                        if (ok) onRefresh()
                    }
                }) { Text("Reject") }
            },
            dismissButton = { TextButton(onClick = { confirmRequest = null }) { Text("Cancel") } }
        )
    }
}
