package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.example.R
import com.example.data.model.LiveAndStoriesCatalog
import com.example.data.model.LiveComment
import com.example.data.model.LiveGiftOption
import com.example.data.model.LiveStream
import com.example.data.model.StoryItem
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class LiveAndStoriesRepository(
    private val db: FirebaseFirestore?,
    private val userId: String,
    val isGuestMode: Boolean = false
) {
    constructor(context: Context, userId: String, isGuestMode: Boolean = false) : this(
        db = if (isGuestMode) null else FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id)),
        userId = userId,
        isGuestMode = isGuestMode
    )

    private val guestLiveStreams = MutableStateFlow<List<LiveStream>>(emptyList())
    private val guestLiveComments = MutableStateFlow<Map<String, List<LiveComment>>>(emptyMap())
    private val guestStories = MutableStateFlow<List<StoryItem>>(emptyList())

    private fun firestoreDb(): FirebaseFirestore =
        requireNotNull(db) { "Cloud Firestore requires signing in with Google." }

    private fun liveStreamsCol() = firestoreDb().collection("live_streams")
    private fun storiesCol() = firestoreDb().collection("stories")

    private fun requireUid(): String {
        val current = Firebase.auth.currentUser?.uid ?: userId
        require(current.isNotBlank()) { "User must be signed in." }
        return current
    }

    private fun DocumentSnapshot.millis(field: String): Long {
        val ts: Timestamp? = getTimestamp(field, ServerTimestampBehavior.ESTIMATE)
        if (ts != null) return ts.toDate().time
        return (get(field) as? Number)?.toLong() ?: System.currentTimeMillis()
    }

    private fun DocumentSnapshot.longVal(field: String, default: Long = 0L): Long =
        (get(field) as? Number)?.toLong() ?: default

    private fun DocumentSnapshot.intVal(field: String, default: Int = 0): Int =
        (get(field) as? Number)?.toInt() ?: default

    private fun toLiveStream(doc: DocumentSnapshot): LiveStream? {
        if (!doc.exists()) return null
        return LiveStream(
            id = doc.id,
            hostUid = doc.getString("hostUid").orEmpty(),
            hostName = doc.getString("hostName").orEmpty().ifBlank { "Creator" },
            hostHandle = doc.getString("hostHandle").orEmpty().ifBlank { "@creator" },
            title = doc.getString("title").orEmpty(),
            category = doc.getString("category").orEmpty().ifBlank { "Chatting" },
            status = doc.getString("status").orEmpty().ifBlank { "LIVE" },
            stageVideoUrl = doc.getString("stageVideoUrl").orEmpty(),
            accentColorHex = doc.getString("accentColorHex").orEmpty().ifBlank { "#FF2D55" },
            viewerCount = doc.longVal("viewerCount", 1L),
            likesCount = doc.longVal("likesCount", 0L),
            giftsCount = doc.longVal("giftsCount", 0L),
            isMuted = doc.getBoolean("isMuted") ?: false,
            isCameraOn = doc.getBoolean("isCameraOn") ?: true,
            createdAt = doc.millis("createdAt"),
            updatedAt = doc.millis("updatedAt"),
            endedAt = if (doc.contains("endedAt")) doc.millis("endedAt") else 0L
        )
    }

    private fun toLiveComment(doc: DocumentSnapshot): LiveComment? {
        if (!doc.exists()) return null
        return LiveComment(
            id = doc.id,
            streamId = doc.getString("streamId").orEmpty(),
            senderId = doc.getString("senderId").orEmpty(),
            senderName = doc.getString("senderName").orEmpty().ifBlank { "Viewer" },
            senderHandle = doc.getString("senderHandle").orEmpty(),
            text = doc.getString("text").orEmpty(),
            kind = doc.getString("kind").orEmpty().ifBlank { "COMMENT" },
            giftIcon = doc.getString("giftIcon").orEmpty(),
            giftCoins = doc.intVal("giftCoins", 0),
            createdAt = doc.millis("createdAt")
        )
    }

    private fun toStory(doc: DocumentSnapshot): StoryItem? {
        if (!doc.exists()) return null
        val viewers = (doc.get("viewerIds") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        val rawReactions = (doc.get("reactions") as? Map<*, *>) ?: emptyMap<Any, Any>()
        val reactions = rawReactions.entries.mapNotNull { (k, v) ->
            val key = k as? String ?: return@mapNotNull null
            val count = (v as? Number)?.toLong() ?: return@mapNotNull null
            key to count
        }.toMap()
        return StoryItem(
            id = doc.id,
            userId = doc.getString("userId").orEmpty(),
            authorName = doc.getString("authorName").orEmpty().ifBlank { "Creator" },
            authorHandle = doc.getString("authorHandle").orEmpty().ifBlank { "@creator" },
            mediaType = doc.getString("mediaType").orEmpty().ifBlank { "TEXT" },
            mediaDataBase64 = doc.getString("mediaDataBase64").orEmpty(),
            mediaUrl = doc.getString("mediaUrl").orEmpty(),
            caption = doc.getString("caption").orEmpty(),
            backgroundHex = doc.getString("backgroundHex").orEmpty().ifBlank { "#FF2D55" },
            backgroundEndHex = doc.getString("backgroundEndHex").orEmpty().ifBlank { "#8B5CF6" },
            privacy = doc.getString("privacy").orEmpty().ifBlank { "PUBLIC" },
            viewerIds = viewers,
            reactions = reactions,
            expiresAtMillis = doc.longVal("expiresAtMillis", 0L),
            createdAt = doc.millis("createdAt"),
            updatedAt = doc.millis("updatedAt")
        )
    }

    // --- Real-Time Observers ---

    fun observeActiveLiveStreams(): Flow<List<LiveStream>> {
        if (isGuestMode) {
            return guestLiveStreams.map { list -> list.filter { it.isLive }.sortedByDescending { it.createdAt } }
        }
        return liveStreamsCol()
            .whereEqualTo("status", "LIVE")
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull(::toLiveStream).sortedByDescending { it.createdAt }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error as? Exception ?: Exception(error), OperationType.LIST, "live_streams")
                emit(emptyList())
            }
    }

    fun observeLiveComments(streamId: String): Flow<List<LiveComment>> {
        if (isGuestMode) {
            return guestLiveComments.map { it[streamId].orEmpty().sortedBy { c -> c.createdAt } }
        }
        return liveStreamsCol()
            .document(streamId)
            .collection("comments")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .limitToLast(100)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull(::toLiveComment) }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error as? Exception ?: Exception(error), OperationType.LIST, "live_streams/$streamId/comments")
                emit(emptyList())
            }
    }

    fun observeStories(): Flow<List<StoryItem>> {
        if (isGuestMode) {
            return guestStories.map { list ->
                val now = System.currentTimeMillis()
                list.filter { !it.isExpired(now) }.sortedByDescending { it.createdAt }
            }
        }
        return storiesCol()
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(100)
            .snapshots()
            .map { snap ->
                val now = System.currentTimeMillis()
                snap.documents.mapNotNull(::toStory).filter { !it.isExpired(now) }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error as? Exception ?: Exception(error), OperationType.LIST, "stories")
                emit(emptyList())
            }
    }

    // --- Live Broadcast Actions ---

    suspend fun startLiveStream(
        title: String,
        category: String,
        hostName: String,
        hostHandle: String,
        accentColorHex: String = "#FF2D55",
        stageVideoUrl: String = ""
    ): Result<LiveStream> = try {
        val uid = requireUid()
        val cleanTitle = title.trim().ifBlank { "Live with $hostName" }.take(100)
        val cleanCategory = category.trim().ifBlank { "Chatting" }.take(30)
        val streamId = "live_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val now = System.currentTimeMillis()

        val stream = LiveStream(
            id = streamId,
            hostUid = uid,
            hostName = hostName.ifBlank { "Creator" },
            hostHandle = hostHandle.ifBlank { "@creator" },
            title = cleanTitle,
            category = cleanCategory,
            status = "LIVE",
            stageVideoUrl = stageVideoUrl.trim(),
            accentColorHex = accentColorHex.ifBlank { "#FF2D55" },
            viewerCount = 1L,
            likesCount = 0L,
            giftsCount = 0L,
            isMuted = false,
            isCameraOn = true,
            createdAt = now,
            updatedAt = now
        )

        if (isGuestMode) {
            guestLiveStreams.value = listOf(stream) + guestLiveStreams.value
            val joinMsg = LiveComment(
                id = "c_${UUID.randomUUID().toString().take(8)}",
                streamId = streamId,
                senderId = uid,
                senderName = stream.hostName,
                senderHandle = stream.hostHandle,
                text = "Started LIVE • $cleanCategory",
                kind = "SYSTEM",
                createdAt = now
            )
            guestLiveComments.value = guestLiveComments.value + (streamId to listOf(joinMsg))
            Result.success(stream)
        } else {
            val data = hashMapOf<String, Any>(
                "hostUid" to uid,
                "hostName" to stream.hostName,
                "hostHandle" to stream.hostHandle,
                "title" to stream.title,
                "category" to stream.category,
                "status" to "LIVE",
                "stageVideoUrl" to stream.stageVideoUrl,
                "accentColorHex" to stream.accentColorHex,
                "viewerCount" to 1,
                "likesCount" to 0,
                "giftsCount" to 0,
                "isMuted" to false,
                "isCameraOn" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            liveStreamsCol().document(streamId).set(data).await()
            postLiveComment(
                streamId = streamId,
                senderName = stream.hostName,
                senderHandle = stream.hostHandle,
                text = "Started LIVE • $cleanCategory",
                kind = "SYSTEM"
            )
            Result.success(stream)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "live_streams")
        Result.failure(e)
    }

    suspend fun endLiveStream(streamId: String): Result<Unit> = try {
        requireUid()
        if (isGuestMode) {
            guestLiveStreams.value = guestLiveStreams.value.map {
                if (it.id == streamId) it.copy(status = "ENDED", endedAt = System.currentTimeMillis()) else it
            }
            Result.success(Unit)
        } else {
            liveStreamsCol().document(streamId).update(
                mapOf(
                    "status" to "ENDED",
                    "endedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "live_streams/$streamId")
        Result.failure(e)
    }

    suspend fun updateLiveHostControls(
        streamId: String,
        isMuted: Boolean,
        isCameraOn: Boolean
    ): Result<Unit> = try {
        requireUid()
        if (isGuestMode) {
            guestLiveStreams.value = guestLiveStreams.value.map {
                if (it.id == streamId) it.copy(isMuted = isMuted, isCameraOn = isCameraOn) else it
            }
            Result.success(Unit)
        } else {
            liveStreamsCol().document(streamId).update(
                mapOf(
                    "isMuted" to isMuted,
                    "isCameraOn" to isCameraOn,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "live_streams/$streamId")
        Result.failure(e)
    }

    suspend fun adjustViewerCount(streamId: String, delta: Long): Result<Unit> = try {
        val uid = requireUid()
        if (isGuestMode) {
            guestLiveStreams.value = guestLiveStreams.value.map {
                if (it.id == streamId) it.copy(viewerCount = (it.viewerCount + delta).coerceAtLeast(1L)) else it
            }
            Result.success(Unit)
        } else {
            val step = delta.coerceIn(-1L, 1L)
            firestoreDb().runTransaction { tx ->
                val ref = liveStreamsCol().document(streamId)
                val snap = tx.get(ref)
                if (snap.exists() && snap.getString("hostUid") != uid) {
                    val cur = (snap.get("viewerCount") as? Number)?.toLong() ?: 1L
                    val next = (cur + step).coerceAtLeast(1L)
                    if (next != cur) {
                        tx.update(
                            ref,
                            mapOf(
                                "viewerCount" to next.toInt(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }.await()
            Result.success(Unit)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "live_streams/$streamId")
        Result.failure(e)
    }

    suspend fun sendLiveLikes(streamId: String, count: Int = 1): Result<Unit> = try {
        requireUid()
        val bounded = count.coerceIn(1, 25)
        if (isGuestMode) {
            guestLiveStreams.value = guestLiveStreams.value.map {
                if (it.id == streamId) it.copy(likesCount = it.likesCount + bounded) else it
            }
            Result.success(Unit)
        } else {
            liveStreamsCol().document(streamId).update(
                mapOf(
                    "likesCount" to FieldValue.increment(bounded.toLong()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "live_streams/$streamId")
        Result.failure(e)
    }

    suspend fun postLiveComment(
        streamId: String,
        senderName: String,
        senderHandle: String,
        text: String,
        kind: String = "COMMENT",
        giftIcon: String = "",
        giftCoins: Int = 0
    ): Result<Unit> = try {
        val uid = requireUid()
        val cleanText = text.trim().take(200)
        if (cleanText.isEmpty()) return Result.success(Unit)
        val safeKind = if (kind in setOf("COMMENT", "GIFT", "JOIN", "SYSTEM")) kind else "COMMENT"
        val commentId = "lc_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val now = System.currentTimeMillis()

        if (isGuestMode) {
            val comment = LiveComment(
                id = commentId,
                streamId = streamId,
                senderId = uid,
                senderName = senderName.ifBlank { "Viewer" },
                senderHandle = senderHandle,
                text = cleanText,
                kind = safeKind,
                giftIcon = giftIcon,
                giftCoins = giftCoins,
                createdAt = now
            )
            val existing = guestLiveComments.value[streamId].orEmpty()
            guestLiveComments.value = guestLiveComments.value + (streamId to (existing + comment))
            Result.success(Unit)
        } else {
            val payload = hashMapOf<String, Any>(
                "streamId" to streamId,
                "senderId" to uid,
                "senderName" to senderName.ifBlank { "Viewer" },
                "senderHandle" to senderHandle,
                "text" to cleanText,
                "kind" to safeKind,
                "giftIcon" to giftIcon,
                "giftCoins" to giftCoins,
                "createdAt" to FieldValue.serverTimestamp()
            )
            liveStreamsCol().document(streamId).collection("comments").document(commentId).set(payload).await()
            Result.success(Unit)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "live_streams/$streamId/comments")
        Result.failure(e)
    }

    suspend fun sendLiveGift(
        streamId: String,
        gift: LiveGiftOption,
        senderName: String,
        senderHandle: String
    ): Result<Unit> = try {
        requireUid()
        val boundedCoins = gift.coins.coerceIn(1, 100)
        if (isGuestMode) {
            guestLiveStreams.value = guestLiveStreams.value.map {
                if (it.id == streamId) it.copy(giftsCount = it.giftsCount + boundedCoins) else it
            }
        } else {
            liveStreamsCol().document(streamId).update(
                mapOf(
                    "giftsCount" to FieldValue.increment(boundedCoins.toLong()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        postLiveComment(
            streamId = streamId,
            senderName = senderName,
            senderHandle = senderHandle,
            text = "Sent ${gift.name} (${gift.coins} coins)",
            kind = "GIFT",
            giftIcon = gift.emoji,
            giftCoins = boundedCoins
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "live_streams/$streamId")
        Result.failure(e)
    }

    // --- 24-Hour Status & Stories ---

    suspend fun publishStory(
        context: Context,
        authorName: String,
        authorHandle: String,
        mediaType: String,
        caption: String,
        backgroundHex: String,
        backgroundEndHex: String,
        privacy: String = "PUBLIC",
        imageUri: Uri? = null,
        videoUrl: String = ""
    ): Result<StoryItem> = try {
        val uid = requireUid()
        val storyId = "st_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val now = System.currentTimeMillis()
        val expiresAt = now + LiveAndStoriesCatalog.STORY_TTL_MILLIS
        val cleanCaption = caption.trim().take(300)
        val cleanType = if (mediaType in setOf("TEXT", "IMAGE", "VIDEO")) mediaType else "TEXT"
        val cleanPrivacy = if (privacy in setOf("PUBLIC", "CONTACTS")) privacy else "PUBLIC"

        val base64Image = if (cleanType == "IMAGE" && imageUri != null) {
            encodeCompressedStoryImage(context, imageUri)
        } else {
            ""
        }

        val story = StoryItem(
            id = storyId,
            userId = uid,
            authorName = authorName.ifBlank { "Creator" },
            authorHandle = authorHandle.ifBlank { "@creator" },
            mediaType = cleanType,
            mediaDataBase64 = base64Image,
            mediaUrl = if (cleanType == "VIDEO") videoUrl.trim() else "",
            caption = cleanCaption,
            backgroundHex = backgroundHex.ifBlank { "#FF2D55" },
            backgroundEndHex = backgroundEndHex.ifBlank { "#8B5CF6" },
            privacy = cleanPrivacy,
            viewerIds = listOf(uid),
            reactions = emptyMap(),
            expiresAtMillis = expiresAt,
            createdAt = now,
            updatedAt = now
        )

        if (isGuestMode) {
            guestStories.value = listOf(story) + guestStories.value
            Result.success(story)
        } else {
            val payload = hashMapOf<String, Any>(
                "userId" to uid,
                "authorName" to story.authorName,
                "authorHandle" to story.authorHandle,
                "mediaType" to story.mediaType,
                "mediaDataBase64" to story.mediaDataBase64,
                "mediaUrl" to story.mediaUrl,
                "caption" to story.caption,
                "backgroundHex" to story.backgroundHex,
                "backgroundEndHex" to story.backgroundEndHex,
                "privacy" to story.privacy,
                "viewerIds" to listOf(uid),
                "reactions" to emptyMap<String, Int>(),
                "expiresAtMillis" to expiresAt,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            storiesCol().document(storyId).set(payload).await()
            Result.success(story)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "stories")
        Result.failure(e)
    }

    suspend fun markStoryViewed(storyId: String): Result<Unit> = try {
        val uid = requireUid()
        if (isGuestMode) {
            guestStories.value = guestStories.value.map { s ->
                if (s.id == storyId && !s.viewerIds.contains(uid)) {
                    s.copy(viewerIds = s.viewerIds + uid)
                } else s
            }
            Result.success(Unit)
        } else {
            storiesCol().document(storyId).update(
                mapOf(
                    "viewerIds" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "stories/$storyId")
        Result.failure(e)
    }

    suspend fun reactToStory(storyId: String, emoji: String): Result<Unit> = try {
        requireUid()
        val safeEmoji = emoji.trim().take(8)
        if (safeEmoji.isEmpty()) return Result.success(Unit)
        if (isGuestMode) {
            guestStories.value = guestStories.value.map { s ->
                if (s.id == storyId) {
                    val cur = s.reactions[safeEmoji] ?: 0L
                    s.copy(reactions = s.reactions + (safeEmoji to (cur + 1L)))
                } else s
            }
            Result.success(Unit)
        } else {
            firestoreDb().runTransaction { tx ->
                val ref = storiesCol().document(storyId)
                val snap = tx.get(ref)
                if (snap.exists()) {
                    val existing = (snap.get("reactions") as? Map<*, *>)
                        ?.entries
                        ?.mapNotNull { (k, v) ->
                            val key = k as? String ?: return@mapNotNull null
                            val value = (v as? Number)?.toLong() ?: return@mapNotNull null
                            key to value
                        }
                        ?.toMap()
                        ?.toMutableMap()
                        ?: mutableMapOf()
                    existing[safeEmoji] = (existing[safeEmoji] ?: 0L) + 1L
                    tx.update(
                        ref,
                        mapOf(
                            "reactions" to existing,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "stories/$storyId")
        Result.failure(e)
    }

    suspend fun deleteStory(storyId: String): Result<Unit> = try {
        requireUid()
        if (isGuestMode) {
            guestStories.value = guestStories.value.filterNot { it.id == storyId }
            Result.success(Unit)
        } else {
            storiesCol().document(storyId).delete().await()
            Result.success(Unit)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "stories/$storyId")
        Result.failure(e)
    }

    private suspend fun encodeCompressedStoryImage(context: Context, uri: Uri): String =
        withContext(Dispatchers.IO) {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("Could not read selected image")
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                ?: error("Unsupported image format")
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
            } while (encoded.length > 480_000 && quality >= 24)

            if (scaled !== decoded) scaled.recycle()
            decoded.recycle()
            encoded
        }
}
