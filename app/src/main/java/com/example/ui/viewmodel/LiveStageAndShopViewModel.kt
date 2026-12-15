package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.LiveGuest
import com.example.data.model.LiveShopItem
import com.example.data.model.LiveShopOrder
import com.example.data.model.LiveStream
import com.example.data.repository.LiveStageAndShopRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class LiveStageAndShopViewModel(
    private val repository: LiveStageAndShopRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _activeStreamId = MutableStateFlow<String?>(null)

    val guests: StateFlow<List<LiveGuest>> = _activeStreamId
        .flatMapLatest { streamId ->
            if (streamId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeGuests(streamId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val shopItems: StateFlow<List<LiveShopItem>> = _activeStreamId
        .flatMapLatest { streamId ->
            if (streamId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeShopItems(streamId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val shopOrders: StateFlow<List<LiveShopOrder>> = _activeStreamId
        .flatMapLatest { streamId ->
            if (streamId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeShopOrders(streamId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isProcessing = MutableStateFlow(false)
    val isProcessing: StateFlow<Boolean> = _isProcessing.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun observeStream(streamId: String?) {
        _activeStreamId.value = streamId
    }

    fun consumeStatusMessage() {
        _statusMessage.value = null
    }

    // --- Guests & Co-Host Requests ---

    fun requestToJoin(
        stream: LiveStream,
        displayName: String,
        handle: String,
        onSystemNote: (String) -> Unit = {}
    ) {
        if (stream.hostUid == currentUserId) return
        viewModelScope.launch {
            repository.requestToJoinLive(stream, displayName, handle)
                .onSuccess {
                    _statusMessage.value = "Join request sent to ${stream.hostName}"
                    onSystemNote("requested to join LIVE")
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Could not request to join"
                }
        }
    }

    fun inviteOrAddUser(
        stream: LiveStream,
        targetUid: String,
        displayName: String,
        handle: String,
        addDirectly: Boolean,
        onSystemNote: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.inviteOrAddGuest(stream, targetUid, displayName, handle, addDirectly)
                .onSuccess {
                    if (addDirectly) {
                        _statusMessage.value = "$displayName added to LIVE stage"
                        onSystemNote("added $displayName to the LIVE stage")
                    } else {
                        _statusMessage.value = "Invite sent to $displayName"
                        onSystemNote("invited $displayName to join LIVE")
                    }
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Could not add user to LIVE"
                }
        }
    }

    fun approveOrDeclineRequest(
        streamId: String,
        guest: LiveGuest,
        approve: Boolean,
        onSystemNote: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.respondToGuestRequest(streamId, guest.userId, approve)
                .onSuccess {
                    if (approve) {
                        _statusMessage.value = "Approved ${guest.displayName} onto LIVE"
                        onSystemNote("approved ${guest.displayName} to join the stage")
                    } else {
                        _statusMessage.value = "Declined ${guest.displayName}'s request"
                    }
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Could not update request"
                }
        }
    }

    fun respondToInvite(
        streamId: String,
        accept: Boolean,
        onSystemNote: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.respondToHostInvite(streamId, accept)
                .onSuccess {
                    if (accept) {
                        _statusMessage.value = "You're now on LIVE stage!"
                        onSystemNote("joined the LIVE stage")
                    } else {
                        _statusMessage.value = "Declined LIVE invite"
                    }
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Could not respond to invite"
                }
        }
    }

    fun removeOrLeaveGuest(streamId: String, guestUid: String, label: String? = null) {
        viewModelScope.launch {
            repository.removeOrLeaveGuest(streamId, guestUid)
                .onSuccess {
                    _statusMessage.value = if (guestUid == currentUserId) {
                        "Left the LIVE stage"
                    } else {
                        "Removed ${label ?: "guest"} from LIVE"
                    }
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Could not update stage"
                }
        }
    }

    fun toggleGuestMedia(streamId: String, guestUid: String, isMuted: Boolean, isCameraOn: Boolean) {
        viewModelScope.launch {
            repository.toggleGuestMedia(streamId, guestUid, isMuted, isCameraOn)
        }
    }

    // --- LIVE Mini-Shop ---

    fun addShopItem(
        stream: LiveStream,
        sellerName: String,
        title: String,
        description: String,
        category: String,
        emoji: String,
        priceUsd: Double,
        stock: Int,
        pinImmediately: Boolean = true,
        context: Context? = null,
        mediaType: String = "EMOJI",
        imageUri: Uri? = null,
        videoUri: Uri? = null,
        videoUrl: String = "",
        onAdded: () -> Unit = {},
        onSystemNote: (String) -> Unit = {}
    ) {
        if (_isProcessing.value) return
        viewModelScope.launch {
            _isProcessing.value = true
            repository.addShopItem(
                stream = stream,
                sellerName = sellerName,
                title = title,
                description = description,
                category = category,
                emoji = emoji,
                priceUsd = priceUsd,
                stock = stock,
                pinImmediately = pinImmediately,
                context = context,
                mediaType = mediaType,
                imageUri = imageUri,
                videoUri = videoUri,
                videoUrl = videoUrl
            ).onSuccess { item ->
                val mediaTag = when (item.mediaType) {
                    "IMAGE" -> "photo item"
                    "VIDEO" -> "video item"
                    else -> item.emoji
                }
                _statusMessage.value = "Listed $mediaTag ${item.title} ($${"%,.2f".format(item.priceUsd)})"
                onSystemNote("pinned ${item.title} for $${"%,.2f".format(item.priceUsd)}")
                onAdded()
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not list item"
            }
            _isProcessing.value = false
        }
    }

    fun pinShopItem(streamId: String, item: LiveShopItem, pin: Boolean) {
        viewModelScope.launch {
            repository.pinShopItem(streamId, item.id, pin)
                .onSuccess {
                    _statusMessage.value = if (pin) "Pinned ${item.title} to LIVE screen" else "Unpinned ${item.title}"
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Could not pin item"
                }
        }
    }

    fun restockShopItem(streamId: String, itemId: String, newStock: Int) {
        viewModelScope.launch {
            repository.restockShopItem(streamId, itemId, newStock)
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Could not update stock"
                }
        }
    }

    fun deleteShopItem(streamId: String, itemId: String) {
        viewModelScope.launch {
            repository.deleteShopItem(streamId, itemId)
                .onSuccess { _statusMessage.value = "Removed item from LIVE shop" }
                .onFailure { err -> _statusMessage.value = err.localizedMessage ?: "Could not remove item" }
        }
    }

    fun purchaseShopItem(
        stream: LiveStream,
        item: LiveShopItem,
        quantity: Int,
        buyerName: String,
        onPurchased: (LiveShopOrder) -> Unit = {},
        onSystemNote: (String) -> Unit = {}
    ) {
        if (_isProcessing.value) return
        viewModelScope.launch {
            _isProcessing.value = true
            repository.purchaseShopItem(stream, item, quantity, buyerName)
                .onSuccess { order ->
                    _statusMessage.value = "Bought ${order.quantity}× ${order.itemTitle} ($${"%,.2f".format(order.totalUsd)})"
                    onSystemNote("🛍️ Bought ${order.quantity}× ${order.itemEmoji} ${order.itemTitle} ($${"%,.2f".format(order.totalUsd)})")
                    onPurchased(order)
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Purchase failed"
                }
            _isProcessing.value = false
        }
    }
}
