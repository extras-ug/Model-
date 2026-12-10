package com.example.data.model

data class UserProfile(
    val id: String = "",
    val userId: String = "",
    val handle: String = "",
    val displayName: String = "",
    val bio: String = "",
    val avatarUrl: String? = null,
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val totalLikesCount: Long = 0L,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)

data class Reel(
    val id: String = "",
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
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)

data class ReelComment(
    val id: String = "",
    val userId: String = "",
    val authorHandle: String = "",
    val authorAvatarUrl: String? = null,
    val reelVisibility: String = "public",
    val text: String = "",
    val createdAt: Long = 0L
)

data class BankAccount(
    val accountId: String = "primary_wallet",
    val accountNumber: String = "EL-4820-9914",
    val accountHolder: String = "Elijah Creator",
    val tierLabel: String = "Elijah Checking • Zero Fee",
    val balance: Double = 2450.0,
    val currency: String = "USD",
    val cardFrozen: Boolean = false,
    val virtualCardLast4: String = "8419",
    val monthlySpendLimit: Double = 5000.0,
    val updatedAt: Long = 0L
)

data class PersonAccount(
    val id: String = "",
    val name: String = "",
    val handle: String = "",
    val accountNumber: String = "",
    val balance: Double = 0.0,
    val accentColorHex: String = "#00F0FF",
    val isOwner: Boolean = false,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)

enum class TransactionCategory {
    DEPOSIT,
    TRANSFER,
    SAVINGS,
    LOAN,
    AD_SPEND,
    UTILITY,
    REWARD
}

data class BankTransaction(
    val id: String = "",
    val personId: String = "person_owner",
    val counterpartyId: String = "",
    val counterpartyName: String = "",
    val title: String = "",
    val subtitle: String = "",
    val category: TransactionCategory = TransactionCategory.TRANSFER,
    val amount: Double = 0.0,
    val isCredit: Boolean = false,
    val createdAt: Long = 0L
)

data class SavingsVault(
    val id: String = "",
    val name: String = "",
    val targetAmount: Double = 0.0,
    val savedAmount: Double = 0.0,
    val apyPercent: Double = 6.5,
    val accentColorHex: String = "#00F0FF",
    val updatedAt: Long = 0L
)

data class LoanRecord(
    val id: String = "",
    val purpose: String = "",
    val principalAmount: Double = 0.0,
    val remainingAmount: Double = 0.0,
    val aprPercent: Double = 8.9,
    val termMonths: Int = 6,
    val monthlyPayment: Double = 0.0,
    val status: String = "ACTIVE",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)

data class AdCampaign(
    val id: String = "",
    val reelId: String = "",
    val campaignTitle: String = "",
    val goal: String = "Views",
    val targetAudience: String = "#elijah",
    val dailyBudget: Double = 25.0,
    val totalBudget: Double = 100.0,
    val impressions: Long = 0L,
    val clicks: Long = 0L,
    val status: String = "ACTIVE",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class MainTab {
    FEED,
    DISCOVER,
    SERVICES,
    PROFILE
}

enum class ServiceSection {
    BANKING,
    SAVINGS,
    LOANS,
    ADS,
    MORE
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

data class LibraryVideoClip(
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

    val libraryVideoClips = listOf(
        LibraryVideoClip(
            id = "clip_blaze",
            label = "Cinematic Firelight",
            videoUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
            defaultSound = "Midnight Synthwave",
            defaultCaption = "Chasing golden hour shadows on set tonight.",
            defaultHashtags = listOf("#cinematography", "#elijah", "#nightshift"),
            accentHex = "#FF2D55"
        ),
        LibraryVideoClip(
            id = "clip_escape",
            label = "Urban Escape Cut",
            videoUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4",
            defaultSound = "Neon Drift (Sped Up)",
            defaultCaption = "Weekend getaway transition hit different.",
            defaultHashtags = listOf("#travel", "#transitions", "#weekend"),
            accentHex = "#00F0FF"
        ),
        LibraryVideoClip(
            id = "clip_fun",
            label = "Studio Energy Loop",
            videoUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerFun.mp4",
            defaultSound = "Solar Flare Bass",
            defaultCaption = "When the beat drops right on the frame cut.",
            defaultHashtags = listOf("#music", "#edit", "#fyp"),
            accentHex = "#8B5CF6"
        ),
        LibraryVideoClip(
            id = "clip_joy",
            label = "Bright Motion Reel",
            videoUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerJoy.mp4",
            defaultSound = "Velvet Skyline Lo-Fi",
            defaultCaption = "Slow mornings, fresh coffee, clean frames.",
            defaultHashtags = listOf("#lifestyle", "#lofi", "#aesthetic"),
            accentHex = "#10B981"
        ),
        LibraryVideoClip(
            id = "clip_bunny",
            label = "3D Animation Reel",
            videoUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4",
            defaultSound = "Original Sound",
            defaultCaption = "Blender open-cinema keyframes and vibrant grading.",
            defaultHashtags = listOf("#animation", "#studio", "#edit"),
            accentHex = "#F59E0B"
        )
    )

    val trendingHashtags = listOf(
        "All",
        "#elijah",
        "#cinematography",
        "#music",
        "#travel",
        "#tech",
        "#lifestyle",
        "#edit",
        "#architecture"
    )
}
