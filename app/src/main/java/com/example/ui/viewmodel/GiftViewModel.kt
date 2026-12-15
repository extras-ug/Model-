package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.CoinTopUpPack
import com.example.data.model.GiftBurstEvent
import com.example.data.model.GiftLeaderboardEntry
import com.example.data.model.GiftTarget
import com.example.data.model.GiftTransaction
import com.example.data.model.GiftWallet
import com.example.data.model.LiveGiftOption
import com.example.data.repository.GiftRepository
import java.util.UUID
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
class GiftViewModel(
    private val repository: GiftRepository,
    private val currentUserId: String
) : ViewModel() {

    val giftWallet: StateFlow<GiftWallet> = repository.observeMyGiftWallet()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GiftWallet(userId = currentUserId))

    val myGiftTransactions: StateFlow<List<GiftTransaction>> = repository.observeMyGiftTransactions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _observedLiveStreamId = MutableStateFlow<String?>(null)

    val liveRoomGifts: StateFlow<List<GiftTransaction>> = _observedLiveStreamId
        .flatMapLatest { streamId ->
            if (streamId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeLiveGiftTransactions(streamId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val liveRoomLeaderboard: StateFlow<List<GiftLeaderboardEntry>> = liveRoomGifts
        .map { txs ->
            txs.groupBy { it.senderUid }
                .map { (uid, list) ->
                    val latest = list.first()
                    val topGift = list.maxByOrNull { it.totalCoins }
                    GiftLeaderboardEntry(
                        senderUid = uid,
                        senderName = latest.senderName,
                        senderHandle = latest.senderHandle,
                        totalCoins = list.sumOf { it.totalCoins.toLong() },
                        giftsCount = list.sumOf { it.quantity },
                        topEmoji = topGift?.giftEmoji ?: "🎁"
                    )
                }
                .sortedByDescending { it.totalCoins }
                .take(15)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeBurst = MutableStateFlow<GiftBurstEvent?>(null)
    val activeBurst: StateFlow<GiftBurstEvent?> = _activeBurst.asStateFlow()

    private val _isProcessing = MutableStateFlow(false)
    val isProcessing: StateFlow<Boolean> = _isProcessing.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureMyGiftWallet()
        }
    }

    fun observeLiveStream(streamId: String?) {
        _observedLiveStreamId.value = streamId
    }

    fun consumeStatusMessage() {
        _statusMessage.value = null
    }

    fun clearBurst() {
        _activeBurst.value = null
    }

    fun sendGift(
        target: GiftTarget,
        gift: LiveGiftOption,
        quantity: Int,
        note: String,
        senderName: String,
        senderHandle: String,
        onSent: (GiftTransaction) -> Unit = {}
    ) {
        if (_isProcessing.value) return
        viewModelScope.launch {
            _isProcessing.value = true
            repository.sendGift(
                target = target,
                gift = gift,
                quantity = quantity,
                note = note,
                senderName = senderName,
                senderHandle = senderHandle
            ).onSuccess { tx ->
                _activeBurst.value = GiftBurstEvent(
                    id = UUID.randomUUID().toString(),
                    giftName = tx.giftName,
                    giftEmoji = tx.giftEmoji,
                    giftTier = tx.giftTier,
                    quantity = tx.quantity,
                    totalCoins = tx.totalCoins,
                    senderName = tx.senderName,
                    recipientName = tx.recipientName,
                    accentHex = tx.accentHex,
                    note = tx.note
                )
                onSent(tx)
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Unable to send gift"
            }
            _isProcessing.value = false
        }
    }

    fun topUpCoins(pack: CoinTopUpPack, onDone: () -> Unit = {}) {
        if (_isProcessing.value) return
        viewModelScope.launch {
            _isProcessing.value = true
            repository.topUpCoinsFromWallet(pack)
                .onSuccess {
                    _statusMessage.value = "Added ${pack.coins} coins to your gift balance!"
                    onDone()
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Could not add coins"
                }
            _isProcessing.value = false
        }
    }

    fun convertDiamondsToCoins(amount: Long) {
        if (_isProcessing.value) return
        viewModelScope.launch {
            _isProcessing.value = true
            repository.convertDiamondsToCoins(amount)
                .onSuccess {
                    _statusMessage.value = "Converted $amount diamonds into coins!"
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Could not convert diamonds"
                }
            _isProcessing.value = false
        }
    }

    fun cashOutDiamonds(amount: Long) {
        if (_isProcessing.value) return
        viewModelScope.launch {
            _isProcessing.value = true
            repository.cashOutDiamondsToWallet(amount)
                .onSuccess { usd ->
                    _statusMessage.value = "Cashed out $${"%.2f".format(usd)} to your VibeReel Wallet!"
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Could not cash out diamonds"
                }
            _isProcessing.value = false
        }
    }
}
