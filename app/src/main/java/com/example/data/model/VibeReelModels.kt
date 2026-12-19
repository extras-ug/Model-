package com.example.data.model

enum class LabServiceTier(
    val label: String,
    val priceUgx: Double,
    val durationLabel: String,
    val durationMillis: Long,
    val summary: String
) {
    DAY_PASS(
        label = "Day Pass",
        priceUgx = 5_000.0,
        durationLabel = "24 Hours",
        durationMillis = 24L * 60L * 60L * 1000L,
        summary = "Full 24h access to Molecule Studio, Biotech, Tech Lab & AI Solver"
    ),
    MONTHLY_PRO(
        label = "Monthly Pro",
        priceUgx = 25_000.0,
        durationLabel = "30 Days",
        durationMillis = 30L * 24L * 60L * 60L * 1000L,
        summary = "30 days of unlimited Lab builds, .MOL exports & Cloud Saves"
    ),
    UNLIMITED(
        label = "Lifetime Lab",
        priceUgx = 100_000.0,
        durationLabel = "Lifetime",
        durationMillis = Long.MAX_VALUE / 4L,
        summary = "Permanent access to every Chemistry, Tech & AI Lab suite"
    );

    companion object {
        fun fromNameOrAmount(name: String, amountUgx: Double = 0.0): LabServiceTier {
            entries.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }?.let { return it }
            return when {
                amountUgx >= UNLIMITED.priceUgx -> UNLIMITED
                amountUgx >= MONTHLY_PRO.priceUgx -> MONTHLY_PRO
                else -> DAY_PASS
            }
        }
    }
}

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
    val labAccessTier: String = "NONE",
    val labAccessExpiresAt: Long = 0L,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    fun hasActiveLabAccess(nowMs: Long = System.currentTimeMillis()): Boolean {
        val tier = labAccessTier.trim().uppercase()
        if (tier == LabServiceTier.UNLIMITED.name) return true
        if (tier == LabServiceTier.DAY_PASS.name || tier == LabServiceTier.MONTHLY_PRO.name) {
            return labAccessExpiresAt == 0L || labAccessExpiresAt > nowMs
        }
        return false
    }

    fun activeLabTierLabel(): String = when (labAccessTier.trim().uppercase()) {
        LabServiceTier.UNLIMITED.name -> LabServiceTier.UNLIMITED.label
        LabServiceTier.MONTHLY_PRO.name -> LabServiceTier.MONTHLY_PRO.label
        LabServiceTier.DAY_PASS.name -> LabServiceTier.DAY_PASS.label
        else -> "Free Preview"
    }
}

data class Reel(
    val id: String = "",
    val userId: String = "",
    val creatorHandle: String = "",
    val creatorName: String = "",
    val creatorAvatarUrl: String? = null,
    val videoUrl: String = "",
    val mediaType: String = "VIDEO",
    val imageDataBase64: String = "",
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
) {
    val isImagePost: Boolean
        get() = mediaType.equals("IMAGE", ignoreCase = true) ||
            imageDataBase64.isNotBlank() ||
            videoUrl.startsWith("data:image/", ignoreCase = true)

    val resolvedImageSource: String
        get() = when {
            imageDataBase64.isNotBlank() -> imageDataBase64
            videoUrl.startsWith("data:image/", ignoreCase = true) -> videoUrl
            else -> ""
        }
}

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
    val accountId: String = "",
    val accountNumber: String = "",
    val accountHolder: String = "Creator",
    val tierLabel: String = "Checking • Zero Fee",
    val balance: Double = 0.0,
    val currency: String = "USD",
    val isTreasury: Boolean = false,
    val cardFrozen: Boolean = false,
    val virtualCardLast4: String = "8419",
    val monthlySpendLimit: Double = 5000.0,
    val updatedAt: Long = 0L
)

data class PersonAccount(
    val id: String = "",
    val ownerUid: String = "",
    val name: String = "",
    val handle: String = "",
    val accountNumber: String = "",
    val balance: Double = 0.0,
    val currency: String = "USD",
    val accentColorHex: String = "#00F0FF",
    val isOwner: Boolean = false,
    val isTreasury: Boolean = false,
    val cardFrozen: Boolean = false,
    val virtualCardLast4: String = "8419",
    val monthlySpendLimit: Double = 5000.0,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)

enum class TransactionCategory {
    DISBURSEMENT,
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
    val personId: String = "",
    val counterpartyId: String = "",
    val counterpartyName: String = "",
    val fromAccountId: String = "",
    val toAccountId: String = "",
    val fromAccountNumber: String = "",
    val toAccountNumber: String = "",
    val fromName: String = "",
    val toName: String = "",
    val participantUids: List<String> = emptyList(),
    val title: String = "",
    val subtitle: String = "",
    val category: TransactionCategory = TransactionCategory.TRANSFER,
    val amount: Double = 0.0,
    val isCredit: Boolean = false,
    val createdAt: Long = 0L
)

data class StudioCatalogConfig(
    val psPresets: List<String> = com.example.studio.CreativeStudioCatalog.psPresets,
    val premiereAspectRatios: List<String> = com.example.studio.CreativeStudioCatalog.premiereAspectRatios,
    val premiereLuts: List<String> = com.example.studio.CreativeStudioCatalog.premiereLuts,
    val auditionEqPresets: List<String> = com.example.studio.CreativeStudioCatalog.auditionEqPresets,
    val defaultArchitectureRooms: List<com.example.studio.ArchitectureRoom> = com.example.studio.CreativeStudioCatalog.defaultArchitectureRooms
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

data class SavedMoleculeRecord(
    val id: String = "",
    val name: String = "",
    val iupac: String = "",
    val description: String = "",
    val formula: String = "",
    val molarMass: Double = 0.0,
    val atoms: List<com.example.science.MoleculeAtom> = emptyList(),
    val bonds: List<com.example.science.MoleculeBond> = emptyList(),
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)

enum class TechProjectType(val label: String) {
    LOGIC_CIRCUIT("Logic Circuit"),
    IOT_FIRMWARE("IoT Firmware"),
    API_SCHEMA("API & Schema")
}

data class TechProjectRecord(
    val id: String = "",
    val name: String = "",
    val toolType: TechProjectType = TechProjectType.LOGIC_CIRCUIT,
    val summary: String = "",
    val configData: Map<String, String> = emptyMap(),
    val generatedArtifact: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)

enum class NotificationType {
    LIKE,
    COMMENT,
    FOLLOW,
    MESSAGE,
    PAYMENT,
    DISBURSEMENT,
    SYSTEM
}

data class AppNotification(
    val id: String = "",
    val userId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderHandle: String = "",
    val type: NotificationType = NotificationType.SYSTEM,
    val title: String = "",
    val body: String = "",
    val targetId: String = "",
    val isRead: Boolean = false,
    val createdAt: Long = 0L
)

data class ChatConversation(
    val id: String = "",
    val conversationType: String = "DIRECT", // DIRECT, GROUP, CHANNEL
    val title: String = "",
    val description: String = "",
    val adminUids: List<String> = emptyList(),
    val isPublic: Boolean = false,
    val participantUids: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantHandles: Map<String, String> = emptyMap(),
    val lastMessage: String = "",
    val lastMessageSenderId: String = "",
    val lastMessageAt: Long = 0L,
    val unreadCounts: Map<String, Long> = emptyMap(),
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    val isGroup: Boolean get() = conversationType == "GROUP"
    val isChannel: Boolean get() = conversationType == "CHANNEL"

    fun isAdmin(myUid: String): Boolean = adminUids.contains(myUid)

    fun canSendMessage(myUid: String): Boolean =
        !isChannel || isAdmin(myUid)

    fun otherUid(myUid: String): String =
        participantUids.firstOrNull { it != myUid } ?: myUid

    fun otherName(myUid: String): String = when {
        isGroup -> title.ifBlank { "Group" }
        isChannel -> title.ifBlank { "Channel" }
        else -> participantNames[otherUid(myUid)].orEmpty().ifBlank { "Member" }
    }

    fun otherHandle(myUid: String): String = when {
        isGroup -> "${participantUids.size} members"
        isChannel -> "${participantUids.size} subscribers"
        else -> participantHandles[otherUid(myUid)].orEmpty().ifBlank { "@elijah" }
    }

    fun unreadCountFor(myUid: String): Long =
        unreadCounts[myUid] ?: 0L
}

data class ChatMessage(
    val id: String = "",
    val conversationId: String = "",
    val participantUids: List<String> = emptyList(),
    val senderId: String = "",
    val senderName: String = "",
    val text: String = "",
    val messageType: String = "TEXT",
    val mediaName: String = "",
    val mediaMimeType: String = "",
    val mediaSizeBytes: Long = 0L,
    val mediaDurationMs: Long = 0L,
    val mediaUrl: String = "",
    val mediaChunkCount: Int = 0,
    val replyToText: String = "",
    val readBy: List<String> = emptyList(),
    val createdAt: Long = 0L
)

data class ChatUploadState(
    val isUploading: Boolean = false,
    val fileName: String = "",
    val progress: Float = 0f,
    val statusLabel: String = ""
)

data class CallSession(
    val id: String = "",
    val conversationId: String = "",
    val callType: String = "AUDIO", // AUDIO or VIDEO
    val status: String = "RINGING", // RINGING, ACTIVE, DECLINED, ENDED, MISSED
    val callerUid: String = "",
    val callerName: String = "",
    val callerHandle: String = "",
    val calleeUid: String = "",
    val calleeName: String = "",
    val calleeHandle: String = "",
    val participantUids: List<String> = emptyList(),
    val callerMuted: Boolean = false,
    val calleeMuted: Boolean = false,
    val callerVideoOn: Boolean = true,
    val calleeVideoOn: Boolean = true,
    val createdAt: Long = 0L,
    val answeredAt: Long = 0L,
    val endedAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    fun isIncomingFor(myUid: String): Boolean = calleeUid == myUid && status == "RINGING"
    fun otherUid(myUid: String): String = if (callerUid == myUid) calleeUid else callerUid
    fun otherName(myUid: String): String = (if (callerUid == myUid) calleeName else callerName).ifBlank { "Member" }
    fun otherHandle(myUid: String): String = (if (callerUid == myUid) calleeHandle else callerHandle).ifBlank { "@elijah" }
}

data class CallAudioClip(
    val id: String = "",
    val callId: String = "",
    val senderId: String = "",
    val participantUids: List<String> = emptyList(),
    val mimeType: String = "audio/mp4",
    val durationMs: Long = 0L,
    val label: String = "",
    val audioBase64: String = "",
    val createdAt: Long = 0L
)

data class SavedContact(
    val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val phoneNumber: String = "",
    val handle: String = "",
    val accountNumber: String = "",
    val linkedUid: String = "",
    val about: String = "",
    val isFavorite: Boolean = false,
    val source: String = "MANUAL", // MANUAL, PHONE_IMPORT, DIRECTORY
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    val isOnVibeReel: Boolean
        get() = linkedUid.isNotBlank()
}

enum class UserLookupStatus {
    REGISTERED,
    NOT_REGISTERED,
    SELF
}

data class UserLookupEntry(
    val lookupKey: String = "",
    val kind: String = "HANDLE", // HANDLE, ACCOUNT_ID, PHONE
    val ownerUid: String = "",
    val displayName: String = "",
    val handle: String = "",
    val accountNumber: String = "",
    val verified: Boolean = true,
    val updatedAt: Long = 0L
)

data class UserLookupResult(
    val query: String,
    val status: UserLookupStatus,
    val matchedBy: String = "", // HANDLE, ACCOUNT_ID, PHONE, NAME
    val entry: UserLookupEntry? = null,
    val matchedPerson: PersonAccount? = null
) {
    val isRegistered: Boolean
        get() = status == UserLookupStatus.REGISTERED || status == UserLookupStatus.SELF
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class MainTab {
    FEED,
    MARKET,
    ELIJAH,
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

    const val DEFAULT_FALLBACK_VIDEO_URL =
        "https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4"

    private val legacyVideoUrlReplacements = mapOf(
        "ForBiggerBlazes.mp4" to "https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4",
        "ForBiggerEscapes.mp4" to "https://flutter.github.io/assets-for-api-docs/assets/videos/butterfly.mp4",
        "ForBiggerFun.mp4" to "https://test-videos.co.uk/vids/jellyfish/mp4/h264/360/Jellyfish_360_10s_1MB.mp4",
        "ForBiggerJoy.mp4" to "https://flutter.github.io/assets-for-api-docs/assets/videos/bee.mp4",
        "ForBiggerMeltdowns.mp4" to "https://test-videos.co.uk/vids/bigbuckbunny/mp4/h264/360/Big_Buck_Bunny_360_10s_1MB.mp4",
        "WeAreGoingOnBullrun.mp4" to "https://interactive-examples.mdn.mozilla.net/media/cc0-videos/friday.mp4",
        "BigBuckBunny.mp4" to "https://storage.googleapis.com/exoplayer-test-media-0/BigBuckBunny_320x180.mp4",
        "ElephantsDream.mp4" to "https://media.w3.org/2010/05/video/movie_300.mp4",
        "Sintel.mp4" to "https://media.w3.org/2010/05/sintel/trailer.mp4",
        "SubaruOutbackOnStreetAndDirt.mp4" to "https://test-videos.co.uk/vids/sintel/mp4/h264/360/Sintel_360_10s_1MB.mp4",
        "TearsOfSteel.mp4" to "https://download.blender.org/durian/trailer/sintel_trailer-480p.mp4",
        "WhatCarCanYouGetForAGrand.mp4" to "https://storage.googleapis.com/exoplayer-test-media-0/BigBuckBunny_320x180.mp4"
    )

    fun resolvePlayableVideoUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return DEFAULT_FALLBACK_VIDEO_URL
        if (trimmed.contains("media.w3.org/2010/05/bunny/trailer.mp4", ignoreCase = true)) {
            return "https://storage.googleapis.com/exoplayer-test-media-0/BigBuckBunny_320x180.mp4"
        }
        if (trimmed.contains("gtv-videos-bucket/sample/", ignoreCase = true)) {
            val fileName = trimmed.substringAfterLast('/').substringBefore('?')
            return legacyVideoUrlReplacements[fileName] ?: DEFAULT_FALLBACK_VIDEO_URL
        }
        return trimmed
    }

    val libraryVideoClips = listOf(
        LibraryVideoClip(
            id = "clip_blaze",
            label = "Botanical Macro Blossom",
            videoUrl = "https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4",
            defaultSound = "Midnight Synthwave",
            defaultCaption = "Golden hour macro blossoms moving in slow breeze.",
            defaultHashtags = listOf("#cinematography", "#elijah", "#nightshift"),
            accentHex = "#FF2D55"
        ),
        LibraryVideoClip(
            id = "clip_escape",
            label = "Monarch Motion Cut",
            videoUrl = "https://flutter.github.io/assets-for-api-docs/assets/videos/butterfly.mp4",
            defaultSound = "Neon Drift (Sped Up)",
            defaultCaption = "Nature flight transition timed to the synth beat.",
            defaultHashtags = listOf("#travel", "#transitions", "#weekend"),
            accentHex = "#00F0FF"
        ),
        LibraryVideoClip(
            id = "clip_fun",
            label = "Deep Ocean Jellyfish",
            videoUrl = "https://test-videos.co.uk/vids/jellyfish/mp4/h264/360/Jellyfish_360_10s_1MB.mp4",
            defaultSound = "Solar Flare Bass",
            defaultCaption = "Bioluminescent neon pulse in 60fps clarity.",
            defaultHashtags = listOf("#music", "#edit", "#fyp"),
            accentHex = "#8B5CF6"
        ),
        LibraryVideoClip(
            id = "clip_joy",
            label = "Bright Honeybee Garden",
            videoUrl = "https://flutter.github.io/assets-for-api-docs/assets/videos/bee.mp4",
            defaultSound = "Velvet Skyline Lo-Fi",
            defaultCaption = "Slow mornings, fresh frames, warm sunlight.",
            defaultHashtags = listOf("#lifestyle", "#lofi", "#aesthetic"),
            accentHex = "#10B981"
        ),
        LibraryVideoClip(
            id = "clip_bunny",
            label = "3D Animation Reel",
            videoUrl = "https://storage.googleapis.com/exoplayer-test-media-0/BigBuckBunny_320x180.mp4",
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
