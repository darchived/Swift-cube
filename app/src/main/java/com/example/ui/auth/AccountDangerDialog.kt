package com.example.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.example.ui.theme.SwiftCubeSpacing

/**
 * Confirmation gate for permanent account deletion.
 * Forces the user to type their exact display name or username before enabling deletion.
 */
@Composable
fun DeleteAccountConfirmationDialog(
    expectedDisplayName: String,
    expectedUsername: String,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var typedConfirmation by remember { mutableStateOf("") }
    val normalizedInput = typedConfirmation.trim()
    val validTargets = remember(expectedDisplayName, expectedUsername) {
        listOf(expectedDisplayName.trim(), expectedUsername.trim())
            .filter { it.isNotEmpty() }
            .distinct()
    }
    val labelHint = validTargets.firstOrNull().orEmpty().ifBlank { "DELETE" }
    val isConfirmed = if (validTargets.isEmpty()) {
        normalizedInput.equals("DELETE", ignoreCase = true)
    } else {
        validTargets.any { normalizedInput.equals(it, ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Permanently delete account?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md)) {
                Text(
                    "This permanently deletes your cloud profile, unique username reservation, synced sessions, solves, snapshots, and AI history, then removes your Firebase Auth user. Local device Room data remains preserved unless you clear storage manually.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "If you have not signed in recently, Firebase will ask you to sign out and sign back in with Google first.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = typedConfirmation,
                    onValueChange = { typedConfirmation = it },
                    label = { Text("Type \"$labelHint\" to confirm") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("account_delete_name_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                enabled = isConfirmed,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("account_confirm_delete_button"),
            ) {
                Text("Delete Permanently", color = MaterialTheme.colorScheme.onError)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
