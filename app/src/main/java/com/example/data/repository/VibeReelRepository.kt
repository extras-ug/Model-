package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.AppDatabase
import com.example.data.local.FollowingCreatorEntity
import com.example.data.local.ReelCommentEntity
import com.example.data.local.ReelEntity
import com.example.data.local.UserProfileEntity
import com.example.data.local.VibeReelDao
import com.example.data.model.Reel
import com.example.data.model.ReelComment
import com.example.data.model.UserProfile
import com.example.data.model.VibeReelCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException

class VibeReelRepository(
    private val dao: VibeReelDao
) {
    constructor(context: Context) : this(
        AppDatabase.getInstance(context).vibeReelDao()
    )

    fun observeUserProfile(userId: String = LOCAL_USER_ID): Flow<UserProfile?> =
        dao.observeUserProfile(userId).map { it?.toDomain() }

    fun observePublicReels(): Flow<List<Reel>> =
        dao.observePublicReels().map { entities -> entities.map { it.toDomain() } }

    fun observeMyReels(userId: String = LOCAL_USER_ID): Flow<List<Reel>> =
        dao.observeMyReels(userId).map { entities -> entities.map { it.toDomain() } }

    fun observeLikedReelIds(): Flow<Set<String>> =
        dao.observeLikedReelIds().map { it.toSet() }

    fun observeSavedReelIds(): Flow<Set<String>> =
        dao.observeSavedReelIds().map { it.toSet() }

    fun observeFollowingIds(): Flow<Set<String>> =
        dao.observeFollowingIds().map { it.toSet() }

    fun observeComments(reelId: String): Flow<List<ReelComment>> =
        dao.observeComments(reelId).map { entities -> entities.map { it.toDomain() } }

    suspend fun ensureInitialData(): Result<Unit> {
        return try {
            val now = System.currentTimeMillis()
            if (dao.countUserProfile(LOCAL_USER_ID) == 0) {
                dao.upsertUserProfile(
                    UserProfileEntity(
                        userId = LOCAL_USER_ID,
                        handle = "@vibe_creator",
                        displayName = "Vibe Creator",
                        bio = "Creating short loops on VibeReel",
                        avatarUrl = null,
                        followersCount = 0L,
                        followingCount = 0L,
                        totalLikesCount = 0L,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }

            if (dao.countReels() == 0) {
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

                val starterEntities = starterVideos.mapIndexed { idx, videoTriple ->
                    val creator = starterCreators[idx]
                    val tags = Regex("#[a-zA-Z0-9_]+")
                        .findAll(videoTriple.second)
                        .map { it.value.lowercase() }
                        .distinct()
                        .take(8)
                        .toList()
                    val timestamp = now - (idx * 60_000L)
                    ReelEntity(
                        id = "starter_reel_${idx + 1}",
                        userId = "starter_creator_${idx + 1}",
                        creatorHandle = creator.first,
                        creatorName = creator.second,
                        creatorAvatarUrl = null,
                        videoUrl = videoTriple.first,
                        caption = videoTriple.second,
                        soundTitle = videoTriple.third,
                        hashtagsSerialized = tags.joinToString("|"),
                        accentColorHex = creator.third,
                        visibility = "public",
                        likesCount = (120L - idx * 14L).coerceAtLeast(12L),
                        commentsCount = 0L,
                        bookmarksCount = (24L - idx * 3L).coerceAtLeast(3L),
                        sharesCount = (8L - idx).coerceAtLeast(1L),
                        createdAt = timestamp,
                        updatedAt = timestamp
                    )
                }
                dao.insertReels(starterEntities)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        userId: String,
        displayName: String,
        handle: String,
        bio: String
    ): Result<Unit> {
        return try {
            val cleanName = displayName.trim().take(50)
            require(cleanName.isNotEmpty()) { "Display name cannot be empty" }
            val formattedHandle = handle.trim().let {
                if (it.startsWith("@")) it else "@$it"
            }.take(32)
            require(formattedHandle.length >= 2) { "Handle must be at least 2 characters" }
            val cleanBio = bio.trim().take(160)

            dao.updateUserProfile(
                userId = userId,
                displayName = cleanName,
                handle = formattedHandle,
                bio = cleanBio,
                updatedAt = System.currentTimeMillis()
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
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
        return try {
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
            val handle = profile?.handle?.takeIf { it.length >= 2 } ?: "@vibe_creator"
            val name = profile?.displayName?.takeIf { it.isNotBlank() } ?: "Vibe Creator"
            val reelId = "reel_${UUID.randomUUID()}"
            val now = System.currentTimeMillis()

            dao.insertReel(
                ReelEntity(
                    id = reelId,
                    userId = LOCAL_USER_ID,
                    creatorHandle = handle.take(32),
                    creatorName = name.take(50),
                    creatorAvatarUrl = profile?.avatarUrl?.take(500),
                    videoUrl = cleanUrl,
                    caption = cleanCaption,
                    soundTitle = cleanSound,
                    hashtagsSerialized = cleanTags.joinToString("|"),
                    accentColorHex = accentColorHex.take(16),
                    visibility = safeVisibility,
                    likesCount = 0L,
                    commentsCount = 0L,
                    bookmarksCount = 0L,
                    sharesCount = 0L,
                    createdAt = now,
                    updatedAt = now
                )
            )
            Result.success(reelId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteReel(reelId: String): Result<Unit> {
        return try {
            require(reelId.isNotBlank()) { "Reel ID cannot be blank" }
            dao.deleteReelCascade(reelId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleLike(reel: Reel, currentlyLiked: Boolean): Result<Unit> {
        return try {
            require(reel.id.isNotBlank()) { "Reel ID cannot be blank" }
            dao.toggleLike(reel.id, currentlyLiked, System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleBookmark(reel: Reel, currentlySaved: Boolean): Result<Unit> {
        return try {
            require(reel.id.isNotBlank()) { "Reel ID cannot be blank" }
            dao.toggleBookmark(reel.id, currentlySaved, System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleFollow(
        targetKey: String,
        creatorHandle: String,
        currentlyFollowing: Boolean
    ): Result<Unit> {
        return try {
            val safeTargetKey = targetKey.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
            require(safeTargetKey.isNotBlank()) { "Target creator key must not be blank" }
            if (currentlyFollowing) {
                dao.deleteFollowing(safeTargetKey)
            } else {
                dao.insertFollowing(
                    FollowingCreatorEntity(
                        targetKey = safeTargetKey,
                        targetHandle = creatorHandle.take(32),
                        createdAt = System.currentTimeMillis()
                    )
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addComment(
        reel: Reel,
        text: String,
        profile: UserProfile?
    ): Result<Unit> {
        return try {
            require(reel.id.isNotBlank()) { "Reel ID cannot be blank" }
            val cleanText = text.trim().take(280)
            require(cleanText.isNotEmpty()) { "Comment cannot be empty" }
            val handle = profile?.handle?.takeIf { it.length >= 2 } ?: "@vibe_creator"
            val now = System.currentTimeMillis()

            dao.addCommentAndIncrement(
                comment = ReelCommentEntity(
                    id = "comment_${UUID.randomUUID()}",
                    reelId = reel.id,
                    userId = LOCAL_USER_ID,
                    authorHandle = handle.take(32),
                    authorAvatarUrl = profile?.avatarUrl?.take(500),
                    reelVisibility = reel.visibility,
                    text = cleanText,
                    createdAt = now
                ),
                now = now
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteComment(reel: Reel, commentId: String): Result<Unit> {
        return try {
            require(reel.id.isNotBlank() && commentId.isNotBlank()) { "IDs cannot be blank" }
            dao.deleteCommentAndDecrement(reel.id, commentId, System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordShare(reelId: String): Result<Unit> {
        return try {
            require(reelId.isNotBlank()) { "Reel ID cannot be blank" }
            dao.incrementSharesCount(reelId, System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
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

    companion object {
        const val LOCAL_USER_ID = "local_user"
    }
}
