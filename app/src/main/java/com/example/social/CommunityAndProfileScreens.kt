package com.example.social

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cloud.CloudCommunityProfile
import com.example.personalization.HudBarFillStyle
import com.example.personalization.HudBarShape
import com.example.timer.model.CubeEvent
import com.example.timer.model.SolveRecord
import com.example.timer.model.TimePrecision
import com.example.ui.components.EmptyStateBlock
import com.example.ui.components.HairlinePanel
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalAppThemeConfig
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.SwiftCubeSpacing

@Composable
fun CommunityScreen(
    viewModel: CommunityProfileViewModel?,
    onOpenSignIn: () -> Unit,
    onOpenTimer: () -> Unit,
    onOpenAutoTrack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (viewModel == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(SwiftCubeSpacing.Lg),
            contentAlignment = Alignment.Center,
        ) {
            EmptyStateBlock(
                icon = Icons.Outlined.Group,
                title = "Community ready",
                body = "Restart from the main launcher to load your local solves, display roles, and leaderboards.",
            )
        }
        return
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val themeConfig = LocalAppThemeConfig.current
    val pillShape: Shape = when (themeConfig.hudBarShape) {
        HudBarShape.TILE -> RoundedCornerShape(4.dp)
        HudBarShape.ROUNDED -> RoundedCornerShape(12.dp)
        HudBarShape.BUBBLE -> CircleShape
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("community_screen"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 840.dp)
                .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Sm),
            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Community",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Profiles, display roles, live rankings & solve flex",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(pillShape)
                        .background(
                            if (state.isSignedIn && state.cloudAvailable) {
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                        )
                        .border(
                            1.dp,
                            if (state.isSignedIn && state.cloudAvailable) {
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            pillShape,
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = if (state.isSignedIn && state.cloudAvailable) {
                            Icons.Outlined.CloudDone
                        } else {
                            Icons.Outlined.CloudOff
                        },
                        contentDescription = null,
                        tint = if (state.isSignedIn && state.cloudAvailable) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = if (state.isSignedIn && state.cloudAvailable) "LIVE" else "LOCAL",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.isSignedIn && state.cloudAvailable) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }

            // Editable HUD-styled tab bar
            val tabFillColor = when (themeConfig.hudBarFillStyle) {
                HudBarFillStyle.TRANSPARENT -> Color.Transparent
                HudBarFillStyle.GLASS -> MaterialTheme.colorScheme.surfaceContainerLow.copy(
                    alpha = themeConfig.hudFillOpacity.coerceIn(0.18f, 0.92f),
                )
                HudBarFillStyle.FILLED -> MaterialTheme.colorScheme.surfaceContainer
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(pillShape)
                    .background(tabFillColor)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, pillShape)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                CommunityTab.entries.forEach { tab ->
                    val selected = state.selectedTab == tab
                    val tag = when (tab) {
                        CommunityTab.PROFILE -> "community_profile_tab"
                        CommunityTab.LEADERBOARDS -> "community_leaderboard_tab"
                        CommunityTab.WORLD_CHAT -> "community_world_chat_tab"
                        CommunityTab.FEED -> "community_feed_tab"
                    }
                    Surface(
                        onClick = { viewModel.selectTab(tab) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag(tag),
                        shape = pillShape,
                        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = when (tab) {
                                    CommunityTab.PROFILE -> Icons.Outlined.Person
                                    CommunityTab.LEADERBOARDS -> Icons.Outlined.EmojiEvents
                                    CommunityTab.WORLD_CHAT -> Icons.Outlined.ChatBubbleOutline
                                    CommunityTab.FEED -> Icons.Outlined.Forum
                                },
                                contentDescription = null,
                                tint = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = when (tab) {
                                    CommunityTab.PROFILE -> "Profile"
                                    CommunityTab.LEADERBOARDS -> "Ranks"
                                    CommunityTab.WORLD_CHAT -> "Chat"
                                    CommunityTab.FEED -> "Feed"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            if (state.statusMessage != null) {
                Text(
                    text = state.statusMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            if (state.errorMessage != null) {
                Text(
                    text = state.errorMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        when (state.selectedTab) {
            CommunityTab.PROFILE -> CommunityProfileTab(
                state = state,
                pillShape = pillShape,
                onSaveAndPublish = { name, handle, headerTag, bio, roles, customRole, publish ->
                    viewModel.saveAndPublishProfile(
                        displayName = name,
                        handle = handle,
                        bio = bio,
                        selectedRoleKeys = roles,
                        customRoleTag = customRole,
                        publishToCloud = publish,
                        headerTag = headerTag,
                    )
                },
                onDeleteSolve = viewModel::deleteSolve,
                onOpenSignIn = onOpenSignIn,
                onOpenTimer = onOpenTimer,
                onOpenAutoTrack = onOpenAutoTrack,
            )

            CommunityTab.LEADERBOARDS -> CommunityLeaderboardsTab(
                state = state,
                pillShape = pillShape,
                onSelectEvent = viewModel::selectLeaderboardEvent,
                onOpenSignIn = onOpenSignIn,
            )

            CommunityTab.WORLD_CHAT -> WorldChatTab(
                state = state,
                pillShape = pillShape,
                onSendMessage = viewModel::sendWorldChatMessage,
                onAskSwift = viewModel::askSwiftInWorldChat,
                onDeleteMessage = viewModel::deleteWorldChatMessage,
                onOpenSignIn = onOpenSignIn,
            )

            CommunityTab.FEED -> CommunityFeedTab(
                state = state,
                pillShape = pillShape,
                onSubmitPost = viewModel::submitPost,
                onDeletePost = viewModel::deletePost,
                onOpenSignIn = onOpenSignIn,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun CommunityProfileTab(
    state: CommunityUiState,
    pillShape: Shape,
    onSaveAndPublish: (String, String, String, String, List<String>, String, Boolean) -> Unit,
    onDeleteSolve: (Long) -> Unit,
    onOpenSignIn: () -> Unit,
    onOpenTimer: () -> Unit,
    onOpenAutoTrack: () -> Unit,
) {
    var displayName by remember { mutableStateOf(state.localProfile.displayName) }
    var handle by remember { mutableStateOf(state.localProfile.handle) }
    var headerTag by remember { mutableStateOf(state.localProfile.headerTag) }
    var bio by remember { mutableStateOf(state.localProfile.bio) }
    var customRole by remember { mutableStateOf(state.localProfile.customRoleTag) }
    var showSubDrawer by remember { mutableStateOf(false) }
    val selectedRoles = remember { mutableStateListOf<String>() }

    val usernameCooldownDays = state.localProfile.usernameCooldownDaysLeft()
    val displayNameCooldownDays = state.localProfile.displayNameCooldownDaysLeft()
    val isHeaderLocked = state.localProfile.isHeaderLocked || state.isMainFounder
    val isUsernameLocked = state.isMainFounder || (state.localProfile.handle.isNotBlank() && usernameCooldownDays > 0)
    val isDisplayNameLocked = state.isMainFounder || (state.localProfile.displayName.isNotBlank() && displayNameCooldownDays > 0)

    LaunchedEffect(
        state.localProfile.displayName,
        state.localProfile.handle,
        state.localProfile.headerTag,
        state.localProfile.bio,
        state.localProfile.customRoleTag,
        state.localProfile.roles,
        state.isMainFounder,
    ) {
        if (state.isMainFounder) {
            displayName = FounderRegistry.MAIN_FOUNDER_NAME
            handle = FounderRegistry.MAIN_FOUNDER_NAME
            headerTag = FounderRegistry.MAIN_FOUNDER_HEADER
        } else {
            if (displayName.isBlank() && state.localProfile.displayName.isNotBlank()) {
                displayName = state.localProfile.displayName
            }
            if (handle.isBlank() && state.localProfile.handle.isNotBlank()) {
                handle = state.localProfile.handle
            }
            if (headerTag.isBlank() && state.localProfile.headerTag.isNotBlank()) {
                headerTag = state.localProfile.headerTag
            }
        }
        if (bio.isBlank() && state.localProfile.bio.isNotBlank()) {
            bio = state.localProfile.bio
        }
        if (customRole.isBlank() && state.localProfile.customRoleTag.isNotBlank()) {
            customRole = state.localProfile.customRoleTag
        }
        if (selectedRoles.isEmpty() && state.localProfile.roles.isNotEmpty()) {
            selectedRoles.clear()
            selectedRoles.addAll(state.localProfile.roles.filterNot { DisplayRole.fromKey(it)?.isPrivileged == true })
        }
    }

    if (showSubDrawer) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSubDrawer = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Sm)
                    .testTag("sub_drawer_sheet"),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sub Drawer",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Pick your Sub speed tier & skill tags (max 5). Privileged roles like Founder are email-locked.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Surface(
                        shape = pillShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    ) {
                        Text(
                            text = "${selectedRoles.size}/5",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    DisplayRole.publicSubDrawerRoles.forEach { role ->
                        val isSelected = role.key in selectedRoles
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                if (isSelected) {
                                    selectedRoles.remove(role.key)
                                } else if (selectedRoles.size < 5) {
                                    selectedRoles.add(role.key)
                                }
                            },
                            label = { Text(role.label) },
                            shape = pillShape,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("sub_drawer_role_${role.key}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        )
                    }
                }

                if (state.isVerifiedFounder) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFFFC107).copy(alpha = 0.12f))
                            .border(1.dp, Color(0xFFFFC107).copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = Color(0xFFFFC107),
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Verified FOUNDER badge is automatically applied to your allowlisted account.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFFC107),
                        )
                    }
                }

                Button(
                    onClick = { showSubDrawer = false },
                    shape = pillShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .padding(bottom = SwiftCubeSpacing.Base)
                        .testTag("sub_drawer_done_btn"),
                ) {
                    Text("Done")
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 840.dp),
        contentPadding = PaddingValues(
            start = SwiftCubeSpacing.Base,
            end = SwiftCubeSpacing.Base,
            top = SwiftCubeSpacing.Sm,
            bottom = SwiftCubeSpacing.Xxl,
        ),
        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Base),
    ) {
        // Live Profile Flex Preview Card
        item {
            HairlinePanel {
                Column(
                    modifier = Modifier.padding(SwiftCubeSpacing.Base),
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = displayName.ifBlank { "Your Cuber Profile" },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (state.isVerifiedFounder) {
                                    Icon(
                                        imageVector = Icons.Outlined.Shield,
                                        contentDescription = "Verified Founder",
                                        tint = Color(0xFFFFC107),
                                        modifier = Modifier.size(18.dp),
                                    )
                                } else if (state.isSignedIn && state.localProfile.isSyncedToCloud) {
                                    Icon(
                                        imageVector = Icons.Outlined.Verified,
                                        contentDescription = "Synced profile",
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Text(
                                text = "@${handle.ifBlank { "guest_cuber" }}",
                                style = MonoCodeStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (headerTag.isNotBlank()) {
                                Text(
                                    text = headerTag,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (state.isVerifiedFounder) Color(0xFFFFC107) else MaterialTheme.colorScheme.secondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Surface(
                            shape = pillShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        ) {
                            Text(
                                text = "${state.stats.totalSolves} solves",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }

                    if (bio.isNotBlank()) {
                        Text(
                            text = bio,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (state.isVerifiedFounder || selectedRoles.isNotEmpty() || customRole.isNotBlank()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (state.isVerifiedFounder) {
                                FounderRoleBadge(shape = pillShape)
                            }
                            selectedRoles.filterNot { DisplayRole.fromKey(it)?.isPrivileged == true }.forEach { key ->
                                val label = DisplayRole.fromKey(key)?.badgeText ?: key.uppercase()
                                RoleBadge(label = label, shape = pillShape, accent = false)
                            }
                            if (customRole.isNotBlank()) {
                                RoleBadge(label = customRole.uppercase(), shape = pillShape, accent = true)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    ) {
                        ProfileStatTile("Best Single", state.stats.bestSingleMs, pillShape)
                        ProfileStatTile("Ao5", state.stats.ao5Ms, pillShape)
                        ProfileStatTile("Ao12", state.stats.ao12Ms, pillShape)
                        ProfileStatTile("Auto Track PB", state.stats.autoTrackPbMs, pillShape)
                    }
                }
            }
        }

        // Sign-in gate banner when signed out
        if (!state.isSignedIn) {
            item {
                HairlinePanel(borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)) {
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
                                text = "Google Sign-In required for Community profile",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(
                            text = "Sign in with Google to lock your permanent header, choose Sub Drawer roles, publish live stats, and join World Chat.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = onOpenSignIn,
                            shape = pillShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("profile_sign_in_gate_btn"),
                        ) {
                            Text("Sign In with Google")
                        }
                    }
                }
            }
        }

        // Edit Profile & Sub Drawer
        item {
            SectionHeader(title = "Edit Profile & Sub Drawer", trailing = "Max 5 roles")
            Spacer(modifier = Modifier.height(SwiftCubeSpacing.Sm))
            HairlinePanel {
                Column(
                    modifier = Modifier.padding(SwiftCubeSpacing.Base),
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                ) {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { if (!isDisplayNameLocked) displayName = it.take(40) },
                        enabled = state.isSignedIn && !isDisplayNameLocked,
                        label = {
                            Text(
                                when {
                                    state.isMainFounder -> "Display Name (Founder locked)"
                                    isDisplayNameLocked -> "Display Name (Locked · ${displayNameCooldownDays}d left)"
                                    else -> "Display Name (7-day cooldown)"
                                },
                            )
                        },
                        trailingIcon = if (isDisplayNameLocked) {
                            { Icon(Icons.Outlined.Lock, contentDescription = "Locked") }
                        } else null,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_display_name_input"),
                    )
                    OutlinedTextField(
                        value = handle,
                        onValueChange = { if (!isUsernameLocked) handle = it.removePrefix("@").take(16) },
                        enabled = state.isSignedIn && !isUsernameLocked,
                        label = {
                            Text(
                                when {
                                    state.isMainFounder -> "Username (Founder locked)"
                                    isUsernameLocked -> "Username (Locked · ${usernameCooldownDays}d left)"
                                    else -> "Username (30-day cooldown)"
                                },
                            )
                        },
                        prefix = { Text("@") },
                        trailingIcon = if (isUsernameLocked) {
                            { Icon(Icons.Outlined.Lock, contentDescription = "Locked") }
                        } else null,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_handle_input"),
                    )
                    OutlinedTextField(
                        value = headerTag,
                        onValueChange = { if (!isHeaderLocked) headerTag = it.take(40) },
                        enabled = state.isSignedIn && !isHeaderLocked,
                        label = {
                            Text(
                                if (isHeaderLocked) {
                                    "Profile Header (Permanent)"
                                } else {
                                    "Profile Header (Permanent once set)"
                                },
                            )
                        },
                        placeholder = { Text("e.g. SUB-12 · CFOP MAIN") },
                        trailingIcon = if (isHeaderLocked) {
                            { Icon(Icons.Outlined.Lock, contentDescription = "Permanent header") }
                        } else null,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_header_input"),
                    )
                    OutlinedTextField(
                        value = bio,
                        onValueChange = { bio = it.take(180) },
                        enabled = state.isSignedIn,
                        label = { Text("Bio / Main Cube") },
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_bio_input"),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Badge,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Sub Roles (${selectedRoles.size}/5)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        OutlinedButton(
                            onClick = { showSubDrawer = true },
                            enabled = state.isSignedIn,
                            shape = pillShape,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("community_open_sub_drawer_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sub Drawer")
                        }
                    }

                    if (state.isVerifiedFounder || selectedRoles.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (state.isVerifiedFounder) {
                                FounderRoleBadge(shape = pillShape)
                            }
                            selectedRoles.filterNot { DisplayRole.fromKey(it)?.isPrivileged == true }.forEach { key ->
                                val label = DisplayRole.fromKey(key)?.badgeText ?: key.uppercase()
                                RoleBadge(label = label, shape = pillShape, accent = false)
                            }
                        }
                    } else {
                        Text(
                            text = "Tap Sub Drawer to pick your speed tier (Sub-8 to Sub-60) and specialist badges.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    OutlinedTextField(
                        value = customRole,
                        onValueChange = { customRole = it.take(28) },
                        enabled = state.isSignedIn,
                        label = { Text("Custom Tag (optional, non-staff)") },
                        placeholder = { Text("e.g. Roux Main, Desk Cam") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_custom_role_input"),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    ) {
                        OutlinedButton(
                            onClick = {
                                val finalRoles = if (state.isVerifiedFounder) {
                                    (listOf(DisplayRole.FOUNDER.key) + selectedRoles).distinct().take(5)
                                } else {
                                    selectedRoles.toList()
                                }
                                onSaveAndPublish(displayName, handle, headerTag, bio, finalRoles, customRole, false)
                            },
                            enabled = state.isSignedIn && !state.isSaving,
                            shape = pillShape,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("save_profile_local_button"),
                        ) {
                            Text("Save Local")
                        }
                        Button(
                            onClick = {
                                if (state.isSignedIn) {
                                    val finalRoles = if (state.isVerifiedFounder) {
                                        (listOf(DisplayRole.FOUNDER.key) + selectedRoles).distinct().take(5)
                                    } else {
                                        selectedRoles.toList()
                                    }
                                    onSaveAndPublish(displayName, handle, headerTag, bio, finalRoles, customRole, true)
                                } else {
                                    onOpenSignIn()
                                }
                            },
                            enabled = !state.isSaving,
                            shape = pillShape,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("publish_profile_cloud_button"),
                        ) {
                            Text(if (state.isSignedIn) "Publish Live" else "Sign In & Publish")
                        }
                    }
                }
            }
        }

        // Recent Solves with Delete
        item {
            SectionHeader(title = "Recent Solves", trailing = "${state.recentSolves.size} shown")
        }

        if (state.recentSolves.isEmpty()) {
            item {
                HairlinePanel {
                    Column(
                        modifier = Modifier.padding(SwiftCubeSpacing.Base),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    ) {
                        EmptyStateBlock(
                            icon = Icons.Outlined.Timer,
                            title = "No solves recorded yet",
                            body = "Complete a solve on the Timer or Front-Cam Auto Track to populate your PB flex card and rankings.",
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                        ) {
                            Button(
                                onClick = onOpenTimer,
                                shape = pillShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                            ) {
                                Text("Open Timer")
                            }
                            OutlinedButton(
                                onClick = onOpenAutoTrack,
                                shape = pillShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                            ) {
                                Text("Auto Track")
                            }
                        }
                    }
                }
            }
        } else {
            item {
                HairlinePanel {
                    state.recentSolves.forEachIndexed { idx, solve ->
                        RecentSolveRow(
                            solve = solve,
                            onDelete = { onDeleteSolve(solve.id) },
                        )
                        if (idx < state.recentSolves.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommunityLeaderboardsTab(
    state: CommunityUiState,
    pillShape: Shape,
    onSelectEvent: (CommunityLeaderboardEvent) -> Unit,
    onOpenSignIn: () -> Unit,
) {
    val sorted = state.sortedLeaderboard()
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 840.dp),
        contentPadding = PaddingValues(
            start = SwiftCubeSpacing.Base,
            end = SwiftCubeSpacing.Base,
            top = SwiftCubeSpacing.Sm,
            bottom = SwiftCubeSpacing.Xxl,
        ),
        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Base),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                CommunityLeaderboardEvent.entries.forEach { event ->
                    val selected = state.selectedLeaderboardEvent == event
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectEvent(event) },
                        label = { Text(event.label) },
                        shape = pillShape,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("leaderboard_event_${event.key}"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    )
                }
            }
        }

        if (!state.isSignedIn || !state.cloudAvailable) {
            item {
                HairlinePanel {
                    Column(
                        modifier = Modifier.padding(SwiftCubeSpacing.Base),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    ) {
                        Text(
                            text = "Global rankings require Google Sign-In",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "SWIFT CUBE never displays fake cubers or simulated times. Sign in with Google to compare real times and display roles with the community.",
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
                                    .testTag("community_sign_in_cta"),
                            ) {
                                Text("Sign In with Google")
                            }
                        }
                    }
                }
            }
        }

        // Own local preview card
        item {
            val myTimeMs = when (state.selectedLeaderboardEvent) {
                CommunityLeaderboardEvent.THREE -> state.stats.bestSingleMs
                CommunityLeaderboardEvent.AUTO_TRACK -> state.stats.autoTrackPbMs
                CommunityLeaderboardEvent.TWO -> state.stats.bestTwoByTwoMs
            }
            HairlinePanel {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(SwiftCubeSpacing.Base),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Your ${state.selectedLeaderboardEvent.label} Best",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        Text(
                            text = state.localProfile.displayName.ifBlank { "You (local)" },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        text = myTimeMs?.let(CommunityProfileViewModel::formatCompactTime) ?: "—",
                        style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        if (state.isSignedIn && state.cloudAvailable) {
            item {
                SectionHeader(title = "Live Community Rankings", trailing = "${sorted.size} ranked")
            }
            if (sorted.isEmpty()) {
                item {
                    HairlinePanel {
                        EmptyStateBlock(
                            icon = Icons.Outlined.EmojiEvents,
                            title = "No live entries yet",
                            body = "Publish your profile from the Profile tab to claim the first verified spot on this board.",
                        )
                    }
                }
            } else {
                items(sorted.indices.toList(), key = { sorted[it].userId.ifBlank { "rank_$it" } }) { idx ->
                    val entry = sorted[idx]
                    LeaderboardRowCard(
                        rank = idx + 1,
                        profile = entry,
                        event = state.selectedLeaderboardEvent,
                        isSelf = entry.userId == state.signedInUid,
                        pillShape = pillShape,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CommunityFeedTab(
    state: CommunityUiState,
    pillShape: Shape,
    onSubmitPost: (String, CommunityLeaderboardEvent, Boolean) -> Unit,
    onDeletePost: (LocalCommunityPost) -> Unit,
    onOpenSignIn: () -> Unit,
) {
    var message by remember { mutableStateOf("") }
    var selectedEvent by remember { mutableStateOf(CommunityLeaderboardEvent.THREE) }
    var attachBestTime by remember { mutableStateOf(true) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 840.dp),
        contentPadding = PaddingValues(
            start = SwiftCubeSpacing.Base,
            end = SwiftCubeSpacing.Base,
            top = SwiftCubeSpacing.Sm,
            bottom = SwiftCubeSpacing.Xxl,
        ),
        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Base),
    ) {
        item {
            HairlinePanel {
                Column(
                    modifier = Modifier.padding(SwiftCubeSpacing.Base),
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    Text(
                        text = "Share a Solve Flex or PB",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it.take(400) },
                        label = { Text("What did you hit today?") },
                        placeholder = { Text("Sub-10 on desk front-cam! New PB.") },
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("community_post_input"),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        CommunityLeaderboardEvent.entries.forEach { ev ->
                            FilterChip(
                                selected = selectedEvent == ev,
                                onClick = { selectedEvent = ev },
                                label = { Text(ev.shortLabel) },
                                shape = pillShape,
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clickable { attachBestTime = !attachBestTime },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = attachBestTime,
                            onCheckedChange = { attachBestTime = it },
                        )
                        Text(
                            text = "Attach my best ${selectedEvent.label} time",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    ) {
                        if (!state.isSignedIn) {
                            OutlinedButton(
                                onClick = onOpenSignIn,
                                shape = pillShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                            ) {
                                Text("Sign In")
                            }
                        }
                        Button(
                            onClick = {
                                onSubmitPost(message, selectedEvent, attachBestTime)
                                if (message.isNotBlank()) message = ""
                            },
                            enabled = !state.isPosting,
                            shape = pillShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("community_post_submit"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Send,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (state.isSignedIn) "Post Live" else "Save Draft")
                        }
                    }
                }
            }
        }

        val posts = state.allPosts
        if (posts.isEmpty()) {
            item {
                HairlinePanel {
                    EmptyStateBlock(
                        icon = Icons.Outlined.Forum,
                        title = "Feed is quiet",
                        body = if (state.isSignedIn) {
                            "Share your latest PB or Auto Track run to start the community feed."
                        } else {
                            "No fake posts shown. Save a local draft above or sign in with Google to view live community posts."
                        },
                    )
                }
            }
        } else {
            items(posts, key = { it.id }) { post ->
                val canDelete = post.isDeviceDraft || (state.isSignedIn && (post.authorId == state.signedInUid || state.isVerifiedFounder))
                HairlinePanel {
                    Column(
                        modifier = Modifier.padding(SwiftCubeSpacing.Base),
                        verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = post.authorName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    if (post.isDeviceDraft) {
                                        RoleBadge(label = "DEVICE DRAFT", shape = pillShape, accent = true)
                                    }
                                }
                                if (post.authorHandle.isNotBlank()) {
                                    Text(
                                        text = "@${post.authorHandle}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (post.timeMs != null) {
                                Surface(
                                    shape = pillShape,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                ) {
                                    Text(
                                        text = CommunityProfileViewModel.formatCompactTime(post.timeMs),
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFeatureSettings = "tnum",
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }
                            if (canDelete) {
                                IconButton(
                                    onClick = { onDeletePost(post) },
                                    modifier = Modifier.testTag("delete_post_${post.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete post",
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }

                        if (post.authorRoles.isNotEmpty() || post.customRoleTag.isNotBlank()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                post.authorRoles.forEach { key ->
                                    if (key.equals("founder", ignoreCase = true)) {
                                        FounderRoleBadge(shape = pillShape)
                                    } else {
                                        val label = DisplayRole.fromKey(key)?.badgeText ?: key.uppercase()
                                        RoleBadge(label = label, shape = pillShape, accent = false)
                                    }
                                }
                                if (post.customRoleTag.isNotBlank()) {
                                    RoleBadge(label = post.customRoleTag.uppercase(), shape = pillShape, accent = true)
                                }
                            }
                        }

                        Text(
                            text = post.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LeaderboardRowCard(
    rank: Int,
    profile: CloudCommunityProfile,
    event: CommunityLeaderboardEvent,
    isSelf: Boolean,
    pillShape: Shape,
) {
    val timeMs = when (event) {
        CommunityLeaderboardEvent.THREE -> profile.bestSingleMs
        CommunityLeaderboardEvent.AUTO_TRACK -> profile.autoTrackPbMs
        CommunityLeaderboardEvent.TWO -> if (profile.bestAo5Ms > 0L) profile.bestAo5Ms else profile.bestSingleMs
    }
    HairlinePanel(
        borderColor = if (isSelf) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SwiftCubeSpacing.Base),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(pillShape)
                    .background(
                        if (rank <= 3) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "#$rank",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (rank <= 3) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = profile.displayName.ifBlank { profile.username },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "@${profile.username}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (profile.headerTag.isNotBlank()) {
                    Text(
                        text = profile.headerTag,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (profile.roles.any { it.equals("founder", ignoreCase = true) }) Color(0xFFFFC107) else MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (profile.roles.isNotEmpty() || profile.customRole.isNotBlank()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        profile.roles.take(3).forEach { key ->
                            if (key.equals("founder", ignoreCase = true)) {
                                FounderRoleBadge(shape = pillShape)
                            } else {
                                val label = DisplayRole.fromKey(key)?.badgeText ?: key.uppercase()
                                RoleBadge(label = label, shape = pillShape, accent = false)
                            }
                        }
                        if (profile.customRole.isNotBlank()) {
                            RoleBadge(label = profile.customRole.uppercase(), shape = pillShape, accent = true)
                        }
                    }
                }
            }
            Text(
                text = if (timeMs > 0L) CommunityProfileViewModel.formatCompactTime(timeMs) else "—",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun ProfileStatTile(
    label: String,
    timeMs: Long?,
    shape: Shape,
) {
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 96.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Text(
                text = timeMs?.let(CommunityProfileViewModel::formatCompactTime) ?: "—",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun FounderRoleBadge(shape: Shape) {
    val gold = Color(0xFFFFC107)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(gold.copy(alpha = 0.16f))
            .border(1.dp, gold.copy(alpha = 0.65f), shape)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = "FOUNDER",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = gold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RoleBadge(
    label: String,
    shape: Shape,
    accent: Boolean,
) {
    val bg = if (accent) {
        MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val border = if (accent) {
        MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }
    val fg = if (accent) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
    Box(
        modifier = Modifier
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RecentSolveRow(
    solve: SolveRecord,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = SwiftCubeSpacing.Base, end = SwiftCubeSpacing.Xs, top = SwiftCubeSpacing.Sm, bottom = SwiftCubeSpacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = solve.formattedResult(TimePrecision.CENTISECONDS),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = CubeEvent.fromId(solve.eventId).shortLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
                if (solve.note.contains("AR Camera", ignoreCase = true) || solve.note.contains("Auto Track", ignoreCase = true)) {
                    Text(
                        text = "AUTO TRACK",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            if (solve.scramble.isNotBlank()) {
                Text(
                    text = solve.scramble,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(
            onClick = onDelete,
            modifier = Modifier.testTag("delete_solve_${solve.id}"),
        ) {
            Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = "Delete solve",
                tint = MaterialTheme.colorScheme.error,
            )
        }
    }
}
