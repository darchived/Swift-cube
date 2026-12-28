package com.example.social

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.assistant.AssistantContextSnapshot
import com.example.assistant.AssistantProvider
import com.example.cloud.CloudCommunityPost
import com.example.cloud.CloudCommunityProfile
import com.example.cloud.CloudWorldChatMessage
import com.example.cloud.SwiftCubeCloudRepository
import com.example.timer.data.SolveRepository
import com.example.timer.model.SolveRecord
import com.example.timer.model.StatisticsCalculator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CommunityUiState(
    val selectedTab: CommunityTab = CommunityTab.PROFILE,
    val selectedLeaderboardEvent: CommunityLeaderboardEvent = CommunityLeaderboardEvent.THREE,
    val isSignedIn: Boolean = false,
    val cloudAvailable: Boolean = false,
    val signedInUid: String? = null,
    val signedInEmail: String? = null,
    val isVerifiedFounder: Boolean = false,
    val isMainFounder: Boolean = false,
    val localProfile: LocalCommunityProfile = LocalCommunityProfile(),
    val stats: CommunityStatsSummary = CommunityStatsSummary(),
    val recentSolves: List<SolveRecord> = emptyList(),
    val leaderboardProfiles: List<CloudCommunityProfile> = emptyList(),
    val cloudPosts: List<LocalCommunityPost> = emptyList(),
    val localDraftPosts: List<LocalCommunityPost> = emptyList(),
    val worldChatMessages: List<WorldChatItem> = emptyList(),
    val isSaving: Boolean = false,
    val isPosting: Boolean = false,
    val isSendingChat: Boolean = false,
    val isAskingSwiftAi: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
) {
    val allPosts: List<LocalCommunityPost>
        get() = (cloudPosts + localDraftPosts)
            .distinctBy { it.id }
            .sortedByDescending { it.createdAtEpochMs }

    fun sortedLeaderboard(): List<CloudCommunityProfile> = when (selectedLeaderboardEvent) {
        CommunityLeaderboardEvent.THREE -> leaderboardProfiles
            .filter { it.bestSingleMs > 0L }
            .sortedBy { it.bestSingleMs }

        CommunityLeaderboardEvent.AUTO_TRACK -> leaderboardProfiles
            .filter { it.autoTrackPbMs > 0L }
            .sortedBy { it.autoTrackPbMs }

        CommunityLeaderboardEvent.TWO -> leaderboardProfiles
            .filter { it.bestAo5Ms > 0L || it.bestSingleMs > 0L }
            .sortedBy { if (it.bestAo5Ms > 0L) it.bestAo5Ms else it.bestSingleMs }
    }
}

class CommunityProfileViewModel(
    private val communityRepository: CommunityPreferencesRepository,
    private val solveRepository: SolveRepository,
    private val cloudRepository: SwiftCubeCloudRepository?,
    private val assistantProvider: AssistantProvider? = null,
    private val nowMsProvider: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        CommunityUiState(cloudAvailable = cloudRepository != null)
    )
    val uiState: StateFlow<CommunityUiState> = _uiState.asStateFlow()

    private var cloudObserveJob: Job? = null
    private var accountUid: String? = null
    private var accountUsername: String? = null
    private var accountDisplayName: String? = null
    private var accountEmail: String? = null
    private var accountEmailVerified: Boolean = false

    init {
        viewModelScope.launch {
            communityRepository.localProfileFlow.collect { saved ->
                _uiState.update { state ->
                    val fallbackName = accountDisplayName.orEmpty().ifBlank { saved.displayName }
                    val fallbackHandle = accountUsername.orEmpty().ifBlank { saved.handle }
                    state.copy(
                        localProfile = saved.copy(
                            userId = accountUid ?: saved.userId,
                            displayName = saved.displayName.ifBlank { fallbackName },
                            handle = saved.handle.ifBlank { fallbackHandle },
                        ),
                    )
                }
            }
        }
        viewModelScope.launch {
            communityRepository.localDraftPostsFlow.collect { drafts ->
                _uiState.update { it.copy(localDraftPosts = drafts) }
            }
        }
        viewModelScope.launch {
            combine(
                solveRepository.solvesForEvent("333"),
                solveRepository.solvesForEvent("222"),
            ) { threeSolves, twoSolves ->
                val threeStats = StatisticsCalculator.calculate(threeSolves)
                val twoStats = StatisticsCalculator.calculate(twoSolves)
                val autoTrackBest = threeSolves
                    .filter { it.note.contains("AR Camera", ignoreCase = true) || it.note.contains("Auto Track", ignoreCase = true) }
                    .mapNotNull { it.effectiveMs }
                    .minOrNull()
                val summary = CommunityStatsSummary(
                    bestSingleMs = threeStats.bestSingleMs,
                    ao5Ms = threeStats.bestAo5Ms ?: threeStats.currentAo5Ms,
                    ao12Ms = threeStats.bestAo12Ms ?: threeStats.currentAo12Ms,
                    autoTrackPbMs = autoTrackBest,
                    bestTwoByTwoMs = twoStats.bestSingleMs,
                    totalSolves = threeSolves.size + twoSolves.size,
                )
                val recent = (threeSolves + twoSolves)
                    .sortedByDescending { it.timestampMs }
                    .take(15)
                summary to recent
            }.collect { (summary, recent) ->
                val prevTotal = _uiState.value.stats.totalSolves
                val prevBest = _uiState.value.stats.bestSingleMs
                _uiState.update { it.copy(stats = summary, recentSolves = recent) }
                val uid = accountUid
                val prof = _uiState.value.localProfile
                val statsChanged = summary.totalSolves != prevTotal || summary.bestSingleMs != prevBest
                if (statsChanged && !uid.isNullOrBlank() && cloudRepository != null && (prof.isSyncedToCloud || _uiState.value.isVerifiedFounder)) {
                    val verifiedEmail = if (accountEmailVerified) accountEmail else null
                    val dto = CloudCommunityProfile(
                        userId = uid,
                        username = prof.handle.ifBlank { accountUsername.orEmpty().ifBlank { "cuber" } },
                        displayName = prof.displayName.ifBlank { accountDisplayName.orEmpty().ifBlank { "Cuber" } },
                        bio = prof.bio,
                        headerTag = prof.headerTag,
                        mainEvent = "3×3×3",
                        roles = FounderRegistry.sanitizeRolesForUser(prof.roles, verifiedEmail),
                        customRole = prof.customRoleTag,
                        usernameChangedAtMs = prof.usernameChangedAtMs,
                        displayNameChangedAtMs = prof.displayNameChangedAtMs,
                        bestSingleMs = summary.bestSingleMs ?: 0L,
                        bestAo5Ms = summary.ao5Ms ?: 0L,
                        bestAo12Ms = summary.ao12Ms ?: 0L,
                        autoTrackPbMs = summary.autoTrackPbMs ?: 0L,
                        totalSolves = summary.totalSolves.toLong(),
                    )
                    viewModelScope.launch {
                        cloudRepository.upsertCommunityProfile(dto)
                    }
                }
            }
        }
    }

    fun bindAccount(
        uid: String?,
        username: String?,
        displayName: String?,
        email: String? = null,
        emailVerified: Boolean = false,
    ) {
        val changed = accountUid != uid ||
            accountUsername != username ||
            accountDisplayName != displayName ||
            accountEmail != email ||
            accountEmailVerified != emailVerified
        accountUid = uid
        accountUsername = username
        accountDisplayName = displayName
        accountEmail = email
        accountEmailVerified = emailVerified

        val verifiedFounder = !uid.isNullOrBlank() && emailVerified && FounderRegistry.isFounderEmail(email)
        val mainFounder = verifiedFounder && FounderRegistry.isMainFounder(email)

        _uiState.update { state ->
            val current = state.localProfile
            val autoRoles = if (verifiedFounder) {
                (listOf(DisplayRole.FOUNDER.key) + current.roles).distinct().take(5)
            } else {
                FounderRegistry.sanitizeRolesForUser(current.roles, null)
            }
            val autoName = if (mainFounder) FounderRegistry.MAIN_FOUNDER_NAME else current.displayName.ifBlank { displayName.orEmpty() }
            val autoHandle = if (mainFounder) FounderRegistry.MAIN_FOUNDER_NAME else current.handle.ifBlank { username.orEmpty() }
            val autoHeader = if (mainFounder) FounderRegistry.MAIN_FOUNDER_HEADER else current.headerTag
            state.copy(
                isSignedIn = !uid.isNullOrBlank(),
                signedInUid = uid,
                signedInEmail = email,
                isVerifiedFounder = verifiedFounder,
                isMainFounder = mainFounder,
                localProfile = current.copy(
                    userId = uid ?: current.userId,
                    handle = autoHandle,
                    displayName = autoName,
                    headerTag = autoHeader,
                    roles = autoRoles,
                ),
            )
        }

        if (!changed) return
        cloudObserveJob?.cancel()
        if (uid.isNullOrBlank() || cloudRepository == null) {
            _uiState.update {
                it.copy(
                    leaderboardProfiles = emptyList(),
                    cloudPosts = emptyList(),
                    worldChatMessages = emptyList(),
                )
            }
            return
        }

        cloudObserveJob = viewModelScope.launch {
            launch {
                cloudRepository.observeCommunityProfiles(limitCount = 50L)
                    .catch { err ->
                        _uiState.update {
                            it.copy(errorMessage = err.message ?: "Unable to load community leaderboards.")
                        }
                    }
                    .collect { profiles ->
                        _uiState.update { it.copy(leaderboardProfiles = profiles) }
                    }
            }
            launch {
                cloudRepository.observeCommunityPosts(limitCount = 50L)
                    .catch { err ->
                        _uiState.update {
                            it.copy(errorMessage = err.message ?: "Unable to load community feed.")
                        }
                    }
                    .collect { posts ->
                        val mapped = posts.map { dto ->
                            LocalCommunityPost(
                                id = dto.id,
                                authorId = dto.authorUid,
                                authorName = dto.authorDisplayName.ifBlank { dto.authorUsername.ifBlank { "Cuber" } },
                                authorHandle = dto.authorUsername,
                                authorRoles = dto.authorRoles,
                                customRoleTag = "",
                                message = dto.message,
                                eventKey = when {
                                    dto.eventLabel.contains("Auto", ignoreCase = true) -> CommunityLeaderboardEvent.AUTO_TRACK.key
                                    dto.eventLabel.contains("2×2", ignoreCase = true) || dto.eventLabel.contains("2x2", ignoreCase = true) -> CommunityLeaderboardEvent.TWO.key
                                    else -> CommunityLeaderboardEvent.THREE.key
                                },
                                timeMs = parseTimeLabelToMs(dto.resultLabel),
                                createdAtEpochMs = dto.timestampMs,
                                isDeviceDraft = false,
                            )
                        }
                        _uiState.update { it.copy(cloudPosts = mapped) }
                    }
            }
            launch {
                cloudRepository.observeWorldChatMessages(limitCount = 80L)
                    .catch { err ->
                        _uiState.update {
                            it.copy(errorMessage = err.message ?: "Unable to load World Chat.")
                        }
                    }
                    .collect { messages ->
                        val mapped = messages.map { dto ->
                            WorldChatItem(
                                id = dto.id,
                                senderUid = dto.senderUid,
                                senderUsername = dto.senderUsername,
                                senderDisplayName = dto.senderDisplayName,
                                senderRoles = dto.senderRoles,
                                text = dto.text,
                                isAiMessage = dto.aiMessage,
                                replyTag = dto.replyTag,
                                timestampMs = dto.timestampMs,
                            )
                        }
                        _uiState.update { it.copy(worldChatMessages = mapped) }
                    }
            }
        }
    }

    fun selectTab(tab: CommunityTab) {
        _uiState.update { it.copy(selectedTab = tab, errorMessage = null) }
    }

    fun selectLeaderboardEvent(event: CommunityLeaderboardEvent) {
        _uiState.update { it.copy(selectedLeaderboardEvent = event) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    fun saveAndPublishProfile(
        displayName: String,
        handle: String,
        bio: String,
        selectedRoleKeys: List<String>,
        customRoleTag: String,
        publishToCloud: Boolean,
        headerTag: String = _uiState.value.localProfile.headerTag,
    ) {
        val state = _uiState.value
        val existing = state.localProfile
        val now = nowMsProvider()
        val verifiedEmail = if (accountEmailVerified) accountEmail else null
        val isFounder = FounderRegistry.isFounderEmail(verifiedEmail)
        val isMainFounder = isFounder && FounderRegistry.isMainFounder(verifiedEmail)

        // Require Google Sign-In for cloud publishing
        if (publishToCloud && !state.isSignedIn) {
            _uiState.update { it.copy(errorMessage = "Sign in with Google to save and publish your Community profile.") }
            return
        }

        val currentStats = state.stats
        val requestedName = if (isMainFounder) {
            FounderRegistry.MAIN_FOUNDER_NAME
        } else {
            displayName.trim().take(40).ifBlank { existing.displayName.ifBlank { accountDisplayName.orEmpty().ifBlank { "Cuber" } } }
        }
        val requestedHandle = if (isMainFounder) {
            FounderRegistry.MAIN_FOUNDER_NAME
        } else {
            handle.trim().removePrefix("@").take(16).ifBlank { existing.handle.ifBlank { accountUsername.orEmpty() } }
        }

        // Enforce 30-day username cooldown
        val handleChanging = existing.handle.isNotBlank() && !requestedHandle.equals(existing.handle, ignoreCase = true)
        if (handleChanging && existing.usernameCooldownDaysLeft(now) > 0) {
            val days = existing.usernameCooldownDaysLeft(now)
            _uiState.update { it.copy(errorMessage = "Username is locked for $days more day(s) (30-day cooldown).") }
            return
        }

        // Enforce 7-day display name cooldown
        val nameChanging = existing.displayName.isNotBlank() && requestedName != existing.displayName
        if (nameChanging && existing.displayNameCooldownDaysLeft(now) > 0) {
            val days = existing.displayNameCooldownDaysLeft(now)
            _uiState.update { it.copy(errorMessage = "Display name is locked for $days more day(s) (7-day cooldown).") }
            return
        }

        // Permanent header tag once set (cannot be edited afterwards)
        val finalHeader = when {
            isMainFounder -> FounderRegistry.MAIN_FOUNDER_HEADER
            existing.isHeaderLocked -> existing.headerTag
            else -> headerTag.trim().take(40)
        }

        // Strict anti-spoof role sanitization: regular users can NEVER equip Founder/Admin/Mod/Swift AI
        val cleanRoles = FounderRegistry.sanitizeRolesForUser(selectedRoleKeys, verifiedEmail)
        val cleanBio = bio.trim().take(180)
        val cleanCustomRole = customRoleTag.trim().take(28).let { raw ->
            if (!isFounder && FounderRegistry.RESERVED_PRIVILEGED_KEYS.any { raw.contains(it, ignoreCase = true) }) "" else raw
        }

        val updatedProfile = LocalCommunityProfile(
            userId = accountUid.orEmpty(),
            handle = requestedHandle,
            displayName = requestedName,
            headerTag = finalHeader,
            bio = cleanBio,
            roles = cleanRoles,
            customRoleTag = cleanCustomRole,
            usernameChangedAtMs = if (handleChanging || (existing.usernameChangedAtMs == 0L && requestedHandle.isNotBlank())) now else existing.usernameChangedAtMs,
            displayNameChangedAtMs = if (nameChanging || (existing.displayNameChangedAtMs == 0L && requestedName.isNotBlank())) now else existing.displayNameChangedAtMs,
            bestSingleMs = currentStats.bestSingleMs,
            ao5Ms = currentStats.ao5Ms,
            ao12Ms = currentStats.ao12Ms,
            autoTrackPbMs = currentStats.autoTrackPbMs,
            bestTwoByTwoMs = currentStats.bestTwoByTwoMs,
            totalSolves = currentStats.totalSolves,
            updatedAtEpochMs = now,
            isSyncedToCloud = false,
        )

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, statusMessage = null, errorMessage = null) }
            communityRepository.saveLocalProfile(updatedProfile)

            if (publishToCloud && !accountUid.isNullOrBlank() && cloudRepository != null) {
                val cloudDto = CloudCommunityProfile(
                    userId = accountUid.orEmpty(),
                    username = requestedHandle.ifBlank { "cuber" },
                    displayName = requestedName,
                    bio = cleanBio,
                    headerTag = finalHeader,
                    mainEvent = "3×3×3",
                    roles = cleanRoles,
                    customRole = cleanCustomRole,
                    usernameChangedAtMs = updatedProfile.usernameChangedAtMs,
                    displayNameChangedAtMs = updatedProfile.displayNameChangedAtMs,
                    bestSingleMs = currentStats.bestSingleMs ?: 0L,
                    bestAo5Ms = currentStats.ao5Ms ?: 0L,
                    bestAo12Ms = currentStats.ao12Ms ?: 0L,
                    autoTrackPbMs = currentStats.autoTrackPbMs ?: 0L,
                    totalSolves = currentStats.totalSolves.toLong(),
                )
                cloudRepository.upsertCommunityProfile(cloudDto)
                    .onSuccess {
                        communityRepository.saveLocalProfile(updatedProfile.copy(isSyncedToCloud = true))
                        _uiState.update {
                            it.copy(
                                isSaving = false,
                                statusMessage = if (isFounder) {
                                    "Founder profile & Sub roles published."
                                } else {
                                    "Profile & Sub roles published to Community."
                                },
                            )
                        }
                    }
                    .onFailure { err ->
                        _uiState.update {
                            it.copy(
                                isSaving = false,
                                errorMessage = "Saved on device. Cloud sync failed: ${err.message ?: "offline"}",
                            )
                        }
                    }
            } else {
                val msg = if (publishToCloud) {
                    "Saved locally. Sign in with Google to publish globally."
                } else {
                    "Profile & Sub roles saved on this device."
                }
                _uiState.update { it.copy(isSaving = false, statusMessage = msg) }
            }
        }
    }

    fun submitPost(
        message: String,
        event: CommunityLeaderboardEvent,
        attachBestTime: Boolean,
    ) {
        val trimmed = message.trim().take(400)
        if (trimmed.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Write a short message or PB update first.") }
            return
        }
        val state = _uiState.value
        val profile = state.localProfile
        val stats = state.stats
        val attachedTimeMs = if (attachBestTime) {
            when (event) {
                CommunityLeaderboardEvent.THREE -> stats.bestSingleMs
                CommunityLeaderboardEvent.AUTO_TRACK -> stats.autoTrackPbMs
                CommunityLeaderboardEvent.TWO -> stats.bestTwoByTwoMs
            }
        } else {
            null
        }
        val resultLabel = attachedTimeMs?.let(::formatCompactTime).orEmpty()
        val now = System.currentTimeMillis()
        val postId = "post_${now}_${(profile.handle.ifBlank { "cuber" }).take(6).replace(Regex("[^a-zA-Z0-9]"), "")}"
        val uid = accountUid

        viewModelScope.launch {
            _uiState.update { it.copy(isPosting = true, statusMessage = null, errorMessage = null) }
            if (!uid.isNullOrBlank() && cloudRepository != null) {
                val dto = CloudCommunityPost(
                    authorUid = uid,
                    authorUsername = profile.handle.ifBlank { accountUsername.orEmpty().ifBlank { "cuber" } },
                    authorDisplayName = profile.displayName.ifBlank { accountDisplayName.orEmpty().ifBlank { "Cuber" } },
                    authorRoles = profile.normalizedRoles(5),
                    eventLabel = event.label,
                    message = trimmed,
                    resultLabel = resultLabel,
                    scramble = "",
                    timestampMs = now,
                )
                cloudRepository.createCommunityPost(postId, dto)
                    .onSuccess {
                        _uiState.update { it.copy(isPosting = false, statusMessage = "Posted to Community feed.") }
                    }
                    .onFailure { err ->
                        saveDraftPost(postId, profile, trimmed, event, attachedTimeMs, now)
                        _uiState.update {
                            it.copy(
                                isPosting = false,
                                errorMessage = "Saved as Device Draft (${err.message ?: "offline"}).",
                            )
                        }
                    }
            } else {
                saveDraftPost(postId, profile, trimmed, event, attachedTimeMs, now)
                _uiState.update {
                    it.copy(
                        isPosting = false,
                        statusMessage = "Saved as Device Draft. Sign in with Google to publish live.",
                    )
                }
            }
        }
    }

    private suspend fun saveDraftPost(
        postId: String,
        profile: LocalCommunityProfile,
        message: String,
        event: CommunityLeaderboardEvent,
        timeMs: Long?,
        nowMs: Long,
    ) {
        val draft = LocalCommunityPost(
            id = postId,
            authorId = accountUid ?: "local_device",
            authorName = profile.displayName.ifBlank { "You" },
            authorHandle = profile.handle.ifBlank { "local" },
            authorRoles = profile.normalizedRoles(5),
            customRoleTag = profile.customRoleTag,
            message = message,
            eventKey = event.key,
            timeMs = timeMs,
            createdAtEpochMs = nowMs,
            isDeviceDraft = true,
        )
        val updated = (listOf(draft) + _uiState.value.localDraftPosts).take(40)
        communityRepository.saveLocalDraftPosts(updated)
    }

    fun deletePost(post: LocalCommunityPost) {
        viewModelScope.launch {
            if (post.isDeviceDraft) {
                val updated = _uiState.value.localDraftPosts.filterNot { it.id == post.id }
                communityRepository.saveLocalDraftPosts(updated)
                _uiState.update { it.copy(statusMessage = "Device draft deleted.") }
            } else if (!accountUid.isNullOrBlank() && (post.authorId == accountUid || _uiState.value.isVerifiedFounder) && cloudRepository != null) {
                cloudRepository.deleteCommunityPost(post.id)
                    .onSuccess {
                        _uiState.update { it.copy(statusMessage = "Post removed from Community feed.") }
                    }
                    .onFailure { err ->
                        _uiState.update { it.copy(errorMessage = err.message ?: "Unable to delete post.") }
                    }
            }
        }
    }

    fun sendWorldChatMessage(rawText: String) {
        val text = rawText.trim().take(600)
        if (text.isEmpty()) return
        val state = _uiState.value
        val uid = accountUid
        if (uid.isNullOrBlank() || cloudRepository == null) {
            _uiState.update { it.copy(errorMessage = "Sign in with Google to chat in World Chat.") }
            return
        }
        val profile = state.localProfile
        val verifiedEmail = if (accountEmailVerified) accountEmail else null
        val safeRoles = FounderRegistry.sanitizeRolesForUser(profile.roles, verifiedEmail)
        val now = nowMsProvider()
        val msgId = "chat_${now}_${uid.take(6)}"

        viewModelScope.launch {
            _uiState.update { it.copy(isSendingChat = true, errorMessage = null) }
            val dto = CloudWorldChatMessage(
                senderUid = uid,
                senderUsername = profile.handle.ifBlank { accountUsername.orEmpty().ifBlank { "cuber" } },
                senderDisplayName = profile.displayName.ifBlank { accountDisplayName.orEmpty().ifBlank { "Cuber" } },
                senderRoles = safeRoles,
                text = text,
                aiMessage = false,
                replyTag = "",
                timestampMs = now,
            )
            cloudRepository.sendWorldChatMessage(msgId, dto)
                .onSuccess {
                    _uiState.update { it.copy(isSendingChat = false) }
                    if (text.contains("@swift", ignoreCase = true)) {
                        val cleanedPrompt = text.replace(Regex("(?i)@swift"), "").trim().ifBlank { text }
                        askSwiftInWorldChat(cleanedPrompt)
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSendingChat = false,
                            errorMessage = err.message ?: "Failed to send chat message.",
                        )
                    }
                }
        }
    }

    fun askSwiftInWorldChat(promptText: String) {
        val prompt = promptText.trim().take(400)
        if (prompt.isEmpty()) return
        val state = _uiState.value
        val uid = accountUid
        val provider = assistantProvider
        if (uid.isNullOrBlank() || cloudRepository == null || provider == null) {
            _uiState.update { it.copy(errorMessage = "Sign in with Google to ask live @Swift AI.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isAskingSwiftAi = true, errorMessage = null) }
            try {
                val stats = state.stats
                val ctx = AssistantContextSnapshot(
                    eventLabel = "World Chat",
                    sessionName = "Community",
                    totalSolves = stats.totalSolves,
                    bestSingleFormatted = stats.bestSingleMs?.let(::formatCompactTime),
                    ao5Formatted = stats.ao5Ms?.let(::formatCompactTime),
                    ao12Formatted = stats.ao12Ms?.let(::formatCompactTime),
                )
                val reply = provider.respond(
                    prompt = "Reply briefly (max 2-3 sentences) in SWIFT CUBE World Chat as Swift AI to: $prompt",
                    context = ctx,
                )
                val replyId = "swift_${nowMsProvider()}_${uid.take(6)}"
                val aiDto = CloudWorldChatMessage(
                    senderUid = uid,
                    senderUsername = "swift_ai",
                    senderDisplayName = "Swift AI",
                    senderRoles = listOf("swift_ai"),
                    text = reply.text.trim().take(600),
                    aiMessage = true,
                    replyTag = if (reply.isOfflineReply) "offline-fallback" else "gemini-live",
                    timestampMs = nowMsProvider(),
                )
                cloudRepository.sendWorldChatMessage(replyId, aiDto)
                    .onFailure { err ->
                        _uiState.update { it.copy(errorMessage = err.message ?: "Could not post Swift AI reply.") }
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.message ?: "Swift AI is unavailable right now.") }
            } finally {
                _uiState.update { it.copy(isAskingSwiftAi = false) }
            }
        }
    }

    fun deleteWorldChatMessage(message: WorldChatItem) {
        val uid = accountUid ?: return
        if (cloudRepository == null) return
        if (message.senderUid != uid && !_uiState.value.isVerifiedFounder) return
        viewModelScope.launch {
            cloudRepository.deleteWorldChatMessage(message.id)
                .onFailure { err ->
                    _uiState.update { it.copy(errorMessage = err.message ?: "Unable to delete message.") }
                }
        }
    }

    fun deleteSolve(solveId: Long) {
        viewModelScope.launch {
            solveRepository.deleteSolve(solveId)
            _uiState.update { it.copy(statusMessage = "Solve deleted from history.") }
        }
    }

    companion object {
        fun formatCompactTime(ms: Long): String {
            val totalCs = (ms / 10L).coerceAtLeast(0L)
            val minutes = totalCs / 6000L
            val seconds = (totalCs % 6000L) / 100L
            val centis = totalCs % 100L
            return if (minutes > 0L) {
                "$minutes:${seconds.toString().padStart(2, '0')}.${centis.toString().padStart(2, '0')}"
            } else {
                "$seconds.${centis.toString().padStart(2, '0')}"
            }
        }

        private fun parseTimeLabelToMs(label: String): Long? {
            val clean = label.trim()
            if (clean.isEmpty()) return null
            return runCatching {
                if (clean.contains(':')) {
                    val parts = clean.split(':')
                    val mins = parts[0].toLong()
                    val secs = parts[1].toDouble()
                    ((mins * 60.0 + secs) * 1000.0).toLong()
                } else {
                    (clean.toDouble() * 1000.0).toLong()
                }
            }.getOrNull()
        }

        fun Factory(
            communityRepository: CommunityPreferencesRepository,
            solveRepository: SolveRepository,
            cloudRepository: SwiftCubeCloudRepository?,
            assistantProvider: AssistantProvider? = null,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return CommunityProfileViewModel(
                    communityRepository = communityRepository,
                    solveRepository = solveRepository,
                    cloudRepository = cloudRepository,
                    assistantProvider = assistantProvider,
                ) as T
            }
        }
    }
}
