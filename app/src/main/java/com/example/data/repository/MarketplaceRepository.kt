package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.example.R
import com.example.data.model.CountryCurrencyHelper
import com.example.data.model.ElijahMarketCatalog
import com.example.data.model.MarketItem
import com.example.data.model.MarketOrder
import com.example.data.model.NotificationType
import com.example.data.model.TransactionCategory
import com.example.payments.ObPayClient
import com.example.payments.ObPayPurpose
import com.example.storage.CloudflareR2Client
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import java.io.ByteArrayOutputStream
import java.util.UUID
import kotlin.math.roundToLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Repository for the Jumia/Jiji-style Marketplace screen.
 * Enforces the "Pay First, Then We Deliver" rule across both Cloud Firestore and Guest Mode.
 */
class MarketplaceRepository(
    private val db: FirebaseFirestore?,
    private val userId: String,
    val isGuestMode: Boolean = false,
    private val guestStore: GuestLocalStore? = null
) {
    constructor(
        context: Context,
        userId: String,
        isGuestMode: Boolean = false,
        guestStore: GuestLocalStore? = null
    ) : this(
        db = if (isGuestMode) null else FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id)),
        userId = userId,
        isGuestMode = isGuestMode,
        guestStore = guestStore
    )

    private val guestItems = MutableStateFlow(ElijahMarketCatalog.starterItems(System.currentTimeMillis()))
    private val guestOrders = MutableStateFlow<List<MarketOrder>>(emptyList())

    private fun firestoreDb(): FirebaseFirestore =
        requireNotNull(db) { "Cloud Firestore requires signing in with Google." }

    private fun itemsCol() = firestoreDb().collection("market_items")
    private fun ordersCol() = firestoreDb().collection("market_orders")
    private fun walletAccountsCol() = firestoreDb().collection("wallet_accounts")
    private fun ledgerTxCol() = firestoreDb().collection("ledger_transactions")
    private fun notificationsCol(targetUid: String) =
        firestoreDb().collection("users").document(targetUid).collection("notifications")

    private fun anonymousSellerLabel(sellerUid: String): String =
        if (sellerUid == ElijahMarketCatalog.EXPRESS_SELLER_UID) "ZR AH Market" else "Verified Seller"

    private suspend fun sendMarketNotification(
        recipientUid: String,
        type: NotificationType,
        title: String,
        body: String,
        targetId: String = "",
        senderName: String = "ZR AH Market",
        senderHandle: String = "@market"
    ) {
        if (recipientUid.isBlank() ||
            recipientUid == ElijahMarketCatalog.EXPRESS_SELLER_UID ||
            !isValidDocId(recipientUid)
        ) return
        if (isGuestMode) {
            if (recipientUid == GuestLocalStore.GUEST_USER_ID) {
                guestStore?.pushNotification(
                    title = title,
                    body = body,
                    type = type,
                    targetId = targetId,
                    senderName = senderName,
                    senderHandle = senderHandle
                )
            }
            return
        }
        try {
            val actorUid = requireUid()
            val notifId = "notif_mkt_${UUID.randomUUID()}"
            val payload = mapOf(
                "userId" to recipientUid,
                "senderId" to actorUid,
                "senderName" to senderName.take(60),
                "senderHandle" to senderHandle.take(32),
                "type" to type.name,
                "title" to title.take(80),
                "body" to body.take(240),
                "targetId" to targetId.take(128),
                "isRead" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
            notificationsCol(recipientUid).document(notifId).set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Best-effort notification delivery must never block completed transactions
        }
    }

    private suspend fun notifyBuyersWithOpenOrders(
        sellerUid: String,
        itemId: String,
        title: String,
        body: String
    ) {
        if (isGuestMode) {
            val affectedBuyers = guestOrders.value
                .filter { it.itemId == itemId && it.sellerUid == sellerUid && it.deliveryStatus != "DELIVERED" }
                .map { it.buyerUid }
                .distinct()
            affectedBuyers.forEach { buyerUid ->
                sendMarketNotification(
                    recipientUid = buyerUid,
                    type = NotificationType.SYSTEM,
                    title = title,
                    body = body,
                    targetId = itemId
                )
            }
            return
        }
        try {
            val snap = ordersCol()
                .whereEqualTo("sellerUid", sellerUid)
                .whereEqualTo("itemId", itemId)
                .get()
                .await()
            val affectedBuyers = snap.documents
                .filter { it.getString("deliveryStatus") != "DELIVERED" }
                .mapNotNull { it.getString("buyerUid")?.takeIf(String::isNotBlank) }
                .distinct()
            affectedBuyers.forEach { buyerUid ->
                sendMarketNotification(
                    recipientUid = buyerUid,
                    type = NotificationType.SYSTEM,
                    title = title,
                    body = body,
                    targetId = itemId
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Best-effort fanout
        }
    }

    private fun requireUid(): String {
        val current = Firebase.auth.currentUser?.uid ?: userId
        require(current.isNotBlank() && isValidDocId(current)) { "User must be signed in." }
        return current
    }

    private fun isValidDocId(id: String): Boolean =
        id.length in 1..128 && id.matches(Regex("^[a-zA-Z0-9_\\-]+$"))

    private fun roundCents(value: Double): Double = (value * 100.0).roundToLong() / 100.0
    private fun roundUgx(value: Double): Double = kotlin.math.round(value).coerceAtLeast(0.0)

    private fun logFirestoreFailure(error: Exception, op: OperationType, path: String) {
        if (!isGuestMode && db != null) {
            runCatching { handleFirestoreError(error, op, path) }
        }
    }

    private fun DocumentSnapshot.millis(field: String): Long {
        val ts: Timestamp? = getTimestamp(field, ServerTimestampBehavior.ESTIMATE)
        if (ts != null) return ts.toDate().time
        return (get(field) as? Number)?.toLong() ?: System.currentTimeMillis()
    }

    private fun DocumentSnapshot.intVal(field: String, default: Int = 0): Int =
        (get(field) as? Number)?.toInt() ?: default

    private fun DocumentSnapshot.doubleVal(field: String, default: Double = 0.0): Double =
        (get(field) as? Number)?.toDouble() ?: default

    private fun toMarketItem(doc: DocumentSnapshot): MarketItem? {
        if (!doc.exists()) return null
        return MarketItem(
            id = doc.id,
            sellerUid = doc.getString("sellerUid").orEmpty(),
            sellerWalletId = doc.getString("sellerWalletId").orEmpty(),
            sellerName = doc.getString("sellerName").orEmpty().ifBlank { "Seller" },
            sellerHandle = doc.getString("sellerHandle").orEmpty().ifBlank { "@seller" },
            sellerPhone = doc.getString("sellerPhone").orEmpty(),
            title = doc.getString("title").orEmpty(),
            description = doc.getString("description").orEmpty(),
            category = doc.getString("category").orEmpty().ifBlank { "Electronics" },
            condition = doc.getString("condition").orEmpty().ifBlank { "Brand New" },
            location = doc.getString("location").orEmpty().ifBlank { "Kampala" },
            priceUgx = doc.doubleVal("priceUgx", 0.0),
            originalPriceUgx = doc.doubleVal("originalPriceUgx", 0.0),
            deliveryFeeUgx = doc.doubleVal("deliveryFeeUgx", 0.0),
            estimatedDays = doc.getString("estimatedDays").orEmpty().ifBlank { "1-2 days" },
            stock = doc.intVal("stock", 0),
            soldCount = doc.intVal("soldCount", 0),
            emoji = doc.getString("emoji").orEmpty().ifBlank { "🛍️" },
            accentHex = doc.getString("accentHex").orEmpty().ifBlank { "#F59E0B" },
            imageBase64 = doc.getString("imageBase64").orEmpty(),
            imageUrl = doc.getString("imageUrl").orEmpty(),
            originCountryIso = doc.getString("originCountryIso").orEmpty().ifBlank { "UG" },
            originCurrency = doc.getString("originCurrency").orEmpty().ifBlank { "UGX" },
            status = doc.getString("status").orEmpty().ifBlank { "ACTIVE" },
            createdAt = doc.millis("createdAt"),
            updatedAt = doc.millis("updatedAt")
        )
    }

    private fun toMarketOrder(doc: DocumentSnapshot): MarketOrder? {
        if (!doc.exists()) return null
        val participants = (doc.get("participantUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        return MarketOrder(
            id = doc.id,
            itemId = doc.getString("itemId").orEmpty(),
            itemTitle = doc.getString("itemTitle").orEmpty(),
            itemEmoji = doc.getString("itemEmoji").orEmpty().ifBlank { "🛍️" },
            itemImageBase64 = doc.getString("itemImageBase64").orEmpty(),
            itemImageUrl = doc.getString("itemImageUrl").orEmpty(),
            sellerUid = doc.getString("sellerUid").orEmpty(),
            sellerWalletId = doc.getString("sellerWalletId").orEmpty(),
            sellerName = doc.getString("sellerName").orEmpty().ifBlank { "Seller" },
            buyerUid = doc.getString("buyerUid").orEmpty(),
            buyerName = doc.getString("buyerName").orEmpty().ifBlank { "Buyer" },
            buyerPhone = doc.getString("buyerPhone").orEmpty(),
            deliveryAddress = doc.getString("deliveryAddress").orEmpty(),
            deliveryNote = doc.getString("deliveryNote").orEmpty(),
            participantUids = participants,
            quantity = doc.intVal("quantity", 1),
            unitPriceUgx = doc.doubleVal("unitPriceUgx", 0.0),
            deliveryFeeUgx = doc.doubleVal("deliveryFeeUgx", 0.0),
            totalUgx = doc.doubleVal("totalUgx", 0.0),
            paymentMethod = doc.getString("paymentMethod").orEmpty().ifBlank { "ELIJAH_WALLET" },
            paymentStatus = doc.getString("paymentStatus").orEmpty().ifBlank { "PAID" },
            deliveryStatus = doc.getString("deliveryStatus").orEmpty().ifBlank { "PAID_CONFIRMED" },
            trackingCode = doc.getString("trackingCode").orEmpty(),
            courierName = doc.getString("courierName").orEmpty().ifBlank { "ZR AH Express" },
            createdAt = doc.millis("createdAt"),
            updatedAt = doc.millis("updatedAt")
        )
    }

    fun observeMarketItems(): Flow<List<MarketItem>> {
        if (isGuestMode) {
            return guestItems.asStateFlow().map { list ->
                list.sortedByDescending { it.createdAt }
            }
        }
        return itemsCol()
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull(::toMarketItem)
                    .sortedByDescending { it.createdAt }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                logFirestoreFailure(error as? Exception ?: Exception(error), OperationType.LIST, "market_items")
                emit(emptyList())
            }
    }

    fun observeMyMarketOrders(): Flow<List<MarketOrder>> {
        if (isGuestMode) {
            val uid = GuestLocalStore.GUEST_USER_ID
            return guestOrders.asStateFlow().map { list ->
                list.filter { uid in it.participantUids || it.buyerUid == uid || it.sellerUid == uid }
                    .sortedByDescending { it.createdAt }
            }
        }
        val uid = Firebase.auth.currentUser?.uid ?: userId
        if (uid.isBlank()) return MutableStateFlow(emptyList())
        return ordersCol()
            .whereArrayContains("participantUids", uid)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull(::toMarketOrder)
                    .sortedByDescending { it.createdAt }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                logFirestoreFailure(error as? Exception ?: Exception(error), OperationType.LIST, "market_orders?uid=$uid")
                emit(emptyList())
            }
    }

    suspend fun ensureStarterCatalogSeeded() {
        if (isGuestMode) return
        try {
            requireUid()
            val existing = itemsCol()
                .whereEqualTo("sellerUid", ElijahMarketCatalog.EXPRESS_SELLER_UID)
                .get()
                .await()
            val existingIds = existing.documents.map { it.id }.toSet()
            val starter = ElijahMarketCatalog.starterItems(System.currentTimeMillis())
                .filter { it.id !in existingIds }
            if (starter.isEmpty()) return
            val batch = firestoreDb().batch()
            starter.forEach { item ->
                val payload = hashMapOf<String, Any>(
                    "sellerUid" to item.sellerUid,
                    "sellerWalletId" to item.sellerWalletId,
                    "sellerName" to item.sellerName,
                    "sellerHandle" to item.sellerHandle,
                    "sellerPhone" to item.sellerPhone,
                    "title" to item.title,
                    "description" to item.description,
                    "category" to item.category,
                    "condition" to item.condition,
                    "location" to item.location,
                    "priceUgx" to item.priceUgx,
                    "originalPriceUgx" to item.originalPriceUgx,
                    "deliveryFeeUgx" to item.deliveryFeeUgx,
                    "estimatedDays" to item.estimatedDays,
                    "stock" to item.stock,
                    "soldCount" to 0,
                    "emoji" to item.emoji,
                    "accentHex" to item.accentHex,
                    "imageBase64" to "",
                    "originCountryIso" to item.originCountryIso,
                    "originCurrency" to item.originCurrency,
                    "status" to "ACTIVE",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (item.imageUrl.isNotBlank()) {
                    payload["imageUrl"] = item.imageUrl
                }
                batch.set(itemsCol().document(item.id), payload)
            }
            batch.commit().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logFirestoreFailure(e, OperationType.WRITE, "market_items/seed")
        }
    }

    suspend fun createMarketListing(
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
        originCountryIso: String = "UG"
    ): Result<MarketItem> = try {
        val uid = if (isGuestMode) GuestLocalStore.GUEST_USER_ID else requireUid()
        val cleanTitle = title.trim().take(100)
        require(cleanTitle.length >= 2) { "Enter a product title (at least 2 characters)." }
        val cleanDesc = description.trim().take(500)
        val cleanLocation = location.trim().ifBlank { "Kampala" }.take(80)
        val cleanCategory = category.trim().ifBlank { "Electronics" }.take(40)
        val cleanCondition = if (condition in ElijahMarketCatalog.conditions) condition else "Brand New"
        val cleanPrice = roundUgx(priceUgx)
        require(cleanPrice in 1_000.0..500_000_000.0) { "Enter a price between UGX 1,000 and UGX 500,000,000." }
        val cleanDeliveryFee = roundUgx(deliveryFeeUgx).coerceIn(0.0, 5_000_000.0)
        val originCountry = com.example.data.model.CountryCurrencyHelper.findByIso(originCountryIso)
            ?: com.example.data.model.CountryCurrencyHelper.defaultUganda
        val fairError = com.example.data.model.MarketPricingHelper.validateFairListingUgx(
            category = cleanCategory,
            condition = cleanCondition,
            priceUgx = cleanPrice,
            deliveryFeeUgx = cleanDeliveryFee,
            originCountryIso = originCountry.isoCode
        )
        require(fairError == null) { fairError ?: "Please enter a fair market price." }
        val cleanStock = stock.coerceIn(1, 9999)
        val cleanDays = estimatedDays.trim().ifBlank { "1-2 days" }.take(32)
        val cleanEmoji = emoji.trim().ifBlank { "🛍️" }.take(8)
        val cleanWalletId = sellerWalletId.trim().ifBlank { uid }.take(128)
        val encodedImage = if (imageUri != null) {
            require(context != null) { "Unable to read the selected product photo. Please try again." }
            encodeCompressedMarketImage(context, imageUri)
        } else ""
        val cleanImageUrl = CloudflareR2Client.normalizeListingImageUrl(imageUrl).take(500)

        val itemId = "mkt_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val now = System.currentTimeMillis()
        val item = MarketItem(
            id = itemId,
            sellerUid = uid,
            sellerWalletId = cleanWalletId,
            sellerName = sellerName.trim().ifBlank { "Seller" }.take(60),
            sellerHandle = sellerHandle.trim().ifBlank { "@zr_seller" }.take(32),
            sellerPhone = sellerPhone.trim().take(25),
            title = cleanTitle,
            description = cleanDesc,
            category = cleanCategory,
            condition = cleanCondition,
            location = cleanLocation,
            priceUgx = cleanPrice,
            originalPriceUgx = 0.0,
            deliveryFeeUgx = cleanDeliveryFee,
            estimatedDays = cleanDays,
            stock = cleanStock,
            soldCount = 0,
            emoji = cleanEmoji,
            accentHex = "#10B981",
            imageBase64 = encodedImage,
            imageUrl = cleanImageUrl,
            originCountryIso = originCountry.isoCode,
            originCurrency = originCountry.currencyCode,
            status = "ACTIVE",
            createdAt = now,
            updatedAt = now
        )

        if (isGuestMode) {
            guestItems.update { listOf(item) + it }
        } else {
            val payload = hashMapOf<String, Any>(
                "sellerUid" to item.sellerUid,
                "sellerWalletId" to item.sellerWalletId,
                "sellerName" to item.sellerName,
                "sellerHandle" to item.sellerHandle,
                "sellerPhone" to item.sellerPhone,
                "title" to item.title,
                "description" to item.description,
                "category" to item.category,
                "condition" to item.condition,
                "location" to item.location,
                "priceUgx" to item.priceUgx,
                "originalPriceUgx" to item.originalPriceUgx,
                "deliveryFeeUgx" to item.deliveryFeeUgx,
                "estimatedDays" to item.estimatedDays,
                "stock" to item.stock,
                "soldCount" to 0,
                "emoji" to item.emoji,
                "accentHex" to item.accentHex,
                "originCountryIso" to item.originCountryIso,
                "originCurrency" to item.originCurrency,
                "status" to "ACTIVE",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (encodedImage.isNotEmpty()) {
                payload["imageBase64"] = encodedImage
            }
            if (cleanImageUrl.isNotEmpty()) {
                payload["imageUrl"] = cleanImageUrl
            }
            itemsCol().document(itemId).set(payload).await()
        }
        sendMarketNotification(
            recipientUid = uid,
            type = NotificationType.SYSTEM,
            title = "Product Listed",
            body = "\"${item.title}\" is now live on ZR AH Market (${item.stock} in stock). Buyers won't see your personal identity.",
            targetId = item.id
        )
        Result.success(item)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logFirestoreFailure(e, OperationType.CREATE, "market_items")
        Result.failure(e)
    }

    suspend fun updateListingStockOrStatus(
        item: MarketItem,
        newStock: Int,
        newStatus: String
    ): Result<Unit> = try {
        val uid = if (isGuestMode) GuestLocalStore.GUEST_USER_ID else requireUid()
        require(item.sellerUid == uid) { "Only the seller can edit this listing." }
        val safeStock = newStock.coerceIn(0, 9999)
        val safeStatus = when {
            safeStock == 0 -> "SOLD_OUT"
            newStatus in listOf("ACTIVE", "PAUSED", "SOLD_OUT") -> newStatus
            else -> "ACTIVE"
        }
        if (isGuestMode) {
            guestItems.update { list ->
                list.map {
                    if (it.id == item.id) {
                        it.copy(stock = safeStock, status = safeStatus, updatedAt = System.currentTimeMillis())
                    } else it
                }
            }
        } else {
            itemsCol().document(item.id).update(
                mapOf(
                    "stock" to safeStock,
                    "status" to safeStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        val statusLabel = when (safeStatus) {
            "PAUSED" -> "paused"
            "SOLD_OUT" -> "marked sold out"
            else -> "active ($safeStock in stock)"
        }
        sendMarketNotification(
            recipientUid = uid,
            type = NotificationType.SYSTEM,
            title = "Inventory Updated",
            body = "\"${item.title}\" is now $statusLabel.",
            targetId = item.id
        )
        notifyBuyersWithOpenOrders(
            sellerUid = uid,
            itemId = item.id,
            title = "Order Item Updated",
            body = "\"${item.title}\" listing status changed to $statusLabel. Your existing order stays tracked."
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logFirestoreFailure(e, OperationType.UPDATE, "market_items/${item.id}")
        Result.failure(e)
    }

    suspend fun editMarketListing(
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
        originCountryIso: String = item.originCountryIso
    ): Result<MarketItem> = try {
        val uid = if (isGuestMode) GuestLocalStore.GUEST_USER_ID else requireUid()
        require(item.sellerUid == uid) { "Only the seller can edit this listing." }
        val cleanTitle = title.trim().take(100)
        require(cleanTitle.length >= 2) { "Enter a product title (at least 2 characters)." }
        val cleanDesc = description.trim().take(500)
        val cleanLocation = location.trim().ifBlank { "Kampala" }.take(80)
        val cleanCategory = category.trim().ifBlank { "Electronics" }.take(40)
        val cleanCondition = if (condition in ElijahMarketCatalog.conditions) condition else "Brand New"
        val cleanPrice = roundUgx(priceUgx)
        require(cleanPrice in 1_000.0..500_000_000.0) { "Enter a price between UGX 1,000 and UGX 500,000,000." }
        val cleanDeliveryFee = roundUgx(deliveryFeeUgx).coerceIn(0.0, 5_000_000.0)
        val originCountry = CountryCurrencyHelper.findByIso(originCountryIso)
            ?: CountryCurrencyHelper.defaultUganda
        val fairError = com.example.data.model.MarketPricingHelper.validateFairListingUgx(
            category = cleanCategory,
            condition = cleanCondition,
            priceUgx = cleanPrice,
            deliveryFeeUgx = cleanDeliveryFee,
            originCountryIso = originCountry.isoCode
        )
        require(fairError == null) { fairError ?: "Please enter a fair market price." }
        val cleanStock = stock.coerceIn(0, 9999)
        val cleanDays = estimatedDays.trim().ifBlank { "1-2 days" }.take(32)
        val cleanEmoji = emoji.trim().ifBlank { "🛍️" }.take(8)
        val nextStatus = when {
            cleanStock == 0 -> "SOLD_OUT"
            item.status == "PAUSED" -> "PAUSED"
            else -> "ACTIVE"
        }
        val nextBase64 = when {
            newImageUri != null -> {
                require(context != null) { "Unable to read the selected product photo. Please try again." }
                encodeCompressedMarketImage(context, newImageUri)
            }
            keepExistingBase64 -> item.imageBase64
            else -> ""
        }
        val cleanImageUrl = CloudflareR2Client.normalizeListingImageUrl(imageUrl).take(500)
        val now = System.currentTimeMillis()

        val updatedItem = item.copy(
            title = cleanTitle,
            description = cleanDesc,
            category = cleanCategory,
            condition = cleanCondition,
            location = cleanLocation,
            priceUgx = cleanPrice,
            deliveryFeeUgx = cleanDeliveryFee,
            estimatedDays = cleanDays,
            stock = cleanStock,
            emoji = cleanEmoji,
            imageBase64 = nextBase64,
            imageUrl = cleanImageUrl,
            originCountryIso = originCountry.isoCode,
            originCurrency = originCountry.currencyCode,
            status = nextStatus,
            updatedAt = now
        )

        if (isGuestMode) {
            guestItems.update { list ->
                list.map { if (it.id == item.id) updatedItem else it }
            }
        } else {
            itemsCol().document(item.id).update(
                mapOf(
                    "title" to updatedItem.title,
                    "description" to updatedItem.description,
                    "category" to updatedItem.category,
                    "condition" to updatedItem.condition,
                    "location" to updatedItem.location,
                    "priceUgx" to updatedItem.priceUgx,
                    "deliveryFeeUgx" to updatedItem.deliveryFeeUgx,
                    "estimatedDays" to updatedItem.estimatedDays,
                    "stock" to updatedItem.stock,
                    "emoji" to updatedItem.emoji,
                    "imageBase64" to updatedItem.imageBase64,
                    "imageUrl" to updatedItem.imageUrl,
                    "originCountryIso" to updatedItem.originCountryIso,
                    "originCurrency" to updatedItem.originCurrency,
                    "status" to updatedItem.status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        val changes = buildList {
            if (item.title != updatedItem.title) add("title")
            if (item.priceUgx != updatedItem.priceUgx) add("price")
            if (item.deliveryFeeUgx != updatedItem.deliveryFeeUgx) add("delivery fee")
            if (item.stock != updatedItem.stock) add("stock (${updatedItem.stock})")
            if (item.status != updatedItem.status) add("status (${updatedItem.status.lowercase()})")
        }.ifEmpty { listOf("details") }.joinToString(", ")
        sendMarketNotification(
            recipientUid = uid,
            type = NotificationType.SYSTEM,
            title = "Product Updated",
            body = "Updated $changes for \"${updatedItem.title}\".",
            targetId = updatedItem.id
        )
        notifyBuyersWithOpenOrders(
            sellerUid = uid,
            itemId = updatedItem.id,
            title = "Product Details Updated",
            body = "An item in your active order (\"${updatedItem.title}\") had its $changes updated."
        )
        Result.success(updatedItem)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logFirestoreFailure(e, OperationType.UPDATE, "market_items/${item.id}")
        Result.failure(e)
    }

    suspend fun deleteMarketListing(itemId: String): Result<Unit> = try {
        val uid = if (isGuestMode) GuestLocalStore.GUEST_USER_ID else requireUid()
        require(isValidDocId(itemId)) { "Invalid item ID." }
        val itemTitle = if (isGuestMode) {
            guestItems.value.firstOrNull { it.id == itemId && it.sellerUid == uid }?.title ?: "Product"
        } else {
            runCatching { itemsCol().document(itemId).get().await().getString("title") }.getOrNull().orEmpty().ifBlank { "Product" }
        }
        notifyBuyersWithOpenOrders(
            sellerUid = uid,
            itemId = itemId,
            title = "Listing Removed",
            body = "\"$itemTitle\" was removed from the catalog. Existing paid orders remain protected and tracked."
        )
        if (isGuestMode) {
            guestItems.update { list -> list.filterNot { it.id == itemId && it.sellerUid == uid } }
        } else {
            itemsCol().document(itemId).delete().await()
        }
        sendMarketNotification(
            recipientUid = uid,
            type = NotificationType.SYSTEM,
            title = "Product Removed",
            body = "\"$itemTitle\" has been removed from ZR AH Market.",
            targetId = itemId
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logFirestoreFailure(e, OperationType.DELETE, "market_items/$itemId")
        Result.failure(e)
    }

    /**
     * Pay-first checkout using the user's Elijah Wallet (debits buyer wallet, credits seller wallet,
     * decrements item stock, records ledger entry, and unlocks immediate delivery dispatch).
     */
    suspend fun placePayFirstOrderWithWallet(
        item: MarketItem,
        quantity: Int,
        buyerName: String,
        buyerPhone: String,
        deliveryAddress: String,
        deliveryNote: String,
        buyerWalletDocId: String,
        viewerCountryIso: String = "UG"
    ): Result<MarketOrder> = try {
        val buyerUid = if (isGuestMode) GuestLocalStore.GUEST_USER_ID else requireUid()
        require(item.sellerUid != buyerUid) { "You cannot buy your own listing." }
        val qty = quantity.coerceIn(1, 99)
        val cleanAddress = deliveryAddress.trim().take(200)
        require(cleanAddress.length >= 4) { "Enter a delivery address before paying." }
        val cleanPhone = buyerPhone.trim().take(25)
        require(cleanPhone.length >= 7) { "Enter a reachable phone number for courier delivery." }
        val cleanNote = deliveryNote.trim().take(160)
        val viewerCountry = CountryCurrencyHelper.findByIso(viewerCountryIso) ?: CountryCurrencyHelper.defaultUganda
        val unitUgx = com.example.data.model.MarketPricingHelper.countryAdjustedUgx(
            baseUgx = item.priceUgx,
            originCountryIso = item.originCountryIso,
            viewerCountry = viewerCountry
        )
        val delivUgx = com.example.data.model.MarketPricingHelper.countryAdjustedDeliveryUgx(
            baseFeeUgx = item.deliveryFeeUgx,
            originCountryIso = item.originCountryIso,
            viewerCountry = viewerCountry
        )
        val totalUgx = roundUgx((unitUgx * qty) + delivUgx)
        val tracking = generateTrackingCode()
        val orderId = "mord_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val now = System.currentTimeMillis()
        val participants = listOf(buyerUid, item.sellerUid).distinct()

        if (isGuestMode) {
            val currentItem = guestItems.value.firstOrNull { it.id == item.id }
                ?: error("This item is no longer available.")
            require(currentItem.stock >= qty) { "Only ${currentItem.stock} left in stock." }
            val guestUnitUgx = com.example.data.model.MarketPricingHelper.countryAdjustedUgx(
                baseUgx = currentItem.priceUgx,
                originCountryIso = currentItem.originCountryIso,
                viewerCountry = viewerCountry
            )
            val guestDelivUgx = com.example.data.model.MarketPricingHelper.countryAdjustedDeliveryUgx(
                baseFeeUgx = currentItem.deliveryFeeUgx,
                originCountryIso = currentItem.originCountryIso,
                viewerCountry = viewerCountry
            )
            val guestTotalUgx = roundUgx((guestUnitUgx * qty) + guestDelivUgx)
            guestStore?.debitWalletForMarketPurchase(
                totalUgx = guestTotalUgx,
                itemTitle = "${qty}x ${currentItem.title}",
                sellerName = currentItem.sellerName,
                trackingCode = tracking
            )?.getOrThrow()

            val nextStock = (currentItem.stock - qty).coerceAtLeast(0)
            guestItems.update { list ->
                list.map {
                    if (it.id == currentItem.id) {
                        it.copy(
                            stock = nextStock,
                            soldCount = it.soldCount + qty,
                            status = if (nextStock == 0) "SOLD_OUT" else "ACTIVE",
                            updatedAt = now
                        )
                    } else it
                }
            }
            val order = MarketOrder(
                id = orderId,
                itemId = currentItem.id,
                itemTitle = currentItem.title,
                itemEmoji = currentItem.emoji,
                itemImageBase64 = currentItem.imageBase64,
                itemImageUrl = currentItem.imageUrl,
                sellerUid = currentItem.sellerUid,
                sellerWalletId = currentItem.sellerWalletId,
                sellerName = currentItem.sellerName,
                buyerUid = buyerUid,
                buyerName = buyerName.ifBlank { "Buyer" }.take(60),
                buyerPhone = cleanPhone,
                deliveryAddress = cleanAddress,
                deliveryNote = cleanNote,
                participantUids = participants,
                quantity = qty,
                unitPriceUgx = guestUnitUgx,
                deliveryFeeUgx = guestDelivUgx,
                totalUgx = guestTotalUgx,
                paymentMethod = "ELIJAH_WALLET",
                paymentStatus = "PAID",
                deliveryStatus = "PAID_CONFIRMED",
                trackingCode = tracking,
                courierName = "ZR AH Express",
                createdAt = now,
                updatedAt = now
            )
            guestOrders.update { listOf(order) + it }
            sendMarketNotification(
                recipientUid = buyerUid,
                type = NotificationType.PAYMENT,
                title = "Order Confirmed",
                body = "Payment received for ${qty}× ${currentItem.title} ($tracking). Delivery is unlocked.",
                targetId = orderId
            )
            if (nextStock == 0) {
                sendMarketNotification(
                    recipientUid = currentItem.sellerUid,
                    type = NotificationType.SYSTEM,
                    title = "Product Sold Out",
                    body = "\"${currentItem.title}\" is now sold out. Restock in My Shop to keep selling.",
                    targetId = currentItem.id
                )
            } else if (nextStock <= 2) {
                sendMarketNotification(
                    recipientUid = currentItem.sellerUid,
                    type = NotificationType.SYSTEM,
                    title = "Low Stock Alert",
                    body = "Only $nextStock left for \"${currentItem.title}\".",
                    targetId = currentItem.id
                )
            }
            Result.success(order)
        } else {
            val walletDocId = buyerWalletDocId.trim().ifBlank { buyerUid }
            require(isValidDocId(walletDocId)) { "Invalid buyer wallet." }
            if (walletDocId == VibeReelRepository.VIP_UGX_ACCOUNT_ID) {
                val curUser = Firebase.auth.currentUser
                require(VibeReelRepository.isVipUgxOwner(curUser?.phoneNumber, curUser?.email)) {
                    "You can only pay from your own wallet."
                }
            } else {
                require(walletDocId == buyerUid) { "You can only pay from your own wallet." }
            }

            val itemRef = itemsCol().document(item.id)
            val orderRef = ordersCol().document(orderId)
            val buyerWalletRef = walletAccountsCol().document(walletDocId)
            val sellerWalletDocId = item.sellerWalletId.ifBlank { item.sellerUid }.take(128)
            val sellerWalletRef = walletAccountsCol().document(sellerWalletDocId)
            val txRef = ledgerTxCol().document("tx_mkt_${UUID.randomUUID().toString().replace("-", "").take(12)}")

            var createdOrder: MarketOrder? = null
            var remainingStock = (item.stock - qty).coerceAtLeast(0)
            firestoreDb().runTransaction { tx ->
                val itemSnap = tx.get(itemRef)
                val buyerWalletSnap = tx.get(buyerWalletRef)
                val sellerWalletSnap = tx.get(sellerWalletRef)

                require(itemSnap.exists()) { "This item is no longer available." }
                val curStock = (itemSnap.get("stock") as? Number)?.toInt() ?: 0
                val curSold = (itemSnap.get("soldCount") as? Number)?.toInt() ?: 0
                val liveOriginIso = itemSnap.getString("originCountryIso").orEmpty().ifBlank { item.originCountryIso }
                val rawLivePriceUgx = roundUgx((itemSnap.get("priceUgx") as? Number)?.toDouble() ?: item.priceUgx)
                val rawLiveFeeUgx = roundUgx((itemSnap.get("deliveryFeeUgx") as? Number)?.toDouble() ?: item.deliveryFeeUgx)
                val livePriceUgx = com.example.data.model.MarketPricingHelper.countryAdjustedUgx(
                    baseUgx = rawLivePriceUgx,
                    originCountryIso = liveOriginIso,
                    viewerCountry = viewerCountry
                )
                val liveFeeUgx = com.example.data.model.MarketPricingHelper.countryAdjustedDeliveryUgx(
                    baseFeeUgx = rawLiveFeeUgx,
                    originCountryIso = liveOriginIso,
                    viewerCountry = viewerCountry
                )
                val serverTotalUgx = roundUgx((livePriceUgx * qty) + liveFeeUgx)
                require(curStock >= qty) { "Only $curStock left in stock." }

                require(buyerWalletSnap.exists()) { "Wallet not found. Open Services to set up your wallet." }
                val frozen = buyerWalletSnap.getBoolean("cardFrozen") ?: false
                require(!frozen) { "Your wallet card is frozen. Unfreeze before paying." }

                val buyerCurrency = buyerWalletSnap.getString("currency").orEmpty().ifBlank { "USD" }
                val buyerDebitAmount = roundCents(
                    CountryCurrencyHelper.convertAmount(serverTotalUgx, "UGX", buyerCurrency)
                ).coerceAtLeast(0.01)
                val buyerBal = (buyerWalletSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                require(buyerBal >= buyerDebitAmount) {
                    "Insufficient balance (${CountryCurrencyHelper.formatAmount(buyerBal, buyerCurrency)} available, need ${CountryCurrencyHelper.formatAmount(buyerDebitAmount, buyerCurrency)})."
                }

                val buyerAcct = buyerWalletSnap.getString("accountNumber").orEmpty().ifBlank { buyerUid.take(10) }
                val buyerDisplay = buyerName.trim().ifBlank {
                    buyerWalletSnap.getString("name").orEmpty().ifBlank { "Buyer" }
                }.take(60)
                val sellerDisplay = itemSnap.getString("sellerName").orEmpty().ifBlank { item.sellerName }.take(60)
                val itemTitleLive = itemSnap.getString("title").orEmpty().ifBlank { item.title }
                val itemEmojiLive = itemSnap.getString("emoji").orEmpty().ifBlank { item.emoji }
                val itemImgLive = itemSnap.getString("imageBase64").orEmpty()
                val itemImgUrlLive = itemSnap.getString("imageUrl").orEmpty().ifBlank { item.imageUrl }

                tx.update(
                    buyerWalletRef,
                    mapOf("balance" to roundCents(buyerBal - buyerDebitAmount), "updatedAt" to FieldValue.serverTimestamp())
                )

                var sellerAcct = sellerWalletDocId.take(10)
                if (sellerWalletSnap.exists() && sellerWalletDocId != walletDocId) {
                    val sellerCurrency = sellerWalletSnap.getString("currency").orEmpty().ifBlank { "USD" }
                    val sellerCreditAmount = roundCents(
                        CountryCurrencyHelper.convertAmount(serverTotalUgx, "UGX", sellerCurrency)
                    ).coerceAtLeast(0.01)
                    val sellerBal = (sellerWalletSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                    sellerAcct = sellerWalletSnap.getString("accountNumber").orEmpty().ifBlank { sellerAcct }
                    tx.update(
                        sellerWalletRef,
                        mapOf("balance" to roundCents(sellerBal + sellerCreditAmount), "updatedAt" to FieldValue.serverTimestamp())
                    )
                }

                val nextStock = (curStock - qty).coerceAtLeast(0)
                remainingStock = nextStock
                tx.update(
                    itemRef,
                    mapOf(
                        "stock" to nextStock,
                        "soldCount" to (curSold + qty),
                        "status" to if (nextStock == 0) "SOLD_OUT" else "ACTIVE",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                tx.set(
                    txRef,
                    mapOf(
                        "fromAccountId" to walletDocId,
                        "toAccountId" to sellerWalletDocId,
                        "fromAccountNumber" to buyerAcct,
                        "toAccountNumber" to sellerAcct,
                        "fromName" to buyerDisplay,
                        "toName" to anonymousSellerLabel(item.sellerUid),
                        "participantUids" to participants,
                        "title" to "Market Order: ${qty}x $itemTitleLive".take(120),
                        "subtitle" to "Paid first • Tracking $tracking".take(160),
                        "category" to TransactionCategory.TRANSFER.name,
                        "amount" to buyerDebitAmount,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                val orderPayload = hashMapOf<String, Any>(
                    "itemId" to item.id,
                    "itemTitle" to itemTitleLive,
                    "itemEmoji" to itemEmojiLive,
                    "itemImageBase64" to itemImgLive,
                    "itemImageUrl" to itemImgUrlLive,
                    "sellerUid" to item.sellerUid,
                    "sellerWalletId" to sellerWalletDocId,
                    "sellerName" to sellerDisplay,
                    "buyerUid" to buyerUid,
                    "buyerName" to buyerDisplay,
                    "buyerPhone" to cleanPhone,
                    "deliveryAddress" to cleanAddress,
                    "deliveryNote" to cleanNote,
                    "participantUids" to participants,
                    "quantity" to qty,
                    "unitPriceUgx" to livePriceUgx,
                    "deliveryFeeUgx" to liveFeeUgx,
                    "totalUgx" to serverTotalUgx,
                    "paymentMethod" to "ELIJAH_WALLET",
                    "paymentStatus" to "PAID",
                    "deliveryStatus" to "PAID_CONFIRMED",
                    "trackingCode" to tracking,
                    "courierName" to "ZR AH Express",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                tx.set(orderRef, orderPayload)

                createdOrder = MarketOrder(
                    id = orderId,
                    itemId = item.id,
                    itemTitle = itemTitleLive,
                    itemEmoji = itemEmojiLive,
                    itemImageBase64 = itemImgLive,
                    itemImageUrl = itemImgUrlLive,
                    sellerUid = item.sellerUid,
                    sellerWalletId = sellerWalletDocId,
                    sellerName = sellerDisplay,
                    buyerUid = buyerUid,
                    buyerName = buyerDisplay,
                    buyerPhone = cleanPhone,
                    deliveryAddress = cleanAddress,
                    deliveryNote = cleanNote,
                    participantUids = participants,
                    quantity = qty,
                    unitPriceUgx = livePriceUgx,
                    deliveryFeeUgx = liveFeeUgx,
                    totalUgx = serverTotalUgx,
                    paymentMethod = "ELIJAH_WALLET",
                    paymentStatus = "PAID",
                    deliveryStatus = "PAID_CONFIRMED",
                    trackingCode = tracking,
                    courierName = "ZR AH Express",
                    createdAt = now,
                    updatedAt = now
                )
            }.await()

            val placed = requireNotNull(createdOrder)
            sendMarketNotification(
                recipientUid = buyerUid,
                type = NotificationType.PAYMENT,
                title = "Order Confirmed",
                body = "Payment received for ${qty}× ${placed.itemTitle} (${placed.trackingCode}). Delivery is unlocked.",
                targetId = placed.id
            )
            sendMarketNotification(
                recipientUid = placed.sellerUid,
                type = NotificationType.PAYMENT,
                title = "New Paid Order",
                body = "${placed.buyerName} ordered ${qty}× ${placed.itemTitle} (${placed.trackingCode}). Ready to dispatch.",
                targetId = placed.id
            )
            if (remainingStock == 0) {
                sendMarketNotification(
                    recipientUid = placed.sellerUid,
                    type = NotificationType.SYSTEM,
                    title = "Product Sold Out",
                    body = "\"${placed.itemTitle}\" is now sold out. Restock in My Shop to keep selling.",
                    targetId = placed.itemId
                )
            } else if (remainingStock <= 2) {
                sendMarketNotification(
                    recipientUid = placed.sellerUid,
                    type = NotificationType.SYSTEM,
                    title = "Low Stock Alert",
                    body = "Only $remainingStock left for \"${placed.itemTitle}\".",
                    targetId = placed.itemId
                )
            }
            Result.success(placed)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logFirestoreFailure(e, OperationType.CREATE, "market_orders")
        Result.failure(e)
    }

    /**
     * Pay-first checkout via OBPay Mobile Money. Delivery only unlocks when payment confirms settled;
     * if awaiting phone PIN confirmation, the order is saved with delivery locked until payment clears.
     */
    suspend fun placePayFirstOrderWithMobileMoney(
        item: MarketItem,
        quantity: Int,
        buyerName: String,
        buyerEmail: String,
        paymentPhone: String,
        deliveryAddress: String,
        deliveryNote: String,
        viewerCountryIso: String = "UG",
        registeredPhone: String = ""
    ): Result<Pair<MarketOrder, String>> = try {
        val buyerUid = if (isGuestMode) GuestLocalStore.GUEST_USER_ID else requireUid()
        require(item.sellerUid != buyerUid) { "You cannot buy your own listing." }
        val qty = quantity.coerceIn(1, 99)
        require(item.stock >= qty) { "Only ${item.stock} left in stock." }
        val cleanAddress = deliveryAddress.trim().take(200)
        require(cleanAddress.length >= 4) { "Enter a delivery address before paying." }
        val viewerCountry = CountryCurrencyHelper.findByIso(viewerCountryIso) ?: CountryCurrencyHelper.defaultUganda
        val dialDigits = viewerCountry.dialCode.filter { it.isDigit() }.ifBlank { "256" }
        val enforcedRegPhone = registeredPhone.trim()
        require(enforcedRegPhone.isNotBlank()) {
            "Register and verify your phone number in Profile before paying with ST."
        }
        if (paymentPhone.isNotBlank()) {
            require(com.example.auth.PhoneLoginHelper.matchesRegisteredPhone(enforcedRegPhone, paymentPhone)) {
                "Funds can only be moved on your registered phone number (${ObPayClient.formatPhoneForDisplay(enforcedRegPhone, dialDigits)})."
            }
        }
        val intlPhone = ObPayClient.toInternationalPhone(enforcedRegPhone, dialDigits).take(25)
        require(intlPhone.count { it.isDigit() } in 9..15) { "Enter a valid ST phone number." }
        val cleanNote = deliveryNote.trim().take(160)

        val unitUgx = com.example.data.model.MarketPricingHelper.countryAdjustedUgx(
            baseUgx = item.priceUgx,
            originCountryIso = item.originCountryIso,
            viewerCountry = viewerCountry
        )
        val feeUgx = com.example.data.model.MarketPricingHelper.countryAdjustedDeliveryUgx(
            baseFeeUgx = item.deliveryFeeUgx,
            originCountryIso = item.originCountryIso,
            viewerCountry = viewerCountry
        )
        val totalUgx = roundUgx((unitUgx * qty) + feeUgx)
        val sendCurrency = viewerCountry.currencyCode.trim().uppercase().ifBlank { "UGX" }
        val sendAmount = if (sendCurrency == "UGX") {
            totalUgx
        } else {
            val converted = CountryCurrencyHelper.convertAmount(totalUgx, "UGX", sendCurrency)
            kotlin.math.round(converted * 100.0) / 100.0
        }
        val ref = ObPayClient.generateReference()

        val collectResult = ObPayClient.collectPaymentParsed(
            phone = intlPhone,
            amount = sendAmount,
            customerName = buyerName.ifBlank { "ZR AH Buyer" },
            customerEmail = buyerEmail.ifBlank { "buyer@zr.app" },
            reference = ref,
            purpose = ObPayPurpose.BILL_PAYMENT,
            targetLabel = "${qty}x ${item.title}",
            currency = sendCurrency
        )

        if (!collectResult.isHttpSuccess) {
            return Result.failure(IllegalStateException(collectResult.userMessage))
        }

        val isPaid = collectResult.isConfirmedSettled
        val paymentStatus = if (isPaid) "PAID" else "AWAITING_PIN"
        val deliveryStatus = if (isPaid) "PAID_CONFIRMED" else "AWAITING_PAYMENT"
        val tracking = generateTrackingCode()
        val orderId = "mord_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val now = System.currentTimeMillis()
        val participants = listOf(buyerUid, item.sellerUid).distinct()

        if (isGuestMode) {
            if (isPaid) {
                val nextStock = (item.stock - qty).coerceAtLeast(0)
                guestItems.update { list ->
                    list.map {
                        if (it.id == item.id) {
                            it.copy(
                                stock = nextStock,
                                soldCount = it.soldCount + qty,
                                status = if (nextStock == 0) "SOLD_OUT" else "ACTIVE",
                                updatedAt = now
                            )
                        } else it
                    }
                }
            }
            guestStore?.recordObPayCollection(
                phone = intlPhone,
                amount = sendAmount,
                reference = ref,
                gatewayStatus = collectResult.gatewayStatus,
                gatewayMessage = collectResult.userMessage,
                isConfirmedSettled = isPaid,
                purpose = ObPayPurpose.BILL_PAYMENT,
                targetLabel = "${qty}x ${item.title}",
                currency = sendCurrency
            )
            val order = MarketOrder(
                id = orderId,
                itemId = item.id,
                itemTitle = item.title,
                itemEmoji = item.emoji,
                itemImageBase64 = item.imageBase64,
                itemImageUrl = item.imageUrl,
                sellerUid = item.sellerUid,
                sellerWalletId = item.sellerWalletId,
                sellerName = item.sellerName,
                buyerUid = buyerUid,
                buyerName = buyerName.ifBlank { "Buyer" }.take(60),
                buyerPhone = intlPhone,
                deliveryAddress = cleanAddress,
                deliveryNote = cleanNote,
                participantUids = participants,
                quantity = qty,
                unitPriceUgx = unitUgx,
                deliveryFeeUgx = feeUgx,
                totalUgx = totalUgx,
                paymentMethod = "MOBILE_MONEY",
                paymentStatus = paymentStatus,
                deliveryStatus = deliveryStatus,
                trackingCode = tracking,
                courierName = "ZR AH Express",
                createdAt = now,
                updatedAt = now
            )
            guestOrders.update { listOf(order) + it }
            if (isPaid) {
                sendMarketNotification(
                    recipientUid = buyerUid,
                    type = NotificationType.PAYMENT,
                    title = "Order Confirmed",
                    body = "Payment confirmed for ${qty}× ${item.title} ($tracking). Delivery is unlocked.",
                    targetId = orderId
                )
                sendMarketNotification(
                    recipientUid = item.sellerUid,
                    type = NotificationType.PAYMENT,
                    title = "New Paid Order",
                    body = "${order.buyerName} paid for ${qty}× ${item.title} ($tracking). Ready to dispatch.",
                    targetId = orderId
                )
            } else {
                sendMarketNotification(
                    recipientUid = buyerUid,
                    type = NotificationType.PAYMENT,
                    title = "Payment Required",
                    body = "Approve your payment prompt to unlock delivery for ${qty}× ${item.title} ($tracking).",
                    targetId = orderId
                )
                sendMarketNotification(
                    recipientUid = item.sellerUid,
                    type = NotificationType.SYSTEM,
                    title = "Pending Order Received",
                    body = "${order.buyerName} started an order for ${qty}× ${item.title} ($tracking). Awaiting payment.",
                    targetId = orderId
                )
            }
            Result.success(order to collectResult.userMessage)
        } else {
            val itemRef = itemsCol().document(item.id)
            val orderRef = ordersCol().document(orderId)
            val sellerWalletDocId = item.sellerWalletId.ifBlank { item.sellerUid }.take(128)
            val sellerWalletRef = walletAccountsCol().document(sellerWalletDocId)
            val txRef = ledgerTxCol().document("tx_momo_${UUID.randomUUID().toString().replace("-", "").take(12)}")
            val buyerDisplay = buyerName.ifBlank { "Buyer" }.take(60)
            val displayPhone = ObPayClient.formatPhoneForDisplay(intlPhone)

            firestoreDb().runTransaction { tx ->
                val itemSnap = tx.get(itemRef)
                val sellerSnap = if (isPaid) tx.get(sellerWalletRef) else null
                require(itemSnap.exists()) { "This item is no longer available." }
                val curStock = (itemSnap.get("stock") as? Number)?.toInt() ?: 0
                val curSold = (itemSnap.get("soldCount") as? Number)?.toInt() ?: 0
                require(curStock >= qty) { "Only $curStock left in stock." }

                if (isPaid) {
                    val nextStock = (curStock - qty).coerceAtLeast(0)
                    tx.update(
                        itemRef,
                        mapOf(
                            "stock" to nextStock,
                            "soldCount" to (curSold + qty),
                            "status" to if (nextStock == 0) "SOLD_OUT" else "ACTIVE",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    if (sellerSnap != null && sellerSnap.exists()) {
                        val sellerCurrency = sellerSnap.getString("currency").orEmpty().ifBlank { "USD" }
                        val creditAmt = roundCents(
                            CountryCurrencyHelper.convertAmount(totalUgx, "UGX", sellerCurrency)
                        ).coerceAtLeast(0.01)
                        val sellerBal = (sellerSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                        tx.update(
                            sellerWalletRef,
                            mapOf("balance" to roundCents(sellerBal + creditAmt), "updatedAt" to FieldValue.serverTimestamp())
                        )
                    }
                    tx.set(
                        txRef,
                        mapOf(
                            "fromAccountId" to "mobile_money_obpay",
                            "toAccountId" to sellerWalletDocId,
                            "fromAccountNumber" to displayPhone.take(24),
                            "toAccountNumber" to "MARKET",
                            "fromName" to "ST",
                            "toName" to anonymousSellerLabel(item.sellerUid),
                            "participantUids" to participants,
                            "title" to "Market Order: ${qty}x ${item.title}".take(120),
                            "subtitle" to "Paid via ST ($displayPhone)".take(160),
                            "category" to TransactionCategory.TRANSFER.name,
                            "amount" to totalUgx,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                tx.set(
                    orderRef,
                    mapOf(
                        "itemId" to item.id,
                        "itemTitle" to item.title,
                        "itemEmoji" to item.emoji,
                        "itemImageBase64" to item.imageBase64,
                        "itemImageUrl" to item.imageUrl,
                        "sellerUid" to item.sellerUid,
                        "sellerWalletId" to sellerWalletDocId,
                        "sellerName" to item.sellerName,
                        "buyerUid" to buyerUid,
                        "buyerName" to buyerDisplay,
                        "buyerPhone" to intlPhone,
                        "deliveryAddress" to cleanAddress,
                        "deliveryNote" to cleanNote,
                        "participantUids" to participants,
                        "quantity" to qty,
                        "unitPriceUgx" to unitUgx,
                        "deliveryFeeUgx" to feeUgx,
                        "totalUgx" to totalUgx,
                        "paymentMethod" to "MOBILE_MONEY",
                        "paymentStatus" to paymentStatus,
                        "deliveryStatus" to deliveryStatus,
                        "trackingCode" to tracking,
                        "courierName" to "ZR AH Express",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            val order = MarketOrder(
                id = orderId,
                itemId = item.id,
                itemTitle = item.title,
                itemEmoji = item.emoji,
                itemImageBase64 = item.imageBase64,
                itemImageUrl = item.imageUrl,
                sellerUid = item.sellerUid,
                sellerWalletId = sellerWalletDocId,
                sellerName = item.sellerName,
                buyerUid = buyerUid,
                buyerName = buyerDisplay,
                buyerPhone = intlPhone,
                deliveryAddress = cleanAddress,
                deliveryNote = cleanNote,
                participantUids = participants,
                quantity = qty,
                unitPriceUgx = unitUgx,
                deliveryFeeUgx = feeUgx,
                totalUgx = totalUgx,
                paymentMethod = "MOBILE_MONEY",
                paymentStatus = paymentStatus,
                deliveryStatus = deliveryStatus,
                trackingCode = tracking,
                courierName = "ZR AH Express",
                createdAt = now,
                updatedAt = now
            )
            if (isPaid) {
                sendMarketNotification(
                    recipientUid = buyerUid,
                    type = NotificationType.PAYMENT,
                    title = "Order Confirmed",
                    body = "Payment confirmed for ${qty}× ${item.title} ($tracking). Delivery is unlocked.",
                    targetId = orderId
                )
                sendMarketNotification(
                    recipientUid = item.sellerUid,
                    type = NotificationType.PAYMENT,
                    title = "New Paid Order",
                    body = "$buyerDisplay paid for ${qty}× ${item.title} ($tracking). Ready to dispatch.",
                    targetId = orderId
                )
            } else {
                sendMarketNotification(
                    recipientUid = buyerUid,
                    type = NotificationType.PAYMENT,
                    title = "Payment Required",
                    body = "Approve your payment prompt to unlock delivery for ${qty}× ${item.title} ($tracking).",
                    targetId = orderId
                )
                sendMarketNotification(
                    recipientUid = item.sellerUid,
                    type = NotificationType.SYSTEM,
                    title = "Pending Order Received",
                    body = "$buyerDisplay started an order for ${qty}× ${item.title} ($tracking). Awaiting payment.",
                    targetId = orderId
                )
            }
            Result.success(order to collectResult.userMessage)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logFirestoreFailure(e, OperationType.CREATE, "market_orders")
        Result.failure(IllegalStateException(ObPayClient.sanitizeErrorMessage(e.message)))
    }

    /**
     * Completes an unpaid/AWAITING_PIN order with Elijah Wallet so payment clears and delivery unlocks.
     */
    suspend fun completePendingOrderWithWallet(
        order: MarketOrder,
        buyerWalletDocId: String
    ): Result<Unit> = try {
        val buyerUid = if (isGuestMode) GuestLocalStore.GUEST_USER_ID else requireUid()
        require(order.buyerUid == buyerUid) { "Only the buyer can complete payment for this order." }
        require(order.paymentStatus == "AWAITING_PIN") { "This order is already paid." }

        if (isGuestMode) {
            val currentItem = guestItems.value.firstOrNull { it.id == order.itemId }
            if (currentItem != null) {
                require(currentItem.stock >= order.quantity) { "Only ${currentItem.stock} left in stock." }
            }
            guestStore?.debitWalletForMarketPurchase(
                totalUgx = order.totalUgx,
                itemTitle = "${order.quantity}x ${order.itemTitle}",
                sellerName = order.sellerName,
                trackingCode = order.trackingCode
            )?.getOrThrow()
            val now = System.currentTimeMillis()
            if (currentItem != null) {
                val nextStock = (currentItem.stock - order.quantity).coerceAtLeast(0)
                guestItems.update { list ->
                    list.map {
                        if (it.id == currentItem.id) {
                            it.copy(
                                stock = nextStock,
                                soldCount = it.soldCount + order.quantity,
                                status = if (nextStock == 0) "SOLD_OUT" else "ACTIVE",
                                updatedAt = now
                            )
                        } else it
                    }
                }
            }
            guestOrders.update { list ->
                list.map {
                    if (it.id == order.id) {
                        it.copy(
                            paymentMethod = "ELIJAH_WALLET",
                            paymentStatus = "PAID",
                            deliveryStatus = "PAID_CONFIRMED",
                            updatedAt = now
                        )
                    } else it
                }
            }
            sendMarketNotification(
                recipientUid = order.buyerUid,
                type = NotificationType.PAYMENT,
                title = "Payment Confirmed",
                body = "Delivery is now unlocked for ${order.quantity}× ${order.itemTitle} (${order.trackingCode}).",
                targetId = order.id
            )
            sendMarketNotification(
                recipientUid = order.sellerUid,
                type = NotificationType.PAYMENT,
                title = "Order Paid — Ready to Ship",
                body = "${order.buyerName} completed payment for ${order.quantity}× ${order.itemTitle} (${order.trackingCode}).",
                targetId = order.id
            )
            Result.success(Unit)
        } else {
            val walletDocId = buyerWalletDocId.trim().ifBlank { buyerUid }
            require(isValidDocId(walletDocId)) { "Invalid wallet." }
            if (walletDocId == VibeReelRepository.VIP_UGX_ACCOUNT_ID) {
                val curUser = Firebase.auth.currentUser
                require(VibeReelRepository.isVipUgxOwner(curUser?.phoneNumber, curUser?.email)) {
                    "You can only pay from your own wallet."
                }
            } else {
                require(walletDocId == buyerUid) { "You can only pay from your own wallet." }
            }

            val orderRef = ordersCol().document(order.id)
            val itemRef = itemsCol().document(order.itemId)
            val buyerWalletRef = walletAccountsCol().document(walletDocId)
            val sellerWalletDocId = order.sellerWalletId.ifBlank { order.sellerUid }.take(128)
            val sellerWalletRef = walletAccountsCol().document(sellerWalletDocId)
            val txRef = ledgerTxCol().document("tx_mkt_${UUID.randomUUID().toString().replace("-", "").take(12)}")

            firestoreDb().runTransaction { tx ->
                val orderSnap = tx.get(orderRef)
                val itemSnap = tx.get(itemRef)
                val buyerWalletSnap = tx.get(buyerWalletRef)
                val sellerWalletSnap = tx.get(sellerWalletRef)

                require(orderSnap.exists()) { "Order not found." }
                require(orderSnap.getString("paymentStatus") == "AWAITING_PIN") { "Order is already paid." }
                require(buyerWalletSnap.exists()) { "Wallet not found." }
                val frozen = buyerWalletSnap.getBoolean("cardFrozen") ?: false
                require(!frozen) { "Your wallet card is frozen." }

                val buyerCurrency = buyerWalletSnap.getString("currency").orEmpty().ifBlank { "USD" }
                val debitAmt = roundCents(
                    CountryCurrencyHelper.convertAmount(order.totalUgx, "UGX", buyerCurrency)
                ).coerceAtLeast(0.01)
                val buyerBal = (buyerWalletSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                require(buyerBal >= debitAmt) {
                    "Insufficient balance (${CountryCurrencyHelper.formatAmount(buyerBal, buyerCurrency)} available, need ${CountryCurrencyHelper.formatAmount(debitAmt, buyerCurrency)})."
                }

                if (itemSnap.exists()) {
                    val curStock = (itemSnap.get("stock") as? Number)?.toInt() ?: 0
                    val curSold = (itemSnap.get("soldCount") as? Number)?.toInt() ?: 0
                    require(curStock >= order.quantity) { "Only $curStock left in stock." }
                    val nextStock = (curStock - order.quantity).coerceAtLeast(0)
                    tx.update(
                        itemRef,
                        mapOf(
                            "stock" to nextStock,
                            "soldCount" to (curSold + order.quantity),
                            "status" to if (nextStock == 0) "SOLD_OUT" else "ACTIVE",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                tx.update(
                    buyerWalletRef,
                    mapOf("balance" to roundCents(buyerBal - debitAmt), "updatedAt" to FieldValue.serverTimestamp())
                )
                if (sellerWalletSnap.exists() && sellerWalletDocId != walletDocId) {
                    val sellerCurrency = sellerWalletSnap.getString("currency").orEmpty().ifBlank { "USD" }
                    val creditAmt = roundCents(
                        CountryCurrencyHelper.convertAmount(order.totalUgx, "UGX", sellerCurrency)
                    ).coerceAtLeast(0.01)
                    val sellerBal = (sellerWalletSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                    tx.update(
                        sellerWalletRef,
                        mapOf("balance" to roundCents(sellerBal + creditAmt), "updatedAt" to FieldValue.serverTimestamp())
                    )
                }
                tx.set(
                    txRef,
                    mapOf(
                        "fromAccountId" to walletDocId,
                        "toAccountId" to sellerWalletDocId,
                        "fromAccountNumber" to (buyerWalletSnap.getString("accountNumber") ?: ""),
                        "toAccountNumber" to (sellerWalletSnap.getString("accountNumber") ?: "MARKET"),
                        "fromName" to order.buyerName,
                        "toName" to anonymousSellerLabel(order.sellerUid),
                        "participantUids" to order.participantUids,
                        "title" to "Market Order: ${order.quantity}x ${order.itemTitle}".take(120),
                        "subtitle" to "Paid first • Tracking ${order.trackingCode}".take(160),
                        "category" to TransactionCategory.TRANSFER.name,
                        "amount" to debitAmt,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    orderRef,
                    mapOf(
                        "paymentMethod" to "ELIJAH_WALLET",
                        "paymentStatus" to "PAID",
                        "deliveryStatus" to "PAID_CONFIRMED",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            sendMarketNotification(
                recipientUid = order.buyerUid,
                type = NotificationType.PAYMENT,
                title = "Payment Confirmed",
                body = "Delivery is now unlocked for ${order.quantity}× ${order.itemTitle} (${order.trackingCode}).",
                targetId = order.id
            )
            sendMarketNotification(
                recipientUid = order.sellerUid,
                type = NotificationType.PAYMENT,
                title = "Order Paid — Ready to Ship",
                body = "${order.buyerName} completed payment for ${order.quantity}× ${order.itemTitle} (${order.trackingCode}).",
                targetId = order.id
            )
            Result.success(Unit)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logFirestoreFailure(e, OperationType.UPDATE, "market_orders/${order.id}")
        Result.failure(e)
    }

    /**
     * Advances delivery steps strictly ONLY after paymentStatus == "PAID".
     */
    suspend fun advanceOrderDelivery(order: MarketOrder, nextDeliveryStatus: String): Result<Unit> = try {
        val uid = if (isGuestMode) GuestLocalStore.GUEST_USER_ID else requireUid()
        require(order.paymentStatus == "PAID") { "User must pay first before delivery can begin." }
        val allowed = listOf("PAID_CONFIRMED", "PACKED", "IN_TRANSIT", "DELIVERED")
        require(nextDeliveryStatus in allowed) { "Invalid delivery status." }
        val isSellerOrExpress = order.sellerUid == uid ||
            (order.buyerUid == uid && order.sellerUid == ElijahMarketCatalog.EXPRESS_SELLER_UID)
        val isBuyerConfirmingReceipt = order.buyerUid == uid &&
            order.deliveryStatus == "IN_TRANSIT" &&
            nextDeliveryStatus == "DELIVERED"
        require(isSellerOrExpress || isBuyerConfirmingReceipt) {
            "Not authorized to update delivery for this order."
        }

        if (isGuestMode) {
            guestOrders.update { list ->
                list.map {
                    if (it.id == order.id) {
                        it.copy(deliveryStatus = nextDeliveryStatus, updatedAt = System.currentTimeMillis())
                    } else it
                }
            }
        } else {
            ordersCol().document(order.id).update(
                mapOf(
                    "paymentMethod" to order.paymentMethod,
                    "paymentStatus" to "PAID",
                    "deliveryStatus" to nextDeliveryStatus,
                    "courierName" to order.courierName.ifBlank { "ZR AH Express" },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        val statusHeadline = when (nextDeliveryStatus) {
            "PACKED" -> "Order Packed"
            "IN_TRANSIT" -> "Order On the Way"
            "DELIVERED" -> "Order Delivered"
            else -> "Order Updated"
        }
        if (isBuyerConfirmingReceipt) {
            sendMarketNotification(
                recipientUid = order.sellerUid,
                type = NotificationType.SYSTEM,
                title = "Delivery Confirmed",
                body = "Buyer confirmed receipt of ${order.quantity}× ${order.itemTitle} (${order.trackingCode}).",
                targetId = order.id
            )
        } else {
            sendMarketNotification(
                recipientUid = order.buyerUid,
                type = NotificationType.SYSTEM,
                title = statusHeadline,
                body = "${order.quantity}× ${order.itemTitle} (${order.trackingCode}) is now $nextDeliveryStatus.",
                targetId = order.id
            )
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logFirestoreFailure(e, OperationType.UPDATE, "market_orders/${order.id}")
        Result.failure(e)
    }

    private fun generateTrackingCode(): String {
        val digits = (1000..9999).random()
        return "DLV-$digits"
    }

    private suspend fun encodeCompressedMarketImage(context: Context, uri: Uri): String =
        withContext(Dispatchers.IO) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            } ?: error("Could not read selected product photo")

            val maxSide = 720
            var sampleSize = 1
            while ((bounds.outWidth / sampleSize) > maxSide * 2 || (bounds.outHeight / sampleSize) > maxSide * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: error("Unsupported image format")

            var encoded = compressWithinBudget(decoded, maxSide = 720, startQuality = 78, minQuality = 24)
            if (encoded.length > 340_000) {
                encoded = compressWithinBudget(decoded, maxSide = 480, startQuality = 68, minQuality = 20)
            }
            if (encoded.length > 340_000) {
                encoded = compressWithinBudget(decoded, maxSide = 360, startQuality = 56, minQuality = 18)
            }
            decoded.recycle()
            require(encoded.length <= 350_000) {
                "Selected image is too large to upload. Please pick a smaller photo."
            }
            encoded
        }

    private fun compressWithinBudget(
        source: Bitmap,
        maxSide: Int,
        startQuality: Int,
        minQuality: Int
    ): String {
        val ratio = minOf(1f, maxSide.toFloat() / maxOf(source.width, source.height).toFloat())
        val scaled = if (ratio < 1f) {
            Bitmap.createScaledBitmap(
                source,
                (source.width * ratio).toInt().coerceAtLeast(1),
                (source.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else source

        var quality = startQuality
        var encoded: String
        do {
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            quality -= 10
        } while (encoded.length > 320_000 && quality >= minQuality)

        if (scaled !== source) scaled.recycle()
        return encoded
    }
}
