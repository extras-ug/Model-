package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.Reel
import com.example.data.model.ReelComment
import com.example.data.model.UserProfile

@Entity(tableName = "user_profiles")
data class UserProfileEntity(
    @PrimaryKey val userId: String,
    val handle: String,
    val displayName: String,
    val bio: String,
    val avatarUrl: String? = null,
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val totalLikesCount: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): UserProfile = UserProfile(
        id = userId,
        userId = userId,
        handle = handle,
        displayName = displayName,
        bio = bio,
        avatarUrl = avatarUrl,
        followersCount = followersCount,
        followingCount = followingCount,
        totalLikesCount = totalLikesCount,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}

@Entity(tableName = "reels")
data class ReelEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val creatorHandle: String,
    val creatorName: String,
    val creatorAvatarUrl: String? = null,
    val videoUrl: String,
    val caption: String,
    val soundTitle: String,
    val hashtagsSerialized: String,
    val accentColorHex: String,
    val visibility: String,
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val bookmarksCount: Long = 0L,
    val sharesCount: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): Reel = Reel(
        id = id,
        userId = userId,
        creatorHandle = creatorHandle,
        creatorName = creatorName,
        creatorAvatarUrl = creatorAvatarUrl,
        videoUrl = videoUrl,
        caption = caption,
        soundTitle = soundTitle,
        hashtags = hashtagsSerialized
            .split("|")
            .map { it.trim() }
            .filter { it.isNotEmpty() },
        accentColorHex = accentColorHex,
        visibility = visibility,
        likesCount = likesCount,
        commentsCount = commentsCount,
        bookmarksCount = bookmarksCount,
        sharesCount = sharesCount,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}

@Entity(tableName = "reel_comments")
data class ReelCommentEntity(
    @PrimaryKey val id: String,
    val reelId: String,
    val userId: String,
    val authorHandle: String,
    val authorAvatarUrl: String? = null,
    val reelVisibility: String = "public",
    val text: String,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): ReelComment = ReelComment(
        id = id,
        userId = userId,
        authorHandle = authorHandle,
        authorAvatarUrl = authorAvatarUrl,
        reelVisibility = reelVisibility,
        text = text,
        createdAt = createdAt
    )
}

@Entity(tableName = "liked_reels")
data class LikedReelEntity(
    @PrimaryKey val reelId: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "saved_reels")
data class SavedReelEntity(
    @PrimaryKey val reelId: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "following_creators")
data class FollowingCreatorEntity(
    @PrimaryKey val targetKey: String,
    val targetHandle: String,
    val createdAt: Long = System.currentTimeMillis()
)
