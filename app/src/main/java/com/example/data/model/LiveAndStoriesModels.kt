package com.example.data.model

data class LiveStream(
    val id: String = "",
    val hostUid: String = "",
    val hostName: String = "",
    val hostHandle: String = "",
    val title: String = "",
    val category: String = "Chatting",
    val status: String = "LIVE", // LIVE or ENDED
    val stageVideoUrl: String = "",
    val accentColorHex: String = "#FF2D55",
    val viewerCount: Long = 1L,
    val likesCount: Long = 0L,
    val giftsCount: Long = 0L,
    val isMuted: Boolean = false,
    val isCameraOn: Boolean = true,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val endedAt: Long = 0L
) {
    val isLive: Boolean
        get() = status == "LIVE"
}

data class LiveComment(
    val id: String = "",
    val streamId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderHandle: String = "",
    val text: String = "",
    val kind: String = "COMMENT", // COMMENT, GIFT, JOIN, SYSTEM
    val giftIcon: String = "",
    val giftCoins: Int = 0,
    val createdAt: Long = 0L
)

data class LiveGiftOption(
    val id: String,
    val name: String,
    val emoji: String,
    val coins: Int,
    val accentHex: String,
    val tier: String = "CLASSIC"
)

data class StoryItem(
    val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val authorHandle: String = "",
    val mediaType: String = "TEXT", // TEXT, IMAGE, VIDEO
    val mediaDataBase64: String = "",
    val mediaUrl: String = "",
    val caption: String = "",
    val backgroundHex: String = "#FF2D55",
    val backgroundEndHex: String = "#8B5CF6",
    val privacy: String = "PUBLIC", // PUBLIC or CONTACTS
    val viewerIds: List<String> = emptyList(),
    val reactions: Map<String, Long> = emptyMap(),
    val expiresAtMillis: Long = 0L,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean =
        expiresAtMillis > 0L && nowMs > expiresAtMillis

    fun isViewedBy(uid: String): Boolean =
        uid.isNotBlank() && viewerIds.contains(uid)

    val totalReactions: Long
        get() = reactions.values.sum()
}

data class StoryGroup(
    val userId: String,
    val authorName: String,
    val authorHandle: String,
    val stories: List<StoryItem>,
    val hasUnviewed: Boolean,
    val isMine: Boolean,
    val latestAt: Long
)

data class StoryGradientPreset(
    val id: String,
    val label: String,
    val startHex: String,
    val endHex: String
)

object LiveAndStoriesCatalog {
    const val STORY_TTL_MILLIS: Long = 24L * 60L * 60L * 1000L

    val liveCategories = listOf(
        "Chatting",
        "Music",
        "Gaming",
        "Tech",
        "Art",
        "Cooking",
        "Fitness",
        "Q&A"
    )

    val liveGifts: List<LiveGiftOption>
        get() = GiftCatalog.allGifts

    val storyReactions = listOf("❤️", "🔥", "😂", "😍", "👏")

    val storyGradients = listOf(
        StoryGradientPreset("coral_violet", "Neon Pulse", "#FF2D55", "#8B5CF6"),
        StoryGradientPreset("ocean_mint", "Cyber Mint", "#00B4D8", "#10B981"),
        StoryGradientPreset("sunset", "Solar Glow", "#F97316", "#EC4899"),
        StoryGradientPreset("midnight", "Obsidian", "#1E293B", "#0F172A"),
        StoryGradientPreset("emerald", "Forest", "#065F46", "#047857"),
        StoryGradientPreset("royal", "Electric", "#4F46E5", "#06B6D4")
    )

    val shopCategories = listOf(
        "Fashion",
        "Tech",
        "Beauty",
        "Art",
        "Digital",
        "Food",
        "Other"
    )

    val shopEmojiPresets = listOf("🛍️", "🧥", "👟", "🎧", "💄", "🎨", "📱", "⌚", "💎", "📦")
}

data class LiveGuest(
    val streamId: String = "",
    val hostUid: String = "",
    val userId: String = "",
    val displayName: String = "",
    val handle: String = "",
    val status: String = "REQUESTED", // REQUESTED, INVITED, APPROVED, DECLINED
    val role: String = "GUEST", // GUEST, CO_HOST
    val isMuted: Boolean = false,
    val isCameraOn: Boolean = true,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    val isOnStage: Boolean get() = status == "APPROVED"
    val isPendingRequest: Boolean get() = status == "REQUESTED"
    val isInvited: Boolean get() = status == "INVITED"
}

data class LiveShopItem(
    val id: String = "",
    val streamId: String = "",
    val sellerUid: String = "",
    val sellerName: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "Other",
    val emoji: String = "🛍️",
    val accentHex: String = "#10B981",
    val mediaType: String = "EMOJI", // EMOJI, IMAGE, VIDEO
    val mediaDataBase64: String = "",
    val mediaUrl: String = "",
    val priceUsd: Double = 0.0,
    val stock: Int = 0,
    val soldCount: Int = 0,
    val isPinned: Boolean = false,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    val inStock: Boolean get() = stock > 0
    val hasImage: Boolean get() = mediaType == "IMAGE" && (mediaDataBase64.isNotBlank() || mediaUrl.isNotBlank())
    val hasVideo: Boolean get() = mediaType == "VIDEO" && (mediaUrl.isNotBlank() || mediaDataBase64.isNotBlank())
    val hasVisualMedia: Boolean get() = hasImage || hasVideo
}

data class LiveShopOrder(
    val id: String = "",
    val streamId: String = "",
    val itemId: String = "",
    val itemTitle: String = "",
    val itemEmoji: String = "🛍️",
    val itemMediaDataBase64: String = "",
    val buyerUid: String = "",
    val buyerName: String = "",
    val sellerUid: String = "",
    val participantUids: List<String> = emptyList(),
    val quantity: Int = 1,
    val unitPriceUsd: Double = 0.0,
    val totalUsd: Double = 0.0,
    val status: String = "PAID",
    val createdAt: Long = 0L
)

