package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.LiveComment
import com.example.data.model.LiveGiftOption
import com.example.data.model.LiveStream
import com.example.data.model.StoryGroup
import com.example.data.model.StoryItem
import com.example.data.repository.LiveAndStoriesRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class LiveAndStoriesViewModel(
    private val repository: LiveAndStoriesRepository,
    private val currentUserId: String
) : ViewModel() {

    val activeLiveStreams: StateFlow<List<LiveStream>> = repository.observeActiveLiveStreams()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val stories: StateFlow<List<StoryItem>> = repository.observeStories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val storyGroups: StateFlow<List<StoryGroup>> = stories
        .map { items ->
            items.groupBy { it.userId }
                .map { (uid, list) ->
                    val ordered = list.sortedBy { it.createdAt }
                    val latest = ordered.last()
                    val isMine = uid == currentUserId
                    StoryGroup(
                        userId = uid,
                        authorName = latest.authorName,
                        authorHandle = latest.authorHandle,
                        stories = ordered,
                        hasUnviewed = !isMine && ordered.any { !it.isViewedBy(currentUserId) },
                        isMine = isMine,
                        latestAt = latest.createdAt
                    )
                }
                .sortedWith(
                    compareByDescending<StoryGroup> { it.isMine }
                        .thenByDescending { it.hasUnviewed }
                        .thenByDescending { it.latestAt }
                )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedLiveStreamId = MutableStateFlow<String?>(null)
    val selectedLiveStreamId: StateFlow<String?> = _selectedLiveStreamId.asStateFlow()

    val activeLiveComments: StateFlow<List<LiveComment>> = _selectedLiveStreamId
        .flatMapLatest { streamId ->
            if (streamId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeLiveComments(streamId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isPublishingStory = MutableStateFlow(false)
    val isPublishingStory: StateFlow<Boolean> = _isPublishingStory.asStateFlow()

    private val _isStartingLive = MutableStateFlow(false)
    val isStartingLive: StateFlow<Boolean> = _isStartingLive.asStateFlow()

    private val _hostStream = MutableStateFlow<LiveStream?>(null)
    val hostStream: StateFlow<LiveStream?> = _hostStream.asStateFlow()

    fun consumeStatusMessage() {
        _statusMessage.value = null
    }

    fun startLiveStream(
        title: String,
        category: String,
        hostName: String,
        hostHandle: String,
        accentColorHex: String = "#FF2D55",
        stageVideoUrl: String = "",
        onStarted: (LiveStream) -> Unit = {}
    ) {
        if (_isStartingLive.value) return
        viewModelScope.launch {
            _isStartingLive.value = true
            repository.startLiveStream(
                title = title,
                category = category,
                hostName = hostName,
                hostHandle = hostHandle,
                accentColorHex = accentColorHex,
                stageVideoUrl = stageVideoUrl
            ).onSuccess { stream ->
                _hostStream.value = stream
                _selectedLiveStreamId.value = stream.id
                onStarted(stream)
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Unable to start LIVE right now"
            }
            _isStartingLive.value = false
        }
    }

    fun joinLiveStream(
        stream: LiveStream,
        viewerName: String,
        viewerHandle: String
    ) {
        if (_selectedLiveStreamId.value == stream.id) return
        val previous = _selectedLiveStreamId.value
        if (previous != null && _hostStream.value?.id != previous) {
            viewModelScope.launch { repository.adjustViewerCount(previous, -1L) }
        }
        _selectedLiveStreamId.value = stream.id
        if (stream.hostUid != currentUserId) {
            viewModelScope.launch {
                repository.adjustViewerCount(stream.id, 1L)
                repository.postLiveComment(
                    streamId = stream.id,
                    senderName = viewerName,
                    senderHandle = viewerHandle,
                    text = "joined the LIVE",
                    kind = "JOIN"
                )
            }
        }
    }

    fun leaveLiveStream() {
        val id = _selectedLiveStreamId.value ?: return
        val isHost = _hostStream.value?.id == id
        _selectedLiveStreamId.value = null
        if (!isHost) {
            viewModelScope.launch { repository.adjustViewerCount(id, -1L) }
        }
    }

    fun endHostLiveStream(onEnded: () -> Unit = {}) {
        val stream = _hostStream.value ?: return
        viewModelScope.launch {
            repository.endLiveStream(stream.id)
                .onSuccess {
                    _hostStream.value = null
                    _selectedLiveStreamId.value = null
                    _statusMessage.value = "LIVE broadcast ended"
                    onEnded()
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Could not end LIVE"
                }
        }
    }

    fun toggleHostControls(isMuted: Boolean, isCameraOn: Boolean) {
        val stream = _hostStream.value ?: return
        _hostStream.value = stream.copy(isMuted = isMuted, isCameraOn = isCameraOn)
        viewModelScope.launch {
            repository.updateLiveHostControls(stream.id, isMuted, isCameraOn)
        }
    }

    fun sendLiveComment(
        streamId: String,
        senderName: String,
        senderHandle: String,
        text: String
    ) {
        viewModelScope.launch {
            repository.postLiveComment(
                streamId = streamId,
                senderName = senderName,
                senderHandle = senderHandle,
                text = text,
                kind = "COMMENT"
            ).onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not send comment"
            }
        }
    }

    fun sendLiveLikes(streamId: String, count: Int = 1) {
        viewModelScope.launch {
            repository.sendLiveLikes(streamId, count)
        }
    }

    fun sendLiveGift(
        streamId: String,
        gift: LiveGiftOption,
        senderName: String,
        senderHandle: String
    ) {
        viewModelScope.launch {
            repository.sendLiveGift(
                streamId = streamId,
                gift = gift,
                senderName = senderName,
                senderHandle = senderHandle
            ).onSuccess {
                _statusMessage.value = "Sent ${gift.emoji} ${gift.name}"
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not send gift"
            }
        }
    }

    fun publishStory(
        context: Context,
        authorName: String,
        authorHandle: String,
        mediaType: String,
        caption: String,
        backgroundHex: String,
        backgroundEndHex: String,
        privacy: String = "PUBLIC",
        imageUri: Uri? = null,
        videoUrl: String = "",
        onPublished: () -> Unit = {}
    ) {
        if (_isPublishingStory.value) return
        viewModelScope.launch {
            _isPublishingStory.value = true
            repository.publishStory(
                context = context,
                authorName = authorName,
                authorHandle = authorHandle,
                mediaType = mediaType,
                caption = caption,
                backgroundHex = backgroundHex,
                backgroundEndHex = backgroundEndHex,
                privacy = privacy,
                imageUri = imageUri,
                videoUrl = videoUrl
            ).onSuccess {
                _statusMessage.value = "Status posted • visible for 24h"
                onPublished()
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not post status"
            }
            _isPublishingStory.value = false
        }
    }

    fun markStoryViewed(story: StoryItem) {
        if (story.userId == currentUserId || story.isViewedBy(currentUserId)) return
        viewModelScope.launch {
            repository.markStoryViewed(story.id)
        }
    }

    fun reactToStory(storyId: String, emoji: String) {
        viewModelScope.launch {
            repository.reactToStory(storyId, emoji)
                .onSuccess { _statusMessage.value = "Reacted $emoji" }
        }
    }

    fun deleteStory(storyId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteStory(storyId)
                .onSuccess {
                    _statusMessage.value = "Status deleted"
                    onDeleted()
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Could not delete status"
                }
        }
    }
}
