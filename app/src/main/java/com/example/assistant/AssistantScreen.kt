package com.example.assistant

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.personalization.AppThemeConfig
import com.example.personalization.ThemeOptionChip
import com.example.personalization.ThemeSwitchRow
import com.example.ui.components.HairlinePanel
import com.example.ui.theme.LocalAppThemeConfig
import com.example.ui.theme.SwiftCubeSpacing

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AssistantScreen(
    uiState: AssistantUiState,
    contextSnapshot: AssistantContextSnapshot,
    onSendMessage: (String, AssistantContextSnapshot) -> Unit,
    onClearConversation: () -> Unit,
    onNavigate: (String) -> Unit,
    onUpdateAssistantPrefs: ((AppThemeConfig) -> AppThemeConfig) -> Unit,
    onBack: () -> Unit,
) {
    val themeCfg = LocalAppThemeConfig.current
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()
    var inputText by remember { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }
    var showPrefsSheet by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<AssistantAction?>(null) }
    var copiedNotice by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.messages.size) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        TopAppBar(
            title = {
                Column {
                    Text(
                        text = themeCfg.assistantName,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = if (uiState.isCloudConnected) "Cloud AI connected" else "Offline Help Mode",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            navigationIcon = {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                IconButton(
                    onClick = { showPrefsSheet = true },
                    modifier = Modifier.heightIn(min = SwiftCubeSpacing.MinTouchTarget).testTag("assistant_prefs_button"),
                ) {
                    Icon(Icons.Outlined.Tune, contentDescription = "Assistant preferences")
                }
                IconButton(
                    onClick = { confirmClear = true },
                    enabled = uiState.messages.isNotEmpty(),
                    modifier = Modifier.heightIn(min = SwiftCubeSpacing.MinTouchTarget).testTag("assistant_clear_button"),
                ) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Clear conversation")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Honest provider mode banner
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth().testTag("assistant_mode_banner"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SwiftCubeSpacing.Base, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                Icon(
                    Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = uiState.providerModeLabel.ifBlank { "Offline Help Mode · No cloud AI model connected" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (copiedNotice) {
                    Text("Copied", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Messages area
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (uiState.messages.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = SwiftCubeSpacing.MaxContentWidth)
                        .padding(SwiftCubeSpacing.Base),
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                ) {
                    HairlinePanel {
                        Column(
                            modifier = Modifier.padding(SwiftCubeSpacing.Base),
                            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                        ) {
                            Text(
                                text = "Local Speedcubing Helper",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "Reads your real active event (${contextSnapshot.eventLabel}), session (${contextSnapshot.sessionName}), scramble, and recorded solves (${contextSnapshot.totalSolves}). No cloud AI model is connected in Phase 2, and stats are never fabricated.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Text(
                        text = "SUGGESTED TOPICS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        uiState.suggestedTopics.forEach { topic ->
                            ThemeOptionChip(
                                label = topic,
                                selected = false,
                                onClick = { onSendMessage(topic, contextSnapshot) },
                                testTag = "assistant_topic_${topic.lowercase().replace(" ", "_").take(18)}",
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = SwiftCubeSpacing.MaxContentWidth)
                        .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Sm),
                    verticalArrangement = Arrangement.spacedBy(if (themeCfg.assistantCompactBubbles) 6.dp else 12.dp),
                ) {
                    items(uiState.messages, key = { it.id }) { msg ->
                        val isUser = msg.role == AssistantRole.USER
                        val pad = if (themeCfg.assistantCompactBubbles) 10.dp else 14.dp
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
                        ) {
                            Surface(
                                color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                                border = if (isUser) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.widthIn(max = 520.dp),
                            ) {
                                Column(
                                    modifier = Modifier.padding(pad),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    )
                                    if (!isUser) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = if (msg.isOfflineReply) "OFFLINE HELP" else "CLOUD AI",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            IconButton(
                                                onClick = {
                                                    clipboard.setText(AnnotatedString(msg.text))
                                                    copiedNotice = true
                                                },
                                                modifier = Modifier.heightIn(min = SwiftCubeSpacing.MinTouchTarget),
                                            ) {
                                                Icon(
                                                    Icons.Outlined.ContentCopy,
                                                    contentDescription = "Copy response",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                        if (msg.actions.isNotEmpty()) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                msg.actions.forEach { action ->
                                                    ThemeOptionChip(
                                                        label = action.label,
                                                        selected = false,
                                                        onClick = {
                                                            if (action.requiresConfirmation) {
                                                                pendingAction = action
                                                            } else {
                                                                onNavigate(action.route)
                                                            }
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(modifier = Modifier.height(8.dp)) }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SwiftCubeSpacing.Sm, vertical = SwiftCubeSpacing.Sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Ask about scrambles, stats, notation...") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("assistant_input_field"),
                )
                IconButton(
                    onClick = {
                        val toSend = inputText
                        inputText = ""
                        copiedNotice = false
                        onSendMessage(toSend, contextSnapshot)
                    },
                    enabled = inputText.isNotBlank() && !uiState.isResponding,
                    modifier = Modifier
                        .size(SwiftCubeSpacing.MinTouchTarget)
                        .testTag("assistant_send_button"),
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.Send,
                        contentDescription = "Send message",
                        tint = if (inputText.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear conversation?") },
            text = { Text("Delete all locally saved assistant messages from this device?") },
            confirmButton = {
                OutlinedButton(onClick = {
                    onClearConversation()
                    confirmClear = false
                }) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }

    pendingAction?.let { action ->
        AlertDialog(
            onDismissRequest = { pendingAction = null },
            title = { Text(action.label) },
            text = { Text(action.confirmationMessage ?: "Proceed with this action?") },
            confirmButton = {
                Button(onClick = {
                    val target = action.route
                    pendingAction = null
                    onNavigate(target)
                }) { Text("Continue") }
            },
            dismissButton = { TextButton(onClick = { pendingAction = null }) { Text("Cancel") } },
        )
    }

    if (showPrefsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showPrefsSheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Sm),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
            ) {
                Text("Assistant Preferences", style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(
                    value = themeCfg.assistantName,
                    onValueChange = { v -> onUpdateAssistantPrefs { it.copy(assistantName = v.take(28)) } },
                    label = { Text("Assistant display name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                ThemeSwitchRow(
                    title = "Compact chat bubbles",
                    checked = themeCfg.assistantCompactBubbles,
                    onCheckedChange = { v -> onUpdateAssistantPrefs { it.copy(assistantCompactBubbles = v) } },
                )
                Spacer(modifier = Modifier.height(SwiftCubeSpacing.Lg))
            }
        }
    }
}
