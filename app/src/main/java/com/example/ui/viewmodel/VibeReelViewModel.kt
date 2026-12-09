package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.FeedMode
import com.example.data.model.MainTab
import com.example.data.model.Reel
import com.example.data.model.ReelComment
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.repository.VibeReelRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

fun Reel.creatorFollowKey(): String {
    val cleanHandle = creatorHandle.removePrefix("@").replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
    return "${cleanHandle}_${userId}".take(128)
}

@OptIn(ExperimentalCoroutinesApi::class)
class VibeReelViewModel(
    private val repository: VibeReelRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(MainTab.FEED)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _feedMode = MutableStateFlow(FeedMode.FOR_YOU)
    val feedMode: StateFlow<FeedMode> = _feedMode.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedHashtag = MutableStateFlow("All")
    val selectedHashtag: StateFlow<String> = _selectedHashtag.asStateFlow()

    private val _activeCommentReelId = MutableStateFlow<String?>(null)
    val activeCommentReelId: StateFlow<String?> = _activeCommentReelId.asStateFlow()

    private val _showCreateSheet = MutableStateFlow(false)
    val showCreateSheet: StateFlow<Boolean> = _showCreateSheet.asStateFlow()

    private val _isPublishing = MutableStateFlow(false)
    val isPublishing: StateFlow<Boolean> = _isPublishing.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    val userProfile: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .catch { error ->
            unwrapFirestoreError(error, "Error observing profile")
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val publicReelsState: StateFlow<UiState<List<Reel>>> = repository.observePublicReels()
        .map<List<Reel>, UiState<List<Reel>>> { UiState.Success(it) }
        .catch { error ->
            val msg = unwrapFirestoreError(error, "Error observing reels")
            emit(UiState.Error(msg))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val myReels: StateFlow<List<Reel>> = repository.observeMyReels(currentUserId)
        .catch { error ->
            unwrapFirestoreError(error, "Error observing user reels")
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val likedReelIds: StateFlow<Set<String>> = repository.observeLikedReelIds(currentUserId)
        .catch { error ->
            unwrapFirestoreError(error, "Error observing likes")
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptySet())

    val savedReelIds: StateFlow<Set<String>> = repository.observeSavedReelIds(currentUserId)
        .catch { error ->
            unwrapFirestoreError(error, "Error observing saves")
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptySet())

    val followingIds: StateFlow<Set<String>> = repository.observeFollowingIds(currentUserId)
        .catch { error ->
            unwrapFirestoreError(error, "Error observing following")
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptySet())

    val activeCommentsState: StateFlow<UiState<List<ReelComment>>> = _activeCommentReelId
        .flatMapLatest { reelId ->
            if (reelId.isNullOrBlank()) {
                flowOf<UiState<List<ReelComment>>>(UiState.Success(emptyList()))
            } else {
                repository.observeComments(reelId)
                    .map<List<ReelComment>, UiState<List<ReelComment>>> { UiState.Success(it) }
                    .catch { error ->
                        val msg = unwrapFirestoreError(error, "Error observing comments")
                        emit(UiState.Error(msg))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    init {
        viewModelScope.launch {
            val user = Firebase.auth.currentUser ?: return@launch
            repository.ensureUserProfile(user)
            repository.seedStarterReelsIfEmpty(user)
        }
    }

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
    }

    fun selectFeedMode(mode: FeedMode) {
        _feedMode.value = mode
    }

    fun toggleMute() {
        _isMuted.value = !_isMuted.value
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectHashtag(tag: String) {
        _selectedHashtag.value = tag
    }

    fun jumpToHashtagInDiscover(tag: String) {
        _selectedHashtag.value = tag.lowercase()
        _searchQuery.value = ""
        _selectedTab.value = MainTab.DISCOVER
    }

    fun openComments(reelId: String) {
        _activeCommentReelId.value = reelId
    }

    fun closeComments() {
        _activeCommentReelId.value = null
    }

    fun openCreateSheet() {
        _showCreateSheet.value = true
    }

    fun closeCreateSheet() {
        _showCreateSheet.value = false
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun toggleLike(reel: Reel, onlyIfNotLiked: Boolean = false) {
        val isLiked = likedReelIds.value.contains(reel.id)
        if (onlyIfNotLiked && isLiked) return
        viewModelScope.launch {
            repository.toggleLike(reel, isLiked).onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not update like"
            }
        }
    }

    fun toggleBookmark(reel: Reel) {
        val isSaved = savedReelIds.value.contains(reel.id)
        viewModelScope.launch {
            repository.toggleBookmark(reel, isSaved).onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not update bookmark"
            }
        }
    }

    fun toggleFollow(reel: Reel) {
        val key = reel.creatorFollowKey()
        val isFollowing = followingIds.value.contains(key)
        viewModelScope.launch {
            repository.toggleFollow(key, reel.creatorHandle, isFollowing).onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not update follow state"
            }
        }
    }

    fun addComment(reel: Reel, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            repository.addComment(reel, clean, userProfile.value).onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not post comment"
            }
        }
    }

    fun deleteComment(reel: Reel, commentId: String) {
        viewModelScope.launch {
            repository.deleteComment(reel, commentId).onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not delete comment"
            }
        }
    }

    fun recordShare(reelId: String) {
        viewModelScope.launch {
            repository.recordShare(reelId)
        }
    }

    fun updateProfile(displayName: String, handle: String, bio: String) {
        viewModelScope.launch {
            repository.updateUserProfile(currentUserId, displayName, handle, bio)
                .onSuccess {
                    _statusMessage.value = "Profile updated"
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Could not update profile"
                }
        }
    }

    fun deleteMyReel(reelId: String) {
        viewModelScope.launch {
            repository.deleteReel(reelId)
                .onSuccess { _statusMessage.value = "Reel deleted" }
                .onFailure { err -> _statusMessage.value = err.localizedMessage ?: "Could not delete reel" }
        }
    }

    fun publishReel(
        context: Context,
        pickedLocalUri: Uri?,
        remoteVideoUrl: String?,
        caption: String,
        soundTitle: String,
        hashtags: List<String>,
        accentColorHex: String,
        visibility: String,
        onPublished: () -> Unit
    ) {
        viewModelScope.launch {
            _isPublishing.value = true
            try {
                val resolvedUrl = if (pickedLocalUri != null) {
                    repository.copyPickedVideoToInternalStorage(context, pickedLocalUri).getOrElse { err ->
                        _statusMessage.value = err.localizedMessage ?: "Failed to prepare video"
                        return@launch
                    }
                } else {
                    remoteVideoUrl.orEmpty()
                }
                if (resolvedUrl.isBlank()) {
                    _statusMessage.value = "Please pick a video or studio clip first."
                    return@launch
                }
                repository.publishReel(
                    videoUrl = resolvedUrl,
                    caption = caption,
                    soundTitle = soundTitle,
                    hashtags = hashtags,
                    accentColorHex = accentColorHex,
                    visibility = visibility,
                    profile = userProfile.value
                ).onSuccess {
                    _statusMessage.value = if (visibility == "public") "Reel published to For You!" else "Saved to your private reels"
                    _showCreateSheet.value = false
                    _selectedTab.value = if (visibility == "public") MainTab.FEED else MainTab.PROFILE
                    _feedMode.value = FeedMode.FOR_YOU
                    onPublished()
                }.onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to publish reel"
                }
            } finally {
                _isPublishing.value = false
            }
        }
    }

    private fun unwrapFirestoreError(error: Throwable, logLabel: String): String {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, logLabel, rootError)
        return rootError.message ?: "Unable to sync data"
    }

    private companion object {
        const val TAG = "VibeReelVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
