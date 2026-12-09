package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.Reel
import com.example.data.model.ReelComment
import com.example.data.model.UserProfile
import com.example.data.model.VibeReelCatalog
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException

class VibeReelRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val docRef = db.collection("users").document(userId)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, docRef.path, uid)
                    throw error
                }
        )
    }

    suspend fun getCreatorProfile(userId: String): Result<UserProfile?> {
        val path = "users/$userId"
        return try {
            requireUserId()
            require(userId.isNotBlank()) { "Creator ID must not be blank" }
            val snapshot = db.collection("users").document(userId).get().await()
            val profile = snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        val path = "users/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "Signed-in user mismatch" }
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val rawName = user.displayName?.trim().takeUnless { it.isNullOrBlank() } ?: "Creator"
                val safeName = rawName.take(50)
                val baseHandle = rawName.lowercase()
                    .replace(Regex("[^a-z0-9_]"), "")
                    .ifBlank { "creator" }
                    .take(20)
                val handle = "@$baseHandle"
                val avatar = user.photoUrl?.toString()?.take(500)
                val payload = mapOf(
                    "userId" to uid,
                    "handle" to handle,
                    "displayName" to safeName,
                    "bio" to "Creating short loops on VibeReel",
                    "avatarUrl" to avatar,
                    "followersCount" to 0L,
                    "followingCount" to 0L,
                    "totalLikesCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        userId: String,
        displayName: String,
        handle: String,
        bio: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cannot edit another user's profile" }
            val cleanName = displayName.trim().take(50)
            require(cleanName.isNotEmpty()) { "Display name cannot be empty" }
            val formattedHandle = handle.trim().let {
                if (it.startsWith("@")) it else "@$it"
            }.take(32)
            require(formattedHandle.length >= 2) { "Handle must be at least 2 characters" }
            val cleanBio = bio.trim().take(160)

            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to cleanName,
                    "handle" to formattedHandle,
                    "bio" to cleanBio,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observePublicReels(): Flow<List<Reel>> = flow {
        val uid = requireUserId()
        val path = "reels"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Reel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeMyReels(userId: String): Flow<List<Reel>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User mismatch" }
        val path = "reels"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Reel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeLikedReelIds(userId: String): Flow<Set<String>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User mismatch" }
        val path = "users/$uid/liked_reels"
        emitAll(
            db.collection("users").document(uid).collection("liked_reels")
                .snapshots()
                .map { snapshot -> snapshot.documents.map { it.id }.toSet() }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeSavedReelIds(userId: String): Flow<Set<String>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User mismatch" }
        val path = "users/$uid/saved_reels"
        emitAll(
            db.collection("users").document(uid).collection("saved_reels")
                .snapshots()
                .map { snapshot -> snapshot.documents.map { it.id }.toSet() }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeFollowingIds(userId: String): Flow<Set<String>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User mismatch" }
        val path = "users/$uid/following"
        emitAll(
            db.collection("users").document(uid).collection("following")
                .snapshots()
                .map { snapshot -> snapshot.documents.map { it.id }.toSet() }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeComments(reelId: String): Flow<List<ReelComment>> = flow {
        val uid = requireUserId()
        require(reelId.isNotBlank()) { "Reel ID cannot be blank" }
        val path = "reels/$reelId/comments"
        emitAll(
            db.collection("reels").document(reelId).collection("comments")
                .whereEqualTo("reelVisibility", "public")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ReelComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun seedStarterReelsIfEmpty(user: FirebaseUser): Result<Unit> {
        val path = "reels"
        return try {
            val uid = requireUserId()
            val existing = db.collection("reels")
                .whereEqualTo("visibility", "public")
                .limit(1)
                .get()
                .await()
            if (!existing.isEmpty) {
                return Result.success(Unit)
            }

            val starterCreators = listOf(
                Triple("@kairo_lens", "Kairo V.", "#FF2D55"),
                Triple("@nova_moves", "Nova Chen", "#00F0FF"),
                Triple("@mira_audio", "Mira Studio", "#8B5CF6"),
                Triple("@zane_cuts", "Zane Ortiz", "#10B981"),
                Triple("@echo_frames", "Echo Motion", "#F59E0B"),
                Triple("@lumen_clips", "Lumen Visuals", "#FF2D55")
            )
            val starterVideos = listOf(
                Triple(
                    "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
                    "Chasing neon reflections after midnight. Shot handheld at 60fps #cinematography #vibe",
                    VibeReelCatalog.sounds[0].title
                ),
                Triple(
                    "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4",
                    "Packing light and catching the last train out of the city #travel #edit",
                    VibeReelCatalog.sounds[1].title
                ),
                Triple(
                    "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerFun.mp4",
                    "Timing every jump cut to the snare hit is pure therapy #music #vibe",
                    VibeReelCatalog.sounds[3].title
                ),
                Triple(
                    "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerJoy.mp4",
                    "Sunday studio ritual: warm light, lo-fi chords, zero rush #lifestyle #music",
                    VibeReelCatalog.sounds[2].title
                ),
                Triple(
                    "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerMeltdowns.mp4",
                    "Testing macro focus pulls on our portable rig #tech #cinematography",
                    VibeReelCatalog.sounds[0].title
                ),
                Triple(
                    "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/WeAreGoingOnBullrun.mp4",
                    "Coastline speed ramp from golden hour into twilight #travel #edit",
                    VibeReelCatalog.sounds[1].title
                )
            )

            val batch = db.batch()
            starterVideos.forEachIndexed { idx, videoTriple ->
                val creator = starterCreators[idx]
                val docRef = db.collection("reels").document("starter_reel_${idx + 1}")
                val tags = Regex("#[a-zA-Z0-9_]+")
                    .findAll(videoTriple.second)
                    .map { it.value.lowercase() }
                    .distinct()
                    .take(8)
                    .toList()
                val payload = mapOf(
                    "userId" to uid,
                    "creatorHandle" to creator.first,
                    "creatorName" to creator.second,
                    "videoUrl" to videoTriple.first,
                    "caption" to videoTriple.second,
                    "soundTitle" to videoTriple.third,
                    "hashtags" to tags,
                    "accentColorHex" to creator.third,
                    "visibility" to "public",
                    "likesCount" to 0L,
                    "commentsCount" to 0L,
                    "bookmarksCount" to 0L,
                    "sharesCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(docRef, payload)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun publishReel(
        videoUrl: String,
        caption: String,
        soundTitle: String,
        hashtags: List<String>,
        accentColorHex: String,
        visibility: String,
        profile: UserProfile?
    ): Result<String> {
        var path = "reels"
        return try {
            val uid = requireUserId()
            val cleanUrl = videoUrl.trim().take(1000)
            require(cleanUrl.isNotEmpty()) { "Please choose a video first." }
            val cleanCaption = caption.trim().take(300)
            val cleanSound = soundTitle.trim().ifBlank { "Original Sound" }.take(100)
            val cleanTags = hashtags
                .map { tag ->
                    val trimmed = tag.trim().lowercase()
                    if (trimmed.startsWith("#")) trimmed else "#$trimmed"
                }
                .filter { it.length > 1 }
                .distinct()
                .take(8)
            val safeVisibility = if (visibility == "private") "private" else "public"
            val handle = profile?.handle?.takeIf { it.length >= 2 } ?: "@creator"
            val name = profile?.displayName?.takeIf { it.isNotBlank() } ?: "Creator"

            val docRef = db.collection("reels").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "creatorHandle" to handle.take(32),
                "creatorName" to name.take(50),
                "creatorAvatarUrl" to profile?.avatarUrl?.take(500),
                "videoUrl" to cleanUrl,
                "caption" to cleanCaption,
                "soundTitle" to cleanSound,
                "hashtags" to cleanTags,
                "accentColorHex" to accentColorHex.take(16),
                "visibility" to safeVisibility,
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "bookmarksCount" to 0L,
                "sharesCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteReel(reelId: String): Result<Unit> {
        val path = "reels/$reelId"
        return try {
            requireUserId()
            require(reelId.isNotBlank()) { "Reel ID cannot be blank" }
            db.collection("reels").document(reelId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleLike(reel: Reel, currentlyLiked: Boolean): Result<Unit> {
        val path = "reels/${reel.id}"
        return try {
            val uid = requireUserId()
            require(reel.id.isNotBlank()) { "Reel ID cannot be blank" }
            val batch = db.batch()
            val likeRef = db.collection("users").document(uid)
                .collection("liked_reels").document(reel.id)
            val reelRef = db.collection("reels").document(reel.id)

            if (currentlyLiked) {
                batch.delete(likeRef)
                if (reel.likesCount > 0L) {
                    batch.update(
                        reelRef,
                        mapOf(
                            "likesCount" to FieldValue.increment(-1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "targetId" to reel.id,
                    "targetHandle" to reel.creatorHandle.take(32),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                batch.set(likeRef, payload)
                batch.update(
                    reelRef,
                    mapOf(
                        "likesCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleBookmark(reel: Reel, currentlySaved: Boolean): Result<Unit> {
        val path = "reels/${reel.id}"
        return try {
            val uid = requireUserId()
            require(reel.id.isNotBlank()) { "Reel ID cannot be blank" }
            val batch = db.batch()
            val saveRef = db.collection("users").document(uid)
                .collection("saved_reels").document(reel.id)
            val reelRef = db.collection("reels").document(reel.id)

            if (currentlySaved) {
                batch.delete(saveRef)
                if (reel.bookmarksCount > 0L) {
                    batch.update(
                        reelRef,
                        mapOf(
                            "bookmarksCount" to FieldValue.increment(-1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "targetId" to reel.id,
                    "targetHandle" to reel.creatorHandle.take(32),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                batch.set(saveRef, payload)
                batch.update(
                    reelRef,
                    mapOf(
                        "bookmarksCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleFollow(
        targetKey: String,
        creatorHandle: String,
        currentlyFollowing: Boolean
    ): Result<Unit> {
        val safeTargetKey = targetKey.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        val path = "users/${auth.currentUser?.uid ?: "unauth"}/following/$safeTargetKey"
        return try {
            val uid = requireUserId()
            require(safeTargetKey.isNotBlank()) { "Target creator key must not be blank" }
            val batch = db.batch()
            val followRef = db.collection("users").document(uid)
                .collection("following").document(safeTargetKey)

            if (currentlyFollowing) {
                batch.delete(followRef)
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "targetId" to safeTargetKey,
                    "targetHandle" to creatorHandle.take(32),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                batch.set(followRef, payload)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun addComment(
        reel: Reel,
        text: String,
        profile: UserProfile?
    ): Result<Unit> {
        val path = "reels/${reel.id}/comments"
        return try {
            val uid = requireUserId()
            require(reel.id.isNotBlank()) { "Reel ID cannot be blank" }
            val cleanText = text.trim().take(280)
            require(cleanText.isNotEmpty()) { "Comment cannot be empty" }
            val handle = profile?.handle?.takeIf { it.length >= 2 } ?: "@creator"

            val batch = db.batch()
            val commentRef = db.collection("reels").document(reel.id)
                .collection("comments").document()
            val reelRef = db.collection("reels").document(reel.id)

            val payload = mapOf(
                "userId" to uid,
                "authorHandle" to handle.take(32),
                "authorAvatarUrl" to profile?.avatarUrl?.take(500),
                "reelVisibility" to reel.visibility,
                "text" to cleanText,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            batch.set(commentRef, payload)
            batch.update(
                reelRef,
                mapOf(
                    "commentsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteComment(reel: Reel, commentId: String): Result<Unit> {
        val path = "reels/${reel.id}/comments/$commentId"
        return try {
            requireUserId()
            require(reel.id.isNotBlank() && commentId.isNotBlank()) { "IDs cannot be blank" }
            val batch = db.batch()
            val commentRef = db.collection("reels").document(reel.id)
                .collection("comments").document(commentId)
            val reelRef = db.collection("reels").document(reel.id)

            batch.delete(commentRef)
            if (reel.commentsCount > 0L) {
                batch.update(
                    reelRef,
                    mapOf(
                        "commentsCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun recordShare(reelId: String): Result<Unit> {
        val path = "reels/$reelId"
        return try {
            requireUserId()
            require(reelId.isNotBlank()) { "Reel ID cannot be blank" }
            db.collection("reels").document(reelId).update(
                mapOf(
                    "sharesCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun copyPickedVideoToInternalStorage(context: Context, sourceUri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val dir = File(context.filesDir, "reels")
                if (!dir.exists()) dir.mkdirs()
                val destFile = File(dir, "reel_${UUID.randomUUID()}.mp4")
                context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    destFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                } ?: return@withContext Result.failure(IllegalStateException("Unable to read selected video"))
                Result.success(Uri.fromFile(destFile).toString())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun handleFlowError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
