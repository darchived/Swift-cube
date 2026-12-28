package com.example.social

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.EmptyStateBlock
import com.example.ui.components.HairlinePanel
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.SwiftCubeSpacing
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val FounderGold = Color(0xFFFFC107)
private val SwiftAiCyan = Color(0xFF00E5FF)

@Composable
internal fun WorldChatTab(
    state: CommunityUiState,
    pillShape: Shape,
    onSendMessage: (String) -> Unit,
    onAskSwift: (String) -> Unit,
    onDeleteMessage: (WorldChatItem) -> Unit,
    onOpenSignIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val messages = state.worldChatMessages

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 840.dp)
            .padding(horizontal = SwiftCubeSpacing.Base)
            .testTag("world_chat_tab"),
        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
    ) {
        if (!state.isSignedIn || !state.cloudAvailable) {
            HairlinePanel {
                Column(
                    modifier = Modifier.padding(SwiftCubeSpacing.Base),
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Sign in to join World Chat & @Swift AI",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        text = "World Chat streams real messages from verified cubers and live @Swift AI replies. No fake messages are shown.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!state.isSignedIn) {
                        Button(
                            onClick = onOpenSignIn,
                            shape = pillShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("world_chat_sign_in_btn"),
                        ) {
                            Text("Sign In with Google")
                        }
                    }
                }
            }
            return
        }

        // Messages stream
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            if (messages.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    HairlinePanel {
                        EmptyStateBlock(
                            icon = Icons.Outlined.ChatBubbleOutline,
                            title = "World Chat is live",
                            body = "Say hi to other cubers or mention @swift for instant tips on scrambles, TPS, and Auto Track setup.",
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = SwiftCubeSpacing.Sm),
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    items(messages, key = { it.id }) { msg ->
                        val isSelf = msg.senderUid == state.signedInUid && !msg.isAiMessage
                        val canDelete = msg.senderUid == state.signedInUid || state.isVerifiedFounder
                        WorldChatMessageCard(
                            message = msg,
                            isSelf = isSelf,
                            canDelete = canDelete,
                            pillShape = pillShape,
                            onDelete = { onDeleteMessage(msg) },
                        )
                    }
                }
            }
        }

        // Swift AI live indicator
        if (state.isAskingSwiftAi) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = SwiftAiCyan,
                )
                Text(
                    text = "Swift AI is thinking…",
                    style = MaterialTheme.typography.labelMedium,
                    color = SwiftAiCyan,
                )
            }
        }

        // Quick @Swift helper chip + composer bar
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = SwiftCubeSpacing.Sm),
        ) {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Sm),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = draft.contains("@swift", ignoreCase = true),
                        onClick = {
                            if (draft.isBlank()) {
                                draft = "@swift "
                            } else if (!draft.contains("@swift", ignoreCase = true)) {
                                draft = "@swift $draft"
                            } else {
                                onAskSwift(draft.replace(Regex("(?i)@swift"), "").trim().ifBlank { "Give me a quick cubing tip!" })
                                draft = ""
                            }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = SwiftAiCyan,
                            )
                        },
                        label = { Text("Ask @Swift") },
                        shape = pillShape,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("world_chat_ask_swift_chip"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SwiftAiCyan.copy(alpha = 0.18f),
                            selectedLabelColor = SwiftAiCyan,
                        ),
                    )
                    Text(
                        text = if (state.isVerifiedFounder) "Founder moderation active" else "Mention @swift for AI",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.isVerifiedFounder) FounderGold else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it.take(600) },
                        placeholder = { Text("Message World Chat or @swift…") },
                        maxLines = 3,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("world_chat_input"),
                    )
                    Button(
                        onClick = {
                            val toSend = draft.trim()
                            if (toSend.isNotEmpty()) {
                                onSendMessage(toSend)
                                draft = ""
                            }
                        },
                        enabled = draft.isNotBlank() && !state.isSendingChat,
                        shape = pillShape,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("world_chat_send_btn"),
                    ) {
                        if (state.isSendingChat) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Send,
                                contentDescription = "Send message",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WorldChatMessageCard(
    message: WorldChatItem,
    isSelf: Boolean,
    canDelete: Boolean,
    pillShape: Shape,
    onDelete: () -> Unit,
) {
    val isFounderMsg = message.senderRoles.any { it.equals("founder", ignoreCase = true) }
    val isAi = message.isAiMessage || message.senderRoles.any { it.equals("swift_ai", ignoreCase = true) }
    val borderColor = when {
        isAi -> SwiftAiCyan.copy(alpha = 0.72f)
        isFounderMsg -> FounderGold.copy(alpha = 0.72f)
        isSelf -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    val containerColor = when {
        isAi -> SwiftAiCyan.copy(alpha = 0.09f)
        isFounderMsg -> FounderGold.copy(alpha = 0.08f)
        isSelf -> MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }

    val timeLabel = remember(message.timestampMs) {
        if (message.timestampMs <= 0L) "" else {
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(message.timestampMs))
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("world_chat_msg_${message.id}"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (isAi) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = "Swift AI",
                            tint = SwiftAiCyan,
                            modifier = Modifier.size(16.dp),
                        )
                    } else if (isFounderMsg) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = "Verified Founder",
                            tint = FounderGold,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Text(
                        text = message.senderDisplayName.ifBlank { message.senderUsername.ifBlank { "Cuber" } },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = when {
                            isAi -> SwiftAiCyan
                            isFounderMsg -> FounderGold
                            else -> MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (message.senderUsername.isNotBlank() && !isAi) {
                        Text(
                            text = "@${message.senderUsername}",
                            style = MonoCodeStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (timeLabel.isNotBlank()) {
                        Text(
                            text = timeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (canDelete) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("world_chat_delete_${message.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete message",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            if (message.senderRoles.isNotEmpty() || message.replyTag.isNotBlank()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    message.senderRoles.forEach { key ->
                        val lower = key.lowercase()
                        when (lower) {
                            "founder" -> WorldChatBadge("FOUNDER", FounderGold, pillShape)
                            "swift_ai" -> WorldChatBadge("SWIFT AI", SwiftAiCyan, pillShape)
                            else -> {
                                val label = DisplayRole.fromKey(lower)?.badgeText ?: key.uppercase()
                                WorldChatBadge(label, MaterialTheme.colorScheme.secondary, pillShape)
                            }
                        }
                    }
                    if (message.replyTag.isNotBlank()) {
                        val tagColor = if (message.replyTag.equals("gemini-live", ignoreCase = true)) {
                            SwiftAiCyan
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        WorldChatBadge(message.replyTag.uppercase(), tagColor, pillShape)
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun WorldChatBadge(
    label: String,
    tint: Color,
    shape: Shape,
) {
    Box(
        modifier = Modifier
            .clip(shape)
            .background(tint.copy(alpha = 0.14f))
            .border(1.dp, tint.copy(alpha = 0.55f), shape)
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
