package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface VibeReelDao {
    @Query("SELECT * FROM user_profiles WHERE userId = :userId LIMIT 1")
    fun observeUserProfile(userId: String): Flow<UserProfileEntity?>

    @Query("SELECT COUNT(*) FROM user_profiles WHERE userId = :userId")
    suspend fun countUserProfile(userId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserProfile(profile: UserProfileEntity)

    @Query("UPDATE user_profiles SET displayName = :displayName, handle = :handle, bio = :bio, updatedAt = :updatedAt WHERE userId = :userId")
    suspend fun updateUserProfile(
        userId: String,
        displayName: String,
        handle: String,
        bio: String,
        updatedAt: Long
    )

    @Query("SELECT * FROM reels WHERE visibility = 'public' ORDER BY createdAt DESC")
    fun observePublicReels(): Flow<List<ReelEntity>>

    @Query("SELECT * FROM reels WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeMyReels(userId: String): Flow<List<ReelEntity>>

    @Query("SELECT COUNT(*) FROM reels")
    suspend fun countReels(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReels(reels: List<ReelEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReel(reel: ReelEntity)

    @Query("DELETE FROM reels WHERE id = :reelId")
    suspend fun deleteReelById(reelId: String)

    @Query("DELETE FROM reel_comments WHERE reelId = :reelId")
    suspend fun deleteCommentsByReelId(reelId: String)

    @Query("DELETE FROM liked_reels WHERE reelId = :reelId")
    suspend fun deleteLikeByReelId(reelId: String)

    @Query("DELETE FROM saved_reels WHERE reelId = :reelId")
    suspend fun deleteSaveByReelId(reelId: String)

    @Transaction
    suspend fun deleteReelCascade(reelId: String) {
        deleteCommentsByReelId(reelId)
        deleteLikeByReelId(reelId)
        deleteSaveByReelId(reelId)
        deleteReelById(reelId)
    }

    @Query("SELECT reelId FROM liked_reels")
    fun observeLikedReelIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLike(like: LikedReelEntity)

    @Query("UPDATE reels SET likesCount = MAX(0, likesCount + :delta), updatedAt = :updatedAt WHERE id = :reelId")
    suspend fun adjustLikesCount(reelId: String, delta: Long, updatedAt: Long)

    @Transaction
    suspend fun toggleLike(reelId: String, currentlyLiked: Boolean, now: Long) {
        if (currentlyLiked) {
            deleteLikeByReelId(reelId)
            adjustLikesCount(reelId, -1L, now)
        } else {
            insertLike(LikedReelEntity(reelId = reelId, createdAt = now))
            adjustLikesCount(reelId, 1L, now)
        }
    }

    @Query("SELECT reelId FROM saved_reels")
    fun observeSavedReelIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSave(save: SavedReelEntity)

    @Query("UPDATE reels SET bookmarksCount = MAX(0, bookmarksCount + :delta), updatedAt = :updatedAt WHERE id = :reelId")
    suspend fun adjustBookmarksCount(reelId: String, delta: Long, updatedAt: Long)

    @Transaction
    suspend fun toggleBookmark(reelId: String, currentlySaved: Boolean, now: Long) {
        if (currentlySaved) {
            deleteSaveByReelId(reelId)
            adjustBookmarksCount(reelId, -1L, now)
        } else {
            insertSave(SavedReelEntity(reelId = reelId, createdAt = now))
            adjustBookmarksCount(reelId, 1L, now)
        }
    }

    @Query("SELECT targetKey FROM following_creators")
    fun observeFollowingIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFollowing(follow: FollowingCreatorEntity)

    @Query("DELETE FROM following_creators WHERE targetKey = :targetKey")
    suspend fun deleteFollowing(targetKey: String)

    @Query("SELECT * FROM reel_comments WHERE reelId = :reelId ORDER BY createdAt DESC")
    fun observeComments(reelId: String): Flow<List<ReelCommentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertComment(comment: ReelCommentEntity)

    @Query("DELETE FROM reel_comments WHERE id = :commentId")
    suspend fun deleteCommentById(commentId: String)

    @Query("UPDATE reels SET commentsCount = MAX(0, commentsCount + :delta), updatedAt = :updatedAt WHERE id = :reelId")
    suspend fun adjustCommentsCount(reelId: String, delta: Long, updatedAt: Long)

    @Transaction
    suspend fun addCommentAndIncrement(comment: ReelCommentEntity, now: Long) {
        insertComment(comment)
        adjustCommentsCount(comment.reelId, 1L, now)
    }

    @Transaction
    suspend fun deleteCommentAndDecrement(reelId: String, commentId: String, now: Long) {
        deleteCommentById(commentId)
        adjustCommentsCount(reelId, -1L, now)
    }

    @Query("UPDATE reels SET sharesCount = sharesCount + 1, updatedAt = :updatedAt WHERE id = :reelId")
    suspend fun incrementSharesCount(reelId: String, updatedAt: Long)
}
