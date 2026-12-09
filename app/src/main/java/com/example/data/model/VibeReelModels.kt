package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val handle: String = "",
    val displayName: String = "",
    val bio: String = "",
    val avatarUrl: String? = null,
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val totalLikesCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Reel(
    @DocumentId val id: String = "",
    val userId: String = "",
    val creatorHandle: String = "",
    val creatorName: String = "",
    val creatorAvatarUrl: String? = null,
    val videoUrl: String = "",
    val caption: String = "",
    val soundTitle: String = "",
    val hashtags: List<String> = emptyList(),
    val accentColorHex: String = "#FF2D55",
    val visibility: String = "public",
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val bookmarksCount: Long = 0L,
    val sharesCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReelComment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorHandle: String = "",
    val authorAvatarUrl: String? = null,
    val reelVisibility: String = "public",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserEngagementRef(
    @DocumentId val id: String = "",
    val userId: String = "",
    val targetId: String = "",
    val targetHandle: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class MainTab {
    FEED,
    DISCOVER,
    INBOX,
    PROFILE
}

enum class FeedMode {
    FOLLOWING,
    FOR_YOU
}

data class SoundTrack(
    val title: String,
    val artist: String,
    val bpm: Int,
    val accentHex: String
)

data class StudioSampleClip(
    val id: String,
    val label: String,
    val videoUrl: String,
    val defaultSound: String,
    val defaultCaption: String,
    val defaultHashtags: List<String>,
    val accentHex: String
)

object VibeReelCatalog {
    val sounds = listOf(
        SoundTrack("Midnight Synthwave", "KAIRO • Original", 118, "#FF2D55"),
        SoundTrack("Neon Drift (Sped Up)", "NOVA • Studio", 132, "#00F0FF"),
        SoundTrack("Velvet Skyline Lo-Fi", "MIRA • Beats", 94, "#8B5CF6"),
        SoundTrack("Solar Flare Bass", "ZANE • Remix", 126, "#F59E0B"),
        SoundTrack("Original Sound", "Creator Audio", 110, "#10B981")
    )

    val studioSampleClips = listOf(
        StudioSampleClip(
            id = "clip_blaze",
            label = "Cinematic Firelight",
            videoUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
            defaultSound = "Midnight Synthwave",
            defaultCaption = "Chasing golden hour shadows on set tonight.",
            defaultHashtags = listOf("#cinematography", "#vibe", "#nightshift"),
            accentHex = "#FF2D55"
        ),
        StudioSampleClip(
            id = "clip_escape",
            label = "Urban Escape Cut",
            videoUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4",
            defaultSound = "Neon Drift (Sped Up)",
            defaultCaption = "Weekend getaway transition hit different.",
            defaultHashtags = listOf("#travel", "#transitions", "#weekend"),
            accentHex = "#00F0FF"
        ),
        StudioSampleClip(
            id = "clip_fun",
            label = "Studio Energy Loop",
            videoUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerFun.mp4",
            defaultSound = "Solar Flare Bass",
            defaultCaption = "When the beat drops right on the frame cut.",
            defaultHashtags = listOf("#music", "#edit", "#fyp"),
            accentHex = "#8B5CF6"
        ),
        StudioSampleClip(
            id = "clip_joy",
            label = "Bright Motion Reel",
            videoUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerJoy.mp4",
            defaultSound = "Velvet Skyline Lo-Fi",
            defaultCaption = "Slow mornings, fresh coffee, clean frames.",
            defaultHashtags = listOf("#lifestyle", "#lofi", "#aesthetic"),
            accentHex = "#10B981"
        )
    )

    val trendingHashtags = listOf(
        "All",
        "#vibe",
        "#cinematography",
        "#music",
        "#travel",
        "#tech",
        "#lifestyle",
        "#edit"
    )
}
