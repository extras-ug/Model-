package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.CoinTopUpPack
import com.example.data.model.GiftCatalog
import com.example.data.model.GiftTarget
import com.example.data.model.GiftTransaction
import com.example.data.model.GiftWallet
import com.example.data.model.LiveGiftOption
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import java.util.UUID
import kotlin.math.roundToLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class GiftRepository(
    private val db: FirebaseFirestore?,
    private val userId: String,
    val isGuestMode: Boolean = false
) {
    constructor(context: Context, userId: String, isGuestMode: Boolean = false) : this(
        db = if (isGuestMode) null else FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id)),
        userId = userId,
        isGuestMode = isGuestMode
    )

    private val guestWallet = MutableStateFlow(
        GiftWallet(
            userId = userId,
            coinBalance = GiftCatalog.WELCOME_COINS,
            diamondsEarned = 0L,
            updatedAt = System.currentTimeMillis()
        )
    )
    private val guestTransactions = MutableStateFlow<List<GiftTransaction>>(emptyList())

    private fun firestoreDb(): FirebaseFirestore =
        requireNotNull(db) { "Cloud Firestore requires signing in with Google." }

    private fun giftWalletsCol() = firestoreDb().collection("gift_wallets")
    private fun giftTxCol() = firestoreDb().collection("gift_transactions")
    private fun walletAccountsCol() = firestoreDb().collection("wallet_accounts")
    private fun ledgerCol() = firestoreDb().collection("ledger_transactions")
    private fun liveStreamsCol() = firestoreDb().collection("live_streams")
    private fun notificationsCol(uid: String) = firestoreDb().collection("users").document(uid).collection("notifications")

    private fun requireUid(): String {
        val current = Firebase.auth.currentUser?.uid ?: userId
        require(current.isNotBlank()) { "User must be signed in." }
        return current
    }

    private fun roundCents(value: Double): Double =
        (value * 100.0).roundToLong() / 100.0

    private fun DocumentSnapshot.millis(field: String): Long {
        val ts: Timestamp? = getTimestamp(field, ServerTimestampBehavior.ESTIMATE)
        if (ts != null) return ts.toDate().time
        return (get(field) as? Number)?.toLong() ?: System.currentTimeMillis()
    }

    private fun DocumentSnapshot.longVal(field: String, default: Long = 0L): Long =
        (get(field) as? Number)?.toLong() ?: default

    private fun DocumentSnapshot.intVal(field: String, default: Int = 0): Int =
        (get(field) as? Number)?.toInt() ?: default

    private fun toGiftWallet(doc: DocumentSnapshot): GiftWallet? {
        if (!doc.exists()) return null
        return GiftWallet(
            userId = doc.getString("userId").orEmpty().ifBlank { doc.id },
            coinBalance = doc.longVal("coinBalance", 0L),
            diamondsEarned = doc.longVal("diamondsEarned", 0L),
            totalGiftsSent = doc.longVal("totalGiftsSent", 0L),
            totalGiftsReceived = doc.longVal("totalGiftsReceived", 0L),
            totalCoinsSpent = doc.longVal("totalCoinsSpent", 0L),
            updatedAt = doc.millis("updatedAt")
        )
    }

    private fun toGiftTx(doc: DocumentSnapshot): GiftTransaction? {
        if (!doc.exists()) return null
        val participants = (doc.get("participantUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        return GiftTransaction(
            id = doc.id,
            senderUid = doc.getString("senderUid").orEmpty(),
            senderName = doc.getString("senderName").orEmpty().ifBlank { "Supporter" },
            senderHandle = doc.getString("senderHandle").orEmpty(),
            recipientUid = doc.getString("recipientUid").orEmpty(),
            recipientName = doc.getString("recipientName").orEmpty().ifBlank { "Creator" },
            recipientHandle = doc.getString("recipientHandle").orEmpty(),
            participantUids = participants,
            giftId = doc.getString("giftId").orEmpty(),
            giftName = doc.getString("giftName").orEmpty().ifBlank { "Gift" },
            giftEmoji = doc.getString("giftEmoji").orEmpty().ifBlank { "🎁" },
            giftTier = doc.getString("giftTier").orEmpty().ifBlank { "CLASSIC" },
            accentHex = doc.getString("accentHex").orEmpty().ifBlank { "#F59E0B" },
            quantity = doc.intVal("quantity", 1),
            unitCoins = doc.intVal("unitCoins", 1),
            totalCoins = doc.intVal("totalCoins", 1),
            sourceType = doc.getString("sourceType").orEmpty().ifBlank { "LIVE" },
            sourceId = doc.getString("sourceId").orEmpty(),
            note = doc.getString("note").orEmpty(),
            createdAt = doc.millis("createdAt")
        )
    }

    suspend fun ensureMyGiftWallet(): Result<Unit> = try {
        if (isGuestMode) {
            Result.success(Unit)
        } else {
            val uid = requireUid()
            val ref = giftWalletsCol().document(uid)
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "coinBalance" to GiftCatalog.WELCOME_COINS,
                        "diamondsEarned" to 0L,
                        "totalGiftsSent" to 0L,
                        "totalGiftsReceived" to 0L,
                        "totalCoinsSpent" to 0L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "gift_wallets/$userId")
        Result.failure(e)
    }

    fun observeMyGiftWallet(): Flow<GiftWallet> {
        if (isGuestMode) return guestWallet
        val uid = userId
        if (uid.isBlank()) return MutableStateFlow(GiftWallet())
        return giftWalletsCol()
            .document(uid)
            .snapshots()
            .map { snap -> toGiftWallet(snap) ?: GiftWallet(userId = uid, coinBalance = GiftCatalog.WELCOME_COINS) }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error as? Exception ?: Exception(error), OperationType.GET, "gift_wallets/$uid")
                emit(GiftWallet(userId = uid, coinBalance = GiftCatalog.WELCOME_COINS))
            }
    }

    fun observeMyGiftTransactions(): Flow<List<GiftTransaction>> {
        if (isGuestMode) {
            return guestTransactions.map { list -> list.sortedByDescending { it.createdAt } }
        }
        val uid = userId
        if (uid.isBlank()) return MutableStateFlow(emptyList())
        return giftTxCol()
            .whereArrayContains("participantUids", uid)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull(::toGiftTx).sortedByDescending { it.createdAt } }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error as? Exception ?: Exception(error), OperationType.LIST, "gift_transactions")
                emit(emptyList())
            }
    }

    fun observeLiveGiftTransactions(streamId: String): Flow<List<GiftTransaction>> {
        if (isGuestMode) {
            return guestTransactions.map { list ->
                list.filter { it.sourceType == "LIVE" && it.sourceId == streamId }.sortedByDescending { it.createdAt }
            }
        }
        if (streamId.isBlank()) return MutableStateFlow(emptyList())
        return giftTxCol()
            .whereEqualTo("sourceType", "LIVE")
            .whereEqualTo("sourceId", streamId)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull(::toGiftTx).sortedByDescending { it.createdAt } }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error as? Exception ?: Exception(error), OperationType.LIST, "gift_transactions")
                emit(emptyList())
            }
    }

    suspend fun sendGift(
        target: GiftTarget,
        gift: LiveGiftOption,
        quantity: Int,
        note: String,
        senderName: String,
        senderHandle: String
    ): Result<GiftTransaction> = try {
        val uid = requireUid()
        val safeQty = quantity.coerceIn(1, 99)
        val unitCoins = gift.coins.coerceIn(1, 1000)
        val totalCoins = safeQty * unitCoins
        val cleanNote = note.trim().take(140)
        val cleanRecipientUid = target.recipientUid.ifBlank { uid }
        val participants = listOf(uid, cleanRecipientUid).distinct()
        val txId = "gtx_${UUID.randomUUID().toString().replace("-", "").take(18)}"
        val now = System.currentTimeMillis()
        val cleanSourceType = if (target.sourceType in setOf("LIVE", "REEL", "STORY", "CHAT")) target.sourceType else "LIVE"

        val txRecord = GiftTransaction(
            id = txId,
            senderUid = uid,
            senderName = senderName.ifBlank { "Supporter" },
            senderHandle = senderHandle.ifBlank { "@supporter" },
            recipientUid = cleanRecipientUid,
            recipientName = target.recipientName.ifBlank { "Creator" },
            recipientHandle = target.recipientHandle.ifBlank { "@creator" },
            participantUids = participants,
            giftId = gift.id,
            giftName = gift.name,
            giftEmoji = gift.emoji,
            giftTier = gift.tier,
            accentHex = gift.accentHex,
            quantity = safeQty,
            unitCoins = unitCoins,
            totalCoins = totalCoins,
            sourceType = cleanSourceType,
            sourceId = target.sourceId,
            note = cleanNote,
            createdAt = now
        )

        if (isGuestMode) {
            val current = guestWallet.value
            require(current.coinBalance >= totalCoins) {
                "Not enough coins ($totalCoins needed, ${current.coinBalance} available). Top up coins to send."
            }
            val isSelf = cleanRecipientUid == uid
            guestWallet.value = current.copy(
                coinBalance = current.coinBalance - totalCoins,
                diamondsEarned = if (isSelf) current.diamondsEarned + totalCoins else current.diamondsEarned,
                totalGiftsSent = current.totalGiftsSent + safeQty,
                totalGiftsReceived = if (isSelf) current.totalGiftsReceived + safeQty else current.totalGiftsReceived,
                totalCoinsSpent = current.totalCoinsSpent + totalCoins,
                updatedAt = now
            )
            guestTransactions.value = listOf(txRecord) + guestTransactions.value
            Result.success(txRecord)
        } else {
            val dbInstance = firestoreDb()
            val senderWalletRef = giftWalletsCol().document(uid)
            val recipientWalletRef = giftWalletsCol().document(cleanRecipientUid)
            val txDocRef = giftTxCol().document(txId)
            val isSelf = cleanRecipientUid == uid

            dbInstance.runTransaction { tx ->
                val senderSnap = tx.get(senderWalletRef)
                val senderExists = senderSnap.exists()
                val currentCoins = if (senderExists) {
                    (senderSnap.get("coinBalance") as? Number)?.toLong() ?: 0L
                } else {
                    GiftCatalog.WELCOME_COINS
                }
                val currentSent = if (senderExists) {
                    (senderSnap.get("totalGiftsSent") as? Number)?.toLong() ?: 0L
                } else 0L
                val currentSpent = if (senderExists) {
                    (senderSnap.get("totalCoinsSpent") as? Number)?.toLong() ?: 0L
                } else 0L

                require(currentCoins >= totalCoins) {
                    "Not enough coins ($totalCoins needed, $currentCoins available). Top up coins first."
                }

                val recipientSnap = if (!isSelf) tx.get(recipientWalletRef) else null

                if (senderExists) {
                    tx.update(
                        senderWalletRef,
                        mapOf(
                            "coinBalance" to (currentCoins - totalCoins),
                            "totalGiftsSent" to (currentSent + safeQty),
                            "totalCoinsSpent" to (currentSpent + totalCoins),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    // Create cannot violate starter balance == 200 rule, so initialize outside or guard.
                    throw IllegalStateException("Please wait a moment while your gift wallet initializes.")
                }

                if (!isSelf && recipientSnap != null && recipientSnap.exists()) {
                    val recDiamonds = (recipientSnap.get("diamondsEarned") as? Number)?.toLong() ?: 0L
                    val recCount = (recipientSnap.get("totalGiftsReceived") as? Number)?.toLong() ?: 0L
                    tx.update(
                        recipientWalletRef,
                        mapOf(
                            "diamondsEarned" to (recDiamonds + totalCoins),
                            "totalGiftsReceived" to (recCount + safeQty),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                val txMap = mapOf(
                    "senderUid" to uid,
                    "senderName" to txRecord.senderName,
                    "senderHandle" to txRecord.senderHandle,
                    "recipientUid" to cleanRecipientUid,
                    "recipientName" to txRecord.recipientName,
                    "recipientHandle" to txRecord.recipientHandle,
                    "participantUids" to participants,
                    "giftId" to gift.id,
                    "giftName" to gift.name,
                    "giftEmoji" to gift.emoji,
                    "giftTier" to gift.tier,
                    "accentHex" to gift.accentHex,
                    "quantity" to safeQty,
                    "unitCoins" to unitCoins,
                    "totalCoins" to totalCoins,
                    "sourceType" to cleanSourceType,
                    "sourceId" to target.sourceId,
                    "note" to cleanNote,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                tx.set(txDocRef, txMap)
                null
            }.await()

            // Side-effect 1: LIVE room counter + glowing gift comment
            if (cleanSourceType == "LIVE" && target.sourceId.isNotBlank()) {
                runCatching {
                    liveStreamsCol().document(target.sourceId).update(
                        mapOf(
                            "giftsCount" to FieldValue.increment(totalCoins.toLong()),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    val qtyText = if (safeQty > 1) "${safeQty}× " else ""
                    val noteSuffix = if (cleanNote.isNotBlank()) " • \"$cleanNote\"" else ""
                    val commentId = "gc_${UUID.randomUUID().toString().replace("-", "").take(14)}"
                    liveStreamsCol().document(target.sourceId).collection("comments").document(commentId).set(
                        mapOf(
                            "streamId" to target.sourceId,
                            "senderId" to uid,
                            "senderName" to txRecord.senderName,
                            "senderHandle" to txRecord.senderHandle,
                            "text" to "Sent $qtyText${gift.name} ($totalCoins coins)$noteSuffix",
                            "kind" to "GIFT",
                            "giftIcon" to gift.emoji,
                            "giftCoins" to totalCoins,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            // Side-effect 2: Push real-time notification to recipient
            if (!isSelf && cleanRecipientUid.isNotBlank()) {
                runCatching {
                    val qtyText = if (safeQty > 1) "${safeQty}× " else ""
                    val notifId = "gn_${UUID.randomUUID().toString().replace("-", "").take(14)}"
                    notificationsCol(cleanRecipientUid).document(notifId).set(
                        mapOf(
                            "userId" to cleanRecipientUid,
                            "senderId" to uid,
                            "type" to "GIFT",
                            "title" to "${gift.emoji} New gift from ${txRecord.senderName}",
                            "body" to "Sent $qtyText${gift.name} ($totalCoins coins) on $cleanSourceType${if (cleanNote.isNotBlank()) ": $cleanNote" else ""}".take(240),
                            "targetId" to target.sourceId,
                            "isRead" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            Result.success(txRecord)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "gift_transactions")
        Result.failure(e)
    }

    suspend fun topUpCoinsFromWallet(pack: CoinTopUpPack): Result<Unit> = try {
        val uid = requireUid()
        if (isGuestMode) {
            val cur = guestWallet.value
            guestWallet.value = cur.copy(
                coinBalance = cur.coinBalance + pack.coins,
                updatedAt = System.currentTimeMillis()
            )
            Result.success(Unit)
        } else {
            ensureMyGiftWallet().getOrThrow()
            val dbInstance = firestoreDb()
            val walletRef = walletAccountsCol().document(uid)
            val giftWalletRef = giftWalletsCol().document(uid)
            val treasuryRef = walletAccountsCol().document("elijah_treasury")
            val ledgerRef = ledgerCol().document("ltx_coins_${UUID.randomUUID().toString().replace("-", "").take(14)}")

            dbInstance.runTransaction { tx ->
                val wSnap = tx.get(walletRef)
                val gSnap = tx.get(giftWalletRef)
                val tSnap = tx.get(treasuryRef)
                require(wSnap.exists()) { "Open the Wallet tab first to initialize your balance." }
                require(gSnap.exists()) { "Gift wallet is still initializing." }

                val wBal = (wSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                val acctNum = wSnap.getString("accountNumber").orEmpty()
                val name = wSnap.getString("name").orEmpty().ifBlank { "Member" }
                val gCoins = (gSnap.get("coinBalance") as? Number)?.toLong() ?: 0L

                require(wBal >= pack.priceUsd) {
                    "Insufficient wallet balance (needs $${"%.2f".format(pack.priceUsd)}, have $${"%.2f".format(wBal)})."
                }

                tx.update(
                    walletRef,
                    mapOf("balance" to roundCents(wBal - pack.priceUsd), "updatedAt" to FieldValue.serverTimestamp())
                )
                if (tSnap.exists()) {
                    val tBal = (tSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                    tx.update(
                        treasuryRef,
                        mapOf("balance" to roundCents(tBal + pack.priceUsd), "updatedAt" to FieldValue.serverTimestamp())
                    )
                }
                tx.update(
                    giftWalletRef,
                    mapOf("coinBalance" to (gCoins + pack.coins), "updatedAt" to FieldValue.serverTimestamp())
                )
                tx.set(
                    ledgerRef,
                    mapOf(
                        "fromAccountId" to uid,
                        "toAccountId" to "elijah_treasury",
                        "fromAccountNumber" to acctNum,
                        "toAccountNumber" to "0700000001",
                        "fromName" to name,
                        "toName" to "VibeReel Coin Store",
                        "participantUids" to listOf(uid),
                        "title" to "Bought ${pack.coins} Gift Coins",
                        "subtitle" to pack.bonusLabel.ifBlank { "In-app coin pack" },
                        "category" to "COINS",
                        "amount" to pack.priceUsd,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }.await()
            Result.success(Unit)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "gift_wallets/$userId")
        Result.failure(e)
    }

    suspend fun convertDiamondsToCoins(amount: Long): Result<Unit> = try {
        val uid = requireUid()
        require(amount in 1L..10000L) { "Enter between 1 and 10,000 diamonds to convert." }
        if (isGuestMode) {
            val cur = guestWallet.value
            require(cur.diamondsEarned >= amount) { "Not enough diamonds available." }
            guestWallet.value = cur.copy(
                diamondsEarned = cur.diamondsEarned - amount,
                coinBalance = cur.coinBalance + amount,
                updatedAt = System.currentTimeMillis()
            )
            Result.success(Unit)
        } else {
            val ref = giftWalletsCol().document(uid)
            firestoreDb().runTransaction { tx ->
                val snap = tx.get(ref)
                require(snap.exists()) { "Gift wallet not found." }
                val diamonds = (snap.get("diamondsEarned") as? Number)?.toLong() ?: 0L
                val coins = (snap.get("coinBalance") as? Number)?.toLong() ?: 0L
                require(diamonds >= amount) { "Not enough diamonds ($diamonds available)." }
                tx.update(
                    ref,
                    mapOf(
                        "diamondsEarned" to (diamonds - amount),
                        "coinBalance" to (coins + amount),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }.await()
            Result.success(Unit)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "gift_wallets/$userId")
        Result.failure(e)
    }

    suspend fun cashOutDiamondsToWallet(amount: Long): Result<Double> = try {
        val uid = requireUid()
        require(amount >= 10L) { "Minimum cash-out is 10 diamonds ($0.10)." }
        val usdValue = roundCents(amount * GiftCatalog.DIAMOND_TO_USD_RATE)
        if (isGuestMode) {
            val cur = guestWallet.value
            require(cur.diamondsEarned >= amount) { "Not enough diamonds available." }
            guestWallet.value = cur.copy(
                diamondsEarned = cur.diamondsEarned - amount,
                updatedAt = System.currentTimeMillis()
            )
            Result.success(usdValue)
        } else {
            val dbInstance = firestoreDb()
            val gRef = giftWalletsCol().document(uid)
            val wRef = walletAccountsCol().document(uid)
            val tRef = walletAccountsCol().document("elijah_treasury")
            val ledgerRef = ledgerCol().document("ltx_diam_${UUID.randomUUID().toString().replace("-", "").take(14)}")

            dbInstance.runTransaction { tx ->
                val gSnap = tx.get(gRef)
                val wSnap = tx.get(wRef)
                val tSnap = tx.get(tRef)
                require(gSnap.exists()) { "Gift wallet not found." }
                require(wSnap.exists()) { "Open the Wallet tab first to initialize your balance." }

                val diamonds = (gSnap.get("diamondsEarned") as? Number)?.toLong() ?: 0L
                val wBal = (wSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                val acctNum = wSnap.getString("accountNumber").orEmpty()
                val name = wSnap.getString("name").orEmpty().ifBlank { "Creator" }
                require(diamonds >= amount) { "Not enough diamonds ($diamonds available)." }

                tx.update(
                    gRef,
                    mapOf(
                        "diamondsEarned" to (diamonds - amount),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    wRef,
                    mapOf(
                        "balance" to roundCents(wBal + usdValue),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (tSnap.exists()) {
                    val tBal = (tSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                    if (tBal >= usdValue) {
                        tx.update(
                            tRef,
                            mapOf(
                                "balance" to roundCents(tBal - usdValue),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
                tx.set(
                    ledgerRef,
                    mapOf(
                        "fromAccountId" to "elijah_treasury",
                        "toAccountId" to uid,
                        "fromAccountNumber" to "0700000001",
                        "toAccountNumber" to acctNum,
                        "fromName" to "Creator Gift Payouts",
                        "toName" to name,
                        "participantUids" to listOf(uid),
                        "title" to "Diamond Cash-Out ($amount diamonds)",
                        "subtitle" to "Credited to VibeReel Wallet",
                        "category" to "GIFT_PAYOUT",
                        "amount" to usdValue,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }.await()
            Result.success(usdValue)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "gift_wallets/$userId")
        Result.failure(e)
    }
}
