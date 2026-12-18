package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.MarketItem
import com.example.data.model.MarketOrder
import com.example.data.repository.MarketplaceRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MarketplaceViewModel(
    private val repository: MarketplaceRepository,
    private val currentUserId: String
) : ViewModel() {

    val marketItems: StateFlow<List<MarketItem>> = repository.observeMarketItems()
        .catch { error ->
            if (error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val marketOrders: StateFlow<List<MarketOrder>> = repository.observeMyMarketOrders()
        .catch { error ->
            if (error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isProcessing = MutableStateFlow(false)
    val isProcessing: StateFlow<Boolean> = _isProcessing.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureStarterCatalogSeeded()
        }
    }

    fun consumeStatusMessage() {
        _statusMessage.value = null
    }

    fun createListing(
        title: String,
        description: String,
        category: String,
        condition: String,
        location: String,
        priceUgx: Double,
        deliveryFeeUgx: Double,
        estimatedDays: String,
        stock: Int,
        emoji: String,
        sellerName: String,
        sellerHandle: String,
        sellerPhone: String,
        sellerWalletId: String,
        context: Context? = null,
        imageUri: Uri? = null,
        imageUrl: String = "",
        originCountryIso: String = "UG",
        onSuccess: (MarketItem) -> Unit = {}
    ) {
        if (_isProcessing.value) return
        viewModelScope.launch {
            _isProcessing.value = true
            try {
                repository.createMarketListing(
                    title = title,
                    description = description,
                    category = category,
                    condition = condition,
                    location = location,
                    priceUgx = priceUgx,
                    deliveryFeeUgx = deliveryFeeUgx,
                    estimatedDays = estimatedDays,
                    stock = stock,
                    emoji = emoji,
                    sellerName = sellerName,
                    sellerHandle = sellerHandle,
                    sellerPhone = sellerPhone,
                    sellerWalletId = sellerWalletId,
                    context = context,
                    imageUri = imageUri,
                    imageUrl = imageUrl,
                    originCountryIso = originCountryIso
                ).onSuccess { item ->
                    _statusMessage.value = "Listed \"${item.title}\" on Elijah Market"
                    onSuccess(item)
                }.onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Could not publish listing"
                }
            } finally {
                _isProcessing.value = false
            }
        }
    }

    fun updateListingStockOrStatus(item: MarketItem, newStock: Int, newStatus: String) {
        viewModelScope.launch {
            repository.updateListingStockOrStatus(item, newStock, newStatus)
                .onSuccess { _statusMessage.value = "Listing updated" }
                .onFailure { err -> _statusMessage.value = err.localizedMessage ?: "Update failed" }
        }
    }

    fun editListing(
        item: MarketItem,
        title: String,
        description: String,
        category: String,
        condition: String,
        location: String,
        priceUgx: Double,
        deliveryFeeUgx: Double,
        estimatedDays: String,
        stock: Int,
        emoji: String,
        context: Context? = null,
        newImageUri: Uri? = null,
        keepExistingBase64: Boolean = true,
        imageUrl: String = item.imageUrl,
        originCountryIso: String = item.originCountryIso,
        onSuccess: (MarketItem) -> Unit = {}
    ) {
        if (_isProcessing.value) return
        viewModelScope.launch {
            _isProcessing.value = true
            try {
                repository.editMarketListing(
                    item = item,
                    title = title,
                    description = description,
                    category = category,
                    condition = condition,
                    location = location,
                    priceUgx = priceUgx,
                    deliveryFeeUgx = deliveryFeeUgx,
                    estimatedDays = estimatedDays,
                    stock = stock,
                    emoji = emoji,
                    context = context,
                    newImageUri = newImageUri,
                    keepExistingBase64 = keepExistingBase64,
                    imageUrl = imageUrl,
                    originCountryIso = originCountryIso
                ).onSuccess { updated ->
                    _statusMessage.value = "Saved updates to \"${updated.title}\""
                    onSuccess(updated)
                }.onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Could not save listing"
                }
            } finally {
                _isProcessing.value = false
            }
        }
    }

    fun deleteListing(item: MarketItem) {
        viewModelScope.launch {
            repository.deleteMarketListing(item.id)
                .onSuccess { _statusMessage.value = "Removed \"${item.title}\"" }
                .onFailure { err -> _statusMessage.value = err.localizedMessage ?: "Delete failed" }
        }
    }

    fun payFirstWithWallet(
        item: MarketItem,
        quantity: Int,
        buyerName: String,
        buyerPhone: String,
        deliveryAddress: String,
        deliveryNote: String,
        buyerWalletDocId: String,
        viewerCountryIso: String = "UG",
        onOrderCreated: (MarketOrder) -> Unit = {}
    ) {
        if (_isProcessing.value) return
        viewModelScope.launch {
            _isProcessing.value = true
            try {
                repository.placePayFirstOrderWithWallet(
                    item = item,
                    quantity = quantity,
                    buyerName = buyerName,
                    buyerPhone = buyerPhone,
                    deliveryAddress = deliveryAddress,
                    deliveryNote = deliveryNote,
                    buyerWalletDocId = buyerWalletDocId,
                    viewerCountryIso = viewerCountryIso
                ).onSuccess { order ->
                    _statusMessage.value = "Payment confirmed! Delivery ${order.trackingCode} scheduled."
                    onOrderCreated(order)
                }.onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Could not complete payment"
                }
            } finally {
                _isProcessing.value = false
            }
        }
    }

    fun payFirstWithMobileMoney(
        item: MarketItem,
        quantity: Int,
        buyerName: String,
        buyerEmail: String,
        paymentPhone: String,
        deliveryAddress: String,
        deliveryNote: String,
        viewerCountryIso: String = "UG",
        registeredPhone: String = "",
        onOrderCreated: (MarketOrder, String) -> Unit = { _, _ -> }
    ) {
        if (_isProcessing.value) return
        viewModelScope.launch {
            _isProcessing.value = true
            try {
                repository.placePayFirstOrderWithMobileMoney(
                    item = item,
                    quantity = quantity,
                    buyerName = buyerName,
                    buyerEmail = buyerEmail,
                    paymentPhone = paymentPhone,
                    deliveryAddress = deliveryAddress,
                    deliveryNote = deliveryNote,
                    viewerCountryIso = viewerCountryIso,
                    registeredPhone = registeredPhone
                ).onSuccess { (order, message) ->
                    _statusMessage.value = if (order.isPaid) {
                        "Payment confirmed! Delivery ${order.trackingCode} scheduled."
                    } else {
                        message
                    }
                    onOrderCreated(order, message)
                }.onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "ELIJAH payment could not be started"
                }
            } finally {
                _isProcessing.value = false
            }
        }
    }

    fun completePendingOrderWithWallet(order: MarketOrder, buyerWalletDocId: String) {
        if (_isProcessing.value) return
        viewModelScope.launch {
            _isProcessing.value = true
            try {
                repository.completePendingOrderWithWallet(order, buyerWalletDocId)
                    .onSuccess {
                        _statusMessage.value = "Payment confirmed! Delivery ${order.trackingCode} is now moving."
                    }
                    .onFailure { err ->
                        _statusMessage.value = err.localizedMessage ?: "Could not complete payment"
                    }
            } finally {
                _isProcessing.value = false
            }
        }
    }

    fun advanceDelivery(order: MarketOrder, nextDeliveryStatus: String) {
        viewModelScope.launch {
            repository.advanceOrderDelivery(order, nextDeliveryStatus)
                .onSuccess {
                    val label = when (nextDeliveryStatus) {
                        "PACKED" -> "Packed for courier"
                        "IN_TRANSIT" -> "Out for delivery"
                        "DELIVERED" -> "Delivered"
                        else -> "Updated"
                    }
                    _statusMessage.value = "Order ${order.trackingCode}: $label"
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Could not update delivery"
                }
        }
    }
}
