package com.example.ludo

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.SwiftCubeSpacing

/**
 * Compact monochrome bar showing Ludo's single active guidance message.
 * Designed to sit cleanly below the 3D cube viewport without obscuring it.
 */
@Composable
fun LudoGuidanceBar(
    state: LudoGuidanceUiState,
    onToggleMute: () -> Unit,
    onReplay: () -> Unit,
    onSkip: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val active = state.activeMessage ?: return

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ludo_guidance_bar"),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SwiftCubeSpacing.Sm, vertical = SwiftCubeSpacing.Xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
            ) {
                Icon(
                    imageVector = Icons.Outlined.RecordVoiceOver,
                    contentDescription = "Ludo voice coach",
                    tint = if (state.isSpeaking && !state.isMuted) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = buildString {
                        append("LUDO")
                        if (state.isSpeaking && !state.isMuted) append(" · SPEAKING")
                        if (state.pendingCount > 0) append(" · +${state.pendingCount}")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onReplay,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("ludo_replay_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Replay,
                        contentDescription = "Replay message",
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("ludo_mute_button"),
                ) {
                    Icon(
                        imageVector = if (state.isMuted) {
                            Icons.AutoMirrored.Outlined.VolumeOff
                        } else {
                            Icons.AutoMirrored.Outlined.VolumeUp
                        },
                        contentDescription = if (state.isMuted) "Unmute Ludo" else "Mute Ludo",
                        modifier = Modifier.size(18.dp),
                    )
                }
                if (state.pendingCount > 0) {
                    IconButton(
                        onClick = onSkip,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("ludo_skip_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SkipNext,
                            contentDescription = "Next Ludo tip",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("ludo_dismiss_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Dismiss Ludo message",
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            AnimatedContent(
                targetState = active,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "ludo_message",
            ) { msg ->
                Text(
                    text = msg.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, end = 4.dp, bottom = 6.dp)
                        .testTag("ludo_message_text"),
                )
            }
        }
    }
}
