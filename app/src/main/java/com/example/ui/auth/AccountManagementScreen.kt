package com.example.ui.auth

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.auth.AuthValidators
import com.example.cloud.GuestDataSummary
import com.example.ui.AppUiState
import com.example.ui.components.HairlinePanel
import com.example.ui.components.KeyValueRow
import com.example.ui.components.SectionHeader
import com.example.ui.theme.SwiftCubeSpacing
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountManagementScreen(
    uiState: AppUiState,
    displayName: String,
    notificationsEnabled: Boolean,
    guestDataSummary: GuestDataSummary,
    isCloudOnline: Boolean,
    isSyncing: Boolean,
    syncStatusMessage: String?,
    onRefreshSummary: () -> Unit,
    onSaveDisplayName: (String) -> Unit,
    onChangeUsername: (String) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onSyncNow: () -> Unit,
    onMigrateGuestData: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    onClearMessages: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onPickAvatar: (Uri) -> Unit = {},
    onRemoveAvatar: () -> Unit = {},
    onToggleCloudSync: (Boolean) -> Unit = {},
    onToggleOfflineOnlyAi: (Boolean) -> Unit = {},
) {
    val profile = uiState.accountProfile
    var editedDisplayName by remember(displayName) { mutableStateOf(displayName) }
    var editedUsername by remember(profile?.username) { mutableStateOf(profile?.username.orEmpty()) }
    var usernameError by remember { mutableStateOf<String?>(null) }
    var displayNameError by remember { mutableStateOf<String?>(null) }
    var confirmMigrateDialog by remember { mutableStateOf(false) }
    var confirmDeleteDialog by remember { mutableStateOf(false) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onPickAvatar(uri)
        }
    }

    val avatarBitmap = remember(uiState.profileAvatarPath) {
        val path = uiState.profileAvatarPath
        if (path.isNullOrBlank()) null
        else runCatching {
            val file = File(path)
            if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
        }.getOrNull()
    }

    BackHandler(onBack = onBack)

    LaunchedEffect(Unit) {
        onRefreshSummary()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        TopAppBar(
            title = { Text("Profile & Account", style = MaterialTheme.typography.titleMedium) },
            navigationIcon = {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Box(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = SwiftCubeSpacing.MaxContentWidth)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Lg),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xl),
            ) {
                if (uiState.authError != null) {
                    AuthMessageBanner(message = uiState.authError, isError = true)
                }
                if (uiState.authInfo != null) {
                    AuthMessageBanner(message = uiState.authInfo, isError = false)
                }

                // Profile photo (zero-permission Android Photo Picker, saved in app storage)
                Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                    SectionHeader(title = "Profile Picture")
                    HairlinePanel {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(SwiftCubeSpacing.Base),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Base),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (avatarBitmap != null) {
                                    Image(
                                        bitmap = avatarBitmap.asImageBitmap(),
                                        contentDescription = "Profile photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.Person,
                                        contentDescription = "Default avatar",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(30.dp),
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                            ) {
                                Text(
                                    text = displayName.ifBlank { profile?.username.orEmpty().ifBlank { "Cuber" } },
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = "Stored locally via Android Photo Picker. No broad storage permissions or Firebase Storage required.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                                    OutlinedButton(
                                        onClick = {
                                            avatarPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                            )
                                        },
                                        shape = MaterialTheme.shapes.small,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                        modifier = Modifier
                                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                            .testTag("account_pick_avatar_button"),
                                    ) {
                                        Text(
                                            if (avatarBitmap != null) "Change" else "Choose Photo",
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                    if (avatarBitmap != null) {
                                        TextButton(
                                            onClick = onRemoveAvatar,
                                            modifier = Modifier
                                                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                                .testTag("account_remove_avatar_button"),
                                        ) {
                                            Text("Remove", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Identity summary
                Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                    SectionHeader(title = "Verified Account")
                    HairlinePanel {
                        KeyValueRow(label = "Provider", value = "Google Sign-In", monoValue = false)
                        KeyValueRow(
                            label = "Email",
                            value = profile?.email.orEmpty().ifBlank { "—" },
                            monoValue = false,
                        )
                        KeyValueRow(
                            label = "Email verified",
                            value = if (profile?.emailVerified == true) "Yes (Google)" else "Unverified",
                            monoValue = false,
                        )
                        KeyValueRow(
                            label = "Username",
                            value = if (profile != null) "@${profile.username}" else "—",
                        )
                        KeyValueRow(
                            label = "Account ID",
                            value = profile?.uid?.take(12)?.plus("…") ?: "—",
                            showDivider = false,
                        )
                    }
                }

                // Edit Display Name & Unique Username
                Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                    SectionHeader(title = "Profile Details")
                    HairlinePanel {
                        Column(
                            modifier = Modifier.padding(SwiftCubeSpacing.Base),
                            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                        ) {
                            OutlinedTextField(
                                value = editedDisplayName,
                                onValueChange = {
                                    editedDisplayName = it.take(40)
                                    displayNameError = null
                                    onClearMessages()
                                },
                                label = { Text("Display name") },
                                singleLine = true,
                                isError = displayNameError != null,
                                supportingText = displayNameError?.let { msg -> { Text(msg) } },
                                modifier = Modifier.fillMaxWidth().testTag("account_display_name_input"),
                            )
                            OutlinedButton(
                                onClick = {
                                    val clean = editedDisplayName.trim()
                                    if (clean.length < 2) {
                                        displayNameError = "Enter at least 2 characters."
                                    } else {
                                        onSaveDisplayName(clean)
                                    }
                                },
                                enabled = !uiState.isAuthLoading,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                    .testTag("account_save_display_name_button"),
                            ) {
                                Text("Save Display Name", color = MaterialTheme.colorScheme.onSurface)
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            OutlinedTextField(
                                value = editedUsername,
                                onValueChange = {
                                    editedUsername = it.take(AuthValidators.USERNAME_MAX_LENGTH)
                                    usernameError = null
                                    onClearMessages()
                                },
                                label = { Text("Unique username (max 8 chars)") },
                                singleLine = true,
                                isError = usernameError != null,
                                supportingText = usernameError?.let { msg -> { Text(msg) } },
                                modifier = Modifier.fillMaxWidth().testTag("account_username_input"),
                            )
                            OutlinedButton(
                                onClick = {
                                    val err = AuthValidators.validateUsername(editedUsername)
                                    if (err != null) {
                                        usernameError = err
                                    } else {
                                        onChangeUsername(editedUsername.trim())
                                    }
                                },
                                enabled = !uiState.isAuthLoading,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                    .testTag("account_change_username_button"),
                            ) {
                                Text("Update Username", color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }

                // Cloud Sync & Guest Data Migration
                Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                    SectionHeader(title = "Cloud Sync & Local Data")
                    HairlinePanel {
                        Column(
                            modifier = Modifier.padding(SwiftCubeSpacing.Base),
                            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                            ) {
                                Icon(
                                    imageVector = if (isCloudOnline && uiState.cloudSyncEnabled) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff,
                                    contentDescription = if (isCloudOnline) "Online" else "Offline",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = when {
                                        !uiState.cloudSyncEnabled -> "Cloud sync paused — local-only until re-enabled"
                                        isCloudOnline -> "Cloud Firestore connected (offline cache enabled)"
                                        else -> "Offline — changes queue locally until reconnected"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            Text(
                                text = "Local device records: ${guestDataSummary.sessionCount} sessions, ${guestDataSummary.solveCount} solves, ${guestDataSummary.assistantMessageCount} assistant messages.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            if (!syncStatusMessage.isNullOrBlank()) {
                                Text(
                                    text = syncStatusMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("account_sync_status_text"),
                                )
                            }

                            Button(
                                onClick = onSyncNow,
                                enabled = !isSyncing && uiState.cloudSyncEnabled,
                                shape = MaterialTheme.shapes.small,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                    .testTag("account_sync_now_button"),
                            ) {
                                if (isSyncing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                } else {
                                    Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.size(8.dp))
                                    Text("Sync Now")
                                }
                            }

                            if (guestDataSummary.hasAnyData) {
                                OutlinedButton(
                                    onClick = { confirmMigrateDialog = true },
                                    enabled = !isSyncing && uiState.cloudSyncEnabled,
                                    shape = MaterialTheme.shapes.small,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                        .testTag("account_migrate_guest_button"),
                                ) {
                                    Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.size(8.dp))
                                    Text("Merge Local Guest Data", color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }
                }

                // Preferences & Privacy
                Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                    SectionHeader(title = "Preferences & Privacy")
                    HairlinePanel {
                        AccountSwitchRow(
                            title = "Cloud sync enabled",
                            subtitle = "Pause to keep solves strictly on this device.",
                            checked = uiState.cloudSyncEnabled,
                            onCheckedChange = onToggleCloudSync,
                            testTag = "account_cloud_sync_switch",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        AccountSwitchRow(
                            title = "Offline-only AI Assistant",
                            subtitle = "Never send prompts to cloud AI; use built-in coaching only.",
                            checked = uiState.offlineOnlyAssistant,
                            onCheckedChange = onToggleOfflineOnlyAi,
                            testTag = "account_offline_ai_switch",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        AccountSwitchRow(
                            title = "Account notifications",
                            subtitle = "Saves preference in Firestore. Push delivery (FCM) is not enabled in this build.",
                            checked = notificationsEnabled,
                            onCheckedChange = onToggleNotifications,
                            testTag = "account_notifications_switch",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = "Zero-trust isolation: Your profile, sessions, solves, snapshots, and AI history are strictly scoped to your UID via Firestore security rules.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(SwiftCubeSpacing.Base),
                        )
                    }
                }

                // Session & Danger Area
                Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                    SectionHeader(title = "Session & Danger Area")
                    HairlinePanel {
                        Column(
                            modifier = Modifier.padding(SwiftCubeSpacing.Base),
                            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                        ) {
                            OutlinedButton(
                                onClick = onSignOut,
                                enabled = !uiState.isAuthLoading,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                    .testTag("account_sign_out_button"),
                            ) {
                                Text("Sign Out", color = MaterialTheme.colorScheme.onSurface)
                            }
                            OutlinedButton(
                                onClick = { confirmDeleteDialog = true },
                                enabled = !uiState.isAuthLoading,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                    .testTag("account_delete_button"),
                            ) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.size(8.dp))
                                Text("Delete Account", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmMigrateDialog) {
        AlertDialog(
            onDismissRequest = { confirmMigrateDialog = false },
            title = { Text("Merge local guest data?") },
            text = {
                Text(
                    "Uploads ${guestDataSummary.sessionCount} sessions, ${guestDataSummary.solveCount} solves, and ${guestDataSummary.assistantMessageCount} assistant messages to your Google account. Duplicate entries are skipped and your local Room data is preserved.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmMigrateDialog = false
                        onMigrateGuestData()
                    },
                    modifier = Modifier.testTag("account_confirm_migrate_button"),
                ) {
                    Text("Merge Safely")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmMigrateDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (confirmDeleteDialog) {
        DeleteAccountConfirmationDialog(
            expectedDisplayName = displayName,
            expectedUsername = profile?.username.orEmpty(),
            onConfirmDelete = {
                confirmDeleteDialog = false
                onDeleteAccount()
            },
            onDismiss = { confirmDeleteDialog = false },
        )
    }
}

@Composable
private fun AccountSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}
