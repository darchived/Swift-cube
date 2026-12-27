package com.example.social

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.cloud.CloudCommunityPost
import com.example.cloud.CloudCommunityProfile
import com.example.cloud.SwiftCubeCloudRepository
import com.example.timer.data.SolveRepository
import com.example.timer.model.SolveRecord
import com.example.timer.model.StatisticsCalculator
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
    val localProfile: LocalCommunityProfile = LocalCommunityProfile(),
    val stats: CommunityStatsSummary = CommunityStatsSummary(),
    val recentSolves: List<SolveRecord> = emptyList(),
    val leaderboardProfiles: List<CloudCommunityProfile> = emptyList(),
    val cloudPosts: List<LocalCommunityPost> = emptyList(),
    val localDraftPosts: List<LocalCommunityPost> = emptyList(),
    val isSaving: Boolean = false,
    val isPosting: Boolean = false,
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
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        CommunityUiState(cloudAvailable = cloudRepository != null)
    )
    val uiState: StateFlow<CommunityUiState> = _uiState.asStateFlow()

    private var cloudObserveJob: Job? = null
    private var accountUid: String? = null
    private var accountUsername: String? = null
    private var accountDisplayName: String? = null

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
                _uiState.update { it.copy(stats = summary, recentSolves = recent) }
            }
        }
    }

    fun bindAccount(uid: String?, username: String?, displayName: String?) {
        val changed = accountUid != uid || accountUsername != username || accountDisplayName != displayName
        accountUid = uid
        accountUsername = username
        accountDisplayName = displayName

        _uiState.update { state ->
            val current = state.localProfile
            state.copy(
                isSignedIn = !uid.isNullOrBlank(),
                signedInUid = uid,
                localProfile = current.copy(
                    userId = uid ?: current.userId,
                    handle = current.handle.ifBlank { username.orEmpty() },
                    displayName = current.displayName.ifBlank { displayName.orEmpty() },
                ),
            )
        }

        if (!changed) return
        cloudObserveJob?.cancel()
        if (uid.isNullOrBlank() || cloudRepository == null) {
            _uiState.update { it.copy(leaderboardProfiles = emptyList(), cloudPosts = emptyList()) }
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
    ) {
        val currentStats = _uiState.value.stats
        val cleanName = displayName.trim().take(40).ifBlank { accountDisplayName.orEmpty().ifBlank { "Cuber" } }
        val cleanHandle = handle.trim().removePrefix("@").take(16).ifBlank { accountUsername.orEmpty() }
        val cleanBio = bio.trim().take(180)
        val cleanCustomRole = customRoleTag.trim().take(28)
        val cleanRoles = selectedRoleKeys.distinct().take(5)
        val now = System.currentTimeMillis()

        val updatedProfile = LocalCommunityProfile(
            userId = accountUid.orEmpty(),
            handle = cleanHandle,
            displayName = cleanName,
            bio = cleanBio,
            roles = cleanRoles,
            customRoleTag = cleanCustomRole,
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
                    username = cleanHandle.ifBlank { "cuber" },
                    displayName = cleanName,
                    bio = cleanBio,
                    mainEvent = "3×3×3",
                    roles = cleanRoles,
                    customRole = cleanCustomRole,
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
                                statusMessage = "Profile & roles published to Community.",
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
                    "Profile & display roles saved on this device."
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
            } else if (!accountUid.isNullOrBlank() && post.authorId == accountUid && cloudRepository != null) {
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
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return CommunityProfileViewModel(
                    communityRepository = communityRepository,
                    solveRepository = solveRepository,
                    cloudRepository = cloudRepository,
                ) as T
            }
        }
    }
}
