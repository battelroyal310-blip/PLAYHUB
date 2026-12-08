package com.example.playhub.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.playhub.domain.model.AppCategory
import com.example.playhub.domain.model.AppType
import com.example.playhub.domain.model.UserProfile
import com.example.playhub.domain.model.UserRole

@Composable
fun AdminReasonDialog(
    title: String,
    subtitle: String,
    confirmLabel: String,
    isDestructive: Boolean = true,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason / Moderator Note") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = reason.trim().length >= 4,
                colors = if (isDestructive) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                } else {
                    ButtonDefaults.buttonColors()
                },
                onClick = { onConfirm(reason.trim()) }
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun AdminCategoryEditorDialog(
    existing: AppCategory?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, AppType, Boolean, Int) -> Unit
) {
    var categoryId by remember(existing) { mutableStateOf(existing?.id.orEmpty()) }
    var titleEn by remember(existing) { mutableStateOf(existing?.titleEn.orEmpty()) }
    var titleBn by remember(existing) { mutableStateOf(existing?.titleBn.orEmpty()) }
    var titleHi by remember(existing) { mutableStateOf(existing?.titleHi.orEmpty()) }
    var appType by remember(existing) { mutableStateOf(existing?.appType ?: AppType.APP) }
    var active by remember(existing) { mutableStateOf(existing?.active ?: true) }
    var sortOrderText by remember(existing) { mutableStateOf((existing?.sortOrder ?: 10).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Create Category" else "Edit Category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = categoryId,
                    onValueChange = { categoryId = it.lowercase().replace(" ", "_") },
                    label = { Text("Category Slug ID (e.g. productivity)") },
                    enabled = existing == null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = titleEn,
                    onValueChange = { titleEn = it },
                    label = { Text("English Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = titleBn,
                    onValueChange = { titleBn = it },
                    label = { Text("Bengali Title (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = titleHi,
                    onValueChange = { titleHi = it },
                    label = { Text("Hindi Title (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppType.entries.forEach { t ->
                        FilterChip(
                            selected = appType == t,
                            onClick = { appType = t },
                            label = { Text(t.name) }
                        )
                    }
                }
                OutlinedTextField(
                    value = sortOrderText,
                    onValueChange = { sortOrderText = it.filter(Char::isDigit) },
                    label = { Text("Sort Order") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = active, onCheckedChange = { active = it })
                    Text("Visible in Storefront", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = categoryId.trim().length >= 2 && titleEn.trim().length >= 2,
                onClick = {
                    val order = sortOrderText.toIntOrNull() ?: 10
                    onSave(
                        categoryId.trim(),
                        titleEn.trim(),
                        titleBn.trim().ifBlank { titleEn.trim() },
                        titleHi.trim().ifBlank { titleEn.trim() },
                        appType,
                        active,
                        order
                    )
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun AdminSendNotificationDialog(
    targetUser: UserProfile,
    onDismiss: () -> Unit,
    onSend: (String, String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Notify ${targetUser.displayName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(targetUser.email, style = MaterialTheme.typography.labelSmall)
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Notification Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text("Message Body") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = title.trim().length >= 2 && body.trim().length >= 4,
                onClick = { onSend(targetUser.uid, title.trim(), body.trim()) }
            ) {
                Text("Send")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun AdminUserRoleDialog(
    user: UserProfile,
    onDismiss: () -> Unit,
    onSave: (UserRole, Boolean) -> Unit
) {
    var selectedRole by remember(user) { mutableStateOf(user.role) }
    var suspended by remember(user) { mutableStateOf(user.isSuspended) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Manage ${user.displayName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(user.email, style = MaterialTheme.typography.bodySmall)
                Text("Assign Role:", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    UserRole.entries.forEach { r ->
                        FilterChip(
                            selected = selectedRole == r,
                            onClick = { selectedRole = r },
                            label = { Text(r.key.uppercase()) }
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = suspended, onCheckedChange = { suspended = it })
                    Text("Account Suspended", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(selectedRole, suspended) }) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
