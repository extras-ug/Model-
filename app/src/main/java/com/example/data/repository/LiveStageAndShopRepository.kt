package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Base64
import com.example.R
import com.example.data.model.LiveGuest
import com.example.data.model.LiveShopItem
import com.example.data.model.LiveShopOrder
import com.example.data.model.LiveStream
import com.example.data.model.TransactionCategory
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import java.io.ByteArrayOutputStream
import java.util.UUID
import kotlin.math.roundToLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class LiveStageAndShopRepository(
    private val db: FirebaseFirestore?,
    private val userId: String,
    val isGuestMode: Boolean = false
) {
    constructor(context: Context, userId: String, isGuestMode: Boolean = false) : this(
        db = if (isGuestMode) null else FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id)),
        userId = userId,
        isGuestMode = isGuestMode
    )

    private val guestRosterMap = MutableStateFlow<Map<String, List<LiveGuest>>>(emptyMap())
    private val guestShopItemsMap = MutableStateFlow<Map<String, List<LiveShopItem>>>(emptyMap())
    private val guestShopOrdersMap = MutableStateFlow<Map<String, List<LiveShopOrder>>>(emptyMap())

    private fun firestoreDb(): FirebaseFirestore =
        requireNotNull(db) { "Cloud Firestore requires signing in with Google." }

    private fun streamDoc(streamId: String) =
        firestoreDb().collection("live_streams").document(streamId)

    private fun guestsCol(streamId: String) = streamDoc(streamId).collection("guests")
    private fun shopItemsCol(streamId: String) = streamDoc(streamId).collection("shop_items")
    private fun shopOrdersCol(streamId: String) = streamDoc(streamId).collection("shop_orders")
    private fun walletAccountsCol() = firestoreDb().collection("wallet_accounts")
    private fun ledgerTxCol() = firestoreDb().collection("ledger_transactions")

    private fun requireUid(): String {
        val current = Firebase.auth.currentUser?.uid ?: userId
        require(current.isNotBlank()) { "User must be signed in." }
        return current
    }

    private fun roundCents(value: Double): Double = (value * 100.0).roundToLong() / 100.0

    private fun DocumentSnapshot.millis(field: String): Long {
        val ts: Timestamp? = getTimestamp(field, ServerTimestampBehavior.ESTIMATE)
        if (ts != null) return ts.toDate().time
        return (get(field) as? Number)?.toLong() ?: System.currentTimeMillis()
    }

    private fun DocumentSnapshot.intVal(field: String, default: Int = 0): Int =
        (get(field) as? Number)?.toInt() ?: default

    private fun DocumentSnapshot.doubleVal(field: String, default: Double = 0.0): Double =
        (get(field) as? Number)?.toDouble() ?: default

    private fun toLiveGuest(doc: DocumentSnapshot): LiveGuest? {
        if (!doc.exists()) return null
        return LiveGuest(
            streamId = doc.getString("streamId").orEmpty(),
            hostUid = doc.getString("hostUid").orEmpty(),
            userId = doc.getString("userId").orEmpty().ifBlank { doc.id },
            displayName = doc.getString("displayName").orEmpty().ifBlank { "Member" },
            handle = doc.getString("handle").orEmpty().ifBlank { "@member" },
            status = doc.getString("status").orEmpty().ifBlank { "REQUESTED" },
            role = doc.getString("role").orEmpty().ifBlank { "GUEST" },
            isMuted = doc.getBoolean("isMuted") ?: false,
            isCameraOn = doc.getBoolean("isCameraOn") ?: true,
            createdAt = doc.millis("createdAt"),
            updatedAt = doc.millis("updatedAt")
        )
    }

    private fun toShopItem(doc: DocumentSnapshot): LiveShopItem? {
        if (!doc.exists()) return null
        return LiveShopItem(
            id = doc.id,
            streamId = doc.getString("streamId").orEmpty(),
            sellerUid = doc.getString("sellerUid").orEmpty(),
            sellerName = doc.getString("sellerName").orEmpty().ifBlank { "Seller" },
            title = doc.getString("title").orEmpty(),
            description = doc.getString("description").orEmpty(),
            category = doc.getString("category").orEmpty().ifBlank { "Other" },
            emoji = doc.getString("emoji").orEmpty().ifBlank { "🛍️" },
            accentHex = doc.getString("accentHex").orEmpty().ifBlank { "#10B981" },
            mediaType = doc.getString("mediaType").orEmpty().ifBlank { "EMOJI" },
            mediaDataBase64 = doc.getString("mediaDataBase64").orEmpty(),
            mediaUrl = doc.getString("mediaUrl").orEmpty(),
            priceUsd = doc.doubleVal("priceUsd", 0.0),
            stock = doc.intVal("stock", 0),
            soldCount = doc.intVal("soldCount", 0),
            isPinned = doc.getBoolean("isPinned") ?: false,
            createdAt = doc.millis("createdAt"),
            updatedAt = doc.millis("updatedAt")
        )
    }

    private fun toShopOrder(doc: DocumentSnapshot): LiveShopOrder? {
        if (!doc.exists()) return null
        val participants = (doc.get("participantUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        return LiveShopOrder(
            id = doc.id,
            streamId = doc.getString("streamId").orEmpty(),
            itemId = doc.getString("itemId").orEmpty(),
            itemTitle = doc.getString("itemTitle").orEmpty(),
            itemEmoji = doc.getString("itemEmoji").orEmpty().ifBlank { "🛍️" },
            itemMediaDataBase64 = doc.getString("itemMediaDataBase64").orEmpty(),
            buyerUid = doc.getString("buyerUid").orEmpty(),
            buyerName = doc.getString("buyerName").orEmpty().ifBlank { "Buyer" },
            sellerUid = doc.getString("sellerUid").orEmpty(),
            participantUids = participants,
            quantity = doc.intVal("quantity", 1),
            unitPriceUsd = doc.doubleVal("unitPriceUsd", 0.0),
            totalUsd = doc.doubleVal("totalUsd", 0.0),
            status = doc.getString("status").orEmpty().ifBlank { "PAID" },
            createdAt = doc.millis("createdAt")
        )
    }

    // --- Real-time Observers ---

    fun observeGuests(streamId: String): Flow<List<LiveGuest>> {
        if (isGuestMode) {
            return guestRosterMap.map { it[streamId].orEmpty().sortedByDescending { g -> g.updatedAt } }
        }
        return guestsCol(streamId)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull(::toLiveGuest)
                    .filter { it.status != "DECLINED" }
                    .sortedBy { it.createdAt }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error as? Exception ?: Exception(error), OperationType.LIST, "live_streams/$streamId/guests")
                emit(emptyList())
            }
    }

    fun observeShopItems(streamId: String): Flow<List<LiveShopItem>> {
        if (isGuestMode) {
            return guestShopItemsMap.map {
                it[streamId].orEmpty().sortedWith(
                    compareByDescending<LiveShopItem> { item -> item.isPinned }
                        .thenByDescending { item -> item.createdAt }
                )
            }
        }
        return shopItemsCol(streamId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull(::toShopItem)
                    .sortedWith(compareByDescending<LiveShopItem> { it.isPinned }.thenByDescending { it.createdAt })
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error as? Exception ?: Exception(error), OperationType.LIST, "live_streams/$streamId/shop_items")
                emit(emptyList())
            }
    }

    fun observeShopOrders(streamId: String): Flow<List<LiveShopOrder>> {
        if (isGuestMode) {
            return guestShopOrdersMap.map { it[streamId].orEmpty().sortedByDescending { o -> o.createdAt } }
        }
        val uid = Firebase.auth.currentUser?.uid ?: userId
        if (uid.isBlank()) return MutableStateFlow(emptyList())
        return shopOrdersCol(streamId)
            .whereArrayContains("participantUids", uid)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull(::toShopOrder).sortedByDescending { it.createdAt }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error as? Exception ?: Exception(error), OperationType.LIST, "live_streams/$streamId/shop_orders")
                emit(emptyList())
            }
    }

    // --- Co-host / Multi-Guest Stage Actions ---

    suspend fun requestToJoinLive(
        stream: LiveStream,
        displayName: String,
        handle: String
    ): Result<Unit> = try {
        val uid = requireUid()
        if (stream.hostUid == uid) return Result.success(Unit)
        val now = System.currentTimeMillis()
        val guest = LiveGuest(
            streamId = stream.id,
            hostUid = stream.hostUid,
            userId = uid,
            displayName = displayName.ifBlank { "Viewer" }.take(60),
            handle = handle.ifBlank { "@viewer" }.take(40),
            status = "REQUESTED",
            role = "GUEST",
            isMuted = false,
            isCameraOn = true,
            createdAt = now,
            updatedAt = now
        )
        if (isGuestMode) {
            upsertLocalGuest(stream.id, guest)
        } else {
            val payload = hashMapOf<String, Any>(
                "streamId" to stream.id,
                "hostUid" to stream.hostUid,
                "userId" to uid,
                "displayName" to guest.displayName,
                "handle" to guest.handle,
                "status" to "REQUESTED",
                "role" to "GUEST",
                "isMuted" to false,
                "isCameraOn" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            guestsCol(stream.id).document(uid).set(payload).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "live_streams/${stream.id}/guests")
        Result.failure(e)
    }

    suspend fun inviteOrAddGuest(
        stream: LiveStream,
        targetUid: String,
        displayName: String,
        handle: String,
        addDirectly: Boolean
    ): Result<Unit> = try {
        val myUid = requireUid()
        require(stream.hostUid == myUid) { "Only the host can add people on LIVE." }
        require(targetUid.isNotBlank() && targetUid != myUid) { "Select another registered user." }
        val status = if (addDirectly) "APPROVED" else "INVITED"
        val role = if (addDirectly) "CO_HOST" else "GUEST"
        val now = System.currentTimeMillis()
        val guest = LiveGuest(
            streamId = stream.id,
            hostUid = myUid,
            userId = targetUid,
            displayName = displayName.ifBlank { "Member" }.take(60),
            handle = handle.ifBlank { "@member" }.take(40),
            status = status,
            role = role,
            isMuted = false,
            isCameraOn = true,
            createdAt = now,
            updatedAt = now
        )
        if (isGuestMode) {
            upsertLocalGuest(stream.id, guest)
        } else {
            val payload = hashMapOf<String, Any>(
                "streamId" to stream.id,
                "hostUid" to myUid,
                "userId" to targetUid,
                "displayName" to guest.displayName,
                "handle" to guest.handle,
                "status" to status,
                "role" to role,
                "isMuted" to false,
                "isCameraOn" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            guestsCol(stream.id).document(targetUid).set(payload).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "live_streams/${stream.id}/guests/$targetUid")
        Result.failure(e)
    }

    suspend fun respondToGuestRequest(
        streamId: String,
        guestUid: String,
        approve: Boolean
    ): Result<Unit> = try {
        requireUid()
        val nextStatus = if (approve) "APPROVED" else "DECLINED"
        if (isGuestMode) {
            val cur = guestRosterMap.value[streamId].orEmpty()
            val updated = if (approve) {
                cur.map { if (it.userId == guestUid) it.copy(status = "APPROVED", updatedAt = System.currentTimeMillis()) else it }
            } else {
                cur.filterNot { it.userId == guestUid }
            }
            guestRosterMap.value = guestRosterMap.value + (streamId to updated)
        } else {
            guestsCol(streamId).document(guestUid).update(
                mapOf(
                    "status" to nextStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "live_streams/$streamId/guests/$guestUid")
        Result.failure(e)
    }

    suspend fun respondToHostInvite(streamId: String, accept: Boolean): Result<Unit> = try {
        val uid = requireUid()
        val nextStatus = if (accept) "APPROVED" else "DECLINED"
        if (isGuestMode) {
            val cur = guestRosterMap.value[streamId].orEmpty()
            val updated = if (accept) {
                cur.map { if (it.userId == uid) it.copy(status = "APPROVED", updatedAt = System.currentTimeMillis()) else it }
            } else {
                cur.filterNot { it.userId == uid }
            }
            guestRosterMap.value = guestRosterMap.value + (streamId to updated)
        } else {
            guestsCol(streamId).document(uid).update(
                mapOf(
                    "status" to nextStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "live_streams/$streamId/guests/$userId")
        Result.failure(e)
    }

    suspend fun removeOrLeaveGuest(streamId: String, guestUid: String): Result<Unit> = try {
        requireUid()
        if (isGuestMode) {
            val cur = guestRosterMap.value[streamId].orEmpty().filterNot { it.userId == guestUid }
            guestRosterMap.value = guestRosterMap.value + (streamId to cur)
        } else {
            guestsCol(streamId).document(guestUid).delete().await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "live_streams/$streamId/guests/$guestUid")
        Result.failure(e)
    }

    suspend fun toggleGuestMedia(
        streamId: String,
        guestUid: String,
        isMuted: Boolean,
        isCameraOn: Boolean
    ): Result<Unit> = try {
        requireUid()
        if (isGuestMode) {
            val cur = guestRosterMap.value[streamId].orEmpty().map {
                if (it.userId == guestUid) it.copy(isMuted = isMuted, isCameraOn = isCameraOn, updatedAt = System.currentTimeMillis())
                else it
            }
            guestRosterMap.value = guestRosterMap.value + (streamId to cur)
        } else {
            guestsCol(streamId).document(guestUid).update(
                mapOf(
                    "isMuted" to isMuted,
                    "isCameraOn" to isCameraOn,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "live_streams/$streamId/guests/$guestUid")
        Result.failure(e)
    }

    // --- LIVE Mini-Shop Actions ---

    suspend fun addShopItem(
        stream: LiveStream,
        sellerName: String,
        title: String,
        description: String,
        category: String,
        emoji: String,
        accentHex: String = "#10B981",
        priceUsd: Double,
        stock: Int,
        pinImmediately: Boolean = true,
        context: Context? = null,
        mediaType: String = "EMOJI",
        imageUri: Uri? = null,
        videoUri: Uri? = null,
        videoUrl: String = ""
    ): Result<LiveShopItem> = try {
        val uid = requireUid()
        require(stream.hostUid == uid) { "Only the host can share images or videos on this LIVE." }
        val cleanTitle = title.trim().take(80)
        require(cleanTitle.isNotEmpty()) { "Enter a caption or title." }
        val cleanPrice = roundCents(priceUsd)
        require(cleanPrice in 0.01..50000.0) { "Enter a valid price between $0.01 and $50,000." }
        val cleanStock = stock.coerceIn(0, 9999)
        val normalizedType = when (mediaType.uppercase()) {
            "IMAGE" -> "IMAGE"
            "VIDEO" -> "VIDEO"
            else -> "EMOJI"
        }

        val resolvedBase64 = when {
            normalizedType == "IMAGE" && imageUri != null && context != null ->
                encodeCompressedShopImage(context, imageUri)
            normalizedType == "VIDEO" && videoUri != null && context != null ->
                extractVideoPosterBase64(context, videoUri)
            else -> ""
        }
        val resolvedUrl = when (normalizedType) {
            "VIDEO" -> videoUrl.trim().take(500).ifBlank { videoUri?.toString().orEmpty() }
            else -> ""
        }
        val finalMediaType = when {
            normalizedType == "IMAGE" && resolvedBase64.isNotBlank() -> "IMAGE"
            normalizedType == "VIDEO" && (resolvedBase64.isNotBlank() || resolvedUrl.isNotBlank()) -> "VIDEO"
            else -> "EMOJI"
        }

        val itemId = "item_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val now = System.currentTimeMillis()
        val item = LiveShopItem(
            id = itemId,
            streamId = stream.id,
            sellerUid = uid,
            sellerName = sellerName.ifBlank { "Host" }.take(60),
            title = cleanTitle,
            description = description.trim().take(240),
            category = category.trim().ifBlank { "Media" }.take(30),
            emoji = emoji.trim().ifBlank { "🛍️" }.take(8),
            accentHex = accentHex.ifBlank { "#10B981" },
            mediaType = finalMediaType,
            mediaDataBase64 = resolvedBase64,
            mediaUrl = resolvedUrl,
            priceUsd = cleanPrice,
            stock = cleanStock,
            soldCount = 0,
            isPinned = pinImmediately,
            createdAt = now,
            updatedAt = now
        )
        if (isGuestMode) {
            val existing = guestShopItemsMap.value[stream.id].orEmpty().map {
                if (pinImmediately) it.copy(isPinned = false) else it
            }
            guestShopItemsMap.value = guestShopItemsMap.value + (stream.id to (listOf(item) + existing))
        } else {
            val col = shopItemsCol(stream.id)
            val payload = hashMapOf<String, Any>(
                "streamId" to stream.id,
                "sellerUid" to uid,
                "sellerName" to item.sellerName,
                "title" to item.title,
                "description" to item.description,
                "category" to item.category,
                "emoji" to item.emoji,
                "accentHex" to item.accentHex,
                "mediaType" to item.mediaType,
                "mediaDataBase64" to item.mediaDataBase64,
                "mediaUrl" to item.mediaUrl,
                "priceUsd" to item.priceUsd,
                "stock" to item.stock,
                "soldCount" to 0,
                "isPinned" to pinImmediately,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (pinImmediately) {
                val pinnedDocs = col.whereEqualTo("isPinned", true).get().await()
                val batch = firestoreDb().batch()
                pinnedDocs.documents.forEach { d ->
                    batch.update(d.reference, mapOf("isPinned" to false, "updatedAt" to FieldValue.serverTimestamp()))
                }
                batch.set(col.document(itemId), payload)
                batch.commit().await()
            } else {
                col.document(itemId).set(payload).await()
            }
        }
        Result.success(item)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "live_streams/${stream.id}/shop_items")
        Result.failure(e)
    }

    suspend fun pinShopItem(streamId: String, itemId: String, pin: Boolean): Result<Unit> = try {
        requireUid()
        if (isGuestMode) {
            val updated = guestShopItemsMap.value[streamId].orEmpty().map {
                when {
                    it.id == itemId -> it.copy(isPinned = pin, updatedAt = System.currentTimeMillis())
                    pin -> it.copy(isPinned = false)
                    else -> it
                }
            }
            guestShopItemsMap.value = guestShopItemsMap.value + (streamId to updated)
        } else {
            val col = shopItemsCol(streamId)
            val batch = firestoreDb().batch()
            if (pin) {
                val snap = col.whereEqualTo("isPinned", true).get().await()
                snap.documents.forEach { d ->
                    if (d.id != itemId) {
                        batch.update(d.reference, mapOf("isPinned" to false, "updatedAt" to FieldValue.serverTimestamp()))
                    }
                }
            }
            batch.update(col.document(itemId), mapOf("isPinned" to pin, "updatedAt" to FieldValue.serverTimestamp()))
            batch.commit().await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "live_streams/$streamId/shop_items/$itemId")
        Result.failure(e)
    }

    suspend fun restockShopItem(streamId: String, itemId: String, newStock: Int): Result<Unit> = try {
        requireUid()
        val safeStock = newStock.coerceIn(0, 9999)
        if (isGuestMode) {
            val updated = guestShopItemsMap.value[streamId].orEmpty().map {
                if (it.id == itemId) it.copy(stock = safeStock, updatedAt = System.currentTimeMillis()) else it
            }
            guestShopItemsMap.value = guestShopItemsMap.value + (streamId to updated)
        } else {
            shopItemsCol(streamId).document(itemId).update(
                mapOf("stock" to safeStock, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "live_streams/$streamId/shop_items/$itemId")
        Result.failure(e)
    }

    suspend fun deleteShopItem(streamId: String, itemId: String): Result<Unit> = try {
        requireUid()
        if (isGuestMode) {
            val updated = guestShopItemsMap.value[streamId].orEmpty().filterNot { it.id == itemId }
            guestShopItemsMap.value = guestShopItemsMap.value + (streamId to updated)
        } else {
            shopItemsCol(streamId).document(itemId).delete().await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "live_streams/$streamId/shop_items/$itemId")
        Result.failure(e)
    }

    suspend fun purchaseShopItem(
        stream: LiveStream,
        item: LiveShopItem,
        quantity: Int,
        buyerName: String
    ): Result<LiveShopOrder> = try {
        val buyerUid = requireUid()
        val qty = quantity.coerceIn(1, 99)
        require(item.sellerUid != buyerUid) { "You are the seller of this item." }
        val orderId = "ord_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val now = System.currentTimeMillis()
        val total = roundCents(item.priceUsd * qty)

        if (isGuestMode) {
            val order = LiveShopOrder(
                id = orderId,
                streamId = stream.id,
                itemId = item.id,
                itemTitle = item.title,
                itemEmoji = item.emoji,
                itemMediaDataBase64 = item.mediaDataBase64,
                buyerUid = buyerUid,
                buyerName = buyerName.ifBlank { "Buyer" }.take(60),
                sellerUid = item.sellerUid,
                participantUids = listOf(buyerUid, item.sellerUid).distinct(),
                quantity = qty,
                unitPriceUsd = item.priceUsd,
                totalUsd = total,
                status = "PAID",
                createdAt = now
            )
            guestShopItemsMap.value = guestShopItemsMap.value + (
                stream.id to guestShopItemsMap.value[stream.id].orEmpty().map {
                    if (it.id == item.id) it.copy(
                        stock = (it.stock - qty).coerceAtLeast(0),
                        soldCount = it.soldCount + qty
                    ) else it
                }
            )
            guestShopOrdersMap.value = guestShopOrdersMap.value + (
                stream.id to (listOf(order) + guestShopOrdersMap.value[stream.id].orEmpty())
            )
            Result.success(order)
        } else {
            val itemRef = shopItemsCol(stream.id).document(item.id)
            val orderRef = shopOrdersCol(stream.id).document(orderId)
            val buyerWalletRef = walletAccountsCol().document(buyerUid)
            val sellerWalletRef = walletAccountsCol().document(item.sellerUid)
            val txRef = ledgerTxCol().document("tx_shop_${UUID.randomUUID().toString().replace("-", "").take(12)}")

            var createdOrder: LiveShopOrder? = null
            firestoreDb().runTransaction { tx ->
                val itemSnap = tx.get(itemRef)
                val buyerWalletSnap = tx.get(buyerWalletRef)
                val sellerWalletSnap = tx.get(sellerWalletRef)

                require(itemSnap.exists()) { "This item is no longer available." }
                val curStock = (itemSnap.get("stock") as? Number)?.toInt() ?: 0
                val curSold = (itemSnap.get("soldCount") as? Number)?.toInt() ?: 0
                val unitPrice = roundCents((itemSnap.get("priceUsd") as? Number)?.toDouble() ?: item.priceUsd)
                val serverTotal = roundCents(unitPrice * qty)
                require(curStock >= qty) { "Only $curStock left in stock." }

                require(buyerWalletSnap.exists()) { "Set up your VibeReel Wallet in Services before purchasing." }
                require(sellerWalletSnap.exists()) { "Seller's VibeReel Wallet isn't ready yet." }
                val frozen = buyerWalletSnap.getBoolean("cardFrozen") ?: false
                require(!frozen) { "Your wallet card is frozen. Unfreeze it to buy." }
                val buyerBal = (buyerWalletSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                val sellerBal = (sellerWalletSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                require(buyerBal >= serverTotal) {
                    "Insufficient balance ($${"%,.2f".format(buyerBal)} available, need $${"%,.2f".format(serverTotal)})."
                }

                val buyerAcct = buyerWalletSnap.getString("accountNumber").orEmpty().ifBlank { buyerUid.take(10) }
                val sellerAcct = sellerWalletSnap.getString("accountNumber").orEmpty().ifBlank { item.sellerUid.take(10) }
                val buyerDisplay = buyerName.ifBlank { buyerWalletSnap.getString("name").orEmpty().ifBlank { "Buyer" } }.take(60)
                val sellerDisplay = sellerWalletSnap.getString("name").orEmpty().ifBlank { item.sellerName }.take(60)
                val itemThumb = itemSnap.getString("mediaDataBase64").orEmpty()
                val participants = listOf(buyerUid, item.sellerUid).distinct()

                tx.update(
                    buyerWalletRef,
                    mapOf("balance" to roundCents(buyerBal - serverTotal), "updatedAt" to FieldValue.serverTimestamp())
                )
                tx.update(
                    sellerWalletRef,
                    mapOf("balance" to roundCents(sellerBal + serverTotal), "updatedAt" to FieldValue.serverTimestamp())
                )
                tx.update(
                    itemRef,
                    mapOf(
                        "stock" to (curStock - qty),
                        "soldCount" to (curSold + qty),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    txRef,
                    mapOf(
                        "fromAccountId" to buyerUid,
                        "toAccountId" to item.sellerUid,
                        "fromAccountNumber" to buyerAcct,
                        "toAccountNumber" to sellerAcct,
                        "fromName" to buyerDisplay,
                        "toName" to sellerDisplay,
                        "participantUids" to participants,
                        "title" to "LIVE Shop: ${qty}× ${item.title}".take(120),
                        "subtitle" to "LIVE room order • ${stream.hostName}".take(140),
                        "category" to TransactionCategory.TRANSFER.name,
                        "amount" to serverTotal,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    orderRef,
                    mapOf(
                        "streamId" to stream.id,
                        "itemId" to item.id,
                        "itemTitle" to item.title,
                        "itemEmoji" to item.emoji,
                        "itemMediaDataBase64" to itemThumb,
                        "buyerUid" to buyerUid,
                        "buyerName" to buyerDisplay,
                        "sellerUid" to item.sellerUid,
                        "participantUids" to participants,
                        "quantity" to qty,
                        "unitPriceUsd" to unitPrice,
                        "totalUsd" to serverTotal,
                        "status" to "PAID",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                createdOrder = LiveShopOrder(
                    id = orderId,
                    streamId = stream.id,
                    itemId = item.id,
                    itemTitle = item.title,
                    itemEmoji = item.emoji,
                    itemMediaDataBase64 = itemThumb,
                    buyerUid = buyerUid,
                    buyerName = buyerDisplay,
                    sellerUid = item.sellerUid,
                    participantUids = participants,
                    quantity = qty,
                    unitPriceUsd = unitPrice,
                    totalUsd = serverTotal,
                    status = "PAID",
                    createdAt = now
                )
            }.await()

            Result.success(requireNotNull(createdOrder))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "live_streams/${stream.id}/shop_items/${item.id}")
        Result.failure(e)
    }

    private fun upsertLocalGuest(streamId: String, guest: LiveGuest) {
        val current = guestRosterMap.value[streamId].orEmpty().filterNot { it.userId == guest.userId }
        guestRosterMap.value = guestRosterMap.value + (streamId to (current + guest))
    }

    private suspend fun encodeCompressedShopImage(context: Context, uri: Uri): String =
        withContext(Dispatchers.IO) {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("Could not read selected image")
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                ?: error("Unsupported image format")
            compressBitmapToBase64(decoded)
        }

    private suspend fun extractVideoPosterBase64(context: Context, uri: Uri): String =
        withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.frameAtTime
                if (frame != null) compressBitmapToBase64(frame) else ""
            } catch (_: Exception) {
                ""
            } finally {
                runCatching { retriever.release() }
            }
        }

    private fun compressBitmapToBase64(decoded: Bitmap): String {
        val maxSide = 720
        val ratio = minOf(1f, maxSide.toFloat() / maxOf(decoded.width, decoded.height).toFloat())
        val scaled = if (ratio < 1f) {
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * ratio).toInt().coerceAtLeast(1),
                (decoded.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else decoded

        var quality = 72
        var encoded: String
        do {
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            quality -= 12
        } while (encoded.length > 420_000 && quality >= 24)

        if (scaled !== decoded) scaled.recycle()
        decoded.recycle()
        return encoded
    }
}
